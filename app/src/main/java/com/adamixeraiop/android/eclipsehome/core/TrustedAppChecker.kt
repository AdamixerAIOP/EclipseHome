package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.adamixeraiop.android.eclipsehome.data.model.TrustedEcosystem
import com.adamixeraiop.android.eclipsehome.data.model.VideoEditorApp
import java.util.concurrent.ConcurrentHashMap

object TrustedAppChecker {

    private const val CACHE_TTL_MS = 15_000L
    private val installedCache = ConcurrentHashMap<String, Pair<Boolean, Long>>()

    fun invalidateCache() {
        installedCache.clear()
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val cached = installedCache[packageName]
        if (cached != null && (now - cached.second) < CACHE_TTL_MS) {
            return cached.first
        }
        val installed = runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
        installedCache[packageName] = installed to now
        return installed
    }

    private fun openPackageApp(context: Context, packageName: String): Boolean {
        if (!isPackageInstalled(context, packageName)) return false
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launch)
            true
        }.getOrDefault(false)
    }

    private fun openPackagePlayStore(context: Context, packageName: String) {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$packageName")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val startedMarket = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)
        if (!startedMarket) {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(webIntent) }
        }
    }

    fun isInstalled(context: Context, ecosystem: TrustedEcosystem): Boolean =
        isPackageInstalled(context, ecosystem.packageName)

    fun openInstalledApp(context: Context, ecosystem: TrustedEcosystem): Boolean =
        openPackageApp(context, ecosystem.packageName)

    fun openPlayStoreInstall(context: Context, ecosystem: TrustedEcosystem) =
        openPackagePlayStore(context, ecosystem.packageName)

    fun isVideoEditorInstalled(context: Context, editor: VideoEditorApp): Boolean =
        isPackageInstalled(context, editor.packageName)

    fun openVideoEditor(context: Context, editor: VideoEditorApp): Boolean {
        if (openPackageApp(context, editor.packageName)) return true
        openPackagePlayStore(context, editor.packageName)
        return false
    }
}
