# AGENTS.md — Wavyn Music Engineering & Release Guide

Instructions for AI coding agents (OpenCode, Antigravity, Codex, etc.) working in `Mannyyy-15/Wavyn-Music`.

---

## 1. Hard Rules (Never Violate)

1. **NEVER publish an empty GitHub Release.**
   - A release tag (`vX.Y.Z`) without attached, verified `.apk` assets breaks the in-app updater (`UpdateManager.fetchLatestRelease()` returns `downloadUrl = null`).
   - Running `:app:compileUniversalDebugKotlin` is **NOT** enough for a release. Always run unit tests, build **both** `arm64` and `universal` **release** APKs, verify them, and attach them to the release.
2. **NEVER change `applicationId` or signing key.**
   - `applicationId`: `com.manthan.wavyn.music`
   - Expected signer SHA-256: `19c87093b1a6d8649c5e4d572c2b71e99d2832e166a756f217773753c8e20cfd` (`~/.android/debug.keystore`)
   - Changing either breaks in-place upgrades and causes `UpdateVerifier.verifyApkSignature()` to reject updates.
3. **NEVER commit local/generated/secret files.**
   - Do **NOT** stage or commit: `app/google-services.json`, `*.apk`, `*.idsig`, `reference/`, `innertube/bin/`, `kugou/bin/`, `.settings/`, `.vscode/`, `hs_err_pid*.log`, `replay_pid*.log`.
   - Always use explicit `git add <paths>` and inspect `git diff --cached --stat` before committing.
4. **NEVER leave draft/uncompiled `.kt` files inside `app/src/main/kotlin/`.**
   - They break the next Gradle compile even if unreferenced.
5. **Respect `reference/BitChord/` as strictly read-only.**
   - Never edit files inside `reference/BitChord/`.
6. **Respect the 7.8 GB RAM host.**
   - Build **one Gradle variant at a time** (do NOT combine `assembleArm64Release assembleUniversalRelease` in one command).
7. **Do NOT alter `HomeScreen.kt`, `Player.kt`, `MiniPlayer.kt`, or `SearchScreen.kt` visual designs** unless the user explicitly asks.

---

## 2. Current Stack & Constraints

- **App version**: see `app/build.gradle.kts` (`versionCode`, `versionName`)
- **SDKs**: `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`
- **Toolchain**: AGP `8.13.1`, Gradle `9.4.0`, Kotlin `2.4.21`, KSP2 `2.3.16`, Hilt `2.58` (with `kotlin-metadata-jvm:2.5.0` resolutionStrategy), `com.android.tools:r8:8.13.23`
- **Release shrinking**: `isMinifyEnabled = true`, `isShrinkResources = true`, `isCrunchPngs = false` (required because `wavyn_logo.png` / `wavyn_logo_new.png` are JPEG bytes named `.png`). `-dontobfuscate` is set in `app/proguard-rules.pro`.
- **In-app updater**:
  - Reads `https://api.github.com/repos/Mannyyy-15/Wavyn-Music/releases/latest` in `app/src/main/kotlin/iad1tya/echo/music/utils/UpdateManager.kt`.
  - Picks the APK asset matching `BuildConfig.ARCHITECTURE` (`arm64` or `universal`), falling back to `universal`.
  - Verifies HTTPS GitHub host, SHA-256 digest (when published), and signing cert via `UpdateVerifier.kt`.
  - `UpdaterSettings.kt` shows a Toast and opens `RELEASES_PAGE_URL` if `downloadUrl == null`.
- **Serialization note**: `kotlin.serialization` compiler plugin is **NOT** applied in `app/build.gradle.kts`. Use `kotlinx.serialization.json` DOM builders/parsers (`JsonObject`, `buildJsonObject`, `Json.parseToJsonElement`), **NOT** `@Serializable` annotations in `:app`.
- **Windows shell**: PowerShell 5.1 does not support `&&` or `||`. Use `; if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }`.

---

## 3. Exact Build, Test & Verify Workflow

