package com.adamixeraiop.android.eclipsehome.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.adamixeraiop.android.eclipsehome.data.local.CachedDeviceEntity
import com.adamixeraiop.android.eclipsehome.data.local.EclipseCacheDatabase
import com.adamixeraiop.android.eclipsehome.data.model.DeviceToolsHelper
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineCondition
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ScheduledTrigger(
    val triggerAtMillis: Long,
    val dailySlotId: String? = null,
    val hour: Int = 0,
    val minute: Int = 0
)

/**
 * Battery-friendly, Play-policy-compliant background scheduler for SmartRoutines.
 * Uses AlarmManager.setAndAllowWhileIdle (no SCHEDULE_EXACT_ALARM permission required)
 * and re-arms enabled routines after reboot or app updates via BOOT_COMPLETED.
 */
object RoutineAlarmScheduler {
    private const val TAG = "RoutineAlarmScheduler"
    const val ACTION_FIRE_ROUTINE = "com.adamixeraiop.android.eclipsehome.action.FIRE_SMART_ROUTINE"
    const val EXTRA_USER_ID = "extra_user_id"
    const val EXTRA_ROUTINE_ID = "extra_routine_id"
    const val EXTRA_DAILY_SLOT_ID = "extra_daily_slot_id"

    private const val PREFS_TRACKED = "eclipse_routine_alarm_registry_v1"
    private const val KEY_IDS_PREFIX = "scheduled_ids_"

