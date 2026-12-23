package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.media.MediaPlayer
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

@Serializable
data class SynthNote(
    val freqHz: Double,
    val beats: Double = 0.5,
    val voice: String = "lead"
)

@Serializable
data class UraniumMusicComposition(
    val title: String,
    val genre: String,
    val keySignature: String,
    val bpm: Int = 110,
    val description: String = "",
    val lyricsOrScore: String = "",
    val notes: List<SynthNote> = emptyList()
)

object UraniumAudioSynth {

    private const val SAMPLE_RATE = 44100

    fun synthesizeWavFile(
        context: Context,
        composition: UraniumMusicComposition,
        fileId: String
    ): File {
        val safeBpm = composition.bpm.coerceIn(60, 180)
        val beatSec = 60.0 / safeBpm
        val notes = if (composition.notes.isNotEmpty()) {
            composition.notes.take(64)
        } else {
            defaultArpeggioNotes()
        }

        val totalSeconds = notes.sumOf { it.beats.coerceIn(0.25, 4.0) * beatSec }.coerceIn(8.0, 32.0)
        val totalSamples = (totalSeconds * SAMPLE_RATE).toInt()
        val mix = DoubleArray(totalSamples)

        // Subtle rhythmic pulse (kick + crisp off-beat hi-hat) aligned to BPM
        val beatSamples = (beatSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var beatCursor = 0
        var beatNumber = 0
        while (beatCursor < totalSamples) {
            val isDownbeat = beatNumber % 2 == 0
            if (isDownbeat) {
                val kickLen = minOf((0.18 * SAMPLE_RATE).toInt(), totalSamples - beatCursor)
                for (i in 0 until kickLen) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 48.0 + 95.0 * exp(-28.0 * t)
                    val kickEnv = exp(-14.0 * t)
                    mix[beatCursor + i] += sin(2.0 * PI * freq * t) * kickEnv * 0.28
                }
            }
            val hatOffset = beatCursor + (beatSamples / 2)
            if (hatOffset < totalSamples) {
                val hatLen = minOf((0.045 * SAMPLE_RATE).toInt(), totalSamples - hatOffset)
                var noiseSeed = (beatNumber + 1) * 1103515245
                for (i in 0 until hatLen) {
                    noiseSeed = noiseSeed * 1664525 + 1013904223
                    val white = ((noiseSeed ushr 16) and 0x7FFF) / 16384.0 - 1.0
                    val hatEnv = exp(-75.0 * (i.toDouble() / SAMPLE_RATE))
                    mix[hatOffset + i] += white * hatEnv * 0.08
                }
            }
            beatCursor += beatSamples
            beatNumber++
        }

        // Polyphonic synthesis across pads, basslines, and detuned leads
        var cursorSamples = 0
        var noteIndex = 0
        while (cursorSamples < totalSamples) {
            val note = notes[noteIndex % notes.size]
            val noteDurationSec = note.beats.coerceIn(0.25, 4.0) * beatSec
            val noteSamples = (noteDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val freq = note.freqHz.coerceIn(55.0, 1760.0)
            val isBass = note.voice.equals("bass", ignoreCase = true)
            val isPad = note.voice.equals("pad", ignoreCase = true)

            for (i in 0 until noteSamples) {
                val idx = cursorSamples + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / SAMPLE_RATE
                val progress = i.toDouble() / noteSamples
                val attack = (t / if (isPad) 0.06 else 0.015).coerceAtMost(1.0)
                val decay = when {
                    isPad -> (1.0 - progress * 0.35)
                    isBass -> exp(-2.2 * progress)
                    else -> exp(-3.0 * progress)
                }
                val env = attack * decay

                val voiceSignal = when {
                    isBass -> {
                        val sub = sin(2.0 * PI * (freq * 0.5) * t)
                        val warm = 0.55 * sin(2.0 * PI * freq * t)
                        val punch = 0.2 * sin(2.0 * PI * (freq * 2.0) * t) * exp(-10.0 * t)
                        (sub + warm + punch) * 0.42
                    }
                    isPad -> {
                        val root = sin(2.0 * PI * freq * t)
                        val third = 0.45 * sin(2.0 * PI * (freq * 1.25) * t)
                        val fifth = 0.42 * sin(2.0 * PI * (freq * 1.5) * t)
                        val shimmer = 0.25 * sin(2.0 * PI * (freq * 1.004) * t)
                        (root + third + fifth + shimmer) * 0.28
                    }
                    else -> {
                        val lead1 = sin(2.0 * PI * freq * t)
                        val leadDetune = 0.6 * sin(2.0 * PI * (freq * 1.0035) * t)
                        val bellOver = 0.32 * sin(2.0 * PI * (freq * 2.0) * t)
                        val sparkle = 0.14 * sin(2.0 * PI * (freq * 3.0) * t)
                        (lead1 + leadDetune + bellOver + sparkle) * 0.32
                    }
                }
                mix[idx] += voiceSignal * env
            }
            cursorSamples += noteSamples
            noteIndex++
        }

        // Gentle slapback echo for spaciousness
        val delaySamples = (beatSec * 0.75 * SAMPLE_RATE).toInt().coerceIn(2205, SAMPLE_RATE)
        for (i in delaySamples until totalSamples) {
            mix[i] += mix[i - delaySamples] * 0.22
        }

        // Warm soft-clip + normalization
        val peak = mix.maxOfOrNull { abs(it) }?.coerceAtLeast(0.001) ?: 1.0
        val scale = if (peak > 0.90) 0.90 / peak else 1.0
        val pcmBytes = ByteArray(totalSamples * 2)
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in mix) {
            val shaped = tanh(sample * scale * 1.15)
            val s = (shaped * 32000.0).toInt().coerceIn(-32767, 32767).toShort()
            bb.putShort(s)
        }

        val dir = File(context.cacheDir, "uranium_audio").apply { mkdirs() }
        val wavFile = File(dir, "$fileId.wav")
        writeWav(wavFile, pcmBytes, SAMPLE_RATE, channels = 1)
        return wavFile
    }

