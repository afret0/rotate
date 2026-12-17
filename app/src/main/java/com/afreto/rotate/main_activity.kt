package com.afreto.rotate

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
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
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var prefs: PrefsStore
    private lateinit var controller: RotationController
    private lateinit var updateFlow: UpdateFlow
    private lateinit var modeBig: TextView
    private lateinit var permissionCard: View
    private lateinit var segMode: LinearLayout
    private lateinit var autoButton: TextView
    private lateinit var segLandscape: LinearLayout
    private lateinit var segPortrait: LinearLayout
    private lateinit var segTheme: LinearLayout
    private lateinit var forceStatus: TextView
    private lateinit var forceButton: TextView
    private lateinit var forceOpenButton: TextView
    private lateinit var updateStatus: TextView
    private val forceExecutor = Executors.newSingleThreadExecutor()
    private var lastForceAutoAt = 0L
    private val forcePermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == ForceLock.PERMISSION_REQUEST_CODE && grantResult == PackageManager.PERMISSION_GRANTED) {
            applyCurrentForce()
        } else {
            runOnUiThread { refresh() }
        }
    }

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
        autoButton = findViewById(R.id.btn_auto)
        autoButton.setOnClickListener { selectMode(RotationMode.AUTO) }
        segLandscape = findViewById(R.id.seg_landscape)
        segPortrait = findViewById(R.id.seg_portrait)
        segTheme = findViewById(R.id.seg_theme)
        findViewById<TextView>(R.id.version_text).text = "v${BuildConfig.VERSION_NAME}"
        updateStatus = findViewById(R.id.update_status)
        updateFlow.onStatus = { text, isError ->
            updateStatus.text = text
            updateStatus.visibility = View.VISIBLE
            updateStatus.setTextColor(ContextCompat.getColor(this, if (isError) R.color.warn else R.color.text_secondary))
        }
        findViewById<View>(R.id.btn_grant).setOnClickListener { openGrant() }
        findViewById<View>(R.id.btn_check_update).setOnClickListener { updateFlow.check(manual = true) }
        forceStatus = findViewById(R.id.force_status)
        forceButton = findViewById(R.id.btn_force)
        forceOpenButton = findViewById(R.id.btn_force_open)
        forceButton.setOnClickListener { onForceToggle() }
        forceOpenButton.setOnClickListener { onForceOpen() }
        ForceLock.addPermissionListener(forcePermissionListener)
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
        ForceLock.removePermissionListener(forcePermissionListener)
        forceExecutor.shutdown()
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
        selectSegment(segMode, when (mode) {
            RotationMode.LANDSCAPE -> 0
            RotationMode.PORTRAIT -> 1
            else -> -1
        })
        val autoOn = mode == RotationMode.AUTO
        autoButton.setBackgroundResource(if (autoOn) R.drawable.bg_btn_brand else R.drawable.bg_btn_ghost)
        autoButton.setTextColor(ContextCompat.getColor(this, if (autoOn) R.color.on_brand else R.color.brand))
        val dirs = prefs.directions()
        selectSegment(segLandscape, if (dirs.landscape == 8) 1 else 0)
        selectSegment(segPortrait, if (dirs.portrait == 9) 1 else 0)
        selectSegment(segTheme, themeIndex(prefs.theme()))
        refreshForceCard()
        maybeAutoReapplyForce()
    }

    private fun refreshForceCard() {
        val enabled = prefs.forceLock()
        val ready = ForceLock.isReady()
        forceStatus.setText(when {
            !enabled -> R.string.force_status_off
            Build.VERSION.SDK_INT < 32 -> R.string.force_status_unsupported
            !ForceLock.ping() -> R.string.force_status_no_shizuku
            !ForceLock.permissionGranted() -> R.string.force_status_no_permission
            else -> R.string.force_status_on
        })
        forceButton.setText(if (enabled) R.string.force_disable else R.string.force_enable)
        forceButton.setBackgroundResource(if (enabled) R.drawable.bg_btn_ghost else R.drawable.bg_btn_brand)
        forceButton.setTextColor(ContextCompat.getColor(this, if (enabled) R.color.brand else R.color.on_brand))
        if (enabled && !ready && Build.VERSION.SDK_INT >= 32) {
            forceOpenButton.visibility = View.VISIBLE
            forceOpenButton.setText(if (ForceLock.ping()) R.string.force_grant else R.string.force_open_shizuku)
        } else {
            forceOpenButton.visibility = View.GONE
        }
    }

    private fun onForceToggle() {
        if (prefs.forceLock()) {
            prefs.setForceLock(false)
            forceExecutor.execute {
                val ok = ForceLock.apply(this, false)
                if (!ok) {
                    runOnUiThread { toast(getString(R.string.force_disable_failed)) }
                }
            }
            refresh()
            return
        }
        prefs.setForceLock(true)
        if (!ForceLock.ping()) {
            if (!ForceLock.openShizukuOrStore(this)) {
                toast(getString(R.string.force_install_hint))
            }
            refresh()
            return
        }
        if (!ForceLock.permissionGranted()) {
            ForceLock.requestPermission(this)
            refresh()
            return
        }
        applyCurrentForce()
    }

    private fun onForceOpen() {
        if (!ForceLock.ping()) {
            if (!ForceLock.openShizukuOrStore(this)) {
                toast(getString(R.string.force_install_hint))
            }
            return
        }
        ForceLock.requestPermission(this)
    }

    private fun applyCurrentForce() {
        lastForceAutoAt = System.currentTimeMillis()
        val ignore = controller.currentMode() != RotationMode.AUTO
        forceExecutor.execute {
            ForceLock.apply(this, ignore)
            runOnUiThread { refresh() }
        }
    }

    private fun maybeAutoReapplyForce() {
        if (!prefs.forceLock() || !ForceLock.isReady()) {
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastForceAutoAt < FORCE_REAPPLY_INTERVAL_MS) {
            return
        }
        lastForceAutoAt = now
        applyCurrentForce()
    }

    private fun buildModeSegment() {
        fillSegment(segMode, listOf(R.string.mode_landscape, R.string.mode_portrait)) { index ->
            selectMode(if (index == 0) RotationMode.LANDSCAPE else RotationMode.PORTRAIT)
        }
    }

    private fun selectMode(mode: RotationMode) {
        if (!controller.canWrite()) {
            toast(getString(R.string.permission_needed))
            return
        }
        controller.apply(mode, prefs.effectiveDirections())
        ForceLock.reapplyAsync(this)
        refresh()
    }

    private fun buildDirectionSegments() {
        fillSegment(segLandscape, listOf(R.string.dir_landscape_normal, R.string.dir_landscape_reverse)) { index ->
            val value = if (index == 1) 8 else 0
            prefs.setLandscape(value)
            prefs.recordLastLandscape(value)
            if (controller.currentMode() == RotationMode.LANDSCAPE && controller.canWrite()) {
                controller.apply(RotationMode.LANDSCAPE, prefs.effectiveDirections())
            }
            refresh()
        }
        fillSegment(segPortrait, listOf(R.string.dir_portrait_normal, R.string.dir_portrait_reverse)) { index ->
            val value = if (index == 1) 9 else 0
            prefs.setPortrait(value)
            prefs.recordLastPortrait(value)
            if (controller.currentMode() == RotationMode.PORTRAIT && controller.canWrite()) {
                controller.apply(RotationMode.PORTRAIT, prefs.effectiveDirections())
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

    companion object {
        private const val FORCE_REAPPLY_INTERVAL_MS = 10_000L
    }
}