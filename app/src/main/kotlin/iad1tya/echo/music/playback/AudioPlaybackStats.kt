package iad1tya.echo.music.playback

data class AudioPlaybackStats(
    val mediaId: String,
    val codec: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val clientName: String,
    val audioQuality: String,
    val isMetered: Boolean,
) {
    fun toDisplaySummary(): String = buildString {
        append("${codec.uppercase()} · ${bitrateKbps} kbps")
        if (sampleRateHz > 0) append(" · ${sampleRateHz / 1000.0} kHz")
        append(" · $clientName")
        append(if (isMetered) " (Mobile)" else " (Wi-Fi)")
    }
}
