package com.adamixeraiop.android.eclipsehome.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme

/**
 * Compact rounded liquid-glass status pill shown whenever voice input is starting,
 * actively listening, showing an error (with optional system voice dialog fallback),
 * or recovering from a blocked microphone permission (with Open Settings action).
 */
@Composable
fun VoiceCaptureFeedbackPill(
    state: VoiceCaptureState,
    onStopListening: () -> Unit,
    onRetryPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSystemDialog: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    darkGlassOverride: Boolean = false
) {
    val palette = EclipseTheme.palette
    val visible = state !is VoiceCaptureState.Idle

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        val bg = when {
            darkGlassOverride -> Color(0xFF171C26).copy(alpha = 0.95f)
            palette.isDark -> Color(0xFF161B24).copy(alpha = 0.94f)
            else -> Color(0xFFFDFEFE).copy(alpha = 0.96f)
        }
        val fg = if (darkGlassOverride) Color.White else palette.inkPrimary
        val subFg = if (darkGlassOverride) Color.White.copy(alpha = 0.72f) else palette.inkSecondary
        val borderColor = when (state) {
            is VoiceCaptureState.Listening, VoiceCaptureState.Starting -> CrimsonSos.copy(alpha = 0.55f)
            is VoiceCaptureState.Error, is VoiceCaptureState.PermissionDenied -> palette.glow.copy(alpha = 0.55f)
            VoiceCaptureState.Idle -> palette.hairline
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = bg,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_capture_feedback_pill")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (state) {
                    VoiceCaptureState.Starting -> {
                        PulsingVoiceDot(color = palette.glow)
                        Text(
                            text = "Starting microphone…",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onStopListening,
                            modifier = Modifier.testTag("voice_pill_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel voice input",
                                tint = subFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    is VoiceCaptureState.Listening -> {
                        PulsingVoiceDot(color = CrimsonSos)
                        Text(
                            text = state.partialText.ifBlank { "Listening… speak now" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = fg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onStopListening,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("voice_pill_stop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                tint = CrimsonSos,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = " Stop",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = CrimsonSos
                            )
                        }
                    }

                    is VoiceCaptureState.Error -> {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = fg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.canOpenSystemDialog) {
                            TextButton(
                                onClick = onOpenSystemDialog,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("voice_pill_dialog_fallback_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = " Speak",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.glow
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("voice_pill_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss voice notice",
                                tint = subFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    is VoiceCaptureState.PermissionDenied -> {
                        Icon(
                            imageVector = Icons.Rounded.MicOff,
                            contentDescription = null,
                            tint = CrimsonSos,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = fg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.permanentlyDenied) {
                            TextButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("voice_pill_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = palette.glow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = " Settings",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.glow
                                )
                            }
                        } else {
                            TextButton(
                                onClick = onRetryPermission,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("voice_pill_allow_button")
                            ) {
                                Text(
                                    text = "Allow",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.glow
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("voice_pill_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss permission notice",
                                tint = subFg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    VoiceCaptureState.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun PulsingVoiceDot(color: Color) {
    val transition = rememberInfiniteTransition(label = "voice_dot")
    val pulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_dot_alpha"
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .alpha(pulse)
            .clip(CircleShape)
            .background(color)
    )
}
