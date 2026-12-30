# Wavyn Music v5.6.1

- **Fixed Onboarding Flash on App Launch**: Waits for `OnboardingCompletedKey` from DataStore before deciding whether to show onboarding (`null` → dark launch frame, `false` → onboarding, `true` → main app + post-onboarding permissions). Returning users will no longer see onboarding flash on cold start.
- **Redesigned Onboarding Experience**: Rebuilt all 5 steps with a calm, editorial OLED-dark (`#080A0F`) aesthetic, gentle ambient breathing aura, ultra-thin `2.dp` hairline progress bar, frosted glass surfaces with `0.5.dp` borders, high-contrast white pill CTAs, crisp white selected states, and muted corner-sheen genre cards.
- **Preserved Full Onboarding Functionality**: Google/Email/Phone Firebase Auth, guest display name, languages & genres personalization, live YouTube Music artist search, and Terms/Privacy dialogs remain intact.
