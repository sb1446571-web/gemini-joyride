package com.gemini.joyride.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityEvent.TYPE_TOUCH_INTERACTION_START
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOWS_CHANGED
import com.gemini.joyride.core.SafeLog

/** "Gemini Joyride Controls". Must be enabled manually by the user. */
class ControlsAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            eventTypes = TYPE_VIEW_FOCUSED or TYPE_VIEW_TEXT_CHANGED or
                TYPE_WINDOW_STATE_CHANGED or TYPE_VIEW_TEXT_SELECTION_CHANGED or
                TYPE_TOUCH_INTERACTION_START or TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_INPUT_METHOD_EDITOR
        }
        instance = this
        SafeLog.d("Controls", "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Snapshots are taken on demand by the session loop; no hidden actions here.
    }

    override fun onInterrupt() {
        SafeLog.w("Controls", "Accessibility interrupted")
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun snapshot() = UiTreeReader.read(this)
    fun executor() = ActionExecutor(this)

    companion object {
        @Volatile var instance: ControlsAccessibilityService? = null

        fun isEnabled(context: Context): Boolean {
            val raw = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val id = "${context.packageName}/${ControlsAccessibilityService::class.java.name}"
            return raw.split(':').any { it.equals(id, ignoreCase = true) }
        }

        fun openSettings(context: Context) {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
