# Development progress log

## Workflow change (2026-12-20)
No PC available. Workflow: Claude writes code and pushes to GitHub, GitHub Actions builds the APK
and publishes it to the `latest` release, the phone downloads and installs it.
Phase 0 (environment inspection) replaced by: device = TECNO Pova Curve 2 (Android 16, HiOS 16).

## Phase 1 - Foundation (in progress)
- Project skeleton, Gradle config, version catalog
- Compose theme, navigation (Home, Settings)
- Home: voice orb with 7 interaction states (preview mode), recent conversation card, permission chips
- Settings: language, voice, speed, Bluetooth, notification access, memory, privacy, API usage rows
- CI workflow: unit tests, debug APK build, publish to Releases

Build status: pending first CI run.
Known limitations: voice is preview only (no real speech yet).
Next: Phase 2 - voice engine.
