package com.example.data.model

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

enum class GiftType(val id: String, val label: String, val shortLabel: String) {
    PREMIUM_LITE("PREMIUM_LITE", "Premium-Lite", "Lite"),
    PREMIUM_FULL("PREMIUM_FULL", "Premium", "Premium"),
    FREE_GIFTING("FREE_GIFTING", "Free Gifting", "Free Gift");

    fun toEclipseTierOrNull(): EclipseTier? = when (this) {
        PREMIUM_LITE -> EclipseTier.PREMIUM_LITE
        PREMIUM_FULL -> EclipseTier.PREMIUM_FULL
        FREE_GIFTING -> null
    }

    companion object {
        fun fromRaw(raw: String?): GiftType? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }

        fun fromTier(tier: EclipseTier): GiftType = when (tier) {
            EclipseTier.PREMIUM_FULL -> PREMIUM_FULL
            else -> PREMIUM_LITE
        }
    }
}

enum class GiftDurationUnit(val id: String, val singular: String, val plural: String) {
    DAYS("DAYS", "day", "days"),
    WEEKS("WEEKS", "week", "weeks"),
    MONTHS("MONTHS", "month", "months"),
    YEARS("YEARS", "year", "years"),
    PERMANENT("PERMANENT", "Permanent", "Permanent");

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
    const val LITE_SHARED_TOKEN_CAP = 25_000
    const val LITE_URANIUM_TOKEN_CAP = 100_000L
    const val LITE_LIGHT_3_5_TOKEN_CAP = 1_000_000L
    const val LITE_WAVE_3_7_TOKEN_CAP = 1_000_000L
    const val LITE_PORTAL_3_9_TOKEN_CAP = 1_000_000L

    const val TOKEN_REFILL_INTERVAL_MS = 3_600_000L
    const val PREMIUM_LITE_COIN_COST = 250
    const val PREMIUM_LITE_STREAK_DAYS = 183
    const val PREMIUM_COIN_COST = 500
    const val PREMIUM_UPGRADE_FROM_LITE_COST = 250
    const val STREAK_MIN_ACTIVE_SECONDS = 30L
    const val STREAK_MIN_APP_OPENS = 15
    const val GOOGLE_SIGNIN_BONUS_COINS = 5
    const val DAILY_STREAK_COINS = 1
    const val WEEKLY_STREAK_BONUS_COINS = 7
    const val PREMIUM_TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L
    const val GIFT_DURATION_ONE_YEAR_MS = 365L * 24L * 60L * 60L * 1000L
    const val GIFT_LITE_ONE_YEAR_COST = 300
    const val GIFT_PRO_ONE_YEAR_COST = 600
    const val GIFT_LITE_PERMANENT_COST = 400
    const val GIFT_PRO_PERMANENT_COST = 750
    const val GIFT_FREE_GIFTING_ONE_YEAR_COST = 150
    const val GIFT_FREE_GIFTING_PERMANENT_COST = 350

    const val GIFT_LITE_DAY_RATE = 2
    const val GIFT_LITE_WEEK_RATE = 12
    const val GIFT_LITE_MONTH_RATE = 30
    const val GIFT_PRO_DAY_RATE = 4
    const val GIFT_PRO_WEEK_RATE = 24
    const val GIFT_PRO_MONTH_RATE = 60
    const val GIFT_FREE_GIFTING_DAY_RATE = 1
    const val GIFT_FREE_GIFTING_WEEK_RATE = 6
    const val GIFT_FREE_GIFTING_MONTH_RATE = 15

    const val GIFT_LITE_DISCOUNT_PERCENT = 25
    const val GIFT_PREMIUM_DISCOUNT_PERCENT = 75

    fun isOwnerEmail(email: String): Boolean =
        email.trim().equals(OWNER_LIFETIME_EMAIL, ignoreCase = true)

    fun giftingDiscountPercent(
        senderEmail: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false
    ): Int = when {
        isOwnerEmail(senderEmail) || hasFreeGiftingPass -> 100
        senderTier == EclipseTier.PREMIUM_FULL -> GIFT_PREMIUM_DISCOUNT_PERCENT
        senderTier == EclipseTier.PREMIUM_LITE -> GIFT_LITE_DISCOUNT_PERCENT
        else -> 0
    }

    fun applyGiftingDiscount(baseCost: Int, discountPercent: Int): Int {
        if (baseCost <= 0 || discountPercent >= 100) return 0
        if (discountPercent <= 0) return baseCost
        val payPercent = (100 - discountPercent).coerceIn(1, 100)
        return maxOf(1, ((baseCost * payPercent) + 50) / 100)
    }

