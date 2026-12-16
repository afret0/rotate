package com.afreto.rotate

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.Executors

class UpdateFlow(private val activity: AppCompatActivity, private val prefs: PrefsStore) {
    private val repo = UpdateRepository(activity)
    private val executor = Executors.newSingleThreadExecutor()
    private var running = false

    fun shutdown() {
        executor.shutdown()
    }

    fun maybeCheck() {
        val now = System.currentTimeMillis()
        if (now - prefs.lastCheckAt() < CHECK_INTERVAL_MS) {
            return
        }
        check(manual = false)
    }

    fun check(manual: Boolean) {
        if (running) {
            if (manual) {
                toast(activity.getString(R.string.update_checking))
            }
            return
        }
        running = true
        prefs.setLastCheckAt(System.currentTimeMillis())
        executor.execute {
            val release = repo.fetchLatest()
            val current = BuildConfig.VERSION_NAME
            if (release == null) {
                finish(manual, activity.getString(R.string.update_check_failed))
                return@execute
            }
            if (!UpdateChecker.shouldUpdate(current, release.version, prefs.skippedVersion())) {
                finish(manual, activity.getString(R.string.update_up_to_date))
                return@execute
            }
            val asset = release.apk()
            if (asset == null) {
                finish(manual, activity.getString(R.string.update_check_failed))
                return@execute
            }
            val sha = repo.fetchSha256(asset)
            if (sha == null) {
                finish(manual, activity.getString(R.string.update_check_failed))
                return@execute
            }
            val file = repo.download(asset, sha)
            if (file == null) {
                finish(manual, activity.getString(R.string.update_download_failed))
                return@execute
            }
            activity.runOnUiThread {
                running = false
                if (!manual && prefs.promptedVersion() == release.version) {
                    return@runOnUiThread
                }
                prefs.setPromptedVersion(release.version)
                showInstallDialog(release.version, file)
            }
        }
    }

    private fun finish(manual: Boolean, message: String) {
        activity.runOnUiThread {
            running = false
            if (manual) {
                toast(message)
            }
        }
    }

    private fun showInstallDialog(version: String, file: File) {
        if (activity.isFinishing || activity.isDestroyed) {
            return
        }
        val sizeMb = file.length() / 1024.0 / 1024.0
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.update_found_title, version))
            .setMessage(activity.getString(R.string.update_found_message, sizeMb))
            .setPositiveButton(R.string.update_install) { _, _ -> install(file) }
            .setNegativeButton(R.string.update_skip) { _, _ ->
                prefs.setSkippedVersion(version)
                repo.clearCache()
            }
            .setCancelable(true)
            .show()
    }

    private fun install(file: File) {
        if (!activity.packageManager.canRequestPackageInstalls()) {
            Log.i(TAG, "skip, 无安装未知应用权限, 打开授权页")
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}"))
            activity.startActivity(intent)
            return
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
        intent.setDataAndType(uri, "application/vnd.android.package-archive")
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        activity.startActivity(intent)
    }

    private fun toast(message: String) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val TAG = "rotate"
        private const val CHECK_INTERVAL_MS = 30 * 60 * 1000L
    }
}