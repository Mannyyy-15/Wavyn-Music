# Wavyn Music v5.1.1

### Hotfix: Google Sign-In Blank Screen

- **Fixed `LoginScreen` WebView blank/black screen**:
  - Switched to a proper `Scaffold` with a live loading progress bar (`LinearProgressIndicator`) and white WebView surface.
  - Replaced unsafe `loadUrl("javascript:...")` calls on every page finish with safe `evaluateJavascript(...)` scoped strictly to `music.youtube.com`.
  - Added a `SAPISID` cookie check and single-flight `isSavingAccount` guard so account info is fetched only once cookies are ready.
  - Added `onReceivedError` and `onRenderProcessGone` handling with an inline **Retry** banner.
- **Hardened Firebase Google Sign-In (`WavynFirebaseAuthManager`)**: caught `Throwable` around Credential Manager and Firestore profile sync so any SDK/network failure reports cleanly instead of crashing/blanking.
- **Fixed duplicate row in Profile drawer (`AccountSettings`)**: removed the stray duplicate "Connect YouTube Music" row outside the hero card.

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.0` (`com.manthan.wavyn.music`, `versionCode 511`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
