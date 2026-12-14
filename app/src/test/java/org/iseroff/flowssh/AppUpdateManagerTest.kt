package org.iseroff.flowssh

import org.iseroff.flowssh.data.updater.ReleaseJsonParser
import org.iseroff.flowssh.data.updater.SemanticVersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `semantic version comparator handles prefix, numeric segments, and pre-release tags`() {
        assertTrue(SemanticVersionComparator.isNewerVersion("0.3.1", "v0.4.0"))
        assertTrue(SemanticVersionComparator.isNewerVersion("0.3.1", "0.4.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("0.4.0", "0.4.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("0.4.0", "v0.4.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("0.4.1", "v0.4.0"))

        // Pre-release vs stable
        assertTrue(SemanticVersionComparator.isNewerVersion("0.4.0-dev", "v0.4.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("0.4.0", "v0.4.0-dev"))

        // Multi-digit minor versions
        assertTrue(SemanticVersionComparator.isNewerVersion("0.9.9", "v0.10.0"))
        assertFalse(SemanticVersionComparator.isNewerVersion("0.10.0", "v0.9.9"))
    }

    @Test
    fun `release json parser extracts tag, notes, url, and first apk asset`() {
        val sampleJson = """
            {
              "tag_name": "v0.4.0",
              "html_url": "https://github.com/iseroff/FlowSSH/releases/tag/v0.4.0",
              "body": "### Что нового\n- Диагностика и логи\n- Самообновление",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 256,
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "FlowSSH-v0.4.0.apk",
                  "size": 12451840,
                  "browser_download_url": "https://github.com/iseroff/FlowSSH/releases/download/v0.4.0/FlowSSH-v0.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = ReleaseJsonParser.parseLatestRelease(sampleJson)
        assertEquals("v0.4.0", release.tagName)
        assertEquals("0.4.0", release.normalizedVersion)
        assertEquals("https://github.com/iseroff/FlowSSH/releases/tag/v0.4.0", release.htmlUrl)
        assertTrue(release.releaseNotes.contains("Диагностика и логи"))
        assertEquals(
            "https://github.com/iseroff/FlowSSH/releases/download/v0.4.0/FlowSSH-v0.4.0.apk",
            release.apkDownloadUrl
        )
        assertEquals(12451840L, release.apkSizeBytes)
    }

    @Test
    fun `release json parser returns null apk url when no apk asset exists`() {
        val sampleJson = """
            {
              "tag_name": "v0.4.0",
              "html_url": "https://github.com/iseroff/FlowSSH/releases/tag/v0.4.0",
              "body": "Notes",
              "assets": [
                {
                  "name": "source.zip",
                  "size": 1000,
                  "browser_download_url": "https://example.com/source.zip"
                }
              ]
            }
        """.trimIndent()

        val release = ReleaseJsonParser.parseLatestRelease(sampleJson)
        assertNull(release.apkDownloadUrl)
        assertEquals(0L, release.apkSizeBytes)
    }
}
