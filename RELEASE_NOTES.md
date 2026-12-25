# Wavyn Music v4.6.0

### What's New

- **Search Page Overhaul**:
  - Faster cover image loading (`300x300` resized with Coil memory/disk caching and crossfade).
  - Hides the duplicate pill search bar when the search overlay is open.
  - Replaced recently *played* songs with real **Recent Searches** (`searchHistory`) with one-tap **Clear** and per-item delete.
  - Searches now open directly on **Songs** instead of sparse `"All"` mashups, and restrict results & chips to **Songs** and **Albums** only (no Videos or Artists).
- **Redesigned Profile / Account Sidebar**:
  - Clean priority-first layout grouped into **Profile**, **Listening**, **Sync**, and **App** cards.
  - Removed Discord, Last.fm, and redundant Listen Together entries (Party already has its own tab).
  - Tucked `Advanced login` neatly out of the primary profile card.
- **Reorganized Settings Screen**:
  - Grouped 11 scattered single-item cards into **4 clear categories** with helpful subtitles: **Playback & Experience**, **Data & Backup**, **Privacy & Diagnostics**, and **App & System**.
  - Replaced the laggy blurred header overlay with a clean solid theme-matched `TopAppBar`.
- **Top Inset Fix Across All Screens**:
  - Restored proper `AppBarHeight` top clearance for Settings, sub-screens, Playlists, Albums, Artists, History, Stats, and LocalMedia so content never overlaps the top bar, while keeping Search, Party, `youtube_browse/`, Ambient, Wrapped, and Login clean.

### Under the Hood

- Added stale APK pruning in `UpdateManager` so old update files don't accumulate in storage.
- Added JUnit unit tests (`UpdateManagerTest`, `UpdateVerifierTest`) and wired `testUniversalDebugUnitTest` into CI.

### Notes

- Update in the app: **Settings > Updater** or **Settings > About**, or download `Wavyn-Music-v4.6.0-universal.apk` below.
- Signed with **APK Signature Scheme v2 + v3** using the same certificate as `v4.5.6–v4.5.9` for clean in-place upgrades.
