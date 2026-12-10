package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.CloudPdfStorageService
import com.example.data.firebase.SUPER_ADMIN_DISPLAY_NAME
import com.example.data.firebase.SslcAdminRepository
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutAdmin
import com.example.data.firebase.ThemePreferences
import com.example.data.model.UiState
import com.example.ui.components.PdfPreviewDialog
import com.example.ui.components.StudentSyncPreviewDialog
import com.example.ui.screens.AccessDeniedScreen
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.AnalyticsAndSecurityScreen
import com.example.ui.screens.ChaptersScreen
import com.example.ui.screens.ConsolePasscodeLockScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LbaMaterialsScreen
import com.example.ui.screens.ModelPapersScreen
import com.example.ui.screens.PyqPapersScreen
import com.example.ui.theme.SslcAdminTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.AdminAccessState
import com.example.viewmodel.AdminDashboardViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AdminDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    MODEL_PAPERS("model_papers", R.string.nav_papers, Icons.Filled.Description, Icons.Outlined.Description),
    LBA("lba_materials", R.string.nav_lba, Icons.Filled.Assignment, Icons.Outlined.Assignment),
    PYQ("pyq_papers", R.string.nav_pyq, Icons.Filled.HistoryEdu, Icons.Outlined.HistoryEdu),
    CHAPTERS("chapters", R.string.nav_chapters, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    ANALYTICS("analytics", R.string.nav_analytics, Icons.Filled.Analytics, Icons.Outlined.Analytics)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
            val themeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val scope = rememberCoroutineScope()

            SslcAdminTheme(themeMode = themeMode) {
                SslcAdminRoot(
                    themeMode = themeMode,
                    onThemeModeChange = { next ->
                        scope.launch { themePrefs.setThemeMode(next) }
                    }
                )
            }
        }
    }
}

@Composable
private fun SslcAdminRoot(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AdminLoginScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedAdminApp(
                currentUserId = user.uid,
                currentUserEmail = user.email,
                currentUserEmailVerified = user.isEmailVerified,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange
            )
        }
    }
}

