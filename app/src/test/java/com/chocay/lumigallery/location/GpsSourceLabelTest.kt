package com.chocay.lumigallery.location

import com.chocay.lumigallery.model.ShootingParams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `GPSProcessingMethod` 的解析。
 *
 * 这组用例是为了钉住一个「补过位置却筛不出来」的假象：标准规定这个字段前面有
 * 8 字节字符集声明（`ASCII\0\0\0`），不同实现写/读时加不加前缀并不统一。
 * 原来用 `startsWith("INFERRED")`，一旦带前缀就判成原图坐标，
 * 「推断位置」筛选永远是 0，详情页也不显示「位置来源」。
 */
class GpsSourceLabelTest {

    private fun labelOf(raw: String?) = ShootingParams(gpsSource = raw).gpsSourceLabel

    @Test
    fun 原图坐标不显示来源标签() {
        assertNull(labelOf("GPS"))
        assertNull(labelOf("NETWORK"))
        assertNull(labelOf("CELLID"))
    }

    @Test
    fun 空值不显示() {
        assertNull(labelOf(null))
        assertNull(labelOf(""))
        assertNull(labelOf("   "))
    }

    @Test
    fun 三种推断来源各自有文案() {
        assertEquals("停留簇共享", labelOf("INFERRED_STAY"))
        assertEquals("移动段插值", labelOf("INFERRED_INTERP"))
        assertEquals("单侧外推", labelOf("INFERRED_EDGE"))
    }

    @Test
    fun 前面带三个NUL仍然能认出来() {
        // 这就是「补过但显示 0」的现场：肉眼看着一样，实际前面有 \0\0\0
        assertEquals("停留簇共享", labelOf("\u0000\u0000\u0000INFERRED_STAY"))
    }

    @Test
    fun 前面带ASCII字符集声明仍然能认出来() {
        assertEquals("移动段插值", labelOf("ASCII\u0000\u0000\u0000INFERRED_INTERP"))
        assertEquals("单侧外推", labelOf("ASCII\u0000\u0000\u0000INFERRED_EDGE"))
    }

    @Test
    fun 大小写不敏感() {
        assertEquals("停留簇共享", labelOf("inferred_stay"))
    }

    @Test
    fun 未知的推断标记退化成通用文案() {
        assertEquals("推算", labelOf("INFERRED_SOMETHING"))
    }

    @Test
    fun 低置信的两种来源不能和普通插值混为一谈() {
        assertEquals("移动段插值（低置信）", labelOf("INFERRED_INTERP_LOW"))
        assertEquals("单侧外推（低置信）", labelOf("INFERRED_EDGE_LOW"))
        // 前缀相同的普通档不能被 LOW 抢走
        assertEquals("移动段插值", labelOf("INFERRED_INTERP"))
        assertEquals("单侧外推", labelOf("INFERRED_EDGE"))
    }

    @Test
    fun 标记里带误差后缀时仍能认出推断并读出误差() {
        val p = ShootingParams(gpsSource = "ASCII\u0000\u0000\u0000INFERRED_INTERP;ACC=600")
        assertEquals("移动段插值", p.gpsSourceLabel)
        assertEquals(600.0, p.gpsAccuracyMeters!!, 0.001)

        val low = ShootingParams(gpsSource = "INFERRED_INTERP_LOW;ACC=9000")
        assertEquals("移动段插值（低置信）", low.gpsSourceLabel)
        assertEquals(9000.0, low.gpsAccuracyMeters!!, 0.001)
    }

    @Test
    fun 没有误差后缀或原图坐标时读不到误差() {
        assertNull(ShootingParams(gpsSource = "INFERRED_STAY").gpsAccuracyMeters)
        assertNull(ShootingParams(gpsSource = "GPS").gpsAccuracyMeters)
        assertNull(ShootingParams(gpsSource = "MANUAL_PICK").gpsAccuracyMeters)
        assertNull(ShootingParams(gpsSource = null).gpsAccuracyMeters)
    }

    @Test
    fun 手动设置的两种来源各有文案() {
        assertEquals("手动选点", labelOf("MANUAL_PICK"))
        assertEquals("输入坐标", labelOf("MANUAL_INPUT"))
        assertEquals("手动设置", labelOf("MANUAL_OTHER"))
    }

    @Test
    fun 手动标记带前缀也能认出来() {
        assertEquals("手动选点", labelOf("ASCII\u0000\u0000\u0000MANUAL_PICK"))
    }

    @Test
    fun 归一化函数不把普通标记误判成推断() {
        assertEquals("GPS", ShootingParams.markerOf("  GPS  "))
        assertNull(ShootingParams.markerOf(null))
        assertNull(ShootingParams.markerOf("\u0000\u0000\u0000"))
    }

    // ------------------------------------------------ 推断 vs 手动（清位置时按这两类勾选）

    private fun inferredOf(raw: String?) = ShootingParams(gpsSource = raw).gpsIsInferred
    private fun manualOf(raw: String?) = ShootingParams(gpsSource = raw).gpsIsManual

    @Test
    fun 推断标记归到推断类() {
        assertEquals(true, inferredOf("INFERRED_STAY"))
        assertEquals(true, inferredOf("INFERRED_INTERP"))
        assertEquals(true, inferredOf("INFERRED_INTERP_LOW"))
        assertEquals(true, inferredOf("INFERRED_EDGE_LOW"))
        // 带字符集前缀的也要认
        assertEquals(true, inferredOf("ASCII\u0000\u0000\u0000INFERRED_EDGE"))
        assertEquals(false, manualOf("INFERRED_STAY"))
    }

    @Test
    fun 手动标记归到手动类() {
        assertEquals(true, manualOf("MANUAL_PICK"))
        assertEquals(true, manualOf("MANUAL_INPUT"))
        assertEquals(false, inferredOf("MANUAL_PICK"))
    }

    @Test
    fun 原图与空值两类都不是() {
        listOf("GPS", "NETWORK", "CELLID", null, "").forEach {
            assertEquals(false, inferredOf(it))
            assertEquals(false, manualOf(it))
        }
    }

    // ------------------------------------------------ 详情页位置卡片「来源」展示

    private fun displayLabelOf(raw: String?) = ShootingParams(gpsSource = raw).gpsDisplaySourceLabel

    @Test
    fun 相机原生来源非空时大写原样展示() {
        assertEquals("GPS", displayLabelOf("GPS"))
        assertEquals("GPS", displayLabelOf("gps"))
        assertEquals("NETWORK", displayLabelOf("NETWORK"))
        assertEquals("NETWORK", displayLabelOf("Network"))
        assertEquals("CELLID", displayLabelOf("CELLID"))
        assertEquals("GPS", displayLabelOf("ASCII\u0000\u0000\u0000GPS"))
        assertEquals("NETWORK", displayLabelOf("\u0000\u0000\u0000NETWORK"))
        assertEquals("CELLID", displayLabelOf("  CellId  "))
        assertEquals("FUSED", displayLabelOf("Fused"))
    }

    @Test
    fun 详情页来源为空时不显示且推算手动仍用中文() {
        assertNull(displayLabelOf(null))
        assertNull(displayLabelOf(""))
        assertNull(displayLabelOf("   "))
        assertNull(displayLabelOf("\u0000\u0000\u0000"))
        assertNull(displayLabelOf("ASCII\u0000\u0000\u0000"))
        assertEquals("停留簇共享", displayLabelOf("INFERRED_STAY"))
        assertEquals("手动选点", displayLabelOf("MANUAL_PICK"))
    }
}
