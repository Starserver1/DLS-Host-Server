package com.DLS.Host.ir.server

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class CpanelHostInfo(
    val baseUrl: String,
    val mainDomain: String,
    val addonDomains: List<String>,
    val subdomains: List<String>,
    val quotaUsedMb: Long,
    val quotaLimitMb: Long
)

data class CpanelDeployResult(
    val remoteDir: String,
    val uploadedFile: String,
    val extracted: Boolean,
    val message: String
)

/**
 * Real HTTP client for external cPanel Hosting UAPI (https://<host>:2083/execute/...).
 * Authenticates via user-supplied cPanel API Token ("Authorization: cpanel <user>:<token>").
 * Never uses hardcoded credentials or mock responses.
 */
object CpanelUapiClient {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    fun normalizeBaseUrl(rawUrl: String): String {
        var clean = rawUrl.trim().trimEnd('/')
        if (clean.isEmpty()) return ""
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            clean = "https://$clean"
        }
        val scheme = clean.substringBefore("://")
        val rest = clean.substringAfter("://")
        val hostPart = rest.substringBefore("/")
        val normalizedHost = if (hostPart.contains(":")) hostPart else "$hostPart:2083"
        return "$scheme://$normalizedHost"
    }

    private fun authHeader(user: String, token: String): String =
        "cpanel ${user.trim()}:${token.trim()}"

    suspend fun testConnection(
        rawBaseUrl: String,
        username: String,
        apiToken: String
    ): Result<CpanelHostInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = normalizeBaseUrl(rawBaseUrl)
            require(baseUrl.isNotBlank()) { "cPanel host URL is required" }
            require(username.isNotBlank()) { "cPanel username is required" }
            require(apiToken.isNotBlank()) { "cPanel API token is required" }

            val domainsReq = Request.Builder()
                .url("$baseUrl/execute/DomainInfo/list_domains")
                .header("Authorization", authHeader(username, apiToken))
                .get()
                .build()

            val domainsJson = client.newCall(domainsReq).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("HTTP ${resp.code}: ${text.take(180).ifBlank { resp.message }}")
                }
                JSONObject(text)
            }
            if (domainsJson.optInt("status", 0) != 1) {
                val err = domainsJson.optJSONArray("errors")?.optString(0).orEmpty()
                throw IllegalStateException(err.ifBlank { "cPanel authentication or UAPI failed" })
            }

            val data = domainsJson.optJSONObject("data") ?: JSONObject()
            val mainDomain = data.optString("main_domain", "")
            val addonDomains = buildList {
                val arr = data.optJSONArray("addon_domains")
                if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
            }
            val subdomains = buildList {
                val arr = data.optJSONArray("sub_domains")
                if (arr != null) for (i in 0 until arr.length()) add(arr.optString(i))
            }

            // Optional quota call (ignore failure gracefully if host disables Quota module)
            var usedMb = 0L
            var limitMb = 0L
            runCatching {
                val quotaReq = Request.Builder()
                    .url("$baseUrl/execute/Quota/get_quota_info")
                    .header("Authorization", authHeader(username, apiToken))
                    .get()
                    .build()
                client.newCall(quotaReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val qJson = JSONObject(resp.body?.string().orEmpty())
                        if (qJson.optInt("status", 0) == 1) {
                            val qData = qJson.optJSONObject("data") ?: JSONObject()
                            usedMb = qData.optLong("megabytes_used", 0L)
                            val rawLimit = qData.optString("megabyte_limit", "0")
                            limitMb = rawLimit.toLongOrNull() ?: 0L
                        }
                    }
                }
            }

            CpanelHostInfo(
                baseUrl = baseUrl,
                mainDomain = mainDomain,
                addonDomains = addonDomains,
                subdomains = subdomains,
                quotaUsedMb = usedMb,
                quotaLimitMb = limitMb
            )
        }
    }

    suspend fun deployZipToPublicHtml(
        rawBaseUrl: String,
        username: String,
        apiToken: String,
        zipFile: File,
        remoteDir: String = "public_html",
        extractAfterUpload: Boolean = true
    ): Result<CpanelDeployResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = normalizeBaseUrl(rawBaseUrl)
            require(baseUrl.isNotBlank()) { "cPanel host URL is required" }
            require(username.isNotBlank()) { "cPanel username is required" }
            require(apiToken.isNotBlank()) { "cPanel API token is required" }
            require(zipFile.isFile) { "ZIP archive not found" }

            val cleanDir = remoteDir.trim().trim('/').ifBlank { "public_html" }
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("dir", cleanDir)
                .addFormDataPart("overwrite", "1")
                .addFormDataPart(
                    "file-1",
                    zipFile.name,
                    zipFile.asRequestBody("application/zip".toMediaType())
                )
                .build()

            val uploadReq = Request.Builder()
                .url("$baseUrl/execute/Fileman/upload_files")
                .header("Authorization", authHeader(username, apiToken))
                .post(multipart)
                .build()

            val uploadJson = client.newCall(uploadReq).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Upload failed HTTP ${resp.code}: ${text.take(180).ifBlank { resp.message }}")
                }
                JSONObject(text)
            }
            if (uploadJson.optInt("status", 0) != 1) {
                val err = uploadJson.optJSONArray("errors")?.optString(0).orEmpty()
                throw IllegalStateException(err.ifBlank { "Upload rejected by cPanel" })
            }

            if (!extractAfterUpload) {
                return@runCatching CpanelDeployResult(
                    remoteDir = cleanDir,
                    uploadedFile = zipFile.name,
                    extracted = false,
                    message = "Uploaded ${zipFile.name} to /$cleanDir"
                )
            }

            // Trigger remote extraction on cPanel via UAPI Fileman::extract_archive
            val encDir = java.net.URLEncoder.encode(cleanDir, "UTF-8")
            val encFile = java.net.URLEncoder.encode("$cleanDir/${zipFile.name}", "UTF-8")
            val extractReq = Request.Builder()
                .url("$baseUrl/execute/Fileman/extract_archive?archive=$encFile&dir=$encDir")
                .header("Authorization", authHeader(username, apiToken))
                .get()
                .build()

            var extractedOk = false
            var extractMsg = "Uploaded ${zipFile.name} to /$cleanDir"
            runCatching {
                client.newCall(extractReq).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val exJson = JSONObject(text)
                        if (exJson.optInt("status", 0) == 1) {
                            extractedOk = true
                            extractMsg = "Uploaded & extracted ${zipFile.name} into /$cleanDir"
                        } else {
                            val err = exJson.optJSONArray("errors")?.optString(0).orEmpty()
                            extractMsg = "Uploaded to /$cleanDir (extract warning: $err)"
                        }
                    } else {
                        extractMsg = "Uploaded to /$cleanDir (extract HTTP ${resp.code}; extract manually in cPanel File Manager)"
                    }
                }
            }.onFailure {
                extractMsg = "Uploaded to /$cleanDir (extract unavailable: ${it.message})"
            }

            CpanelDeployResult(
                remoteDir = cleanDir,
                uploadedFile = zipFile.name,
                extracted = extractedOk,
                message = extractMsg
            )
        }
    }
}
