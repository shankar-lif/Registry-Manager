package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.branding.BrandingConfig
import com.example.data.model.AccessLevel
import com.example.data.model.AccountStatus
import com.example.data.model.AuditLogModel
import com.example.data.model.ChecklistItem
import com.example.data.model.DocumentSection
import com.example.data.model.DocumentWorkflowStatus
import com.example.data.model.OcrRecordModel
import com.example.data.model.PartyMember
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryDocument
import com.example.data.model.RegistryStatus
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.RegistryDataRepository
import com.example.data.repository.TwoFactorSetupBundle
import com.example.data.storage.DocumentStorageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DashboardMetrics(
    val total: Int = 0,
    val draft: Int = 0,
    val pendingApplications: Int = 0,
    val pendingDocuments: Int = 0,
    val ocrPending: Int = 0,
    val underVerification: Int = 0,
    val readyForRegistry: Int = 0,
    val upcomingAppointments: Int = 0,
    val completed: Int = 0,
    val cancelled: Int = 0
)

data class AnalyticsSnapshot(
    val byStatus: List<Pair<RegistryStatus, Int>> = emptyList(),
    val monthlyCounts: List<Pair<String, Int>> = emptyList(),
    val yearlyCounts: List<Pair<String, Int>> = emptyList(),
    val byRegistryOffice: List<Pair<String, Int>> = emptyList(),
    val byUser: List<Pair<String, Int>> = emptyList(),
    val totalDocuments: Int = 0,
    val aadhaarDocs: Int = 0,
    val panDocs: Int = 0,
    val otherDocs: Int = 0,
    val verifiedDocs: Int = 0,
    val confirmedOcrCount: Int = 0,
    val totalConsiderationVolume: Double = 0.0
)

