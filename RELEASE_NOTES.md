# Wavyn Music v6.1.0

Major **BitChord-parity engine, R8 shrinking, lyrics, DSP, proxy, scrobbling & test-suite** upgrade — **Home, Player, and Search visual designs remain untouched**:

## Build, Size & Reliability (`targetSdk 36` + R8!)
- **R8 & Resource Shrinking Enabled**: Re-enabled `isMinifyEnabled = true` and `isShrinkResources = true` with merged keep rules in `proguard-rules.pro` and `-dontobfuscate` — cutting `arm64` APK size from **91.64 MB → 60.89 MB (-33.6%)** while keeping Firebase Crashlytics mapping uploads working!
- **`targetSdk 36`**: Bumped from `35` to `36` (`compileSdk 37`, `minSdk 26`).
- **146 Unit Tests (up from 8)**: Added 9 pure-JVM JUnit 4 suites covering `LyricsParsers`, `EqualizerCurve` / AutoEQ, `PeakLimiter`, `TransitionFilter`, `StreamChoice`, `SmartBufferProtocol`, `ProxyConfig` / `ProxyRouter`, `ListenBrainzManager`, and `ScrobbleOutbox` (all passing 146/146!).
- **5.38 MB Repo & Asset Cleanup**: Deleted 30 unused/corrupt PNGs, `Monarch-Wrapped.mp3`, `tv_banner.png`, and 9 dead Kotlin files; replaced `ic_launcher_monochrome_image` with a crisp adaptive vector and removed dead `widget.png` previewImage.
- **Branding Cleanup**: Replaced `"ECHO WRAPPED"` → `"WAVYN WRAPPED"`, cleaned `"Wavynmusic.fun"` references, removed dead upstream Discord/Telegram/website/Hall-of-Fame links, and updated `DiscordRPC` link to `https://github.com/Mannyyy-15/Wavyn-Music`.

## Pure-Kotlin Audiophile DSP & 10-Band EQ
- **10-Band Parametric / Cytomic SVF Equalizer**: 31 Hz – 16 kHz (`±12 dB`), **16 built-in presets** + Custom, preamp slider (`-12..+6 dB`), auto-recommended makeup gain, and **AutoEQ / EqualizerAPO ParametricEQ paste importer** (`Settings → Playback`).
- **Dedicated `LoudnessProcessor` + Speaker Bypass**: Smooth YouTube `loudnessDb`-based gain normalization (`-15..+3 dB`) with integrated stereo-linked **`PeakLimiter`** (`Double`-precision release — fixed a Float32 rounding stall near unity caught by unit tests!) and optional phone-speaker bypass.
- **`TransitionFilter`**: Pure-Kotlin 24 dB/oct Butterworth HP/LP + 3-band DJ EQ + damped feedback echo ready for seamless DJ transitions.
- **Smart `DefaultLoadControl` Tuning**: `500 ms` start playback buffer, `2 s` rebuffer resume, `30 s` back-buffer from keyframe, `8 MB` target buffer, and `15 min` max buffer when Smart Track Buffering is enabled.

## Streaming & PO-Token Hardening
- **`StreamChoice`**: Sticky 15-min per-`videoId` container/stream pin + 10-min substitute refusal cooldown to eliminate mid-track container mismatches.
- **Hardened `PoTokenWebView` + `PoTokenGenerator`**: Fixed concurrent JS global overwrites with unique request keys + IIFEs, added `onRenderProcessGone` recovery, single-shot init guard, `Mutex`-guarded per-session minter, inline BotGuard harness fallback, and wired live `PoTokenProvider` into `InnerTubeX` and legacy PO-token paths.
- **`SmartBufferProtocol`**: Pure-JVM `clen=` / `Content-Range` parser, metered/unmetered adaptive buffer sizing, and audio magic-byte validation.

## Parallel ISRC Lyrics Engine & Timing Offset
- **Unified Word & Syllable Model**: Added `LyricWord`, `LyricSyllable`, `LyricAlignment`, and `background` vocal lines across `LyricsEntry` and `Lyrics.kt`.
- **Real Format Parsers**: Added `parseTtmlLyrics` (including Android Expat stripped-prefix attributes), `parseEnhancedLrc` (A2 + `[bg:...]` + `<R>`/`v1:`/`v2:` + HTML entity decode), `parseKaraokeLrc` (NetEase YRC & QQ QRC), JSON envelope unwrapping, and YouTube noise-stripping search cleaners.
- **4 New Providers + Upgrades**: Added **`LrcRed`**, **`BiniLyrics`** (ISRC identify), **`Unison`**, and lazy **`Genius`**; added **`BetterLyrics Portato`**; upgraded `BetterLyrics` to keep raw TTML, `LyricsPlus` to race 6 mirrors with `syllabus`/agent preservation, and `SimpMusic` to query `v1/{videoId}` directly with `richSyncLyrics`.
- **Parallel Racing + ISRC + Cooldowns**: Concurrent provider racing with `SharedDocuments` URL dedup, `2.5 s` ISRC identify cache, ordered sync-tier scoring (`word > line > plain`), and preserved per-provider rate-limit/timeout cooldowns.
- **Lyrics Timing Offset (`-5.0 s .. +5.0 s`)**: Global default in `Settings → Content` and **per-track or global** adjustment directly in `LyricsMenu` (tap-to-seek stays aligned automatically!).

## ListenBrainz & Live Fail-Closed Proxy
- **ListenBrainz Scrobbling**: Token verification in `Settings → Content`, `playing_now` and official-threshold `single` listens, and a durable disk-backed **`ScrobbleOutbox`** (cap 200, exponential backoff `30s → 6h`, pauses safely on HTTP `401` without storing raw tokens).
- **Live HTTP / SOCKS5 Proxy**: Validated runtime `ProxyConfig` + `ProxyRouter` in `Settings → Network` with immediate reload across clients and optional **Fail-Closed** enforcement.

## Downloads
- **`Wavyn-Music-v6.1.0-arm64.apk`** — Recommended for modern 64-bit ARM phones (**R8-shrunk, 60.89 MB**).
- **`Wavyn-Music-v6.1.0-universal.apk`** — Compatible with all ABIs (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) (**R8-shrunk, 110.75 MB**, down from 141.5 MB).
