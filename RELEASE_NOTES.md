# Wavyn Music v5.4.0

### Major Fix: Party / Listen Together Host-to-Guest Playback Sync

- **Fixed guest not playing host's song & timestamp**:
  - `ListenTogetherManager.applyPlaybackState()` was calling `player.setMediaItems(...)` **without calling `player.prepare()`**, so an idle guest player timed out waiting for `STATE_READY` and never played the host's track! Now calls `player.prepare()`, seeks to the live timestamp, and starts playback immediately (`bypassBuffer = true` on `JoinApproved`).
- **Fixed Party disconnecting in the background**:
  - Removed `listenTogetherManager.setPlayerConnection(null)` from `MainActivity.onStop()` so host/guest sync keeps working when the screen locks or either phone switches apps.
- **Guest local Play/Pause (doesn't pause the Host)**:
  - Removed `shouldBlockPlaybackChanges` guard from `PlayerConnection.play()` and `pause()` so guests can freely pause/resume on their **own** phone while track/timestamp remain host-authoritative.

### Notes

- Also includes all `v5.3.2` fixes (double top gap fixed on Spotify/Login screens + active playing track highlight in Spotify playlists).
- Installs **in place** over `v5.0.0`–`v5.3.x` (`com.manthan.wavyn.music`, `versionCode 540`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
