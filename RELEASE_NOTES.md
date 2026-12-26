# Wavyn Music v5.3.1

### UI Simplification & Polish

- **Spotify Login (`SpotifyLoginScreen`)**:
  - Removed the fake Windows desktop User-Agent (which triggered Spotify's `"Oops! Something went wrong"` error inside Android WebView).
  - Fixed the wrapped 2-line title → single-line `"Spotify Login"`.
  - Kept **"Sign in with Spotify (Free)"**, **"Paste sp_dc cookie from Chrome"**, and a subtle dismissible tip inside WebView mode.
- **Simplified Party Screen (`ListenTogetherScreen`)**:
  - Stripped down from 1,495 lines to a calm, dead-simple ~540-line screen over the transparent mesh background.
  - Top bar: **`Party`** + compact `Online` / `Connecting` / `Offline` status dot.
  - Landing: just **Your Name**, **Start a party**, and **Join a party** (with inline Paste & optional Rejoin pill).
  - In room: clean **Room Code** card (`Copy` / `Share`), **Now Playing** row, simple **People** list, and **Leave Room** button.
- **Native Library UI (`LibraryMixScreen`)**:
  - Replaced asymmetrical bento boxes with a **clean, uniform 2-column quick-access grid** matching Home's `LovedSongTile` aesthetic.
  - Removed boxed wrappers around saved playlist/album/artist grid items — artwork now sits cleanly on the mesh background.
  - Simplified the empty state to a centered icon + `"Nothing saved yet"`.
- **Search "Explore Your Wavyn" (`SearchScreen`)**:
  - Now shows **playlists only** (never single songs or artists).
  - Strictly filters for real non-blank cover images, pads with curated playlist cards featuring verified artwork + gradient/icon fallbacks so **no card ever shows blank**.

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.x` / `v5.2.x` / `v5.3.0` (`com.manthan.wavyn.music`, `versionCode 531`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
