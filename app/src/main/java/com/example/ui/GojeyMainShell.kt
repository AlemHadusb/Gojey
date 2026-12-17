package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.excel.ExcelSheet
import com.example.data.model.MemberPaymentReport
import com.example.data.pdf.PdfReportGenerator
import com.example.data.pdf.PdfTableReport
import com.example.security.AuthStage
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DataManagementScreen
import com.example.ui.screens.DrawScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.ReportingCenterScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.GojeyEqubViewModel
import com.example.ui.viewmodel.GojeyNavTab
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun iconForTab(tab: GojeyNavTab): ImageVector = when (tab) {
    GojeyNavTab.DASHBOARD -> Icons.Default.Dashboard
    GojeyNavTab.GROUPS -> Icons.Default.Groups
    GojeyNavTab.MEMBERS -> Icons.Default.People
    GojeyNavTab.PAYMENTS -> Icons.Default.Payments
    GojeyNavTab.DRAW -> Icons.Default.Casino
    GojeyNavTab.HISTORY -> Icons.Default.History
    GojeyNavTab.REPORTS -> Icons.Default.Assessment
    GojeyNavTab.DATA_MANAGEMENT -> Icons.Default.Storage
    GojeyNavTab.SETTINGS -> Icons.Default.Settings
}

