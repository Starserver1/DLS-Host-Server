package com.DLS.Host.ir.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

class LocalDatabaseManager(private val context: Context) {

    private val dbDir: File = File(context.filesDir, "databases").apply { mkdirs() }
    private var activeDbName: String = DEFAULT_DB_NAME
    private var activeDb: SQLiteDatabase? = null

    init {
        migrateLegacyDbIfNeeded()
        openOrSwitchInternal(DEFAULT_DB_NAME, seedIfNew = true)
    }

    private fun migrateLegacyDbIfNeeded() {
        val legacy = context.getDatabasePath(LEGACY_DB_NAME)
        val target = File(dbDir, "$DEFAULT_DB_NAME.db")
        if (legacy.exists() && !target.exists()) {
            runCatching { legacy.copyTo(target, overwrite = false) }
        }
    }

    @Synchronized
    fun getActiveDbName(): String = activeDbName

    @Synchronized
    fun getDatabasePathString(): String = File(dbDir, "$activeDbName.db").absolutePath

    @Synchronized
    fun getSqliteVersion(): String {
        return runCatching {
            val db = requireDb()
            db.rawQuery("SELECT sqlite_version()", null).use { c ->
                if (c.moveToFirst()) c.getString(0) ?: "3.x" else "3.x"
            }
        }.getOrDefault("3.x")
    }

    @Synchronized
    fun listDatabases(): List<DbDatabaseInfo> {
        val files = dbDir.listFiles { f -> f.isFile && f.extension.equals("db", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase(Locale.US) } ?: emptyList()

        return files.map { file ->
            val name = file.nameWithoutExtension
            val tableCount = if (name == activeDbName && activeDb?.isOpen == true) {
                countTables(activeDb!!)
            } else {
                runCatching {
                    SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { temp ->
                        countTables(temp)
                    }
                }.getOrDefault(0)
            }
            DbDatabaseInfo(
                name = name,
                fileName = file.name,
                sizeBytes = file.length(),
                tableCount = tableCount,
                isActive = name == activeDbName
            )
        }
    }

    @Synchronized
    fun createDatabase(rawName: String): Result<DbDatabaseInfo> {
        val clean = sanitizeDbName(rawName)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("نام پایگاه داده نامعتبر است."))
        val file = File(dbDir, "$clean.db")
        if (file.exists()) return Result.failure(IllegalArgumentException("پایگاه داده '$clean' از قبل وجود دارد."))

        return runCatching {
            val newDb = SQLiteDatabase.openOrCreateDatabase(file, null)
            newDb.close()
            openOrSwitchInternal(clean, seedIfNew = false)
            DbDatabaseInfo(clean, file.name, file.length(), 0, true)
        }
    }

    @Synchronized
    fun switchDatabase(rawName: String): Boolean {
        val clean = sanitizeDbName(rawName)
        val file = File(dbDir, "$clean.db")
        if (!file.exists()) return false
        openOrSwitchInternal(clean, seedIfNew = false)
        return true
    }

    @Synchronized
    fun dropDatabase(rawName: String): Result<Unit> {
        val clean = sanitizeDbName(rawName)
        if (clean == DEFAULT_DB_NAME) {
            return Result.failure(IllegalArgumentException("پایگاه داده پیش‌فرض قابل حذف نیست."))
        }
        val file = File(dbDir, "$clean.db")
        if (!file.exists()) return Result.failure(IllegalArgumentException("پایگاه داده پیدا نشد."))

        return runCatching {
            if (activeDbName == clean) {
                activeDb?.close()
                activeDb = null
            }
            if (!file.delete()) {
                throw IllegalStateException("خطا در حذف فایل پایگاه داده")
            }
            if (activeDb == null) {
                openOrSwitchInternal(DEFAULT_DB_NAME, seedIfNew = true)
            }
        }
    }

