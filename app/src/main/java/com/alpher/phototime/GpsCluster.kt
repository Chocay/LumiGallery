package com.alpher.phototime

import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 位置推断：拿有坐标的照片当锚点，把坐标按时间传播给没坐标的那些。
 *
 * ## 只补步行范围（v2.15）
 *
 * 旧版本按闭合速度 `v = Δd / Δt` 分档（步行 / 骑行 / 车行 / 城际），
 * 每档给不同的时长、距离上限和误差系数，甚至「城际不限」。实际照片数据里这套假设不成立：
 *
 * - **只有步行范围内的插值才有意义**。一旦跨到自驾、城际、长途，直线插值偏出几公里是常态；
 * - 「速度」是拿两个锚点反推的，其中任何一个坐标抖一下就换档，判定本身不稳；
 * - 更根本的是：照片只记录「什么时候、在哪」，**没有记录怎么走**，
 *   据此假设交通方式属于凭空补信息。
 *
 * 现在不猜交通方式，只看两个能直接从照片量出来的量：
 *
 * | 门 | 量 | 默认 |
 * |---|---|---|
 * | 1 | 两端锚点的时间跨度 `Δt` | ≤ 30 分钟 |
 * | 2 | 两端锚点的直线距离 `Δd` | ≤ 2 公里 |
 *
 * 两个都满足才按时间比例插值；**任一超出就留空**，不做任何「降级假设」、
 * 没有自驾档、没有长途档、没有城际例外。这就是「步行范围」的全部定义。
 *
 * ## 停留簇不是插值
 *
 * 相邻锚点相距很近（段直径 ≤ [Params.stayDiameter]，默认 400 米）时认为人没挪地方，
 * 簇内缺坐标的照片**共享质心**（[Source.STAY]）。这是「同一地点」，不属于上面的插值，
 * 也不受那两个上限约束。质心用经纬度各自的中位数（抗 GPS 抖动），
 * 段直径用 P75×2（抗单个野点）。
 *
 * ## 误差与低置信
 *
 * 插值误差 `acc = max(30, min(α,1−α) × Δd × κ)`，κ 固定为 [WALK_KAPPA]：
 * 越靠空档中点越不确定，这是几何决定的，不是拍脑袋。
 * 误差超过 [Params.lowAccuracyMeters] 算低置信，**默认不写** ——
 * 写错的坐标下次运行会变成锚点，误判会自我强化；留空随时能补，错坐标要一个个清。
 *
 * [Params.burstSeconds] 内的连拍共用一个落点，不沿直线排开。
 *
 * 全部是纯函数，不碰 Android API，可以直接单测。
 */
object GpsCluster {

    /** 步行范围内「直线 vs 实际路线」的偏差系数。不按速度分档，就一个值 */
    const val WALK_KAPPA: Double = 0.30

    /**
     * 一个待推断的条目。
     *
     * [time] 是**本地钟面时间**（EXIF DateTimeOriginal 的原值），没有拍摄时间的传 null ——
     * 那类照片无法放到时间轴上，会被直接标成「无法推断」，不会参与聚类。
     *
     * 不要在这里做时区换算：旅行时跨时区会让时间轴跳变，那是另一件事，
     * 交给用户用「修正时间」先修好，聚类只负责同一时区内的时间传播。
     */
    data class Sample(
        val key: String,
        val time: LocalDateTime?,
        val geo: GeoPoint?
    )

    /** 推断来源。tag 会被写进 EXIF 的 GPSProcessingMethod，用来事后溯源 */
    enum class Source(val tag: String, val label: String) {
        /** 原图就有坐标，不动它 */
        ORIGINAL("GPS", "原图"),

        /** 同一停留簇内共享质心 —— 最可信的一档 */
        STAY("INFERRED_STAY", "停留簇共享"),

        /** 前后锚点之间按时间线性插值 —— 那段人在移动 */
        INTERP("INFERRED_INTERP", "移动段插值"),

