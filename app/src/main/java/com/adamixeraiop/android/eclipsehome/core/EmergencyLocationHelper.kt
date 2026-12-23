package com.adamixeraiop.android.eclipsehome.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class CapturedLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val isLiveFix: Boolean
)

enum class LocationPermissionLevel {
    DENIED,
    FOREGROUND_ONLY,
    ALWAYS_ALLOWED
}

object EmergencyLocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        if (!hasLocationPermission(context)) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun resolveLocationPermissionLevel(context: Context): LocationPermissionLevel {
        if (!hasLocationPermission(context)) return LocationPermissionLevel.DENIED
        return if (hasBackgroundLocationPermission(context)) {
            LocationPermissionLevel.ALWAYS_ALLOWED
        } else {
            LocationPermissionLevel.FOREGROUND_ONLY
        }
    }

    fun resolveBackgroundOptionLabel(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val label = runCatching {
                context.packageManager.backgroundPermissionOptionLabel?.toString()?.trim()
            }.getOrNull()
            if (!label.isNullOrBlank()) return label
        }
        return "Allow all the time"
    }

    fun openAppLocationSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): CapturedLocation? {
        if (!hasLocationPermission(context)) return null
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        val currentFix = withTimeoutOrNull(8_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc -> cont.resume(loc) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }
        if (currentFix != null) {
            return CapturedLocation(
                latitude = currentFix.latitude,
                longitude = currentFix.longitude,
                accuracyMeters = currentFix.accuracy.toDouble(),
                isLiveFix = true
            )
        }

        val lastFused = withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                fusedClient.lastLocation
                    .addOnSuccessListener { loc -> cont.resume(loc) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }
        if (lastFused != null) {
            return CapturedLocation(
                latitude = lastFused.latitude,
                longitude = lastFused.longitude,
                accuracyMeters = lastFused.accuracy.toDouble(),
                isLiveFix = false
            )
        }

        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (provider in providers) {
            val loc = try {
                lm?.getLastKnownLocation(provider)
            } catch (_: Exception) {
                null
            }
            if (loc != null) {
                return CapturedLocation(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = loc.accuracy.toDouble(),
                    isLiveFix = false
                )
            }
        }
        return null
    }

    fun buildSosSmsBody(
        senderName: String,
        location: CapturedLocation?,
        customNote: String
    ): String {
        val noteLine = if (customNote.isNotBlank()) "Note: $customNote\n" else ""
        return if (location != null) {
            val lat = String.format(Locale.US, "%.6f", location.latitude)
            val lng = String.format(Locale.US, "%.6f", location.longitude)
            "EMERGENCY SOS from $senderName (EclipseHome).\n" +
                "${noteLine}" +
                "Location: $lat, $lng (±${location.accuracyMeters.toInt()}m)\n" +
                "Map: https://maps.google.com/?q=$lat,$lng"
        } else {
            "EMERGENCY SOS from $senderName (EclipseHome).\n" +
                "${noteLine}" +
                "GPS coordinates unavailable — please contact me immediately."
        }
    }

    fun launchOfflineSmsIntent(
        context: Context,
        adminPhones: List<String>,
        smsBody: String
    ): Boolean {
        val cleanPhones = adminPhones
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val recipients = cleanPhones.joinToString(",")
        val uri = Uri.parse("smsto:${Uri.encode(recipients)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", smsBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
