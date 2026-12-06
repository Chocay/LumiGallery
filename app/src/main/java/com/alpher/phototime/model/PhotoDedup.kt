package com.alpher.phototime.model

import java.time.LocalDateTime
import java.util.Locale

/**
 * 相似照片去重灵敏度档位：
 * - [STRICT]：仅完全一致或极轻度重压缩；
 * - [NORMAL]：同画面重压缩、曝光微调、副本（默认）；
 * - [BURST]：同场景连拍、角度/构图微移。
 */
enum class DedupSensitivity(
    val label: String,
    val desc: String,
    val maxDistance: Int
) {
    STRICT("严格一致", "仅完全相同或极轻度重压缩", 12),
    NORMAL("高度相似", "同画面重压缩、微调或重复副本", VisualSimilarity.VERY_SIMILAR_DIST),
    BURST("连拍相似", "同场景连拍或角度微移", VisualSimilarity.CLUSTER_CHAIN_MAX_DIST)
}

/**
 * 一组重复/高度相似照片。
 *
 * [items] 已按「推荐保留项排首位，其余按体积降序」排列。
 */
data class DedupGroup(
    val id: String,
    val items: List<PhotoItem>,
    val keepPath: String,
    val maxPairDistance: Int
) {
    val duplicateCount: Int get() = (items.size - 1).coerceAtLeast(0)
    val reclaimableBytes: Long
        get() = items.sumOf { if (it.path == keepPath) 0L else it.sizeBytes }
    val latestTime: LocalDateTime?
        get() = items.mapNotNull { it.displayTime }.maxOrNull()
}

/**
 * 相册去重分析结果。
 */
data class DedupResult(
    val sensitivity: DedupSensitivity,
    val groups: List<DedupGroup>,
    val scannedCount: Int
) {
    val totalDuplicateCount: Int get() = groups.sumOf { it.duplicateCount }
    val totalReclaimableBytes: Long get() = groups.sumOf { it.reclaimableBytes }

    /** 默认全选所有组内除「推荐保留」以外的待清理照片 */
    fun defaultDeletePaths(): Set<String> = buildSet {
        for (g in groups) {
            for (item in g.items) {
                if (item.path != g.keepPath) add(item.path)
            }
        }
    }
}

/**
 * 纯 Kotlin 重复/高度相似照片聚类与保留推荐引擎（JVM 可直接单测）。
 */
object PhotoDedup {

