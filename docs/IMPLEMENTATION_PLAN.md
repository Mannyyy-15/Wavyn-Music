# Wavyn Music — Implementation Plan & AI Handoff Guide

> **Purpose:** Complete handoff guide for any AI or developer taking over **Wavyn Music**. Reflects the current production state at **`v5.6.0`** (`versionCode = 560`, commit `e3468a1`).

---

## Current Baseline & Hard Constraints (Do Not Break)

- **Repo:** `Mannyyy-15/Wavyn-Music` (`main` branch)
- **Current Version:** **`v5.6.0`** (`versionCode = 560`, `versionName = "5.6.0"`)
- **Latest Published Release:** https://github.com/Mannyyy-15/Wavyn-Music/releases/tag/v5.6.0
- **`applicationId`:** **`com.manthan.wavyn.music`** *(renamed from `iad1tya.echo.music` in `v5.0.0` — NEVER change again or in-place upgrades break!)*
- **Signing Certificate (preserve forever):**
  - Keystore: `~/.android/debug.keystore`, alias `androiddebugkey`, pass `android`
  - SHA-1: `64:19:F8:CE:1D:51:61:92:D2:EF:EC:94:8A:DD:26:BC:02:21:DF:EC`
  - SHA-256: `19:C8:70:93:B1:A6:D8:64:9C:5E:4D:57:2C:2B:71:E9:9D:28:32:E1:66:A7:56:F2:17:77:37:53:C8:E2:0C:FD`
  - Must verify **`v2: true` and `v3: true`** with `apksigner` and **`zipalign -c -P 16 4`** exit `0`.
- **Firebase Project:** `wavyn-music` (`582928772771`)
  - `app/google-services.json` is **gitignored** (never commit secrets).
  - `com.google.firebase:protolite-well-known-types` is **excluded** from `firebase-firestore` in `app/build.gradle.kts` to avoid duplicate protobuf classes with `protobuf-javalite:4.34.1` (verified `protobuf-javalite:4.34.1` includes `Timestamp`, `Struct`, `Value`, etc.).
  - Owner-only `firestore.rules` is deployed to `wavyn-music` (`users/{uid}`).
