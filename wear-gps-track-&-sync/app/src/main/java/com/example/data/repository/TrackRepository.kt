package com.example.data.repository

import com.example.data.db.TrackDao
import com.example.data.db.TrackEntity
import com.example.data.db.TrackPointEntity
import com.example.data.model.ActivityType
import kotlinx.coroutines.flow.Flow
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class TrackRepository(private val trackDao: TrackDao) {

    val allTracks: Flow<List<TrackEntity>> = trackDao.getAllTracks()

    fun getTrackById(trackId: Long): Flow<TrackEntity?> = trackDao.getTrackById(trackId)

    fun getPointsForTrack(trackId: Long): Flow<List<TrackPointEntity>> =
        trackDao.getPointsForTrack(trackId)

    suspend fun createTrack(
        title: String,
        activityType: ActivityType,
        batteryStart: Int
    ): Long {
        val track = TrackEntity(
            title = title,
            activityType = activityType.name,
            startTimeMillis = System.currentTimeMillis(),
            batteryStartPercent = batteryStart,
            batteryEndPercent = batteryStart
        )
        return trackDao.insertTrack(track)
    }

    suspend fun addTrackPoint(
        trackId: Long,
        lat: Double,
        lon: Double,
        altitude: Double,
        accuracy: Float,
        speedMps: Float,
        bearing: Float,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val point = TrackPointEntity(
            trackId = trackId,
            timestampMillis = timestamp,
            latitude = lat,
            longitude = lon,
            altitudeMeters = altitude,
            accuracyMeters = accuracy,
            speedMps = speedMps,
            bearingDegrees = bearing
        )
        trackDao.insertTrackPoint(point)

        // Update track metadata statistics
        val currentPoints = trackDao.getPointsForTrackDirect(trackId)
        val track = trackDao.getTrackByIdDirect(trackId) ?: return

        var totalDistance = 0.0
        var maxSpeed = 0.0
        var totalSpeed = 0.0

        for (i in 0 until currentPoints.size) {
            val p = currentPoints[i]
            val speedKmh = p.speedMps * 3.6
            if (speedKmh > maxSpeed) maxSpeed = speedKmh
            totalSpeed += speedKmh

            if (i > 0) {
                val prev = currentPoints[i - 1]
                totalDistance += calculateDistanceMeters(
                    prev.latitude, prev.longitude,
                    p.latitude, p.longitude
                )
            }
        }

        val pointCount = currentPoints.size
        val avgSpeed = if (pointCount > 0) totalSpeed / pointCount else 0.0
        val durationSec = if (pointCount > 1) {
            (currentPoints.last().timestampMillis - currentPoints.first().timestampMillis) / 1000
        } else 0L

        trackDao.updateTrack(
            track.copy(
                totalDistanceMeters = totalDistance,
                pointCount = pointCount,
                durationSeconds = durationSec,
                avgSpeedKmh = avgSpeed,
                maxSpeedKmh = maxSpeed
            )
        )
    }

    suspend fun stopTrack(trackId: Long, batteryEnd: Int) {
        val track = trackDao.getTrackByIdDirect(trackId) ?: return
        val currentPoints = trackDao.getPointsForTrackDirect(trackId)
        val endTime = System.currentTimeMillis()
        val durationSec = if (currentPoints.isNotEmpty()) {
            (endTime - track.startTimeMillis) / 1000
        } else 0L

        trackDao.updateTrack(
            track.copy(
                endTimeMillis = endTime,
                durationSeconds = durationSec,
                batteryEndPercent = batteryEnd
            )
        )
    }

    suspend fun deleteTrack(trackId: Long) {
        trackDao.deleteTrackById(trackId)
    }

    suspend fun setTrackSynced(trackId: Long, synced: Boolean) {
        trackDao.updateSyncStatus(trackId, synced)
    }

    suspend fun getTrackWithPoints(trackId: Long): Pair<TrackEntity?, List<TrackPointEntity>> {
        val track = trackDao.getTrackByIdDirect(trackId)
        val points = if (track != null) trackDao.getPointsForTrackDirect(trackId) else emptyList()
        return Pair(track, points)
    }

    // Generate realistic simulated movement tracks (Hiking, Vehicle, Boat, Walk)
    suspend fun seedDemoTrack(activityType: ActivityType): Long {
        val startTime = System.currentTimeMillis() - 3600_000
        val title = when (activityType) {
            ActivityType.WALKING -> "Sunset Park Walk"
            ActivityType.HIKING -> "Alpine Summit Trail"
            ActivityType.ROAD_TRANSPORT -> "Coastal Highway Drive"
            ActivityType.BOAT_TRANSPORT -> "Harbor Sail Cruise"
            ActivityType.CUSTOM_POWER_SAVE -> "Power Save Test Track"
        }

        val track = TrackEntity(
            title = title,
            activityType = activityType.name,
            startTimeMillis = startTime,
            endTimeMillis = startTime + 3600_000,
            batteryStartPercent = 95,
            batteryEndPercent = 88,
            syncedToPhone = false,
            notes = "Recorded on Wear OS Pixel Watch preset: ${activityType.displayName}"
        )

        val trackId = trackDao.insertTrack(track)

        // Seed coordinate points along a realistic path around a base coordinate (e.g. San Francisco Bay / Boulder Ridge)
        val baseLat = when (activityType) {
            ActivityType.BOAT_TRANSPORT -> 37.8080
            ActivityType.HIKING -> 39.9800
            else -> 37.7749
        }
        val baseLon = when (activityType) {
            ActivityType.BOAT_TRANSPORT -> -122.4100
            ActivityType.HIKING -> -105.2700
            else -> -122.4194
        }

        val pointList = mutableListOf<TrackPointEntity>()
        val numPoints = 25
        val intervalMs = 120_000L // 2 min intervals

        var currLat = baseLat
        var currLon = baseLon
        var currAlt = 50.0

        for (i in 0 until numPoints) {
            val deltaLat = (i * 0.0008) + (sin(i * 0.5) * 0.0003)
            val deltaLon = (i * 0.0012) + (cos(i * 0.5) * 0.0003)
            currLat = baseLat + deltaLat
            currLon = baseLon + deltaLon
            currAlt += if (activityType == ActivityType.HIKING) 12.0 else 0.5

            val speedMps = (activityType.defaultTargetSpeedKmh / 3.6).toFloat()

            pointList.add(
                TrackPointEntity(
                    trackId = trackId,
                    timestampMillis = startTime + (i * intervalMs),
                    latitude = currLat,
                    longitude = currLon,
                    altitudeMeters = currAlt,
                    accuracyMeters = 4.2f,
                    speedMps = speedMps,
                    bearingDegrees = (45f + i * 5) % 360f
                )
            )
        }

        trackDao.insertTrackPoints(pointList)

        // Calculate statistics
        var dist = 0.0
        for (i in 1 until pointList.size) {
            dist += calculateDistanceMeters(
                pointList[i - 1].latitude, pointList[i - 1].longitude,
                pointList[i].latitude, pointList[i].longitude
            )
        }

        trackDao.updateTrack(
            track.copy(
                totalDistanceMeters = dist,
                pointCount = pointList.size,
                durationSeconds = 3600L,
                avgSpeedKmh = activityType.defaultTargetSpeedKmh,
                maxSpeedKmh = activityType.defaultTargetSpeedKmh * 1.25
            )
        )

        return trackId
    }

    private fun calculateDistanceMeters(
        lat1: Double, lon1: Double,
        lat2: Double, lon2: Double
    ): Double {
        val r = 6371000.0 // Earth radius in meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