@Composable
private fun AuthenticatedAdminApp(
    currentUserId: String,
    currentUserEmail: String?,
    currentUserEmailVerified: Boolean,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AdminDashboardViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repository = SslcAdminRepository(db)
                val storageService = CloudPdfStorageService(app.applicationContext, db)
                AdminDashboardViewModel(
                    repository = repository,
                    storageService = storageService,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserEmailVerified = currentUserEmailVerified
                )
            }
        }
    )

    val accessState by viewModel.accessState.collectAsStateWithLifecycle()
    val accessError by viewModel.accessError.collectAsStateWithLifecycle()
    val adminProfile by viewModel.adminProfile.collectAsStateWithLifecycle()
    val consoleLocked by viewModel.consoleLocked.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        signOutAdmin(credentialManager = credentialManager, scope = scope)
    }

    when (accessState) {
        AdminAccessState.CHECKING -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Verifying administrator credentials...")
                }
            }
        }
        AdminAccessState.DENIED -> {
            AccessDeniedScreen(
                email = currentUserEmail,
                onSignOut = performSignOut
            )
        }
        AdminAccessState.ERROR -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Unable to Verify Admin Session", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = accessError ?: "Please check your internet connection and try again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { viewModel.retryAdminCheck() }) { Text("Retry") }
                    OutlinedButton(onClick = performSignOut) { Text("Sign Out") }
                }
            }
        }
        AdminAccessState.AUTHORIZED -> {
            if (consoleLocked) {
                ConsolePasscodeLockScreen(
                    adminName = adminProfile?.displayName ?: SUPER_ADMIN_DISPLAY_NAME,
                    onUnlock = { code -> viewModel.unlockConsole(code) },
                    onSignOut = performSignOut
                )
            } else {
                AuthorizedAdminShell(
                    viewModel = viewModel,
                    adminEmail = currentUserEmail,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onSignOut = performSignOut
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthorizedAdminShell(
    viewModel: AdminDashboardViewModel,
    adminEmail: String?,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    var currentDestination by rememberSaveable { mutableStateOf(AdminDestination.DASHBOARD) }
    var showStudentSyncPreview by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val adminProfile by viewModel.adminProfile.collectAsStateWithLifecycle()
    val summary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val activePreview by viewModel.activePreview.collectAsStateWithLifecycle()

    val modelPapersState by viewModel.modelPapersState.collectAsStateWithLifecycle()
    val lbaMaterialsState by viewModel.lbaMaterialsState.collectAsStateWithLifecycle()
    val pyqPapersState by viewModel.pyqPapersState.collectAsStateWithLifecycle()
    val chaptersState by viewModel.chaptersState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()

    val modelPapers = (modelPapersState as? UiState.Success)?.data.orEmpty()
    val lbaMaterials = (lbaMaterialsState as? UiState.Success)?.data.orEmpty()
    val pyqPapers = (pyqPapersState as? UiState.Success)?.data.orEmpty()
    val chapters = (chaptersState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    if (currentDestination != AdminDestination.DASHBOARD) {
        BackHandler {
            currentDestination = AdminDestination.DASHBOARD
        }
    }

    val toggleQuickTheme = {
        val next = when (themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        onThemeModeChange(next)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail {
                    Spacer(Modifier.height(12.dp))
                    AdminDestination.entries.forEach { dest ->
                        val selected = currentDestination == dest
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentDestination = dest },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = { Text(stringResource(dest.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("nav_rail_${dest.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.portal_full_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(currentDestination.labelRes) + " • Admin Version",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showStudentSyncPreview = true },
                                modifier = Modifier.testTag("top_student_sync_button")
                            ) {
                                Icon(
                                    Icons.Outlined.Public,
                                    contentDescription = stringResource(R.string.cd_student_preview)
                                )
                            }
                            IconButton(
                                onClick = toggleQuickTheme,
                                modifier = Modifier.testTag("top_theme_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (themeMode == ThemeMode.DARK) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(R.string.cd_theme_toggle)
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(windowInsets = WindowInsets.navigationBars) {
                            AdminDestination.entries.forEach { dest ->
                                val selected = currentDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_bar_${dest.route}")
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
                    when (currentDestination) {
                        AdminDestination.DASHBOARD -> {
                            DashboardScreen(
                                adminName = adminProfile?.displayName ?: SUPER_ADMIN_DISPLAY_NAME,
                                summary = summary,
                                uploadProgress = uploadProgress,
                                onDismissUploadProgress = viewModel::clearUploadProgress,
                                onOpenModelPapers = { currentDestination = AdminDestination.MODEL_PAPERS },
                                onOpenLbaMaterials = { currentDestination = AdminDestination.LBA },
                                onOpenPyqPapers = { currentDestination = AdminDestination.PYQ },
                                onOpenChapters = { currentDestination = AdminDestination.CHAPTERS },
                                onOpenAnalytics = { currentDestination = AdminDestination.ANALYTICS },
                                onOpenStudentPreview = { showStudentSyncPreview = true },
                                onPreviewPdf = viewModel::openPdfPreview
                            )
                        }
                        AdminDestination.MODEL_PAPERS -> {
                            ModelPapersScreen(
                                papers = modelPapers,
                                uploadProgress = uploadProgress,
                                onDismissUploadProgress = viewModel::clearUploadProgress,
                                onSavePaper = viewModel::saveModelPaper,
                                onChangeStatus = viewModel::changeModelPaperStatus,
                                onDeletePaper = viewModel::deleteModelPaper,
                                onPreviewPdf = viewModel::openPdfPreview
                            )
                        }
                        AdminDestination.LBA -> {
                            LbaMaterialsScreen(
                                materials = lbaMaterials,
                                chapters = chapters,
                                uploadProgress = uploadProgress,
                                onDismissUploadProgress = viewModel::clearUploadProgress,
                                onSaveLba = viewModel::saveLbaMaterial,
                                onChangeStatus = viewModel::changeLbaStatus,
                                onDeleteLba = viewModel::deleteLbaMaterial,
                                onPreviewPdf = viewModel::openPdfPreview
                            )
                        }
                        AdminDestination.PYQ -> {
                            PyqPapersScreen(
                                papers = pyqPapers,
                                uploadProgress = uploadProgress,
                                onDismissUploadProgress = viewModel::clearUploadProgress,
                                onSavePyq = viewModel::savePyqPaper,
                                onChangeStatus = viewModel::changePyqStatus,
                                onDeletePyq = viewModel::deletePyqPaper,
                                onPreviewPdf = viewModel::openPdfPreview
                            )
                        }
                        AdminDestination.CHAPTERS -> {
                            ChaptersScreen(
                                chapters = chapters,
                                uploadProgress = uploadProgress,
                                onDismissUploadProgress = viewModel::clearUploadProgress,
                                onImportVerifiedSyllabus = viewModel::importVerifiedSyllabus,
                                onSaveChapter = viewModel::saveTextbookChapter,
                                onMoveChapter = viewModel::moveChapter,
                                onChangeStatus = viewModel::changeChapterStatus,
                                onDeleteChapter = viewModel::deleteChapter,
                                onPreviewPdf = viewModel::openPdfPreview
                            )
                        }
                        AdminDestination.ANALYTICS -> {
                            AnalyticsAndSecurityScreen(
                                adminProfile = adminProfile,
                                adminEmail = adminEmail,
                                summary = summary,
                                auditLogs = auditLogs,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                onUpdatePasscode = viewModel::updateConsolePasscode,
                                onLockConsoleNow = viewModel::lockConsoleNow,
                                onOpenStudentPreview = { showStudentSyncPreview = true },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    activePreview?.let { previewReq ->
        PdfPreviewDialog(
            request = previewReq,
            storageService = viewModel.storageService,
            onDismiss = viewModel::closePdfPreview
        )
    }

    if (showStudentSyncPreview) {
        StudentSyncPreviewDialog(
            modelPapers = modelPapers,
            lbaMaterials = lbaMaterials,
            pyqPapers = pyqPapers,
            chapters = chapters,
            onPreviewPdf = viewModel::openPdfPreview,
            onDismiss = { showStudentSyncPreview = false }
        )
    }
}
