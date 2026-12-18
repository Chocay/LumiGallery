package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import java.time.Duration
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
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
 * 1. **只用真实参考照片（无二级参考）**：仅原图相机 GPS（`ORIGINAL`）与用户手动选点
 *    作为参考锚点；此前自动推算写入的坐标（`INFERRED_*`）保留自身位置不被覆盖，但不参与传播。
 *    社交/截屏目录（如 `QQ`、`WeiXin`、`Screenshots`）默认不充当锚点，防止保存时间错位污染。
 * 2. **异常漂移与冷启动跳变过滤**：剔除短时间内突跳后迅速回弹的漂移点（含 `≤ 30s` 跳离 `> 500m`
 *    与 `≤ 30m` 跳离 `> 1km` 后回落原点）以及超高速孤立跳变。
 * 3. **局部停留簇 + 分档置信判定**：
 *    - **自动写入（高置信）**：
 *      - 同一停留簇共享（直径 `≤ stayDiameter`，默认 400m）；
 *      - 同地点双侧参考（`dd ≤ stayDiameter` 且 `dt ≤ certainStayMaxSeconds`，默认 8 小时）；
 *      - 步行插值（`≤ 30 分钟`、`≤ 2 km`）与短距离慢走（`≤ 60 分钟`、`≤ 1 km`），速度 `≤ maxWalkSpeedMps`
 *        且传播误差 `≤ lowAccuracyMeters`（默认 300m）；
 *      - 单侧邻近外推或双向失败空档中的不对称单侧回退：单点 `≤ 10 分钟`，稳定停留簇 `≤ 15 分钟`。
 *    - **低置信参考（绝不自动写入，仅逐条预览与地图选点建议）**：
 *      - 同地点长间隔（默认 `8~24 小时`）；
 *      - 双侧参考放宽窗口（默认 `≤ 4 小时`、`≤ 4 km`、`≤ 30 m/s`）及快移/大误差项；
 *      - 单侧参考及不对称回退放宽至 `edgeWindowSeconds`（默认 `30 分钟`）。
 * 4. **默认本机时区 + 连拍中点聚合**：缺失 `offset` 时按本机系统时区（如 `+08:00`）换算；
 *    `burstSeconds` 内的连拍按首尾时间中点共享一个落点与误差。
 */
object GpsCluster {

    /** 步行范围内「直线 vs 实际路线」的偏差系数 */
    const val WALK_KAPPA: Double = 0.30

    private val NON_ANCHOR_ALBUMS = setOf(
        "qq", "weixin", "wechat", "screenshots", "screenshot",
        "tim", "dingtalk", "download", "downloads", "weibo", "xhs", "rednote"
    )

    /** 社交保存与截屏目录通常改写了拍摄时间或位置不可靠，不作为全相册联动参考锚点 */
    fun isNonAnchorAlbum(albumName: String): Boolean =
        albumName.trim().lowercase() in NON_ANCHOR_ALBUMS

    data class Sample(
        val key: String,
        val time: LocalDateTime?,
        val geo: GeoPoint?,
        val offset: String? = null,
        val isAnchorCandidate: Boolean = geo?.isValid == true,
        val accuracyMeters: Double = 0.0,
        val isManualAnchor: Boolean = false
    )

    enum class Source(val tag: String, val label: String) {
        ORIGINAL("GPS", "原生位置"),
        STAY("INFERRED_STAY", "停留簇共享"),
        INTERP("INFERRED_INTERP", "移动段插值"),
        INTERP_LOW("INFERRED_INTERP_LOW", "移动段插值（低置信）"),
        EDGE("INFERRED_EDGE", "单侧外推"),
        EDGE_LOW("INFERRED_EDGE_LOW", "单侧外推（低置信）"),
        NONE("NONE", "无法推算");

        val isInferred: Boolean get() = this != ORIGINAL && this != NONE
        val isLow: Boolean get() = this == INTERP_LOW || this == EDGE_LOW

        /** 逐条预览标签统一使用推算方法名称，仅靠标签颜色区分高/低置信 */
        val methodLabel: String
            get() = when (this) {
                INTERP_LOW -> INTERP.label
                EDGE_LOW -> EDGE.label
                else -> label
            }
    }

