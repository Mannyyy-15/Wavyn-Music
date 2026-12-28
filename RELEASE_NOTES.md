# Wavyn Music v5.4.2

### Fixes & Automatic Cloud Error Logging

- **Automatic Silent Error Logging (`ErrorLogger.kt` → Firestore `error_logs`)**:
  - Automatically uploads errors (ExoPlayer/`Source error`, Spotify, crashes, etc.) directly to Firebase Firestore (`wavyn-music` → `error_logs`) with app version, device model, Android version, message, stack trace, and metadata — no user action needed.
  - Deduplicated (60s window), capped (20/session), works even when logged out, fails silently offline.
- **Fixed Intermittent `Source error` & Slow Start (`YTPlayerUtils.kt`, `MusicService.kt`)**:
  - Scoped failed-client backoff per `(videoId, clientKey)` with a short `2`-minute TTL (previously banned `ANDROID_MUSIC` / `IOS` globally for 10 minutes on any single 403/429).
  - Added `ERROR_CODE_IO_UNSPECIFIED` to silent stream recovery in `MusicService.onPlayerError()`.
- **Official Clean Audio over Music Videos with Dialogues (`SpotifyTrackResolver.kt`)**:
  - Smart audio scoring (duration closeness, album match, official audio bonus, heavy penalties for `"official video"`, `"dialogue"`, `"full video"`, `"movie clip"`, `"lyrical"`, `"slowed"`, `"reverb"`, `"mashup"`, etc.) + targeted `"official audio"` fallback when duration differs by >15s.
- **Clear "Added to Playlist" Confirmation (`AddToPlaylistDialog.kt`)**:
  - Shows a crisp native `Toast` (`"Added to <playlist>"` / `"Already in <playlist>"`) across normal add, skip duplicates, and add anyway.

### Notes

- Installs **in place** over `v5.0.0`–`v5.4.1` (`com.manthan.wavyn.music`, `versionCode 542`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
