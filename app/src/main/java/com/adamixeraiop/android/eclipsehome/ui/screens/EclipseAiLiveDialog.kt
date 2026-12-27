package com.adamixeraiop.android.eclipsehome.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageCapture
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveScreenService
import com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveBottomDock
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveCaptionsPill
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveFloatingCameraPreview
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLivePlusMenuPopover
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveTopRightCluster
import com.adamixeraiop.android.eclipsehome.ui.components.EclipseLiveTypePromptBar
import com.adamixeraiop.android.eclipsehome.ui.components.captureLiveCameraFrame
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiChatMessage
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiInputState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max

/**
 * In-app translucent floating AI Live fallback Dialog used when "Display over other apps"
 * has not been granted yet. Mirrors the exact floating top-right + bottom-dock design of the
 * cross-app overlay and offers one-tap upgrade to cross-app floating mode.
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
    val livePaused by EclipseLiveCoordinator.livePaused.collectAsStateWithLifecycle()
    val micMuted by EclipseLiveCoordinator.micMuted.collectAsStateWithLifecycle()
    val aiSpeaking by EclipseLiveCoordinator.aiSpeaking.collectAsStateWithLifecycle()
    val captionsVisible by EclipseLiveCoordinator.captionsVisible.collectAsStateWithLifecycle()
    val speakerMuted by EclipseLiveCoordinator.speakerMuted.collectAsStateWithLifecycle()
    val plusMenuExpanded by EclipseLiveCoordinator.plusMenuExpanded.collectAsStateWithLifecycle()
    val typePromptVisible by EclipseLiveCoordinator.typePromptVisible.collectAsStateWithLifecycle()
    val attachedPhoto by EclipseLiveCoordinator.attachedPhoto.collectAsStateWithLifecycle()
    val statusBanner by EclipseLiveCoordinator.statusBanner.collectAsStateWithLifecycle()
    val coordinatorMessages by EclipseLiveCoordinator.liveMessages.collectAsStateWithLifecycle()
    val combinedMessages = remember(liveMessages, coordinatorMessages) {
        (liveMessages + coordinatorMessages).distinctBy { it.id }
    }

    val screenShareActive by EclipseLiveScreenService.isScreenShareActive.collectAsStateWithLifecycle()
    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming
    var voiceCycleTick by remember { mutableIntStateOf(0) }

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
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        EclipseLiveCoordinator.setAiSpeaking(true)
                    }

                    override fun onDone(utteranceId: String?) {
                        EclipseLiveCoordinator.setAiSpeaking(false)
                        voiceCycleTick++
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        EclipseLiveCoordinator.setAiSpeaking(false)
                        voiceCycleTick++
                    }
                })
            }
        }
        instance
    }

    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var activeCandidate by remember { mutableStateOf<com.adamixeraiop.android.eclipsehome.core.RecognizerCandidate?>(null) }
    val attemptedKeys = remember { mutableSetOf<String>() }
    var liveVoiceFeedback by remember { mutableStateOf<com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState>(com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle) }

    fun releaseActiveRecognizer() {
        val sr = activeRecognizer
        activeRecognizer = null
        activeCandidate = null
        if (sr != null) {
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
        }
        EclipseLiveCoordinator.setMicListening(false)
    }

    val useLive55 = com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD
    val live55Manager = remember(context) {
        com.adamixeraiop.android.eclipsehome.core.EclipseLive55SessionManager(context.applicationContext)
    }
    val live55State by EclipseLiveCoordinator.live55State.collectAsStateWithLifecycle()
    val liveModelConfig by EclipseLiveCoordinator.liveModelConfig.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        EclipseLiveCoordinator.setLivePaused(false)
        SafeSpeechRecognizerFactory.resetFailedCandidates()
        onDispose {
            live55Manager.releaseAll()
            tts.stop()
            tts.shutdown()
            releaseActiveRecognizer()
            EclipseLiveCoordinator.setAiSpeaking(false)
            EclipseLiveCoordinator.setPlusMenuExpanded(false)
            EclipseLiveCoordinator.setTypePromptVisible(false)
        }
    }

    fun sendLiveWithStreams(promptText: String) {
        releaseActiveRecognizer()
        liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle
        scope.launch {
            val camBmp = if (cameraEnabled) captureLiveCameraFrame(context, imageCapture) else null
            val scrBmp = if (screenShareActive) EclipseLiveScreenService.captureCurrentFrame(context) else null
            val photoBmp = EclipseLiveCoordinator.attachedPhoto.value
            val effectiveCameraOrPhoto = camBmp ?: photoBmp
            if (photoBmp != null) {
                EclipseLiveCoordinator.setAttachedPhoto(null)
            }
            onSendLiveTurn(
                promptText.ifBlank { if (photoBmp != null) "Analyze this photo and help me." else "Assist me live." },
                effectiveCameraOrPhoto,
                scrBmp
            ) { reply ->
                if (!EclipseLiveCoordinator.speakerMuted.value && !EclipseLiveCoordinator.livePaused.value) {
                    if (useLive55) {
                        scope.launch {
                            live55Manager.updateConfig { EclipseLiveCoordinator.liveModelConfig.value }
                            val ttsRes = live55Manager.speakReply(
                                replyText = reply,
                                onStart = { EclipseLiveCoordinator.setAiSpeaking(true) },
                                onComplete = {
                                    EclipseLiveCoordinator.setAiSpeaking(false)
                                    voiceCycleTick++
                                }
                            )
                            ttsRes.onFailure { err ->
                                val msg = err.localizedMessage ?: "Voice output failed."
                                val ttsId = EclipseLiveCoordinator.liveModelConfig.value.ttsModel
                                val suggested = if (com.adamixeraiop.android.eclipsehome.core.EclipseLiveAudioCodec.isModelUnavailableError(msg)) {
                                    com.adamixeraiop.android.eclipsehome.core.EclipseLiveAudioCodec.suggestedFallbackFor(ttsId)
                                } else null
                                EclipseLiveCoordinator.setLive55State(
                                    com.adamixeraiop.android.eclipsehome.core.EclipseLive55State.Error(
                                        message = msg,
                                        modelId = ttsId,
                                        suggestedFallbackModel = suggested
                                    )
                                )
                                EclipseLiveCoordinator.setStatusBanner(msg)
                                EclipseLiveCoordinator.setAiSpeaking(false)
                                voiceCycleTick++
                            }
                        }
                    } else {
                        val spoken = reply.replace("*", "").replace("#", "").take(480)
                        val res = tts.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "live_tts")
                        if (res != TextToSpeech.SUCCESS) {
                            voiceCycleTick++
                        }
                    }
                } else {
                    voiceCycleTick++
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        EclipseLiveCoordinator.setCameraEnabled(granted)
        if (!granted) EclipseLiveCoordinator.setStatusBanner("Camera permission is required for live video.")
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            attemptedKeys.clear()
            SafeSpeechRecognizerFactory.resetFailedCandidates()
            liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle
            EclipseLiveCoordinator.setMicMuted(false)
            EclipseLiveCoordinator.setLivePaused(false)
            voiceCycleTick++
        } else {
            val permanent = SafeSpeechRecognizerFactory.isPermanentlyDenied(
                SafeSpeechRecognizerFactory.findActivity(context),
                Manifest.permission.RECORD_AUDIO
            )
            EclipseLiveCoordinator.setMicMuted(true)
            val msg = if (permanent) {
                "Microphone access is blocked. Enable it in Settings for Live voice."
            } else {
                "Microphone permission is required for Live voice."
            }
            liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.PermissionDenied(
                permanentlyDenied = permanent,
                message = msg
            )
            EclipseLiveCoordinator.setStatusBanner(msg)
        }
    }

    val liveSystemSpeechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = SafeSpeechRecognizerFactory.extractBestTranscriptFromIntent(result.data)
            if (!text.isNullOrBlank()) {
                liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle
                sendLiveWithStreams(text)
            }
        }
    }

    fun launchLiveSystemSpeechFallback() {
        releaseActiveRecognizer()
        if (!SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)) {
            val msg = "Voice service unavailable — use + > Type prompt"
            liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Error(msg, canOpenSystemDialog = false)
            EclipseLiveCoordinator.setStatusBanner(msg)
            return
        }
        runCatching {
            liveSystemSpeechLauncher.launch(
                SafeSpeechRecognizerFactory.buildRecognizeSpeechIntent(
                    prompt = "Speak to Eclipse AI Live",
                    preferPartialResults = false,
                    callingPackage = context.packageName
                )
            )
        }.onFailure {
            val msg = "Couldn't open voice dialog — use + > Type prompt"
            liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Error(msg, canOpenSystemDialog = false)
            EclipseLiveCoordinator.setStatusBanner(msg)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeDialogPhoto(context, uri, 1024)
            if (bmp != null) {
                EclipseLiveCoordinator.setAttachedPhoto(bmp)
            }
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            EclipseLiveScreenService.start(context, res.resultCode, res.data!!)
            EclipseLiveCoordinator.setStatusBanner("Screen sharing live")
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

    // Continuous hands-free voice loop inside the in-app dialog with backup provider rotation
    LaunchedEffect(livePaused, micMuted, aiSpeaking, isBusy, typePromptVisible, voiceCycleTick) {
        val shouldListen = !livePaused && !micMuted && !aiSpeaking && !isBusy && !typePromptVisible
        if (!shouldListen) {
            releaseActiveRecognizer()
            return@LaunchedEffect
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return@LaunchedEffect
        }
        val created = SafeSpeechRecognizerFactory.createWithCandidate(
            context = context,
            excludeKeys = attemptedKeys
        )
        if (created == null) {
            val canDialog = SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)
            val msg = if (canDialog) {
                "Live mic unavailable — tap Speak or use + > Type prompt"
            } else {
                "Speech recognition unavailable — use + > Type prompt"
            }
            liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Error(msg, canOpenSystemDialog = canDialog)
            EclipseLiveCoordinator.setStatusBanner(msg)
            return@LaunchedEffect
        }
        delay(280L)
        releaseActiveRecognizer()
        attemptedKeys += created.candidate.key
        activeCandidate = created.candidate
        activeRecognizer = created.recognizer
        liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle

        startInAppContinuousListening(
            context = context,
            speechRecognizer = created.recognizer,
            onListening = { EclipseLiveCoordinator.setMicListening(it) },
            onPartial = { part ->
                if (EclipseLiveCoordinator.captionsVisible.value) {
                    EclipseLiveCoordinator.setStatusBanner("Heard: $part")
                }
            },
            onTranscript = { text ->
                attemptedKeys.clear()
                sendLiveWithStreams(text)
            },
            onAutoRestart = {
                scope.launch {
                    delay(450L)
                    voiceCycleTick++
                }
            },
            onProviderError = { errorCode ->
                val failedCand = activeCandidate
                releaseActiveRecognizer()
                if (errorCode == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    val permanent = SafeSpeechRecognizerFactory.isPermanentlyDenied(
                        SafeSpeechRecognizerFactory.findActivity(context),
                        Manifest.permission.RECORD_AUDIO
                    )
                    EclipseLiveCoordinator.setMicMuted(true)
                    liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.PermissionDenied(
                        permanentlyDenied = permanent,
                        message = "Microphone permission is required for Live voice."
                    )
                    EclipseLiveCoordinator.setStatusBanner("Microphone permission is required for Live voice.")
                    return@startInAppContinuousListening
                }
                SafeSpeechRecognizerFactory.markCandidateFailed(failedCand)
                val hasBackup = SafeSpeechRecognizerFactory.buildCandidates(
                    context = context,
                    excludeKeys = attemptedKeys,
                    skipSessionFailures = true
                ).isNotEmpty()
                if (hasBackup) {
                    scope.launch {
                        delay(500L)
                        voiceCycleTick++
                    }
                } else {
                    val canDialog = SafeSpeechRecognizerFactory.canLaunchSystemSpeechDialog(context)
                    val msg = SafeSpeechRecognizerFactory.describeError(errorCode)
                    liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Error(
                        message = msg,
                        canOpenSystemDialog = canDialog
                    )
                    EclipseLiveCoordinator.setStatusBanner(msg)
                }
            }
        )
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Optional compact floating pill top-left to enable cross-app overlay mode
            if (!EclipseLiveCoordinator.canDrawOverlays(context)) {
                Surface(
                    onClick = { EclipseLiveCoordinator.openOverlayPermissionSettings(context) },
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF141822).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 14.dp, top = 12.dp)
                        .testTag("live_enable_overlay_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = "Float over other apps",
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Float over apps",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }

            if (useLive55) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF141822).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .testTag("live_55_dialog_badge")
                ) {
                    Text(
                        text = "5.5 Live · Beta (${liveModelConfig.reasoningModel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF7DD3FC),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Top-right floating 2-button cluster [Captions] [Speaker]
            EclipseLiveTopRightCluster(
                captionsVisible = captionsVisible,
                speakerMuted = speakerMuted,
                onToggleCaptions = { EclipseLiveCoordinator.toggleCaptions() },
                onToggleSpeaker = {
                    EclipseLiveCoordinator.toggleSpeakerMuted()
                    if (EclipseLiveCoordinator.speakerMuted.value) {
                        live55Manager.interruptSpeaking()
                        tts.stop()
                        EclipseLiveCoordinator.setAiSpeaking(false)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 12.dp)
            )

            // Compact floating Camera PiP when Camera toggled from [+]
            if (cameraEnabled) {
                EclipseLiveFloatingCameraPreview(
                    imageCapture = imageCapture,
                    onCloseCamera = { EclipseLiveCoordinator.setCameraEnabled(false) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 72.dp, end = 14.dp)
                )
            }

            // Bottom stack: Optional Captions / + Menu / Type Bar + 5-button Floating Dock
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val liveErr = live55State as? com.adamixeraiop.android.eclipsehome.core.EclipseLive55State.Error
                if (useLive55 && liveErr?.suggestedFallbackModel != null) {
                    Surface(
                        onClick = {
                            val fallback = liveErr.suggestedFallbackModel
                            if (liveErr.modelId == liveModelConfig.ttsModel) {
                                EclipseLiveCoordinator.switchLiveTtsModel(fallback)
                                live55Manager.switchTtsModel(fallback)
                            } else {
                                EclipseLiveCoordinator.switchLiveReasoningModel(fallback)
                                live55Manager.switchReasoningModel(fallback)
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF7F1D1D).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.6f)),
                        modifier = Modifier
                            .padding(horizontal = 14.dp)
                            .align(Alignment.CenterHorizontally)
                            .testTag("live_dialog_switch_endpoint_btn")
                    ) {
                        Text(
                            text = "Model unavailable — switch to ${liveErr.suggestedFallbackModel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                if (liveVoiceFeedback is com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Error ||
                    liveVoiceFeedback is com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.PermissionDenied
                ) {
                    com.adamixeraiop.android.eclipsehome.ui.components.VoiceCaptureFeedbackPill(
                        state = liveVoiceFeedback,
                        onStopListening = { releaseActiveRecognizer() },
                        onRetryPermission = { audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onOpenSettings = { SafeSpeechRecognizerFactory.openAppSettings(context) },
                        onOpenSystemDialog = { launchLiveSystemSpeechFallback() },
                        onDismiss = { liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle },
                        darkGlassOverride = true,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                val showCaptionsPill = captionsVisible || isBusy || !statusBanner.isNullOrBlank() || attachedPhoto != null
                if (showCaptionsPill) {
                    EclipseLiveCaptionsPill(
                        liveMessages = combinedMessages,
                        inputState = inputState,
                        captionsVisible = captionsVisible,
                        statusBanner = statusBanner,
                        attachedPhoto = attachedPhoto,
                        onClearPhoto = { EclipseLiveCoordinator.setAttachedPhoto(null) },
                        onClearTranscript = { EclipseLiveCoordinator.clearLiveSession() }
                    )
                }

                if (typePromptVisible) {
                    EclipseLiveTypePromptBar(
                        isBusy = isBusy,
                        hasAttachedPhoto = attachedPhoto != null,
                        onSendPrompt = { typed ->
                            EclipseLiveCoordinator.setTypePromptVisible(false)
                            sendLiveWithStreams(typed)
                        },
                        onDismiss = { EclipseLiveCoordinator.setTypePromptVisible(false) }
                    )
                } else if (plusMenuExpanded) {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        EclipseLivePlusMenuPopover(
                            cameraEnabled = cameraEnabled,
                            hasAttachedPhoto = attachedPhoto != null,
                            onToggleCamera = {
                                EclipseLiveCoordinator.setPlusMenuExpanded(false)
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
                            onPickPhoto = {
                                EclipseLiveCoordinator.setPlusMenuExpanded(false)
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onOpenTypePrompt = { EclipseLiveCoordinator.setTypePromptVisible(true) },
                            onClearPhoto = { EclipseLiveCoordinator.setAttachedPhoto(null) },
                            onDismiss = { EclipseLiveCoordinator.setPlusMenuExpanded(false) }
                        )
                    }
                }

                EclipseLiveBottomDock(
                    plusMenuExpanded = plusMenuExpanded,
                    screenShareActive = screenShareActive,
                    livePaused = livePaused,
                    micMuted = micMuted,
                    micListening = micListening,
                    aiSpeaking = aiSpeaking,
                    isBusy = isBusy,
                    onTogglePlusMenu = { EclipseLiveCoordinator.togglePlusMenu() },
                    onToggleScreenShare = {
                        EclipseLiveCoordinator.setPlusMenuExpanded(false)
                        if (screenShareActive) {
                            EclipseLiveScreenService.stop(context)
                            EclipseLiveCoordinator.setStatusBanner("Screen share stopped")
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
                    onToggleCenterPillPause = {
                        if (!EclipseLiveCoordinator.livePaused.value) {
                            live55Manager.interruptSpeaking()
                            tts.stop()
                            EclipseLiveCoordinator.setAiSpeaking(false)
                        }
                        EclipseLiveCoordinator.toggleLivePaused()
                    },
                    onToggleMicMuted = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else if (liveVoiceFeedback is com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Error) {
                            attemptedKeys.clear()
                            SafeSpeechRecognizerFactory.resetFailedCandidates()
                            liveVoiceFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle
                            EclipseLiveCoordinator.setMicMuted(false)
                            EclipseLiveCoordinator.setLivePaused(false)
                            voiceCycleTick++
                        } else {
                            EclipseLiveCoordinator.toggleMicMuted()
                        }
                    },
                    onClose = {
                        live55Manager.releaseAll()
                        tts.stop()
                        releaseActiveRecognizer()
                        EclipseLiveCoordinator.setAiSpeaking(false)
                        EclipseLiveCoordinator.setCameraEnabled(false)
                        EclipseLiveCoordinator.setPlusMenuExpanded(false)
                        EclipseLiveCoordinator.setTypePromptVisible(false)
                        EclipseLiveCoordinator.setAttachedPhoto(null)
                        if (screenShareActive) EclipseLiveScreenService.stop(context)
                        onDismiss()
                    }
                )
            }
        }
    }
}

private fun decodeDialogPhoto(context: Context, uri: Uri, maxDim: Int): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val srcMax = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (srcMax / (sample * 2) >= maxDim) sample *= 2
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest <= maxDim) decoded
        else {
            val scale = maxDim.toFloat() / longest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true
            )
            if (scaled !== decoded) decoded.recycle()
            scaled
        }
    }.getOrNull()
}

private fun startInAppContinuousListening(
    context: Context,
    speechRecognizer: SpeechRecognizer,
    onListening: (Boolean) -> Unit,
    onPartial: (String) -> Unit,
    onTranscript: (String) -> Unit,
    onAutoRestart: () -> Unit,
    onProviderError: (Int) -> Unit
) {
    val intent = SafeSpeechRecognizerFactory.buildRecognizeSpeechIntent(
        prompt = "Listening…",
        preferPartialResults = true,
        callingPackage = context.packageName,
        continuousSilenceHints = true
    )
    speechRecognizer.setRecognitionListener(object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = onListening(true)
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = onListening(false)

        override fun onError(error: Int) {
            onListening(false)
            if (SafeSpeechRecognizerFactory.isRetryableSilenceError(error)) {
                onAutoRestart()
            } else {
                onProviderError(error)
            }
        }

        override fun onResults(results: Bundle?) {
            onListening(false)
            val best = SafeSpeechRecognizerFactory.extractBestTranscript(results)
            if (!best.isNullOrBlank()) {
                onTranscript(best)
            } else {
                onAutoRestart()
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val part = SafeSpeechRecognizerFactory.extractBestTranscript(partialResults)
            if (!part.isNullOrBlank()) onPartial(part)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })
    runCatching { speechRecognizer.startListening(intent) }.onFailure {
        onListening(false)
        onProviderError(SpeechRecognizer.ERROR_CLIENT)
    }
}
