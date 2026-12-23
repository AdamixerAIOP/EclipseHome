package com.adamixeraiop.android.eclipsehome.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.adamixeraiop.android.eclipsehome.core.AiSvgSynth
import com.adamixeraiop.android.eclipsehome.core.SvgVectorRenderer
import com.adamixeraiop.android.eclipsehome.core.UraniumAudioSynth
import com.adamixeraiop.android.eclipsehome.core.UraniumFileCreationSpec
import com.adamixeraiop.android.eclipsehome.core.UraniumFileEngine
import com.adamixeraiop.android.eclipsehome.core.UraniumMusicComposition
import com.adamixeraiop.android.eclipsehome.core.VeoVideoSynth
import com.adamixeraiop.android.eclipsehome.core.WebPageExcerpt
import com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.DeepResearchResult
import com.adamixeraiop.android.eclipsehome.data.model.DeepResearchSource
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact
import com.adamixeraiop.android.eclipsehome.data.model.UraniumFileOutputKind
import com.adamixeraiop.android.eclipsehome.data.model.VideoEditorBlueprint
import com.adamixeraiop.android.eclipsehome.data.model.VideoTimelineStep
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Serializable
private data class DeepResearchJsonPayload(
    val reportText: String = "",
    val sources: List<DeepResearchSource> = emptyList()
)

@Serializable
data class CanvasArtifact(
    val title: String = "Uranium Canvas",
    val artifactType: String = "CODE",
    val language: String = "html",
    val summary: String = "",
    val content: String = "",
    val htmlPreview: String = "",
    val slides: List<String> = emptyList()
)

@Serializable
data class LearningStep(
    val stepNumber: Int = 1,
    val heading: String = "",
    val explanation: String = "",
    val takeaway: String = ""
)

@Serializable
data class LearningQuizQuestion(
    val id: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = ""
)

@Serializable
data class GuidedLearningLesson(
    val title: String = "Guided Lesson",
    val summary: String = "",
    val steps: List<LearningStep> = emptyList(),
    val quizQuestions: List<LearningQuizQuestion> = emptyList()
)

@Serializable
data class AiSvgLogoPayload(
    val title: String = "AI Vector Emblem",
    val paletteSummary: String = "",
    val rationale: String = "",
    val svgMarkup: String = ""
)

data class UraniumMediaBundle(
    val generatedImage: Bitmap? = null,
    val generatedImageFilePath: String? = null,
    val svgMarkup: String? = null,
    val svgFilePath: String? = null,
    val svgTitle: String? = null,
    val svgRationale: String? = null,
    val svgStyle: String? = null,
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoFilePath: String? = null,
    val videoTitle: String? = null,
    val videoSpecs: String? = null,
    val videoBlueprint: VideoEditorBlueprint? = null,
    val canvasArtifact: CanvasArtifact? = null,
    val guidedLesson: GuidedLearningLesson? = null,
    val fileArtifacts: List<UraniumFileArtifact> = emptyList(),
    val replyText: String = ""
)

enum class UraniumCreationMode {
    AUTO_CHAT,
    DEEP_RESEARCH,
    GUIDED_LEARNING,
    AI_SVG,
    VEO_VIDEO,
    LYRIA_MUSIC,
    FILE_STUDIO
}

