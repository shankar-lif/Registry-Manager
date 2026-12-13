package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE LOWER(userId) = LOWER(:userId) LIMIT 1")
    suspend fun findByUserId(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE accessLevel = 'ADMIN'")
    suspend fun countAdmins(): Int

    @Query("SELECT COUNT(*) FROM users WHERE accessLevel = 'ADMIN' AND status = 'ACTIVE'")
    suspend fun countActiveAdmins(): Int

    @Query("SELECT COUNT(*) FROM users")
    fun observeUserCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET failedAttempts = :attempts, lockedUntilMillis = :lockedUntil, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateLockout(id: String, attempts: Int, lockedUntil: Long, updatedAt: Long)

    @Query("UPDATE users SET failedAttempts = 0, lockedUntilMillis = 0, lastLoginAt = :loginAt, updatedAt = :loginAt WHERE id = :id")
    suspend fun recordSuccessfulLogin(id: String, loginAt: Long)

    @Query("UPDATE users SET passwordHash = :newHash, failedAttempts = 0, lockedUntilMillis = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun resetPassword(id: String, newHash: String, updatedAt: Long)

    @Query("UPDATE users SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long)

    @Query(
        "UPDATE users SET twoFactorEnabled = :enabled, encryptedTotpSecret = :encryptedSecret, " +
            "recoveryCodesHashJson = :recoveryJson, updatedAt = :updatedAt WHERE id = :id"
    )
    suspend fun updateTwoFactor(
        id: String,
        enabled: Boolean,
        encryptedSecret: String,
        recoveryJson: String,
        updatedAt: Long
    )
}

@Dao
interface RegistryApplicationDao {
    @Query("SELECT * FROM registry_applications ORDER BY updatedAt DESC")
    fun observeAllApplications(): Flow<List<RegistryApplicationEntity>>

    @Query("SELECT * FROM registry_applications WHERE id = :appId LIMIT 1")
    suspend fun findById(appId: String): RegistryApplicationEntity?

    @Query("SELECT * FROM registry_applications WHERE applicationNumber = :appNumber LIMIT 1")
    suspend fun findByAppNumber(appNumber: String): RegistryApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApplication(app: RegistryApplicationEntity)

    @Query("UPDATE registry_applications SET status = :status, statusHistoryJson = :historyJson, updatedAt = :updatedAt WHERE id = :appId")
    suspend fun updateStatus(appId: String, status: String, historyJson: String, updatedAt: Long)

    @Query("UPDATE registry_applications SET documentChecklistJson = :checklistJson, updatedAt = :updatedAt WHERE id = :appId")
    suspend fun updateChecklist(appId: String, checklistJson: String, updatedAt: Long)

    @Query("UPDATE registry_applications SET archived = :archived, updatedAt = :updatedAt WHERE id = :appId")
    suspend fun updateArchived(appId: String, archived: Boolean, updatedAt: Long)

    @Query("DELETE FROM registry_applications WHERE id = :appId")
    suspend fun deleteApplicationById(appId: String)
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM buyers ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllBuyers(): Flow<List<BuyerEntity>>

    @Query("SELECT * FROM buyers WHERE applicationId = :appId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getBuyersForApp(appId: String): List<BuyerEntity>

    @Query("SELECT * FROM sellers ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllSellers(): Flow<List<SellerEntity>>

    @Query("SELECT * FROM sellers WHERE applicationId = :appId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getSellersForApp(appId: String): List<SellerEntity>

    @Query("SELECT * FROM witnesses ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllWitnesses(): Flow<List<WitnessEntity>>

    @Query("SELECT * FROM witnesses WHERE applicationId = :appId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getWitnessesForApp(appId: String): List<WitnessEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuyers(buyers: List<BuyerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSellers(sellers: List<SellerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWitnesses(witnesses: List<WitnessEntity>)

    @Query("DELETE FROM buyers WHERE applicationId = :appId")
    suspend fun deleteBuyersForApp(appId: String)

    @Query("DELETE FROM sellers WHERE applicationId = :appId")
    suspend fun deleteSellersForApp(appId: String)

    @Query("DELETE FROM witnesses WHERE applicationId = :appId")
    suspend fun deleteWitnessesForApp(appId: String)

    @Transaction
    suspend fun replacePartiesForApplication(
        appId: String,
        buyers: List<BuyerEntity>,
        sellers: List<SellerEntity>,
        witnesses: List<WitnessEntity>
    ) {
        deleteBuyersForApp(appId)
        deleteSellersForApp(appId)
        deleteWitnessesForApp(appId)
        if (buyers.isNotEmpty()) insertBuyers(buyers)
        if (sellers.isNotEmpty()) insertSellers(sellers)
        if (witnesses.isNotEmpty()) insertWitnesses(witnesses)
    }
}

@Dao
interface OcrRecordDao {
    @Query("SELECT * FROM ocr_records ORDER BY updatedAt DESC")
    fun observeAllOcrRecords(): Flow<List<OcrRecordEntity>>

    @Query("SELECT * FROM ocr_records WHERE applicationId = :appId ORDER BY updatedAt DESC")
    fun observeOcrRecordsForApp(appId: String): Flow<List<OcrRecordEntity>>

    @Query("SELECT * FROM ocr_records WHERE applicationId = :appId")
    suspend fun getOcrRecordsForApp(appId: String): List<OcrRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOcrRecord(record: OcrRecordEntity)

    @Query("DELETE FROM ocr_records WHERE ocrId = :ocrId")
    suspend fun deleteOcrRecord(ocrId: String)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY uploadedAt DESC")
    fun observeAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE applicationId = :appId ORDER BY uploadedAt DESC")
    suspend fun getDocumentsForApp(appId: String): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE documentId = :docId LIMIT 1")
    suspend fun findById(docId: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocument(document: DocumentEntity)

    @Query("UPDATE documents SET verified = :verified, documentStatus = :status, remarks = :remarks, updatedAt = :updatedAt WHERE documentId = :docId")
    suspend fun updateVerification(docId: String, verified: Boolean, status: String, remarks: String, updatedAt: Long)

    @Query("UPDATE documents SET documentStatus = :status, updatedAt = :updatedAt WHERE documentId = :docId")
    suspend fun updateDocumentStatus(docId: String, status: String, updatedAt: Long)

    @Query("DELETE FROM documents WHERE documentId = :docId")
    suspend fun deleteDocumentById(docId: String)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAllLogsSnapshot(): List<AuditLogEntity>
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}