    /**
     * Computes the next upcoming clock trigger strictly after [nowMillis].
     * Supports IF_THEN routines with [RoutineCondition.TimeSchedule] (ISO weekdays 1=Mon..7=Sun)
     * and DAILY routines with one or more [com.adamixeraiop.android.eclipsehome.data.model.DailyTimeSlot] entries.
     */
    fun computeNextTrigger(
        routine: SmartRoutine,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ScheduledTrigger? {
        if (!routine.enabled) return null
        val candidates = mutableListOf<ScheduledTrigger>()

        if (routine.kind == RoutineKind.DAILY) {
            routine.dailySlots.forEach { slot ->
                val nextMs = nextOccurrenceForTime(
                    hour = slot.hour.coerceIn(0, 23),
                    minute = slot.minute.coerceIn(0, 59),
                    isoDaysOfWeek = emptyList(),
                    nowMillis = nowMillis,
                    timeZone = timeZone
                ) ?: return@forEach
                candidates += ScheduledTrigger(
                    triggerAtMillis = nextMs,
                    dailySlotId = slot.id,
                    hour = slot.hour.coerceIn(0, 23),
                    minute = slot.minute.coerceIn(0, 59)
                )
            }
        } else {
            routine.conditions.filterIsInstance<RoutineCondition.TimeSchedule>().forEach { cond ->
                val nextMs = nextOccurrenceForTime(
                    hour = cond.hour.coerceIn(0, 23),
                    minute = cond.minute.coerceIn(0, 59),
                    isoDaysOfWeek = cond.daysOfWeek,
                    nowMillis = nowMillis,
                    timeZone = timeZone
                ) ?: return@forEach
                candidates += ScheduledTrigger(
                    triggerAtMillis = nextMs,
                    dailySlotId = null,
                    hour = cond.hour.coerceIn(0, 23),
                    minute = cond.minute.coerceIn(0, 59)
                )
            }
        }

        return candidates.minByOrNull { it.triggerAtMillis }
    }

    private fun nextOccurrenceForTime(
        hour: Int,
        minute: Int,
        isoDaysOfWeek: List<Int>,
        nowMillis: Long,
        timeZone: TimeZone
    ): Long? {
        val validDays = isoDaysOfWeek.filter { it in 1..7 }.toSet()
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        for (offset in 0..7) {
            val candidate = cal.clone() as Calendar
            candidate.add(Calendar.DAY_OF_YEAR, offset)
            if (candidate.timeInMillis <= nowMillis + 1_000L) continue
            val isoDay = calendarDayToIso(candidate.get(Calendar.DAY_OF_WEEK))
            if (validDays.isEmpty() || isoDay in validDays) {
                return candidate.timeInMillis
            }
        }
        return null
    }

    private fun calendarDayToIso(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> 1
        Calendar.TUESDAY -> 2
        Calendar.WEDNESDAY -> 3
        Calendar.THURSDAY -> 4
        Calendar.FRIDAY -> 5
        Calendar.SATURDAY -> 6
        Calendar.SUNDAY -> 7
        else -> 1
    }

    fun formatNextRunSummary(
        routine: SmartRoutine,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault()
    ): String? {
        val next = computeNextTrigger(routine, nowMillis, timeZone) ?: return null
        val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val targetCal = Calendar.getInstance(timeZone).apply { timeInMillis = next.triggerAtMillis }
        val sameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
        val timeFmt = SimpleDateFormat("HH:mm", locale).apply { this.timeZone = timeZone }
        return if (sameDay) {
            "Next: Today ${timeFmt.format(Date(next.triggerAtMillis))}"
        } else {
            val dayFmt = SimpleDateFormat("EEE HH:mm", locale).apply { this.timeZone = timeZone }
            "Next: ${dayFmt.format(Date(next.triggerAtMillis))}"
        }
    }

    private fun requestCodeFor(userId: String, routineId: String): Int =
        ("$userId|$routineId").hashCode() and 0x7FFFFFFF

    private fun buildPendingIntent(
        context: Context,
        userId: String,
        routineId: String,
        dailySlotId: String?
    ): PendingIntent {
        val intent = Intent(context.applicationContext, RoutineScheduleReceiver::class.java).apply {
            action = ACTION_FIRE_ROUTINE
            putExtra(EXTRA_USER_ID, userId)
            putExtra(EXTRA_ROUTINE_ID, routineId)
            if (!dailySlotId.isNullOrBlank()) {
                putExtra(EXTRA_DAILY_SLOT_ID, dailySlotId)
            }
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(
            context.applicationContext,
            requestCodeFor(userId, routineId),
            intent,
            flags
        )
    }

    fun syncAllRoutines(
        context: Context,
        userId: String,
        routines: List<SmartRoutine>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val prefs = appCtx.getSharedPreferences(PREFS_TRACKED, Context.MODE_PRIVATE)
        val prevIds = prefs.getStringSet("$KEY_IDS_PREFIX$userId", emptySet()).orEmpty()
        val nextIds = mutableSetOf<String>()

        routines.forEach { routine ->
            val next = computeNextTrigger(routine, nowMillis)
            if (next != null) {
                nextIds += routine.id
                scheduleAlarm(appCtx, am, userId, routine.id, next)
            } else {
                cancelAlarm(appCtx, am, userId, routine.id)
            }
        }

        // Cancel alarms for routines that were removed
        (prevIds - nextIds).forEach { staleId ->
            cancelAlarm(appCtx, am, userId, staleId)
        }
        prefs.edit().putStringSet("$KEY_IDS_PREFIX$userId", nextIds).apply()
    }

    fun scheduleSingleRoutine(
        context: Context,
        userId: String,
        routine: SmartRoutine,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val next = computeNextTrigger(routine, nowMillis)
        val prefs = appCtx.getSharedPreferences(PREFS_TRACKED, Context.MODE_PRIVATE)
        val currentIds = prefs.getStringSet("$KEY_IDS_PREFIX$userId", emptySet()).orEmpty().toMutableSet()
        if (next != null) {
            scheduleAlarm(appCtx, am, userId, routine.id, next)
            currentIds += routine.id
        } else {
            cancelAlarm(appCtx, am, userId, routine.id)
            currentIds -= routine.id
        }
        prefs.edit().putStringSet("$KEY_IDS_PREFIX$userId", currentIds).apply()
    }

    fun rescheduleAllStoredRoutines(context: Context) {
        val appCtx = context.applicationContext
        val userIds = LocalRoutineStore.listStoredUserIds(appCtx)
        userIds.forEach { uid ->
            val routines = LocalRoutineStore.loadRoutines(appCtx, uid)
            if (routines.isNotEmpty()) {
                syncAllRoutines(appCtx, uid, routines)
            }
        }
    }

    private fun scheduleAlarm(
        context: Context,
        am: AlarmManager,
        userId: String,
        routineId: String,
        trigger: ScheduledTrigger
    ) {
        val pi = buildPendingIntent(context, userId, routineId, trigger.dailySlotId)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMillis, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, trigger.triggerAtMillis, pi)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule routine alarm for $routineId: ${e.message}")
        }
    }

