package iad1tya.echo.music.utils

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.security.MessageDigest

/**
 * Checks that an in-app update APK is safe to install:
 * - the download URL must be HTTPS and point to GitHub,
 * - the file hash must match the digest published in the GitHub release (when present),
 * - the APK must be signed with the same signing certificate as the installed app.
 */
object UpdateVerifier {
    private const val GITHUB_HOST = "github.com"

    fun isAllowedDownloadUrl(url: String): Boolean {
        return try {
            val parsed = url.toHttpUrl()
            if (!parsed.isHttps) return false
            val host = parsed.host.lowercase()
            host == GITHUB_HOST || host.endsWith(".githubusercontent.com")
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeDigest(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val value = raw.trim().removePrefix("sha256:").lowercase()
        return value.takeIf { digest ->
            digest.length == 64 && digest.all { it in '0'..'9' || it in 'a'..'f' }
        }
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    /**
     * Returns true when the file matches the expected SHA-256 digest.
     * If the release does not publish a digest, returns true and lets the
     * APK signature check block tampered files.
     */
    fun verifyHash(file: File, expectedDigest: String?): Boolean {
        val expected = normalizeDigest(expectedDigest) ?: return true
        return sha256Hex(file).equals(expected, ignoreCase = true)
    }

    /**
     * Checks that the downloaded APK has the same package name and the same
     * signing certificate(s) as the currently installed app.
     */
    fun verifyApkSignature(context: Context, apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val archiveInfo = packageArchiveInfo(pm, apkFile) ?: return false
            val ownPackage = context.packageName
            val expectedPackage = ownPackage.removeSuffix(".debug")
            if (archiveInfo.packageName != ownPackage && archiveInfo.packageName != expectedPackage) {
                return false
            }
            val archiveCerts = signingCertificates(archiveInfo) ?: return false
            val installedInfo = packageInfo(pm, ownPackage) ?: return false
            val installedCerts = signingCertificates(installedInfo) ?: return false
            archiveCerts.isNotEmpty() && archiveCerts == installedCerts
        } catch (_: Exception) {
            false
        }
    }

    private fun packageArchiveInfo(pm: PackageManager, apkFile: File): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
        }

    private fun packageInfo(pm: PackageManager, packageName: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
        }

    private fun signingCertificates(info: PackageInfo): Set<String>? {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures
            ?.map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHex() }
            ?.toSet()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
