package com.DLS.Host.ir.data

import android.content.Context
import android.os.SystemClock
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Downloads and extracts the official phpMyAdmin 5.2.3 web package (pure PHP/CSS/JS assets)
 * from files.phpmyadmin.net and generates a preconfigured WAMP-style config.inc.php.
 */
class PhpMyAdminPackageManager(context: Context) {

    private val packagesDir = File(context.filesDir, "packages").apply { mkdirs() }
    private val installDir = File(packagesDir, "phpmyadmin-$VERSION")
    private val zipFile = File(packagesDir, "phpMyAdmin-$VERSION-all-languages.zip")

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Volatile
    private var activeCall: Call? = null

    @Volatile
    private var cancelled = false

    fun checkInstalled(): PackageProgressInfo {
        val indexFile = File(installDir, "index.php")
        return if (indexFile.isFile) {
            val (count, size) = countFilesAndSize(installDir)
            PackageProgressInfo(
                state = PackageDownloadState.INSTALLED,
                version = VERSION,
                extractedFilesCount = count,
                diskSizeBytes = size,
                installPath = installDir.absolutePath
            )
        } else {
            PackageProgressInfo(
                state = PackageDownloadState.IDLE,
                version = VERSION
            )
        }
    }

    fun cancel() {
        cancelled = true
        activeCall?.cancel()
    }

    fun deleteInstalled(): PackageProgressInfo {
        cancel()
        runCatching { zipFile.delete() }
        runCatching { installDir.deleteRecursively() }
        return PackageProgressInfo(state = PackageDownloadState.IDLE, version = VERSION)
    }

