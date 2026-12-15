package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiInputState
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Full-screen AI Live overlay UI matching Photo 1:
 * Deep obsidian-to-cobalt gradient, top bar (`=`, CC, Speaker, `...`),
 * centered 4-point spark + greeting (or Camera preview), optional captions & text box,
 * and bottom dock (`+`, Video Camera, center animated dark/cobalt pill orb, Mic, `X`).
 */
@Composable
fun EclipseLiveFullStage(
    userFirstName: String,
    liveMessages: List<AiChatMessage>,
    inputState: AiInputState,
    cameraEnabled: Boolean,
    micListening: Boolean,
    screenShareActive: Boolean,
    captionsVisible: Boolean,
    speakerMuted: Boolean,
    statusBanner: String?,
    imageCapture: ImageCapture,
    onCollapseToOrb: () -> Unit,
    onToggleCaptions: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onToggleMic: () -> Unit,
    onSendTypedPrompt: (String) -> Unit,
    onClearSession: () -> Unit,
    onOpenInApp: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var showOverflow by remember { mutableStateOf(false) }
    var showTypeBar by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    val isThinkingOrStreaming = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming
    val infTransition = rememberInfiniteTransition(label = "live_orb_pulse")
    val pulse by infTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    micListening -> 750
                    isThinkingOrStreaming -> 950
                    else -> 2100
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF030509),
                        0.58f to Color(0xFF050A18),
                        0.85f to Color(0xFF0A1D4E),
                        1.00f to Color(0xFF102A6B)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Minimal Top Bar matching Photo 1: `=` collapse left | CC, Speaker, `...` right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onCollapseToOrb,
                    modifier = Modifier.testTag("live_collapse_orb_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = "Minimize to Floating Orb",
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showTypeBar = !showTypeBar },
                        modifier = Modifier.testTag("live_keyboard_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = if (showTypeBar) "Hide Keyboard" else "Type Message",
                            tint = if (showTypeBar) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = onToggleCaptions,
                        modifier = Modifier.testTag("live_captions_toggle")
                    ) {
                        Icon(
                            imageVector = if (captionsVisible) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                            contentDescription = "Toggle Captions",
                            tint = if (captionsVisible) Color(0xFF93C5FD) else Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = onToggleSpeaker,
                        modifier = Modifier.testTag("live_speaker_toggle")
                    ) {
                        Icon(
                            imageVector = if (speakerMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Toggle Speaker",
                            tint = if (speakerMuted) Color(0xFFF87171) else Color.White.copy(alpha = 0.88f)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflow = true },
                            modifier = Modifier.testTag("live_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "More Live Options",
                                tint = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflow,
                            onDismissRequest = { showOverflow = false },
                            modifier = Modifier.background(Color(0xFF141B2D))
                        ) {
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(
                                        if (screenShareActive) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                        contentDescription = null,
                                        tint = Color.White
                                    )
                                },
                                text = {
                                    Text(
                                        if (screenShareActive) "Stop Screen Share" else "Share Screen with Live",
                                        color = Color.White
                                    )
                                },
                                onClick = {
                                    showOverflow = false
                                    onToggleScreenShare()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = Color.White)
                                },
                                text = {
                                    Text(
                                        if (showTypeBar) "Hide Keyboard Input" else "Type Message Instead",
                                        color = Color.White
                                    )
                                },
                                onClick = {
                                    showOverflow = false
                                    showTypeBar = !showTypeBar
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = Color.White)
                                },
                                text = { Text("Open EclipseHome App", color = Color.White) },
                                onClick = {
                                    showOverflow = false
                                    onOpenInApp()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = Color.White)
                                },
                                text = { Text("Clear Live Transcript", color = Color.White) },
                                onClick = {
                                    showOverflow = false
                                    onClearSession()
                                }
                            )
                        }
                    }
                }
            }

            // Center Stage: Spark + Greeting OR Camera Feed + Optional Captions
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (cameraEnabled) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .padding(horizontal = 8.dp),
                            shape = RoundedCornerShape(26.dp),
                            color = Color(0xFF0E1525),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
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
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    } else {
                        LiveFourPointSpark(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    val s = 1f + (pulse * 0.10f)
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = when {
                                micListening -> "Listening, $userFirstName…"
                                isThinkingOrStreaming -> "Eclipse AI is thinking…"
                                screenShareActive -> "Screen live • Ask me anything"
                                else -> "Hi $userFirstName, what should we do?"
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = Color.White.copy(alpha = 0.94f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }

                    if (!statusBanner.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF17223B).copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            Text(
                                text = statusBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF93C5FD),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = captionsVisible || liveMessages.isNotEmpty() || isThinkingOrStreaming) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = if (cameraEnabled) 150.dp else 210.dp)
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(liveMessages.takeLast(8), key = { it.id }) { msg ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (msg.fromUser) Color(0xFF1D356B).copy(alpha = 0.45f) else Color(0xFF101728).copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (msg.fromUser) "YOU" else "ECLIPSE LIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF93C5FD)
                                        )
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.92f)
                                        )
                                    }
                                }
                            }
                            if (inputState is AiInputState.Streaming) {
                                item {
                                    Text(
                                        text = inputState.partialText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                }
                            } else if (inputState is AiInputState.Thinking) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF93C5FD)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Responding…", color = Color(0xFF93C5FD), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Optional inline type composer when user opens keyboard input via + or ...
            AnimatedVisibility(visible = showTypeBar) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF151C2C),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (draft.isEmpty()) {
                                Text("Type to Eclipse AI Live…", color = Color.White.copy(alpha = 0.5f))
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                cursorBrush = SolidColor(Color(0xFF93C5FD)),
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("live_type_input")
                            )
                        }
                        IconButton(
                            onClick = {
                                val text = draft.trim()
                                if (text.isNotEmpty() && !isThinkingOrStreaming) {
                                    draft = ""
                                    onSendTypedPrompt(text)
                                }
                            },
                            enabled = draft.isNotBlank() && !isThinkingOrStreaming
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send Live",
                                tint = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
            }

            // Bottom 5-Control Dock:
            // [Screen Share] [Video] [=== Animated Dark-Cobalt Pill ===] [Mic] [X]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveCircleControlButton(
                    icon = if (screenShareActive) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                    contentDescription = if (screenShareActive) "Stop Screen Share" else "Share Screen with Live",
                    highlighted = screenShareActive,
                    activeTint = Color(0xFF34D399),
                    onClick = onToggleScreenShare,
                    testTag = "live_screen_share_button"
                )

                LiveCircleControlButton(
                    icon = if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = "Toggle Live Camera",
                    highlighted = cameraEnabled,
                    onClick = onToggleCamera,
                    testTag = "live_camera_toggle"
                )

                // Middle animated voice orb capsule
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .height(60.dp)
                        .shadow(16.dp, RoundedCornerShape(30.dp), ambientColor = Color(0xFF60A5FA))
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color(0xFF04060B),
                                    0.42f to Color(0xFF0D1422),
                                    0.74f to Color(0xFF3E5279).copy(alpha = 0.72f + pulse * 0.25f),
                                    1.00f to Color(0xFFB4D2FF).copy(alpha = 0.85f + pulse * 0.15f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (micListening || isThinkingOrStreaming) 0.48f else 0.18f),
                            shape = RoundedCornerShape(30.dp)
                        )
                        .clickable { onToggleMic() }
                        .testTag("live_center_orb_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (micListening || isThinkingOrStreaming) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Voice Active",
                            tint = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer {
                                    val s = 0.95f + pulse * 0.22f
                                    scaleX = s
                                    scaleY = s
                                }
                        )
                    }
                }

                LiveCircleControlButton(
                    icon = if (micListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = "Microphone",
                    highlighted = micListening,
                    activeTint = Color(0xFFF87171),
                    onClick = onToggleMic,
                    testTag = "live_mic_button"
                )

                LiveCircleControlButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close Live",
                    highlighted = false,
                    onClick = onClose,
                    testTag = "close_ai_live_button"
                )
            }
        }
    }
}