    fun analyze(
        items: List<PhotoItem>,
        sensitivity: DedupSensitivity = DedupSensitivity.NORMAL
    ): DedupResult {
        if (items.size <= 1) {
            return DedupResult(sensitivity = sensitivity, groups = emptyList(), scannedCount = items.size)
        }
        // 只对已提取视觉指纹的条目做视觉去重，并优先以画质/体积更好的作为聚类种子
        val withSig = items
            .filter { it.visualSig != null }
            .sortedWith(keepPriorityComparator())
        val n = withSig.size
        if (n <= 1) {
            return DedupResult(sensitivity = sensitivity, groups = emptyList(), scannedCount = items.size)
        }

        val maxDist = sensitivity.maxDistance
        val diameterGuard = (maxDist * 1.35f).toInt().coerceAtLeast(maxDist)
        val sigs = Array(n) { withSig[it].visualSig!! }
        val visited = BooleanArray(n)

        // > 2500 张时用 4 段 16-bit dHash LSH 桶索引加速候选查找
        val buckets: Array<HashMap<Int, MutableList<Int>>>? = if (n > 2500) {
            Array(4) { band ->
                val shift = band * 16
                HashMap<Int, MutableList<Int>>(n).apply {
                    for (i in 0 until n) {
                        val key = ((sigs[i].dHash ushr shift) and 0xFFFFL).toInt()
                        getOrPut(key) { ArrayList(4) }.add(i)
                    }
                }
            }
        } else null

        val groups = ArrayList<DedupGroup>()
        for (seed in 0 until n) {
            if (visited[seed]) continue
            visited[seed] = true
            val seedSig = sigs[seed]
            val members = ArrayList<Int>()
            members.add(seed)
            var groupMaxDist = 0

            if (buckets == null) {
                for (j in seed + 1 until n) {
                    if (visited[j]) continue
                    val d = VisualSimilarity.distance(seedSig, sigs[j])
                    if (d <= maxDist) {
                        visited[j] = true
                        members.add(j)
                        if (d > groupMaxDist) groupMaxDist = d
                    }
                }
            } else {
                val checked = HashSet<Int>(64)
                for (band in 0..3) {
                    val key = ((seedSig.dHash ushr (band * 16)) and 0xFFFFL).toInt()
                    val list = buckets[band][key] ?: continue
                    for (j in list) {
                        if (j <= seed || visited[j] || !checked.add(j)) continue
                        val d = VisualSimilarity.distance(seedSig, sigs[j])
                        if (d <= diameterGuard) {
                            visited[j] = true
                            members.add(j)
                            if (d > groupMaxDist) groupMaxDist = d
                        }
                    }
                }
                // 局部窗口兜底：兼容高密度连拍但桶未命中的近邻
                val winHi = (seed + 32).coerceAtMost(n - 1)
                for (j in seed + 1..winHi) {
                    if (visited[j] || !checked.add(j)) continue
                    val d = VisualSimilarity.distance(seedSig, sigs[j])
                    if (d <= maxDist) {
                        visited[j] = true
                        members.add(j)
                        if (d > groupMaxDist) groupMaxDist = d
                    }
                }
            }

            if (members.size >= 2) {
                val sortedItems = members
                    .map { withSig[it] }
                    .sortedWith(keepPriorityComparator())
                val keepPath = sortedItems.first().path
                groups.add(
                    DedupGroup(
                        id = keepPath,
                        items = sortedItems,
                        keepPath = keepPath,
                        maxPairDistance = groupMaxDist
                    )
                )
            }
        }

        val sortedGroups = groups.sortedWith(
            Comparator { a, b ->
                val ta = a.latestTime
                val tb = b.latestTime
                when {
                    ta != null && tb != null -> {
                        val cmp = tb.compareTo(ta)
                        if (cmp != 0) return@Comparator cmp
                    }
                    ta != null -> return@Comparator -1
                    tb != null -> return@Comparator 1
                }
                val bySize = b.items.size.compareTo(a.items.size)
                if (bySize != 0) return@Comparator bySize
                val byBytes = b.reclaimableBytes.compareTo(a.reclaimableBytes)
                if (byBytes != 0) return@Comparator byBytes
                a.keepPath.compareTo(b.keepPath)
            }
        )
        return DedupResult(
            sensitivity = sensitivity,
            groups = sortedGroups,
            scannedCount = items.size
        )
    }

    /**
     * 组内保留优先级（排在最前的项推荐保留）：
     * 1) 像素分辨率更高；
     * 2) 文件体积更大（保留原图/低压缩版本）；
     * 3) 有 GPS 位置信息；
     * 4) 有拍摄时间（EXIF / 容器时间）；
     * 5) 文件名字典序兜底。
     */
    private fun keepPriorityComparator(): Comparator<PhotoItem> = Comparator { a, b ->
        val areaA = a.params.width.toLong() * a.params.height.toLong()
        val areaB = b.params.width.toLong() * b.params.height.toLong()
        if (areaA != areaB) return@Comparator areaB.compareTo(areaA)
        if (a.sizeBytes != b.sizeBytes) return@Comparator b.sizeBytes.compareTo(a.sizeBytes)
        if (a.hasGps != b.hasGps) return@Comparator if (a.hasGps) -1 else 1
        val hasExifA = a.exifTime != null
        val hasExifB = b.exifTime != null
        if (hasExifA != hasExifB) return@Comparator if (hasExifA) -1 else 1
        a.name.compareTo(b.name, ignoreCase = true)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
