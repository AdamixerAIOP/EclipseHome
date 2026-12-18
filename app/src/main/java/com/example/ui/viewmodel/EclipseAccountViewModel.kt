package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppCheckStatus
import com.example.core.EncryptedWalletStore
import com.example.core.LauncherIconManager
import com.example.core.TrustedAppChecker
import com.example.core.VectorEmblemMotif
import com.example.core.VectorEmblemPalette
import com.example.core.VectorEmblemRenderer
import com.example.core.VectorEmblemSpec
import com.example.core.getAppCheckStatus
import com.example.data.ai.UraniumMediaEngine
import com.example.data.local.CachedActivityLogEntity
import com.example.data.local.CachedAiThreadEntity
import com.example.data.model.AiSkill
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CloudSyncUiState
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.EclipseTier
import com.example.data.model.GiftDuration
import com.example.data.model.GiftDurationQuote
import com.example.data.model.GiftType
import com.example.data.model.LauncherLogoPreset
import com.example.data.model.LinkedEcosystemDoc
import com.example.data.model.ReceivedGiftNotification
import com.example.data.model.ThemeModeSetting
import com.example.data.model.TrustedEcosystem
import com.example.data.model.UserPreferencesDoc
import com.example.data.model.WalletUiState
import com.example.data.remote.EclipseCloudRepository
import com.example.data.remote.SmartHomeRepository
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

    init {
        val loaded = walletStore.loadForUser(
            userId = currentUserId,
            email = activeUserEmail,
            emailVerified = activeEmailVerified
        )
        lastSyncedStreakDays = loaded.streakDays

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
                    val wDef = async { cloudRepository.syncWalletWithCloud(currentUserId, activeUserEmail, activeEmailVerified) }
                    val pDef = async { cloudRepository.syncPreferencesFromCloud(currentUserId, _preferences.value) }
                    val tDef = async { cloudRepository.syncAiThreadsBidirectional(currentUserId) }
                    val aDef = async { cloudRepository.syncActivityLogsFromCloud(currentUserId) }
                    val wErr = wDef.await().exceptionOrNull()
                    pDef.await().onSuccess { remotePrefs -> _preferences.value = remotePrefs }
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
                    _preferences.value = doc
                }
        }

        viewModelScope.launch {
            linkedEcosystems.collect { list ->
                if (list.any { it.linked }) {
                    reconcileInstalledEcosystems(list)
                }
            }
        }

        startIncomingGiftListenerIfReady()
    }

    fun reconcileInstalledEcosystems(list: List<LinkedEcosystemDoc> = linkedEcosystems.value) {
        if (!walletState.value.isPremium || currentUserId == SmartHomeRepository.GUEST_USER_ID) return
        val linkedDocs = list.filter { it.linked }
        if (linkedDocs.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            linkedDocs.forEach { doc ->
                val eco = TrustedEcosystem.fromRaw(doc.provider) ?: return@forEach
                if (!TrustedAppChecker.isInstalled(appContext, eco)) {
                    cloudRepository.setTrustedEcosystemLink(
                        userId = currentUserId,
                        isPremium = true,
                        providerInput = eco.providerId,
                        linked = false,
                        accountLabel = doc.accountLabel.ifBlank { eco.displayName },
                        syncedDeviceCount = 0
                    )
                }
            }
        }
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
        reconcileInstalledEcosystems()
    }

    fun onForegroundTick() {
        val updated = walletStore.onForegroundTick()
        syncStreakAwardIfChanged(updated)
    }

    private fun syncStreakAwardIfChanged(updated: WalletUiState) {
        if (updated.streakDays > lastSyncedStreakDays && updated.todayStreakCompleted) {
            val prevStreak = lastSyncedStreakDays
            lastSyncedStreakDays = updated.streakDays
            viewModelScope.launch {
                cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = false)
                val weeklyMsg = if (updated.streakDays > 0 && updated.streakDays % 7 == 0) {
                    " (+${EclipsePlanLimits.WEEKLY_STREAK_BONUS_COINS} weekly bonus!)"
                } else ""
                if (prevStreak >= 0) {
                    _feedbackMessage.value = "Daily streak ${updated.streakDays}d! Earned coins$weeklyMsg"
                }
                cloudRepository.recordActivity(
                    userId = currentUserId,
                    isPremium = updated.hasPremiumLiteOrFull,
                    category = "STREAK",
                    title = "Day ${updated.streakDays} Streak Completed",
                    details = "Earned daily streak coins$weeklyMsg",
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

    fun redeemPremiumLiteWithCoins() {
        viewModelScope.launch {
            val res = walletStore.redeemPremiumLiteWithCoins()
            res.fold(
                onSuccess = {
                    cloudRepository.pushWalletToCloud(currentUserId, createIfMissing = false, isPurchase = true)
                    _feedbackMessage.value = "EclipseHome Premium-Lite unlocked! Enjoy AI 3.5 Light (1M), 25k/hr pool, 25-item caps & 3D Map."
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
                    _feedbackMessage.value = "EclipseHome Premium unlocked! Enjoy Unlimited AI, Studio, Live Screen Share & Customizer."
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
        if (!walletState.value.isPremium && !walletState.value.hasPremiumLiteOrFull) {
            val msg = "Blaze photorealistic logos require Premium-Lite/Full and Firebase Blaze billing. Use the free AI SVG tab anytime."
            _logoErrorMessage.value = msg
            _feedbackMessage.value = msg
            return
        }
        val clean = prompt.trim().ifBlank { "Sleek glowing cosmic obsidian & cobalt eclipse emblem" }
        viewModelScope.launch {
            _isGeneratingLogo.value = true
            _logoErrorMessage.value = null
            try {
                val bundle = mediaEngine.generateImageOrLogo(clean, asAppLogo = true)
                val bmp = bundle.generatedImage
                if (bmp != null) {
                    applyCustomLogoBitmap(bmp)
                    recordActivity(
                        category = "AI_URANIUM",
                        title = "Generated Custom App Logo",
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
            _aiSvgProgressText.value = "Designing vector geometry with Gemini 4 Hydrogen…"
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
        updatePreferences(_preferences.value.copy(selectedAiModel = model.id))
    }

    fun toggleTrustedEcosystem(
        ecosystem: TrustedEcosystem,
        link: Boolean,
        accountLabel: String,
        currentDeviceCount: Int
    ) {
        if (!walletState.value.isPremium) {
            _feedbackMessage.value = "Trusted ecosystem bridges require EclipseHome Premium."
            return
        }
        if (link && !TrustedAppChecker.isInstalled(appContext, ecosystem)) {
            _feedbackMessage.value = "${ecosystem.displayName} is not installed on this device. Install it from Google Play to link."
            return
        }
        viewModelScope.launch {
            val res = cloudRepository.setTrustedEcosystemLink(
                userId = currentUserId,
                isPremium = true,
                providerInput = ecosystem.providerId,
                linked = link,
                accountLabel = accountLabel.ifBlank { activeUserEmail.ifBlank { ecosystem.displayName } },
                syncedDeviceCount = if (link) currentDeviceCount.coerceAtLeast(1) else 0
            )
            _feedbackMessage.value = res.fold(
                onSuccess = {
                    if (link) "${ecosystem.displayName} linked securely!" else "${ecosystem.displayName} disconnected."
                },
                onFailure = { it.localizedMessage ?: "Could not update ecosystem bridge." }
            )
        }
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

    private fun updatePreferences(next: UserPreferencesDoc) {
        _preferences.value = next
        viewModelScope.launch {
            cloudRepository.savePreferences(currentUserId, next)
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
        com.example.data.ai.RoutineAndGiftAiEngine.calculateGiftDurationQuote(
            durationText = durationText,
            giftType = giftType,
            senderEmail = activeUserEmail.ifBlank { cloudRepository.currentSignedInEmailOrEmpty() },
            isFullPremium = walletState.value.isFullPremium,
            senderTier = walletState.value.tier,
            hasFreeGiftingPass = walletState.value.hasActiveFreeGiftingPass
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
        val discountPercent = EclipsePlanLimits.giftingDiscountPercent(
            senderEmail = normSender,
            senderTier = currentWallet.tier,
            hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass
        )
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
                hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass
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
                hasFreeGiftingPass = currentWallet.hasActiveFreeGiftingPass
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

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