        /** 同上，但误差超过阈值。默认不写，用户可以在面板里打开 */
        INTERP_LOW("INFERRED_INTERP_LOW", "移动段插值（低置信）"),

        /** 只有一侧有锚点，按最近那个填 —— 行程首尾 */
        EDGE("INFERRED_EDGE", "单侧外推"),

        /** 单侧外推但隔得太久，误差大。默认不写 */
        EDGE_LOW("INFERRED_EDGE_LOW", "单侧外推（低置信）"),

        /** 推断不出来 */
        NONE("NONE", "无法推断");

        /** 是不是推断出来的（要写回文件的那种） */
        val isInferred: Boolean get() = this != ORIGINAL && this != NONE

        /** 是不是「低置信」那一档（坐标照写，但要标灰、默认不落盘） */
        val isLow: Boolean get() = this == INTERP_LOW || this == EDGE_LOW
    }

    /**
     * 一个空档的判定结果。
     *
     * 抽成公开枚举，是为了让「地图上画出来的插值依据」和「真正写不写」**共用同一个判断** ——
     * 不能出现看着能插、实际却跳过。地图上的连线颜色直接由这个枚举决定。
     */
    enum class GapVerdict {
        /** 两端几乎贴着，位置基本确定（不算移动，也不看时长/距离上限） */
        CERTAIN,
        /** 在步行范围内，按时间比例插值 */
        WALK,
        /** 时间跨度超出步行范围，不插 */
        TOO_LONG,
        /** 直线距离超出步行范围，不插 */
        TOO_FAR
    }

    /**
     * 双门判定：**唯一的插值资格判据**。
     *
     * [decideGap] 和逐张核对地图（GpsEvidence）都调它，保证两处口径一致。
     * 顺序有讲究：先看「两端是不是本来就贴着」—— 那种情况位置几乎确定，
     * 慢慢挪 20 米也可能耗掉半小时，不该被时长上限误杀。
     */
    fun verdictOf(dtSeconds: Long, ddMeters: Double, p: Params): GapVerdict = when {
        ddMeters <= p.stayDiameter -> GapVerdict.CERTAIN
        dtSeconds > p.interpMaxSeconds -> GapVerdict.TOO_LONG
        ddMeters > p.interpMaxMeters -> GapVerdict.TOO_FAR
        else -> GapVerdict.WALK
    }

    /** 一张照片的推断结果 */
    data class Fix(
        val key: String,
        val geo: GeoPoint?,
        val source: Source,
        /** 所属段号，-1 表示没归属（两侧都没锚点） */
        val cluster: Int = -1,
        /** 给人看的依据，如「第 2 簇内 12 张的共同位置」 */
        val detail: String? = null,
        /** 误差半径（米）。原图和「无法推断」没有这个数 */
        val accuracyMeters: Double? = null,
        /**
         * 推断时**实际参考了哪几张照片**（Sample.key）。
         *
         * v2.16 起逐张核对地图只画这几张，不再把整本相册的锚点都摊开。
         * 这个字段由 [plan] 自己填，不从外部反推 —— 地图上的「参考照片」和
         * 真正参与这次计算的那几张必然是同一批，不会出现两套管路口径。
         */
        val refs: List<String> = emptyList(),
        /** 两道门的判定结果；停留簇 / 单侧外推 / 原图为 null。地图连线直接取它 */
        val verdict: GapVerdict? = null
    ) {
        /**
         * 这一张会不会被写进文件。
         *
         * @param writeLow 用户在面板里是否打开了「也写入低置信结果」
         */
        fun willWrite(writeLow: Boolean): Boolean =
            source.isInferred && geo != null && (writeLow || !source.isLow)
    }

