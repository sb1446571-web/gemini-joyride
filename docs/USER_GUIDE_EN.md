# Gemini Joyride — User Guide (English)

This is for you, my love.

> This guide describes the intended behaviour of the source project. The APK has
> not been built or tested in the environment where this project was authored,
> so screen text may differ slightly after your build. Screenshots are deliberately
> omitted: add only real captures from your own device.

## 1. Download the APK
Build it yourself (see `docs/BUILD_AND_TEST.md`) or download a release you trust.
Do not install an unknown APK claiming to be this app. Verify with
`aapt2 dump badging` that the package is `com.gemini.joyride`.

## 2. Install
On the phone: open the APK, allow "Install unknown apps" for the file manager,
tap Install. Android 13+ required, ARM64 device.

## 3. Open the app
Launch "Gemini Joyride". The 6-step wizard appears on first run.

## 4. Configure Gemini
Step 2: paste your own API key from https://aistudio.google.com/apikey.
Choose a model (default `gemini-3.6-flash`). Free-tier quota applies; the app
never switches to a paid model automatically.

## 5. Save the API key
Tap **Save key**. It is encrypted with Android Keystore AES-GCM; only ciphertext
is stored. The UI shows a masked value such as `••••••••abcd (abcd)`.

## 6. Test connectivity
Tap **Test connection**. You should see `Connected: <model>`. Errors:
"API key rejected" (401/403), "Model not found" (404), "Quota or rate limit
reached" (429), "Network unavailable".

## 7. Enable Accessibility
Step 4 → **Open Accessibility settings** → find **Gemini Joyride Controls** →
turn it on → return and tap **Refresh status**. On Samsung: Accessibility →
Installed apps → Gemini Joyride Controls → top switch on. The app never enables
it silently and never turns it off without your consent.

## 8. Authorize screen sharing
Step 5 → **Start screen sharing**. Android shows its own consent dialog. Choose
**Entire screen** for cross-app control, or a single app on Android 14+. Consent
is required again for every new session. Secure windows cannot be captured.

## 9. Authorize the microphone
Step 3 → **Allow microphone** only if you want voice mode. Text-only users can
skip. Permission can be revoked in Android Settings → Apps → Permissions.

## 10. Start a session
Finish the wizard or tap **Start AI session** on the dashboard. A foreground
notification appears; the session ends automatically at the configured cap
(default 10 minutes).

## 11. Voice commands
Turn **Voice: on**, speak in Bangla or English. Say **Stop** or tap STOP to end.
An ongoing reply can be interrupted (barge-in). Microphone is released when the
session stops.

## 12. Text instructions
Type e.g. "Open Chrome and tell me what's on the page" or "বর্তমান স্ক্রিনে কী আছে?" and tap **Send to Gemini**. The assistant reads the
current screenshot and visible accessibility text, proposes actions, and reports
the result.

## 13. Switch between applications
During an authorized session, return Home and open Chrome, WhatsApp, Settings,
Photos, Gmail or another compatible app. Gemini sees the newly shared screen.
Some apps expose no accessibility text; the screenshot is still used.

## 14. Stop a session
Tap **STOP**, the Quick Settings tile, the home-screen widget, or the system
status chip (Android 15 QPR1+). Screen capture and microphone resources are
released; a new session asks for consent again.

## 15. Troubleshooting
- No connection: check internet, key validity and model name.
- No screen content: re-authorize capture; some protected screens are excluded.
- Gestures fail: check that Gemini Joyride Controls is ON; some apps block
  accessibility gestures.
- App gets killed: whitelist it in your OEM battery manager.
- Need to re-authorize after a revoked capture: dashboard → **Share screen**.
- Sensitive action prompt: approve only after reading what will be typed or tapped.
- **Setup again** on the dashboard reopens the full wizard; saved key and settings
  stay intact. A bounded 6-step loop re-checks the screen between actions; STOP
  cancels it immediately.

## 16. Remove the API key
Dashboard → **Remove saved API key**. Keystore ciphertext is deleted. Uninstall
or "Clear data" also removes it; it cannot be recovered.

## 17. Revoke permissions
Android Settings → Apps → Gemini Joyride → Permissions → remove Microphone.
Settings → Accessibility → Gemini Joyride Controls → Off.
Settings → Apps → Special app access → Screen capture → stop/revoke.
This does not delete your key; remove it separately if you uninstall.
