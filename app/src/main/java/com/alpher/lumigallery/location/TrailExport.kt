package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.GeoPoint
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 一个待导出的点：坐标 + 拍摄时间 + 名字 */
data class TrackPoint(
    val name: String,
    val lat: Double,
    val lon: Double,
    /** 拍摄时间（本地钟面时间）。GPX 要 UTC，换算见 [TrailExport.gpx] */
    val time: LocalDateTime?,
    val altitudeMeters: Double? = null,
    /** EXIF 的 OffsetTimeOriginal，如 `+08:00`。有它才算得准 UTC，没有就只能用手机当前时区 */
    val offset: String? = null
) {
    val geo: GeoPoint get() = GeoPoint(lat, lon)
}

/**
 * 把「一堆带 GPS 的照片」写成 GPX 1.1，给两步路 / Google Earth / OsmAnd 之类导入看足迹。
 *
 * 两个约定：
 *
 * - **GPX 里的坐标是 WGS-84**，正好等于 EXIF 里的原值，所以**不做任何换算**。
 *   这是唯一一个不该加偏的出口 —— 转了反而错（GCJ-02 是国内地图的私有偏移，
 *   不是地理事实）。两步路按 WGS-84 落点，看到的就是真实位置。
 * - **时间必须是 UTC**（`2024-03-05T01:07:08Z`）。照片里是本地钟面时间，
 *   所以要靠 EXIF 时区换回去；缺时区时用手机当前时区兜底，并且结果里会注明。
 */
object TrailExport {

    /**
     * @param used    真正写进文件的点数
     * @param dropped 因坐标无效（0,0 / 越界）被丢掉的点数
     * @param zoneGuess 有几个点缺 EXIF 时区、用了手机时区兜底
     */
    data class Result(
        val xml: String,
        val used: Int,
        val dropped: Int,
        val zoneGuess: Int
    )

    private val UTC_FMT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).withZone(ZoneOffset.UTC)

    fun gpx(
        title: String,
        points: List<TrackPoint>,
        zone: ZoneId,
        generatedAt: Instant
    ): Result {
        var dropped = 0
        var zoneGuess = 0

        val usable = ArrayList<TrackPoint>(points.size)
        for (p in points) {
            if (!p.geo.isValid) {
                dropped++
                continue
            }
            usable.add(p)
        }

        // 按拍摄时间排：轨迹的连线顺序取决于它。没有时间的排在最后（不参与连线形状）
        usable.sortWith(compareBy<TrackPoint> { it.time == null }.thenBy { it.time })

        val safeTitle = title.ifBlank { "照片足迹" }
        val sb = StringBuilder(usable.size * 180 + 512)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"PhotoTimeFixer\"\n")
        sb.append("     xmlns=\"http://www.topografix.com/GPX/1/1\"\n")
        sb.append("     xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n")
        sb.append("     xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 ")
        sb.append("http://www.topografix.com/GPX/1/1/gpx.xsd\">\n")
        sb.append("  <metadata>\n")
        sb.append("    <name>").append(esc(safeTitle)).append("</name>\n")
        sb.append("    <time>").append(UTC_FMT.format(generatedAt)).append("</time>\n")
        sb.append("  </metadata>\n")

        // 时间戳每个点只算一次：waypoint 和 trackpoint 两处要复用同一份，
        // 分开算会让「缺时区」的计数翻倍（一个点被数两次）
        val rows = usable.map { it to utcOrNull(it, zone) { zoneGuess++ } }

        // 1) 每个点一个 waypoint：在两步路里能点开看是哪张照片
        for ((p, t) in rows) {
            sb.append("  <wpt lat=\"").append(coord(p.lat)).append("\" lon=\"")
                .append(coord(p.lon)).append("\">\n")
            p.altitudeMeters?.let { sb.append("    <ele>").append(coordinate(it)).append("</ele>\n") }
            if (t != null) sb.append("    <time>").append(t).append("</time>\n")
            sb.append("    <name>").append(esc(p.name)).append("</name>\n")
            sb.append("  </wpt>\n")
        }

        // 2) 再连成一条 track：这才是「足迹」在导入后画出来的那条线
        sb.append("  <trk>\n")
        sb.append("    <name>").append(esc(safeTitle)).append("</name>\n")
        sb.append("    <trkseg>\n")
        for ((p, t) in rows) {
            sb.append("      <trkpt lat=\"").append(coord(p.lat)).append("\" lon=\"")
                .append(coord(p.lon)).append("\">\n")
            p.altitudeMeters?.let {
                sb.append("        <ele>").append(coordinate(it)).append("</ele>\n")
            }
            if (t != null) sb.append("        <time>").append(t).append("</time>\n")
            sb.append("        <name>").append(esc(p.name)).append("</name>\n")
            sb.append("      </trkpt>\n")
        }
        sb.append("    </trkseg>\n")
        sb.append("  </trk>\n")
        sb.append("</gpx>\n")

        return Result(sb.toString(), usable.size, dropped, zoneGuess)
    }

    /** 本地钟面时间 → UTC 字符串。EXIF 时区优先，缺了用手机时区并计数 */
    private fun utcOrNull(p: TrackPoint, zone: ZoneId, onGuess: () -> Unit): String? {
        val ldt = p.time ?: return null
        val offset = p.offset?.let { raw ->
            runCatching { ZoneOffset.of(raw.trim()) }.getOrNull()
        }
        if (offset == null) onGuess()
        val instant = if (offset != null) ldt.toInstant(offset) else ldt.atZone(zone).toInstant()
        return UTC_FMT.format(instant)
    }

    private fun coord(v: Double): String = String.format(Locale.US, "%.6f", v)

    private fun coordinate(v: Double): String = String.format(Locale.US, "%.1f", v)

    /** 文件名：去掉路径分隔符和系统不认的字符，长度收敛到 60 */
    fun fileName(title: String): String {
        val cleaned = title.map { c ->
            if (c in "/\\:*?\"<>|\n\r\t") '_' else c
        }.joinToString("").trim().trim('.').ifBlank { "照片足迹" }
        return cleaned.take(60) + ".gpx"
    }

    /**
     * XML 转义。`&` 必须第一个换，否则会把后面换出来的 `&amp;` 再转一遍变成 `&amp;amp;`。
     * 文件名里出现 `&` 很常见（`A&B.jpg`），漏了这一条整个 GPX 都会解析失败。
     */
    internal fun esc(s: String): String = buildString(s.length + 8) {
        for (c in s) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (c.code < 0x20) append(' ') else append(c)
            }
        }
    }
}
