package com.adamixeraiop.android.eclipsehome.data.ai

import android.util.Log
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationQuote
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationUnit
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.MemberPresenceTrigger
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.WeatherConditionType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class AiConditionSpec(
    val type: String = "MANUAL",
    val hour: Int = 8,
    val minute: Int = 0,
    val daysOfWeek: List<Int> = emptyList(),
    val deviceId: String = "",
    val expectedPowerOn: Boolean = true,
    val thresholdValue: Long? = null,
    val presence: String = "ARRIVE_HOME",
    val locationMode: String = "PRESENT",
    val weather: String = "CLEAR",
    val securityMode: String = "DISARMED"
)

@Serializable
private data class AiConditionListSpec(
    val conditions: List<AiConditionSpec> = emptyList()
)

@Serializable
private data class AiActionSpec(
    val type: String = "CONTROL_DEVICE",
    val deviceId: String = "",
    val powerOn: Boolean = true,
    val numericValue: Long? = null,
    val modeOrPreset: String = "",
    val delayHours: Int = 0,
    val delayMinutes: Int = 0,
    val delaySeconds: Int = 10,
    val message: String = "",
    val locationMode: String = "PRESENT",
    val targetRoutineId: String = "",
    val securityMode: String = "DISARMED"
)

@Serializable
private data class AiActionListSpec(
    val actions: List<AiActionSpec> = emptyList()
)

@Serializable
private data class AiFullRoutineSpec(
    val name: String = "Smart Routine",
    val conditions: List<AiConditionSpec> = emptyList(),
    val actions: List<AiActionSpec> = emptyList()
)

@Serializable
private data class AiGiftDurationSpec(
    val unit: String = "DAYS",
    val amount: Int = 30
)

/**
 * Structured AI engine for Full Routine, Condition, Action, and Custom Gift Duration generation.
 * Powered by Eclipse AI 4 Radium (Free / Premium-Lite) or Eclipse AI 5 Uranium (Full Premium)
 * on free-tier Gemini (`gemini-4-hydrogen` with `gemini-3.5-flash-lite` failover).
 */
object RoutineAndGiftAiEngine {

    private const val TAG = "RoutineAndGiftAiEngine"
    private const val TIMEOUT_MS = 25_000L
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    fun modelLabelFor(isFullPremium: Boolean): String =
        if (isFullPremium) "Eclipse AI 5 Uranium" else "Eclipse AI 4 Radium"

