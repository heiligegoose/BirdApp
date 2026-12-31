package app.voelgids

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import app.voelgids.core.RoutePoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps recording the route while the phone is in a pocket. Android shows a notification for as long as it runs. */
class TripService : Service(), LocationListener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tripId: Long? = null
    private var listening = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
            ServiceCompat.startForeground(this, 1, notification(), type)
            listen()
        } catch (e: RuntimeException) {
            // Android may refuse this from the background. The trip stays open, and recording goes on once the app is opened.
            Log.w("TripService", "could not record the route", e)
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            tripId = store.activeTripId()
            if (tripId == null) stopSelf()
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun listen() {
        if (listening) return
        val manager = getSystemService<LocationManager>() ?: return
        val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).firstOrNull { it in manager.allProviders } ?: return
        manager.requestLocationUpdates(provider, 5000L, 5f, this, Looper.getMainLooper())
        listening = true
    }

    override fun onLocationChanged(location: Location) {
        val id = tripId ?: return
        scope.launch { store.addRoutePoint(id, RoutePoint(location.latitude, location.longitude, location.time, location.accuracy)) }
    }

    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit
    @Deprecated("Only called on old versions of Android") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    override fun onDestroy() {
        getSystemService<LocationManager>()?.removeUpdates(this)
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService<NotificationManager>()?.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.trip_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_trip).setContentTitle(getString(R.string.trip_recording))
            .setContentText(getString(R.string.trip_notification)).setContentIntent(open).setOngoing(true).setSilent(true).build()
    }

    companion object {
        private const val CHANNEL = "trip"

        /** Starts recording if the phone's position may be used. Safe to call when it is already running. */
        fun start(context: Context) {
            val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!allowed) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, TripService::class.java))
            } catch (e: IllegalStateException) {
                // the app went to the background just now; recording starts when it comes back
                Log.w("TripService", "could not start recording", e)
            }
        }

        fun stop(context: Context) { context.stopService(Intent(context, TripService::class.java)) }
    }
}
