package com.adamixeraiop.android.eclipsehome.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.adamixeraiop.android.eclipsehome.BuildConfig
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.max

enum class AppVersionStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    OUTDATED,
    NOT_PUBLISHED,
    ERROR
}

enum class AppVersionSource {
    UNVERIFIED,
    REMOTE_FIRESTORE
}

data class AppVersionInfo(
    val installedVersionName: String = BuildConfig.VERSION_NAME,
    val installedVersionCode: Int = BuildConfig.VERSION_CODE,
    val latestVersionName: String = BuildConfig.VERSION_NAME,
    val latestVersionCode: Int = BuildConfig.VERSION_CODE,
    val minSupportedVersionCode: Int = 1,
    val releaseNotes: String = AppVersionChecker.DEFAULT_RELEASE_NOTES,
    val updateUrl: String = "",
    val betaCountsAsLatest: Boolean = false,
    val updatedBy: String = "",
    val status: AppVersionStatus = AppVersionStatus.IDLE,
    val source: AppVersionSource = AppVersionSource.UNVERIFIED,
    val checkedAtMs: Long = 0L,
    val errorMessage: String? = null
) {
    val isOutdated: Boolean get() = status == AppVersionStatus.OUTDATED
    val isUpToDate: Boolean get() = status == AppVersionStatus.UP_TO_DATE && source == AppVersionSource.REMOTE_FIRESTORE
    val isChecking: Boolean get() = status == AppVersionStatus.CHECKING
    val isNotPublished: Boolean get() = status == AppVersionStatus.NOT_PUBLISHED
    val isError: Boolean get() = status == AppVersionStatus.ERROR
    val isBelowMinimumSupported: Boolean
        get() = isOutdated && (
            installedVersionCode < minSupportedVersionCode ||
                (BuildConfig.IS_BETA_BUILD && !betaCountsAsLatest && !latestVersionName.contains("beta", ignoreCase = true))
            )
    val hasValidUpdateUrl: Boolean get() = updateUrl.isNotBlank() && AppVersionChecker.isValidUpdateUrl(updateUrl)
}

data class AppVersionPublishRequest(
    val versionName: String,
    val versionCode: Int,
    val minSupportedVersionCode: Int,
    val releaseNotes: String,
    val updateUrl: String = "",
    val betaCountsAsLatest: Boolean = false
)

data class PublishValidationResult(
    val versionNameError: String? = null,
    val versionCodeError: String? = null,
    val minSupportedError: String? = null,
    val releaseNotesError: String? = null,
    val updateUrlError: String? = null,
    val sanitized: AppVersionPublishRequest? = null
) {
    val isValid: Boolean
        get() = sanitized != null &&
            versionNameError == null &&
            versionCodeError == null &&
            minSupportedError == null &&
            releaseNotesError == null &&
            updateUrlError == null
}

object AppVersionChecker {
    const val COLLECTION_APP_CONFIG = "appConfig"
    const val DOC_VERSION = "version"
    const val MAX_VERSION_NAME_LENGTH = 32
    const val MAX_VERSION_CODE = 100_000
    const val MAX_RELEASE_NOTES_LENGTH = 400
    const val MAX_UPDATE_URL_LENGTH = 300
    const val DEFAULT_RELEASE_NOTES =
        "EclipseHome 1.1.2 graduates the full 7-tier plans, all-purpose AI upgrades, OpenStreetMap, Quick Settings tiles, home widget, reboot-safe routines with cloud sync, and 3x tier gifting."
    const val WEBSITE_URL = "https://eclipsehome.ai.studio"
    const val WEBSITE_PERMISSIONS_URL = "https://eclipsehome.ai.studio#permissions"
    const val WEBSITE_GUIDES_URL = "https://eclipsehome.ai.studio#guides"
    const val WEBSITE_FAQ_URL = "https://eclipsehome.ai.studio#faq"

    private val HTTPS_URL_REGEX =
        Regex("""^https://[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)+(:[0-9]{1,5})?([/?#][^\s]*)?$""")

