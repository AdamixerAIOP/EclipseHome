package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.content.SharedPreferences
import com.adamixeraiop.android.eclipsehome.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.UUID

@Serializable
enum class SavedPlaceCategory(val label: String) {
    HOME("Home"),
    WORK("Work"),
    FAVORITE("Smart House")
}

@Serializable
data class SavedMapPlace(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val category: SavedPlaceCategory = SavedPlaceCategory.FAVORITE,
    val latitude: Double,
    val longitude: Double,
    val notes: String = ""
)

@Serializable
data class PinnedAiPrompt(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val promptText: String,
    val iconKey: String = "bolt",
    val isHighRisk: Boolean = false
)

@Serializable
enum class EnergyScheduleKind(val label: String) {
    PEAK_CAP("Peak-Hour Cap"),
    MIDNIGHT_CUT("Midnight Cutoff"),
    ECO_IDLE("Eco Idle Shutdown")
}

@Serializable
data class EnergyScheduleRule(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val kind: EnergyScheduleKind,
    val targetDeviceIds: List<String> = emptyList(),
    val startMinuteOfDay: Int = 0,
    val endMinuteOfDay: Int = 360,
    val dailyBudgetKwh: Double = 8.0,
    val enabled: Boolean = true
)

@Serializable
data class BetaFeaturesSnapshot(
    val savedPlaces: List<SavedMapPlace> = emptyList(),
    val pinnedPrompts: List<PinnedAiPrompt> = BetaFeaturesStore.defaultPinnedPrompts(),
    val energySchedules: List<EnergyScheduleRule> = emptyList(),
    val confirmHighRiskAiActions: Boolean = true,
    val ecoModeLocalRoutingEnabled: Boolean = true,
    val runtimeEpochDay: Long = 0L,
    val runtimeMinutesByDevice: Map<String, Int> = emptyMap(),
    val notifScheduledActions: Boolean = true,
    val notifAiResponses: Boolean = true,
    val notifProductUpdates: Boolean = true,
    val notifSuggestions: Boolean = true,
    val aiThemeFollowSystem: Boolean = false,
    val showMediaWatermark: Boolean = false,
    val aiModelTokensUsed: Map<String, Long> = emptyMap()
)

data class AiModelUsageSummary(
    val model: com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel,
    val tokensUsed: Long,
    val tokenCap: Long?,
    val percentUsed: Double,
    val isLockedForTier: Boolean,
    val isUnlimitedForTier: Boolean,
    val resetCountdown: String
)

object BetaAiUsageCalculator {
    fun computeForModel(
        model: com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel,
        wallet: com.adamixeraiop.android.eclipsehome.data.model.WalletUiState,
        betaTokensByModel: Map<String, Long>
    ): AiModelUsageSummary {
        val cap = wallet.capForModel(model)
        val walletUsed = wallet.usedForModel(model)
        val betaUsed = betaTokensByModel[model.id] ?: 0L
        val canAccess = wallet.canAccessModel(model)
        val isLocked = !canAccess || (cap != null && cap <= 0L)
        val isUnlimited = !isLocked && cap == null
        val used = when {
            isLocked -> 0L
            isUnlimited -> maxOf(walletUsed, betaUsed)
            else -> walletUsed.coerceIn(0L, cap ?: 0L)
        }
        val percent = when {
            isLocked -> 0.0
            isUnlimited -> 0.0
            cap != null && cap > 0L -> ((used.toDouble() / cap.toDouble()) * 100.0).coerceIn(0.0, 100.0)
            else -> 0.0
        }
        val countdown = if (!isLocked && !isUnlimited && cap != null && cap > 0L && used >= cap) {
            wallet.formatResetCountdownFor(model)
        } else {
            ""
        }
        return AiModelUsageSummary(
            model = model,
            tokensUsed = used,
            tokenCap = cap,
            percentUsed = percent,
            isLockedForTier = isLocked,
            isUnlimitedForTier = isUnlimited,
            resetCountdown = countdown
        )
    }

    fun buildAllBetaModelsUsage(
        wallet: com.adamixeraiop.android.eclipsehome.data.model.WalletUiState,
        betaTokensByModel: Map<String, Long>
    ): List<AiModelUsageSummary> =
        com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel.availableForBuild(isBetaBuild = true)
            .map { model -> computeForModel(model, wallet, betaTokensByModel) }

    fun formatPercentUsed(summary: AiModelUsageSummary): String {
        if (summary.isLockedForTier) return "Locked"
        if (summary.isUnlimitedForTier) return "0% (Unlimited)"
        val used = summary.tokensUsed
        val p = summary.percentUsed
        if (used <= 0L || p <= 0.0) return "0%"
        if (p >= 99.995) return "100%"
        if (p < 0.01) return "<0.01%"
        if (p < 1.0) return String.format(java.util.Locale.US, "%.2f%%", p)
        val oneDecimal = String.format(java.util.Locale.US, "%.1f", p)
        return if (oneDecimal.endsWith(".0")) {
            "${oneDecimal.dropLast(2)}%"
        } else {
            "$oneDecimal%"
        }
    }

