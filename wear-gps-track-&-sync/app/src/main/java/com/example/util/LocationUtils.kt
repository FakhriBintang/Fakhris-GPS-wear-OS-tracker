package com.example.util

import com.example.data.model.ActivityType
import java.util.Locale

object LocationUtils {

    fun formatDistance(meters: Double, useMiles: Boolean = false): String {
        return if (useMiles) {
            val miles = meters * 0.000621371
            if (miles < 0.1) {
                val feet = meters * 3.28084
                String.format(Locale.US, "%.0f ft", feet)
            } else {
                String.format(Locale.US, "%.2f mi", miles)
            }
        } else {
            val km = meters / 1000.0
            if (km < 0.1) {
                String.format(Locale.US, "%.0f m", meters)
            } else {
                String.format(Locale.US, "%.2f km", km)
            }
        }
    }

    fun formatSpeed(kmh: Double, activityType: ActivityType = ActivityType.WALKING): String {
        return when (activityType) {
            ActivityType.BOAT_TRANSPORT -> {
                val knots = kmh * 0.539957
                String.format(Locale.US, "%.1f kts", knots)
            }
            else -> {
                String.format(Locale.US, "%.1f km/h", kmh)
            }
        }
    }

    fun formatDuration(seconds: Long): String {
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun estimatePixelWatchBatteryDrainPerHour(activityType: ActivityType): Double {
        // Estimated % per hour on Pixel Watch 2/3 OLED with optimized duty cycling
        return when (activityType) {
            ActivityType.WALKING -> 4.5
            ActivityType.HIKING -> 2.8
            ActivityType.ROAD_TRANSPORT -> 6.0
            ActivityType.BOAT_TRANSPORT -> 3.2
            ActivityType.CUSTOM_POWER_SAVE -> 1.8
        }
    }
}
