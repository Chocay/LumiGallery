package com.chocay.lumigallery.location

import com.chocay.lumigallery.location.GpsCluster.GapVerdict
import com.chocay.lumigallery.location.GpsCluster.Params
import com.chocay.lumigallery.location.GpsCluster.Sample
import com.chocay.lumigallery.location.GpsCluster.Source
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 时间轴上的一串照片 → 缺坐标的那些能不能补出合理位置。
 *
 * v2.15 起口径只有一条：**只在步行范围内插值**，判定只看「空档时间 + 两端直线距离」。
 * 这里每个用例都对应一个真实会遇到的场景，并刻意留了几条「旧版本会插、现在必须拒绝」的，
 * 防止速度分档那套假设悄悄回潮。
 */
class GpsClusterTest {

    private val t0: LocalDateTime = LocalDateTime.of(2024, 5, 1, 9, 0, 0)

    private fun at(minutes: Long): LocalDateTime = t0.plusMinutes(minutes)

    private fun atSec(seconds: Long): LocalDateTime = t0.plusSeconds(seconds)

    /** 北京天安门附近，往东每 0.001 度约 85 米 */
    private val base = GeoPoint(39.9042, 116.4074)

    private fun east(meters: Double) = GeoPoint(base.lat, base.lon + meters / 85_000.0)

    private fun s(key: String, minutes: Long, geo: GeoPoint? = null) =
        Sample(key, at(minutes), geo)

    private fun plan(vararg samples: Sample, params: Params = Params()) =
        GpsCluster.plan(samples.toList(), params)

    // ---------------------------------------------------------------- 参数与判定（纯双门）

    @Test
    fun 默认参数就是步行范围_没有速度档位() {
        val p = Params()
        assertEquals(30 * 60L, p.interpMaxSeconds)
        assertEquals(2_000.0, p.interpMaxMeters, 0.001)
        assertEquals(400.0, p.stayDiameter, 0.001)
    }

    @Test
    fun 判定只接收时间和距离四个分支() {
        val p = Params()
        // 两端贴着 → 位置基本确定，时长再大也不误杀
        assertEquals(GapVerdict.CERTAIN, GpsCluster.verdictOf(3 * 3600L, 100.0, p))
        // 都在步行范围内 → 插
        assertEquals(GapVerdict.WALK, GpsCluster.verdictOf(20 * 60L, 1_500.0, p))
        // 只超时间
        assertEquals(GapVerdict.TOO_LONG, GpsCluster.verdictOf(45 * 60L, 1_500.0, p))
        // 只超距离
        assertEquals(GapVerdict.TOO_FAR, GpsCluster.verdictOf(20 * 60L, 8_000.0, p))
        // 两个都超：按「先时间后距离」的门序，报时长
        assertEquals(GapVerdict.TOO_LONG, GpsCluster.verdictOf(45 * 60L, 8_000.0, p))
    }

    @Test
    fun 判定与速度无关_同样的距离时间永远同样结果() {
        // 旧实现会拿 Δd/Δt 分档；现在这个函数根本不接收速度，
        // 钉住「同一对量不管怎么解释都得到同一档」
        val p = Params()
        val dt = 20 * 60L
        val dd = 1_500.0
        assertEquals(GapVerdict.WALK, GpsCluster.verdictOf(dt, dd, p))
        assertEquals(GapVerdict.WALK, GpsCluster.verdictOf(dt, dd, p.copy(tBreakSeconds = 1)))
        assertEquals(GapVerdict.WALK, GpsCluster.verdictOf(dt, dd, p.copy(stayDiameter = 10.0)))
    }

    @Test
    fun 门槛调紧调松直接改变判定() {
        assertEquals(
            GapVerdict.TOO_LONG,
            GpsCluster.verdictOf(20 * 60L, 1_500.0, Params(interpMaxSeconds = 10 * 60))
        )
        assertEquals(
            GapVerdict.TOO_FAR,
            GpsCluster.verdictOf(20 * 60L, 1_500.0, Params(interpMaxMeters = 1_000.0))
        )
        assertEquals(
            GapVerdict.WALK,
            GpsCluster.verdictOf(45 * 60L, 4_000.0, Params(interpMaxSeconds = 60 * 60, interpMaxMeters = 5_000.0))
        )
    }

    // ---------------------------------------------------------------- 停留簇

