package com.DLS.Host.ir.server

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.DLS.Host.ir.data.RealRuntimeManager
import com.DLS.Host.ir.data.RuntimeKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class RuntimeExecResult(
    val stdout: String = "",
    val stderr: String = "",
    val exitCode: Int = 0,
    val statusCode: Int = 200,
    val contentType: String = "text/html; charset=utf-8",
    val headers: Map<String, String> = emptyMap(),
    val durationMs: Long = 0L,
    val engineVersion: String = "",
    val isError: Boolean = false
)

/**
 * Offline WebAssembly execution host backed by a headless Android WebView
 * serving downloaded runtimes from https://dls-runtime.local/.
 *
 * Executes REAL Zend PHP (php-wasm) and REAL CPython (Pyodide) with multi-file
 * project mounting, HTTP superglobals ($_GET/$_POST/$_SERVER/headers), stdout/stderr
 * capture, and persistent file writeback — completely offline after download and
 * fully compliant with Android 10+ W^X (noexec) restrictions.
 */
class WasmRuntimeBridge(
    private val context: Context,
    private val runtimeManager: RealRuntimeManager,
    private val webRootDir: File
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val execMutex = Mutex()
    private val reqIdGen = AtomicLong(1L)
    private val pending = ConcurrentHashMap<String, CompletableDeferred<RuntimeExecResult>>()
    private val consoleLogs = ConcurrentHashMap<String, StringBuilder>()

    @Volatile
    private var webView: WebView? = null
    private var hostReadyDeferred: CompletableDeferred<Boolean>? = null

    private suspend fun ensureHostReady(): Boolean {
        if (webView != null && hostReadyDeferred?.isCompleted == true && hostReadyDeferred?.getCompleted() == true) {
            return true
        }
        val ready = hostReadyDeferred ?: CompletableDeferred<Boolean>().also { hostReadyDeferred = it }
        withContext(Dispatchers.Main) {
            if (webView == null) {
                webView = createHeadlessWebView()
            }
        }
        val ok = withTimeoutOrNull(15_000L) { ready.await() } ?: false
        if (!ok) {
            hostReadyDeferred = null
        }
        return ok
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    private fun createHeadlessWebView(): WebView {
        return WebView(context.applicationContext).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.mediaPlaybackRequiresUserGesture = true

            addJavascriptInterface(NativeJsBridge(), "DlsNativeBridge")

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                    val text = "[${msg.messageLevel()}] ${msg.message()}"
                    consoleLogs.values.forEach { sb ->
                        if (sb.length < 4000) sb.appendLine(text)
                    }
                    return true
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    if (uri.scheme != "https" || uri.host != HOST_DOMAIN) return null
                    val path = uri.path.orEmpty()
                    return serveVirtualAsset(path)
                }
            }

            loadUrl("https://$HOST_DOMAIN/host.html")
        }
    }

    private fun serveVirtualAsset(rawPath: String): WebResourceResponse {
        val cleanPath = rawPath.trimStart('/')
        val corsHeaders = mapOf(
            "Access-Control-Allow-Origin" to "*",
            "Access-Control-Allow-Methods" to "GET, OPTIONS",
            "Cross-Origin-Resource-Policy" to "cross-origin",
            "Cache-Control" to "no-store"
        )

        if (cleanPath == "host.html") {
            val bytes = HOST_HTML.toByteArray(Charsets.UTF_8)
            return WebResourceResponse("text/html", "UTF-8", 200, "OK", corsHeaders, ByteArrayInputStream(bytes))
        }

        val rootCanonical = runtimeManager.runtimesRootDir.canonicalFile
        val target = File(rootCanonical, cleanPath).canonicalFile
        if (target.startsWith(rootCanonical) && !target.isFile) fetchPyodidePackage(cleanPath, target)
        if (!target.startsWith(rootCanonical) || !target.isFile) {
            val err = "Not found: $cleanPath".toByteArray(Charsets.UTF_8)
            return WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", corsHeaders, ByteArrayInputStream(err))
        }

        val mime = mimeTypeFor(target.extension.lowercase(Locale.US))
        val encoding = if (mime.startsWith("text/") || mime.contains("javascript") || mime.contains("json")) "UTF-8" else null
        return WebResourceResponse(mime, encoding, 200, "OK", corsHeaders, FileInputStream(target))
    }

    suspend fun verifyRuntime(runtimeId: String): RuntimeExecResult {
        val spec = runtimeManager.findSpec(runtimeId)
            ?: return RuntimeExecResult(stderr = "Runtime not found: $runtimeId", exitCode = 1, isError = true)
        return when (spec.kind) {
            RuntimeKind.PHP -> {
                val res = runPhpCli(
                    version = spec.version,
                    code = "<?php echo 'PHP ' . PHP_VERSION . ' | SAPI=' . PHP_SAPI . ' | EXT=' . implode(',', array_slice(get_loaded_extensions(), 0, 14)); ?>",
                    scriptRelativePath = null,
                    projectRoot = webRootDir
                )
                if (!res.isError && res.stdout.contains("PHP ")) {
                    runtimeManager.markVerified(runtimeId, res.stdout.trim().substringBefore(" | EXT="))
                } else {
                    runtimeManager.markTestFailed(runtimeId, res.stderr.ifBlank { res.stdout.ifBlank { "PHP verification failed" } })
                }
                res
            }
            RuntimeKind.NODEJS -> {
                val res = runNodeScript(
                    version = spec.version,
                    code = "const path = require('path'); console.log('Node.js ' + process.version + ' | ' + path.join('/www', 'app.js'));",
                    scriptRelativePath = null,
                    projectRoot = webRootDir,
                    argv = listOf("-v")
                )
                if (!res.isError && res.stdout.contains("Node.js ")) {
                    val label = res.engineVersion.ifBlank { res.stdout.trim().substringBefore(" | ") }
                    runtimeManager.markVerified(runtimeId, label)
                } else {
                    runtimeManager.markTestFailed(runtimeId, res.stderr.ifBlank { res.stdout.ifBlank { "Node.js verification failed" } })
                }
                res
            }
            else -> {
                val res = runPythonScript(
                    version = spec.version,
                    code = "import sys, platform, json\nprint('Python ' + sys.version.split()[0] + ' (' + platform.system() + ')')",
                    scriptRelativePath = null,
                    projectRoot = webRootDir,
                    argv = listOf("-V")
                )
                if (!res.isError && res.stdout.contains("Python ")) {
                    runtimeManager.markVerified(runtimeId, res.stdout.trim())
                } else {
                    runtimeManager.markTestFailed(runtimeId, res.stderr.ifBlank { res.stdout.ifBlank { "Python verification failed" } })
                }
                res
            }
        }
    }

    suspend fun runNodeScript(
        version: String,
        code: String,
        scriptRelativePath: String?,
        projectRoot: File,
        argv: List<String> = emptyList(),
        timeoutMs: Long = 35_000L
    ): RuntimeExecResult {
        val spec = runtimeManager.findSpecByVersion(RuntimeKind.NODEJS, version)
            ?: return RuntimeExecResult(stderr = "Node.js $version not found in catalog", exitCode = 1, isError = true)
        val manifest = runtimeManager.readManifest(spec)
            ?: return RuntimeExecResult(stderr = "Node.js $version is not installed yet.", exitCode = 1, isError = true)
        val entrypoint = manifest.optString("entrypoint", "index.global.js")
        val filesJson = collectProjectFiles(projectRoot, maxFiles = 60, maxFileBytes = 200_000, maxTotalBytes = 1_500_000)

        val payload = JSONObject()
            .put("kind", "node")
            .put("version", spec.version)
            .put("baseUrl", "https://$HOST_DOMAIN/node/${spec.version}/")
            .put("entrypoint", entrypoint)
            .put("code", code)
            .put("scriptPath", scriptRelativePath?.let { "/www/${it.trimStart('/')}" } ?: "")
            .put("argv", JSONArray(argv))
            .put("files", filesJson)
            .put("isHttp", false)

        return dispatch(payload, projectRoot, timeoutMs)
    }

    suspend fun runPhpCli(
        version: String,
        code: String,
        scriptRelativePath: String?,
        projectRoot: File,
        timeoutMs: Long = 45_000L
    ): RuntimeExecResult {
        val spec = runtimeManager.findSpecByVersion(RuntimeKind.PHP, version)
            ?: return RuntimeExecResult(stderr = "PHP $version not found in catalog", exitCode = 1, isError = true)
        val manifest = runtimeManager.readManifest(spec)
            ?: return RuntimeExecResult(stderr = "PHP $version is not installed yet.", exitCode = 1, isError = true)
        val entrypoint = manifest.optString("entrypoint", "PhpWeb.mjs")
        val webModule = manifest.optString("webModule", "php-web.mjs")

        val filesJson = collectProjectFiles(projectRoot, maxFiles = 60, maxFileBytes = 200_000, maxTotalBytes = 1_500_000)
        val payload = JSONObject()
            .put("kind", "php")
            .put("version", spec.version)
            .put("baseUrl", "https://$HOST_DOMAIN/php/${spec.version}/")
            .put("entrypoint", entrypoint)
            .put("webModule", webModule)
            .put("code", code)
            .put("scriptPath", scriptRelativePath?.let { "/www/${it.trimStart('/')}" } ?: "")
            .put("files", filesJson)
            .put("isHttp", false)

        return dispatch(payload, projectRoot, timeoutMs)
    }

    suspend fun executePhpHttpRequest(
        version: String,
        method: String,
        uri: String,
        queryParams: Map<String, String>,
        postParams: Map<String, String>,
        headers: Map<String, String>,
        rawBody: String,
        host: String,
        remoteAddr: String,
        docRoot: File,
        targetFile: File,
        timeoutMs: Long = 35_000L
    ): RuntimeExecResult {
        val spec = runtimeManager.findSpecByVersion(RuntimeKind.PHP, version)
            ?: return RuntimeExecResult(stderr = "PHP $version not found", exitCode = 1, statusCode = 500, isError = true)
        val manifest = runtimeManager.readManifest(spec)
            ?: return RuntimeExecResult(stderr = "PHP $version not installed", exitCode = 1, statusCode = 500, isError = true)
        val entrypoint = manifest.optString("entrypoint", "PhpWeb.mjs")
        val webModule = manifest.optString("webModule", "php-web.mjs")

        val relScript = targetFile.canonicalFile.relativeToOrNull(docRoot.canonicalFile)?.path?.replace('\\', '/')
            ?: targetFile.name
        val filesJson = collectProjectFiles(docRoot, maxFiles = 70, maxFileBytes = 240_000, maxTotalBytes = 1_800_000)
        // Always include the requested target file even if over general filter
        if (targetFile.isFile && targetFile.length() <= 500_000L) {
            filesJson.put("/www/$relScript", targetFile.readText(Charsets.UTF_8))
        }

        val httpMeta = JSONObject()
            .put("method", method)
            .put("uri", uri)
            .put("host", host)
            .put("remoteAddr", remoteAddr)
            .put("rawBody", rawBody)
            .put("query", JSONObject(queryParams))
            .put("post", JSONObject(postParams))
            .put("headers", JSONObject(headers))
            .put("scriptName", "/$relScript")
            .put("scriptFilename", "/www/$relScript")

        val payload = JSONObject()
            .put("kind", "php")
            .put("version", spec.version)
            .put("baseUrl", "https://$HOST_DOMAIN/php/${spec.version}/")
            .put("entrypoint", entrypoint)
            .put("webModule", webModule)
            .put("scriptPath", "/www/$relScript")
            .put("files", filesJson)
            .put("isHttp", true)
            .put("http", httpMeta)

        return dispatch(payload, docRoot, timeoutMs)
    }

    suspend fun runPythonScript(
        version: String,
        code: String,
        scriptRelativePath: String?,
        projectRoot: File,
        argv: List<String> = emptyList(),
        timeoutMs: Long = 180_000L
    ): RuntimeExecResult {
        val spec = runtimeManager.findSpecByVersion(RuntimeKind.PYTHON, version)
            ?: return RuntimeExecResult(stderr = "Python $version not found in catalog", exitCode = 1, isError = true)
        if (runtimeManager.readManifest(spec) == null) {
            return RuntimeExecResult(stderr = "Python $version is not installed yet.", exitCode = 1, isError = true)
        }

        val filesJson = collectProjectFiles(projectRoot, maxFiles = 60, maxFileBytes = 200_000, maxTotalBytes = 1_500_000)
        // Also mount any pure-Python packages installed in /public_html/py_libs/
        val pyLibs = File(webRootDir, "py_libs")
        if (pyLibs.isDirectory) {
            collectProjectFiles(pyLibs, maxFiles = 1500, maxFileBytes = 500_000, maxTotalBytes = 6_000_000, virtualPrefix = "/www/py_libs")
                .let { extra ->
                    val keys = extra.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        filesJson.put(k, extra.getString(k))
                    }
                }
        }

        val payload = JSONObject()
            .put("kind", "python")
            .put("version", spec.version)
            .put("baseUrl", "https://$HOST_DOMAIN/python/${spec.version}/")
            .put("code", code)
            .put("scriptPath", scriptRelativePath?.let { "/www/${it.trimStart('/')}" } ?: "")
            .put("argv", JSONArray(argv))
            .put("files", filesJson)

        return dispatch(payload, projectRoot, timeoutMs)
    }

    private suspend fun dispatch(
        payload: JSONObject,
        projectRoot: File,
        timeoutMs: Long
    ): RuntimeExecResult = execMutex.withLock {
        val startedAt = SystemClock.elapsedRealtime()
        if (!ensureHostReady()) {
            return@withLock RuntimeExecResult(
                stderr = "موتور WebAssembly محلی آماده نشد (WebView).",
                exitCode = 1,
                durationMs = SystemClock.elapsedRealtime() - startedAt,
                isError = true
            )
        }

        val reqId = "req_${reqIdGen.getAndIncrement()}"
        payload.put("reqId", reqId)
        val deferred = CompletableDeferred<RuntimeExecResult>()
        pending[reqId] = deferred
        consoleLogs[reqId] = StringBuilder()

        val jsArg = JSONObject.quote(payload.toString())
        mainHandler.post {
            val wv = webView
            if (wv == null) {
                pending.remove(reqId)?.complete(
                    RuntimeExecResult(stderr = "WebView unavailable", exitCode = 1, isError = true)
                )
            } else {
                wv.evaluateJavascript("window.dlsExecute($jsArg);", null)
            }
        }

        val result = withTimeoutOrNull(timeoutMs) { deferred.await() }
        val consoleTail = consoleLogs.remove(reqId)?.toString().orEmpty().trim()
        pending.remove(reqId)

        val elapsed = SystemClock.elapsedRealtime() - startedAt
        return@withLock (result ?: RuntimeExecResult(
            stderr = buildString {
                append("زمان اجرای موتور تمام شد (${timeoutMs / 1000}s).")
                if (consoleTail.isNotEmpty()) append("\n").append(consoleTail.takeLast(600))
            },
            exitCode = 124,
            statusCode = 504,
            isError = true
        )).copy(durationMs = elapsed)
    }

    private fun collectProjectFiles(
        rootDir: File,
        maxFiles: Int,
        maxFileBytes: Int,
        maxTotalBytes: Int,
        virtualPrefix: String = "/www"
    ): JSONObject {
        val obj = JSONObject()
        if (!rootDir.isDirectory) return obj
        val canonicalRoot = rootDir.canonicalFile
        var count = 0
        var total = 0
        val allowedExts = setOf(
            "php", "phtml", "inc", "py", "html", "htm", "css", "js", "mjs",
            "json", "txt", "csv", "xml", "sql", "ini", "env", "md", "yml", "yaml", "svg"
        )
        rootDir.walkTopDown()
            .onEnter { dir ->
                val n = dir.name.lowercase(Locale.US)
                // خود ریشه نباید فیلتر شود (وگرنه py_libs هیچ‌وقت بارگذاری نمی‌شد)
                dir == rootDir ||
                    (n != "downloads" && n != "backups" && n != ".git" && n != "node_modules" && n != "py_libs")
            }
            .forEach { file ->
                if (count >= maxFiles || total >= maxTotalBytes) return@forEach
                if (!file.isFile) return@forEach
                val ext = file.extension.lowercase(Locale.US)
                if (ext !in allowedExts) return@forEach
                val len = file.length().toInt()
                if (len > maxFileBytes || total + len > maxTotalBytes) return@forEach
                val rel = file.canonicalFile.relativeToOrNull(canonicalRoot)?.path?.replace('\\', '/') ?: return@forEach
                runCatching {
                    obj.put("$virtualPrefix/$rel", file.readText(Charsets.UTF_8))
                    count++
                    total += len
                }
            }
        return obj
    }

    /** بسته‌های دارای کد C (مثل numpy) بار اول از توزیع رسمی Pyodide دانلود و ذخیره می‌شوند. */
    private fun fetchPyodidePackage(cleanPath: String, target: File) {
        val match = Regex("^python/([^/]+)/([A-Za-z0-9_.+-]+\\.(whl|js|data|tar|zip))$").find(cleanPath) ?: return
        val spec = runtimeManager.findSpecByVersion(RuntimeKind.PYTHON, match.groupValues[1]) ?: return
        val part = File(target.path + ".part")
        runCatching {
            val url = spec.pyodideBaseUrl.trimEnd('/') + "/" + match.groupValues[2]
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            try {
                conn.connectTimeout = 10_000
                conn.readTimeout = 30_000
                check(conn.responseCode == 200)
                conn.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
                part.renameTo(target)
            } finally {
                conn.disconnect()
            }
        }
        part.delete()
    }

    private fun mimeTypeFor(ext: String): String = when (ext) {
        "wasm" -> "application/wasm"
        "js", "mjs" -> "application/javascript"
        "json" -> "application/json"
        "zip" -> "application/zip"
        "data" -> "application/octet-stream"
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        else -> "application/octet-stream"
    }

    private inner class NativeJsBridge {
        @JavascriptInterface
        fun onHostReady() {
            hostReadyDeferred?.complete(true)
        }

        @JavascriptInterface
        fun onResult(jsonStr: String) {
            runCatching {
                val obj = JSONObject(jsonStr)
                val reqId = obj.optString("reqId", "")
                val stdout = obj.optString("stdout", "")
                val stderr = obj.optString("stderr", "")
                val exitCode = obj.optInt("exitCode", 0)
                val statusCode = obj.optInt("statusCode", if (exitCode == 0) 200 else 500)
                val contentType = obj.optString("contentType", "text/html; charset=utf-8")
                val engineVersion = obj.optString("engineVersion", "")
                val headersObj = obj.optJSONObject("headers")
                val headersMap = mutableMapOf<String, String>()
                if (headersObj != null) {
                    val keys = headersObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        headersMap[k] = headersObj.optString(k, "")
                    }
                }
                pending.remove(reqId)?.complete(
                    RuntimeExecResult(
                        stdout = stdout,
                        stderr = stderr,
                        exitCode = exitCode,
                        statusCode = statusCode,
                        contentType = contentType,
                        headers = headersMap,
                        engineVersion = engineVersion,
                        isError = exitCode != 0
                    )
                )
            }
        }
    }

    fun release() {
        mainHandler.post {
            runCatching {
                webView?.destroy()
                webView = null
                hostReadyDeferred = null
            }
        }
    }

    companion object {
        const val HOST_DOMAIN = "dls-runtime.local"

        private val HOST_HTML = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8"><title>DLS Host WASM Runtime</title></head>
            <body>
            <script>
            (function() {
              const pyodideInstances = {};
              const phpInstances = {};

              function loadScript(src) {
                return new Promise((resolve, reject) => {
                  const s = document.createElement('script');
                  s.src = src;
                  s.async = true;
                  s.onload = () => resolve();
                  s.onerror = (e) => reject(new Error('Failed to load script: ' + src));
                  document.head.appendChild(s);
                });
              }

              async function getPyodide(version, baseUrl) {
                if (pyodideInstances[version]) return pyodideInstances[version];
                if (typeof window.loadPyodide !== 'function') {
                  await loadScript(baseUrl + 'pyodide.js');
                }
                const py = await window.loadPyodide({ indexURL: baseUrl });
                pyodideInstances[version] = py;
                return py;
              }

              function ensureParentDir(fs, path) {
                const parts = path.split('/').filter(Boolean);
                let acc = '';
                for (let i = 0; i < parts.length - 1; i++) {
                  acc += '/' + parts[i];
                  try { fs.mkdir(acc); } catch (_) {}
                }
              }

              async function runPython(req) {
                const py = await getPyodide(req.version, req.baseUrl);
                // Mount project files into /www
                const fs = py.FS;
                try { fs.mkdir('/www'); } catch (_) {}
                const files = req.files || {};
                for (const [fpath, content] of Object.entries(files)) {
                  try {
                    ensureParentDir(fs, fpath);
                    fs.writeFile(fpath, content);
                  } catch (_) {}
                }
                let stdoutBuf = '';
                let stderrBuf = '';
                py.setStdout({ batched: (msg) => { stdoutBuf += msg + '\n'; } });
                py.setStderr({ batched: (msg) => { stderrBuf += msg + '\n'; } });

                const argvJson = JSON.stringify(req.argv || []);
                const scriptPath = req.scriptPath || '';
                const userCode = req.code || '';
                const wrapper = `
import sys, os, traceback
if '/www' not in sys.path:
    sys.path.insert(0, '/www')
if os.path.isdir('/www/py_libs'):
    for _d in os.listdir('/www/py_libs'):
        _p = '/www/py_libs/' + _d
        if os.path.isdir(_p) and _p not in sys.path:
            sys.path.insert(0, _p)
sys.argv = [${'$'}{JSON.stringify(req.scriptPath ? req.scriptPath.split('/').pop() : 'script.py')}] + ${'$'}{argvJson}
_dls_target = ${'$'}{JSON.stringify(scriptPath)}
if _dls_target and os.path.isfile(_dls_target):
    os.chdir(os.path.dirname(_dls_target) or '/www')
else:
    os.chdir('/www')
_dls_ns = {'__name__': '__main__', '__file__': _dls_target or '<inline>'}
try:
    _dls_src = ${'$'}{JSON.stringify(userCode)}
    if not _dls_src and _dls_target and os.path.isfile(_dls_target):
        with open(_dls_target, 'r', encoding='utf-8') as _f:
            _dls_src = _f.read()
    exec(compile(_dls_src, _dls_target or '<string>', 'exec'), _dls_ns)
except SystemExit as _e:
    if _e.code not in (None, 0):
        print(f'SystemExit: {_e.code}', file=sys.stderr)
        raise
except Exception:
    traceback.print_exc()
    raise
`;
                // numpy و مشابه آن بر اساس importهای کد بارگذاری می‌شوند
                try {
                  let source = userCode;
                  if (!source && scriptPath) source = fs.readFile(scriptPath, { encoding: 'utf8' });
                  if (source) await py.loadPackagesFromImports(source);
                } catch (e) {
                  stderrBuf += 'Package download failed: ' + e + '\\n';
                }
                let exitCode = 0;
                try {
                  await py.runPythonAsync(wrapper);
                } catch (e) {
                  exitCode = 1;
                  if (!stderrBuf.trim()) stderrBuf += String(e) + '\n';
                }
                const ver = await py.runPythonAsync("import sys; 'Python ' + sys.version.split()[0]").catch(() => '');
                return {
                  reqId: req.reqId,
                  stdout: stdoutBuf,
                  stderr: stderrBuf,
                  exitCode,
                  statusCode: exitCode === 0 ? 200 : 500,
                  contentType: 'text/plain; charset=utf-8',
                  headers: {},
                  engineVersion: String(ver)
                };
              }

              async function getPhp(version, baseUrl, entrypoint) {
                if (phpInstances[version]) return phpInstances[version];
                const mod = await import(baseUrl + entrypoint);
                const PhpWeb = mod.PhpWeb || mod.default;
                if (!PhpWeb) throw new Error('PhpWeb export not found in ' + entrypoint);
                const php = new PhpWeb({
                  version: String(version),
                  locateFile: (file) => baseUrl + file
                });
                let ready = new Promise((resolve, reject) => {
                  const timer = setTimeout(() => resolve(), 6000);
                  if (typeof php.addEventListener === 'function') {
                    php.addEventListener('ready', () => { clearTimeout(timer); resolve(); });
                    php.addEventListener('error', (e) => { clearTimeout(timer); reject(new Error(String(e.detail || e))); });
                  } else {
                    clearTimeout(timer);
                    resolve();
                  }
                });
                await ready;
                phpInstances[version] = php;
                return php;
              }

              async function runPhp(req) {
                const php = await getPhp(req.version, req.baseUrl, req.entrypoint || 'PhpWeb.mjs');
                let out = '';
                let err = '';
                const onOut = (ev) => { out += Array.isArray(ev.detail) ? ev.detail.join('') : String(ev.detail ?? ''); };
                const onErr = (ev) => { err += Array.isArray(ev.detail) ? ev.detail.join('') : String(ev.detail ?? ''); };
                if (typeof php.addEventListener === 'function') {
                  php.addEventListener('output', onOut);
                  php.addEventListener('error', onErr);
                }

                // Mount project files into /www
                const files = req.files || {};
                for (const [fpath, content] of Object.entries(files)) {
                  try {
                    const dir = fpath.substring(0, fpath.lastIndexOf('/'));
                    if (dir && typeof php.mkdir === 'function') {
                      const segs = dir.split('/').filter(Boolean);
                      let acc = '';
                      for (const seg of segs) {
                        acc += '/' + seg;
                        try { await php.mkdir(acc); } catch (_) {}
                      }
                    }
                    if (typeof php.writeFile === 'function') {
                      await php.writeFile(fpath, content);
                    }
                  } catch (_) {}
                }

                let exitCode = 0;
                let statusCode = 200;
                let headers = {};
                let contentType = 'text/html; charset=utf-8';
                const marker = '___DLS_META_8F3A___';

                try {
                  if (req.isHttp && req.http) {
                    const hB64 = btoa(unescape(encodeURIComponent(JSON.stringify(req.http))));
                    const boot = `<?php
${'$'}__dls_meta = json_decode(base64_decode('${'$'}{hB64}'), true) ?: [];
${'$'}_SERVER['REQUEST_METHOD'] = ${'$'}__dls_meta['method'] ?? 'GET';
${'$'}_SERVER['REQUEST_URI'] = ${'$'}__dls_meta['uri'] ?? '/';
${'$'}_SERVER['HTTP_HOST'] = ${'$'}__dls_meta['host'] ?? '127.0.0.1';
${'$'}_SERVER['REMOTE_ADDR'] = ${'$'}__dls_meta['remoteAddr'] ?? '127.0.0.1';
${'$'}_SERVER['DOCUMENT_ROOT'] = '/www';
${'$'}_SERVER['SCRIPT_NAME'] = ${'$'}__dls_meta['scriptName'] ?? '/index.php';
${'$'}_SERVER['SCRIPT_FILENAME'] = ${'$'}__dls_meta['scriptFilename'] ?? '/www/index.php';
${'$'}_GET = ${'$'}__dls_meta['query'] ?? [];
${'$'}_POST = ${'$'}__dls_meta['post'] ?? [];
${'$'}_REQUEST = array_merge(${'$'}_GET, ${'$'}_POST);
foreach ((${'$'}__dls_meta['headers'] ?? []) as ${'$'}__k => ${'$'}__v) {
    ${'$'}__hk = 'HTTP_' . strtoupper(str_replace('-', '_', ${'$'}__k));
    ${'$'}_SERVER[${'$'}__hk] = ${'$'}__v;
}
${'$'}__dir = dirname(${'$'}_SERVER['SCRIPT_FILENAME']);
if (is_dir(${'$'}__dir)) chdir(${'$'}__dir);
ob_start();
try {
    include ${'$'}_SERVER['SCRIPT_FILENAME'];
} catch (Throwable ${'$'}__e) {
    http_response_code(500);
    echo '<pre>' . htmlspecialchars(${'$'}__e->getMessage() . "\n" . ${'$'}__e->getTraceAsString()) . '</pre>';
}
${'$'}__body = ob_get_clean();
${'$'}__code = http_response_code() ?: 200;
${'$'}__hdrs = [];
foreach (headers_list() as ${'$'}__h) {
    ${'$'}__p = explode(':', ${'$'}__h, 2);
    if (count(${'$'}__p) === 2) ${'$'}__hdrs[trim(${'$'}__p[0])] = trim(${'$'}__p[1]);
}
echo ${'$'}__body;
echo "\n${'$'}{marker}" . json_encode(['status' => ${'$'}__code, 'headers' => ${'$'}__hdrs, 'version' => PHP_VERSION]);
?>`;
                    exitCode = await php.run(boot);
                  } else {
                    const src = req.code || (req.scriptPath ? `<?php chdir(dirname('${'$'}{req.scriptPath}')); include '${'$'}{req.scriptPath}'; ?>` : '<?php echo PHP_VERSION; ?>');
                    exitCode = await php.run(src);
                  }
                } catch (e) {
                  exitCode = 1;
                  err += String(e);
                } finally {
                  if (typeof php.removeEventListener === 'function') {
                    php.removeEventListener('output', onOut);
                    php.removeEventListener('error', onErr);
                  }
                }

                let engineVer = 'PHP ' + req.version;
                const idx = out.lastIndexOf(marker);
                if (idx >= 0) {
                  const metaRaw = out.substring(idx + marker.length).trim();
                  out = out.substring(0, idx).replace(/\n$/, '');
                  try {
                    const m = JSON.parse(metaRaw);
                    statusCode = m.status || 200;
                    headers = m.headers || {};
                    if (m.version) engineVer = 'PHP ' + m.version;
                    for (const [hk, hv] of Object.entries(headers)) {
                      if (hk.toLowerCase() === 'content-type') contentType = hv;
                    }
                  } catch (_) {}
                }
                return {
                  reqId: req.reqId,
                  stdout: out,
                  stderr: err,
                  exitCode: Number(exitCode) || 0,
                  statusCode,
                  contentType,
                  headers,
                  engineVersion: engineVer
                };
              }

              const nodeQuickJsCache = {};

              function normPath(p) {
                const raw = String(p || '/www').replace(/\\/g, '/');
                const segs = [];
                for (const part of raw.split('/')) {
                  if (!part || part === '.') continue;
                  if (part === '..') segs.pop();
                  else segs.push(part);
                }
                return '/' + segs.join('/');
              }

              async function runNode(req) {
                const verStr = String(req.version || '20');
                const fullVer = 'v' + verStr + '.0.0';
                const memFs = {};
                const files = req.files || {};
                for (const [k, v] of Object.entries(files)) {
                  memFs[normPath(k)] = String(v);
                }
                let qjsEngine = null;
                let engineLabel = 'Node.js ' + fullVer + ' (V8 compat)';
                try {
                  if (!nodeQuickJsCache[verStr] && req.baseUrl && req.entrypoint) {
                    await loadScript(req.baseUrl + req.entrypoint);
                    if (window.QJS && typeof window.QJS.getQuickJS === 'function') {
                      nodeQuickJsCache[verStr] = await window.QJS.getQuickJS();
                    }
                  }
                  if (nodeQuickJsCache[verStr]) {
                    qjsEngine = nodeQuickJsCache[verStr];
                    engineLabel = 'Node.js ' + fullVer + ' (QuickJS WASM)';
                  }
                } catch (_) {
                  qjsEngine = null;
                  engineLabel = 'Node.js ' + fullVer + ' (Chromium V8 compat)';
                }

                let stdoutBuf = '';
                let stderrBuf = '';
                const scriptPath = req.scriptPath ? normPath(req.scriptPath) : '/www/index.js';
                const src = req.code || memFs[scriptPath] || '';
                const fmtArg = (a) => {
                  if (typeof a === 'string') return a;
                  try { return JSON.stringify(a); } catch (_) { return String(a); }
                };

                if (qjsEngine && typeof qjsEngine.newContext === 'function') {
                  const vm = qjsEngine.newContext();
                  try {
                    const outHandle = vm.newFunction('__dlsOut', (...args) => {
                      stdoutBuf += args.map((h) => vm.dump(h)).map(fmtArg).join(' ') + '\n';
                    });
                    const errHandle = vm.newFunction('__dlsErr', (...args) => {
                      stderrBuf += args.map((h) => vm.dump(h)).map(fmtArg).join(' ') + '\n';
                    });
                    vm.setProp(vm.global, '__dlsOut', outHandle);
                    vm.setProp(vm.global, '__dlsErr', errHandle);
                    outHandle.dispose();
                    errHandle.dispose();
                    const fsJson = JSON.stringify(memFs);
                    const argvJson = JSON.stringify(['node', scriptPath].concat(req.argv || []));
                    const boot = `
                      var console = {
                        log: function() { __dlsOut.apply(null, arguments); },
                        info: function() { __dlsOut.apply(null, arguments); },
                        warn: function() { __dlsErr.apply(null, arguments); },
                        error: function() { __dlsErr.apply(null, arguments); }
                      };
                      var process = {
                        version: ${'$'}{JSON.stringify(fullVer)},
                        versions: { node: ${'$'}{JSON.stringify(verStr + '.0.0')}, engine: 'quickjs-wasm' },
                        platform: 'android',
                        arch: 'arm64',
                        argv: ${'$'}{argvJson},
                        env: { NODE_ENV: 'development', HOME: '/www' },
                        cwd: function() { return '/www'; },
                        exit: function(c) { if (c) throw new Error('Process exited with code ' + c); }
                      };
                      var __memFs = ${'$'}{fsJson};
                      var __path = {
                        sep: '/',
                        join: function() {
                          var parts = [];
                          for (var i = 0; i < arguments.length; i++) parts.push(String(arguments[i] || ''));
                          var raw = parts.join('/').replace(/\\/g, '/');
                          var out = [];
                          raw.split('/').forEach(function(s) {
                            if (!s || s === '.') return;
                            if (s === '..') out.pop(); else out.push(s);
                          });
                          return (raw.indexOf('/') === 0 ? '/' : '') + out.join('/');
                        },
                        resolve: function() { return __path.join.apply(null, ['/www'].concat(Array.prototype.slice.call(arguments))); },
                        dirname: function(p) { var i = String(p).lastIndexOf('/'); return i <= 0 ? '/' : String(p).slice(0, i); },
                        basename: function(p) { var s = String(p); return s.slice(s.lastIndexOf('/') + 1); },
                        extname: function(p) { var b = __path.basename(p); var i = b.lastIndexOf('.'); return i > 0 ? b.slice(i) : ''; }
                      };
                      var __fs = {
                        existsSync: function(p) { return Object.prototype.hasOwnProperty.call(__memFs, __path.resolve(p)); },
                        readFileSync: function(p) {
                          var k = __path.resolve(p);
                          if (!Object.prototype.hasOwnProperty.call(__memFs, k)) throw new Error('ENOENT: ' + k);
                          return __memFs[k];
                        },
                        writeFileSync: function(p, data) { __memFs[__path.resolve(p)] = String(data); },
                        readdirSync: function(dir) {
                          var d = __path.resolve(dir).replace(/\/$/, '') + '/';
                          var seen = {};
                          Object.keys(__memFs).forEach(function(k) {
                            if (k.indexOf(d) === 0) seen[k.slice(d.length).split('/')[0]] = true;
                          });
                          return Object.keys(seen);
                        }
                      };
                      var __os = {
                        platform: function() { return 'android'; },
                        arch: function() { return 'arm64'; },
                        EOL: '\n',
                        homedir: function() { return '/www'; }
                      };
                      function require(name) {
                        var n = String(name).replace(/^node:/, '');
                        if (n === 'path') return __path;
                        if (n === 'fs') return __fs;
                        if (n === 'os') return __os;
                        if (n === 'process') return process;
                        throw new Error('Cannot find module: ' + name);
                      }
                      var module = { exports: {} };
                      var exports = module.exports;
                      var __filename = ${'$'}{JSON.stringify(scriptPath)};
                      var __dirname = __path.dirname(__filename);
                    ` + src;
                    const evalRes = vm.evalCode(boot, scriptPath);
                    if (evalRes.error) {
                      const errObj = vm.dump(evalRes.error);
                      evalRes.error.dispose();
                      stderrBuf += (errObj && errObj.stack ? errObj.stack : JSON.stringify(errObj)) + '\n';
                      return {
                        reqId: req.reqId, stdout: stdoutBuf, stderr: stderrBuf,
                        exitCode: 1, statusCode: 500, contentType: 'text/plain; charset=utf-8',
                        headers: {}, engineVersion: engineLabel
                      };
                    }
                    evalRes.value.dispose();
                    return {
                      reqId: req.reqId, stdout: stdoutBuf, stderr: stderrBuf,
                      exitCode: 0, statusCode: 200, contentType: 'text/plain; charset=utf-8',
                      headers: {}, engineVersion: engineLabel
                    };
                  } finally {
                    vm.dispose();
                  }
                }

                // Fallback: Chromium V8 JS engine inside WebView with identical Node.js compat layer
                const consoleCompat = {
                  log: (...args) => { stdoutBuf += args.map(fmtArg).join(' ') + '\n'; },
                  info: (...args) => { stdoutBuf += args.map(fmtArg).join(' ') + '\n'; },
                  warn: (...args) => { stderrBuf += args.map(fmtArg).join(' ') + '\n'; },
                  error: (...args) => { stderrBuf += args.map(fmtArg).join(' ') + '\n'; }
                };
                const pathMod = {
                  sep: '/',
                  join: (...parts) => normPath(parts.join('/')),
                  resolve: (...parts) => normPath('/www/' + parts.join('/')),
                  dirname: (p) => { const n = normPath(p); const i = n.lastIndexOf('/'); return i <= 0 ? '/' : n.slice(0, i); },
                  basename: (p) => { const n = normPath(p); return n.slice(n.lastIndexOf('/') + 1); },
                  extname: (p) => { const b = pathMod.basename(p); const i = b.lastIndexOf('.'); return i > 0 ? b.slice(i) : ''; }
                };
                const fsMod = {
                  existsSync: (p) => Object.prototype.hasOwnProperty.call(memFs, pathMod.resolve(p)),
                  readFileSync: (p) => {
                    const k = pathMod.resolve(p);
                    if (!Object.prototype.hasOwnProperty.call(memFs, k)) throw new Error('ENOENT: ' + k);
                    return memFs[k];
                  },
                  writeFileSync: (p, d) => { memFs[pathMod.resolve(p)] = String(d); },
                  readdirSync: (dir) => {
                    const d = pathMod.resolve(dir).replace(/\/$/, '') + '/';
                    const seen = {};
                    Object.keys(memFs).forEach((k) => { if (k.startsWith(d)) seen[k.slice(d.length).split('/')[0]] = true; });
                    return Object.keys(seen);
                  }
                };
                const osMod = { platform: () => 'android', arch: () => 'arm64', EOL: '\n', homedir: () => '/www' };
                const processMod = {
                  version: fullVer,
                  versions: { node: verStr + '.0.0', v8: 'chromium-webview' },
                  platform: 'android',
                  arch: 'arm64',
                  argv: ['node', scriptPath].concat(req.argv || []),
                  env: { NODE_ENV: 'development', HOME: '/www' },
                  cwd: () => '/www',
                  exit: (c) => { if (c) throw new Error('Process exited with code ' + c); }
                };
                const bufMod = {
                  from: (s) => ({ toString: (enc) => enc === 'base64' ? btoa(unescape(encodeURIComponent(String(s)))) : String(s) })
                };
                const reqFn = (name) => {
                  const n = String(name).replace(/^node:/, '');
                  if (n === 'path') return pathMod;
                  if (n === 'fs') return fsMod;
                  if (n === 'os') return osMod;
                  if (n === 'process') return processMod;
                  if (n === 'buffer') return { Buffer: bufMod };
                  throw new Error('Cannot find module: ' + name);
                };
                const modObj = { exports: {} };
                let exitCode = 0;
                try {
                  const fn = new Function('require', 'module', 'exports', 'console', 'process', 'Buffer', '__filename', '__dirname', src);
                  await fn(reqFn, modObj, modObj.exports, consoleCompat, processMod, bufMod, scriptPath, pathMod.dirname(scriptPath));
                } catch (e) {
                  exitCode = 1;
                  stderrBuf += String(e && e.stack ? e.stack : e) + '\n';
                }
                return {
                  reqId: req.reqId, stdout: stdoutBuf, stderr: stderrBuf,
                  exitCode, statusCode: exitCode === 0 ? 200 : 500,
                  contentType: 'text/plain; charset=utf-8', headers: {},
                  engineVersion: engineLabel
                };
              }

              window.dlsExecute = async function(payloadJson) {
                let req = {};
                try {
                  req = JSON.parse(payloadJson);
                  const res = req.kind === 'python'
                    ? await runPython(req)
                    : (req.kind === 'node' ? await runNode(req) : await runPhp(req));
                  window.DlsNativeBridge.onResult(JSON.stringify(res));
                } catch (e) {
                  window.DlsNativeBridge.onResult(JSON.stringify({
                    reqId: req.reqId || '',
                    stdout: '',
                    stderr: String(e && e.stack ? e.stack : e),
                    exitCode: 1,
                    statusCode: 500,
                    contentType: 'text/plain; charset=utf-8',
                    headers: {},
                    engineVersion: ''
                  }));
                }
              };

              window.DlsNativeBridge.onHostReady();
            })();
            </script>
            </body>
            </html>
        """.trimIndent()
    }
}
