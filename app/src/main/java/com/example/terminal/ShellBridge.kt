package com.example.terminal

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.remote.RemoteControl
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.concurrent.thread

/**
 * پل بین شل و موتورهای داخل برنامه: توابع python / php / node / pip / dls در شل،
 * دستور را از طریق 127.0.0.1 به برنامه می‌فرستند و خروجی را پس می‌گیرند.
 * ورودی تعاملی (REPL و input) پشتیبانی نمی‌شود.
 */
object ShellBridge {
    /** ViewModel این تابع را ثبت می‌کند. */
    @Volatile
    var runner: (suspend (cwd: File, args: List<String>, emit: (String) -> Unit) -> Boolean)? = null

    private val token = UUID.randomUUID().toString()
    private var server: ServerSocket? = null

    @Volatile
    private var appContext: Context? = null

    /** سرور را بالا می‌آورد و فایل راه‌انداز شل را می‌سازد؛ مسیر آن برای متغیر ENV است. */
    @Synchronized
    fun prepare(context: Context): String {
        val socket = server ?: ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).also { s ->
            server = s
            thread(isDaemon = true, name = "shell-bridge") {
                while (!s.isClosed) {
                    val client = runCatching { s.accept() }.getOrNull() ?: continue
                    thread(isDaemon = true) { runCatching { handle(client) } }
                }
            }
        }
        val functions = listOf("python", "python3", "py", "php", "node", "npm", "pip", "pip3", "dls")
            .joinToString("\n") { "$it() { _dls $it \"$@\"; }" }
        val site = com.example.data.StarterProjectSeeder.getWebRoot(context).absolutePath
        appContext = context.applicationContext
        // تاریخچه‌ی دستورها: فایل ذخیره می‌شود، ↑ و ↓ و Ctrl+R کار می‌کنند
        val histPath = File(context.filesDir, "shell_history").absolutePath
        val script = """
            |[ -r /system/etc/mkshrc ] && . /system/etc/mkshrc
            |set -o emacs
            |HISTFILE='${histPath}'
            |HISTSIZE=2000
            |export HISTFILE HISTSIZE
            |_dls() {
            |  local out code
            |  out=${'$'}(print -rN -- '$token' "${'$'}PWD" "${'$'}#" "${'$'}@" | toybox nc -q 600 127.0.0.1 ${socket.localPort})
            |  if [ -z "${'$'}out" ]; then print -r -- "bridge: no response" >&2; return 1; fi
            |  code=${'$'}{out##*${'$'}'\001'}
            |  out=${'$'}{out%${'$'}'\001'*}
            |  [ -n "${'$'}out" ] && print -r -- "${'$'}out"
            |  return ${'$'}code
            |}
        """.trimMargin() + "\n" + functions + "\n" + LinuxEnv.shellFunctions(context, site)
        return File(context.filesDir, "shellrc").apply { writeText(script) }.absolutePath
    }

    /** Codespaces: ابزارها روی سرور گیت‌هاب نصب می‌شوند و حافظه گوشی مصرف نمی‌شود. */
    private fun openCloud(repo: String, log: (String) -> Unit): Boolean {
        if (!Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+").matches(repo)) {
            log("usage: cloud user/repo")
            return false
        }
        val context = appContext ?: return false
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://codespaces.new/$repo"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrElse { log("cannot open browser: ${it.message}"); false }
    }

    private fun readField(input: InputStream): String {
        val buffer = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b <= 0) break
            require(buffer.size() < 65_536) { "argument too long" }
            buffer.write(b)
        }
        return buffer.toString("UTF-8")
    }

    private fun handle(client: Socket) = client.use { socket ->
        socket.soTimeout = 10_000
        val input = socket.getInputStream().buffered()
        if (readField(input) != token) return@use
        val cwd = File(readField(input))
        val count = readField(input).toIntOrNull()?.takeIf { it in 1..256 } ?: return@use
        val args = List(count) { readField(input) }
        val output = StringBuffer()
        val engine = runner
        val ok = when {
            RemoteControl.isLocked -> false.also { output.append("برنامه توسط مدیر قفل شده است\n") }
            args.first() == "linux-setup" -> appContext?.let { context ->
                LinuxEnv.install(context) { output.append(it).append('\n') }
            } ?: false
            args.first() == "cloud" -> openCloud(args.getOrNull(1).orEmpty()) { output.append(it).append('\n') }
            engine == null -> false.also { output.append("app engine is not ready\n") }
            else -> synchronized(this) {
                runCatching {
                    runBlocking { engine(cwd, args) { output.append(it).append('\n') } }
                }.getOrElse { output.append("error: ${it.message}\n"); false }
            }
        }
        val text = output.toString().trimEnd('\n') + "\u0001" + (if (ok) 0 else 1)
        socket.getOutputStream().apply { write(text.toByteArray()); flush() }
    }
}
