package com.example.ui.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hiking
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sailing
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ActivityType
import com.example.util.LocationUtils

@Composable
fun WearOsView(
    selectedActivity: ActivityType,
    isTracking: Boolean,
    elapsedSeconds: Long,
    pointsCount: Int,
    isAmbientAodMode: Boolean,
    onSelectActivity: (ActivityType) -> Unit,
    onStartTracking: () -> Unit,
    onStopTracking: () -> Unit,
    onAddPoint: () -> Unit,
    onToggleAmbient: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isBezelFrameEnabled by remember { mutableStateOf(true) }

    val backgroundColor = if (isAmbientAodMode) Color.Black else Color(0xFF0F172A)
    val contentColor = if (isAmbientAodMode) Color.White else Color.White
    val accentColor = if (isAmbientAodMode) Color.LightGray else Color(selectedActivity.accentColor)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF020617)),
        contentAlignment = Alignment.Center
    ) {
        // Outer Container (Optionally wrapped in a Pixel Watch Circular Bezel)
        Box(
            modifier = Modifier
                .size(if (isBezelFrameEnabled) 360.dp else 400.dp)
                .clip(CircleShape)
                .background(backgroundColor)
                .border(
                    width = if (isBezelFrameEnabled) 14.dp else 0.dp,
                    color = if (isBezelFrameEnabled) Color(0xFF1E293B) else Color.Transparent,
                    shape = CircleShape
                )
                .padding(if (isBezelFrameEnabled) 20.dp else 12.dp)
                .testTag("wear_os_watch_face")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Watch Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GpsFixed,
                            contentDescription = "GPS Signal",
                            tint = if (isAmbientAodMode) Color.Gray else Color(0xFF10B981),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "GPS LOCK",
                            color = if (isAmbientAodMode) Color.Gray else Color(0xFF10B981),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isAmbientAodMode) Color.DarkGray else Color(0xFF1E293B)
                    ) {
                        Text(
                            text = "Pixel Watch 3",
                            color = Color.LightGray,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Battery",
                            tint = if (isAmbientAodMode) Color.Gray else Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "92%",
                            color = contentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Middle Content
                if (isTracking) {
                    // Active GPS Recording Screen
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = "Recording",
                                tint = if (isAmbientAodMode) Color.White else Color(0xFFEF4444),
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = selectedActivity.displayName.uppercase(),
                                color = accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = LocationUtils.formatDuration(elapsedSeconds),
                            color = contentColor,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            WearStatBox(
                                label = "INTERVAL",
                                value = "${selectedActivity.updateIntervalSeconds}s",
                                isAod = isAmbientAodMode
                            )
                            WearStatBox(
                                label = "WAYPOINTS",
                                value = "$pointsCount",
                                isAod = isAmbientAodMode
                            )
                            WearStatBox(
                                label = "BATTERY/HR",
                                value = "~${LocationUtils.estimatePixelWatchBatteryDrainPerHour(selectedActivity)}%",
                                isAod = isAmbientAodMode
                            )
                        }
                    }

                    // Recording Action Buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onAddPoint,
                            modifier = Modifier
                                .background(Color(0xFF334155), CircleShape)
                                .size(40.dp)
                                .testTag("wear_add_point_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GpsFixed,
                                contentDescription = "Add Point",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Button(
                            onClick = onStopTracking,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAmbientAodMode) Color.White else Color(0xFFEF4444)
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(56.dp)
                                .testTag("wear_stop_tracking_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop Tracking",
                                tint = if (isAmbientAodMode) Color.Black else Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                } else {
                    // Preset Selection & Idle Screen
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "Select GPS Preset",
                            color = contentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(ActivityType.values()) { activity ->
                                val isSelected = activity == selectedActivity
                                WearActivityCard(
                                    activity = activity,
                                    isSelected = isSelected,
                                    isAod = isAmbientAodMode,
                                    onClick = { onSelectActivity(activity) }
                                )
                            }
                        }
                    }

                    // Start Tracking Big Action Button
                    Button(
                        onClick = onStartTracking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isAmbientAodMode) Color.White else Color(selectedActivity.accentColor)
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .padding(bottom = 6.dp)
                            .testTag("wear_start_tracking_button"),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Start",
                                tint = if (isAmbientAodMode) Color.Black else Color.White
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "START TRACKING",
                                color = if (isAmbientAodMode) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Top Control Overlay for Wear OS simulation adjustments
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xDD1E293B)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleAmbient,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isAmbientAodMode) Color(0xFF38BDF8) else Color.White
                    ),
                    modifier = Modifier
                        .height(28.dp)
                        .testTag("wear_aod_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = "AOD Mode",
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isAmbientAodMode) "AOD: ON" else "AOD Preview",
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = { isBezelFrameEnabled = !isBezelFrameEnabled },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Watch,
                        contentDescription = "Bezel Frame",
                        modifier = Modifier.size(12.dp),
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isBezelFrameEnabled) "Bezel On" else "Full Frame",
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun WearStatBox(label: String, value: String, isAod: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = if (isAod) Color.Gray else Color(0xFF94A3B8),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WearActivityCard(
    activity: ActivityType,
    isSelected: Boolean,
    isAod: Boolean,
    onClick: () -> Unit
) {
    val icon: ImageVector = when (activity) {
        ActivityType.WALKING -> Icons.Default.DirectionsWalk
        ActivityType.HIKING -> Icons.Default.Hiking
        ActivityType.ROAD_TRANSPORT -> Icons.Default.DirectionsCar
        ActivityType.BOAT_TRANSPORT -> Icons.Default.Sailing
        ActivityType.CUSTOM_POWER_SAVE -> Icons.Default.BatterySaver
    }

    val cardBg = when {
        isAod && isSelected -> Color.DarkGray
        isSelected -> Color(0xFF1E293B)
        else -> Color(0xFF0F172A)
    }

    val borderStroke = if (isSelected && !isAod) {
        Color(activity.accentColor)
    } else Color.Transparent

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(1.5.dp, borderStroke, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = activity.displayName,
                tint = if (isAod) Color.White else Color(activity.accentColor),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.displayName,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${activity.updateIntervalSeconds}s interval • ${activity.minDistanceMeters.toInt()}m min",
                    color = if (isAod) Color.Gray else Color(0xFF94A3B8),
                    fontSize = 9.sp
                )
            }
        }
    }
}
