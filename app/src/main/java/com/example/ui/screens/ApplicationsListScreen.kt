package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalLanguageCode
import com.example.core.i18n.tr
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryStatus
import com.example.ui.components.ApplicationSummaryCard
import com.example.ui.components.EmptyStatePanel

@Composable
fun ApplicationsListScreen(
    applications: List<RegistryApplication>,
    initialStatusFilter: RegistryStatus?,
    onCreateApplication: () -> Unit,
    onOpenApplication: (String) -> Unit,
    onExportCsv: (List<RegistryApplication>) -> Unit
) {
    val lang = LocalLanguageCode.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember(initialStatusFilter) { mutableStateOf(initialStatusFilter) }
    var showArchived by remember { mutableStateOf(false) }

    val filtered = remember(applications, searchQuery, selectedStatus, showArchived) {
        val q = searchQuery.trim().lowercase()
        applications.filter { app ->
            val archiveMatch = if (showArchived) app.archived else !app.archived
            val statusMatch = selectedStatus == null || app.statusEnum == selectedStatus
            val queryMatch = q.isBlank() ||
                app.applicationNumber.lowercase().contains(q) ||
                app.applicantName.lowercase().contains(q) ||
                app.applicantPhone.lowercase().contains(q) ||
                app.district.lowercase().contains(q) ||
                app.mauza.lowercase().contains(q) ||
                app.khataNumber.lowercase().contains(q) ||
                app.khesraNumber.lowercase().contains(q) ||
                app.jamabandiNumber.lowercase().contains(q) ||
                app.registryOfficeName.lowercase().contains(q)
            archiveMatch && statusMatch && queryMatch
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("applications_list_screen")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 1.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = tr("Registry Applications", "रजिस्ट्री आवेदन"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr(
                                "${filtered.size} record(s) shown",
                                "${filtered.size} रिकॉर्ड दिख रहे हैं"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onExportCsv(filtered) },
                            enabled = filtered.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("export_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Export CSV", modifier = Modifier.padding(end = 4.dp))
                            Text(tr("Excel/CSV", "एक्सेल/CSV"))
                        }
                        IconButton(
                            onClick = onCreateApplication,
                            modifier = Modifier.testTag("list_add_app_btn")
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Create Application",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            tr(
                                "Search applicant, phone, ID, Khata, Khesra, Mauza…",
                                "आवेदक, फोन, आईडी, खाता, खेसरा, मौज़ा खोजें…"
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("applications_search_field")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = showArchived,
                            onClick = { showArchived = !showArchived },
                            leadingIcon = {
                                Icon(Icons.Filled.Archive, contentDescription = null)
                            },
                            label = {
                                Text(if (showArchived) tr("Archived", "संग्रहीत") else tr("Active", "सक्रिय"))
                            }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatus = null },
                            label = { Text(tr("All Status", "सभी स्थिति")) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(RegistryStatus.entries) { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = {
                                selectedStatus = if (selectedStatus == status) null else status
                            },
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

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStatePanel(
                    icon = Icons.Filled.Description,
                    title = tr("No matching applications", "कोई मिलता-जुलता आवेदन नहीं"),
                    subtitle = tr(
                        "Try adjusting your filters or create a new Bihar registry application.",
                        "फ़िल्टर बदलें या नया बिहार रजिस्ट्री आवेदन बनाएँ।"
                    )
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { app ->
                    ApplicationSummaryCard(
                        application = app,
                        onClick = { onOpenApplication(app.id) }
                    )
                }
            }
        }
    }
}
