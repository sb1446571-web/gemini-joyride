# APK Analysis — joyride.apk (verified)

This is for you, my love.

All findings below come from direct inspection of the supplied APK with
`aapt2  dump badging`, `apktool 3.0.3-dirty d`, AndroidManifest/resource decoding and
reading the embedded JavaScript modules. Nothing here is inferred from marketing text.
The supplied file was NOT modified, moved or repackaged.

## 1. Package identity

| Field | Value |
|---|---|
| Package | `inc.fun.joyride` |
| Label | `Joyride` |
| versionName / versionCode | `0.1.25` / `26` |
| compileSdk | 37 (codename `17`) |
| minSdk / targetSdk | 33 / 37 |
| Native code | `arm64-v8a` only, `extractNativeLibs=false` |
| Activity | `inc.fun.joyride.MainActivity` (`singleTask`, exported, LAUNCHER) |
| Backup | `allowBackup=false`, `dataExtractionRules=@xml/backup`, usesCleartextTraffic=false |

The APK hash and release metadata match GitHub `v0.1.25` (release asset size
14,129,773 bytes, sha256 `be34cd9cd762dd678f2fcdb24a7e8eb643ec928c4d720beb89e1b6e411424cf4`).

## 2. Permissions (complete list from manifest)

- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`
- `android.permission.RECORD_AUDIO`
- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION`
- `android.permission.FOREGROUND_SERVICE_MICROPHONE`
- `inc.fun.joyride.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature-level, AndroidX)

No `READ_SMS`, contacts, location, storage, camera or overlay permission is requested.

`<queries>` declares CustomTabsService, HOME and ALL_APPS intents (used for app discovery).

## 3. Components

| Component | Type | Flags | Notes |
|---|---|---|---|
| `MainActivity` | Activity | exported, singleTask | app entry |
| `WidgetStart` | activity-alias | not exported | widget click → MainActivity |
| `StartWidget` | AppWidgetProvider | not exported | `@xml/start_widget` |
| `StartTile` | TileService | exported, `BIND_QUICK_SETTINGS_TILE` | toggleable, `@drawable/notification_cursor` |
| `SignInService` | Service | not exported | FGS type `shortService` (ChatGPT sign-in) |
| `skydive.SkydiveForeground` | Service | not exported | FGS type `mediaProjection\|microphone` |
| `skydive.SkydiveWindows` | AccessibilityService | exported, `BIND_ACCESSIBILITY_SERVICE` | labelled "Joyride Controls" |
| `androidx.startup.InitializationProvider` | Provider | not exported | ProfileInstaller |

### Accessibility configuration (`res/xml/accessibility.xml`)

```
eventTypes = typeViewFocused | typeViewTextChanged | typeWindowStateChanged |
             typeViewTextSelectionChanged | typeTouchInteractionStart | typeWindowsChanged
