package com.example.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class GpsReading(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Double,
    val heading: Double,
    val accuracyMeters: Float,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Defensive hardware location tracker verifying runtime location grants before touching
 * Fused Location Provider or Android LocationManager.
 */
class LocationTracker(context: Context) {
    private val appContext = context.applicationContext
    private val fusedClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager: LocationManager? =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun trackLiveLocation(intervalMs: Long = 5000L): Flow<GpsReading> = callbackFlow {
        if (!hasLocationPermission()) {
            close()
            return@callbackFlow
        }

        fun emitLocation(loc: Location) {
            val speed = if (loc.hasSpeed()) (loc.speed * 3.6).toDouble() else 0.0
            trySend(
                GpsReading(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    speedKmh = speed.coerceAtLeast(0.0),
                    heading = if (loc.hasBearing()) loc.bearing.toDouble() else 0.0,
                    accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else 8f,
                    timestampMs = if (loc.time > 0L) loc.time else System.currentTimeMillis(),
                ),
            )
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis((intervalMs / 2L).coerceAtLeast(2000L))
            .setWaitForAccurateLocation(false)
            .build()

        val fusedCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let(::emitLocation)
            }
        }

        runCatching {
            fusedClient.lastLocation.addOnSuccessListener { it?.let(::emitLocation) }
            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
        }

        val nativeListener = object : LocationListener {
            override fun onLocationChanged(loc: Location) = emitLocation(loc)
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        runCatching {
            locationManager?.let { lm ->
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let(::emitLocation)
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        intervalMs,
                        5f,
                        nativeListener,
                        Looper.getMainLooper(),
                    )
                }
            }
        }

        awaitClose {
            runCatching { fusedClient.removeLocationUpdates(fusedCallback) }
            runCatching { locationManager?.removeUpdates(nativeListener) }
        }
    }
}
