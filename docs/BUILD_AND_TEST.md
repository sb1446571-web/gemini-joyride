# Build and test instructions

This is for you, my love.

## Host requirements (verified from upstream v0.1.25)

- JDK 21 (`JAVA_HOME` must point at it)
- Android SDK platform 37 and Build Tools 37.0.0 or 36.0.0 (`ANDROID_HOME`)
- Gradle 9.6.1 (the wrapper properties are committed; generate the wrapper JAR
  with `gradle wrapper --gradle-version 9.6.1` if your checkout has no JAR)
- ARM64 device running Android 13+ for device tests

## Build remotely with GitHub Actions (free tier)

`.github/workflows/build.yml` runs on `push`, PRs and `workflow_dispatch`:
checks out the source, installs JDK 21 + Android SDK 37 + build tools, installs
Gradle 9.6.1 with `gradle/actions/setup-gradle`, runs `scripts/verify_project.py`,
then `gradle assembleDebug testDebugUnitTest lintDebug assembleRelease` and
uploads both APKs as build artifacts. No secrets or API keys are required —
users supply their own Gemini key at runtime. For a public repository this uses
free GitHub Actions minutes.

Note: the wrapper JAR and `gradlew` script are not committed (binary files cannot
be authored here), so CI invokes `gradle` directly. On your own machine generate
them once with `gradle wrapper --gradle-version 9.6.1`.

## Static checks runnable anywhere (including this phone)

```sh
python3 scripts/verify_project.py
aapt2 compile --dir app/src/main/res -o /tmp/app_res.zip
aapt2 compile --dir session/src/main/res -o /tmp/session_res.zip
```

## Build

```sh
export JAVA_HOME=/path/to/jdk-21
export ANDROID_HOME=/path/to/android-sdk
./gradlew --version                 # expect Gradle 9.6.1, JVM 21
./gradlew assembleDebug
./gradlew assembleRelease
```

Outputs:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release-unsigned.apk`

## Signing (release)

Generate your own key; never commit it:

```sh
keytool -genkeypair -v -keystore ~/gemini-joyride.jks \
  -alias gemini-joyride -keyalg RSA -keysize 2048 -validity 10000
```

Sign with `apksigner` from Build Tools, then verify:

```sh
apksigner sign --ks ~/gemini-joyride.jks --out joyride-release.apk \
  app-release-unsigned.apk
apksigner verify --verbose --print-certs joyride-release.apk
sha256sum joyride-release.apk
aapt2 dump badging joyride-release.apk | head -20
```

Confirm `package: name='com.gemini.joyride'`, `minSdkVersion:'33'`,
`targetSdkVersion:'37'`.

## Tests

```sh
./gradlew testDebugUnitTest          # JVM tests in :testing
./gradlew lintRelease
adb devices
export ANDROID_SERIAL=<your-device>
adb install -r app-debug.apk
./gradlew connectedDebugAndroidTest  # :app smoke tests
```

Manual device checklist is in `TEST_REPORT.md`. Do not mark a test as passed
unless you actually ran it and recorded the device/OS/build.

## First-run verification on device

1. Install, open the app, complete the wizard.
2. Enter your own key from https://aistudio.google.com/apikey; tap Test.
3. Force-stop the app (`am force-stop com.gemini.joyride`), reopen, confirm the
   masked key, model and settings are restored.
4. Reboot the phone, reopen, confirm the key still loads.
5. Enable Gemini Joyride Controls in Accessibility settings manually.
6. Start screen sharing; choose **entire screen**; return to Home, open Chrome,
   Settings, Photos; issue an instruction; verify the screenshot changed.
7. Stop from the STOP button, the Quick Settings tile or the widget; confirm
   capture and microphone are released (notification/status chip disappear).
