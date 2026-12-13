package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.branding.BrandingConfig
import com.example.core.branding.LocalBranding
import com.example.core.i18n.LocalLanguageCode
import com.example.core.i18n.tr
import com.example.data.export.ExportManager
import com.example.data.local.AppLocalSettings
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryDocument
import com.example.data.model.UserAccount
import com.example.data.repository.TwoFactorSetupBundle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SealGold
import com.example.ui.theme.StatusReadyBg
import com.example.ui.theme.StatusReadyFg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsProfileScreen(
    currentUser: UserAccount,
    localSettings: AppLocalSettings,
    applications: List<RegistryApplication>,
    documents: List<RegistryDocument>,
    isBusy: Boolean,
    onSaveBranding: (BrandingConfig) -> Unit,
    onChangeLanguage: (String) -> Unit,
    onRememberSessionChange: (Boolean) -> Unit,
    onPrepareTwoFactor: () -> TwoFactorSetupBundle,
    onEnableTwoFactor: (secret: String, code: String, recoveryCodes: List<String>, onDone: (Result<Unit>) -> Unit) -> Unit,
    onDisableTwoFactor: () -> Unit,
    onOpenUserManagement: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAuditLogs: () -> Unit,
    onRestoreBackup: (List<RegistryApplication>) -> Unit,
    onLogout: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val branding = LocalBranding.current
    val exportManager = remember(context) { ExportManager(context) }

    var appName by remember(branding) { mutableStateOf(branding.appName) }
    var companyName by remember(branding) { mutableStateOf(branding.companyName) }
    var proprietorName by remember(branding) { mutableStateOf(branding.proprietorName) }
    var contactPhone by remember(branding) { mutableStateOf(branding.contactPhone) }
    var contactEmail by remember(branding) { mutableStateOf(branding.contactEmail) }
    var officeAddress by remember(branding) { mutableStateOf(branding.officeAddress) }
    var licenseNumber by remember(branding) { mutableStateOf(branding.licenseNumber) }
    var letterheadTitle by remember(branding) { mutableStateOf(branding.letterheadTitle) }
    var letterheadSubtitle by remember(branding) { mutableStateOf(branding.letterheadSubtitle) }
    var sessionTimeoutText by remember(branding) { mutableStateOf(branding.sessionTimeoutMinutes.toString()) }
    var newCategoryInput by remember { mutableStateOf("") }
    val customCategories = remember(branding) {
        mutableStateListOf<String>().apply { addAll(branding.customDocumentCategories) }
    }

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDisable2FaDialog by remember { mutableStateOf(false) }
    var twoFactorBundle by remember { mutableStateOf<TwoFactorSetupBundle?>(null) }
    var pendingCsvFile by remember { mutableStateOf<File?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val json = exportManager.buildBackupJson(branding, applications, documents)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    withContext(Dispatchers.Main) {
                        onMessage("Backup JSON exported successfully")
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        onMessage("Backup failed: ${e.localizedMessage}")
                    }
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("Empty backup file")
                    val parsed = exportManager.parseBackupApplications(text)
                    withContext(Dispatchers.Main) {
                        parsed.onSuccess { list ->
                            if (list.isEmpty()) onMessage("No applications found in backup file")
                            else onRestoreBackup(list)
                        }.onFailure {
                            onMessage("Invalid backup JSON: ${it.localizedMessage}")
                        }
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        onMessage("Restore failed: ${e.localizedMessage}")
                    }
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val src = pendingCsvFile
        if (uri != null && src != null) {
            scope.launch {
                exportManager.copyFileToUri(src, uri)
                    .onSuccess { onMessage("Sashi & Company Excel CSV exported") }
                    .onFailure { onMessage("CSV export failed: ${it.localizedMessage}") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Branded Company & User Identity Header
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_registry_emblem_1797147244893),
                        contentDescription = "${branding.appName} logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.5.dp, SealGold, RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = branding.appName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = branding.companyName,
                            style = MaterialTheme.typography.labelLarge,
                            color = SealGold,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${currentUser.fullName} (@${currentUser.userId}) • ${currentUser.accessLevel.labelEn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        // Administration, Analytics & Audit Hub
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = tr("Administration, Reports & Audit Trail", "प्रशासन, रिपोर्ट व ऑडिट लॉग"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (currentUser.isAdmin) {
                        Button(
                            onClick = onOpenUserManagement,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_user_mgmt_btn")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("User Management (Create / Reset / Access Control)")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenReports,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("settings_reports_btn")
                        ) {
                            Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analytics & Reports", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenAuditLogs,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("settings_audit_btn")
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Audit Trail", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Language Selection
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr("App Language (भाषा)", "ऐप की भाषा"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = LocalLanguageCode.current == "en",
                            onClick = { onChangeLanguage("en") },
                            label = { Text("English") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("lang_en_chip")
                        )
                        FilterChip(
                            selected = LocalLanguageCode.current == "hi",
                            onClick = { onChangeLanguage("hi") },
                            label = { Text("हिन्दी (Hindi)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("lang_hi_chip")
                        )
                    }
                }
            }
        }

        // Centralized Branding, Letterhead & Custom Document Categories
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Business, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr("Centralized Company Branding & PDF Config", "कंपनी ब्रांडिंग व पीडीएफ सेटिंग"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { appName = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("Application Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("Company Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proprietorName,
                        onValueChange = { proprietorName = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("Proprietor / Authorized Admin") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = contactPhone,
                            onValueChange = { contactPhone = it },
                            enabled = currentUser.isAdmin,
                            label = { Text("Contact Phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = licenseNumber,
                            onValueChange = { licenseNumber = it },
                            enabled = currentUser.isAdmin,
                            label = { Text("License No.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = contactEmail,
                        onValueChange = { contactEmail = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("Company Contact Email (For Support/PDF)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = officeAddress,
                        onValueChange = { officeAddress = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("Office Address") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                    OutlinedTextField(
                        value = letterheadTitle,
                        onValueChange = { letterheadTitle = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("PDF Letterhead Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = letterheadSubtitle,
                        onValueChange = { letterheadSubtitle = it },
                        enabled = currentUser.isAdmin,
                        label = { Text("PDF Letterhead Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sessionTimeoutText,
                        onValueChange = { sessionTimeoutText = it.filter { ch -> ch.isDigit() } },
                        enabled = currentUser.isAdmin,
                        label = { Text("Session Inactivity Timeout (Minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (currentUser.isAdmin) {
                        HorizontalDivider()
                        Text(
                            text = "Custom Document Categories",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newCategoryInput,
                                onValueChange = { newCategoryInput = it },
                                label = { Text("Add Custom Category") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val clean = newCategoryInput.trim()
                                    if (clean.isNotBlank() && customCategories.none { it.equals(clean, ignoreCase = true) }) {
                                        customCategories.add(clean)
                                        newCategoryInput = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add category")
                            }
                        }
                        if (customCategories.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                customCategories.forEach { cat ->
                                    InputChip(
                                        selected = false,
                                        onClick = { customCategories.remove(cat) },
                                        label = { Text(cat) },
                                        trailingIcon = {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSaveBranding(
                                    branding.copy(
                                        appName = appName.trim().ifBlank { BrandingConfig.DEFAULT_APP_NAME },
                                        companyName = companyName.trim().ifBlank { BrandingConfig.DEFAULT_COMPANY_NAME },
                                        proprietorName = proprietorName.trim(),
                                        contactPhone = contactPhone.trim(),
                                        contactEmail = contactEmail.trim(),
                                        officeAddress = officeAddress.trim(),
                                        licenseNumber = licenseNumber.trim(),
                                        letterheadTitle = letterheadTitle.trim(),
                                        letterheadSubtitle = letterheadSubtitle.trim(),
                                        sessionTimeoutMinutes = sessionTimeoutText.toIntOrNull()?.coerceIn(5, 1440) ?: 60,
                                        customDocumentCategories = customCategories.toList()
                                    )
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_btn")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Save Centralized Branding & Settings", "ब्रांडिंग व सेटिंग सहेजें"))
                        }
                    }
                }
            }
        }

        // Backup, Restore & Branded Excel/CSV Export
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr("Backup, Restore & Excel Export", "बैकअप, रिस्टोर व एक्सेल निर्यात"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { saveBackupLauncher.launch("Sashi_Company_Registry_Backup.json") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("backup_json_btn")
                        ) {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Backup JSON", "बैकअप"))
                        }
                        OutlinedButton(
                            onClick = { restoreBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("restore_json_btn")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Restore", "रिस्टोर"))
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                exportManager.generateApplicationsCsv(applications, branding)
                                    .onSuccess { file ->
                                        pendingCsvFile = file
                                        saveCsvLauncher.launch(file.name)
                                    }
                                    .onFailure { onMessage("CSV export failed: ${it.localizedMessage}") }
                            }
                        },
                        enabled = applications.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Branded Excel / CSV (${branding.companyName})")
                    }
                }
            }
        }

        // Security, Future-Ready 2FA (Google Authenticator TOTP) & Logout
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = tr("Account Security & Future-Ready 2FA", "खाता सुरक्षा व 2FA"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Google Authenticator TOTP 2FA Panel
                    Surface(
                        color = if (currentUser.twoFactorEnabled) StatusReadyBg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.PhonelinkLock,
                                        contentDescription = null,
                                        tint = if (currentUser.twoFactorEnabled) StatusReadyFg else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Google Authenticator (TOTP 2FA)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (currentUser.twoFactorEnabled) {
                                                "ACTIVE • Step-2 verification enabled"
                                            } else {
                                                "Disabled by default • Optional extra protection"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (currentUser.twoFactorEnabled) StatusReadyFg else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (currentUser.twoFactorEnabled) {
                                OutlinedButton(
                                    onClick = { showDisable2FaDialog = true },
                                    modifier = Modifier.fillMaxWidth().testTag("disable_2fa_btn")
                                ) {
                                    Text("Disable Google Authenticator 2FA")
                                }
                            } else {
                                Button(
                                    onClick = { twoFactorBundle = onPrepareTwoFactor() },
                                    modifier = Modifier.fillMaxWidth().testTag("enable_2fa_btn")
                                ) {
                                    Text("Setup Google Authenticator (QR + Recovery Codes)")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Remember Login Session", "लॉगिन सत्र याद रखें"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                tr(
                                    "Stay signed in until inactivity timeout (${branding.sessionTimeoutMinutes} min)",
                                    "निष्क्रियता समय (${branding.sessionTimeoutMinutes} मिनट) तक लॉगिन रहें"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = localSettings.rememberSession,
                            onCheckedChange = onRememberSessionChange
                        )
                    }

                    Text(
                        text = "Active Session User ID: ${currentUser.userId}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { showLogoutDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("logout_button")
                    ) {
                        Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Sign Out", "लॉगआउट करें"))
                    }
                }
            }
        }
    }

    twoFactorBundle?.let { bundle ->
        TwoFactorSetupDialog(
            bundle = bundle,
            onVerifyAndEnable = { code, onDone ->
                onEnableTwoFactor(bundle.secretBase32, code, bundle.recoveryCodes, onDone)
            },
            onDismiss = { twoFactorBundle = null }
        )
    }

    if (showDisable2FaDialog) {
        AlertDialog(
            onDismissRequest = { showDisable2FaDialog = false },
            title = { Text("Disable 2FA?") },
            text = { Text("Disable Google Authenticator 2FA for @${currentUser.userId}? You can re-enable it anytime.") },
            confirmButton = {
                Button(onClick = {
                    showDisable2FaDialog = false
                    onDisableTwoFactor()
                }) { Text("Disable") }
            },
            dismissButton = {
                TextButton(onClick = { showDisable2FaDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(tr("Sign Out?", "लॉगआउट करें?")) },
            text = {
                Text(
                    tr(
                        "You will be signed out of ${branding.appName} (${branding.companyName}). All registry records remain safely stored in the database.",
                        "आप ${branding.appName} से लॉगआउट हो जाएँगे। आपका सारा डेटा डेटाबेस में सुरक्षित रहेगा।"
                    )
                )
            },
            confirmButton = {
                Button(onClick = {
                    showLogoutDialog = false
                    onLogout()
                }) {
                    Text(tr("Sign Out", "लॉगआउट"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(tr("Cancel", "रद्द करें"))
                }
            }
        )
    }
}
