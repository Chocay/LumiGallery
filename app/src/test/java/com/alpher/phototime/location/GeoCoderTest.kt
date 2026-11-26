package com.alpher.phototime.location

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
}