class UraniumMediaEngine(
    private val context: Context
) {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun structuredTextConfig(
        level: ThinkingLevel,
        schema: Schema? = null,
        maxTokens: Int = 4096
    ) = generationConfig {
        if (schema != null) {
            responseMimeType = "application/json"
            responseSchema = schema
        }
        maxOutputTokens = maxTokens
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun generalPrimaryModel(schema: Schema?, maxTokens: Int): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredTextConfig(ThinkingLevel.LOW, schema, maxTokens)
        )

    private fun generalFallbackModel(schema: Schema?, maxTokens: Int): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredTextConfig(ThinkingLevel.MINIMAL, schema, maxTokens)
        )

    private fun isTransientFailure(err: Throwable): Boolean {
        if (err is QuotaExceededException || err is RequestTimeoutException || err is ServerException || err is TimeoutCancellationException) {
            return true
        }
        val summary = collectCauseChainSummary(err).lowercase()
        if (TRANSIENT_HTTP_REGEX.containsMatchIn(summary)) return true
        return TRANSIENT_PHRASES.any { it in summary }
    }

    private suspend fun streamWithFailover(
        prompt: String,
        schema: Schema? = null,
        maxTokens: Int = 4096
    ): String {
        val ctx = currentCoroutineContext()
        val primaryError = try {
            ctx.ensureActive()
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val model = generalPrimaryModel(schema, maxTokens)
                val out = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    out.append(chunk.text.orEmpty())
                }
                val text = out.toString().trim()
                if (text.isBlank()) throw IllegalStateException("Empty response from primary model")
                text
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            e
        } catch (e: Exception) {
            e
        }

        if (!isTransientFailure(primaryError) && primaryError !is IllegalStateException) {
            throw primaryError
        }
        Log.w(TAG, "Primary model failed (${collectCauseChainSummary(primaryError)}), trying gemini-3.5-flash-lite fallback")

        return try {
            ctx.ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val fallback = generalFallbackModel(schema, maxTokens)
                val out = StringBuilder()
                fallback.generateContentStream(prompt).collect { chunk ->
                    out.append(chunk.text.orEmpty())
                }
                out.toString().trim()
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            throw e
        }
    }

    suspend fun generateVeoVideoClip(
        prompt: String,
        aspectRatio: String = "16:9",
        resolution: String = "720p",
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        val normAspect = if (aspectRatio.trim() == "9:16") "9:16" else "16:9"
        val normRes = if (resolution.trim() == "1080p") "1080p" else "720p"
        val config = VeoVideoSynth.VeoRenderConfig(normAspect, normRes)
        onProgress("Storyboarding Veo 3.1 scene ($normRes • $normAspect)…")

        val videoSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short cinematic clip title (2-5 words)"),
                "hookScript" to Schema.string("Opening 3-second visual/audio direction"),
                "musicMood" to Schema.string("Recommended soundtrack mood and tempo"),
                "timelineSteps" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "timestampRange" to Schema.string("e.g. 0:00 - 0:02"),
                            "clipAction" to Schema.string("Visual camera motion and subject action"),
                            "transition" to Schema.string("Cut or transition style"),
                            "overlayText" to Schema.string("Optional concise caption"),
                            "audioCue" to Schema.string("SFX or beat cue")
                        )
                    ),
                    description = "2 to 4 cinematic shot breakdown steps"
                ),
                "exportTips" to Schema.array(
                    items = Schema.string(),
                    description = "2 concise export recommendations"
                )
            )
        )

        val fullPrompt = """
            You are Veo 3.1 Video Studio inside Eclipse AI 5 Uranium.
            Create a crisp cinematic shot plan for a 5-second MP4 clip at $normRes ($normAspect, 24fps).
            Scene prompt: $prompt
        """.trimIndent()

        val blueprint = runCatching {
            val rawJson = streamWithFailover(fullPrompt, schema = videoSchema, maxTokens = 2048)
            jsonParser.decodeFromString<VideoEditorBlueprint>(extractJsonObject(rawJson)).copy(
                targetEditor = "CapCut / InShot",
                aspectRatio = normAspect,
                resolution = normRes,
                targetFps = 24
            )
        }.getOrElse {
            VideoEditorBlueprint(
                title = prompt.split(Regex("\\s+")).take(4).joinToString(" ").take(34).ifBlank { "Veo 3.1 Clip" },
                targetEditor = "CapCut / InShot",
                aspectRatio = normAspect,
                targetFps = 24,
                resolution = normRes,
                hookScript = "Slow cinematic push-in revealing: ${prompt.take(110)}",
                musicMood = "Atmospheric cinematic swell • 96 BPM",
                timelineSteps = listOf(
                    VideoTimelineStep("0:00 - 0:02", "Establishing wide frame matching $normAspect framing", "Fade In", "", "Ambient room tone"),
                    VideoTimelineStep("0:02 - 0:04", "Smooth dolly move emphasizing lighting and texture", "Smooth Cut", "", "Subtle bass rise"),
                    VideoTimelineStep("0:04 - 0:05", "Hold on hero focal point ready for CapCut / InShot loop", "Crossfade", "", "Soft tail echo")
                ),
                exportTips = listOf(
                    "Export at $normRes • 24 FPS ($normAspect) for clean cinematic motion.",
                    "Open directly in CapCut or InShot to layer voiceover or music."
                )
            )
        }

        onProgress("Synthesizing MP4 container (${config.widthPx}×${config.heightPx})…")
        val fileId = "veo_${UUID.randomUUID().toString().take(8)}"
        val mp4File = VeoVideoSynth.synthesizeVeoMp4(
            context = context,
            prompt = prompt,
            aspectRatio = normAspect,
            resolution = normRes,
            title = blueprint.title,
            fileId = fileId
        )

        UraniumMediaBundle(
            videoFilePath = mp4File.absolutePath,
            videoTitle = blueprint.title,
            videoSpecs = config.specsLabel,
            videoBlueprint = blueprint,
            replyText = buildString {
                appendLine("Rendered **${blueprint.title}** with **Veo 3.1 Video Studio** (`$normRes • $normAspect`).")
                if (blueprint.hookScript.isNotBlank()) appendLine(blueprint.hookScript)
                append("Switch aspect ratio or resolution on the player card anytime to re-render.")
            }.trim()
        )
    }

    suspend fun generateLyriaRealtimeTrack(
        prompt: String,
        weight: Double = 1.0,
        bpm: Int = 120,
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        onProgress("Configuring Lyria Realtime ($bpm BPM, weight $weight)…")

        val musicSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Creative track title"),
                "genre" to Schema.string("Musical genre e.g. Synthwave, Electronic, Lo-Fi"),
                "keySignature" to Schema.string("Musical key signature e.g. F Minor, A Minor"),
                "description" to Schema.string("1-2 sentence sonic mood description"),
                "lyricsOrScore" to Schema.string("Chord progression or synth notation"),
                "notes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "freqHz" to Schema.double("Frequency between 60.0 and 900.0 Hz"),
                            "beats" to Schema.double("Duration in beats 0.25 to 2.0"),
                            "voice" to Schema.enumeration(listOf("bass", "pad", "lead"))
                        )
                    ),
                    description = "24 to 48 polyphonic notes across bass, pad, and lead voices"
                )
            )
        )

        val fullPrompt = """
            Compose a multi-voice piece for Lyria Realtime: "$prompt"
            Tempo: $bpm BPM. Prompt Weight: $weight.
            Create 24 to 48 polyphonic notes with bass, pad, and lead voices.
        """.trimIndent()

        val rawJson = streamWithFailover(fullPrompt, schema = musicSchema, maxTokens = 4096)
        val composition = runCatching {
            jsonParser.decodeFromString<UraniumMusicComposition>(extractJsonObject(rawJson))
        }.getOrElse {
            UraniumMusicComposition(
                title = prompt.take(32).ifBlank { "Lyria Synth Odyssey" },
                genre = "Electronic",
                keySignature = "C Minor",
                bpm = bpm,
                description = "48kHz stereo track synthesized with Lyria Realtime for: $prompt",
                lyricsOrScore = "Cm7 • Abmaj7 • Eb • Bb\nCatchy synthesizer lead over driving sub-bass.",
                notes = emptyList()
            )
        }

        onProgress("Synthesizing 48kHz stereo 16-bit PCM audio chunks…")
        val fileId = "lyria_${UUID.randomUUID().toString().take(8)}"
        val wavFile = UraniumAudioSynth.synthesizeLyriaStereoWav(
            context = context,
            title = composition.title,
            genre = composition.genre,
            bpm = bpm,
            notes = composition.notes,
            fileId = fileId
        )

        UraniumMediaBundle(
            audioFilePath = wavFile.absolutePath,
            audioTitle = composition.title,
            audioMetadata = "Lyria Realtime • 48kHz Stereo • ${composition.genre} • $bpm BPM",
            audioLyricsOrScore = composition.lyricsOrScore,
            replyText = buildString {
                appendLine("Generated **${composition.title}** with **Lyria Realtime** (48kHz stereo, $bpm BPM, weight $weight).")
                if (composition.description.isNotBlank()) append(composition.description)
            }
        )
    }

    /**
     * Generates or iteratively refines a multi-layer HD SVG artwork using free-tier
     * Gemini 4 Hydrogen (with automatic Gemini 3.5 Flash-Lite failover and deterministic
     * local fallback). Tracks both raw `.svg` XML and rendered HD `.png` preview.
     */
    suspend fun generateAdvancedAiSvg(
        prompt: String,
        stylePreset: AiSvgStylePreset = AiSvgStylePreset.ILLUSTRATION,
        currentSvgMarkup: String? = null,
        refinementInstruction: String? = null,
        asAppLogo: Boolean = false,
        transparentBackground: Boolean = false,
        previewSizePx: Int = 1024,
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        val isRefinement = !currentSvgMarkup.isNullOrBlank() && !refinementInstruction.isNullOrBlank()
        val effectiveStyle = if (asAppLogo && stylePreset == AiSvgStylePreset.ILLUSTRATION) {
            AiSvgStylePreset.LOGO
        } else {
            stylePreset
        }
        onProgress(
            if (isRefinement) "Refining ${effectiveStyle.label} SVG (${refinementInstruction?.take(32)})…"
            else "Designing multi-layer ${effectiveStyle.label} SVG…"
        )

        val svgSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short evocative title for the vector graphic (2-4 words)"),
                "paletteSummary" to Schema.string("Comma-separated color palette names and hex codes"),
                "rationale" to Schema.string("1 concise sentence explaining composition, layers, and symbolism"),
                "svgMarkup" to Schema.string(
                    "Complete self-contained valid SVG markup starting with <svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 512 512\"> and ending with </svg>. " +
                        "Use only <defs>, <linearGradient>, <radialGradient>, <stop>, <g>, <rect>, <circle>, <ellipse>, <line>, <polyline>, <polygon>, <path>, and <text> with inline fill/stroke/opacity/transform attributes. " +
                        "Do NOT use <style>, <script>, <filter>, <mask>, <clipPath>, <pattern>, <foreignObject>, <image>, or external URLs."
                )
            )
        )

        val transparencyRule = if (transparentBackground || (refinementInstruction?.contains("transparent", ignoreCase = true) == true)) {
            "IMPORTANT: Make the outer canvas background completely transparent (do NOT add a full-bleed background <rect> covering 0,0,512,512)."
        } else {
            "Include a cohesive rich background layer matching the ${effectiveStyle.label} style."
        }

        val fullPrompt = if (isRefinement) {
            """
                You are a senior vector designer refining an existing multi-layer SVG artwork.
                Style Preset: ${effectiveStyle.label} — ${effectiveStyle.guidance}
                $transparencyRule
                Rules (strict):
                - Keep root tag <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
                - Only use: defs, linearGradient, radialGradient, stop, g, rect, circle, ellipse, line, polyline, polygon, path, text
                - FORBIDDEN: <script>, <style>, <filter>, <mask>, <clipPath>, <pattern>, <foreignObject>, <image>, feGaussianBlur, external URLs
                - Preserve core composition and identity from the existing SVG unless the edit instruction explicitly asks to simplify/reshape it.
                Existing SVG markup:
                ${currentSvgMarkup?.take(6000)}

                Requested edit instruction: $refinementInstruction
            """.trimIndent()
        } else {
            """
                You are a senior vector brand designer creating original studio-grade multi-layer SVG artwork.
                Style Preset: ${effectiveStyle.label} — ${effectiveStyle.guidance}
                $transparencyRule
                Rules (strict):
                - Root tag MUST be <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
                - Only use these elements: defs, linearGradient, radialGradient, stop, g, rect, circle, ellipse, line, polyline, polygon, path, text
                - Put all styling as direct XML attributes (fill, stroke, stroke-width, stroke-linecap, stroke-linejoin, opacity, fill-opacity, stroke-opacity, font-size, font-weight, text-anchor, dominant-baseline)
                - FORBIDDEN: <script>, <style>, <filter>, <mask>, <clipPath>, <pattern>, <foreignObject>, <image>, feGaussianBlur, external URLs
                - Layer 10 to 26 crisp vector shapes/paths with 2-5 rich gradients for genuine depth and polish.
                User request: $prompt
            """.trimIndent()
        }

        val payload = runCatching {
            val rawJson = streamWithFailover(fullPrompt, schema = svgSchema, maxTokens = 8192)
            runCatching {
                jsonParser.decodeFromString<AiSvgLogoPayload>(extractJsonObject(rawJson))
            }.getOrElse {
                val extracted = if (rawJson.contains("<svg", ignoreCase = true)) rawJson else ""
                AiSvgLogoPayload(
                    title = prompt.split(Regex("\\s+")).take(4).joinToString(" ").take(36).ifBlank { "AI Vector Art" },
                    paletteSummary = "Custom Vector Palette",
                    rationale = "Bespoke ${effectiveStyle.label} vector artwork generated by Eclipse AI.",
                    svgMarkup = extracted
                )
            }
        }.getOrElse { err ->
            Log.w(TAG, "Cloud SVG generation failed, using styled local vector fallback: ${err.message}")
            val fallback = AiSvgSynth.generateFallbackSvg(
                context = context,
                prompt = if (isRefinement) "$prompt ${refinementInstruction.orEmpty()}" else prompt,
                styleLabel = effectiveStyle.label,
                transparentBackground = transparentBackground
            )
            AiSvgLogoPayload(
                title = fallback.title,
                paletteSummary = "Local Studio Gradient",
                rationale = "Generated styled ${effectiveStyle.label} vector locally while cloud service was unreachable.",
                svgMarkup = fallback.svgContent
            )
        }

        val candidateSvg = if (payload.svgMarkup.isNotBlank() && payload.svgMarkup.contains("<svg", ignoreCase = true)) {
            payload.svgMarkup
        } else {
            AiSvgSynth.buildStyledSvg(
                title = payload.title.ifBlank { prompt.take(28).ifBlank { "AI Vector Art" } },
                prompt = if (isRefinement) "$prompt ${refinementInstruction.orEmpty()}" else prompt,
                styleLabel = effectiveStyle.label,
                transparentBackground = transparentBackground
            )
        }

        onProgress("Rendering ${previewSizePx}×${previewSizePx} HD vector preview…")
        var sanitizedSvg = SvgVectorRenderer.sanitizeSvg(candidateSvg)
        var rendered = SvgVectorRenderer.renderSvgWithMetrics(sanitizedSvg, previewSizePx.coerceIn(256, 2048))
        if (rendered.drawnElements == 0) {
            sanitizedSvg = SvgVectorRenderer.sanitizeSvg(
                AiSvgSynth.buildStyledSvg(
                    title = payload.title.ifBlank { "AI Vector Art" },
                    prompt = prompt,
                    styleLabel = effectiveStyle.label,
                    transparentBackground = transparentBackground
                )
            )
            rendered = SvgVectorRenderer.renderSvgWithMetrics(sanitizedSvg, previewSizePx.coerceIn(256, 2048))
        }
        val bitmap = rendered.bitmap

        val id = "svg_${UUID.randomUUID().toString().take(8)}"
        val imgFile = saveBitmapToCache(bitmap, id)
        val svgFile = saveSvgToCache(sanitizedSvg, id)

        val resolvedTitle = payload.title.ifBlank { "AI Vector ${effectiveStyle.label}" }
        UraniumMediaBundle(
            generatedImage = bitmap,
            generatedImageFilePath = imgFile.absolutePath,
            svgMarkup = sanitizedSvg,
            svgFilePath = svgFile.absolutePath,
            svgTitle = resolvedTitle,
            svgStyle = effectiveStyle.label,
            svgRationale = buildString {
                if (payload.rationale.isNotBlank()) append(payload.rationale)
                if (payload.paletteSummary.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(payload.paletteSummary)
                }
            },
            replyText = buildString {
                val verb = if (isRefinement) "Refined" else "Created"
                appendLine("$verb **$resolvedTitle** with **Advanced AI SVG Studio** (${effectiveStyle.label} • ${rendered.drawnElements} layers, ${rendered.gradientCount} gradients).")
                if (payload.rationale.isNotBlank()) appendLine(payload.rationale)
                if (payload.paletteSummary.isNotBlank()) append("Palette: ${payload.paletteSummary}")
            }.trim()
        )
    }

    suspend fun generateAiSvgLogo(
        prompt: String,
        asAppLogo: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = generateAdvancedAiSvg(
        prompt = prompt,
        stylePreset = if (asAppLogo) AiSvgStylePreset.LOGO else AiSvgStylePreset.ILLUSTRATION,
        asAppLogo = asAppLogo,
        previewSizePx = 1024,
        onProgress = onProgress
    )

    fun exportHdPngFromSvg(
        svgMarkup: String,
        sizePx: Int = 2048,
        fileId: String = "svg_hd_${UUID.randomUUID().toString().take(8)}"
    ): File {
        val sanitized = SvgVectorRenderer.sanitizeSvg(svgMarkup)
        val bmp = SvgVectorRenderer.renderSvgToBitmap(sanitized, sizePx.coerceIn(512, 2048))
        return saveBitmapToCache(bmp, fileId)
    }

    suspend fun generateMusicComposition(prompt: String): UraniumMediaBundle =
        withContext(Dispatchers.IO) {
            val musicSchema = Schema.obj(
                properties = mapOf(
                    "title" to Schema.string("Creative track title"),
                    "genre" to Schema.string("Musical genre"),
                    "keySignature" to Schema.string("Musical key, e.g. C Minor"),
                    "bpm" to Schema.integer("Tempo in BPM between 65 and 165"),
                    "description" to Schema.string("1-2 sentence musical mood description"),
                    "lyricsOrScore" to Schema.string("Chord progression, structure, or short lyrics"),
                    "notes" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "freqHz" to Schema.double("Frequency in Hz between 65.0 and 988.0"),
                                "beats" to Schema.double("Beat length between 0.25 and 2.0"),
                                "voice" to Schema.enumeration(listOf("bass", "pad", "lead"))
                            )
                        ),
                        description = "24 to 48 expressive musical notes across bass, pad, and lead voices"
                    )
                )
            )

            val sysPrompt = """
                Compose an original musical piece for: "$prompt".
                Create 24 to 48 expressive musical notes using realistic pitches (Hz) across "bass", "pad", and "lead" voices so it plays a cohesive melody and harmony.
            """.trimIndent()

            val rawJson = streamWithFailover(sysPrompt, schema = musicSchema, maxTokens = 4096)
            val composition = runCatching {
                jsonParser.decodeFromString<UraniumMusicComposition>(extractJsonObject(rawJson))
            }.getOrElse {
                Log.w(TAG, "Falling back on default harmonic progression", it)
                UraniumMusicComposition(
                    title = prompt.take(36).ifBlank { "Uranium Nocturne" },
                    genre = "Ambient Synth",
                    keySignature = "A Minor",
                    bpm = 108,
                    description = "Polyphonic synth motif composed for: $prompt",
                    lyricsOrScore = "Am9 • Fmaj7 • Cmaj7 • G6\nSoft pad intro building into rhythmic arpeggio lead."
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
                    if (composition.description.isNotBlank()) append(composition.description)
                }
            )
        }

    suspend fun generateCanvasArtifact(
        prompt: String,
        contextSummary: String,
        attachments: List<AttachedAiFile> = emptyList()
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        val canvasSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short descriptive deliverable title"),
                "artifactType" to Schema.enumeration(
                    values = listOf("HTML_APP", "CODE", "DOCUMENT", "SLIDES"),
                    description = "Choose HTML_APP for web pages/UI/dashboards/calculators/widgets, CODE for programming scripts, SLIDES for pitch/presentations, DOCUMENT for specs/essays"
                ),
                "language" to Schema.string("Language tag e.g. html, kotlin, python, markdown"),
                "summary" to Schema.string("1-2 sentence explanation of what was built in Canvas"),
                "content" to Schema.string("Full clean source code, markdown document, or HTML code"),
                "htmlPreview" to Schema.string("When artifactType is HTML_APP or visual UI, provide complete self-contained responsive HTML5 with inline CSS & JS ready for WebView preview. Otherwise empty string."),
                "slides" to Schema.array(
                    items = Schema.string(),
                    description = "Slide deck bullets when artifactType is SLIDES, or empty array"
                )
            ),
            optionalProperties = listOf("htmlPreview", "slides")
        )

        val attachmentContext = if (attachments.isNotEmpty()) {
            attachments.joinToString("\n") {
                "[Attached: ${it.displayName}] ${it.extractedText.orEmpty().take(1200)}"
            }
        } else ""

        val fullPrompt = """
            You are Eclipse AI 5 Uranium working in interactive Canvas Studio.
            Build a complete, high-craft deliverable for the user's request instead of generic prose.
            If they request a web UI, widget, calculator, game, timer, dashboard, or interactive visual, set artifactType="HTML_APP" and put a polished dark/modern self-contained HTML5+CSS+JS app inside htmlPreview (mobile viewport friendly, responsive) AND content.
            $contextSummary
            $attachmentContext
            User Canvas Request: $prompt
        """.trimIndent()

        val rawJson = streamWithFailover(fullPrompt, schema = canvasSchema, maxTokens = 8192)
        val artifact = runCatching {
            jsonParser.decodeFromString<CanvasArtifact>(extractJsonObject(rawJson))
        }.getOrElse {
            CanvasArtifact(
                title = prompt.take(40).ifBlank { "Uranium Canvas" },
                artifactType = "DOCUMENT",
                language = "markdown",
                summary = "Generated Canvas deliverable.",
                content = rawJson.ifBlank { "Canvas output ready." }
            )
        }

        UraniumMediaBundle(
            canvasArtifact = artifact,
            replyText = artifact.summary.ifBlank { "Built **${artifact.title}** in Uranium Canvas." }
        )
    }

    suspend fun runDeepResearch(
        query: String,
        contextSummary: String,
        pages: List<WebPageExcerpt>,
        searchEngineName: String = "System Search"
    ): DeepResearchResult = withContext(Dispatchers.IO) {
        val researchSchema = Schema.obj(
            properties = mapOf(
                "reportText" to Schema.string("Detailed, structured research report with Executive Summary, Key Findings, and Practical Recommendations."),
                "sources" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(),
                            "url" to Schema.string(),
                            "domain" to Schema.string(),
                            "siteSummary" to Schema.string("1-2 sentences summarizing what was learned from this site.")
                        )
                    )
                )
            )
        )

        val pagesBlock = if (pages.isNotEmpty()) {
            buildString {
                appendLine("--- LIVE WEB PAGES READ IN BACKGROUND (${pages.size}) ---")
                pages.forEachIndexed { idx, p ->
                    appendLine("[Source #${idx + 1}] Title: ${p.title} | Domain: ${p.domain} | URL: ${p.url}")
                    appendLine("Excerpt: ${p.cleanText.take(1800)}")
                    appendLine()
                }
            }
        } else {
            "No external web pages could be fetched; synthesize based on verified knowledge."
        }

        val fullPrompt = """
            You are Eclipse AI 5 Uranium conducting background Deep Research for the user via $searchEngineName.
            User Research Query: "$query"
            $contextSummary
            $pagesBlock
            Synthesize a thorough multi-section report and summarize each consulted website source.
        """.trimIndent()

        val rawJson = streamWithFailover(fullPrompt, schema = researchSchema, maxTokens = 8192)
        val parsed = runCatching {
            jsonParser.decodeFromString<DeepResearchJsonPayload>(extractJsonObject(rawJson))
        }.getOrNull()

        if (parsed != null && parsed.reportText.isNotBlank()) {
            val resolvedSources = parsed.sources.ifEmpty {
                pages.map { p ->
                    DeepResearchSource(
                        title = p.title,
                        url = p.url,
                        domain = p.domain,
                        siteSummary = "Consulted via $searchEngineName for live background research."
                    )
                }
            }
            return@withContext DeepResearchResult(
                reportText = parsed.reportText,
                sources = resolvedSources
            )
        }

        DeepResearchResult(
            reportText = rawJson.ifBlank { "Deep research synthesis completed for: $query." },
            sources = pages.map { p ->
                DeepResearchSource(
                    title = p.title,
                    url = p.url,
                    domain = p.domain,
                    siteSummary = "Extracted live data from ${p.domain}: ${p.cleanText.take(140)}..."
                )
            }
        )
    }

    suspend fun runGuidedLearning(
        topic: String,
        contextSummary: String
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        val learningSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Clear lesson title"),
                "summary" to Schema.string("Concise 1-2 sentence core intuition"),
                "steps" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "stepNumber" to Schema.integer(),
                            "heading" to Schema.string("Step title"),
                            "explanation" to Schema.string("Clear digestible explanation for this step"),
                            "takeaway" to Schema.string("1 short memorable rule or takeaway")
                        )
                    ),
                    description = "3 to 4 progressive step-by-step explanations"
                ),
                "quizQuestions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "id" to Schema.string("Unique id e.g. q1"),
                            "question" to Schema.string("Check-in question testing understanding"),
                            "options" to Schema.array(items = Schema.string(), description = "4 concise multiple choice options"),
                            "correctIndex" to Schema.integer("0-based index of the correct option"),
                            "explanation" to Schema.string("Why the correct answer works")
                        )
                    ),
                    description = "3 interactive check-in quiz questions"
                )
            )
        )

        val fullPrompt = """
            You are Eclipse AI 5 Uranium in Guided Learning mode.
            Teach this topic progressively with 3-4 bite-sized steps and 3 interactive multiple-choice quiz questions so the user can actively test their knowledge.
            $contextSummary
            Topic: $topic
        """.trimIndent()

        val rawJson = streamWithFailover(fullPrompt, schema = learningSchema, maxTokens = 8192)
        val lesson = runCatching {
            jsonParser.decodeFromString<GuidedLearningLesson>(extractJsonObject(rawJson))
        }.getOrElse {
            GuidedLearningLesson(
                title = topic.take(48).ifBlank { "Guided Learning" },
                summary = rawJson.take(300).ifBlank { "Interactive lesson prepared for $topic." },
                steps = listOf(
                    LearningStep(1, "Core Intuition", rawJson.ifBlank { "Let's break down $topic step-by-step." }, "Focus on one building block at a time.")
                ),
                quizQuestions = emptyList()
            )
        }

        val normalizedQuiz = lesson.quizQuestions.mapIndexed { idx, q ->
            q.copy(
                id = q.id.ifBlank { "q_${idx + 1}" },
                correctIndex = q.correctIndex.coerceIn(0, (q.options.size - 1).coerceAtLeast(0))
            )
        }
        val finalLesson = lesson.copy(quizQuestions = normalizedQuiz)

        UraniumMediaBundle(
            guidedLesson = finalLesson,
            replyText = finalLesson.summary.ifBlank { "Guided Learning lesson **${finalLesson.title}** is ready below." }
        )
    }

    /**
     * Eclipse AI 5 Uranium Universal File Studio (Premium only).
     * Creates or edits any requested file extension:
     * - Text/code/config/web/SVG written verbatim with requested extension
     * - Multi-page PDF rendered via Android PdfDocument
     * - Real ZIP/GZIP archives
     * - Honestly labeled buildable source/project/archive bundles for .exe, .apk, .rar, etc.
     */
    suspend fun generateOrEditUniversalFile(
        prompt: String,
        attachments: List<AttachedAiFile> = emptyList(),
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        if (attachments.isNotEmpty()) {
            onProgress("Analyzing ${attachments.size} attached file(s) for Eclipse AI 5 Uranium…")
        } else {
            onProgress("Designing file structure…")
        }

        val fileSchema = Schema.obj(
            properties = mapOf(
                "fileName" to Schema.string("Sanitized output filename WITH extension, e.g. report.pdf, dashboard.html, app_bundle.apk, data.json"),
                "extension" to Schema.string("Target extension without dot, e.g. pdf, html, svg, zip, gz, txt, md, json, csv, py, kt, exe, apk, rar"),
                "outputMode" to Schema.enumeration(
                    values = listOf("NATIVE_FILE", "PDF", "ARCHIVE", "BUNDLE"),
                    description = "Use PDF for .pdf; ARCHIVE for .zip/.gz; BUNDLE for .exe/.apk/.rar/.dll/.so/.bin (never fake native binaries); NATIVE_FILE for all text/code/config/web/SVG files."
                ),
                "summary" to Schema.string("1-2 concise sentences summarizing the created or edited file"),
                "editSummary" to Schema.string("When editing attached file(s), summarize exactly what changed; otherwise empty string"),
                "content" to Schema.string("Complete clean text/code/HTML/SVG/JSON/CSV/Markdown content for NATIVE_FILE or GZIP, or plain-text fallback for PDF"),
                "buildInstructions" to Schema.string("Clear build/compile/packaging instructions for BUNDLE outputs (.exe, .apk, .rar), otherwise empty string"),
                "pdfSections" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "heading" to Schema.string("Section title"),
                            "body" to Schema.string("Well-written paragraph text"),
                            "bullets" to Schema.array(items = Schema.string(), description = "Optional bullet points")
                        )
                    ),
                    description = "Structured sections when outputMode is PDF; empty array otherwise"
                ),
                "bundleEntries" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "path" to Schema.string("Relative path inside archive/bundle, e.g. src/main.py or app/src/main/MainActivity.kt"),
                            "content" to Schema.string("Complete file content for this entry")
                        )
                    ),
                    description = "Files to package inside ARCHIVE (.zip) or BUNDLE (.apk/.exe/.rar source bundle); empty array otherwise"
                )
            ),
            optionalProperties = listOf("editSummary", "buildInstructions", "pdfSections", "bundleEntries")
        )

        val attachmentContext = if (attachments.isNotEmpty()) {
            buildString {
                appendLine("--- ATTACHED INPUT FILES (${attachments.size}) ---")
                attachments.forEachIndexed { idx, f ->
                    appendLine("[File #${idx + 1}] ${f.displayName} (${f.mimeType}, ${f.sizeBytes} bytes)")
                    val block = f.fileArtifact?.let { UraniumFileEngine.buildAiContextBlock(it) }
                        ?: f.extractedText
                        ?: f.genericBytesBase64Summary
                        ?: "(no text extracted)"
                    appendLine(block.take(4000))
                    appendLine()
                }
            }
        } else ""

        val fullPrompt = """
            You are Eclipse AI 5 Uranium Universal File Studio (Premium).
            Create, convert, or edit the exact file requested by the user.
            Rules:
            - Match the exact extension requested by the user.
            - For HTML / web UI requests: set outputMode="NATIVE_FILE", extension="html", and produce a complete, self-contained, polished HTML5 + inline CSS interface (mobile-friendly, modern typography, cohesive colors, semantic markup — do NOT rely on external CDN assets or JS).
            - For SVG requests: set outputMode="NATIVE_FILE", extension="svg", and return valid self-contained <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">...</svg> markup.
            - For PDF requests: set outputMode="PDF", extension="pdf", and populate 2-5 detailed pdfSections (headings, body, bullets).
            - For ZIP requests: set outputMode="ARCHIVE", extension="zip", and populate bundleEntries with complete usable files.
            - For GZIP requests: set outputMode="ARCHIVE", extension="gz", and populate content.
            - For .apk, .exe, .rar, .dll, .so, .msi, .deb, .rpm, .bin: set outputMode="BUNDLE", set extension to the requested extension, and populate bundleEntries with a complete, honest, buildable project/source/portable archive package plus clear buildInstructions (for .rar explain it is a portable ZIP bundle).
            - When input files are attached and the user asks to edit, convert, merge, or summarize them into a file, read every attached file carefully and reflect actual data in the output plus a crisp editSummary.
            $attachmentContext
            User Request: $prompt
        """.trimIndent()

        val rawJson = streamWithFailover(fullPrompt, schema = fileSchema, maxTokens = 8192)
        val spec = jsonParser.decodeFromString<UraniumFileCreationSpec>(extractJsonObject(rawJson))

        onProgress("Packaging ${spec.fileName} safely…")
        val parentName = attachments.firstOrNull()?.displayName
        val artifact = UraniumFileEngine.materializeArtifact(
            context = context,
            spec = spec,
            parentFileName = parentName
        )

        val replyText = buildString {
            val actionVerb = when (artifact.outputKindEnum) {
                UraniumFileOutputKind.SOURCE_BUNDLE -> "Prepared source bundle"
                UraniumFileOutputKind.PDF_DOCUMENT -> "Generated PDF"
                UraniumFileOutputKind.ARCHIVE -> "Built archive"
                UraniumFileOutputKind.EDITED_COPY -> "Edited file"
                else -> "Created file"
            }
            appendLine("$actionVerb **${artifact.fileName}** (${artifact.displaySize}).")
            if (artifact.summary.isNotBlank()) appendLine(artifact.summary)
            if (!artifact.editSummary.isNullOrBlank()) appendLine("Changes: ${artifact.editSummary}")
            if (artifact.exportNote.isNotBlank()) appendLine("Note: ${artifact.exportNote}")
            append("Tap **Preview** below to open the interactive interface, edit, save to device, or share.")
        }.trim()

        UraniumMediaBundle(
            fileArtifacts = listOf(artifact),
            replyText = replyText
        )
    }

    fun saveBitmapToCache(bitmap: Bitmap, fileId: String): File {
        val dir = File(context.cacheDir, "uranium_images").apply { mkdirs() }
        val outFile = File(dir, "$fileId.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        return outFile
    }

    fun saveSvgToCache(svgMarkup: String, fileId: String): File {
        val dir = File(context.cacheDir, "uranium_images").apply { mkdirs() }
        val outFile = File(dir, "$fileId.svg")
        outFile.writeText(svgMarkup, Charsets.UTF_8)
        return outFile
    }

    private fun extractJsonObject(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
    }

    companion object {
        private const val TAG = "UraniumMediaEngine"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val IMAGE_PRIMARY_TIMEOUT_MS = 60_000L
        private const val IMAGE_FALLBACK_TIMEOUT_MS = 60_000L
        private const val IMAGE_THIRD_FALLBACK_TIMEOUT_MS = 60_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:404|429|500|502|503|504)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
            "not found", "is not supported", "billing", "blaze", "pay-as-you-go", "failed_precondition"
        )

        internal fun collectCauseChainSummary(err: Throwable): String {
            return generateSequence(err) { it.cause }
                .take(5)
                .map { t ->
                    val name = t::class.java.simpleName
                    val msg = t.message?.trim().orEmpty()
                    if (msg.isNotBlank()) "$name: $msg" else name
                }
                .distinct()
                .joinToString(" -> ")
        }

        @Deprecated("Nano Banana replaced by Advanced AI SVG Studio")
        internal fun formatNanoBananaError(
            primaryErr: Throwable,
            fallbackErr: Throwable?,
            thirdErr: Throwable?
        ): String {
            val primaryDetail = collectCauseChainSummary(primaryErr)
            val fallbackDetail = fallbackErr?.let { collectCauseChainSummary(it) }.orEmpty()
            val thirdDetail = thirdErr?.let { collectCauseChainSummary(it) }.orEmpty()
            val combined = listOf(primaryDetail, fallbackDetail, thirdDetail).filter { it.isNotBlank() }.joinToString(" | ")
            val lower = combined.lowercase()
            return when {
                "app check" in lower || ("403" in lower && "billing" !in lower && "quota" !in lower) ->
                    "Firebase App Check rejected image generation (HTTP 403). Verify App Check attestation matches this build.\nDetail: $combined"
                "billing" in lower || "blaze" in lower || "pay-as-you-go" in lower || "quota" in lower ||
                    "resource_exhausted" in lower || "429" in lower ||
                    primaryErr is QuotaExceededException || fallbackErr is QuotaExceededException || thirdErr is QuotaExceededException ->
                    "AI image generation requires an active pay-as-you-go billing plan or available image quota.\nDetail: $combined"
                "unexpected" in lower || "permission_denied" in lower || "failed_precondition" in lower ||
                    "not found" in lower || "404" in lower || "400" in lower ->
                    "Image generation was rejected by the AI service ($combined). Note: Photo/Image generation may require pay-as-you-go billing, while Text, Music, Canvas, and Guided Learning still work."
                primaryErr is TimeoutCancellationException && fallbackErr is TimeoutCancellationException && thirdErr is TimeoutCancellationException ->
                    "Image generation timed out after 60s across all fallback engines. Please retry with a shorter prompt."
                else ->
                    "Image generation failed across all 3 AI engines ($combined)."
            }
        }
    }
}
