package com.gemini.joyride.session

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Home-screen widget: a single "Start / Stop" button. */
class StartWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        super.onUpdate(context, manager, ids)
        val active = SessionRegistry.manager?.isActive == true
        ids.forEach { id ->
            val intent = Intent(context, WidgetClickReceiver::class.java).apply {
                action = ACTION_TOGGLE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            }
            val pending = PendingIntent.getBroadcast(
                context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val views = RemoteViews(context.packageName, R.layout.widget_start)
            views.setOnClickPendingIntent(R.id.widget_button, pending)
            views.setTextViewText(
                R.id.widget_button,
                if (active) "Stop session" else "Start Gemini Joyride",
            )
            manager.updateAppWidget(id, views)
        }
    }

    class WidgetClickReceiver : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION_TOGGLE) return
            val manager = SessionRegistry.manager ?: return
            if (manager.isActive) manager.stop() else manager.start()
            val ids = AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, StartWidget::class.java))
            StartWidget().onUpdate(context, AppWidgetManager.getInstance(context), ids)
        }
    }

    companion object { const val ACTION_TOGGLE = "com.gemini.joyride.WIDGET_TOGGLE" }
}
