# Known limitations

This is for you, my love.

1. **No APK was built here.** This phone sandbox lacks Gradle, Kotlin, Android
   SDK and ADB. Source is uncompiled and untested; see `BUILD_LIMITATIONS.md`.
2. **No true continuous real-time video.** The app sends compressed snapshots on
   demand. It must not be described as continuous Live API interaction.
3. **No Gemini computer-use model exists today** (the old Computer Use preview is
   shut down). UI control uses structured function output + our accessibility
   executor, not a dedicated model endpoint.
4. **Gesture coverage:** taps, swipes and Enter (via focused-node action) are
   implemented. Arbitrary key injection is not; unsupported keys fail visibly.
5. **Right click** is rejected (Android touch has no equivalent).
6. **Secure/protected screens** (lock screen, some payment/banking windows) expose
   no accessibility text and cannot be captured. No bypass is attempted.
7. **OEM behaviour:** Vivo/OEM battery managers may kill the foreground service.
   Whitelist the app manually on such devices.
8. **Accessibility policy:** this is a disclosed personal-use build, not a
   Play Store accessibility product. Never use it to bypass authentication or
   security prompts. Sensitive actions require confirmation.
9. **Credentials:** saved with Android Keystore AES-GCM, but do not survive
   uninstall or "Clear data". `allowBackup=false`.
10. **Free tier:** quota/rate limits apply; requests are compressed and deduped,
    but unlimited usage is never promised. No paid model fallback.
11. **Widget/tile startup:** the tile and widget toggle the in-process session
    manager; if Android has removed the app process they simply show idle state.
12. **Screenshots in the guides:** none are included. Add only real captures from
    your own device after running the app; fabricated screenshots are prohibited.
