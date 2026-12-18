package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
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
 * - [ROAD_SNAP]：按需调用高德路线规划把合理距离的相邻点贴合到真实公路/步行道，超远距离仍用弧线；
 * - [ILLUMINATE]：地图点亮模式，隐藏照片气泡与连线，仅以光晕点亮到访区域，点击光斑弹出停留点卡片。
 */
enum class TrailLineMode {
    OFF,
    SMART_ARC,
    ROAD_SNAP,
    ILLUMINATE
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

/** 按天分组的筛选桶 */
data class TrailDayBucket(
    val date: LocalDate,
    val label: String,
    val photoCount: Int,
    val stopCount: Int
)

/** 按年分组的筛选桶 */
data class TrailYearBucket(
    val year: Int,
    val label: String,
    val photoCount: Int,
    val stopCount: Int
)

/** 按月分组的筛选桶 */
data class TrailMonthBucket(
    val yearMonth: YearMonth,
    val label: String,
    val shortLabel: String,
    val photoCount: Int,
    val stopCount: Int
)

/** 地图足迹时间筛选维度 */
enum class TrailTimeFilterTab {
    YEAR,
    MONTH,
    DAY
}

/** 地图足迹筛选抽屉的一级维度（时间 / 空间） */
enum class TrailFilterDimension {
    TIME,
    SPACE
}

/** 地图足迹空间筛选粒度（城市 / 区县 / 景区） */
enum class TrailSpaceTab {
    CITY,
    DISTRICT,
    SCENIC
}

/** 地图足迹内置时间筛选状态（按年、按月与按天互斥：仅可择一粒度多选） */
data class TrailTimeFilter(
    val years: Set<Int> = emptySet(),
    val months: Set<YearMonth> = emptySet(),
    val days: Set<LocalDate> = emptySet()
) {
    val isAll: Boolean get() = years.isEmpty() && months.isEmpty() && days.isEmpty()

    fun withYears(next: Set<Int>): TrailTimeFilter =
        if (next.isEmpty()) copy(years = emptySet()) else TrailTimeFilter(years = next, months = emptySet(), days = emptySet())

    fun withMonths(next: Set<YearMonth>): TrailTimeFilter =
        if (next.isEmpty()) copy(months = emptySet()) else TrailTimeFilter(years = emptySet(), months = next, days = emptySet())

    fun withDays(next: Set<LocalDate>): TrailTimeFilter =
        if (next.isEmpty()) copy(days = emptySet()) else TrailTimeFilter(years = emptySet(), months = emptySet(), days = next)

    companion object {
        val All = TrailTimeFilter()
    }
}

/** 按空间城市/区域分组的筛选桶 */
data class TrailRegionBucket(
    val key: String,
    val label: String,
    val photoCount: Int,
    val stopCount: Int
)

/** 按城市分组后的区县筛选组 */
data class TrailDistrictGroup(
    val cityLabel: String?,
    val districts: List<TrailRegionBucket>
)

/** 地图足迹空间筛选状态（城市、区县与景区互斥：仅可择一粒度多选） */
data class TrailSpaceFilter(
    val cities: Set<String> = emptySet(),
    val districts: Set<String> = emptySet(),
    val scenics: Set<String> = emptySet()
) {
    val isAll: Boolean get() = cities.isEmpty() && districts.isEmpty() && scenics.isEmpty()

    fun withCities(next: Set<String>): TrailSpaceFilter =
        if (next.isEmpty()) copy(cities = emptySet()) else TrailSpaceFilter(cities = next, districts = emptySet(), scenics = emptySet())

    fun withDistricts(next: Set<String>): TrailSpaceFilter =
        if (next.isEmpty()) copy(districts = emptySet()) else TrailSpaceFilter(cities = emptySet(), districts = next, scenics = emptySet())

    fun withScenics(next: Set<String>): TrailSpaceFilter =
        if (next.isEmpty()) copy(scenics = emptySet()) else TrailSpaceFilter(cities = emptySet(), districts = emptySet(), scenics = next)

    companion object {
        val All = TrailSpaceFilter()
    }
}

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
    private val DATE_CN_FULL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")
    private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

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

    /** 按拍摄日期拆出倒序日期桶（单次 O(N+S) 线性统计，同时给出照片数与地点数） */
    fun buildDayBuckets(track: TrailTrack.Track): List<TrailDayBucket> {
        val photoCounts = LinkedHashMap<LocalDate, Int>()
        for (p in track.photos) {
            val d = p.time?.toLocalDate() ?: continue
            photoCounts[d] = (photoCounts[d] ?: 0) + 1
        }
        if (photoCounts.isEmpty()) return emptyList()
        val stopCounts = HashMap<LocalDate, Int>()
        for (st in track.stops) {
            val d = st.photos.firstNotNullOfOrNull { it.time?.toLocalDate() } ?: continue
            stopCounts[d] = (stopCounts[d] ?: 0) + 1
        }
        val years = photoCounts.keys.mapTo(HashSet()) { it.year }
        val fmt = if (years.size > 1) DAY_FULL_FMT else DAY_SHORT_FMT
        return photoCounts.entries
            .sortedByDescending { it.key }
            .map { (date, photoCount) ->
                TrailDayBucket(
                    date = date,
                    label = date.format(fmt),
                    photoCount = photoCount,
                    stopCount = stopCounts[date] ?: 0
                )
            }
    }

    /** 按拍摄年份拆出倒序年份桶（适合跨多年大相册按年快速筛选） */
    fun buildYearBuckets(track: TrailTrack.Track): List<TrailYearBucket> {
        val photoCounts = LinkedHashMap<Int, Int>()
        for (p in track.photos) {
            val d = p.time?.toLocalDate() ?: continue
            photoCounts[d.year] = (photoCounts[d.year] ?: 0) + 1
        }
        if (photoCounts.isEmpty()) return emptyList()
        val stopCounts = HashMap<Int, Int>()
        for (st in track.stops) {
            val d = st.photos.firstNotNullOfOrNull { it.time?.toLocalDate() } ?: continue
            stopCounts[d.year] = (stopCounts[d.year] ?: 0) + 1
        }
        return photoCounts.entries
            .sortedByDescending { it.key }
            .map { (year, photoCount) ->
                TrailYearBucket(
                    year = year,
                    label = "${year}年",
                    photoCount = photoCount,
                    stopCount = stopCounts[year] ?: 0
                )
            }
    }

