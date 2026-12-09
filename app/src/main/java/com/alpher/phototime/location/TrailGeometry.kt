package com.alpher.phototime.location

import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 地图足迹的连线模式：
 * - [OFF]：纯照片地图模式，只显示照片缩略图气泡，最适合离散/跨年份大相册；
 * - [SMART_ARC]：短距连续用实线，中长距或断开用优雅弧线（诚实表达跃迁，不画穿山死直线）；
 * - [ROAD_SNAP]：按需调用高德路线规划把合理距离的相邻点贴合到真实公路/步行道，超远距离仍用弧线。
 */
enum class TrailLineMode {
    OFF,
    SMART_ARC,
    ROAD_SNAP
}

/** 地图足迹底图样式 */
enum class TrailMapStyle {
    NORMAL,
    SATELLITE,
    NIGHT
}

/** 足迹页摘要统计 */
data class TrailStats(
    val photoCount: Int,
    val stopCount: Int,
    val dayCount: Int,
    val estimatedMeters: Double
)

/** 按天分组的筛选胶囊 */
data class TrailDayBucket(
    val date: LocalDate,
    val label: String,
    val photoCount: Int,
    val stopCount: Int
)

/** 地图上的照片聚合气泡模型（保留簇内全部照片，点击可展开底部停留点卡片） */
data class TrailPhotoCluster(
    val id: String,
    val stopIndex: Int,
    val wgs: GeoPoint,
    val photos: List<TrailTrack.Photo>,
    val stopCount: Int,
    val isStart: Boolean,
    val isEnd: Boolean
) {
    val coverPhoto: TrailTrack.Photo get() = photos.first()
    val totalPhotos: Int get() = photos.size
    val firstTime: LocalDateTime? get() = photos.firstNotNullOfOrNull { it.time }
    val lastTime: LocalDateTime? get() = photos.lastOrNull { it.time != null }?.time
}

/**
 * 地图足迹的纯几何、分组、统计与聚合计算（全部纯 Kotlin，可在 JVM 直接单测）。
 */
object TrailGeometry {

    private val DAY_SHORT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")
    private val DAY_FULL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yy年M月d日")
    private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val DATE_CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    /** 短距连续阈值（米）：小于等于此距离且连续视为实线移动，超过则画优雅弧线 */
    const val SOLID_LEG_MAX_METERS = 1_500.0

    /** 贴路规划的最大单段直线距离（米）：超过 500km 视为航班/超长跨城，直接保留弧线 */
    const val ROAD_SNAP_MAX_METERS = 500_000.0

    /** 贴路规划的最小单段距离（米）：短于 150m 无需发起网络路线规划 */
    const val ROAD_SNAP_MIN_METERS = 150.0

    /**
     * 在两点之间生成平滑的二次贝塞尔弧线（WGS-84 坐标点序列）。
     * 用于中长距离散点之间的「行程飞线」，避免生硬直线穿山越海。
     */
    fun buildArcPoints(
        from: GeoPoint,
        to: GeoPoint,
        steps: Int = 20,
        curvature: Double = 0.16
    ): List<GeoPoint> {
        val n = steps.coerceIn(4, 48)
        val dLat = to.lat - from.lat
        val dLon = to.lon - from.lon
        val distDeg = hypot(dLat, dLon)
        if (distDeg < 1e-6) return listOf(from, to)

        val midLat = (from.lat + to.lat) * 0.5
        val midLon = (from.lon + to.lon) * 0.5
        // 垂直法向量，并优先让弧线略微朝北弯曲（视觉上类似地球大圆航线）
        var perpLat = -dLon / distDeg
        var perpLon = dLat / distDeg
        if (perpLat < -0.15) {
            perpLat = -perpLat
            perpLon = -perpLon
        }
        val offset = (distDeg * curvature).coerceAtMost(6.0)
        val ctrlLat = (midLat + perpLat * offset).coerceIn(-85.0, 85.0)
        val ctrlLon = (midLon + perpLon * offset).coerceIn(-180.0, 180.0)

        val out = ArrayList<GeoPoint>(n + 1)
        for (i in 0..n) {
            val t = i.toDouble() / n.toDouble()
            val u = 1.0 - t
            val lat = u * u * from.lat + 2.0 * u * t * ctrlLat + t * t * to.lat
            val lon = u * u * from.lon + 2.0 * u * t * ctrlLon + t * t * to.lon
            out.add(GeoPoint(lat, lon))
        }
        return out
    }

    /** 统计足迹的照片数、停留点数、跨越天数与估算总里程 */
    fun computeStats(track: TrailTrack.Track): TrailStats {
        val dates = HashSet<LocalDate>()
        for (p in track.photos) {
            p.time?.toLocalDate()?.let { dates.add(it) }
        }
        val meters = track.legs.sumOf { it.meters }
        return TrailStats(
            photoCount = track.photos.size,
            stopCount = track.stops.size,
            dayCount = dates.size,
            estimatedMeters = meters
        )
    }

    /** 按拍摄日期拆出横向日期胶囊列表 */
    fun buildDayBuckets(track: TrailTrack.Track): List<TrailDayBucket> {
        val byDate = LinkedHashMap<LocalDate, MutableList<TrailTrack.Photo>>()
        for (p in track.photos) {
            val d = p.time?.toLocalDate() ?: continue
            byDate.getOrPut(d) { ArrayList() }.add(p)
        }
        if (byDate.isEmpty()) return emptyList()
        val years = byDate.keys.mapTo(HashSet()) { it.year }
        val fmt = if (years.size > 1) DAY_FULL_FMT else DAY_SHORT_FMT
        return byDate.entries
            .sortedBy { it.key }
            .map { (date, list) ->
                val dayTrack = TrailTrack.of(list, track.title)
                TrailDayBucket(
                    date = date,
                    label = date.format(fmt),
                    photoCount = list.size,
                    stopCount = dayTrack.stops.size
                )
            }
    }

