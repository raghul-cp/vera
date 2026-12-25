# Changelog

All notable changes to Vera Open will be documented in this file.

## [2.0.0] - 2026-12-25

### Changed
- **Voice-Only Jarvis Redesign**: Replaced the multi-tab text dashboard with a pure, full-screen, **zero-text holographic Jarvis Arc-Reactor Voice Orb** reacting in real time to microphone RMS amplitude and fluent TTS speaking cadence.
- **Owner-Only Voice Verification**: Added `VoiceprintVerifier` (100% local, offline 22-band spectral acoustic fingerprint + cosine similarity gate) so Vera ignores non-owner voices after a 3-second enrollment via the lock icon.
- **Haptic Vibration Resonance & Chimes**: Added `JarvisHaptics` (`VibrationEffect` waveforms synced to wake, speaking syllables, action completion, video ready, and rejected voice) plus zero-asset procedural PCM `JarvisChimes`.
- **Hands-Free Auto-Execution**: Added `PhoneActionExecutor` to automatically toggle flashlight/torch, adjust volume, set alarms, launch apps (YouTube, WhatsApp, Camera, Maps, Instagram, Spotify), and run web/YouTube searches by voice (English & Tamil/Tanglish).
- **Free Realistic AI Video Generator**: Added `FreeVideoEngine` supporting zero-key photorealistic multi-shot Ken-Burns cinematic reels (default, instant playback + gallery export), plus pluggable HuggingFace Space Gradio API (`Wan2.1` / `LTX-Video`) and local ComfyUI/MP4 servers.
- Hidden compact Settings sheet behind a single translucent top-right icon.

## [1.0.0] - 2026-12-25

### Added
- Initial open-source release with Smart Home controllers (Simulator, Vera Luup, Home Assistant), offline bilingual EN/TA AI engine, BYO LLM adapters, MIT License, unit tests, and automated GitHub Actions APK Release CI.
