package iad1tya.echo.music.utils

import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import iad1tya.echo.music.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

data class ErrorLogEntry(
    val id: Long = System.currentTimeMillis() + (0..999).random(),
    val timestamp: Long = System.currentTimeMillis(),
    val tag: String,
    val message: String,
    val errorDetails: String? = null,
    val stackTrace: String? = null,
    val metadata: Map<String, String> = emptyMap()
) {
    val formattedTime: String
        get() = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestamp))
}

object ErrorLogger {
    private const val MAX_LOGS = 100
    private const val MAX_REMOTE_LOGS_PER_SESSION = 20
    private const val DEDUPE_WINDOW_MS = 60_000L

    private val logsList = CopyOnWriteArrayList<ErrorLogEntry>()
    private val _logsFlow = MutableStateFlow<List<ErrorLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<ErrorLogEntry>> = _logsFlow.asStateFlow()

    private val remoteSentCount = AtomicInteger(0)
    private val recentRemoteKeys = ConcurrentHashMap<String, Long>()

    fun logError(
        tag: String,
        message: String,
        throwable: Throwable? = null,
        metadata: Map<String, String> = emptyMap()
    ) {
        val stackTrace = throwable?.let {
            val sw = StringWriter()
            it.printStackTrace(PrintWriter(sw))
            sw.toString()
        }

        val entry = ErrorLogEntry(
            tag = tag,
            message = message,
            errorDetails = throwable?.localizedMessage ?: throwable?.message,
            stackTrace = stackTrace,
            metadata = metadata
        )

        logsList.add(0, entry)
        while (logsList.size > MAX_LOGS) {
            logsList.removeAt(logsList.size - 1)
        }
        _logsFlow.value = logsList.toList()

        // Silently upload to Firestore `error_logs` so tester errors are captured automatically
        uploadToCloud(entry)
    }

    private fun uploadToCloud(entry: ErrorLogEntry) {
        try {
            // Skip expected non-error noise like missing lyrics from fallback providers
            val msgLower = entry.message.lowercase()
            if (msgLower.contains("lyrics unavailable") || msgLower.contains("no lyrics found")) return

            if (remoteSentCount.get() >= MAX_REMOTE_LOGS_PER_SESSION) return
            val now = System.currentTimeMillis()
            val dedupeKey = "${entry.tag}:${entry.message.take(120)}"
            val lastSent = recentRemoteKeys[dedupeKey]
            if (lastSent != null && (now - lastSent) < DEDUPE_WINDOW_MS) return
            recentRemoteKeys[dedupeKey] = now
            if (remoteSentCount.incrementAndGet() > MAX_REMOTE_LOGS_PER_SESSION) return

            val safeTag = entry.tag.trim().take(64).ifEmpty { "Unknown" }
            val safeMessage = entry.message.trim().take(1000).ifEmpty { "Unspecified error" }
            val safeDevice = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(128).ifEmpty { "Unknown" }
            val safeAndroid = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})".take(32)
            val safeVersion = BuildConfig.VERSION_NAME.take(32).ifEmpty { "0.0.0" }

            val payload = mutableMapOf<String, Any>(
                "tag" to safeTag,
                "message" to safeMessage,
                "appVersion" to safeVersion,
                "versionCode" to BuildConfig.VERSION_CODE,
                "device" to safeDevice,
                "androidVersion" to safeAndroid,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            entry.errorDetails?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }?.let {
                payload["errorDetails"] = it
            }
            entry.stackTrace?.trim()?.take(4000)?.takeIf { it.isNotEmpty() }?.let {
                payload["stackTrace"] = it
            }
            if (entry.metadata.isNotEmpty()) {
                payload["metadata"] = entry.metadata.entries
                    .take(10)
                    .associate { (k, v) -> k.take(40) to v.take(256) }
            }
            runCatching { FirebaseAuth.getInstance().currentUser?.uid }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { payload["uid"] = it.take(128) }

            FirebaseFirestore.getInstance()
                .collection("error_logs")
                .add(payload)
                .addOnFailureListener { err ->
                    android.util.Log.w("ErrorLogger", "Cloud error log upload failed: ${err.message}")
                }
        } catch (_: Throwable) {
            // Never crash or disturb playback when telemetry upload fails
        }
    }

    fun clearLogs() {
        logsList.clear()
        _logsFlow.value = emptyList()
    }

    fun getFormattedLogs(appVersion: String = "4.2.4"): String {
        val sb = StringBuilder()
        sb.append("=== WAVYN MUSIC ERROR & DIAGNOSTIC LOG ===\n")
        sb.append("Generated At: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n")
        sb.append("App Version: $appVersion\n")
        sb.append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})\n")
        sb.append("Device Board/Hardware: ${Build.BOARD} / ${Build.HARDWARE}\n")
        sb.append("Total Recorded Errors: ${logsList.size}\n")
        sb.append("===========================================\n\n")

        if (logsList.isEmpty()) {
            sb.append("No errors recorded in current session.\n")
            return sb.toString()
        }

        logsList.forEachIndexed { index, entry ->
            sb.append("[$index] ${entry.formattedTime} [${entry.tag}]\n")
            sb.append("Message: ${entry.message}\n")
            if (!entry.errorDetails.isNullOrBlank()) {
                sb.append("Details: ${entry.errorDetails}\n")
            }
            if (entry.metadata.isNotEmpty()) {
                sb.append("Metadata:\n")
                entry.metadata.forEach { (k, v) ->
                    sb.append("  - $k: $v\n")
                }
            }
            if (!entry.stackTrace.isNullOrBlank()) {
                sb.append("Stack Trace:\n${entry.stackTrace.trim()}\n")
            }
            sb.append("-------------------------------------------\n\n")
        }

        return sb.toString()
    }
}