    /**
     * 推断参数。
     *
     * v2.15 起只有「时间 + 距离」两个量决定插值范围，没有速度、没有档位、没有行程类型预设。
     * 另外三个（[stayDiameter] / [tBreakSeconds] / [edgeWindowSeconds]）管的是
     * 「停留簇怎么切」「行程首尾能往外推多久」，和插值资格是两件事。
     */
    data class Params(
        /** 步行范围：两端锚点最长相隔多久还允许插值（秒） */
        val interpMaxSeconds: Long = 30 * 60,
        /** 步行范围：两端锚点最远相距多少还允许插值（米） */
        val interpMaxMeters: Double = 2_000.0,
        /** 段直径小于它算「同一地点」，整段共享一个坐标（米） */
        val stayDiameter: Double = 400.0,
        /** 相邻锚点隔太久就切开，不再当作同一处（秒）。防「隔了一天又碰巧回到附近」 */
        val tBreakSeconds: Long = 6 * 3600,
        /** 单侧有锚点时，最多往回/往前推多久（秒） */
        val edgeWindowSeconds: Long = 15 * 60,
        /** 误差超过它就算「低置信」，默认不写（米） */
        val lowAccuracyMeters: Double = 3_000.0,
        /** 空档内相隔不超过它就共用一个落点，不再沿直线排开（秒）。默认 3 分钟 = 连拍 */
        val burstSeconds: Long = 3 * 60,
        /** 是否把低置信结果也写进去 */
        val writeLowConfidence: Boolean = false
    )

    /** 聚出来的一个段 */
    data class Segment(
        val cluster: Int,
        /** 段直径 <= stayDiameter，整段共享 [anchor] */
        val isStay: Boolean,
        /** 段的近似直径（米） */
        val diameter: Double,
        /** 段内代表坐标：各点经纬度的中位数。抗 GPS 抖动比均值好 */
        val anchor: GeoPoint,
        /** 段内有多少张有坐标的照片 */
        val anchorCount: Int,
        /** 段内一共多少张照片（含无坐标的） */
        val memberCount: Int,
        val start: LocalDateTime,
        val end: LocalDateTime
    )

    /** 一次完整的推断计划 */
    data class Plan(
        /** 与输入样本**同序**，一一对应 */
        val fixes: List<Fix>,
        val segments: List<Segment>,
        val originalCount: Int,
        val stayCount: Int,
        /** 插值且误差可接受 */
        val interpCount: Int,
        /** 插值但误差超阈值（默认不写） */
        val interpLowCount: Int,
        val edgeCount: Int,
        val edgeLowCount: Int,
        val noneCount: Int,
        /** 有几张完全没有拍摄时间，无法参与时间轴 */
        val untimedCount: Int
    ) {
        /** 高置信的推断张数 —— 打开面板时不看开关也会写的那部分 */
        val confidentCount: Int get() = stayCount + interpCount + edgeCount

        /** 低置信张数 */
        val lowCount: Int get() = interpLowCount + edgeLowCount

        /** 所有推得出坐标的张数（含低置信） */
        val fillableCount: Int get() = confidentCount + lowCount

        /**
         * 实际会写入的张数。
         *
         * 面板上的按钮写这个数 —— 说多少张就改多少张。
         */
        fun plannedCount(writeLow: Boolean): Int = confidentCount + if (writeLow) lowCount else 0

        /** 按 key 查结果 */
        val byKey: Map<String, Fix> by lazy(LazyThreadSafetyMode.NONE) {
            fixes.associateBy { it.key }
        }
    }

    /**
     * 主入口。
     *
     * 输入可以是整个相册，也可以是当前筛选下看得见的那些 —— 函数自己不筛。
     */
    fun plan(samples: List<Sample>, params: Params = Params()): Plan {
        if (samples.isEmpty()) return empty()

        // 没有拍摄时间的单独挑出来：它们没法放到时间轴上
        val timed = samples.filter { it.time != null }
        val untimedKeys = samples.filter { it.time == null }.mapTo(HashSet()) { it.key }

        val result = planTimed(timed, params)
        if (untimedKeys.isEmpty()) return result

        // 把「无时间」的补进结果，并保持与输入同序
        val fixes = samples.map { s ->
            if (s.key in untimedKeys) {
                Fix(s.key, null, Source.NONE, -1, "没有拍摄时间，无法放到时间轴")
            } else {
                result.byKey[s.key] ?: Fix(s.key, null, Source.NONE, -1, "未参与聚类")
            }
        }
        return result.copy(
            fixes = fixes,
            noneCount = fixes.count { it.source == Source.NONE },
            untimedCount = untimedKeys.size
        )
    }

