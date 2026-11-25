package com.alpher.phototime

import java.time.Duration
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 位置推断：以真实定位照片为参考，按时间轴把坐标传播给缺少位置的同类照片。
 *
 * ## 核心规则
 * 1. **只用真实参考照片（无二级参考）**：仅原图 GPS（`ORIGINAL`）与用户手动选点
 *    作为参考锚点；此前自动推算写入的照片（`INFERRED_*`）保留自身坐标不被覆盖，
 *    但不参与传播推算，避免误判链式放大。
 * 2. **漂移与野点剔除**：先识别短时间内远距离跳变并迅速回落的漂移点，不让室内
 *    WiFi/基站漂移切碎停留簇或拉偏邻近插值（其自身原图坐标仍保持不变）。
 * 3. **二级局部停留聚合 + 双门/速度插值**：先按宏观断档切段，再按空间紧凑度切出
 *    局部停留簇；移动段与跨段按时间、距离、速度双档判定：
 *    - 严格步行范围（默认 ≤ 30 分钟、≤ 2 公里、速度 ≤ 3.0 m/s）且误差 ≤ [Params.lowAccuracyMeters]：高置信写入；
 *    - 放宽步行范围（默认 ≤ 60 分钟、≤ 4 公里）或快速移动（3.0..30.0 m/s）或误差超阈值：标为低置信，默认不写；
 *    - 同处长间隔（≤ [Params.stayDiameter]）：8 小时内高置信、8~12 小时低置信、超 12 小时放弃；
 *    - 单侧外推：10 分钟内高置信、10~15 分钟低置信、超 15 分钟放弃。
 * 4. **连拍时间中点聚合**：[Params.burstSeconds] 内的连拍共用连拍时间中点的一次落点。
 *
 * 全部是纯函数，不碰 Android API，可以直接单测。
 */
object GpsCluster {

    /** 步行范围内「直线 vs 实际路线」的偏差系数 */
    const val WALK_KAPPA: Double = 0.30

    /**
     * 一个待推断的条目。
     *
     * [time] 为 EXIF 本地钟面时间（没有拍摄时间的传 null，不参与时间轴）。
     * 若带有时区偏移 [offset]（如 `"+08:00"`），会在比较时间差与排序时换算为绝对时刻，
     * 避免跨时区拍摄时多出或少算整小时；缺失偏移的照片沿用相册主时区偏移。
     */
    data class Sample(
        val key: String,
        val time: LocalDateTime?,
        val geo: GeoPoint?,
        val offset: String? = null,
        val isAnchorCandidate: Boolean = geo?.isValid == true,
        val accuracyMeters: Double = 0.0
    )

    /** 推断来源。tag 会被写进 EXIF 的 GPSProcessingMethod，用来事后溯源 */
    enum class Source(val tag: String, val label: String) {
        /** 原图已有位置，不改写 */
        ORIGINAL("GPS", "原图"),

        /** 同一停留地点共享坐标 —— 最可信的一档 */
        STAY("INFERRED_STAY", "停留簇共享"),

        /** 前后参考之间按时间线性插值 —— 移动段 */
        INTERP("INFERRED_INTERP", "移动段插值"),

        /** 同上，但置信度较低（误差大、速度较快或放宽范围）。默认不写 */
        INTERP_LOW("INFERRED_INTERP_LOW", "移动段插值（低置信）"),

        /** 只有一侧有参考，短时间窗口内沿用最近坐标 */
        EDGE("INFERRED_EDGE", "单侧外推"),

        /** 单侧外推但相隔较久，置信度较低。默认不写 */
        EDGE_LOW("INFERRED_EDGE_LOW", "单侧外推（低置信）"),

        /** 无法推断 */
        NONE("NONE", "无法推断");

        val isInferred: Boolean get() = this != ORIGINAL && this != NONE
        val isLow: Boolean get() = this == INTERP_LOW || this == EDGE_LOW
    }

    /**
     * 严格步行范围的判定结果。
     */
    enum class GapVerdict {
        /** 两端几乎贴着，位于同一处 */
        CERTAIN,
        /** 在步行范围内，按时间比例插值 */
        WALK,
        /** 时间跨度超出步行范围 */
        TOO_LONG,
        /** 直线距离超出步行范围 */
        TOO_FAR
    }

