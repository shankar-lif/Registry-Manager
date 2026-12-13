package com.example.data.model

import com.example.core.branding.BrandingConfig

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AccessLevel(val code: String, val labelEn: String, val labelHi: String) {
    ADMIN("ADMIN", "Administrator", "प्रशासक"),
    STAFF("STAFF", "Staff", "स्टाफ"),
    OPERATOR("OPERATOR", "Data Operator", "ऑपरेटर"),
    VIEWER("VIEWER", "Read-Only Viewer", "दर्शक");

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): AccessLevel =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: STAFF
    }
}

enum class AccountStatus(val code: String, val labelEn: String, val labelHi: String) {
    ACTIVE("ACTIVE", "Active", "सक्रिय"),
    INACTIVE("INACTIVE", "Inactive", "निष्क्रिय");

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): AccountStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class PartyType(val code: String, val labelEn: String, val labelHi: String) {
    BUYER("BUYER", "Buyer", "क्रेता"),
    SELLER("SELLER", "Seller", "विक्रेता"),
    WITNESS("WITNESS", "Witness", "गवाह"),
    APPLICANT("APPLICANT", "Applicant", "आवेदक");

    companion object {
        fun fromCode(raw: String?): PartyType =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: BUYER
    }
}

enum class DocumentSection(val code: String, val labelEn: String, val labelHi: String) {
    AADHAAR("AADHAAR", "Aadhaar Documents", "आधार दस्तावेज़"),
    PAN("PAN", "PAN Documents", "पैन दस्तावेज़"),
    OTHER("OTHER", "Other Documents", "अन्य दस्तावेज़");

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): DocumentSection =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

enum class DocumentWorkflowStatus(val code: String, val labelEn: String, val labelHi: String) {
    NOT_UPLOADED("NOT_UPLOADED", "Not Uploaded", "अपलोड नहीं"),
    UPLOADED("UPLOADED", "Uploaded", "अपलोड किया गया"),
    OCR_PROCESSING("OCR_PROCESSING", "OCR Processing", "ओसीआर प्रगति में"),
    OCR_COMPLETED("OCR_COMPLETED", "OCR Completed", "ओसीआर पूर्ण"),
    VERIFICATION_PENDING("VERIFICATION_PENDING", "Verification Pending", "सत्यापन लंबित"),
    VERIFIED("VERIFIED", "Verified", "सत्यापित"),
    REUPLOAD_REQUIRED("REUPLOAD_REQUIRED", "Re-upload Required", "पुनः अपलोड आवश्यक");

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): DocumentWorkflowStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: UPLOADED
    }
}

enum class OcrDocumentType(val code: String, val labelEn: String, val labelHi: String) {
    AADHAAR_FRONT("AADHAAR_FRONT", "Aadhaar Front", "आधार फ्रंट"),
    AADHAAR_BACK("AADHAAR_BACK", "Aadhaar Back", "आधार बैक"),
    PAN("PAN", "PAN Card", "पैन कार्ड");

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): OcrDocumentType =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AADHAAR_FRONT
    }
}

enum class OcrStatus(val code: String, val labelEn: String) {
    PENDING("PENDING", "Pending"),
    PROCESSING("PROCESSING", "OCR Processing"),
    COMPLETED("COMPLETED", "OCR Completed"),
    FAILED("FAILED", "Failed");

