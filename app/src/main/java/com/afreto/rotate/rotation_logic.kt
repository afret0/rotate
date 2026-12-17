package com.afreto.rotate

enum class RotationMode { AUTO, LANDSCAPE, PORTRAIT }

data class DirectionPrefs(val landscape: Int, val portrait: Int) {
    companion object {
        val DEFAULT = DirectionPrefs(0, 1)
        val LANDSCAPE_VALUES = setOf(0, 8)
        val PORTRAIT_VALUES = setOf(1, 9)
    }
}

object RotationLogic {
    fun nextMode(current: RotationMode): RotationMode {
        return when (current) {
            RotationMode.AUTO -> RotationMode.LANDSCAPE
            RotationMode.LANDSCAPE -> RotationMode.PORTRAIT
            RotationMode.PORTRAIT -> RotationMode.AUTO
        }
    }

    fun nextTileMode(current: RotationMode): RotationMode {
        return when (current) {
            RotationMode.LANDSCAPE -> RotationMode.PORTRAIT
            else -> RotationMode.LANDSCAPE
        }
    }

    fun flipped(rotation: Int): Int = rotation xor 8

    fun modeFromSystem(autoEnabled: Boolean, userRotation: Int): RotationMode {
        if (autoEnabled) {
            return RotationMode.AUTO
        }
        if (userRotation in DirectionPrefs.PORTRAIT_VALUES) {
            return RotationMode.PORTRAIT
        }
        return RotationMode.LANDSCAPE
    }

    fun effectiveLast(configured: Int, last: Int?, valid: Set<Int>): Int? {
        if (last == null || last !in valid) {
            return null
        }
        if (last == configured) {
            return null
        }
        return last
    }

    fun targetRotation(mode: RotationMode, prefs: DirectionPrefs): Int? {
        return when (mode) {
            RotationMode.AUTO -> null
            RotationMode.LANDSCAPE -> prefs.landscape
            RotationMode.PORTRAIT -> prefs.portrait
        }
    }
}