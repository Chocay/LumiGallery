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

    @Test
    fun sliceSmoothTrackByMetersInterpolatesEndpointsCleanly() {
        val a = com.amap.api.maps.model.LatLng(31.2300, 121.4700)
        val b = com.amap.api.maps.model.LatLng(31.2400, 121.4700)
        val cum = doubleArrayOf(0.0, 1000.0)
        val out = ArrayList<com.amap.api.maps.model.LatLng>()
        sliceSmoothTrackByMeters(listOf(a, b), cum, 250.0, 750.0, out)
        assertEquals(2, out.size)
        assertEquals(31.2325, out[0].latitude, 1e-6)
        assertEquals(31.2375, out[1].latitude, 1e-6)
    }

    @Test
    fun buildChevronTriangleOrientsTipForwardAlongTangent() {
        val tri = ArrayList<com.amap.api.maps.model.LatLng>(3)
        // 切线指向正北 (tx=0, ty=1)
        buildChevronTriangleLatLngs(31.2300, 121.4700, tx = 0.0, ty = 1.0, armMeters = 10.0, cosLat = 0.85, out = tri)
        assertEquals(3, tri.size)
        // 尖端纬度应大于左右两翼纬度
        assertTrue(tri[1].latitude > tri[0].latitude)
        assertTrue(tri[1].latitude > tri[2].latitude)
    }

    @Test
    fun markerHitBoxIncludesBottomTimeCapsuleOfUnifiedCard() {
        // 整体卡片：48px 高缩略图 + 下方骑跨胶囊总高 66px、宽 56px，居中于 (100, 100)
        val box = MarkerHitBox(
            key = "photo.jpg",
            screenX = 100f,
            screenY = 100f,
            zIndex = 2f,
            order = 0,
            widthPx = 56f,
            heightPx = 66f,
            anchorY = 0.5f
        )
        // 点击缩略图区域命中
        assertEquals("photo.jpg", pickTopmostMarkerKey(listOf(box), tapX = 100f, tapY = 85f, allowSlop = false))
        // 点击下方时间胶囊区域（y=128 在 100+33=133 内）同样命中
        assertEquals("photo.jpg", pickTopmostMarkerKey(listOf(box), tapX = 124f, tapY = 128f, allowSlop = false))
        // 卡片范围外不命中
        assertEquals(null, pickTopmostMarkerKey(listOf(box), tapX = 100f, tapY = 140f, allowSlop = false))
    }

    @Test
    fun teardropPinLiftGlidesHighEnoughAboveFingerDuringDrag() {
        val idleTop = teardropPinLiftDp(floatPhase = 1f, dragProgress = 0f)
        val mid = teardropPinLiftDp(floatPhase = 1f, dragProgress = 0.5f)
        val fullDrag = teardropPinLiftDp(floatPhase = 1f, dragProgress = 1f)
        assertEquals(-6f, idleTop, 1e-4f)
        assertEquals(-22f, mid, 1e-4f)
        assertEquals(-38f, fullDrag, 1e-4f)
        assertTrue(fullDrag < -30f)
    }
}
