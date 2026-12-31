# Wavyn Music v6.0.0

A major **BitChord Phase 2** upgrade and comprehensive audit-fix release:

## BitChord Core & UI Integration
- **BitChord `InnerTubeX` Streaming Bridge**: Added `BitChordInnerTubeXBridge` and `BitChordPlayerClient` powered by `innertubex-android:v0.14.0` and `quickjs-kt-android:1.0.14` for faster, cleaner YouTube Music stream resolution alongside existing fallbacks.
- **Toolchain Upgrade**: Upgraded to **Kotlin `2.4.21`**, **KSP2 `2.3.16`**, **Hilt `2.58`** (with `kotlin-metadata-jvm:2.5.0` alignment), **Ktor `3.5.2`**, **JSoup `1.22.2`**, **`protobuf-javalite:4.35.0`**, and official **Android `compileSdk = 37`**.
- **SF Symbols Icons**: Migrated app chrome and Settings icons to `SfIcons` (`sfsymbols-android:1.1.1`).
- **Liquid-Glass Navbar & Lock Screen Player**: Refined BitChord-style `[Home | Party | Library]` + standalone `Search` glass bar and integrated the full-screen Lock Screen Player.
- **Unified BitChord Settings**: Rebuilt Settings categories and inner screens (`Account`, `Storage`, `Privacy`, `Backup & Restore`, `Player`, `Appearance`, `Content`, `Network`, `AI`, `Diagnostics`, `Updater`, `About`, `Supporter`) with DJ-Style Automix controls and direct navigation.

## Stability, Playback & UX Fixes (3-Agent Audit)
- **Instant, Non-Blocking Playback & DJ Automix**:
  - Removed blocking `dataStore.get()` calls from `crossfadeJob` and `LockScreenController`'s `BroadcastReceiver` (now backed by cached collectors with `goAsync()` fallback).
  - Fixed partial `downloadCache` short-circuit (`Malformed URL` / `echo://`) by requiring complete cache coverage or bounded reads.
  - Unified HTTP probe and playback headers (`YTPlayerUtils.resolveMediaHeaders()`) to eliminate client UA/Origin/Referer mismatches.
  - Replaced wholesale cache wipes (`minted.clear()`, `unplayable.clear()`) with bounded LRU caches and keyed `streamUrlCache` by `videoId:itag:clientName`.
  - Separated audio-focus ducking from crossfade volume ramps and deferred `setupProAudioEffects()` mid-blend so DJ Automix EQ sweeps aren't reset.
  - Hardened next-track prefetch (cancels stale jobs, re-checks `nextMediaItemIndex`, skips local/cached URIs, preserves `CancellationException`).
  - Added corrupt-cache eviction bypass on parsing/extractor/HTTP 416 errors and improved `ChunkedDataSource` & `validateStatus()` short-clip/416 handling.
  - Added `InnerTube.evictConnections()`, installed `YouTubeAddressFamily` in `App.onCreate()`, stopped `Probe.UNREACHABLE` from triggering 30-min IPv4 cooldowns, guarded `UNKNOWN_NETWORK`, and switched `DownloadUtil` to `YouTubeAddressFamily.dns`.
  - Synchronized `LockScreenController.attach()` / `detach(owner)` with an owner token and fixed runtime proxy rebuilds + atomic temp files in `BitChordInnerTubeXBridge`.
- **Smooth Lyrics Clock & Lock Screen Controls**:
  - Fixed `sliderPositionProvider` so `LyricClock` runs smoothly during playback and holds only while actively scrubbing (including `AmbientModeScreen`).
  - Wired Lock Screen Previous button `enabled = canSkipPrevious` (matching Next).
- **Navbar Hitbox, Backdrop & Routing**:
  - Eliminated the invisible collapsed `BottomSheetPlayer` hitbox over the glass navbar (`collapsedBound = 0.dp` + `FloatingBarsTapGuard` + `520.dp` max width), and guarded `BottomSheet.performFling()`.
  - Gated `layerBackdrop(appBackdrop)` off on `settings/*`, `ambient_mode`, `wrapped`, `listen_together`, and fully expanded player.
  - Kept avatar tapping directly to `Settings`, wired `"settings/account"` to `AccountSettings` (keeping `"account"` for `AccountScreen`), and avoided duplicate `Settings` back-stack entries.
- **Settings, Blank Screens, Light Mode & Icon Reliability**:
  - Replaced actively referenced corrupted PNG drawables in `AboutScreen`, `AiSettings`, `CryptoSupport`, and `SupporterScreen` with crisp vector icons / initials badges, and removed the black tint on opaque JPEG `wavyn_logo`.
  - Restored `Miscellaneous` sheet so `Privacy`, `Diagnostics`, `Updater`, `Supporter`, and `About` are all reachable; removed dead quick sheets; indexed `PO Token`.
  - Fixed blank early returns in `StorageSettings` and `LocalMediaScreen`, divide-by-zero in `StorageSettings`, top inset spacing in `AboutScreen` and `NetworkTroubleshootSettings`, and light-mode colors in `SupporterScreen` and `CryptoSupport`.
  - Updated `AboutScreen` developer credit to **Manthan Sawant** and removed upstream personal payment/social links.

## Downloads
- **`Wavyn-Music-v6.0.0-arm64.apk`** — Recommended for modern 64-bit ARM phones (smaller download).
- **`Wavyn-Music-v6.0.0-universal.apk`** — Compatible with all ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
