# Wavyn Music v5.4.1

### App-Wide Button States, Contrast & Smooth Transitions

- **Player (`Player.kt`)**:
  - Fixed confusing **Video / Shuffle / More** buttons (previously all solid white circles):
    - **OFF**: subtle translucent glass circle (`white @ 14%`) with muted icon.
    - **ON**: crisp **solid white circle** with dark icon (`#0E1117`) **plus** a `4.dp` white indicator dot underneath.
  - Added smooth `180ms` `animateColorAsState` transitions across Video, Shuffle, Repeat, Like, and More buttons.
  - **Repeat**: muted when OFF, bright with indicator dot when ALL/ONE.
  - **Like / Favorite**: vibrant rose (`#FF4D6D`) with a subtle spring pop animation when liked.
- **Lyrics Screen (`LyricsScreen.kt`)**:
  - Upgraded **Repeat & Shuffle** (both Portrait & Landscape) with smooth `180ms` pill fill, tint transitions, and active indicator dots.
- **MiniPlayer (`MiniPlayer.kt`)**:
  - Added spring press scale + animated enabled/disabled tints for Play/Pause, Skip Previous, and Skip Next.
  - Fixed `LegacyMiniPlayer` contrast on light album-art gradients via luminance-aware animated text/icon colors.
- **Bottom Navbar, Search & Library (`FluidSlidingNavigationBar.kt`, `OnlineSearchResult.kt`, `LibraryScreen.kt`)**:
  - Unified dark/light active vs inactive contrast with smooth `180ms` `animateColorAsState` transitions across all navigation tabs, Search filter pills, and Library filter pills.

### Notes

- Installs **in place** over `v5.0.0`–`v5.4.0` (`com.manthan.wavyn.music`, `versionCode 541`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
