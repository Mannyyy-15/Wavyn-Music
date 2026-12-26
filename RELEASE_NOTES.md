# Wavyn Music v5.2.2

### Hotfix: Instant Home Tab Switching (No Skeleton Reload)

- **Fixed Home reloading skeleton for 3–4s on every tab switch**:
  - `MainActivity` was calling `popUpTo(navController.graph.id) { inclusive = true }` whenever navigating back to Home (in both bottom nav bars and Back handlers on Search/Party), which **destroyed `HomeViewModel`** and forced a full reload from scratch every single time you switched from Library back to Home.
  - Switched all 4 Home navigation calls to `saveState = true`, `launchSingleTop = true`, `restoreState = true` so `HomeViewModel`, loaded sections, and scroll position stay cached in memory — switching Home ↔ Library is now instant!

### Notes

- Installs **in place** over `v5.0.0` / `v5.1.x` / `v5.2.x` (`com.manthan.wavyn.music`, `versionCode 522`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
