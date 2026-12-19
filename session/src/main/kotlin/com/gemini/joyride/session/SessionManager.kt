package com.gemini.joyride.session

import com.gemini.joyride.storage.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One session at a time. The 10-minute default cap is configurable 1..10. */
class SessionManager(private val settings: SettingsStore) {
    sealed interface State {
        data object Idle : State
        data object Starting : State
        data class Active(val startedAtMs: Long) : State
        data object Stopping : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    var onStopRequested: (() -> Unit)? = null

    fun start() {
        if (_state.value is State.Active || _state.value is State.Starting) return
        _state.value = State.Starting
        _state.value = State.Active(System.currentTimeMillis())
    }

    fun markError(message: String) { _state.value = State.Error(message) }

    fun stop() {
        val current = _state.value
        if (current is State.Idle || current is State.Stopping) return
        _state.value = State.Stopping
        onStopRequested?.invoke()
        _state.value = State.Idle
    }

    fun failAndStop(message: String) {
        onStopRequested?.invoke()
        _state.value = State.Error(message)
    }

    fun elapsedMs(): Long {
        val state = _state.value
        return if (state is State.Active) System.currentTimeMillis() - state.startedAtMs else 0L
    }

    fun remainingMs(): Long {
        val cap = settings.settings.value.sessionMinutes * 60_000L
        return maxOf(0L, cap - elapsedMs())
    }

    fun isExpired(): Boolean = _state.value is State.Active && remainingMs() == 0L

    val isActive: Boolean get() = _state.value is State.Active
}

/** Process-local registry so the tile/widget reach the same session instance. */
object SessionRegistry {
    @Volatile var manager: SessionManager? = null
}
