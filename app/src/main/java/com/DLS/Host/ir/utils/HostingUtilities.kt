package com.DLS.Host.ir.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class UptimeCheckEntry(
    val timestamp: String,
    val url: String,
    val statusCode: Int,
    val latencyMs: Long,
    val ok: Boolean,
    val note: String = ""
)

/**
 * Real GitHub repository ZIP fetcher (clone/pull public repos into public_html/<repo>/).
 */
object GitHubRepoFetcher {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val SAFE_SEGMENT = Regex("^[A-Za-z0-9_.-]+$")

    fun parseOwnerRepo(raw: String): Pair<String, String>? {
        val clean = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = clean.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1]
        if (!SAFE_SEGMENT.matches(owner) || !SAFE_SEGMENT.matches(repo)) return null
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        return owner to repo
    }

    suspend fun cloneOrPull(
        rawRepoUrl: String,
        branch: String,
        webRootDir: File,
        cacheDir: File
    ): Result<Pair<String, Int>> = withContext(Dispatchers.IO) {
        runCatching {
            val (owner, repo) = parseOwnerRepo(rawRepoUrl)
                ?: throw IllegalArgumentException("فرمت مخزن نامعتبر است (مثلاً owner/repo)")
            val safeBranch = branch.trim().ifBlank { "main" }
            if (!SAFE_SEGMENT.matches(safeBranch) || safeBranch == "." || safeBranch == "..") {
                throw IllegalArgumentException("نام شاخه نامعتبر است")
            }
            val zipUrl = "https://codeload.github.com/$owner/$repo/zip/refs/heads/$safeBranch"
            val tempZip = File(cacheDir, "gh_${repo}_${System.currentTimeMillis()}.zip")
            val tempExtract = File(cacheDir, "gh_ext_${repo}_${System.currentTimeMillis()}")

            try {
                val req = Request.Builder()
                    .url(zipUrl)
                    .header("User-Agent", "DLS-Host-Android")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("GitHub HTTP ${resp.code}: مخزن یا شاخه '$safeBranch' پیدا نشد")
                    }
                    val body = resp.body ?: throw IllegalStateException("پاسخ خالی از GitHub")
                    FileOutputStream(tempZip).use { out ->
                        body.byteStream().copyTo(out)
                    }
                }

                val extractedCount = ZipUtils.extractZip(tempZip, tempExtract).getOrThrow()
                // GitHub zip puts files inside "<repo>-<branch>/" wrapper folder
                val topEntries = tempExtract.listFiles().orEmpty()
                val sourceDir = if (topEntries.size == 1 && topEntries[0].isDirectory) topEntries[0] else tempExtract
                val targetDir = File(webRootDir, repo).apply { mkdirs() }
                sourceDir.copyRecursively(targetDir, overwrite = true)
                repo to extractedCount
            } finally {
                runCatching { tempZip.delete() }
                runCatching { tempExtract.deleteRecursively() }
            }
        }
    }
}

/**
 * Real HTTP Uptime / Health Check Monitor storing recent ping history & uptime %.
 */
object UptimeMonitorEngine {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val _history = MutableStateFlow<List<UptimeCheckEntry>>(emptyList())
    val history: StateFlow<List<UptimeCheckEntry>> = _history.asStateFlow()

    suspend fun pingOnce(url: String): UptimeCheckEntry = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val t0 = System.nanoTime()
        val entry = try {
            val req = Request.Builder().url(cleanUrl).header("Cache-Control", "no-cache").build()
            client.newCall(req).execute().use { resp ->
                val ms = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                UptimeCheckEntry(
                    timestamp = ts,
                    url = cleanUrl,
                    statusCode = resp.code,
                    latencyMs = ms,
                    ok = resp.code in 200..399,
                    note = resp.message
                )
            }
        } catch (e: Exception) {
            val ms = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
            UptimeCheckEntry(
                timestamp = ts,
                url = cleanUrl,
                statusCode = 0,
                latencyMs = ms,
                ok = false,
                note = e.message ?: "Connection failed"
            )
        }
        _history.update { (listOf(entry) + it).take(30) }
        entry
    }

    fun clear() {
        _history.value = emptyList()
    }
}
