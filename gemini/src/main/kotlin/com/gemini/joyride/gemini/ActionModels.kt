package com.gemini.joyride.gemini

/** Allowlisted action verbs. Mirrors the narrow bridge in joyride's android.mjs. */
sealed class AgentAction {
    data class Move(val x: Int, val y: Int) : AgentAction()
    data class Text(val value: String) : AgentAction()
    data class Key(val value: String) : AgentAction()
    data class Click(val right: Boolean) : AgentAction()
    data class Drag(val x: Int, val y: Int) : AgentAction()
    data class Scroll(val dx: Int, val dy: Int) : AgentAction()
    data object Home : AgentAction()
    data object Back : AgentAction()
    data object Stop : AgentAction()
}

data class ActionPlan(
    val reply: String,
    val done: Boolean,
    val actions: List<AgentAction>,
    val sensitive: Boolean,
)

enum class Sensitivity { NONE, CONFIRM_REQUIRED }
