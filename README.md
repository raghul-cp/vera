<div align="center">

# Vera Open v2.0

**Pure Voice-Only, Zero-Text Jarvis AI Assistant for Android**

Hands-free · Owner Voiceprint Lock · Haptic Speaking Resonance · Free Realistic AI Video Engine · Bilingual (**English & தமிழ்**)

[![License: MIT](https://img.shields.io/badge/License-MIT-4CDAC0.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Kotlin 2.0](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![CI](https://github.com/raghul-cp/vera/actions/workflows/android-ci.yml/badge.svg)](https://github.com/raghul-cp/vera/actions/workflows/android-ci.yml)

**[⬇ Download Latest APK](https://github.com/raghul-cp/vera/releases)**

</div>

---

## Highlights (v2.0.0)

- **Zero-Text Jarvis Arc-Reactor Voice Orb** — Pure obsidian full-screen interface with a 44-bar radial audio equalizer orb reacting live to mic RMS amplitude, thinking spins, fluent speaking waves, and video progress. Only tiny translucent corner icons (Voiceprint lock + Settings + Video replay).
- **Owner-Only Voice Recognition (`VoiceprintVerifier`)** — Tap the top-left lock icon to enroll your voice in 3 seconds. On-device 22-band spectral acoustic fingerprinting (100% local, zero cloud upload) filters out non-owner voices before executing commands.
- **Fluent Voice + Haptic Vibration Resonance** — Slightly deeper, fluent Jarvis TTS tuning (`en-IN` / `ta-IN`) paired with real Android `VibrationEffect` micro-pulses synchronized with speaking cadence, plus procedural PCM wake/complete/reject sci-fi chimes.
- **Automatic Hands-Free Execution** — Speak naturally and Vera executes automatically:
  - Phone control: Flashlight/torch on/off, volume up/down, set alarms, open apps (YouTube, WhatsApp, Camera, Maps, Instagram, Spotify), YouTube/web search.
  - Smart home control: Lights, dimming, AC setpoint, locks, scenes (*Morning Open*, *Closing Lockdown*, *Energy Saver*, *Evening Welcome*) via Demo Simulator, **Vera/Ezlo Luup**, or **Home Assistant**.
  - Business ops: Review reply summaries (never auto-posts without approval), offer drafts.
- **Free Realistic AI Video Generation (`FreeVideoEngine`)** — Say *"Generate a realistic video of rain in Chennai at night"* or *"ocean sunset வீடியோ உருவாக்கு"*:
  - **Free Realistic Reel (Zero API key):** Generates photorealistic multi-shot frames animated smoothly with Ken-Burns cinematic motion and crossfades full-screen, with one-tap save to Gallery.
  - **HuggingFace Space (Gradio API):** Connect any free public **Wan2.1 / LTX-Video / CogVideoX** Space URL for real `.mp4` generation.
  - **Local ComfyUI / GPU Server:** Connect your self-hosted LAN video endpoint.

## Honest Notes on On-Device Voiceprint & Video

- `VoiceprintVerifier` is a lightweight local acoustic gate designed for personal hands-free privacy — not banking-grade biometric authentication. Its cosine-similarity interface is pluggable for future ONNX ECAPA-TDNN models.
- Realistic text-to-video diffusion models cannot run on a phone CPU alone; `FreeVideoEngine` defaults to zero-key photorealistic animated cinematic reels and supports free HuggingFace Spaces / self-hosted MP4 servers.

## Building from Source

```bash
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
```

## License

[MIT License](LICENSE)
