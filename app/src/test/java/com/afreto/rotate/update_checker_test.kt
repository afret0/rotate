package com.afreto.rotate

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    private fun dirJson(vararg entries: Triple<String, String, Long>): JSONObject {
        val paths = JSONArray()
        for ((type, name, size) in entries) {
            paths.put(JSONObject().put("path_type", type).put("name", name).put("size", size))
        }
        return JSONObject().put("paths", paths)
    }

    @Test
    fun versionCompare() {
        assertTrue(UpdateChecker.compareVersions("1.0.10", "1.0.9") > 0)
        assertTrue(UpdateChecker.compareVersions("1.1.0", "1.0.99") > 0)
        assertTrue(UpdateChecker.compareVersions("v2.0.0", "1.9.9") > 0)
        assertEquals(0, UpdateChecker.compareVersions("1.0.0", "v1.0.0"))
        assertEquals(0, UpdateChecker.compareVersions("bad", "1.0.0"))
    }

    @Test
    fun shouldUpdateRespectsSkip() {
        assertTrue(UpdateChecker.shouldUpdate("1.0.0", "1.0.1", null))
        assertFalse(UpdateChecker.shouldUpdate("1.0.0", "1.0.1", "1.0.1"))
        assertTrue(UpdateChecker.shouldUpdate("1.0.0", "1.0.2", "1.0.1"))
        assertFalse(UpdateChecker.shouldUpdate("1.0.1", "1.0.1", null))
        assertFalse(UpdateChecker.shouldUpdate("1.0.2", "1.0.1", null))
        assertFalse(UpdateChecker.shouldUpdate("bad", "1.0.1", null))
    }

    @Test
    fun pickBestVersionIgnoresNonVersionDirs() {
        val root = dirJson(
            Triple("Dir", "1.0.9", 0),
            Triple("Dir", "1.0.10", 0),
            Triple("Dir", "gadou", 0),
            Triple("File", "latest.json", 10))
        assertEquals("1.0.10", UpdateChecker.pickBestVersion(root))
        assertNull(UpdateChecker.pickBestVersion(dirJson(Triple("Dir", "gadou", 0))))
    }

    @Test
    fun mirrorReleaseRequiresShaSidecar() {
        val dir = dirJson(
            Triple("File", "rotate_1.0.1.apk", 100),
            Triple("File", "rotate_1.0.1.apk.sha256", 64))
        val release = UpdateChecker.parseMirrorRelease("1.0.1", dir)
        assertEquals("1.0.1", release?.version)
        assertEquals(1, release?.assets?.size)
        assertEquals(
            "${UpdateChecker.MIRROR_BASE}/1.0.1/rotate_1.0.1.apk",
            release?.apk()?.url)
        assertNull(UpdateChecker.parseMirrorRelease("1.0.1", dirJson(Triple("File", "rotate_1.0.1.apk", 100))))
        assertNull(UpdateChecker.parseMirrorRelease("1.0.1", dirJson(Triple("File", "rotate_1.0.1.apk", 0))))
        assertNull(UpdateChecker.parseMirrorRelease("bad", dir))
    }

    @Test
    fun githubReleaseRequiresShaSidecar() {
        val assets = JSONArray()
            .put(JSONObject()
                .put("name", "rotate_1.0.2.apk")
                .put("size", 200)
                .put("browser_download_url", "https://github.com/afret0/rotate/releases/download/v1.0.2/rotate_1.0.2.apk"))
            .put(JSONObject().put("name", "rotate_1.0.2.apk.sha256").put("size", 64))
        val json = JSONObject().put("tag_name", "v1.0.2").put("html_url", "https://github.com/afret0/rotate/releases/tag/v1.0.2").put("assets", assets)
        val release = UpdateChecker.parseGithubRelease(json)
        assertEquals("1.0.2", release?.version)
        assertEquals(200L, release?.apk()?.size)
        val noSidecar = JSONObject().put("tag_name", "v1.0.2").put("assets", JSONArray()
            .put(JSONObject().put("name", "rotate_1.0.2.apk").put("size", 200).put("browser_download_url", "https://x/y.apk")))
        assertNull(UpdateChecker.parseGithubRelease(noSidecar))
        assertNull(UpdateChecker.parseGithubRelease(JSONObject().put("tag_name", "nightly")))
    }
}