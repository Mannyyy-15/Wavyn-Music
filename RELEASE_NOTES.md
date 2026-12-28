# Wavyn Music v5.5.2

### Critical Hotfix: Fixed All Songs Stuck on `HTTP 403 Source error`

Found the **exact** retry loop bug in `v5.5.1` from your log:
- `preferredStreamClient = ANDROID` mapped to `YouTubeClient.ANDROID_MUSIC`, while `markPreferredClientFailed()` only blocked `"ANDROID"` (NOT `"ANDROID_MUSIC"`!). So every `150ms` retry kept picking the **exact same failing `ANDROID_MUSIC` URL** over and over again!

### What's Fixed
- **Fixed `markPreferredClientFailed()` client-name mapping (`YTPlayerUtils.kt`)**: now blocks the **actual** InnerTube `clientName` (`ANDROID_MUSIC`, `MOBILE`, `IOS`, `IOS_MUSIC`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`, `ANDROID_VR_NO_AUTH`, etc.) so retries genuinely rotate to the next working client immediately.
- **Restored proven pre-`v5.0.0` working client priority**: `MOBILE` (`ANDROID`, clientId 3) → `ANDROID_VR_NO_AUTH` → `ANDROID_MUSIC` → `IOS` → `IOS_MUSIC` → `TVHTML5_SIMPLY_EMBEDDED_PLAYER` → `WEB_REMIX` (and un-aliased `ANDROID_VR` back to `ANDROID_VR_NO_AUTH`).
- **Marks the exact failing `c=` query param from `songUrlCache`** in `MusicService.onPlayerError()` and logs the real failing client param to Firestore `error_logs`.
- **Tighter `bytes=0-65535` header probe** in `YTPlayerUtils.validateStatus()` (immediately cancels body after reading HTTP status code so `403` URLs are rejected before ExoPlayer ever opens them).
- **Scoped bot-detection backoff** per `(videoId, clientName)`.

### Notes

- Installs **in place** over `v5.0.0`–`v5.5.1` (`com.manthan.wavyn.music`, `versionCode 552`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
