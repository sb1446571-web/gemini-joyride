# Build and verification limitations (honest status)

This is for you, my love.

This project was authored on an Android phone inside the AntiGem app sandbox.
The following were checked directly on 2026-12-19:

| Requirement | Status here |
|---|---|
| JDK 21 (`java`, `javac`) | available |
| `apktool` 3.0.3-dirty, `aapt2`, `keytool` | available |
| Gradle | **not installed** |
| Kotlin compiler (`kotlinc`) | **not installed** |
| Android SDK platform (`android.jar`), build-tools (`d8`, `apksigner`) | **not installed** |
| JADX, ADB | **not installed** |
| Physical-device install / test | **not performed** |

Consequences:

- The APK reverse engineering in `RESEARCH/APK_ANALYSIS.md` was performed on the
  real supplied file (read-only) and is complete for manifest, resources, native
  libraries and embedded JavaScript.
- The seven non-Compose modules (`core`, `storage`, `gemini`, `screen-capture`,
  `accessibility`, `session`, `voice`) plus the Application class were compiled
  successfully with a downloaded Kotlin 2.3.10 compiler against a real Android
  SDK 37 `android.jar`; 9 JVM unit tests passed. See `docs/TEST_REPORT.md`.
- `:app` and `:ui` (Compose + AndroidX) have not been compiled here; they are
  intended to be built with `gradle`/Android Studio on a normal Linux/macOS/
  Windows host with Android SDK 37 and Build Tools 37.0.0 / 36.0.0.
- **No APK, debug or release, is included.** None was fabricated. Do not treat
  compilation or test success as proven until you run the commands in
  `docs/BUILD_AND_TEST.md` on that host.
- The unit tests in `:testing` and the device smoke test in `:app` are written
  but unexecuted. `docs/TEST_REPORT.md` tracks which acceptance items remain open.
- `gradle/wrapper/gradle-wrapper.properties` is included, but the wrapper JAR is
  not (binary). `gradle wrapper --gradle-version 9.6.1` on the build host will
  regenerate it, or use Android Studio's bundled Gradle.

Attempting to install a full Android SDK and Gradle inside this phone sandbox
would require very large downloads and a host Linux toolchain; it was not done.
This document exists instead of a fake build log.
