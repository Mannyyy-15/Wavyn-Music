# Wavyn Music v6.3.0

Exact **BitChord full-bleed Now Playing player** (without the volume bar) and **smooth critically damped open/close motion**:

## What's New
- **Full-Bleed BitChord Player (`BitChordNowPlayingPlayer.kt`)**: Rendered **unconditionally** in portrait mode (no longer hidden behind old saved `UseNewPlayerDesignKey = false` or `SliderStyleKey = SQUIGGLY` preferences!).
  - Full-bleed edge-to-edge album artwork dissolving seamlessly into the dark artwork backdrop, with paused-state scale spring.
  - Top drag handle pill (`38 × 5 dp`) and playback origin caption (`"Playing from ..."`).
  - **`BestPartPill`** centered directly above the title row when a real YouTube heatmap or lyrics chorus start is detected.
  - Bold marquee title, muted artist, subtle star like button, and naked **`...`** (`MoreHoriz`) opening your exact unchanged 3-dot **`PlayerMenu`**.
  - Live single-line synced lyric preview above the scrubber (tap to open full synced lyrics with compact mini-sleeve header).
  - Flat **capsule progress bar** (`7 dp` idle, `12 dp` dragging, no thumb knob) with elapsed / `-remaining` labels.
  - Bare large transport glyphs (**`ic_player_previous`**, **`ic_player_play` / `ic_player_pause`**, **`ic_player_next`**) with spring press bounce and **no volume bar**.
  - Clean bottom icon row: **`BitChordIcons.LyricsQuote`** | **`BitChordIcons.AirPlay`** (Audio Output) | **`BitChordIcons.Queue`** (with repeat/shuffle corner badge) + `"This phone"` label.
- **Smooth Open / Close Motion (`BottomSheet.kt`)**:
  - Updated `expandSoft()` / `collapseSoft()` to BitChord's exact critically damped spring (`Spring.DampingRatioNoBouncy`, `stiffness = 195f`).
  - Shared `LocalPlayerDock` instance reused instead of creating an isolated dock per sheet.

## Downloads
- **`Wavyn-Music-v6.3.0-arm64.apk`** — Recommended for modern 64-bit ARM phones.
- **`Wavyn-Music-v6.3.0-universal.apk`** — Compatible with all ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
