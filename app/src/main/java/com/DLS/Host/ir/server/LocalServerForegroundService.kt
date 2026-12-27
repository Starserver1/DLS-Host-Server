package com.DLS.Host.ir.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.DLS.Host.ir.MainActivity
import com.DLS.Host.ir.R
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.ServerState

/**
 * Android 14+ compliant foreground service (dataSync) that keeps the embedded
 * HTTP server alive in the background even after the user closes the app.
 */
class LocalServerForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServerRuntime.ensureInitialized(applicationContext)
        when (intent?.action) {
            ACTION_STOP -> {
                ServerRuntime.stopServer(applicationContext)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val cfg = ServerRuntime.prefs.loadConfig()
                val port = intent?.getIntExtra(EXTRA_PORT, cfg.port) ?: cfg.port
                val bindLan = intent?.getBooleanExtra(EXTRA_BIND_LAN, cfg.bindLan) ?: cfg.bindLan
                val notif = buildNotification(port, bindLan)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notif,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
                // If process was restarted by Android while sticky, restore socket
                if (ServerRuntime.serverState.value != ServerState.RUNNING && cfg.runInBackground) {
                    Thread {
                        ServerRuntime.startSocketOnly(cfg)
                    }.start()
                }
                return START_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val cfg = runCatching { ServerRuntime.prefs.loadConfig() }.getOrNull()
        if (cfg?.runInBackground != true) {
            ServerRuntime.stopServer(applicationContext)
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "وضعیت سرور لوکال",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "نمایش فعال بودن سرور محلی در پس‌زمینه"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(port: Int, bindLan: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, LocalServerForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scopeLabel = if (bindLan) "شبکه محلی (LAN)" else "127.0.0.1"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("DLS Host فعال است")
            .setContentText("پورت $port ($scopeLabel) • در حال اجرا در پس‌زمینه")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, "توقف سرور", stopPending)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "local_server_status"
        const val NOTIFICATION_ID = 4108
        const val ACTION_START = "com.DLS.Host.ir.server.ACTION_START"
        const val ACTION_STOP = "com.DLS.Host.ir.server.ACTION_STOP"
        const val EXTRA_PORT = "extra_port"
        const val EXTRA_BIND_LAN = "extra_bind_lan"

        fun start(context: Context, config: ServerConfig) {
            val intent = Intent(context.applicationContext, LocalServerForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PORT, config.port)
                putExtra(EXTRA_BIND_LAN, config.bindLan)
            }
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, LocalServerForegroundService::class.java)
            runCatching {
                context.applicationContext.stopService(intent)
            }
        }
    }
}
