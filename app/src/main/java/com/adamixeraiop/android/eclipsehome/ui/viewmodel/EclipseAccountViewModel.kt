package com.adamixeraiop.android.eclipsehome.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.adamixeraiop.android.eclipsehome.core.AppCheckStatus
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.core.LauncherIconManager
import com.adamixeraiop.android.eclipsehome.core.TrustedAppChecker
import com.adamixeraiop.android.eclipsehome.core.VectorEmblemMotif
import com.adamixeraiop.android.eclipsehome.core.VectorEmblemPalette
import com.adamixeraiop.android.eclipsehome.core.VectorEmblemRenderer
import com.adamixeraiop.android.eclipsehome.core.VectorEmblemSpec
import com.adamixeraiop.android.eclipsehome.core.getAppCheckStatus
import com.adamixeraiop.android.eclipsehome.data.ai.UraniumMediaEngine
import com.adamixeraiop.android.eclipsehome.data.local.CachedActivityLogEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedAiThreadEntity
import com.adamixeraiop.android.eclipsehome.data.model.AiSkill
import com.adamixeraiop.android.eclipsehome.data.model.AnimationStyleSetting
import com.adamixeraiop.android.eclipsehome.data.model.BugReportDoc
import com.adamixeraiop.android.eclipsehome.data.model.CloudSyncUiState
import com.adamixeraiop.android.eclipsehome.data.model.CustomThemePreset
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationQuote
import com.adamixeraiop.android.eclipsehome.data.model.GiftType
import com.adamixeraiop.android.eclipsehome.data.model.LauncherLogoPreset
import com.adamixeraiop.android.eclipsehome.data.model.LinkedEcosystemDoc
import com.adamixeraiop.android.eclipsehome.data.model.ReceivedGiftNotification
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.TrustedEcosystem
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.adamixeraiop.android.eclipsehome.data.remote.EclipseCloudRepository
import com.adamixeraiop.android.eclipsehome.data.remote.SmartHomeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GeneratedAiSvgLogoState(
    val title: String,
    val rationale: String,
    val svgMarkup: String,
    val bitmap: Bitmap,
    val svgFilePath: String?,
    val pngFilePath: String?
)

