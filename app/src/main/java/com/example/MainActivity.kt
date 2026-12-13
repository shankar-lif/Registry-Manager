package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.branding.BrandingConfig
import com.example.core.branding.LocalBranding
import com.example.core.i18n.LocalLanguageCode
import com.example.core.i18n.tr
import com.example.data.db.AppDatabase
import com.example.data.export.ExportManager
import com.example.data.local.AppLocalSettings
import com.example.data.local.LocalPreferences
import com.example.data.model.RegistryApplication
import com.example.data.model.RegistryStatus
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.RegistryDataRepository
import com.example.data.storage.DocumentStorageManager
import com.example.ui.screens.ApplicationDetailScreen
import com.example.ui.screens.ApplicationFormScreen
import com.example.ui.screens.ApplicationsListScreen
import com.example.ui.screens.AuditLogsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.ReportsAnalyticsScreen
import com.example.ui.screens.SettingsProfileScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UserManagementScreen
import com.example.ui.theme.BiharRegistryTheme
import com.example.ui.viewmodel.RegistryViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_APPLICATIONS = "applications"
private const val ROUTE_CALENDAR = "calendar"
private const val ROUTE_DOCUMENTS = "documents"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_FORM_NEW = "application_form_new"
private const val ROUTE_FORM_EDIT = "application_form_edit/{appId}"
private const val ROUTE_DETAIL = "application_detail/{appId}"
private const val ROUTE_USERS = "admin_users"
private const val ROUTE_REPORTS = "analytics_reports"
private const val ROUTE_AUDIT_LOGS = "audit_logs"

private data class BottomNavTab(
    val route: String,
    val labelEn: String,
    val labelHi: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BiharRegistryTheme {
                BiharRegistryRootApp()
            }
        }
    }
}

