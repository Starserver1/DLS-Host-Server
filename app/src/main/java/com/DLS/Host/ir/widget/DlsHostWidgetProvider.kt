package com.DLS.Host.ir.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.widget.RemoteViews
import com.DLS.Host.ir.MainActivity
import com.DLS.Host.ir.R
import com.DLS.Host.ir.data.AppLanguage
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.server.ServerRuntime

/**
 * Android home screen AppWidget showing live DLS Host server status/port
 * with a one-tap ON/OFF toggle button.
 */
class DlsHostWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        ServerRuntime.ensureInitialized(context)
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_SERVER) {
            ServerRuntime.ensureInitialized(context)
            val cfg = ServerRuntime.prefs.loadConfig()
            if (ServerRuntime.serverState.value == ServerState.RUNNING) {
                ServerRuntime.stopServer(context)
            } else {
                ServerRuntime.startServer(context, cfg)
            }
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_TOGGLE_SERVER = "com.DLS.Host.ir.widget.ACTION_TOGGLE_SERVER"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, DlsHostWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateSingleWidget(context, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            ServerRuntime.ensureInitialized(context)
            val cfg = ServerRuntime.prefs.loadConfig()
            val isRunning = ServerRuntime.serverState.value == ServerState.RUNNING
            val statusText = when (cfg.language) {
                AppLanguage.FA -> if (isRunning) "فعال • :${cfg.port}" else "متوقف • :${cfg.port}"
                AppLanguage.AR -> if (isRunning) "نشط • :${cfg.port}" else "متوقف • :${cfg.port}"
                AppLanguage.UR -> if (isRunning) "فعال • :${cfg.port}" else "بند • :${cfg.port}"
                AppLanguage.EN -> if (isRunning) "RUNNING • :${cfg.port}" else "STOPPED • :${cfg.port}"
            }
            val buttonLabel = when (cfg.language) {
                AppLanguage.FA -> if (isRunning) "توقف" else "شروع"
                AppLanguage.AR -> if (isRunning) "إيقاف" else "تشغيل"
                AppLanguage.UR -> if (isRunning) "روکیں" else "شروع"
                AppLanguage.EN -> if (isRunning) "STOP" else "START"
            }

            val views = RemoteViews(context.packageName, R.layout.widget_dls_host)
            views.setTextViewText(R.id.widget_title, "DLS Host")
            views.setTextViewText(R.id.widget_status, statusText)
            views.setTextColor(
                R.id.widget_status,
                Color.parseColor(if (isRunning) "#7AD6AC" else "#9AA8A2")
            )
            views.setTextViewText(R.id.widget_toggle_button, buttonLabel)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val bgTint = Color.parseColor(if (isRunning) "#F27474" else "#7AD6AC")
                val fgTint = Color.parseColor(if (isRunning) "#2B0D0D" else "#082217")
                views.setColorStateList(R.id.widget_toggle_button, "setBackgroundTintList", ColorStateList.valueOf(bgTint))
                views.setTextColor(R.id.widget_toggle_button, fgTint)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val toggleIntent = Intent(context, DlsHostWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_SERVER
            }
            val togglePending = PendingIntent.getBroadcast(
                context,
                1,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_toggle_button, togglePending)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
