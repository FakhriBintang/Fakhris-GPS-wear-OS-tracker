package com.example.export

import com.example.data.db.TrackEntity
import com.example.data.db.TrackPointEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Exporter {

    private val iso8601Format: SimpleDateFormat
        get() {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf
        }

    /**
     * Generates standard RFC 7946 GeoJSON FeatureCollection.
     * Ideal for QGIS vector layer import and GeoPandas (`gpd.read_file('track.geojson')`).
     */
    fun toGeoJson(track: TrackEntity, points: List<TrackPointEntity>): String {
        val sb = StringBuilder()
        val isoTime = iso8601Format.format(Date(track.startTimeMillis))

        sb.append("{\n")
        sb.append("  \"type\": \"FeatureCollection\",\n")
        sb.append("  \"properties\": {\n")
        sb.append("    \"title\": \"${escapeJson(track.title)}\",\n")
        sb.append("    \"activityType\": \"${track.activityType}\",\n")
        sb.append("    \"startTime\": \"$isoTime\",\n")
        sb.append("    \"totalDistanceMeters\": ${String.format(Locale.US, "%.2f", track.totalDistanceMeters)},\n")
        sb.append("    \"durationSeconds\": ${track.durationSeconds},\n")
        sb.append("    \"avgSpeedKmh\": ${String.format(Locale.US, "%.2f", track.avgSpeedKmh)},\n")
        sb.append("    \"maxSpeedKmh\": ${String.format(Locale.US, "%.2f", track.maxSpeedKmh)},\n")
        sb.append("    \"batteryDrainPercent\": ${track.batteryStartPercent - track.batteryEndPercent}\n")
        sb.append("  },\n")
        sb.append("  \"features\": [\n")

        // 1. LineString feature representing the full track line
        sb.append("    {\n")
        sb.append("      \"type\": \"Feature\",\n")
        sb.append("      \"properties\": {\n")
        sb.append("        \"name\": \"${escapeJson(track.title)} Route Line\",\n")
        sb.append("        \"stroke\": \"#10B981\",\n")
        sb.append("        \"stroke-width\": 3.5\n")
        sb.append("      },\n")
        sb.append("      \"geometry\": {\n")
        sb.append("        \"type\": \"LineString\",\n")
        sb.append("        \"coordinates\": [\n")

        val coordStrings = points.map { p ->
            "          [${String.format(Locale.US, "%.6f", p.longitude)}, ${String.format(Locale.US, "%.6f", p.latitude)}, ${String.format(Locale.US, "%.1f", p.altitudeMeters)}]"
        }
        sb.append(coordStrings.joinToString(",\n"))

        sb.append("\n        ]\n")
        sb.append("      }\n")
        sb.append("    }")

        // 2. Individual Point features with timestamp and speed properties for high-resolution GIS analysis
        if (points.isNotEmpty()) {
            sb.append(",\n")
            val pointFeatures = points.mapIndexed { idx, p ->
                val pTime = iso8601Format.format(Date(p.timestampMillis))
                val speedKmh = p.speedMps * 3.6
                """
    {
      "type": "Feature",
      "properties": {
        "index": $idx,
        "timestamp": "$pTime",
        "altitude": ${String.format(Locale.US, "%.1f", p.altitudeMeters)},
        "speedKmh": ${String.format(Locale.US, "%.2f", speedKmh)},
        "accuracyMeters": ${String.format(Locale.US, "%.1f", p.accuracyMeters)}
      },
      "geometry": {
        "type": "Point",
        "coordinates": [${String.format(Locale.US, "%.6f", p.longitude)}, ${String.format(Locale.US, "%.6f", p.latitude)}, ${String.format(Locale.US, "%.1f", p.altitudeMeters)}]
      }
    }""".trimIndent()
            }
            sb.append(pointFeatures.joinToString(",\n"))
        }

        sb.append("\n  ]\n")
        sb.append("}\n")

        return sb.toString()
    }

    /**
     * Generates standard GPX 1.1 XML vector track file.
     */
    fun toGpx(track: TrackEntity, points: List<TrackPointEntity>): String {
        val sb = StringBuilder()
        val isoTime = iso8601Format.format(Date(track.startTimeMillis))

        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"Wear OS GPS Tracker\"\n")
        sb.append("     xmlns=\"http://www.topografix.com/GPX/1/1\"\n")
        sb.append("     xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n")
        sb.append("     xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd\">\n")

        sb.append("  <metadata>\n")
        sb.append("    <name>${escapeXml(track.title)}</name>\n")
        sb.append("    <desc>Recorded on Wear OS (${track.activityType})</desc>\n")
        sb.append("    <time>$isoTime</time>\n")
        sb.append("  </metadata>\n")

        sb.append("  <trk>\n")
        sb.append("    <name>${escapeXml(track.title)}</name>\n")
        sb.append("    <type>${track.activityType}</type>\n")
        sb.append("    <trkseg>\n")

        for (p in points) {
            val pTime = iso8601Format.format(Date(p.timestampMillis))
            sb.append("      <trkpt lat=\"${String.format(Locale.US, "%.6f", p.latitude)}\" lon=\"${String.format(Locale.US, "%.6f", p.longitude)}\">\n")
            sb.append("        <ele>${String.format(Locale.US, "%.1f", p.altitudeMeters)}</ele>\n")
            sb.append("        <time>$pTime</time>\n")
            sb.append("      </trkpt>\n")
        }

        sb.append("    </trkseg>\n")
        sb.append("  </trk>\n")
        sb.append("</gpx>\n")

        return sb.toString()
    }

    /**
     * Generates Google Earth / GIS KML vector format.
     */
    fun toKml(track: TrackEntity, points: List<TrackPointEntity>): String {
        val sb = StringBuilder()

        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<kml xmlns=\"http://www.opengis.net/kml/2.2\">\n")
        sb.append("  <Document>\n")
        sb.append("    <name>${escapeXml(track.title)}</name>\n")
        sb.append("    <description>Activity: ${track.activityType}, Distance: ${String.format(Locale.US, "%.2f", track.totalDistanceMeters / 1000.0)} km</description>\n")

        sb.append("    <Style id=\"trackStyle\">\n")
        sb.append("      <LineStyle>\n")
        sb.append("        <color>ff00b910</color>\n")
        sb.append("        <width>4</width>\n")
        sb.append("      </LineStyle>\n")
        sb.append("    </Style>\n")

        sb.append("    <Placemark>\n")
        sb.append("      <name>${escapeXml(track.title)} Track</name>\n")
        sb.append("      <styleUrl>#trackStyle</styleUrl>\n")
        sb.append("      <LineString>\n")
        sb.append("        <extrude>1</extrude>\n")
        sb.append("        <tessellate>1</tessellate>\n")
        sb.append("        <coordinates>\n")

        val coords = points.map { p ->
            "          ${String.format(Locale.US, "%.6f", p.longitude)},${String.format(Locale.US, "%.6f", p.latitude)},${String.format(Locale.US, "%.1f", p.altitudeMeters)}"
        }
        sb.append(coords.joinToString("\n"))

        sb.append("\n        </coordinates>\n")
        sb.append("      </LineString>\n")
        sb.append("    </Placemark>\n")
        sb.append("  </Document>\n")
        sb.append("</kml>\n")

        return sb.toString()
    }

    private fun escapeJson(input: String): String {
        return input.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    private fun escapeXml(input: String): String {
        return input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
