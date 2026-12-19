package com.gemini.joyride.core

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Application-wide scope; never log secrets from exceptions. */
object AppScope {
    private val handler = CoroutineExceptionHandler { _, throwable ->
        SafeLog.e("AppScope", Redactor.scrub(throwable.message ?: "error"))
    }
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + handler)
}
