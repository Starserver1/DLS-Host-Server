package com.DLS.Host.ir.server

import android.os.SystemClock
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.LogEntry
import com.DLS.Host.ir.data.LogLevel
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.VirtualHost
import com.DLS.Host.ir.remote.RemoteParsing
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class EmbeddedHttpServer(
    private val baseWebRoot: File,
    private val dbManager: LocalDatabaseManager,
    private val onLog: (LogEntry) -> Unit,
    private val onDatabaseChanged: () -> Unit = {},
    private val getVirtualHosts: () -> List<VirtualHost> = { emptyList() },
    private val getFileRevision: () -> Long = { 0L },
    private val getPmaPackageInfo: () -> Pair<Boolean, String> = { false to "Not installed" },
    private val readPmaConfigPhp: () -> String = { "" },
    private val wasmBridge: WasmRuntimeBridge? = null,
    private val getActivePhpVersion: () -> String = { "" },
    private val isPhpRuntimeInstalled: (String) -> Boolean = { false },
    private val cpanelHandler: CpanelWebHandler? = null,
    private val getProxyRules: () -> List<com.DLS.Host.ir.data.ProxyRule> = { emptyList() }
) {
    private val isRunningFlag = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var workerPool: ExecutorService? = null
    private var activeConfig: ServerConfig = ServerConfig()
    private val pmaHandler = PhpMyAdminWebHandler(
        dbManager = dbManager,
        onDatabaseChanged = onDatabaseChanged,
        getPackageInfo = getPmaPackageInfo,
        readConfigPhp = readPmaConfigPhp
    )

    private val logIdCounter = AtomicLong(1)
    private val totalRequestsCounter = AtomicLong(0)
    private val recentWindowCounter = AtomicLong(0)
    private val totalBytesSentCounter = AtomicLong(0)

    val isRunning: Boolean
        get() = isRunningFlag.get()

    val totalRequests: Long
        get() = totalRequestsCounter.get()

    val totalBytesSent: Long
        get() = totalBytesSentCounter.get()

    fun consumeRequestsPerSecond(): Long = recentWindowCounter.getAndSet(0)

    fun start(config: ServerConfig): Result<Unit> {
        if (isRunningFlag.get()) {
            stop()
        }
        activeConfig = config
        return try {
            val host = if (config.bindLan) "0.0.0.0" else "127.0.0.1"
            val socket = ServerSocket()
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(InetAddress.getByName(host), config.port), 64)
            serverSocket = socket
            workerPool = Executors.newFixedThreadPool(10)
            isRunningFlag.set(true)

            acceptThread = Thread({
                while (isRunningFlag.get()) {
                    try {
                        val client = socket.accept()
                        workerPool?.execute { handleClient(client) }
                    } catch (_: Exception) {
                        if (!isRunningFlag.get()) break
                    }
                }
            }, "LocalHttpAccept-${config.port}").apply {
                isDaemon = true
                start()
            }

            emitSystemLog(
                "START",
                "$host:${config.port}",
                200,
                "سرور HTTP روی پورت ${config.port} راه‌اندازی شد"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            isRunningFlag.set(false)
            runCatching { serverSocket?.close() }
            serverSocket = null
            emitSystemLog(
                "ERROR",
                ":${config.port}",
                500,
                "خطا در راه‌اندازی سرور: ${e.message ?: "پورت در دسترس نیست"}"
            )
            Result.failure(e)
        }
    }

    fun updateConfig(config: ServerConfig) {
        activeConfig = config
    }

    fun stop() {
        if (!isRunningFlag.getAndSet(false) && serverSocket == null) return
        runCatching { serverSocket?.close() }
        serverSocket = null
        workerPool?.shutdownNow()
        workerPool = null
        acceptThread?.interrupt()
        acceptThread = null
        emitSystemLog("STOP", ":${activeConfig.port}", 200, "سرور متوقف شد")
    }

    private fun getEffectiveDocRoot(): File {
        val sub = activeConfig.activeProjectSubdir.trim().trim('/')
        if (sub.isEmpty()) return baseWebRoot.canonicalFile
        val candidate = File(baseWebRoot, sub).canonicalFile
        return if (candidate.startsWith(baseWebRoot.canonicalFile) && candidate.isDirectory) {
            candidate
        } else {
            baseWebRoot.canonicalFile
        }
    }

    private fun handleClient(socket: Socket) {
        val startMs = SystemClock.elapsedRealtime()
        val clientIp = socket.inetAddress?.hostAddress ?: "127.0.0.1"
        var method = "GET"
        var rawTarget = "/"
        var statusCode = 500
        var bytesSent = 0L
        var capturedQuery = ""
        var capturedHeaders: Map<String, String> = emptyMap()
        var capturedBody = ""
        var capturedPath = "/"
        var skipInspector = false
        var acceptsGzip = false

        socket.use { client ->
            try {
                client.soTimeout = 10_000
                val input = BufferedInputStream(client.getInputStream())
                val output = BufferedOutputStream(client.getOutputStream())

                val requestLine = readLineAscii(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                method = parts[0].uppercase(Locale.US)
                rawTarget = parts[1]

                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = readLineAscii(input) ?: break
                    if (line.isEmpty()) break
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase(Locale.US)] =
                            line.substring(colon + 1).trim()
                    }
                }

                // HTTPS از طریق پراکسی پشتیبانی نمی‌شود
                if (method == "CONNECT") {
                    statusCode = 501
                    writeResponse(output, 501, "Not Implemented", "text/plain; charset=utf-8", ByteArray(0), false, allowCors = false)
                    return
                }

                // حالت پراکسی: دامنه دلخواه در مرورگر با پراکسی روی IP:port همین گوشی
                var viaProxy = false
                RemoteParsing.splitProxyTarget(rawTarget)?.let { (authority, path) ->
                    viaProxy = true
                    headers["host"] = authority
                    rawTarget = path
                }

                val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 2_000_000) ?: 0
                val bodyBytes = if (contentLength > 0) readExact(input, contentLength) else ByteArray(0)
                val bodyText = bodyBytes.toString(Charsets.UTF_8)

                val uriPathRaw = rawTarget.substringBefore("?")
                val queryString = if (rawTarget.contains("?")) rawTarget.substringAfter("?") else ""
                val decodedPath = runCatching { URLDecoder.decode(uriPathRaw, "UTF-8") }.getOrDefault(uriPathRaw)
                val queryParams = parseKeyValues(queryString)
                capturedPath = decodedPath
                capturedQuery = queryString
                capturedHeaders = headers.toMap()
                capturedBody = bodyText
                acceptsGzip = headers["accept-encoding"]?.contains("gzip", ignoreCase = true) == true
                val postParams = if (headers["content-type"]?.contains("application/x-www-form-urlencoded", true) == true) {
                    parseKeyValues(bodyText)
                } else emptyMap()

                // Firewall IP blocklist & sliding-window rate limiter
                when (ServerFirewall.check(
                    clientIp = clientIp,
                    blockedIpsCsv = activeConfig.blockedIpsCsv,
                    rateLimitEnabled = activeConfig.rateLimitEnabled,
                    maxRequestsPerMinute = activeConfig.rateLimitPerMinute
                )) {
                    ServerFirewall.Verdict.IP_BLOCKED -> {
                        val err = errorPage(403, "دسترسی مسدود شده (Firewall)", "آدرس IP شما در لیست مسدود سرور است.")
                        statusCode = 403
                        bytesSent = err.size.toLong()
                        writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", allowCors = false)
                        return
                    }
                    ServerFirewall.Verdict.RATE_LIMITED -> {
                        val err = errorPage(429, "درخواست بیش از حد مجاز (429)", "لطفاً کمی صبر کنید و دوباره تلاش کنید.")
                        statusCode = 429
                        bytesSent = err.size.toLong()
                        writeResponse(output, 429, "Too Many Requests", "text/html; charset=utf-8", err, method != "HEAD", mapOf("Retry-After" to "60"), allowCors = true)
                        return
                    }
                    ServerFirewall.Verdict.ALLOW -> Unit
                }

                // Resolve virtual host via /__vhost/<domain>/ prefix or Host header
                val enabledVhosts = getVirtualHosts().filter { it.enabled && it.domain.isNotBlank() }
                var activeVhost: VirtualHost? = null
                var effectivePath = decodedPath

                if (decodedPath.startsWith("/__vhost/")) {
                    val afterPrefix = decodedPath.removePrefix("/__vhost/")
                    val domainPart = afterPrefix.substringBefore('/')
                    val vh = enabledVhosts.firstOrNull { it.domain.equals(domainPart, ignoreCase = true) }
                    if (vh != null) {
                        if (!afterPrefix.contains('/')) {
                            statusCode = 302
                            writeResponse(
                                output,
                                302,
                                "Found",
                                "text/plain; charset=utf-8",
                                ByteArray(0),
                                sendBody = false,
                                extraHeaders = mapOf("Location" to "/__vhost/$domainPart/"),
                                allowCors = vh.corsEnabled
                            )
                            return
                        }
                        activeVhost = vh
                        effectivePath = "/" + afterPrefix.substringAfter('/').trimStart('/')
                    }
                } else {
                    val hostHeader = headers["host"]?.substringBefore(':')?.trim().orEmpty()
                    if (hostHeader.isNotEmpty() && hostHeader != "127.0.0.1" && hostHeader != "localhost") {
                        activeVhost = enabledVhosts.firstOrNull { RemoteParsing.hostMatches(it.domain, hostHeader) }
                    }
                }

                // پراکسی باز نباشد: فقط دامنه‌های تعریف‌شده و خود گوشی
                val requestedHost = headers["host"]?.substringBefore(':').orEmpty()
                if (viaProxy && activeVhost == null &&
                    requestedHost !in setOf("localhost", "127.0.0.1", client.localAddress?.hostAddress)
                ) {
                    val err = errorPage(502, "دامنه تعریف نشده", "این دامنه در بخش دامنه‌های برنامه ثبت یا فعال نشده است.")
                    statusCode = 502
                    bytesSent = err.size.toLong()
                    writeResponse(output, 502, "Bad Gateway", "text/html; charset=utf-8", err, method != "HEAD", allowCors = false)
                    return
                }

                val effectiveCors = activeVhost?.corsEnabled ?: activeConfig.corsEnabled
                val effectiveSpa = activeVhost?.spaFallback ?: activeConfig.spaFallback
                val effectivePhp = activeVhost?.phpEnabled ?: activeConfig.phpLiteEnabled

                if (method == "OPTIONS" && effectiveCors) {
                    statusCode = 204
                    writeResponse(output, 204, "No Content", "text/plain", ByteArray(0), sendBody = false, allowCors = true)
                    return
                }

                // Live reload revision endpoint for WebPreview auto-refresh
                if (effectivePath == "/__dls_live_reload") {
                    skipInspector = true
                    val payload = """{"rev":${getFileRevision()}}""".toByteArray(Charsets.UTF_8)
                    statusCode = 200
                    bytesSent = payload.size.toLong()
                    writeResponse(output, 200, "OK", "application/json; charset=utf-8", payload, method != "HEAD", allowCors = effectiveCors)
                    return
                }

                // Runtime status JSON endpoint
                if (effectivePath == "/__dls_runtime_status") {
                    val activePhp = getActivePhpVersion().ifBlank { activeConfig.activePhpRuntimeVersion }
                    val realPhpReady = activePhp.isNotBlank() && isPhpRuntimeInstalled(activePhp)
                    val engine = if (realPhpReady) "Zend-PHP-WASM/$activePhp" else "not-installed"
                    val payload = """{"php_engine":"$engine","real_php":$realPhpReady,"php_version":"$activePhp","python_version":"${activeConfig.activePythonRuntimeVersion}"}"""
                        .toByteArray(Charsets.UTF_8)
                    statusCode = 200
                    bytesSent = payload.size.toLong()
                    writeResponse(output, 200, "OK", "application/json; charset=utf-8", payload, method != "HEAD", allowCors = effectiveCors)
                    return
                }

                // Local Mail Catcher HTTP helper endpoint (POST /__dls_send_mail)
                if (effectivePath == "/__dls_send_mail" && method == "POST") {
                    val obj = runCatching { org.json.JSONObject(bodyText) }.getOrNull()
                    val from = obj?.optString("from") ?: postParams["from"].orEmpty()
                    val to = obj?.optString("to") ?: postParams["to"].orEmpty()
                    val subject = obj?.optString("subject") ?: postParams["subject"].orEmpty()
                    val mailBody = obj?.optString("body") ?: postParams["body"].orEmpty()
                    LocalSmtpServer.recordDirect(from, to, subject, mailBody)
                    val payload = """{"ok":true,"captured":true}""".toByteArray(Charsets.UTF_8)
                    statusCode = 200
                    bytesSent = payload.size.toLong()
                    writeResponse(output, 200, "OK", "application/json; charset=utf-8", payload, true, allowCors = effectiveCors)
                    return
                }

                // Built-in phpMyAdmin route
                if (decodedPath == "/phpmyadmin" || decodedPath.startsWith("/phpmyadmin/")) {
                    if (!activeConfig.phpMyAdminEnabled || !activeConfig.databaseEnabled) {
                        val err = errorPage(403, "phpMyAdmin غیرفعال است", "برای استفاده، سرویس دیتابیس و phpMyAdmin را از تنظیمات فعال کنید.")
                        statusCode = 403
                        bytesSent = err.size.toLong()
                        writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", allowCors = effectiveCors)
                        return
                    }
                    val pmaRes = pmaHandler.handle(decodedPath, method, queryParams, headers, bodyText, activeConfig)
                    if (pmaRes != null) {
                        statusCode = pmaRes.statusCode
                        bytesSent = pmaRes.body.size.toLong()
                        writeResponse(
                            output,
                            pmaRes.statusCode,
                            statusText(pmaRes.statusCode),
                            pmaRes.contentType,
                            pmaRes.body,
                            method != "HEAD",
                            pmaRes.extraHeaders,
                            allowCors = effectiveCors
                        )
                        return
                    }
                }

                // Built-in Web cPanel route (accessible locally, LAN, and via Public Tunnel)
                if (decodedPath == "/cpanel" || decodedPath.startsWith("/cpanel/")) {
                    if (decodedPath.startsWith("/cpanel/api/")) skipInspector = true
                    if (!activeConfig.cpanelEnabled || cpanelHandler == null) {
                        val err = errorPage(403, "سی‌پنل غیرفعال است", "برای استفاده، سرویس cPanel را از داخل برنامه فعال کنید.")
                        statusCode = 403
                        bytesSent = err.size.toLong()
                        writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", allowCors = effectiveCors)
                        return
                    }
                    val cpRes = cpanelHandler.handle(decodedPath, method, queryParams, headers, bodyText, activeConfig)
                    if (cpRes != null) {
                        statusCode = cpRes.statusCode
                        bytesSent = cpRes.body.size.toLong()
                        writeResponse(
                            output,
                            cpRes.statusCode,
                            statusText(cpRes.statusCode),
                            cpRes.contentType,
                            cpRes.body,
                            method != "HEAD",
                            cpRes.extraHeaders,
                            allowCors = effectiveCors
                        )
                        return
                    }
                }

                // Reverse Proxy forwarding rules (e.g. /api -> http://127.0.0.1:5000 or external API)
                val proxyMatch = ReverseProxyForwarder.matchRule(decodedPath, getProxyRules())
                if (proxyMatch != null) {
                    val pRes = ReverseProxyForwarder.forward(
                        rule = proxyMatch,
                        method = method,
                        decodedPath = decodedPath,
                        queryString = queryString,
                        incomingHeaders = headers,
                        bodyBytes = bodyBytes
                    )
                    statusCode = pRes.statusCode
                    bytesSent = pRes.body.size.toLong()
                    writeResponse(
                        output,
                        pRes.statusCode,
                        statusText(pRes.statusCode),
                        pRes.contentType,
                        pRes.body,
                        method != "HEAD",
                        pRes.extraHeaders,
                        allowCors = effectiveCors
                    )
                    return
                }

                // HTTP Basic Auth gate (password-protect staging/public site)
                if (activeConfig.httpBasicAuthEnabled && activeConfig.httpBasicAuthPassword.isNotEmpty()) {
                    if (!HtaccessEngine.verifyBasicAuth(headers["authorization"], activeConfig.httpBasicAuthUser.ifBlank { "demo" }, activeConfig.httpBasicAuthPassword)) {
                        val err = errorPage(401, "نیاز به احراز هویت (401)", "برای مشاهده این سایت نام کاربری و رمز عبور وارد کنید.")
                        statusCode = 401
                        bytesSent = err.size.toLong()
                        writeResponse(
                            output,
                            401,
                            "Unauthorized",
                            "text/html; charset=utf-8",
                            err,
                            method != "HEAD",
                            mapOf("WWW-Authenticate" to "Basic realm=\"DLS Host\""),
                            allowCors = effectiveCors
                        )
                        return
                    }
                }

                val docRoot = if (activeVhost != null) {
                    val sub = activeVhost.folder.trim().trim('/')
                    val candidate = if (sub.isEmpty()) baseWebRoot.canonicalFile else File(baseWebRoot, sub).canonicalFile
                    if (candidate.startsWith(baseWebRoot.canonicalFile) && candidate.isDirectory) candidate else baseWebRoot.canonicalFile
                } else {
                    getEffectiveDocRoot()
                }

                // Load real .htaccess rules for this project docRoot
                val htRules = HtaccessEngine.loadForDocRoot(docRoot)
                if (htRules.denyAll) {
                    val err = errorPage(403, "دسترسی مسدود شده (.htaccess)", "دستور Deny from all در فایل .htaccess فعال است.")
                    statusCode = 403
                    bytesSent = err.size.toLong()
                    writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", htRules.headers, allowCors = effectiveCors)
                    return
                }

                // .htaccess Redirect rules
                val redirMatch = htRules.redirects.firstOrNull { effectivePath == it.fromPath }
                if (redirMatch != null) {
                    statusCode = redirMatch.statusCode
                    val h = htRules.headers.toMutableMap().apply { put("Location", redirMatch.toUrl) }
                    writeResponse(output, redirMatch.statusCode, statusText(redirMatch.statusCode), "text/plain", ByteArray(0), false, h, allowCors = effectiveCors)
                    return
                }

                // .htaccess RewriteRule evaluation
                var rewrittenPath = effectivePath
                val relNoSlash = effectivePath.trimStart('/')
                for (rw in htRules.rewrites) {
                    val m = rw.regex.find(relNoSlash)
                    if (m != null) {
                        var dest = rw.target
                        m.groupValues.forEachIndexed { idx, g -> if (idx > 0) dest = dest.replace("$$idx", g) }
                        if (rw.redirectStatus != null) {
                            statusCode = rw.redirectStatus
                            val loc = if (dest.startsWith("http") || dest.startsWith("/")) dest else "/$dest"
                            val h = htRules.headers.toMutableMap().apply { put("Location", loc) }
                            writeResponse(output, rw.redirectStatus, statusText(rw.redirectStatus), "text/plain", ByteArray(0), false, h, allowCors = effectiveCors)
                            return
                        } else {
                            rewrittenPath = if (dest.startsWith("/")) dest else "/$dest"
                        }
                        if (rw.last) break
                    }
                }

                val safeRelative = rewrittenPath.removePrefix("/")

                // Sensitive file shield (.env, .htaccess, .git, *.sqlite, *.db)
                if (activeConfig.blockSensitiveFiles && HtaccessEngine.isSensitivePath(safeRelative)) {
                    val err = errorPage(403, "فایل محافظت‌شده (403)", "دسترسی عمومی به فایل‌های حساس مسدود شده است.")
                    statusCode = 403
                    bytesSent = err.size.toLong()
                    writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", htRules.headers, allowCors = effectiveCors)
                    return
                }

                var target = File(docRoot, safeRelative).canonicalFile

                if (!target.startsWith(docRoot)) {
                    val err = errorPage(403, "دسترسی غیرمجاز (403)", "مسیر درخواستی خارج از Web Root است.")
                    statusCode = 403
                    bytesSent = err.size.toLong()
                    writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", htRules.headers, allowCors = effectiveCors)
                    return
                }

                if (target.isDirectory) {
                    val idxList = if (htRules.directoryIndexes.isNotEmpty()) htRules.directoryIndexes else activeConfig.indexPriority.files
                    val indexFile = idxList
                        .map { File(target, it) }
                        .firstOrNull { it.isFile }
                    if (indexFile != null) {
                        target = indexFile.canonicalFile
                    } else if (activeConfig.directoryListing && !htRules.disableDirectoryListing) {
                        val listing = buildDirectoryListing(rewrittenPath, target, docRoot).toByteArray(Charsets.UTF_8)
                        statusCode = 200
                        bytesSent = listing.size.toLong()
                        writeResponse(output, 200, "OK", "text/html; charset=utf-8", listing, method != "HEAD", htRules.headers, allowCors = effectiveCors)
                        return
                    } else {
                        val err = errorPage(403, "فهرست‌برداری غیرفعال است", "فایل index در این پوشه یافت نشد.")
                        statusCode = 403
                        bytesSent = err.size.toLong()
                        writeResponse(output, 403, "Forbidden", "text/html; charset=utf-8", err, method != "HEAD", htRules.headers, allowCors = effectiveCors)
                        return
                    }
                }

                if (!target.exists() && effectiveSpa && !rewrittenPath.substringAfterLast('/').contains('.')) {
                    val spaIndex = File(docRoot, "index.html")
                    if (spaIndex.isFile) target = spaIndex.canonicalFile
                }

                if (!target.isFile) {
                    val custom404Rel = htRules.errorDocuments[404]?.trimStart('/')
                    val custom404 = custom404Rel?.let { File(docRoot, it).canonicalFile }
                    val fallback404 = File(docRoot, "404.html").canonicalFile
                    val errFile = when {
                        custom404 != null && custom404.startsWith(docRoot) && custom404.isFile -> custom404
                        fallback404.startsWith(docRoot) && fallback404.isFile -> fallback404
                        else -> null
                    }
                    val err = errFile?.readBytes() ?: errorPage(404, "صفحه یافت نشد (404)", "فایل $rewrittenPath در مسیر وب پیدا نشد.")
                    statusCode = 404
                    bytesSent = err.size.toLong()
                    writeResponse(output, 404, "Not Found", "text/html; charset=utf-8", err, method != "HEAD", htRules.headers, allowCors = effectiveCors)
                    return
                }

                val ext = target.extension.lowercase(Locale.US)
                if (ext == "php" && effectivePhp) {
                    val projBinding = com.DLS.Host.ir.utils.ProjectRuntimeConfig.read(docRoot)
                    val activePhpVer = projBinding.phpVersion.ifBlank {
                        getActivePhpVersion().ifBlank { activeConfig.activePhpRuntimeVersion }
                    }
                    val useRealWasm = wasmBridge != null && activePhpVer.isNotBlank() && isPhpRuntimeInstalled(activePhpVer)
                    if (useRealWasm && wasmBridge != null) {
                        val wasmRes = kotlinx.coroutines.runBlocking {
                            wasmBridge.executePhpHttpRequest(
                                version = activePhpVer,
                                method = method,
                                uri = rawTarget,
                                queryParams = queryParams,
                                postParams = postParams,
                                headers = headers,
                                rawBody = bodyText,
                                host = headers["host"] ?: "127.0.0.1:${activeConfig.port}",
                                remoteAddr = clientIp,
                                docRoot = docRoot,
                                targetFile = target
                            )
                        }
                        val outText = if (wasmRes.isError && wasmRes.stdout.isBlank()) wasmRes.stderr else wasmRes.stdout
                        val bytes = outText.toByteArray(Charsets.UTF_8)
                        val respHeaders = wasmRes.headers.toMutableMap()
                        respHeaders["X-DLS-PHP-Engine"] = "Zend-PHP-WASM/$activePhpVer"
                        statusCode = wasmRes.statusCode
                        bytesSent = bytes.size.toLong()
                        writeResponse(
                            output,
                            wasmRes.statusCode,
                            statusText(wasmRes.statusCode),
                            wasmRes.contentType,
                            bytes,
                            method != "HEAD",
                            respHeaders,
                            allowCors = effectiveCors
                        )
                    } else {
                        // بدون PHP واقعی، کد منبع هرگز ارسال نمی‌شود
                        val err = errorPage(503, "PHP نصب نشده است", "از بخش Real Runtimes برنامه، یک نسخه PHP را دانلود و فعال کنید.")
                        statusCode = 503
                        bytesSent = err.size.toLong()
                        writeResponse(output, 503, "Service Unavailable", "text/html; charset=utf-8", err, method != "HEAD", allowCors = effectiveCors)
                    }
                } else if (ext == "py") {
                    // هر درخواست، اسکریپت را با CPython واقعی اجرا می‌کند؛ کد منبع هرگز ارسال نمی‌شود
                    val pyVer = activeConfig.activePythonRuntimeVersion
                    val result = if (wasmBridge != null && pyVer.isNotBlank()) {
                        kotlinx.coroutines.runBlocking {
                            wasmBridge.runPythonScript(
                                version = pyVer,
                                code = "",
                                scriptRelativePath = target.name,
                                projectRoot = target.parentFile ?: docRoot,
                                argv = listOf(queryString, method, bodyText)
                            )
                        }
                    } else null
                    statusCode = when {
                        result == null -> 503
                        result.isError -> 500
                        else -> 200
                    }
                    val bytes = if (result == null) {
                        errorPage(503, "پایتون نصب نشده است", "از بخش Real Runtimes برنامه، یک نسخه پایتون را دانلود و فعال کنید.")
                    } else {
                        // جزئیات خطا (traceback) برای بازدیدکننده ارسال نمی‌شود
                        (if (result.isError) "Python script error" else result.stdout).toByteArray(Charsets.UTF_8)
                    }
                    bytesSent = bytes.size.toLong()
                    writeResponse(output, statusCode, statusText(statusCode), "text/html; charset=utf-8", bytes, method != "HEAD", allowCors = effectiveCors)
                } else {
                    val rawBytes = target.readBytes()
                    val bytes = if (activeConfig.liveReloadEnabled && (ext == "html" || ext == "htm")) {
                        injectLiveReloadScript(rawBytes)
                    } else {
                        rawBytes
                    }
                    statusCode = 200
                    bytesSent = bytes.size.toLong()
                    writeResponse(
                        output = output,
                        code = 200,
                        reason = "OK",
                        contentType = mimeTypeFor(ext),
                        body = bytes,
                        sendBody = method != "HEAD",
                        extraHeaders = htRules.headers,
                        allowCors = effectiveCors,
                        tryGzip = acceptsGzip
                    )
                }
            } catch (_: Exception) {
                statusCode = 500
            } finally {
                val duration = SystemClock.elapsedRealtime() - startMs
                totalRequestsCounter.incrementAndGet()
                recentWindowCounter.incrementAndGet()
                totalBytesSentCounter.addAndGet(bytesSent)
                val level = when {
                    statusCode >= 500 -> LogLevel.ERROR
                    statusCode >= 400 -> LogLevel.WARN
                    else -> LogLevel.SUCCESS
                }
                val ts = currentTimeString()
                if (!skipInspector && rawTarget.isNotBlank()) {
                    com.DLS.Host.ir.utils.RequestInspectorBuffer.record(
                        timestamp = ts,
                        method = method,
                        path = capturedPath,
                        query = capturedQuery,
                        headers = capturedHeaders,
                        body = capturedBody,
                        statusCode = statusCode,
                        durationMs = duration,
                        bytesSent = bytesSent,
                        clientIp = clientIp
                    )
                }
                onLog(
                    LogEntry(
                        id = logIdCounter.getAndIncrement(),
                        timestamp = ts,
                        method = method,
                        path = rawTarget,
                        statusCode = statusCode,
                        clientIp = clientIp,
                        durationMs = duration,
                        bytesSent = bytesSent,
                        level = level
                    )
                )
            }
        }
    }

    private fun injectLiveReloadScript(bytes: ByteArray): ByteArray {
        val html = bytes.toString(Charsets.UTF_8)
        if (html.contains("/__dls_live_reload")) return bytes
        val script = """<script>(function(){var r=null;setInterval(function(){fetch('/__dls_live_reload',{cache:'no-store'}).then(function(x){return x.json()}).then(function(d){if(r===null)r=d.rev;else if(d.rev!==r)location.reload()}).catch(function(){})},1800)})();</script>"""
        val idx = html.lastIndexOf("</body>", ignoreCase = true)
        val patched = if (idx >= 0) {
            html.substring(0, idx) + script + html.substring(idx)
        } else {
            html + script
        }
        return patched.toByteArray(Charsets.UTF_8)
    }

    private fun writeResponse(
        output: BufferedOutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        sendBody: Boolean,
        extraHeaders: Map<String, String> = emptyMap(),
        allowCors: Boolean = activeConfig.corsEnabled,
        tryGzip: Boolean = false
    ) {
        val compressible = contentType.startsWith("text/", true) ||
            contentType.contains("json", true) ||
            contentType.contains("javascript", true) ||
            contentType.contains("svg", true) ||
            contentType.contains("xml", true)
        val shouldGzip = tryGzip && activeConfig.gzipEnabled && sendBody && compressible && body.size > 512 &&
            extraHeaders.keys.none { it.equals("Content-Encoding", ignoreCase = true) }
        val finalBody = if (shouldGzip) {
            runCatching {
                val baos = ByteArrayOutputStream()
                java.util.zip.GZIPOutputStream(baos).use { it.write(body) }
                baos.toByteArray()
            }.getOrDefault(body)
        } else body
        val actuallyGzipped = shouldGzip && finalBody !== body && finalBody.size < body.size
        val payload = if (actuallyGzipped) finalBody else body

        val cacheHeader = extraHeaders.entries.firstOrNull { it.key.equals("Cache-Control", ignoreCase = true) }?.value
            ?: if (activeConfig.cacheMaxAgeSeconds > 0 && code == 200) "public, max-age=${activeConfig.cacheMaxAgeSeconds}" else "no-cache"

        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${payload.size}\r\n")
            append("Server: DLS-Host-Android/1.0\r\n")
            append("Cache-Control: $cacheHeader\r\n")
            if (actuallyGzipped) {
                append("Content-Encoding: gzip\r\n")
                append("Vary: Accept-Encoding\r\n")
            }
            extraHeaders.forEach { (k, v) ->
                if (!k.equals("Cache-Control", ignoreCase = true)) {
                    append("$k: $v\r\n")
                }
            }
            if (allowCors) {
                append("Access-Control-Allow-Origin: *\r\n")
                append("Access-Control-Allow-Methods: GET, POST, PUT, DELETE, PATCH, OPTIONS\r\n")
                append("Access-Control-Allow-Headers: Content-Type, Authorization\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        if (sendBody && payload.isNotEmpty()) {
            output.write(payload)
        }
        output.flush()
    }

    private fun readLineAscii(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString("US-ASCII")
            }
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.US_ASCII)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun readExact(input: BufferedInputStream, len: Int): ByteArray {
        val buf = ByteArray(len)
        var read = 0
        while (read < len) {
            val n = input.read(buf, read, len - read)
            if (n <= 0) break
            read += n
        }
        return if (read == len) buf else buf.copyOf(read)
    }

    private fun parseKeyValues(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val map = mutableMapOf<String, String>()
        raw.split("&").forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            val dk = runCatching { URLDecoder.decode(key, "UTF-8") }.getOrDefault(key)
            val dv = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
            map[dk] = dv
        }
        return map
    }

    private fun buildDirectoryListing(requestPath: String, dir: File, docRoot: File): String {
        val normalized = if (requestPath.endsWith("/")) requestPath else "$requestPath/"
        val items = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList()
        val rows = items.joinToString("\n") { f ->
            val slash = if (f.isDirectory) "/" else ""
            val size = if (f.isDirectory) "پوشه" else formatSize(f.length())
            val icon = if (f.isDirectory) "📁" else "📄"
            "<li><a href=\"$normalized${f.name}$slash\">$icon ${escapeHtml(f.name)}$slash</a><span>$size</span></li>"
        }
        val parentLink = if (dir.canonicalFile != docRoot.canonicalFile) {
            "<li><a href=\"../\">↩ بازگشت به پوشه قبل</a><span>-</span></li>"
        } else ""
        return """
        <!DOCTYPE html><html lang="fa" dir="rtl"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>فهرست $normalized</title>
        <style>body{font-family:system-ui,sans-serif;background:#090b0a;color:#f0f4f2;padding:24px 16px;margin:0}
        .box{max-width:760px;margin:0 auto;background:#141917;border:1px solid #232b28;border-radius:18px;padding:22px}
        h2{font-size:16px;color:#7ad6ac;margin:0 0 14px;direction:ltr;text-align:left;font-family:ui-monospace,monospace}
        ul{list-style:none;padding:0;margin:0}li{display:flex;justify-content:space-between;border-bottom:1px solid #1e2623;padding:11px 4px;font-size:13px}
        a{color:#f0f4f2;text-decoration:none}a:hover{color:#7ad6ac}span{color:#9aa8a2;font-family:ui-monospace,monospace}</style></head>
        <body><div class="box"><h2>Index of ${escapeHtml(normalized)}</h2><ul>$parentLink$rows</ul></div></body></html>
        """.trimIndent()
    }

    private fun errorPage(code: Int, title: String, desc: String): ByteArray {
        val html = """
        <!DOCTYPE html><html lang="fa" dir="rtl"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>$code - $title</title>
        <style>body{font-family:system-ui,sans-serif;background:#090b0a;color:#f0f4f2;display:flex;min-height:100vh;align-items:center;justify-content:center;padding:20px;margin:0}
        .card{max-width:440px;width:100%;background:#141917;border:1px solid #232b28;border-radius:20px;padding:28px;text-align:center}
        .code{font-size:48px;font-weight:700;color:#f27474;font-family:ui-monospace,monospace}
        h1{font-size:18px;margin:8px 0}p{color:#9aa8a2;font-size:13px;line-height:1.7}
        a{display:inline-block;margin-top:18px;background:#7ad6ac;color:#082217;padding:10px 20px;border-radius:999px;text-decoration:none;font-weight:600;font-size:13px}</style></head>
        <body><div class="card"><div class="code">$code</div><h1>${escapeHtml(title)}</h1><p>${escapeHtml(desc)}</p><a href="/">بازگشت به خانه</a></div></body></html>
        """.trimIndent()
        return html.toByteArray(Charsets.UTF_8)
    }

    private fun statusText(code: Int): String = when (code) {
        200 -> "OK"
        204 -> "No Content"
        302 -> "Found"
        400 -> "Bad Request"
        403 -> "Forbidden"
        404 -> "Not Found"
        else -> "Internal Server Error"
    }

    private fun mimeTypeFor(ext: String): String = when (ext) {
        "html", "htm" -> "text/html; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "js", "mjs" -> "application/javascript; charset=utf-8"
        "json" -> "application/json; charset=utf-8"
        "xml" -> "application/xml; charset=utf-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "ico" -> "image/x-icon"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "pdf" -> "application/pdf"
        "txt", "md", "log", "sql" -> "text/plain; charset=utf-8"
        "php" -> "text/plain; charset=utf-8"
        "mp3" -> "audio/mpeg"
        "mp4" -> "video/mp4"
        "wasm" -> "application/wasm"
        else -> "application/octet-stream"
    }

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun emitSystemLog(method: String, path: String, status: Int, note: String) {
        onLog(
            LogEntry(
                id = logIdCounter.getAndIncrement(),
                timestamp = currentTimeString(),
                method = method,
                path = path,
                statusCode = status,
                clientIp = "local",
                durationMs = 0L,
                bytesSent = 0L,
                level = if (status >= 400) LogLevel.ERROR else LogLevel.SYSTEM,
                note = note
            )
        )
    }

    private fun currentTimeString(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
}
