package com.gemini.joyride.session

import android.annotation.TargetApi
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.gemini.joyride.core.SafeLog

/** Quick Settings toggle. No permissions are enabled from here. */
@TargetApi(33)
class SessionTile : TileService() {
    override fun onStartListening() { update() }

    override fun onClick() {
        val manager = SessionRegistry.manager ?: return update()
        if (manager.isActive) manager.stop() else manager.start()
        update()
    }

    private fun update() {
        val tile = qsTile ?: return
        val active = SessionRegistry.manager?.isActive == true
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "Joyride Active" else "Gemini Joyride"
        tile.contentDescription = if (active) "Tap to stop session" else "Tap to start session"
        runCatching { tile.updateTile() }
        SafeLog.d("Tile", "state=$active")
    }
}
