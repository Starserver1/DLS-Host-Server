package com.DLS.Host.ir.utils

import com.DLS.Host.ir.data.AuditFinding
import com.DLS.Host.ir.data.BenchmarkReport
import com.DLS.Host.ir.data.ProjectAuditReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Real HTTP load benchmark (ab-style), Security/SEO project scanner,
 * and one-tap robots.txt / sitemap.xml / 404.html generators.
 */
object DevToolsAnalyzer {
    private val benchClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun runHttpBenchmark(
        url: String,
        totalRequests: Int,
        concurrency: Int
    ): Result<BenchmarkReport> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                "URL must start with http:// or https://"
            }
            val total = totalRequests.coerceIn(1, 300)
            val conc = concurrency.coerceIn(1, 24)
            val sem = Semaphore(conc)
            val latencies = Collections.synchronizedList(mutableListOf<Long>())
            val okCount = AtomicInteger(0)
            val errCount = AtomicInteger(0)
            val totalBytes = AtomicLong(0L)

            val startedNs = System.nanoTime()
            val jobs = (1..total).map {
                async {
                    sem.withPermit {
                        val t0 = System.nanoTime()
                        try {
                            val req = Request.Builder().url(cleanUrl).header("Cache-Control", "no-cache").build()
                            benchClient.newCall(req).execute().use { resp ->
                                val bytes = resp.body?.bytes()?.size?.toLong() ?: 0L
                                totalBytes.addAndGet(bytes)
                                if (resp.isSuccessful) okCount.incrementAndGet() else errCount.incrementAndGet()
                            }
                        } catch (_: Exception) {
                            errCount.incrementAndGet()
                        } finally {
                            val ms = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
                            latencies.add(ms)
                        }
                    }
                }
            }
            jobs.awaitAll()
            val elapsedMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
            val sorted = latencies.sorted()
            val minL = sorted.firstOrNull() ?: 0L
            val maxL = sorted.lastOrNull() ?: 0L
            val avgL = if (sorted.isNotEmpty()) sorted.average() else 0.0
            val p95Idx = ((sorted.size - 1) * 0.95).toInt().coerceIn(0, (sorted.size - 1).coerceAtLeast(0))
            val p95L = sorted.getOrNull(p95Idx) ?: 0L
            val rps = (total * 1000.0) / elapsedMs.toDouble()

            BenchmarkReport(
                url = cleanUrl,
                totalRequests = total,
                concurrency = conc,
                successCount = okCount.get(),
                errorCount = errCount.get(),
                durationMs = elapsedMs,
                requestsPerSec = rps,
                avgLatencyMs = avgL,
                minLatencyMs = minL,
                maxLatencyMs = maxL,
                p95LatencyMs = p95L,
                totalBytes = totalBytes.get()
            )
        }
    }

    suspend fun auditProject(
        projectDir: File,
        blockSensitiveFiles: Boolean
    ): ProjectAuditReport = withContext(Dispatchers.IO) {
        val findings = mutableListOf<AuditFinding>()
        var score = 100
        var scanned = 0

        val indexHtml = File(projectDir, "index.html")
        val indexPhp = File(projectDir, "index.php")
        if (!indexHtml.isFile && !indexPhp.isFile) {
            score -= 20
            findings.add(AuditFinding("صفحه اصلی یافت نشد", "فایل index.html یا index.php در ریشه پروژه نیست.", "HIGH"))
        } else {
            findings.add(AuditFinding("صفحه اصلی موجود است", if (indexHtml.isFile) "index.html" else "index.php", "OK"))
        }

        if (indexHtml.isFile) {
            val html = runCatching { indexHtml.readText(Charsets.UTF_8) }.getOrDefault("")
            val hasTitle = Regex("<title[^>]*>[^<]+</title>", RegexOption.IGNORE_CASE).containsMatchIn(html)
            val hasViewport = html.contains("name=\"viewport\"", true) || html.contains("name='viewport'", true)
            val hasDesc = html.contains("name=\"description\"", true) || html.contains("name='description'", true)
            if (!hasTitle) {
                score -= 10
                findings.add(AuditFinding("تگ <title> ناقص است", "برای سئو و گوگل حتماً عنوان صفحه بگذارید.", "WARN"))
            }
            if (!hasViewport) {
                score -= 10
                findings.add(AuditFinding("متای viewport موجود نیست", "نمایش موبایل ممکن است بهم بریزد.", "WARN"))
            }
            if (!hasDesc) {
                score -= 5
                findings.add(AuditFinding("متای description موجود نیست", "توضیحات صفحه برای نمایش در نتایج گوگل بهتر است.", "WARN"))
            }
        }

        if (File(projectDir, "robots.txt").isFile) {
            findings.add(AuditFinding("robots.txt موجود است", "آماده برای ایندکس موتورهای جست‌وجو.", "OK"))
        } else {
            score -= 5
            findings.add(AuditFinding("robots.txt یافت نشد", "با دکمه ساخت خودکار می‌توانید آن را ایجاد کنید.", "WARN"))
        }

        if (File(projectDir, "sitemap.xml").isFile) {
            findings.add(AuditFinding("sitemap.xml موجود است", "نقشه سایت برای گوگل آماده است.", "OK"))
        } else {
            score -= 5
            findings.add(AuditFinding("sitemap.xml یافت نشد", "می‌توانید به‌صورت خودکار نقشه سایت بسازید.", "WARN"))
        }

        if (blockSensitiveFiles) {
            findings.add(AuditFinding("سپر محافظ فایل‌های حساس فعال است", ".env و .htaccess و دیتابیس‌ها از دانلود عمومی مسدود هستند.", "OK"))
        } else {
            score -= 25
            findings.add(AuditFinding("هشدار امنیتی: فایل‌های حساس باز هستند!", "سپر مسدودسازی .env و .htaccess خاموش است.", "HIGH"))
        }

        // Scan project files for large assets and accidental hardcoded API keys
        val secretPattern = Regex("""(sk-[a-zA-Z0-9]{20,}|AIza[0-9A-Za-z\-_]{30,}|PRIVATE KEY-----)""")
        val bigFiles = mutableListOf<String>()
        val secretFiles = mutableListOf<String>()

        projectDir.walkTopDown()
            .filter { it.isFile }
            .take(400)
            .forEach { file ->
                scanned++
                val ext = file.extension.lowercase()
                if (file.length() > 1_500_000L && ext in listOf("png", "jpg", "jpeg", "webp", "gif", "js", "css")) {
                    bigFiles.add("${file.name} (${file.length() / 1024} KB)")
                }
                if (ext in listOf("html", "js", "mjs", "php", "json") && file.length() < 400_000L) {
                    val txt = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                    if (secretPattern.containsMatchIn(txt)) {
                        secretFiles.add(file.relativeTo(projectDir).path)
                    }
                }
            }

        if (secretFiles.isNotEmpty()) {
            score -= 20
            findings.add(
                AuditFinding(
                    "احتمال افشای کلید یا Secret در کد",
                    "فایل‌ها: ${secretFiles.take(4).joinToString(", ")}",
                    "HIGH"
                )
            )
        }
        if (bigFiles.isNotEmpty()) {
            score -= 5
            findings.add(
                AuditFinding(
                    "فایل‌های حجیم برای سرعت بارگذاری",
                    bigFiles.take(3).joinToString(", "),
                    "WARN"
                )
            )
        }

        ProjectAuditReport(
            score = score.coerceIn(0, 100),
            scannedFiles = scanned,
            findings = findings
        )
    }

    fun generateRobotsTxt(projectDir: File, baseUrl: String): File {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val text = buildString {
            appendLine("User-agent: *")
            appendLine("Allow: /")
            appendLine("Disallow: /cpanel/")
            appendLine("Disallow: /phpmyadmin/")
            if (cleanBase.isNotBlank()) appendLine("Sitemap: $cleanBase/sitemap.xml")
        }
        return File(projectDir, "robots.txt").apply { writeText(text, Charsets.UTF_8) }
    }

    fun generateSitemapXml(projectDir: File, baseUrl: String): File {
        val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "http://127.0.0.1:8080" }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val urls = projectDir.walkTopDown()
            .filter {
                it.isFile &&
                    it.extension.lowercase() in listOf("html", "htm", "php") &&
                    !it.name.startsWith("404") &&
                    !it.path.contains("/backups/") &&
                    !it.path.contains("/vendor/")
            }
            .take(100)
            .map { f ->
                val rel = f.relativeTo(projectDir).path.replace('\\', '/')
                if (rel == "index.html" || rel == "index.php") "$cleanBase/" else "$cleanBase/$rel"
            }
            .distinct()
            .toList()
            .ifEmpty { listOf("$cleanBase/") }

        val xml = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">""")
            urls.forEach { u ->
                appendLine("  <url><loc>$u</loc><lastmod>$today</lastmod><priority>0.8</priority></url>")
            }
            appendLine("</urlset>")
        }
        return File(projectDir, "sitemap.xml").apply { writeText(xml, Charsets.UTF_8) }
    }

    fun generateCustom404Html(projectDir: File): File {
        val html = """<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>404 — صفحه یافت نشد</title>
<style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0d1117;color:#e6edf3;font-family:system-ui,sans-serif;text-align:center;padding:24px}.box{max-width:420px;padding:32px;border:1px solid #2d3643;border-radius:18px;background:#161b22}h1{font-size:64px;margin:0;color:#3fb950}a{display:inline-block;margin-top:16px;padding:10px 20px;border-radius:10px;background:#3fb950;color:#061209;text-decoration:none;font-weight:700}</style>
</head>
<body><div class="box"><h1>404</h1><h2>صفحه مورد نظر پیدا نشد</h2><p>ممکن است آدرس تغییر کرده یا حذف شده باشد.</p><a href="/">بازگشت به صفحه اصلی</a></div></body>
</html>"""
        return File(projectDir, "404.html").apply { writeText(html, Charsets.UTF_8) }
    }
}
