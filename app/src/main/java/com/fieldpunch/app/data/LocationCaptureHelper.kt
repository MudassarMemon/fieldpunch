package com.fieldpunch.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

const val CAMERA_PERMISSION: String = Manifest.permission.CAMERA

val LOCATION_PERMISSIONS: Array<String> = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

const val GPS_RATIONALE_MESSAGE: String = "Adds GPS to photo stamps. Stays on this device."

const val GPS_LOCATION_BUTTON_UNAVAILABLE_MESSAGE: String =
    "GPS unavailable. Photos still save without location."

fun usesSystemLocationButton(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= 37

enum class GpsPermissionState {
    OFF,
    RATIONALE_NEEDED,
    PERMANENTLY_DENIED,
    GRANTED,
}

sealed interface GpsUiState {
    data object Off : GpsUiState
    data object RationaleNeeded : GpsUiState
    data object PermanentlyDenied : GpsUiState
    data object Fetching : GpsUiState
    data class Ready(val latitude: Double, val longitude: Double) : GpsUiState
    data object Unavailable : GpsUiState
}

enum class GpsChipAction {
    SHOW_RATIONALE,
    OPEN_SETTINGS,
    REFRESH_LOCATION,
}

fun resolveGpsPermissionState(
    hasFine: Boolean,
    hasCoarse: Boolean,
    shouldShowRationale: Boolean,
    hasRequestedBefore: Boolean,
    deniedAfterRationale: Boolean = false,
): GpsPermissionState {
    if (hasFine || hasCoarse) return GpsPermissionState.GRANTED
    if (deniedAfterRationale) return GpsPermissionState.PERMANENTLY_DENIED
    if (shouldShowRationale) return GpsPermissionState.RATIONALE_NEEDED
    if (hasRequestedBefore) return GpsPermissionState.PERMANENTLY_DENIED
    return GpsPermissionState.OFF
}

fun resolveGpsUiState(
    permissionState: GpsPermissionState,
    isFetching: Boolean,
    latitude: Double?,
    longitude: Double?,
): GpsUiState = when (permissionState) {
    GpsPermissionState.OFF -> GpsUiState.Off
    GpsPermissionState.RATIONALE_NEEDED -> GpsUiState.RationaleNeeded
    GpsPermissionState.PERMANENTLY_DENIED -> GpsUiState.PermanentlyDenied
    GpsPermissionState.GRANTED -> when {
        latitude != null && longitude != null -> GpsUiState.Ready(latitude, longitude)
        isFetching -> GpsUiState.Fetching
        else -> GpsUiState.Unavailable
    }
}

fun gpsChipActionFor(state: GpsUiState): GpsChipAction = when (state) {
    GpsUiState.Off, GpsUiState.RationaleNeeded -> GpsChipAction.SHOW_RATIONALE
    GpsUiState.PermanentlyDenied -> GpsChipAction.OPEN_SETTINGS
    GpsUiState.Fetching, is GpsUiState.Ready, GpsUiState.Unavailable -> GpsChipAction.REFRESH_LOCATION
}

fun gpsChipLabel(state: GpsUiState): String = when (state) {
    GpsUiState.Off, GpsUiState.RationaleNeeded -> "GPS Off · Tap to enable"
    GpsUiState.PermanentlyDenied -> "GPS Denied · Open settings"
    GpsUiState.Fetching -> "GPS Locating…"
    is GpsUiState.Ready -> String.format(Locale.US, "GPS %.5f, %.5f", state.latitude, state.longitude)
    GpsUiState.Unavailable -> "GPS Unavailable · Retry"
}

fun isCameraPermanentlyDenied(
    hasCamera: Boolean,
    shouldShowRationale: Boolean,
    hasRequestedCamera: Boolean,
): Boolean = !hasCamera && hasRequestedCamera && !shouldShowRationale

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, CAMERA_PERMISSION) == PackageManager.PERMISSION_GRANTED

