package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.branding.BrandingConfig
import com.example.core.security.PasswordHasher
import com.example.core.security.PiiMasking
import com.example.core.security.SecretCrypto
import com.example.core.security.TotpManager
import com.example.data.db.AppDatabase
import com.example.data.db.AppSettingsEntity
import com.example.data.db.AuditLogEntity
import com.example.data.db.BuyerEntity
import com.example.data.db.DocumentEntity
import com.example.data.db.OcrRecordEntity
import com.example.data.db.RegistryApplicationEntity
import com.example.data.db.SellerEntity
import com.example.data.db.UserEntity
import com.example.data.db.WitnessEntity
import com.example.data.model.AccessLevel
import com.example.data.model.AccountStatus
import com.example.data.model.AuditActivityType
import com.example.data.model.AuditLogModel
import com.example.data.model.BiharReferenceData
import com.example.data.model.ChecklistItem
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentSection
import com.example.data.model.DocumentWorkflowStatus
import com.example.data.model.OcrDocumentType
import com.example.data.model.OcrRecordModel
import com.example.data.model.OcrStatus
import com.example.data.model.PartyMember
import com.example.data.model.PartyType
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryDocument
import com.example.data.model.RegistryStatus
import com.example.data.model.StatusHistoryEntry
import com.example.data.model.UserAccount
import com.example.data.model.WitnessInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface LoginResult {
    data class Success(val user: UserAccount) : LoginResult
    data class RequireTwoFactor(val user: UserAccount) : LoginResult
    data class LockedOut(val remainingSeconds: Long) : LoginResult
    data class Failure(val message: String) : LoginResult
}

data class TwoFactorSetupBundle(
    val secretBase32: String,
    val otpAuthUri: String,
    val recoveryCodes: List<String>
)

class RegistryDataRepository(private val db: AppDatabase) {
    private val userDao = db.userDao()
    private val appDao = db.applicationDao()
    private val partyDao = db.partyDao()
    private val ocrDao = db.ocrRecordDao()
    private val docDao = db.documentDao()
    private val auditDao = db.auditLogDao()
    private val settingsDao = db.appSettingsDao()

    companion object {
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 5 * 60 * 1000L // 5 minutes
    }

    // -------------------------------------------------------------------------
    // Reactive Flows (All 9 Modules)
    // -------------------------------------------------------------------------

    fun observeBrandingConfig(): Flow<BrandingConfig> = settingsDao.observeSettings().map { entity ->
        entity?.toBrandingConfig() ?: BrandingConfig()
    }

    fun observeUsers(): Flow<List<UserAccount>> = userDao.observeAllUsers().map { list ->
        list.map { it.toUserAccount() }
    }

    fun observeApplications(): Flow<List<RegistryApplication>> = combine(
        appDao.observeAllApplications(),
        partyDao.observeAllBuyers(),
        partyDao.observeAllSellers(),
        partyDao.observeAllWitnesses()
    ) { apps, buyers, sellers, witnesses ->
        val buyersByApp = buyers.groupBy { it.applicationId }
        val sellersByApp = sellers.groupBy { it.applicationId }
        val witnessesByApp = witnesses.groupBy { it.applicationId }
        apps.map { app ->
            app.toDomain(
                buyers = buyersByApp[app.id].orEmpty(),
                sellers = sellersByApp[app.id].orEmpty(),
                witnesses = witnessesByApp[app.id].orEmpty()
            )
        }
    }

    fun observeDocuments(): Flow<List<RegistryDocument>> = docDao.observeAllDocuments().map { list ->
        list.map { it.toDomain() }
    }

    fun observeOcrRecords(): Flow<List<OcrRecordModel>> = ocrDao.observeAllOcrRecords().map { list ->
        list.map { it.toDomain() }
    }

    fun observeAuditLogs(): Flow<List<AuditLogModel>> = auditDao.observeRecentLogs().map { list ->
        list.map { it.toDomain() }
    }

    // -------------------------------------------------------------------------
    // Authentication, Initial Admin Setup, Lockout & 2FA
    // -------------------------------------------------------------------------

    suspend fun hasAdminAccount(): Boolean = withContext(Dispatchers.IO) {
        userDao.countAdmins() > 0
    }

