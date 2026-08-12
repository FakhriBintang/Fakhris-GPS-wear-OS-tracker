package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.db.TrackDatabase
import com.example.data.model.ActivityType
import com.example.data.repository.TrackRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

class GpsTrackingService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var repository: TrackRepository
    private var locationCallback: LocationCallback? = null

    // Tracking state
    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    private val _activeTrackId = MutableStateFlow<Long?>(null)
    val activeTrackId: StateFlow<Long?> = _activeTrackId.asStateFlow()

    private val _selectedActivity = MutableStateFlow(ActivityType.WALKING)
    val selectedActivity: StateFlow<ActivityType> = _selectedActivity.asStateFlow()

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _recordedPointsCount = MutableStateFlow(0)
    val recordedPointsCount: StateFlow<Int> = _recordedPointsCount.asStateFlow()

    private var timerJob: Job? = null
    private var simulationJob: Job? = null

    inner class LocalBinder : Binder() {
        fun getService(): GpsTrackingService = this@GpsTrackingService
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        val db = TrackDatabase.getInstance(this)
        repository = TrackRepository(db.trackDao())
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    fun startTracking(activityType: ActivityType) {
        if (_isTracking.value) return
        _selectedActivity.value = activityType

        val batteryLevel = getBatteryLevel()

        serviceScope.launch {
            val trackId = repository.createTrack(
                title = "${activityType.displayName} Track",
                activityType = activityType,
                batteryStart = batteryLevel
            )
            _activeTrackId.value = trackId
            _isTracking.value = true
            _elapsedSeconds.value = 0L
            _recordedPointsCount.value = 0

            startForegroundServiceNotification()
            requestLocationUpdates(activityType)
            startTimer()
        }
    }

    fun stopTracking() {
        if (!_isTracking.value) return

        val trackId = _activeTrackId.value
        val batteryLevel = getBatteryLevel()

        serviceScope.launch {
            if (trackId != null) {
                repository.stopTrack(trackId, batteryLevel)
            }
            _isTracking.value = false
            _activeTrackId.value = null

            timerJob?.cancel()
            simulationJob?.cancel()
            removeLocationUpdates()
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (_isTracking.value) {
                kotlinx.coroutines.delay(1000)
                _elapsedSeconds.value += 1
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestLocationUpdates(activityType: ActivityType) {
        val intervalMs = (activityType.updateIntervalSeconds * 1000).toLong()
        val minDistance = activityType.minDistanceMeters

        val priority = when (activityType) {
            ActivityType.CUSTOM_POWER_SAVE -> Priority.PRIORITY_BALANCED_POWER_ACCURACY
            else -> Priority.PRIORITY_HIGH_ACCURACY
        }

        val locationRequest = LocationRequest.Builder(priority, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs / 2)
            .setMinUpdateDistanceMeters(minDistance)
            .setWaitForAccurateLocation(false)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                    onNewLocationReceived(loc)
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                Looper.getMainLooper()
            )
        } catch (e: Exception) {
            // Fallback for emulator / non-GPS environment simulation
            startSimulatedGpsUpdates(activityType)
        }
    }

    private fun startSimulatedGpsUpdates(activityType: ActivityType) {
        simulationJob?.cancel()
        simulationJob = serviceScope.launch {
            var step = 0
            val startLat = 37.7749
            val startLon = -122.4194
            var currAlt = 25.0

            while (_isTracking.value) {
                val delayMs = (activityType.updateIntervalSeconds * 1000).toLong()
                kotlinx.coroutines.delay(delayMs)

                step++
                val deltaLat = (step * 0.0003) + (sin(step * 0.4) * 0.0001)
                val deltaLon = (step * 0.0004) + (cos(step * 0.4) * 0.0001)
                currAlt += 0.8

                val simLoc = Location("simulated_provider").apply {
                    latitude = startLat + deltaLat
                    longitude = startLon + deltaLon
                    altitude = currAlt
                    accuracy = 3.5f
                    speed = (activityType.defaultTargetSpeedKmh / 3.6).toFloat()
                    bearing = (step * 10f) % 360f
                    time = System.currentTimeMillis()
                }

                onNewLocationReceived(simLoc)
            }
        }
    }

    fun addSimulatedPointNow() {
        val trackId = _activeTrackId.value ?: return
        val currentLoc = _currentLocation.value
        val baseLat = currentLoc?.latitude ?: 37.7749
        val baseLon = currentLoc?.longitude ?: -122.4194
        val count = _recordedPointsCount.value + 1

        val newLat = baseLat + (count * 0.0002)
        val newLon = baseLon + (count * 0.0002)

        val loc = Location("user_simulation").apply {
            latitude = newLat
            longitude = newLon
            altitude = 30.0
            accuracy = 4.0f
            speed = 2.5f
            bearing = 45f
            time = System.currentTimeMillis()
        }
        onNewLocationReceived(loc)
    }

    private fun onNewLocationReceived(location: Location) {
        _currentLocation.value = location
        val trackId = _activeTrackId.value ?: return

        serviceScope.launch {
            repository.addTrackPoint(
                trackId = trackId,
                lat = location.latitude,
                lon = location.longitude,
                altitude = location.altitude,
                accuracy = location.accuracy,
                speedMps = location.speed,
                bearing = location.bearing,
                timestamp = location.time
            )
            _recordedPointsCount.value += 1
        }
    }

    private fun removeLocationUpdates() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
    }

    private fun getBatteryLevel(): Int {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        return bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "GPS Tracking Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Foreground GPS location tracking for Wear OS"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundServiceNotification() {
        val activityName = _selectedActivity.value.displayName
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("GPS Tracking Active")
            .setContentText("Recording $activityName route on Wear OS...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "wear_gps_channel"
        private const val NOTIFICATION_ID = 8801
    }
}
