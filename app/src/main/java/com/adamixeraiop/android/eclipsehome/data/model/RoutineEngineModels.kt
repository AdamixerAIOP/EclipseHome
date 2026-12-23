package com.adamixeraiop.android.eclipsehome.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale
import java.util.UUID

@Serializable
enum class HouseholdLocationMode {
    PRESENT,
    AWAY,
    URGENT;

    companion object {
        fun fromRaw(raw: String?): HouseholdLocationMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRESENT
    }
}

@Serializable
enum class HouseholdSecurityMode {
    ARMED_AWAY,
    ARMED_STAY,
    DISARMED;

    companion object {
        fun fromRaw(raw: String?): HouseholdSecurityMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DISARMED
    }
}

@Serializable
enum class WeatherConditionType {
    CLEAR,
    RAIN,
    CLOUDY,
    STORM,
    HOT,
    COLD;

    companion object {
        fun fromRaw(raw: String?): WeatherConditionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CLEAR
    }
}

@Serializable
enum class MemberPresenceTrigger {
    ARRIVE_HOME,
    LEAVE_HOME
}

@Serializable
enum class RoutineKind {
    IF_THEN,
    DAILY
}

@Serializable
sealed class RoutineCondition {
    abstract val id: String

    @Serializable
    @SerialName("manual")
    data class ManuallyRun(
        override val id: String = newRoutineItemId("cond")
    ) : RoutineCondition()

    @Serializable
    @SerialName("time")
    data class TimeSchedule(
        override val id: String = newRoutineItemId("cond"),
        val hour: Int = 8,
        val minute: Int = 0,
        /** ISO weekday numbers 1 (Mon) .. 7 (Sun). Empty means every day. */
        val daysOfWeek: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7)
    ) : RoutineCondition() {
        fun formattedTime(): String = String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    @Serializable
    @SerialName("device_status")
    data class DeviceStatus(
        override val id: String = newRoutineItemId("cond"),
        val deviceId: String,
        val deviceName: String,
        val expectedPowerOn: Boolean = true,
        val thresholdValue: Long? = null
    ) : RoutineCondition()

    @Serializable
    @SerialName("member_location")
    data class MemberLocation(
        override val id: String = newRoutineItemId("cond"),
        val presence: MemberPresenceTrigger = MemberPresenceTrigger.ARRIVE_HOME
    ) : RoutineCondition()

    @Serializable
    @SerialName("location_mode")
    data class LocationModeTrigger(
        override val id: String = newRoutineItemId("cond"),
        val mode: HouseholdLocationMode = HouseholdLocationMode.AWAY
    ) : RoutineCondition()

    @Serializable
    @SerialName("weather")
    data class WeatherTrigger(
        override val id: String = newRoutineItemId("cond"),
        val condition: WeatherConditionType = WeatherConditionType.RAIN
    ) : RoutineCondition()

    @Serializable
    @SerialName("security_mode")
    data class SecurityModeTrigger(
        override val id: String = newRoutineItemId("cond"),
        val mode: HouseholdSecurityMode = HouseholdSecurityMode.ARMED_AWAY
    ) : RoutineCondition()
}

@Serializable
sealed class RoutineAction {
    abstract val id: String

    @Serializable
    @SerialName("control_device")
    data class ControlDevice(
        override val id: String = newRoutineItemId("act"),
        val deviceId: String,
        val deviceName: String,
        val powerOn: Boolean = true,
        val numericValue: Long? = null,
        val modeOrPreset: String = "",
        val tvKey: String = "",
        val tvAppId: String = "",
        val tvAppName: String = "",
        val wakeIfOff: Boolean = true
    ) : RoutineAction()

