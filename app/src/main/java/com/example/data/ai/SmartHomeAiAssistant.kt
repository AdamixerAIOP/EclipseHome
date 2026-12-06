package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.core.EclipseAccessibilityService
import com.example.data.model.AttachedAiFile
import com.example.data.model.AutomationRule
import com.example.data.model.CustomDeviceFunction
import com.example.data.model.DeviceType
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.Household
import com.example.data.model.RuleOperator
import com.example.data.model.SmartDevice
import com.example.data.remote.SmartHomeRepository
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
    val audioFilePath: String? = null,
    val audioTitle: String? = null,
    val audioMetadata: String? = null,
    val audioLyricsOrScore: String? = null,
    val videoTitle: String? = null,
    val videoFrames: List<GeneratedVideoFrame> = emptyList()
)

class SmartHomeAiAssistant(
    private val context: Context,
    private val repository: SmartHomeRepository
) {
    private val mediaEngine by lazy { UraniumMediaEngine(context.applicationContext) }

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
        description = "Read visible UI elements on the user's current Android screen using Accessibility Service (Radium/Uranium only).",
        parameters = emptyMap()
    )

    private val performPhoneActionTool = FunctionDeclaration(
        name = "perform_phone_action",
        description = "Perform an Android Accessibility action on the user's device: HOME, BACK, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, SCROLL_DOWN, SCROLL_UP, or CLICK_LABEL.",
        parameters = mapOf(
            "action" to Schema.enumeration(
                values = listOf(
                    "HOME", "BACK", "RECENTS", "NOTIFICATIONS",
                    "QUICK_SETTINGS", "SCROLL_DOWN", "SCROLL_UP", "CLICK_LABEL"
                ),
                description = "Accessibility action to perform."
            ),
            "targetLabel" to Schema.string("Visible text or label to tap when action is CLICK_LABEL.")
        ),
        optionalParameters = listOf("targetLabel")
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

    private fun toolsForModel(aiModel: EclipseAiModel): List<Tool> {
        val decls = mutableListOf(
            getHomeSnapshotTool,
            controlDeviceTool,
            runRoutineTool,
            createRuleTool
        )
        if (aiModel == EclipseAiModel.RADIUM || aiModel == EclipseAiModel.URANIUM) {
            decls += inspectPhoneScreenTool
            decls += performPhoneActionTool
        }
        if (aiModel == EclipseAiModel.URANIUM) {
            decls += addCustomDeviceFunctionTool
        }
        return listOf(Tool.functionDeclarations(decls))
    }

    private fun systemInstructionFor(aiModel: EclipseAiModel): Content = content {
        text(
            when (aiModel) {
                EclipseAiModel.CARBON -> """
                    You are Eclipse AI 1 Carbon inside EclipseHome.
                    STRICT SCOPE: You ONLY answer questions about the EclipseHome app, its tabs (Home, Sensors, Routines, AI, Admins), linked smart devices, sensors, routines, rules, offline cached mode, Emergency SOS, plans/coins, and direct home actions.
                    If a user asks unrelated general coding, math, essay, or world trivia questions, politely explain that Eclipse AI 1 Carbon is dedicated strictly to EclipseHome assistance and suggest switching to Eclipse AI 2 Helium / 3 Hydrogen / 5 Uranium in the model picker.
                    Use the smart-home tools whenever the user asks to inspect or control their devices.
                """.trimIndent()

                EclipseAiModel.HELIUM -> """
                    You are Eclipse AI 2 Helium, a fast everyday assistant inside EclipseHome.
                    Help clearly and concisely with simple tasks, everyday questions, imported files/images, and smart home device control.
                """.trimIndent()

                EclipseAiModel.HYDROGEN -> """
                    You are Eclipse AI 3 Hydrogen, a balanced reasoning assistant inside EclipseHome.
                    Help thoroughly with semi-complex analysis, summaries, troubleshooting, imported documents/code, and smart home automations.
                """.trimIndent()

                EclipseAiModel.RADIUM -> """
                    You are Eclipse AI 4 Radium, the device & smart-home controller inside EclipseHome.
                    You have Accessibility tools (inspect_phone_screen, perform_phone_action) to assist the user directly on their Android device AND full smart home control tools.
                    Always invoke the actual tool before claiming a phone or smart-home action happened.
                """.trimIndent()

                EclipseAiModel.URANIUM -> """
                    You are Eclipse AI 5 Uranium (EclipseHome Premium), a universal frontier assistant.
                    You handle everything: full-stack coding, deep analysis, math, architecture, file inspection, smart-home orchestration, Android accessibility control, and creating custom device functions (via add_custom_device_function).
                    Be thorough, exact, and directly helpful.
                """.trimIndent()
            }
        )
    }

    private fun buildGenerativeModel(
        aiModel: EclipseAiModel,
        modelName: String,
        level: ThinkingLevel,
        attachTools: Boolean
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        tools = if (attachTools) toolsForModel(aiModel) else null,
        systemInstruction = systemInstructionFor(aiModel)
    )

    private val chatHistoryByModel = mutableMapOf<String, MutableList<Content>>()

    fun resetSession(modelId: String? = null) {
        if (modelId == null) {
            chatHistoryByModel.clear()
        } else {
            chatHistoryByModel.remove(modelId)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFailover(
        aiModel: EclipseAiModel,
        preferLiteOnly: Boolean,
        attachTools: Boolean = true,
        block: suspend (GenerativeModel, Boolean) -> T
    ): Pair<T, Boolean> {
        val useLiteFirst = preferLiteOnly ||
            aiModel == EclipseAiModel.CARBON ||
            aiModel == EclipseAiModel.HELIUM

        if (useLiteFirst) {
            val lite = buildGenerativeModel(
                aiModel = aiModel,
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                attachTools = attachTools
            )
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(lite, true) } to true
        }

        val primary = buildGenerativeModel(
            aiModel = aiModel,
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            attachTools = attachTools
        )
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, false) } to false
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "${aiModel.displayName} primary timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "${aiModel.displayName} transient error; failing over to flash-lite", e)
        }

        val fallback = buildGenerativeModel(
            aiModel = aiModel,
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            attachTools = attachTools
        )
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) } to true
    }

    suspend fun sendUserMessage(
        aiModel: EclipseAiModel,
        userMessage: String,
        creationMode: UraniumCreationMode = UraniumCreationMode.AUTO_CHAT,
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

        // Specialized Uranium Generative Workflows
        if (aiModel == EclipseAiModel.URANIUM) {
            when (creationMode) {
                UraniumCreationMode.IMAGE_OR_LOGO -> {
                    val refBmp = attachments.firstNotNullOfOrNull { file ->
                        file.imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    } ?: liveCameraBitmap ?: liveScreenBitmap
                    val isLogoPrompt = userMessage.contains("logo", ignoreCase = true) ||
                        userMessage.contains("icon", ignoreCase = true) ||
                        userMessage.contains("badge", ignoreCase = true)
                    val bundle = mediaEngine.generateImageOrLogo(
                        prompt = userMessage,
                        referenceBitmap = refBmp,
                        asAppLogo = isLogoPrompt
                    )
                    return@withContext AiReplyResult(
                        replyText = bundle.replyText,
                        executedActions = listOf("Generated AI Image (Uranium)"),
                        tokensUsed = letterTokens,
                        generatedImage = bundle.generatedImage
                    )
                }

                UraniumCreationMode.MUSIC -> {
                    val bundle = mediaEngine.generateMusicComposition(userMessage)
                    return@withContext AiReplyResult(
                        replyText = bundle.replyText,
                        executedActions = listOf("Synthesized WAV Music Track (Uranium)"),
                        tokensUsed = letterTokens,
                        audioFilePath = bundle.audioFilePath,
                        audioTitle = bundle.audioTitle,
                        audioMetadata = bundle.audioMetadata,
                        audioLyricsOrScore = bundle.audioLyricsOrScore
                    )
                }

                UraniumCreationMode.VIDEO -> {
                    val bundle = mediaEngine.generateVideoStoryboard(userMessage)
                    return@withContext AiReplyResult(
                        replyText = bundle.replyText,
                        executedActions = listOf("Directed ${bundle.videoFrames.size}-Scene AI Video (Uranium)"),
                        tokensUsed = letterTokens,
                        videoTitle = bundle.videoTitle,
                        videoFrames = bundle.videoFrames
                    )
                }

                UraniumCreationMode.DEEP_RESEARCH -> {
                    val text = mediaEngine.runDeepResearch(userMessage, stateSummary)
                    return@withContext AiReplyResult(
                        replyText = text,
                        executedActions = listOf("Completed Deep Research Brief (Uranium)"),
                        tokensUsed = letterTokens
                    )
                }

                UraniumCreationMode.AUTO_CHAT -> Unit
            }
        }

        val executedActions = mutableListOf<String>()
        val historyList = chatHistoryByModel.getOrPut(aiModel.id) { mutableListOf() }

        try {
            val turnHistory = historyList.toMutableList()
            var nextMessageContent: Content = buildUserTurnContent(
                aiModel = aiModel,
                stateSummary = stateSummary,
                userMessage = userMessage,
                attachments = attachments,
                liveCameraBitmap = liveCameraBitmap,
                liveScreenBitmap = liveScreenBitmap
            )

            var finalReply = ""
            var rounds = 0
            var useLiteForRemaining = false

            while (rounds < 4) {
                val (roundResult, usedLite) = runWithFailover(
                    aiModel = aiModel,
                    preferLiteOnly = useLiteForRemaining,
                    attachTools = true
                ) { model, isFallback ->
                    if (isFallback) onStreamingText("")
                    val roundText = StringBuilder()
                    val roundCalls = mutableListOf<FunctionCallPart>()
                    val chat = model.startChat(history = turnHistory.toList())
                    chat.sendMessageStream(nextMessageContent).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            roundText.append(chunkText)
                            onStreamingText(roundText.toString())
                        }
                        if (chunk.functionCalls.isNotEmpty()) {
                            roundCalls += chunk.functionCalls
                        }
                    }
                    roundText.toString() to roundCalls.toList()
                }

                if (usedLite) useLiteForRemaining = true
                val (roundText, roundCalls) = roundResult

                if (roundCalls.isEmpty()) {
                    finalReply = roundText
                    break
                }

                rounds++
                val responseParts = roundCalls.map { call ->
                    val resultJson = withTimeout(15_000L) {
                        executeToolCall(
                            aiModel = aiModel,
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
                turnHistory += content("model") {
                    roundCalls.forEach { part(it) }
                }
                nextMessageContent = content("user") {
                    responseParts.forEach { part(it) }
                }
            }

            val text = finalReply.trim().ifBlank {
                if (executedActions.isNotEmpty()) {
                    "Done: ${executedActions.joinToString("; ")}"
                } else {
                    "Processed."
                }
            }

            historyList += content("user") { text(userMessage) }
            historyList += content("model") { text(text) }
            while (historyList.size > 16) {
                historyList.removeAt(0)
            }

            AiReplyResult(
                replyText = text,
                executedActions = executedActions,
                tokensUsed = letterTokens
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "${aiModel.displayName} timed out", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "${aiModel.displayName} failed", e)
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
        stateSummary: String,
        userMessage: String,
        attachments: List<AttachedAiFile>,
        liveCameraBitmap: Bitmap?,
        liveScreenBitmap: Bitmap?
    ): Content = content("user") {
        val accSummary = if (aiModel == EclipseAiModel.RADIUM || aiModel == EclipseAiModel.URANIUM) {
            EclipseAccessibilityService.currentInstance()?.inspectVisibleScreenSummary()
        } else null

        val promptHeader = buildString {
            appendLine(stateSummary)
            if (!accSummary.isNullOrBlank()) {
                appendLine("[Android Accessibility Context]")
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

    private suspend fun executeToolCall(
        aiModel: EclipseAiModel,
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
            "inspect_phone_screen" -> {
                if (aiModel != EclipseAiModel.RADIUM && aiModel != EclipseAiModel.URANIUM) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Accessibility screen inspection requires Radium or Uranium.")))
                }
                val svc = EclipseAccessibilityService.currentInstance()
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Accessibility permission is not enabled for EclipseHome.")))
                return JsonObject(mapOf("ok" to JsonPrimitive(true), "screenSummary" to JsonPrimitive(svc.inspectVisibleScreenSummary())))
            }

            "perform_phone_action" -> {
                if (aiModel != EclipseAiModel.RADIUM && aiModel != EclipseAiModel.URANIUM) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Phone control requires Eclipse AI 4 Radium or 5 Uranium.")))
                }
                val svc = EclipseAccessibilityService.currentInstance()
                    ?: return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Accessibility permission is not enabled.")))
                val action = args["action"]?.jsonPrimitive?.content.orEmpty()
                val label = args["targetLabel"]?.jsonPrimitive?.content.orEmpty()
                val (ok, msg) = svc.executeDeviceAction(action, label)
                if (ok) executedActions += "Phone: $msg"
                return JsonObject(mapOf("ok" to JsonPrimitive(ok), "message" to JsonPrimitive(msg)))
            }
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
                if (aiModel != EclipseAiModel.URANIUM) {
                    return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Custom device functions require Eclipse AI 5 Uranium (Premium).")))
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

    private companion object {
        const val TAG = "SmartHomeAiAssistant"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