    fun baseGiftCostCoins(giftType: GiftType, duration: GiftDuration): Int = when (giftType) {
        GiftType.PREMIUM_LITE -> if (duration == GiftDuration.PERMANENT) GIFT_LITE_PERMANENT_COST else GIFT_LITE_ONE_YEAR_COST
        GiftType.PREMIUM_FULL -> if (duration == GiftDuration.PERMANENT) GIFT_PRO_PERMANENT_COST else GIFT_PRO_ONE_YEAR_COST
        GiftType.FREE_GIFTING -> if (duration == GiftDuration.PERMANENT) GIFT_FREE_GIFTING_PERMANENT_COST else GIFT_FREE_GIFTING_ONE_YEAR_COST
    }

    fun giftCostCoins(
        giftType: GiftType,
        duration: GiftDuration,
        senderEmail: String,
        senderTier: EclipseTier = EclipseTier.FREE,
        hasFreeGiftingPass: Boolean = false
    ): Int {
        val base = baseGiftCostCoins(giftType, duration)
        val discount = giftingDiscountPercent(senderEmail, senderTier, hasFreeGiftingPass)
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
        hasFreeGiftingPass: Boolean = false
    ): GiftDurationQuote {
        val isOwner = isOwnerEmail(senderEmail)
        val clampedAmount = when (unit) {
            GiftDurationUnit.DAYS -> rawAmount.coerceIn(1, 365)
            GiftDurationUnit.WEEKS -> rawAmount.coerceIn(1, 52)
            GiftDurationUnit.MONTHS -> rawAmount.coerceIn(1, 12)
            GiftDurationUnit.YEARS -> rawAmount.coerceIn(1, 10)
            GiftDurationUnit.PERMANENT -> 1
        }
        val totalDays = when (unit) {
            GiftDurationUnit.DAYS -> clampedAmount
            GiftDurationUnit.WEEKS -> clampedAmount * 7
            GiftDurationUnit.MONTHS -> clampedAmount * 30
            GiftDurationUnit.YEARS -> clampedAmount * 365
            GiftDurationUnit.PERMANENT -> 0
        }
        val displayLabel = when (unit) {
            GiftDurationUnit.PERMANENT -> "Permanent"
            else -> "$clampedAmount ${if (clampedAmount == 1) unit.singular else unit.plural}"
        }
        val oneYearCap = when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_ONE_YEAR_COST
            GiftType.PREMIUM_FULL -> GIFT_PRO_ONE_YEAR_COST
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_ONE_YEAR_COST
        }
        val permanentCost = when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_PERMANENT_COST
            GiftType.PREMIUM_FULL -> GIFT_PRO_PERMANENT_COST
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_PERMANENT_COST
        }
        val dayRate = when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_DAY_RATE
            GiftType.PREMIUM_FULL -> GIFT_PRO_DAY_RATE
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_DAY_RATE
        }
        val weekRate = when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_WEEK_RATE
            GiftType.PREMIUM_FULL -> GIFT_PRO_WEEK_RATE
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_WEEK_RATE
        }
        val monthRate = when (giftType) {
            GiftType.PREMIUM_LITE -> GIFT_LITE_MONTH_RATE
            GiftType.PREMIUM_FULL -> GIFT_PRO_MONTH_RATE
            GiftType.FREE_GIFTING -> GIFT_FREE_GIFTING_MONTH_RATE
        }
        val baseCost = when (unit) {
            GiftDurationUnit.PERMANENT -> permanentCost
            GiftDurationUnit.YEARS -> clampedAmount * oneYearCap
            GiftDurationUnit.MONTHS -> minOf(oneYearCap, clampedAmount * monthRate)
            GiftDurationUnit.WEEKS -> minOf(oneYearCap, clampedAmount * weekRate)
            GiftDurationUnit.DAYS -> minOf(oneYearCap, clampedAmount * dayRate)
        }
        val discountPercent = giftingDiscountPercent(senderEmail, senderTier, hasFreeGiftingPass)
        val finalCost = applyGiftingDiscount(baseCost, discountPercent)
        val baseFormula = when (unit) {
            GiftDurationUnit.PERMANENT -> "Permanent base price (${permanentCost}c)"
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
        val formulaSummary = when {
            isOwner -> "Owner Pass free override ($displayLabel)"
            hasFreeGiftingPass -> "Free Gifting Pass active · 100% off ($displayLabel)"
            discountPercent == GIFT_PREMIUM_DISCOUNT_PERCENT -> "$baseFormula · Premium 75% off"
            discountPercent == GIFT_LITE_DISCOUNT_PERCENT -> "$baseFormula · Premium-Lite 25% off"
            else -> baseFormula
        }
        return GiftDurationQuote(
            unit = unit,
            amount = clampedAmount,
            totalDays = totalDays,
            displayLabel = displayLabel,
            coinCost = finalCost,
            formulaSummary = formulaSummary,
            modelLabel = modelLabel,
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
        hasFreeGiftingPass: Boolean = false
    ): GiftDurationQuote? {
        val text = rawText.trim().lowercase()
        if (text.isBlank()) return null
        if (text.contains("perm") || text.contains("forever") || text.contains("lifetime") || text.contains("infinite") || text.contains("unlimited")) {
            return calculateCustomGiftQuote(giftType, GiftDurationUnit.PERMANENT, 1, senderEmail, modelLabel, senderTier, hasFreeGiftingPass)
        }
        val numMatch = Regex("""(\d+)""").find(text)
        val number = numMatch?.groupValues?.get(1)?.toIntOrNull()
        val unit = when {
            Regex("""\b(year|years|yr|yrs|an|ans|année|années)\b""").containsMatchIn(text) -> GiftDurationUnit.YEARS
            Regex("""\b(month|months|mo|mos|mois)\b""").containsMatchIn(text) -> GiftDurationUnit.MONTHS
            Regex("""\b(week|weeks|wk|wks|semaine|semaines)\b""").containsMatchIn(text) -> GiftDurationUnit.WEEKS
            Regex("""\b(day|days|d|jour|jours)\b""").containsMatchIn(text) -> GiftDurationUnit.DAYS
            number != null -> GiftDurationUnit.DAYS
            else -> return null
        }
        val amount = (number ?: 1).coerceAtLeast(1)
        return calculateCustomGiftQuote(giftType, unit, amount, senderEmail, modelLabel, senderTier, hasFreeGiftingPass)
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
        logoRes = com.example.R.drawable.img_ai_logo_carbon
    ),
    HELIUM(
        id = "helium",
        displayName = "Eclipse AI 2 Helium",
        shortTitle = "Helium",
        subtitle = "Everyday tasks & smart device control",
        statedCapacityBadge = "100,000,000,000 tokens",
        maxCurrencyTokens = 100_000_000_000L,
        backendModelName = "gemini-3.5-flash-lite",
        usesSharedFreePool = true,
        requiresAccessibility = false,
        minimumTier = EclipseTier.FREE,
        logoRes = com.example.R.drawable.img_ai_logo_helium
    ),
    HYDROGEN(
        id = "hydrogen",
        displayName = "Eclipse AI 3 Hydrogen",
        shortTitle = "Hydrogen",
        subtitle = "Balanced power for complex tasks",
        statedCapacityBadge = "1,000,000,000 tokens",
        maxCurrencyTokens = 1_000_000_000L,
        backendModelName = "gemini-3.8-flash",
        usesSharedFreePool = true,
        requiresAccessibility = false,
        minimumTier = EclipseTier.FREE,
        logoRes = com.example.R.drawable.img_ai_logo_hydrogen
    ),
    LIGHT_3_5(
        id = "light_3_5",
        displayName = "Eclipse AI 3.5 Light",
        shortTitle = "3.5 Light",
        subtitle = "Video Maker Assistant for CapCut, InShot & Reels (Gemini 4 Hydrogen)",
        statedCapacityBadge = "1,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE,
        logoRes = com.example.R.drawable.img_ai_logo_light,
        displayEngineBadge = "Gemini 4 Hydrogen"
    ),
    WAVE_3_7(
        id = "wave_3_7",
        displayName = "Eclipse AI 3.7 Wave",
        shortTitle = "3.7 Wave",
        subtitle = "Edit & create audio, music tracks and voice mixes (Gemini 4 Helium)",
        statedCapacityBadge = "1,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE,
        logoRes = com.example.R.drawable.img_ai_logo_wave,
        displayEngineBadge = "Gemini 4 Helium"
    ),
    PORTAL_3_9(
        id = "portal_3_9",
        displayName = "Eclipse AI 3.9 Portal",
        shortTitle = "3.9 Portal",
        subtitle = "Create AI SVG art, camera coaching & photo editing (Gemini 4 Helium)",
        statedCapacityBadge = "1,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = EclipsePlanLimits.LITE_PORTAL_3_9_TOKEN_CAP,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE,
        logoRes = com.example.R.drawable.img_ai_logo_portal,
        displayEngineBadge = "Gemini 4 Helium"
    ),
    RADIUM(
        id = "radium",
        displayName = "Eclipse AI 4 Radium",
        shortTitle = "Radium",
        subtitle = "Complex tasks, Voice Access & Free phone assistant",
        statedCapacityBadge = "1,000,000 tokens",
        maxCurrencyTokens = 1_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = true,
        requiresAccessibility = true,
        minimumTier = EclipseTier.FREE,
        logoRes = com.example.R.drawable.img_ai_logo_radium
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
        logoRes = com.example.R.drawable.img_ai_logo_uranium
    );

    val requiresPremium: Boolean
        get() = minimumTier != EclipseTier.FREE

    val isCreativeLiteModel: Boolean
        get() = this == LIGHT_3_5 || this == WAVE_3_7 || this == PORTAL_3_9

    companion object {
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
    MIDNIGHT_GEMINI("Midnight Gemini", 0xFF3B72FF, 0xFF38BDF8, 0xFF0A0F1F, true, true),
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
        aliasClassName = "com.example.AliasDefaultEclipse",
        mipmapRes = com.example.R.mipmap.ic_launcher,
        isDefaultManifestEnabled = true
    ),
    MIDNIGHT_STAR(
        id = "midnight_star",
        label = "Gemini Midnight",
        aliasClassName = "com.example.AliasMidnightStar",
        mipmapRes = com.example.R.mipmap.ic_launcher_midnight
    ),
    AURORA_GLASS(
        id = "aurora_glass",
        label = "Aurora Glass",
        aliasClassName = "com.example.AliasAuroraGlass",
        mipmapRes = com.example.R.mipmap.ic_launcher_aurora
    ),
    EMERALD_PULSE(
        id = "emerald_pulse",
        label = "Emerald Home",
        aliasClassName = "com.example.AliasEmeraldPulse",
        mipmapRes = com.example.R.mipmap.ic_launcher_emerald
    ),
    URANIUM_PRISM(
        id = "uranium_prism",
        label = "Uranium Prism",
        aliasClassName = "com.example.AliasUraniumPrism",
        mipmapRes = com.example.R.mipmap.ic_launcher_uranium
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
        description = "Create & edit audio clips, mixes, and playable WAV tracks (Gemini 4 Helium)",
        requiresPremium = true
    ),
    PORTAL_VISUAL_STUDIO(
        id = "portal_visual_studio",
        label = "Portal 3.9 SVG & Camera",
        description = "Create advanced AI SVG art, coach camera shots, and edit photos (Gemini 4 Helium)",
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
    val todayOpenCount: Int = 0,
    val todayStreakRewarded: Boolean = false,
    val googleSignInBonusClaimed: Boolean = false,
    val premiumLiteUnlocked: Boolean = false,
    val premiumUnlocked: Boolean = false,
    val lifetimeOwner: Boolean = false,
    val freeTokensRemaining: Int = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
    val heliumTokensUsed: Long = 0L,
    val hydrogenTokensUsed: Long = 0L,
    val radiumTokensUsed: Long = 0L,
    val uraniumTokensUsed: Long = 0L,
    val light35TokensUsed: Long = 0L,
    val wave37TokensUsed: Long = 0L,
    val portal39TokensUsed: Long = 0L,
    val lastTokenRefillEpochMs: Long = 0L,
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
    val giftedFreeGiftingPermanent: Boolean = false,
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

    val hasActiveGiftedLite: Boolean
        get() = giftedLitePermanent || (giftedLiteUntilMs > 0L && effectiveNowMs() < giftedLiteUntilMs)

    val hasActiveFreeGiftingPass: Boolean
        get() = giftedFreeGiftingPermanent || (giftedFreeGiftingUntilMs > 0L && effectiveNowMs() < giftedFreeGiftingUntilMs)

    val isFullPremium: Boolean
        get() = premiumUnlocked || lifetimeOwner || isTrialActive || hasActiveGiftedPremium ||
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
}

data class WalletUiState(
    val coins: Int = 0,
    val streakDays: Int = 0,
    val todayActiveSeconds: Long = 0L,
    val todayOpenCount: Int = 0,
    val todayStreakCompleted: Boolean = false,
    val googleSignInBonusClaimed: Boolean = false,
    val isPremiumLite: Boolean = false,
    val isPremium: Boolean = false,
    val isLifetimeOwner: Boolean = false,
    val freeTokensRemaining: Int = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
    val heliumTokensUsed: Long = 0L,
    val hydrogenTokensUsed: Long = 0L,
    val radiumTokensUsed: Long = 0L,
    val uraniumTokensUsed: Long = 0L,
    val light35TokensUsed: Long = 0L,
    val wave37TokensUsed: Long = 0L,
    val portal39TokensUsed: Long = 0L,
    val nextTokenRefillEpochMs: Long = 0L,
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
    val giftedFreeGiftingPermanent: Boolean = false,
    val hasActiveFreeGiftingPass: Boolean = false
) {
    val isFullPremium: Boolean
        get() = isPremium || isLifetimeOwner

    val hasPremiumLiteOrFull: Boolean
        get() = isFullPremium || isPremiumLite || streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS

    val giftingDiscountPercent: Int
        get() = when {
            isLifetimeOwner || hasActiveFreeGiftingPass -> 100
            isFullPremium -> EclipsePlanLimits.GIFT_PREMIUM_DISCOUNT_PERCENT
            hasPremiumLiteOrFull -> EclipsePlanLimits.GIFT_LITE_DISCOUNT_PERCENT
            else -> 0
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

    val maxDevices: Int
        get() = when (tier) {
            EclipseTier.FREE -> EclipsePlanLimits.FREE_MAX_DEVICES
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_MAX_DEVICES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    val maxSensors: Int
        get() = when (tier) {
            EclipseTier.FREE -> EclipsePlanLimits.FREE_MAX_SENSORS
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_MAX_SENSORS
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    val maxAdmins: Int
        get() = when (tier) {
            EclipseTier.FREE -> EclipsePlanLimits.FREE_MAX_ADMINS
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_MAX_ADMINS
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    val maxRoutines: Int
        get() = when (tier) {
            EclipseTier.FREE -> EclipsePlanLimits.FREE_MAX_ROUTINES
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_MAX_ROUTINES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    val maxRules: Int
        get() = when (tier) {
            EclipseTier.FREE -> EclipsePlanLimits.FREE_MAX_RULES
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_MAX_RULES
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    val maxSavedHistory: Int
        get() = when (tier) {
            EclipseTier.FREE -> 0
            EclipseTier.PREMIUM_LITE -> EclipsePlanLimits.LITE_MAX_SAVED_HISTORY
            EclipseTier.PREMIUM_FULL -> Int.MAX_VALUE
        }

    fun usedForModel(model: EclipseAiModel): Long = when (model) {
        EclipseAiModel.HELIUM -> heliumTokensUsed
        EclipseAiModel.HYDROGEN -> hydrogenTokensUsed
        EclipseAiModel.RADIUM -> radiumTokensUsed
        EclipseAiModel.URANIUM -> uraniumTokensUsed
        EclipseAiModel.LIGHT_3_5 -> light35TokensUsed
        EclipseAiModel.WAVE_3_7 -> wave37TokensUsed
        EclipseAiModel.PORTAL_3_9 -> portal39TokensUsed
        else -> 0L
    }

    fun capForModel(model: EclipseAiModel): Long? = when (tier) {
        EclipseTier.PREMIUM_FULL -> null
        EclipseTier.PREMIUM_LITE -> when (model) {
            EclipseAiModel.CARBON -> null
            EclipseAiModel.URANIUM -> 0L
            EclipseAiModel.LIGHT_3_5 -> EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP
            EclipseAiModel.WAVE_3_7 -> EclipsePlanLimits.LITE_WAVE_3_7_TOKEN_CAP
            EclipseAiModel.PORTAL_3_9 -> EclipsePlanLimits.LITE_PORTAL_3_9_TOKEN_CAP
            EclipseAiModel.HELIUM, EclipseAiModel.HYDROGEN, EclipseAiModel.RADIUM -> model.maxCurrencyTokens
        }
        EclipseTier.FREE -> if (model == EclipseAiModel.URANIUM) 0L else model.maxCurrencyTokens
    }

    fun canAccessModel(model: EclipseAiModel): Boolean = when (model.minimumTier) {
        EclipseTier.FREE -> true
        EclipseTier.PREMIUM_LITE -> hasPremiumLiteOrFull
        EclipseTier.PREMIUM_FULL -> isFullPremium
    }

    fun remainingModelCurrency(model: EclipseAiModel): Long? {
        if (isFullPremium) return null
        val cap = capForModel(model) ?: return null
        return (cap - usedForModel(model)).coerceAtLeast(0L)
    }

    fun effectiveRemainingFor(model: EclipseAiModel): Long? {
        if (isFullPremium) return null
        if (model == EclipseAiModel.CARBON) return null
        if (model == EclipseAiModel.URANIUM) return 0L
        if (model.isCreativeLiteModel) {
            return if (hasPremiumLiteOrFull) remainingModelCurrency(model) else 0L
        }
        if (!model.usesSharedFreePool) return null
        val modelRem = remainingModelCurrency(model) ?: freeTokensRemaining.toLong()
        return minOf(freeTokensRemaining.toLong(), modelRem).coerceAtLeast(0L)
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

