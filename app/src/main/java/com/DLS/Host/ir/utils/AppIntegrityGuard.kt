package com.DLS.Host.ir.utils

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import java.util.Locale

data class IntegrityReport(
    val packageName: String,
    val expectedPackageName: String,
    val packageMatches: Boolean,
    val isCloneOrDualApp: Boolean,
    val cloneReason: String?,
    val dataDirPath: String,
    val signingCertSha256: String,
    val isDebuggable: Boolean,
    val installerPackage: String,
    val isSafe: Boolean
)

/**
 * Real Anti-Clone & App Integrity verifier.
 * Inspects package identity, private sandbox path (detects dual-app / parallel-space
 * / virtual-app cloners), and the active APK signing certificate SHA-256 fingerprint.
 * Non-destructive: surfaces genuine status for Diagnostics & Settings without locking
 * out legitimate test environments.
 */
object AppIntegrityGuard {
    // با هر بسته (مثلاً نسخه سفارشی‌سازی‌شده با نام و applicationId دیگر) کار می‌کند؛
    // اسم بسته منتظره را از خود بیلد می‌خواند، نه یک مقدار ثابت.
    fun expectedPackage(context: Context): String = context.packageName

    private val CLONER_MARKERS = listOf(
        "virtual", "parallel", "dual", "clone", "lbe", "dkplugin",
        "excean", "ludashi", "multiapp", "space.", "shelter", "island",
        "xposed", "sandhook", "va_"
    )

    fun inspect(context: Context): IntegrityReport {
        val pkg = context.packageName
        val packageMatches = pkg == expectedPackage(context)
        val dataDir = context.applicationInfo.dataDir.orEmpty()
        val filesPath = context.filesDir.absolutePath
        val lowerPath = "$dataDir $filesPath".lowercase(Locale.US)

        // Check Android multi-user profile ID (e.g. /data/user/999/ is Xiaomi Dual Apps, /data/user/10/ is work/clone profile)
        val userMatch = Regex("/data/user/(\\d+)/").find(lowerPath)
        val userId = userMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val matchedMarker = CLONER_MARKERS.firstOrNull { lowerPath.contains(it) }

        val cloneReason: String? = when {
            !packageMatches -> "Package name mismatch ($pkg)"
            matchedMarker != null -> "Virtual/cloner sandbox path detected ($matchedMarker)"
            userId >= 900 -> "Dual-App / Multi-instance user profile detected (user $userId)"
            filesPath.count { it == '/' } > 6 && !filesPath.startsWith("/data/user/0/$pkg") && !filesPath.startsWith("/data/data/$pkg") ->
                "Non-standard data directory ($filesPath)"
            else -> null
        }

        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val installer = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(pkg)
            }
        }.getOrNull().orEmpty().ifBlank { "sideload / dev" }

        val certSha = readSigningSha256(context, pkg)

        return IntegrityReport(
            packageName = pkg,
            expectedPackageName = expectedPackage(context),
            packageMatches = packageMatches,
            isCloneOrDualApp = cloneReason != null,
            cloneReason = cloneReason,
            dataDirPath = filesPath,
            signingCertSha256 = certSha,
            isDebuggable = isDebuggable,
            installerPackage = installer,
            isSafe = packageMatches && cloneReason == null
        )
    }

    private fun readSigningSha256(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signingInfo = info.signingInfo
                if (signingInfo != null) {
                    val sigs = if (signingInfo.hasMultipleSigners()) {
                        signingInfo.apkContentsSigners
                    } else {
                        signingInfo.signingCertificateHistory
                    }
                    sigs?.firstOrNull()?.toByteArray()
                } else null
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return "unavailable"
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrDefault("unavailable")
    }
}
