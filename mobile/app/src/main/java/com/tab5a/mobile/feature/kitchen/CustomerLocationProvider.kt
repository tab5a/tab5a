package com.tab5a.mobile.feature.kitchen

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads the customer's current location for delivery quotes.
 * Returns null when permission is missing, location is off, or no fix arrives within [TIMEOUT_MS].
 */
object CustomerLocationProvider {

    private const val TIMEOUT_MS = 6_000L

    /** The permission prompt is shown once per app session, the first time a kitchen page opens. */
    var permissionPromptShown: Boolean = false

    val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun hasPermission(context: Context): Boolean = permissions.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasFinePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked by hasPermission
    suspend fun currentLocation(context: Context): CustomerLocation? {
        if (!hasPermission(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)
        return try {
            // Prefer a fresh fix: the cached last location can be far from where the customer is now.
            // High accuracy turns GPS on; balanced only uses network location, which may never answer
            // (emulator, or a phone without Wi-Fi/cell location).
            val priority = if (hasFinePermission(context)) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }
            val fresh = withTimeoutOrNull(TIMEOUT_MS) {
                client.getCurrentLocation(priority, null).await()
            }
            val location = fresh ?: client.lastLocation.await()
            location?.let { CustomerLocation(it.latitude, it.longitude) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            null
        } catch (e: Exception) {
            null
        }
    }
}