### Step 1 — Run Unit Tests (must pass 100%)
```powershell
.\gradlew.bat :app:testArm64DebugUnitTest --console=plain
```
Check XML summary:
```powershell
Get-ChildItem "app/build/test-results/testArm64DebugUnitTest" -Filter "TEST-*.xml" | ForEach-Object {
  [xml]$x = Get-Content $_.FullName
  $s = $x.testsuite
  "$($s.name): tests=$($s.tests) failures=$($s.failures) errors=$($s.errors)"
}
```

### Step 2 — Build `arm64` Release APK (separately)
```powershell
.\gradlew.bat :app:assembleArm64Release -x lintVitalArm64Release -x lintVitalAnalyzeArm64Release -x lintVitalReportArm64Release --console=plain
Copy-Item "app/build/outputs/apk/arm64/release/app-arm64-release.apk" "Wavyn-Music-v<VER>-arm64.apk" -Force
```

### Step 3 — Build `universal` Release APK (separately)
```powershell
.\gradlew.bat :app:assembleUniversalRelease -x lintVitalUniversalRelease -x lintVitalAnalyzeUniversalRelease -x lintVitalReportUniversalRelease --console=plain
Copy-Item "app/build/outputs/apk/universal/release/app-universal-release.apk" "Wavyn-Music-v<VER>-universal.apk" -Force
```

### Step 4 — Verify EVERY APK Before Uploading
```powershell
$bt = (Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools" | Sort-Object Name -Descending | Select-Object -First 1).FullName
foreach ($apk in @("Wavyn-Music-v<VER>-arm64.apk", "Wavyn-Music-v<VER>-universal.apk")) {
  & "$bt\zipalign.exe" -c -P 16 4 $apk        # must exit 0
  & "$bt\apksigner.bat" verify --print-certs $apk  # SHA-256 must match 19c87093...
  & "$bt\aapt2.exe" dump badging $apk | Select-Object -First 3
}
```

### Step 5 — Check ABIs in Both APKs
```powershell
Add-Type -AssemblyName System.IO.Compression.FileSystem
foreach ($apk in @("Wavyn-Music-v<VER>-arm64.apk", "Wavyn-Music-v<VER>-universal.apk")) {
  $z = [IO.Compression.ZipFile]::OpenRead((Resolve-Path $apk).Path)
  Write-Host "$apk ABIs:"
  $z.Entries | Where-Object { $_.FullName -like "lib/*" } | ForEach-Object { ($_.FullName -split "/")[1] } | Sort-Object -Unique
  $z.Dispose()
}
```
- `arm64` must contain `arm64-v8a`.
- `universal` must contain `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.

### Step 6 — Commit, Tag, Push & Publish Release WITH APKs
```powershell
# Stage ONLY intended source/config/doc files
git add RELEASE_NOTES.md app/build.gradle.kts ...
git diff --cached --stat
git commit -m "v<VER>: concise summary"
git tag -a v<VER> -m "Wavyn Music v<VER>"
git push origin main v<VER>

# Attach BOTH APKs (NEVER create a release with empty assets!)
gh release create v<VER> "Wavyn-Music-v<VER>-arm64.apk" "Wavyn-Music-v<VER>-universal.apk" --title "Wavyn Music v<VER>" --notes-file RELEASE_NOTES.md --latest

# Or attach to an existing tag:
gh release upload v<VER> "Wavyn-Music-v<VER>-arm64.apk" "Wavyn-Music-v<VER>-universal.apk" --clobber

# Confirm assets are actually attached on GitHub!
gh release view v<VER> --json tagName,assets
```

---

## 4. Quick Checklist for Fixing Common Mistakes

- **In-app "Update" button does nothing:** Run `gh release view <latestTag> --json assets`. If `assets` is `[]`, build and upload both `arm64` and `universal` release APKs.
- **R8 missing class error:** Read `app/build/intermediates/mapping/<flavor>Release/minify<Flavor>ReleaseWithR8/missing_rules.txt` and add targeted `-dontwarn` or `-keep` rules in `app/proguard-rules.pro`.
- **New preference key not compiling:** Add it in `app/src/main/kotlin/iad1tya/echo/music/constants/PreferenceKeys.kt` and collect it off Main (`Dispatchers.IO`) in `MusicService.kt` / `App.kt`.
- **ADB on Xiaomi / MIUI fails streamed install:** Use `& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r -d --no-streaming <apk>`.