fun hasFineLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun hasCoarseLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun hasAnyLocationPermission(context: Context): Boolean =
    hasFineLocationPermission(context) || hasCoarseLocationPermission(context)

fun shouldShowLocationRationale(context: Context): Boolean {
    val activity = context.findActivity() ?: return false
    return ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
}

fun shouldShowCameraRationale(context: Context): Boolean {
    val activity = context.findActivity() ?: return false
    return ActivityCompat.shouldShowRequestPermissionRationale(activity, CAMERA_PERMISSION)
}

fun openAppSettings(context: Context): Boolean = runCatching {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)

/**
 * Fetches a fresh location without Google Play Services using AndroidX [LocationManagerCompat]
 * and [LocationManager], falling back to the best recent [LocationManager.getLastKnownLocation]
 * across enabled providers.
 */
@SuppressLint("MissingPermission")
suspend fun fetchCurrentLocation(
    context: Context,
    timeoutMs: Long = 5_500L,
): Pair<Double, Double>? {
    val hasFine = hasFineLocationPermission(context)
    val hasCoarse = hasCoarseLocationPermission(context)
    if (!hasFine && !hasCoarse) return null

    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return null

    val candidateProviders = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
        }
        if (hasFine) {
            add(LocationManager.GPS_PROVIDER)
        }
        add(LocationManager.NETWORK_PROVIDER)
    }.distinct().filter { provider ->
        runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
    }

    val freshLocation: Location? = if (candidateProviders.isNotEmpty()) {
        val deferred = CompletableDeferred<Location?>()
        val signals = mutableListOf<CancellationSignal>()
        val remaining = AtomicInteger(candidateProviders.size)
        val executor = ContextCompat.getMainExecutor(context)

        try {
            withContext(Dispatchers.Main.immediate) {
                for (provider in candidateProviders) {
                    val signal = CancellationSignal()
                    signals.add(signal)
                    val started = runCatching {
                        LocationManagerCompat.getCurrentLocation(
                            locationManager,
                            provider,
                            signal,
                            executor,
                        ) { loc ->
                            if (loc != null) {
                                deferred.complete(loc)
                            } else if (remaining.decrementAndGet() <= 0) {
                                deferred.complete(null)
                            }
                        }
                        true
                    }.getOrDefault(false)
                    if (!started && remaining.decrementAndGet() <= 0) {
                        deferred.complete(null)
                    }
                }
            }
            withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            signals.forEach { signal -> runCatching { signal.cancel() } }
        }
    } else {
        null
    }

    val resolved = freshLocation ?: bestLastKnownLocation(locationManager, hasFine)
    return resolved?.let { it.latitude to it.longitude }
}

@SuppressLint("MissingPermission")
private fun bestLastKnownLocation(locationManager: LocationManager, hasFine: Boolean): Location? {
    val providers = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
        }
        if (hasFine) {
            add(LocationManager.GPS_PROVIDER)
        }
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
        runCatching { addAll(locationManager.getProviders(true)) }
    }.distinct()

    var best: Location? = null
    for (provider in providers) {
        val enabled = provider == LocationManager.PASSIVE_PROVIDER ||
            runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
        if (!enabled) continue
        val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull() ?: continue
        best = pickBetterLocation(best, loc)
    }
    return best
}

internal fun pickBetterLocation(currentBest: Location?, candidate: Location): Location {
    if (currentBest == null) return candidate
    val timeDelta = candidate.time - currentBest.time
    val isSignificantlyNewer = timeDelta > 2 * 60 * 1000L
    val isSignificantlyOlder = timeDelta < -2 * 60 * 1000L
    if (isSignificantlyNewer) return candidate
    if (isSignificantlyOlder) return currentBest
    val isMoreAccurate = candidate.hasAccuracy() &&
        (!currentBest.hasAccuracy() || candidate.accuracy < currentBest.accuracy)
    return if (isMoreAccurate || (timeDelta > 0 && candidate.accuracy <= currentBest.accuracy)) {
        candidate
    } else {
        currentBest
    }
}
