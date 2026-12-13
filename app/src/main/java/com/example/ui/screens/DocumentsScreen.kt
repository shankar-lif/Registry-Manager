package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.location.LocationHelper
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentSection
import com.example.data.model.DocumentWorkflowStatus
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryDocument
import com.example.data.storage.DocumentStorageManager
import com.example.ui.components.DocumentPreviewDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusPendingFg
import com.example.ui.theme.StatusReadyFg
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DocumentsScreen(
    applications: List<RegistryApplication>,
    documents: List<RegistryDocument>,
    currentUserId: String,
    onAddDocument: (RegistryDocument, RegistryApplication?) -> Unit,
    onUpdateDocumentStatus: (String, Boolean, DocumentWorkflowStatus, String) -> Unit,
    onDeleteDocument: (RegistryDocument) -> Unit,
    onOpenApplication: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lang = LocalLanguageCode.current
    val branding = LocalBranding.current
    val storageManager = remember(context) { DocumentStorageManager(context) }
    val locationHelper = remember(context) { LocationHelper(context) }

    val activeApps = remember(applications) { applications.filterNot { it.archived } }
    var selectedAppId by remember(activeApps) { mutableStateOf(activeApps.firstOrNull()?.id ?: "") }
    val allCategoryLabels = remember(branding.customDocumentCategories, lang) {
        DocumentCategory.otherDocumentCategories().map { it.displayLabel(lang) } + branding.customDocumentCategories
    }
    var selectedCategoryLabel by remember(allCategoryLabels) { mutableStateOf(allCategoryLabels.firstOrNull() ?: "Miscellaneous Documents") }
    var uploadRemarks by remember { mutableStateOf("") }
    var uploadProgress by remember { mutableStateOf<Float?>(null) }

    var sectionFilter by remember { mutableStateOf<DocumentSection?>(null) }
    var previewDocument by remember { mutableStateOf<RegistryDocument?>(null) }
    var deleteConfirmDoc by remember { mutableStateOf<RegistryDocument?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val selectedApp = remember(activeApps, selectedAppId) {
        activeApps.firstOrNull { it.id == selectedAppId } ?: activeApps.firstOrNull()
    }

    val filteredDocs = remember(documents, sectionFilter) {
        if (sectionFilter == null) documents
        else documents.filter { it.sectionEnum == sectionFilter }
    }

    val aadhaarDocs = remember(filteredDocs) { filteredDocs.filter { it.sectionEnum == DocumentSection.AADHAAR } }
    val panDocs = remember(filteredDocs) { filteredDocs.filter { it.sectionEnum == DocumentSection.PAN } }
    val otherDocs = remember(filteredDocs) { filteredDocs.filter { it.sectionEnum == DocumentSection.OTHER } }

    fun resolveCategoryEnum(label: String): Pair<DocumentCategory, String> {
        val builtIn = DocumentCategory.entries.firstOrNull { it.displayLabel(lang) == label }
        return if (builtIn != null) builtIn to "" else DocumentCategory.OTHER to label
    }

    // Multi-file SAF upload (PDF, JPG, JPEG, PNG)
    val multiFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val app = selectedApp
        if (uris.isNotEmpty() && app != null) {
            scope.launch {
                val (catEnum, customLabel) = resolveCategoryEnum(selectedCategoryLabel)
                uris.forEachIndexed { idx, uri ->
                    uploadProgress = (idx + 1).toFloat() / uris.size.toFloat()
                    storageManager.importFromUri(currentUserId, app.id, uri, catEnum.code)
                        .onSuccess { stored ->
                            onAddDocument(
                                RegistryDocument(
                                    userId = currentUserId,
                                    applicationId = app.id,
                                    applicationNumber = app.applicationNumber,
                                    section = DocumentSection.OTHER.code,
                                    category = catEnum.code,
                                    customCategoryLabel = customLabel,
                                    fileName = stored.fileName,
                                    mimeType = stored.mimeType,
                                    fileSizeBytes = stored.fileSizeBytes,
                                    localFilePath = stored.localFilePath,
                                    cloudStoragePath = stored.cloudStoragePath,
                                    documentStatus = DocumentWorkflowStatus.UPLOADED.code,
                                    notes = uploadRemarks.trim()
                                ),
                                app
                            )
                        }
                        .onFailure { onMessage("File import failed: ${it.localizedMessage}") }
                }
                uploadProgress = null
                uploadRemarks = ""
            }
        }
    }

    val multiGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        val app = selectedApp
        if (uris.isNotEmpty() && app != null) {
            scope.launch {
                val (catEnum, customLabel) = resolveCategoryEnum(selectedCategoryLabel)
                uris.forEachIndexed { idx, uri ->
                    uploadProgress = (idx + 1).toFloat() / uris.size.toFloat()
                    storageManager.importFromUri(currentUserId, app.id, uri, catEnum.code)
                        .onSuccess { stored ->
                            onAddDocument(
                                RegistryDocument(
                                    userId = currentUserId,
                                    applicationId = app.id,
                                    applicationNumber = app.applicationNumber,
                                    section = DocumentSection.OTHER.code,
                                    category = catEnum.code,
                                    customCategoryLabel = customLabel,
                                    fileName = stored.fileName,
                                    mimeType = stored.mimeType,
                                    fileSizeBytes = stored.fileSizeBytes,
                                    localFilePath = stored.localFilePath,
                                    cloudStoragePath = stored.cloudStoragePath,
                                    documentStatus = DocumentWorkflowStatus.UPLOADED.code,
                                    notes = uploadRemarks.trim()
                                ),
                                app
                            )
                        }
                        .onFailure { onMessage("Gallery upload failed: ${it.localizedMessage}") }
                }
                uploadProgress = null
                uploadRemarks = ""
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        val app = selectedApp
        if (success && file != null && app != null) {
            scope.launch {
                val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val gps = if (hasLoc) locationHelper.captureCurrentLocation() else null
                storageManager.importCameraFile(currentUserId, app.id, file)
                    .onSuccess { stored ->
                        onAddDocument(
                            RegistryDocument(
                                userId = currentUserId,
                                applicationId = app.id,
                                applicationNumber = app.applicationNumber,
                                section = DocumentSection.OTHER.code,
                                category = DocumentCategory.PROPERTY_PHOTO.code,
                                fileName = stored.fileName,
                                mimeType = stored.mimeType,
                                fileSizeBytes = stored.fileSizeBytes,
                                localFilePath = stored.localFilePath,
                                cloudStoragePath = stored.cloudStoragePath,
                                documentStatus = DocumentWorkflowStatus.UPLOADED.code,
                                notes = uploadRemarks.trim().ifBlank { "GPS Site Photo" },
                                hasGps = gps != null,
                                latitude = gps?.latitude ?: 0.0,
                                longitude = gps?.longitude ?: 0.0,
                                accuracyMeters = gps?.accuracyMeters ?: 0.0,
                                capturedAtMillis = gps?.capturedAtMillis ?: System.currentTimeMillis(),
                                locationLabel = gps?.label ?: "GPS permission not granted"
                            ),
                            app
                        )
                    }
                    .onFailure { onMessage("Camera capture failed: ${it.localizedMessage}") }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.CAMERA] == true) {
            val (file, uri) = storageManager.createCameraCaptureTarget()
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            onMessage("Camera permission required for site photography.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("documents_screen")
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
            Column(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(tr("Document Vault & GPS Photos", "दस्तावेज़ वॉल्ट व जीपीएस फ़ोटो"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryPill("Aadhaar", documents.count { it.sectionEnum == DocumentSection.AADHAAR }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    SummaryPill("PAN", documents.count { it.sectionEnum == DocumentSection.PAN }.toString(), StatusPendingFg, Modifier.weight(1f))
                    SummaryPill("Other", documents.count { it.sectionEnum == DocumentSection.OTHER }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    SummaryPill("Verified", documents.count { it.verified }.toString(), StatusReadyFg, Modifier.weight(1f))
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Multi-File Upload Panel
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Multi-File Document Upload & GPS Site Camera", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (activeApps.isEmpty()) {
                            Text("Create a registry application first to attach documents.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            FormDropdownField(
                                label = "Select Application",
                                value = selectedApp?.let { "${it.applicationNumber} — ${it.applicantName}" } ?: "",
                                options = activeApps.map { "${it.applicationNumber} — ${it.applicantName}" },
                                onSelected = { picked ->
                                    selectedAppId = activeApps.firstOrNull { "${it.applicationNumber} — ${it.applicantName}" == picked }?.id ?: selectedAppId
                                }
                            )
                            FormDropdownField(
                                label = "Other Document Category",
                                value = selectedCategoryLabel,
                                options = allCategoryLabels,
                                onSelected = { selectedCategoryLabel = it }
                            )
                            OutlinedTextField(
                                value = uploadRemarks,
                                onValueChange = { uploadRemarks = it },
                                label = { Text("Document Remarks (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            uploadProgress?.let { prog ->
                                LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth())
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { multiFileLauncher.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Multi PDF/Img", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { multiGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Multi Gallery", maxLines = 1)
                                }
                            }
                            Button(
                                onClick = {
                                    val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    val locOk = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                    if (camOk && locOk) {
                                        val (file, uri) = storageManager.createCameraCaptureTarget()
                                        pendingCameraFile = file
                                        takePictureLauncher.launch(uri)
                                    } else {
                                        permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Capture Property Photo + Live GPS")
                            }
                        }
                    }
                }
            }

            // Section Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = sectionFilter == null,
                            onClick = { sectionFilter = null },
                            label = { Text("All Sections (${documents.size})") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary)
                        )
                    }
                    items(DocumentSection.entries) { sec ->
                        FilterChip(
                            selected = sectionFilter == sec,
                            onClick = { sectionFilter = if (sectionFilter == sec) null else sec },
                            label = { Text(sec.displayLabel(lang)) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary)
                        )
                    }
                }
            }

            if (filteredDocs.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.FolderCopy,
                        title = "No Documents Found",
                        subtitle = "Upload Aadhaar, PAN, or supporting registry PDFs & photos to manage them cleanly by section."
                    )
                }
            } else {
                if (aadhaarDocs.isNotEmpty()) {
                    item { Text("1. Aadhaar Documents (${aadhaarDocs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(aadhaarDocs, key = { it.id }) { doc ->
                        VaultDocRow(
                            doc = doc,
                            lang = lang,
                            onPreview = { previewDocument = doc },
                            onToggleVerify = {
                                val nextVerified = !doc.verified
                                onUpdateDocumentStatus(
                                    doc.id,
                                    nextVerified,
                                    if (nextVerified) DocumentWorkflowStatus.VERIFIED else DocumentWorkflowStatus.VERIFICATION_PENDING,
                                    doc.notes
                                )
                            },
                            onRequestDelete = { deleteConfirmDoc = doc }
                        )
                    }
                }
                if (panDocs.isNotEmpty()) {
                    item { Text("2. PAN Documents (${panDocs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(panDocs, key = { it.id }) { doc ->
                        VaultDocRow(
                            doc = doc,
                            lang = lang,
                            onPreview = { previewDocument = doc },
                            onToggleVerify = {
                                val nextVerified = !doc.verified
                                onUpdateDocumentStatus(
                                    doc.id,
                                    nextVerified,
                                    if (nextVerified) DocumentWorkflowStatus.VERIFIED else DocumentWorkflowStatus.VERIFICATION_PENDING,
                                    doc.notes
                                )
                            },
                            onRequestDelete = { deleteConfirmDoc = doc }
                        )
                    }
                }
                if (otherDocs.isNotEmpty()) {
                    item { Text("3. Other Documents (${otherDocs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(otherDocs, key = { it.id }) { doc ->
                        VaultDocRow(
                            doc = doc,
                            lang = lang,
                            onPreview = { previewDocument = doc },
                            onToggleVerify = {
                                val nextVerified = !doc.verified
                                onUpdateDocumentStatus(
                                    doc.id,
                                    nextVerified,
                                    if (nextVerified) DocumentWorkflowStatus.VERIFIED else DocumentWorkflowStatus.VERIFICATION_PENDING,
                                    doc.notes
                                )
                            },
                            onRequestDelete = { deleteConfirmDoc = doc }
                        )
                    }
                }
            }
        }
    }

    previewDocument?.let { doc ->
        DocumentPreviewDialog(document = doc, onDismiss = { previewDocument = null })
    }

    deleteConfirmDoc?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmDoc = null },
            title = { Text("Delete Document?") },
            text = { Text("Permanently remove '${target.fileName}' from the database and device storage?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteDocument(target)
                    deleteConfirmDoc = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmDoc = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun VaultDocRow(
    doc: RegistryDocument,
    lang: String,
    onPreview: () -> Unit,
    onToggleVerify: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Card(
        onClick = onPreview,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (doc.isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.CameraAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(doc.fileName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${doc.applicationNumber} • ${doc.categoryDisplayLabel(lang)} • ${doc.statusEnum.labelEn}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (doc.hasGps) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GpsFixed, contentDescription = null, tint = StatusReadyFg, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(doc.locationLabel, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily), color = StatusReadyFg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            IconButton(onClick = onToggleVerify) {
                Icon(
                    imageVector = if (doc.verified) Icons.Filled.Verified else Icons.Filled.CheckCircle,
                    contentDescription = "Verify",
                    tint = if (doc.verified) StatusReadyFg else MaterialTheme.colorScheme.outline
                )
            }
            IconButton(onClick = onRequestDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SummaryPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(color = color.copy(alpha = 0.10f), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
