package com.alpher.phototime.ui.location

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectedTrackMathTest {

    @Test
    fun twoNodeQuadControlUsesBoundedPerpendicularOffset() {
        val cShort = computeTwoNodeQuadControl(0f, 0f, 100f, 0f, maxOffsetPx = 68f)
        assertEquals(50f, cShort.cx, 1e-3f)
        assertEquals(24f, cShort.cy, 1e-3f)

        val cLong = computeTwoNodeQuadControl(0f, 0f, 1000f, 0f, maxOffsetPx = 68f)
        assertEquals(500f, cLong.cx, 1e-3f)
        assertEquals(68f, cLong.cy, 1e-3f)
    }

    @Test
    fun catmullRomClampsHandlesToPreventOvershootLoops() {
        // Huge segment before short segment (p0=-500, p1=0, p2=20, p3=500): raw handle would exceed segment length
        val seg = computeCatmullRomSegment(
            p0x = -500f,
            p0y = 0f,
            p1x = 0f,
            p1y = 0f,
            p2x = 20f,
            p2y = 0f,
            p3x = 500f,
            p3y = 40f
        )
        val segLen = hypot((seg.p2x - seg.p1x).toDouble(), (seg.p2y - seg.p1y).toDouble()).toFloat()
        val handle1 = hypot((seg.c1x - seg.p1x).toDouble(), (seg.c1y - seg.p1y).toDouble()).toFloat()
        val handle2 = hypot((seg.c2x - seg.p2x).toDouble(), (seg.c2y - seg.p2y).toDouble()).toFloat()
        assertTrue(handle1 <= segLen * 0.4f + 1e-3f)
        assertTrue(handle2 <= segLen * 0.4f + 1e-3f)
    }

    @Test
    fun collapseCoincidentPointsDeduplicatesAndPreservesEndpoint() {
        val xs = floatArrayOf(10f, 10.5f, 100f, 200f, 200.8f)
        val ys = floatArrayOf(10f, 10.2f, 100f, 200f, 200.4f)
        val outX = ArrayList<Float>()
        val outY = ArrayList<Float>()
        collapseCoincidentTrackPoints(xs, ys, coincidentPx = 4f, outX = outX, outY = outY)
        assertEquals(listOf(10f, 100f, 200.8f), outX)
        assertEquals(listOf(10f, 100f, 200.4f), outY)
    }

    @Test
    fun smoothTrailRunCurvesTwoAndMultiPointLegsThroughStops() {
        val a = com.amap.api.maps.model.LatLng(31.2300, 121.4700)
        val b = com.amap.api.maps.model.LatLng(31.2400, 121.4800)
        val c = com.amap.api.maps.model.LatLng(31.2350, 121.4950)
        val (twoPts, twoW) = smoothTrailRun(listOf(a, b), listOf(100.0), subdivisionsPerLeg = 10)
        assertEquals(11, twoPts.size)
        assertEquals(10, twoW.size)
        assertEquals(100.0, twoW.sum(), 1e-6)
        assertEquals(a, twoPts.first())
        assertEquals(b, twoPts.last())

        val (triPts, triW) = smoothTrailRun(listOf(a, b, c), listOf(60.0, 40.0), subdivisionsPerLeg = 8)
        assertEquals(17, triPts.size)
        assertEquals(16, triW.size)
        assertEquals(100.0, triW.sum(), 1e-6)
        assertEquals(a, triPts.first())
        assertEquals(b, triPts[8])
        assertEquals(c, triPts.last())
    }

    @Test
    fun smoothTrailRunDoesNotAliasInputListsWhenCollapsed() {
        val rawPts = mutableListOf(
            com.amap.api.maps.model.LatLng(31.2300000, 121.4700000),
            com.amap.api.maps.model.LatLng(31.2300001, 121.4700001)
        )
        val rawW = mutableListOf(25.0)
        val (smoothPts, smoothW) = smoothTrailRun(rawPts, rawW, subdivisionsPerLeg = 10)
        rawPts.clear()
        rawW.clear()
        assertEquals(2, smoothPts.size)
        assertEquals(1, smoothW.size)
    }
}
