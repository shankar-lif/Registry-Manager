package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.branding.LocalBranding
import com.example.core.i18n.LocalLanguageCode
import com.example.core.i18n.tr
import com.example.data.export.ExportManager
import com.example.data.location.LocationHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentSection
import com.example.data.model.DocumentWorkflowStatus
import com.example.data.model.OcrDocumentType
import com.example.data.model.OcrRecordModel
import com.example.data.model.PartyMember
import com.example.data.model.PartyType
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryComplianceValidator
import com.example.data.model.RegistryDocument
import com.example.data.model.RegistryStatus
import com.example.data.storage.DocumentStorageManager
import com.example.ui.components.DocumentPreviewDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OcrCaptureReviewDialog
import com.example.ui.components.OcrConfirmedPayload
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingFg
import com.example.ui.theme.StatusReadyBg
import com.example.ui.theme.StatusReadyFg
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class DetailOcrRequest(
    val party: PartyMember,
    val partyType: PartyType,
    val partyLabel: String,
    val docType: OcrDocumentType
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationDetailScreen(
    application: RegistryApplication,
    documents: List<RegistryDocument>,
    ocrRecords: List<OcrRecordModel>,
    currentUserId: String,
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit,
    onUpdateStatus: (RegistryStatus, String) -> Unit,
    onUpdateChecklist: (List<ChecklistItem>) -> Unit,
    onToggleArchive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onAddDocument: (RegistryDocument) -> Unit,
    onSaveOcr: (OcrConfirmedPayload, PartyMember?) -> Unit,
    onUpdateDocumentWorkflow: (String, Boolean, DocumentWorkflowStatus, String) -> Unit,
    onDeleteDocument: (RegistryDocument) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = LocalLanguageCode.current
    val branding = LocalBranding.current
    val storageManager = remember(context) { DocumentStorageManager(context) }
    val locationHelper = remember(context) { LocationHelper(context) }
    val exportManager = remember(context) { ExportManager(context) }
    val inrFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPdfDialog by remember { mutableStateOf(false) }
    var previewDocument by remember { mutableStateOf<RegistryDocument?>(null) }
    var pendingDeleteDoc by remember { mutableStateOf<RegistryDocument?>(null) }
    var activeOcrRequest by remember { mutableStateOf<DetailOcrRequest?>(null) }

    var uploadCategoryLabel by remember { mutableStateOf(DocumentCategory.SALE_DEED_DRAFT.displayLabel(lang)) }
    var uploadRemarks by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingPdfToSave by remember { mutableStateOf<File?>(null) }

    val allCategoryLabels = remember(lang, branding.customDocumentCategories) {
        val standard = DocumentCategory.entries
            .filterNot { it == DocumentCategory.AADHAAR_FRONT || it == DocumentCategory.AADHAAR_BACK || it == DocumentCategory.PAN_CARD }
            .map { it.displayLabel(lang) }
        (standard + branding.customDocumentCategories).distinct()
    }

    val compliance = remember(application, ocrRecords, documents) {
        RegistryComplianceValidator.validateForFinalSubmission(application, ocrRecords, documents)
    }

    val aadhaarDocs = remember(documents) { documents.filter { it.sectionEnum == DocumentSection.AADHAAR } }
    val panDocs = remember(documents) { documents.filter { it.sectionEnum == DocumentSection.PAN } }
    val otherDocs = remember(documents) { documents.filter { it.sectionEnum == DocumentSection.OTHER } }

    fun resolveUploadCategory(): Pair<DocumentCategory, String> {
        val matched = DocumentCategory.entries.firstOrNull { it.displayLabel(lang) == uploadCategoryLabel }
        return if (matched != null) matched to "" else DocumentCategory.OTHER to uploadCategoryLabel
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val source = pendingPdfToSave
        if (targetUri != null && source != null) {
            scope.launch {
                exportManager.copyFileToUri(source, targetUri)
                    .onSuccess { onMessage("PDF downloaded successfully") }
                    .onFailure { onMessage("Failed to save PDF: ${it.localizedMessage}") }
            }
        }
    }

    val openMultipleDocsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isUploading = true
                val (cat, customName) = resolveUploadCategory()
                var count = 0
                uris.forEach { uri ->
                    storageManager.importFromUri(currentUserId, application.id, uri, cat.code)
                        .onSuccess { stored ->
                            count++
                            onAddDocument(
                                RegistryDocument(
                                    userId = currentUserId,
                                    applicationId = application.id,
                                    applicationNumber = application.applicationNumber,
                                    section = DocumentSection.OTHER.code,
                                    category = cat.code,
                                    customCategoryLabel = customName,
                                    fileName = stored.fileName,
                                    mimeType = stored.mimeType,
                                    fileSizeBytes = stored.fileSizeBytes,
                                    localFilePath = stored.localFilePath,
                                    cloudStoragePath = stored.cloudStoragePath,
                                    documentStatus = DocumentWorkflowStatus.UPLOADED.code,
                                    verified = false,
                                    notes = uploadRemarks.trim(),
                                    hasGps = false
                                )
                            )
                        }
                        .onFailure { onMessage("Upload failed: ${it.localizedMessage}") }
                }
                isUploading = false
                if (count > 0) uploadRemarks = ""
            }
        }
    }

    val galleryMultiPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isUploading = true
                val (cat, customName) = resolveUploadCategory()
                var count = 0
                uris.forEach { uri ->
                    storageManager.importFromUri(currentUserId, application.id, uri, cat.code)
                        .onSuccess { stored ->
                            count++
                            onAddDocument(
                                RegistryDocument(
                                    userId = currentUserId,
                                    applicationId = application.id,
                                    applicationNumber = application.applicationNumber,
                                    section = DocumentSection.OTHER.code,
                                    category = cat.code,
                                    customCategoryLabel = customName,
                                    fileName = stored.fileName,
                                    mimeType = stored.mimeType,
                                    fileSizeBytes = stored.fileSizeBytes,
                                    localFilePath = stored.localFilePath,
                                    cloudStoragePath = stored.cloudStoragePath,
                                    documentStatus = DocumentWorkflowStatus.UPLOADED.code,
                                    verified = false,
                                    notes = uploadRemarks.trim(),
                                    hasGps = false
                                )
                            )
                        }
                        .onFailure { onMessage("Gallery import failed: ${it.localizedMessage}") }
                }
                isUploading = false
                if (count > 0) uploadRemarks = ""
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            scope.launch {
                isUploading = true
                val hasLoc = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

                val gps = if (hasLoc) locationHelper.captureCurrentLocation() else null
                storageManager.importCameraFile(currentUserId, application.id, file)
                    .onSuccess { stored ->
                        onAddDocument(
                            RegistryDocument(
                                userId = currentUserId,
                                applicationId = application.id,
                                applicationNumber = application.applicationNumber,
                                section = DocumentSection.OTHER.code,
                                category = DocumentCategory.PROPERTY_PHOTO.code,
                                fileName = stored.fileName,
                                mimeType = stored.mimeType,
                                fileSizeBytes = stored.fileSizeBytes,
                                localFilePath = stored.localFilePath,
                                cloudStoragePath = stored.cloudStoragePath,
                                documentStatus = DocumentWorkflowStatus.UPLOADED.code,
                                verified = false,
                                notes = uploadRemarks.trim().ifBlank {
                                    if (gps != null) "GPS captured with site photo" else "Site photo captured"
                                },
                                hasGps = gps != null,
                                latitude = gps?.latitude ?: 0.0,
                                longitude = gps?.longitude ?: 0.0,
                                accuracyMeters = gps?.accuracyMeters ?: 0.0,
                                capturedAtMillis = gps?.capturedAtMillis ?: System.currentTimeMillis(),
                                locationLabel = gps?.label ?: "Location permission not granted"
                            )
                        )
                        uploadRemarks = ""
                    }
                    .onFailure { onMessage("Photo capture failed: ${it.localizedMessage}") }
                isUploading = false
            }
        }
    }

    val cameraAndGpsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val camGranted = grants[Manifest.permission.CAMERA] == true
        if (camGranted) {
            val (file, uri) = storageManager.createCameraCaptureTarget()
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            onMessage("Camera permission is required to capture property photographs.")
        }
    }

    fun launchCameraWithGps() {
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val locOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (camOk && locOk) {
            val (file, uri) = storageManager.createCameraCaptureTarget()
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            cameraAndGpsPermLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = application.applicationNumber,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${application.applicantName} • ${branding.companyName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPdfDialog = true },
                        modifier = Modifier.testTag("detail_pdf_btn")
                    ) {
                        Icon(
                            Icons.Filled.PictureAsPdf,
                            contentDescription = "Export PDF",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    if (!application.statusEnum.terminal) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("detail_edit_btn")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = { onToggleArchive(!application.archived) },
                        modifier = Modifier.testTag("detail_archive_btn")
                    ) {
                        Icon(
                            if (application.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = "Archive",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_btn")
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Status Banner Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusBadge(status = application.statusEnum)
                        if (application.statusEnum.terminal) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = tr("Terminal Status (Record Locked)", "अंतिम स्थिति (रिकॉर्ड लॉक)"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (!application.statusEnum.terminal) {
                        Button(
                            onClick = { showStatusDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("change_status_btn")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Update Status", "स्थिति बदलें"))
                        }
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(tr("Details", "विवरण")) })
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${tr("Docs", "दस्तावेज़")} (${documents.size})") }
                )
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(tr("Checklist", "सूची")) })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(tr("History", "इतिहास")) })
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Compliance & PAN Threshold Banner
                        item {
                            Surface(
                                color = if (compliance.isValid) StatusReadyBg else StatusPendingBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (compliance.isValid) StatusReadyFg.copy(alpha = 0.35f)
                                    else StatusPendingFg.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (compliance.isValid) Icons.Filled.Verified else Icons.Filled.WarningAmber,
                                            contentDescription = null,
                                            tint = if (compliance.isValid) StatusReadyFg else StatusPendingFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (compliance.isValid) {
                                                "OCR & KYC Compliance Verified"
                                            } else {
                                                "OCR / KYC Action Required (${compliance.errors.size})"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (compliance.isValid) StatusReadyFg else StatusPendingFg
                                        )
                                    }
                                    Text(
                                        text = if (application.isPanMandatory) {
                                            "Transaction Value ${inrFormat.format(application.considerationAmount)} >= ₹10,00,000: PAN Card OCR is MANDATORY for all Buyers & Sellers."
                                        } else {
                                            "Transaction Value ${inrFormat.format(application.considerationAmount)} < ₹10,00,000: PAN Card is OPTIONAL; Aadhaar Front & Back OCR is MANDATORY."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    compliance.errors.take(4).forEach { msg ->
                                        Text(
                                            text = "• $msg",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusPendingFg
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            DetailSectionCard(tr("Applicant & Deed", "आवेदक व डीड")) {
                                DetailKeyValue(tr("Deed Type", "डीड प्रकार"), application.deedType)
                                DetailKeyValue(tr("Applicant", "आवेदक"), application.applicantName)
                                DetailKeyValue(tr("Father/Husband", "पिता/पति"), application.applicantGuardianName)
                                DetailKeyValue(tr("Phone", "फ़ोन"), application.applicantPhone)
                                DetailKeyValue(tr("Email", "ईमेल"), application.applicantEmail)
                                DetailKeyValue("PAN / Aadhaar(4)", "${application.applicantPan} / ${application.applicantAadhaarLast4}")
                                DetailKeyValue(tr("Address", "पता"), application.applicantAddress)
                            }
                        }

                        item {
                            DetailSectionCard(
                                tr(
                                    "Buyers (${application.buyerList.size}) & Sellers (${application.sellerList.size}) — OCR KYC",
                                    "क्रेता व विक्रेता — OCR KYC"
                                )
                            ) {
                                application.buyerList.forEachIndexed { idx, buyer ->
                                    PartyOcrDetailRow(
                                        label = "${tr("Buyer", "क्रेता")} ${idx + 1}",
                                        party = buyer,
                                        panMandatory = application.isPanMandatory,
                                        locked = application.statusEnum.terminal,
                                        onScan = { docType ->
                                            activeOcrRequest = DetailOcrRequest(
                                                party = buyer,
                                                partyType = PartyType.BUYER,
                                                partyLabel = "Buyer ${idx + 1}: ${buyer.name.ifBlank { "Unnamed" }}",
                                                docType = docType
                                            )
                                        }
                                    )
                                    if (idx < application.buyerList.lastIndex) {
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                application.sellerList.forEachIndexed { idx, seller ->
                                    PartyOcrDetailRow(
                                        label = "${tr("Seller", "विक्रेता")} ${idx + 1}",
                                        party = seller,
                                        panMandatory = application.isPanMandatory,
                                        locked = application.statusEnum.terminal,
                                        onScan = { docType ->
                                            activeOcrRequest = DetailOcrRequest(
                                                party = seller,
                                                partyType = PartyType.SELLER,
                                                partyLabel = "Seller ${idx + 1}: ${seller.name.ifBlank { "Unnamed" }}",
                                                docType = docType
                                            )
                                        }
                                    )
                                    if (idx < application.sellerList.lastIndex) {
                                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                    }
                                }
                            }
                        }

                        item {
                            DetailSectionCard(tr("Bihar Land Details", "बिहार भूमि विवरण")) {
                                DetailKeyValue(tr("District", "ज़िला"), application.district)
                                DetailKeyValue(tr("Subdivision", "अनुमंडल"), application.subdivision)
                                DetailKeyValue(tr("Anchal", "अंचल"), application.anchal)
                                DetailKeyValue(tr("Mauza", "मौज़ा"), application.mauza)
                                DetailKeyValue(tr("Thana / No.", "थाना / सं."), "${application.thanaName} (${application.thanaNumber})")
                                DetailKeyValue(tr("Khata / Khesra", "खाता / खेसरा"), "${application.khataNumber} / ${application.khesraNumber}")
                                DetailKeyValue(tr("Jamabandi", "जमाबंदी"), application.jamabandiNumber)
                                DetailKeyValue(tr("Rakba (Area)", "रकबा"), "${application.rakbaArea} ${application.rakbaUnit}")
                                DetailKeyValue(tr("Category", "भूमि श्रेणी"), application.landCategory)
                                DetailKeyValue(tr("Property Address", "संपत्ति पता"), application.propertyAddress)
                                DetailKeyValue(tr("North / South", "उत्तर / दक्षिण"), "${application.boundaryNorth} / ${application.boundarySouth}")
                                DetailKeyValue(tr("East / West", "पूर्व / पश्चिम"), "${application.boundaryEast} / ${application.boundaryWest}")
                            }
                        }

                        item {
                            DetailSectionCard(tr("Valuation & Payment", "मूल्यांकन व भुगतान")) {
                                DetailKeyValue(tr("Circle Rate", "सर्किल दर"), inrFormat.format(application.circleRateValue))
                                DetailKeyValue(tr("Consideration", "प्रतिफल राशि"), inrFormat.format(application.considerationAmount))
                                DetailKeyValue(tr("Stamp Duty", "स्टाम्प शुल्क"), inrFormat.format(application.stampDutyAmount))
                                DetailKeyValue(tr("Reg. Fee", "पंजीकरण शुल्क"), inrFormat.format(application.registrationFeeAmount))
                                DetailKeyValue(tr("Payment Mode", "माध्यम"), application.paymentMode)
                                DetailKeyValue(tr("Reference", "संदर्भ सं."), application.paymentReference)
                                DetailKeyValue(tr("Payment Date", "तिथि"), application.paymentDate)
                            }
                        }

                        item {
                            DetailSectionCard(tr("Registry Office, Appointment & Witnesses", "रजिस्ट्री कार्यालय, तिथि व गवाह")) {
                                DetailKeyValue(tr("Office", "कार्यालय"), application.registryOfficeName)
                                DetailKeyValue(tr("Token No.", "टोकन सं."), application.tokenNumber)
                                DetailKeyValue(tr("Deed Writer", "कातिब"), application.deedWriterName)
                                DetailKeyValue(tr("Appointment", "अपॉइंटमेंट"), "${application.appointmentDate} ${application.appointmentTime}".trim())
                                DetailKeyValue(tr("Notes", "निर्देश"), application.appointmentNotes)
                                application.witnessList.forEachIndexed { idx, w ->
                                    DetailKeyValue("${tr("Witness", "गवाह")} ${idx + 1}", "${w.name} • ${w.phone} • ${w.idNumber}")
                                }
                                DetailKeyValue(tr("Remarks", "टिप्पणी"), application.remarks)
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Upload Other Documents & GPS Camera Panel
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = tr("Upload Supporting Documents or GPS Site Photo", "सहायक दस्तावेज़ अपलोड या जीपीएस फोटो लें"),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FormDropdownField(
                                        label = tr("Other Document Category", "अन्य दस्तावेज़ श्रेणी"),
                                        value = uploadCategoryLabel,
                                        options = allCategoryLabels,
                                        onSelected = { uploadCategoryLabel = it }
                                    )
                                    OutlinedTextField(
                                        value = uploadRemarks,
                                        onValueChange = { uploadRemarks = it },
                                        label = { Text("Remarks / Notes (Optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (isUploading) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                openMultipleDocsLauncher.launch(
                                                    arrayOf("application/pdf", "image/jpeg", "image/png")
                                                )
                                            },
                                            enabled = !isUploading,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).testTag("upload_pdf_btn")
                                        ) {
                                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Multi-File", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                galleryMultiPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = !isUploading,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).testTag("upload_gallery_btn")
                                        ) {
                                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(tr("Gallery", "गैलरी"), maxLines = 1)
                                        }
                                    }
                                    Button(
                                        onClick = { launchCameraWithGps() },
                                        enabled = !isUploading,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("capture_gps_photo_btn")
                                    ) {
                                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(tr("Capture Property Photo with Live GPS", "लाइव जीपीएस के साथ संपत्ति फोटो लें"))
                                    }
                                }
                            }
                        }

                        // Section 1: Aadhaar Documents
                        item {
                            DetailDocumentSectionHeader(
                                title = "1. Aadhaar Documents (${aadhaarDocs.size})",
                                badge = "Mandatory OCR",
                                highlightGood = aadhaarDocs.isNotEmpty()
                            )
                        }
                        if (aadhaarDocs.isEmpty()) {
                            item {
                                Text(
                                    text = "No Aadhaar Front/Back scans uploaded yet. Use the Details tab or Edit Form to scan Buyer/Seller Aadhaar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(aadhaarDocs, key = { it.id }) { doc ->
                                DetailDocumentItemCard(
                                    doc = doc,
                                    lang = lang,
                                    onPreview = { previewDocument = doc },
                                    onCycleStatus = {
                                        val next = when (doc.statusEnum) {
                                            DocumentWorkflowStatus.VERIFIED -> DocumentWorkflowStatus.REUPLOAD_REQUIRED
                                            else -> DocumentWorkflowStatus.VERIFIED
                                        }
                                        onUpdateDocumentWorkflow(doc.id, next == DocumentWorkflowStatus.VERIFIED, next, doc.notes)
                                    },
                                    onRequestDelete = { pendingDeleteDoc = doc }
                                )
                            }
                        }

                        // Section 2: PAN Documents
                        item {
                            DetailDocumentSectionHeader(
                                title = "2. PAN Documents (${panDocs.size})",
                                badge = if (application.isPanMandatory) "Mandatory (>= ₹10L)" else "Optional (< ₹10L)",
                                highlightGood = !application.isPanMandatory || panDocs.isNotEmpty()
                            )
                        }
                        if (panDocs.isEmpty()) {
                            item {
                                Text(
                                    text = if (application.isPanMandatory) {
                                        "PAN scan required because transaction value is ₹10,00,000 or more."
                                    } else {
                                        "PAN upload is optional for this transaction value."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (application.isPanMandatory) StatusPendingFg else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(panDocs, key = { it.id }) { doc ->
                                DetailDocumentItemCard(
                                    doc = doc,
                                    lang = lang,
                                    onPreview = { previewDocument = doc },
                                    onCycleStatus = {
                                        val next = when (doc.statusEnum) {
                                            DocumentWorkflowStatus.VERIFIED -> DocumentWorkflowStatus.REUPLOAD_REQUIRED
                                            else -> DocumentWorkflowStatus.VERIFIED
                                        }
                                        onUpdateDocumentWorkflow(doc.id, next == DocumentWorkflowStatus.VERIFIED, next, doc.notes)
                                    },
                                    onRequestDelete = { pendingDeleteDoc = doc }
                                )
                            }
                        }

                        // Section 3: Other Documents
                        item {
                            DetailDocumentSectionHeader(
                                title = "3. Other Documents (${otherDocs.size})",
                                badge = "Land, Deed & Site Photos",
                                highlightGood = otherDocs.isNotEmpty()
                            )
                        }
                        if (otherDocs.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Filled.UploadFile,
                                    title = tr("No Other Documents Uploaded", "अन्य दस्तावेज़ अपलोड नहीं हुए"),
                                    subtitle = tr(
                                        "Attach Sale Deed, Khata/Khesra, LPC, Jamabandi, Stamp Challan, or GPS Site Photos above.",
                                        "ऊपर से सेल डीड, खाता/खेसरा, एलपीसी, जमाबंदी या जीपीएस फोटो अपलोड करें।"
                                    )
                                )
                            }
                        } else {
                            items(otherDocs, key = { it.id }) { doc ->
                                DetailDocumentItemCard(
                                    doc = doc,
                                    lang = lang,
                                    onPreview = { previewDocument = doc },
                                    onCycleStatus = {
                                        val next = when (doc.statusEnum) {
                                            DocumentWorkflowStatus.VERIFIED -> DocumentWorkflowStatus.REUPLOAD_REQUIRED
                                            else -> DocumentWorkflowStatus.VERIFIED
                                        }
                                        onUpdateDocumentWorkflow(doc.id, next == DocumentWorkflowStatus.VERIFIED, next, doc.notes)
                                    },
                                    onRequestDelete = { pendingDeleteDoc = doc }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    val itemsList = application.checklistItems
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(itemsList, key = { it.code }) { item ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.verified,
                                        enabled = !application.statusEnum.terminal,
                                        onCheckedChange = { checked ->
                                            val updated = itemsList.map {
                                                if (it.code == item.code) it.copy(verified = checked, uploaded = it.uploaded || checked)
                                                else it
                                            }
                                            onUpdateChecklist(updated)
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(
                                            text = buildString {
                                                append(if (item.uploaded) tr("Uploaded", "अपलोड") else tr("Pending", "लंबित"))
                                                append(" • ${item.fileCount} file(s)")
                                                if (item.verified) append(" • ${tr("Verified", "सत्यापित")}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.verified) StatusReadyFg else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    val entries = application.historyEntries
                    if (entries.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            EmptyStatePanel(
                                icon = Icons.Filled.History,
                                title = tr("No Status History", "कोई इतिहास नहीं"),
                                subtitle = tr("Status transitions will appear here with timestamps.", "स्थिति परिवर्तन यहाँ समय के साथ दिखेंगे।")
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(entries) { entry ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusBadge(status = RegistryStatus.fromCode(entry.status))
                                            Text(
                                                text = if (entry.changedAtMillis > 0L) dateFmt.format(Date(entry.changedAtMillis)) else "-",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = entry.remarks.ifBlank { "-" },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatusDialog) {
        var pickedStatus by remember { mutableStateOf(application.statusEnum) }
        var statusRemark by remember { mutableStateOf("") }
        val strictStatuses = setOf(
            RegistryStatus.READY_FOR_REGISTRY,
            RegistryStatus.APPOINTMENT_SCHEDULED,
            RegistryStatus.REGISTRY_COMPLETED
        )
        val blockedByCompliance = pickedStatus in strictStatuses && !compliance.isValid

        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = { Text(tr("Update Registry Status", "रजिस्ट्री स्थिति अपडेट करें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(RegistryStatus.entries) { st ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pickedStatus = st }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = pickedStatus == st, onClick = { pickedStatus = st })
                                Text(st.displayLabel(lang), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (blockedByCompliance) {
                        Surface(
                            color = StatusPendingBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Cannot move to ${pickedStatus.labelEn}: Complete mandatory Aadhaar OCR${if (application.isPanMandatory) " & PAN OCR (>= ₹10L)" else ""} first.",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusPendingFg,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = statusRemark,
                        onValueChange = { statusRemark = it },
                        label = { Text(tr("Remarks / Reason", "टिप्पणी / कारण")) },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStatus(pickedStatus, statusRemark)
                        showStatusDialog = false
                    },
                    enabled = !blockedByCompliance
                ) {
                    Text(tr("Update", "अपडेट करें"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStatusDialog = false }) {
                    Text(tr("Cancel", "रद्द करें"))
                }
            }
        )
    }

    if (showPdfDialog) {
        AlertDialog(
            onDismissRequest = { showPdfDialog = false },
            title = { Text("${branding.companyName} — PDF Export") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tr(
                            "Generate a professionally branded ${branding.companyName} PDF summary with Bihar land records, OCR KYC status, valuation, witnesses, checklist, and GPS document metadata.",
                            "${branding.companyName} के ब्रांडेड लेटरहेड के साथ पूर्ण आवेदन पीडीएफ तैयार करें।"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = {
                            showPdfDialog = false
                            scope.launch {
                                exportManager.generateApplicationPdf(application, documents, branding)
                                    .onSuccess { pdfFile ->
                                        exportManager.shareFile(context, pdfFile, "application/pdf", "Share Registry Application PDF")
                                    }
                                    .onFailure { onMessage("PDF export failed: ${it.localizedMessage}") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pdf_share_btn")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Generate & Share PDF", "पीडीएफ बनाएँ व शेयर करें"))
                    }
                    OutlinedButton(
                        onClick = {
                            showPdfDialog = false
                            scope.launch {
                                exportManager.generateApplicationPdf(application, documents, branding)
                                    .onSuccess { pdfFile ->
                                        pendingPdfToSave = pdfFile
                                        savePdfLauncher.launch("${application.applicationNumber}.pdf")
                                    }
                                    .onFailure { onMessage("PDF export failed: ${it.localizedMessage}") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pdf_download_btn")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Download PDF to Device", "डिवाइस में डाउनलोड करें"))
                    }
                    OutlinedButton(
                        onClick = {
                            showPdfDialog = false
                            scope.launch {
                                exportManager.generateApplicationPdf(application, documents, branding)
                                    .onSuccess { pdfFile ->
                                        exportManager.printPdf(context, pdfFile, application.applicationNumber)
                                    }
                                    .onFailure { onMessage("Print failed: ${it.localizedMessage}") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pdf_print_btn")
                    ) {
                        Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Print PDF", "प्रिंट करें"))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPdfDialog = false }) { Text(tr("Close", "बंद करें")) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(tr("Delete Application?", "आवेदन हटाएँ?")) },
            text = {
                Text(
                    tr(
                        "This permanently deletes ${application.applicationNumber} and all linked buyers, sellers, witnesses, OCR records, and documents from the database. Consider Archiving instead to preserve audit history.",
                        "यह ${application.applicationNumber} और उससे जुड़े सभी रिकॉर्ड स्थायी रूप से हटा देगा।"
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text(tr("Delete Permanently", "स्थायी रूप से हटाएँ"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(tr("Cancel", "रद्द करें"))
                }
            }
        )
    }

    pendingDeleteDoc?.let { docToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDoc = null },
            title = { Text("Delete Document?") },
            text = { Text("Permanently delete '${docToDelete.fileName}' from ${application.applicationNumber}?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteDocument(docToDelete)
                    pendingDeleteDoc = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDoc = null }) { Text("Cancel") }
            }
        )
    }

    previewDocument?.let { doc ->
        DocumentPreviewDialog(
            document = doc,
            onDismiss = { previewDocument = null }
        )
    }

    activeOcrRequest?.let { req ->
        OcrCaptureReviewDialog(
            applicationId = application.id,
            applicationNumber = application.applicationNumber,
            currentUserId = currentUserId,
            partyId = req.party.partyId,
            partyType = req.partyType,
            partyDisplayLabel = req.partyLabel,
            documentType = req.docType,
            onConfirmed = { payload ->
                val ext = payload.extracted
                val updatedParty = when (req.docType) {
                    OcrDocumentType.AADHAAR_FRONT -> req.party.copy(
                        name = ext.fullName.ifBlank { req.party.name },
                        dob = ext.dob.ifBlank { req.party.dob },
                        gender = ext.gender.ifBlank { req.party.gender },
                        idType = "Aadhaar",
                        idNumber = ext.aadhaarMasked.ifBlank { req.party.idNumber },
                        aadhaarFrontConfirmed = true
                    )
                    OcrDocumentType.AADHAAR_BACK -> req.party.copy(
                        address = ext.address.ifBlank { req.party.address },
                        guardianName = ext.guardianOrFatherName.ifBlank { req.party.guardianName },
                        idType = "Aadhaar",
                        idNumber = ext.aadhaarMasked.ifBlank { req.party.idNumber },
                        aadhaarBackConfirmed = true
                    )
                    OcrDocumentType.PAN -> req.party.copy(
                        name = req.party.name.ifBlank { ext.fullName },
                        guardianName = req.party.guardianName.ifBlank { ext.guardianOrFatherName },
                        dob = req.party.dob.ifBlank { ext.dob },
                        panNumber = ext.panNumber.ifBlank { req.party.panNumber },
                        panConfirmed = true
                    )
                }
                onSaveOcr(payload, updatedParty)
                activeOcrRequest = null
            },
            onDismiss = { activeOcrRequest = null }
        )
    }
}

@Composable
private fun PartyOcrDetailRow(
    label: String,
    party: PartyMember,
    panMandatory: Boolean,
    locked: Boolean,
    onScan: (OcrDocumentType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label: ${party.name.ifBlank { "Unnamed" }}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = buildString {
                if (party.guardianName.isNotBlank()) append("S/o ${party.guardianName} • ")
                if (party.phone.isNotBlank()) append("${party.phone} • ")
                if (party.dob.isNotBlank()) append("DOB: ${party.dob} • ")
                append("Share: ${party.sharePercent}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Aadhaar: ${party.idNumber.ifBlank { "Pending OCR" }}   |   PAN: ${party.panNumber.ifBlank { if (panMandatory) "Mandatory OCR" else "Optional" }}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.primary
        )
        if (!locked) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = { onScan(OcrDocumentType.AADHAAR_FRONT) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (party.aadhaarFrontConfirmed) "Aadhaar F ✓" else "Aadhaar F", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onScan(OcrDocumentType.AADHAAR_BACK) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (party.aadhaarBackConfirmed) "Aadhaar B ✓" else "Aadhaar B", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onScan(OcrDocumentType.PAN) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (party.panConfirmed) "PAN ✓" else "PAN", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun DetailDocumentSectionHeader(
    title: String,
    badge: String,
    highlightGood: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Surface(
            color = if (highlightGood) StatusReadyBg else StatusPendingBg,
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = if (highlightGood) StatusReadyFg else StatusPendingFg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun DetailDocumentItemCard(
    doc: RegistryDocument,
    lang: String,
    onPreview: () -> Unit,
    onCycleStatus: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Card(
        onClick = onPreview,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (doc.isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.CameraAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${doc.categoryDisplayLabel(lang)} • ${doc.statusEnum.labelEn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (doc.verified) StatusReadyFg else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (doc.notes.isNotBlank()) {
                    Text(
                        text = doc.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (doc.hasGps) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.GpsFixed,
                            contentDescription = null,
                            tint = StatusReadyFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = doc.locationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = StatusReadyFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onCycleStatus) {
                Icon(
                    imageVector = if (doc.verified) Icons.Filled.Verified else Icons.Filled.CheckCircle,
                    contentDescription = "Verify document",
                    tint = if (doc.verified) StatusReadyFg else MaterialTheme.colorScheme.outline
                )
            }
            IconButton(onClick = onRequestDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete document",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun DetailKeyValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value.ifBlank { "-" },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.6f)
        )
    }
}
