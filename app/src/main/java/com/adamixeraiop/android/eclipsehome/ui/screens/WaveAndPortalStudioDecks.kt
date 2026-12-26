package com.adamixeraiop.android.eclipsehome.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import com.adamixeraiop.android.eclipsehome.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.ui.theme.CrimsonSos
import com.adamixeraiop.android.eclipsehome.ui.theme.EclipseTheme
import com.adamixeraiop.android.eclipsehome.ui.theme.EmeraldSafe
import com.adamixeraiop.android.eclipsehome.ui.theme.ObsidianVoid
import com.adamixeraiop.android.eclipsehome.ui.theme.WhitePure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

private val WaveTealAccent = Color(0xFF14B8A6)
private val PortalVioletAccent = Color(0xFFA855F7)

private object AiModelLogoCache {
    private val cache = LruCache<Long, ImageBitmap>(24)

    private fun key(resId: Int, targetMaxPx: Int): Long =
        (resId.toLong() shl 32) or (targetMaxPx.toLong() and 0xFFFFFFFFL)

    fun get(resId: Int, targetMaxPx: Int): ImageBitmap? =
        cache.get(key(resId, targetMaxPx))

    fun put(resId: Int, targetMaxPx: Int, bitmap: ImageBitmap) {
        cache.put(key(resId, targetMaxPx), bitmap)
    }
}

private fun decodeDownsampledLogo(
    resources: android.content.res.Resources,
    resId: Int,
    targetMaxPx: Int
): ImageBitmap? = runCatching {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(resources, resId, boundsOpts)
    val rawWidth = boundsOpts.outWidth
    val rawHeight = boundsOpts.outHeight
    var sampleSize = 1
    if (rawWidth > 0 && rawHeight > 0) {
        while (rawWidth / (sampleSize * 2) >= targetMaxPx &&
            rawHeight / (sampleSize * 2) >= targetMaxPx
        ) {
            sampleSize *= 2
        }
    } else {
        sampleSize = if (targetMaxPx <= 256) 4 else 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    BitmapFactory.decodeResource(resources, resId, decodeOpts)?.asImageBitmap()
}.getOrNull()

@Composable
fun AiModelLogoAvatar(
    model: EclipseAiModel,
    size: Dp = 32.dp,
    showBorder: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val palette = EclipseTheme.palette
    val corner = (size.value * 0.28f).dp
    val shape = remember(corner) { RoundedCornerShape(corner) }
    val targetMaxPx = remember(size, density) {
        val px = with(density) { size.toPx() }.roundToInt()
        when {
            px <= 160 -> 192
            px <= 256 -> 256
            else -> 512
        }
    }
    val cached = remember(model.logoRes, targetMaxPx) {
        AiModelLogoCache.get(model.logoRes, targetMaxPx)
    }
    val loadedEntry by produceState<Pair<Long, ImageBitmap>?>(
        initialValue = cached?.let { (model.logoRes.toLong() shl 32 or targetMaxPx.toLong()) to it },
        key1 = model.logoRes,
        key2 = targetMaxPx
    ) {
        val entryKey = model.logoRes.toLong() shl 32 or targetMaxPx.toLong()
        if (cached != null) {
            value = entryKey to cached
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            decodeDownsampledLogo(context.resources, model.logoRes, targetMaxPx)
        }
        if (decoded != null) {
            AiModelLogoCache.put(model.logoRes, targetMaxPx, decoded)
            value = entryKey to decoded
        }
    }
    val currentKey = model.logoRes.toLong() shl 32 or targetMaxPx.toLong()
    val logoBitmap = cached ?: loadedEntry?.takeIf { it.first == currentKey }?.second
    val avatarModifier = modifier
        .size(size)
        .clip(shape)
        .background(if (logoBitmap != null) Color.Black else palette.cardHighlightedColor)
        .then(
            if (showBorder) {
                Modifier.border(0.8.dp, palette.hairline, shape)
            } else Modifier
        )

    val bitmap = logoBitmap
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "${model.displayName} logo",
            contentScale = ContentScale.Crop,
            modifier = avatarModifier
        )
    } else {
        Box(
            modifier = avatarModifier.semantics {
                contentDescription = "${model.displayName} logo"
            }
        )
    }
}

