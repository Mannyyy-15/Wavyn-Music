# Wavyn Music — Implementation Plan & AI Handoff Guide

> **Purpose:** Complete, step-by-step plan to take Wavyn Music from its `v4.5.8` audit baseline to top-tier quality (9+/10 across playback, UI/UX, performance, code hygiene, build/CI, and competitor parity).  
> **For any AI / developer taking over:** Work top-to-bottom through unchecked `[ ]` items, update checkboxes after verifying each phase, commit in small atomic commits, and run the **Verification Checklist** before shipping a release.

---

## Baseline & Constraints (Do Not Break)

- **Repo:** `Mannyyy-15/Wavyn-Music` (`main` branch)
- **Current Version:** `v4.5.8` (`versionCode = 458`, `versionName = "4.5.8"`)
- **Latest Published Release:** `https://github.com/Mannyyy-15/Wavyn-Music/releases/tag/v4.5.8`
- **NEVER change `applicationId`** (`iad1tya.echo.music`) — changing it breaks in-place upgrades for all existing users.
- **NEVER change signing certificate** — existing users require SHA-256 `19:C8:70:93:B1:A6:D8:64:9C:5E:4D:57:2C:2B:71:E9:9D:28:32:E1:66:A7:56:F2:17:77:37:53:C8:E2:0C:FD` with **APK Signature Scheme v2 + v3** (`enableV2Signing = true`, `enableV3Signing = true` in `app/build.gradle.kts`).
- **Keep `com.github.MetrolistGroup:MetrolistExtractor:8773f0d`** and its matching `NewPipe.kt` (`executeAsync` + `ByteArray` `Response` signature).
- **Do NOT re-enable `isMinifyEnabled = true` / `isShrinkResources = true`** until AGP/R8 supports the transitive **Kotlin `2.3.0` metadata** (currently errors with `Provided Metadata instance has version 2.3.0, while maximum supported version is 2.2.0`).
- **Keep `libs.media3.hls`** — used indirectly by `CanvasArtworkPlayer.kt` for `.m3u8` streams.
- **Local APKs in root** (`*.apk`) are gitignored; `*.idsig` should be added to `.gitignore`.

### Audit Score Targets

| Category | v4.5.8 Baseline | Target | Driven By |
| --- | :---: | :---: | --- |
| Core Streaming | 6.0 / 10 | **9.0 / 10** | P0.5 (PO-token wiring, safe parsing, cache eviction) |
| Playback Reliability | 4.5 / 10 | **9.0 / 10** | P0.1–P0.6 (Crossfade, Hi-Fi gate, Party sync, Auto resume, async disk I/O) |
| UI/UX & Accessibility | 6.5 / 10 | **9.0 / 10** | Search fixes + P2.2 (Light Mode tokens, TalkBack labels, empty/loading states) |
| Performance | 4.5 / 10 | **9.0 / 10** | P2.1 (Stop per-frame recomposition, pause offscreen animations, cache `RenderEffect`) |
| Code Hygiene | 4.0 / 10 | **9.0 / 10** | P1.1–P1.4 (Remove `:lrclib`, `shazam.so/`, 14 dead files, duplicate updater) |
| Build & CI | 4.0 / 10 | **9.0 / 10** | P2.3–P2.4 (Gradle cache, tests/lint in CI, optional Firebase, R8 upgrade) |
| Web Companion | 3.5 / 10 | **8.0 / 10** | P3.5 (Remove unused deps/assets, honest live playback or showcase framing) |

---

## Completed in Current Session

