package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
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

data class UraniumMediaBundle(
    val generatedImage: Bitmap? = null,
    val generatedImageFilePath: String? = null,
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val canvasArtifact: CanvasArtifact? = null,
    val guidedLesson: GuidedLearningLesson? = null,
    val replyText: String = ""
)

enum class UraniumCreationMode {
    AUTO_CHAT,
    IMAGE_OR_LOGO,
    MUSIC,
    DEEP_RESEARCH,
    GUIDED_LEARNING
}

class UraniumMediaEngine(
    private val context: Context
) {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    // Primary: Nano Banana 2.1; 1st Failover: Nano Banana 2 Lite (gemini-3.1-flash-lite-image);
    // 2nd Failover: Gemini 3 Pro Image (gemini-3-pro-image).
    // Include TEXT + IMAGE modalities so models emitting brief captions alongside ImagePart succeed cleanly.
    // Never set thinkingConfig on image models.
    private val imagePrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    private val imageFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-lite-image",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

    private val imageThirdFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3-pro-image",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.TEXT, ResponseModality.IMAGE)
            }
        )
    }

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

    private val generalPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredTextConfig(ThinkingLevel.LOW, maxTokens = 4096)
        )
    }

    private val generalFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredTextConfig(ThinkingLevel.MINIMAL, maxTokens = 4096)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || "appcheck" in msg) return false
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            if ("401" in msg) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return TRANSIENT_PHRASES.any { it in msg }
    }

    private suspend fun streamWithFailover(
        prompt: String,
        schema: Schema? = null,
        maxTokens: Int = 4096
    ): String {
        com.example.core.configureAppCheck(context, null)
        val primary = if (schema == null && maxTokens == 4096) {
            generalPrimaryModel
        } else {
            Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = structuredTextConfig(ThinkingLevel.LOW, schema, maxTokens)
            )
        }
        val fallback = if (schema == null && maxTokens == 4096) {
            generalFallbackModel
        } else {
            Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = structuredTextConfig(ThinkingLevel.MINIMAL, schema, maxTokens)
            )
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary structured call timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary structured call failed (${e.message}); falling back", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val sb = StringBuilder()
            fallback.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { sb.append(it) }
            }
            sb.toString().trim()
        }
    }

    private fun downscaleReferenceBitmap(source: Bitmap, maxDimensionPx: Int = 1024): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxDimensionPx) return source
        val scale = maxDimensionPx.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    private suspend fun invokeImageModel(
        model: GenerativeModel,
        promptText: String,
        referenceBitmap: Bitmap?,
        timeoutMs: Long
    ): Bitmap {
        com.example.core.configureAppCheck(context, null)
        val safeBitmap = referenceBitmap?.let { downscaleReferenceBitmap(it) }
        val response = withTimeout(timeoutMs) {
            if (safeBitmap != null) {
                model.generateContent(
                    content {
                        image(safeBitmap)
                        text(promptText)
                    }
                )
            } else {
                model.generateContent(promptText)
            }
        }
        val candidate = response.candidates.firstOrNull()
        val parts = candidate?.content?.parts.orEmpty()
        val bitmap = parts.filterIsInstance<ImagePart>().firstOrNull()?.image
        if (bitmap != null) return bitmap
        val finishReason = candidate?.finishReason
        val blockReason = response.promptFeedback?.blockReason
        val refusalText = runCatching { response.text.orEmpty().trim() }.getOrDefault("")
        throw IllegalStateException(
            if (refusalText.isNotBlank()) "Image generation refused: $refusalText (Finish: $finishReason, Block: $blockReason)"
            else "Model completed without an image part (Finish: $finishReason, Block: $blockReason). Check prompt safety or Firebase Blaze/quota limits."
        )
    }

    private fun isAppCheckFailure(e: Throwable): Boolean {
        val text = collectCauseChainSummary(e).lowercase()
        return ("app check" in text || ("403" in text && "billing" !in text && "quota" !in text))
    }

    private suspend fun generateSingleNanoBananaImage(
        promptText: String,
        referenceBitmap: Bitmap? = null,
        onStatus: (String) -> Unit = {}
    ): Pair<Bitmap, String> {
        val primaryError: Throwable = try {
            val bmp = invokeImageModel(
                model = imagePrimaryModel,
                promptText = promptText,
                referenceBitmap = referenceBitmap,
                timeoutMs = IMAGE_PRIMARY_TIMEOUT_MS
            )
            return bmp to "Nano Banana 2.1"
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Nano Banana 2.1 timed out after ${IMAGE_PRIMARY_TIMEOUT_MS}ms; failing over to Nano Banana 2 Lite", e)
                e
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (isAppCheckFailure(e)) {
                throw IllegalStateException(formatNanoBananaError(e, null, null), e)
            }
            Log.w(TAG, "Nano Banana 2.1 failed (${e::class.java.simpleName}: ${e.message}); failing over to Nano Banana 2 Lite", e)
            e
        }

        currentCoroutineContext().ensureActive()
        onStatus("Nano Banana 2.1 unavailable — trying Nano Banana 2 Lite…")

        val fallbackError: Throwable = try {
            val bmp = invokeImageModel(
                model = imageFallbackModel,
                promptText = promptText,
                referenceBitmap = referenceBitmap,
                timeoutMs = IMAGE_FALLBACK_TIMEOUT_MS
            )
            return bmp to "Nano Banana 2 Lite"
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Nano Banana 2 Lite timed out after ${IMAGE_FALLBACK_TIMEOUT_MS}ms; failing over to Gemini 3 Pro Image", e)
                e
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (isAppCheckFailure(e)) {
                throw IllegalStateException(formatNanoBananaError(primaryError, e, null), e)
            }
            Log.w(TAG, "Nano Banana 2 Lite failed (${e::class.java.simpleName}: ${e.message}); failing over to Gemini 3 Pro Image", e)
            e
        }

        currentCoroutineContext().ensureActive()
        onStatus("Nano Banana 2 Lite unavailable — trying Gemini 3 Pro Image…")

        return try {
            val bmp = invokeImageModel(
                model = imageThirdFallbackModel,
                promptText = promptText,
                referenceBitmap = referenceBitmap,
                timeoutMs = IMAGE_THIRD_FALLBACK_TIMEOUT_MS
            )
            bmp to "Gemini 3 Pro Image"
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                throw IllegalStateException(formatNanoBananaError(primaryError, fallbackError, e), e)
            }
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(formatNanoBananaError(primaryError, fallbackError, e), e)
        }
    }

    suspend fun generateImageOrLogo(
        prompt: String,
        referenceBitmap: Bitmap? = null,
        asAppLogo: Boolean = false,
        onProgress: (String) -> Unit = {}
    ): UraniumMediaBundle = withContext(Dispatchers.IO) {
        val fullPrompt = if (asAppLogo) {
            "Design a sleek, high-craft minimalist modern mobile app icon emblem on a dark frosted glass backdrop, centered composition, no text clutter: $prompt"
        } else {
            prompt
        }

        val (bitmap, usedModelLabel) = generateSingleNanoBananaImage(
            promptText = fullPrompt,
            referenceBitmap = referenceBitmap,
            onStatus = onProgress
        )
        val imgFile = saveBitmapToCache(bitmap, "img_${UUID.randomUUID().toString().take(8)}")

        UraniumMediaBundle(
            generatedImage = bitmap,
            generatedImageFilePath = imgFile.absolutePath,
            replyText = buildString {
                appendLine("Generated ${if (asAppLogo) "custom app emblem" else "image"} with $usedModelLabel (Eclipse AI 5 Uranium).")
                append("Use the controls below to save, share, or apply it as your app logo.")
            }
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

    private fun saveBitmapToCache(bitmap: Bitmap, fileId: String): File {
        val dir = File(context.cacheDir, "uranium_images").apply { mkdirs() }
        val outFile = File(dir, "$fileId.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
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
