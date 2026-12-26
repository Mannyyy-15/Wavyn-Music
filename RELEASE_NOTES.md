# Wavyn Music v5.2.0

### Spotify Login Fix, Top Bar Profile Picture & Complete Library Redesign

- **Fixed Spotify Login**:
  - Updated `SpotifyApiService.getMe()` to call official REST **`GET https://api.spotify.com/v1/me`** first (previously only called internal Web Player GraphQL, which rejected OAuth 2.0 PKCE tokens), and switched REST calls for playlists/liked tracks to clean Bearer headers.
  - Added `CloudflareDnsResolver` and real Spotify JSON error parsing (`error_description` / `error`) to `SpotifyOAuthHelper` with a standard browser fallback if Chrome Custom Tabs isn't available.
  - Redesigned `SpotifyLoginScreen` with a clean **Continue with Spotify** button so Chrome Custom Tabs PKCE never fights the legacy WebView `sp_dc` cookie poller (WebView & manual cookie remain available as explicit fallbacks).
  - Hardened `wavynmusic://spotify-callback` deep-link handling in `MainActivity`.
- **Top Bar Profile Picture Fix**:
  - `MainActivity` now reads your Google Sign-In `photoUrl` from `WavynFirebaseAuthManager.currentUser` (prioritizing Google PFP → Spotify avatar → YouTube Music avatar) so your real profile photo appears in the top bar.
- **Complete Library Redesign (`LibraryScreen` & `LibraryMixScreen`)**:
  - Stripped dead code & unused placeholders.
  - New bold **Library** header with live non-zero collection stats subtitle.
  - Sleek single-row translucent **filter pills** (`Songs`, `Playlists`, `Albums`, `Artists`, `Local Media`).
  - Signature **bento quick-access layout**: featured gradient **Liked Songs** hero card beside stacked **Downloads** and **My Top** glass cards, plus conditional **Spotify Liked** and **Local Media** cards.
  - Clean **Your Collection** section with glass sort pill, grid/list toggle, `From Spotify` grouping, translucent grid frames, and a minimal empty-state card — all transparent over the animated mesh background.

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.x` (`com.manthan.wavyn.music`, `versionCode 520`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
