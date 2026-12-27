package com.DLS.Host.ir.server

import android.content.Context
import android.os.SystemClock
import com.DLS.Host.ir.data.CronJob
import com.DLS.Host.ir.data.CronTargetType
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.LogEntry
import com.DLS.Host.ir.data.LogLevel
import com.DLS.Host.ir.data.PublicTunnelState
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.ServerPreferences
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.data.StarterProjectSeeder
import com.DLS.Host.ir.data.VirtualHost
import com.DLS.Host.ir.remote.RemoteControl
import com.DLS.Host.ir.widget.DlsHostWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Process-scoped holder for the embedded HTTP server, SQLite manager, virtual hosts,
 * live-reload revision counter, and local cron job scheduler so that
 * LocalServerForegroundService, DlsHostWidgetProvider, and MainViewModel share
 * the exact same live socket, logs, uptime, and database state.
 */
object ServerRuntime {
    @Volatile
    private var initialized = false

    private var appContext: Context? = null
    private val runtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var cronLoopJob: Job? = null
    private var nodeRunner: NodeJsLiteRunner? = null
    private val cronLastRunEpochMs = ConcurrentHashMap<String, Long>()
    private val systemLogId = AtomicLong(900_000L)

    lateinit var prefs: ServerPreferences
        private set
    lateinit var dbManager: LocalDatabaseManager
        private set
    lateinit var webRootDir: File
        private set
    lateinit var runtimeManager: com.DLS.Host.ir.data.RealRuntimeManager
        private set
    lateinit var wasmBridge: WasmRuntimeBridge
        private set
    lateinit var httpServer: EmbeddedHttpServer
        private set

    private val _serverState = MutableStateFlow(ServerState.STOPPED)
    val serverState: StateFlow<ServerState> = _serverState.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val _fileRevision = MutableStateFlow(1L)
    val fileRevision: StateFlow<Long> = _fileRevision.asStateFlow()

    private val _virtualHosts = MutableStateFlow<List<VirtualHost>>(emptyList())
    val virtualHosts: StateFlow<List<VirtualHost>> = _virtualHosts.asStateFlow()

    private val _cronJobs = MutableStateFlow<List<CronJob>>(emptyList())
    val cronJobs: StateFlow<List<CronJob>> = _cronJobs.asStateFlow()

    private val _proxyRules = MutableStateFlow<List<com.DLS.Host.ir.data.ProxyRule>>(emptyList())
    val proxyRules: StateFlow<List<com.DLS.Host.ir.data.ProxyRule>> = _proxyRules.asStateFlow()

    val tunnelManager: PublicTunnelManager = PublicTunnelManager { method, path, status, note ->
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _logs.update { current ->
            val entry = LogEntry(
                id = systemLogId.getAndIncrement(),
                timestamp = ts,
                method = method,
                path = path,
                statusCode = status,
                clientIp = "tunnel",
                durationMs = 0L,
                bytesSent = 0L,
                level = when {
                    status in 200..299 -> LogLevel.SUCCESS
                    status >= 400 -> LogLevel.ERROR
                    else -> LogLevel.SYSTEM
                },
                note = note
            )
            (listOf(entry) + current).take(250)
        }
    }
    val tunnelState: StateFlow<PublicTunnelState> = tunnelManager.state

    @Volatile
    var serverStartedAtMs: Long = 0L
        private set

    @Volatile
    var dbChangeListener: (() -> Unit)? = null

    @Volatile
    var configChangeListener: ((ServerConfig) -> Unit)? = null