    /**
     * Synthesizes a 48kHz 16-bit PCM stereo track using Lyria Realtime parameters:
     * 120 BPM tempo, spatial stereo panning, sub-bass, and punchy synth leads.
     */
    fun synthesizeLyriaStereoWav(
        context: Context,
        title: String,
        genre: String,
        bpm: Int = 120,
        notes: List<SynthNote> = emptyList(),
        fileId: String
    ): File {
        val sampleRate = 48000
        val safeBpm = bpm.coerceIn(60, 180)
        val beatSec = 60.0 / safeBpm
        val activeNotes = if (notes.isNotEmpty()) notes.take(64) else defaultArpeggioNotes()

        val totalSeconds = activeNotes.sumOf { it.beats.coerceIn(0.25, 4.0) * beatSec }.coerceIn(8.0, 32.0)
        val totalFrames = (totalSeconds * sampleRate).toInt()
        val mixL = DoubleArray(totalFrames)
        val mixR = DoubleArray(totalFrames)

        // Rhythmic 120 BPM drum bus
        val beatSamples = (beatSec * sampleRate).toInt().coerceAtLeast(1)
        var beatCursor = 0
        var beatNumber = 0
        while (beatCursor < totalFrames) {
            val isDownbeat = beatNumber % 2 == 0
            if (isDownbeat) {
                val kickLen = minOf((0.18 * sampleRate).toInt(), totalFrames - beatCursor)
                for (i in 0 until kickLen) {
                    val t = i.toDouble() / sampleRate
                    val freq = 52.0 + 90.0 * exp(-30.0 * t)
                    val kick = sin(2.0 * PI * freq * t) * exp(-16.0 * t) * 0.32
                    mixL[beatCursor + i] += kick
                    mixR[beatCursor + i] += kick
                }
            }
            val hatOffset = beatCursor + (beatSamples / 2)
            if (hatOffset < totalFrames) {
                val hatLen = minOf((0.045 * sampleRate).toInt(), totalFrames - hatOffset)
                var noiseSeed = (beatNumber + 1) * 1103515245
                for (i in 0 until hatLen) {
                    noiseSeed = noiseSeed * 1664525 + 1013904223
                    val white = ((noiseSeed ushr 16) and 0x7FFF) / 16384.0 - 1.0
                    val hat = white * exp(-80.0 * (i.toDouble() / sampleRate)) * 0.10
                    mixL[hatOffset + i] += hat * 0.8
                    mixR[hatOffset + i] += hat * 1.2 // subtle stereo spread
                }
            }
            beatCursor += beatSamples
            beatNumber++
        }

        // Stereo melodic & harmonic synth voices
        var cursorFrames = 0
        var noteIndex = 0
        while (cursorFrames < totalFrames) {
            val note = activeNotes[noteIndex % activeNotes.size]
            val noteDurationSec = note.beats.coerceIn(0.25, 4.0) * beatSec
            val noteFrames = (noteDurationSec * sampleRate).toInt().coerceAtLeast(1)
            val freq = note.freqHz.coerceIn(55.0, 1760.0)
            val isBass = note.voice.equals("bass", ignoreCase = true)
            val isPad = note.voice.equals("pad", ignoreCase = true)

            for (i in 0 until noteFrames) {
                val idx = cursorFrames + i
                if (idx >= totalFrames) break
                val t = i.toDouble() / sampleRate
                val progress = i.toDouble() / noteFrames
                val env = (1.0 - progress) * (1.0 - exp(-35.0 * t))

                val sampleVal = when {
                    isBass -> {
                        val sub = sin(2.0 * PI * (freq * 0.5) * t) * 0.40
                        val fundamental = sin(2.0 * PI * freq * t) * 0.25
                        (sub + fundamental) * env
                    }
                    isPad -> {
                        val v1 = sin(2.0 * PI * freq * t)
                        val v2 = sin(2.0 * PI * (freq * 1.006) * t)
                        val v3 = sin(2.0 * PI * (freq * 0.994) * t)
                        (v1 + v2 + v3) * 0.12 * env
                    }
                    else -> {
                        val lead1 = sin(2.0 * PI * freq * t)
                        val lead2 = sin(2.0 * PI * (freq * 2.0) * t) * 0.35
                        val leadDetune = sin(2.0 * PI * (freq * 1.008) * t) * 0.20
                        (lead1 + lead2 + leadDetune) * 0.22 * env
                    }
                }

                // Spatial panning: pads wider, leads centered-right, bass centered
                val panL = if (isBass) 0.5 else if (isPad) 0.65 else 0.40
                val panR = if (isBass) 0.5 else if (isPad) 0.35 else 0.60

                mixL[idx] += sampleVal * panL
                mixR[idx] += sampleVal * panR
            }

            cursorFrames += noteFrames
            noteIndex++
        }

        // 16-bit PCM stereo byte buffer
        val pcmBytes = ByteArray(totalFrames * 4) // 2 channels * 2 bytes per sample
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            val left = tanh(mixL[i] * 1.15)
            val right = tanh(mixR[i] * 1.15)
            bb.putShort((left * 32000.0).toInt().coerceIn(-32767, 32767).toShort())
            bb.putShort((right * 32000.0).toInt().coerceIn(-32767, 32767).toShort())
        }

