package com.afreto.rotate

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: PrefsStore
    private lateinit var controller: RotationController
    private lateinit var updateFlow: UpdateFlow
    private lateinit var modeBig: TextView
    private lateinit var permissionCard: View
    private lateinit var segMode: LinearLayout
    private lateinit var segLandscape: LinearLayout
    private lateinit var segPortrait: LinearLayout
    private lateinit var segTheme: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = PrefsStore(this)
        applyTheme(prefs.theme())
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        controller = RotationController(this)
        updateFlow = UpdateFlow(this, prefs)
        modeBig = findViewById(R.id.mode_big)
        permissionCard = findViewById(R.id.card_permission)
        segMode = findViewById(R.id.seg_mode)
        segLandscape = findViewById(R.id.seg_landscape)
        segPortrait = findViewById(R.id.seg_portrait)
        segTheme = findViewById(R.id.seg_theme)
        findViewById<TextView>(R.id.version_text).text = "v${BuildConfig.VERSION_NAME}"
        findViewById<View>(R.id.btn_grant).setOnClickListener { openGrant() }
        findViewById<View>(R.id.btn_check_update).setOnClickListener { updateFlow.check(manual = true) }
        buildModeSegment()
        buildDirectionSegments()
        buildThemeSegment()
    }

    override fun onResume() {
        super.onResume()
        refresh()
        updateFlow.maybeCheck()
    }

    override fun onDestroy() {
        updateFlow.shutdown()
        super.onDestroy()
    }

    private fun applyTheme(theme: String) {
        val mode = when (theme) {
            PrefsStore.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            PrefsStore.THEME_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    private fun openGrant() {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:$packageName"))
        startActivity(intent)
    }

    private fun refresh() {
        val granted = controller.canWrite()
        permissionCard.visibility = if (granted) View.GONE else View.VISIBLE
        val mode = controller.currentMode()
        modeBig.setText(modeLabel(mode))
        selectSegment(segMode, mode.ordinal)
        val dirs = prefs.directions()
        selectSegment(segLandscape, if (dirs.landscape == 8) 1 else 0)
        selectSegment(segPortrait, if (dirs.portrait == 9) 1 else 0)
        selectSegment(segTheme, themeIndex(prefs.theme()))
    }

    private fun buildModeSegment() {
        val labels = listOf(R.string.mode_auto, R.string.mode_landscape, R.string.mode_portrait)
        fillSegment(segMode, labels) { index ->
            val mode = RotationMode.entries[index]
            if (!controller.canWrite()) {
                toast(getString(R.string.permission_needed))
                return@fillSegment
            }
            controller.apply(mode, prefs.directions())
            refresh()
        }
    }

    private fun buildDirectionSegments() {
        fillSegment(segLandscape, listOf(R.string.dir_landscape_normal, R.string.dir_landscape_reverse)) { index ->
            val value = if (index == 1) 8 else 0
            prefs.setLandscape(value)
            if (controller.currentMode() == RotationMode.LANDSCAPE && controller.canWrite()) {
                controller.apply(RotationMode.LANDSCAPE, prefs.directions())
            }
            refresh()
        }
        fillSegment(segPortrait, listOf(R.string.dir_portrait_normal, R.string.dir_portrait_reverse)) { index ->
            val value = if (index == 1) 9 else 0
            prefs.setPortrait(value)
            if (controller.currentMode() == RotationMode.PORTRAIT && controller.canWrite()) {
                controller.apply(RotationMode.PORTRAIT, prefs.directions())
            }
            refresh()
        }
    }

    private fun buildThemeSegment() {
        fillSegment(segTheme, listOf(R.string.theme_dark, R.string.theme_light, R.string.theme_system)) { index ->
            val theme = when (index) {
                1 -> PrefsStore.THEME_LIGHT
                2 -> PrefsStore.THEME_SYSTEM
                else -> PrefsStore.THEME_DARK
            }
            prefs.setTheme(theme)
            applyTheme(theme)
        }
    }

    private fun fillSegment(container: LinearLayout, labels: List<Int>, onSelect: (Int) -> Unit) {
        container.removeAllViews()
        val padH = dp(4)
        val padV = dp(8)
        for ((index, label) in labels.withIndex()) {
            val tv = TextView(this)
            tv.setText(label)
            tv.gravity = Gravity.CENTER
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            tv.setPadding(padH, padV, padH, padV)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            tv.layoutParams = lp
            tv.setOnClickListener { onSelect(index) }
            container.addView(tv)
        }
    }

    private fun selectSegment(container: LinearLayout, selected: Int) {
        for (i in 0 until container.childCount) {
            val tv = container.getChildAt(i) as TextView
            val on = i == selected
            tv.setBackgroundResource(if (on) R.drawable.bg_segment_on else 0)
            tv.setTextColor(ContextCompat.getColor(this, if (on) R.color.on_brand else R.color.text_secondary))
            tv.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun themeIndex(theme: String): Int {
        return when (theme) {
            PrefsStore.THEME_LIGHT -> 1
            PrefsStore.THEME_SYSTEM -> 2
            else -> 0
        }
    }

    private fun modeLabel(mode: RotationMode): Int {
        return when (mode) {
            RotationMode.AUTO -> R.string.mode_auto
            RotationMode.LANDSCAPE -> R.string.mode_landscape
            RotationMode.PORTRAIT -> R.string.mode_portrait
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
    }
}