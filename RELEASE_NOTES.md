# Wavyn Music v5.2.1

### Fixes & Default Tweaks

- **Fixed Spotify Hub Blank Top Gap**: removed duplicate `LocalPlayerAwareWindowInsets` from `Scaffold` in `SpotifyHubScreen` so `Spotify Hub` sits cleanly under the status bar.
- **Fixed Spotify Profile & 0 Playlists (`JsonNull` Crash)**:
  - Gson's `JsonNull` crashed `.asString` parsing in `SpotifyApiService.getMe()` and `getUserPlaylists()`, causing Spotify to fall back to `"Spotify"` and `0` playlists. Added null-safe `optStringOrNull` / `optIntOrDefault` / `optBoolOrDefault` / `optObjectOrNull` / `optArrayOrNull` helpers and prioritized REST `GET /v1/me/playlists` with pagination before GraphQL fallback.
  - Surfaced real Spotify API errors in `SpotifyHubScreen` instead of silently showing a false "synced!" toast.
- **Polished Library Page**:
  - Removed the duplicate **"Library"** title inside `LibraryMixScreen` (since the top bar already displays it).
  - Updated the bento quick-access cards to match Wavyn's sleek monochrome translucent glass aesthetic (subtle borders, clean spacing, refined `Downloads / Saved offline` label).
- **Updated Defaults** (for new installs / unset prefs):
  - Player slider style default → **`Squiggly`**.
  - Default music player page → **Old Music Page** (`UseNewPlayerDesignKey = false`).
  - Default visualizer style → **`Off`** (`VisualizerStyle.HIDDEN`).

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.x` / `v5.2.0` (`com.manthan.wavyn.music`, `versionCode 521`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
