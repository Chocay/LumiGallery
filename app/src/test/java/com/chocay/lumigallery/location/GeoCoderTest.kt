package com.chocay.lumigallery.location

import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.PoiItem
import com.amap.api.services.geocoder.AoiItem
import com.amap.api.services.geocoder.RegeocodeAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 地名拼装的纯逻辑测试。不碰高德 SDK（那是 Android 运行时的东西），
 * 只喂 RegeocodeAddress 的字段，验证「短地名」怎么从一堆行政字段里挑出来。
 */
class GeoCoderTest {

    private fun addr(
        province: String? = null,
        city: String? = null,
        district: String? = null,
        township: String? = null,
        neighborhood: String? = null,
        building: String? = null,
        format: String? = null
    ) = RegeocodeAddress().apply {
        this.province = province
        this.city = city
        this.district = district
        this.township = township
        this.neighborhood = neighborhood
        this.building = building
        this.formatAddress = format
    }

    @Test
    fun nullAddress_returnsNull() {
        assertNull(GeoCoder.formatName(null))
    }

    @Test
    fun cityDistrictTownship_joinedWithoutCityDuplicated() {
        val a = addr(city = "北京市", district = "朝阳区", township = "三里屯街道")
        assertEquals("北京市朝阳区三里屯街道", GeoCoder.formatName(a))
    }

    @Test
    fun municipality_cityEqualsProvince_deduped() {
        // 直辖市的 city 与 province 同名，不能拼出「北京市北京市」
        val a = addr(province = "北京市", city = "北京市", district = "东城区")
        assertEquals("北京市东城区", GeoCoder.formatName(a))
    }

    @Test
    fun fallbackToProvince_whenCityBlank() {
        val a = addr(province = "浙江省", district = "西湖区")
        assertEquals("浙江省西湖区", GeoCoder.formatName(a))
    }

    @Test
    fun allBlankBarringFormat_fallsBackToFormatAddress() {
        val a = addr(format = "某省某路 1 号")
        assertEquals("某省某路 1 号", GeoCoder.formatName(a))
    }

    @Test
    fun nothingAtAll_returnsNull() {
        assertNull(GeoCoder.formatName(addr()))
    }

    @Test
    fun neighborhood_appendedToArea() {
        val a = addr(city = "上海市", district = "徐汇区", neighborhood = "田林新村")
        assertEquals("上海市徐汇区 · 田林新村", GeoCoder.formatName(a))
    }

    @Test
    fun aoi_scenicParkRecognizedAndSkipsUtilityPoi() {
        // 人在公园内：10m 处有公共厕所 POI，同时所在面状 AOI 为「重庆园博园」
        val toilet = PoiItem("p1", LatLonPoint(29.6, 106.5), "园博园公共厕所", "").apply {
            distance = 10
            typeCode = "200300"
            typeDes = "公共设施;公共厕所"
        }
        val parkAoi = AoiItem().apply {
            setName("重庆园博园")
        }
        val a = addr(
            province = "重庆市",
            city = "重庆市",
            district = "两江新区",
            township = "鸳鸯街道"
        ).apply {
            pois = listOf(toilet)
            aois = listOf(parkAoi)
        }
        // 详情页完整地名：保留城市+区县+街道 · 公园名
        val full = GeoCoder.formatName(a)
        assertEquals("重庆市两江新区鸳鸯街道 · 重庆园博园", full)
        // 拍摄位置精简地名：有具体地名时剥离冗余街道
        assertEquals("重庆市两江新区 · 重庆园博园", GeoCoder.formatCompactForMap(full))
    }

    @Test
    fun scenicPoi_within150m_preferredOverUtilityAndTownshipKeptWhenNoDetail() {
        val parking = PoiItem("p1", LatLonPoint(30.2, 120.1), "西湖地下停车场", "").apply {
            distance = 20
            typeCode = "150900"
            typeDes = "交通设施服务;停车场"
        }
        val scenic = PoiItem("p2", LatLonPoint(30.2, 120.1), "西湖断桥残雪", "").apply {
            distance = 85
            typeCode = "110200"
            typeDes = "风景名胜;风景名胜"
        }
        val a = addr(
            province = "浙江省",
            city = "杭州市",
            district = "西湖区",
            township = "西湖街道"
        ).apply {
            pois = listOf(parking, scenic)
        }
        assertEquals("杭州市西湖区西湖街道 · 西湖断桥残雪", GeoCoder.formatName(a))
        assertEquals("杭州市西湖区 · 西湖断桥残雪", GeoCoder.formatCompactForMap(GeoCoder.formatName(a)))
        // 无具体地名时，拍摄位置仍保留街道不丢精度
        assertEquals("杭州市西湖区西湖街道", GeoCoder.formatCompactForMap("杭州市西湖区西湖街道"))
    }

