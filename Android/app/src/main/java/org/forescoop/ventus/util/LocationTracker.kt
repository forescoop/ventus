package org.forescoop.ventus.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.tasks.await

class LocationTracker(private val context: Context) {
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Location? {
        if (!hasPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) && !hasPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)) return null
        request(Priority.PRIORITY_BALANCED_POWER_ACCURACY)?.let { return it }
        if (hasPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)) {
            request(Priority.PRIORITY_HIGH_ACCURACY)?.let { return it }
        }
        return runCatching { withTimeoutOrNull(5_000) { fusedLocationClient.lastLocation.await() } }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    private suspend fun request(priority: Int): Location? = runCatching {
        withTimeoutOrNull(15_000) {
            val source = com.google.android.gms.tasks.CancellationTokenSource()
            try {
                fusedLocationClient.getCurrentLocation(priority, source.token).await()
            } finally {
                source.cancel()
            }
        }
    }.getOrNull()

    private fun hasPermission(permission: String): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED

    suspend fun placeName(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        val address = withTimeoutOrNull(8_000) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<Address?> { continuation ->
                    geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) { continuation.resume(addresses.firstOrNull()) }
                        override fun onError(errorMessage: String?) { continuation.resume(null) }
                    })
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    runCatching { geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull() }.getOrNull()
                }
            }
        } ?: return null
        return listOf(address.locality, address.subAdminArea, address.adminArea, address.featureName)
            .firstOrNull { !it.isNullOrBlank() }
    }
}
