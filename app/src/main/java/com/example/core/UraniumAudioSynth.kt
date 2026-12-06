package com.example.core

import android.content.Context
import android.media.MediaPlayer
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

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
        val safeBpm = composition.bpm.coerceIn(55, 190)
        val beatSec = 60.0 / safeBpm
        val notes = if (composition.notes.isNotEmpty()) {
            composition.notes.take(64)
        } else {
            defaultArpeggioNotes()
        }

        val totalSeconds = notes.sumOf { it.beats.coerceIn(0.2, 4.0) * beatSec }.coerceIn(4.0, 32.0)
        val totalSamples = (totalSeconds * SAMPLE_RATE).toInt()
        val mix = DoubleArray(totalSamples)

        var cursorSamples = 0
        for (note in notes) {
            if (cursorSamples >= totalSamples) break
            val noteDurationSec = note.beats.coerceIn(0.2, 4.0) * beatSec
            val noteSamples = (noteDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val freq = note.freqHz.coerceIn(55.0, 1760.0)
            val isPad = note.voice.equals("pad", ignoreCase = true) || note.voice.equals("bass", ignoreCase = true)

            for (i in 0 until noteSamples) {
                val idx = cursorSamples + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / SAMPLE_RATE
                val progress = i.toDouble() / noteSamples
                val attack = (t / 0.025).coerceAtMost(1.0)
                val decay = if (isPad) {
                    (1.0 - progress * 0.45)
                } else {
                    exp(-3.4 * progress)
                }
                val env = attack * decay

                val fundamental = sin(2.0 * PI * freq * t)
                val harmonic2 = 0.35 * sin(2.0 * PI * (freq * 2.0) * t)
                val harmonic3 = if (isPad) 0.15 * sin(2.0 * PI * (freq * 1.5) * t) else 0.18 * sin(2.0 * PI * (freq * 3.0) * t)
                val sub = if (note.voice.equals("bass", ignoreCase = true)) {
                    0.45 * sin(2.0 * PI * (freq * 0.5) * t)
                } else {
                    0.18 * sin(2.0 * PI * (freq * 0.5) * t)
                }
                mix[idx] += (fundamental + harmonic2 + harmonic3 + sub) * env * 0.34
            }
            cursorSamples += noteSamples
        }

        // Normalize softly to prevent clipping
        val peak = mix.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(0.001) ?: 1.0
        val scale = if (peak > 0.92) 0.92 / peak else 1.0
        val pcmBytes = ByteArray(totalSamples * 2)
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in mix) {
            val s = (sample * scale * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            bb.putShort(s)
        }

        val dir = File(context.cacheDir, "uranium_audio").apply { mkdirs() }
        val wavFile = File(dir, "$fileId.wav")
        writeWav(wavFile, pcmBytes)
        return wavFile
    }

    private fun writeWav(target: File, pcmData: ByteArray) {
        val totalDataLen = pcmData.size + 36
        val byteRate = SAMPLE_RATE * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // mono
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(2) // block align
            putShort(16) // bits per sample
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

    fun togglePlay(
        filePath: String,
        onStateChanged: (playing: Boolean, activePath: String?) -> Unit
    ) {
        if (currentPath == filePath && mediaPlayer?.isPlaying == true) {
            mediaPlayer?.pause()
            onStateChanged(false, filePath)
            return
        }
        stop()
        try {
            val mp = MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                setOnCompletionListener {
                    currentPath = null
                    onStateChanged(false, null)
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

    fun stop() {
        mediaPlayer?.runCatching {
            if (isPlaying) stop()
            release()
        }
        mediaPlayer = null
        currentPath = null
    }
}
