package com.powerpos.mobile.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateManagerTest {
    @Test fun comparesReleaseTagsAndVersionNamesNumerically() {
        assertTrue(UpdateManager.isNewerVersion("v2.1.1", "2.1.0"))
        assertTrue(UpdateManager.isNewerVersion("2.2.0", "2.1.99"))
        assertTrue(UpdateManager.isNewerVersion("v2.1.1", "2.1"))
        assertFalse(UpdateManager.isNewerVersion("v2.1.0", "2.1.0"))
        assertFalse(UpdateManager.isNewerVersion("v2.0.9", "2.1.0"))
        assertFalse(UpdateManager.isNewerVersion("nightly", "2.1.0"))
        assertEquals(0, UpdateManager.compareVersions("v2.1.0", "2.1"))
        assertEquals(listOf(2, 1, 1), UpdateManager.versionParts("v2.1.1-beta"))
    }

    @Test fun newerReleaseWithApkIsAvailable() {
        val json = """
            {
              "tag_name": "v2.1.1",
              "name": "PowerPOS Kotlin 2.1.1",
              "body": "Adds GitHub auto updates.\n- Checks at launch\n- Installs with Android package installer",
              "html_url": "https://github.com/powerplayx/PowerPOS-kotlin/releases/tag/v2.1.1",
              "published_at": "2027-01-01T12:00:00Z",
              "assets": [
                {"name": "PowerPOS-kotlin-2.1.1-debug.apk", "browser_download_url": "https://github.com/powerplayx/PowerPOS-kotlin/releases/download/v2.1.1/PowerPOS-kotlin-2.1.1-debug.apk", "size": 19500000},
                {"name": "source-code.zip", "browser_download_url": "https://github.com/powerplayx/PowerPOS-kotlin/archive/refs/tags/v2.1.1.zip", "size": 100}
              ]
            }
        """.trimIndent()
        val result = UpdateManager.parseRelease(json, "2.1.0")
        assertTrue(result is UpdateCheck.Available)
        val update = (result as UpdateCheck.Available).update
        assertEquals("v2.1.1", update.tagName)
        assertEquals("2.1.1", update.version)
        assertEquals("PowerPOS Kotlin 2.1.1", update.releaseName)
        assertEquals("PowerPOS-kotlin-2.1.1-debug.apk", update.asset.name)
        assertEquals(19_500_000L, update.asset.size)
        assertTrue(update.notes.contains("GitHub auto updates"))
        assertEquals("https://github.com/powerplayx/PowerPOS-kotlin/releases/tag/v2.1.1", update.htmlUrl)
    }

    @Test fun sameOrOlderReleaseReportsUpToDate() {
        val json = releaseJson(tag = "v2.1.0", apk = "PowerPOS-kotlin-2.1.0-debug.apk")
        assertTrue(UpdateManager.parseRelease(json, "2.1.0") is UpdateCheck.UpToDate)
        assertTrue(UpdateManager.parseRelease(releaseJson(tag = "v2.0.9", apk = "PowerPOS-kotlin-2.0.9.apk"), "2.1.0") is UpdateCheck.UpToDate)
    }

    @Test fun releaseWithoutApkIsUnavailable() {
        val json = releaseJson(tag = "v2.1.1", apk = null)
        val result = UpdateManager.parseRelease(json, "2.1.0")
        assertTrue(result is UpdateCheck.Unavailable)
        assertTrue((result as UpdateCheck.Unavailable).message.contains("APK"))
    }

    @Test fun insecureAssetUrlIsRejected() {
        val json = """
            {"tag_name":"v2.1.1","name":"x","body":"","html_url":"","published_at":"",
             "assets":[{"name":"PowerPOS.apk","browser_download_url":"http://example.com/PowerPOS.apk","size":100}]}
        """.trimIndent()
        val result = UpdateManager.parseRelease(json, "2.1.0")
        assertTrue(result is UpdateCheck.Unavailable)
        assertTrue((result as UpdateCheck.Unavailable).message.contains("HTTPS"))
    }

    @Test fun malformedReleaseIsReportedAsUnavailable() {
        assertTrue(UpdateManager.parseRelease("not json", "2.1.0") is UpdateCheck.Unavailable)
        assertTrue(UpdateManager.parseRelease("{}", "2.1.0") is UpdateCheck.Unavailable)
    }

    @Test fun assetSelectionPrefersPowerPosApkOverOtherDownloads() {
        val assets = listOf(
            UpdateAsset("notes.txt", "https://example.com/notes.txt", 10),
            UpdateAsset("other.apk", "https://example.com/other.apk", 20),
            UpdateAsset("PowerPOS-kotlin-2.1.1-debug.apk", "https://example.com/PowerPOS.apk", 30),
        )
        val selected = UpdateManager.selectApkAsset(assets)
        assertNotNull(selected)
        assertEquals("PowerPOS-kotlin-2.1.1-debug.apk", selected!!.name)
        assertEquals("other.apk", UpdateManager.selectApkAsset(assets.dropLast(1))!!.name)
        assertEquals(null, UpdateManager.selectApkAsset(assets.take(1)))
    }

    @Test fun formatsDownloadSizes() {
        assertEquals("18.6 MB", UpdateManager.formatBytes(19_500_000L))
        assertEquals("512 KB", UpdateManager.formatBytes(512L * 1024L))
        assertEquals("unknown size", UpdateManager.formatBytes(0L))
    }

    private fun releaseJson(tag: String, apk: String?): String {
        val asset = if (apk == null) "" else
            """{"name":"$apk","browser_download_url":"https://github.com/powerplayx/PowerPOS-kotlin/releases/download/$tag/$apk","size":1234}"""
        return """
            {"tag_name":"$tag","name":"PowerPOS Kotlin","body":"Notes","html_url":"https://github.com/powerplayx/PowerPOS-kotlin/releases/tag/$tag","published_at":"2027-01-01T00:00:00Z","assets":[$asset]}
        """.trimIndent()
    }
}
