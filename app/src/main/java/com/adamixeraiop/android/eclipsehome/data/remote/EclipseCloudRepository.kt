package com.adamixeraiop.android.eclipsehome.data.remote

import android.content.Context
import android.content.SharedPreferences
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.adamixeraiop.android.eclipsehome.R
import com.adamixeraiop.android.eclipsehome.core.EncryptedWalletStore
import com.adamixeraiop.android.eclipsehome.core.OperationType
import com.adamixeraiop.android.eclipsehome.core.handleFirestoreError
import com.adamixeraiop.android.eclipsehome.data.local.CachedActivityLogEntity
import com.adamixeraiop.android.eclipsehome.data.local.CachedAiThreadEntity
import com.adamixeraiop.android.eclipsehome.data.local.EclipseCacheDatabase
import com.adamixeraiop.android.eclipsehome.data.local.OfflineCacheDao
import com.adamixeraiop.android.eclipsehome.data.model.ActivityLogDoc
import com.adamixeraiop.android.eclipsehome.data.model.AiThreadDoc
import com.adamixeraiop.android.eclipsehome.data.model.BugReportDoc
import com.adamixeraiop.android.eclipsehome.data.model.CustomThemePreset
import com.adamixeraiop.android.eclipsehome.data.model.EclipseAiModel
import com.adamixeraiop.android.eclipsehome.data.model.EclipsePlanLimits
import com.adamixeraiop.android.eclipsehome.data.model.EclipseSubscriptionTier
import com.adamixeraiop.android.eclipsehome.data.model.EclipseTier
import com.adamixeraiop.android.eclipsehome.data.model.GiftDuration
import com.adamixeraiop.android.eclipsehome.data.model.GiftDurationQuote
import com.adamixeraiop.android.eclipsehome.data.model.GiftType
import com.adamixeraiop.android.eclipsehome.data.model.LinkedEcosystemDoc
import com.adamixeraiop.android.eclipsehome.data.model.ReceivedGiftNotification
import com.adamixeraiop.android.eclipsehome.data.model.ThemeModeSetting
import com.adamixeraiop.android.eclipsehome.data.model.TierGiftDoc
import com.adamixeraiop.android.eclipsehome.data.model.TrustedEcosystem
import com.adamixeraiop.android.eclipsehome.data.model.UserPreferencesDoc
import com.adamixeraiop.android.eclipsehome.data.model.WalletUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@Serializable
private data class LocalPreferencesPayload(
    val themeMode: String = ThemeModeSetting.DARK.name,
    val customThemePreset: String = CustomThemePreset.OBSIDIAN_SOLAR.name,
    val customPrimaryHex: Long = 0xFFF7C670,
    val customAccentHex: Long = 0xFFC27918,
    val customSurfaceHex: Long = 0xFF0D131F,
    val customDarkSurface: Boolean = true,
    val animationStyle: String = "LIQUID_SMOOTH",
    val ambientMotionEnabled: Boolean = true,
    val launcherLogoPreset: String = "default",
    val customBadgeBase64: String = "",
    val selectedAiModel: String = "carbon",
    val disabledSkills: List<String> = emptyList()
) {
    fun toDoc(userId: String): UserPreferencesDoc = UserPreferencesDoc(
        userId = userId,
        themeMode = themeMode,
        customThemePreset = customThemePreset,
        customPrimaryHex = customPrimaryHex,
        customAccentHex = customAccentHex,
        customSurfaceHex = customSurfaceHex,
        customDarkSurface = customDarkSurface,
        animationStyle = animationStyle,
        ambientMotionEnabled = ambientMotionEnabled,
        launcherLogoPreset = launcherLogoPreset,
        customBadgeBase64 = customBadgeBase64,
        selectedAiModel = selectedAiModel,
        disabledSkills = disabledSkills
    )

    companion object {
        fun fromDoc(doc: UserPreferencesDoc): LocalPreferencesPayload = LocalPreferencesPayload(
            themeMode = doc.themeMode,
            customThemePreset = doc.customThemePreset,
            customPrimaryHex = doc.customPrimaryHex,
            customAccentHex = doc.customAccentHex,
            customSurfaceHex = doc.customSurfaceHex,
            customDarkSurface = doc.customDarkSurface,
            animationStyle = doc.animationStyle,
            ambientMotionEnabled = doc.ambientMotionEnabled,
            launcherLogoPreset = doc.launcherLogoPreset,
            customBadgeBase64 = doc.customBadgeBase64,
            selectedAiModel = doc.selectedAiModel,
            disabledSkills = doc.disabledSkills
        )
    }
}

internal fun reconcileRemotePreferencesDoc(
    userId: String,
    remote: UserPreferencesDoc,
    currentLocal: UserPreferencesDoc,
    localModelDirty: Boolean
): UserPreferencesDoc {
    val normalizedRemote = remote.copy(userId = userId)
    return if (localModelDirty) {
        normalizedRemote.copy(selectedAiModel = currentLocal.selectedAiModel)
    } else {
        normalizedRemote
    }
}

