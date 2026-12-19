package com.gemini.joyride.core

import android.util.Log

/** Prevents an API key from ever reaching logcat or an error message shown to the user. */
object Redactor {
    fun mask(secret: String?): String {
        if (secret.isNullOrBlank()) return "not set"
        val tail = secret.takeLast(4)
        return "••••••••$tail ($tail)"
    }

    fun scrub(message: String, secrets: Collection<String> = emptyList()): String {
        var result = message
        secrets.forEach { secret ->
            if (secret.length >= 6) result = result.replace(secret, "[REDACTED]")
        }
        // AI Studio keys and similar long tokens, regardless of prefix.
        return result.replace(Regex("[A-Za-z0-9_-]{28,}"), "[REDACTED]")
    }
}

object SafeLog {
    fun d(tag: String, message: String) = Log.d(tag, Redactor.scrub(message))
    fun w(tag: String, message: String) = Log.w(tag, Redactor.scrub(message))
    fun e(tag: String, message: String) = Log.e(tag, Redactor.scrub(message))
}
