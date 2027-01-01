# Wavyn Music v6.4.0

**Much faster Home loading** and **BitChord-polished synced lyrics** (keeping all Translate, Romanize, word/syllable sync, and timing offset features intact):

## What's Improved
- **Parallel Home Loading (`HomeViewModel.kt`)**:
  - Replaced ~15 sequential YouTube Music requests with **parallel `coroutineScope` fan-out** (`accountPlaylists`, `YouTube.home()`, `YouTube.explore()`, artist recommendations, and song recommendations all fetch concurrently!).
  - Local Room sections emit immediately before any network call begins — eliminating the 3–4 second blank space below Home!
- **BitChord Lyrics Polish (`BitChordNowPlayingPlayer.kt`)**:
  - Added smooth top/bottom **edge-fade mask** (`BlendMode.DstIn`) and artwork-tinted gradient backdrop behind synced lyrics.
  - Reuses Wavyn's existing `InlineLyricsView` / `Lyrics.kt` directly (no rebuild) — preserving **Translate**, **Romanize**, **word/syllable sync**, **background vocals**, **duet alignment**, and **per-track/global timing offset**.

## Downloads
- **`Wavyn-Music-v6.4.0-arm64.apk`** — Recommended for modern 64-bit ARM phones.
- **`Wavyn-Music-v6.4.0-universal.apk`** — Compatible with all ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
