package com.afreto.rotate

import android.content.Context
import android.provider.Settings
import android.util.Log

class RotationController(private val context: Context) {
    fun canWrite(): Boolean = Settings.System.canWrite(context)

    fun currentMode(): RotationMode {
        val auto = Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1
        val userRotation = Settings.System.getInt(context.contentResolver, Settings.System.USER_ROTATION, 0)
        return RotationLogic.modeFromSystem(auto, userRotation)
    }

    fun apply(mode: RotationMode, prefs: DirectionPrefs): Boolean {
        if (!canWrite()) {
            Log.i(TAG, "skip, 无 WRITE_SETTINGS 授权, mode: $mode")
            return false
        }
        val resolver = context.contentResolver
        val target = RotationLogic.targetRotation(mode, prefs)
        if (target == null) {
            Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 1)
        } else {
            Settings.System.putInt(resolver, Settings.System.USER_ROTATION, target)
            Settings.System.putInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0)
        }
        Log.i(TAG, "done, mode: $mode, target: $target")
        return true
    }

    fun cycle(prefs: DirectionPrefs): RotationMode {
        val next = RotationLogic.nextMode(currentMode())
        apply(next, prefs)
        return next
    }

    companion object {
        private const val TAG = "rotate"
    }
}