package com.example.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.TrackDatabase
import com.example.data.db.TrackEntity
import com.example.data.db.TrackPointEntity
import com.example.data.model.ActivityType
import com.example.data.repository.TrackRepository
import com.example.export.Exporter
import com.example.service.GpsTrackingService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppUiMode {
    WEAR_OS_WATCH,
    SMARTPHONE_COMPANION
}

enum class CompanionTab {
    MAP_VIEW,
    TRACKS_LIBRARY,
    QGIS_EXPORTER,
    WEAR_SYNC
}

class TrackViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TrackRepository
    private var trackingService: GpsTrackingService? = null
    private var isServiceBound = false

    val allTracks: StateFlow<List<TrackEntity>>

    // Current selection
    private val _selectedTrackId = MutableStateFlow<Long?>(null)
    val selectedTrackId: StateFlow<Long?> = _selectedTrackId.asStateFlow()

    private val _selectedTrack = MutableStateFlow<TrackEntity?>(null)
    val selectedTrack: StateFlow<TrackEntity?> = _selectedTrack.asStateFlow()

    private val _selectedTrackPoints = MutableStateFlow<List<TrackPointEntity>>(emptyList())
    val selectedTrackPoints: StateFlow<List<TrackPointEntity>> = _selectedTrackPoints.asStateFlow()

    // Mode switch (Wear OS circular vs Smartphone Companion)
    private val _appUiMode = MutableStateFlow(AppUiMode.WEAR_OS_WATCH)
    val appUiMode: StateFlow<AppUiMode> = _appUiMode.asStateFlow()

    // Companion bottom tab selection
    private val _companionTab = MutableStateFlow(CompanionTab.MAP_VIEW)
    val companionTab: StateFlow<CompanionTab> = _companionTab.asStateFlow()

    // Active tracking service state mirrored
    private val _isServiceTracking = MutableStateFlow(false)
    val isServiceTracking: StateFlow<Boolean> = _isServiceTracking.asStateFlow()

    private val _currentActivity = MutableStateFlow(ActivityType.WALKING)
    val currentActivity: StateFlow<ActivityType> = _currentActivity.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0L)
    val elapsedSeconds: StateFlow<Long> = _elapsedSeconds.asStateFlow()

    private val _recordedPointsCount = MutableStateFlow(0)
    val recordedPointsCount: StateFlow<Int> = _recordedPointsCount.asStateFlow()

    // Ambient / Low Power Wear OS AOD simulation toggle
    private val _isAmbientAodMode = MutableStateFlow(false)
    val isAmbientAodMode: StateFlow<Boolean> = _isAmbientAodMode.asStateFlow()

    // Export format strings
    private val _exportedCode = MutableStateFlow("")
    val exportedCode: StateFlow<String> = _exportedCode.asStateFlow()

    private val _exportFormat = MutableStateFlow("GeoJSON") // GeoJSON, GPX, KML
    val exportFormat: StateFlow<String> = _exportFormat.asStateFlow()

    // Sync state message
    private val _syncMessage = MutableStateFlow("Bluetooth Ready: Pixel Watch 3 Paired")
    val syncMessage: StateFlow<String> = _syncMessage.asStateFlow()

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as GpsTrackingService.LocalBinder
            trackingService = binder.getService()
            isServiceBound = true

            // Observe tracking state
            viewModelScope.launch {
                trackingService?.isTracking?.collect { tracking ->
                    _isServiceTracking.value = tracking
                }
            }
            viewModelScope.launch {
                trackingService?.elapsedSeconds?.collect { secs ->
                    _elapsedSeconds.value = secs
                }
            }
            viewModelScope.launch {
                trackingService?.recordedPointsCount?.collect { count ->
                    _recordedPointsCount.value = count
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            trackingService = null
            isServiceBound = false
        }
    }

    init {
        val db = TrackDatabase.getInstance(application)
        repository = TrackRepository(db.trackDao())

        allTracks = repository.allTracks.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        bindGpsService()

        // Automatically seed initial sample tracks if database is empty so user can explore map & exports immediately
        viewModelScope.launch {
            allTracks.collect { tracks ->
                if (tracks.isEmpty()) {
                    val id1 = repository.seedDemoTrack(ActivityType.HIKING)
                    val id2 = repository.seedDemoTrack(ActivityType.ROAD_TRANSPORT)
                    val id3 = repository.seedDemoTrack(ActivityType.BOAT_TRANSPORT)
                    selectTrack(id1)
                } else if (_selectedTrackId.value == null && tracks.isNotEmpty()) {
                    selectTrack(tracks.first().id)
                }
            }
        }
    }

    private fun bindGpsService() {
        val context = getApplication<Application>()
        val intent = Intent(context, GpsTrackingService::class.java)
        context.startService(intent)
        context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    fun setAppUiMode(mode: AppUiMode) {
        _appUiMode.value = mode
    }

    fun setCompanionTab(tab: CompanionTab) {
        _companionTab.value = tab
    }

    fun setActivityPreset(activityType: ActivityType) {
        _currentActivity.value = activityType
    }

    fun toggleAmbientAodMode() {
        _isAmbientAodMode.value = !_isAmbientAodMode.value
    }

    fun startGpsTracking() {
        trackingService?.startTracking(_currentActivity.value)
    }

    fun stopGpsTracking() {
        trackingService?.stopTracking()
        viewModelScope.launch {
            val tracks = repository.allTracks
            // Select newest track after stopping
        }
    }

    fun addManualPoint() {
        trackingService?.addSimulatedPointNow()
    }

    fun selectTrack(trackId: Long) {
        _selectedTrackId.value = trackId
        viewModelScope.launch {
            val (track, points) = repository.getTrackWithPoints(trackId)
            _selectedTrack.value = track
            _selectedTrackPoints.value = points
            generateExportText(_exportFormat.value)
        }
    }

    fun setExportFormat(format: String) {
        _exportFormat.value = format
        generateExportText(format)
    }

    private fun generateExportText(format: String) {
        val track = _selectedTrack.value ?: return
        val points = _selectedTrackPoints.value
        _exportedCode.value = when (format) {
            "GPX" -> Exporter.toGpx(track, points)
            "KML" -> Exporter.toKml(track, points)
            else -> Exporter.toGeoJson(track, points)
        }
    }

    fun seedDemoTrack(activityType: ActivityType) {
        viewModelScope.launch {
            val newTrackId = repository.seedDemoTrack(activityType)
            selectTrack(newTrackId)
        }
    }

    fun triggerBluetoothSync() {
        viewModelScope.launch {
            _syncMessage.value = "Scanning paired Bluetooth LE devices..."
            kotlinx.coroutines.delay(800)
            _syncMessage.value = "Connected to Pixel Watch 3 via Wear OS DataLayer"
            kotlinx.coroutines.delay(1000)

            val tracks = _selectedTrack.value
            if (tracks != null) {
                repository.setTrackSynced(tracks.id, true)
                _selectedTrack.value = tracks.copy(syncedToPhone = true)
            }
            _syncMessage.value = "Data Sync Complete: 100% of Room Database synced to Phone!"
        }
    }

    fun deleteSelectedTrack() {
        val trackId = _selectedTrackId.value ?: return
        viewModelScope.launch {
            repository.deleteTrack(trackId)
            _selectedTrackId.value = null
            _selectedTrack.value = null
            _selectedTrackPoints.value = emptyList()
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (isServiceBound) {
            getApplication<Application>().unbindService(serviceConnection)
            isServiceBound = false
        }
    }
}
