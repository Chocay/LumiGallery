package com.alpher.lumigallery.model

import kotlin.math.abs

/**
 * 轻量视觉指纹（仅 16 字节，无外部原生库依赖）：
 * - [dHash]：9×8 灰度水平梯度哈希（64-bit），对压缩、微调曝光与连拍微移鲁棒；
 * - [colorSig]：2×2 分块 YCbCr 平均色彩签名（64-bit：每象限 Y6+Cb5+Cr5），防不同色调误判。
 */
data class VisualSig(
    val dHash: Long,
    val colorSig: Long
)

/**
 * 纯 Kotlin 视觉特征提取与相似性排序算法（JVM 可直接单测）。
 */
object VisualSimilarity {

    /** 全局聚类连排时认为「仍属同一视觉簇 / 同系列连拍」的最大综合距离阈值 */
    const val CLUSTER_CHAIN_MAX_DIST = 56

    /** 判定两张图「非常相似（如重压缩/同画面微调）」，该子段内优先按体积从大到小排 */
    const val VERY_SIMILAR_DIST = 28

    /** 基于 ARGB_8888 像素数组提取 9×8 dHash 与 2×2 象限色彩签名 */
    fun computeFromArgb(pixels: IntArray, width: Int, height: Int): VisualSig {
        if (width <= 0 || height <= 0 || pixels.size < width * height) {
            return VisualSig(0L, 0L)
        }

        // 1) 双区块均值下采样到 9×8 灰度，算 64-bit dHash
        val gw = 9
        val gh = 8
        val gray = IntArray(gw * gh)
        for (gy in 0 until gh) {
            val y0 = (gy * height) / gh
            val y1 = (((gy + 1) * height) / gh).coerceAtLeast(y0 + 1).coerceAtMost(height)
            for (gx in 0 until gw) {
                val x0 = (gx * width) / gw
                val x1 = (((gx + 1) * width) / gw).coerceAtLeast(x0 + 1).coerceAtMost(width)
                var sum = 0L
                var cnt = 0
                for (y in y0 until y1) {
                    val rowOff = y * width
                    for (x in x0 until x1) {
                        val c = pixels[rowOff + x]
                        val r = (c ushr 16) and 0xFF
                        val g = (c ushr 8) and 0xFF
                        val b = c and 0xFF
                        sum += (77 * r + 150 * g + 29 * b) ushr 8
                        cnt++
                    }
                }
                gray[gy * gw + gx] = if (cnt > 0) (sum / cnt).toInt() else 0
            }
        }

        var dHash = 0L
        var bit = 0
        for (gy in 0 until gh) {
            val rowOff = gy * gw
            for (gx in 0 until 8) {
                if (gray[rowOff + gx] > gray[rowOff + gx + 1]) {
                    dHash = dHash or (1L shl bit)
                }
                bit++
            }
        }

        // 2) 2×2 象限计算平均 Y(6bit) + Cb(5bit) + Cr(5bit) = 16bit/象限 → 共 64bit
        val midX = (width / 2).coerceAtLeast(1)
        val midY = (height / 2).coerceAtLeast(1)
        var colorSig = 0L
        for (qy in 0..1) {
            val y0 = if (qy == 0) 0 else midY.coerceAtMost(height - 1)
            val y1 = if (qy == 0) midY else height
            for (qx in 0..1) {
                val x0 = if (qx == 0) 0 else midX.coerceAtMost(width - 1)
                val x1 = if (qx == 0) midX else width
                var sumY = 0L
                var sumCb = 0L
                var sumCr = 0L
                var cnt = 0L
                for (y in y0 until y1) {
                    val rowOff = y * width
                    for (x in x0 until x1) {
                        val c = pixels[rowOff + x]
                        val r = (c ushr 16) and 0xFF
                        val g = (c ushr 8) and 0xFF
                        val b = c and 0xFF
                        val yy = ((77 * r + 150 * g + 29 * b) shr 8).coerceIn(0, 255)
                        val cb = (128 + ((-43 * r - 85 * g + 128 * b) shr 8)).coerceIn(0, 255)
                        val cr = (128 + ((128 * r - 107 * g - 21 * b) shr 8)).coerceIn(0, 255)
                        sumY += yy
                        sumCb += cb
                        sumCr += cr
                        cnt++
                    }
                }
                val div = cnt.coerceAtLeast(1L)
                val avgY6 = ((sumY / div).toInt() ushr 2) and 0x3F
                val avgCb5 = ((sumCb / div).toInt() ushr 3) and 0x1F
                val avgCr5 = ((sumCr / div).toInt() ushr 3) and 0x1F
                val packed16 = ((avgY6 shl 10) or (avgCb5 shl 5) or avgCr5).toLong()
                val quadIdx = qy * 2 + qx
                colorSig = colorSig or (packed16 shl (quadIdx * 16))
            }
        }
        return VisualSig(dHash = dHash, colorSig = colorSig)
    }