    private fun cancelAlarm(
        context: Context,
        am: AlarmManager,
        userId: String,
        routineId: String
    ) {
        val pi = buildPendingIntent(context, userId, routineId, null)
        runCatching { am.cancel(pi) }
        runCatching { pi.cancel() }
    }
}

/**
 * Executes a scheduled SmartRoutine when its AlarmManager trigger fires in the background,
 * then immediately chains the next upcoming occurrence.
 */
class RoutineScheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != RoutineAlarmScheduler.ACTION_FIRE_ROUTINE) return
        val userId = intent.getStringExtra(RoutineAlarmScheduler.EXTRA_USER_ID).orEmpty()
        val routineId = intent.getStringExtra(RoutineAlarmScheduler.EXTRA_ROUTINE_ID).orEmpty()
        val dailySlotId = intent.getStringExtra(RoutineAlarmScheduler.EXTRA_DAILY_SLOT_ID)
        if (userId.isBlank() || routineId.isBlank()) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                executeScheduledRoutine(appCtx, userId, routineId, dailySlotId)
            } catch (e: Exception) {
                Log.w("RoutineScheduleReceiver", "Scheduled routine failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun executeScheduledRoutine(
        context: Context,
        userId: String,
        routineId: String,
        dailySlotId: String?,
        visitedIds: Set<String> = emptySet()
    ) {
        if (routineId in visitedIds && visitedIds.size > 4) return
        val routines = LocalRoutineStore.loadRoutines(context, userId)
        val routine = routines.firstOrNull { it.id == routineId } ?: return
        if (!routine.enabled) return

        val actionsToRun = if (routine.kind == RoutineKind.DAILY && !dailySlotId.isNullOrBlank()) {
            routine.dailySlots.firstOrNull { it.id == dailySlotId }?.actions.orEmpty()
        } else {
            routine.allExecutableActions
        }

        val cacheDao = EclipseCacheDatabase.getInstance(context).cacheDao()
        val visited = visitedIds + routine.id
        var executedCount = 0

        for (action in actionsToRun) {
            when (action) {
                is RoutineAction.ControlDevice -> {
                    val cached = cacheDao.getDeviceById(action.deviceId, userId)
                        ?: cacheDao.getDeviceById(action.deviceId, "local_guest")
                    if (cached != null) {
                        val devType = DeviceType.fromRaw(cached.deviceType)
                        val tools = DeviceToolsHelper.parseTools(devType, cached.toolsStateJson)
                        val targetVal = action.numericValue ?: cached.numericValue
                        val nextPower = if (action.tvAppId.isNotBlank() || action.tvKey.isNotBlank()) true else action.powerOn
                        val proto = LanProtocol.fromId(tools["lanProtocol"])

                        if (cached.bluetoothAddress.isNotBlank() || devType == DeviceType.SPEAKER) {
                            BluetoothDeviceManager.sendDeviceCommand(
                                context = context,
                                address = cached.bluetoothAddress,
                                deviceType = devType,
                                powerOn = nextPower,
                                numericValue = targetVal,
                                tools = tools,
                                onResult = {}
                            )
                        }
                        if (cached.ipAddress.isNotBlank() && cached.ipPort > 0) {
                            if (proto == LanProtocol.SAMSUNG_TIZEN) {
                                val mac = tools["macAddress"].orEmpty().trim()
                                when {
                                    action.tvAppId.isNotBlank() -> SamsungTizenTvClient.launchApp(
                                        context = context,
                                        ip = cached.ipAddress,
                                        port = cached.ipPort,
                                        appId = action.tvAppId,
                                        appLabel = action.tvAppName.ifBlank { SamsungTvApp.fromAppId(action.tvAppId)?.label ?: "App" },
                                        macAddress = mac,
                                        wakeIfOff = action.wakeIfOff
                                    )
                                    action.tvKey.isNotBlank() -> SamsungTizenTvClient.sendRemoteKey(
                                        context = context,
                                        ip = cached.ipAddress,
                                        port = cached.ipPort,
                                        key = SamsungTvKey.fromRawOrLabel(action.tvKey) ?: SamsungTvKey.HOME,
                                        macAddress = mac,
                                        wakeIfOff = action.wakeIfOff
                                    )
                                    else -> SamsungTizenTvClient.sendPowerCommand(
                                        context = context,
                                        ip = cached.ipAddress,
                                        port = cached.ipPort,
                                        powerOn = action.powerOn,
                                        macAddress = mac
                                    )
                                }
                            } else {
                                LanDeviceClient.sendDeviceCommand(
                                    ip = cached.ipAddress,
                                    port = cached.ipPort,
                                    deviceName = cached.name,
                                    deviceType = devType,
                                    powerOn = nextPower,
                                    numericValue = targetVal,
                                    tools = tools
                                )
                            }
                        }

                        cacheDao.upsertDevice(
                            cached.copy(
                                powerOn = nextPower,
                                numericValue = targetVal,
                                statusText = DeviceToolsHelper.formatStatusSummary(devType, nextPower, targetVal, tools),
                                cachedAtMillis = System.currentTimeMillis()
                            )
                        )
                        executedCount++
                    }
                }

                is RoutineAction.Delay -> {
                    val boundedMs = action.totalMillis.coerceIn(0L, 8_000L)
                    if (boundedMs > 0L) delay(boundedMs)
                    executedCount++
                }

                is RoutineAction.NotifyMembers -> {
                    val recipients = if (action.targetMembers.isEmpty()) "All members" else action.targetMembers.joinToString(", ")
                    val camNote = if (action.attachCameraName.isNotBlank()) " [Camera: ${action.attachCameraName}]" else ""
                    RoutineNotificationAndSpeechHelper.postRoutineNotification(
                        context = context,
                        title = routine.name,
                        message = action.message + camNote,
                        recipientsSummary = recipients
                    )
                    executedCount++
                }

                is RoutineAction.SpeakOnSpeaker -> {
                    RoutineNotificationAndSpeechHelper.speakAnnouncement(context, action.message)
                    executedCount++
                }

                is RoutineAction.ConfirmToRun -> {
                    val prompt = action.promptMessage.ifBlank {
                        "Scheduled routine '${routine.name}' is ready — open EclipseHome to confirm remaining steps."
                    }
                    RoutineNotificationAndSpeechHelper.postRoutineNotification(
                        context = context,
                        title = "${routine.name} • Confirmation",
                        message = prompt
                    )
                    break
                }

                is RoutineAction.ChangeLocationMode -> {
                    val currentState = LocalRoutineStore.loadAutomationState(context, userId)
                    LocalRoutineStore.saveAutomationState(context, userId, currentState.copy(locationMode = action.mode))
                    executedCount++
                }

                is RoutineAction.ChangeSecurityMode -> {
                    val currentState = LocalRoutineStore.loadAutomationState(context, userId)
                    LocalRoutineStore.saveAutomationState(context, userId, currentState.copy(securityMode = action.mode))
                    executedCount++
                }

                is RoutineAction.RunAnotherRoutine -> {
                    if (action.targetRoutineId !in visited) {
                        executeScheduledRoutine(context, userId, action.targetRoutineId, null, visited)
                        executedCount++
                    }
                }
            }
        }

        val now = System.currentTimeMillis()
        val summary = "Ran in background ($executedCount step(s))"
        val updatedRoutine = routine.copy(
            lastRunAtMillis = now,
            lastRunSummary = summary,
            updatedAtMillis = now
        )
        val refreshed = LocalRoutineStore.loadRoutines(context, userId).map {
            if (it.id == routine.id) updatedRoutine else it
        }
        LocalRoutineStore.saveRoutines(context, userId, refreshed)
        if (visitedIds.isEmpty()) {
            // Re-arm the next upcoming trigger for this routine
            RoutineAlarmScheduler.scheduleSingleRoutine(context, userId, updatedRoutine, now)
        }

        // Best-effort notice if signed out or no NotifyMembers step ran
        if (visitedIds.isEmpty() && actionsToRun.none { it is RoutineAction.NotifyMembers || it is RoutineAction.ConfirmToRun }) {
            val signedInTag = if (runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)) "" else " (local)"
            RoutineNotificationAndSpeechHelper.postRoutineNotification(
                context = context,
                title = routine.name,
                message = "Scheduled routine executed$signedInTag — $executedCount step(s)."
            )
        }
    }
}
