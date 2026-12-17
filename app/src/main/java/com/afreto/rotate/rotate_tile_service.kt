package com.afreto.rotate

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

class RotateTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val controller = RotationController(this)
        if (!controller.canWrite()) {
            Log.i(TAG, "skip, 磁贴点击但无 WRITE_SETTINGS, 打开主界面引导授权")
            openMain()
            return
        }
        val mode = RotationLogic.nextTileMode(controller.currentMode())
        controller.apply(mode, PrefsStore(this).effectiveDirections())
        ForceLock.reapplyAsync(this)
        Log.i(TAG, "done, 磁贴切换, mode: $mode")
        refresh()
    }

    private fun openMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val controller = RotationController(this)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        tile.label = getString(R.string.tile_rotate_label)
        if (!controller.canWrite()) {
            tile.state = Tile.STATE_UNAVAILABLE
            if (Build.VERSION.SDK_INT >= 29) {
                tile.subtitle = getString(R.string.tile_grant_hint)
            }
            tile.updateTile()
            return
        }
        val mode = controller.currentMode()
        tile.state = if (mode == RotationMode.AUTO) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = getString(modeLabel(mode))
        }
        tile.updateTile()
    }

    private fun modeLabel(mode: RotationMode): Int {
        return when (mode) {
            RotationMode.AUTO -> R.string.mode_auto
            RotationMode.LANDSCAPE -> R.string.mode_landscape
            RotationMode.PORTRAIT -> R.string.mode_portrait
        }
    }

    companion object {
        private const val TAG = "rotate"
    }
}