@Composable
fun BiharRegistryRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appDb = remember(context) { AppDatabase.getInstance(context) }
    val repository = remember(appDb) { RegistryDataRepository(appDb) }
    val storageManager = remember(context) { DocumentStorageManager(context) }
    val localPrefs = remember(context) { LocalPreferences(context) }

    val localSettings by localPrefs.settingsFlow.collectAsStateWithLifecycle(initialValue = AppLocalSettings())
    val brandingConfig by repository.observeBrandingConfig().collectAsStateWithLifecycle(initialValue = BrandingConfig())

    var currentUser by remember { mutableStateOf<UserAccount?>(null) }
    var hasAdminAccount by remember { mutableStateOf(true) }
    var splashDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val prefsSnapshot = localPrefs.settingsFlow.first()
        val brandingSnapshot = repository.observeBrandingConfig().first()
        hasAdminAccount = repository.hasAdminAccount()

        delay(800)

        if (hasAdminAccount && prefsSnapshot.rememberSession && prefsSnapshot.activeUserId.isNotBlank()) {
            val timeoutMs = brandingSnapshot.sessionTimeoutMinutes.coerceAtLeast(5) * 60_000L
            val elapsedMs = System.currentTimeMillis() - prefsSnapshot.lastActivityAtMillis
            val sessionExpired = prefsSnapshot.lastActivityAtMillis > 0L && elapsedMs > timeoutMs
            if (!sessionExpired) {
                val restored = repository.validateActiveSessionUser(prefsSnapshot.activeUserId)
                if (restored != null) {
                    currentUser = restored
                    localPrefs.touchLastActivity()
                } else {
                    localPrefs.clearSession()
                }
            } else {
                localPrefs.clearSession()
            }
        }
        splashDone = true
    }

    CompositionLocalProvider(
        LocalLanguageCode provides localSettings.languageCode,
        LocalBranding provides brandingConfig
    ) {
        if (!splashDone) {
            SplashScreen()
        } else if (currentUser == null) {
            AuthScreen(
                repository = repository,
                hasAdminAccount = hasAdminAccount,
                rememberSession = localSettings.rememberSession,
                onRememberSessionChange = { enabled ->
                    scope.launch { localPrefs.setRememberSession(enabled) }
                },
                onAuthSuccess = { user, rememberChoice ->
                    hasAdminAccount = true
                    currentUser = user
                    scope.launch {
                        localPrefs.saveActiveSession(user.userId, rememberChoice)
                    }
                }
            )
        } else {
            val user = currentUser!!
            key(user.id) {
                AuthenticatedRegistryApp(
                    repository = repository,
                    storageManager = storageManager,
                    initialUser = user,
                    localSettings = localSettings,
                    onTouchActivity = { scope.launch { localPrefs.touchLastActivity() } },
                    onChangeLanguage = { lang -> scope.launch { localPrefs.setLanguageCode(lang) } },
                    onRememberSessionChange = { enabled ->
                        scope.launch {
                            localPrefs.saveActiveSession(user.userId, enabled)
                        }
                    },
                    onLogout = {
                        scope.launch {
                            repository.recordLogout(user.userId)
                            localPrefs.clearSession()
                            hasAdminAccount = repository.hasAdminAccount()
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedRegistryApp(
    repository: RegistryDataRepository,
    storageManager: DocumentStorageManager,
    initialUser: UserAccount,
    localSettings: AppLocalSettings,
    onTouchActivity: () -> Unit,
    onChangeLanguage: (String) -> Unit,
    onRememberSessionChange: (Boolean) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val branding = LocalBranding.current
    val exportManager = remember(context) { ExportManager(context) }

    val viewModel: RegistryViewModel = viewModel(
        key = initialUser.id,
        factory = viewModelFactory {
            initializer {
                RegistryViewModel(
                    repository = repository,
                    storageManager = storageManager,
                    currentUser = initialUser
                )
            }
        }
    )

    val users by viewModel.usersState.collectAsStateWithLifecycle()
    val appsState by viewModel.applicationsState.collectAsStateWithLifecycle()
    val docsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val ocrRecords by viewModel.ocrRecordsState.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    // Live-reflected current user (so 2FA toggle / profile edits immediately update UI)
    val liveCurrentUser = remember(users, initialUser) {
        users.firstOrNull { it.id == initialUser.id } ?: initialUser
    }

    val applications = (appsState as? UiState.Success)?.data.orEmpty()
    val documents = (docsState as? UiState.Success)?.data.orEmpty()
    val metrics = remember(applications, ocrRecords) { viewModel.computeMetrics(applications, ocrRecords) }
    val analytics = remember(applications, documents, ocrRecords) {
        viewModel.computeAnalytics(applications, documents, ocrRecords)
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var listStatusFilter by remember { mutableStateOf<RegistryStatus?>(null) }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    LaunchedEffect(appsState) {
        if (appsState is UiState.Error) {
            snackbarHostState.showSnackbar((appsState as UiState.Error).message)
        }
    }

    val navTabs = remember {
        listOf(
            BottomNavTab(ROUTE_DASHBOARD, "Dashboard", "डैशबोर्ड", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_dashboard"),
            BottomNavTab(ROUTE_APPLICATIONS, "Apps", "आवेदन", Icons.Filled.Description, Icons.Outlined.Description, "nav_applications"),
            BottomNavTab(ROUTE_CALENDAR, "Calendar", "कैलेंडर", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_calendar"),
            BottomNavTab(ROUTE_DOCUMENTS, "Docs", "दस्तावेज़", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy, "nav_documents"),
            BottomNavTab(ROUTE_PROFILE, "Settings", "सेटिंग्स", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in navTabs.map { it.route }

    LaunchedEffect(currentRoute) {
        onTouchActivity()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (currentRoute == ROUTE_DASHBOARD || currentRoute == ROUTE_APPLICATIONS) {
                FloatingActionButton(
                    onClick = { navController.navigate(ROUTE_FORM_NEW) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_new_application")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = tr("New Registry Application", "नया रजिस्ट्री आवेदन"))
                }
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    navTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.labelEn
                                )
                            },
                            label = {
                                Text(tr(tab.labelEn, tab.labelHi), maxLines = 1)
                            },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_DASHBOARD
            ) {
                composable(ROUTE_DASHBOARD) {
                    if (appsState is UiState.Loading && applications.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        DashboardScreen(
                            currentUser = liveCurrentUser,
                            applications = applications,
                            metrics = metrics,
                            onCreateApplication = { navController.navigate(ROUTE_FORM_NEW) },
                            onOpenApplication = { appId -> navController.navigate("application_detail/$appId") },
                            onOpenAllApplications = { status ->
                                listStatusFilter = status
                                navController.navigate(ROUTE_APPLICATIONS) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenCalendar = {
                                navController.navigate(ROUTE_CALENDAR) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onOpenReports = { navController.navigate(ROUTE_REPORTS) },
                            onOpenUsers = { navController.navigate(ROUTE_USERS) },
                            onOpenAuditLogs = { navController.navigate(ROUTE_AUDIT_LOGS) }
                        )
                    }
                }

                composable(ROUTE_APPLICATIONS) {
                    ApplicationsListScreen(
                        applications = applications,
                        initialStatusFilter = listStatusFilter,
                        onCreateApplication = { navController.navigate(ROUTE_FORM_NEW) },
                        onOpenApplication = { appId -> navController.navigate("application_detail/$appId") },
                        onExportCsv = { list ->
                            scope.launch {
                                exportManager.generateApplicationsCsv(list, branding)
                                    .onSuccess { file ->
                                        exportManager.shareFile(context, file, "text/csv", "Export Registry Applications CSV")
                                    }
                                    .onFailure { viewModel.showMessage("CSV export failed: ${it.localizedMessage}") }
                            }
                        }
                    )
                }

                composable(ROUTE_CALENDAR) {
                    CalendarScreen(
                        applications = applications,
                        onOpenApplication = { appId -> navController.navigate("application_detail/$appId") }
                    )
                }

                composable(ROUTE_DOCUMENTS) {
                    DocumentsScreen(
                        applications = applications,
                        documents = documents,
                        currentUserId = liveCurrentUser.userId,
                        onAddDocument = { doc, app -> viewModel.addDocument(doc, app) },
                        onUpdateDocumentStatus = { docId, verified, status, notes ->
                            viewModel.updateDocumentWorkflow(docId, verified, status, notes)
                        },
                        onDeleteDocument = { doc -> viewModel.deleteDocument(doc.id) },
                        onOpenApplication = { appId -> navController.navigate("application_detail/$appId") },
                        onMessage = { viewModel.showMessage(it) }
                    )
                }

                composable(ROUTE_PROFILE) {
                    SettingsProfileScreen(
                        currentUser = liveCurrentUser,
                        localSettings = localSettings,
                        applications = applications,
                        documents = documents,
                        isBusy = isBusy,
                        onSaveBranding = { updated -> viewModel.saveBrandingConfig(updated) },
                        onChangeLanguage = { lang ->
                            onChangeLanguage(lang)
                        },
                        onRememberSessionChange = onRememberSessionChange,
                        onPrepareTwoFactor = { viewModel.prepareTwoFactor() },
                        onEnableTwoFactor = { secret, code, recoveryCodes, onDone ->
                            viewModel.enableTwoFactor(liveCurrentUser.id, secret, code, recoveryCodes, onDone)
                        },
                        onDisableTwoFactor = { viewModel.disableTwoFactor(liveCurrentUser.id) },
                        onOpenUserManagement = { navController.navigate(ROUTE_USERS) },
                        onOpenReports = { navController.navigate(ROUTE_REPORTS) },
                        onOpenAuditLogs = { navController.navigate(ROUTE_AUDIT_LOGS) },
                        onRestoreBackup = { list -> viewModel.restoreApplications(list) },
                        onLogout = onLogout,
                        onMessage = { viewModel.showMessage(it) }
                    )
                }

                composable(ROUTE_USERS) {
                    UserManagementScreen(
                        currentUser = liveCurrentUser,
                        users = users,
                        onNavigateBack = { navController.popBackStack() },
                        onCreateUser = { uid, name, pwd, mob, email, level, req2fa, done ->
                            viewModel.createUser(uid, name, pwd, mob, email, level, req2fa, done)
                        },
                        onUpdateUser = { targetId, name, mob, email, level, status, req2fa, done ->
                            viewModel.updateUser(targetId, name, mob, email, level, status, req2fa, done)
                        },
                        onResetPassword = { targetId, newPwd, done ->
                            viewModel.resetUserPassword(targetId, newPwd, done)
                        },
                        onDisableUserTwoFactor = { targetId ->
                            viewModel.disableTwoFactor(targetId)
                        }
                    )
                }

                composable(ROUTE_REPORTS) {
                    ReportsAnalyticsScreen(
                        applications = applications,
                        auditLogs = auditLogs,
                        analytics = analytics,
                        onNavigateBack = { navController.popBackStack() },
                        onMessage = { viewModel.showMessage(it) }
                    )
                }

                composable(ROUTE_AUDIT_LOGS) {
                    AuditLogsScreen(
                        logs = auditLogs,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }

                composable(ROUTE_FORM_NEW) {
                    ApplicationFormScreen(
                        existingApplication = null,
                        existingOcrRecords = emptyList(),
                        existingDocuments = emptyList(),
                        currentUserId = liveCurrentUser.userId,
                        defaultDeedWriterName = branding.proprietorName.ifBlank { liveCurrentUser.fullName },
                        isBusy = isBusy,
                        onNavigateBack = { navController.popBackStack() },
                        onSave = { newApp, _, pendingOcrPayloads ->
                            viewModel.createApplication(newApp) { createdId ->
                                pendingOcrPayloads.forEach { payload ->
                                    viewModel.saveConfirmedOcr(
                                        record = payload.ocrRecord.copy(applicationId = createdId),
                                        linkedDocument = payload.document.copy(applicationId = createdId),
                                        updatedParty = null
                                    )
                                }
                                navController.popBackStack()
                                navController.navigate("application_detail/$createdId")
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_FORM_EDIT,
                    arguments = listOf(navArgument("appId") { type = NavType.StringType })
                ) { entry ->
                    val appId = entry.arguments?.getString("appId") ?: ""
                    val existing = applications.firstOrNull { it.id == appId }
                    if (existing != null) {
                        val linkedOcr = remember(ocrRecords, appId) { ocrRecords.filter { it.applicationId == appId } }
                        val linkedDocs = remember(documents, appId) { documents.filter { it.applicationId == appId } }
                        ApplicationFormScreen(
                            existingApplication = existing,
                            existingOcrRecords = linkedOcr,
                            existingDocuments = linkedDocs,
                            currentUserId = liveCurrentUser.userId,
                            defaultDeedWriterName = branding.proprietorName.ifBlank { liveCurrentUser.fullName },
                            isBusy = isBusy,
                            onNavigateBack = { navController.popBackStack() },
                            onSave = { updatedApp, _, pendingOcrPayloads ->
                                viewModel.updateApplication(updatedApp) {
                                    pendingOcrPayloads.forEach { payload ->
                                        viewModel.saveConfirmedOcr(
                                            record = payload.ocrRecord.copy(applicationId = updatedApp.id),
                                            linkedDocument = payload.document.copy(applicationId = updatedApp.id),
                                            updatedParty = null
                                        )
                                    }
                                    navController.popBackStack()
                                }
                            }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }

                composable(
                    route = ROUTE_DETAIL,
                    arguments = listOf(navArgument("appId") { type = NavType.StringType })
                ) { entry ->
                    val appId = entry.arguments?.getString("appId") ?: ""
                    val app: RegistryApplication? = applications.firstOrNull { it.id == appId }
                    if (app != null) {
                        val linkedDocs = remember(documents, appId) {
                            documents.filter { it.applicationId == appId }
                        }
                        val linkedOcr = remember(ocrRecords, appId) {
                            ocrRecords.filter { it.applicationId == appId }
                        }
                        ApplicationDetailScreen(
                            application = app,
                            documents = linkedDocs,
                            ocrRecords = linkedOcr,
                            currentUserId = liveCurrentUser.userId,
                            onNavigateBack = { navController.popBackStack() },
                            onEdit = { navController.navigate("application_form_edit/${app.id}") },
                            onUpdateStatus = { newStatus, remarks ->
                                viewModel.updateApplicationStatus(app, newStatus, remarks)
                            },
                            onUpdateChecklist = { updatedChecklist ->
                                viewModel.updateChecklist(app.id, updatedChecklist)
                            },
                            onToggleArchive = { archived -> viewModel.setArchived(app.id, archived) },
                            onDelete = {
                                viewModel.deleteApplication(app.id) {
                                    navController.popBackStack()
                                }
                            },
                            onAddDocument = { doc -> viewModel.addDocument(doc, app) },
                            onSaveOcr = { payload, updatedParty ->
                                viewModel.saveConfirmedOcr(
                                    record = payload.ocrRecord.copy(applicationId = app.id),
                                    linkedDocument = payload.document.copy(
                                        applicationId = app.id,
                                        applicationNumber = app.applicationNumber
                                    ),
                                    updatedParty = updatedParty
                                )
                            },
                            onUpdateDocumentWorkflow = { docId, verified, status, notes ->
                                viewModel.updateDocumentWorkflow(docId, verified, status, notes)
                            },
                            onDeleteDocument = { doc -> viewModel.deleteDocument(doc.id) },
                            onMessage = { viewModel.showMessage(it) }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