class RegistryViewModel(
    private val repository: RegistryDataRepository,
    private val storageManager: DocumentStorageManager,
    val currentUser: UserAccount
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val brandingState: StateFlow<BrandingConfig> = repository.observeBrandingConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BrandingConfig())

    val usersState: StateFlow<List<UserAccount>> = repository.observeUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val applicationsState: StateFlow<UiState<List<RegistryApplication>>> =
        repository.observeApplications()
            .map<List<RegistryApplication>, UiState<List<RegistryApplication>>> { UiState.Success(it) }
            .catch { err -> emit(UiState.Error(err.localizedMessage ?: "Failed to load applications")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val documentsState: StateFlow<UiState<List<RegistryDocument>>> =
        repository.observeDocuments()
            .map<List<RegistryDocument>, UiState<List<RegistryDocument>>> { UiState.Success(it) }
            .catch { err -> emit(UiState.Error(err.localizedMessage ?: "Failed to load documents")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ocrRecordsState: StateFlow<List<OcrRecordModel>> = repository.observeOcrRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogsState: StateFlow<List<AuditLogModel>> = repository.observeAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun computeMetrics(
        applications: List<RegistryApplication>,
        ocrRecords: List<OcrRecordModel>
    ): DashboardMetrics {
        val active = applications.filterNot { it.archived }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val ocrByApp = ocrRecords.groupBy { it.applicationId }

        val ocrPendingCount = active.count { app ->
            if (app.statusEnum.terminal) return@count false
            if (app.statusEnum == RegistryStatus.OCR_PENDING) return@count true
            val parties = app.buyerList + app.sellerList
            val appOcr = ocrByApp[app.id].orEmpty()
            parties.any { party ->
                val confirmedAadhaar = party.aadhaarFrontConfirmed ||
                    appOcr.any { it.partyId == party.partyId && it.confirmedByUser }
                !confirmedAadhaar || (app.isPanMandatory && !party.panConfirmed)
            }
        }

        val completedStatuses = setOf(
            RegistryStatus.REGISTRY_COMPLETED,
            RegistryStatus.FINAL_DEED_UPLOADED,
            RegistryStatus.DELIVERED,
            RegistryStatus.CLOSED
        )

        return DashboardMetrics(
            total = active.size,
            draft = active.count { it.statusEnum == RegistryStatus.DRAFT },
            pendingApplications = active.count {
                !it.statusEnum.terminal && it.statusEnum !in completedStatuses
            },
            pendingDocuments = active.count {
                it.statusEnum == RegistryStatus.DOCUMENTS_PENDING ||
                    (it.pendingDocsCount > 0 && !it.statusEnum.terminal)
            },
            ocrPending = ocrPendingCount,
            underVerification = active.count {
                it.statusEnum == RegistryStatus.UNDER_VERIFICATION ||
                    it.statusEnum == RegistryStatus.REWORK_REQUIRED ||
                    it.statusEnum == RegistryStatus.ON_HOLD
            },
            readyForRegistry = active.count { it.statusEnum == RegistryStatus.READY_FOR_REGISTRY },
            upcomingAppointments = active.count {
                it.appointmentDate.isNotBlank() &&
                    it.appointmentDate >= today &&
                    !it.statusEnum.terminal
            },
            completed = active.count { it.statusEnum in completedStatuses },
            cancelled = active.count { it.statusEnum == RegistryStatus.CANCELLED }
        )
    }

    fun computeAnalytics(
        applications: List<RegistryApplication>,
        documents: List<RegistryDocument>,
        ocrRecords: List<OcrRecordModel>
    ): AnalyticsSnapshot {
        val active = applications.filterNot { it.archived }
        val monthFmt = SimpleDateFormat("MMM yyyy", Locale.US)
        val yearFmt = SimpleDateFormat("yyyy", Locale.US)

        val byStatus = RegistryStatus.entries
            .map { st -> st to active.count { it.statusEnum == st } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }

        val monthly = active
            .groupBy { monthFmt.format(Date(it.createdAtMillis)) }
            .map { it.key to it.value.size }
            .take(6)

        val yearly = active
            .groupBy { yearFmt.format(Date(it.createdAtMillis)) }
            .map { it.key to it.value.size }
            .sortedByDescending { it.first }

        val byOffice = active
            .groupBy { it.registryOfficeName.ifBlank { "${it.district} SRO (Unassigned)" } }
            .map { it.key to it.value.size }
            .sortedByDescending { it.second }
            .take(8)

        val byUser = active
            .groupBy { it.createdByName.ifBlank { it.userId.ifBlank { "Admin" } } }
            .map { it.key to it.value.size }
            .sortedByDescending { it.second }

        return AnalyticsSnapshot(
            byStatus = byStatus,
            monthlyCounts = monthly,
            yearlyCounts = yearly,
            byRegistryOffice = byOffice,
            byUser = byUser,
            totalDocuments = documents.size,
            aadhaarDocs = documents.count { it.sectionEnum == DocumentSection.AADHAAR },
            panDocs = documents.count { it.sectionEnum == DocumentSection.PAN },
            otherDocs = documents.count { it.sectionEnum == DocumentSection.OTHER },
            verifiedDocs = documents.count { it.verified || it.statusEnum == DocumentWorkflowStatus.VERIFIED },
            confirmedOcrCount = ocrRecords.count { it.confirmedByUser },
            totalConsiderationVolume = active.sumOf { it.considerationAmount }
        )
    }

    // -------------------------------------------------------------------------
    // Applications CRUD
    // -------------------------------------------------------------------------

    fun createApplication(
        application: RegistryApplication,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createApplication(currentUser.userId, currentUser.fullName, application)
            _isBusy.value = false
            res.onSuccess { appId ->
                _statusMessage.value = "Application saved to database"
                onComplete(appId)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to save application"
            }
        }
    }

    fun updateApplication(
        application: RegistryApplication,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateApplication(currentUser.userId, application)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Application updated"
                onComplete()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to update application"
            }
        }
    }

    fun updateApplicationStatus(
        application: RegistryApplication,
        newStatus: RegistryStatus,
        remarks: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateApplicationStatus(
                actorUserId = currentUser.userId,
                actorName = currentUser.fullName,
                application = application,
                newStatus = newStatus,
                remarks = remarks
            )
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Status updated to ${newStatus.labelEn}"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Unable to update status"
            }
        }
    }

    fun updateChecklist(applicationId: String, checklist: List<ChecklistItem>) {
        viewModelScope.launch {
            repository.updateChecklist(currentUser.userId, applicationId, checklist)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Checklist update failed" }
        }
    }

    fun setArchived(applicationId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.setArchived(currentUser.userId, applicationId, archived)
                .onSuccess {
                    _statusMessage.value = if (archived) "Application archived" else "Application restored"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Archive update failed" }
        }
    }

    fun deleteApplication(applicationId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteApplication(currentUser.userId, applicationId)
            _isBusy.value = false
            res.onSuccess { localPaths ->
                localPaths.forEach { storageManager.deleteLocalFile(it) }
                _statusMessage.value = "Application & linked records deleted"
                onDeleted()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Delete failed"
            }
        }
    }

    // -------------------------------------------------------------------------
    // Documents & OCR CRUD
    // -------------------------------------------------------------------------

    fun addDocument(
        document: RegistryDocument,
        parentApplication: RegistryApplication?,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addDocument(currentUser.userId, document, parentApplication)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Document saved (${document.fileName})"
                onComplete()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to save document"
            }
        }
    }

    fun saveConfirmedOcr(
        record: OcrRecordModel,
        linkedDocument: RegistryDocument?,
        updatedParty: PartyMember?,
        onSaved: (OcrRecordModel) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveConfirmedOcrRecord(
                actorUserId = currentUser.userId,
                record = record,
                linkedDocument = linkedDocument,
                updatedParty = updatedParty
            )
            _isBusy.value = false
            res.onSuccess { saved ->
                _statusMessage.value = "${record.documentType.labelEn} OCR confirmed & linked"
                onSaved(saved)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to save OCR record"
            }
        }
    }

    fun updateDocumentWorkflow(
        documentId: String,
        verified: Boolean,
        status: DocumentWorkflowStatus,
        notes: String
    ) {
        viewModelScope.launch {
            repository.updateDocumentVerification(currentUser.userId, documentId, verified, status, notes)
                .onSuccess { _statusMessage.value = "Document status: ${status.labelEn}" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update document" }
        }
    }

    fun deleteDocument(documentId: String) {
        viewModelScope.launch {
            repository.deleteDocument(currentUser.userId, documentId)
                .onSuccess { path ->
                    if (!path.isNullOrBlank()) storageManager.deleteLocalFile(path)
                    _statusMessage.value = "Document deleted"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete document" }
        }
    }

    // -------------------------------------------------------------------------
    // Admin User Management & 2FA
    // -------------------------------------------------------------------------

    fun createUser(
        newUserId: String,
        fullName: String,
        initialPassword: String,
        mobile: String,
        email: String,
        accessLevel: AccessLevel,
        requireTwoFactor: Boolean,
        onResult: (Result<UserAccount>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createUserByAdmin(
                actorUserId = currentUser.userId,
                newUserId = newUserId,
                fullName = fullName,
                initialPassword = initialPassword,
                mobile = mobile,
                email = email,
                accessLevel = accessLevel,
                requireTwoFactor = requireTwoFactor
            )
            _isBusy.value = false
            res.onSuccess { _statusMessage.value = "User '${it.userId}' created" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to create user" }
            onResult(res)
        }
    }

    fun updateUser(
        targetId: String,
        fullName: String,
        mobile: String,
        email: String,
        accessLevel: AccessLevel,
        status: AccountStatus,
        requireTwoFactor: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateUserByAdmin(
                actorUserId = currentUser.userId,
                targetId = targetId,
                fullName = fullName,
                mobile = mobile,
                email = email,
                accessLevel = accessLevel,
                status = status,
                requireTwoFactor = requireTwoFactor
            )
            _isBusy.value = false
            res.onSuccess { _statusMessage.value = "User account updated" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
            onResult(res)
        }
    }

    fun resetUserPassword(targetId: String, newPassword: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resetUserPasswordByAdmin(currentUser.userId, targetId, newPassword)
            _isBusy.value = false
            res.onSuccess { _statusMessage.value = "Password reset successfully" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Password reset failed" }
            onResult(res)
        }
    }

    fun prepareTwoFactor(): TwoFactorSetupBundle =
        repository.prepareTwoFactorSetup(currentUser.userId, brandingState.value)

    fun enableTwoFactor(
        targetId: String,
        secret: String,
        code: String,
        recoveryCodes: List<String>,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.enableTwoFactorForUser(currentUser.userId, targetId, secret, code, recoveryCodes)
            _isBusy.value = false
            res.onSuccess { _statusMessage.value = "Google Authenticator 2FA enabled" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "2FA verification failed" }
            onResult(res)
        }
    }

    fun disableTwoFactor(targetId: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.disableTwoFactorForUser(currentUser.userId, targetId)
            _isBusy.value = false
            res.onSuccess { _statusMessage.value = "2FA disabled" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to disable 2FA" }
            onResult(res)
        }
    }

    // -------------------------------------------------------------------------
    // Centralized Branding & Backup Restore
    // -------------------------------------------------------------------------

    fun saveBrandingConfig(config: BrandingConfig, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveBrandingConfig(currentUser.userId, config)
            _isBusy.value = false
            res.onSuccess {
                _statusMessage.value = "Company branding & settings updated"
                onSaved()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to save settings"
            }
        }
    }

    fun restoreApplications(apps: List<RegistryApplication>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.restoreApplications(currentUser.userId, currentUser.fullName, apps)
            _isBusy.value = false
            res.onSuccess { count ->
                _statusMessage.value = "Restored $count application(s) from backup"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Restore failed"
            }
        }
    }
}
