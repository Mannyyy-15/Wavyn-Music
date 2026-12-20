# Wavyn Music v4.5.9

### What's New

- **Redesigned Party Page**: completely refreshed Listen Together experience with a compact live status pill in the top bar, clean **Start party | Join party** switcher, large one-tap copyable room code hero card, grouped participants list, inline waiting-for-approval banner, and full Light & Dark theme support.
- **Faster Music Loading**: cut sequential stream validation probes from 2–3 HTTP requests down to a single `bytes=0-0` probe, forwarded PO-token/visitor data params properly, scoped client backoff per video, pruned expired URL cache entries, and fixed metered `AUTO` audio quality.
- **Top Spacing & Search Page Fixes**: removed the extra `64dp` blank gap at the top of screens without the global top bar, fixed Light/Dark theme colors on Search, switched search navigation URL encoding to `%20`, added duplicate-key crash protection, and added loading/empty states.

### Bug Fixes, Performance & Stability

- **Playback & Sync**: kept Party sync connected when backgrounded, eliminated `0.95x`/`1.05x` drift speed warping, fixed Android Auto resumption hang, guarded queue/shuffle/`C.INDEX_UNSET` crashers, removed `&range=` download truncation and unsafe `codecs=`/`contentLength!!` crashes, moved `saveQueueToDisk()` and `setupProAudioEffects()` off the main thread, narrowed `volumeObserver`, added network check & exponential backoff in `onPlayerError`, replaced `Process.killProcess` with graceful `stopSelf()`, and cancelled `MusicService.scope` in `onDestroy()`.
- **Honest Settings**: disabled non-functional Crossfade controls and restricted `AudioEngineMode` to `STANDARD` until real implementations land.
- **Light Mode, Accessibility & Smoothness**: theme-native colors and TalkBack labels across `MiniPlayer`, `FluidSlidingNavigationBar`, and backgrounds; cached `RenderEffect` blurs; moved `WaveformSeekbar` animation into draw scope; paused offscreen player backgrounds when collapsed; removed duplicate nested clicks in `AppNavigation`.
- **Shared `UpdateManager` & Permissions**: unified in-app updater code across Settings & Updater screens (fixing a mojibake bullet too) and removed unnecessary cold-start `RECORD_AUDIO`, Location, Bluetooth, and Nearby WiFi permission prompts.
- **Repo & Build Cleanup**: removed unused `:lrclib` module, orphaned `shazam.so/` binaries, duplicate `app/schemas/assets/`, 13 dead Kotlin files, unused dependencies, and added Gradle caching to CI.

### Notes

- Update in the app: **Settings > About > Check for updates**, or download `Wavyn-Music-v4.5.9-universal.apk` below.
- Signed with **APK Signature Scheme v2 + v3** using the same certificate as `v4.5.6–v4.5.8` for clean in-place upgrades.
