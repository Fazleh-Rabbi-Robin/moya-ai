# Moya AI

Personal Bangla / English / Banglish voice assistant for Android.
Name: **Mo**jo + Ra**ya** (two cats).

Built entirely from a phone: Claude writes the code, GitHub Actions builds the APK.

## Install on your phone

1. Open this repo's **Releases** page in your phone browser.
2. Open the release called **Moya AI - latest build**.
3. Download **moya-ai.apk** and open it.
4. If Android asks, allow "Install unknown apps" for your browser. If Play Protect warns, tap **Install anyway**.

Every new build is signed with the same key, so new versions install over the old one and keep your data.

## Tech stack (pinned versions)

| Item | Version |
|---|---|
| Android Gradle Plugin | 8.7.3 |
| Gradle (CI) | 8.9 |
| Kotlin | 2.0.21 |
| JDK (CI) | 17 |
| Compose BOM | 2024.12.01 |
| Activity Compose | 1.9.3 |
| Navigation Compose | 2.8.5 |
| Lifecycle | 2.8.7 |
| compileSdk / targetSdk / minSdk | 35 / 35 / 26 |
| kotlinx-coroutines-test (tests only) | 1.9.0 |
| org.json (tests only) | 20240303 |
| AI model (default, editable in Settings) | gemini-3.5-flash (auto-picks another if unavailable) |

Versions live in `gradle/libs.versions.toml`.

## Structure

Single Gradle module (`app`) with a package layout that mirrors the planned architecture:
`core/` (navigation, permissions, theme), `domain/` (models, later interfaces and use cases),
`features/` (home, voice, settings, later conversation, commands, notifications, memory),
`services/` (later: speech, ai, bluetooth, actions).

Why one module: every extra Gradle module slows each cloud build. We can split later if needed.

## AI setup

Settings -> AI brain -> paste a Gemini API key (free from Google AI Studio) -> Save key -> Test AI.
The key is stored only on your phone. Never put keys in code or in this repo.

## Rules

- No paid service is switched on without explicit approval.
- AI output is never executed as code. Only validated, allow-listed actions.
- Messages are never sent without showing the recipient and text and getting a confirmation.
- No banking automation. No PINs, passwords or OTPs.

Progress log: [docs/PROGRESS.md](docs/PROGRESS.md)
