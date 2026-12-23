package com.adamixeraiop.android.eclipsehome.ui.components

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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PresentToAll
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiChatMessage
import com.adamixeraiop.android.eclipsehome.ui.viewmodel.AiInputState
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private val LiveIvorySurface = Color(0xFFFAF5EF)
private val LiveInkDark = Color(0xFF18191D)
private val LiveBorderLight = Color.White.copy(alpha = 0.78f)
private val LiveActiveBlueBg = Color(0xFFDCEBFF)
private val LiveActiveBlueInk = Color(0xFF1D4ED8)
private val LiveActiveEmeraldBg = Color(0xFFD1FAE5)
private val LiveActiveEmeraldInk = Color(0xFF047857)
private val LiveMutedRoseBg = Color(0xFFFEE2E2)
private val LiveMutedRoseInk = Color(0xFFDC2626)
private val LiveDarkGlass = Color(0xFF141822).copy(alpha = 0.92f)
private val LiveDarkGlassBorder = Color.White.copy(alpha = 0.14f)

/**
 * Top-right floating 2-button cluster matching the reference Gemini Live overlay:
 * [Captions/Transcript]  [Speaker]
 */
@Composable
fun EclipseLiveTopRightCluster(
    captionsVisible: Boolean,
    speakerMuted: Boolean,
    onToggleCaptions: () -> Unit,
    onToggleSpeaker: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LiveFloatingCircleButton(
            icon = Icons.Rounded.Subtitles,
            contentDescription = if (captionsVisible) "Hide Live Captions" else "Show Live Captions",
            containerColor = if (captionsVisible) LiveActiveBlueBg else LiveIvorySurface,
            iconTint = if (captionsVisible) LiveActiveBlueInk else LiveInkDark,
            borderColor = if (captionsVisible) LiveActiveBlueInk.copy(alpha = 0.35f) else LiveBorderLight,
            size = 52.dp,
            onClick = onToggleCaptions,
            testTag = "live_captions_toggle"
        )

        LiveFloatingCircleButton(
            icon = if (speakerMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = if (speakerMuted) "Unmute Live Speaker" else "Mute Live Speaker",
            containerColor = if (speakerMuted) LiveMutedRoseBg else LiveIvorySurface,
            iconTint = if (speakerMuted) LiveMutedRoseInk else LiveInkDark,
            borderColor = if (speakerMuted) LiveMutedRoseInk.copy(alpha = 0.35f) else LiveBorderLight,
            size = 52.dp,
            onClick = onToggleSpeaker,
            testTag = "live_speaker_toggle"
        )
    }
}

/**
 * Bottom floating 5-control dock matching the reference Gemini Live overlay:
 * [ + ]  [ Screen Share ]  ( Glowing Voice Pill )  [ Mic ]  [ X ]
 */
