package com.adamixeraiop.android.eclipsehome.core

import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import kotlin.math.roundToInt

data class DeviceEnergySnapshot(
    val deviceId: String,
    val deviceName: String,
    val room: String,
    val deviceType: DeviceType,
    val powerOn: Boolean,
    val watts: Int,
    val isMeasured: Boolean,
    val dailyRuntimeMinutes: Int,
    val dailyKwh: Double,
    val isIdleAlert: Boolean,
    val alertReason: String? = null
)

data class EnergySuggestion(
    val id: String,
    val title: String,
    val description: String,
    val estimatedSavingsWatts: Int,
    val targetDeviceIds: List<String>
)

data class EnergyDashboardSummary(
    val totalActiveWatts: Int,
    val totalDailyKwh: Double,
    val activeDeviceCount: Int,
    val measuredDeviceCount: Int,
    val estimatedDeviceCount: Int,
    val byPowerDraw: List<DeviceEnergySnapshot>,
    val byDailyRuntime: List<DeviceEnergySnapshot>,
    val idleAlerts: List<DeviceEnergySnapshot>,
    val suggestions: List<EnergySuggestion>
)

sealed interface EcoRouteResult {
    data class HandledLocally(
        val responseText: String,
        val deviceIdsToSet: List<Pair<String, Boolean>>,
        val routeLabel: String
    ) : EcoRouteResult

    data object ForwardToCloud : EcoRouteResult
}

data class HighRiskActionSummary(
    val title: String,
    val detail: String,
    val actionLabel: String
)

object EnergyTelemetryEngine {

    private val highRiskKeywords = listOf(
        "unlock",
        "lock all",
        "device admin",
        "remote lock",
        "lost mode",
        "wipe",
        "factory reset",
        "disarm",
        "open front door",
        "open garage",
        "cut power",
        "turn off all",
        "shutdown all"
    )

    fun isHighRiskCommand(prompt: String): Boolean {
        val lower = prompt.trim().lowercase()
        if (lower.isEmpty()) return false
        return highRiskKeywords.any { lower.contains(it) }
    }

    fun describeHighRiskCommand(prompt: String): HighRiskActionSummary {
        val lower = prompt.trim().lowercase()
        return when {
            lower.contains("unlock") || lower.contains("open front door") || lower.contains("open garage") ->
                HighRiskActionSummary(
                    title = "Confirm Door Unlock",
                    detail = "Eclipse AI is about to run an unlock command: \"${prompt.trim()}\". Confirm only if you intended this.",
                    actionLabel = "Confirm Unlock"
                )
            lower.contains("device admin") || lower.contains("remote lock") || lower.contains("lost mode") ->
                HighRiskActionSummary(
                    title = "Confirm Remote Device Lock",
                    detail = "This action may immediately lock your phone or household device via Device Admin: \"${prompt.trim()}\".",
                    actionLabel = "Confirm Lock"
                )
            lower.contains("disarm") ->
                HighRiskActionSummary(
                    title = "Confirm Security Disarm",
                    detail = "Disarming lowers household security alerts. Run \"${prompt.trim()}\"?",
                    actionLabel = "Confirm Disarm"
                )
            else ->
                HighRiskActionSummary(
                    title = "Confirm High-Risk Action",
                    detail = "Safety confirmation is ON. Proceed with \"${prompt.trim()}\"?",
                    actionLabel = "Execute"
                )
        }
    }

    /**
     * Reads live smart-plug telemetry when present in device tools JSON,
     * otherwise returns a clearly labeled device-type wattage estimate.
     */
    fun readPowerDraw(device: SmartDevice): Pair<Int, Boolean> {
        val tools = device.parsedTools
        val liveRaw = tools["liveWatts"] ?: tools["powerWatts"] ?: tools["watts"]
        val parsedLive = liveRaw?.trim()?.toDoubleOrNull()
        if (parsedLive != null && parsedLive >= 0.0) {
            return (if (device.powerOn) parsedLive.roundToInt() else 0) to true
        }
        val estimate = if (device.powerOn) estimatedActiveWatts(device) else standbyWatts(device.parsedType)
        return estimate to false
    }

    private fun estimatedActiveWatts(device: SmartDevice): Int {
        val level = device.numericValue.coerceIn(0L, 100L).toDouble()
        val lowerName = device.name.lowercase()
        return when {
            lowerName.contains("water heater") || lowerName.contains("boiler") -> 1800
            lowerName.contains("heater") -> 1500
            device.parsedType == DeviceType.AIR_CONDITIONER -> (900 + (level * 6.0)).roundToInt()
            device.parsedType == DeviceType.TV -> 115
            device.parsedType == DeviceType.LIGHT -> (6 + (level * 0.14)).roundToInt()
            device.parsedType == DeviceType.FAN_PURIFIER -> (24 + (level * 0.45)).roundToInt()
            device.parsedType == DeviceType.SPEAKER -> 18
            device.parsedType == DeviceType.CAMERA -> 11
            device.parsedType == DeviceType.THERMOSTAT -> 12
            device.parsedType == DeviceType.SENSOR_HUB -> 6
            device.parsedType == DeviceType.LOCK -> 2
            device.parsedType == DeviceType.PLUG -> 140
            else -> 25
        }
    }