    companion object {
        fun fromCode(raw: String?): OcrStatus =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class AuditActivityType(val code: String, val labelEn: String) {
    USER_LOGIN("USER_LOGIN", "User Login"),
    USER_LOGOUT("USER_LOGOUT", "User Logout"),
    APPLICATION_CREATED("APPLICATION_CREATED", "Application Created"),
    APPLICATION_UPDATED("APPLICATION_UPDATED", "Application Updated"),
    APPLICATION_DELETED("APPLICATION_DELETED", "Application Deleted"),
    STATUS_CHANGED("STATUS_CHANGED", "Status Changed"),
    BUYER_ADDED_UPDATED("BUYER_ADDED_UPDATED", "Buyer Added / Updated"),
    SELLER_ADDED_UPDATED("SELLER_ADDED_UPDATED", "Seller Added / Updated"),
    WITNESS_ADDED_UPDATED("WITNESS_ADDED_UPDATED", "Witness Added / Updated"),
    DOCUMENT_UPLOADED("DOCUMENT_UPLOADED", "Document Uploaded"),
    DOCUMENT_DELETED("DOCUMENT_DELETED", "Document Deleted"),
    OCR_COMPLETED("OCR_COMPLETED", "OCR Completed"),
    USER_CREATED("USER_CREATED", "User Account Created"),
    USER_DEACTIVATED("USER_DEACTIVATED", "User Account Updated / Deactivated"),
    PASSWORD_RESET("PASSWORD_RESET", "Password Reset"),
    SETTINGS_UPDATED("SETTINGS_UPDATED", "Settings / Branding Updated"),
    TWO_FACTOR_UPDATED("TWO_FACTOR_UPDATED", "2FA Configuration Updated");

    companion object {
        fun fromCode(raw: String?): AuditActivityType =
            entries.firstOrNull { it.code == raw } ?: APPLICATION_UPDATED
    }
}

enum class RegistryStatus(
    val code: String,
    val labelEn: String,
    val labelHi: String,
    val terminal: Boolean = false
) {
    DRAFT("DRAFT", "Draft", "ड्राफ्ट"),
    DOCUMENTS_PENDING("DOCUMENTS_PENDING", "Documents Pending", "दस्तावेज़ लंबित"),
    OCR_PENDING("OCR_PENDING", "OCR Pending", "ओसीआर लंबित"),
    UNDER_VERIFICATION("UNDER_VERIFICATION", "Verification Pending", "सत्यापन लंबित"),
    REWORK_REQUIRED("REWORK_REQUIRED", "Rework Required", "सुधार आवश्यक"),
    READY_FOR_REGISTRY("READY_FOR_REGISTRY", "Ready for Registry", "रजिस्ट्री के लिए तैयार"),
    APPOINTMENT_SCHEDULED("APPOINTMENT_SCHEDULED", "Appointment Scheduled", "अपॉइंटमेंट तय"),
    REGISTRY_COMPLETED("REGISTRY_COMPLETED", "Registry Completed", "रजिस्ट्री पूर्ण"),
    FINAL_DEED_UPLOADED("FINAL_DEED_UPLOADED", "Final Deed Uploaded", "अंतिम डीड अपलोड"),
    DELIVERED("DELIVERED", "Delivered", "सुपुर्द"),
    ON_HOLD("ON_HOLD", "On Hold", "होल्ड पर"),
    CLOSED("CLOSED", "Closed", "बंद", terminal = true),
    CANCELLED("CANCELLED", "Cancelled", "रद्द", terminal = true);

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): RegistryStatus =
            entries.firstOrNull { it.code == raw } ?: DRAFT
    }
}

enum class DocumentCategory(
    val code: String,
    val labelEn: String,
    val labelHi: String,
    val requiredByDefault: Boolean,
    val defaultSection: DocumentSection = DocumentSection.OTHER
) {
    AADHAAR_FRONT("AADHAAR_FRONT", "Aadhaar Card (Front)", "आधार कार्ड (फ्रंट)", true, DocumentSection.AADHAAR),
    AADHAAR_BACK("AADHAAR_BACK", "Aadhaar Card (Back)", "आधार कार्ड (बैक)", true, DocumentSection.AADHAAR),
    PAN_CARD("PAN_CARD", "PAN Card", "पैन कार्ड", false, DocumentSection.PAN),
    LAND_OWNERSHIP("LAND_OWNERSHIP", "Land Ownership Documents", "भूमि स्वामित्व दस्तावेज़", true),
    KHATA_KHESRA_PARCHA("KHATA_KHESRA_PARCHA", "Khata / Khesra / Jamabandi Records", "खाता / खेसरा / जमाबंदी", true),
    SALE_DEED_DRAFT("SALE_DEED_DRAFT", "Sale Deed / Draft Deed", "डीड ड्राफ्ट / क्रय पत्र", true),
    PREVIOUS_REGISTRY("PREVIOUS_REGISTRY", "Previous Registry Papers", "पूर्व रजिस्ट्री दस्तावेज़", false),
    TAX_RECEIPT("TAX_RECEIPT", "Tax Receipt / LPC / Mutation", "लगान रसीद / एलपीसी", true),
    PROPERTY_PHOTO("PROPERTY_PHOTO", "Property Photographs (GPS)", "जीपीएस संपत्ति फोटो", true),
    SITE_MAP("SITE_MAP", "Site Map / Property Sketch", "साइट मैप / नक्शा", false),
    AFFIDAVIT("AFFIDAVIT", "Affidavits / Declarations", "शपथ पत्र / घोषणा", false),
    STAMP_CHALLAN("STAMP_CHALLAN", "Payment / e-Stamp Challan Proof", "ई-स्टाम्प / भुगतान रसीद", true),
    WITNESS_ID("WITNESS_ID", "Witness Identity Proofs", "गवाह पहचान पत्र", true),
    FINAL_REGISTERED_DEED("FINAL_REGISTERED_DEED", "Final Registered Deed", "अंतिम पंजीकृत डीड", false),
    OTHER("OTHER", "Miscellaneous Documents", "अन्य दस्तावेज़", false);

    fun displayLabel(lang: String): String = if (lang == "hi") labelHi else labelEn

    companion object {
        fun fromCode(raw: String?): DocumentCategory =
            entries.firstOrNull { it.code == raw } ?: OTHER

        fun otherDocumentCategories(): List<DocumentCategory> = entries.filter {
            it.defaultSection == DocumentSection.OTHER
        }
    }
}

