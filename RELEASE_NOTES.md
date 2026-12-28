# Wavyn Music v5.5.1

### Hotfix: Seamless Playback (`HTTP 403 Source error` & 5s Delay Fix)

Found the exact cause from the real device log on **`v5.5.0`**:
`Stream retry #1 (http=403, client=IOS)` → `OkHttpDataSource.open()` rejected `IOS` client URLs and waited `1–5s` before retrying!

- **Switched default stream client from `IOS` → `ANDROID_MUSIC`** across `MusicService`, `DownloadUtil`, `ContentSettings`, and `YTPlayerUtils` (with `TVHTML5_SIMPLY_EMBEDDED_PLAYER` promoted ahead of `IOS` in fallbacks).
- **Eliminated the 5-second retry pause (`MusicService.kt`)**: first `403` retry now fires in **`150ms`** (instead of `1s → 2s → 4s → 8s`) after invalidating cache and rotating to the next client.
- **Tighter stream probe (`YTPlayerUtils.kt`)**: `validateStatus()` now probes `bytes=0-1024` instead of `bytes=0-0` so blocked `403` URLs are rejected *before* ExoPlayer touches them.
- **Cleaner cloud error logs (`ErrorLogger.kt`)**: skips expected `"Lyrics unavailable"` / `"No lyrics found"` misses so Firestore `error_logs` only captures real bugs.

### Notes

- Installs **in place** over `v5.0.0`–`v5.5.0` (`com.manthan.wavyn.music`, `versionCode 551`).
- *(Tip: if your phone already had `IOS` saved under Settings → Content → Stream Client, switch it once to **`Android Music (Recommended)`**!)*
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