@Composable
fun WaveAudioStudioDeck(
    onPickAudioFile: () -> Unit,
    onAttachRecordedAudio: (File, String) -> Unit,
    onUsePrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure

    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recordedFile by remember { mutableStateOf<File?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var micPermissionFeedback by remember { mutableStateOf<com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState>(com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    fun buildWaveRecorder(
        audioSource: Int,
        outputFormat: Int,
        audioEncoder: Int,
        bitRate: Int,
        sampleRate: Int,
        outFile: File
    ): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            recorder.setAudioSource(audioSource)
            recorder.setOutputFormat(outputFormat)
            recorder.setAudioEncoder(audioEncoder)
            recorder.setAudioEncodingBitRate(bitRate)
            recorder.setAudioSamplingRate(sampleRate)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            recorder
        } catch (err: Throwable) {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
            runCatching { outFile.delete() }
            throw err
        }
    }

    fun stopRecordingSafely(attach: Boolean) {
        val recorder = activeRecorder
        activeRecorder = null
        val stoppedCleanly = recorder != null && runCatching { recorder.stop() }.isSuccess
        if (recorder != null) {
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }
        isRecording = false
        val file = recordedFile
        if (attach && stoppedCleanly && file != null && file.exists() && file.length() > 0L) {
            statusMessage = "Recorded ${recordSeconds.coerceAtLeast(1)}s clip ready"
            onAttachRecordedAudio(file, "Wave Clip ${recordSeconds.coerceAtLeast(1)}s.${file.extension}")
        } else if (attach) {
            runCatching { file?.delete() }
            recordedFile = null
            statusMessage = "Recording too short. Hold/record for at least 1 second."
        }
    }

    fun startRecording() {
        micPermissionFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle
        // Release any stale recorder handle before opening the microphone again.
        activeRecorder?.let { stale ->
            runCatching { stale.reset() }
            runCatching { stale.release() }
            activeRecorder = null
        }

        val timestamp = System.currentTimeMillis()
        val profiles = listOf(
            Triple(
                "m4a",
                intArrayOf(MediaRecorder.AudioSource.MIC, MediaRecorder.OutputFormat.MPEG_4, MediaRecorder.AudioEncoder.AAC),
                intArrayOf(128_000, 44_100)
            ),
            Triple(
                "m4a",
                intArrayOf(MediaRecorder.AudioSource.DEFAULT, MediaRecorder.OutputFormat.MPEG_4, MediaRecorder.AudioEncoder.AAC),
                intArrayOf(64_000, 16_000)
            ),
            Triple(
                "3gp",
                intArrayOf(MediaRecorder.AudioSource.DEFAULT, MediaRecorder.OutputFormat.THREE_GPP, MediaRecorder.AudioEncoder.AMR_NB),
                intArrayOf(12_200, 8_000)
            )
        )

        var lastError: Throwable? = null
        for ((ext, cfg, rates) in profiles) {
            val outFile = File(context.cacheDir, "wave_clip_$timestamp.$ext")
            val started = runCatching {
                buildWaveRecorder(
                    audioSource = cfg[0],
                    outputFormat = cfg[1],
                    audioEncoder = cfg[2],
                    bitRate = rates[0],
                    sampleRate = rates[1],
                    outFile = outFile
                )
            }
            val recorder = started.getOrNull()
            if (recorder != null) {
                recordedFile = outFile
                activeRecorder = recorder
                recordSeconds = 0
                isRecording = true
                statusMessage = "Recording… tap Stop when finished"
                return
            }
            lastError = started.exceptionOrNull()
        }

        isRecording = false
        statusMessage = "Microphone unavailable: ${lastError?.localizedMessage ?: "check audio device"}"
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle
            startRecording()
        } else {
            val permanent = com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory.isPermanentlyDenied(
                com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory.findActivity(context),
                Manifest.permission.RECORD_AUDIO
            )
            val msg = if (permanent) {
                "Microphone access is blocked. Open Settings to enable recording."
            } else {
                "Allow microphone permission to record audio clips."
            }
            micPermissionFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.PermissionDenied(
                permanentlyDenied = permanent,
                message = msg
            )
            statusMessage = msg
        }
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            recordSeconds += 1
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.release() }
            runCatching { activePlayer?.release() }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardColor,
        border = BorderStroke(1.dp, WaveTealAccent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wave_studio_deck")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AiModelLogoAvatar(model = EclipseAiModel.WAVE_3_7, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Eclipse AI 3.7 Wave Studio",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Audio & music editing",
                        style = MaterialTheme.typography.labelSmall,
                        color = WaveTealAccent
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = WaveTealAccent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "WAV + Mic",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = WaveTealAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (isRecording) {
                            stopRecordingSafely(attach = true)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) startRecording()
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) CrimsonSos else WaveTealAccent,
                        contentColor = if (isRecording) WhitePure else ctaTextColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wave_record_btn")
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isRecording) "Stop recording" else "Record audio",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isRecording) "Stop (${recordSeconds}s)" else "Record Clip",
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = onPickAudioFile,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("wave_pick_audio_btn")
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = "Pick audio file", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import Audio", maxLines = 1)
                }
            }

            val clip = recordedFile
            if (clip != null && clip.exists() && !isRecording) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.cardHighlightedColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        runCatching { activePlayer?.stop(); activePlayer?.release() }
                                        activePlayer = null
                                        isPlaying = false
                                    } else {
                                        runCatching {
                                            val mp = MediaPlayer().apply {
                                                setDataSource(clip.absolutePath)
                                                prepare()
                                                setOnCompletionListener {
                                                    isPlaying = false
                                                    it.release()
                                                    activePlayer = null
                                                }
                                                start()
                                            }
                                            activePlayer = mp
                                            isPlaying = true
                                        }.onFailure { statusMessage = "Could not play recording." }
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause recording" else "Play recording",
                                    tint = WaveTealAccent
                                )
                            }
                            Text(
                                text = "Recorded clip (${recordSeconds}s) attached",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                runCatching { activePlayer?.release() }
                                activePlayer = null
                                isPlaying = false
                                recordedFile = null
                                statusMessage = null
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear recording", tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (micPermissionFeedback is com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.PermissionDenied) {
                com.adamixeraiop.android.eclipsehome.ui.components.VoiceCaptureFeedbackPill(
                    state = micPermissionFeedback,
                    onStopListening = {},
                    onRetryPermission = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onOpenSettings = { com.adamixeraiop.android.eclipsehome.core.SafeSpeechRecognizerFactory.openAppSettings(context) },
                    onOpenSystemDialog = {},
                    onDismiss = { micPermissionFeedback = com.adamixeraiop.android.eclipsehome.core.VoiceCaptureState.Idle }
                )
            } else {
                statusMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Compose Lo-Fi" to "Compose a calm midnight lo-fi WAV track at 82 BPM with warm Rhodes chords and rain ambiance.",
                    "Vocal EQ" to "Give exact EQ, compression, and de-essing settings to polish a mobile voice recording for podcasts.",
                    "Synthwave Loop" to "Synthesize a 112 BPM retro synthwave WAV beat with shimmering arpeggios and punchy bass.",
                    "Master Mix" to "Create a step-by-step mastering chain with LUFS loudness target, stereo width, and gentle limiter settings."
                ).forEach { (label, prompt) ->
                    FilterChip(
                        selected = false,
                        onClick = { onUsePrompt(prompt) },
                        leadingIcon = {
                            Icon(
                                imageVector = if ("Compose" in label || "Loop" in label) Icons.Rounded.MusicNote else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("wave_chip_${label.lowercase().replace(' ', '_')}")
                    )
                }
            }
        }
    }
}

