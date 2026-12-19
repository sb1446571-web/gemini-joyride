package com.gemini.joyride.ui

data class UiState(
    val step: Int = 0,
    val onboardingDone: Boolean = false,
    val apiKeyMasked: String = "not set",
    val hasKey: Boolean = false,
    val model: String = "gemini-3.6-flash",
    val connection: String = "Not tested",
    val accessibility: Boolean = false,
    val microphone: Boolean = false,
    val capture: Boolean = false,
    val voiceEnabled: Boolean = false,
    val screenUnderstanding: Boolean = true,
    val sessionActive: Boolean = false,
    val timer: String = "00:00",
    val status: String = "Ready",
    val busy: Boolean = false,
    val instruction: String = "",
    val pendingConfirmation: String? = null,
    val language: String = "bn",
)

sealed class UiAction {
    data object Next : UiAction()
    data object Back : UiAction()
    data class SaveKey(val key: String) : UiAction()
    data object TestConnection : UiAction()
    data class SelectModel(val model: String) : UiAction()
    data class ToggleVoice(val enabled: Boolean) : UiAction()
    data object RequestMic : UiAction()
    data object OpenAccessibility : UiAction()
    data object RefreshStatus : UiAction()
    data object StartCapture : UiAction()
    data object StartSession : UiAction()
    data object StopSession : UiAction()
    data class SetInstruction(val text: String) : UiAction()
    data object SendInstruction : UiAction()
    data object ConfirmSensitive : UiAction()
    data object DismissSensitive : UiAction()
    data class SetLanguage(val language: String) : UiAction()
    data object RemoveKey : UiAction()
    data object RestartOnboarding : UiAction()
}
