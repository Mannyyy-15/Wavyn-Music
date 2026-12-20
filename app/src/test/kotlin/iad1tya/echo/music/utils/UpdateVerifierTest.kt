package iad1tya.echo.music.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempFile

class UpdateVerifierTest {

    @Test
    fun isAllowedDownloadUrl_acceptsGitHubHttpsOnly() {
        assertTrue(
            UpdateVerifier.isAllowedDownloadUrl(
                "https://github.com/Mannyyy-15/Wavyn-Music/releases/download/v4.5.9/app.apk"
            )
        )
        assertTrue(
            UpdateVerifier.isAllowedDownloadUrl(
                "https://objects.githubusercontent.com/github-production-release-asset/app.apk"
            )
        )
        assertFalse(
            UpdateVerifier.isAllowedDownloadUrl(
                "http://github.com/Mannyyy-15/Wavyn-Music/releases/download/v4.5.9/app.apk"
            )
        )
        assertFalse(
            UpdateVerifier.isAllowedDownloadUrl(
                "https://evil-github.com/app.apk"
            )
        )
        assertFalse(UpdateVerifier.isAllowedDownloadUrl("not-a-url"))
    }

    @Test
    fun normalizeDigest_acceptsValidSha256Only() {
        val valid = "a".repeat(64)
        assertEquals(valid, UpdateVerifier.normalizeDigest("sha256:$valid"))
        assertEquals(valid, UpdateVerifier.normalizeDigest("  SHA256:${valid.uppercase()}  "))
        assertNull(UpdateVerifier.normalizeDigest(null))
        assertNull(UpdateVerifier.normalizeDigest(""))
        assertNull(UpdateVerifier.normalizeDigest("sha256:short"))
        assertNull(UpdateVerifier.normalizeDigest("z".repeat(64)))
    }

    @Test
    fun verifyHash_matchesActualSha256AndRejectsMismatch() {
        val file: File = createTempFile("wavyn-hash-test").toFile()
        try {
            file.writeText("wavyn")
            val actual = UpdateVerifier.sha256Hex(file)
            assertEquals(64, actual.length)
            assertTrue(UpdateVerifier.verifyHash(file, "sha256:$actual"))
            assertTrue(UpdateVerifier.verifyHash(file, null))
            assertFalse(UpdateVerifier.verifyHash(file, "0".repeat(64)))
        } finally {
            file.delete()
        }
    }
}
