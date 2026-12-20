package iad1tya.echo.music.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class UpdateManagerTest {

    @Test
    fun isNewerVersion_detectsMajorMinorPatch() {
        assertTrue(UpdateManager.isNewerVersion("4.5.8", "4.5.9"))
        assertTrue(UpdateManager.isNewerVersion("4.5.9", "4.6.0"))
        assertTrue(UpdateManager.isNewerVersion("4.9.9", "5.0.0"))
        assertTrue(UpdateManager.isNewerVersion("4.5.9", "4.5.10"))
    }

    @Test
    fun isNewerVersion_handlesEqualAndOlder() {
        assertFalse(UpdateManager.isNewerVersion("4.5.9", "4.5.9"))
        assertFalse(UpdateManager.isNewerVersion("4.5.10", "4.5.9"))
        assertFalse(UpdateManager.isNewerVersion("5.0.0", "4.9.9"))
    }

    @Test
    fun isNewerVersion_handlesDifferentSegmentLengthsAndSuffixes() {
        assertTrue(UpdateManager.isNewerVersion("4.5", "4.5.1"))
        assertFalse(UpdateManager.isNewerVersion("4.5.0", "4.5"))
        assertTrue(UpdateManager.isNewerVersion("4.5.8-beta1", "4.5.9"))
    }

    @Test
    fun parseReleaseNotes_stripsMarkdownHeadersBulletsAndEmphasis() {
        val body = """
            # Wavyn Music v4.5.9

            ### What's New
            - **Party page**: cleaner `Listen Together` UI
            * *Faster* loading
            -
        """.trimIndent()

        val notes = UpdateManager.parseReleaseNotes(body)

        assertEquals(
            listOf(
                "Party page: cleaner Listen Together UI",
                "Faster loading",
            ),
            notes,
        )
    }

    @Test
    fun pruneOldApks_deletesOnlyStaleWavynApkFiles() {
        val dir = createTempDirectory("wavyn-update-test").toFile()
        try {
            val oldApk = File(dir, "Wavyn-Music-v4.5.7.apk").apply { writeText("old") }
            val oldTmp = File(dir, "Wavyn-Music-v4.5.8.apk.tmp").apply { writeText("tmp") }
            val keepApk = File(dir, "Wavyn-Music-v4.5.9.apk").apply { writeText("new") }
            val unrelated = File(dir, "other-file.apk").apply { writeText("keep") }

            UpdateManager.pruneOldApks(dir, keepApk)

            assertFalse(oldApk.exists())
            assertFalse(oldTmp.exists())
            assertTrue(keepApk.exists())
            assertTrue(unrelated.exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