    enum class GapVerdict {
        CERTAIN,
        WALK,
        TOO_LONG,
        TOO_FAR
    }

    /** 严格双门判定（用于公开语义与走廊归类） */
    fun verdictOf(dtSeconds: Long, ddMeters: Double, p: Params): GapVerdict = when {
        ddMeters <= p.stayDiameter -> GapVerdict.CERTAIN
        dtSeconds > p.interpMaxSeconds -> GapVerdict.TOO_LONG
        ddMeters > p.interpMaxMeters -> GapVerdict.TOO_FAR
        else -> GapVerdict.WALK
    }

    data class Fix(
        val key: String,
        val geo: GeoPoint?,
        val source: Source,
        val cluster: Int = -1,
        val detail: String? = null,
        val accuracyMeters: Double? = null,
        val refs: List<String> = emptyList(),
        val verdict: GapVerdict? = null,
        /** 参考跨度时间（秒）：双侧参考为两端相隔时长，单侧参考为距该侧锚点时长 */
        val gapSeconds: Long? = null,
        /** 双侧参考锚点之间的直线距离（米），单侧或无参考时为 null */
        val gapMeters: Double? = null
    ) {
        /** 仅高置信结果会自动写入；低置信只保留在预览与位置选点中作人工参考 */
        fun willWrite(writeLow: Boolean = false): Boolean =
            source.isInferred && geo != null && !source.isLow
    }

    /** 推断算法可调参数 */
    data class Params(
        /** 高置信步行范围：两端参考最长相隔多久（秒，默认 30 分钟） */
        val interpMaxSeconds: Long = 30 * 60,
        /** 高置信步行范围：两端参考最远相距多少（米，默认 2 公里） */
        val interpMaxMeters: Double = 2_000.0,
        /** 短距离慢走高置信：直线距离上限（米，默认 1 公里） */
        val slowWalkMaxMeters: Double = 1_000.0,
        /** 短距离慢走高置信：时间上限（秒，默认 60 分钟） */
        val slowWalkMaxSeconds: Long = 60 * 60,
        /** 停留簇直径上限（米，默认 400 米） */
        val stayDiameter: Double = 400.0,
        /** 宏观分段的最大时间断档（秒，默认 6 小时） */
        val tBreakSeconds: Long = 6 * 3600,
        /** 单侧外推及失败回退的最大参考窗口（秒，默认 30 分钟；超出高置信部分为低置信） */
        val edgeWindowSeconds: Long = 30 * 60,
        /** 高置信插值的最大允许误差半径（米，默认 300 米） */
        val lowAccuracyMeters: Double = 300.0,
        /** 连拍聚合窗口（秒，默认 90 秒） */
        val burstSeconds: Long = 90,
        /** 低置信双侧参考最长时间（秒，默认 4 小时） */
        val lowMaxSeconds: Long = 4 * 3600,
        /** 低置信双侧参考最远距离（米，默认 4 公里） */
        val lowMaxMeters: Double = 4_000.0,
        /** 高置信步行速度上限（m/s，默认 3.0 m/s） */
        val maxWalkSpeedMps: Double = 3.0,
        /** 合理移动速度上限（m/s，默认 30.0 m/s，超出拒绝） */
        val maxTransitSpeedMps: Double = 30.0,
        /** 同地点（<= stayDiameter）高置信最大时间跨度（秒，默认 8 小时） */
        val certainStayMaxSeconds: Long = 8 * 3600,
        /** 同地点（<= stayDiameter）低置信最大时间跨度（秒，默认 24 小时） */
        val certainLowMaxSeconds: Long = 24 * 3600,
        /** 单点参考单侧高置信窗口（秒，默认 10 分钟） */
        val edgeConfidentSeconds: Long = 10 * 60,
        /** 稳定停留簇端点单侧高置信窗口（秒，默认 15 分钟） */
        val stayEdgeConfidentSeconds: Long = 15 * 60,
        /** 地图展示时目标照片前后总共最多展示的外围/邻近参考张数（前后各占一半，默认 4 张） */
        val nearbyContextMaxTotal: Int = 4
    )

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

        fun plannedCount(writeLow: Boolean = false): Int = confidentCount

