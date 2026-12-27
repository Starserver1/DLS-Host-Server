package com.example.qs

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.data.ServerState
import com.example.server.ServerRuntime

/** کاشی Quick Settings: روشن و خاموش کردن سرور از کنترل‌بخش گوشی. */
class ServerTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        ServerRuntime.ensureInitialized(applicationContext)
        val cfg = ServerRuntime.prefs.loadConfig()
        if (ServerRuntime.serverState.value == ServerState.RUNNING) {
            ServerRuntime.stopServer(applicationContext)
        } else {
            ServerRuntime.startServer(applicationContext, cfg)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val running = ServerRuntime.serverState.value == ServerState.RUNNING
        tile.label = "DLS Host"
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (running) "روشن" else "خاموش"
        }
        tile.updateTile()
    }
}
