# Contributing to Vera Open

Thank you for helping improve Vera Open!

## Development Setup

1. Fork and clone the repository.
2. Open the project in Android Studio (Koala / Ladybug or newer) or use the CLI with JDK 17+ and Android SDK 35.
3. Run tests and build:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

## Guidelines

- Follow idiomatic Kotlin and Jetpack Compose Material 3 patterns.
- Keep new smart home adapters behind `SmartHomeController`.
- Keep new AI providers pluggable inside `RemoteLlmEngine` without breaking offline `LocalIntentEngine`.
- Never commit API keys, tokens, signing keystores, or personal data.
- Preserve human-in-the-loop safety checks (PIN confirmation for unlocking doors, manual approval before posting replies).
- Add JVM unit tests under `app/src/test/` for new parsers, intent rules, or business logic.

## Submitting a Pull Request

1. Create a feature branch from `main`.
2. Make focused commits with clear messages.
3. Ensure `./gradlew testDebugUnitTest assembleDebug` passes.
4. Open a Pull Request describing the change and how you tested it.
