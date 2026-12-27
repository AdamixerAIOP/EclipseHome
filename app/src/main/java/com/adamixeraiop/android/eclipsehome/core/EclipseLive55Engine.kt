@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerMessage
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Beta 1.1.3-Beta configuration for Eclipse AI 5.5 Live (Ultra-only).
 * Uses the user-requested model identifiers by default with explicit, user-triggered
 * preview endpoint switches (never silent fallbacks or mocked responses).
 */
data class EclipseLive55ModelConfig(
    val reasoningModel: String = EclipsePlanLimits.LIVE_5_5_REASONING_MODEL,
    val ttsModel: String = EclipsePlanLimits.LIVE_5_5_TTS_MODEL,
    val transcribeModel: String = EclipsePlanLimits.LIVE_5_5_TRANSCRIBE_MODEL,
    val voiceName: String = "Puck"
)

sealed interface EclipseLive55State {
    data object Idle : EclipseLive55State
    data object Connecting : EclipseLive55State
    data class Listening(
        val partialTranscript: String = "",
        val amplitude: Float = 0f
    ) : EclipseLive55State
    data object Transcribing : EclipseLive55State
    data class Thinking(val partialText: String = "") : EclipseLive55State
    data class Speaking(val text: String) : EclipseLive55State
    data class PermissionDenied(
        val permanentlyDenied: Boolean,
        val message: String
    ) : EclipseLive55State
    data class Error(
        val message: String,
        val modelId: String,
        val suggestedFallbackModel: String? = null
    ) : EclipseLive55State
}

internal object EclipseLiveAudioCodec {
    const val CAPTURE_SAMPLE_RATE_HZ = 16_000
    const val DEFAULT_TTS_SAMPLE_RATE_HZ = 24_000
    private val RATE_REGEX = Regex("""rate=(\d+)""", RegexOption.IGNORE_CASE)

    /**
     * Parses a sample rate from a MIME type such as `audio/pcm;rate=24000` or `audio/L16;rate=16000`.
     */
    fun parseSampleRate(mimeType: String?, fallback: Int = DEFAULT_TTS_SAMPLE_RATE_HZ): Int {
        if (mimeType.isNullOrBlank()) return fallback
        return RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 8_000..48_000 } ?: fallback
    }

    /**
     * Computes a normalized RMS amplitude (0f..1f) for signed 16-bit little-endian PCM samples.
     */
    fun computePcm16Amplitude(pcmBytes: ByteArray, length: Int = pcmBytes.size): Float {
        val sampleCount = (length.coerceAtMost(pcmBytes.size)) / 2
        if (sampleCount <= 0) return 0f
        var sumSquares = 0.0
        var i = 0
        while (i + 1 < sampleCount * 2) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = (hi shl 8) or lo
            val normalized = sample / 32768.0
            sumSquares += normalized * normalized
            i += 2
        }
        val rms = sqrt(sumSquares / sampleCount).toFloat()
        return (rms * 3.5f).coerceIn(0f, 1f)
    }

    /**
     * Wraps raw mono 16-bit little-endian PCM bytes in a standard 44-byte RIFF/WAVE header.
     */
    fun pcm16ToWav(pcmBytes: ByteArray, sampleRateHz: Int = CAPTURE_SAMPLE_RATE_HZ): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRateHz * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmBytes.size
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(channels.toShort())
            putInt(sampleRateHz)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        return ByteArray(header.size + dataSize).apply {
            System.arraycopy(header, 0, this, 0, header.size)
            System.arraycopy(pcmBytes, 0, this, header.size, dataSize)
        }
    }

    /**
     * Extracts raw PCM bytes and sample rate if the payload is a RIFF/WAVE container;
     * otherwise returns the bytes untouched with the MIME-derived sample rate.
     */
    fun extractPcmAndRate(audioBytes: ByteArray, mimeType: String?): Pair<ByteArray, Int> {
        val fallbackRate = parseSampleRate(mimeType, DEFAULT_TTS_SAMPLE_RATE_HZ)
        if (audioBytes.size > 44 &&
            audioBytes[0] == 'R'.code.toByte() &&
            audioBytes[1] == 'I'.code.toByte() &&
            audioBytes[2] == 'F'.code.toByte() &&
            audioBytes[3] == 'F'.code.toByte() &&
            audioBytes[8] == 'W'.code.toByte() &&
            audioBytes[9] == 'A'.code.toByte() &&
            audioBytes[10] == 'V'.code.toByte() &&
            audioBytes[11] == 'E'.code.toByte()
        ) {
            val buf = ByteBuffer.wrap(audioBytes).order(ByteOrder.LITTLE_ENDIAN)
            val rate = buf.getInt(24).takeIf { it in 8_000..48_000 } ?: fallbackRate
            // Walk chunks to locate "data"
            var offset = 12
            while (offset + 8 <= audioBytes.size) {
                val id = String(audioBytes, offset, 4, Charsets.US_ASCII)
                val size = buf.getInt(offset + 4).coerceAtLeast(0)
                val dataStart = offset + 8
                if (id == "data" && dataStart <= audioBytes.size) {
                    val end = (dataStart + size).coerceAtMost(audioBytes.size)
                    return audioBytes.copyOfRange(dataStart, end) to rate
                }
                offset = dataStart + size + (size and 1)
            }
            return audioBytes.copyOfRange(44, audioBytes.size) to rate
        }
        return audioBytes to fallbackRate
    }

    fun isModelUnavailableError(message: String?): Boolean {
        val lower = message.orEmpty().lowercase()
        return "not found" in lower ||
            "404" in lower ||
            "unsupported" in lower ||
            "invalid model" in lower ||
            "unknown model" in lower ||
            ("model" in lower && ("not available" in lower || "does not exist" in lower || "not supported" in lower))
    }

    fun suggestedFallbackFor(modelId: String): String? = when (modelId) {
        EclipsePlanLimits.LIVE_5_5_REASONING_MODEL -> EclipsePlanLimits.LIVE_5_5_PREVIEW_FALLBACK_REASONING_MODEL
        EclipsePlanLimits.LIVE_5_5_TTS_MODEL -> EclipsePlanLimits.LIVE_5_5_PREVIEW_FALLBACK_TTS_MODEL
        else -> null
    }
}