    fun dHashDistance(a: VisualSig, b: VisualSig): Int =
        java.lang.Long.bitCount(a.dHash xor b.dHash)

    fun colorDistance(a: VisualSig, b: VisualSig): Int {
        var acc = 0
        for (q in 0..3) {
            val shift = q * 16
            val qa = ((a.colorSig ushr shift) and 0xFFFFL).toInt()
            val qb = ((b.colorSig ushr shift) and 0xFFFFL).toInt()
            val dy = abs(((qa ushr 10) and 0x3F) - ((qb ushr 10) and 0x3F))
            val dcb = abs(((qa ushr 5) and 0x1F) - ((qb ushr 5) and 0x1F))
            val dcr = abs((qa and 0x1F) - (qb and 0x1F))
            acc += (dy ushr 2) + dcb + dcr
        }
        return acc
    }

    /** 综合视觉距离：0 表示完全一致，越小越相似（结构梯度权重高于色彩均值） */
    fun distance(a: VisualSig, b: VisualSig): Int =
        dHashDistance(a, b) * 6 + colorDistance(a, b)

    /**
     * 以单张照片 [anchorPath] 为基准排序：
     * 基准图排最前，其余按与基准图综合视觉距离从近到远（或反序 [desc]），缺指纹项固定垫底。
     */
    fun sortByReference(
        items: List<PhotoItem>,
        anchorPath: String,
        desc: Boolean = false
    ): List<PhotoItem> {
        if (items.size <= 1) return items
        val anchor = items.firstOrNull { it.path == anchorPath } ?: return items
        val anchorSig = anchor.visualSig ?: return items

        val withSig = ArrayList<PhotoItem>(items.size)
        val noSig = ArrayList<PhotoItem>()
        for (p in items) {
            if (p.path == anchorPath) continue
            if (p.visualSig != null) withSig.add(p) else noSig.add(p)
        }
        withSig.sortWith { a, b ->
            val da = distance(a.visualSig!!, anchorSig)
            val db = distance(b.visualSig!!, anchorSig)
            val cmp = if (desc) db.compareTo(da) else da.compareTo(db)
            if (cmp != 0) cmp
            else {
                val bySize = b.sizeBytes.compareTo(a.sizeBytes)
                if (bySize != 0) bySize else a.name.compareTo(b.name, ignoreCase = true)
            }
        }
        return buildList(items.size) {
            add(anchor)
            addAll(withSig)
            addAll(noSig)
        }
    }

    /**
     * 全局相似聚簇链式排序：
     * - 将视觉相近的图片通过最近邻链聚簇，多张组成的相似系列默认（[desc] = true，「相似程度降序」）优先排在前面，
     *   同簇规模相等时按簇内最新照片拍摄时间保持稳定；
     * - [desc] = false（相似程度升序）将顺序倒转；
     * - 缺指纹的条目无论正反序固定留在末尾。
     * 返回每条路径对应的顺序 rank（从 0 开始）。
     */
    fun computeGlobalClusterRanks(
        items: List<PhotoItem>,
        desc: Boolean = true
    ): Map<String, Int> {
        if (items.isEmpty()) return emptyMap()
        val withSig = ArrayList<PhotoItem>(items.size)
        val noSig = ArrayList<PhotoItem>()
        // 先按时间从新到旧排定簇种子探索基序，结果确定可复现
        val seeded = items.sortedWith(SortKey.SHOT.comparator(desc = true))
        for (p in seeded) {
            if (p.visualSig != null) withSig.add(p) else noSig.add(p)
        }

        val ranks = HashMap<String, Int>(items.size * 2)
        if (withSig.isNotEmpty()) {
            val clusters = chainOrderClusters(withSig)
                .map { orderClusterByVisualAndSize(it) }
                .sortedWith(compareByDescending<List<PhotoItem>> { it.size >= 2 }.thenByDescending { it.size })
            val orderedSig = ArrayList<PhotoItem>(withSig.size)
            for (cluster in clusters) orderedSig.addAll(cluster)
            val finalSig = if (desc) orderedSig else orderedSig.asReversed()
            finalSig.forEachIndexed { idx, p -> ranks[p.path] = idx }
        }
        val offset = withSig.size
        noSig.forEachIndexed { idx, p -> ranks[p.path] = offset + idx }
        return ranks
    }