    suspend fun setupInitialAdmin(
        userId: String,
        fullName: String,
        password: String,
        mobile: String,
        email: String
    ): Result<UserAccount> = withContext(Dispatchers.IO) {
        try {
            if (userDao.countAdmins() > 0) {
                return@withContext Result.failure(IllegalStateException("Administrator account is already configured."))
            }
            val cleanUserId = normalizeUserId(userId)
            if (cleanUserId.length < 3) {
                return@withContext Result.failure(IllegalArgumentException("User ID must be at least 3 characters (letters, digits, _, .)."))
            }
            PasswordHasher.validatePasswordStrength(password)?.let { msg ->
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val now = System.currentTimeMillis()
            val hash = PasswordHasher.hashPassword(password)
            val entity = UserEntity(
                id = UUID.randomUUID().toString(),
                userId = cleanUserId,
                fullName = fullName.trim().ifBlank { "Sashi & Company Admin" },
                passwordHash = hash,
                mobile = mobile.trim(),
                email = email.trim(),
                status = AccountStatus.ACTIVE.code,
                accessLevel = AccessLevel.ADMIN.code,
                createdAt = now,
                updatedAt = now,
                lastLoginAt = now
            )
            db.withTransaction {
                userDao.insertUser(entity)
                if (settingsDao.getSettings() == null) {
                    settingsDao.saveSettings(
                        AppSettingsEntity(
                            proprietorName = entity.fullName,
                            contactPhone = entity.mobile,
                            contactEmail = entity.email,
                            updatedAt = now
                        )
                    )
                }
                insertAuditLogInternal(
                    userId = entity.userId,
                    type = AuditActivityType.USER_CREATED,
                    relatedId = entity.id,
                    description = "Initial Administrator account configured for ${entity.userId}"
                )
            }
            Result.success(entity.toUserAccount())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun authenticateUser(rawUserId: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val cleanId = rawUserId.trim()
        if (cleanId.isBlank() || password.isEmpty()) {
            return@withContext LoginResult.Failure("Please enter both User ID and Password.")
        }
        val entity = userDao.findByUserId(cleanId)
            ?: return@withContext LoginResult.Failure("Invalid User ID or Password.")

        if (AccountStatus.fromCode(entity.status) != AccountStatus.ACTIVE) {
            return@withContext LoginResult.Failure("This account has been deactivated. Contact the Sashi & Company administrator.")
        }

        val now = System.currentTimeMillis()
        if (entity.lockedUntilMillis > now) {
            val remainingSec = ((entity.lockedUntilMillis - now) / 1000L).coerceAtLeast(1L)
            return@withContext LoginResult.LockedOut(remainingSec)
        }

        val passwordOk = PasswordHasher.verifyPassword(password, entity.passwordHash)
        if (!passwordOk) {
            val newAttempts = entity.failedAttempts + 1
            val lockedUntil = if (newAttempts >= MAX_FAILED_ATTEMPTS) now + LOCKOUT_DURATION_MS else 0L
            userDao.updateLockout(entity.id, newAttempts, lockedUntil, now)
            return@withContext if (lockedUntil > 0L) {
                LoginResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
            } else {
                val left = MAX_FAILED_ATTEMPTS - newAttempts
                LoginResult.Failure("Invalid User ID or Password. $left attempt(s) remaining before temporary lockout.")
            }
        }

        if (entity.twoFactorEnabled && entity.encryptedTotpSecret.isNotBlank()) {
            return@withContext LoginResult.RequireTwoFactor(entity.toUserAccount())
        }

        userDao.recordSuccessfulLogin(entity.id, now)
        insertAuditLogInternal(
            userId = entity.userId,
            type = AuditActivityType.USER_LOGIN,
            relatedId = entity.id,
            description = "User '${entity.userId}' signed in successfully"
        )
        LoginResult.Success(entity.copy(failedAttempts = 0, lockedUntilMillis = 0L, lastLoginAt = now).toUserAccount())
    }

    suspend fun verifyTwoFactorLogin(userAccountId: String, codeOrRecovery: String): Result<UserAccount> =
        withContext(Dispatchers.IO) {
            val entity = userDao.findById(userAccountId)
                ?: return@withContext Result.failure(IllegalStateException("Account not found."))
            if (AccountStatus.fromCode(entity.status) != AccountStatus.ACTIVE) {
                return@withContext Result.failure(IllegalStateException("Account is deactivated."))
            }
            val secret = SecretCrypto.decrypt(entity.encryptedTotpSecret)
            val now = System.currentTimeMillis()
            val trimmed = codeOrRecovery.trim().uppercase(Locale.US)

            val totpValid = secret.isNotBlank() && TotpManager.verifyCode(secret, trimmed, now)
            if (totpValid) {
                userDao.recordSuccessfulLogin(entity.id, now)
                insertAuditLogInternal(
                    userId = entity.userId,
                    type = AuditActivityType.USER_LOGIN,
                    relatedId = entity.id,
                    description = "User '${entity.userId}' verified 2FA and signed in"
                )
                return@withContext Result.success(entity.copy(lastLoginAt = now).toUserAccount())
            }

            // Check single-use hashed recovery codes
            val hashes = parseStringArray(entity.recoveryCodesHashJson).toMutableList()
            val matchIndex = hashes.indexOfFirst { hash -> PasswordHasher.verifyPassword(trimmed, hash) }
            if (matchIndex >= 0) {
                hashes.removeAt(matchIndex)
                db.withTransaction {
                    userDao.updateTwoFactor(
                        id = entity.id,
                        enabled = entity.twoFactorEnabled,
                        encryptedSecret = entity.encryptedTotpSecret,
                        recoveryJson = JSONArray(hashes).toString(),
                        updatedAt = now
                    )
                    userDao.recordSuccessfulLogin(entity.id, now)
                    insertAuditLogInternal(
                        userId = entity.userId,
                        type = AuditActivityType.USER_LOGIN,
                        relatedId = entity.id,
                        description = "User '${entity.userId}' signed in using a 2FA recovery code"
                    )
                }
                return@withContext Result.success(entity.copy(lastLoginAt = now).toUserAccount())
            }

            Result.failure(IllegalArgumentException("Invalid 6-digit authenticator code or recovery code."))
        }

    suspend fun validateActiveSessionUser(userId: String): UserAccount? = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext null
        val entity = userDao.findByUserId(userId) ?: return@withContext null
        if (AccountStatus.fromCode(entity.status) != AccountStatus.ACTIVE) return@withContext null
        entity.toUserAccount()
    }

    suspend fun recordLogout(userId: String) = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext
        insertAuditLogInternal(
            userId = userId,
            type = AuditActivityType.USER_LOGOUT,
            relatedId = userId,
            description = "User '$userId' logged out"
        )
    }

    // -------------------------------------------------------------------------
    // Future-Ready TOTP 2FA Management
    // -------------------------------------------------------------------------

    fun prepareTwoFactorSetup(userId: String, branding: BrandingConfig): TwoFactorSetupBundle {
        val secret = TotpManager.generateBase32Secret()
        val uri = TotpManager.buildOtpAuthUri(
            userId = userId,
            secret = secret,
            issuer = branding.companyName.ifBlank { BrandingConfig.DEFAULT_COMPANY_NAME },
            accountLabelPrefix = branding.appName.ifBlank { BrandingConfig.DEFAULT_APP_NAME }
        )
        val recovery = TotpManager.generateRecoveryCodes()
        return TwoFactorSetupBundle(secret, uri, recovery)
    }

    suspend fun enableTwoFactorForUser(
        actorUserId: String,
        targetId: String,
        secretBase32: String,
        verificationCode: String,
        recoveryCodes: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!TotpManager.verifyCode(secretBase32, verificationCode)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid 6-digit verification code from Google Authenticator."))
        }
        val encrypted = SecretCrypto.encrypt(secretBase32)
        val hashedRecovery = recoveryCodes.map { PasswordHasher.hashPassword(it.uppercase(Locale.US)) }
        val now = System.currentTimeMillis()
        db.withTransaction {
            userDao.updateTwoFactor(
                id = targetId,
                enabled = true,
                encryptedSecret = encrypted,
                recoveryJson = JSONArray(hashedRecovery).toString(),
                updatedAt = now
            )
            insertAuditLogInternal(
                userId = actorUserId,
                type = AuditActivityType.TWO_FACTOR_UPDATED,
                relatedId = targetId,
                description = "Google Authenticator 2FA enabled"
            )
        }
        Result.success(Unit)
    }

