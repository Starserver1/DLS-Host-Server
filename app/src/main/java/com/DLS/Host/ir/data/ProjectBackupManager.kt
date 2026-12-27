package com.DLS.Host.ir.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * SAF-based ZIP backup and restore for web projects + optional SQLite SQL dump.
 * Enforces Zip Slip protection and blocks native binary extensions per Play DCL policy.
 */
object ProjectBackupManager {

    data class BackupResult(
        val fileCount: Int,
        val bytesCount: Long,
        val includedDatabase: Boolean
    )

    private val blockedExtensions = setOf(
        "apk", "dex", "so", "exe", "dll", "msi", "bat", "elf", "pyd", "dylib", "class", "jar"
    )

    private const val DB_DUMP_ENTRY = "_database_dump.sql"

    suspend fun exportProjectToZip(
        context: Context,
        webRootDir: File,
        dbManager: LocalDatabaseManager,
        projectSubdir: String,
        includeDatabaseDump: Boolean,
        destUri: Uri
    ): Result<BackupResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanSub = projectSubdir.trim().trim('/')
            val sourceDir = if (cleanSub.isEmpty()) webRootDir.canonicalFile
            else File(webRootDir, cleanSub).canonicalFile
            require(sourceDir.startsWith(webRootDir.canonicalFile) && sourceDir.isDirectory) {
                "Invalid project folder"
            }

            var fileCount = 0
            var totalBytes = 0L

            val outStream = context.contentResolver.openOutputStream(destUri)
                ?: throw IllegalStateException("Cannot open destination file")

            ZipOutputStream(BufferedOutputStream(outStream)).use { zip ->
                sourceDir.walkTopDown()
                    .filter { it.isFile }
                    .forEach { file ->
                        val rel = file.canonicalFile.relativeTo(sourceDir).path.replace('\\', '/')
                        if (rel.isBlank() || rel.startsWith("backups/")) return@forEach
                        val entry = ZipEntry(rel)
                        zip.putNextEntry(entry)
                        file.inputStream().use { input ->
                            totalBytes += input.copyTo(zip)
                        }
                        zip.closeEntry()
                        fileCount++
                    }

                if (includeDatabaseDump) {
                    val sql = dbManager.exportSqlDump().toByteArray(Charsets.UTF_8)
                    val entry = ZipEntry(DB_DUMP_ENTRY)
                    zip.putNextEntry(entry)
                    zip.write(sql)
                    zip.closeEntry()
                    totalBytes += sql.size
                    fileCount++
                }
            }

            BackupResult(fileCount, totalBytes, includeDatabaseDump)
        }
    }

    suspend fun importProjectFromZip(
        context: Context,
        webRootDir: File,
        dbManager: LocalDatabaseManager,
        srcUri: Uri,
        targetSubdir: String,
        restoreDatabaseDump: Boolean
    ): Result<BackupResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanSub = targetSubdir.trim().trim('/')
            val destDir = if (cleanSub.isEmpty()) webRootDir.canonicalFile
            else File(webRootDir, cleanSub).canonicalFile.apply { mkdirs() }
            require(destDir.startsWith(webRootDir.canonicalFile)) { "Invalid target directory" }

            var fileCount = 0
            var totalBytes = 0L
            var dbRestored = false

            val inStream = context.contentResolver.openInputStream(srcUri)
                ?: throw IllegalStateException("Cannot open backup ZIP")

            ZipInputStream(BufferedInputStream(inStream)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    if (!entry.isDirectory && name.isNotBlank() && !name.contains("..")) {
                        if (name == DB_DUMP_ENTRY) {
                            if (restoreDatabaseDump) {
                                val sql = zip.readBytes().toString(Charsets.UTF_8)
                                dbManager.importSqlScript(sql)
                                dbRestored = true
                                totalBytes += sql.toByteArray(Charsets.UTF_8).size
                                fileCount++
                            }
                        } else {
                            val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                            if (ext !in blockedExtensions) {
                                val outFile = File(destDir, name).canonicalFile
                                if (outFile.startsWith(destDir)) {
                                    outFile.parentFile?.mkdirs()
                                    outFile.outputStream().use { out ->
                                        totalBytes += zip.copyTo(out)
                                    }
                                    fileCount++
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            BackupResult(fileCount, totalBytes, dbRestored)
        }
    }
}
