package com.chocay.lumigallery.location

import com.chocay.lumigallery.location.GpsCluster.Params
import com.chocay.lumigallery.location.GpsCluster.Sample
import com.chocay.lumigallery.location.GpsCluster.Source
import com.chocay.lumigallery.model.GeoPoint
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * **逐张**推断依据地图的数据（v2.16）。
 *
 * 最要紧的一条：一次 `of()` 只取一个 targetKey，画出来的参考照片就是这一张
 * 推断时真正用到的那几张（[GpsCluster.Fix.refs]），不能把整本相册都摊开。
 * 第二条是口径一致：连线实/虚取 [GpsCluster.Fix.verdict]，落点写不写取
 * [GpsCluster.Fix.willWrite]，都不是地图另算的。
 */
class GpsEvidenceTest {

    private val t0: LocalDateTime = LocalDateTime.of(2026, 4, 12, 12, 0)
    private fun at(minutes: Long): LocalDateTime = t0.plusMinutes(minutes)
    private val base = GeoPoint(39.9042, 116.4074)
    private fun east(meters: Double) = GeoPoint(base.lat, base.lon + meters / 85_000.0)

    /** 一段步行（a→b 会插）+ 一段跨越（b→c 拒绝） */
    private val samples = listOf(
        Sample("a", at(0), base),
        Sample("m1", at(10), null),
        Sample("b", at(20), east(1_500.0)),
        Sample("m2", at(30), null),
        Sample("c", at(40), east(60_000.0))
    )

    private fun evidence(
        key: String,
        p: Params = Params(),
        writeLow: Boolean = false,
        list: List<Sample> = samples,
        maxRefs: Int = GpsEvidence.MAX_REFS
    ): GpsEvidence.Evidence? {
        val plan = GpsCluster.plan(list, p)
        return GpsEvidence.of(
            targetKey = key,
            name = "$key.jpg",
            samples = list,
            plan = plan,
            params = p,
            writeLow = writeLow,
            maxRefs = maxRefs
        )
    }

    @Test
    fun 逐张核对只画这一张参考的照片_两张目标互不混淆() {
        val e1 = evidence("m1")!!
        val e2 = evidence("m2")!!

        // m1 只参考 a、b；m2 只参考 b、c —— 不是「整本相册所有锚点」
        assertEquals(listOf("a", "b"), e1.refs.map { it.key })
        assertEquals(listOf("b", "c"), e2.refs.map { it.key })
        assertTrue(e1.refs.none { it.key == "c" })
        assertTrue(e2.refs.none { it.key == "a" })
        assertEquals(2, e1.refCount)
        assertFalse(e1.refTruncated)
    }

    @Test
    fun 步行段有落点和可插的走廊() {
        val e = evidence("m1")!!
        assertNotNull(e.inferred)
        assertTrue(e.willWrite)
        assertEquals(Source.INTERP.label, e.sourceLabel)
        val c = e.corridor
        assertNotNull(c)
        assertTrue(c!!.accepted)
        assertTrue("走廊要写清凭据：${c.label}", c.label.contains("步行范围"))
        assertTrue("理由要写清凭据：${e.reason}", e.reason.contains("步行范围"))
        assertNotNull("会写的落点要有误差圈", e.inferred!!.accuracyMeters)
    }

    @Test
    fun 被拒绝的那张没有落点但仍标出参考照片和拒绝理由() {
        val e = evidence("m2")!!
        assertNull(e.inferred)
        assertFalse(e.willWrite)
        assertEquals(listOf("b", "c"), e.refs.map { it.key })
        val c = e.corridor
        assertNotNull(c)
        assertFalse(c!!.accepted)
        assertTrue("拒绝理由不清：${c.label}", c.label.contains("跳过"))
        assertTrue("理由要带范围：${e.reason}", e.reason.contains("步行") && e.reason.contains("范围"))
    }

    @Test
    fun 停留簇参考簇内所有带坐标的照片_不硬拉走廊() {
        val stay = listOf(
            Sample("a1", at(0), base),
            Sample("a2", at(5), east(10.0)),
            Sample("a3", at(10), east(20.0)),
            Sample("m", at(15), null),
            Sample("a4", at(20), east(30.0))
        )
        val e = evidence("m", list = stay)!!
        assertEquals(Source.STAY.label, e.sourceLabel)
        assertEquals(listOf("a1", "a2", "a3", "a4"), e.refs.map { it.key })
        assertNull("同一地点不需要插值走廊", e.corridor)
        assertNotNull(e.inferred)
    }

