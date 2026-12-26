package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdAutomationState
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineActionSpec
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.WeatherConditionType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

data class RoutineExecutionProgress(
    val routineId: String,
    val routineName: String,
    val stepDescription: String,
    val stepIndex: Int,
    val totalSteps: Int
)

data class PendingRoutineConfirmation(
    val routineId: String,
    val routineName: String,
    val promptMessage: String
)

/**
 * Local durable store for rich SmartRoutine definitions & live household automation modes
 * (Location Mode, Security Mode, Weather, Member Presence).
 */
object LocalRoutineStore {
    private const val PREFS_NAME = "eclipse_smart_routines_v2"
    private const val KEY_ROUTINES_PREFIX = "routines_"
    private const val KEY_STATE_PREFIX = "auto_state_"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind_type"
    }

    fun loadRoutines(context: Context?, userId: String): List<SmartRoutine> {
        if (context == null) return emptyList()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_ROUTINES_PREFIX$userId", null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<SmartRoutine>>(raw) }.getOrDefault(emptyList())
    }

    fun saveRoutines(context: Context?, userId: String, routines: List<SmartRoutine>) {
        if (context == null) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encoded = runCatching { json.encodeToString(routines) }.getOrNull() ?: return
        prefs.edit().putString("$KEY_ROUTINES_PREFIX$userId", encoded).apply()
    }

    fun loadAutomationState(context: Context?, userId: String): HouseholdAutomationState {
        if (context == null) return HouseholdAutomationState()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_STATE_PREFIX$userId", null).orEmpty()
        if (raw.isBlank()) return HouseholdAutomationState()
        return runCatching { json.decodeFromString<HouseholdAutomationState>(raw) }
            .getOrDefault(HouseholdAutomationState())
    }

    fun saveAutomationState(context: Context?, userId: String, state: HouseholdAutomationState) {
        if (context == null) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encoded = runCatching { json.encodeToString(state) }.getOrNull() ?: return
        prefs.edit().putString("$KEY_STATE_PREFIX$userId", encoded).apply()
    }

    fun listStoredUserIds(context: Context?): List<String> {
        if (context == null) return emptyList()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.all.keys
            .filter { it.startsWith(KEY_ROUTINES_PREFIX) }
            .map { it.removePrefix(KEY_ROUTINES_PREFIX) }
            .filter { it.isNotBlank() }
    }

    /**
     * Converts any legacy Firestore HomeRoutine (that doesn't yet have a rich local record)
     * into an executable SmartRoutine so existing routines continue to appear and work.
     */
    fun fromLegacyHomeRoutine(legacy: HomeRoutine, devices: List<SmartDevice>): SmartRoutine {
        val deviceMap = devices.associateBy { it.id }
        val actions = legacy.actionSpecs.mapNotNull { raw ->
            val spec = RoutineActionSpec.parse(raw) ?: return@mapNotNull null
            val dev = deviceMap[spec.deviceId]
            RoutineAction.ControlDevice(
                deviceId = spec.deviceId,
                deviceName = dev?.name ?: spec.deviceId,
                powerOn = spec.targetPowerOn,
                numericValue = spec.targetValue.toLong()
            )
        }
        return SmartRoutine(
            id = legacy.id,
            name = legacy.name.ifBlank { "Routine" },
            kind = RoutineKind.IF_THEN,
            enabled = true,
            conditions = listOf(RoutineCondition.ManuallyRun()),
            actions = actions,
            lastRunSummary = legacy.actionsSummary
        )
    }
}

/**
 * Real Android notification poster and Text-to-Speech speaker announcer for routine actions.
 */
object RoutineNotificationAndSpeechHelper {
    private const val TAG = "EclipseRoutineOutput"
    private const val CHANNEL_ID = "eclipse_routines_channel"
    private val notifIdCounter = AtomicInteger(4100)

    @Volatile
    private var ttsInstance: TextToSpeech? = null
    @Volatile
    private var ttsReady = false

    fun postRoutineNotification(
        context: Context,
        title: String,
        message: String,
        recipientsSummary: String = ""
    ): Boolean {
        return try {
            val appCtx = context.applicationContext
            if (!BetaFeaturesStore.getInstance(appCtx).state.value.notifScheduledActions) {
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "EclipseHome Routines",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts and notifications triggered by EclipseHome routines"
                }
                nm?.createNotificationChannel(channel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            val fullBody = if (recipientsSummary.isNotBlank()) "$message\n($recipientsSummary)" else message
            val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(fullBody))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(appCtx).notify(notifIdCounter.incrementAndGet(), notification)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Routine notification failed: ${e.message}")
            false
        }
    }

