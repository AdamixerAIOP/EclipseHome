package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

object EclipsePlanLimits {
    const val OWNER_LIFETIME_EMAIL = "bououkdaadam962@gmail.com"
    const val FREE_MAX_DEVICES = 15
    const val FREE_MAX_SENSORS = 15
    const val FREE_MAX_ADMINS = 5
    const val FREE_SHARED_TOKEN_CAP = 1000
    const val TOKEN_REFILL_INTERVAL_MS = 3_600_000L
    const val PREMIUM_COIN_COST = 500
    const val STREAK_MIN_ACTIVE_SECONDS = 30L
    const val STREAK_MIN_APP_OPENS = 15
    const val GOOGLE_SIGNIN_BONUS_COINS = 5
    const val DAILY_STREAK_COINS = 1
    const val WEEKLY_STREAK_BONUS_COINS = 7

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
    val requiresPremium: Boolean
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
        requiresPremium = false
    ),
    HELIUM(
        id = "helium",
        displayName = "Eclipse AI 2 Helium",
        shortTitle = "Helium",
        subtitle = "Normal use & simple everyday tasks",
        statedCapacityBadge = "100,000,000,000 tokens",
        maxCurrencyTokens = 100_000_000_000L,
        backendModelName = "gemini-3.5-flash-lite",
        usesSharedFreePool = true,
        requiresAccessibility = false,
        requiresPremium = false
    ),
    HYDROGEN(
        id = "hydrogen",
        displayName = "Eclipse AI 3 Hydrogen",
        shortTitle = "Hydrogen",
        subtitle = "Balanced power for semi-complex tasks",
        statedCapacityBadge = "1,000,000,000 tokens",
        maxCurrencyTokens = 1_000_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = true,
        requiresAccessibility = false,
        requiresPremium = false
    ),
    RADIUM(
        id = "radium",
        displayName = "Eclipse AI 4 Radium",
        shortTitle = "Radium",
        subtitle = "Device & smart home control (Accessibility)",
        statedCapacityBadge = "1,000,000 tokens",
        maxCurrencyTokens = 1_000_000L,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = true,
        requiresAccessibility = true,
        requiresPremium = false
    ),
    URANIUM(
        id = "uranium",
        displayName = "Eclipse AI 5 Uranium",
        shortTitle = "Uranium",
        subtitle = "Code, Image, Video, Music, Deep Research & Live",
        statedCapacityBadge = "EclipseHome Premium",
        maxCurrencyTokens = null,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        requiresPremium = true
    );

    companion object {
        fun fromId(raw: String?): EclipseAiModel =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: CARBON
    }
}

enum class ThemeModeSetting {
    LIGHT,
    DARK,
    CUSTOM;

    companion object {
        fun fromRaw(raw: String?): ThemeModeSetting =
            entries.firstOrNull { it.name == raw } ?: LIGHT
    }
}

