# Wavyn Music v5.7.0

A major **playback, lyrics & audio engine** upgrade — leaving the app UI layout untouched:

- **Best-in-Class Lyrics Engine & Fade Overhaul**:
  - Raised lyrics LRU cache (`3` → `40` tracks) for instant lyrics switching.
  - Added per-provider `4s` timeout and automatic `5-minute` rate-limit/error cooldown (403/429/503) so a slow or blocked lyrics provider never delays playback or lyrics.
  - Rebuilt `FADE`, `APPLE`, `KARAOKE`, and `VIVIMUSIC_1` lyric sweeps with smooth feathered edges, refined Apple Music depth-of-field blur/alpha hierarchy, capped line durations (`≤ 7.5s` so long guitar solos don't stretch fades), fixed the abrupt 90% karaoke brightness flash, and added animated `• • •` **instrumental break** rendering for `♪` / `[Music]` lines.
- **Real 0–12s Equal-Power Crossfade**: Wired `CrossfadeEnabledKey`, `CrossfadeDurationKey`, and `CrossfadeGaplessKey` in `MusicService` with equal-power cosine/sine volume ramps (skipping same-album tracks when gapless is enabled).
- **Smart Track Buffering** *(toggle, default off)*: Buffers up to 5 minutes forward and 3 minutes back for zero-stall seeking and resilience against brief network drops.
- **Per-Network Audio Quality**: Separate Wi-Fi and Mobile Data quality selectors; `AUTO` now properly selects balanced `96 kbps` on metered cellular and up to `256 kbps` on Wi-Fi.
- **Stats for Nerds**: Added live `AudioPlaybackStats` tracking (codec, bitrate, sample rate, stream client, metered status) and settings toggle.
- **Double-Tap Artwork ±10s**: Upgraded artwork double-tap seek from 5s to 10s with safe `C.TIME_UNSET` duration clamping.
- **Enhanced Home Screen Widget**: Added live progress bar, Like toggle, `-10s`, and `+10s` skip buttons directly on the widget.
- **Link-Based Playlist Importer**: Added `PlaylistLinkImporter` supporting public links from YouTube/YT Music, Spotify, Deezer, Apple Music, Tidal, and JioSaavn.
