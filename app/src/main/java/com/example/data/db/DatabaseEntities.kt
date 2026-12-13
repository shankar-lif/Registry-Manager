package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.branding.BrandingConfig

/**
 * Module A: User Management (`users`)
 * Company-controlled accounts with salted password hashes, lockout tracking, and 2FA readiness.
 */
@Entity(
    tableName = "users",
    indices = [
        Index(value = ["userId"], unique = true),
        Index(value = ["status"]),
        Index(value = ["accessLevel"])
    ]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val fullName: String,
    val passwordHash: String,
    val mobile: String = "",
    val email: String = "",
    val status: String = "ACTIVE",
    val accessLevel: String = "STAFF",
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val twoFactorEnabled: Boolean = false,
    val encryptedTotpSecret: String = "",
    val recoveryCodesHashJson: String = "[]",
    val twoFactorRequiredByAdmin: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastLoginAt: Long = 0L
)

/**
 * Module B: Registry Applications (`registry_applications`)
 */
@Entity(
    tableName = "registry_applications",
    indices = [
        Index(value = ["applicationNumber"], unique = true),
        Index(value = ["status"]),
        Index(value = ["district"]),
        Index(value = ["appointmentDate"]),
        Index(value = ["createdByUserId"]),
        Index(value = ["archived"])
    ]
)
data class RegistryApplicationEntity(
    @PrimaryKey val id: String,
    val applicationNumber: String,
    val createdByUserId: String,
    val createdByName: String = "",
    val status: String = "DRAFT",
    val archived: Boolean = false,
    val deedType: String = "Sale Deed (Kewala)",
    val applicantName: String = "",
    val applicantPhone: String = "",
    val district: String = "Patna",
    val mauza: String = "",
    val appointmentDate: String = "",
    val appointmentTime: String = "",
    val registryOfficeName: String = "",
    val applicantDetailsJson: String = "{}",
    val landDetailsJson: String = "{}",
    val valuationDetailsJson: String = "{}",
    val documentChecklistJson: String = "[]",
    val statusHistoryJson: String = "[]",
    val remarks: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Module C: Buyer Management (`buyers`)
 */
@Entity(
    tableName = "buyers",
    foreignKeys = [
        ForeignKey(
            entity = RegistryApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["applicationId"])]
)
data class BuyerEntity(
    @PrimaryKey val buyerId: String,
    val applicationId: String,
    val fullName: String = "",
    val guardianName: String = "",
    val dob: String = "",
    val gender: String = "",
    val mobile: String = "",
    val address: String = "",
    val idType: String = "Aadhaar",
    val aadhaarMasked: String = "",
    val panNumber: String = "",
    val sharePercent: String = "100%",
    val aadhaarOcrRecordId: String = "",
    val panOcrRecordId: String = "",
    val aadhaarFrontConfirmed: Boolean = false,
    val aadhaarBackConfirmed: Boolean = false,
    val panConfirmed: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Module D: Seller Management (`sellers`)
 */
@Entity(
    tableName = "sellers",
    foreignKeys = [
        ForeignKey(
            entity = RegistryApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["applicationId"])]
)
data class SellerEntity(
    @PrimaryKey val sellerId: String,
    val applicationId: String,
    val fullName: String = "",
    val guardianName: String = "",
    val dob: String = "",
    val gender: String = "",
    val mobile: String = "",
    val address: String = "",
    val idType: String = "Aadhaar",
    val aadhaarMasked: String = "",
    val panNumber: String = "",
    val sharePercent: String = "100%",
    val aadhaarOcrRecordId: String = "",
    val panOcrRecordId: String = "",
    val aadhaarFrontConfirmed: Boolean = false,
    val aadhaarBackConfirmed: Boolean = false,
    val panConfirmed: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Module E: Witness Management (`witnesses`)
 */
@Entity(
    tableName = "witnesses",
    foreignKeys = [
        ForeignKey(
            entity = RegistryApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["applicationId"])]
)
data class WitnessEntity(
    @PrimaryKey val witnessId: String,
    val applicationId: String,
    val fullName: String = "",
    val guardianName: String = "",
    val mobile: String = "",
    val address: String = "",
    val idNumberMasked: String = "",
    val identityDocumentId: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Module F: OCR Records (`ocr_records`)
 */
@Entity(
    tableName = "ocr_records",
    foreignKeys = [
        ForeignKey(
            entity = RegistryApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["applicationId"]),
        Index(value = ["partyId"]),
        Index(value = ["documentType"])
    ]
)
data class OcrRecordEntity(
    @PrimaryKey val ocrId: String,
    val applicationId: String,
    val partyId: String,
    val partyType: String,
    val documentType: String,
    val documentId: String = "",
    val extractedFieldsJson: String = "{}",
    val ocrStatus: String = "PENDING",
    val confirmedByUser: Boolean = false,
    val confirmedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Module G: Document Management (`documents`)
 */
@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = RegistryApplicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["applicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["applicationId"]),
        Index(value = ["partyId"]),
        Index(value = ["section"]),
        Index(value = ["category"])
    ]
)
data class DocumentEntity(
    @PrimaryKey val documentId: String,
    val applicationId: String,
    val applicationNumber: String = "",
    val partyId: String = "",
    val partyType: String = "",
    val section: String = "OTHER",
    val category: String = "OTHER",
    val customCategoryLabel: String = "",
    val documentName: String = "",
    val mimeType: String = "image/jpeg",
    val fileSizeBytes: Long = 0L,
    val localStoragePath: String = "",
    val cloudStoragePath: String = "",
    val remarks: String = "",
    val documentStatus: String = "UPLOADED",
    val verified: Boolean = false,
    val hasGps: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val capturedAtMillis: Long = 0L,
    val locationLabel: String = "",
    val uploadedByUserId: String = "",
    val uploadedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Module H: Activity & Audit Logs (`audit_logs`)
 */
@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["activityType"]),
        Index(value = ["relatedRecordId"]),
        Index(value = ["timestamp"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey val logId: String,
    val userId: String,
    val activityType: String,
    val relatedRecordId: String = "",
    val description: String,
    val changesSummary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Module I: Application Settings & Branding (`app_settings`)
 */
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val appName: String = BrandingConfig.DEFAULT_APP_NAME,
    val companyName: String = BrandingConfig.DEFAULT_COMPANY_NAME,
    val proprietorName: String = "Sashi & Company Admin",
    val tagline: String = "Property Deed & Land Registration Consultancy • Bihar",
    val officeAddress: String = "Patna, Bihar",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val licenseNumber: String = "",
    val letterheadTitle: String = "${BrandingConfig.DEFAULT_COMPANY_NAME} — ${BrandingConfig.DEFAULT_APP_NAME}",
    val letterheadSubtitle: String = "Property Deed & Land Registration Management • Bihar",
    val customLogoPath: String = "",
    val customDocumentCategoriesJson: String = "[]",
    val sessionTimeoutMinutes: Int = 30,
    val enforceTwoFactorGlobally: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
