package com.adamixeraiop.android.eclipsehome.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.adamixeraiop.android.eclipsehome.MainActivity

/**
 * Shared intent extras and lightweight local status flags for Quick Settings Tiles
 * and the Home Screen Widget (enabled on 1.1.2-Beta builds only).
 */
object EclipseQuickActionIntents {
    const val EXTRA_OPEN_TAB = "com.adamixeraiop.android.eclipsehome.EXTRA_OPEN_TAB"
    const val EXTRA_LAUNCH_PROMPT = "com.adamixeraiop.android.eclipsehome.EXTRA_LAUNCH_PROMPT"
    const val EXTRA_QUICK_ACTION = "com.adamixeraiop.android.eclipsehome.EXTRA_QUICK_ACTION"

    const val ACTION_TOGGLE_LIGHTS = "toggle_lights"
    const val ACTION_LOCK_DOORS = "lock_doors"
    const val ACTION_ASK_AI = "ask_ai"

    const val PREFS_QUICK_STATE = "eclipse_quick_widget_state"
    const val KEY_LAST_LIGHTS_ON = "last_lights_on"
    const val KEY_LAST_DOORS_LOCKED = "last_doors_locked"

    fun createLaunchIntent(
        context: Context,
        tabRoute: String? = null,
        quickAction: String? = null,
        launchPrompt: String? = null
    ): Intent = Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (!tabRoute.isNullOrBlank()) putExtra(EXTRA_OPEN_TAB, tabRoute)
        if (!quickAction.isNullOrBlank()) putExtra(EXTRA_QUICK_ACTION, quickAction)
        if (!launchPrompt.isNullOrBlank()) putExtra(EXTRA_LAUNCH_PROMPT, launchPrompt)
    }

    fun updateCachedHomeStatus(
        context: Context,
        anyLightsOn: Boolean,
        allDoorsLocked: Boolean
    ) {
        if (!BuildConfig.IS_BETA_BUILD) return
        context.applicationContext
            .getSharedPreferences(PREFS_QUICK_STATE, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_LAST_LIGHTS_ON, anyLightsOn)
            .putBoolean(KEY_LAST_DOORS_LOCKED, allDoorsLocked)
            .apply()
        EclipseHomeWidgetProvider.refreshAll(context)
    }

    fun readLightsOn(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_QUICK_STATE, Context.MODE_PRIVATE)
            .getBoolean(KEY_LAST_LIGHTS_ON, false)

    fun readDoorsLocked(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_QUICK_STATE, Context.MODE_PRIVATE)
            .getBoolean(KEY_LAST_DOORS_LOCKED, false)
}

private fun TileService.openMainWithAction(
    tabRoute: String? = null,
    quickAction: String? = null,
    launchPrompt: String? = null,
    requestCode: Int
) {
    val intent = EclipseQuickActionIntents.createLaunchIntent(
        context = this,
        tabRoute = tabRoute,
        quickAction = quickAction,
        launchPrompt = launchPrompt
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val pending = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        startActivityAndCollapse(pending)
    } else {
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}

/**
 * Quick Settings tile for toggling linked household lights.
 */
class EclipseLightsTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!BuildConfig.IS_BETA_BUILD) return
        refreshTile()
        openMainWithAction(
            tabRoute = "home",
            quickAction = EclipseQuickActionIntents.ACTION_TOGGLE_LIGHTS,
            requestCode = 4101
        )
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val lightsOn = EclipseQuickActionIntents.readLightsOn(this)
        tile.label = if (lightsOn) "Lights On" else "Eclipse Lights"
        tile.state = if (!BuildConfig.IS_BETA_BUILD) {
            Tile.STATE_UNAVAILABLE
        } else if (lightsOn) {
            Tile.STATE_ACTIVE
        } else {
            Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }
}

/**
 * Quick Settings tile for locking household doors (routes through safety confirmation when enabled).
 */
class EclipseLockTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!BuildConfig.IS_BETA_BUILD) return
        refreshTile()
        openMainWithAction(
            tabRoute = "ai",
            quickAction = EclipseQuickActionIntents.ACTION_LOCK_DOORS,
            launchPrompt = "Lock all doors",
            requestCode = 4102
        )
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val locked = EclipseQuickActionIntents.readDoorsLocked(this)
        tile.label = if (locked) "Doors Locked" else "Lock Doors"
        tile.state = if (!BuildConfig.IS_BETA_BUILD) {
            Tile.STATE_UNAVAILABLE
        } else if (locked) {
            Tile.STATE_ACTIVE
        } else {
            Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }
}

/**
 * Quick Settings tile that opens Eclipse AI directly.
 */
class EclipseAskAiTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.label = "Eclipse AI"
        tile.state = if (BuildConfig.IS_BETA_BUILD) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!BuildConfig.IS_BETA_BUILD) return
        openMainWithAction(
            tabRoute = "ai",
            quickAction = EclipseQuickActionIntents.ACTION_ASK_AI,
            requestCode = 4103
        )
    }
}