    @Test
    fun 同一地点拍了一整天_即使间隔三小时也共享同一个坐标() {
        // 上午拍两张、下午拍一张，都在同一个广场（相距不到 50 米）
        val p = plan(
            s("a", 0, base),
            s("b", 5, east(30.0)),
            s("c", 180, east(-20.0))
        )
        // 三张都是锚点，全在一个簇里：停留簇不受 30 分钟插值上限约束
        assertEquals(1, p.segments.size)
        assertTrue(p.segments[0].isStay)
        assertEquals(3, p.segments[0].anchorCount)
    }

    @Test
    fun 停留簇内的无坐标照片共享簇的质心() {
        val p = plan(
            s("a", 0, base),
            s("lost", 10),                 // 没有坐标
            s("b", 20, east(40.0))
        )
        val fix = p.byKey.getValue("lost")
        assertEquals(Source.STAY, fix.source)
        assertNotNull(fix.geo)
        assertEquals(1, p.stayCount)
        // 质心落在两个锚点之间，不会跑到几十公里外
        assertTrue(Geo.distanceMeters(fix.geo!!, base) < 100.0)
    }

    @Test
    fun 质心用中位数_单个野点拉不动它() {
        // 三张正常 + 一张飘出去 500 米（室内 WiFi 定位很常见）+ 一张缺坐标夹在中间
        val p = plan(
            s("a", 0, base),
            s("b", 1, base),
            s("c", 2, base),
            s("lost", 3),
            s("outlier", 4, east(500.0))
        )
        val fix = p.byKey.getValue("lost")
        assertEquals(Source.STAY, fix.source)
        // 均值会被拉偏 125 米；中位数应几乎不动
        assertTrue(
            "质心被野点拉偏了：${Geo.distanceMeters(fix.geo!!, base)} m",
            Geo.distanceMeters(fix.geo!!, base) < 50.0
        )
        // 而且整段仍是「停留」，没被野点撑成移动段
        assertTrue(p.segments[0].isStay)
    }

    @Test
    fun 停留簇的误差按簇的直径算() {
        // 两个锚点相距 200 米 → 段直径 200 米
        val p = plan(
            s("a", 0, base),
            s("lost", 5),
            s("b", 10, east(200.0))
        )
        val fix = p.byKey.getValue("lost")
        assertEquals(Source.STAY, fix.source)
        // 误差 = 直径/2 + 30 = 130 米
        assertEquals(130.0, fix.accuracyMeters!!, 10.0)
    }

    // ---------------------------------------------------------------- 切段：只看距离和时间

    @Test
    fun 两端离得太远就切开_不看速度() {
        // 20 分钟走了 40 公里。旧实现靠「速度超限」断开，现在只看距离
        val p = plan(
            s("a", 0, base),
            s("b", 20, east(40_000.0))
        )
        assertEquals(2, p.segments.size)
    }

    @Test
    fun 相邻锚点隔太久就切开() {
        // 7 小时没动（切段时间上限 6 小时），中间可能回过家拿了东西
        val p = plan(
            s("a", 0, base),
            s("b", 420, base)
        )
        assertEquals(2, p.segments.size)
    }

    @Test
    fun 同秒连拍距离近时归到同一个簇() {
        val p = plan(
            s("a", 0, base),
            s("b", 0, east(20.0)),
            s("c", 0, east(-20.0))
        )
        assertEquals(1, p.segments.size)
    }

    // ---------------------------------------------------------------- 步行范围插值

    @Test
    fun 步行范围内按时间比例插值() {
        // 20 分钟走 1.5 公里，在 30 分钟 / 2 公里两道门内
        val p = plan(
            s("a", 0, base),
            s("mid", 10),
            s("b", 20, east(1_500.0))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.INTERP, fix.source)
        // 一半的时间 → 一半的距离
        val travelled = Geo.distanceMeters(base, fix.geo!!)
        assertEquals(750.0, travelled, 120.0)
        // 误差：min(0.5, 0.5) × 1500 × 0.30 = 225 米
        assertEquals(225.0, fix.accuracyMeters!!, 30.0)
        assertTrue("依据要写清步行范围：${fix.detail}", fix.detail!!.contains("步行范围"))
    }

    @Test
    fun 插值结果严格落在两个锚点之间() {
        val a = GeoPoint(39.0, 116.0)
        val b = GeoPoint(39.01, 116.01)   // 对角约 1.4 km，步行范围内
        val p = plan(
            s("a", 0, a),
            s("mid", 10),
            s("b", 20, b)
        )
        val fix = p.byKey.getValue("mid").geo!!
        assertTrue(fix.lat in 39.0..39.01)
        assertTrue(fix.lon in 116.0..116.01)
        assertEquals(39.005, fix.lat, 0.002)
    }