    suspend fun disableTwoFactorForUser(actorUserId: String, targetId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            db.withTransaction {
                userDao.updateTwoFactor(
                    id = targetId,
                    enabled = false,
                    encryptedSecret = "",
                    recoveryJson = "[]",
                    updatedAt = now
                )
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.TWO_FACTOR_UPDATED,
                    relatedId = targetId,
                    description = "Google Authenticator 2FA disabled"
                )
            }
            Result.success(Unit)
        }

    // -------------------------------------------------------------------------
    // Admin-Only User Management CRUD
    // -------------------------------------------------------------------------

    suspend fun createUserByAdmin(
        actorUserId: String,
        newUserId: String,
        fullName: String,
        initialPassword: String,
        mobile: String,
        email: String,
        accessLevel: AccessLevel,
        requireTwoFactor: Boolean
    ): Result<UserAccount> = withContext(Dispatchers.IO) {
        try {
            requireAdminActor(actorUserId)
            val cleanUserId = normalizeUserId(newUserId)
            if (cleanUserId.length < 3) {
                return@withContext Result.failure(IllegalArgumentException("User ID must be at least 3 characters."))
            }
            if (userDao.findByUserId(cleanUserId) != null) {
                return@withContext Result.failure(IllegalArgumentException("User ID '$cleanUserId' already exists. Choose a unique User ID."))
            }
            PasswordHasher.validatePasswordStrength(initialPassword)?.let { msg ->
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val now = System.currentTimeMillis()
            val entity = UserEntity(
                id = UUID.randomUUID().toString(),
                userId = cleanUserId,
                fullName = fullName.trim().ifBlank { cleanUserId },
                passwordHash = PasswordHasher.hashPassword(initialPassword),
                mobile = mobile.trim(),
                email = email.trim(),
                status = AccountStatus.ACTIVE.code,
                accessLevel = accessLevel.code,
                twoFactorRequiredByAdmin = requireTwoFactor,
                createdAt = now,
                updatedAt = now
            )
            db.withTransaction {
                userDao.insertUser(entity)
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.USER_CREATED,
                    relatedId = entity.id,
                    description = "Created user '${entity.userId}' (${accessLevel.labelEn})"
                )
            }
            Result.success(entity.toUserAccount())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateUserByAdmin(
        actorUserId: String,
        targetId: String,
        fullName: String,
        mobile: String,
        email: String,
        accessLevel: AccessLevel,
        status: AccountStatus,
        requireTwoFactor: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            requireAdminActor(actorUserId)
            val existing = userDao.findById(targetId)
                ?: return@withContext Result.failure(IllegalArgumentException("User not found."))
            val demotingOrDisablingLastAdmin =
                AccessLevel.fromCode(existing.accessLevel) == AccessLevel.ADMIN &&
                    (accessLevel != AccessLevel.ADMIN || status != AccountStatus.ACTIVE) &&
                    userDao.countActiveAdmins() <= 1
            if (demotingOrDisablingLastAdmin) {
                return@withContext Result.failure(IllegalStateException("Cannot deactivate or demote the last active Administrator."))
            }
            val now = System.currentTimeMillis()
            val updated = existing.copy(
                fullName = fullName.trim().ifBlank { existing.fullName },
                mobile = mobile.trim(),
                email = email.trim(),
                accessLevel = accessLevel.code,
                status = status.code,
                twoFactorRequiredByAdmin = requireTwoFactor,
                updatedAt = now
            )
            db.withTransaction {
                userDao.updateUser(updated)
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.USER_DEACTIVATED,
                    relatedId = existing.id,
                    description = "Updated user '${existing.userId}': role=${accessLevel.code}, status=${status.code}"
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetUserPasswordByAdmin(
        actorUserId: String,
        targetId: String,
        newPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            requireAdminActor(actorUserId)
            val existing = userDao.findById(targetId)
                ?: return@withContext Result.failure(IllegalArgumentException("User not found."))
            PasswordHasher.validatePasswordStrength(newPassword)?.let { msg ->
                return@withContext Result.failure(IllegalArgumentException(msg))
            }
            val now = System.currentTimeMillis()
            val newHash = PasswordHasher.hashPassword(newPassword)
            db.withTransaction {
                userDao.resetPassword(existing.id, newHash, now)
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.PASSWORD_RESET,
                    relatedId = existing.id,
                    description = "Password reset performed for user '${existing.userId}'"
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun requireAdminActor(actorUserId: String) {
        val actor = userDao.findByUserId(actorUserId)
        if (actor == null || AccessLevel.fromCode(actor.accessLevel) != AccessLevel.ADMIN || AccountStatus.fromCode(actor.status) != AccountStatus.ACTIVE) {
            throw SecurityException("Only an active Administrator can perform User Management actions.")
        }
    }

    // -------------------------------------------------------------------------
    // Registry Applications, Buyers, Sellers, Witnesses (Atomic Transactions)
    // -------------------------------------------------------------------------

    suspend fun createApplication(
        actorUserId: String,
        actorName: String,
        application: RegistryApplication
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val appId = application.id.ifBlank { UUID.randomUUID().toString() }
            val appNumber = application.applicationNumber.ifBlank { generateApplicationNumber() }
            val checklist = application.documentChecklist.ifEmpty {
                BiharReferenceData.defaultChecklist().map { it.toMap() }
            }
            val history = application.statusHistory.ifEmpty {
                listOf(
                    StatusHistoryEntry(
                        status = application.status,
                        remarks = "Application created",
                        changedAtMillis = now,
                        changedBy = actorName.ifBlank { actorUserId }
                    ).toMap()
                )
            }

            val entity = RegistryApplicationEntity(
                id = appId,
                applicationNumber = appNumber,
                createdByUserId = actorUserId,
                createdByName = actorName.ifBlank { actorUserId },
                status = RegistryStatus.fromCode(application.status).code,
                archived = application.archived,
                deedType = application.deedType.trim().ifBlank { "Sale Deed (Kewala)" },
                applicantName = application.applicantName.trim().ifBlank { "Unnamed Applicant" },
                applicantPhone = application.applicantPhone.trim(),
                district = application.district.trim().ifBlank { "Patna" },
                mauza = application.mauza.trim(),
                appointmentDate = application.appointmentDate.trim(),
                appointmentTime = application.appointmentTime.trim(),
                registryOfficeName = application.registryOfficeName.trim(),
                applicantDetailsJson = mapToJsonString(application.applicantDetails),
                landDetailsJson = mapToJsonString(application.landDetails),
                valuationDetailsJson = mapToJsonString(application.valuationDetails),
                documentChecklistJson = mapListToJsonString(checklist),
                statusHistoryJson = mapListToJsonString(history),
                remarks = application.remarks.trim(),
                createdAt = now,
                updatedAt = now
            )

            val buyerEntities = application.buyerList.mapIndexed { idx, p ->
                p.toBuyerEntity(appId, idx, now)
            }
            val sellerEntities = application.sellerList.mapIndexed { idx, p ->
                p.toSellerEntity(appId, idx, now)
            }
            val witnessEntities = application.witnessList.mapIndexed { idx, w ->
                w.toWitnessEntity(appId, idx, now)
            }

            db.withTransaction {
                appDao.upsertApplication(entity)
                partyDao.replacePartiesForApplication(appId, buyerEntities, sellerEntities, witnessEntities)
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.APPLICATION_CREATED,
                    relatedId = appId,
                    description = "Created application $appNumber for ${entity.applicantName} (${entity.district})",
                    changesSummary = "Buyers: ${buyerEntities.size}, Sellers: ${sellerEntities.size}, Witnesses: ${witnessEntities.size}"
                )
            }
            Result.success(appId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateApplication(
        actorUserId: String,
        application: RegistryApplication
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = appDao.findById(application.id)
                ?: return@withContext Result.failure(IllegalArgumentException("Application not found."))
            val now = System.currentTimeMillis()
            val updated = existing.copy(
                status = RegistryStatus.fromCode(application.status).code,
                archived = application.archived,
                deedType = application.deedType.trim().ifBlank { "Sale Deed (Kewala)" },
                applicantName = application.applicantName.trim().ifBlank { existing.applicantName },
                applicantPhone = application.applicantPhone.trim(),
                district = application.district.trim(),
                mauza = application.mauza.trim(),
                appointmentDate = application.appointmentDate.trim(),
                appointmentTime = application.appointmentTime.trim(),
                registryOfficeName = application.registryOfficeName.trim(),
                applicantDetailsJson = mapToJsonString(application.applicantDetails),
                landDetailsJson = mapToJsonString(application.landDetails),
                valuationDetailsJson = mapToJsonString(application.valuationDetails),
                documentChecklistJson = mapListToJsonString(application.documentChecklist),
                statusHistoryJson = mapListToJsonString(application.statusHistory),
                remarks = application.remarks.trim(),
                updatedAt = now
            )

            val buyerEntities = application.buyerList.mapIndexed { idx, p ->
                p.toBuyerEntity(application.id, idx, now)
            }
            val sellerEntities = application.sellerList.mapIndexed { idx, p ->
                p.toSellerEntity(application.id, idx, now)
            }
            val witnessEntities = application.witnessList.mapIndexed { idx, w ->
                w.toWitnessEntity(application.id, idx, now)
            }

            db.withTransaction {
                appDao.upsertApplication(updated)
                partyDao.replacePartiesForApplication(application.id, buyerEntities, sellerEntities, witnessEntities)
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.APPLICATION_UPDATED,
                    relatedId = application.id,
                    description = "Updated application ${existing.applicationNumber}",
                    changesSummary = "Status: ${updated.status}, Buyers: ${buyerEntities.size}, Sellers: ${sellerEntities.size}, Witnesses: ${witnessEntities.size}"
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateApplicationStatus(
        actorUserId: String,
        actorName: String,
        application: RegistryApplication,
        newStatus: RegistryStatus,
        remarks: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val updatedHistory = (application.statusHistory + StatusHistoryEntry(
                status = newStatus.code,
                remarks = remarks.trim().ifBlank { "Status updated to ${newStatus.labelEn}" },
                changedAtMillis = now,
                changedBy = actorName.ifBlank { actorUserId }
            ).toMap()).takeLast(50)

            db.withTransaction {
                appDao.updateStatus(
                    appId = application.id,
                    status = newStatus.code,
                    historyJson = mapListToJsonString(updatedHistory),
                    updatedAt = now
                )
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.STATUS_CHANGED,
                    relatedId = application.id,
                    description = "${application.applicationNumber}: ${application.statusEnum.labelEn} -> ${newStatus.labelEn}",
                    changesSummary = remarks.trim()
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateChecklist(
        actorUserId: String,
        applicationId: String,
        checklist: List<ChecklistItem>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            appDao.updateChecklist(
                appId = applicationId,
                checklistJson = mapListToJsonString(checklist.map { it.toMap() }),
                updatedAt = System.currentTimeMillis()
            )
            insertAuditLogInternal(
                userId = actorUserId,
                type = AuditActivityType.APPLICATION_UPDATED,
                relatedId = applicationId,
                description = "Updated document checklist"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setArchived(actorUserId: String, applicationId: String, archived: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                appDao.updateArchived(applicationId, archived, System.currentTimeMillis())
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.APPLICATION_UPDATED,
                    relatedId = applicationId,
                    description = if (archived) "Archived application" else "Restored archived application"
                )
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun deleteApplication(actorUserId: String, applicationId: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            try {
                val app = appDao.findById(applicationId)
                val docs = docDao.getDocumentsForApp(applicationId)
                val localPathsToClean = docs.map { it.localStoragePath }.filter { it.isNotBlank() }
                db.withTransaction {
                    appDao.deleteApplicationById(applicationId)
                    insertAuditLogInternal(
                        userId = actorUserId,
                        type = AuditActivityType.APPLICATION_DELETED,
                        relatedId = applicationId,
                        description = "Deleted application ${app?.applicationNumber ?: applicationId} and ${docs.size} linked document(s)"
                    )
                }
                Result.success(localPathsToClean)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // -------------------------------------------------------------------------
    // OCR Records & Party Auto-Fill Persistence
    // -------------------------------------------------------------------------

    suspend fun saveConfirmedOcrRecord(
        actorUserId: String,
        record: OcrRecordModel,
        linkedDocument: RegistryDocument?,
        updatedParty: PartyMember?
    ): Result<OcrRecordModel> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val ocrId = record.ocrId.ifBlank { UUID.randomUUID().toString() }
            val entity = OcrRecordEntity(
                ocrId = ocrId,
                applicationId = record.applicationId,
                partyId = record.partyId,
                partyType = record.partyType.code,
                documentType = record.documentType.code,
                documentId = linkedDocument?.id ?: record.documentId,
                extractedFieldsJson = JSONObject(record.extractedFields).toString(),
                ocrStatus = OcrStatus.COMPLETED.code,
                confirmedByUser = true,
                confirmedAt = now,
                createdAt = if (record.createdAt > 0L) record.createdAt else now,
                updatedAt = now
            )

            db.withTransaction {
                if (linkedDocument != null) {
                    docDao.upsertDocument(
                        linkedDocument.copy(
                            documentStatus = DocumentWorkflowStatus.OCR_COMPLETED.code,
                            updatedAtMillis = now
                        ).toEntity(actorUserId)
                    )
                }
                ocrDao.upsertOcrRecord(entity)

                // Update corresponding buyer or seller row if application already exists in DB
                if (updatedParty != null && appDao.findById(record.applicationId) != null) {
                    if (record.partyType == PartyType.BUYER) {
                        val existingBuyers = partyDao.getBuyersForApp(record.applicationId)
                        val updatedList = existingBuyers.map { b ->
                            if (b.buyerId == updatedParty.partyId) {
                                updatedParty.copy(
                                    aadhaarOcrRecordId = if (record.documentType != OcrDocumentType.PAN) ocrId else updatedParty.aadhaarOcrRecordId,
                                    panOcrRecordId = if (record.documentType == OcrDocumentType.PAN) ocrId else updatedParty.panOcrRecordId
                                ).toBuyerEntity(record.applicationId, b.sortOrder, now)
                            } else b
                        }
                        if (updatedList.isNotEmpty()) partyDao.insertBuyers(updatedList)
                    } else if (record.partyType == PartyType.SELLER) {
                        val existingSellers = partyDao.getSellersForApp(record.applicationId)
                        val updatedList = existingSellers.map { s ->
                            if (s.sellerId == updatedParty.partyId) {
                                updatedParty.copy(
                                    aadhaarOcrRecordId = if (record.documentType != OcrDocumentType.PAN) ocrId else updatedParty.aadhaarOcrRecordId,
                                    panOcrRecordId = if (record.documentType == OcrDocumentType.PAN) ocrId else updatedParty.panOcrRecordId
                                ).toSellerEntity(record.applicationId, s.sortOrder, now)
                            } else s
                        }
                        if (updatedList.isNotEmpty()) partyDao.insertSellers(updatedList)
                    }
                }

                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.OCR_COMPLETED,
                    relatedId = record.applicationId,
                    description = "${record.documentType.labelEn} OCR confirmed for ${record.partyType.labelEn} (${updatedParty?.name ?: record.partyId})"
                )
            }
            Result.success(entity.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Documents Module CRUD
    // -------------------------------------------------------------------------

    suspend fun addDocument(
        actorUserId: String,
        document: RegistryDocument,
        application: RegistryApplication?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val docId = document.id.ifBlank { UUID.randomUUID().toString() }
            val entity = document.copy(
                id = docId,
                createdAtMillis = now,
                updatedAtMillis = now
            ).toEntity(actorUserId)

            db.withTransaction {
                docDao.upsertDocument(entity)
                if (application != null) {
                    val updatedChecklist = application.checklistItems.map { item ->
                        if (item.code == document.category) {
                            item.copy(uploaded = true, fileCount = item.fileCount + 1L)
                        } else item
                    }
                    appDao.updateChecklist(
                        appId = application.id,
                        checklistJson = mapListToJsonString(updatedChecklist.map { it.toMap() }),
                        updatedAt = now
                    )
                }
                insertAuditLogInternal(
                    userId = actorUserId,
                    type = AuditActivityType.DOCUMENT_UPLOADED,
                    relatedId = document.applicationId,
                    description = "Uploaded ${document.sectionEnum.labelEn}: ${document.fileName} (${document.categoryDisplayLabel("en")})"
                )
            }
            Result.success(docId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateDocumentVerification(
        actorUserId: String,
        documentId: String,
        verified: Boolean,
        workflowStatus: DocumentWorkflowStatus,
        remarks: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            docDao.updateVerification(documentId, verified, workflowStatus.code, remarks.trim(), now)
            insertAuditLogInternal(
                userId = actorUserId,
                type = AuditActivityType.APPLICATION_UPDATED,
                relatedId = documentId,
                description = "Document status updated to ${workflowStatus.labelEn}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(actorUserId: String, documentId: String): Result<String?> =
        withContext(Dispatchers.IO) {
            try {
                val existing = docDao.findById(documentId)
                db.withTransaction {
                    docDao.deleteDocumentById(documentId)
                    insertAuditLogInternal(
                        userId = actorUserId,
                        type = AuditActivityType.DOCUMENT_DELETED,
                        relatedId = existing?.applicationId ?: documentId,
                        description = "Deleted document '${existing?.documentName ?: documentId}'"
                    )
                }
                Result.success(existing?.localStoragePath)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // -------------------------------------------------------------------------
    // Branding & Application Settings
    // -------------------------------------------------------------------------

    suspend fun saveBrandingConfig(actorUserId: String, config: BrandingConfig): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val entity = AppSettingsEntity(
                    id = 1,
                    appName = config.appName.trim().ifBlank { BrandingConfig.DEFAULT_APP_NAME },
                    companyName = config.companyName.trim().ifBlank { BrandingConfig.DEFAULT_COMPANY_NAME },
                    proprietorName = config.proprietorName.trim(),
                    tagline = config.tagline.trim(),
                    officeAddress = config.officeAddress.trim(),
                    contactPhone = config.contactPhone.trim(),
                    contactEmail = config.contactEmail.trim(),
                    licenseNumber = config.licenseNumber.trim(),
                    letterheadTitle = config.letterheadTitle.trim().ifBlank { "${config.companyName} — ${config.appName}" },
                    letterheadSubtitle = config.letterheadSubtitle.trim(),
                    customLogoPath = config.customLogoPath,
                    customDocumentCategoriesJson = JSONArray(config.customDocumentCategories).toString(),
                    sessionTimeoutMinutes = config.sessionTimeoutMinutes.coerceIn(5, 480),
                    enforceTwoFactorGlobally = config.enforceTwoFactorGlobally,
                    updatedAt = now
                )
                db.withTransaction {
                    settingsDao.saveSettings(entity)
                    insertAuditLogInternal(
                        userId = actorUserId,
                        type = AuditActivityType.SETTINGS_UPDATED,
                        relatedId = "app_settings",
                        description = "Updated branding/settings for ${entity.companyName}"
                    )
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun restoreApplications(
        actorUserId: String,
        actorName: String,
        apps: List<RegistryApplication>
    ): Result<Int> = withContext(Dispatchers.IO) {
        var restored = 0
        try {
            apps.forEach { app ->
                val uniqueNum = if (app.applicationNumber.isNotBlank() && appDao.findByAppNumber(app.applicationNumber) == null) {
                    app.applicationNumber
                } else {
                    generateApplicationNumber()
                }
                createApplication(
                    actorUserId = actorUserId,
                    actorName = actorName,
                    application = app.copy(id = "", applicationNumber = uniqueNum)
                ).onSuccess { restored++ }
            }
            Result.success(restored)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Internal Audit Log Helper (Strictly Sanitized)
    // -------------------------------------------------------------------------

    private suspend fun insertAuditLogInternal(
        userId: String,
        type: AuditActivityType,
        relatedId: String,
        description: String,
        changesSummary: String = ""
    ) {
        auditDao.insertLog(
            AuditLogEntity(
                logId = UUID.randomUUID().toString(),
                userId = userId.ifBlank { "system" },
                activityType = type.code,
                relatedRecordId = relatedId,
                description = PiiMasking.sanitizeForAuditLog(description),
                changesSummary = PiiMasking.sanitizeForAuditLog(changesSummary),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    // -------------------------------------------------------------------------
    // Mapping & Serialization Helpers
    // -------------------------------------------------------------------------

    private fun normalizeUserId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9._\\-]"), "")

    private fun generateApplicationNumber(): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = (1000..9999).random()
        return "BRM-$dateStamp-$suffix"
    }

    private fun UserEntity.toUserAccount(): UserAccount = UserAccount(
        id = id,
        userId = userId,
        fullName = fullName,
        mobile = mobile,
        email = email,
        status = AccountStatus.fromCode(status),
        accessLevel = AccessLevel.fromCode(accessLevel),
        twoFactorEnabled = twoFactorEnabled,
        twoFactorRequiredByAdmin = twoFactorRequiredByAdmin,
        failedAttempts = failedAttempts,
        lockedUntilMillis = lockedUntilMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastLoginAt = lastLoginAt
    )

    private fun AppSettingsEntity.toBrandingConfig(): BrandingConfig = BrandingConfig(
        appName = appName,
        companyName = companyName,
        proprietorName = proprietorName,
        tagline = tagline,
        officeAddress = officeAddress,
        contactPhone = contactPhone,
        contactEmail = contactEmail,
        licenseNumber = licenseNumber,
        letterheadTitle = letterheadTitle,
        letterheadSubtitle = letterheadSubtitle,
        customLogoPath = customLogoPath,
        customDocumentCategories = parseStringArray(customDocumentCategoriesJson),
        sessionTimeoutMinutes = sessionTimeoutMinutes,
        enforceTwoFactorGlobally = enforceTwoFactorGlobally
    )

    private fun RegistryApplicationEntity.toDomain(
        buyers: List<BuyerEntity>,
        sellers: List<SellerEntity>,
        witnesses: List<WitnessEntity>
    ): RegistryApplication = RegistryApplication(
        id = id,
        userId = createdByUserId,
        createdByName = createdByName,
        applicationNumber = applicationNumber,
        status = status,
        archived = archived,
        deedType = deedType,
        applicantName = applicantName,
        applicantPhone = applicantPhone,
        district = district,
        mauza = mauza,
        appointmentDate = appointmentDate,
        appointmentTime = appointmentTime,
        registryOfficeName = registryOfficeName,
        applicantDetails = jsonStringToMap(applicantDetailsJson),
        landDetails = jsonStringToMap(landDetailsJson),
        valuationDetails = jsonStringToMap(valuationDetailsJson),
        buyers = buyers.map { it.toPartyMember().toMap() },
        sellers = sellers.map { it.toPartyMember().toMap() },
        witnesses = witnesses.map { it.toWitnessInfo().toMap() },
        documentChecklist = jsonStringToMapList(documentChecklistJson),
        statusHistory = jsonStringToMapList(statusHistoryJson),
        remarks = remarks,
        createdAtMillis = createdAt,
        updatedAtMillis = updatedAt
    )

    private fun BuyerEntity.toPartyMember(): PartyMember = PartyMember(
        partyId = buyerId,
        name = fullName,
        guardianName = guardianName,
        dob = dob,
        gender = gender,
        phone = mobile,
        idType = idType,
        idNumber = aadhaarMasked,
        panNumber = panNumber,
        address = address,
        sharePercent = sharePercent,
        aadhaarOcrRecordId = aadhaarOcrRecordId,
        panOcrRecordId = panOcrRecordId,
        aadhaarFrontConfirmed = aadhaarFrontConfirmed,
        aadhaarBackConfirmed = aadhaarBackConfirmed,
        panConfirmed = panConfirmed
    )

    private fun SellerEntity.toPartyMember(): PartyMember = PartyMember(
        partyId = sellerId,
        name = fullName,
        guardianName = guardianName,
        dob = dob,
        gender = gender,
        phone = mobile,
        idType = idType,
        idNumber = aadhaarMasked,
        panNumber = panNumber,
        address = address,
        sharePercent = sharePercent,
        aadhaarOcrRecordId = aadhaarOcrRecordId,
        panOcrRecordId = panOcrRecordId,
        aadhaarFrontConfirmed = aadhaarFrontConfirmed,
        aadhaarBackConfirmed = aadhaarBackConfirmed,
        panConfirmed = panConfirmed
    )

    private fun WitnessEntity.toWitnessInfo(): WitnessInfo = WitnessInfo(
        witnessId = witnessId,
        name = fullName,
        guardianName = guardianName,
        phone = mobile,
        idNumber = idNumberMasked,
        address = address,
        identityDocumentId = identityDocumentId
    )

    private fun PartyMember.toBuyerEntity(appId: String, sortOrder: Int, now: Long): BuyerEntity =
        BuyerEntity(
            buyerId = partyId.ifBlank { UUID.randomUUID().toString() },
            applicationId = appId,
            fullName = name.trim(),
            guardianName = guardianName.trim(),
            dob = dob.trim(),
            gender = gender.trim(),
            mobile = phone.trim(),
            address = address.trim(),
            idType = idType.trim().ifBlank { "Aadhaar" },
            aadhaarMasked = idNumber.trim(),
            panNumber = panNumber.trim().uppercase(Locale.US),
            sharePercent = sharePercent.trim().ifBlank { "100%" },
            aadhaarOcrRecordId = aadhaarOcrRecordId,
            panOcrRecordId = panOcrRecordId,
            aadhaarFrontConfirmed = aadhaarFrontConfirmed,
            aadhaarBackConfirmed = aadhaarBackConfirmed,
            panConfirmed = panConfirmed,
            sortOrder = sortOrder,
            createdAt = now,
            updatedAt = now
        )

    private fun PartyMember.toSellerEntity(appId: String, sortOrder: Int, now: Long): SellerEntity =
        SellerEntity(
            sellerId = partyId.ifBlank { UUID.randomUUID().toString() },
            applicationId = appId,
            fullName = name.trim(),
            guardianName = guardianName.trim(),
            dob = dob.trim(),
            gender = gender.trim(),
            mobile = phone.trim(),
            address = address.trim(),
            idType = idType.trim().ifBlank { "Aadhaar" },
            aadhaarMasked = idNumber.trim(),
            panNumber = panNumber.trim().uppercase(Locale.US),
            sharePercent = sharePercent.trim().ifBlank { "100%" },
            aadhaarOcrRecordId = aadhaarOcrRecordId,
            panOcrRecordId = panOcrRecordId,
            aadhaarFrontConfirmed = aadhaarFrontConfirmed,
            aadhaarBackConfirmed = aadhaarBackConfirmed,
            panConfirmed = panConfirmed,
            sortOrder = sortOrder,
            createdAt = now,
            updatedAt = now
        )

    private fun WitnessInfo.toWitnessEntity(appId: String, sortOrder: Int, now: Long): WitnessEntity =
        WitnessEntity(
            witnessId = witnessId.ifBlank { UUID.randomUUID().toString() },
            applicationId = appId,
            fullName = name.trim(),
            guardianName = guardianName.trim(),
            mobile = phone.trim(),
            address = address.trim(),
            idNumberMasked = idNumber.trim(),
            identityDocumentId = identityDocumentId,
            sortOrder = sortOrder,
            createdAt = now,
            updatedAt = now
        )

    private fun OcrRecordEntity.toDomain(): OcrRecordModel = OcrRecordModel(
        ocrId = ocrId,
        applicationId = applicationId,
        partyId = partyId,
        partyType = PartyType.fromCode(partyType),
        documentType = OcrDocumentType.fromCode(documentType),
        documentId = documentId,
        extractedFields = jsonStringToStringMap(extractedFieldsJson),
        ocrStatus = OcrStatus.fromCode(ocrStatus),
        confirmedByUser = confirmedByUser,
        confirmedAt = confirmedAt,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun DocumentEntity.toDomain(): RegistryDocument = RegistryDocument(
        id = documentId,
        userId = uploadedByUserId,
        applicationId = applicationId,
        applicationNumber = applicationNumber,
        partyId = partyId,
        partyType = partyType,
        section = section,
        category = category,
        customCategoryLabel = customCategoryLabel,
        fileName = documentName,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        localFilePath = localStoragePath,
        cloudStoragePath = cloudStoragePath,
        documentStatus = documentStatus,
        verified = verified,
        notes = remarks,
        hasGps = hasGps,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        capturedAtMillis = capturedAtMillis,
        locationLabel = locationLabel,
        createdAtMillis = uploadedAt,
        updatedAtMillis = updatedAt
    )

    private fun RegistryDocument.toEntity(actorUserId: String): DocumentEntity = DocumentEntity(
        documentId = id.ifBlank { UUID.randomUUID().toString() },
        applicationId = applicationId,
        applicationNumber = applicationNumber,
        partyId = partyId,
        partyType = partyType,
        section = section.ifBlank { categoryEnum.defaultSection.code },
        category = category.ifBlank { DocumentCategory.OTHER.code },
        customCategoryLabel = customCategoryLabel,
        documentName = fileName,
        mimeType = mimeType,
        fileSizeBytes = fileSizeBytes,
        localStoragePath = localFilePath,
        cloudStoragePath = cloudStoragePath,
        remarks = notes,
        documentStatus = documentStatus.ifBlank { DocumentWorkflowStatus.UPLOADED.code },
        verified = verified,
        hasGps = hasGps,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        capturedAtMillis = capturedAtMillis,
        locationLabel = locationLabel,
        uploadedByUserId = actorUserId.ifBlank { userId },
        uploadedAt = createdAtMillis,
        updatedAt = updatedAtMillis
    )

    private fun AuditLogEntity.toDomain(): AuditLogModel = AuditLogModel(
        logId = logId,
        userId = userId,
        activityType = AuditActivityType.fromCode(activityType),
        relatedRecordId = relatedRecordId,
        description = description,
        changesSummary = changesSummary,
        timestamp = timestamp
    )

    private fun mapToJsonString(map: Map<String, Any?>): String =
        JSONObject(map.filterValues { it != null }).toString()

    private fun mapListToJsonString(list: List<Map<String, Any?>>): String =
        JSONArray(list.map { JSONObject(it.filterValues { v -> v != null }) }).toString()

    private fun jsonStringToMap(raw: String): Map<String, Any?> {
        if (raw.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Any?>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.opt(k)
                if (v != null && v != JSONObject.NULL) map[k] = v
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun jsonStringToStringMap(raw: String): Map<String, String> =
        jsonStringToMap(raw).mapValues { it.value?.toString() ?: "" }

    private fun jsonStringToMapList(raw: String): List<Map<String, Any?>> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<Map<String, Any?>>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val map = mutableMapOf<String, Any?>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.opt(k)
                    if (v != null && v != JSONObject.NULL) map[k] = v
                }
                result.add(map)
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseStringArray(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it, "") }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
