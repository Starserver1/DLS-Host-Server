package com.DLS.Host.ir.data

import android.content.Context
import android.os.SystemClock
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Downloads curated frontend/web modules, official phpMyAdmin source archive,
 * GitHub repository archives (owner/repo), and direct web asset URLs with real
 * byte-level progress, speed tracking, cancel support, and Zip Slip protection.
 */
class ModuleDownloadManager(
    context: Context,
    private val webRootDir: File,
    private val pmaPackageManager: PhpMyAdminPackageManager
) {
    private val vendorDir = File(webRootDir, "vendor").apply { mkdirs() }
    private val downloadsDir = File(webRootDir, "downloads").apply { mkdirs() }
    private val pyLibsDir = File(webRootDir, "py_libs").apply { mkdirs() }
    private val packagesDir = File(context.filesDir, "packages").apply { mkdirs() }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    fun getCuratedCatalog(): List<DownloadModuleItem> = listOf(
        DownloadModuleItem(
            id = "phpmyadmin",
            title = "phpMyAdmin (نسخه رسمی)",
            version = PhpMyAdminPackageManager.VERSION,
            description = "بسته کامل چندزبانه از files.phpmyadmin.net همراه ساخت خودکار config.inc.php با تنظیمات root.",
            category = ModuleCategory.DB_PHP,
            urls = listOf(PhpMyAdminPackageManager.OFFICIAL_ZIP_URL to "phpmyadmin.zip"),
            isZipArchive = true,
            installToWebRoot = false,
            folderName = "phpmyadmin-${PhpMyAdminPackageManager.VERSION}",
            estimatedBytes = PhpMyAdminPackageManager.ESTIMATED_SIZE_BYTES
        ),
        DownloadModuleItem(
            id = "bootstrap-rtl",
            title = "Bootstrap 5 RTL + JS",
            version = "5.3.3",
            description = "فریمورک طراحی ریسپانسیو راست‌به‌چپ برای پروژه‌های فارسی به‌صورت آفلاین.",
            category = ModuleCategory.WEB_JS,
            urls = listOf(
                "https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.rtl.min.css" to "bootstrap.rtl.min.css",
                "https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js" to "bootstrap.bundle.min.js"
            ),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "bootstrap",
            estimatedBytes = 315_000L,
            htmlSnippet = "<link rel=\"stylesheet\" href=\"/vendor/bootstrap/bootstrap.rtl.min.css\">\n<script src=\"/vendor/bootstrap/bootstrap.bundle.min.js\"></script>"
        ),
        DownloadModuleItem(
            id = "alpinejs",
            title = "Alpine.js",
            version = "3.x",
            description = "فریمورک سبک و مدرن جاوااسکریپت برای صفحات تعاملی بدون نیاز به بیلد.",
            category = ModuleCategory.WEB_JS,
            urls = listOf("https://cdn.jsdelivr.net/npm/alpinejs@3/dist/cdn.min.js" to "alpine.min.js"),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "alpine",
            estimatedBytes = 45_000L,
            htmlSnippet = "<script defer src=\"/vendor/alpine/alpine.min.js\"></script>"
        ),
        DownloadModuleItem(
            id = "vue3",
            title = "Vue 3 (Production)",
            version = "3.x",
            description = "کتابخانه کامل Vue.js نسخه تولیدی برای ساخت SPA و کامپوننت‌های وب آفلاین.",
            category = ModuleCategory.WEB_JS,
            urls = listOf("https://cdn.jsdelivr.net/npm/vue@3/dist/vue.global.prod.js" to "vue.global.prod.js"),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "vue",
            estimatedBytes = 155_000L,
            htmlSnippet = "<script src=\"/vendor/vue/vue.global.prod.js\"></script>"
        ),
        DownloadModuleItem(
            id = "jquery",
            title = "jQuery",
            version = "3.7.1",
            description = "کتابخانه محبوب مدیریت DOM و درخواست‌های AJAX برای پروژه‌های کلاسیک و PHP.",
            category = ModuleCategory.WEB_JS,
            urls = listOf("https://cdn.jsdelivr.net/npm/jquery@3.7.1/dist/jquery.min.js" to "jquery.min.js"),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "jquery",
            estimatedBytes = 87_000L,
            htmlSnippet = "<script src=\"/vendor/jquery/jquery.min.js\"></script>"
        ),
        DownloadModuleItem(
            id = "axios",
            title = "Axios HTTP Client",
            version = "1.x",
            description = "کلاینت قدرتمند ارسال درخواست‌های GET/POST به APIهای محلی و خارجی.",
            category = ModuleCategory.WEB_JS,
            urls = listOf("https://cdn.jsdelivr.net/npm/axios/dist/axios.min.js" to "axios.min.js"),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "axios",
            estimatedBytes = 55_000L,
            htmlSnippet = "<script src=\"/vendor/axios/axios.min.js\"></script>"
        ),
        DownloadModuleItem(
            id = "chartjs",
            title = "Chart.js",
            version = "4.x",
            description = "ساخت نمودارهای تعاملی خطی، میله‌ای و دایره‌ای در صفحات وب لوکال.",
            category = ModuleCategory.WEB_JS,
            urls = listOf("https://cdn.jsdelivr.net/npm/chart.js/dist/chart.umd.min.js" to "chart.umd.min.js"),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "chartjs",
            estimatedBytes = 205_000L,
            htmlSnippet = "<script src=\"/vendor/chartjs/chart.umd.min.js\"></script>"
        ),
        DownloadModuleItem(
            id = "picocss",
            title = "Pico.css",
            version = "2.x",
            description = "استایل تمیز و مینیمال بدون نیاز به کلاس‌های پیچیده برای فرم‌ها و پنل‌ها.",
            category = ModuleCategory.WEB_JS,
            urls = listOf("https://cdn.jsdelivr.net/npm/@picocss/pico@2/css/pico.min.css" to "pico.min.css"),
            isZipArchive = false,
            installToWebRoot = true,
            folderName = "pico",
            estimatedBytes = 82_000L,
            htmlSnippet = "<link rel=\"stylesheet\" href=\"/vendor/pico/pico.min.css\">"
        )
    ).map { resolveDiskStatus(it) }

    fun scanCustomDownloads(): List<DownloadModuleItem> {
        val result = mutableListOf<DownloadModuleItem>()
        val curatedFolders = getCuratedCatalog().filter { it.installToWebRoot }.map { it.folderName }.toSet()

        // 1. GitHub repos & direct downloads in /public_html/downloads/
        downloadsDir.listFiles()?.sortedByDescending { it.lastModified() }?.forEach { f ->
            val (count, size) = if (f.isDirectory) countFilesAndSize(f) else (1 to f.length())
            result.add(
                DownloadModuleItem(
                    id = "custom_${f.name}",
                    title = f.name,
                    version = "GitHub / URL",
                    description = if (f.isDirectory) "پوشه دانلودشده در /public_html/downloads/${f.name}" else "فایل دانلودشده در /public_html/downloads/${f.name}",
                    category = ModuleCategory.GITHUB,
                    urls = emptyList(),
                    isZipArchive = false,
                    installToWebRoot = true,
                    folderName = f.name,
                    estimatedBytes = size,
                    state = PackageDownloadState.INSTALLED,
                    installedFilesCount = count,
                    diskSizeBytes = size,
                    installRelativePath = "downloads/${f.name}"
                )
            )
        }

        // 2. Extra npm / composer packages in /public_html/vendor/ (installed via terminal or hub)
        vendorDir.listFiles()?.filter { it.isDirectory && it.name !in curatedFolders }
            ?.sortedBy { it.name }?.forEach { f ->
                val (count, size) = countFilesAndSize(f)
                val mainFile = f.listFiles()?.firstOrNull { it.isFile }
                val snippet = when (mainFile?.extension?.lowercase(Locale.US)) {
                    "css" -> "<link rel=\"stylesheet\" href=\"/vendor/${f.name}/${mainFile.name}\">"
                    "js" -> "<script src=\"/vendor/${f.name}/${mainFile.name}\"></script>"
                    else -> ""
                }
                result.add(
                    DownloadModuleItem(
                        id = "npm_${f.name}",
                        title = f.name,
                        version = "npm / vendor",
                        description = "پکیج نصب‌شده در /public_html/vendor/${f.name}",
                        category = ModuleCategory.WEB_JS,
                        urls = emptyList(),
                        isZipArchive = false,
                        installToWebRoot = true,
                        folderName = f.name,
                        estimatedBytes = size,
                        htmlSnippet = snippet,
                        state = PackageDownloadState.INSTALLED,
                        installedFilesCount = count,
                        diskSizeBytes = size,
                        installRelativePath = "vendor/${f.name}"
                    )
                )
            }

        // 3. Pure-Python packages in /public_html/py_libs/ (installed via pip)
        pyLibsDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }?.forEach { f ->
            val (count, size) = countFilesAndSize(f)
            result.add(
                DownloadModuleItem(
                    id = "pip_${f.name}",
                    title = f.name,
                    version = "PyPI / pip",
                    description = "کتابخانه پایتون خالص در /public_html/py_libs/${f.name}",
                    category = ModuleCategory.PYTHON,
                    urls = emptyList(),
                    isZipArchive = false,
                    installToWebRoot = true,
                    folderName = f.name,
                    estimatedBytes = size,
                    state = PackageDownloadState.INSTALLED,
                    installedFilesCount = count,
                    diskSizeBytes = size,
                    installRelativePath = "py_libs/${f.name}"
                )
            )
        }
        return result
    }

    private fun resolveDiskStatus(item: DownloadModuleItem): DownloadModuleItem {
        if (item.id == "phpmyadmin") {
            val pma = pmaPackageManager.checkInstalled()
            return item.copy(
                state = pma.state,
                installedFilesCount = pma.extractedFilesCount,
                diskSizeBytes = pma.diskSizeBytes,
                installRelativePath = "packages/phpmyadmin-${PhpMyAdminPackageManager.VERSION}"
            )
        }
        val target = targetDirFor(item)
        if (!target.exists()) return item.copy(state = PackageDownloadState.IDLE, installedFilesCount = 0, diskSizeBytes = 0L)
        val (count, size) = countFilesAndSize(target)
        return if (count > 0) {
            item.copy(
                state = PackageDownloadState.INSTALLED,
                installedFilesCount = count,
                diskSizeBytes = size,
                installRelativePath = "vendor/${item.folderName}"
            )
        } else item
    }

    fun targetDirFor(item: DownloadModuleItem): File = when {
        item.id == "phpmyadmin" -> File(packagesDir, item.folderName)
        item.category == ModuleCategory.PYTHON -> File(pyLibsDir, item.folderName)
        item.category == ModuleCategory.GITHUB -> File(downloadsDir, item.folderName)
        item.installToWebRoot -> File(vendorDir, item.folderName)
        else -> File(packagesDir, item.folderName)
    }

    fun cancel(id: String) {
        cancelledIds.add(id)
        if (id == "phpmyadmin") pmaPackageManager.cancel()
        activeCalls.remove(id)?.cancel()
    }

    fun cancelAll() {
        cancelledIds.addAll(activeCalls.keys)
        activeCalls.values.forEach { runCatching { it.cancel() } }
        activeCalls.clear()
        pmaPackageManager.cancel()
    }

    fun deleteItem(item: DownloadModuleItem): Boolean {
        cancel(item.id)
        if (item.id == "phpmyadmin") {
            pmaPackageManager.deleteInstalled()
            return true
        }
        val target = targetDirFor(item)
        return if (target.exists()) target.deleteRecursively() else true
    }

    fun downloadCatalogItem(
        item: DownloadModuleItem,
        dbUser: String,
        dbPass: String,
        onProgress: (DownloadModuleItem) -> Unit
    ): DownloadModuleItem {
        cancelledIds.remove(item.id)
        if (item.id == "phpmyadmin") {
            val res = pmaPackageManager.downloadAndExtract(dbUser, dbPass) { pma ->
                onProgress(
                    item.copy(
                        state = pma.state,
                        bytesDownloaded = pma.bytesDownloaded,
                        totalBytes = pma.totalBytes,
                        speedKbps = pma.speedKbps,
                        installedFilesCount = pma.extractedFilesCount,
                        diskSizeBytes = pma.diskSizeBytes,
                        installRelativePath = "packages/${item.folderName}",
                        errorMessage = pma.errorMessage
                    )
                )
            }
            return item.copy(
                state = res.state,
                installedFilesCount = res.extractedFilesCount,
                diskSizeBytes = res.diskSizeBytes,
                installRelativePath = "packages/${item.folderName}",
                errorMessage = res.errorMessage
            )
        }

        val destDir = targetDirFor(item).apply { mkdirs() }
        var totalDone = 0L
        val startedAt = SystemClock.elapsedRealtime()
        var lastEmit = 0L

        return try {
            for ((url, fileName) in item.urls) {
                if (cancelledIds.contains(item.id)) return item.copy(state = PackageDownloadState.IDLE, errorMessage = "دانلود لغو شد")
                val outFile = File(destDir, fileName)
                val req = Request.Builder().url(url).header("User-Agent", "LocalServer-Android/1.0").build()
                val call = client.newCall(req)
                activeCalls[item.id] = call

                call.execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return item.copy(state = PackageDownloadState.ERROR, errorMessage = "خطای دانلود HTTP ${resp.code}")
                    }
                    val body = resp.body ?: return item.copy(state = PackageDownloadState.ERROR, errorMessage = "پاسخ خالی از سرور")
                    val contentLen = body.contentLength().takeIf { it > 0L } ?: item.estimatedBytes
                    body.byteStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                if (cancelledIds.contains(item.id)) {
                                    outFile.delete()
                                    return item.copy(state = PackageDownloadState.IDLE, errorMessage = "دانلود لغو شد")
                                }
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                totalDone += read
                                val now = SystemClock.elapsedRealtime()
                                if (now - lastEmit > 140L) {
                                    val sec = ((now - startedAt) / 1000.0).coerceAtLeast(0.1)
                                    onProgress(
                                        item.copy(
                                            state = PackageDownloadState.DOWNLOADING,
                                            bytesDownloaded = totalDone,
                                            totalBytes = maxOf(item.estimatedBytes, contentLen, totalDone),
                                            speedKbps = ((totalDone / 1024.0) / sec).toLong()
                                        )
                                    )
                                    lastEmit = now
                                }
                            }
                        }
                    }
                }
            }
            activeCalls.remove(item.id)
            val (count, size) = countFilesAndSize(destDir)
            item.copy(
                state = PackageDownloadState.INSTALLED,
                bytesDownloaded = size,
                totalBytes = size,
                installedFilesCount = count,
                diskSizeBytes = size,
                installRelativePath = "vendor/${item.folderName}"
            )
        } catch (e: Exception) {
            activeCalls.remove(item.id)
            if (cancelledIds.contains(item.id)) item.copy(state = PackageDownloadState.IDLE)
            else item.copy(state = PackageDownloadState.ERROR, errorMessage = e.message ?: "خطا در دانلود ماژول")
        }
    }

    /**
     * Resolves either a GitHub repo ("owner/repo" or "https://github.com/owner/repo")
     * or a direct HTTPS/HTTP URL, downloads it, and safely extracts ZIP archives into public_html/downloads/.
     */
    fun downloadFromGitHubOrUrl(
        rawInput: String,
        onProgress: (DownloadModuleItem) -> Unit
    ): Result<DownloadModuleItem> {
        val input = rawInput.trim()
        if (input.isEmpty()) return Result.failure(IllegalArgumentException("لینک یا نام مخزن گیت‌هاب را وارد کنید."))

        val resolved = resolveGitHubOrDirectUrl(input)
            ?: return Result.failure(IllegalArgumentException("فرمت لینک یا مخزن نامعتبر است. نمونه: owner/repo یا https://..."))

        val (downloadUrl, baseName, isZip) = resolved
        val lowerExt = baseName.substringAfterLast('.', "").lowercase(Locale.US)
        if (lowerExt in BLOCKED_BINARY_EXTS) {
            return Result.failure(IllegalArgumentException("دانلود فایل اجرایی (.$lowerExt) به دلیل محدودیت امنیتی اندروید مجاز نیست."))
        }

        val itemId = "custom_$baseName"
        val stub = DownloadModuleItem(
            id = itemId,
            title = baseName,
            version = if (downloadUrl.contains("github.com")) "GitHub" else "URL",
            description = downloadUrl,
            category = ModuleCategory.GITHUB,
            urls = listOf(downloadUrl to baseName),
            isZipArchive = isZip,
            installToWebRoot = true,
            folderName = baseName.removeSuffix(".zip"),
            estimatedBytes = 1_000_000L,
            state = PackageDownloadState.DOWNLOADING
        )
        cancelledIds.remove(itemId)
        onProgress(stub)

        val tempZip = File(packagesDir, "tmp_${System.currentTimeMillis()}.zip")
        val target = if (isZip) File(downloadsDir, baseName.removeSuffix(".zip")) else File(downloadsDir, baseName)

        return try {
            val req = Request.Builder().url(downloadUrl).header("User-Agent", "LocalServer-Android/1.0").build()
            val call = client.newCall(req)
            activeCalls[itemId] = call

            var downloaded = 0L
            val startedAt = SystemClock.elapsedRealtime()
            var lastEmit = 0L

            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("خطا در دانلود (HTTP ${resp.code})"))
                }
                val body = resp.body ?: return Result.failure(IllegalStateException("پاسخ سرور خالی است"))
                val totalLen = body.contentLength().takeIf { it > 0L } ?: 1_500_000L
                val destFile = if (isZip) tempZip else target
                destFile.parentFile?.mkdirs()

                body.byteStream().use { inputStream ->
                    FileOutputStream(destFile).use { output ->
                        val buf = ByteArray(24 * 1024)
                        while (true) {
                            if (cancelledIds.contains(itemId)) {
                                destFile.delete()
                                return Result.failure(IllegalStateException("دانلود لغو شد"))
                            }
                            val read = inputStream.read(buf)
                            if (read == -1) break
                            output.write(buf, 0, read)
                            downloaded += read
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastEmit > 160L) {
                                val sec = ((now - startedAt) / 1000.0).coerceAtLeast(0.1)
                                onProgress(
                                    stub.copy(
                                        state = PackageDownloadState.DOWNLOADING,
                                        bytesDownloaded = downloaded,
                                        totalBytes = maxOf(totalLen, downloaded),
                                        speedKbps = ((downloaded / 1024.0) / sec).toLong()
                                    )
                                )
                                lastEmit = now
                            }
                        }
                    }
                }
            }
            activeCalls.remove(itemId)

            if (isZip) {
                onProgress(stub.copy(state = PackageDownloadState.EXTRACTING, bytesDownloaded = downloaded, totalBytes = downloaded))
                if (target.exists()) target.deleteRecursively()
                target.mkdirs()
                val canonical = target.canonicalFile
                var count = 0
                ZipInputStream(BufferedInputStream(FileInputStream(tempZip))).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        val stripped = entry.name.substringAfter('/', missingDelimiterValue = entry.name)
                        if (stripped.isBlank()) { zis.closeEntry(); continue }
                        val ext = stripped.substringAfterLast('.', "").lowercase(Locale.US)
                        if (ext in BLOCKED_BINARY_EXTS) { zis.closeEntry(); continue }
                        val outFile = File(target, stripped).canonicalFile
                        if (!outFile.startsWith(canonical)) { zis.closeEntry(); continue }
                        if (entry.isDirectory) outFile.mkdirs()
                        else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { zis.copyTo(it) }
                            count++
                        }
                        zis.closeEntry()
                    }
                }
                tempZip.delete()
                val (_, size) = countFilesAndSize(target)
                Result.success(
                    stub.copy(
                        state = PackageDownloadState.INSTALLED,
                        installedFilesCount = count,
                        diskSizeBytes = size,
                        installRelativePath = "downloads/${target.name}"
                    )
                )
            } else {
                Result.success(
                    stub.copy(
                        state = PackageDownloadState.INSTALLED,
                        installedFilesCount = 1,
                        diskSizeBytes = target.length(),
                        installRelativePath = "downloads/${target.name}"
                    )
                )
            }
        } catch (e: Exception) {
            activeCalls.remove(itemId)
            runCatching { tempZip.delete() }
            Result.failure(e)
        }
    }

    /**
     * Installs any npm/JS package directly from jsDelivr CDN into /public_html/vendor/<pkg>/
     * and records it inside package.json dependencies.
     */
    fun installNpmPackage(
        rawName: String,
        onStatus: (String) -> Unit = {}
    ): Result<DownloadModuleItem> {
        val pkgSpec = rawName.trim()
        if (pkgSpec.isEmpty()) return Result.failure(IllegalArgumentException("نام پکیج npm را وارد کنید (مثلاً lodash یا dayjs)"))
        val pkgOnly = pkgSpec.substringBefore('@').ifBlank { pkgSpec }
        val safeName = pkgOnly.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (safeName.isBlank()) return Result.failure(IllegalArgumentException("نام پکیج نامعتبر است"))

        // If curated match exists, download the curated bundle cleanly
        val curated = getCuratedCatalog().firstOrNull {
            it.id.equals(safeName, true) || it.folderName.equals(safeName, true)
        }
        if (curated != null && curated.id != "phpmyadmin") {
            onStatus("Installing curated package ${curated.title}...")
            val res = downloadCatalogItem(curated, "root", "") {}
            return if (res.state == PackageDownloadState.INSTALLED) {
                recordPackageJsonDep(pkgOnly, curated.version)
                Result.success(res)
            } else Result.failure(IllegalStateException(res.errorMessage ?: "خطا در نصب $pkgSpec"))
        }

        val url = "https://cdn.jsdelivr.net/npm/$pkgSpec"
        onStatus("Fetching $url ...")
        return try {
            val req = Request.Builder().url(url).header("User-Agent", "LocalServer-Android/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return Result.failure(IllegalStateException("پکیج '$pkgSpec' یافت نشد (HTTP ${resp.code})"))
                }
                val body = resp.body ?: return Result.failure(IllegalStateException("پاسخ خالی از jsDelivr"))
                val ctype = resp.header("Content-Type", "").orEmpty().lowercase(Locale.US)
                val ext = when {
                    ctype.contains("css") -> "css"
                    ctype.contains("json") -> "json"
                    else -> "js"
                }
                val bytes = body.bytes()
                val destDir = File(vendorDir, safeName).apply { mkdirs() }
                val fileName = "$safeName.min.$ext"
                File(destDir, fileName).writeBytes(bytes)
                recordPackageJsonDep(pkgOnly, "latest (jsDelivr)")
                val snippet = if (ext == "css") {
                    "<link rel=\"stylesheet\" href=\"/vendor/$safeName/$fileName\">"
                } else {
                    "<script src=\"/vendor/$safeName/$fileName\"></script>"
                }
                Result.success(
                    DownloadModuleItem(
                        id = "npm_$safeName",
                        title = safeName,
                        version = "jsDelivr",
                        description = "پکیج نصب‌شده از npm/jsDelivr در /public_html/vendor/$safeName/$fileName",
                        category = ModuleCategory.WEB_JS,
                        urls = listOf(url to fileName),
                        isZipArchive = false,
                        installToWebRoot = true,
                        folderName = safeName,
                        estimatedBytes = bytes.size.toLong(),
                        htmlSnippet = snippet,
                        state = PackageDownloadState.INSTALLED,
                        installedFilesCount = 1,
                        diskSizeBytes = bytes.size.toLong(),
                        installRelativePath = "vendor/$safeName"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Queries PyPI JSON API, locates a pure-Python universal wheel (*-none-any.whl),
     * downloads it, and extracts only safe source files into /public_html/py_libs/<pkg>/.
     */
    fun installPipPackage(
        rawName: String,
        onStatus: (String) -> Unit = {},
        visited: MutableSet<String> = mutableSetOf()
    ): Result<DownloadModuleItem> {
        // «name==1.2» یا «name[extra]>=1,<2»
        val requirement = rawName.trim()
        val namePart = requirement.takeWhile { it.isLetterOrDigit() || it in "._-" }
        val versionSpec = requirement.drop(namePart.length)
            .replace(Regex("\\[[^\\]]*\\]"), "")
            .replace("(", "").replace(")", "").replace(" ", "")
        val pkgName = namePart.lowercase(Locale.US)
        visited.add(pkgName)
        if (pkgName.isEmpty()) return Result.failure(IllegalArgumentException("نام پکیج پایتون را وارد کنید (مثلاً colorama یا tabulate)"))

        val metaUrl = "https://pypi.org/pypi/$pkgName/json"
        onStatus("Querying PyPI: $pkgName ...")
        return try {
            val req = Request.Builder().url(metaUrl).header("User-Agent", "LocalServer-Android/1.0").build()
            val metaJson = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return Result.failure(IllegalStateException("پکیج '$pkgName' در PyPI یافت نشد (HTTP ${resp.code})"))
                resp.body?.string() ?: return Result.failure(IllegalStateException("پاسخ خالی از PyPI"))
            }
            var root = JSONObject(metaJson)
            if (versionSpec.isNotEmpty()) {
                val releases = root.getJSONObject("releases")
                val chosen = releases.keys().asSequence()
                    .filter { v -> PipVersions.matches(v, versionSpec) }
                    .filter { v ->
                        val files = releases.getJSONArray(v)
                        (0 until files.length()).any {
                            val f = files.getJSONObject(it)
                            f.optString("filename").endsWith("-none-any.whl", ignoreCase = true) && !f.optBoolean("yanked")
                        }
                    }
                    .maxWithOrNull { x, y -> PipVersions.compare(x, y) }
                    ?: return Result.failure(IllegalStateException("نسخه‌ای از '$pkgName' با شرط $versionSpec پیدا نشد"))
                val versionReq = Request.Builder().url("https://pypi.org/pypi/$pkgName/$chosen/json")
                    .header("User-Agent", "LocalServer-Android/1.0").build()
                root = client.newCall(versionReq).execute().use { resp ->
                    if (!resp.isSuccessful) return Result.failure(IllegalStateException("خطای PyPI (HTTP ${resp.code})"))
                    JSONObject(resp.body?.string().orEmpty())
                }
            }
            val info = root.getJSONObject("info")
            val version = info.optString("version", "latest")
            val summary = info.optString("summary", "Pure-Python package from PyPI")
            val urls = root.getJSONArray("urls")

            var wheelUrl: String? = null
            var wheelSize = 0L
            for (i in 0 until urls.length()) {
                val u = urls.getJSONObject(i)
                val fname = u.optString("filename", "")
                if (fname.endsWith("-none-any.whl", ignoreCase = true)) {
                    wheelUrl = u.optString("url")
                    wheelSize = u.optLong("size", 0L)
                    break
                }
            }
            if (wheelUrl.isNullOrBlank()) {
                return Result.failure(
                    IllegalStateException("پکیج '$pkgName' کد C دارد و با pip نصب نمی‌شود. اگر در توزیع Pyodide باشد (مثل numpy، pandas)، فقط import کنید؛ بار اول خودکار دانلود می‌شود.")
                )
            }

            // وابستگی‌های اجباری (موارد شرطی که ';' دارند رد می‌شوند)
            val requires = info.optJSONArray("requires_dist")
            for (i in 0 until (requires?.length() ?: 0)) {
                val spec = requires?.optString(i).orEmpty()
                if (';' in spec) continue
                val dep = spec.trim().takeWhile { it.isLetterOrDigit() || it in "._-" }.lowercase(Locale.US)
                if (dep.isEmpty() || dep in visited || File(pyLibsDir, dep).isDirectory) continue
                val depResult = installPipPackage(spec.trim(), onStatus, visited)
                if (depResult.isFailure) {
                    return Result.failure(IllegalStateException("وابستگی '$dep' نصب نشد: ${depResult.exceptionOrNull()?.message}"))
                }
            }

            onStatus("Downloading $pkgName==$version (${wheelSize / 1024} KB)...")
            val tempWhl = File(packagesDir, "pip_${pkgName}_${System.currentTimeMillis()}.whl")
            val dlReq = Request.Builder().url(wheelUrl).header("User-Agent", "LocalServer-Android/1.0").build()
            client.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) return Result.failure(IllegalStateException("خطا در دانلود wheel (HTTP ${resp.code})"))
                resp.body?.byteStream()?.use { input ->
                    FileOutputStream(tempWhl).use { output -> input.copyTo(output) }
                } ?: return Result.failure(IllegalStateException("فایل خالی"))
            }

            onStatus("Extracting pure-Python files to /py_libs/$pkgName ...")
            val targetDir = File(pyLibsDir, pkgName)
            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()
            val count = safeUnzip(tempWhl, targetDir, stripTopFolder = false)
            tempWhl.delete()
            val (_, size) = countFilesAndSize(targetDir)

            Result.success(
                DownloadModuleItem(
                    id = "pip_$pkgName",
                    title = pkgName,
                    version = version,
                    description = summary.ifBlank { "کتابخانه پایتون خالص نصب‌شده از PyPI" },
                    category = ModuleCategory.PYTHON,
                    urls = listOf(wheelUrl to "$pkgName.whl"),
                    isZipArchive = true,
                    installToWebRoot = true,
                    folderName = pkgName,
                    estimatedBytes = size,
                    state = PackageDownloadState.INSTALLED,
                    installedFilesCount = count,
                    diskSizeBytes = size,
                    installRelativePath = "py_libs/$pkgName"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun listInstalledPyLibs(): List<String> =
        pyLibsDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted() ?: emptyList()

    fun listInstalledVendorLibs(): List<String> =
        vendorDir.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted() ?: emptyList()

    fun removeNpmPackage(name: String): Boolean {
        val dir = File(vendorDir, name)
        val ok = if (dir.exists()) dir.deleteRecursively() else false
        if (ok) removePackageJsonDep(name)
        return ok
    }

    fun removePipPackage(name: String): Boolean {
        val dir = File(pyLibsDir, name)
        return if (dir.exists()) dir.deleteRecursively() else false
    }

    fun safeUnzip(zipFile: File, targetDir: File, stripTopFolder: Boolean): Int {
        targetDir.mkdirs()
        val canonical = targetDir.canonicalFile
        var count = 0
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val rawName = if (stripTopFolder) {
                    entry.name.substringAfter('/', missingDelimiterValue = entry.name)
                } else entry.name
                if (rawName.isBlank()) { zis.closeEntry(); continue }
                val ext = rawName.substringAfterLast('.', "").lowercase(Locale.US)
                if (ext in BLOCKED_BINARY_EXTS) { zis.closeEntry(); continue }
                val outFile = File(targetDir, rawName).canonicalFile
                if (!outFile.startsWith(canonical)) { zis.closeEntry(); continue }
                if (entry.isDirectory) outFile.mkdirs()
                else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { zis.copyTo(it) }
                    count++
                }
                zis.closeEntry()
            }
        }
        return count
    }

    private fun recordPackageJsonDep(name: String, version: String) {
        val pkgFile = File(webRootDir, "package.json")
        runCatching {
            val json = if (pkgFile.isFile) JSONObject(pkgFile.readText()) else JSONObject()
                .put("name", "localserver-web-project")
                .put("version", "1.0.0")
            val deps = json.optJSONObject("dependencies") ?: JSONObject()
            deps.put(name, version)
            json.put("dependencies", deps)
            pkgFile.writeText(json.toString(2))
        }
    }

    private fun removePackageJsonDep(name: String) {
        val pkgFile = File(webRootDir, "package.json")
        if (!pkgFile.isFile) return
        runCatching {
            val json = JSONObject(pkgFile.readText())
            json.optJSONObject("dependencies")?.remove(name)
            pkgFile.writeText(json.toString(2))
        }
    }

    private fun resolveGitHubOrDirectUrl(input: String): Triple<String, String, Boolean>? {
        // owner/repo shorthand
        val shortGh = Regex("""^([a-zA-Z0-9_.-]+)/([a-zA-Z0-9_.-]+)$""").matchEntire(input)
        if (shortGh != null) {
            val owner = shortGh.groupValues[1]
            val repo = shortGh.groupValues[2].removeSuffix(".git")
            return Triple("https://github.com/$owner/$repo/archive/HEAD.zip", "$repo.zip", true)
        }
        // Full github.com/owner/repo URL
        val fullGh = Regex("""^https?://github\.com/([a-zA-Z0-9_.-]+)/([a-zA-Z0-9_.-]+)(?:\.git|/.*)?$""").matchEntire(input)
        if (fullGh != null && !input.endsWith(".zip", true)) {
            val owner = fullGh.groupValues[1]
            val repo = fullGh.groupValues[2].removeSuffix(".git")
            return Triple("https://github.com/$owner/$repo/archive/HEAD.zip", "$repo.zip", true)
        }
        // Direct HTTP/HTTPS URL
        if (input.startsWith("https://", true) || input.startsWith("http://", true)) {
            val rawName = input.substringBefore('?').substringAfterLast('/')
                .ifBlank { "download_${System.currentTimeMillis()}" }
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val isZip = rawName.endsWith(".zip", ignoreCase = true)
            return Triple(input, rawName, isZip)
        }
        return null
    }

    private fun countFilesAndSize(dir: File): Pair<Int, Long> {
        var count = 0
        var size = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) {
                count++
                size += f.length()
            }
        }
        return count to size
    }

    private companion object {
        val BLOCKED_BINARY_EXTS = setOf("apk", "dex", "so", "exe", "dll", "msi", "bat", "elf", "pyd")
    }
}

