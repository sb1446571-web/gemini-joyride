package com.gemini.joyride.testing

import com.gemini.joyride.core.Outcome
import android.graphics.Rect
import com.gemini.joyride.core.ScreenFrame
import com.gemini.joyride.core.UiNode
import com.gemini.joyride.core.UiSnapshot
import com.gemini.joyride.gemini.ActionValidator
import com.gemini.joyride.gemini.AgentAction
import com.gemini.joyride.gemini.GeminiProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionValidatorTest {
    private val validator = ActionValidator()
    private val frame = ScreenFrame(1080, 2400, ByteArray(0), "digest", 0L)

    @Test
    fun acceptsAllowlistedMoveAndClick() {
        val json = """{"reply":"ok","done":false,"actions":[{"type":"move","x":10,"y":20},{"type":"click"}]}"""
        val result = validator.parse(json, frame, null) as Outcome.Success
        assertEquals(2, result.value.actions.size)
        assertTrue(result.value.actions[0] is AgentAction.Move)
        assertTrue(result.value.actions[1] is AgentAction.Click)
        assertEquals(false, result.value.sensitive)
    }

    @Test
    fun rejectsOutOfFramePoint() {
        val json = """{"actions":[{"type":"move","x":2000,"y":20}]}"""
        assertTrue(validator.parse(json, frame, null) is Outcome.Failure)
    }

    @Test
    fun rejectsUnknownActionType() {
        val json = """{"actions":[{"type":"exec","command":"rm -rf /"}]}"""
        assertTrue(validator.parse(json, frame, null) is Outcome.Failure)
    }

    @Test
    fun textIsAlwaysSensitive() {
        val json = """{"reply":"send it","actions":[{"type":"text","value":"Hi"}]}"""
        val result = validator.parse(json, frame, null) as Outcome.Success
        assertTrue(result.value.sensitive)
    }

    @Test
    fun rejectsLongTextAndNewlines() {
        val newline = """{"actions":[{"type":"text","value":"a\nb"}]}"""
        assertTrue(validator.parse(newline, frame, null) is Outcome.Failure)
        val long = """{"actions":[{"type":"text","value":"${"x".repeat(5000)}"}]}"""
        assertTrue(validator.parse(long, frame, null) is Outcome.Failure)
    }

    @Test
    fun acceptsScrollWithinPicture() {
        val json = """{"actions":[{"type":"scroll","dx":0,"dy":-500}]}"""
        val result = validator.parse(json, frame, null) as Outcome.Success
        assertTrue(result.value.actions[0] is AgentAction.Scroll)
        assertTrue(validator.parse("""{"actions":[{"type":"scroll","dx":5000,"dy":0}]}""", frame, null) is Outcome.Failure)
    }

    @Test
    fun instructionLengthIsBounded() {
        assertEquals("hello", validator.instruction("  hello  "))
        var threw = false
        try { validator.instruction("x".repeat(9000)) } catch (e: IllegalArgumentException) { threw = true }
        assertTrue(threw)
    }

    @Test
    fun clickOnSensitiveNodeRequiresConfirmation() {
        val ui = UiSnapshot(
            "com.example.messenger",
            listOf(UiNode("Send", null, null, Rect(10, 10, 100, 60), true, false, false)),
            0L,
        )
        val json = """{"actions":[{"type":"move","x":20,"y":20},{"type":"click"}]}"""
        val result = validator.parse(json, frame, ui) as Outcome.Success
        assertTrue(result.value.sensitive)
    }

    @Test
    fun requestIncludesJpegAndJsonSchema() {
        val sample = ScreenFrame(100, 200, byteArrayOf(1, 2, 3), "digest", 0L)
        val body = JSONObject(GeminiProvider().buildPlanRequest("hello", sample, null))
        val parts = body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertEquals(2, parts.length())
        assertEquals(
            "image/jpeg",
            parts.getJSONObject(1).getJSONObject("inline_data").getString("mime_type"),
        )
        assertEquals(
            "application/json",
            body.getJSONObject("generationConfig").getString("responseMimeType"),
        )
        assertTrue(
            body.getJSONObject("systemInstruction")
                .getJSONArray("parts").getJSONObject(0).getString("text").isNotBlank(),
        )
    }
}