    /**
     * 对单个相似簇内部精排：
     * 从簇内体积最大（[PhotoItem.sizeBytes]）的照片起手做最近邻连排（同等距离优先体积大），
     * 并确保邻近「非常相似（distance <= VERY_SIMILAR_DIST）」的连续照片严格按体积从大到小排列。
     */
    private fun orderClusterByVisualAndSize(cluster: List<PhotoItem>): List<PhotoItem> {
        if (cluster.size <= 1) return cluster
        if (cluster.size == 2) {
            return if (cluster[1].sizeBytes > cluster[0].sizeBytes) listOf(cluster[1], cluster[0]) else cluster
        }
        val n = cluster.size
        val used = BooleanArray(n)
        // 从体积最大的照片开始连排
        var startIdx = 0
        for (i in 1 until n) {
            if (cluster[i].sizeBytes > cluster[startIdx].sizeBytes) startIdx = i
        }
        val chained = ArrayList<PhotoItem>(n)
        var cur = startIdx
        while (cur >= 0) {
            used[cur] = true
            chained.add(cluster[cur])
            val curSig = cluster[cur].visualSig!!
            var best = -1
            var bestDist = Int.MAX_VALUE
            for (j in 0 until n) {
                if (used[j]) continue
                val d = distance(curSig, cluster[j].visualSig!!)
                if (d < bestDist || (d == bestDist && cluster[j].sizeBytes > cluster[best].sizeBytes)) {
                    bestDist = d
                    best = j
                }
            }
            cur = best
        }
        // 对连续且非常相似（distance <= VERY_SIMILAR_DIST）的邻近子段按体积从大到小排序
        var i = 0
        while (i < chained.size) {
            var j = i
            while (j + 1 < chained.size &&
                distance(chained[i].visualSig!!, chained[j + 1].visualSig!!) <= VERY_SIMILAR_DIST
            ) {
                j++
            }
            if (j > i) {
                val sub = chained.subList(i, j + 1).sortedByDescending { it.sizeBytes }
                for (k in sub.indices) {
                    chained[i + k] = sub[k]
                }
            }
            i = j + 1
        }
        return chained
    }

    private fun chainOrderClusters(items: List<PhotoItem>): List<List<PhotoItem>> {
        val n = items.size
        if (n <= 1) return listOf(items)

        val sigs = Array(n) { items[it].visualSig!! }
        val visited = BooleanArray(n)
        val clusters = ArrayList<List<PhotoItem>>()

        // > 2500 张时用 4 段 16-bit LSH 桶索引加速近邻搜索，避免 O(N^2) 卡顿
        val useLsh = n > 2500
        val buckets: Array<HashMap<Int, MutableList<Int>>>? = if (useLsh) {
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

        fun findNearestNext(curIdx: Int): Int {
            val curSig = sigs[curIdx]
            var bestIdx = -1
            var bestDist = CLUSTER_CHAIN_MAX_DIST + 1
            if (buckets == null) {
                for (j in 0 until n) {
                    if (visited[j]) continue
                    val d = distance(curSig, sigs[j])
                    if (d < bestDist) {
                        bestDist = d
                        bestIdx = j
                        if (d == 0) break
                    }
                }
            } else {
                // 候选池：同 LSH 桶 + 时间序前后局部窗口
                val checked = HashSet<Int>(64)
                for (band in 0..3) {
                    val key = ((curSig.dHash ushr (band * 16)) and 0xFFFFL).toInt()
                    val list = buckets[band][key] ?: continue
                    var scanned = 0
                    for (j in list) {
                        if (visited[j] || !checked.add(j)) continue
                        val d = distance(curSig, sigs[j])
                        if (d < bestDist) {
                            bestDist = d
                            bestIdx = j
                        }
                        if (++scanned >= 96) break
                    }
                }
                val winLo = (curIdx - 24).coerceAtLeast(0)
                val winHi = (curIdx + 24).coerceAtMost(n - 1)
                for (j in winLo..winHi) {
                    if (visited[j] || !checked.add(j)) continue
                    val d = distance(curSig, sigs[j])
                    if (d < bestDist) {
                        bestDist = d
                        bestIdx = j
                    }
                }
            }
            return bestIdx
        }

        var nextSeed = 0
        var assigned = 0
        while (assigned < n) {
            while (nextSeed < n && visited[nextSeed]) nextSeed++
            if (nextSeed >= n) break
            val cluster = ArrayList<PhotoItem>()
            var cur = nextSeed
            while (cur >= 0) {
                visited[cur] = true
                cluster.add(items[cur])
                assigned++
                cur = findNearestNext(cur)
            }
            clusters.add(cluster)
        }
        return clusters
    }
}