enum class CustomThemePreset(
    val label: String,
    val primaryHex: Long,
    val accentHex: Long,
    val surfaceHex: Long,
    val isDark: Boolean
) {
    MIDNIGHT_GEMINI("Midnight Gemini", 0xFF3B72FF, 0xFF38BDF8, 0xFF0A0F1F, true),
    AURORA_VIOLET("Aurora Glass", 0xFF7C3AED, 0xFF06B6D4, 0xFF0F1024, true),
    EMERALD_SANCTUARY("Emerald Sanctuary", 0xFF059669, 0xFF14B8A6, 0xFFF2FBF7, false),
    SOLAR_AMBER("Solar Sunset", 0xFFD97706, 0xFFEA580C, 0xFFFFF8F1, false),
    ROSE_OBSIDIAN("Rose Obsidian", 0xFFE11D48, 0xFFA855F7, 0xFF170B16, true),
    CUSTOM_BUILDER("Custom Palette", 0xFF2962FF, 0xFF7C3AED, 0xFF0B1120, true);

    companion object {
        fun fromRaw(raw: String?): CustomThemePreset =
            entries.firstOrNull { it.name == raw } ?: MIDNIGHT_GEMINI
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
    val aliasClassName: String
) {
    DEFAULT_ECLIPSE("default", "Eclipse Classic", "com.example.MainActivity"),
    MIDNIGHT_STAR("midnight_star", "Gemini Midnight", "com.example.AliasMidnightStar"),
    AURORA_GLASS("aurora_glass", "Aurora Glass", "com.example.AliasAuroraGlass"),
    EMERALD_PULSE("emerald_pulse", "Emerald Home", "com.example.AliasEmeraldPulse"),
    URANIUM_PRISM("uranium_prism", "Uranium Prism", "com.example.AliasUraniumPrism");

    companion object {
        fun fromId(raw: String?): LauncherLogoPreset =
            entries.firstOrNull { it.id == raw } ?: DEFAULT_ECLIPSE
    }
}

/**
 * Strictly allowlisted smart-home ecosystems trusted by EclipseHome Premium.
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
    val premiumUnlocked: Boolean = false,
    val lifetimeOwner: Boolean = false,
    val freeTokensRemaining: Int = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
    val heliumTokensUsed: Long = 0L,
    val hydrogenTokensUsed: Long = 0L,
    val radiumTokensUsed: Long = 0L,
    val lastTokenRefillEpochMs: Long = 0L,
    val lastKnownServerEpochMs: Long = 0L
) {
    val hasPremiumAccess: Boolean
        get() = premiumUnlocked || lifetimeOwner || normalizedEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true)
}

data class WalletUiState(
    val coins: Int = 0,
    val streakDays: Int = 0,
    val todayActiveSeconds: Long = 0L,
    val todayOpenCount: Int = 0,
    val todayStreakCompleted: Boolean = false,
    val googleSignInBonusClaimed: Boolean = false,
    val isPremium: Boolean = false,
    val isLifetimeOwner: Boolean = false,
    val freeTokensRemaining: Int = EclipsePlanLimits.FREE_SHARED_TOKEN_CAP,
    val heliumTokensUsed: Long = 0L,
    val hydrogenTokensUsed: Long = 0L,
    val radiumTokensUsed: Long = 0L,
    val nextTokenRefillEpochMs: Long = 0L,
    val integrityVerified: Boolean = true
) {
    fun usedForModel(model: EclipseAiModel): Long = when (model) {
        EclipseAiModel.HELIUM -> heliumTokensUsed
        EclipseAiModel.HYDROGEN -> hydrogenTokensUsed
        EclipseAiModel.RADIUM -> radiumTokensUsed
        else -> 0L
    }

    fun remainingModelCurrency(model: EclipseAiModel): Long? {
        if (isPremium) return null
        val cap = model.maxCurrencyTokens ?: return null
        return (cap - usedForModel(model)).coerceAtLeast(0L)
    }

    fun effectiveRemainingFor(model: EclipseAiModel): Long? {
        if (isPremium || !model.usesSharedFreePool) return null
        val modelRem = remainingModelCurrency(model) ?: freeTokensRemaining.toLong()
        return minOf(freeTokensRemaining.toLong(), modelRem).coerceAtLeast(0L)
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferencesDoc(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val themeMode: String = ThemeModeSetting.LIGHT.name,
    val customThemePreset: String = CustomThemePreset.MIDNIGHT_GEMINI.name,
    val customPrimaryHex: Long = 0xFF3B72FF,
    val customAccentHex: Long = 0xFF38BDF8,
    val customSurfaceHex: Long = 0xFF0A0F1F,
    val customDarkSurface: Boolean = true,
    val animationStyle: String = AnimationStyleSetting.LIQUID_SMOOTH.name,
    val ambientMotionEnabled: Boolean = true,
    val launcherLogoPreset: String = LauncherLogoPreset.DEFAULT_ECLIPSE.id,
    val customBadgeBase64: String = "",
    val selectedAiModel: String = EclipseAiModel.CARBON.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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
    val genericBytesBase64Summary: String? = null
)
