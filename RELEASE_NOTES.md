# Wavyn Music v4.5.8

### What's New

- **Party tab**: the bottom navigation bar now has a Party tab for listening together. Create a room or join with a code, and everyone hears the same song and playlist in sync.
- **Better party join**: saved username, auto-approved join requests by default, and pending requests shown to the host.
- **Removed voice search and Find**: the microphone button in search and the song recognition feature are gone.
- **Security & updater fixes**: HTTPS host/SHA-256/signing certificate verification in `UpdateVerifier`, architecture-matched APK asset selection and resource cleanup in updaters, safer database migrations, and backup rules no longer include private app data.

### Bug Fixes & Performance Improvements

- **Search & navigation**: fixed `?filter=playlists` handling in online search, fixed Back press dismissing active search overlay instead of jumping to Home, fixed collapsed `TopSearch` width sizing, and kept `FluidSlidingNavigationBar` highlights synced across nested Library/Home routes.
- **Faster search**: parallelized search suggestions and song search queries (`OnlineSearchSuggestionViewModel`), added bounded `recentEvents` history queries, and reset immediately to Recent Songs when clearing the query.
- **Player & rendering**: fixed an `ImageLoader` leak in `BottomSheetPlayer`, paused background animations in `WaveformSeekbar` and `MiniPlayer` when playback stops, replaced unbounded color maps with `LruCache` and moved per-frame mesh shaders to `drawBehind`, respected the `DarkMode` preference in `LyricsScreen`, guarded null albums in Home recommendations, and fixed UTF-8 bullet encoding in Release Notes.
- **Web player**: real audio analyser data, queue auto-advance and repeat-mode wiring, connected sidebar search input and `"See all"` artists navigation, added `Settings` & mobile `Library` route handling, and wired the Full Player volume slider.

### Notes

- Party uses the public Meowery server. All listeners need a stable internet connection.
- Update in the app: Settings > About > Check for updates.
