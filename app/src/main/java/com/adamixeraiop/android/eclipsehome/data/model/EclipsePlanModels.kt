package com.adamixeraiop.android.eclipsehome.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

enum class EclipseTier(val label: String) {
    FREE("Free"),
    PREMIUM_LITE("Premium-Lite"),
    PREMIUM_FULL("Premium")
}

enum class EclipseSubscriptionTier(
    val id: String,
    val label: String,
    val shortLabel: String,
    val rank: Int,
    val coinCost: Int,
    val routineLimit: Int,
    val limitsMultiplier: Double,
    val tokenMultiplier: Double,
    val resetCooldownMs: Long,
    val resetLabel: String,
    val giftingDiscountPercent: Int,
    val maxDevices: Int,
    val maxSensors: Int,
    val maxAdmins: Int,
    val maxRules: Int,
    val maxSavedHistory: Int,
    val unlockSummary: String
) {
    FREE(
        id = "FREE",
        label = "EclipseHome Free",
        shortLabel = "Free",
        rank = 0,
        coinCost = 0,
        routineLimit = 5,
        limitsMultiplier = 1.0,
        tokenMultiplier = 1.0,
        resetCooldownMs = 24L * 3_600_000L,
        resetLabel = "24h",
        giftingDiscountPercent = 0,
        maxDevices = 15,
        maxSensors = 15,
        maxAdmins = 5,
        maxRules = 15,
        maxSavedHistory = 0,
        unlockSummary = "Carbon unlimited • Helium 50K • Hydrogen 35K"
    ),
    LITE(
        id = "LITE",
        label = "EclipseHome Lite",
        shortLabel = "Lite",
        rank = 1,
        coinCost = 250,
        routineLimit = 15,
        limitsMultiplier = 1.0,
        tokenMultiplier = 2.0,
        resetCooldownMs = 8L * 3_600_000L,
        resetLabel = "8h",
        giftingDiscountPercent = 25,
        maxDevices = 25,
        maxSensors = 25,
        maxAdmins = 25,
        maxRules = 25,
        maxSavedHistory = 25,
        unlockSummary = "AI 3.9 Portal • 2× tokens • 15 routines • 8h reset • -25% gifting"
    ),
    ESSENTIAL(
        id = "ESSENTIAL",
        label = "EclipseHome Essential",
        shortLabel = "Essential",
        rank = 2,
        coinCost = 450,
        routineLimit = 45,
        limitsMultiplier = 3.0,
        tokenMultiplier = 3.0,
        resetCooldownMs = 4L * 3_600_000L,
        resetLabel = "4h",
        giftingDiscountPercent = 30,
        maxDevices = 45,
        maxSensors = 45,
        maxAdmins = 45,
        maxRules = 45,
        maxSavedHistory = 45,
        unlockSummary = "Lite + AI 4.9 Energy & 3.7 Wave • 3× limits & tokens • 4h reset • -30% gifting"
    ),
    PLUS(
        id = "PLUS",
        label = "EclipseHome Plus",
        shortLabel = "Plus",
        rank = 3,
        coinCost = 550,
        routineLimit = 68,
        limitsMultiplier = 4.5,
        tokenMultiplier = 4.5,
        resetCooldownMs = 2L * 3_600_000L + 30L * 60_000L,
        resetLabel = "2h 30m",
        giftingDiscountPercent = 35,
        maxDevices = 68,
        maxSensors = 68,
        maxAdmins = 68,
        maxRules = 68,
        maxSavedHistory = 68,
        unlockSummary = "Essential + AI 4 Radium • 4.5× limits & tokens • 2h 30m reset • -35% gifting"
    ),
    PRO(
        id = "PRO",
        label = "EclipseHome Pro",
        shortLabel = "Pro",
        rank = 4,
        coinCost = 750,
        routineLimit = 75,
        limitsMultiplier = 5.0,
        tokenMultiplier = 5.0,
        resetCooldownMs = 2L * 3_600_000L,
        resetLabel = "2h",
        giftingDiscountPercent = 50,
        maxDevices = 75,
        maxSensors = 75,
        maxAdmins = 75,
        maxRules = 75,
        maxSavedHistory = 75,
        unlockSummary = "Plus + AI 4.7 OmniMatter & 3.5 Light • 5× limits & tokens • 2h reset • -50% gifting"
    ),
    MAX(
        id = "MAX",
        label = "EclipseHome Max",
        shortLabel = "Max",
        rank = 5,
        coinCost = 850,
        routineLimit = 83,
        limitsMultiplier = 5.5,
        tokenMultiplier = 5.5,
        resetCooldownMs = 2L * 3_600_000L,
        resetLabel = "2h",
        giftingDiscountPercent = 50,
        maxDevices = 83,
        maxSensors = 83,
        maxAdmins = 83,
        maxRules = 83,
        maxSavedHistory = 83,
        unlockSummary = "Pro + AI 4.5 H.P.S • 5.5× limits & tokens • 2h reset • -50% gifting"
    ),
    ULTRA(
        id = "ULTRA",
        label = "EclipseHome Ultra",
        shortLabel = "Ultra",
        rank = 6,
        coinCost = 3500,
        routineLimit = Int.MAX_VALUE,
        limitsMultiplier = Double.POSITIVE_INFINITY,
        tokenMultiplier = Double.POSITIVE_INFINITY,
        resetCooldownMs = 0L,
        resetLabel = "Instant",
        giftingDiscountPercent = 75,
        maxDevices = Int.MAX_VALUE,
        maxSensors = Int.MAX_VALUE,
        maxAdmins = Int.MAX_VALUE,
        maxRules = Int.MAX_VALUE,
        maxSavedHistory = Int.MAX_VALUE,
        unlockSummary = "Full Premium • AI 5 Uranium • Unlimited tokens & limits • -75% gifting"
    );

    fun toLegacyTier(): EclipseTier = when (this) {
        FREE -> EclipseTier.FREE
        ULTRA -> EclipseTier.PREMIUM_FULL
        LITE, ESSENTIAL, PLUS, PRO, MAX -> EclipseTier.PREMIUM_LITE
    }

    val isFullPremiumTier: Boolean
        get() = this == ULTRA

    val hasLiteOrHigher: Boolean
        get() = rank >= LITE.rank

    companion object {
        fun fromIdOrNull(raw: String?): EclipseSubscriptionTier? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }

        fun fromLegacy(
            rawSubscriptionId: String?,
            isFullPremium: Boolean,
            hasLiteAccess: Boolean
        ): EclipseSubscriptionTier {
            if (isFullPremium) return ULTRA
            val explicit = fromIdOrNull(rawSubscriptionId)
            if (explicit != null && explicit != ULTRA) {
                return if (hasLiteAccess && explicit == FREE) LITE else explicit
            }
            return if (hasLiteAccess) LITE else FREE
        }

        fun highestOf(a: EclipseSubscriptionTier, b: EclipseSubscriptionTier): EclipseSubscriptionTier =
            if (a.rank >= b.rank) a else b

        fun upgradeCostCoins(from: EclipseSubscriptionTier, to: EclipseSubscriptionTier): Int {
            if (to.rank <= from.rank) return 0
            return (to.coinCost - from.coinCost).coerceAtLeast(0)
        }

        fun upgradeTargetsAbove(current: EclipseSubscriptionTier): List<EclipseSubscriptionTier> =
            entries.filter { it.rank > current.rank }
    }
}

enum class GiftType(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subscriptionTierOrNull: EclipseSubscriptionTier? = null
) {
    PREMIUM_LITE("PREMIUM_LITE", "Premium-Lite", "Lite", null),
    PREMIUM_FULL("PREMIUM_FULL", "Premium", "Premium", null),
    TIER_LITE("TIER_LITE", "EclipseHome Lite", "Lite", EclipseSubscriptionTier.LITE),
    TIER_ESSENTIAL("TIER_ESSENTIAL", "EclipseHome Essential", "Essential", EclipseSubscriptionTier.ESSENTIAL),
    TIER_PLUS("TIER_PLUS", "EclipseHome Plus", "Plus", EclipseSubscriptionTier.PLUS),
    TIER_PRO("TIER_PRO", "EclipseHome Pro", "Pro", EclipseSubscriptionTier.PRO),
    TIER_MAX("TIER_MAX", "EclipseHome Max", "Max", EclipseSubscriptionTier.MAX),
    TIER_ULTRA("TIER_ULTRA", "EclipseHome Ultra", "Ultra", EclipseSubscriptionTier.ULTRA),
    FREE_GIFTING("FREE_GIFTING", "Free Gifting", "Free Gift", null);

    val isBetaSubscriptionTierGift: Boolean
        get() = subscriptionTierOrNull != null

    fun toEclipseTierOrNull(): EclipseTier? = when (this) {
        PREMIUM_LITE, TIER_LITE, TIER_ESSENTIAL, TIER_PLUS, TIER_PRO, TIER_MAX -> EclipseTier.PREMIUM_LITE
        PREMIUM_FULL, TIER_ULTRA -> EclipseTier.PREMIUM_FULL
        FREE_GIFTING -> null
    }

    companion object {
        fun availableForBuild(
            isBetaBuild: Boolean = true
        ): List<GiftType> = if (isBetaBuild) {
            listOf(TIER_LITE, TIER_ESSENTIAL, TIER_PLUS, TIER_PRO, TIER_MAX, TIER_ULTRA, FREE_GIFTING)
        } else {
            listOf(PREMIUM_LITE, PREMIUM_FULL, FREE_GIFTING)
        }

        fun fromRaw(raw: String?): GiftType? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }

        fun fromTier(tier: EclipseTier): GiftType = when (tier) {
            EclipseTier.PREMIUM_FULL -> PREMIUM_FULL
            else -> PREMIUM_LITE
        }

        fun fromSubscriptionTier(tier: EclipseSubscriptionTier): GiftType? = when (tier) {
            EclipseSubscriptionTier.FREE -> null
            EclipseSubscriptionTier.LITE -> TIER_LITE
            EclipseSubscriptionTier.ESSENTIAL -> TIER_ESSENTIAL
            EclipseSubscriptionTier.PLUS -> TIER_PLUS
            EclipseSubscriptionTier.PRO -> TIER_PRO
            EclipseSubscriptionTier.MAX -> TIER_MAX
            EclipseSubscriptionTier.ULTRA -> TIER_ULTRA
        }
    }
}

enum class GiftDurationUnit(val id: String, val singular: String, val plural: String) {
    DAYS("DAYS", "day", "days"),
    WEEKS("WEEKS", "week", "weeks"),
    MONTHS("MONTHS", "month", "months"),
    YEARS("YEARS", "year", "years"),
    PERMANENT("PERMANENT", "Permanent", "Permanent"),
    CREDITS("CREDITS", "free gifting", "free giftings");