/**
 * Reduced AI Live Floating Orb UI matching Photo 3:
 * Compact dark-to-cobalt glowing orb floating over other apps.
 * Drag anywhere on screen; tap expands directly to Photo 1 Full AI Live UI.
 */
@Composable
fun EclipseLiveReducedOrb(
    micListening: Boolean,
    isThinking: Boolean,
    screenShareActive: Boolean,
    onDragDelta: (Float, Float) -> Unit,
    onTapExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "reduced_orb")
    val glow by inf.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (micListening || isThinking) 700 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_glow"
    )

    Box(
        modifier = modifier
            .size(66.dp)
            .shadow(16.dp, CircleShape, ambientColor = Color(0xFF3B82F6), spotColor = Color(0xFF60A5FA))
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF04060A),
                        0.52f to Color(0xFF0D1B38),
                        0.82f to Color(0xFF2B62C6).copy(alpha = glow),
                        1.00f to Color(0xFF8EC5FF).copy(alpha = glow)
                    )
                )
            )
            .border(1.2.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .testTag("live_reduced_floating_orb"),
        contentAlignment = Alignment.Center
    ) {
        if (micListening || isThinking) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "AI Live Listening",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        if (screenShareActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444))
                    .border(1.dp, Color.White, CircleShape)
            )
        }
    }
}

@Composable
private fun LiveCircleControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    activeTint: Color = Color(0xFF93C5FD),
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (highlighted) Color(0xFF243456) else Color(0xFF1D222D).copy(alpha = 0.92f),
        border = BorderStroke(
            1.dp,
            if (highlighted) activeTint.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f)
        ),
        modifier = Modifier
            .size(50.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) activeTint else Color.White.copy(alpha = 0.90f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun LiveFourPointSpark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width * 0.48f
        val ry = size.height * 0.48f
        val inner = size.minDimension * 0.14f
        val path = Path().apply {
            moveTo(cx, cy - ry)
            quadraticTo(cx + inner * 0.55f, cy - inner * 0.55f, cx + rx, cy)
            quadraticTo(cx + inner * 0.55f, cy + inner * 0.55f, cx, cy + ry)
            quadraticTo(cx - inner * 0.55f, cy + inner * 0.55f, cx - rx, cy)
            quadraticTo(cx - inner * 0.55f, cy - inner * 0.55f, cx, cy - ry)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF4285F4),
                    Color(0xFF34A853),
                    Color(0xFFFBBC05),
                    Color(0xFFEA4335),
                    Color(0xFF4285F4)
                ),
                center = Offset(cx, cy)
            )
        )
    }
}

suspend fun captureLiveCameraFrame(
    context: Context,
    imageCapture: ImageCapture
): Bitmap? = withTimeoutOrNull(3000L) {
    suspendCancellableCoroutine { cont ->
        runCatching {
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
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }
}
