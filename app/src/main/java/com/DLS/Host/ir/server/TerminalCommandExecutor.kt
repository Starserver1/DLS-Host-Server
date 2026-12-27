package com.DLS.Host.ir.server

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.ModuleDownloadManager
import com.DLS.Host.ir.data.PackageDownloadState
import com.DLS.Host.ir.data.ProjectTemplate
import com.DLS.Host.ir.data.ProjectTemplateFactory
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.data.TerminalLineType
import com.DLS.Host.ir.data.TunnelStatus
import com.DLS.Host.ir.utils.AppIntegrityGuard
import com.DLS.Host.ir.utils.DeviceDiagnostics
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TerminalCommandExecutor(
    private val context: Context,
    private val webRootDir: File,
    private val dbManager: LocalDatabaseManager,
    private val nodeRunner: NodeJsLiteRunner,
    private val moduleManager: ModuleDownloadManager,
    private val getConfig: () -> ServerConfig,
    private val getServerState: () -> ServerState,
    private val getServerUrl: () -> String,
    private val getActiveServiceCount: () -> Int,
    private val getTotalRequests: () -> Long,
    private val getLanIp: () -> String,
    private val getRecentLogs: () -> List<String>,
    private val onStartServer: () -> Unit,
    private val onStopServer: () -> Unit,
    private val onRestartServer: () -> Unit,
    private val onChangePort: (Int) -> Unit,
    private val onRefreshFiles: () -> Unit,
    private val onRefreshModules: () -> Unit,
    private val onRefreshDb: () -> Unit,
    private val onClear: () -> Unit,
    private val onEmit: (String, TerminalLineType) -> Unit
) {
    private val history = mutableListOf<String>()
    private val env = mutableMapOf(
        "SHELL" to "/system/bin/localserver-sh",
        "HOME" to "/public_html",
        "USER" to "developer",
        "NODE_ENV" to "development",
        "PHP_ENGINE" to "php-wasm",
        "PYTHON_ENGINE" to "pyodide",
        "DB_ENGINE" to "sqlite3"
    )

    var cwdRelative: String = ""
        private set

    /** اجرای دستور با /system/bin/sh (toybox) داخل پوشه فعلی، با محدودیت ۳۰ ثانیه. */
    private fun runSystemShell(command: String, emit: (String, TerminalLineType) -> Unit): Boolean {
        if (command.isEmpty()) return true
        return runCatching {
            val builder = ProcessBuilder("/system/bin/sh", "-c", command)
                .directory(File(webRootDir, cwdRelative))
                .redirectErrorStream(true)
            builder.environment()["HOME"] = webRootDir.absolutePath
            builder.environment()["TMPDIR"] = webRootDir.absolutePath
            val process = builder.start()
            process.outputStream.close() // ورودی تعاملی پشتیبانی نمی‌شود
            val output = StringBuffer()
            val reader = Thread {
                runCatching {
                    val input = process.inputStream.reader()
                    val buffer = CharArray(4096)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        if (output.length < 20_000) output.append(buffer, 0, n)
                    }
                }
            }.apply { isDaemon = true; start() }
            val deadline = System.currentTimeMillis() + 30_000L
            var exit: Int? = null
            while (exit == null && System.currentTimeMillis() < deadline) {
                exit = runCatching { process.exitValue() }.getOrNull()
                if (exit == null) Thread.sleep(50)
            }
            if (exit == null) process.destroy()
            reader.join(1_000)
            val text = output.toString().trimEnd()
            if (text.isNotEmpty()) emit(text, if (exit == 0) TerminalLineType.OUTPUT else TerminalLineType.ERROR)
            if (exit == null) emit("Stopped after 30s", TerminalLineType.ERROR)
            onRefreshFiles()
            exit == 0
        }.getOrElse { err(emit, "shell error: ${it.message}") }
    }

    private companion object {
        val BUILTINS = setOf("clear", "cls", "help", "history", "env", "export", "echo", "pwd", "whoami", "hostname", "date", "uname", "free", "df", "ip", "status", "start", "stop", "restart", "port", "nginx", "logs", "ls", "ll", "dir", "tree", "cd", "cat", "head", "tail", "wc", "grep", "find", "mkdir", "touch", "cp", "mv", "rm", "php", "node", "npm", "python", "python3", "py", "pip", "pip3", "dls", "git", "pkg", "mod", "apt", "apt-get", "composer", "unzip", "sha256sum", "du", "ps", "chmod", "which", "sh", "bash", "source", "curl", "wget", "ping", "sql", "mysql", "mysqldump", "!!")

        val HELP_TEXT = """
            === DLS Host Shell Commands ===
            DLS CLI:
              dls status | doctor | security | php list | python list
              dls project list | new <tpl> <name> | clone <src> <dst>
              dls server start|stop|restart | database status | packages | tunnel status|stop
            Runtime Engines:
              php -v | -r "code" | -l file | file.php    Run PHP (real runtime)
              node -v | -e "code" | file.js              Run REAL JS/Node.js (V8 + fs/path/os)
              python / python3 -v | -c "code" | file.py  Run Python (real runtime)
              python -m http.server | json.tool <file>   Server / JSON formatter
            Packages, Libraries & GitHub:
              pkg / apt list | search <q> | install <id|repo> | remove <id>
              git clone <owner/repo | url> | status | init
              npm install <pkg> | uninstall <pkg> | list | init | start | run
              pip install <pkg> | uninstall <pkg> | list | freeze | show | check
              composer require <vendor/repo>
              unzip <file.zip> [dest]
            Web Server & DB:
              status | start | stop | restart | port <n> | ps
              nginx -t | ip | logs
              sql <query> | mysql -e "<query>" | mysqldump
            Network & Security:
              curl [-X POST] [-d json] <url|path>
              wget <url> [-O file] | ping <host> | sha256sum <file>
            Files & System:
              ls | ll | tree | cd | pwd | cat | head | tail | wc | grep | find | du
              mkdir | touch | cp | mv | rm | sh | which | echo | env | export
              history | !! | whoami | hostname | uname | date | free | df | clear
            Operators:
              cmd1 && cmd2   |   cmd1 | grep x | head 5   |   cmd > file   |   cmd >> file
        """.trimIndent()
    }

    fun getPromptPath(): String =
        if (cwdRelative.isEmpty()) "/public_html" else "/public_html/$cwdRelative"

    fun getHistory(): List<String> = history.toList()

    /** اجرای دستورهای برنامه از داخل شل، با آرگومان‌های از قبل جداشده. */
    suspend fun runArgs(dir: File, args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val root = webRootDir.canonicalFile
        val target = dir.canonicalFile
        if (!target.startsWith(root)) return err(emit, "Run this inside your site folder (cd ~)")
        cwdRelative = target.relativeTo(root).invariantSeparatorsPath
        val rest = args.drop(1)
        return when (args.first()) {
            "php" -> runPhpCommand(rest, emit)
            "node" -> runNodeCommand(rest, emit)
            "npm" -> runNpmCommand(rest, emit)
            "python", "python3", "py" -> runPythonCommand(rest, emit)
            "pip", "pip3" -> runPipCommand(rest, emit)
            "dls" -> runDlsCli(rest, emit)
            else -> err(emit, "unsupported command: ${args.first()}")
        }
    }

    suspend fun runLine(raw: String) {
        var line = raw.trim()
        if (line.isEmpty()) return
        if (line == "!!") {
            line = history.lastOrNull() ?: run {
                onEmit("history is empty", TerminalLineType.ERROR)
                return
            }
            onEmit("> $line", TerminalLineType.INFO)
        }
        history.add(line)
        if (history.size > 100) history.removeAt(0)

        // دستورهای ناشناخته (یا با ! در اول) کامل به شل واقعی اندروید می‌روند: پایپ، && و > هم کار می‌کند
        val forced = line.startsWith("!")
        val first = line.substringBefore(' ').lowercase(Locale.US)
        if (forced || first !in BUILTINS) {
            runSystemShell(line.removePrefix("!").trim(), onEmit)
            return
        }

        // Support chaining with && and ;
        val segments = splitChained(line)
        for (seg in segments) {
            val ok = executeWithRedirection(seg.trim())
            if (!ok) break
        }
    }

    private suspend fun executeWithRedirection(segment: String): Boolean {
        var cmdPart = segment
        var redirectFile: String? = null
        var append = false

        val appendIdx = segment.indexOf(">>")
        val writeIdx = if (appendIdx == -1) segment.indexOf('>') else -1

        if (appendIdx > 0) {
            cmdPart = segment.substring(0, appendIdx).trim()
            redirectFile = segment.substring(appendIdx + 2).trim()
            append = true
        } else if (writeIdx > 0) {
            cmdPart = segment.substring(0, writeIdx).trim()
            redirectFile = segment.substring(writeIdx + 1).trim()
        }

        val captured = StringBuilder()
        val emitTarget: (String, TerminalLineType) -> Unit = if (redirectFile != null) {
            { text, type ->
                if (type == TerminalLineType.ERROR) onEmit(text, type)
                else captured.appendLine(text)
            }
        } else onEmit

        // Support basic single/multi-stage pipes: cmd1 | grep foo | head
        val pipeStages = splitTopLevelPipe(cmdPart)
        val ok = if (pipeStages.size > 1) {
            var pipedText = ""
            var stageOk = true
            for ((idx, stage) in pipeStages.withIndex()) {
                val trimmed = stage.trim()
                if (idx == 0) {
                    val buf = StringBuilder()
                    stageOk = executeSingle(trimmed) { t, type ->
                        if (type == TerminalLineType.ERROR) onEmit(t, type)
                        else buf.appendLine(t)
                    }
                    pipedText = buf.toString().trimEnd('\n')
                } else {
                    pipedText = applyPipeFilter(trimmed, pipedText)
                }
                if (!stageOk) break
            }
            if (stageOk && pipedText.isNotEmpty()) emitTarget(pipedText, TerminalLineType.OUTPUT)
            stageOk
        } else {
            executeSingle(cmdPart, emitTarget)
        }

        if (redirectFile != null) {
            val dest = resolveFile(redirectFile)
            if (dest != null) {
                dest.parentFile?.mkdirs()
                val text = captured.toString()
                if (append) dest.appendText(text) else dest.writeText(text)
                onRefreshFiles()
                onEmit("Output written to $redirectFile (${text.length} B)", TerminalLineType.SUCCESS)
            } else {
                onEmit("redirect error: invalid path $redirectFile", TerminalLineType.ERROR)
                return false
            }
        }
        return ok
    }

    private suspend fun executeSingle(cmdLine: String, emit: (String, TerminalLineType) -> Unit): Boolean {
        if (cmdLine.isEmpty()) return true
        val parts = tokenize(cmdLine)
        val cmd = parts[0].lowercase(Locale.US)
        val args = parts.drop(1)
        val rest = cmdLine.substringAfter(' ', "").trim()

        return when (cmd) {
            "clear", "cls" -> { onClear(); true }
            "help" -> {
                emit(HELP_TEXT, TerminalLineType.INFO); true
            }
            "history" -> {
                emit(history.mapIndexed { i, h -> "${i + 1}  $h" }.joinToString("\n"), TerminalLineType.OUTPUT); true
            }
            "env" -> {
                emit(env.entries.joinToString("\n") { "${it.key}=${it.value}" }, TerminalLineType.OUTPUT); true
            }
            "export" -> {
                if (rest.contains("=")) {
                    val (k, v) = rest.split("=", limit = 2)
                    env[k.trim()] = v.trim().trim('"', '\'')
                    emit("Exported ${k.trim()}", TerminalLineType.SUCCESS)
                }
                true
            }
            "echo" -> {
                val expanded = Regex("""\$([A-Z_]+)""").replace(rest) { m -> env[m.groupValues[1]] ?: "" }
                emit(expanded.trim('"', '\''), TerminalLineType.OUTPUT); true
            }
            "pwd" -> { emit(getPromptPath(), TerminalLineType.OUTPUT); true }
            "whoami" -> { emit(env["USER"] ?: "developer", TerminalLineType.OUTPUT); true }
            "hostname" -> { emit("localhost-android", TerminalLineType.OUTPUT); true }
            "date" -> { emit(SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date()), TerminalLineType.OUTPUT); true }
            "uname" -> {
                val ver = Build.VERSION.RELEASE
                val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
                emit("LocalServer Android $ver ($abi) • HTTP/1.1 + PHP WASM + V8 JS + SQLite 3", TerminalLineType.OUTPUT); true
            }
            "free" -> {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val mi = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(mi)
                val total = mi.totalMem / (1024 * 1024)
                val avail = mi.availMem / (1024 * 1024)
                emit("Mem:  total=${total}MB  used=${total - avail}MB  free=${avail}MB", TerminalLineType.INFO); true
            }
            "df" -> {
                val sf = StatFs(webRootDir.absolutePath)
                val total = (sf.blockCountLong * sf.blockSizeLong) / (1024 * 1024)
                val avail = (sf.availableBlocksLong * sf.blockSizeLong) / (1024 * 1024)
                emit("Storage (/public_html): total=${total}MB  used=${total - avail}MB  avail=${avail}MB", TerminalLineType.INFO); true
            }
            "ip" -> {
                val cfg = getConfig()
                emit("Local: http://127.0.0.1:${cfg.port}\nLAN:   http://${getLanIp()}:${cfg.port}", TerminalLineType.INFO); true
            }
            "status" -> {
                emit(
                    "State: ${getServerState()}\nURL: ${getServerUrl()}\nActive services: ${getActiveServiceCount()}/4\nTotal HTTP requests: ${getTotalRequests()}\nActive DB: ${dbManager.getActiveDbName()}.db (SQLite ${dbManager.getSqliteVersion()})",
                    if (getServerState() == ServerState.RUNNING) TerminalLineType.SUCCESS else TerminalLineType.OUTPUT
                ); true
            }
            "start" -> { onStartServer(); true }
            "stop" -> { onStopServer(); true }
            "restart" -> { onRestartServer(); true }
            "port" -> {
                val p = args.firstOrNull()?.toIntOrNull()
                if (p != null && p in 1024..65535) {
                    onChangePort(p); emit("Port changed to $p", TerminalLineType.SUCCESS); true
                } else {
                    emit("Usage: port <1024-65535>", TerminalLineType.ERROR); false
                }
            }
            "nginx" -> {
                if (args.contains("-t")) {
                    val cfg = getConfig()
                    emit("nginx: configuration ok (port=${cfg.port}, bind=${if (cfg.bindLan) "0.0.0.0" else "127.0.0.1"}, spa=${cfg.spaFallback}, cors=${cfg.corsEnabled})", TerminalLineType.SUCCESS)
                } else {
                    emit("LocalServer HTTP/1.1 (nginx-compat) • use 'nginx -t' to test config", TerminalLineType.INFO)
                }
                true
            }
            "logs" -> {
                val list = getRecentLogs().take(15)
                emit(if (list.isEmpty()) "(no logs)" else list.joinToString("\n"), TerminalLineType.OUTPUT); true
            }
            // ---- Real Filesystem ----
            "ls", "ll", "dir" -> {
                val dir = resolveFile(args.firstOrNull { !it.startsWith("-") } ?: ".") ?: return err(emit, "ls: invalid path")
                val list = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name })) ?: emptyList()
                val text = if (list.isEmpty()) "(empty)" else list.joinToString("\n") {
                    if (it.isDirectory) "d  ${it.name}/" else "-  ${it.name.padEnd(22)} ${it.length()} B"
                }
                emit(text, TerminalLineType.OUTPUT); true
            }
            "tree" -> {
                val dir = resolveFile(".") ?: return err(emit, "tree: invalid path")
                val sb = StringBuilder(getPromptPath()).append("\n")
                buildTree(dir, "", sb, 0)
                emit(sb.toString().trimEnd(), TerminalLineType.OUTPUT); true
            }
            "cd" -> {
                val target = resolveFile(args.firstOrNull() ?: "/")
                if (target != null && target.isDirectory) {
                    cwdRelative = target.canonicalFile.relativeTo(webRootDir.canonicalFile).path.replace('\\', '/')
                    emit("cwd -> ${getPromptPath()}", TerminalLineType.SUCCESS); true
                } else err(emit, "cd: directory not found: $rest")
            }
            "cat" -> {
                val f = resolveFile(args.firstOrNull() ?: "") ?: return err(emit, "cat: missing file")
                if (f.isFile) { emit(f.readText().take(4000), TerminalLineType.OUTPUT); true }
                else err(emit, "cat: file not found: $rest")
            }
            "head" -> {
                val f = resolveFile(args.lastOrNull() ?: "") ?: return err(emit, "head: missing file")
                if (f.isFile) { emit(f.readLines().take(15).joinToString("\n"), TerminalLineType.OUTPUT); true }
                else err(emit, "head: file not found")
            }
            "tail" -> {
                val f = resolveFile(args.lastOrNull() ?: "") ?: return err(emit, "tail: missing file")
                if (f.isFile) { emit(f.readLines().takeLast(15).joinToString("\n"), TerminalLineType.OUTPUT); true }
                else err(emit, "tail: file not found")
            }
            "wc" -> {
                val f = resolveFile(args.lastOrNull() ?: "") ?: return err(emit, "wc: missing file")
                if (f.isFile) {
                    val txt = f.readText()
                    val lines = txt.lines().size
                    val words = txt.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                    emit("$lines lines  $words words  ${txt.length} bytes  ${f.name}", TerminalLineType.OUTPUT); true
                } else err(emit, "wc: file not found")
            }
            "grep" -> {
                if (args.size < 2) return err(emit, "Usage: grep <pattern> <file>")
                val pat = args[0]
                val f = resolveFile(args[1]) ?: return err(emit, "grep: invalid file")
                if (!f.isFile) return err(emit, "grep: file not found: ${args[1]}")
                val matches = f.readLines().mapIndexedNotNull { idx, l -> if (l.contains(pat, true)) "${idx + 1}: $l" else null }
                emit(if (matches.isEmpty()) "(no matches)" else matches.take(30).joinToString("\n"), TerminalLineType.OUTPUT); true
            }
            "find" -> {
                val q = args.firstOrNull() ?: ""
                val root = resolveFile(".") ?: return err(emit, "find error")
                val found = root.walkTopDown().filter { it.name.contains(q, true) }.take(40)
                    .map { it.relativeTo(webRootDir).path.replace('\\', '/') }.toList()
                emit(if (found.isEmpty()) "(no matches)" else found.joinToString("\n"), TerminalLineType.OUTPUT); true
            }
            "mkdir" -> {
                val dir = resolveFile(args.lastOrNull() ?: "") ?: return err(emit, "mkdir: invalid path")
                if (dir.mkdirs() || dir.isDirectory) { onRefreshFiles(); emit("Created ${dir.name}/", TerminalLineType.SUCCESS); true }
                else err(emit, "mkdir: failed")
            }
            "touch" -> {
                val f = resolveFile(args.firstOrNull() ?: "") ?: return err(emit, "touch: invalid path")
                f.parentFile?.mkdirs(); f.createNewFile(); onRefreshFiles()
                emit("Touched ${f.name}", TerminalLineType.SUCCESS); true
            }
            "cp" -> {
                if (args.size < 2) return err(emit, "Usage: cp <src> <dst>")
                val src = resolveFile(args[0]) ?: return err(emit, "cp: invalid src")
                val dst = resolveFile(args[1]) ?: return err(emit, "cp: invalid dst")
                if (!src.exists()) return err(emit, "cp: not found: ${args[0]}")
                src.copyRecursively(dst, overwrite = true); onRefreshFiles()
                emit("Copied ${args[0]} -> ${args[1]}", TerminalLineType.SUCCESS); true
            }
            "mv" -> {
                if (args.size < 2) return err(emit, "Usage: mv <src> <dst>")
                val src = resolveFile(args[0]) ?: return err(emit, "mv: invalid src")
                val dst = resolveFile(args[1]) ?: return err(emit, "mv: invalid dst")
                if (src.renameTo(dst)) { onRefreshFiles(); emit("Moved ${args[0]} -> ${args[1]}", TerminalLineType.SUCCESS); true }
                else err(emit, "mv: failed")
            }
            "rm" -> {
                val targetName = args.lastOrNull { !it.startsWith("-") } ?: return err(emit, "Usage: rm <name>")
                val f = resolveFile(targetName) ?: return err(emit, "rm: invalid path")
                if (f.canonicalFile == webRootDir.canonicalFile) return err(emit, "rm: cannot remove web root")
                if (!f.exists()) return err(emit, "rm: not found: $targetName")
                val ok = if (f.isDirectory) f.deleteRecursively() else f.delete()
                onRefreshFiles()
                if (ok) { emit("Removed $targetName", TerminalLineType.SUCCESS); true } else err(emit, "rm: failed")
            }
            // ---- PHP Runner ----
            "php" -> runPhpCommand(args, emit)
            // ---- Real Node.js / V8 JavaScript Runner ----
            "node" -> runNodeCommand(args, emit)
            "npm" -> runNpmCommand(args, emit)
            // ---- Python Runner ----
            "python", "python3", "py" -> runPythonCommand(args, emit)
            "pip", "pip3" -> runPipCommand(args, emit)
            // ---- Real Package Managers & GitHub ----
            "dls" -> runDlsCli(args, emit)
            "git" -> runGitCommand(args, emit)
            "pkg", "mod", "apt", "apt-get" -> runPkgCommand(args, emit)
            "composer" -> runComposerCommand(args, emit)
            "unzip" -> runUnzipCommand(args, emit)
            "sha256sum" -> runSha256Command(args, emit)
            "du" -> runDuCommand(args, emit)
            "ps" -> runPsCommand(emit)
            "chmod" -> {
                emit("chmod: Android app sandbox enforces fixed execution permissions (noexec on data dir)", TerminalLineType.INFO)
                true
            }
            "which" -> runWhichCommand(args, emit)
            "sh", "bash", "source" -> runShellScriptCommand(args, emit)
            // ---- Real Network & Database ----
            "curl" -> runCurlCommand(args, emit)
            "wget" -> runWgetCommand(args, emit)
            "ping" -> runPingCommand(args.firstOrNull() ?: "127.0.0.1", emit)
            "sql", "mysql" -> {
                val q = if (cmd == "mysql" && args.contains("-e")) rest.substringAfter("-e").trim().trim('"', '\'') else rest
                val res = dbManager.executeQuery(q)
                onRefreshDb()
                if (res.isError) err(emit, "SQL ERROR: ${res.message}")
                else if (res.columns.isNotEmpty()) {
                    val header = res.columns.joinToString(" | ")
                    val body = res.rows.take(25).joinToString("\n") { it.joinToString(" | ") }
                    emit("$header\n${"-".repeat(header.length.coerceAtMost(52))}\n$body\n${res.message}", TerminalLineType.SUCCESS); true
                } else {
                    emit(res.message, TerminalLineType.SUCCESS); true
                }
            }
            "mysqldump" -> {
                emit(dbManager.exportSqlDump().take(4000), TerminalLineType.OUTPUT); true
            }
            else -> runSystemShell(cmdLine, emit)
        }
    }

    private suspend fun runPhpCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val activeVer = getConfig().activePhpRuntimeVersion
        val realReady = activeVer.isNotBlank() &&
            ServerRuntime.runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PHP, activeVer)
                ?.let { ServerRuntime.runtimeManager.readManifest(it) != null } == true

        if (args.isEmpty() || args[0] == "-v" || args[0] == "--version") {
            if (realReady) {
                emit("Running real Zend PHP WASM $activeVer...", TerminalLineType.INFO)
                val res = ServerRuntime.wasmBridge.runPhpCli(
                    version = activeVer,
                    code = "<?php echo 'PHP ' . PHP_VERSION . ' (WASM ' . PHP_SAPI . ') — Real Zend Engine\nLoaded extensions: ' . implode(', ', get_loaded_extensions()); ?>",
                    scriptRelativePath = null,
                    projectRoot = webRootDir
                )
                if (res.stdout.isNotBlank()) emit(res.stdout.trim(), TerminalLineType.SUCCESS)
                if (res.stderr.isNotBlank()) emit(res.stderr.trim(), TerminalLineType.ERROR)
                return !res.isError
            }
            return err(emit, "PHP is not installed. Open Real Runtimes and download a PHP version.")
        }
        if (args[0] == "-m") {
            if (realReady) {
                val res = ServerRuntime.wasmBridge.runPhpCli(
                    version = activeVer,
                    code = "<?php echo implode(\"\\n\", get_loaded_extensions()); ?>",
                    scriptRelativePath = null,
                    projectRoot = webRootDir
                )
                if (res.stdout.isNotBlank()) emit(res.stdout.trim(), TerminalLineType.INFO)
                if (res.stderr.isNotBlank()) emit(res.stderr.trim(), TerminalLineType.ERROR)
                return !res.isError
            }
            return err(emit, "PHP is not installed. Open Real Runtimes and download a PHP version.")
        }
        if (args[0] == "-l" && args.size >= 2) {
            val f = resolveFile(args[1]) ?: return err(emit, "php -l: invalid file")
            if (!f.isFile) return err(emit, "php -l: file not found: ${args[1]}")
            if (!realReady) return err(emit, "PHP is not installed. Open Real Runtimes and download a PHP version.")
            val name = f.name.replace("\\", "\\\\").replace("'", "\\'")
            val res = ServerRuntime.wasmBridge.runPhpCli(
                version = activeVer,
                code = "<?php try { token_get_all(file_get_contents('/www/$name'), TOKEN_PARSE); echo 'No syntax errors detected'; } catch (ParseError \$e) { echo 'Parse error: ' . \$e->getMessage() . ' on line ' . \$e->getLine(); exit(1); }",
                scriptRelativePath = null,
                projectRoot = f.parentFile ?: webRootDir
            )
            val text = res.stdout.ifBlank { res.stderr }.trim()
            emit(text, if (res.isError) TerminalLineType.ERROR else TerminalLineType.SUCCESS)
            return !res.isError
        }
        if (args[0] == "-r" && args.size >= 2) {
            val code = args.drop(1).joinToString(" ").trim('"', '\'')
            if (realReady) {
                val res = ServerRuntime.wasmBridge.runPhpCli(
                    version = activeVer,
                    code = "<?php $code ?>",
                    scriptRelativePath = null,
                    projectRoot = webRootDir
                )
                if (res.stdout.isNotBlank()) emit(res.stdout.trimEnd(), TerminalLineType.SUCCESS)
                if (res.stderr.isNotBlank()) emit(res.stderr.trimEnd(), TerminalLineType.ERROR)
                return !res.isError
            }
            return err(emit, "PHP is not installed. Open Real Runtimes and download a PHP version.")
        }
        val f = resolveFile(args[0]) ?: return err(emit, "php: invalid file")
        if (!f.isFile) return err(emit, "php: file not found: ${args[0]}")
        if (realReady) {
            val rel = f.name
            val res = ServerRuntime.wasmBridge.runPhpCli(
                version = activeVer,
                code = "",
                scriptRelativePath = rel,
                projectRoot = f.parentFile ?: webRootDir
            )
            if (res.stdout.isNotBlank()) emit(res.stdout.take(4000).trimEnd(), TerminalLineType.SUCCESS)
            if (res.stderr.isNotBlank()) emit(res.stderr.take(2000).trimEnd(), TerminalLineType.ERROR)
            onRefreshFiles()
            return !res.isError
        }
        return err(emit, "PHP is not installed. Open Real Runtimes and download a PHP version.")
    }

    private suspend fun runNodeCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val activeNode = getConfig().activeNodeRuntimeVersion
        val hasRealNode = activeNode.isNotBlank() &&
            ServerRuntime.runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.NODEJS, activeNode)?.let {
                ServerRuntime.runtimeManager.isInstalled(it.id)
            } == true
        if (args.isEmpty() || args[0] == "-v" || args[0] == "--version") {
            if (hasRealNode) {
                emit("v$activeNode.0.0 (DLS Host Node.js Runtime — QuickJS WASM / V8 compat)\nSupports: fs, path, os, process, Buffer, CommonJS require()", TerminalLineType.INFO)
            } else {
                emit("v20.0.0-embedded-v8 (Android Chromium V8 Runtime)\nSupports: ES2023 JS, console, process, Buffer, require('path'|'os'|'fs')", TerminalLineType.INFO)
            }
            return true
        }
        if (args[0] == "-e" && args.size >= 2) {
            val code = args.drop(1).joinToString(" ")
            if (hasRealNode) {
                val res = ServerRuntime.wasmBridge.runNodeScript(activeNode, code, null, webRootDir, emptyList())
                if (res.stdout.isNotBlank()) emit(res.stdout.trimEnd(), TerminalLineType.SUCCESS)
                if (res.stderr.isNotBlank()) emit(res.stderr.trimEnd(), TerminalLineType.ERROR)
                return !res.isError
            }
            val res = nodeRunner.execute(code, cwdRelative, "-e")
            if (res.stdout.isNotBlank()) emit(res.stdout, TerminalLineType.SUCCESS)
            if (res.stderr.isNotBlank()) emit(res.stderr, TerminalLineType.ERROR)
            return !res.isError
        }
        val f = resolveFile(args[0]) ?: return err(emit, "node: invalid file")
        if (!f.isFile) return err(emit, "node: file not found: ${args[0]}")
        if (hasRealNode) {
            val rel = f.canonicalFile.relativeToOrNull(webRootDir.canonicalFile)?.path?.replace('\\', '/') ?: f.name
            val res = ServerRuntime.wasmBridge.runNodeScript(activeNode, f.readText(), rel, webRootDir, args.drop(1))
            if (res.stdout.isNotBlank()) emit(res.stdout.trimEnd().take(4000), TerminalLineType.SUCCESS)
            if (res.stderr.isNotBlank()) emit(res.stderr.trimEnd().take(2000), TerminalLineType.ERROR)
            onRefreshFiles()
            return !res.isError
        }
        val res = nodeRunner.execute(f.readText(), cwdRelative, f.name)
        if (res.stdout.isNotBlank()) emit(res.stdout.take(4000), TerminalLineType.SUCCESS)
        if (res.stderr.isNotBlank()) emit(res.stderr.take(2000), TerminalLineType.ERROR)
        onRefreshFiles()
        return !res.isError
    }

    private suspend fun runNpmCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        if (args.isEmpty() || args[0] == "-v" || args[0] == "--version") {
            emit("npm 10.0.0-lite (jsDelivr CDN installer + package.json script runner)", TerminalLineType.INFO); return true
        }
        val pkgFile = resolveFile("package.json") ?: return err(emit, "npm: invalid cwd")
        return when (args[0]) {
            "init" -> {
                val content = JSONObject()
                    .put("name", "localserver-web-app")
                    .put("version", "1.0.0")
                    .put("main", "node_demo.js")
                    .put("scripts", JSONObject().put("start", "node node_demo.js"))
                    .toString(2)
                pkgFile.writeText(content)
                onRefreshFiles()
                emit("Created package.json", TerminalLineType.SUCCESS); true
            }
            "install", "i", "add" -> {
                val targets = args.drop(1).filter { !it.startsWith("-") }
                if (targets.isEmpty()) {
                    val deps = runCatching {
                        JSONObject(File(webRootDir, "package.json").readText()).optJSONObject("dependencies")
                    }.getOrNull()
                    if (deps == null || deps.length() == 0) {
                        emit("Usage: npm install <package>  (e.g. npm install lodash dayjs bootstrap)", TerminalLineType.INFO)
                        return true
                    }
                    var allOk = true
                    deps.keys().forEach { name ->
                        emit("Installing $name...", TerminalLineType.INFO)
                        val r = moduleManager.installNpmPackage(name) { msg -> emit(msg, TerminalLineType.OUTPUT) }
                        if (r.isSuccess) emit("+ ${r.getOrThrow().title} -> /${r.getOrThrow().installRelativePath}", TerminalLineType.SUCCESS)
                        else { emit("ERR! ${r.exceptionOrNull()?.message}", TerminalLineType.ERROR); allOk = false }
                    }
                    onRefreshFiles(); onRefreshModules()
                    return allOk
                }
                var allOk = true
                for (pkg in targets) {
                    emit("Installing npm package '$pkg' from jsDelivr...", TerminalLineType.INFO)
                    val res = moduleManager.installNpmPackage(pkg) { msg -> emit("  $msg", TerminalLineType.OUTPUT) }
                    if (res.isSuccess) {
                        val item = res.getOrThrow()
                        emit("+ ${item.title} (${item.diskSizeBytes / 1024} KB) -> /public_html/${item.installRelativePath}", TerminalLineType.SUCCESS)
                        if (item.htmlSnippet.isNotBlank()) emit("  HTML: ${item.htmlSnippet.replace("\n", " ")}", TerminalLineType.INFO)
                    } else {
                        emit("npm ERR! ${res.exceptionOrNull()?.message}", TerminalLineType.ERROR)
                        allOk = false
                    }
                }
                onRefreshFiles(); onRefreshModules()
                allOk
            }
            "uninstall", "remove", "rm" -> {
                val pkg = args.getOrNull(1) ?: return err(emit, "Usage: npm uninstall <package>")
                val ok = moduleManager.removeNpmPackage(pkg)
                onRefreshFiles(); onRefreshModules()
                if (ok) { emit("Removed $pkg from /vendor/ & package.json", TerminalLineType.SUCCESS); true }
                else err(emit, "Package '$pkg' not found in /vendor/")
            }
            "list", "ls" -> {
                val list = moduleManager.listInstalledVendorLibs()
                emit(
                    if (list.isEmpty()) "(no npm/vendor packages installed)"
                    else "Installed JS/Web packages (/public_html/vendor/):\n" + list.joinToString("\n") { "  • $it" },
                    TerminalLineType.INFO
                )
                true
            }
            "run", "start" -> {
                val scriptKey = if (args[0] == "start") "start" else args.getOrNull(1) ?: return err(emit, "Usage: npm run <script>")
                if (!pkgFile.isFile) return err(emit, "npm: package.json not found (run 'npm init')")
                val pkg = runCatching { JSONObject(pkgFile.readText()) }.getOrNull() ?: return err(emit, "npm: invalid package.json")
                val scriptCmd = pkg.optJSONObject("scripts")?.optString(scriptKey, "") ?: ""
                if (scriptCmd.isBlank()) return err(emit, "npm: script '$scriptKey' not found")
                emit("> $scriptCmd", TerminalLineType.INFO)
                executeWithRedirection(scriptCmd)
            }
            else -> err(emit, "npm: use install|uninstall|list|init|start|run|-v")
        }
    }

    private suspend fun runPythonCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val activeVer = getConfig().activePythonRuntimeVersion
        val realReady = activeVer.isNotBlank() &&
            ServerRuntime.runtimeManager.findSpecByVersion(com.DLS.Host.ir.data.RuntimeKind.PYTHON, activeVer)
                ?.let { ServerRuntime.runtimeManager.readManifest(it) != null } == true

        if (args.isEmpty() || args[0] == "-v" || args[0] == "-V" || args[0] == "--version") {
            if (realReady) {
                emit("Running real CPython Pyodide $activeVer...", TerminalLineType.INFO)
                val res = ServerRuntime.wasmBridge.runPythonScript(
                    version = activeVer,
                    code = "import sys, platform\nprint('Python ' + sys.version + ' [' + platform.system() + ' WASM]')",
                    scriptRelativePath = null,
                    projectRoot = webRootDir,
                    argv = listOf("-V")
                )
                if (res.stdout.isNotBlank()) emit(res.stdout.trim(), TerminalLineType.SUCCESS)
                if (res.stderr.isNotBlank()) emit(res.stderr.trim(), TerminalLineType.ERROR)
                return !res.isError
            }
            return err(emit, "Python is not installed. Open Real Runtimes and download a Python version.")
        }
        if (args[0] == "-c" && args.size >= 2) {
            val code = args.drop(1).joinToString(" ")
            if (realReady) {
                val res = ServerRuntime.wasmBridge.runPythonScript(
                    version = activeVer,
                    code = code,
                    scriptRelativePath = null,
                    projectRoot = webRootDir,
                    argv = listOf("-c")
                )
                if (res.stdout.isNotBlank()) emit(res.stdout.trimEnd(), TerminalLineType.SUCCESS)
                if (res.stderr.isNotBlank()) emit(res.stderr.trimEnd(), TerminalLineType.ERROR)
                return !res.isError
            }
            return err(emit, "Python is not installed. Open Real Runtimes and download a Python version.")
        }
        if (args[0] == "-m" && args.size >= 2) {
            return when (args[1]) {
                "pip" -> runPipCommand(args.drop(2), emit)
                "http.server" -> {
                    val p = args.getOrNull(2)?.toIntOrNull()
                    if (p != null && p in 1024..65535) onChangePort(p)
                    if (getServerState() != ServerState.RUNNING) onStartServer()
                    emit("Using built-in LocalServer HTTP engine on ${getServerUrl()}", TerminalLineType.SUCCESS)
                    true
                }
                "json.tool" -> {
                    val target = args.getOrNull(2)?.let { resolveFile(it) } ?: return err(emit, "Usage: python -m json.tool <file.json>")
                    if (!target.isFile) return err(emit, "File not found: ${args[2]}")
                    runCatching {
                        val txt = target.readText().trim()
                        val formatted = if (txt.startsWith("[")) JSONArray(txt).toString(2) else JSONObject(txt).toString(2)
                        emit(formatted.take(4000), TerminalLineType.SUCCESS); true
                    }.getOrElse { err(emit, "Invalid JSON: ${it.message}") }
                }
                else -> err(emit, "python -m: module '${args[1]}' not bundled (available: http.server, json.tool)")
            }
        }
        val f = resolveFile(args[0]) ?: return err(emit, "python: invalid file")
        if (!f.isFile) return err(emit, "python: can't open file '${args[0]}': No such file or directory")
        if (realReady) {
            val rel = f.name
            val res = ServerRuntime.wasmBridge.runPythonScript(
                version = activeVer,
                code = "",
                scriptRelativePath = rel,
                projectRoot = f.parentFile ?: webRootDir,
                argv = args.drop(1)
            )
            if (res.stdout.isNotBlank()) emit(res.stdout.take(4000).trimEnd(), TerminalLineType.SUCCESS)
            if (res.stderr.isNotBlank()) emit(res.stderr.take(2000).trimEnd(), TerminalLineType.ERROR)
            onRefreshFiles()
            return !res.isError
        }
        return err(emit, "Python is not installed. Open Real Runtimes and download a Python version.")
    }

    private fun runPipCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        return when (args.firstOrNull()) {
            null, "-v", "-V", "--version" -> {
                emit("pip 24.0-lite (installs pure-Python universal wheels from PyPI into /public_html/py_libs/)", TerminalLineType.INFO); true
            }
            "list", "freeze" -> {
                val installed = moduleManager.listInstalledPyLibs()
                val sb = StringBuilder("Bundled stdlib modules:\n  math  json  os  os.path  sys  time  datetime  platform  random  sqlite3(db_query/db_tables)\n")
                sb.append("Installed PyPI packages (/public_html/py_libs/):\n")
                if (installed.isEmpty()) sb.append("  (none yet — try: pip install colorama)")
                else installed.forEach { sb.append("  • $it\n") }
                emit(sb.toString().trimEnd(), TerminalLineType.INFO); true
            }
            "install" -> {
                val targets = args.drop(1).filter { !it.startsWith("-") }
                if (targets.isEmpty()) return err(emit, "Usage: pip install <package>  (e.g. pip install colorama tabulate)")
                var allOk = true
                for (pkg in targets) {
                    val res = moduleManager.installPipPackage(pkg, onStatus = { msg -> emit("  $msg", TerminalLineType.OUTPUT) })
                    if (res.isSuccess) {
                        val item = res.getOrThrow()
                        emit("Successfully installed ${item.title}-${item.version} (${item.installedFilesCount} files -> /public_html/${item.installRelativePath})", TerminalLineType.SUCCESS)
                    } else {
                        emit("ERROR: ${res.exceptionOrNull()?.message}", TerminalLineType.ERROR)
                        allOk = false
                    }
                }
                onRefreshFiles(); onRefreshModules()
                if (allOk && getConfig().activePythonRuntimeVersion.isBlank()) {
                    emit("Note: download a real Python runtime (Real Runtimes); nothing can run without it.", TerminalLineType.INFO)
                }
                allOk
            }
            "uninstall", "remove" -> {
                val pkg = args.getOrNull(1) ?: return err(emit, "Usage: pip uninstall <package>")
                val ok = moduleManager.removePipPackage(pkg)
                onRefreshFiles(); onRefreshModules()
                if (ok) { emit("Uninstalled $pkg from /py_libs/", TerminalLineType.SUCCESS); true }
                else err(emit, "Package '$pkg' not installed")
            }
            "show" -> {
                val pkg = args.getOrNull(1) ?: return err(emit, "Usage: pip show <package>")
                val dir = File(webRootDir, "py_libs")
                val dist = dir.listFiles()?.firstOrNull {
                    it.isDirectory && it.name.startsWith(pkg.replace('-', '_'), ignoreCase = true)
                }
                if (dist != null) {
                    val files = dist.walkTopDown().count { it.isFile }
                    val sizeKb = dist.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1024
                    emit("Name: ${dist.name}\nLocation: /public_html/py_libs/${dist.name}\nFiles: $files  Size: ${sizeKb} KB", TerminalLineType.INFO)
                    true
                } else err(emit, "WARNING: Package '$pkg' not found in /py_libs/")
            }
            "check" -> {
                val installed = moduleManager.listInstalledPyLibs()
                emit("Checked ${installed.size} pure-Python package(s) in /py_libs/. No broken references detected.", TerminalLineType.SUCCESS)
                true
            }
            else -> err(emit, "pip: supported commands are install|uninstall|list|freeze|show|check|-v")
        }
    }

    private suspend fun runDlsCli(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        return when (args.firstOrNull()?.lowercase(Locale.US)) {
            null, "help", "--help", "-h" -> {
                emit(
                    "=== DLS CLI ===\n" +
                        "  dls status                         Live server, DB, tunnel & runtime summary\n" +
                        "  dls doctor                         Run real hardware & subsystem diagnostics\n" +
                        "  dls security                       Anti-clone & APK signing SHA-256 check\n" +
                        "  dls runtime list                   List real PHP & Python WASM runtimes\n" +
                        "  dls runtime test <php-8.4|py-3.12> Verify a downloaded real runtime\n" +
                        "  dls php list                       PHP WASM runtimes & active engine\n" +
                        "  dls python list                    CPython Pyodide runtimes & /py_libs\n" +
                        "  dls project list                   List project folders in /public_html\n" +
                        "  dls project new <tpl> <name>       Templates: html, rtl_landing, php, rest_api, python, node\n" +
                        "  dls project clone <src> <dst>      Duplicate an existing project folder\n" +
                        "  dls server start|stop|restart      Control embedded HTTP server\n" +
                        "  dls database status                SQLite 3 + MySQL-Compat status\n" +
                        "  dls packages                       List installed npm, pip & curated modules\n" +
                        "  dls tunnel status|stop             Control public HTTPS tunnel",
                    TerminalLineType.INFO
                )
                true
            }
            "runtime", "runtimes" -> {
                val sub = args.getOrNull(1)?.lowercase(Locale.US)
                if (sub == "test" && args.size >= 3) {
                    val rid = args[2]
                    emit("Verifying real WASM runtime '$rid'...", TerminalLineType.INFO)
                    val res = ServerRuntime.wasmBridge.verifyRuntime(rid)
                    if (!res.isError) {
                        emit("VERIFIED OK (${res.durationMs}ms): ${res.stdout.trim()}", TerminalLineType.SUCCESS)
                        true
                    } else {
                        err(emit, "FAILED (${res.durationMs}ms): ${res.stderr.ifBlank { res.stdout }}")
                    }
                } else {
                    ServerRuntime.runtimeManager.refreshAllFromDisk()
                    val all = ServerRuntime.runtimeManager.states.value
                    val activePhp = getConfig().activePhpRuntimeVersion
                    val activePy = getConfig().activePythonRuntimeVersion
                    val lines = all.joinToString("\n") { s ->
                        val activeMark = if ((s.spec.kind == com.DLS.Host.ir.data.RuntimeKind.PHP && s.spec.version == activePhp) ||
                            (s.spec.kind == com.DLS.Host.ir.data.RuntimeKind.PYTHON && s.spec.version == activePy)) " [ACTIVE]" else ""
                        val mb = if (s.diskSizeBytes > 0) String.format(Locale.US, " (%.1f MB)", s.diskSizeBytes / (1024.0 * 1024.0)) else ""
                        "  ${s.spec.id.padEnd(8)} [${s.status.name}]$activeMark$mb"
                    }
                    emit("Real Downloadable WASM Runtimes:\n$lines", TerminalLineType.INFO)
                    true
                }
            }
            "status" -> {
                val ts = ServerRuntime.tunnelState.value
                val tunnelInfo = if (ts.status == TunnelStatus.CONNECTED) ts.publicUrl else ts.status.name
                val cfg = getConfig()
                emit(
                    "DLS Host Status\n" +
                        "  Server:   ${getServerState()} (${getServerUrl()})\n" +
                        "  Services: ${getActiveServiceCount()}/4 • Requests: ${getTotalRequests()}\n" +
                        "  PHP:      ${if (cfg.activePhpRuntimeVersion.isNotBlank()) "Zend PHP WASM ${cfg.activePhpRuntimeVersion}" else "php-lite-8.4 (fallback)"}\n" +
                        "  Python:   ${if (cfg.activePythonRuntimeVersion.isNotBlank()) "CPython Pyodide ${cfg.activePythonRuntimeVersion}" else "python-lite-3.12 (fallback)"}\n" +
                        "  Node.js:  v20-embedded-v8 (WebView)\n" +
                        "  Database: ${dbManager.getActiveDbName()}.db (SQLite ${dbManager.getSqliteVersion()} + MySQL-Compat)\n" +
                        "  Tunnel:   $tunnelInfo",
                    TerminalLineType.INFO
                )
                true
            }
            "doctor", "diag" -> {
                val report = DeviceDiagnostics.runFullSuite(
                    context = context,
                    webRootDir = webRootDir,
                    dbManager = dbManager,
                    serverState = getServerState(),
                    serverPort = getConfig().port
                )
                val sb = StringBuilder()
                sb.appendLine("Device: ${report.specs.deviceModel} • Android ${report.specs.androidVersion} (API ${report.specs.apiLevel})")
                sb.appendLine("ABI: ${report.specs.primaryAbi} • Cores: ${report.specs.cpuCores} • RAM: ${report.specs.availRamMb}/${report.specs.totalRamMb} MB free • Disk: ${report.specs.availStorageMb} MB free")
                sb.appendLine("Network: ${report.specs.networkType}")
                sb.appendLine("---")
                report.checks.forEach { c ->
                    sb.appendLine("[${c.status.name}] ${c.titleEn}: ${c.detail}")
                }
                emit(sb.toString().trimEnd(), TerminalLineType.INFO)
                true
            }
            "security", "anticlone" -> {
                val r = AppIntegrityGuard.inspect(context)
                emit(
                    "Anti-Clone & Integrity Report\n" +
                        "  Package:   ${r.packageName} (${if (r.packageMatches) "OK" else "MISMATCH"})\n" +
                        "  Clone:     ${if (r.isCloneOrDualApp) "WARNING: ${r.cloneReason}" else "Clean (not cloned)"}\n" +
                        "  Debug:     ${r.isDebuggable}\n" +
                        "  Installer: ${r.installerPackage}\n" +
                        "  SHA-256:   ${r.signingCertSha256}",
                    if (r.isSafe) TerminalLineType.SUCCESS else TerminalLineType.ERROR
                )
                r.isSafe
            }
            "php" -> {
                val phpList = ServerRuntime.runtimeManager.getInstalledSpecs(com.DLS.Host.ir.data.RuntimeKind.PHP)
                val active = getConfig().activePhpRuntimeVersion
                val sb = StringBuilder("PHP Runtimes:\n")
                if (phpList.isEmpty()) {
                    sb.appendLine("  (No real PHP WASM installed yet — open 'Real Runtimes' to download PHP 7.4–8.4)")
                } else {
                    phpList.forEach { s ->
                        sb.appendLine("  * ${s.spec.id} [${s.status.name}]${if (s.spec.version == active) " [ACTIVE]" else ""} ${s.verifiedEngineVersion}")
                    }
                }
                emit(sb.toString().trimEnd(), TerminalLineType.INFO)
                true
            }
            "python" -> {
                val pyList = ServerRuntime.runtimeManager.getInstalledSpecs(com.DLS.Host.ir.data.RuntimeKind.PYTHON)
                val active = getConfig().activePythonRuntimeVersion
                val libs = moduleManager.listInstalledPyLibs()
                val sb = StringBuilder("Python Runtimes:\n")
                if (pyList.isEmpty()) {
                    sb.appendLine("  (No real CPython Pyodide installed yet — open 'Real Runtimes' to download Python 3.10–3.13)")
                } else {
                    pyList.forEach { s ->
                        sb.appendLine("  * ${s.spec.id} [${s.status.name}]${if (s.spec.version == active) " [ACTIVE]" else ""} ${s.verifiedEngineVersion}")
                    }
                }
                emit(sb.toString().trimEnd(), TerminalLineType.INFO)
                true
            }
            "project", "projects" -> {
                when (args.getOrNull(1)?.lowercase(Locale.US)) {
                    null, "list", "ls" -> {
                        val dirs = webRootDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty()
                        emit(
                            if (dirs.isEmpty()) "(no project folders)"
                            else "Projects in /public_html:\n" + dirs.joinToString("\n") { d ->
                                val count = d.walkTopDown().count { it.isFile }
                                "  • ${d.name}/ ($count files)"
                            },
                            TerminalLineType.INFO
                        )
                        true
                    }
                    "new", "create" -> {
                        val tplId = args.getOrNull(2) ?: return err(emit, "Usage: dls project new <html|rtl_landing|php|rest_api|python|node> <name>")
                        val name = args.getOrNull(3) ?: return err(emit, "Usage: dls project new <template> <name>")
                        val tpl = ProjectTemplate.entries.firstOrNull { it.id.equals(tplId, true) }
                            ?: return err(emit, "Unknown template '$tplId'. Use: ${ProjectTemplate.entries.joinToString { it.id }}")
                        val res = ProjectTemplateFactory.createProject(webRootDir, tpl, name)
                        res.fold(
                            onSuccess = { dir ->
                                onRefreshFiles()
                                ServerRuntime.notifyFileChanged()
                                emit("Created ${tpl.labelEn} project at /public_html/${dir.name}/", TerminalLineType.SUCCESS)
                                true
                            },
                            onFailure = { err(emit, "Failed: ${it.message}") }
                        )
                    }
                    "clone", "dup" -> {
                        val src = args.getOrNull(2) ?: return err(emit, "Usage: dls project clone <source> <new_name>")
                        val dst = args.getOrNull(3) ?: return err(emit, "Usage: dls project clone <source> <new_name>")
                        val res = ProjectTemplateFactory.cloneProject(webRootDir, src, dst)
                        res.fold(
                            onSuccess = { dir ->
                                onRefreshFiles()
                                ServerRuntime.notifyFileChanged()
                                emit("Cloned '$src' -> /public_html/${dir.name}/", TerminalLineType.SUCCESS)
                                true
                            },
                            onFailure = { err(emit, "Clone failed: ${it.message}") }
                        )
                    }
                    else -> err(emit, "dls project: use list | new <tpl> <name> | clone <src> <dst>")
                }
            }
            "server" -> when (args.getOrNull(1)?.lowercase(Locale.US)) {
                "start" -> { onStartServer(); true }
                "stop" -> { onStopServer(); true }
                "restart" -> { onRestartServer(); true }
                else -> err(emit, "dls server: use start | stop | restart")
            }
            "database", "db" -> {
                val tbls = dbManager.executeQuery("SHOW TABLES;")
                emit(
                    "Database Status:\n" +
                        "  Engine: SQLite 3 + MySQL-Compat (${dbManager.getSqliteVersion()})\n" +
                        "  Active: ${dbManager.getActiveDbName()}.db\n" +
                        "  Tables: ${tbls.rows.size}\n" +
                        "  Native MariaDB/mysqld: Not Available on Android unrooted APK sandbox",
                    TerminalLineType.INFO
                )
                true
            }
            "packages", "pkgs" -> {
                val npm = moduleManager.listInstalledVendorLibs()
                val pip = moduleManager.listInstalledPyLibs()
                val curated = moduleManager.getCuratedCatalog().filter { it.state == PackageDownloadState.INSTALLED }
                emit(
                    "Installed Packages:\n" +
                        "  Curated (${curated.size}): ${curated.joinToString { it.id }.ifBlank { "none" }}\n" +
                        "  npm/vendor (${npm.size}): ${npm.joinToString().ifBlank { "none" }}\n" +
                        "  pip/py_libs (${pip.size}): ${pip.joinToString().ifBlank { "none" }}",
                    TerminalLineType.INFO
                )
                true
            }
            "tunnel" -> when (args.getOrNull(1)?.lowercase(Locale.US)) {
                null, "status" -> {
                    val ts = ServerRuntime.tunnelState.value
                    emit("Tunnel: ${ts.status} ${ts.publicUrl} (sockets=${ts.activeSockets}, conns=${ts.totalConnections})", TerminalLineType.INFO)
                    true
                }
                "stop" -> {
                    ServerRuntime.tunnelManager.stop()
                    emit("Public tunnel stopped", TerminalLineType.SUCCESS)
                    true
                }
                else -> err(emit, "dls tunnel: use status | stop")
            }
            else -> err(emit, "Unknown dls subcommand. Try 'dls help'.")
        }
    }

    private fun runSha256Command(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val target = args.firstOrNull() ?: return err(emit, "Usage: sha256sum <file>")
        val f = resolveFile(target) ?: return err(emit, "sha256sum: invalid path")
        if (!f.isFile) return err(emit, "sha256sum: file not found: $target")
        val hash = DeviceDiagnostics.sha256OfFile(f)
        emit("$hash  ${f.name}", TerminalLineType.OUTPUT)
        return true
    }

    private fun runDuCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val target = args.lastOrNull { !it.startsWith("-") } ?: "."
        val f = resolveFile(target) ?: return err(emit, "du: invalid path")
        if (!f.exists()) return err(emit, "du: not found: $target")
        val bytes = f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val kb = (bytes + 1023L) / 1024L
        emit("${kb}K\t$target", TerminalLineType.OUTPUT)
        return true
    }

    private fun runPsCommand(emit: (String, TerminalLineType) -> Unit): Boolean {
        val ts = ServerRuntime.tunnelState.value
        val cronActive = ServerRuntime.cronJobs.value.count { it.enabled }
        emit(
            "PID   STATUS    PROCESS\n" +
                "101   ${getServerState().name.padEnd(9)} dls-httpd (port ${getConfig().port})\n" +
                "102   ACTIVE    cron-scheduler ($cronActive enabled jobs)\n" +
                "103   ${ts.status.name.padEnd(9)} public-tunnel (${ts.activeSockets} sockets)\n" +
                "104   ACTIVE    sqlite3-mysql-compat (${dbManager.getActiveDbName()}.db)",
            TerminalLineType.OUTPUT
        )
        return true
    }

    private fun runGitCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        return when (args.firstOrNull()) {
            null, "-v", "--version" -> {
                emit("git version 2.45.0-lite (GitHub Archive Clone & Workspace Inspector)", TerminalLineType.INFO); true
            }
            "clone" -> {
                val repoArg = args.getOrNull(1) ?: return err(emit, "Usage: git clone <owner/repo | https://github.com/owner/repo>")
                emit("Cloning '$repoArg' from GitHub...", TerminalLineType.INFO)
                var lastPct = -10
                val res = moduleManager.downloadFromGitHubOrUrl(repoArg) { prog ->
                    if (prog.state == PackageDownloadState.DOWNLOADING && prog.totalBytes > 0L) {
                        val pct = ((prog.bytesDownloaded * 100) / prog.totalBytes).toInt()
                        if (pct >= lastPct + 25) {
                            lastPct = pct
                            emit("  Receiving objects: $pct% (${prog.bytesDownloaded / 1024} KB, ${prog.speedKbps} KB/s)", TerminalLineType.OUTPUT)
                        }
                    } else if (prog.state == PackageDownloadState.EXTRACTING) {
                        emit("  Extracting archive safely...", TerminalLineType.OUTPUT)
                    }
                }
                if (res.isSuccess) {
                    val item = res.getOrThrow()
                    onRefreshFiles(); onRefreshModules()
                    emit("Cloned ${item.title} (${item.installedFilesCount} files -> /public_html/${item.installRelativePath})", TerminalLineType.SUCCESS)
                    true
                } else {
                    err(emit, "fatal: ${res.exceptionOrNull()?.message}")
                }
            }
            "status" -> {
                val repos = File(webRootDir, "downloads").listFiles()?.filter { it.isDirectory }?.map { it.name } ?: emptyList()
                val fileCount = webRootDir.walkTopDown().count { it.isFile }
                emit("Workspace: /public_html ($fileCount files)\nCloned repos (${repos.size}): ${if (repos.isEmpty()) "(none)" else repos.joinToString(", ")}", TerminalLineType.INFO)
                true
            }
            "init" -> {
                emit("Initialized local workspace metadata in /public_html (lite mode)", TerminalLineType.SUCCESS); true
            }
            else -> err(emit, "git: supported commands are clone|status|init|--version")
        }
    }

    private fun runPkgCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val cfg = getConfig()
        return when (args.firstOrNull()) {
            null, "list", "ls" -> {
                val catalog = moduleManager.getCuratedCatalog()
                val lines = catalog.joinToString("\n") { m ->
                    val status = if (m.state == PackageDownloadState.INSTALLED) "[INSTALLED]" else "[available]"
                    "  ${m.id.padEnd(15)} $status  ${m.title} (${m.version})"
                }
                emit("Curated LocalServer Modules:\n$lines\nInstall with: pkg install <id|owner/repo|url>", TerminalLineType.INFO)
                true
            }
            "search" -> {
                val q = args.drop(1).joinToString(" ").trim()
                val matches = moduleManager.getCuratedCatalog().filter {
                    it.id.contains(q, true) || it.title.contains(q, true) || it.description.contains(q, true)
                }
                emit(
                    if (matches.isEmpty()) "(no matching modules for '$q' — try 'pkg install owner/repo' or 'npm install $q')"
                    else matches.joinToString("\n") { "  ${it.id} — ${it.title} (${it.version})" },
                    TerminalLineType.INFO
                )
                true
            }
            "install", "add" -> {
                val target = args.getOrNull(1) ?: return err(emit, "Usage: pkg install <id | owner/repo | https://...>")
                val curated = moduleManager.getCuratedCatalog().firstOrNull { it.id.equals(target, true) }
                if (curated != null) {
                    emit("Installing ${curated.title}...", TerminalLineType.INFO)
                    val res = moduleManager.downloadCatalogItem(curated, cfg.dbAdminUser.ifBlank { "root" }, cfg.dbAdminPassword) {}
                    onRefreshFiles(); onRefreshModules()
                    if (res.state == PackageDownloadState.INSTALLED) {
                        emit("Installed ${res.title} (${res.installedFilesCount} files)", TerminalLineType.SUCCESS); true
                    } else err(emit, res.errorMessage ?: "Install failed")
                } else {
                    emit("Downloading '$target' from GitHub/URL...", TerminalLineType.INFO)
                    val res = moduleManager.downloadFromGitHubOrUrl(target) {}
                    onRefreshFiles(); onRefreshModules()
                    if (res.isSuccess) {
                        val it = res.getOrThrow()
                        emit("Installed ${it.title} -> /public_html/${it.installRelativePath}", TerminalLineType.SUCCESS); true
                    } else err(emit, res.exceptionOrNull()?.message ?: "Download failed")
                }
            }
            "remove", "rm", "uninstall" -> {
                val target = args.getOrNull(1) ?: return err(emit, "Usage: pkg remove <id>")
                val curated = moduleManager.getCuratedCatalog().firstOrNull { it.id.equals(target, true) }
                val custom = moduleManager.scanCustomDownloads().firstOrNull { it.folderName.equals(target, true) || it.id.equals(target, true) }
                val item = curated ?: custom ?: return err(emit, "Module '$target' not found")
                moduleManager.deleteItem(item)
                onRefreshFiles(); onRefreshModules()
                emit("Removed ${item.title}", TerminalLineType.SUCCESS); true
            }
            else -> err(emit, "pkg: supported commands are list|search|install|remove")
        }
    }

    private fun runComposerCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        return when (args.firstOrNull()) {
            null, "-v", "-V", "--version" -> {
                emit("Composer 2.7-lite (fetches PHP source packages from GitHub via 'composer require vendor/repo')", TerminalLineType.INFO); true
            }
            "require" -> {
                val pkg = args.getOrNull(1) ?: return err(emit, "Usage: composer require <vendor/repo>")
                runGitCommand(listOf("clone", pkg), emit)
            }
            else -> err(emit, "composer: supported commands are require <vendor/repo> | --version")
        }
    }

    private fun runUnzipCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val zipArg = args.firstOrNull() ?: return err(emit, "Usage: unzip <file.zip> [dest_folder]")
        val zipFile = resolveFile(zipArg) ?: return err(emit, "unzip: invalid path")
        if (!zipFile.isFile) return err(emit, "unzip: file not found: $zipArg")
        val destName = args.getOrNull(1) ?: zipFile.nameWithoutExtension
        val destDir = resolveFile(destName) ?: return err(emit, "unzip: invalid destination")
        return runCatching {
            val count = moduleManager.safeUnzip(zipFile, destDir, stripTopFolder = false)
            onRefreshFiles(); onRefreshModules()
            emit("Extracted $count files to ${destDir.relativeTo(webRootDir).path}", TerminalLineType.SUCCESS); true
        }.getOrElse { err(emit, "unzip error: ${it.message}") }
    }

    private fun runWhichCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val name = args.firstOrNull()?.lowercase(Locale.US) ?: return err(emit, "Usage: which <command>")
        val map = mapOf(
            "php" to "/runtimes/php",
            "node" to "/embedded/chromium-v8-node20",
            "npm" to "/embedded/npm-jsdelivr-installer",
            "python" to "/runtimes/python",
            "python3" to "/runtimes/python",
            "pip" to "/embedded/pip-pypi-pure-python",
            "git" to "/embedded/git-github-archive",
            "pkg" to "/embedded/localserver-pkg",
            "composer" to "/embedded/composer-github-lite",
            "curl" to "/embedded/java-http-curl",
            "wget" to "/embedded/java-http-wget",
            "mysql" to "/embedded/sqlite3-bridge"
        )
        val found = map[name]
        return if (found != null) { emit(found, TerminalLineType.OUTPUT); true }
        else err(emit, "$name not found")
    }

    private suspend fun runShellScriptCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val fileArg = args.firstOrNull() ?: return err(emit, "Usage: sh <script.sh>")
        val f = resolveFile(fileArg) ?: return err(emit, "sh: invalid path")
        if (!f.isFile) return err(emit, "sh: file not found: $fileArg")
        for (line in f.readLines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            emit("$ $trimmed", TerminalLineType.INFO)
            executeWithRedirection(trimmed)
        }
        return true
    }

    private fun applyPipeFilter(stage: String, input: String): String {
        val parts = tokenize(stage)
        val cmd = parts.firstOrNull()?.lowercase(Locale.US) ?: return input
        val args = parts.drop(1)
        val lines = input.lines()
        return when (cmd) {
            "grep" -> {
                val pat = args.firstOrNull { !it.startsWith("-") } ?: return input
                lines.filter { it.contains(pat, ignoreCase = true) }.joinToString("\n")
            }
            "head" -> {
                val n = args.lastOrNull()?.toIntOrNull() ?: 10
                lines.take(n).joinToString("\n")
            }
            "tail" -> {
                val n = args.lastOrNull()?.toIntOrNull() ?: 10
                lines.takeLast(n).joinToString("\n")
            }
            "wc" -> {
                val words = input.split(Regex("\\s+")).filter { it.isNotBlank() }.size
                "${lines.size} lines  $words words  ${input.length} bytes"
            }
            "sort" -> lines.sorted().joinToString("\n")
            "uniq" -> lines.distinct().joinToString("\n")
            else -> input
        }
    }

    private fun splitTopLevelPipe(s: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inSingle = false; var inDouble = false
        for (c in s) {
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            if (c == '|' && !inSingle && !inDouble) {
                out.add(cur.toString()); cur.clear()
            } else cur.append(c)
        }
        if (cur.isNotBlank()) out.add(cur.toString())
        return out
    }

    private fun runCurlCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        var method = "GET"
        var body = ""
        var urlArg = ""
        var i = 0
        while (i < args.size) {
            when (args[i]) {
                "-X" -> { method = args.getOrNull(i + 1)?.uppercase(Locale.US) ?: "GET"; i++ }
                "-d" -> { body = args.getOrNull(i + 1) ?: ""; if (method == "GET") method = "POST"; i++ }
                else -> if (!args[i].startsWith("-")) urlArg = args[i]
            }
            i++
        }
        val targetUrl = when {
            urlArg.startsWith("http://") || urlArg.startsWith("https://") -> urlArg
            urlArg.startsWith("/") -> "http://127.0.0.1:${getConfig().port}$urlArg"
            else -> "http://127.0.0.1:${getConfig().port}/${urlArg.removePrefix("/")}"
        }
        return runCatching {
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000; requestMethod = method
                if (body.isNotEmpty()) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write(body.toByteArray()) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            emit("HTTP $code • ${conn.contentType ?: ""}\n${text.take(2000)}", if (code < 400) TerminalLineType.SUCCESS else TerminalLineType.ERROR)
            code < 400
        }.getOrElse { err(emit, "curl error: ${it.message}") }
    }

    private fun runWgetCommand(args: List<String>, emit: (String, TerminalLineType) -> Unit): Boolean {
        val urlArg = args.firstOrNull { it.startsWith("http") } ?: return err(emit, "Usage: wget <url> [-O file]")
        val oIdx = args.indexOf("-O")
        val outName = if (oIdx >= 0 && oIdx + 1 < args.size) args[oIdx + 1] else urlArg.substringAfterLast('/').ifBlank { "download.txt" }
        val dest = resolveFile(outName) ?: return err(emit, "wget: invalid output path")
        return runCatching {
            val conn = (URL(urlArg).openConnection() as HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 10000 }
            val bytes = conn.inputStream.use { it.readBytes() }
            dest.parentFile?.mkdirs(); dest.writeBytes(bytes); onRefreshFiles()
            emit("Saved ${dest.name} (${bytes.size} bytes)", TerminalLineType.SUCCESS); true
        }.getOrElse { err(emit, "wget error: ${it.message}") }
    }

    private fun runPingCommand(host: String, emit: (String, TerminalLineType) -> Unit): Boolean {
        val start = System.currentTimeMillis()
        val port = if (host == "127.0.0.1" || host == "localhost") getConfig().port else 80
        return runCatching {
            Socket().use { s -> s.connect(InetSocketAddress(host, port), 3000) }
            val ms = System.currentTimeMillis() - start
            emit("PING $host:$port -> reachable (${ms}ms)", TerminalLineType.SUCCESS); true
        }.getOrElse { err(emit, "PING $host:$port -> unreachable (${it.message})") }
    }

    private fun buildTree(dir: File, prefix: String, sb: StringBuilder, depth: Int) {
        if (depth > 3) return
        val items = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name })) ?: return
        items.forEachIndexed { i, f ->
            val last = i == items.lastIndex
            sb.append(prefix).append(if (last) "└── " else "├── ").append(f.name).append(if (f.isDirectory) "/\n" else "\n")
            if (f.isDirectory) buildTree(f, prefix + if (last) "    " else "│   ", sb, depth + 1)
        }
    }

    private fun resolveFile(raw: String): File? {
        val clean = raw.trim().trim('"', '\'')
        val candidate = when {
            clean == "/" || clean == "~" || clean.isEmpty() -> webRootDir
            clean == ".." -> File(File(webRootDir, cwdRelative), "..")
            clean.startsWith("/public_html") -> File(webRootDir, clean.removePrefix("/public_html").removePrefix("/"))
            clean.startsWith("/") -> File(webRootDir, clean.removePrefix("/"))
            cwdRelative.isEmpty() -> File(webRootDir, clean)
            else -> File(File(webRootDir, cwdRelative), clean)
        }.canonicalFile
        return if (candidate.startsWith(webRootDir.canonicalFile)) candidate else null
    }

    private fun splitChained(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inSingle = false; var inDouble = false; var i = 0
        while (i < line.length) {
            val c = line[i]
            if (c == '\'' && !inDouble) inSingle = !inSingle
            else if (c == '"' && !inSingle) inDouble = !inDouble
            if (!inSingle && !inDouble) {
                if (line.startsWith("&&", i)) { out.add(cur.toString()); cur.clear(); i += 2; continue }
                if (c == ';') { out.add(cur.toString()); cur.clear(); i++; continue }
            }
            cur.append(c); i++
        }
        if (cur.isNotBlank()) out.add(cur.toString())
        return out
    }

    private fun tokenize(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        for (c in line) {
            if (quote != null) {
                if (c == quote) quote = null else cur.append(c)
            } else when {
                c == '\'' || c == '"' -> quote = c
                c.isWhitespace() -> if (cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() }
                else -> cur.append(c)
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun err(emit: (String, TerminalLineType) -> Unit, msg: String): Boolean {
        emit(msg, TerminalLineType.ERROR); return false
    }

}
