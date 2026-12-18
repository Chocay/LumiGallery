package com.alpher.lumigallery.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 坐标系换算的基准值是用一份独立的 Python 参考实现算出来的（同一套国测局公式），
 * 这里把结果钉住，防止以后改代码时「看起来差不多」地把偏移弄丢了。
 */
class GeoTest {

    private val beijing = GeoPoint(39.9042, 116.4074)
    private val shanghai = GeoPoint(31.2304, 121.4737)
    private val guangzhou = GeoPoint(23.1291, 113.2644)
    private val chengdu = GeoPoint(30.5728, 104.0668)
    private val tokyo = GeoPoint(35.6895, 139.6917)

    // ---------------------------------------------------------------- 加偏

    @Test
    fun beijing_wgs84_to_gcj02_matches_reference() {
        val g = Geo.wgs84ToGcj02(beijing)
        assertEquals(39.905603, g.lat, 1e-5)
        assertEquals(116.413642, g.lon, 1e-5)
    }

    @Test
    fun the_offset_is_hundreds_of_meters_not_a_constant() {
        // 只要漏了加偏，地图上的点就会偏到隔壁街区 —— 这条断言就是那个 bug 的守门员
        val cases = listOf(beijing, shanghai, guangzhou, chengdu)
        val offsets = cases.map { Geo.distanceMeters(it, Geo.wgs84ToGcj02(it)) }
        offsets.forEach { d ->
            assertTrue("偏移 $d 米，超出 300~700 的合理区间", d in 300.0..700.0)
        }
        // 加偏是随经纬度变化的，不是整体平移：四个城市的偏移量不该一样
        assertTrue(offsets.distinct().size == offsets.size)
    }

    @Test
    fun overseas_points_are_left_alone() {
        // 日本拍的照片本来就是对的，套上国内的加偏反而从准变错
        assertEquals(tokyo, Geo.wgs84ToGcj02(tokyo))
        assertEquals(tokyo, Geo.gcj02ToWgs84(tokyo))
        assertFalse(Geo.isInChina(tokyo))
    }

    @Test
    fun gcj02_to_wgs84_converges_back_within_a_meter() {
        // 反方向没有解析逆，靠迭代。三次之后应该收敛到亚米级
        listOf(beijing, shanghai, guangzhou, chengdu).forEach { wgs ->
            val back = Geo.gcj02ToWgs84(Geo.wgs84ToGcj02(wgs))
            val err = Geo.distanceMeters(wgs, back)
            assertTrue("往返误差 $err 米（$wgs）", err < 1.0)
        }
    }

    @Test
    fun one_round_already_lands_within_a_meter_and_more_rounds_are_cheap_insurance() {
        // 实测：一轮 0.4 米，三轮微米级。说明迭代收敛很快，默认 3 轮只是余量
        val gcj = Geo.wgs84ToGcj02(beijing)
        val one = Geo.distanceMeters(beijing, Geo.gcj02ToWgs84(gcj, rounds = 1))
        val three = Geo.distanceMeters(beijing, Geo.gcj02ToWgs84(gcj, rounds = 3))
        assertTrue("一轮误差 $one 米", one < 1.0)
        assertTrue("三轮误差 $three 米，应该比一轮更小", three < one)
        assertTrue("三轮误差 $three 米", three < 0.1)
    }

    // ---------------------------------------------------------------- 百度

    @Test
    fun bd09_round_trip_is_reversible() {
        listOf(beijing, shanghai, guangzhou).forEach { gcj ->
            val bd = Geo.gcj02ToBd09(gcj)
            val back = Geo.bd09ToGcj02(bd)
            val err = Geo.distanceMeters(gcj, back)
            assertTrue("BD-09 往返误差 $err 米", err < 1.0)
        }
    }

    @Test
    fun baidu_differs_from_gaode_by_hundreds_of_meters() {
        val gcj = Geo.wgs84ToGcj02(beijing)
        val bd = Geo.gcj02ToBd09(gcj)
        val d = Geo.distanceMeters(gcj, bd)
        assertTrue("GCJ 与 BD 相差 $d 米", d in 100.0..1500.0)
    }

