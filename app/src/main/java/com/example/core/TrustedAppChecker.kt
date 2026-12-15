package com.example.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.model.TrustedEcosystem
import com.example.data.model.VideoEditorApp

object TrustedAppChecker {

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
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
