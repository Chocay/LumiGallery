package com.alpher.phototime.location

import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * **一张照片**的位置推断依据（v2.16）。
 *
 * v2.15 的全局方案图把整个相册的锚点、空档连线、所有落点画在一张图上，
 * 结果是「看得见全局、看不清某一张」。用户要的核对单位是**每一张照片**：
 * 打开这一张，只画它推断时真正参考的那几张带坐标照片（[refs]）、
 * 两端之间的插值走廊（[corridor]）、以及推出来的那个点（[inferred]），
 * 然后人自己判断「这两头之间是不是真的能走过去、这个点该不该信」。
 *
 * 参考照片不是地图另算的：`GpsCluster.plan` 在生成每条 [GpsCluster.Fix] 时
 * 就把实际用到的锚点 key 记在 [GpsCluster.Fix.refs] 里，这里只是查表。
 * 判定理由也直接取 [GpsCluster.Fix.verdict] —— 和「真正写不写」同一个来源。
 *
 * 全部纯函数，不碰 Android API / 高德 SDK，坐标一律 WGS-84。
 */
object GpsEvidence {

    /** 一张图上最多画几张参考照片。再多就只是互相压住的针 */
    const val MAX_REFS = 8

    /** 一张被参考的照片（原图自带坐标，是这次推断的依据） */
    data class RefPoint(
        val key: String,
        val wgs: GeoPoint,
        val title: String,
        val snippet: String,
        /** 仅时分（HH:mm），用于在地图缩略图下标出时刻 */
        val timeText: String = "",
        val epochSeconds: Long? = null
    )

    /** 走廊所属状态类别：与列表徽标一致（自动推断 / 低置信推断 / 无法推断） */
    enum class CorridorKind { AUTO, LOW, NONE }

    /** 两个参考锚点之间的插值走廊。三类状态共用同一动态流向线形，仅以状态色区分 */
    data class Corridor(
        val from: GeoPoint,
        val to: GeoPoint,
        val accepted: Boolean,
        val label: String,
        val kind: CorridorKind = if (accepted) CorridorKind.AUTO else CorridorKind.NONE
    )

    /** 这一张被推出来的位置 */
    data class Inferred(
        val wgs: GeoPoint,
        val willWrite: Boolean,
        val low: Boolean,
        /** 只有会写入的点才画误差圈，和落点预览口径一致 */
        val accuracyMeters: Double?,
        val title: String,
        val snippet: String,
        /**
         * 时间偏向：0 = 贴着参考 1，1 = 贴着参考 2，null = 没有两侧参考。
         *
         * 用来回答「这个点为什么落在这儿」—— 插值是按**时间差**加权的，
         * 不是两端取中点。把比例显示出来，用户才知道它是真按时间算的。
         */
        val bias: Double? = null
    ) {
        /** 「更靠近参考 1（62%）」这类说法；比例接近端点时换成更直白的描述 */
        val biasLabel: String?
            get() {
                val b = bias ?: return null
                val pct = (b * 100).roundToInt()
                return when {
                    pct <= 5 -> "拍摄时间接近参考照片 1"
                    pct >= 95 -> "拍摄时间接近参考照片 2"
                    b < 0.5 -> "拍摄时间更靠近参考照片 1（${100 - pct}%）"
                    else -> "拍摄时间更靠近参考照片 2（$pct%）"
                }
            }
    }

    data class Evidence(
        val targetKey: String,
        /** 文件名，显示在这一页最上面 */
        val title: String,
        /** 拍摄时间 + 当前状态 */
        val subtitle: String,
        val sourceLabel: String,
        val stateLabel: String,
        /** 一句话说清「凭什么这么推」或「为什么不推」 */
        val reason: String,
        val refs: List<RefPoint>,
        val corridor: Corridor?,
        val inferred: Inferred?,
        val willWrite: Boolean,
        val detail: String?,
        /** 参考照片总数（可能被 [MAX_REFS] 截断） */
        val refCount: Int,
        val refTruncated: Boolean,
        /**
         * 这张照片的拍摄时间（纯文本，不带状态）。
         *
         * 底栏要拿它当主标题；`subtitle` 里混了「会写入 / 原图坐标」这类状态词，
         * 直接从那里切字符串太脆，所以单独给一份。
         */
        val timeText: String = "无时间",
        /** 前后时间范围内的外围参考照片（不直接参与双点/单侧公式计算，用于辅助人工选点判断） */
        val contextRefs: List<RefPoint> = emptyList()
    ) {
        val isEmpty: Boolean get() = refs.isEmpty() && contextRefs.isEmpty() && inferred == null
    }