    @Test
    fun 跨一百八十度经线插值走短路径() {
        // 从东经 179.995 到西经 -179.995，只差 0.01 度（≈1.1 km）。
        // 特意让它大于停留簇直径（400 米），这样走的是插值而非共享质心 ——
        // 共享质心会算出经度 0，插值才走 180 附近的短路径
        val p = plan(
            s("a", 0, GeoPoint(0.0, 179.995)),
            s("mid", 10),
            s("b", 20, GeoPoint(0.0, -179.995))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.INTERP, fix.source)
        val lon = fix.geo!!.lon
        // 短路径的中点是 180（或等价的 -180），不是 0
        assertTrue("插值绕路了，lon=$lon", kotlin.math.abs(kotlin.math.abs(lon) - 180.0) < 1.0)
    }

    @Test
    fun 时间跨度超出步行范围就拒绝_不再按速度降级() {
        // 1.5 km 走了 300 分钟（5 小时），超过高置信与低置信双侧参考上限
        val p = plan(
            s("a", 0, base),
            s("mid", 150),
            s("b", 300, east(1_500.0))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.NONE, fix.source)
        assertNull(fix.geo)
        assertTrue("理由不清楚：${fix.detail}", fix.detail!!.contains("步行") && fix.detail!!.contains("范围"))
    }

    @Test
    fun 距离超出步行范围就拒绝_不给自驾档() {
        // 20 分钟走 8 km —— 旧实现的「骑行/车行档」会照插，现在一律拒绝
        val p = plan(
            s("a", 0, base),
            s("mid", 10),
            s("b", 20, east(8_000.0))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.NONE, fix.source)
        assertTrue("理由不清楚：${fix.detail}", fix.detail!!.contains("步行") && fix.detail!!.contains("范围"))
        assertTrue("要带上实际距离：${fix.detail}", fix.detail!!.contains("8.0 km"))
    }

    @Test
    fun 十二公里一律拒绝_没有骑行或自驾档() {
        val p = plan(
            s("a", 0, base),
            s("mid", 10),
            s("b", 20, east(12_000.0))
        )
        assertEquals(Source.NONE, p.byKey.getValue("mid").source)
    }

    @Test
    fun 长时间空档一律拒绝_没有降级假设() {
        // 超过低置信上限（300 分钟 / 1.5 km）一律拒绝
        val p = plan(
            s("a", 0, base),
            s("mid", 150),
            s("b", 300, east(1_500.0))
        )
        assertEquals(Source.NONE, p.byKey.getValue("mid").source)
    }

    @Test
    fun 两端相距极远一律拒绝_不再有城际例外() {
        // 200 km / 20 min。旧实现判「异常速度」或落进「城际不限」，现在只按距离拒绝
        val p = plan(
            s("a", 0, base),
            s("mid", 10),
            s("b", 20, east(200_000.0))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.NONE, fix.source)
        assertTrue("理由不清楚：${fix.detail}", fix.detail!!.contains("步行") && fix.detail!!.contains("范围"))
    }

    @Test
    fun 步行范围内误差随位置变化_越靠中点越大() {
        // 20 分钟走 1.5 km，四张分别在 10% / 50% 处
        val p = plan(
            s("a", 0, base),
            s("early", 2),
            s("late", 10),
            s("b", 20, east(1_500.0))
        )
        val early = p.byKey.getValue("early")
        val late = p.byKey.getValue("late")
        assertEquals(Source.INTERP, early.source)
        assertEquals(Source.INTERP, late.source)
        // 0.1 × 1500 × 0.30 = 45；0.5 × 1500 × 0.30 = 225
        assertEquals(45.0, early.accuracyMeters!!, 15.0)
        assertEquals(225.0, late.accuracyMeters!!, 30.0)
        assertTrue(late.accuracyMeters!! > early.accuracyMeters!!)
    }

    @Test
    fun 两端贴着但隔很久仍判同一处() {
        // 切段因 7 小时上限断开，但两端只差 200 米：位置几乎确定，不该被时长上限误杀
        val p = plan(
            s("a", 0, base),
            s("mid", 210),
            s("b", 420, east(200.0))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.INTERP, fix.source)
        assertNotNull(fix.geo)
        assertTrue("依据要说明是同一处：${fix.detail}", fix.detail!!.contains("同一处"))
    }

    // ---------------------------------------------------------------- 低置信

