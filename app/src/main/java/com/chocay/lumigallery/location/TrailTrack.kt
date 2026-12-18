package com.chocay.lumigallery.location

import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 「地图足迹」的纯模型：把一堆带坐标的照片整理成地图上能直接画的三样东西。
 *
 * 为什么单独抽出来：连线规则（哪两段该连、哪两段其实隔了好几天）和
 * 「同一小片区域算一处」这两件事都是纯计算，写在地图 View 里就没法验证。
 * 地图那边只负责画线、画点，判定全在这里。
 *
 * 三段数据的含义：
 * - [Track.photos]：按拍摄时间排好序的点，是线的顺序；
 * - [Track.legs]：相邻两点之间的一段。**时间或距离太长的段标成不连续** ——
 *   照片只记录「何时、在哪」，中间怎么走的不知道，画成实线等于替用户编了一段路；
 * - [Track.stops]：同一小片区域（默认 30 米）合并后的停留处，地图上一处只画一个针。
 */
object TrailTrack {

    /** 足迹上的一个点：一张照片 */
    data class Photo(
        val key: String,
        val name: String,
        val wgs: GeoPoint,
        /** 拍摄时间；null = EXIF 和文件名都读不出来 */
        val time: LocalDateTime?
    )

    /** 相邻两点之间的一段线 */
    data class Leg(
        val from: Photo,
        val to: Photo,
        /** 两点直线距离（米） */
        val meters: Double,
        /** 时间差（分钟）；两端有一边没时间就是 null */
        val minutes: Long?,
        /** 距离和时间都在阈值内 → 当作一路走过去/开过去，画实线 */
        val continuous: Boolean
    )

    /** 同一小片区域的几张合成一处 */
    data class Stop(
        val wgs: GeoPoint,
        val photos: List<Photo>
    )

    data class Track(
        val title: String,
        val photos: List<Photo>,
        val legs: List<Leg>,
        val stops: List<Stop>
    ) {
        val isEmpty: Boolean get() = photos.isEmpty()

        /** 断开的地方有几段：底栏用来说清「这条线不是一口气走完的」 */
        val gapCount: Int get() = legs.count { !it.continuous }

        /** 一句话规模：`128 张 · 23 处 · 4 段断开` */
        val summary: String
            get() = buildString {
                append(photos.size).append(" 张")
                append(" · ").append(stops.size).append(" 处")
                if (gapCount > 0) append(" · ").append(gapCount).append(" 段断开")
            }

        /** 起止时间：`2024-05-01 08:12 → 2024-05-03 19:40` */
        val spanText: String
            get() {
                val first = photos.firstOrNull { it.time != null }?.time ?: return "没有拍摄时间"
                val last = photos.lastOrNull { it.time != null }?.time ?: first
                return if (first == last) first.format(STAMP) else
                    first.format(STAMP) + " → " + last.format(STAMP)
            }

        /** 日期范围：`2024年05月01日 ~ 2024年05月03日` */
        val dateRangeText: String
            get() {
                val first = photos.firstOrNull { it.time != null }?.time?.toLocalDate() ?: return "没有拍摄时间"
                val last = photos.lastOrNull { it.time != null }?.time?.toLocalDate() ?: first
                return "${first.format(DATE_CN)} ~ ${last.format(DATE_CN)}"
            }
    }

    /** 超过这个距离就当「不是一路走过去的」：3 公里已经超出一次步行的范围 */
    const val DEFAULT_MAX_LEG_METERS = 3_000.0

    /** 超过这个时间间隔就当断了：中间可能是在别处待着，照片没拍 */
    const val DEFAULT_MAX_LEG_MINUTES = 90L

    /** 同一处的网格边长（米）。比停留簇直径小得多，不会把街两头并掉 */
    const val STOP_CELL_METERS = 30.0

    private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val DATE_CN = DateTimeFormatter.ofPattern("yyyy年MM月dd日")
    private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

    /**
     * 整理成足迹。
     *
     * @param photos 随便什么顺序，内部会按拍摄时间重排（没时间的排最后、保持原顺序）
     */
    fun of(
        photos: List<Photo>,
        title: String,
        maxLegMeters: Double = DEFAULT_MAX_LEG_METERS,
        maxLegMinutes: Long = DEFAULT_MAX_LEG_MINUTES,
        cellMeters: Double = STOP_CELL_METERS
    ): Track {
        // (0,0) 和越界坐标不能进线：它们会在几内亚湾连出一条莫名其妙的斜线
        val sorted = photos
            .filter { it.wgs.isValid }
            .sortedWith(compareBy(nullsLast(), Photo::time))

        val legs = sorted.zipWithNext { a, b ->
            val meters = Geo.distanceMeters(a.wgs, b.wgs)
            val minutes = if (a.time != null && b.time != null) {
                Duration.between(a.time, b.time).toMinutes()
            } else null
            Leg(
                from = a,
                to = b,
                meters = meters,
                minutes = minutes,
                continuous = meters <= maxLegMeters &&
                    (minutes == null || minutes in 0..maxLegMinutes)
            )
        }
        return Track(title = title, photos = sorted, legs = legs, stops = stopsOf(sorted, cellMeters))
    }

    /** 一处停留的标题：`08:12 · 3 张`；没有时间就只写张数 */
    fun caption(stop: Stop): String {
        val n = stop.photos.size
        val t = stop.photos.firstOrNull()?.time
        return if (t == null) "$n 张" else t.format(CLOCK) + " · " + n + " 张"
    }

    /**
     * 按网格合并成「处」。
     *
     * 用网格而不是「距离小于 30 米就并进去」：后者对顺序敏感，
     * 同一片区域会因为先并入哪个点而分成不同的簇，结果不稳定。
     * 网格的代价是跨格边界的两点可能被分开 —— 30 米尺度上这点误差可以接受。
     */
    private fun stopsOf(photos: List<Photo>, cellMeters: Double): List<Stop> {
        if (photos.isEmpty()) return emptyList()
        val cell = cellMeters.coerceAtLeast(1.0) / 111_320.0
        val buckets = LinkedHashMap<Long, MutableList<Photo>>()
        photos.forEach { p ->
            val gx = Math.floor(p.wgs.lat / cell).toLong()
            val gy = Math.floor(p.wgs.lon / cell).toLong()
            val key = (gx shl 32) xor (gy and 0xFFFF_FFFFL)
            buckets.getOrPut(key) { ArrayList(2) }.add(p)
        }
        // 用第一张的坐标当针位：同格里差不过几十米，没必要再算质心
        return buckets.values.map { g -> Stop(g.first().wgs, g) }
    }
}