    private fun standbyWatts(type: DeviceType): Int = when (type) {
        DeviceType.TV -> 4
        DeviceType.AIR_CONDITIONER -> 5
        DeviceType.SPEAKER -> 3
        DeviceType.CAMERA -> 4
        DeviceType.SENSOR_HUB -> 3
        else -> 0
    }

    fun buildDashboardSummary(
        devices: List<SmartDevice>,
        runtimeMinutesByDevice: Map<String, Int>
    ): EnergyDashboardSummary {
        val snapshots = devices.map { device ->
            val (watts, measured) = readPowerDraw(device)
            val runtime = runtimeMinutesByDevice[device.id] ?: if (device.powerOn) 60 else 0
            val activeHours = runtime / 60.0
            val kwh = ((watts * activeHours) / 1000.0).coerceAtLeast(0.0)
            val isHighDraw = device.powerOn && watts >= 500
            val isLongIdle = device.powerOn && runtime >= 240 && device.parsedType in setOf(
                DeviceType.LIGHT, DeviceType.TV, DeviceType.FAN_PURIFIER, DeviceType.PLUG, DeviceType.AIR_CONDITIONER
            )
            val reason = when {
                isHighDraw && runtime >= 120 -> "High draw (${watts}W) running ${formatDuration(runtime)}"
                isHighDraw -> "High active load (${watts}W)"
                isLongIdle -> "Running ${formatDuration(runtime)} continuously"
                else -> null
            }
            DeviceEnergySnapshot(
                deviceId = device.id,
                deviceName = device.name,
                room = device.room,
                deviceType = device.parsedType,
                powerOn = device.powerOn,
                watts = watts,
                isMeasured = measured,
                dailyRuntimeMinutes = runtime,
                dailyKwh = kwh,
                isIdleAlert = isHighDraw || isLongIdle,
                alertReason = reason
            )
        }

        val activeSnapshots = snapshots.filter { it.powerOn }
        val byPower = snapshots.sortedWith(compareByDescending<DeviceEnergySnapshot> { it.watts }.thenBy { it.deviceName })
        val byRuntime = snapshots.sortedWith(compareByDescending<DeviceEnergySnapshot> { it.dailyRuntimeMinutes }.thenByDescending { it.watts })
        val alerts = byPower.filter { it.isIdleAlert }

        val suggestions = mutableListOf<EnergySuggestion>()
        if (alerts.isNotEmpty()) {
            val savings = alerts.sumOf { it.watts }
            suggestions += EnergySuggestion(
                id = "eco_shutdown_alerts",
                title = "Shut down ${alerts.size} high-draw or idling ${if (alerts.size == 1) "device" else "devices"}",
                description = "Turns off flagged devices to drop active load immediately.",
                estimatedSavingsWatts = savings,
                targetDeviceIds = alerts.map { it.deviceId }
            )
        }
        val standbyLights = activeSnapshots.filter { it.deviceType == DeviceType.LIGHT && it.dailyRuntimeMinutes >= 180 }
        if (standbyLights.isNotEmpty() && standbyLights.any { it.deviceId !in alerts.map { a -> a.deviceId } }) {
            suggestions += EnergySuggestion(
                id = "eco_lights_off",
                title = "Turn off lights left on > 3h",
                description = standbyLights.joinToString { it.deviceName },
                estimatedSavingsWatts = standbyLights.sumOf { it.watts },
                targetDeviceIds = standbyLights.map { it.deviceId }
            )
        }

        return EnergyDashboardSummary(
            totalActiveWatts = activeSnapshots.sumOf { it.watts },
            totalDailyKwh = snapshots.sumOf { it.dailyKwh },
            activeDeviceCount = activeSnapshots.size,
            measuredDeviceCount = snapshots.count { it.isMeasured },
            estimatedDeviceCount = snapshots.count { !it.isMeasured },
            byPowerDraw = byPower,
            byDailyRuntime = byRuntime,
            idleAlerts = alerts,
            suggestions = suggestions
        )
    }