    @Test
    fun 低置信从不自动写入_仅保留落点供手动选点() {
        // 把误差阈值压到 100 米，造出一张低置信结果
        val p = plan(
            s("a", 0, base),
            s("mid", 10),
            s("b", 20, east(1_500.0)),
            params = Params(lowAccuracyMeters = 100.0)
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.INTERP_LOW, fix.source)
        // 坐标保留供地图选点参考，但不会自动写入
        assertNotNull(fix.geo)
        assertTrue(!fix.willWrite(writeLow = false))
        assertTrue(!fix.willWrite(writeLow = true))
        assertEquals(0, p.plannedCount(writeLow = false))
        assertEquals(0, p.plannedCount(writeLow = true))
        // fillableCount 包含可推算参考（含低置信）
        assertEquals(1, p.fillableCount)
    }

    // ---------------------------------------------------------------- 边界

    @Test
    fun 行程开头十五分钟内沿用最近一张() {
        val p = plan(
            s("early", 5),                 // 只有后面有锚点，差 5 分钟
            s("a", 10, base)
        )
        assertEquals(Source.EDGE, p.byKey.getValue("early").source)
    }

    @Test
    fun 行程开头离锚点太远_不推断() {
        val p = plan(
            s("early", 0),                 // 差 3 小时，远超 15 分钟窗口
            s("a", 180, base)
        )
        val fix = p.byKey.getValue("early")
        assertEquals(Source.NONE, fix.source)
        assertNull(fix.geo)
    }

    @Test
    fun 单侧外推窗口_十分钟高置信_三十分钟内低置信_超限拒绝() {
        // 单点参考 10 分钟内：高置信 EDGE
        val near = plan(s("early", 0), s("a", 10, base))
        assertEquals(Source.EDGE, near.byKey.getValue("early").source)

        // 20 分钟：在 30 分钟参考窗内，仅作低置信 EDGE_LOW
        val low = plan(s("early", 0), s("a", 20, base))
        assertEquals(Source.EDGE_LOW, low.byKey.getValue("early").source)

        // 40 分钟：超出单侧参考窗口，留空
        val far = plan(s("early", 0), s("a", 40, base))
        assertEquals(Source.NONE, far.byKey.getValue("early").source)
    }

    @Test
    fun 整段没有任何坐标_一张都不推断() {
        val p = plan(s("a", 0), s("b", 10), s("c", 20))
        assertEquals(0, p.fillableCount)
        assertEquals(3, p.noneCount)
        assertTrue(p.segments.isEmpty())
    }

    @Test
    fun 坐标是零零点_当成没有坐标而不是真实位置() {
        // (0,0) 在几内亚湾，现实里更常见是「没拿到定位，字段写成了全 0」
        val p = plan(
            s("a", 0, GeoPoint(0.0, 0.0)),
            s("b", 10, base)
        )
        assertEquals(Source.ORIGINAL, p.byKey.getValue("b").source)
        val zero = p.byKey.getValue("a")
        // 它既不是锚点，也不该被拿去当锚点用
        assertEquals(Source.NONE, zero.source)
        assertNull(zero.geo)
    }

    @Test
    fun 没有拍摄时间的照片不参与聚类() {
        val p = GpsCluster.plan(
            listOf(
                Sample("noTime", null, null),
                Sample("a", at(0), base),
                Sample("b", at(10), base)
            )
        )
        assertEquals(1, p.untimedCount)
        assertEquals(Source.NONE, p.byKey.getValue("noTime").source)
        // 有时间的照常处理，不受影响
        assertEquals(Source.ORIGINAL, p.byKey.getValue("a").source)
    }

    // ---------------------------------------------------------------- 连拍与一致性

    @Test
    fun 连拍几张共用一个落点_不沿直线排开() {
        // 端点 1.5 km / 20 min，步行范围内
        val p = GpsCluster.plan(
            listOf(
                Sample("a", atSec(0), base),
                Sample("p1", atSec(600), null),
                Sample("p2", atSec(630), null),   // 与 p1 相隔 30 秒
                Sample("p3", atSec(690), null),   // 与 p1 相隔 90 秒，刚好在聚合窗口内
                Sample("p4", atSec(800), null),   // 相隔 200 秒，另算一个点
                Sample("b", atSec(1200), east(1_500.0))
            )
        )
        val p1 = p.byKey.getValue("p1")
        val p2 = p.byKey.getValue("p2")
        val p3 = p.byKey.getValue("p3")
        val p4 = p.byKey.getValue("p4")

        assertTrue("p2 没有共用 p1 的落点", Geo.distanceMeters(p1.geo!!, p2.geo!!) < 1.0)
        assertTrue("p3 没有共用 p1 的落点", Geo.distanceMeters(p1.geo!!, p3.geo!!) < 1.0)
        assertTrue("p4 不该和 p1 重合", Geo.distanceMeters(p1.geo!!, p4.geo!!) > 100.0)
        assertTrue("p2 的说明里应该写清是连拍：${p2.detail}", p2.detail!!.contains("连拍"))
        assertFalse("不能再出现排序敏感的上一张指代：${p2.detail}", p2.detail!!.contains("上一张"))
        assertEquals(1200L, p1.gapSeconds)
        assertEquals(Geo.distanceMeters(base, east(1_500.0)), p1.gapMeters!!, 0.01)
        // 共用落点也共用误差，不该各自算一遍
        assertEquals(p1.accuracyMeters!!, p2.accuracyMeters!!, 0.001)
    }

