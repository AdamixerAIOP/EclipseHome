package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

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

enum class AppCheckVerificationState {
    UNKNOWN,
    CHECKING,
    VERIFIED,
    FAILED
}

data class AppCheckStatus(
    val mode: AppCheckProviderMode,
    val summary: String,
    val siteKeyPresent: Boolean,
    val siteKeySource: String = "None",
    val debugTokenInjected: Boolean,
    val verificationState: AppCheckVerificationState = AppCheckVerificationState.UNKNOWN,
    val lastError: String? = null,
    val lastCheckedAtMs: Long = 0L
)

private val _appCheckStatusFlow = MutableStateFlow(
    AppCheckStatus(
        mode = AppCheckProviderMode.UNINITIALIZED,
        summary = "App Check initializing…",
        siteKeyPresent = false,
        siteKeySource = "None",
        debugTokenInjected = false,
        verificationState = AppCheckVerificationState.UNKNOWN
    )
)
val appCheckStatusFlow: StateFlow<AppCheckStatus> = _appCheckStatusFlow.asStateFlow()

private val verifyMutex = Mutex()

@Volatile
private var activeMode: AppCheckProviderMode = AppCheckProviderMode.UNINITIALIZED

@Volatile
private var activeSiteKeySource: String = "None"

@Volatile
private var appCheckFactoryInstalled = false

internal fun isPlaceholderSiteKey(value: String?): Boolean {
    val trimmed = value?.trim().orEmpty()
    if (trimmed.isBlank()) return true
    val upper = trimmed.uppercase()
    return upper.startsWith("YOUR_") ||
        upper == "PLACEHOLDER" ||
        upper == "REPLACE_ME" ||
        upper == "CHANGE_ME" ||
        trimmed.equals("null", ignoreCase = true)
}

internal fun resolveConfiguredSiteKey(
    buildConfigOverride: String?,
    xmlFallback: String?
): Pair<String, String> {
    val overrideKey = buildConfigOverride?.trim().orEmpty()
    if (!isPlaceholderSiteKey(overrideKey)) {
        return overrideKey to "BuildConfig Override"
    }
    val xmlKey = xmlFallback?.trim().orEmpty()
    if (!isPlaceholderSiteKey(xmlKey)) {
        return xmlKey to "firebase_applet_config.xml"
    }
    return "" to "None"
}

internal fun hasPersistedInjectedDebugToken(
    hasInjectedFlag: Boolean,
    savedSecret: String?
): Boolean = hasInjectedFlag && !savedSecret.isNullOrBlank()

private fun readBuildConfigRecaptchaOverride(): String? {
    return try {
        val field = BuildConfig::class.java.getDeclaredField("RECAPTCHA_SITE_KEY")
        field.isAccessible = true
        field.get(null) as? String
    } catch (_: Throwable) {
        null
    }
}

fun isAppCheckTokenErrorMessage(message: String): Boolean {
    val lower = message.lowercase()
    if ("billing" in lower || "blaze" in lower || "quota" in lower || "429" in lower) {
        return false
    }
    return "app check" in lower ||
        "appcheck" in lower ||
        "firebase token" in lower ||
        "attestation" in lower ||
        "recaptcha" in lower ||
        "invalid token" in lower ||
        "token is invalid" in lower ||
        "unauthenticated" in lower ||
        ("403" in lower && ("token" in lower || "forbidden" in lower || "firebase" in lower || "permission" in lower || "ai" in lower))
}

fun isAppCheckTokenError(throwable: Throwable?): Boolean {
    if (throwable == null) return false
    return generateSequence(throwable) { it.cause }
        .take(6)
        .any { err -> isAppCheckTokenErrorMessage("${err::class.java.simpleName}: ${err.message.orEmpty()}") }
}

fun classifyAppCheckError(detail: String): String {
    val lower = detail.lowercase()
    return when {
        "site key" in lower || "sitekey" in lower || "invalid_key" in lower || "invalid key" in lower ->
            "Invalid or mismatched reCAPTCHA Enterprise site key."
        "package" in lower || "sha-1" in lower || "sha1" in lower || "certificate" in lower || "signature" in lower || "fingerprint" in lower ->
            "APK package name or signing SHA-1 does not match the registered Firebase / reCAPTCHA Enterprise Android key."
        "recaptcha" in lower && ("api" in lower || "disabled" in lower || "not enabled" in lower) ->
            "reCAPTCHA Enterprise API is not enabled or configured for this Google Cloud project."
        "network" in lower || "unable to resolve host" in lower || "timeout" in lower || "connection" in lower ->
            "Could not reach Firebase App Check servers. Check your internet connection and retry."
        "too many attempts" in lower || "quota" in lower || "rate limit" in lower ->
            "App Check token requests are temporarily rate-limited. Wait a moment and retry."
        "403" in lower || "attestation" in lower || "invalid" in lower || "token" in lower || "app check" in lower || "appcheck" in lower ->
            "Firebase App Check rejected this APK's token (HTTP 403 / invalid token)."
        else ->
            detail.trim().ifBlank { "App Check token check failed." }
    }
}