    companion object {
        fun fromRaw(raw: String?): GiftDurationUnit =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: DAYS
    }
}

enum class GiftDuration(val id: String, val label: String) {
    ONE_YEAR("ONE_YEAR", "1 Year"),
    PERMANENT("PERMANENT", "Permanent"),
    CUSTOM("CUSTOM", "Custom");

    companion object {
        fun fromRaw(raw: String?): GiftDuration =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: ONE_YEAR
    }
}

data class GiftDurationQuote(
    val unit: GiftDurationUnit,
    val amount: Int,
    val totalDays: Int,
    val displayLabel: String,
    val coinCost: Int,
    val formulaSummary: String,
    val modelLabel: String,
    val durationEnum: GiftDuration = when {
        unit == GiftDurationUnit.PERMANENT -> GiftDuration.PERMANENT
        unit == GiftDurationUnit.YEARS && amount == 1 -> GiftDuration.ONE_YEAR
        else -> GiftDuration.CUSTOM
    },
    val baseCoinCost: Int = coinCost,
    val discountPercent: Int = 0
)

data class ReceivedGiftNotification(
    val giftId: String,
    val giftType: GiftType,
    val durationLabel: String,
    val hideSenderName: Boolean,
    val senderDisplayName: String
)

object EclipsePlanLimits {
    const val OWNER_LIFETIME_EMAIL = "bououkdaadam962@gmail.com"
    const val FREE_MAX_DEVICES = 15
    const val FREE_MAX_SENSORS = 15
    const val FREE_MAX_ADMINS = 5
    const val FREE_MAX_ROUTINES = 15
    const val FREE_MAX_RULES = 15
    const val FREE_SHARED_TOKEN_CAP = 1000

    const val LITE_MAX_DEVICES = 25
    const val LITE_MAX_SENSORS = 25
    const val LITE_MAX_ADMINS = 25
    const val LITE_MAX_ROUTINES = 25
    const val LITE_MAX_RULES = 25
    const val LITE_MAX_SAVED_HISTORY = 25
    const val LITE_SHARED_TOKEN_CAP = 200_000
    const val LITE_CAP_MULTIPLIER = 3L
    const val LITE_URANIUM_TOKEN_CAP = 100_000L
    const val LITE_LIGHT_3_5_TOKEN_CAP = 1_000_000L * LITE_CAP_MULTIPLIER
    const val LITE_WAVE_3_7_TOKEN_CAP = 1_000_000L * LITE_CAP_MULTIPLIER
    const val LITE_PORTAL_3_9_TOKEN_CAP = 1_000_000L * LITE_CAP_MULTIPLIER

    const val FREE_TOKEN_RESET_COOLDOWN_MS = 24L * 3_600_000L
    const val LITE_TOKEN_RESET_COOLDOWN_MS = 8L * 3_600_000L
    const val TOKEN_REFILL_INTERVAL_MS = FREE_TOKEN_RESET_COOLDOWN_MS

    val LIMITED_QUOTA_MODELS: List<EclipseAiModel>
        get() = listOf(
            EclipseAiModel.HELIUM,
            EclipseAiModel.HYDROGEN,
            EclipseAiModel.RADIUM,
            EclipseAiModel.OMNIMATER_4_7,
            EclipseAiModel.ENERGY_4_9,
            EclipseAiModel.HPS_4_5,
            EclipseAiModel.LIGHT_3_5,
            EclipseAiModel.WAVE_3_7,
            EclipseAiModel.PORTAL_3_9
        )

    const val BETA_SECONDS_PER_COIN = 5_400L // 1 hour 30 minutes
    const val BETA_WEEKLY_STREAK_BONUS_COINS = 0
    const val BETA_YEARLY_STREAK_BONUS_COINS = 0

    const val BETA_HELIUM_BASE_CAP = 50_000L
    const val BETA_HYDROGEN_BASE_CAP = 35_000L
    const val BETA_CREATIVE_BASE_CAP = 10_000L
    const val BETA_RADIUM_BASE_CAP = 5_000L
    const val BETA_OMNIMATER_BASE_CAP = 1_000L
    const val BETA_HPS_BASE_CAP = 1_500L
    const val BETA_ENERGY_BASE_CAP = 500L

    const val LIVE_5_5_REASONING_MODEL = "gemini-live-1"
    const val LIVE_5_5_TTS_MODEL = "gemini-3.8-flash-tts"
    const val LIVE_5_5_TRANSCRIBE_MODEL = "gemini-transcribe-live-1"
    const val LIVE_5_5_PREVIEW_FALLBACK_REASONING_MODEL = "gemini-4-live"
    const val LIVE_5_5_PREVIEW_FALLBACK_TTS_MODEL = "gemini-3.1-flash-tts-preview"

    fun betaBaseTokenCapFor(model: EclipseAiModel): Long? = when (model) {
        EclipseAiModel.CARBON -> null
        EclipseAiModel.HELIUM -> BETA_HELIUM_BASE_CAP
        EclipseAiModel.HYDROGEN -> BETA_HYDROGEN_BASE_CAP
        EclipseAiModel.LIGHT_3_5,
        EclipseAiModel.WAVE_3_7,
        EclipseAiModel.PORTAL_3_9 -> BETA_CREATIVE_BASE_CAP
        EclipseAiModel.RADIUM -> BETA_RADIUM_BASE_CAP
        EclipseAiModel.OMNIMATER_4_7 -> BETA_OMNIMATER_BASE_CAP
        EclipseAiModel.ENERGY_4_9 -> BETA_ENERGY_BASE_CAP
        EclipseAiModel.HPS_4_5 -> BETA_HPS_BASE_CAP
        EclipseAiModel.URANIUM,
        EclipseAiModel.LIVE_5_5 -> null
    }

    /**
     * Token multiplier for Uranium Studio skills:
     * - Uranium runs all skills at 1x.
     * - On Beta 1.1.2-Beta, Omnimatter 4.7 runs Canvas at 1x while all other skills stay 2x.
     * - All other models run cross-model skills at 2x.
     */
    fun skillTokenMultiplier(
        model: EclipseAiModel,
        hasActiveSkill: Boolean,
        isCanvasSkill: Boolean = false,
        isBetaBuild: Boolean = true
    ): Int {
        if (!hasActiveSkill) return 1
        if (model == EclipseAiModel.URANIUM) return 1
        if (isBetaBuild && model == EclipseAiModel.OMNIMATER_4_7 && isCanvasSkill) return 1
        return 2
    }

    fun nextTierAbove(current: EclipseSubscriptionTier): EclipseSubscriptionTier =
        EclipseSubscriptionTier.entries.firstOrNull { it.rank == current.rank + 1 }
            ?: EclipseSubscriptionTier.ULTRA

    fun betaMinimumSubscriptionTierFor(model: EclipseAiModel): EclipseSubscriptionTier = when (model) {
        EclipseAiModel.CARBON,
        EclipseAiModel.HELIUM,
        EclipseAiModel.HYDROGEN -> EclipseSubscriptionTier.FREE
        EclipseAiModel.PORTAL_3_9 -> EclipseSubscriptionTier.LITE
        EclipseAiModel.ENERGY_4_9,
        EclipseAiModel.WAVE_3_7 -> EclipseSubscriptionTier.ESSENTIAL
        EclipseAiModel.RADIUM -> EclipseSubscriptionTier.PLUS
        EclipseAiModel.OMNIMATER_4_7,
        EclipseAiModel.LIGHT_3_5 -> EclipseSubscriptionTier.PRO
        EclipseAiModel.HPS_4_5 -> EclipseSubscriptionTier.MAX
        EclipseAiModel.URANIUM,
        EclipseAiModel.LIVE_5_5 -> EclipseSubscriptionTier.ULTRA
    }

    fun canAccessModel(
        model: EclipseAiModel,
        subscriptionTier: EclipseSubscriptionTier,
        isBetaBuild: Boolean = true
    ): Boolean {
        if (!isBetaBuild) {
            return when (model.minimumTier) {
                EclipseTier.FREE -> true
                EclipseTier.PREMIUM_LITE -> subscriptionTier.hasLiteOrHigher
                EclipseTier.PREMIUM_FULL -> subscriptionTier.isFullPremiumTier
            }
        }
        return subscriptionTier.rank >= betaMinimumSubscriptionTierFor(model).rank
    }

    fun modelCapFor(
        model: EclipseAiModel,
        subscriptionTier: EclipseSubscriptionTier,
        isBetaBuild: Boolean = true
    ): Long? {
        if (!isBetaBuild) {
            return modelCapFor(model, subscriptionTier.toLegacyTier())
        }
        if (subscriptionTier == EclipseSubscriptionTier.ULTRA) return null
        if (!canAccessModel(model, subscriptionTier, isBetaBuild = true)) return 0L
        val base = betaBaseTokenCapFor(model) ?: return null
        return kotlin.math.round(base.toDouble() * subscriptionTier.tokenMultiplier).toLong().coerceAtLeast(base)
    }

    fun modelCapFor(model: EclipseAiModel, tier: EclipseTier): Long? = when (tier) {
        EclipseTier.PREMIUM_FULL -> null
        EclipseTier.PREMIUM_LITE -> when (model) {
            EclipseAiModel.CARBON -> null
            EclipseAiModel.URANIUM,
            EclipseAiModel.LIVE_5_5,
            EclipseAiModel.HPS_4_5,
            EclipseAiModel.ENERGY_4_9 -> 0L
            EclipseAiModel.LIGHT_3_5 -> LITE_LIGHT_3_5_TOKEN_CAP
            EclipseAiModel.WAVE_3_7 -> LITE_WAVE_3_7_TOKEN_CAP
            EclipseAiModel.PORTAL_3_9 -> LITE_PORTAL_3_9_TOKEN_CAP
            EclipseAiModel.OMNIMATER_4_7 -> 10_000L * LITE_CAP_MULTIPLIER
            EclipseAiModel.HELIUM, EclipseAiModel.HYDROGEN, EclipseAiModel.RADIUM ->
                model.maxCurrencyTokens?.times(LITE_CAP_MULTIPLIER)
        }
        EclipseTier.FREE -> when (model) {
            EclipseAiModel.CARBON -> null
            EclipseAiModel.LIGHT_3_5,
            EclipseAiModel.WAVE_3_7,
            EclipseAiModel.PORTAL_3_9,
            EclipseAiModel.HPS_4_5,
            EclipseAiModel.ENERGY_4_9,
            EclipseAiModel.URANIUM,
            EclipseAiModel.LIVE_5_5 -> 0L
            EclipseAiModel.OMNIMATER_4_7 -> 10_000L
            EclipseAiModel.HELIUM,
            EclipseAiModel.HYDROGEN,
            EclipseAiModel.RADIUM -> model.maxCurrencyTokens
        }
    }