    @Test
    fun scenicAreaAndSubSpot_mergedSoUserKnowsBothScenicParkAndSubAttraction() {
        // 景区内小景点：AOI 为「重庆园博园」，附近小景点 POI 为「龙王庙」
        val subSpot = PoiItem("p1", LatLonPoint(29.6, 106.5), "龙王庙", "").apply {
            distance = 35
            typeCode = "110200"
            typeDes = "风景名胜;风景名胜"
        }
        val parkAoi = AoiItem().apply {
            setName("重庆园博园")
        }
        val a = addr(
            province = "重庆市",
            city = "重庆市",
            district = "两江新区",
            township = "鸳鸯街道"
        ).apply {
            pois = listOf(subSpot)
            aois = listOf(parkAoi)
        }
        val full = GeoCoder.formatName(a)
        assertEquals("重庆市两江新区鸳鸯街道 · 重庆园博园·龙王庙", full)
        assertEquals("重庆市两江新区 · 重庆园博园·龙王庙", GeoCoder.formatCompactForMap(full))

        // 无 AOI 但附近同时存在「大景区 POI」和「小景点 POI」时，同样合并保留所属大景区名
        val subSpot2 = PoiItem("p2", LatLonPoint(39.9, 116.4), "太和殿", "").apply {
            distance = 40
            typeCode = "110200"
            typeDes = "风景名胜;风景名胜"
        }
        val majorPoi = PoiItem("p3", LatLonPoint(39.9, 116.4), "故宫博物院", "").apply {
            distance = 220
            typeCode = "110200"
            typeDes = "风景名胜;博物馆"
        }
        val b = addr(
            province = "北京市",
            city = "北京市",
            district = "东城区",
            township = "东华门街道"
        ).apply {
            pois = listOf(subSpot2, majorPoi)
        }
        assertEquals("北京市东城区东华门街道 · 故宫博物院·太和殿", GeoCoder.formatName(b))
        assertEquals("北京市东城区 · 故宫博物院·太和殿", GeoCoder.formatCompactForMap(GeoCoder.formatName(b)))
    }

    @Test
    fun landmarkOnlyAndSplitAreaDetail_workWithAndWithoutSpecificLandmark() {
        val full = "重庆市两江新区鸳鸯街道 · 重庆园博园·龙王庙"
        assertEquals("重庆园博园·龙王庙", GeoCoder.formatLandmarkOnly(full))
        assertEquals("重庆市两江新区鸳鸯街道" to "重庆园博园·龙王庙", GeoCoder.splitAreaAndDetail(full))

        val areaOnly = "重庆市两江新区鸳鸯街道"
        assertEquals("重庆市两江新区鸳鸯街道", GeoCoder.formatLandmarkOnly(areaOnly))
        assertEquals("重庆市两江新区鸳鸯街道" to null, GeoCoder.splitAreaAndDetail(areaOnly))

        assertNull(GeoCoder.formatLandmarkOnly(null))
        assertNull(GeoCoder.splitAreaAndDetail("  "))

        // 照片详情页顶栏副标题：仅保留市和区
        assertEquals("重庆市两江新区", GeoCoder.formatCityDistrict(full))
        assertEquals("重庆市两江新区", GeoCoder.formatCityDistrict(areaOnly))
        assertEquals("杭州市西湖区", GeoCoder.formatCityDistrict("浙江省杭州市西湖区西湖街道 · 断桥"))
        assertNull(GeoCoder.formatCityDistrict(null))

        // 照片缩略图分组标题：仅保留市区街道（剥离省前缀与具体 POI 地名）
        assertEquals("重庆市两江新区鸳鸯街道", GeoCoder.formatAreaOnly(full))
        assertEquals("重庆市两江新区鸳鸯街道", GeoCoder.formatAreaOnly(areaOnly))
        assertEquals("杭州市西湖区西湖街道", GeoCoder.formatAreaOnly("浙江省杭州市西湖区西湖街道 · 断桥"))
        assertNull(GeoCoder.formatAreaOnly(null))
    }
}