    private fun refPointOf(
        key: String,
        byKey: Map<String, GpsCluster.Sample>,
        plan: GpsCluster.Plan
    ): RefPoint? {
        val s = byKey[key] ?: return null
        // 坐标取 plan 里的 ORIGINAL 结果，和推断时用的锚点完全一致；
        // sample.geo 只是兜底（样本被外部改过、plan 里查不到时）
        val g = plan.byKey[key]?.geo ?: s.geo ?: return null
        if (!g.isValid) return null
        return RefPoint(
            key = key,
            wgs = g,
            title = "参考照片",
            snippet = "${timeLabel(s.time)} · ${Geo.format(g)}",
            timeText = s.time?.format(CLOCK_FMT).orEmpty(),
            epochSeconds = GpsCluster.epochSecondOf(s.time, s.offset)
        )
    }

    /**
     * 取某一张的推断依据。
     *
     * @param samples 与生成 [plan] 时**同一份**样本（整个相册），用来查参考照片的坐标和时间
     * @return 目标不在计划里时返回 null；存在但一条依据都没有时返回 [Evidence.isEmpty] 的证据
     */
    fun of(
        targetKey: String,
        name: String,
        samples: List<GpsCluster.Sample>,
        plan: GpsCluster.Plan,
        params: GpsCluster.Params,
        writeLow: Boolean,
        /** 用户在地图上手动拖过的位置：优先于自动推断值 */
        override: GeoPoint? = null,
        maxRefs: Int = MAX_REFS
    ): Evidence? {
        val fix = plan.byKey[targetKey] ?: return null
        val byKey = samples.associateBy { it.key }
        val targetSample = byKey[targetKey]

        val allRefs = fix.refs.distinct().mapNotNull { refPointOf(it, byKey, plan) }
        val limit = maxRefs.coerceAtLeast(1)
        val refs = allRefs.take(limit)

        // 外围参考照片：取目标前后时间窗（默认 max(tBreakSeconds, 6h)）内未进入核心 refs 的真实定位样本
        val coreKeys = allRefs.mapTo(HashSet()) { it.key }
        val targetEpoch = GpsCluster.epochSecondOf(targetSample?.time, targetSample?.offset)
        val anchorEpochs = allRefs.mapNotNull { it.epochSeconds }
        val minAnchorEpoch = anchorEpochs.minOrNull() ?: targetEpoch
        val maxAnchorEpoch = anchorEpochs.maxOrNull() ?: targetEpoch
        val contextRefs: List<RefPoint> = if (
            fix.source != GpsCluster.Source.ORIGINAL && minAnchorEpoch != null && maxAnchorEpoch != null
        ) {
            nearbyAround(
                targetKey = targetKey,
                minEpoch = minAnchorEpoch,
                maxEpoch = maxAnchorEpoch,
                candidates = samples.filter { it.isAnchorCandidate },
                excludedKeys = coreKeys,
                maxTotal = params.nearbyContextMaxTotal,
                maxWindowSeconds = maxOf(params.tBreakSeconds, 6 * 3600L),
                geoOf = { s -> plan.byKey[s.key]?.geo ?: s.geo },
                title = "外围参考照片"
            )
        } else {
            emptyList()
        }

        val verdict = fix.verdict
        val corridor = if (allRefs.size >= 2 && verdict != null) {
            val firstRef = allRefs.first()
            val lastRef = allRefs.last()
            val (a, b) = if ((firstRef.epochSeconds ?: Long.MIN_VALUE) <= (lastRef.epochSeconds ?: Long.MAX_VALUE)) {
                firstRef to lastRef
            } else {
                lastRef to firstRef
            }
            val dd = Geo.distanceMeters(a.wgs, b.wgs)
            val sa = byKey[a.key]
            val sb = byKey[b.key]
            val dt = if (sa != null && sb != null) {
                kotlin.math.abs(GpsCluster.gapSeconds(sa, sb))
            } else {
                kotlin.math.abs(seconds(sa?.time, sb?.time))
            }
            val accepted = fix.source != GpsCluster.Source.NONE
            val kind = when {
                fix.source == GpsCluster.Source.NONE -> CorridorKind.NONE
                fix.source.isLow -> CorridorKind.LOW
                else -> CorridorKind.AUTO
            }
            Corridor(
                from = a.wgs,
                to = b.wgs,
                accepted = accepted,
                label = if (accepted && (verdict == GpsCluster.GapVerdict.TOO_LONG ||
                        verdict == GpsCluster.GapVerdict.TOO_FAR)
                ) {
                    "前后相距 ${GpsCluster.describeDistance(dd)}，相隔 ${GpsCluster.describeGap(dt)}"
                } else {
                    corridorLabel(verdict, dt, dd, params)
                },
                kind = kind
            )
        } else null

        val willWrite = fix.willWrite()
        val stateLabel = when {
            // 手动拖过的位置不归算法解释，状态直接说「手动调整」
            override != null -> "手动调整 · 会写入"
            !fix.source.isInferred -> "原生位置"
            willWrite -> "会写入"
            fix.source.isLow -> "低置信 · 仅手动选点"
            else -> "不写入"
        }
        // 原图坐标不是「推出来的」，不该在这一页被画成推断落点
        val auto = fix.geo?.takeIf { it.isValid }
        // 时间偏向：目标在两端锚点之间的位置。只有两侧都有参考时才谈得上「偏向」
        val bias = if (allRefs.size >= 2 && targetSample != null) {
            val sa = byKey[allRefs.first().key]
            val sb = byKey[allRefs.last().key]
            if (sa != null && sb != null) biasOfSamples(sa, sb, targetSample)
            else biasOf(sa?.time, sb?.time, targetSample.time)
        } else null
        val inferred = if (!fix.source.isInferred) null else (override ?: auto)?.let { g ->
            val manual = override != null
            Inferred(
                wgs = g,
                willWrite = willWrite,
                low = fix.source.isLow,
                accuracyMeters = if (willWrite && !manual) fix.accuracyMeters else null,
                title = when {
                    manual -> "手动调整 · 会写入"
                    fix.source.isLow -> "${fix.source.label} · 仅手动选点"
                    else -> "${fix.source.label} · ${if (willWrite) "会写入" else "不写入"}"
                },
                snippet = buildString {
                    append(Geo.format(g))
                    if (!manual) {
                        fix.accuracyMeters?.let {
                            append(" · ±").append(GpsCluster.describeDistance(it))
                        }
                    }
                    append("\n").append(if (manual) "手动调整 · 会写入" else stateLabel)
                },
                bias = if (manual) null else bias
            )
        }

        val reason = when {
            fix.source == GpsCluster.Source.ORIGINAL -> "此照片已有位置信息，无需推算"
            fix.detail != null -> fix.detail!!
            else -> fix.source.label
        }

        return Evidence(
            targetKey = targetKey,
            title = name,
            subtitle = "${timeLabel(targetSample?.time)} · $stateLabel",
            sourceLabel = fix.source.label,
            stateLabel = stateLabel,
            reason = reason,
            refs = refs,
            corridor = corridor,
            inferred = inferred,
            willWrite = willWrite,
            detail = fix.detail,
            refCount = allRefs.size,
            timeText = timeLabel(targetSample?.time),
            refTruncated = allRefs.size > refs.size,
            contextRefs = contextRefs
        )
    }

