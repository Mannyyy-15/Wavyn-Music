# Wavyn Music v5.5.3

### Fix: Rock-Solid Bottom Tab Navigation & Back Stack

- **Fixed Search tab becoming unresponsive after switching `Library → Home → Library → Search`**:
  - Root cause: previous navigation calls used `popUpTo(navController.graph.id)` instead of `popUpTo(navController.graph.findStartDestination().id) { inclusive = false }`, which could corrupt saved tab back stacks when returning to Home.
  - Added a single clean `navigateToTopLevel(route)` helper in `MainActivity.kt` following official Jetpack Navigation Compose best practices:
    - **`Home`** always stays anchored at the bottom of the back stack (never popped → `HomeViewModel` stays 100% alive, instant tab switching with zero skeleton reload!).
    - **`Search`**, **`Library`**, and **`Party`** cleanly save/restore state relative to `findStartDestination()` with `launchSingleTop = true`.
- **Fixed app exiting directly from Library**:
  - Added a `BackHandler` on `Screens.Library.route` (alongside `Search` and `Party`) so pressing Back on Library always returns cleanly to **Home** instead of closing the app.

### Notes

- Installs **in place** over `v5.0.0`–`v5.5.2` (`com.manthan.wavyn.music`, `versionCode 553`).
- Signed with **APK Signature Scheme v2 + v3** (`SHA-256: 19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd`).
