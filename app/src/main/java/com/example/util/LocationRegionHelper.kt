package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.example.data.auth.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

enum class LocationPermissionState {
    GRANTED,
    SERVICES_DISABLED,
    NOT_REQUESTED,
    DENIED_CAN_RETRY,
    DENIED_PERMANENTLY
}

data class DetectedRegionResult(
    val countryCode: String,
    val provinceName: String? = null,
    val displayLocality: String? = null
)

object LocationRegionHelper {

    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun isDeviceLocationEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return try {
            LocationManagerCompat.isLocationEnabled(manager)
        } catch (_: Exception) {
            false
        }
    }

    fun evaluateLocationState(
        context: Context,
        wasPreviouslyRequested: Boolean
    ): LocationPermissionState {
        if (hasCoarseLocationPermission(context)) {
            return if (isDeviceLocationEnabled(context)) {
                LocationPermissionState.GRANTED
            } else {
                LocationPermissionState.SERVICES_DISABLED
            }
        }

        val activity = context.findActivity()
        val showRationale = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(
                it,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } ?: false

        return when {
            showRationale -> LocationPermissionState.DENIED_CAN_RETRY
            wasPreviouslyRequested -> LocationPermissionState.DENIED_PERMANENTLY
            else -> LocationPermissionState.NOT_REQUESTED
        }
    }

    fun openAppLocationSettings(context: Context): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openDeviceLocationSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun detectCurrentRegion(context: Context): DetectedRegionResult? {
        if (!hasCoarseLocationPermission(context) || !isDeviceLocationEnabled(context)) {
            return null
        }

        val location = getBestCoarseLocation(context) ?: return null
        val address = reverseGeocode(context, location.latitude, location.longitude) ?: return null
        return mapAddressToRegion(address.countryCode, address.adminArea, address.locality)
    }

    suspend fun getCurrentCoordinate(context: Context): Pair<Double, Double>? {
        if (!hasCoarseLocationPermission(context) || !isDeviceLocationEnabled(context)) {
            return null
        }
        val location = getBestCoarseLocation(context) ?: return null
        return location.latitude to location.longitude
    }

    fun mapAddressToRegion(
        isoCountryCode: String?,
        adminArea: String?,
        locality: String? = null
    ): DetectedRegionResult {
        val normalizedCountry = when (isoCountryCode?.trim()?.uppercase()) {
            "NL" -> "NL"
            "FR" -> "FR"
            "ES" -> "ES"
            "DE" -> "DE"
            "GB", "UK" -> "UK"
            else -> "INT"
        }

        val normalizedProvince = if (normalizedCountry == "NL") {
            mapDutchProvince(adminArea)
        } else {
            null
        }

        return DetectedRegionResult(
            countryCode = normalizedCountry,
            provinceName = normalizedProvince,
            displayLocality = locality?.takeIf { it.isNotBlank() }
        )
    }

    fun mapDutchProvince(adminArea: String?): String? {
        val raw = adminArea?.trim()?.lowercase() ?: return null
        return when {
            raw.contains("utrecht") -> "Utrecht"
            raw.contains("noord-holland") || raw.contains("north holland") -> "Noord-Holland"
            raw.contains("zuid-holland") || raw.contains("south holland") -> "Zuid-Holland"
            raw.contains("gelderland") -> "Gelderland"
            raw.contains("noord-brabant") || raw.contains("north brabant") -> "Noord-Brabant"
            raw.contains("groningen") -> "Groningen"
            raw.contains("overijssel") -> "Overijssel"
            raw.contains("limburg") -> "Limburg"
            else -> null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun getBestCoarseLocation(context: Context): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null

        val lastKnown = withContext(Dispatchers.IO) {
            listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                LocationManager.GPS_PROVIDER
            ).firstNotNullOfOrNull { provider ->
                try {
                    if (manager.isProviderEnabled(provider)) {
                        manager.getLastKnownLocation(provider)
                    } else {
                        null
                    }
                } catch (_: SecurityException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
        }
        if (lastKnown != null) return lastKnown

        val activeProvider = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER
        ).firstOrNull { provider ->
            try {
                manager.isProviderEnabled(provider)
            } catch (_: Exception) {
                false
            }
        } ?: return null

        return withTimeoutOrNull(4_000L) {
            suspendCancellableCoroutine { cont ->
                val cancellationSignal = CancellationSignal()
                cont.invokeOnCancellation { cancellationSignal.cancel() }
                try {
                    LocationManagerCompat.getCurrentLocation(
                        manager,
                        activeProvider,
                        cancellationSignal,
                        ContextCompat.getMainExecutor(context)
                    ) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                } catch (_: SecurityException) {
                    if (cont.isActive) cont.resume(null)
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            withTimeoutOrNull(3_000L) {
                suspendCancellableCoroutine { cont ->
                    try {
                        geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                            if (cont.isActive) cont.resume(addresses.firstOrNull())
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                try {
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
