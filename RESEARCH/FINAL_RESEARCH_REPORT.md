# Final research report — Gemini Joyride

This is for you, my love.

Status: **Phase 1 complete. Phases 2–15 partially delivered as source code.**
No APK was compiled, signed or device-tested in this environment; see
`BUILD_LIMITATIONS.md`. No result in this repository claims otherwise.

## 1. Architecture (verified from APK + upstream source)

```
User instruction (text / voice)
        │
        ▼
MainActivity (Compose onboarding + dashboard)  ── session/session tile/widget
        │
        ▼
SessionManager ──► SkydiveForeground-equivalent FGS
        │            type=mediaProjection|microphone
        │
        ├──► ScreenCapture (MediaProjection → VirtualDisplay → ImageReader)
        │        └── FrameDiffer (skip identical frames)
        │
        ├──► AccessibilityService (window text + nodes; gestures on approval)
        │
        └──► GeminiProvider (AIProvider)
                 ├── screenshot JPEG (inline_data)
                 ├── accessibility tree (trimmed)
                 ├── instruction
                 └── structured JSON ActionPlan
                        │
                        ▼
                  ActionValidator (allowlist, bounds, confirmation)
                        │
                        ▼
                  AccessibilityExecutor (approved actions only)
```

Original Joyride replaces `GeminiProvider` with a WebRTC peer to OpenAI Skydive
and QuickJS (`kernel/runtime/skydive/*.mjs`), and requires ChatGPT entitlement.
That backend is intentionally not reused.

## 2. Original workflow (from README, manifest and JS)

1. Sign in with ChatGPT; optional workspace selection.
2. Enable "Joyride Controls" Accessibility service (manual, system settings).
3. Tap Start → `SignInService` → `SkydiveForeground` FGS.
4. MediaProjection consent → WebRTC offer → data channel (id 0).
5. Screen frames + mic audio stream to OpenAI; model returns narrow commands.
6. `commands.mjs` / `android.mjs` validate and map to gestures.
7. Stop button / 10-minute timeout / capture revocation ends the session.

## 3. Android compatibility

- minSdk 33 (Android 13), target/compile 37, arm64 only (per APK and upstream).
- Android 14+ app screen sharing: `createScreenCaptureIntent()` already offers
  full-display *and* single-app choice; we do **not** opt out, so the user chooses.
- `onCapturedContentResize()` handles rotation / window-mode changes.
- Android 15 QPR1+ status-bar chip and lock-screen auto-stop are handled through
  `MediaProjection.Callback.onStop()`.
- FGS type `mediaProjection|microphone` is mandatory on target 34+.
- Accessibility requires `canRetrieveWindowContent=true` and `canPerformGestures=true`.

## 4. Permission requirements

`INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO` (only when voice enabled),
`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`,
`FOREGROUND_SERVICE_MICROPHONE`, `BIND_ACCESSIBILITY_SERVICE` (system-bound),
`BIND_QUICK_SETTINGS_TILE` (system-bound). No silent enabling of Accessibility,
no capture without a fresh user consent intent.

## 5. Gemini integration decision

- Use the user's own API key (AI Studio), stored with Android Keystore + AES-GCM.
- Default `gemini-3.6-flash`; alternatives `gemini-helium`, `gemini-3.8-flash`,
  `gemini-3.5-flash-lite`. Reject deprecated / shut-down model IDs at validation.
- `generateContent` is retained for inline image input (fully supported, legacy);
  the Interactions API is documented as the recommended path in research notes.
- Voice = Android SpeechRecognizer + TextToSpeech, not a claimed Live session.
  Live models are documented but not silently enabled.

## 6. Known limitations

1. No Gemini model currently offers a supported *computer-use* endpoint — the old
   Computer Use preview is shut down. UI control must go through our own
   accessibility executor and structured function calling.
2. Screenshots are snapshots, not continuous video; do not describe the app as
   real-time continuous screen understanding.
3. OEM restrictions: some browsers, payment screens, lock screens and secure
   windows expose no accessibility text and cannot be captured. Vivo/OEM battery
   managers can kill the FGS; user must whitelist the app.
4. Accessibility services are powerful; this is a disclosed personal-use build,
   not a Play Store accessibility product. Sensitive actions require confirmation.
5. Credentials do not survive uninstall or "Clear data" (`allowBackup=false`).
6. This build environment cannot compile the project (no Gradle/Kotlin/Android
   SDK). All code is provided as an Android Studio source project.

## 7. Implementation decisions

- New package `com.gemini.joyride`; no original signing keys, credentials or
  private endpoints reused.
- MIT source architecture adapted with attribution (`NOTICE.md`, `LICENSE`).
- Action verbs mirror the original narrow whitelist:
  `move`, `text`, `key`, `click`, `rightclick`, `drag`, `scroll`, `home`, `back`,
  plus `stop` — all bounds-checked; `send`, `buy`, `delete`, `pay`, `share`,
  `security` require explicit user confirmation.
- Secure storage uses Keystore AES-GCM with shared-prefs ciphertext only.

## 8. References

- Supplied APK: decoded with `aapt2`, `apktool` (read-only).
- Upstream: https://github.com/fundotinc/joyride (v0.1.25, MIT).
- https://developer.android.com/media/grow/media-projection
- https://developer.android.com/guide/topics/ui/accessibility/service
- https://developer.android.com/develop/background-work/services/fgs/service-types
- https://developer.android.com/develop/ui/views/appwidgets/overview
- https://ai.google.dev/gemini-api/docs/models
- https://ai.google.dev/gemini-api/docs/interactions
- https://ai.google.dev/gemini-api/docs/function-calling
- https://ai.google.dev/gemini-api/docs/rate-limits
- https://ai.google.dev/gemini-api/docs/live
