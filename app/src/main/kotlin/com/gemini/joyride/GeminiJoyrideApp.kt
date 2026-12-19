package com.gemini.joyride

import android.app.Application
import com.gemini.joyride.session.SessionManager
import com.gemini.joyride.session.SessionRegistry
import com.gemini.joyride.storage.SettingsStore

class GeminiJoyrideApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionRegistry.manager = SessionManager(SettingsStore(this))
    }
}