        val dir = File(context.cacheDir, "uranium_audio").apply { mkdirs() }
        val wavFile = File(dir, "$fileId.wav")
        writeWav(wavFile, pcmBytes, sampleRate, channels = 2)
        return wavFile
    }

    private fun writeWav(target: File, pcmData: ByteArray, sampleRate: Int = SAMPLE_RATE, channels: Int = 1) {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * channels * 2
        val blockAlign = channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(16) // 16 bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()

        FileOutputStream(target).use { fos ->
            fos.write(header)
            fos.write(pcmData)
        }
    }

    private fun defaultArpeggioNotes(): List<SynthNote> = listOf(
        SynthNote(261.63, 0.5, "pad"),
        SynthNote(329.63, 0.5, "lead"),
        SynthNote(392.00, 0.5, "lead"),
        SynthNote(523.25, 1.0, "lead"),
        SynthNote(220.00, 0.5, "bass"),
        SynthNote(329.63, 0.5, "lead"),
        SynthNote(392.00, 0.5, "lead"),
        SynthNote(493.88, 1.0, "lead"),
        SynthNote(174.61, 0.5, "bass"),
        SynthNote(261.63, 0.5, "pad"),
        SynthNote(349.23, 0.5, "lead"),
        SynthNote(440.00, 1.0, "lead"),
        SynthNote(196.00, 0.5, "bass"),
        SynthNote(293.66, 0.5, "lead"),
        SynthNote(392.00, 0.5, "lead"),
        SynthNote(523.25, 1.5, "pad")
    )
}

class WavPreviewPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var currentPath: String? = null
    private var cachedDurationMs: Int = 0

    fun togglePlay(
        filePath: String,
        onStateChanged: (playing: Boolean, activePath: String?) -> Unit
    ) {
        if (currentPath == filePath && mediaPlayer != null) {
            val mp = mediaPlayer!!
            if (mp.isPlaying) {
                mp.pause()
                onStateChanged(false, filePath)
            } else {
                mp.start()
                onStateChanged(true, filePath)
            }
            return
        }
        stop()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                cachedDurationMs = duration.coerceAtLeast(1)
                setOnCompletionListener {
                    runCatching { seekTo(0) }
                    onStateChanged(false, filePath)
                }
                start()
            }
            mediaPlayer = mp
            currentPath = filePath
            onStateChanged(true, filePath)
        } catch (_: Exception) {
            stop()
            onStateChanged(false, null)
        }
    }

    fun seekTo(filePath: String, positionMs: Int) {
        if (currentPath == filePath) {
            mediaPlayer?.runCatching {
                seekTo(positionMs.coerceIn(0, cachedDurationMs.coerceAtLeast(1)))
            }
        }
    }

    fun currentPositionMs(): Int = mediaPlayer?.runCatching { currentPosition }?.getOrDefault(0) ?: 0

    fun durationMs(): Int = cachedDurationMs

    fun isPlaying(): Boolean = mediaPlayer?.runCatching { isPlaying }?.getOrDefault(false) ?: false

    fun activeFilePath(): String? = currentPath

    fun stop() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        currentPath = null
        cachedDurationMs = 0
    }
}
