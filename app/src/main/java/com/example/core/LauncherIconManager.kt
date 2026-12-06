package com.example.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.LauncherLogoPreset
import java.io.ByteArrayOutputStream

/**
 * Manages switching between bundled adaptive launcher icon presets while keeping
 * `.MainActivity` always enabled so launching the app never breaks.
 * Also encodes/decodes compact in-app custom badge logos (imported or created by Uranium).
 */
object LauncherIconManager {

    private val aliasPresets = listOf(
        LauncherLogoPreset.MIDNIGHT_STAR,
        LauncherLogoPreset.AURORA_GLASS,
        LauncherLogoPreset.EMERALD_PULSE,
        LauncherLogoPreset.URANIUM_PRISM
    )

    fun applyLauncherPreset(context: Context, preset: LauncherLogoPreset) {
        val pm = context.packageManager
        val pkg = context.packageName

        // Critical: NEVER disable MainActivity so the core entry point remains launchable.
        pm.setComponentEnabledSetting(
            ComponentName(pkg, LauncherLogoPreset.DEFAULT_ECLIPSE.aliasClassName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        aliasPresets.forEach { entry ->
            val state = if (entry == preset) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(pkg, entry.aliasClassName),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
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

    fun decodeBase64Badge(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