@Composable
fun EclipseLiveBottomDock(
    plusMenuExpanded: Boolean,
    screenShareActive: Boolean,
    livePaused: Boolean,
    micMuted: Boolean,
    micListening: Boolean,
    aiSpeaking: Boolean,
    isBusy: Boolean,
    onTogglePlusMenu: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onToggleCenterPillPause: () -> Unit,
    onToggleMicMuted: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infTransition = rememberInfiniteTransition(label = "live_glow_pill")
    val pulseState = infTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    aiSpeaking -> 680
                    micListening -> 860
                    isBusy -> 1000
                    else -> 2200
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pill_pulse"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Far-left [+] button -> Camera / Photo / Type prompt menu
        LiveFloatingCircleButton(
            icon = if (plusMenuExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
            contentDescription = if (plusMenuExpanded) "Close Live tools menu" else "Open Camera, Photo, and Type prompt menu",
            containerColor = if (plusMenuExpanded) LiveActiveBlueBg else LiveIvorySurface,
            iconTint = if (plusMenuExpanded) LiveActiveBlueInk else LiveInkDark,
            borderColor = if (plusMenuExpanded) LiveActiveBlueInk.copy(alpha = 0.35f) else LiveBorderLight,
            size = 54.dp,
            onClick = onTogglePlusMenu,
            testTag = "live_plus_button"
        )

        // 2. Second from left: Screen Share toggle (rounded box with up-arrow)
        LiveFloatingCircleButton(
            icon = if (screenShareActive) Icons.Rounded.StopScreenShare else Icons.Rounded.PresentToAll,
            contentDescription = if (screenShareActive) "Stop Screen Share" else "Share Screen with Live",
            containerColor = if (screenShareActive) LiveActiveEmeraldBg else LiveIvorySurface,
            iconTint = if (screenShareActive) LiveActiveEmeraldInk else LiveInkDark,
            borderColor = if (screenShareActive) LiveActiveEmeraldInk.copy(alpha = 0.45f) else LiveBorderLight,
            size = 54.dp,
            onClick = onToggleScreenShare,
            testTag = "live_screen_share_button"
        )

        // 3. Center Glowing Voice Pill (continuous hands-free voice; tap to pause/resume)
        val activeGlow = !livePaused && !micMuted

        val pillDesc = when {
            livePaused -> "Resume Live Voice"
            aiSpeaking -> "AI Speaking — tap to pause Live"
            micMuted -> "Microphone Muted — tap to resume Live"
            else -> "Live Listening — tap to pause"
        }

        Box(
            modifier = Modifier
                .width(122.dp)
                .height(60.dp)
                .shadow(
                    elevation = if (activeGlow) 16.dp else 8.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = if (activeGlow) Color(0xFF4F93FF) else Color.Black,
                    spotColor = if (activeGlow) Color(0xFF60A5FA) else Color.Black
                )
                .clip(RoundedCornerShape(30.dp))
                .drawWithCache {
                    val pausedBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFF3F4F6),
                            0.55f to Color(0xFFE5E7EB),
                            1.00f to Color(0xFFCBD5E1)
                        )
                    )
                    val activeBaseBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFFFFFFF),
                            0.36f to Color(0xFFF2F7FF),
                            0.68f to Color(0xFF9AC5FF).copy(alpha = 0.80f),
                            1.00f to Color(0xFF4F93FF)
                        )
                    )
                    val activePulseBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.42f to Color(0xFF9AC5FF).copy(alpha = 0.24f),
                            1.00f to Color(0xFF4F93FF).copy(alpha = 0.28f)
                        )
                    )
                    onDrawBehind {
                        if (livePaused) {
                            drawRect(brush = pausedBrush)
                        } else {
                            drawRect(brush = activeBaseBrush)
                            drawRect(brush = activePulseBrush, alpha = pulseState.value)
                        }
                    }
                }
                .border(
                    width = 1.2.dp,
                    color = if (activeGlow) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(30.dp)
                )
                .clickable(onClick = onToggleCenterPillPause)
                .semantics { contentDescription = pillDesc }
                .testTag("live_center_orb_button"),
            contentAlignment = Alignment.Center
        ) {
            when {
                livePaused -> {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = LiveInkDark.copy(alpha = 0.72f),
                        modifier = Modifier.size(26.dp)
                    )
                }

                isBusy || aiSpeaking -> {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = Color(0xFF1E40AF).copy(alpha = 0.78f),
                        modifier = Modifier
                            .size(26.dp)
                            .graphicsLayer {
                                val s = 0.94f + pulseState.value * 0.18f
                                scaleX = s
                                scaleY = s
                            }
                    )
                }

                micMuted -> {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = LiveInkDark.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 4. Second from right: Microphone mute/unmute
        LiveFloatingCircleButton(
            icon = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            contentDescription = if (micMuted) "Unmute Microphone" else "Mute Microphone",
            containerColor = if (micMuted) LiveMutedRoseBg else LiveIvorySurface,
            iconTint = if (micMuted) LiveMutedRoseInk else LiveInkDark,
            borderColor = if (micMuted) LiveMutedRoseInk.copy(alpha = 0.40f) else LiveBorderLight,
            size = 54.dp,
            onClick = onToggleMicMuted,
            testTag = "live_mic_button"
        )

        // 5. Far-right [X] button: End Live session cleanly
        LiveFloatingCircleButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Close AI Live",
            containerColor = LiveIvorySurface,
            iconTint = LiveInkDark,
            borderColor = LiveBorderLight,
            size = 54.dp,
            onClick = onClose,
            testTag = "close_ai_live_button"
        )
    }
}