    /**
     * 双门判定：判断两张参考照片之间是否满足严格步行范围。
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
        /** 所属段号，-1 表示未归属 */
        val cluster: Int = -1,
        /** 给人看的推算依据 */
        val detail: String? = null,
        /** 误差半径（米） */
        val accuracyMeters: Double? = null,
        /** 推断时实际参考的照片 key 列表 */
        val refs: List<String> = emptyList(),
        /** 双门判定结果；停留簇 / 单侧外推 / 原图为 null */
        val verdict: GapVerdict? = null
    ) {
        fun willWrite(writeLow: Boolean): Boolean =
            source.isInferred && geo != null && (writeLow || !source.isLow)
    }

    /** 推断参数 */
    data class Params(
        /** 严格步行范围：两端参考最长相隔多久（秒） */
        val interpMaxSeconds: Long = 30 * 60,
        /** 严格步行范围：两端参考最远相距多少（米） */
        val interpMaxMeters: Double = 2_000.0,
        /** 停留簇直径上限：小于等于它视为同一地点（米） */
        val stayDiameter: Double = 400.0,
        /** 宏观分段的最大时间断档（秒） */
        val tBreakSeconds: Long = 6 * 3600,
        /** 单侧外推的最大时间窗口（秒） */
        val edgeWindowSeconds: Long = 15 * 60,
        /** 高置信插值的最大允许误差半径（米） */
        val lowAccuracyMeters: Double = 300.0,
        /** 连拍聚合窗口（秒） */
        val burstSeconds: Long = 90,
        /** 是否也将低置信结果写入文件 */
        val writeLowConfidence: Boolean = false,
        /** 低置信放宽系数：时间（默认 2 倍 -> 60 分钟） */
        val relaxSecondsFactor: Double = 2.0,
        /** 低置信放宽系数：距离（默认 2 倍 -> 4 公里） */
        val relaxMetersFactor: Double = 2.0,
        /** 高置信步行速度上限（m/s，约 10.8 km/h） */
        val maxWalkSpeedMps: Double = 3.0,
        /** 合理位移速度上限（m/s，约 108 km/h，超出视为跳变或超高速） */
        val maxTransitSpeedMps: Double = 30.0,
        /** 同地点（<= stayDiameter）高置信最大时间跨度（秒，默认 8 小时） */
        val certainStayMaxSeconds: Long = 8 * 3600,
        /** 同地点（<= stayDiameter）低置信最大时间跨度（秒，默认 12 小时） */
        val certainLowMaxSeconds: Long = 12 * 3600,
        /** 单侧外推高置信窗口（秒，默认 10 分钟） */
        val edgeConfidentSeconds: Long = 10 * 60
    )

    /** 聚出来的一个段 */
    data class Segment(
        val cluster: Int,
        val isStay: Boolean,
        val diameter: Double,
        val anchor: GeoPoint,
        val anchorCount: Int,
        val memberCount: Int,
        val start: LocalDateTime,
        val end: LocalDateTime
    )

    /** 一次完整的推断计划 */
    data class Plan(
        val fixes: List<Fix>,
        val segments: List<Segment>,
        val originalCount: Int,
        val stayCount: Int,
        val interpCount: Int,
        val interpLowCount: Int,
        val edgeCount: Int,
        val edgeLowCount: Int,
        val noneCount: Int,
        val untimedCount: Int
    ) {
        val confidentCount: Int get() = stayCount + interpCount + edgeCount
        val lowCount: Int get() = interpLowCount + edgeLowCount
        val fillableCount: Int get() = confidentCount + lowCount

        fun plannedCount(writeLow: Boolean): Int = confidentCount + if (writeLow) lowCount else 0

        val byKey: Map<String, Fix> by lazy(LazyThreadSafetyMode.NONE) {
            fixes.associateBy { it.key }
        }
    }

    /** 主入口 */
    fun plan(samples: List<Sample>, params: Params = Params()): Plan {
        if (samples.isEmpty()) return empty()

        val timed = samples.filter { it.time != null }
        val untimedKeys = samples.filter { it.time == null }.mapTo(HashSet()) { it.key }

        val result = planTimed(timed, params)
        if (untimedKeys.isEmpty()) return result

        val fixes = samples.map { s ->
            if (s.key in untimedKeys) {
                Fix(s.key, null, Source.NONE, -1, "缺少拍摄时间，无法推算位置")
            } else {
                result.byKey[s.key] ?: Fix(s.key, null, Source.NONE, -1, "未参与位置推算")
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
        val n = timed.size
        if (n == 0) return empty()

        // 统计主时区偏移，让缺少 OffsetTimeOriginal 的照片在同一基准下参与排序与时间差计算
        val defaultOffset = dominantOffset(timed)
        val timedWithEpoch = timed.map { it to effectiveEpochSecond(it, defaultOffset) }
        val sortedPairs = timedWithEpoch.sortedWith(compareBy({ it.second }, { it.first.key }))
        val sorted = sortedPairs.map { it.first }
        val epochSecs = LongArray(n) { sortedPairs[it].second }

        // ---- 1) 区分「已有坐标」和「可作参考锚点」----
        // hasGeo：原图或此前推算已带有效坐标，保留自身位置不被覆盖
        // isCandidate：仅真实 GPS / 手动选点可作为参考，不采用二级推算结果
        val hasGeo = BooleanArray(n) { sorted[it].geo?.isValid == true }
        val isCandidate = BooleanArray(n) { hasGeo[it] && sorted[it].isAnchorCandidate }
        val outliers = detectOutliers(sorted, epochSecs, isCandidate, params)
        val isAnchor = BooleanArray(n) { isCandidate[it] && !outliers[it] }
        val anchorIdx = (0 until n).filter { isAnchor[it] }

        // ---- 2) 二级聚类：先宏观断档切段，再按局部停留紧凑度切出独立停留簇 ----
        val macroRuns = ArrayList<MutableList<Int>>()
        for (idx in anchorIdx) {
            if (macroRuns.isEmpty()) {
                macroRuns.add(mutableListOf(idx))
                continue
            }
            val prev = macroRuns.last().last()
            if (shouldBreak(sorted[prev], epochSecs[prev], sorted[idx], epochSecs[idx], params)) {
                macroRuns.add(mutableListOf(idx))
            } else {
                macroRuns.last().add(idx)
            }
        }
        val groups = splitLocalStayClusters(macroRuns, sorted, params)

        val clusterOf = IntArray(n) { -1 }
        groups.forEachIndexed { i, g -> g.forEach { clusterOf[it] = i } }

        // ---- 3) 前后真实参考指针（O(n)）----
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

        // ---- 4) 每段算出直径与中心坐标 ----
        val rawSegments = groups.mapIndexed { i, g -> buildSegment(i, g, sorted, params) }

        // ---- 5) 段内成员数统计 ----
        val memberCounts = IntArray(groups.size)
        for (i in 0 until n) {
            val c = when {
                isAnchor[i] -> clusterOf[i]
                hasGeo[i] -> -1
                else -> {
                    val l = prevAnchor[i]
                    val r = nextAnchor[i]
                    when {
                        l >= 0 && r >= 0 -> {
                            val cl = clusterOf[l]
                            val cr = clusterOf[r]
                            if (cl == cr) cl
                            else if ((epochSecs[i] - epochSecs[l]) <= (epochSecs[r] - epochSecs[i])) cl else cr
                        }
                        l >= 0 -> clusterOf[l]
                        r >= 0 -> clusterOf[r]
                        else -> -1
                    }
                }
            }
            if (c >= 0) memberCounts[c]++
        }
        val segments = rawSegments.map { it.copy(memberCount = memberCounts[it.cluster]) }

        // ---- 6) 逐张推断（含连拍时间中点聚合）----
        val resultByIdx = arrayOfNulls<Fix>(n)
        var original = 0
        var stay = 0
        var interp = 0
        var interpLow = 0
        var edge = 0
        var edgeLow = 0
        var none = 0

        var i = 0
        while (i < n) {
            val s = sorted[i]

            if (hasGeo[i]) {
                original++
                resultByIdx[i] = Fix(s.key, s.geo, Source.ORIGINAL, clusterOf[i], "原图坐标")
                i++
                continue
            }

            if (s.geo != null) {
                none++
                resultByIdx[i] = Fix(s.key, null, Source.NONE, -1, "原图坐标 (0,0) 无效")
                i++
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
                        stay++
                        resultByIdx[i] = Fix(
                            s.key, seg.anchor, Source.STAY, cl,
                            "同一地点 ${seg.anchorCount} 张照片共用位置",
                            accuracyMeters = seg.diameter / 2 + 30,
                            refs = groups[cl].map { sorted[it].key }
                        )
                        i++
                        continue
                    }

                    // 收集同一空档内的连续连拍组（与组首照片相隔 <= burstSeconds 且同处相同前后参考对）
                    var end = i
                    while (end + 1 < n) {
                        val nx = end + 1
                        if (hasGeo[nx] || sorted[nx].geo != null) break
                        if (prevAnchor[nx] != l || nextAnchor[nx] != r) break
                        if (abs(epochSecs[nx] - epochSecs[i]) > params.burstSeconds) break
                        end = nx
                    }

                    val midEpoch = (epochSecs[i] + epochSecs[end]) / 2L
                    val d = decideGap(sorted[l], epochSecs[l], sorted[r], epochSecs[r], midEpoch, params)
                    val refs = listOf(sorted[l].key, sorted[r].key)

                    for (k in i..end) {
                        val sk = sorted[k]
                        if (d.source == Source.NONE) {
                            none++
                            resultByIdx[k] = Fix(
                                sk.key, null, Source.NONE, cr, d.detail,
                                refs = refs,
                                verdict = d.verdict
                            )
                        } else {
                            if (d.source.isLow) interpLow++ else interp++
                            val detail = if (k == i) d.detail else "与上一张连拍共用位置"
                            resultByIdx[k] = Fix(
                                sk.key, d.geo, d.source, cr, detail, d.accuracy,
                                refs = refs,
                                verdict = d.verdict
                            )
                        }
                    }
                    i = end + 1
                }

                l >= 0 || r >= 0 -> {
                    val near = if (l >= 0) l else r
                    var end = i
                    while (end + 1 < n) {
                        val nx = end + 1
                        if (hasGeo[nx] || sorted[nx].geo != null) break
                        val nNear = if (prevAnchor[nx] >= 0) prevAnchor[nx] else nextAnchor[nx]
                        if (prevAnchor[nx] >= 0 && nextAnchor[nx] >= 0) break
                        if (nNear != near) break
                        if (abs(epochSecs[nx] - epochSecs[i]) > params.burstSeconds) break
                        end = nx
                    }

                    val midEpoch = (epochSecs[i] + epochSecs[end]) / 2L
                    val gap = abs(epochSecs[near] - midEpoch)
                    val nearSample = sorted[near]
                    val nearGeo = nearSample.geo

                    if (gap <= params.edgeWindowSeconds && nearGeo != null) {
                        val window = params.interpMaxSeconds.coerceAtLeast(1L)
                        val acc = nearSample.accuracyMeters + max(
                            250.0,
                            min(
                                params.interpMaxMeters,
                                gap.toDouble() / window * params.interpMaxMeters
                            )
                        )
                        val low = gap > params.edgeConfidentSeconds
                        val src = if (low) Source.EDGE_LOW else Source.EDGE
                        val firstDetail = if (low) {
                            "仅单侧有位置参考（相隔 ${describeGap(gap)}），误差可能较大"
                        } else {
                            "仅单侧有位置参考（相隔 ${describeGap(gap)}）"
                        }
                        val refs = listOf(nearSample.key)

                        for (k in i..end) {
                            val sk = sorted[k]
                            if (low) edgeLow++ else edge++
                            resultByIdx[k] = Fix(
                                sk.key, nearGeo, src, clusterOf[near],
                                if (k == i) firstDetail else "与上一张连拍共用位置",
                                accuracyMeters = acc,
                                refs = refs
                            )
                        }
                    } else {
                        val refs = listOf(nearSample.key)
                        for (k in i..end) {
                            none++
                            resultByIdx[k] = Fix(
                                sorted[k].key, null, Source.NONE, -1,
                                "仅单侧有位置参考，相隔 ${describeGap(gap)} 超出可信范围",
                                refs = refs
                            )
                        }
                    }
                    i = end + 1
                }

                else -> {
                    none++
                    resultByIdx[i] = Fix(s.key, null, Source.NONE, -1, "当前范围内没有可参考的定位照片")
                    i++
                }
            }
        }

        // 输出顺序还原成输入顺序
        val byKey = HashMap<String, Fix>(n * 2)
        for (idx in 0 until n) {
            resultByIdx[idx]?.let { byKey[sorted[idx].key] = it }
        }
        val ordered = timed.map { Fix(it.key, null, Source.NONE, -1, "未参与聚类").let { fb -> byKey[it.key] ?: fb } }

        return Plan(
            fixes = ordered,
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

    /**
     * 漂移与异常跳变检测。
     *
     * 仅标记“短时间内跳离 > 1km 后又回到原位置附近”，或“瞬间不可能的高速孤立跳变”
     * 的参考点，使其不参与停留聚合和邻近插值（其自身原图坐标仍保持不变）。
     */
    private fun detectOutliers(
        sorted: List<Sample>,
        epochSecs: LongArray,
        isCandidate: BooleanArray,
        p: Params
    ): BooleanArray {
        val n = sorted.size
        val outlier = BooleanArray(n)
        val candIdx = (0 until n).filter { isCandidate[it] }
        if (candIdx.size < 3) return outlier

        val returnDiam = max(p.stayDiameter, 500.0)
        val bounceMaxDt = max(p.interpMaxSeconds, 30 * 60L)

        var k = 0
        var lastValidPos = -1
        while (k < candIdx.size) {
            val cur = candIdx[k]
            if (lastValidPos < 0) {
                lastValidPos = cur
                k++
                continue
            }

            // 检查未来最多 2 个点，看是否构成「离开 > 1km 后迅速回到出发地附近」的抖动回弹
            var matchedBounceEnd = -1
            val maxLook = min(candIdx.lastIndex, k + 2)
            for (j in (k + 1)..maxLook) {
                val endIdx = candIdx[j]
                val dtEnds = abs(epochSecs[endIdx] - epochSecs[lastValidPos])
                if (dtEnds > bounceMaxDt) break
                val dEnds = Geo.distanceMeters(sorted[lastValidPos].geo!!, sorted[endIdx].geo!!)
                if (dEnds <= returnDiam) {
                    val allFar = (k until j).all { m ->
                        val midGeo = sorted[candIdx[m]].geo!!
                        Geo.distanceMeters(sorted[lastValidPos].geo!!, midGeo) > 1_000.0 &&
                            Geo.distanceMeters(midGeo, sorted[endIdx].geo!!) > 1_000.0
                    }
                    if (allFar) {
                        matchedBounceEnd = j
                        break
                    }
                }
            }

            if (matchedBounceEnd >= 0) {
                for (m in k until matchedBounceEnd) {
                    outlier[candIdx[m]] = true
                }
                lastValidPos = candIdx[matchedBounceEnd]
                k = matchedBounceEnd + 1
                continue
            }

            // 瞬间孤立跳变检查：<= 60 秒突跳 > 1.5km 且与下一张继续剧烈跳离
            if (k + 1 < candIdx.size) {
                val nextIdx = candIdx[k + 1]
                val dtPrev = abs(epochSecs[cur] - epochSecs[lastValidPos])
                val dPrev = Geo.distanceMeters(sorted[lastValidPos].geo!!, sorted[cur].geo!!)
                val dNext = Geo.distanceMeters(sorted[cur].geo!!, sorted[nextIdx].geo!!)
                if (dtPrev in 1L..60L && dPrev > max(1_500.0, p.maxTransitSpeedMps * dtPrev) && dNext > 1_500.0) {
                    outlier[cur] = true
                    k++
                    continue
                }
            }

            lastValidPos = cur
            k++
        }
        return outlier
    }

    /**
     * 在宏观连续段内部按局部停留紧凑度细分。
     *
     * 保留「停留 A -> 步行 800m -> 停留 B」为两个独立停留簇，避免整段撑大成大移动段；
     * 同时把多点停留簇末尾或单次的轻度 GPS 漂移（<= 1.5 × stayDiameter）吸收进当前簇。
     */
    private fun splitLocalStayClusters(
        macroRuns: List<List<Int>>,
        sorted: List<Sample>,
        p: Params
    ): List<MutableList<Int>> {
        val result = ArrayList<MutableList<Int>>()
        for (run in macroRuns) {
            if (run.size <= 1) {
                result.add(run.toMutableList())
                continue
            }
            var cur = mutableListOf(run[0])
            for (idxPos in 1 until run.size) {
                val x = run[idxPos]
                val curPts = cur.mapNotNull { sorted[it].geo }
                val curCenter = medianPoint(curPts)
                val xGeo = sorted[x].geo!!
                val distToCenter = Geo.distanceMeters(curCenter, xGeo)

                val candPts = curPts + xGeo
                val candCenter = medianPoint(candPts)
                val candDiam = estimateDiameter(candPts, candCenter)

                val compactJoin = if (cur.size == 1) {
                    distToCenter <= p.stayDiameter
                } else {
                    distToCenter <= p.stayDiameter * 0.5 && candDiam <= p.stayDiameter
                }

                // 孤立单次轻微漂移：当前已是成熟停留簇（>= 2 点且直径达标），
                // 偏离 <= 1.5 倍停留直径且紧接没有锚点或下一张立刻回到原地
                val nextReturns = idxPos + 1 >= run.size ||
                    Geo.distanceMeters(curCenter, sorted[run[idxPos + 1]].geo!!) <= p.stayDiameter * 0.65
                val driftAbsorb = cur.size >= 2 &&
                    estimateDiameter(curPts, curCenter) <= p.stayDiameter &&
                    distToCenter <= p.stayDiameter * 1.5 &&
                    nextReturns

                if (compactJoin || driftAbsorb) {
                    cur.add(x)
                } else {
                    result.add(cur)
                    cur = mutableListOf(x)
                }
            }
            result.add(cur)
        }
        return result
    }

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
     * 两端参考照片之间的推算判定：
     * - 同处贴近（<= stayDiameter）：8h 内高置信、8..12h 低置信、超 12h 拒绝；
     * - 严格步行范围（<= interpMaxSeconds 且 <= interpMaxMeters）：按速度和传播误差判定高/低置信；
     * - 放宽步行范围（默认 2 倍上限内）且速度合理（<= maxTransitSpeedMps）：降级低置信插值；
     * - 超出上限或瞬间高速跳变：拒绝并说明原因。
     */
    private fun decideGap(
        from: Sample,
        fromEpoch: Long,
        to: Sample,
        toEpoch: Long,
        curEpoch: Long,
        p: Params
    ): GapDecision {
        val a = from.geo!!
        val b = to.geo!!
        val dt = abs(toEpoch - fromEpoch)
        val dd = Geo.distanceMeters(a, b)
        val alpha = fractionByEpoch(fromEpoch, toEpoch, curEpoch)
        val anchorAcc = (1.0 - alpha) * from.accuracyMeters + alpha * to.accuracyMeters
        val baseVerdict = verdictOf(dt, dd, p)

        if (baseVerdict == GapVerdict.CERTAIN) {
            return when {
                dt > p.certainLowMaxSeconds -> refused(
                    "前后参考相隔 ${describeGap(dt)}，超过同一处可信上限",
                    GapVerdict.TOO_LONG
                )
                dt > p.certainStayMaxSeconds -> GapDecision(
                    Source.INTERP_LOW,
                    lerp(a, b, alpha),
                    anchorAcc + max(30.0, dd / 2 + 30),
                    "前后参考仅相距 ${describeDistance(dd)}，但相隔 ${describeGap(dt)}，可能曾离开后再返回",
                    GapVerdict.CERTAIN
                )
                else -> GapDecision(
                    Source.INTERP,
                    lerp(a, b, alpha),
                    anchorAcc + max(30.0, dd / 2 + 30),
                    "前后照片仅相距 ${describeDistance(dd)}，位于同一处",
                    GapVerdict.CERTAIN
                )
            }
        }

        val speed = if (dt > 0L) dd / dt.toDouble() else Double.POSITIVE_INFINITY
        if (dt > 0L && speed > p.maxTransitSpeedMps && baseVerdict == GapVerdict.WALK) {
            return refused(
                "前后相隔 ${describeGap(dt)} 却相距 ${describeDistance(dd)}，超出合理移动范围",
                GapVerdict.TOO_FAR
            )
        }

        if (baseVerdict == GapVerdict.WALK) {
            val acc = anchorAcc + max(30.0, min(alpha, 1.0 - alpha) * dd * WALK_KAPPA)
            val fast = dt > 0L && speed > p.maxWalkSpeedMps
            val low = fast || acc > p.lowAccuracyMeters
            val detail = if (fast) {
                "移动较快（相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}），建议核对"
            } else {
                "步行范围 · 前后相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}"
            }
            return GapDecision(
                if (low) Source.INTERP_LOW else Source.INTERP,
                lerp(a, b, alpha),
                acc,
                detail,
                GapVerdict.WALK
            )
        }

        // 放宽步行范围（仅在未超合理交通速度上限、且在放宽倍数范围内时提供低置信）
        val relaxMaxSeconds = (p.interpMaxSeconds * p.relaxSecondsFactor).toLong()
        val relaxMaxMeters = p.interpMaxMeters * p.relaxMetersFactor
        val withinRelax = dt <= relaxMaxSeconds && dd <= relaxMaxMeters &&
            (dt <= 0L || speed <= p.maxTransitSpeedMps) &&
            (relaxMaxSeconds > p.interpMaxSeconds || relaxMaxMeters > p.interpMaxMeters)

        if (withinRelax) {
            val acc = anchorAcc + max(30.0, min(alpha, 1.0 - alpha) * dd * WALK_KAPPA)
            return GapDecision(
                Source.INTERP_LOW,
                lerp(a, b, alpha),
                acc,
                "接近步行范围上限 · 前后相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}",
                baseVerdict
            )
        }

        return when (baseVerdict) {
            GapVerdict.TOO_LONG -> refused(
                "前后相隔 ${describeGap(dt)}，超过步行范围上限（${describeGap(p.interpMaxSeconds)}）",
                GapVerdict.TOO_LONG
            )
            else -> refused(
                "前后相距 ${describeDistance(dd)}，超过步行范围上限（${describeDistance(p.interpMaxMeters)}）",
                GapVerdict.TOO_FAR
            )
        }
    }

    private fun shouldBreak(
        a: Sample,
        aEpoch: Long,
        b: Sample,
        bEpoch: Long,
        p: Params
    ): Boolean {
        val ga = a.geo ?: return true
        val gb = b.geo ?: return true
        val dt = abs(bEpoch - aEpoch)
        if (dt > p.tBreakSeconds) return true
        val d = Geo.distanceMeters(ga, gb)
        if (d > p.interpMaxMeters) return true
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

    private fun estimateDiameter(pts: List<GeoPoint>, center: GeoPoint): Double {
        if (pts.size < 2) return 0.0
        val dists = pts.map { Geo.distanceMeters(center, it) }.sorted()
        if (dists.size == 2) return dists[1] * 2
        return dists[((dists.size - 1) * 0.75).toInt()] * 2
    }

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

    private fun lerp(a: GeoPoint, b: GeoPoint, t: Double): GeoPoint {
        var dLon = b.lon - a.lon
        if (dLon > 180.0) dLon -= 360.0
        if (dLon < -180.0) dLon += 360.0
        var lon = a.lon + dLon * t
        if (lon > 180.0) lon -= 360.0
        if (lon < -180.0) lon += 360.0
        return GeoPoint(a.lat + (b.lat - a.lat) * t, lon)
    }

    private fun fractionByEpoch(fromEpoch: Long, toEpoch: Long, curEpoch: Long): Double {
        val span = (toEpoch - fromEpoch).toDouble()
        if (span == 0.0) return 0.5
        return ((curEpoch - fromEpoch).toDouble() / span).coerceIn(0.0, 1.0)
    }

    private fun parseOffset(raw: String?): ZoneOffset? {
        val s = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { ZoneOffset.of(s) }.getOrNull()
    }

    private fun dominantOffset(samples: List<Sample>): ZoneOffset {
        val counts = HashMap<ZoneOffset, Int>()
        for (s in samples) {
            val z = parseOffset(s.offset) ?: continue
            counts[z] = (counts[z] ?: 0) + 1
        }
        return counts.maxByOrNull { it.value }?.key ?: ZoneOffset.UTC
    }

    private fun effectiveEpochSecond(s: Sample, defaultOffset: ZoneOffset): Long {
        val t = s.time ?: return 0L
        val z = parseOffset(s.offset) ?: defaultOffset
        return OffsetDateTime.of(t, z).toEpochSecond()
    }

    /** 时区感知的时间差（秒）；当两端均无时区偏移时退回本地钟面差 */
    fun gapSeconds(a: Sample, b: Sample): Long {
        val ta = a.time ?: return 0L
        val tb = b.time ?: return 0L
        val oa = parseOffset(a.offset)
        val ob = parseOffset(b.offset)
        return if (oa != null && ob != null) {
            Duration.between(
                OffsetDateTime.of(ta, oa).toInstant(),
                OffsetDateTime.of(tb, ob).toInstant()
            ).seconds
        } else {
            Duration.between(ta, tb).seconds
        }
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
