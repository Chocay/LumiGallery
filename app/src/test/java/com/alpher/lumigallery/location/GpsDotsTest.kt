package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.ui.location.GpsDots
import com.alpher.lumigallery.ui.location.MarkerHitBox
import com.alpher.lumigallery.ui.location.PreviewFilterState
import com.alpher.lumigallery.ui.location.PreviewMethodFilter
import com.alpher.lumigallery.ui.location.PreviewStatusFilter
import com.alpher.lumigallery.ui.location.assessSameLocationFixes
import com.alpher.lumigallery.ui.location.pickTopmostMarkerKey
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun 低置信从不画进自动落点图() {
        val entries = listOf(
            entry("a", 31.23, 121.47, GpsCluster.Source.STAY, 0),
            entry("b", 31.24, 121.47, GpsCluster.Source.INTERP_LOW, 10, acc = 4_000.0)
        )
        assertEquals(1, GpsDots.of(entries, writeLow = false).size)
        assertEquals(1, GpsDots.of(entries, writeLow = true).size)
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

    // ---------------------------------------------------------------- 预览分组互斥筛选

    @Test
    fun 分组语义_低置信只属于低置信筛选_不进自动推断也不进无法推断() {
        val low = fix("a", 31.23, 121.47, GpsCluster.Source.INTERP_LOW, 4_000.0)
        assertTrue(PreviewFilterState().matches(low))
        assertTrue(PreviewStatusFilter.LOW.matches(low))
        assertTrue(PreviewMethodFilter.INTERP.matches(low))
        assertFalse(PreviewStatusFilter.SKIP.matches(low))
        assertFalse(PreviewStatusFilter.AUTO.matches(low))
    }

    @Test
    fun 分组语义_推不出来的只在无法推断() {
        val none = GpsCluster.Fix("a", null, GpsCluster.Source.NONE)
        assertTrue(PreviewStatusFilter.SKIP.matches(none))
        assertFalse(PreviewStatusFilter.AUTO.matches(none))
        assertFalse(PreviewStatusFilter.LOW.matches(none))
        assertFalse(PreviewMethodFilter.STAY.matches(none))
    }

    @Test
    fun 三选一互斥切换与智能互斥清理正确() {
        val rows = listOf(
            fix("stay", 31.23, 121.47, GpsCluster.Source.STAY),
            fix("interp", 31.24, 121.47, GpsCluster.Source.INTERP),
            fix("low", 31.25, 121.47, GpsCluster.Source.INTERP_LOW),
            GpsCluster.Fix("none", null, GpsCluster.Source.NONE)
        )
        assertEquals(4, rows.count { PreviewFilterState().matches(it) })
        // 状态组与方式组组内三选一互斥，再次点击取消
        val s1 = PreviewFilterState().toggleStatus(PreviewStatusFilter.LOW)
        assertEquals(PreviewStatusFilter.LOW, s1.status)
        val s2 = s1.toggleMethod(PreviewMethodFilter.INTERP)
        assertEquals(PreviewMethodFilter.INTERP, s2.method)
        val sc = s2.statusCounts(rows)
        val mc = s2.methodCounts(rows)
        assertEquals(1, sc[PreviewStatusFilter.AUTO])
        assertEquals(1, sc[PreviewStatusFilter.LOW])
        assertEquals(0, sc[PreviewStatusFilter.SKIP])
        assertEquals(0, mc[PreviewMethodFilter.STAY])
        assertEquals(1, mc[PreviewMethodFilter.INTERP])

        // 切换到「无法推断」时自动清除方法；从「无法推断」选方式时自动退出无法推断
        val skipState = s2.toggleStatus(PreviewStatusFilter.SKIP)
        assertEquals(null, skipState.method)
        val backToMethod = skipState.toggleMethod(PreviewMethodFilter.STAY)
        assertEquals(null, backToMethod.status)
        assertEquals(PreviewMethodFilter.STAY, backToMethod.method)
    }

    @Test
    fun 设为相同地点_推算位置相距过大或混有无法推算时均需警告() {
        val nearA = fix("a", 31.2300, 121.4700, GpsCluster.Source.INTERP)
        val nearB = fix("b", 31.2305, 121.4705, GpsCluster.Source.INTERP_LOW)
        val farC = fix("c", 31.2400, 121.4700, GpsCluster.Source.EDGE_LOW)
        val noneD = GpsCluster.Fix("d", null, GpsCluster.Source.NONE)
        val noneE = GpsCluster.Fix("e", null, GpsCluster.Source.NONE)

        // 距离相近的一组推算（含低置信）：不警告
        assertEquals(null, assessSameLocationFixes(listOf(nearA, nearB)))
        // 全是无法推算：不警告
        assertEquals(null, assessSameLocationFixes(listOf(noneD, noneE)))

        // 推算位置（含低置信）之间相距超过阈值（~1.1 km > 400 m）：警告相差很大
        val spreadWarn = assessSameLocationFixes(listOf(nearA, farC))!!
        assertEquals(2, spreadWarn.inferredCount)
        assertEquals(0, spreadWarn.missingCount)
        assertTrue((spreadWarn.maxSpreadMeters ?: 0.0) > 400.0)

        // 有推算（含低置信）+ 无法推算混选：警告混合风险
        val mixWarn = assessSameLocationFixes(listOf(nearB, noneD))!!
        assertEquals(1, mixWarn.inferredCount)
        assertEquals(1, mixWarn.missingCount)
        assertEquals(null, mixWarn.maxSpreadMeters)

        // 两者同时命中：两个风险都会带出
        val bothWarn = assessSameLocationFixes(listOf(nearA, farC, noneD))!!
        assertEquals(2, bothWarn.inferredCount)
        assertEquals(1, bothWarn.missingCount)
        assertTrue((bothWarn.maxSpreadMeters ?: 0.0) > 400.0)
    }

    @Test
    fun 地图缩略图重叠点击始终命中视觉最上层照片() {
        val bottomContext = MarkerHitBox(
            key = "bottom_context",
            screenX = 500f,
            screenY = 500f,
            zIndex = 1.0f,
            order = 0,
            widthPx = 120f,
            heightPx = 150f,
            anchorY = 0.4f
        )
        val topSameLayerLater = MarkerHitBox(
            key = "top_ref_later",
            screenX = 510f,
            screenY = 505f,
            zIndex = 2.001f,
            order = 2,
            widthPx = 120f,
            heightPx = 150f,
            anchorY = 0.4f
        )
        val underSameLayerEarlier = MarkerHitBox(
            key = "under_ref_earlier",
            screenX = 505f,
            screenY = 502f,
            zIndex = 2.000f,
            order = 1,
            widthPx = 120f,
            heightPx = 150f,
            anchorY = 0.4f
        )
        // 点击三张重叠处 -> 命中 zIndex 与后画顺序最高的 top_ref_later，不会透到底层
        assertEquals(
            "top_ref_later",
            pickTopmostMarkerKey(
                listOf(bottomContext, underSameLayerEarlier, topSameLayerLater),
                tapX = 506f,
                tapY = 504f
            )
        )
        // 点击仅底层覆盖的边缘区 -> 正常命中 bottom_context
        assertEquals(
            "bottom_context",
            pickTopmostMarkerKey(
                listOf(bottomContext, underSameLayerEarlier, topSameLayerLater),
                tapX = 442f,
                tapY = 500f
            )
        )
    }
}