    private fun empty(): Plan = Plan(emptyList(), emptyList(), 0, 0, 0, 0, 0, 0, 0, 0)

    private fun planTimed(timed: List<Sample>, params: Params): Plan {
        // 同秒的照片按 key 排，保证结果稳定（同一份输入永远得到同一份输出）
        val sorted = timed.sortedWith(compareBy({ it.time }, { it.key }))
        val n = sorted.size

        // ---- 1) 找锚点：坐标存在且有效 ----
        // (0,0) 在这里被判成无效，否则一批没定位的照片会在大西洋上叠成一个点，
        // 然后这个假点会被当成锚点，把周围一圈照片全拖过去
        val isAnchor = BooleanArray(n) { sorted[it].geo?.isValid == true }
        val anchorIdx = (0 until n).filter { isAnchor[it] }

        // ---- 2) 切段：只用距离和时间，不按速度 ----
        val groups = ArrayList<MutableList<Int>>()
        for (idx in anchorIdx) {
            if (groups.isEmpty()) {
                groups.add(mutableListOf(idx))
                continue
            }
            val prev = groups.last().last()
            if (shouldBreak(sorted[prev], sorted[idx], params)) {
                groups.add(mutableListOf(idx))
            } else {
                groups.last().add(idx)
            }
        }

        val clusterOf = IntArray(n) { -1 }
        groups.forEachIndexed { i, g -> g.forEach { clusterOf[it] = i } }

        // ---- 3) 前后锚点指针（双指针，O(n)）----
        val prevAnchor = IntArray(n) { -1 }
        var last = -1
        for (i in 0 until n) {
            prevAnchor[i] = last
            if (isAnchor[i]) last = i
        }
        val nextAnchor = IntArray(n) { -1 }
        var nxt = -1
        for (i in n - 1 downTo 0) {
            nextAnchor[i] = nxt
            if (isAnchor[i]) nxt = i
        }

        // ---- 4) 每段算出直径和代表坐标 ----
        val rawSegments = groups.mapIndexed { i, g -> buildSegment(i, g, sorted, params) }

        // ---- 5) 段内成员数（含无坐标的），用同一套指针算，O(n) ----
        val memberCounts = IntArray(groups.size)
        for (i in 0 until n) {
            val c = if (isAnchor[i]) {
                clusterOf[i]
            } else {
                val l = prevAnchor[i]
                val r = nextAnchor[i]
                when {
                    l >= 0 && r >= 0 -> {
                        val cl = clusterOf[l]
                        val cr = clusterOf[r]
                        // 跨段时归给时间上更近的一侧
                        if (cl == cr) cl else if (
                            seconds(sorted[l].time, sorted[i].time) <=
                            seconds(sorted[i].time, sorted[r].time)
                        ) cl else cr
                    }
                    l >= 0 -> clusterOf[l]
                    r >= 0 -> clusterOf[r]
                    else -> -1
                }
            }
            if (c >= 0) memberCounts[c]++
        }
        val segments = rawSegments.map { it.copy(memberCount = memberCounts[it.cluster]) }

        // ---- 6) 逐张推断 ----
        val fixes = ArrayList<Fix>(n)
        var original = 0
        var stay = 0
        var interp = 0
        var interpLow = 0
        var edge = 0
        var edgeLow = 0
        var none = 0

        // 连拍聚合的状态：同一个空档里，隔得近的几张共用上一个算出来的落点
        var gapId = Long.MIN_VALUE
        var burstStart: LocalDateTime? = null
        var burstGeo: GeoPoint? = null
        var burstAcc: Double? = null
        var burstSource: Source? = null
        var burstVerdict: GapVerdict? = null
        var burstRefs: List<String> = emptyList()

        fun resetBurst() {
            burstStart = null
            burstGeo = null
            burstAcc = null
            burstSource = null
            burstVerdict = null
            burstRefs = emptyList()
        }

        for (i in 0 until n) {
            val s = sorted[i]

            if (isAnchor[i]) {
                original++
                // 遇到本来就有坐标的照片：连拍链断开，后面不再与之前的落点共用
                resetBurst()
                fixes.add(Fix(s.key, s.geo, Source.ORIGINAL, clusterOf[i], "原图坐标"))
                continue
            }

            if (s.geo != null) {
                // 有 GPS 字段但是 (0,0)：当成没有，但要明确告知原因
                none++
                fixes.add(Fix(s.key, null, Source.NONE, -1, "原图坐标是 (0,0)，视为无效"))
                continue
            }

            val l = prevAnchor[i]
            val r = nextAnchor[i]

            when {
                l >= 0 && r >= 0 -> {
                    val cl = clusterOf[l]
                    val cr = clusterOf[r]
                    val seg = segments.getOrNull(cl)

                    if (cl == cr && seg != null && seg.isStay) {
                        // 同一个停留簇内 —— 用户要的那种「共享」
                        resetBurst()
                        stay++
                        fixes.add(
                            Fix(
                                s.key, seg.anchor, Source.STAY, cl,
                                "第 ${cl + 1} 簇内 ${seg.anchorCount} 张的共同位置",
                                accuracyMeters = seg.diameter / 2 + 30,
                                // 停留簇的依据是「簇内所有带坐标的照片」，不是两个端点
                                refs = groups[cl].map { sorted[it].key }
                            )
                        )
                        continue
                    }

                    // 跨段或移动段：过「时间 + 距离」两道门
                    val id = l.toLong() * 1_000_003L + r
                    if (id != gapId) {
                        gapId = id
                        resetBurst()
                    }

                    // 连拍：与上一个落点相隔不超过 burstSeconds，直接共用
                    val merge = burstGeo != null && burstStart != null &&
                        abs(seconds(burstStart, s.time)) <= params.burstSeconds

                    if (merge) {
                        val src = burstSource!!
                        if (src.isLow) interpLow++ else interp++
                        fixes.add(
                            Fix(
                                s.key, burstGeo, src, cr,
                                "与上一张连拍共用一处",
                                accuracyMeters = burstAcc,
                                refs = burstRefs,
                                verdict = burstVerdict
                            )
                        )
                        continue
                    }

                    val d = decideGap(sorted[l], sorted[r], s, params)
                    val refs = listOf(sorted[l].key, sorted[r].key)
                    if (d.source == Source.NONE) {
                        none++
                        // 拒绝也要留下参考照片：用户正要在地图上判断「这两头凭什么不能插」
                        fixes.add(
                            Fix(
                                s.key, null, Source.NONE, cr, d.detail,
                                refs = refs,
                                verdict = d.verdict
                            )
                        )
                        resetBurst()
                        continue
                    }

                    if (d.source.isLow) interpLow++ else interp++
                    fixes.add(
                        Fix(
                            s.key, d.geo, d.source, cr, d.detail, d.accuracy,
                            refs = refs,
                            verdict = d.verdict
                        )
                    )
                    burstStart = s.time
                    burstGeo = d.geo
                    burstAcc = d.accuracy
                    burstSource = d.source
                    burstVerdict = d.verdict
                    burstRefs = refs
                }

                // 只有一侧 —— 行程开头或结尾，短时间窗口内可用
                l >= 0 || r >= 0 -> {
                    // 连拍同样适用于单侧：一段连拍跨过行程边界时，后面几张别各自
                    // 往同一个锚点外推出一堆几乎相同的落点，直接跟上一张共用一处
                    val burstMerge = burstGeo != null && burstStart != null &&
                        abs(seconds(burstStart, s.time)) <= params.burstSeconds
                    if (burstMerge) {
                        val src = burstSource!!
                        if (src.isLow) interpLow++ else interp++
                        fixes.add(
                            Fix(
                                s.key, burstGeo, src, -1,
                                "与上一张连拍共用一处",
                                accuracyMeters = burstAcc,
                                refs = burstRefs,
                                verdict = burstVerdict
                            )
                        )
                        continue
                    }
                    resetBurst()
                    val near = if (l >= 0) l else r
                    val gap = abs(seconds(sorted[near].time, s.time))
                    if (gap <= params.edgeWindowSeconds) {
                        // 单侧没有任何位移信息：按「步行范围」把窗口等比折算成误差上界。
                        // 不引入速度常数 —— 全程只用时间与距离两个量。
                        val window = params.interpMaxSeconds.coerceAtLeast(1L)
                        val acc = max(
                            250.0,
                            min(
                                params.interpMaxMeters,
                                gap.toDouble() / window * params.interpMaxMeters
                            )
                        )
                        val low = acc > params.lowAccuracyMeters
                        if (low) edgeLow++ else edge++
                        fixes.add(
                            Fix(
                                s.key, sorted[near].geo,
                                if (low) Source.EDGE_LOW else Source.EDGE,
                                clusterOf[near],
                                "沿用最近一张的坐标（相隔 ${describeGap(gap)}）",
                                accuracyMeters = acc,
                                refs = listOf(sorted[near].key)
                            )
                        )
                        // 记下这一张，后面 3 分钟内的连拍直接跟它共用
                        sorted[near].geo?.let { g ->
                            burstStart = s.time
                            burstGeo = g
                            burstAcc = acc
                            burstSource = if (low) Source.EDGE_LOW else Source.EDGE
                            burstVerdict = null
                            burstRefs = listOf(sorted[near].key)
                        }
                    } else {
                        none++
                        fixes.add(
                            Fix(
                                s.key, null, Source.NONE, -1,
                                "只有一侧有坐标，且相隔 ${describeGap(gap)}，超出可信范围",
                                refs = listOf(sorted[near].key)
                            )
                        )
                    }
                }

                else -> {
                    resetBurst()
                    none++
                    fixes.add(Fix(s.key, null, Source.NONE, -1, "整段行程里没有任何坐标，无法推断"))
                }
            }
        }

        // 输出顺序还原成输入顺序，调用方才能按下标一一对上
        val order = timed.indices.associateBy { timed[it].key }
        val ordered = arrayOfNulls<Fix>(n)
        for (f in fixes) {
            val idx = order[f.key] ?: continue
            ordered[idx] = f
        }

        return Plan(
            fixes = ordered.mapIndexed { i, f ->
                f ?: Fix(timed[i].key, null, Source.NONE, -1, "未参与聚类")
            },
            segments = segments,
            originalCount = original,
            stayCount = stay,
            interpCount = interp,
            interpLowCount = interpLow,
            edgeCount = edge,
            edgeLowCount = edgeLow,
            noneCount = none,
            untimedCount = 0
        )
    }

