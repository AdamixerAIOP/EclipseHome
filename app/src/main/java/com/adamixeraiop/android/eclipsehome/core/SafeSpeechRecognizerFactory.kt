package com.adamixeraiop.android.eclipsehome.core

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.util.Collections
import java.util.Locale

/**
 * Shared UI state for inline voice dictation / live voice feedback pills.
 */
sealed class VoiceCaptureState {
    data object Idle : VoiceCaptureState()
    data object Starting : VoiceCaptureState()
    data class Listening(val partialText: String = "") : VoiceCaptureState()
    data class Error(
        val message: String,
        val canOpenSystemDialog: Boolean = false
    ) : VoiceCaptureState()
    data class PermissionDenied(
        val permanentlyDenied: Boolean,
        val message: String
    ) : VoiceCaptureState()
}

/**
 * Represents a concrete backend candidate for [SpeechRecognizer].
 */
sealed class RecognizerCandidate(val key: String) {
    data class ExternalService(val component: ComponentName) :
        RecognizerCandidate("svc:${component.packageName}/${component.className}")

    data object OnDevice : RecognizerCandidate("on_device")

    data object SystemDefault : RecognizerCandidate("system_default")
}

data class CreatedRecognizer(
    val candidate: RecognizerCandidate,
    val recognizer: SpeechRecognizer
)

/**
 * Resolves real system [SpeechRecognizer] implementations without ever binding back to
 * EclipseHome's own [EclipseRecognitionService], ranks backup providers, rotates away from
 * broken services, and builds Android's `ACTION_RECOGNIZE_SPEECH` system dialog fallback.
 */
object SafeSpeechRecognizerFactory {
    private const val TAG = "SafeSpeechRecognizer"

    private val PREFERRED_PACKAGES = listOf(
        "com.google.android.googlequicksearchbox",
        "com.google.android.tts",
        "com.google.android.as",
        "com.samsung.android.bixby.agent",
        "com.xiaomi.voiceassistant"
    )

    private val sessionFailedKeys: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    /** Clears remembered failed candidates (for example when the user explicitly retries). */
    fun resetFailedCandidates() {
        sessionFailedKeys.clear()
    }

    fun markCandidateFailed(candidate: RecognizerCandidate?) {
        if (candidate != null) {
            sessionFailedKeys.add(candidate.key)
        }
    }

