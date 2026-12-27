package com.DLS.Host.ir.server

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class CapturedEmail(
    val id: Long,
    val timestamp: String,
    val from: String,
    val to: String,
    val subject: String,
    val body: String,
    val raw: String
)

/**
 * Real Mailpit-style local SMTP email catcher listening on 127.0.0.1:<port> (default 2525).
 * Captures emails sent by PHP/Python/Node scripts or SMTP clients without delivering externally.
 */
object LocalSmtpServer {
    private val runningFlag = AtomicBoolean(false)
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _port = MutableStateFlow(2525)
    val port: StateFlow<Int> = _port.asStateFlow()

    private val idCounter = AtomicLong(1L)
    private val _emails = MutableStateFlow<List<CapturedEmail>>(emptyList())
    val emails: StateFlow<List<CapturedEmail>> = _emails.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var pool = Executors.newCachedThreadPool()

    fun start(listenPort: Int = 2525): Result<Unit> {
        val safePort = listenPort.coerceIn(1025, 65535)
        if (runningFlag.get()) {
            if (_port.value == safePort) return Result.success(Unit)
            stop()
        }
        return runCatching {
            val ss = ServerSocket()
            ss.reuseAddress = true
            ss.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), safePort), 16)
            serverSocket = ss
            _port.value = safePort
            pool = Executors.newCachedThreadPool()
            runningFlag.set(true)
            _isRunning.value = true

            acceptThread = Thread({
                while (runningFlag.get()) {
                    try {
                        val client = ss.accept()
                        pool.execute { handleSession(client) }
                    } catch (_: Exception) {
                        if (!runningFlag.get()) break
                    }
                }
            }, "DlsSmtpCatcher-$safePort").apply {
                isDaemon = true
                start()
            }
        }.onFailure {
            runningFlag.set(false)
            _isRunning.value = false
        }
    }

    fun stop() {
        runningFlag.set(false)
        _isRunning.value = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { pool.shutdownNow() }
        acceptThread?.interrupt()
        acceptThread = null
    }

    fun clearEmails() {
        _emails.value = emptyList()
    }

    fun recordDirect(from: String, to: String, subject: String, body: String, raw: String = body) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = CapturedEmail(
            id = idCounter.getAndIncrement(),
            timestamp = ts,
            from = from.ifBlank { "noreply@localhost" },
            to = to.ifBlank { "test@localhost" },
            subject = subject.ifBlank { "(No Subject)" },
            body = body,
            raw = raw.take(16_000)
        )
        _emails.update { (listOf(entry) + it).take(100) }
    }

    private fun handleSession(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 15_000
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8))
                val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
                fun send(line: String) {
                    writer.write("$line\r\n")
                    writer.flush()
                }
                send("220 dls-host.local ESMTP DLS Mail Catcher")

                var mailFrom = ""
                val rcptTo = mutableListOf<String>()
                var inData = false
                val dataBuf = StringBuilder()

                while (true) {
                    val line = reader.readLine() ?: break
                    if (inData) {
                        if (line == ".") {
                            inData = false
                            val raw = dataBuf.toString()
                            val headerBlock = raw.substringBefore("\n\n").substringBefore("\r\n\r\n")
                            val bodyPart = if (raw.contains("\n\n")) raw.substringAfter("\n\n") else raw
                            val subject = headerBlock.lineSequence()
                                .firstOrNull { it.startsWith("Subject:", ignoreCase = true) }
                                ?.substringAfter(":")?.trim().orEmpty()
                            recordDirect(
                                from = mailFrom,
                                to = rcptTo.joinToString(", "),
                                subject = subject,
                                body = bodyPart.trim(),
                                raw = raw
                            )
                            dataBuf.setLength(0)
                            rcptTo.clear()
                            mailFrom = ""
                            send("250 2.0.0 OK: Message captured by DLS Host")
                        } else {
                            val unescaped = if (line.startsWith("..")) line.substring(1) else line
                            if (dataBuf.length < 64_000) dataBuf.appendLine(unescaped)
                        }
                        continue
                    }

                    val upper = line.uppercase(Locale.US)
                    when {
                        upper.startsWith("EHLO") -> {
                            send("250-dls-host.local Hello")
                            send("250-SIZE 10485760")
                            send("250 OK")
                        }
                        upper.startsWith("HELO") -> send("250 dls-host.local Hello")
                        upper.startsWith("MAIL FROM:") -> {
                            mailFrom = line.substringAfter(":").trim().trim('<', '>')
                            send("250 2.1.0 OK")
                        }
                        upper.startsWith("RCPT TO:") -> {
                            rcptTo.add(line.substringAfter(":").trim().trim('<', '>'))
                            send("250 2.1.5 OK")
                        }
                        upper == "DATA" -> {
                            inData = true
                            send("354 End data with <CR><LF>.<CR><LF>")
                        }
                        upper == "RSET" -> {
                            mailFrom = ""
                            rcptTo.clear()
                            dataBuf.setLength(0)
                            send("250 OK")
                        }
                        upper == "NOOP" -> send("250 OK")
                        upper == "QUIT" -> {
                            send("221 Bye")
                            break
                        }
                        else -> send("250 OK")
                    }
                }
            } catch (_: Exception) {
                // Ignore client disconnect
            }
        }
    }

    /**
     * Real TCP SMTP self-test so the user can verify end-to-end SMTP delivery on 127.0.0.1:port.
     */
    suspend fun sendSelfTestEmail(
        subject: String = "تست SMTP لوکال — DLS Host",
        body: String = "این ایمیل به‌صورت واقعی از طریق پروتکل SMTP به پورت 127.0.0.1:${_port.value} ارسال و دریافت شد."
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val targetPort = _port.value
            if (!runningFlag.get()) start(targetPort).getOrThrow()
            Socket("127.0.0.1", targetPort).use { s ->
                s.soTimeout = 5_000
                val r = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
                val w = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8))
                fun cmd(c: String) {
                    w.write("$c\r\n"); w.flush()
                    r.readLine()
                }
                r.readLine() // 220 greeting
                cmd("HELO localhost")
                cmd("MAIL FROM:<app@dls-host.local>")
                cmd("RCPT TO:<dev@localhost>")
                cmd("DATA")
                w.write("From: app@dls-host.local\r\n")
                w.write("To: dev@localhost\r\n")
                w.write("Subject: $subject\r\n")
                w.write("Content-Type: text/plain; charset=UTF-8\r\n\r\n")
                w.write("$body\r\n.\r\n")
                w.flush()
                r.readLine() // 250 ok
                cmd("QUIT")
            }
        }
    }
}
