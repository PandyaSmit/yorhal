package io.github.pandyasmit.yorhal.siqor.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.pandyasmit.yorhal.siqor.MainActivity
import io.github.pandyasmit.yorhal.siqor.data.HotspotManager

/**
 * Android Quick Settings tile showing live Siqor Hotspot/Watchdog state
 * and jumping straight to the HOTSPOT workbench tab on tap.
 */
class HotspotTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_TAB, "HOTSPOT")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                10,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val watchdogOn = HotspotWatchdogService.isRunning.value
        val detected = runCatching { HotspotManager(this).detectHotspotInterface().isActive }.getOrDefault(false)
        tile.state = if (watchdogOn || detected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "Siqor Hotspot"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                watchdogOn -> "Watchdog ON"
                detected -> "Active"
                else -> "Standby"
            }
        }
        tile.updateTile()
    }
}
