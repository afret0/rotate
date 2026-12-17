package com.afreto.rotate

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log

class FlipTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val controller = RotationController(this)
        if (!controller.canWrite()) {
            Log.i(TAG, "skip, 翻转磁贴点击但无 WRITE_SETTINGS, 打开主界面引导授权")
            openMain()
            return
        }
        val mode = controller.currentMode()
        if (mode == RotationMode.AUTO) {
            Log.i(TAG, "skip, 翻转磁贴自动模式不翻转")
            return
        }
        val prefs = PrefsStore(this)
        val dirs = prefs.effectiveDirections()
        val target = if (mode == RotationMode.LANDSCAPE) {
            val value = RotationLogic.flipped(dirs.landscape)
            prefs.recordLastLandscape(value)
            value
        } else {
            val value = RotationLogic.flipped(dirs.portrait)
            prefs.recordLastPortrait(value)
            value
        }
        controller.apply(mode, prefs.effectiveDirections())
        ForceLock.reapplyAsync(this)
        Log.i(TAG, "done, 翻转磁贴翻转, mode: $mode, target: $target")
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
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_flip)
        tile.label = getString(R.string.tile_flip_label)
        if (!controller.canWrite()) {
            tile.state = Tile.STATE_UNAVAILABLE
            if (Build.VERSION.SDK_INT >= 29) {
                tile.subtitle = getString(R.string.tile_grant_hint)
            }
            tile.updateTile()
            return
        }
        val mode = controller.currentMode()
        if (mode == RotationMode.AUTO) {
            tile.state = Tile.STATE_UNAVAILABLE
            if (Build.VERSION.SDK_INT >= 29) {
                tile.subtitle = getString(R.string.tile_flip_auto_hint)
            }
            tile.updateTile()
            return
        }
        tile.state = Tile.STATE_ACTIVE
        if (Build.VERSION.SDK_INT >= 29) {
            val dirs = PrefsStore(this).effectiveDirections()
            val value = if (mode == RotationMode.LANDSCAPE) dirs.landscape else dirs.portrait
            tile.subtitle = getString(directionLabel(mode, value))
        }
        tile.updateTile()
    }

    private fun directionLabel(mode: RotationMode, value: Int): Int {
        return when (mode) {
            RotationMode.LANDSCAPE -> if (value == 8) R.string.dir_landscape_reverse else R.string.dir_landscape_normal
            else -> if (value == 9) R.string.dir_portrait_reverse else R.string.dir_portrait_normal
        }
    }

    companion object {
        private const val TAG = "rotate"
    }
}