    /** [decideGap] 的产出。内部用，不对外暴露 */
    private data class GapDecision(
        val source: Source,
        val geo: GeoPoint?,
        val accuracy: Double?,
        val detail: String,
        val verdict: GapVerdict
    )

    private fun refused(reason: String, verdict: GapVerdict) =
        GapDecision(Source.NONE, null, null, reason, verdict)

    /**
     * 两个锚点之间的空档要不要插、插了之后有多少误差。
     *
     * 判定本身全部委托给公开的 [verdictOf]，地图可视化用的是同一个函数 ——
     * 这样「地图上画成可插值」和「真的会写进去」不可能对不上。
     */
    private fun decideGap(
        from: Sample,
        to: Sample,
        cur: Sample,
        p: Params
    ): GapDecision {
        val a = from.geo!!
        val b = to.geo!!
        val dt = seconds(from.time, to.time)
        val dd = Geo.distanceMeters(a, b)
        val alpha = fraction(from.time, to.time, cur.time)
        val verdict = verdictOf(dt, dd, p)

        return when (verdict) {
            GapVerdict.CERTAIN -> GapDecision(
                Source.INTERP,
                lerp(a, b, alpha),
                max(30.0, dd / 2 + 30),
                "两侧锚点只差 ${describeDistance(dd)}，位置基本确定（同一处，不按步行上限卡）",
                verdict
            )

            GapVerdict.TOO_LONG -> refused(
                "空档跨了 ${describeGap(dt)}，超过步行范围设定的 ${describeGap(p.interpMaxSeconds)}，不插",
                verdict
            )

            GapVerdict.TOO_FAR -> refused(
                "两侧相距 ${describeDistance(dd)}，超过步行范围设定的 " +
                    "${describeDistance(p.interpMaxMeters)}，不插",
                verdict
            )

            GapVerdict.WALK -> {
                // 误差：越靠空档中点越不确定。κ 固定，不按速度分档
                val acc = max(30.0, min(alpha, 1 - alpha) * dd * WALK_KAPPA)
                val low = acc > p.lowAccuracyMeters
                val pct = (alpha * 100).roundToInt()
                GapDecision(
                    if (low) Source.INTERP_LOW else Source.INTERP,
                    lerp(a, b, alpha),
                    acc,
                    "步行范围 · 两侧相距 ${describeDistance(dd)}、隔 ${describeGap(dt)} · " +
                        "按时间插到 $pct% 处",
                    verdict
                )
            }
        }
    }

