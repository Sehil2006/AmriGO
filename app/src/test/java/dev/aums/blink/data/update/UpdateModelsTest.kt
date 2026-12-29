package dev.aums.blink.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateModelsTest {

    @Test
    fun isNewer_comparesSemanticVersionParts() {
        assertTrue(UpdateVersion.isNewer("0.6.13", "0.6.12"))
        assertTrue(UpdateVersion.isNewer("v0.6.13", "0.6.12"))
        assertTrue(UpdateVersion.isNewer("0.6.10", "0.6.9"))
        assertTrue(UpdateVersion.isNewer("0.7.0", "0.6.99"))
        assertTrue(UpdateVersion.isNewer("1.0.0", "0.9.9"))
        assertTrue(UpdateVersion.isNewer("0.6.12.1", "0.6.12"))
        assertFalse(UpdateVersion.isNewer("0.6.12", "0.6.12"))
        assertFalse(UpdateVersion.isNewer("v0.6.12", "0.6.12"))
        assertFalse(UpdateVersion.isNewer("0.6.9", "0.6.12"))
        assertFalse(UpdateVersion.isNewer("0.5.99", "0.6.12"))
    }

    @Test
    fun normalize_stripsPrefixAndPreReleaseSuffix() {
        assertEquals("0.6.13", UpdateVersion.normalize("v0.6.13"))
        assertEquals("0.6.13", UpdateVersion.normalize("  V0.6.13  "))
        assertEquals("0.6.13", UpdateVersion.normalize("0.6.13-beta.1"))
    }

    @Test
    fun parse_readsReleaseAndPicksApkAsset() {
        val json = """
            {
              "tag_name": "v0.6.13",
              "name": "AmriGO v0.6.13",
              "body": "Signed release APK.\n- Bug fixes",
              "published_at": "2026-12-23T12:00:00Z",
              "html_url": "https://github.com/Sehil2006/AmriGO/releases/tag/v0.6.13",
              "assets": [
                {
                  "name": "app-release.apk.sha256",
                  "url": "https://api.github.com/repos/Sehil2006/AmriGO/releases/assets/1",
                  "size": 120
                },
                {
                  "name": "app-release.apk",
                  "url": "https://api.github.com/repos/Sehil2006/AmriGO/releases/assets/2",
                  "browser_download_url": "https://github.com/Sehil2006/AmriGO/releases/download/v0.6.13/app-release.apk",
                  "size": 2345678
                }
              ]
            }
        """.trimIndent()
        val release = UpdateReleaseParser.parse(json)!!
        assertEquals("v0.6.13", release.tagName)
        assertEquals("0.6.13", release.versionName)
        assertEquals("AmriGO v0.6.13", release.title)
        assertTrue(release.notes.startsWith("Signed release APK."))
        assertEquals(
            "https://api.github.com/repos/Sehil2006/AmriGO/releases/assets/2",
            release.apkUrl,
        )
        assertEquals("app-release.apk", release.apkName)
        assertEquals(2345678L, release.apkSizeBytes)
        assertEquals("2026-12-23T12:00:00Z", release.publishedAt)
    }

    @Test
    fun parse_fallsBackToBrowserDownloadUrl() {
        val json = """
            {
              "tag_name": "0.6.14",
              "assets": [
                {
                  "name": "AmriGO.apk",
                  "browser_download_url": "https://github.com/Sehil2006/AmriGO/releases/download/0.6.14/AmriGO.apk",
                  "size": 100
                }
              ]
            }
        """.trimIndent()
        val release = UpdateReleaseParser.parse(json)!!
        assertEquals("0.6.14", release.versionName)
        assertEquals(
            "https://github.com/Sehil2006/AmriGO/releases/download/0.6.14/AmriGO.apk",
            release.apkUrl,
        )
        assertEquals("0.6.14", release.title)
    }

    @Test
    fun parse_rejectsMissingTagOrApk() {
        assertNull(UpdateReleaseParser.parse("not json"))
        assertNull(UpdateReleaseParser.parse("""{"assets":[]}"""))
        assertNull(
            UpdateReleaseParser.parse(
                """{"tag_name":"v0.6.13","assets":[{"name":"checksums.txt","url":"https://example.com/x"}]}""",
            ),
        )
    }

    @Test
    fun parse_readsAssetSha256Digest() {
        val json = """
            {
              "tag_name": "v0.6.38",
              "assets": [
                {
                  "name": "AmriGO-v0.6.38.apk",
                  "url": "https://api.github.com/repos/Sehil2006/AmriGO/releases/assets/9",
                  "size": 2466022,
                  "digest": "sha256:DB9BB0F0650F9CA02DA62E23C96F575A1B4E5C3F5FD2578E999BA6628FF66431"
                }
              ]
            }
        """.trimIndent()
        val release = UpdateReleaseParser.parse(json)!!
        assertEquals(
            "db9bb0f0650f9ca02da62e23c96f575a1b4e5c3f5fd2578e999ba6628ff66431",
            release.apkSha256,
        )
    }

    @Test
    fun parse_missingOrMalformedDigestIsNull() {
        val json = """
            {
              "tag_name": "v0.6.38",
              "assets": [
                {
                  "name": "AmriGO.apk",
                  "url": "https://api.github.com/repos/Sehil2006/AmriGO/releases/assets/9",
                  "digest": "sha256:nothex"
                }
              ]
            }
        """.trimIndent()
        assertNull(UpdateReleaseParser.parse(json)!!.apkSha256)
    }

    @Test
    fun formatApkSize_formatsMegabytesAndKilobytes() {
        assertEquals("2.2 MB", formatApkSize(2_307_989L))
        assertEquals("0.5 MB", formatApkSize(500_000L))
        assertEquals("48 KB", formatApkSize(50_000L))
        assertNull(formatApkSize(null))
        assertNull(formatApkSize(0L))
    }

    @Test
    fun parse_rejectsNonGitHubOrNonHttpsAssetUrls() {
        val json = """
            {
              "tag_name": "v0.7.3",
              "assets": [
                {
                  "name": "AmriGO.apk",
                  "url": "https://evil.example/AmriGO.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(UpdateReleaseParser.parse(json))

        val httpJson = """
            {
              "tag_name": "v0.7.3",
              "assets": [
                {
                  "name": "AmriGO.apk",
                  "url": "http://api.github.com/repos/Sehil2006/AmriGO/releases/assets/1"
                }
              ]
            }
        """.trimIndent()
        assertNull(UpdateReleaseParser.parse(httpJson))
    }

}