object BiharReferenceData {
    const val PAN_MANDATORY_THRESHOLD_INR: Double = 1_000_000.0 // ₹10,00,000

    val districts: List<String> = listOf(
        "Araria", "Arwal", "Aurangabad", "Banka", "Begusarai", "Bhagalpur",
        "Bhojpur", "Buxar", "Darbhanga", "East Champaran", "Gaya", "Gopalganj",
        "Jamui", "Jehanabad", "Kaimur", "Katihar", "Khagaria", "Kishanganj",
        "Lakhisarai", "Madhepura", "Madhubani", "Munger", "Muzaffarpur", "Nalanda",
        "Nawada", "Patna", "Purnia", "Rohtas", "Saharsa", "Samastipur",
        "Saran", "Sheikhpura", "Sheohar", "Sitamarhi", "Siwan", "Supaul",
        "Vaishali", "West Champaran"
    )

    val deedTypes: List<String> = listOf(
        "Sale Deed (Kewala)",
        "Gift Deed (Danpatra)",
        "Partition Deed (Batwara)",
        "Lease Deed (Patta)",
        "Agreement to Sell (Mahada)",
        "Mortgage Deed (Rehan)",
        "Power of Attorney (Mukhtarnama)"
    )

    val rakbaUnits: List<String> = listOf(
        "Decimal", "Katha", "Dhur", "Sq. Ft.", "Acre", "Hectare"
    )

    val landCategories: List<String> = listOf(
        "Residential (Awasiya)",
        "Commercial (Vyavasayik)",
        "Agricultural (Krishi)",
        "Developing / Main Road",
        "Industrial"
    )

    val paymentModes: List<String> = listOf(
        "RTGS / NEFT", "Bank Draft (DD)", "Cheque", "UPI / IMPS", "Mixed"
    )

    fun defaultChecklist(): List<ChecklistItem> = listOf(
        DocumentCategory.AADHAAR_FRONT,
        DocumentCategory.AADHAAR_BACK,
        DocumentCategory.PAN_CARD,
        DocumentCategory.LAND_OWNERSHIP,
        DocumentCategory.KHATA_KHESRA_PARCHA,
        DocumentCategory.SALE_DEED_DRAFT,
        DocumentCategory.TAX_RECEIPT,
        DocumentCategory.STAMP_CHALLAN,
        DocumentCategory.PROPERTY_PHOTO,
        DocumentCategory.WITNESS_ID,
        DocumentCategory.FINAL_REGISTERED_DEED
    ).map { cat ->
        ChecklistItem(
            code = cat.code,
            label = cat.labelEn,
            required = cat.requiredByDefault,
            uploaded = false,
            verified = false,
            fileCount = 0L
        )
    }

    fun isPanMandatoryForAmount(transactionAmountInr: Double): Boolean =
        transactionAmountInr >= PAN_MANDATORY_THRESHOLD_INR
}

data class UserAccount(
    val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val email: String = "",
    val status: AccountStatus = AccountStatus.ACTIVE,
    val accessLevel: AccessLevel = AccessLevel.STAFF,
    val twoFactorEnabled: Boolean = false,
    val twoFactorRequiredByAdmin: Boolean = false,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val lastLoginAt: Long = 0L
) {
    val isAdmin: Boolean get() = accessLevel == AccessLevel.ADMIN
    val isActive: Boolean get() = status == AccountStatus.ACTIVE
    val canEditApplications: Boolean
        get() = accessLevel == AccessLevel.ADMIN || accessLevel == AccessLevel.STAFF || accessLevel == AccessLevel.OPERATOR
}

