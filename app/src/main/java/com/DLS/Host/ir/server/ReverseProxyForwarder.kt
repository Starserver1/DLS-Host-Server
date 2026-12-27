package com.DLS.Host.ir.server

import com.DLS.Host.ir.data.ProxyRule
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Real HTTP reverse proxy forwarder used inside EmbeddedHttpServer.
 * Routes matching path prefixes (e.g. /api) to upstream services (local ports or remote HTTPS APIs).
 */
object ReverseProxyForwarder {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    fun matchRule(path: String, rules: List<ProxyRule>): ProxyRule? {
        return rules
            .filter { it.enabled && it.pathPrefix.isNotBlank() && it.targetBaseUrl.isNotBlank() }
            .sortedByDescending { it.pathPrefix.length }
            .firstOrNull { rule ->
                val normPrefix = "/" + rule.pathPrefix.trim().trim('/')
                path == normPrefix || path.startsWith("$normPrefix/")
            }
    }

    fun forward(
        rule: ProxyRule,
        method: String,
        decodedPath: String,
        queryString: String,
        incomingHeaders: Map<String, String>,
        bodyBytes: ByteArray
    ): PhpMyAdminWebHandler.WebResponse {
        val normPrefix = "/" + rule.pathPrefix.trim().trim('/')
        val suffix = if (rule.stripPrefix) {
            decodedPath.removePrefix(normPrefix).ifBlank { "/" }
        } else {
            decodedPath
        }
        val base = rule.targetBaseUrl.trim().trimEnd('/')
        val fullUrl = buildString {
            append(base)
            append(if (suffix.startsWith("/")) suffix else "/$suffix")
            if (queryString.isNotBlank()) append("?$queryString")
        }

        val reqBuilder = Request.Builder().url(fullUrl)
        val hopByHop = setOf("host", "connection", "content-length", "transfer-encoding", "keep-alive", "accept-encoding")
        incomingHeaders.forEach { (k, v) ->
            if (!hopByHop.contains(k.lowercase())) {
                reqBuilder.header(k, v)
            }
        }
        reqBuilder.header("X-Forwarded-For", incomingHeaders["x-forwarded-for"] ?: "127.0.0.1")

        val upper = method.uppercase()
        val body = if (upper in listOf("POST", "PUT", "PATCH", "DELETE")) {
            val ct = incomingHeaders["content-type"]?.toMediaTypeOrNull()
            bodyBytes.toRequestBody(ct)
        } else null
        reqBuilder.method(upper, body)

        return try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val respBytes = resp.body?.bytes() ?: ByteArray(0)
                val ct = resp.header("Content-Type") ?: "application/octet-stream"
                val outHeaders = mutableMapOf<String, String>()
                listOf("Location", "Cache-Control", "Set-Cookie").forEach { h ->
                    resp.header(h)?.let { outHeaders[h] = it }
                }
                outHeaders["X-DLS-Proxied-By"] = "DLS-Host-Proxy"
                PhpMyAdminWebHandler.WebResponse(
                    statusCode = resp.code,
                    contentType = ct,
                    body = respBytes,
                    extraHeaders = outHeaders
                )
            }
        } catch (e: Exception) {
            val msg = """{"proxy_error":true,"target":"${base}","message":"${(e.message ?: "Upstream unreachable").replace("\"", "'")}"}"""
            PhpMyAdminWebHandler.WebResponse(
                statusCode = 502,
                contentType = "application/json; charset=utf-8",
                body = msg.toByteArray(Charsets.UTF_8)
            )
        }
    }
}
