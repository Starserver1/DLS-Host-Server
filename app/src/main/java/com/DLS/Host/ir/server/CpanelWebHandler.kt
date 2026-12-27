package com.DLS.Host.ir.server

import android.app.ActivityManager
import android.content.Context
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.RealRuntimeManager
import com.DLS.Host.ir.data.RuntimeKind
import com.DLS.Host.ir.data.RuntimeStatus
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.VirtualHost
import com.DLS.Host.ir.utils.ProjectEnvManager
import com.DLS.Host.ir.utils.ProjectRuntimeConfig
import com.DLS.Host.ir.utils.RequestInspectorBuffer
import com.DLS.Host.ir.utils.ZipUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.Collections
import java.util.UUID

/**
 * Backend handler for the built-in Web cPanel served at /cpanel and its /cpanel/api endpoints.
 * Works locally, on LAN, and over the Public Tunnel URL when published online.
 */
class CpanelWebHandler(
    private val appContext: Context,
    private val baseWebRoot: File,
    private val dbManager: LocalDatabaseManager,
    private val runtimeManager: RealRuntimeManager,
    private val getVirtualHosts: () -> List<VirtualHost>,
    private val saveVirtualHosts: (List<VirtualHost>) -> Unit,
    private val getLogs: () -> List<com.DLS.Host.ir.data.LogEntry>,
    private val getStats: () -> Pair<Long, Long>,
    private val getPublicUrl: () -> String,
    private val onUpdateConfig: ((ServerConfig) -> ServerConfig) -> Unit,
    private val onFileChanged: () -> Unit
) {
    private val validSessions: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val random = SecureRandom()

    private fun extractSessionCookie(headers: Map<String, String>): String? {
        val cookieHeader = headers["cookie"] ?: return null
        return cookieHeader.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("cpanel_session=") }
            ?.substringAfter("cpanel_session=")
            ?.trim()
    }

    private fun isAuthenticated(headers: Map<String, String>, config: ServerConfig): Boolean {
        if (!config.cpanelRequireLogin) return true
        val token = extractSessionCookie(headers) ?: return false
        return validSessions.contains(token)
    }

    private fun createSessionToken(): String {
        val bytes = ByteArray(24)
        random.nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        validSessions.add(token)
        return token
    }

    private fun resolveSafe(relative: String): File? {
        val clean = relative.trim().trimStart('/').replace('\\', '/')
        val root = baseWebRoot.canonicalFile
        val target = if (clean.isEmpty()) root else File(root, clean).canonicalFile
        return if (target == root || target.path.startsWith(root.path + File.separator)) target else null
    }

    private fun getActiveProjectDir(config: ServerConfig): File {
        val sub = config.activeProjectSubdir.trim().trim('/')
        if (sub.isEmpty()) return baseWebRoot.canonicalFile
        val cand = File(baseWebRoot, sub).canonicalFile
        return if (cand.startsWith(baseWebRoot.canonicalFile) && cand.isDirectory) cand else baseWebRoot.canonicalFile
    }

    fun handle(
        path: String,
        method: String,
        queryParams: Map<String, String>,
        headers: Map<String, String>,
        bodyText: String,
        config: ServerConfig
    ): PhpMyAdminWebHandler.WebResponse? {
        if (path == "/cpanel" || path == "/cpanel/") {
            return html(CpanelHtml.HTML)
        }

        // Auth endpoints
        when {
            path == "/cpanel/api/auth/status" && method == "GET" -> {
                val authed = isAuthenticated(headers, config)
                return json(
                    200,
                    JSONObject()
                        .put("authenticated", authed)
                        .put("requireLogin", config.cpanelRequireLogin)
                        .put("defaultUserHint", config.cpanelUser.ifBlank { "admin" })
                )
            }
            path == "/cpanel/api/auth/login" && method == "POST" -> {
                val body = parseJson(bodyText)
                val user = body.optString("username", "").trim()
                val pass = body.optString("password", "")
                val expectedUser = config.cpanelUser.ifBlank { "admin" }
                val expectedPass = config.cpanelPassword
                return if (user == expectedUser && pass == expectedPass) {
                    val token = createSessionToken()
                    PhpMyAdminWebHandler.WebResponse(
                        200,
                        "application/json; charset=utf-8",
                        JSONObject().put("ok", true).put("user", user).toString().toByteArray(Charsets.UTF_8),
                        mapOf("Set-Cookie" to "cpanel_session=$token; Path=/cpanel; HttpOnly; SameSite=Lax")
                    )
                } else {
                    json(401, JSONObject().put("ok", false).put("message", "نام کاربری یا رمز عبور اشتباه است."))
                }
            }
            path == "/cpanel/api/auth/logout" && method == "POST" -> {
                extractSessionCookie(headers)?.let { validSessions.remove(it) }
                return PhpMyAdminWebHandler.WebResponse(
                    200,
                    "application/json; charset=utf-8",
                    JSONObject().put("ok", true).toString().toByteArray(Charsets.UTF_8),
                    mapOf("Set-Cookie" to "cpanel_session=; Path=/cpanel; Max-Age=0; HttpOnly; SameSite=Lax")
                )
            }
        }

        if (path.startsWith("/cpanel/api/") && !isAuthenticated(headers, config)) {
            return json(401, JSONObject().put("needAuth", true).put("message", "لطفاً وارد سی‌پنل شوید."))
        }

        return when {
            path == "/cpanel/api/overview" && method == "GET" -> {
                val (totalReq, totalBytes) = getStats()
                val root = baseWebRoot.canonicalFile
                var fileCount = 0
                var dirBytes = 0L
                root.walkTopDown().forEach {
                    if (it.isFile) {
                        fileCount++
                        dirBytes += it.length()
                    }
                }
                val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val mem = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mem)
                val ramTotalMb = mem.totalMem / (1024 * 1024)
                val ramUsedMb = (mem.totalMem - mem.availMem) / (1024 * 1024)
                val projDir = getActiveProjectDir(config)
                val binding = ProjectRuntimeConfig.read(projDir)

                json(
                    200,
                    JSONObject()
                        .put("port", config.port)
                        .put("activeProject", config.activeProjectSubdir)
                        .put("publicUrl", getPublicUrl())
                        .put("fileCount", fileCount)
                        .put("webRootBytes", dirBytes)
                        .put("ramUsedMb", ramUsedMb)
                        .put("ramTotalMb", ramTotalMb)
                        .put("totalRequests", totalReq)
                        .put("totalBytesSent", totalBytes)
                        .put("phpVersion", binding.phpVersion.ifBlank { config.activePhpRuntimeVersion })
                        .put("pythonVersion", binding.pythonVersion.ifBlank { config.activePythonRuntimeVersion })
                        .put("nodeVersion", binding.nodeVersion.ifBlank { config.activeNodeRuntimeVersion })
                        .put("activeDb", dbManager.getActiveDbName())
                )
            }

            path == "/cpanel/api/files" && method == "GET" -> {
                val rel = queryParams["dir"].orEmpty().trim().trim('/')
                val dir = resolveSafe(rel)
                if (dir == null || !dir.isDirectory) {
                    json(400, JSONObject().put("message", "پوشه معتبر نیست"))
                } else {
                    val root = baseWebRoot.canonicalFile
                    val items = JSONArray()
                    dir.listFiles()
                        ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                        ?.forEach { f ->
                            val itemRel = f.canonicalFile.relativeTo(root).path.replace('\\', '/')
                            items.put(
                                JSONObject()
                                    .put("name", f.name)
                                    .put("path", itemRel)
                                    .put("isDir", f.isDirectory)
                                    .put("size", if (f.isDirectory) 0L else f.length())
                                    .put("ext", f.extension.lowercase())
                            )
                        }
                    json(200, JSONObject().put("dir", rel).put("items", items))
                }
            }

            path == "/cpanel/api/files/read" && method == "GET" -> {
                val file = resolveSafe(queryParams["path"].orEmpty())
                if (file == null || !file.isFile) {
                    json(404, JSONObject().put("message", "فایل یافت نشد"))
                } else if (file.length() > 1_500_000L) {
                    json(400, JSONObject().put("message", "حجم فایل برای ویرایشگر وب زیاد است (بیش از 1.5MB)"))
                } else {
                    json(200, JSONObject().put("path", queryParams["path"]).put("content", file.readText(Charsets.UTF_8)))
                }
            }

            path == "/cpanel/api/files/write" && method == "POST" -> {
                val body = parseJson(bodyText)
                val file = resolveSafe(body.optString("path", ""))
                if (file == null || file == baseWebRoot.canonicalFile) {
                    json(400, JSONObject().put("message", "مسیر فایل معتبر نیست"))
                } else {
                    file.parentFile?.mkdirs()
                    file.writeText(body.optString("content", ""), Charsets.UTF_8)
                    onFileChanged()
                    json(200, JSONObject().put("ok", true))
                }
            }

            path == "/cpanel/api/files/mkdir" && method == "POST" -> {
                val body = parseJson(bodyText)
                val dir = resolveSafe(body.optString("path", ""))
                if (dir == null) json(400, JSONObject().put("message", "مسیر نامعتبر"))
                else {
                    dir.mkdirs()
                    onFileChanged()
                    json(200, JSONObject().put("ok", true))
                }
            }

            path == "/cpanel/api/files/delete" && method == "POST" -> {
                val body = parseJson(bodyText)
                val target = resolveSafe(body.optString("path", ""))
                if (target == null || target == baseWebRoot.canonicalFile || !target.exists()) {
                    json(400, JSONObject().put("message", "فایل یا پوشه معتبر نیست"))
                } else {
                    target.deleteRecursively()
                    onFileChanged()
                    json(200, JSONObject().put("ok", true))
                }
            }

            path == "/cpanel/api/files/zip" && method == "POST" -> {
                val body = parseJson(bodyText)
                val target = resolveSafe(body.optString("path", ""))
                if (target == null || !target.exists()) {
                    json(404, JSONObject().put("message", "یافت نشد"))
                } else {
                    val zipFile = File(target.parentFile, "${target.name}.zip")
                    val res = ZipUtils.compressToZip(target, zipFile)
                    if (res.isSuccess) {
                        onFileChanged()
                        val rel = zipFile.canonicalFile.relativeTo(baseWebRoot.canonicalFile).path.replace('\\', '/')
                        json(200, JSONObject().put("ok", true).put("zipPath", rel).put("count", res.getOrDefault(0)))
                    } else {
                        json(500, JSONObject().put("message", res.exceptionOrNull()?.message ?: "ZIP failed"))
                    }
                }
            }

            path == "/cpanel/api/files/unzip" && method == "POST" -> {
                val body = parseJson(bodyText)
                val zipFile = resolveSafe(body.optString("path", ""))
                if (zipFile == null || !zipFile.isFile) {
                    json(404, JSONObject().put("message", "فایل ZIP یافت نشد"))
                } else {
                    val dest = zipFile.parentFile ?: baseWebRoot.canonicalFile
                    val res = ZipUtils.extractZip(zipFile, dest)
                    if (res.isSuccess) {
                        onFileChanged()
                        json(200, JSONObject().put("ok", true).put("count", res.getOrDefault(0)))
                    } else {
                        json(500, JSONObject().put("message", res.exceptionOrNull()?.message ?: "Extract failed"))
                    }
                }
            }

            path == "/cpanel/api/vhosts" && method == "GET" -> {
                val arr = JSONArray()
                getVirtualHosts().forEach { v ->
                    arr.put(
                        JSONObject()
                            .put("id", v.id)
                            .put("domain", v.domain)
                            .put("folder", v.folder)
                            .put("enabled", v.enabled)
                    )
                }
                json(200, JSONObject().put("items", arr))
            }

            path == "/cpanel/api/vhosts/add" && method == "POST" -> {
                val body = parseJson(bodyText)
                val domain = com.DLS.Host.ir.remote.RemoteParsing.normalizeDomain(body.optString("domain", ""))
                val folder = body.optString("folder", "").trim().trim('/')
                if (domain.isNotBlank()) {
                    val list = getVirtualHosts() + VirtualHost(
                        id = UUID.randomUUID().toString(),
                        domain = domain,
                        folder = folder
                    )
                    saveVirtualHosts(list)
                }
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/vhosts/toggle" && method == "POST" -> {
                val id = parseJson(bodyText).optString("id", "")
                saveVirtualHosts(getVirtualHosts().map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/vhosts/delete" && method == "POST" -> {
                val id = parseJson(bodyText).optString("id", "")
                saveVirtualHosts(getVirtualHosts().filterNot { it.id == id })
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/runtimes" && method == "GET" -> {
                val groups = JSONObject()
                listOf("php", "python", "node", "phpmyadmin").forEach { key ->
                    val arr = JSONArray()
                    runtimeManager.getCatalog().filter { it.groupKey == key }.forEach { spec ->
                        val state = runtimeManager.inspectDiskState(spec)
                        val installed = state.status == RuntimeStatus.INSTALLED || state.status == RuntimeStatus.TESTED_OK
                        arr.put(JSONObject().put("version", spec.version).put("installed", installed))
                    }
                    groups.put(key, arr)
                }
                val active = JSONObject()
                    .put("php", config.activePhpRuntimeVersion)
                    .put("python", config.activePythonRuntimeVersion)
                    .put("node", config.activeNodeRuntimeVersion)
                    .put("phpmyadmin", config.activePhpMyAdminVersion)
                json(200, JSONObject().put("groups", groups).put("active", active))
            }

            path == "/cpanel/api/runtimes/activate" && method == "POST" -> {
                val body = parseJson(bodyText)
                val group = body.optString("group", "")
                val version = body.optString("version", "")
                val kind = when (group) {
                    "php" -> RuntimeKind.PHP
                    "python" -> RuntimeKind.PYTHON
                    "node" -> RuntimeKind.NODEJS
                    "phpmyadmin" -> RuntimeKind.PHPMYADMIN
                    else -> null
                }
                val spec = kind?.let { runtimeManager.findSpecByVersion(it, version) }
                val installed = spec?.let {
                    val s = runtimeManager.inspectDiskState(it).status
                    s == RuntimeStatus.INSTALLED || s == RuntimeStatus.TESTED_OK
                } == true
                if (!installed) {
                    json(400, JSONObject().put("message", "این نسخه هنوز دانلود نشده است."))
                } else {
                    onUpdateConfig {
                        when (group) {
                            "php" -> it.copy(activePhpRuntimeVersion = version)
                            "python" -> it.copy(activePythonRuntimeVersion = version)
                            "node" -> it.copy(activeNodeRuntimeVersion = version)
                            "phpmyadmin" -> it.copy(activePhpMyAdminVersion = version)
                            else -> it
                        }
                    }
                    json(200, JSONObject().put("ok", true))
                }
            }

            path == "/cpanel/api/env" && method == "GET" -> {
                val projDir = getActiveProjectDir(config)
                val b = ProjectRuntimeConfig.read(projDir)
                json(
                    200,
                    JSONObject()
                        .put("project", config.activeProjectSubdir)
                        .put("raw", ProjectEnvManager.readRaw(projDir))
                        .put(
                            "binding",
                            JSONObject()
                                .put("phpVersion", b.phpVersion)
                                .put("pythonVersion", b.pythonVersion)
                                .put("nodeVersion", b.nodeVersion)
                        )
                )
            }

            path == "/cpanel/api/env" && method == "POST" -> {
                val raw = parseJson(bodyText).optString("raw", "")
                ProjectEnvManager.writeRaw(getActiveProjectDir(config), raw)
                onFileChanged()
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/project-runtime" && method == "POST" -> {
                val body = parseJson(bodyText)
                ProjectRuntimeConfig.write(
                    getActiveProjectDir(config),
                    ProjectRuntimeConfig.Binding(
                        phpVersion = body.optString("phpVersion", ""),
                        pythonVersion = body.optString("pythonVersion", ""),
                        nodeVersion = body.optString("nodeVersion", "")
                    )
                )
                onFileChanged()
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/databases" && method == "GET" -> {
                val arr = JSONArray()
                dbManager.listDatabases().forEach { d ->
                    arr.put(
                        JSONObject()
                            .put("name", d.name)
                            .put("tableCount", d.tableCount)
                            .put("sizeBytes", d.sizeBytes)
                            .put("isActive", d.isActive)
                    )
                }
                json(
                    200,
                    JSONObject()
                        .put("activeDb", dbManager.getActiveDbName())
                        .put("sqliteVersion", dbManager.getSqliteVersion())
                        .put("items", arr)
                )
            }

            path == "/cpanel/api/inspector" && method == "GET" -> {
                val arr = JSONArray()
                RequestInspectorBuffer.snapshot().forEach { r ->
                    val hdrs = JSONObject()
                    r.headers.forEach { (k, v) -> hdrs.put(k, v) }
                    arr.put(
                        JSONObject()
                            .put("id", r.id)
                            .put("timestamp", r.timestamp)
                            .put("method", r.method)
                            .put("path", r.path)
                            .put("query", r.query)
                            .put("headers", hdrs)
                            .put("body", r.body)
                            .put("statusCode", r.statusCode)
                            .put("durationMs", r.durationMs)
                            .put("clientIp", r.clientIp)
                    )
                }
                json(200, JSONObject().put("items", arr))
            }

            path == "/cpanel/api/inspector/clear" && method == "POST" -> {
                RequestInspectorBuffer.clear()
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/logs" && method == "GET" -> {
                val arr = JSONArray()
                getLogs().take(100).forEach { l ->
                    arr.put(
                        JSONObject()
                            .put("timestamp", l.timestamp)
                            .put("method", l.method)
                            .put("path", l.path)
                            .put("statusCode", l.statusCode)
                            .put("durationMs", l.durationMs)
                            .put("note", l.note)
                    )
                }
                json(200, JSONObject().put("items", arr))
            }

            path == "/cpanel/api/settings" && method == "GET" -> {
                json(
                    200,
                    JSONObject()
                        .put("liveReloadEnabled", config.liveReloadEnabled)
                        .put("corsEnabled", config.corsEnabled)
                        .put("spaFallback", config.spaFallback)
                        .put("directoryListing", config.directoryListing)
                        .put("phpLiteEnabled", config.phpLiteEnabled)
                        .put("phpMyAdminEnabled", config.phpMyAdminEnabled)
                )
            }

            path == "/cpanel/api/settings" && method == "POST" -> {
                val body = parseJson(bodyText)
                onUpdateConfig { cur ->
                    cur.copy(
                        liveReloadEnabled = if (body.has("liveReloadEnabled")) body.optBoolean("liveReloadEnabled") else cur.liveReloadEnabled,
                        corsEnabled = if (body.has("corsEnabled")) body.optBoolean("corsEnabled") else cur.corsEnabled,
                        spaFallback = if (body.has("spaFallback")) body.optBoolean("spaFallback") else cur.spaFallback,
                        directoryListing = if (body.has("directoryListing")) body.optBoolean("directoryListing") else cur.directoryListing,
                        phpLiteEnabled = if (body.has("phpLiteEnabled")) body.optBoolean("phpLiteEnabled") else cur.phpLiteEnabled,
                        phpMyAdminEnabled = if (body.has("phpMyAdminEnabled")) body.optBoolean("phpMyAdminEnabled") else cur.phpMyAdminEnabled
                    )
                }
                json(200, JSONObject().put("ok", true))
            }

            path == "/cpanel/api/backup/zip" && method == "GET" -> {
                val bytes = ZipUtils.compressToBytes(getActiveProjectDir(config))
                val name = (config.activeProjectSubdir.ifBlank { "dls_public_html" }).replace(Regex("[^a-zA-Z0-9_-]"), "_")
                PhpMyAdminWebHandler.WebResponse(
                    200,
                    "application/zip",
                    bytes,
                    mapOf("Content-Disposition" to "attachment; filename=\"${name}_backup.zip\"")
                )
            }

            path == "/cpanel/api/backup/sql" && method == "GET" -> {
                val sql = dbManager.exportSqlDump().toByteArray(Charsets.UTF_8)
                val dbName = dbManager.getActiveDbName().replace(Regex("[^a-zA-Z0-9_-]"), "_")
                PhpMyAdminWebHandler.WebResponse(
                    200,
                    "application/sql; charset=utf-8",
                    sql,
                    mapOf("Content-Disposition" to "attachment; filename=\"${dbName}.sql\"")
                )
            }

            else -> json(404, JSONObject().put("message", "API not found"))
        }
    }

    private fun html(content: String): PhpMyAdminWebHandler.WebResponse =
        PhpMyAdminWebHandler.WebResponse(200, "text/html; charset=utf-8", content.toByteArray(Charsets.UTF_8))

    private fun json(code: Int, obj: JSONObject): PhpMyAdminWebHandler.WebResponse =
        PhpMyAdminWebHandler.WebResponse(code, "application/json; charset=utf-8", obj.toString().toByteArray(Charsets.UTF_8))

    private fun parseJson(text: String): JSONObject =
        runCatching { if (text.isBlank()) JSONObject() else JSONObject(text) }.getOrDefault(JSONObject())
}