- [x] Rebased audit fixes onto `origin/main` while preserving Party tab, `UpdateVerifier`, and `MetrolistExtractor:8773f0d`.
- [x] Fixed `v4.5.8` APK installability (`enableV3Signing = true`, `isMinifyEnabled = false`, `isShrinkResources = false`), verified `apksigner` (`v2: true, v3: true`), `zipalign -P 16` exit `0`, and published `v4.5.8` release asset.
- [x] Completed full codebase, playback, dead code, UI/UX, and competitor audit (Spotube, Metrolist, SimpMusic, Namida, Echo Music, OuterTune, Kreate, Harmony Music).
- [x] Fixed **Search Page** bugs:
  - [x] `SearchScreen.kt`: Replaced hardcoded dark colors (`Color(0xFF141720)`, `Color.White`) with `MaterialTheme.colorScheme` tokens so Light Mode works properly.
  - [x] `SearchScreen.kt`: Replaced `URLEncoder.encode` (`+` for spaces) with `android.net.Uri.encode` (`%20`) and URL-encoded `category.params` for Mood & Genres browse navigation.
  - [x] `SearchScreen.kt`: Added accessibility `contentDescription` on search pill and icons.
  - [x] `OnlineSearchSuggestionViewModel.kt`: Added `.distinct()` before `.take(5)` to prevent duplicate `LazyColumn` key crashes, and added `isLoading` state.
  - [x] `OnlineSearchScreen.kt`: Added subtle loading indicator while fetching, clean empty state when no recent songs / no matching results, and `contentDescription` on overflow menu icon.
  - [x] `MainActivity.kt:723`: Switched search navigation encoding from `URLEncoder.encode` (`+`) to `android.net.Uri.encode` (`%20`).
  - [x] `YTPlayerUtils.kt:444, 515`: Reduced `validateStatus()` sequential HTTP probes from 2–3 to a single `bytes=0-0` probe for ~2–3x faster track startup, and fixed `AudioQuality.AUTO` metered branch to use `AudioQuality.LOW`.
- [x] **Updater stale-APK pruning + real JUnit tests (verified locally):**
  - [x] `UpdateManager.kt`: Added `pruneOldApks(downloadDir, keepFile)`, called from `downloadApk()` before downloading — deletes only stale `Wavyn-Music-*.apk` / `Wavyn-Music-*.apk.tmp` files, never the target APK or unrelated files.
  - [x] `UpdateManagerTest.kt` (5 tests): covers `isNewerVersion` (major/minor/patch, equal/older, differing segment lengths/suffixes), `parseReleaseNotes` markdown stripping, and `pruneOldApks` keeping the target/unrelated files.
  - [x] `UpdateVerifierTest.kt` (3 tests): covers GitHub-HTTPS-only download URLs, SHA-256 digest normalization, and hash match/mismatch verification.
  - [x] `app/build.gradle.kts`: Added `testImplementation(libs.junit)` (tests previously failed to compile with `Unresolved reference 'junit'`).
  - [x] Fixed latent failures surfaced by the new tests: `UpdateVerifier.normalizeDigest` now lowercases before stripping the `sha256:` prefix (uppercase prefixes accepted), and `parseReleaseNotes` drops bare `-`/`*` bullet lines.
  - [x] Verified: `:app:testUniversalDebugUnitTest` — **BUILD SUCCESSFUL, 8 tests, 0 failures/errors/skipped.**

---

## Phase 0 (P0) — Fix Trust-Killing Bugs & Fake Features

- [x] **P0.7 — Fix excessive top blank space across screens**
  - **Root cause:** `MainActivity.kt:863-866` unconditionally added `WindowInsets(top = AppBarHeight)` (`64.dp`) on top of `statusBars` in `LocalPlayerAwareWindowInsets`, even when `shouldShowTopBar` was `false`.
  - **Completed:** Moved `shouldShowTopBar` computation above `playerAwareWindowInsets` and passed `top = if (shouldShowTopBar) AppBarHeight else 0.dp`. Also excluded `Screens.Party.route` (has its own top bar) and added `Screens.Party.route` to `topLevelScreens`.
- [x] **P0.1 — Crossfade settings** (`PlayerSettings.kt`)
  - Disabled non-functional Crossfade switch (`"Not yet implemented"`) and removed nested duration/gapless controls until real dual-player crossfade is built in P3.2.
- [x] **P0.2 — Gate stubbed `HIFI_EXPERIMENTAL` engine** (`PlayerSettings.kt`)
  - Restricted `AudioEngineMode` selector to `STANDARD` and labeled `HIFI_EXPERIMENTAL` as `"Hi-Fi Experimental (Coming soon)"`.
- [x] **P0.3 — Fix Party / Listen Together background disconnect & sync race**
  - Removed `listenTogetherManager.setPlayerConnection(null)` from `MainActivity.onStop()` (kept in `onDestroy()`).
  - In `ListenTogetherManager.kt`, guarded `startDriftCorrectionJob` against overlapping `isSyncing` races and clamped `expectedPosition` to `[0L, duration]`.
- [x] **P0.4 — Fix Android Auto media resumption hang** (`MediaLibrarySessionCallback.kt`)
  - Completed `onPlaybackResumption()` with `Futures.immediateFailedFuture(UnsupportedOperationException(...))` instead of an uncompleted `SettableFuture.create()`.
