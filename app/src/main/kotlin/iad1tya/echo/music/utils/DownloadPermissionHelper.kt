package iad1tya.echo.music.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object DownloadPermissionHelper {
    fun requiredDownloadPermissions(): Array<String> =
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                arrayOf(Manifest.permission.POST_NOTIFICATIONS)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                emptyArray()
            }
            else -> {
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

    fun hasRequiredPermissions(context: Context): Boolean =
        requiredDownloadPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun getExplanationText(): String =
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                "Allow notifications so Wavyn Music can show download progress and completion status while saving songs for offline playback. Songs are stored in app-private storage, so no storage permission is needed."
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                "No extra permission is needed to download songs. Offline tracks are saved directly in Wavyn Music's app-private storage."
            }
            else -> {
                "Allow storage permission so Wavyn Music can save downloaded songs to your device for offline playback."
            }
        }
}