/** مقایسه ساده نسخه‌های پایدار برای شرط‌های pip. */
internal object PipVersions {
    private val stable = Regex("""\d+(\.\d+)*(\.post\d+)?""")

    private fun parts(v: String): List<Int> =
        v.split('.').map { it.removePrefix("post").toIntOrNull() ?: 0 }

    fun compare(a: String, b: String): Int {
        val x = parts(a)
        val y = parts(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    fun matches(version: String, spec: String): Boolean {
        if (!stable.matches(version)) return false
        return spec.split(',').filter { it.isNotEmpty() }.all { clause ->
            val op = clause.takeWhile { it in "=<>!~" }
            val target = clause.drop(op.length)
            val prefix = target.removeSuffix(".*")
            val wildcard = target.endsWith(".*") && (version == prefix || version.startsWith("$prefix."))
            val equal = if (target.endsWith(".*")) wildcard else compare(version, target) == 0
            when (op) {
                "==", "===" -> equal
                "!=" -> !equal
                ">=" -> compare(version, target) >= 0
                "<=" -> compare(version, target) <= 0
                ">" -> compare(version, target) > 0
                "<" -> compare(version, target) < 0
                "~=" -> {
                    val head = target.substringBeforeLast('.')
                    compare(version, target) >= 0 && (version == head || version.startsWith("$head."))
                }
                else -> false
            }
        }
    }
}
