package com.gemini.joyride.gemini

import com.gemini.joyride.core.AppError
import com.gemini.joyride.core.AppException
import com.gemini.joyride.core.Outcome
import com.gemini.joyride.core.SafeLog
import com.gemini.joyride.core.map
import com.gemini.joyride.core.ScreenFrame
import com.gemini.joyride.core.UiSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Base64
import java.net.HttpURLConnection
import java.net.URL

/** Gemini implementation of [AiProvider]. HTTPS + org.json only; no API key in source. */
class GeminiProvider : AiProvider {
    companion object {
        private const val BASE = "https://generativelanguage.googleapis.com/v1beta"
        private const val TIMEOUT_MS = 30_000
        const val DEFAULT_MODEL = "gemini-3.6-flash"

        /** Verified at ai.google.dev/gemini-api/docs/models on 2026-12-19. */
        val MODELS = listOf(
            "gemini-3.6-flash",
            "gemini-3.8-flash",
            "gemini-helium",
            "gemini-3.5-flash-lite",
        )

        private const val SYSTEM = """
You control an Android phone through a narrow allowlisted action bridge.
You receive the user's instruction, a compressed screenshot, and visible accessibility text.
Reply with ONE JSON object and nothing else:
{"reply":"short status in the user's language","done":true|false,
 "actions":[{"type":"move","x":0,"y":0},{"type":"click"}]}
Allowed types: move(x,y), text(value), key(value), click, rightclick, drag(x,y),
scroll(dx,dy), home, back, stop. Coordinates are screenshot pixels and must be
inside the picture. Before clicking or dragging you MUST emit a move first.
Never output shell commands, file paths, code, or any action type not listed.
At most 12 actions per reply. For sending messages, payments, purchases, deletion,
credential entry, security settings or sharing private data, set "done":false and
explain in "reply" that the user must confirm; do not emit those actions.
If the screen is locked or a secure/payment window is shown, emit stop.
"""
    }

    private val validator = ActionValidator()

    override suspend fun testConnection(apiKey: String, model: String): Outcome<ConnectionStatus> =
        withContext(Dispatchers.IO) {
            if (model !in MODELS) return@withContext Outcome.Failure(
                AppError(AppError.Kind.UNSUPPORTED_MODEL, "Unsupported model: $model"),
            )
            http("GET", "$BASE/models/$model", apiKey, null).map { body ->
                val parsed = JSONObject(body)
                ConnectionStatus(true, parsed.optString("name").removePrefix("models/"), "Connected")
            }
        }

    override suspend fun plan(
        apiKey: String,
        model: String,
        instruction: String,
        frame: ScreenFrame?,
        ui: UiSnapshot?,
    ): Outcome<ActionPlan> = withContext(Dispatchers.IO) {
        if (model !in MODELS) return@withContext Outcome.Failure(
            AppError(AppError.Kind.UNSUPPORTED_MODEL, "Unsupported model: $model"),
        )
        val cleanInstruction = try {
            validator.instruction(instruction)
        } catch (e: IllegalArgumentException) {
            return@withContext Outcome.Failure(AppError(AppError.Kind.INVALID_RESPONSE, e.message ?: "invalid instruction"))
        }

        val body = buildPlanRequest(cleanInstruction, frame, ui)

        http("POST", "$BASE/models/$model:generateContent", apiKey, body)
            .then(::extractText)
            .then { text -> validator.parse(text, frame, ui) }
    }

    override suspend fun explain(apiKey: String, model: String, result: String): Outcome<String> =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put(
                    "contents", JSONArray().put(
                        JSONObject().put("role", "user").put(
                            "parts", JSONArray().put(
                                JSONObject().put("text", "One short sentence about this task result: $result"),
                            ),
                        ),
                    ),
                )
                .toString()
            http("POST", "$BASE/models/$model:generateContent", apiKey, body).then(::extractText)
        }

    /** Pure request builder — unit-testable without network or Android runtime. */
    fun buildPlanRequest(instruction: String, frame: ScreenFrame?, ui: UiSnapshot?): String {
        val parts = JSONArray().put(JSONObject().put("text", buildPrompt(instruction, ui)))
        if (frame != null) {
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", Base64.getEncoder().encodeToString(frame.jpeg)),
                ),
            )
        }
        return JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", SYSTEM))))
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("temperature", 0.2)
                    .put("maxOutputTokens", 1024),
            )
            .toString()
    }

    private fun buildPrompt(instruction: String, ui: UiSnapshot?): String = buildString {
        append("User instruction: ").append(instruction).append('\n')
        if (ui != null) append("Visible accessibility nodes:\n").append(ui.compact())
        else append("No accessibility tree available; use the screenshot only.\n")
    }

    private fun extractText(response: String): Outcome<String> = try {
        val root = JSONObject(response)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val reason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            Outcome.Failure(AppError(AppError.Kind.INVALID_RESPONSE, "Blocked or empty response: ${reason.ifBlank { "no candidates" }}"))
        } else {
            val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts")
            val text = (0 until (parts?.length() ?: 0))
                .mapNotNull { parts?.optJSONObject(it)?.optString("text")?.takeIf { t -> t.isNotBlank() } }
                .joinToString("\n")
            if (text.isBlank()) Outcome.Failure(AppError(AppError.Kind.INVALID_RESPONSE, "No text in response"))
            else Outcome.Success(text)
        }
    } catch (e: Exception) {
        Outcome.Failure(AppError(AppError.Kind.INVALID_RESPONSE, "Malformed API response"))
    }

    private fun http(method: String, url: String, apiKey: String, payload: String?): Outcome<String> {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.setRequestProperty("Accept", "application/json")
            if (payload != null) {
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true
                connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                Outcome.Success(text)
            } else {
                SafeLog.w("GeminiProvider", "HTTP $code")
                Outcome.Failure(mapError(code, text))
            }
        } catch (e: IOException) {
            Outcome.Failure(AppError(AppError.Kind.NETWORK, "Network unavailable", retryable = true))
        } catch (e: Exception) {
            Outcome.Failure(AppError(AppError.Kind.UNKNOWN, e.message ?: "Request failed"))
        } finally {
            connection.disconnect()
        }
    }

    private fun mapError(code: Int, body: String): AppError {
        val message = try {
            JSONObject(body).optJSONObject("error")?.optString("message").takeUnless { it.isNullOrBlank() }
                ?: "HTTP $code"
        } catch (e: Exception) { "HTTP $code" }
        return when (code) {
            400 -> AppError(AppError.Kind.INVALID_RESPONSE, message)
            401, 403 -> AppError(AppError.Kind.INVALID_KEY, "API key rejected or access denied")
            404 -> AppError(AppError.Kind.UNSUPPORTED_MODEL, "Model not found for this key")
            429 -> AppError(AppError.Kind.QUOTA, "Quota or rate limit reached", retryable = true)
            in 500..599 -> AppError(AppError.Kind.UNKNOWN, "Service error $code", retryable = true)
            else -> AppError(AppError.Kind.UNKNOWN, message)
        }
    }
}

private inline fun <T, R> Outcome<T>.then(transform: (T) -> Outcome<R>): Outcome<R> = when (this) {
    is Outcome.Success -> transform(value)
    is Outcome.Failure -> this
}
