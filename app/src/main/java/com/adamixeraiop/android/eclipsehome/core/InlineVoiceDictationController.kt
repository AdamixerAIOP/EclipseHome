package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Unified Compose controller for tap-to-dictate microphone buttons (AI Chat & Home Assist).
 *
 * Flow:
 * 1. Tapping while active stops listening immediately.
 * 2. Missing `RECORD_AUDIO` requests permission; permanent denial shows Settings recovery pill.
 * 3. Tries ordered safe external/on-device [SpeechRecognizer] candidates (never self-binds).
 * 4. On provider error or unavailability, rotates to backup candidates, then automatically
 *    falls back to Android's system voice input dialog (`ACTION_RECOGNIZE_SPEECH`).
 * 5. Never silently fails: always updates [state] with live text, status, or recovery actions.
 */
class InlineVoiceDictationController internal constructor(
    private val context: Context,
    private val launchPermission: () -> Unit,
    private val launchSystemDialog: (Intent) -> Unit,
    private val onTranscriptReady: (String) -> Unit,
    private val onPartialText: (String) -> Unit
) {
    var state by mutableStateOf<VoiceCaptureState>(VoiceCaptureState.Idle)
        internal set

    val isActive: Boolean
        get() = state is VoiceCaptureState.Starting || state is VoiceCaptureState.Listening

    private var activeRecognizer: SpeechRecognizer? = null
    private var activeCandidate: RecognizerCandidate? = null
    private val attemptedKeys = mutableSetOf<String>()
    private var hadAnySpeechOrPartial = false
    private var activePrompt: String = "Speak now"
    private var autoFallbackAttempted = false

    fun toggleOrStart(prompt: String = "Speak now") {
        if (isActive) {
            stop()
            return
        }
        activePrompt = prompt
        attemptedKeys.clear()
        autoFallbackAttempted = false
        SafeSpeechRecognizerFactory.resetFailedCandidates()

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            launchPermission()
            return
        }
        startInlineListening()
    }

    fun requestPermissionAgain() {
        launchPermission()
    }

    fun onPermissionResult(granted: Boolean) {
        if (granted) {
            attemptedKeys.clear()
            autoFallbackAttempted = false
            startInlineListening()
        } else {
            val activity = SafeSpeechRecognizerFactory.findActivity(context)
            val permanent = SafeSpeechRecognizerFactory.isPermanentlyDenied(
                activity,
                Manifest.permission.RECORD_AUDIO
            )
            state = VoiceCaptureState.PermissionDenied(
                permanentlyDenied = permanent,
                message = if (permanent) {
                    "Microphone access is blocked. Enable it in Settings to use voice input."
                } else {
                    "Microphone permission is needed for voice input."
                }
            )
        }
    }

    fun openSystemSpeechDialog(prompt: String = activePrompt): Boolean {
        stopRecognizerOnly()
        if (!SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)) {
            state = VoiceCaptureState.Error(
                message = "No voice input service is available on this device.",
                canOpenSystemDialog = false
            )
            return false
        }
        return runCatching {
            val intent = SafeSpeechRecognizerFactory.buildRecognizeSpeechIntent(
                prompt = prompt,
                preferPartialResults = false,
                callingPackage = context.packageName
            )
            state = VoiceCaptureState.Starting
            launchSystemDialog(intent)
            true
        }.getOrElse {
            state = VoiceCaptureState.Error(
                message = "Couldn't open the system voice prompt.",
                canOpenSystemDialog = false
            )
            false
        }
    }

    fun onSystemDialogResult(resultCode: Int, data: Intent?) {
        if (resultCode == Activity.RESULT_OK) {
            val text = SafeSpeechRecognizerFactory.extractBestTranscriptFromIntent(data)
            if (!text.isNullOrBlank()) {
                state = VoiceCaptureState.Idle
                onTranscriptReady(text)
                return
            }
        }
        // User canceled or said nothing — return cleanly to Idle.
        state = VoiceCaptureState.Idle
    }

    fun openAppSettings() {
        SafeSpeechRecognizerFactory.openAppSettings(context)
    }

    fun stop() {
        stopRecognizerOnly()
        state = VoiceCaptureState.Idle
    }

    fun dismiss() {
        if (!isActive) {
            state = VoiceCaptureState.Idle
        }
    }

    fun dispose() {
        stopRecognizerOnly()
    }

    private fun startInlineListening() {
        stopRecognizerOnly()
        hadAnySpeechOrPartial = false

        val created = SafeSpeechRecognizerFactory.createWithCandidate(
            context = context,
            excludeKeys = attemptedKeys
        )
        if (created == null) {
            fallbackToDialogOrError("Live speech recognition isn't available on this device.")
            return
        }

        attemptedKeys += created.candidate.key
        activeCandidate = created.candidate
        activeRecognizer = created.recognizer
        state = VoiceCaptureState.Starting

        val intent = SafeSpeechRecognizerFactory.buildRecognizeSpeechIntent(
            prompt = activePrompt,
            preferPartialResults = true,
            callingPackage = context.packageName
        )

        created.recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                state = VoiceCaptureState.Listening("")
            }

            override fun onBeginningOfSpeech() {
                hadAnySpeechOrPartial = true
                if (state !is VoiceCaptureState.Listening) {
                    state = VoiceCaptureState.Listening("")
                }
            }

            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                // Keep state active briefly until onResults / onError arrives.
            }

            override fun onError(error: Int) {
                val failedCand = activeCandidate
                stopRecognizerOnly()

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    val activity = SafeSpeechRecognizerFactory.findActivity(context)
                    val permanent = SafeSpeechRecognizerFactory.isPermanentlyDenied(
                        activity,
                        Manifest.permission.RECORD_AUDIO
                    )
                    state = VoiceCaptureState.PermissionDenied(
                        permanentlyDenied = permanent,
                        message = "Microphone permission is required for voice input."
                    )
                    return
                }

                if (SafeSpeechRecognizerFactory.isProviderFailureError(error)) {
                    SafeSpeechRecognizerFactory.markCandidateFailed(failedCand)
                    val nextAvailable = SafeSpeechRecognizerFactory.buildCandidates(
                        context,
                        excludeKeys = attemptedKeys,
                        skipSessionFailures = true
                    ).isNotEmpty()
                    if (nextAvailable) {
                        startInlineListening()
                        return
                    }
                    if (!hadAnySpeechOrPartial) {
                        fallbackToDialogOrError(SafeSpeechRecognizerFactory.describeError(error))
                        return
                    }
                }

                state = VoiceCaptureState.Error(
                    message = SafeSpeechRecognizerFactory.describeError(error),
                    canOpenSystemDialog = SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)
                )
            }

            override fun onResults(results: Bundle?) {
                stopRecognizerOnly()
                val transcript = SafeSpeechRecognizerFactory.extractBestTranscript(results)
                if (!transcript.isNullOrBlank()) {
                    state = VoiceCaptureState.Idle
                    onTranscriptReady(transcript)
                } else {
                    state = VoiceCaptureState.Error(
                        message = "Didn't catch that. Tap mic and try again.",
                        canOpenSystemDialog = SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = SafeSpeechRecognizerFactory.extractBestTranscript(partialResults)
                if (!partial.isNullOrBlank()) {
                    hadAnySpeechOrPartial = true
                    state = VoiceCaptureState.Listening(partial)
                    onPartialText(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        runCatching {
            created.recognizer.startListening(intent)
        }.onFailure {
            SafeSpeechRecognizerFactory.markCandidateFailed(created.candidate)
            stopRecognizerOnly()
            val hasMore = SafeSpeechRecognizerFactory.buildCandidates(
                context,
                excludeKeys = attemptedKeys,
                skipSessionFailures = true
            ).isNotEmpty()
            if (hasMore) {
                startInlineListening()
            } else {
                fallbackToDialogOrError("Couldn't start live microphone listening.")
            }
        }
    }

    private fun fallbackToDialogOrError(reason: String) {
        val canDialog = SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)
        if (canDialog && !autoFallbackAttempted) {
            autoFallbackAttempted = true
            openSystemSpeechDialog(activePrompt)
        } else {
            state = VoiceCaptureState.Error(
                message = reason,
                canOpenSystemDialog = canDialog
            )
        }
    }

    private fun stopRecognizerOnly() {
        val sr = activeRecognizer
        activeRecognizer = null
        activeCandidate = null
        if (sr != null) {
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
        }
    }
}

@Composable
fun rememberInlineVoiceDictationController(
    onTranscriptReady: (String) -> Unit,
    onPartialText: (String) -> Unit = {}
): InlineVoiceDictationController {
    val context = LocalContext.current
    val currentOnTranscript by rememberUpdatedState(onTranscriptReady)
    val currentOnPartial by rememberUpdatedState(onPartialText)

    var controllerRef by remember(context) { mutableStateOf<InlineVoiceDictationController?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        controllerRef?.onPermissionResult(granted)
    }

    val systemDialogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        controllerRef?.onSystemDialogResult(result.resultCode, result.data)
    }

    val controller = remember(context) {
        InlineVoiceDictationController(
            context = context,
            launchPermission = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            launchSystemDialog = { intent -> systemDialogLauncher.launch(intent) },
            onTranscriptReady = { currentOnTranscript(it) },
            onPartialText = { currentOnPartial(it) }
        ).also { controllerRef = it }
    }

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    return controller
}
