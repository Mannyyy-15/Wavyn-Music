# Wavyn Music v5.3.0

### Major UX Polish: Spotify Free Flow, Navbar Fix, Party Redesign & Personalized Search

- **Spotify Free Web Player Flow (`HTTP 403` Fix)**:
  - Spotify's 2026 Web API blocks free Developer apps with `HTTP 403: Active premium subscription required for the owner of the app`.
  - Made **Sign in with Spotify (Free)** (Web Player `sp_dc` cookie + GraphQL) the primary button in `SpotifyLoginScreen`, keeping OAuth PKCE as a secondary option for Premium dev accounts.
  - Added an actionable **"Switch to Web Player Sign-In"** card in `SpotifyHubScreen` whenever `HTTP 403` / Premium is detected.
- **Fixed Bottom Navbar Touch Pass-Through (`FluidSlidingNavigationBar`)**:
  - Outer navbar dock now consumes all stray taps so tapping near/around buttons (like Party) **never falls through to open the Player screen**.
  - Expanded each tab's clickable hit target to fill its full column cleanly.
- **Authentic Party / Listen Together Redesign (`ListenTogetherScreen`)**:
  - Transparent glass UI over the animated mesh background (no flat black patches).
  - Real `ConnectionState` status pill, real `viewModel.events` error/status feedback, persisted session reconnect strip, real current-track artwork preview, clipboard **Paste** button, host-only pending requests & kick controls, real per-user online/buffering indicators, and leave confirmation dialog.
- **Library Card Distinction (`LibraryMixScreen`)**:
  - Upgraded card & pill border clarity (`Color.White.copy(alpha = 0.14f)` in dark mode / `outlineVariant.copy(alpha = 0.65f)` in light mode), higher fill contrast, and subtle top-edge sheen.
- **Liked Songs / AutoPlaylist Top Gap (`AutoPlaylistScreen`)**:
  - Transparent-to-scrolled `TopAppBar` with scroll-aware title and tightened header padding (eliminates blank top slab).
- **Search Page Upgrades (`SearchScreen`)**:
  - **"Explore Your Wavyn"** is now **dynamic & personalized** from your real listening history (`Top Artist`, `On Repeat`, `Recent`), falling back to curated cards only when history is empty.
  - Upgraded all 16 **Mood & Genres** cards with vibrant 3-stop diagonal gradients, soft inner radial glow, subtle sheen, and crisp glass borders.

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.x` / `v5.2.x` (`com.manthan.wavyn.music`, `versionCode 530`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