fun formatAppCheckErrorGuidance(detail: String): String {
    val cause = classifyAppCheckError(detail)
    val cleanDetail = detail.trim().take(240)
    return buildString {
        append(cause)
        append(" Make sure your reCAPTCHA Enterprise Android key is registered for com.adamixeraiop.android.eclipsehome with this APK's signing SHA-1, then tap Refresh Token & Retry or open Settings > App Check Diagnostics.")
        if (cleanDetail.isNotBlank()) {
            append("\nDetail: ")
            append(cleanDetail)
        }
    }
}

private fun buildStatusSummary(
    mode: AppCheckProviderMode,
    verificationState: AppCheckVerificationState
): String {
    val providerLabel = when (mode) {
        AppCheckProviderMode.RECAPTCHA_ENTERPRISE -> "reCAPTCHA Enterprise"
        AppCheckProviderMode.DEBUG_TOKEN_INJECTED -> "Debug Token"
        AppCheckProviderMode.DEBUG_FALLBACK -> "Debug Fallback"
        AppCheckProviderMode.UNINITIALIZED -> "App Check"
    }
    return when (mode) {
        AppCheckProviderMode.UNINITIALIZED -> "App Check initializing…"
        else -> when (verificationState) {
            AppCheckVerificationState.UNKNOWN -> "$providerLabel configured (token not verified yet)"
            AppCheckVerificationState.CHECKING -> "$providerLabel verifying token…"
            AppCheckVerificationState.VERIFIED -> "$providerLabel active (token verified)"
            AppCheckVerificationState.FAILED -> "$providerLabel token check failed"
        }
    }
}

private fun publishStatus(
    mode: AppCheckProviderMode = activeMode,
    siteKeySource: String = activeSiteKeySource,
    verificationState: AppCheckVerificationState = _appCheckStatusFlow.value.verificationState,
    lastError: String? = _appCheckStatusFlow.value.lastError,
    lastCheckedAtMs: Long = _appCheckStatusFlow.value.lastCheckedAtMs
) {
    _appCheckStatusFlow.value = AppCheckStatus(
        mode = mode,
        summary = buildStatusSummary(mode, verificationState),
        siteKeyPresent = mode == AppCheckProviderMode.RECAPTCHA_ENTERPRISE,
        siteKeySource = siteKeySource,
        debugTokenInjected = mode == AppCheckProviderMode.DEBUG_TOKEN_INJECTED,
        verificationState = verificationState,
        lastError = lastError,
        lastCheckedAtMs = lastCheckedAtMs
    )
}

fun getAppCheckStatus(): AppCheckStatus = _appCheckStatusFlow.value

fun getAppCheckBuildTypeLabel(): String {
    return if (BuildConfig.IS_BETA_BUILD) {
        "Beta (${BuildConfig.VERSION_NAME})"
    } else {
        "${BuildConfig.BUILD_TYPE.replaceFirstChar { it.uppercase() }} (${BuildConfig.VERSION_NAME})"
    }
}

fun getInstalledAppSigningSha1(context: Context): String {
    return try {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
            val signingInfo = pkgInfo.signingInfo ?: return "Unavailable"
            val sig = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo.signingCertificateHistory.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            val pkgInfo = pm.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES
            )
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: return "Unavailable"

        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> "%02X".format(byte) }
    } catch (e: Exception) {
        Log.w(TAG, "Unable to read installed APK SHA-1 fingerprint", e)
        "Unavailable"
    }
}

