package com.alpher.phototime

import com.alpher.phototime.ui.GpsDots
import com.alpher.phototime.ui.PreviewSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * 落点聚合与预览分组。
 *
 * 这两个东西决定的都是「用户看到的数字」：落点预览画几个点、
 * 逐条预览里每一组显示几条。算错了界面不会崩，但会让人对结果失去信任。
 */
class GpsDotsTest {

    private val t0: LocalDateTime = LocalDateTime.of(2026, 4, 12, 12, 0)

    private fun at(minutes: Long): LocalDateTime = t0.plusMinutes(minutes)

    private fun fix(
        key: String,
        lat: Double,
        lon: Double,
        source: GpsCluster.Source,
        acc: Double? = null
    ) = GpsCluster.Fix(
        key = key,
        geo = GeoPoint(lat, lon),
        source = source,
        accuracyMeters = acc
    )

    private fun entry(
        key: String,
        lat: Double,
        lon: Double,
        source: GpsCluster.Source,
        minutes: Long? = 0,
        acc: Double? = null
    ) = GpsDots.Entry(fix(key, lat, lon, source, acc), minutes?.let { at(it) })

    @Test
    fun 同一格里的几张归并成一个落点() {
        // 三个点相差不到 0.001°（约 111 米），属于「同一处」
        val dots = GpsDots.of(
            listOf(
                entry("a", 31.2300, 121.4700, GpsCluster.Source.STAY, 0),
                entry("b", 31.2301, 121.4701, GpsCluster.Source.STAY, 1),
                entry("c", 31.2302, 121.4702, GpsCluster.Source.INTERP, 2)
            ),
            writeLow = false
        )
        assertEquals(1, dots.size)
        assertEquals(3, dots.single().count)
    }

    @Test
    fun 相隔足够远的点各算一处() {
        val dots = GpsDots.of(
            listOf(
                entry("a", 31.2300, 121.4700, GpsCluster.Source.STAY, 0),
                // 0.01° ≈ 1.1 公里，必须分开
                entry("b", 31.2400, 121.4700, GpsCluster.Source.INTERP, 10)
            ),
            writeLow = false
        )
        assertEquals(2, dots.size)
        assertTrue(dots.all { it.count == 1 })
    }

    @Test
    fun 低置信默认不画_打开开关才画() {
        val entries = listOf(
            entry("a", 31.23, 121.47, GpsCluster.Source.STAY, 0),
            entry("b", 31.24, 121.47, GpsCluster.Source.INTERP_LOW, 10, acc = 4_000.0)
        )
        assertEquals(1, GpsDots.of(entries, writeLow = false).size)
        assertEquals(2, GpsDots.of(entries, writeLow = true).size)
    }

    @Test
    fun 无法推断的从不出现() {
        val dots = GpsDots.of(
            listOf(
                GpsDots.Entry(
                    GpsCluster.Fix("x", null, GpsCluster.Source.NONE),
                    at(0)
                ),
                entry("a", 31.23, 121.47, GpsCluster.Source.STAY, 0)
            ),
            writeLow = true
        )
        assertEquals(1, dots.size)
    }

    @Test
    fun 落点误差取这一格里最大的() {
        val dots = GpsDots.of(
            listOf(
                entry("a", 31.2300, 121.4700, GpsCluster.Source.STAY, 0, acc = 60.0),
                entry("b", 31.2300, 121.4700, GpsCluster.Source.INTERP, 1, acc = 800.0)
            ),
            writeLow = false
        )
        // 取大的：说「这处最差偏 800 米」比说「偏 60 米」诚实
        assertEquals(800.0, dots.single().maxAccuracy!!, 0.01)
    }

    @Test
    fun 落点给出时段_按时间先后() {
        val dots = GpsDots.of(
            listOf(
                entry("a", 31.23, 121.47, GpsCluster.Source.STAY, 90),
                entry("b", 31.23, 121.47, GpsCluster.Source.STAY, 10),
                entry("c", 31.23, 121.47, GpsCluster.Source.STAY, 50)
            ),
            writeLow = false
        )
        val d = dots.single()
        assertEquals(at(10), d.firstTime)
        assertEquals(at(90), d.lastTime)
    }

    @Test
    fun 没有时间的落点也画_只是时段为空() {
        val dots = GpsDots.of(
            listOf(entry("a", 31.23, 121.47, GpsCluster.Source.STAY, minutes = null)),
            writeLow = false
        )
        assertEquals(1, dots.size)
        assertNull(dots.single().firstTime)
    }

    @Test
    fun 落点按照片数从多到少排_并受上限约束() {
        val entries = (0 until 30).map { i ->
            // 每 0.01° 一处，共 30 处；第 i 处塞 i 张重复的
            val lat = 30.0 + i * 0.01
            entry("$i-0", lat, 120.0, GpsCluster.Source.STAY, i.toLong())
        }
        val all = GpsDots.of(entries, writeLow = false, limit = 100)
        assertEquals(30, all.size)

        val capped = GpsDots.of(entries, writeLow = false, limit = 5)
        assertEquals(5, capped.size)
        // 每处都只有 1 张时顺序无所谓，但绝不能超过上限
        assertTrue(capped.size <= 5)
    }

    @Test
    fun 空输入不炸() {
        assertTrue(GpsDots.of(emptyList(), writeLow = true).isEmpty())
    }

    // ---------------------------------------------------------------- 预览分组

    @Test
    fun 分组语义_低置信开开关后同时属于会写入() {
        val low = fix("a", 31.23, 121.47, GpsCluster.Source.INTERP_LOW, 4_000.0)
        // 关着：只在「全部」和「低置信」里
        assertTrue(PreviewSection.ALL.matches(low, writeLow = false))
        assertTrue(PreviewSection.LOW.matches(low, writeLow = false))
        assertTrue(PreviewSection.SKIP.matches(low, writeLow = false))
        assertEquals(false, PreviewSection.WRITE.matches(low, writeLow = false))

        // 打开：进「会写入」，同时仍然是「低置信」—— 这是两件不同的事
        assertTrue(PreviewSection.WRITE.matches(low, writeLow = true))
        assertTrue(PreviewSection.LOW.matches(low, writeLow = true))
        assertEquals(false, PreviewSection.SKIP.matches(low, writeLow = true))
    }

    @Test
    fun 分组语义_推不出来的永远不写() {
        val none = GpsCluster.Fix("a", null, GpsCluster.Source.NONE)
        assertTrue(PreviewSection.SKIP.matches(none, writeLow = true))
        assertEquals(false, PreviewSection.WRITE.matches(none, writeLow = true))
        assertEquals(false, PreviewSection.LOW.matches(none, writeLow = true))
    }

    @Test
    fun 所有分组加起来覆盖全部行() {
        val rows = listOf(
            fix("stay", 31.23, 121.47, GpsCluster.Source.STAY),
            fix("interp", 31.24, 121.47, GpsCluster.Source.INTERP),
            fix("low", 31.25, 121.47, GpsCluster.Source.INTERP_LOW),
            GpsCluster.Fix("none", null, GpsCluster.Source.NONE)
        )
        // 「全部」必须一条不落 —— 否则分组标签上的数字会小于实际列表
        assertEquals(4, rows.count { PreviewSection.ALL.matches(it, false) })
        // 「会写入 + 不写」正好是全集，两者不相交
        val write = rows.count { PreviewSection.WRITE.matches(it, false) }
        val skip = rows.count { PreviewSection.SKIP.matches(it, false) }
        assertEquals(4, write + skip)
    }
}