data class OwnerProfile(
    val id: String = "1",
    val userId: String = "",
    val role: String = "ADMIN",
    val businessName: String = BrandingConfig.DEFAULT_COMPANY_NAME,
    val proprietorName: String = "Sashi & Company Admin",
    val email: String = "",
    val phone: String = "",
    val officeAddress: String = "Patna, Bihar",
    val licenseNumber: String = "",
    val letterheadTitle: String = "${BrandingConfig.DEFAULT_COMPANY_NAME} — ${BrandingConfig.DEFAULT_APP_NAME}",
    val letterheadSubtitle: String = "Property Deed & Land Registration Management • Bihar",
    val languageCode: String = "en"
)

data class PartyMember(
    val partyId: String = "",
    val name: String = "",
    val guardianName: String = "",
    val dob: String = "",
    val gender: String = "",
    val phone: String = "",
    val idType: String = "Aadhaar",
    val idNumber: String = "",       // Masked Aadhaar e.g. XXXX-XXXX-1234
    val panNumber: String = "",      // Validated PAN e.g. ABCDE1234F
    val address: String = "",
    val sharePercent: String = "100%",
    val aadhaarOcrRecordId: String = "",
    val panOcrRecordId: String = "",
    val aadhaarFrontConfirmed: Boolean = false,
    val aadhaarBackConfirmed: Boolean = false,
    val panConfirmed: Boolean = false
) {
    val isAadhaarComplete: Boolean
        get() = (aadhaarFrontConfirmed || aadhaarOcrRecordId.isNotBlank()) && name.isNotBlank()

    val isPanComplete: Boolean
        get() = (panConfirmed || panOcrRecordId.isNotBlank()) && panNumber.isNotBlank()

    fun toMap(): Map<String, Any> = mapOf(
        "partyId" to partyId,
        "name" to name.trim().take(120),
        "guardianName" to guardianName.trim().take(120),
        "dob" to dob.trim().take(30),
        "gender" to gender.trim().take(20),
        "phone" to phone.trim().take(30),
        "idType" to idType.trim().take(40),
        "idNumber" to idNumber.trim().take(50),
        "panNumber" to panNumber.trim().take(20),
        "address" to address.trim().take(260),
        "sharePercent" to sharePercent.trim().take(20),
        "aadhaarOcrRecordId" to aadhaarOcrRecordId,
        "panOcrRecordId" to panOcrRecordId,
        "aadhaarFrontConfirmed" to aadhaarFrontConfirmed,
        "aadhaarBackConfirmed" to aadhaarBackConfirmed,
        "panConfirmed" to panConfirmed
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): PartyMember = PartyMember(
            partyId = map["partyId"] as? String ?: "",
            name = map["name"] as? String ?: "",
            guardianName = map["guardianName"] as? String ?: "",
            dob = map["dob"] as? String ?: "",
            gender = map["gender"] as? String ?: "",
            phone = map["phone"] as? String ?: "",
            idType = map["idType"] as? String ?: "Aadhaar",
            idNumber = map["idNumber"] as? String ?: "",
            panNumber = map["panNumber"] as? String ?: "",
            address = map["address"] as? String ?: "",
            sharePercent = map["sharePercent"] as? String ?: "100%",
            aadhaarOcrRecordId = map["aadhaarOcrRecordId"] as? String ?: "",
            panOcrRecordId = map["panOcrRecordId"] as? String ?: "",
            aadhaarFrontConfirmed = map["aadhaarFrontConfirmed"] as? Boolean ?: false,
            aadhaarBackConfirmed = map["aadhaarBackConfirmed"] as? Boolean ?: false,
            panConfirmed = map["panConfirmed"] as? Boolean ?: false
        )
    }
}

