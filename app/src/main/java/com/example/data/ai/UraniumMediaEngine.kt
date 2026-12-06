package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.core.UraniumAudioSynth
import com.example.core.UraniumMusicComposition
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class VideoSceneSpec(
    val sceneNumber: Int = 1,
    val title: String = "Scene",
    val narration: String = "",
    val visualPrompt: String = "",
    val durationSec: Int = 4
)

@Serializable
private data class VideoPlanPayload(
    val title: String = "Uranium AI Video",
    val summary: String = "",
    val scenes: List<VideoSceneSpec> = emptyList()
)

data class GeneratedVideoFrame(
    val sceneNumber: Int,
    val title: String,
    val narration: String,
    val durationSec: Int,
    val bitmap: Bitmap? = null,
    val errorNote: String? = null
)

data class UraniumMediaBundle(
    val generatedImage: Bitmap? = null,
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoTitle: String? = null,
    val videoFrames: List<GeneratedVideoFrame> = emptyList(),
    val replyText: String = ""
)

enum class UraniumCreationMode {
    AUTO_CHAT,
    IMAGE_OR_LOGO,
    MUSIC,
    VIDEO,
    DEEP_RESEARCH
}

class UraniumMediaEngine(
    private val context: Context
) {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val structuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val researchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MEDIUM
                }
            }
        )
    }

    suspend fun generateImageOrLogo(
        prompt: String,
        referenceBitmap: Bitmap? = null,
        asAppLogo: Boolean = false
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        val fullPrompt = if (asAppLogo) {
            "Design a sleek, ultra-clean modern mobile app icon emblem on a dark frosted glass background, minimal high-contrast geometry, no text watermarks: $prompt"
        } else {
            prompt
        }
        val bitmap = withTimeout(60_000L) {
            val response = if (referenceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(fullPrompt)
                    }
                )
            } else {
                imageModel.generateContent(fullPrompt)
            }
            response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
        } ?: throw IllegalStateException("No image was returned by gemini-nano-banana-2.1.")

        UraniumMediaBundle(
            generatedImage = bitmap,
            replyText = if (asAppLogo) {
                "Generated custom EclipseHome logo emblem using Eclipse AI 5 Uranium. Tap 'Set as App Badge' to apply it."
            } else {
                "Generated image with Eclipse AI 5 Uranium."
            }
        )
    }

    suspend fun generateMusicComposition(prompt: String): UraniumMediaBundle =
        withContext(Dispatchers.IO) {
            val sysPrompt = """
                Compose an original musical piece for: "$prompt".
                Return ONLY valid raw JSON (no markdown fences) matching this schema:
                {
                  "title": "Track title",
                  "genre": "Genre",
                  "keySignature": "e.g. C Minor",
                  "bpm": 110,
                  "description": "1-2 sentence musical feel",
                  "lyricsOrScore": "Chord progression & short lyrics/arrangement notes",
                  "notes": [
                    {"freqHz": 261.63, "beats": 0.5, "voice": "pad"},
                    {"freqHz": 329.63, "beats": 0.5, "voice": "lead"}
                  ]
                }
                Include 20 to 44 expressive musical notes with realistic frequencies (65.0..988.0 Hz), varied rhythms (0.25..1.5 beats), and voice in ["bass","pad","lead"].
            """.trimIndent()

            val rawJson = generateTextWithFallback(sysPrompt)
            val cleaned = extractJsonObject(rawJson)
            val composition = try {
                jsonParser.decodeFromString<UraniumMusicComposition>(cleaned)
            } catch (e: Exception) {
                Log.w(TAG, "Falling back on music JSON parse; using harmonic progression", e)
                UraniumMusicComposition(
                    title = prompt.take(36).ifBlank { "Uranium Nocturne" },
                    genre = "Ambient Synth",
                    keySignature = "A Minor",
                    bpm = 108,
                    description = "Synthesized motif generated for: $prompt",
                    lyricsOrScore = cleaned.take(400)
                )
            }

            val wavFile: File = UraniumAudioSynth.synthesizeWavFile(
                context = context,
                composition = composition,
                fileId = "track_${UUID.randomUUID().toString().take(8)}"
            )

            UraniumMediaBundle(
                audioFilePath = wavFile.absolutePath,
                audioTitle = composition.title,
                audioMetadata = "${composition.genre} • ${composition.keySignature} • ${composition.bpm} BPM",
                audioLyricsOrScore = composition.lyricsOrScore,
                replyText = buildString {
                    appendLine("Composed **${composition.title}** (${composition.genre}, ${composition.bpm} BPM, ${composition.keySignature}).")
                    if (composition.description.isNotBlank()) appendLine(composition.description)
                    append("Press Play below to listen to the synthesized WAV audio preview.")
                }
            )
        }

    suspend fun generateVideoStoryboard(prompt: String): UraniumMediaBundle =
        withContext(Dispatchers.IO) {
            val planPrompt = """
                Create a concise 3-scene video production storyboard for: "$prompt".
                Return ONLY valid raw JSON (no markdown fences) matching:
                {
                  "title": "Video title",
                  "summary": "Brief visual direction summary",
                  "scenes": [
                    {
                      "sceneNumber": 1,
                      "title": "Opening Shot",
                      "narration": "1 sentence voiceover caption",
                      "visualPrompt": "Detailed cinematic frame prompt",
                      "durationSec": 4
                    }
                  ]
                }
                Provide 3 scenes.
            """.trimIndent()

            val rawPlan = generateTextWithFallback(planPrompt)
            val plan = try {
                jsonParser.decodeFromString<VideoPlanPayload>(extractJsonObject(rawPlan))
            } catch (_: Exception) {
                VideoPlanPayload(
                    title = prompt.take(40).ifBlank { "Uranium AI Video" },
                    summary = "3-scene visual sequence for $prompt",
                    scenes = listOf(
                        VideoSceneSpec(1, "Establishing Shot", prompt, "Cinematic wide shot: $prompt", 4),
                        VideoSceneSpec(2, "Dynamic Focus", "Exploring key details and atmosphere.", "Close-up dramatic lighting: $prompt", 4),
                        VideoSceneSpec(3, "Closing Horizon", "Final visual resolution.", "Sweeping finale frame: $prompt", 4)
                    )
                )
            }

            val scenes = plan.scenes.take(3).ifEmpty {
                listOf(VideoSceneSpec(1, "Scene 1", prompt, prompt, 4))
            }

            val frames = mutableListOf<GeneratedVideoFrame>()
            for (scene in scenes) {
                var bmp: Bitmap? = null
                var errNote: String? = null
                try {
                    bmp = withTimeout(55_000L) {
                        val resp = imageModel.generateContent(
                            "Cinematic 16:9 movie still frame, no text overlays: ${scene.visualPrompt}"
                        )
                        resp.candidates.firstOrNull()
                            ?.content?.parts?.filterIsInstance<ImagePart>()
                            ?.firstOrNull()?.image
                    }
                    if (bmp == null) errNote = "No frame returned"
                } catch (e: TimeoutCancellationException) {
                    errNote = "Frame timed out"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errNote = e.localizedMessage ?: "Frame generation failed"
                }
                frames += GeneratedVideoFrame(
                    sceneNumber = scene.sceneNumber,
                    title = scene.title,
                    narration = scene.narration,
                    durationSec = scene.durationSec.coerceIn(2, 10),
                    bitmap = bmp,
                    errorNote = errNote
                )
            }

            UraniumMediaBundle(
                videoTitle = plan.title,
                videoFrames = frames,
                replyText = buildString {
                    appendLine("Directed **${plan.title}** (${frames.size} scenes).")
                    if (plan.summary.isNotBlank()) appendLine(plan.summary)
                    append("Use the in-app Video Preview player below to play through the generated scenes.")
                }
            )
        }

    suspend fun runDeepResearch(query: String, contextSummary: String): String =
        withContext(Dispatchers.IO) {
            val fullPrompt = """
                Perform a structured Deep Research analysis for the user.
                Organize clearly into:
                1. Executive Summary
                2. Technical & Practical Analysis
                3. Step-by-Step Action Plan / Recommendations
                4. Caveats & Verification Checklist
                
                $contextSummary
                User Research Topic: $query
            """.trimIndent()

            try {
                withTimeout(45_000L) {
                    researchModel.generateContent(fullPrompt).text.orEmpty().trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withTimeout(30_000L) {
                    fallbackTextModel.generateContent(fullPrompt).text.orEmpty().trim()
                }
            }.ifBlank { "Research completed." }
        }

    private suspend fun generateTextWithFallback(prompt: String): String {
        return try {
            withTimeout(25_000L) {
                structuredModel.generateContent(prompt).text.orEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            withTimeout(30_000L) {
                fallbackTextModel.generateContent(prompt).text.orEmpty()
            }
        }
    }

    private fun extractJsonObject(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
    }

    private companion object {
        const val TAG = "UraniumMediaEngine"
    }
}