/**
 * Floating popover menu opened by the bottom-left [+] button:
 * Camera, Photo (Android Photo Picker), and Type prompt.
 */
@Composable
fun EclipseLivePlusMenuPopover(
    cameraEnabled: Boolean,
    hasAttachedPhoto: Boolean,
    onToggleCamera: () -> Unit,
    onPickPhoto: () -> Unit,
    onOpenTypePrompt: () -> Unit,
    onClearPhoto: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = LiveDarkGlass,
        border = BorderStroke(1.dp, LiveDarkGlassBorder),
        shadowElevation = 18.dp,
        modifier = modifier
            .widthIn(min = 228.dp, max = 280.dp)
            .testTag("live_plus_menu_popover")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "LIVE TOOLS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF93C5FD)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("live_plus_menu_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss menu",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LivePlusMenuRow(
                icon = if (cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                title = if (cameraEnabled) "Turn off Camera" else "Camera",
                subtitle = if (cameraEnabled) "Live preview active" else "Show live video to AI",
                badgeText = if (cameraEnabled) "ON" else null,
                accentColor = if (cameraEnabled) Color(0xFF34D399) else Color(0xFF93C5FD),
                onClick = onToggleCamera,
                testTag = "live_menu_camera_item"
            )

            LivePlusMenuRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = "Photo",
                subtitle = if (hasAttachedPhoto) "Photo attached — tap to change" else "Attach from gallery",
                badgeText = if (hasAttachedPhoto) "READY" else null,
                accentColor = Color(0xFFFBBF24),
                onClick = onPickPhoto,
                testTag = "live_menu_photo_item"
            )

            if (hasAttachedPhoto) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "Remove photo",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF87171),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearPhoto)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("live_menu_clear_photo")
                    )
                }
            }

            LivePlusMenuRow(
                icon = Icons.Rounded.Keyboard,
                title = "Type prompt",
                subtitle = "Send a text message to Live",
                badgeText = null,
                accentColor = Color(0xFF93C5FD),
                onClick = onOpenTypePrompt,
                testTag = "live_menu_type_prompt_item"
            )
        }
    }
}

@Composable
private fun LivePlusMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String?,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.06f),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accentColor.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

/**
 * Floating frosted Captions / Live Transcript & Status Pill rendered cleanly above the bottom dock
 * only when Captions are enabled, AI is replying, a photo is attached, or a status notice exists.
 */