    @Serializable
    @SerialName("delay")
    data class Delay(
        override val id: String = newRoutineItemId("act"),
        val hours: Int = 0,
        val minutes: Int = 0,
        val seconds: Int = 5
    ) : RoutineAction() {
        val totalSeconds: Long
            get() = (hours.coerceIn(0, 24) * 3600L) +
                (minutes.coerceIn(0, 59) * 60L) +
                seconds.coerceIn(0, 59)

        val totalMillis: Long
            get() = totalSeconds * 1000L

        fun formattedDuration(): String = String.format(
            Locale.US,
            "%02d:%02d:%02d",
            hours.coerceIn(0, 24),
            minutes.coerceIn(0, 59),
            seconds.coerceIn(0, 59)
        )
    }

    @Serializable
    @SerialName("notify_members")
    data class NotifyMembers(
        override val id: String = newRoutineItemId("act"),
        val message: String,
        /** Empty list means send to all household members. */
        val targetMembers: List<String> = emptyList(),
        val attachCameraDeviceId: String = "",
        val attachCameraName: String = ""
    ) : RoutineAction()

    @Serializable
    @SerialName("speak_speaker")
    data class SpeakOnSpeaker(
        override val id: String = newRoutineItemId("act"),
        val message: String
    ) : RoutineAction()

    @Serializable
    @SerialName("confirm_run")
    data class ConfirmToRun(
        override val id: String = newRoutineItemId("act"),
        val promptMessage: String = ""
    ) : RoutineAction()

    @Serializable
    @SerialName("change_location_mode")
    data class ChangeLocationMode(
        override val id: String = newRoutineItemId("act"),
        val mode: HouseholdLocationMode = HouseholdLocationMode.PRESENT
    ) : RoutineAction()

    @Serializable
    @SerialName("run_routine")
    data class RunAnotherRoutine(
        override val id: String = newRoutineItemId("act"),
        val targetRoutineId: String,
        val targetRoutineName: String
    ) : RoutineAction()

    @Serializable
    @SerialName("change_security_mode")
    data class ChangeSecurityMode(
        override val id: String = newRoutineItemId("act"),
        val mode: HouseholdSecurityMode = HouseholdSecurityMode.ARMED_AWAY
    ) : RoutineAction()
}

@Serializable
data class DailyTimeSlot(
    val id: String = newRoutineItemId("slot"),
    val hour: Int = 8,
    val minute: Int = 0,
    val actions: List<RoutineAction> = emptyList()
) {
    fun formattedTime(): String = String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}

@Serializable
data class SmartRoutine(
    val id: String = newRoutineItemId("sr"),
    val name: String,
    val kind: RoutineKind = RoutineKind.IF_THEN,
    val enabled: Boolean = true,
    val conditions: List<RoutineCondition> = emptyList(),
    val actions: List<RoutineAction> = emptyList(),
    val dailySlots: List<DailyTimeSlot> = emptyList(),
    val lastRunAtMillis: Long = 0L,
    val lastRunSummary: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val isManualTrigger: Boolean
        get() = kind == RoutineKind.IF_THEN &&
            (conditions.isEmpty() || conditions.any { it is RoutineCondition.ManuallyRun })

    val allExecutableActions: List<RoutineAction>
        get() = if (kind == RoutineKind.DAILY) dailySlots.flatMap { it.actions } else actions

    fun extractLegacyDeviceSpecs(): List<RoutineActionSpec> =
        allExecutableActions
            .filterIsInstance<RoutineAction.ControlDevice>()
            .map {
                RoutineActionSpec(
                    deviceId = it.deviceId,
                    targetPowerOn = it.powerOn,
                    targetValue = (it.numericValue ?: if (it.powerOn) 100L else 0L).toInt()
                )
            }
            .take(10)
}

@Serializable
data class HouseholdAutomationState(
    val locationMode: HouseholdLocationMode = HouseholdLocationMode.PRESENT,
    val securityMode: HouseholdSecurityMode = HouseholdSecurityMode.DISARMED,
    val weather: WeatherConditionType = WeatherConditionType.CLEAR,
    val memberAtHome: Boolean = true
)

fun newRoutineItemId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(10)}"