    @Test
    fun 单侧外推只参考一张照片() {
        val edge = listOf(Sample("a", at(0), base), Sample("m", at(5), null))
        val e = evidence("m", list = edge)!!
        assertEquals(listOf("a"), e.refs.map { it.key })
        assertNull(e.corridor)
        assertEquals(Source.EDGE.label, e.sourceLabel)
    }

    @Test
    fun 原图坐标不算推断落点() {
        val e = evidence("a")!!
        assertTrue(e.isEmpty)
        assertTrue(e.refs.isEmpty())
        assertNull(e.inferred)
        assertTrue(e.reason.contains("已有位置"))
    }

    @Test
    fun 低置信落点不自动写入_但保留坐标供手动选点() {
        val p = Params(lowAccuracyMeters = 100.0)   // m1 的误差 ≈225 米，会被判低置信
        val off = evidence("m1", p, writeLow = false)!!
        val on = evidence("m1", p, writeLow = true)!!

        assertFalse(off.willWrite)
        assertFalse(on.willWrite)
        assertTrue(off.inferred!!.low)
        assertNull("不自动写入就不画误差圈", off.inferred!!.accuracyMeters)
    }

    @Test
    fun 参考照片太多会截断并标记() {
        // m 必须夹在锚点中间（9 分钟处），否则会走「单侧外推」而不是停留簇
        val many = (0 until 10).map { i ->
            Sample("a$i", at(i * 2L), east(i * 10.0))
        } + Sample("m", at(9), null)
        val e = evidence("m", list = many, maxRefs = 3)!!
        assertEquals(10, e.refCount)
        assertEquals(3, e.refs.size)
        assertTrue(e.refTruncated)
    }

    @Test
    fun 目标不在计划里返回null_无时间的项不会让查询崩() {
        assertNull(evidence("不存在"))
        val withUntimed = samples + Sample("x", null, east(3_000.0))
        val e = evidence("x", list = withUntimed)!!
        assertTrue(e.isEmpty)
    }

    // ---------------------------------------------------------- 时间偏向

    /**
     * 插值是**按时间差加权**，不是两端取中点。
     *
     * 这条一旦歪了，用户看到的就是「不管隔多久都落在正中间」——
     * 地图上很难一眼看出是算法错了，所以直接钉住比例。
     */
    @Test
    fun 偏向时间更近的那一端() {
        val a = LocalDateTime.of(2026, 4, 12, 10, 0)
        val b = LocalDateTime.of(2026, 4, 12, 11, 0)
        assertEquals(0.25, GpsEvidence.biasOf(a, b, a.plusMinutes(15))!!, 1e-9)
        assertEquals(0.75, GpsEvidence.biasOf(a, b, a.plusMinutes(45))!!, 1e-9)
    }

    @Test
    fun 只有正中间才是一半() {
        val a = LocalDateTime.of(2026, 4, 12, 10, 0)
        val b = LocalDateTime.of(2026, 4, 12, 11, 0)
        assertEquals(0.5, GpsEvidence.biasOf(a, b, a.plusMinutes(30))!!, 1e-9)
    }

    @Test
    fun 缺时间或两端同一时刻没有偏向() {
        val a = LocalDateTime.of(2026, 4, 12, 10, 0)
        assertNull(GpsEvidence.biasOf(null, a, a))
        assertNull(GpsEvidence.biasOf(a, null, a))
        assertNull(GpsEvidence.biasOf(a, a, a))
    }

    @Test
    fun 参考点只标注时分_走廊从较小时间指向较大时间() {
        val e = evidence("m1")!!
        assertEquals(listOf("12:00", "12:20"), e.refs.map { it.timeText })
        assertEquals(base.lat, e.corridor!!.from.lat, 1e-6)
        assertEquals(east(1_500.0).lon, e.corridor!!.to.lon, 1e-6)
    }

