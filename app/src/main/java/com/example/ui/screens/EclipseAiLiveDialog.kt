package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.EclipseLiveScreenService
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

@Composable
fun EclipseAiLiveDialog(
    liveMessages: List<AiChatMessage>,
    inputState: AiInputState,
    onAttachFileClick: () -> Unit,
    onSendLiveTurn: (prompt: String, cameraBitmap: Bitmap?, screenBitmap: Bitmap?, speak: (String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val palette = EclipseTheme.palette

    var cameraEnabled by remember { mutableStateOf(false) }
    var micListening by remember { mutableStateOf(false) }
    var voiceReplyEnabled by remember { mutableStateOf(true) }
    var draft by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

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

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraEnabled = granted
        if (!granted) statusBanner = "Camera permission is required for live video inspection."
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && speechRecognizer != null) {
            startLiveListening(
                speechRecognizer = speechRecognizer,
                onState = { micListening = it },
                onTranscript = { text -> draft = text },
                onError = { statusBanner = it }
            )
        } else if (!granted) {
            statusBanner = "Microphone permission denied."
        }
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            EclipseLiveScreenService.start(context, res.resultCode, res.data!!)
            statusBanner = "Live screen sharing started."
        } else {
            statusBanner = "Screen share canceled."
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming

    Dialog(
        onDismissRequest = {
            if (screenShareActive) EclipseLiveScreenService.stop(context)
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(28.dp),
            color = palette.geminiBgTop,
            border = BorderStroke(1.dp, palette.hairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(palette.geminiBgTop, palette.geminiBgBottom)
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.geminiBlueAction),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Eclipse AI Live",
                                tint = WhitePure
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Eclipse AI Live",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Uranium Premium • Camera, Screen, Voice & Files",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.glow
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (screenShareActive) EclipseLiveScreenService.stop(context)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("close_ai_live_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Live", tint = palette.inkPrimary)
                    }
                }

                // Camera Feed or Live Waveform Stage
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline)
                ) {
                    if (cameraEnabled) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val providerFuture = ProcessCameraProvider.getInstance(ctx)
                                providerFuture.addListener({
                                    val provider = providerFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    runCatching {
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageCapture
                                        )
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = buildString {
                                        append(if (screenShareActive) "Screen Share ON • " else "Screen Share OFF • ")
                                        append(if (micListening) "Listening…" else "Tap Mic or Camera below")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }

                if (!statusBanner.isNullOrBlank()) {
                    Text(
                        text = statusBanner!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                }

                // Live conversation feed
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(liveMessages, key = { it.id }) { msg ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (msg.fromUser) palette.primaryDeep.copy(alpha = 0.20f) else palette.cardColor,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (msg.fromUser) "YOU (LIVE)" else "URANIUM LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.glow
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                    if (inputState is AiInputState.Streaming) {
                        item {
                            Text(
                                text = inputState.partialText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary
                            )
                        }
                    } else if (inputState is AiInputState.Thinking) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analyzing live stream…", color = palette.glow)
                            }
                        }
                    }
                }

                // Controls Bar: Camera, Screen Share, Mic, Import File
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            if (cameraEnabled) {
                                cameraEnabled = false
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) cameraEnabled = true
                                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.testTag("live_camera_toggle")
                    ) {
                        Icon(
                            if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            contentDescription = "Toggle Camera"
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            if (screenShareActive) {
                                EclipseLiveScreenService.stop(context)
                                statusBanner = "Screen share stopped."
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
                        modifier = Modifier.testTag("live_screen_share_toggle")
                    ) {
                        Icon(
                            if (screenShareActive) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                            contentDescription = "Toggle Screen Share"
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (speechRecognizer != null) {
                                startLiveListening(
                                    speechRecognizer = speechRecognizer,
                                    onState = { micListening = it },
                                    onTranscript = { draft = it },
                                    onError = { statusBanner = it }
                                )
                            } else {
                                statusBanner = "Speech recognition unavailable on this device."
                            }
                        },
                        modifier = Modifier.testTag("live_mic_button")
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = "Voice Mic",
                            tint = if (micListening) Color(0xFFEF4444) else palette.inkPrimary
                        )
                    }

                    FilledTonalIconButton(
                        onClick = {
                            onDismiss()
                            onAttachFileClick()
                        },
                        modifier = Modifier.testTag("live_import_file_button")
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = "Import File")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Ask Uranium Live…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val query = draft
                            draft = ""
                            scope.launch {
                                val camBmp = if (cameraEnabled) captureCameraBitmap(context, imageCapture) else null
                                val scrBmp = if (screenShareActive) EclipseLiveScreenService.captureCurrentFrame(context) else null
                                onSendLiveTurn(query, camBmp, scrBmp) { reply ->
                                    if (voiceReplyEnabled) {
                                        tts.speak(reply.take(400), TextToSpeech.QUEUE_FLUSH, null, "live_tts")
                                    }
                                }
                            }
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.geminiBlueAction,
                            contentColor = WhitePure
                        ),
                        modifier = Modifier.testTag("live_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send Live")
                    }
                }
            }
        }
    }
}

private suspend fun captureCameraBitmap(
    context: Context,
    imageCapture: ImageCapture
): Bitmap? = suspendCancellableCoroutine { cont ->
    imageCapture.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bmp = runCatching {
                    val buffer = image.planes.first().buffer
                    val bytes = ByteArray(buffer.remaining())
                    buffer.get(bytes)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
                image.close()
                if (cont.isActive) cont.resume(bmp)
            }

            override fun onError(exception: ImageCaptureException) {
                if (cont.isActive) cont.resume(null)
            }
        }
    )
}

private fun startLiveListening(
    speechRecognizer: SpeechRecognizer,
    onState: (Boolean) -> Unit,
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
        override fun onEndOfSpeech() = onState(false)
        override fun onError(error: Int) {
            onState(false)
            onError("Voice capture ended (code $error)")
        }

        override fun onResults(results: Bundle?) {
            onState(false)
            val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!best.isNullOrBlank()) onTranscript(best)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val part = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!part.isNullOrBlank()) onTranscript(part)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })
    speechRecognizer.startListening(intent)
}
