# Wavyn Music v5.1.0

### UI/UX Polish, Performance & Cleanup

- **Deleted `web/` Companion App**: removed the mock-data web prototype and its CI job to keep the repo focused purely on Android.
- **In-Place Search**: tapping the search bar now expands **directly inside `SearchScreen`** (no second overlay input bar), hides browse cards, shows Recent Searches cleanly underneath, and fixes back navigation and spacing.
- **Home Screen Stability**: stopped already-loaded sections from flashing back to grey shimmer blocks when returning to Home, and allowed 2-line quick-pick song titles so fewer titles get truncated.
- **Stats Page Redesign**: new translucent glass hero card highlighting **Listening Time** and **Total Plays** side by side, tighter cards, unobtrusive shuffle button, and transparent top bar over the animated mesh background (no flat black patches).
- **Smoother Player & Honest Controls**:
  - Track-seeded **Waveform Seekbar** that isolates animation reads inside `Canvas` so time labels never recompose per frame.
  - Lighter **Fluid Mesh** & **Glow** backgrounds with cached brushes and paused animations when the player sheet is collapsed.
  - Simplified **`PlayerSettings`** into clean grouped cards and hid unimplemented stubbed controls (Crossfade & `HIFI_EXPERIMENTAL`).
- **Modernized Settings & Library**:
  - **`UpdaterSettings`**: added a current-version hero card with status badge (`Up to date` / `Checking` / `Update available`) and primary **Check for Updates** button.
  - Modernized **`Appearance`**, **`Content`**, **`Privacy`**, and **`Storage`** settings into clean grouped translucent cards with proper top inset clearance.
  - Removed dead **Discord** and **Last.fm** settings routes and unused files.
  - Polished **`LibraryMixScreen`** and **`LocalPlaylistScreen`** cards, headers, and spacing.
- **Faster Cold Start**: replaced the plain `#000000` launch background with `#0E1117` + Android 12+ branded splash screen attributes and deferred `ListenTogetherManager.initialize()` past the first frame.

### Notes

- Installs **in place** over `v5.0.0` (`com.manthan.wavyn.music`, `versionCode 510`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