    /**
     * 相邻两个锚点该不该断开。
     *
     * v2.15 起**不按速度**：走得快慢不决定是不是同一个地方，
     * 而且速度是反推量，锚点一抖就变。只看两个能直接量出来的量：
     * 隔得太久（[Params.tBreakSeconds]）或离得太远（[Params.interpMaxMeters]）就切。
     */
    private fun shouldBreak(a: Sample, b: Sample, p: Params): Boolean {
        val ga = a.geo ?: return true
        val gb = b.geo ?: return true
        val dt = seconds(a.time, b.time)
        if (dt > p.tBreakSeconds) return true
        val d = Geo.distanceMeters(ga, gb)
        if (d > p.interpMaxMeters) return true
        // 同一秒里的多张（连拍）：距离近就当成同一处，否则断开
        if (dt <= 0L) return d > p.stayDiameter
        return false
    }

    private fun buildSegment(i: Int, idx: List<Int>, all: List<Sample>, p: Params): Segment {
        val pts = idx.mapNotNull { all[it].geo }
        val anchor = medianPoint(pts)
        val diameter = estimateDiameter(pts, anchor)
        return Segment(
            cluster = i,
            isStay = diameter <= p.stayDiameter,
            diameter = diameter,
            anchor = anchor,
            anchorCount = pts.size,
            memberCount = idx.size,
            start = all[idx.first()].time!!,
            end = all[idx.last()].time!!
        )
    }

