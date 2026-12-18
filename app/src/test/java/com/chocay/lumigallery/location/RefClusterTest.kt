package com.chocay.lumigallery.location

import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.ui.location.clusterCellMetersForScale
import com.chocay.lumigallery.ui.location.clusterRefs
import com.chocay.lumigallery.ui.location.trailBrokenDpForZoom
import com.chocay.lumigallery.ui.location.trailSolidDpForZoom
import com.chocay.lumigallery.ui.location.trailStopDpForZoom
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

    @Test
    fun 放大过程缩略图簇单调拆分绝不先拆又合并() {
        // 相距约 14 米、原本跨越任意网格线的两点，在整个缩尺序列下必须单调合并→拆分
        val pA = ref("a", 31.230000, 121.470000)
        val pB = ref("b", 31.230126, 121.470000)
        val scales = listOf(120f / 144, 50f / 144, 24f / 144, 14f / 144, 8f / 144, 4f / 144)
        var prevCount = 0
        for (s in scales) {
            val r = com.chocay.lumigallery.ui.location.clusterCellMetersForScale(s, 144)
            val cnt = clusterRefs(listOf(pA, pB), cellMeters = r).size
            assertTrue("缩放 $s (半径=$r) 下簇数量 $cnt 不得小于前一级 $prevCount", cnt >= prevCount)
            prevCount = cnt
        }
        assertEquals(2, prevCount)
    }

    @Test
    fun 仅缩略图本体可点击时间胶囊与底部锚点不命中() {
        // 模拟 sizePx=100, pill+stem 额外高 50 => totalH=150, thumbHitAnchorY=1.5f
        val box = com.chocay.lumigallery.ui.location.MarkerHitBox(
            key = "k1",
            screenX = 200f,
            screenY = 300f,
            zIndex = 2f,
            order = 0,
            widthPx = 100f,
            heightPx = 100f,
            anchorY = 1.5f
        )
        // 缩略图内部中心 y=200 (top=150..bottom=250) 应命中
        assertEquals(
            "k1",
            com.chocay.lumigallery.ui.location.pickTopmostMarkerKey(listOf(box), 200f, 200f, allowSlop = false)
        )
        // 时间胶囊 y=268 与底部锚点 y=300 均不得命中
        assertEquals(
            null,
            com.chocay.lumigallery.ui.location.pickTopmostMarkerKey(listOf(box), 200f, 268f, allowSlop = false)
        )
        assertEquals(
            null,
            com.chocay.lumigallery.ui.location.pickTopmostMarkerKey(listOf(box), 200f, 300f, allowSlop = false)
        )
    }

    @Test
    fun 选点线段与锚点尺寸随地图放大平稳微增() {
        assertTrue(
            com.chocay.lumigallery.ui.location.trackStrokeDpForZoom(18f) >
                com.chocay.lumigallery.ui.location.trackStrokeDpForZoom(11f)
        )
        assertTrue(
            com.chocay.lumigallery.ui.location.trackAnchorRadiusDpForZoom(18f) >
                com.chocay.lumigallery.ui.location.trackAnchorRadiusDpForZoom(11f)
        )
    }
}
