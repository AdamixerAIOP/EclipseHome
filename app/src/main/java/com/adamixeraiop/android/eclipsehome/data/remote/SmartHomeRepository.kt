package com.adamixeraiop.android.eclipsehome.data.remote

import android.content.Context
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.OperationType
import com.adamixeraiop.android.eclipsehome.core.handleFirestoreError
import com.adamixeraiop.android.eclipsehome.data.local.CacheMetaEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedAdminEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedAlertEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedDeviceEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedRoutineEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedRuleEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedSensorEntity
import com.adamixeraiop.android.eclipsehome.data.local.EclipseCacheDatabase
import com.adamixeraiop.android.eclipsehome.data.local.OfflineCacheDao
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.AdminInvitation
import com.adamixeraiop.android.eclipsehome.data.model.AlertLevel
import com.adamixeraiop.android.eclipsehome.data.model.AlertStatus
import com.adamixeraiop.android.eclipsehome.data.model.AutomationRule
import com.adamixeraiop.android.eclipsehome.data.model.DeliveryChannel
import com.adamixeraiop.android.eclipsehome.data.model.DeviceToolsHelper
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EcosystemDeviceTemplate
import com.adamixeraiop.android.eclipsehome.data.model.EmergencyAlert
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.Household
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdAutomationState
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.InvitationDeliveryMode
import com.adamixeraiop.android.eclipsehome.data.model.InvitationStatus
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceRecord
import com.adamixeraiop.android.eclipsehome.data.model.RoutineActionSpec
import com.adamixeraiop.android.eclipsehome.data.model.RuleOperator
import com.adamixeraiop.android.eclipsehome.data.model.SensorType
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.UserDirectoryEntry
import com.adamixeraiop.android.eclipsehome.data.model.WeatherConditionType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

sealed interface InviteAdminOutcome {
    data object AccountNotFound : InviteAdminOutcome
    data object SelfInviteNotAllowed : InviteAdminOutcome
    data object AlreadyAdmin : InviteAdminOutcome
    data class SentInApp(val invitation: AdminInvitation) : InviteAdminOutcome
    data class NeedsEmailDispatch(val invitation: AdminInvitation) : InviteAdminOutcome
}

