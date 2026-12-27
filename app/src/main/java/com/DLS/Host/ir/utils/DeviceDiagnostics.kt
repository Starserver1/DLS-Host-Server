package com.DLS.Host.ir.utils

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs
import com.DLS.Host.ir.data.LocalDatabaseManager
import com.DLS.Host.ir.data.PackageDownloadState
import com.DLS.Host.ir.data.PhpMyAdminPackageManager
import com.DLS.Host.ir.data.ServerState
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

enum class DiagnosticStatus(val labelFa: String, val labelEn: String) {
    TESTED_OK("تست موفق", "Tested Successfully"),
    INSTALLED("نصب‌شده", "Installed"),
    PARTIAL("پشتیبانی جزئی", "Partially Supported"),
    FAILED("خطا", "Failed"),
    NOT_AVAILABLE("در این دستگاه قابل اجرا نیست", "Not Available For This Device")
}

data class DeviceSpecs(
    val androidVersion: String,
    val apiLevel: Int,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availRamMb: Long,
    val totalStorageMb: Long,
    val availStorageMb: Long,
    val networkType: String,
    val deviceModel: String
)

data class DiagnosticCheck(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val category: String,
    val status: DiagnosticStatus,
    val detail: String,
    val durationMs: Long = 0L
)

data class FullDiagnosticsReport(
    val specs: DeviceSpecs,
    val integrity: IntegrityReport,
    val checks: List<DiagnosticCheck>,
    val generatedAtMs: Long = System.currentTimeMillis()
)

object DeviceDiagnostics {

    fun collectDeviceSpecs(context: Context, storageDir: File): DeviceSpecs {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val totalRamMb = mi.totalMem / (1024L * 1024L)
        val availRamMb = mi.availMem / (1024L * 1024L)

        val sf = runCatching { StatFs(storageDir.absolutePath) }.getOrNull()
        val totalStorageMb = sf?.let { (it.blockCountLong * it.blockSizeLong) / (1024L * 1024L) } ?: 0L
        val availStorageMb = sf?.let { (it.availableBlocksLong * it.blockSizeLong) / (1024L * 1024L) } ?: 0L

        val networkType = detectNetworkType(context)

        return DeviceSpecs(
            androidVersion = Build.VERSION.RELEASE ?: "?",
            apiLevel = Build.VERSION.SDK_INT,
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            totalRamMb = totalRamMb,
            availRamMb = availRamMb,
            totalStorageMb = totalStorageMb,
            availStorageMb = availStorageMb,
            networkType = networkType,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
        )
    }

