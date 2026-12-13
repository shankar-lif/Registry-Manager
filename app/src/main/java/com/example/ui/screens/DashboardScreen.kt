package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.branding.LocalBranding
import com.example.core.i18n.LocalLanguageCode
import com.example.core.i18n.tr
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryStatus
import com.example.data.model.UserAccount
import com.example.ui.components.ApplicationSummaryCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KpiTileCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.AzureBlue
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.SealGold
import com.example.ui.theme.StatusCancelledFg
import com.example.ui.theme.StatusCompletedFg
import com.example.ui.theme.StatusDraftFg
import com.example.ui.theme.StatusPendingFg
import com.example.ui.theme.StatusReadyFg
import com.example.ui.theme.StatusScheduledFg
import com.example.ui.theme.StatusVerifyFg
import com.example.ui.viewmodel.DashboardMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    currentUser: UserAccount,
    applications: List<RegistryApplication>,
    metrics: DashboardMetrics,
    onCreateApplication: () -> Unit,
    onOpenApplication: (String) -> Unit,
    onOpenAllApplications: (RegistryStatus?) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenAuditLogs: () -> Unit
) {
    val branding = LocalBranding.current
    val lang = LocalLanguageCode.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<RegistryStatus?>(null) }

    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val activeApps = remember(applications) { applications.filterNot { it.archived } }

    val upcomingApps = remember(activeApps, todayStr) {
        activeApps
            .filter { it.appointmentDate.isNotBlank() && it.appointmentDate >= todayStr && !it.statusEnum.terminal }
            .sortedBy { it.appointmentDate }
            .take(5)
    }

    val filteredRecent = remember(activeApps, searchQuery, selectedStatus) {
        val q = searchQuery.trim().lowercase()
        activeApps.filter { app ->
            val matchesStatus = selectedStatus == null || app.statusEnum == selectedStatus
            val matchesSearch = q.isBlank() ||
                app.applicationNumber.lowercase().contains(q) ||
                app.applicantName.lowercase().contains(q) ||
                app.district.lowercase().contains(q) ||
                app.mauza.lowercase().contains(q) ||
                app.khataNumber.lowercase().contains(q) ||
                app.khesraNumber.lowercase().contains(q) ||
                app.registryOfficeName.lowercase().contains(q)
            matchesStatus && matchesSearch
        }.take(10)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Executive Sashi & Company Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(RoyalBlueDark, RoyalBlue, AzureBlue)))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_registry_banner_1797147242803),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.22f,
                    modifier = Modifier.matchParentSize()
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = branding.appName,
                                style = MaterialTheme.typography.titleLarge,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${branding.companyName}  •  ${currentUser.fullName} (${currentUser.accessLevel.labelEn})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6E8FF),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (currentUser.canEditApplications) {
                            Surface(
                                onClick = onCreateApplication,
                                shape = RoundedCornerShape(12.dp),
                                color = SealGold,
                                modifier = Modifier.testTag("dashboard_quick_new_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "New Registry", tint = PureWhite, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr("New", "नया"), style = MaterialTheme.typography.labelMedium, color = PureWhite, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = tr(
                                    "Search ID, applicant, mauza, khata, khesra…",
                                    "आईडी, आवेदक, मौज़ा, खाता, खेसरा खोजें…"
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = PureWhite,
                            unfocusedContainerColor = PureWhite,
                            focusedTextColor = Color(0xFF0E1B2A),
                            unfocusedTextColor = Color(0xFF0E1B2A),
                            focusedBorderColor = SealGold,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("dashboard_search_input")
                    )
                }
            }
        }

        // Quick Module Shortcuts (Analytics/Reports, Audit Trail, Admin Users)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedButton(
                        onClick = onOpenReports,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("dashboard_reports_btn")
                    ) {
                        Icon(Icons.Filled.BarChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Analytics & Reports")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onOpenAuditLogs,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("dashboard_audit_btn")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audit Trail")
                    }
                }
                if (currentUser.isAdmin) {
                    item {
                        OutlinedButton(
                            onClick = onOpenUsers,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("dashboard_users_btn")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("User Management")
                        }
                    }
                }
            }
        }

        // Dynamic Database KPI Grid (10 Tiles / 5 Rows)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeaderRow(
                    title = tr("Registry Overview", "रजिस्ट्री सारांश"),
                    actionLabel = tr("Reports", "रिपोर्ट"),
                    onActionClick = onOpenReports
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTileCard(
                        title = tr("Total Applications", "कुल आवेदन"),
                        count = metrics.total,
                        icon = Icons.Filled.FolderOpen,
                        accentColor = RoyalBlue,
                        onClick = { onOpenAllApplications(null) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_total"
                    )
                    KpiTileCard(
                        title = tr("Draft Applications", "ड्राफ्ट आवेदन"),
                        count = metrics.draft,
                        icon = Icons.Filled.EditNote,
                        accentColor = StatusDraftFg,
                        onClick = { onOpenAllApplications(RegistryStatus.DRAFT) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_draft"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTileCard(
                        title = tr("Documents Pending", "दस्तावेज़ लंबित"),
                        count = metrics.pendingDocuments,
                        icon = Icons.Filled.PendingActions,
                        accentColor = StatusPendingFg,
                        onClick = { onOpenAllApplications(RegistryStatus.DOCUMENTS_PENDING) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_pending_docs"
                    )
                    KpiTileCard(
                        title = tr("OCR Pending", "ओसीआर लंबित"),
                        count = metrics.ocrPending,
                        icon = Icons.Filled.DocumentScanner,
                        accentColor = StatusPendingFg,
                        onClick = { onOpenAllApplications(RegistryStatus.OCR_PENDING) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_ocr_pending"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTileCard(
                        title = tr("Under Verification", "सत्यापन लंबित"),
                        count = metrics.underVerification,
                        icon = Icons.Filled.FactCheck,
                        accentColor = StatusVerifyFg,
                        onClick = { onOpenAllApplications(RegistryStatus.UNDER_VERIFICATION) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_verification"
                    )
                    KpiTileCard(
                        title = tr("Ready for Registry", "रजिस्ट्री हेतु तैयार"),
                        count = metrics.readyForRegistry,
                        icon = Icons.Filled.CheckCircle,
                        accentColor = StatusReadyFg,
                        onClick = { onOpenAllApplications(RegistryStatus.READY_FOR_REGISTRY) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_ready"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTileCard(
                        title = tr("Upcoming Dates", "आगामी अपॉइंटमेंट"),
                        count = metrics.upcomingAppointments,
                        icon = Icons.Filled.EventAvailable,
                        accentColor = StatusScheduledFg,
                        onClick = onOpenCalendar,
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_upcoming"
                    )
                    KpiTileCard(
                        title = tr("Completed Registries", "पूर्ण रजिस्ट्री"),
                        count = metrics.completed,
                        icon = Icons.Filled.TaskAlt,
                        accentColor = StatusCompletedFg,
                        onClick = { onOpenAllApplications(RegistryStatus.REGISTRY_COMPLETED) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_completed"
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiTileCard(
                        title = tr("Active / Pending", "सक्रिय / लंबित"),
                        count = metrics.pendingApplications,
                        icon = Icons.Filled.Description,
                        accentColor = AzureBlue,
                        onClick = { onOpenAllApplications(null) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_pending_apps"
                    )
                    KpiTileCard(
                        title = tr("Cancelled", "रद्द आवेदन"),
                        count = metrics.cancelled,
                        icon = Icons.Filled.Cancel,
                        accentColor = StatusCancelledFg,
                        onClick = { onOpenAllApplications(RegistryStatus.CANCELLED) },
                        modifier = Modifier.weight(1f),
                        testTag = "kpi_cancelled"
                    )
                }
            }
        }

        // Upcoming Registry Appointments Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeaderRow(
                    title = tr("Upcoming Registry Dates", "आगामी रजिस्ट्री तिथियाँ"),
                    actionLabel = tr("Calendar", "कैलेंडर"),
                    onActionClick = onOpenCalendar,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                if (upcomingApps.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = tr("No upcoming registry appointments scheduled yet.", "अभी कोई आगामी रजिस्ट्री अपॉइंटमेंट निर्धारित नहीं है।"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(upcomingApps, key = { it.id }) { app ->
                            Card(
                                onClick = { onOpenApplication(app.id) },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.width(248.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            text = app.appointmentDate,
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = app.appointmentTime.ifBlank { "Slot TBD" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(app.applicantName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = app.registryOfficeName.ifBlank { "${app.district} SRO" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Status Filter Chips + Recent Applications
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeaderRow(
                    title = tr("Recent Applications", "हाल के आवेदन"),
                    actionLabel = tr("All (${activeApps.size})", "सभी (${activeApps.size})"),
                    onActionClick = { onOpenAllApplications(selectedStatus) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatus = null },
                            label = { Text(tr("All", "सभी")) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(RegistryStatus.entries) { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = if (selectedStatus == status) null else status },
                            label = { Text(status.displayLabel(lang)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        if (filteredRecent.isEmpty()) {
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EmptyStatePanel(
                        icon = Icons.Filled.Description,
                        title = tr("No Registry Applications Found", "कोई रजिस्ट्री आवेदन नहीं मिला"),
                        subtitle = tr(
                            "Tap + New to create a Bihar land registry application with ML Kit Aadhaar & PAN OCR.",
                            "नया बिहार भूमि रजिस्ट्री आवेदन बनाने के लिए + नया दबाएँ।"
                        )
                    )
                }
            }
        } else {
            items(filteredRecent, key = { it.id }) { app ->
                ApplicationSummaryCard(
                    application = app,
                    onClick = { onOpenApplication(app.id) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}