    fun postAiResponseNotificationIfEnabled(
        context: Context,
        modelName: String,
        replyPreview: String
    ): Boolean {
        return try {
            val appCtx = context.applicationContext
            if (!BetaFeaturesStore.getInstance(appCtx).state.value.notifAiResponses) return false
            val aiChannelId = "eclipse_ai_responses_channel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                val channel = NotificationChannel(
                    aiChannelId,
                    "Eclipse AI Responses",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications when long or complex AI answers complete"
                }
                nm?.createNotificationChannel(channel)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            val cleanPreview = replyPreview.trim().ifBlank { "Your Eclipse AI answer is ready." }.take(140)
            val notification = NotificationCompat.Builder(appCtx, aiChannelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("$modelName finished responding")
                .setContentText(cleanPreview)
                .setStyle(NotificationCompat.BigTextStyle().bigText(cleanPreview))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(appCtx).notify(notifIdCounter.incrementAndGet(), notification)
            true
        } catch (e: Exception) {
            Log.w(TAG, "AI response notification failed: ${e.message}")
            false
        }
    }

    fun speakAnnouncement(context: Context, message: String) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        try {
            val existing = ttsInstance
            if (existing != null && ttsReady) {
                existing.speak(clean, TextToSpeech.QUEUE_ADD, null, "eclipse_rt_${System.currentTimeMillis()}")
                return
            }
            val appCtx = context.applicationContext
            var created: TextToSpeech? = null
            created = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    ttsInstance = created
                    runCatching { created?.language = Locale.getDefault() }
                    runCatching {
                        created?.speak(clean, TextToSpeech.QUEUE_ADD, null, "eclipse_rt_${System.currentTimeMillis()}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Routine TTS speak skipped: ${e.message}")
        }
    }
}

/**
 * Pure trigger-matching helper (easily unit-tested in Robolectric/JVM tests!).
 */
object RoutineTriggerMatcher {

    fun matchesTime(
        routine: SmartRoutine,
        hour: Int,
        minute: Int,
        isoDayOfWeek: Int
    ): List<RoutineAction>? {
        if (!routine.enabled) return null
        return when (routine.kind) {
            RoutineKind.DAILY -> {
                val matchingSlot = routine.dailySlots.firstOrNull { it.hour == hour && it.minute == minute }
                matchingSlot?.actions?.takeIf { it.isNotEmpty() }
            }
            RoutineKind.IF_THEN -> {
                val matches = routine.conditions.any { cond ->
                    cond is RoutineCondition.TimeSchedule &&
                        cond.hour == hour &&
                        cond.minute == minute &&
                        (cond.daysOfWeek.isEmpty() || isoDayOfWeek in cond.daysOfWeek)
                }
                if (matches) routine.actions else null
            }
        }
    }

    fun matchesDeviceChange(
        routine: SmartRoutine,
        deviceId: String,
        newPowerOn: Boolean,
        newNumericValue: Long
    ): Boolean {
        if (!routine.enabled || routine.kind != RoutineKind.IF_THEN) return false
        return routine.conditions.any { cond ->
            cond is RoutineCondition.DeviceStatus &&
                cond.deviceId == deviceId &&
                cond.expectedPowerOn == newPowerOn &&
                (cond.thresholdValue == null || newNumericValue >= cond.thresholdValue)
        }
    }

    fun matchesLocationMode(routine: SmartRoutine, newMode: HouseholdLocationMode): Boolean {
        if (!routine.enabled || routine.kind != RoutineKind.IF_THEN) return false
        return routine.conditions.any { cond ->
            cond is RoutineCondition.LocationModeTrigger && cond.mode == newMode
        }
    }

    fun matchesSecurityMode(routine: SmartRoutine, newMode: HouseholdSecurityMode): Boolean {
        if (!routine.enabled || routine.kind != RoutineKind.IF_THEN) return false
        return routine.conditions.any { cond ->
            cond is RoutineCondition.SecurityModeTrigger && cond.mode == newMode
        }
    }

    fun matchesWeather(routine: SmartRoutine, newWeather: WeatherConditionType): Boolean {
        if (!routine.enabled || routine.kind != RoutineKind.IF_THEN) return false
        return routine.conditions.any { cond ->
            cond is RoutineCondition.WeatherTrigger && cond.condition == newWeather
        }
    }

    fun matchesMemberPresence(routine: SmartRoutine, arrivedHome: Boolean): Boolean {
        if (!routine.enabled || routine.kind != RoutineKind.IF_THEN) return false
        val expected = if (arrivedHome) {
            com.adamixeraiop.android.eclipsehome.data.model.MemberPresenceTrigger.ARRIVE_HOME
        } else {
            com.adamixeraiop.android.eclipsehome.data.model.MemberPresenceTrigger.LEAVE_HOME
        }
        return routine.conditions.any { cond ->
            cond is RoutineCondition.MemberLocation && cond.presence == expected
        }
    }
}