    @Test
    fun 各类计数加起来等于总数() {
        val p = plan(
            s("a", 0, base),
            s("lost1", 5),
            s("b", 10, east(200.0)),
            s("lost2", 300),
            s("c", 600, east(60_000.0)),
            s("lost3", 605),
            s("d", 610, east(60_200.0))
        )
        val sum = p.originalCount + p.stayCount + p.interpCount + p.interpLowCount +
            p.edgeCount + p.edgeLowCount + p.noneCount
        assertEquals(7, sum)
        assertEquals(7, p.fixes.size)
        // lost2 居中于 10 分钟和 600 分钟两个地点之间（各隔 290 分钟、60 km），必须拒绝
        assertEquals(Source.NONE, p.byKey.getValue("lost2").source)
        assertEquals(2, p.stayCount)
        assertEquals(1, p.noneCount)
    }

    @Test
    fun 结果顺序与输入顺序一致() {
        // 故意打乱输入顺序，结果必须能按下标对上
        val input = listOf(
            s("z", 60, base),
            s("a", 0, base),
            s("m", 30)
        )
        val p = GpsCluster.plan(input)
        assertEquals(listOf("z", "a", "m"), p.fixes.map { it.key })
    }

    @Test
    fun 只有一张照片时它自己就是停留簇() {
        val p = plan(s("only", 0, base))
        assertEquals(1, p.segments.size)
        assertTrue(p.segments[0].isStay)
        assertEquals(Source.ORIGINAL, p.fixes[0].source)
    }

    @Test
    fun 空输入不崩() {
        val p = GpsCluster.plan(emptyList())
        assertTrue(p.fixes.isEmpty())
        assertEquals(0, p.fillableCount)
    }

    // ---------------------------------------------------------------- 文案

    @Test
    fun 距离要说人话() {
        assertEquals("850 米", GpsCluster.describeDistance(850.0))
        assertEquals("1.5 km", GpsCluster.describeDistance(1_500.0))
        assertEquals("无限远", GpsCluster.describeDistance(Double.POSITIVE_INFINITY))
    }

    @Test
    fun 描述时间间隔要人话() {
        assertEquals("30 秒", GpsCluster.describeGap(30))
        assertEquals("5 分钟", GpsCluster.describeGap(300))
        assertEquals("3 小时", GpsCluster.describeGap(3 * 3600L))
        assertEquals("3 小时 20 分", GpsCluster.describeGap(3 * 3600L + 20 * 60))
        assertEquals("48 小时", GpsCluster.describeGap(48 * 3600L))
        assertEquals("2 天 1 小时", GpsCluster.describeGap(49 * 3600L))
        assertEquals("51 天 10 小时", GpsCluster.describeGap(1234 * 3600L + 5 * 60))
    }

    // ---------------------------------------------------------------- 逐张依据（v2.16）

    @Test
    fun 插值结果记下前后两个参考锚点() {
        val p = plan(
            s("a", 0, base),
            s("m", 10),
            s("b", 20, east(1_500.0))
        )
        val fix = p.byKey.getValue("m")
        assertEquals(listOf("a", "b"), fix.refs)
        assertEquals(GapVerdict.WALK, fix.verdict)
    }

    @Test
    fun 被拒绝的结果也记下参考锚点与判定() {
        val p = plan(
            s("a", 0, base),
            s("m", 10),
            s("b", 20, east(8_000.0))
        )
        val fix = p.byKey.getValue("m")
        assertEquals(Source.NONE, fix.source)
        assertEquals(listOf("a", "b"), fix.refs)
        assertEquals(GapVerdict.TOO_FAR, fix.verdict)
    }

