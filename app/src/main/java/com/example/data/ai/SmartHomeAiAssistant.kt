package com.example.data.ai

import android.util.Log
import com.example.data.model.AutomationRule
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.Household
import com.example.data.model.RuleOperator
import com.example.data.model.SmartDevice
import com.example.data.remote.SmartHomeRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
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

data class AiReplyResult(
    val replyText: String,
    val executedActions: List<String>
)

class SmartHomeAiAssistant(
    private val repository: SmartHomeRepository
) {
    private val getHomeSnapshotTool = FunctionDeclaration(
        name = "get_home_snapshot",
        description = "Inspect all current smart devices, sensors, routines, and automation rules in the user's home.",
        parameters = emptyMap()
    )

    private val controlDeviceTool = FunctionDeclaration(
        name = "control_device",
        description = "Control any linked smart home appliance (TV, Air Conditioner, Light, Thermostat, Lock, Plug, Camera, Speaker, Air Purifier, Sensor Hub), including power, numeric level (volume/temperature/brightness/speed), or appliance mode/input.",
        parameters = mapOf(
            "deviceName" to Schema.string("Name or partial name of the linked smart device."),
            "powerOn" to Schema.boolean("True to turn on or lock; false to turn off or unlock."),
            "numericValue" to Schema.integer("Optional primary numeric level: brightness % (5-100), temperature °C (15-30), volume (0-100), or speed (1-5)."),
            "modeOrInput" to Schema.string("Optional appliance setting such as TV input ('HDMI 1', 'Apps'), AC mode ('Cool', 'Heat', 'Dry', 'Fan'), or EQ/Color preset.")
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
            "sensorName" to Schema.string("Name of the trigger sensor (e.g., 'Air Quality Index', 'Living Temp')."),
            "operator" to Schema.enumeration(
                values = listOf("GREATER_THAN", "LESS_THAN", "EQUALS"),
                description = "Comparison operator."
            ),
            "threshold" to Schema.double("Numeric threshold value."),
            "deviceName" to Schema.string("Name of the target smart device to control."),
            "targetPowerOn" to Schema.boolean("Whether to turn the target device on (true) or off (false).")
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            tools = listOf(
                Tool.functionDeclarations(
                    listOf(
                        getHomeSnapshotTool,
                        controlDeviceTool,
                        runRoutineTool,
                        createRuleTool
                    )
                )
            ),
            systemInstruction = content {
                text(
                    """
                    You are Eclipse AI, the built-in smart home assistant for EclipseHome.
                    You help users with TWO capabilities:
                    1. App Guidance: Explain clearly how to use any feature in EclipseHome:
                       - Unified Dashboard (Bluetooth discovery with auto-detection for TV, Air Conditioner, Lights, Locks, Speakers, Sensors; tailored per-device remote & tool decks; Quick Routine button)
                       - Real-Time Sensors (live telemetry linked from sensors and smart appliances, sparklines, spike testing)
                       - Routines & Automations (one-tap scenes and IF-THEN rules)
                       - Offline Connectivity Gate & Room Cached Mode (read-only accessibility when offline)
                       - Emergency SOS (add admins by E-Mail with optional SMS phone; shares GPS location in-app to online admins, or opens pre-filled offline SMS Intent).
                    2. Direct Device Execution: Whenever the user asks to check status, toggle/dim lights, change TV volume/input, adjust AC temperature/mode, lock/unlock doors, run routines, or create automation rules, ALWAYS invoke the declared tools so changes actually happen.
                    Be concise, friendly, and report exact actions taken. Never claim a device changed unless the tool succeeded.
                    """.trimIndent()
                )
            }
        )
    }

    private var chatSession: Chat? = null

    fun resetSession() {
        chatSession = null
    }

    suspend fun sendUserMessage(
        userMessage: String,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>,
        onStreamingText: (String) -> Unit = {}
    ): AiReplyResult = withContext(Dispatchers.IO) {
        val chat = chatSession ?: model.startChat().also { chatSession = it }
        val executedActions = mutableListOf<String>()

        val stateSummary = buildString {
            appendLine("[Current Home Context]")
            appendLine("Home: ${household?.name ?: "Unloaded"}")
            appendLine("Devices: ${devices.joinToString { "${it.name} (${it.room}, ${it.deviceType}, powerOn=${it.powerOn}, value=${it.numericValue}${it.unit})" }.ifBlank { "None linked yet" }}")
            appendLine("Sensors: ${sensors.joinToString { "${it.name}: ${it.readingValue}${it.unit} [${it.alertLevel}]" }.ifBlank { "None linked yet" }}")
            appendLine("Routines: ${routines.joinToString { it.name }.ifBlank { "None created yet" }}")
        }

        try {
            var nextPrompt: String? = "$stateSummary\nUser: $userMessage"
            var nextToolContent: com.google.firebase.ai.type.Content? = null
            var finalReply = StringBuilder()
            var rounds = 0

            while (rounds < 4) {
                val roundText = StringBuilder()
                val roundCalls = mutableListOf<FunctionCallPart>()

                withTimeout(60_000L) {
                    val stream = if (nextPrompt != null) {
                        val prompt = nextPrompt!!
                        nextPrompt = null
                        chat.sendMessageStream(prompt)
                    } else {
                        val toolMsg = nextToolContent!!
                        nextToolContent = null
                        chat.sendMessageStream(toolMsg)
                    }
                    stream.collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            roundText.append(chunkText)
                            onStreamingText(roundText.toString())
                        }
                        if (chunk.functionCalls.isNotEmpty()) {
                            roundCalls += chunk.functionCalls
                        }
                    }
                }

                if (roundCalls.isEmpty()) {
                    finalReply = roundText
                    break
                }

                rounds++
                val responseParts = roundCalls.map { call ->
                    val resultJson = withTimeout(15_000L) {
                        executeToolCall(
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

                nextToolContent = content("user") {
                    responseParts.forEach { part(it) }
                }
            }

            val text = finalReply.toString().trim()
                .ifBlank {
                    if (executedActions.isNotEmpty()) {
                        "Done: ${executedActions.joinToString("; ")}"
                    } else {
                        "Command processed."
                    }
                }
            AiReplyResult(replyText = text, executedActions = executedActions)
        } catch (e: TimeoutCancellationException) {
            chatSession = null
            Log.e(TAG, "AI assistant request timed out", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            chatSession = null
            Log.e(TAG, "AI assistant error", e)
            throw e
        }
    }

    private suspend fun executeToolCall(
        name: String,
        args: Map<String, JsonElement>,
        household: Household?,
        devices: List<SmartDevice>,
        sensors: List<HomeSensor>,
        routines: List<HomeRoutine>,
        rules: List<AutomationRule>,
        executedActions: MutableList<String>
    ): JsonObject {
        if (household == null) {
            return JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Household not initialized")))
        }

        return when (name) {
            "get_home_snapshot" -> {
                JsonObject(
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
            }

            "control_device" -> {
                val query = args["deviceName"]?.jsonPrimitive?.content.orEmpty().trim()
                val powerOn = args["powerOn"]?.jsonPrimitive?.booleanOrNull ?: true
                val requestedVal = args["numericValue"]?.jsonPrimitive?.intOrNull?.toLong()
                val modeOrInput = args["modeOrInput"]?.jsonPrimitive?.content.orEmpty().trim()

                val target = devices.firstOrNull {
                    it.name.equals(query, ignoreCase = true)
                } ?: devices.firstOrNull {
                    it.name.contains(query, ignoreCase = true) || query.contains(it.name, ignoreCase = true)
                }

                if (target == null) {
                    return JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(false),
                            "error" to JsonPrimitive("No device matching '$query' found.")
                        )
                    )
                }

                val finalValue = requestedVal ?: target.numericValue
                val updatedTools = if (modeOrInput.isNotBlank()) {
                    when (target.parsedType) {
                        com.example.data.model.DeviceType.TV -> mapOf("input" to modeOrInput)
                        com.example.data.model.DeviceType.AIR_CONDITIONER -> mapOf("mode" to modeOrInput)
                        com.example.data.model.DeviceType.THERMOSTAT -> mapOf("hvacMode" to modeOrInput)
                        com.example.data.model.DeviceType.LIGHT -> mapOf("colorPreset" to modeOrInput)
                        com.example.data.model.DeviceType.SPEAKER -> mapOf("eqMode" to modeOrInput)
                        com.example.data.model.DeviceType.FAN_PURIFIER -> mapOf("mode" to modeOrInput)
                        com.example.data.model.DeviceType.CAMERA -> mapOf("nightVision" to modeOrInput)
                        else -> emptyMap()
                    }
                } else null

                val result = repository.updateDeviceState(household.id, target, powerOn, finalValue, updatedTools)
                if (result.isSuccess) {
                    val actionLabel = "${target.name} → ${if (powerOn) "ON" else "OFF"} ($finalValue${target.unit})"
                    executedActions += actionLabel
                    JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(true),
                            "device" to JsonPrimitive(target.name),
                            "powerOn" to JsonPrimitive(powerOn),
                            "numericValue" to JsonPrimitive(finalValue)
                        )
                    )
                } else {
                    JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(false),
                            "error" to JsonPrimitive(result.exceptionOrNull()?.localizedMessage ?: "Failed to update device")
                        )
                    )
                }
            }

            "run_routine" -> {
                val query = args["routineName"]?.jsonPrimitive?.content.orEmpty().trim()
                val routine = routines.firstOrNull {
                    it.name.equals(query, ignoreCase = true)
                } ?: routines.firstOrNull {
                    it.name.contains(query, ignoreCase = true) || query.contains(it.name, ignoreCase = true)
                }

                if (routine == null) {
                    return JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(false),
                            "error" to JsonPrimitive("No routine matching '$query' found.")
                        )
                    )
                }

                val result = repository.runRoutine(household.id, routine, devices)
                if (result.isSuccess) {
                    val count = result.getOrDefault(0)
                    executedActions += "Ran routine '${routine.name}' ($count devices)"
                    JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(true),
                            "routine" to JsonPrimitive(routine.name),
                            "updatedDevices" to JsonPrimitive(count)
                        )
                    )
                } else {
                    JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(false),
                            "error" to JsonPrimitive(result.exceptionOrNull()?.localizedMessage ?: "Failed to run routine")
                        )
                    )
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
                    return JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(false),
                            "error" to JsonPrimitive("Could not find matching sensor '$sensorQuery' or device '$deviceQuery'.")
                        )
                    )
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
                    JsonObject(
                        mapOf(
                            "ok" to JsonPrimitive(false),
                            "error" to JsonPrimitive(res.exceptionOrNull()?.localizedMessage ?: "Rule creation failed")
                        )
                    )
                }
            }

            else -> JsonObject(mapOf("ok" to JsonPrimitive(false), "error" to JsonPrimitive("Unknown tool '$name'")))
        }
    }

    private companion object {
        const val TAG = "SmartHomeAiAssistant"
    }
}
