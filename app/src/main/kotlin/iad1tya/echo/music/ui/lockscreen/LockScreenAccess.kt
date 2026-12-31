package iad1tya.echo.music.ui.lockscreen

import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Checks the system permissions required before [LockScreenActivity] can appear
 * over the keyguard from the playback service, and opens the next missing
 * system settings screen.
 *
 * - **Display over other apps (`SYSTEM_ALERT_WINDOW`)**: required on Android 10+
 *   so the playback service can launch the lock screen player activity from the
 *   background when the screen turns off.
 * - **MIUI / HyperOS private app-ops**: "Show on lock screen" (10020) and
 *   "Display pop-up windows while running in the background" (10021).
 */
object LockScreenAccess {

    private const val MIUI_OP_SHOW_WHEN_LOCKED = 10020
    private const val MIUI_OP_BACKGROUND_START = 10021

    /** Whether every required switch for the lock screen player is allowed. */
    fun granted(context: Context): Boolean = canDrawOverlays(context) && miuiAllows(context)

    fun canDrawOverlays(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

    /** Opens the settings page for the first missing permission. */
    fun openNextMissing(context: Context) {
        when {
            !canDrawOverlays(context) -> open(
                context,
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
            !miuiAllows(context) -> openMiuiPermissions(context)
        }
    }

    private val isMiui: Boolean by lazy {
        val maker = Build.MANUFACTURER.lowercase()
        maker == "xiaomi" ||
            maker == "redmi" ||
            maker == "poco" ||
            !systemProperty("ro.miui.ui.version.name").isNullOrBlank()
    }

    private fun miuiAllows(context: Context): Boolean =
        !isMiui || (
            miuiOpAllowed(context, MIUI_OP_SHOW_WHEN_LOCKED) &&
                miuiOpAllowed(context, MIUI_OP_BACKGROUND_START)
            )

    private fun miuiOpAllowed(context: Context, op: Int): Boolean = try {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val check = AppOpsManager::class.java.getMethod(
            "checkOpNoThrow",
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType,
            String::class.java,
        )
        check.invoke(ops, op, Process.myUid(), context.packageName) as Int == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) {
        // ROMs that hide the private op are treated as allowed so Settings doesn't stall.
        true
    }

    private fun openMiuiPermissions(context: Context) {
        val pkg = context.packageName
        val editors = listOf(
            "com.miui.permcenter.permissions.PermissionsEditorActivity",
            "com.miui.permcenter.permissions.AppPermissionsEditorActivity",
        ).map { page ->
            Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", page)
                .putExtra("extra_pkgname", pkg)
        }
        val appInfo = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", pkg, null),
        )
        for (intent in editors + appInfo) {
            if (open(context, intent)) return
        }
    }

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun systemProperty(name: String): String? = runCatching {
        Class.forName("android.os.SystemProperties")
            .getMethod("get", String::class.java)
            .invoke(null, name) as? String
    }.getOrNull()
}
