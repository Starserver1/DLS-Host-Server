package com.example

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.example.ui.StatusCapsule
import kotlin.math.sin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.example.data.AppTab
import com.example.data.AppThemeMode
import com.example.data.OverlayScreen
import com.example.remote.RemoteControl
import com.example.ui.ApiTesterScreen
import com.example.ui.CodeEditorScreen
import com.example.ui.EnergyPulseOverlay
import com.example.ui.CpanelScreen
import com.example.ui.CronJobsScreen
import com.example.ui.DashboardScreen
import com.example.ui.RuntimesScreen
import com.example.ui.DatabaseScreen
import com.example.ui.DiagnosticsScreen
import com.example.ui.DownloadsScreen
import com.example.ui.FilesScreen
import com.example.ui.HostingExtrasScreen
import com.example.ui.InitialSetupScreen
import com.example.ui.LogsScreen
import com.example.ui.MainViewModel
import com.example.ui.ProToolsScreen
import com.example.ui.PublicTunnelScreen
import com.example.ui.QrShareScreen
import com.example.ui.RemoteGate
import com.example.ui.SettingsScreen
import com.example.ui.TerminalHost
import com.example.ui.VirtualHostsScreen
import com.example.ui.WebPreviewScreen
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.LocalServerTheme
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.NavActiveIconTint
import com.example.ui.theme.NavActivePill
import com.example.ui.theme.NavBarSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SurfaceSolid
import com.example.ui.theme.glassBorderBrush
import com.example.ui.theme.glassSheenBrush
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.appBackdrop
import com.example.ui.theme.tr
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.example.ui.theme.LocalBottomBarPadding
import com.example.ui.theme.frostedGlass
import com.example.ui.theme.LocalGlassBackdrop
import com.example.ui.theme.recordAppBackdrop
import com.example.ui.theme.pressBounce
import com.example.ui.theme.recordBackdrop
import com.example.ui.theme.supportsRealBlur

class MainActivity : ComponentActivity() {
    override fun onPause() {
        super.onPause()
        com.example.ui.TiltSensor.stop()
    }

    override fun onResume() {
        super.onResume()
        com.example.ui.TiltSensor.start(this)
        // ViewModel سرور را مقداردهی می‌کند؛ اینجا فقط وضعیت مدیر را تازه می‌کنیم
        RemoteControl.refreshNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.showPending(this)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            LocalServerTheme(
                themeMode = state.config.themeMode,
                language = state.config.language
            ) {
                val glassLayer = rememberGraphicsLayer()
                CompositionLocalProvider(LocalGlassBackdrop provides glassLayer) {
                Box(modifier = Modifier.fillMaxSize()) {
                    RemoteGate {
                        LocalServerApp(vm = vm, state = state)
                    }
                    EnergyPulseOverlay()
                }
                            }
            }
        }
    }
}

