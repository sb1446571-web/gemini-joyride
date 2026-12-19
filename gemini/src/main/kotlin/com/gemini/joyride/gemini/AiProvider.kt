package com.gemini.joyride.gemini

import com.gemini.joyride.core.AppError
import com.gemini.joyride.core.Outcome
import com.gemini.joyride.core.ScreenFrame
import com.gemini.joyride.core.UiSnapshot

/** Provider abstraction. Only Gemini is implemented; no silent provider swapping. */
interface AiProvider {
    suspend fun testConnection(apiKey: String, model: String): Outcome<ConnectionStatus>
    suspend fun plan(
        apiKey: String,
        model: String,
        instruction: String,
        frame: ScreenFrame?,
        ui: UiSnapshot?,
    ): Outcome<ActionPlan>
    suspend fun explain(apiKey: String, model: String, result: String): Outcome<String>
}

data class ConnectionStatus(val available: Boolean, val model: String, val detail: String)

fun invalidKey(error: AppError) = error.kind == AppError.Kind.INVALID_KEY