data class WitnessInfo(
    val witnessId: String = "",
    val name: String = "",
    val guardianName: String = "",
    val phone: String = "",
    val idNumber: String = "",
    val address: String = "",
    val identityDocumentId: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "witnessId" to witnessId,
        "name" to name.trim().take(120),
        "guardianName" to guardianName.trim().take(120),
        "phone" to phone.trim().take(30),
        "idNumber" to idNumber.trim().take(50),
        "address" to address.trim().take(240),
        "identityDocumentId" to identityDocumentId
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): WitnessInfo = WitnessInfo(
            witnessId = map["witnessId"] as? String ?: "",
            name = map["name"] as? String ?: "",
            guardianName = map["guardianName"] as? String ?: "",
            phone = map["phone"] as? String ?: "",
            idNumber = map["idNumber"] as? String ?: "",
            address = map["address"] as? String ?: "",
            identityDocumentId = map["identityDocumentId"] as? String ?: ""
        )
    }
}

data class ChecklistItem(
    val code: String = "",
    val label: String = "",
    val required: Boolean = true,
    val uploaded: Boolean = false,
    val verified: Boolean = false,
    val fileCount: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "code" to code.take(60),
        "label" to label.take(120),
        "required" to required,
        "uploaded" to uploaded,
        "verified" to verified,
        "fileCount" to fileCount.coerceAtLeast(0L)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): ChecklistItem = ChecklistItem(
            code = map["code"] as? String ?: "",
            label = map["label"] as? String ?: "",
            required = map["required"] as? Boolean ?: true,
            uploaded = map["uploaded"] as? Boolean ?: false,
            verified = map["verified"] as? Boolean ?: false,
            fileCount = (map["fileCount"] as? Number)?.toLong() ?: 0L
        )
    }
}

data class StatusHistoryEntry(
    val status: String = RegistryStatus.DRAFT.code,
    val remarks: String = "",
    val changedAtMillis: Long = 0L,
    val changedBy: String = "Admin"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "status" to status.take(40),
        "remarks" to remarks.trim().take(300),
        "changedAtMillis" to changedAtMillis.coerceAtLeast(0L),
        "changedBy" to changedBy.trim().take(80)
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): StatusHistoryEntry = StatusHistoryEntry(
            status = map["status"] as? String ?: RegistryStatus.DRAFT.code,
            remarks = map["remarks"] as? String ?: "",
            changedAtMillis = (map["changedAtMillis"] as? Number)?.toLong() ?: 0L,
            changedBy = map["changedBy"] as? String ?: "Admin"
        )
    }
}

