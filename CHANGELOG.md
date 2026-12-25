# Changelog

All notable changes to Vera Open will be documented in this file.

## [1.0.0] - 2026-12-25

### Added
- Native Android app built with Kotlin 2.0, Jetpack Compose, and Material 3 (`minSdk 26`, `targetSdk 35`).
- Unified **Home Dashboard**: room filters, lights with brightness sliders, PIN-protected smart locks, thermostats, security cameras with motion alerts, sensors, plugs, add-device dialog, and 7-day energy bar chart.
- **Automation Scenes & Activity Log**: Morning Open, Closing Lockdown, Energy Saver, Evening Welcome, custom scene builder, and unified audit timeline.
- **Vera AI Voice & Chat Hub**: offline bilingual (English + Tamil/Tanglish) command engine, Android `SpeechRecognizer` mic capture (`en-US` / `ta-IN`), optional TTS replies, and action execution badges.
- **Pluggable Controllers**: built-in Demo Simulator, Vera/MiOS Luup HTTP API adapter (`lu_sdata` / `lu_action`), and Home Assistant REST API adapter.
- **Bring Your Own LLM**: offline-first mode plus pluggable OpenAI, Anthropic Claude, Google Gemini, and Ollama support with graceful local fallback.
- **Business Growth Hub**: human-in-the-loop review replies, customer inquiry inbox with escalations, offers/content studio with live `ColorMatrix` photo lighting/contrast adjustments, and AI Search readiness checklist.
- Local JSON persistence, snapshot export, and demo reset.
- MIT License, GitHub Actions CI workflow, issue/PR templates, and JVM unit tests.
