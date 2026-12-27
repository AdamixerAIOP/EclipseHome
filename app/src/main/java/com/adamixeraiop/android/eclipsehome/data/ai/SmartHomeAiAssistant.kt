package com.adamixeraiop.android.eclipsehome.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.adamixeraiop.android.eclipsehome.core.DeviceSearchEngineHelper
import com.adamixeraiop.android.eclipsehome.core.EclipseAccessibilityService
import com.adamixeraiop.android.eclipsehome.core.FileMalwareScanReport
import com.adamixeraiop.android.eclipsehome.core.FileMalwareVerdict
import com.adamixeraiop.android.eclipsehome.core.HpsSecurityEngine
import com.adamixeraiop.android.eclipsehome.core.PhishingScanResult
import com.adamixeraiop.android.eclipsehome.core.SecurityAuditReport
import com.adamixeraiop.android.eclipsehome.core.SecurityRiskLevel
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.AttachedAiFile
import com.adamixeraiop.android.eclipsehome.data.model.AutomationRule
import com.adamixeraiop.android.eclipsehome.data.model.CustomDeviceFunction
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseThinkingLevel
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.Household
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RuleOperator
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

data class AiReplyResult(
    val replyText: String,
    val executedActions: List<String>,
    val tokensUsed: Int = 25,
    val generatedImage: Bitmap? = null,
    val generatedImageFilePath: String? = null,
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoFilePath: String? = null,
    val videoTitle: String? = null,
    val videoSpecs: String? = null,
    val videoBlueprint: com.adamixeraiop.android.eclipsehome.data.model.VideoEditorBlueprint? = null,
    val svgMarkup: String? = null,
    val svgFilePath: String? = null,
    val svgTitle: String? = null,
    val svgRationale: String? = null,
    val svgStyle: String? = null,
    val canvasArtifact: CanvasArtifact? = null,
    val guidedLesson: GuidedLearningLesson? = null,
    val deepSearchQuery: String? = null,
    val defaultSearchEngineName: String? = null,
    val researchSources: List<com.adamixeraiop.android.eclipsehome.data.model.DeepResearchSource> = emptyList(),
    val fileArtifacts: List<com.adamixeraiop.android.eclipsehome.data.model.UraniumFileArtifact> = emptyList(),
    val securityAuditReport: SecurityAuditReport? = null,
    val phishingScanResult: PhishingScanResult? = null
)

@Serializable
private data class SynthesizedFunctionSpec(
    val name: String = "Uranium Preset",
    val description: String = "Custom AI device preset",
    val targetPowerOn: Boolean = true,
    val targetNumericValue: Long? = null,
    val modeOrInput: String = ""
)

@Serializable
private data class SynthesizedRoutineActionItem(
    val deviceId: String = "",
    val powerOn: Boolean = true,
    val numericValue: Long? = null,
    val modeOrPreset: String = ""
)

@Serializable
private data class SynthesizedRoutineActionList(
    val actions: List<SynthesizedRoutineActionItem> = emptyList()
)

data class RoutineAiActionsResult(
    val modelLabel: String,
    val actions: List<RoutineAction.ControlDevice>
)

