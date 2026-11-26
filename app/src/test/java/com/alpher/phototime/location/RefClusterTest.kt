package com.alpher.phototime.location

import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.ui.location.clusterCellMetersForScale
import com.alpher.phototime.ui.location.clusterRefs
import com.alpher.phototime.ui.location.trailBrokenDpForZoom
import com.alpher.phototime.ui.location.trailSolidDpForZoom
import com.alpher.phototime.ui.location.trailStopDpForZoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 参考照片在地图上的合并。
 *
 * 同一个地点拍几十张时，一个点画一个缩略图只会互相盖住 —— 用户看到的是一片花，
 * 既数不清有几张，也点不开想要的那一张。合并成「一个针 + 张数角标」之后，
 * 密集区域至少能看出密度，也不影响稀疏区域一张一个。
 */
class RefClusterTest {

    private fun ref(key: String, lat: Double, lon: Double) = GpsEvidence.RefPoint(
        key = key,
        wgs = GeoPoint(lat, lon),
        title = "参考照片",
        snippet = ""
    )

    @Test
    fun 同一小片区域合并成一个点() {
        // 相差 1e-6°（约 0.1 米）：一定落在同一格，不受网格边界影响
        val refs = listOf(
            ref("a", 31.230000, 121.470000),
            ref("b", 31.230001, 121.470001),
            ref("c", 31.230002, 121.470002)
        )
        val c = clusterRefs(refs)
        assertEquals(1, c.size)
        assertEquals(3, c.single().refs.size)
    }

    @Test
    fun 隔得远的不合并() {
        // 纬度差 0.002° 约 222 米，跨了十几格
        val refs = listOf(
            ref("a", 31.2300, 121.4700),
            ref("b", 31.2320, 121.4700)
        )
        assertEquals(2, clusterRefs(refs).size)
    }

    @Test
    fun 用格子里第一张的坐标当针位() {
        val refs = listOf(
            ref("first", 31.23001, 121.47001),
            ref("second", 31.23002, 121.47002)
        )
        val c = clusterRefs(refs).single()
        assertEquals("first", c.refs.first().key)
        assertEquals(31.23001, c.wgs.lat, 1e-9)
    }

    @Test
    fun 空列表返回空() {
        assertTrue(clusterRefs(emptyList()).isEmpty())
    }

    @Test
    fun 合并后每张都还在() {
        val refs = (0 until 7).map { ref("k$it", 31.2300 + it * 1e-6, 121.4700) }
        val all = clusterRefs(refs).flatMap { it.refs }
        assertEquals(7, all.size)
        assertEquals(refs.map { it.key }.toSet(), all.map { it.key }.toSet())
    }

    @Test
    fun 放大到8米参考比例时拆分拐点缩略图() {
        val markerPx = 144
        // 远景（缩略图约覆盖 50 米）：保持 30 米网格
        assertEquals(30.0, clusterCellMetersForScale(50f / markerPx, markerPx), 1e-6)
        // 缩略图约为 8 米比例（如 max zoom）时，网格自动细化到 6 米，相距 10~20 米的折点会各自显露
        val fineCell = clusterCellMetersForScale(8f / markerPx, markerPx)
        assertEquals(6.0, fineCell, 1e-6)
        val bendRefs = listOf(
            ref("p1", 31.23000, 121.47000),
            ref("p2", 31.23011, 121.47000) // ~12.2 米，30m 时合并、放大到 8m 比例后拆开
        )
        assertEquals(1, clusterRefs(bendRefs, cellMeters = 30.0).size)
        assertEquals(2, clusterRefs(bendRefs, cellMeters = fineCell).size)
    }

    @Test
    fun 足迹点大小随地图缩放平滑递增并封顶() {
        assertEquals(14, trailStopDpForZoom(4f))
        assertEquals(14, trailStopDpForZoom(6f))
        val midLow = trailStopDpForZoom(8f)
        val midHigh = trailStopDpForZoom(11f)
        assertTrue(midLow in 16..20)
        assertTrue(midHigh in 22..26)
        assertTrue(midHigh > midLow)
        assertEquals(28, trailStopDpForZoom(14f))
        assertEquals(28, trailStopDpForZoom(19f))
    }

    @Test
    fun 足迹虚实线宽随地图缩放变粗并封顶() {
        assertEquals(4.5f, trailBrokenDpForZoom(5f), 1e-4f)
        assertEquals(4.5f, trailBrokenDpForZoom(6f), 1e-4f)
        assertTrue(trailBrokenDpForZoom(10f) > 4.5f)
        assertTrue(trailBrokenDpForZoom(10f) < 7.5f)
        assertEquals(7.5f, trailBrokenDpForZoom(14f), 1e-4f)
        assertEquals(7.5f, trailBrokenDpForZoom(19f), 1e-4f)

        assertEquals(4.0f, trailSolidDpForZoom(6f), 1e-4f)
        assertEquals(6.5f, trailSolidDpForZoom(14f), 1e-4f)
        assertEquals(6.5f, trailSolidDpForZoom(19f), 1e-4f)
    }
}
