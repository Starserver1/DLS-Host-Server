package com.DLS.Host.ir.utils

import com.DLS.Host.ir.data.CapturedRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Real ZIP compress & extract utilities with strict Zip-Slip protection.
 */
object ZipUtils {
    fun compressToZip(source: File, destZip: File): Result<Int> = runCatching {
        require(source.exists()) { "Source does not exist: ${source.name}" }
        destZip.parentFile?.mkdirs()
        var fileCount = 0
        ZipOutputStream(BufferedOutputStream(FileOutputStream(destZip))).use { zos ->
            val buf = ByteArray(16 * 1024)
            if (source.isFile) {
                if (source.canonicalFile != destZip.canonicalFile) {
                    zos.putNextEntry(ZipEntry(source.name))
                    BufferedInputStream(FileInputStream(source)).use { bis ->
                        var read: Int
                        while (bis.read(buf).also { read = it } != -1) {
                            zos.write(buf, 0, read)
                        }
                    }
                    zos.closeEntry()
                    fileCount++
                }
            } else {
                val baseCanonical = source.canonicalFile
                val destCanonical = destZip.canonicalFile
                source.walkTopDown()
                    .filter { it.isFile && it.canonicalFile != destCanonical }
                    .forEach { file ->
                        val rel = file.canonicalFile.relativeTo(baseCanonical).path.replace('\\', '/')
                        if (rel.isBlank() || rel.endsWith(".zip") && file.name.startsWith("dls_deploy_")) {
                            return@forEach
                        }
                        zos.putNextEntry(ZipEntry(rel))
                        BufferedInputStream(FileInputStream(file)).use { bis ->
                            var read: Int
                            while (bis.read(buf).also { read = it } != -1) {
                                zos.write(buf, 0, read)
                            }
                        }
                        zos.closeEntry()
                        fileCount++
                    }
            }
        }
        fileCount
    }

    fun extractZip(zipFile: File, destDir: File): Result<Int> = runCatching {
        require(zipFile.isFile) { "ZIP file not found: ${zipFile.name}" }
        destDir.mkdirs()
        val destCanonical = destDir.canonicalFile
        var fileCount = 0
        val buf = ByteArray(16 * 1024)
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.replace('\\', '/')
                if (name.isNotBlank()) {
                    val outFile = File(destCanonical, name).canonicalFile
                    if (!outFile.path.startsWith(destCanonical.path + File.separator) && outFile != destCanonical) {
                        throw SecurityException("Blocked unsafe ZIP entry (Zip-Slip): $name")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                            var read: Int
                            while (zis.read(buf).also { read = it } != -1) {
                                bos.write(buf, 0, read)
                            }
                        }
                        fileCount++
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        fileCount
    }

    fun compressToBytes(sourceDir: File, includeFile: ((File) -> Boolean)? = null): ByteArray {
        val baos = java.io.ByteArrayOutputStream()
        ZipOutputStream(BufferedOutputStream(baos)).use { zos ->
            val buf = ByteArray(16 * 1024)
            val baseCanonical = sourceDir.canonicalFile
            sourceDir.walkTopDown()
                .filter { it.isFile && (includeFile == null || includeFile(it)) }
                .forEach { file ->
                    val rel = file.canonicalFile.relativeTo(baseCanonical).path.replace('\\', '/')
                    if (rel.isNotBlank()) {
                        zos.putNextEntry(ZipEntry(rel))
                        BufferedInputStream(FileInputStream(file)).use { bis ->
                            var read: Int
                            while (bis.read(buf).also { read = it } != -1) {
                                zos.write(buf, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                }
        }
        return baos.toByteArray()
    }
}

/**
 * Per-project .env file reader/writer & parser.
 */
object ProjectEnvManager {
    private const val ENV_FILE = ".env"

    fun readRaw(projectDir: File): String {
        val f = File(projectDir, ENV_FILE)
        return if (f.isFile) runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("") else ""
    }

    fun writeRaw(projectDir: File, content: String): Result<Unit> = runCatching {
        projectDir.mkdirs()
        File(projectDir, ENV_FILE).writeText(content, Charsets.UTF_8)
    }

    fun parse(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
            val idx = trimmed.indexOf('=')
            if (idx <= 0) return@forEach
            val key = trimmed.substring(0, idx).trim()
            var value = trimmed.substring(idx + 1).trim()
            if ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'"))) {
                if (value.length >= 2) value = value.substring(1, value.length - 1)
            }
            map[key] = value
        }
        return map
    }
}

/**
 * Per-project runtime version binding stored inside dls.project.json in each project folder.
 */
object ProjectRuntimeConfig {
    private const val CONFIG_FILE = "dls.project.json"

    data class Binding(
        val phpVersion: String = "",
        val pythonVersion: String = "",
        val nodeVersion: String = ""
    )

    fun read(projectDir: File): Binding {
        val f = File(projectDir, CONFIG_FILE)
        if (!f.isFile) return Binding()
        return runCatching {
            val json = JSONObject(f.readText(Charsets.UTF_8))
            Binding(
                phpVersion = json.optString("phpVersion", ""),
                pythonVersion = json.optString("pythonVersion", ""),
                nodeVersion = json.optString("nodeVersion", "")
            )
        }.getOrDefault(Binding())
    }

    fun write(projectDir: File, binding: Binding): Result<Unit> = runCatching {
        projectDir.mkdirs()
        val json = JSONObject()
            .put("phpVersion", binding.phpVersion)
            .put("pythonVersion", binding.pythonVersion)
            .put("nodeVersion", binding.nodeVersion)
        File(projectDir, CONFIG_FILE).writeText(json.toString(2), Charsets.UTF_8)
    }
}

/**
 * Thread-safe ring buffer capturing the latest HTTP requests for the Live Request / Webhook Inspector.
 */
object RequestInspectorBuffer {
    private const val MAX_ITEMS = 60
    private val idCounter = AtomicLong(1L)
    private val _requests = MutableStateFlow<List<CapturedRequest>>(emptyList())
    val requests: StateFlow<List<CapturedRequest>> = _requests.asStateFlow()

    fun record(
        timestamp: String,
        method: String,
        path: String,
        query: String,
        headers: Map<String, String>,
        body: String,
        statusCode: Int,
        durationMs: Long,
        bytesSent: Long,
        clientIp: String
    ) {
        // Mask sensitive cookie/auth values before storing in inspector
        val safeHeaders = headers.mapValues { (k, v) ->
            if (k.equals("authorization", ignoreCase = true) || k.equals("cookie", ignoreCase = true)) {
                if (v.length > 24) v.take(16) + "…" else v
            } else v
        }
        val entry = CapturedRequest(
            id = idCounter.getAndIncrement(),
            timestamp = timestamp,
            method = method,
            path = path,
            query = query,
            headers = safeHeaders,
            body = body.take(8_000),
            statusCode = statusCode,
            durationMs = durationMs,
            bytesSent = bytesSent,
            clientIp = clientIp
        )
        _requests.update { current -> (listOf(entry) + current).take(MAX_ITEMS) }
    }

    fun snapshot(): List<CapturedRequest> = _requests.value

    fun clear() {
        _requests.value = emptyList()
    }
}