    fun secondsPerCoin(isBetaBuild: Boolean = true): Long =
        if (isBetaBuild) BETA_SECONDS_PER_COIN else SECONDS_PER_COIN

    fun weeklyStreakBonusCoins(isBetaBuild: Boolean = true): Int =
        if (isBetaBuild) BETA_WEEKLY_STREAK_BONUS_COINS else WEEKLY_STREAK_BONUS_COINS

    fun yearlyStreakBonusCoins(isBetaBuild: Boolean = true): Int =
        if (isBetaBuild) BETA_YEARLY_STREAK_BONUS_COINS else YEARLY_STREAK_BONUS_COINS

    fun tokenResetCooldownMs(
        subscriptionTier: EclipseSubscriptionTier,
        isBetaBuild: Boolean = true
    ): Long = if (isBetaBuild) {
        subscriptionTier.resetCooldownMs
    } else {
        tokenResetCooldownMs(subscriptionTier.toLegacyTier())
    }

    fun formatFullTokenCount(tokens: Long): String =
        java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(tokens.coerceAtLeast(0L))

    fun formatCompactTokenCount(tokens: Long): String {
        val safe = tokens.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000_000_000L && safe % 1_000_000_000_000L == 0L -> "${safe / 1_000_000_000_000L}T"
            safe >= 1_000_000_000_000L -> String.format(java.util.Locale.US, "%.1fT", safe / 1_000_000_000_000.0)
            safe >= 1_000_000_000L && safe % 1_000_000_000L == 0L -> "${safe / 1_000_000_000L}B"
            safe >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1fB", safe / 1_000_000_000.0)
            else -> formatFullTokenCount(safe)
        }
    }

    fun formatDurationShort(ms: Long): String {
        val diff = ms.coerceAtLeast(0L)
        if (diff == 0L) return "now"
        val totalMinutes = ((diff + 59_999L) / 60_000L).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes.coerceAtLeast(1)}m"
        }
    }

    fun tokenResetCooldownMs(tier: EclipseTier): Long = when (tier) {
        EclipseTier.PREMIUM_LITE -> LITE_TOKEN_RESET_COOLDOWN_MS
        EclipseTier.FREE -> FREE_TOKEN_RESET_COOLDOWN_MS
        EclipseTier.PREMIUM_FULL -> 0L
    }

    fun tokenResetCooldownHours(tier: EclipseTier): Int = when (tier) {
        EclipseTier.PREMIUM_LITE -> 8
        EclipseTier.FREE -> 24
        EclipseTier.PREMIUM_FULL -> 0
    }

    fun effectiveTokenCost(
        baseTokens: Int,
        skillMultiplier: Int = 1,
        thinkingLevel: EclipseThinkingLevel = EclipseThinkingLevel.MED
    ): Int {
        val safeBase = baseTokens.coerceAtLeast(0).toLong()
        val safeSkill = skillMultiplier.coerceAtLeast(1).toLong()
        val safeThink = thinkingLevel.tokenMultiplier.coerceAtLeast(1).toLong()
        return (safeBase * safeSkill * safeThink).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    const val PREMIUM_LITE_COIN_COST = 250
    const val PREMIUM_LITE_STREAK_DAYS = 183
    const val PREMIUM_COIN_COST = 500
    const val PREMIUM_UPGRADE_FROM_LITE_COST = 250
    const val STREAK_MIN_ACTIVE_SECONDS = 30L
    const val STREAK_MIN_APP_OPENS = 15
    const val GOOGLE_SIGNIN_BONUS_COINS = 5
    const val COINS_PER_ACTIVE_HOUR = 1
    const val SECONDS_PER_COIN = 3_600L
    const val DAILY_STREAK_COINS = 0
    const val WEEKLY_STREAK_BONUS_COINS = 40
    const val YEARLY_STREAK_DAYS = 365
    const val YEARLY_STREAK_BONUS_COINS = 2500
    const val YEARLY_STREAK_PREMIUM_DURATION_MS = 30L * 24L * 60L * 60L * 1000L
    const val PREMIUM_TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L
    const val GIFT_DURATION_ONE_YEAR_MS = 365L * 24L * 60L * 60L * 1000L
    const val GIFT_LITE_ONE_YEAR_COST = 300
    const val GIFT_PRO_ONE_YEAR_COST = 600
    const val GIFT_LITE_PERMANENT_COST = 400
    const val GIFT_PRO_PERMANENT_COST = 750
    const val GIFT_FREE_GIFTING_CREDIT_COST = 950
    const val GIFT_FREE_GIFTING_ONE_YEAR_COST = 950
    const val GIFT_FREE_GIFTING_PERMANENT_COST = 3500
    const val GIFT_FREE_GIFTING_MAX_CREDITS_PER_GIFT = 50

    const val GIFT_LITE_DAY_RATE = 2
    const val GIFT_LITE_WEEK_RATE = 12
    const val GIFT_LITE_MONTH_RATE = 30
    const val GIFT_PRO_DAY_RATE = 4
    const val GIFT_PRO_WEEK_RATE = 24
    const val GIFT_PRO_MONTH_RATE = 60
    const val GIFT_FREE_GIFTING_DAY_RATE = 950
    const val GIFT_FREE_GIFTING_WEEK_RATE = 950
    const val GIFT_FREE_GIFTING_MONTH_RATE = 950

    const val GIFT_LITE_DISCOUNT_PERCENT = 25
    const val GIFT_PREMIUM_DISCOUNT_PERCENT = 75

    fun isOwnerEmail(email: String): Boolean =
        email.trim().equals(OWNER_LIFETIME_EMAIL, ignoreCase = true)

    fun giftingDiscountPercent(
        senderEmail: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false,
        giftType: GiftType? = null
    ): Int = when {
        isOwnerEmail(senderEmail) -> 100
        hasFreeGiftingPass && giftType != GiftType.FREE_GIFTING -> 100
        senderTier == EclipseTier.PREMIUM_FULL -> GIFT_PREMIUM_DISCOUNT_PERCENT
        senderTier == EclipseTier.PREMIUM_LITE -> GIFT_LITE_DISCOUNT_PERCENT
        else -> 0
    }

    fun giftingDiscountPercentForSubscription(
        senderEmail: String,
        subscriptionTier: EclipseSubscriptionTier,
        hasFreeGiftingPass: Boolean = false,
        giftType: GiftType? = null,
        isBetaBuild: Boolean = true
    ): Int = when {
        isOwnerEmail(senderEmail) -> 100
        hasFreeGiftingPass && giftType != GiftType.FREE_GIFTING -> 100
        isBetaBuild -> subscriptionTier.giftingDiscountPercent
        else -> giftingDiscountPercent(senderEmail, subscriptionTier.toLegacyTier(), hasFreeGiftingPass, giftType)
    }

    fun applyGiftingDiscount(baseCost: Int, discountPercent: Int): Int {
        if (baseCost <= 0 || discountPercent >= 100) return 0
        if (discountPercent <= 0) return baseCost
        val payPercent = (100 - discountPercent).coerceIn(1, 100)
        return maxOf(1, ((baseCost * payPercent) + 50) / 100)
    }

    const val BETA_TIER_GIFT_PERMANENT_MULTIPLIER = 3

    fun betaPermanentGiftCostCoins(tier: EclipseSubscriptionTier): Int =
        tier.coinCost * BETA_TIER_GIFT_PERMANENT_MULTIPLIER

    fun betaOneYearGiftCostCoins(tier: EclipseSubscriptionTier): Int {
        val perm = betaPermanentGiftCostCoins(tier)
        if (perm <= 0) return 0
        return ((perm * 80) + 50) / 100
    }

    fun betaMonthGiftRateCoins(tier: EclipseSubscriptionTier): Int {
        val year = betaOneYearGiftCostCoins(tier)
        if (year <= 0) return 0
        return ((year * 10) + 50) / 100
    }

    fun betaWeekGiftRateCoins(tier: EclipseSubscriptionTier): Int {
        val year = betaOneYearGiftCostCoins(tier)
        if (year <= 0) return 0
        return ((year * 4) + 50) / 100
    }

    fun betaDayGiftRateCoins(tier: EclipseSubscriptionTier): Int {
        val year = betaOneYearGiftCostCoins(tier)
        if (year <= 0) return 0
        return maxOf(1, (year + 75) / 150)
    }

    fun baseGiftCostCoins(giftType: GiftType, duration: GiftDuration): Int {
        val subTier = giftType.subscriptionTierOrNull
        if (subTier != null) {
            return if (duration == GiftDuration.PERMANENT) {
                betaPermanentGiftCostCoins(subTier)
            } else {
                betaOneYearGiftCostCoins(subTier)
            }
        }
        return when (giftType) {
            GiftType.PREMIUM_LITE -> if (duration == GiftDuration.PERMANENT) GIFT_LITE_PERMANENT_COST else GIFT_LITE_ONE_YEAR_COST
            GiftType.PREMIUM_FULL -> if (duration == GiftDuration.PERMANENT) GIFT_PRO_PERMANENT_COST else GIFT_PRO_ONE_YEAR_COST
            GiftType.FREE_GIFTING -> if (duration == GiftDuration.PERMANENT) GIFT_FREE_GIFTING_PERMANENT_COST else GIFT_FREE_GIFTING_CREDIT_COST
            else -> 0
        }
    }

    fun giftCostCoins(
        giftType: GiftType,
        duration: GiftDuration,
        senderEmail: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false,
        senderSubscriptionTier: EclipseSubscriptionTier? = null,
        isBetaBuild: Boolean = true
    ): Int {
        val base = baseGiftCostCoins(giftType, duration)
        val discount = if (senderSubscriptionTier != null) {
            giftingDiscountPercentForSubscription(
                senderEmail,
                senderSubscriptionTier,
                hasFreeGiftingPass,
                giftType,
                isBetaBuild = isBetaBuild
            )
        } else {
            giftingDiscountPercent(senderEmail, senderTier, hasFreeGiftingPass, giftType)
        }
        return applyGiftingDiscount(base, discount)
    }

    fun giftCostCoins(
        tier: EclipseTier,
        duration: GiftDuration,
        senderEmail: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false
    ): Int {
        if (tier == EclipseTier.FREE) return 0
        return giftCostCoins(GiftType.fromTier(tier), duration, senderEmail, senderTier, hasFreeGiftingPass)
    }

    fun calculateCustomGiftQuote(
        giftType: GiftType,
        unit: GiftDurationUnit,
        rawAmount: Int,
        senderEmail: String,
        modelLabel: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false,
        senderSubscriptionTier: EclipseSubscriptionTier? = null,
        isBetaBuild: Boolean = true
    ): GiftDurationQuote {
        val isOwner = isOwnerEmail(senderEmail)
        val effectiveUnit = if (giftType == GiftType.FREE_GIFTING && unit != GiftDurationUnit.PERMANENT) {
            GiftDurationUnit.CREDITS
        } else {
            unit
        }
        val clampedAmount = when (effectiveUnit) {
            GiftDurationUnit.DAYS -> rawAmount.coerceIn(1, 365)
            GiftDurationUnit.WEEKS -> rawAmount.coerceIn(1, 52)
            GiftDurationUnit.MONTHS -> rawAmount.coerceIn(1, 12)
            GiftDurationUnit.YEARS -> rawAmount.coerceIn(1, 10)
            GiftDurationUnit.CREDITS -> rawAmount.coerceIn(1, GIFT_FREE_GIFTING_MAX_CREDITS_PER_GIFT)
            GiftDurationUnit.PERMANENT -> 1
        }
        val totalDays = when (effectiveUnit) {
            GiftDurationUnit.DAYS -> clampedAmount
            GiftDurationUnit.WEEKS -> clampedAmount * 7
            GiftDurationUnit.MONTHS -> clampedAmount * 30
            GiftDurationUnit.YEARS -> clampedAmount * 365
            GiftDurationUnit.CREDITS, GiftDurationUnit.PERMANENT -> 0
        }
        val displayLabel = when (effectiveUnit) {
            GiftDurationUnit.PERMANENT -> "Permanent"
            GiftDurationUnit.CREDITS -> "$clampedAmount ${if (clampedAmount == 1) "free gifting" else "free giftings"}"
            else -> "$clampedAmount ${if (clampedAmount == 1) effectiveUnit.singular else effectiveUnit.plural}"
        }
        val subTier = giftType.subscriptionTierOrNull
        val oneYearCap = if (subTier != null) betaOneYearGiftCostCoins(subTier) else when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_ONE_YEAR_COST
            GiftType.PREMIUM_FULL -> GIFT_PRO_ONE_YEAR_COST
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_CREDIT_COST
            else -> 0
        }
        val permanentCost = if (subTier != null) betaPermanentGiftCostCoins(subTier) else when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_PERMANENT_COST
            GiftType.PREMIUM_FULL -> GIFT_PRO_PERMANENT_COST
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_PERMANENT_COST
            else -> 0
        }
        val dayRate = if (subTier != null) betaDayGiftRateCoins(subTier) else when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_DAY_RATE
            GiftType.PREMIUM_FULL -> GIFT_PRO_DAY_RATE
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_CREDIT_COST
            else -> 0
        }
        val weekRate = if (subTier != null) betaWeekGiftRateCoins(subTier) else when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_WEEK_RATE
            GiftType.PREMIUM_FULL -> GIFT_PRO_WEEK_RATE
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_CREDIT_COST
            else -> 0
        }
        val monthRate = if (subTier != null) betaMonthGiftRateCoins(subTier) else when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_MONTH_RATE
            GiftType.PREMIUM_FULL -> GIFT_PRO_MONTH_RATE
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_CREDIT_COST
            else -> 0
        }
        val baseCost = when (effectiveUnit) {
            GiftDurationUnit.PERMANENT -> permanentCost
            GiftDurationUnit.CREDITS -> clampedAmount * GIFT_FREE_GIFTING_CREDIT_COST
            GiftDurationUnit.YEARS -> clampedAmount * oneYearCap
            GiftDurationUnit.MONTHS -> minOf(oneYearCap, clampedAmount * monthRate)
            GiftDurationUnit.WEEKS -> minOf(oneYearCap, clampedAmount * weekRate)
            GiftDurationUnit.DAYS -> minOf(oneYearCap, clampedAmount * dayRate)
        }
        val discountPercent = if (senderSubscriptionTier != null) {
            giftingDiscountPercentForSubscription(
                senderEmail,
                senderSubscriptionTier,
                hasFreeGiftingPass,
                giftType,
                isBetaBuild = isBetaBuild
            )
        } else {
            giftingDiscountPercent(senderEmail, senderTier, hasFreeGiftingPass, giftType)
        }
        val finalCost = applyGiftingDiscount(baseCost, discountPercent)
        val baseFormula = when (effectiveUnit) {
            GiftDurationUnit.PERMANENT -> if (subTier != null) {
                "Permanent base price (${permanentCost}c = 3× ${subTier.coinCost}c)"
            } else {
                "Permanent base price (${permanentCost}c)"
            }
            GiftDurationUnit.CREDITS -> "$clampedAmount × ${GIFT_FREE_GIFTING_CREDIT_COST}c per free gifting"
            GiftDurationUnit.YEARS -> "$clampedAmount × ${oneYearCap}c/year"
            GiftDurationUnit.MONTHS -> {
                val raw = clampedAmount * monthRate
                if (raw > oneYearCap) "Capped at 1-year price (${oneYearCap}c)" else "$clampedAmount × ${monthRate}c/month"
            }
            GiftDurationUnit.WEEKS -> {
                val raw = clampedAmount * weekRate
                if (raw > oneYearCap) "Capped at 1-year price (${oneYearCap}c)" else "$clampedAmount × ${weekRate}c/week"
            }
            GiftDurationUnit.DAYS -> {
                val raw = clampedAmount * dayRate
                if (raw > oneYearCap) "Capped at 1-year price (${oneYearCap}c)" else "$clampedAmount × ${dayRate}c/day"
            }
        }
        val freePassApplies = hasFreeGiftingPass && giftType != GiftType.FREE_GIFTING
        val tierDiscountLabel = when {
            senderSubscriptionTier != null && isBetaBuild && discountPercent > 0 ->
                "${senderSubscriptionTier.shortLabel} $discountPercent% off"
            discountPercent == GIFT_PREMIUM_DISCOUNT_PERCENT -> "Premium 75% off"
            discountPercent == GIFT_LITE_DISCOUNT_PERCENT -> "Premium-Lite 25% off"
            discountPercent > 0 -> "$discountPercent% off"
            else -> null
        }
        val formulaSummary = when {
            isOwner -> "Owner Pass free override ($displayLabel)"
            freePassApplies -> "Free Gifting active · 100% off ($displayLabel)"
            tierDiscountLabel != null -> "$baseFormula · $tierDiscountLabel"
            else -> baseFormula
        }
        return GiftDurationQuote(
            unit = effectiveUnit,
            amount = clampedAmount,
            totalDays = totalDays,
            displayLabel = displayLabel,
            coinCost = finalCost,
            formulaSummary = formulaSummary,
            modelLabel = modelLabel,
            durationEnum = when (effectiveUnit) {
                GiftDurationUnit.PERMANENT -> GiftDuration.PERMANENT
                GiftDurationUnit.YEARS -> if (clampedAmount == 1) GiftDuration.ONE_YEAR else GiftDuration.CUSTOM
                else -> GiftDuration.CUSTOM
            },
            baseCoinCost = baseCost,
            discountPercent = discountPercent
        )
    }

    fun calculateCustomGiftQuote(
        tier: EclipseTier,
        unit: GiftDurationUnit,
        rawAmount: Int,
        senderEmail: String,
        modelLabel: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false
    ): GiftDurationQuote = calculateCustomGiftQuote(
        giftType = GiftType.fromTier(tier),
        unit = unit,
        rawAmount = rawAmount,
        senderEmail = senderEmail,
        modelLabel = modelLabel,
        senderTier = senderTier,
        hasFreeGiftingPass = hasFreeGiftingPass
    )

    /** Deterministic offline/fallback parser for typed gift durations like "30 days", "2 weeks", "6 months", "1 year", "forever". */
    fun parseDurationTextFallback(
        rawText: String,
        giftType: GiftType,
        senderEmail: String,
        modelLabel: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false,
        senderSubscriptionTier: EclipseSubscriptionTier? = null
    ): GiftDurationQuote? {
        val text = rawText.trim().lowercase()
        if (text.isBlank()) return null
        if (text.contains("perm") || text.contains("forever") || text.contains("lifetime") || text.contains("infinite") || text.contains("unlimited")) {
            return calculateCustomGiftQuote(giftType, GiftDurationUnit.PERMANENT, 1, senderEmail, modelLabel, senderTier, hasFreeGiftingPass, senderSubscriptionTier)
        }
        val numMatch = Regex("""(\d+)""").find(text)
        val number = numMatch?.groupValues?.get(1)?.toIntOrNull()
        if (giftType == GiftType.FREE_GIFTING) {
            val count = number ?: return null
            if (count <= 0) return null
            return calculateCustomGiftQuote(giftType, GiftDurationUnit.CREDITS, count, senderEmail, modelLabel, senderTier, hasFreeGiftingPass, senderSubscriptionTier)
        }
        val unit = when {
            Regex("""\b(year|years|yr|yrs|an|ans|année|années)\b""").containsMatchIn(text) -> GiftDurationUnit.YEARS
            Regex("""\b(month|months|mo|mos|mois)\b""").containsMatchIn(text) -> GiftDurationUnit.MONTHS
            Regex("""\b(week|weeks|wk|wks|semaine|semaines)\b""").containsMatchIn(text) -> GiftDurationUnit.WEEKS
            Regex("""\b(day|days|d|jour|jours)\b""").containsMatchIn(text) -> GiftDurationUnit.DAYS
            number != null -> GiftDurationUnit.DAYS
            else -> return null
        }
        val amount = (number ?: 1).coerceAtLeast(1)
        return calculateCustomGiftQuote(giftType, unit, amount, senderEmail, modelLabel, senderTier, hasFreeGiftingPass, senderSubscriptionTier)
    }

    fun parseDurationTextFallback(
        rawText: String,
        tier: EclipseTier,
        senderEmail: String,
        modelLabel: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false
    ): GiftDurationQuote? = parseDurationTextFallback(
        rawText = rawText,
        giftType = GiftType.fromTier(tier),
        senderEmail = senderEmail,
        modelLabel = modelLabel,
        senderTier = senderTier,
        hasFreeGiftingPass = hasFreeGiftingPass
    )

    /**
     * Strict 1 token = 1 letter rule specified by the user.
     * Falls back to non-whitespace characters only when a non-empty prompt contains no letters (e.g. "2+2?"),
     * or 1 token for file-only prompts without typed text.
     */
    fun countLetterTokens(text: String, attachmentCount: Int = 0): Int {
        val letterCount = text.count { it.isLetter() }
        if (letterCount > 0) return letterCount
        val trimmed = text.trim()
        if (trimmed.isNotEmpty()) {
            return trimmed.count { !it.isWhitespace() }.coerceAtLeast(1)
        }
        return if (attachmentCount > 0) 1 else 0
    }
}

