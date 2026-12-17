package com.afreto.rotate

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class UpdateRepository(private val context: Context) {
    var lastError: String? = null
        private set

    fun fetchLatest(): UpdateRelease? {
        lastError = null
        val mirror = fetchMirror()
        if (mirror != null) {
            return mirror
        }
        Log.i(TAG, "skip, WebDAV 镜像不可用, 回退 GitHub, mirrorError: $lastError")
        val mirrorError = lastError
        val github = fetchGithub()
        if (github == null && mirrorError != null) {
            lastError = "mirror: $mirrorError; github: $lastError"
        }
        return github
    }

    private fun fetchMirror(): UpdateRelease? {
        val root = getJson("${UpdateChecker.MIRROR_BASE}/?json") ?: return null
        val best = UpdateChecker.pickBestVersion(root)
        if (best == null) {
            Log.i(TAG, "skip, WebDAV 无版本目录")
            lastError = "镜像无版本目录"
            return null
        }
        val dir = getJson("${UpdateChecker.MIRROR_BASE}/$best/?json") ?: return null
        val release = UpdateChecker.parseMirrorRelease(best, dir)
        if (release == null) {
            Log.i(TAG, "skip, WebDAV 版本目录无完整包, version: $best")
            lastError = "镜像 $best 无完整包"
        }
        return release
    }

    private fun fetchGithub(): UpdateRelease? {
        val json = getJson(UpdateChecker.GITHUB_LATEST) ?: return null
        val release = UpdateChecker.parseGithubRelease(json)
        if (release == null) {
            Log.i(TAG, "skip, GitHub release 无完整 apk 资产")
            lastError = "GitHub release 无完整 apk"
        }
        return release
    }

    private fun getJson(url: String): JSONObject? {
        var conn: HttpURLConnection? = null
        try {
            conn = open(url)
            conn.setRequestProperty("Accept", "application/json")
            val status = conn.responseCode
            if (status != 200) {
                Log.i(TAG, "skip, 更新源非 200, url: $url, status: $status")
                lastError = "$url → HTTP $status"
                return null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (json.has("dir_exists") && !json.optBoolean("dir_exists")) {
                lastError = "$url → 目录不存在"
                return null
            }
            return json
        } catch (e: Exception) {
            Log.e(TAG, "fail, 更新源请求失败, url: $url, err: ${e.message}")
            lastError = "$url → ${e.javaClass.simpleName}: ${e.message}"
            return null
        } finally {
            conn?.disconnect()
        }
    }

    fun fetchSha256(asset: UpdateAsset): String? {
        var conn: HttpURLConnection? = null
        try {
            conn = open("${asset.url}.sha256")
            if (conn.responseCode != 200) {
                Log.i(TAG, "skip, sha256 sidecar 非 200, url: ${asset.url}.sha256, status: ${conn.responseCode}")
                lastError = "sha256 sidecar HTTP ${conn.responseCode}"
                return null
            }
            return conn.inputStream.bufferedReader().use { it.readText() }.trim().split(" ")[0].lowercase()
        } catch (e: Exception) {
            Log.e(TAG, "fail, sha256 sidecar 请求失败, url: ${asset.url}.sha256, err: ${e.message}")
            lastError = "sha256 sidecar: ${e.message}"
            return null
        } finally {
            conn?.disconnect()
        }
    }

    fun download(asset: UpdateAsset, expectedSha256: String, onProgress: ((Long) -> Unit)? = null): File? {
        val dir = File(context.cacheDir, "update_apk")
        dir.mkdirs()
        val target = File(dir, asset.name)
        val tmp = File(dir, "${asset.name}.tmp")
        var conn: HttpURLConnection? = null
        try {
            conn = open(asset.url)
            if (conn.responseCode != 200) {
                Log.i(TAG, "skip, apk 下载非 200, url: ${asset.url}, status: ${conn.responseCode}")
                lastError = "apk 下载 HTTP ${conn.responseCode}"
                return null
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) {
                            break
                        }
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        total += n
                        onProgress?.invoke(total)
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (actual != expectedSha256.lowercase()) {
                Log.e(TAG, "fail, apk sha256 不符, expected: $expectedSha256, actual: $actual")
                lastError = "apk sha256 不符"
                tmp.delete()
                return null
            }
            if (target.exists()) {
                target.delete()
            }
            if (!tmp.renameTo(target)) {
                Log.e(TAG, "fail, apk 临时文件改名失败, path: ${tmp.absolutePath}")
                lastError = "临时文件改名失败"
                tmp.delete()
                return null
            }
            Log.i(TAG, "done, apk 下载完成, name: ${asset.name}, size: ${target.length()}")
            return target
        } catch (e: Exception) {
            Log.e(TAG, "fail, apk 下载失败, url: ${asset.url}, err: ${e.message}")
            lastError = "apk 下载: ${e.javaClass.simpleName}: ${e.message}"
            tmp.delete()
            return null
        } finally {
            conn?.disconnect()
        }
    }

    fun clearCache() {
        val dir = File(context.cacheDir, "update_apk")
        val files = dir.listFiles() ?: return
        var deleted = 0
        for (f in files) {
            if (f.delete()) {
                deleted++
            }
        }
        Log.i(TAG, "done, 清理更新缓存, deletedCount: $deleted")
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 30000
        conn.instanceFollowRedirects = true
        return conn
    }

    companion object {
        private const val TAG = "rotate"
    }
}