    fun isValidUpdateUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return true
        return trimmed.length <= MAX_UPDATE_URL_LENGTH && HTTPS_URL_REGEX.matches(trimmed)
    }

    fun validatePublishForm(
        versionNameInput: String,
        versionCodeInput: String,
        minSupportedInput: String,
        releaseNotesInput: String,
        updateUrlInput: String,
        betaCountsAsLatest: Boolean = false
    ): PublishValidationResult {
        val cleanName = versionNameInput.trim()
        val versionNameError = when {
            cleanName.isEmpty() -> "Enter a version name (for example, 1.1.2)."
            cleanName.length > MAX_VERSION_NAME_LENGTH -> "Version name must be $MAX_VERSION_NAME_LENGTH characters or fewer."
            else -> null
        }

        val parsedCode = versionCodeInput.trim().toIntOrNull()
        val versionCodeError = when {
            parsedCode == null -> "Enter a whole number build code."
            parsedCode < 1 || parsedCode > MAX_VERSION_CODE -> "Build code must be between 1 and $MAX_VERSION_CODE."
            else -> null
        }

        val parsedMin = minSupportedInput.trim().toIntOrNull()
        val minSupportedError = when {
            parsedMin == null -> "Enter a whole number minimum build."
            parsedMin < 1 || parsedMin > MAX_VERSION_CODE -> "Minimum build must be between 1 and $MAX_VERSION_CODE."
            parsedCode != null && parsedMin > parsedCode -> "Minimum build cannot exceed the target build ($parsedCode)."
            else -> null
        }

        val cleanNotes = releaseNotesInput.trim()
        val releaseNotesError = when {
            cleanNotes.length > MAX_RELEASE_NOTES_LENGTH -> "Release notes must be $MAX_RELEASE_NOTES_LENGTH characters or fewer."
            else -> null
        }

        val cleanUrl = updateUrlInput.trim()
        val updateUrlError = when {
            cleanUrl.length > MAX_UPDATE_URL_LENGTH -> "Update URL must be $MAX_UPDATE_URL_LENGTH characters or fewer."
            !isValidUpdateUrl(cleanUrl) -> "Enter a valid https:// URL or leave blank."
            else -> null
        }

        val sanitized = if (
            versionNameError == null &&
            versionCodeError == null &&
            minSupportedError == null &&
            releaseNotesError == null &&
            updateUrlError == null &&
            parsedCode != null &&
            parsedMin != null
        ) {
            AppVersionPublishRequest(
                versionName = cleanName,
                versionCode = parsedCode,
                minSupportedVersionCode = parsedMin,
                releaseNotes = cleanNotes.ifBlank { DEFAULT_RELEASE_NOTES },
                updateUrl = cleanUrl,
                betaCountsAsLatest = betaCountsAsLatest
            )
        } else {
            null
        }

        return PublishValidationResult(
            versionNameError = versionNameError,
            versionCodeError = versionCodeError,
            minSupportedError = minSupportedError,
            releaseNotesError = releaseNotesError,
            updateUrlError = updateUrlError,
            sanitized = sanitized
        )
    }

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
        latestCode: Int,
        isBetaBuild: Boolean = BuildConfig.IS_BETA_BUILD,
        betaCountsAsLatest: Boolean = false
    ): AppVersionStatus {
        val latestIsBeta = latestName.contains("beta", ignoreCase = true)
        if (isBetaBuild) {
            if (betaCountsAsLatest) {
                return AppVersionStatus.UP_TO_DATE
            }
            if (!latestIsBeta) {
                return AppVersionStatus.OUTDATED
            }
        }
        val semCmp = compareSemanticNames(installedName, latestName)
        return when {
            latestCode > installedCode && installedCode > 0 -> AppVersionStatus.OUTDATED
            latestCode in 1 until installedCode -> AppVersionStatus.UP_TO_DATE
            semCmp < 0 -> AppVersionStatus.OUTDATED
            else -> AppVersionStatus.UP_TO_DATE
        }
    }

    internal fun parseRemotePayload(
        exists: Boolean,
        remoteVersionName: String?,
        remoteVersionCode: Int?,
        minSupportedVersionCode: Int?,
        releaseNotes: String?,
        updateUrl: String?,
        updatedBy: String?,
        betaCountsAsLatest: Boolean = false,
        installedName: String = BuildConfig.VERSION_NAME,
        installedCode: Int = BuildConfig.VERSION_CODE,
        isBetaBuild: Boolean = BuildConfig.IS_BETA_BUILD,
        checkedAtMs: Long = System.currentTimeMillis()
    ): AppVersionInfo {
        if (!exists) {
            return AppVersionInfo(
                installedVersionName = installedName,
                installedVersionCode = installedCode,
                latestVersionName = installedName,
                latestVersionCode = installedCode,
                betaCountsAsLatest = betaCountsAsLatest,
                status = AppVersionStatus.NOT_PUBLISHED,
                source = AppVersionSource.UNVERIFIED,
                checkedAtMs = checkedAtMs,
                errorMessage = "No cloud release has been published yet. Tap Retry once a release is published."
            )
        }

        val cleanName = remoteVersionName?.trim().orEmpty()
        val cleanCode = remoteVersionCode ?: 0
        if (cleanName.isEmpty() || cleanCode <= 0) {
            return AppVersionInfo(
                installedVersionName = installedName,
                installedVersionCode = installedCode,
                latestVersionName = installedName,
                latestVersionCode = installedCode,
                betaCountsAsLatest = betaCountsAsLatest,
                status = AppVersionStatus.ERROR,
                source = AppVersionSource.UNVERIFIED,
                checkedAtMs = checkedAtMs,
                errorMessage = "Cloud release data is incomplete. Tap Retry or ask the owner to republish."
            )
        }

        val safeMin = (minSupportedVersionCode ?: 1).coerceIn(1, cleanCode)
        val cleanNotes = releaseNotes?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_RELEASE_NOTES
        val rawUrl = updateUrl?.trim().orEmpty()
        val safeUrl = if (rawUrl.isNotEmpty() && isValidUpdateUrl(rawUrl)) rawUrl else ""
        val cleanAuthor = updatedBy?.trim().orEmpty()

        val status = evaluateStatus(
            installedName = installedName,
            installedCode = installedCode,
            latestName = cleanName,
            latestCode = cleanCode,
            isBetaBuild = isBetaBuild,
            betaCountsAsLatest = betaCountsAsLatest
        )

        return AppVersionInfo(
            installedVersionName = installedName,
            installedVersionCode = installedCode,
            latestVersionName = cleanName,
            latestVersionCode = cleanCode,
            minSupportedVersionCode = safeMin,
            releaseNotes = cleanNotes,
            updateUrl = safeUrl,
            betaCountsAsLatest = betaCountsAsLatest,
            updatedBy = cleanAuthor,
            status = status,
            source = AppVersionSource.REMOTE_FIRESTORE,
            checkedAtMs = checkedAtMs
        )
    }

    internal fun friendlyCloudErrorMessage(error: Throwable): String {
        val fsError = generateSequence(error) { it.cause }
            .firstOrNull { it is FirebaseFirestoreException } as? FirebaseFirestoreException
        return when (fsError?.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Cloud check unavailable. Check your internet connection and tap Retry."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Cloud check was blocked by server rules. Tap Retry in a moment."
            else ->
                "Unable to reach the cloud release service. Tap Retry to try again."
        }
    }

    suspend fun checkLatestVersion(
        db: FirebaseFirestore,
        installedName: String = BuildConfig.VERSION_NAME,
        installedCode: Int = BuildConfig.VERSION_CODE
    ): AppVersionInfo {
        val now = System.currentTimeMillis()
        return try {
            val snap = db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_VERSION)
                .get(Source.SERVER)
                .await()

            parseRemotePayload(
                exists = snap.exists(),
                remoteVersionName = snap.getString("latestVersionName"),
                remoteVersionCode = (snap.get("latestVersionCode") as? Number)?.toInt(),
                minSupportedVersionCode = (snap.get("minSupportedVersionCode") as? Number)?.toInt(),
                releaseNotes = snap.getString("releaseNotes"),
                updateUrl = snap.getString("updateUrl"),
                updatedBy = snap.getString("updatedBy"),
                betaCountsAsLatest = snap.getBoolean("betaCountsAsLatest") ?: false,
                installedName = installedName,
                installedCode = installedCode,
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
                status = AppVersionStatus.ERROR,
                source = AppVersionSource.UNVERIFIED,
                checkedAtMs = now,
                errorMessage = friendlyCloudErrorMessage(e)
            )
        }
    }

    suspend fun publishVersion(
        db: FirebaseFirestore,
        request: AppVersionPublishRequest,
        updatedByEmail: String,
        installedName: String = BuildConfig.VERSION_NAME,
        installedCode: Int = BuildConfig.VERSION_CODE
    ): Result<AppVersionInfo> {
        val validation = validatePublishForm(
            versionNameInput = request.versionName,
            versionCodeInput = request.versionCode.toString(),
            minSupportedInput = request.minSupportedVersionCode.toString(),
            releaseNotesInput = request.releaseNotes,
            updateUrlInput = request.updateUrl,
            betaCountsAsLatest = request.betaCountsAsLatest
        )
        val sanitized = validation.sanitized ?: return Result.failure(
            IllegalArgumentException(
                validation.versionNameError
                    ?: validation.versionCodeError
                    ?: validation.minSupportedError
                    ?: validation.releaseNotesError
                    ?: validation.updateUrlError
                    ?: "Invalid release details."
            )
        )

        val now = System.currentTimeMillis()
        val cleanAuthor = updatedByEmail.trim().lowercase()
        return try {
            val payload = hashMapOf<String, Any>(
                "latestVersionName" to sanitized.versionName,
                "latestVersionCode" to sanitized.versionCode,
                "minSupportedVersionCode" to sanitized.minSupportedVersionCode,
                "releaseNotes" to sanitized.releaseNotes,
                "updateUrl" to sanitized.updateUrl,
                "betaCountsAsLatest" to sanitized.betaCountsAsLatest,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanAuthor.isNotEmpty()) {
                payload["updatedBy"] = cleanAuthor
            }
            db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_VERSION)
                .set(payload)
                .await()

            val status = evaluateStatus(
                installedName = installedName,
                installedCode = installedCode,
                latestName = sanitized.versionName,
                latestCode = sanitized.versionCode,
                betaCountsAsLatest = sanitized.betaCountsAsLatest
            )
            Result.success(
                AppVersionInfo(
                    installedVersionName = installedName,
                    installedVersionCode = installedCode,
                    latestVersionName = sanitized.versionName,
                    latestVersionCode = sanitized.versionCode,
                    minSupportedVersionCode = sanitized.minSupportedVersionCode,
                    releaseNotes = sanitized.releaseNotes,
                    updateUrl = sanitized.updateUrl,
                    betaCountsAsLatest = sanitized.betaCountsAsLatest,
                    updatedBy = cleanAuthor,
                    status = status,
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

    fun openUpdateUrl(context: Context, rawUrl: String): Boolean {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isEmpty() || !isValidUpdateUrl(cleanUrl)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
