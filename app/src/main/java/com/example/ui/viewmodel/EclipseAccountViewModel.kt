package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.EncryptedWalletStore
import com.example.core.LauncherIconManager
import com.example.core.TrustedAppChecker
import com.example.data.ai.UraniumMediaEngine
import com.example.data.local.CachedActivityLogEntity
import com.example.data.local.CachedAiThreadEntity
import com.example.data.model.AiSkill
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CloudSyncUiState
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.LauncherLogoPreset
import com.example.data.model.LinkedEcosystemDoc
import com.example.data.model.ThemeModeSetting
import com.example.data.model.TrustedEcosystem
import com.example.data.model.UserPreferencesDoc
import com.example.data.model.WalletUiState
import com.example.data.remote.EclipseCloudRepository
import com.example.data.remote.SmartHomeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EclipseAccountViewModel(
    private val appContext: Context,
    private val walletStore: EncryptedWalletStore,
    private val cloudRepository: EclipseCloudRepository,
    private val mediaEngine: UraniumMediaEngine,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val currentEmailVerified: Boolean
) : ViewModel() {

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

    private val _cloudSyncState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private var lastSyncedStreakDays = -1

    init {
        val loaded = walletStore.loadForUser(
            userId = currentUserId,
            email = currentUserEmail,
            emailVerified = currentEmailVerified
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
                    val wDef = async { cloudRepository.syncWalletWithCloud(currentUserId, currentUserEmail, currentEmailVerified) }
                    val tDef = async { cloudRepository.syncAiThreadsFromCloud(currentUserId) }
                    val aDef = async { cloudRepository.syncActivityLogsFromCloud(currentUserId) }
                    wDef.await().exceptionOrNull()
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
                val wDef = async { cloudRepository.syncWalletWithCloud(currentUserId, currentUserEmail, currentEmailVerified) }
                val tDef = async { cloudRepository.syncAiThreadsFromCloud(currentUserId) }
                val aDef = async { cloudRepository.syncActivityLogsFromCloud(currentUserId) }
                pDef.await().exceptionOrNull()
                    ?: wDef.await().exceptionOrNull()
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
        if (!walletState.value.hasPremiumLiteOrFull) {
            _feedbackMessage.value = "Custom App Badge requires EclipseHome Premium-Lite or Premium."
            return
        }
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
        if (!walletState.value.isPremium) {
            _feedbackMessage.value = "Eclipse AI 5 Uranium requires EclipseHome Premium."
            return
        }
        val clean = prompt.trim().ifBlank { "Sleek glowing cosmic obsidian & cobalt eclipse emblem" }
        viewModelScope.launch {
            _isGeneratingLogo.value = true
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
                _feedbackMessage.value = e.localizedMessage ?: "Logo generation failed."
            } finally {
                _isGeneratingLogo.value = false
            }
        }
    }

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
                accountLabel = accountLabel.ifBlank { currentUserEmail.ifBlank { ecosystem.displayName } },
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
        val isGuest = currentUserId == SmartHomeRepository.GUEST_USER_ID
        if (!wallet.hasPremiumLiteOrFull && !isGuest) return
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

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
