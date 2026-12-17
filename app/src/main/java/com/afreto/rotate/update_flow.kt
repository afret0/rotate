package com.afreto.rotate

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.Executors

class UpdateFlow(private val activity: AppCompatActivity, private val prefs: PrefsStore) {
    var onStatus: ((text: String, isError: Boolean) -> Unit)? = null

    private val repo = UpdateRepository(activity)
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var running = false

    @Volatile
    private var phase = ""
    private var lastProgressPostAt = 0L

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
                postStatus(phase, false)
            }
            return
        }
        running = true
        phase = activity.getString(R.string.update_checking)
        if (manual) {
            postStatus(phase, false)
        }
        prefs.setLastCheckAt(System.currentTimeMillis())
        executor.execute {
            try {
                runCheck(manual)
            } catch (e: Exception) {
                Log.e(TAG, "fail, 更新流程异常, err: ${e.message}")
                finish(manual, activity.getString(R.string.update_failed_reason, e.message ?: e.javaClass.simpleName), true)
            } finally {
                running = false
            }
        }
    }

    private fun runCheck(manual: Boolean) {
        val release = repo.fetchLatest()
        val current = BuildConfig.VERSION_NAME
        if (release == null) {
            finish(manual, activity.getString(R.string.update_failed_reason, repo.lastError ?: "unknown"), true)
            return
        }
        if (!UpdateChecker.shouldUpdate(current, release.version, prefs.skippedVersion())) {
            finish(manual, activity.getString(R.string.update_up_to_date_version, current), false)
            return
        }
        val asset = release.apk()
        if (asset == null) {
            finish(manual, activity.getString(R.string.update_failed_reason, "no apk asset"), true)
            return
        }
        val sha = repo.fetchSha256(asset)
        if (sha == null) {
            finish(manual, activity.getString(R.string.update_failed_reason, repo.lastError ?: "sha256"), true)
            return
        }
        lastProgressPostAt = 0L
        val file = repo.download(asset, sha) { downloaded ->
            if (!manual) {
                return@download
            }
            val now = System.currentTimeMillis()
            if (now - lastProgressPostAt < PROGRESS_POST_INTERVAL_MS) {
                return@download
            }
            lastProgressPostAt = now
            val percent = if (asset.size > 0) (downloaded * 100 / asset.size).toInt().coerceIn(0, 100) else 0
            phase = activity.getString(R.string.update_downloading, percent)
            postStatus(phase, false)
        }
        if (file == null) {
            finish(manual, activity.getString(R.string.update_failed_reason, repo.lastError ?: "download"), true)
            return
        }
        activity.runOnUiThread {
            if (!manual && prefs.promptedVersion() == release.version) {
                return@runOnUiThread
            }
            if (showInstallDialog(release.version, file)) {
                prefs.setPromptedVersion(release.version)
                if (manual) {
                    postStatus(activity.getString(R.string.update_downloaded, release.version), false)
                }
            }
        }
    }

    private fun finish(manual: Boolean, message: String, isError: Boolean) {
        if (manual) {
            postStatus(message, isError)
        }
    }

    private fun postStatus(text: String, isError: Boolean) {
        val listener = onStatus ?: return
        activity.runOnUiThread { listener(text, isError) }
    }

    private fun showInstallDialog(version: String, file: File): Boolean {
        if (activity.isFinishing || activity.isDestroyed) {
            Log.i(TAG, "skip, 页面已销毁不弹安装框, version: $version")
            return false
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
        return true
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

    companion object {
        private const val TAG = "rotate"
        private const val CHECK_INTERVAL_MS = 30 * 60 * 1000L
        private const val PROGRESS_POST_INTERVAL_MS = 250L
    }
}