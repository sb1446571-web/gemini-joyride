# Gemini API research (verified against official docs, 2026-12-19)

This is for you, my love.

Sources checked directly: `ai.google.dev/gemini-api/docs/models`, `/docs/interactions`,
`/docs/function-calling`, `developer.android.com/media/grow/media-projection`.
No model string below is guessed from an old tutorial.

## 1. Current interface and models

- The **Interactions API** is GA since June 2026 and is Google's recommended
  interface for new projects: `POST https://generativelanguage.googleapis.com/v1beta/interactions`
  with header `x-goog-api-key: <KEY>`.
- The older **`generateContent`** endpoint remains *fully supported* (explicitly
  stated in the Interactions doc). It is legacy, not "obsolete" — choosing it for
  a small Kotlin client avoids a large SDK dependency while keeping inline image
  input simple.
- Verified current model IDs (from `/docs/models`):
  - `gemini-4-carbon`, `gemini-4-neon`, `gemini-4-hydrogen`, `gemini-helium` (1M context)
  - `gemini-3.8-flash`, `gemini-3.6-flash`, `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`
  - Live: `gemini-live-1` (WebRTC/WS + BidiGenerateContent), `gemini-live-duplex-1`
    (v1beta, WebRTC/WS only, 1 FPS video), `gemini-4-live` (WS only)
  - Deprecated/routed away: `gemini-2.5-flash` → `gemini-3.5-flash-lite`,
    `gemini-2.5-pro` → `gemini-3.8-flash`, `gemini-4-argon` → `gemini-4-carbon`
  - Shut down: `gemini-2.0-flash`, `gemini-3-pro-preview`, **Computer Use**
    (`gemini-2.5-computer-use-preview-10-2025`), `imagen-4.0-generate`.
- **Decision:** default model `gemini-3.6-flash` (stable, multimodal, supports
  structured output). Selectable: `gemini-helium`, `gemini-3.8-flash`,
  `gemini-3.5-flash-lite`. Live is *not* assumed available: the app uses snapshots
  + voice input and labels it accordingly.

## 2. Capabilities relevant to a screen agent

| Need | Verified support | How used here |
|---|---|---|
| Text conversation | yes | `generateContent` / Interactions text input |
| Image understanding | yes (`image` modality on current models) | compressed JPEG snapshot sent as `inline_data` |
| Video / live camera | Live models only | **not** used; no false "real-time" claim |
| Audio input | Live models / audio models | implemented as Android SpeechRecognizer → text |
| Function calling | yes, both APIs | declarations for the control verbs; model never executes code |
| Structured JSON output | yes (`responseMimeType: application/json` / structured output) | `ActionPlan` parsing |
| Server-side session state | Interactions `previous_interaction_id` | not used by default; `store=false` recommended for privacy |
| Free tier | exists, with per-model rate limits; AI Studio keys | user supplies own key; no paid fallback |

## 3. Authentication and quota handling

- Key entry point for users: `https://aistudio.google.com/apikey`.
- Header `x-goog-api-key` (Interactions) or `?key=` (generateContent). Never place
  a key in an APK asset, source file, log, screenshot or public configuration.
- Verified response categories used for error mapping: `400` invalid argument /
  unsupported model, `401`/`403` invalid or revoked key, `404` model not found,
  `429` rate limit / quota, `5xx` transient server error, `8xx` connectivity.
- Retry policy: only `429` and `5xx`, exponential backoff with jitter, max 3
  attempts, and a visible warning. No automatic model upgrade to a paid tier.

## 4. Why the original Joyride backend cannot be reused

The APK's `assets/skydive/*.mjs` and upstream `kernel/runtime/skydive/*.mjs`
implement an **OpenAI Skydive** session: WebRTC offer/answer, a negotiated data
channel (`negotiated:true, id:0`), and a strict Android command bridge. It requires
ChatGPT account sign-in and OpenAI entitlement. There is no Gemini code to reuse;
the only reusable artifact is the *architecture* (FGS + MediaProjection +
Accessibility + validated command set), which is MIT-licensed by
`fundotinc/joyride` and attributed in `NOTICE.md`.

## 5. Implemented provider contract

`AiProvider` (in `:gemini`) exposes:

- `testConnection(apiKey, model)` — lists accessible models, never logs the key
- `plan(instruction, screen, uiTree, model)` — returns `ActionPlan` (JSON schema)
- `explain(result, model)` — natural-language status

`GeminiProvider` uses `HttpURLConnection` + `org.json` on `Dispatchers.IO`, so the
build needs no third-party HTTP SDK. Request bodies and error messages are
redacted before logging.

## 6. Rate-limit / cost safeguards in the design

- Snapshot compression: JPEG quality 70, max edge 1080 px.
- Duplicate-frame detection (perceptual hash) suppresses identical frames.
- Context reduction: only the latest screenshot + trimmed accessibility tree.
- Session cap default 10 minutes; Stop releases camera/mic/screen resources.
- No silent paid-model fallback; user explicitly picks a model.
