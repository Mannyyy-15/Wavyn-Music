# Wavyn Music v5.3.2

### Fixes: Double Top Blank Space & Now-Playing Row Highlight

- **Fixed double top blank space** across remaining `Scaffold` screens:
  - Removed duplicate `LocalPlayerAwareWindowInsets` from `Scaffold` / content in **`SpotifyPlaylistViewScreen`**, **`SpotifyLoginScreen`**, and **`LoginScreen`** so headers sit cleanly right under the status bar.
- **Highlighted active playing song in Spotify Playlists (`SpotifyPlaylistViewScreen`)**:
  - Matches by track ID **or** normalized title + primary artist (works even after Spotify tracks resolve to YouTube Music streams).
  - Highlights the playing row with a subtle Spotify-green pill surface, `GraphicEq` / `PlayArrow` indicator replacing the track number, and bold green title/duration.

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.x` / `v5.2.x` / `v5.3.x` (`com.manthan.wavyn.music`, `versionCode 532`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
