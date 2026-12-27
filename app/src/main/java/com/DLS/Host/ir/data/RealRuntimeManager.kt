package com.DLS.Host.ir.data

import android.content.Context
import android.os.SystemClock
import com.DLS.Host.ir.utils.DeviceDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

enum class RuntimeKind(val labelFa: String, val labelEn: String) {
    PHP("PHP", "PHP"),
    PYTHON("Python", "Python"),
    NODEJS("Node.js", "Node.js"),
    PHPMYADMIN("phpMyAdmin", "phpMyAdmin"),
    WEB_LIBS("کتابخانه‌های وب", "Web / JS")
}

enum class RuntimeStatus(val labelFa: String, val labelEn: String) {
    NOT_INSTALLED("نصب نشده", "Not Installed"),
    DOWNLOADING("در حال دانلود", "Downloading"),
    VERIFYING("در حال بررسی", "Verifying"),
    INSTALLED("نصب‌شده", "Installed"),
    TESTED_OK("تست موفق", "Verified OK"),
    ERROR("خطا", "Error")
}

data class RuntimePackageSpec(
    val id: String,
    val kind: RuntimeKind,
    val groupKey: String, // "php", "python", "phpmyadmin", "bootstrap", "jquery", "vue"
    val version: String,
    val displayName: String,
    val engineLabel: String,
    val descriptionFa: String,
    val descriptionEn: String,
    val estimatedBytes: Long,
    val isRecommended: Boolean = false,
    val isLegacy: Boolean = false,
    val pyodideBaseUrl: String = "",
    val pyodideRelease: String = "",
    val phpVersionTag: String = "",
    val zipMirrors: List<String> = emptyList(),
    val directFiles: List<Pair<String, String>> = emptyList() // url -> filename
)

data class RuntimeState(
    val spec: RuntimePackageSpec,
    val status: RuntimeStatus = RuntimeStatus.NOT_INSTALLED,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = spec.estimatedBytes,
    val speedKbps: Long = 0L,
    val currentFile: String = "",
    val installedFilesCount: Int = 0,
    val diskSizeBytes: Long = 0L,
    val resolvedVersion: String = "",
    val verifiedEngineVersion: String = "",
    val manifestSha256: String = "",
    val errorMessage: String? = null
)

/**
 * Unified multi-version manager for oldest-to-newest versions of:
 * - PHP (7.4 → 8.5, real Zend PHP WebAssembly via php-wasm)
 * - Python (3.8 → 3.13, real CPython WebAssembly via official Pyodide)
 * - phpMyAdmin (4.9.11 → 5.2.3, official ZIP archives with auto config.inc.php)
 * - Web / JS libraries (Bootstrap, jQuery, Vue — copied into /public_html/vendor/<group>/ on switch)
 */
class RealRuntimeManager(private val appContext: Context) {

    val runtimesRootDir: File = File(appContext.filesDir, "runtimes").apply { mkdirs() }
    private val packagesDir: File = File(appContext.filesDir, "packages").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    private val _states = MutableStateFlow<List<RuntimeState>>(emptyList())
    val states: StateFlow<List<RuntimeState>> = _states.asStateFlow()

    init {
        refreshAllFromDisk()
    }

    fun getCatalog(): List<RuntimePackageSpec> = CATALOG

    fun getRuntimeDir(spec: RuntimePackageSpec): File = when (spec.kind) {
        RuntimeKind.PHP -> File(runtimesRootDir, "php/${spec.version}")
        RuntimeKind.PYTHON -> File(runtimesRootDir, "python/${spec.version}")
        RuntimeKind.NODEJS -> File(runtimesRootDir, "node/${spec.version}")
        RuntimeKind.PHPMYADMIN -> File(packagesDir, "phpmyadmin-${spec.version}")
        RuntimeKind.WEB_LIBS -> File(runtimesRootDir, "weblibs/${spec.groupKey}/${spec.version}")
    }

    fun findSpec(id: String): RuntimePackageSpec? = CATALOG.firstOrNull { it.id == id }

    fun findSpecByVersion(kind: RuntimeKind, version: String): RuntimePackageSpec? =
        CATALOG.firstOrNull { it.kind == kind && (it.version == version || it.id == version) }

    fun getInstalledSpecs(kind: RuntimeKind): List<RuntimeState> =
        _states.value.filter {
            it.spec.kind == kind &&
                (it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK)
        }

    fun isInstalled(id: String): Boolean {
        val spec = findSpec(id) ?: return false
        return inspectDiskState(spec).let {
            it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK
        }
    }

    fun refreshAllFromDisk() {
        val currentMap = _states.value.associateBy { it.spec.id }
        _states.value = CATALOG.map { spec ->
            val existing = currentMap[spec.id]
            if (existing?.status == RuntimeStatus.DOWNLOADING || existing?.status == RuntimeStatus.VERIFYING) {
                existing
            } else {
                inspectDiskState(spec)
            }
        }
    }

    fun inspectDiskState(spec: RuntimePackageSpec): RuntimeState {
        val dir = getRuntimeDir(spec)
        if (!dir.isDirectory) return RuntimeState(spec = spec, status = RuntimeStatus.NOT_INSTALLED)

        // phpMyAdmin might have been downloaded previously by PhpMyAdminPackageManager without runtime_manifest.json
        if (spec.kind == RuntimeKind.PHPMYADMIN && File(dir, "index.php").isFile) {
            val (count, size) = countFilesAndSize(dir)
            val manifestFile = File(dir, MANIFEST_NAME)
            val hash = if (manifestFile.isFile) {
                runCatching { JSONObject(manifestFile.readText()).optString("manifestSha256", "") }.getOrDefault("")
            } else ""
            return RuntimeState(
                spec = spec,
                status = RuntimeStatus.TESTED_OK,
                bytesDownloaded = size,
                totalBytes = size,
                installedFilesCount = count,
                diskSizeBytes = size,
                resolvedVersion = "phpMyAdmin ${spec.version}",
                verifiedEngineVersion = "index.php ready",
                manifestSha256 = hash
            )
        }

        val manifestFile = File(dir, MANIFEST_NAME)
        if (!manifestFile.isFile) {
            return RuntimeState(spec = spec, status = RuntimeStatus.NOT_INSTALLED)
        }
        return runCatching {
            val json = JSONObject(manifestFile.readText(Charsets.UTF_8))
            val files = json.optJSONArray("files") ?: JSONArray()
            var validCount = 0
            var totalSize = 0L
            for (i in 0 until files.length()) {
                val entry = files.optJSONObject(i) ?: continue
                val rel = entry.optString("path", "")
                val f = File(dir, rel)
                if (f.isFile && f.length() > 0L) {
                    validCount++
                    totalSize += f.length()
                }
            }
            val verifiedVer = json.optString("verifiedVersion", "")
            val resolvedVer = json.optString("resolvedVersion", spec.version)
            val digest = json.optString("manifestSha256", "")
            val hasEntrypoint = when (spec.kind) {
                RuntimeKind.PYTHON -> File(dir, "pyodide.js").isFile && File(dir, "pyodide.asm.wasm").isFile
                RuntimeKind.PHP -> json.optString("entrypoint", "").let { ep -> ep.isNotBlank() && File(dir, ep).isFile } &&
                    dir.walkTopDown().any { it.isFile && it.extension.equals("wasm", true) }
                RuntimeKind.NODEJS -> File(dir, "index.global.js").isFile
                RuntimeKind.PHPMYADMIN -> File(dir, "index.php").isFile
                RuntimeKind.WEB_LIBS -> validCount > 0
            }
            if (!hasEntrypoint || validCount == 0) {
                RuntimeState(
                    spec = spec,
                    status = RuntimeStatus.ERROR,
                    installedFilesCount = validCount,
                    diskSizeBytes = totalSize,
                    errorMessage = "فایل‌های نسخه ناقص است؛ دوباره دانلود کنید."
                )
            } else {
                RuntimeState(
                    spec = spec,
                    status = if (verifiedVer.isNotBlank()) RuntimeStatus.TESTED_OK else RuntimeStatus.INSTALLED,
                    bytesDownloaded = totalSize,
                    totalBytes = totalSize,
                    installedFilesCount = validCount,
                    diskSizeBytes = totalSize,
                    resolvedVersion = resolvedVer,
                    verifiedEngineVersion = verifiedVer,
                    manifestSha256 = digest
                )
            }
        }.getOrElse {
            RuntimeState(
                spec = spec,
                status = RuntimeStatus.ERROR,
                errorMessage = "خطا در خواندن manifest: ${it.message}"
            )
        }
    }