data class OcrRecordModel(
    val ocrId: String = "",
    val applicationId: String = "",
    val partyId: String = "",
    val partyType: PartyType = PartyType.BUYER,
    val documentType: OcrDocumentType = OcrDocumentType.AADHAAR_FRONT,
    val documentId: String = "",
    val extractedFields: Map<String, String> = emptyMap(),
    val ocrStatus: OcrStatus = OcrStatus.PENDING,
    val confirmedByUser: Boolean = false,
    val confirmedAt: Long = 0L,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

data class AuditLogModel(
    val logId: String = "",
    val userId: String = "",
    val activityType: AuditActivityType = AuditActivityType.APPLICATION_UPDATED,
    val relatedRecordId: String = "",
    val description: String = "",
    val changesSummary: String = "",
    val timestamp: Long = 0L
)

data class RegistryApplication(
    val id: String = "",
    val userId: String = "",
    val createdByName: String = "",
    val applicationNumber: String = "",
    val status: String = RegistryStatus.DRAFT.code,
    val archived: Boolean = false,
    val deedType: String = "Sale Deed (Kewala)",
    val applicantName: String = "",
    val applicantPhone: String = "",
    val district: String = "Patna",
    val mauza: String = "",
    val appointmentDate: String = "",
    val appointmentTime: String = "",
    val registryOfficeName: String = "",
    val applicantDetails: Map<String, Any?> = emptyMap(),
    val landDetails: Map<String, Any?> = emptyMap(),
    val valuationDetails: Map<String, Any?> = emptyMap(),
    val buyers: List<Map<String, Any?>> = emptyList(),
    val sellers: List<Map<String, Any?>> = emptyList(),
    val witnesses: List<Map<String, Any?>> = emptyList(),
    val documentChecklist: List<Map<String, Any?>> = emptyList(),
    val statusHistory: List<Map<String, Any?>> = emptyList(),
    val remarks: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val statusEnum: RegistryStatus get() = RegistryStatus.fromCode(status)

    val applicantGuardianName: String get() = applicantDetails["guardianName"] as? String ?: ""
    val applicantEmail: String get() = applicantDetails["email"] as? String ?: ""
    val applicantAadhaarLast4: String get() = applicantDetails["aadhaarLast4"] as? String ?: ""
    val applicantPan: String get() = applicantDetails["pan"] as? String ?: ""
    val applicantAddress: String get() = applicantDetails["address"] as? String ?: ""

    val subdivision: String get() = landDetails["subdivision"] as? String ?: ""
    val anchal: String get() = landDetails["anchal"] as? String ?: ""
    val thanaName: String get() = landDetails["thanaName"] as? String ?: ""
    val thanaNumber: String get() = landDetails["thanaNumber"] as? String ?: ""
    val khataNumber: String get() = landDetails["khataNumber"] as? String ?: ""
    val khesraNumber: String get() = landDetails["khesraNumber"] as? String ?: ""
    val jamabandiNumber: String get() = landDetails["jamabandiNumber"] as? String ?: ""
    val rakbaArea: String get() = landDetails["rakbaArea"] as? String ?: ""
    val rakbaUnit: String get() = landDetails["rakbaUnit"] as? String ?: "Decimal"
    val landCategory: String get() = landDetails["landCategory"] as? String ?: "Residential (Awasiya)"
    val propertyAddress: String get() = landDetails["propertyAddress"] as? String ?: ""
    val boundaryNorth: String get() = landDetails["boundaryNorth"] as? String ?: ""
    val boundarySouth: String get() = landDetails["boundarySouth"] as? String ?: ""
    val boundaryEast: String get() = landDetails["boundaryEast"] as? String ?: ""
    val boundaryWest: String get() = landDetails["boundaryWest"] as? String ?: ""

    val circleRateValue: Double get() = (valuationDetails["circleRateValue"] as? Number)?.toDouble() ?: 0.0
    val considerationAmount: Double get() = (valuationDetails["considerationAmount"] as? Number)?.toDouble() ?: 0.0
    val stampDutyAmount: Double get() = (valuationDetails["stampDutyAmount"] as? Number)?.toDouble() ?: 0.0
    val registrationFeeAmount: Double get() = (valuationDetails["registrationFeeAmount"] as? Number)?.toDouble() ?: 0.0
    val paymentMode: String get() = valuationDetails["paymentMode"] as? String ?: "RTGS / NEFT"
    val paymentReference: String get() = valuationDetails["paymentReference"] as? String ?: ""
    val paymentDate: String get() = valuationDetails["paymentDate"] as? String ?: ""
    val registryOfficeDistrict: String get() = valuationDetails["registryOfficeDistrict"] as? String ?: district
    val tokenNumber: String get() = valuationDetails["tokenNumber"] as? String ?: ""
    val deedWriterName: String get() = valuationDetails["deedWriterName"] as? String ?: ""
    val appointmentNotes: String get() = valuationDetails["appointmentNotes"] as? String ?: ""

    /**
     * PAN is conditionally mandatory based STRICTLY on transaction/consideration amount (>= ₹10,00,000),
     * NOT on circle rate or estimated valuation.
     */
    val isPanMandatory: Boolean get() = BiharReferenceData.isPanMandatoryForAmount(considerationAmount)

    val buyerList: List<PartyMember> get() = buyers.map { PartyMember.fromMap(it) }
    val sellerList: List<PartyMember> get() = sellers.map { PartyMember.fromMap(it) }
    val witnessList: List<WitnessInfo> get() = witnesses.map { WitnessInfo.fromMap(it) }
    val checklistItems: List<ChecklistItem>
        get() = if (documentChecklist.isEmpty()) BiharReferenceData.defaultChecklist()
        else documentChecklist.map { ChecklistItem.fromMap(it) }
    val historyEntries: List<StatusHistoryEntry>
        get() = statusHistory.map { StatusHistoryEntry.fromMap(it) }
            .sortedByDescending { it.changedAtMillis }

    val pendingDocsCount: Int
        get() = checklistItems.count { it.required && !it.uploaded }

    val verifiedDocsCount: Int
        get() = checklistItems.count { it.verified }
}

data class RegistryDocument(
    val id: String = "",
    val userId: String = "",
    val applicationId: String = "",
    val applicationNumber: String = "",
    val partyId: String = "",
    val partyType: String = "",
    val section: String = DocumentSection.OTHER.code,
    val category: String = DocumentCategory.OTHER.code,
    val customCategoryLabel: String = "",
    val fileName: String = "",
    val mimeType: String = "image/jpeg",
    val fileSizeBytes: Long = 0L,
    val localFilePath: String = "",
    val cloudStoragePath: String = "",
    val documentStatus: String = DocumentWorkflowStatus.UPLOADED.code,
    val verified: Boolean = false,
    val notes: String = "",
    val hasGps: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val capturedAtMillis: Long = 0L,
    val locationLabel: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val categoryEnum: DocumentCategory get() = DocumentCategory.fromCode(category)
    val sectionEnum: DocumentSection get() = DocumentSection.fromCode(section)
    val statusEnum: DocumentWorkflowStatus get() = DocumentWorkflowStatus.fromCode(documentStatus)
    val isPdf: Boolean get() = mimeType.equals("application/pdf", ignoreCase = true)
    fun categoryDisplayLabel(lang: String): String =
        customCategoryLabel.ifBlank { categoryEnum.displayLabel(lang) }
}

data class SubmissionValidationResult(
    val isValid: Boolean,
    val isPanRequired: Boolean,
    val errors: List<String>
)

/**
 * Dynamic validation engine for final submission:
 * - Mandatory Aadhaar upload + OCR confirmation for every Buyer and Seller
 * - Conditional mandatory PAN upload + OCR confirmation when considerationAmount >= ₹10,00,000
 */
object RegistryComplianceValidator {
    fun validateForFinalSubmission(
        application: RegistryApplication,
        ocrRecords: List<OcrRecordModel>,
        documents: List<RegistryDocument>
    ): SubmissionValidationResult {
        val errors = mutableListOf<String>()
        val panRequired = application.isPanMandatory

        if (application.applicantName.isBlank()) {
            errors.add("Applicant full name is required.")
        }
        val buyers = application.buyerList.filter { it.name.isNotBlank() || it.partyId.isNotBlank() }
        val sellers = application.sellerList.filter { it.name.isNotBlank() || it.partyId.isNotBlank() }

        if (buyers.isEmpty()) {
            errors.add("At least one Buyer is required before final submission.")
        }
        if (sellers.isEmpty()) {
            errors.add("At least one Seller is required before final submission.")
        }

        fun checkParty(party: PartyMember, roleLabel: String, idx: Int) {
            val label = party.name.ifBlank { "$roleLabel ${idx + 1}" }
            val partyOcr = ocrRecords.filter { it.partyId == party.partyId && party.partyId.isNotBlank() }
            val partyDocs = documents.filter { it.partyId == party.partyId && party.partyId.isNotBlank() }

            val hasAadhaarFrontConfirmed = party.aadhaarFrontConfirmed ||
                partyOcr.any { it.documentType == OcrDocumentType.AADHAAR_FRONT && it.confirmedByUser }
            val hasAadhaarBackConfirmed = party.aadhaarBackConfirmed ||
                partyOcr.any { it.documentType == OcrDocumentType.AADHAAR_BACK && it.confirmedByUser }
            val hasAadhaarDoc = partyDocs.any { it.sectionEnum == DocumentSection.AADHAAR }

            if (!hasAadhaarFrontConfirmed && !hasAadhaarDoc) {
                errors.add("$roleLabel '$label': Aadhaar Front upload & OCR confirmation is mandatory.")
            } else if (!hasAadhaarFrontConfirmed) {
                errors.add("$roleLabel '$label': Aadhaar Front OCR review/confirmation is pending.")
            }
            if (!hasAadhaarBackConfirmed) {
                errors.add("$roleLabel '$label': Aadhaar Back upload & OCR confirmation is mandatory.")
            }

            if (panRequired) {
                val hasPanConfirmed = party.panConfirmed ||
                    partyOcr.any { it.documentType == OcrDocumentType.PAN && it.confirmedByUser }
                if (!hasPanConfirmed || party.panNumber.isBlank()) {
                    errors.add(
                        "$roleLabel '$label': PAN Card upload & OCR confirmation is mandatory because transaction value is ₹10,00,000 or more."
                    )
                }
            }
        }

        buyers.forEachIndexed { idx, buyer -> checkParty(buyer, "Buyer", idx) }
        sellers.forEachIndexed { idx, seller -> checkParty(seller, "Seller", idx) }

        return SubmissionValidationResult(
            isValid = errors.isEmpty(),
            isPanRequired = panRequired,
            errors = errors
        )
    }
}
