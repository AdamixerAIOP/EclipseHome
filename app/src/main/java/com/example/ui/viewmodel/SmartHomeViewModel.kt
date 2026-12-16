package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CapturedLocation
import com.example.core.ConnectivityObserver
import com.example.core.LanDeviceClient
import com.example.data.ai.SmartHomeAiAssistant
import com.example.data.local.CacheMetaEntity
import com.example.data.model.AdminContact
import com.example.data.model.AdminInvitation
import com.example.data.model.AutomationRule
import com.example.data.model.DeliveryChannel
import com.example.data.model.DeviceToolsHelper
import com.example.data.model.DeviceType
import com.example.data.model.EclipseTier
import com.example.data.model.EcosystemDeviceTemplate
import com.example.data.model.EmergencyAlert
import com.example.data.model.HomeRoutine
import com.example.data.model.HomeSensor
import com.example.data.model.Household
import com.example.data.model.InvitationStatus
import com.example.data.model.LostDeviceCommand
import com.example.data.model.LostDeviceRecord
import com.example.data.model.RuleOperator
import com.example.data.model.SmartDevice
import com.example.data.model.TrustedEcosystem
import com.example.data.model.UiState
import com.example.data.model.WalletUiState
import com.example.data.remote.InviteAdminOutcome
import com.example.data.remote.SmartHomeRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
                if (!isDeviceOnlyMode && currentUserEmail.isNotBlank()) {
                    repository.upsertUserDirectoryPresence(
                        uid = currentUserId,
                        email = currentUserEmail,
                        displayName = currentUserName,
                        online = online
                    )
                }
                if (online) {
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
                    if (isOnline.value) {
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

    private fun dispatchBluetoothStateIfLinked(device: SmartDevice, powerOn: Boolean) {
        val ctx = appContext ?: return
        if (device.isBluetoothLinked) {
            com.example.core.BluetoothDeviceManager.sendBestEffortGattState(
                ctx,
                device.bluetoothAddress,
                powerOn
            )
        }
    }

    fun toggleDevice(device: SmartDevice) {
        val newPower = !device.powerOn
        val patchVersion = applyOptimisticPatch(deviceId = device.id, powerOn = newPower)
        dispatchBluetoothStateIfLinked(device, newPower)
        dispatchLanCommandIfLinked(device, newPower, device.numericValue, device.parsedTools)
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
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
        }
    }

    fun setDeviceNumericValue(device: SmartDevice, value: Long) {
        val patchVersion = applyOptimisticPatch(deviceId = device.id, numericValue = value)
        dispatchLanCommandIfLinked(device, device.powerOn, value, device.parsedTools)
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
        dispatchBluetoothStateIfLinked(device, powerOn)
        dispatchLanCommandIfLinked(device, powerOn, numericValue, mergedTools)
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
            } finally {
                clearOptimisticPatch(device.id, patchVersion)
            }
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

    fun testDeviceLan(device: SmartDevice) {
        if (!device.isIpLinked) return
        viewModelScope.launch {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Probing ${device.endpointLabel}…")
            val probe = LanDeviceClient.testReachability(device.ipAddress, device.ipPort)
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to probe.statusLabel)
        }
    }

    private fun dispatchLanCommandIfLinked(
        device: SmartDevice,
        powerOn: Boolean,
        numericValue: Long,
        tools: Map<String, String>
    ) {
        if (!device.isIpLinked) return
        viewModelScope.launch {
            _lanStatusByDeviceId.value = _lanStatusByDeviceId.value + (device.id to "Sending LAN HTTP…")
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
            EclipseTier.FREE -> com.example.data.model.EclipsePlanLimits.FREE_MAX_DEVICES
            EclipseTier.PREMIUM_LITE -> com.example.data.model.EclipsePlanLimits.LITE_MAX_DEVICES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }
        val sensorCap = when (effectiveTier) {
            EclipseTier.FREE -> com.example.data.model.EclipsePlanLimits.FREE_MAX_SENSORS
            EclipseTier.PREMIUM_LITE -> com.example.data.model.EclipsePlanLimits.LITE_MAX_SENSORS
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
        function: com.example.data.model.CustomDeviceFunction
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
        val fn = com.example.data.model.CustomDeviceFunction(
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

    fun importDevicesFromEcosystem(
        ecosystem: TrustedEcosystem,
        templates: List<EcosystemDeviceTemplate>,
        isPremium: Boolean,
        isInstalled: Boolean = true,
        isLinked: Boolean = true
    ) {
        if (!isPremium) {
            val msg = "Importing devices from ${ecosystem.displayName} requires EclipseHome Premium."
            _feedbackMessage.value = msg
            _upgradePromptEvent.value = msg
            return
        }
        if (!isInstalled) {
            _feedbackMessage.value = "${ecosystem.displayName} is not installed on this device. Install it first to import devices."
            return
        }
        if (!isLinked) {
            _feedbackMessage.value = "Link ${ecosystem.displayName} first before importing its devices."
            return
        }
        val household = currentHousehold() ?: return
        if (templates.isEmpty()) return
        viewModelScope.launch {
            val res = repository.importEcosystemDevices(
                householdId = household.id,
                memberUids = household.memberUids,
                templates = templates
            )
            _feedbackMessage.value = res.fold(
                onSuccess = { count -> "Imported $count device(s) from ${ecosystem.displayName}!" },
                onFailure = { it.localizedMessage ?: "Failed to import devices from ${ecosystem.displayName}" }
            )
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
        actionSpecs: List<com.example.data.model.RoutineActionSpec>,
        walletState: WalletUiState? = null
    ) {
        val household = currentHousehold() ?: return
        val effectiveTier = walletState?.tier ?: EclipseTier.FREE
        val routineCap = when (effectiveTier) {
            EclipseTier.FREE -> com.example.data.model.EclipsePlanLimits.FREE_MAX_ROUTINES
            EclipseTier.PREMIUM_LITE -> com.example.data.model.EclipsePlanLimits.LITE_MAX_ROUTINES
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

    fun runRoutine(routine: HomeRoutine) {
        val hId = currentHousehold()?.id ?: return
        viewModelScope.launch {
            val res = repository.runRoutine(hId, routine, effectiveDevices.value)
            _feedbackMessage.value = res.fold(
                onSuccess = { count -> "Routine '${routine.name}' ran ($count devices updated)" },
                onFailure = { it.localizedMessage ?: "Failed to run routine" }
            )
        }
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
            EclipseTier.FREE -> com.example.data.model.EclipsePlanLimits.FREE_MAX_RULES
            EclipseTier.PREMIUM_LITE -> com.example.data.model.EclipsePlanLimits.LITE_MAX_RULES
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
        if (!isDeviceOnlyMode && currentUserEmail.isNotBlank()) {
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
            EclipseTier.FREE -> com.example.data.model.EclipsePlanLimits.FREE_MAX_ADMINS
            EclipseTier.PREMIUM_LITE -> com.example.data.model.EclipsePlanLimits.LITE_MAX_ADMINS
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