class EclipseAccountViewModel(
    private val appContext: Context,
    private val walletStore: EncryptedWalletStore,
    private val cloudRepository: EclipseCloudRepository,
    private val mediaEngine: UraniumMediaEngine,
    private val currentUserId: String,
    initialUserEmail: String,
    initialEmailVerified: Boolean
) : ViewModel() {

    private var activeUserEmail: String = initialUserEmail.trim().ifBlank {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) "" else cloudRepository.currentSignedInEmailOrEmpty()
    }
    private var activeEmailVerified: Boolean = initialEmailVerified

    private val _resolvedUserEmail = MutableStateFlow(activeUserEmail)
    val resolvedUserEmail: StateFlow<String> = _resolvedUserEmail.asStateFlow()

    val walletState: StateFlow<WalletUiState> = walletStore.walletState

    private val localPrefWriteSeq = java.util.concurrent.atomic.AtomicLong(0L)
    private val inFlightPrefSaves = java.util.concurrent.atomic.AtomicInteger(0)

    private val _preferences = MutableStateFlow(cloudRepository.loadLocalPreferences(currentUserId))
    val preferences: StateFlow<UserPreferencesDoc> = _preferences.asStateFlow()

    val aiThreads: StateFlow<List<CachedAiThreadEntity>> =
        cloudRepository.observeAiThreads(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activityLogs: StateFlow<List<CachedActivityLogEntity>> =
        cloudRepository.observeActivityLogs(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val linkedEcosystems: StateFlow<List<LinkedEcosystemDoc>> =
        cloudRepository.observeLinkedEcosystems(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isGeneratingLogo = MutableStateFlow(false)
    val isGeneratingLogo: StateFlow<Boolean> = _isGeneratingLogo.asStateFlow()

    private val _logoErrorMessage = MutableStateFlow<String?>(null)
    val logoErrorMessage: StateFlow<String?> = _logoErrorMessage.asStateFlow()

    private val _isGeneratingAiSvg = MutableStateFlow(false)
    val isGeneratingAiSvg: StateFlow<Boolean> = _isGeneratingAiSvg.asStateFlow()

    private val _aiSvgProgressText = MutableStateFlow<String?>(null)
    val aiSvgProgressText: StateFlow<String?> = _aiSvgProgressText.asStateFlow()

    private val _generatedAiSvgLogo = MutableStateFlow<GeneratedAiSvgLogoState?>(null)
    val generatedAiSvgLogo: StateFlow<GeneratedAiSvgLogoState?> = _generatedAiSvgLogo.asStateFlow()

    private val _insufficientCoinsPopupVisible = MutableStateFlow(false)
    val insufficientCoinsPopupVisible: StateFlow<Boolean> = _insufficientCoinsPopupVisible.asStateFlow()

    private val _isSendingGift = MutableStateFlow(false)
    val isSendingGift: StateFlow<Boolean> = _isSendingGift.asStateFlow()

    private val _giftDialogError = MutableStateFlow<String?>(null)
    val giftDialogError: StateFlow<String?> = _giftDialogError.asStateFlow()

    private val _giftSentSuccessTick = MutableStateFlow(0)
    val giftSentSuccessTick: StateFlow<Int> = _giftSentSuccessTick.asStateFlow()

    private val seenGiftPopupLock = Any()
    private val seenReceivedGiftIds = mutableSetOf<String>()
    private val _receivedGiftQueue = MutableStateFlow<List<ReceivedGiftNotification>>(emptyList())
    val activeReceivedGiftPopup: StateFlow<ReceivedGiftNotification?> = _receivedGiftQueue
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private var incomingGiftObserverJob: Job? = null
    private var incomingGiftObserverEmail: String = ""
    @Volatile
    private var isClaimingLiveGifts: Boolean = false

    private val _openBugReportsForOwner = MutableStateFlow<List<BugReportDoc>>(emptyList())
    val activeOwnerBugPopup: StateFlow<BugReportDoc?> = _openBugReportsForOwner
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _unreadUserBugReplies = MutableStateFlow<List<BugReportDoc>>(emptyList())
    val activeUserBugReplyPopup: StateFlow<BugReportDoc?> = _unreadUserBugReplies
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _isSubmittingBugReport = MutableStateFlow(false)
    val isSubmittingBugReport: StateFlow<Boolean> = _isSubmittingBugReport.asStateFlow()

    private val _isSendingBugReply = MutableStateFlow(false)
    val isSendingBugReply: StateFlow<Boolean> = _isSendingBugReply.asStateFlow()

    private val _bugReportError = MutableStateFlow<String?>(null)
    val bugReportError: StateFlow<String?> = _bugReportError.asStateFlow()

    private val _bugReportSentTick = MutableStateFlow(0)
    val bugReportSentTick: StateFlow<Int> = _bugReportSentTick.asStateFlow()

    private var ownerBugObserverJob: Job? = null
    private var ownerBugObserverEmail: String = ""
    private var userBugReplyObserverJob: Job? = null

    fun clearBugReportError() {
        _bugReportError.value = null
    }

    private fun startBugReportListenersIfReady() {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        if (userBugReplyObserverJob?.isActive != true) {
            userBugReplyObserverJob?.cancel()
            userBugReplyObserverJob = viewModelScope.launch(Dispatchers.IO) {
                cloudRepository.observeUnreadBugReportRepliesForUser(currentUserId)
                    .catch { }
                    .collect { replies ->
                        _unreadUserBugReplies.value = replies
                    }
            }
        }
        val email = activeUserEmail.trim().ifBlank { cloudRepository.currentSignedInEmailOrEmpty() }.lowercase()
        if (EclipsePlanLimits.isOwnerEmail(email)) {
            if (ownerBugObserverEmail != email || ownerBugObserverJob?.isActive != true) {
                ownerBugObserverJob?.cancel()
                ownerBugObserverEmail = email
                ownerBugObserverJob = viewModelScope.launch(Dispatchers.IO) {
                    cloudRepository.observeOpenBugReportsForOwner(currentUserId, email)
                        .catch { }
                        .collect { reports ->
                            _openBugReportsForOwner.value = reports
                        }
                }
            }
        } else {
            ownerBugObserverJob?.cancel()
            ownerBugObserverEmail = ""
            _openBugReportsForOwner.value = emptyList()
        }
    }

    fun dismissCurrentReceivedGiftPopup() {
        val current = _receivedGiftQueue.value
        if (current.isNotEmpty()) {
            _receivedGiftQueue.value = current.drop(1)
        }
    }

    private fun enqueueReceivedGifts(notifications: List<ReceivedGiftNotification>) {
        if (notifications.isEmpty()) return
        val fresh = synchronized(seenGiftPopupLock) {
            notifications.filter { seenReceivedGiftIds.add(it.giftId) }
        }
        if (fresh.isNotEmpty()) {
            _receivedGiftQueue.value = _receivedGiftQueue.value + fresh
        }
    }

    private fun startIncomingGiftListenerIfReady() {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        val email = activeUserEmail.trim().ifBlank { cloudRepository.currentSignedInEmailOrEmpty() }.lowercase()
        if (email.isBlank()) return
        if (incomingGiftObserverEmail == email && incomingGiftObserverJob?.isActive == true) return
        incomingGiftObserverJob?.cancel()
        incomingGiftObserverEmail = email
        incomingGiftObserverJob = viewModelScope.launch(Dispatchers.IO) {
            cloudRepository.observeIncomingUnclaimedGifts(currentUserId, email)
                .catch { }
                .collect { pending ->
                    if (pending.isNotEmpty() && !isClaimingLiveGifts) {
                        isClaimingLiveGifts = true
                        try {
                            val claimed = cloudRepository.claimPendingGifts(
                                userId = currentUserId,
                                email = activeUserEmail.ifBlank { email },
                                emailVerified = activeEmailVerified
                            ).getOrDefault(emptyList())
                            enqueueReceivedGifts(claimed)
                        } finally {
                            isClaimingLiveGifts = false
                        }
                    }
                }
        }
    }

    fun dismissInsufficientCoinsPopup() {
        _insufficientCoinsPopupVisible.value = false
    }

    fun clearGiftDialogError() {
        _giftDialogError.value = null
    }

    fun clearLogoErrorMessage() {
        _logoErrorMessage.value = null
    }

    val currentAppCheckStatus: AppCheckStatus
        get() = getAppCheckStatus()

    private val _cloudSyncState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private var lastSyncedStreakDays = -1
    private var lastSyncedCoins = -1
    private var lastSyncedYearlyClaimed = false
    private var lastMinuteCoinSyncElapsedMs = 0L

    init {
        val loaded = walletStore.loadForUser(
            userId = currentUserId,
            email = activeUserEmail,
            emailVerified = activeEmailVerified
        )
        lastSyncedStreakDays = loaded.streakDays
        lastSyncedCoins = loaded.coins
        lastSyncedYearlyClaimed = loaded.yearlyStreakRewardClaimed

        // Heal any stale duplicate launcher alias from older builds and keep UI synced with OS state
        val activeAliasPreset = LauncherIconManager.reconcileSingleActiveAlias(
            appContext,
            LauncherLogoPreset.fromId(_preferences.value.launcherLogoPreset)
        )
        if (_preferences.value.launcherLogoPreset != activeAliasPreset.id) {
            _preferences.value = _preferences.value.copy(launcherLogoPreset = activeAliasPreset.id)
        }

        viewModelScope.launch(Dispatchers.IO) {
            if (currentUserId == SmartHomeRepository.GUEST_USER_ID) {
                _cloudSyncState.value = CloudSyncUiState(
                    isSyncing = false,
                    statusLabel = "Local guest storage active • Sign in with Google for Cloud Sync"
                )
            } else {
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = true,
                    statusLabel = "Syncing with Google Cloud…"
                )
                val err = coroutineScope {
                    val syncPrefSeq = localPrefWriteSeq.get()
                    val wDef = async { cloudRepository.syncWalletWithCloud(currentUserId, activeUserEmail, activeEmailVerified) }
                    val pDef = async { cloudRepository.syncPreferencesFromCloud(currentUserId, _preferences.value) }
                    val tDef = async { cloudRepository.syncAiThreadsBidirectional(currentUserId) }
                    val aDef = async { cloudRepository.syncActivityLogsFromCloud(currentUserId) }
                    val wErr = wDef.await().exceptionOrNull()
                    pDef.await().onSuccess { remotePrefs -> applyRemotePreferences(remotePrefs, syncPrefSeq) }
                    if (wErr == null) {
                        val claimed = cloudRepository.claimPendingGifts(
                            userId = currentUserId,
                            email = activeUserEmail,
                            emailVerified = activeEmailVerified
                        ).getOrDefault(emptyList())
                        if (claimed.isNotEmpty()) {
                            enqueueReceivedGifts(claimed)
                        }
                    }
                    wErr
                        ?: pDef.await().exceptionOrNull()
                        ?: tDef.await().exceptionOrNull()
                        ?: aDef.await().exceptionOrNull()
                }
                val now = System.currentTimeMillis()
                _cloudSyncState.value = if (err == null) {
                    CloudSyncUiState(
                        isSyncing = false,
                        lastSyncedAtMillis = now,
                        statusLabel = "Synced with Google Cloud",
                        lastError = null
                    )
                } else {
                    CloudSyncUiState(
                        isSyncing = false,
                        lastSyncedAtMillis = _cloudSyncState.value.lastSyncedAtMillis,
                        statusLabel = "Partial Google Cloud sync",
                        lastError = err.localizedMessage
                    )
                }
            }
        }

        viewModelScope.launch {
            cloudRepository.observePreferences(currentUserId)
                .catch { }
                .collect { doc ->
                    applyRemotePreferences(doc, localPrefWriteSeq.get())
                }
        }

        startIncomingGiftListenerIfReady()
        startBugReportListenersIfReady()
    }

    fun updateSignedInIdentity(email: String, emailVerified: Boolean) {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        val resolved = email.trim().ifBlank { cloudRepository.currentSignedInEmailOrEmpty() }
        val emailChanged = resolved.isNotBlank() && !resolved.equals(activeUserEmail, ignoreCase = true)
        val verifiedChanged = emailVerified != activeEmailVerified
        if (resolved.isNotBlank()) {
            activeUserEmail = resolved
            _resolvedUserEmail.value = resolved
        }
        activeEmailVerified = emailVerified
        val needsOwnerRefresh = EclipsePlanLimits.isOwnerEmail(activeUserEmail) && !walletState.value.isLifetimeOwner
        if (emailChanged || verifiedChanged || needsOwnerRefresh) {
            walletStore.loadForUser(
                userId = currentUserId,
                email = activeUserEmail,
                emailVerified = activeEmailVerified
            )
            syncAllWithCloud()
        }
        startIncomingGiftListenerIfReady()
        startBugReportListenersIfReady()
    }

    fun syncAllWithCloud() {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) {
            _cloudSyncState.value = CloudSyncUiState(
                isSyncing = false,
                statusLabel = "Guest mode is device-only. Sign in with Google to sync to Cloud."
            )
            _feedbackMessage.value = "Sign in with Google to enable Google Cloud sync."
            return
        }
        if (_cloudSyncState.value.isSyncing) return
        viewModelScope.launch(Dispatchers.IO) {
            _cloudSyncState.value = _cloudSyncState.value.copy(
                isSyncing = true,
                statusLabel = "Syncing preferences, wallet & AI history…",
                lastError = null
            )
            val err = coroutineScope {
                val pDef = async { cloudRepository.savePreferences(currentUserId, _preferences.value) }
                val wDef = async { cloudRepository.syncWalletWithCloud(currentUserId, activeUserEmail, activeEmailVerified) }
                val tDef = async { cloudRepository.syncAiThreadsBidirectional(currentUserId) }
                val aDef = async { cloudRepository.syncActivityLogsFromCloud(currentUserId) }
                val wErr = wDef.await().exceptionOrNull()
                if (wErr == null) {
                    val claimed = cloudRepository.claimPendingGifts(
                        userId = currentUserId,
                        email = activeUserEmail,
                        emailVerified = activeEmailVerified
                    ).getOrDefault(emptyList())
                    if (claimed.isNotEmpty()) {
                        enqueueReceivedGifts(claimed)
                    }
                }
                pDef.await().exceptionOrNull()
                    ?: wErr
                    ?: tDef.await().exceptionOrNull()
                    ?: aDef.await().exceptionOrNull()
            }
            val now = System.currentTimeMillis()
            if (err == null) {
                _cloudSyncState.value = CloudSyncUiState(
                    isSyncing = false,
                    lastSyncedAtMillis = now,
                    statusLabel = "All settings, wallet & history synced with Google Cloud",
                    lastError = null
                )
                _feedbackMessage.value = "Synced everything with Google Cloud!"
            } else {
                _cloudSyncState.value = CloudSyncUiState(
                    isSyncing = false,
                    lastSyncedAtMillis = _cloudSyncState.value.lastSyncedAtMillis,
                    statusLabel = "Sync encountered an issue",
                    lastError = err.localizedMessage ?: "Cloud sync failed"
                )
                _feedbackMessage.value = err.localizedMessage ?: "Google Cloud sync failed"
            }
        }
    }

    fun toggleAiSkill(skill: AiSkill, enabled: Boolean) {
        val current = _preferences.value.disabledSkills.toMutableSet()
        if (enabled) {
            current.remove(skill.id)
        } else {
            current.add(skill.id)
        }
        updatePreferences(_preferences.value.copy(disabledSkills = current.sorted()))
        _feedbackMessage.value = "${skill.label} ${if (enabled) "enabled" else "disabled"}"
    }

    fun enableAllAiSkills() {
        updatePreferences(_preferences.value.copy(disabledSkills = emptyList()))
        _feedbackMessage.value = "All AI skills enabled"
    }

    fun onAppForeground() {
        TrustedAppChecker.invalidateCache()
        val updated = walletStore.onForegroundSessionStart()
        syncStreakAwardIfChanged(updated)
    }

    fun onForegroundTick() {
        val updated = walletStore.onForegroundTick()
        syncStreakAwardIfChanged(updated)
        syncHourlyCoinsIfDue(updated, force = false)
    }

    fun onAppBackground() {
        val flushed = walletStore.flushActiveProgress()
        syncHourlyCoinsIfDue(flushed, force = true)
    }

    private fun syncHourlyCoinsIfDue(updated: WalletUiState, force: Boolean) {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        if (updated.coins <= lastSyncedCoins) {
            lastSyncedCoins = updated.coins
            return
        }
        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        val deltaCoins = updated.coins - lastSyncedCoins
        val shouldSync = force || deltaCoins >= 1
        if (!shouldSync) return
        lastSyncedCoins = updated.coins
        lastMinuteCoinSyncElapsedMs = nowElapsed
        viewModelScope.launch {
            cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = false)
        }
    }

    private fun syncStreakAwardIfChanged(updated: WalletUiState) {
        val streakIncreased = updated.streakDays > lastSyncedStreakDays && updated.todayStreakCompleted
        val yearlyJustClaimed = updated.yearlyStreakRewardClaimed && !lastSyncedYearlyClaimed
        if (streakIncreased || yearlyJustClaimed) {
            val prevStreak = lastSyncedStreakDays
            lastSyncedStreakDays = updated.streakDays
            lastSyncedCoins = updated.coins
            lastSyncedYearlyClaimed = updated.yearlyStreakRewardClaimed
            lastMinuteCoinSyncElapsedMs = android.os.SystemClock.elapsedRealtime()
            viewModelScope.launch {
                cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = false)
                val weeklyBonusCoins = EclipsePlanLimits.weeklyStreakBonusCoins()
                val weeklyMsg = if (streakIncreased && updated.streakDays > 0 && updated.streakDays % 7 == 0 && weeklyBonusCoins > 0) {
                    " (+$weeklyBonusCoins weekly bonus!)"
                } else ""
                val yearlyBonusCoins = EclipsePlanLimits.yearlyStreakBonusCoins()
                val yearlyMsg = if (yearlyJustClaimed) {
                    if (yearlyBonusCoins > 0) {
                        " 1-Year Streak! Unlocked 1 free month of Premium + $yearlyBonusCoins coins!"
                    } else {
                        " 1-Year Streak! Unlocked 1 free month of Full Premium!"
                    }
                } else ""
                if (prevStreak >= 0 || yearlyJustClaimed) {
                    _feedbackMessage.value = when {
                        yearlyJustClaimed -> yearlyMsg.trim()
                        weeklyMsg.isNotBlank() -> "Day ${updated.streakDays} streak!$weeklyMsg"
                        else -> "Day ${updated.streakDays} streak completed!"
                    }
                }
                val coinRateDetail = "Streak kept alive! Earn 1 coin every 1h 30m in the app."
                cloudRepository.recordActivity(
                    userId = currentUserId,
                    isPremium = updated.hasPremiumLiteOrFull,
                    category = "STREAK",
                    title = if (yearlyJustClaimed) "1-Year Streak Reward Unlocked" else "Day ${updated.streakDays} Streak Completed",
                    details = (weeklyMsg + yearlyMsg).trim().ifBlank { coinRateDetail },
                    maxSavedHistory = updated.maxSavedHistory
                )
            }
        }
    }

    fun pushWalletStateAfterAiConsumption() {
        viewModelScope.launch {
            cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = false)
        }
    }

    fun redeemSubscriptionTier(targetTier: EclipseSubscriptionTier) {
        viewModelScope.launch {
            val res = walletStore.redeemSubscriptionTier(targetTier)
            res.fold(
                onSuccess = {
                    cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = true)
                    _feedbackMessage.value = "${targetTier.label} unlocked! ${targetTier.unlockSummary}"
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Not enough coins for ${targetTier.label}."
                }
            )
        }
    }

    fun redeemPremiumLiteWithCoins() {
        viewModelScope.launch {
            val res = walletStore.redeemPremiumLiteWithCoins()
            res.fold(
                onSuccess = {
                    cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = true)
                    _feedbackMessage.value = "EclipseHome Lite unlocked! 2× tokens, 15 routines, 8h reset & -25% gifting."
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Need ${EclipsePlanLimits.PREMIUM_LITE_COIN_COST} coins or a ${EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS}-day streak."
                }
            )
        }
    }

    fun redeemPremiumWithCoins() {
        viewModelScope.launch {
            val res = walletStore.redeemPremiumWithCoins()
            res.fold(
                onSuccess = {
                    cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = true)
                    _feedbackMessage.value = "EclipseHome Ultra unlocked! Full Premium, all AI models, unlimited tokens & -75% gifting."
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Not enough coins yet."
                }
            )
        }
    }

    fun setThemeMode(mode: ThemeModeSetting) {
        if (mode == ThemeModeSetting.CUSTOM && !walletState.value.hasPremiumLiteOrFull) {
            _feedbackMessage.value = "Custom Themes require EclipseHome Premium-Lite or Premium."
            return
        }
        val next = _preferences.value.copy(themeMode = mode.name)
        updatePreferences(next)
    }

    fun applyCustomThemePreset(preset: CustomThemePreset) {
        val wallet = walletState.value
        if (!wallet.hasPremiumLiteOrFull) {
            _feedbackMessage.value = "Custom Themes require EclipseHome Premium-Lite or Premium."
            return
        }
        if (!wallet.isFullPremium && !preset.availableInLite) {
            _feedbackMessage.value = "${preset.label} requires Full EclipseHome Premium."
            return
        }
        val next = _preferences.value.copy(
            themeMode = ThemeModeSetting.CUSTOM.name,
            customThemePreset = preset.name,
            customPrimaryHex = preset.primaryHex,
            customAccentHex = preset.accentHex,
            customSurfaceHex = preset.surfaceHex,
            customDarkSurface = preset.isDark
        )
        updatePreferences(next)
    }

    fun updateCustomColors(primaryHex: Long, accentHex: Long, surfaceHex: Long, darkSurface: Boolean) {
        if (!walletState.value.isFullPremium) {
            _feedbackMessage.value = "Custom Color Builder requires Full EclipseHome Premium."
            return
        }
        val next = _preferences.value.copy(
            themeMode = ThemeModeSetting.CUSTOM.name,
            customThemePreset = CustomThemePreset.CUSTOM_BUILDER.name,
            customPrimaryHex = primaryHex,
            customAccentHex = accentHex,
            customSurfaceHex = surfaceHex,
            customDarkSurface = darkSurface
        )
        updatePreferences(next)
    }

    fun setAnimationStyle(style: AnimationStyleSetting, ambientMotion: Boolean) {
        if (!walletState.value.isFullPremium) {
            _feedbackMessage.value = "Custom Animations require Full EclipseHome Premium."
            return
        }
        val next = _preferences.value.copy(
            animationStyle = style.name,
            ambientMotionEnabled = ambientMotion
        )
        updatePreferences(next)
    }

    fun setLauncherLogoPreset(preset: LauncherLogoPreset) {
        if (!walletState.value.hasPremiumLiteOrFull && preset != LauncherLogoPreset.DEFAULT_ECLIPSE) {
            _feedbackMessage.value = "App Icon presets require EclipseHome Premium-Lite or Full Premium."
            return
        }
        val changed = LauncherIconManager.applyLauncherPreset(appContext, preset)
        updatePreferences(_preferences.value.copy(launcherLogoPreset = preset.id))
        _feedbackMessage.value = if (changed) {
            "App icon changed to ${preset.label}"
        } else {
            "${preset.label} is already your active app icon"
        }
    }

    fun applyCustomLogoBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val encoded = withContext(Dispatchers.IO) {
                LauncherIconManager.encodeBadgeBitmapToBase64(bitmap)
            }
            updatePreferences(_preferences.value.copy(customBadgeBase64 = encoded))
            _feedbackMessage.value = "Custom in-app EclipseHome logo updated!"
        }
    }

    fun importCustomLogoFromUri(uri: Uri) {
        if (!walletState.value.hasPremiumLiteOrFull) {
            _feedbackMessage.value = "Custom App Badge requires EclipseHome Premium-Lite or Premium."
            return
        }
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
            if (bmp == null) {
                _feedbackMessage.value = "Could not load selected image."
            } else {
                applyCustomLogoBitmap(bmp)
            }
        }
    }

    fun clearCustomLogoBadge() {
        updatePreferences(_preferences.value.copy(customBadgeBase64 = ""))
        _feedbackMessage.value = "Reverted to EclipseHome classic badge"
    }

    fun generateCustomLogoWithUranium(prompt: String) {
        val clean = prompt.trim().ifBlank { "Sleek glowing cosmic obsidian & cobalt eclipse emblem" }
        viewModelScope.launch {
            _isGeneratingLogo.value = true
            _logoErrorMessage.value = null
            try {
                val bundle = mediaEngine.generateAdvancedAiSvg(
                    prompt = clean,
                    stylePreset = com.adamixeraiop.android.eclipsehome.data.model.AiSvgStylePreset.LOGO,
                    asAppLogo = true,
                    previewSizePx = 1024
                )
                val bmp = bundle.generatedImage
                if (bmp != null) {
                    applyCustomLogoBitmap(bmp)
                    recordActivity(
                        category = "AI_SVG_LOGO",
                        title = "Generated Custom AI SVG Logo",
                        details = clean.take(120)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Logo generation failed."
                _logoErrorMessage.value = msg
                _feedbackMessage.value = msg
            } finally {
                _isGeneratingLogo.value = false
            }
        }
    }

    fun generateAiSvgLogo(prompt: String) {
        val clean = prompt.trim().ifBlank { "Sleek minimalist glowing cosmic cobalt eclipse emblem with EH monogram" }
        viewModelScope.launch {
            _isGeneratingAiSvg.value = true
            _aiSvgProgressText.value = "Designing vector geometry…"
            _logoErrorMessage.value = null
            try {
                val bundle = mediaEngine.generateAiSvgLogo(
                    prompt = clean,
                    asAppLogo = true,
                    onProgress = { status -> _aiSvgProgressText.value = status }
                )
                val bmp = bundle.generatedImage
                val svg = bundle.svgMarkup
                if (bmp != null && !svg.isNullOrBlank()) {
                    _generatedAiSvgLogo.value = GeneratedAiSvgLogoState(
                        title = bundle.svgTitle ?: "AI Vector Emblem",
                        rationale = bundle.svgRationale.orEmpty(),
                        svgMarkup = svg,
                        bitmap = bmp,
                        svgFilePath = bundle.svgFilePath,
                        pngFilePath = bundle.generatedImageFilePath
                    )
                    _feedbackMessage.value = "AI SVG logo ready! Tap Apply as App Badge to use it."
                    recordActivity(
                        category = "AI_SVG_LOGO",
                        title = "Generated AI SVG Logo",
                        details = (bundle.svgTitle ?: clean).take(120)
                    )
                } else {
                    val err = "AI SVG generator returned an empty emblem. Please try again."
                    _logoErrorMessage.value = err
                    _feedbackMessage.value = err
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "AI SVG logo generation failed."
                _logoErrorMessage.value = msg
                _feedbackMessage.value = msg
            } finally {
                _isGeneratingAiSvg.value = false
                _aiSvgProgressText.value = null
            }
        }
    }

    fun applyGeneratedAiSvgLogo() {
        val current = _generatedAiSvgLogo.value ?: return
        applyCustomLogoBitmap(current.bitmap)
        _logoErrorMessage.value = null
        recordActivity(
            category = "AI_SVG_LOGO",
            title = "Applied AI SVG App Logo",
            details = current.title.take(120)
        )
        _feedbackMessage.value = "Applied ${current.title} as your app badge!"
    }

    fun createAndApplyVectorEmblem(spec: VectorEmblemSpec) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) {
                VectorEmblemRenderer.renderToBitmap(spec, 512)
            }
            applyCustomLogoBitmap(bitmap)
            _logoErrorMessage.value = null
            recordActivity(
                category = "VECTOR_EMBLEM",
                title = "Created Vector App Logo",
                details = "${spec.motif.label} • ${spec.palette.label}"
            )
            _feedbackMessage.value = "Applied ${spec.motif.label} custom vector emblem!"
        }
    }

    fun suggestVectorSpecFromPrompt(prompt: String): VectorEmblemSpec =
        VectorEmblemRenderer.suggestSpecFromPrompt(prompt)

    fun saveSelectedAiModel(model: EclipseAiModel) {
        updatePreferences(
            next = _preferences.value.copy(selectedAiModel = model.id),
            markModelDirty = true
        )
    }

    fun saveAiThreadIfPremium(
        threadId: String,
        title: String,
        modelId: String,
        previewText: String,
        messagesJson: String
    ) {
        val wallet = walletState.value
        val maxHistory = if (wallet.hasPremiumLiteOrFull) {
            wallet.maxSavedHistory
        } else {
            EclipsePlanLimits.LITE_MAX_SAVED_HISTORY
        }
        viewModelScope.launch {
            cloudRepository.saveAiThread(
                userId = currentUserId,
                isPremium = wallet.hasPremiumLiteOrFull,
                threadId = threadId,
                title = title,
                modelId = modelId,
                previewText = previewText,
                messagesJson = messagesJson,
                maxSavedHistory = maxHistory
            )
        }
    }

    fun renameAiThread(threadId: String, newTitle: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = cloudRepository.renameAiThread(currentUserId, threadId, newTitle)
            res.onSuccess {
                _feedbackMessage.value = "Chat renamed to \"${newTitle.trim().take(40)}\""
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Unable to rename chat"
            }
        }
    }

    fun deleteAiThread(threadId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = cloudRepository.deleteAiThread(currentUserId, threadId)
            res.onSuccess {
                _feedbackMessage.value = "Chat deleted"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Unable to delete chat"
            }
        }
    }

    fun recordActivity(category: String, title: String, details: String) {
        val wallet = walletState.value
        if (!wallet.hasPremiumLiteOrFull) return
        viewModelScope.launch {
            cloudRepository.recordActivity(
                userId = currentUserId,
                isPremium = true,
                category = category,
                title = title,
                details = details,
                maxSavedHistory = wallet.maxSavedHistory
            )
        }
    }

    private fun applyRemotePreferences(remote: UserPreferencesDoc, requestSeq: Long) {
        val current = _preferences.value
        val preserveLocalModel = localPrefWriteSeq.get() > requestSeq ||
            inFlightPrefSaves.get() > 0 ||
            cloudRepository.isLocalModelDirty(currentUserId)
        _preferences.value = if (preserveLocalModel) {
            remote.copy(selectedAiModel = current.selectedAiModel)
        } else {
            remote
        }
    }

    private fun updatePreferences(next: UserPreferencesDoc, markModelDirty: Boolean = false) {
        val modelChanged = next.selectedAiModel != _preferences.value.selectedAiModel
        val shouldMarkDirty = markModelDirty || modelChanged
        val seq = localPrefWriteSeq.incrementAndGet()
        if (shouldMarkDirty) {
            cloudRepository.markLocalModelDirty(currentUserId, true)
        }
        cloudRepository.persistLocalPreferencesOnly(currentUserId, next)
        _preferences.value = next
        inFlightPrefSaves.incrementAndGet()
        viewModelScope.launch {
            try {
                val result = cloudRepository.savePreferences(currentUserId, next)
                if (result.isSuccess && localPrefWriteSeq.get() == seq) {
                    cloudRepository.markLocalModelDirty(currentUserId, false)
                }
            } finally {
                inFlightPrefSaves.decrementAndGet()
            }
        }
    }

    fun startSevenDayTrial() {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) {
            _feedbackMessage.value = "Sign in with Google to start your 7-day Premium trial."
            return
        }
        walletStore.startSevenDayTrial()
            .onSuccess {
                _feedbackMessage.value = "Your 7-day Premium trial is active!"
                viewModelScope.launch {
                    cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = true, isPurchase = false)
                    recordActivity(
                        category = "TRIAL",
                        title = "Started 7-Day Premium Trial",
                        details = "Full Premium unlocked for 7 days"
                    )
                }
            }
            .onFailure { err ->
                _feedbackMessage.value = err.message ?: "Unable to start trial."
            }
    }

    fun dismissTrialPrompt() {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        walletStore.dismissTrialPrompt()
        viewModelScope.launch {
            cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = true, isPurchase = false)
        }
    }

    fun markTrialExpiredPopupShown() {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        walletStore.markTrialExpiredPopupShown()
        viewModelScope.launch {
            cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = true, isPurchase = false)
        }
    }

    suspend fun calculateGiftDurationQuote(
        durationText: String,
        giftType: GiftType
    ): Result<GiftDurationQuote> =
        com.adamixeraiop.android.eclipsehome.data.ai.RoutineAndGiftAiEngine.calculateGiftDurationQuote(
            durationText = durationText,
            giftType = giftType,
            senderEmail = activeUserEmail.ifBlank { cloudRepository.currentSignedInEmailOrEmpty() },
            isFullPremium = walletState.value.isFullPremium,
            senderTier = walletState.value.tier,
            hasFreeGiftingPass = walletState.value.hasActiveFreeGiftingPass,
            senderSubscriptionTier = walletState.value.subscriptionTier
        )

    suspend fun calculateGiftDurationQuote(
        durationText: String,
        tier: EclipseTier
    ): Result<GiftDurationQuote> = calculateGiftDurationQuote(
        durationText = durationText,
        giftType = GiftType.fromTier(tier)
    )

    fun sendTierGift(
        recipientEmail: String,
        tier: EclipseTier,
        duration: GiftDuration,
        quote: GiftDurationQuote? = null
    ) {
        sendTierGift(
            recipientEmail = recipientEmail,
            giftType = GiftType.fromTier(tier),
            duration = duration,
            quote = quote,
            hideSenderName = false,
            senderDisplayName = ""
        )
    }

    fun sendTierGift(
        recipientEmail: String,
        giftType: GiftType,
        duration: GiftDuration,
        quote: GiftDurationQuote? = null,
        hideSenderName: Boolean = false,
        senderDisplayName: String = ""
    ) {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) {
            _giftDialogError.value = "Sign in to gift a plan."
            return
        }
        val normRecipient = recipientEmail.trim().lowercase()
        val normSender = activeUserEmail.trim().ifBlank {
            cloudRepository.currentSignedInEmailOrEmpty()
        }.lowercase()
        if (normSender.length < 3 || !normSender.contains("@")) {
            _giftDialogError.value = "Your signed-in account needs an email address to gift a plan."
            return
        }
        if (normRecipient.isBlank() || !normRecipient.contains("@") || !normRecipient.contains(".")) {
            _giftDialogError.value = "Please enter a valid recipient e-mail address."
            return
        }
        if (normRecipient == normSender) {
            _giftDialogError.value = "You cannot gift a plan to yourself."
            return
        }
        val currentWallet = walletState.value
        val senderSubTier: EclipseSubscriptionTier? = currentWallet.subscriptionTier
        val discountPercent = if (senderSubTier != null) {
            EclipsePlanLimits.giftingDiscountPercentForSubscription(
                senderEmail = normSender,
                subscriptionTier = senderSubTier,
                hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass,
                giftType = giftType
            )
        } else {
            EclipsePlanLimits.giftingDiscountPercent(
                senderEmail = normSender,
                senderTier = currentWallet.tier,
                hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass,
                giftType = giftType
            )
        }
        val effectiveDuration = quote?.durationEnum ?: duration
        val cost = if (discountPercent >= 100) {
            0
        } else if (quote != null) {
            EclipsePlanLimits.applyGiftingDiscount(quote.baseCoinCost, discountPercent)
        } else {
            EclipsePlanLimits.giftCostCoins(
                giftType = giftType,
                duration = effectiveDuration,
                senderEmail = normSender,
                senderTier = currentWallet.tier,
                hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass,
                senderSubscriptionTier = senderSubTier
            )
        }
        val label = quote?.displayLabel ?: effectiveDuration.label
        if (cost > 0 && currentWallet.coins < cost) {
            _insufficientCoinsPopupVisible.value = true
            return
        }

        _isSendingGift.value = true
        _giftDialogError.value = null
        viewModelScope.launch {
            val res = cloudRepository.sendTierGift(
                senderUid = currentUserId,
                senderEmail = normSender,
                recipientEmail = normRecipient,
                giftType = giftType,
                duration = effectiveDuration,
                quote = quote,
                hideSenderName = hideSenderName,
                senderDisplayName = senderDisplayName,
                senderTier = currentWallet.tier,
                hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass,
                senderSubscriptionTier = senderSubTier
            )
            _isSendingGift.value = false
            res.onSuccess { spent ->
                _giftSentSuccessTick.value += 1
                _feedbackMessage.value = if (spent == 0) {
                    "Gifted ${giftType.label} ($label) to $normRecipient for free!"
                } else {
                    "Gifted ${giftType.label} ($label) to $normRecipient (-$spent coins)!"
                }
            }.onFailure { err ->
                if (err.message == "INSUFFICIENT_COINS") {
                    _insufficientCoinsPopupVisible.value = true
                } else {
                    _giftDialogError.value = err.localizedMessage ?: "Failed to send gift."
                }
            }
        }
    }

    fun submitBugReport(
        issueText: String,
        senderDisplayName: String,
        appVersion: String,
        deviceInfo: String
    ) {
        if (currentUserId == SmartHomeRepository.GUEST_USER_ID) {
            _bugReportError.value = "Sign in with Google to send a bug report."
            return
        }
        val clean = issueText.trim()
        if (clean.isBlank()) {
            _bugReportError.value = "Please describe the bug before sending."
            return
        }
        _isSubmittingBugReport.value = true
        _bugReportError.value = null
        viewModelScope.launch {
            val res = cloudRepository.submitBugReport(
                userId = currentUserId,
                reporterEmail = activeUserEmail,
                reporterName = senderDisplayName,
                issueText = clean,
                appVersion = appVersion,
                deviceInfo = deviceInfo
            )
            _isSubmittingBugReport.value = false
            res.onSuccess {
                _bugReportSentTick.value += 1
                _feedbackMessage.value = "Bug report sent to developer (${EclipsePlanLimits.OWNER_LIFETIME_EMAIL})."
            }.onFailure { err ->
                _bugReportError.value = err.localizedMessage ?: "Failed to submit bug report."
            }
        }
    }

    fun sendOwnerBugReply(reportId: String, replyText: String) {
        val clean = replyText.trim()
        if (clean.isBlank()) {
            _bugReportError.value = "Please write a response before sending."
            return
        }
        _isSendingBugReply.value = true
        _bugReportError.value = null
        viewModelScope.launch {
            val res = cloudRepository.respondToBugReport(
                ownerUid = currentUserId,
                reportId = reportId,
                replyText = clean
            )
            _isSendingBugReply.value = false
            res.onSuccess {
                _openBugReportsForOwner.value = _openBugReportsForOwner.value.filterNot { it.id == reportId }
                _feedbackMessage.value = "Response sent to the reporter."
            }.onFailure { err ->
                _bugReportError.value = err.localizedMessage ?: "Failed to send response."
            }
        }
    }

    fun dismissOwnerBugPopup(reportId: String) {
        _openBugReportsForOwner.value = _openBugReportsForOwner.value.filterNot { it.id == reportId }
        viewModelScope.launch {
            cloudRepository.dismissBugReportAsOwner(ownerUid = currentUserId, reportId = reportId)
        }
    }

    fun acknowledgeUserBugReplyPopup(reportId: String) {
        _unreadUserBugReplies.value = _unreadUserBugReplies.value.filterNot { it.id == reportId }
        viewModelScope.launch {
            cloudRepository.acknowledgeBugReportReply(userId = currentUserId, reportId = reportId)
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