/**
 * Neural speech synthesizer backed by Firebase AI Logic (`gemini-3.8-flash-tts` by default).
 * Plays returned audio bytes via Android [AudioTrack] and surfaces authentic errors without mocking.
 */
class GeminiTtsPlayer {
    private val tag = "GeminiTtsPlayer"

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var stopped = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeAndPlay(
        text: String,
        modelName: String = EclipsePlanLimits.LIVE_5_5_TTS_MODEL,
        voiceName: String = "Puck",
        onStart: () -> Unit = {},
        onComplete: () -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanText = text.replace("*", "").replace("#", "").trim().take(800)
        if (cleanText.isEmpty()) return@withContext Result.success(Unit)
        stopped = false
        try {
            val model = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(voiceName))
                }
            )
            val response = withTimeout(30_000L) {
                model.generateContent(cleanText)
            }
            currentCoroutineContext().ensureActive()
            if (stopped) return@withContext Result.success(Unit)

            val audioPart = response.candidates
                .asSequence()
                .flatMap { it.content.parts.asSequence() }
                .filterIsInstance<InlineDataPart>()
                .firstOrNull { part ->
                    part.inlineData.isNotEmpty() &&
                        (part.mimeType.startsWith("audio/", ignoreCase = true) || part.mimeType.isBlank())
                }
                ?: return@withContext Result.failure(
                    IllegalStateException("TTS model '$modelName' returned no audio stream.")
                )

            val (pcmBytes, sampleRate) = EclipseLiveAudioCodec.extractPcmAndRate(
                audioBytes = audioPart.inlineData,
                mimeType = audioPart.mimeType
            )
            playPcm16(pcmBytes, sampleRate, onStart = onStart, onComplete = onComplete)
            Result.success(Unit)
        } catch (e: TimeoutCancellationException) {
            _isSpeaking.value = false
            Log.e(tag, "TTS generation timed out for $modelName", e)
            Result.failure(IllegalStateException("Speech synthesis ($modelName) timed out. Please retry."))
        } catch (e: CancellationException) {
            stop()
            throw e
        } catch (e: Exception) {
            _isSpeaking.value = false
            Log.e(tag, "TTS generation failed for $modelName", e)
            Result.failure(e)
        }
    }

    internal suspend fun playPcm16(
        pcmBytes: ByteArray,
        sampleRateHz: Int,
        onStart: () -> Unit = {},
        onComplete: () -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        if (pcmBytes.isEmpty() || stopped) return@withContext
        stopTrackOnly()
        val channelMask = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioTrack.getMinBufferSize(sampleRateHz, channelMask, encoding)
            .coerceAtLeast(4096)
        val bufferSize = maxOf(minBuf, minOf(pcmBytes.size, sampleRateHz * 2))

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRateHz)
                    .setEncoding(encoding)
                    .setChannelMask(channelMask)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferSize)
            .build()

        activeTrack = track
        _isSpeaking.value = true
        onStart()
        try {
            track.play()
            var offset = 0
            val chunkSize = 4096
            while (offset < pcmBytes.size && !stopped) {
                currentCoroutineContext().ensureActive()
                val toWrite = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, toWrite)
                if (written <= 0) break
                offset += written
            }
        } finally {
            stopTrackOnly()
            _isSpeaking.value = false
            onComplete()
        }
    }

    fun stop() {
        stopped = true
        stopTrackOnly()
        _isSpeaking.value = false
    }

    private fun stopTrackOnly() {
        val t = activeTrack
        activeTrack = null
        if (t != null) {
            runCatching { t.pause() }
            runCatching { t.flush() }
            runCatching { t.stop() }
            runCatching { t.release() }
        }
    }
}

