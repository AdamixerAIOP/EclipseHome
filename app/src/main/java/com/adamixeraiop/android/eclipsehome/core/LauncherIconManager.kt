package com.adamixeraiop.android.eclipsehome.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset
import java.io.ByteArrayOutputStream

/**
 * Manages switching between mutually exclusive adaptive launcher icon aliases so
 * Android swaps the single app icon in place (like iOS) without cloning the app.
 * `.MainActivity` carries no LAUNCHER intent-filter and stays permanently enabled
 * for deep links, notifications, and internal intents.
 */
object LauncherIconManager {

    private const val MAIN_ACTIVITY_CLASS = "com.adamixeraiop.android.eclipsehome.MainActivity"

    private fun isAliasEffectivelyEnabled(
        pm: PackageManager,
        pkg: String,
        preset: LauncherLogoPreset
    ): Boolean {
        val state = pm.getComponentEnabledSetting(ComponentName(pkg, preset.aliasClassName))
        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> false
            else -> preset.isDefaultManifestEnabled
        }
    }

    fun countEnabledLauncherAliases(context: Context): Int {
        val pm = context.packageManager
        val pkg = context.packageName
        return LauncherLogoPreset.entries.count { isAliasEffectivelyEnabled(pm, pkg, it) }
    }

    fun resolveActiveLauncherPreset(context: Context): LauncherLogoPreset {
        val pm = context.packageManager
        val pkg = context.packageName
        val enabled = LauncherLogoPreset.entries.filter { isAliasEffectivelyEnabled(pm, pkg, it) }
        return enabled.firstOrNull { !it.isDefaultManifestEnabled }
            ?: enabled.firstOrNull()
            ?: LauncherLogoPreset.DEFAULT_ECLIPSE
    }

    /**
     * Enables strictly the requested launcher alias FIRST, then disables all other
     * launcher aliases so there is always exactly one app icon on the home screen.
     */
    fun applyLauncherPreset(context: Context, preset: LauncherLogoPreset): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName

        // No-op if this preset is already the sole active launcher alias
        val enabledList = LauncherLogoPreset.entries.filter { isAliasEffectivelyEnabled(pm, pkg, it) }
        if (enabledList.size == 1 && enabledList.first() == preset) {
            return false
        }

        // Keep core MainActivity always enabled for deep links and internal intents
        val mainState = pm.getComponentEnabledSetting(ComponentName(pkg, MAIN_ACTIVITY_CLASS))
        if (mainState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
            pm.setComponentEnabledSetting(
                ComponentName(pkg, MAIN_ACTIVITY_CLASS),
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                PackageManager.DONT_KILL_APP
            )
        }

        // Step 1: Enable target alias FIRST so Android never sees 0 launchable aliases
        pm.setComponentEnabledSetting(
            ComponentName(pkg, preset.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        // Step 2: Disable every other launcher alias to prevent cloned icons
        LauncherLogoPreset.entries.forEach { entry ->
            if (entry != preset && isAliasEffectivelyEnabled(pm, pkg, entry)) {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, entry.aliasClassName),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        return true
    }

    /**
     * Self-heals upgrades from older builds where multiple launcher entries could be
     * enabled simultaneously, ensuring strictly one icon exists on startup.
     */
    fun reconcileSingleActiveAlias(
        context: Context,
        preferredPreset: LauncherLogoPreset
    ): LauncherLogoPreset {
        val enabledCount = countEnabledLauncherAliases(context)
        if (enabledCount != 1) {
            applyLauncherPreset(context, preferredPreset)
            return preferredPreset
        }
        return resolveActiveLauncherPreset(context)
    }

    fun encodeBadgeBitmapToBase64(bitmap: Bitmap): String {
        val scaled = Bitmap.createScaledBitmap(bitmap, 128, 128, true)
        val out = ByteArrayOutputStream()
        // Keep well below the 24KB Firestore rule cap on customBadgeBase64
        scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        var bytes = out.toByteArray()
        if (bytes.size > 16_000) {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
            bytes = out.toByteArray()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    @Volatile
    private var cachedBadgeKey: String = ""

    @Volatile
    private var cachedBadgeBitmap: Bitmap? = null

    fun decodeBase64Badge(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        if (base64 == cachedBadgeKey) {
            cachedBadgeBitmap?.takeIf { !it.isRecycled }?.let { return it }
        }
        val decoded = try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
        if (decoded != null) {
            cachedBadgeKey = base64
            cachedBadgeBitmap = decoded
        }
        return decoded
    }
}
