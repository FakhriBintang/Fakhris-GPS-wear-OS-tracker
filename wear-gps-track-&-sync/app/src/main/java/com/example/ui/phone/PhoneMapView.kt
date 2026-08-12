package com.example.ui.phone

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.TrackEntity
import com.example.data.db.TrackPointEntity
import com.example.data.model.ActivityType
import com.example.util.LocationUtils
import java.util.Locale

@Composable
fun PhoneMapView(
    track: TrackEntity?,
    points: List<TrackPointEntity>,
    modifier: Modifier = Modifier
) {
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    zoomScale = (zoomScale * zoom).coerceIn(0.5f, 5.0f)
                    panOffset += pan
                }
            }
            .testTag("phone_map_canvas_container")
    ) {
        // Map Canvas Renderer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // 1. Draw Map Grid Background & Coordinate Lines
            val gridSize = 60.dp.toPx() * zoomScale
            var x = (panOffset.x % gridSize)
            while (x < width) {
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(x, 0f),
                    end = Offset(x, height),
                    strokeWidth = 1f
                )
                x += gridSize
            }

            var y = (panOffset.y % gridSize)
            while (y < height) {
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1f
                )
                y += gridSize
            }

            if (points.isEmpty()) {
                return@Canvas
            }

            // Calculate track bounds for auto-centering
            var minLat = points.minOf { it.latitude }
            var maxLat = points.maxOf { it.latitude }
            var minLon = points.minOf { it.longitude }
            var maxLon = points.maxOf { it.longitude }

            if (minLat == maxLat) {
                minLat -= 0.001
                maxLat += 0.001
            }
            if (minLon == maxLon) {
                minLon -= 0.001
                maxLon += 0.001
            }

            val padding = 80.dp.toPx()
            val mapW = (width - padding * 2) * zoomScale
            val mapH = (height - padding * 2) * zoomScale

            fun latLonToOffset(lat: Double, lon: Double): Offset {
                val normX = ((lon - minLon) / (maxLon - minLon)).toFloat()
                val normY = (1.0f - ((lat - minLat) / (maxLat - minLat))).toFloat() // invert Y
                val px = padding + (normX * mapW) + panOffset.x
                val py = padding + (normY * mapH) + panOffset.y
                return Offset(px, py)
            }

            // 2. Draw Track Polyline
            val path = Path()
            val screenPoints = points.map { latLonToOffset(it.latitude, it.longitude) }

            if (screenPoints.isNotEmpty()) {
                path.moveTo(screenPoints[0].x, screenPoints[0].y)
                for (i in 1 until screenPoints.size) {
                    path.lineTo(screenPoints[i].x, screenPoints[i].y)
                }

                // Polyline Outer Glow
                drawPath(
                    path = path,
                    color = Color(0x6610B981),
                    style = Stroke(
                        width = 12.dp.toPx() * zoomScale.coerceAtMost(2f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Main Track Line
                drawPath(
                    path = path,
                    color = Color(0xFF10B981),
                    style = Stroke(
                        width = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // 3. Draw Waypoints Dots & Speed Highlights
                for (i in screenPoints.indices) {
                    val pt = screenPoints[i]
                    drawCircle(
                        color = Color(0xFF38BDF8),
                        radius = 3.dp.toPx() * zoomScale.coerceAtMost(1.5f),
                        center = pt
                    )
                }

                // Start Point (Green Halo)
                val startPt = screenPoints.first()
                drawCircle(color = Color(0xFF22C55E), radius = 10.dp.toPx(), center = startPt)
                drawCircle(color = Color.White, radius = 4.dp.toPx(), center = startPt)

                // End / Current Location Point (Red Pin Marker)
                val endPt = screenPoints.last()
                drawCircle(color = Color(0xFFEF4444), radius = 12.dp.toPx(), center = endPt)
                drawCircle(color = Color.White, radius = 5.dp.toPx(), center = endPt)
            }
        }

        // Map Control Floating Buttons (Zoom +, Zoom -, Reset)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1E293B),
                tonalElevation = 6.dp
            ) {
                IconButton(
                    onClick = { zoomScale = (zoomScale * 1.25f).coerceAtMost(5.0f) },
                    modifier = Modifier.testTag("zoom_in_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = CircleShape,
                color = Color(0xFF1E293B),
                tonalElevation = 6.dp
            ) {
                IconButton(
                    onClick = { zoomScale = (zoomScale / 1.25f).coerceAtLeast(0.5f) },
                    modifier = Modifier.testTag("zoom_out_button")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = CircleShape,
                color = Color(0xFF1E293B),
                tonalElevation = 6.dp
            ) {
                IconButton(
                    onClick = {
                        zoomScale = 1.0f
                        panOffset = Offset.Zero
                    },
                    modifier = Modifier.testTag("reset_map_button")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "Reset View", tint = Color(0xFF38BDF8))
                }
            }
        }

        // Map Legend / Scale Indicator Top Left
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xCC0F172A)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CompassCalibration,
                    contentDescription = null,
                    tint = Color(0xFF10B981),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "QGIS Vector Projection: WGS84 (EPSG:4326)",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Track Statistics Summary Card Bottom
        if (track != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xEE1E293B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(Color(0xFF10B981), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = track.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF334155)
                        ) {
                            Text(
                                text = track.activityType,
                                color = Color(0xFF38BDF8),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MapStatCol(
                            label = "Distance",
                            value = LocationUtils.formatDistance(track.totalDistanceMeters),
                            modifier = Modifier.weight(1f)
                        )
                        MapStatCol(
                            label = "Duration",
                            value = LocationUtils.formatDuration(track.durationSeconds),
                            modifier = Modifier.weight(1f)
                        )
                        MapStatCol(
                            label = "Avg Speed",
                            value = LocationUtils.formatSpeed(track.avgSpeedKmh),
                            modifier = Modifier.weight(1f)
                        )
                        MapStatCol(
                            label = "Points",
                            value = "${points.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapStatCol(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, color = Color(0xFF94A3B8), fontSize = 11.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
