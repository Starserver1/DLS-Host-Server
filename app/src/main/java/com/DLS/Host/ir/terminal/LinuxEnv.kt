package com.DLS.Host.ir.terminal

import android.content.Context
import java.io.File
import java.net.URL
import org.json.JSONObject
import java.util.zip.ZipInputStream

/**
 * ترموکس واقعی (بوت‌استرپ رسمی termux-packages) زیر proot.
 * بسته‌ها از مخزن رسمی ترموکس با apt نصب می‌شوند؛ هیچ کدی از ترموکس در این پروژه کپی نشده،
 * فقط در زمان اجرا از سرور خودشان دانلود می‌شود (مثل خود برنامه ترموکس).
 */
object LinuxEnv {
    // آخرین نسخه بوت‌استرپ همیشه خودکار از گیت‌هاب ترموکس پیدا می‌شود؛ چیزی برای به‌روز کردن
    // دستی نیست. گیت‌هاب برای این فایل checksum جداگانه منتشر نمی‌کند، پس درستی فایل را فقط
    // از طریق HTTPS همان سرور گیت‌هاب تضمین می‌کنیم (مثل خود apt که به مخزن HTTPS اعتماد می‌کند).
    private fun findLatestAssetUrl(): String {
        val connection = URL("https://api.github.com/repos/termux/termux-packages/releases/latest").openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        val code = connection.responseCode
        check(code == 200) {
            if (code == 403) "محدودیت درخواست API گیت‌هاب؛ چند دقیقه دیگر دوباره امتحان کنید"
            else "خطای گیت‌هاب: $code"
        }
        val body = connection.inputStream.bufferedReader().readText()
        val assets = JSONObject(body).getJSONArray("assets")
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.getString("name") == "bootstrap-aarch64.zip") {
                return asset.getString("browser_download_url")
            }
        }
        error("bootstrap-aarch64.zip در آخرین نسخه ترموکس پیدا نشد")
    }

    // مسیر ثابتی که همه بسته‌های ترموکس در باینری‌هایشان به آن اشاره می‌کنند؛ عوض‌کردنی نیست.
    private const val TERMUX_PREFIX = "/data/data/com.termux/files"

    fun rootfs(context: Context) = File(context.filesDir, "termux_root")
    private fun usr(context: Context) = File(rootfs(context), TERMUX_PREFIX.removePrefix("/") + "/usr")
    fun proot(context: Context) = File(context.applicationInfo.nativeLibraryDir, "libproot.so")

    @Synchronized
    fun install(context: Context, log: (String) -> Unit): Boolean = runCatching {
        val root = rootfs(context)
        if (File(root, ".ready").exists()) return@runCatching true
        check(proot(context).canExecute()) { "libproot.so در این نسخه نیست (فقط arm64)" }
        val archive = File(context.cacheDir, "bootstrap.zip")
        try {
            log("در حال یافتن آخرین نسخه ترموکس...")
            val assetUrl = findLatestAssetUrl()
            log("در حال دریافت: $assetUrl")
            download(assetUrl, archive)
            root.deleteRecursively()
            val target = usr(context).apply { mkdirs() }
            extract(archive, target)
        } finally {
            archive.delete()
        }
        File(usr(context), "etc/resolv.conf").apply { parentFile?.mkdirs() }.writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
        File(usr(context).parentFile, "home").mkdirs()
        File(root, ".ready").createNewFile()
        log("ترموکس نصب شد.")
        true
    }.getOrElse { log("نصب ترموکس ناموفق بود: ${it.message}"); false }

    private fun download(address: String, target: File) {
        val connection = URL(address).openConnection()
        connection.connectTimeout = 15_000
        connection.readTimeout = 60_000
        connection.getInputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
    }

    /**
     * فایل‌های zip بوت‌استرپ ترموکس را می‌گشاید. لینک‌های نمادین یا به‌صورت symlink واقعی داخل
     * zip ذخیره شده‌اند (external attrs) یا در فایل متنی SYMLINKS.txt فهرست شده‌اند؛ هر دو را پشتیبانی می‌کند.
     */
    private fun extract(zipFile: File, target: File) {
        val symlinkLines = StringBuilder()
        ZipInputStream(zipFile.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val outFile = File(target, entry.name)
                when {
                    entry.name == "SYMLINKS.txt" -> symlinkLines.append(zip.readBytes().toString(Charsets.UTF_8))
                    entry.isDirectory -> outFile.mkdirs()
                    else -> {
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { zip.copyTo(it) }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        symlinkLines.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            val parts = line.split("←", "<-")
            if (parts.size == 2) runCatching {
                val link = File(target, parts[1].trim())
                link.parentFile?.mkdirs()
                if (!link.exists()) File(parts[0].trim()).let { dst -> link.toPath().let { java.nio.file.Files.createSymbolicLink(it, java.nio.file.Paths.get(dst.path)) } }
            }
        }
        listOf("bin", "libexec", "lib/apt").forEach { dir ->
            File(target, dir).walkTopDown().filter { it.isFile }.forEach { it.setExecutable(true, false) }
        }
    }

    private val GH_TOOLS = """
        |#!/bin/sh
        |[ -n "${'$'}1" ] || { echo "usage: ghtools user/repo"; exit 1; }
        |list=${'$'}(wget -qO- "https://raw.githubusercontent.com/${'$'}1/HEAD/tools.txt") || { echo "tools.txt not found"; exit 1; }
        |pkgs=${'$'}(printf '%s\\n' "${'$'}list" | tr -d '\\r' | grep -E '^[a-z0-9][a-z0-9+._-]*${'$'}')
        |[ -n "${'$'}pkgs" ] || { echo "tools.txt is empty"; exit 1; }
        |echo "Installing:" ${'$'}pkgs
        |exec apt install -y ${'$'}pkgs
        |""".trimMargin()

    /** ابزارهایی که فقط داخل ترموکس وجود دارند؛ از شل اندروید با نام خودشان صدا زده می‌شوند. */
    private val TERMUX_TOOLS = listOf(
        "cmatrix", "htop", "nano", "tmux", "vim", "git",
        "ssh", "ssh-keygen", "ssh-copy-id", "scp", "sftp"
    )

    /** تابع‌های شل: linux (ورود به ترموکس واقعی)، ghtools و cloud. */
    fun shellFunctions(context: Context, site: String): String {
        val root = rootfs(context).absolutePath
        val d = "${'$'}"
        return """
            |linux() {
            |  [ -r '$root/.ready' ] || _dls linux-setup || return 1
            |  [ $d# -eq 0 ] && set -- $TERMUX_PREFIX/usr/bin/bash -l
            |  PROOT_TMP_DIR='${context.cacheDir.absolutePath}' LD_PRELOAD= '${proot(context).absolutePath}' --link2symlink --kill-on-exit \
            |    -r '$root' -b /dev -b /proc -b /sys -b /system -b /apex -b '$site:${TERMUX_PREFIX}/site' -w ${TERMUX_PREFIX}/home \
            |    ${TERMUX_PREFIX}/usr/bin/env -i HOME=${TERMUX_PREFIX}/home TERM="${d}TERM" LANG=C.UTF-8 PREFIX=${TERMUX_PREFIX}/usr \
            |    PATH=${TERMUX_PREFIX}/usr/bin:${TERMUX_PREFIX}/usr/bin/applets LD_LIBRARY_PATH=${TERMUX_PREFIX}/usr/lib "$d@"
            |}
            |apt() { linux apt "$d@"; }
            |pkg() { linux apt "$d@"; }
            |${TERMUX_TOOLS.joinToString("\n|") { "$it() { linux $it \"$d@\"; }" }}
            |node() { if [ -x '$root${TERMUX_PREFIX}/usr/bin/node' ]; then linux node "$d@"; else _dls node "$d@"; fi; }
            |npm() { if [ -x '$root${TERMUX_PREFIX}/usr/bin/npm' ]; then linux npm "$d@"; else _dls npm "$d@"; fi; }
            |ghtools() { linux gh-tools "$d@"; }
            |cloud() { _dls cloud "$d@"; }
            |domain() {
            |  [ -n "${d}1" ] || { echo "usage: domain <cloudflare-tunnel-token>"; return 1; }
            |  linux sh -c 'command -v cloudflared >/dev/null || { apt update && apt install -y cloudflared; }' || return 1
            |  linux cloudflared tunnel run --token "${d}1"
            |}
            |linux_remove() { rm -rf '$root' && echo "Linux removed"; }
            |""".trimMargin()
    }

    fun seedExtras(context: Context) {
        val gh = File(usr(context), "bin/gh-tools")
        if (!gh.parentFile!!.exists()) return
        gh.parentFile?.mkdirs()
        gh.writeText(GH_TOOLS)
        gh.setExecutable(true, false)
    }
}