@Composable
fun EclipseLiveCaptionsPill(
    liveMessages: List<AiChatMessage>,
    inputState: AiInputState,
    captionsVisible: Boolean,
    statusBanner: String?,
    attachedPhoto: Bitmap?,
    onClearPhoto: () -> Unit,
    onClearTranscript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBusy = inputState is AiInputState.Thinking || inputState is AiInputState.Streaming
    val showTranscript = captionsVisible || isBusy

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = LiveDarkGlass,
        border = BorderStroke(1.dp, LiveDarkGlassBorder),
        shadowElevation = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("live_captions_pill")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (attachedPhoto != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = attachedPhoto.asImageBitmap(),
                        contentDescription = "Attached Live photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Photo attached for next question",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Speak or tap + > Type prompt",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD)
                        )
                    }
                    IconButton(onClick = onClearPhoto) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove attached photo",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!statusBanner.isNullOrBlank()) {
                Text(
                    text = statusBanner,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF93C5FD),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showTranscript) {
                if (captionsVisible && liveMessages.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(liveMessages.takeLast(5), key = { it.id }) { msg ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (msg.fromUser) "YOU" else "ECLIPSE LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.fromUser) Color(0xFFFDE68A) else Color(0xFF93C5FD),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when (inputState) {
                    is AiInputState.Streaming -> {
                        Text(
                            text = inputState.partialText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.95f),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    is AiInputState.Thinking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF93C5FD)
                            )
                            Text(
                                text = "Eclipse Live is thinking…",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }

                    else -> {
                        if (captionsVisible && liveMessages.isEmpty() && statusBanner.isNullOrBlank()) {
                            Text(
                                text = "Live captions on — speak naturally or tap + to type.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                if (captionsVisible && liveMessages.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onClearTranscript)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact floating Live Camera PiP window attached only when user enables Camera from [+].
 */
@Composable
fun EclipseLiveFloatingCameraPreview(
    imageCapture: ImageCapture,
    onCloseCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E1320),
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.25f)),
        shadowElevation = 16.dp,
        modifier = modifier
            .width(148.dp)
            .height(202.dp)
            .testTag("live_camera_pip")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
            IconButton(
                onClick = onCloseCamera,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("live_camera_pip_close")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close camera preview",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Focusable floating text composer opened via [+] -> Type prompt.
 */
@Composable
fun EclipseLiveTypePromptBar(
    isBusy: Boolean,
    hasAttachedPhoto: Boolean,
    onSendPrompt: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }

    fun submit() {
        val clean = draft.trim()
        if ((clean.isNotEmpty() || hasAttachedPhoto) && !isBusy) {
            draft = ""
            onSendPrompt(clean)
        }
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = LiveDarkGlass,
        border = BorderStroke(1.dp, LiveDarkGlassBorder),
        shadowElevation = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("live_type_prompt_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("live_type_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close typing bar",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = if (hasAttachedPhoto) "Ask about your attached photo…" else "Type to Eclipse AI Live…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.54f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White,
                        fontSize = 15.sp
                    ),
                    cursorBrush = SolidColor(Color(0xFF93C5FD)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_type_input")
                )
            }

            IconButton(
                onClick = { submit() },
                enabled = (draft.isNotBlank() || hasAttachedPhoto) && !isBusy,
                modifier = Modifier.testTag("live_type_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send Live prompt",
                    tint = if ((draft.isNotBlank() || hasAttachedPhoto) && !isBusy) {
                        Color(0xFF60A5FA)
                    } else {
                        Color.White.copy(alpha = 0.35f)
                    }
                )
            }
        }
    }
}

/**
 * Compact draggable floating Live Orb (used if minimized to orb mode).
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
    val glowState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (micListening || isThinking) 700 else 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_glow"
    )

    Box(
        modifier = modifier
            .size(64.dp)
            .shadow(16.dp, CircleShape, ambientColor = Color(0xFF4F93FF), spotColor = Color(0xFF60A5FA))
            .clip(CircleShape)
            .drawWithCache {
                val baseBrush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFFFFFFFF),
                        0.45f to Color(0xFFD6E8FF),
                        0.82f to Color(0xFF6FA7FF).copy(alpha = 0.78f),
                        1.00f to Color(0xFF4A8BFF).copy(alpha = 0.78f)
                    )
                )
                val pulseBrush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.50f to Color(0xFF6FA7FF).copy(alpha = 0.25f),
                        1.00f to Color(0xFF4A8BFF).copy(alpha = 0.30f)
                    )
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = pulseBrush, alpha = glowState.value)
                }
            }
            .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .testTag("live_reduced_floating_orb"),
        contentAlignment = Alignment.Center
    ) {
        if (micListening || isThinking) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "AI Live Listening",
                tint = Color(0xFF1E40AF),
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
                    .background(Color(0xFF10B981))
                    .border(1.dp, Color.White, CircleShape)
            )
        }
    }
}

@Composable
private fun LiveFloatingCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    iconTint: Color,
    borderColor: Color,
    size: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 10.dp,
        modifier = Modifier
            .size(size)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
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
