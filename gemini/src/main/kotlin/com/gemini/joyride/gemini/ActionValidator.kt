package com.gemini.joyride.gemini

import com.gemini.joyride.core.AppError
import com.gemini.joyride.core.AppException
import com.gemini.joyride.core.Outcome
import com.gemini.joyride.core.ScreenFrame
import com.gemini.joyride.core.UiSnapshot
import org.json.JSONArray
import org.json.JSONObject

/**
 * The model never executes code. It can only emit the verbs below with numeric
 * arguments inside the captured picture. Unknown verbs and out-of-bounds points
 * are rejected exactly as the original Skydive bridge rejects them.
 */
class ActionValidator {
    companion object {
        private const val MAX_ACTIONS = 12
        private const val MAX_TEXT = 4096
        private const val MAX_INSTRUCTION = 8192
        private val KEY = Regex("[A-Za-z0-9_+]{1,32}")
        private val SENSITIVE = Regex(
            "(send|submit|pay|purchase|buy|delete|remove|transfer|share|confirm|" +
                "sign|password|otp|card|account|settings|send money)", RegexOption.IGNORE_CASE,
        )

        /** Verbs the prompt is allowed to produce. */
        val VERBS = listOf("move", "text", "key", "click", "rightclick", "drag", "scroll", "home", "back", "stop")
    }

    fun instruction(value: String): String {
        val trimmed = value.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= MAX_INSTRUCTION) { "Instruction must be 1..$MAX_INSTRUCTION characters" }
        return trimmed
    }

    fun parse(raw: String, frame: ScreenFrame?, ui: UiSnapshot?): Outcome<ActionPlan> = Outcome.of {
        val root = try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw AppException(AppError(AppError.Kind.INVALID_RESPONSE, "Model did not return JSON"))
        }
        val actionsJson = root.optJSONArray("actions") ?: JSONArray()
        require(actionsJson.length() <= MAX_ACTIONS) { "Too many actions" }
        val actions = mutableListOf<AgentAction>()
        var sensitive = false
        var cursorX = -1
        var cursorY = -1
        for (i in 0 until actionsJson.length()) {
            val item = actionsJson.getJSONObject(i)
            val type = item.optString("type")
            val action = when (type) {
                "move" -> {
                    cursorX = point(item, "x", frame)
                    cursorY = point(item, "y", frame)
                    AgentAction.Move(cursorX, cursorY)
                }
                "text" -> {
                    val text = item.optString("value")
                    require(text.isNotEmpty() && text.length <= MAX_TEXT) { "Invalid text length" }
                    require(!text.contains('\n') && !text.contains('\r')) { "Newlines in text are not allowed" }
                    sensitive = true // typing can submit a message or form
                    AgentAction.Text(text)
                }
                "key" -> {
                    val key = item.optString("value")
                    require(KEY.matches(key)) { "Invalid key" }
                    if (key.contains("Enter", true)) sensitive = true
                    AgentAction.Key(key)
                }
                "click" -> {
                    // The model emits `move` before `click`, so use the last cursor.
                    sensitive = sensitive || touchesSensitiveNode(cursorX, cursorY, ui)
                    AgentAction.Click(false)
                }
                "rightclick" -> AgentAction.Click(true)
                "drag" -> AgentAction.Drag(point(item, "x", frame), point(item, "y", frame))
                "scroll" -> {
                    val dx = item.optInt("dx")
                    val dy = item.optInt("dy")
                    require(dx != 0 || dy != 0) { "Empty scroll" }
                    if (frame != null) {
                        require(kotlin.math.abs(dx) < frame.width && kotlin.math.abs(dy) < frame.height) { "Scroll out of picture" }
                    }
                    AgentAction.Scroll(dx, dy)
                }
                "home" -> AgentAction.Home
                "back" -> AgentAction.Back
                "stop" -> AgentAction.Stop
                else -> throw AppException(AppError(AppError.Kind.INVALID_RESPONSE, "Unsupported action: $type"))
            }
            actions.add(action)
        }
        val reply = root.optString("reply").take(2000)
        val done = root.optBoolean("done", actions.isEmpty())
        ActionPlan(reply, done, actions, sensitive)
    }

    private fun point(item: JSONObject, field: String, frame: ScreenFrame?): Int {
        val value = item.optInt(field, Int.MIN_VALUE)
        require(value >= 0) { "Negative coordinate" }
        if (frame != null) require(value < maxOf(1, if (field == "x") frame.width else frame.height)) { "Point outside picture" }
        return value
    }

    /** A click on a node whose label looks sensitive needs explicit user approval. */
    private fun touchesSensitiveNode(x: Int, y: Int, ui: UiSnapshot?): Boolean {
        if (x < 0 || y < 0 || ui == null) return false
        return ui.nodes.any { node ->
            node.bounds.contains(x, y) && SENSITIVE.containsMatchIn(node.text.orEmpty())
        }
    }
}
