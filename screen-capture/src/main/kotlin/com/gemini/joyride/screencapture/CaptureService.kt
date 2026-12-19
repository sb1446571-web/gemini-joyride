package com.gemini.joyride.screencapture

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Foreground service of type mediaProjection|microphone (declared in app manifest). */
class CaptureService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        // Android 14+ requires an explicit type matching the manifest declaration.
        // Only declare microphone when the user actually granted RECORD_AUDIO.
        val type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, buildNotification(), type)
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
        return START_NOT_STICKY
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID, "Gemini Joyride session", NotificationManager.IMPORTANCE_LOW,
        )
        channel.description = "Active Gemini Joyride screen-sharing session"
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Gemini Joyride")
            .setContentText("Session active — tap in the app to stop")
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "joyride_session"
        private const val NOTIFICATION_ID = 4101
        fun start(context: Context) = context.startForegroundService(Intent(context, CaptureService::class.java))
        fun stop(context: Context) = context.stopService(Intent(context, CaptureService::class.java))
    }
}
