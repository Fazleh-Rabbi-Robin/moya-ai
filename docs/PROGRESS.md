# Development progress log

## Workflow change (2026-12-20)
No PC available. Workflow: Claude writes code and pushes to GitHub, GitHub Actions builds the APK
and publishes it to the `latest` release, the phone downloads and installs it.
Phase 0 (environment inspection) replaced by: device = TECNO Pova Curve 2 (Android 16, HiOS 16).

## Phase 1 - Foundation (done, built OK)
- Project skeleton, Gradle config, version catalog
- Compose theme, navigation (Home, Settings)
- Home: voice orb with 7 interaction states (preview mode), recent conversation card, permission chips
- Settings: language, voice, speed, Bluetooth, notification access, memory, privacy, API usage rows
- CI workflow: unit tests, debug APK build, publish to Releases

Build status: CI green (tests + debug APK).

## Phase 2 - Voice engine (v0.2.0, in progress)
- Android SpeechRecognizer wrapper (Bangla bn-BD / English en-US, partial results, friendly errors)
- Android TextToSpeech wrapper (Bangla / English by script, speed control, missing-voice message)
- VoiceViewModel drives states: Idle, Listening, Processing, Speaking, Error
- Transcript on Home (last 4 messages), Clear button, Stop speaking button
- Settings: language, speech speed, voice check (recognition / Bangla TTS / English TTS), Test voice
- Mock responder echoes what it heard (real AI comes in Phase 3)
- Unit tests with fake STT/TTS

Known limitations: Banglish is recognised by the Bangla recognizer, so it comes back in Bangla script.
Language choice and speed are not saved between app launches yet (Phase 6, DataStore).
Needs real-phone test: Bangla recognition quality, Bangla TTS voice availability.
