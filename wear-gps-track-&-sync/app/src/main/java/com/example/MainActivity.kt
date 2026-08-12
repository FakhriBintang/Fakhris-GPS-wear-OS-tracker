package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.phone.PhoneExportScreen
import com.example.ui.phone.PhoneMapView
import com.example.ui.phone.PhoneSyncScreen
import com.example.ui.phone.PhoneTrackListScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppUiMode
import com.example.ui.viewmodel.CompanionTab
import com.example.ui.viewmodel.TrackViewModel
import com.example.ui.wear.WearOsView

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Permissions handled
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        checkLocationPermissions()

        setContent {
            MyApplicationTheme {
                val viewModel: TrackViewModel = viewModel()
                GpsTrackerMainApp(viewModel = viewModel)
            }
        }
    }

    private fun checkLocationPermissions() {
        val permissionsToRequest = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = permissionsToRequest.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}

@Composable
fun GpsTrackerMainApp(viewModel: TrackViewModel) {
    val appUiMode by viewModel.appUiMode.collectAsStateWithLifecycle()
    val companionTab by viewModel.companionTab.collectAsStateWithLifecycle()

    val currentActivity by viewModel.currentActivity.collectAsStateWithLifecycle()
    val isTracking by viewModel.isServiceTracking.collectAsStateWithLifecycle()
    val elapsedSeconds by viewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val pointsCount by viewModel.recordedPointsCount.collectAsStateWithLifecycle()
    val isAmbientAodMode by viewModel.isAmbientAodMode.collectAsStateWithLifecycle()

    val selectedTrack by viewModel.selectedTrack.collectAsStateWithLifecycle()
    val selectedTrackPoints by viewModel.selectedTrackPoints.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val exportedCode by viewModel.exportedCode.collectAsStateWithLifecycle()
    val exportFormat by viewModel.exportFormat.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFF020617),
        topBar = {
            // Mode Switcher Top Bar
            Surface(
                color = Color(0xFF0F172A),
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GPS Track & Sync",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1E293B)
                        ) {
                            Text(
                                text = "Wear OS 5 / Pixel Watch",
                                color = Color(0xFF38BDF8),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.padding(top = 8.dp))

                    // Mode Toggle: Wear OS Watch vs Smartphone Companion View
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SegmentedButton(
                            selected = appUiMode == AppUiMode.WEAR_OS_WATCH,
                            onClick = { viewModel.setAppUiMode(AppUiMode.WEAR_OS_WATCH) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = Color(0xFF10B981),
                                activeContentColor = Color.White,
                                inactiveContainerColor = Color(0xFF1E293B),
                                inactiveContentColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("mode_wear_os_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Watch, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wear OS Watch", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        SegmentedButton(
                            selected = appUiMode == AppUiMode.SMARTPHONE_COMPANION,
                            onClick = { viewModel.setAppUiMode(AppUiMode.SMARTPHONE_COMPANION) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = Color(0xFF38BDF8),
                                activeContentColor = Color.White,
                                inactiveContainerColor = Color(0xFF1E293B),
                                inactiveContentColor = Color.LightGray
                            ),
                            modifier = Modifier.testTag("mode_companion_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Phone Companion", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (appUiMode == AppUiMode.SMARTPHONE_COMPANION) {
                NavigationBar(
                    containerColor = Color(0xFF0F172A)
                ) {
                    NavigationBarItem(
                        selected = companionTab == CompanionTab.MAP_VIEW,
                        onClick = { viewModel.setCompanionTab(CompanionTab.MAP_VIEW) },
                        icon = { Icon(Icons.Default.Map, contentDescription = "Map View") },
                        label = { Text("Map View") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF10B981),
                            selectedTextColor = Color(0xFF10B981),
                            unselectedIconColor = Color(0xFF64748B),
                            unselectedTextColor = Color(0xFF64748B),
                            indicatorColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.testTag("tab_map_view")
                    )

                    NavigationBarItem(
                        selected = companionTab == CompanionTab.TRACKS_LIBRARY,
                        onClick = { viewModel.setCompanionTab(CompanionTab.TRACKS_LIBRARY) },
                        icon = { Icon(Icons.Default.Storage, contentDescription = "Tracks") },
                        label = { Text("Tracks (${allTracks.size})") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF10B981),
                            selectedTextColor = Color(0xFF10B981),
                            unselectedIconColor = Color(0xFF64748B),
                            unselectedTextColor = Color(0xFF64748B),
                            indicatorColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.testTag("tab_tracks_library")
                    )

                    NavigationBarItem(
                        selected = companionTab == CompanionTab.QGIS_EXPORTER,
                        onClick = { viewModel.setCompanionTab(CompanionTab.QGIS_EXPORTER) },
                        icon = { Icon(Icons.Default.Download, contentDescription = "QGIS Export") },
                        label = { Text("QGIS Export") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF10B981),
                            selectedTextColor = Color(0xFF10B981),
                            unselectedIconColor = Color(0xFF64748B),
                            unselectedTextColor = Color(0xFF64748B),
                            indicatorColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.testTag("tab_qgis_export")
                    )

                    NavigationBarItem(
                        selected = companionTab == CompanionTab.WEAR_SYNC,
                        onClick = { viewModel.setCompanionTab(CompanionTab.WEAR_SYNC) },
                        icon = { Icon(Icons.Default.Sync, contentDescription = "Bluetooth Sync") },
                        label = { Text("Wear Sync") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFF10B981),
                            selectedTextColor = Color(0xFF10B981),
                            unselectedIconColor = Color(0xFF64748B),
                            unselectedTextColor = Color(0xFF64748B),
                            indicatorColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.testTag("tab_wear_sync")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (appUiMode) {
                AppUiMode.WEAR_OS_WATCH -> {
                    WearOsView(
                        selectedActivity = currentActivity,
                        isTracking = isTracking,
                        elapsedSeconds = elapsedSeconds,
                        pointsCount = pointsCount,
                        isAmbientAodMode = isAmbientAodMode,
                        onSelectActivity = { viewModel.setActivityPreset(it) },
                        onStartTracking = { viewModel.startGpsTracking() },
                        onStopTracking = { viewModel.stopGpsTracking() },
                        onAddPoint = { viewModel.addManualPoint() },
                        onToggleAmbient = { viewModel.toggleAmbientAodMode() }
                    )
                }

                AppUiMode.SMARTPHONE_COMPANION -> {
                    when (companionTab) {
                        CompanionTab.MAP_VIEW -> {
                            PhoneMapView(
                                track = selectedTrack,
                                points = selectedTrackPoints
                            )
                        }

                        CompanionTab.TRACKS_LIBRARY -> {
                            PhoneTrackListScreen(
                                tracks = allTracks,
                                selectedTrackId = selectedTrack?.id,
                                onSelectTrack = { viewModel.selectTrack(it) },
                                onSeedTrack = { viewModel.seedDemoTrack(it) },
                                onDeleteTrack = { viewModel.deleteSelectedTrack() },
                                onTriggerSync = { viewModel.triggerBluetoothSync() }
                            )
                        }

                        CompanionTab.QGIS_EXPORTER -> {
                            PhoneExportScreen(
                                selectedTrack = selectedTrack,
                                exportedCode = exportedCode,
                                currentFormat = exportFormat,
                                onFormatChange = { viewModel.setExportFormat(it) }
                            )
                        }

                        CompanionTab.WEAR_SYNC -> {
                            PhoneSyncScreen(
                                syncMessage = syncMessage,
                                onTriggerSync = { viewModel.triggerBluetoothSync() }
                            )
                        }
                    }
                }
            }
        }
    }
}
