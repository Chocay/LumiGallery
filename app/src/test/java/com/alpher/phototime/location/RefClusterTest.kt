package com.alpher.phototime.location

import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.ui.location.clusterRefs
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
}
