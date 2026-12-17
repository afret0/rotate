package com.afreto.rotate

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku

object ForceLock {
    private const val TAG = "rotate"
    const val PERMISSION_REQUEST_CODE = 9001
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun wmCommand(ignore: Boolean): List<String> {
        return listOf("wm", "set-ignore-orientation-request", if (ignore) "true" else "false")
    }

    fun ping(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (e: Exception) {
            false
        }
    }

    fun permissionGranted(): Boolean {
        return try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            false
        }
    }

    fun isReady(): Boolean = ping() && permissionGranted()

    fun requestPermission(activity: Activity) {
        try {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        } catch (e: Exception) {
            Log.e(TAG, "fail, Shizuku 授权请求失败, err: ${e.message}")
        }
    }

    fun addPermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.addRequestPermissionResultListener(listener)
        } catch (e: Exception) {
            Log.e(TAG, "fail, Shizuku 授权监听注册失败, err: ${e.message}")
        }
    }

    fun removePermissionListener(listener: Shizuku.OnRequestPermissionResultListener) {
        try {
            Shizuku.removeRequestPermissionResultListener(listener)
        } catch (e: Exception) {
            Log.e(TAG, "fail, Shizuku 授权监听移除失败, err: ${e.message}")
        }
    }

    fun apply(context: Context, ignore: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 32) {
            Log.i(TAG, "skip, 系统低于 Android 12L 无 wm set-ignore-orientation-request, sdk: ${Build.VERSION.SDK_INT}")
            return false
        }
        if (!isReady()) {
            Log.i(TAG, "skip, 强制锁定未就绪, ignore: $ignore, ping: ${ping()}, granted: ${permissionGranted()}")
            return false
        }
        return try {
            val service = IShizukuService.Stub.asInterface(Shizuku.getBinder())
            val remote = service.newProcess(wmCommand(ignore).toTypedArray(), null, null)
            val output = ParcelFileDescriptor.AutoCloseInputStream(remote.inputStream)
                .bufferedReader().use { it.readText() }
            val error = ParcelFileDescriptor.AutoCloseInputStream(remote.errorStream)
                .bufferedReader().use { it.readText() }
            val exit = remote.waitFor()
            remote.destroy()
            if (exit != 0) {
                Log.e(TAG, "fail, wm 命令失败, ignore: $ignore, exit: $exit, output: $output, error: $error")
                return false
            }
            Log.i(TAG, "done, 强制全局锁定已下发, ignore: $ignore")
            true
        } catch (e: Exception) {
            Log.e(TAG, "fail, wm 命令异常, ignore: $ignore, err: ${e.message}")
            false
        }
    }

    fun reapplyAsync(context: Context) {
        if (!PrefsStore(context).forceLock() || !isReady()) {
            return
        }
        val ignore = RotationController(context).currentMode() != RotationMode.AUTO
        Thread { apply(context, ignore) }.start()
    }

    fun openShizukuOrStore(context: Context): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            return true
        }
        return try {
            val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$SHIZUKU_PACKAGE"))
            market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(market)
            true
        } catch (e: Exception) {
            Log.i(TAG, "skip, 无应用市场可打开, err: ${e.message}")
            false
        }
    }
}