    @Test
    fun 停留簇记下簇内所有锚点_没有两道门判定() {
        val p = plan(
            s("a1", 0, base),
            s("a2", 5, east(10.0)),
            s("m", 10),
            s("a3", 15, east(20.0))
        )
        val fix = p.byKey.getValue("m")
        assertEquals(Source.STAY, fix.source)
        assertEquals(listOf("a1", "a2", "a3"), fix.refs)
        assertNull(fix.verdict)
    }

    @Test
    fun 单侧外推只记一个锚点_超时也保留() {
        val near = plan(s("m", 0), s("a", 5, base)).byKey.getValue("m")
        assertEquals(listOf("a"), near.refs)

        val far = plan(s("m", 0), s("a", 40, base)).byKey.getValue("m")
        assertEquals(Source.NONE, far.source)
        assertEquals(listOf("a"), far.refs)
    }

    // ---------------------------------------------------------------- 重构规则覆盖（无二级参考 / 漂移 / 双停留 / 速度 / 时区）

    @Test
    fun 不要二级参考_之前自动推断写入的坐标不作为锚点() {
        val p = GpsCluster.plan(
            listOf(
                Sample("real", at(0), base, isAnchorCandidate = true),
                Sample("inferred", at(10), east(200.0), isAnchorCandidate = false),
                Sample("lostNearInferred", at(12), null)
            )
        )
        // 已自动推断过的照片本身保持原状不被覆盖，但不会传播给 12 分钟处的照片
        assertEquals(Source.ORIGINAL, p.byKey.getValue("inferred").source)
        val lost = p.byKey.getValue("lostNearInferred")
        // 没有右侧真实锚点时，lost 只能向左侧 real 外推（相隔 12 分钟 -> 低置信），而不是与 inferred 组成停留簇
        assertEquals(Source.EDGE_LOW, lost.source)
        assertEquals(listOf("real"), lost.refs)
    }

    @Test
    fun 室内远距离漂移回弹被剔除_不影响停留簇() {
        val p = plan(
            s("a1", 0, base),
            s("wifiJump", 3, east(2_500.0)),   // 2.5km 远距离 WiFi 漂移
            s("lost", 5),
            s("a2", 8, east(20.0))
        )
        // wifiJump 被剔除出参考集合，自身保留 ORIGINAL，lost 正常在停留簇共享 base 附近位置
        assertEquals(Source.ORIGINAL, p.byKey.getValue("wifiJump").source)
        val lost = p.byKey.getValue("lost")
        assertEquals(Source.STAY, lost.source)
        assertTrue(Geo.distanceMeters(lost.geo!!, base) < 100.0)
        assertEquals(listOf("a1", "a2"), lost.refs)
    }

    @Test
    fun 停留A步行八百米再到停留B_分成两个独立停留簇() {
        val stayB = east(800.0)
        val p = plan(
            s("a1", 0, base),
            s("a2", 2, east(10.0)),
            s("inA", 3),
            s("a3", 5, east(20.0)),
            s("walking", 12),
            s("b1", 20, stayB),
            s("b2", 22, east(810.0)),
            s("inB", 23),
            s("b3", 25, east(820.0))
        )
        assertEquals(Source.STAY, p.byKey.getValue("inA").source)
        assertEquals(Source.STAY, p.byKey.getValue("inB").source)
        assertEquals(Source.INTERP, p.byKey.getValue("walking").source)
        assertTrue(Geo.distanceMeters(p.byKey.getValue("inA").geo!!, base) < 50.0)
        assertTrue(Geo.distanceMeters(p.byKey.getValue("inB").geo!!, stayB) < 50.0)
        assertEquals(2, p.segments.count { it.isStay })
    }

    @Test
    fun 距离长但时间极短_快速移动降为低置信_瞬间跃迁直接拒绝() {
        // 3 分钟移动 1.8 km -> 10 m/s（乘车），在 2km/30min 内但超步行速度 -> INTERP_LOW
        val ride = plan(
            Sample("a", atSec(0), base),
            Sample("m", atSec(90), null),
            Sample("b", atSec(180), east(1_800.0))
        ).byKey.getValue("m")
        assertEquals(Source.INTERP_LOW, ride.source)
        assertNotNull(ride.geo)

        // 10 秒移动 1.8 km -> 180 m/s，超出合理位移速度 -> NONE
        val teleport = plan(
            Sample("a", atSec(0), base),
            Sample("m", atSec(5), null),
            Sample("b", atSec(10), east(1_800.0))
        ).byKey.getValue("m")
        assertEquals(Source.NONE, teleport.source)
        assertNull(teleport.geo)
    }

