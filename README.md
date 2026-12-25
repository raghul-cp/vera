<div align="center">

# Vera Open

**Open-source Android Smart Home Controller & AI Business Growth Hub**

Built with **Kotlin · Jetpack Compose · Material 3** — zero ads, zero tracking, local-first, bilingual (**English & தமிழ்**).

[![License: MIT](https://img.shields.io/badge/License-MIT-4CDAC0.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Kotlin 2.0](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![CI](https://github.com/raghul-cp/vera/actions/workflows/android-ci.yml/badge.svg)](https://github.com/raghul-cp/vera/actions/workflows/android-ci.yml)

</div>

---

## What is Vera Open?

**Vera Open** combines two powerful capabilities into a single, privacy-first open-source Android APK:

1. **Smart Home & Store Controller** — control lights (with brightness dimming), smart locks (with PIN safeguard), thermostats, security cameras (with motion alerts), sensors, and plugs. Includes an automation scenes engine, energy usage analytics, and pluggable hardware adapters (**Built-in Demo Simulator**, **Vera / MiOS Luup HTTP API**, and **Home Assistant REST API**).
2. **AI Business & Voice Assistant** — a bilingual (**English & Tamil**) voice/chat command center plus a **Business Growth Hub** with human-in-the-loop review replies, customer inquiry inbox with escalations, offer/photo enhancement studio (`ColorMatrix` lighting & contrast), and AI-Search / Maps readiness insights.

> **Safety by design:** Vera never unlocks a door without your configured PIN check, and never posts a customer review reply without your explicit approval.

---

## Architecture

```mermaid
flowchart TD
    UI["Jetpack Compose Material 3 UI\n(Home · Scenes · Vera AI · Business · Settings)"]
    VM["VeraViewModel\n(StateFlow + Unidirectional State)"]
    Store["VeraLocalStore\n(JSON Persistence + Export)"]
    Ctrl["SmartHomeController Interface"]
    Sim["Demo Simulator"]
    Luup["Vera / Ezlo Luup\nHTTP API (:3480)"]
    HA["Home Assistant\nREST API (:8123)"]
    AI["AI Engine Layer"]
    LocalAI["LocalIntentEngine\n(Offline EN + TA)"]
    RemoteAI["RemoteLlmEngine\n(OpenAI · Claude · Gemini · Ollama)"]

    UI --> VM
    VM --> Store
    VM --> Ctrl
    Ctrl --> Sim
    Ctrl --> Luup
    Ctrl --> HA
    VM --> AI
    AI --> LocalAI
    AI --> RemoteAI
```

---

## Features

| Area | Highlights |
|------|------------|
| **Home Dashboard** | Room filter chips, lights & dimmer slider, PIN-protected smart locks, thermostat target +/-, camera motion alerts, add custom device, 7-day energy bar chart |
| **Automation Scenes** | One-tap Morning Open, Closing Lockdown, Energy Saver, Evening Welcome + custom scene builder (Manual / Time / Sensor / Voice) + unified activity log |
| **Vera AI Voice & Chat** | Offline **English & Tamil/Tanglish** command parser, Android `SpeechRecognizer` mic input (`en-US` / `ta-IN`), optional TTS replies, action execution badges |
| **Bring Your Own LLM** | Works 100% offline out of the box; optionally connect **OpenAI**, **Anthropic Claude**, **Google Gemini**, or self-hosted **Ollama** |
| **Business Reviews** | Rating summary, editable AI-drafted replies, strict **Approve & Post** human-in-the-loop workflow |
| **Customer Chats** | Intent tags (`HOURS`, `PRICING`, `BOOKING`, `ESCALATION`), AI-suggested responses, manager escalation flag |
| **Offers & Photo Studio** | Create promotional posts, auto-draft captions, pick real gallery photos with live brightness & contrast adjustment |
| **Insights & SEO** | Rating trend sparkline, weekly discovery/energy KPIs, interactive AI Search & Maps readiness checklist |
| **Open Controllers** | Switch live between Demo Simulator, **Vera / MiOS Luup** (`lu_sdata` / `lu_action`), and **Home Assistant** (`/api/states`, `/api/services`) |
| **Data Portability** | Local-first JSON storage, one-tap JSON snapshot export, and demo reset |

---

## Voice & Chat Examples (English & தமிழ்)

- `"Turn off office lights"` / `"விளக்கு off"`
- `"Set AC to 22°C"`
- `"Run Closing Lockdown"`
- `"Show pending reviews"`
- `"Draft a 20% offer post"`
- `"Energy status"`

---

## Requirements

- Android **8.0+ (API 26)**
- JDK **17+** and Android SDK **35** (to build from source)

---

## Building from Source

```bash
git clone https://github.com/raghul-cp/vera.git
cd vera

# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build unsigned release APK
./gradlew assembleRelease
```

The debug APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Connecting Real Hardware

### Vera / MiOS / Ezlo Controller (Local Luup API)
1. Open **Settings → Smart Home Controller Adapter**.
2. Select **Vera / Ezlo Luup**.
3. Enter your controller LAN address, e.g. `http://192.168.1.50:3480`.
4. Tap **Test & Sync Controller**.

### Home Assistant
1. Create a **Long-Lived Access Token** in Home Assistant profile settings.
2. Open **Settings → Home Assistant**.
3. Enter your base URL (e.g. `http://homeassistant.local:8123`) and paste your token.
4. Tap **Test & Sync Controller**.

> **Note:** Credentials and API keys entered in the app are stored locally on your device only. Nothing is sent to any Vera-hosted server.

---

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before opening a pull request.

## Security

See [SECURITY.md](SECURITY.md) for reporting vulnerabilities and responsible disclosure guidelines.

## License

Licensed under the [MIT License](LICENSE).
