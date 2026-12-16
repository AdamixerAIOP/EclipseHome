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
    val minimumTier: EclipseTier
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
        minimumTier = EclipseTier.FREE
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
        minimumTier = EclipseTier.FREE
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
        minimumTier = EclipseTier.FREE
    ),
    LIGHT_3_5(
        id = "light_3_5",
        displayName = "Eclipse AI 3.5 Light",
        shortTitle = "3.5 Light",
        subtitle = "Video Maker Assistant for CapCut, InShot & Reels (Gemini 4 Argon)",
        statedCapacityBadge = "1,000,000 Lite • Unlimited Pro",
        maxCurrencyTokens = EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP,
        backendModelName = "gemini-4-argon",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_LITE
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
        minimumTier = EclipseTier.FREE
    ),
    URANIUM(
        id = "uranium",
        displayName = "Eclipse AI 5 Uranium",
        shortTitle = "Uranium",
        subtitle = "All AI powers + Image/Audio Studio, Custom Device Functions & Pro phone assistant",
        statedCapacityBadge = "Unlimited (Full Premium)",
        maxCurrencyTokens = null,
        backendModelName = "gemini-4-hydrogen",
        usesSharedFreePool = false,
        requiresAccessibility = false,
        minimumTier = EclipseTier.PREMIUM_FULL
    );

    val requiresPremium: Boolean
        get() = minimumTier != EclipseTier.FREE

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
    IMAGE_LOGO_GEN(
        id = "image_logo_gen",
        label = "Image & Logo Studio",
        description = "Generate images and custom EclipseHome emblems",
        requiresPremium = true
    ),
    MUSIC_GEN(
        id = "music_gen",
        label = "Music WAV Synth",
        description = "Compose and synthesize playable WAV tracks",
        requiresPremium = true
    ),
    DEEP_RESEARCH(
        id = "deep_research",
        label = "Deep Research",
        description = "Structured multi-section analysis reports",
        requiresPremium = true
    );

    companion object {
        fun fromId(raw: String?): AiSkill? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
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
    val lastTokenRefillEpochMs: Long = 0L,
    val lastKnownServerEpochMs: Long = 0L
) {
    val isFullPremium: Boolean
        get() = premiumUnlocked || lifetimeOwner ||
            normalizedEmail.trim().equals(EclipsePlanLimits.OWNER_LIFETIME_EMAIL, ignoreCase = true)

    val hasPremiumLiteAccess: Boolean
        get() = isFullPremium || premiumLiteUnlocked || streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS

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
    val nextTokenRefillEpochMs: Long = 0L,
    val integrityVerified: Boolean = true
) {
    val isFullPremium: Boolean
        get() = isPremium || isLifetimeOwner

    val hasPremiumLiteOrFull: Boolean
        get() = isFullPremium || isPremiumLite || streakDays >= EclipsePlanLimits.PREMIUM_LITE_STREAK_DAYS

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
        else -> 0L
    }

    fun capForModel(model: EclipseAiModel): Long? = when (tier) {
        EclipseTier.PREMIUM_FULL -> null
        EclipseTier.PREMIUM_LITE -> when (model) {
            EclipseAiModel.CARBON -> null
            EclipseAiModel.URANIUM -> 0L
            EclipseAiModel.LIGHT_3_5 -> EclipsePlanLimits.LITE_LIGHT_3_5_TOKEN_CAP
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
        if (model == EclipseAiModel.LIGHT_3_5) {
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
    val genericBytesBase64Summary: String? = null
)
