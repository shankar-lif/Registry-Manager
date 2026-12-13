package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.core.branding.LocalBranding
import com.example.data.export.ExportManager
import com.example.data.model.AuditLogModel
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryStatus
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.viewmodel.AnalyticsSnapshot
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

private enum class ReportType(val label: String) {
    DAILY("Daily Report"),
    WEEKLY("Weekly Report"),
    MONTHLY("Monthly Report"),
    YEARLY("Yearly Report"),
    APPOINTMENTS("Appointment Report"),
    COMPLETED("Completed Report"),
    PENDING("Pending Report"),
    USER_ACTIVITY("User Activity Report")
}

@Composable
fun ReportsAnalyticsScreen(
    applications: List<RegistryApplication>,
    auditLogs: List<AuditLogModel>,
    analytics: AnalyticsSnapshot,
    onNavigateBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val branding = LocalBranding.current
    val exportManager = remember(context) { ExportManager(context) }
    val inrFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }

    var selectedReportType by remember { mutableStateOf(ReportType.MONTHLY) }
    var statusFilter by remember { mutableStateOf<RegistryStatus?>(null) }
    var officeFilter by remember { mutableStateOf("All Offices") }
    var userFilter by remember { mutableStateOf("All Users") }

    val activeApps = remember(applications) { applications.filterNot { it.archived } }
    val offices = remember(activeApps) {
        listOf("All Offices") + activeApps.map { it.registryOfficeName.ifBlank { "${it.district} SRO" } }.distinct().sorted()
    }
    val users = remember(activeApps) {
        listOf("All Users") + activeApps.map { it.createdByName.ifBlank { it.userId.ifBlank { "Admin" } } }.distinct().sorted()
    }

    val reportApps = remember(activeApps, selectedReportType, statusFilter, officeFilter, userFilter) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val cutoffMillis = when (selectedReportType) {
            ReportType.DAILY -> now - 24L * 60 * 60 * 1000
            ReportType.WEEKLY -> now - 7L * 24 * 60 * 60 * 1000
            ReportType.MONTHLY -> now - 30L * 24 * 60 * 60 * 1000
            ReportType.YEARLY -> {
                cal.add(Calendar.YEAR, -1)
                cal.timeInMillis
            }
            else -> 0L
        }
        val completedSet = setOf(
            RegistryStatus.REGISTRY_COMPLETED,
            RegistryStatus.FINAL_DEED_UPLOADED,
            RegistryStatus.DELIVERED,
            RegistryStatus.CLOSED
        )

        activeApps.filter { app ->
            val matchesType = when (selectedReportType) {
                ReportType.DAILY, ReportType.WEEKLY, ReportType.MONTHLY, ReportType.YEARLY ->
                    app.createdAtMillis >= cutoffMillis
                ReportType.APPOINTMENTS -> app.appointmentDate.isNotBlank()
                ReportType.COMPLETED -> app.statusEnum in completedSet
                ReportType.PENDING -> !app.statusEnum.terminal && app.statusEnum !in completedSet
                ReportType.USER_ACTIVITY -> true
            }
            val matchesStatus = statusFilter == null || app.statusEnum == statusFilter
            val appOffice = app.registryOfficeName.ifBlank { "${app.district} SRO" }
            val matchesOffice = officeFilter == "All Offices" || appOffice == officeFilter
            val appUser = app.createdByName.ifBlank { app.userId.ifBlank { "Admin" } }
            val matchesUser = userFilter == "All Users" || appUser == userFilter
            matchesType && matchesStatus && matchesOffice && matchesUser
        }
    }

    val filterSummary = "$officeFilter | $userFilter | ${statusFilter?.labelEn ?: "All Statuses"}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("reports_analytics_screen")
    ) {
        Surface(color = RoyalBlue, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureWhite)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Analytics & Reports", style = MaterialTheme.typography.titleLarge, color = PureWhite, fontWeight = FontWeight.Bold)
                    Text("${branding.companyName} • Live Database Intelligence", style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.85f))
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Analytics Overview
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Key Performance & Document Statistics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Total Consideration Volume: ${inrFormat.format(analytics.totalConsiderationVolume)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Documents: ${analytics.totalDocuments} total (Aadhaar: ${analytics.aadhaarDocs} • PAN: ${analytics.panDocs} • Other: ${analytics.otherDocs}) | Verified: ${analytics.verifiedDocs} | Confirmed OCR: ${analytics.confirmedOcrCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (analytics.byStatus.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Applications by Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            val maxCount = (analytics.byStatus.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                            analytics.byStatus.forEach { (status, count) ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(status.labelEn, style = MaterialTheme.typography.bodySmall)
                                        Text("$count", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                                    }
                                    LinearProgressIndicator(
                                        progress = { count.toFloat() / maxCount.toFloat() },
                                        modifier = Modifier.fillMaxWidth().height(6.dp)
                                    )
                                }
                            }
                        }

                        if (analytics.byRegistryOffice.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("By Registry Office", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            analytics.byRegistryOffice.forEach { (office, count) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(office, style = MaterialTheme.typography.bodySmall)
                                    Text("$count app(s)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
                                }
                            }
                        }

                        if (analytics.monthlyCounts.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("Monthly Breakdown", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            analytics.monthlyCounts.forEach { (month, count) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(month, style = MaterialTheme.typography.bodySmall)
                                    Text("$count app(s)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
                                }
                            }
                        }

                        if (analytics.byUser.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text("By User", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            analytics.byUser.forEach { (user, count) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(user, style = MaterialTheme.typography.bodySmall)
                                    Text("$count app(s)", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily))
                                }
                            }
                        }
                    }
                }
            }

            // Report Builder & Exports
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Generate Branded ${branding.companyName} Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReportType.entries) { rt ->
                                FilterChip(
                                    selected = selectedReportType == rt,
                                    onClick = { selectedReportType = rt },
                                    label = { Text(rt.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }

                        FormDropdownField(
                            label = "Filter by Registry Office",
                            value = officeFilter,
                            options = offices,
                            onSelected = { officeFilter = it }
                        )
                        FormDropdownField(
                            label = "Filter by User",
                            value = userFilter,
                            options = users,
                            onSelected = { userFilter = it }
                        )

                        Text(
                            text = "Matching Records: ${reportApps.size} application(s)" +
                                if (selectedReportType == ReportType.USER_ACTIVITY) " • ${auditLogs.size} audit event(s)" else "",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val logsForReport = if (selectedReportType == ReportType.USER_ACTIVITY) auditLogs else emptyList()
                                        exportManager.generateReportPdf(
                                            reportTitle = selectedReportType.label,
                                            filterSummary = filterSummary,
                                            applications = reportApps,
                                            auditLogs = logsForReport,
                                            branding = branding
                                        ).onSuccess { file ->
                                            exportManager.shareFile(context, file, "application/pdf", "Share ${selectedReportType.label} PDF")
                                        }.onFailure { onMessage("PDF failed: ${it.localizedMessage}") }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("export_report_pdf_btn")
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        exportManager.generateApplicationsCsv(
                                            applications = reportApps,
                                            branding = branding,
                                            reportPrefix = selectedReportType.name
                                        ).onSuccess { file ->
                                            exportManager.shareFile(context, file, "text/csv", "Share Excel/CSV Report")
                                        }.onFailure { onMessage("CSV failed: ${it.localizedMessage}") }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).testTag("export_report_csv_btn")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Excel/CSV", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        val logsForReport = if (selectedReportType == ReportType.USER_ACTIVITY) auditLogs else emptyList()
                                        exportManager.generateReportPdf(
                                            reportTitle = selectedReportType.label,
                                            filterSummary = filterSummary,
                                            applications = reportApps,
                                            auditLogs = logsForReport,
                                            branding = branding
                                        ).onSuccess { file ->
                                            exportManager.printPdf(context, file, "${branding.companyName} ${selectedReportType.label}")
                                        }.onFailure { onMessage("Print failed: ${it.localizedMessage}") }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}