    @Test
    fun 放宽窗口给出低置信插值_超出放宽上限才拒绝() {
        // 45 分钟走 1.5 km（在默认 30..60 分钟放宽带内）-> INTERP_LOW
        val relaxed = plan(
            s("a", 0, base),
            s("m", 22),
            s("b", 45, east(1_500.0))
        ).byKey.getValue("m")
        assertEquals(Source.INTERP_LOW, relaxed.source)
        assertNotNull(relaxed.geo)

        // 25 分钟走 3.0 km（在默认 2..4 km 放宽带内）-> INTERP_LOW
        val relaxedDist = plan(
            s("a", 0, base),
            s("m", 12),
            s("b", 25, east(3_000.0))
        ).byKey.getValue("m")
        assertEquals(Source.INTERP_LOW, relaxedDist.source)
        assertNotNull(relaxedDist.geo)

        // 300 分钟走 3.0 km（超过 4 小时低置信上限）-> NONE
        val rejected = plan(
            s("a", 0, base),
            s("m", 150),
            s("b", 300, east(3_000.0))
        ).byKey.getValue("m")
        assertEquals(Source.NONE, rejected.source)
        assertNull(rejected.geo)
    }

    @Test
    fun 距离近但时间很长_二十四小时内低置信_超二十四小时拒绝() {
        // 14 小时（840 分钟）只差 150 米 -> INTERP_LOW（同一地点可能离开后返回）
        val p14 = plan(
            s("a", 0, base),
            s("m", 420),
            s("b", 840, east(150.0))
        ).byKey.getValue("m")
        assertEquals(Source.INTERP_LOW, p14.source)
        assertNotNull(p14.geo)

        // 26 小时（1560 分钟）-> NONE
        val p26 = plan(
            s("a", 0, base),
            s("m", 780),
            s("b", 1_560, east(150.0))
        ).byKey.getValue("m")
        assertEquals(Source.NONE, p26.source)
        assertNull(p26.geo)
    }

    @Test
    fun 单侧外推十二分钟为低置信() {
        val edgeLow = plan(s("a", 0, base), s("m", 12)).byKey.getValue("m")
        assertEquals(Source.EDGE_LOW, edgeLow.source)
        assertNotNull(edgeLow.geo)
    }

    @Test
    fun 跨时区拍摄带offset按真实经过时间推算() {
        // 北京时间 09:00 (+08:00) 起飞到东京 10:15 (+09:00)，实际只经过 15 分钟而非 75 分钟
        val p = GpsCluster.plan(
            listOf(
                Sample("a", at(0), base, offset = "+08:00"),
                Sample("m", at(7), null, offset = "+08:00"),
                Sample("b", at(75), east(900.0), offset = "+09:00")
            )
        )
        val fix = p.byKey.getValue("m")
        assertEquals(Source.INTERP, fix.source)
        // 实际总间隔 15 分钟，7 分钟处应在约 7/15 ≈ 420 米处
        val travelled = Geo.distanceMeters(base, fix.geo!!)
        assertEquals(420.0, travelled, 60.0)
    }

    @Test
    fun 锚点自带误差半径传播进插值误差() {
        val p = GpsCluster.plan(
            listOf(
                Sample("a", at(0), base, accuracyMeters = 25.0),
                Sample("m", at(10), null),
                Sample("b", at(20), east(1_500.0), accuracyMeters = 25.0)
            )
        )
        val fix = p.byKey.getValue("m")
        // 225.0 + 25.0 = 250.0
        assertEquals(250.0, fix.accuracyMeters!!, 25.0)
    }

    @Test
    fun 非真实定位来源的截屏和社交目录不作为锚点() {
        assertTrue(GpsCluster.isNonAnchorAlbum("QQ"))
        assertTrue(GpsCluster.isNonAnchorAlbum("WeiXin"))
        assertTrue(GpsCluster.isNonAnchorAlbum("Screenshots"))
        assertFalse(GpsCluster.isNonAnchorAlbum("EOSR10"))
        assertFalse(GpsCluster.isNonAnchorAlbum("Camera2"))
    }

    @Test
    fun 冷启动秒级跳变回弹被识别为漂移_不参与参考() {
        val p = GpsCluster.plan(
            listOf(
                Sample("a", atSec(0), base),
                Sample("drift", atSec(15), east(800.0)),
                Sample("lost", atSec(25), null),
                Sample("b", atSec(40), east(20.0))
            )
        )
        assertEquals(Source.ORIGINAL, p.byKey.getValue("drift").source)
        val lost = p.byKey.getValue("lost")
        assertEquals(Source.STAY, lost.source)
        assertEquals(listOf("a", "b"), lost.refs)
        assertTrue(Geo.distanceMeters(base, lost.geo!!) < 100.0)
    }