    /** 按拍摄年月拆出倒序月份桶（适合跨月/跨年的大相册一步直达） */
    fun buildMonthBuckets(track: TrailTrack.Track): List<TrailMonthBucket> {
        val photoCounts = LinkedHashMap<YearMonth, Int>()
        for (p in track.photos) {
            val d = p.time?.toLocalDate() ?: continue
            val ym = YearMonth.from(d)
            photoCounts[ym] = (photoCounts[ym] ?: 0) + 1
        }
        if (photoCounts.isEmpty()) return emptyList()
        val stopCounts = HashMap<YearMonth, Int>()
        for (st in track.stops) {
            val d = st.photos.firstNotNullOfOrNull { it.time?.toLocalDate() } ?: continue
            val ym = YearMonth.from(d)
            stopCounts[ym] = (stopCounts[ym] ?: 0) + 1
        }
        return photoCounts.entries
            .sortedByDescending { it.key }
            .map { (ym, photoCount) ->
                TrailMonthBucket(
                    yearMonth = ym,
                    label = "%02d年%d月".format(ym.year % 100, ym.monthValue),
                    shortLabel = "${ym.monthValue}月",
                    photoCount = photoCount,
                    stopCount = stopCounts[ym] ?: 0
                )
            }
    }

    /** 按相册时间跨度推荐时间筛选抽屉默认维度：跨多月且天数 > 7 天默认按月，否则按天 */
    fun defaultTimeFilterTab(
        dayBuckets: List<TrailDayBucket>,
        monthBuckets: List<TrailMonthBucket>
    ): TrailTimeFilterTab =
        if (monthBuckets.size > 1 && dayBuckets.size > 7) TrailTimeFilterTab.MONTH else TrailTimeFilterTab.DAY

    /** 按指定日期过滤足迹；[date] 为 null 时原样返回 */
    fun filterByDate(track: TrailTrack.Track, date: LocalDate?): TrailTrack.Track {
        if (date == null) return track
        val filtered = track.photos.filter { it.time?.toLocalDate() == date }
        if (filtered.isEmpty()) return track
        return TrailTrack.of(filtered, track.title)
    }

    /** 按指定年月过滤足迹；[yearMonth] 为 null 时原样返回 */
    fun filterByMonth(track: TrailTrack.Track, yearMonth: YearMonth?): TrailTrack.Track {
        if (yearMonth == null) return track
        val filtered = track.photos.filter { p ->
            val d = p.time?.toLocalDate() ?: return@filter false
            d.year == yearMonth.year && d.monthValue == yearMonth.monthValue
        }
        if (filtered.isEmpty()) return track
        return TrailTrack.of(filtered, track.title)
    }

    /** 按起止日期闭区间过滤足迹 */
    fun filterByRange(track: TrailTrack.Track, start: LocalDate, end: LocalDate): TrailTrack.Track {
        val lo = minOf(start, end)
        val hi = maxOf(start, end)
        val filtered = track.photos.filter { p ->
            val d = p.time?.toLocalDate() ?: return@filter false
            !d.isBefore(lo) && !d.isAfter(hi)
        }
        if (filtered.isEmpty()) return track
        return TrailTrack.of(filtered, track.title)
    }

    /** 统一按 [TrailTimeFilter]（多选年份/年月/日期）过滤足迹 */
    fun filterByTime(track: TrailTrack.Track, filter: TrailTimeFilter): TrailTrack.Track {
        if (filter.isAll) return track
        val filtered = track.photos.filter { p ->
            val d = p.time?.toLocalDate() ?: return@filter false
            (filter.years.isNotEmpty() && d.year in filter.years) ||
                (filter.months.isNotEmpty() && YearMonth.from(d) in filter.months) ||
                (filter.days.isNotEmpty() && d in filter.days)
        }
        return TrailTrack.of(filtered, track.title)
    }

    /** 顶栏时间胶囊展示的精简时段文案（支持多选） */
    fun formatTimeFilterLabel(
        filter: TrailTimeFilter,
        fallbackDateRange: String
    ): String {
        if (filter.isAll) return compactDateRangeText(fallbackDateRange).ifBlank { "全部时间" }
        val sortedYears = filter.years.sortedDescending()
        val sortedMonths = filter.months.sortedDescending()
        val sortedDays = filter.days.sortedDescending()
        return when {
            sortedYears.isNotEmpty() && sortedMonths.isEmpty() && sortedDays.isEmpty() -> {
                val first = "${sortedYears.first()}年"
                if (sortedYears.size == 1) first else "$first 等${sortedYears.size}年"
            }
            sortedMonths.isNotEmpty() && sortedYears.isEmpty() && sortedDays.isEmpty() -> {
                val first = "%02d年%d月".format(sortedMonths.first().year % 100, sortedMonths.first().monthValue)
                if (sortedMonths.size == 1) first else "$first 等${sortedMonths.size}个月"
            }
            sortedDays.isNotEmpty() && sortedYears.isEmpty() && sortedMonths.isEmpty() -> {
                val first = sortedDays.first().format(DATE_CN_FULL_FMT)
                if (sortedDays.size == 1) first else "$first 等${sortedDays.size}天"
            }
            else -> "已选${sortedYears.size + sortedMonths.size + sortedDays.size}个时段"
        }
    }

    /** 中文年月日范围格式化（`~` 连接，去前导零） */
    fun formatDateRangeCn(start: LocalDate, end: LocalDate): String {
        val lo = minOf(start, end)
        val hi = maxOf(start, end)
        return when {
            lo == hi -> lo.format(DATE_CN_FULL_FMT)
            lo.year == hi.year -> "${lo.format(DATE_CN_FULL_FMT)}~${hi.format(DAY_SHORT_FMT)}"
            else -> "${lo.format(DATE_CN_FULL_FMT)}~${hi.format(DATE_CN_FULL_FMT)}"
        }
    }

    private val REGION_CITY_RE = Regex("(?:^|省|自治区)([^省市区县旗盟州]{1,12}(?:市|自治州|地区|盟))")
    private val REGION_ADMIN_RE = Regex("^([^省市区县旗盟州]{1,10}(?:省|市|自治区|特别行政区))")
    private val REGION_DISTRICT_RE = Regex("([^省市区县旗盟州街道镇乡]{1,8}(?:新区|区|县|旗))")
    private val DISTRICT_AFTER_PREFIX_RE = Regex("([^省市区县旗盟州街道镇乡]{1,16}(?:自治县|自治旗|林区|新区|区|县|旗|市))")