    private suspend fun generateJson(prompt: String, schema: Schema): String {
        val primaryConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = ThinkingLevel.LOW
            }
        }
        return try {
            withTimeout(TIMEOUT_MS) {
                Firebase.ai.generativeModel(
                    modelName = "gemini-4-hydrogen",
                    generationConfig = primaryConfig
                ).generateContent(prompt).text.orEmpty().trim()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            withTimeout(TIMEOUT_MS) {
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
    }

    private fun extractJsonObject(raw: String): String {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        return if (start >= 0 && end > start) raw.substring(start, end + 1) else raw.trim()
    }

    private fun buildDeviceCatalog(devices: List<SmartDevice>): String =
        if (devices.isEmpty()) "(no devices linked yet)"
        else devices.joinToString("\n") { d ->
            "- id=\"${d.id}\" name=\"${d.name}\" type=${d.deviceType} room=\"${d.room}\" power=${d.powerOn} value=${d.numericValue} unit=\"${d.unit}\""
        }

    private fun buildRoutineCatalog(routines: List<SmartRoutine>): String =
        if (routines.isEmpty()) "(no existing routines)"
        else routines.joinToString("\n") { r ->
            "- id=\"${r.id}\" name=\"${r.name}\""
        }

    private fun conditionSchema(): Schema = Schema.obj(
        properties = mapOf(
            "type" to Schema.string("One of: MANUAL, TIME, DEVICE_STATUS, MEMBER_LOCATION, LOCATION_MODE, WEATHER, SECURITY_MODE"),
            "hour" to Schema.integer("Hour 0-23 for TIME"),
            "minute" to Schema.integer("Minute 0-59 for TIME"),
            "daysOfWeek" to Schema.array(Schema.integer("ISO weekday 1=Mon..7=Sun")),
            "deviceId" to Schema.string("Exact device id for DEVICE_STATUS"),
            "expectedPowerOn" to Schema.boolean("Expected power state for DEVICE_STATUS"),
            "thresholdValue" to Schema.integer("Optional threshold numeric value for DEVICE_STATUS"),
            "presence" to Schema.string("ARRIVE_HOME or LEAVE_HOME for MEMBER_LOCATION"),
            "locationMode" to Schema.string("PRESENT, AWAY, or URGENT for LOCATION_MODE"),
            "weather" to Schema.string("CLEAR, RAIN, CLOUDY, STORM, HOT, or COLD for WEATHER"),
            "securityMode" to Schema.string("ARMED_AWAY, ARMED_STAY, or DISARMED for SECURITY_MODE")
        ),
        optionalProperties = listOf(
            "hour", "minute", "daysOfWeek", "deviceId", "expectedPowerOn",
            "thresholdValue", "presence", "locationMode", "weather", "securityMode"
        )
    )

    private fun actionSchema(): Schema = Schema.obj(
        properties = mapOf(
            "type" to Schema.string("One of: CONTROL_DEVICE, DELAY, NOTIFY_MEMBERS, SPEAK_SPEAKER, CONFIRM_RUN, CHANGE_LOCATION_MODE, RUN_ROUTINE, CHANGE_SECURITY_MODE"),
            "deviceId" to Schema.string("Exact device id for CONTROL_DEVICE"),
            "powerOn" to Schema.boolean("ON (true) or OFF (false) for CONTROL_DEVICE"),
            "numericValue" to Schema.integer("Optional level: 16-30 for AC/Thermostat, 5-100 for Lights/TV/Speaker/Fan"),
            "modeOrPreset" to Schema.string("Optional short preset/mode name (max 24 chars)"),
            "delayHours" to Schema.integer("Hours 0-24 for DELAY"),
            "delayMinutes" to Schema.integer("Minutes 0-59 for DELAY"),
            "delaySeconds" to Schema.integer("Seconds 0-59 for DELAY"),
            "message" to Schema.string("Notification, speaker announcement, or confirmation message"),
            "locationMode" to Schema.string("PRESENT, AWAY, or URGENT for CHANGE_LOCATION_MODE"),
            "targetRoutineId" to Schema.string("Exact routine id for RUN_ROUTINE"),
            "securityMode" to Schema.string("ARMED_AWAY, ARMED_STAY, or DISARMED for CHANGE_SECURITY_MODE")
        ),
        optionalProperties = listOf(
            "deviceId", "powerOn", "numericValue", "modeOrPreset",
            "delayHours", "delayMinutes", "delaySeconds", "message",
            "locationMode", "targetRoutineId", "securityMode"
        )
    )

    private fun mapCondition(spec: AiConditionSpec, devicesById: Map<String, SmartDevice>): RoutineCondition? {
        return when (spec.type.trim().uppercase()) {
            "MANUAL" -> RoutineCondition.ManuallyRun()
            "TIME" -> {
                val days = spec.daysOfWeek.filter { it in 1..7 }.distinct().sorted().ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }
                RoutineCondition.TimeSchedule(
                    hour = spec.hour.coerceIn(0, 23),
                    minute = spec.minute.coerceIn(0, 59),
                    daysOfWeek = days
                )
            }
            "DEVICE_STATUS" -> {
                val dev = devicesById[spec.deviceId.trim()] ?: return null
                RoutineCondition.DeviceStatus(
                    deviceId = dev.id,
                    deviceName = dev.name,
                    expectedPowerOn = spec.expectedPowerOn,
                    thresholdValue = spec.thresholdValue
                )
            }
            "MEMBER_LOCATION" -> {
                val p = if (spec.presence.uppercase().contains("LEAVE")) MemberPresenceTrigger.LEAVE_HOME else MemberPresenceTrigger.ARRIVE_HOME
                RoutineCondition.MemberLocation(presence = p)
            }
            "LOCATION_MODE" -> RoutineCondition.LocationModeTrigger(
                mode = HouseholdLocationMode.fromRaw(spec.locationMode)
            )
            "WEATHER" -> RoutineCondition.WeatherTrigger(
                condition = WeatherConditionType.fromRaw(spec.weather)
            )
            "SECURITY_MODE" -> RoutineCondition.SecurityModeTrigger(
                mode = HouseholdSecurityMode.fromRaw(spec.securityMode)
            )
            else -> null
        }
    }

    private fun mapAction(
        spec: AiActionSpec,
        devicesById: Map<String, SmartDevice>,
        routinesById: Map<String, SmartRoutine>
    ): RoutineAction? {
        return when (spec.type.trim().uppercase()) {
            "CONTROL_DEVICE" -> {
                val dev = devicesById[spec.deviceId.trim()] ?: return null
                val clampedValue = if (!spec.powerOn) {
                    0L
                } else when (dev.parsedType) {
                    DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT ->
                        (spec.numericValue ?: dev.numericValue).coerceIn(16L, 30L)
                    DeviceType.LIGHT, DeviceType.SPEAKER, DeviceType.TV, DeviceType.FAN_PURIFIER ->
                        (spec.numericValue ?: dev.numericValue.coerceAtLeast(5L)).coerceIn(5L, 100L)
                    else -> spec.numericValue?.coerceIn(0L, 100L)
                }
                RoutineAction.ControlDevice(
                    deviceId = dev.id,
                    deviceName = dev.name,
                    powerOn = spec.powerOn,
                    numericValue = clampedValue,
                    modeOrPreset = spec.modeOrPreset.trim().take(24)
                )
            }
            "DELAY" -> {
                val h = spec.delayHours.coerceIn(0, 24)
                val m = spec.delayMinutes.coerceIn(0, 59)
                val s = spec.delaySeconds.coerceIn(0, 59)
                if (h == 0 && m == 0 && s == 0) {
                    RoutineAction.Delay(hours = 0, minutes = 0, seconds = 10)
                } else {
                    RoutineAction.Delay(hours = h, minutes = m, seconds = s)
                }
            }
            "NOTIFY_MEMBERS" -> RoutineAction.NotifyMembers(
                message = spec.message.trim().ifBlank { "Routine notification triggered." }.take(140)
            )
            "SPEAK_SPEAKER" -> RoutineAction.SpeakOnSpeaker(
                message = spec.message.trim().ifBlank { "Routine activated." }.take(140)
            )
            "CONFIRM_RUN" -> RoutineAction.ConfirmToRun(
                promptMessage = spec.message.trim().ifBlank { "Run this routine now?" }.take(140)
            )
            "CHANGE_LOCATION_MODE" -> RoutineAction.ChangeLocationMode(
                mode = HouseholdLocationMode.fromRaw(spec.locationMode)
            )
            "RUN_ROUTINE" -> {
                val r = routinesById[spec.targetRoutineId.trim()] ?: return null
                RoutineAction.RunAnotherRoutine(
                    targetRoutineId = r.id,
                    targetRoutineName = r.name
                )
            }
            "CHANGE_SECURITY_MODE" -> RoutineAction.ChangeSecurityMode(
                mode = HouseholdSecurityMode.fromRaw(spec.securityMode)
            )
            else -> null
        }
    }

    suspend fun synthesizeConditions(
        goalPrompt: String,
        devices: List<SmartDevice>,
        isFullPremium: Boolean
    ): Result<List<RoutineCondition>> = withContext(Dispatchers.IO) {
        val modelLabel = modelLabelFor(isFullPremium)
        val clean = goalPrompt.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a prompt describing when this routine should trigger."))
        }
        try {
            val maxItems = if (isFullPremium) "Up to 6 precise conditions." else "Up to 4 clear conditions."
            val schema = Schema.obj(
                properties = mapOf(
                    "conditions" to Schema.array(
                        items = conditionSchema(),
                        description = "Routine trigger conditions."
                    )
                )
            )
            val prompt = """
                You are $modelLabel designing smart-home routine IF conditions.
                $maxItems Only use exact deviceId values from the catalog for DEVICE_STATUS.
                Devices:
                ${buildDeviceCatalog(devices)}
                User request: $clean
            """.trimIndent()
            val raw = generateJson(prompt, schema)
            val parsed = jsonParser.decodeFromString<AiConditionListSpec>(extractJsonObject(raw))
            val mapped = parsed.conditions.mapNotNull { mapCondition(it, devices.associateBy { d -> d.id }) }
            if (mapped.isEmpty()) {
                Result.failure(IllegalStateException("$modelLabel could not generate matching conditions. Try describing a time, weather, mode, or device."))
            } else {
                Result.success(mapped)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to synthesize conditions", e)
            Result.failure(e)
        }
    }

    suspend fun synthesizeActions(
        goalPrompt: String,
        devices: List<SmartDevice>,
        existingRoutines: List<SmartRoutine>,
        isFullPremium: Boolean
    ): Result<List<RoutineAction>> = withContext(Dispatchers.IO) {
        val modelLabel = modelLabelFor(isFullPremium)
        val clean = goalPrompt.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a prompt describing what the routine should do."))
        }
        try {
            val maxItems = if (isFullPremium) "Up to 10 nuanced multi-step actions." else "Up to 6 clear actions."
            val schema = Schema.obj(
                properties = mapOf(
                    "actions" to Schema.array(
                        items = actionSchema(),
                        description = "Routine THEN actions."
                    )
                )
            )
            val prompt = """
                You are $modelLabel designing smart-home routine THEN actions.
                $maxItems Only use exact deviceId values for CONTROL_DEVICE and exact targetRoutineId values for RUN_ROUTINE.
                Devices:
                ${buildDeviceCatalog(devices)}
                Existing routines:
                ${buildRoutineCatalog(existingRoutines)}
                User request: $clean
            """.trimIndent()
            val raw = generateJson(prompt, schema)
            val parsed = jsonParser.decodeFromString<AiActionListSpec>(extractJsonObject(raw))
            val mapped = parsed.actions.mapNotNull {
                mapAction(it, devices.associateBy { d -> d.id }, existingRoutines.associateBy { r -> r.id })
            }
            if (mapped.isEmpty()) {
                Result.failure(IllegalStateException("$modelLabel could not match actions to that prompt. Try naming a device, delay, notification, or mode."))
            } else {
                Result.success(mapped)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to synthesize actions", e)
            Result.failure(e)
        }
    }

    suspend fun synthesizeFullRoutine(
        goalPrompt: String,
        devices: List<SmartDevice>,
        existingRoutines: List<SmartRoutine>,
        isFullPremium: Boolean
    ): Result<SmartRoutine> = withContext(Dispatchers.IO) {
        val modelLabel = modelLabelFor(isFullPremium)
        val clean = goalPrompt.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Describe the full routine you want to generate."))
        }
        try {
            val depthHint = if (isFullPremium) {
                "Craft a comprehensive multi-step routine with up to 5 conditions and 10 actions."
            } else {
                "Craft a clean routine with up to 3 conditions and 6 actions."
            }
            val schema = Schema.obj(
                properties = mapOf(
                    "name" to Schema.string("Short friendly routine name (max 36 chars)."),
                    "conditions" to Schema.array(items = conditionSchema(), description = "IF triggers."),
                    "actions" to Schema.array(items = actionSchema(), description = "THEN actions.")
                )
            )
            val prompt = """
                You are $modelLabel designing a complete smart-home IF-THEN routine.
                $depthHint
                If no trigger is specified, include a MANUAL condition.
                Only use exact deviceId values for DEVICE_STATUS / CONTROL_DEVICE and exact targetRoutineId values for RUN_ROUTINE.
                Devices:
                ${buildDeviceCatalog(devices)}
                Existing routines:
                ${buildRoutineCatalog(existingRoutines)}
                User request: $clean
            """.trimIndent()
            val raw = generateJson(prompt, schema)
            val parsed = jsonParser.decodeFromString<AiFullRoutineSpec>(extractJsonObject(raw))
            val devMap = devices.associateBy { it.id }
            val rouMap = existingRoutines.associateBy { it.id }
            val conditions = parsed.conditions.mapNotNull { mapCondition(it, devMap) }
                .ifEmpty { listOf(RoutineCondition.ManuallyRun()) }
            val actions = parsed.actions.mapNotNull { mapAction(it, devMap, rouMap) }
            if (actions.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("$modelLabel could not generate valid actions for that routine. Try naming rooms, devices, or modes."))
            }
            Result.success(
                SmartRoutine(
                    name = parsed.name.trim().ifBlank { "AI Routine" }.take(40),
                    kind = RoutineKind.IF_THEN,
                    enabled = true,
                    conditions = conditions,
                    actions = actions
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to synthesize full routine", e)
            Result.failure(e)
        }
    }

    private val giftQuoteCache = java.util.concurrent.ConcurrentHashMap<String, GiftDurationQuote>()

    suspend fun calculateGiftDurationQuote(
        durationText: String,
        giftType: com.adamixeraiop.android.eclipsehome.data.model.GiftType,
        senderEmail: String,
        isFullPremium: Boolean,
        senderTier: EclipseTier = if (isFullPremium) EclipseTier.PREMIUM_FULL else EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false,
        senderSubscriptionTier: com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier? = null
    ): Result<GiftDurationQuote> = withContext(Dispatchers.IO) {
        val clean = durationText.trim()
        if (clean.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a duration such as \"30 days\", \"3 months\", or \"permanent\"."))
        }
        val cacheKey = "$clean|${giftType.id}|$senderEmail|$isFullPremium|${senderTier.name}|${senderSubscriptionTier?.id.orEmpty()}|$hasFreeGiftingPass"
        giftQuoteCache[cacheKey]?.let { return@withContext Result.success(it) }

        val modelLabel = modelLabelFor(isFullPremium)
        if (giftType == com.adamixeraiop.android.eclipsehome.data.model.GiftType.FREE_GIFTING) {
            val parsed = EclipsePlanLimits.parseDurationTextFallback(
                rawText = clean,
                giftType = giftType,
                senderEmail = senderEmail,
                modelLabel = modelLabel,
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                senderSubscriptionTier = senderSubscriptionTier
            )
            return@withContext if (parsed != null) {
                giftQuoteCache[cacheKey] = parsed
                Result.success(parsed)
            } else {
                Result.failure(IllegalArgumentException("Enter a number of free giftings (1–50) or \"Permanent\"."))
            }
        }
        try {
            val schema = Schema.obj(
                properties = mapOf(
                    "unit" to Schema.string("Exactly one of: DAYS, WEEKS, MONTHS, YEARS, PERMANENT"),
                    "amount" to Schema.integer("Positive integer amount (1 for PERMANENT). Convert phrases like 'half a year' to MONTHS amount=6, 'fortnight' to WEEKS amount=2, 'forever/lifetime' to PERMANENT amount=1.")
                )
            )
            val prompt = """
                You are $modelLabel parsing a user's gift subscription duration into a structured unit and integer amount.
                Valid units: DAYS (1-365), WEEKS (1-52), MONTHS (1-12), YEARS (1-10), PERMANENT (amount=1).
                Input text: "$clean"
            """.trimIndent()
            val raw = generateJson(prompt, schema)
            val parsed = jsonParser.decodeFromString<AiGiftDurationSpec>(extractJsonObject(raw))
            val unit = GiftDurationUnit.fromRaw(parsed.unit)
            val quote = EclipsePlanLimits.calculateCustomGiftQuote(
                giftType = giftType,
                unit = unit,
                rawAmount = parsed.amount,
                senderEmail = senderEmail,
                modelLabel = modelLabel,
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                senderSubscriptionTier = senderSubscriptionTier
            )
            giftQuoteCache[cacheKey] = quote
            Result.success(quote)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            val fallback = EclipsePlanLimits.parseDurationTextFallback(
                rawText = clean,
                giftType = giftType,
                senderEmail = senderEmail,
                modelLabel = "$modelLabel (local)",
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                senderSubscriptionTier = senderSubscriptionTier
            )
            if (fallback != null) {
                giftQuoteCache[cacheKey] = fallback
                Result.success(fallback)
            } else {
                Result.failure(IllegalArgumentException("Could not understand \"$clean\". Try e.g. \"30 days\", \"3 months\", \"1 year\", or \"permanent\"."))
            }
        }
    }

    suspend fun calculateGiftDurationQuote(
        durationText: String,
        tier: EclipseTier,
        senderEmail: String,
        isFullPremium: Boolean,
        senderTier: EclipseTier = if (isFullPremium) EclipseTier.PREMIUM_FULL else EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false
    ): Result<GiftDurationQuote> = calculateGiftDurationQuote(
        durationText = durationText,
        giftType = com.adamixeraiop.android.eclipsehome.data.model.GiftType.fromTier(tier),
        senderEmail = senderEmail,
        isFullPremium = isFullPremium,
        senderTier = senderTier,
        hasFreeGiftingPass = hasFreeGiftingPass
    )
}