    /**
     * 汇总多选照片「设为相同地点」时全部所参考的定位照片（按照片 key 去重并按时间排序），
     * 以及选区时间窗前后的外围参考照片。
     */
    fun forBatch(
        targetKeys: List<String>,
        name: String,
        samples: List<GpsCluster.Sample>,
        plan: GpsCluster.Plan,
        params: GpsCluster.Params,
        timeText: String = "同一地点"
    ): Evidence {
        val byKey = samples.associateBy { it.key }
        val targetSet = targetKeys.toHashSet()
        val dedupRefKeys = LinkedHashSet<String>()
        targetKeys.forEach { key ->
            plan.byKey[key]?.refs?.forEach { refKey ->
                if (refKey !in targetSet) dedupRefKeys.add(refKey)
            }
        }
        val allRefs = dedupRefKeys
            .mapNotNull { refPointOf(it, byKey, plan) }
            .sortedWith(
                compareBy<RefPoint> { it.epochSeconds ?: Long.MAX_VALUE }
                    .thenBy { it.key }
            )
        val coreKeys = allRefs.mapTo(HashSet()) { it.key }
        val targetEpochs = targetKeys.mapNotNull { key ->
            val s = byKey[key] ?: return@mapNotNull null
            GpsCluster.epochSecondOf(s.time, s.offset)
        }
        val anchorEpochs = allRefs.mapNotNull { it.epochSeconds }
        val spanEpochs = anchorEpochs + targetEpochs
        val minEpoch = spanEpochs.minOrNull()
        val maxEpoch = spanEpochs.maxOrNull()
        val contextRefs = if (minEpoch != null && maxEpoch != null) {
            nearbyAround(
                targetKey = "",
                minEpoch = minEpoch,
                maxEpoch = maxEpoch,
                candidates = samples.filter { it.isAnchorCandidate },
                excludedKeys = coreKeys + targetSet,
                maxTotal = params.nearbyContextMaxTotal,
                maxWindowSeconds = maxOf(params.tBreakSeconds, 6 * 3600L),
                geoOf = { s -> plan.byKey[s.key]?.geo ?: s.geo },
                title = "外围参考照片"
            )
        } else {
            emptyList()
        }
        val reason = when {
            allRefs.isNotEmpty() ->
                "已汇总所选 ${targetKeys.size} 张照片参考的 ${allRefs.size} 张定位照片（已去重）"
            contextRefs.isNotEmpty() ->
                "所选 ${targetKeys.size} 张照片暂无核心参考，已展示前后邻近参考照片"
            else ->
                "所选 ${targetKeys.size} 张照片前后暂无带坐标的参考照片，可直接在地图选点"
        }
        val batchKey = "batch:" + targetKeys.sorted().joinToString("|")
        return Evidence(
            targetKey = batchKey,
            title = name,
            subtitle = "$timeText · 批量选点",
            sourceLabel = "设为相同地点",
            stateLabel = "批量选点",
            reason = reason,
            refs = allRefs,
            corridor = null,
            inferred = null,
            willWrite = true,
            detail = reason,
            refCount = allRefs.size,
            refTruncated = false,
            timeText = timeText,
            contextRefs = contextRefs
        )
    }