@Composable
fun GojeyAppRoot(viewModel: GojeyEqubViewModel) {
    val securityState by viewModel.securityState.collectAsStateWithLifecycle()
    val authError by viewModel.authError.collectAsStateWithLifecycle()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(1100)
        showSplash = false
    }

    val effectiveStage = if (showSplash || securityState.authStage == AuthStage.LOADING) {
        AuthStage.LOADING
    } else {
        securityState.authStage
    }

    Crossfade(
        targetState = effectiveStage,
        animationSpec = tween(durationMillis = 350),
        label = "gojey_root_transition"
    ) { stage ->
        when (stage) {
            AuthStage.LOADING -> {
                GojeySplashScreen()
            }
            AuthStage.FIRST_INSTALL_SETUP_PIN,
            AuthStage.LOCKED_LOGIN,
            AuthStage.PIN_RESET -> {
                AuthGateScreen(
                    securityState = securityState,
                    authError = authError,
                    onCompleteFirstPinSetup = viewModel::completeFirstPinSetup,
                    onLoginWithPin = viewModel::loginWithPin,
                    onBiometricSuccess = viewModel::onBiometricAuthenticated,
                    onOpenPinReset = viewModel::openPinResetScreen,
                    onCancelPinReset = viewModel::cancelPinReset,
                    onBiometricAuthorizedForPinReset = viewModel::onBiometricAuthorizedForPinReset,
                    onResetPinAfterBiometric = viewModel::resetPinAfterBiometric,
                    onResetPinWithCurrentPin = viewModel::resetPinWithCurrentPin,
                    onClearError = viewModel::clearAuthError
                )
            }
            AuthStage.AUTHENTICATED -> {
                GojeyMainShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun GojeySplashScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        EmeraldDeep,
                        Color(0xFF064412),
                        EmeraldPrimary,
                        EmeraldDeep
                    )
                )
            )
            .safeDrawingPadding()
            .testTag("gojey_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(212.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                GoldBright.copy(alpha = 0.34f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_gojey_official_logo),
                    contentDescription = "ጎጀይ ዕቁብ",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(188.dp)
                        .testTag("splash_official_logo")
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "ጎጀይ ዕቁብ",
                style = MaterialTheme.typography.displaySmall,
                color = GoldBright,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "ምሉእ ብምሉእ ካብ ኢንተርኔት ወፃኢ • Gojey Equb",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFF5E7B8),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            LinearProgressIndicator(
                color = GoldBright,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.width(160.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GojeyMainShell(viewModel: GojeyEqubViewModel) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val dashboardSummary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val securityState by viewModel.securityState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val excelPreview by viewModel.excelPreview.collectAsStateWithLifecycle()
    val dbPreviewPair by viewModel.dbBackupPreview.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    // Back navigation from secondary tabs returns to Dashboard
    BackHandler(enabled = selectedTab != GojeyNavTab.DASHBOARD) {
        viewModel.selectTab(GojeyNavTab.DASHBOARD)
    }

    // SAF Launchers
    var pendingMemberExcel by remember { mutableStateOf<MemberPaymentReport?>(null) }
    var pendingMemberPdf by remember { mutableStateOf<MemberPaymentReport?>(null) }
    var pendingGenericExcel by remember { mutableStateOf<ExcelSheet?>(null) }
    var pendingGenericPdf by remember { mutableStateOf<PdfTableReport?>(null) }

    val createFullExcelBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportFullExcelBackup(uri)
    }

    val openExcelRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.inspectExcelRestore(uri)
    }

    val createDbBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportFullDatabaseBackup(uri)
    }

    val openDbRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.inspectDatabaseRestore(uri)
    }

    val createMemberExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri: Uri? ->
        val report = pendingMemberExcel
        pendingMemberExcel = null
        if (uri != null && report != null) {
            viewModel.exportMemberReportExcel(uri, report)
        }
    }

    val createMemberPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val report = pendingMemberPdf
        pendingMemberPdf = null
        if (uri != null && report != null) {
            viewModel.exportPdfReport(uri, PdfReportGenerator.buildMemberReportPdfModel(report))
        }
    }

    val createGenericExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri: Uri? ->
        val sheet = pendingGenericExcel
        pendingGenericExcel = null
        if (uri != null && sheet != null) {
            viewModel.exportGenericExcel(uri, sheet)
        }
    }

    val createGenericPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val pdf = pendingGenericPdf
        pendingGenericPdf = null
        if (uri != null && pdf != null) {
            viewModel.exportPdfReport(uri, pdf)
        }
    }

    val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Box(modifier = contentModifier.fillMaxSize()) {
            when (selectedTab) {
                GojeyNavTab.DASHBOARD -> DashboardScreen(
                    summary = dashboardSummary,
                    onNavigateTab = viewModel::selectTab
                )
                GojeyNavTab.GROUPS -> GroupsScreen(
                    snapshot = snapshot,
                    onCreateGroup = viewModel::createGroup,
                    onInspectGroupDeletion = viewModel::inspectGroupDeletion,
                    onArchiveGroup = viewModel::archiveGroup,
                    onRestoreGroup = viewModel::restoreGroup,
                    onPermanentlyDeleteGroup = viewModel::permanentlyDeleteGroup,
                    onIssueTickets = viewModel::issueTickets
                )
                GojeyNavTab.MEMBERS -> MembersScreen(
                    snapshot = snapshot,
                    onCreateMember = viewModel::createMember,
                    onUpdateMember = viewModel::updateMember,
                    onInspectMemberDeletion = viewModel::inspectMemberDeletion,
                    onArchiveMember = viewModel::archiveMember,
                    onRestoreMember = viewModel::restoreMember,
                    onPermanentlyDeleteMember = viewModel::permanentlyDeleteMember,
                    onSaveMemberExcel = { report ->
                        pendingMemberExcel = report
                        val safeName = report.member.fullName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "Member" }
                        createMemberExcelLauncher.launch("${safeName}_Payment_Report.xlsx")
                    },
                    onSaveMemberPdf = { report ->
                        pendingMemberPdf = report
                        val safeName = report.member.fullName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "Member" }
                        createMemberPdfLauncher.launch("${safeName}_Payment_Report.pdf")
                    },
                    onShareMemberPdf = { report ->
                        val safeName = report.member.fullName.replace(Regex("[^A-Za-z0-9_\\-]"), "_").ifBlank { "Member" }
                        viewModel.sharePdfReport(
                            "${safeName}_Payment_Report.pdf",
                            PdfReportGenerator.buildMemberReportPdfModel(report)
                        )
                    }
                )
                GojeyNavTab.PAYMENTS -> PaymentsScreen(
                    snapshot = snapshot,
                    onRecordPayment = viewModel::recordPayment,
                    onReversePayment = viewModel::reversePayment
                )
                GojeyNavTab.DRAW -> DrawScreen(
                    snapshot = snapshot,
                    onDrawWinner = viewModel::drawWinner,
                    onApprovePayout = viewModel::approveWinnerPayout
                )
                GojeyNavTab.HISTORY -> HistoryScreen(
                    snapshot = snapshot,
                    onApprovePayout = viewModel::approveWinnerPayout
                )
                GojeyNavTab.REPORTS -> ReportingCenterScreen(
                    snapshot = snapshot,
                    onExportExcel = { suggestedName, sheet ->
                        pendingGenericExcel = sheet
                        createGenericExcelLauncher.launch(suggestedName)
                    },
                    onExportPdf = { suggestedName, report ->
                        pendingGenericPdf = report
                        createGenericPdfLauncher.launch(suggestedName)
                    },
                    onSharePdf = viewModel::sharePdfReport
                )
                GojeyNavTab.DATA_MANAGEMENT -> DataManagementScreen(
                    snapshot = snapshot,
                    excelPreview = excelPreview,
                    dbBackupPreview = dbPreviewPair?.first,
                    onExcelBackupClick = {
                        val suggested = "Gojey_Equb_Backup_${CurrencyFormatter.formatFileDate()}.xlsx"
                        createFullExcelBackupLauncher.launch(suggested)
                    },
                    onExcelRestoreSelectClick = {
                        openExcelRestoreLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/octet-stream",
                                "*/*"
                            )
                        )
                    },
                    onConfirmExcelRestore = viewModel::executeExcelRestore,
                    onDismissExcelPreview = viewModel::clearExcelPreview,
                    onDbBackupClick = {
                        val suggested = "Gojey_Equb_DB_Backup_${CurrencyFormatter.formatFileDate()}.db"
                        createDbBackupLauncher.launch(suggested)
                    },
                    onDbRestoreSelectClick = {
                        openDbRestoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
                    },
                    onConfirmDbRestore = viewModel::executeDatabaseRestore,
                    onDismissDbPreview = viewModel::clearDbBackupPreview
                )
                GojeyNavTab.SETTINGS -> SettingsScreen(
                    securityState = securityState,
                    onChangePin = viewModel::changeAdminPin,
                    onOpenPinResetFlow = viewModel::openPinResetScreen,
                    onBiometricPinResetAuthorized = viewModel::onBiometricAuthorizedForPinReset,
                    onToggleBiometric = viewModel::toggleBiometric,
                    onUpdateAutoLock = viewModel::updateAutoLockTimeout,
                    onLogout = viewModel::logout
                )
            }

            if (isBusy) {
                Surface(
                    color = Color.Black.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        if (isWideScreen) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_gojey_official_logo),
                                    contentDescription = "ጎጀይ ዕቁብ",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("topbar_official_logo")
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "ጎጀይ ዕቁብ • ${selectedTab.tigrinyaTitle}",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            titleContentColor = MaterialTheme.colorScheme.onPrimary,
                            actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        actions = {
                            IconButton(onClick = viewModel::logout) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "ውፃእ")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        GojeyNavTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(iconForTab(tab), contentDescription = tab.tigrinyaTitle) },
                                label = { Text(tab.tigrinyaTitle) }
                            )
                        }
                    }
                    mainContent(Modifier.weight(1f))
                }
            }
        } else {
            val bottomNavTabs = listOf(
                GojeyNavTab.DASHBOARD,
                GojeyNavTab.GROUPS,
                GojeyNavTab.MEMBERS,
                GojeyNavTab.PAYMENTS,
                GojeyNavTab.DATA_MANAGEMENT
            )

            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_gojey_official_logo),
                                    contentDescription = "ጎጀይ ዕቁብ",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("drawer_official_logo")
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "ጎጀይ ዕቁብ",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "100% Offline ዕቁብ ምሕደራ",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.padding(6.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.padding(4.dp))
                            GojeyNavTab.entries.forEach { tab ->
                                NavigationDrawerItem(
                                    selected = selectedTab == tab,
                                    onClick = {
                                        viewModel.selectTab(tab)
                                        scope.launch { drawerState.close() }
                                    },
                                    icon = { Icon(iconForTab(tab), contentDescription = tab.tigrinyaTitle) },
                                    label = { Text(tab.tigrinyaTitle, fontWeight = FontWeight.Medium) },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                        .testTag("drawer_item_${tab.name}")
                                )
                            }
                        }
                    }
                }
            ) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    topBar = {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_gojey_official_logo),
                                        contentDescription = "ጎጀይ ዕቁብ",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .testTag("topbar_official_logo")
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = selectedTab.tigrinyaTitle,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "ዝርዝር ገፃት")
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.selectTab(GojeyNavTab.REPORTS) }
                                ) {
                                    Icon(Icons.Default.Assessment, contentDescription = "ሪፖርት")
                                }
                                IconButton(
                                    onClick = { viewModel.selectTab(GojeyNavTab.SETTINGS) }
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = "ቅንብራት")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                titleContentColor = MaterialTheme.colorScheme.onPrimary,
                                navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                                actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            bottomNavTabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(iconForTab(tab), contentDescription = tab.tigrinyaTitle) },
                                    label = { Text(tab.tigrinyaTitle) },
                                    modifier = Modifier.testTag("bottom_nav_${tab.name}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    mainContent(Modifier.padding(innerPadding))
                }
            }
        }
    }
}
