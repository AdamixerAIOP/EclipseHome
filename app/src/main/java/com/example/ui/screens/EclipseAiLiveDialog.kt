package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.EclipseLiveCoordinator
import com.example.core.EclipseLiveScreenService
import com.example.ui.components.EclipseLiveFullStage
import com.example.ui.components.captureLiveCameraFrame
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * In-app full-screen Photo 1 AI Live fallback Dialog used when "Display over other apps"
 * has not been granted yet. Once overlay permission is granted, collapsing (`=`) or launching Live
 * transitions seamlessly into the cross-app EclipseLiveOverlayService (Photos 1 & 3).
 */
@Composable
fun EclipseAiLiveDialog(
    userFirstName: String,
    liveMessages: List<AiChatMessage>,
    inputState: AiInputState,
    onAttachFileClick: () -> Unit,
    onSendLiveTurn: (prompt: String, cameraBitmap: Bitmap?, screenBitmap: Bitmap?, speak: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cameraEnabled by EclipseLiveCoordinator.cameraEnabled.collectAsStateWithLifecycle()
    val micListening by EclipseLiveCoordinator.micListening.collectAsStateWithLifecycle()
    val captionsVisible by EclipseLiveCoordinator.captionsVisible.collectAsStateWithLifecycle()
    val speakerMuted by EclipseLiveCoordinator.speakerMuted.collectAsStateWithLifecycle()
    val statusBanner by EclipseLiveCoordinator.statusBanner.collectAsStateWithLifecycle()
    val coordinatorMessages by EclipseLiveCoordinator.liveMessages.collectAsStateWithLifecycle()
    val combinedMessages = remember(liveMessages, coordinatorMessages) {
        (liveMessages + coordinatorMessages).distinctBy { it.id }
    }

    val screenShareActive by EclipseLiveScreenService.isScreenShareActive.collectAsStateWithLifecycle()
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.getDefault()
            }
        }
        instance
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
            speechRecognizer?.destroy()
        }
    }

    fun sendLiveWithStreams(promptText: String) {
        scope.launch {
            val camBmp = if (cameraEnabled) captureLiveCameraFrame(context, imageCapture) else null
            val scrBmp = if (screenShareActive) EclipseLiveScreenService.captureCurrentFrame(context) else null
            onSendLiveTurn(promptText, camBmp, scrBmp) { reply ->
                if (!EclipseLiveCoordinator.speakerMuted.value) {
                    tts.speak(reply.take(400), TextToSpeech.QUEUE_FLUSH, null, "live_tts")
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        EclipseLiveCoordinator.setCameraEnabled(granted)
        if (!granted) EclipseLiveCoordinator.setStatusBanner("Camera permission is required for live video inspection.")
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && speechRecognizer != null) {
            startLiveListening(
                speechRecognizer = speechRecognizer,
                onState = { EclipseLiveCoordinator.setMicListening(it) },
                onStatus = { EclipseLiveCoordinator.setStatusBanner(it) },
                onTranscript = { text -> sendLiveWithStreams(text) },
                onError = { EclipseLiveCoordinator.setStatusBanner(it) }
            )
        } else if (!granted) {
            EclipseLiveCoordinator.setStatusBanner("Microphone permission denied.")
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            EclipseLiveScreenService.start(context, res.resultCode, res.data!!)
            EclipseLiveCoordinator.setStatusBanner("Live screen sharing active.")
        } else {
            EclipseLiveCoordinator.setStatusBanner("Screen share canceled.")
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    Dialog(
        onDismissRequest = {
            if (screenShareActive) EclipseLiveScreenService.stop(context)
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        EclipseLiveFullStage(
            userFirstName = userFirstName,
            liveMessages = combinedMessages,
            inputState = inputState,
            cameraEnabled = cameraEnabled,
            micListening = micListening,
            screenShareActive = screenShareActive,
            captionsVisible = captionsVisible,
            speakerMuted = speakerMuted,
            statusBanner = statusBanner ?: if (!EclipseLiveCoordinator.canDrawOverlays(context)) {
                "Tap = top-left to enable Display Over Other Apps"
            } else null,
            imageCapture = imageCapture,
            onCollapseToOrb = {
                if (EclipseLiveCoordinator.canDrawOverlays(context)) {
                    onDismiss()
                    EclipseLiveCoordinator.collapseToReducedOrb(context)
                } else {
                    EclipseLiveCoordinator.openOverlayPermissionSettings(context)
                    EclipseLiveCoordinator.setStatusBanner("Enable 'Display over other apps' to float the reduced orb over other apps.")
                }
            },
            onToggleCaptions = { EclipseLiveCoordinator.toggleCaptions() },
            onToggleSpeaker = {
                EclipseLiveCoordinator.toggleSpeakerMuted()
                if (EclipseLiveCoordinator.speakerMuted.value) tts.stop()
            },
            onToggleCamera = {
                if (cameraEnabled) {
                    EclipseLiveCoordinator.setCameraEnabled(false)
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) EclipseLiveCoordinator.setCameraEnabled(true)
                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onToggleScreenShare = {
                if (screenShareActive) {
                    EclipseLiveScreenService.stop(context)
                    EclipseLiveCoordinator.setStatusBanner("Screen share stopped.")
                } else {
                    val needsNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    if (needsNotif) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        projectionLauncher.launch(mgr.createScreenCaptureIntent())
                    }
                }
            },
            onToggleMic = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else if (speechRecognizer != null) {
                    if (micListening) {
                        runCatching { speechRecognizer.stopListening() }
                        EclipseLiveCoordinator.setMicListening(false)
                    } else {
                        startLiveListening(
                            speechRecognizer = speechRecognizer,
                            onState = { EclipseLiveCoordinator.setMicListening(it) },
                            onStatus = { EclipseLiveCoordinator.setStatusBanner(it) },
                            onTranscript = { text -> sendLiveWithStreams(text) },
                            onError = { EclipseLiveCoordinator.setStatusBanner(it) }
                        )
                    }
                } else {
                    EclipseLiveCoordinator.setStatusBanner("Speech recognition unavailable on this device.")
                }
            },
            onSendTypedPrompt = { prompt -> sendLiveWithStreams(prompt) },
            onClearSession = {
                EclipseLiveCoordinator.clearLiveSession()
                EclipseLiveCoordinator.setStatusBanner("Live transcript cleared.")
            },
            onOpenInApp = { onDismiss() },
            onClose = {
                tts.stop()
                EclipseLiveCoordinator.setMicListening(false)
                EclipseLiveCoordinator.setCameraEnabled(false)
                if (screenShareActive) EclipseLiveScreenService.stop(context)
                onDismiss()
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun startLiveListening(
    speechRecognizer: SpeechRecognizer,
    onState: (Boolean) -> Unit,
    onStatus: (String) -> Unit,
    onTranscript: (String) -> Unit,
    onError: (String) -> Unit
) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    }
    speechRecognizer.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = onState(true)
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            onStatus("Processing voice…")
        }

        override fun onError(error: Int) {
            onState(false)
            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                onError("Didn't catch that — tap mic to speak.")
            } else {
                onError("Voice capture paused (code $error)")
            }
        }

        override fun onResults(results: Bundle?) {
            onState(false)
            val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!best.isNullOrBlank()) onTranscript(best)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val part = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!part.isNullOrBlank()) onStatus("Heard: $part")
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })
    runCatching { speechRecognizer.startListening(intent) }.onFailure {
        onState(false)
        onError("Unable to start microphone listener.")
    }
}
