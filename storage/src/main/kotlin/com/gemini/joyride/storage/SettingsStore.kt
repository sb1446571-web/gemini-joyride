package com.gemini.joyride.storage

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSettings(
    val model: String = DEFAULT_MODEL,
    val voiceEnabled: Boolean = false,
    val muted: Boolean = false,
    val screenUnderstanding: Boolean = true,
    val sessionMinutes: Int = 10,
    val language: String = "bn",
    val onboarded: Boolean = false,
) {
    companion object { const val DEFAULT_MODEL = "gemini-3.6-flash" }

    init { require(sessionMinutes in 1..10) { "Session cap must be 1..10 minutes" } }
}

/** Non-secret preferences; the API key itself lives only in [SecureKeyStore]. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("joyride_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun load(): UserSettings = UserSettings(
        model = prefs.getString("model", UserSettings.DEFAULT_MODEL) ?: UserSettings.DEFAULT_MODEL,
        voiceEnabled = prefs.getBoolean("voice", false),
        muted = prefs.getBoolean("muted", false),
        screenUnderstanding = prefs.getBoolean("screen", true),
        sessionMinutes = prefs.getInt("minutes", 10).coerceIn(1, 10),
        language = prefs.getString("language", "bn") ?: "bn",
        onboarded = prefs.getBoolean("onboarded", false),
    )

    fun update(transform: (UserSettings) -> UserSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putString("model", next.model)
            .putBoolean("voice", next.voiceEnabled)
            .putBoolean("muted", next.muted)
            .putBoolean("screen", next.screenUnderstanding)
            .putInt("minutes", next.sessionMinutes)
            .putString("language", next.language)
            .putBoolean("onboarded", next.onboarded)
            .apply()
        _settings.value = next
    }
}
