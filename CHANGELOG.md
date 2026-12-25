# Changelog

All notable changes to Vera Open will be documented in this file.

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
