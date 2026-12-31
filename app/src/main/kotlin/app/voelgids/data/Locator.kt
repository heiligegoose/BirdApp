package app.voelgids.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class Spot(val lat: Double, val lon: Double)

/** Where the phone is, from the phone itself: no internet and no Google service needed. */
open class Locator(private val context: Context) {
    private val manager = context.getSystemService<LocationManager>()

    open val isAllowed: Boolean
        get() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    /** A route needs the exact position: allowed, and with location switched on. */
    open val canRecord: Boolean
        get() = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
            manager != null && LocationManagerCompat.isLocationEnabled(manager)

    /** A fresh position, or null when it isn't allowed, is switched off, or takes longer than [waitMs]. */
    @SuppressLint("MissingPermission")
    open suspend fun current(waitMs: Long = 4000): Spot? {
        val manager = manager ?: return null
        if (!isAllowed) return null
        return try {
            val providers = manager.getProviders(true)
            val recent = providers.mapNotNull { manager.getLastKnownLocation(it) }
                .filter { System.currentTimeMillis() - it.time < 2 * 60_000 }.minByOrNull { it.accuracy }
            val found = recent ?: providers.firstOrNull { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER }
                ?.let { provider -> withTimeoutOrNull(waitMs) { ask(manager, provider) } }
            found?.let { Spot(it.latitude, it.longitude) }
        } catch (_: SecurityException) {
            null // allowed only roughly, or taken back a moment ago
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun ask(manager: LocationManager, provider: String): Location? = suspendCancellableCoroutine { waiting ->
        val stop = CancellationSignal()
        waiting.invokeOnCancellation { stop.cancel() }
        LocationManagerCompat.getCurrentLocation(manager, provider, stop, ContextCompat.getMainExecutor(context)) { waiting.resume(it) }
    }
}
