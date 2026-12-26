# Changelog

All notable changes to Vera Open will be documented in this file.

## [5.0.0] - 2026-12-26

### Added & Fixed
- **Windows Desktop App & Zero-Play-Protect-Block Web App (PWA)**:
  - Published **Vera Sky PWA** (`docs/index.html`, `manifest.webmanifest`, `sw.js`, `icon.svg`) ready for **GitHub Pages** (`https://raghul-cp.github.io/vera/`). Install directly in **Windows Edge/Chrome** or **Android Chrome** ("Install app") with **zero Play Protect blocking** and full offline caching.
  - Added native Go **Windows desktop launcher (`windows/main.go` → `VeraSky.exe`)** + offline `VeraSky-Standalone.html` packaged as **`VeraSky-Windows-v5.0.0.zip`**.
  - Added browser-native free **Story Video `.webm` export** (`canvas.captureStream` + `MediaRecorder`), **1080×1350 PNG Poster download**, Link & Views Analyzer, Smart Home Studio, and Stock & ETF Growth Analyzer right in the PWA!
- **Play-Protect-Friendly Standard Android APK Flavor (`standard` vs `full`)**:
  - Removed **`BIND_ACCESSIBILITY_SERVICE`** and global `usesCleartextTraffic="true"` from the default **`standard` APK (`vera-sky-v5.0.0-standard.apk`)** — eliminates Google Play Protect's Enhanced Fraud Protection auto-block triggered by sideloaded APKs declaring Accessibility services.
  - Added strict HTTPS-first `network_security_config.xml` (cleartext restricted to local home-hub hostnames only).
  - Kept optional `VeraAccessibilityService` in the separate power-user **`full` flavor (`vera-sky-v5.0.0-full-accessibility.apk`)**.

## [4.0.0] - 2026-12-25

### Changed & Fixed
- **Fixed `"App not installed"` Conflict**: Changed `applicationId` to **`com.vera.sky`** (app label **Vera Sky**) so it installs cleanly side-by-side without signature conflict against any previously installed `com.vera.open` build.
- **Broad Android OEM Compatibility**: Set `targetSdk = 34`, `android:extractNativeLibs="true"`, and explicit **V1 + V2 + V3 APK signing** verified with `zipalign -c -p 4` and `apksigner verify --verbose`.
- **ChatGPT Sky Fluid Voice Orb Redesign**: Upgraded the zero-text voice orb into a celestial liquid-cloud Sky sphere with morphing organic silhouette, swirling clipped clouds, glass specular highlights, and silky expanding aurora ripples (keeping all v3.2.0 Tamil JARVIS, Voice Approvals, Link Workflow, Views Audit, 10-min Script-to-MP4 Engine, Auto Poster Studio, and Stock & ETF Growth Analyzer features intact).
- Zero Kotlin deprecation warnings (`AutoMirrored` icons).

## [3.2.0] - 2026-12-25

### Added
- **Auto Business Poster Studio (`PosterGenerator` + `BusinessAutoPanel`)**:
  - Generates real **1080×1350 PNG** offer posters on-device using free photorealistic AI backgrounds + luxury dark-gold editorial frame, store name, offer badge, headline, caption, and CTA bar.
  - Saves automatically to Phone Gallery (`Pictures/Vera`), supports 1-tap Share to WhatsApp/Instagram via `FileProvider`, and handles Tamil/English voice commands (*"25% offer Diwali போஸ்டர் ரெடி பண்ணு"*).
  - Includes pending customer review approval queue with **Approve & Send to WhatsApp**.
- **Stock & ETF Side Growth Analyzer (`StockAnalyzerPanel`)**:
  - Accessible from the sleek translucent 📈 icon on the right edge of the zero-text Arc-Reactor Orb screen.
  - Scans live Indian & US ETFs/stocks (`NIFTYBEES.NS`, `GOLDBEES.NS`, `RELIANCE.NS`, `TCS.NS`, `HDFCBANK.NS`, `SPY`, `QQQ`, `NVDA`) via Yahoo Finance public chart API.
  - Ranks assets by **Growth Score (0–100)** combining `MA20`, `MA50`, `RSI-14`, and `MACD`, with 1-tap Tamil spoken readout and educational risk disclaimer.

