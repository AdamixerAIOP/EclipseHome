package com.example.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Resolves a real system [SpeechRecognizer] implementation without ever binding back to
 * EclipseHome's own [EclipseRecognitionService].
 *
 * When EclipseHome is selected as the phone's Default Digital Assistant (`ROLE_ASSISTANT`),
 * calling `SpeechRecognizer.createSpeechRecognizer(context)` with no component resolves to
 * EclipseHome's own `RecognitionService`, creating an infinite self-binding loop that causes
 * immediate `ERROR_CLIENT` or silence across both Home Assist and AI Live.
 */
object SafeSpeechRecognizerFactory {
    private const val TAG = "SafeSpeechRecognizer"

    private val PREFERRED_PACKAGES = listOf(
        "com.google.android.tts",
        "com.google.android.googlequicksearchbox",
        "com.google.android.as",
        "com.samsung.android.bixby.agent",
        "com.xiaomi.voiceassistant"
    )

    fun resolveExternalRecognitionComponent(context: Context): ComponentName? {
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
            ComponentName(svc.packageName, svc.name)
        }

        if (external.isEmpty()) return null

        for (preferredPkg in PREFERRED_PACKAGES) {
            external.firstOrNull { it.packageName == preferredPkg }?.let { return it }
        }
        return external.first()
    }

    fun isAvailable(context: Context): Boolean {
        if (resolveExternalRecognitionComponent(context) != null) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        ) {
            return true
        }
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun create(context: Context): SpeechRecognizer? {
        val appCtx = context.applicationContext

        val externalComponent = resolveExternalRecognitionComponent(appCtx)
        if (externalComponent != null) {
            val created = runCatching {
                SpeechRecognizer.createSpeechRecognizer(appCtx, externalComponent)
            }.onFailure { err ->
                Log.w(TAG, "Failed binding external recognizer $externalComponent", err)
            }.getOrNull()
            if (created != null) return created
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(appCtx) }.getOrDefault(false)
        ) {
            val onDevice = runCatching {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(appCtx)
            }.onFailure { err ->
                Log.w(TAG, "Failed creating on-device SpeechRecognizer", err)
            }.getOrNull()
            if (onDevice != null) return onDevice
        }

        return runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(appCtx)) {
                SpeechRecognizer.createSpeechRecognizer(appCtx)
            } else {
                null
            }
        }.onFailure { err ->
            Log.w(TAG, "Default SpeechRecognizer unavailable", err)
        }.getOrNull()
    }
}
