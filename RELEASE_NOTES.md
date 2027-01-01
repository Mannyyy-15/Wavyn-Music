# Wavyn Music v6.2.0

Real visual **BitChord icon & player parity** update — fixing the exact spots missed in `v6.1.1`:

## What's Fixed
- **Active Bottom Navbar Icons (`MainActivity.kt`)**:
  - Replaced thin outlined `SfIcons` with BitChord's exact solid **`BitChordIcons.Home`**, **`Icons.Rounded.Groups`** (`Party`), **`BitChordIcons.TabLibrary`**, and **`BitChordIcons.TabSearch`** inside the active liquid-glass navbar.
- **MiniPlayer Next Button (`WavynGlassNavBar.kt`)**:
  - Switched `Icons.Rounded.SkipNext` to BitChord's exact double fast-forward triangles (**`ic_player_next`**).
- **BitChord-Style Player Default (`Player.kt`)**:
  - Flipped default player layout to BitChord style (`UseNewPlayerDesignKey = true`) and default slider to the clean capsule bar (`SliderStyle.DEFAULT`).
  - Wired BitChord's exact bare **`ic_player_previous`**, **`ic_player_play`**, **`ic_player_pause`**, and **`ic_player_next`** transport glyphs (no giant white circle, no volume bar).
  - Replaced bottom utility row icons with **`BitChordIcons.LyricsQuote`**, **`BitChordIcons.Queue`**, **`BitChordIcons.QueueRepeat` / `QueueRepeatOne`**, and **`BitChordIcons.Shuffle`**.
  - Added **`BestPartPill`** directly above the title row (shows when real YouTube heatmap or lyrics chorus start is detected).
  - Updated `...` more button to `Icons.Rounded.MoreHoriz` while keeping the 3-dot `PlayerMenu` design unchanged.

## Downloads
- **`Wavyn-Music-v6.2.0-arm64.apk`** — Recommended for modern 64-bit ARM phones.
- **`Wavyn-Music-v6.2.0-universal.apk`** — Compatible with all ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
