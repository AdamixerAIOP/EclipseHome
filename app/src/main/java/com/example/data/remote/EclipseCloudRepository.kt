package com.example.data.remote

import android.content.Context
import android.content.SharedPreferences
import com.example.R
import com.example.core.EncryptedWalletStore
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.CachedActivityLogEntity
import com.example.data.local.CachedAiThreadEntity
import com.example.data.local.EclipseCacheDatabase
import com.example.data.local.OfflineCacheDao
import com.example.data.model.ActivityLogDoc
import com.example.data.model.AiThreadDoc
import com.example.data.model.CustomThemePreset
import com.example.data.model.EclipsePlanLimits
import com.example.data.model.LinkedEcosystemDoc
import com.example.data.model.ThemeModeSetting
import com.example.data.model.TrustedEcosystem
import com.example.data.model.UserPreferencesDoc
import com.example.data.model.WalletUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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

    private fun isGuest(userId: String): Boolean = userId == SmartHomeRepository.GUEST_USER_ID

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

    private fun persistLocalPreferences(userId: String, doc: UserPreferencesDoc) {
        val normalized = doc.copy(userId = userId)
        localPrefFlows.getOrPut(userId) { MutableStateFlow(normalized) }.value = normalized
        localPrefs?.edit()?.putString(
            localPrefKey(userId),
            json.encodeToString(LocalPreferencesPayload.fromDoc(normalized))
        )?.apply()
    }

    private fun localPrefKey(userId: String): String = "prefs_${userId.ifBlank { SmartHomeRepository.GUEST_USER_ID }}"

    private companion object {
        const val LOCAL_PREFS_NAME = "eclipse_local_prefs_v1"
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
        walletStore.loadForUser(userId, email, emailVerified)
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
                    cloudServerTimestampMs = serverMs
                )
            }
            val (_, claimedNow) = walletStore.claimGoogleSignInBonusIfEligible()
            pushWalletToCloud(userId, createIfMissing = !snap.exists(), isPurchase = false)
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
        isPurchase: Boolean = false
    ): Result<Unit> {
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/private/wallet"
        return try {
            requireSignedInUid(userId)
            val payload = walletStore.currentPayload()
            val poolCap = if (payload.hasPremiumLiteAccess) {
                EclipsePlanLimits.LITE_SHARED_TOKEN_CAP
            } else {
                EclipsePlanLimits.FREE_SHARED_TOKEN_CAP
            }
            val docRef = db.collection("users").document(userId)
                .collection("private").document("wallet")
            val exists = if (createIfMissing) docRef.get().await().exists() else true
            val commonMap = mapOf(
                "userId" to userId,
                "coins" to payload.coins.coerceIn(0, 1_000_000),
                "streakDays" to payload.streakDays.coerceIn(0, 36_500),
                "lastStreakEpochDay" to payload.lastStreakEpochDay,
                "googleSignInBonusClaimed" to payload.googleSignInBonusClaimed,
                "premiumLiteUnlocked" to payload.premiumLiteUnlocked,
                "premiumUnlocked" to payload.premiumUnlocked,
                "lifetimeOwner" to payload.lifetimeOwner,
                "freeTokensRemaining" to payload.freeTokensRemaining.coerceIn(0, poolCap),
                "lastTokenRefillEpochMs" to payload.lastTokenRefillEpochMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                docRef.set(commonMap + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                val updateFields = mutableMapOf<String, Any>(
                    "coins" to payload.coins.coerceIn(0, 1_000_000),
                    "streakDays" to payload.streakDays.coerceIn(0, 36_500),
                    "lastStreakEpochDay" to payload.lastStreakEpochDay,
                    "googleSignInBonusClaimed" to payload.googleSignInBonusClaimed,
                    "premiumLiteUnlocked" to payload.premiumLiteUnlocked,
                    "premiumUnlocked" to payload.premiumUnlocked,
                    "lifetimeOwner" to payload.lifetimeOwner,
                    "freeTokensRemaining" to payload.freeTokensRemaining.coerceIn(0, poolCap),
                    "lastTokenRefillEpochMs" to payload.lastTokenRefillEpochMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateFields).await()
            }
            if (isPurchase) {
                val tierTitle = if (payload.isFullPremium) "Unlocked EclipseHome Premium" else "Unlocked EclipseHome Premium-Lite"
                val costText = if (payload.isFullPremium) {
                    "Upgraded to Full Premium"
                } else {
                    "Redeemed ${EclipsePlanLimits.PREMIUM_LITE_COIN_COST} encrypted coins"
                }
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
                snap.toObject(
                    UserPreferencesDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: loadLocalPreferences(userId)
            }
            .onEach { doc ->
                persistLocalPreferences(userId, doc)
            }
    }

    suspend fun savePreferences(userId: String, prefs: UserPreferencesDoc): Result<Unit> {
        persistLocalPreferences(userId, prefs)
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/preferences/settings"
        return try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId)
                .collection("preferences").document("settings")
            val exists = docRef.get().await().exists()
            val cleanBadge = prefs.customBadgeBase64.take(24_000)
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
                "selectedAiModel" to prefs.selectedAiModel.take(24),
                "disabledSkills" to prefs.disabledSkills.map { it.trim().take(40) }.filter { it.isNotEmpty() }.distinct().take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                docRef.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(baseMap - "userId").await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAiThreads(userId: String): Flow<List<CachedAiThreadEntity>> =
        cacheDao.observeAiThreads(userId)

    suspend fun syncAiThreadsFromCloud(userId: String): Result<Unit> {
        if (isGuest(userId)) return Result.success(Unit)
        val path = "users/$userId/aiThreads"
        return try {
            requireSignedInUid(userId)
            val snap = db.collection("users").document(userId)
                .collection("aiThreads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .await()
            for (doc in snap.documents) {
                val thread = doc.toObject(
                    AiThreadDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: continue
                cacheDao.upsertAiThread(
                    CachedAiThreadEntity(
                        id = doc.id,
                        userId = userId,
                        title = thread.title,
                        modelId = thread.modelId,
                        previewText = thread.previewText,
                        messagesJson = thread.messagesJson,
                        updatedAtMillis = thread.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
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
        if (!isPremium && !guestMode) return Result.success(Unit)
        val cleanTitle = title.trim().ifBlank { "Eclipse AI Chat" }.take(80)
        val cleanPreview = previewText.trim().take(180)
        val cleanJson = messagesJson.take(45_000)
        val now = System.currentTimeMillis()
        cacheDao.upsertAiThread(
            CachedAiThreadEntity(
                id = threadId,
                userId = userId,
                title = cleanTitle,
                modelId = modelId.take(24),
                previewText = cleanPreview,
                messagesJson = cleanJson,
                updatedAtMillis = now
            )
        )
        val effectiveCap = when {
            maxSavedHistory in 1 until Int.MAX_VALUE -> maxSavedHistory
            guestMode -> EclipsePlanLimits.LITE_MAX_SAVED_HISTORY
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
                "modelId" to modelId.take(24),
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

    suspend fun setTrustedEcosystemLink(
        userId: String,
        isPremium: Boolean,
        providerInput: String,
        linked: Boolean,
        accountLabel: String,
        syncedDeviceCount: Int
    ): Result<Unit> {
        if (!isPremium) {
            return Result.failure(IllegalStateException("EclipseHome Premium is required to link external smart-home ecosystems."))
        }
        val provider = TrustedEcosystem.fromRaw(providerInput)
            ?: return Result.failure(
                SecurityException("Security policy allows linking only SmartThings, Google Home, or SmartLife.")
            )
        if (isGuest(userId)) {
            return Result.failure(IllegalStateException("Google Sign-In is required to sync linked ecosystems."))
        }
        val path = "users/$userId/linkedEcosystems/${provider.providerId}"
        return try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId)
                .collection("linkedEcosystems").document(provider.providerId)
            val exists = docRef.get().await().exists()
            val map = mapOf(
                "userId" to userId,
                "provider" to provider.providerId,
                "linked" to linked,
                "accountLabel" to accountLabel.trim().take(80),
                "syncedDeviceCount" to syncedDeviceCount.coerceIn(0, 1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                docRef.set(map + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                docRef.update(map - listOf("userId", "provider")).await()
            }
            recordActivity(
                userId = userId,
                isPremium = true,
                category = "ECOSYSTEM",
                title = "${provider.displayName} ${if (linked) "Linked" else "Unlinked"}",
                details = if (linked) "Synced $syncedDeviceCount compatible devices" else "Bridge disconnected"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