## [3.1.0] - 2026-12-25

### Added
- **Built-In Open-Source 10-Minute Script → Real H.264 `.mp4` Video Pipeline (`StoryScriptPlanner` + `Mp4VideoEncoder`)**:
  - Generates full Tamil/English multi-scene storyboards (1 to 10 minutes / up to 50 scenes = 600 seconds) with zero paid API keys and zero alternate apps.
  - Fetches unique photorealistic hero stills via free zero-key image generation (with rich atmospheric procedural fallback offline).
  - Encodes real playable **H.264/AVC `.mp4`** directly on-device using Android's native hardware **`MediaCodec` + `MediaMuxer`** with Ken-Burns zoom/pan motion, soft crossfades, and burned-in Tamil/English subtitle narration (memory-safe even for 10-minute videos).
  - Saves finished `.mp4` directly to phone Gallery (`Movies/Vera`) via `MediaStore` and auto-plays full-screen.
  - Voice parser detects durations in Tamil & English (*"10 மினிட்ஸ் ஸ்டோரி வீடியோ..."*, *"5 minute script video about..."*).

## [3.0.0] - 2026-12-25

### Added
- **Tamil-First Tony Stark JARVIS Persona**: Defaults to natural spoken **தமிழ் (`ta-IN`)** addressing the user as **பாஸ் / boss**, backed by a live zero-key conversational AI brain (Pollinations OpenAI-compatible endpoint) + BYO LLM (`OpenAI`, `Claude`, `Gemini`, `Ollama`) with rolling multi-turn conversation memory.
- **Voice-Only Approval Flow**: Sensitive actions (unlocking doors, calling/dialing, WhatsApp messaging, screen lock, wipe memory) ask for confirmation **by voice** (warm Stark gold pulsing orb) — simply speak **"ஆமா / சரி / பண்ணு / Yes"** or **"வேண்டாம் / No"**.
- **Universal Link Paste & Share Workflow (`LinkWorkflowEngine`)**: Share any YouTube, Instagram, GitHub, or web link directly into Vera (`ACTION_SEND`) or tap the top-center 🔗 icon to paste from clipboard — Vera inspects real metadata and **asks by voice in Tamil** what task to execute.
- **YouTube & Instagram Views Growth Analyzer (`CreatorGrowthEngine`)**: Diagnoses low-views titles/hooks/SEO, gives Tamil growth fixes, and asks by voice whether to immediately generate a fresh realistic video.
- **Live ETF / Stock Signal Engine (`MarketSignalEngine`)**: Pure-Kotlin port of `MA20`, `MA50`, `RSI-14`, and `MACD` analysis (inspired by `raghul-cp/trading-ai-agent`) using Yahoo Finance public chart data.
- **Android Accessibility Service (`VeraAccessibilityService`)**: Hands-free voice navigation (home, back, recents, notifications, quick settings), scrolling, reading visible screen text, tapping labeled controls, screenshots, and locking screen.
- **Persistent Voice Memory (`VeraMemoryStore`)**: Remember/recall/forget facts by voice plus daily Tony Stark greeting.
- **Multi-Step Command Chaining**: Run chained tasks in one sentence (e.g. *"Turn on flashlight and open YouTube"*).
- **Tony Stark Arc-Reactor HUD**: Upgraded 60-tick precision bezel, counter-rotating wedges, expanding sonar shockwaves, 48-bar audio equalizer, triangular reactor aperture core, and stronger `JarvisHaptics`.
- **Strict Silent Owner-Only Voice Lock**: When enrolled, non-owner voices receive zero spoken reply and zero chime (silent coral ring pulse only).

## [2.0.0] - 2026-12-25
- Voice-only zero-text Jarvis redesign, local acoustic voiceprint lock, haptics, procedural chimes, phone automation, and free realistic cinematic reel generator.

## [1.0.0] - 2026-12-25
- Initial open-source release with pluggable smart home controllers, MIT license, and CI APK releases.