enum class EclipseAiModel(
    val id: String,
    val displayName: String,
    val shortTitle: String,
    val subtitle: String,
    val statedCapacityBadge: String,
    val maxCurrencyTokens: Long?,
    val backendModelName: String,
    val usesSharedFreePool: Boolean,
    val requiresAccessibility: Boolean,
    val minimumTier: EclipseTier,
    val logoRes: Int,
    val displayEngineBadge: String = ""
) {
    CARBON(
        id = "carbon",
        displayName = "Eclipse AI 1 Carbon",
        shortTitle = "Carbon",
        subtitle = "App guide, devices & EclipseHome help",
        statedCapacityBadge = "Unlimited tokens",
        maxCurrencyTokens = null,
        backendModelName = "gemini-3.5-flash-lite",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.FREE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_carbon
    ),
    HELIUM(
        id = "helium",
        displayName = "Eclipse AI 2 Helium",
        shortTitle = "Helium",
        subtitle = "Everyday tasks & smart device control",
        statedCapacityBadge = "100B Free • 300B Lite",
        maxCurrencyTokens = 100_000_000_000L,
        backendModelName = "gemini-3.5-flash-lite",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.FREE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_helium
    ),
    HYDROGEN(
        id = "hydrogen",
        displayName = "Eclipse AI 3 Hydrogen",
        shortTitle = "Hydrogen",
        subtitle = "Balanced power for complex tasks",
        statedCapacityBadge = "1B Free • 3B Lite",
        maxCurrencyTokens = 1_000_000_000L,
        backendModelName = "gemini-3.8-flash",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.FREE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_hydrogen
    ),
    LIGHT_3_5(
        id = "light_3_5",
        displayName = "Eclipse AI 3.5 Light",
        shortTitle = "3.5 Light",
        subtitle = "Video Maker Assistant for CapCut, InShot & Reels",
        statedCapacityBadge = "3,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = 1_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_light,
        displayEngineBadge = ""
    ),
    WAVE_3_7(
        id = "wave_3_7",
        displayName = "Eclipse AI 3.7 Wave",
        shortTitle = "3.7 Wave",
        subtitle = "Edit & create audio, music tracks and voice mixes",
        statedCapacityBadge = "3,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = 1_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_wave,
        displayEngineBadge = ""
    ),
    PORTAL_3_9(
        id = "portal_3_9",
        displayName = "Eclipse AI 3.9 Portal",
        shortTitle = "3.9 Portal",
        subtitle = "Create AI SVG art, camera coaching & photo editing",
        statedCapacityBadge = "3,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = 1_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_portal,
        displayEngineBadge = ""
    ),
    RADIUM(
        id = "radium",
        displayName = "Eclipse AI 4 Radium",
        shortTitle = "Radium",
        subtitle = "Complex tasks, Voice Access & Free phone assistant",
        statedCapacityBadge = "1,000,000 Free • 3,000,000 Lite",
        maxCurrencyTokens = 1_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = true,
        minimumTier = EclipseTier.FREE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_radium
    ),
    HPS_4_5(
        id = "hps_4_5",
        displayName = "Eclipse AI 4.5 H.P.S",
        shortTitle = "4.5 H.P.S",
        subtitle = "Privacy & security agent with Ghost Mode",
        statedCapacityBadge = "Unlimited (Full Premium)",
        maxCurrencyTokens = null,
        backendModelName = "gemini-helium",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_FULL,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_hps,
        displayEngineBadge = ""
    ),
    OMNIMATER_4_7(
        id = "omnimater_4_7",
        displayName = "Eclipse 4.7 Omnimater",
        shortTitle = "4.7 Omnimater",
        subtitle = "Coding & Canvas Professional",
        statedCapacityBadge = "10,000 Free • 30,000 Lite",
        maxCurrencyTokens = 10_000L,
        backendModelName = "gemini-helium",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.FREE,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_omnimater,
        displayEngineBadge = ""
    ),
    ENERGY_4_9(
        id = "energy_4_9",
        displayName = "Eclipse AI 4.9 Energy",
        shortTitle = "4.9 Energy",
        subtitle = "Power-aware automation, Eco Mode & peak-hour scheduling",
        statedCapacityBadge = "Unlimited (Full Premium)",
        maxCurrencyTokens = null,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_FULL,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_energy,
        displayEngineBadge = "4.9 Energy"
    ),
    URANIUM(
        id = "uranium",
        displayName = "Eclipse AI 5 Uranium",
        shortTitle = "Uranium",
        subtitle = "All AI powers + Canvas, Deep Research, Device Functions & Pro phone assistant",
        statedCapacityBadge = "Unlimited (Full Premium)",
        maxCurrencyTokens = null,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_FULL,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_uranium
    ),
    LIVE_5_5(
        id = "live_5_5",
        displayName = "Eclipse AI 5.5 Live",
        shortTitle = "5.5 Live",
        subtitle = "Real-time voice, live mic transcription & neural speech (1.1.3-Beta)",
        statedCapacityBadge = "Unlimited (Ultra) • Beta",
        maxCurrencyTokens = null,
        backendModelName = EclipsePlanLimits.LIVE_5_5_REASONING_MODEL,
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_FULL,
        logoRes = com.adamixeraiop.android.eclipsehome.R.drawable.img_ai_logo_live,
        displayEngineBadge = "Beta · Live"
    );

    val requiresPremium: Boolean
        get() = minimumTier != EclipseTier.FREE

    val isCreativeLiteModel: Boolean
        get() = this == LIGHT_3_5 || this == WAVE_3_7 || this == PORTAL_3_9

    val isBetaOnlyModel: Boolean
        get() = this == OMNIMATER_4_7 || this == ENERGY_4_9

    /**
     * Strictly gated to the 1.1.3-Beta build variant without hiding graduated 1.1.2 models.
     */
    val isLiveBetaVariantOnly: Boolean
        get() = this == LIVE_5_5

    fun effectiveSubtitle(
        isBetaBuild: Boolean = true
    ): String {
        if (!isBetaBuild) return subtitle
        return when (this) {
            RADIUM -> "All-purpose assistant, complex tasks, Voice Access & home control"
            HPS_4_5 -> "All-purpose assistant • Recommended for security & privacy (1,500 base)"
            OMNIMATER_4_7 -> "All-purpose assistant • Recommended for coding (Canvas ×1)"
            ENERGY_4_9 -> "All-purpose assistant • Recommended for viewing energy (500 base)"
            LIVE_5_5 -> "Real-time voice (gemini-live-1), TTS (gemini-3.8-flash-tts) & mic (gemini-transcribe-live-1)"
            else -> subtitle
        }
    }

    fun effectiveCapacityBadge(
        isBetaBuild: Boolean = true
    ): String {
        if (!isBetaBuild) return statedCapacityBadge
        return when (this) {
            HPS_4_5 -> "1,500 base • Scales with tier • Unlimited Ultra"
            ENERGY_4_9 -> "500 base • Scales with tier • Unlimited Ultra"
            OMNIMATER_4_7 -> "1,000 base • Canvas ×1 • Unlimited Ultra"
            LIVE_5_5 -> "Unlimited (Ultra) • Beta · Live"
            else -> statedCapacityBadge
        }
    }

    companion object {
        fun availableForBuild(
            isBetaBuild: Boolean = true,
            includeLiveBeta: Boolean = com.adamixeraiop.android.eclipsehome.BuildConfig.IS_BETA_BUILD
        ): List<EclipseAiModel> = entries.filter { model ->
            (isBetaBuild || !model.isBetaOnlyModel) &&
                (includeLiveBeta || !model.isLiveBetaVariantOnly)
        }

        fun fromId(raw: String?): EclipseAiModel {
            if (raw.equals("light_5_5", ignoreCase = true)) return LIGHT_3_5
            return entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: CARBON
        }
    }
}