- [x] **P0.5 — Fix `YTPlayerUtils.kt` & `DownloadUtil.kt` crashers and latency**
  - Forwarded PO-token / visitorData params into `playerResponseForPlaybackOnce`, scoped `markStreamClientFailed` per `(videoId, clientKey)`, pruned expired `streamUrlCache` entries, reduced `validateStatus()` to single `bytes=0-0` probe, fixed `AudioQuality.AUTO` metered branch.
  - In `DownloadUtil.kt`: switched `songUrlCache` to `ConcurrentHashMap`, guarded `codecs=` parsing, removed `contentLength!!`, fixed `&range=` truncation.
- [x] **P0.6 — Fix `MusicService.kt` queue crashes, main-thread I/O & scope leak**
  - Guarded `codecs=` parsing, `playQueue` `subList` indices, `shuffledIndices.indexOf != -1`, `ConcurrentHashMap` retry counts, moved `saveQueueToDisk()` writes to `Dispatchers.IO`, called `scope.cancel()` in `onDestroy()`.
  - Fixed `CastConnectionHandler.kt` (append all `itemsToAdd`, derive MIME type from URL/format, tracked `syncResetJob`) and `PlayerConnection.kt` (`C.INDEX_UNSET` guard).
  - Moved `setupProAudioEffects()` DataStore reads to `Dispatchers.IO`, narrowed `volumeObserver` URI + cached `PauseOnMute` off main thread, added `isNetworkConnected` + exponential backoff in `onPlayerError`, replaced `Process.killProcess` with graceful `stopSelf()`, and removed `0.95x`/`1.05x` speed warping in `ListenTogetherManager`.
  - **Still open (larger refactors):** Replace deprecated `isBluetoothA2dpOn`/`isSpeakerphoneOn` routing with API 31+ `MediaRouter2`, migrate `ObjectOutputStream` queue persistence to JSON/Proto.

---

## Phase 1 (P1) — Dead Code, Orphaned Modules & Repo Slimming

- [x] **P1.1 — Remove tracked binary & root clutter**
  - Deleted `shazam.so/`, `app/schemas/assets/`, `assets/Echo-new.png`, `assets/Echo_github.png`, `build_log.txt`, `build_log_utf8.txt`, `release_notes_v4.5.3..6.md`, and added `*.idsig` to `.gitignore`.
- [x] **P1.2 — Remove unused `:lrclib` module**
  - Removed `:lrclib` from `settings.gradle.kts`, `app/build.gradle.kts`, and deleted `lrclib/`.
- [x] **P1.3 — Delete verified dead Kotlin files**
  - Deleted 13 verified dead files: `ExploreScreen.kt`, `LocalMediaSettings.kt`, `ConnectivityStatusBar.kt` (+ empty `ui/components/`), `SplashScreen.kt`, `IntegrationScreen.kt`, `SearchLandingScreen.kt`, `CastButton.kt`, `ImportantNoticeDialog.kt`, `NavigationTile.kt`, `PipedResponse.kt`, `IconUtils.kt`, `SpotifyImportHelper.kt`, `PoTokenGenerator.kt`. (`LyricsV2.kt` did not exist.)
- [x] **P1.4 — Remove unused dependencies & deduplicate updater**
  - [x] Removed `uuid-creator`, `logging-interceptor`, `libs.media3.cast`, `libs.annotation`, `libs.multidex`, unused `navigation` version ref, `canvas-confetti`, `@types/canvas-confetti`, and unused `web/src/assets/{hero.png,react.svg,vite.svg}`.
  - [x] Cleaned duplicate imports in `NavigationBuilder.kt`, deleted duplicate `local.properties.example`, removed stale InnerTune/Echo/OuterTune comments in `strings.xml` and `Thumbnail.kt`, and freed ~1.21 GB of old local root APKs.
  - [x] Extracted shared `UpdateManager.kt` helper used by both `UpdaterSettings.kt` and `SettingsScreen.kt` (and fixed mojibake bullet in `SettingsScreen.kt`).
  - [x] Synced `web/package-lock.json` (`canvas-confetti` removed).

---

## Phase 2 (P2) — Performance, Light Mode, Build, R8 & CI

- [x] **P2.1 — Eliminate per-frame recompositions & offscreen overdraw**
  - Cached `RenderEffect.createBlurEffect(...)` via `remember(radiusPx)` in `AnimatedMeshBackground.kt` and `FluidMeshPlayerBackground.kt`.
  - Moved `addToQueueAutomix(...)` into `LaunchedEffect` and guarded offscreen `CanvasArtworkPlayer` / `GLOW_ANIMATED` in `Player.kt`.
  - Moved `animatedPhase` read into `Canvas` draw scope in `WaveformSeekbar.kt`.