    @Test
    fun 收集前后外围参考图辅助判断_且不混入核心refs() {
        val extended = listOf(
            Sample("prev2", at(-90), east(-2_000.0)),
            Sample("prev1", at(-40), east(-800.0)),
            Sample("a", at(0), base),
            Sample("m1", at(10), null),
            Sample("b", at(20), east(1_500.0)),
            Sample("next1", at(55), east(2_600.0)),
            Sample("next2", at(120), east(4_000.0))
        )
        val e = evidence("m1", list = extended)!!
        assertEquals(listOf("a", "b"), e.refs.map { it.key })
        // 默认共最多 4 张（前后各占一半即 2 张）
        assertEquals(listOf("prev2", "prev1", "next1", "next2"), e.contextRefs.map { it.key })

        // 可调节上限 X=2：前后各占一半即最多各 1 张
        val capped = evidence("m1", p = Params(nearbyContextMaxTotal = 2), list = extended)!!
        assertEquals(listOf("prev1", "next1"), capped.contextRefs.map { it.key })
    }

    @Test
    fun 拍摄位置邻近检索按前后总共X张各占一半返回() {
        val list = listOf(
            Sample("p3", at(-120), east(-300.0)),
            Sample("p2", at(-60), east(-200.0)),
            Sample("p1", at(-20), east(-100.0)),
            Sample("target", at(0), base),
            Sample("n1", at(15), east(100.0)),
            Sample("n2", at(45), east(200.0)),
            Sample("n3", at(90), east(300.0))
        )
        val four = GpsEvidence.nearbyForPin("target", at(0), null, list, maxTotal = 4)
        assertEquals(listOf("p2", "p1", "n1", "n2"), four.map { it.key })
        val zero = GpsEvidence.nearbyForPin("target", at(0), null, list, maxTotal = 0)
        assertTrue(zero.isEmpty())
    }

    @Test
    fun 同一位置多张重合照片只占1个位置名额_且全部返回用于角标计数() {
        val list = listOf(
            Sample("p_far", at(-120), east(-200.0)),
            Sample("p_same_1", at(-60), east(-100.0)),
            Sample("p_same_2", at(-30), east(-102.0)),
            Sample("target", at(0), base),
            Sample("n_same_1", at(20), east(100.0)),
            Sample("n_same_2", at(40), east(104.0)),
            Sample("n_far", at(90), east(200.0))
        )
        // maxTotal = 4 => 前后各最多 2 个位置；p_same_1/2 共占 1 个位置，n_same_1/2 共占 1 个位置
        val res = GpsEvidence.nearbyForPin("target", at(0), null, list, maxTotal = 4)
        assertEquals(
            listOf("p_far", "p_same_1", "p_same_2", "n_same_1", "n_same_2", "n_far"),
            res.map { it.key }
        )
    }

    @Test
    fun 走廊类别分别对应自动推断_低置信推断_无法推断() {
        val auto = evidence("m1")!!
        assertEquals(GpsEvidence.CorridorKind.AUTO, auto.corridor?.kind)

        val low = evidence("m1", p = Params(lowAccuracyMeters = 100.0))!!
        assertEquals(GpsEvidence.CorridorKind.LOW, low.corridor?.kind)

        val none = evidence("m2")!!
        assertEquals(GpsEvidence.CorridorKind.NONE, none.corridor?.kind)
    }

    @Test
    fun 批量设为相同地点时汇总所选照片的参考照片并去重() {
        val list = listOf(
            Sample("a", at(0), base),
            Sample("m1", at(10), null),
            Sample("b", at(20), east(1_500.0)),
            Sample("m2", at(30), null),
            Sample("c", at(40), east(2_500.0))
        )
        val plan = GpsCluster.plan(list, Params())
        val ev = GpsEvidence.forBatch(
            targetKeys = listOf("m1", "m2"),
            name = "已选 2 张",
            samples = list,
            plan = plan,
            params = Params(nearbyContextMaxTotal = 4)
        )
        // m1 参考 [a, b]，m2 参考 [b, c] -> 去重后应为 [a, b, c] 且按时间排序
        assertEquals(listOf("a", "b", "c"), ev.refs.map { it.key })
        assertEquals(3, ev.refCount)
        assertFalse(ev.refTruncated)
        assertTrue(ev.contextRefs.none { it.key in setOf("a", "b", "c", "m1", "m2") })
    }
}
