package com.example.widget

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import kotlin.concurrent.thread

data class WidgetStatsSnapshot(
    val ramUsedMb: Long,
    val ramTotalMb: Long,
    val storageUsedGb: Double,
    val storageTotalGb: Double,
    val tempC: Double?,
    val batteryPct: Int,
    val charging: Boolean
)

/**
 * آمار ویجت: رم، حافظه‌ی گوشی، دما، شارژ، و پینگ‌ها.
 * پینگ‌ها در رشته‌ی جدا و هر ۵ ثانیه سنجیده می‌شوند و نتیجه‌ی آخر نگه داشته می‌شود.
 */
object WidgetStats {
    private const val MB = 1024L * 1024L
    private const val GB = 1024.0 * 1024.0 * 1024.0

    @Volatile private var lanMs: Long? = null
    @Volatile private var netMs: Long? = null
    @Volatile private var lastStartedAt = 0L
    @Volatile private var inFlight = false

    fun lastPings(): Pair<Long?, Long?> = lanMs to netMs

    fun snapshot(context: Context): WidgetStatsSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val ramTotal = (mi.totalMem / MB).coerceAtLeast(1L)
        val ramUsed = ((mi.totalMem - mi.availMem) / MB).coerceAtLeast(0L)

        val st = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val storTotal = st?.let { it.totalBytes / GB } ?: 0.0
        val storUsed = st?.let { (it.totalBytes - it.availableBytes) / GB } ?: 0.0

        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
        val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tenths = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val temp = if (tenths > 0) tenths / 10.0 else null

        return WidgetStatsSnapshot(ramUsed, ramTotal, storUsed, storTotal, temp, pct, charging)
    }

    /** آدرس IPv4 گوشی در شبکه‌ی محلی؛ اگر پیدا نشد null. */
    fun lanIp(): String? {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (iface in ifaces) {
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) return addr.hostAddress
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * پینگ گوشی = زمان اتصال TCP به آدرس محلی سرور.
     * پینگ اینترنت = زمان پاسخ HTTP لینک عمومی (فقط وقتی تونل وصل است).
     */
    fun requestPings(lanIp: String?, lanPort: Int?, publicUrl: String?) {
        val now = System.currentTimeMillis()
        if (inFlight || now - lastStartedAt < 5_000L) return
        lastStartedAt = now
        inFlight = true
        thread(isDaemon = true, name = "widget-ping") {
            try {
                lanMs = if (lanIp != null && lanPort != null) tcpPing(lanIp, lanPort) else null
                netMs = if (publicUrl.isNullOrBlank()) null else httpPing(publicUrl)
            } finally {
                inFlight = false
            }
        }
    }

    private fun tcpPing(host: String, port: Int): Long? {
        return try {
            val t0 = System.nanoTime()
            Socket().use { it.connect(InetSocketAddress(host, port), 1500) }
            (System.nanoTime() - t0) / 1_000_000L
        } catch (_: Exception) {
            null
        }
    }

    private fun httpPing(url: String): Long? {
        return try {
            val t0 = System.nanoTime()
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = "HEAD"
                conn.connectTimeout = 3000
                conn.readTimeout = 3000
                conn.responseCode
            } finally {
                conn.disconnect()
            }
            (System.nanoTime() - t0) / 1_000_000L
        } catch (_: Exception) {
            null
        }
    }
}
