# Wavyn Music v4.6.2

### What's New

- **Background Update Notifications (`WorkManager`)**: Wavyn now automatically checks for new releases in the background every 15 minutes (when online) and sends a notification even when the app is closed — no need to open the app first. *(Respects your "Automatically check for updates" toggle and avoids duplicate alerts for the same version.)*
- **Stats Page Redesign**:
  - Transparent `TopAppBar` so the animated mesh gradient flows seamlessly across the entire screen.
  - Big **Hero Listening Time Card** with Plays, Songs, Artists, Albums & inline **Shuffle** button.
  - Side-by-side **#1 Song** and **#1 Artist** spotlight cards.
  - Clean numbered vertical **Top Songs** list (1, 2, 3…) and properly padded **Top Artists** & **Top Albums** rows.
  - Removed the overlapping `Random` floating button.
- **Search Results Gap Fixed**: removed the duplicate `AppBarHeight` padding that caused a large blank gap between `Songs / Albums` and the first song, and made the chip row blend smoothly with the gradient.
- **Google Login Cookie Persistence**: stopped wiping WebView cookies every time `LoginScreen` opens so previously signed-in Google accounts stay remembered.

### Notes

- Update in the app: **Settings > Updater** (or **Settings > About**), or download `Wavyn-Music-v4.6.2-universal.apk` below.
- Signed with **APK Signature Scheme v2 + v3** using the same certificate as `v4.5.6–v4.6.1` for clean in-place upgrades.
