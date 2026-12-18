package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.core.WavPreviewPlayer
import com.example.data.ai.CanvasArtifact
import com.example.data.ai.GuidedLearningLesson
import com.example.data.model.VideoEditorApp
import com.example.data.model.VideoEditorBlueprint
import com.example.data.model.VideoTimelineStep
import com.example.ui.theme.CrimsonSos
import com.example.ui.theme.EclipseTheme
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.WhitePure
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

fun shareGeneratedMediaFile(
    context: Context,
    filePath: String,
    mimeType: String,
    shareTitle: String
) {
    val file = File(filePath)
    if (!file.exists()) return
    runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(intent, shareTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

private fun formatDurationMmSs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

@Composable
fun VideoMakerBlueprintCard(
    blueprint: VideoEditorBlueprint,
    onOpenEditor: (VideoEditorApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val palette = EclipseTheme.palette
    var copiedToClipboard by remember { mutableStateOf(false) }
    var showTimeline by remember { mutableStateOf(true) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_maker_blueprint_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = palette.glow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = blueprint.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.geminiBlueAction.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, palette.geminiBlueAction.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = blueprint.targetEditor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.glow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Tech Specs Pills
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    blueprint.aspectRatio,
                    "${blueprint.targetFps} FPS",
                    blueprint.resolution
                ).filter { it.isNotBlank() }.forEach { spec ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Text(
                            text = spec,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Hook Script Card
            if (blueprint.hookScript.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "HOOK SCRIPT (FIRST 3 SECONDS)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.glow
                        )
                        Text(
                            text = "“${blueprint.hookScript}”",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.inkPrimary
                        )
                    }
                }
            }

            // Music Mood / Beat Sync
            if (blueprint.musicMood.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = palette.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Beat Sync: ${blueprint.musicMood}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            // Timeline Steps Toggle
            if (blueprint.timelineSteps.isNotEmpty()) {
                Surface(
                    onClick = { showTimeline = !showTimeline },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Timeline Cuts & Directions (${blueprint.timelineSteps.size} steps)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                        Icon(
                            imageVector = if (showTimeline) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle timeline",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showTimeline) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blueprint.timelineSteps.forEachIndexed { index, step ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.cardColor.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, palette.hairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = palette.geminiBlueAction.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = "${index + 1}. ${step.timestampRange}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.glow,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }

                                        if (step.transition.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = palette.cardHighlightedColor
                                            ) {
                                                Text(
                                                    text = "FX: ${step.transition}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkSecondary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = step.clipAction,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkPrimary
                                    )

                                    if (step.overlayText.isNotBlank()) {
                                        Text(
                                            text = "Overlay: “${step.overlayText}”",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkSecondary
                                        )
                                    }

                                    if (step.audioCue.isNotBlank()) {
                                        Text(
                                            text = "Audio: ${step.audioCue}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.glow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Export Tips
            if (blueprint.exportTips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Export Settings:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkSecondary
                    )
                    blueprint.exportTips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            // Actions: Copy + Open CapCut + Open InShot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val fullPlan = buildString {
                            appendLine("🎬 ${blueprint.title} (${blueprint.targetEditor})")
                            appendLine("Specs: ${blueprint.aspectRatio} • ${blueprint.targetFps}fps • ${blueprint.resolution}")
                            if (blueprint.hookScript.isNotBlank()) {
                                appendLine("Hook: \"${blueprint.hookScript}\"")
                            }
                            if (blueprint.musicMood.isNotBlank()) {
                                appendLine("Music: ${blueprint.musicMood}")
                            }
                            appendLine("\n--- TIMELINE ---")
                            blueprint.timelineSteps.forEachIndexed { i, s ->
                                appendLine("${i + 1}. [${s.timestampRange}] ${s.clipAction} (Transition: ${s.transition})")
                                if (s.overlayText.isNotBlank()) appendLine("   Overlay: \"${s.overlayText}\"")
                                if (s.audioCue.isNotBlank()) appendLine("   Audio: ${s.audioCue}")
                            }
                            if (blueprint.exportTips.isNotEmpty()) {
                                appendLine("\n--- EXPORT ---")
                                blueprint.exportTips.forEach { appendLine("• $it") }
                            }
                        }
                        clipboardManager.setText(AnnotatedString(fullPlan))
                        copiedToClipboard = true
                    },
                    border = BorderStroke(1.dp, palette.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.inkPrimary),
                    modifier = Modifier.weight(1f).testTag("copy_video_blueprint_button")
                ) {
                    Icon(
                        imageVector = if (copiedToClipboard) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (copiedToClipboard) EmeraldSafe else palette.inkPrimary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (copiedToClipboard) "Copied!" else "Copy Plan")
                }

                Button(
                    onClick = { onOpenEditor(VideoEditorApp.CAPCUT) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction),
                    modifier = Modifier.weight(1f).testTag("open_capcut_button")
                ) {
                    Text("CapCut", color = WhitePure, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = { onOpenEditor(VideoEditorApp.INSHOT) },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    modifier = Modifier.weight(1f).testTag("open_inshot_button")
                ) {
                    Text("InShot", color = WhitePure, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun UraniumMusicPlayerCard(
    filePath: String,
    title: String,
    metadata: String,
    lyricsOrScore: String?,
    wavPlayer: WavPreviewPlayer,
    playingAudioPath: String?,
    isAudioPlaying: Boolean,
    onToggleAudio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val isActiveHere = playingAudioPath == filePath
    val playingNow = isActiveHere && isAudioPlaying

    var posMs by remember(filePath) { mutableIntStateOf(0) }
    var durMs by remember(filePath) { mutableIntStateOf(16_000) }
    var showScore by remember { mutableStateOf(false) }

    LaunchedEffect(playingNow, isActiveHere) {
        while (playingNow) {
            posMs = wavPlayer.currentPositionMs()
            val realDur = wavPlayer.durationMs()
            if (realDur > 0) durMs = realDur
            delay(150L)
        }
        if (isActiveHere) {
            posMs = wavPlayer.currentPositionMs()
            val realDur = wavPlayer.durationMs()
            if (realDur > 0) durMs = realDur
        }
    }

    val barAnim = rememberInfiniteTransition(label = "audio_bars")
    val barScale by barAnim.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("uranium_music_player_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.geminiBlueAction.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = metadata,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { shareGeneratedMediaFile(context, filePath, "audio/wav", title) },
                    modifier = Modifier.testTag("music_share_wav_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share WAV Track", tint = palette.glow)
                }
            }

            // Visualizer bar strip + Play/Pause + Scrubber
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onToggleAudio(filePath) },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.geminiBlueAction,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("music_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (playingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playingNow) "Pause Music" else "Play Music"
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val heights = listOf(0.45f, 0.85f, 0.6f, 0.95f, 0.5f, 0.75f, 0.9f, 0.4f, 0.8f, 0.65f, 0.9f, 0.55f)
                        heights.forEachIndexed { idx, base ->
                            val h = if (playingNow) {
                                ((base * barScale + ((idx % 3) * 0.15f)).coerceIn(0.25f, 1.0f) * 14).dp
                            } else {
                                (base * 7).dp
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(h)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (playingNow) palette.glow else palette.hairline)
                            )
                        }
                    }

                    Slider(
                        value = posMs.toFloat().coerceIn(0f, durMs.coerceAtLeast(1).toFloat()),
                        onValueChange = { v ->
                            val target = v.toInt()
                            posMs = target
                            if (!isActiveHere) {
                                onToggleAudio(filePath)
                            }
                            wavPlayer.seekTo(filePath, target)
                        },
                        valueRange = 0f..durMs.coerceAtLeast(1).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = palette.glow,
                            activeTrackColor = palette.geminiBlueAction,
                            inactiveTrackColor = palette.hairline
                        ),
                        modifier = Modifier.testTag("music_scrubber_slider")
                    )
                }

                Text(
                    text = "${formatDurationMmSs(posMs)} / ${formatDurationMmSs(durMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
            }

            if (!lyricsOrScore.isNullOrBlank()) {
                Surface(
                    onClick = { showScore = !showScore },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.cardColor,
                    border = BorderStroke(1.dp, palette.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Arrangement, Chords & Score",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkPrimary
                        )
                        Icon(
                            imageVector = if (showScore) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle score",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                AnimatedVisibility(visible = showScore) {
                    Text(
                        text = lyricsOrScore,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AiSvgPreviewCard(
    filePath: String,
    title: String,
    rationale: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    var downloadNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(downloadNotice) {
        if (downloadNotice != null) {
            delay(2200L)
            downloadNotice = null
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_svg_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Brush,
                        contentDescription = null,
                        tint = palette.glow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.geminiBlueAction.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, palette.geminiBlueAction.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "Vector SVG",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.glow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.cardColor),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = remember(filePath) {
                    runCatching {
                        android.graphics.BitmapFactory.decodeFile(filePath)
                    }.getOrNull()
                }
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Brush,
                            contentDescription = null,
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "Vector Graphic Ready",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            if (rationale.isNotBlank()) {
                Text(
                    text = rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val file = File(filePath)
                        if (file.exists()) {
                            shareGeneratedMediaFile(context, file, "image/svg+xml")
                            downloadNotice = "SVG downloaded & shared successfully!"
                        } else {
                            downloadNotice = "SVG file not found."
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("download_svg_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download SVG")
                }
            }

            downloadNotice?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = EmeraldSafe.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldSafe,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun UraniumCanvasPreviewCard(
    artifact: CanvasArtifact,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val clipboard = LocalClipboardManager.current
    val hasHtml = artifact.htmlPreview.isNotBlank()
    val hasSlides = artifact.slides.isNotEmpty()
    var activeTab by remember(artifact.title) {
        mutableIntStateOf(if (hasHtml || hasSlides) 0 else 1)
    }
    var slideIdx by remember(artifact.title) { mutableIntStateOf(0) }
    var copiedNotice by remember { mutableStateOf(false) }
    var fullscreenOpen by remember { mutableStateOf(false) }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            delay(1800L)
            copiedNotice = false
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("uranium_canvas_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = when {
                            hasHtml -> Icons.Rounded.Web
                            hasSlides -> Icons.Rounded.Slideshow
                            else -> Icons.Rounded.Code
                        },
                        contentDescription = null,
                        tint = palette.glow,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artifact.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${artifact.artifactType} • ${artifact.language.uppercase(Locale.US)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            val textToCopy = artifact.content.ifBlank { artifact.htmlPreview }
                            clipboard.setText(AnnotatedString(textToCopy))
                            copiedNotice = true
                        },
                        modifier = Modifier.testTag("canvas_copy_button")
                    ) {
                        Icon(
                            imageVector = if (copiedNotice) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Canvas Output",
                            tint = if (copiedNotice) EmeraldSafe else palette.inkPrimary
                        )
                    }
                    IconButton(
                        onClick = { fullscreenOpen = true },
                        modifier = Modifier.testTag("canvas_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Fullscreen Canvas Preview",
                            tint = palette.glow
                        )
                    }
                }
            }

            // Tab toggle: Preview vs Code/Text
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val previewLabel = if (hasSlides) "Slides" else "Preview"
                Surface(
                    onClick = { activeTab = 0 },
                    shape = RoundedCornerShape(999.dp),
                    color = if (activeTab == 0) palette.geminiBlueAction else palette.cardColor,
                    border = BorderStroke(1.dp, if (activeTab == 0) palette.geminiBlueAction else palette.hairline),
                    modifier = Modifier.testTag("canvas_tab_preview")
                ) {
                    Text(
                        text = previewLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activeTab == 0) WhitePure else palette.inkPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    onClick = { activeTab = 1 },
                    shape = RoundedCornerShape(999.dp),
                    color = if (activeTab == 1) palette.geminiBlueAction else palette.cardColor,
                    border = BorderStroke(1.dp, if (activeTab == 1) palette.geminiBlueAction else palette.hairline),
                    modifier = Modifier.testTag("canvas_tab_code")
                ) {
                    Text(
                        text = if (hasHtml) "HTML Code" else "Source / Text",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (activeTab == 1) WhitePure else palette.inkPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (activeTab == 0) {
                when {
                    hasHtml -> {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webViewClient = WebViewClient()
                                    loadDataWithBaseURL(null, artifact.htmlPreview, "text/html", "utf-8", null)
                                }
                            },
                            update = { webView ->
                                webView.loadDataWithBaseURL(null, artifact.htmlPreview, "text/html", "utf-8", null)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, palette.hairline, RoundedCornerShape(12.dp))
                        )
                    }
                    hasSlides -> {
                        val slides = artifact.slides
                        val safeIdx = slideIdx.coerceIn(0, slides.lastIndex)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.cardColor,
                            border = BorderStroke(1.dp, palette.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "SLIDE ${safeIdx + 1} OF ${slides.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.glow
                                )
                                Text(
                                    text = slides[safeIdx],
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    OutlinedButton(
                                        onClick = { if (safeIdx > 0) slideIdx = safeIdx - 1 },
                                        enabled = safeIdx > 0
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous slide", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Prev")
                                    }
                                    Button(
                                        onClick = { if (safeIdx < slides.lastIndex) slideIdx = safeIdx + 1 },
                                        enabled = safeIdx < slides.lastIndex,
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure)
                                    ) {
                                        Text("Next")
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next slide", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        CanvasCodeBlock(artifact.content.ifBlank { artifact.summary })
                    }
                }
            } else {
                CanvasCodeBlock(artifact.content.ifBlank { artifact.htmlPreview })
            }
        }
    }

    if (fullscreenOpen) {
        Dialog(
            onDismissRequest = { fullscreenOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                shape = RoundedCornerShape(22.dp),
                color = palette.sheetSurface,
                border = BorderStroke(1.dp, palette.hairline)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = artifact.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { fullscreenOpen = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Fullscreen", tint = palette.inkPrimary)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (hasHtml) {
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    webViewClient = WebViewClient()
                                    loadDataWithBaseURL(null, artifact.htmlPreview, "text/html", "utf-8", null)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            CanvasCodeBlock(artifact.content.ifBlank { artifact.slides.joinToString("\n\n---\n\n") })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasCodeBlock(text: String) {
    val palette = EclipseTheme.palette
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0B101C),
        border = BorderStroke(1.dp, palette.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                ),
                color = Color(0xFFE2E8F0)
            )
        }
    }
}

@Composable
fun UraniumGuidedLearningCard(
    lesson: GuidedLearningLesson,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    var currentStepIdx by remember(lesson.title) { mutableIntStateOf(0) }
    var showAllSteps by remember(lesson.title) { mutableStateOf(false) }
    val selectedAnswers = remember(lesson.title) { mutableStateMapOf<String, Int>() }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardHighlightedColor,
        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("uranium_guided_learning_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = palette.glow,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary
                    )
                }
                if (lesson.steps.size > 1) {
                    TextButton(onClick = { showAllSteps = !showAllSteps }) {
                        Text(
                            text = if (showAllSteps) "Step View" else "All Steps",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.glow
                        )
                    }
                }
            }

            if (lesson.steps.isNotEmpty()) {
                if (showAllSteps) {
                    lesson.steps.forEach { step ->
                        LearningStepItem(step = step)
                    }
                } else {
                    val safeIdx = currentStepIdx.coerceIn(0, lesson.steps.lastIndex)
                    LearningStepItem(step = lesson.steps[safeIdx])
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (safeIdx > 0) currentStepIdx = safeIdx - 1 },
                            enabled = safeIdx > 0,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Prev Step")
                        }
                        Text(
                            text = "Step ${safeIdx + 1} / ${lesson.steps.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                        Button(
                            onClick = { if (safeIdx < lesson.steps.lastIndex) currentStepIdx = safeIdx + 1 },
                            enabled = safeIdx < lesson.steps.lastIndex,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.geminiBlueAction, contentColor = WhitePure)
                        ) {
                            Text("Next Step")
                        }
                    }
                }
            }

            if (lesson.quizQuestions.isNotEmpty()) {
                val answeredCount = lesson.quizQuestions.count { selectedAnswers.containsKey(it.id) }
                val correctCount = lesson.quizQuestions.count { q -> selectedAnswers[q.id] == q.correctIndex }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Quiz,
                            contentDescription = null,
                            tint = palette.glow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Interactive Check-In Quiz",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.inkPrimary
                        )
                    }
                    StatusPill(
                        text = if (answeredCount > 0) "$correctCount / ${lesson.quizQuestions.size} Correct" else "${lesson.quizQuestions.size} Questions",
                        accentColor = if (answeredCount > 0 && correctCount == lesson.quizQuestions.size) EmeraldSafe else palette.glow
                    )
                }

                lesson.quizQuestions.forEachIndexed { qIdx, question ->
                    val chosen = selectedAnswers[question.id]
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.cardColor,
                        border = BorderStroke(1.dp, palette.hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guided_quiz_card_${question.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Q${qIdx + 1}. ${question.question}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.inkPrimary
                            )
                            question.options.forEachIndexed { optIdx, optText ->
                                val isChosen = chosen == optIdx
                                val isCorrectOpt = optIdx == question.correctIndex
                                val hasAnswered = chosen != null
                                val borderColor = when {
                                    !hasAnswered -> palette.hairline
                                    isCorrectOpt -> EmeraldSafe
                                    isChosen -> CrimsonSos
                                    else -> palette.hairline
                                }
                                val bgColor = when {
                                    !hasAnswered -> Color.Transparent
                                    isCorrectOpt -> EmeraldSafe.copy(alpha = 0.16f)
                                    isChosen -> CrimsonSos.copy(alpha = 0.16f)
                                    else -> Color.Transparent
                                }
                                Surface(
                                    onClick = { selectedAnswers[question.id] = optIdx },
                                    shape = RoundedCornerShape(10.dp),
                                    color = bgColor,
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_option_${question.id}_$optIdx")
                                ) {
                                    Text(
                                        text = optText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            AnimatedVisibility(visible = chosen != null && question.explanation.isNotBlank()) {
                                val isRight = chosen == question.correctIndex
                                Text(
                                    text = "${if (isRight) "Correct! " else "Review: "}${question.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isRight) EmeraldSafe else palette.accent,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LearningStepItem(step: com.example.data.ai.LearningStep) {
    val palette = EclipseTheme.palette
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardColor,
        border = BorderStroke(1.dp, palette.hairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${step.stepNumber}. ${step.heading}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.glow
            )
            Text(
                text = step.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkPrimary
            )
            if (step.takeaway.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.geminiBlueAction.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Takeaway: ${step.takeaway}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.glow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
