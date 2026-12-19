package com.gemini.joyride

import android.Manifest
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gemini.joyride.accessibility.ControlsAccessibilityService
import com.gemini.joyride.core.AppScope
import com.gemini.joyride.core.Outcome
import com.gemini.joyride.core.ScreenFrame
import com.gemini.joyride.gemini.ActionPlan
import com.gemini.joyride.gemini.GeminiProvider
import com.gemini.joyride.screencapture.CaptureService
import com.gemini.joyride.screencapture.ProjectionHolder
import com.gemini.joyride.screencapture.ScreenCaptureManager
import com.gemini.joyride.session.SessionManager
import com.gemini.joyride.session.SessionRegistry
import com.gemini.joyride.storage.SecureKeyStore
import com.gemini.joyride.storage.SettingsStore
import com.gemini.joyride.ui.Dashboard
import com.gemini.joyride.ui.JoyrideTheme
import com.gemini.joyride.ui.OnboardingWizard
import com.gemini.joyride.ui.UiAction
import com.gemini.joyride.ui.UiState
import com.gemini.joyride.voice.VoiceController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var keys: SecureKeyStore
    private lateinit var settings: SettingsStore
    private lateinit var provider: GeminiProvider
    private lateinit var session: SessionManager
    private val capture = ScreenCaptureManager()
    private var voice: VoiceController? = null

    private var ui by mutableStateOf(UiState())
    private data class PendingAction(
        val instruction: String,
        val step: Int,
        val plan: ActionPlan,
        val frame: ScreenFrame?,
    )
    private var pendingAction: PendingAction? = null
    private var timerJob: kotlinx.coroutines.Job? = null
    @Volatile private var cancelled = false

    companion object {
        private const val MAX_AGENT_STEPS = 6
        private const val UI_SETTLE_MS = 700L
    }

    private val micRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        update { copy(microphone = granted, status = if (granted) "Microphone granted" else "Microphone denied — text only") }
        if (granted && ui.voiceEnabled) startVoice()
    }

    private val captureRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val manager = getSystemService(MediaProjectionManager::class.java)
            val token = manager.getMediaProjection(result.resultCode, result.data!!)!!
            ProjectionHolder.current = token
            val metrics = resources.displayMetrics
            capture.start(token, metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
            CaptureService.start(this)
            update { copy(capture = true, status = "Screen sharing authorized") }
        } else {
            update { copy(status = "Screen sharing cancelled") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keys = SecureKeyStore(this)
        settings = SettingsStore(this)
        provider = GeminiProvider()
        // Reuse the Application-owned instance so tile/widget and UI never diverge.
        session = SessionRegistry.manager ?: SessionManager(settings).also { SessionRegistry.manager = it }
        session.onStopRequested = { releaseResources() }
        capture.onStopped = { onCaptureStopped() }

        val saved = settings.settings.value
        ui = UiState(
            onboardingDone = saved.onboarded,
            hasKey = keys.hasApiKey(),
            apiKeyMasked = keys.maskedApiKey(),
            model = saved.model,
            voiceEnabled = saved.voiceEnabled,
            screenUnderstanding = saved.screenUnderstanding,
            language = saved.language,
            accessibility = ControlsAccessibilityService.isEnabled(this),
            microphone = micGranted(),
        )

        setContent {
            JoyrideTheme {
                if (ui.onboardingDone) Dashboard(ui, ::handle) else OnboardingWizard(ui, ::handle)
            }
        }
        startTimerLoop()
    }

    private fun handle(action: UiAction) {
        when (action) {
            UiAction.Next -> update { copy(step = (step + 1).coerceAtMost(5)) }
            UiAction.Back -> update { copy(step = (step - 1).coerceAtLeast(0)) }
            is UiAction.SaveKey -> {
                runCatching { keys.saveApiKey(action.key) }
                    .onSuccess { update { copy(hasKey = true, apiKeyMasked = keys.maskedApiKey(), status = "API key saved (encrypted)") } }
                    .onFailure { update { copy(status = "Could not save key: ${it.message}") } }
            }
            UiAction.TestConnection -> {
                val key = keys.loadApiKey()
                if (key == null) return update { copy(connection = "No key saved") }
                update { copy(busy = true, connection = "Testing…") }
                AppScope.scope.launch {
                    val result = provider.testConnection(key, ui.model)
                    update {
                        copy(
                            busy = false,
                            connection = when (result) {
                                is Outcome.Success -> "Connected: ${result.value.model}"
                                is Outcome.Failure -> "Failed: ${result.error.message}"
                            },
                        )
                    }
                }
            }
            is UiAction.SelectModel -> {
                settings.update { it.copy(model = action.model) }
                update { copy(model = action.model, connection = "Not tested") }
            }
            is UiAction.ToggleVoice -> {
                settings.update { it.copy(voiceEnabled = action.enabled) }
                update { copy(voiceEnabled = action.enabled) }
                if (action.enabled) {
                    if (!micGranted()) micRequest.launch(Manifest.permission.RECORD_AUDIO) else startVoice()
                } else {
                    voice?.release(); voice = null
                }
            }
            UiAction.RequestMic -> micRequest.launch(Manifest.permission.RECORD_AUDIO)
            UiAction.OpenAccessibility -> ControlsAccessibilityService.openSettings(this)
            UiAction.RefreshStatus -> update {
                copy(
                    accessibility = ControlsAccessibilityService.isEnabled(this@MainActivity),
                    microphone = micGranted(),
                    apiKeyMasked = keys.maskedApiKey(),
                    hasKey = keys.hasApiKey(),
                )
            }
            UiAction.StartCapture -> askForCapture()
            UiAction.StartSession -> {
                if (!keys.hasApiKey()) {
                    update { copy(status = "Save a Gemini API key first") }
                    return
                }
                if (!ui.capture) {
                    update { copy(status = "Authorize screen sharing first") }
                    askForCapture()
                    return
                }
                settings.update { it.copy(onboarded = true) }
                session.start()
                CaptureService.start(this)
                update { copy(onboardingDone = true, sessionActive = true, status = "Session started") }
            }
            UiAction.StopSession -> {
                cancelled = true
                voice?.stopListening()
                voice?.stopSpeaking()
                session.stop()
                update { copy(sessionActive = false, busy = false, pendingConfirmation = null, status = "Session stopped; resources released") }
            }
            is UiAction.SetInstruction -> update { copy(instruction = action.text) }
            UiAction.SendInstruction -> runAgent(ui.instruction.trim())
            UiAction.ConfirmSensitive -> {
                val pending = pendingAction
                pendingAction = null
                update { copy(pendingConfirmation = null, busy = true, status = "Approved action running…") }
                if (pending != null) {
                    AppScope.scope.launch {
                        when (val executed = executeActions(pending.plan, pending.frame, approved = true)) {
                            is Outcome.Failure -> update {
                                copy(busy = false, status = "Action failed: ${executed.error.message}")
                            }
                            is Outcome.Success -> {
                                if (pending.plan.done) {
                                    update {
                                        copy(
                                            busy = false,
                                            instruction = "",
                                            status = pending.plan.reply.ifBlank { "Done" },
                                        )
                                    }
                                    if (ui.voiceEnabled) voice?.speak(pending.plan.reply, ui.language)
                                } else {
                                    val key = keys.loadApiKey()
                                    if (key != null) agentLoop(key, pending.instruction, pending.step + 1)
                                    else update { copy(busy = false) }
                                }
                            }
                        }
                    }
                }
            }
            UiAction.DismissSensitive -> {
                cancelled = true
                pendingAction = null
                update { copy(pendingConfirmation = null, busy = false, status = "Action cancelled") }
            }
            is UiAction.SetLanguage -> {
                settings.update { it.copy(language = action.language) }
                update { copy(language = action.language) }
            }
            UiAction.RemoveKey -> {
                keys.clearApiKey()
                update { copy(hasKey = false, apiKeyMasked = "not set", connection = "Not tested") }
            }
            UiAction.RestartOnboarding -> {
                settings.update { it.copy(onboarded = false) }
                update { copy(onboardingDone = false, step = 0) }
            }
        }
    }

    private fun askForCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        captureRequest.launch(manager.createScreenCaptureIntent())
    }

    private fun startVoice() {
        val controller = voice ?: VoiceController(this).also { voice = it }
        controller.onFinal = { text ->
            update { copy(status = "Heard: $text") }
            runAgent(text)
        }
        controller.onError = { message -> update { copy(status = message) } }
        controller.startListening(ui.language)
    }

    private fun runAgent(instruction: String) {
        val key = keys.loadApiKey()
        if (key == null) return update { copy(status = "Save a Gemini API key first") }
        if (instruction.isBlank()) return
        cancelled = false
        update { copy(busy = true, status = "Gemini is thinking…") }
        AppScope.scope.launch { agentLoop(key, instruction, 0) }
    }

    /** Bounded observe → plan → execute → re-observe loop; stops on user cancel. */
    private suspend fun agentLoop(key: String, instruction: String, startStep: Int) {
        var lastFrame: ScreenFrame? = null
        var finalReply = "Done"
        var stepsRun = 0
        try {
            for (step in startStep until MAX_AGENT_STEPS) {
                if (cancelled || !session.isActive) { finalReply = "Session stopped"; break }
                stepsRun++
                val frame = if (ui.screenUnderstanding) (capture.latestFrame() ?: lastFrame) else null
                lastFrame = frame
                val snapshot = ControlsAccessibilityService.instance?.snapshot()
                val prompt = if (step == 0) instruction
                else "Continue this task: $instruction. The screen may have changed; inspect it, act, or finish."
                when (val outcome = provider.plan(key, ui.model, prompt, frame, snapshot)) {
                    is Outcome.Failure -> {
                        finalReply = "Gemini: ${outcome.error.message}"
                        break
                    }
                    is Outcome.Success -> {
                        val plan = outcome.value
                        finalReply = plan.reply.ifBlank { "Done" }
                        if (plan.sensitive) {
                            pendingAction = PendingAction(instruction, step, plan, frame)
                            update { copy(busy = false, pendingConfirmation = finalReply) }
                            return // resumes after explicit user approval
                        }
                        when (val executed = executeActions(plan, frame, approved = false)) {
                            is Outcome.Failure -> {
                                finalReply = "Action failed: ${executed.error.message}"
                                break
                            }
                            is Outcome.Success -> Unit
                        }
                        if (plan.done || plan.actions.isEmpty()) break
                        delay(UI_SETTLE_MS)
                    }
                }
            }
            if (finalReply == "Done" && stepsRun >= MAX_AGENT_STEPS) {
                finalReply = "Stopped at the $MAX_AGENT_STEPS-step limit"
            }
        } finally {
            update { copy(busy = false, status = finalReply, instruction = "") }
            if (ui.voiceEnabled && voice?.isListening == false && session.isActive) startVoice()
        }
    }

    private suspend fun executeActions(
        plan: ActionPlan,
        frame: ScreenFrame?,
        approved: Boolean,
    ): Outcome<Unit> {
        val service = ControlsAccessibilityService.instance
            ?: return Outcome.Failure(
                com.gemini.joyride.core.AppError(
                    com.gemini.joyride.core.AppError.Kind.PERMISSION,
                    "Enable Gemini Joyride Controls in Accessibility settings",
                ),
            )
        if (plan.actions.isEmpty()) return Outcome.Success(Unit)
        val executor = service.executor()
        if (approved) executor.sensitiveApproved = true
        val metrics = resources.displayMetrics
        return executor.executeAll(
            plan.actions,
            frame?.width ?: metrics.widthPixels,
            frame?.height ?: metrics.heightPixels,
        )
    }

    private fun startTimerLoop() {
        timerJob = AppScope.scope.launch {
            while (true) {
                delay(1000)
                if (session.isActive) {
                    val elapsed = session.elapsedMs()
                    update { copy(timer = "%02d:%02d".format(elapsed / 60000, (elapsed / 1000) % 60)) }
                    if (session.isExpired()) {
                        update { copy(status = "Session reached the configured time cap") }
                        session.failAndStop("Session expired")
                        releaseResources()
                    }
                }
            }
        }
    }

    private fun onCaptureStopped() {
        cancelled = true
        update { copy(capture = false, busy = false, pendingConfirmation = null, status = "Screen capture stopped by the system") }
        if (session.isActive) session.failAndStop("Screen capture revoked")
        releaseResources()
    }

    private fun releaseResources() {
        runCatching { capture.release() }
        ProjectionHolder.current = null
        runCatching { CaptureService.stop(this) }
        runCatching { voice?.release() }
        voice = null
    }

    private fun micGranted(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun update(transform: UiState.() -> UiState) {
        runOnUiThread { ui = ui.transform() }
    }

    override fun onDestroy() {
        cancelled = true
        timerJob?.cancel()
        releaseResources()
        super.onDestroy()
    }
}