enum class ThemeModeSetting {
    LIGHT,
    DARK,
    CUSTOM;

    companion object {
        fun fromRaw(raw: String?): ThemeModeSetting =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class CustomThemePreset(
    val label: String,
    val primaryHex: Long,
    val accentHex: Long,
    val surfaceHex: Long,
    val isDark: Boolean,
    val availableInLite: Boolean = false
) {
    OBSIDIAN_SOLAR("Obsidian & Gold", 0xFFF7C670, 0xFFC27918, 0xFF0D131F, true, true),
    MIDNIGHT_GEMINI("Midnight Cobalt", 0xFF3B72FF, 0xFF38BDF8, 0xFF0A0F1F, true, true),
    AURORA_VIOLET("Aurora Glass", 0xFF7C3AED, 0xFF06B6D4, 0xFF0F1024, true, true),
    EMERALD_SANCTUARY("Emerald Sanctuary", 0xFF059669, 0xFF14B8A6, 0xFFF2FBF7, false, true),
    SOLAR_AMBER("Solar Sunset", 0xFFD97706, 0xFFEA580C, 0xFFFFF8F1, false, false),
    ROSE_OBSIDIAN("Rose Obsidian", 0xFFE11D48, 0xFFA855F7, 0xFF170B16, true, false),
    CUSTOM_BUILDER("Custom Palette", 0xFFF7C670, 0xFFC27918, 0xFF0D131F, true, false);

    companion object {
        fun fromRaw(raw: String?): CustomThemePreset =
            entries.firstOrNull { it.name == raw } ?: OBSIDIAN_SOLAR
    }
}

enum class AnimationStyleSetting(val label: String, val durationScale: Float) {
    LIQUID_SMOOTH("Liquid Smooth", 1.0f),
    ENERGETIC_SPRING("Energetic Spring", 0.72f),
    MINIMAL_CRISP("Minimal Crisp", 0.35f);

    companion object {
        fun fromRaw(raw: String?): AnimationStyleSetting =
            entries.firstOrNull { it.name == raw } ?: LIQUID_SMOOTH
    }
}

enum class LauncherLogoPreset(
    val id: String,
    val label: String,
    val aliasClassName: String,
    val mipmapRes: Int,
    val isDefaultManifestEnabled: Boolean = false
) {
    DEFAULT_ECLIPSE(
        id = "default",
        label = "Eclipse Classic",
        aliasClassName = "com.adamixeraiop.android.eclipsehome.AliasDefaultEclipse",
        mipmapRes = com.adamixeraiop.android.eclipsehome.R.mipmap.ic_launcher,
        isDefaultManifestEnabled = true
    ),
    MIDNIGHT_STAR(
        id = "midnight_star",
        label = "Midnight Star",
        aliasClassName = "com.adamixeraiop.android.eclipsehome.AliasMidnightStar",
        mipmapRes = com.adamixeraiop.android.eclipsehome.R.mipmap.ic_launcher_midnight
    ),
    AURORA_GLASS(
        id = "aurora_glass",
        label = "Aurora Glass",
        aliasClassName = "com.adamixeraiop.android.eclipsehome.AliasAuroraGlass",
        mipmapRes = com.adamixeraiop.android.eclipsehome.R.mipmap.ic_launcher_aurora
    ),
    EMERALD_PULSE(
        id = "emerald_pulse",
        label = "Emerald Home",
        aliasClassName = "com.adamixeraiop.android.eclipsehome.AliasEmeraldPulse",
        mipmapRes = com.adamixeraiop.android.eclipsehome.R.mipmap.ic_launcher_emerald
    ),
    URANIUM_PRISM(
        id = "uranium_prism",
        label = "Uranium Prism",
        aliasClassName = "com.adamixeraiop.android.eclipsehome.AliasUraniumPrism",
        mipmapRes = com.adamixeraiop.android.eclipsehome.R.mipmap.ic_launcher_uranium
    );

    companion object {
        fun fromId(raw: String?): LauncherLogoPreset =
            entries.firstOrNull { it.id == raw } ?: DEFAULT_ECLIPSE
    }
}

enum class AiSkill(
    val id: String,
    val label: String,
    val description: String,
    val requiresPremium: Boolean = false
) {
    SMART_HOME_CONTROL(
        id = "smart_home_control",
        label = "Smart Home Control",
        description = "Inspect devices, control appliances, run routines, and create rules"
    ),
    CUSTOM_DEVICE_FUNCTIONS(
        id = "custom_device_functions",
        label = "Uranium Device Functions",
        description = "Create reusable custom AI presets on linked smart devices",
        requiresPremium = true
    ),
    VOICE_ACCESS_PHONE(
        id = "voice_access_phone",
        label = "Voice Access & Phone Control",
        description = "Read screen nodes, numbered taps, scrolling, typing & app launch"
    ),
    WAVE_AUDIO_STUDIO(
        id = "wave_audio_studio",
        label = "Wave 3.7 Audio & Music",
        description = "Create & edit audio clips, mixes, and playable WAV tracks",
        requiresPremium = true
    ),
    PORTAL_VISUAL_STUDIO(
        id = "portal_visual_studio",
        label = "Portal 3.9 SVG & Camera",
        description = "Create advanced AI SVG art, coach camera shots, and edit photos",
        requiresPremium = true
    ),
    DEEP_RESEARCH(
        id = "deep_research",
        label = "Deep Research",
        description = "Structured multi-section analysis reports",
        requiresPremium = true
    ),
    AI_SVG_STUDIO(
        id = "ai_svg_studio",
        label = "AI SVG Studio",
        description = "Multi-layer HD SVG graphics with style presets, code inspector, quick edits & SVG/PNG downloads",
        requiresPremium = true
    ),
    VEO_VIDEO_STUDIO(
        id = "veo_video_studio",
        label = "Veo 3.1 Video Studio",
        description = "Generate short MP4 clips with 16:9 / 9:16 aspect & 720p / 1080p resolution options",
        requiresPremium = true
    ),
    LYRIA_MUSIC_STUDIO(
        id = "lyria_music_studio",
        label = "Lyria Music Studio",
        description = "Stream 48kHz stereo tracks with weighted prompts and tempo tuning via Lyria Realtime",
        requiresPremium = true
    ),
    FILE_STUDIO(
        id = "file_studio",
        label = "All Files & File Studio",
        description = "Multi-file picker, read/create/edit any extension, previews, PDF, ZIP & source bundles",
        requiresPremium = true
    );

    val isUraniumSkill: Boolean
        get() = when (this) {
            CUSTOM_DEVICE_FUNCTIONS,
            DEEP_RESEARCH,
            AI_SVG_STUDIO,
            VEO_VIDEO_STUDIO,
            LYRIA_MUSIC_STUDIO,
            FILE_STUDIO -> true
            else -> false
        }

    fun isAvailableOn(model: EclipseAiModel): Boolean = when (this) {
        VEO_VIDEO_STUDIO -> model == EclipseAiModel.URANIUM
        else -> true
    }

    fun tokenMultiplierFor(model: EclipseAiModel): Int =
        if (isUraniumSkill && this != VEO_VIDEO_STUDIO && model != EclipseAiModel.URANIUM) 2 else 1

    companion object {
        fun fromId(raw: String?): AiSkill? = when (raw?.trim()?.lowercase()) {
            "music_gen" -> WAVE_AUDIO_STUDIO
            "image_logo_gen" -> PORTAL_VISUAL_STUDIO
            "svg", "ai_svg", "vector_svg", "svg_gen" -> AI_SVG_STUDIO
            "veo", "veo_video", "video_gen" -> VEO_VIDEO_STUDIO
            "lyria", "lyria_music", "music_creator" -> LYRIA_MUSIC_STUDIO
            "files", "all_files", "file_explorer", "file_creator" -> FILE_STUDIO
            else -> entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
        }
    }
}

enum class EclipseThinkingLevel(
    val id: String,
    val label: String,
    val shortLabel: String,
    val tokenMultiplier: Int,
    val description: String,
    val timeoutMs: Long
) {
    MIN(
        id = "min",
        label = "Min",
        shortLabel = "Min",
        tokenMultiplier = 1,
        description = "Fastest speed, lighter quality",
        timeoutMs = 20_000L
    ),
    MED(
        id = "med",
        label = "Med (Default)",
        shortLabel = "Med",
        tokenMultiplier = 1,
        description = "Balanced speed & quality",
        timeoutMs = 30_000L
    ),
    HIGH(
        id = "high",
        label = "High",
        shortLabel = "High",
        tokenMultiplier = 2,
        description = "Slower, deeper reasoning",
        timeoutMs = 55_000L
    ),
    MAX(
        id = "max",
        label = "Max",
        shortLabel = "Max",
        tokenMultiplier = 3,
        description = "Very slow, second-best result",
        timeoutMs = 85_000L
    ),
    ULTRA(
        id = "ultra",
        label = "Ultra",
        shortLabel = "Ultra",
        tokenMultiplier = 5,
        description = "Slowest, best result (draft & critique pass)",
        timeoutMs = 120_000L
    );

    fun rankAtLeastHigh(): Boolean =
        this == HIGH || this == MAX || this == ULTRA

    companion object {
        fun fromId(raw: String?): EclipseThinkingLevel =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: MED
    }
}

enum class AiSvgStylePreset(
    val id: String,
    val label: String,
    val guidance: String
) {
    LOGO(
        id = "logo",
        label = "Logo",
        guidance = "Sleek, minimalist modern mobile app icon emblem centered on a rounded backdrop (rx=\"112\"), rich radial glow, crisp geometric mark, balanced negative space, metallic/neon accents."
    ),
    ICON(
        id = "icon",
        label = "Icon",
        guidance = "Crisp UI vector icon with bold rounded strokes (stroke-width 14-22), clean geometric symmetry, cohesive 2-tone gradient fill, high legibility at small sizes."
    ),
    ILLUSTRATION(
        id = "illustration",
        label = "Illustration",
        guidance = "Richly composed multi-layer flat-vector editorial illustration filling viewBox=\"0 0 512 512\" with cohesive gradients, foreground/midground/background depth, crisp silhouettes, and high contrast."
    ),
    BADGE(
        id = "badge",
        label = "Badge",
        guidance = "Circular emblem badge/crest with concentric outer rings, balanced heraldic or geometric centerpiece, crisp accent strokes, and optional clean bottom label."
    ),
    MINIMAL(
        id = "minimal",
        label = "Minimal",
        guidance = "Ultra-clean Swiss minimalist vector mark using 3-7 deliberate geometric primitives, generous breathing room, and a single striking gradient accent."
    ),
    ISOMETRIC(
        id = "isometric",
        label = "Isometric",
        guidance = "Crisp 30-degree isometric 3D vector composition with clearly shaded top/left/right faces, subtle specular highlights, and layered geometric depth."
    );

    companion object {
        fun fromId(raw: String?): AiSvgStylePreset =
            entries.firstOrNull {
                it.id.equals(raw?.trim(), ignoreCase = true) ||
                    it.label.equals(raw?.trim(), ignoreCase = true)
            } ?: ILLUSTRATION
    }
}

enum class VeoAspectRatio(val id: String, val label: String) {
    LANDSCAPE_16_9("16:9", "16:9"),
    PORTRAIT_9_16("9:16", "9:16");

    companion object {
        fun fromId(raw: String?): VeoAspectRatio =
            entries.firstOrNull { it.id == raw?.trim() } ?: LANDSCAPE_16_9
    }
}

enum class VeoResolution(val id: String, val label: String) {
    HD_720P("720p", "720p"),
    FHD_1080P("1080p", "1080p");

    companion object {
        fun fromId(raw: String?): VeoResolution =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: HD_720P
    }
}

enum class VideoEditorApp(
    val id: String,
    val displayName: String,
    val packageName: String
) {
    CAPCUT("capcut", "CapCut", "com.lemon.lvoverseas"),
    INSHOT("inshot", "InShot", "com.camerasideas.instashot");

    companion object {
        fun fromName(raw: String?): VideoEditorApp? =
            entries.firstOrNull {
                it.displayName.equals(raw?.trim(), ignoreCase = true) ||
                    it.id.equals(raw?.trim(), ignoreCase = true)
            }
    }
}

@Serializable
data class VideoTimelineStep(
    val timestampRange: String = "0:00 - 0:03",
    val clipAction: String = "",
    val transition: String = "Cut",
    val overlayText: String = "",
    val audioCue: String = ""
)

@Serializable
data class VideoEditorBlueprint(
    val title: String = "Video Edit Plan",
    val targetEditor: String = "CapCut / InShot",
    val aspectRatio: String = "9:16",
    val targetFps: Int = 60,
    val resolution: String = "1080p",
    val hookScript: String = "",
    val musicMood: String = "",
    val timelineSteps: List<VideoTimelineStep> = emptyList(),
    val exportTips: List<String> = emptyList()
)

data class EcosystemDeviceTemplate(
    val id: String,
    val name: String,
    val room: String,
    val deviceType: DeviceType
)

/**
 * Strictly allowlisted smart-home ecosystems trusted by EclipseHome.
 * No other external smart-home integrations may be linked.
 */
enum class TrustedEcosystem(
    val providerId: String,
    val displayName: String,
    val packageName: String,
    val webFallbackUrl: String,
    val capabilitiesSummary: String
) {
    SMARTTHINGS(
        providerId = "SMARTTHINGS",
        displayName = "SmartThings",
        packageName = "com.samsung.android.oneconnect",
        webFallbackUrl = "https://my.smartthings.com",
        capabilitiesSummary = "Matter hubs, Samsung appliances & routines bridge"
    ),
    GOOGLE_HOME(
        providerId = "GOOGLE_HOME",
        displayName = "Google Home",
        packageName = "com.google.android.apps.chromecast.app",
        webFallbackUrl = "https://home.google.com",
        capabilitiesSummary = "Assistant rooms, Nest climate & Matter fabric"
    ),
    SMARTLIFE(
        providerId = "SMARTLIFE",
        displayName = "SmartLife",
        packageName = "com.tuya.smartlife",
        webFallbackUrl = "https://iot.tuya.com",
        capabilitiesSummary = "Tuya/SmartLife Wi-Fi plugs, bulbs & climate"
    );

    fun importableTemplates(): List<EcosystemDeviceTemplate> = when (this) {
        SMARTTHINGS -> listOf(
            EcosystemDeviceTemplate("st_tv", "SmartThings Frame TV", "Living Room", DeviceType.TV),
            EcosystemDeviceTemplate("st_ac", "Samsung WindFree AC", "Bedroom", DeviceType.AIR_CONDITIONER),
            EcosystemDeviceTemplate("st_hub", "SmartThings Station Hub", "Hallway", DeviceType.SENSOR_HUB),
            EcosystemDeviceTemplate("st_lock", "SmartThings Front Lock", "Entrance", DeviceType.LOCK)
        )
        GOOGLE_HOME -> listOf(
            EcosystemDeviceTemplate("gh_nest_therm", "Nest Learning Thermostat", "Living Room", DeviceType.THERMOSTAT),
            EcosystemDeviceTemplate("gh_speaker", "Nest Audio Speaker", "Kitchen", DeviceType.SPEAKER),
            EcosystemDeviceTemplate("gh_cam", "Nest Cam Floodlight", "Garden", DeviceType.CAMERA),
            EcosystemDeviceTemplate("gh_light", "Matter Ceiling Light", "Bedroom", DeviceType.LIGHT)
        )
        SMARTLIFE -> listOf(
            EcosystemDeviceTemplate("sl_bulb", "SmartLife RGB Bulb", "Living Room", DeviceType.LIGHT),
            EcosystemDeviceTemplate("sl_plug", "SmartLife Energy Plug", "Office", DeviceType.PLUG),
            EcosystemDeviceTemplate("sl_purifier", "SmartLife Air Purifier", "Bedroom", DeviceType.FAN_PURIFIER),
            EcosystemDeviceTemplate("sl_sensor", "SmartLife Multi-Sensor", "Hallway", DeviceType.SENSOR_HUB)
        )
    }

    companion object {
        fun fromRaw(raw: String?): TrustedEcosystem? =
            entries.firstOrNull {
                it.providerId.equals(raw?.trim(), ignoreCase = true) ||
                    it.displayName.equals(raw?.trim(), ignoreCase = true) ||
                    raw.equals("SmratLife", ignoreCase = true)
            }
    }
}

@Serializable
data class CustomDeviceFunction(
    val id: String,
    val name: String,
    val description: String,
    val targetPowerOn: Boolean = true,
    val targetNumericValue: Long? = null,
    val modeOrInput: String = "",
    val createdWithUranium: Boolean = true
)

@Serializable
data class EncryptedWalletPayload(
    val userId: String = "",
    val normalizedEmail: String = "",
    val coins: Int = 0,
    val streakDays: Int = 0,
    val lastStreakEpochDay: Long = -1L,
    val todayEpochDay: Long = -1L,
    val todayActiveSeconds: Long = 0L,
    val activeSecondsTowardCoin: Long = 0L,
    val todayOpenCount: Int = 0,
    val todayStreakRewarded: Boolean = false,
    val yearlyStreakRewardClaimed: Boolean = false,
    val yearlyStreakPremiumUntilMs: Long = 0L,
    val googleSignInBonusClaimed: Boolean = false,
    val premiumLiteUnlocked: Boolean = false,
    val premiumUnlocked: Boolean = false,
    val lifetimeOwner: Boolean = false,
    val subscriptionTierId: String = "",
    val freeTokensRemaining: Int = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
    val heliumTokensUsed: Long = 0L,
    val hydrogenTokensUsed: Long = 0L,
    val radiumTokensUsed: Long = 0L,
    val uraniumTokensUsed: Long = 0L,
    val light35TokensUsed: Long = 0L,
    val wave37TokensUsed: Long = 0L,
    val portal39TokensUsed: Long = 0L,
    val omnimater47TokensUsed: Long = 0L,
    val hps45TokensUsed: Long = 0L,
    val energy49TokensUsed: Long = 0L,
    val lastTokenRefillEpochMs: Long = 0L,
    val tokenLimitReachedAtMs: Long = 0L,
    val modelLimitReachedAtMs: Map<String, Long> = emptyMap(),
    val lastKnownServerEpochMs: Long = 0L,
    val trialStartedAtMs: Long = 0L,
    val trialExpiresAtMs: Long = 0L,
    val trialPromptDismissed: Boolean = false,
    val trialExpiredPopupShown: Boolean = false,
    val giftedLiteUntilMs: Long = 0L,
    val giftedPremiumUntilMs: Long = 0L,
    val giftedLitePermanent: Boolean = false,
    val giftedPremiumPermanent: Boolean = false,
    val giftedFreeGiftingUntilMs: Long = 0L,
    val giftedFreeGiftingCredits: Int = 0,
    val giftedFreeGiftingPermanent: Boolean = false,
    val giftedTierId: String = "",
    val giftedTierUntilMs: Long = 0L,
    val giftedTierPermanent: Boolean = false,
    val lastClaimedGiftId: String = ""
) {
    fun effectiveNowMs(): Long {
        val sys = System.currentTimeMillis()
        return if (sys < lastKnownServerEpochMs - 60_000L) lastKnownServerEpochMs else sys
    }

    val isTrialActive: Boolean
        get() = trialExpiresAtMs > 0L && effectiveNowMs() < trialExpiresAtMs

    val isTrialExpired: Boolean
        get() = trialExpiresAtMs > 0L && effectiveNowMs() >= trialExpiresAtMs

    val hasActiveGiftedPremium: Boolean
        get() = giftedPremiumPermanent || (giftedPremiumUntilMs > 0L && effectiveNowMs() < giftedPremiumUntilMs)

    val hasActiveYearlyStreakPremium: Boolean
        get() = yearlyStreakPremiumUntilMs > 0L && effectiveNowMs() < yearlyStreakPremiumUntilMs

    val hasActiveGiftedLite: Boolean
        get() = giftedLitePermanent || (giftedLiteUntilMs > 0L && effectiveNowMs() < giftedLiteUntilMs)

    val hasActiveFreeGiftingPass: Boolean
        get() = giftedFreeGiftingPermanent || giftedFreeGiftingCredits > 0 || (giftedFreeGiftingUntilMs > 0L && effectiveNowMs() < giftedFreeGiftingUntilMs)

    val isFullPremium: Boolean
        get() = premiumUnlocked || lifetimeOwner || isTrialActive || hasActiveGiftedPremium || hasActiveYearlyStreakPremium ||
            normalizedEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true)

    val hasPremiumLiteAccess: Boolean
        get() = isFullPremium || premiumLiteUnlocked || hasActiveGiftedLite ||
            streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS

    val hasPremiumAccess: Boolean
        get() = isFullPremium

    val tier: EclipseTier
        get() = when {
            isFullPremium -> EclipseTier.PREMIUM_FULL
            hasPremiumLiteAccess -> EclipseTier.PREMIUM_LITE
            else -> EclipseTier.FREE
        }

    val activeGiftedSubscriptionTier: EclipseSubscriptionTier
        get() {
            val explicit = EclipseSubscriptionTier.fromIdOrNull(giftedTierId) ?: return EclipseSubscriptionTier.FREE
            return if (giftedTierPermanent || (giftedTierUntilMs > 0L && effectiveNowMs() < giftedTierUntilMs)) {
                explicit
            } else {
                EclipseSubscriptionTier.FREE
            }
        }

    val ownedSubscriptionTier: EclipseSubscriptionTier
        get() = EclipseSubscriptionTier.fromLegacy(
            rawSubscriptionId = subscriptionTierId,
            isFullPremium = premiumUnlocked || lifetimeOwner || giftedPremiumPermanent ||
                normalizedEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true),
            hasLiteAccess = premiumLiteUnlocked || giftedLitePermanent
        )

