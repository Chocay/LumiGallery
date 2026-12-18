package com.chocay.lumigallery.ui.location

import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.model.GeoPoint
import com.amap.api.maps.model.LatLng
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailPerformanceTest {

    private fun stop(i: Int, lat: Double, lon: Double, count: Int = 1): TrailTrack.Stop {
        val photos = (1..count).map { k ->
            TrailTrack.Photo(
                key = "/p/${i}_$k.jpg",
                name = "${i}_$k.jpg",
                wgs = GeoPoint(lat, lon),
                time = LocalDateTime.of(2026, 6, 1, 10, 0).plusMinutes(i.toLong())
            )
        }
        return TrailTrack.Stop(
            wgs = GeoPoint(lat, lon),
            photos = photos
        )
    }

    @Test
    fun `clusterTrailStops keeps small trails unclustered and merges dense large trails`() {
        val small = (0 until 10).map { i -> stop(i, 39.9 + i * 0.0001, 116.4) }
        assertEquals(10, clusterTrailStops(small, cellMeters = 500.0).size)

        // 50 stops very close together -> merges down into far fewer cluster markers
        val dense = (0 until 50).map { i -> stop(i, 39.9 + i * 0.00005, 116.4, count = 2) }
        val clustered = clusterTrailStops(dense, cellMeters = 500.0)
        assertTrue(clustered.size < dense.size)
        assertEquals(100, clustered.sumOf { it.totalPhotos })
        assertTrue(clustered.any { it.isStart })
        assertTrue(clustered.any { it.isEnd })
    }

    @Test
    fun `decimateTrailPoints preserves endpoints and weight sum`() {
        val pts = listOf(
            LatLng(39.9000, 116.4000),
            LatLng(39.90001, 116.40001), // ~1.5m -> skipped
            LatLng(39.90002, 116.40002), // ~3m -> skipped
            LatLng(39.9050, 116.4000)    // ~555m -> kept as endpoint
        )
        val weights = listOf(1.0, 2.0, 7.0)
        val (decPts, decWeights) = decimateTrailPoints(pts, weights, minMeters = 25.0)
        assertEquals(2, decPts.size)
        assertEquals(1, decWeights.size)
        assertEquals(10.0, decWeights[0], 1e-6)
    }
}