/**
 * Captures 16 kHz mono PCM16 microphone audio via [AudioRecord] and transcribes it using
 * Firebase AI Logic (`gemini-transcribe-live-1` by default). Enforces `RECORD_AUDIO` permission
 * and reports real RMS amplitude plus authentic backend/permission errors.
 */
class LiveMicTranscriber(private val context: Context) {
    private val tag = "LiveMicTranscriber"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var recording = false

    @Volatile
    private var audioRecord: AudioRecord? = null

    private var captureJob: Job? = null
    private val capturedBuffer = ByteArrayOutputStream()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun startCapture(
        onAmplitude: (Float) -> Unit = {},
        onPcmChunk: ((ByteArray) -> Unit)? = null,
        onError: (String) -> Unit = {}
    ): Boolean {
        if (!hasMicPermission()) {
            onError("Microphone permission is required for live transcription.")
            return false
        }
        stopCaptureInternal(keepBuffer = false)

        val sampleRate = EclipseLiveAudioCodec.CAPTURE_SAMPLE_RATE_HZ
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuf <= 0) {
            onError("Unable to initialize microphone audio buffer on this device.")
            return false
        }
        val bufferSize = maxOf(minBuf * 2, 4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                sampleRate,
                channelConfig,
                encoding,
                bufferSize
            )
        } catch (e: SecurityException) {
            onError("Microphone permission denied.")
            return false
        } catch (e: Exception) {
            Log.e(tag, "AudioRecord creation failed", e)
            onError(e.localizedMessage ?: "Failed to open microphone.")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            onError("Microphone hardware failed to initialize.")
            return false
        }

        synchronized(capturedBuffer) {
            capturedBuffer.reset()
        }
        audioRecord = recorder
        recording = true
        _isRecording.value = true

        captureJob = scope.launch {
            val readBuf = ByteArray(minOf(bufferSize, 3200))
            try {
                recorder.startRecording()
                while (recording) {
                    currentCoroutineContext().ensureActive()
                    val read = recorder.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        val copy = readBuf.copyOf(read)
                        synchronized(capturedBuffer) {
                            // Cap raw capture to ~45 seconds (16k * 2 bytes/s * 45 = 1.44 MB)
                            if (capturedBuffer.size() < 1_440_000) {
                                capturedBuffer.write(copy)
                            }
                        }
                        val amp = EclipseLiveAudioCodec.computePcm16Amplitude(copy, read)
                        _amplitude.value = amp
                        onAmplitude(amp)
                        onPcmChunk?.invoke(copy)
                    } else if (read < 0) {
                        Log.w(tag, "AudioRecord read returned error code $read")
                        break
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(tag, "AudioRecord loop error", e)
                onError(e.localizedMessage ?: "Microphone capture interrupted.")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (audioRecord === recorder) audioRecord = null
                recording = false
                _isRecording.value = false
                _amplitude.value = 0f
            }
        }
        return true
    }

    suspend fun stopAndTranscribe(
        modelName: String = EclipsePlanLimits.LIVE_5_5_TRANSCRIBE_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        val jobToJoin = captureJob
        recording = false
        _isRecording.value = false
        _amplitude.value = 0f
        runCatching { audioRecord?.stop() }
        jobToJoin?.join()
        captureJob = null

        val pcmBytes = synchronized(capturedBuffer) {
            val bytes = capturedBuffer.toByteArray()
            capturedBuffer.reset()
            bytes
        }
        if (pcmBytes.size < 1600) {
            return@withContext Result.failure(
                IllegalStateException("No speech detected. Speak clearly and try again.")
            )
        }
        transcribePcm16(pcmBytes, modelName)
    }

    suspend fun transcribePcm16(
        pcmBytes: ByteArray,
        modelName: String = EclipsePlanLimits.LIVE_5_5_TRANSCRIBE_MODEL
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val wavBytes = EclipseLiveAudioCodec.pcm16ToWav(
                pcmBytes = pcmBytes,
                sampleRateHz = EclipseLiveAudioCodec.CAPTURE_SAMPLE_RATE_HZ
            )
            val model = Firebase.ai.generativeModel(modelName = modelName)
            val prompt = content {
                inlineData(wavBytes, "audio/wav")
                text("Transcribe the spoken audio accurately. Output only the spoken transcript text with no commentary.")
            }
            val response = withTimeout(25_000L) {
                model.generateContent(prompt)
            }
            val transcript = response.text?.trim().orEmpty()
            if (transcript.isBlank()) {
                Result.failure(
                    IllegalStateException("Transcription model '$modelName' returned an empty transcript.")
                )
            } else {
                Result.success(transcript)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(tag, "Live mic transcription timed out ($modelName)", e)
            Result.failure(IllegalStateException("Microphone transcription ($modelName) timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Live mic transcription failed ($modelName)", e)
            Result.failure(e)
        }
    }

    fun cancel() {
        stopCaptureInternal(keepBuffer = false)
    }

    private fun stopCaptureInternal(keepBuffer: Boolean) {
        recording = false
        captureJob?.cancel()
        captureJob = null
        val rec = audioRecord
        audioRecord = null
        if (rec != null) {
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        if (!keepBuffer) {
            synchronized(capturedBuffer) {
                capturedBuffer.reset()
            }
        }
        _isRecording.value = false
        _amplitude.value = 0f
    }
}

/**
 * Coordinates an authentic Firebase AI Logic Live session for Eclipse AI 5.5 Live
 * (`gemini-live-1` live session, `gemini-3.8-flash-tts` speech synthesis,
 * and `gemini-transcribe-live-1` microphone transcription).
 */
class EclipseLive55SessionManager(
    private val context: Context
) {
    private val tag = "EclipseLive55Session"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val ttsPlayer = GeminiTtsPlayer()
    val micTranscriber = LiveMicTranscriber(context)

    private var liveSession: LiveSession? = null
    private var receiveJob: Job? = null

    private val _state = MutableStateFlow<EclipseLive55State>(EclipseLive55State.Idle)
    val state: StateFlow<EclipseLive55State> = _state.asStateFlow()

    private val _config = MutableStateFlow(EclipseLive55ModelConfig())
    val config: StateFlow<EclipseLive55ModelConfig> = _config.asStateFlow()

    fun updateConfig(update: (EclipseLive55ModelConfig) -> EclipseLive55ModelConfig) {
        _config.value = update(_config.value)
    }

    fun switchReasoningModel(modelId: String) {
        _config.value = _config.value.copy(reasoningModel = modelId)
        if (_state.value is EclipseLive55State.Error) {
            _state.value = EclipseLive55State.Idle
        }
    }

    fun switchTtsModel(modelId: String) {
        _config.value = _config.value.copy(ttsModel = modelId)
        if (_state.value is EclipseLive55State.Error) {
            _state.value = EclipseLive55State.Idle
        }
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun connectLiveSession(
        systemPrompt: String = "You are Eclipse AI 5.5 Live inside EclipseHome. Answer clearly and concisely in a natural spoken voice.",
        onInputTranscript: (String) -> Unit = {},
        onOutputText: (String) -> Unit = {},
        onTurnComplete: (String) -> Unit = {},
        onError: (EclipseLive55State.Error) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val modelId = _config.value.reasoningModel
        _state.value = EclipseLive55State.Connecting
        try {
            disconnectLiveSession()
            val liveModel = Firebase.ai.liveModel(
                modelName = modelId,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(_config.value.voiceName))
                    inputAudioTranscription = AudioTranscriptionConfig()
                    outputAudioTranscription = AudioTranscriptionConfig()
                },
                systemInstruction = content { text(systemPrompt) }
            )
            val session = withTimeout(20_000L) { liveModel.connect() }
            liveSession = session
            _state.value = EclipseLive55State.Listening()

            receiveJob = scope.launch {
                val replyBuffer = StringBuilder()
                val audioBuffer = ByteArrayOutputStream()
                try {
                    session.receive().collect { message: LiveServerMessage ->
                        if (message is LiveServerContent) {
                            message.inputTranscription?.text?.takeIf { it.isNotBlank() }?.let { inText ->
                                _state.value = EclipseLive55State.Listening(
                                    partialTranscript = inText,
                                    amplitude = micTranscriber.amplitude.value
                                )
                                onInputTranscript(inText)
                            }
                            message.outputTranscription?.text?.takeIf { it.isNotBlank() }?.let { outText ->
                                replyBuffer.append(outText)
                                _state.value = EclipseLive55State.Thinking(replyBuffer.toString())
                                onOutputText(replyBuffer.toString())
                            }
                            message.content?.parts?.forEach { part ->
                                when (part) {
                                    is TextPart -> if (part.text.isNotBlank()) {
                                        replyBuffer.append(part.text)
                                        onOutputText(replyBuffer.toString())
                                    }
                                    is InlineDataPart -> if (part.mimeType.startsWith("audio/", ignoreCase = true)) {
                                        audioBuffer.write(part.inlineData)
                                    }
                                    else -> Unit
                                }
                            }
                            if (message.interrupted) {
                                ttsPlayer.stop()
                                audioBuffer.reset()
                            }
                            if (message.turnComplete) {
                                val fullReply = replyBuffer.toString().trim()
                                replyBuffer.clear()
                                val audioBytes = audioBuffer.toByteArray()
                                audioBuffer.reset()
                                if (audioBytes.isNotEmpty()) {
                                    _state.value = EclipseLive55State.Speaking(fullReply)
                                    ttsPlayer.playPcm16(
                                        pcmBytes = audioBytes,
                                        sampleRateHz = EclipseLiveAudioCodec.DEFAULT_TTS_SAMPLE_RATE_HZ
                                    )
                                }
                                onTurnComplete(fullReply)
                                _state.value = EclipseLive55State.Listening()
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val msg = e.localizedMessage ?: "Live session ($modelId) disconnected."
                    val err = EclipseLive55State.Error(
                        message = msg,
                        modelId = modelId,
                        suggestedFallbackModel = if (EclipseLiveAudioCodec.isModelUnavailableError(msg)) {
                            EclipseLiveAudioCodec.suggestedFallbackFor(modelId)
                        } else null
                    )
                    _state.value = err
                    onError(err)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Could not connect to $modelId."
            val err = EclipseLive55State.Error(
                message = msg,
                modelId = modelId,
                suggestedFallbackModel = if (EclipseLiveAudioCodec.isModelUnavailableError(msg)) {
                    EclipseLiveAudioCodec.suggestedFallbackFor(modelId)
                } else null
            )
            _state.value = err
            onError(err)
            Result.failure(e)
        }
    }

    suspend fun streamAudioChunk(pcmBytes: ByteArray) {
        val session = liveSession ?: return
        if (!session.isClosed()) {
            runCatching {
                session.sendAudioRealtime(
                    InlineData(pcmBytes, "audio/pcm;rate=${EclipseLiveAudioCodec.CAPTURE_SAMPLE_RATE_HZ}")
                )
            }
        }
    }

    suspend fun streamVideoFrame(bitmap: Bitmap) {
        val session = liveSession ?: return
        if (!session.isClosed()) {
            val jpeg = ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
                out.toByteArray()
            }
            runCatching {
                session.sendVideoRealtime(InlineData(jpeg, "image/jpeg"))
            }
        }
    }

    suspend fun speakReply(
        replyText: String,
        onStart: () -> Unit = {},
        onComplete: () -> Unit = {}
    ): Result<Unit> {
        val ttsModel = _config.value.ttsModel
        _state.value = EclipseLive55State.Speaking(replyText)
        val result = ttsPlayer.synthesizeAndPlay(
            text = replyText,
            modelName = ttsModel,
            voiceName = _config.value.voiceName,
            onStart = onStart,
            onComplete = onComplete
        )
        result.onFailure { e ->
            val msg = e.localizedMessage ?: "Voice output ($ttsModel) failed."
            _state.value = EclipseLive55State.Error(
                message = msg,
                modelId = ttsModel,
                suggestedFallbackModel = if (EclipseLiveAudioCodec.isModelUnavailableError(msg)) {
                    EclipseLiveAudioCodec.suggestedFallbackFor(ttsModel)
                } else null
            )
        }.onSuccess {
            if (_state.value is EclipseLive55State.Speaking) {
                _state.value = EclipseLive55State.Idle
            }
        }
        return result
    }

    fun interruptSpeaking() {
        ttsPlayer.stop()
        if (_state.value is EclipseLive55State.Speaking) {
            _state.value = EclipseLive55State.Idle
        }
    }

    fun disconnectLiveSession() {
        receiveJob?.cancel()
        receiveJob = null
        val session = liveSession
        liveSession = null
        if (session != null) {
            scope.launch {
                runCatching { session.stopReceiving() }
                runCatching { session.close() }
            }
        }
    }

    fun releaseAll() {
        micTranscriber.cancel()
        ttsPlayer.stop()
        disconnectLiveSession()
        _state.value = EclipseLive55State.Idle
    }
}