    /**
     * 段的直径估计：`2 × 各点到中心距离的 75 分位`。
     *
     * 三个取舍：
     *
     * 1. **不用最大值**。室内靠 WiFi 定位时偶尔会飘出去几百米甚至几公里，
     *    一个这样的点就能把整段撑成「移动段」，于是这一整天本该共享坐标的照片
     *    全去插值了。取 75 分位能把这种孤立野点挡在外面。
     * 2. **不用精确两两距离**。那是 O(k²) 的三角函数，而这里只需要跟一个几百米的
     *    阈值比大小。估计值偏大，方向是「宁可判成移动段」—— 判错成移动段只是改用插值，
     *    判错成停留簇会把一批照片堆到同一个点，后者更糟。
     * 3. **只有两个点时退回最大值**。P75 在 2 个样本上会退化成最小值（永远 0），
     *    那正好把「两点相距 5 公里」判成停留簇，是最需要避免的错。
     */
    private fun estimateDiameter(pts: List<GeoPoint>, center: GeoPoint): Double {
        if (pts.size < 2) return 0.0
        val dists = pts.map { Geo.distanceMeters(center, it) }.sorted()
        if (dists.size == 2) return dists[1] * 2
        return dists[((dists.size - 1) * 0.75).toInt()] * 2
    }