    fun downloadAndExtract(
        dbUser: String,
        dbPass: String,
        onProgress: (PackageProgressInfo) -> Unit
    ): PackageProgressInfo {
        cancelled = false
        val mirrors = listOf(
            OFFICIAL_GITHUB_ZIP_URL to "GitHub (phpmyadmin/phpmyadmin)",
            OFFICIAL_ZIP_URL to "files.phpmyadmin.net"
        )
        try {
            onProgress(
                PackageProgressInfo(
                    state = PackageDownloadState.DOWNLOADING,
                    version = VERSION,
                    bytesDownloaded = 0L,
                    totalBytes = ESTIMATED_SIZE_BYTES
                )
            )

            var response: okhttp3.Response? = null
            var lastError = ""
            for ((mirrorUrl, mirrorLabel) in mirrors) {
                if (cancelled) {
                    return PackageProgressInfo(state = PackageDownloadState.IDLE, version = VERSION, errorMessage = "دانلود لغو شد")
                }
                val request = Request.Builder()
                    .url(mirrorUrl)
                    .header("User-Agent", "DLS-Host-Android/1.0")
                    .build()
                val call = client.newCall(request)
                activeCall = call
                try {
                    val res = call.execute()
                    if (res.isSuccessful && res.body != null) {
                        response = res
                        lastUsedSource = mirrorLabel
                        break
                    } else {
                        lastError = "$mirrorLabel (HTTP ${res.code})"
                        res.close()
                    }
                } catch (e: Exception) {
                    lastError = "$mirrorLabel (${e.message ?: "network error"})"
                }
            }

            if (response == null) {
                return PackageProgressInfo(
                    state = PackageDownloadState.ERROR,
                    version = VERSION,
                    errorMessage = "خطا در دانلود از منابع رسمی: $lastError"
                )
            }

            val body = response.body ?: return PackageProgressInfo(
                state = PackageDownloadState.ERROR,
                version = VERSION,
                errorMessage = "پاسخ دانلود خالی است"
            )

            val contentLen = body.contentLength().takeIf { it > 0L } ?: ESTIMATED_SIZE_BYTES
            var downloaded = 0L
            val startedAt = SystemClock.elapsedRealtime()
            var lastEmit = 0L

            body.byteStream().use { input ->
                FileOutputStream(zipFile).use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        if (cancelled) {
                            zipFile.delete()
                            return PackageProgressInfo(
                                state = PackageDownloadState.IDLE,
                                version = VERSION,
                                errorMessage = "دانلود لغو شد"
                            )
                        }
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastEmit > 160L) {
                            val elapsedSec = ((now - startedAt) / 1000.0).coerceAtLeast(0.1)
                            val kbps = ((downloaded / 1024.0) / elapsedSec).toLong()
                            onProgress(
                                PackageProgressInfo(
                                    state = PackageDownloadState.DOWNLOADING,
                                    version = VERSION,
                                    bytesDownloaded = downloaded,
                                    totalBytes = maxOf(contentLen, downloaded),
                                    speedKbps = kbps
                                )
                            )
                            lastEmit = now
                        }
                    }
                    output.flush()
                }
            }
            response.close()

            onProgress(
                PackageProgressInfo(
                    state = PackageDownloadState.EXTRACTING,
                    version = VERSION,
                    bytesDownloaded = downloaded,
                    totalBytes = downloaded
                )
            )

            // Safely extract with Zip Slip protection
            if (installDir.exists()) installDir.deleteRecursively()
            installDir.mkdirs()
            val canonicalDest = installDir.canonicalFile
            var extractedCount = 0

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                while (true) {
                    if (cancelled) {
                        installDir.deleteRecursively()
                        zipFile.delete()
                        return PackageProgressInfo(state = PackageDownloadState.IDLE, version = VERSION)
                    }
                    val entry = zis.nextEntry ?: break
                    // Strip top-level "phpMyAdmin-5.2.3-all-languages/" folder
                    val stripped = entry.name.substringAfter('/', missingDelimiterValue = entry.name)
                    if (stripped.isBlank()) {
                        zis.closeEntry()
                        continue
                    }
                    val outFile = File(installDir, stripped).canonicalFile
                    if (!outFile.startsWith(canonicalDest)) {
                        zis.closeEntry()
                        continue
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                        extractedCount++
                    }
                    zis.closeEntry()
                }
            }

            // Generate WAMP-style config.inc.php
            writeWampConfigPhp(dbUser, dbPass)
            // Free disk space by removing raw zip after successful extraction
            zipFile.delete()

            val (count, size) = countFilesAndSize(installDir)
            return PackageProgressInfo(
                state = PackageDownloadState.INSTALLED,
                version = VERSION,
                extractedFilesCount = count.coerceAtLeast(extractedCount),
                diskSizeBytes = size,
                installPath = installDir.absolutePath
            )
        } catch (e: Exception) {
            runCatching { zipFile.delete() }
            if (cancelled) {
                return PackageProgressInfo(state = PackageDownloadState.IDLE, version = VERSION)
            }
            return PackageProgressInfo(
                state = PackageDownloadState.ERROR,
                version = VERSION,
                errorMessage = e.message ?: "خطا در دانلود یا استخراج بسته"
            )
        } finally {
            activeCall = null
        }
    }

    fun writeWampConfigPhp(dbUser: String = "root", dbPass: String = "") {
        if (!installDir.isDirectory) return
        val secretBytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        val secretHex = secretBytes.joinToString("") { "%02x".format(it) }.take(32)
        val allowEmpty = dbPass.isEmpty()
        val configPhp = """
            <?php
            declare(strict_types=1);
            // Auto-generated WAMP-compatible configuration by LocalServer Android
            ${'$'}cfg['blowfish_secret'] = '$secretHex';
            ${'$'}i = 0;
            ${'$'}i++;
            ${'$'}cfg['Servers'][${'$'}i]['auth_type'] = 'cookie';
            ${'$'}cfg['Servers'][${'$'}i]['host'] = '127.0.0.1';
            ${'$'}cfg['Servers'][${'$'}i]['port'] = '3306';
            ${'$'}cfg['Servers'][${'$'}i]['compress'] = false;
            ${'$'}cfg['Servers'][${'$'}i]['AllowNoPassword'] = $allowEmpty;
            ${'$'}cfg['Servers'][${'$'}i]['user'] = '${dbUser.replace("'", "\\'")}';
            ${'$'}cfg['DefaultLang'] = 'fa';
            ${'$'}cfg['UploadDir'] = '';
            ${'$'}cfg['SaveDir'] = '';
        """.trimIndent()
        File(installDir, "config.inc.php").writeText(configPhp, Charsets.UTF_8)
    }

    fun getInstallDir(): File = installDir

    fun readConfigPhp(): String {
        val f = File(installDir, "config.inc.php")
        return if (f.isFile) runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("") else ""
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

    companion object {
        const val VERSION = "5.2.3"
        const val ESTIMATED_SIZE_BYTES = 15_700_000L
        const val OFFICIAL_GITHUB_ZIP_URL =
            "https://github.com/phpmyadmin/phpmyadmin/archive/refs/tags/RELEASE_5_2_3.zip"
        const val OFFICIAL_ZIP_URL =
            "https://files.phpmyadmin.net/phpMyAdmin/5.2.3/phpMyAdmin-5.2.3-all-languages.zip"
        @Volatile
        var lastUsedSource: String = "GitHub (phpmyadmin/phpmyadmin)"
    }
}
