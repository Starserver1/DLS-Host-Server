package com.DLS.Host.ir.ui

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.DLS.Host.ir.data.AppTab
import com.DLS.Host.ir.data.CronJob
import com.DLS.Host.ir.data.DbDatabaseInfo
import com.DLS.Host.ir.data.DbQueryResult
import com.DLS.Host.ir.data.DbTableInfo
import com.DLS.Host.ir.data.DownloadModuleItem
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.LogEntry
import com.DLS.Host.ir.data.LogLevel
import com.DLS.Host.ir.data.ModuleDownloadManager
import com.DLS.Host.ir.data.OverlayScreen
import com.DLS.Host.ir.data.PackageDownloadState
import com.DLS.Host.ir.data.PackageProgressInfo
import com.DLS.Host.ir.data.PhpMyAdminPackageManager
import com.DLS.Host.ir.data.ProjectBackupManager
import com.DLS.Host.ir.data.ProjectTemplate
import com.DLS.Host.ir.data.ProjectTemplateFactory
import com.DLS.Host.ir.data.PublicTunnelState
import com.DLS.Host.ir.utils.DeviceDiagnostics
import com.DLS.Host.ir.utils.FullDiagnosticsReport
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.ServerPreferences
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.data.StarterProjectSeeder
import com.DLS.Host.ir.data.TerminalLine
import com.DLS.Host.ir.data.TerminalLineType
import com.DLS.Host.ir.data.VirtualHost
import com.DLS.Host.ir.data.WebFileItem
import com.DLS.Host.ir.data.WebRootStats
import com.DLS.Host.ir.server.EmbeddedHttpServer
import com.DLS.Host.ir.server.NodeJsLiteRunner
import com.DLS.Host.ir.server.ServerRuntime
import com.DLS.Host.ir.server.TerminalCommandExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class ServerUiState(
    val serverState: ServerState = ServerState.STOPPED,
    val errorMessage: String? = null,
    val config: ServerConfig = ServerConfig(),
    val uptimeSeconds: Long = 0L,
    val cpuPercent: Int = 0,
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val requestsPerSecond: Long = 0L,
    val totalRequests: Long = 0L,
    val totalBytesSent: Long = 0L,
    val lanIp: String = "127.0.0.1",
    val webRootStats: WebRootStats = WebRootStats("", 0, 0L),
    val currentTab: AppTab = AppTab.DASHBOARD,
    val overlay: OverlayScreen = OverlayScreen.None,
    val logs: List<LogEntry> = emptyList(),
    // Files
    val currentDirRelative: String = "",
    val files: List<WebFileItem> = emptyList(),
    val projectFolders: List<String> = emptyList(),
    val fileClipboard: List<String> = emptyList(),
    val fileClipboardIsMove: Boolean = false,
    // Code editor
    val editorContent: String = "",
    val editorOriginalContent: String = "",
    // Database
    val databases: List<DbDatabaseInfo> = emptyList(),
    val activeDbName: String = "wamp_local",
    val sqliteVersion: String = "3.x",
    val dbTables: List<DbTableInfo> = emptyList(),
    val selectedTable: String? = null,
    val sqlInput: String = "SELECT * FROM projects;",
    val sqlResult: DbQueryResult? = null,
    val dbFilePath: String = "",
    val pmaPackage: PackageProgressInfo = PackageProgressInfo(),
    // Downloads / Modules
    val modules: List<DownloadModuleItem> = emptyList(),
    val customDownloads: List<DownloadModuleItem> = emptyList(),
    val activeCustomDownload: DownloadModuleItem? = null,
    // First-Launch Initial Setup
    val showInitialSetup: Boolean = false,
    val isInitialSetupRunning: Boolean = false,
    val initialSetupCompletedCount: Int = 0,
    val initialSetupTotalCount: Int = 0,
    val initialSetupCurrentTitle: String = "",
    val initialSetupCurrentSpeedKbps: Long = 0L,
    val initialSetupFailedCount: Int = 0,
    val initialSetupFinished: Boolean = false,
    // Terminal
    val terminalLines: List<TerminalLine> = emptyList(),
    val terminalCwd: String = "",
    // Virtual Hosts & Cron Jobs
    val virtualHosts: List<VirtualHost> = emptyList(),
    val cronJobs: List<CronJob> = emptyList(),
    // Public Internet Tunnel
    val tunnelState: PublicTunnelState = PublicTunnelState(),
    // Diagnostics & Anti-Clone
    val diagnosticsReport: FullDiagnosticsReport? = null,
    val isRunningDiagnostics: Boolean = false,
    // Real WASM Runtimes (Zend PHP & CPython Pyodide)
    val runtimes: List<com.DLS.Host.ir.data.RuntimeState> = emptyList(),
    val verifyingRuntimeId: String? = null,
    val isRunningRuntimeSandbox: Boolean = false,
    val runtimeSandboxOutput: String = "",
    val runtimeSandboxIsError: Boolean = false,
    // cPanel, External UAPI Deploy, Project .env & Request Inspector
    val capturedRequests: List<com.DLS.Host.ir.data.CapturedRequest> = emptyList(),
    val activeProjectEnvRaw: String = "",
    val activeProjectBinding: com.DLS.Host.ir.utils.ProjectRuntimeConfig.Binding = com.DLS.Host.ir.utils.ProjectRuntimeConfig.Binding(),
    val isExtCpanelBusy: Boolean = false,
    val extCpanelStatusMessage: String = "",
    val extCpanelIsError: Boolean = false,
    // Pro Tools (.htaccess, Reverse Proxy, Benchmark, Security/SEO Audit)
    val proxyRules: List<com.DLS.Host.ir.data.ProxyRule> = emptyList(),
    val activeProjectHtaccessRaw: String = "",
    val benchmarkReport: com.DLS.Host.ir.data.BenchmarkReport? = null,
    val isBenchmarkRunning: Boolean = false,
    val auditReport: com.DLS.Host.ir.data.ProjectAuditReport? = null,
    val isAuditRunning: Boolean = false,
    // Hosting Extras (SMTP Catcher, Firewall, Uptime, GitHub Clone)
    val capturedEmails: List<com.DLS.Host.ir.server.CapturedEmail> = emptyList(),
    val isSmtpRunning: Boolean = false,
    val firewallBlockedHits: Long = 0L,
    val firewallRateHits: Long = 0L,
    val uptimeHistory: List<com.DLS.Host.ir.utils.UptimeCheckEntry> = emptyList(),
    val isGitHubBusy: Boolean = false,
    // Feedback
    val toastMessage: String? = null
) {
    val activeServiceCount: Int
        get() {
            if (serverState != ServerState.RUNNING) return 0
            var count = 1 // HTTP Web Server
            if (config.phpLiteEnabled) count++
            if (config.databaseEnabled) count++
            if (config.databaseEnabled && config.phpMyAdminEnabled) count++
            return count
        }

    val serverUrl: String
        get() {
            val host = if (config.bindLan && lanIp != "127.0.0.1") lanIp else "127.0.0.1"
            return "http://$host:${config.port}"
        }

    val localUrl: String
        get() = "http://127.0.0.1:${config.port}"
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs: ServerPreferences
    private val dbManager: LocalDatabaseManager
    private val pmaPackageManager = PhpMyAdminPackageManager(appContext)
    private val webRootDir: File
    private val moduleDownloadManager: ModuleDownloadManager
    private val nodeRunner: NodeJsLiteRunner
    private val httpServer: EmbeddedHttpServer

    private val terminalId = AtomicLong(1L)
    private var metricsJob: Job? = null
    private var setupJob: Job? = null
    private var lastCpuTicks: Long = -1L
    private var lastSampleMs: Long = -1L

    private val _uiState = MutableStateFlow(ServerUiState())
    val uiState: StateFlow<ServerUiState> = _uiState.asStateFlow()

    init {
        com.DLS.Host.ir.terminal.ShellBridge.runner = { cwd, args, emit ->
            shellExecutor.runArgs(cwd, args) { text, _ -> emit(text) }
        }
        ServerRuntime.ensureInitialized(appContext)
        prefs = ServerRuntime.prefs
        dbManager = ServerRuntime.dbManager
        webRootDir = ServerRuntime.webRootDir
        httpServer = ServerRuntime.httpServer
        moduleDownloadManager = ModuleDownloadManager(appContext, webRootDir, pmaPackageManager)
        nodeRunner = NodeJsLiteRunner(appContext, webRootDir)
        ServerRuntime.dbChangeListener = { refreshDatabaseTables() }
        ServerRuntime.configChangeListener = { updated ->
            _uiState.update { it.copy(config = updated) }
        }

        val savedConfig = prefs.loadConfig()
        val lanIp = detectLanIp()
        val (usedMb, totalMb) = readMemoryMb()

        val catalog = moduleDownloadManager.getCuratedCatalog()
        val setupNeeded = !prefs.isInitialSetupDone()

        _uiState.value = ServerUiState(
            serverState = ServerRuntime.serverState.value,
            errorMessage = ServerRuntime.errorMessage.value,
            logs = ServerRuntime.logs.value,
            config = savedConfig,
            lanIp = lanIp,
            ramUsedMb = usedMb,
            ramTotalMb = totalMb,
            activeDbName = dbManager.getActiveDbName(),
            sqliteVersion = dbManager.getSqliteVersion(),
            dbFilePath = dbManager.getDatabasePathString(),
            pmaPackage = pmaPackageManager.checkInstalled(),
            modules = catalog,
            customDownloads = moduleDownloadManager.scanCustomDownloads(),
            showInitialSetup = setupNeeded,
            virtualHosts = ServerRuntime.virtualHosts.value,
            cronJobs = ServerRuntime.cronJobs.value,
            tunnelState = ServerRuntime.tunnelState.value,
            runtimes = ServerRuntime.runtimeManager.states.value,
            terminalLines = listOf(
                TerminalLine(terminalId.getAndIncrement(), "DLS Host Shell v2.2 (PHP + Node V8 + Python + SQLite 3)", TerminalLineType.INFO),
                TerminalLine(terminalId.getAndIncrement(), "Try: help | python python_demo.py | node node_demo.js | php api/users.php", TerminalLineType.OUTPUT)
            )
        )
        refreshWebRoot()
        refreshDatabaseTables()

        // Observe process-scoped server runtime state (synced with foreground service & widget)
        viewModelScope.launch {
            ServerRuntime.serverState.collect { st ->
                _uiState.update { it.copy(serverState = st) }
            }
        }
        viewModelScope.launch {
            ServerRuntime.errorMessage.collect { err ->
                _uiState.update { it.copy(errorMessage = err) }
            }
        }
        viewModelScope.launch {
            ServerRuntime.logs.collect { list ->
                _uiState.update { it.copy(logs = list) }
            }
        }
        viewModelScope.launch {
            ServerRuntime.virtualHosts.collect { list ->
                _uiState.update { it.copy(virtualHosts = list) }
            }
        }
        viewModelScope.launch {
            com.DLS.Host.ir.utils.RequestInspectorBuffer.requests.collect { list ->
                _uiState.update { it.copy(capturedRequests = list) }
            }
        }
        refreshActiveProjectMeta()
        viewModelScope.launch {
            ServerRuntime.cronJobs.collect { list ->
                _uiState.update { it.copy(cronJobs = list) }
            }
        }
        viewModelScope.launch {
            ServerRuntime.proxyRules.collect { list ->
                _uiState.update { it.copy(proxyRules = list) }
            }
        }
        viewModelScope.launch {
            com.DLS.Host.ir.server.LocalSmtpServer.emails.collect { list ->
                _uiState.update { it.copy(capturedEmails = list) }
            }
        }
        viewModelScope.launch {
            com.DLS.Host.ir.server.LocalSmtpServer.isRunning.collect { running ->
                _uiState.update { it.copy(isSmtpRunning = running) }
            }
        }
        viewModelScope.launch {
            com.DLS.Host.ir.server.ServerFirewall.blockedHits.collect { c ->
                _uiState.update { it.copy(firewallBlockedHits = c) }
            }
        }
        viewModelScope.launch {
            com.DLS.Host.ir.server.ServerFirewall.rateLimitedHits.collect { c ->
                _uiState.update { it.copy(firewallRateHits = c) }
            }
        }
        viewModelScope.launch {
            com.DLS.Host.ir.utils.UptimeMonitorEngine.history.collect { list ->
                _uiState.update { it.copy(uptimeHistory = list) }
            }
        }
        viewModelScope.launch {
            ServerRuntime.tunnelState.collect { ts ->
                _uiState.update { it.copy(tunnelState = ts) }
            }
        }
        viewModelScope.launch {
            ServerRuntime.runtimeManager.states.collect { list ->
                _uiState.update { it.copy(runtimes = list) }
            }
        }

        // Run a gentle startup metrics monitor
        startMetricsLoop()

        if (savedConfig.autoStart && ServerRuntime.serverState.value != ServerState.RUNNING) {
            startServer()
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(currentTab = tab, overlay = OverlayScreen.None) }
        when (tab) {
            AppTab.FILES -> refreshFiles()
            AppTab.DATABASE -> refreshDatabaseTables()
            AppTab.DOWNLOADS -> refreshModules()
            AppTab.DASHBOARD -> refreshWebRoot()
            AppTab.SETTINGS -> _uiState.update { it.copy(lanIp = detectLanIp()) }
        }
    }

    fun openOverlay(overlay: OverlayScreen) {
        if (overlay is OverlayScreen.CodeEditor) {
            val file = safeResolve(overlay.relativePath)
            if (file == null || !file.isFile) {
                showToast("فایل پیدا نشد")
                return
            }
            // فایل بزرگ‌تر از حد مجاز باز نمی‌شود تا ذخیره‌ی اشتباه محتوا را خراب نکند
            if (file.length() > MAX_EDITABLE_BYTES) {
                showToast("فایل بزرگ‌تر از ۴ مگابایت است و در ادیتور باز نمی‌شود")
                return
            }
            val content = readFileText(overlay.relativePath)
            _uiState.update {
                it.copy(
                    overlay = overlay,
                    editorContent = content,
                    editorOriginalContent = content
                )
            }
        } else {
            _uiState.update { it.copy(overlay = overlay) }
        }
    }

    fun closeOverlay() {
        _uiState.update { it.copy(overlay = OverlayScreen.None) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    // ---- Server Lifecycle ----

    fun toggleServer() {
        when (_uiState.value.serverState) {
            ServerState.RUNNING, ServerState.STARTING -> stopServer()
            ServerState.STOPPED, ServerState.ERROR -> startServer()
        }
    }

    fun startServer() {
        val currentConfig = _uiState.value.config
        val isFa = currentConfig.language == com.DLS.Host.ir.data.AppLanguage.FA
        _uiState.update { it.copy(errorMessage = null, lanIp = detectLanIp()) }
        viewModelScope.launch {
            delay(200)
            val result = withContext(Dispatchers.IO) { ServerRuntime.startServer(appContext, currentConfig) }
            if (result.isSuccess) {
                val bgSuffix = if (currentConfig.runInBackground) {
                    if (isFa) " (اجرا در پس‌زمینه فعال)" else " (Background enabled)"
                } else ""
                _uiState.update {
                    it.copy(
                        uptimeSeconds = 0L,
                        errorMessage = null,
                        toastMessage = if (isFa) "سرور روی پورت ${currentConfig.port} فعال شد$bgSuffix"
                        else "Server started on port ${currentConfig.port}$bgSuffix"
                    )
                }
            } else {
                val err = result.exceptionOrNull()?.message ?: if (isFa) "خطا در شروع سرور" else "Failed to start server"
                _uiState.update { it.copy(errorMessage = err, toastMessage = err) }
            }
        }
    }

    fun stopServer() {
        val isFa = _uiState.value.config.language == com.DLS.Host.ir.data.AppLanguage.FA
        viewModelScope.launch {
            withContext(Dispatchers.IO) { ServerRuntime.stopServer(appContext) }
            _uiState.update {
                it.copy(
                    uptimeSeconds = 0L,
                    requestsPerSecond = 0L,
                    toastMessage = if (isFa) "سرور متوقف شد" else "Server stopped"
                )
            }
        }
    }

    fun restartServer() {
        val isFa = _uiState.value.config.language == com.DLS.Host.ir.data.AppLanguage.FA
        viewModelScope.launch {
            withContext(Dispatchers.IO) { ServerRuntime.stopServer(appContext) }
            delay(300)
            val cfg = _uiState.value.config
            val result = withContext(Dispatchers.IO) { ServerRuntime.startServer(appContext, cfg) }
            if (result.isSuccess) {
                _uiState.update {
                    it.copy(
                        uptimeSeconds = 0L,
                        lanIp = detectLanIp(),
                        toastMessage = if (isFa) "سرور با موفقیت ری‌استارت شد" else "Server restarted"
                    )
                }
            } else {
                val err = result.exceptionOrNull()?.message ?: if (isFa) "خطا در ری‌استارت سرور" else "Failed to restart server"
                _uiState.update { it.copy(errorMessage = err, toastMessage = err) }
            }
        }
    }

    fun toggleBackgroundExecution(enabled: Boolean) {
        val isFa = _uiState.value.config.language == com.DLS.Host.ir.data.AppLanguage.FA
        updateConfig({ it.copy(runInBackground = enabled) }, restartIfNetworkChanged = false)
        showToast(
            if (enabled) {
                if (isFa) "اجرا در پس‌زمینه فعال شد (حتی با بستن برنامه)"
                else "Background execution enabled (runs when closed)"
            } else {
                if (isFa) "اجرا در پس‌زمینه غیرفعال شد (با بستن برنامه متوقف می‌شود)"
                else "Background execution disabled"
            }
        )
    }

    fun updateConfig(transform: (ServerConfig) -> ServerConfig, restartIfNetworkChanged: Boolean = false) {
        val old = _uiState.value.config
        val updated = transform(old)
        prefs.saveConfig(updated)
        ServerRuntime.updateConfig(appContext, updated)
        _uiState.update { it.copy(config = updated) }
        if (restartIfNetworkChanged &&
            (old.port != updated.port || old.bindLan != updated.bindLan) &&
            ServerRuntime.serverState.value == ServerState.RUNNING
        ) {
            restartServer()
        }
    }

    fun clearLogs() {
        val isFa = _uiState.value.config.language == com.DLS.Host.ir.data.AppLanguage.FA
        ServerRuntime.clearLogs()
        _uiState.update { it.copy(toastMessage = if (isFa) "لاگ‌ها پاک شدند" else "Logs cleared") }
    }

    // ---- Telemetry ----

    private fun startMetricsLoop() {
        metricsJob?.cancel()
        metricsJob = viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val (usedMb, totalMb) = readMemoryMb()
                val cpu = sampleCpuPercent()
                val running = ServerRuntime.serverState.value == ServerState.RUNNING
                val startedAt = ServerRuntime.serverStartedAtMs
                val uptime = if (running && startedAt > 0L) {
                    (SystemClock.elapsedRealtime() - startedAt) / 1000L
                } else 0L
                val rps = if (running) httpServer.consumeRequestsPerSecond() else 0L

                _uiState.update {
                    it.copy(
                        uptimeSeconds = uptime,
                        cpuPercent = if (running) cpu else 0,
                        ramUsedMb = usedMb,
                        ramTotalMb = totalMb,
                        requestsPerSecond = rps,
                        totalRequests = httpServer.totalRequests,
                        totalBytesSent = httpServer.totalBytesSent
                    )
                }
                delay(1000L)
            }
        }
    }

    private fun readMemoryMb(): Pair<Long, Long> {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            val totalMb = (mi.totalMem / (1024 * 1024)).coerceAtLeast(1L)
            val usedMb = ((mi.totalMem - mi.availMem) / (1024 * 1024)).coerceAtLeast(0L)
            return usedMb to totalMb
        }
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val total = (rt.maxMemory() / (1024 * 1024)).coerceAtLeast(1L)
        return used to total
    }

    private fun sampleCpuPercent(): Int {
        return runCatching {
            val now = SystemClock.elapsedRealtime()
            val ticks = Process.getElapsedCpuTime()
            if (lastCpuTicks < 0 || lastSampleMs < 0) {
                lastCpuTicks = ticks
                lastSampleMs = now
                return@runCatching 1
            }
            val dt = (now - lastSampleMs).coerceAtLeast(1L)
            val dc = (ticks - lastCpuTicks).coerceAtLeast(0L)
            lastCpuTicks = ticks
            lastSampleMs = now
            ((dc * 100L) / dt).toInt().coerceIn(0, 100)
        }.getOrDefault(1)
    }

    private fun detectLanIp(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching "127.0.0.1"
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return@runCatching addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    // ---- File Manager ----

    fun refreshWebRoot() {
        viewModelScope.launch(Dispatchers.IO) {
            val items = webRootDir.listFiles() ?: emptyArray()
            val totalSize = computeSize(webRootDir)
            val projectDirs = items.filter { it.isDirectory }.map { it.name }.sorted()
            val activeSub = _uiState.value.config.activeProjectSubdir
            val activeDisplayPath = if (activeSub.isBlank()) {
                webRootDir.absolutePath
            } else {
                File(webRootDir, activeSub).absolutePath
            }
            _uiState.update {
                it.copy(
                    webRootStats = WebRootStats(
                        absolutePath = activeDisplayPath,
                        itemCount = items.size,
                        totalBytes = totalSize
                    ),
                    projectFolders = projectDirs
                )
            }
            refreshFilesSync()
        }
    }

    fun refreshFiles() {
        viewModelScope.launch(Dispatchers.IO) { refreshFilesSync() }
    }

    private fun refreshFilesSync() {
        val rel = _uiState.value.currentDirRelative.trim('/')
        val dir = safeResolve(rel) ?: webRootDir
        val list = dir.listFiles()
            ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase(Locale.US) }))
            ?.map { f ->
                val relPath = f.canonicalFile.relativeTo(webRootDir.canonicalFile).path.replace('\\', '/')
                WebFileItem(
                    name = f.name,
                    relativePath = relPath,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isDirectory) (f.listFiles()?.size?.toLong() ?: 0L) else f.length(),
                    lastModified = f.lastModified(),
                    extension = f.extension.lowercase(Locale.US)
                )
            } ?: emptyList()
        _uiState.update { it.copy(files = list) }
    }

    fun navigateDirectory(relativePath: String) {
        _uiState.update { it.copy(currentDirRelative = relativePath.trim('/')) }
        refreshFiles()
    }

    fun navigateUpDirectory() {
        val current = _uiState.value.currentDirRelative.trim('/')
        if (current.isEmpty()) return
        val parent = current.substringBeforeLast('/', "")
        navigateDirectory(parent)
    }

    fun createFile(name: String, content: String) {
        val cleanName = name.trim().replace("/", "").replace("..", "")
        if (cleanName.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dir = safeResolve(_uiState.value.currentDirRelative) ?: webRootDir
            val target = File(dir, cleanName)
            if (target.exists()) {
                showToast("فایلی با این نام وجود دارد")
                return@launch
            }
            target.writeText(content, Charsets.UTF_8)
            ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast("فایل $cleanName ساخته شد")
        }
    }

    fun createFolder(name: String) {
        val cleanName = name.trim().replace("/", "").replace("..", "")
        if (cleanName.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dir = safeResolve(_uiState.value.currentDirRelative) ?: webRootDir
            val target = File(dir, cleanName)
            if (target.mkdirs() || target.isDirectory) {
                ServerRuntime.notifyFileChanged()
                refreshWebRoot()
                showToast("پوشه $cleanName ساخته شد")
            } else {
                showToast("خطا در ساخت پوشه")
            }
        }
    }

    fun deleteFile(relativePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = safeResolve(relativePath) ?: return@launch
            if (target.canonicalFile == webRootDir.canonicalFile) return@launch
            val deleted = if (target.isDirectory) target.deleteRecursively() else target.delete()
            if (deleted) ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast(if (deleted) "مورد حذف شد" else "خطا در حذف")
        }
    }

    fun renameFile(relativePath: String, newName: String) {
        val clean = newName.trim().replace("/", "").replace("..", "")
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val target = safeResolve(relativePath) ?: return@launch
            val dest = File(target.parentFile, clean)
            val ok = target.renameTo(dest)
            if (ok) ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast(if (ok) "نام تغییر کرد" else "خطا در تغییر نام")
        }
    }

    // ---- انتخاب چندتایی: کپی، انتقال، چسباندن، ZIP، استخراج، حذف ----

    fun setFileClipboard(paths: List<String>, move: Boolean) {
        if (paths.isEmpty()) {
            _uiState.update { it.copy(fileClipboard = emptyList(), fileClipboardIsMove = false) }
            return
        }
        _uiState.update { it.copy(fileClipboard = paths, fileClipboardIsMove = move) }
        showToast(if (move) "${paths.size} مورد برای انتقال آماده است" else "${paths.size} مورد کپی شد")
    }

    fun pasteFileClipboard() {
        val paths = _uiState.value.fileClipboard
        val move = _uiState.value.fileClipboardIsMove
        if (paths.isEmpty()) return
        val destRel = _uiState.value.currentDirRelative
        viewModelScope.launch(Dispatchers.IO) {
            val root = webRootDir.canonicalFile
            val destDir = safeResolve(destRel) ?: root
            var done = 0
            var failed = 0
            for (rel in paths) {
                val src = safeResolve(rel)?.takeIf { it.exists() && it != root }
                if (src == null) {
                    failed++
                    continue
                }
                // جلوگیری از کپی یا انتقال یک پوشه داخل خودش
                if (src.isDirectory) {
                    val srcPath = src.canonicalPath
                    val destPath = destDir.canonicalPath
                    if (destPath == srcPath || destPath.startsWith(srcPath + File.separator)) {
                        failed++
                        continue
                    }
                }
                val target = uniqueTarget(destDir, src.name)
                val ok = if (move) {
                    src.renameTo(target) || (copyTree(src, target) && src.deleteRecursively())
                } else {
                    copyTree(src, target)
                }
                if (ok) done++ else failed++
            }
            if (done > 0) ServerRuntime.notifyFileChanged()
            if (move && done > 0) {
                _uiState.update { it.copy(fileClipboard = emptyList(), fileClipboardIsMove = false) }
            }
            refreshWebRoot()
            showToast(if (failed == 0) "$done مورد چسبانده شد" else "$done مورد چسبانده شد، $failed مورد ناموفق بود")
        }
    }

    fun zipSelection(paths: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val root = webRootDir.canonicalFile
            var ok = 0
            for (rel in paths) {
                val target = safeResolve(rel)?.takeIf { it.exists() && it != root } ?: continue
                val destZip = uniqueTarget(target.parentFile ?: root, "${target.name}.zip")
                if (com.DLS.Host.ir.utils.ZipUtils.compressToZip(target, destZip).isSuccess) ok++
            }
            if (ok > 0) ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast("$ok فایل ZIP ساخته شد")
        }
    }

    fun extractSelection(paths: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val root = webRootDir.canonicalFile
            var ok = 0
            for (rel in paths.filter { it.endsWith(".zip", ignoreCase = true) }) {
                val zipFile = safeResolve(rel)?.takeIf { it.isFile } ?: continue
                if (com.DLS.Host.ir.utils.ZipUtils.extractZip(zipFile, zipFile.parentFile ?: root).isSuccess) ok++
            }
            if (ok > 0) ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast("$ok فایل ZIP استخراج شد")
        }
    }

    fun deleteSelection(paths: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val root = webRootDir.canonicalFile
            var deleted = 0
            for (rel in paths) {
                val target = safeResolve(rel)?.takeIf { it.exists() && it != root } ?: continue
                val ok = if (target.isDirectory) target.deleteRecursively() else target.delete()
                if (ok) deleted++
            }
            if (deleted > 0) ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast("$deleted مورد حذف شد")
        }
    }

    private fun uniqueTarget(dir: File, name: String): File {
        val first = File(dir, name)
        if (!first.exists()) return first
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 2
        while (File(dir, "$base ($i)$ext").exists()) i++
        return File(dir, "$base ($i)$ext")
    }

    private fun copyTree(src: File, dst: File): Boolean = runCatching {
        if (src.isDirectory) {
            dst.mkdirs()
            src.listFiles()?.forEach { child -> copyTree(child, File(dst, child.name)) }
        } else {
            src.copyTo(dst, overwrite = false)
        }
        true
    }.getOrDefault(false)

    fun importDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dir = safeResolve(_uiState.value.currentDirRelative) ?: webRootDir
            var imported = 0
            for (uri in uris) {
                val fileName = resolveUriFileName(uri) ?: "imported_${System.currentTimeMillis()}"
                val safeName = fileName.replace("/", "_").replace("..", "")
                runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        File(dir, safeName).outputStream().use { out -> input.copyTo(out) }
                        imported++
                    }
                }
            }
            if (imported > 0) ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast("$imported فایل وارد پروژه شد")
        }
    }

    fun resetStarterProject() {
        viewModelScope.launch(Dispatchers.IO) {
            StarterProjectSeeder.seedIfEmpty(appContext, forceReset = true)
            ServerRuntime.notifyFileChanged()
            refreshWebRoot()
            showToast("فایل‌های نمونه با موفقیت بازنشانی شدند")
        }
    }

    fun setActiveProject(subdir: String) {
        updateConfig({ it.copy(activeProjectSubdir = subdir) })
        refreshWebRoot()
        refreshActiveProjectMeta()
        showToast(if (subdir.isBlank()) "پروژه اصلی فعال شد" else "پروژه /$subdir فعال شد")
    }

    // ---- Editor ----

    fun updateEditorContent(text: String) {
        _uiState.update { it.copy(editorContent = text) }
    }

    fun saveEditorFile() {
        val overlay = _uiState.value.overlay as? OverlayScreen.CodeEditor ?: return
        val content = _uiState.value.editorContent
        viewModelScope.launch(Dispatchers.IO) {
            val target = safeResolve(overlay.relativePath) ?: return@launch
            target.writeText(content, Charsets.UTF_8)
            ServerRuntime.notifyFileChanged()
            _uiState.update {
                it.copy(
                    editorOriginalContent = content,
                    toastMessage = "ذخیره شد: ${overlay.fileName}"
                )
            }
            refreshWebRoot()
        }
    }

    private fun readFileText(relativePath: String): String {
        val f = safeResolve(relativePath) ?: return ""
        return runCatching {
            if (f.length() > MAX_EDITABLE_BYTES) "/* فایل بزرگ‌تر از ۳۰۰ کیلوبایت است */"
            else f.readText(Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun safeResolve(relativePath: String): File? {
        val clean = relativePath.trim().removePrefix("/")
        val f = File(webRootDir, clean).canonicalFile
        return if (f.startsWith(webRootDir.canonicalFile)) f else null
    }

    private fun computeSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { computeSize(it) } ?: 0L
    }

    private fun resolveUriFileName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    // ---- Database ----

    fun refreshDatabaseTables() {
        viewModelScope.launch(Dispatchers.IO) {
            val dbs = dbManager.listDatabases()
            val activeName = dbManager.getActiveDbName()
            val tables = dbManager.getTables()
            val path = dbManager.getDatabasePathString()
            _uiState.update { state ->
                val selected = state.selectedTable?.takeIf { sel -> tables.any { it.name == sel } }
                    ?: tables.firstOrNull()?.name
                state.copy(
                    databases = dbs,
                    activeDbName = activeName,
                    dbTables = tables,
                    selectedTable = selected,
                    dbFilePath = path
                )
            }
        }
    }

    fun createDatabase(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = dbManager.createDatabase(name)
            if (res.isSuccess) {
                refreshDatabaseTables()
                showToast("پایگاه داده '${res.getOrNull()?.name}' ساخته و فعال شد")
            } else {
                showToast(res.exceptionOrNull()?.message ?: "خطا در ساخت پایگاه داده")
            }
        }
    }

    fun switchDatabase(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = dbManager.switchDatabase(name)
            if (ok) {
                _uiState.update { it.copy(selectedTable = null, sqlResult = null) }
                refreshDatabaseTables()
                showToast("پایگاه داده '$name' فعال شد")
            } else {
                showToast("پایگاه داده یافت نشد")
            }
        }
    }

    fun dropDatabase(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = dbManager.dropDatabase(name)
            if (res.isSuccess) {
                refreshDatabaseTables()
                showToast("پایگاه داده '$name' حذف شد")
            } else {
                showToast(res.exceptionOrNull()?.message ?: "خطا در حذف پایگاه داده")
            }
        }
    }

    fun importSqlFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val sql = appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val res = dbManager.importSqlScript(sql)
                _uiState.update { it.copy(sqlResult = res, toastMessage = res.message) }
                refreshDatabaseTables()
            }.onFailure { e ->
                showToast("خطا در خواندن فایل SQL: ${e.message}")
            }
        }
    }

    fun truncateTable(tableName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = dbManager.truncateTable(tableName)
            _uiState.update { it.copy(sqlResult = res, toastMessage = "جدول $tableName خالی شد") }
            refreshDatabaseTables()
        }
    }

    fun updateSqlInput(sql: String) {
        _uiState.update { it.copy(sqlInput = sql) }
    }

    fun selectDbTableAndPreview(tableName: String) {
        val query = "SELECT * FROM \"$tableName\" LIMIT 100;"
        _uiState.update { it.copy(selectedTable = tableName, sqlInput = query) }
        runSqlQuery(query)
    }

    fun runSqlQuery(customSql: String? = null) {
        val sql = customSql ?: _uiState.value.sqlInput
        viewModelScope.launch(Dispatchers.IO) {
            val res = dbManager.executeQuery(sql)
            _uiState.update { it.copy(sqlResult = res) }
            refreshDatabaseTables()
        }
    }

    fun insertRow(tableName: String, values: Map<String, String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = dbManager.insertRow(tableName, values)
            _uiState.update { it.copy(sqlResult = res, toastMessage = res.message) }
            if (!res.isError) {
                selectDbTableAndPreview(tableName)
            }
        }
    }

    fun dropTable(tableName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = dbManager.dropTable(tableName)
            _uiState.update { it.copy(sqlResult = res, toastMessage = "جدول $tableName حذف شد") }
            refreshDatabaseTables()
        }
    }

    fun exportSqlDump(): String = dbManager.exportSqlDump()
    fun exportJsonDump(): String = dbManager.exportJson()

    // ---- Official phpMyAdmin Package Downloader ----

    fun downloadOfficialPhpMyAdmin() {
        if (_uiState.value.pmaPackage.state == PackageDownloadState.DOWNLOADING ||
            _uiState.value.pmaPackage.state == PackageDownloadState.EXTRACTING
        ) return
        val cfg = _uiState.value.config
        viewModelScope.launch(Dispatchers.IO) {
            val result = pmaPackageManager.downloadAndExtract(
                dbUser = cfg.dbAdminUser.ifBlank { "root" },
                dbPass = cfg.dbAdminPassword,
                onProgress = { info ->
                    _uiState.update { it.copy(pmaPackage = info) }
                }
            )
            _uiState.update {
                it.copy(
                    pmaPackage = result,
                    toastMessage = when (result.state) {
                        PackageDownloadState.INSTALLED -> "بسته رسمی phpMyAdmin ${result.version} با موفقیت دانلود و استخراج شد"
                        PackageDownloadState.ERROR -> result.errorMessage ?: "خطا در دانلود بسته"
                        else -> result.errorMessage
                    }
                )
            }
        }
    }

    fun cancelPhpMyAdminDownload() {
        pmaPackageManager.cancel()
        _uiState.update { it.copy(toastMessage = "در حال لغو دانلود...") }
    }

    fun deleteOfficialPhpMyAdmin() {
        viewModelScope.launch(Dispatchers.IO) {
            val info = pmaPackageManager.deleteInstalled()
            _uiState.update { it.copy(pmaPackage = info, toastMessage = "فایل‌های دانلودشده phpMyAdmin حذف شدند") }
        }
    }

    fun regenerateWampConfigPhp() {
        val cfg = _uiState.value.config
        viewModelScope.launch(Dispatchers.IO) {
            pmaPackageManager.writeWampConfigPhp(cfg.dbAdminUser.ifBlank { "root" }, cfg.dbAdminPassword)
        }
    }

    // ---- Downloads & Module Manager ----

    fun refreshModules() {
        viewModelScope.launch(Dispatchers.IO) {
            ServerRuntime.runtimeManager.refreshAllFromDisk()
            val catalog = moduleDownloadManager.getCuratedCatalog()
            val custom = moduleDownloadManager.scanCustomDownloads()
            val pma = pmaPackageManager.checkInstalled()
            _uiState.update { state ->
                val mergedCatalog = catalog.map { fresh ->
                    val existing = state.modules.firstOrNull { it.id == fresh.id }
                    if (existing?.state == PackageDownloadState.DOWNLOADING ||
                        existing?.state == PackageDownloadState.EXTRACTING
                    ) existing else fresh
                }
                state.copy(modules = mergedCatalog, customDownloads = custom, pmaPackage = pma)
            }
        }
    }

    fun downloadModule(item: DownloadModuleItem) {
        val cfg = _uiState.value.config
        _uiState.update { state ->
            state.copy(
                modules = state.modules.map {
                    if (it.id == item.id) it.copy(state = PackageDownloadState.DOWNLOADING, bytesDownloaded = 0L, errorMessage = null) else it
                }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = moduleDownloadManager.downloadCatalogItem(
                item = item,
                dbUser = cfg.dbAdminUser.ifBlank { "root" },
                dbPass = cfg.dbAdminPassword,
                onProgress = { progressItem ->
                    _uiState.update { state ->
                        state.copy(
                            modules = state.modules.map { if (it.id == item.id) progressItem else it },
                            pmaPackage = if (item.id == "phpmyadmin") {
                                state.pmaPackage.copy(
                                    state = progressItem.state,
                                    bytesDownloaded = progressItem.bytesDownloaded,
                                    totalBytes = progressItem.totalBytes,
                                    speedKbps = progressItem.speedKbps
                                )
                            } else state.pmaPackage
                        )
                    }
                }
            )
            _uiState.update { state ->
                state.copy(
                    modules = state.modules.map { if (it.id == item.id) result else it },
                    pmaPackage = if (item.id == "phpmyadmin") pmaPackageManager.checkInstalled() else state.pmaPackage,
                    toastMessage = when (result.state) {
                        PackageDownloadState.INSTALLED -> "${result.title} دانلود و آماده استفاده شد"
                        PackageDownloadState.ERROR -> result.errorMessage ?: "خطا در دانلود"
                        else -> result.errorMessage
                    }
                )
            }
            refreshWebRoot()
        }
    }

    fun downloadFromGitHubOrUrl(input: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = moduleDownloadManager.downloadFromGitHubOrUrl(
                rawInput = input,
                onProgress = { prog ->
                    _uiState.update { it.copy(activeCustomDownload = prog) }
                }
            )
            if (result.isSuccess) {
                val item = result.getOrThrow()
                _uiState.update {
                    it.copy(
                        activeCustomDownload = null,
                        customDownloads = moduleDownloadManager.scanCustomDownloads(),
                        toastMessage = "${item.title} با موفقیت دانلود و استخراج شد"
                    )
                }
                refreshWebRoot()
            } else {
                val err = result.exceptionOrNull()?.message ?: "خطا در دانلود"
                _uiState.update { it.copy(activeCustomDownload = null, toastMessage = err) }
            }
        }
    }

    fun installNpmPackage(pkgName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val stub = DownloadModuleItem(
                id = "npm_$pkgName",
                title = pkgName,
                version = "npm",
                description = "در حال نصب از jsDelivr...",
                category = com.DLS.Host.ir.data.ModuleCategory.WEB_JS,
                urls = emptyList(),
                isZipArchive = false,
                installToWebRoot = true,
                folderName = pkgName,
                estimatedBytes = 0L,
                state = PackageDownloadState.DOWNLOADING
            )
            _uiState.update { it.copy(activeCustomDownload = stub) }
            val result = moduleDownloadManager.installNpmPackage(pkgName)
            _uiState.update {
                it.copy(
                    activeCustomDownload = null,
                    customDownloads = moduleDownloadManager.scanCustomDownloads(),
                    toastMessage = if (result.isSuccess) "پکیج npm '${result.getOrThrow().title}' نصب شد"
                    else result.exceptionOrNull()?.message ?: "خطا در نصب npm"
                )
            }
            refreshModules()
            refreshWebRoot()
        }
    }

    fun installPipPackage(pkgName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val stub = DownloadModuleItem(
                id = "pip_$pkgName",
                title = pkgName,
                version = "PyPI",
                description = "در حال دریافت از PyPI...",
                category = com.DLS.Host.ir.data.ModuleCategory.PYTHON,
                urls = emptyList(),
                isZipArchive = true,
                installToWebRoot = true,
                folderName = pkgName,
                estimatedBytes = 0L,
                state = PackageDownloadState.DOWNLOADING
            )
            _uiState.update { it.copy(activeCustomDownload = stub) }
            val result = moduleDownloadManager.installPipPackage(pkgName)
            _uiState.update {
                it.copy(
                    activeCustomDownload = null,
                    customDownloads = moduleDownloadManager.scanCustomDownloads(),
                    toastMessage = if (result.isSuccess) "کتابخانه پایتون '${result.getOrThrow().title}' نصب شد"
                    else result.exceptionOrNull()?.message ?: "خطا در نصب pip"
                )
            }
            refreshModules()
            refreshWebRoot()
        }
    }

    fun openTerminalAndRun(command: String) {
        com.DLS.Host.ir.terminal.TerminalMode.appConsole = true
        openOverlay(OverlayScreen.Terminal)
        runTerminalCommand(command)
    }

    fun getTerminalHistory(): List<String> = terminalExecutor.getHistory()

    fun cancelModuleDownload(id: String) {
        moduleDownloadManager.cancel(id)
        _uiState.update { state ->
            state.copy(
                modules = state.modules.map { if (it.id == id) it.copy(state = PackageDownloadState.IDLE) else it },
                activeCustomDownload = if (state.activeCustomDownload?.id == id) null else state.activeCustomDownload,
                toastMessage = "دانلود لغو شد"
            )
        }
    }

    fun deleteModule(item: DownloadModuleItem) {
        viewModelScope.launch(Dispatchers.IO) {
            moduleDownloadManager.deleteItem(item)
            refreshModules()
            refreshWebRoot()
            showToast("${item.title} حذف شد")
        }
    }

    fun openRelativeFolderInFiles(relativePath: String) {
        _uiState.update {
            it.copy(
                currentTab = AppTab.FILES,
                overlay = OverlayScreen.None,
                currentDirRelative = relativePath.trim('/')
            )
        }
        refreshFiles()
    }

    // ---- First-Launch Initial Setup ----

    fun startInitialSetup(selectedIds: Set<String>) {
        if (_uiState.value.isInitialSetupRunning) return
        val targetModules = _uiState.value.modules.filter {
            it.id in selectedIds && it.state != PackageDownloadState.INSTALLED
        }
        val targetRuntimes = _uiState.value.runtimes.filter {
            it.spec.id in selectedIds &&
                it.status != com.DLS.Host.ir.data.RuntimeStatus.INSTALLED &&
                it.status != com.DLS.Host.ir.data.RuntimeStatus.TESTED_OK
        }
        val totalTargets = targetModules.size + targetRuntimes.size
        if (totalTargets == 0) {
            completeInitialSetupAndEnter()
            return
        }

        val cfg = _uiState.value.config
        val firstTitle = targetModules.firstOrNull()?.title
            ?: targetRuntimes.firstOrNull()?.spec?.displayName.orEmpty()
        _uiState.update {
            it.copy(
                isInitialSetupRunning = true,
                initialSetupFinished = false,
                initialSetupCompletedCount = 0,
                initialSetupTotalCount = totalTargets,
                initialSetupFailedCount = 0,
                initialSetupCurrentTitle = firstTitle,
                initialSetupCurrentSpeedKbps = 0L
            )
        }

        setupJob?.cancel()
        setupJob = viewModelScope.launch(Dispatchers.IO) {
            var completed = 0
            var failed = 0

            for (item in targetModules) {
                if (!isActive) break
                _uiState.update { state ->
                    state.copy(
                        initialSetupCurrentTitle = item.title,
                        initialSetupCurrentSpeedKbps = 0L,
                        modules = state.modules.map {
                            if (it.id == item.id) {
                                it.copy(
                                    state = PackageDownloadState.DOWNLOADING,
                                    bytesDownloaded = 0L,
                                    errorMessage = null
                                )
                            } else it
                        }
                    )
                }

                val result = moduleDownloadManager.downloadCatalogItem(
                    item = item,
                    dbUser = cfg.dbAdminUser.ifBlank { "root" },
                    dbPass = cfg.dbAdminPassword,
                    onProgress = { progressItem ->
                        _uiState.update { state ->
                            state.copy(
                                initialSetupCurrentSpeedKbps = progressItem.speedKbps,
                                modules = state.modules.map {
                                    if (it.id == item.id) progressItem else it
                                },
                                pmaPackage = if (item.id == "phpmyadmin") {
                                    state.pmaPackage.copy(
                                        state = progressItem.state,
                                        bytesDownloaded = progressItem.bytesDownloaded,
                                        totalBytes = progressItem.totalBytes,
                                        speedKbps = progressItem.speedKbps
                                    )
                                } else state.pmaPackage
                            )
                        }
                    }
                )

                if (!isActive) break

                when (result.state) {
                    PackageDownloadState.INSTALLED -> completed++
                    PackageDownloadState.ERROR -> failed++
                    else -> {
                        // Cancelled mid-stream
                        _uiState.update { state ->
                            state.copy(
                                isInitialSetupRunning = false,
                                initialSetupFinished = false,
                                initialSetupCurrentTitle = "",
                                initialSetupCurrentSpeedKbps = 0L,
                                modules = state.modules.map { if (it.id == item.id) result else it }
                            )
                        }
                        return@launch
                    }
                }

                _uiState.update { state ->
                    state.copy(
                        initialSetupCompletedCount = completed,
                        initialSetupFailedCount = failed,
                        modules = state.modules.map { if (it.id == item.id) result else it },
                        pmaPackage = if (item.id == "phpmyadmin") pmaPackageManager.checkInstalled() else state.pmaPackage
                    )
                }
            }

            // Download selected PHP / Python / phpMyAdmin / WebLib runtimes sequentially
            val speedCollector = launch {
                ServerRuntime.runtimeManager.states.collect { list ->
                    val active = list.firstOrNull {
                        it.status == com.DLS.Host.ir.data.RuntimeStatus.DOWNLOADING ||
                            it.status == com.DLS.Host.ir.data.RuntimeStatus.VERIFYING
                    }
                    if (active != null) {
                        _uiState.update { state ->
                            state.copy(initialSetupCurrentSpeedKbps = active.speedKbps)
                        }
                    }
                }
            }

            try {
                for (rt in targetRuntimes) {
                    if (!isActive) break
                    _uiState.update { state ->
                        state.copy(
                            initialSetupCurrentTitle = rt.spec.displayName,
                            initialSetupCurrentSpeedKbps = 0L
                        )
                    }

                    val res = ServerRuntime.runtimeManager.downloadRuntime(
                        id = rt.spec.id,
                        dbUser = cfg.dbAdminUser.ifBlank { "root" },
                        dbPass = cfg.dbAdminPassword
                    )

                    if (!isActive) break

                    res.onSuccess { installed ->
                        completed++
                        withContext(Dispatchers.Main) {
                            val currentCfg = _uiState.value.config
                            when (installed.spec.groupKey) {
                                "php" -> if (currentCfg.activePhpRuntimeVersion.isBlank()) {
                                    setActiveRuntime("php", installed.spec.version)
                                }
                                "python" -> if (currentCfg.activePythonRuntimeVersion.isBlank()) {
                                    setActiveRuntime("python", installed.spec.version)
                                }
                                "node" -> if (currentCfg.activeNodeRuntimeVersion.isBlank()) {
                                    setActiveRuntime("node", installed.spec.version)
                                }
                                "phpmyadmin" -> if (currentCfg.activePhpMyAdminVersion.isBlank()) {
                                    setActiveRuntime("phpmyadmin", installed.spec.version)
                                }
                                "bootstrap" -> if (currentCfg.activeBootstrapVersion.isBlank()) {
                                    setActiveRuntime("bootstrap", installed.spec.version)
                                }
                                "jquery" -> if (currentCfg.activeJqueryVersion.isBlank()) {
                                    setActiveRuntime("jquery", installed.spec.version)
                                }
                                "vue" -> if (currentCfg.activeVueVersion.isBlank()) {
                                    setActiveRuntime("vue", installed.spec.version)
                                }
                            }
                        }
                    }.onFailure { err ->
                        if (err.message == "Cancelled") {
                            _uiState.update { state ->
                                state.copy(
                                    isInitialSetupRunning = false,
                                    initialSetupFinished = false,
                                    initialSetupCurrentTitle = "",
                                    initialSetupCurrentSpeedKbps = 0L
                                )
                            }
                            return@launch
                        }
                        failed++
                    }

                    _uiState.update { state ->
                        state.copy(
                            initialSetupCompletedCount = completed,
                            initialSetupFailedCount = failed
                        )
                    }
                }
            } finally {
                speedCollector.cancel()
            }

            if (failed == 0 && completed == totalTargets) {
                prefs.setInitialSetupDone(true)
            }

            ServerRuntime.runtimeManager.refreshAllFromDisk()
            refreshWebRoot()
            _uiState.update { state ->
                state.copy(
                    isInitialSetupRunning = false,
                    initialSetupFinished = true,
                    initialSetupCurrentTitle = "",
                    initialSetupCurrentSpeedKbps = 0L,
                    pmaPackage = pmaPackageManager.checkInstalled(),
                    toastMessage = if (failed == 0) {
                        "همه ماژول‌ها و موتورهای انتخابی با موفقیت نصب شدند"
                    } else {
                        "$completed مورد نصب شد، $failed مورد ناموفق بود"
                    }
                )
            }
        }
    }

    fun cancelInitialSetup() {
        setupJob?.cancel()
        setupJob = null
        moduleDownloadManager.cancelAll()
        ServerRuntime.runtimeManager.states.value.forEach { rt ->
            if (rt.status == com.DLS.Host.ir.data.RuntimeStatus.DOWNLOADING ||
                rt.status == com.DLS.Host.ir.data.RuntimeStatus.VERIFYING
            ) {
                ServerRuntime.runtimeManager.cancel(rt.spec.id)
            }
        }
        _uiState.update { state ->
            state.copy(
                isInitialSetupRunning = false,
                initialSetupFinished = false,
                initialSetupCurrentTitle = "",
                initialSetupCurrentSpeedKbps = 0L,
                modules = state.modules.map {
                    if (it.state == PackageDownloadState.DOWNLOADING || it.state == PackageDownloadState.EXTRACTING) {
                        it.copy(state = PackageDownloadState.IDLE, bytesDownloaded = 0L, speedKbps = 0L)
                    } else it
                },
                toastMessage = "دانلود اولیه متوقف شد"
            )
        }
    }

    fun completeInitialSetupAndEnter() {
        setupJob?.cancel()
        setupJob = null
        prefs.setInitialSetupDone(true)
        _uiState.update {
            it.copy(
                showInitialSetup = false,
                isInitialSetupRunning = false,
                initialSetupFinished = false,
                initialSetupCurrentTitle = "",
                initialSetupCurrentSpeedKbps = 0L,
                currentTab = AppTab.DASHBOARD
            )
        }
        refreshModules()
        ServerRuntime.runtimeManager.refreshAllFromDisk()
        refreshWebRoot()
    }

    fun reopenInitialSetup() {
        refreshModules()
        ServerRuntime.runtimeManager.refreshAllFromDisk()
        _uiState.update {
            it.copy(
                showInitialSetup = true,
                isInitialSetupRunning = false,
                initialSetupFinished = false,
                initialSetupCompletedCount = 0,
                initialSetupTotalCount = 0,
                initialSetupFailedCount = 0,
                initialSetupCurrentTitle = "",
                initialSetupCurrentSpeedKbps = 0L,
                overlay = OverlayScreen.None
            )
        }
    }

    // ---- Terminal (Full Dev Command Suite) ----

    private val terminalExecutor by lazy {
        newExecutor { text, type -> appendTerminal(text, type) }
    }

    private val shellExecutor by lazy {
        newExecutor { _, _ -> }
    }

    private fun newExecutor(output: (String, com.DLS.Host.ir.data.TerminalLineType) -> Unit): TerminalCommandExecutor =
        TerminalCommandExecutor(
            context = appContext,
            webRootDir = webRootDir,
            dbManager = dbManager,
            nodeRunner = nodeRunner,
            moduleManager = moduleDownloadManager,
            getConfig = { _uiState.value.config },
            getServerState = { _uiState.value.serverState },
            getServerUrl = { _uiState.value.serverUrl },
            getActiveServiceCount = { _uiState.value.activeServiceCount },
            getTotalRequests = { _uiState.value.totalRequests },
            getLanIp = { detectLanIp() },
            getRecentLogs = {
                _uiState.value.logs.map { "[${it.timestamp}] ${it.method} ${it.path} -> ${it.statusCode}" }
            },
            onStartServer = { viewModelScope.launch { startServer() } },
            onStopServer = { viewModelScope.launch { stopServer() } },
            onRestartServer = { viewModelScope.launch { restartServer() } },
            onChangePort = { p -> updateConfig({ it.copy(port = p) }, true) },
            onRefreshFiles = { refreshWebRoot() },
            onRefreshModules = { refreshModules() },
            onRefreshDb = { refreshDatabaseTables() },
            onClear = { _uiState.update { it.copy(terminalLines = emptyList()) } },
            onEmit = output
        )

    fun runTerminalCommand(raw: String) {
        val cmdLine = raw.trim()
        if (cmdLine.isEmpty()) return
        val dir = terminalExecutor.cwdRelative.let { if (it.isEmpty()) "~" else "~/$it" }
        appendTerminal("$dir \$ $cmdLine", TerminalLineType.COMMAND)
        viewModelScope.launch(Dispatchers.IO) {
            terminalExecutor.runLine(cmdLine)
            _uiState.update { it.copy(terminalCwd = terminalExecutor.cwdRelative) }
        }
    }

    fun runScriptInTerminal(relativePath: String) {
        com.DLS.Host.ir.terminal.TerminalMode.appConsole = true
        val ext = relativePath.substringAfterLast('.', "").lowercase(Locale.US)
        openOverlay(OverlayScreen.Terminal)
        when (ext) {
            "js", "mjs" -> runTerminalCommand("node \"$relativePath\"")
            "php" -> runTerminalCommand("php \"$relativePath\"")
            "py" -> runTerminalCommand("python \"$relativePath\"")
            "sql" -> {
                val f = safeResolve(relativePath)
                if (f != null && f.isFile) {
                    val sql = f.readText()
                    runTerminalCommand("sql $sql")
                }
            }
            else -> runTerminalCommand("cat \"$relativePath\"")
        }
    }

    private val ansiEscape = Regex("\u001B\\[[0-9;?]*[A-Za-z]")

    private fun appendTerminal(raw: String, type: TerminalLineType) {
        // مثل ترمینال واقعی: بعد از \r فقط آخرین بازنویسی هر خط دیده می‌شود
        val text = raw.replace(ansiEscape, "").replace("\r\n", "\n")
            .split('\n').joinToString("\n") { it.trimEnd('\r').substringAfterLast('\r') }
        _uiState.update { state ->
            val next = (state.terminalLines + TerminalLine(terminalId.getAndIncrement(), text, type)).takeLast(250)
            state.copy(terminalLines = next)
        }
    }

    // ---- Virtual Hosts ----

    fun addVirtualHost(vhost: VirtualHost) {
        val updated = ServerRuntime.virtualHosts.value.filterNot {
            it.domain.equals(vhost.domain, ignoreCase = true)
        } + vhost
        ServerRuntime.saveVirtualHosts(updated)
        showToast("هاست مجازی ${vhost.domain} ثبت شد")
    }

    fun toggleVirtualHost(id: String, enabled: Boolean) {
        val updated = ServerRuntime.virtualHosts.value.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        ServerRuntime.saveVirtualHosts(updated)
    }

    fun deleteVirtualHost(id: String) {
        val updated = ServerRuntime.virtualHosts.value.filterNot { it.id == id }
        ServerRuntime.saveVirtualHosts(updated)
        showToast("هاست مجازی حذف شد")
    }

    // ---- Local Cron Jobs ----

    fun addCronJob(job: CronJob) {
        val updated = ServerRuntime.cronJobs.value + job
        ServerRuntime.saveCronJobs(updated)
        showToast("کار زمان‌بندی‌شده ${job.name} اضافه شد")
    }

    fun toggleCronJob(id: String, enabled: Boolean) {
        val updated = ServerRuntime.cronJobs.value.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        ServerRuntime.saveCronJobs(updated)
    }

    fun runCronJobNow(id: String) {
        ServerRuntime.runCronJobNow(appContext, id)
        showToast("اجرای کار آغاز شد")
    }

    fun deleteCronJob(id: String) {
        val updated = ServerRuntime.cronJobs.value.filterNot { it.id == id }
        ServerRuntime.saveCronJobs(updated)
        showToast("کار زمان‌بندی‌شده حذف شد")
    }

    // ---- Public Internet Tunnel (Localtunnel Protocol) ----

    fun startPublicTunnel(subdomain: String, tunnelHost: String, targetVhostDomain: String) {
        val cleanSub = com.DLS.Host.ir.server.PublicTunnelManager.sanitizeSubdomain(subdomain)
        val cleanHost = tunnelHost.trim().ifBlank { "localtunnel.me" }
        prefs.saveTunnelPrefs(cleanSub, cleanHost, targetVhostDomain)

        val current = _uiState.value
        if (current.serverState != ServerState.RUNNING) {
            val res = ServerRuntime.startServer(appContext, current.config)
            if (res.isFailure) {
                showToast("ابتدا سرور محلی باید اجرا شود")
                return
            }
        }

        ServerRuntime.tunnelManager.start(
            localPort = current.config.port,
            requestedSubdomain = cleanSub,
            tunnelServerHost = cleanHost,
            targetVhostDomain = targetVhostDomain
        )
    }

    fun stopPublicTunnel() {
        ServerRuntime.tunnelManager.stop()
        showToast("تونل عمومی متوقف شد")
    }

    fun refreshTunnelPassword() {
        ServerRuntime.tunnelManager.refreshPassword()
    }

    // ---- Diagnostics & Anti-Clone ----

    fun runDiagnostics() {
        if (_uiState.value.isRunningDiagnostics) return
        _uiState.update { it.copy(isRunningDiagnostics = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val report = DeviceDiagnostics.runFullSuite(
                context = appContext,
                webRootDir = webRootDir,
                dbManager = dbManager,
                serverState = _uiState.value.serverState,
                serverPort = _uiState.value.config.port
            )
            _uiState.update { it.copy(diagnosticsReport = report, isRunningDiagnostics = false) }
        }
    }

    // ---- Real Downloadable WASM Runtimes (Zend PHP & CPython Pyodide) ----

    fun refreshRuntimes() {
        ServerRuntime.runtimeManager.refreshAllFromDisk()
    }

    fun downloadRuntime(id: String) {
        val cfgSnap = _uiState.value.config
        viewModelScope.launch(Dispatchers.IO) {
            val res = ServerRuntime.runtimeManager.downloadRuntime(
                id = id,
                dbUser = cfgSnap.dbAdminUser,
                dbPass = cfgSnap.dbAdminPassword
            )
            withContext(Dispatchers.Main) {
                res.onSuccess { rt ->
                    showToast("${rt.spec.displayName} دانلود شد!")
                    val cfg = _uiState.value.config
                    when (rt.spec.groupKey) {
                        "php" -> {
                            if (cfg.activePhpRuntimeVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                            verifyRuntime(id)
                        }
                        "python" -> {
                            if (cfg.activePythonRuntimeVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                            verifyRuntime(id)
                        }
                        "node" -> {
                            if (cfg.activeNodeRuntimeVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                            verifyRuntime(id)
                        }
                        "phpmyadmin" -> {
                            if (cfg.activePhpMyAdminVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                            refreshModules()
                        }
                        "bootstrap" -> {
                            if (cfg.activeBootstrapVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                        }
                        "jquery" -> {
                            if (cfg.activeJqueryVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                        }
                        "vue" -> {
                            if (cfg.activeVueVersion.isBlank()) setActiveRuntime(rt.spec.groupKey, rt.spec.version)
                        }
                    }
                }.onFailure { err ->
                    if (err.message != "Cancelled") {
                        showToast("خطا در دانلود: ${err.message}")
                    }
                }
            }
        }
    }

    fun cancelRuntimeDownload(id: String) {
        ServerRuntime.runtimeManager.cancel(id)
    }

    fun deleteRuntime(id: String) {
        val spec = ServerRuntime.runtimeManager.findSpec(id) ?: return
        ServerRuntime.runtimeManager.deleteRuntime(id)
        val cfg = _uiState.value.config
        when (spec.groupKey) {
            "php" -> if (cfg.activePhpRuntimeVersion == spec.version) updateConfig({ it.copy(activePhpRuntimeVersion = "") }, restartIfNetworkChanged = false)
            "python" -> if (cfg.activePythonRuntimeVersion == spec.version) updateConfig({ it.copy(activePythonRuntimeVersion = "") }, restartIfNetworkChanged = false)
            "node" -> if (cfg.activeNodeRuntimeVersion == spec.version) updateConfig({ it.copy(activeNodeRuntimeVersion = "") }, restartIfNetworkChanged = false)
            "phpmyadmin" -> if (cfg.activePhpMyAdminVersion == spec.version) updateConfig({ it.copy(activePhpMyAdminVersion = "") }, restartIfNetworkChanged = false)
            "bootstrap" -> if (cfg.activeBootstrapVersion == spec.version) updateConfig({ it.copy(activeBootstrapVersion = "") }, restartIfNetworkChanged = false)
            "jquery" -> if (cfg.activeJqueryVersion == spec.version) updateConfig({ it.copy(activeJqueryVersion = "") }, restartIfNetworkChanged = false)
            "vue" -> if (cfg.activeVueVersion == spec.version) updateConfig({ it.copy(activeVueVersion = "") }, restartIfNetworkChanged = false)
        }
        showToast("${spec.displayName} حذف شد")
    }

    fun verifyRuntime(id: String) {
        val spec = ServerRuntime.runtimeManager.findSpec(id) ?: return
        if (spec.kind != com.DLS.Host.ir.data.RuntimeKind.PHP &&
            spec.kind != com.DLS.Host.ir.data.RuntimeKind.PYTHON &&
            spec.kind != com.DLS.Host.ir.data.RuntimeKind.NODEJS
        ) return
        if (_uiState.value.verifyingRuntimeId != null) return
        _uiState.update { it.copy(verifyingRuntimeId = id) }
        viewModelScope.launch {
            val res = ServerRuntime.wasmBridge.verifyRuntime(id)
            _uiState.update { it.copy(verifyingRuntimeId = null) }
            if (!res.isError) {
                showToast("تست واقعی موفق (${res.durationMs}ms): ${res.stdout.trim().take(50)}")
            } else {
                showToast("خطا در تست موتور: ${res.stderr.ifBlank { res.stdout }.take(80)}")
            }
        }
    }

    fun setActiveRuntime(groupKey: String, version: String) {
        when (groupKey) {
            "php" -> {
                updateConfig({ it.copy(activePhpRuntimeVersion = version) }, restartIfNetworkChanged = false)
                showToast("PHP نسخه $version فعال شد")
            }
            "python" -> {
                updateConfig({ it.copy(activePythonRuntimeVersion = version) }, restartIfNetworkChanged = false)
                showToast("Python نسخه $version فعال شد")
            }
            "node" -> {
                updateConfig({ it.copy(activeNodeRuntimeVersion = version) }, restartIfNetworkChanged = false)
                showToast("Node.js نسخه $version فعال شد")
            }
            "phpmyadmin" -> {
                updateConfig({ it.copy(activePhpMyAdminVersion = version) }, restartIfNetworkChanged = false)
                showToast("phpMyAdmin نسخه $version فعال شد")
            }
            "bootstrap", "jquery", "vue" -> {
                val spec = ServerRuntime.runtimeManager.getCatalog().firstOrNull {
                    it.groupKey == groupKey && it.version == version
                }
                if (spec != null) {
                    viewModelScope.launch(Dispatchers.IO) {
                        ServerRuntime.runtimeManager.activateWebLibToVendor(spec, webRootDir)
                        ServerRuntime.notifyFileChanged()
                        withContext(Dispatchers.Main) {
                            when (groupKey) {
                                "bootstrap" -> updateConfig({ it.copy(activeBootstrapVersion = version) }, restartIfNetworkChanged = false)
                                "jquery" -> updateConfig({ it.copy(activeJqueryVersion = version) }, restartIfNetworkChanged = false)
                                "vue" -> updateConfig({ it.copy(activeVueVersion = version) }, restartIfNetworkChanged = false)
                            }
                            refreshWebRoot()
                            refreshModules()
                            showToast("${spec.displayName} در /vendor/$groupKey/ فعال شد")
                        }
                    }
                }
            }
        }
    }

    fun clearRuntimeSandbox() {
        _uiState.update { it.copy(runtimeSandboxOutput = "", runtimeSandboxIsError = false, isRunningRuntimeSandbox = false) }
    }

    fun runRuntimeSandbox(kind: com.DLS.Host.ir.data.RuntimeKind, version: String, code: String) {
        if (_uiState.value.isRunningRuntimeSandbox) return
        _uiState.update { it.copy(isRunningRuntimeSandbox = true, runtimeSandboxOutput = "", runtimeSandboxIsError = false) }
        viewModelScope.launch {
            val res = when (kind) {
                com.DLS.Host.ir.data.RuntimeKind.PHP -> ServerRuntime.wasmBridge.runPhpCli(
                    version = version,
                    code = code,
                    scriptRelativePath = null,
                    projectRoot = webRootDir
                )
                com.DLS.Host.ir.data.RuntimeKind.NODEJS -> ServerRuntime.wasmBridge.runNodeScript(
                    version = version,
                    code = code,
                    scriptRelativePath = null,
                    projectRoot = webRootDir,
                    argv = emptyList()
                )
                else -> ServerRuntime.wasmBridge.runPythonScript(
                    version = version,
                    code = code,
                    scriptRelativePath = null,
                    projectRoot = webRootDir,
                    argv = emptyList()
                )
            }
            val text = buildString {
                if (res.stdout.isNotBlank()) append(res.stdout.trimEnd())
                if (res.stderr.isNotBlank()) {
                    if (isNotEmpty()) append("\n--- stderr ---\n")
                    append(res.stderr.trimEnd())
                }
                if (isEmpty()) append("(no output)")
                append("\n\n[exit=${res.exitCode} • ${res.durationMs}ms]")
            }
            _uiState.update {
                it.copy(
                    isRunningRuntimeSandbox = false,
                    runtimeSandboxOutput = text,
                    runtimeSandboxIsError = res.isError
                )
            }
        }
    }

    // ---- Project Templates & Clone ----

    fun createProjectFromTemplate(template: ProjectTemplate, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = ProjectTemplateFactory.createProject(webRootDir, template, name)
            withContext(Dispatchers.Main) {
                res.onSuccess { dir ->
                    ServerRuntime.notifyFileChanged()
                    refreshWebRoot()
                    showToast("پروژه ${dir.name} ساخته شد")
                }.onFailure { err ->
                    showToast("خطا در ساخت پروژه: ${err.message}")
                }
            }
        }
    }

    // ---- ZIP Project Backup & Restore ----

    fun exportProjectBackup(destUri: Uri, projectSubdir: String, includeDb: Boolean) {
        viewModelScope.launch {
            val res = ProjectBackupManager.exportProjectToZip(
                context = appContext,
                webRootDir = webRootDir,
                dbManager = dbManager,
                projectSubdir = projectSubdir,
                includeDatabaseDump = includeDb,
                destUri = destUri
            )
            res.onSuccess { info ->
                showToast("بکاپ ZIP ذخیره شد (${info.fileCount} فایل)")
            }.onFailure { err ->
                showToast("خطا در بکاپ: ${err.message}")
            }
        }
    }

    fun importProjectBackup(srcUri: Uri, targetSubdir: String, restoreDb: Boolean) {
        viewModelScope.launch {
            val res = ProjectBackupManager.importProjectFromZip(
                context = appContext,
                webRootDir = webRootDir,
                dbManager = dbManager,
                srcUri = srcUri,
                targetSubdir = targetSubdir,
                restoreDatabaseDump = restoreDb
            )
            res.onSuccess { info ->
                ServerRuntime.notifyFileChanged()
                refreshWebRoot()
                if (info.includedDatabase) refreshDatabaseTables()
                showToast("بازیابی انجام شد (${info.fileCount} فایل)")
            }.onFailure { err ->
                showToast("خطا در بازیابی: ${err.message}")
            }
        }
    }

    override fun onCleared() {
        com.DLS.Host.ir.terminal.ShellBridge.runner = null
        setupJob?.cancel()
        metricsJob?.cancel()
        moduleDownloadManager.cancelAll()
        nodeRunner.destroy()
        ServerRuntime.dbChangeListener = null
        ServerRuntime.configChangeListener = null
        // Keep the embedded HTTP server & DB alive if the user enabled background mode!
        if (!_uiState.value.config.runInBackground) {
            ServerRuntime.stopServer(appContext)
        }
        super.onCleared()
    }

    // ---- cPanel, External Hosting Deploy, Project .env/Runtime & ZIP File Tools ----

    fun refreshActiveProjectMeta() {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val projDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).let { if (it.isDirectory) it else webRootDir }
            val raw = com.DLS.Host.ir.utils.ProjectEnvManager.readRaw(projDir)
            val binding = com.DLS.Host.ir.utils.ProjectRuntimeConfig.read(projDir)
            val htFile = File(projDir, ".htaccess")
            val htRaw = if (htFile.isFile) runCatching { htFile.readText(Charsets.UTF_8) }.getOrDefault("") else ""
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        activeProjectEnvRaw = raw,
                        activeProjectBinding = binding,
                        activeProjectHtaccessRaw = htRaw
                    )
                }
            }
        }
    }

    fun saveActiveProjectEnv(raw: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val projDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).apply { mkdirs() }
            com.DLS.Host.ir.utils.ProjectEnvManager.writeRaw(projDir, raw)
            ServerRuntime.notifyFileChanged()
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(activeProjectEnvRaw = raw) }
                refreshWebRoot()
                showToast("فایل .env ذخیره شد")
            }
        }
    }

    fun saveActiveProjectRuntime(binding: com.DLS.Host.ir.utils.ProjectRuntimeConfig.Binding) {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val projDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).apply { mkdirs() }
            com.DLS.Host.ir.utils.ProjectRuntimeConfig.write(projDir, binding)
            ServerRuntime.notifyFileChanged()
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(activeProjectBinding = binding) }
                refreshWebRoot()
                showToast("نسخه اختصاصی پروژه ذخیره شد")
            }
        }
    }

    fun clearRequestInspector() {
        com.DLS.Host.ir.utils.RequestInspectorBuffer.clear()
        showToast("لیست درخواست‌ها پاک شد")
    }

    fun backupSqlToBackupsFolder() {
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                val backupsDir = File(webRootDir, "backups").apply { mkdirs() }
                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())
                val dbName = dbManager.getActiveDbName().replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val outFile = File(backupsDir, "db_${dbName}_$stamp.sql")
                val sql = dbManager.exportSqlDump()
                outFile.writeText(sql, Charsets.UTF_8)
                outFile.name to sql.length
            }
            withContext(Dispatchers.Main) {
                res.onSuccess { (name, size) ->
                    ServerRuntime.notifyFileChanged()
                    refreshWebRoot()
                    showToast("بکاپ SQL در backups/$name ذخیره شد ($size بایت)")
                }.onFailure { err ->
                    showToast("خطا در بکاپ SQL: ${err.message}")
                }
            }
        }
    }

    fun compressItemToZip(relativePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val root = webRootDir.canonicalFile
            val clean = relativePath.trim().trimStart('/')
            val target = if (clean.isEmpty()) root else File(root, clean).canonicalFile
            if (!target.exists() || (!target.path.startsWith(root.path + File.separator) && target != root)) {
                withContext(Dispatchers.Main) { showToast("فایل یا پوشه معتبر نیست") }
                return@launch
            }
            val destParent = if (target == root) File(root, "backups").apply { mkdirs() } else (target.parentFile ?: root)
            val zipName = if (target == root) {
                "public_html_${java.text.SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(java.util.Date())}.zip"
            } else {
                "${target.name}.zip"
            }
            val destZip = File(destParent, zipName)
            val res = com.DLS.Host.ir.utils.ZipUtils.compressToZip(target, destZip)
            withContext(Dispatchers.Main) {
                res.onSuccess { count ->
                    ServerRuntime.notifyFileChanged()
                    refreshWebRoot()
                    showToast("فایل $zipName ساخته شد ($count فایل)")
                }.onFailure { err ->
                    showToast("خطا در فشرده‌سازی ZIP: ${err.message}")
                }
            }
        }
    }

    fun extractZipFile(relativePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val root = webRootDir.canonicalFile
            val zipFile = File(root, relativePath.trim().trimStart('/')).canonicalFile
            if (!zipFile.isFile || !zipFile.path.startsWith(root.path + File.separator)) {
                withContext(Dispatchers.Main) { showToast("فایل ZIP معتبر نیست") }
                return@launch
            }
            val destDir = zipFile.parentFile ?: root
            val res = com.DLS.Host.ir.utils.ZipUtils.extractZip(zipFile, destDir)
            withContext(Dispatchers.Main) {
                res.onSuccess { count ->
                    ServerRuntime.notifyFileChanged()
                    refreshWebRoot()
                    showToast("فایل ZIP استخراج شد ($count فایل)")
                }.onFailure { err ->
                    showToast("خطا در استخراج ZIP: ${err.message}")
                }
            }
        }
    }

    fun testExternalCpanelConnection(rawUrl: String, user: String, token: String) {
        updateConfig({ it.copy(extCpanelUrl = rawUrl.trim(), extCpanelUser = user.trim(), extCpanelToken = token.trim()) }, false)
        _uiState.update { it.copy(isExtCpanelBusy = true, extCpanelStatusMessage = "", extCpanelIsError = false) }
        viewModelScope.launch {
            val res = com.DLS.Host.ir.server.CpanelUapiClient.testConnection(rawUrl, user, token)
            res.onSuccess { info ->
                val quotaText = if (info.quotaLimitMb > 0) "${info.quotaUsedMb} / ${info.quotaLimitMb} MB" else "${info.quotaUsedMb} MB used"
                val domainsText = listOfNotNull(info.mainDomain.takeIf { it.isNotBlank() }).plus(info.addonDomains).plus(info.subdomains).joinToString(", ")
                _uiState.update {
                    it.copy(
                        isExtCpanelBusy = false,
                        extCpanelIsError = false,
                        extCpanelStatusMessage = "متصل شد به ${info.baseUrl}\nدامنه‌ها: ${domainsText.ifBlank { "-" }}\nفضای هاست: $quotaText"
                    )
                }
                showToast("اتصال به هاست سی‌پنل برقرار شد")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExtCpanelBusy = false,
                        extCpanelIsError = true,
                        extCpanelStatusMessage = "خطای اتصال: ${err.message}"
                    )
                }
                showToast("خطا در اتصال به سی‌پنل")
            }
        }
    }

    fun deployActiveProjectToExternalCpanel(rawUrl: String, user: String, token: String, remoteDir: String, extract: Boolean) {
        updateConfig({ it.copy(extCpanelUrl = rawUrl.trim(), extCpanelUser = user.trim(), extCpanelToken = token.trim()) }, false)
        _uiState.update { it.copy(isExtCpanelBusy = true, extCpanelStatusMessage = "", extCpanelIsError = false) }
        viewModelScope.launch {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val sourceDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).let { if (it.isDirectory) it else webRootDir }
            val tempZip = File(appContext.cacheDir, "dls_deploy_${System.currentTimeMillis()}.zip")
            val zipRes = withContext(Dispatchers.IO) { com.DLS.Host.ir.utils.ZipUtils.compressToZip(sourceDir, tempZip) }
            if (zipRes.isFailure) {
                _uiState.update {
                    it.copy(isExtCpanelBusy = false, extCpanelIsError = true, extCpanelStatusMessage = "خطا در ساخت ZIP: ${zipRes.exceptionOrNull()?.message}")
                }
                return@launch
            }
            val deployRes = com.DLS.Host.ir.server.CpanelUapiClient.deployZipToPublicHtml(
                rawBaseUrl = rawUrl,
                username = user,
                apiToken = token,
                zipFile = tempZip,
                remoteDir = remoteDir,
                extractAfterUpload = extract
            )
            runCatching { tempZip.delete() }
            deployRes.onSuccess { out ->
                _uiState.update {
                    it.copy(isExtCpanelBusy = false, extCpanelIsError = false, extCpanelStatusMessage = out.message)
                }
                showToast("پروژه روی هاست سی‌پنل منتشر شد")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isExtCpanelBusy = false, extCpanelIsError = true, extCpanelStatusMessage = "خطا در نصب روی هاست: ${err.message}")
                }
                showToast("خطا در آپلود به سی‌پنل")
            }
        }
    }

    // ---- Pro Tools (.htaccess, Reverse Proxy, Benchmark, Security/SEO) ----

    fun saveActiveProjectHtaccess(content: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val projDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).apply { mkdirs() }
            File(projDir, ".htaccess").writeText(content, Charsets.UTF_8)
            ServerRuntime.notifyFileChanged()
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(activeProjectHtaccessRaw = content) }
                refreshWebRoot()
                showToast("فایل .htaccess ذخیره و اعمال شد")
            }
        }
    }

    fun addProxyRule(pathPrefix: String, targetUrl: String, stripPrefix: Boolean) {
        val normPrefix = "/" + pathPrefix.trim().trim('/')
        val rule = com.DLS.Host.ir.data.ProxyRule(
            id = java.util.UUID.randomUUID().toString(),
            pathPrefix = normPrefix,
            targetBaseUrl = targetUrl.trim().trimEnd('/'),
            stripPrefix = stripPrefix,
            enabled = true
        )
        ServerRuntime.saveProxyRules(_uiState.value.proxyRules + rule)
        showToast("قانون Reverse Proxy اضافه شد")
    }

    fun toggleProxyRule(id: String) {
        ServerRuntime.saveProxyRules(_uiState.value.proxyRules.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
    }

    fun deleteProxyRule(id: String) {
        ServerRuntime.saveProxyRules(_uiState.value.proxyRules.filterNot { it.id == id })
        showToast("قانون Proxy حذف شد")
    }

    fun runHttpBenchmark(url: String, totalRequests: Int, concurrency: Int) {
        if (_uiState.value.isBenchmarkRunning) return
        _uiState.update { it.copy(isBenchmarkRunning = true, benchmarkReport = null) }
        viewModelScope.launch {
            val res = com.DLS.Host.ir.utils.DevToolsAnalyzer.runHttpBenchmark(url, totalRequests, concurrency)
            res.onSuccess { rep ->
                _uiState.update { it.copy(isBenchmarkRunning = false, benchmarkReport = rep) }
                showToast("بنچمارک انجام شد (${String.format(Locale.US, "%.1f", rep.requestsPerSec)} req/s)")
            }.onFailure { err ->
                _uiState.update { it.copy(isBenchmarkRunning = false) }
                showToast("خطای بنچمارک: ${err.message}")
            }
        }
    }

    fun runProjectSecuritySeoAudit() {
        if (_uiState.value.isAuditRunning) return
        _uiState.update { it.copy(isAuditRunning = true) }
        viewModelScope.launch {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val projDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).let { if (it.isDirectory) it else webRootDir }
            val report = com.DLS.Host.ir.utils.DevToolsAnalyzer.auditProject(projDir, _uiState.value.config.blockSensitiveFiles)
            _uiState.update { it.copy(isAuditRunning = false, auditReport = report) }
            showToast("اسکن پروژه کامل شد — امتیاز ${report.score}/100")
        }
    }

    fun generateProjectSeoFile(kind: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val sub = _uiState.value.config.activeProjectSubdir.trim().trim('/')
            val projDir = if (sub.isEmpty()) webRootDir else File(webRootDir, sub).apply { mkdirs() }
            val baseUrl = if (_uiState.value.tunnelState.status == com.DLS.Host.ir.data.TunnelStatus.CONNECTED &&
                _uiState.value.tunnelState.publicUrl.isNotBlank()
            ) {
                _uiState.value.tunnelState.publicUrl
            } else {
                _uiState.value.localUrl
            }
            val created = when (kind) {
                "robots" -> com.DLS.Host.ir.utils.DevToolsAnalyzer.generateRobotsTxt(projDir, baseUrl)
                "sitemap" -> com.DLS.Host.ir.utils.DevToolsAnalyzer.generateSitemapXml(projDir, baseUrl)
                else -> com.DLS.Host.ir.utils.DevToolsAnalyzer.generateCustom404Html(projDir)
            }
            ServerRuntime.notifyFileChanged()
            withContext(Dispatchers.Main) {
                refreshWebRoot()
                showToast("فایل ${created.name} ساخته شد")
            }
        }
    }

    // ---- Hosting Extras (SMTP, Firewall, Uptime, GitHub Clone, DB CSV/JSON Export) ----

    fun sendSmtpTestEmail() {
        viewModelScope.launch {
            val res = com.DLS.Host.ir.server.LocalSmtpServer.sendSelfTestEmail()
            res.onSuccess { showToast("ایمیل تستی از طریق SMTP ارسال و دریافت شد") }
                .onFailure { showToast("خطای SMTP: ${it.message}") }
        }
    }

    fun clearCapturedEmails() {
        com.DLS.Host.ir.server.LocalSmtpServer.clearEmails()
        showToast("صندوق ایمیل پاک شد")
    }

    fun resetFirewallStats() {
        com.DLS.Host.ir.server.ServerFirewall.resetStats()
        showToast("آمار فایروال صفر شد")
    }

    fun pingUptimeUrl(url: String) {
        viewModelScope.launch {
            val res = com.DLS.Host.ir.utils.UptimeMonitorEngine.pingOnce(url)
            showToast(if (res.ok) "آنلاین • HTTP ${res.statusCode} (${res.latencyMs}ms)" else "خطا: ${res.note}")
        }
    }

    fun clearUptimeHistory() {
        com.DLS.Host.ir.utils.UptimeMonitorEngine.clear()
    }

    fun cloneGitHubRepo(rawUrl: String, branch: String) {
        if (_uiState.value.isGitHubBusy) return
        _uiState.update { it.copy(isGitHubBusy = true) }
        viewModelScope.launch {
            val res = com.DLS.Host.ir.utils.GitHubRepoFetcher.cloneOrPull(rawUrl, branch, webRootDir, appContext.cacheDir)
            _uiState.update { it.copy(isGitHubBusy = false) }
            res.onSuccess { (repo, count) ->
                ServerRuntime.notifyFileChanged()
                refreshWebRoot()
                showToast("مخزن $repo دریافت شد ($count فایل)")
            }.onFailure { err ->
                showToast("خطای GitHub: ${err.message}")
            }
        }
    }

    fun exportDbTableCsv(tableName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                val backupsDir = File(webRootDir, "backups").apply { mkdirs() }
                val safe = tableName.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val outFile = File(backupsDir, "${safe}.csv")
                val csv = dbManager.exportCsv(tableName)
                outFile.writeText(csv, Charsets.UTF_8)
                outFile.name
            }
            withContext(Dispatchers.Main) {
                res.onSuccess { name ->
                    ServerRuntime.notifyFileChanged()
                    refreshWebRoot()
                    showToast("فایل backups/$name ذخیره شد")
                }.onFailure { showToast("خطای CSV: ${it.message}") }
            }
        }
    }

    fun exportDbAllJson() {
        viewModelScope.launch(Dispatchers.IO) {
            val res = runCatching {
                val backupsDir = File(webRootDir, "backups").apply { mkdirs() }
                val safeDb = dbManager.getActiveDbName().replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val outFile = File(backupsDir, "${safeDb}.json")
                val json = dbManager.exportJson()
                outFile.writeText(json, Charsets.UTF_8)
                outFile.name
            }
            withContext(Dispatchers.Main) {
                res.onSuccess { name ->
                    ServerRuntime.notifyFileChanged()
                    refreshWebRoot()
                    showToast("فایل backups/$name ذخیره شد")
                }.onFailure { showToast("خطای JSON: ${it.message}") }
            }
        }
    }
}

private const val MAX_EDITABLE_BYTES = 4L * 1024 * 1024