        val byKey: Map<String, Fix> by lazy(LazyThreadSafetyMode.NONE) {
            fixes.associateBy { it.key }
        }
    }

    /** 主入口；缺省时区默认取手机本机系统时区（如 +08:00） */
    fun plan(
        samples: List<Sample>,
        params: Params = Params(),
        defaultZone: ZoneId = ZoneId.systemDefault()
    ): Plan {
        if (samples.isEmpty()) return empty()

        val timed = samples.filter { it.time != null }
        val untimedKeys = samples.filter { it.time == null }.mapTo(HashSet()) { it.key }

        val result = planTimed(timed, params, defaultZone)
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

    private fun planTimed(timed: List<Sample>, params: Params, defaultZone: ZoneId): Plan {
        val n = timed.size
        if (n == 0) return empty()

        // 统一按各自 EXIF 偏移或手机系统默认时区（+08:00）换算到绝对时刻
        val timedWithEpoch = timed.map { it to effectiveEpochSecond(it, defaultZone) }
        val sortedPairs = timedWithEpoch.sortedWith(compareBy({ it.second }, { it.first.key }))
        val sorted = sortedPairs.map { it.first }
        val epochSecs = LongArray(n) { sortedPairs[it].second }

        // ---- 1) 区分「已有坐标」与「可作参考锚点」----
        val hasGeo = BooleanArray(n) { sorted[it].geo?.isValid == true }
        val isCandidate = BooleanArray(n) { hasGeo[it] && sorted[it].isAnchorCandidate }
        val outliers = detectOutliers(sorted, epochSecs, isCandidate, params)
        val isAnchor = BooleanArray(n) { isCandidate[it] && !outliers[it] }
        val anchorIdx = (0 until n).filter { isAnchor[it] }

        // ---- 2) 二级局部停留聚类 ----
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

        // ---- 3) 前后真实参考指针 ----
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

        // ---- 4) 段统计 ----
        val rawSegments = groups.mapIndexed { i, g -> buildSegment(i, g, sorted, params) }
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

        // ---- 5) 逐张推断 ----
        val resultByIdx = arrayOfNulls<Fix>(n)
        var original = 0
        var stay = 0
        var interp = 0
        var interpLow = 0
        var edge = 0
        var edgeLow = 0
        var none = 0

        fun edgeWindowForAnchor(anchorPos: Int): Long {
            val seg = segments.getOrNull(clusterOf[anchorPos])
            return if (seg != null && seg.isStay && seg.anchorCount >= 2) {
                params.stayEdgeConfidentSeconds
            } else {
                params.edgeConfidentSeconds
            }
        }

        var i = 0
        while (i < n) {
            val s = sorted[i]

            if (hasGeo[i]) {
                original++
                resultByIdx[i] = Fix(s.key, s.geo, Source.ORIGINAL, clusterOf[i], "原生位置")
                i++
                continue
            }

            if (s.geo != null) {
                none++
                resultByIdx[i] = Fix(s.key, null, Source.NONE, -1, "原生位置 (0,0) 无效")
                i++
                continue
            }

            val l = prevAnchor[i]
            val r = nextAnchor[i]

            // 同一秒（日期与时分秒完全一致）已有参考锚点时直接沿用该参考点：
            // 避免因另一侧锚点超出插值范围或连拍组中点偏移，导致同秒拍摄的另一张照片无法推算。
            val sameL = if (l >= 0 && epochSecs[l] == epochSecs[i] && sorted[l].geo != null) l else -1
            val sameR = if (r >= 0 && epochSecs[r] == epochSecs[i] && sorted[r].geo != null) r else -1
            val sameConflict = sameL >= 0 && sameR >= 0 &&
                Geo.distanceMeters(sorted[sameL].geo!!, sorted[sameR].geo!!) > params.stayDiameter
            val clSame = if (l >= 0 && r >= 0 && clusterOf[l] == clusterOf[r]) clusterOf[l] else -1
            val sameStaySeg = if (clSame >= 0) segments.getOrNull(clSame)?.takeIf { it.isStay } else null
            if (!sameConflict && (sameL >= 0 || sameR >= 0) && sameStaySeg == null) {
                val match = if (sameL >= 0) sameL else sameR
                val nearSample = sorted[match]
                edge++
                resultByIdx[i] = Fix(
                    s.key,
                    nearSample.geo,
                    Source.EDGE,
                    clusterOf[match],
                    "与同时刻参考照片共用位置",
                    accuracyMeters = max(30.0, nearSample.accuracyMeters + 30.0),
                    refs = listOf(nearSample.key),
                    gapSeconds = 0L
                )
                i++
                continue
            }

            when {
                l >= 0 && r >= 0 -> {
                    val cl = clusterOf[l]
                    val cr = clusterOf[r]
                    val seg = segments.getOrNull(cl)

                    if (cl == cr && seg != null && seg.isStay) {
                        stay++
                        val gapSecs = abs(epochSecs[r] - epochSecs[l])
                        val gapDist = Geo.distanceMeters(sorted[l].geo!!, sorted[r].geo!!)
                        resultByIdx[i] = Fix(
                            s.key, seg.anchor, Source.STAY, cl,
                            "同一地点 ${seg.anchorCount} 张照片共用位置",
                            accuracyMeters = seg.diameter / 2 + 30,
                            refs = groups[cl].map { sorted[it].key },
                            gapSeconds = gapSecs,
                            gapMeters = gapDist
                        )
                        i++
                        continue
                    }

                    // 收集同一空档内的连续连拍组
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
                    val gapSecs = abs(epochSecs[r] - epochSecs[l])
                    val gapDist = Geo.distanceMeters(sorted[l].geo!!, sorted[r].geo!!)
                    val burstDetail = "同组连拍（共 ${end - i + 1} 张）共用位置地点"

                    if (d.source != Source.NONE) {
                        for (k in i..end) {
                            if (d.source.isLow) interpLow++ else interp++
                            val detail = if (k == i) d.detail else burstDetail
                            resultByIdx[k] = Fix(
                                sorted[k].key, d.geo, d.source, cr, detail, d.accuracy,
                                refs = refs,
                                verdict = d.verdict,
                                gapSeconds = gapSecs,
                                gapMeters = gapDist
                            )
                        }
                    } else {
                        // 双向均超出范围时：若目标明显贴近其中一侧参考（非快速行程正中间），退回单侧邻近外推
                        val gapL = abs(midEpoch - epochSecs[l])
                        val gapR = abs(epochSecs[r] - midEpoch)
                        val near = if (gapL <= gapR) l else r
                        val nearGap = min(gapL, gapR)
                        val farGap = max(gapL, gapR)
                        val nearSample = sorted[near]
                        val nearGeo = nearSample.geo
                        val allowEdgeFallback = nearGap <= params.edgeWindowSeconds &&
                            farGap >= max(nearGap * 3L, 30 * 60L)

                        if (allowEdgeFallback && nearGeo != null) {
                            val acc = edgeAccuracy(nearSample.accuracyMeters, nearGap, params)
                            val confLimit = edgeWindowForAnchor(near)
                            val low = nearGap > confLimit
                            val src = if (low) Source.EDGE_LOW else Source.EDGE
                            val firstDetail = if (low) {
                                "贴近一侧参考位置（相隔 ${describeGap(nearGap)}）"
                            } else {
                                "贴近一侧参考位置（相隔 ${describeGap(nearGap)}）"
                            }
                            val nearRefs = listOf(nearSample.key)
                            for (k in i..end) {
                                if (low) edgeLow++ else edge++
                                resultByIdx[k] = Fix(
                                    sorted[k].key, nearGeo, src, clusterOf[near],
                                    if (k == i) firstDetail else burstDetail,
                                    accuracyMeters = acc,
                                    refs = nearRefs,
                                    gapSeconds = nearGap
                                )
                            }
                        } else {
                            for (k in i..end) {
                                none++
                                resultByIdx[k] = Fix(
                                    sorted[k].key, null, Source.NONE, cr, d.detail,
                                    refs = refs,
                                    verdict = d.verdict,
                                    gapSeconds = gapSecs,
                                    gapMeters = gapDist
                                )
                            }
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
                    val burstDetail = "同组连拍（共 ${end - i + 1} 张）共用位置地点"

                    if (gap <= params.edgeWindowSeconds && nearGeo != null) {
                        val acc = edgeAccuracy(nearSample.accuracyMeters, gap, params)
                        val confLimit = edgeWindowForAnchor(near)
                        val low = gap > confLimit
                        val src = if (low) Source.EDGE_LOW else Source.EDGE
                        val firstDetail = if (low) {
                            "仅单侧有参考位置（相隔 ${describeGap(gap)}）"
                        } else {
                            "仅单侧有参考位置（相隔 ${describeGap(gap)}）"
                        }
                        val refs = listOf(nearSample.key)

                        for (k in i..end) {
                            if (low) edgeLow++ else edge++
                            resultByIdx[k] = Fix(
                                sorted[k].key, nearGeo, src, clusterOf[near],
                                if (k == i) firstDetail else burstDetail,
                                accuracyMeters = acc,
                                refs = refs,
                                gapSeconds = gap
                            )
                        }
                    } else {
                        val refs = listOf(nearSample.key)
                        for (k in i..end) {
                            none++
                            resultByIdx[k] = Fix(
                                sorted[k].key, null, Source.NONE, -1,
                                "仅单侧有参考位置，相隔 ${describeGap(gap)} 超出可信范围",
                                refs = refs,
                                gapSeconds = gap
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

    private fun edgeAccuracy(nearAcc: Double, gapSeconds: Long, p: Params): Double {
        val window = p.interpMaxSeconds.coerceAtLeast(1L)
        return nearAcc + max(
            250.0,
            min(p.interpMaxMeters, gapSeconds.toDouble() / window * p.interpMaxMeters)
        )
    }

    /**
     * 漂移与异常跳变检测：
     * 1. 大尺度回弹：`<= 30 分钟` 跳离 `> 1 km` 后迅速回到出发地附近；
     * 2. 冷启动秒级回弹：`<= 30 秒` 内突然跳离 `> 500 m` 且 `<= 2 分钟` 内回到原点；
     * 3. 瞬间孤立超高速跳变：`<= 60 秒` 跳离 `> max(1.5km, maxTransitSpeedMps * dt)` 且连续剧烈跳离。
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
            if (sorted[cur].isManualAnchor) {
                lastValidPos = cur
                k++
                continue
            }
            if (lastValidPos < 0) {
                lastValidPos = cur
                k++
                continue
            }

            var matchedBounceEnd = -1
            val maxLook = min(candIdx.lastIndex, k + 2)
            for (j in (k + 1)..maxLook) {
                val endIdx = candIdx[j]
                val dtEnds = abs(epochSecs[endIdx] - epochSecs[lastValidPos])
                if (dtEnds > bounceMaxDt) break
                val dEnds = Geo.distanceMeters(sorted[lastValidPos].geo!!, sorted[endIdx].geo!!)
                if (dEnds <= returnDiam) {
                    val hasManualInSpan = (k until j).any { m -> sorted[candIdx[m]].isManualAnchor }
                    val farWideBounce = !hasManualInSpan && (k until j).all { m ->
                        val midGeo = sorted[candIdx[m]].geo!!
                        Geo.distanceMeters(sorted[lastValidPos].geo!!, midGeo) > 1_000.0 &&
                            Geo.distanceMeters(midGeo, sorted[endIdx].geo!!) > 1_000.0
                    }
                    val coldStartQuickBounce = !hasManualInSpan && dtEnds <= 120L && (k until j).all { m ->
                        val midIdx = candIdx[m]
                        val dtMid = abs(epochSecs[midIdx] - epochSecs[lastValidPos])
                        val midGeo = sorted[midIdx].geo!!
                        dtMid <= 30L &&
                            Geo.distanceMeters(sorted[lastValidPos].geo!!, midGeo) > 500.0 &&
                            Geo.distanceMeters(midGeo, sorted[endIdx].geo!!) > 500.0
                    }
                    if (farWideBounce || coldStartQuickBounce) {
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
                    "前后相隔 ${describeGap(dt)}，超过同一处可信上限",
                    GapVerdict.TOO_LONG
                )
                dt > p.certainStayMaxSeconds -> GapDecision(
                    Source.INTERP_LOW,
                    lerp(a, b, alpha),
                    anchorAcc + max(30.0, dd / 2 + 30),
                    "前后仅相距 ${describeDistance(dd)}，但相隔 ${describeGap(dt)}，可能曾离开后再返回",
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
        val strictWalk = baseVerdict == GapVerdict.WALK
        val slowWalk = dd <= p.slowWalkMaxMeters && dt <= p.slowWalkMaxSeconds

        if (strictWalk || slowWalk) {
            if (dt > 0L && speed > p.maxTransitSpeedMps) {
                return refused(
                    "前后相隔 ${describeGap(dt)} 却相距 ${describeDistance(dd)}，超出合理移动范围",
                    GapVerdict.TOO_FAR
                )
            }
            val acc = anchorAcc + max(30.0, min(alpha, 1.0 - alpha) * dd * WALK_KAPPA)
            val fast = dt > 0L && speed > p.maxWalkSpeedMps
            val low = fast || acc > p.lowAccuracyMeters
            val detail = when {
                fast -> "移动较快（相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}），建议核对"
                !strictWalk -> "慢行步行范围 · 前后相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}"
                else -> "步行范围 · 前后相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}"
            }
            return GapDecision(
                if (low) Source.INTERP_LOW else Source.INTERP,
                lerp(a, b, alpha),
                acc,
                detail,
                GapVerdict.WALK
            )
        }

        val withinLow = dt <= p.lowMaxSeconds && dd <= p.lowMaxMeters &&
            (dt <= 0L || speed <= p.maxTransitSpeedMps) &&
            (p.lowMaxSeconds > p.interpMaxSeconds || p.lowMaxMeters > p.interpMaxMeters)

        if (withinLow) {
            val acc = anchorAcc + max(30.0, min(alpha, 1.0 - alpha) * dd * WALK_KAPPA)
            return GapDecision(
                Source.INTERP_LOW,
                lerp(a, b, alpha),
                acc,
                "前后相距 ${describeDistance(dd)}，相隔 ${describeGap(dt)}",
                baseVerdict
            )
        }

        return when (baseVerdict) {
            GapVerdict.TOO_LONG -> refused(
                "前后相隔 ${describeGap(dt)}，超过步行 ${describeGap(p.interpMaxSeconds)}范围",
                GapVerdict.TOO_LONG
            )
            else -> refused(
                "前后相距 ${describeDistance(dd)}，超过步行 ${describeDistance(p.interpMaxMeters)}范围",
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

    private fun effectiveEpochSecond(s: Sample, defaultZone: ZoneId): Long =
        epochSecondOf(s.time, s.offset, defaultZone) ?: 0L

    /** 时区感知时间戳（秒）；缺省偏移按手机本机系统时区换算 */
    fun epochSecondOf(
        time: LocalDateTime?,
        offset: String?,
        defaultZone: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val t = time ?: return null
        val z = parseOffset(offset)
        return if (z != null) {
            OffsetDateTime.of(t, z).toEpochSecond()
        } else {
            t.atZone(defaultZone).toEpochSecond()
        }
    }

    /** 时区感知的时间差（秒）；缺省偏移按手机本机系统时区（如 +08:00）换算 */
    fun gapSeconds(
        a: Sample,
        b: Sample,
        defaultZone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val ta = a.time ?: return 0L
        val tb = b.time ?: return 0L
        return effectiveEpochSecond(b, defaultZone) - effectiveEpochSecond(a, defaultZone)
    }

    fun describeGap(seconds: Long): String {
        val s = abs(seconds)
        if (s < 60) return "$s 秒"
        if (s < 3600) return "${s / 60} 分钟"
        if (s > 48L * 3600L) {
            val d = s / 86_400L
            val h = (s % 86_400L) / 3600L
            return if (h == 0L) "$d 天" else "$d 天 $h 小时"
        }
        val h = s / 3600
        val m = (s % 3600) / 60
        return if (m == 0L) "$h 小时" else "$h 小时 $m 分"
    }

    fun describeDistance(meters: Double): String {
        if (!meters.isFinite()) return "无限远"
        return if (meters < 1000) "${meters.roundToInt()} 米"
        else String.format(Locale.US, "%.1f km", meters / 1000)
    }
}