    private fun openOrSwitchInternal(name: String, seedIfNew: Boolean) {
        val file = File(dbDir, "$name.db")
        val isBrandNew = !file.exists() || file.length() == 0L
        runCatching { activeDb?.close() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        activeDbName = name
        activeDb = db
        if (seedIfNew && (isBrandNew || countTables(db) == 0)) {
            seedDefaultTables(db)
        }
    }

    private fun seedDefaultTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS projects (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                path TEXT NOT NULL,
                stack TEXT NOT NULL,
                status TEXT DEFAULT 'active',
                created_at TEXT DEFAULT CURRENT_TIMESTAMP
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE,
                email TEXT NOT NULL,
                role TEXT DEFAULT 'developer'
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS server_notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                content TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            "INSERT OR IGNORE INTO projects (id, name, path, stack, status) VALUES " +
                "(1, 'صفحه اصلی وب', '/public_html', 'HTML / CSS / JS / PHP', 'active')," +
                "(2, 'نمونه کار پورتفولیو', '/public_html/portfolio', 'HTML / CSS', 'active')"
        )
        db.execSQL(
            "INSERT OR IGNORE INTO users (id, username, email, role) VALUES " +
                "(1, 'admin', 'admin@localhost.local', 'admin')," +
                "(2, 'dev', 'dev@localhost.local', 'developer')"
        )
        db.execSQL(
            "INSERT OR IGNORE INTO server_notes (id, title, content) VALUES " +
                "(1, 'راهنمای سریع', 'از مسیر /phpmyadmin برای مدیریت کامل جداول، ویرایش ردیف‌ها و خروجی SQL/CSV/JSON استفاده کنید.')"
        )
    }

    private fun requireDb(): SQLiteDatabase {
        val existing = activeDb
        if (existing != null && existing.isOpen) return existing
        openOrSwitchInternal(activeDbName, seedIfNew = (activeDbName == DEFAULT_DB_NAME))
        return activeDb!!
    }