    /**
     * 代表坐标：经度、纬度**分别**取中位数。
     *
     * 不用均值：静止时 GPS 会飘，一个偏出 200 米的野点就能把均值拉走一半；
     * 中位数对这种离群点免疫。代价是这个点可能不由任何一张真实照片贡献，
     * 但停留簇本身直径就在几百米内，这点误差可以忽略。
     */
    private fun medianPoint(pts: List<GeoPoint>): GeoPoint {
        if (pts.isEmpty()) return GeoPoint(0.0, 0.0)
        if (pts.size == 1) return pts[0]
        val lats = pts.map { it.lat }.sorted()
        val lons = pts.map { it.lon }.sorted()
        val m = pts.size / 2
        return GeoPoint(
            lat = if (pts.size % 2 == 0) (lats[m - 1] + lats[m]) / 2 else lats[m],
            lon = if (pts.size % 2 == 0) (lons[m - 1] + lons[m]) / 2 else lons[m]
        )
    }

    /**
     * 按时间比例插值。
     *
     * 经度差要先折到 [-180, 180] 的短路径上，否则跨 ±180 经线
     * （斐济、白令海峡）会插到地球另一边去。纬度不需要处理。
     */
    private fun lerp(a: GeoPoint, b: GeoPoint, t: Double): GeoPoint {
        var dLon = b.lon - a.lon
        if (dLon > 180.0) dLon -= 360.0
        if (dLon < -180.0) dLon += 360.0
        var lon = a.lon + dLon * t
        if (lon > 180.0) lon -= 360.0
        if (lon < -180.0) lon += 360.0
        return GeoPoint(a.lat + (b.lat - a.lat) * t, lon)
    }

    /** t 在 [ta, tb] 中的位置，0..1。时间差为 0 时取中点 */
    /**
     * t 在 [ta, tb] 之间的位置：0 = 完全在 ta，1 = 完全在 tb。
     *
     * 比例是 `(t − ta) / (tb − ta)`，也就是**按时间差加权** —— 离 ta 近就靠 ta，
     * 离 tb 近就靠 tb，不是机械取中点。
     *
     * 只有两端时间**完全相等**（span = 0）才退回中点，那种情况没有任何时间依据。
     * 注意别写成 `if (span <= 0) return 0.5`：`ta > tb`（传参顺序反了）时 span 是负数，
     * 但比值仍然是正数、能算对；把它当中点处理会让一批照片全落在正中间。
     */
    private fun fraction(ta: LocalDateTime?, tb: LocalDateTime?, t: LocalDateTime?): Double {
        val span = seconds(ta, tb).toDouble()
        if (span == 0.0) return 0.5
        return (seconds(ta, t).toDouble() / span).coerceIn(0.0, 1.0)
    }

    private fun seconds(a: LocalDateTime?, b: LocalDateTime?): Long {
        if (a == null || b == null) return 0L
        return Duration.between(a, b).seconds
    }

    /** 把秒数说成人话：`3 小时 20 分` */
    fun describeGap(seconds: Long): String {
        val s = abs(seconds)
        if (s < 60) return "$s 秒"
        if (s < 3600) return "${s / 60} 分钟"
        val h = s / 3600
        val m = (s % 3600) / 60
        return if (m == 0L) "$h 小时" else "$h 小时 $m 分"
    }

    /** 把米数说成人话：`850 米` / `3.2 km` */
    fun describeDistance(meters: Double): String {
        if (!meters.isFinite()) return "无限远"
        return if (meters < 1000) "${meters.roundToInt()} 米"
        else String.format(Locale.US, "%.1f km", meters / 1000)
    }
}
