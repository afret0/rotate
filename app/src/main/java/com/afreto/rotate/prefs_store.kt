package com.afreto.rotate

import android.content.Context

class PrefsStore(context: Context) {
    private val sp = context.getSharedPreferences("rotate_prefs", Context.MODE_PRIVATE)

    fun directions(): DirectionPrefs {
        return DirectionPrefs(
            sp.getInt(KEY_LANDSCAPE, DirectionPrefs.DEFAULT.landscape),
            sp.getInt(KEY_PORTRAIT, DirectionPrefs.DEFAULT.portrait))
    }

    fun setLandscape(value: Int) {
        sp.edit().putInt(KEY_LANDSCAPE, value).apply()
    }

    fun setPortrait(value: Int) {
        sp.edit().putInt(KEY_PORTRAIT, value).apply()
    }

    fun effectiveDirections(): DirectionPrefs {
        val configured = directions()
        return DirectionPrefs(
            landscape = RotationLogic.effectiveLast(
                configured.landscape, lastLandscape(), DirectionPrefs.LANDSCAPE_VALUES) ?: configured.landscape,
            portrait = RotationLogic.effectiveLast(
                configured.portrait, lastPortrait(), DirectionPrefs.PORTRAIT_VALUES) ?: configured.portrait)
    }

    fun lastLandscape(): Int? = if (sp.contains(KEY_LAST_LANDSCAPE)) sp.getInt(KEY_LAST_LANDSCAPE, 0) else null

    fun lastPortrait(): Int? = if (sp.contains(KEY_LAST_PORTRAIT)) sp.getInt(KEY_LAST_PORTRAIT, 0) else null

    fun recordLastLandscape(value: Int) {
        sp.edit().putInt(KEY_LAST_LANDSCAPE, value).apply()
    }

    fun recordLastPortrait(value: Int) {
        sp.edit().putInt(KEY_LAST_PORTRAIT, value).apply()
    }

    fun theme(): String = sp.getString(KEY_THEME, THEME_DARK) ?: THEME_DARK

    fun setTheme(value: String) {
        sp.edit().putString(KEY_THEME, value).apply()
    }

    fun forceLock(): Boolean = sp.getBoolean(KEY_FORCE_LOCK, false)

    fun setForceLock(value: Boolean) {
        sp.edit().putBoolean(KEY_FORCE_LOCK, value).apply()
    }

    fun skippedVersion(): String? = sp.getString(KEY_SKIPPED, null)

    fun setSkippedVersion(value: String) {
        sp.edit().putString(KEY_SKIPPED, value).apply()
    }

    fun promptedVersion(): String? = sp.getString(KEY_PROMPTED, null)

    fun setPromptedVersion(value: String) {
        sp.edit().putString(KEY_PROMPTED, value).apply()
    }

    fun lastCheckAt(): Long = sp.getLong(KEY_LAST_CHECK, 0L)

    fun setLastCheckAt(value: Long) {
        sp.edit().putLong(KEY_LAST_CHECK, value).apply()
    }

    companion object {
        const val THEME_DARK = "dark"
        const val THEME_LIGHT = "light"
        const val THEME_SYSTEM = "system"
        private const val KEY_LANDSCAPE = "landscape"
        private const val KEY_PORTRAIT = "portrait"
        private const val KEY_LAST_LANDSCAPE = "last_landscape"
        private const val KEY_LAST_PORTRAIT = "last_portrait"
        private const val KEY_THEME = "theme"
        private const val KEY_FORCE_LOCK = "force_lock"
        private const val KEY_SKIPPED = "update_skipped"
        private const val KEY_PROMPTED = "update_prompted"
        private const val KEY_LAST_CHECK = "update_last_check"
    }
}