    @Test
    fun 短距离慢走六十分钟内一公里以内高置信自动插值() {
        val p = plan(
            s("a", 0, base),
            s("mid", 22),
            s("b", 45, east(700.0))
        )
        val fix = p.byKey.getValue("mid")
        assertEquals(Source.INTERP, fix.source)
        assertTrue("说明应体现慢行：${fix.detail}", fix.detail!!.contains("慢行"))
        assertTrue("误差应不超过高置信阈值", fix.accuracyMeters!! <= Params().lowAccuracyMeters)
    }

    @Test
    fun 失败空档极不对称时靠近端点的照片单侧回退_高速对称仍拒绝() {
        val asym = plan(
            s("a", 0, base),
            s("near", 5),
            s("b", 180, east(20_000.0))
        )
        val nearFix = asym.byKey.getValue("near")
        assertEquals(Source.EDGE, nearFix.source)
        assertEquals(0.0, Geo.distanceMeters(base, nearFix.geo!!), 1.0)

        // 对称快速坐车移动（两边都只差 10 分钟）：不该误用单侧回退
        val sym = plan(
            s("a", 0, base),
            s("mid", 10),
            s("b", 20, east(8_000.0))
        )
        assertEquals(Source.NONE, sym.byKey.getValue("mid").source)
    }

    @Test
    fun 稳定停留簇端点单侧外推高置信十五分钟_孤立单点十分钟() {
        val clusterEnd = plan(
            s("a", 0, base),
            s("b", 5, east(50.0)),
            s("m", 17)
        )
        assertEquals(Source.EDGE, clusterEnd.byKey.getValue("m").source)

        val singlePoint = plan(
            s("a", 5, base),
            s("m", 17)
        )
        assertEquals(Source.EDGE_LOW, singlePoint.byKey.getValue("m").source)
    }

    @Test
    fun 无offset照片按默认本地时区解析时间差() {
        val p = GpsCluster.plan(
            samples = listOf(
                Sample("a", at(0), base, offset = null),
                Sample("m", at(7), null, offset = null),
                Sample("b", at(75), east(900.0), offset = "+09:00")
            ),
            defaultZone = ZoneId.of("+08:00")
        )
        val fix = p.byKey.getValue("m")
        assertEquals(Source.INTERP, fix.source)
        val travelled = Geo.distanceMeters(base, fix.geo!!)
        assertEquals(420.0, travelled, 60.0)
    }

    @Test
    fun 低置信与高置信标签方法名保持一致() {
        assertEquals("停留簇共享", Source.STAY.methodLabel)
        assertEquals("移动段插值", Source.INTERP.methodLabel)
        assertEquals("移动段插值", Source.INTERP_LOW.methodLabel)
        assertEquals("单侧外推", Source.EDGE.methodLabel)
        assertEquals("单侧外推", Source.EDGE_LOW.methodLabel)
        assertEquals("无法推算", Source.NONE.methodLabel)
    }

    @Test
    fun 日期时间精确到秒完全一致的两张照片_手动选点其中一张后另一张也能高置信自动推算() {
        val picked = east(600.0)
        // 即使另一侧 10 分钟前有个相距 5 公里的锚点（会触发 TOO_FAR 且 farGap < 30 分钟），
        // 同秒（dt == 0）的另一张无坐标照片也必须直接沿用手动选点坐标，不能落入 NONE。
        val p = GpsCluster.plan(
            listOf(
                Sample("prev", atSec(0), base),
                Sample("a_noloc", atSec(600), null),
                Sample("b_manual", atSec(600), picked, isManualAnchor = true),
                Sample("c_noloc", atSec(600), null),
                Sample("after", atSec(1_200), east(5_000.0))
            )
        )
        val fixA = p.byKey.getValue("a_noloc")
        val fixC = p.byKey.getValue("c_noloc")
        assertTrue(fixA.willWrite())
        assertTrue(fixC.willWrite())
        assertEquals(0.0, Geo.distanceMeters(picked, fixA.geo!!), 1.0)
        assertEquals(0.0, Geo.distanceMeters(picked, fixC.geo!!), 1.0)
        assertEquals(0L, fixA.gapSeconds)
        assertEquals(0L, fixC.gapSeconds)
    }
}