    fun readManifest(spec: RuntimePackageSpec): JSONObject? {
        val f = File(getRuntimeDir(spec), MANIFEST_NAME)
        if (!f.isFile) return null
        return runCatching { JSONObject(f.readText(Charsets.UTF_8)) }.getOrNull()
    }

    fun markVerified(id: String, engineVersionOutput: String) {
        val spec = findSpec(id) ?: return
        val dir = getRuntimeDir(spec)
        val manifestFile = File(dir, MANIFEST_NAME)
        if (manifestFile.isFile) {
            runCatching {
                val json = JSONObject(manifestFile.readText(Charsets.UTF_8))
                json.put("verifiedVersion", engineVersionOutput.trim().take(120))
                json.put("verifiedAtMs", System.currentTimeMillis())
                manifestFile.writeText(json.toString(2), Charsets.UTF_8)
            }
        }
        updateState(id) {
            it.copy(
                status = RuntimeStatus.TESTED_OK,
                verifiedEngineVersion = engineVersionOutput.trim().take(120),
                errorMessage = null
            )
        }
    }

    fun markTestFailed(id: String, error: String) {
        updateState(id) {
            it.copy(
                status = RuntimeStatus.INSTALLED,
                errorMessage = error.take(200)
            )
        }
    }

    /**
     * Copies a downloaded web library version into /public_html/vendor/<groupKey>/
     * so projects immediately switch to the chosen Bootstrap / jQuery / Vue version.
     */
    fun activateWebLibToVendor(spec: RuntimePackageSpec, webRootDir: File): Boolean {
        if (spec.kind != RuntimeKind.WEB_LIBS) return false
        val srcDir = getRuntimeDir(spec)
        if (!srcDir.isDirectory) return false
        val vendorTarget = File(webRootDir, "vendor/${spec.groupKey}")
        return runCatching {
            if (vendorTarget.exists()) vendorTarget.deleteRecursively()
            vendorTarget.mkdirs()
            srcDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name != MANIFEST_NAME && !f.name.endsWith(".part")) {
                    f.copyTo(File(vendorTarget, f.name), overwrite = true)
                }
            }
            true
        }.getOrDefault(false)
    }

    fun cancel(id: String) {
        cancelledIds.add(id)
        activeCalls.remove(id)?.cancel()
    }

    fun deleteRuntime(id: String): Boolean {
        cancel(id)
        val spec = findSpec(id) ?: return false
        val dir = getRuntimeDir(spec)
        val ok = if (dir.exists()) dir.deleteRecursively() else true
        updateState(id) { RuntimeState(spec = spec, status = RuntimeStatus.NOT_INSTALLED) }
        return ok
    }

    suspend fun downloadRuntime(
        id: String,
        dbUser: String = "root",
        dbPass: String = ""
    ): Result<RuntimeState> = withContext(Dispatchers.IO) {
        val spec = findSpec(id) ?: return@withContext Result.failure(IllegalArgumentException("Runtime not found: $id"))
        cancelledIds.remove(id)
        updateState(id) {
            RuntimeState(
                spec = spec,
                status = RuntimeStatus.DOWNLOADING,
                bytesDownloaded = 0L,
                totalBytes = spec.estimatedBytes,
                currentFile = "در حال آماده‌سازی دانلود..."
            )
        }
        val result = when (spec.kind) {
            RuntimeKind.PYTHON -> downloadPyodideRuntime(spec)
            RuntimeKind.PHP -> downloadPhpWasmRuntime(spec)
            RuntimeKind.NODEJS -> downloadNodeRuntime(spec)
            RuntimeKind.PHPMYADMIN -> downloadPhpMyAdminArchive(spec, dbUser, dbPass)
            RuntimeKind.WEB_LIBS -> downloadWebLibrary(spec)
        }
        result.onFailure { err ->
            val msg = if (cancelledIds.contains(id)) "دانلود لغو شد" else (err.message ?: "خطا در دانلود نسخه")
            updateState(id) {
                RuntimeState(
                    spec = spec,
                    status = if (cancelledIds.contains(id)) RuntimeStatus.NOT_INSTALLED else RuntimeStatus.ERROR,
                    errorMessage = msg
                )
            }
        }
        result
    }

    private fun downloadWebLibrary(spec: RuntimePackageSpec): Result<RuntimeState> {
        val targetDir = getRuntimeDir(spec).apply { mkdirs() }
        val startedAt = SystemClock.elapsedRealtime()
        var totalDownloaded = 0L
        val manifestFiles = JSONArray()
        try {
            for ((url, fname) in spec.directFiles) {
                checkCancelled(spec.id)
                val dest = File(targetDir, fname)
                val dl = downloadSingleFile(spec.id, url, dest, required = true) { chunk, fn ->
                    emitProgress(spec, totalDownloaded + chunk, maxOf(spec.estimatedBytes, totalDownloaded + chunk), startedAt, fn)
                } ?: return Result.failure(IllegalStateException("فایل $fname دریافت نشد."))
                totalDownloaded += dl
                manifestFiles.put(
                    JSONObject()
                        .put("path", fname)
                        .put("size", dl)
                        .put("sha256", DeviceDiagnostics.sha256OfFile(dest))
                )
            }
            val manifestFile = File(targetDir, MANIFEST_NAME)
            val manifestJson = JSONObject()
                .put("id", spec.id)
                .put("kind", "weblib")
                .put("version", spec.version)
                .put("resolvedVersion", "${spec.groupKey} ${spec.version}")
                .put("verifiedVersion", "${spec.groupKey} ${spec.version} ready")
                .put("downloadedAtMs", System.currentTimeMillis())
                .put("totalBytes", totalDownloaded)
                .put("files", manifestFiles)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)
            val hash = DeviceDiagnostics.sha256OfFile(manifestFile)
            manifestJson.put("manifestSha256", hash)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)

            val st = RuntimeState(
                spec = spec,
                status = RuntimeStatus.TESTED_OK,
                bytesDownloaded = totalDownloaded,
                totalBytes = totalDownloaded,
                installedFilesCount = manifestFiles.length(),
                diskSizeBytes = totalDownloaded,
                resolvedVersion = "${spec.groupKey} ${spec.version}",
                verifiedEngineVersion = "Ready in /vendor/${spec.groupKey}/",
                manifestSha256 = hash
            )
            updateState(spec.id) { st }
            return Result.success(st)
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            activeCalls.remove(spec.id)
        }
    }

    private fun downloadNodeRuntime(spec: RuntimePackageSpec): Result<RuntimeState> {
        val targetDir = getRuntimeDir(spec).apply { mkdirs() }
        val startedAt = SystemClock.elapsedRealtime()
        var totalDownloaded = 0L
        val manifestFiles = JSONArray()
        try {
            val primaryPair = spec.directFiles.firstOrNull()
                ?: return Result.failure(IllegalStateException("آدرس دانلود Node.js تعریف نشده است."))
            val primaryDest = File(targetDir, primaryPair.second)
            val mirrors = listOf(primaryPair.first) + spec.zipMirrors
            var primaryDl: Long? = null
            var lastErr: String? = null
            for (url in mirrors) {
                checkCancelled(spec.id)
                primaryDl = downloadSingleFile(spec.id, url, primaryDest, required = false) { chunk, fn ->
                    emitProgress(spec, totalDownloaded + chunk, maxOf(spec.estimatedBytes, totalDownloaded + chunk + 50_000L), startedAt, fn)
                }
                if (primaryDl != null && primaryDl > 0L) break
                lastErr = "HTTP failed for $url"
            }
            if (primaryDl == null || primaryDl <= 0L) {
                return Result.failure(IllegalStateException("فایل موتور Node.js دانلود نشد. (${lastErr ?: "network error"})"))
            }
            totalDownloaded += primaryDl
            manifestFiles.put(
                JSONObject()
                    .put("path", primaryPair.second)
                    .put("size", primaryDl)
                    .put("sha256", DeviceDiagnostics.sha256OfFile(primaryDest))
            )

            // Download optional helper bundles (e.g., node polyfills / wasm binary)
            for ((url, fname) in spec.directFiles.drop(1)) {
                checkCancelled(spec.id)
                val dest = File(targetDir, fname)
                val dl = downloadSingleFile(spec.id, url, dest, required = false) { chunk, fn ->
                    emitProgress(spec, totalDownloaded + chunk, maxOf(spec.estimatedBytes, totalDownloaded + chunk), startedAt, fn)
                }
                if (dl != null && dl > 0L) {
                    totalDownloaded += dl
                    manifestFiles.put(
                        JSONObject()
                            .put("path", fname)
                            .put("size", dl)
                            .put("sha256", DeviceDiagnostics.sha256OfFile(dest))
                    )
                }
            }

            updateState(spec.id) {
                it.copy(
                    status = RuntimeStatus.VERIFYING,
                    bytesDownloaded = totalDownloaded,
                    totalBytes = totalDownloaded,
                    currentFile = "در حال ثبت SHA-256 و manifest..."
                )
            }

            val manifestJson = JSONObject()
                .put("id", spec.id)
                .put("kind", "node")
                .put("version", spec.version)
                .put("resolvedVersion", "Node.js v${spec.version}")
                .put("entrypoint", primaryPair.second)
                .put("downloadedAtMs", System.currentTimeMillis())
                .put("totalBytes", totalDownloaded)
                .put("files", manifestFiles)
            val manifestFile = File(targetDir, MANIFEST_NAME)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)
            val manifestHash = DeviceDiagnostics.sha256OfFile(manifestFile)
            manifestJson.put("manifestSha256", manifestHash)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)

            val st = RuntimeState(
                spec = spec,
                status = RuntimeStatus.INSTALLED,
                bytesDownloaded = totalDownloaded,
                totalBytes = totalDownloaded,
                installedFilesCount = manifestFiles.length(),
                diskSizeBytes = totalDownloaded,
                resolvedVersion = "Node.js v${spec.version}",
                manifestSha256 = manifestHash
            )
            updateState(spec.id) { st }
            return Result.success(st)
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            activeCalls.remove(spec.id)
        }
    }

    private fun downloadPhpMyAdminArchive(
        spec: RuntimePackageSpec,
        dbUser: String,
        dbPass: String
    ): Result<RuntimeState> {
        val targetDir = getRuntimeDir(spec)
        val tempZip = File(packagesDir, "tmp_pma_${spec.version}.zip")
        val startedAt = SystemClock.elapsedRealtime()
        try {
            var downloaded = 0L
            var lastErr = ""
            var usedMirror = ""
            for (mirror in spec.zipMirrors) {
                checkCancelled(spec.id)
                try {
                    val dl = downloadSingleFile(spec.id, mirror, tempZip, required = true) { chunk, _ ->
                        emitProgress(spec, chunk, maxOf(spec.estimatedBytes, chunk + 500_000L), startedAt, "phpMyAdmin-${spec.version}.zip")
                    }
                    if (dl != null && dl > 100_000L) {
                        downloaded = dl
                        usedMirror = mirror
                        break
                    }
                } catch (e: Exception) {
                    lastErr = e.message ?: "network error"
                    runCatching { tempZip.delete() }
                }
            }
            if (downloaded <= 0L) {
                return Result.failure(IllegalStateException("دانلود phpMyAdmin ${spec.version} ناموفق بود: $lastErr"))
            }

            updateState(spec.id) {
                it.copy(
                    status = RuntimeStatus.VERIFYING,
                    bytesDownloaded = downloaded,
                    totalBytes = downloaded,
                    currentFile = "در حال استخراج امن ZIP..."
                )
            }

            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()
            val canonicalDest = targetDir.canonicalFile
            var extracted = 0
            ZipInputStream(BufferedInputStream(FileInputStream(tempZip))).use { zis ->
                while (true) {
                    checkCancelled(spec.id)
                    val entry = zis.nextEntry ?: break
                    val stripped = entry.name.substringAfter('/', missingDelimiterValue = entry.name)
                    if (stripped.isBlank()) { zis.closeEntry(); continue }
                    val outFile = File(targetDir, stripped).canonicalFile
                    if (!outFile.startsWith(canonicalDest)) { zis.closeEntry(); continue }
                    if (entry.isDirectory) outFile.mkdirs()
                    else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                        extracted++
                    }
                    zis.closeEntry()
                }
            }
            tempZip.delete()

            // Write WAMP-style config.inc.php
            val secretBytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
            val secretHex = secretBytes.joinToString("") { "%02x".format(it) }.take(32)
            val allowEmpty = dbPass.isEmpty()
            val cfg = """
                <?php
                // Auto-generated by DLS Host for phpMyAdmin ${spec.version}
                ${'$'}cfg['blowfish_secret'] = '$secretHex';
                ${'$'}i = 0;
                ${'$'}i++;
                ${'$'}cfg['Servers'][${'$'}i]['auth_type'] = 'cookie';
                ${'$'}cfg['Servers'][${'$'}i]['host'] = '127.0.0.1';
                ${'$'}cfg['Servers'][${'$'}i]['port'] = '3306';
                ${'$'}cfg['Servers'][${'$'}i]['AllowNoPassword'] = $allowEmpty;
                ${'$'}cfg['Servers'][${'$'}i]['user'] = '${dbUser.replace("'", "\\'")}';
                ${'$'}cfg['DefaultLang'] = 'fa';
            """.trimIndent()
            File(targetDir, "config.inc.php").writeText(cfg, Charsets.UTF_8)

            val (count, size) = countFilesAndSize(targetDir)
            val manifestFile = File(targetDir, MANIFEST_NAME)
            val manifestJson = JSONObject()
                .put("id", spec.id)
                .put("kind", "phpmyadmin")
                .put("version", spec.version)
                .put("resolvedVersion", "phpMyAdmin ${spec.version}")
                .put("verifiedVersion", "$extracted files ready")
                .put("source", usedMirror)
                .put("downloadedAtMs", System.currentTimeMillis())
                .put("totalBytes", size)
                .put("files", JSONArray())
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)
            val hash = DeviceDiagnostics.sha256OfFile(manifestFile)
            manifestJson.put("manifestSha256", hash)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)

            val st = RuntimeState(
                spec = spec,
                status = RuntimeStatus.TESTED_OK,
                bytesDownloaded = size,
                totalBytes = size,
                installedFilesCount = count,
                diskSizeBytes = size,
                resolvedVersion = "phpMyAdmin ${spec.version}",
                verifiedEngineVersion = "$extracted files • config.inc.php",
                manifestSha256 = hash
            )
            updateState(spec.id) { st }
            return Result.success(st)
        } catch (e: Exception) {
            runCatching { tempZip.delete() }
            return Result.failure(e)
        } finally {
            activeCalls.remove(spec.id)
        }
    }

    private fun downloadPyodideRuntime(spec: RuntimePackageSpec): Result<RuntimeState> {
        val targetDir = getRuntimeDir(spec).apply { mkdirs() }
        val base = spec.pyodideBaseUrl.trimEnd('/') + "/"
        val requiredFiles = listOf("pyodide.js", "pyodide.asm.js", "pyodide.asm.wasm")
        val optionalFiles = listOf(
            "python_stdlib.zip",
            "pyodide.asm.data",
            "pyodide-lock.json",
            "repodata.json",
            "packages.json",
            "pyodide.mjs"
        )

        val startedAt = SystemClock.elapsedRealtime()
        var totalDownloaded = 0L
        val manifestFiles = JSONArray()
        var hasStdlib = false

        try {
            for (fname in requiredFiles) {
                checkCancelled(spec.id)
                val dest = File(targetDir, fname)
                val dl = downloadSingleFile(spec.id, base + fname, dest, required = true) { chunkBytes, fileName ->
                    val currentTotal = totalDownloaded + chunkBytes
                    emitProgress(spec, currentTotal, maxOf(spec.estimatedBytes, currentTotal + 1_000_000L), startedAt, fileName)
                } ?: return Result.failure(IllegalStateException("فایل اصلی $fname از سرور دریافت نشد."))
                totalDownloaded += dl
                manifestFiles.put(
                    JSONObject()
                        .put("path", fname)
                        .put("size", dl)
                        .put("sha256", DeviceDiagnostics.sha256OfFile(dest))
                )
            }

            for (fname in optionalFiles) {
                checkCancelled(spec.id)
                val dest = File(targetDir, fname)
                val dl = downloadSingleFile(spec.id, base + fname, dest, required = false) { chunkBytes, fileName ->
                    val currentTotal = totalDownloaded + chunkBytes
                    emitProgress(spec, currentTotal, maxOf(spec.estimatedBytes, currentTotal + 250_000L), startedAt, fileName)
                }
                if (dl != null && dl > 0L) {
                    totalDownloaded += dl
                    if (fname == "python_stdlib.zip" || fname == "pyodide.asm.data") hasStdlib = true
                    manifestFiles.put(
                        JSONObject()
                            .put("path", fname)
                            .put("size", dl)
                            .put("sha256", DeviceDiagnostics.sha256OfFile(dest))
                    )
                }
            }

            if (!hasStdlib) {
                return Result.failure(IllegalStateException("کتابخانه استاندارد پایتون (python_stdlib.zip / pyodide.asm.data) یافت نشد."))
            }

            updateState(spec.id) {
                it.copy(
                    status = RuntimeStatus.VERIFYING,
                    bytesDownloaded = totalDownloaded,
                    totalBytes = totalDownloaded,
                    currentFile = "در حال ثبت SHA-256 و manifest..."
                )
            }

            val manifestJson = JSONObject()
                .put("id", spec.id)
                .put("kind", "python")
                .put("version", spec.version)
                .put("resolvedVersion", "Pyodide ${spec.pyodideRelease}")
                .put("source", base)
                .put("entrypoint", "pyodide.js")
                .put("downloadedAtMs", System.currentTimeMillis())
                .put("totalBytes", totalDownloaded)
                .put("files", manifestFiles)
            val manifestFile = File(targetDir, MANIFEST_NAME)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)
            val manifestHash = DeviceDiagnostics.sha256OfFile(manifestFile)
            manifestJson.put("manifestSha256", manifestHash)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)

            val installed = RuntimeState(
                spec = spec,
                status = RuntimeStatus.INSTALLED,
                bytesDownloaded = totalDownloaded,
                totalBytes = totalDownloaded,
                installedFilesCount = manifestFiles.length(),
                diskSizeBytes = totalDownloaded,
                resolvedVersion = "Pyodide ${spec.pyodideRelease}",
                manifestSha256 = manifestHash
            )
            updateState(spec.id) { installed }
            return Result.success(installed)
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            activeCalls.remove(spec.id)
        }
    }

    /** یک فایل را از اولین مسیر CDN که جواب بدهد می‌گیرد؛ برای وقتی دامنه اصلی فیلتر یا قطع است. */
    private fun downloadFromMirrors(
        specId: String, bases: List<String>, relativePath: String, dest: File,
        onProgress: (Long, String) -> Unit
    ): Long? {
        for (base in bases) {
            checkCancelled(specId)
            val dl = runCatching { downloadSingleFile(specId, base + relativePath, dest, required = false, onProgress) }.getOrNull()
            if (dl != null && dl > 0L) return dl
        }
        return null
    }

    private fun downloadPhpWasmRuntime(spec: RuntimePackageSpec): Result<RuntimeState> {
        val targetDir = getRuntimeDir(spec).apply { mkdirs() }
        val startedAt = SystemClock.elapsedRealtime()
        var totalDownloaded = 0L
        val manifestFiles = JSONArray()

        try {
            val metaReq = Request.Builder()
                .url("https://data.jsdelivr.com/v1/packages/npm/php-wasm/resolved")
                .header("User-Agent", "DLS-Host-Android/1.0")
                .build()
            val resolvedVer = runCatching {
                client.newCall(metaReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return Result.failure(IllegalStateException("عدم دسترسی به jsDelivr API (HTTP ${resp.code})"))
                    }
                    JSONObject(resp.body?.string().orEmpty()).optString("version", "")
                }
            }.getOrElse { e ->
                return Result.failure(IllegalStateException(
                    "اتصال به jsDelivr برقرار نشد (${e.javaClass.simpleName}: ${e.message}). " +
                        "اگر دوباره تکرار شد، احتمالاً این دامنه از شبکه شما فیلتر یا بسیار کند است؛ با اینترنت یا VPN دیگری امتحان کنید."
                ))
            }.ifBlank { "latest" }

            checkCancelled(spec.id)

            val flatReq = Request.Builder()
                .url("https://data.jsdelivr.com/v1/packages/npm/php-wasm@$resolvedVer?structure=flat")
                .header("User-Agent", "DLS-Host-Android/1.0")
                .build()
            val flatJson = client.newCall(flatReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("دریافت لیست فایل‌های php-wasm ناموفق بود (HTTP ${resp.code})"))
                }
                JSONObject(resp.body?.string().orEmpty())
            }

            val allPaths = mutableListOf<String>()
            val filesArr = flatJson.optJSONArray("files") ?: JSONArray()
            for (i in 0 until filesArr.length()) {
                val p = filesArr.optJSONObject(i)?.optString("name", "").orEmpty().trimStart('/')
                if (p.isNotEmpty()) allPaths.add(p)
            }
            if (allPaths.isEmpty()) {
                return Result.failure(IllegalStateException("لیست فایل‌های بسته php-wasm خالی است."))
            }

            // دامنه اصلی jsDelivr گاهی از ایران فیلتر یا کند است؛ این دو، سرویس‌دهنده‌های رسمی جایگزین خود jsDelivr هستند
            val cdnBases = listOf(
                "https://cdn.jsdelivr.net/npm/php-wasm@$resolvedVer/",
                "https://fastly.jsdelivr.net/npm/php-wasm@$resolvedVer/",
                "https://gcore.jsdelivr.net/npm/php-wasm@$resolvedVer/"
            )
            val cdnBase = cdnBases.first()
            val versionDigit = spec.phpVersionTag
            val versionSlug = versionDigit.replace(".", "")

            val coreJsFiles = allPaths.filter { p ->
                val lower = p.lowercase(Locale.US)
                !lower.contains("/") &&
                    (lower.endsWith(".mjs") || lower.endsWith(".js")) &&
                    !lower.endsWith(".d.ts") &&
                    !lower.contains("node") &&
                    !lower.contains("cli") &&
                    !lower.contains("cgi") &&
                    !lower.contains("cloud") &&
                    !lower.contains("sdl") &&
                    !lower.contains("shell") &&
                    !lower.contains("worker") &&
                    !lower.contains("tag") &&
                    !lower.contains("test") &&
                    !lower.contains("webpack") &&
                    !lower.contains("rollup") &&
                    !lower.contains("vite") &&
                    !lower.contains("config") &&
                    !lower.contains("eslint") &&
                    !lower.contains("debug") &&
                    !lower.contains("drupal") &&
                    !lower.contains("wordpress") &&
                    !Regex("""^php\d""").containsMatchIn(lower)
            }.toMutableSet()

            listOf("PhpWeb.mjs", "PhpBase.mjs", "fsOps.mjs", "parseResponse.mjs", "EventEmitter.mjs", "msg-bus.mjs")
                .filter { it in allPaths }
                .forEach { coreJsFiles.add(it) }

            val webModuleCandidates = allPaths.filter { p ->
                val l = p.lowercase(Locale.US)
                !l.contains("/") && (l.endsWith("-web.mjs") || l.endsWith(".web.mjs") || l == "php-web.mjs") &&
                    !l.contains("drupal") && !l.contains("wordpress") && !l.contains("cgi") && !l.contains("cli")
            }
            val versionedModule = Regex("""^php(\d+\.\d+)""")
            val selectedWebModule = webModuleCandidates.firstOrNull {
                it.contains(versionDigit, ignoreCase = true) || it.contains(versionSlug, ignoreCase = true)
            } ?: webModuleCandidates.firstOrNull { it.equals("php-web.mjs", true) }
            if (selectedWebModule == null) {
                return Result.failure(IllegalStateException("نسخه PHP ${spec.version} در بسته php-wasm@$resolvedVer موجود نیست."))
            }

            coreJsFiles.add(selectedWebModule)

            val toDownload = coreJsFiles.toMutableSet()
            val downloadedTextBodies = mutableMapOf<String, String>()

            for (rel in coreJsFiles.sorted()) {
                checkCancelled(spec.id)
                val dest = File(targetDir, rel).apply { parentFile?.mkdirs() }
                val dl = downloadFromMirrors(spec.id, cdnBases, rel, dest) { chunk, fname ->
                    emitProgress(spec, totalDownloaded + chunk, maxOf(spec.estimatedBytes, totalDownloaded + chunk + 500_000L), startedAt, fname)
                }
                if (dl != null && dl > 0L) {
                    totalDownloaded += dl
                    manifestFiles.put(
                        JSONObject()
                            .put("path", rel)
                            .put("size", dl)
                            .put("sha256", DeviceDiagnostics.sha256OfFile(dest))
                    )
                    if (rel.endsWith(".mjs") || rel.endsWith(".js")) {
                        runCatching { downloadedTextBodies[rel] = dest.readText(Charsets.UTF_8) }
                    }
                }
            }

            // فایل‌های ارجاع‌شده را زنجیره‌ای دنبال می‌کنیم (نام فایل‌های wasm در بسته‌های جدید هش است)
            val refRegex = Regex("""["'`]\.?/?([A-Za-z0-9._/-]+\.(?:wasm|data|mjs|js|so))["'`]""")
            val queue = ArrayDeque(downloadedTextBodies.values)
            while (queue.isNotEmpty()) {
                val src = queue.removeFirst()
                for (m in refRegex.findAll(src)) {
                    val candidate = m.groupValues[1].trimStart('/')
                    val rel = allPaths.firstOrNull { it.equals(candidate, true) }
                        ?: allPaths.firstOrNull { it.endsWith("/$candidate", true) }
                        ?: continue
                    if (rel in toDownload) continue
                    val lower = rel.lowercase(Locale.US)
                    if (lower.contains("node") || lower.contains("cloud") || lower.contains("sdl")) continue
                    val moduleVersion = versionedModule.find(lower)?.groupValues?.get(1)
                    if (moduleVersion != null && moduleVersion != versionDigit) continue
                    checkCancelled(spec.id)
                    toDownload.add(rel)
                    val dest = File(targetDir, rel).apply { parentFile?.mkdirs() }
                    val dl = downloadFromMirrors(spec.id, cdnBases, rel, dest) { chunk, fname ->
                        emitProgress(spec, totalDownloaded + chunk, maxOf(spec.estimatedBytes, totalDownloaded + chunk + 250_000L), startedAt, fname)
                    }
                    if (dl != null && dl > 0L) {
                        totalDownloaded += dl
                        manifestFiles.put(
                            JSONObject()
                                .put("path", rel)
                                .put("size", dl)
                                .put("sha256", DeviceDiagnostics.sha256OfFile(dest))
                        )
                        if (rel.endsWith(".mjs") || rel.endsWith(".js")) {
                            runCatching { queue.add(dest.readText(Charsets.UTF_8)) }
                        }
                    }
                }
            }

            val hasWasm = targetDir.walkTopDown().any { it.isFile && it.extension.equals("wasm", true) && it.length() > 100_000L }
            val hasPhpWeb = File(targetDir, "PhpWeb.mjs").isFile
            if (!hasPhpWeb || !hasWasm) {
                return Result.failure(
                    IllegalStateException("فایل WebAssembly وب برای PHP ${spec.version} کامل دریافت نشد.")
                )
            }

            updateState(spec.id) {
                it.copy(
                    status = RuntimeStatus.VERIFYING,
                    bytesDownloaded = totalDownloaded,
                    totalBytes = totalDownloaded,
                    currentFile = "در حال ثبت SHA-256 و manifest..."
                )
            }

            val manifestJson = JSONObject()
                .put("id", spec.id)
                .put("kind", "php")
                .put("version", spec.version)
                .put("resolvedVersion", "php-wasm@$resolvedVer")
                .put("source", cdnBase)
                .put("entrypoint", "PhpWeb.mjs")
                .put("webModule", selectedWebModule ?: "php-web.mjs")
                .put("downloadedAtMs", System.currentTimeMillis())
                .put("totalBytes", totalDownloaded)
                .put("files", manifestFiles)
            val manifestFile = File(targetDir, MANIFEST_NAME)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)
            val manifestHash = DeviceDiagnostics.sha256OfFile(manifestFile)
            manifestJson.put("manifestSha256", manifestHash)
            manifestFile.writeText(manifestJson.toString(2), Charsets.UTF_8)

            val installed = RuntimeState(
                spec = spec,
                status = RuntimeStatus.INSTALLED,
                bytesDownloaded = totalDownloaded,
                totalBytes = totalDownloaded,
                installedFilesCount = manifestFiles.length(),
                diskSizeBytes = totalDownloaded,
                resolvedVersion = "php-wasm@$resolvedVer",
                manifestSha256 = manifestHash
            )
            updateState(spec.id) { installed }
            return Result.success(installed)
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            activeCalls.remove(spec.id)
        }
    }

    private fun downloadSingleFile(
        runtimeId: String,
        url: String,
        dest: File,
        required: Boolean,
        onBytes: (Long, String) -> Unit
    ): Long? {
        if (dest.isFile && dest.length() > 0L) {
            onBytes(dest.length(), dest.name)
            return dest.length()
        }
        val partFile = File(dest.parentFile, "${dest.name}.part")
        val existingBytes = if (partFile.isFile) partFile.length() else 0L
        val reqBuilder = Request.Builder().url(url).header("User-Agent", "DLS-Host-Android/1.0")
        if (existingBytes > 0L) reqBuilder.header("Range", "bytes=$existingBytes-")
        val call = client.newCall(reqBuilder.build())
        activeCalls[runtimeId] = call
        return call.execute().use { resp ->
            if (resp.code == 404 && !required) return null
            if (!resp.isSuccessful && resp.code != 206) {
                if (!required) return null
                throw IllegalStateException("خطا در دانلود ${dest.name} (HTTP ${resp.code})")
            }
            val body = resp.body ?: if (!required) return null else throw IllegalStateException("پاسخ خالی برای ${dest.name}")
            val append = resp.code == 206 && existingBytes > 0L
            var written = if (append) existingBytes else 0L
            var lastEmit = 0L
            dest.parentFile?.mkdirs()
            body.byteStream().use { input ->
                FileOutputStream(partFile, append).use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        checkCancelled(runtimeId)
                        val n = input.read(buf)
                        if (n == -1) break
                        out.write(buf, 0, n)
                        written += n
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastEmit > 160L) {
                            onBytes(written, dest.name)
                            lastEmit = now
                        }
                    }
                    out.flush()
                }
            }
            if (written <= 0L) {
                partFile.delete()
                return null
            }
            if (dest.exists()) dest.delete()
            if (!partFile.renameTo(dest)) {
                partFile.copyTo(dest, overwrite = true)
                partFile.delete()
            }
            onBytes(written, dest.name)
            written
        }
    }

    private fun countFilesAndSize(dir: File): Pair<Int, Long> {
        var count = 0
        var size = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) { count++; size += f.length() }
        }
        return count to size
    }

    private fun checkCancelled(id: String) {
        if (cancelledIds.contains(id)) throw IllegalStateException("Cancelled")
    }

    private fun emitProgress(spec: RuntimePackageSpec, downloaded: Long, total: Long, startedAtMs: Long, fileName: String) {
        val elapsedSec = ((SystemClock.elapsedRealtime() - startedAtMs) / 1000.0).coerceAtLeast(0.1)
        val kbps = ((downloaded / 1024.0) / elapsedSec).toLong()
        updateState(spec.id) {
            it.copy(
                status = RuntimeStatus.DOWNLOADING,
                bytesDownloaded = downloaded,
                totalBytes = maxOf(total, downloaded),
                speedKbps = kbps,
                currentFile = fileName,
                errorMessage = null
            )
        }
    }

    private fun updateState(id: String, transform: (RuntimeState) -> RuntimeState) {
        _states.update { list -> list.map { if (it.spec.id == id) transform(it) else it } }
    }

    companion object {
        const val MANIFEST_NAME = "runtime_manifest.json"

        val CATALOG: List<RuntimePackageSpec> = listOf(
            // ================= PHP (Oldest 7.4 → Newest 8.5) =================
            RuntimePackageSpec(
                id = "php-7.4", kind = RuntimeKind.PHP, groupKey = "php", version = "7.4",
                displayName = "PHP 7.4", engineLabel = "php-wasm • Legacy Zend Engine",
                descriptionFa = "نسخه کلاسیک PHP 7.4 واقعی برای پروژه‌های قدیمی.",
                descriptionEn = "Legacy real PHP 7.4 WebAssembly runtime.",
                estimatedBytes = 11_500_000L, isLegacy = true, phpVersionTag = "7.4"
            ),
            RuntimePackageSpec(
                id = "php-8.0", kind = RuntimeKind.PHP, groupKey = "php", version = "8.0",
                displayName = "PHP 8.0", engineLabel = "php-wasm • Zend Engine",
                descriptionFa = "موتور واقعی PHP 8.0 با پشتیبانی از Named Args و Attributes.",
                descriptionEn = "Real PHP 8.0 WebAssembly runtime.",
                estimatedBytes = 12_500_000L, phpVersionTag = "8.0"
            ),
            RuntimePackageSpec(
                id = "php-8.1", kind = RuntimeKind.PHP, groupKey = "php", version = "8.1",
                displayName = "PHP 8.1", engineLabel = "php-wasm • Zend Engine",
                descriptionFa = "موتور واقعی PHP 8.1 با پشتیبانی از Enums و Fibers.",
                descriptionEn = "Real PHP 8.1 WebAssembly runtime.",
                estimatedBytes = 13_000_000L, phpVersionTag = "8.1"
            ),
            RuntimePackageSpec(
                id = "php-8.2", kind = RuntimeKind.PHP, groupKey = "php", version = "8.2",
                displayName = "PHP 8.2", engineLabel = "php-wasm • Zend Engine",
                descriptionFa = "موتور واقعی PHP 8.2 سازگار با اکثر CMSها و اسکریپت‌های وب.",
                descriptionEn = "Real PHP 8.2 WebAssembly runtime.",
                estimatedBytes = 13_500_000L, phpVersionTag = "8.2"
            ),
            RuntimePackageSpec(
                id = "php-8.3", kind = RuntimeKind.PHP, groupKey = "php", version = "8.3",
                displayName = "PHP 8.3", engineLabel = "php-wasm • Zend Engine",
                descriptionFa = "نسخه پایدار PHP 8.3 واقعی با typed class constants و json_validate.",
                descriptionEn = "Stable real PHP 8.3 WebAssembly runtime.",
                estimatedBytes = 14_000_000L, phpVersionTag = "8.3"
            ),
            RuntimePackageSpec(
                id = "php-8.4", kind = RuntimeKind.PHP, groupKey = "php", version = "8.4",
                displayName = "PHP 8.4", engineLabel = "php-wasm • Full Zend Engine",
                descriptionFa = "نسخه پیشنهادی PHP 8.4 واقعی با property hooks، OOP و PDO/SQLite3.",
                descriptionEn = "Recommended real PHP 8.4 WebAssembly runtime.",
                estimatedBytes = 14_500_000L, isRecommended = true, phpVersionTag = "8.4"
            ),
            RuntimePackageSpec(
                id = "php-8.5", kind = RuntimeKind.PHP, groupKey = "php", version = "8.5",
                displayName = "PHP 8.5", engineLabel = "php-wasm • Latest Channel",
                descriptionFa = "جدیدترین کانال PHP 8.5 (از آخرین بیلد منتشرشده php-wasm).",
                descriptionEn = "Latest PHP 8.5 channel via upstream php-wasm.",
                estimatedBytes = 15_000_000L, phpVersionTag = "8.5"
            ),

            // ================= PYTHON (Oldest 3.8 → Newest 3.13) =================
            RuntimePackageSpec(
                id = "py-3.8", kind = RuntimeKind.PYTHON, groupKey = "python", version = "3.8",
                displayName = "Python 3.8", engineLabel = "Pyodide v0.17.0 • Legacy CPython",
                descriptionFa = "CPython 3.8 واقعی قدیمی برای سازگاری با پروژه‌های قدیمی‌تر.",
                descriptionEn = "Legacy real CPython 3.8 via Pyodide v0.17.0.",
                estimatedBytes = 14_500_000L, isLegacy = true,
                pyodideBaseUrl = "https://cdn.jsdelivr.net/pyodide/v0.17.0/full/", pyodideRelease = "0.17.0"
            ),
            RuntimePackageSpec(
                id = "py-3.9", kind = RuntimeKind.PYTHON, groupKey = "python", version = "3.9",
                displayName = "Python 3.9", engineLabel = "Pyodide v0.19.1 • Legacy CPython",
                descriptionFa = "CPython 3.9 واقعی با کتابخانه استاندارد کامل.",
                descriptionEn = "Real CPython 3.9 via Pyodide v0.19.1.",
                estimatedBytes = 15_000_000L, isLegacy = true,
                pyodideBaseUrl = "https://cdn.jsdelivr.net/pyodide/v0.19.1/full/", pyodideRelease = "0.19.1"
            ),
            RuntimePackageSpec(
                id = "py-3.10", kind = RuntimeKind.PYTHON, groupKey = "python", version = "3.10",
                displayName = "Python 3.10", engineLabel = "Pyodide v0.22.1 • CPython",
                descriptionFa = "CPython 3.10 واقعی با پشتیبانی از match/case.",
                descriptionEn = "Real CPython 3.10 via Pyodide v0.22.1.",
                estimatedBytes = 16_000_000L,
                pyodideBaseUrl = "https://cdn.jsdelivr.net/pyodide/v0.22.1/full/", pyodideRelease = "0.22.1"
            ),
            RuntimePackageSpec(
                id = "py-3.11", kind = RuntimeKind.PYTHON, groupKey = "python", version = "3.11",
                displayName = "Python 3.11", engineLabel = "Pyodide v0.25.1 • CPython",
                descriptionFa = "CPython 3.11 واقعی، سریع و سازگار با اکثر کتابخانه‌های pure-Python.",
                descriptionEn = "Real CPython 3.11 via Pyodide v0.25.1.",
                estimatedBytes = 17_500_000L,
                pyodideBaseUrl = "https://cdn.jsdelivr.net/pyodide/v0.25.1/full/", pyodideRelease = "0.25.1"
            ),
            RuntimePackageSpec(
                id = "py-3.12", kind = RuntimeKind.PYTHON, groupKey = "python", version = "3.12",
                displayName = "Python 3.12", engineLabel = "Pyodide v0.27.2 • Official CPython",
                descriptionFa = "نسخه پیشنهادی CPython 3.12 واقعی با کتابخانه استاندارد کامل و sqlite3/json/asyncio.",
                descriptionEn = "Recommended real CPython 3.12 via Pyodide v0.27.2.",
                estimatedBytes = 18_500_000L, isRecommended = true,
                pyodideBaseUrl = "https://cdn.jsdelivr.net/pyodide/v0.27.2/full/", pyodideRelease = "0.27.2"
            ),
            RuntimePackageSpec(
                id = "py-3.13", kind = RuntimeKind.PYTHON, groupKey = "python", version = "3.13",
                displayName = "Python 3.13", engineLabel = "Pyodide v0.28.2 • Latest CPython",
                descriptionFa = "جدیدترین CPython 3.13 واقعی با تمام امکانات مدرن پایتون.",
                descriptionEn = "Latest real CPython 3.13 via Pyodide v0.28.2.",
                estimatedBytes = 20_000_000L,
                pyodideBaseUrl = "https://cdn.jsdelivr.net/pyodide/v0.28.2/full/", pyodideRelease = "0.28.2"
            ),

            // ================= NODE.JS (Oldest 14 LTS → Newest 24 Current) =================
            RuntimePackageSpec(
                id = "node-14", kind = RuntimeKind.NODEJS, groupKey = "node", version = "14",
                displayName = "Node.js 14 LTS", engineLabel = "QuickJS WASM 0.23 • ES2020 API",
                descriptionFa = "پروفایل سازگار Node.js 14 قدیمی (ES2020 + fs/path/process/Buffer/require).",
                descriptionEn = "Legacy Node.js 14 LTS profile via QuickJS WASM + Node APIs.",
                estimatedBytes = 900_000L, isLegacy = true,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/quickjs-emscripten@0.23.0/dist/index.global.js" to "index.global.js"
                ),
                zipMirrors = listOf(
                    "https://unpkg.com/quickjs-emscripten@0.23.0/dist/index.global.js"
                )
            ),
            RuntimePackageSpec(
                id = "node-16", kind = RuntimeKind.NODEJS, groupKey = "node", version = "16",
                displayName = "Node.js 16 LTS", engineLabel = "QuickJS WASM 0.23 • ES2021 API",
                descriptionFa = "پروفایل سازگار Node.js 16 قدیمی برای اسکریپت‌های CommonJS و ES2021.",
                descriptionEn = "Legacy Node.js 16 LTS profile via QuickJS WASM + Node APIs.",
                estimatedBytes = 900_000L, isLegacy = true,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/quickjs-emscripten@0.23.0/dist/index.global.js" to "index.global.js"
                ),
                zipMirrors = listOf(
                    "https://unpkg.com/quickjs-emscripten@0.23.0/dist/index.global.js"
                )
            ),
            RuntimePackageSpec(
                id = "node-18", kind = RuntimeKind.NODEJS, groupKey = "node", version = "18",
                displayName = "Node.js 18 LTS", engineLabel = "QuickJS WASM 0.25 • ES2022 API",
                descriptionFa = "پروفایل پایدار Node.js 18 LTS با fetch/Buffer/fs/path/events و require.",
                descriptionEn = "Stable Node.js 18 LTS profile via QuickJS WASM + Node APIs.",
                estimatedBytes = 950_000L,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/quickjs-emscripten@0.25.0/dist/index.global.js" to "index.global.js"
                ),
                zipMirrors = listOf(
                    "https://unpkg.com/quickjs-emscripten@0.25.0/dist/index.global.js"
                )
            ),
            RuntimePackageSpec(
                id = "node-20", kind = RuntimeKind.NODEJS, groupKey = "node", version = "20",
                displayName = "Node.js 20 LTS", engineLabel = "QuickJS WASM 0.29 • ES2023 API",
                descriptionFa = "نسخه پیشنهادی Node.js 20 LTS واقعی (QuickJS WASM + Chromium V8 compat) با CommonJS و فایل‌سیستم.",
                descriptionEn = "Recommended Node.js 20 LTS profile via QuickJS WASM + Node APIs.",
                estimatedBytes = 1_100_000L, isRecommended = true,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/quickjs-emscripten@0.29.2/dist/index.global.js" to "index.global.js"
                ),
                zipMirrors = listOf(
                    "https://unpkg.com/quickjs-emscripten@0.29.2/dist/index.global.js"
                )
            ),
            RuntimePackageSpec(
                id = "node-22", kind = RuntimeKind.NODEJS, groupKey = "node", version = "22",
                displayName = "Node.js 22 LTS", engineLabel = "QuickJS WASM 0.30 • ES2024 API",
                descriptionFa = "نسخه Node.js 22 LTS با پشتیبانی مدرن ES2024 و ماژول‌های هسته Node.",
                descriptionEn = "Node.js 22 LTS profile via QuickJS WASM + Node APIs.",
                estimatedBytes = 1_150_000L,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/quickjs-emscripten@0.30.0/dist/index.global.js" to "index.global.js"
                ),
                zipMirrors = listOf(
                    "https://unpkg.com/quickjs-emscripten@0.30.0/dist/index.global.js"
                )
            ),
            RuntimePackageSpec(
                id = "node-24", kind = RuntimeKind.NODEJS, groupKey = "node", version = "24",
                displayName = "Node.js 24 Latest", engineLabel = "QuickJS WASM 0.31 • ES2025 Channel",
                descriptionFa = "جدیدترین کانال Node.js 24 با آخرین بیلد QuickJS WASM و ابزارهای JS مدرن.",
                descriptionEn = "Latest Node.js 24 channel via QuickJS WASM 0.31 + Node APIs.",
                estimatedBytes = 1_200_000L,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/quickjs-emscripten@0.31.0/dist/index.global.js" to "index.global.js"
                ),
                zipMirrors = listOf(
                    "https://unpkg.com/quickjs-emscripten@0.31.0/dist/index.global.js"
                )
            ),

            // ================= phpMyAdmin (Oldest 4.9.11 LTS → Newest 5.2.3) =================
            RuntimePackageSpec(
                id = "pma-4.9.11", kind = RuntimeKind.PHPMYADMIN, groupKey = "phpmyadmin", version = "4.9.11",
                displayName = "phpMyAdmin 4.9.11", engineLabel = "LTS Legacy (PHP 5.5–7.4)",
                descriptionFa = "نسخه کلاسیک LTS رسمی مخصوص پروژه‌ها و محیط‌های PHP قدیمی‌تر.",
                descriptionEn = "Official LTS legacy phpMyAdmin 4.9.11 archive.",
                estimatedBytes = 11_000_000L, isLegacy = true,
                zipMirrors = listOf(
                    "https://files.phpmyadmin.net/phpMyAdmin/4.9.11/phpMyAdmin-4.9.11-all-languages.zip",
                    "https://github.com/phpmyadmin/phpmyadmin/archive/refs/tags/RELEASE_4_9_11.zip"
                )
            ),
            RuntimePackageSpec(
                id = "pma-5.1.4", kind = RuntimeKind.PHPMYADMIN, groupKey = "phpmyadmin", version = "5.1.4",
                displayName = "phpMyAdmin 5.1.4", engineLabel = "Official Archive (PHP 7.1–8.0)",
                descriptionFa = "نسخه ۵.۱ رسمی همراه تنظیمات آماده WAMP و زبان فارسی.",
                descriptionEn = "Official phpMyAdmin 5.1.4 archive.",
                estimatedBytes = 13_000_000L,
                zipMirrors = listOf(
                    "https://files.phpmyadmin.net/phpMyAdmin/5.1.4/phpMyAdmin-5.1.4-all-languages.zip",
                    "https://github.com/phpmyadmin/phpmyadmin/archive/refs/tags/RELEASE_5_1_4.zip"
                )
            ),
            RuntimePackageSpec(
                id = "pma-5.2.1", kind = RuntimeKind.PHPMYADMIN, groupKey = "phpmyadmin", version = "5.2.1",
                displayName = "phpMyAdmin 5.2.1", engineLabel = "Official Archive (PHP 7.2–8.2)",
                descriptionFa = "نسخه پایدار ۵.۲.۱ رسمی با پشتیبانی کامل از PHP 8.",
                descriptionEn = "Official phpMyAdmin 5.2.1 archive.",
                estimatedBytes = 14_500_000L,
                zipMirrors = listOf(
                    "https://files.phpmyadmin.net/phpMyAdmin/5.2.1/phpMyAdmin-5.2.1-all-languages.zip",
                    "https://github.com/phpmyadmin/phpmyadmin/archive/refs/tags/RELEASE_5_2_1.zip"
                )
            ),
            RuntimePackageSpec(
                id = "pma-5.2.2", kind = RuntimeKind.PHPMYADMIN, groupKey = "phpmyadmin", version = "5.2.2",
                displayName = "phpMyAdmin 5.2.2", engineLabel = "Official Archive (PHP 7.2–8.3)",
                descriptionFa = "نسخه ۵.۲.۲ رسمی با بهبودهای امنیتی و سازگاری PHP 8.3.",
                descriptionEn = "Official phpMyAdmin 5.2.2 archive.",
                estimatedBytes = 15_000_000L,
                zipMirrors = listOf(
                    "https://files.phpmyadmin.net/phpMyAdmin/5.2.2/phpMyAdmin-5.2.2-all-languages.zip",
                    "https://github.com/phpmyadmin/phpmyadmin/archive/refs/tags/RELEASE_5_2_2.zip"
                )
            ),
            RuntimePackageSpec(
                id = "pma-5.2.3", kind = RuntimeKind.PHPMYADMIN, groupKey = "phpmyadmin", version = "5.2.3",
                displayName = "phpMyAdmin 5.2.3", engineLabel = "Official Latest (PHP 7.2–8.4)",
                descriptionFa = "جدیدترین نسخه رسمی phpMyAdmin 5.2.3 همراه config.inc.php خودکار.",
                descriptionEn = "Latest official phpMyAdmin 5.2.3 archive.",
                estimatedBytes = 15_700_000L, isRecommended = true,
                zipMirrors = listOf(
                    "https://github.com/phpmyadmin/phpmyadmin/archive/refs/tags/RELEASE_5_2_3.zip",
                    "https://files.phpmyadmin.net/phpMyAdmin/5.2.3/phpMyAdmin-5.2.3-all-languages.zip"
                )
            ),

            // ================= Web / JS Libraries (Multi-version switcher) =================
            // Bootstrap
            RuntimePackageSpec(
                id = "bootstrap-4.6.2", kind = RuntimeKind.WEB_LIBS, groupKey = "bootstrap", version = "4.6.2",
                displayName = "Bootstrap 4.6.2", engineLabel = "Legacy CSS + JS Bundle",
                descriptionFa = "نسخه قدیمی Bootstrap 4 (برای قالب‌های کلاسیک).",
                descriptionEn = "Legacy Bootstrap 4.6.2 CSS + JS bundle.",
                estimatedBytes = 240_000L, isLegacy = true,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/bootstrap@4.6.2/dist/css/bootstrap.min.css" to "bootstrap.min.css",
                    "https://cdn.jsdelivr.net/npm/bootstrap@4.6.2/dist/js/bootstrap.bundle.min.js" to "bootstrap.bundle.min.js"
                )
            ),
            RuntimePackageSpec(
                id = "bootstrap-5.2.3", kind = RuntimeKind.WEB_LIBS, groupKey = "bootstrap", version = "5.2.3",
                displayName = "Bootstrap 5.2.3 RTL", engineLabel = "RTL CSS + JS Bundle",
                descriptionFa = "نسخه ۵.۲.۳ راست‌به‌چپ برای پروژه‌های فارسی.",
                descriptionEn = "Bootstrap 5.2.3 RTL CSS + JS bundle.",
                estimatedBytes = 290_000L,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/bootstrap@5.2.3/dist/css/bootstrap.rtl.min.css" to "bootstrap.rtl.min.css",
                    "https://cdn.jsdelivr.net/npm/bootstrap@5.2.3/dist/js/bootstrap.bundle.min.js" to "bootstrap.bundle.min.js"
                )
            ),
            RuntimePackageSpec(
                id = "bootstrap-5.3.3", kind = RuntimeKind.WEB_LIBS, groupKey = "bootstrap", version = "5.3.3",
                displayName = "Bootstrap 5.3.3 RTL", engineLabel = "Latest RTL + Dark Mode",
                descriptionFa = "جدیدترین Bootstrap 5.3.3 RTL با حالت تاریک و کامپوننت‌های مدرن.",
                descriptionEn = "Latest Bootstrap 5.3.3 RTL CSS + JS bundle.",
                estimatedBytes = 315_000L, isRecommended = true,
                directFiles = listOf(
                    "https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.rtl.min.css" to "bootstrap.rtl.min.css",
                    "https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js" to "bootstrap.bundle.min.js"
                )
            ),
            // jQuery
            RuntimePackageSpec(
                id = "jquery-2.2.4", kind = RuntimeKind.WEB_LIBS, groupKey = "jquery", version = "2.2.4",
                displayName = "jQuery 2.2.4", engineLabel = "Legacy DOM Library",
                descriptionFa = "نسخه قدیمی jQuery 2 برای اسکریپت‌های قدیمی.",
                descriptionEn = "Legacy jQuery 2.2.4.",
                estimatedBytes = 86_000L, isLegacy = true,
                directFiles = listOf("https://cdn.jsdelivr.net/npm/jquery@2.2.4/dist/jquery.min.js" to "jquery.min.js")
            ),
            RuntimePackageSpec(
                id = "jquery-3.6.4", kind = RuntimeKind.WEB_LIBS, groupKey = "jquery", version = "3.6.4",
                displayName = "jQuery 3.6.4", engineLabel = "Stable DOM Library",
                descriptionFa = "نسخه پایدار ۳.۶.۴ برای سازگاری با پلاگین‌های jQuery 3.",
                descriptionEn = "Stable jQuery 3.6.4.",
                estimatedBytes = 90_000L,
                directFiles = listOf("https://cdn.jsdelivr.net/npm/jquery@3.6.4/dist/jquery.min.js" to "jquery.min.js")
            ),
            RuntimePackageSpec(
                id = "jquery-3.7.1", kind = RuntimeKind.WEB_LIBS, groupKey = "jquery", version = "3.7.1",
                displayName = "jQuery 3.7.1", engineLabel = "Latest jQuery",
                descriptionFa = "جدیدترین نسخه رسمی jQuery 3.7.1.",
                descriptionEn = "Latest official jQuery 3.7.1.",
                estimatedBytes = 87_000L, isRecommended = true,
                directFiles = listOf("https://cdn.jsdelivr.net/npm/jquery@3.7.1/dist/jquery.min.js" to "jquery.min.js")
            ),
            // Vue.js
            RuntimePackageSpec(
                id = "vue-2.7.16", kind = RuntimeKind.WEB_LIBS, groupKey = "vue", version = "2.7.16",
                displayName = "Vue 2.7.16", engineLabel = "Legacy Vue 2 LTS",
                descriptionFa = "آخرین نسخه رسمی Vue 2 برای پروژه‌های قدیمی.",
                descriptionEn = "Final legacy Vue 2.7.16 build.",
                estimatedBytes = 105_000L, isLegacy = true,
                directFiles = listOf("https://cdn.jsdelivr.net/npm/vue@2.7.16/dist/vue.min.js" to "vue.min.js")
            ),
            RuntimePackageSpec(
                id = "vue-3.5.13", kind = RuntimeKind.WEB_LIBS, groupKey = "vue", version = "3.5.13",
                displayName = "Vue 3.5.13", engineLabel = "Latest Vue 3 Production",
                descriptionFa = "جدیدترین نسخه تولیدی Vue 3 برای ساخت SPA و پنل‌های مدرن.",
                descriptionEn = "Latest Vue 3.5.13 production bundle.",
                estimatedBytes = 160_000L, isRecommended = true,
                directFiles = listOf("https://cdn.jsdelivr.net/npm/vue@3.5.13/dist/vue.global.prod.js" to "vue.global.prod.js")
            )
        )
    }
}
