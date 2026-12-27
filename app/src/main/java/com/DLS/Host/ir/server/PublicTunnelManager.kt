package com.DLS.Host.ir.server

import android.os.SystemClock
import com.DLS.Host.ir.data.PublicTunnelState
import com.DLS.Host.ir.data.TunnelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure-Kotlin public HTTPS tunnel client speaking the Localtunnel protocol:
 *   1. Registers a chosen (or random) subdomain via HTTP/HTTPS against `localtunnel.me`
 *      (or a user-provided self-hosted localtunnel server).
 *   2. Opens a pool of persistent TCP sockets to the assigned remote port.
 *   3. Pipes incoming public HTTP requests directly to `127.0.0.1:<localPort>`,
 *      optionally rewriting the `Host` header so DLS Host Virtual Hosts route cleanly.
 *
 * Zero native binaries and zero third-party dependencies — fully compliant with
 * Android 10+ W^X and Google Play policies.
 */
class PublicTunnelManager(
    private val onLogEvent: (method: String, path: String, status: Int, note: String) -> Unit = { _, _, _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private val activeSockets = AtomicInteger(0)
    private val totalConnections = AtomicLong(0L)
    private val bytesTransferred = AtomicLong(0L)
    private val openSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val workerJobs = ConcurrentHashMap.newKeySet<Job>()

    private var connectJob: Job? = null

    private val _state = MutableStateFlow(PublicTunnelState())
    val state: StateFlow<PublicTunnelState> = _state.asStateFlow()

    fun setInitialPrefs(subdomain: String, host: String, vhostDomain: String) {
        _state.update {
            it.copy(
                requestedSubdomain = sanitizeSubdomain(subdomain),
                tunnelHost = normalizeTunnelHost(host).first,
                targetVhostDomain = vhostDomain.trim()
            )
        }
    }

    fun start(
        localPort: Int,
        requestedSubdomain: String,
        tunnelServerHost: String = "localtunnel.me",
        targetVhostDomain: String = ""
    ) {
        stopInternal(emitStopped = false)

        val cleanSub = sanitizeSubdomain(requestedSubdomain)
        val (cleanHost, useHttps) = normalizeTunnelHost(tunnelServerHost)
        val cleanVhost = targetVhostDomain.trim().lowercase()

        running.set(true)
        activeSockets.set(0)
        totalConnections.set(0L)
        bytesTransferred.set(0L)

        _state.value = PublicTunnelState(
            status = TunnelStatus.CONNECTING,
            requestedSubdomain = cleanSub,
            tunnelHost = cleanHost,
            targetVhostDomain = cleanVhost,
            errorMessage = null
        )

        connectJob = scope.launch {
            try {
                // Step 1: Register tunnel over HTTP/HTTPS
                val scheme = if (useHttps) "https" else "http"
                val endpoint = if (cleanSub.isNotEmpty()) {
                    "$scheme://$cleanHost/$cleanSub"
                } else {
                    "$scheme://$cleanHost/?new"
                }

                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "DLS-Host-Android/1.0")
                    setRequestProperty("Accept", "application/json")
                }

                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    .orEmpty()
                conn.disconnect()

                if (code !in 200..299) {
                    val errMsg = runCatching { JSONObject(body).optString("message") }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "HTTP $code from $cleanHost"
                    throw IllegalStateException(errMsg)
                }

                val json = JSONObject(body)
                val assignedId = json.optString("id", cleanSub)
                val remotePort = json.optInt("port", -1)
                val maxConn = json.optInt("max_conn_count", 4).coerceIn(1, MAX_POOL_SIZE)
                val publicUrl = json.optString("url").ifBlank { "$scheme://$assignedId.$cleanHost" }

                if (remotePort <= 0) {
                    throw IllegalStateException("Invalid tunnel port returned by $cleanHost")
                }

                if (!running.get()) return@launch

                val remoteHost = URL(publicUrl).host.substringAfter('.').ifBlank { cleanHost }
                val socketTargetHost = cleanHost.substringBefore(':')

                _state.update {
                    it.copy(
                        status = TunnelStatus.CONNECTED,
                        publicUrl = publicUrl,
                        assignedSubdomain = assignedId,
                        tunnelHost = cleanHost,
                        targetVhostDomain = cleanVhost,
                        startedAtMs = SystemClock.elapsedRealtime(),
                        errorMessage = null
                    )
                }
                onLogEvent("TUNNEL", publicUrl, 200, "Connected ($remoteHost:$remotePort)")

                // Step 2: Fetch visitor password (phone public IP) in parallel
                launch {
                    val ip = fetchTunnelPassword(scheme, cleanHost)
                    if (ip.isNotBlank() && running.get()) {
                        _state.update { it.copy(tunnelPassword = ip) }
                    }
                }

                // Step 3: Maintain pool of persistent TCP tunnel sockets
                val rewriteHost = if (cleanVhost.isNotBlank()) cleanVhost else "127.0.0.1:$localPort"
                repeat(maxConn) { idx ->
                    val w = scope.launch {
                        runTunnelWorker(
                            workerIndex = idx,
                            remoteHost = socketTargetHost,
                            remotePort = remotePort,
                            localPort = localPort,
                            rewriteHost = rewriteHost
                        )
                    }
                    workerJobs.add(w)
                    w.invokeOnCompletion { workerJobs.remove(w) }
                }
            } catch (e: Exception) {
                if (running.get()) {
                    running.set(false)
                    val msg = e.message?.take(220) ?: "Tunnel connection failed"
                    _state.update {
                        it.copy(
                            status = TunnelStatus.ERROR,
                            errorMessage = msg,
                            activeSockets = 0
                        )
                    }
                    onLogEvent("TUNNEL", cleanHost, 502, msg)
                }
            }
        }
    }

    fun refreshPassword() {
        val current = _state.value
        val (cleanHost, useHttps) = normalizeTunnelHost(current.tunnelHost)
        val scheme = if (useHttps) "https" else "http"
        scope.launch {
            val ip = fetchTunnelPassword(scheme, cleanHost)
            if (ip.isNotBlank()) {
                _state.update { it.copy(tunnelPassword = ip) }
            }
        }
    }

    fun stop() {
        val prevUrl = _state.value.publicUrl
        stopInternal(emitStopped = true)
        if (prevUrl.isNotBlank()) {
            onLogEvent("TUNNEL", prevUrl, 0, "Tunnel stopped")
        }
    }

    private fun stopInternal(emitStopped: Boolean) {
        running.set(false)
        connectJob?.cancel()
        connectJob = null
        workerJobs.forEach { it.cancel() }
        workerJobs.clear()
        openSockets.forEach { sock ->
            runCatching { sock.close() }
        }
        openSockets.clear()
        activeSockets.set(0)
        if (emitStopped) {
            _state.update {
                it.copy(
                    status = TunnelStatus.STOPPED,
                    activeSockets = 0,
                    startedAtMs = 0L,
                    errorMessage = null
                )
            }
        }
    }

    private suspend fun runTunnelWorker(
        workerIndex: Int,
        remoteHost: String,
        remotePort: Int,
        localPort: Int,
        rewriteHost: String
    ) {
        var backoffMs = 800L
        while (running.get() && scope.isActive) {
            var remoteSocket: Socket? = null
            var localSocket: Socket? = null
            var counted = false
            try {
                val rs = Socket()
                rs.tcpNoDelay = true
                rs.keepAlive = true
                rs.connect(InetSocketAddress(remoteHost, remotePort), 12_000)
                remoteSocket = rs
                openSockets.add(rs)
                activeSockets.incrementAndGet()
                counted = true
                _state.update { it.copy(activeSockets = activeSockets.get()) }
                backoffMs = 800L

                val rIn = rs.getInputStream()
                val rOut = rs.getOutputStream()

                // Wait until the remote tunnel server delivers the first HTTP request bytes
                val firstChunk = readFirstChunk(rIn) ?: continue
                if (!running.get()) break

                val conns = totalConnections.incrementAndGet()
                val rewritten = rewriteHttpHostHeader(firstChunk, rewriteHost)
                bytesTransferred.addAndGet(rewritten.size.toLong())
                _state.update {
                    it.copy(
                        totalConnections = conns,
                        bytesTransferred = bytesTransferred.get()
                    )
                }

                // Connect to local DLS Host embedded HTTP server
                val ls = Socket()
                ls.tcpNoDelay = true
                ls.soTimeout = 30_000
                ls.connect(InetSocketAddress("127.0.0.1", localPort), 5_000)
                localSocket = ls
                openSockets.add(ls)

                val lIn = ls.getInputStream()
                val lOut = ls.getOutputStream()
                lOut.write(rewritten)
                lOut.flush()

                // Pipe local -> remote on a child coroutine, and remote -> local on this coroutine
                val upJob = scope.launch {
                    copyStream(lIn, rOut)
                    runCatching { rs.shutdownOutput() }
                }
                copyStream(rIn, lOut)
                runCatching { ls.shutdownOutput() }
                upJob.join()
            } catch (_: Exception) {
                if (!running.get()) break
                delay(backoffMs + (workerIndex * 150L))
                backoffMs = (backoffMs * 2).coerceAtMost(8_000L)
            } finally {
                localSocket?.let {
                    openSockets.remove(it)
                    runCatching { it.close() }
                }
                remoteSocket?.let {
                    openSockets.remove(it)
                    runCatching { it.close() }
                }
                if (counted) {
                    val left = activeSockets.decrementAndGet().coerceAtLeast(0)
                    _state.update { it.copy(activeSockets = left) }
                }
            }
        }
    }

    private fun readFirstChunk(input: InputStream): ByteArray? {
        val buf = ByteArray(8192)
        val n = input.read(buf)
        if (n <= 0) return null
        return buf.copyOf(n)
    }

    private fun copyStream(input: InputStream, output: OutputStream) {
        val buf = ByteArray(8192)
        try {
            while (running.get()) {
                val n = input.read(buf)
                if (n <= 0) break
                output.write(buf, 0, n)
                output.flush()
                val total = bytesTransferred.addAndGet(n.toLong())
                if (total % 16384L < n) {
                    _state.update { it.copy(bytesTransferred = total) }
                }
            }
        } catch (_: Exception) {
            // Stream closed normally or peer disconnected
        }
    }

    private fun rewriteHttpHostHeader(chunk: ByteArray, targetHost: String): ByteArray {
        // Find end of HTTP headers (\r\n\r\n) in first chunk
        val headerEnd = findHeaderEnd(chunk)
        if (headerEnd <= 0) return chunk

        val headerStr = String(chunk, 0, headerEnd, Charsets.ISO_8859_1)
        val firstLine = headerStr.substringBefore("\r\n")
        val isHttp = HTTP_VERBS.any { firstLine.startsWith(it) }
        if (!isHttp) return chunk

        val lines = headerStr.split("\r\n")
        val updated = StringBuilder(headerStr.length + 32)
        var replacedHost = false
        for (i in lines.indices) {
            val line = lines[i]
            if (i > 0 && line.startsWith("host:", ignoreCase = true)) {
                updated.append("Host: ").append(targetHost)
                replacedHost = true
            } else if (i > 0 && line.startsWith("connection:", ignoreCase = true)) {
                updated.append("Connection: close")
            } else {
                updated.append(line)
            }
            if (i < lines.lastIndex) updated.append("\r\n")
        }
        if (!replacedHost) {
            updated.append("\r\nHost: ").append(targetHost)
        }
        updated.append("\r\n\r\n")

        val out = ByteArrayOutputStream(chunk.size + 48)
        out.write(updated.toString().toByteArray(Charsets.ISO_8859_1))
        val bodyOffset = headerEnd + 4
        if (bodyOffset < chunk.size) {
            out.write(chunk, bodyOffset, chunk.size - bodyOffset)
        }
        return out.toByteArray()
    }

    private fun findHeaderEnd(bytes: ByteArray): Int {
        for (i in 0..bytes.size - 4) {
            if (bytes[i] == 13.toByte() &&
                bytes[i + 1] == 10.toByte() &&
                bytes[i + 2] == 13.toByte() &&
                bytes[i + 3] == 10.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun fetchTunnelPassword(scheme: String, host: String): String {
        val candidates = buildList {
            if (host.contains("localtunnel.me", ignoreCase = true)) {
                add("https://loca.lt/mytunnelpassword")
            } else {
                add("$scheme://$host/mytunnelpassword")
            }
            add("https://api.ipify.org")
        }
        for (url in candidates) {
            runCatching {
                val c = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "DLS-Host-Android/1.0")
                }
                if (c.responseCode in 200..299) {
                    val txt = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
                    c.disconnect()
                    if (txt.isNotBlank() && txt.length <= 64) return txt
                } else {
                    c.disconnect()
                }
            }
        }
        return ""
    }

    companion object {
        private const val MAX_POOL_SIZE = 6
        private val HTTP_VERBS = listOf(
            "GET ", "POST ", "HEAD ", "PUT ", "DELETE ", "OPTIONS ", "PATCH "
        )

        fun sanitizeSubdomain(raw: String): String {
            return raw.trim()
                .lowercase()
                .replace(Regex("[^a-z0-9-]"), "-")
                .replace(Regex("-+"), "-")
                .trim('-')
                .take(63)
        }

        private fun normalizeTunnelHost(raw: String): Pair<String, Boolean> {
            val trimmed = raw.trim().ifBlank { "localtunnel.me" }
            val useHttps = !trimmed.startsWith("http://", ignoreCase = true)
            val host = trimmed
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .ifBlank { "localtunnel.me" }
            return host to useHttps
        }
    }
}
