package com.example.ui.screens

import android.app.DatePickerDialog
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.branding.LocalBranding
import com.example.core.i18n.tr
import com.example.data.model.BiharReferenceData
import com.example.data.model.ChecklistItem
import com.example.data.model.OcrDocumentType
import com.example.data.model.OcrRecordModel
import com.example.data.model.PartyMember
import com.example.data.model.PartyType
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryComplianceValidator
import com.example.data.model.RegistryDocument
import com.example.data.model.RegistryStatus
import com.example.data.model.StatusHistoryEntry
import com.example.data.model.WitnessInfo
import com.example.ui.components.OcrCaptureReviewDialog
import com.example.ui.components.OcrConfirmedPayload
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingFg
import com.example.ui.theme.StatusReadyBg
import com.example.ui.theme.StatusReadyFg
import java.util.Calendar
import java.util.Locale
import java.util.UUID

private data class ActiveOcrTarget(
    val partyType: PartyType,
    val partyIndex: Int,
    val partyId: String,
    val partyLabel: String,
    val documentType: OcrDocumentType
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationFormScreen(
    existingApplication: RegistryApplication?,
    existingOcrRecords: List<OcrRecordModel>,
    existingDocuments: List<RegistryDocument>,
    currentUserId: String,
    defaultDeedWriterName: String,
    isBusy: Boolean,
    onNavigateBack: () -> Unit,
    onSave: (RegistryApplication, isDraft: Boolean, pendingOcrPayloads: List<OcrConfirmedPayload>) -> Unit
) {
    val context = LocalContext.current
    val branding = LocalBranding.current
    val isEdit = existingApplication != null
    val stableAppId = remember(existingApplication?.id) {
        existingApplication?.id?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString()
    }

    val steps = listOf(
        tr("1. Applicant", "1. आवेदक"),
        tr("2. Buyers + OCR", "2. क्रेता + OCR"),
        tr("3. Sellers + OCR", "3. विक्रेता + OCR"),
        tr("4. Bihar Land", "4. बिहार भूमि"),
        tr("5. Valuation", "5. मूल्यांकन"),
        tr("6. Office & Date", "6. कार्यालय/तिथि"),
        tr("7. Witnesses", "7. गवाह"),
        tr("8. Checklist", "8. सूची व टिप्पणी")
    )
    var currentStep by remember { mutableIntStateOf(0) }
    var validationErrors by remember { mutableStateOf<List<String>>(emptyList()) }
    var activeOcrTarget by remember { mutableStateOf<ActiveOcrTarget?>(null) }
    val pendingOcrPayloads = remember { mutableStateListOf<OcrConfirmedPayload>() }

    // Step 1: Applicant & Basic Info
    var deedType by remember { mutableStateOf(existingApplication?.deedType ?: BiharReferenceData.deedTypes.first()) }
    var applicantName by remember { mutableStateOf(existingApplication?.applicantName ?: "") }
    var applicantGuardian by remember { mutableStateOf(existingApplication?.applicantGuardianName ?: "") }
    var applicantPhone by remember { mutableStateOf(existingApplication?.applicantPhone ?: "") }
    var applicantEmail by remember { mutableStateOf(existingApplication?.applicantEmail ?: "") }
    var applicantAadhaar4 by remember { mutableStateOf(existingApplication?.applicantAadhaarLast4 ?: "") }
    var applicantPan by remember { mutableStateOf(existingApplication?.applicantPan ?: "") }
    var applicantAddress by remember { mutableStateOf(existingApplication?.applicantAddress ?: "") }

    // Step 2 & 3: Multiple Buyers & Sellers with isolated Party IDs
    val buyers = remember {
        mutableStateListOf<PartyMember>().apply {
            val initial = existingApplication?.buyerList
            if (!initial.isNullOrEmpty()) {
                addAll(initial.map { if (it.partyId.isBlank()) it.copy(partyId = UUID.randomUUID().toString()) else it })
            } else {
                add(PartyMember(partyId = UUID.randomUUID().toString()))
            }
        }
    }
    val sellers = remember {
        mutableStateListOf<PartyMember>().apply {
            val initial = existingApplication?.sellerList
            if (!initial.isNullOrEmpty()) {
                addAll(initial.map { if (it.partyId.isBlank()) it.copy(partyId = UUID.randomUUID().toString()) else it })
            } else {
                add(PartyMember(partyId = UUID.randomUUID().toString()))
            }
        }
    }

    // Step 4: Bihar Land Details & Boundaries
    var district by remember { mutableStateOf(existingApplication?.district?.ifBlank { "Patna" } ?: "Patna") }
    var subdivision by remember { mutableStateOf(existingApplication?.subdivision ?: "") }
    var anchal by remember { mutableStateOf(existingApplication?.anchal ?: "") }
    var mauza by remember { mutableStateOf(existingApplication?.mauza ?: "") }
    var thanaName by remember { mutableStateOf(existingApplication?.thanaName ?: "") }
    var thanaNumber by remember { mutableStateOf(existingApplication?.thanaNumber ?: "") }
    var khataNumber by remember { mutableStateOf(existingApplication?.khataNumber ?: "") }
    var khesraNumber by remember { mutableStateOf(existingApplication?.khesraNumber ?: "") }
    var jamabandiNumber by remember { mutableStateOf(existingApplication?.jamabandiNumber ?: "") }
    var rakbaArea by remember { mutableStateOf(existingApplication?.rakbaArea ?: "") }
    var rakbaUnit by remember { mutableStateOf(existingApplication?.rakbaUnit ?: BiharReferenceData.rakbaUnits.first()) }
    var landCategory by remember { mutableStateOf(existingApplication?.landCategory ?: BiharReferenceData.landCategories.first()) }
    var propertyAddress by remember { mutableStateOf(existingApplication?.propertyAddress ?: "") }
    var boundaryNorth by remember { mutableStateOf(existingApplication?.boundaryNorth ?: "") }
    var boundarySouth by remember { mutableStateOf(existingApplication?.boundarySouth ?: "") }
    var boundaryEast by remember { mutableStateOf(existingApplication?.boundaryEast ?: "") }
    var boundaryWest by remember { mutableStateOf(existingApplication?.boundaryWest ?: "") }

    // Step 5: Property Valuation & Transaction (PAN threshold strictly based on considerationAmount)
    var circleRate by remember { mutableStateOf(existingApplication?.circleRateValue?.takeIf { it > 0 }?.toLong()?.toString() ?: "") }
    var consideration by remember { mutableStateOf(existingApplication?.considerationAmount?.takeIf { it > 0 }?.toLong()?.toString() ?: "") }
    var stampDuty by remember { mutableStateOf(existingApplication?.stampDutyAmount?.takeIf { it > 0 }?.toLong()?.toString() ?: "") }
    var regFee by remember { mutableStateOf(existingApplication?.registrationFeeAmount?.takeIf { it > 0 }?.toLong()?.toString() ?: "") }
    var paymentMode by remember { mutableStateOf(existingApplication?.paymentMode ?: BiharReferenceData.paymentModes.first()) }
    var paymentRef by remember { mutableStateOf(existingApplication?.paymentReference ?: "") }
    var paymentDate by remember { mutableStateOf(existingApplication?.paymentDate ?: "") }

    val considerationValue = consideration.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val isPanMandatoryNow = BiharReferenceData.isPanMandatoryForAmount(considerationValue)

    // Step 6: Registry Office & Appointment
    var registryOfficeName by remember { mutableStateOf(existingApplication?.registryOfficeName ?: "") }
    var registryOfficeDistrict by remember { mutableStateOf(existingApplication?.registryOfficeDistrict?.ifBlank { district } ?: district) }
    var tokenNumber by remember { mutableStateOf(existingApplication?.tokenNumber ?: "") }
    var deedWriterName by remember { mutableStateOf(existingApplication?.deedWriterName?.ifBlank { defaultDeedWriterName } ?: defaultDeedWriterName) }
    var appointmentDate by remember { mutableStateOf(existingApplication?.appointmentDate ?: "") }
    var appointmentTime by remember { mutableStateOf(existingApplication?.appointmentTime ?: "11:00 AM") }
    var appointmentNotes by remember { mutableStateOf(existingApplication?.appointmentNotes ?: "") }

    // Step 7: Witnesses
    val witnesses = remember {
        mutableStateListOf<WitnessInfo>().apply {
            val initial = existingApplication?.witnessList
            if (!initial.isNullOrEmpty()) addAll(initial) else add(WitnessInfo(witnessId = UUID.randomUUID().toString()))
        }
    }

    // Step 8: Checklist & Remarks
    val checklist = remember {
        mutableStateListOf<ChecklistItem>().apply {
            addAll(existingApplication?.checklistItems ?: BiharReferenceData.defaultChecklist())
        }
    }
    var remarks by remember { mutableStateOf(existingApplication?.remarks ?: "") }

    fun pickDate(current: String, onPicked: (String) -> Unit) {
        val cal = Calendar.getInstance()
        val parts = current.split("-")
        if (parts.size == 3) {
            parts[0].toIntOrNull()?.let { cal.set(Calendar.YEAR, it) }
            parts[1].toIntOrNull()?.let { cal.set(Calendar.MONTH, (it - 1).coerceIn(0, 11)) }
            parts[2].toIntOrNull()?.let { cal.set(Calendar.DAY_OF_MONTH, it.coerceIn(1, 31)) }
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                onPicked(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun buildApplication(saveAsDraft: Boolean): RegistryApplication? {
        if (applicantName.trim().isEmpty()) {
            validationErrors = listOf("Applicant Full Name is required.")
            currentStep = 0
            return null
        }

        val cleanBuyers = buyers.filter { it.name.isNotBlank() || it.aadhaarFrontConfirmed || it.panConfirmed }.take(15)
        val cleanSellers = sellers.filter { it.name.isNotBlank() || it.aadhaarFrontConfirmed || it.panConfirmed }.take(15)
        val cleanWitnesses = witnesses.filter { it.name.isNotBlank() }.take(6)

        val targetStatus = when {
            saveAsDraft -> RegistryStatus.DRAFT.code
            existingApplication != null && existingApplication.statusEnum != RegistryStatus.DRAFT -> existingApplication.status
            appointmentDate.isNotBlank() -> RegistryStatus.APPOINTMENT_SCHEDULED.code
            else -> RegistryStatus.UNDER_VERIFICATION.code
        }

        val history = existingApplication?.statusHistory?.toMutableList() ?: mutableListOf()
        if (history.isEmpty()) {
            history.add(
                StatusHistoryEntry(
                    status = targetStatus,
                    remarks = if (saveAsDraft) "Saved as draft" else "Submitted with verified OCR",
                    changedAtMillis = System.currentTimeMillis(),
                    changedBy = defaultDeedWriterName.ifBlank { currentUserId }
                ).toMap()
            )
        }

        val candidate = RegistryApplication(
            id = stableAppId,
            userId = existingApplication?.userId?.ifBlank { currentUserId } ?: currentUserId,
            createdByName = existingApplication?.createdByName?.ifBlank { defaultDeedWriterName } ?: defaultDeedWriterName,
            applicationNumber = existingApplication?.applicationNumber ?: "",
            status = targetStatus,
            archived = existingApplication?.archived ?: false,
            deedType = deedType,
            applicantName = applicantName.trim(),
            applicantPhone = applicantPhone.trim(),
            district = district.trim(),
            mauza = mauza.trim(),
            appointmentDate = appointmentDate.trim(),
            appointmentTime = appointmentTime.trim(),
            registryOfficeName = registryOfficeName.trim(),
            applicantDetails = mapOf(
                "guardianName" to applicantGuardian.trim().take(120),
                "email" to applicantEmail.trim().take(160),
                "aadhaarLast4" to applicantAadhaar4.trim().take(12),
                "pan" to applicantPan.trim().uppercase(Locale.US).take(20),
                "address" to applicantAddress.trim().take(300)
            ),
            landDetails = mapOf(
                "subdivision" to subdivision.trim().take(80),
                "anchal" to anchal.trim().take(80),
                "thanaName" to thanaName.trim().take(80),
                "thanaNumber" to thanaNumber.trim().take(40),
                "khataNumber" to khataNumber.trim().take(60),
                "khesraNumber" to khesraNumber.trim().take(80),
                "jamabandiNumber" to jamabandiNumber.trim().take(60),
                "rakbaArea" to rakbaArea.trim().take(40),
                "rakbaUnit" to rakbaUnit.trim().take(30),
                "landCategory" to landCategory.trim().take(50),
                "propertyAddress" to propertyAddress.trim().take(300),
                "boundaryNorth" to boundaryNorth.trim().take(160),
                "boundarySouth" to boundarySouth.trim().take(160),
                "boundaryEast" to boundaryEast.trim().take(160),
                "boundaryWest" to boundaryWest.trim().take(160)
            ),
            valuationDetails = mapOf(
                "circleRateValue" to (circleRate.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0),
                "considerationAmount" to considerationValue,
                "stampDutyAmount" to (stampDuty.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0),
                "registrationFeeAmount" to (regFee.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0),
                "paymentMode" to paymentMode.trim().take(60),
                "paymentReference" to paymentRef.trim().take(100),
                "paymentDate" to paymentDate.trim().take(30),
                "registryOfficeDistrict" to registryOfficeDistrict.trim().take(80),
                "tokenNumber" to tokenNumber.trim().take(60),
                "deedWriterName" to deedWriterName.trim().take(120),
                "appointmentNotes" to appointmentNotes.trim().take(300)
            ),
            buyers = cleanBuyers.map { it.toMap() },
            sellers = cleanSellers.map { it.toMap() },
            witnesses = cleanWitnesses.map { it.toMap() },
            documentChecklist = checklist.map { it.toMap() },
            statusHistory = history,
            remarks = remarks.trim().take(1000),
            createdAtMillis = existingApplication?.createdAtMillis ?: System.currentTimeMillis(),
            updatedAtMillis = System.currentTimeMillis()
        )

        if (!saveAsDraft) {
            val allErrors = mutableListOf<String>()
            if (district.trim().isEmpty()) allErrors.add("Bihar District is required.")
            if (mauza.trim().isEmpty()) allErrors.add("Mauza / Revenue Village is required.")

            val combinedOcr = existingOcrRecords + pendingOcrPayloads.map { it.ocrRecord }
            val combinedDocs = existingDocuments + pendingOcrPayloads.map { it.document }
            val compliance = RegistryComplianceValidator.validateForFinalSubmission(candidate, combinedOcr, combinedDocs)
            allErrors.addAll(compliance.errors)

            if (allErrors.isNotEmpty()) {
                validationErrors = allErrors
                return null
            }
        }

        validationErrors = emptyList()
        return candidate
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isEdit) tr("Edit Application", "आवेदन संपादित करें")
                            else tr("New Registry Application", "नया रजिस्ट्री आवेदन"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${branding.companyName} • ${steps[currentStep]}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("form_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            buildApplication(saveAsDraft = true)?.let { onSave(it, true, pendingOcrPayloads.toList()) }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("save_draft_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Save Draft", "ड्राफ्ट सहेजें"))
                    }
                    if (currentStep < steps.lastIndex) {
                        Button(
                            onClick = { currentStep++ },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("next_step_button")
                        ) {
                            Text(tr("Next Section", "अगला भाग"))
                        }
                    } else {
                        Button(
                            onClick = {
                                buildApplication(saveAsDraft = false)?.let { onSave(it, false, pendingOcrPayloads.toList()) }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("submit_application_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Submit Final", "अंतिम सबमिट"))
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            ) {
                itemsIndexed(steps) { idx, label ->
                    FilterChip(
                        selected = currentStep == idx,
                        onClick = { currentStep = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("form_step_chip_$idx")
                    )
                }
            }

            // Dynamic ₹10,00,000 PAN Threshold Indicator Banner
            Surface(
                color = if (isPanMandatoryNow) StatusPendingBg else StatusReadyBg,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPanMandatoryNow) Icons.Filled.WarningAmber else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (isPanMandatoryNow) StatusPendingFg else StatusReadyFg,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isPanMandatoryNow) {
                            "Transaction Amount >= ₹10,00,000: PAN Card OCR is MANDATORY for every Buyer & Seller before final submission."
                        } else {
                            "Transaction Amount < ₹10,00,000: Aadhaar OCR is Mandatory; PAN OCR is Optional."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPanMandatoryNow) StatusPendingFg else StatusReadyFg,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (currentStep) {
                    0 -> {
                        FormDropdownField(
                            label = tr("Deed Type *", "डीड का प्रकार *"),
                            value = deedType,
                            options = BiharReferenceData.deedTypes,
                            onSelected = { deedType = it }
                        )
                        OutlinedTextField(
                            value = applicantName,
                            onValueChange = { applicantName = it },
                            label = { Text(tr("Applicant Full Name *", "आवेदक का पूरा नाम *")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_applicant_name")
                        )
                        OutlinedTextField(
                            value = applicantGuardian,
                            onValueChange = { applicantGuardian = it },
                            label = { Text(tr("Father / Husband Name", "पिता / पति का नाम")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = applicantPhone,
                                onValueChange = { applicantPhone = it.take(15) },
                                label = { Text(tr("Mobile Number", "मोबाइल नंबर")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = applicantAadhaar4,
                                onValueChange = { applicantAadhaar4 = it.filter(Char::isDigit).take(4) },
                                label = { Text(tr("Aadhaar Last 4", "आधार अंतिम 4 अंक")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = applicantPan,
                                onValueChange = { applicantPan = it.take(10).uppercase(Locale.US) },
                                label = { Text("PAN") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = applicantEmail,
                                onValueChange = { applicantEmail = it },
                                label = { Text(tr("Email", "ईमेल")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = applicantAddress,
                            onValueChange = { applicantAddress = it },
                            label = { Text(tr("Applicant Address", "आवेदक का पता")) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    1 -> {
                        PartyListSection(
                            title = tr("Buyers / Purchasers", "क्रेता विवरण"),
                            roleLabel = tr("Buyer", "क्रेता"),
                            partyType = PartyType.BUYER,
                            parties = buyers,
                            isPanMandatory = isPanMandatoryNow,
                            onLaunchOcr = { idx, party, docType ->
                                activeOcrTarget = ActiveOcrTarget(
                                    partyType = PartyType.BUYER,
                                    partyIndex = idx,
                                    partyId = party.partyId,
                                    partyLabel = party.name.ifBlank { "Buyer #${idx + 1}" },
                                    documentType = docType
                                )
                            }
                        )
                    }

                    2 -> {
                        PartyListSection(
                            title = tr("Sellers / Vendors", "विक्रेता विवरण"),
                            roleLabel = tr("Seller", "विक्रेता"),
                            partyType = PartyType.SELLER,
                            parties = sellers,
                            isPanMandatory = isPanMandatoryNow,
                            onLaunchOcr = { idx, party, docType ->
                                activeOcrTarget = ActiveOcrTarget(
                                    partyType = PartyType.SELLER,
                                    partyIndex = idx,
                                    partyId = party.partyId,
                                    partyLabel = party.name.ifBlank { "Seller #${idx + 1}" },
                                    documentType = docType
                                )
                            }
                        )
                    }

                    3 -> {
                        FormDropdownField(
                            label = tr("Bihar District (ज़िला) *", "बिहार ज़िला *"),
                            value = district,
                            options = BiharReferenceData.districts,
                            onSelected = {
                                district = it
                                if (registryOfficeDistrict.isBlank()) registryOfficeDistrict = it
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = subdivision, onValueChange = { subdivision = it }, label = { Text(tr("Subdivision (अनुमंडल)", "अनुमंडल")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = anchal, onValueChange = { anchal = it }, label = { Text(tr("Anchal / Circle (अंचल)", "अंचल")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = mauza, onValueChange = { mauza = it }, label = { Text(tr("Mauza / Revenue Village (मौज़ा) *", "मौज़ा *")) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("input_mauza"))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = thanaName, onValueChange = { thanaName = it }, label = { Text(tr("Thana Name (थाना)", "थाना नाम")) }, singleLine = true, modifier = Modifier.weight(1.4f))
                            OutlinedTextField(value = thanaNumber, onValueChange = { thanaNumber = it }, label = { Text(tr("Thana No.", "थाना सं.")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = khataNumber, onValueChange = { khataNumber = it }, label = { Text(tr("Khata No. (खाता)", "खाता सं.")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = khesraNumber, onValueChange = { khesraNumber = it }, label = { Text(tr("Khesra / Plot (खेसरा)", "खेसरा सं.")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = jamabandiNumber, onValueChange = { jamabandiNumber = it }, label = { Text(tr("Jamabandi / Volume-Page No. (जमाबंदी)", "जमाबंदी संख्या")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = rakbaArea,
                                onValueChange = { rakbaArea = it },
                                label = { Text(tr("Rakba / Area (रकबा)", "रकबा")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                FormDropdownField(
                                    label = tr("Unit (इकाई)", "इकाई"),
                                    value = rakbaUnit,
                                    options = BiharReferenceData.rakbaUnits,
                                    onSelected = { rakbaUnit = it }
                                )
                            }
                        }
                        FormDropdownField(label = tr("Land Category (भूमि श्रेणी)", "भूमि श्रेणी"), value = landCategory, options = BiharReferenceData.landCategories, onSelected = { landCategory = it })
                        OutlinedTextField(value = propertyAddress, onValueChange = { propertyAddress = it }, label = { Text(tr("Property Full Address / Landmark", "संपत्ति का पूरा पता")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        Text(tr("Property Boundaries (चौहद्दी)", "संपत्ति की चौहद्दी"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = boundaryNorth, onValueChange = { boundaryNorth = it }, label = { Text(tr("North (उत्तर)", "उत्तर")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = boundarySouth, onValueChange = { boundarySouth = it }, label = { Text(tr("South (दक्षिण)", "दक्षिण")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = boundaryEast, onValueChange = { boundaryEast = it }, label = { Text(tr("East (पूर्व)", "पूर्व")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = boundaryWest, onValueChange = { boundaryWest = it }, label = { Text(tr("West (पश्चिम)", "पश्चिम")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }

                    4 -> {
                        OutlinedTextField(
                            value = circleRate,
                            onValueChange = { circleRate = it.filter(Char::isDigit) },
                            label = { Text(tr("Govt. Circle Rate / MVR Value (₹)", "सरकारी सर्किल दर मूल्य (₹)")) },
                            supportingText = { Text("Used for stamp estimation only — does not trigger ₹10L PAN threshold") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = consideration,
                            onValueChange = { consideration = it.filter(Char::isDigit) },
                            label = { Text(tr("Registry Transaction / Consideration Amount (₹) *", "प्रतिफल / विक्रय राशि (₹) *")) },
                            supportingText = { Text("PAN OCR automatically becomes mandatory at ₹10,00,000 or more") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("input_consideration_amount")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = stampDuty,
                                onValueChange = { stampDuty = it.filter(Char::isDigit) },
                                label = { Text(tr("Stamp Duty (₹)", "स्टाम्प शुल्क (₹)")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = regFee,
                                onValueChange = { regFee = it.filter(Char::isDigit) },
                                label = { Text(tr("Registration Fee (₹)", "पंजीकरण शुल्क (₹)")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val base = maxOf(circleRate.toDoubleOrNull() ?: 0.0, considerationValue)
                                if (base > 0) {
                                    stampDuty = (base * 0.06).toLong().toString()
                                    regFee = (base * 0.02).toLong().toString()
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(tr("Estimate Bihar Stamp (6%) & Reg Fee (2%)", "अनुमानित स्टाम्प (6%) व शुल्क (2%) भरें"))
                        }
                        FormDropdownField(label = tr("Payment Mode", "भुगतान का माध्यम"), value = paymentMode, options = BiharReferenceData.paymentModes, onSelected = { paymentMode = it })
                        OutlinedTextField(value = paymentRef, onValueChange = { paymentRef = it }, label = { Text(tr("UTR / Cheque / DD Reference No.", "यूटीआर / चेक / डीडी नंबर")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = paymentDate,
                            onValueChange = { paymentDate = it },
                            label = { Text(tr("Payment Date (YYYY-MM-DD)", "भुगतान तिथि")) },
                            trailingIcon = {
                                IconButton(onClick = { pickDate(paymentDate) { paymentDate = it } }) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick payment date")
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    5 -> {
                        OutlinedTextField(value = registryOfficeName, onValueChange = { registryOfficeName = it }, label = { Text(tr("Sub-Registry Office (SRO / DSRO)", "रजिस्ट्री कार्यालय (SRO/DSRO)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        FormDropdownField(label = tr("Registry Office District", "कार्यालय का ज़िला"), value = registryOfficeDistrict.ifBlank { district }, options = BiharReferenceData.districts, onSelected = { registryOfficeDistrict = it })
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(value = tokenNumber, onValueChange = { tokenNumber = it }, label = { Text(tr("Token / Slot No.", "टोकन संख्या")) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = deedWriterName, onValueChange = { deedWriterName = it }, label = { Text(tr("Deed Writer / Advocate", "कातिब / अधिवक्ता")) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = appointmentDate,
                                onValueChange = { appointmentDate = it },
                                label = { Text(tr("Registry Date", "रजिस्ट्री तिथि")) },
                                placeholder = { Text("YYYY-MM-DD") },
                                trailingIcon = {
                                    IconButton(onClick = { pickDate(appointmentDate) { appointmentDate = it } }) {
                                        Icon(Icons.Filled.CalendarMonth, contentDescription = "Pick registry date")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(value = appointmentTime, onValueChange = { appointmentTime = it }, label = { Text(tr("Time Slot", "समय")) }, singleLine = true, modifier = Modifier.weight(0.9f))
                        }
                        OutlinedTextField(value = appointmentNotes, onValueChange = { appointmentNotes = it }, label = { Text(tr("Appointment Instructions / Notes", "अपॉइंटमेंट निर्देश / नोट्स")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }

                    6 -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Witnesses (${witnesses.size})", "गवाह विवरण (${witnesses.size})"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedButton(
                                onClick = { if (witnesses.size < 6) witnesses.add(WitnessInfo(witnessId = UUID.randomUUID().toString())) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("Add Witness", "गवाह जोड़ें"))
                            }
                        }
                        witnesses.forEachIndexed { idx, w ->
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${tr("Witness", "गवाह")} #${idx + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        if (witnesses.size > 1) {
                                            IconButton(onClick = { witnesses.removeAt(idx) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Remove witness")
                                            }
                                        }
                                    }
                                    OutlinedTextField(value = w.name, onValueChange = { witnesses[idx] = w.copy(name = it) }, label = { Text(tr("Full Name", "पूरा नाम")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = w.guardianName, onValueChange = { witnesses[idx] = w.copy(guardianName = it) }, label = { Text(tr("Father / Husband Name", "पिता / पति का नाम")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = w.phone, onValueChange = { witnesses[idx] = w.copy(phone = it.take(15)) }, label = { Text(tr("Phone", "फ़ोन")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(value = w.idNumber, onValueChange = { witnesses[idx] = w.copy(idNumber = it) }, label = { Text(tr("ID Number", "पहचान सं.")) }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    OutlinedTextField(value = w.address, onValueChange = { witnesses[idx] = w.copy(address = it) }, label = { Text(tr("Address", "पता")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    7 -> {
                        Text(tr("Required Document Checklist", "आवश्यक दस्तावेज़ सूची"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        checklist.forEachIndexed { idx, item ->
                            Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { checklist[idx] = item.copy(required = !item.required) }.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = item.required, onCheckedChange = { checklist[idx] = item.copy(required = it) })
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.label, style = MaterialTheme.typography.bodyMedium)
                                        Text(if (item.required) tr("Required", "आवश्यक") else tr("Optional", "वैकल्पिक"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text(tr("Additional Remarks / Case Notes", "अतिरिक्त टिप्पणी / नोट्स")) }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // OCR Capture & Review Dialog linked strictly to the chosen Buyer/Seller
    activeOcrTarget?.let { target ->
        OcrCaptureReviewDialog(
            applicationId = stableAppId,
            applicationNumber = existingApplication?.applicationNumber ?: "DRAFT",
            currentUserId = currentUserId,
            partyId = target.partyId,
            partyType = target.partyType,
            partyDisplayLabel = target.partyLabel,
            documentType = target.documentType,
            onConfirmed = { payload ->
                pendingOcrPayloads.add(payload)
                val list = if (target.partyType == PartyType.BUYER) buyers else sellers
                if (target.partyIndex in list.indices) {
                    val cur = list[target.partyIndex]
                    val ex = payload.extracted
                    list[target.partyIndex] = cur.copy(
                        name = ex.fullName.ifBlank { cur.name },
                        guardianName = ex.guardianOrFatherName.ifBlank { cur.guardianName },
                        dob = ex.dob.ifBlank { cur.dob },
                        gender = ex.gender.ifBlank { cur.gender },
                        address = ex.address.ifBlank { cur.address },
                        idNumber = ex.aadhaarMasked.ifBlank { cur.idNumber },
                        panNumber = ex.panNumber.ifBlank { cur.panNumber },
                        aadhaarOcrRecordId = if (target.documentType != OcrDocumentType.PAN) payload.ocrRecord.ocrId else cur.aadhaarOcrRecordId,
                        panOcrRecordId = if (target.documentType == OcrDocumentType.PAN) payload.ocrRecord.ocrId else cur.panOcrRecordId,
                        aadhaarFrontConfirmed = cur.aadhaarFrontConfirmed || target.documentType == OcrDocumentType.AADHAAR_FRONT,
                        aadhaarBackConfirmed = cur.aadhaarBackConfirmed || target.documentType == OcrDocumentType.AADHAAR_BACK,
                        panConfirmed = cur.panConfirmed || target.documentType == OcrDocumentType.PAN
                    )
                }
                activeOcrTarget = null
            },
            onDismiss = { activeOcrTarget = null }
        )
    }

    // Final Submission Validation Error Dialog (Mandatory Aadhaar / Conditional PAN >= ₹10L)
    if (validationErrors.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { validationErrors = emptyList() },
            title = { Text("Submission Compliance Check") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Please complete the mandatory items below before final submission (or use 'Save Draft' to continue later):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    validationErrors.forEach { err ->
                        Text("• $err", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { validationErrors = emptyList() }) { Text("Fix Items") }
            }
        )
    }
}

@Composable
private fun PartyListSection(
    title: String,
    roleLabel: String,
    partyType: PartyType,
    parties: MutableList<PartyMember>,
    isPanMandatory: Boolean,
    onLaunchOcr: (Int, PartyMember, OcrDocumentType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$title (${parties.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedButton(
            onClick = { if (parties.size < 15) parties.add(PartyMember(partyId = UUID.randomUUID().toString())) },
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("${tr("Add", "जोड़ें")} $roleLabel")
        }
    }

    parties.forEachIndexed { idx, party ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$roleLabel #${idx + 1}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    if (parties.size > 1) {
                        IconButton(onClick = { parties.removeAt(idx) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove $roleLabel")
                        }
                    }
                }

                // On-Device ML Kit OCR Action Row (Aadhaar Front, Aadhaar Back, PAN)
                Text("On-Device Identity OCR (Auto-Fill & Link)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onLaunchOcr(idx, party, OcrDocumentType.AADHAAR_FRONT) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (party.aadhaarFrontConfirmed) Icons.Filled.CheckCircle else Icons.Filled.DocumentScanner,
                            contentDescription = null,
                            tint = if (party.aadhaarFrontConfirmed) StatusReadyFg else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Aadhaar F*", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onLaunchOcr(idx, party, OcrDocumentType.AADHAAR_BACK) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (party.aadhaarBackConfirmed) Icons.Filled.CheckCircle else Icons.Filled.DocumentScanner,
                            contentDescription = null,
                            tint = if (party.aadhaarBackConfirmed) StatusReadyFg else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Aadhaar B*", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onLaunchOcr(idx, party, OcrDocumentType.PAN) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (party.panConfirmed) Icons.Filled.CheckCircle else Icons.Filled.DocumentScanner,
                            contentDescription = null,
                            tint = when {
                                party.panConfirmed -> StatusReadyFg
                                isPanMandatory -> StatusPendingFg
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPanMandatory) "PAN*" else "PAN", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }

                OutlinedTextField(value = party.name, onValueChange = { parties[idx] = party.copy(name = it) }, label = { Text(tr("Full Name *", "पूरा नाम *")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = party.guardianName, onValueChange = { parties[idx] = party.copy(guardianName = it) }, label = { Text(tr("Father / Husband Name", "पिता / पति का नाम")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = party.dob, onValueChange = { parties[idx] = party.copy(dob = it) }, label = { Text("DOB / YOB") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = party.gender, onValueChange = { parties[idx] = party.copy(gender = it) }, label = { Text("Gender") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = party.phone, onValueChange = { parties[idx] = party.copy(phone = it.take(15)) }, label = { Text(tr("Phone", "फ़ोन")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = party.sharePercent, onValueChange = { parties[idx] = party.copy(sharePercent = it) }, label = { Text(tr("Share %", "हिस्सा %")) }, singleLine = true, modifier = Modifier.weight(0.7f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = party.idNumber, onValueChange = { parties[idx] = party.copy(idNumber = it) }, label = { Text("Masked Aadhaar") }, placeholder = { Text("XXXX-XXXX-1234") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = party.panNumber,
                        onValueChange = { parties[idx] = party.copy(panNumber = it.uppercase(Locale.US).take(10)) },
                        label = { Text(if (isPanMandatory) "PAN *" else "PAN (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = party.address, onValueChange = { parties[idx] = party.copy(address = it) }, label = { Text(tr("Address", "पता")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormDropdownField(
    label: String,
    value: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