@Composable
fun PortalVisualStudioDeck(
    attachments: List<AttachedAiFile>,
    onLaunchCamera: () -> Unit,
    onPickPhoto: () -> Unit,
    onAttachEditedBitmap: (Bitmap, String) -> Unit,
    onUsePrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = EclipseTheme.palette
    val ctaTextColor = if (palette.isDark) ObsidianVoid else WhitePure
    var showPhotoEditor by remember { mutableStateOf(false) }

    val latestImage = remember(attachments) {
        attachments.lastOrNull { it.imageBytes != null }?.imageBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardColor,
        border = BorderStroke(1.dp, PortalVioletAccent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("portal_studio_deck")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AiModelLogoAvatar(model = EclipseAiModel.PORTAL_3_9, size = 38.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Eclipse AI 3.9 Portal Studio",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Create AI SVG art, camera coach & edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = PortalVioletAccent
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLaunchCamera,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PortalVioletAccent,
                        contentColor = ctaTextColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("portal_camera_btn")
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Take Photo", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Camera", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("portal_pick_photo_btn")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Pick Photo", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Photos", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { if (latestImage != null) showPhotoEditor = true else onPickPhoto() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("portal_edit_photo_btn")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Edit Photo", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Coach Shot" to "Coach me on framing, lighting angle, exposure, and ISO to take a perfect picture of this scene.",
                    "Edit Recipe" to "Analyze the attached photo and recommend exact brightness, contrast, saturation, and warmth edits.",
                    "Create SVG Art" to "Create a sleek vector SVG illustration of a futuristic cosmic eclipse over a calm alpine lake.",
                    "Portrait Tips" to "Give me 5 quick tips to capture crisp, DSLR-style portraits on my phone camera."
                ).forEach { (label, prompt) ->
                    FilterChip(
                        selected = false,
                        onClick = { onUsePrompt(prompt) },
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("portal_chip_${label.lowercase().replace(' ', '_')}")
                    )
                }
            }
        }
    }

    if (showPhotoEditor && latestImage != null) {
        PortalPhotoEditorDialog(
            source = latestImage,
            onApplyAndAttach = { edited ->
                onAttachEditedBitmap(edited, "Portal Edit ${System.currentTimeMillis() % 10000}.jpg")
                showPhotoEditor = false
            },
            onDismiss = { showPhotoEditor = false }
        )
    }
}

