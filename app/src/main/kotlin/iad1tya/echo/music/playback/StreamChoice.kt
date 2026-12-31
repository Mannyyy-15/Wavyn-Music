package iad1tya.echo.music.playback

/**
 * Sticky per-`videoId` pin remembering which stream/container is currently serving a track.
 *
 * Continuation fetches, seeks past buffer, and resumes all re-enter the resolver. Without pinning
 * the active choice, a continuation could switch containers (e.g. WebM/Opus -> M4A/AAC) mid-cache
 * entry and corrupt extraction.
 *
 * Pure JVM (no Android framework dependencies) with injectable [nowMs] for unit tests.
 */
object StreamChoice {
    const val TTL_MS: Long = 15 * 60_000L
    const val REFUSAL_TTL_MS: Long = 10 * 60_000L
    const val MAX_REMEMBERED: Int = 32

    data class Choice(
        val url: String,
        val mimeType: String,
        val itag: Int?,
        val clientName: String?,
        val substituted: Boolean,
        val savedAtMs: Long,
    )

    private val lock = Any()

    private val chosen = object : LinkedHashMap<String, Choice>(
        MAX_REMEMBERED + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Choice>?): Boolean =
            size > MAX_REMEMBERED
    }

    private val refusedSubstitutes = object : LinkedHashMap<String, Long>(
        MAX_REMEMBERED + 1,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > MAX_REMEMBERED
    }

    /** Returns the active pinned [Choice] for [videoId], or `null` if absent or expired. */
    fun of(videoId: String, nowMs: Long = System.currentTimeMillis()): Choice? {
        if (videoId.isBlank()) return null
        return synchronized(lock) {
            val entry = chosen[videoId] ?: return@synchronized null
            if (isExpired(entry.savedAtMs, nowMs, TTL_MS)) {
                chosen.remove(videoId)
                return@synchronized null
            }
            entry
        }
    }

    /** Records [url] and its container metadata as the pinned stream for [videoId]. */
    fun remember(
        videoId: String,
        url: String,
        mimeType: String,
        itag: Int? = null,
        clientName: String? = null,
        substituted: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        if (videoId.isBlank() || url.isBlank()) return
        synchronized(lock) {
            chosen.entries.removeIf { isExpired(it.value.savedAtMs, nowMs, TTL_MS) }
            chosen[videoId] = Choice(
                url = url,
                mimeType = mimeType,
                itag = itag,
                clientName = clientName,
                substituted = substituted,
                savedAtMs = nowMs,
            )
        }
    }

    /** Whether the current non-expired choice for [videoId] came from a substitute source. */
    fun isSubstitute(videoId: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        of(videoId, nowMs)?.substituted == true

    /** Releases the pinned stream for [videoId] so subsequent resolves start fresh. */
    fun forget(videoId: String) {
        if (videoId.isBlank()) return
        synchronized(lock) {
            chosen.remove(videoId)
        }
    }

    /** Blocks substitute sources for [videoId] for [REFUSAL_TTL_MS]. */
    fun refuseSubstitutes(videoId: String, nowMs: Long = System.currentTimeMillis()) {
        if (videoId.isBlank()) return
        synchronized(lock) {
            refusedSubstitutes.entries.removeIf { isExpired(it.value, nowMs, REFUSAL_TTL_MS) }
            refusedSubstitutes[videoId] = nowMs
        }
    }

    /** Whether substitute sources are currently in cooldown for [videoId]. */
    fun substitutesRefused(videoId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (videoId.isBlank()) return false
        return synchronized(lock) {
            val refusedAt = refusedSubstitutes[videoId] ?: return@synchronized false
            if (isExpired(refusedAt, nowMs, REFUSAL_TTL_MS)) {
                refusedSubstitutes.remove(videoId)
                return@synchronized false
            }
            true
        }
    }

    /** Clears all pinned choices and substitute refusal cooldowns. */
    fun clear() {
        synchronized(lock) {
            chosen.clear()
            refusedSubstitutes.clear()
        }
    }

    private fun isExpired(savedAtMs: Long, nowMs: Long, ttlMs: Long): Boolean =
        nowMs - savedAtMs > ttlMs
}
