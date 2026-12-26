package com.adamixeraiop.android.eclipsehome.core

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.EncryptedWalletPayload
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftType
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Locale
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM + HMAC-SHA256 encrypted wallet store.
 * Prevents local tampering with coin balances, daily streaks, token pool resets, or Premium flags.
 */
class EncryptedWalletStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Any()
    private val persistExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "eclipse-wallet-io").apply { isDaemon = true }
    }

    @Volatile
    private var cachedAesKey: SecretKey? = null

    @Volatile
    private var cachedHmacKey: SecretKey? = null

    private val _walletState = MutableStateFlow(WalletUiState())
    val walletState: StateFlow<WalletUiState> = _walletState.asStateFlow()

    private var activeUserId: String = ""
    private var activeEmail: String = ""
    private var activeEmailVerified: Boolean = false
    private var cachedPayload: EncryptedWalletPayload = EncryptedWalletPayload()
    private var lastForegroundTickElapsedMs: Long = 0L
    private var lastSessionOpenElapsedMs: Long = 0L

    fun loadForUser(
        userId: String,
        email: String,
        emailVerified: Boolean
    ): WalletUiState = synchronized(lock) {
        val incomingEmail = email.trim().lowercase(Locale.ROOT)
        val sameUser = activeUserId == userId
        activeUserId = userId
        activeEmail = when {
            incomingEmail.isNotBlank() -> incomingEmail
            sameUser && activeEmail.isNotBlank() -> activeEmail
            else -> ""
        }
        activeEmailVerified = emailVerified

        val initialRead = readDecryptedPayloadLocked(userId)
        val integrityOk = initialRead != null
        val effectiveEmail = activeEmail.ifBlank { initialRead?.normalizedEmail.orEmpty().trim().lowercase(Locale.ROOT) }
        if (effectiveEmail.isNotBlank()) {
            activeEmail = effectiveEmail
        }
        var payload = if (initialRead == null) {
            EncryptedWalletPayload(
                userId = userId,
                normalizedEmail = effectiveEmail,
                todayEpochDay = effectiveEpochDayLocked(null),
                lastTokenRefillEpochMs = safeNowMsLocked(null)
            )
        } else {
            initialRead.copy(normalizedEmail = effectiveEmail)
        }

        payload = applyEntitlementAndHourlyResetLocked(payload)
        val changed = initialRead == null || payload != initialRead
        cachedPayload = payload
        if (changed) {
            persistEncryptedLocked(payload)
        }
        emitStateLocked(payload, integrityOk)
    }

    fun onForegroundSessionStart(): WalletUiState = synchronized(lock) {
        if (activeUserId.isBlank()) return _walletState.value
        val nowElapsed = SystemClock.elapsedRealtime()
        lastForegroundTickElapsedMs = nowElapsed

        // Prevent rapid open spamming (< 1.5s) from counting as multiple deliberate opens,
        // while counting normal app opens cleanly toward the 15-opens/day streak threshold.
        val countOpen = lastSessionOpenElapsedMs == 0L || (nowElapsed - lastSessionOpenElapsedMs) >= 1500L
        if (countOpen) {
            lastSessionOpenElapsedMs = nowElapsed
        }

        val before = cachedPayload
        var payload = rollDayIfNeededLocked(before)
        payload = applyTokenRefillIfDueLocked(payload)
        if (countOpen) {
            payload = payload.copy(todayOpenCount = (payload.todayOpenCount + 1).coerceAtMost(500))
        }
        payload = evaluateDailyStreakLocked(payload)
        if (payload == before) {
            return _walletState.value
        }
        cachedPayload = payload
        persistEncryptedLocked(payload)
        emitStateLocked(payload, true)
    }

    fun onForegroundTick(): WalletUiState = synchronized(lock) {
        if (activeUserId.isBlank()) return _walletState.value
        val nowElapsed = SystemClock.elapsedRealtime()
        val deltaSec = if (lastForegroundTickElapsedMs > 0L) {
            ((nowElapsed - lastForegroundTickElapsedMs) / 1000L).coerceIn(0L, 15L)
        } else {
            0L
        }
        lastForegroundTickElapsedMs = nowElapsed

        val before = cachedPayload
        var payload = rollDayIfNeededLocked(before)
        payload = applyTokenRefillIfDueLocked(payload)
        if (deltaSec > 0L) {
            val totalSecondsForCoin = payload.activeSecondsTowardCoin + deltaSec
            val secPerCoin = EclipsePlanLimits.secondsPerCoin()
            val earnedHours = (totalSecondsForCoin / secPerCoin).toInt()
            val remainderSeconds = totalSecondsForCoin % secPerCoin
            val hourlyCoins = earnedHours * EclipsePlanLimits.COINS_PER_ACTIVE_HOUR
            payload = payload.copy(
                todayActiveSeconds = (payload.todayActiveSeconds + deltaSec).coerceAtMost(86_400L),
                activeSecondsTowardCoin = remainderSeconds,
                coins = (payload.coins + hourlyCoins).coerceAtMost(1_000_000)
            )
        }
        payload = evaluateDailyStreakLocked(payload)
        cachedPayload = payload

        // Avoid emitting root UI recompositions and running crypto disk writes every 5 seconds
        // unless a meaningful milestone (streak completion, coin award, day rollover, or refill) occurred.
        val milestoneChanged = payload.todayStreakRewarded != before.todayStreakRewarded ||
            payload.streakDays != before.streakDays ||
            payload.coins != before.coins ||
            payload.yearlyStreakRewardClaimed != before.yearlyStreakRewardClaimed ||
            payload.todayEpochDay != before.todayEpochDay ||
            payload.freeTokensRemaining != before.freeTokensRemaining
        if (!milestoneChanged) {
            return _walletState.value
        }
        persistEncryptedLocked(payload)
        emitStateLocked(payload, true)
    }

    fun flushActiveProgress(): WalletUiState = synchronized(lock) {
        if (activeUserId.isBlank()) return _walletState.value
        val payload = cachedPayload
        persistEncryptedLocked(payload)
        emitStateLocked(payload, true)
    }

    fun claimGoogleSignInBonusIfEligible(): Pair<WalletUiState, Boolean> = synchronized(lock) {
        if (activeUserId.isBlank() || activeUserId == "guest_local" || activeEmail.isBlank()) {
            return _walletState.value to false
        }
        if (cachedPayload.googleSignInBonusClaimed) {
            return _walletState.value to false
        }
        val updated = applyEntitlementAndHourlyResetLocked(
            cachedPayload.copy(
                coins = (cachedPayload.coins + EclipsePlanLimits.GOOGLE_SIGNIN_BONUS_COINS).coerceAtMost(1_000_000),
                googleSignInBonusClaimed = true
            )
        )
        cachedPayload = updated
        persistEncryptedLocked(updated)
        return emitStateLocked(updated, true) to true
    }

    private fun sharedPoolCapFor(payload: EncryptedWalletPayload): Int = when (payload.tier) {
        EclipseTier.FREE -> EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
        EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
        EclipseTier.PREMIUM_FULL -> EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
    }

    private fun resetCooldownMsFor(payload: EncryptedWalletPayload): Long =
        EclipsePlanLimits.tokenResetCooldownMs(payload.subscriptionTier)

    private fun formatResetWindow(cooldownMs: Long): String {
        if (cooldownMs <= 0L) return "now"
        return EclipsePlanLimits.formatDurationShort(cooldownMs)
    }

    private fun formatRemainingDuration(ms: Long): String {
        val diff = ms.coerceAtLeast(0L)
        if (diff == 0L) return "now"
        val totalMin = ((diff + 59_999L) / 60_000L).toInt()
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m.coerceAtLeast(1)}m"
        }
    }

    fun canUseSharedFreePool(requiredTokens: Int = 1): Boolean = synchronized(lock) {
        val refreshed = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (refreshed != cachedPayload) {
            cachedPayload = refreshed
            persistEncryptedLocked(refreshed)
            emitStateLocked(refreshed, true)
        }
        if (refreshed.isFullPremium) return true
        val need = requiredTokens.coerceAtLeast(1).toLong()
        EclipseAiModel.availableForBuild().any { model ->
            val cap = EclipsePlanLimits.modelCapFor(model, refreshed.subscriptionTier)
            when {
                model == EclipseAiModel.CARBON -> true
                !EclipsePlanLimits.canAccessModel(model, refreshed.subscriptionTier) -> false
                cap == null -> true
                cap <= 0L -> false
                else -> (cap - usedForModelLocked(refreshed, model)) >= need
            }
        }
    }

    fun tryReserveTokensForModel(model: EclipseAiModel, tokenCost: Int): Result<WalletUiState> = synchronized(lock) {
        var payload = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (payload.isFullPremium || model == EclipseAiModel.CARBON) {
            if (payload != cachedPayload) {
                cachedPayload = payload
                persistEncryptedLocked(payload)
            }
            return Result.success(emitStateLocked(payload, true))
        }

        if (!EclipsePlanLimits.canAccessModel(model, payload.subscriptionTier)) {
            val reqTier = EclipsePlanLimits.betaMinimumSubscriptionTierFor(model)
            val deltaCost = EclipseSubscriptionTier.upgradeCostCoins(payload.subscriptionTier, reqTier)
            val reqMessage = "${model.displayName} requires ${reqTier.label} (${reqTier.coinCost} coins, $deltaCost coins from your current plan)."
            return Result.failure(IllegalStateException(reqMessage))
        }

        val cost = tokenCost.coerceAtLeast(1).toLong()
        val cap = EclipsePlanLimits.modelCapFor(model, payload.subscriptionTier)
            ?: return Result.success(emitStateLocked(payload, true))
        val capFmt = EclipsePlanLimits.formatCompactTokenCount(cap)
        val modelRem = remainingModelCurrencyLocked(payload, model)
        val now = safeNowMsLocked(payload)
        val cooldownMs = resetCooldownMsFor(payload)

        if (modelRem <= 0L || modelRem < cost) {
            val existingReachedAt = payload.modelLimitReachedAtMs[model.id] ?: 0L
            val nextTimers = if (modelRem <= 0L && existingReachedAt <= 0L) {
                payload.modelLimitReachedAtMs + (model.id to now)
            } else {
                payload.modelLimitReachedAtMs
            }
            if (nextTimers != payload.modelLimitReachedAtMs) {
                payload = payload.copy(modelLimitReachedAtMs = nextTimers)
                cachedPayload = payload
                persistEncryptedLocked(payload)
            } else if (payload != cachedPayload) {
                cachedPayload = payload
                persistEncryptedLocked(payload)
            }
            emitStateLocked(payload, true)

            val reachedAt = payload.modelLimitReachedAtMs[model.id] ?: 0L
            val resetText = if (modelRem <= 0L && reachedAt > 0L) {
                val leftMs = (reachedAt + cooldownMs) - now
                "Resets to $capFmt tokens in ${formatRemainingDuration(leftMs)}."
            } else {
                val remFmt = EclipsePlanLimits.formatCompactTokenCount(modelRem)
                "Need ${EclipsePlanLimits.formatFullTokenCount(cost)} tokens, only $remFmt left on ${model.shortTitle}. Once at 0, ${model.shortTitle} resets to $capFmt after ${formatResetWindow(cooldownMs)}."
            }
            return Result.failure(
                IllegalStateException(
                    "${model.displayName} stopped: limit of $capFmt tokens reached (1 token = 1 letter). $resetText Upgrade to Premium for unlimited access."
                )
            )
        }

        val nextUsed = (usedForModelLocked(payload, model) + cost).coerceIn(0L, cap)
        val nextRem = (cap - nextUsed).coerceAtLeast(0L)
        val nextTimers = if (nextRem <= 0L) {
            val existing = payload.modelLimitReachedAtMs[model.id] ?: 0L
            payload.modelLimitReachedAtMs + (model.id to (if (existing > 0L) existing else now))
        } else {
            payload.modelLimitReachedAtMs - model.id
        }
        payload = withSetModelUsageLocked(
            payload = payload.copy(
                modelLimitReachedAtMs = nextTimers,
                lastTokenRefillEpochMs = payload.lastTokenRefillEpochMs.takeIf { it > 0L } ?: now
            ),
            model = model,
            used = nextUsed
        )
        cachedPayload = payload
        persistEncryptedLocked(payload)
        Result.success(emitStateLocked(payload, true))
    }

    fun refundReservedTokensForModel(model: EclipseAiModel, tokenCost: Int): WalletUiState = synchronized(lock) {
        if (tokenCost <= 0 || cachedPayload.isFullPremium || model == EclipseAiModel.CARBON) {
            return _walletState.value
        }
        val cap = EclipsePlanLimits.modelCapFor(model, cachedPayload.subscriptionTier) ?: return _walletState.value
        if (cap <= 0L) return _walletState.value
        val nextUsed = (usedForModelLocked(cachedPayload, model) - tokenCost.toLong()).coerceIn(0L, cap)
        val nextRem = (cap - nextUsed).coerceAtLeast(0L)
        val nextTimers = if (nextRem > 0L) {
            cachedPayload.modelLimitReachedAtMs - model.id
        } else {
            cachedPayload.modelLimitReachedAtMs
        }
        val updated = withSetModelUsageLocked(
            payload = cachedPayload.copy(modelLimitReachedAtMs = nextTimers),
            model = model,
            used = nextUsed
        )
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun consumeFreePoolTokens(tokensUsed: Int): WalletUiState = synchronized(lock) {
        val payload = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (payload != cachedPayload) {
            cachedPayload = payload
            persistEncryptedLocked(payload)
        }
        emitStateLocked(payload, true)
    }

    private fun usedForModelLocked(payload: EncryptedWalletPayload, model: EclipseAiModel): Long = when (model) {
        EclipseAiModel.HELIUM -> payload.heliumTokensUsed
        EclipseAiModel.HYDROGEN -> payload.hydrogenTokensUsed
        EclipseAiModel.RADIUM -> payload.radiumTokensUsed
        EclipseAiModel.URANIUM -> payload.uraniumTokensUsed
        EclipseAiModel.LIGHT_3_5 -> payload.light35TokensUsed
        EclipseAiModel.WAVE_3_7 -> payload.wave37TokensUsed
        EclipseAiModel.PORTAL_3_9 -> payload.portal39TokensUsed
        EclipseAiModel.OMNIMATER_4_7 -> payload.omnimater47TokensUsed
        EclipseAiModel.HPS_4_5 -> payload.hps45TokensUsed
        EclipseAiModel.ENERGY_4_9 -> payload.energy49TokensUsed
        else -> 0L
    }

    private fun remainingModelCurrencyLocked(payload: EncryptedWalletPayload, model: EclipseAiModel): Long {
        if (payload.isFullPremium) return Long.MAX_VALUE
        val cap = EclipsePlanLimits.modelCapFor(model, payload.subscriptionTier) ?: return Long.MAX_VALUE
        if (cap <= 0L) return 0L
        return (cap - usedForModelLocked(payload, model)).coerceAtLeast(0L)
    }

    private fun withSetModelUsageLocked(
        payload: EncryptedWalletPayload,
        model: EclipseAiModel,
        used: Long
    ): EncryptedWalletPayload {
        val safe = used.coerceAtLeast(0L)
        return when (model) {
            EclipseAiModel.HELIUM -> payload.copy(heliumTokensUsed = safe)
            EclipseAiModel.HYDROGEN -> payload.copy(hydrogenTokensUsed = safe)
            EclipseAiModel.RADIUM -> payload.copy(radiumTokensUsed = safe)
            EclipseAiModel.URANIUM -> payload.copy(uraniumTokensUsed = safe)
            EclipseAiModel.LIGHT_3_5 -> payload.copy(light35TokensUsed = safe)
            EclipseAiModel.WAVE_3_7 -> payload.copy(wave37TokensUsed = safe)
            EclipseAiModel.PORTAL_3_9 -> payload.copy(portal39TokensUsed = safe)
            EclipseAiModel.OMNIMATER_4_7 -> payload.copy(omnimater47TokensUsed = safe)
            EclipseAiModel.HPS_4_5 -> payload.copy(hps45TokensUsed = safe)
            EclipseAiModel.ENERGY_4_9 -> payload.copy(energy49TokensUsed = safe)
            else -> payload
        }
    }

    private fun withAllModelUsageResetLocked(payload: EncryptedWalletPayload): EncryptedWalletPayload =
        payload.copy(
            heliumTokensUsed = 0L,
            hydrogenTokensUsed = 0L,
            radiumTokensUsed = 0L,
            uraniumTokensUsed = 0L,
            light35TokensUsed = 0L,
            wave37TokensUsed = 0L,
            portal39TokensUsed = 0L,
            omnimater47TokensUsed = 0L,
            hps45TokensUsed = 0L,
            energy49TokensUsed = 0L,
            modelLimitReachedAtMs = emptyMap(),
            tokenLimitReachedAtMs = 0L
        )

    fun redeemSubscriptionTier(targetTier: EclipseSubscriptionTier): Result<WalletUiState> = synchronized(lock) {
        val current = applyEntitlementAndHourlyResetLocked(cachedPayload)
        val currentSubTier = current.subscriptionTier
        if (targetTier.rank <= currentSubTier.rank) {
            return Result.success(emitStateLocked(current, true))
        }
        val cost = EclipseSubscriptionTier.upgradeCostCoins(currentSubTier, targetTier)
        if (current.coins < cost) {
            return Result.failure(
                IllegalStateException(
                    "Need $cost coins to upgrade to ${targetTier.label} (you have ${current.coins} coins)."
                )
            )
        }
        val upgraded = applyEntitlementAndHourlyResetLocked(
            withAllModelUsageResetLocked(
                current.copy(
                    coins = (current.coins - cost).coerceAtLeast(0),
                    subscriptionTierId = targetTier.id,
                    premiumLiteUnlocked = targetTier.hasLiteOrHigher,
                    premiumUnlocked = targetTier.isFullPremiumTier,
                    freeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
                )
            )
        )
        cachedPayload = upgraded
        persistEncryptedLocked(upgraded)
        Result.success(emitStateLocked(upgraded, true))
    }

    fun redeemPremiumLiteWithCoins(): Result<WalletUiState> =
        redeemSubscriptionTier(EclipseSubscriptionTier.LITE)

    fun redeemPremiumWithCoins(): Result<WalletUiState> =
        redeemSubscriptionTier(EclipseSubscriptionTier.ULTRA)

    fun startSevenDayTrial(): Result<WalletUiState> = synchronized(lock) {
        if (activeUserId.isBlank() || activeUserId == "guest_local") {
            return Result.failure(IllegalStateException("Sign in to start your 7-day Premium trial."))
        }
        val current = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (current.trialStartedAtMs > 0L) {
            return Result.failure(IllegalStateException("Your 7-day Premium trial has already been used."))
        }
        if (current.isFullPremium) {
            return Result.success(emitStateLocked(current, true))
        }
        val now = safeNowMsLocked(current)
        val expiresAt = now + EclipsePlanLimits.PREMIUM_TRIAL_DURATION_MS
        val updated = applyEntitlementAndHourlyResetLocked(
            current.copy(
                trialStartedAtMs = now,
                trialExpiresAtMs = expiresAt,
                trialPromptDismissed = true,
                trialExpiredPopupShown = false,
                freeTokensRemaining = maxOf(current.freeTokensRemaining, EclipsePlanLimits.LITE_SHARED_TOKEN_CAP)
            )
        )
        cachedPayload = updated
        persistEncryptedLocked(updated)
        Result.success(emitStateLocked(updated, true))
    }

    fun dismissTrialPrompt(): WalletUiState = synchronized(lock) {
        if (cachedPayload.trialPromptDismissed) return _walletState.value
        val updated = cachedPayload.copy(trialPromptDismissed = true)
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun markTrialExpiredPopupShown(): WalletUiState = synchronized(lock) {
        if (cachedPayload.trialExpiredPopupShown) return _walletState.value
        val updated = cachedPayload.copy(trialExpiredPopupShown = true)
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun spendCoinsForGift(costCoins: Int): Result<WalletUiState> = synchronized(lock) {
        val current = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (costCoins <= 0 || isVerifiedOwnerEmail()) {
            return Result.success(emitStateLocked(current, true))
        }
        if (current.coins < costCoins) {
            return Result.failure(IllegalStateException("You need more coins"))
        }
        val updated = current.copy(coins = (current.coins - costCoins).coerceAtLeast(0))
        cachedPayload = updated
        persistEncryptedLocked(updated)
        Result.success(emitStateLocked(updated, true))
    }

    fun refundGiftCoins(costCoins: Int): WalletUiState = synchronized(lock) {
        if (costCoins <= 0 || isVerifiedOwnerEmail()) {
            return _walletState.value
        }
        val updated = cachedPayload.copy(coins = (cachedPayload.coins + costCoins).coerceAtMost(1_000_000))
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun consumeFreeGiftingCredit(): Result<WalletUiState> = synchronized(lock) {
        val current = applyEntitlementAndHourlyResetLocked(cachedPayload)
        val now = safeNowMsLocked(current)
        if (current.giftedFreeGiftingPermanent || (current.giftedFreeGiftingUntilMs > 0L && now < current.giftedFreeGiftingUntilMs)) {
            return Result.success(emitStateLocked(current, true))
        }
        if (current.giftedFreeGiftingCredits <= 0) {
            return Result.failure(IllegalStateException("No Free Gifting credits remaining."))
        }
        val updated = current.copy(giftedFreeGiftingCredits = (current.giftedFreeGiftingCredits - 1).coerceAtLeast(0))
        cachedPayload = updated
        persistEncryptedLocked(updated)
        Result.success(emitStateLocked(updated, true))
    }

    fun refundFreeGiftingCredit(): WalletUiState = synchronized(lock) {
        val current = cachedPayload
        val updated = current.copy(giftedFreeGiftingCredits = (current.giftedFreeGiftingCredits + 1).coerceAtMost(1_000))
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun applyReceivedGift(
        giftType: GiftType,
        duration: GiftDuration,
        durationDays: Int = 0,
        claimedGiftId: String = "",
        creditCount: Int = 1
    ): WalletUiState = synchronized(lock) {
        val current = cachedPayload
        val now = safeNowMsLocked(current)
        val addMillis = if (durationDays > 0) {
            durationDays.toLong() * 24L * 60L * 60L * 1000L
        } else {
            EclipsePlanLimits.GIFT_DURATION_ONE_YEAR_MS
        }
        val resolvedGiftId = claimedGiftId.trim().take(128).ifBlank { current.lastClaimedGiftId }
        val updated = when (giftType) {
            GiftType.PREMIUM_FULL -> {
                if (duration == GiftDuration.PERMANENT) {
                    current.copy(
                        giftedPremiumPermanent = true,
                        premiumUnlocked = true,
                        premiumLiteUnlocked = true,
                        lastClaimedGiftId = resolvedGiftId
                    )
                } else {
                    val base = maxOf(now, current.giftedPremiumUntilMs)
                    current.copy(
                        giftedPremiumUntilMs = base + addMillis,
                        lastClaimedGiftId = resolvedGiftId
                    )
                }
            }
            GiftType.PREMIUM_LITE -> {
                if (duration == GiftDuration.PERMANENT) {
                    current.copy(
                        giftedLitePermanent = true,
                        premiumLiteUnlocked = true,
                        lastClaimedGiftId = resolvedGiftId
                    )
                } else {
                    val base = maxOf(now, current.giftedLiteUntilMs)
                    current.copy(
                        giftedLiteUntilMs = base + addMillis,
                        lastClaimedGiftId = resolvedGiftId
                    )
                }
            }
            GiftType.FREE_GIFTING -> {
                if (duration == GiftDuration.PERMANENT) {
                    current.copy(
                        giftedFreeGiftingPermanent = true,
                        lastClaimedGiftId = resolvedGiftId
                    )
                } else {
                    val creditsToAdd = creditCount.coerceIn(1, EclipsePlanLimits.GIFT_FREE_GIFTING_MAX_CREDITS_PER_GIFT)
                    current.copy(
                        giftedFreeGiftingCredits = (current.giftedFreeGiftingCredits + creditsToAdd).coerceAtMost(1_000),
                        lastClaimedGiftId = resolvedGiftId
                    )
                }
            }
            GiftType.TIER_LITE,
            GiftType.TIER_ESSENTIAL,
            GiftType.TIER_PLUS,
            GiftType.TIER_PRO,
            GiftType.TIER_MAX,
            GiftType.TIER_ULTRA -> {
                val targetTier = giftType.subscriptionTierOrNull ?: EclipseSubscriptionTier.LITE
                val isUltra = targetTier == EclipseSubscriptionTier.ULTRA
                val existingGiftedTier = EclipseSubscriptionTier.fromIdOrNull(current.giftedTierId) ?: EclipseSubscriptionTier.FREE
                val keepHigherId = EclipseSubscriptionTier.highestOf(existingGiftedTier, targetTier).id
                if (duration == GiftDuration.PERMANENT) {
                    val nextSubTier = EclipseSubscriptionTier.highestOf(current.subscriptionTier, targetTier)
                    current.copy(
                        subscriptionTierId = nextSubTier.id,
                        giftedTierId = keepHigherId,
                        giftedTierPermanent = true,
                        premiumLiteUnlocked = true,
                        premiumUnlocked = current.premiumUnlocked || isUltra,
                        giftedLitePermanent = current.giftedLitePermanent || !isUltra,
                        giftedPremiumPermanent = current.giftedPremiumPermanent || isUltra,
                        lastClaimedGiftId = resolvedGiftId
                    )
                } else {
                    val sameOrHigherTimedBase = if (existingGiftedTier.rank >= targetTier.rank && current.giftedTierUntilMs > now) {
                        current.giftedTierUntilMs
                    } else {
                        now
                    }
                    current.copy(
                        giftedTierId = keepHigherId,
                        giftedTierUntilMs = maxOf(current.giftedTierUntilMs, sameOrHigherTimedBase + addMillis),
                        giftedLiteUntilMs = if (!isUltra) maxOf(now, current.giftedLiteUntilMs) + addMillis else current.giftedLiteUntilMs,
                        giftedPremiumUntilMs = if (isUltra) maxOf(now, current.giftedPremiumUntilMs) + addMillis else current.giftedPremiumUntilMs,
                        lastClaimedGiftId = resolvedGiftId
                    )
                }
            }
        }
        val finalPayload = applyEntitlementAndHourlyResetLocked(updated)
        cachedPayload = finalPayload
        persistEncryptedLocked(finalPayload)
        emitStateLocked(finalPayload, true)
    }

    fun applyReceivedGift(
        tier: EclipseTier,
        duration: GiftDuration,
        durationDays: Int = 0,
        claimedGiftId: String = ""
    ): WalletUiState {
        if (tier == EclipseTier.FREE) {
            return synchronized(lock) { emitStateLocked(applyEntitlementAndHourlyResetLocked(cachedPayload), true) }
        }
        return applyReceivedGift(
            giftType = GiftType.fromTier(tier),
            duration = duration,
            durationDays = durationDays,
            claimedGiftId = claimedGiftId
        )
    }

    fun setLastClaimedGiftId(giftId: String) {
        synchronized(lock) {
            val clean = giftId.trim().take(128)
            if (clean.isBlank() || cachedPayload.lastClaimedGiftId == clean) return
            val updated = cachedPayload.copy(lastClaimedGiftId = clean)
            cachedPayload = updated
            persistEncryptedLocked(updated)
        }
    }

    fun mergeWithCloudWallet(
        cloudCoins: Int,
        cloudStreakDays: Int,
        cloudLastStreakEpochDay: Long,
        cloudGoogleBonusClaimed: Boolean,
        cloudPremiumLiteUnlocked: Boolean,
        cloudPremiumUnlocked: Boolean,
        cloudLifetimeOwner: Boolean,
        cloudFreeTokensRemaining: Int,
        cloudLastRefillEpochMs: Long,
        cloudServerTimestampMs: Long,
        cloudTrialStartedAtMs: Long = 0L,
        cloudTrialExpiresAtMs: Long = 0L,
        cloudTrialPromptDismissed: Boolean = false,
        cloudTrialExpiredPopupShown: Boolean = false,
        cloudGiftedLiteUntilMs: Long = 0L,
        cloudGiftedPremiumUntilMs: Long = 0L,
        cloudGiftedLitePermanent: Boolean = false,
        cloudGiftedPremiumPermanent: Boolean = false,
        cloudGiftedFreeGiftingUntilMs: Long = 0L,
        cloudGiftedFreeGiftingCredits: Int = 0,
        cloudGiftedFreeGiftingPermanent: Boolean = false,
        cloudLastClaimedGiftId: String = "",
        cloudYearlyStreakRewardClaimed: Boolean = false,
        cloudYearlyStreakPremiumUntilMs: Long = 0L,
        cloudTokenLimitReachedAtMs: Long = 0L,
        cloudModelTokensUsed: Map<String, Long> = emptyMap(),
        cloudModelLimitReachedAtMs: Map<String, Long> = emptyMap(),
        cloudSubscriptionTierId: String = "",
        cloudGiftedTierId: String = "",
        cloudGiftedTierUntilMs: Long = 0L,
        cloudGiftedTierPermanent: Boolean = false
    ): WalletUiState = synchronized(lock) {
        val local = cachedPayload
        val mergedStreak = maxOf(local.streakDays, cloudStreakDays).coerceIn(0, 36_500)
        val mergedYearlyClaimed = local.yearlyStreakRewardClaimed || cloudYearlyStreakRewardClaimed
        val mergedYearlyPremiumUntil = maxOf(local.yearlyStreakPremiumUntilMs, cloudYearlyStreakPremiumUntilMs)
        val mergedLite = local.premiumLiteUnlocked || cloudPremiumLiteUnlocked ||
            mergedStreak >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS
        val mergedPremium = local.premiumUnlocked || cloudPremiumUnlocked
        val mergedLifetime = local.lifetimeOwner || cloudLifetimeOwner || isVerifiedOwnerEmail()
        val mergedGoogleBonus = local.googleSignInBonusClaimed || cloudGoogleBonusClaimed
        val localSubTier = local.subscriptionTier
        val cloudSubTier = EclipseSubscriptionTier.fromLegacy(
            rawSubscriptionId = cloudSubscriptionTierId,
            isFullPremium = cloudPremiumUnlocked || cloudLifetimeOwner,
            hasLiteAccess = cloudPremiumLiteUnlocked
        )
        val mergedSubTier = EclipseSubscriptionTier.highestOf(localSubTier, cloudSubTier)

        // If user spent coins to upgrade tier on either side, respect the lower balance post-purchase.
        val mergedCoins = when {
            mergedSubTier.rank > localSubTier.rank -> cloudCoins
            mergedSubTier.rank > cloudSubTier.rank -> local.coins
            mergedPremium && !local.premiumUnlocked && cloudPremiumUnlocked -> cloudCoins
            mergedPremium && local.premiumUnlocked && !cloudPremiumUnlocked -> local.coins
            mergedLite && !local.premiumLiteUnlocked && cloudPremiumLiteUnlocked -> cloudCoins
            mergedLite && local.premiumLiteUnlocked && !cloudPremiumLiteUnlocked -> local.coins
            else -> maxOf(local.coins, cloudCoins)
        }

        val mergedLastStreakDay = maxOf(local.lastStreakEpochDay, cloudLastStreakEpochDay)
        val mergedServerTime = maxOf(local.lastKnownServerEpochMs, cloudServerTimestampMs)
        val mergedTrialStart = when {
            local.trialStartedAtMs > 0L && cloudTrialStartedAtMs > 0L -> minOf(local.trialStartedAtMs, cloudTrialStartedAtMs)
            else -> maxOf(local.trialStartedAtMs, cloudTrialStartedAtMs)
        }
        val mergedTrialExpires = when {
            local.trialExpiresAtMs > 0L && cloudTrialExpiresAtMs > 0L -> minOf(local.trialExpiresAtMs, cloudTrialExpiresAtMs)
            else -> maxOf(local.trialExpiresAtMs, cloudTrialExpiresAtMs)
        }
        val mergedGiftedLiteUntil = maxOf(local.giftedLiteUntilMs, cloudGiftedLiteUntilMs)
        val mergedGiftedProUntil = maxOf(local.giftedPremiumUntilMs, cloudGiftedPremiumUntilMs)
        val mergedGiftedLitePerm = local.giftedLitePermanent || cloudGiftedLitePermanent
        val mergedGiftedProPerm = local.giftedPremiumPermanent || cloudGiftedPremiumPermanent
        val mergedGiftedFreeGiftingUntil = maxOf(local.giftedFreeGiftingUntilMs, cloudGiftedFreeGiftingUntilMs)
        val mergedGiftedFreeGiftingCredits = maxOf(local.giftedFreeGiftingCredits, cloudGiftedFreeGiftingCredits).coerceIn(0, 1_000)
        val mergedGiftedFreeGiftingPerm = local.giftedFreeGiftingPermanent || cloudGiftedFreeGiftingPermanent
        val localGiftedTier = EclipseSubscriptionTier.fromIdOrNull(local.giftedTierId) ?: EclipseSubscriptionTier.FREE
        val cloudGiftedTier = EclipseSubscriptionTier.fromIdOrNull(cloudGiftedTierId) ?: EclipseSubscriptionTier.FREE
        val mergedGiftedTier = EclipseSubscriptionTier.highestOf(localGiftedTier, cloudGiftedTier)
        val mergedGiftedTierId = if (mergedGiftedTier == EclipseSubscriptionTier.FREE) "" else mergedGiftedTier.id
        val mergedGiftedTierUntil = maxOf(local.giftedTierUntilMs, cloudGiftedTierUntilMs)
        val mergedGiftedTierPerm = local.giftedTierPermanent || cloudGiftedTierPermanent
        val mergedLastClaimedGiftId = local.lastClaimedGiftId.ifBlank { cloudLastClaimedGiftId.trim().take(128) }
        val maxPool = if (mergedLite || mergedPremium || mergedLifetime || mergedGiftedLitePerm || mergedGiftedProPerm || mergedGiftedLiteUntil > mergedServerTime || mergedGiftedProUntil > mergedServerTime || mergedTrialExpires > mergedServerTime) {
            EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
        } else {
            EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
        }

        val isFullAfterMerge = mergedPremium || mergedLifetime || mergedYearlyPremiumUntil > mergedServerTime
        val isLiteAfterMerge = !isFullAfterMerge && (mergedLite || mergedGiftedLitePerm || mergedGiftedLiteUntil > mergedServerTime)
        val upgradedToLiteFromCloud = local.tier == EclipseTier.FREE && isLiteAfterMerge
        val mergedTokens = if (isFullAfterMerge) {
            EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
        } else if (upgradedToLiteFromCloud && cloudFreeTokensRemaining > local.freeTokensRemaining) {
            cloudFreeTokensRemaining.coerceIn(0, maxPool)
        } else if (cloudLastRefillEpochMs > local.lastTokenRefillEpochMs) {
            cloudFreeTokensRemaining.coerceIn(0, maxPool)
        } else {
            local.freeTokensRemaining.coerceIn(0, maxPool)
        }
        val mergedLimitReachedAt = if (mergedTokens > 0 || mergedPremium || mergedLifetime) {
            0L
        } else {
            listOf(local.tokenLimitReachedAtMs, cloudTokenLimitReachedAtMs)
                .filter { it > 0L }
                .minOrNull() ?: 0L
        }

        val mergedTierAfter = when {
            isFullAfterMerge -> EclipseTier.PREMIUM_FULL
            isLiteAfterMerge -> EclipseTier.PREMIUM_LITE
            else -> EclipseTier.FREE
        }
        val mergedTimers = mutableMapOf<String, Long>()
        var mergedHelium = local.heliumTokensUsed
        var mergedHydrogen = local.hydrogenTokensUsed
        var mergedRadium = local.radiumTokensUsed
        var mergedLight35 = local.light35TokensUsed
        var mergedWave37 = local.wave37TokensUsed
        var mergedPortal39 = local.portal39TokensUsed
        var mergedOmnimater47 = local.omnimater47TokensUsed
        var mergedHps45 = local.hps45TokensUsed
        var mergedEnergy49 = local.energy49TokensUsed
        var mergedUranium = local.uraniumTokensUsed

        if (!isFullAfterMerge) {
            val cloudRefillNewer = cloudLastRefillEpochMs > local.lastTokenRefillEpochMs
            EclipsePlanLimits.LIMITED_QUOTA_MODELS.forEach { model ->
                val cap = EclipsePlanLimits.modelCapFor(model, mergedSubTier) ?: return@forEach
                val localUsed = usedForModelLocked(local, model).coerceIn(0L, cap.coerceAtLeast(0L))
                val cloudUsed = (cloudModelTokensUsed[model.id] ?: 0L).coerceIn(0L, cap.coerceAtLeast(0L))
                val cloudHasEntry = cloudModelTokensUsed.containsKey(model.id)
                val mergedUsed = when {
                    !cloudHasEntry -> localUsed
                    cloudRefillNewer && cloudUsed == 0L && localUsed >= cap && cap > 0L -> 0L
                    else -> maxOf(localUsed, cloudUsed)
                }.coerceIn(0L, cap.coerceAtLeast(0L))
                when (model) {
                    EclipseAiModel.HELIUM -> mergedHelium = mergedUsed
                    EclipseAiModel.HYDROGEN -> mergedHydrogen = mergedUsed
                    EclipseAiModel.RADIUM -> mergedRadium = mergedUsed
                    EclipseAiModel.LIGHT_3_5 -> mergedLight35 = mergedUsed
                    EclipseAiModel.WAVE_3_7 -> mergedWave37 = mergedUsed
                    EclipseAiModel.PORTAL_3_9 -> mergedPortal39 = mergedUsed
                    EclipseAiModel.OMNIMATER_4_7 -> mergedOmnimater47 = mergedUsed
                    EclipseAiModel.HPS_4_5 -> mergedHps45 = mergedUsed
                    EclipseAiModel.ENERGY_4_9 -> mergedEnergy49 = mergedUsed
                    else -> Unit
                }
                if (cap > 0L && mergedUsed >= cap) {
                    val earliest = listOf(
                        local.modelLimitReachedAtMs[model.id] ?: 0L,
                        cloudModelLimitReachedAtMs[model.id] ?: 0L
                    ).filter { it > 0L }.minOrNull()
                    if (earliest != null) {
                        mergedTimers[model.id] = earliest
                    }
                }
            }
        } else {
            mergedHelium = 0L
            mergedHydrogen = 0L
            mergedRadium = 0L
            mergedLight35 = 0L
            mergedWave37 = 0L
            mergedPortal39 = 0L
            mergedOmnimater47 = 0L
            mergedHps45 = 0L
            mergedEnergy49 = 0L
            mergedUranium = 0L
        }

        var merged = local.copy(
            coins = mergedCoins.coerceIn(0, 1_000_000),
            streakDays = mergedStreak,
            lastStreakEpochDay = mergedLastStreakDay,
            googleSignInBonusClaimed = mergedGoogleBonus,
            premiumLiteUnlocked = mergedLite,
            premiumUnlocked = mergedPremium,
            lifetimeOwner = mergedLifetime,
            subscriptionTierId = mergedSubTier.id,
            freeTokensRemaining = mergedTokens,
            heliumTokensUsed = mergedHelium,
            hydrogenTokensUsed = mergedHydrogen,
            radiumTokensUsed = mergedRadium,
            uraniumTokensUsed = mergedUranium,
            light35TokensUsed = mergedLight35,
            wave37TokensUsed = mergedWave37,
            portal39TokensUsed = mergedPortal39,
            omnimater47TokensUsed = mergedOmnimater47,
            hps45TokensUsed = mergedHps45,
            energy49TokensUsed = mergedEnergy49,
            lastTokenRefillEpochMs = maxOf(local.lastTokenRefillEpochMs, cloudLastRefillEpochMs),
            tokenLimitReachedAtMs = mergedLimitReachedAt,
            modelLimitReachedAtMs = mergedTimers,
            lastKnownServerEpochMs = mergedServerTime,
            trialStartedAtMs = mergedTrialStart,
            trialExpiresAtMs = mergedTrialExpires,
            trialPromptDismissed = local.trialPromptDismissed || cloudTrialPromptDismissed,
            trialExpiredPopupShown = local.trialExpiredPopupShown || cloudTrialExpiredPopupShown,
            giftedLiteUntilMs = mergedGiftedLiteUntil,
            giftedPremiumUntilMs = mergedGiftedProUntil,
            giftedLitePermanent = mergedGiftedLitePerm,
            giftedPremiumPermanent = mergedGiftedProPerm,
            giftedFreeGiftingUntilMs = mergedGiftedFreeGiftingUntil,
            giftedFreeGiftingCredits = mergedGiftedFreeGiftingCredits,
            giftedFreeGiftingPermanent = mergedGiftedFreeGiftingPerm,
            giftedTierId = mergedGiftedTierId,
            giftedTierUntilMs = mergedGiftedTierUntil,
            giftedTierPermanent = mergedGiftedTierPerm,
            lastClaimedGiftId = mergedLastClaimedGiftId,
            yearlyStreakRewardClaimed = mergedYearlyClaimed,
            yearlyStreakPremiumUntilMs = mergedYearlyPremiumUntil
        )
        merged = applyEntitlementAndHourlyResetLocked(merged)
        cachedPayload = merged
        persistEncryptedLocked(merged)
        emitStateLocked(merged, true)
    }

    fun currentPayload(): EncryptedWalletPayload = synchronized(lock) { cachedPayload }

    private fun isVerifiedOwnerEmail(): Boolean =
        activeEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true)

    private fun safeNowMsLocked(payload: EncryptedWalletPayload?): Long {
        val systemNow = System.currentTimeMillis()
        val floor = payload?.lastKnownServerEpochMs ?: 0L
        return if (systemNow < floor - 60_000L) floor else systemNow
    }

    private fun effectiveEpochDayLocked(payload: EncryptedWalletPayload?): Long =
        safeNowMsLocked(payload) / 86_400_000L

    private fun rollDayIfNeededLocked(payload: EncryptedWalletPayload): EncryptedWalletPayload {
        val today = effectiveEpochDayLocked(payload)
        if (payload.todayEpochDay == today) return payload
        if (payload.todayEpochDay > today) {
            // Device clock moved backwards — reject backward clock cheat
            return payload
        }
        val streakBroken = payload.lastStreakEpochDay >= 0L && (today - payload.lastStreakEpochDay) > 1L
        return payload.copy(
            todayEpochDay = today,
            todayActiveSeconds = 0L,
            todayOpenCount = 0,
            todayStreakRewarded = false,
            streakDays = if (streakBroken) 0 else payload.streakDays
        )
    }

    private fun applyTokenRefillIfDueLocked(payload: EncryptedWalletPayload): EncryptedWalletPayload {
        val cap = sharedPoolCapFor(payload)
        if (payload.isFullPremium) {
            return withAllModelUsageResetLocked(
                payload.copy(freeTokensRemaining = cap)
            )
        }
        val now = safeNowMsLocked(payload)
        val cooldownMs = resetCooldownMsFor(payload)
        var next = payload
        val nextTimers = payload.modelLimitReachedAtMs.toMutableMap()
        var anyReset = false

        EclipsePlanLimits.LIMITED_QUOTA_MODELS.forEach { model ->
            val modelCap = EclipsePlanLimits.modelCapFor(model, next.subscriptionTier) ?: return@forEach
            if (modelCap <= 0L) return@forEach
            val used = usedForModelLocked(next, model)
            val rem = (modelCap - used).coerceAtLeast(0L)
            if (rem > 0L) {
                nextTimers.remove(model.id)
            } else {
                val reachedAt = nextTimers[model.id] ?: 0L
                if (reachedAt <= 0L) {
                    nextTimers[model.id] = now
                } else if ((now - reachedAt) >= cooldownMs) {
                    next = withSetModelUsageLocked(next, model, 0L)
                    nextTimers.remove(model.id)
                    anyReset = true
                }
            }
        }

        val cleanedTimers = nextTimers.toMap()
        val soonestReached = cleanedTimers.values.filter { it > 0L }.minOrNull() ?: 0L
        return next.copy(
            modelLimitReachedAtMs = cleanedTimers,
            tokenLimitReachedAtMs = soonestReached,
            lastTokenRefillEpochMs = if (anyReset) now else next.lastTokenRefillEpochMs
        )
    }

    private fun evaluateDailyStreakLocked(payload: EncryptedWalletPayload): EncryptedWalletPayload {
        val today = effectiveEpochDayLocked(payload)
        if (payload.todayStreakRewarded) return payload
        val qualified = payload.todayActiveSeconds >= EclipsePlanLimits.STREAK_MIN_ACTIVE_SECONDS ||
            payload.todayOpenCount >= EclipsePlanLimits.STREAK_MIN_APP_OPENS
        if (!qualified) return payload

        val consecutive = payload.lastStreakEpochDay == (today - 1L)
        val newStreak = if (consecutive) payload.streakDays + 1 else 1
        val weeklyBonus = if (newStreak > 0 && newStreak % 7 == 0) {
            EclipsePlanLimits.weeklyStreakBonusCoins()
        } else {
            0
        }
        val earnedYearlyNow = !payload.yearlyStreakRewardClaimed &&
            newStreak >= EclipsePlanLimits.YEARLY_STREAK_DAYS
        val yearlyBonusCoins = if (earnedYearlyNow) EclipsePlanLimits.yearlyStreakBonusCoins() else 0
        val nowMs = safeNowMsLocked(payload)
        val nextYearlyPremiumUntil = if (earnedYearlyNow) {
            maxOf(payload.yearlyStreakPremiumUntilMs, nowMs + EclipsePlanLimits.YEARLY_STREAK_PREMIUM_DURATION_MS)
        } else {
            payload.yearlyStreakPremiumUntilMs
        }
        val earned = EclipsePlanLimits.DAILY_STREAK_COINS + weeklyBonus + yearlyBonusCoins
        val autoLiteByStreak = newStreak >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS
        val upgradedLiteNow = autoLiteByStreak && !payload.premiumLiteUnlocked
        return payload.copy(
            coins = (payload.coins + earned).coerceAtMost(1_000_000),
            streakDays = newStreak,
            lastStreakEpochDay = today,
            todayStreakRewarded = true,
            yearlyStreakRewardClaimed = payload.yearlyStreakRewardClaimed || earnedYearlyNow,
            yearlyStreakPremiumUntilMs = nextYearlyPremiumUntil,
            premiumLiteUnlocked = payload.premiumLiteUnlocked || autoLiteByStreak,
            freeTokensRemaining = if (upgradedLiteNow || earnedYearlyNow) {
                EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
            } else {
                payload.freeTokensRemaining
            }
        )
    }

    private fun applyEntitlementAndHourlyResetLocked(input: EncryptedWalletPayload): EncryptedWalletPayload {
        var payload = rollDayIfNeededLocked(input)
        val autoLite = payload.streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS
        if (autoLite && !payload.premiumLiteUnlocked) {
            payload = withAllModelUsageResetLocked(
                payload.copy(
                    premiumLiteUnlocked = true,
                    freeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
                )
            )
        }
        payload = applyTokenRefillIfDueLocked(payload)
        if (isVerifiedOwnerEmail()) {
            payload = withAllModelUsageResetLocked(
                payload.copy(
                    lifetimeOwner = true,
                    premiumLiteUnlocked = true,
                    premiumUnlocked = true,
                    freeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
                )
            )
        }
        return payload
    }

    private fun emitStateLocked(payload: EncryptedWalletPayload, integrityVerified: Boolean): WalletUiState {
        val now = safeNowMsLocked(payload)
        val cooldownMs = resetCooldownMsFor(payload)
        val refillAt = if (!payload.isFullPremium) {
            val activeResets = EclipsePlanLimits.LIMITED_QUOTA_MODELS.mapNotNull { model ->
                val cap = EclipsePlanLimits.modelCapFor(model, payload.subscriptionTier) ?: return@mapNotNull null
                if (cap <= 0L) return@mapNotNull null
                val rem = (cap - usedForModelLocked(payload, model)).coerceAtLeast(0L)
                val reachedAt = payload.modelLimitReachedAtMs[model.id] ?: 0L
                if (rem <= 0L && reachedAt > 0L) reachedAt + cooldownMs else null
            }
            activeResets.minOrNull() ?: 0L
        } else {
            0L
        }
        val trialActive = payload.trialExpiresAtMs > 0L && now < payload.trialExpiresAtMs
        val trialExpired = payload.trialExpiresAtMs > 0L && now >= payload.trialExpiresAtMs
        val trialDaysLeft = if (trialActive) {
            (((payload.trialExpiresAtMs - now) + 86_399_999L) / 86_400_000L).toInt().coerceIn(1, 7)
        } else {
            0
        }
        val giftedProActive = payload.giftedPremiumPermanent || (payload.giftedPremiumUntilMs > 0L && now < payload.giftedPremiumUntilMs)
        val yearlyStreakProActive = payload.yearlyStreakPremiumUntilMs > 0L && now < payload.yearlyStreakPremiumUntilMs
        val giftedLiteActive = payload.giftedLitePermanent || (payload.giftedLiteUntilMs > 0L && now < payload.giftedLiteUntilMs)
        val freeGiftingPassActive = payload.giftedFreeGiftingPermanent ||
            payload.giftedFreeGiftingCredits > 0 ||
            (payload.giftedFreeGiftingUntilMs > 0L && now < payload.giftedFreeGiftingUntilMs)
        val isOwner = payload.lifetimeOwner || isVerifiedOwnerEmail() ||
            payload.normalizedEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true)
        val giftedTierObj = EclipseSubscriptionTier.fromIdOrNull(payload.giftedTierId)
        val giftedTierActive = giftedTierObj != null &&
            (payload.giftedTierPermanent || (payload.giftedTierUntilMs > 0L && now < payload.giftedTierUntilMs))
        val isFull = payload.premiumUnlocked || isOwner || trialActive || giftedProActive || yearlyStreakProActive ||
            (giftedTierActive && giftedTierObj == EclipseSubscriptionTier.ULTRA)
        val isLite = !isFull && (payload.premiumLiteUnlocked || giftedLiteActive ||
            (giftedTierActive && giftedTierObj != null && giftedTierObj.rank >= EclipseSubscriptionTier.LITE.rank) ||
            payload.streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS)
        val poolCap = if (isLite || isFull) EclipsePlanLimits.LITE_SHARED_TOKEN_CAP else EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
        val state = WalletUiState(
            coins = payload.coins,
            streakDays = payload.streakDays,
            todayActiveSeconds = payload.todayActiveSeconds,
            activeSecondsTowardCoin = payload.activeSecondsTowardCoin,
            todayOpenCount = payload.todayOpenCount,
            todayStreakCompleted = payload.todayStreakRewarded,
            yearlyStreakRewardClaimed = payload.yearlyStreakRewardClaimed,
            yearlyStreakPremiumUntilMs = payload.yearlyStreakPremiumUntilMs,
            googleSignInBonusClaimed = payload.googleSignInBonusClaimed,
            isPremiumLite = isLite,
            isPremium = isFull,
            isLifetimeOwner = isOwner,
            subscriptionTierId = payload.ownedSubscriptionTier.id,
            freeTokensRemaining = if (isFull) poolCap else payload.freeTokensRemaining.coerceIn(0, poolCap),
            heliumTokensUsed = payload.heliumTokensUsed,
            hydrogenTokensUsed = payload.hydrogenTokensUsed,
            radiumTokensUsed = payload.radiumTokensUsed,
            uraniumTokensUsed = payload.uraniumTokensUsed,
            light35TokensUsed = payload.light35TokensUsed,
            wave37TokensUsed = payload.wave37TokensUsed,
            portal39TokensUsed = payload.portal39TokensUsed,
            omnimater47TokensUsed = payload.omnimater47TokensUsed,
            hps45TokensUsed = payload.hps45TokensUsed,
            energy49TokensUsed = payload.energy49TokensUsed,
            nextTokenRefillEpochMs = refillAt,
            tokenLimitReachedAtMs = payload.tokenLimitReachedAtMs,
            modelLimitReachedAtMs = payload.modelLimitReachedAtMs,
            tokenResetCooldownMs = cooldownMs,
            integrityVerified = integrityVerified,
            trialStartedAtMs = payload.trialStartedAtMs,
            trialExpiresAtMs = payload.trialExpiresAtMs,
            trialPromptDismissed = payload.trialPromptDismissed,
            trialExpiredPopupShown = payload.trialExpiredPopupShown,
            isTrialActive = trialActive,
            isTrialExpired = trialExpired,
            trialDaysRemaining = trialDaysLeft,
            giftedLiteUntilMs = payload.giftedLiteUntilMs,
            giftedPremiumUntilMs = payload.giftedPremiumUntilMs,
            giftedLitePermanent = payload.giftedLitePermanent,
            giftedPremiumPermanent = payload.giftedPremiumPermanent,
            giftedFreeGiftingUntilMs = payload.giftedFreeGiftingUntilMs,
            giftedFreeGiftingCredits = payload.giftedFreeGiftingCredits,
            giftedFreeGiftingPermanent = payload.giftedFreeGiftingPermanent,
            giftedTierId = payload.giftedTierId,
            giftedTierUntilMs = payload.giftedTierUntilMs,
            giftedTierPermanent = payload.giftedTierPermanent,
            hasActiveFreeGiftingPass = freeGiftingPassActive
        )
        _walletState.value = state
        return state
    }

    private fun persistEncryptedLocked(payload: EncryptedWalletPayload) {
        val snapshot = payload.copy()
        persistExecutor.execute {
            try {
                val serialized = json.encodeToString(snapshot)
                val aad = snapshot.userId.toByteArray(StandardCharsets.UTF_8)

                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
                cipher.updateAAD(aad)
                val ciphertext = cipher.doFinal(serialized.toByteArray(StandardCharsets.UTF_8))
                val ivB64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
                val cipherB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
                val combined = "$ivB64:$cipherB64"

                val mac = Mac.getInstance("HmacSHA256")
                mac.init(getOrCreateHmacKey())
                val digest = mac.doFinal("${userKeyPrefix(snapshot.userId)}|$combined".toByteArray(StandardCharsets.UTF_8))
                val macB64 = Base64.encodeToString(digest, Base64.NO_WRAP)

                prefs.edit()
                    .putString(dataKey(snapshot.userId), combined)
                    .putString(macKey(snapshot.userId), macB64)
                    .apply()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to encrypt wallet state", e)
            }
        }
    }

    private fun readDecryptedPayloadLocked(userId: String): EncryptedWalletPayload? {
        val combined = prefs.getString(dataKey(userId), null) ?: return EncryptedWalletPayload(
            userId = userId,
            normalizedEmail = activeEmail,
            todayEpochDay = System.currentTimeMillis() / 86_400_000L,
            lastTokenRefillEpochMs = System.currentTimeMillis()
        )
        val storedMac = prefs.getString(macKey(userId), null) ?: return null
        return try {
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(getOrCreateHmacKey())
            val expected = mac.doFinal("${userKeyPrefix(userId)}|$combined".toByteArray(StandardCharsets.UTF_8))
            val storedBytes = Base64.decode(storedMac, Base64.NO_WRAP)
            if (!java.security.MessageDigest.isEqual(expected, storedBytes)) {
                Log.w(TAG, "Wallet HMAC integrity mismatch detected for $userId")
                return null
            }

            val parts = combined.split(":")
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
            cipher.updateAAD(userId.toByteArray(StandardCharsets.UTF_8))
            val plain = String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
            val decoded = json.decodeFromString<EncryptedWalletPayload>(plain)
            if (decoded.userId != userId) null else decoded
        } catch (e: Exception) {
            Log.w(TAG, "Failed decrypting wallet state; resetting local cache safely", e)
            null
        }
    }

    private fun getOrCreateAesKey(): SecretKey {
        cachedAesKey?.let { return it }
        synchronized(this) {
            cachedAesKey?.let { return it }
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(AES_KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedAesKey = existing
                return existing
            }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    AES_KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            val created = generator.generateKey()
            cachedAesKey = created
            return created
        }
    }

    private fun getOrCreateHmacKey(): SecretKey {
        cachedHmacKey?.let { return it }
        synchronized(this) {
            cachedHmacKey?.let { return it }
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(HMAC_KEY_ALIAS, null) as? SecretKey
            if (existing != null) {
                cachedHmacKey = existing
                return existing
            }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    HMAC_KEY_ALIAS,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                ).build()
            )
            val created = generator.generateKey()
            cachedHmacKey = created
            return created
        }
    }

    private fun userKeyPrefix(userId: String) = "v1:$userId"
    private fun dataKey(userId: String) = "wallet_enc_$userId"
    private fun macKey(userId: String) = "wallet_mac_$userId"

    companion object {
        private const val TAG = "EncryptedWalletStore"
        private const val PREFS_NAME = "eclipse_encrypted_wallet_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_KEY_ALIAS = "eclipse_wallet_aes_v1"
        private const val HMAC_KEY_ALIAS = "eclipse_wallet_hmac_v1"

        @Volatile
        private var instance: EncryptedWalletStore? = null

        fun getInstance(context: Context): EncryptedWalletStore {
            return instance ?: synchronized(this) {
                instance ?: EncryptedWalletStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