    /** 按指定日期过滤足迹；[date] 为 null 时原样返回 */
    fun filterByDate(track: TrailTrack.Track, date: LocalDate?): TrailTrack.Track {
        if (date == null) return track
        val filtered = track.photos.filter { it.time?.toLocalDate() == date }
        if (filtered.isEmpty()) return track
        return TrailTrack.of(filtered, track.title)
    }

    /**
     * 按当前地图缩放级别计算聚合网格大小（米）。
     * 宏观视角聚合为城市/区域气泡，放大后自然拆分为单个停留点照片气泡。
     */
    fun clusterCellMetersForZoom(zoom: Float): Double = when {
        zoom >= 15.5f -> 0.0
        zoom >= 14.0f -> 120.0
        zoom >= 12.5f -> 450.0
        zoom >= 11.0f -> 1_600.0
        zoom >= 9.5f -> 6_000.0
        zoom >= 8.0f -> 20_000.0
        zoom >= 6.5f -> 60_000.0
        zoom >= 5.0f -> 160_000.0
        else -> 380_000.0
    }

    /**
     * 将停留点按空间网格聚合为照片气泡，同时保留每个气泡下的**全部照片**（按时间排序）。
     */
    fun buildPhotoClusters(
        stops: List<TrailTrack.Stop>,
        cellMeters: Double
    ): List<TrailPhotoCluster> {
        if (stops.isEmpty()) return emptyList()
        if (cellMeters <= 0.0 || stops.size == 1) {
            return stops.mapIndexed { idx, st ->
                TrailPhotoCluster(
                    id = "stop_${idx}_${st.photos.first().key}",
                    stopIndex = idx,
                    wgs = st.wgs,
                    photos = st.photos,
                    stopCount = 1,
                    isStart = idx == 0,
                    isEnd = stops.size > 1 && idx == stops.lastIndex
                )
            }
        }
        val cellLat = cellMeters / 111_320.0
        val byCell = LinkedHashMap<Long, MutableList<Pair<Int, TrailTrack.Stop>>>(stops.size)
        stops.forEachIndexed { idx, st ->
            val cosLat = cos(Math.toRadians(st.wgs.lat)).coerceAtLeast(0.2)
            val cellLon = cellMeters / (111_320.0 * cosLat)
            val row = floor(st.wgs.lat / cellLat).toLong()
            val col = floor(st.wgs.lon / cellLon).toLong()
            val key = (row shl 32) xor (col and 0xFFFF_FFFFL)
            byCell.getOrPut(key) { ArrayList(2) }.add(idx to st)
        }
        val out = ArrayList<TrailPhotoCluster>(byCell.size)
        for (bucket in byCell.values) {
            val (firstIdx, _) = bucket.first()
            val mergedPhotos = ArrayList<TrailTrack.Photo>()
            var sumLat = 0.0
            var sumLon = 0.0
            var weightSum = 0.0
            var hasStart = false
            var hasEnd = false
            for ((idx, st) in bucket) {
                mergedPhotos.addAll(st.photos)
                val w = st.photos.size.toDouble().coerceAtLeast(1.0)
                sumLat += st.wgs.lat * w
                sumLon += st.wgs.lon * w
                weightSum += w
                if (idx == 0) hasStart = true
                if (stops.size > 1 && idx == stops.lastIndex) hasEnd = true
            }
            val center = GeoPoint(sumLat / weightSum, sumLon / weightSum)
            out.add(
                TrailPhotoCluster(
                    id = "cluster_${firstIdx}_${mergedPhotos.first().key}_${mergedPhotos.size}",
                    stopIndex = firstIdx,
                    wgs = center,
                    photos = mergedPhotos,
                    stopCount = bucket.size,
                    isStart = hasStart,
                    isEnd = hasEnd
                )
            )
        }
        return out
    }

    /** 格式化距离：`850 m` / `12.4 km` / `1,240 km` */
    fun formatDistance(meters: Double): String {
        if (!meters.isFinite() || meters <= 0.0) return "0 m"
        return when {
            meters < 1_000.0 -> "${meters.roundToInt()} m"
            meters < 100_000.0 -> String.format(java.util.Locale.US, "%.1f km", meters / 1_000.0)
            else -> "${(meters / 1_000.0).roundToInt()} km"
        }
    }

    /** 格式化停留点拍摄时段 */
    fun formatClusterTimeRange(cluster: TrailPhotoCluster): String {
        val first = cluster.firstTime ?: return "无拍摄时间"
        val last = cluster.lastTime ?: first
        return when {
            first == last -> first.format(DATE_CLOCK_FMT)
            first.toLocalDate() == last.toLocalDate() ->
                "${first.format(DATE_CLOCK_FMT)} – ${last.format(CLOCK_FMT)}"
            else -> "${first.format(DATE_CLOCK_FMT)} → ${last.format(DATE_CLOCK_FMT)}"
        }
    }

    /** 计算相邻停留点之间的直线距离，并判断是否适合发起贴路规划 */
    fun shouldPlanRoadLeg(from: GeoPoint, to: GeoPoint): Boolean {
        val m = Geo.distanceMeters(from, to)
        return m in ROAD_SNAP_MIN_METERS..ROAD_SNAP_MAX_METERS
    }

    /** 判断一段坐标点是否大致相等，避免重复线段 */
    fun isSameStop(a: GeoPoint, b: GeoPoint): Boolean =
        abs(a.lat - b.lat) < 1e-6 && abs(a.lon - b.lon) < 1e-6
}
