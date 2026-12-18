package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.GeoPoint
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 地图足迹的纯计算。
 *
 * 这一块决定「地图上这条线怎么连、哪些段是断的」，算错了在界面上完全看不出来 ——
 * 用户只会觉得「我那天没去过那儿」。所以判定全部钉在这里。
 */
class TrailTrackTest {

    private fun p(
        key: String,
        minute: Int?,
        lat: Double = 31.2300,
        lon: Double = 121.4700
    ) = TrailTrack.Photo(
        key = key,
        name = "$key.jpg",
        wgs = GeoPoint(lat, lon),
        time = minute?.let { BASE.plusMinutes(it.toLong()) }
    )

    private val BASE = LocalDateTime.of(2024, 5, 1, 8, 0)

    // ------------------------------------------------------------ 排序与连线

    @Test
    fun 乱序输入会按拍摄时间排好() {
        val t = TrailTrack.of(listOf(p("c", 30), p("a", 0), p("b", 10)), "t")
        assertEquals(listOf("a", "b", "c"), t.photos.map { it.key })
    }

    @Test
    fun 相邻点之间各有一段线() {
        val t = TrailTrack.of(listOf(p("a", 0), p("b", 5), p("c", 10)), "t")
        assertEquals(2, t.legs.size)
        assertEquals("a", t.legs.first().from.key)
        assertEquals("b", t.legs.first().to.key)
    }

    @Test
    fun 单点没有线段() {
        val t = TrailTrack.of(listOf(p("a", 0)), "t")
        assertTrue(t.legs.isEmpty())
        assertEquals(1, t.stops.size)
        assertFalse(t.isEmpty)
    }

    @Test
    fun 空输入是空足迹() {
        val t = TrailTrack.of(emptyList(), "t")
        assertTrue(t.isEmpty)
        assertTrue(t.legs.isEmpty())
        assertTrue(t.stops.isEmpty())
    }

    // ------------------------------------------------------------ 连续 / 断开

    @Test
    fun 近处且时间近的一段算连续() {
        // 约 11 米、5 分钟：就是走过去的
        val t = TrailTrack.of(
            listOf(p("a", 0, 31.2300, 121.4700), p("b", 5, 31.2301, 121.4701)),
            "t"
        )
        assertTrue(t.legs.single().continuous)
        assertEquals(0, t.gapCount)
    }

    @Test
    fun 距离太远的段标成断开() {
        // 纬度差 0.05° ≈ 5.5 公里，超出 3 公里阈值
        val t = TrailTrack.of(
            listOf(p("a", 0, 31.2300, 121.4700), p("b", 20, 31.2800, 121.4700)),
            "t"
        )
        assertFalse(t.legs.single().continuous)
        assertEquals(1, t.gapCount)
    }

    @Test
    fun 时间隔太久的段标成断开() {
        // 距离很近，但中间隔了 5 小时：中间去别处了，不该连成一段路
        val t = TrailTrack.of(
            listOf(p("a", 0, 31.2300, 121.4700), p("b", 300, 31.2301, 121.4701)),
            "t"
        )
        assertFalse(t.legs.single().continuous)
        assertEquals(300L, t.legs.single().minutes)
    }

    @Test
    fun 没有时间也能连线() {
        val t = TrailTrack.of(
            listOf(p("a", null, 31.2300, 121.4700), p("b", null, 31.2301, 121.4701)),
            "t"
        )
        assertEquals(1, t.legs.size)
        assertEquals(null, t.legs.single().minutes)
        // 缺时间只按距离判断，近就算连续
        assertTrue(t.legs.single().continuous)
    }

    @Test
    fun 没时间的点排在最后() {
        val t = TrailTrack.of(listOf(p("x", null), p("a", 0), p("b", 10)), "t")
        assertEquals(listOf("a", "b", "x"), t.photos.map { it.key })
    }

    // ------------------------------------------------------------ 合并成「处」

    @Test
    fun 同一小片区域合成一处() {
        val t = TrailTrack.of(
            listOf(
                p("a", 0, 31.23000, 121.47000),
                p("b", 1, 31.23001, 121.47001),
                p("c", 2, 31.23002, 121.47002)
            ),
            "t"
        )
        assertEquals(1, t.stops.size)
        assertEquals(3, t.stops.single().photos.size)
    }

    @Test
    fun 隔得远的分成两处() {
        val t = TrailTrack.of(
            listOf(p("a", 0, 31.2300, 121.4700), p("b", 5, 31.2320, 121.4700)),
            "t"
        )
        assertEquals(2, t.stops.size)
        assertEquals(31.2300, t.stops.first().wgs.lat, 1e-9)
    }

    @Test
    fun 合并后不丢照片() {
        val list = (0 until 9).map { p("k$it", it, 31.2300 + it * 1e-5, 121.4700) }
        val t = TrailTrack.of(list, "t")
        assertEquals(9, t.photos.size)
        assertEquals(9, t.stops.sumOf { it.photos.size })
    }

    // ------------------------------------------------------------ 脏数据

    @Test
    fun 零坐标被丢掉() {
        // (0,0) 是「没拿到定位」的常见写法，留着会在几内亚湾连一条斜线
        val t = TrailTrack.of(
            listOf(p("a", 0, 0.0, 0.0), p("b", 5, 31.2300, 121.4700)),
            "t"
        )
        assertEquals(listOf("b"), t.photos.map { it.key })
        assertTrue(t.legs.isEmpty())
    }

    // ------------------------------------------------------------ 文案

    @Test
    fun 规模文案带处数和断开段数() {
        // a、b 只差 1 米（同一处），c 在 5 公里外 —— 两处、一段断开
        val t = TrailTrack.of(
            listOf(
                p("a", 0, 31.230000, 121.470000),
                p("b", 10, 31.230010, 121.470010),
                p("c", 400, 31.280000, 121.470000)
            ),
            "t"
        )
        assertEquals("3 张 · 2 处 · 1 段断开", t.summary)
    }

    @Test
    fun 没有断开时不写断开段数() {
        val t = TrailTrack.of(
            listOf(p("a", 0, 31.2300, 121.4700), p("b", 5, 31.2301, 121.4701)),
            "t"
        )
        assertEquals("2 张 · 2 处", t.summary)
    }

    @Test
    fun 起止时间写成完整日期() {
        val t = TrailTrack.of(listOf(p("a", 0), p("b", 90)), "t")
        assertEquals("2024-05-01 08:00 → 2024-05-01 09:30", t.spanText)
    }

    @Test
    fun 全都没时间时明说() {
        val t = TrailTrack.of(listOf(p("a", null), p("b", null)), "t")
        assertEquals("没有拍摄时间", t.spanText)
    }

    @Test
    fun 停留点标题带时间和张数() {
        val t = TrailTrack.of(
            listOf(p("a", 0, 31.23000, 121.47000), p("b", 3, 31.23001, 121.47001)),
            "t"
        )
        assertEquals("08:00 · 2 张", TrailTrack.caption(t.stops.single()))
    }
}
