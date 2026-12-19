package com.gemini.joyride.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.gemini.joyride.core.AppError
import com.gemini.joyride.core.Outcome
import com.gemini.joyride.gemini.AgentAction
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Executes only validated actions, in order. The model must emit `move` before
 * pointer actions; this mirrors the original Skydive bridge. Sensitive actions
 * are blocked unless the UI set [sensitiveApproved] for this batch.
 */
class ActionExecutor(private val service: AccessibilityService) {
    var sensitiveApproved: Boolean = false
    private var cursor: Pair<Int, Int> = 0 to 0

    suspend fun executeAll(
        actions: List<AgentAction>,
        frameWidth: Int,
        frameHeight: Int,
    ): Outcome<Unit> {
        val metrics = service.resources.displayMetrics
        fun sx(x: Int) = (x * metrics.widthPixels.toFloat() / maxOf(1, frameWidth)).toInt()
        fun sy(y: Int) = (y * metrics.heightPixels.toFloat() / maxOf(1, frameHeight)).toInt()

        cursor = (frameWidth / 2) to (frameHeight / 2)
        for (action in actions) {
            if (action.isSensitive() && !sensitiveApproved) {
                return Outcome.Failure(AppError(AppError.Kind.PERMISSION, "Sensitive action needs user confirmation"))
            }
            if (action.isSensitive()) sensitiveApproved = false

            val result = when (action) {
                is AgentAction.Move -> {
                    cursor = action.x to action.y
                    Outcome.Success(Unit)
                }
                is AgentAction.Click -> tap(sx(cursor.first), sy(cursor.second))
                is AgentAction.Drag -> swipe(
                    sx(cursor.first), sy(cursor.second), sx(action.x), sy(action.y),
                ).also { cursor = action.x to action.y }
                is AgentAction.Scroll -> swipe(
                    sx(cursor.first), sy(cursor.second),
                    sx((cursor.first + action.dx).coerceIn(0, frameWidth - 1)),
                    sy((cursor.second + action.dy).coerceIn(0, frameHeight - 1)),
                )
                is AgentAction.Text -> setText(action.value)
                is AgentAction.Key -> key(action.value)
                is AgentAction.Home -> {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                    Outcome.Success(Unit)
                }
                is AgentAction.Back -> {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    Outcome.Success(Unit)
                }
                is AgentAction.Stop -> Outcome.Success(Unit)
            }
            if (result is Outcome.Failure) return result
        }
        return Outcome.Success(Unit)
    }

    private fun AgentAction.isSensitive(): Boolean = when (this) {
        is AgentAction.Text -> true
        is AgentAction.Key -> value.contains("enter", true)
        else -> false
    }

    private suspend fun tap(x: Int, y: Int): Outcome<Unit> {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        return dispatch(path, 90L)
    }

    private suspend fun swipe(x1: Int, y1: Int, x2: Int, y2: Int): Outcome<Unit> {
        val path = Path().apply {
            moveTo(x1.toFloat(), y1.toFloat())
            lineTo(x2.toFloat(), y2.toFloat())
        }
        return dispatch(path, 320L)
    }

    private suspend fun dispatch(path: Path, duration: Long): Outcome<Unit> = suspendCoroutine { cont ->
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, duration))
            .build()
        service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription?) {
                    cont.resume(Outcome.Success(Unit))
                }
                override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription?) {
                    cont.resume(Outcome.Failure(AppError(AppError.Kind.UNKNOWN, "Gesture cancelled")))
                }
            },
            null,
        )
    }

    private fun setText(text: String): Outcome<Unit> {
        val focus = service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: return Outcome.Failure(AppError(AppError.Kind.PERMISSION, "No focused input"))
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return if (focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) Outcome.Success(Unit)
        else Outcome.Failure(AppError(AppError.Kind.PERMISSION, "Input rejected the text"))
    }

    private fun key(value: String): Outcome<Unit> {
        if (value.equals("enter", true)) {
            val focus = service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: return Outcome.Failure(AppError(AppError.Kind.PERMISSION, "No focused input"))
            return if (focus.performAction(AccessibilityNodeInfo.ACTION_CLICK)) Outcome.Success(Unit)
            else Outcome.Failure(AppError(AppError.Kind.PERMISSION, "IME action unavailable"))
        }
        return Outcome.Failure(
            AppError(AppError.Kind.UNKNOWN, "Key injection is limited to Enter in this build"),
        )
    }
}