class EclipseCloudRepository(
    private val db: FirebaseFirestore,
    private val cacheDao: OfflineCacheDao,
    val walletStore: EncryptedWalletStore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localPrefs: SharedPreferences? = null
) {
    constructor(context: Context, walletStore: EncryptedWalletStore) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        EclipseCacheDatabase.getInstance(context.applicationContext).cacheDao(),
        walletStore,
        Firebase.auth,
        context.applicationContext.getSharedPreferences(LOCAL_PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val localPrefFlows = ConcurrentHashMap<String, MutableStateFlow<UserPreferencesDoc>>()
    private val preferenceWriteMutexes = ConcurrentHashMap<String, Mutex>()
    private val walletWriteMutexes = ConcurrentHashMap<String, Mutex>()

    private fun isGuest(userId: String): Boolean = userId == SmartHomeRepository.GUEST_USER_ID

    fun currentSignedInEmailOrEmpty(): String = runCatching {
        val user = auth.currentUser ?: return@runCatching ""
        user.email?.trim()?.takeIf { it.isNotBlank() }
            ?: user.providerData.firstNotNullOfOrNull { info ->
                info.email?.trim()?.takeIf { it.isNotBlank() }
            }.orEmpty()
    }.getOrDefault("")

    suspend fun checkLatestVersion(): com.adamixeraiop.android.eclipsehome.core.AppVersionInfo =
        com.adamixeraiop.android.eclipsehome.core.AppVersionChecker.checkLatestVersion(
            db = db
        )

    suspend fun publishVersion(
        request: com.adamixeraiop.android.eclipsehome.core.AppVersionPublishRequest
    ): Result<com.adamixeraiop.android.eclipsehome.core.AppVersionInfo> =
        com.adamixeraiop.android.eclipsehome.core.AppVersionChecker.publishVersion(
            db = db,
            request = request,
            updatedByEmail = currentSignedInEmailOrEmpty()
        )

    fun loadLocalPreferences(userId: String): UserPreferencesDoc {
        val raw = localPrefs?.getString(localPrefKey(userId), null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching {
                json.decodeFromString<LocalPreferencesPayload>(raw).toDoc(userId)
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return UserPreferencesDoc(userId = userId)
    }

    fun isLocalModelDirty(userId: String): Boolean =
        localPrefs?.getBoolean(localModelDirtyKey(userId), false) ?: false

    fun markLocalModelDirty(userId: String, dirty: Boolean) {
        localPrefs?.edit()?.putBoolean(localModelDirtyKey(userId), dirty)?.apply()
    }

    fun persistLocalPreferencesOnly(userId: String, doc: UserPreferencesDoc) {
        persistLocalPreferences(userId, doc)
    }

    fun reconcileRemotePreferences(
        userId: String,
        remote: UserPreferencesDoc,
        currentLocal: UserPreferencesDoc
    ): UserPreferencesDoc = reconcileRemotePreferencesDoc(
        userId = userId,
        remote = remote,
        currentLocal = currentLocal,
        localModelDirty = isLocalModelDirty(userId)
    )

    private fun persistLocalPreferences(userId: String, doc: UserPreferencesDoc) {
        val normalized = doc.copy(userId = userId)
        localPrefFlows.getOrPut(userId) { MutableStateFlow(normalized) }.value = normalized
        localPrefs?.edit()?.putString(
            localPrefKey(userId),
            json.encodeToString(LocalPreferencesPayload.fromDoc(normalized))
        )?.apply()
    }

    private fun localPrefKey(userId: String): String = "prefs_${userId.ifBlank { SmartHomeRepository.GUEST_USER_ID }}"

    private fun localModelDirtyKey(userId: String): String =
        "model_dirty_${userId.ifBlank { SmartHomeRepository.GUEST_USER_ID }}"

    internal companion object {
        const val LOCAL_PREFS_NAME = "eclipse_local_prefs_v1"
        val VALID_CLOUD_MODEL_IDS = setOf(
            "carbon",
            "helium",
            "hydrogen",
            "light_3_5",
            "wave_3_7",
            "portal_3_9",
            "radium",
            "hps_4_5",
            "omnimater_4_7",
            "energy_4_9",
            "uranium",
            "light_5_5"
        )
    }

    private fun requireSignedInUid(expectedUid: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required for cloud sync.")
        check(current == expectedUid) { "Signed-in account mismatch." }
        return current
    }

    suspend fun syncWalletWithCloud(
        userId: String,
        email: String,
        emailVerified: Boolean
    ): Result<WalletUiState> {
        val effectiveEmail = email.trim().ifBlank { currentSignedInEmailOrEmpty() }
        walletStore.loadForUser(userId, effectiveEmail, emailVerified)
        if (isGuest(userId)) {
            return Result.success(walletStore.walletState.value)
        }
        val path = "users/$userId/private/wallet"
        return try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId)
                .collection("private").document("wallet")
            val snap = docRef.get().await()
            if (snap.exists()) {
                val coins = (snap.get("coins") as? Number)?.toInt() ?: 0
                val streak = (snap.get("streakDays") as? Number)?.toInt() ?: 0
                val lastDay = (snap.get("lastStreakEpochDay") as? Number)?.toLong() ?: -1L
                val bonusClaimed = snap.getBoolean("googleSignInBonusClaimed") ?: false
                val premLiteUnlocked = snap.getBoolean("premiumLiteUnlocked") ?: false
                val premUnlocked = snap.getBoolean("premiumUnlocked") ?: false
                val ownerLife = snap.getBoolean("lifetimeOwner") ?: false
                val freeTokens = (snap.get("freeTokensRemaining") as? Number)?.toInt()
                    ?: EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
                val refillMs = (snap.get("lastTokenRefillEpochMs") as? Number)?.toLong() ?: 0L
                val limitReachedMs = (snap.get("tokenLimitReachedAtMs") as? Number)?.toLong() ?: 0L
                val modelUsedMap = mapOf(
                    EclipseAiModel.HELIUM.id to ((snap.get("heliumTokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.HYDROGEN.id to ((snap.get("hydrogenTokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.RADIUM.id to ((snap.get("radiumTokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.LIGHT_3_5.id to ((snap.get("light35TokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.WAVE_3_7.id to ((snap.get("wave37TokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.PORTAL_3_9.id to ((snap.get("portal39TokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.HPS_4_5.id to ((snap.get("hps45TokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    EclipseAiModel.ENERGY_4_9.id to ((snap.get("energy49TokensUsed") as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                )
                @Suppress("UNCHECKED_CAST")
                val rawTimers = snap.get("modelLimitReachedAtMs") as? Map<String, Any?>
                val modelTimersMap = rawTimers?.mapNotNull { (k, v) ->
                    val ts = (v as? Number)?.toLong() ?: 0L
                    if (k.isNotBlank() && ts > 0L) k to ts else null
                }?.toMap().orEmpty()
                val trialStartedMs = (snap.get("trialStartedAtMs") as? Number)?.toLong() ?: 0L
                val trialExpiresMs = (snap.get("trialExpiresAtMs") as? Number)?.toLong() ?: 0L
                val trialDismissed = snap.getBoolean("trialPromptDismissed") ?: false
                val trialExpiredShown = snap.getBoolean("trialExpiredPopupShown") ?: false
                val giftedLiteUntil = (snap.get("giftedLiteUntilMs") as? Number)?.toLong() ?: 0L
                val giftedPremUntil = (snap.get("giftedPremiumUntilMs") as? Number)?.toLong() ?: 0L
                val giftedLitePerm = snap.getBoolean("giftedLitePermanent") ?: false
                val giftedPremPerm = snap.getBoolean("giftedPremiumPermanent") ?: false
                val giftedFreeGiftingUntil = (snap.get("giftedFreeGiftingUntilMs") as? Number)?.toLong() ?: 0L
                val giftedFreeGiftingCredits = (snap.get("giftedFreeGiftingCredits") as? Number)?.toInt() ?: 0
                val giftedFreeGiftingPerm = snap.getBoolean("giftedFreeGiftingPermanent") ?: false
                val cloudLastGiftId = snap.getString("lastClaimedGiftId").orEmpty()
                val yearlyClaimed = snap.getBoolean("yearlyStreakRewardClaimed") ?: false
                val yearlyPremiumUntil = (snap.get("yearlyStreakPremiumUntilMs") as? Number)?.toLong() ?: 0L
                val cloudSubTierId = snap.getString("subscriptionTierId").orEmpty()
                val cloudGiftedTierId = snap.getString("giftedTierId").orEmpty()
                val cloudGiftedTierUntil = (snap.get("giftedTierUntilMs") as? Number)?.toLong() ?: 0L
                val cloudGiftedTierPerm = snap.getBoolean("giftedTierPermanent") ?: false
                val serverMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: System.currentTimeMillis()

                walletStore.mergeWithCloudWallet(
                    cloudCoins = coins,
                    cloudStreakDays = streak,
                    cloudLastStreakEpochDay = lastDay,
                    cloudGoogleBonusClaimed = bonusClaimed,
                    cloudPremiumLiteUnlocked = premLiteUnlocked,
                    cloudPremiumUnlocked = premUnlocked,
                    cloudLifetimeOwner = ownerLife,
                    cloudFreeTokensRemaining = freeTokens,
                    cloudLastRefillEpochMs = refillMs,
                    cloudServerTimestampMs = serverMs,
                    cloudTrialStartedAtMs = trialStartedMs,
                    cloudTrialExpiresAtMs = trialExpiresMs,
                    cloudTrialPromptDismissed = trialDismissed,
                    cloudTrialExpiredPopupShown = trialExpiredShown,
                    cloudGiftedLiteUntilMs = giftedLiteUntil,
                    cloudGiftedPremiumUntilMs = giftedPremUntil,
                    cloudGiftedLitePermanent = giftedLitePerm,
                    cloudGiftedPremiumPermanent = giftedPremPerm,
                    cloudGiftedFreeGiftingUntilMs = giftedFreeGiftingUntil,
                    cloudGiftedFreeGiftingCredits = giftedFreeGiftingCredits,
                    cloudGiftedFreeGiftingPermanent = giftedFreeGiftingPerm,
                    cloudLastClaimedGiftId = cloudLastGiftId,
                    cloudYearlyStreakRewardClaimed = yearlyClaimed,
                    cloudYearlyStreakPremiumUntilMs = yearlyPremiumUntil,
                    cloudTokenLimitReachedAtMs = limitReachedMs,
                    cloudModelTokensUsed = modelUsedMap,
                    cloudModelLimitReachedAtMs = modelTimersMap,
                    cloudSubscriptionTierId = cloudSubTierId,
                    cloudGiftedTierId = cloudGiftedTierId,
                    cloudGiftedTierUntilMs = cloudGiftedTierUntil,
                    cloudGiftedTierPermanent = cloudGiftedTierPerm
                )
            }
            val (_, claimedNow) = walletStore.claimGoogleSignInBonusIfEligible()
            val payloadBeforePush = walletStore.currentPayload()
            val hasLocalGiftState = payloadBeforePush.giftedPremiumPermanent ||
                payloadBeforePush.giftedLitePermanent ||
                payloadBeforePush.giftedFreeGiftingPermanent ||
                payloadBeforePush.giftedFreeGiftingCredits > 0 ||
                payloadBeforePush.giftedPremiumUntilMs > 0L ||
                payloadBeforePush.giftedLiteUntilMs > 0L ||
                payloadBeforePush.giftedFreeGiftingUntilMs > 0L ||
                payloadBeforePush.giftedTierPermanent ||
                payloadBeforePush.giftedTierUntilMs > 0L
            if (hasLocalGiftState && payloadBeforePush.lastClaimedGiftId.isBlank() && effectiveEmail.isNotBlank()) {
                val recoveredGiftId = runCatching {
                    db.collection("tierGifts")
                        .whereEqualTo("recipientEmail", effectiveEmail.lowercase())
                        .whereEqualTo("claimed", true)
                        .get()
                        .await()
                        .documents
                        .firstOrNull { it.getString("claimedByUid") == userId }
                        ?.id
                        .orEmpty()
                }.getOrDefault("")
                if (recoveredGiftId.isNotBlank()) {
                    walletStore.setLastClaimedGiftId(recoveredGiftId)
                }
            }
            val pushRes = pushWalletToCloud(userId, createIfMissing = !snap.exists(), isPurchase = false)
            if (pushRes.isFailure) {
                return Result.failure(pushRes.exceptionOrNull() ?: IllegalStateException("Failed to push wallet to cloud"))
            }
            if (claimedNow) {
                recordActivity(
                    userId = userId,
                    isPremium = walletStore.walletState.value.hasPremiumLiteOrFull,
                    category = "REWARDS",
                    title = "Google Sign-In Bonus",
                    details = "Earned +${EclipsePlanLimits.GOOGLE_SIGNIN_BONUS_COINS} encrypted coins"
                )
            }
            Result.success(walletStore.walletState.value)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun pushWalletToCloud(
        userId: String,
        createIfMissing: Boolean = false,
        isPurchase: Boolean = false,
        lastClaimedGiftId: String? = null
    ): Result<Unit> {
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/private/wallet"
        val mutex = walletWriteMutexes.getOrPut(userId) { Mutex() }
        return mutex.withLock {
            try {
                requireSignedInUid(userId)
                val payload = walletStore.currentPayload()
                val poolCap = if (payload.hasPremiumLiteAccess) {
                    EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
                } else {
                    EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
                }
                val docRef = db.collection("users").document(userId)
                    .collection("private").document("wallet")
                val exists = docRef.get().await().exists()
                val commonMap = mutableMapOf<String, Any>(
                    "userId" to userId,
                    "coins" to payload.coins.coerceIn(0, 1_000_000),
                    "streakDays" to payload.streakDays.coerceIn(0, 36_500),
                    "lastStreakEpochDay" to payload.lastStreakEpochDay,
                    "googleSignInBonusClaimed" to payload.googleSignInBonusClaimed,
                    "premiumLiteUnlocked" to payload.premiumLiteUnlocked,
                    "premiumUnlocked" to payload.premiumUnlocked,
                    "lifetimeOwner" to payload.lifetimeOwner,
                    "subscriptionTierId" to payload.ownedSubscriptionTier.id,
                    "trialStartedAtMs" to payload.trialStartedAtMs.coerceAtLeast(0L),
                    "trialExpiresAtMs" to payload.trialExpiresAtMs.coerceAtLeast(0L),
                    "trialPromptDismissed" to payload.trialPromptDismissed,
                    "trialExpiredPopupShown" to payload.trialExpiredPopupShown,
                    "giftedLiteUntilMs" to payload.giftedLiteUntilMs.coerceAtLeast(0L),
                    "giftedPremiumUntilMs" to payload.giftedPremiumUntilMs.coerceAtLeast(0L),
                    "giftedLitePermanent" to payload.giftedLitePermanent,
                    "giftedPremiumPermanent" to payload.giftedPremiumPermanent,
                    "giftedFreeGiftingUntilMs" to payload.giftedFreeGiftingUntilMs.coerceAtLeast(0L),
                    "giftedFreeGiftingCredits" to payload.giftedFreeGiftingCredits.coerceIn(0, 1_000),
                    "giftedFreeGiftingPermanent" to payload.giftedFreeGiftingPermanent,
                    "giftedTierId" to payload.giftedTierId,
                    "giftedTierUntilMs" to payload.giftedTierUntilMs.coerceAtLeast(0L),
                    "giftedTierPermanent" to payload.giftedTierPermanent,
                    "yearlyStreakRewardClaimed" to payload.yearlyStreakRewardClaimed,
                    "yearlyStreakPremiumUntilMs" to payload.yearlyStreakPremiumUntilMs.coerceAtLeast(0L),
                    "freeTokensRemaining" to payload.freeTokensRemaining.coerceIn(0, poolCap),
                    "heliumTokensUsed" to payload.heliumTokensUsed.coerceAtLeast(0L),
                    "hydrogenTokensUsed" to payload.hydrogenTokensUsed.coerceAtLeast(0L),
                    "radiumTokensUsed" to payload.radiumTokensUsed.coerceAtLeast(0L),
                    "light35TokensUsed" to payload.light35TokensUsed.coerceAtLeast(0L),
                    "wave37TokensUsed" to payload.wave37TokensUsed.coerceAtLeast(0L),
                    "portal39TokensUsed" to payload.portal39TokensUsed.coerceAtLeast(0L),
                    "hps45TokensUsed" to payload.hps45TokensUsed.coerceAtLeast(0L),
                    "energy49TokensUsed" to payload.energy49TokensUsed.coerceAtLeast(0L),
                    "uraniumTokensUsed" to payload.uraniumTokensUsed.coerceAtLeast(0L),
                    "lastTokenRefillEpochMs" to payload.lastTokenRefillEpochMs,
                    "tokenLimitReachedAtMs" to payload.tokenLimitReachedAtMs.coerceAtLeast(0L),
                    "modelLimitReachedAtMs" to payload.modelLimitReachedAtMs.filterValues { it > 0L },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val effectiveLastGiftId = lastClaimedGiftId?.trim()?.takeIf { it.isNotBlank() }
                    ?: payload.lastClaimedGiftId.trim().takeIf { it.isNotBlank() }
                if (!effectiveLastGiftId.isNullOrBlank()) {
                    commonMap["lastClaimedGiftId"] = effectiveLastGiftId.take(128)
                }
                if (!exists) {
                    try {
                        docRef.set(commonMap + ("createdAt" to FieldValue.serverTimestamp())).await()
                    } catch (createErr: FirebaseFirestoreException) {
                        val nowExists = runCatching {
                            docRef.get(com.google.firebase.firestore.Source.SERVER).await().exists()
                        }.getOrDefault(false)
                        if (nowExists) {
                            commonMap.remove("userId")
                            docRef.update(commonMap).await()
                        } else {
                            throw createErr
                        }
                    }
                } else {
                    commonMap.remove("userId")
                    docRef.update(commonMap).await()
                }
                if (isPurchase) {
                    val subTier = payload.subscriptionTier
                    val tierTitle = "Unlocked ${subTier.label}"
                    val costText = subTier.unlockSummary
                    recordActivity(
                        userId = userId,
                        isPremium = true,
                        category = "PLAN",
                        title = tierTitle,
                        details = costText
                    )
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, path)
                Result.failure(e)
            }
        }
    }

    suspend fun sendTierGift(
        senderUid: String,
        senderEmail: String,
        recipientEmail: String,
        tier: EclipseTier,
        duration: GiftDuration,
        quote: GiftDurationQuote? = null
    ): Result<Int> {
        require(tier == EclipseTier.PREMIUM_LITE || tier == EclipseTier.PREMIUM_FULL) {
            "Only Premium-Lite or Premium can be gifted."
        }
        return sendTierGift(
            senderUid = senderUid,
            senderEmail = senderEmail,
            recipientEmail = recipientEmail,
            giftType = GiftType.fromTier(tier),
            duration = duration,
            quote = quote
        )
    }

    suspend fun sendTierGift(
        senderUid: String,
        senderEmail: String,
        recipientEmail: String,
        giftType: GiftType,
        duration: GiftDuration,
        quote: GiftDurationQuote? = null,
        hideSenderName: Boolean = false,
        senderDisplayName: String = "",
        senderTier: EclipseTier = walletStore.walletState.value.tier,
        hasFreeGiftingPass: Boolean = walletStore.walletState.value.hasActiveFreeGiftingPass,
        senderSubscriptionTier: EclipseSubscriptionTier? = walletStore.walletState.value.subscriptionTier
    ): Result<Int> {
        if (isGuest(senderUid)) {
            return Result.failure(IllegalStateException("Sign in to send gifts."))
        }
        val normalizedRecipient = recipientEmail.trim().lowercase()
        val normalizedSender = senderEmail.trim().ifBlank { currentSignedInEmailOrEmpty() }.lowercase()
        if (normalizedSender.length < 3 || !normalizedSender.contains("@")) {
            return Result.failure(IllegalStateException("Your signed-in account needs an email address to send gifts."))
        }
        if (normalizedRecipient.isBlank() || !normalizedRecipient.contains("@") || !normalizedRecipient.contains(".")) {
            return Result.failure(IllegalArgumentException("Please enter a valid recipient e-mail address."))
        }
        if (normalizedRecipient == normalizedSender) {
            return Result.failure(IllegalArgumentException("You cannot gift a plan to yourself."))
        }

        val isOwnerSender = EclipsePlanLimits.isOwnerEmail(normalizedSender)
        val discountPercent = if (senderSubscriptionTier != null) {
            EclipsePlanLimits.giftingDiscountPercentForSubscription(
                senderEmail = normalizedSender,
                subscriptionTier = senderSubscriptionTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                giftType = giftType
            )
        } else {
            EclipsePlanLimits.giftingDiscountPercent(
                senderEmail = normalizedSender,
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                giftType = giftType
            )
        }
        val isFreeGift = discountPercent >= 100
        val currentWalletPayload = walletStore.currentPayload()
        val hasUnlimitedFreeGifting = currentWalletPayload.giftedFreeGiftingPermanent ||
            (currentWalletPayload.giftedFreeGiftingUntilMs > 0L && currentWalletPayload.effectiveNowMs() < currentWalletPayload.giftedFreeGiftingUntilMs)
        val shouldConsumeCredit = !isOwnerSender &&
            giftType != GiftType.FREE_GIFTING &&
            isFreeGift &&
            !hasUnlimitedFreeGifting &&
            currentWalletPayload.giftedFreeGiftingCredits > 0

        val effectiveQuote = quote
        val effectiveDuration = effectiveQuote?.durationEnum ?: duration
        val cost = if (isFreeGift) {
            0
        } else if (effectiveQuote != null) {
            EclipsePlanLimits.applyGiftingDiscount(effectiveQuote.baseCoinCost, discountPercent)
        } else {
            EclipsePlanLimits.giftCostCoins(
                giftType = giftType,
                duration = effectiveDuration,
                senderEmail = normalizedSender,
                senderTier = senderTier,
                hasFreeGiftingPass = hasFreeGiftingPass,
                senderSubscriptionTier = senderSubscriptionTier
            )
        }
        val durationLabel = effectiveQuote?.displayLabel ?: effectiveDuration.label
        val cleanSenderDisplayName = if (hideSenderName) {
            ""
        } else {
            senderDisplayName.trim().ifBlank { normalizedSender.substringBefore("@").trim() }.take(60)
        }
        if (cost > 0) {
            val spendRes = walletStore.spendCoinsForGift(cost)
            if (spendRes.isFailure) {
                return Result.failure(IllegalStateException("INSUFFICIENT_COINS"))
            }
        } else if (shouldConsumeCredit) {
            val creditRes = walletStore.consumeFreeGiftingCredit()
            if (creditRes.isFailure) {
                return Result.failure(IllegalStateException("No Free Gifting credits remaining."))
            }
        }

        val giftId = UUID.randomUUID().toString()
        val path = "tierGifts/$giftId"
        return try {
            requireSignedInUid(senderUid)
            val giftMap = mutableMapOf<String, Any>(
                "senderUid" to senderUid,
                "senderEmail" to normalizedSender.take(200),
                "senderDisplayName" to cleanSenderDisplayName,
                "hideSenderName" to hideSenderName,
                "recipientEmail" to normalizedRecipient.take(200),
                "tier" to giftType.id,
                "duration" to effectiveDuration.name,
                "costCoins" to cost,
                "claimed" to false,
                "claimedByUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (effectiveQuote != null) {
                giftMap["durationUnit"] = effectiveQuote.unit.id
                giftMap["durationAmount"] = effectiveQuote.amount
                giftMap["durationDays"] = effectiveQuote.totalDays
                giftMap["durationLabel"] = effectiveQuote.displayLabel.take(40)
            }
            db.collection("tierGifts").document(giftId).set(giftMap).await()
            if (cost > 0 || shouldConsumeCredit) {
                pushWalletToCloud(senderUid, createIfMissing = false, isPurchase = false)
            }
            recordActivity(
                userId = senderUid,
                isPremium = walletStore.walletState.value.hasPremiumLiteOrFull,
                category = "GIFT",
                title = "Gifted ${giftType.label}",
                details = "$durationLabel to $normalizedRecipient (${when {
                    cost == 0 && shouldConsumeCredit -> "1 free gifting credit"
                    cost == 0 -> "Free"
                    else -> "$cost coins"
                }}${if (hideSenderName) " • Anonymous" else ""})"
            )
            Result.success(cost)
        } catch (e: CancellationException) {
            if (cost > 0) walletStore.refundGiftCoins(cost)
            if (shouldConsumeCredit) walletStore.refundFreeGiftingCredit()
            throw e
        } catch (e: Exception) {
            if (cost > 0) walletStore.refundGiftCoins(cost)
            if (shouldConsumeCredit) walletStore.refundFreeGiftingCredit()
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeIncomingUnclaimedGifts(userId: String, email: String): Flow<List<TierGiftDoc>> {
        val normalizedEmail = email.trim().ifBlank { currentSignedInEmailOrEmpty() }.lowercase()
        if (isGuest(userId) || normalizedEmail.isBlank() || auth.currentUser?.uid != userId) {
            return flowOf(emptyList())
        }
        return db.collection("tierGifts")
            .whereEqualTo("recipientEmail", normalizedEmail)
            .whereEqualTo("claimed", false)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        TierGiftDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
    }

    suspend fun claimPendingGifts(
        userId: String,
        email: String,
        @Suppress("UNUSED_PARAMETER") emailVerified: Boolean
    ): Result<List<ReceivedGiftNotification>> {
        if (isGuest(userId)) return Result.success(emptyList())
        val normalizedEmail = email.trim().ifBlank { currentSignedInEmailOrEmpty() }.lowercase()
        if (normalizedEmail.isBlank()) return Result.success(emptyList())
        val path = "tierGifts"
        return try {
            requireSignedInUid(userId)
            val snap = db.collection("tierGifts")
                .whereEqualTo("recipientEmail", normalizedEmail)
                .whereEqualTo("claimed", false)
                .get()
                .await()
            val claimedNotifications = mutableListOf<ReceivedGiftNotification>()
            for (doc in snap.documents) {
                val gift = doc.toObject(TierGiftDoc::class.java) ?: continue
                val giftType = GiftType.fromRaw(gift.tier) ?: continue
                val duration = runCatching { GiftDuration.valueOf(gift.duration) }.getOrNull() ?: continue
                doc.reference.update(
                    mapOf(
                        "claimed" to true,
                        "claimedByUid" to userId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val creditAmount = gift.durationAmount.coerceAtLeast(1)
                val displayLabel = when {
                    giftType == GiftType.FREE_GIFTING && duration == GiftDuration.PERMANENT -> "Permanent"
                    giftType == GiftType.FREE_GIFTING -> gift.durationLabel.ifBlank {
                        "$creditAmount ${if (creditAmount == 1) "free gifting" else "free giftings"}"
                    }
                    else -> gift.durationLabel.ifBlank { duration.label }
                }
                walletStore.applyReceivedGift(
                    giftType = giftType,
                    duration = duration,
                    durationDays = gift.durationDays,
                    claimedGiftId = doc.id,
                    creditCount = creditAmount
                )
                pushWalletToCloud(
                    userId = userId,
                    createIfMissing = true,
                    isPurchase = false,
                    lastClaimedGiftId = doc.id
                )
                val visibleSenderName = if (gift.hideSenderName) {
                    ""
                } else {
                    gift.senderDisplayName.trim().ifBlank {
                        gift.senderEmail.substringBefore("@").trim().ifBlank { "a friend" }
                    }
                }
                claimedNotifications.add(
                    ReceivedGiftNotification(
                        giftId = doc.id,
                        giftType = giftType,
                        durationLabel = displayLabel,
                        hideSenderName = gift.hideSenderName,
                        senderDisplayName = visibleSenderName
                    )
                )
                recordActivity(
                    userId = userId,
                    isPremium = true,
                    category = "GIFT",
                    title = "Received ${giftType.label} Gift",
                    details = if (gift.hideSenderName) {
                        "$displayLabel from an anonymous sender"
                    } else {
                        "$displayLabel from $visibleSenderName"
                    }
                )
            }
            Result.success(claimedNotifications)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observePreferences(userId: String): Flow<UserPreferencesDoc> {
        val localFlow = localPrefFlows.getOrPut(userId) {
            MutableStateFlow(loadLocalPreferences(userId))
        }
        if (isGuest(userId) || auth.currentUser?.uid != userId) {
            return localFlow
        }
        return db.collection("users").document(userId)
            .collection("preferences").document("settings")
            .snapshots()
            .map { snap ->
                val currentLocal = loadLocalPreferences(userId)
                val rawRemote = snap.toObject(
                    UserPreferencesDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@map currentLocal
                reconcileRemotePreferences(userId, rawRemote, currentLocal)
            }
            .onEach { doc ->
                persistLocalPreferences(userId, doc)
            }
    }

    suspend fun savePreferences(userId: String, prefs: UserPreferencesDoc): Result<Unit> {
        persistLocalPreferences(userId, prefs)
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/preferences/settings"
        val mutex = preferenceWriteMutexes.getOrPut(userId) { Mutex() }
        return mutex.withLock {
            try {
                requireSignedInUid(userId)
                val docRef = db.collection("users").document(userId)
                    .collection("preferences").document("settings")
                val cleanBadge = prefs.customBadgeBase64.take(24_000)
                val validModelId = if (prefs.selectedAiModel in VALID_CLOUD_MODEL_IDS) {
                    prefs.selectedAiModel
                } else {
                    EclipseAiModel.CARBON.id
                }
                val baseMap = mapOf(
                    "userId" to userId,
                    "themeMode" to prefs.themeMode.take(24),
                    "customThemePreset" to prefs.customThemePreset.take(32),
                    "customPrimaryHex" to prefs.customPrimaryHex,
                    "customAccentHex" to prefs.customAccentHex,
                    "customSurfaceHex" to prefs.customSurfaceHex,
                    "customDarkSurface" to prefs.customDarkSurface,
                    "animationStyle" to prefs.animationStyle.take(32),
                    "ambientMotionEnabled" to prefs.ambientMotionEnabled,
                    "launcherLogoPreset" to prefs.launcherLogoPreset.take(32),
                    "customBadgeBase64" to cleanBadge,
                    "selectedAiModel" to validModelId,
                    "disabledSkills" to prefs.disabledSkills.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val exists = docRef.get().await().exists()
                if (!exists) {
                    try {
                        docRef.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
                    } catch (createErr: FirebaseFirestoreException) {
                        val nowExists = runCatching {
                            docRef.get(com.google.firebase.firestore.Source.SERVER).await().exists()
                        }.getOrDefault(false)
                        if (nowExists) {
                            docRef.update(baseMap - "userId").await()
                        } else {
                            throw createErr
                        }
                    }
                } else {
                    try {
                        docRef.update(baseMap - "userId").await()
                    } catch (updateErr: FirebaseFirestoreException) {
                        if (updateErr.code == FirebaseFirestoreException.Code.NOT_FOUND ||
                            updateErr.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                        ) {
                            val stillMissing = runCatching {
                                !docRef.get(com.google.firebase.firestore.Source.SERVER).await().exists()
                            }.getOrDefault(false)
                            if (stillMissing) {
                                docRef.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
                            } else {
                                throw updateErr
                            }
                        } else {
                            throw updateErr
                        }
                    }
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, path)
                Result.failure(e)
            }
        }
    }

    suspend fun syncPreferencesFromCloud(userId: String, fallbackLocal: UserPreferencesDoc): Result<UserPreferencesDoc> {
        if (isGuest(userId)) return Result.success(fallbackLocal)
        val path = "users/$userId/preferences/settings"
        return try {
            requireSignedInUid(userId)
            val snap = db.collection("users").document(userId)
                .collection("preferences").document("settings")
                .get()
                .await()
            if (snap.exists()) {
                val remote = snap.toObject(
                    UserPreferencesDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: fallbackLocal
                val latestLocal = loadLocalPreferences(userId)
                val reconciled = reconcileRemotePreferences(userId, remote, latestLocal)
                persistLocalPreferences(userId, reconciled)
                if (isLocalModelDirty(userId) && remote.selectedAiModel != reconciled.selectedAiModel) {
                    val pushResult = savePreferences(userId, reconciled)
                    if (pushResult.isSuccess) {
                        markLocalModelDirty(userId, false)
                    }
                }
                Result.success(reconciled)
            } else {
                savePreferences(userId, fallbackLocal).map {
                    markLocalModelDirty(userId, false)
                    fallbackLocal
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeAiThreads(userId: String): Flow<List<CachedAiThreadEntity>> =
        cacheDao.observeAiThreads(userId)

    suspend fun syncAiThreadsFromCloud(userId: String): Result<Unit> =
        syncAiThreadsBidirectional(userId)

    suspend fun syncAiThreadsBidirectional(userId: String): Result<Unit> {
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/aiThreads"
        return try {
            requireSignedInUid(userId)
            val threadsCol = db.collection("users").document(userId).collection("aiThreads")
            val snap = threadsCol
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            val localById = cacheDao.getAiThreadsOnce(userId).associateBy { it.id }
            val remoteTimestamps = mutableMapOf<String, Long>()
            for (doc in snap.documents) {
                val thread = doc.toObject(
                    AiThreadDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: continue
                val remoteMs = thread.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                remoteTimestamps[doc.id] = remoteMs
                val local = localById[doc.id]
                if (local == null || remoteMs >= local.updatedAtMillis) {
                    cacheDao.upsertAiThread(
                        CachedAiThreadEntity(
                            id = doc.id,
                            userId = userId,
                            title = thread.title,
                            modelId = thread.modelId,
                            previewText = thread.previewText,
                            messagesJson = thread.messagesJson,
                            updatedAtMillis = remoteMs
                        )
                    )
                }
            }
            // Upload locally cached threads that are missing or newer than cloud
            for (local in localById.values.take(30)) {
                val remoteMs = remoteTimestamps[local.id]
                if (remoteMs == null || local.updatedAtMillis > remoteMs + 5_000L) {
                    val docRef = threadsCol.document(local.id)
                    val cleanTitle = local.title.trim().ifBlank { "Eclipse AI Chat" }.take(80)
                    val cleanPreview = local.previewText.trim().take(180)
                    val cleanJson = local.messagesJson.take(45_000)
                    val validModelId = if (local.modelId in VALID_CLOUD_MODEL_IDS) local.modelId else "carbon"
                    val map = mapOf(
                        "userId" to userId,
                        "title" to cleanTitle,
                        "modelId" to validModelId,
                        "previewText" to cleanPreview,
                        "messagesJson" to cleanJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (remoteMs == null) {
                        docRef.set(map + ("createdAt" to FieldValue.serverTimestamp())).await()
                    } else {
                        docRef.update(map - "userId").await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveAiThread(
        userId: String,
        isPremium: Boolean,
        threadId: String,
        title: String,
        modelId: String,
        previewText: String,
        messagesJson: String,
        maxSavedHistory: Int = Int.MAX_VALUE
    ): Result<Unit> {
        val guestMode = isGuest(userId)
        val cleanTitle = title.trim().ifBlank { "Eclipse AI Chat" }.take(80)
        val cleanPreview = previewText.trim().take(180)
        val cleanJson = messagesJson.take(45_000)
        val validModelId = if (modelId in VALID_CLOUD_MODEL_IDS) modelId else "carbon"
        val now = System.currentTimeMillis()
        cacheDao.upsertAiThread(
            CachedAiThreadEntity(
                id = threadId,
                userId = userId,
                title = cleanTitle,
                modelId = validModelId,
                previewText = cleanPreview,
                messagesJson = cleanJson,
                updatedAtMillis = now
            )
        )
        val effectiveCap = when {
            maxSavedHistory in 1 until Int.MAX_VALUE -> maxSavedHistory
            !isPremium || guestMode -> EclipsePlanLimits.LITE_MAX_SAVED_HISTORY
            else -> Int.MAX_VALUE
        }
        if (effectiveCap in 1 until Int.MAX_VALUE) {
            cacheDao.trimAiThreads(userId, effectiveCap)
        }
        if (guestMode) return Result.success(Unit)
        val path = "users/$userId/aiThreads/$threadId"
        return try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId)
                .collection("aiThreads").document(threadId)
            val exists = docRef.get().await().exists()
            val map = mapOf(
                "userId" to userId,
                "title" to cleanTitle,
                "modelId" to validModelId,
                "previewText" to cleanPreview,
                "messagesJson" to cleanJson,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                docRef.set(map + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(map - "userId").await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun renameAiThread(userId: String, threadId: String, newTitle: String): Result<Unit> {
        val cleanTitle = newTitle.trim().ifBlank { return Result.failure(IllegalArgumentException("Title cannot be empty")) }.take(80)
        val now = System.currentTimeMillis()
        cacheDao.renameAiThread(threadId, userId, cleanTitle, now)
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/aiThreads/$threadId"
        return try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId)
                .collection("aiThreads").document(threadId)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAiThread(userId: String, threadId: String): Result<Unit> {
        cacheDao.deleteAiThread(threadId, userId)
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/aiThreads/$threadId"
        return try {
            requireSignedInUid(userId)
            db.collection("users").document(userId)
                .collection("aiThreads").document(threadId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeActivityLogs(userId: String): Flow<List<CachedActivityLogEntity>> =
        cacheDao.observeActivityLogs(userId)

    suspend fun syncActivityLogsFromCloud(userId: String): Result<Unit> {
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/activityLogs"
        return try {
            requireSignedInUid(userId)
            val snap = db.collection("users").document(userId)
                .collection("activityLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                val item = doc.toObject(
                    ActivityLogDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@mapNotNull null
                CachedActivityLogEntity(
                    id = doc.id,
                    userId = userId,
                    category = item.category,
                    title = item.title,
                    details = item.details,
                    createdAtMillis = item.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                )
            }
            if (list.isNotEmpty()) {
                cacheDao.insertActivityLogs(list)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun recordActivity(
        userId: String,
        isPremium: Boolean,
        category: String,
        title: String,
        details: String,
        maxSavedHistory: Int = Int.MAX_VALUE
    ): Result<Unit> {
        if (!isPremium) return Result.success(Unit)
        val cleanCat = category.trim().ifBlank { "SYSTEM" }.take(24)
        val cleanTitle = title.trim().ifBlank { "Activity" }.take(80)
        val cleanDetails = details.trim().take(240)
        val id = "act_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        cacheDao.upsertActivityLog(
            CachedActivityLogEntity(
                id = id,
                userId = userId,
                category = cleanCat,
                title = cleanTitle,
                details = cleanDetails,
                createdAtMillis = now
            )
        )
        if (maxSavedHistory in 1 until Int.MAX_VALUE) {
            cacheDao.trimActivityLogs(userId, maxSavedHistory)
        }
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/activityLogs/$id"
        return try {
            requireSignedInUid(userId)
            db.collection("users").document(userId)
                .collection("activityLogs").document(id)
                .set(
                    mapOf(
                        "userId" to userId,
                        "category" to cleanCat,
                        "title" to cleanTitle,
                        "details" to cleanDetails,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeLinkedEcosystems(userId: String): Flow<List<LinkedEcosystemDoc>> {
        if (isGuest(userId) || auth.currentUser?.uid != userId) {
            return flowOf(emptyList())
        }
        return db.collection("users").document(userId)
            .collection("linkedEcosystems")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        LinkedEcosystemDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
    }

    suspend fun submitBugReport(
        userId: String,
        reporterEmail: String,
        reporterName: String,
        issueText: String,
        appVersion: String,
        deviceInfo: String
    ): Result<String> {
        if (isGuest(userId)) {
            return Result.failure(IllegalStateException("Sign in with Google to send a bug report."))
        }
        val cleanIssue = issueText.trim()
        if (cleanIssue.isBlank()) {
            return Result.failure(IllegalArgumentException("Please describe the issue before sending."))
        }
        val reportId = "bug_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "bugReports/$reportId"
        return try {
            requireSignedInUid(userId)
            val resolvedEmail = auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() }
                ?: reporterEmail.trim()
            val cleanName = reporterName.trim().ifBlank {
                resolvedEmail.substringBefore("@").ifBlank { "EclipseHome User" }
            }.take(80)
            val payload = mapOf(
                "reporterUid" to userId,
                "reporterEmail" to resolvedEmail.lowercase().take(200),
                "reporterName" to cleanName,
                "issueText" to cleanIssue.take(1500),
                "appVersion" to appVersion.trim().ifBlank { BuildConfig.VERSION_NAME }.take(64),
                "deviceInfo" to deviceInfo.trim().take(120),
                "status" to "OPEN",
                "ownerReply" to "",
                "ownerSeen" to false,
                "userSeenReply" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("bugReports").document(reportId).set(payload).await()
            Result.success(reportId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeOpenBugReportsForOwner(
        currentUserId: String,
        currentEmail: String
    ): Flow<List<BugReportDoc>> {
        if (isGuest(currentUserId) || auth.currentUser?.uid != currentUserId) {
            return flowOf(emptyList())
        }
        val effectiveEmail = currentEmail.trim().ifBlank { currentSignedInEmailOrEmpty() }
        if (!EclipsePlanLimits.isOwnerEmail(effectiveEmail)) {
            return flowOf(emptyList())
        }
        return db.collection("bugReports")
            .whereEqualTo("status", "OPEN")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        BugReportDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
    }

    suspend fun respondToBugReport(
        ownerUid: String,
        reportId: String,
        replyText: String
    ): Result<Unit> {
        val cleanReply = replyText.trim()
        if (cleanReply.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a response before sending."))
        }
        val path = "bugReports/$reportId"
        return try {
            requireSignedInUid(ownerUid)
            db.collection("bugReports").document(reportId)
                .update(
                    mapOf(
                        "status" to "RESPONDED",
                        "ownerReply" to cleanReply.take(1500),
                        "ownerSeen" to true,
                        "userSeenReply" to false,
                        "ownerRespondedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun dismissBugReportAsOwner(
        ownerUid: String,
        reportId: String
    ): Result<Unit> {
        val path = "bugReports/$reportId"
        return try {
            requireSignedInUid(ownerUid)
            db.collection("bugReports").document(reportId)
                .update(
                    mapOf(
                        "status" to "CLOSED",
                        "ownerSeen" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUnreadBugReportRepliesForUser(userId: String): Flow<List<BugReportDoc>> {
        if (isGuest(userId) || auth.currentUser?.uid != userId) {
            return flowOf(emptyList())
        }
        return db.collection("bugReports")
            .whereEqualTo("reporterUid", userId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        BugReportDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.filter {
                    it.status == "RESPONDED" && !it.userSeenReply && it.ownerReply.isNotBlank()
                }.sortedBy { it.ownerRespondedAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
            }
    }

    suspend fun acknowledgeBugReportReply(
        userId: String,
        reportId: String
    ): Result<Unit> {
        if (isGuest(userId)) return Result.success(Unit)
        val path = "bugReports/$reportId"
        return try {
            requireSignedInUid(userId)
            db.collection("bugReports").document(reportId)
                .update(
                    mapOf(
                        "userSeenReply" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
