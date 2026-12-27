package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ServerState
import com.example.data.TunnelStatus
import com.example.server.ServerRuntime
import java.util.Locale

/**
 * ویجت صفحه‌ی اصلی: آمار گوشی (رم، حافظه، دما، شارژ، پینگ‌ها) و دکمه‌ی روشن/خاموش شیشه‌ای.
 * آمار فقط در ویجت نمایش داده می‌شود، نه داخل اپ.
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
        const val ACTION_TOGGLE_SERVER = "com.example.widget.ACTION_TOGGLE_SERVER"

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
            val isFa = cfg.language == AppLanguage.FA

            // پینگ‌ها در پس‌زمینه سنجیده می‌شوند؛ اینجا فقط آخرین نتیجه خوانده می‌شود
            val tunnel = ServerRuntime.tunnelState.value
            val publicUrl = if (tunnel.status == TunnelStatus.CONNECTED) tunnel.publicUrl else ""
            WidgetStats.requestPings(
                if (isRunning) WidgetStats.lanIp() else null,
                if (isRunning) cfg.port else null,
                publicUrl
            )
            val (lanMs, netMs) = WidgetStats.lastPings()
            val s = WidgetStats.snapshot(context)

            val views = RemoteViews(context.packageName, R.layout.widget_dls_host)

            // عنوان و وضعیت
            val statusText = when (cfg.language) {
                AppLanguage.FA -> if (isRunning) "روشن • :${cfg.port}" else "خاموش • :${cfg.port}"
                AppLanguage.AR -> if (isRunning) "نشط • :${cfg.port}" else "متوقف • :${cfg.port}"
                AppLanguage.UR -> if (isRunning) "فعال • :${cfg.port}" else "بند • :${cfg.port}"
                AppLanguage.EN -> if (isRunning) "ON • :${cfg.port}" else "OFF • :${cfg.port}"
            }
            views.setTextViewText(R.id.w_title, "DLS Host")
            views.setTextViewText(R.id.w_status, statusText)
            views.setTextColor(
                R.id.w_status,
                Color.parseColor(if (isRunning) "#7AD6AC" else "#9AA8A2")
            )

            // کاشی‌های آمار
            fun tile(labelId: Int, valueId: Int, fa: String, en: String, value: String) {
                views.setTextViewText(labelId, if (isFa) fa else en)
                views.setTextViewText(valueId, value)
            }
            val ramText = if (s.ramTotalMb > 0)
                String.format(Locale.US, "%.1f/%.1f GB", s.ramUsedMb / 1024.0, s.ramTotalMb / 1024.0)
            else "—"
            val storText = if (s.storageTotalGb > 0)
                String.format(Locale.US, "%.0f/%.0f GB", s.storageUsedGb, s.storageTotalGb)
            else "—"
            val tempText = s.tempC?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"
            val battText = "${s.batteryPct}%" + if (s.charging) " ⚡" else ""
            val lanText = lanMs?.let { "$it ms" } ?: "—"
            val netText = netMs?.let { "$it ms" } ?: "—"

            tile(R.id.w_ram_l, R.id.w_ram_v, "رم", "RAM", ramText)
            tile(R.id.w_store_l, R.id.w_store_v, "حافظه", "Storage", storText)
            tile(R.id.w_temp_l, R.id.w_temp_v, "دما", "Temp", tempText)
            tile(R.id.w_batt_l, R.id.w_batt_v, "شارژ", "Battery", battText)
            tile(R.id.w_lan_l, R.id.w_lan_v, "پینگ گوشی", "Phone ping", lanText)
            tile(R.id.w_net_l, R.id.w_net_v, "پینگ اینترنت", "Internet ping", netText)

            // دکمه‌ی شیشه‌ای روشن/خاموش
            views.setInt(
                R.id.w_power,
                "setBackgroundResource",
                if (isRunning) R.drawable.widget_power_on else R.drawable.widget_power_off
            )

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_root, openPending)

            val toggleIntent = Intent(context, DlsHostWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE_SERVER
            }
            val togglePending = PendingIntent.getBroadcast(
                context, 1, toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.w_power, togglePending)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