    /**
     * 目标在两端参考之间的时间位置：0 = 贴着 from，1 = 贴着 to。
     *
     * 和 `GpsCluster` 插值用的是同一条公式，这里只是把它露出来显示 ——
     * 让用户看到「点确实偏向时间更近的那一端」，而不是两端取中点。
     * 任一端没有时间、或两端时间完全相同（span = 0）时返回 null：那时候没有偏向可言。
     */
    fun biasOf(from: LocalDateTime?, to: LocalDateTime?, t: LocalDateTime?): Double? {
        if (from == null || to == null || t == null) return null
        val span = Duration.between(from, to).seconds.toDouble()
        if (span == 0.0) return null
        return (Duration.between(from, t).seconds / span).coerceIn(0.0, 1.0)
    }

    private fun biasOfSamples(
        from: GpsCluster.Sample,
        to: GpsCluster.Sample,
        t: GpsCluster.Sample
    ): Double? {
        val span = GpsCluster.gapSeconds(from, to).toDouble()
        if (span == 0.0) return null
        return (GpsCluster.gapSeconds(from, t) / span).coerceIn(0.0, 1.0)
    }

    private fun corridorLabel(
        v: GpsCluster.GapVerdict,
        dt: Long,
        dd: Double,
        p: GpsCluster.Params
    ): String = when (v) {
        GpsCluster.GapVerdict.CERTAIN ->
            "前后照片仅相距 ${GpsCluster.describeDistance(dd)}，位于同一处"

        GpsCluster.GapVerdict.WALK ->
            "步行范围 · 相距 ${GpsCluster.describeDistance(dd)}，相隔 ${GpsCluster.describeGap(dt)}"

        GpsCluster.GapVerdict.TOO_LONG ->
            "跳过 · 相隔 ${GpsCluster.describeGap(dt)}，超过上限 " +
                GpsCluster.describeGap(p.interpMaxSeconds)

        GpsCluster.GapVerdict.TOO_FAR ->
            "跳过 · 相距 ${GpsCluster.describeDistance(dd)}，超过上限 " +
                GpsCluster.describeDistance(p.interpMaxMeters)
    }

    private fun timeLabel(t: LocalDateTime?): String =
        t?.format(TIME_FMT) ?: "无时间"