    fun runFullSuite(
        context: Context,
        webRootDir: File,
        dbManager: LocalDatabaseManager,
        serverState: ServerState,
        serverPort: Int
    ): FullDiagnosticsReport {
        val specs = collectDeviceSpecs(context, webRootDir)
        val integrity = AppIntegrityGuard.inspect(context)
        val pmaManager = PhpMyAdminPackageManager(context)
        val checks = mutableListOf<DiagnosticCheck>()

        // 1. Storage R/W smoke test
        checks.add(runCheck("storage", "فضای ذخیره‌سازی /public_html", "Web Root Storage R/W", "System") {
            val probe = File(webRootDir, ".dls_diag_probe.tmp")
            val payload = "dls-diag-${System.currentTimeMillis()}"
            probe.writeText(payload, Charsets.UTF_8)
            val readBack = probe.readText(Charsets.UTF_8)
            probe.delete()
            if (readBack == payload) {
                DiagnosticStatus.TESTED_OK to "R/W verified • ${specs.availStorageMb} MB free"
            } else {
                DiagnosticStatus.FAILED to "Readback mismatch"
            }
        })

        // 2. Anti-Clone / App Integrity
        checks.add(
            DiagnosticCheck(
                id = "integrity",
                titleFa = "امنیت ضد کلون و اصالت برنامه",
                titleEn = "Anti-Clone & App Integrity",
                category = "Security",
                status = if (integrity.isSafe) DiagnosticStatus.TESTED_OK else DiagnosticStatus.PARTIAL,
                detail = if (integrity.isSafe) {
                    "Original package • SHA-256: ${integrity.signingCertSha256.take(23)}…"
                } else {
                    integrity.cloneReason ?: "Warning detected"
                }
            )
        )

        // 3. Embedded HTTP Web Server
        checks.add(runCheck("http", "وب‌سرور محلی HTTP", "Embedded HTTP Server", "Web") {
            if (serverState != ServerState.RUNNING) {
                return@runCheck DiagnosticStatus.INSTALLED to "Stopped (start server to run live loopback test)"
            }
            val conn = (URL("http://127.0.0.1:$serverPort/__dls_live_reload").openConnection() as HttpURLConnection).apply {
                connectTimeout = 2500
                readTimeout = 2500
            }
            val code = conn.responseCode
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            if (code == 200 && body.contains("rev")) {
                DiagnosticStatus.TESTED_OK to "Loopback HTTP 200 on 127.0.0.1:$serverPort"
            } else {
                DiagnosticStatus.FAILED to "Unexpected HTTP $code"
            }
        })

        // 6. SQLite 3 + MySQL-Compat database smoke test
        checks.add(runCheck("sqlite_db", "دیتابیس SQLite 3 + MySQL-Compat", "SQLite 3 + MySQL-Compat DB", "Database") {
            val ver = dbManager.executeQuery("SELECT VERSION();")
            val tbl = dbManager.executeQuery("SHOW TABLES;")
            if (!ver.isError && !tbl.isError) {
                DiagnosticStatus.TESTED_OK to "SQLite ${dbManager.getSqliteVersion()} • DB: ${dbManager.getActiveDbName()} • ${tbl.rows.size} tables"
            } else {
                DiagnosticStatus.FAILED to (ver.message.ifBlank { tbl.message })
            }
        })

        // 7. Official phpMyAdmin 5.2.3 archive status
        checks.add(runCheck("pma_src", "سورس رسمی phpMyAdmin 5.2.3", "Official phpMyAdmin 5.2.3 Archive", "Database") {
            val info = pmaManager.checkInstalled()
            val cfgExists = pmaManager.readConfigPhp() != null
            when (info.state) {
                PackageDownloadState.INSTALLED -> {
                    val mb = String.format(Locale.US, "%.1f MB", info.diskSizeBytes / (1024.0 * 1024.0))
                    DiagnosticStatus.INSTALLED to "${info.extractedFilesCount} files ($mb) • config.inc.php=${if (cfgExists) "OK" else "missing"}"
                }
                else -> DiagnosticStatus.PARTIAL to "Local pmahomme console active; GitHub 5.2.3 source not yet downloaded"
            }
        })

        // 8. Public Tunnel reachability
        checks.add(runCheck("tunnel", "تونل عمومی اینترنت (localtunnel.me)", "Public Tunnel Reachability", "Network") {
            Socket().use { s ->
                s.connect(InetSocketAddress("localtunnel.me", 443), 3000)
            }
            DiagnosticStatus.TESTED_OK to "TLS endpoint localtunnel.me:443 reachable"
        })

        // 9. Real downloadable WASM Runtimes status
        val rtManager = com.DLS.Host.ir.server.ServerRuntime.runtimeManager
        rtManager.refreshAllFromDisk()
        val installedPhp = rtManager.getInstalledSpecs(com.DLS.Host.ir.data.RuntimeKind.PHP)
        val installedPy = rtManager.getInstalledSpecs(com.DLS.Host.ir.data.RuntimeKind.PYTHON)
        checks.add(
            DiagnosticCheck(
                id = "wasm_php",
                titleFa = "موتور واقعی PHP (Zend WASM)",
                titleEn = "Real Zend PHP (WebAssembly)",
                category = "Runtime",
                status = when {
                    installedPhp.any { it.status == com.DLS.Host.ir.data.RuntimeStatus.TESTED_OK } -> DiagnosticStatus.TESTED_OK
                    installedPhp.isNotEmpty() -> DiagnosticStatus.INSTALLED
                    else -> DiagnosticStatus.PARTIAL
                },
                detail = if (installedPhp.isNotEmpty()) {
                    installedPhp.joinToString(", ") { "PHP ${it.spec.version} [${it.status.name}]" }
                } else {
                    "Not downloaded yet. Open 'Real Runtimes' to install PHP 7.4–8.4 (Zend WASM)."
                }
            )
        )
        checks.add(
            DiagnosticCheck(
                id = "wasm_python",
                titleFa = "موتور واقعی Python (CPython Pyodide)",
                titleEn = "Real CPython (Pyodide WASM)",
                category = "Runtime",
                status = when {
                    installedPy.any { it.status == com.DLS.Host.ir.data.RuntimeStatus.TESTED_OK } -> DiagnosticStatus.TESTED_OK
                    installedPy.isNotEmpty() -> DiagnosticStatus.INSTALLED
                    else -> DiagnosticStatus.PARTIAL
                },
                detail = if (installedPy.isNotEmpty()) {
                    installedPy.joinToString(", ") { "Python ${it.spec.version} [${it.status.name}]" }
                } else {
                    "Not downloaded yet. Open 'Real Runtimes' to install Python 3.10–3.13 (Pyodide)."
                }
            )
        )

        // 10. Honest capability report for native binaries blocked by Android 10+ / Play DCL
        checks.add(
            DiagnosticCheck(
                id = "native_mariadb",
                titleFa = "سرور بومی MariaDB / mysqld",
                titleEn = "Native MariaDB / mysqld Server",
                category = "Native",
                status = DiagnosticStatus.NOT_AVAILABLE,
                detail = "Android 10+ W^X / SELinux noexec & Play DCL policy prohibit executing downloaded native ELF binaries. Embedded SQLite 3 + MySQL-Compat is used instead."
            )
        )
        checks.add(
            DiagnosticCheck(
                id = "native_php",
                titleFa = "باینری‌های بومی ELF برای PHP",
                titleEn = "Native ELF Zend PHP Binaries",
                category = "Native",
                status = DiagnosticStatus.NOT_AVAILABLE,
                detail = "Replaced by genuine downloadable Zend PHP WebAssembly (php-wasm) inside https://dls-runtime.local/."
            )
        )
        checks.add(
            DiagnosticCheck(
                id = "native_python",
                titleFa = "باینری‌های بومی ELF برای CPython",
                titleEn = "Native ELF CPython Binaries",
                category = "Native",
                status = DiagnosticStatus.NOT_AVAILABLE,
                detail = "Replaced by genuine downloadable CPython WebAssembly (Pyodide) inside https://dls-runtime.local/."
            )
        )
        checks.add(
            DiagnosticCheck(
                id = "native_linux_tools",
                titleFa = "ابزارهای بومی Clang / LLVM / CMake / OpenSSH Server",
                titleEn = "Native Clang / LLVM / CMake / OpenSSH Server",
                category = "Native",
                status = DiagnosticStatus.NOT_AVAILABLE,
                detail = "Not executable inside unrooted standard APK sandbox without Termux-style bundled NDK toolchain."
            )
        )

        return FullDiagnosticsReport(
            specs = specs,
            integrity = integrity,
            checks = checks
        )
    }

    fun sha256OfFile(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(8192)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun runCheck(
        id: String,
        titleFa: String,
        titleEn: String,
        category: String,
        block: () -> Pair<DiagnosticStatus, String>
    ): DiagnosticCheck {
        val start = System.currentTimeMillis()
        val (status, detail) = try {
            block()
        } catch (e: Exception) {
            DiagnosticStatus.FAILED to (e.message ?: e::class.java.simpleName)
        }
        val elapsed = System.currentTimeMillis() - start
        return DiagnosticCheck(
            id = id,
            titleFa = titleFa,
            titleEn = titleEn,
            category = category,
            status = status,
            detail = detail,
            durationMs = elapsed
        )
    }

    private fun detectNetworkType(context: Context): String {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return "Unknown"
            val net = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(net) ?: return "Offline"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Connected"
            }
        }.getOrDefault("Unknown")
    }
}