    // ---------------------------------------------------------------- 有效性

    @Test
    fun zero_zero_is_treated_as_missing_not_as_the_gulf_of_guinea() {
        // 不少 ROM 在没拿到定位时把字段写成全 0，不挡就会在大西洋上叠一堆点
        assertFalse(GeoPoint(0.0, 0.0).isValid)
        assertFalse(GeoPoint(1e-9, -1e-9).isValid)
        assertTrue(GeoPoint(0.001, 0.001).isValid)
    }

    @Test
    fun out_of_range_and_nan_are_invalid() {
        assertFalse(GeoPoint(91.0, 0.0).isValid)
        assertFalse(GeoPoint(0.0, 181.0).isValid)
        assertFalse(GeoPoint(Double.NaN, 116.4).isValid)
        assertFalse(GeoPoint(39.9, Double.POSITIVE_INFINITY).isValid)
        assertTrue(GeoPoint(-33.8688, 151.2093).isValid)
    }

    @Test
    fun in_china_box_covers_mainland_but_not_japan() {
        assertTrue(Geo.isInChina(beijing))
        assertTrue(Geo.isInChina(GeoPoint(22.3193, 114.1694)))   // 香港
        assertFalse(Geo.isInChina(tokyo))
        assertFalse(Geo.isInChina(GeoPoint(-33.8688, 151.2093))) // 悉尼
        assertFalse(Geo.isInChina(GeoPoint(55.7558, 37.6173)))   // 莫斯科
    }

    // ---------------------------------------------------------------- 距离

    @Test
    fun distance_between_beijing_and_shanghai_is_about_1067_km() {
        val d = Geo.distanceMeters(beijing, shanghai)
        assertTrue("算出来 $d 米", d in 1_050_000.0..1_085_000.0)
    }

    @Test
    fun distance_to_self_is_zero() {
        assertEquals(0.0, Geo.distanceMeters(beijing, beijing), 1e-9)
    }

    // ---------------------------------------------------------------- 显示

    @Test
    fun format_keeps_six_decimals_regardless_of_system_locale() {
        // 有些区域用逗号做小数点，坐标就变成 "39,904200" 没法复制到地图
        assertEquals("39.904200, 116.407400", Geo.format(beijing))
        assertEquals("39.90, 116.41", Geo.format(beijing, digits = 2))
    }

    @Test
    fun dms_splits_degrees_minutes_seconds_with_hemisphere() {
        assertEquals("39°54'15.1\"N 116°24'26.6\"E", Geo.dms(beijing))
        // 南半球西经要换成 S/W，不能只加负号
        assertEquals("33°52'07.7\"S 151°12'33.5\"E", Geo.dms(GeoPoint(-33.8688, 151.2093)))
    }

    // ---------------------------------------------------------------- 解析

    @Test
    fun parse_accepts_the_ways_people_actually_type() {
        assertEquals(GeoPoint(39.9042, 116.4074), Geo.parse("39.9042,116.4074"))
        assertEquals(GeoPoint(39.9042, 116.4074), Geo.parse(" 39.9042 , 116.4074 "))
        assertEquals(GeoPoint(39.9042, 116.4074), Geo.parse("39.9042，116.4074"))
        assertEquals(GeoPoint(39.9042, 116.4074), Geo.parse("39.9042 116.4074"))
    }

    @Test
    fun parse_rejects_what_cannot_be_a_coordinate() {
        assertNull(Geo.parse("39.9042"))
        assertNull(Geo.parse("39.9042,116.4074,50"))
        assertNull(Geo.parse("abc,def"))
        assertNull(Geo.parse(""))
        // 把经纬度写反（经度 116 放到纬度位）也要挡住 —— 116 超出纬度范围
        assertNull(Geo.parse("116.4074,39.9042"))
        assertNull(Geo.parse("91,116"))
        assertNull(Geo.parse("0,0"))
    }
}
