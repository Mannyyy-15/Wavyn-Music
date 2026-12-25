# Wavyn Music v5.0.0

### Major Milestone Release

- **New Package Identity**: changed `applicationId` from `iad1tya.echo.music` to **`com.manthan.wavyn.music`**.
  - **Important:** Because this is a new Android package name, install `Wavyn-Music-v5.0.0-universal.apk` as a fresh install (and uninstall the old `v4.x` app afterward). All future `v5.x` updates will install smoothly in place!
- **Firebase Auth & Firestore (`wavyn-music`)**:
  - **Native Google Sign-In** via Android **Credential Manager** (real bottom-sheet picker showing your phone's Google accounts).
  - **Email / Password** sign-in & sign-up.
  - **Phone Number OTP** verification.
  - **Firestore user profile sync** (`users/{uid}`) secured with owner-only `firestore.rules`.
- **Spotify Chrome Custom Tabs + OAuth 2.0 PKCE**: fast login reusing your Chrome session, autofill, and account picker (`wavynmusic://spotify-callback`, no Client Secret stored in app).
- **Faster, More Reliable Playback (`Source error` Fix)**:
  - Reordered stream fallback clients to prioritize fastest, highest-reliability clients (`ANDROID_MUSIC`, `IOS`, `IOS_MUSIC`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`) over failing `MOBILE`/`ANDROID_VR` clients.
  - Added strict fail-fast timeouts (`4s` connect/read, `6s` call timeout) so dead fallback URLs never stall song startup.
  - Kept `AUTO` quality at `HIGH` for consistently crisp audio playback.

### Notes

- Download `Wavyn-Music-v5.0.0-universal.apk` below for the fresh install.
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
