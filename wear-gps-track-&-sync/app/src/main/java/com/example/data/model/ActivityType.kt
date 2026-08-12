package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class ActivityType(
    val displayName: String,
    val updateIntervalSeconds: Int,
    val minDistanceMeters: Float,
    val iconName: String,
    val description: String,
    val accentColor: Long,
    val defaultTargetSpeedKmh: Double
) {
    WALKING(
        displayName = "Walking",
        updateIntervalSeconds = 5,
        minDistanceMeters = 3f,
        iconName = "DirectionsWalk",
        description = "High resolution for footpaths (5s, 3m filter)",
        accentColor = 0xFF10B981, // Emerald Green
        defaultTargetSpeedKmh = 5.0
    ),
    HIKING(
        displayName = "Hiking",
        updateIntervalSeconds = 12,
        minDistanceMeters = 8f,
        iconName = "Hiking",
        description = "Power-balanced for long trails (12s, 8m filter)",
        accentColor = 0xFFF59E0B, // Amber
        defaultTargetSpeedKmh = 4.0
    ),
    ROAD_TRANSPORT(
        displayName = "Road Vehicle",
        updateIntervalSeconds = 2,
        minDistanceMeters = 15f,
        iconName = "DirectionsCar",
        description = "High frequency for driving/cycling (2s, 15m filter)",
        accentColor = 0xFF3B82F6, // Blue
        defaultTargetSpeedKmh = 60.0
    ),
    BOAT_TRANSPORT(
        displayName = "Boat Transport",
        updateIntervalSeconds = 10,
        minDistanceMeters = 20f,
        iconName = "Sailing",
        description = "Marine navigational tracking (10s, 20m filter)",
        accentColor = 0xFF06B6D4, // Cyan
        defaultTargetSpeedKmh = 25.0
    ),
    CUSTOM_POWER_SAVE(
        displayName = "Extreme Battery Save",
        updateIntervalSeconds = 30,
        minDistanceMeters = 30f,
        iconName = "BatterySaver",
        description = "Max battery efficiency for Pixel Watch 2/3 (30s batch)",
        accentColor = 0xFF8B5CF6, // Purple
        defaultTargetSpeedKmh = 10.0
    )
}
