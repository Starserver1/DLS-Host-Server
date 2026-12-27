package com.DLS.Host.ir.server

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume

/**
 * Real embedded JavaScript / Node.js-compatible runtime powered by Android's built-in
 * Chromium V8 engine (headless WebView). Supports real ES2023 JS, async/await, Promise,
 * console.*, process.*, Buffer, require('path'), require('os'), and sandboxed require('fs').
 */
class NodeJsLiteRunner(
    private val context: Context,
    private val webRootDir: File
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null

    data class JsExecutionResult(
        val stdout: String,
        val stderr: String,
        val isError: Boolean
    )

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    suspend fun execute(
        code: String,
        cwdRelative: String = "",
        scriptName: String = "eval"
    ): JsExecutionResult = suspendCancellableCoroutine { cont ->
        mainHandler.post {
            try {
                val wv = webView ?: WebView(context.applicationContext).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                }.also { webView = it }

                val logs = mutableListOf<String>()
                val errs = mutableListOf<String>()
                val fsBridge = NodeFsBridge(webRootDir, cwdRelative)

                val payloadJson = JSONObject.quote(code)
                val cwdJson = JSONObject.quote(
                    "/public_html" + if (cwdRelative.isBlank()) "" else "/$cwdRelative"
                )
                val nameJson = JSONObject.quote(scriptName)
                val platformJson = JSONObject.quote("android")
                val archJson = JSONObject.quote(Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64")

                val bridge = object {
                    @JavascriptInterface
                    fun log(msg: String) {
                        logs.add(msg)
                    }

                    @JavascriptInterface
                    fun error(msg: String) {
                        errs.add(msg)
                    }

                    @JavascriptInterface
                    fun readFile(rel: String): String = fsBridge.readFileSync(rel)

                    @JavascriptInterface
                    fun writeFile(rel: String, content: String): Boolean = fsBridge.writeFileSync(rel, content)

                    @JavascriptInterface
                    fun exists(rel: String): Boolean = fsBridge.existsSync(rel)

                    @JavascriptInterface
                    fun listDir(rel: String): String = fsBridge.readdirSyncJson(rel)

                    @JavascriptInterface
                    fun freeMem(): Long = Runtime.getRuntime().freeMemory()

                    @JavascriptInterface
                    fun totalMem(): Long = Runtime.getRuntime().totalMemory()
                }

                wv.removeJavascriptInterface("__lsNode")
                wv.addJavascriptInterface(bridge, "__lsNode")

                val wrappedJs = """
                    (function() {
                      const _fmt = (a) => {
                        if (a === undefined) return 'undefined';
                        if (a === null) return 'null';
                        if (typeof a === 'object') {
                          try { return JSON.stringify(a, null, 2); } catch(e) { return String(a); }
                        }
                        return String(a);
                      };
                      const console = {
                        log: (...args) => __lsNode.log(args.map(_fmt).join(' ')),
                        info: (...args) => __lsNode.log(args.map(_fmt).join(' ')),
                        warn: (...args) => __lsNode.log('[WARN] ' + args.map(_fmt).join(' ')),
                        error: (...args) => __lsNode.error(args.map(_fmt).join(' ')),
                        table: (obj) => __lsNode.log(_fmt(obj))
                      };
                      const process = {
                        version: 'v20.0.0-embedded-v8',
                        platform: $platformJson,
                        arch: $archJson,
                        argv: ['node', $nameJson],
                        env: { NODE_ENV: 'development', SERVER: 'LocalServer-Android' },
                        cwd: () => $cwdJson,
                        uptime: () => Math.floor(performance.now() / 1000)
                      };
                      const Buffer = {
                        from: (str, enc) => ({
                          toString: (outEnc) => {
                            if (outEnc === 'base64') return btoa(unescape(encodeURIComponent(str)));
                            if (enc === 'base64') return decodeURIComponent(escape(atob(str)));
                            return String(str);
                          },
                          length: String(str).length
                        })
                      };
                      const _modules = {
                        path: {
                          join: (...p) => p.filter(Boolean).join('/').replace(/\/+/g, '/'),
                          basename: (p) => String(p).split('/').pop() || '',
                          dirname: (p) => { const a = String(p).split('/'); a.pop(); return a.join('/') || '/'; },
                          extname: (p) => { const b = String(p).split('/').pop() || ''; const i = b.lastIndexOf('.'); return i > 0 ? b.slice(i) : ''; }
                        },
                        os: {
                          platform: () => $platformJson,
                          arch: () => $archJson,
                          freemem: () => __lsNode.freeMem(),
                          totalmem: () => __lsNode.totalMem(),
                          hostname: () => 'localhost-android'
                        },
                        fs: {
                          readFileSync: (p) => __lsNode.readFile(String(p)),
                          writeFileSync: (p, data) => __lsNode.writeFile(String(p), String(data)),
                          existsSync: (p) => __lsNode.exists(String(p)),
                          readdirSync: (p) => JSON.parse(__lsNode.listDir(String(p || '.')))
                        }
                      };
                      const require = (name) => {
                        const mod = _modules[String(name).replace(/^node:/, '')];
                        if (!mod) throw new Error('Module not found in embedded runtime: ' + name);
                        return mod;
                      };
                      try {
                        const fn = new Function('console', 'process', 'Buffer', 'require', $payloadJson);
                        const ret = fn(console, process, Buffer, require);
                        if (ret !== undefined) console.log(ret);
                        return 'OK';
                      } catch (e) {
                        __lsNode.error(e && e.stack ? e.stack : String(e));
                        return 'ERR';
                      }
                    })();
                """.trimIndent()

                wv.evaluateJavascript(wrappedJs) { result ->
                    if (cont.isActive) {
                        val failed = result?.contains("ERR") == true || errs.isNotEmpty()
                        cont.resume(
                            JsExecutionResult(
                                stdout = logs.joinToString("\n"),
                                stderr = errs.joinToString("\n"),
                                isError = failed
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                if (cont.isActive) {
                    cont.resume(JsExecutionResult("", e.message ?: "JS engine error", true))
                }
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            runCatching { webView?.destroy() }
            webView = null
        }
    }

    private class NodeFsBridge(
        private val root: File,
        private val cwdRelative: String
    ) {
        private fun resolve(path: String): File? {
            val clean = path.trim()
            val candidate = when {
                clean.startsWith("/public_html") -> File(root, clean.removePrefix("/public_html").removePrefix("/"))
                clean.startsWith("/") -> File(root, clean.removePrefix("/"))
                cwdRelative.isBlank() -> File(root, clean)
                else -> File(File(root, cwdRelative), clean)
            }.canonicalFile
            return if (candidate.startsWith(root.canonicalFile)) candidate else null
        }

        fun readFileSync(path: String): String {
            val f = resolve(path) ?: throw SecurityException("Access denied outside public_html")
            return if (f.isFile) f.readText() else throw IllegalArgumentException("File not found: $path")
        }

        fun writeFileSync(path: String, content: String): Boolean {
            val f = resolve(path) ?: return false
            f.parentFile?.mkdirs()
            f.writeText(content)
            return true
        }

        fun existsSync(path: String): Boolean = resolve(path)?.exists() == true

        fun readdirSyncJson(path: String): String {
            val dir = resolve(if (path.isBlank() || path == ".") "" else path) ?: return "[]"
            val arr = JSONArray()
            dir.listFiles()?.sortedBy { it.name }?.forEach { arr.put(it.name) }
            return arr.toString()
        }
    }
}
