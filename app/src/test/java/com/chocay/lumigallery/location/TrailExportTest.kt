package com.chocay.lumigallery.location

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrailExportTest {

    private val shanghaiZone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val generatedAt: Instant = Instant.parse("2026-11-21T00:00:00Z")

    private fun p(
        name: String,
        lat: Double = 39.9042,
        lon: Double = 116.4074,
        time: String? = "2024-03-05T09:07:08",
        offset: String? = "+08:00"
    ) = TrackPoint(
        name = name,
        lat = lat,
        lon = lon,
        time = time?.let { LocalDateTime.parse(it) },
        altitudeMeters = 43.5,
        offset = offset
    )

    private fun xml(vararg points: TrackPoint): TrailExport.Result =
        TrailExport.gpx("测试足迹", points.toList(), shanghaiZone, generatedAt)

    @Test
    fun header_declares_gpx_1_1_and_the_namespace() {
        val r = xml(p("a.jpg"))
        assertTrue(r.xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\""))
        assertTrue(r.xml.contains("xmlns=\"http://www.topografix.com/GPX/1/1\""))
        assertTrue(r.xml.trimEnd().endsWith("</gpx>"))
    }

    @Test
    fun coordinates_are_written_as_wgs84_six_decimals() {
        // GPX 标准就是 WGS-84，和 EXIF 原值一致，**不能**在这里加偏
        val r = xml(p("a.jpg", lat = 39.9042, lon = 116.4074))
        assertTrue(r.xml.contains("<wpt lat=\"39.904200\" lon=\"116.407400\">"))
        assertTrue(r.xml.contains("<trkpt lat=\"39.904200\" lon=\"116.407400\">"))
    }

    @Test
    fun local_time_is_converted_to_utc_with_the_exif_offset() {
        // 早上 9 点拍的（+08:00），GPX 里必须是 01:07:08Z，否则导入后整条轨迹差 8 小时
        val r = xml(p("a.jpg", time = "2024-03-05T09:07:08", offset = "+08:00"))
        assertTrue(r.xml.contains("<time>2024-03-05T01:07:08Z</time>"))
        assertEquals(0, r.zoneGuess)
    }

    @Test
    fun missing_offset_falls_back_to_the_phone_zone_and_is_counted() {
        val r = xml(p("a.jpg", time = "2024-03-05T09:07:08", offset = null))
        assertTrue(r.xml.contains("<time>2024-03-05T01:07:08Z</time>"))
        assertEquals(1, r.zoneGuess)
    }

    @Test
    fun broken_offset_is_treated_as_missing_instead_of_crashing() {
        val r = xml(p("a.jpg", offset = "北京时间"))
        assertEquals(1, r.zoneGuess)
        assertTrue(r.xml.contains("<time>2024-03-05T01:07:08Z</time>"))
    }

    @Test
    fun points_are_sorted_by_shooting_time() {
        val r = xml(
            p("late.jpg", time = "2024-03-05T18:00:00"),
            p("early.jpg", time = "2024-03-05T06:00:00"),
            p("mid.jpg", time = "2024-03-05T12:00:00")
        )
        val order = listOf("early.jpg", "mid.jpg", "late.jpg")
            .map { r.xml.indexOf("<name>$it</name>") }
        assertEquals(order.sorted(), order)
    }

    @Test
    fun points_without_time_go_last_and_have_no_time_tag() {
        val r = xml(
            p("noTime.jpg", time = null),
            p("timed.jpg", time = "2024-03-05T06:00:00")
        )
        assertTrue(r.xml.indexOf("timed.jpg") < r.xml.indexOf("noTime.jpg"))
        // metadata 一处 + 有时间的那个点的 wpt/trkpt 两处 = 3；没时间的点不该有 <time>
        assertEquals(3, Regex("<time>").findAll(r.xml).count())
    }

    @Test
    fun zero_zero_coordinates_are_dropped_and_reported() {
        val r = TrailExport.gpx(
            "t",
            listOf(p("bad.jpg", lat = 0.0, lon = 0.0), p("good.jpg")),
            shanghaiZone,
            generatedAt
        )
        assertEquals(1, r.used)
        assertEquals(1, r.dropped)
        assertFalse(r.xml.contains("bad.jpg"))
        assertTrue(r.xml.contains("good.jpg"))
    }

    @Test
    fun empty_list_still_produces_a_parsable_file() {
        val r = TrailExport.gpx("t", emptyList(), shanghaiZone, generatedAt)
        assertEquals(0, r.used)
        assertTrue(r.xml.contains("<trk>"))
        assertTrue(r.xml.trimEnd().endsWith("</gpx>"))
    }

    @Test
    fun ampersand_and_angle_brackets_in_filenames_are_escaped() {
        // 文件名带 & 很常见；不转义会让整个 GPX 解析失败，一个点都看不到
        val r = xml(p("A&B<C>.jpg"))
        assertTrue(r.xml.contains("<name>A&amp;B&lt;C&gt;.jpg</name>"))
        assertFalse(r.xml.contains("A&B<C>"))
    }

    @Test
    fun escape_does_not_double_escape() {
        assertEquals("&amp;", TrailExport.esc("&"))
        assertEquals("&amp;amp;", TrailExport.esc("&amp;"))
        assertEquals("a&quot;b&apos;c", TrailExport.esc("a\"b'c"))
    }

    @Test
    fun altitude_is_kept_when_present() {
        assertTrue(xml(p("a.jpg")).xml.contains("<ele>43.5</ele>"))
    }

    @Test
    fun file_name_is_made_safe_for_any_file_system() {
        assertEquals("照片足迹_2024-03-05.gpx", TrailExport.fileName("照片足迹/2024-03-05"))
        assertTrue(TrailExport.fileName("a:b*c?d\"e<f>g|h").none { it in ":*?\"<>|" })
        assertEquals("照片足迹.gpx", TrailExport.fileName("   "))
        assertEquals("照片足迹.gpx", TrailExport.fileName("..."))
    }

    @Test
    fun long_titles_are_truncated_without_losing_the_extension() {
        val name = TrailExport.fileName("x".repeat(200))
        assertEquals(64, name.length) // 60 + ".gpx"
        assertTrue(name.endsWith(".gpx"))
    }
}
