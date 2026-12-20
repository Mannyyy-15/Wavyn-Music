package iad1tya.echo.music.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import iad1tya.echo.music.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val versionName: String,
    val downloadUrl: String?,
    val digest: String?,
    val releaseNotes: List<String>,
)

object UpdateManager {
    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/Mannyyy-15/Wavyn-Music/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/Mannyyy-15/Wavyn-Music/releases/latest"
    private const val USER_AGENT = "Wavyn-Music-App"
    const val MIN_VALID_APK_BYTES = 1024L * 1024L

    private val apiClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.MINUTES)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun getApkFile(context: Context, versionName: String): File {
        val downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        val sanitized = versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(downloadDir, "Wavyn-Music-v$sanitized.apk")
    }

    suspend fun fetchLatestRelease(): Result<ReleaseInfo> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()

            apiClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("HTTP ${response.code}")
                    )
                }

                val responseText = response.body?.string()
                    ?: return@withContext Result.failure(IOException("Empty response body"))

                val json = JSONObject(responseText)
                val tagName = json.getString("tag_name")
                val latestVersion = tagName.removePrefix("v")
                val body = json.optString("body", "")
                val assets = json.optJSONArray("assets")

                var apkDownloadUrl: String? = null
                var apkAssetDigest: String? = null
                if (assets != null) {
                    val arch = BuildConfig.ARCHITECTURE
                    val apkAssets = (0 until assets.length())
                        .map { assets.getJSONObject(it) }
                        .filter { it.optString("name", "").endsWith(".apk", ignoreCase = true) }

                    val matched = apkAssets.firstOrNull {
                        it.optString("name", "").contains(arch, ignoreCase = true)
                    } ?: apkAssets.firstOrNull {
                        it.optString("name", "").contains("universal", ignoreCase = true)
                    } ?: apkAssets.firstOrNull {
                        val name = it.optString("name", "")
                        !name.contains("arm", ignoreCase = true) && !name.contains("x86", ignoreCase = true)
                    } ?: apkAssets.firstOrNull()

                    apkDownloadUrl = matched?.optString("browser_download_url")?.takeIf { it.isNotBlank() }
                    apkAssetDigest = matched?.optString("digest")?.takeIf { it.isNotBlank() }
                }

                if (apkDownloadUrl != null && !UpdateVerifier.isAllowedDownloadUrl(apkDownloadUrl)) {
                    apkDownloadUrl = null
                    apkAssetDigest = null
                }

                val notes = parseReleaseNotes(body)

                Result.success(
                    ReleaseInfo(
                        versionName = latestVersion,
                        downloadUrl = apkDownloadUrl,
                        digest = apkAssetDigest,
                        releaseNotes = notes,
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    internal fun parseReleaseNotes(body: String): List<String> {
        return body.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line ->
                line.replace(Regex("^[*-]\\s+"), "")
                    .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                    .replace(Regex("\\*(.*?)\\*"), "$1")
                    .replace(Regex("`(.*?)`"), "$1")
            }
            .filter { it.isNotEmpty() && it != "-" && it != "*" }
    }

    fun isNewerVersion(current: String, latest: String): Boolean {
        return try {
            val numberRegex = Regex("\\d+")
            val currentParts = current.split(".").map {
                numberRegex.find(it)?.value?.toIntOrNull() ?: 0
            }
            val latestParts = latest.split(".").map {
                numberRegex.find(it)?.value?.toIntOrNull() ?: 0
            }
            val length = maxOf(currentParts.size, latestParts.size)
            for (i in 0 until length) {
                val c = currentParts.getOrElse(i) { 0 }
                val l = latestParts.getOrElse(i) { 0 }
                if (l > c) return true
                if (l < c) return false
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    internal fun pruneOldApks(downloadDir: File?, keepFile: File) {
        downloadDir?.listFiles { file ->
            file.isFile &&
                file.name.startsWith("Wavyn-Music-") &&
                (file.name.endsWith(".apk") || file.name.endsWith(".apk.tmp")) &&
                file.absolutePath != keepFile.absolutePath
        }?.forEach { stale ->
            runCatching { stale.delete() }
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        versionName: String,
        expectedDigest: String?,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!UpdateVerifier.isAllowedDownloadUrl(apkUrl)) {
            return@withContext Result.failure(
                SecurityException("Update URL is not trusted. Download was rejected.")
            )
        }

        val apkFile = getApkFile(context, versionName)
        val tempFile = File(apkFile.parentFile, "${apkFile.name}.tmp")
        pruneOldApks(apkFile.parentFile, apkFile)

        try {
            val request = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", USER_AGENT)
                .build()

            downloadClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("HTTP download error: ${response.code}")
                    )
                }

                val body = response.body
                    ?: return@withContext Result.failure(IOException("Empty response body"))

                val contentLength = body.contentLength()
                if (tempFile.exists()) tempFile.delete()
                if (apkFile.exists()) apkFile.delete()

                var lastReportedProgress = -1f
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(32768)
                        var bytesRead: Int
                        var totalBytesRead = 0L
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalBytesRead += bytesRead
                            if (contentLength > 0) {
                                val progress = (totalBytesRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                if (progress - lastReportedProgress >= 0.01f || progress >= 1f) {
                                    lastReportedProgress = progress
                                    withContext(Dispatchers.Main) {
                                        onProgress(progress)
                                    }
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (tempFile.length() < MIN_VALID_APK_BYTES) {
                val actualBytes = tempFile.length()
                tempFile.delete()
                return@withContext Result.failure(
                    IOException("Download incomplete (only $actualBytes bytes)")
                )
            }

            if (!UpdateVerifier.verifyHash(tempFile, expectedDigest)) {
                tempFile.delete()
                return@withContext Result.failure(
                    IOException("Update file hash does not match the release. Download was rejected.")
                )
            }

            if (!tempFile.renameTo(apkFile)) {
                tempFile.delete()
                return@withContext Result.failure(IOException("Could not save update file"))
            }

            Result.success(apkFile)
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            Result.failure(e)
        }
    }

    fun installApk(context: Context, file: File) {
        if (!file.exists() || file.length() < MIN_VALID_APK_BYTES) {
            Toast.makeText(
                context,
                "APK file is invalid or incomplete. Please re-download.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!UpdateVerifier.verifyApkSignature(context, file)) {
            file.delete()
            Toast.makeText(
                context,
                "Update file signature does not match this app. Download was rejected.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            Toast.makeText(
                context,
                "Please allow 'Install unknown apps' permission to install the update",
                Toast.LENGTH_LONG
            ).show()
            val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permissionIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.FileProvider",
            file
        )

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val resInfoList = context.packageManager.queryIntentActivities(
            installIntent,
            PackageManager.MATCH_DEFAULT_ONLY
        )
        for (resolveInfo in resInfoList) {
            context.grantUriPermission(
                resolveInfo.activityInfo.packageName,
                apkUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        try {
            context.startActivity(installIntent)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Cannot open package installer: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