@Composable
private fun LocalServerApp(
    vm: MainViewModel,
    state: com.example.ui.ServerUiState
) {
    val palette = LocalAppPalette.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearToast()
    }

    if (state.showInitialSetup) {
        Box(modifier = Modifier.fillMaxSize().appBackdrop(palette)) {
            InitialSetupScreen(
                state = state,
                onStartSetup = vm::startInitialSetup,
                onCancelSetup = vm::cancelInitialSetup,
                onSkipSetup = vm::completeInitialSetupAndEnter,
                onEnterApp = vm::completeInitialSetupAndEnter
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 128.dp, start = 16.dp, end = 16.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceSolid,
                    contentColor = MintPrimary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
        return
    }

    val isOverlayActive = state.overlay !is OverlayScreen.None

    val backdrop = rememberGraphicsLayer()
    val density = LocalDensity.current
    val keyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val showNavBar = !isOverlayActive && !keyboardOpen
    var navBarHeight by remember { mutableStateOf(96.dp) }

    Box(modifier = Modifier.fillMaxSize()) {
    // پس‌زمینه‌ی ضبط‌شده برای شیشه‌های iOS (بدون محتوا)
    LocalGlassBackdrop.current?.let { glassLayer ->
        Box(modifier = Modifier.fillMaxSize().recordAppBackdrop(glassLayer, palette))
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // صفحه‌های تمام‌صفحه (مرورگر و ترمینال) ضبط نمی‌شوند چون نوار پایین ندارند
            .then(if (showNavBar && supportsRealBlur) Modifier.recordBackdrop(backdrop) else Modifier)
            .appBackdrop(palette)
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(
                snackbarHostState,
                modifier = Modifier.padding(bottom = if (showNavBar) 88.dp else 0.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceSolid,
                    contentColor = MintPrimary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { innerPadding ->
        val direction = LocalLayoutDirection.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                // در تب‌ها محتوا تا پایین صفحه می‌رود و از زیر نوار شیشه‌ای دیده می‌شود
                .padding(
                    start = innerPadding.calculateStartPadding(direction),
                    top = innerPadding.calculateTopPadding(),
                    end = innerPadding.calculateEndPadding(direction),
                    bottom = if (showNavBar) 0.dp else innerPadding.calculateBottomPadding()
                )
                // بدون این خط، ارتفاع کیبورد دو بار کم می‌شود (اینجا و در imePadding ترمینال)
                .consumeWindowInsets(innerPadding)
        ) {
            CompositionLocalProvider(LocalBottomBarPadding provides if (showNavBar) navBarHeight else 0.dp) {
            AnimatedContent(
                targetState = state.overlay,
                transitionSpec = {
                    (fadeIn(tween(320)) + slideInVertically(tween(380)) { it / 8 }) togetherWith
                        (fadeOut(tween(200)) + slideOutVertically(tween(260)) { it / 10 })
                },
                label = "overlay_content"
            ) { overlay ->
            when (overlay) {
                is OverlayScreen.Logs -> LogsScreen(
                    state = state,
                    onClearLogs = vm::clearLogs,
                    onShowToast = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.Terminal -> TerminalHost(
                    state = state,
                    onRunCommand = vm::runTerminalCommand,
                    onGetHistory = vm::getTerminalHistory,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.QrShare -> QrShareScreen(
                    state = state,
                    onExportBackup = vm::exportProjectBackup,
                    onImportBackup = vm::importProjectBackup,
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.ApiTester -> ApiTesterScreen(
                    state = state,
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.VirtualHosts -> VirtualHostsScreen(
                    state = state,
                    onAddVhost = vm::addVirtualHost,
                    onToggleVhost = vm::toggleVirtualHost,
                    onDeleteVhost = vm::deleteVirtualHost,
                    onPreviewVhost = { url, title ->
                        vm.openOverlay(OverlayScreen.WebPreview(url = url, title = title))
                    },
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.CronJobs -> CronJobsScreen(
                    state = state,
                    onAddCronJob = vm::addCronJob,
                    onToggleCronJob = vm::toggleCronJob,
                    onRunCronNow = vm::runCronJobNow,
                    onDeleteCronJob = vm::deleteCronJob,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.PublicTunnel -> PublicTunnelScreen(
                    state = state,
                    onStartTunnel = vm::startPublicTunnel,
                    onStopTunnel = vm::stopPublicTunnel,
                    onRefreshPassword = vm::refreshTunnelPassword,
                    onOpenQrShare = { vm.openOverlay(OverlayScreen.QrShare) },
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.Diagnostics -> DiagnosticsScreen(
                    state = state,
                    onRunDiagnostics = vm::runDiagnostics,
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.Runtimes -> RuntimesScreen(
                    state = state,
                    onBack = vm::closeOverlay,
                    onRefresh = vm::refreshRuntimes,
                    onDownload = vm::downloadRuntime,
                    onCancel = vm::cancelRuntimeDownload,
                    onDelete = vm::deleteRuntime,
                    onVerify = vm::verifyRuntime,
                    onSetActive = vm::setActiveRuntime,
                    onRunSandbox = vm::runRuntimeSandbox,
                    onClearSandbox = vm::clearRuntimeSandbox
                )
                is OverlayScreen.Cpanel -> CpanelScreen(
                    state = state,
                    onUpdateConfig = vm::updateConfig,
                    onOpenOverlay = vm::openOverlay,
                    onTestExtCpanel = vm::testExternalCpanelConnection,
                    onDeployToExtCpanel = vm::deployActiveProjectToExternalCpanel,
                    onSaveProjectEnv = vm::saveActiveProjectEnv,
                    onSaveProjectRuntime = vm::saveActiveProjectRuntime,
                    onBackupSqlToFolder = vm::backupSqlToBackupsFolder,
                    onCompressActiveProjectZip = { vm.compressItemToZip(state.config.activeProjectSubdir) },
                    onClearInspector = vm::clearRequestInspector,
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.ProTools -> ProToolsScreen(
                    state = state,
                    onUpdateConfig = vm::updateConfig,
                    onSaveHtaccess = vm::saveActiveProjectHtaccess,
                    onAddProxyRule = vm::addProxyRule,
                    onToggleProxyRule = vm::toggleProxyRule,
                    onDeleteProxyRule = vm::deleteProxyRule,
                    onRunBenchmark = vm::runHttpBenchmark,
                    onRunAudit = vm::runProjectSecuritySeoAudit,
                    onGenerateSeoFile = vm::generateProjectSeoFile,
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.HostingExtras -> HostingExtrasScreen(
                    state = state,
                    onUpdateConfig = vm::updateConfig,
                    onSendTestEmail = vm::sendSmtpTestEmail,
                    onClearEmails = vm::clearCapturedEmails,
                    onResetFirewallStats = vm::resetFirewallStats,
                    onPingUptime = vm::pingUptimeUrl,
                    onClearUptime = vm::clearUptimeHistory,
                    onCloneGitHub = vm::cloneGitHubRepo,
                    onExportDbCsv = vm::exportDbTableCsv,
                    onExportDbJson = vm::exportDbAllJson,
                    onNotify = vm::showToast,
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.CodeEditor -> CodeEditorScreen(
                    overlay = overlay,
                    state = state,
                    onContentChange = vm::updateEditorContent,
                    onSave = vm::saveEditorFile,
                    onPreview = {
                        vm.openOverlay(
                            OverlayScreen.WebPreview(
                                url = "${state.localUrl}/${overlay.relativePath}",
                                title = overlay.fileName
                            )
                        )
                    },
                    onBack = vm::closeOverlay
                )
                is OverlayScreen.WebPreview -> WebPreviewScreen(
                    overlay = overlay,
                    onBack = vm::closeOverlay,
                    onShowToast = vm::showToast
                )
                OverlayScreen.None -> {
                    AnimatedContent(
                        targetState = state.currentTab,
                        transitionSpec = {
                            (fadeIn(tween(380)) + scaleIn(initialScale = 0.96f, animationSpec = tween(380)) +
                                slideInVertically(tween(380)) { it / 14 }) togetherWith
                                (fadeOut(tween(180)) + scaleOut(targetScale = 1.02f, animationSpec = tween(180)))
                        },
                        label = "tab_content"
                    ) { tab ->
                        when (tab) {
                            AppTab.DASHBOARD -> DashboardScreen(
                                state = state,
                                onToggleServer = vm::toggleServer,
                                onRestartServer = vm::restartServer,
                                onToggleBackground = vm::toggleBackgroundExecution,
                                onNavigateTab = vm::selectTab,
                                onOpenOverlay = vm::openOverlay,
                                onCreateProject = vm::createProjectFromTemplate,
                                onShowToast = vm::showToast
                            )
                            AppTab.FILES -> FilesScreen(
                                state = state,
                                onNavigateDir = vm::navigateDirectory,
                                onNavigateUp = vm::navigateUpDirectory,
                                onCreateFile = vm::createFile,
                                onCreateFolder = vm::createFolder,
                                onDeleteFile = vm::deleteFile,
                                onRenameFile = vm::renameFile,
                                onImportUris = vm::importDocuments,
                                onSetActiveProject = vm::setActiveProject,
                                onRunScript = vm::runScriptInTerminal,
                                onCompressZip = vm::compressItemToZip,
                                onExtractZip = vm::extractZipFile,
                                onSetFileClipboard = vm::setFileClipboard,
                                onPasteClipboard = vm::pasteFileClipboard,
                                onZipSelection = vm::zipSelection,
                                onExtractSelection = vm::extractSelection,
                                onDeleteSelection = vm::deleteSelection,
                                onOpenOverlay = vm::openOverlay,
                                onShowToast = vm::showToast
                            )
                            AppTab.DATABASE -> DatabaseScreen(
                                state = state,
                                onRefresh = vm::refreshDatabaseTables,
                                onCreateDatabase = vm::createDatabase,
                                onSwitchDatabase = vm::switchDatabase,
                                onDropDatabase = vm::dropDatabase,
                                onImportSqlUri = vm::importSqlFromUri,
                                onSelectTable = vm::selectDbTableAndPreview,
                                onSqlChange = vm::updateSqlInput,
                                onRunSql = { vm.runSqlQuery() },
                                onInsertRow = vm::insertRow,
                                onDropTable = vm::dropTable,
                                onExportSql = vm::exportSqlDump,
                                onDownloadPackage = vm::downloadOfficialPhpMyAdmin,
                                onCancelDownload = vm::cancelPhpMyAdminDownload,
                                onDeletePackage = vm::deleteOfficialPhpMyAdmin,
                                onOpenOverlay = vm::openOverlay,
                                onShowToast = vm::showToast
                            )
                            AppTab.DOWNLOADS -> DownloadsScreen(
                                state = state,
                                onDownloadModule = vm::downloadModule,
                                onCancelDownload = vm::cancelModuleDownload,
                                onDeleteModule = vm::deleteModule,
                                onDownloadGitHubOrUrl = vm::downloadFromGitHubOrUrl,
                                onInstallNpm = vm::installNpmPackage,
                                onInstallPip = vm::installPipPackage,
                                onRunInTerminal = vm::openTerminalAndRun,
                                onOpenTerminal = { vm.openOverlay(OverlayScreen.Terminal) },
                                onOpenRuntimes = { vm.openOverlay(OverlayScreen.Runtimes) },
                                onDownloadRuntime = vm::downloadRuntime,
                                onCancelRuntime = vm::cancelRuntimeDownload,
                                onDeleteRuntime = vm::deleteRuntime,
                                onSetActiveRuntime = vm::setActiveRuntime,
                                onOpenInFiles = vm::openRelativeFolderInFiles,
                                onRefresh = vm::refreshModules,
                                onShowToast = vm::showToast
                            )
                            AppTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onUpdateConfig = { transform, restart ->
                                    vm.updateConfig(transform, restart)
                                    vm.regenerateWampConfigPhp()
                                },
                                onResetStarterProject = vm::resetStarterProject,
                                onReopenInitialSetup = vm::reopenInitialSetup,
                                onClearLogs = vm::clearLogs,
                                onShowToast = vm::showToast
                            )
                        }
                    }
                }
            }
            }

            }
        }
    }
    }
    if (!isOverlayActive) {
        StatusCapsule(
            state = state,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 6.dp)
        )
    }
    if (showNavBar) {
        ServerBottomNavBar(
            currentTab = state.currentTab,
            onSelectTab = vm::selectTab,
            backdrop = backdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { navBarHeight = with(density) { it.height.toDp() } }
        )
    }
    }
}

private data class NavBarItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
private fun ServerBottomNavBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    backdrop: GraphicsLayer,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val haptic = LocalHapticFeedback.current
    val items = listOf(
        NavBarItem(AppTab.DASHBOARD, tr("داشبورد", "Dashboard"), Icons.Rounded.GridView, Icons.Outlined.GridView),
        NavBarItem(AppTab.FILES, tr("فایل‌ها", "Files"), Icons.Rounded.Folder, Icons.Outlined.Folder),
        NavBarItem(AppTab.DATABASE, tr("دیتابیس", "Database"), Icons.Rounded.Storage, Icons.Outlined.Storage),
        NavBarItem(AppTab.DOWNLOADS, tr("دانلودها", "Downloads"), Icons.Rounded.Download, Icons.Outlined.Download),
        NavBarItem(AppTab.SETTINGS, tr("تنظیمات", "Settings"), Icons.Rounded.Settings, Icons.Outlined.Settings)
    )

    val activePillModifier = if (palette.mode == AppThemeMode.LIGHT_BLUE_PINK) {
        Modifier.background(
            Brush.linearGradient(
                colors = listOf(Color(0xFFCDE6FF), Color(0xFFFAD3EB)),
                start = Offset.Zero,
                end = Offset(140f, 40f)
            )
        )
    } else {
        Modifier.background(NavActivePill)
    }

    // نوار شیشه‌ای شناور به سبک iOS با حباب لغزنده
    val shape = RoundedCornerShape(36.dp)
    val selectedIndex = items.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .frostedGlass(backdrop, palette)
                .background(NavBarSurface)
                .background(glassSheenBrush(palette))
                .border(1.2.dp, glassBorderBrush(palette), shape)
                .padding(6.dp)
        ) {
            val itemWidth = maxWidth / items.size
            val pillOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
                label = "nav_pill"
            )
            Box(
                modifier = Modifier
                    .offset(x = pillOffset)
                    .width(itemWidth)
                    .height(58.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .then(activePillModifier)
                    .border(1.dp, glassBorderBrush(palette), RoundedCornerShape(30.dp))
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                items.forEach { item ->
                    val selected = item.tab == currentTab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .pressBounce()
                            .clip(RoundedCornerShape(30.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(item.tab)
                            }
                            .testTag("nav_${item.tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (selected) NavActiveIconTint else TextSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) TextPrimary else TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