    /**
     * Returns all external [RecognitionService] components ordered by reliability preference,
     * strictly excluding EclipseHome's own package to avoid self-binding recursion.
     */
    fun resolveExternalRecognitionComponents(context: Context): List<ComponentName> {
        val intent = Intent(RecognitionService.SERVICE_INTERFACE)
        val services = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentServices(intent, 0)
            }
        }.getOrDefault(emptyList())

        val external = services.mapNotNull { info ->
            val svc = info.serviceInfo ?: return@mapNotNull null
            if (svc.packageName == context.packageName) return@mapNotNull null
            if (!svc.enabled || !svc.exported) return@mapNotNull null
            ComponentName(svc.packageName, svc.name)
        }.distinct()

        if (external.isEmpty()) return emptyList()

        return external.sortedBy { component ->
            val idx = PREFERRED_PACKAGES.indexOf(component.packageName)
            if (idx >= 0) idx else PREFERRED_PACKAGES.size
        }
    }

    fun resolveExternalRecognitionComponent(context: Context): ComponentName? {
        return resolveExternalRecognitionComponents(context).firstOrNull()
    }

    /**
     * Builds the ordered list of speech recognizer candidates, putting healthy candidates first
     * and skipping any in [excludeKeys].
     */
    fun buildCandidates(
        context: Context,
        excludeKeys: Set<String> = emptySet(),
        skipSessionFailures: Boolean = true
    ): List<RecognizerCandidate> {
        val candidates = mutableListOf<RecognizerCandidate>()
        resolveExternalRecognitionComponents(context).forEach { component ->
            candidates += RecognizerCandidate.ExternalService(component)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        ) {
            candidates += RecognizerCandidate.OnDevice
        }
        if (candidates.isEmpty() && runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            candidates += RecognizerCandidate.SystemDefault
        }
        return candidates.filter { cand ->
            cand.key !in excludeKeys && (!skipSessionFailures || cand.key !in sessionFailedKeys)
        }
    }

    fun isAvailable(context: Context): Boolean {
        if (resolveExternalRecognitionComponents(context).isNotEmpty()) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        ) {
            return true
        }
        return runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    }

    /**
     * Creates the best available [SpeechRecognizer], returning both the instance and its candidate
     * identity so callers can rotate away if it later fails during `onError`.
     */
    fun createWithCandidate(
        context: Context,
        excludeKeys: Set<String> = emptySet()
    ): CreatedRecognizer? {
        val appCtx = context.applicationContext
        val ordered = buildCandidates(appCtx, excludeKeys = excludeKeys, skipSessionFailures = true)
            .ifEmpty { buildCandidates(appCtx, excludeKeys = excludeKeys, skipSessionFailures = false) }

        for (candidate in ordered) {
            val sr = when (candidate) {
                is RecognizerCandidate.ExternalService -> runCatching {
                    SpeechRecognizer.createSpeechRecognizer(appCtx, candidate.component)
                }.onFailure { err ->
                    Log.w(TAG, "Failed binding external recognizer ${candidate.component}", err)
                }.getOrNull()

                RecognizerCandidate.OnDevice -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching {
                        SpeechRecognizer.createOnDeviceSpeechRecognizer(appCtx)
                    }.onFailure { err ->
                        Log.w(TAG, "Failed creating on-device SpeechRecognizer", err)
                    }.getOrNull()
                } else {
                    null
                }

                RecognizerCandidate.SystemDefault -> runCatching {
                    if (SpeechRecognizer.isRecognitionAvailable(appCtx)) {
                        SpeechRecognizer.createSpeechRecognizer(appCtx)
                    } else {
                        null
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Default SpeechRecognizer unavailable", err)
                }.getOrNull()
            }
            if (sr != null) {
                return CreatedRecognizer(candidate, sr)
            }
            markCandidateFailed(candidate)
        }
        return null
    }

    fun create(context: Context): SpeechRecognizer? {
        return createWithCandidate(context)?.recognizer
    }

    /**
     * Builds the intent for both inline [SpeechRecognizer] listening and Android's system
     * voice dialog fallback (`ACTION_RECOGNIZE_SPEECH`).
     */
    fun buildRecognizeSpeechIntent(
        prompt: String = "Speak now",
        preferPartialResults: Boolean = true,
        callingPackage: String? = null,
        continuousSilenceHints: Boolean = false
    ): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, preferPartialResults)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            if (!callingPackage.isNullOrBlank()) {
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, callingPackage)
            }
            if (continuousSilenceHints) {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            }
        }
    }

    fun canLaunchSystemSpeechDialog(context: Context): Boolean {
        val intent = buildRecognizeSpeechIntent()
        return runCatching {
            intent.resolveActivity(context.packageManager) != null
        }.getOrDefault(false)
    }

    fun extractBestTranscript(results: Bundle?): String? {
        return results
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull { !it.isNullOrBlank() }
            ?.trim()
    }

    fun extractBestTranscriptFromIntent(data: Intent?): String? {
        return data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull { !it.isNullOrBlank() }
            ?.trim()
    }

    /**
     * Merges dictated words cleanly into an existing text draft without clobbering typed text.
     */
    fun mergeDictationIntoDraft(existingDraft: String, spokenText: String): String {
        val cleanSpoken = spokenText.trim()
        if (cleanSpoken.isEmpty()) return existingDraft
        val cleanExisting = existingDraft.trimEnd()
        if (cleanExisting.isEmpty()) return cleanSpoken
        return "$cleanExisting $cleanSpoken"
    }

    /**
     * Returns true when an error code indicates the inline recognition service itself failed
     * and rotating to a backup candidate or opening the system voice dialog makes sense.
     */
    fun isProviderFailureError(errorCode: Int): Boolean {
        return errorCode == SpeechRecognizer.ERROR_CLIENT ||
            errorCode == SpeechRecognizer.ERROR_AUDIO ||
            errorCode == SpeechRecognizer.ERROR_SERVER ||
            errorCode == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
            errorCode == ERROR_SERVER_DISCONNECTED ||
            errorCode == ERROR_LANGUAGE_NOT_SUPPORTED ||
            errorCode == ERROR_LANGUAGE_UNAVAILABLE ||
            errorCode == ERROR_CANNOT_CHECK_SUPPORT
    }

    fun isRetryableSilenceError(errorCode: Int): Boolean {
        return errorCode == SpeechRecognizer.ERROR_NO_MATCH ||
            errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
    }

    fun describeError(errorCode: Int): String = when (errorCode) {
        SpeechRecognizer.ERROR_AUDIO -> "Couldn't capture audio from the microphone."
        SpeechRecognizer.ERROR_CLIENT -> "Voice service stopped unexpectedly. Try again or use voice dialog."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error while listening. Check connection and retry."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic and try speaking clearly."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice service is busy. Wait a moment and try again."
        SpeechRecognizer.ERROR_SERVER,
        ERROR_SERVER_DISCONNECTED -> "Voice service disconnected. Switching to voice dialog."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap mic and try again."
        ERROR_LANGUAGE_NOT_SUPPORTED,
        ERROR_LANGUAGE_UNAVAILABLE -> "Your language pack isn't ready for live listening."
        ERROR_TOO_MANY_REQUESTS -> "Too many voice requests. Please pause briefly."
        else -> "Voice input isn't available right now."
    }

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    /**
     * Checks whether a permission denial response should show an "Open Settings" recovery prompt.
     * Note: callers should invoke this right after receiving `granted == false` from the launcher.
     */
    fun isPermanentlyDenied(activity: Activity?, permission: String): Boolean {
        if (activity == null) return false
        return !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { Log.w(TAG, "Unable to open app settings", it) }
    }

    // Android 12–13 SpeechRecognizer error constants defined explicitly so minSdk 24 stays warning-free.
    const val ERROR_TOO_MANY_REQUESTS = 10
    const val ERROR_SERVER_DISCONNECTED = 11
    const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
    const val ERROR_LANGUAGE_UNAVAILABLE = 13
    const val ERROR_CANNOT_CHECK_SUPPORT = 14
}
