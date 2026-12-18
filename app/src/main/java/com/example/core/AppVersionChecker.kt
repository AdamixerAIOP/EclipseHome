package com.example.core

import com.example.BuildConfig
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.max

enum class AppVersionStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    OUTDATED,
    ERROR
}

enum class AppVersionSource {
    LOCAL_BASELINE,
    REMOTE_FIRESTORE
}

data class AppVersionInfo(
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestVersionName: String = BuildConfig.VERSION_NAME,
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val minSupportedVersionCode: Int = 1,
    val releaseNotes: String = AppVersionChecker.DEFAULT_RELEASE_NOTES,
    val status: AppVersionStatus = AppVersionStatus.IDLE,
    val source: AppVersionSource = AppVersionSource.LOCAL_BASELINE,
    val checkedAtMs: Long = 0L,
    val errorMessage: String? = null
) {
    val isOutdated: Boolean get() = status == AppVersionStatus.OUTDATED
    val isUpToDate: Boolean get() = status == AppVersionStatus.UP_TO_DATE
    val isChecking: Boolean get() = status == AppVersionStatus.CHECKING
    val isBelowMinimumSupported: Boolean get() = installedVersionCode < minSupportedVersionCode
}

object AppVersionChecker {
    const val COLLECTION_APP_CONFIG = "appConfig"
    const val DOC_VERSION = "version"
    const val DEFAULT_RELEASE_NOTES =
        "EclipseHome 1.1 adds Eclipse AI 3.7 Wave & 3.9 Portal with custom logos for all 8 AI models, fixes Gift AI calculations, and adds live version verification."

    fun parseSemanticParts(versionName: String): List<Int> {
        val cleaned = versionName.trim().removePrefix("v").removePrefix("V")
        val numericPart = cleaned.substringBefore('-').substringBefore('+')
        if (numericPart.isBlank()) return listOf(0)
        return numericPart.split('.').map { seg -> seg.trim().toIntOrNull() ?: 0 }
    }

    fun compareSemanticNames(installedName: String, latestName: String): Int {
        val a = parseSemanticParts(installedName)
        val b = parseSemanticParts(latestName)
        val len = max(a.size, b.size)
        for (i in 0 until len) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun evaluateStatus(
        installedName: String,
        installedCode: Int,
        latestName: String,
        latestCode: Int
    ): AppVersionStatus {
        val semCmp = compareSemanticNames(installedName, latestName)
        return when {
            latestCode > installedCode && installedCode > 0 -> AppVersionStatus.OUTDATED
            latestCode in 1 until installedCode -> AppVersionStatus.UP_TO_DATE
            semCmp < 0 -> AppVersionStatus.OUTDATED
            else -> AppVersionStatus.UP_TO_DATE
        }
    }

    suspend fun checkLatestVersion(
        db: FirebaseFirestore,
        isSignedIn: Boolean,
        installedName: String = BuildConfig.VERSION_NAME,
        installedCode: Int = BuildConfig.VERSION_CODE
    ): AppVersionInfo {
        val now = System.currentTimeMillis()
        if (!isSignedIn) {
            return AppVersionInfo(
                installedVersionName = installedName,
                installedVersionCode = installedCode,
                latestVersionName = installedName,
                latestVersionCode = installedCode,
                status = AppVersionStatus.UP_TO_DATE,
                source = AppVersionSource.LOCAL_BASELINE,
                checkedAtMs = now,
                errorMessage = "Sign in to verify against the latest cloud release."
            )
        }

        return try {
            val snap = db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_VERSION)
                .get()
                .await()

            if (!snap.exists()) {
                return AppVersionInfo(
                    installedVersionName = installedName,
                    installedVersionCode = installedCode,
                    latestVersionName = installedName,
                    latestVersionCode = installedCode,
                    status = AppVersionStatus.UP_TO_DATE,
                    source = AppVersionSource.LOCAL_BASELINE,
                    checkedAtMs = now,
                    errorMessage = "Using local baseline until an owner publishes a cloud release."
                )
            }

            val remoteName = (snap.getString("latestVersionName") ?: "").trim().ifBlank { installedName }
            val remoteCode = (snap.get("latestVersionCode") as? Number)?.toInt() ?: installedCode
            val minCode = (snap.get("minSupportedVersionCode") as? Number)?.toInt() ?: 1
            val notes = (snap.getString("releaseNotes") ?: "").trim().ifBlank { DEFAULT_RELEASE_NOTES }

            val status = evaluateStatus(
                installedName = installedName,
                installedCode = installedCode,
                latestName = remoteName,
                latestCode = remoteCode
            )
            AppVersionInfo(
                installedVersionName = installedName,
                installedVersionCode = installedCode,
                latestVersionName = remoteName,
                latestVersionCode = remoteCode,
                minSupportedVersionCode = minCode,
                releaseNotes = notes,
                status = status,
                source = AppVersionSource.REMOTE_FIRESTORE,
                checkedAtMs = now
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$COLLECTION_APP_CONFIG/$DOC_VERSION")
            AppVersionInfo(
                installedVersionName = installedName,
                installedVersionCode = installedCode,
                latestVersionName = installedName,
                latestVersionCode = installedCode,
                status = AppVersionStatus.UP_TO_DATE,
                source = AppVersionSource.LOCAL_BASELINE,
                checkedAtMs = now,
                errorMessage = "Cloud check unavailable offline — verified against local v$installedName."
            )
        }
    }

    suspend fun publishCurrentVersion(
        db: FirebaseFirestore,
        releaseNotes: String = DEFAULT_RELEASE_NOTES
    ): Result<AppVersionInfo> {
        val now = System.currentTimeMillis()
        val versionName = BuildConfig.VERSION_NAME
        val versionCode = BuildConfig.VERSION_CODE
        val cleanNotes = releaseNotes.trim().ifBlank { DEFAULT_RELEASE_NOTES }.take(400)
        return try {
            val payload = hashMapOf<String, Any>(
                "latestVersionName" to versionName,
                "latestVersionCode" to versionCode,
                "minSupportedVersionCode" to 1,
                "releaseNotes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_VERSION)
                .set(payload)
                .await()
            Result.success(
                AppVersionInfo(
                    installedVersionName = versionName,
                    installedVersionCode = versionCode,
                    latestVersionName = versionName,
                    latestVersionCode = versionCode,
                    minSupportedVersionCode = 1,
                    releaseNotes = cleanNotes,
                    status = AppVersionStatus.UP_TO_DATE,
                    source = AppVersionSource.REMOTE_FIRESTORE,
                    checkedAtMs = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_APP_CONFIG/$DOC_VERSION")
            Result.failure(e)
        }
    }
}
