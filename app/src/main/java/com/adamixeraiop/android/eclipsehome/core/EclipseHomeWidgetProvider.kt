package com.adamixeraiop.android.eclipsehome.core

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.adamixeraiop.android.eclipsehome.R

/**
 * Lightweight Home Screen Widget for EclipseHome 1.1.2-Beta providing one-tap
 * access to Lights, Lock Doors, and Eclipse AI without leaving the launcher.
 */
class EclipseHomeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (!BuildConfig.IS_BETA_BUILD) return
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, buildRemoteViews(context))
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            if (!BuildConfig.IS_BETA_BUILD) return
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, EclipseHomeWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val views = buildRemoteViews(context)
                ids.forEach { id -> manager.updateAppWidget(id, views) }
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_eclipse_quick)
            val lightsOn = EclipseQuickActionIntents.readLightsOn(context)
            val doorsLocked = EclipseQuickActionIntents.readDoorsLocked(context)

            val statusText = when {
                lightsOn && doorsLocked -> "Lights On • Locked"
                lightsOn -> "Lights On"
                doorsLocked -> "Doors Locked"
                else -> context.getString(R.string.widget_eclipse_ready)
            }
            views.setTextViewText(R.id.widget_status, statusText)

            val lightsIntent = PendingIntent.getActivity(
                context,
                4201,
                EclipseQuickActionIntents.createLaunchIntent(
                    context = context,
                    tabRoute = "home",
                    quickAction = EclipseQuickActionIntents.ACTION_TOGGLE_LIGHTS
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val lockIntent = PendingIntent.getActivity(
                context,
                4202,
                EclipseQuickActionIntents.createLaunchIntent(
                    context = context,
                    tabRoute = "ai",
                    quickAction = EclipseQuickActionIntents.ACTION_LOCK_DOORS,
                    launchPrompt = "Lock all doors"
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val aiIntent = PendingIntent.getActivity(
                context,
                4203,
                EclipseQuickActionIntents.createLaunchIntent(
                    context = context,
                    tabRoute = "ai",
                    quickAction = EclipseQuickActionIntents.ACTION_ASK_AI
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            views.setOnClickPendingIntent(R.id.widget_btn_lights, lightsIntent)
            views.setOnClickPendingIntent(R.id.widget_btn_lock, lockIntent)
            views.setOnClickPendingIntent(R.id.widget_btn_ai, aiIntent)
            return views
        }
    }
}
