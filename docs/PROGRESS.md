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

## Phase 2 - Voice engine (v0.2.0, done, confirmed working on device)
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

## Phase 3 - Conversational AI (v0.3.0, in progress)
Provider approved by user: Gemini free tier (Google). No paid service is active.
- AiProvider abstraction (GeminiProvider over HTTPS; swap for Claude/others later by adding a provider)
- MoyaBrain: system prompt + task state (person, current draft, previous draft) + last 12 messages
- Follow-ups and corrections (oke / eta / agerta / arektu short koro / na eta bad dao) handled by the model using task state
- Strict JSON output, parsed and validated against an allow-list of actions (open_app, open_website https only,
  open_settings, draft_reply, copy_text, cancel_task). Everything else is dropped. Nothing is executed yet.
- Home shows "Moya-র প্রস্তাব" proposals with dismiss
- Settings: API key (stored only on the phone, masked), model name, Test AI. Language and speed now persist.
- INTERNET permission added. API key is sent only in a request header to generativelanguage.googleapis.com.
- Errors spoken in Bangla: no key, bad key, free limit reached, offline, server error

Known limitations: actions are proposals only (Phase 4 runs them). Free tier has rate limits and Google may use
free-tier content to improve its products. Settings use SharedPreferences for now (DataStore/Room in Phase 6).

## Phase 4 — Phone actions (v0.4.0)
- Moya's proposals now have a run button. Nothing runs until the person taps it.
- Actions: open an installed app (name match incl. Bangla names), open an https website, open Android settings pages, copy text / reply drafts to the clipboard.
- Reply drafts are only copied. Moya never sends a message.
- Safety: https only, no credentials in URLs, no intents or file links; unknown apps are reported, not guessed.
- Tests: AppMatcher, SafeUrl, and ViewModel run/fail/no-tap-no-run.

## Phase 4b — Floating bubble (v0.5.0)
- A small mic bubble floats over other apps (Settings → Floating bubble). Tap = talk, drag = move, long-press = open Moya.
- Foreground service (microphone type) + "Display over other apps" permission. The mic is only used after a tap.
- Open actions (app, website, settings) now run automatically; copy/draft actions need a tap on the button next to the bubble caption.
- App screen and bubble share one brain (MoyaRuntime), so conversation context carries across.
- Known limits: not restarted after phone reboot; HiOS may need "pop-up windows in background" allowed for apps to open from the bubble.

## Phase 6 — Memory (v0.6.0)
- Moya remembers facts only when asked ("mone rakho …") and forgets on request ("bhule jao …").
- Settings → Memory: view, edit, delete one, or delete all. Manual add too.
- Never stored: passwords, PINs, OTPs, card/bank/ID-like numbers (8+ digits), secrets. Refused out loud.
- Memories go to the AI as plain facts (not instructions) to resolve names and style.
- Last 40 chat messages are kept on the phone across restarts; "Clear" wipes them.
- Storage: private JSON in app storage (no backup, not uploaded except as prompt text to Gemini). Room is not used yet; the MemoryStore interface allows swapping later.

## Wake word (v0.7.0, experimental)
- Say "Raya" (or "Moya") and Moya starts listening, with a short beep. Works while the floating bubble is on.
- Offline detector (Vosk, small Indian-English model, ~36 MB). Audio never leaves the phone.
- Needs the mic: it pauses while Moya listens, thinks or speaks, then resumes.
- Names are editable in Settings. Similar-sounding words (riya, rhea, raja) also match.
- Why not Porcupine: its free tier ended on 30 Jun 2026.
- Known limits: can mishear (false wakes or misses), uses more battery, not restarted after reboot.

## Hands-free (v0.8.0)
- After "Raya", Moya keeps listening for follow-ups on its own (up to 6 turns) and goes back to sleep quietly after silence.
- When Moya asks a question (which contact? which app?) it listens for the answer without a tap.
- "Robin ke call koro": looks up contacts (Bangla or English spelling, sounds-like matching) and calls directly. Asks "which one?" if two match.
- "unlock koro": wakes the screen and shows the phone's own unlock prompt. Android does not let any app bypass a PIN, pattern or fingerprint, and Moya never stores a PIN.
- New permissions: contacts, phone call (asked from Settings → Calls & unlock).
