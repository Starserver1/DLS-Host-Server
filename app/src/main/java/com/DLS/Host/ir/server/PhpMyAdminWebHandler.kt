package com.DLS.Host.ir.server

import com.DLS.Host.ir.data.DbDatabaseInfo
import com.DLS.Host.ir.data.DbTableInfo
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.ServerConfig
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Collections

/**
 * Full-featured phpMyAdmin-compatible web console served locally at /phpmyadmin
 * backed directly by real multi-database SQLite files (LocalDatabaseManager)
 * with WAMP-style default authentication (root / empty password).
 */
class PhpMyAdminWebHandler(
    private val dbManager: LocalDatabaseManager,
    private val onDatabaseChanged: () -> Unit = {},
    private val getPackageInfo: () -> Pair<Boolean, String> = { false to "Not installed" },
    private val readConfigPhp: () -> String = { "" }
) {
    private val validSessions: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())
    private val random = SecureRandom()

    data class WebResponse(
        val statusCode: Int,
        val contentType: String,
        val body: ByteArray,
        val extraHeaders: Map<String, String> = emptyMap()
    )

    private fun extractSessionCookie(headers: Map<String, String>): String? {
        val cookieHeader = headers["cookie"] ?: return null
        return cookieHeader.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("pma_session=") }
            ?.substringAfter("pma_session=")
            ?.trim()
    }

    private fun isAuthenticated(headers: Map<String, String>, config: ServerConfig): Boolean {
        if (!config.dbAdminRequireLogin) return true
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

    fun handle(
        path: String,
        method: String,
        queryParams: Map<String, String>,
        headers: Map<String, String>,
        bodyText: String,
        config: ServerConfig
    ): WebResponse? {
        if (path == "/phpmyadmin" || path == "/phpmyadmin/") {
            return html(PhpMyAdminHtml.ADMIN_HTML)
        }

        // Auth endpoints (always accessible)
        when {
            path == "/phpmyadmin/api/auth/status" && method == "GET" -> {
                val authed = isAuthenticated(headers, config)
                return json(
                    200,
                    JSONObject()
                        .put("authenticated", authed)
                        .put("requireLogin", config.dbAdminRequireLogin)
                        .put("user", if (authed) config.dbAdminUser else "")
                        .put("isDefaultNoPassword", config.dbAdminPassword.isEmpty())
                        .put("defaultUserHint", config.dbAdminUser)
                )
            }
            path == "/phpmyadmin/api/auth/login" && method == "POST" -> {
                val body = parseJson(bodyText)
                val user = body.optString("username", "").trim()
                val pass = body.optString("password", "")
                val expectedUser = config.dbAdminUser.ifBlank { "root" }
                val expectedPass = config.dbAdminPassword
                return if (user == expectedUser && pass == expectedPass) {
                    val token = createSessionToken()
                    WebResponse(
                        200,
                        "application/json; charset=utf-8",
                        JSONObject().put("ok", true).put("user", user).toString().toByteArray(Charsets.UTF_8),
                        mapOf("Set-Cookie" to "pma_session=$token; Path=/phpmyadmin; HttpOnly; SameSite=Lax")
                    )
                } else {
                    json(
                        401,
                        JSONObject().put("ok", false).put("message", "نام کاربری یا رمز عبور اشتباه است. (پیش‌فرض WAMP: root بدون رمز)")
                    )
                }
            }
            path == "/phpmyadmin/api/auth/logout" && method == "POST" -> {
                extractSessionCookie(headers)?.let { validSessions.remove(it) }
                return WebResponse(
                    200,
                    "application/json; charset=utf-8",
                    JSONObject().put("ok", true).toString().toByteArray(Charsets.UTF_8),
                    mapOf("Set-Cookie" to "pma_session=; Path=/phpmyadmin; Max-Age=0; HttpOnly; SameSite=Lax")
                )
            }
        }

        // Gate all database API routes behind WAMP login session when enabled
        if (path.startsWith("/phpmyadmin/api/") && !isAuthenticated(headers, config)) {
            return json(401, JSONObject().put("isError", true).put("needAuth", true).put("message", "لطفاً ابتدا وارد شوید."))
        }

        return when {
            path == "/phpmyadmin/api/info" && method == "GET" -> {
                val (pkgInstalled, pkgSummary) = getPackageInfo()
                val obj = JSONObject()
                    .put("activeDb", dbManager.getActiveDbName())
                    .put("dbPath", dbManager.getDatabasePathString())
                    .put("sqliteVersion", dbManager.getSqliteVersion())
                    .put("engine", "SQLite 3 + MySQL-Compat Layer (DLS Host)")
                    .put("phpMode", "PHP WASM")
                    .put("officialPackageInstalled", pkgInstalled)
                    .put("officialPackageSummary", pkgSummary)
                    .put("officialPackageSource", com.DLS.Host.ir.data.PhpMyAdminPackageManager.lastUsedSource)
                    .put("databases", buildDatabasesJson(dbManager.listDatabases()))
                    .put("tables", buildTablesJson(dbManager.getTables()))
                json(200, obj)
            }
            path == "/phpmyadmin/api/config-php" && method == "GET" -> {
                val content = readConfigPhp()
                json(
                    200,
                    JSONObject()
                        .put("exists", content.isNotBlank())
                        .put("content", content)
                )
            }
            path == "/phpmyadmin/api/databases" && method == "GET" -> {
                json(
                    200,
                    JSONObject()
                        .put("activeDb", dbManager.getActiveDbName())
                        .put("databases", buildDatabasesJson(dbManager.listDatabases()))
                )
            }
            path == "/phpmyadmin/api/databases/create" && method == "POST" -> {
                val name = parseJson(bodyText).optString("name", "")
                val res = dbManager.createDatabase(name)
                if (res.isSuccess) {
                    onDatabaseChanged()
                    json(200, JSONObject().put("ok", true).put("message", "پایگاه داده '${res.getOrNull()?.name}' ساخته شد.").put("activeDb", dbManager.getActiveDbName()))
                } else {
                    json(400, JSONObject().put("ok", false).put("message", res.exceptionOrNull()?.message ?: "خطا در ساخت دیتابیس"))
                }
            }
            path == "/phpmyadmin/api/databases/switch" && method == "POST" -> {
                val name = parseJson(bodyText).optString("name", "")
                val ok = dbManager.switchDatabase(name)
                if (ok) {
                    onDatabaseChanged()
                    json(200, JSONObject().put("ok", true).put("activeDb", dbManager.getActiveDbName()))
                } else {
                    json(404, JSONObject().put("ok", false).put("message", "پایگاه داده پیدا نشد"))
                }
            }
            path == "/phpmyadmin/api/databases/drop" && method == "POST" -> {
                val name = parseJson(bodyText).optString("name", "")
                val res = dbManager.dropDatabase(name)
                if (res.isSuccess) {
                    onDatabaseChanged()
                    json(200, JSONObject().put("ok", true).put("message", "پایگاه داده '$name' حذف شد.").put("activeDb", dbManager.getActiveDbName()))
                } else {
                    json(400, JSONObject().put("ok", false).put("message", res.exceptionOrNull()?.message ?: "خطا در حذف دیتابیس"))
                }
            }
            path == "/phpmyadmin/api/tables" && method == "GET" -> {
                json(
                    200,
                    JSONObject()
                        .put("activeDb", dbManager.getActiveDbName())
                        .put("tables", buildTablesJson(dbManager.getTables()))
                )
            }
            path == "/phpmyadmin/api/browse" && method == "GET" -> {
                val table = queryParams["table"] ?: ""
                val page = queryParams["page"]?.toIntOrNull() ?: 1
                val limit = queryParams["limit"]?.toIntOrNull() ?: 50
                val searchCol = queryParams["searchCol"] ?: ""
                val searchOp = queryParams["searchOp"] ?: "LIKE"
                val searchVal = queryParams["searchVal"] ?: ""
                val orderBy = queryParams["orderBy"] ?: ""
                val orderDir = queryParams["orderDir"] ?: "ASC"
                val (res, total) = dbManager.browseTable(table, page, limit, searchCol, searchOp, searchVal, orderBy, orderDir)
                val tableMeta = dbManager.getTables().firstOrNull { it.name == table }
                val pkCol = tableMeta?.columns?.firstOrNull { it.isPrimaryKey }?.name ?: ""
                val obj = resultToJson(res)
                    .put("totalRows", total)
                    .put("page", page)
                    .put("limit", limit)
                    .put("pkColumn", pkCol)
                json(if (res.isError) 400 else 200, obj)
            }
            path == "/phpmyadmin/api/row/insert" && method == "POST" -> {
                val body = parseJson(bodyText)
                val table = body.optString("table", "")
                val valuesObj = body.optJSONObject("values") ?: JSONObject()
                val map = mutableMapOf<String, String>()
                valuesObj.keys().forEach { k -> map[k] = valuesObj.optString(k, "") }
                val res = dbManager.insertRow(table, map)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/row/update" && method == "POST" -> {
                val body = parseJson(bodyText)
                val table = body.optString("table", "")
                val pkCol = body.optString("pkColumn", "")
                val pkVal = body.optString("pkValue", "")
                val valuesObj = body.optJSONObject("values") ?: JSONObject()
                val map = mutableMapOf<String, String>()
                valuesObj.keys().forEach { k -> map[k] = valuesObj.optString(k, "") }
                val res = dbManager.updateRowByPk(table, pkCol, pkVal, map)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/row/delete" && method == "POST" -> {
                val body = parseJson(bodyText)
                val table = body.optString("table", "")
                val pkCol = body.optString("pkColumn", "")
                val pkVal = body.optString("pkValue", "")
                val res = dbManager.deleteRowById(table, pkCol, pkVal)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/table/create" && method == "POST" -> {
                val body = parseJson(bodyText)
                val sql = body.optString("sql", "")
                val res = dbManager.executeQuery(sql)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/table/drop" && method == "POST" -> {
                val table = parseJson(bodyText).optString("table", "")
                val res = dbManager.dropTable(table)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/table/truncate" && method == "POST" -> {
                val table = parseJson(bodyText).optString("table", "")
                val res = dbManager.truncateTable(table)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/table/rename" && method == "POST" -> {
                val body = parseJson(bodyText)
                val res = dbManager.renameTable(body.optString("oldName", ""), body.optString("newName", ""))
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/table/add-column" && method == "POST" -> {
                val body = parseJson(bodyText)
                val res = dbManager.addColumn(
                    body.optString("table", ""),
                    body.optString("name", ""),
                    body.optString("type", "TEXT"),
                    body.optString("defaultVal", "")
                )
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/query" && method == "POST" -> {
                val sql = parseJson(bodyText).optString("sql", "")
                val res = dbManager.executeQuery(sql)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/import" && method == "POST" -> {
                val sql = parseJson(bodyText).optString("sql", "")
                val res = dbManager.importSqlScript(sql)
                onDatabaseChanged()
                json(if (res.isError) 400 else 200, resultToJson(res))
            }
            path == "/phpmyadmin/api/export" && method == "GET" -> {
                val format = (queryParams["format"] ?: "sql").lowercase()
                val table = queryParams["table"]?.takeIf { it.isNotBlank() }
                val baseName = table ?: dbManager.getActiveDbName()
                val (mime, ext, content) = when (format) {
                    "json" -> Triple("application/json; charset=utf-8", "json", dbManager.exportJson(table))
                    "csv" -> {
                        val t = table ?: dbManager.getTables().firstOrNull()?.name ?: ""
                        if (t.isEmpty()) Triple("text/plain; charset=utf-8", "txt", "No table selected")
                        else Triple("text/csv; charset=utf-8", "csv", dbManager.exportCsv(t))
                    }
                    else -> Triple("application/sql; charset=utf-8", "sql", dbManager.exportSqlDump(table))
                }
                val downloadHeaders = if (queryParams["download"] == "1") {
                    mapOf("Content-Disposition" to "attachment; filename=\"${baseName}.$ext\"")
                } else emptyMap()
                WebResponse(200, mime, content.toByteArray(Charsets.UTF_8), downloadHeaders)
            }
            else -> null
        }
    }

    private fun buildDatabasesJson(dbs: List<DbDatabaseInfo>): JSONArray {
        val arr = JSONArray()
        dbs.forEach { d ->
            arr.put(
                JSONObject()
                    .put("name", d.name)
                    .put("fileName", d.fileName)
                    .put("sizeBytes", d.sizeBytes)
                    .put("tableCount", d.tableCount)
                    .put("isActive", d.isActive)
            )
        }
        return arr
    }

    private fun buildTablesJson(tables: List<DbTableInfo>): JSONArray {
        val arr = JSONArray()
        tables.forEach { t ->
            val cols = JSONArray()
            t.columns.forEach { c ->
                cols.put(
                    JSONObject()
                        .put("name", c.name)
                        .put("type", c.type)
                        .put("pk", c.isPrimaryKey)
                        .put("notNull", c.notNull)
                )
            }
            arr.put(
                JSONObject()
                    .put("name", t.name)
                    .put("rowCount", t.rowCount)
                    .put("columns", cols)
            )
        }
        return arr
    }

    private fun resultToJson(res: com.DLS.Host.ir.data.DbQueryResult): JSONObject {
        val cols = JSONArray(res.columns)
        val rows = JSONArray()
        res.rows.forEach { r -> rows.put(JSONArray(r)) }
        return JSONObject()
            .put("isError", res.isError)
            .put("message", res.message)
            .put("affectedRows", res.affectedRows)
            .put("executionMs", res.executionMs)
            .put("columns", cols)
            .put("rows", rows)
    }

    private fun parseJson(text: String): JSONObject =
        runCatching { JSONObject(text) }.getOrDefault(JSONObject())

    private fun json(code: Int, obj: JSONObject): WebResponse =
        WebResponse(code, "application/json; charset=utf-8", obj.toString().toByteArray(Charsets.UTF_8))

    private fun html(content: String): WebResponse =
        WebResponse(200, "text/html; charset=utf-8", content.toByteArray(Charsets.UTF_8))
}