suspend fun verifyAppCheckToken(forceRefresh: Boolean = false): Result<String> = verifyMutex.withLock {
    if (!appCheckFactoryInstalled) {
        val msg = "App Check provider is not initialized for this build."
        publishStatus(
            verificationState = AppCheckVerificationState.FAILED,
            lastError = msg,
            lastCheckedAtMs = System.currentTimeMillis()
        )
        return@withLock Result.failure(IllegalStateException(msg))
    }

    publishStatus(verificationState = AppCheckVerificationState.CHECKING)
    return@withLock try {
        val result = FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh).await()
        val token = result.token
        if (token.isBlank()) {
            val msg = "Firebase App Check returned an empty token."
            publishStatus(
                verificationState = AppCheckVerificationState.FAILED,
                lastError = msg,
                lastCheckedAtMs = System.currentTimeMillis()
            )
            Result.failure(IllegalStateException(msg))
        } else {
            publishStatus(
                verificationState = AppCheckVerificationState.VERIFIED,
                lastError = null,
                lastCheckedAtMs = System.currentTimeMillis()
            )
            Log.d(TAG, "App Check token verified (forceRefresh=$forceRefresh, mode=$activeMode).")
            Result.success(token)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val rawMsg = e.message?.trim().orEmpty().ifBlank { e::class.java.simpleName }
        val friendly = classifyAppCheckError(rawMsg)
        Log.w(TAG, "App Check token verification failed (forceRefresh=$forceRefresh, mode=$activeMode): $rawMsg", e)
        publishStatus(
            verificationState = AppCheckVerificationState.FAILED,
            lastError = "$friendly ($rawMsg)",
            lastCheckedAtMs = System.currentTimeMillis()
        )
        Result.failure(e)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appCtx = context.applicationContext
    try {
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }

        val metaPrefs = appCtx.getSharedPreferences(INTERNAL_PREFS, Context.MODE_PRIVATE)
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = appCtx.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE
        )

        if (!debugToken.isNullOrEmpty()) {
            // Explicit debug token passed via launch intent (AI Studio emulator or test runner)
            debugPrefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            metaPrefs.edit().putBoolean(KEY_INJECTED_DEBUG_TOKEN, true).commit()
            Log.d(TAG, "App Check debug secret committed synchronously from launch Intent.")

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.DEBUG_TOKEN_INJECTED
            activeSiteKeySource = "Injected Debug Token"
            publishStatus(
                mode = activeMode,
                siteKeySource = activeSiteKeySource,
                verificationState = AppCheckVerificationState.UNKNOWN,
                lastError = null
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed via injected token.")
            return
        }

        // If factory is already installed and no new debug token was passed, keep existing factory
        if (appCheckFactoryInstalled) {
            return
        }

        // Preserve a previously injected emulator/test debug token across cold restarts without intent extras
        val savedDebugSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)?.trim()
        if (hasPersistedInjectedDebugToken(
                hasInjectedFlag = metaPrefs.getBoolean(KEY_INJECTED_DEBUG_TOKEN, false),
                savedSecret = savedDebugSecret
            )
        ) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.DEBUG_TOKEN_INJECTED
            activeSiteKeySource = "Injected Debug Token (Persisted)"
            publishStatus(
                mode = activeMode,
                siteKeySource = activeSiteKeySource,
                verificationState = AppCheckVerificationState.UNKNOWN,
                lastError = null
            )
            Log.d(TAG, "DebugAppCheckProviderFactory restored from persisted injected token.")
            return
        }

        val resId = appCtx.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            appCtx.packageName
        )
        val xmlSiteKey = if (resId != 0) appCtx.getString(resId) else ""
        val (siteKey, siteKeySource) = resolveConfiguredSiteKey(
            buildConfigOverride = readBuildConfigRecaptchaOverride(),
            xmlFallback = xmlSiteKey
        )

        if (siteKey.isNotBlank()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.RECAPTCHA_ENTERPRISE
            activeSiteKeySource = siteKeySource
            publishStatus(
                mode = activeMode,
                siteKeySource = activeSiteKeySource,
                verificationState = AppCheckVerificationState.UNKNOWN,
                lastError = null
            )
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed (source=$siteKeySource).")
        } else if (BuildConfig.DEBUG) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheckFactoryInstalled = true
            activeMode = AppCheckProviderMode.DEBUG_FALLBACK
            activeSiteKeySource = "None"
            publishStatus(
                mode = activeMode,
                siteKeySource = activeSiteKeySource,
                verificationState = AppCheckVerificationState.UNKNOWN,
                lastError = "No reCAPTCHA Enterprise site key configured; using debug fallback."
            )
            Log.w(TAG, "DebugAppCheckProviderFactory installed as fallback (recaptcha_site_key not found).")
        } else {
            activeMode = AppCheckProviderMode.UNINITIALIZED
            activeSiteKeySource = "None"
            publishStatus(
                mode = activeMode,
                siteKeySource = activeSiteKeySource,
                verificationState = AppCheckVerificationState.FAILED,
                lastError = "Missing reCAPTCHA Enterprise site key in release/beta build."
            )
            Log.e(TAG, "App Check: recaptcha_site_key is missing or blank in release/beta build.")
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        publishStatus(
            verificationState = AppCheckVerificationState.FAILED,
            lastError = e.message?.trim().orEmpty().ifBlank { e::class.java.simpleName }
        )
    }
}

