package com.afreto.rotate

import org.json.JSONObject

data class UpdateAsset(val name: String, val url: String, val size: Long)

data class UpdateRelease(val version: String, val pageUrl: String, val assets: List<UpdateAsset>) {
    fun apk(): UpdateAsset? = assets.firstOrNull { it.name.endsWith(".apk") }
}

object UpdateChecker {
    const val MIRROR_BASE = "https://webdav.kekeyuyin.com/updates/rotate"
    const val GITHUB_LATEST = "https://api.github.com/repos/afret0/rotate/releases/latest"

    fun parseVersionParts(version: String): List<Int>? {
        val v = if (version.startsWith("v")) version.substring(1) else version
        val parts = v.split(".")
        if (parts.size != 3) {
            return null
        }
        val nums = ArrayList<Int>()
        for (p in parts) {
            val n = p.toIntOrNull() ?: return null
            if (n < 0) {
                return null
            }
            nums.add(n)
        }
        return nums
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = parseVersionParts(a) ?: return 0
        val pb = parseVersionParts(b) ?: return 0
        for (i in 0..2) {
            if (pa[i] != pb[i]) {
                return pa[i].compareTo(pb[i])
            }
        }
        return 0
    }

    fun shouldUpdate(current: String, latest: String, skipped: String?): Boolean {
        if (parseVersionParts(current) == null || parseVersionParts(latest) == null) {
            return false
        }
        if (skipped != null && parseVersionParts(skipped) != null && compareVersions(latest, skipped) == 0) {
            return false
        }
        return compareVersions(latest, current) > 0
    }

    fun mirrorPaths(json: JSONObject): List<JSONObject> {
        val arr = json.optJSONArray("paths") ?: return emptyList()
        val out = ArrayList<JSONObject>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            out.add(item)
        }
        return out
    }

    fun pickBestVersion(root: JSONObject): String? {
        var best: String? = null
        for (p in mirrorPaths(root)) {
            if (p.optString("path_type") != "Dir") {
                continue
            }
            val name = p.optString("name")
            if (parseVersionParts(name) == null) {
                continue
            }
            if (best == null || compareVersions(name, best!!) > 0) {
                best = name
            }
        }
        return best
    }

    fun parseMirrorRelease(version: String, dir: JSONObject): UpdateRelease? {
        if (parseVersionParts(version) == null) {
            return null
        }
        val paths = mirrorPaths(dir)
        val sidecars = HashSet<String>()
        for (p in paths) {
            if (p.optString("path_type") == "File" && p.optString("name").endsWith(".sha256")) {
                sidecars.add(p.optString("name"))
            }
        }
        val assets = ArrayList<UpdateAsset>()
        for (p in paths) {
            if (p.optString("path_type") != "File") {
                continue
            }
            val name = p.optString("name")
            if (!name.startsWith("rotate_") || !name.endsWith(".apk")) {
                continue
            }
            if (!sidecars.contains("$name.sha256")) {
                continue
            }
            val size = p.optLong("size", 0L)
            if (size <= 0) {
                continue
            }
            assets.add(UpdateAsset(name, "$MIRROR_BASE/$version/$name", size))
        }
        if (assets.isEmpty()) {
            return null
        }
        return UpdateRelease(version, "$MIRROR_BASE/$version/", assets)
    }

    fun parseGithubRelease(json: JSONObject): UpdateRelease? {
        val tag = json.optString("tag_name")
        val version = if (tag.startsWith("v")) tag.substring(1) else tag
        if (parseVersionParts(version) == null) {
            return null
        }
        val arr = json.optJSONArray("assets") ?: return null
        val sidecars = HashSet<String>()
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            if (a.optString("name").endsWith(".sha256")) {
                sidecars.add(a.optString("name"))
            }
        }
        val assets = ArrayList<UpdateAsset>()
        for (i in 0 until arr.length()) {
            val a = arr.optJSONObject(i) ?: continue
            val name = a.optString("name")
            if (!name.startsWith("rotate_") || !name.endsWith(".apk")) {
                continue
            }
            if (!sidecars.contains("$name.sha256")) {
                continue
            }
            val size = a.optLong("size", 0L)
            val url = a.optString("browser_download_url")
            if (size <= 0 || url.isEmpty()) {
                continue
            }
            assets.add(UpdateAsset(name, url, size))
        }
        if (assets.isEmpty()) {
            return null
        }
        return UpdateRelease(version, json.optString("html_url"), assets)
    }
}