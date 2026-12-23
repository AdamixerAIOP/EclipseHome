package com.adamixeraiop.android.eclipsehome.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.AutomationRule
import com.adamixeraiop.android.eclipsehome.data.model.EmergencyAlert
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice

@Entity(tableName = "cached_devices")
data class CachedDeviceEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val name: String,
    val room: String,
    val deviceType: String,
    val powerOn: Boolean,
    val numericValue: Long,
    val unit: String,
    val statusText: String,
    val bluetoothAddress: String = "",
    val connectionKind: String = "MANUAL",
    val ipAddress: String = "",
    val ipPort: Int = 80,
    val toolsStateJson: String = "",
    val customFunctionsJson: String = "",
    val cachedAtMillis: Long
) {
    fun toDomain(): SmartDevice = SmartDevice(
        id = id,
        name = name,
        room = room,
        deviceType = deviceType,
        powerOn = powerOn,
        numericValue = numericValue,
        unit = unit,
        statusText = statusText,
        bluetoothAddress = bluetoothAddress,
        connectionKind = connectionKind,
        ipAddress = ipAddress,
        ipPort = ipPort,
        toolsStateJson = toolsStateJson,
        customFunctionsJson = customFunctionsJson
    )
}

@Entity(tableName = "cached_sensors")
data class CachedSensorEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val name: String,
    val room: String,
    val sensorType: String,
    val readingValue: Double,
    val unit: String,
    val alertLevel: String,
    val historyCsv: String,
    val cachedAtMillis: Long
) {
    fun toDomain(): HomeSensor = HomeSensor(
        id = id,
        name = name,
        room = room,
        sensorType = sensorType,
        readingValue = readingValue,
        unit = unit,
        alertLevel = alertLevel,
        historyPoints = historyCsv.split(",")
            .mapNotNull { it.trim().toDoubleOrNull() }
    )
}

@Entity(tableName = "cached_routines")
data class CachedRoutineEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val name: String,
    val subtitle: String,
    val iconKey: String,
    val pinned: Boolean,
    val actionsSummary: String,
    val actionSpecsJoined: String,
    val cachedAtMillis: Long
) {
    fun toDomain(): HomeRoutine = HomeRoutine(
        id = id,
        name = name,
        subtitle = subtitle,
        iconKey = iconKey,
        pinned = pinned,
        actionsSummary = actionsSummary,
        actionSpecs = actionSpecsJoined.split(";;").filter { it.isNotBlank() }
    )
}

@Entity(tableName = "cached_rules")
data class CachedRuleEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val name: String,
    val enabled: Boolean,
    val triggerSensorId: String,
    val triggerSensorName: String,
    val operator: String,
    val threshold: Double,
    val actionDeviceId: String,
    val actionDeviceName: String,
    val targetPowerOn: Boolean,
    val targetValue: Long,
    val cachedAtMillis: Long
) {
    fun toDomain(): AutomationRule = AutomationRule(
        id = id,
        name = name,
        enabled = enabled,
        triggerSensorId = triggerSensorId,
        triggerSensorName = triggerSensorName,
        operator = operator,
        threshold = threshold,
        actionDeviceId = actionDeviceId,
        actionDeviceName = actionDeviceName,
        targetPowerOn = targetPowerOn,
        targetValue = targetValue
    )
}

@Entity(tableName = "cached_admins")
data class CachedAdminEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val displayName: String,
    val email: String,
    val phone: String,
    val roleLabel: String,
    val cachedAtMillis: Long
) {
    fun toDomain(): AdminContact = AdminContact(
        id = id,
        displayName = displayName,
        email = email,
        phone = phone,
        roleLabel = roleLabel
    )
}

@Entity(tableName = "cached_alerts")
data class CachedAlertEntity(
    @PrimaryKey val id: String,
    val householdId: String,
    val userId: String,
    val senderName: String,
    val senderEmail: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val message: String,
    val deliveryChannel: String,
    val status: String,
    val acknowledgedBy: String?,
    val cachedAtMillis: Long
) {
    fun toDomain(): EmergencyAlert = EmergencyAlert(
        id = id,
        senderName = senderName,
        senderEmail = senderEmail,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        message = message,
        deliveryChannel = deliveryChannel,
        status = status,
        acknowledgedBy = acknowledgedBy
    )
}

@Entity(tableName = "cache_meta")
data class CacheMetaEntity(
    @PrimaryKey val userId: String,
    val householdId: String,
    val householdName: String,
    val lastSyncedMillis: Long
)

@Entity(tableName = "cached_ai_threads")
data class CachedAiThreadEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val modelId: String,
    val previewText: String,
    val messagesJson: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_activity_logs")
data class CachedActivityLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val title: String,
    val details: String,
    val createdAtMillis: Long
)