    /**
     * Lightweight Eco Mode router: handles straightforward single-device or room toggles
     * locally (preferring LAN endpoints when linked) without spending a heavy cloud AI call.
     */
    fun tryRouteEcoLocal(
        prompt: String,
        devices: List<SmartDevice>
    ): EcoRouteResult {
        val lower = prompt.trim().lowercase()
        if (lower.isEmpty() || devices.isEmpty()) return EcoRouteResult.ForwardToCloud

        val isComplexQuery = listOf(
            "schedule", "budget", "peak", "why", "explain", "compare", "plan", "suggest", "audit", "midnight"
        ).any { lower.contains(it) }
        if (isComplexQuery) return EcoRouteResult.ForwardToCloud

        val turnOn = lower.startsWith("turn on") || lower.startsWith("switch on") || lower.startsWith("enable ")
        val turnOff = lower.startsWith("turn off") || lower.startsWith("switch off") || lower.startsWith("shut off") || lower.startsWith("disable ")
        val targetState = when {
            turnOn && !turnOff -> true
            turnOff && !turnOn -> false
            else -> return EcoRouteResult.ForwardToCloud
        }

        val directMatches = devices.filter { dev ->
            dev.name.isNotBlank() && lower.contains(dev.name.lowercase())
        }
        val roomMatches = if (directMatches.isEmpty()) {
            devices.filter { dev ->
                dev.room.isNotBlank() && lower.contains(dev.room.lowercase()) &&
                    (!lower.contains("light") || dev.parsedType == DeviceType.LIGHT)
            }
        } else emptyList()

        val targets = if (directMatches.isNotEmpty()) directMatches else roomMatches
        if (targets.isEmpty() || targets.any { it.parsedType == DeviceType.LOCK && !targetState }) {
            return EcoRouteResult.ForwardToCloud
        }

        val hasLan = targets.any { it.isIpLinked }
        val routeLabel = if (hasLan) "Eco Mode • Local LAN" else "Eco Mode • Direct Local"
        val verb = if (targetState) "on" else "off"
        val names = targets.joinToString { it.name }
        return EcoRouteResult.HandledLocally(
            responseText = "$routeLabel: Turned $verb $names.",
            deviceIdsToSet = targets.map { it.id to targetState },
            routeLabel = routeLabel
        )
    }

    fun parsePeakHourSchedulePrompt(
        prompt: String,
        devices: List<SmartDevice>
    ): EnergyScheduleRule? {
        val lower = prompt.trim().lowercase()
        val isScheduleRequest = lower.contains("schedule") ||
            lower.contains("midnight") ||
            lower.contains("daily budget") ||
            lower.contains("peak hour") ||
            lower.contains("peak-hour")
        if (!isScheduleRequest) return null

        val matchedTargets = devices.filter { dev ->
            val n = dev.name.lowercase()
            (n.isNotBlank() && lower.contains(n)) ||
                (lower.contains("water heater") && n.contains("heater")) ||
                (lower.contains("ac") && dev.parsedType == DeviceType.AIR_CONDITIONER) ||
                (lower.contains("light") && dev.parsedType == DeviceType.LIGHT) ||
                (lower.contains("non-essential") && dev.parsedType in setOf(DeviceType.TV, DeviceType.LIGHT, DeviceType.PLUG, DeviceType.SPEAKER))
        }.map { it.id }

        val budgetMatch = Regex("""(\d+(?:\.\d+)?)\s*kwh""").find(lower)
        val budgetKwh = budgetMatch?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.coerceIn(0.5, 200.0) ?: 8.0

        return when {
            lower.contains("midnight") -> EnergyScheduleRule(
                title = "Cut non-essential power after midnight",
                kind = EnergyScheduleKind.MIDNIGHT_CUT,
                targetDeviceIds = matchedTargets,
                startMinuteOfDay = 0,
                endMinuteOfDay = 360,
                dailyBudgetKwh = budgetKwh,
                enabled = true
            )
            lower.contains("budget") || lower.contains("peak") -> EnergyScheduleRule(
                title = "Peak-hour budget cap (${String.format(java.util.Locale.US, "%.1f", budgetKwh)} kWh/day)",
                kind = EnergyScheduleKind.PEAK_CAP,
                targetDeviceIds = matchedTargets,
                startMinuteOfDay = 17 * 60,
                endMinuteOfDay = 21 * 60,
                dailyBudgetKwh = budgetKwh,
                enabled = true
            )
            else -> EnergyScheduleRule(
                title = "Eco idle shutdown rule",
                kind = EnergyScheduleKind.ECO_IDLE,
                targetDeviceIds = matchedTargets,
                startMinuteOfDay = 22 * 60,
                endMinuteOfDay = 6 * 60,
                dailyBudgetKwh = budgetKwh,
                enabled = true
            )
        }
    }

    fun formatDuration(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatMinuteOfDay(minute: Int): String {
        val wrapped = ((minute % 1440) + 1440) % 1440
        val h24 = wrapped / 60
        val m = wrapped % 60
        return String.format(java.util.Locale.US, "%02d:%02d", h24, m)
    }
}