    val subscriptionTier: EclipseSubscriptionTier
        get() {
            val base = EclipseSubscriptionTier.fromLegacy(
                rawSubscriptionId = subscriptionTierId,
                isFullPremium = isFullPremium,
                hasLiteAccess = hasPremiumLiteAccess
            )
            return EclipseSubscriptionTier.highestOf(base, activeGiftedSubscriptionTier)
        }
}

data class WalletUiState(
    val coins: Int = 0,
    val streakDays: Int = 0,
    val todayActiveSeconds: Long = 0L,
    val activeSecondsTowardCoin: Long = 0L,
    val todayOpenCount: Int = 0,
    val todayStreakCompleted: Boolean = false,
    val yearlyStreakRewardClaimed: Boolean = false,
    val yearlyStreakPremiumUntilMs: Long = 0L,
    val googleSignInBonusClaimed: Boolean = false,
    val isPremiumLite: Boolean = false,
    val isPremium: Boolean = false,
    val isLifetimeOwner: Boolean = false,
    val subscriptionTierId: String = "",
    val freeTokensRemaining: Int = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
    val heliumTokensUsed: Long = 0L,
    val hydrogenTokensUsed: Long = 0L,
    val radiumTokensUsed: Long = 0L,
    val uraniumTokensUsed: Long = 0L,
    val light35TokensUsed: Long = 0L,
    val wave37TokensUsed: Long = 0L,
    val portal39TokensUsed: Long = 0L,
    val omnimater47TokensUsed: Long = 0L,
    val hps45TokensUsed: Long = 0L,
    val energy49TokensUsed: Long = 0L,
    val nextTokenRefillEpochMs: Long = 0L,
    val tokenLimitReachedAtMs: Long = 0L,
    val modelLimitReachedAtMs: Map<String, Long> = emptyMap(),
    val tokenResetCooldownMs: Long = EclipsePlanLimits.FREE_TOKEN_RESET_COOLDOWN_MS,
    val integrityVerified: Boolean = true,
    val trialStartedAtMs: Long = 0L,
    val trialExpiresAtMs: Long = 0L,
    val trialPromptDismissed: Boolean = false,
    val trialExpiredPopupShown: Boolean = false,
    val isTrialActive: Boolean = false,
    val isTrialExpired: Boolean = false,
    val trialDaysRemaining: Int = 0,
    val giftedLiteUntilMs: Long = 0L,
    val giftedPremiumUntilMs: Long = 0L,
    val giftedLitePermanent: Boolean = false,
    val giftedPremiumPermanent: Boolean = false,
    val giftedFreeGiftingUntilMs: Long = 0L,
    val giftedFreeGiftingCredits: Int = 0,
    val giftedFreeGiftingPermanent: Boolean = false,
    val giftedTierId: String = "",
    val giftedTierUntilMs: Long = 0L,
    val giftedTierPermanent: Boolean = false,
    val hasActiveFreeGiftingPass: Boolean = false
) {
    val isFullPremium: Boolean
        get() = isPremium || isLifetimeOwner

    val hasPremiumLiteOrFull: Boolean
        get() = isFullPremium || isPremiumLite || streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS

    val subscriptionTier: EclipseSubscriptionTier
        get() {
            val base = EclipseSubscriptionTier.fromLegacy(
                rawSubscriptionId = subscriptionTierId,
                isFullPremium = isFullPremium,
                hasLiteAccess = hasPremiumLiteOrFull
            )
            val gifted = EclipseSubscriptionTier.fromIdOrNull(giftedTierId)
            val giftedActive = gifted != null && (giftedTierPermanent || (giftedTierUntilMs > 0L && System.currentTimeMillis() < giftedTierUntilMs))
            return if (giftedActive && gifted != null) EclipseSubscriptionTier.highestOf(base, gifted) else base
        }

    val giftingDiscountPercent: Int
        get() = when {
            isLifetimeOwner || hasActiveFreeGiftingPass -> 100
            else -> subscriptionTier.giftingDiscountPercent
        }

    val canStartSevenDayTrial: Boolean
        get() = !isFullPremium && trialStartedAtMs <= 0L

    val shouldShowInitialTrialPrompt: Boolean
        get() = canStartSevenDayTrial && !trialPromptDismissed

    val shouldShowTrialExpiredPopup: Boolean
        get() = isTrialExpired && !trialExpiredPopupShown && !isLifetimeOwner

    val tier: EclipseTier
        get() = when {
            isFullPremium -> EclipseTier.PREMIUM_FULL
            hasPremiumLiteOrFull -> EclipseTier.PREMIUM_LITE
            else -> EclipseTier.FREE
        }

    val sharedPoolCap: Int
        get() = when (tier) {
            EclipseTier.FREE -> EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    val tokenResetWindowHours: Int
        get() = ((subscriptionTier.resetCooldownMs + 3_599_999L) / 3_600_000L).toInt()

    fun formatResetCountdown(nowMs: Long = System.currentTimeMillis()): String {
        if (isFullPremium || nextTokenRefillEpochMs <= 0L) return ""
        return EclipsePlanLimits.formatDurationShort(nextTokenRefillEpochMs - nowMs)
    }

    fun limitReachedAtForModel(model: EclipseAiModel): Long =
        modelLimitReachedAtMs[model.id] ?: 0L

    fun resetEpochMsForModel(model: EclipseAiModel): Long {
        if (isFullPremium) return 0L
        val rem = effectiveRemainingFor(model) ?: return 0L
        if (rem > 0L) return 0L
        val reachedAt = limitReachedAtForModel(model)
        if (reachedAt <= 0L) return 0L
        return reachedAt + tokenResetCooldownMs
    }

    fun formatResetCountdownFor(model: EclipseAiModel, nowMs: Long = System.currentTimeMillis()): String {
        val resetAt = resetEpochMsForModel(model)
        if (resetAt <= 0L) return ""
        return EclipsePlanLimits.formatDurationShort(resetAt - nowMs)
    }

    val maxDevices: Int
        get() = subscriptionTier.maxDevices

    val maxSensors: Int
        get() = subscriptionTier.maxSensors

    val maxAdmins: Int
        get() = subscriptionTier.maxAdmins

    val maxRoutines: Int
        get() = subscriptionTier.routineLimit

    val maxRules: Int
        get() = subscriptionTier.maxRules

    val maxSavedHistory: Int
        get() = subscriptionTier.maxSavedHistory

    fun usedForModel(model: EclipseAiModel): Long = when (model) {
        EclipseAiModel.HELIUM -> heliumTokensUsed
        EclipseAiModel.HYDROGEN -> hydrogenTokensUsed
        EclipseAiModel.RADIUM -> radiumTokensUsed
        EclipseAiModel.URANIUM -> uraniumTokensUsed
        EclipseAiModel.LIGHT_3_5 -> light35TokensUsed
        EclipseAiModel.WAVE_3_7 -> wave37TokensUsed
        EclipseAiModel.PORTAL_3_9 -> portal39TokensUsed
        EclipseAiModel.OMNIMATER_4_7 -> omnimater47TokensUsed
        EclipseAiModel.HPS_4_5 -> hps45TokensUsed
        EclipseAiModel.ENERGY_4_9 -> energy49TokensUsed
        else -> 0L
    }

    fun capForModel(model: EclipseAiModel): Long? =
        EclipsePlanLimits.modelCapFor(model, subscriptionTier)

    fun canAccessModel(model: EclipseAiModel): Boolean =
        EclipsePlanLimits.canAccessModel(model, subscriptionTier)

    fun remainingModelCurrency(model: EclipseAiModel): Long? {
        if (isFullPremium) return null
        val cap = capForModel(model) ?: return null
        if (cap <= 0L) return 0L
        return (cap - usedForModel(model)).coerceAtLeast(0L)
    }

    fun effectiveRemainingFor(model: EclipseAiModel): Long? {
        if (isFullPremium) return null
        if (model == EclipseAiModel.CARBON) return null
        if (!canAccessModel(model)) return 0L
        return remainingModelCurrency(model)
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferencesDoc(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val themeMode: String = ThemeModeSetting.DARK.name,
    val customThemePreset: String = CustomThemePreset.OBSIDIAN_SOLAR.name,
    val customPrimaryHex: Long = 0xFFF7C670,
    val customAccentHex: Long = 0xFFC27918,
    val customSurfaceHex: Long = 0xFF0D131F,
    val customDarkSurface: Boolean = true,
    val animationStyle: String = AnimationStyleSetting.LIQUID_SMOOTH.name,
    val ambientMotionEnabled: Boolean = true,
    val launcherLogoPreset: String = LauncherLogoPreset.DEFAULT_ECLIPSE.id,
    val customBadgeBase64: String = "",
    val selectedAiModel: String = EclipseAiModel.CARBON.id,
    val disabledSkills: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudSyncUiState(
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val statusLabel: String = "Ready to sync with Google Cloud",
    val lastError: String? = null
)

@Keep
@IgnoreExtraProperties
data class AiThreadDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val modelId: String = EclipseAiModel.CARBON.id,
    val previewText: String = "",
    val messagesJson: String = "[]",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "SYSTEM",
    val title: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LinkedEcosystemDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val provider: String = TrustedEcosystem.SMARTTHINGS.providerId,
    val linked: Boolean = false,
    val accountLabel: String = "",
    val syncedDeviceCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AttachedAiFile(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val previewLabel: String,
    val imageBytes: ByteArray? = null,
    val extractedText: String? = null,
    val audioBytes: ByteArray? = null,
    val genericBytesBase64Summary: String? = null,
    val cachedFilePath: String? = null,
    val fileArtifact: UraniumFileArtifact? = null
)

@Keep
@IgnoreExtraProperties
data class TierGiftDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderEmail: String = "",
    val senderDisplayName: String = "",
    val hideSenderName: Boolean = false,
    val recipientEmail: String = "",
    val tier: String = EclipseTier.PREMIUM_LITE.name,
    val duration: String = GiftDuration.ONE_YEAR.name,
    val durationUnit: String = "",
    val durationAmount: Int = 0,
    val durationDays: Int = 0,
    val durationLabel: String = "",
    val costCoins: Int = 0,
    val claimed: Boolean = false,
    val claimedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Serializable
enum class AiWorkMode(
    val id: String,
    val label: String,
    val description: String
) {
    DEFAULT(
        id = "default",
        label = "Default",
        description = "Answer and act directly"
    ),
    PLAN(
        id = "plan",
        label = "Plan",
        description = "Ask questions, then present a plan first"
    );

    companion object {
        fun fromId(raw: String?): AiWorkMode =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

@Serializable
data class AiPlanQuestionItem(
    val question: String,
    val options: List<String> = emptyList()
)

@Serializable
data class AiPlanQuestionsPayload(
    val intro: String = "",
    val questions: List<AiPlanQuestionItem> = emptyList()
)

@Serializable
data class AiPlanStepItem(
    val title: String,
    val detail: String = ""
)

@Serializable
data class AiPlanBlueprintPayload(
    val title: String = "Action Plan",
    val summary: String = "",
    val steps: List<AiPlanStepItem> = emptyList(),
    val risksOrNotes: List<String> = emptyList()
) {
    fun toMarkdown(): String = buildString {
        append("# ").append(title).append("\n\n")
        if (summary.isNotBlank()) {
            append(summary).append("\n\n")
        }
        steps.forEachIndexed { idx, step ->
            append(idx + 1).append(". **").append(step.title).append("**")
            if (step.detail.isNotBlank()) append(" — ").append(step.detail)
            append("\n")
        }
        if (risksOrNotes.isNotEmpty()) {
            append("\nNotes:\n")
            risksOrNotes.forEach { append("- ").append(it).append("\n") }
        }
    }.trim()
}

data class ParsedAiPlanResult(
    val cleanText: String,
    val questions: AiPlanQuestionsPayload? = null,
    val blueprint: AiPlanBlueprintPayload? = null
)

object AiPlanParser {
    private val json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val QUESTIONS_REGEX = Regex(
        pattern = """```eclipse_questions\s*(\{[\s\S]*?\})\s*```""",
        option = RegexOption.IGNORE_CASE
    )
    private val PLAN_REGEX = Regex(
        pattern = """```eclipse_plan\s*(\{[\s\S]*?\})\s*```""",
        option = RegexOption.IGNORE_CASE
    )

    fun extract(rawText: String): ParsedAiPlanResult {
        val qMatch = QUESTIONS_REGEX.find(rawText)
        if (qMatch != null) {
            val payload = runCatching {
                json.decodeFromString(AiPlanQuestionsPayload.serializer(), qMatch.groupValues[1])
            }.getOrNull()
            if (payload != null && payload.questions.isNotEmpty()) {
                val cleaned = rawText.replace(qMatch.value, "").trim()
                return ParsedAiPlanResult(
                    cleanText = cleaned.ifBlank { payload.intro },
                    questions = payload
                )
            }
        }
        val pMatch = PLAN_REGEX.find(rawText)
        if (pMatch != null) {
            val payload = runCatching {
                json.decodeFromString(AiPlanBlueprintPayload.serializer(), pMatch.groupValues[1])
            }.getOrNull()
            if (payload != null && payload.steps.isNotEmpty()) {
                val cleaned = rawText.replace(pMatch.value, "").trim()
                return ParsedAiPlanResult(
                    cleanText = cleaned,
                    blueprint = payload
                )
            }
        }
        return ParsedAiPlanResult(cleanText = rawText)
    }
}

@Keep
@IgnoreExtraProperties
data class BugReportDoc(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reporterEmail: String = "",
    val reporterName: String = "",
    val issueText: String = "",
    val appVersion: String = "",
    val deviceInfo: String = "",
    val status: String = "OPEN",
    val ownerReply: String = "",
    val ownerSeen: Boolean = false,
    val userSeenReply: Boolean = false,
    @ServerTimestamp val ownerRespondedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