feedbackType = feedbackGeneric
flags = flagReportViewIds | flagRetrieveInteractiveWindows | flagInputMethodEditor
canRetrieveWindowContent = true
canPerformGestures = true
```

This combination is required for cross-app UI reading plus touch gestures. It is
also why the service must be enabled manually by the user in system settings.

## 4. Native libraries and embedded runtime

| Entry | Size | Role |
|---|---|---|
| `lib/arm64-v8a/libjingle_peerconnection_so.so` | 12,328,304 B | WebRTC (transport, audio/video, data channel) |
| `lib/arm64-v8a/libquickjs.so` | 895,920 B | QuickJS JavaScript runtime (`com.dokar3:quickjs-kt-android`) |

No other ABI directory exists — the app is ARM64-only.

Embedded JS (`assets/skydive/`, byte-identical in size to `kernel/runtime/skydive/` in
the upstream repo):

- `android.mjs` (23,367 B) — Android command bridge
- `commands.mjs` (19,299 B) — command validation / event pipeline
- `session.mjs` (10,014 B) — typed session + handshake
- `peer.mjs` (2,747 B) — peer channel shims
- `timing.json` (203 B) — `skydiveHoldMs=10000`, `doubleTapGapMs=60`,
  `doubleTapLimitMs=220`, `skydiveHandshakeMs=15000`, `skydiveCallMs=600000`,
  `announcementMs=6500`

## 5. Command protocol (the important security finding)

`android.mjs :: action()` accepts ONLY these string forms after strict regex and
bounds checking against the current captured frame:

- `move x,y` (x/y must be finite, >=0 and strictly inside `frame.width/height`)
- `text <text>` (length limit 8192, no CR/LF)
- `key <A-Za-z0-9_+>` (allowlisted characters)
- `click` / `rightclick` (requires a prior in-bounds cursor)
- `drag x,y` (endpoint bounds-checked)
- `scroll dx,dy` (distance bounds-checked, converted to a swipe or wheel event)

Anything else throws `InvalidCommand('Unsupported Skydive command')`.
`session.mjs :: validate()` limits an instruction to a non-empty trimmed string of
at most 8192 characters, and binds a session to a session ID / thread ID.
`commands.mjs` maps desktop command objects (`computer.move`, `computer.click`,
`computer.press`, `computer.hotkey`, `computer.scroll`, `computer.drag`,
`computer.ink`, `computer.stop`, `computer.hangup`, ...) into that same narrow
bridge and rejects unsupported chords, out-of-frame points and stale results.

**Conclusion:** the original does not let model output become arbitrary native calls.
The Gemini implementation keeps this design (allowlisted verbs + bounds checks + user
confirmation for sensitive actions) in `:gemini` `ActionValidator`.

## 6. Session and lifecycle

- A Skydive session is capped at `skydiveCallMs = 600000` ms (10 minutes) — matches
  the README statement that sessions auto-end after 10 minutes.
- `SkydiveForeground` is the FGS owning `MediaProjection` + microphone; its type is
  `mediaProjection|microphone`.
- `SignInService` is a separate `shortService` FGS used before a call (ChatGPT auth).
- Startup: MainActivity → sign-in/service → accessibility enable → Start → FGS →
  WebRTC offer/answer over a signaling channel → data channel commands.
- Shutdown: Stop button, 10-minute cap, accessibility/capture revocation, or errors.

## 7. What is NOT in the APK

- No Gemini/Google AI SDK, no Gemini endpoint string, no Gemini API key field.
- No OpenAI API key field either: authentication is ChatGPT account sign-in via
  `SignInService` plus a workspace ID sent at session start (v0.1.25 changelog).
- No declared ChatGPT Plus / API key purchase flow in the manifest or resources.
- No `QUERY_ALL_PACKAGES` permission (app discovery uses `<queries>` intents).

## 8. APK ↔ source comparison

| Check | APK | GitHub `v0.1.25` source | Match |
|---|---|---|---|
| Package / versionCode / versionName | `inc.fun.joyride` / 26 / 0.1.25 | `app/build.gradle.kts` same | yes |
| JS module sizes | 23367 / 19299 / 2747 / 10014 / 203 | tree blob sizes identical | yes |
| Native libs | WebRTC + QuickJS, arm64 only | declared deps `io.github.webrtc-sdk:android:150.7871.10`, `io.github.dokar3:quickjs-kt-android:1.0.3` | yes |
| Components | 6 app components | all present in `app/src/main` + `kernel/service/src` | yes |
| min/target/compile SDK | 33 / 37 / 37 | 33 / 37 / 37 | yes |

## 9. Unknowns / limits of this analysis

- DEX was decompiled to smali with apktool, but JADX was not available on this
  machine; Kotlin source was not reconstructed statement-by-statement. Component
  and protocol conclusions come from the manifest, resources, smali class layout and
  the embedded JS, all of which are original files.
- The exact signaling service hostname is not present as a plain string in the
  APK's JS/assets; no reverse-engineered private endpoint is reproduced here.
- No signing-certificate fingerprint was extracted (keytool cannot read APK v2
  signing blocks directly). Do not treat this document as signature verification.
- Nothing was executed or installed; no device test was performed.