- [x] **P2.2 — Fix Light Mode & Accessibility across core chrome**
  - [x] Replaced hardcoded dark colors with `MaterialTheme.colorScheme` tokens in `FluidSlidingNavigationBar.kt`, `MiniPlayer.kt`, `AnimatedMeshBackground.kt`, `FluidMeshPlayerBackground.kt`, and `SearchScreen.kt`.
  - [x] Added `contentDescription` on `MiniPlayer.kt` artwork and playback controls, and removed duplicate nested click handler in `AppNavigation.kt`.
  - [x] Removed cold-start `RECORD_AUDIO`, Location, Bluetooth, and Nearby WiFi prompts from `MainActivity.kt` (kept `POST_NOTIFICATIONS` on Android 13+).
- [ ] **P2.3 — Upgrade Kotlin/AGP/R8 alignment & shrink APK size**
  - Align AGP/R8 version with Kotlin `2.3.0` metadata emitted by transitive deps (or pin transitive deps cleanly), then re-enable `isMinifyEnabled = true` and `isShrinkResources = true` with tested ProGuard keep rules.
  - Verify resulting APK with `apksigner` (`v2: true, v3: true`), `zipalign -P 16`, **and an actual device install test over `v4.5.8`**.
- [ ] **P2.4 — Strengthen CI & Firebase config**
  - [x] `.github/workflows/ci.yml`: added `gradle/actions/setup-gradle@v4` caching.
  - [x] Added real JUnit unit tests (`UpdateManagerTest`, `UpdateVerifierTest`) and wired `testUniversalDebugUnitTest` into `ci.yml` as a "Run unit tests" step before the debug APK build; verified locally (8 tests, 0 failures). Firebase plugins are already applied only when `google-services.json` exists (`app/build.gradle.kts:13-18`).
  - [ ] Add lint checks (`lintUniversalDebug`) to `ci.yml`.
- [ ] **P2.5 — Incremental God-class decomposition**
  - Split `MusicService.kt` (extract queue persistence, audio effects, SponsorBlock controller), `Player.kt` (extract background layers & controls), and `ListenTogetherManager.kt` (extract drift sync & state machine).

---

## Phase 3 (P3) — Competitor Parity & Viral Polish

- [ ] **P3.1 — Real Waveform Seekbar:** Extract cached PCM amplitude peaks per track instead of the hardcoded 39-bar array in `WaveformSeekbar.kt`.
- [ ] **P3.2 — Real Crossfade / Auto-Mix + 10-Band EQ / AutoEQ:** Compete directly with Spotube, SimpMusic, and Metrolist's MetroEQ.
- [ ] **P3.3 — On-Device Wrapped / Monthly Recap Cards:** Shareable 9:16 story-ready cards generated locally from `MusicDatabase` stats.
- [ ] **P3.4 — Player UI Skin Switcher:** Smooth 60fps options (e.g., Liquid Wavyn, Minimal Material 3, Fullscreen Lyrics) inspired by SimpMusic without frame drops.
- [ ] **P3.5 — `web/` Companion Honesty / Real Backend:** Either wire real YouTube Music stream resolution via a lightweight backend/proxy or clearly badge the web app as a preview showcase (currently iTunes 30s previews + mock data in 9/12 views).
- [ ] **P3.6 — Dynamic Moods & Genres + Localization:** Replace hardcoded English `MoodAndGenres` / `FeaturedTags` and external `mzstatic.com` URLs in `SearchScreen.kt` with cached YouTube Music `explore` / `mood_and_genres` data and string resources.

---

## Verification Checklist (Run Before Every Release)

1. **Web:**
   ```powershell
   Set-Location web; npm run lint; npm run build
   ```
2. **Android Unit Tests & Build:**
   ```powershell
   .\gradlew.bat :app:testUniversalDebugUnitTest --console=plain
   .\gradlew.bat :app:assembleUniversalRelease --console=plain
   ```
   *(Skip `-x uploadCrashlyticsMappingFileUniversalRelease` locally if Firebase returns HTTP 400.)*
3. **APK Integrity & Signing:**
   ```powershell
   apksigner verify --verbose --print-certs <apk>
   # Must show: Verifies, v2: true, v3: true, SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd
   zipalign -c -P 16 4 <apk>
   # Must exit 0
   ```
4. **Device Install Test:** Install directly over the previous release (`v4.5.8` -> next version) and confirm playback, Search, Light Mode, Party background sync, and in-app updater all work.
