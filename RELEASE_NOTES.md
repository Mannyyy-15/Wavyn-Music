# Wavyn Music v4.6.1

### Bug Fixes & UI Polish (From Video Review)

- **Bottom Nav `Search` Pill Bleed Fixed**: added an opaque base surface under the active pill gradient in `FluidSlidingNavigationBar` so colorful album/genre art no longer bleeds through the active tab pill.
- **Search Results Transition Ghosting Fixed**: added a solid theme background to `OnlineSearchResult` so shimmer placeholders and results no longer show Mood & Genres cards underneath.
- **Stale Live Search Results Fixed**: cleared previous suggestions/items immediately when typing a new query and removed the unrelated `recommendedItems` fallback so wrong tracks never flash mid-typing.
- **`Player & Audio` Opens Expanded**: the primary section now starts open so the screen feels complete right away.
- **Party Status Clarity**: changed the disconnected top-bar pill label from `"Offline"` to `"Tap to connect"` (and `"Tap to retry"` on error).
- **Updater Polish**: replaced the heavy blurred top bar overlay with a clean solid theme-matched `TopAppBar`.

### Notes

- Update in the app: **Settings > Updater** (or **Settings > About**), or download `Wavyn-Music-v4.6.1-universal.apk` below.
- Signed with **APK Signature Scheme v2 + v3** using the same certificate as `v4.5.6–v4.6.0` for clean in-place upgrades.