    /**
     * 从完整逆地理地名中提取规整的城市级归属：
     * - 仅提取「市 / 自治州 / 地区 / 盟 / 特别行政区」（或直辖市），绝不混入区县、街道或具体景点名。
     */
    fun extractRegionLabel(fullPlaceName: String?): String? {
        val raw = fullPlaceName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val area = raw.substringBefore(" · ").trim().removePrefix("中国").trim()
        if (area.isEmpty()) return null
        REGION_CITY_RE.find(area)?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }?.let { return it }
        REGION_ADMIN_RE.find(area)?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() && !it.endsWith("省") }?.let { return it }
        return null
    }

    /**
     * 从完整逆地理地名中提取区/县级归属（如「重庆市两江新区鸳鸯街道」→「两江新区」、「四川省成都市武侯区」→「武侯区」）。
     */
    fun extractDistrictLabel(fullPlaceName: String?): String? {
        val raw = fullPlaceName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val area = raw.substringBefore(" · ").trim().removePrefix("中国").trim()
        if (area.isEmpty()) return null
        val afterCity = stripCityPrefix(area)
        if (afterCity.isEmpty()) return null
        return DISTRICT_AFTER_PREFIX_RE.find(afterCity)?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }
    }

    /**
     * 从完整逆地理地名中提取街道/乡镇级归属（如「重庆市两江新区鸳鸯街道 · 园博园」→「鸳鸯街道」）。
     */
    fun extractStreetLabel(fullPlaceName: String?): String? {
        val raw = fullPlaceName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val area = raw.substringBefore(" · ").trim().removePrefix("中国").trim()
        if (area.isEmpty()) return null
        val afterCity = stripCityPrefix(area)
        if (afterCity.isEmpty()) return null
        val distMatch = DISTRICT_AFTER_PREFIX_RE.find(afterCity)
        val afterDist = if (distMatch != null) afterCity.substring(distMatch.range.last + 1).trim() else afterCity
        return afterDist.takeIf { it.isNotEmpty() && it != area }
    }

    private fun stripCityPrefix(area: String): String {
        val cityMatch = REGION_CITY_RE.find(area)
        if (cityMatch != null) return area.substring(cityMatch.range.last + 1).trim()
        val adminMatch = REGION_ADMIN_RE.find(area)
        if (adminMatch != null) return area.substring(adminMatch.range.last + 1).trim()
        return area
    }

    data class ClusterPhotoItem(val key: String, val originalIndex: Int)

    data class ClusterPhotoGroup(
        val title: String,
        val timeRange: String,
        val items: List<ClusterPhotoItem>
    )

    fun resolveCity(fullPlaceName: String?, meta: GeoCoder.GeoMeta? = null): String? =
        meta?.city?.trim()?.takeIf { it.isNotEmpty() } ?: extractRegionLabel(fullPlaceName)

    fun resolveDistrict(fullPlaceName: String?, meta: GeoCoder.GeoMeta? = null): String? =
        meta?.district?.trim()?.takeIf { it.isNotEmpty() } ?: extractDistrictLabel(fullPlaceName)

    fun resolveStreet(fullPlaceName: String?, meta: GeoCoder.GeoMeta? = null): String? =
        meta?.township?.trim()?.takeIf { it.isNotEmpty() } ?: extractStreetLabel(fullPlaceName)

    /**
     * 根据聚合簇内照片的行政区层级，在展开抽屉中动态分组（优先使用高德结构化元数据）：
     * - 含多个城市 → 按城市分组；
     * - 同一城市含多个区县 → 按区县分组；
     * - 同一区县含多个街道 → 按街道分组；
     * - 仅单一街道或不足两组 → 返回空列表（平铺展示，不重复显示分组标题）。
     */
    fun buildClusterPhotoGroups(
        photos: List<TrailTrack.Photo>,
        placeNames: Map<String, String>,
        placeMetas: Map<String, GeoCoder.GeoMeta> = emptyMap()
    ): List<ClusterPhotoGroup> {
        if (photos.size <= 1 || (placeNames.isEmpty() && placeMetas.isEmpty())) return emptyList()
        data class Entry(
            val index: Int,
            val photo: TrailTrack.Photo,
            val raw: String?,
            val city: String?,
            val district: String?,
            val street: String?
        )
        val rawEntries = photos.mapIndexed { idx, p ->
            val key = "${p.wgs.lat},${p.wgs.lon}"
            val meta = placeMetas[key]
            val raw = (meta?.fullName ?: placeNames[key])?.trim()?.takeIf { it.isNotEmpty() }
            Entry(
                index = idx,
                photo = p,
                raw = raw,
                city = resolveCity(raw, meta),
                district = resolveDistrict(raw, meta),
                street = resolveStreet(raw, meta)
            )
        }
        // 若个别点尚未解析完成或离线失败，仅对去重后的已解析坐标就近继承，避免千张同点照片退化为 O(N^2)
        val resolvedDistinct = rawEntries
            .asSequence()
            .filter { it.city != null || it.district != null || it.street != null }
            .distinctBy { "${it.photo.wgs.lat},${it.photo.wgs.lon}" }
            .toList()
        val entries = if (resolvedDistinct.isEmpty() || resolvedDistinct.size == rawEntries.size) {
            rawEntries
        } else {
            rawEntries.map { e ->
                if (e.raw != null) e
                else {
                    val nearest = resolvedDistinct.minByOrNull { Geo.distanceMeters(e.photo.wgs, it.photo.wgs) }
                    val distM = nearest?.let { Geo.distanceMeters(e.photo.wgs, it.photo.wgs) } ?: Double.MAX_VALUE
                    e.copy(
                        city = e.city ?: nearest?.city?.takeIf { distM <= 25_000.0 },
                        district = e.district ?: nearest?.district?.takeIf { distM <= 5_000.0 },
                        street = e.street ?: nearest?.street?.takeIf { distM <= 1_500.0 }
                    )
                }
            }
        }
        val distinctCities = entries.mapNotNull { it.city }.distinct()
        val distinctCityDistricts = entries.mapNotNull {
            val c = it.city
            val d = it.district
            if (!c.isNullOrBlank() && !d.isNullOrBlank()) "$c$d" else GeoCoder.formatCityDistrict(it.raw)
        }.distinct()
        val distinctDistricts = entries.mapNotNull { it.district }.distinct()
        val distinctStreets = entries.mapNotNull { it.street }.distinct()

        val selector: (Entry) -> String = when {
            distinctCities.size > 1 -> { e -> e.city ?: "其他城市" }
            distinctCityDistricts.size > 1 || distinctDistricts.size > 1 -> { e -> e.district ?: "其他区县" }
            distinctStreets.size > 1 -> { e -> e.street ?: "其他街道" }
            else -> return emptyList()
        }

        val grouped = LinkedHashMap<String, MutableList<Entry>>()
        for (e in entries) {
            grouped.getOrPut(selector(e)) { ArrayList() }.add(e)
        }
        if (grouped.size <= 1) return emptyList()
        return grouped.entries.map { (title, list) ->
            val range = formatTimeRangeFromTimes(list.mapNotNull { it.photo.time })
            ClusterPhotoGroup(
                title = title,
                timeRange = range,
                items = list.map { ClusterPhotoItem(it.photo.key, it.index) }
            )
        }
    }

    private val SCENIC_PAREN_TAIL_RE = Regex("\\s*[（(][^）)]*[）)]$")
    private val SCENIC_DASH_TAIL_RE = Regex("\\s*[-—–－]\\s*[^-—–－]+$")
    private val SCENIC_ENTRANCE_TAIL_RE = Regex(
        "(?:游客中心|旅客中心|旅游中心|售票处|检票口|观景台|停车场|索道站|缆车站|服务区|出入口|[东南西北正侧后前]门|\\d+号门|入口|出口|码头)$"
    )

    private val NON_SCENIC_CONTAINS = listOf(
        "火车站", "高铁站", "地铁站", "轻轨站", "公交站", "汽车站", "客运站", "机场", "航站楼",
        "服务区", "收费站", "立交", "高架", "路口", "停车场", "停车楼", "加油站", "充电站",
        "小区", "家园", "公寓", "雅苑", "华庭", "名苑", "新村", "宿舍", "家属院", "住宅", "别墅", "社区",
        "大厦", "写字楼", "办公楼", "工业园", "产业园", "科技园", "软件园", "物流园", "创业园", "孵化器",
        "万达广场", "购物广场", "金融广场", "城市广场", "购物中心", "百货", "商场", "超市",
        "酒店", "宾馆", "民宿", "山庄", "农庄", "饭店", "餐厅", "火锅", "茶楼", "咖啡",
        "医院", "诊所", "药店", "银行", "公司", "工厂", "幼儿园", "小学", "中学", "大学", "学院",
        "号楼", "单元"
    )

    private val NON_SCENIC_ENDINGS = listOf("站", "路", "街", "巷", "道", "号", "栋", "楼", "室", "口", "桥")

    private val SCENIC_CONTAINS_KEYWORDS = listOf(
        "风景名胜区", "风景区", "风貌区", "旅游度假区", "度假区", "旅游区", "景区", "名胜区", "自然保护区", "风景",
        "森林公园", "湿地公园", "主题公园", "地质公园", "遗址公园", "郊野公园", "滨江公园", "体育公园", "儿童公园", "文化公园", "生态公园", "公园",
        "植物园", "动物园", "园博园", "游乐园", "乐园", "欢乐谷", "海洋馆", "水族馆", "方特", "迪士尼", "影视城", "旅游城",
        "博物院", "博物馆", "纪念馆", "美术馆", "艺术馆", "科技馆", "展览馆", "陈列馆",
        "古城", "古镇", "古村", "老街", "古街", "历史街区", "民俗村",
        "遗址", "故居", "陵园", "石窟", "长城", "牌坊", "纪念碑",
        "瀑布", "溶洞", "温泉", "草原", "冰川", "栈道", "索道", "步道", "湿地", "广场"
    )

    private val SCENIC_SINGLE_SUFFIXES = listOf(
        "山", "峰", "峡", "谷", "洞", "泉", "瀑", "湖", "岛", "屿", "湾", "沟",
        "寺", "庙", "观", "宫", "祠", "塔", "阁", "碑", "滩", "陵"
    )

    /** 属于「大景区」级别的骨干后缀（用于把附着的小景点截断归并到所属大景区） */
    private val MAJOR_SCENIC_ANCHOR_SUFFIXES = listOf(
        "风景名胜区", "风景区", "旅游度假区", "度假区", "旅游区", "风貌区", "景区",
        "森林公园", "湿地公园", "主题公园", "地质公园", "园博园", "植物园", "动物园", "公园",
        "博物院", "博物馆", "古城", "古镇", "游乐园"
    )

    private fun isNonScenicPlace(name: String): Boolean {
        if (NON_SCENIC_CONTAINS.any { name.contains(it) }) return true
        // 「xx花园」多为住宅小区，仅保留明确非住宅且偏景区的「御花园」「百花园」
        if (name.contains("花园") && !name.contains("御花园") && !name.contains("百花园")) return true
        // 过滤以交通站点/道路/楼栋结尾的普通地点（保留「老街」「古街」「栈道」「索道」「步道」）
        if (NON_SCENIC_ENDINGS.any { name.endsWith(it) } &&
            !name.endsWith("老街") && !name.endsWith("古街") &&
            !name.endsWith("栈道") && !name.endsWith("索道") && !name.endsWith("步道")
        ) {
            return true
        }
        return false
    }

    private fun isScenicPlace(name: String): Boolean {
        if (name.length < 2 || isNonScenicPlace(name)) return false
        if (SCENIC_CONTAINS_KEYWORDS.any { name.contains(it) }) return true
        return SCENIC_SINGLE_SUFFIXES.any { name.endsWith(it) }
    }

    private fun normalizeMajorScenicName(raw: String): String {
        var cur = raw.trim()
        cur = cur.replace(SCENIC_PAREN_TAIL_RE, "").trim()
        val dashPrefix = cur.replace(SCENIC_DASH_TAIL_RE, "").trim()
        if (dashPrefix.length >= 3 && dashPrefix != cur && isScenicPlace(dashPrefix)) {
            cur = dashPrefix
        }
        val gateStripped = cur.replace(SCENIC_ENTRANCE_TAIL_RE, "").trim()
        if (gateStripped.length >= 2 && gateStripped != cur && isScenicPlace(gateStripped)) {
            cur = gateStripped
        }
        // 若名称为「大景区名 + 内部小景点」（如「重庆园博园巴渝园」），归并到所属大景区
        for (suffix in MAJOR_SCENIC_ANCHOR_SUFFIXES) {
            val idx = cur.indexOf(suffix)
            if (idx > 0) {
                val endIdx = idx + suffix.length
                if (cur.length - endIdx >= 2) {
                    val anchor = cur.substring(0, endIdx).trim()
                    if (isScenicPlace(anchor)) {
                        cur = anchor
                        break
                    }
                }
            }
        }
        return cur
    }

    private val AMAP_SCENIC_TYPE_DES = listOf(
        "风景名胜", "公园", "景点", "植物园", "动物园", "游乐场", "博物馆", "博物院", "纪念馆", "美术馆"
    )

    private fun isMetaNonScenicCode(typeCode: String?): Boolean {
        val code = typeCode?.trim() ?: return false
        return code.startsWith("12") || // 商务住宅
            code.startsWith("15") || // 交通设施服务
            code.startsWith("05") || // 餐饮服务
            code.startsWith("06") || // 购物服务
            code.startsWith("09") || // 医疗保健
            code.startsWith("10") || // 住宿服务
            code.startsWith("16") || // 金融保险
            code.startsWith("17")    // 公司企业
    }

    private fun isMetaScenic(meta: GeoCoder.GeoMeta): Boolean {
        val code = meta.poiTypeCode?.trim().orEmpty()
        if (code.startsWith("11") || code.startsWith("1401")) return true
        val des = meta.poiTypeDes.orEmpty()
        return AMAP_SCENIC_TYPE_DES.any { des.contains(it) }
    }

    /**
     * 从完整地名（`省市区街道 · 具体地名`）与可选高德结构化元数据 [meta] 中提取并归并后的「景区」名称。
     * - 优先使用高德原始 AOI 与 POI 分类码（如 `11xxxx` 风景名胜、`15xxxx` 交通设施、`12xxxx` 商务住宅）；
     * - 旧缓存无 [meta] 时自动降级为地名文本规则；
     * - 统一剥离门区/小景点后缀并归并到大景区名称。
     */
    fun extractScenicLabel(fullName: String?, meta: GeoCoder.GeoMeta? = null): String? {
        val detail = GeoCoder.splitAreaAndDetail(fullName)?.second
        if (meta != null) {
            val aoiNormalized = meta.aoiName?.let { normalizeMajorScenicName(it) }
            val aoiIsScenic = aoiNormalized != null && isScenicPlace(aoiNormalized)
            if (isMetaScenic(meta) || aoiIsScenic) {
                val rawCandidate = when {
                    aoiIsScenic -> aoiNormalized
                    !meta.majorScenic.isNullOrBlank() && !isNonScenicPlace(meta.majorScenic) -> meta.majorScenic
                    !meta.poiTitle.isNullOrBlank() && !isNonScenicPlace(meta.poiTitle) -> meta.poiTitle
                    else -> detail?.substringBefore('·')?.trim()
                } ?: return null
                val normalized = normalizeMajorScenicName(rawCandidate)
                if (!isNonScenicPlace(normalized) && normalized.length >= 2) return normalized
            }
            if (isMetaNonScenicCode(meta.poiTypeCode) && !aoiIsScenic) return null
        }
        val base = detail?.substringBefore('·')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val normalized = normalizeMajorScenicName(base)
        return normalized.takeIf { isScenicPlace(it) }
    }

    /** 将同一轨迹内互为前缀的大景区与子景区名称归并到最短大景区名称 */
    private fun buildCanonicalScenicMap(
        track: TrailTrack.Track,
        placeNames: Map<String, String>,
        placeMetas: Map<String, GeoCoder.GeoMeta> = emptyMap()
    ): Map<String, String> {
        val rawSet = LinkedHashSet<String>()
        for (st in track.stops) {
            val key = "${st.wgs.lat},${st.wgs.lon}"
            extractScenicLabel(placeNames[key], placeMetas[key])?.let { rawSet.add(it) }
        }
        if (rawSet.size <= 1) return emptyMap()
        val sorted = rawSet.sortedBy { it.length }
        val canonicals = ArrayList<String>()
        val mapping = HashMap<String, String>()
        for (name in sorted) {
            val parent = canonicals.firstOrNull { p -> p.length >= 3 && name.startsWith(p) }
            if (parent != null) {
                mapping[name] = parent
            } else {
                canonicals.add(name)
                mapping[name] = name
            }
        }
        return mapping
    }

    /** 按已解析的地名将足迹停留点聚合为城市、区县或景区筛选桶（按照片数降序） */
    fun buildRegionBuckets(
        track: TrailTrack.Track,
        placeNames: Map<String, String>,
        level: TrailSpaceTab = TrailSpaceTab.CITY,
        placeMetas: Map<String, GeoCoder.GeoMeta> = emptyMap()
    ): List<TrailRegionBucket> {
        if (track.stops.isEmpty() || placeNames.isEmpty()) return emptyList()
        val scenicCanon = if (level == TrailSpaceTab.SCENIC) {
            buildCanonicalScenicMap(track, placeNames, placeMetas)
        } else emptyMap()
        val photoCounts = LinkedHashMap<String, Int>()
        val stopCounts = HashMap<String, Int>()
        for (st in track.stops) {
            val key = "${st.wgs.lat},${st.wgs.lon}"
            val rawName = placeNames[key]
            val meta = placeMetas[key]
            val region = when (level) {
                TrailSpaceTab.DISTRICT -> resolveDistrict(rawName, meta)
                TrailSpaceTab.SCENIC -> extractScenicLabel(rawName, meta)?.let { scenicCanon[it] ?: it }
                TrailSpaceTab.CITY -> resolveCity(rawName, meta)
            } ?: continue
            photoCounts[region] = (photoCounts[region] ?: 0) + st.photos.size
            stopCounts[region] = (stopCounts[region] ?: 0) + 1
        }
        return photoCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { (label, photos) ->
                TrailRegionBucket(
                    key = label,
                    label = label,
                    photoCount = photos,
                    stopCount = stopCounts[label] ?: 0
                )
            }
    }

    /** 按所属城市分组的区县列表（城市与区县均按照片数降序） */
    fun buildDistrictGroups(
        track: TrailTrack.Track,
        placeNames: Map<String, String>
    ): List<TrailDistrictGroup> {
        if (track.stops.isEmpty() || placeNames.isEmpty()) return emptyList()
        val photoCounts = LinkedHashMap<Pair<String?, String>, Int>()
        val stopCounts = HashMap<Pair<String?, String>, Int>()
        for (st in track.stops) {
            val key = "${st.wgs.lat},${st.wgs.lon}"
            val rawName = placeNames[key]
            val district = extractDistrictLabel(rawName) ?: continue
            val city = extractRegionLabel(rawName)
            val pair = city to district
            photoCounts[pair] = (photoCounts[pair] ?: 0) + st.photos.size
            stopCounts[pair] = (stopCounts[pair] ?: 0) + 1
        }
        if (photoCounts.isEmpty()) return emptyList()
        val byCity = LinkedHashMap<String?, MutableList<TrailRegionBucket>>()
        photoCounts.entries.forEach { (pair, photos) ->
            byCity.getOrPut(pair.first) { ArrayList() }.add(
                TrailRegionBucket(
                    key = pair.second,
                    label = pair.second,
                    photoCount = photos,
                    stopCount = stopCounts[pair] ?: 0
                )
            )
        }
        return byCity.entries
            .map { (city, list) ->
                val sortedList = list.sortedWith(
                    compareByDescending<TrailRegionBucket> { it.photoCount }.thenBy { it.label }
                )
                TrailDistrictGroup(
                    cityLabel = city,
                    districts = sortedList.map { b ->
                        val scopedKey = if (!city.isNullOrBlank()) "$city|${b.label}" else b.label
                        b.copy(key = scopedKey)
                    }
                )
            }
            .sortedWith(
                compareByDescending<TrailDistrictGroup> { grp ->
                    grp.districts.sumOf { it.photoCount }
                }.thenBy { it.cityLabel ?: "\uFFFF" }
            )
    }

    /** 按 [TrailSpaceFilter]（多选城市/区县/景区并集）过滤足迹 */
    fun filterBySpace(
        track: TrailTrack.Track,
        filter: TrailSpaceFilter,
        placeNames: Map<String, String>,
        placeMetas: Map<String, GeoCoder.GeoMeta> = emptyMap()
    ): TrailTrack.Track {
        if (filter.isAll) return track
        val scenicCanon = if (filter.scenics.isNotEmpty()) {
            buildCanonicalScenicMap(track, placeNames, placeMetas)
        } else emptyMap()
        val matchedPhotos = ArrayList<TrailTrack.Photo>()
        for (st in track.stops) {
            val key = "${st.wgs.lat},${st.wgs.lon}"
            val rawName = placeNames[key]
            val meta = placeMetas[key]
            val city = resolveCity(rawName, meta)
            val district = resolveDistrict(rawName, meta)
            val scenic = extractScenicLabel(rawName, meta)?.let { scenicCanon[it] ?: it }
            val cityHit = filter.cities.isNotEmpty() && city in filter.cities
            val districtHit = filter.districts.isNotEmpty() && district != null && filter.districts.any { dKey ->
                val sep = dKey.indexOf('|')
                if (sep >= 0) {
                    val reqCity = dKey.substring(0, sep)
                    val reqDist = dKey.substring(sep + 1)
                    city == reqCity && district == reqDist
                } else {
                    district == dKey
                }
            }
            val scenicHit = filter.scenics.isNotEmpty() && scenic != null && scenic in filter.scenics
            if (cityHit || districtHit || scenicHit) {
                matchedPhotos.addAll(st.photos)
            }
        }
        return TrailTrack.of(matchedPhotos, track.title)
    }

    /** 空间筛选精简标签（未筛选时返回 null，多选时简洁聚合） */
    fun formatSpaceFilterLabel(filter: TrailSpaceFilter): String? {
        if (filter.isAll) return null
        val displayDistricts = filter.districts.map { dKey -> dKey.substringAfter('|') }
        val ordered = filter.cities.toList() + displayDistricts + filter.scenics.toList()
        return when (ordered.size) {
            0 -> null
            1 -> ordered.first()
            else -> "${ordered.first()} 等${ordered.size}地"
        }
    }

    private val CN_DATE_RANGE_RE = Regex("^(\\d{4})年(\\d{2})月(\\d{2})日\\s*[~～\\-–—→]\\s*(\\d{4})年(\\d{2})月(\\d{2})日$")

    /**
     * 将日期范围（如 `2025年03月01日 ~ 2026年12月09日`）规整为去前导零的紧凑中文年月日范围，
     * 保证在顶栏悬浮胶囊与自定义筛选卡内均以「年月日」完整显示、单行不截断不换行：
     * - 同日：`2026年12月9日`
     * - 同年：`2026年5月1日–12月9日`
     * - 跨年：`2025年3月1日–2026年12月9日`
     */
    fun compactDateRangeText(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val m = CN_DATE_RANGE_RE.matchEntire(trimmed) ?: return trimmed
        val y1 = m.groupValues[1]
        val m1 = m.groupValues[2].toIntOrNull() ?: return trimmed
        val d1 = m.groupValues[3].toIntOrNull() ?: return trimmed
        val y2 = m.groupValues[4]
        val m2 = m.groupValues[5].toIntOrNull() ?: return trimmed
        val d2 = m.groupValues[6].toIntOrNull() ?: return trimmed
        return when {
            y1 == y2 && m1 == m2 && d1 == d2 -> "${y1}年${m1}月${d1}日"
            y1 == y2 -> "${y1}年${m1}月${d1}日~${m2}月${d2}日"
            else -> "${y1}年${m1}月${d1}日~${y2}年${m2}月${d2}日"
        }
    }

    /**
     * 合并多张照片的地名，提取共同行政区前缀（供聚合卡片/抽屉顶部标题使用）：
     * - 全部同街道：返回完整「市区街道」（如 `重庆市两江新区鸳鸯街道`）；
     * - 跨街道同区县：收敛为「市 + 区/县」（如 `重庆市两江新区`）；
     * - 跨区县同城市：收敛为「城市」（如 `重庆市`）；
     * - 跨城市：最多展示前 3 个城市名（2~3 个展示「城市A、城市B、城市C」，超过 3 个展示「城市A、城市B、城市C等N地」）。
     */
    fun formatCommonAreaTitle(rawPlaceNames: Collection<String?>): String? {
        val valid = rawPlaceNames.mapNotNull { it?.trim()?.takeIf { s -> s.isNotEmpty() } }
        if (valid.isEmpty()) return null
        val fullAreas = valid.mapNotNull { GeoCoder.formatAreaOnly(it) ?: it }.distinct()
        if (fullAreas.size == 1) return fullAreas.first()
        val cityDistricts = valid.mapNotNull { GeoCoder.formatCityDistrict(it) }.distinct()
        if (cityDistricts.size == 1) return cityDistricts.first()
        val cities = valid.mapNotNull { extractRegionLabel(it) }.distinct()
        if (cities.size == 1) return cities.first()
        if (cities.size in 2..3) return cities.joinToString("、")
        if (cities.size > 3) return "${cities.take(3).joinToString("、")}等${cities.size}地"
        return fullAreas.firstOrNull()
    }

    /** 顶栏单行筛选胶囊组合文案（无相册名，直接呈现时间/空间多选筛选状态） */
    fun formatCombinedFilterLabel(
        timeFilter: TrailTimeFilter,
        spaceFilter: TrailSpaceFilter,
        fallbackDateRange: String
    ): String {
        val cleanFallback = fallbackDateRange.takeUnless { it == "没有拍摄时间" }.orEmpty()
        val timeText = if (timeFilter.isAll) null
        else formatTimeFilterLabel(timeFilter, cleanFallback)
        val spaceText = formatSpaceFilterLabel(spaceFilter)
        return when {
            timeText != null && spaceText != null -> "$timeText · $spaceText"
            timeText != null -> timeText
            spaceText != null -> spaceText
            else -> compactDateRangeText(cleanFallback).ifBlank { "全部足迹" }
        }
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
     * 视口裁剪 + 自适应网格聚合：
     * 1. 若提供了 [bounds]（minLat, maxLat, minLon, maxLon），先剔除屏幕视口外的停留点；
     * 2. 按 [cellMeters] 网格聚合，并迭代放大网格直到结果不超过 [maxClusters]（默认 40 个），
     *    保证 1 万张乃至 10 万张照片在任何缩放级别下都只创建常数级 Marker，地图始终 60fps。
     */
    private fun orderClusterPhotos(
        photos: List<TrailTrack.Photo>,
        newestFirst: Boolean
    ): List<TrailTrack.Photo> {
        if (photos.size <= 1) return photos
        return if (newestFirst) {
            photos.sortedWith(compareByDescending<TrailTrack.Photo> { it.time ?: LocalDateTime.MIN })
        } else {
            photos.sortedWith(compareBy<TrailTrack.Photo> { it.time ?: LocalDateTime.MAX })
        }
    }

    fun buildPhotoClusters(
        stops: List<TrailTrack.Stop>,
        cellMeters: Double,
        bounds: DoubleArray? = null,
        maxClusters: Int = 40,
        newestFirst: Boolean = false
    ): List<TrailPhotoCluster> {
        if (stops.isEmpty()) return emptyList()
        val indexedVisible = ArrayList<Pair<Int, TrailTrack.Stop>>(stops.size.coerceAtMost(256))
        if (bounds != null && bounds.size == 4) {
            val minLat = bounds[0]
            val maxLat = bounds[1]
            val minLon = bounds[2]
            val maxLon = bounds[3]
            stops.forEachIndexed { idx, st ->
                val lat = st.wgs.lat
                val lon = st.wgs.lon
                if (lat in minLat..maxLat && lon in minLon..maxLon) {
                    indexedVisible.add(idx to st)
                }
            }
        } else {
            stops.forEachIndexed { idx, st -> indexedVisible.add(idx to st) }
        }
        if (indexedVisible.isEmpty()) return emptyList()

        val limit = maxClusters.coerceAtLeast(1)
        if ((cellMeters <= 0.0 || indexedVisible.size == 1) && indexedVisible.size <= limit) {
            return indexedVisible.map { (idx, st) ->
                val ordered = orderClusterPhotos(st.photos, newestFirst)
                TrailPhotoCluster(
                    id = "stop_${idx}_${ordered.first().key}",
                    stopIndex = idx,
                    wgs = st.wgs,
                    photos = ordered,
                    stopCount = 1,
                    isStart = idx == 0,
                    isEnd = stops.size > 1 && idx == stops.lastIndex
                )
            }
        }

        var stepMeters = if (cellMeters > 0.0) cellMeters else 80.0
        var result: List<TrailPhotoCluster> = emptyList()
        for (attempt in 0 until 10) {
            result = clusterIndexedStops(indexedVisible, stops.size, stepMeters, newestFirst)
            if (result.size <= limit) break
            stepMeters *= 1.85
        }
        if (result.size > limit) {
            // 极端兜底：保留起点、终点与照片数最多的前 limit 个气泡
            val pinned = result.filter { it.isStart || it.isEnd }
            val others = result
                .filterNot { it.isStart || it.isEnd }
                .sortedByDescending { it.totalPhotos }
                .take((limit - pinned.size).coerceAtLeast(0))
            return (pinned + others).sortedBy { it.stopIndex }
        }
        return result
    }

    /**
     * 按每组封面照片（第一张）的拍摄时间决定绘制叠放顺序（列表越靠后，zIndex 越高、越在最上层）：
     * - newestFirst = true（降序）：封面时间越新越靠后（最新压在最上面），无时间的压在最底下；
     * - newestFirst = false（升序）：封面时间越旧越靠后（最旧压在最上面），无时间的压在最底下。
     */
    fun sortClustersForDrawOrder(
        clusters: List<TrailPhotoCluster>,
        newestFirst: Boolean
    ): List<TrailPhotoCluster> {
        if (clusters.size <= 1) return clusters
        return clusters.sortedWith { a, b ->
            val ta = a.coverPhoto.time
            val tb = b.coverPhoto.time
            when {
                ta == null && tb == null -> a.stopIndex.compareTo(b.stopIndex)
                ta == null -> -1
                tb == null -> 1
                newestFirst -> {
                    val cmp = ta.compareTo(tb)
                    if (cmp != 0) cmp else a.stopIndex.compareTo(b.stopIndex)
                }
                else -> {
                    val cmp = tb.compareTo(ta)
                    if (cmp != 0) cmp else a.stopIndex.compareTo(b.stopIndex)
                }
            }
        }
    }

    private fun clusterIndexedStops(
        indexedStops: List<Pair<Int, TrailTrack.Stop>>,
        totalStopsCount: Int,
        cellMeters: Double,
        newestFirst: Boolean = false
    ): List<TrailPhotoCluster> {
        val cellLat = cellMeters / 111_320.0
        val byCell = LinkedHashMap<Long, MutableList<Pair<Int, TrailTrack.Stop>>>(indexedStops.size.coerceAtMost(128))
        for (pair in indexedStops) {
            val st = pair.second
            val cosLat = cos(Math.toRadians(st.wgs.lat)).coerceAtLeast(0.2)
            val cellLon = cellMeters / (111_320.0 * cosLat)
            val row = floor(st.wgs.lat / cellLat).toLong()
            val col = floor(st.wgs.lon / cellLon).toLong()
            val key = (row shl 32) xor (col and 0xFFFF_FFFFL)
            byCell.getOrPut(key) { ArrayList(2) }.add(pair)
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
                if (totalStopsCount > 1 && idx == totalStopsCount - 1) hasEnd = true
            }
            val orderedPhotos = orderClusterPhotos(mergedPhotos, newestFirst)
            val center = GeoPoint(sumLat / weightSum, sumLon / weightSum)
            out.add(
                TrailPhotoCluster(
                    id = "cluster_${firstIdx}_${orderedPhotos.first().key}_${orderedPhotos.size}",
                    stopIndex = firstIdx,
                    wgs = center,
                    photos = orderedPhotos,
                    stopCount = bucket.size,
                    isStart = hasStart,
                    isEnd = hasEnd
                )
            )
        }
        return out
    }

    /**
     * 对用于绘线的停留点序列进行自适应抽稀，避免万张照片产生数千段独立折线拖垮地图 GL 帧率。
     * 始终保留起点和终点，并保证输出点数不超过 [maxStops]。
     */
    fun simplifyStopsForLine(
        stops: List<TrailTrack.Stop>,
        maxStops: Int = 120
    ): List<GeoPoint> {
        if (stops.size <= 1) return stops.map { it.wgs }
        if (stops.size <= maxStops) {
            val out = ArrayList<GeoPoint>(stops.size)
            for (st in stops) {
                if (out.isEmpty() || !isSameStop(out.last(), st.wgs)) {
                    out.add(st.wgs)
                }
            }
            return out
        }
        val raw = stops.map { it.wgs }
        var minMeters = 120.0
        var simplified = decimateGeoPoints(raw, minMeters)
        var guard = 0
        while (simplified.size > maxStops && guard < 8) {
            minMeters *= 2.0
            simplified = decimateGeoPoints(raw, minMeters)
            guard++
        }
        if (simplified.size > maxStops) {
            val sampled = ArrayList<GeoPoint>(maxStops)
            val step = (simplified.size - 1).toDouble() / (maxStops - 1).toDouble()
            for (i in 0 until maxStops) {
                sampled.add(simplified[(i * step).toInt().coerceIn(0, simplified.lastIndex)])
            }
            return sampled
        }
        return simplified
    }

    private fun decimateGeoPoints(pts: List<GeoPoint>, minMeters: Double): List<GeoPoint> {
        if (pts.size <= 2) return pts
        val out = ArrayList<GeoPoint>(pts.size.coerceAtMost(256))
        out.add(pts.first())
        var last = pts.first()
        for (i in 1 until pts.lastIndex) {
            val cur = pts[i]
            if (Geo.distanceMeters(last, cur) >= minMeters) {
                out.add(cur)
                last = cur
            }
        }
        if (!isSameStop(out.last(), pts.last())) {
            out.add(pts.last())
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

    /** 格式化停留点拍摄时段（无论照片如何排序，始终从小到大，统一中文年月日与 `~` 连接符） */
    fun formatClusterTimeRange(cluster: TrailPhotoCluster): String {
        return formatTimeRangeFromTimes(cluster.photos.mapNotNull { it.time })
    }

    private fun formatTimeRangeFromTimes(times: List<java.time.LocalDateTime>): String {
        if (times.isEmpty()) return "无拍摄时间"
        val first = times.min()
        val last = times.max()
        val firstDate = first.toLocalDate()
        val lastDate = last.toLocalDate()
        return when {
            first == last || (firstDate == lastDate && first.format(CLOCK_FMT) == last.format(CLOCK_FMT)) ->
                "${firstDate.format(DATE_CN_FULL_FMT)} ${first.format(CLOCK_FMT)}"
            firstDate == lastDate ->
                "${firstDate.format(DATE_CN_FULL_FMT)} ${first.format(CLOCK_FMT)}~${last.format(CLOCK_FMT)}"
            firstDate.year == lastDate.year ->
                "${firstDate.format(DATE_CN_FULL_FMT)}~${lastDate.format(DAY_SHORT_FMT)}"
            else ->
                "${firstDate.format(DATE_CN_FULL_FMT)}~${lastDate.format(DATE_CN_FULL_FMT)}"
        }
    }

    /** 格式化单处停留点纯时间文案（不含张数，供足迹地点列表第二行拼接） */
    fun formatStopTimeOnly(stop: TrailTrack.Stop): String? {
        val first = stop.photos.firstNotNullOfOrNull { it.time } ?: return null
        val last = stop.photos.lastOrNull { it.time != null }?.time ?: first
        val firstClock = first.format(CLOCK_FMT)
        val lastClock = last.format(CLOCK_FMT)
        return when {
            first.toLocalDate() == last.toLocalDate() ->
                if (firstClock == lastClock) firstClock else "$firstClock~$lastClock"
            else -> "${first.toLocalDate().format(DAY_SHORT_FMT)}~${last.toLocalDate().format(DAY_SHORT_FMT)}"
        }
    }

    /** 计算相邻停留点之间的直线距离，并判断是否适合发起贴路规划 */
    fun shouldPlanRoadLeg(from: GeoPoint, to: GeoPoint): Boolean {
        val m = Geo.distanceMeters(from, to)
        return m in ROAD_SNAP_MIN_METERS..ROAD_SNAP_MAX_METERS
    }

    /** 在 [stops] 中定位当前气泡对应的停留点索引，供底栏「上一处 / 下一处」跨视口稳定切换 */
    fun findClusterStopIndex(
        stops: List<TrailTrack.Stop>,
        cluster: TrailPhotoCluster
    ): Int {
        if (stops.isEmpty()) return -1
        val coverKey = cluster.coverPhoto.key
        val byKey = stops.indexOfFirst { st -> st.photos.any { it.key == coverKey } }
        if (byKey >= 0) return byKey
        return cluster.stopIndex.takeIf { it in stops.indices } ?: -1
    }

    /** 将指定索引的停留点封装为底部预览卡片可用的 [TrailPhotoCluster] */
    fun stopToCluster(
        stops: List<TrailTrack.Stop>,
        index: Int
    ): TrailPhotoCluster? {
        val stop = stops.getOrNull(index) ?: return null
        val cover = stop.photos.firstOrNull() ?: return null
        return TrailPhotoCluster(
            id = "stop_${index}_${cover.key}",
            stopIndex = index,
            wgs = stop.wgs,
            photos = stop.photos,
            stopCount = 1,
            isStart = index == 0,
            isEnd = stops.size > 1 && index == stops.lastIndex
        )
    }

    /** 判断一段坐标点是否大致相等，避免重复线段 */
    fun isSameStop(a: GeoPoint, b: GeoPoint): Boolean =
        abs(a.lat - b.lat) < 1e-6 && abs(a.lon - b.lon) < 1e-6
}