    private fun countTables(db: SQLiteDatabase): Int {
        return runCatching {
            db.rawQuery(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata'",
                null
            ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        }.getOrDefault(0)
    }

    @Synchronized
    fun getTables(): List<DbTableInfo> {
        val db = requireDb()
        val tables = mutableListOf<DbTableInfo>()
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata' ORDER BY name ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val tableName = cursor.getString(0)
                val rowCount = countRows(db, tableName)
                val columns = getTableColumns(db, tableName)
                tables.add(DbTableInfo(name = tableName, rowCount = rowCount, columns = columns))
            }
        }
        return tables
    }

    private fun countRows(db: SQLiteDatabase, tableName: String): Int {
        val safe = escapeIdentifier(tableName)
        return runCatching {
            db.rawQuery("SELECT COUNT(*) FROM $safe", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }.getOrDefault(0)
    }

    private fun getTableColumns(db: SQLiteDatabase, tableName: String): List<DbColumnInfo> {
        val safe = escapeIdentifier(tableName)
        val cols = mutableListOf<DbColumnInfo>()
        runCatching {
            db.rawQuery("PRAGMA table_info($safe)", null).use { c ->
                while (c.moveToNext()) {
                    cols.add(
                        DbColumnInfo(
                            name = c.getString(1) ?: "",
                            type = c.getString(2)?.ifBlank { "TEXT" } ?: "TEXT",
                            notNull = c.getInt(3) == 1,
                            isPrimaryKey = c.getInt(5) == 1
                        )
                    )
                }
            }
        }
        return cols
    }

    @Synchronized
    fun browseTable(
        tableName: String,
        page: Int = 1,
        pageSize: Int = 50,
        searchCol: String = "",
        searchOp: String = "LIKE",
        searchVal: String = "",
        orderBy: String = "",
        orderDir: String = "ASC"
    ): Pair<DbQueryResult, Int> {
        val db = requireDb()
        val safeTable = escapeIdentifier(tableName)
        val validCols = getTableColumns(db, tableName).map { it.name }.toSet()
        val offset = ((page.coerceAtLeast(1) - 1) * pageSize.coerceIn(1, 200))

        val whereParts = mutableListOf<String>()
        val args = mutableListOf<String>()

        if (searchCol.isNotBlank() && searchVal.isNotBlank() && validCols.contains(searchCol)) {
            val safeCol = escapeIdentifier(searchCol)
            when (searchOp.uppercase(Locale.US)) {
                "=" -> {
                    whereParts.add("$safeCol = ?")
                    args.add(searchVal)
                }
                "!=" -> {
                    whereParts.add("$safeCol != ?")
                    args.add(searchVal)
                }
                ">" -> {
                    whereParts.add("$safeCol > ?")
                    args.add(searchVal)
                }
                "<" -> {
                    whereParts.add("$safeCol < ?")
                    args.add(searchVal)
                }
                else -> {
                    whereParts.add("$safeCol LIKE ?")
                    args.add("%$searchVal%")
                }
            }
        }

        val whereClause = if (whereParts.isNotEmpty()) " WHERE " + whereParts.joinToString(" AND ") else ""
        val orderClause = if (orderBy.isNotBlank() && validCols.contains(orderBy)) {
            val dir = if (orderDir.equals("DESC", ignoreCase = true)) "DESC" else "ASC"
            " ORDER BY ${escapeIdentifier(orderBy)} $dir"
        } else ""

        val totalRows = runCatching {
            db.rawQuery("SELECT COUNT(*) FROM $safeTable$whereClause", args.toTypedArray()).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }.getOrDefault(0)

        val start = SystemClock.elapsedRealtime()
        val res = runCatching {
            db.rawQuery(
                "SELECT * FROM $safeTable$whereClause$orderClause LIMIT $pageSize OFFSET $offset",
                args.toTypedArray()
            ).use { cursor ->
                val cols = cursor.columnNames.toList()
                val rows = mutableListOf<List<String>>()
                while (cursor.moveToNext()) {
                    rows.add(List(cols.size) { i -> if (cursor.isNull(i)) "NULL" else cursor.getString(i) ?: "" })
                }
                val elapsed = SystemClock.elapsedRealtime() - start
                DbQueryResult(
                    columns = cols,
                    rows = rows,
                    executionMs = elapsed,
                    message = "نمایش ${rows.size} از $totalRows ردیف (${elapsed}ms)"
                )
            }
        }.getOrElse { e ->
            DbQueryResult(isError = true, message = e.message ?: "خطا در خواندن جدول")
        }
        return res to totalRows
    }

    @Synchronized
    fun executeQuery(rawSql: String): DbQueryResult {
        val sql = stripSqlComments(rawSql).trim()
        if (sql.isEmpty()) {
            return DbQueryResult(isError = true, message = "کوئری SQL خالی است.")
        }
        val start = SystemClock.elapsedRealtime()
        return try {
            val statements = splitSqlStatements(sql)
            if (statements.size == 1) {
                val singleRaw = statements[0].trim()
                handleMySqlMetaCommand(singleRaw, start)?.let { return it }

                val translated = translateMySqlStatement(singleRaw)
                if (translated.isBlank()) {
                    val elapsed = SystemClock.elapsedRealtime() - start
                    return DbQueryResult(executionMs = elapsed, message = "دستور سازگار با MySQL پردازش شد (${elapsed}ms)")
                }
                val upper = translated.uppercase(Locale.US)
                val returnsRows = upper.startsWith("SELECT") ||
                    upper.startsWith("PRAGMA") ||
                    upper.startsWith("EXPLAIN") ||
                    upper.startsWith("WITH")

                if (returnsRows) {
                    requireDb().rawQuery(translated, null).use { cursor ->
                        val columns = cursor.columnNames.toList()
                        val rows = mutableListOf<List<String>>()
                        val maxRows = 300
                        while (cursor.moveToNext() && rows.size < maxRows) {
                            rows.add(List(columns.size) { i -> if (cursor.isNull(i)) "NULL" else cursor.getString(i) ?: "" })
                        }
                        val elapsed = SystemClock.elapsedRealtime() - start
                        return DbQueryResult(
                            columns = columns,
                            rows = rows,
                            executionMs = elapsed,
                            message = "${rows.size} ردیف دریافت شد (${elapsed}ms)"
                        )
                    }
                }
            }

            var executedCount = 0
            var skippedCompat = 0
            for (stmt in statements) {
                val rawStmt = stmt.trim()
                if (rawStmt.isEmpty()) continue
                val meta = handleMySqlMetaCommand(rawStmt, start)
                if (meta != null) {
                    if (meta.isError) return meta
                    executedCount++
                    continue
                }
                val translated = translateMySqlStatement(rawStmt)
                if (translated.isBlank()) {
                    skippedCompat++
                    continue
                }
                val db = requireDb()
                db.execSQL(translated)
                executedCount++
            }
            val changes = requireDb().rawQuery("SELECT changes()", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            val elapsed = SystemClock.elapsedRealtime() - start
            val compatNote = if (skippedCompat > 0) " • $skippedCompat دستور MySQL رد شد" else ""
            DbQueryResult(
                affectedRows = changes,
                executionMs = elapsed,
                message = "$executedCount دستور اجرا شد$compatNote • $changes تغییر (${elapsed}ms)"
            )
        } catch (e: Exception) {
            val elapsed = SystemClock.elapsedRealtime() - start
            DbQueryResult(
                isError = true,
                executionMs = elapsed,
                message = e.message ?: "خطا در اجرای دستور SQL"
            )
        }
    }

    private fun handleMySqlMetaCommand(rawStmt: String, startMs: Long): DbQueryResult? {
        val clean = rawStmt.trim().trimEnd(';').trim()
        val upper = clean.uppercase(Locale.US)
        val elapsed = { SystemClock.elapsedRealtime() - startMs }

        return when {
            upper == "SHOW DATABASES" || upper == "SHOW SCHEMAS" -> {
                val rows = listDatabases().map { listOf(it.name) }
                DbQueryResult(listOf("Database"), rows, executionMs = elapsed(), message = "${rows.size} پایگاه داده (${elapsed()}ms)")
            }
            upper == "SHOW TABLES" || upper.startsWith("SHOW FULL TABLES") -> {
                val dbName = getActiveDbName()
                val rows = getTables().map { listOf(it.name, "BASE TABLE") }
                val cols = if (upper.startsWith("SHOW FULL")) listOf("Tables_in_$dbName", "Table_type") else listOf("Tables_in_$dbName")
                val outRows = if (upper.startsWith("SHOW FULL")) rows else rows.map { listOf(it[0]) }
                DbQueryResult(cols, outRows, executionMs = elapsed(), message = "${outRows.size} جدول (${elapsed()}ms)")
            }
            upper.startsWith("DESCRIBE ") || upper.startsWith("DESC ") || upper.startsWith("SHOW COLUMNS FROM ") || upper.startsWith("SHOW FIELDS FROM ") -> {
                val tbl = clean.substringAfterLast(' ').trim('`', '"', '\'', ';')
                val safeTbl = sanitizeIdentifier(tbl)
                if (safeTbl.isEmpty()) return DbQueryResult(isError = true, message = "نام جدول نامعتبر است.")
                val rows = mutableListOf<List<String>>()
                requireDb().rawQuery("PRAGMA table_info(${escapeIdentifier(safeTbl)})", null).use { c ->
                    while (c.moveToNext()) {
                        rows.add(
                            listOf(
                                c.getString(1) ?: "",
                                c.getString(2) ?: "TEXT",
                                if (c.getInt(3) == 1) "NO" else "YES",
                                if (c.getInt(5) == 1) "PRI" else "",
                                c.getString(4) ?: "NULL"
                            )
                        )
                    }
                }
                DbQueryResult(listOf("Field", "Type", "Null", "Key", "Default"), rows, executionMs = elapsed(), message = "${rows.size} ستون (${elapsed()}ms)")
            }
            upper.startsWith("SHOW CREATE TABLE ") -> {
                val tbl = sanitizeIdentifier(clean.substringAfterLast(' ').trim('`', '"', '\'', ';'))
                val ddl = requireDb().rawQuery(
                    "SELECT sql FROM sqlite_master WHERE type='table' AND name=?",
                    arrayOf(tbl)
                ).use { c -> if (c.moveToFirst()) c.getString(0) ?: "" else "" }
                if (ddl.isEmpty()) DbQueryResult(isError = true, message = "جدول '$tbl' یافت نشد.")
                else DbQueryResult(listOf("Table", "Create Table"), listOf(listOf(tbl, ddl)), executionMs = elapsed(), message = "ساختار جدول دریافت شد")
            }
            upper == "SELECT VERSION()" || upper == "SELECT @@VERSION" -> {
                val ver = "SQLite ${getSqliteVersion()} (MySQL-Compat Layer by DLS Host)"
                DbQueryResult(listOf("VERSION()"), listOf(listOf(ver)), executionMs = elapsed(), message = ver)
            }
            upper.startsWith("SHOW VARIABLES") -> {
                val rows = listOf(
                    listOf("version", "SQLite ${getSqliteVersion()} (MySQL-Compat)"),
                    listOf("character_set_server", "utf8mb4"),
                    listOf("collation_server", "utf8mb4_unicode_ci"),
                    listOf("port", "local-embedded"),
                    listOf("datadir", getDatabasePathString())
                )
                DbQueryResult(listOf("Variable_name", "Value"), rows, executionMs = elapsed(), message = "متغیرهای سرور")
            }
            upper.startsWith("USE ") -> {
                val dbName = sanitizeDbName(clean.substring(4).trim('`', '"', '\'', ';'))
                if (switchDatabase(dbName)) {
                    DbQueryResult(executionMs = elapsed(), message = "دیتابیس فعال به '$dbName' تغییر کرد.")
                } else {
                    DbQueryResult(isError = true, message = "دیتابیس '$dbName' یافت نشد.")
                }
            }
            upper.startsWith("CREATE DATABASE ") -> {
                val m = Regex("""(?i)^CREATE\s+DATABASE\s+(?:IF\s+NOT\s+EXISTS\s+)?[`"']?([a-zA-Z0-9_-]+)[`"']?""").find(clean)
                val dbName = m?.groupValues?.getOrNull(1) ?: ""
                val res = createDatabase(dbName)
                if (res.isSuccess) DbQueryResult(executionMs = elapsed(), message = "پایگاه داده '$dbName' ساخته شد.")
                else DbQueryResult(isError = true, message = res.exceptionOrNull()?.message ?: "خطا در ساخت پایگاه داده")
            }
            upper.startsWith("DROP DATABASE ") -> {
                val m = Regex("""(?i)^DROP\s+DATABASE\s+(?:IF\s+EXISTS\s+)?[`"']?([a-zA-Z0-9_-]+)[`"']?""").find(clean)
                val dbName = m?.groupValues?.getOrNull(1) ?: ""
                val res = dropDatabase(dbName)
                if (res.isSuccess) DbQueryResult(executionMs = elapsed(), message = "پایگاه داده '$dbName' حذف شد.")
                else DbQueryResult(isError = true, message = res.exceptionOrNull()?.message ?: "خطا در حذف پایگاه داده")
            }
            else -> null
        }
    }

    private fun translateMySqlStatement(rawStmt: String): String {
        val stmt = rawStmt.trim()
        if (stmt.isEmpty()) return ""
        val upper = stmt.uppercase(Locale.US)

        // Ignore MySQL session / lock statements so phpMyAdmin .sql dumps import cleanly
        if (upper.startsWith("SET ") ||
            upper.startsWith("LOCK TABLES") ||
            upper.startsWith("UNLOCK TABLES") ||
            upper == "START TRANSACTION" ||
            upper == "BEGIN" ||
            upper == "COMMIT" ||
            upper == "ROLLBACK" ||
            upper.startsWith("ALTER TABLE") && upper.contains("MODIFY ")
        ) {
            return ""
        }

        // Convert MySQL backticks to SQLite double quotes
        var s = stmt.replace('`', '"')
        s = s.replace(Regex("(?i)\\bINSERT\\s+IGNORE\\s+INTO\\b"), "INSERT OR IGNORE INTO")
        s = s.replace(Regex("(?i)\\bREPLACE\\s+INTO\\b"), "INSERT OR REPLACE INTO")
        s = s.replace(Regex("(?i)\\bNOW\\(\\)"), "datetime('now')")
        s = s.replace(Regex("(?i)\\bCURDATE\\(\\)"), "date('now')")

        if (upper.startsWith("CREATE TABLE")) {
            s = translateCreateTableMySqlToSqlite(s)
        }
        return s.trim()
    }

    private fun translateCreateTableMySqlToSqlite(sql: String): String {
        val openIdx = sql.indexOf('(')
        val closeIdx = sql.lastIndexOf(')')
        if (openIdx <= 0 || closeIdx <= openIdx) return sql

        val header = sql.substring(0, openIdx).trim()
        val body = sql.substring(openIdx + 1, closeIdx)

        val parts = mutableListOf<String>()
        val cur = StringBuilder()
        var depth = 0
        var inSingle = false
        for (i in body.indices) {
            val ch = body[i]
            val prev = if (i > 0) body[i - 1] else '\u0000'
            if (ch == '\'' && prev != '\\') inSingle = !inSingle
            if (!inSingle) {
                if (ch == '(') depth++
                else if (ch == ')') depth--
            }
            if (ch == ',' && depth == 0 && !inSingle) {
                parts.add(cur.toString().trim())
                cur.clear()
            } else {
                cur.append(ch)
            }
        }
        if (cur.isNotBlank()) parts.add(cur.toString().trim())

        // Detect AUTO_INCREMENT column so we can mark it INTEGER PRIMARY KEY AUTOINCREMENT
        var autoIncCol: String? = null
        val cleanedDefs = mutableListOf<String>()

        for (rawPart in parts) {
            val p = rawPart.trim()
            val pu = p.uppercase(Locale.US)
            if (pu.startsWith("KEY ") ||
                pu.startsWith("INDEX ") ||
                pu.startsWith("FULLTEXT ") ||
                pu.startsWith("SPATIAL ") ||
                pu.startsWith("CONSTRAINT ") ||
                pu.startsWith("UNIQUE KEY ") ||
                pu.startsWith("UNIQUE INDEX ")
            ) {
                continue
            }
            if (pu.startsWith("PRIMARY KEY")) {
                val innerCol = p.substringAfter('(').substringBefore(')').trim('"', ' ')
                if (autoIncCol != null && innerCol.equals(autoIncCol, ignoreCase = true)) {
                    continue // Already declared inline as INTEGER PRIMARY KEY AUTOINCREMENT
                }
                cleanedDefs.add(p)
                continue
            }

            var col = p
            val isAutoInc = pu.contains("AUTO_INCREMENT")
            val colName = col.substringBefore(' ').trim('"')

            col = col.replace(Regex("(?i)\\s+UNSIGNED"), "")
            col = col.replace(Regex("(?i)\\s+ZEROFILL"), "")
            col = col.replace(Regex("(?i)\\s+CHARACTER\\s+SET\\s+[a-zA-Z0-9_]+"), "")
            col = col.replace(Regex("(?i)\\s+COLLATE\\s+[a-zA-Z0-9_]+"), "")
            col = col.replace(Regex("(?i)\\s+ON\\s+UPDATE\\s+CURRENT_TIMESTAMP(\\(\\))?"), "")
            col = col.replace(Regex("(?i)\\s+COMMENT\\s+'(?:\\\\.|[^'\\\\])*'"), "")
            col = col.replace(Regex("(?i)\\b(TINYINT|SMALLINT|MEDIUMINT|BIGINT|INT)(\\s*\\(\\d+\\))?"), "INTEGER")
            col = col.replace(Regex("(?i)\\b(VARCHAR|NVARCHAR|CHAR|TINYTEXT|MEDIUMTEXT|LONGTEXT|DATETIME|TIMESTAMP)(\\s*\\(\\d+\\))?"), "TEXT")
            col = col.replace(Regex("(?i)\\bENUM\\s*\\([^)]*\\)"), "TEXT")
            col = col.replace(Regex("(?i)\\b(DOUBLE|FLOAT|DECIMAL)(\\s*\\([0-9,\\s]+\\))?"), "REAL")
            col = col.replace(Regex("(?i)\\b(TINYBLOB|MEDIUMBLOB|LONGBLOB)"), "BLOB")
            col = col.replace(Regex("(?i)\\bDEFAULT\\s+CURRENT_TIMESTAMP(\\(\\))?"), "DEFAULT CURRENT_TIMESTAMP")

            if (isAutoInc) {
                autoIncCol = colName
                col = col.replace(Regex("(?i)\\s+AUTO_INCREMENT"), "")
                col = col.replace(Regex("(?i)\\s+PRIMARY\\s+KEY"), "")
                col = col.replace(Regex("(?i)\\s+NOT\\s+NULL"), "")
                val rest = col.substringAfter(' ', "")
                col = "\"$colName\" INTEGER PRIMARY KEY AUTOINCREMENT"
                if (rest.isNotBlank() && !rest.uppercase(Locale.US).startsWith("INTEGER")) {
                    // keep minimal valid sqlite column definition
                }
            }
            cleanedDefs.add(col.trim())
        }

        // If AUTO_INCREMENT was on a column declared before PRIMARY KEY(col), ensure it's clean
        return "$header (\n  ${cleanedDefs.joinToString(",\n  ")}\n)"
    }

    @Synchronized
    fun importSqlScript(rawSql: String): DbQueryResult = executeQuery(rawSql)

    @Synchronized
    fun insertRow(tableName: String, values: Map<String, String>): DbQueryResult {
        val start = SystemClock.elapsedRealtime()
        return try {
            val cv = ContentValues()
            values.forEach { (k, v) ->
                if (v.isNotEmpty() && v != "NULL") cv.put(k, v)
            }
            val rowId = requireDb().insertOrThrow(escapeIdentifier(tableName), null, cv)
            val elapsed = SystemClock.elapsedRealtime() - start
            DbQueryResult(
                affectedRows = 1,
                executionMs = elapsed,
                message = "ردیف جدید با شناسه #$rowId اضافه شد (${elapsed}ms)."
            )
        } catch (e: Exception) {
            DbQueryResult(isError = true, message = e.message ?: "خطا در افزودن ردیف")
        }
    }

    @Synchronized
    fun updateRowByPk(
        tableName: String,
        pkColumn: String,
        pkValue: String,
        values: Map<String, String>
    ): DbQueryResult {
        val start = SystemClock.elapsedRealtime()
        return try {
            val cv = ContentValues()
            values.forEach { (k, v) ->
                if (v == "NULL") cv.putNull(k) else cv.put(k, v)
            }
            val count = requireDb().update(
                escapeIdentifier(tableName),
                cv,
                "${escapeIdentifier(pkColumn)} = ?",
                arrayOf(pkValue)
            )
            val elapsed = SystemClock.elapsedRealtime() - start
            DbQueryResult(
                affectedRows = count,
                executionMs = elapsed,
                message = "$count ردیف ویرایش شد (${elapsed}ms)."
            )
        } catch (e: Exception) {
            DbQueryResult(isError = true, message = e.message ?: "خطا در ویرایش ردیف")
        }
    }

    @Synchronized
    fun deleteRowById(tableName: String, pkColumn: String, pkValue: String): DbQueryResult {
        return try {
            val count = requireDb().delete(
                escapeIdentifier(tableName),
                "${escapeIdentifier(pkColumn)} = ?",
                arrayOf(pkValue)
            )
            DbQueryResult(affectedRows = count, message = "$count ردیف حذف شد.")
        } catch (e: Exception) {
            DbQueryResult(isError = true, message = e.message ?: "خطا در حذف ردیف")
        }
    }

    @Synchronized
    fun truncateTable(tableName: String): DbQueryResult {
        return executeQuery("DELETE FROM ${escapeIdentifier(tableName)}")
    }

    @Synchronized
    fun renameTable(oldName: String, newName: String): DbQueryResult {
        val cleanNew = sanitizeIdentifier(newName)
        if (cleanNew.isEmpty()) return DbQueryResult(isError = true, message = "نام جدول جدید نامعتبر است.")
        return executeQuery("ALTER TABLE ${escapeIdentifier(oldName)} RENAME TO ${escapeIdentifier(cleanNew)}")
    }

    @Synchronized
    fun addColumn(tableName: String, colName: String, colType: String, defaultVal: String): DbQueryResult {
        val cleanCol = sanitizeIdentifier(colName)
        if (cleanCol.isEmpty()) return DbQueryResult(isError = true, message = "نام ستون نامعتبر است.")
        val safeType = colType.uppercase(Locale.US).takeIf {
            it in setOf("TEXT", "INTEGER", "REAL", "BLOB", "NUMERIC")
        } ?: "TEXT"
        val defClause = if (defaultVal.isNotBlank()) " DEFAULT '${defaultVal.replace("'", "''")}'" else ""
        return executeQuery("ALTER TABLE ${escapeIdentifier(tableName)} ADD COLUMN ${escapeIdentifier(cleanCol)} $safeType$defClause")
    }

    @Synchronized
    fun dropTable(tableName: String): DbQueryResult {
        return executeQuery("DROP TABLE IF EXISTS ${escapeIdentifier(tableName)}")
    }

    @Synchronized
    fun exportSqlDump(singleTable: String? = null): String {
        val sb = StringBuilder()
        sb.appendLine("-- LocalServer phpMyAdmin SQL Dump")
        sb.appendLine("-- Database: $activeDbName.db")
        sb.appendLine("-- SQLite Version: ${getSqliteVersion()}")
        sb.appendLine()
        val db = requireDb()
        val whereTable = if (!singleTable.isNullOrBlank()) {
            " AND name = '${singleTable.replace("'", "''")}'"
        } else ""
        db.rawQuery(
            "SELECT name, sql FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name != 'android_metadata'$whereTable ORDER BY name",
            null
        ).use { tables ->
            while (tables.moveToNext()) {
                val name = tables.getString(0)
                val createSql = tables.getString(1) ?: continue
                sb.appendLine("$createSql;")
                val safe = escapeIdentifier(name)
                db.rawQuery("SELECT * FROM $safe", null).use { rows ->
                    val cols = rows.columnNames
                    while (rows.moveToNext()) {
                        val vals = List(cols.size) { i ->
                            if (rows.isNull(i)) "NULL"
                            else "'" + (rows.getString(i) ?: "").replace("'", "''") + "'"
                        }.joinToString(", ")
                        sb.appendLine("INSERT INTO $safe (${cols.joinToString(", ") { escapeIdentifier(it) }}) VALUES ($vals);")
                    }
                }
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    @Synchronized
    fun exportJson(singleTable: String? = null): String {
        val root = JSONObject()
        root.put("database", activeDbName)
        root.put("engine", "SQLite ${getSqliteVersion()}")
        val tablesObj = JSONObject()
        val targetTables = getTables().filter { singleTable.isNullOrBlank() || it.name == singleTable }
        val db = requireDb()
        targetTables.forEach { t ->
            val arr = JSONArray()
            db.rawQuery("SELECT * FROM ${escapeIdentifier(t.name)}", null).use { c ->
                val cols = c.columnNames
                while (c.moveToNext()) {
                    val rowObj = JSONObject()
                    cols.forEachIndexed { idx, col ->
                        if (c.isNull(idx)) rowObj.put(col, JSONObject.NULL) else rowObj.put(col, c.getString(idx))
                    }
                    arr.put(rowObj)
                }
            }
            tablesObj.put(t.name, arr)
        }
        root.put("tables", tablesObj)
        return root.toString(2)
    }

    @Synchronized
    fun exportCsv(tableName: String): String {
        val db = requireDb()
        val sb = StringBuilder()
        db.rawQuery("SELECT * FROM ${escapeIdentifier(tableName)}", null).use { c ->
            val cols = c.columnNames
            sb.appendLine(cols.joinToString(",") { csvEscape(it) })
            while (c.moveToNext()) {
                val vals = List(cols.size) { idx ->
                    if (c.isNull(idx)) "" else csvEscape(c.getString(idx) ?: "")
                }
                sb.appendLine(vals.joinToString(","))
            }
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) "\"$escaped\"" else escaped
    }

    private fun stripSqlComments(sql: String): String {
        val withoutBlock = sql.replace(Regex("/\\*[\\s\\S]*?\\*/"), " ")
        return withoutBlock.lines()
            .filterNot {
                val t = it.trimStart()
                t.startsWith("--") || t.startsWith("#")
            }
            .joinToString("\n")
    }

    private fun splitSqlStatements(sql: String): List<String> {
        val list = mutableListOf<String>()
        val cur = StringBuilder()
        var inSingle = false
        var inDouble = false
        for (i in sql.indices) {
            val ch = sql[i]
            val prev = if (i > 0) sql[i - 1] else '\u0000'
            if (ch == '\'' && !inDouble && prev != '\\') inSingle = !inSingle
            else if (ch == '"' && !inSingle && prev != '\\') inDouble = !inDouble
            if (ch == ';' && !inSingle && !inDouble) {
                if (cur.isNotBlank()) list.add(cur.toString())
                cur.clear()
            } else {
                cur.append(ch)
            }
        }
        if (cur.isNotBlank()) list.add(cur.toString())
        return list
    }

    private fun sanitizeDbName(raw: String): String =
        raw.trim().removeSuffix(".db").replace(Regex("[^a-zA-Z0-9_-]"), "").take(32)

    private fun sanitizeIdentifier(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_]"), "").take(48)

    private fun escapeIdentifier(identifier: String): String =
        "\"" + identifier.replace("\"", "\"\"") + "\""

    @Synchronized
    fun closeAll() {
        runCatching { activeDb?.close() }
        activeDb = null
    }

    companion object {
        const val DEFAULT_DB_NAME = "wamp_local"
        private const val LEGACY_DB_NAME = "wamp_local.db"
    }
}
