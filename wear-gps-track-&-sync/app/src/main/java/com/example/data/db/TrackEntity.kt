package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val activityType: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long = 0L,
    val totalDistanceMeters: Double = 0.0,
    val durationSeconds: Long = 0L,
    val avgSpeedKmh: Double = 0.0,
    val maxSpeedKmh: Double = 0.0,
    val pointCount: Int = 0,
    val batteryStartPercent: Int = 100,
    val batteryEndPercent: Int = 100,
    val syncedToPhone: Boolean = false,
    val notes: String = ""
)
