# Gemini Joyride

This is for you, my love.

An independent, Gemini-powered Android screen agent inspired by the architecture
of [fundotinc/joyride](https://github.com/fundotinc/joyride) (MIT). Package
`com.gemini.joyride` — it does not pretend to be the original app, requires no
ChatGPT account, no Skydive entitlement and no OpenAI key.

**Status: source project only.** This phone environment could not compile, sign
or device-test it. See `BUILD_LIMITATIONS.md` and `docs/TEST_REPORT.md`. No APK
is included and no test result is claimed.

## What is implemented

- 7-step onboarding wizard (welcome, Gemini key, microphone, accessibility,
  MediaProjection consent, final checklist, dashboard).
- API key stored with **Android Keystore AES-GCM**, not WebView localStorage.
  Masked display, update, remove, test connection, model restore, settings restore.
- `AiProvider` / `GeminiProvider` using HTTPS + `org.json`, with a strict
  `ActionValidator` allowlist (no shell commands, no arbitrary native calls).
- MediaProjection full-display/app-choice capture, duplicate-frame detection,
  JPEG compression, resize and `onStop()` cleanup.
- Accessibility service for visible text + approved gestures; passwords skipped.
- Session manager (10-minute default cap), Quick Settings tile, home widget,
  voice input/output with barge-in, confirmation dialog for sensitive actions.
- Bounded 6-step observe → plan → execute → re-observe loop with a STOP/cancel path.
- Free GitHub Actions workflow that builds debug + release APKs remotely.
- `scripts/verify_project.py` static verifier (module graph, manifest classes,
  resources, permissions, credential scan).
- Research reports, Bengali and English user guides, unit and device test sources.

## Build (on a real development host)

Requirements: JDK 21, Android SDK 37 + Build Tools 37.0.0 or 36.0.0,
Gradle 9.6.1 (wrapper), Node not required.

```sh
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/Android/sdk
./gradlew assembleDebug assembleRelease
./gradlew testDebugUnitTest lintRelease
```

Detailed steps, signing and verification: `docs/BUILD_AND_TEST.md`.

## Layout

`app`, `core`, `gemini`, `screen-capture`, `accessibility`, `session`, `voice`,
`storage`, `ui`, `testing`.

## License / attribution

MIT — adapted from `fundotinc/joyride`, Copyright (c) 2026 Thomas Dimson and
contributors. See `LICENSE` and `NOTICE.md`. Not affiliated with OpenAI or Google.

## Privacy

The API key is the user's own (from https://aistudio.google.com/apikey), stored
encrypted in Android Keystore. It is never bundled in the app or logs. Screen
frames go only to the selected Gemini model during an authorized session.
Free-tier limits apply. No paid fallback is used.