- **Do NOT re-enable `isMinifyEnabled = true` / `isShrinkResources = true`** until AGP/R8 supports transitive **Kotlin `2.3.0` metadata** (currently logs `Provided Metadata instance has version 2.3.0, while maximum supported version is 2.2.0`).
- **Keep `com.github.MetrolistGroup:MetrolistExtractor:8773f0d`** and `libs.media3.hls` (used by `CanvasArtworkPlayer.kt`).
- **Do NOT store Spotify Client Secret** in the app (OAuth 2.0 PKCE uses Client ID only; note that Spotify's 2026 Web API policy returns `HTTP 403` for free Developer app owners, so Web Player `sp_dc` login is the primary free flow).

---

## Release History (Recent Milestones)

| Version | Commit | Key Highlights |
| --- | --- | --- |
| **`v5.6.0`** | `e3468a1` | **5-step Spotify-style onboarding** (`OnboardingScreen.kt`: Welcome, Google/Email/Phone/Guest profile, Languages & Genres, Favorite Artists with live YT Music search, Terms & Privacy dialogs), instant first-load Home taste seeding (`HomeViewModel.kt`), `DownloadPermissionHelper`, single sequential post-onboarding permission batch (removed competing `onStart()` request & cold-start `RECORD_AUDIO`), and Wavyn logo (`small_icon` + `wavyn_logo_new`) on all notifications. |
| **`v5.5.3`** | `3076382` | Fixed Navigation Compose back stack (`navigateToTopLevel()` with `findStartDestination().id`, keeping `Home` anchored forever) — fixed Search tab becoming unresponsive after `Library → Home → Library → Search` and added `Library` `BackHandler` so Back returns to `Home` instead of exiting. |
| **`v5.5.2`** | `43092ac` | Fixed `YTPlayerUtils.markPreferredClientFailed()` client-name mismatch (`ANDROID` → `ANDROID_MUSIC` / `MOBILE`), restored proven pre-`v5.0.0` client priority (`MOBILE` → `ANDROID_VR_NO_AUTH` → `ANDROID_MUSIC` → `IOS`), scoped bot-detection backoff per video, `64KB` header probe, and exact failing `c=` query param logging. |
| **`v5.5.1`** | `5317dd6` | Switched default stream client to `ANDROID_MUSIC`, dropped first `403` retry backoff to `150ms`, filtered expected `"Lyrics unavailable"` / `"No lyrics found"` misses out of Firestore `error_logs`. |
| **`v5.5.0`** | `8306efc` | Fixed `Thumbnail.kt` swipe bug (`snapshotFlow { isScrollInProgress }` + `prepare()` + `playWhenReady = true`), removed `4.dp` active indicator dots under Player/Lyrics buttons, upgraded `HomeViewModel` with `refreshNonce` + last-48h listening blend, wired `ExoPlayerSourceRetry` logging into `MusicService.onPlayerError()`. |
| **`v5.4.2`** | `b6e3733` | Automatic silent cloud error logging (`ErrorLogger.kt` → Firestore `error_logs` with deployed create-only `firestore.rules`), scoped 2-min `(videoId, clientKey)` backoff, smart official-audio scoring in `SpotifyTrackResolver.kt` (avoids movie dialogue videos like *Soniyo*), and native `"Added to <playlist>"` `Toast` in `AddToPlaylistDialog.kt`. |
| **`v5.4.1`** | `75c0443` | Unmistakable ON/OFF button contrast (translucent glass OFF vs solid white ON + dark icon) and `180ms` `animateColorAsState` transitions across `Player`, `LyricsScreen`, `MiniPlayer`, `FluidSlidingNavigationBar`, `OnlineSearchResult`, and `LibraryScreen`. |
| **`v5.4.0`** | `1009e06` | Fixed **Party host-to-guest playback sync** (added missing `player.prepare()` in `ListenTogetherManager.applyPlaybackState()`, `bypassBuffer = true` on `JoinApproved`), stopped `MainActivity.onStop()` from detaching `playerConnection`, and allowed guests to pause/play **locally** without pausing the host. |
| **`v5.3.2`** | `7167763` | Removed double top blank space on `SpotifyPlaylistViewScreen`, `SpotifyLoginScreen`, and `LoginScreen`; added now-playing row highlight (by ID or normalized title + artist) in `SpotifyPlaylistViewScreen`. |
| **`v5.3.1`** | `f760077` | Removed fake desktop User-Agent in `SpotifyLoginScreen` (fixed Spotify `"Oops! Something went wrong"`), fixed wrapped title, simplified `ListenTogetherScreen` from 1,495 → ~540 lines, switched `LibraryMixScreen` to native Home-style 2-column tiles directly on mesh, changed Search "Explore Your Wavyn" to **playlists only** with guaranteed cover images. |
| **`v5.3.0`** | `92e76bc` | Switched Spotify primary login to **Free Web Player (`sp_dc`)** with `HTTP 403` action card in `SpotifyHubScreen`, fixed `FluidSlidingNavigationBar` touch pass-through & tab hit areas, redesigned `ListenTogetherScreen`, boosted `LibraryMixScreen` contrast, fixed `AutoPlaylistScreen` top gap, upgraded `SearchScreen` Mood & Genres 3-stop gradients. |
| **`v5.2.2`** | `6834da2` | Fixed 3–4s Home skeleton reload on tab switch by replacing `popUpTo(navController.graph.id) { inclusive = true }` with `saveState = true`, `launchSingleTop = true`, `restoreState = true` across all 4 Home navigation call sites in `MainActivity.kt`. |
| **`v5.2.1`** | `b2786a7` | Fixed `SpotifyHubScreen` blank top gap, fixed Gson `JsonNull` crash in `SpotifyApiService` (`optStringOrNull` helpers + paginated REST `/v1/me/playlists`), removed duplicate `"Library"` title, set defaults: **`Squiggly`** slider, **Old Music Page** (`UseNewPlayerDesignKey = false`), **Visualizer `Off`**. |
| **`v5.2.0`** | `079ace3` | Fixed `MainActivity` top bar `activeAvatarUrl` to show Google Sign-In `photoUrl` (`WavynFirebaseAuthManager.currentUser`), added REST `GET /v1/me` & `CloudflareDnsResolver` in Spotify helpers, redesigned Library. |
| **`v5.1.1`** | `b1011f1` | Fixed `LoginScreen` WebView blank screen (`Scaffold`, loading bar, safe `evaluateJavascript`, `SAPISID` guard, `onReceivedError` / `onRenderProcessGone` retry), caught `Throwable` in `WavynFirebaseAuthManager`, removed duplicate row in `AccountSettings`. |
| **`v5.1.0`** | `5697da1` | **Deleted `web/` companion app** and its CI job; in-place Search expansion in `SearchScreen`; Home shimmer flicker fix + 2-line quick-picks; redesigned `StatsScreen`; track-seeded non-recomposing `WaveformSeekbar`; paused offscreen player backgrounds; grouped `PlayerSettings` & hid stubbed Crossfade / `HIFI_EXPERIMENTAL`; removed dead Discord/Last.fm routes & files; modernized `UpdaterSettings`, `Appearance`, `Content`, `Privacy`, `Storage`, `LibraryMixScreen`, `LocalPlaylistScreen`; `#0E1117` + Android 12+ splash cold-start improvement. |
| **`v5.0.0`** | `bea3169` / `b2ad80a` / `ad205c9` | Renamed `applicationId` to **`com.manthan.wavyn.music`**, wired **Firebase Auth** (Google Credential Manager bottom-sheet picker, Email/Password, Phone OTP) + **Firestore** (`firestore.rules` deployed), Spotify OAuth 2.0 PKCE via Chrome Custom Tabs, faster stream failover with `4s/6s` timeouts in `YTPlayerUtils.kt`. |

---

## Completed Audit Checklist (Summary)

- [x] **Deleted `web/` app** and removed its CI job from `.github/workflows/ci.yml`.
- [x] **Dead code & repo slimming:** removed `:lrclib` module, `shazam.so/`, `app/schemas/assets/`, unused Gradle deps, 13+ dead Kotlin files, dead `DiscordSettings` / `DiscordLoginScreen` / `LastFMSettings` screens & routes.
- [x] **Auth & Integrations:** Firebase Auth (Google picker, Email/Password, Phone OTP) + Firestore user sync (`users/{uid}`) with owner-only `firestore.rules`; YouTube Music WebView login with `AccountManager` device picker; Spotify Web Player (`sp_dc`) free login + playlist import/playback/download + now-playing highlight.
- [x] **Playback & Reliability:** faster `YTPlayerUtils` stream failover (`4s/6s` timeouts), PO-token wiring, `DownloadUtil` crash fixes, async queue persistence in `MusicService`, Party background survival + host-to-guest `prepare()` sync + guest local pause/play, hidden unimplemented Crossfade & `HIFI_EXPERIMENTAL` stubs.
- [x] **UI/UX:** in-place Search, playlists-only "Explore Your Wavyn" with guaranteed images, vibrant 3-stop Mood & Genres gradients, instant Home tab switching (preserved `HomeViewModel`), simplified minimal Party screen, native-style Library screen, redesigned Stats hero card, modernized Settings & `UpdaterSettings`, bottom navbar touch pass-through fix, double top inset fixes across Spotify/Login/AutoPlaylist screens, top bar Google PFP, `#0E1117` + Android 12+ splash cold start.
- [x] **Defaults:** `SliderStyle.SQUIGGLY`, `UseNewPlayerDesignKey = false` (Old Music Page), `VisualizerStyle.HIDDEN` (Off).
- [x] **CI & Unit Tests:** `UpdateManagerTest` & `UpdateVerifierTest` running in `.github/workflows/ci.yml` with Gradle caching.

---

## Open Backlog / Future Ideas

- [ ] **Real-device testing feedback on `v5.4.0`:** confirm Party host/guest sync over Wi-Fi/mobile data, Spotify Web Player login & playlist playback, and check if any remaining screen still shows a top blank gap.
- [ ] **Optional Audio Output Picker button** in `Player.kt` (opens Android's native Media Output / Auracast Audio Sharing picker for Samsung Dual Audio or LE Audio devices — standard Android APIs do not allow third-party apps to stream to multiple Bluetooth Classic earbuds simultaneously).
- [ ] **AGP / Kotlin / R8 alignment:** once transitive deps align with Kotlin `2.3.0`, re-enable `isMinifyEnabled = true` and `isShrinkResources = true` to shrink the universal APK from ~122 MB to ~30–50 MB.
- [ ] **CI lint gate:** add `lintUniversalDebug` to `.github/workflows/ci.yml`.
- [ ] **Incremental God-class decomposition:** continue splitting `Player.kt`, `MusicService.kt`, and `MainActivity.kt`.
- [ ] **Real PCM waveform extraction** for `WaveformSeekbar.kt` (currently deterministic track-seeded bars with zero per-frame label recomposition).
- [ ] **Real Crossfade / 10-band EQ / AutoEQ** and **on-device Wrapped / Recap cards**.
- [ ] **Deprecated audio routing cleanup:** migrate `isBluetoothA2dpOn` / `isSpeakerphoneOn` in `PlayerConnection.kt` / `Player.kt` to API 31+ `MediaRouter2`.
- [ ] **JSON/Proto queue persistence:** migrate `ObjectOutputStream` in `MusicService.kt` to structured JSON/Proto.

---

## Build, Verify & Release Checklist

```powershell
# 1. Unit tests + universal release APK
.\gradlew.bat :app:testUniversalDebugUnitTest :app:assembleUniversalRelease `
  -x lintVitalUniversalRelease -x lintVitalAnalyzeUniversalRelease -x lintVitalReportUniversalRelease --console=plain

# 2. Verify alignment & signature (SDK build-tools 36.1.0)
$bt = "C:\Users\manth\AppData\Local\Android\Sdk\build-tools\36.1.0"
& "$bt\zipalign.exe" -c -P 16 4 "Wavyn-Music-v<VER>-universal.apk"
& "$bt\apksigner.bat" verify --verbose --print-certs "Wavyn-Music-v<VER>-universal.apk"
# Must show: Verifies, v2: true, v3: true, SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd

# 3. Tag & publish latest release
git tag -f v<VER>; git push origin v<VER>
gh release create v<VER> "Wavyn-Music-v<VER>-universal.apk" --title "Wavyn Music v<VER>" --notes-file RELEASE_NOTES.md --latest
```

> **Security reminder:** Rotate the Spotify Client Secret in the Spotify Developer Dashboard if not done already (never committed to git or stored in the app).