class SmartHomeRepository(
    private val db: FirebaseFirestore,
    private val cacheDao: OfflineCacheDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        EclipseCacheDatabase.getInstance(context.applicationContext).cacheDao()
    )

    companion object {
        const val GUEST_USER_ID = "guest_local"
        const val GUEST_HOUSEHOLD_ID = "guest_local_home"
    }

    private fun isDeviceOnlyHousehold(householdId: String): Boolean =
        householdId == GUEST_HOUSEHOLD_ID

    fun isCurrentSignedInUser(uid: String): Boolean =
        uid != GUEST_USER_ID && auth.currentUser?.uid == uid

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    suspend fun ensureGuestWorkspaceInitialized(): Result<Household> {
        return try {
            val now = System.currentTimeMillis()
            val guestHousehold = Household(
                id = GUEST_HOUSEHOLD_ID,
                ownerUid = GUEST_USER_ID,
                name = "Eclipse Local Home",
                memberUids = listOf(GUEST_USER_ID),
                adminEmails = emptyList()
            )
            cacheDao.upsertCacheMeta(
                CacheMetaEntity(
                    userId = GUEST_USER_ID,
                    householdId = GUEST_HOUSEHOLD_ID,
                    householdName = guestHousehold.name,
                    lastSyncedMillis = now
                )
            )
            Result.success(guestHousehold)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun ensureHouseholdInitialized(
        uid: String,
        email: String,
        displayName: String
    ): Result<Household> {
        if (uid == GUEST_USER_ID) {
            return ensureGuestWorkspaceInitialized()
        }
        val path = "households"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user mismatch." }

            val existing = db.collection("households")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()

            if (!existing.isEmpty) {
                val parsedList = existing.documents.mapNotNull { doc ->
                    doc.toObject(
                        Household::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                val household = parsedList.firstOrNull { it.ownerUid != uid }
                    ?: parsedList.firstOrNull { it.memberUids.size > 1 }
                    ?: parsedList.firstOrNull()
                    ?: Household(id = existing.documents.first().id, ownerUid = uid)
                cacheDao.upsertCacheMeta(
                    CacheMetaEntity(
                        userId = uid,
                        householdId = household.id,
                        householdName = household.name,
                        lastSyncedMillis = System.currentTimeMillis()
                    )
                )
                return Result.success(household)
            }

            // Check if invited as a co-admin by verified email
            val normalizedEmail = email.trim().lowercase(Locale.US)
            if (normalizedEmail.isNotBlank()) {
                val invited = db.collection("households")
                    .whereArrayContains("adminEmails", normalizedEmail)
                    .limit(1)
                    .get()
                    .await()
                if (!invited.isEmpty) {
                    val doc = invited.documents.first()
                    val currentMembers = (doc.get("memberUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        .orEmpty()
                    val updatedMembers = (currentMembers + uid).distinct().take(50)
                    doc.reference.update(
                        mapOf(
                            "memberUids" to updatedMembers,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    val joined = doc.toObject(
                        Household::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(memberUids = updatedMembers)
                        ?: Household(id = doc.id, memberUids = updatedMembers)
                    cacheDao.upsertCacheMeta(
                        CacheMetaEntity(
                            userId = uid,
                            householdId = joined.id,
                            householdName = joined.name,
                            lastSyncedMillis = System.currentTimeMillis()
                        )
                    )
                    return Result.success(joined)
                }
            }

            // Bootstrap an empty household (No device linked / No admin)
            val safeSuffix = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(24).ifBlank { "primary" }
            val householdId = "home_$safeSuffix"
            val householdRef = db.collection("households").document(householdId)
            val initialEmails = if (normalizedEmail.isNotBlank()) listOf(normalizedEmail) else emptyList()
            val memberUids = listOf(uid)

            householdRef.set(
                mapOf(
                    "ownerUid" to uid,
                    "name" to "Eclipse Residence",
                    "memberUids" to memberUids,
                    "adminEmails" to initialEmails,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val createdHousehold = Household(
                id = householdId,
                ownerUid = uid,
                name = "Eclipse Residence",
                memberUids = memberUids,
                adminEmails = initialEmails
            )
            cacheDao.upsertCacheMeta(
                CacheMetaEntity(
                    userId = uid,
                    householdId = householdId,
                    householdName = createdHousehold.name,
                    lastSyncedMillis = System.currentTimeMillis()
                )
            )
            Result.success(createdHousehold)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeDevices(householdId: String, uid: String): Flow<List<SmartDevice>> {
        if (isDeviceOnlyHousehold(householdId)) return observeCachedDevices(uid)
        return flow {
            val path = "households/$householdId/devices"
            emitAll(
                db.collection("households").document(householdId).collection("devices")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            SmartDevice::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(compareBy({ it.room }, { it.name }))
                    }
                    .onEach { list ->
                        val now = System.currentTimeMillis()
                        cacheDao.replaceDevices(
                            uid,
                            list.map {
                                CachedDeviceEntity(
                                    id = it.id,
                                    householdId = householdId,
                                    userId = uid,
                                    name = it.name,
                                    room = it.room,
                                    deviceType = it.deviceType,
                                    powerOn = it.powerOn,
                                    numericValue = it.numericValue,
                                    unit = it.unit,
                                    statusText = it.statusText,
                                    bluetoothAddress = it.bluetoothAddress,
                                    connectionKind = it.connectionKind,
                                    ipAddress = it.ipAddress,
                                    ipPort = it.ipPort,
                                    toolsStateJson = it.toolsStateJson,
                                    customFunctionsJson = it.customFunctionsJson,
                                    cachedAtMillis = now
                                )
                            }
                        )
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    fun observeSensors(householdId: String, uid: String): Flow<List<HomeSensor>> {
        if (isDeviceOnlyHousehold(householdId)) return observeCachedSensors(uid)
        return flow {
            val path = "households/$householdId/sensors"
            emitAll(
                db.collection("households").document(householdId).collection("sensors")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            HomeSensor::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(compareBy({ it.room }, { it.name }))
                    }
                    .onEach { list ->
                        val now = System.currentTimeMillis()
                        cacheDao.replaceSensors(
                            uid,
                            list.map {
                                CachedSensorEntity(
                                    id = it.id,
                                    householdId = householdId,
                                    userId = uid,
                                    name = it.name,
                                    room = it.room,
                                    sensorType = it.sensorType,
                                    readingValue = it.readingValue,
                                    unit = it.unit,
                                    alertLevel = it.alertLevel,
                                    historyCsv = it.historyPoints.joinToString(","),
                                    cachedAtMillis = now
                                )
                            }
                        )
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    fun observeRoutines(householdId: String, uid: String): Flow<List<HomeRoutine>> {
        if (isDeviceOnlyHousehold(householdId)) return observeCachedRoutines(uid)
        return flow {
            val path = "households/$householdId/routines"
            emitAll(
                db.collection("households").document(householdId).collection("routines")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            HomeRoutine::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(compareByDescending<HomeRoutine> { it.pinned }.thenBy { it.name })
                    }
                    .onEach { list ->
                        val now = System.currentTimeMillis()
                        cacheDao.replaceRoutines(
                            uid,
                            list.map {
                                CachedRoutineEntity(
                                    id = it.id,
                                    householdId = householdId,
                                    userId = uid,
                                    name = it.name,
                                    subtitle = it.subtitle,
                                    iconKey = it.iconKey,
                                    pinned = it.pinned,
                                    actionsSummary = it.actionsSummary,
                                    actionSpecsJoined = it.actionSpecs.joinToString(";;"),
                                    cachedAtMillis = now
                                )
                            }
                        )
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    fun observeRules(householdId: String, uid: String): Flow<List<AutomationRule>> {
        if (isDeviceOnlyHousehold(householdId)) return observeCachedRules(uid)
        return flow {
            val path = "households/$householdId/rules"
            emitAll(
                db.collection("households").document(householdId).collection("rules")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            AutomationRule::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.name }
                    }
                    .onEach { list ->
                        val now = System.currentTimeMillis()
                        cacheDao.replaceRules(
                            uid,
                            list.map {
                                CachedRuleEntity(
                                    id = it.id,
                                    householdId = householdId,
                                    userId = uid,
                                    name = it.name,
                                    enabled = it.enabled,
                                    triggerSensorId = it.triggerSensorId,
                                    triggerSensorName = it.triggerSensorName,
                                    operator = it.operator,
                                    threshold = it.threshold,
                                    actionDeviceId = it.actionDeviceId,
                                    actionDeviceName = it.actionDeviceName,
                                    targetPowerOn = it.targetPowerOn,
                                    targetValue = it.targetValue,
                                    cachedAtMillis = now
                                )
                            }
                        )
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    fun observeAdmins(householdId: String, uid: String): Flow<List<AdminContact>> {
        if (isDeviceOnlyHousehold(householdId)) return observeCachedAdmins(uid)
        return flow {
            val path = "households/$householdId/admins"
            emitAll(
                db.collection("households").document(householdId).collection("admins")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            AdminContact::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.displayName }
                    }
                    .onEach { list ->
                        val now = System.currentTimeMillis()
                        cacheDao.replaceAdmins(
                            uid,
                            list.map {
                                CachedAdminEntity(
                                    id = it.id,
                                    householdId = householdId,
                                    userId = uid,
                                    displayName = it.displayName,
                                    email = it.email,
                                    phone = it.phone,
                                    roleLabel = it.roleLabel,
                                    cachedAtMillis = now
                                )
                            }
                        )
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    fun observeAlerts(householdId: String, uid: String): Flow<List<EmergencyAlert>> {
        if (isDeviceOnlyHousehold(householdId)) return observeCachedAlerts(uid)
        return flow {
            val path = "households/$householdId/alerts"
            emitAll(
                db.collection("households").document(householdId).collection("alerts")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            EmergencyAlert::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
                    .onEach { list ->
                        val now = System.currentTimeMillis()
                        cacheDao.replaceAlerts(
                            uid,
                            list.map {
                                CachedAlertEntity(
                                    id = it.id,
                                    householdId = householdId,
                                    userId = uid,
                                    senderName = it.senderName,
                                    senderEmail = it.senderEmail,
                                    latitude = it.latitude,
                                    longitude = it.longitude,
                                    accuracyMeters = it.accuracyMeters,
                                    message = it.message,
                                    deliveryChannel = it.deliveryChannel,
                                    status = it.status,
                                    acknowledgedBy = it.acknowledgedBy,
                                    cachedAtMillis = now
                                )
                            }
                        )
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    // Room Offline Cache Observers
    fun observeCachedDevices(uid: String): Flow<List<SmartDevice>> =
        cacheDao.observeDevices(uid).map { list -> list.map { it.toDomain() } }

    fun observeCachedSensors(uid: String): Flow<List<HomeSensor>> =
        cacheDao.observeSensors(uid).map { list -> list.map { it.toDomain() } }

    fun observeCachedRoutines(uid: String): Flow<List<HomeRoutine>> =
        cacheDao.observeRoutines(uid).map { list -> list.map { it.toDomain() } }

    fun observeCachedRules(uid: String): Flow<List<AutomationRule>> =
        cacheDao.observeRules(uid).map { list -> list.map { it.toDomain() } }

    fun observeCachedAdmins(uid: String): Flow<List<AdminContact>> =
        cacheDao.observeAdmins(uid).map { list -> list.map { it.toDomain() } }

    fun observeCachedAlerts(uid: String): Flow<List<EmergencyAlert>> =
        cacheDao.observeAlerts(uid).map { list -> list.map { it.toDomain() } }

    fun observeCacheMeta(uid: String): Flow<CacheMetaEntity?> = cacheDao.observeCacheMeta(uid)

    suspend fun getCachedAdminPhonesOnce(uid: String): List<String> =
        cacheDao.getAdminsOnce(uid).map { it.phone }.filter { it.isNotBlank() }

    suspend fun updateDeviceState(
        householdId: String,
        device: SmartDevice,
        powerOn: Boolean,
        numericValue: Long,
        updatedTools: Map<String, String>? = null
    ): Result<Unit> {
        val clamped = numericValue.coerceIn(0L, 1000L)
        val mergedTools = if (updatedTools != null) {
            device.parsedTools.toMutableMap().apply { putAll(updatedTools) }
        } else {
            device.parsedTools
        }
        val toolsJson = DeviceToolsHelper.encodeTools(mergedTools)
        val status = DeviceToolsHelper.formatStatusSummary(device.parsedType, powerOn, clamped, mergedTools)

        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                require(device.id.isNotBlank()) { "Device ID cannot be blank" }
                cacheDao.upsertDevice(
                    CachedDeviceEntity(
                        id = device.id,
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = device.name,
                        room = device.room,
                        deviceType = device.deviceType,
                        powerOn = powerOn,
                        numericValue = clamped,
                        unit = device.unit,
                        statusText = status,
                        bluetoothAddress = device.bluetoothAddress,
                        connectionKind = device.connectionKind,
                        ipAddress = device.ipAddress,
                        ipPort = device.ipPort,
                        toolsStateJson = toolsJson,
                        customFunctionsJson = device.customFunctionsJson,
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/devices/${device.id}"
        return try {
            requireUserId()
            require(device.id.isNotBlank()) { "Device ID cannot be blank" }
            db.collection("households").document(householdId)
                .collection("devices").document(device.id)
                .update(
                    mapOf(
                        "powerOn" to powerOn,
                        "numericValue" to clamped,
                        "statusText" to status,
                        "toolsStateJson" to toolsJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDeviceLocalConnection(
        householdId: String,
        device: SmartDevice,
        ipAddress: String,
        ipPort: Int,
        lanProtocolId: String,
        customOnUrl: String,
        customOffUrl: String,
        macAddress: String,
        bluetoothAddress: String
    ): Result<Unit> {
        val cleanIp = ipAddress.trim().take(45)
        val cleanPort = ipPort.coerceIn(0, 65535)
        val cleanBle = bluetoothAddress.trim().take(64)
        val nextTools = device.parsedTools.toMutableMap().apply {
            this["lanProtocol"] = lanProtocolId.trim().ifBlank { "auto" }
            if (customOnUrl.isNotBlank()) this["customOnUrl"] = customOnUrl.trim().take(240) else remove("customOnUrl")
            if (customOffUrl.isNotBlank()) this["customOffUrl"] = customOffUrl.trim().take(240) else remove("customOffUrl")
            if (macAddress.isNotBlank()) this["macAddress"] = macAddress.trim().take(32) else remove("macAddress")
            if (cleanBle.isNotBlank()) this["bleAddress"] = cleanBle else remove("bleAddress")
        }
        val toolsJson = DeviceToolsHelper.encodeTools(nextTools)

        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                require(device.id.isNotBlank()) { "Device ID cannot be blank" }
                cacheDao.upsertDevice(
                    CachedDeviceEntity(
                        id = device.id,
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = device.name,
                        room = device.room,
                        deviceType = device.deviceType,
                        powerOn = device.powerOn,
                        numericValue = device.numericValue,
                        unit = device.unit,
                        statusText = device.statusText,
                        bluetoothAddress = cleanBle.ifBlank { device.bluetoothAddress },
                        connectionKind = if (cleanBle.isNotBlank()) "BLUETOOTH" else device.connectionKind,
                        ipAddress = cleanIp,
                        ipPort = cleanPort,
                        toolsStateJson = toolsJson,
                        customFunctionsJson = device.customFunctionsJson,
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/devices/${device.id}"
        return try {
            requireUserId()
            require(device.id.isNotBlank()) { "Device ID cannot be blank" }
            db.collection("households").document(householdId)
                .collection("devices").document(device.id)
                .update(
                    mapOf(
                        "ipAddress" to cleanIp,
                        "ipPort" to cleanPort,
                        "toolsStateJson" to toolsJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDeviceCustomFunctions(
        householdId: String,
        device: SmartDevice,
        functions: List<com.adamixeraiop.android.eclipsehome.data.model.CustomDeviceFunction>
    ): Result<Unit> {
        val encoded = DeviceToolsHelper.encodeCustomFunctions(functions)
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                cacheDao.upsertDevice(
                    CachedDeviceEntity(
                        id = device.id,
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = device.name,
                        room = device.room,
                        deviceType = device.deviceType,
                        powerOn = device.powerOn,
                        numericValue = device.numericValue,
                        unit = device.unit,
                        statusText = device.statusText,
                        bluetoothAddress = device.bluetoothAddress,
                        connectionKind = device.connectionKind,
                        ipAddress = device.ipAddress,
                        ipPort = device.ipPort,
                        toolsStateJson = device.toolsStateJson,
                        customFunctionsJson = encoded,
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/devices/${device.id}"
        return try {
            requireUserId()
            require(device.id.isNotBlank()) { "Device ID cannot be blank" }
            db.collection("households").document(householdId)
                .collection("devices").document(device.id)
                .update(
                    mapOf(
                        "customFunctionsJson" to encoded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addDevice(
        householdId: String,
        memberUids: List<String>,
        name: String,
        room: String,
        type: DeviceType
    ): Result<Unit> {
        return linkSmartDevice(
            householdId = householdId,
            memberUids = memberUids,
            name = name,
            room = room,
            type = type,
            bluetoothAddress = "",
            connectionKind = "MANUAL",
            ipAddress = "",
            ipPort = 80,
            ensureSensorEntry = false
        )
    }

    suspend fun linkSmartDevice(
        householdId: String,
        memberUids: List<String>,
        name: String,
        room: String,
        type: DeviceType,
        bluetoothAddress: String,
        connectionKind: String,
        ipAddress: String = "",
        ipPort: Int = 80,
        ensureSensorEntry: Boolean = false
    ): Result<Unit> {
        val cleanName = name.trim().take(60)
        val cleanRoom = room.trim().ifBlank { "Living Room" }.take(40)
        val cleanAddress = bluetoothAddress.trim().take(64)
        val cleanKind = if (connectionKind == "BLUETOOTH") "BLUETOOTH" else "MANUAL"
        val cleanIp = ipAddress.trim().take(45)
        val cleanPort = if (cleanIp.isNotBlank()) ipPort.coerceIn(1, 65535) else 80
        val defaultVal = DeviceToolsHelper.defaultNumericValue(type)
        val unit = DeviceToolsHelper.defaultUnit(type)
        val toolsMap = DeviceToolsHelper.defaultToolsMap(type)
        val toolsJson = DeviceToolsHelper.encodeTools(toolsMap)
        val status = DeviceToolsHelper.formatStatusSummary(type, true, defaultVal, toolsMap)

        val telemetrySpecs = buildTelemetrySpecsForDevice(cleanName, cleanRoom, type, ensureSensorEntry)

        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                require(cleanName.isNotEmpty()) { "Device name is required" }
                val now = System.currentTimeMillis()
                cacheDao.upsertDevice(
                    CachedDeviceEntity(
                        id = "dev_${UUID.randomUUID().toString().take(12)}",
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = cleanName,
                        room = cleanRoom,
                        deviceType = type.name,
                        powerOn = true,
                        numericValue = defaultVal,
                        unit = unit,
                        statusText = status,
                        bluetoothAddress = cleanAddress,
                        connectionKind = cleanKind,
                        ipAddress = cleanIp,
                        ipPort = cleanPort,
                        toolsStateJson = toolsJson,
                        cachedAtMillis = now
                    )
                )
                telemetrySpecs.forEach { spec ->
                    cacheDao.upsertSensor(
                        CachedSensorEntity(
                            id = "sen_${UUID.randomUUID().toString().take(12)}",
                            householdId = GUEST_HOUSEHOLD_ID,
                            userId = GUEST_USER_ID,
                            name = spec.name,
                            room = cleanRoom,
                            sensorType = spec.sensorType.name,
                            readingValue = spec.reading,
                            unit = spec.unit,
                            alertLevel = AlertLevel.NORMAL.name,
                            historyCsv = spec.history.joinToString(","),
                            cachedAtMillis = now
                        )
                    )
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/devices"
        return try {
            val uid = requireUserId()
            require(cleanName.isNotEmpty()) { "Device name is required" }
            val members = (memberUids + uid).distinct().take(50)
            val hRef = db.collection("households").document(householdId)
            val batch = db.batch()
            val devRef = hRef.collection("devices").document()

            batch.set(
                devRef,
                mapOf(
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to cleanName,
                    "room" to cleanRoom,
                    "deviceType" to type.name,
                    "powerOn" to true,
                    "numericValue" to defaultVal,
                    "unit" to unit,
                    "statusText" to status,
                    "bluetoothAddress" to cleanAddress,
                    "connectionKind" to cleanKind,
                    "ipAddress" to cleanIp,
                    "ipPort" to cleanPort,
                    "toolsStateJson" to toolsJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            telemetrySpecs.forEach { spec ->
                val senRef = hRef.collection("sensors").document()
                batch.set(
                    senRef,
                    mapOf(
                        "ownerUid" to uid,
                        "memberUids" to members,
                        "name" to spec.name.take(60),
                        "room" to cleanRoom,
                        "sensorType" to spec.sensorType.name,
                        "readingValue" to spec.reading,
                        "unit" to spec.unit,
                        "alertLevel" to AlertLevel.NORMAL.name,
                        "historyPoints" to spec.history,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeDevice(householdId: String, deviceId: String): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                cacheDao.deleteDeviceById(deviceId, GUEST_USER_ID)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val path = "households/$householdId/devices/$deviceId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("devices").document(deviceId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private data class TelemetrySpec(
        val name: String,
        val sensorType: SensorType,
        val reading: Double,
        val unit: String,
        val history: List<Double>
    )

    private fun buildTelemetrySpecsForDevice(
        deviceName: String,
        room: String,
        type: DeviceType,
        ensureSensorEntry: Boolean
    ): List<TelemetrySpec> {
        val shortName = deviceName.take(36)
        return when (type) {
            DeviceType.AIR_CONDITIONER, DeviceType.THERMOSTAT -> listOf(
                TelemetrySpec("$shortName Temp", SensorType.TEMPERATURE, 22.4, "°C", listOf(22.8, 22.6, 22.5, 22.4)),
                TelemetrySpec("$shortName Humidity", SensorType.HUMIDITY, 47.0, "%", listOf(49.0, 48.0, 47.5, 47.0))
            )
            DeviceType.FAN_PURIFIER -> listOf(
                TelemetrySpec("$shortName Air Quality", SensorType.AIR_QUALITY, 34.0, "AQI", listOf(42.0, 38.0, 35.0, 34.0))
            )
            DeviceType.CAMERA -> listOf(
                TelemetrySpec("$shortName Motion", SensorType.MOTION, 0.0, "event", listOf(0.0, 1.0, 0.0, 0.0))
            )
            DeviceType.LOCK -> listOf(
                TelemetrySpec("$shortName Door Contact", SensorType.DOOR_CONTACT, 0.0, "event", listOf(0.0, 0.0, 1.0, 0.0))
            )
            DeviceType.SENSOR_HUB -> listOf(
                TelemetrySpec("$shortName Temp", SensorType.TEMPERATURE, 22.0, "°C", listOf(21.6, 21.8, 22.0)),
                TelemetrySpec("$shortName Humidity", SensorType.HUMIDITY, 48.0, "%", listOf(47.0, 48.0, 48.0)),
                TelemetrySpec("$shortName AQI", SensorType.AIR_QUALITY, 36.0, "AQI", listOf(40.0, 37.0, 36.0))
            )
            else -> if (ensureSensorEntry) {
                listOf(
                    TelemetrySpec("$room Ambient ($shortName)", SensorType.TEMPERATURE, 22.2, "°C", listOf(22.0, 22.1, 22.2))
                )
            } else {
                emptyList()
            }
        }
    }

    suspend fun createRoutine(
        householdId: String,
        memberUids: List<String>,
        name: String,
        subtitle: String,
        actionsSummary: String,
        actionSpecs: List<RoutineActionSpec>
    ): Result<Unit> {
        val cleanName = name.trim().take(60)
        val cleanSubtitle = subtitle.trim().ifBlank { "Custom device scene" }.take(100)
        val cleanSummary = actionsSummary.trim().take(120)
        val encodedSpecs = actionSpecs.take(10).map { it.encode().take(120) }

        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                require(cleanName.isNotEmpty()) { "Routine name is required" }
                require(encodedSpecs.isNotEmpty()) { "Select at least one device action" }
                cacheDao.upsertRoutine(
                    CachedRoutineEntity(
                        id = "rt_${UUID.randomUUID().toString().take(12)}",
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = cleanName,
                        subtitle = cleanSubtitle,
                        iconKey = "SCENE",
                        pinned = true,
                        actionsSummary = cleanSummary,
                        actionSpecsJoined = encodedSpecs.joinToString(";;"),
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/routines"
        return try {
            val uid = requireUserId()
            require(cleanName.isNotEmpty()) { "Routine name is required" }
            require(encodedSpecs.isNotEmpty()) { "Select at least one device action" }
            val members = (memberUids + uid).distinct().take(50)
            db.collection("households").document(householdId)
                .collection("routines").document()
                .set(
                    mapOf(
                        "ownerUid" to uid,
                        "memberUids" to members,
                        "name" to cleanName,
                        "subtitle" to cleanSubtitle,
                        "iconKey" to "SCENE",
                        "pinned" to true,
                        "actionsSummary" to cleanSummary,
                        "actionSpecs" to encodedSpecs,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun runRoutine(
        householdId: String,
        routine: HomeRoutine,
        devices: List<SmartDevice>
    ): Result<Int> {
        val deviceMap = devices.associateBy { it.id }

        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                var updatedCount = 0
                val now = System.currentTimeMillis()
                for (raw in routine.actionSpecs) {
                    val spec = RoutineActionSpec.parse(raw) ?: continue
                    val dev = deviceMap[spec.deviceId] ?: continue
                    val clamped = spec.targetValue.toLong().coerceIn(0L, 1000L)
                    val tools = dev.parsedTools
                    cacheDao.upsertDevice(
                        CachedDeviceEntity(
                            id = dev.id,
                            householdId = GUEST_HOUSEHOLD_ID,
                            userId = GUEST_USER_ID,
                            name = dev.name,
                            room = dev.room,
                            deviceType = dev.deviceType,
                            powerOn = spec.targetPowerOn,
                            numericValue = clamped,
                            unit = dev.unit,
                            statusText = DeviceToolsHelper.formatStatusSummary(dev.parsedType, spec.targetPowerOn, clamped, tools),
                            bluetoothAddress = dev.bluetoothAddress,
                            connectionKind = dev.connectionKind,
                            ipAddress = dev.ipAddress,
                            ipPort = dev.ipPort,
                            toolsStateJson = dev.toolsStateJson,
                            customFunctionsJson = dev.customFunctionsJson,
                            cachedAtMillis = now
                        )
                    )
                    updatedCount++
                }
                Result.success(updatedCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/routines/${routine.id}"
        return try {
            requireUserId()
            require(routine.id.isNotBlank()) { "Routine ID cannot be blank" }
            val hRef = db.collection("households").document(householdId)
            val batch = db.batch()
            var updatedCount = 0

            for (raw in routine.actionSpecs) {
                val spec = RoutineActionSpec.parse(raw) ?: continue
                val dev = deviceMap[spec.deviceId] ?: continue
                val clamped = spec.targetValue.toLong().coerceIn(0L, 1000L)
                val tools = dev.parsedTools
                batch.update(
                    hRef.collection("devices").document(dev.id),
                    mapOf(
                        "powerOn" to spec.targetPowerOn,
                        "numericValue" to clamped,
                        "statusText" to DeviceToolsHelper.formatStatusSummary(dev.parsedType, spec.targetPowerOn, clamped, tools),
                        "toolsStateJson" to DeviceToolsHelper.encodeTools(tools),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedCount++
            }

            batch.update(
                hRef.collection("routines").document(routine.id),
                mapOf(
                    "lastRunAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRoutine(householdId: String, routineId: String): Result<Unit> {
        if (routineId.isBlank()) return Result.success(Unit)
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                cacheDao.deleteRoutineById(routineId, GUEST_USER_ID)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val path = "households/$householdId/routines/$routineId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("routines").document(routineId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private val smartRoutineJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind_type"
    }

    fun observeSmartRoutines(householdId: String, uid: String): Flow<List<SmartRoutine>> {
        if (isDeviceOnlyHousehold(householdId) || uid.isBlank()) return flow { emit(emptyList()) }
        val path = "households/$householdId/smartRoutines"
        return db.collection("households").document(householdId).collection("smartRoutines")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val rawJson = doc.getString("routineJson").orEmpty()
                    val decoded = runCatching {
                        smartRoutineJson.decodeFromString<SmartRoutine>(rawJson)
                    }.getOrNull() ?: return@mapNotNull null
                    decoded.copy(
                        id = decoded.id.ifBlank { doc.id },
                        enabled = doc.getBoolean("enabled") ?: decoded.enabled,
                        lastRunAtMillis = (doc.get("lastRunAtMillis") as? Number)?.toLong() ?: decoded.lastRunAtMillis,
                        lastRunSummary = doc.getString("lastRunSummary") ?: decoded.lastRunSummary
                    )
                }.sortedByDescending { it.updatedAtMillis }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun upsertSmartRoutine(
        householdId: String,
        memberUids: List<String>,
        routine: SmartRoutine
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) return Result.success(Unit)
        val path = "households/$householdId/smartRoutines/${routine.id}"
        return try {
            val uid = requireUserId()
            val cleanId = routine.id.trim().take(128)
            require(cleanId.isNotBlank()) { "Routine ID cannot be blank" }
            val encoded = smartRoutineJson.encodeToString(routine)
            require(encoded.length <= 16_000) { "Routine definition exceeds cloud sync size limit" }
            val docRef = db.collection("households").document(householdId)
                .collection("smartRoutines").document(cleanId)
            val snap = docRef.get().await()
            val members = (memberUids + uid).distinct().take(50)
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "name" to routine.name.trim().ifBlank { "Routine" }.take(80),
                        "kind" to routine.kind.name,
                        "enabled" to routine.enabled,
                        "routineJson" to encoded,
                        "lastRunAtMillis" to routine.lastRunAtMillis.coerceIn(0L, 4_102_444_800_000L),
                        "lastRunSummary" to routine.lastRunSummary.take(240),
                        "memberUids" to members,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "memberUids" to members,
                        "name" to routine.name.trim().ifBlank { "Routine" }.take(80),
                        "kind" to routine.kind.name,
                        "enabled" to routine.enabled,
                        "routineJson" to encoded,
                        "lastRunAtMillis" to routine.lastRunAtMillis.coerceIn(0L, 4_102_444_800_000L),
                        "lastRunSummary" to routine.lastRunSummary.take(240),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSmartRoutine(householdId: String, routineId: String): Result<Unit> {
        if (routineId.isBlank() || isDeviceOnlyHousehold(householdId)) return Result.success(Unit)
        val path = "households/$householdId/smartRoutines/$routineId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("smartRoutines").document(routineId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAutomationState(householdId: String, uid: String): Flow<HouseholdAutomationState?> {
        if (isDeviceOnlyHousehold(householdId) || uid.isBlank()) return flow { emit(null) }
        val path = "households/$householdId/automationState/current"
        return db.collection("households").document(householdId).collection("automationState")
            .document("current")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) return@map null
                val loc = HouseholdLocationMode.entries.firstOrNull {
                    it.name == snap.getString("locationMode")
                } ?: HouseholdLocationMode.PRESENT
                val sec = HouseholdSecurityMode.entries.firstOrNull {
                    it.name == snap.getString("securityMode")
                } ?: HouseholdSecurityMode.DISARMED
                val weather = WeatherConditionType.entries.firstOrNull {
                    it.name == snap.getString("weather")
                } ?: WeatherConditionType.CLEAR
                val atHome = snap.getBoolean("memberAtHome") ?: true
                HouseholdAutomationState(
                    locationMode = loc,
                    securityMode = sec,
                    weather = weather,
                    memberAtHome = atHome
                )
            }
            .catch { e ->
                if (e is CancellationException) throw e
                handleFirestoreError(e, OperationType.GET, path)
                emit(null)
            }
    }

    suspend fun upsertAutomationState(
        householdId: String,
        memberUids: List<String>,
        state: HouseholdAutomationState
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) return Result.success(Unit)
        val path = "households/$householdId/automationState/current"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("households").document(householdId)
                .collection("automationState").document("current")
            val snap = docRef.get().await()
            val members = (memberUids + uid).distinct().take(50)
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "locationMode" to state.locationMode.name,
                        "securityMode" to state.securityMode.name,
                        "weather" to state.weather.name,
                        "memberAtHome" to state.memberAtHome,
                        "memberUids" to members,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "memberUids" to members,
                        "locationMode" to state.locationMode.name,
                        "securityMode" to state.securityMode.name,
                        "weather" to state.weather.name,
                        "memberAtHome" to state.memberAtHome,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSensorReading(
        householdId: String,
        sensor: HomeSensor,
        newReading: Double,
        rules: List<AutomationRule>,
        devices: List<SmartDevice>
    ): Result<List<String>> {
        val clamped = newReading.coerceIn(-100.0, 10000.0)
        val alertLevel = computeAlertLevel(sensor.parsedType, clamped)
        val updatedHistory = (sensor.historyPoints + clamped).takeLast(12)
        val deviceMap = devices.associateBy { it.id }

        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                val now = System.currentTimeMillis()
                cacheDao.upsertSensor(
                    CachedSensorEntity(
                        id = sensor.id,
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = sensor.name,
                        room = sensor.room,
                        sensorType = sensor.sensorType,
                        readingValue = clamped,
                        unit = sensor.unit,
                        alertLevel = alertLevel.name,
                        historyCsv = updatedHistory.joinToString(","),
                        cachedAtMillis = now
                    )
                )
                val triggeredRuleNames = mutableListOf<String>()
                for (rule in rules) {
                    if (!rule.enabled || rule.triggerSensorId != sensor.id) continue
                    if (rule.parsedOperator.matches(clamped, rule.threshold)) {
                        val targetDevice = deviceMap[rule.actionDeviceId]
                        if (targetDevice != null) {
                            val valLong = rule.targetValue.coerceIn(0L, 1000L)
                            val tools = targetDevice.parsedTools
                            cacheDao.upsertDevice(
                                CachedDeviceEntity(
                                    id = targetDevice.id,
                                    householdId = GUEST_HOUSEHOLD_ID,
                                    userId = GUEST_USER_ID,
                                    name = targetDevice.name,
                                    room = targetDevice.room,
                                    deviceType = targetDevice.deviceType,
                                    powerOn = rule.targetPowerOn,
                                    numericValue = valLong,
                                    unit = targetDevice.unit,
                                    statusText = DeviceToolsHelper.formatStatusSummary(targetDevice.parsedType, rule.targetPowerOn, valLong, tools),
                                    bluetoothAddress = targetDevice.bluetoothAddress,
                                    connectionKind = targetDevice.connectionKind,
                                    ipAddress = targetDevice.ipAddress,
                                    ipPort = targetDevice.ipPort,
                                    toolsStateJson = targetDevice.toolsStateJson,
                                    customFunctionsJson = targetDevice.customFunctionsJson,
                                    cachedAtMillis = now
                                )
                            )
                        }
                        triggeredRuleNames += rule.name
                    }
                }
                Result.success(triggeredRuleNames)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/sensors/${sensor.id}"
        return try {
            requireUserId()
            val hRef = db.collection("households").document(householdId)
            val batch = db.batch()
            batch.update(
                hRef.collection("sensors").document(sensor.id),
                mapOf(
                    "readingValue" to clamped,
                    "alertLevel" to alertLevel.name,
                    "historyPoints" to updatedHistory,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val triggeredRuleNames = mutableListOf<String>()
            for (rule in rules) {
                if (!rule.enabled || rule.triggerSensorId != sensor.id) continue
                if (rule.parsedOperator.matches(clamped, rule.threshold)) {
                    val targetDevice = deviceMap[rule.actionDeviceId]
                    if (targetDevice != null) {
                        val valLong = rule.targetValue.coerceIn(0L, 1000L)
                        val tools = targetDevice.parsedTools
                        batch.update(
                            hRef.collection("devices").document(targetDevice.id),
                            mapOf(
                                "powerOn" to rule.targetPowerOn,
                                "numericValue" to valLong,
                                "statusText" to DeviceToolsHelper.formatStatusSummary(targetDevice.parsedType, rule.targetPowerOn, valLong, tools),
                                "toolsStateJson" to DeviceToolsHelper.encodeTools(tools),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.update(
                        hRef.collection("rules").document(rule.id),
                        mapOf(
                            "lastTriggeredAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    triggeredRuleNames += rule.name
                }
            }

            batch.commit().await()
            Result.success(triggeredRuleNames)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRuleEnabled(
        householdId: String,
        ruleId: String,
        enabled: Boolean
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                val existing = cacheDao.getRuleById(ruleId, GUEST_USER_ID)
                    ?: return Result.failure(IllegalArgumentException("Rule not found"))
                cacheDao.upsertRule(
                    existing.copy(
                        enabled = enabled,
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/rules/$ruleId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("rules").document(ruleId)
                .update(
                    mapOf(
                        "enabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAutomationRule(
        householdId: String,
        memberUids: List<String>,
        name: String,
        sensor: HomeSensor,
        operator: RuleOperator,
        threshold: Double,
        device: SmartDevice,
        targetPowerOn: Boolean,
        targetValue: Long
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                require(cleanName.isNotEmpty()) { "Rule name is required" }
                cacheDao.upsertRule(
                    CachedRuleEntity(
                        id = "rule_${UUID.randomUUID().toString().take(12)}",
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        name = cleanName,
                        enabled = true,
                        triggerSensorId = sensor.id,
                        triggerSensorName = sensor.name.take(60),
                        operator = operator.name,
                        threshold = threshold.coerceIn(-100.0, 10000.0),
                        actionDeviceId = device.id,
                        actionDeviceName = device.name.take(60),
                        targetPowerOn = targetPowerOn,
                        targetValue = targetValue.coerceIn(0L, 1000L),
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/rules"
        return try {
            val uid = requireUserId()
            require(cleanName.isNotEmpty()) { "Rule name is required" }
            val members = (memberUids + uid).distinct().take(50)
            val docRef = db.collection("households").document(householdId)
                .collection("rules").document()

            docRef.set(
                mapOf(
                    "ownerUid" to uid,
                    "memberUids" to members,
                    "name" to cleanName,
                    "enabled" to true,
                    "triggerSensorId" to sensor.id,
                    "triggerSensorName" to sensor.name.take(60),
                    "operator" to operator.name,
                    "threshold" to threshold.coerceIn(-100.0, 10000.0),
                    "actionDeviceId" to device.id,
                    "actionDeviceName" to device.name.take(60),
                    "targetPowerOn" to targetPowerOn,
                    "targetValue" to targetValue.coerceIn(0L, 1000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun normalizeEmail(email: String): String =
        email.trim().lowercase(Locale.US).take(120)

    fun emailHash(email: String): String {
        val normalized = normalizeEmail(email)
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun upsertUserDirectoryPresence(
        uid: String,
        email: String,
        displayName: String,
        online: Boolean
    ): Result<Unit> {
        if (!isCurrentSignedInUser(uid)) return Result.success(Unit)
        val cleanEmail = normalizeEmail(email)
        if (!cleanEmail.contains("@") || cleanEmail.length < 3) return Result.success(Unit)
        val hash = emailHash(cleanEmail)
        val path = "userDirectory/$hash"
        return try {
            val signedInUid = auth.currentUser?.uid
            if (signedInUid != uid) return Result.success(Unit)
            val cleanName = displayName.trim().ifBlank { cleanEmail.substringBefore("@").ifBlank { "Member" } }.take(60)
            val docRef = db.collection("userDirectory").document(hash)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "emailHash" to hash,
                        "displayName" to cleanName,
                        "online" to online,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (snap.getString("uid") == uid) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "online" to online,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isCurrentSignedInUser(uid)) {
                handleFirestoreError(e, OperationType.WRITE, path)
            }
            Result.failure(e)
        }
    }

    fun observeOutgoingInvitations(uid: String): Flow<List<AdminInvitation>> {
        if (uid == GUEST_USER_ID || uid.isBlank()) return flow { emit(emptyList()) }
        return flow {
            val path = "adminInvitations"
            emitAll(
                db.collection("adminInvitations")
                    .whereEqualTo("inviterUid", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            AdminInvitation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    fun observeIncomingInvitations(uid: String): Flow<List<AdminInvitation>> {
        if (uid == GUEST_USER_ID || uid.isBlank()) return flow { emit(emptyList()) }
        return flow {
            val path = "adminInvitations"
            emitAll(
                db.collection("adminInvitations")
                    .whereEqualTo("inviteeUid", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            AdminInvitation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).filter { it.parsedStatus == InvitationStatus.PENDING }
                            .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    suspend fun fetchInvitationById(inviteId: String): Result<AdminInvitation?> {
        val cleanId = inviteId.trim()
        if (cleanId.isBlank() || !cleanId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.success(null)
        }
        val path = "adminInvitations/$cleanId"
        return try {
            requireUserId()
            val snap = db.collection("adminInvitations").document(cleanId).get().await()
            if (!snap.exists()) return Result.success(null)
            Result.success(
                snap.toObject(
                    AdminInvitation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun sendAdminInvitation(
        household: Household,
        inviterEmail: String,
        inviterName: String,
        displayName: String,
        inviteeEmail: String,
        phone: String,
        roleLabel: String
    ): Result<InviteAdminOutcome> {
        val cleanInviteeEmail = normalizeEmail(inviteeEmail)
        val cleanInviterEmail = normalizeEmail(inviterEmail)
        val fallbackName = cleanInviteeEmail.substringBefore("@").ifBlank { "Admin" }
        val cleanInviteeName = displayName.trim().ifBlank { fallbackName }.take(60)
        val cleanPhone = phone.trim().take(32)
        val cleanRole = roleLabel.trim().ifBlank { "Co-Admin" }.take(32)
        val cleanInviterName = inviterName.trim().ifBlank {
            cleanInviterEmail.substringBefore("@").ifBlank { "Home Owner" }
        }.take(60)

        if (isDeviceOnlyHousehold(household.id)) {
            return Result.failure(IllegalStateException("Google Sign-In is required before inviting an admin."))
        }

        val path = "adminInvitations"
        return try {
            val uid = requireUserId()
            require(cleanInviteeEmail.contains("@") && cleanInviteeEmail.length >= 3) {
                "Valid E-Mail address is required"
            }
            if (cleanInviterEmail.isNotBlank() && cleanInviteeEmail == cleanInviterEmail) {
                return Result.success(InviteAdminOutcome.SelfInviteNotAllowed)
            }

            // 1. Check whether the invited Google account is registered in EclipseHome
            val hash = emailHash(cleanInviteeEmail)
            val directorySnap = db.collection("userDirectory").document(hash).get().await()
            if (!directorySnap.exists()) {
                return Result.success(InviteAdminOutcome.AccountNotFound)
            }
            val directoryEntry = directorySnap.toObject(
                UserDirectoryEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(InviteAdminOutcome.AccountNotFound)

            val inviteeUid = directoryEntry.uid.trim()
            if (inviteeUid.isBlank()) {
                return Result.success(InviteAdminOutcome.AccountNotFound)
            }
            if (inviteeUid == uid) {
                return Result.success(InviteAdminOutcome.SelfInviteNotAllowed)
            }
            if (inviteeUid in household.memberUids) {
                return Result.success(InviteAdminOutcome.AlreadyAdmin)
            }

            // 2. Determine online vs offline delivery mode
            val isInviteeOnline = directoryEntry.isRecentlyOnline()
            val deliveryMode = if (isInviteeOnline) {
                InvitationDeliveryMode.IN_APP
            } else {
                InvitationDeliveryMode.EMAIL_LINK
            }

            val inviteId = "${household.id}_$inviteeUid"
            val inviteRef = db.collection("adminInvitations").document(inviteId)
            val existingInvites = db.collection("adminInvitations")
                .whereEqualTo("inviterUid", uid)
                .get()
                .await()
            val alreadyExists = existingInvites.documents.any { it.id == inviteId }

            val resolvedInviterEmail = cleanInviterEmail.ifBlank { "${uid.take(8)}@eclipsehome.app" }
            val resolvedHouseholdName = household.name.trim().ifBlank { "Eclipse Residence" }.take(60)
            val resolvedInviteeName = displayName.trim().ifBlank {
                directoryEntry.displayName.ifBlank { fallbackName }
            }.take(60)

            if (alreadyExists) {
                inviteRef.update(
                    mapOf(
                        "householdName" to resolvedHouseholdName,
                        "inviterName" to cleanInviterName,
                        "inviteeName" to resolvedInviteeName,
                        "inviteePhone" to cleanPhone,
                        "roleLabel" to cleanRole,
                        "status" to InvitationStatus.PENDING.name,
                        "deliveryMode" to deliveryMode.name,
                        "refusalSeenByInviter" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                inviteRef.set(
                    mapOf(
                        "householdId" to household.id,
                        "householdName" to resolvedHouseholdName,
                        "inviterUid" to uid,
                        "inviterEmail" to resolvedInviterEmail,
                        "inviterName" to cleanInviterName,
                        "inviteeUid" to inviteeUid,
                        "inviteeEmail" to cleanInviteeEmail,
                        "inviteeName" to resolvedInviteeName,
                        "inviteePhone" to cleanPhone,
                        "roleLabel" to cleanRole,
                        "status" to InvitationStatus.PENDING.name,
                        "deliveryMode" to deliveryMode.name,
                        "refusalSeenByInviter" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val invitation = AdminInvitation(
                id = inviteId,
                householdId = household.id,
                householdName = resolvedHouseholdName,
                inviterUid = uid,
                inviterEmail = resolvedInviterEmail,
                inviterName = cleanInviterName,
                inviteeUid = inviteeUid,
                inviteeEmail = cleanInviteeEmail,
                inviteeName = resolvedInviteeName,
                inviteePhone = cleanPhone,
                roleLabel = cleanRole,
                status = InvitationStatus.PENDING.name,
                deliveryMode = deliveryMode.name,
                refusalSeenByInviter = false
            )

            Result.success(
                if (isInviteeOnline) {
                    InviteAdminOutcome.SentInApp(invitation)
                } else {
                    InviteAdminOutcome.NeedsEmailDispatch(invitation)
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToInvitation(
        invitation: AdminInvitation,
        accept: Boolean
    ): Result<Household?> {
        val path = "adminInvitations/${invitation.id}"
        return try {
            val uid = requireUserId()
            val inviteRef = db.collection("adminInvitations").document(invitation.id)
            if (!accept) {
                inviteRef.update(
                    mapOf(
                        "status" to InvitationStatus.REFUSED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(null)
            }

            // 1. Mark invitation ACCEPTED (unlocks household & admin join in firestore.rules)
            inviteRef.update(
                mapOf(
                    "status" to InvitationStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Join household memberUids & adminEmails
            val hRef = db.collection("households").document(invitation.householdId)
            val hSnap = hRef.get().await()
            val existingMembers = (hSnap.get("memberUids") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val existingEmails = (hSnap.get("adminEmails") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val updatedMembers = (existingMembers + uid).distinct().take(50)
            val updatedEmails = (existingEmails + normalizeEmail(invitation.inviteeEmail))
                .filter { it.isNotBlank() }
                .distinct()
                .take(50)

            hRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "adminEmails" to updatedEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 3. Create or update AdminContact for the newly accepted admin
            val ownerUid = hSnap.getString("ownerUid").orEmpty().ifBlank { invitation.inviterUid }
            val adminDocId = "adm_$uid"
            val adminRef = hRef.collection("admins").document(adminDocId)
            val existingAdmins = hRef.collection("admins")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val adminExists = existingAdmins.documents.any { it.id == adminDocId }
            val cleanInviteeEmail = normalizeEmail(invitation.inviteeEmail)
            val cleanName = invitation.inviteeName.trim().ifBlank {
                cleanInviteeEmail.substringBefore("@").ifBlank { "Admin" }
            }.take(60)
            val cleanRole = invitation.roleLabel.trim().ifBlank { "Co-Admin" }.take(32)
            val cleanPhone = invitation.inviteePhone.trim().take(32)

            if (adminExists) {
                adminRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "email" to cleanInviteeEmail,
                        "phone" to cleanPhone,
                        "roleLabel" to cleanRole,
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                adminRef.set(
                    mapOf(
                        "ownerUid" to ownerUid,
                        "memberUids" to updatedMembers,
                        "displayName" to cleanName,
                        "email" to cleanInviteeEmail,
                        "phone" to cleanPhone,
                        "roleLabel" to cleanRole,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val joinedHousehold = hSnap.toObject(
                Household::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.copy(memberUids = updatedMembers, adminEmails = updatedEmails)
                ?: Household(
                    id = invitation.householdId,
                    ownerUid = ownerUid,
                    name = invitation.householdName,
                    memberUids = updatedMembers,
                    adminEmails = updatedEmails
                )

            cacheDao.upsertCacheMeta(
                CacheMetaEntity(
                    userId = uid,
                    householdId = joinedHousehold.id,
                    householdName = joinedHousehold.name,
                    lastSyncedMillis = System.currentTimeMillis()
                )
            )
            Result.success(joinedHousehold)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeRefusedInvitation(inviteId: String): Result<Unit> {
        val path = "adminInvitations/$inviteId"
        return try {
            requireUserId()
            db.collection("adminInvitations").document(inviteId)
                .update(
                    mapOf(
                        "refusalSeenByInviter" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsToHouseholdDocs(household: Household): Result<Unit> {
        if (isDeviceOnlyHousehold(household.id) || household.memberUids.size <= 1) {
            return Result.success(Unit)
        }
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (household.ownerUid != uid) return Result.success(Unit)

        return try {
            val hRef = db.collection("households").document(household.id)
            val subcollections = listOf("devices", "sensors", "routines", "rules", "admins", "alerts")
            val targetMembers = household.memberUids.distinct().take(50)
            for (sub in subcollections) {
                val snap = hRef.collection(sub).whereArrayContains("memberUids", uid).get().await()
                val batch = db.batch()
                var dirty = false
                for (doc in snap.documents) {
                    val docMembers = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                    if (!docMembers.containsAll(targetMembers)) {
                        val merged = (docMembers + targetMembers).distinct().take(50)
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to merged,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        dirty = true
                    }
                }
                if (dirty) batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "households/${household.id}")
            Result.failure(e)
        }
    }

    suspend fun addAdminContact(
        household: Household,
        displayName: String,
        email: String,
        phone: String,
        roleLabel: String
    ): Result<Unit> {
        val cleanEmail = email.trim().lowercase(Locale.US).take(120)
        val fallbackName = cleanEmail.substringBefore("@").ifBlank { "Admin" }
        val cleanName = displayName.trim().ifBlank { fallbackName }.take(60)
        val cleanPhone = phone.trim().take(32)
        val cleanRole = roleLabel.trim().ifBlank { "Co-Admin" }.take(32)

        if (isDeviceOnlyHousehold(household.id)) {
            return Result.failure(IllegalStateException("Google Sign-In is required before inviting an admin."))
        }

        val path = "households/${household.id}/admins"
        return try {
            val uid = requireUserId()
            require(cleanEmail.contains("@") && cleanEmail.length >= 3) {
                "Valid E-Mail address is required"
            }

            val members = (household.memberUids + uid).distinct().take(50)
            val hRef = db.collection("households").document(household.id)
            val docRef = hRef.collection("admins").document()
            docRef.set(
                mapOf(
                    "ownerUid" to household.ownerUid.ifBlank { uid },
                    "memberUids" to members,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "roleLabel" to cleanRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (household.ownerUid == uid) {
                val updatedEmails = (household.adminEmails + cleanEmail).distinct().take(50)
                hRef.update(
                    mapOf(
                        "adminEmails" to updatedEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeAdminContact(householdId: String, adminId: String): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                cacheDao.deleteAdminById(adminId, GUEST_USER_ID)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        val path = "households/$householdId/admins/$adminId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("admins").document(adminId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun sendEmergencyAlert(
        household: Household,
        senderName: String,
        senderEmail: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        message: String,
        channel: DeliveryChannel
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(household.id)) {
            return try {
                cacheDao.upsertAlert(
                    CachedAlertEntity(
                        id = "sos_${UUID.randomUUID().toString().take(12)}",
                        householdId = GUEST_HOUSEHOLD_ID,
                        userId = GUEST_USER_ID,
                        senderName = senderName.trim().ifBlank { "Guest User" }.take(60),
                        senderEmail = senderEmail.trim().take(120),
                        latitude = latitude.coerceIn(-90.0, 90.0),
                        longitude = longitude.coerceIn(-180.0, 180.0),
                        accuracyMeters = accuracyMeters.coerceIn(0.0, 100000.0),
                        message = message.trim().ifBlank { "Emergency SOS alert triggered!" }.take(240),
                        deliveryChannel = channel.name,
                        status = AlertStatus.ACTIVE.name,
                        acknowledgedBy = null,
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/${household.id}/alerts"
        return try {
            val uid = requireUserId()
            val members = (household.memberUids + uid).distinct().take(50)
            val docRef = db.collection("households").document(household.id)
                .collection("alerts").document()
            docRef.set(
                mapOf(
                    "ownerUid" to household.ownerUid.ifBlank { uid },
                    "memberUids" to members,
                    "senderUid" to uid,
                    "senderName" to senderName.trim().ifBlank { "Home Member" }.take(60),
                    "senderEmail" to senderEmail.trim().take(120),
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                    "message" to message.trim().ifBlank { "Emergency SOS alert!" }.take(240),
                    "deliveryChannel" to channel.name,
                    "status" to AlertStatus.ACTIVE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeAlert(
        householdId: String,
        alertId: String,
        acknowledgedByName: String
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) {
            return try {
                val existing = cacheDao.getAlertById(alertId, GUEST_USER_ID)
                    ?: return Result.failure(IllegalArgumentException("Alert not found"))
                cacheDao.upsertAlert(
                    existing.copy(
                        status = AlertStatus.ACKNOWLEDGED.name,
                        acknowledgedBy = acknowledgedByName.trim().ifBlank { "Guest User" }.take(100),
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        val path = "households/$householdId/alerts/$alertId"
        return try {
            requireUserId()
            db.collection("households").document(householdId)
                .collection("alerts").document(alertId)
                .update(
                    mapOf(
                        "status" to AlertStatus.ACKNOWLEDGED.name,
                        "acknowledgedBy" to acknowledgedByName.trim().ifBlank { "Admin" }.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun computeAlertLevel(type: SensorType, reading: Double): AlertLevel {
        return when (type) {
            SensorType.AIR_QUALITY -> when {
                reading >= 150.0 -> AlertLevel.CRITICAL
                reading >= 100.0 -> AlertLevel.ELEVATED
                else -> AlertLevel.NORMAL
            }
            SensorType.TEMPERATURE -> when {
                reading >= 32.0 || reading <= 12.0 -> AlertLevel.CRITICAL
                reading >= 28.0 || reading <= 16.0 -> AlertLevel.ELEVATED
                else -> AlertLevel.NORMAL
            }
            SensorType.HUMIDITY -> when {
                reading >= 75.0 || reading <= 20.0 -> AlertLevel.ELEVATED
                else -> AlertLevel.NORMAL
            }
            SensorType.MOTION, SensorType.DOOR_CONTACT ->
                if (reading >= 1.0) AlertLevel.ELEVATED else AlertLevel.NORMAL
        }
    }

    fun observeLostDevices(householdId: String, uid: String): Flow<List<LostDeviceRecord>> {
        if (isDeviceOnlyHousehold(householdId) || uid == GUEST_USER_ID) {
            return flow { emit(emptyList()) }
        }
        return flow {
            val path = "households/$householdId/lostDevices"
            emitAll(
                db.collection("households").document(householdId).collection("lostDevices")
                    .whereArrayContains("memberUids", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            LostDeviceRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.deviceName.lowercase(Locale.US) }
                    }
                    .catch { handleStreamError(it, OperationType.LIST, path, uid) }
            )
        }
    }

    suspend fun upsertLostDeviceState(
        household: Household,
        deviceId: String,
        deviceName: String,
        ownerEmail: String,
        isHostDevice: Boolean,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Double,
        batteryPercent: Int,
        deviceAdminEnabled: Boolean,
        lostModeActive: Boolean,
        lostMessage: String,
        ringing: Boolean
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(household.id)) {
            return Result.failure(IllegalStateException("Google Sign-In is required to register devices for remote Find."))
        }
        val path = "households/${household.id}/lostDevices/$deviceId"
        return try {
            val uid = requireUserId()
            val members = (household.memberUids + uid).distinct().take(50)
            val docRef = db.collection("households").document(household.id)
                .collection("lostDevices").document(deviceId)
            val existing = docRef.get().await()
            val payload = mapOf(
                "ownerUid" to uid,
                "targetUid" to uid,
                "targetEmail" to ownerEmail.trim().take(120),
                "memberUids" to members,
                "deviceName" to deviceName.trim().ifBlank { "Android Device" }.take(64),
                "roleLabel" to (if (isHostDevice) "Host Device" else "Admin Device"),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "accuracyMeters" to accuracyMeters.coerceIn(0.0, 100000.0),
                "batteryPercent" to batteryPercent.coerceIn(0, 100),
                "deviceAdminActive" to deviceAdminEnabled,
                "lostModeActive" to lostModeActive,
                "lostModeMessage" to lostMessage.trim().take(240),
                "ringing" to ringing,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existing.exists()) {
                docRef.set(
                    payload + mapOf(
                        "pendingCommand" to LostDeviceCommand.NONE.name,
                        "lastCommandIssuedBy" to "",
                        "commandNonce" to 0L,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun issueLostDeviceCommand(
        householdId: String,
        deviceId: String,
        command: LostDeviceCommand,
        requestedByName: String,
        lostMessage: String = ""
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) {
            return Result.failure(IllegalStateException("Google Sign-In is required for remote Find actions."))
        }
        val path = "households/$householdId/lostDevices/$deviceId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "pendingCommand" to command.name,
                "lastCommandIssuedBy" to requestedByName.trim().ifBlank { "Household Admin" }.take(60),
                "commandNonce" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (command == LostDeviceCommand.LOST_MODE) {
                updates["lostModeActive"] = true
                if (lostMessage.isNotBlank()) {
                    updates["lostModeMessage"] = lostMessage.trim().take(240)
                }
            } else if (command == LostDeviceCommand.STOP_RING) {
                updates["ringing"] = false
            } else if (command == LostDeviceCommand.RING) {
                updates["ringing"] = true
            }
            db.collection("households").document(householdId)
                .collection("lostDevices").document(deviceId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeLostDeviceCommand(
        householdId: String,
        deviceId: String,
        ringing: Boolean? = null,
        lostModeActive: Boolean? = null
    ): Result<Unit> {
        if (isDeviceOnlyHousehold(householdId)) return Result.success(Unit)
        val path = "households/$householdId/lostDevices/$deviceId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "pendingCommand" to LostDeviceCommand.NONE.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (ringing != null) updates["ringing"] = ringing
            if (lostModeActive != null) updates["lostModeActive"] = lostModeActive
            db.collection("households").document(householdId)
                .collection("lostDevices").document(deviceId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
