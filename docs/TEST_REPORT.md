# Test report — honest status

This is for you, my love.

Date authored: 2026-12-19. Environment: AntiGem phone sandbox (Java 21, apktool,
aapt2 only). **No Gradle, Android SDK, Kotlin compiler or ADB. No test below was
executed here.** "PASS" must only be written after you run it on the build host
and physical device.

## Work actually executed here (2026-12-19)

| Check | Command / method | Result |
|---|---|---|
| APK decoded read-only | `apktool d` on supplied APK | success |
| Static project verification | `python3 scripts/verify_project.py` | **116 passed, 0 failed** |
| Resource syntax | `aapt2 compile --dir app/src/main/res` | success |
| Resource syntax | `aapt2 compile --dir session/src/main/res` | success |
| Dependency availability | HTTP HEAD on 10 Maven/Gradle URLs (AGP, Kotlin, Compose BOM, coroutines, junit, org.json, Gradle dist) | **all HTTP 200** |
| CI workflow syntax | parsed with `js-yaml` | **valid YAML, 1 job** |
| Kotlin compile: core, storage, gemini, screen-capture, accessibility, session, voice + Application class against **real Android SDK 37 android.jar** | `K2JVMCompiler` + downloaded `platform-37.0_r02.zip` | **success — 74 classes** |
| JVM unit tests | `JUnitCore com.gemini.joyride.testing.ActionValidatorTest` (Android `Log`/`Rect` replaced by tiny JVM stubs) | **OK (9 tests)** |
| Full Android compilation (`:app`, `:ui` with AndroidX/Compose) | **not run** | no Gradle / Compose AAR resolution |
| APK signing / install | **not run** | no build tools / ADB |

The compile used Kotlin 2.3.10 (`kotlin-compiler-2.3.10.zip`), Android SDK 37
`android.jar`, `kotlinx-coroutines-core-jvm 1.10.2`, `org.json 20250517`, JUnit
4.13.2 and a generated-R stand-in for the widget layout. These downloads live in
`$TMPDIR/kotlin_check`, not in the project. This is a real compile of the listed
modules, but it is **not** an AGP build and does not verify Compose code.

The static verifier checks module wiring, every declared manifest class, resource
references, permissions, FGS type declarations and credential leaks. It is not a
compiler and does not prove that Kotlin builds.

## Bugs found and fixed during verification

- Explicit foreground-service type on API 34+ (otherwise `InvalidForegroundServiceTypeException`).
- Manifest `<queries>` for `RecognitionService` and `TTS_SERVICE` (otherwise voice is invisible).
- Asynchronous TextToSpeech initialization: first spoken reply is now queued.
- Single Application-owned `SessionManager` (tile/widget no longer diverge from UI).
- Timer coroutine cancelled with the Activity (no leak).
- Debug smoke test package assertion fixed for `applicationIdSuffix=".debug"`.
- Bounded 6-step observe → plan → execute → re-observe loop with user cancellation.
- Click sensitivity now uses the preceding `move` cursor, so "Send"/"Pay" buttons
  cannot be tapped without confirmation.
- Compile errors found by the real Kotlin compile and fixed: `Regex.IGNORE_CASE`
  → `RegexOption.IGNORE_CASE`; missing `core.map` extension import; wrong package
  for `AccessibilityEvent`; illegal `onUpdate` call from the widget receiver.

## Automated tests defined (not executed)

- `:testing` `ActionValidatorTest`: allowlist, out-of-frame coordinates, unknown
  verbs, sensitive text, newline/length limits, scroll bounds, instruction limit.
- `:app` `SmokeTest`: package ID, declared permissions, launcher intent.

Run: `./gradlew testDebugUnitTest` and `./gradlew connectedDebugAndroidTest`.

## Manual matrix — copy this table and fill results on a real device

| # | Test | Expected | Result |
|---|---|---|---|
| A1 | Invalid API key | clear "API key rejected" | NOT RUN |
| A2 | Valid key + Test connection | "Connected: model" | NOT RUN |
| A3 | Revoked key | rejected, key not deleted silently | NOT RUN |
| A4 | Airplane mode | network error, retryable | NOT RUN |
| A5 | Quota exceeded (429) | quota warning, no paid fallback | NOT RUN |
| A6 | Unsupported model | rejected before request | NOT RUN |
| A7 | Change model, force-stop, reopen | model restored | NOT RUN |
| A8 | Key persistence: save → close → reopen → force-stop → reboot | masked key still loads | NOT RUN |
| B1 | Full-display capture; switch Chrome/WhatsApp/Settings/Photos | frames change, AI sees new screen | NOT RUN |
| B2 | Single-app capture (Android 14+) | consent choice respected | NOT RUN |
| B3 | Rotate display | `onCapturedContentResize` keeps aspect | NOT RUN |
| B4 | Lock screen / revoke via status chip | `onStop()` fires, session ends | NOT RUN |
| B5 | Stop / restart session | resources released, new consent required | NOT RUN |
| C1 | Accessibility enabled manually | service connects | NOT RUN |
| C2 | Visible text reading | non-password nodes in compact tree | NOT RUN |
| C3 | Approved tap / swipe / scroll / text | gesture completes | NOT RUN |
| C4 | Unsupported UI | graceful "unsupported" status | NOT RUN |
| D1 | Bengali + English speech | text recognized | NOT RUN |
| D2 | Mic denied | text-only mode still works | NOT RUN |
| D3 | Stop during speech | recognizer destroyed | NOT RUN |
| E1 | Android 13 / 14 / 15 / newer, ARM64 | install + startup | NOT RUN |
| E2 | OEM battery manager | document per-device behaviour | NOT RUN |

## Acceptance criteria still open

Install, Gemini connection, key persistence, full-display capture, app switching,
screen understanding, approved cross-app actions, voice, Quick Settings, resource
release, device test evidence, debug/release APK verification — **all require the
physical-device run described above.**