    fun formatTokensUsedLine(summary: AiModelUsageSummary): String {
        val limits = com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
        val reqLabel = limits.betaMinimumSubscriptionTierFor(summary.model).label
        return when {
            summary.isLockedForTier -> "Requires $reqLabel"
            summary.isUnlimitedForTier -> "${limits.formatFullTokenCount(summary.tokensUsed)} tokens used • Unlimited"
            summary.tokenCap != null -> "${limits.formatFullTokenCount(summary.tokensUsed)} / ${limits.formatCompactTokenCount(summary.tokenCap)} tokens used"
            else -> "${limits.formatFullTokenCount(summary.tokensUsed)} tokens used"
        }
    }

    fun upgradeTargetsFor(
        wallet: com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
    ): List<com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier> =
        com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier.upgradeTargetsAbove(
            wallet.subscriptionTier
        )

    fun showUpgradeFullPremiumCard(wallet: com.adamixeraiop.android.eclipsehome.data.model.WalletUiState): Boolean =
        !wallet.isFullPremium

    fun showUpgradePremiumLiteCard(wallet: com.adamixeraiop.android.eclipsehome.data.model.WalletUiState): Boolean =
        !wallet.hasPremiumLiteOrFull
}

class BetaFeaturesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _state = MutableStateFlow(loadInternal())
    val state: StateFlow<BetaFeaturesSnapshot> = _state.asStateFlow()

    private fun loadInternal(): BetaFeaturesSnapshot {
        val raw = prefs.getString(KEY_SNAPSHOT, null)
        val parsed = if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<BetaFeaturesSnapshot>(raw) }.getOrNull()
        } else null
        val base = parsed ?: BetaFeaturesSnapshot()
        val today = currentEpochDay()
        return if (base.runtimeEpochDay != today) {
            base.copy(runtimeEpochDay = today, runtimeMinutesByDevice = emptyMap())
        } else {
            base
        }
    }

    private fun persist(next: BetaFeaturesSnapshot) {
        _state.value = next
        prefs.edit().putString(KEY_SNAPSHOT, json.encodeToString(next)).apply()
    }

    fun setConfirmHighRiskAiActions(enabled: Boolean) {
        persist(_state.value.copy(confirmHighRiskAiActions = enabled))
    }

    fun setEcoModeLocalRoutingEnabled(enabled: Boolean) {
        persist(_state.value.copy(ecoModeLocalRoutingEnabled = enabled))
    }

    fun setNotifScheduledActions(enabled: Boolean) {
        persist(_state.value.copy(notifScheduledActions = enabled))
    }

    fun setNotifAiResponses(enabled: Boolean) {
        persist(_state.value.copy(notifAiResponses = enabled))
    }

    fun setNotifProductUpdates(enabled: Boolean) {
        persist(_state.value.copy(notifProductUpdates = enabled))
    }

    fun setNotifSuggestions(enabled: Boolean) {
        persist(_state.value.copy(notifSuggestions = enabled))
    }

    fun setAiThemeFollowSystem(followSystem: Boolean) {
        persist(_state.value.copy(aiThemeFollowSystem = followSystem))
    }

    fun setShowMediaWatermark(enabled: Boolean) {
        persist(_state.value.copy(showMediaWatermark = enabled))
    }

    fun recordAiModelTokens(modelId: String, tokens: Int) {
        if (modelId.isBlank() || tokens <= 0) return
        val nextMap = _state.value.aiModelTokensUsed.toMutableMap()
        val prev = nextMap[modelId] ?: 0L
        nextMap[modelId] = (prev + tokens.toLong()).coerceAtLeast(0L)
        persist(_state.value.copy(aiModelTokensUsed = nextMap))
    }

    fun refundAiModelTokens(modelId: String, tokens: Int) {
        if (modelId.isBlank() || tokens <= 0) return
        val nextMap = _state.value.aiModelTokensUsed.toMutableMap()
        val prev = nextMap[modelId] ?: 0L
        nextMap[modelId] = (prev - tokens.toLong()).coerceAtLeast(0L)
        persist(_state.value.copy(aiModelTokensUsed = nextMap))
    }

    fun savePlace(place: SavedMapPlace) {
        val clean = place.copy(
            label = place.label.trim().ifBlank { place.category.label }.take(48),
            notes = place.notes.trim().take(120)
        )
        val current = _state.value.savedPlaces
        val updated = if (clean.category == SavedPlaceCategory.HOME || clean.category == SavedPlaceCategory.WORK) {
            current.filterNot { it.id == clean.id || it.category == clean.category } + clean
        } else {
            current.filterNot { it.id == clean.id } + clean
        }
        persist(_state.value.copy(savedPlaces = updated))
    }

    fun removePlace(placeId: String) {
        persist(_state.value.copy(savedPlaces = _state.value.savedPlaces.filterNot { it.id == placeId }))
    }

    fun savePinnedPrompt(prompt: PinnedAiPrompt) {
        val cleanTitle = prompt.title.trim().take(32)
        val cleanText = prompt.promptText.trim().take(240)
        if (cleanTitle.isBlank() || cleanText.isBlank()) return
        val highRisk = prompt.isHighRisk || EnergyTelemetryEngine.isHighRiskCommand(cleanText)
        val clean = prompt.copy(title = cleanTitle, promptText = cleanText, isHighRisk = highRisk)
        val current = _state.value.pinnedPrompts
        val updated = current.filterNot { it.id == clean.id } + clean
        persist(_state.value.copy(pinnedPrompts = updated))
    }

    fun removePinnedPrompt(promptId: String) {
        persist(_state.value.copy(pinnedPrompts = _state.value.pinnedPrompts.filterNot { it.id == promptId }))
    }

    fun saveEnergySchedule(rule: EnergyScheduleRule) {
        val clean = rule.copy(title = rule.title.trim().ifBlank { rule.kind.label }.take(64))
        val updated = _state.value.energySchedules.filterNot { it.id == clean.id } + clean
        persist(_state.value.copy(energySchedules = updated))
    }

    fun toggleEnergySchedule(ruleId: String, enabled: Boolean) {
        val updated = _state.value.energySchedules.map {
            if (it.id == ruleId) it.copy(enabled = enabled) else it
        }
        persist(_state.value.copy(energySchedules = updated))
    }

    fun removeEnergySchedule(ruleId: String) {
        persist(_state.value.copy(energySchedules = _state.value.energySchedules.filterNot { it.id == ruleId }))
    }

    fun recordActiveDevicesRuntime(activeDeviceIds: Collection<String>, deltaMinutes: Int = 5) {
        if (activeDeviceIds.isEmpty() || deltaMinutes <= 0) return
        val today = currentEpochDay()
        val snap = _state.value
        val baseMap = if (snap.runtimeEpochDay == today) snap.runtimeMinutesByDevice else emptyMap()
        val nextMap = baseMap.toMutableMap()
        activeDeviceIds.forEach { id ->
            val current = nextMap[id] ?: 0
            nextMap[id] = (current + deltaMinutes).coerceAtMost(24 * 60)
        }
        persist(snap.copy(runtimeEpochDay = today, runtimeMinutesByDevice = nextMap))
    }

    companion object {
        const val PREFS_NAME = "eclipse_beta_features_v1"
        private const val KEY_SNAPSHOT = "beta_snapshot_json"
        private val secureRandom = SecureRandom()
        private const val RARE_MODULUS = 1_000_000_000

        @Volatile
        private var instance: BetaFeaturesStore? = null

        fun getInstance(context: Context): BetaFeaturesStore =
            instance ?: synchronized(this) {
                instance ?: BetaFeaturesStore(context.applicationContext).also { instance = it }
            }

        fun defaultPinnedPrompts(): List<PinnedAiPrompt> = listOf(
            PinnedAiPrompt(
                id = "preset_lock_doors",
                title = "Lock all doors",
                promptText = "Lock all doors",
                iconKey = "lock",
                isHighRisk = true
            ),
            PinnedAiPrompt(
                id = "preset_living_room_off",
                title = "Turn off living room",
                promptText = "Turn off living room lights and devices",
                iconKey = "light_off",
                isHighRisk = false
            ),
            PinnedAiPrompt(
                id = "preset_navigate_home",
                title = "Navigate home",
                promptText = "Navigate home",
                iconKey = "map",
                isHighRisk = false
            ),
            PinnedAiPrompt(
                id = "preset_energy_audit",
                title = "Energy check",
                promptText = "Show active power usage and spot idling devices",
                iconKey = "energy",
                isHighRisk = false
            )
        )

        private fun currentEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

        internal fun formatHouseholdDisplayLabel(
            rawName: String,
            isBetaBuild: Boolean = BuildConfig.IS_BETA_BUILD,
            rollOverride: Int? = null
        ): String {
            if (!isBetaBuild) return rawName
            val roll = rollOverride ?: secureRandom.nextInt(RARE_MODULUS)
            if (roll != 0) return rawName
            return when {
                rawName.equals("Eclipse Resident", ignoreCase = true) ||
                    rawName.equals("Eclipse Residence", ignoreCase = true) -> "Elcipse Redisent"
                rawName.equals("Eclipse Local Home", ignoreCase = true) -> "Elcipse Lodal Hone"
                else -> rawName
            }
        }
    }
}