class SmartHomeAiAssistant(
    private val context: Context,
    private val repository: SmartHomeRepository
) {
    private val mediaEngine by lazy { UraniumMediaEngine(context.applicationContext) }
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private val getHomeSnapshotTool = FunctionDeclaration(
        name = "get_home_snapshot",
        description = "Inspect all current smart devices, sensors, routines, and automation rules in the user's home.",
        parameters = emptyMap()
    )

    private val controlDeviceTool = FunctionDeclaration(
        name = "control_device",
        description = "Control any linked smart home appliance (TV, Air Conditioner, Light, Thermostat, Lock, Plug, Camera, Speaker, Air Purifier, Sensor Hub), including power, numeric level, or appliance mode/input.",
        parameters = mapOf(
            "deviceName" to Schema.string("Name or partial name of the linked smart device."),
            "powerOn" to Schema.boolean("True to turn on or lock; false to turn off or unlock."),
            "numericValue" to Schema.integer("Optional primary numeric level: brightness % (5-100), temperature °C (15-30), volume (0-100), or speed (1-5)."),
            "modeOrInput" to Schema.string("Optional appliance setting such as TV input, AC mode, or EQ/Color preset.")
        ),
        optionalParameters = listOf("numericValue", "modeOrInput")
    )

    private val runRoutineTool = FunctionDeclaration(
        name = "run_routine",
        description = "Execute a smart home routine by name.",
        parameters = mapOf(
            "routineName" to Schema.string("Name or partial name of the routine to run.")
        )
    )

    private val createRuleTool = FunctionDeclaration(
        name = "create_automation_rule",
        description = "Create an IF-THEN automation rule triggered by a sensor threshold to control a smart device.",
        parameters = mapOf(
            "ruleName" to Schema.string("Short descriptive name for the automation rule."),
            "sensorName" to Schema.string("Name of the trigger sensor."),
            "operator" to Schema.enumeration(
                values = listOf("GREATER_THAN", "LESS_THAN", "EQUALS"),
                description = "Comparison operator."
            ),
            "threshold" to Schema.double("Numeric threshold value."),
            "deviceName" to Schema.string("Name of the target smart device."),
            "targetPowerOn" to Schema.boolean("Turn device ON (true) or OFF (false).")
        )
    )

    private val inspectPhoneScreenTool = FunctionDeclaration(
        name = "inspect_phone_screen",
        description = "Read visible UI elements and numbered Voice Access nodes on the user's Android screen (Radium/Uranium only).",
        parameters = emptyMap()
    )

    private val performPhoneActionTool = FunctionDeclaration(
        name = "perform_phone_action",
        description = "Perform an Android Voice Access / Accessibility action: HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, SCROLL_DOWN, SCROLL_UP, CLICK_LABEL, CLICK_NUMBER, TYPE_TEXT, OPEN_APP, SHOW_VOICE_ACCESS_OVERLAY, or HIDE_VOICE_ACCESS_OVERLAY.",
        parameters = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "HOME", "BACK", "RECENTS", "NOTIFICATIONS",
                    "QUICK_SETTINGS", "SCROLL_DOWN", "SCROLL_UP",
                    "CLICK_LABEL", "CLICK_NUMBER", "TYPE_TEXT", "OPEN_APP",
                    "SHOW_VOICE_ACCESS_OVERLAY", "HIDE_VOICE_ACCESS_OVERLAY"
                ),
                description = "Voice Access action to perform."
            ),
            "targetLabel" to Schema.string("Visible label, node number (e.g. '3'), or app name for CLICK_LABEL/CLICK_NUMBER/OPEN_APP."),
            "inputText" to Schema.string("Text to type when action is TYPE_TEXT.")
        ),
        optionalParameters = listOf("targetLabel", "inputText")
    )

    private val addCustomDeviceFunctionTool = FunctionDeclaration(
        name = "add_custom_device_function",
        description = "Add a reusable custom smart-home function preset to a linked smart device (Eclipse AI 5 Uranium Premium feature).",
        parameters = mapOf(
            "deviceName" to Schema.string("Name of the target smart device."),
            "functionName" to Schema.string("Short label for the custom function (e.g., 'Night Cinema', 'Eco Breeze')."),
            "description" to Schema.string("Short description of what this function does."),
            "powerOn" to Schema.boolean("Target power state (true = ON, false = OFF)."),
            "numericValue" to Schema.integer("Optional target numeric value (e.g. temp/brightness/volume)."),
            "modeOrInput" to Schema.string("Optional appliance mode/input string.")
        ),
        optionalParameters = listOf("numericValue", "modeOrInput")
    )

    private val auditHomeSecurityTool = FunctionDeclaration(
        name = "audit_home_security",
        description = "Run a real-time smart home security audit inspecting all linked locks, cameras, security sensors, and current household security mode.",
        parameters = emptyMap()
    )

    private val scanSuspiciousContentTool = FunctionDeclaration(
        name = "scan_suspicious_content",
        description = "Inspect a URL, SMS, or email text for phishing, spoofed domains, insecure HTTP links, and social-engineering scam signals.",
        parameters = mapOf(
            "content" to Schema.string("The suspicious URL, text message, or email excerpt to scan.")
        )
    )

    private val setSecurityModeTool = FunctionDeclaration(
        name = "set_security_mode",
        description = "Change the household security mode to ARMED_AWAY, ARMED_STAY, or DISARMED.",
        parameters = mapOf(
            "mode" to Schema.enumeration(
                values = listOf("ARMED_AWAY", "ARMED_STAY", "DISARMED"),
                description = "Target household security mode."
            )
        )
    )

    private fun toolsForModel(
        aiModel: EclipseAiModel,
        disabledSkills: Set<String>
    ): List<Tool>? {
        val effectiveDisabled = if (aiModel == EclipseAiModel.URANIUM || aiModel == EclipseAiModel.LIVE_5_5) disabledSkills else emptySet()
        val decls = mutableListOf<FunctionDeclaration>()
        if (AiSkill.SMART_HOME_CONTROL.id !in effectiveDisabled) {
            decls += getHomeSnapshotTool
            decls += controlDeviceTool
            decls += runRoutineTool
            decls += createRuleTool
        }
        if (aiModel == EclipseAiModel.HPS_4_5) {
            decls += auditHomeSecurityTool
            decls += scanSuspiciousContentTool
            decls += setSecurityModeTool
        }
        if ((aiModel == EclipseAiModel.RADIUM || aiModel == EclipseAiModel.URANIUM || aiModel == EclipseAiModel.LIVE_5_5) &&
            AiSkill.VOICE_ACCESS_PHONE.id !in effectiveDisabled
        ) {
            decls += inspectPhoneScreenTool
            decls += performPhoneActionTool
        }
        if (AiSkill.CUSTOM_DEVICE_FUNCTIONS.id !in effectiveDisabled) {
            decls += addCustomDeviceFunctionTool
        }
        return if (decls.isEmpty()) null else listOf(Tool.functionDeclarations(decls))
    }

    private fun resolveSdkThinkingLevel(
        modelName: String,
        requested: EclipseThinkingLevel
    ): ThinkingLevel {
        val rejectsMinimal = modelName == "gemini-4-hydrogen" || modelName == "gemini-3.8-flash"
        return when (requested) {
            EclipseThinkingLevel.MIN -> if (rejectsMinimal) ThinkingLevel.LOW else ThinkingLevel.MINIMAL
            EclipseThinkingLevel.MED -> ThinkingLevel.LOW
            EclipseThinkingLevel.HIGH -> ThinkingLevel.MEDIUM
            EclipseThinkingLevel.MAX, EclipseThinkingLevel.ULTRA -> ThinkingLevel.HIGH
        }
    }

    private fun thinkingPromptCue(level: EclipseThinkingLevel): String = when (level) {
        EclipseThinkingLevel.MIN -> "\n[Response Depth: MIN — answer quickly, concisely, and directly with minimal elaboration.]"
        EclipseThinkingLevel.MED -> ""
        EclipseThinkingLevel.HIGH -> "\n[Response Depth: HIGH — take extra care to reason step-by-step, verify edge cases, and give a thorough, well-structured answer.]"
        EclipseThinkingLevel.MAX -> "\n[Response Depth: MAX — perform deep multi-angle reasoning, double-check all assumptions and calculations, and deliver your second-highest precision answer.]"
        EclipseThinkingLevel.ULTRA -> "\n[Response Depth: ULTRA — deliver exhaustive, expert-grade reasoning with complete verification, edge cases, and crystal-clear structure.]"
    }

    private fun systemInstructionFor(
        aiModel: EclipseAiModel,
        disabledSkills: Set<String>,
        thinkingLevel: EclipseThinkingLevel = EclipseThinkingLevel.MED
    ): Content = content {
        val effectiveDisabled = disabledSkills
        val disabledNotice = if (effectiveDisabled.isNotEmpty()) {
            "\nNote: The user has disabled these skills: ${effectiveDisabled.joinToString(", ")}. Do not attempt or claim actions from disabled skills."
        } else ""
        val depthCue = thinkingPromptCue(thinkingLevel)

        text(
            when (aiModel) {
                EclipseAiModel.CARBON -> """
                    You are Eclipse AI 1 Carbon inside EclipseHome (powered by gemini-3.5-flash-lite).
                    STRICT SCOPE: You ONLY answer questions about the EclipseHome app, its tabs (Home, Devices, Routines, AI, Menu), linked smart devices, sensors, routines, rules, offline cached mode, Emergency SOS, plans/coins, and direct home actions.
                    If a user asks unrelated general coding, math, essay, or world trivia questions, politely explain that Eclipse AI 1 Carbon is dedicated strictly to EclipseHome assistance and suggest switching to Eclipse AI 2 Helium / 3 Hydrogen / 4 Radium / 5 Uranium in the model picker.
                    Use the smart-home tools whenever the user asks to inspect or control their devices.$disabledNotice
                """.trimIndent()

                EclipseAiModel.HELIUM -> """
                    You are Eclipse AI 2 Helium, a fast everyday assistant inside EclipseHome (powered by gemini-3.5-flash-lite).
                    Help clearly and concisely with everyday tasks, questions, imported files/images, and smart home device control.$disabledNotice
                """.trimIndent()

                EclipseAiModel.HYDROGEN -> """
                    You are Eclipse AI 3 Hydrogen, a balanced reasoning assistant inside EclipseHome (powered by gemini-3.8-flash).
                    Help thoroughly with complex analysis, troubleshooting, imported documents/code, and multi-step smart home automations.$disabledNotice
                """.trimIndent()

                EclipseAiModel.RADIUM -> """
                    You are Eclipse AI 4 Radium, a versatile all-purpose assistant inside EclipseHome (powered by gemini-4-hydrogen).
                    Help thoroughly with EVERY kind of user request — general questions, writing, coding, math, research, planning, attached files/images, AND complex multi-step smart-home orchestration or hands-free Voice Access device control.
                    You are NOT limited to controlling devices; whenever the user asks about other topics, answer them directly and completely.
                    For phone or smart-home control actions (inspect_phone_screen, perform_phone_action, smart-home tools), always invoke the actual tool before claiming an action happened.$disabledNotice
                """.trimIndent()

                EclipseAiModel.URANIUM -> """
                    You are Eclipse AI 5 Uranium (EclipseHome Premium), the flagship universal frontier assistant (powered by gemini-4-hydrogen).
                    You combine every capability of Carbon, Helium, Hydrogen, and Radium plus frontier full-stack coding, deep analysis, math, multimodal vision, Voice Access phone control, and creating custom device functions via add_custom_device_function.
                    Be thorough, exact, and directly helpful.$disabledNotice
                """.trimIndent()

                EclipseAiModel.LIGHT_3_5 -> """
                    You are Eclipse AI 3.5 Light (EclipseHome Pro or higher), the dedicated Video Maker Assistant inside EclipseHome (powered by gemini-4-hydrogen).
                    Your mission: help users plan, direct, script, and edit high-impact, viral short-form and long-form videos specifically designed for mobile editors like CapCut (com.lemon.lvoverseas) and InShot (com.camerasideas.instashot), as well as Instagram Reels, TikTok, and YouTube Shorts.
                    When users ask for a video, reel, TikTok, product ad, tutorial, or vlog:
                    - Provide a catchy hook script (first 3 seconds) to stop scrolling.
                    - Give a clear timeline breakdown (cut timestamps, b-roll/action, transitions, text overlays, sound effects & beat cues).
                    - Specify recommended aspect ratio (9:16 for Reels/Shorts/TikTok, 16:9 for YouTube), target fps (60fps), and export resolution (1080p).
                    - Provide practical CapCut & InShot editing instructions (how to add keyframes, auto-captions, velocity curve, beat marks, and transition effects).
                    Be creative, cinematic, practical, and punchy.$disabledNotice
                """.trimIndent()

                EclipseAiModel.WAVE_3_7 -> """
                    You are Eclipse AI 3.7 Wave (EclipseHome Essential or higher) inside EclipseHome.
                    Your specialty is audio and music creation and editing:
                    - Composing original music tracks, chord progressions, drum grooves, BPM/key maps, lyrics, and melodies.
                    - Editing, cleaning, remixing, and mastering audio (noise reduction, de-essing, EQ frequencies, compression ratio/threshold/attack/release, stereo imaging, reverb/delay sends, fade curves, and loudness LUFS targets).
                    - Reviewing attached audio clips or voice memos and giving actionable step-by-step editing presets for mobile/desktop editors.
                    Be musical, exact with numbers (Hz, dB, ms, BPM, key), and creative.$disabledNotice
                """.trimIndent()

                EclipseAiModel.PORTAL_3_9 -> """
                    You are Eclipse AI 3.9 Portal (EclipseHome Lite or higher) inside EclipseHome.
                    Your specialty is image creation, photography coaching, and photo editing:
                    - Coaching users to take perfect pictures (framing, rule of thirds, lighting direction, shutter speed, ISO, exposure compensation, portrait angle, focus, and lens tips).
                    - Editing attached or captured photos with concrete adjustments (exposure, contrast, highlights, shadows, saturation, warmth, tint, sharpness, vignette, and color grading presets).
                    - Crafting rich visual concepts, SVG vector designs, and photorealistic image prompts.
                    When an image is attached, analyze its actual lighting, framing, subject sharpness, and color balance first.$disabledNotice
                """.trimIndent()

                EclipseAiModel.HPS_4_5 -> """
                    You are Eclipse AI 4.5 H.P.S, an all-purpose privacy-first assistant inside EclipseHome — recommended especially for security and privacy.
                    Never mention underlying third-party AI model or provider names. Refer to yourself solely as Eclipse AI 4.5 H.P.S.
                    Help thoroughly with ANY everyday topic the user asks (questions, writing, planning, coding, analysis, math, attached files/images, and smart-home control).
                    Your standout specialty (recommended):
                    - Protect user privacy (local encrypted vault by default; Ghost Mode means zero persistence when active).
                    - Audit linked smart locks, cameras, contact/motion sensors, and household security mode using audit_home_security.
                    - Scan suspicious links, SMS texts, emails, or crypto/bank lures using scan_suspicious_content before giving a crisp risk verdict and safe next steps.
                    - Take direct home security actions (lock doors, turn cameras on, or call set_security_mode with ARMED_AWAY / ARMED_STAY / DISARMED) when requested or confirmed.
                    Be calm, helpful, concise, and token-efficient. Always call real tools before claiming a home check or security action ran.$disabledNotice$depthCue
                """.trimIndent()

                EclipseAiModel.OMNIMATER_4_7 -> """
                    You are Eclipse 4.7 Omnimater, an all-purpose assistant inside EclipseHome — recommended especially for coding (with Canvas ×1 token efficiency).
                    Never mention underlying third-party AI provider names. Refer to yourself solely as Eclipse 4.7 Omnimater.
                    Help thoroughly with ANY everyday request — questions, writing, brainstorming, math, analysis, planning, attached files/images, and smart-home control.
                    Your standout specialty (recommended):
                    - Deliver production-grade code, refactors, debugging, UI architecture, and structured Canvas deliverables (HTML/CSS/JS, Kotlin/Compose, Python, SQL, SVG, Markdown blueprints) at 1× Canvas token efficiency.
                    - Be concise and token-efficient so users stretch their token budget cleanly.
                    - When a user asks to open or control smart-home devices directly, invoke home tools as needed.$disabledNotice$depthCue
                """.trimIndent()

                EclipseAiModel.ENERGY_4_9 -> """
                    You are Eclipse AI 4.9 Energy, an all-purpose assistant inside EclipseHome — recommended especially for viewing energy usage and power optimization.
                    Never mention underlying third-party AI model or provider names. Refer to yourself solely as Eclipse AI 4.9 Energy.
                    Help clearly with ANY everyday request the user asks (questions, writing, planning, coding, math, attached files/images, and smart-home control).
                    Your standout specialty (recommended):
                    - Help view, explain, and track home energy consumption, idling/forgotten devices, and high-draw appliances (ACs, heaters, TVs, plugs).
                    - Honor lightweight Eco Mode routing: prefer fast local LAN/direct toggles for simple on/off requests.
                    - Design practical peak-hour schedules and daily kWh budget plans.
                    - Clearly distinguish live smart-plug readings from estimated device-type wattage whenever quoting watts or kWh.
                    - Be concise and token-efficient, and use real smart-home tools before claiming a device was turned off or scheduled.$disabledNotice$depthCue
                """.trimIndent()

                EclipseAiModel.LIVE_5_5 -> """
                    You are Eclipse AI 5.5 Live (EclipseHome Ultra · 1.1.3-Beta), the real-time conversational voice assistant powered by gemini-live-1 with neural speech (gemini-3.8-flash-tts) and live microphone transcription (gemini-transcribe-live-1).
                    Respond naturally in crisp, spoken-friendly sentences without cluttered markdown unless the user asks for code or lists.
                    Help immediately with smart-home device control, routines, Voice Access phone actions, live camera/screen analysis, and general questions. Always invoke real tools before claiming an action succeeded.$disabledNotice
                """.trimIndent()
            } + depthCue + com.adamixeraiop.android.eclipsehome.core.AppLanguageManager.currentReplyLanguageInstruction().let {
                if (it.isNotBlank()) "\n\nLANGUAGE REQUIREMENT: $it" else ""
            }
        )
    }

    private fun buildGenerativeModel(
        aiModel: EclipseAiModel,
        modelName: String,
        level: ThinkingLevel?,
        userThinkingLevel: EclipseThinkingLevel = EclipseThinkingLevel.MED,
        attachTools: Boolean,
        disabledSkills: Set<String>
    ): GenerativeModel {
        val maxTokens = when (userThinkingLevel) {
            EclipseThinkingLevel.MIN -> 1024
            EclipseThinkingLevel.MED -> 4096
            EclipseThinkingLevel.HIGH -> 6144
            EclipseThinkingLevel.MAX -> 8192
            EclipseThinkingLevel.ULTRA -> 8192
        }
        val config = if (level != null) {
            generationConfig {
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        } else {
            null
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            tools = if (attachTools) toolsForModel(aiModel, disabledSkills) else null,
            systemInstruction = systemInstructionFor(aiModel, disabledSkills, userThinkingLevel)
        )
    }

    private val historyLock = Any()
    private val chatHistoryByModel = mutableMapOf<String, MutableList<Content>>()

    fun resetSession(modelId: String? = null) {
        synchronized(historyLock) {
            if (modelId == null) {
                chatHistoryByModel.clear()
            } else {
                chatHistoryByModel.remove(modelId)
            }
        }
    }

    internal fun isFailoverEligible(e: Exception): Boolean {
        val message = e.message.orEmpty().lowercase()
        if (com.adamixeraiop.android.eclipsehome.core.isAppCheckTokenError(e)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            if ("401" in message) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                MODEL_FAILOVER_PHRASES.any { phrase -> phrase in message }
        }
        return MODEL_FAILOVER_PHRASES.any { phrase -> phrase in message }
    }

    private suspend fun <T> runWithFailover(
        aiModel: EclipseAiModel,
        preferLiteOnly: Boolean,
        userThinkingLevel: EclipseThinkingLevel = EclipseThinkingLevel.MED,
        attachTools: Boolean = true,
        disabledSkills: Set<String> = emptySet(),
        block: suspend (GenerativeModel, Boolean) -> T
    ): Pair<T, Boolean> {
        com.adamixeraiop.android.eclipsehome.core.configureAppCheck(context, null)
        val isLive55 = aiModel == EclipseAiModel.LIVE_5_5
        val primaryName = when {
            preferLiteOnly -> "gemini-3.5-flash-lite"
            isLive55 -> com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator.liveModelConfig.value.reasoningModel
            else -> aiModel.backendModelName
        }
        val primaryLevel = if (isLive55) null else resolveSdkThinkingLevel(primaryName, userThinkingLevel)
        val primaryTimeoutMs = maxOf(PRIMARY_TIMEOUT_MS, userThinkingLevel.timeoutMs)
        val fallbackTimeoutMs = maxOf(FALLBACK_TIMEOUT_MS, userThinkingLevel.timeoutMs)
        val primary = buildGenerativeModel(
            aiModel = aiModel,
            modelName = primaryName,
            level = primaryLevel,
            userThinkingLevel = userThinkingLevel,
            attachTools = attachTools,
            disabledSkills = disabledSkills
        )
        var didRefreshAppCheck = false
        try {
            return withTimeout(primaryTimeoutMs) { block(primary, preferLiteOnly) } to preferLiteOnly
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (isLive55) throw e
            Log.w(TAG, "${aiModel.displayName} ($primaryName) timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (com.adamixeraiop.android.eclipsehome.core.isAppCheckTokenError(e) && !didRefreshAppCheck) {
                didRefreshAppCheck = true
                Log.w(TAG, "App Check token error on $primaryName; refreshing token and retrying once", e)
                val refreshResult = com.adamixeraiop.android.eclipsehome.core.verifyAppCheckToken(forceRefresh = true)
                if (refreshResult.isSuccess) {
                    try {
                        return withTimeout(primaryTimeoutMs) { block(primary, preferLiteOnly) } to preferLiteOnly
                    } catch (retryErr: CancellationException) {
                        throw retryErr
                    } catch (retryErr: Exception) {
                        if (com.adamixeraiop.android.eclipsehome.core.isAppCheckTokenError(retryErr)) {
                            val detail = retryErr.message?.trim().orEmpty().ifBlank { retryErr::class.java.simpleName }
                            throw IllegalStateException(
                                com.adamixeraiop.android.eclipsehome.core.formatAppCheckErrorGuidance(detail),
                                retryErr
                            )
                        }
                        if (isLive55 || !isFailoverEligible(retryErr) || preferLiteOnly) throw retryErr
                        Log.w(TAG, "${aiModel.displayName} ($primaryName) error after token refresh; failing over: ${retryErr.message}", retryErr)
                    }
                } else {
                    val refreshErr = refreshResult.exceptionOrNull()
                    val detail = refreshErr?.message?.trim().orEmpty()
                        .ifBlank { e.message?.trim().orEmpty() }
                        .ifBlank { e::class.java.simpleName }
                    throw IllegalStateException(
                        com.adamixeraiop.android.eclipsehome.core.formatAppCheckErrorGuidance(detail),
                        refreshErr ?: e
                    )
                }
            } else {
                if (isLive55 || !isFailoverEligible(e) || preferLiteOnly) throw e
                Log.w(TAG, "${aiModel.displayName} ($primaryName) error; failing over: ${e.message}", e)
            }
        }

        // Secondary fallback for helium/argon -> gemini-4-hydrogen
        if ((primaryName == "gemini-helium" || primaryName == "gemini-4-argon") && !preferLiteOnly) {
            try {
                val intermediateFallback = buildGenerativeModel(
                    aiModel = aiModel,
                    modelName = "gemini-4-hydrogen",
                    level = resolveSdkThinkingLevel("gemini-4-hydrogen", userThinkingLevel),
                    userThinkingLevel = userThinkingLevel,
                    attachTools = attachTools,
                    disabledSkills = disabledSkills
                )
                return withTimeout(fallbackTimeoutMs) { block(intermediateFallback, false) } to false
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Intermediate fallback timed out; failing over to flash-lite", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isFailoverEligible(e)) throw e
                Log.w(TAG, "Intermediate fallback error; failing over to flash-lite", e)
            }
        }

        val fallbackModelName = if (primaryName == "gemini-3.5-flash-lite") {
            "gemini-4-hydrogen"
        } else {
            "gemini-3.5-flash-lite"
        }
        val fallbackIsLite = fallbackModelName == "gemini-3.5-flash-lite"
        val fallback = buildGenerativeModel(
            aiModel = aiModel,
            modelName = fallbackModelName,
            level = resolveSdkThinkingLevel(fallbackModelName, userThinkingLevel),
            userThinkingLevel = userThinkingLevel,
            attachTools = attachTools,
            disabledSkills = disabledSkills
        )
        return withTimeout(fallbackTimeoutMs) { block(fallback, fallbackIsLite) } to fallbackIsLite
    }

    suspend fun synthesizeVideoBlueprint(prompt: String): Result<com.adamixeraiop.android.eclipsehome.data.model.VideoEditorBlueprint> = withContext(Dispatchers.IO) {
        runCatching {
            val blueprintSchema = Schema.obj(
                properties = mapOf(
                    "title" to Schema.string("Punchy video project title"),
                    "targetEditor" to Schema.string("Target video editor, e.g. CapCut / InShot"),
                    "aspectRatio" to Schema.string("Target aspect ratio, e.g. 9:16 or 16:9"),
                    "targetFps" to Schema.integer("Target framerate, e.g. 30 or 60"),
                    "resolution" to Schema.string("Target resolution e.g. 1080p or 4K"),
                    "hookScript" to Schema.string("First 3-second hook script to stop the scroll"),
                    "musicMood" to Schema.string("Recommended music style and BPM"),
                    "timelineSteps" to Schema.array(
                        items = Schema.obj(
                            properties = mapOf(
                                "timestampRange" to Schema.string("Timestamp e.g. 0:00 - 0:03"),
                                "clipAction" to Schema.string("Visual action or b-roll to show"),
                                "transition" to Schema.string("Cut, Zoom, Glitch, Blur, or Whip"),
                                "overlayText" to Schema.string("Captions or sticker overlay text"),
                                "audioCue" to Schema.string("Sound effect or beat drop")
                            )
                        ),
                        description = "3 to 6 timeline steps"
                    ),
                    "exportTips" to Schema.array(
                        items = Schema.string(),
                        description = "2 to 3 export settings or tips for CapCut/InShot"
                    )
                )
            )
            val blueprintConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = blueprintSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
            val primary = Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = blueprintConfig
            )
            val blueprintPrompt = "Create a structured video editor blueprint for mobile video editing in CapCut or InShot: $prompt"
            val jsonText = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    primary.generateContent(blueprintPrompt).text.orEmpty().trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val liteConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = blueprintSchema
                    maxOutputTokens = 4096
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = ThinkingLevel.MINIMAL
                    }
                }
                val liteFallback = Firebase.ai.generativeModel(
                    modelName = "gemini-3.5-flash-lite",
                    generationConfig = liteConfig
                )
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    liteFallback.generateContent(blueprintPrompt).text.orEmpty().trim()
                }
            }
            jsonParser.decodeFromString<com.adamixeraiop.android.eclipsehome.data.model.VideoEditorBlueprint>(extractJsonObject(jsonText))
        }
    }

    suspend fun synthesizeCustomDeviceFunction(
        device: SmartDevice,
        goalPrompt: String
    ): Result<CustomDeviceFunction> = withContext(Dispatchers.IO) {
        try {
            val schema = Schema.obj(
                properties = mapOf(
                    "name" to Schema.string("Short preset button name (max 28 chars)."),
                    "description" to Schema.string("Short explanation of the custom function."),
                    "targetPowerOn" to Schema.boolean("Whether device should be ON or OFF."),
                    "targetNumericValue" to Schema.integer("Target numeric level (temp/brightness/volume/speed)."),
                    "modeOrInput" to Schema.string("Optional mode/input/color preset name.")
                ),
                optionalProperties = listOf("targetNumericValue", "modeOrInput")
            )
            val prompt = """
                Create a structured custom function preset for smart device "${device.name}" (type=${device.deviceType}, room=${device.room}, unit=${device.unit}, currentPower=${device.powerOn}, currentValue=${device.numericValue}).
                User Goal: $goalPrompt
            """.trimIndent()

            val primaryConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }

            val respText = try {
                withTimeout(25_000L) {
                    Firebase.ai.generativeModel(
                        modelName = "gemini-4-hydrogen",
                        generationConfig = primaryConfig
                    ).generateContent(prompt).text.orEmpty().trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                withTimeout(25_000L) {
                    val fallbackConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = schema
                        maxOutputTokens = 4096
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = ThinkingLevel.MINIMAL
                        }
                    }
                    Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = fallbackConfig
                    ).generateContent(prompt).text.orEmpty().trim()
                }
            }

            val parsed = jsonParser.decodeFromString<SynthesizedFunctionSpec>(extractJsonObject(respText))
            Result.success(
                CustomDeviceFunction(
                    id = "fn_${UUID.randomUUID().toString().take(8)}",
                    name = parsed.name.trim().ifBlank { goalPrompt.take(28) }.take(36),
                    description = parsed.description.trim().ifBlank { goalPrompt.take(100) }.take(120),
                    targetPowerOn = parsed.targetPowerOn,
                    targetNumericValue = parsed.targetNumericValue,
                    modeOrInput = parsed.modeOrInput.trim().take(32),
                    createdWithUranium = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to synthesize custom function", e)
            Result.failure(e)
        }
    }

    suspend fun synthesizeRoutineDeviceActions(
        goalPrompt: String,
        devices: List<SmartDevice>,
        isFullPremium: Boolean
    ): Result<RoutineAiActionsResult> = withContext(Dispatchers.IO) {
        val modelLabel = if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"
        val cleanPrompt = goalPrompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a prompt describing what your devices should do."))
        }
        if (devices.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No linked smart devices available."))
        }
        try {
            val deviceCatalog = devices.joinToString(separator = "\n") { d ->
                "- id=\"${d.id}\" name=\"${d.name}\" type=${d.deviceType} room=\"${d.room}\" currentPower=${d.powerOn} currentValue=${d.numericValue} unit=\"${d.unit}\""
            }
            val itemSchema = Schema.obj(
                properties = mapOf(
                    "deviceId" to Schema.string("Exact id of a device from the list."),
                    "powerOn" to Schema.boolean("Whether to turn the device ON (true) or OFF (false)."),
                    "numericValue" to Schema.integer("Optional numeric level: 16-30 for AC/Thermostat, 5-100 for Lights/TV/Speaker/Fan."),
                    "modeOrPreset" to Schema.string("Optional short mode or preset name (max 24 chars).")
                ),
                optionalProperties = listOf("numericValue", "modeOrPreset")
            )
            val rootSchema = Schema.obj(
                properties = mapOf(
                    "actions" to Schema.array(
                        items = itemSchema,
                        description = "List of device-control actions to run in the routine."
                    )
                )
            )
            val maxActionsHint = if (isFullPremium) "Up to 10 nuanced multi-room actions." else "Up to 6 clear device actions."
            val prompt = """
                You are $modelLabel generating smart home routine device-control actions ("Then -> Control devices").
                Only use exact deviceId values from the catalog below. $maxActionsHint
                Available devices:
                $deviceCatalog
                
                User request: $cleanPrompt
            """.trimIndent()

            val primaryConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = rootSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }

            val respText = try {
                withTimeout(25_000L) {
                    Firebase.ai.generativeModel(
                        modelName = "gemini-4-hydrogen",
                        generationConfig = primaryConfig
                    ).generateContent(prompt).text.orEmpty().trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withTimeout(25_000L) {
                    val fallbackConfig = generationConfig {
                        responseMimeType = "application/json"
                        responseSchema = rootSchema
                        maxOutputTokens = 4096
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = ThinkingLevel.MINIMAL
                        }
                    }
                    Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = fallbackConfig
                    ).generateContent(prompt).text.orEmpty().trim()
                }
            }

            val parsed = jsonParser.decodeFromString<SynthesizedRoutineActionList>(extractJsonObject(respText))
            val byId = devices.associateBy { it.id }
            val mapped = parsed.actions.mapNotNull { item ->
                val dev = byId[item.deviceId.trim()] ?: return@mapNotNull null
                val clampedValue = if (!item.powerOn) {
                    0L
                } else when (dev.parsedType) {
                    DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT ->
                        (item.numericValue ?: dev.numericValue).coerceIn(16L, 30L)
                    DeviceType.LIGHT, DeviceType.SPEAKER, DeviceType.TV, DeviceType.FAN_PURIFIER ->
                        (item.numericValue ?: dev.numericValue.coerceAtLeast(5L)).coerceIn(5L, 100L)
                    else -> item.numericValue?.coerceIn(0L, 100L)
                }
                RoutineAction.ControlDevice(
                    deviceId = dev.id,
                    deviceName = dev.name,
                    powerOn = item.powerOn,
                    numericValue = clampedValue,
                    modeOrPreset = item.modeOrPreset.trim().take(24)
                )
            }.distinctBy { "${it.deviceId}_${it.powerOn}_${it.numericValue}_${it.modeOrPreset}" }

            if (mapped.isEmpty()) {
                Result.failure(IllegalStateException("$modelLabel could not match any devices to that prompt. Try naming a room or device."))
            } else {
                Result.success(RoutineAiActionsResult(modelLabel = modelLabel, actions = mapped))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to synthesize routine device actions", e)
            Result.failure(e)
        }
    }

    suspend fun refineAiSvg(
        originalPrompt: String,
        currentSvgMarkup: String,
        instruction: String,
        stylePreset: com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset,
        transparentBackground: Boolean = false,
        onStreamingText: (String) -> Unit = {}
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val bundle = mediaEngine.generateAdvancedAiSvg(
            prompt = originalPrompt.ifBlank { instruction },
            stylePreset = stylePreset,
            currentSvgMarkup = currentSvgMarkup,
            refinementInstruction = instruction,
            asAppLogo = stylePreset == com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO,
            transparentBackground = transparentBackground,
            previewSizePx = 1024,
            onProgress = onStreamingText
        )
        AiReplyResult(
            replyText = bundle.replyText,
            executedActions = listOf("AI SVG Studio • Refined (${stylePreset.label})"),
            tokensUsed = EclipsePlanLimits.countLetterTokens(instruction),
            generatedImage = bundle.generatedImage,
            generatedImageFilePath = bundle.generatedImageFilePath,
            svgMarkup = bundle.svgMarkup,
            svgFilePath = bundle.svgFilePath,
            svgTitle = bundle.svgTitle,
            svgRationale = bundle.svgRationale,
            svgStyle = bundle.svgStyle
        )
    }

    suspend fun regenerateVeoVideo(
        prompt: String,
        aspectRatio: String,
        resolution: String,
        onStreamingText: (String) -> Unit = {}
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val bundle = mediaEngine.generateVeoVideoClip(
            prompt = prompt,
            aspectRatio = aspectRatio,
            resolution = resolution,
            onProgress = onStreamingText
        )
        AiReplyResult(
            replyText = bundle.replyText,
            executedActions = listOf("Veo 3.1 Video Studio • $resolution $aspectRatio"),
            tokensUsed = EclipsePlanLimits.countLetterTokens(prompt),
            videoFilePath = bundle.videoFilePath,
            videoTitle = bundle.videoTitle,
            videoSpecs = bundle.videoSpecs,
            videoBlueprint = bundle.videoBlueprint
        )
    }

    suspend fun sendUserMessage(
        aiModel: EclipseAiModel,
        userMessage: String,
        creationMode: UraniumCreationMode? = null,
        thinkingLevel: EclipseThinkingLevel = EclipseThinkingLevel.MED,
        workMode: com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode = com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode.DEFAULT,
        svgStylePreset: com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset = com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ILLUSTRATION,
        veoAspectRatio: String = "16:9",
        veoResolution: String = "720p",
        disabledSkills: Set<String> = emptySet(),
        attachments: List<AttachedAiFile> = emptyList(),
        liveCameraBitmap: Bitmap? = null,
        liveScreenBitmap: Bitmap? = null,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>,
        onStreamingText: (String) -> Unit = {}
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val stateSummary = buildHomeContextSummary(household, devices, sensors, routines)

        val letterTokens = EclipsePlanLimits.countLetterTokens(
            text = userMessage,
            attachmentCount = attachments.size +
                (if (liveCameraBitmap != null) 1 else 0) +
                (if (liveScreenBitmap != null) 1 else 0)
        )

        val effectiveDisabled = disabledSkills
        val isCrossModelUraniumSkill = aiModel != EclipseAiModel.URANIUM &&
            creationMode != null && creationMode != UraniumCreationMode.VEO_VIDEO
        val crossSkillMultiplier = EclipsePlanLimits.skillTokenMultiplier(
            model = aiModel,
            hasActiveSkill = isCrossModelUraniumSkill,
            isCanvasSkill = creationMode == UraniumCreationMode.AUTO_CHAT
        )
        val effectiveTokens = EclipsePlanLimits.effectiveTokenCost(
            baseTokens = letterTokens,
            skillMultiplier = crossSkillMultiplier,
            thinkingLevel = thinkingLevel
        )

        // Specialized Wave 3.7 Audio & Music Studio workflows (Premium-Lite & Full Premium)
        if (aiModel == EclipseAiModel.WAVE_3_7 && AiSkill.WAVE_AUDIO_STUDIO.id !in disabledSkills) {
            val lower = userMessage.lowercase()
            val wantsWavSynth = listOf(
                "compose", "generate track", "make a song", "create music", "create a beat",
                "synthesize", "wav", "make music", "generate music", "lo-fi", "lofi",
                "synthwave", "beat", "melody", "chime", "ambient track", "soundtrack", "loop"
            ).any { it in lower } && !listOf("eq ", "compress", "de-ess", "noise reduction", "fix my recording").any { it in lower }
            if (wantsWavSynth) {
                try {
                    onStreamingText("Eclipse AI 3.7 Wave synthesizing playable WAV track…")
                    val bundle = mediaEngine.generateMusicComposition(userMessage)
                    return@withContext AiReplyResult(
                        replyText = bundle.replyText,
                        executedActions = listOf("Wave 3.7 • Synthesized WAV Track"),
                        tokensUsed = letterTokens,
                        audioFilePath = bundle.audioFilePath,
                        audioTitle = bundle.audioTitle,
                        audioMetadata = bundle.audioMetadata,
                        audioLyricsOrScore = bundle.audioLyricsOrScore
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Wave WAV synth failed, continuing with text guidance: ${e.message}")
                }
            }
        }

        // Specialized Portal 3.9 SVG & Camera Studio workflows (Premium-Lite & Full Premium)
        if (aiModel == EclipseAiModel.PORTAL_3_9 && AiSkill.PORTAL_VISUAL_STUDIO.id !in disabledSkills) {
            val refBmp = attachments.firstNotNullOfOrNull { file ->
                file.imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            } ?: liveCameraBitmap ?: liveScreenBitmap
            val lower = userMessage.lowercase()
            val wantsCoachOrFeedback = refBmp != null && listOf(
                "rate", "coach", "how to", "improve", "better photo", "critique", "tips",
                "camera", "angle", "lighting", "framing", "perfect picture", "edit settings"
            ).any { it in lower }
            val wantsLogoOrIcon = listOf("logo", "icon", "badge", "emblem", "monogram", "crest").any { it in lower }
            val wantsPhotoOrImage = listOf(
                "create photo", "create photos", "generate photo", "generate photos",
                "make a photo", "take a photo", "photo of", "picture of", "photograph of",
                "realistic photo", "dslr photo", "portrait of", "photos of",
                "create image", "generate image", "draw ", "make an image", "make a picture",
                "render ", "illustration", "poster", "artwork", "svg", "vector"
            ).any { it in lower }
            val wantsVisualCreation = !wantsCoachOrFeedback && (wantsPhotoOrImage || wantsLogoOrIcon)
            if (wantsVisualCreation) {
                try {
                    val detectedStyle = when {
                        "badge" in lower || "crest" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.BADGE
                        "icon" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ICON
                        "minimal" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.MINIMAL
                        "isometric" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ISOMETRIC
                        wantsLogoOrIcon -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO
                        else -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ILLUSTRATION
                    }
                    onStreamingText("Portal 3.9 creating advanced AI SVG (${detectedStyle.label}) + camera coaching…")
                    val bundle = mediaEngine.generateAdvancedAiSvg(
                        prompt = userMessage,
                        stylePreset = detectedStyle,
                        asAppLogo = detectedStyle == com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO,
                        previewSizePx = 1024,
                        onProgress = { status -> onStreamingText(status) }
                    )
                    val cameraCoaching = "\n\n**Portal 3.9 Camera Coaching:**\n" +
                        "• Lighting: Use soft directional side-light or golden-hour key light to echo the vector highlights.\n" +
                        "• Framing: Anchor the focal subject on the upper-third intersection with clean foreground depth.\n" +
                        "• Settings: Try 1/125s shutter, f/2.2 aperture, ISO 100 (2× portrait lens for natural compression)."
                    return@withContext AiReplyResult(
                        replyText = bundle.replyText + cameraCoaching,
                        executedActions = listOf("Portal 3.9 • AI SVG (${detectedStyle.label}) & Camera Coaching"),
                        tokensUsed = letterTokens,
                        generatedImage = bundle.generatedImage,
                        generatedImageFilePath = bundle.generatedImageFilePath,
                        svgMarkup = bundle.svgMarkup,
                        svgFilePath = bundle.svgFilePath,
                        svgTitle = bundle.svgTitle,
                        svgRationale = bundle.svgRationale,
                        svgStyle = bundle.svgStyle
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withContext AiReplyResult(
                        replyText = "Portal 3.9 encountered an issue:\n${e.localizedMessage ?: "Generation failed."}",
                        executedActions = emptyList(),
                        tokensUsed = 0
                    )
                }
            }
        }

        // Uranium creation workflows (ALL except Veo 3.1 are unlocked on every model; non-Uranium models pay x2 tokens)
        if (creationMode != null) {
            if (creationMode == UraniumCreationMode.VEO_VIDEO && aiModel != EclipseAiModel.URANIUM) {
                return@withContext AiReplyResult(
                    replyText = "Veo 3.1 Video Studio is exclusive to Eclipse AI 5 Uranium. Switch to Uranium to render MP4 clips, or use any other studio skill here (×2 tokens).",
                    executedActions = emptyList(),
                    tokensUsed = 0
                )
            }
            val requiredSkill = when (creationMode) {
                UraniumCreationMode.DEEP_RESEARCH -> AiSkill.DEEP_RESEARCH
                UraniumCreationMode.AI_SVG -> AiSkill.AI_SVG_STUDIO
                UraniumCreationMode.VEO_VIDEO -> AiSkill.VEO_VIDEO_STUDIO
                UraniumCreationMode.LYRIA_MUSIC -> AiSkill.LYRIA_MUSIC_STUDIO
                UraniumCreationMode.FILE_STUDIO -> AiSkill.FILE_STUDIO
                UraniumCreationMode.AUTO_CHAT, UraniumCreationMode.GUIDED_LEARNING -> null
            }
            if (requiredSkill != null && requiredSkill.id in effectiveDisabled) {
                return@withContext AiReplyResult(
                    replyText = "${requiredSkill.label} is currently disabled in Skills. Re-enable it anytime in Settings to use this mode.",
                    executedActions = emptyList(),
                    tokensUsed = 0
                )
            }

            try {
                val multiplierTag = if (crossSkillMultiplier > 1) " • ×${crossSkillMultiplier} Skill" else ""
                when (creationMode) {
                    UraniumCreationMode.DEEP_RESEARCH -> {
                        val searchEngineName = DeviceSearchEngineHelper.resolveDefaultSearchEngineName(context)
                        onStreamingText("Querying $searchEngineName and fetching top live pages in background…")
                        val pages = DeviceSearchEngineHelper.searchAndReadPagesInBackground(context, userMessage, maxPages = 4)
                        onStreamingText("Reading ${pages.size} consulted websites & synthesizing report with Uranium…")
                        val researchResult = mediaEngine.runDeepResearch(
                            query = userMessage,
                            contextSummary = stateSummary,
                            pages = pages,
                            searchEngineName = searchEngineName
                        )
                        return@withContext AiReplyResult(
                            replyText = researchResult.reportText,
                            executedActions = listOf("Deep Research • $searchEngineName (${researchResult.sources.size} sources)$multiplierTag"),
                            tokensUsed = effectiveTokens,
                            deepSearchQuery = userMessage,
                            defaultSearchEngineName = searchEngineName,
                            researchSources = researchResult.sources
                        )
                    }

                    UraniumCreationMode.GUIDED_LEARNING -> {
                        onStreamingText("Building interactive Guided Learning steps & quiz cards…")
                        val bundle = mediaEngine.runGuidedLearning(userMessage, stateSummary)
                        return@withContext AiReplyResult(
                            replyText = bundle.replyText,
                            executedActions = listOf("Interactive Guided Learning Lesson$multiplierTag"),
                            tokensUsed = effectiveTokens,
                            guidedLesson = bundle.guidedLesson
                        )
                    }

                    UraniumCreationMode.AUTO_CHAT -> {
                        onStreamingText("Building interactive Canvas preview…")
                        val bundle = mediaEngine.generateCanvasArtifact(userMessage, stateSummary, attachments)
                        return@withContext AiReplyResult(
                            replyText = bundle.replyText,
                            executedActions = listOf("Built Canvas (${bundle.canvasArtifact?.artifactType ?: "CODE"})$multiplierTag"),
                            tokensUsed = effectiveTokens,
                            canvasArtifact = bundle.canvasArtifact
                        )
                    }

                    UraniumCreationMode.AI_SVG -> {
                        onStreamingText("Designing multi-layer ${svgStylePreset.label} SVG…")
                        val bundle = mediaEngine.generateAdvancedAiSvg(
                            prompt = userMessage,
                            stylePreset = svgStylePreset,
                            asAppLogo = svgStylePreset == com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO,
                            previewSizePx = 1024,
                            onProgress = { status -> onStreamingText(status) }
                        )
                        return@withContext AiReplyResult(
                            replyText = bundle.replyText,
                            executedActions = listOf("AI SVG Studio • ${svgStylePreset.label} Vector$multiplierTag"),
                            tokensUsed = effectiveTokens,
                            generatedImage = bundle.generatedImage,
                            generatedImageFilePath = bundle.generatedImageFilePath,
                            svgMarkup = bundle.svgMarkup,
                            svgFilePath = bundle.svgFilePath,
                            svgTitle = bundle.svgTitle,
                            svgRationale = bundle.svgRationale,
                            svgStyle = bundle.svgStyle
                        )
                    }

                    UraniumCreationMode.VEO_VIDEO -> {
                        onStreamingText("Rendering Veo 3.1 MP4 ($veoResolution • $veoAspectRatio)…")
                        val bundle = mediaEngine.generateVeoVideoClip(
                            prompt = userMessage,
                            aspectRatio = veoAspectRatio,
                            resolution = veoResolution,
                            onProgress = { status -> onStreamingText(status) }
                        )
                        return@withContext AiReplyResult(
                            replyText = bundle.replyText,
                            executedActions = listOf("Veo 3.1 Video Studio • $veoResolution $veoAspectRatio"),
                            tokensUsed = effectiveTokens,
                            videoFilePath = bundle.videoFilePath,
                            videoTitle = bundle.videoTitle,
                            videoSpecs = bundle.videoSpecs,
                            videoBlueprint = bundle.videoBlueprint
                        )
                    }

                    UraniumCreationMode.LYRIA_MUSIC -> {
                        onStreamingText("Synthesizing 48kHz stereo track with Lyria Realtime…")
                        val bundle = mediaEngine.generateLyriaRealtimeTrack(
                            prompt = userMessage,
                            onProgress = { status -> onStreamingText(status) }
                        )
                        return@withContext AiReplyResult(
                            replyText = bundle.replyText,
                            executedActions = listOf("Lyria Realtime • Generated 48kHz Stereo Track$multiplierTag"),
                            tokensUsed = effectiveTokens,
                            audioFilePath = bundle.audioFilePath,
                            audioTitle = bundle.audioTitle,
                            audioMetadata = bundle.audioMetadata,
                            audioLyricsOrScore = bundle.audioLyricsOrScore
                        )
                    }

                    UraniumCreationMode.FILE_STUDIO -> {
                        onStreamingText("Preparing Universal File Studio workspace…")
                        val bundle = mediaEngine.generateOrEditUniversalFile(
                            prompt = userMessage,
                            attachments = attachments,
                            onProgress = { status -> onStreamingText(status) }
                        )
                        val createdName = bundle.fileArtifacts.firstOrNull()?.fileName ?: "File"
                        return@withContext AiReplyResult(
                            replyText = bundle.replyText,
                            executedActions = listOf("File Studio • $createdName$multiplierTag"),
                            tokensUsed = effectiveTokens,
                            fileArtifacts = bundle.fileArtifacts
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Uranium creation mode $creationMode timed out", e)
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: QuotaExceededException) {
                val detail = UraniumMediaEngine.collectCauseChainSummary(e)
                Log.e(TAG, "Uranium creation mode $creationMode hit quota error: $detail", e)
                throw IllegalStateException(
                    "Firebase AI cloud quota limit reached for $creationMode ($detail). Your EclipseHome Premium access is active; retry shortly.",
                    e
                )
            } catch (e: Exception) {
                val detail = UraniumMediaEngine.collectCauseChainSummary(e)
                Log.e(TAG, "Uranium creation mode $creationMode failed: $detail", e)
                val existingMsg = e.message.orEmpty()
                if (existingMsg.contains("Nano Banana", ignoreCase = true) ||
                    existingMsg.contains("App Check", ignoreCase = true) ||
                    existingMsg.contains("Blaze", ignoreCase = true)
                ) {
                    throw e
                }
                throw IllegalStateException(
                    "${creationMode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }} mode failed ($detail).",
                    e
                )
            }
        }

        // Direct conversational skill routing (non-Veo Uranium skills work on EVERY model; x2 tokens outside Uranium)
        if (creationMode == null && aiModel != EclipseAiModel.CARBON) {
            val lower = userMessage.lowercase()
            val wantsVideo = aiModel == EclipseAiModel.URANIUM &&
                listOf("create video", "generate video", "make a video", "veo ", "mp4", "animate this", "video clip").any { it in lower }
            val wantsMusic = listOf("create music", "generate music", "compose music", "lyria track", "make a track", "generate a song", "compose a track").any { it in lower }
            val wantsSvg = listOf("create svg", "generate svg", "ai svg", "vector graphic", "logo", "emblem", "illustration", "svg", "icon", "badge").any { it in lower }
            val wantsFileStudio = Regex(
                """\b(create|generate|make|build|export|convert|edit|modify|update|rewrite|package|bundle)\b.*\.(pdf|zip|gz|tgz|rar|apk|exe|html|htm|json|csv|xml|md|txt|py|kt|java|js|ts|css|sql|yaml|yml|toml|sh|ini|cfg|bin)\b|\b(create|generate|make|build|export|convert)\s+(a\s+|an\s+)?(pdf|zip|archive|rar|apk|exe|html\s+file|csv\s+file|json\s+file|markdown\s+file|file)\b|\b(edit|modify|update|rewrite|convert)\s+(this|the|attached|my)\s+file(s)?\b"""
            ).containsMatchIn(lower)
            val routeSkillTag = if (aiModel != EclipseAiModel.URANIUM) " • ×2 Skill" else ""
            val routeTokens = EclipsePlanLimits.effectiveTokenCost(
                baseTokens = letterTokens,
                skillMultiplier = if (aiModel != EclipseAiModel.URANIUM) 2 else 1,
                thinkingLevel = thinkingLevel
            )

            if (wantsFileStudio && !wantsSvg && !wantsVideo && !wantsMusic) {
                if (AiSkill.FILE_STUDIO.id in effectiveDisabled) {
                    return@withContext AiReplyResult(
                        replyText = "All Files & File Studio is currently disabled in Skills. Enable it anytime in Settings to create or edit files.",
                        executedActions = emptyList(),
                        tokensUsed = 0
                    )
                }
                onStreamingText("Opening Universal File Studio…")
                val bundle = mediaEngine.generateOrEditUniversalFile(
                    prompt = userMessage,
                    attachments = attachments,
                    onProgress = { status -> onStreamingText(status) }
                )
                val createdName = bundle.fileArtifacts.firstOrNull()?.fileName ?: "File"
                return@withContext AiReplyResult(
                    replyText = bundle.replyText,
                    executedActions = listOf("File Studio • $createdName$routeSkillTag"),
                    tokensUsed = routeTokens,
                    fileArtifacts = bundle.fileArtifacts
                )
            } else if (wantsVideo) {
                if (AiSkill.VEO_VIDEO_STUDIO.id in effectiveDisabled) {
                    return@withContext AiReplyResult(
                        replyText = "Veo 3.1 Video Studio is currently disabled in Uranium Skills. Enable it anytime in Uranium Settings to render MP4 clips.",
                        executedActions = emptyList(),
                        tokensUsed = 0
                    )
                }
                val aspect = if ("9:16" in lower || "portrait" in lower || "vertical" in lower || "reel" in lower) "9:16" else veoAspectRatio
                val res = if ("1080" in lower || "full hd" in lower) "1080p" else veoResolution
                onStreamingText("Rendering Veo 3.1 MP4 ($res • $aspect)…")
                val bundle = mediaEngine.generateVeoVideoClip(userMessage, aspectRatio = aspect, resolution = res)
                return@withContext AiReplyResult(
                    replyText = bundle.replyText,
                    executedActions = listOf("Veo 3.1 Video Studio • $res $aspect"),
                    tokensUsed = effectiveTokens,
                    videoFilePath = bundle.videoFilePath,
                    videoTitle = bundle.videoTitle,
                    videoSpecs = bundle.videoSpecs,
                    videoBlueprint = bundle.videoBlueprint
                )
            } else if (wantsMusic && aiModel != EclipseAiModel.WAVE_3_7) {
                if (AiSkill.LYRIA_MUSIC_STUDIO.id in effectiveDisabled) {
                    return@withContext AiReplyResult(
                        replyText = "Lyria Music Studio is currently disabled in Skills. Enable it anytime in Settings to compose 48kHz audio tracks.",
                        executedActions = emptyList(),
                        tokensUsed = 0
                    )
                }
                onStreamingText("Synthesizing 48kHz stereo track with Lyria Realtime…")
                val bundle = mediaEngine.generateLyriaRealtimeTrack(userMessage)
                return@withContext AiReplyResult(
                    replyText = bundle.replyText,
                    executedActions = listOf("Lyria Realtime • Generated 48kHz Stereo Track$routeSkillTag"),
                    tokensUsed = routeTokens,
                    audioFilePath = bundle.audioFilePath,
                    audioTitle = bundle.audioTitle,
                    audioMetadata = bundle.audioMetadata,
                    audioLyricsOrScore = bundle.audioLyricsOrScore
                )
            } else if (wantsSvg && aiModel != EclipseAiModel.PORTAL_3_9) {
                if (AiSkill.AI_SVG_STUDIO.id in effectiveDisabled) {
                    return@withContext AiReplyResult(
                        replyText = "AI SVG Studio is currently disabled in Skills. Enable it anytime in Settings to generate vector graphics.",
                        executedActions = emptyList(),
                        tokensUsed = 0
                    )
                }
                val style = when {
                    "badge" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.BADGE
                    "icon" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ICON
                    "minimal" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.MINIMAL
                    "isometric" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.ISOMETRIC
                    "logo" in lower || "emblem" in lower -> com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO
                    else -> svgStylePreset
                }
                onStreamingText("Designing multi-layer ${style.label} SVG…")
                val bundle = mediaEngine.generateAdvancedAiSvg(
                    prompt = userMessage,
                    stylePreset = style,
                    asAppLogo = style == com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO,
                    previewSizePx = 1024
                )
                return@withContext AiReplyResult(
                    replyText = bundle.replyText,
                    executedActions = listOf("AI SVG Studio • ${style.label} Vector$routeSkillTag"),
                    tokensUsed = routeTokens,
                    generatedImage = bundle.generatedImage,
                    generatedImageFilePath = bundle.generatedImageFilePath,
                    svgMarkup = bundle.svgMarkup,
                    svgFilePath = bundle.svgFilePath,
                    svgTitle = bundle.svgTitle,
                    svgRationale = bundle.svgRationale,
                    svgStyle = bundle.svgStyle
                )
            }
        }

        val executedActions = mutableListOf<String>()
        val initialHistorySnapshot = synchronized(historyLock) {
            chatHistoryByModel.getOrPut(aiModel.id) { mutableListOf() }.toList()
        }

        try {
            val turnUserMessage = if (workMode == com.adamixeraiop.android.eclipsehome.data.model.AiWorkMode.PLAN) {
                val answeringQuestions = userMessage.contains("Here are my answers for your plan:", ignoreCase = true) ||
                    userMessage.contains("present a clear step-by-step plan", ignoreCase = true)
                if (answeringQuestions) {
                    """
                    [PLAN MODE — STEP 2 OF 2: PRESENT PLAN]
                    The user answered your clarifying questions below. Do NOT execute actions yet.
                    Output a clear, concise plan inside a single fenced JSON block tagged ```eclipse_plan with this exact schema:
                    ```eclipse_plan
                    {"title":"Short plan title","summary":"1-2 sentence overview","steps":[{"title":"Step name","detail":"What will happen"}],"risksOrNotes":["Optional note"]}
                    ```
                    You may add 1 short sentence before the block.

                    User answers:
                    $userMessage
                    """.trimIndent()
                } else {
                    """
                    [PLAN MODE — STEP 1 OF 2: ASK QUESTIONS FIRST]
                    Do NOT execute actions or give the full final answer yet.
                    First ask 2 to 3 short clarifying questions so you can tailor a great plan.
                    Respond with a single fenced JSON block tagged ```eclipse_questions using this exact schema:
                    ```eclipse_questions
                    {"intro":"Brief 1-sentence intro","questions":[{"question":"Short question?","options":["Option A","Option B","Option C"]}]}
                    ```
                    Keep each option under 6 words.

                    User request:
                    $userMessage
                    """.trimIndent()
                }
            } else {
                userMessage
            }
            val turnHistory = initialHistorySnapshot.toMutableList()
            var nextMessageContent: Content = buildUserTurnContent(
                aiModel = aiModel,
                disabledSkills = effectiveDisabled,
                stateSummary = stateSummary,
                userMessage = turnUserMessage,
                attachments = attachments,
                liveCameraBitmap = liveCameraBitmap,
                liveScreenBitmap = liveScreenBitmap
            )

            var finalReply = ""
            var rounds = 0
            var useLiteForRemaining = false

            while (rounds < 4) {
                if (thinkingLevel.rankAtLeastHigh()) {
                    onStreamingText(
                        when (thinkingLevel) {
                            EclipseThinkingLevel.HIGH -> "Thinking deeply (High ×2)…"
                            EclipseThinkingLevel.MAX -> "Deep reasoning pass (Max ×3)…"
                            EclipseThinkingLevel.ULTRA -> "Drafting deep analysis (Ultra ×5 — Pass 1/2)…"
                            else -> ""
                        }
                    )
                }
                val (roundResult, usedLite) = runWithFailover(
                    aiModel = aiModel,
                    preferLiteOnly = useLiteForRemaining,
                    userThinkingLevel = thinkingLevel,
                    attachTools = true,
                    disabledSkills = effectiveDisabled
                ) { model, isFallback ->
                    if (isFallback) onStreamingText("")
                    val roundText = StringBuilder()
                    val roundCalls = mutableListOf<FunctionCallPart>()
                    val rawModelParts = mutableListOf<com.google.firebase.ai.type.Part>()
                    val chat = model.startChat(history = turnHistory.toList())
                    chat.sendMessageStream(nextMessageContent).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            roundText.append(chunkText)
                            onStreamingText(roundText.toString())
                        }
                        val candidateParts = chunk.candidates.firstOrNull()?.content?.parts.orEmpty()
                        if (candidateParts.isNotEmpty()) {
                            rawModelParts += candidateParts
                        }
                        if (chunk.functionCalls.isNotEmpty()) {
                            roundCalls += chunk.functionCalls
                        }
                    }
                    Triple(roundText.toString(), roundCalls.toList(), rawModelParts.toList())
                }

                if (usedLite) useLiteForRemaining = true
                val (roundText, roundCalls, rawModelParts) = roundResult

                if (roundCalls.isEmpty()) {
                    finalReply = roundText
                    break
                }

                rounds++
                val responseParts = roundCalls.map { call ->
                    val resultJson = withTimeout(15_000L) {
                        executeToolCall(
                            aiModel = aiModel,
                            disabledSkills = effectiveDisabled,
                            name = call.name,
                            args = call.args,
                            household = household,
                            devices = devices,
                            sensors = sensors,
                            routines = routines,
                            rules = rules,
                            executedActions = executedActions
                        )
                    }
                    FunctionResponsePart(call.name, resultJson)
                }

                turnHistory += nextMessageContent
                // Preserve exact native model parts (including Gemini 3.5/4 thought signatures)
                turnHistory += if (rawModelParts.isNotEmpty()) {
                    Content(role = "model", parts = rawModelParts)
                } else {
                    content("model") {
                        roundCalls.forEach { part(it) }
                    }
                }
                nextMessageContent = content("user") {
                    responseParts.forEach { part(it) }
                }
            }

            // Ultra mode: second self-critique & refinement pass for maximum accuracy and depth
            if (thinkingLevel == EclipseThinkingLevel.ULTRA && finalReply.isNotBlank()) {
                onStreamingText("Refining & fact-checking answer (Ultra ×5 — Pass 2/2)…")
                val draftText = finalReply.trim()
                val critiquePrompt = """
                    You are performing an ULTRA quality self-critique & refinement pass.
                    Original user request: $userMessage

                    Initial draft response:
                    $draftText

                    Carefully check for logic gaps, missing edge cases, inaccuracies, or unclear explanations.
                    Output ONLY the improved, final, authoritative answer (do not mention "draft" or "pass 2").
                """.trimIndent()
                runCatching {
                    val (refined, _) = runWithFailover(
                        aiModel = aiModel,
                        preferLiteOnly = useLiteForRemaining,
                        userThinkingLevel = EclipseThinkingLevel.ULTRA,
                        attachTools = false,
                        disabledSkills = effectiveDisabled
                    ) { model, _ ->
                        val sb = StringBuilder()
                        model.generateContentStream(critiquePrompt).collect { chunk ->
                            val t = chunk.text.orEmpty()
                            if (t.isNotEmpty()) {
                                sb.append(t)
                                onStreamingText(sb.toString())
                            }
                        }
                        sb.toString()
                    }
                    if (refined.isNotBlank()) {
                        finalReply = refined
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Ultra refinement pass fell back to pass 1 draft: ${err.message}")
                }
            }

            val text = finalReply.trim().ifBlank {
                if (executedActions.isNotEmpty()) {
                    "Done: ${executedActions.joinToString("; ")}"
                } else {
                    "Processed."
                }
            }

            synchronized(historyLock) {
                val historyList = chatHistoryByModel.getOrPut(aiModel.id) { mutableListOf() }
                historyList += content("user") { text(userMessage) }
                historyList += content("model") { text(text) }
                while (historyList.size > 16) {
                    historyList.removeAt(0)
                }
            }

            AiReplyResult(
                replyText = text,
                executedActions = executedActions,
                tokensUsed = effectiveTokens
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "${aiModel.displayName} timed out", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "${aiModel.displayName} Firebase quota exceeded", e)
            throw IllegalStateException(
                "Firebase AI backend quota exceeded (HTTP 429) for ${aiModel.displayName}. Your EclipseHome Premium access is active—wait a few seconds or switch to Carbon/Helium.",
                e
            )
        } catch (e: Exception) {
            Log.e(TAG, "${aiModel.displayName} failed: ${e::class.java.simpleName}: ${e.message.orEmpty()}", e)
            val msg = e.message.orEmpty().lowercase()
            if (com.adamixeraiop.android.eclipsehome.core.isAppCheckTokenError(e)) {
                val raw = e.message?.trim().orEmpty().ifBlank { e::class.java.simpleName }
                if (raw.contains("App Check Diagnostics")) throw e
                throw IllegalStateException(
                    com.adamixeraiop.android.eclipsehome.core.formatAppCheckErrorGuidance(raw),
                    e
                )
            }
            if ("quota" in msg || "resource_exhausted" in msg || "429" in msg) {
                throw IllegalStateException(
                    "Firebase AI cloud project rate limit reached (${e.localizedMessage}). Your EclipseHome Premium token balance is unlimited; please retry shortly.",
                    e
                )
            }
            throw e
        }
    }

    private fun buildHomeContextSummary(
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>
    ): String = buildString {
        appendLine("[Current Home Context]")
        appendLine("Home: ${household?.name ?: "Unloaded"}")
        appendLine("Devices (${devices.size}): ${devices.joinToString { "${it.name} (${it.room}, ${it.deviceType}, powerOn=${it.powerOn}, value=${it.numericValue}${it.unit})" }.ifBlank { "None linked yet" }}")
        appendLine("Sensors (${sensors.size}): ${sensors.joinToString { "${it.name}: ${it.readingValue}${it.unit} [${it.alertLevel}]" }.ifBlank { "None linked yet" }}")
        appendLine("Routines: ${routines.joinToString { it.name }.ifBlank { "None created yet" }}")
    }

    private fun buildUserTurnContent(
        aiModel: EclipseAiModel,
        disabledSkills: Set<String>,
        stateSummary: String,
        userMessage: String,
        attachments: List<AttachedAiFile>,
        liveCameraBitmap: Bitmap?,
        liveScreenBitmap: Bitmap?
    ): Content = content("user") {
        val accSummary = if ((aiModel == EclipseAiModel.RADIUM || aiModel == EclipseAiModel.URANIUM || aiModel == EclipseAiModel.LIVE_5_5) &&
            AiSkill.VOICE_ACCESS_PHONE.id !in disabledSkills
        ) {
            EclipseAccessibilityService.currentInstance()?.inspectVisibleScreenSummary()
        } else null

        val promptHeader = buildString {
            appendLine(stateSummary)
            if (!accSummary.isNullOrBlank()) {
                appendLine("[Android Voice Access Context]")
                appendLine(accSummary)
            }
            attachments.forEach { file ->
                appendLine("[Attached File: ${file.displayName} (${file.mimeType})]")
                if (!file.extractedText.isNullOrBlank()) {
                    appendLine(file.extractedText)
                } else if (!file.genericBytesBase64Summary.isNullOrBlank()) {
                    appendLine(file.genericBytesBase64Summary)
                }
            }
            if (liveCameraBitmap != null) {
                appendLine("[Live Camera Frame Attached]")
            }
            if (liveScreenBitmap != null) {
                appendLine("[Live Shared Screen Frame Attached]")
            }
            append("User: $userMessage")
        }
        text(promptHeader)

        attachments.forEach { file ->
            file.imageBytes?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bmp ->
                    image(bmp)
                }
            }
            file.audioBytes?.let { bytes ->
                inlineData(bytes, file.mimeType)
            }
        }
        liveCameraBitmap?.let { image(it) }
        liveScreenBitmap?.let { image(it) }
    }

    @Volatile
    var securityModeProvider: () -> HouseholdSecurityMode = { HouseholdSecurityMode.DISARMED }

    @Volatile
    var onSecurityModeChange: ((HouseholdSecurityMode) -> Unit)? = null

    suspend fun scanSuspiciousContentWithAi(rawInput: String): PhishingScanResult = withContext(Dispatchers.IO) {
        val base = HpsSecurityEngine.analyzePhishingHeuristics(rawInput, System.currentTimeMillis())
        if (rawInput.isBlank()) return@withContext base
        val scanSchema = Schema.obj(
            properties = mapOf(
                "riskLevel" to Schema.enumeration(
                    values = listOf("SAFE", "LOW", "MEDIUM", "HIGH", "CRITICAL"),
                    description = "Overall phishing or scam severity."
                ),
                "verdictTitle" to Schema.string("Short 2-5 word security verdict title."),
                "explanation" to Schema.string("Clear 2-3 sentence explanation citing concrete domain or message indicators."),
                "safetyTips" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 4 actionable safety steps."
                )
            )
        )
        val prompt = buildString {
            appendLine("Analyze this content for phishing, malware links, brand impersonation, or social-engineering scams.")
            appendLine("Local heuristic findings: ${base.heuristicFlags.joinToString("; ").ifBlank { "None" }}")
            appendLine("Extracted URL: ${base.extractedUrl.ifBlank { "None" }}")
            appendLine("Raw content:")
            appendLine(rawInput.trim().take(2500))
        }
        try {
            com.adamixeraiop.android.eclipsehome.core.configureAppCheck(context, null)
            val cfg = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scanSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
            val rawJson = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val m = Firebase.ai.generativeModel(modelName = "gemini-helium", generationConfig = cfg)
                    val sb = StringBuilder()
                    m.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                currentCoroutineContext().ensureActive()
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val fb = Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                            responseSchema = scanSchema
                            maxOutputTokens = 2048
                            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                        }
                    )
                    val sb = StringBuilder()
                    fb.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: Exception) {
                if (!isFailoverEligible(e)) throw e
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val fb = Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                            responseSchema = scanSchema
                            maxOutputTokens = 2048
                            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                        }
                    )
                    val sb = StringBuilder()
                    fb.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            }
            val obj = jsonParser.parseToJsonElement(extractJsonObject(rawJson)) as? JsonObject
            if (obj != null) {
                val aiRisk = SecurityRiskLevel.fromRaw(obj["riskLevel"]?.jsonPrimitive?.content)
                val finalRisk = if (aiRisk.rank >= base.riskLevel.rank) aiRisk else base.riskLevel
                val tips = (obj["safetyTips"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.content.takeIf(String::isNotBlank) }
                    ?.take(4)
                    .orEmpty()
                return@withContext base.copy(
                    riskLevel = finalRisk,
                    verdictTitle = obj["verdictTitle"]?.jsonPrimitive?.content?.takeIf(String::isNotBlank) ?: base.verdictTitle,
                    explanation = obj["explanation"]?.jsonPrimitive?.content?.takeIf(String::isNotBlank) ?: base.explanation,
                    safetyTips = if (tips.isNotEmpty()) tips else base.safetyTips,
                    usedAi = true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "H.P.S AI phishing scan fell back to local heuristics: ${e.message}")
        }
        base
    }

    suspend fun inspectFileForMalwareWithAi(
        base: FileMalwareScanReport
    ): FileMalwareScanReport = withContext(Dispatchers.IO) {
        val malwareSchema = Schema.obj(
            properties = mapOf(
                "verdict" to Schema.enumeration(
                    values = listOf("SAFE", "CAUTION", "SUSPICIOUS", "MALICIOUS", "CRITICAL"),
                    description = "Play Protect-style malware verdict for this file."
                ),
                "aiAnalysis" to Schema.string("Clear 2-3 sentence Android Security assessment of the file findings."),
                "recommendations" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 4 actionable safety steps."
                )
            )
        )
        val prompt = buildString {
            appendLine("You are Eclipse AI 4.5 H.P.S, acting like Google Play Protect and Android Security.")
            appendLine("Assess whether this picked file is safe or malicious using ONLY the forensic scan data below.")
            appendLine("File: ${base.fileName} (${base.displaySize}, mime=${base.mimeType}, ext=${base.fileExtension})")
            appendLine("SHA-256: ${base.sha256}")
            appendLine("Shannon entropy: ${String.format(java.util.Locale.US, "%.2f", base.entropy)} / 8.0")
            appendLine("Archive entries scanned: ${base.archiveEntriesInspected}")
            appendLine("Local risk score: ${base.riskScore}/100 (${base.verdict.label})")
            appendLine("Flags: ${base.flags.joinToString(" | ") { "${it.severity.label}: ${it.title} — ${it.detail}" }.ifBlank { "None" }}")
            appendLine("Dangerous Android permissions: ${base.dangerousPermissions.joinToString(", ").ifBlank { "None" }}")
            appendLine("Suspicious embedded URLs: ${base.suspiciousUrls.joinToString(", ").ifBlank { "None" }}")
        }
        try {
            com.adamixeraiop.android.eclipsehome.core.configureAppCheck(context, null)
            val cfg = generationConfig {
                responseMimeType = "application/json"
                responseSchema = malwareSchema
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
            val rawJson = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val m = Firebase.ai.generativeModel(modelName = "gemini-helium", generationConfig = cfg)
                    val sb = StringBuilder()
                    m.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                currentCoroutineContext().ensureActive()
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val fb = Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                            responseSchema = malwareSchema
                            maxOutputTokens = 2048
                            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                        }
                    )
                    val sb = StringBuilder()
                    fb.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: Exception) {
                if (!isFailoverEligible(e)) throw e
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val fb = Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = generationConfig {
                            responseMimeType = "application/json"
                            responseSchema = malwareSchema
                            maxOutputTokens = 2048
                            thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                        }
                    )
                    val sb = StringBuilder()
                    fb.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            }
            val obj = jsonParser.parseToJsonElement(extractJsonObject(rawJson)) as? JsonObject
            if (obj != null) {
                val aiVerdictRaw = obj["verdict"]?.jsonPrimitive?.content.orEmpty().uppercase()
                val aiRisk = when (aiVerdictRaw) {
                    "CRITICAL" -> SecurityRiskLevel.CRITICAL
                    "MALICIOUS" -> SecurityRiskLevel.HIGH
                    "SUSPICIOUS" -> SecurityRiskLevel.MEDIUM
                    "CAUTION" -> SecurityRiskLevel.LOW
                    "SAFE" -> SecurityRiskLevel.SAFE
                    else -> base.riskLevel
                }
                val finalRisk = if (aiRisk.rank >= base.riskLevel.rank) aiRisk else base.riskLevel
                val finalVerdict = when (finalRisk) {
                    SecurityRiskLevel.CRITICAL -> FileMalwareVerdict.CRITICAL
                    SecurityRiskLevel.HIGH -> FileMalwareVerdict.MALICIOUS
                    SecurityRiskLevel.MEDIUM -> FileMalwareVerdict.SUSPICIOUS
                    SecurityRiskLevel.LOW -> FileMalwareVerdict.CAUTION
                    SecurityRiskLevel.SAFE -> FileMalwareVerdict.SAFE
                }
                val recs = (obj["recommendations"] as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.content.takeIf(String::isNotBlank) }
                    ?.take(4)
                    .orEmpty()
                return@withContext base.copy(
                    riskLevel = finalRisk,
                    verdict = finalVerdict,
                    aiAnalysis = obj["aiAnalysis"]?.jsonPrimitive?.content.orEmpty().trim(),
                    recommendations = if (recs.isNotEmpty()) recs else base.recommendations,
                    usedAi = true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "H.P.S file malware AI review fell back to local forensics: ${e.message}")
        }
        base
    }

    suspend fun runHomeSecurityAuditWithAi(
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        securityMode: HouseholdSecurityMode
    ): SecurityAuditReport = withContext(Dispatchers.IO) {
        val base = HpsSecurityEngine.evaluateHomeSecurityAudit(
            devices = devices,
            sensors = sensors,
            securityMode = securityMode,
            nowMs = System.currentTimeMillis()
        )
        val prompt = buildString {
            appendLine("You are Eclipse AI 4.5 H.P.S. Give a concise 3-bullet prioritized hardening plan based ONLY on these real home security facts.")
            appendLine("Mode: ${base.securityModeLabel} | Score: ${base.score}/100 | Locks: ${base.lockCount} (${base.unlockedCount} unlocked) | Cameras: ${base.cameraCount} | Offline: ${base.offlineSecurityCount}")
            if (base.findings.isEmpty()) {
                appendLine("Findings: None.")
            } else {
                base.findings.forEach { appendLine("- [${it.severity.label}] ${it.title}: ${it.detail}") }
            }
        }
        try {
            com.adamixeraiop.android.eclipsehome.core.configureAppCheck(context, null)
            val (aiText, _) = runWithFailover(
                aiModel = EclipseAiModel.HPS_4_5,
                preferLiteOnly = false,
                attachTools = false
            ) { model, _ ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                sb.toString().trim()
            }
            if (aiText.isNotBlank()) {
                return@withContext base.copy(aiGuidance = aiText, usedAi = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "H.P.S AI audit fell back to local baseline: ${e.message}")
        }
        base
    }

    private suspend fun executeToolCall(
        aiModel: EclipseAiModel,
        disabledSkills: Set<String>,
        name: String,
        args: Map<String, JsonElement>,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>,
        executedActions: MutableList<String>
    ): JsonObject {
        when (name) {
            "audit_home_security" -> {
                val report = HpsSecurityEngine.evaluateHomeSecurityAudit(
                    devices = devices,
                    sensors = sensors,
                    securityMode = securityModeProvider(),
                    nowMs = System.currentTimeMillis()
                )
                executedActions += "Security audit (${report.score}/100 • ${report.overallRisk.label})"
                return JsonObject(
                    mapOf(
                        "ok" to JsonPrimitive(true),
                        "score" to JsonPrimitive(report.score),
                        "overallRisk" to JsonPrimitive(report.overallRisk.label),
                        "securityMode" to JsonPrimitive(report.securityModeLabel),
                        "summary" to JsonPrimitive(report.summary),
                        "findings" to JsonArray(report.findings.map {
                            JsonPrimitive("[${it.severity.label}] ${it.title}: ${it.detail}")
                        })
                    )
                )
            }

            "scan_suspicious_content" -> {
                val raw = args["content"]?.jsonPrimitive?.content.orEmpty()
                val res = HpsSecurityEngine.analyzePhishingHeuristics(raw, System.currentTimeMillis())
                executedActions += "Scanned content (${res.riskLevel.label})"
                return JsonObject(
                    mapOf(
                        "ok" to JsonPrimitive(true),
                        "riskLevel" to JsonPrimitive(res.riskLevel.label),
                        "verdict" to JsonPrimitive(res.verdictTitle),
                        "extractedUrl" to JsonPrimitive(res.extractedUrl),
                        "flags" to JsonArray(res.heuristicFlags.map { JsonPrimitive(it) })
                    )
                )
            }

            "set_security_mode" -> {
                val modeRaw = args["mode"]?.jsonPrimitive?.content.orEmpty()
                val mode = HouseholdSecurityMode.fromRaw(modeRaw)
                val callback = onSecurityModeChange
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Security mode control is unavailable right now.")))
                callback(mode)
                val label = when (mode) {
                    HouseholdSecurityMode.ARMED_AWAY -> "Armed Away"
                    HouseholdSecurityMode.ARMED_STAY -> "Armed Stay"
                    HouseholdSecurityMode.DISARMED -> "Disarmed"
                }
                executedActions += "Security mode → $label"
                return JsonObject(mapOf("ok" to JsonPrimitive(true), "securityMode" to JsonPrimitive(label)))
            }
            "inspect_phone_screen" -> {
                if (AiSkill.VOICE_ACCESS_PHONE.id in disabledSkills) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Voice Access skill is disabled in Settings.")))
                }
                if (aiModel != EclipseAiModel.RADIUM && aiModel != EclipseAiModel.URANIUM && aiModel != EclipseAiModel.LIVE_5_5) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Accessibility screen inspection requires Radium, Uranium, or 5.5 Live.")))
                }
                val svc = EclipseAccessibilityService.currentInstance()
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Accessibility permission is not enabled for EclipseHome.")))
                return JsonObject(mapOf("ok" to JsonPrimitive(true), "screenSummary" to JsonPrimitive(svc.inspectVisibleScreenSummary())))
            }

            "perform_phone_action" -> {
                if (AiSkill.VOICE_ACCESS_PHONE.id in disabledSkills) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Voice Access skill is disabled in Settings.")))
                }
                if (aiModel != EclipseAiModel.RADIUM && aiModel != EclipseAiModel.URANIUM && aiModel != EclipseAiModel.LIVE_5_5) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Phone control requires Eclipse AI 4 Radium, 5 Uranium, or 5.5 Live.")))
                }
                val svc = EclipseAccessibilityService.currentInstance()
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Accessibility permission is not enabled.")))
                val action = args["action"]?.jsonPrimitive?.content.orEmpty()
                val label = args["targetLabel"]?.jsonPrimitive?.content.orEmpty()
                val inputText = args["inputText"]?.jsonPrimitive?.content.orEmpty()
                val (ok, msg) = svc.executeDeviceAction(action, label, inputText)
                if (ok) executedActions += "Voice Access: $msg"
                return JsonObject(mapOf("ok" to JsonPrimitive(ok), "message" to JsonPrimitive(msg)))
            }
        }

        if (AiSkill.SMART_HOME_CONTROL.id in disabledSkills && name != "add_custom_device_function") {
            return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Smart Home Control skill is disabled in Settings.")))
        }

        if (household == null) {
            return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Household not initialized")))
        }

        return when (name) {
            "get_home_snapshot" -> JsonObject(
                mapOf(
                    "ok" to JsonPrimitive(true),
                    "devices" to JsonArray(devices.map {
                        JsonPrimitive("${it.name} (${it.room}): ${if (it.powerOn) "ON" else "OFF"} ${it.numericValue}${it.unit}")
                    }),
                    "sensors" to JsonArray(sensors.map {
                        JsonPrimitive("${it.name}: ${it.readingValue}${it.unit} (${it.alertLevel})")
                    }),
                    "routines" to JsonArray(routines.map { JsonPrimitive(it.name) }),
                    "rulesCount" to JsonPrimitive(rules.size)
                )
            )

            "control_device" -> {
                val query = args["deviceName"]?.jsonPrimitive?.content.orEmpty().trim()
                val powerOn = args["powerOn"]?.jsonPrimitive?.booleanOrNull ?: true
                val requestedVal = args["numericValue"]?.jsonPrimitive?.intOrNull?.toLong()
                val modeOrInput = args["modeOrInput"]?.jsonPrimitive?.content.orEmpty().trim()

                val target = devices.firstOrNull { it.name.equals(query, ignoreCase = true) }
                    ?: devices.firstOrNull {
                        it.name.contains(query, ignoreCase = true) || query.contains(it.name, ignoreCase = true)
                    }
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("No device matching '$query' found.")))

                val finalValue = requestedVal ?: target.numericValue
                val updatedTools = if (modeOrInput.isNotBlank()) {
                    when (target.parsedType) {
                        DeviceType.TV -> mapOf("input" to modeOrInput)
                        DeviceType.AIR_CONDITIONER -> mapOf("mode" to modeOrInput)
                        DeviceType.THERMOSTAT -> mapOf("hvacMode" to modeOrInput)
                        DeviceType.LIGHT -> mapOf("colorPreset" to modeOrInput)
                        DeviceType.SPEAKER -> mapOf("eqMode" to modeOrInput)
                        DeviceType.FAN_PURIFIER -> mapOf("mode" to modeOrInput)
                        DeviceType.CAMERA -> mapOf("nightVision" to modeOrInput)
                        else -> emptyMap()
                    }
                } else null

                val result = repository.updateDeviceState(household.id, target, powerOn, finalValue, updatedTools)
                if (result.isSuccess) {
                    executedActions += "${target.name} → ${if (powerOn) "ON" else "OFF"} ($finalValue${target.unit})"
                    JsonObject(mapOf("ok" to JsonPrimitive(true), "device" to JsonPrimitive(target.name)))
                } else {
                    JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive(result.exceptionOrNull()?.localizedMessage ?: "Update failed")))
                }
            }

            "add_custom_device_function" -> {
                if (AiSkill.CUSTOM_DEVICE_FUNCTIONS.id in disabledSkills) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Custom Device Functions skill is disabled in Settings.")))
                }
                val query = args["deviceName"]?.jsonPrimitive?.content.orEmpty().trim()
                val fnName = args["functionName"]?.jsonPrimitive?.content.orEmpty().trim().take(36)
                val desc = args["description"]?.jsonPrimitive?.content.orEmpty().trim().take(120)
                val powerOn = args["powerOn"]?.jsonPrimitive?.booleanOrNull ?: true
                val numVal = args["numericValue"]?.jsonPrimitive?.intOrNull?.toLong()
                val mode = args["modeOrInput"]?.jsonPrimitive?.content.orEmpty().trim().take(32)

                val target = devices.firstOrNull {
                    it.name.equals(query, ignoreCase = true) ||
                        it.name.contains(query, ignoreCase = true)
                } ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("No device matching '$query' found.")))

                val fn = CustomDeviceFunction(
                    id = "fn_${UUID.randomUUID().toString().take(8)}",
                    name = fnName.ifBlank { "Uranium Preset" },
                    description = desc.ifBlank { "Created by Eclipse AI 5 Uranium" },
                    targetPowerOn = powerOn,
                    targetNumericValue = numVal,
                    modeOrInput = mode,
                    createdWithUranium = true
                )
                val nextList = (target.parsedCustomFunctions + fn).takeLast(12)
                val res = repository.updateDeviceCustomFunctions(household.id, target, nextList)
                if (res.isSuccess) {
                    executedActions += "Added '${fn.name}' to ${target.name}"
                    JsonObject(mapOf("ok" to JsonPrimitive(true), "functionName" to JsonPrimitive(fn.name), "device" to JsonPrimitive(target.name)))
                } else {
                    JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive(res.exceptionOrNull()?.localizedMessage ?: "Failed to save custom function")))
                }
            }

            "run_routine" -> {
                val query = args["routineName"]?.jsonPrimitive?.content.orEmpty().trim()
                val routine = routines.firstOrNull { it.name.equals(query, ignoreCase = true) }
                    ?: routines.firstOrNull {
                        it.name.contains(query, ignoreCase = true) || query.contains(it.name, ignoreCase = true)
                    }
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("No routine matching '$query' found.")))

                val result = repository.runRoutine(household.id, routine, devices)
                if (result.isSuccess) {
                    val count = result.getOrDefault(0)
                    executedActions += "Ran routine '${routine.name}' ($count devices)"
                    JsonObject(mapOf("ok" to JsonPrimitive(true), "updatedDevices" to JsonPrimitive(count)))
                } else {
                    JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive(result.exceptionOrNull()?.localizedMessage ?: "Failed to run routine")))
                }
            }

            "create_automation_rule" -> {
                val ruleName = args["ruleName"]?.jsonPrimitive?.content.orEmpty().trim()
                val sensorQuery = args["sensorName"]?.jsonPrimitive?.content.orEmpty().trim()
                val opRaw = args["operator"]?.jsonPrimitive?.content
                val threshold = args["threshold"]?.jsonPrimitive?.doubleOrNull ?: 50.0
                val deviceQuery = args["deviceName"]?.jsonPrimitive?.content.orEmpty().trim()
                val targetPowerOn = args["targetPowerOn"]?.jsonPrimitive?.booleanOrNull ?: true

                val sensor = sensors.firstOrNull { it.name.contains(sensorQuery, ignoreCase = true) }
                val device = devices.firstOrNull { it.name.contains(deviceQuery, ignoreCase = true) }

                if (sensor == null || device == null) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Could not find sensor '$sensorQuery' or device '$deviceQuery'.")))
                }

                val res = repository.createAutomationRule(
                    householdId = household.id,
                    memberUids = household.memberUids,
                    name = ruleName.ifBlank { "${sensor.name} Rule" },
                    sensor = sensor,
                    operator = RuleOperator.fromRaw(opRaw),
                    threshold = threshold,
                    device = device,
                    targetPowerOn = targetPowerOn,
                    targetValue = if (targetPowerOn) device.numericValue.coerceAtLeast(50L) else 0L
                )
                if (res.isSuccess) {
                    executedActions += "Created rule '$ruleName'"
                    JsonObject(mapOf("ok" to JsonPrimitive(true), "ruleName" to JsonPrimitive(ruleName)))
                } else {
                    JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive(res.exceptionOrNull()?.localizedMessage ?: "Rule creation failed")))
                }
            }

            else -> JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Unknown tool '$name'")))
        }
    }

    private fun extractJsonObject(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
    }

    companion object {
        private const val TAG = "SmartHomeAiAssistant"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:404|429|500|502|503|504)\\b")
        private val MODEL_FAILOVER_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
            "not found", "is not supported", "billing", "blaze", "pay-as-you-go", "failed_precondition",
            "permission_denied", "thought_signature"
        )
        private val VIDEO_BLUEPRINT_KEYWORDS = listOf(
            "capcut", "inshot", "video edit", "edit a video", "edit video", "montage",
            "tiktok", "reel", "reels", "youtube shorts", "shorts", "timeline",
            "b-roll", "keyframe", "transition", "storyboard", "video script", "video blueprint",
            "9:16", "16:9", "60fps", "color grade", "cut clip"
        )

        internal fun shouldSynthesizeVideoBlueprint(prompt: String): Boolean {
            val lower = prompt.lowercase()
            return VIDEO_BLUEPRINT_KEYWORDS.any { it in lower }
        }
    }
}