    /**
     * 30 米网格键，与地图缩略图聚类 `clusterRefs` 保持同一空间粒度，
     * 保证多张重合在同一处（±30m）的照片只算作 1 个位置。
     */
    internal fun locationCellKey(wgs: GeoPoint, cellMeters: Double = 30.0): Long {
        val cell = cellMeters / 111_320.0
        val gx = (wgs.lat / cell).toLong()
        val gy = (wgs.lon / cell).toLong()
        return (gx shl 32) xor (gy and 0xFFFF_FFFFL)
    }

    /**
     * 按时间轴收集 [minEpoch] 之前与 [maxEpoch] 之后各占总数一半的邻近**位置**（共最多 [maxTotal] 个位置）。
     * 同一 30m 位置内多张重合照片只占 1 个位置名额，并全部返回以便地图角标展示重合张数。
     * 「位置选点」的外围参考与「拍摄位置」的周边照片共用同一条检索逻辑。
     */
    fun nearbyAround(
        targetKey: String,
        minEpoch: Long,
        maxEpoch: Long,
        candidates: List<GpsCluster.Sample>,
        excludedKeys: Set<String> = emptySet(),
        maxTotal: Int = 4,
        maxWindowSeconds: Long? = null,
        geoOf: (GpsCluster.Sample) -> GeoPoint? = { it.geo },
        title: String = "外围参考照片"
    ): List<RefPoint> {
        val limitEach = (maxTotal.coerceAtLeast(0)) / 2
        if (limitEach == 0) return emptyList()
        val timed = candidates.asSequence()
            .filter { s -> s.key != targetKey && s.key !in excludedKeys && s.time != null }
            .mapNotNull { s ->
                val g = geoOf(s)?.takeIf { it.isValid } ?: return@mapNotNull null
                val ep = GpsCluster.epochSecondOf(s.time, s.offset) ?: return@mapNotNull null
                Triple(s, g, ep)
            }
            .toList()

        fun pickByPositions(
            ordered: Sequence<Triple<GpsCluster.Sample, GeoPoint, Long>>
        ): List<Triple<GpsCluster.Sample, GeoPoint, Long>> {
            val cells = LinkedHashSet<Long>(limitEach)
            val picked = ArrayList<Triple<GpsCluster.Sample, GeoPoint, Long>>()
            for (item in ordered) {
                val cell = locationCellKey(item.second)
                if (cell !in cells) {
                    if (cells.size >= limitEach) break
                    cells.add(cell)
                }
                picked.add(item)
            }
            return picked
        }

        val before = pickByPositions(
            timed.asSequence()
                .filter { (_, _, ep) ->
                    ep <= minEpoch && (maxWindowSeconds == null || (minEpoch - ep) <= maxWindowSeconds)
                }
                .sortedByDescending { it.third }
        ).asReversed()
        val after = pickByPositions(
            timed.asSequence()
                .filter { (_, _, ep) ->
                    ep >= maxEpoch && (maxWindowSeconds == null || (ep - maxEpoch) <= maxWindowSeconds)
                }
                .sortedBy { it.third }
        )
        return (before + after).distinctBy { it.first.key }.map { (s, g, ep) ->
            RefPoint(
                key = s.key,
                wgs = g,
                title = title,
                snippet = "${timeLabel(s.time)} · ${Geo.format(g)}",
                timeText = s.time?.format(CLOCK_FMT).orEmpty(),
                epochSeconds = ep
            )
        }
    }

    /**
     * 为「拍摄位置」单张查看模式收集前后总共最多 [maxTotal] 个位置（前后各占一半）的带坐标照片。
     */
    fun nearbyForPin(
        targetKey: String,
        targetTime: LocalDateTime?,
        targetOffset: String?,
        samples: List<GpsCluster.Sample>,
        maxTotal: Int = 4
    ): List<RefPoint> {
        val ep = GpsCluster.epochSecondOf(targetTime, targetOffset) ?: return emptyList()
        return nearbyAround(
            targetKey = targetKey,
            minEpoch = ep,
            maxEpoch = ep,
            candidates = samples,
            maxTotal = maxTotal,
            maxWindowSeconds = null,
            title = "邻近照片"
        )
    }

    private fun seconds(a: LocalDateTime?, b: LocalDateTime?): Long {
        if (a == null || b == null) return 0L
        return Duration.between(a, b).seconds
    }

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
}