@Composable
private fun PortalPhotoEditorDialog(
    source: Bitmap,
    onApplyAndAttach: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = EclipseTheme.palette
    var brightness by remember { mutableFloatStateOf(0f) } // -80..80
    var contrast by remember { mutableFloatStateOf(1f) } // 0.5..1.8
    var saturation by remember { mutableFloatStateOf(1f) } // 0..2.0
    var warmth by remember { mutableFloatStateOf(0f) } // -40..40

    val previewBitmap = remember(source, brightness, contrast, saturation, warmth) {
        applyColorAdjustments(source, brightness, contrast, saturation, warmth)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.sheetSurface,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Portal Photo Editor",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close editor", tint = palette.inkSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Edited photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black)
                )
                EditorSliderRow("Brightness", brightness, -80f..80f, String.format(Locale.US, "%+.0f", brightness)) { brightness = it }
                EditorSliderRow("Contrast", contrast, 0.5f..1.8f, String.format(Locale.US, "%.2fx", contrast)) { contrast = it }
                EditorSliderRow("Saturation", saturation, 0f..2.0f, String.format(Locale.US, "%.2fx", saturation)) { saturation = it }
                EditorSliderRow("Warmth", warmth, -40f..40f, String.format(Locale.US, "%+.0f", warmth)) { warmth = it }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            brightness = 0f
                            contrast = 1f
                            saturation = 1f
                            warmth = 0f
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val stamped = com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
                                    .applyWatermarkToBitmapIfEnabled(
                                        bitmap = previewBitmap,
                                        enabled = com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
                                            .isWatermarkEnabled(context)
                                    )
                                val outFile = File(context.cacheDir, "portal_edit_${System.currentTimeMillis()}.jpg")
                                FileOutputStream(outFile).use { fos ->
                                    stamped.compress(Bitmap.CompressFormat.JPEG, 92, fos)
                                }
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/jpeg"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share Edited Photo"))
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val stamped = com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
                        .applyWatermarkToBitmapIfEnabled(
                            bitmap = previewBitmap,
                            enabled = com.adamixeraiop.android.eclipsehome.core.MediaWatermarkHelper
                                .isWatermarkEnabled(context)
                        )
                    onApplyAndAttach(stamped)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PortalVioletAccent, contentColor = WhitePure),
                modifier = Modifier.heightIn(min = 48.dp).testTag("portal_editor_attach_btn")
            ) {
                Text("Attach Edited")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = palette.inkSecondary)
            }
        }
    )
}

@Composable
private fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    formatted: String,
    onChange: (Float) -> Unit
) {
    val palette = EclipseTheme.palette
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
            Text(formatted, style = MaterialTheme.typography.labelSmall, color = PortalVioletAccent)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

private fun applyColorAdjustments(
    source: Bitmap,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float
): Bitmap {
    val safeW = source.width.coerceAtLeast(1)
    val safeH = source.height.coerceAtLeast(1)
    val scale = if (maxOf(safeW, safeH) > 960) 960f / maxOf(safeW, safeH).toFloat() else 1f
    val dstW = (safeW * scale).toInt().coerceAtLeast(1)
    val dstH = (safeH * scale).toInt().coerceAtLeast(1)
    val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)

    val satMatrix = ColorMatrix().apply { setSaturation(saturation) }
    val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
    val toneMatrix = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate + warmth,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate - warmth,
            0f, 0f, 0f, 1f, 0f
        )
    )
    satMatrix.postConcat(toneMatrix)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(satMatrix)
    }
    val scaled = if (scale < 1f) Bitmap.createScaledBitmap(source, dstW, dstH, true) else source
    canvas.drawBitmap(scaled, 0f, 0f, paint)
    return out
}
