package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.security.PiiMasking
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentSection
import com.example.data.model.DocumentWorkflowStatus
import com.example.data.model.OcrDocumentType
import com.example.data.model.OcrRecordModel
import com.example.data.model.OcrStatus
import com.example.data.model.PartyType
import com.example.data.model.RegistryDocument
import com.example.data.ocr.ExtractedOcrData
import com.example.data.ocr.MlKitOcrProcessor
import com.example.data.storage.DocumentStorageManager
import com.example.data.storage.StoredFileResult
import com.example.ui.theme.StatusReadyBg
import com.example.ui.theme.StatusReadyFg
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

data class OcrConfirmedPayload(
    val extracted: ExtractedOcrData,
    val ocrRecord: OcrRecordModel,
    val document: RegistryDocument
)

/**
 * Full on-device Google ML Kit OCR workflow for Aadhaar Front, Aadhaar Back, and PAN Card:
 * 1. Privacy notice & upload source (Camera, Gallery, File Manager - JPG/JPEG/PNG)
 * 2. Image preview with Rotate before running OCR
 * 3. On-device OCR extraction via Google ML Kit Text Recognition
 * 4. Review, manual editing & explicit user confirmation -> links to exact Party + Document
 */
@Composable
fun OcrCaptureReviewDialog(
    applicationId: String,
    applicationNumber: String,
    currentUserId: String,
    partyId: String,
    partyType: PartyType,
    partyDisplayLabel: String,
    documentType: OcrDocumentType,
    onConfirmed: (OcrConfirmedPayload) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageManager = remember(context) { DocumentStorageManager(context) }
    val ocrProcessor = remember(context) { MlKitOcrProcessor(context) }

    var storedFile by remember { mutableStateOf<StoredFileResult?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var isProcessing by remember { mutableStateOf(false) }
    var ocrCompleted by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Editable review fields
    var fullName by remember { mutableStateOf("") }
    var guardianName by remember { mutableStateOf("") }
    var dob by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var aadhaarMasked by remember { mutableStateOf("") }
    var panNumber by remember { mutableStateOf("") }

    fun handleImportedFile(result: Result<StoredFileResult>) {
        result.onSuccess { file ->
            storedFile = file
            ocrCompleted = false
            errorMessage = null
            statusMessage = "Image ready. Preview above and tap 'Run On-Device OCR'."
        }.onFailure { err ->
            errorMessage = err.localizedMessage ?: "Failed to load image"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = storageManager.importFromUri(
                    currentUserId,
                    applicationId.ifBlank { "draft_ocr" },
                    uri,
                    documentType.code
                )
                handleImportedFile(res)
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = storageManager.importFromUri(
                    currentUserId,
                    applicationId.ifBlank { "draft_ocr" },
                    uri,
                    documentType.code
                )
                handleImportedFile(res)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            scope.launch {
                val res = storageManager.importCameraFile(
                    currentUserId,
                    applicationId.ifBlank { "draft_ocr" },
                    file
                )
                handleImportedFile(res)
            }
        }
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = storageManager.createCameraCaptureTarget()
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            errorMessage = "Camera permission is required to capture document photo."
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(vertical = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${documentType.labelEn} OCR",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${partyType.labelEn}: $partyDisplayLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close OCR")
                    }
                }

                // Consent & Privacy Banner
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "On-device ML Kit OCR processes images locally. Aadhaar numbers are automatically masked (XXXX-XXXX-1234). OCR assists data entry and is not government identity verification — verify before confirming.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Step 1: Capture / Upload Source
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            if (ok) {
                                val (file, uri) = storageManager.createCameraCaptureTarget()
                                pendingCameraFile = file
                                takePictureLauncher.launch(uri)
                            } else {
                                camPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gallery", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { fileLauncher.launch(arrayOf("image/jpeg", "image/png")) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("File", maxLines = 1)
                    }
                }

                // Step 2: Preview Uploaded Card Image
                storedFile?.let { file ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(185.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.05f)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = File(file.localFilePath),
                                    contentDescription = "Document preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .graphicsLayer(rotationZ = rotationDeg)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { rotationDeg = (rotationDeg + 90f) % 360f }) {
                                    Icon(Icons.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rotate")
                                }
                                Button(
                                    onClick = {
                                        isProcessing = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = ocrProcessor.processImageFile(
                                                File(file.localFilePath),
                                                documentType
                                            )
                                            isProcessing = false
                                            res.onSuccess { data ->
                                                ocrCompleted = true
                                                fullName = data.fullName.ifBlank { fullName }
                                                guardianName = data.guardianOrFatherName.ifBlank { guardianName }
                                                dob = data.dob.ifBlank { dob }
                                                gender = data.gender.ifBlank { gender }
                                                address = data.address.ifBlank { address }
                                                aadhaarMasked = data.aadhaarMasked.ifBlank { aadhaarMasked }
                                                panNumber = data.panNumber.ifBlank { panNumber }
                                                statusMessage = data.confidenceNote
                                            }.onFailure { err ->
                                                errorMessage = "OCR failed: ${err.localizedMessage}. You may enter fields manually."
                                                ocrCompleted = true
                                            }
                                        }
                                    },
                                    enabled = !isProcessing,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isProcessing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Scanning…")
                                    } else {
                                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Run On-Device OCR")
                                    }
                                }
                            }
                        }
                    }
                }

                statusMessage?.let { msg ->
                    Surface(color = StatusReadyBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = StatusReadyFg, modifier = Modifier.padding(10.dp))
                    }
                }
                errorMessage?.let { err ->
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(10.dp))
                    }
                }

                // Step 3: Review & Manual Edit Fields
                if (ocrCompleted && storedFile != null) {
                    Text(
                        text = "Review & Confirm Extracted Details",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    when (documentType) {
                        OcrDocumentType.AADHAAR_FRONT -> {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dob,
                                    onValueChange = { dob = it },
                                    label = { Text("DOB / YOB") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = gender,
                                    onValueChange = { gender = it },
                                    label = { Text("Gender") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = aadhaarMasked,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }
                                    aadhaarMasked = if (digits.length >= 4) PiiMasking.maskAadhaar(digits) else raw
                                },
                                label = { Text("Masked Aadhaar (Last 4 digits only)") },
                                placeholder = { Text("XXXX-XXXX-1234") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OcrDocumentType.AADHAAR_BACK -> {
                            OutlinedTextField(
                                value = guardianName,
                                onValueChange = { guardianName = it },
                                label = { Text("Father / Husband / Care Of") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("Complete Address *") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OcrDocumentType.PAN -> {
                            val panOk = PiiMasking.isValidPan(panNumber)
                            OutlinedTextField(
                                value = panNumber,
                                onValueChange = { panNumber = it.uppercase(Locale.US).filter { ch -> ch.isLetterOrDigit() }.take(10) },
                                label = { Text("PAN Number (ABCDE1234F) *") },
                                isError = panNumber.isNotBlank() && !panOk,
                                supportingText = {
                                    Text(
                                        if (panOk) "Valid PAN format" else "Format: 5 letters + 4 digits + 1 letter"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Full Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = guardianName,
                                onValueChange = { guardianName = it },
                                label = { Text("Father's Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = dob,
                                onValueChange = { dob = it },
                                label = { Text("Date of Birth") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (documentType == OcrDocumentType.PAN && !PiiMasking.isValidPan(panNumber)) {
                                errorMessage = "Please enter a valid 10-character PAN number (e.g. ABCDE1234F)."
                                return@Button
                            }
                            val file = storedFile!!
                            val docId = UUID.randomUUID().toString()
                            val ocrId = UUID.randomUUID().toString()
                            val now = System.currentTimeMillis()
                            val safeAadhaar = if (aadhaarMasked.isNotBlank()) PiiMasking.maskAadhaar(aadhaarMasked) else ""

                            val extracted = ExtractedOcrData(
                                documentType = documentType,
                                fullName = fullName.trim(),
                                guardianOrFatherName = guardianName.trim(),
                                dob = dob.trim(),
                                gender = gender.trim(),
                                address = address.trim(),
                                aadhaarMasked = safeAadhaar,
                                panNumber = panNumber.trim().uppercase(Locale.US),
                                isPanValidFormat = PiiMasking.isValidPan(panNumber)
                            )

                            val section = if (documentType == OcrDocumentType.PAN) DocumentSection.PAN else DocumentSection.AADHAAR
                            val category = when (documentType) {
                                OcrDocumentType.AADHAAR_FRONT -> DocumentCategory.AADHAAR_FRONT
                                OcrDocumentType.AADHAAR_BACK -> DocumentCategory.AADHAAR_BACK
                                OcrDocumentType.PAN -> DocumentCategory.PAN_CARD
                            }

                            val doc = RegistryDocument(
                                id = docId,
                                userId = currentUserId,
                                applicationId = applicationId,
                                applicationNumber = applicationNumber,
                                partyId = partyId,
                                partyType = partyType.code,
                                section = section.code,
                                category = category.code,
                                fileName = "${partyType.labelEn}_${documentType.code}_${file.fileName}",
                                mimeType = file.mimeType,
                                fileSizeBytes = file.fileSizeBytes,
                                localFilePath = file.localFilePath,
                                cloudStoragePath = file.cloudStoragePath,
                                documentStatus = DocumentWorkflowStatus.OCR_COMPLETED.code,
                                verified = false,
                                notes = "Linked to ${partyType.labelEn}: ${fullName.ifBlank { partyDisplayLabel }}",
                                createdAtMillis = now,
                                updatedAtMillis = now
                            )

                            val ocrRecord = OcrRecordModel(
                                ocrId = ocrId,
                                applicationId = applicationId,
                                partyId = partyId,
                                partyType = partyType,
                                documentType = documentType,
                                documentId = docId,
                                extractedFields = extracted.toFieldMap(),
                                ocrStatus = OcrStatus.COMPLETED,
                                confirmedByUser = true,
                                confirmedAt = now,
                                createdAt = now,
                                updatedAt = now
                            )

                            onConfirmed(OcrConfirmedPayload(extracted, ocrRecord, doc))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Confirm & Auto-Fill ${partyType.labelEn}")
                    }
                }
            }
        }
    }
}
