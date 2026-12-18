package com.chocay.lumigallery.time

import com.chocay.lumigallery.media.ExifOps
import com.chocay.lumigallery.model.TimeSource
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 推断逻辑的回归测试。用例与 PC 端 fix_photo_time.py 的验证样本保持一致。
 */
class TimeInferTest {

    private fun guess(name: String) = TimeInfer.infer(name)

    @Test
    fun screenshot_dash_format() {
        val g = guess("Screenshot_2019-04-04-16-07-36-53")!!
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), g.time)
        assertEquals(TimeSource.FILENAME, g.source)
    }

    @Test
    fun img_underscore_8and6() {
        val g = guess("IMG_20180526_115312")!!
        assertEquals(LocalDateTime.of(2018, 5, 26, 11, 53, 12), g.time)
        assertEquals(TimeSource.FILENAME, g.source)
    }

    @Test
    fun img_compact_14_digits() {
        val g = guess("IMG20180807145631")!!
        assertEquals(LocalDateTime.of(2018, 8, 7, 14, 56, 31), g.time)
        assertEquals(TimeSource.FILENAME, g.source)
    }

    @Test
    fun wechat_epoch_millis() {
        val name = "mmexport1533697685086"
        val g = guess(name)!!
        assertEquals(TimeSource.EPOCH, g.source)
        val expected = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(1533697685086L), ZoneId.systemDefault()
        )
        assertEquals(expected, g.time)
    }

    @Test
    fun wx_camera_epoch_millis() {
        val g = guess("wx_camera_1533047753756")!!
        assertEquals(TimeSource.EPOCH, g.source)
        assertEquals(
            LocalDateTime.ofInstant(Instant.ofEpochMilli(1533047753756L), ZoneId.systemDefault()),
            g.time
        )
    }

    /** 14 位纯数字必须按日期解析，不能被 13 位时间戳规则抢走 */
    @Test
    fun fourteen_digits_win_over_epoch() {
        val g = guess("20180526115312")!!
        assertEquals(LocalDateTime.of(2018, 5, 26, 11, 53, 12), g.time)
        assertEquals(TimeSource.FILENAME, g.source)
    }

    @Test
    fun date_only_falls_back_to_noon() {
        val g = guess("2019-04-04")!!
        assertEquals(LocalDateTime.of(2019, 4, 4, 12, 0, 0), g.time)
    }

    @Test
    fun no_clue_returns_null() {
        assertNull(guess("完全没线索的照片"))
        assertNull(guess("abc123"))
        assertNull(guess(""))
    }

    @Test
    fun invalid_month_day_rejected() {
        // 月 13、日 45 不合法，且没有其他可解析片段
        assertNull(guess("IMG_20181345_999999"))
    }

    @Test
    fun out_of_range_year_rejected() {
        assertNull(guess("30010101_120000"))
        assertNull(guess("19800101_120000"))
    }

    @Test
    fun epoch_must_be_plausible() {
        // 13 位但换算后落在 2036 年（超出 1990..2035），且不以 1 开头，不应被当成时间戳
        assertNull(guess("x2100000000000"))
    }

    @Test
    fun parse_flexible_formats() {
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), TimeInfer.parseFlexible("2019-04-04 16:07:36"))
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 0), TimeInfer.parseFlexible("2019-04-04 16:07"))
        assertEquals(LocalDateTime.of(2019, 4, 4, 0, 0, 0), TimeInfer.parseFlexible("2019-04-04"))
        assertEquals(LocalDateTime.of(2019, 4, 4, 0, 0, 0), TimeInfer.parseFlexible("2019/04/04"))
        assertEquals(LocalDateTime.of(2020, 1, 2, 3, 4, 5), TimeInfer.parseFlexible("2020:01:02 03:04:05"))
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), TimeInfer.parseFlexible("20190404160736"))
        assertNull(TimeInfer.parseFlexible("乱写的"))
        assertNull(TimeInfer.parseFlexible(""))
    }

    @Test
    fun exif_offset_string_is_signed() {
        val off = ExifOps.offsetString(LocalDateTime.of(2019, 4, 4, 16, 7, 36))
        // 设备时区不确定，只校验格式 +08:00 / -05:00 之类
        assert(Regex("^[+-]\\d{2}:\\d{2}$").matches(off)) { "bad offset: $off" }
    }
}
