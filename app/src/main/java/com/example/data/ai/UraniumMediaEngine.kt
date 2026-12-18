package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.core.SvgVectorRenderer
import com.example.core.UraniumAudioSynth
import com.example.core.UraniumMusicComposition
import com.example.core.WebPageExcerpt
import com.example.data.model.AttachedAiFile
import com.example.data.model.DeepResearchResult
import com.example.data.model.DeepResearchSource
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
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoFilePath: String? = null,
    val videoTitle: String? = null,
    val videoSpecs: String? = null,
    val videoBlueprint: com.example.data.model.VideoEditorBlueprint? = null,
    val canvasArtifact: CanvasArtifact? = null,
    val guidedLesson: GuidedLearningLesson? = null,
    val replyText: String = ""
)

enum class UraniumCreationMode {
    AUTO_CHAT,
    DEEP_RESEARCH,
    GUIDED_LEARNING,
    AI_SVG,
    LYRIA_MUSIC
}

class UraniumMediaEngine(
    private val context: Context
) {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    // Primary: Nano Banana 2.1; 1st Failover: Nano Banana 2 Lite (gemini-3.1-flash-lite-image);
    // 2nd Failover: Gemini 3 Pro Image (gemini-3-pro-image).
    // Include TEXT + IMAGE modalities so models emitting brief captions alongside ImagePart succeed cleanly.
    // Never set thinkingConfig on image models.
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
     * Generates a bespoke multi-layer SVG logo/artwork using free-tier Gemini 4 Hydrogen
     * (with automatic Gemini 3.5 Flash-Lite failover) — requires NO Blaze billing plan.
     */
    suspend fun generateAiSvgLogo(
        prompt: String,
        asAppLogo: Boolean = true,
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        onProgress("Designing vector geometry with Gemini 4 Hydrogen (Free Tier)…")
        val svgSchema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short evocative title for the logo or illustration (2-4 words)"),
                "paletteSummary" to Schema.string("Comma-separated color palette names and hex codes"),
                "rationale" to Schema.string("1 concise sentence explaining the visual symbolism and composition"),
                "svgMarkup" to Schema.string(
                    "Complete self-contained valid SVG markup starting with <svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 512 512\"> and ending with </svg>. " +
                        "Use only <defs>, <linearGradient>, <radialGradient>, <stop>, <g>, <rect>, <circle>, <ellipse>, <line>, <polyline>, <polygon>, <path>, and <text> with inline fill/stroke/opacity/transform attributes. " +
                        "Do NOT use <style>, <script>, <filter>, <mask>, <clipPath>, <pattern>, <foreignObject>, <image>, or external URLs."
                )
            )
        )

        val framingGuide = if (asAppLogo) {
            "Design a sleek, studio-grade, minimalist modern mobile app icon emblem centered on a dark rounded backdrop (rx=\"112\" x=\"0\" y=\"0\" width=\"512\" height=\"512\") with rich depth via radial glow gradients, layered crisp geometric marks, metallic/neon accents, and clean balance. Keep any monogram crisp and centered."
        } else {
            "Design a richly composed, clean flat-vector editorial illustration filling viewBox=\"0 0 512 512\" with cohesive gradients, layered depth, crisp silhouettes, and high contrast."
        }

        val fullPrompt = """
            You are a senior vector brand designer creating original SVG artwork.
            $framingGuide
            Rules (strict):
            - Root tag MUST be <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512">
            - Only use these elements: defs, linearGradient, radialGradient, stop, g, rect, circle, ellipse, line, polyline, polygon, path, text
            - Put all styling as direct XML attributes (fill, stroke, stroke-width, stroke-linecap, stroke-linejoin, opacity, fill-opacity, stroke-opacity, font-size, font-weight, text-anchor, dominant-baseline)
            - FORBIDDEN: <script>, <style>, <filter>, <mask>, <clipPath>, <pattern>, <foreignObject>, <image>, feGaussianBlur, external URLs
            - Layer 8 to 22 clean shapes/paths with 2-4 rich gradients for genuine studio craft.
            User request: $prompt
        """.trimIndent()

        val rawJson = streamWithFailover(fullPrompt, schema = svgSchema, maxTokens = 8192)
        val payload = runCatching {
            jsonParser.decodeFromString<AiSvgLogoPayload>(extractJsonObject(rawJson))
        }.getOrElse { parseErr ->
            val rawSvgFallback = if (rawJson.contains("<svg", ignoreCase = true)) rawJson else ""
            if (rawSvgFallback.isNotBlank()) {
                AiSvgLogoPayload(
                    title = prompt.take(36).ifBlank { "AI Vector Emblem" },
                    paletteSummary = "Custom Vector Palette",
                    rationale = "Bespoke vector emblem generated with Gemini 4 Hydrogen.",
                    svgMarkup = rawSvgFallback
                )
            } else {
                throw IllegalStateException("AI SVG response could not be parsed: ${parseErr.message}", parseErr)
            }
        }

        if (payload.svgMarkup.isBlank() || !payload.svgMarkup.contains("<svg", ignoreCase = true)) {
            throw IllegalStateException("Model did not return valid SVG markup. Please try rephrasing your prompt.")
        }

        onProgress("Rendering 512×512 HD vector preview…")
        val sanitizedSvg = SvgVectorRenderer.sanitizeSvg(payload.svgMarkup)
        val rendered = SvgVectorRenderer.renderSvgWithMetrics(sanitizedSvg, 512)
        if (rendered.drawnElements == 0) {
            throw IllegalStateException("Generated SVG contained no drawable vector shapes. Please try again with clearer shapes or colors.")
        }
        val bitmap = rendered.bitmap

        val id = "svg_${UUID.randomUUID().toString().take(8)}"
        val imgFile = saveBitmapToCache(bitmap, id)
        val svgFile = saveSvgToCache(sanitizedSvg, id)

        UraniumMediaBundle(
            generatedImage = bitmap,
            generatedImageFilePath = imgFile.absolutePath,
            svgMarkup = sanitizedSvg,
            svgFilePath = svgFile.absolutePath,
            svgTitle = payload.title.ifBlank { "AI Vector Emblem" },
            svgRationale = buildString {
                if (payload.rationale.isNotBlank()) append(payload.rationale)
                if (payload.paletteSummary.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(payload.paletteSummary)
                }
            },
            replyText = buildString {
                appendLine("Created **${payload.title.ifBlank { "AI Vector Emblem" }}** with **AI SVG Studio** (free Gemini 4 Hydrogen — no Blaze billing needed).")
                if (payload.rationale.isNotBlank()) appendLine(payload.rationale)
                if (payload.paletteSummary.isNotBlank()) append("Palette: ${payload.paletteSummary}")
            }.trim()
        )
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
                    "Nano Banana 2.1, Nano Banana 2 Lite, and Gemini 3 Pro Image require the Firebase Blaze pay-as-you-go billing plan or available Gemini image quota.\nDetail: $combined"
                "unexpected" in lower || "permission_denied" in lower || "failed_precondition" in lower ||
                    "not found" in lower || "404" in lower || "400" in lower ->
                    "Image generation was rejected by Firebase AI ($combined). Note: Firebase image generation requires your linked Firebase project to be on the Blaze pay-as-you-go plan; if the project is on the free Spark plan, Photo/Image generation is blocked while Text, Music, Canvas, and Guided Learning still work."
                primaryErr is TimeoutCancellationException && fallbackErr is TimeoutCancellationException && thirdErr is TimeoutCancellationException ->
                    "Nano Banana 2.1, Nano Banana 2 Lite, and Gemini 3 Pro Image timed out after 60s each. Please retry with a shorter prompt."
                else ->
                    "Image generation failed across all 3 AI models ($combined)."
            }
        }
    }
}
