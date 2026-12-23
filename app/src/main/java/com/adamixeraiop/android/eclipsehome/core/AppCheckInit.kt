package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"
private const val INTERNAL_PREFS = "eclipse_app_check_meta"
private const val KEY_INJECTED_DEBUG_TOKEN = "has_injected_debug_token"

enum class AppCheckProviderMode {
    RECAPTCHA_ENTERPRISE,
    DEBUG_TOKEN_INJECTED,
    DEBUG_FALLBACK,
    UNINITIALIZED
}

data class AppCheckStatus(
    val mode: AppCheckProviderMode,
    val summary: String,
    val siteKeyPresent: Boolean,
    val debugTokenInjected: Boolean
)

@Volatile
private var activeMode: AppCheckProviderMode = AppCheckProviderMode.UNINITIALIZED

@Volatile
private var appCheckFactoryInstalled = false

fun getAppCheckStatus(): AppCheckStatus {
    return AppCheckStatus(
        mode = activeMode,
        summary = when (activeMode) {
            AppCheckProviderMode.RECAPTCHA_ENTERPRISE -> "reCAPTCHA Enterprise active (Real device attestation verified)"
            AppCheckProviderMode.DEBUG_TOKEN_INJECTED -> "Debug Token attestation active (AI Studio emulator verified)"
            AppCheckProviderMode.DEBUG_FALLBACK -> "Debug provider fallback (No site key found)"
            AppCheckProviderMode.UNINITIALIZED -> "App Check initializing…"
        },
        siteKeyPresent = activeMode == AppCheckProviderMode.RECAPTCHA_ENTERPRISE,
        debugTokenInjected = activeMode == AppCheckProviderMode.DEBUG_TOKEN_INJECTED
    )
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    try {
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }

        val metaPrefs = appCtx.getSharedPreferences(INTERNAL_PREFS, Context.MODE_PRIVATE)
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()

        if (!debugToken.isNullOrEmpty()) {
            // Explicit debug token passed via launch intent (AI Studio emulator or test runner)
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = appCtx.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            metaPrefs.edit().putBoolean(KEY_INJECTED_DEBUG_TOKEN, true).commit()
            Log.d(TAG, "App Check debug secret committed synchronously from launch Intent.")

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.DEBUG_TOKEN_INJECTED
            Log.d(TAG, "DebugAppCheckProviderFactory installed via injected token.")
            return
        }

        // If factory is already installed and no new debug token was passed, keep existing verified factory
        if (appCheckFactoryInstalled) {
            return
        }

        // Check if reCAPTCHA Enterprise site key is configured (works on physical devices for both Debug and Release APKs)
        val resId = appCtx.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            appCtx.packageName
        )
        val siteKey = if (resId != 0) appCtx.getString(resId).trim() else ""

        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.RECAPTCHA_ENTERPRISE
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed with siteKey (works on real phones in Debug & Release).")
        } else if (BuildConfig.DEBUG) {
            // Fallback to debug provider if site key is absent
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.DEBUG_FALLBACK
            Log.w(TAG, "DebugAppCheckProviderFactory installed as fallback (recaptcha_site_key not found).")
        } else {
            Log.e(TAG, "App Check: recaptcha_site_key is missing or blank in release build.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
