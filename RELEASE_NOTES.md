# Wavyn Music v5.6.0

### Major Feature: Spotify-Style 5-Step Onboarding & First-Load Personalization

Addresses every item from the `WAVYNN ISSUES` list:

- **Welcome Screen**: Wavyn glowing emblem, feature highlights (`Ad-free Audio`, `Synced Lyrics`, `Listen Together`), **`Get Started`**, and clickable **Terms** & **Privacy Policy** dialogs.
- **Profile & Account Setup**: native **Google Sign-In** picker (Credential Manager), **Email / Phone OTP** auth (`WavynAuthDialog`), or quick **Guest Display Name**.
- **Languages & Genres Picker**: selectable language pills (`Hindi`, `English`, `Punjabi`, `Marathi`, `Tamil`, `Telugu`, `Malayalam`, `Bengali`, `Korean`, `Spanish`) and vibrant gradient-tinted genre cards (`Bollywood`, `Pop`, `Hip-Hop`, `Lo-Fi`, `Indie`, `R&B`, `Rock`, `EDM`, `Classical`, `Acoustic`, `Ghazal`, `Devotional`).
- **Favorite Artists Picker**: live debounced YouTube Music artist search + curated starter artists with circular artwork & vibrant gradient-initial fallbacks (zero blank cards).
- **Terms & Conditions + Privacy Policy**: readable in-app scrollable legal dialogs, required acceptance checkbox, and clear Android 13+ app-private download / notification permission explanation (`DownloadPermissionHelper`).
- **Instant Personalized Home Feed (`HomeViewModel.kt`)**: saves onboarding tastes to DataStore and immediately seeds your first Home screen's `Similar Recommendations` from your chosen artists & genres!
- **Clean Sequential Permission Prompts (`MainActivity.kt`)**: removed the competing duplicate `POST_NOTIFICATIONS` request from `onStart()` (which caused Android to drop the rest of the batch until the 2nd/3rd launch). Now requests permissions **once in one clean sequence after onboarding completes**, skipping `RECORD_AUDIO` (visualizer defaults Off) and skipping legacy Location prompts on Android 13+.
- **Wavyn Logo in All Notifications (`MainActivity.kt`, `UpdaterSettings.kt`, `UpdateCheckWorker.kt`, `ListenTogetherClient.kt`)**: replaced generic update/group icons with Wavyn's `small_icon` status-bar logo and full-color `wavyn_logo_new` large icon.

### Notes

- Installs **in place** over `v5.0.0`–`v5.5.3` (`com.manthan.wavyn.music`, `versionCode 560`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
