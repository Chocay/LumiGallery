package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.GeoPoint
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailGeometryTest {

    @Test
    fun 弧线生成起终点精确且中点偏离直线() {
        val from = GeoPoint(31.2304, 121.4737) // 上海
        val to = GeoPoint(30.5728, 104.0668)   // 成都
        val pts = TrailGeometry.buildArcPoints(from, to, steps = 20, curvature = 0.16)
        assertEquals(21, pts.size)
        assertEquals(from.lat, pts.first().lat, 1e-6)
        assertEquals(from.lon, pts.first().lon, 1e-6)
        assertEquals(to.lat, pts.last().lat, 1e-6)
        assertEquals(to.lon, pts.last().lon, 1e-6)

        val linearMidLat = (from.lat + to.lat) * 0.5
        val arcMid = pts[10]
        assertTrue("弧线中点应向北微弯", arcMid.lat > linearMidLat)
    }

    @Test
    fun 按天分组与单日筛选统计准确() {
        val photos = listOf(
            TrailTrack.Photo("p1", "1.jpg", GeoPoint(30.000, 104.000), LocalDateTime.of(2025, 5, 1, 9, 0)),
            TrailTrack.Photo("p2", "2.jpg", GeoPoint(30.010, 104.010), LocalDateTime.of(2025, 5, 1, 10, 0)),
            TrailTrack.Photo("p3", "3.jpg", GeoPoint(30.200, 104.200), LocalDateTime.of(2025, 5, 2, 11, 0))
        )
        val track = TrailTrack.of(photos, "川西行")
        val stats = TrailGeometry.computeStats(track)
        assertEquals(3, stats.photoCount)
        assertEquals(3, stats.stopCount)
        assertEquals(2, stats.dayCount)
        assertTrue(stats.estimatedMeters > 10_000.0)

        val buckets = TrailGeometry.buildDayBuckets(track)
        assertEquals(2, buckets.size)
        assertEquals(LocalDate.of(2025, 5, 2), buckets[0].date)
        assertEquals(1, buckets[0].photoCount)
        assertEquals(LocalDate.of(2025, 5, 1), buckets[1].date)
        assertEquals(2, buckets[1].photoCount)

        val day1 = TrailGeometry.filterByDate(track, LocalDate.of(2025, 5, 1))
        assertEquals(2, day1.photos.size)
        assertEquals(listOf("p1", "p2"), day1.photos.map { it.key })
    }

    @Test
    fun 照片气泡聚合保留簇内全部照片与起终点标记() {
        val stops = listOf(
            TrailTrack.Stop(
                GeoPoint(30.0000, 104.0000),
                listOf(TrailTrack.Photo("a", "a.jpg", GeoPoint(30.0000, 104.0000), LocalDateTime.of(2025, 5, 1, 9, 0)))
            ),
            TrailTrack.Stop(
                GeoPoint(30.0005, 104.0005),
                listOf(TrailTrack.Photo("b", "b.jpg", GeoPoint(30.0005, 104.0005), LocalDateTime.of(2025, 5, 1, 9, 5)))
            ),
            TrailTrack.Stop(
                GeoPoint(31.0000, 105.0000),
                listOf(TrailTrack.Photo("c", "c.jpg", GeoPoint(31.0000, 105.0000), LocalDateTime.of(2025, 5, 1, 14, 0)))
            )
        )
        val merged = TrailGeometry.buildPhotoClusters(stops, cellMeters = 5_000.0)
        assertEquals(2, merged.size)
        assertEquals(2, merged[0].totalPhotos)
        assertTrue(merged[0].isStart)
        assertEquals(listOf("a", "b"), merged[0].photos.map { it.key })
        assertTrue(merged[1].isEnd)
        assertEquals(listOf("c"), merged[1].photos.map { it.key })
    }

    @Test
    fun 距离格式化符合米与公里规范() {
        assertEquals("0 m", TrailGeometry.formatDistance(0.0))
        assertEquals("450 m", TrailGeometry.formatDistance(450.2))
        assertEquals("12.4 km", TrailGeometry.formatDistance(12_420.0))
        assertEquals("1250 km", TrailGeometry.formatDistance(1_250_000.0))
    }

    @Test
    fun GPX导入解析与时间戳线性插值匹配准确() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1">
              <trk>
                <name>折多山徒步</name>
                <trkseg>
                  <trkpt lat="30.0000" lon="101.8000">
                    <ele>4100</ele>
                    <time>2025-05-01T02:00:00Z</time>
                  </trkpt>
                  <trkpt lat="30.0200" lon="101.8200">
                    <ele>4298</ele>
                    <time>2025-05-01T02:20:00Z</time>
                  </trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()
        val parsed = GpxImporter.parse(ByteArrayInputStream(xml.toByteArray()), "fallback")
        assertNotNull(parsed)
        assertEquals("折多山徒步", parsed!!.name)
        assertEquals(1, parsed.segments.size)
        assertEquals(2, parsed.pointCount)
        assertTrue(parsed.totalMeters > 2_000.0)

        // 中间时刻（02:10 UTC）应插值到 (30.01, 101.81)
        val mid = GpxImporter.matchTime(
            photoTime = LocalDateTime.of(2025, 5, 1, 2, 10),
            zone = ZoneOffset.UTC,
            gpx = parsed,
            maxGapMinutes = 30L
        )
        assertNotNull(mid)
        assertEquals(30.01, mid!!.lat, 1e-4)
        assertEquals(101.81, mid.lon, 1e-4)

        // 超出 maxGapMinutes 应返回 null
        val tooFar = GpxImporter.matchTime(
            photoTime = LocalDateTime.of(2025, 5, 1, 6, 0),
            zone = ZoneOffset.UTC,
            gpx = parsed,
            maxGapMinutes = 30L
        )
        assertNull(tooFar)
    }

    @Test
    fun 万张照片视口裁剪与自适应聚合严守气泡上限且抽稀保留首尾() {
        val stops = ArrayList<TrailTrack.Stop>(2_000)
        val baseTime = LocalDateTime.of(2024, 1, 1, 8, 0)
        for (i in 0 until 2_000) {
            val lat = 22.0 + (i % 200) * 0.08
            val lon = 100.0 + (i / 200) * 1.5
            val g = GeoPoint(lat, lon)
            val photos = List(5) { j ->
                TrailTrack.Photo("p_${i}_$j", "img_${i}_$j.jpg", g, baseTime.plusHours(i.toLong()))
            }
            stops.add(TrailTrack.Stop(g, photos))
        }

        // 即使 cellMeters = 0（高缩放），全局气泡数仍严格 <= 38
        val capped = TrailGeometry.buildPhotoClusters(stops, cellMeters = 0.0, maxClusters = 38)
        assertTrue("气泡数应不超过 38，实际 ${capped.size}", capped.size <= 38)
        assertTrue(capped.isNotEmpty())

        // 视口裁剪仅保留范围内的停留点
        val subBounds = doubleArrayOf(22.0, 23.0, 100.0, 102.0)
        val inView = TrailGeometry.buildPhotoClusters(stops, cellMeters = 5_000.0, bounds = subBounds, maxClusters = 38)
        assertTrue(inView.isNotEmpty())
        assertTrue(inView.all { it.wgs.lat in 21.9..23.1 && it.wgs.lon in 99.9..102.1 })

        // 绘线抽稀上限 110 且保留首尾
        val simplified = TrailGeometry.simplifyStopsForLine(stops, maxStops = 110)
        assertTrue("抽稀后应 <= 110 点，实际 ${simplified.size}", simplified.size <= 110)
        assertEquals(stops.first().wgs, simplified.first())
        assertEquals(stops.last().wgs, simplified.last())
    }

    @Test
    fun 按月分层分组与相邻时段步进切换准确() {
        val photos = listOf(
            TrailTrack.Photo("p1", "1.jpg", GeoPoint(30.000, 104.000), LocalDateTime.of(2025, 3, 2, 9, 0)),
            TrailTrack.Photo("p2", "2.jpg", GeoPoint(30.100, 104.100), LocalDateTime.of(2025, 5, 1, 10, 0)),
            TrailTrack.Photo("p3", "3.jpg", GeoPoint(30.200, 104.200), LocalDateTime.of(2025, 5, 2, 11, 0)),
            TrailTrack.Photo("p4", "4.jpg", GeoPoint(30.300, 104.300), LocalDateTime.of(2026, 1, 5, 12, 0))
        )
        val track = TrailTrack.of(photos, "年度足迹")
        val months = TrailGeometry.buildMonthBuckets(track)
        val days = TrailGeometry.buildDayBuckets(track)

        // 月份倒序排列且准确统计照片数与停留点数
        assertEquals(3, months.size)
        assertEquals(YearMonth.of(2026, 1), months[0].yearMonth)
        assertEquals(1, months[0].photoCount)
        assertEquals(1, months[0].stopCount)
        assertEquals(YearMonth.of(2025, 5), months[1].yearMonth)
        assertEquals(2, months[1].photoCount)
        assertEquals(2, months[1].stopCount)
        assertEquals(YearMonth.of(2025, 3), months[2].yearMonth)

        // 按月过滤仅保留目标月份照片（支持多选）
        val mayOnly = TrailGeometry.filterByTime(track, TrailTimeFilter(months = setOf(YearMonth.of(2025, 5))))
        assertEquals(listOf("p2", "p3"), mayOnly.photos.map { it.key })

        val twoMonths = TrailGeometry.filterByTime(
            track,
            TrailTimeFilter(months = setOf(YearMonth.of(2025, 3), YearMonth.of(2026, 1)))
        )
        assertEquals(listOf("p1", "p4"), twoMonths.photos.map { it.key })
        assertEquals(
            "26年1月 等2个月",
            TrailGeometry.formatTimeFilterLabel(
                TrailTimeFilter(months = setOf(YearMonth.of(2025, 3), YearMonth.of(2026, 1))),
                ""
            )
        )

        // 跨度 <= 7 天默认按天，> 7 天且跨多月默认按月
        assertEquals(TrailTimeFilterTab.DAY, TrailGeometry.defaultTimeFilterTab(days, months))
        val manyDays = (1..10).map { d ->
            TrailDayBucket(LocalDate.of(2025, 5, d), "5月${d}日", 2, 1)
        }
        assertEquals(TrailTimeFilterTab.MONTH, TrailGeometry.defaultTimeFilterTab(manyDays, months))
    }

    @Test
    fun spaceFilter_extractsRegionBuildsBucketsAndFiltersByRegionOrBounds() {
        assertEquals("重庆市", TrailGeometry.extractRegionLabel("重庆市两江新区鸳鸯街道 · 重庆园博园"))
        assertEquals("成都市", TrailGeometry.extractRegionLabel("四川省成都市武侯区望江路街道 · 锦里"))
        assertEquals("北京市", TrailGeometry.extractRegionLabel("北京市东城区东华门街道"))
        // 纯区县名绝不混入「城市」列表
        assertNull(TrailGeometry.extractRegionLabel("两江新区鸳鸯街道 · 重庆园博园"))
        assertEquals("两江新区", TrailGeometry.extractDistrictLabel("重庆市两江新区鸳鸯街道 · 重庆园博园"))
        assertEquals("武侯区", TrailGeometry.extractDistrictLabel("四川省成都市武侯区望江路街道 · 锦里"))
        assertEquals("东城区", TrailGeometry.extractDistrictLabel("北京市东城区东华门街道"))
        assertNull(TrailGeometry.extractRegionLabel("未知具体地名"))
        assertNull(TrailGeometry.extractRegionLabel("  "))

        val pCq1 = TrailTrack.Photo("cq1", "cq1.jpg", GeoPoint(29.60, 106.55), LocalDateTime.of(2026, 5, 1, 10, 0))
        val pCq2 = TrailTrack.Photo("cq2", "cq2.jpg", GeoPoint(29.60, 106.55), LocalDateTime.of(2026, 5, 1, 10, 5))
        val pCd = TrailTrack.Photo("cd1", "cd1.jpg", GeoPoint(30.65, 104.06), LocalDateTime.of(2026, 5, 2, 11, 0))
        val track = TrailTrack.of(listOf(pCq1, pCq2, pCd), "川渝行程")
        val names = mapOf(
            "${track.stops[0].wgs.lat},${track.stops[0].wgs.lon}" to "重庆市渝北区龙溪街道 · 某公园",
            "${track.stops[1].wgs.lat},${track.stops[1].wgs.lon}" to "四川省成都市武侯区望江路街道 · 锦里"
        )

        val buckets = TrailGeometry.buildRegionBuckets(track, names, TrailSpaceTab.CITY)
        assertEquals(listOf("重庆市", "成都市"), buckets.map { it.label })
        assertEquals(2, buckets[0].photoCount)
        assertEquals(1, buckets[1].photoCount)

        val districtGroups = TrailGeometry.buildDistrictGroups(track, names)
        assertEquals(listOf("重庆市", "成都市"), districtGroups.map { it.cityLabel })
        assertEquals(listOf("渝北区"), districtGroups[0].districts.map { it.label })
        assertEquals(listOf("重庆市|渝北区"), districtGroups[0].districts.map { it.key })
        assertEquals(listOf("武侯区"), districtGroups[1].districts.map { it.label })

        val cdOnly = TrailGeometry.filterBySpace(track, TrailSpaceFilter(cities = setOf("成都市")), names)
        assertEquals(listOf("cd1"), cdOnly.photos.map { it.key })

        val yubeiScoped = TrailGeometry.filterBySpace(
            track,
            TrailSpaceFilter(districts = setOf("重庆市|渝北区")),
            names
        )
        assertEquals(listOf("cq1", "cq2"), yubeiScoped.photos.map { it.key })

        val yubeiOnly = TrailGeometry.filterBySpace(
            track,
            TrailSpaceFilter(districts = setOf("渝北区")),
            names
        )
        assertEquals(listOf("cq1", "cq2"), yubeiOnly.photos.map { it.key })

        assertEquals(
            "26年5月 · 成都市",
            TrailGeometry.formatCombinedFilterLabel(
                TrailTimeFilter(months = setOf(YearMonth.of(2026, 5))),
                TrailSpaceFilter(cities = setOf("成都市")),
                "2026年5月"
            )
        )
        assertEquals(
            "重庆市 等2地",
            TrailGeometry.formatCombinedFilterLabel(
                TrailTimeFilter.All,
                TrailSpaceFilter(cities = setOf("重庆市", "成都市")),
                "2026年5月"
            )
        )
        // 日期范围紧凑中文年月日 + `~` 连接符：跨年 / 同年 / 同日均单行完整显示
        assertEquals("2025年3月1日~2026年12月9日", TrailGeometry.compactDateRangeText("2025年03月01日 ~ 2026年12月09日"))
        assertEquals("2026年5月1日~12月9日", TrailGeometry.compactDateRangeText("2026年05月01日 ~ 2026年12月09日"))
        assertEquals("2026年12月9日", TrailGeometry.compactDateRangeText("2026年12月09日 ~ 2026年12月09日"))

        // 停留点时间范围（中文年月日 + `~`）与纯时间（不含张数）
        val sameDayCluster = TrailPhotoCluster(
            id = "c1",
            stopIndex = 0,
            wgs = pCq1.wgs,
            photos = listOf(pCq1, pCq2),
            stopCount = 1,
            isStart = true,
            isEnd = false
        )
        assertEquals("2026年5月1日 10:00~10:05", TrailGeometry.formatClusterTimeRange(sameDayCluster))
        assertEquals("10:00~10:05", TrailGeometry.formatStopTimeOnly(track.stops[0]))
        assertEquals("11:00", TrailGeometry.formatStopTimeOnly(track.stops[1]))

        // 按天多选过滤
        val dayFilter = TrailTimeFilter(days = setOf(LocalDate.of(2026, 5, 2)))
        assertEquals(listOf("cd1"), TrailGeometry.filterByTime(track, dayFilter).photos.map { it.key })
        assertEquals("2026年5月2日", TrailGeometry.formatTimeFilterLabel(dayFilter, ""))
    }

    @Test
    fun sameDistrictNameInDifferentCitiesDoesNotLeak() {
        val sjz = TrailTrack.Photo("sjz1", "sjz1.jpg", GeoPoint(38.042, 114.514), LocalDateTime.of(2026, 6, 1, 9, 0))
        val hd = TrailTrack.Photo("hd1", "hd1.jpg", GeoPoint(36.625, 114.490), LocalDateTime.of(2026, 6, 2, 10, 0))
        val track = TrailTrack.of(listOf(sjz, hd), "跨城同名区县")
        val names = mapOf(
            "${track.stops[0].wgs.lat},${track.stops[0].wgs.lon}" to "河北省石家庄市桥西区中山西路 · 新百广场",
            "${track.stops[1].wgs.lat},${track.stops[1].wgs.lon}" to "河北省邯郸市桥西区中华北大街 · 某公园"
        )
        val groups = TrailGeometry.buildDistrictGroups(track, names)
        assertEquals(listOf("石家庄市", "邯郸市"), groups.map { it.cityLabel })
        assertEquals(listOf("石家庄市|桥西区"), groups[0].districts.map { it.key })
        assertEquals(listOf("邯郸市|桥西区"), groups[1].districts.map { it.key })

        val sjzQiaoxi = TrailGeometry.filterBySpace(
            track,
            TrailSpaceFilter(districts = setOf("石家庄市|桥西区")),
            names
        )
        assertEquals(listOf("sjz1"), sjzQiaoxi.photos.map { it.key })
        assertEquals(
            "桥西区",
            TrailGeometry.formatSpaceFilterLabel(TrailSpaceFilter(districts = setOf("石家庄市|桥西区")))
        )
    }

    @Test
    fun timeAndSpaceCombineWhileGranularitiesAreMutuallyExclusive() {
        val monthOnly = TrailTimeFilter.All.withMonths(setOf(YearMonth.of(2026, 5)))
        val switchedToDay = monthOnly.withDays(setOf(LocalDate.of(2026, 5, 2)))
        assertTrue(switchedToDay.months.isEmpty())
        assertEquals(setOf(LocalDate.of(2026, 5, 2)), switchedToDay.days)

        val switchedBackToMonth = switchedToDay.withMonths(setOf(YearMonth.of(2026, 6)))
        assertTrue(switchedBackToMonth.days.isEmpty())
        assertEquals(setOf(YearMonth.of(2026, 6)), switchedBackToMonth.months)

        val cityOnly = TrailSpaceFilter.All.withCities(setOf("石家庄市"))
        val switchedToDist = cityOnly.withDistricts(setOf("石家庄市|桥西区"))
        assertTrue(switchedToDist.cities.isEmpty())
        assertEquals(setOf("石家庄市|桥西区"), switchedToDist.districts)

        val switchedBackToCity = switchedToDist.withCities(setOf("成都市"))
        assertTrue(switchedBackToCity.districts.isEmpty())
        assertEquals(setOf("成都市"), switchedBackToCity.cities)

        val yearFilter = switchedBackToMonth.withYears(setOf(2026))
        assertTrue(yearFilter.months.isEmpty())
        assertTrue(yearFilter.days.isEmpty())
        assertEquals(setOf(2026), yearFilter.years)
        assertEquals("2026年", TrailGeometry.formatTimeFilterLabel(yearFilter, ""))
    }

    @Test
    fun yearBucketsAndTimeSpaceCrossFilteringWork() {
        val p25 = TrailTrack.Photo("p25", "p25.jpg", GeoPoint(38.04, 114.51), LocalDateTime.of(2025, 4, 1, 9, 0))
        val p26 = TrailTrack.Photo("p26", "p26.jpg", GeoPoint(36.62, 114.49), LocalDateTime.of(2026, 5, 1, 10, 0))
        val track = TrailTrack.of(listOf(p25, p26), "跨年行程")
        val names = mapOf(
            "${track.stops[0].wgs.lat},${track.stops[0].wgs.lon}" to "河北省石家庄市桥西区",
            "${track.stops[1].wgs.lat},${track.stops[1].wgs.lon}" to "河北省邯郸市丛台区"
        )
        val years = TrailGeometry.buildYearBuckets(track)
        assertEquals(listOf(2026, 2025), years.map { it.year })

        val only2025 = TrailGeometry.filterByTime(track, TrailTimeFilter(years = setOf(2025)))
        assertEquals(listOf("石家庄市"), TrailGeometry.buildRegionBuckets(only2025, names, TrailSpaceTab.CITY).map { it.label })

        val onlyHandan = TrailGeometry.filterBySpace(track, TrailSpaceFilter(cities = setOf("邯郸市")), names)
        assertEquals(listOf(2026), TrailGeometry.buildYearBuckets(onlyHandan).map { it.year })
    }

    @Test
    fun scenicExtractionBucketsFilteringAndMutualExclusionWork() {
        assertEquals("重庆园博园", TrailGeometry.extractScenicLabel("重庆市渝北区鸳鸯街道 · 重庆园博园·龙王庙"))
        assertEquals("重庆园博园", TrailGeometry.extractScenicLabel("重庆市渝北区 · 重庆园博园东门"))
        assertEquals("重庆园博园", TrailGeometry.extractScenicLabel("重庆市渝北区 · 重庆园博园(南门)"))
        assertEquals("重庆园博园", TrailGeometry.extractScenicLabel("重庆市渝北区 · 重庆园博园巴渝园"))
        assertEquals("解放碑", TrailGeometry.extractScenicLabel("重庆市渝中区 · 解放碑"))
        assertEquals(null, TrailGeometry.extractScenicLabel("重庆市两江新区鸳鸯街道"))
        // 非景区（车站、住宅小区、商业广场、写字楼）应被过滤
        assertEquals(null, TrailGeometry.extractScenicLabel("重庆市渝北区 · 重庆北站"))
        assertEquals(null, TrailGeometry.extractScenicLabel("重庆市渝北区 · 融创金贸时代小区"))
        assertEquals(null, TrailGeometry.extractScenicLabel("重庆市渝北区 · 万达广场"))
        assertEquals(null, TrailGeometry.extractScenicLabel("重庆市渝北区 · 财富中心大厦"))

        val p1 = TrailTrack.Photo("s1", "s1.jpg", GeoPoint(29.67, 106.56), LocalDateTime.of(2026, 6, 1, 9, 0))
        val p2 = TrailTrack.Photo("s2", "s2.jpg", GeoPoint(29.68, 106.57), LocalDateTime.of(2026, 6, 1, 10, 0))
        val p3 = TrailTrack.Photo("s3", "s3.jpg", GeoPoint(29.55, 106.57), LocalDateTime.of(2026, 6, 1, 11, 0))
        val p4 = TrailTrack.Photo("s4", "s4.jpg", GeoPoint(29.61, 106.55), LocalDateTime.of(2026, 6, 1, 12, 0))
        val track = TrailTrack.of(listOf(p1, p2, p3, p4), "景区测试")
        val names = mapOf(
            "${track.stops[0].wgs.lat},${track.stops[0].wgs.lon}" to "重庆市渝北区 · 重庆园博园·龙王庙",
            "${track.stops[1].wgs.lat},${track.stops[1].wgs.lon}" to "重庆市渝北区 · 重庆园博园东门",
            "${track.stops[2].wgs.lat},${track.stops[2].wgs.lon}" to "重庆市渝中区 · 洪崖洞",
            "${track.stops[3].wgs.lat},${track.stops[3].wgs.lon}" to "重庆市渝北区 · 重庆北站"
        )

        val buckets = TrailGeometry.buildRegionBuckets(track, names, TrailSpaceTab.SCENIC)
        assertEquals(listOf("重庆园博园", "洪崖洞"), buckets.map { it.label })
        assertEquals(listOf(2, 1), buckets.map { it.photoCount })

        val scenicOnly = TrailSpaceFilter.All.withScenics(setOf("重庆园博园"))
        assertTrue(scenicOnly.cities.isEmpty())
        assertTrue(scenicOnly.districts.isEmpty())
        val filtered = TrailGeometry.filterBySpace(track, scenicOnly, names)
        assertEquals(2, filtered.photos.size)
        assertEquals("重庆园博园", TrailGeometry.formatSpaceFilterLabel(scenicOnly))

        val switchedToCity = scenicOnly.withCities(setOf("重庆市"))
        assertTrue(switchedToCity.scenics.isEmpty())
        assertEquals(setOf("重庆市"), switchedToCity.cities)

        // 高德结构化元数据优先：无景区后缀的「锦里」凭 11xxxx 分类码命中；15xxxx/12xxxx 排除
        val jinliMeta = GeoCoder.GeoMeta(
            fullName = "成都市武侯区 · 锦里",
            aoiName = "武侯祠博物馆",
            majorScenic = "武侯祠博物馆",
            poiTitle = "锦里",
            poiTypeCode = "110200",
            poiTypeDes = "风景名胜;风景名胜;国家级景点"
        )
        assertEquals("武侯祠博物馆", TrailGeometry.extractScenicLabel(jinliMeta.fullName, jinliMeta))

        val stationMeta = GeoCoder.GeoMeta(
            fullName = "成都市成华区 · 成都东站",
            poiTitle = "成都东站",
            poiTypeCode = "150200",
            poiTypeDes = "交通设施服务;火车站;火车站"
        )
        assertEquals(null, TrailGeometry.extractScenicLabel(stationMeta.fullName, stationMeta))

        // 共同行政区前缀合并 + 顶栏胶囊不显示「没有拍摄时间」
        assertEquals(
            "重庆市两江新区鸳鸯街道",
            TrailGeometry.formatCommonAreaTitle(listOf("重庆市两江新区鸳鸯街道 · 园博园", "重庆市两江新区鸳鸯街道"))
        )
        assertEquals(
            "重庆市两江新区",
            TrailGeometry.formatCommonAreaTitle(listOf("重庆市两江新区鸳鸯街道", "重庆市两江新区人和街道"))
        )
        assertEquals(
            "重庆市",
            TrailGeometry.formatCommonAreaTitle(listOf("重庆市两江新区鸳鸯街道", "重庆市渝中区解放碑街道"))
        )
        assertEquals(
            "重庆市、成都市",
            TrailGeometry.formatCommonAreaTitle(listOf("重庆市渝中区", "成都市武侯区"))
        )
        assertEquals(
            "重庆市、成都市、北京市等4地",
            TrailGeometry.formatCommonAreaTitle(listOf("重庆市渝中区", "成都市武侯区", "北京市朝阳区", "上海市黄浦区"))
        )
        assertEquals(
            "全部足迹",
            TrailGeometry.formatCombinedFilterLabel(TrailTimeFilter.All, TrailSpaceFilter.All, "没有拍摄时间")
        )

        // 同位置多张照片气泡封面顺序遵循相册升序/降序
        val older = TrailTrack.Photo("old", "old.jpg", GeoPoint(29.67, 106.56), LocalDateTime.of(2026, 1, 1, 9, 0))
        val newer = TrailTrack.Photo("new", "new.jpg", GeoPoint(29.67, 106.56), LocalDateTime.of(2026, 6, 1, 18, 0))
        val clusterTrack = TrailTrack.of(listOf(older, newer), "排序测试")
        val descClusters = TrailGeometry.buildPhotoClusters(clusterTrack.stops, cellMeters = 50.0, newestFirst = true)
        assertEquals("new", descClusters.single().coverPhoto.key)
        val ascClusters = TrailGeometry.buildPhotoClusters(clusterTrack.stops, cellMeters = 50.0, newestFirst = false)
        assertEquals("old", ascClusters.single().coverPhoto.key)

        // 各位置气泡的叠放顺序（列表越靠后 zIndex 越高，越压在最上面）由每组封面照片的时间决定：
        // 即使组 A 含更早的照片（09:00），只要其封面照片（18:00）比组 B（12:00）更晚，降序时组 A 必须排在最后压住组 B
        val gA1 = TrailTrack.Photo("a1", "a1.jpg", GeoPoint(29.67, 106.56), LocalDateTime.of(2026, 6, 1, 9, 0))
        val gA2 = TrailTrack.Photo("a2", "a2.jpg", GeoPoint(29.67, 106.56), LocalDateTime.of(2026, 6, 1, 18, 0))
        val gB = TrailTrack.Photo("b1", "b1.jpg", GeoPoint(29.70, 106.60), LocalDateTime.of(2026, 6, 1, 12, 0))
        val zTrack = TrailTrack.of(listOf(gA1, gB, gA2), "叠放顺序")
        val descOrdered = TrailGeometry.sortClustersForDrawOrder(
            TrailGeometry.buildPhotoClusters(zTrack.stops, cellMeters = 50.0, newestFirst = true),
            newestFirst = true
        )
        assertEquals(listOf("b1", "a2"), descOrdered.map { it.coverPhoto.key })
        val ascOrdered = TrailGeometry.sortClustersForDrawOrder(
            TrailGeometry.buildPhotoClusters(zTrack.stops, cellMeters = 50.0, newestFirst = false),
            newestFirst = false
        )
        assertEquals(listOf("b1", "a1"), ascOrdered.map { it.coverPhoto.key })

        // 无论气泡内照片如何排序，formatClusterTimeRange 始终从小到大展示
        assertEquals("2026年1月1日~6月1日", TrailGeometry.formatClusterTimeRange(descClusters.single()))
        assertEquals("2026年1月1日~6月1日", TrailGeometry.formatClusterTimeRange(ascClusters.single()))

        // 抽屉缩略图按行政区层级分组：多城市→按城市；同城市多区县→按区县；同区县多街道→按街道；单街道→不分组
        val c1 = TrailTrack.Photo("c1", "c1.jpg", GeoPoint(29.67, 106.56), LocalDateTime.of(2026, 6, 1, 10, 0))
        val c2 = TrailTrack.Photo("c2", "c2.jpg", GeoPoint(29.55, 106.57), LocalDateTime.of(2026, 6, 1, 11, 0))
        val c3 = TrailTrack.Photo("c3", "c3.jpg", GeoPoint(30.65, 104.06), LocalDateTime.of(2026, 6, 1, 12, 0))
        val multiCityNames = mapOf(
            "${c1.wgs.lat},${c1.wgs.lon}" to "重庆市渝北区鸳鸯街道",
            "${c2.wgs.lat},${c2.wgs.lon}" to "重庆市渝中区解放碑街道",
            "${c3.wgs.lat},${c3.wgs.lon}" to "四川省成都市武侯区玉林街道"
        )
        val cityGroups = TrailGeometry.buildClusterPhotoGroups(listOf(c1, c2, c3), multiCityNames)
        assertEquals(listOf("重庆市", "成都市"), cityGroups.map { it.title })
        assertEquals(listOf(2, 1), cityGroups.map { it.items.size })
        assertEquals(listOf("2026年6月1日 10:00~11:00", "2026年6月1日 12:00"), cityGroups.map { it.timeRange })

        val multiDistNames = mapOf(
            "${c1.wgs.lat},${c1.wgs.lon}" to "重庆市渝北区鸳鸯街道",
            "${c2.wgs.lat},${c2.wgs.lon}" to "重庆市渝中区解放碑街道"
        )
        val distGroups = TrailGeometry.buildClusterPhotoGroups(listOf(c1, c2), multiDistNames)
        assertEquals(listOf("渝北区", "渝中区"), distGroups.map { it.title })

        val multiStreetNames = mapOf(
            "${c1.wgs.lat},${c1.wgs.lon}" to "重庆市渝北区鸳鸯街道 · 园博园",
            "${c2.wgs.lat},${c2.wgs.lon}" to "重庆市渝北区人和街道 · 人和"
        )
        val streetGroups = TrailGeometry.buildClusterPhotoGroups(listOf(c1, c2), multiStreetNames)
        assertEquals(listOf("鸳鸯街道", "人和街道"), streetGroups.map { it.title })

        val singleStreetNames = mapOf(
            "${c1.wgs.lat},${c1.wgs.lon}" to "重庆市渝北区鸳鸯街道 · 东门",
            "${c2.wgs.lat},${c2.wgs.lon}" to "重庆市渝北区鸳鸯街道 · 南门"
        )
        assertTrue(TrailGeometry.buildClusterPhotoGroups(listOf(c1, c2), singleStreetNames).isEmpty())

        // 高德结构化 GeoMeta(city/district/township) 优先于字符串正则，且超长区县名也能准确分组
        val metas = mapOf(
            "${c1.wgs.lat},${c1.wgs.lon}" to GeoCoder.GeoMeta(
                fullName = "重庆市双桥经开区通桥街道 · 公园",
                city = "重庆市",
                district = "双桥经开区",
                township = "通桥街道"
            ),
            "${c2.wgs.lat},${c2.wgs.lon}" to GeoCoder.GeoMeta(
                fullName = "重庆市秀山土家族苗族自治县中和街道 · 广场",
                city = "重庆市",
                district = "秀山土家族苗族自治县",
                township = "中和街道"
            )
        )
        val metaDistGroups = TrailGeometry.buildClusterPhotoGroups(listOf(c1, c2), emptyMap(), metas)
        assertEquals(listOf("双桥经开区", "秀山土家族苗族自治县"), metaDistGroups.map { it.title })
    }
}
