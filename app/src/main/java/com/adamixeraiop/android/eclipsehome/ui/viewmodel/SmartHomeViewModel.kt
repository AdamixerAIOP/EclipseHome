package com.adamixeraiop.android.eclipsehome.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adamixeraiop.android.eclipsehome.core.BluetoothDeviceManager
import com.adamixeraiop.android.eclipsehome.core.CapturedLocation
import com.adamixeraiop.android.eclipsehome.core.ConnectivityObserver
import com.adamixeraiop.android.eclipsehome.core.LanDeviceClient
import com.adamixeraiop.android.eclipsehome.core.LanProtocol
import com.adamixeraiop.android.eclipsehome.core.LocalRoutineStore
import com.adamixeraiop.android.eclipsehome.core.PendingRoutineConfirmation
import com.adamixeraiop.android.eclipsehome.core.RoutineAlarmScheduler
import com.adamixeraiop.android.eclipsehome.core.RoutineExecutionProgress
import com.adamixeraiop.android.eclipsehome.core.RoutineNotificationAndSpeechHelper
import com.adamixeraiop.android.eclipsehome.core.RoutineTriggerMatcher
import com.adamixeraiop.android.eclipsehome.core.SamsungTizenTvClient
import com.adamixeraiop.android.eclipsehome.core.SamsungTvApp
import com.adamixeraiop.android.eclipsehome.core.SamsungTvKey
import com.adamixeraiop.android.eclipsehome.core.SamsungTvTokenStore
import com.adamixeraiop.android.eclipsehome.data.ai.SmartHomeAiAssistant
import com.adamixeraiop.android.eclipsehome.data.local.CacheMetaEntity
import com.adamixeraiop.android.eclipsehome.data.model.AdminContact
import com.adamixeraiop.android.eclipsehome.data.model.AdminInvitation
import com.adamixeraiop.android.eclipsehome.data.model.AutomationRule
import com.adamixeraiop.android.eclipsehome.data.model.DeliveryChannel
import com.adamixeraiop.android.eclipsehome.data.model.DeviceToolsHelper
import com.adamixeraiop.android.eclipsehome.data.model.DeviceType
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.EcosystemDeviceTemplate
import com.adamixeraiop.android.eclipsehome.data.model.EmergencyAlert
import com.adamixeraiop.android.eclipsehome.data.model.HomeRoutine
import com.adamixeraiop.android.eclipsehome.data.model.HomeSensor
import com.adamixeraiop.android.eclipsehome.data.model.Household
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdAutomationState
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdLocationMode
import com.adamixeraiop.android.eclipsehome.data.model.HouseholdSecurityMode
import com.adamixeraiop.android.eclipsehome.data.model.InvitationStatus
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceCommand
import com.adamixeraiop.android.eclipsehome.data.model.LostDeviceRecord
import com.adamixeraiop.android.eclipsehome.data.model.RoutineAction
import com.adamixeraiop.android.eclipsehome.data.model.RoutineKind
import com.adamixeraiop.android.eclipsehome.data.model.RuleOperator
import com.adamixeraiop.android.eclipsehome.data.model.SmartDevice
import com.adamixeraiop.android.eclipsehome.data.model.SmartRoutine
import com.adamixeraiop.android.eclipsehome.data.model.TrustedEcosystem
import com.adamixeraiop.android.eclipsehome.data.model.UiState
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.data.model.WeatherConditionType
import com.adamixeraiop.android.eclipsehome.data.remote.InviteAdminOutcome
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalCoroutinesApi::class)
class SmartHomeViewModel(
    private val repository: SmartHomeRepository,
    private val connectivityObserver: ConnectivityObserver,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val currentUserName: String,
    private val isDeviceOnlyMode: Boolean = currentUserId == SmartHomeRepository.GUEST_USER_ID,
    private val appContext: android.content.Context? = null
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline

    private val _viewCachedOffline = MutableStateFlow(false)
    val viewCachedOffline: StateFlow<Boolean> = _viewCachedOffline.asStateFlow()

    private val _householdState = MutableStateFlow<UiState<Household>>(UiState.Loading)
    val householdState: StateFlow<UiState<Household>> = _householdState.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _selectedRoom = MutableStateFlow("All Rooms")
    val selectedRoom: StateFlow<String> = _selectedRoom.asStateFlow()

    private val _lanStatusByDeviceId = MutableStateFlow<Map<String, String>>(emptyMap())
    val lanStatusByDeviceId: StateFlow<Map<String, String>> = _lanStatusByDeviceId.asStateFlow()

    private val _localSmartRoutines = MutableStateFlow(LocalRoutineStore.loadRoutines(appContext, currentUserId))
    private val _automationState = MutableStateFlow(LocalRoutineStore.loadAutomationState(appContext, currentUserId))
    val automationState: StateFlow<HouseholdAutomationState> = _automationState.asStateFlow()

    private val _routineProgress = MutableStateFlow<RoutineExecutionProgress?>(null)
    val routineProgress: StateFlow<RoutineExecutionProgress?> = _routineProgress.asStateFlow()

    private val _pendingRoutineConfirmation = MutableStateFlow<PendingRoutineConfirmation?>(null)
    val pendingRoutineConfirmation: StateFlow<PendingRoutineConfirmation?> = _pendingRoutineConfirmation.asStateFlow()
    private var pendingConfirmationDeferred: CompletableDeferred<Boolean>? = null
    private val firedTimeSlotKeys = LinkedHashSet<String>()

    private val _isCheckingInviteAccount = MutableStateFlow(false)
    val isCheckingInviteAccount: StateFlow<Boolean> = _isCheckingInviteAccount.asStateFlow()

    private val _adminInviteEmailError = MutableStateFlow<String?>(null)
    val adminInviteEmailError: StateFlow<String?> = _adminInviteEmailError.asStateFlow()

    private val _adminInviteSuccessTick = MutableStateFlow(0)
    val adminInviteSuccessTick: StateFlow<Int> = _adminInviteSuccessTick.asStateFlow()

    private val _pendingEmailDispatch = MutableStateFlow<AdminInvitation?>(null)
    val pendingEmailDispatch: StateFlow<AdminInvitation?> = _pendingEmailDispatch.asStateFlow()

    private val _deepLinkInvitation = MutableStateFlow<AdminInvitation?>(null)
    private val _isRespondingToInvite = MutableStateFlow(false)
    val isRespondingToInvite: StateFlow<Boolean> = _isRespondingToInvite.asStateFlow()

    val cacheMeta: StateFlow<CacheMetaEntity?> = repository.observeCacheMeta(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val cachedDevices: StateFlow<List<SmartDevice>> = repository.observeCachedDevices(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedSensors: StateFlow<List<HomeSensor>> = repository.observeCachedSensors(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedRoutines: StateFlow<List<HomeRoutine>> = repository.observeCachedRoutines(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedRules: StateFlow<List<AutomationRule>> = repository.observeCachedRules(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedAdmins: StateFlow<List<AdminContact>> = repository.observeCachedAdmins(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedAlerts: StateFlow<List<EmergencyAlert>> = repository.observeCachedAlerts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeHouseholdId: Flow<String?> = _householdState.map { state ->
        (state as? UiState.Success)?.data?.id
    }

    val devicesState: StateFlow<UiState<List<SmartDevice>>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank()) flowOf(UiState.Loading)
            else repository.observeDevices(hId, currentUserId)
                .map<List<SmartDevice>, UiState<List<SmartDevice>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError("devices", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sensorsState: StateFlow<UiState<List<HomeSensor>>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank()) flowOf(UiState.Loading)
            else repository.observeSensors(hId, currentUserId)
                .map<List<HomeSensor>, UiState<List<HomeSensor>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError("sensors", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val routinesState: StateFlow<UiState<List<HomeRoutine>>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank()) flowOf(UiState.Loading)
            else repository.observeRoutines(hId, currentUserId)
                .map<List<HomeRoutine>, UiState<List<HomeRoutine>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError("routines", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val rulesState: StateFlow<UiState<List<AutomationRule>>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank()) flowOf(UiState.Loading)
            else repository.observeRules(hId, currentUserId)
                .map<List<AutomationRule>, UiState<List<AutomationRule>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError("rules", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminsState: StateFlow<UiState<List<AdminContact>>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank()) flowOf(UiState.Loading)
            else repository.observeAdmins(hId, currentUserId)
                .map<List<AdminContact>, UiState<List<AdminContact>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError("admins", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val alertsState: StateFlow<UiState<List<EmergencyAlert>>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank()) flowOf(UiState.Loading)
            else repository.observeAlerts(hId, currentUserId)
                .map<List<EmergencyAlert>, UiState<List<EmergencyAlert>>> { UiState.Success(it) }
                .catch { emit(unwrapFirestoreError("alerts", it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val lostDevices: StateFlow<List<LostDeviceRecord>> = activeHouseholdId
        .flatMapLatest { hId ->
            if (hId.isNullOrBlank() || isDeviceOnlyMode) flowOf(emptyList())
            else repository.observeLostDevices(hId, currentUserId)
                .catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private data class OptimisticDevicePatch(
        val version: Long,
        val powerOn: Boolean? = null,
        val numericValue: Long? = null,
        val toolsStateJson: String? = null
    )

    private val optimisticVersionCounter = AtomicLong(0L)
    private val _optimisticDeviceOverrides = MutableStateFlow<Map<String, OptimisticDevicePatch>>(emptyMap())

    private fun applyOptimisticPatch(
        deviceId: String,
        powerOn: Boolean? = null,
        numericValue: Long? = null,
        toolsStateJson: String? = null
    ): Long {
        val version = optimisticVersionCounter.incrementAndGet()
        val prev = _optimisticDeviceOverrides.value[deviceId]
        val next = OptimisticDevicePatch(
            version = version,
            powerOn = powerOn ?: prev?.powerOn,
            numericValue = numericValue ?: prev?.numericValue,
            toolsStateJson = toolsStateJson ?: prev?.toolsStateJson
        )
        _optimisticDeviceOverrides.value = _optimisticDeviceOverrides.value + (deviceId to next)
        return version
    }

    private fun clearOptimisticPatch(deviceId: String, version: Long) {
        val current = _optimisticDeviceOverrides.value
        if (current[deviceId]?.version == version) {
            _optimisticDeviceOverrides.value = current - deviceId
        }
    }

    // Resolved lists (live when online & loaded, cached Room fallback when offline/loading, with 0ms optimistic state)
    val effectiveDevices: StateFlow<List<SmartDevice>> =
        combine(devicesState, cachedDevices, _optimisticDeviceOverrides) { live, cached, overrides ->
            val base = (live as? UiState.Success)?.data ?: cached
            if (overrides.isEmpty()) {
                base
            } else {
                base.map { dev ->
                    val patch = overrides[dev.id] ?: return@map dev
                    dev.copy(
                        powerOn = patch.powerOn ?: dev.powerOn,
                        numericValue = patch.numericValue ?: dev.numericValue,
                        toolsStateJson = patch.toolsStateJson ?: dev.toolsStateJson
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val effectiveSensors: StateFlow<List<HomeSensor>> =
        combine(sensorsState, cachedSensors) { live, cached ->
            (live as? UiState.Success)?.data ?: cached
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val effectiveRoutines: StateFlow<List<HomeRoutine>> =
        combine(routinesState, cachedRoutines) { live, cached ->
            (live as? UiState.Success)?.data ?: cached
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val smartRoutines: StateFlow<List<SmartRoutine>> =
        combine(_localSmartRoutines, effectiveRoutines, effectiveDevices) { localList, legacyList, devices ->
            val localIds = localList.map { it.id }.toSet()
            val localNames = localList.map { it.name.lowercase() }.toSet()
            val convertedLegacy = legacyList
                .filter { it.id !in localIds && it.name.lowercase() !in localNames }
                .map { LocalRoutineStore.fromLegacyHomeRoutine(it, devices) }
            (localList + convertedLegacy).sortedByDescending { it.updatedAtMillis }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), _localSmartRoutines.value)

    val effectiveRules: StateFlow<List<AutomationRule>> =
        combine(rulesState, cachedRules) { live, cached ->
            (live as? UiState.Success)?.data ?: cached
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val effectiveAdmins: StateFlow<List<AdminContact>> =
        combine(adminsState, cachedAdmins) { live, cached ->
            (live as? UiState.Success)?.data ?: cached
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val effectiveAlerts: StateFlow<List<EmergencyAlert>> =
        combine(alertsState, cachedAlerts) { live, cached ->
            (live as? UiState.Success)?.data ?: cached
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val outgoingInvitations: StateFlow<List<AdminInvitation>> =
        if (isDeviceOnlyMode) MutableStateFlow(emptyList())
        else repository.observeOutgoingInvitations(currentUserId)
            .catch { error ->
                unwrapFirestoreError<List<AdminInvitation>>("outgoingInvitations", error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingInvitations: StateFlow<List<AdminInvitation>> =
        if (isDeviceOnlyMode) MutableStateFlow(emptyList())
        else repository.observeIncomingInvitations(currentUserId)
            .catch { error ->
                unwrapFirestoreError<List<AdminInvitation>>("incomingInvitations", error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val refusedInvitationPopup: StateFlow<AdminInvitation?> = outgoingInvitations
        .map { list ->
            list.firstOrNull {
                it.parsedStatus == InvitationStatus.REFUSED && !it.refusalSeenByInviter
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeIncomingInvitation: StateFlow<AdminInvitation?> =
        combine(_deepLinkInvitation, incomingInvitations) { deepLink, live ->
            deepLink ?: live.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    init {
        bootstrapHousehold()
        viewModelScope.launch(Dispatchers.IO) {
            isOnline.collect { online ->
                val activeSignedIn = !isDeviceOnlyMode && repository.isCurrentSignedInUser(currentUserId)
                if (activeSignedIn && currentUserEmail.isNotBlank()) {
                    repository.upsertUserDirectoryPresence(
                        uid = currentUserId,
                        email = currentUserEmail,
                        displayName = currentUserName,
                        online = online
                    )
                }
                if (online && (isDeviceOnlyMode || activeSignedIn)) {
                    _viewCachedOffline.value = false
                    if (_householdState.value is UiState.Error) {
                        bootstrapHousehold()
                    }
                }
            }
        }
        if (!isDeviceOnlyMode && currentUserEmail.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                while (true) {
                    delay(90_000L)
                    if (isOnline.value && repository.isCurrentSignedInUser(currentUserId)) {
                        repository.upsertUserDirectoryPresence(
                            uid = currentUserId,
                            email = currentUserEmail,
                            displayName = currentUserName,
                            online = true
                        )
                    }
                }
            }
            viewModelScope.launch(Dispatchers.IO) {
                outgoingInvitations.collect { invites ->
                    val accepted = invites.any { it.parsedStatus == InvitationStatus.ACCEPTED }
                    val household = currentHousehold()
                    if (accepted && household != null && household.ownerUid == currentUserId && household.memberUids.size > 1) {
                        repository.syncMemberUidsToHouseholdDocs(household)
                    }
                }
            }
        }
        // Arm AlarmManager schedules for locally cached routines right away
        appContext?.let { ctx ->
            RoutineAlarmScheduler.syncAllRoutines(ctx, currentUserId, _localSmartRoutines.value)
        }
        // Cloud sync for rich SmartRoutines (merges newer entries & updates local alarms)
        if (!isDeviceOnlyMode) {
            viewModelScope.launch(Dispatchers.IO) {
                activeHouseholdId
                    .flatMapLatest { hId ->
                        if (hId.isNullOrBlank()) flowOf(emptyList())
                        else repository.observeSmartRoutines(hId, currentUserId)
                    }
                    .collect { cloudList ->
                        if (cloudList.isEmpty()) return@collect
                        val localById = _localSmartRoutines.value.associateBy { it.id }.toMutableMap()
                        var changed = false
                        cloudList.forEach { remote ->
                            val existing = localById[remote.id]
                            if (existing == null || remote.updatedAtMillis >= existing.updatedAtMillis) {
                                if (existing != remote) {
                                    localById[remote.id] = remote
                                    changed = true
                                }
                            }
                        }
                        if (changed) {
                            val merged = localById.values.sortedByDescending { it.updatedAtMillis }
                            _localSmartRoutines.value = merged
                            LocalRoutineStore.saveRoutines(appContext, currentUserId, merged)
                            appContext?.let { ctx ->
                                RoutineAlarmScheduler.syncAllRoutines(ctx, currentUserId, merged)
                            }
                        }
                    }
            }
            viewModelScope.launch(Dispatchers.IO) {
                activeHouseholdId
                    .flatMapLatest { hId ->
                        if (hId.isNullOrBlank()) flowOf(null)
                        else repository.observeAutomationState(hId, currentUserId)
                    }
                    .collect { cloudState ->
                        if (cloudState != null && cloudState != _automationState.value) {
                            _automationState.value = cloudState
                            LocalRoutineStore.saveAutomationState(appContext, currentUserId, cloudState)
                        }
                    }
            }
        }
        // Scheduled Time & Daily Routine evaluator (checks local clock every 20s)
        viewModelScope.launch {
            while (true) {
                evaluateScheduledRoutinesNow()
                delay(20_000L)
            }
        }
    }

    fun bootstrapHousehold() {
        viewModelScope.launch {
            _householdState.value = UiState.Loading
            val res = repository.ensureHouseholdInitialized(
                uid = currentUserId,
                email = currentUserEmail,
                displayName = currentUserName
            )
            _householdState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to load household") }
            )
        }
    }

    fun retryConnection(): Boolean {
        val connected = connectivityObserver.refreshConnectivity()
        if (connected && _householdState.value !is UiState.Success) {
            bootstrapHousehold()
        }
        return connected
    }

    fun setViewCachedOffline(enabled: Boolean) {
        _viewCachedOffline.value = enabled
    }

    fun selectRoom(room: String) {
        _selectedRoom.value = room
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun currentHousehold(): Household? = (_householdState.value as? UiState.Success)?.data

    private suspend fun resolveActiveHousehold(): Household? {
        currentHousehold()?.let { return it }
        val res = repository.ensureHouseholdInitialized(
            uid = currentUserId,
            email = currentUserEmail,
            displayName = currentUserName
        )
        val loaded = res.getOrNull()
        if (loaded != null) {
            _householdState.value = UiState.Success(loaded)
        }
        return loaded
    }

    private fun dispatchHardwareCommand(
        device: SmartDevice,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ) {
        var dispatchedAny = false

        // 1. Real Bluetooth (Multi-profile BLE GATT + Classic Audio/AVRCP)
        val ctx = appContext
        if (ctx != null && (device.isBluetoothLinked || device.parsedType == DeviceType.SPEAKER)) {
            dispatchedAny = true
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Sending via Bluetooth…")
            BluetoothDeviceManager.sendDeviceCommand(
                context = ctx,
                address = device.effectiveBluetoothAddress,
                deviceType = device.parsedType,
                powerOn = powerOn,
                numericValue = numericValue,
                tools = tools
            ) { btResult ->
                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to btResult.detail)
            }
        }

        // 2. Real Local Wi-Fi / LAN (Samsung Tizen WS, Shelly, Tasmota, WLED, WiZ UDP, Yeelight TCP, Roku/TV, WoL, Custom URL)
        if (device.isIpLinked) {
            val proto = LanProtocol.fromId(tools["lanProtocol"])
            if (proto == LanProtocol.SAMSUNG_TIZEN && ctx != null) {
                dispatchedAny = true
                val mac = tools["macAddress"].orEmpty().trim()
                viewModelScope.launch {
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (
                        device.id to if (powerOn) "Checking Samsung TV…" else "Sending Power OFF…"
                    )
                    val res = SamsungTizenTvClient.sendPowerCommand(
                        context = ctx,
                        ip = device.ipAddress,
                        port = device.ipPort,
                        powerOn = powerOn,
                        macAddress = mac,
                        onProgress = { progress ->
                            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to progress)
                        }
                    )
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to res.statusLabel)
                }
            } else {
                dispatchedAny = true
                viewModelScope.launch {
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Sending ${proto.displayName}…")
                    val cmdRes = LanDeviceClient.sendDeviceCommand(
                        ip = device.ipAddress,
                        port = device.ipPort,
                        deviceName = device.name,
                        deviceType = device.parsedType,
                        powerOn = powerOn,
                        numericValue = numericValue,
                        tools = tools
                    )
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to cmdRes.statusLabel)
                }
            }
        }

        if (!dispatchedAny) {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value +
                (device.id to "Local link needed — open Device Tools to set Wi-Fi IP or Bluetooth")
        }
    }

    fun toggleDevice(device: SmartDevice) {
        val newPower = !device.powerOn
        val patchVersion = applyOptimisticPatch(deviceId = device.id, powerOn = newPower)
        dispatchHardwareCommand(device, newPower, device.numericValue, device.parsedTools)
        viewModelScope.launch {
            try {
                val hId = resolveActiveHousehold()?.id
                if (hId == null) {
                    _feedbackMessage.value = "Home is still loading — please try again."
                    return@launch
                }
                val res = repository.updateDeviceState(hId, device, newPower, device.numericValue)
                res.onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "Could not update ${device.name}"
                }
                evaluateDeviceStatusRoutines(device.id, newPower, device.numericValue)
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun setDeviceNumericValue(device: SmartDevice, value: Long) {
        val patchVersion = applyOptimisticPatch(deviceId = device.id, numericValue = value)
        dispatchHardwareCommand(device, device.powerOn, value, device.parsedTools)
        viewModelScope.launch {
            try {
                val hId = resolveActiveHousehold()?.id
                if (hId == null) {
                    _feedbackMessage.value = "Home is still loading — please try again."
                    return@launch
                }
                val res = repository.updateDeviceState(hId, device, device.powerOn, value)
                res.onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "Could not adjust ${device.name}"
                }
                evaluateDeviceStatusRoutines(device.id, device.powerOn, value)
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun updateDeviceTools(
        device: SmartDevice,
        powerOn: Boolean,
        numericValue: Long,
        updatedTools: Map<String, String>
    ) {
        val mergedTools = device.parsedTools.toMutableMap().apply { putAll(updatedTools) }
        val patchVersion = applyOptimisticPatch(
            deviceId = device.id,
            powerOn = powerOn,
            numericValue = numericValue,
            toolsStateJson = DeviceToolsHelper.encodeTools(mergedTools)
        )
        dispatchHardwareCommand(device, powerOn, numericValue, mergedTools)
        viewModelScope.launch {
            try {
                val hId = resolveActiveHousehold()?.id
                if (hId == null) {
                    _feedbackMessage.value = "Home is still loading — please try again."
                    return@launch
                }
                val res = repository.updateDeviceState(hId, device, powerOn, numericValue, updatedTools)
                res.onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "Could not update ${device.name}"
                }
                evaluateDeviceStatusRoutines(device.id, powerOn, numericValue)
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun updateDeviceLocalConnection(
        device: SmartDevice,
        ipAddress: String,
        ipPort: Int,
        lanProtocolId: String,
        customOnUrl: String,
        customOffUrl: String,
        macAddress: String,
        bluetoothAddress: String
    ) {
        viewModelScope.launch {
            val hId = resolveActiveHousehold()?.id ?: return@launch
            val res = repository.updateDeviceLocalConnection(
                householdId = hId,
                device = device,
                ipAddress = ipAddress,
                ipPort = ipPort,
                lanProtocolId = lanProtocolId,
                customOnUrl = customOnUrl,
                customOffUrl = customOffUrl,
                macAddress = macAddress,
                bluetoothAddress = bluetoothAddress
            )
            res.fold(
                onSuccess = {
                    val proto = LanProtocol.fromId(lanProtocolId)
                    val target = when {
                        ipAddress.isNotBlank() -> "${proto.displayName} ($ipAddress:$ipPort)"
                        customOnUrl.isNotBlank() -> "Custom HTTP Webhook"
                        bluetoothAddress.isNotBlank() -> "Bluetooth ($bluetoothAddress)"
                        else -> "Updated"
                    }
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Linked • $target OK")
                    _feedbackMessage.value = "${device.name} connected locally via $target"
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not save local connection"
                }
            )
        }
    }

    fun setDeviceFavorite(device: SmartDevice, favorite: Boolean) {
        val hId = currentHousehold()?.id ?: return
        val nextTools = device.parsedTools.toMutableMap().apply {
            this["favorite"] = favorite.toString()
        }
        val patchVersion = applyOptimisticPatch(
            deviceId = device.id,
            toolsStateJson = DeviceToolsHelper.encodeTools(nextTools)
        )
        viewModelScope.launch {
            try {
                val res = repository.updateDeviceState(
                    householdId = hId,
                    device = device,
                    powerOn = device.powerOn,
                    numericValue = device.numericValue,
                    updatedTools = nextTools
                )
                _feedbackMessage.value = res.fold(
                    onSuccess = {
                        if (favorite) "${device.name} pinned to Favorites"
                        else "${device.name} removed from Favorites"
                    },
                    onFailure = { it.localizedMessage ?: "Could not update favorite" }
                )
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun pairSamsungTv(device: SmartDevice) {
        val ctx = appContext ?: return
        val ip = device.ipAddress.trim()
        val mac = device.parsedTools["macAddress"].orEmpty().trim()
        if (!LanDeviceClient.isValidIpv4(ip)) {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Save a valid Samsung TV IP first")
            return
        }
        viewModelScope.launch {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Connecting to TV — tap Allow on screen…")
            val result = SamsungTizenTvClient.pairTv(
                context = ctx,
                ip = ip,
                port = device.ipPort.takeIf { it in 1..65535 } ?: SamsungTizenTvClient.DEFAULT_SECURE_PORT,
                macAddress = mac,
                onProgress = { msg ->
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to msg)
                }
            )
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to result.statusLabel)
            _feedbackMessage.value = result.statusLabel
            if (result.paired) {
                val hId = resolveActiveHousehold()?.id
                if (hId != null) {
                    val nextTools = device.parsedTools.toMutableMap().apply {
                        put("lanProtocol", LanProtocol.SAMSUNG_TIZEN.id)
                        put("samsungPaired", "true")
                    }
                    repository.updateDeviceState(hId, device, true, device.numericValue, nextTools)
                }
            }
        }
    }

    fun sendSamsungTvKey(
        device: SmartDevice,
        key: SamsungTvKey,
        stateUpdates: Map<String, String> = emptyMap(),
        numericValueOverride: Long? = null,
        wakeIfOff: Boolean = true
    ) {
        val ctx = appContext ?: return
        val tools = device.parsedTools
        val mac = tools["macAddress"].orEmpty().trim()
        val mergedTools = tools.toMutableMap().apply {
            putAll(stateUpdates)
            put("lastKey", key.label)
        }
        val nextNumeric = numericValueOverride ?: device.numericValue
        val nextPower = if (key == SamsungTvKey.POWER_OFF) false else true
        val patchVersion = applyOptimisticPatch(
            deviceId = device.id,
            powerOn = nextPower,
            numericValue = nextNumeric,
            toolsStateJson = DeviceToolsHelper.encodeTools(mergedTools)
        )
        viewModelScope.launch {
            try {
                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Sending ${key.label}…")
                val res = SamsungTizenTvClient.sendRemoteKey(
                    context = ctx,
                    ip = device.ipAddress,
                    port = device.ipPort,
                    key = key,
                    macAddress = mac,
                    wakeIfOff = wakeIfOff,
                    onProgress = { msg ->
                        _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to msg)
                    }
                )
                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to res.statusLabel)
                if (res.delivered) {
                    val hId = resolveActiveHousehold()?.id
                    if (hId != null) {
                        repository.updateDeviceState(hId, device, nextPower, nextNumeric, mergedTools)
                    }
                }
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun launchSamsungTvApp(
        device: SmartDevice,
        appId: String,
        appLabel: String,
        wakeIfOff: Boolean = true
    ) {
        val ctx = appContext ?: return
        val tools = device.parsedTools
        val mac = tools["macAddress"].orEmpty().trim()
        val mergedTools = tools.toMutableMap().apply {
            put("lastApp", appLabel)
            put("input", appLabel)
        }
        viewModelScope.launch {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Opening $appLabel…")
            val res = SamsungTizenTvClient.launchApp(
                context = ctx,
                ip = device.ipAddress,
                port = device.ipPort,
                appId = appId,
                appLabel = appLabel,
                macAddress = mac,
                wakeIfOff = wakeIfOff,
                onProgress = { msg ->
                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to msg)
                }
            )
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to res.statusLabel)
            if (res.delivered) {
                val hId = resolveActiveHousehold()?.id
                if (hId != null) {
                    repository.updateDeviceState(hId, device, true, device.numericValue, mergedTools)
                }
            }
        }
    }

    fun testDeviceLan(device: SmartDevice) {
        if (device.isIpLinked) {
            val proto = LanProtocol.fromId(device.parsedTools["lanProtocol"])
            viewModelScope.launch {
                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Probing ${device.endpointLabel}…")
                val probe = LanDeviceClient.testReachability(device.ipAddress, device.ipPort, proto)
                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to probe.statusLabel)
            }
        } else if (device.isBluetoothLinked || device.parsedType == DeviceType.SPEAKER) {
            dispatchHardwareCommand(device, device.powerOn, device.numericValue, device.parsedTools)
        } else {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value +
                (device.id to "Set a local Wi-Fi IP or Bluetooth MAC first")
        }
    }

    private fun dispatchLanCommandIfLinked(
        device: SmartDevice,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ) {
        dispatchHardwareCommand(device, powerOn, numericValue, tools)
    }

    private fun dispatchBluetoothStateIfLinked(device: SmartDevice, powerOn: Boolean) {
        // Routed through unified dispatchHardwareCommand to avoid duplicate GATT connections.
    }

    private val _upgradePromptEvent = MutableStateFlow<String?>(null)
    val upgradePromptEvent: StateFlow<String?> = _upgradePromptEvent.asStateFlow()

    private val _isGeneratingCustomFunction = MutableStateFlow(false)
    val isGeneratingCustomFunction: StateFlow<Boolean> = _isGeneratingCustomFunction.asStateFlow()

    fun clearUpgradePromptEvent() {
        _upgradePromptEvent.value = null
    }

    fun linkBluetoothOrManualDevice(
        name: String,
        room: String,
        type: DeviceType,
        bluetoothAddress: String,
        connectionKind: String,
        ipAddress: String = "",
        ipPort: Int = 80,
        ensureSensorEntry: Boolean = false,
        isPremium: Boolean = false,
        walletState: WalletUiState? = null
    ) {
        val household = currentHousehold() ?: return
        val effectiveTier = walletState?.tier ?: if (isPremium) EclipseTier.PREMIUM_FULL else EclipseTier.FREE
        val deviceCap = when (effectiveTier) {
            EclipseTier.FREE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.FREE_MAX_DEVICES
            EclipseTier.PREMIUM_LITE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.LITE_MAX_DEVICES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        val sensorCap = when (effectiveTier) {
            EclipseTier.FREE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.FREE_MAX_SENSORS
            EclipseTier.PREMIUM_LITE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.LITE_MAX_SENSORS
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        if (effectiveTier != EclipseTier.PREMIUM_FULL) {
            val tierLabel = if (effectiveTier == EclipseTier.PREMIUM_LITE) "Premium-Lite" else "Free"
            if (effectiveDevices.value.size >= deviceCap) {
                val msg = "$tierLabel plan limit reached (up to $deviceCap devices). Upgrade to EclipseHome Premium for unlimited devices."
                _feedbackMessage.value = msg
                _upgradePromptEvent.value = msg
                return
            }
            if (effectiveSensors.value.size >= sensorCap &&
                (ensureSensorEntry || type in listOf(
                    DeviceType.AIR_CONDITIONER,
                    DeviceType.THERMOSTAT,
                    DeviceType.FAN_PURIFIER,
                    DeviceType.CAMERA,
                    DeviceType.LOCK,
                    DeviceType.SENSOR_HUB
                ))
            ) {
                val msg = "$tierLabel plan limit reached (up to $sensorCap sensors). Upgrade to EclipseHome Premium for unlimited sensors."
                _feedbackMessage.value = msg
                _upgradePromptEvent.value = msg
                return
            }
        }
        viewModelScope.launch {
            val res = repository.linkSmartDevice(
                householdId = household.id,
                memberUids = household.memberUids,
                name = name,
                room = room,
                type = type,
                bluetoothAddress = bluetoothAddress,
                connectionKind = connectionKind,
                ipAddress = ipAddress,
                ipPort = ipPort,
                ensureSensorEntry = ensureSensorEntry
            )
            _feedbackMessage.value = res.fold(
                onSuccess = {
                    if (ipAddress.isNotBlank()) {
                        "$name (${type.label}) linked to $room • $ipAddress:$ipPort"
                    } else {
                        "$name (${type.label}) linked to $room"
                    }
                },
                onFailure = { it.localizedMessage ?: "Failed to link device" }
            )
        }
    }

    fun applyCustomDeviceFunction(
        device: SmartDevice,
        function: com.adamixeraiop.android.eclipsehome.data.model.CustomDeviceFunction
    ) {
        val hId = currentHousehold()?.id ?: return
        val targetValue = function.targetNumericValue ?: device.numericValue
        val updatedTools = if (function.modeOrInput.isNotBlank()) {
            when (device.parsedType) {
                DeviceType.TV -> mapOf("input" to function.modeOrInput)
                DeviceType.AIR_CONDITIONER -> mapOf("mode" to function.modeOrInput)
                DeviceType.THERMOSTAT -> mapOf("hvacMode" to function.modeOrInput)
                DeviceType.LIGHT -> mapOf("colorPreset" to function.modeOrInput)
                DeviceType.SPEAKER -> mapOf("eqMode" to function.modeOrInput)
                DeviceType.FAN_PURIFIER -> mapOf("mode" to function.modeOrInput)
                DeviceType.CAMERA -> mapOf("nightVision" to function.modeOrInput)
                else -> emptyMap()
            }
        } else null

        val mergedTools = updatedTools?.let { device.parsedTools + it } ?: device.parsedTools
        val patchVersion = applyOptimisticPatch(
            deviceId = device.id,
            powerOn = function.targetPowerOn,
            numericValue = targetValue,
            toolsStateJson = DeviceToolsHelper.encodeTools(mergedTools)
        )
        dispatchBluetoothStateIfLinked(device, function.targetPowerOn)
        dispatchLanCommandIfLinked(
            device = device,
            powerOn = function.targetPowerOn,
            numericValue = targetValue,
            tools = mergedTools
        )

        viewModelScope.launch {
            try {
                val res = repository.updateDeviceState(
                    householdId = hId,
                    device = device,
                    powerOn = function.targetPowerOn,
                    numericValue = targetValue,
                    updatedTools = updatedTools
                )
                _feedbackMessage.value = res.fold(
                    onSuccess = { "Ran '${function.name}' on ${device.name}" },
                    onFailure = { it.localizedMessage ?: "Failed to run custom function" }
                )
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun addCustomDeviceFunction(
        device: SmartDevice,
        functionName: String,
        description: String,
        targetPowerOn: Boolean,
        targetNumericValue: Long?,
        modeOrInput: String,
        isPremium: Boolean
    ) {
        if (!isPremium) {
            val msg = "Custom device functions require EclipseHome Premium."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }
        val hId = currentHousehold()?.id ?: return
        val fn = com.adamixeraiop.android.eclipsehome.data.model.CustomDeviceFunction(
            id = "fn_${java.util.UUID.randomUUID().toString().take(8)}",
            name = functionName.trim().ifBlank { "Custom Preset" }.take(36),
            description = description.trim().ifBlank { "Saved device preset" }.take(120),
            targetPowerOn = targetPowerOn,
            targetNumericValue = targetNumericValue,
            modeOrInput = modeOrInput.trim().take(32),
            createdWithUranium = true
        )
        val next = (device.parsedCustomFunctions + fn).takeLast(12)
        viewModelScope.launch {
            val res = repository.updateDeviceCustomFunctions(hId, device, next)
            _feedbackMessage.value = res.fold(
                onSuccess = { "Saved '${fn.name}' to ${device.name}" },
                onFailure = { it.localizedMessage ?: "Failed to save custom function" }
            )
        }
    }

    fun generateCustomDeviceFunctionWithUranium(
        device: SmartDevice,
        goalPrompt: String,
        assistant: SmartHomeAiAssistant,
        isPremium: Boolean
    ) {
        if (!isPremium) {
            val msg = "Custom device functions via Eclipse AI 5 Uranium require EclipseHome Premium."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }
        val cleanGoal = goalPrompt.trim()
        if (cleanGoal.isEmpty()) {
            _feedbackMessage.value = "Describe the custom function for ${device.name} first."
            return
        }
        val hId = currentHousehold()?.id ?: return
        if (_isGeneratingCustomFunction.value) return
        viewModelScope.launch {
            _isGeneratingCustomFunction.value = true
            try {
                val res = assistant.synthesizeCustomDeviceFunction(device, cleanGoal)
                res.fold(
                    onSuccess = { fn ->
                        val next = (device.parsedCustomFunctions + fn).takeLast(12)
                        val saveRes = repository.updateDeviceCustomFunctions(hId, device, next)
                        _feedbackMessage.value = saveRes.fold(
                            onSuccess = { "Added '${fn.name}' to ${device.name} with Eclipse AI 5 Uranium" },
                            onFailure = { it.localizedMessage ?: "Failed to save Uranium custom function" }
                        )
                    },
                    onFailure = { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "Eclipse AI 5 Uranium could not generate function."
                    }
                )
            } finally {
                _isGeneratingCustomFunction.value = false
            }
        }
    }

    fun removeDevice(device: SmartDevice) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            val res = repository.removeDevice(hId, device.id)
            _feedbackMessage.value = res.fold(
                onSuccess = { "${device.name} unlinked" },
                onFailure = { it.localizedMessage ?: "Failed to unlink device" }
            )
        }
    }

    fun addDevice(
        name: String,
        room: String,
        type: DeviceType,
        isPremium: Boolean = false,
        walletState: WalletUiState? = null
    ) {
        linkBluetoothOrManualDevice(
            name = name,
            room = room,
            type = type,
            bluetoothAddress = "",
            connectionKind = "MANUAL",
            isPremium = isPremium,
            walletState = walletState
        )
    }

    fun createRoutine(
        name: String,
        subtitle: String,
        actionsSummary: String,
        actionSpecs: List<com.adamixeraiop.android.eclipsehome.data.model.RoutineActionSpec>,
        walletState: WalletUiState? = null
    ) {
        val household = currentHousehold() ?: return
        val effectiveTier = walletState?.tier ?: EclipseTier.FREE
        val routineCap = when (effectiveTier) {
            EclipseTier.FREE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.FREE_MAX_ROUTINES
            EclipseTier.PREMIUM_LITE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.LITE_MAX_ROUTINES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        if (effectiveTier != EclipseTier.PREMIUM_FULL && effectiveRoutines.value.size >= routineCap) {
            val tierLabel = if (effectiveTier == EclipseTier.PREMIUM_LITE) "Premium-Lite" else "Free"
            val msg = "$tierLabel plan limit reached (up to $routineCap routines). Upgrade to Full Premium for unlimited routines."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }
        viewModelScope.launch {
            val res = repository.createRoutine(
                householdId = household.id,
                memberUids = household.memberUids,
                name = name,
                subtitle = subtitle,
                actionsSummary = actionsSummary,
                actionSpecs = actionSpecs
            )
            _feedbackMessage.value = res.fold(
                onSuccess = { "Routine '$name' created" },
                onFailure = { it.localizedMessage ?: "Failed to create routine" }
            )
        }
    }

    fun saveSmartRoutine(
        routine: SmartRoutine,
        walletState: WalletUiState? = null
    ) {
        val existingIdx = _localSmartRoutines.value.indexOfFirst { it.id == routine.id }
        val isNew = existingIdx < 0
        val effectiveTier = walletState?.tier ?: EclipseTier.FREE
        val routineCap = when (effectiveTier) {
            EclipseTier.FREE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.FREE_MAX_ROUTINES
            EclipseTier.PREMIUM_LITE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.LITE_MAX_ROUTINES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        if (isNew && effectiveTier != EclipseTier.PREMIUM_FULL && smartRoutines.value.size >= routineCap) {
            val tierLabel = if (effectiveTier == EclipseTier.PREMIUM_LITE) "Premium-Lite" else "Free"
            val msg = "$tierLabel plan limit reached (up to $routineCap routines). Upgrade to Full Premium for unlimited routines."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }

        val updatedList = _localSmartRoutines.value.toMutableList().apply {
            if (existingIdx >= 0) this[existingIdx] = routine else add(0, routine)
        }
        _localSmartRoutines.value = updatedList
        LocalRoutineStore.saveRoutines(appContext, currentUserId, updatedList)
        appContext?.let { ctx ->
            RoutineAlarmScheduler.syncAllRoutines(ctx, currentUserId, updatedList)
        }
        _feedbackMessage.value = "Routine '${routine.name}' saved"

        // Sync rich SmartRoutine to Firestore for cross-device availability
        val household = currentHousehold()
        if (household != null && !isDeviceOnlyMode) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.upsertSmartRoutine(household.id, household.memberUids, routine)
            }
        }
        // Mirror device actions to household Firestore/Room routines when present
        val legacySpecs = routine.extractLegacyDeviceSpecs()
        if (isNew && household != null && legacySpecs.isNotEmpty()) {
            viewModelScope.launch {
                val summary = routine.allExecutableActions.take(3).joinToString(" • ") { act ->
                    when (act) {
                        is RoutineAction.ControlDevice -> when {
                            act.tvAppName.isNotBlank() -> "${act.deviceName.take(10)}: ${act.tvAppName}"
                            act.tvKey.isNotBlank() -> "${act.deviceName.take(10)}: ${SamsungTvKey.fromRawOrLabel(act.tvKey)?.label ?: act.tvKey}"
                            else -> "${act.deviceName.take(12)} ${if (act.powerOn) "ON" else "OFF"}"
                        }
                        is RoutineAction.Delay -> "Wait ${act.formattedDuration()}"
                        is RoutineAction.NotifyMembers -> "Notify"
                        is RoutineAction.SpeakOnSpeaker -> "Speak"
                        is RoutineAction.ConfirmToRun -> "Confirm"
                        is RoutineAction.ChangeLocationMode -> "Mode: ${act.mode.name}"
                        is RoutineAction.RunAnotherRoutine -> "Run ${act.targetRoutineName.take(10)}"
                        is RoutineAction.ChangeSecurityMode -> "Security: ${act.mode.name}"
                    }
                }.ifBlank { routine.name }
                repository.createRoutine(
                    householdId = household.id,
                    memberUids = household.memberUids,
                    name = routine.name,
                    subtitle = if (routine.kind == RoutineKind.DAILY) "Daily routine" else "${routine.allExecutableActions.size} action(s)",
                    actionsSummary = summary,
                    actionSpecs = legacySpecs
                )
            }
        }
    }

    fun toggleSmartRoutineEnabled(routineId: String, enabled: Boolean) {
        val current = _localSmartRoutines.value
        val existingIdx = current.indexOfFirst { it.id == routineId }
        val next = if (existingIdx >= 0) {
            current.toMutableList().apply {
                this[existingIdx] = this[existingIdx].copy(enabled = enabled, updatedAtMillis = System.currentTimeMillis())
            }
        } else {
            val fromMerged = smartRoutines.value.firstOrNull { it.id == routineId } ?: return
            listOf(fromMerged.copy(enabled = enabled, updatedAtMillis = System.currentTimeMillis())) + current
        }
        _localSmartRoutines.value = next
        LocalRoutineStore.saveRoutines(appContext, currentUserId, next)
        appContext?.let { ctx ->
            RoutineAlarmScheduler.syncAllRoutines(ctx, currentUserId, next)
        }
        val toggled = next.firstOrNull { it.id == routineId }
        val household = currentHousehold()
        if (toggled != null && household != null && !isDeviceOnlyMode) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.upsertSmartRoutine(household.id, household.memberUids, toggled)
            }
        }
    }

    fun deleteSmartRoutine(routineId: String) {
        val target = smartRoutines.value.firstOrNull { it.id == routineId }
        val next = _localSmartRoutines.value.filterNot { it.id == routineId }
        _localSmartRoutines.value = next
        LocalRoutineStore.saveRoutines(appContext, currentUserId, next)
        appContext?.let { ctx ->
            RoutineAlarmScheduler.syncAllRoutines(ctx, currentUserId, next)
        }
        val hId = currentHousehold()?.id
        if (hId != null) {
            viewModelScope.launch {
                if (!isDeviceOnlyMode) {
                    repository.deleteSmartRoutine(hId, routineId)
                }
                val matchingLegacy = effectiveRoutines.value.firstOrNull {
                    it.id == routineId || (target != null && it.name.equals(target.name, ignoreCase = true))
                }
                if (matchingLegacy != null) {
                    repository.deleteRoutine(hId, matchingLegacy.id)
                }
            }
        }
        _feedbackMessage.value = "Routine deleted"
    }

    fun setLocationMode(mode: HouseholdLocationMode) {
        val prev = _automationState.value
        if (prev.locationMode == mode) return
        val next = prev.copy(locationMode = mode)
        _automationState.value = next
        LocalRoutineStore.saveAutomationState(appContext, currentUserId, next)
        currentHousehold()?.let { h ->
            if (!isDeviceOnlyMode) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.upsertAutomationState(h.id, h.memberUids, next)
                }
            }
        }
        _feedbackMessage.value = "Location mode set to ${mode.name}"
        smartRoutines.value
            .filter { RoutineTriggerMatcher.matchesLocationMode(it, mode) }
            .forEach { runSmartRoutine(it) }
    }

    fun setSecurityMode(mode: HouseholdSecurityMode) {
        val prev = _automationState.value
        if (prev.securityMode == mode) return
        val next = prev.copy(securityMode = mode)
        _automationState.value = next
        LocalRoutineStore.saveAutomationState(appContext, currentUserId, next)
        currentHousehold()?.let { h ->
            if (!isDeviceOnlyMode) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.upsertAutomationState(h.id, h.memberUids, next)
                }
            }
        }
        _feedbackMessage.value = "Home Monitor set to ${mode.name}"
        smartRoutines.value
            .filter { RoutineTriggerMatcher.matchesSecurityMode(it, mode) }
            .forEach { runSmartRoutine(it) }
    }

    fun setWeatherCondition(weather: WeatherConditionType) {
        val prev = _automationState.value
        if (prev.weather == weather) return
        val next = prev.copy(weather = weather)
        _automationState.value = next
        LocalRoutineStore.saveAutomationState(appContext, currentUserId, next)
        currentHousehold()?.let { h ->
            if (!isDeviceOnlyMode) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.upsertAutomationState(h.id, h.memberUids, next)
                }
            }
        }
        smartRoutines.value
            .filter { RoutineTriggerMatcher.matchesWeather(it, weather) }
            .forEach { runSmartRoutine(it) }
    }

    fun resolveRoutineConfirmation(approved: Boolean) {
        pendingConfirmationDeferred?.complete(approved)
        pendingConfirmationDeferred = null
        _pendingRoutineConfirmation.value = null
    }

    private fun evaluateScheduledRoutinesNow() {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val calDow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun, 2=Mon .. 7=Sat
        val isoDow = if (calDow == Calendar.SUNDAY) 7 else calDow - 1
        val minuteStamp = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}-$hour:$minute"

        smartRoutines.value.forEach { routine ->
            val matchedActions = RoutineTriggerMatcher.matchesTime(routine, hour, minute, isoDow)
            if (!matchedActions.isNullOrEmpty()) {
                val key = "${routine.id}@$minuteStamp"
                if (firedTimeSlotKeys.add(key)) {
                    if (firedTimeSlotKeys.size > 200) {
                        firedTimeSlotKeys.remove(firedTimeSlotKeys.first())
                    }
                    runSmartRoutine(routine, explicitActions = matchedActions)
                }
            }
        }
    }

    private fun evaluateDeviceStatusRoutines(
        deviceId: String,
        newPowerOn: Boolean,
        newNumericValue: Long,
        visitedRoutineIds: Set<String> = emptySet()
    ) {
        smartRoutines.value
            .filter { it.id !in visitedRoutineIds && RoutineTriggerMatcher.matchesDeviceChange(it, deviceId, newPowerOn, newNumericValue) }
            .forEach { routine ->
                runSmartRoutine(routine, visitedIds = visitedRoutineIds + routine.id)
            }
    }

    fun runSmartRoutine(
        routine: SmartRoutine,
        explicitActions: List<RoutineAction>? = null,
        visitedIds: Set<String> = emptySet()
    ) {
        if (routine.id in visitedIds && visitedIds.size > 4) return
        val actionsToRun = explicitActions ?: routine.allExecutableActions
        if (actionsToRun.isEmpty()) {
            _feedbackMessage.value = "Routine '${routine.name}' has no actions configured."
            return
        }

        viewModelScope.launch {
            val visited = visitedIds + routine.id
            val total = actionsToRun.size
            var executedCount = 0
            try {
                for ((idx, action) in actionsToRun.withIndex()) {
                    val stepNum = idx + 1
                    when (action) {
                        is RoutineAction.ControlDevice -> {
                            val dev = effectiveDevices.value.firstOrNull { it.id == action.deviceId }
                            if (dev != null) {
                                val targetVal = action.numericValue ?: dev.numericValue
                                val proto = LanProtocol.fromId(dev.parsedTools["lanProtocol"])
                                val isSamsungTv = proto == LanProtocol.SAMSUNG_TIZEN && dev.isIpLinked
                                val ctx = appContext
                                val actionDesc = when {
                                    action.tvAppName.isNotBlank() -> "${dev.name} → Launch ${action.tvAppName}"
                                    action.tvKey.isNotBlank() -> "${dev.name} → ${SamsungTvKey.fromRawOrLabel(action.tvKey)?.label ?: action.tvKey}"
                                    else -> "${dev.name} → ${if (action.powerOn) "ON" else "OFF"}"
                                }
                                _routineProgress.value = RoutineExecutionProgress(
                                    routineId = routine.id,
                                    routineName = routine.name,
                                    stepDescription = actionDesc,
                                    stepIndex = stepNum,
                                    totalSteps = total
                                )
                                val nextPower = if (action.tvAppId.isNotBlank() || action.tvKey.isNotBlank()) true else action.powerOn
                                val patchVersion = applyOptimisticPatch(
                                    deviceId = dev.id,
                                    powerOn = nextPower,
                                    numericValue = targetVal
                                )
                                if (isSamsungTv && ctx != null) {
                                    val mac = dev.parsedTools["macAddress"].orEmpty().trim()
                                    val tvRes = when {
                                        action.tvAppId.isNotBlank() -> SamsungTizenTvClient.launchApp(
                                            context = ctx,
                                            ip = dev.ipAddress,
                                            port = dev.ipPort,
                                            appId = action.tvAppId,
                                            appLabel = action.tvAppName.ifBlank { SamsungTvApp.fromAppId(action.tvAppId)?.label ?: "App" },
                                            macAddress = mac,
                                            wakeIfOff = action.wakeIfOff,
                                            onProgress = { msg ->
                                                _routineProgress.value = RoutineExecutionProgress(
                                                    routineId = routine.id,
                                                    routineName = routine.name,
                                                    stepDescription = msg,
                                                    stepIndex = stepNum,
                                                    totalSteps = total
                                                )
                                                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (dev.id to msg)
                                            }
                                        )
                                        action.tvKey.isNotBlank() -> {
                                            val key = SamsungTvKey.fromRawOrLabel(action.tvKey) ?: SamsungTvKey.HOME
                                            SamsungTizenTvClient.sendRemoteKey(
                                                context = ctx,
                                                ip = dev.ipAddress,
                                                port = dev.ipPort,
                                                key = key,
                                                macAddress = mac,
                                                wakeIfOff = action.wakeIfOff,
                                                onProgress = { msg ->
                                                    _routineProgress.value = RoutineExecutionProgress(
                                                        routineId = routine.id,
                                                        routineName = routine.name,
                                                        stepDescription = msg,
                                                        stepIndex = stepNum,
                                                        totalSteps = total
                                                    )
                                                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (dev.id to msg)
                                                }
                                            )
                                        }
                                        else -> SamsungTizenTvClient.sendPowerCommand(
                                            context = ctx,
                                            ip = dev.ipAddress,
                                            port = dev.ipPort,
                                            powerOn = action.powerOn,
                                            macAddress = mac,
                                            onProgress = { msg ->
                                                _routineProgress.value = RoutineExecutionProgress(
                                                    routineId = routine.id,
                                                    routineName = routine.name,
                                                    stepDescription = msg,
                                                    stepIndex = stepNum,
                                                    totalSteps = total
                                                )
                                                _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (dev.id to msg)
                                            }
                                        )
                                    }
                                    _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (dev.id to tvRes.statusLabel)
                                    delay(300L)
                                } else {
                                    dispatchHardwareCommand(dev, action.powerOn, targetVal, dev.parsedTools)
                                }
                                try {
                                    val hId = resolveActiveHousehold()?.id
                                    if (hId != null) {
                                        repository.updateDeviceState(hId, dev, nextPower, targetVal)
                                    }
                                } finally {
                                    clearOptimisticPatch(dev.id, patchVersion)
                                }
                                executedCount++
                            }
                        }

                        is RoutineAction.Delay -> {
                            var remainingSec = action.totalSeconds
                            while (remainingSec > 0L) {
                                val h = remainingSec / 3600L
                                val m = (remainingSec % 3600L) / 60L
                                val s = remainingSec % 60L
                                _routineProgress.value = RoutineExecutionProgress(
                                    routineId = routine.id,
                                    routineName = routine.name,
                                    stepDescription = String.format(java.util.Locale.US, "Waiting %02d:%02d:%02d…", h, m, s),
                                    stepIndex = stepNum,
                                    totalSteps = total
                                )
                                delay(1_000L)
                                remainingSec--
                            }
                            executedCount++
                        }

                        is RoutineAction.NotifyMembers -> {
                            _routineProgress.value = RoutineExecutionProgress(
                                routineId = routine.id,
                                routineName = routine.name,
                                stepDescription = "Sending notification…",
                                stepIndex = stepNum,
                                totalSteps = total
                            )
                            val recipients = if (action.targetMembers.isEmpty()) "All members" else action.targetMembers.joinToString(", ")
                            val camNote = if (action.attachCameraName.isNotBlank()) " [Camera: ${action.attachCameraName}]" else ""
                            appContext?.let { ctx ->
                                RoutineNotificationAndSpeechHelper.postRoutineNotification(
                                    context = ctx,
                                    title = routine.name,
                                    message = action.message + camNote,
                                    recipientsSummary = recipients
                                )
                            }
                            _feedbackMessage.value = "${routine.name}: ${action.message}"
                            executedCount++
                        }

                        is RoutineAction.SpeakOnSpeaker -> {
                            _routineProgress.value = RoutineExecutionProgress(
                                routineId = routine.id,
                                routineName = routine.name,
                                stepDescription = "Speaking message…",
                                stepIndex = stepNum,
                                totalSteps = total
                            )
                            appContext?.let { ctx ->
                                RoutineNotificationAndSpeechHelper.speakAnnouncement(ctx, action.message)
                            }
                            executedCount++
                        }

                        is RoutineAction.ConfirmToRun -> {
                            _routineProgress.value = RoutineExecutionProgress(
                                routineId = routine.id,
                                routineName = routine.name,
                                stepDescription = "Waiting for confirmation…",
                                stepIndex = stepNum,
                                totalSteps = total
                            )
                            val deferred = CompletableDeferred<Boolean>()
                            pendingConfirmationDeferred?.cancel()
                            pendingConfirmationDeferred = deferred
                            _pendingRoutineConfirmation.value = PendingRoutineConfirmation(
                                routineId = routine.id,
                                routineName = routine.name,
                                promptMessage = action.promptMessage.ifBlank {
                                    "Run the remaining actions in '${routine.name}'?"
                                }
                            )
                            val approved = try {
                                deferred.await()
                            } catch (_: CancellationException) {
                                false
                            }
                            if (!approved) {
                                _feedbackMessage.value = "Routine '${routine.name}' cancelled"
                                return@launch
                            }
                            executedCount++
                        }

                        is RoutineAction.ChangeLocationMode -> {
                            _routineProgress.value = RoutineExecutionProgress(
                                routineId = routine.id,
                                routineName = routine.name,
                                stepDescription = "Mode → ${action.mode.name}",
                                stepIndex = stepNum,
                                totalSteps = total
                            )
                            val next = _automationState.value.copy(locationMode = action.mode)
                            _automationState.value = next
                            LocalRoutineStore.saveAutomationState(appContext, currentUserId, next)
                            executedCount++
                        }

                        is RoutineAction.ChangeSecurityMode -> {
                            _routineProgress.value = RoutineExecutionProgress(
                                routineId = routine.id,
                                routineName = routine.name,
                                stepDescription = "Home Monitor → ${action.mode.name}",
                                stepIndex = stepNum,
                                totalSteps = total
                            )
                            val next = _automationState.value.copy(securityMode = action.mode)
                            _automationState.value = next
                            LocalRoutineStore.saveAutomationState(appContext, currentUserId, next)
                            executedCount++
                        }

                        is RoutineAction.RunAnotherRoutine -> {
                            val chained = smartRoutines.value.firstOrNull { it.id == action.targetRoutineId }
                            if (chained != null && chained.id !in visited) {
                                _routineProgress.value = RoutineExecutionProgress(
                                    routineId = routine.id,
                                    routineName = routine.name,
                                    stepDescription = "Running '${chained.name}'…",
                                    stepIndex = stepNum,
                                    totalSteps = total
                                )
                                runSmartRoutine(chained, visitedIds = visited)
                                executedCount++
                            }
                        }
                    }
                }
                val completedSummary = "Completed ($executedCount step(s))"
                val completedAt = System.currentTimeMillis()
                val currentLocal = _localSmartRoutines.value
                val idx = currentLocal.indexOfFirst { it.id == routine.id }
                if (idx >= 0) {
                    val updatedRoutine = currentLocal[idx].copy(
                        lastRunAtMillis = completedAt,
                        lastRunSummary = completedSummary,
                        updatedAtMillis = completedAt
                    )
                    val nextList = currentLocal.toMutableList().apply { this[idx] = updatedRoutine }
                    _localSmartRoutines.value = nextList
                    LocalRoutineStore.saveRoutines(appContext, currentUserId, nextList)
                    appContext?.let { ctx ->
                        RoutineAlarmScheduler.scheduleSingleRoutine(ctx, currentUserId, updatedRoutine, completedAt)
                    }
                    currentHousehold()?.let { h ->
                        if (!isDeviceOnlyMode) {
                            repository.upsertSmartRoutine(h.id, h.memberUids, updatedRoutine)
                        }
                    }
                }
                _feedbackMessage.value = "Routine '${routine.name}' completed ($executedCount step(s))"
            } finally {
                if (_routineProgress.value?.routineId == routine.id) {
                    _routineProgress.value = null
                }
            }
        }
    }

    fun runRoutine(routine: HomeRoutine) {
        val matched = smartRoutines.value.firstOrNull {
            it.id == routine.id || it.name.equals(routine.name, ignoreCase = true)
        } ?: LocalRoutineStore.fromLegacyHomeRoutine(routine, effectiveDevices.value)
        runSmartRoutine(matched)
    }

    fun updateSensorReading(sensor: HomeSensor, newReading: Double) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            val res = repository.updateSensorReading(
                householdId = hId,
                sensor = sensor,
                newReading = newReading,
                rules = effectiveRules.value,
                devices = effectiveDevices.value
            )
            res.onSuccess { triggered ->
                if (triggered.isNotEmpty()) {
                    _feedbackMessage.value = "Automation triggered: ${triggered.joinToString(", ")}"
                }
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Failed to update sensor"
            }
        }
    }

    fun toggleRule(rule: AutomationRule) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            val res = repository.toggleRuleEnabled(hId, rule.id, !rule.enabled)
            res.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Failed to toggle rule"
            }
        }
    }

    fun createRule(
        name: String,
        sensor: HomeSensor,
        operator: RuleOperator,
        threshold: Double,
        device: SmartDevice,
        targetPowerOn: Boolean,
        targetValue: Long,
        walletState: WalletUiState? = null
    ) {
        val household = currentHousehold() ?: return
        val effectiveTier = walletState?.tier ?: EclipseTier.FREE
        val ruleCap = when (effectiveTier) {
            EclipseTier.FREE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.FREE_MAX_RULES
            EclipseTier.PREMIUM_LITE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.LITE_MAX_RULES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        if (effectiveTier != EclipseTier.PREMIUM_FULL && effectiveRules.value.size >= ruleCap) {
            val tierLabel = if (effectiveTier == EclipseTier.PREMIUM_LITE) "Premium-Lite" else "Free"
            val msg = "$tierLabel plan limit reached (up to $ruleCap automation rules). Upgrade to Full Premium for unlimited rules."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }
        viewModelScope.launch {
            val res = repository.createAutomationRule(
                householdId = household.id,
                memberUids = household.memberUids,
                name = name,
                sensor = sensor,
                operator = operator,
                threshold = threshold,
                device = device,
                targetPowerOn = targetPowerOn,
                targetValue = targetValue
            )
            _feedbackMessage.value = res.fold(
                onSuccess = { "Rule '$name' created" },
                onFailure = { it.localizedMessage ?: "Failed to create rule" }
            )
        }
    }

    fun clearAdminInviteEmailError() {
        _adminInviteEmailError.value = null
    }

    fun consumePendingEmailDispatch() {
        _pendingEmailDispatch.value = null
    }

    suspend fun markOfflineBeforeSignOut() {
        if (!isDeviceOnlyMode && currentUserEmail.isNotBlank() && repository.isCurrentSignedInUser(currentUserId)) {
            repository.upsertUserDirectoryPresence(
                uid = currentUserId,
                email = currentUserEmail,
                displayName = currentUserName,
                online = false
            )
        }
    }

    fun openInvitationFromDeepLink(inviteId: String) {
        if (isDeviceOnlyMode || inviteId.isBlank()) return
        viewModelScope.launch {
            val res = repository.fetchInvitationById(inviteId)
            res.fold(
                onSuccess = { invite ->
                    when {
                        invite == null -> _feedbackMessage.value = "Invitation link not found or expired."
                        invite.inviteeUid != currentUserId &&
                            invite.inviteeEmail.lowercase() != currentUserEmail.trim().lowercase() ->
                            _feedbackMessage.value = "This invitation belongs to ${invite.inviteeEmail}."
                        invite.parsedStatus == InvitationStatus.ACCEPTED ->
                            _feedbackMessage.value = "You already accepted this admin invitation."
                        invite.parsedStatus == InvitationStatus.REFUSED ->
                            _feedbackMessage.value = "You previously declined this admin invitation."
                        else -> _deepLinkInvitation.value = invite
                    }
                },
                onFailure = {
                    _feedbackMessage.value = it.localizedMessage ?: "Could not open invitation link."
                }
            )
        }
    }

    fun respondToIncomingInvitation(invitation: AdminInvitation, accept: Boolean) {
        if (_isRespondingToInvite.value) return
        viewModelScope.launch {
            _isRespondingToInvite.value = true
            try {
                val res = repository.respondToInvitation(invitation, accept)
                res.fold(
                    onSuccess = { joinedHousehold ->
                        if (_deepLinkInvitation.value?.id == invitation.id) {
                            _deepLinkInvitation.value = null
                        }
                        if (accept && joinedHousehold != null) {
                            _householdState.value = UiState.Success(joinedHousehold)
                            _feedbackMessage.value = "Joined ${joinedHousehold.name} as admin!"
                        } else if (!accept) {
                            _feedbackMessage.value = "Admin invitation declined."
                        }
                    },
                    onFailure = {
                        _feedbackMessage.value = it.localizedMessage ?: "Could not respond to invitation."
                    }
                )
            } finally {
                _isRespondingToInvite.value = false
            }
        }
    }

    fun dismissRefusedInvitationPopup(invitation: AdminInvitation) {
        viewModelScope.launch {
            repository.acknowledgeRefusedInvitation(invitation.id)
        }
    }

    fun addAdminContact(
        displayName: String,
        email: String,
        phone: String,
        roleLabel: String,
        isPremium: Boolean = false,
        walletState: WalletUiState? = null
    ) {
        val household = currentHousehold() ?: return
        if (isDeviceOnlyMode) {
            _feedbackMessage.value = "Sign in with Google to verify and invite an admin."
            return
        }
        val effectiveTier = walletState?.tier ?: if (isPremium) EclipseTier.PREMIUM_FULL else EclipseTier.FREE
        val adminCap = when (effectiveTier) {
            EclipseTier.FREE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.FREE_MAX_ADMINS
            EclipseTier.PREMIUM_LITE -> com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits.LITE_MAX_ADMINS
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        if (effectiveTier != EclipseTier.PREMIUM_FULL && effectiveAdmins.value.size >= adminCap) {
            val tierLabel = if (effectiveTier == EclipseTier.PREMIUM_LITE) "Premium-Lite" else "Free"
            val msg = "$tierLabel plan limit reached (up to $adminCap admins). Upgrade to EclipseHome Premium for unlimited admins."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }
        viewModelScope.launch {
            _isCheckingInviteAccount.value = true
            _adminInviteEmailError.value = null
            try {
                val res = repository.sendAdminInvitation(
                    household = household,
                    inviterEmail = currentUserEmail,
                    inviterName = currentUserName,
                    displayName = displayName,
                    inviteeEmail = email,
                    phone = phone,
                    roleLabel = roleLabel
                )
                res.fold(
                    onSuccess = { outcome ->
                        when (outcome) {
                            is InviteAdminOutcome.AccountNotFound -> {
                                _adminInviteEmailError.value = "The account doesn't exist"
                            }
                            is InviteAdminOutcome.SelfInviteNotAllowed -> {
                                _adminInviteEmailError.value = "You cannot invite your own account"
                            }
                            is InviteAdminOutcome.AlreadyAdmin -> {
                                _adminInviteSuccessTick.value += 1
                                _feedbackMessage.value = "This Google account is already a household admin."
                            }
                            is InviteAdminOutcome.SentInApp -> {
                                _adminInviteSuccessTick.value += 1
                                _feedbackMessage.value =
                                    "${outcome.invitation.inviteeEmail} is online — invitation prompt sent in-app!"
                            }
                            is InviteAdminOutcome.NeedsEmailDispatch -> {
                                _adminInviteSuccessTick.value += 1
                                _pendingEmailDispatch.value = outcome.invitation
                                _feedbackMessage.value =
                                    "${outcome.invitation.inviteeEmail} is offline — sending email invitation..."
                            }
                        }
                    },
                    onFailure = {
                        _feedbackMessage.value = it.localizedMessage ?: "Failed to verify admin account"
                    }
                )
            } finally {
                _isCheckingInviteAccount.value = false
            }
        }
    }

    fun removeAdmin(admin: AdminContact) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            val res = repository.removeAdminContact(hId, admin.id)
            _feedbackMessage.value = res.fold(
                onSuccess = { "${admin.displayName} removed from admins" },
                onFailure = { it.localizedMessage ?: "Failed to remove admin" }
            )
        }
    }

    fun broadcastOnlineSos(
        location: CapturedLocation?,
        customMessage: String,
        channel: DeliveryChannel = DeliveryChannel.IN_APP
    ) {
        val household = currentHousehold() ?: run {
            _feedbackMessage.value = "Household not synced yet; use Offline SMS."
            return
        }
        val effectiveChannel = if (isDeviceOnlyMode) DeliveryChannel.SMS else channel
        viewModelScope.launch {
            val res = repository.sendEmergencyAlert(
                household = household,
                senderName = currentUserName.ifBlank { if (isDeviceOnlyMode) "Guest User" else "Home Member" },
                senderEmail = currentUserEmail,
                latitude = location?.latitude ?: 0.0,
                longitude = location?.longitude ?: 0.0,
                accuracyMeters = location?.accuracyMeters ?: 0.0,
                message = customMessage.ifBlank { "Emergency SOS alert triggered!" },
                channel = effectiveChannel
            )
            _feedbackMessage.value = res.fold(
                onSuccess = {
                    if (isDeviceOnlyMode) {
                        "Emergency SOS SMS logged locally!"
                    } else {
                        "Emergency SOS alert shared with online admins!"
                    }
                },
                onFailure = { it.localizedMessage ?: "Failed to send SOS alert" }
            )
        }
    }

    fun acknowledgeAlert(alert: EmergencyAlert) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            val res = repository.acknowledgeAlert(
                householdId = hId,
                alertId = alert.id,
                acknowledgedByName = currentUserName.ifBlank { currentUserEmail.ifBlank { "Admin" } }
            )
            res.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Failed to acknowledge alert"
            }
        }
    }

    suspend fun resolveAdminPhonesOfflineSafe(): List<String> {
        val livePhones = effectiveAdmins.value.map { it.phone }.filter { it.isNotBlank() }
        if (livePhones.isNotEmpty()) return livePhones.distinct()
        return repository.getCachedAdminPhonesOnce(currentUserId).distinct()
    }

    fun upsertLostDeviceState(
        deviceId: String,
        deviceName: String,
        isHostDevice: Boolean,
        location: CapturedLocation?,
        batteryPercent: Int,
        deviceAdminEnabled: Boolean,
        lostModeActive: Boolean,
        lostMessage: String,
        ringing: Boolean
    ) {
        val household = currentHousehold() ?: return
        if (isDeviceOnlyMode) {
            _feedbackMessage.value = "Sign in with Google to enable remote Find & Locate."
            return
        }
        viewModelScope.launch {
            val res = repository.upsertLostDeviceState(
                household = household,
                deviceId = deviceId,
                deviceName = deviceName,
                ownerEmail = currentUserEmail,
                isHostDevice = isHostDevice,
                latitude = location?.latitude ?: 0.0,
                longitude = location?.longitude ?: 0.0,
                accuracyMeters = location?.accuracyMeters ?: 0.0,
                batteryPercent = batteryPercent,
                deviceAdminEnabled = deviceAdminEnabled,
                lostModeActive = lostModeActive,
                lostMessage = lostMessage,
                ringing = ringing
            )
            res.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Could not sync device location."
            }
        }
    }

    fun issueLostDeviceCommand(
        device: LostDeviceRecord,
        command: LostDeviceCommand,
        lostMessage: String = ""
    ) {
        val hId = currentHousehold()?.id ?: return
        if (isDeviceOnlyMode) return
        viewModelScope.launch {
            val res = repository.issueLostDeviceCommand(
                householdId = hId,
                deviceId = device.id,
                command = command,
                requestedByName = currentUserName.ifBlank { currentUserEmail.ifBlank { "Admin" } },
                lostMessage = lostMessage
            )
            _feedbackMessage.value = res.fold(
                onSuccess = {
                    when (command) {
                        LostDeviceCommand.RING -> "Ring signal sent to ${device.deviceName}"
                        LostDeviceCommand.STOP_RING -> "Stopped ring on ${device.deviceName}"
                        LostDeviceCommand.LOCK -> "Device Admin lock command sent to ${device.deviceName}"
                        LostDeviceCommand.LOST_MODE -> "Lost Mode activated on ${device.deviceName}"
                        LostDeviceCommand.PING -> "Location ping sent to ${device.deviceName}"
                        LostDeviceCommand.NONE -> "Command cleared"
                    }
                },
                onFailure = { it.localizedMessage ?: "Failed to send command to ${device.deviceName}" }
            )
        }
    }

    fun acknowledgeLostDeviceCommand(
        deviceId: String,
        ringing: Boolean? = null,
        lostModeActive: Boolean? = null
    ) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            repository.acknowledgeLostDeviceCommand(hId, deviceId, ringing, lostModeActive)
        }
    }

    private fun <T> unwrapFirestoreError(label: String, error: Throwable): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        return UiState.Error(rootError.message ?: "Failed to observe $label")
    }

    private companion object {
        const val TAG = "SmartHomeVM"
    }
}
