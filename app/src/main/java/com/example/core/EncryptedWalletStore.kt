package com.example.core

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.data.model.EclipseAiModel
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.EclipseTier
import com.example.data.model.EncryptedWalletPayload
import com.example.data.model.GiftDuration
import com.example.data.model.GiftType
import com.example.data.model.WalletUiState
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
            payload = payload.copy(
                todayActiveSeconds = (payload.todayActiveSeconds + deltaSec).coerceAtMost(86_400L)
            )
        }
        payload = evaluateDailyStreakLocked(payload)
        cachedPayload = payload

        // Avoid emitting root UI recompositions and running crypto disk writes every 5 seconds
        // unless a meaningful milestone (streak completion, coin award, day rollover, or refill) occurred.
        val milestoneChanged = payload.todayStreakRewarded != before.todayStreakRewarded ||
            payload.streakDays != before.streakDays ||
            payload.coins != before.coins ||
            payload.todayEpochDay != before.todayEpochDay ||
            payload.freeTokensRemaining != before.freeTokensRemaining
        if (!milestoneChanged) {
            return _walletState.value
        }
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

    fun canUseSharedFreePool(requiredTokens: Int = 1): Boolean = synchronized(lock) {
        val refreshed = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (refreshed != cachedPayload) {
            cachedPayload = refreshed
            persistEncryptedLocked(refreshed)
            emitStateLocked(refreshed, true)
        }
        if (refreshed.isFullPremium) return true
        refreshed.freeTokensRemaining >= requiredTokens.coerceAtLeast(1)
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

        if (model.minimumTier == EclipseTier.PREMIUM_FULL && !payload.isFullPremium) {
            return Result.failure(
                IllegalStateException(
                    "${model.displayName} is exclusive to Full EclipseHome Premium (500 coins, or 250 coins to upgrade from Premium-Lite)."
                )
            )
        }

        if (model.minimumTier == EclipseTier.PREMIUM_LITE && !payload.hasPremiumLiteAccess) {
            return Result.failure(
                IllegalStateException(
                    "${model.displayName} requires EclipseHome Premium-Lite (250 coins or 183d streak) or Full Premium."
                )
            )
        }

        val cost = tokenCost.coerceAtLeast(1)
        val modelRem = remainingModelCurrencyLocked(payload, model)
        val poolCap = sharedPoolCapFor(payload)

        if (model.isCreativeLiteModel) {
            if (modelRem < cost.toLong()) {
                return Result.failure(
                    IllegalStateException(
                        "${model.displayName} stopped: Premium-Lite limit of 1,000,000 tokens reached. Upgrade to Full Premium for unlimited access."
                    )
                )
            }
            payload = withAddedModelUsageLocked(payload, model, cost.toLong())
            cachedPayload = payload
            persistEncryptedLocked(payload)
            return Result.success(emitStateLocked(payload, true))
        }

        if (!model.usesSharedFreePool) {
            return Result.success(emitStateLocked(payload, true))
        }

        if (modelRem <= 0L || payload.freeTokensRemaining < cost) {
            emitStateLocked(payload, true)
            cachedPayload = payload
            persistEncryptedLocked(payload)
            return Result.failure(
                IllegalStateException(
                    "${model.displayName} stopped: token limit reached (1 token = 1 letter). Pool resets hourly to $poolCap tokens, or upgrade to Premium for unlimited access."
                )
            )
        }

        val refillAnchor = if (payload.lastTokenRefillEpochMs <= 0L) {
            safeNowMsLocked(payload)
        } else {
            payload.lastTokenRefillEpochMs
        }
        val nextPool = (payload.freeTokensRemaining - cost).coerceAtLeast(0)
        payload = withAddedModelUsageLocked(
            payload = payload.copy(
                freeTokensRemaining = nextPool,
                lastTokenRefillEpochMs = refillAnchor
            ),
            model = model,
            delta = cost.toLong()
        )
        cachedPayload = payload
        persistEncryptedLocked(payload)
        Result.success(emitStateLocked(payload, true))
    }

    fun refundReservedTokensForModel(model: EclipseAiModel, tokenCost: Int): WalletUiState = synchronized(lock) {
        if (tokenCost <= 0 || cachedPayload.isFullPremium || model == EclipseAiModel.CARBON) {
            return _walletState.value
        }
        if (model.isCreativeLiteModel) {
            val updated = withAddedModelUsageLocked(cachedPayload, model, -tokenCost.toLong())
            cachedPayload = updated
            persistEncryptedLocked(updated)
            return emitStateLocked(updated, true)
        }
        if (!model.usesSharedFreePool) {
            return _walletState.value
        }
        val poolCap = sharedPoolCapFor(cachedPayload)
        val restoredPool = (cachedPayload.freeTokensRemaining + tokenCost).coerceIn(0, poolCap)
        val updated = withAddedModelUsageLocked(
            payload = cachedPayload.copy(freeTokensRemaining = restoredPool),
            model = model,
            delta = -tokenCost.toLong()
        )
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun consumeFreePoolTokens(tokensUsed: Int): WalletUiState = synchronized(lock) {
        var payload = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (!payload.isFullPremium && tokensUsed > 0) {
            val poolCap = sharedPoolCapFor(payload)
            val debit = tokensUsed.coerceIn(0, poolCap)
            val remaining = (payload.freeTokensRemaining - debit).coerceAtLeast(0)
            val refillAnchor = if (payload.lastTokenRefillEpochMs <= 0L) {
                safeNowMsLocked(payload)
            } else {
                payload.lastTokenRefillEpochMs
            }
            payload = payload.copy(
                freeTokensRemaining = remaining,
                lastTokenRefillEpochMs = refillAnchor
            )
        }
        cachedPayload = payload
        persistEncryptedLocked(payload)
        emitStateLocked(payload, true)
    }

    private fun remainingModelCurrencyLocked(payload: EncryptedWalletPayload, model: EclipseAiModel): Long {
        if (payload.isFullPremium) return Long.MAX_VALUE
        val cap = when (model) {
            EclipseAiModel.URANIUM -> 0L
            EclipseAiModel.LIGHT_3_5 -> if (payload.hasPremiumLiteAccess) EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP else 0L
            EclipseAiModel.WAVE_3_7 -> if (payload.hasPremiumLiteAccess) EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP else 0L
            EclipseAiModel.PORTAL_3_9 -> if (payload.hasPremiumLiteAccess) EclipsePlanLimits.LITE_PORTAL_3_9_TOKEN_CAP else 0L
            else -> model.maxCurrencyTokens ?: return Long.MAX_VALUE
        }
        val used = when (model) {
            EclipseAiModel.HELIUM -> payload.heliumTokensUsed
            EclipseAiModel.HYDROGEN -> payload.hydrogenTokensUsed
            EclipseAiModel.RADIUM -> payload.radiumTokensUsed
            EclipseAiModel.URANIUM -> payload.uraniumTokensUsed
            EclipseAiModel.LIGHT_3_5 -> payload.light35TokensUsed
            EclipseAiModel.WAVE_3_7 -> payload.wave37TokensUsed
            EclipseAiModel.PORTAL_3_9 -> payload.portal39TokensUsed
            else -> 0L
        }
        return (cap - used).coerceAtLeast(0L)
    }

    private fun withAddedModelUsageLocked(
        payload: EncryptedWalletPayload,
        model: EclipseAiModel,
        delta: Long
    ): EncryptedWalletPayload = when (model) {
        EclipseAiModel.HELIUM -> payload.copy(heliumTokensUsed = (payload.heliumTokensUsed + delta).coerceAtLeast(0L))
        EclipseAiModel.HYDROGEN -> payload.copy(hydrogenTokensUsed = (payload.hydrogenTokensUsed + delta).coerceAtLeast(0L))
        EclipseAiModel.RADIUM -> payload.copy(radiumTokensUsed = (payload.radiumTokensUsed + delta).coerceAtLeast(0L))
        EclipseAiModel.URANIUM -> payload.copy(uraniumTokensUsed = (payload.uraniumTokensUsed + delta).coerceAtLeast(0L))
        EclipseAiModel.LIGHT_3_5 -> payload.copy(light35TokensUsed = (payload.light35TokensUsed + delta).coerceAtLeast(0L))
        EclipseAiModel.WAVE_3_7 -> payload.copy(wave37TokensUsed = (payload.wave37TokensUsed + delta).coerceAtLeast(0L))
        EclipseAiModel.PORTAL_3_9 -> payload.copy(portal39TokensUsed = (payload.portal39TokensUsed + delta).coerceAtLeast(0L))
        else -> payload
    }

    fun redeemPremiumLiteWithCoins(): Result<WalletUiState> = synchronized(lock) {
        val current = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (current.hasPremiumLiteAccess) {
            return Result.success(emitStateLocked(current, true))
        }
        if (current.coins < EclipsePlanLimits.PREMIUM_LITE_COIN_COST) {
            return Result.failure(
                IllegalStateException(
                    "Need ${EclipsePlanLimits.PREMIUM_LITE_COIN_COST} coins (or ${EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS}-day streak) to unlock EclipseHome Premium-Lite (you have ${current.coins} coins)."
                )
            )
        }
        val upgraded = applyEntitlementAndHourlyResetLocked(
            current.copy(
                coins = current.coins - EclipsePlanLimits.PREMIUM_LITE_COIN_COST,
                premiumLiteUnlocked = true,
                freeTokensRemaining = maxOf(current.freeTokensRemaining, EclipsePlanLimits.LITE_SHARED_TOKEN_CAP)
            )
        )
        cachedPayload = upgraded
        persistEncryptedLocked(upgraded)
        Result.success(emitStateLocked(upgraded, true))
    }

    fun redeemPremiumWithCoins(): Result<WalletUiState> = synchronized(lock) {
        val current = applyEntitlementAndHourlyResetLocked(cachedPayload)
        if (current.isFullPremium) {
            return Result.success(emitStateLocked(current, true))
        }
        val cost = if (current.hasPremiumLiteAccess) {
            EclipsePlanLimits.PREMIUM_UPGRADE_FROM_LITE_COST
        } else {
            EclipsePlanLimits.PREMIUM_COIN_COST
        }
        if (current.coins < cost) {
            return Result.failure(
                IllegalStateException(
                    "Need $cost coins to unlock EclipseHome Full Premium (you have ${current.coins})."
                )
            )
        }
        val upgraded = applyEntitlementAndHourlyResetLocked(
            current.copy(
                coins = current.coins - cost,
                premiumLiteUnlocked = true,
                premiumUnlocked = true
            )
        )
        cachedPayload = upgraded
        persistEncryptedLocked(upgraded)
        Result.success(emitStateLocked(upgraded, true))
    }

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
        if (costCoins <= 0 || isVerifiedOwnerEmail() || current.hasActiveFreeGiftingPass) {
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
        if (costCoins <= 0 || isVerifiedOwnerEmail() || cachedPayload.hasActiveFreeGiftingPass) {
            return _walletState.value
        }
        val updated = cachedPayload.copy(coins = (cachedPayload.coins + costCoins).coerceAtMost(1_000_000))
        cachedPayload = updated
        persistEncryptedLocked(updated)
        emitStateLocked(updated, true)
    }

    fun applyReceivedGift(
        giftType: GiftType,
        duration: GiftDuration,
        durationDays: Int = 0,
        claimedGiftId: String = ""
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
                    val base = maxOf(now, current.giftedFreeGiftingUntilMs)
                    current.copy(
                        giftedFreeGiftingUntilMs = base + addMillis,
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

    fun setLastClaimedGiftId(giftId: String) = synchronized(lock) {
        val clean = giftId.trim().take(128)
        if (clean.isBlank() || cachedPayload.lastClaimedGiftId == clean) return
        val updated = cachedPayload.copy(lastClaimedGiftId = clean)
        cachedPayload = updated
        persistEncryptedLocked(updated)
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
        cloudGiftedFreeGiftingPermanent: Boolean = false,
        cloudLastClaimedGiftId: String = ""
    ): WalletUiState = synchronized(lock) {
        val local = cachedPayload
        val mergedStreak = maxOf(local.streakDays, cloudStreakDays).coerceIn(0, 36_500)
        val mergedLite = local.premiumLiteUnlocked || cloudPremiumLiteUnlocked ||
            mergedStreak >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS
        val mergedPremium = local.premiumUnlocked || cloudPremiumUnlocked
        val mergedLifetime = local.lifetimeOwner || cloudLifetimeOwner || isVerifiedOwnerEmail()
        val mergedGoogleBonus = local.googleSignInBonusClaimed || cloudGoogleBonusClaimed

        // If user spent coins to buy Premium or Premium-Lite on either side, respect the lower balance post-purchase.
        val mergedCoins = when {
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
        val mergedGiftedFreeGiftingPerm = local.giftedFreeGiftingPermanent || cloudGiftedFreeGiftingPermanent
        val mergedLastClaimedGiftId = local.lastClaimedGiftId.ifBlank { cloudLastClaimedGiftId.trim().take(128) }
        val maxPool = if (mergedLite || mergedPremium || mergedLifetime || mergedGiftedLitePerm || mergedGiftedProPerm || mergedGiftedLiteUntil > mergedServerTime || mergedGiftedProUntil > mergedServerTime || mergedTrialExpires > mergedServerTime) {
            EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
        } else {
            EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
        }

        var merged = local.copy(
            coins = mergedCoins.coerceIn(0, 1_000_000),
            streakDays = mergedStreak,
            lastStreakEpochDay = mergedLastStreakDay,
            googleSignInBonusClaimed = mergedGoogleBonus,
            premiumLiteUnlocked = mergedLite,
            premiumUnlocked = mergedPremium,
            lifetimeOwner = mergedLifetime,
            freeTokensRemaining = if (mergedPremium || mergedLifetime) {
                EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
            } else if (cloudLastRefillEpochMs > local.lastTokenRefillEpochMs) {
                cloudFreeTokensRemaining.coerceIn(0, maxPool)
            } else {
                local.freeTokensRemaining.coerceIn(0, maxPool)
            },
            lastTokenRefillEpochMs = maxOf(local.lastTokenRefillEpochMs, cloudLastRefillEpochMs),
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
            giftedFreeGiftingPermanent = mergedGiftedFreeGiftingPerm,
            lastClaimedGiftId = mergedLastClaimedGiftId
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
            return payload.copy(freeTokensRemaining = cap)
        }
        val now = safeNowMsLocked(payload)
        val anchor = payload.lastTokenRefillEpochMs
        if (anchor <= 0L) {
            return payload.copy(lastTokenRefillEpochMs = now)
        }
        return if ((now - anchor) >= EclipsePlanLimits.TOKEN_REFILL_INTERVAL_MS) {
            payload.copy(
                freeTokensRemaining = cap,
                lastTokenRefillEpochMs = now
            )
        } else {
            payload
        }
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
            EclipsePlanLimits.WEEKLY_STREAK_BONUS_COINS
        } else {
            0
        }
        val earned = EclipsePlanLimits.DAILY_STREAK_COINS + weeklyBonus
        val autoLiteByStreak = newStreak >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS
        val upgradedLiteNow = autoLiteByStreak && !payload.premiumLiteUnlocked
        return payload.copy(
            coins = (payload.coins + earned).coerceAtMost(1_000_000),
            streakDays = newStreak,
            lastStreakEpochDay = today,
            todayStreakRewarded = true,
            premiumLiteUnlocked = payload.premiumLiteUnlocked || autoLiteByStreak,
            freeTokensRemaining = if (upgradedLiteNow) EclipsePlanLimits.LITE_SHARED_TOKEN_CAP else payload.freeTokensRemaining
        )
    }

    private fun applyEntitlementAndHourlyResetLocked(input: EncryptedWalletPayload): EncryptedWalletPayload {
        var payload = rollDayIfNeededLocked(input)
        val autoLite = payload.streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS
        if (autoLite && !payload.premiumLiteUnlocked) {
            payload = payload.copy(
                premiumLiteUnlocked = true,
                freeTokensRemaining = maxOf(payload.freeTokensRemaining, EclipsePlanLimits.LITE_SHARED_TOKEN_CAP)
            )
        }
        payload = applyTokenRefillIfDueLocked(payload)
        if (isVerifiedOwnerEmail()) {
            payload = payload.copy(
                lifetimeOwner = true,
                premiumLiteUnlocked = true,
                premiumUnlocked = true,
                freeTokensRemaining = EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
            )
        }
        return payload
    }

    private fun emitStateLocked(payload: EncryptedWalletPayload, integrityVerified: Boolean): WalletUiState {
        val now = safeNowMsLocked(payload)
        val refillAt = if (payload.lastTokenRefillEpochMs > 0L) {
            payload.lastTokenRefillEpochMs + EclipsePlanLimits.TOKEN_REFILL_INTERVAL_MS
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
        val giftedLiteActive = payload.giftedLitePermanent || (payload.giftedLiteUntilMs > 0L && now < payload.giftedLiteUntilMs)
        val freeGiftingPassActive = payload.giftedFreeGiftingPermanent || (payload.giftedFreeGiftingUntilMs > 0L && now < payload.giftedFreeGiftingUntilMs)
        val isOwner = payload.lifetimeOwner || isVerifiedOwnerEmail() ||
            payload.normalizedEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true)
        val isFull = payload.premiumUnlocked || isOwner || trialActive || giftedProActive
        val isLite = !isFull && (payload.premiumLiteUnlocked || giftedLiteActive || payload.streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS)
        val poolCap = if (isLite || isFull) EclipsePlanLimits.LITE_SHARED_TOKEN_CAP else EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
        val state = WalletUiState(
            coins = payload.coins,
            streakDays = payload.streakDays,
            todayActiveSeconds = payload.todayActiveSeconds,
            todayOpenCount = payload.todayOpenCount,
            todayStreakCompleted = payload.todayStreakRewarded,
            googleSignInBonusClaimed = payload.googleSignInBonusClaimed,
            isPremiumLite = isLite,
            isPremium = isFull,
            isLifetimeOwner = isOwner,
            freeTokensRemaining = if (isFull) poolCap else payload.freeTokensRemaining.coerceIn(0, poolCap),
            heliumTokensUsed = payload.heliumTokensUsed,
            hydrogenTokensUsed = payload.hydrogenTokensUsed,
            radiumTokensUsed = payload.radiumTokensUsed,
            uraniumTokensUsed = payload.uraniumTokensUsed,
            light35TokensUsed = payload.light35TokensUsed,
            wave37TokensUsed = payload.wave37TokensUsed,
            portal39TokensUsed = payload.portal39TokensUsed,
            nextTokenRefillEpochMs = refillAt,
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
            giftedFreeGiftingPermanent = payload.giftedFreeGiftingPermanent,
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
