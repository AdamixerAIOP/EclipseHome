package com.adamixeraiop.android.eclipsehome.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DeviceType(val label: String) {
    TV("TV"),
    AIR_CONDITIONER("Air Conditioner"),
    LIGHT("Light"),
    THERMOSTAT("Thermostat"),
    LOCK("Smart Lock"),
    PLUG("Smart Plug"),
    CAMERA("Camera"),
    SPEAKER("Speaker"),
    FAN_PURIFIER("Air Purifier"),
    SENSOR_HUB("Sensor Hub");

    companion object {
        fun fromRaw(raw: String?): DeviceType =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

enum class SensorType(val label: String) {
    TEMPERATURE("Temperature"),
    HUMIDITY("Humidity"),
    AIR_QUALITY("Air Quality"),
    MOTION("Motion"),
    DOOR_CONTACT("Door Contact");

    companion object {
        fun fromRaw(raw: String?): SensorType =
            entries.firstOrNull { it.name == raw } ?: TEMPERATURE
    }
}

enum class AlertLevel(val label: String) {
    NORMAL("Normal"),
    ELEVATED("Elevated"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): AlertLevel =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class RuleOperator(val symbol: String, val label: String) {
    GREATER_THAN(">", "Greater than"),
    LESS_THAN("<", "Less than"),
    EQUALS("=", "Equals");

    companion object {
        fun fromRaw(raw: String?): RuleOperator =
            entries.firstOrNull { it.name == raw } ?: GREATER_THAN
    }

    fun matches(reading: Double, threshold: Double): Boolean = when (this) {
        GREATER_THAN -> reading > threshold
        LESS_THAN -> reading < threshold
        EQUALS -> kotlin.math.abs(reading - threshold) < 0.01
    }
}

enum class DeliveryChannel {
    IN_APP,
    SMS;

    companion object {
        fun fromRaw(raw: String?): DeliveryChannel =
            entries.firstOrNull { it.name == raw } ?: IN_APP
    }
}

enum class AlertStatus {
    ACTIVE,
    ACKNOWLEDGED;

    companion object {
        fun fromRaw(raw: String?): AlertStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "Eclipse Residence",
    val memberUids: List<String> = emptyList(),
    val adminEmails: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SmartDevice(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val room: String = "Living Room",
    val deviceType: String = DeviceType.LIGHT.name,
    val powerOn: Boolean = false,
    val numericValue: Long = 0L,
    val unit: String = "%",
    val statusText: String = "",
    val bluetoothAddress: String = "",
    val connectionKind: String = "MANUAL",
    val ipAddress: String = "",
    val ipPort: Int = 80,
    val toolsStateJson: String = "",
    val customFunctionsJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: DeviceType get() = DeviceType.fromRaw(deviceType)
    val parsedTools: Map<String, String> get() = DeviceToolsHelper.parseTools(parsedType, toolsStateJson)
    val parsedCustomFunctions: List<CustomDeviceFunction> get() = DeviceToolsHelper.parseCustomFunctions(customFunctionsJson)
    val isFavorite: Boolean get() = parsedTools["favorite"] != "false"
    val effectiveBluetoothAddress: String
        get() = bluetoothAddress.ifBlank { parsedTools["bleAddress"].orEmpty().trim() }
    val isBluetoothLinked: Boolean get() = effectiveBluetoothAddress.isNotBlank()
    val hasCustomWebhook: Boolean
        get() = parsedTools["customOnUrl"].orEmpty().isNotBlank() || parsedTools["customOffUrl"].orEmpty().isNotBlank()
    val isIpLinked: Boolean get() = ipAddress.isNotBlank() || hasCustomWebhook || parsedTools["lanProtocol"] == "wol"
    val hasLocalEndpoint: Boolean
        get() = isIpLinked || isBluetoothLinked || parsedType == DeviceType.SPEAKER
    val endpointLabel: String
        get() = when {
            ipAddress.isNotBlank() -> "$ipAddress:$ipPort"
            hasCustomWebhook -> "Custom HTTP Webhook"
            parsedTools["lanProtocol"] == "wol" -> "WoL (${parsedTools["macAddress"].orEmpty()})"
            else -> ""
        }
}

object DeviceToolsHelper {
    private val jsonParser = Json { ignoreUnknownKeys = true }

    fun defaultToolsMap(type: DeviceType): Map<String, String> = when (type) {
        DeviceType.TV -> mapOf(
            "muted" to "false",
            "channel" to "12",
            "input" to "HDMI 1",
            "pictureMode" to "Cinema",
            "playback" to "Playing",
            "lastKey" to "OK"
        )
        DeviceType.AIR_CONDITIONER -> mapOf(
            "mode" to "Cool",
            "fanSpeed" to "Auto",
            "swing" to "On",
            "ecoSleep" to "false"
        )
        DeviceType.LIGHT -> mapOf(
            "kelvin" to "3500",
            "colorPreset" to "Orchid Violet",
            "nightTimer" to "Off"
        )
        DeviceType.THERMOSTAT -> mapOf(
            "hvacMode" to "Auto",
            "fanCirculate" to "Auto",
            "ecoHold" to "false"
        )
        DeviceType.LOCK -> mapOf(
            "autoLock" to "true",
            "guestPin" to "Disabled",
            "doorState" to "Closed"
        )
        DeviceType.PLUG -> mapOf(
            "overloadGuard" to "true",
            "autoOff" to "Off"
        )
        DeviceType.CAMERA -> mapOf(
            "nightVision" to "Auto",
            "motionAlerts" to "true",
            "twoWayMic" to "Muted",
            "siren" to "Off"
        )
        DeviceType.SPEAKER -> mapOf(
            "muted" to "false",
            "playback" to "Paused",
            "eqMode" to "Balanced"
        )
        DeviceType.FAN_PURIFIER -> mapOf(
            "mode" to "Auto",
            "ionizer" to "true",
            "filterPct" to "96"
        )
        DeviceType.SENSOR_HUB -> mapOf(
            "intervalSec" to "15",
            "polling" to "Active",
            "batteryPct" to "98"
        )
    }

    fun parseTools(type: DeviceType, rawJson: String): Map<String, String> {
        val defaults = defaultToolsMap(type).toMutableMap()
        if (rawJson.isBlank()) return defaults
        return try {
            val obj = jsonParser.parseToJsonElement(rawJson).jsonObject
            obj.forEach { (k, v) ->
                defaults[k] = v.jsonPrimitive.content
            }
            defaults
        } catch (_: Exception) {
            defaults
        }
    }

    fun encodeTools(tools: Map<String, String>): String {
        val limited = tools.entries.take(16).associate { (k, v) ->
            k.take(32) to JsonPrimitive(v.take(64))
        }
        return JsonObject(limited).toString().take(1450)
    }

    fun parseCustomFunctions(rawJson: String): List<CustomDeviceFunction> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            jsonParser.decodeFromString<List<CustomDeviceFunction>>(rawJson)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeCustomFunctions(functions: List<CustomDeviceFunction>): String {
        if (functions.isEmpty()) return ""
        return kotlinx.serialization.json.Json.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(CustomDeviceFunction.serializer()),
            functions.take(12)
        ).take(3500)
    }

    fun defaultUnit(type: DeviceType): String = when (type) {
        DeviceType.TV, DeviceType.SPEAKER -> "vol"
        DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT -> "°C"
        DeviceType.LIGHT, DeviceType.LOCK, DeviceType.SENSOR_HUB -> "%"
        DeviceType.PLUG -> "W"
        DeviceType.CAMERA -> "p"
        DeviceType.FAN_PURIFIER -> "spd"
    }

    fun defaultNumericValue(type: DeviceType): Long = when (type) {
        DeviceType.TV -> 24L
        DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT -> 22L
        DeviceType.LIGHT -> 80L
        DeviceType.LOCK -> 100L
        DeviceType.PLUG -> 42L
        DeviceType.CAMERA -> 1080L
        DeviceType.SPEAKER -> 45L
        DeviceType.FAN_PURIFIER -> 2L
        DeviceType.SENSOR_HUB -> 98L
    }

    fun formatStatusSummary(
        type: DeviceType,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ): String {
        val raw = when (type) {
            DeviceType.TV -> {
                if (!powerOn) "Standby"
                else {
                    val input = tools["input"] ?: "HDMI 1"
                    val ch = tools["channel"] ?: "12"
                    val muted = tools["muted"] == "true"
                    val vol = if (muted) "Muted" else "Vol $numericValue"
                    "$input • CH $ch • $vol"
                }
            }
            DeviceType.AIR_CONDITIONER -> {
                if (!powerOn) "AC Off"
                else {
                    val mode = tools["mode"] ?: "Cool"
                    val fan = tools["fanSpeed"] ?: "Auto"
                    "$mode • ${numericValue}°C • Fan $fan"
                }
            }
            DeviceType.LIGHT -> {
                if (!powerOn) "Standby"
                else {
                    val preset = tools["colorPreset"] ?: "Orchid"
                    val kelvin = tools["kelvin"] ?: "3500"
                    "$preset • $numericValue% • ${kelvin}K"
                }
            }
            DeviceType.THERMOSTAT -> {
                if (!powerOn) "Climate Off"
                else {
                    val mode = tools["hvacMode"] ?: "Auto"
                    "$mode • Target ${numericValue}°C"
                }
            }
            DeviceType.LOCK -> {
                val auto = if (tools["autoLock"] == "true") "Auto-Lock" else "Manual"
                if (powerOn) "Locked • $auto" else "Unlocked • $auto"
            }
            DeviceType.PLUG -> {
                if (!powerOn) "Standby"
                else {
                    val timer = tools["autoOff"] ?: "Off"
                    val w = numericValue.coerceAtLeast(15L)
                    if (timer == "Off") "Active • ${w}W" else "Active • ${w}W • $timer"
                }
            }
            DeviceType.CAMERA -> {
                if (!powerOn) "Privacy Shutter"
                else {
                    val nv = tools["nightVision"] ?: "Auto"
                    "Armed 1080p • NV $nv"
                }
            }
            DeviceType.SPEAKER -> {
                if (!powerOn) "Standby"
                else {
                    val eq = tools["eqMode"] ?: "Balanced"
                    val muted = tools["muted"] == "true"
                    val vol = if (muted) "Muted" else "Vol $numericValue"
                    "$eq • $vol"
                }
            }
            DeviceType.FAN_PURIFIER -> {
                if (!powerOn) "Standby"
                else {
                    val mode = tools["mode"] ?: "Auto"
                    "$mode • Speed $numericValue"
                }
            }
            DeviceType.SENSOR_HUB -> {
                val interval = tools["intervalSec"] ?: "15"
                if (powerOn) "Streaming • ${interval}s • $numericValue%" else "Paused"
            }
        }
        return raw.take(78)
    }
}

@Keep
@IgnoreExtraProperties
data class HomeSensor(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val room: String = "Living Room",
    val sensorType: String = SensorType.TEMPERATURE.name,
    val readingValue: Double = 0.0,
    val unit: String = "",
    val alertLevel: String = AlertLevel.NORMAL.name,
    val historyPoints: List<Double> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: SensorType get() = SensorType.fromRaw(sensorType)
    val parsedAlertLevel: AlertLevel get() = AlertLevel.fromRaw(alertLevel)
}

data class RoutineActionSpec(
    val deviceId: String,
    val targetPowerOn: Boolean,
    val targetValue: Int
) {
    fun encode(): String = "$deviceId|$targetPowerOn|$targetValue"

    companion object {
        fun parse(raw: String): RoutineActionSpec? {
            val parts = raw.split("|")
            if (parts.size != 3) return null
            val id = parts[0].trim()
            val on = parts[1].toBooleanStrictOrNull() ?: return null
            val value = parts[2].toIntOrNull() ?: return null
            if (id.isBlank()) return null
            return RoutineActionSpec(id, on, value)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class HomeRoutine(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val subtitle: String = "",
    val iconKey: String = "NIGHT",
    val pinned: Boolean = true,
    val actionsSummary: String = "",
    val actionSpecs: List<String> = emptyList(),
    @ServerTimestamp val lastRunAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationRule(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val enabled: Boolean = true,
    val triggerSensorId: String = "",
    val triggerSensorName: String = "",
    val operator: String = RuleOperator.GREATER_THAN.name,
    val threshold: Double = 0.0,
    val actionDeviceId: String = "",
    val actionDeviceName: String = "",
    val targetPowerOn: Boolean = true,
    val targetValue: Long = 0L,
    @ServerTimestamp val lastTriggeredAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedOperator: RuleOperator get() = RuleOperator.fromRaw(operator)
}

enum class AdminPermission(
    val title: String,
    val subtitle: String,
    val shortLabel: String
) {
    DEVICES_CONTROL(
        title = "Smart Devices & Controls",
        subtitle = "Turn devices on/off, adjust levels, and control rooms",
        shortLabel = "Devices"
    ),
    ROUTINES_RULES(
        title = "Routines & Automation Rules",
        subtitle = "Create, run, and toggle smart home routines and rules",
        shortLabel = "Routines"
    ),
    SENSORS_SOS(
        title = "Sensors & Emergency SOS Alerts",
        subtitle = "Monitor sensor readings and acknowledge SOS alerts",
        shortLabel = "Sensors & SOS"
    ),
    LOST_DEVICE_FINDER(
        title = "Lost Device Finder & Lock",
        subtitle = "Locate, ring, lock, or enable Lost Mode on devices",
        shortLabel = "Find & Lock"
    ),
    MANAGE_ADMINS(
        title = "Invite or Remove Other Admins",
        subtitle = "Send invitations to new admins or remove existing ones",
        shortLabel = "Manage Admins"
    ),
    AI_ASSISTANT(
        title = "AI Assistant & Studio Access",
        subtitle = "Use Eclipse AI chat, live mode, and creative studio tools",
        shortLabel = "AI & Studio"
    );

    companion object {
        val STANDARD_SET: Set<AdminPermission> = setOf(
            DEVICES_CONTROL,
            ROUTINES_RULES,
            SENSORS_SOS
        )
        val ALL_SET: Set<AdminPermission> = entries.toSet()

        fun fromRawOrNull(raw: String?): AdminPermission? =
            entries.firstOrNull { it.name == raw?.trim() }

        fun defaultStandardNames(): List<String> = toNameList(STANDARD_SET)

        fun toNameList(permissions: Set<AdminPermission>): List<String> =
            entries.filter { it in permissions }.map { it.name }

        fun toCsv(permissions: Set<AdminPermission>): String =
            toNameList(permissions).joinToString(",")

        fun fromCsv(csv: String): Set<AdminPermission> =
            if (csv.isBlank()) emptySet()
            else csv.split(",").mapNotNull { fromRawOrNull(it) }.toSet()

        fun fromNames(names: List<String>?): Set<AdminPermission> =
            names?.mapNotNull { fromRawOrNull(it) }?.toSet() ?: STANDARD_SET
    }
}

enum class AdminPermissionPreset(
    val label: String,
    val permissions: Set<AdminPermission>
) {
    STANDARD("Standard", AdminPermission.STANDARD_SET),
    READ_ONLY("Read-Only", emptySet()),
    FULL_ADMIN("Full Admin", AdminPermission.ALL_SET);

    companion object {
        fun matching(selected: Set<AdminPermission>): AdminPermissionPreset? =
            entries.firstOrNull { it.permissions == selected }
    }
}

@Keep
@IgnoreExtraProperties
data class AdminContact(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val roleLabel: String = "Co-Admin",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmergencyAlert(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val senderUid: String = "",
    val senderName: String = "",
    val senderEmail: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val message: String = "",
    val deliveryChannel: String = DeliveryChannel.IN_APP.name,
    val status: String = AlertStatus.ACTIVE.name,
    val acknowledgedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedChannel: DeliveryChannel get() = DeliveryChannel.fromRaw(deliveryChannel)
    val parsedStatus: AlertStatus get() = AlertStatus.fromRaw(status)
}

enum class InvitationStatus {
    PENDING,
    ACCEPTED,
    REFUSED;

    companion object {
        fun fromRaw(raw: String?): InvitationStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class InvitationDeliveryMode {
    IN_APP,
    EMAIL_LINK;

    companion object {
        fun fromRaw(raw: String?): InvitationDeliveryMode =
            entries.firstOrNull { it.name == raw } ?: IN_APP
    }
}

@Keep
@IgnoreExtraProperties
data class UserDirectoryEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val emailHash: String = "",
    val displayName: String = "",
    val online: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isRecentlyOnline(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        val seenSeconds = lastSeenAt?.seconds ?: return false
        return (nowMillis / 1000L) - seenSeconds <= 180L
    }
}

@Keep
@IgnoreExtraProperties
data class AdminInvitation(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val householdName: String = "",
    val inviterUid: String = "",
    val inviterEmail: String = "",
    val inviterName: String = "",
    val inviteeUid: String = "",
    val inviteeEmail: String = "",
    val inviteeName: String = "",
    val inviteePhone: String = "",
    val roleLabel: String = "Co-Admin",
    val status: String = InvitationStatus.PENDING.name,
    val deliveryMode: String = InvitationDeliveryMode.IN_APP.name,
    val refusalSeenByInviter: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: InvitationStatus get() = InvitationStatus.fromRaw(status)
    val parsedDeliveryMode: InvitationDeliveryMode get() = InvitationDeliveryMode.fromRaw(deliveryMode)
}

enum class LostDeviceCommand(val label: String) {
    NONE("None"),
    PING("Ping Location"),
    RING("Ring Alarm"),
    STOP_RING("Silence Alarm"),
    LOCK("Lock Screen"),
    LOST_MODE("Lost Mode Lock");

    companion object {
        fun fromRaw(raw: String?): LostDeviceCommand =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class LostDeviceRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val targetUid: String = "",
    val targetEmail: String = "",
    val deviceName: String = "",
    val roleLabel: String = "Host Device",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val batteryPercent: Int = 100,
    val deviceAdminActive: Boolean = false,
    val lostModeActive: Boolean = false,
    val lostModeMessage: String = "",
    val lostModeCallbackPhone: String = "",
    val ringing: Boolean = false,
    val pendingCommand: String = LostDeviceCommand.NONE.name,
    val commandNonce: Long = 0L,
    val lastCommandIssuedBy: String = "",
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCommand: LostDeviceCommand get() = LostDeviceCommand.fromRaw(pendingCommand)
}