    @Synchronized
    fun ensureInitialized(context: Context) {
        if (initialized) return
        val appCtx = context.applicationContext
        appContext = appCtx
        prefs = ServerPreferences(appCtx)
        StarterProjectSeeder.seedIfEmpty(appCtx)
        StarterProjectSeeder.ensurePythonDemo(appCtx)
        webRootDir = StarterProjectSeeder.getWebRoot(appCtx)
        dbManager = LocalDatabaseManager(appCtx)
        runtimeManager = com.DLS.Host.ir.data.RealRuntimeManager(appCtx)
        wasmBridge = WasmRuntimeBridge(appCtx, runtimeManager, webRootDir)
        val pmaPkgManager = com.DLS.Host.ir.data.PhpMyAdminPackageManager(appCtx)
        _virtualHosts.value = prefs.loadVirtualHosts()
        _cronJobs.value = prefs.loadCronJobs()
        _proxyRules.value = prefs.loadProxyRules()
        tunnelManager.setInitialPrefs(
            subdomain = prefs.loadTunnelSubdomain(),
            host = prefs.loadTunnelHost(),
            vhostDomain = prefs.loadTunnelVhost()
        )
        val cpanelHandler = CpanelWebHandler(
            appContext = appCtx,
            baseWebRoot = webRootDir,
            dbManager = dbManager,
            runtimeManager = runtimeManager,
            getVirtualHosts = { _virtualHosts.value },
            saveVirtualHosts = { list -> saveVirtualHosts(list) },
            getLogs = { _logs.value },
            getStats = { httpServer.totalRequests to httpServer.totalBytesSent },
            getPublicUrl = {
                if (tunnelState.value.status == com.DLS.Host.ir.data.TunnelStatus.CONNECTED) {
                    tunnelState.value.publicUrl
                } else ""
            },
            onUpdateConfig = { transform ->
                val updated = transform(prefs.loadConfig())
                prefs.saveConfig(updated)
                httpServer.updateConfig(updated)
                configChangeListener?.invoke(updated)
                notifyWidget(appCtx)
            },
            onFileChanged = { notifyFileChanged() }
        )
        httpServer = EmbeddedHttpServer(
            baseWebRoot = webRootDir,
            dbManager = dbManager,
            onLog = { entry ->
                _logs.update { current -> (listOf(entry) + current).take(250) }
            },
            onDatabaseChanged = {
                dbChangeListener?.invoke()
            },
            getVirtualHosts = { _virtualHosts.value },
            getFileRevision = { _fileRevision.value },
            getPmaPackageInfo = {
                val activePmaVer = prefs.loadConfig().activePhpMyAdminVersion.ifBlank { com.DLS.Host.ir.data.PhpMyAdminPackageManager.VERSION }
                val spec = runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PHPMYADMIN, activePmaVer)
                val pmaState = spec?.let { runtimeManager.inspectDiskState(it) }
                if (pmaState != null && (pmaState.status == com.DLS.Host.ir.data.RuntimeStatus.INSTALLED || pmaState.status == com.DLS.Host.ir.data.RuntimeStatus.TESTED_OK)) {
                    val mb = String.format(Locale.US, "%.1f MB", pmaState.diskSizeBytes / (1024.0 * 1024.0))
                    true to "v$activePmaVer • ${pmaState.installedFilesCount} files ($mb)"
                } else {
                    val info = pmaPkgManager.checkInstalled()
                    if (info.state == com.DLS.Host.ir.data.PackageDownloadState.INSTALLED) {
                        val mb = String.format(Locale.US, "%.1f MB", info.diskSizeBytes / (1024.0 * 1024.0))
                        true to "v${info.version} • ${info.extractedFilesCount} files ($mb)"
                    } else {
                        false to "Not installed"
                    }
                }
            },
            readPmaConfigPhp = {
                val activePmaVer = prefs.loadConfig().activePhpMyAdminVersion.ifBlank { com.DLS.Host.ir.data.PhpMyAdminPackageManager.VERSION }
                val spec = runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PHPMYADMIN, activePmaVer)
                val cfgFile = spec?.let { File(runtimeManager.getRuntimeDir(it), "config.inc.php") }
                if (cfgFile != null && cfgFile.isFile) runCatching { cfgFile.readText(Charsets.UTF_8) }.getOrDefault("")
                else pmaPkgManager.readConfigPhp()
            },
            wasmBridge = wasmBridge,
            getActivePhpVersion = { prefs.loadConfig().activePhpRuntimeVersion },
            isPhpRuntimeInstalled = { ver ->
                ver.isNotBlank() && runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PHP, ver)
                    ?.let { runtimeManager.readManifest(it) != null } == true
            },
            cpanelHandler = cpanelHandler,
            getProxyRules = { _proxyRules.value }
        )
        initialized = true
        ensureCronLoopRunning()
        RemoteControl.init(appCtx) {
            tunnelManager.stop()
            android.os.Handler(android.os.Looper.getMainLooper()).post { com.DLS.Host.ir.terminal.TermuxShell.kill() }
            if (serverState.value == com.DLS.Host.ir.data.ServerState.RUNNING) stopServer(appCtx)
        }
        // پیام مدیر وقتی برنامه بسته است هم با این کار پس‌زمینه بررسی می‌شود (فاصله حداقل ۱۵ دقیقه، محدودیت خود اندروید)
        com.DLS.Host.ir.remote.MessagesCheckWorker.schedule(appCtx)
    }

    fun saveProxyRules(list: List<com.DLS.Host.ir.data.ProxyRule>) {
        _proxyRules.value = list
        if (initialized) prefs.saveProxyRules(list)
    }

    fun notifyFileChanged() {
        _fileRevision.update { it + 1L }
    }

    fun saveVirtualHosts(list: List<VirtualHost>) {
        _virtualHosts.value = list
        if (initialized) prefs.saveVirtualHosts(list)
    }

    fun saveCronJobs(list: List<CronJob>) {
        _cronJobs.value = list
        if (initialized) prefs.saveCronJobs(list)
        ensureCronLoopRunning()
    }

    fun startServer(context: Context, config: ServerConfig): Result<Unit> {
        if (RemoteControl.isLocked) {
            return Result.failure(IllegalStateException("برنامه توسط مدیر قفل شده است"))
        }
        ensureInitialized(context)
        _serverState.value = ServerState.STARTING
        _errorMessage.value = null
        val res = httpServer.start(config)
        if (res.isSuccess) {
            serverStartedAtMs = SystemClock.elapsedRealtime()
            _serverState.value = ServerState.RUNNING
            if (config.smtpCatcherEnabled) {
                LocalSmtpServer.start(config.smtpCatcherPort)
            } else {
                LocalSmtpServer.stop()
            }
            if (config.runInBackground) {
                LocalServerForegroundService.start(context, config)
            } else {
                LocalServerForegroundService.stop(context)
            }
        } else {
            serverStartedAtMs = 0L
            _serverState.value = ServerState.ERROR
            _errorMessage.value = res.exceptionOrNull()?.message ?: "خطا در شروع سرور"
            LocalServerForegroundService.stop(context)
        }
        notifyWidget(context)
        ensureCronLoopRunning()
        return res
    }

    fun startSocketOnly(config: ServerConfig): Result<Unit> {
        if (RemoteControl.isLocked) {
            return Result.failure(IllegalStateException("برنامه توسط مدیر قفل شده است"))
        }
        _serverState.value = ServerState.STARTING
        val res = httpServer.start(config)
        if (res.isSuccess) {
            serverStartedAtMs = SystemClock.elapsedRealtime()
            _serverState.value = ServerState.RUNNING
            _errorMessage.value = null
        } else {
            serverStartedAtMs = 0L
            _serverState.value = ServerState.ERROR
            _errorMessage.value = res.exceptionOrNull()?.message
        }
        appContext?.let { notifyWidget(it) }
        ensureCronLoopRunning()
        return res
    }

    fun stopServer(context: Context) {
        ensureInitialized(context)
        tunnelManager.stop()
        LocalSmtpServer.stop()
        httpServer.stop()
        serverStartedAtMs = 0L
        _serverState.value = ServerState.STOPPED
        _errorMessage.value = null
        LocalServerForegroundService.stop(context)
        notifyWidget(context)
    }

    fun updateConfig(context: Context, config: ServerConfig) {
        ensureInitialized(context)
        httpServer.updateConfig(config)
        if (_serverState.value == ServerState.RUNNING) {
            if (config.smtpCatcherEnabled) LocalSmtpServer.start(config.smtpCatcherPort) else LocalSmtpServer.stop()
            if (config.runInBackground) {
                LocalServerForegroundService.start(context, config)
            } else {
                LocalServerForegroundService.stop(context)
            }
        }
        notifyWidget(context)
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun runCronJobNow(context: Context, jobId: String) {
        ensureInitialized(context)
        val job = _cronJobs.value.firstOrNull { it.id == jobId } ?: return
        runtimeScope.launch {
            executeCronJob(job)
        }
    }

    private fun ensureCronLoopRunning() {
        if (cronLoopJob?.isActive == true) return
        cronLoopJob = runtimeScope.launch {
            while (isActive) {
                delay(5_000L)
                if (RemoteControl.isLocked) continue
                val now = System.currentTimeMillis()
                val jobs = _cronJobs.value
                for (job in jobs) {
                    if (!job.enabled) continue
                    val intervalMs = job.intervalSeconds.coerceAtLeast(10L) * 1000L
                    val last = cronLastRunEpochMs[job.id] ?: 0L
                    if (last == 0L) {
                        cronLastRunEpochMs[job.id] = now
                    } else if (now - last >= intervalMs) {
                        executeCronJob(job)
                    }
                }
            }
        }
    }

    private suspend fun executeCronJob(job: CronJob) {
        val ctx = appContext ?: return
        val startMs = System.currentTimeMillis()
        cronLastRunEpochMs[job.id] = startMs
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(startMs))

        var status = "OK"
        val output = try {
            when (job.targetType) {
                CronTargetType.PHP -> {
                    val file = resolveSafeWebFile(job.targetPath)
                        ?: throw IllegalArgumentException("File not found: ${job.targetPath}")
                    val realPhpVer = prefs.loadConfig().activePhpRuntimeVersion
                    val useReal = realPhpVer.isNotBlank() &&
                        runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PHP, realPhpVer)
                            ?.let { runtimeManager.readManifest(it) != null } == true
                    if (useReal) {
                        val realRes = wasmBridge.runPhpCli(
                            version = realPhpVer,
                            code = "",
                            scriptRelativePath = job.targetPath.trimStart('/'),
                            projectRoot = webRootDir
                        )
                        if (realRes.isError) status = "ERROR"
                        (realRes.stderr.takeIf { realRes.isError && it.isNotBlank() } ?: realRes.stdout)
                            .trim().ifBlank { "Exit ${realRes.exitCode}" }.take(240)
                    } else {
                        throw IllegalStateException("PHP نصب نشده است (Real Runtimes)")
                    }
                }
                CronTargetType.PYTHON -> {
                    val file = resolveSafeWebFile(job.targetPath)
                        ?: throw IllegalArgumentException("File not found: ${job.targetPath}")
                    val realPyVer = prefs.loadConfig().activePythonRuntimeVersion
                    val useReal = realPyVer.isNotBlank() &&
                        runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PYTHON, realPyVer)
                            ?.let { runtimeManager.readManifest(it) != null } == true
                    if (useReal) {
                        val realRes = wasmBridge.runPythonScript(
                            version = realPyVer,
                            code = "",
                            scriptRelativePath = job.targetPath.trimStart('/'),
                            projectRoot = webRootDir,
                            argv = listOf(file.name)
                        )
                        if (realRes.isError) status = "ERROR"
                        val text = if (realRes.isError) realRes.stderr.ifBlank { realRes.stdout } else realRes.stdout
                        text.trim().ifBlank { "Done" }.take(240)
                    } else {
                        throw IllegalStateException("Python نصب نشده است (Real Runtimes)")
                    }
                }
                CronTargetType.NODE -> {
                    val file = resolveSafeWebFile(job.targetPath)
                        ?: throw IllegalArgumentException("File not found: ${job.targetPath}")
                    val runner = nodeRunner ?: NodeJsLiteRunner(ctx, webRootDir).also { nodeRunner = it }
                    val relDir = file.parentFile?.canonicalFile
                        ?.relativeToOrNull(webRootDir.canonicalFile)?.path ?: ""
                    val res = runner.execute(
                        code = file.readText(Charsets.UTF_8),
                        cwdRelative = relDir,
                        scriptName = file.name
                    )
                    if (res.isError) status = "ERROR"
                    val text = if (res.isError) res.stderr.ifBlank { res.stdout } else res.stdout
                    text.trim().ifBlank { "Done" }.take(240)
                }
                CronTargetType.DB_BACKUP -> {
                    val backupsDir = File(webRootDir, "backups").apply { mkdirs() }
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(startMs))
                    val dbName = dbManager.getActiveDbName().replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    val outFile = File(backupsDir, "db_${dbName}_$stamp.sql")
                    val sql = dbManager.exportSqlDump()
                    outFile.writeText(sql, Charsets.UTF_8)
                    notifyFileChanged()
                    "Saved backups/${outFile.name} (${sql.length} B)"
                }
            }
        } catch (e: Exception) {
            status = "ERROR"
            (e.message ?: "Execution failed").take(240)
        }

        val elapsed = System.currentTimeMillis() - startMs
        val updatedList = _cronJobs.value.map {
            if (it.id == job.id) {
                it.copy(lastRunAt = timestamp, lastStatus = status, lastOutput = output)
            } else it
        }
        _cronJobs.value = updatedList
        if (initialized) prefs.saveCronJobs(updatedList)

        _logs.update { current ->
            val entry = LogEntry(
                id = systemLogId.getAndIncrement(),
                timestamp = timestamp,
                method = "CRON",
                path = job.name,
                statusCode = if (status == "OK") 200 else 500,
                clientIp = "scheduler",
                durationMs = elapsed,
                bytesSent = output.length.toLong(),
                level = if (status == "OK") LogLevel.SYSTEM else LogLevel.ERROR,
                note = output
            )
            (listOf(entry) + current).take(250)
        }
    }

    private fun resolveSafeWebFile(relative: String): File? {
        val clean = relative.trim().trimStart('/')
        if (clean.isEmpty()) return null
        val target = File(webRootDir, clean).canonicalFile
        val root = webRootDir.canonicalFile
        return if (target.startsWith(root) && target.isFile) target else null
    }

    private fun notifyWidget(context: Context) {
        runCatching { DlsHostWidgetProvider.updateAll(context.applicationContext) }
    }
}
