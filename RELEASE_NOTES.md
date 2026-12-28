# Wavyn Music v5.5.0

### Fixes & Spotify-Style Home Personalization

- **Fixed Thumbnail Swipe Not Changing Song (`Thumbnail.kt`)**:
  - Replaced the broken `LaunchedEffect(itemScrollOffset)` guard (which aborted on fling settle when `isScrollInProgress` became `false`) with a clean `snapshotFlow { isScrollInProgress }` observer that reliably calls `seekToNext()` / `seekToPreviousMediaItem()` + `prepare()` + `playWhenReady = true` when a swipe settles.
- **Removed Small Active Indicator Dots (`Player.kt`, `LyricsScreen.kt`)**:
  - Removed all tiny `4.dp` dots underneath buttons while keeping crisp **solid white circle + dark icon (ON)** vs **translucent glass circle + muted icon (OFF)** with smooth `180ms` transitions.
- **Spotify-Style Home Personalization (`HomeViewModel.kt`)**:
  - Added `refreshNonce` so **pull-to-refresh** immediately rotates fresh recommendations instead of repeating the same `dailySeed()` all day.
  - Blended **last 48-hour listening** with 28-day top songs/artists in `Keep Listening` and `More Like...` sections (preferring items with valid artwork, zero empty flashes during refresh).
- **Fixed `Source error` Cloud Telemetry (`MusicService.kt`, `ErrorLogger.kt`)**:
  - Previously `MusicService.onPlayerError()` returned early on silent `Source error` retries *before* calling `ErrorLogger.logError()`, which is why Firestore `error_logs` stayed empty (`0` docs). Now every `Source error` retry is logged automatically with `mediaId`, `title`, `httpStatus`, `errorCodeName`, `client`, and `attempt`!

### Notes

- Installs **in place** over `v5.0.0`–`v5.4.2` (`com.manthan.wavyn.music`, `versionCode 550`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
