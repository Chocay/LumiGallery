package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import java.io.InputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import org.w3c.dom.Element

/**
 * 解析外部导入的 GPX 轨迹文件（两步路 / 佳明 / Apple Watch / Keep / 相机记录仪等），
 * 支持直接在地图足迹中叠画真实轨迹，并可按时间戳估算离散或无定位照片的坐标。
 */
object GpxImporter {

    data class GpxPoint(
        val wgs: GeoPoint,
        val epochMs: Long?,
        val altitudeMeters: Double?
    )

    data class ImportedGpx(
        val name: String,
        val segments: List<List<GpxPoint>>,
        val totalMeters: Double
    ) {
        val allPoints: List<GpxPoint> get() = segments.flatten()
        val pointCount: Int get() = segments.sumOf { it.size }
        val isEmpty: Boolean get() = pointCount == 0
    }

    /** 从 GPX 输入流解析轨迹分段（按 `<trkseg>` 保留真实断点；若无 `<trkpt>` 则回退读取 `<rtept>` / `<wpt>`） */
    fun parse(input: InputStream, fallbackName: String = "导入轨迹"): ImportedGpx? {
        val doc = runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            }
            factory.newDocumentBuilder().parse(input)
        }.getOrNull() ?: return null

        val root = doc.documentElement ?: return null
        val trackName = firstChildText(root, "name")
            ?: firstDescendantText(root, "trk", "name")
            ?: fallbackName

        val segments = ArrayList<List<GpxPoint>>()
        val trkSegNodes = root.getElementsByTagName("trkseg")
        for (i in 0 until trkSegNodes.length) {
            val segEl = trkSegNodes.item(i) as? Element ?: continue
            val pts = extractPoints(segEl, "trkpt")
            if (pts.isNotEmpty()) segments.add(pts)
        }
        if (segments.isEmpty()) {
            val fallback = extractPoints(root, "trkpt")
                .ifEmpty { extractPoints(root, "rtept") }
                .ifEmpty { extractPoints(root, "wpt") }
            if (fallback.isNotEmpty()) segments.add(fallback)
        }
        if (segments.isEmpty()) return null

        var meters = 0.0
        for (seg in segments) {
            for (i in 1 until seg.size) {
                meters += Geo.distanceMeters(seg[i - 1].wgs, seg[i].wgs)
            }
        }
        return ImportedGpx(
            name = trackName.trim().ifEmpty { fallbackName },
            segments = segments,
            totalMeters = meters
        )
    }

    /**
     * 按拍摄时间戳将照片位置插值匹配到导入的 GPX 轨迹上（用于预览无定位照片落点或统计匹配数）。
     */
    fun matchTime(
        photoTime: LocalDateTime,
        zone: ZoneId,
        gpx: ImportedGpx,
        maxGapMinutes: Long = 30L
    ): GeoPoint? {
        val targetMs = photoTime.atZone(zone).toInstant().toEpochMilli()
        val maxGapMs = maxGapMinutes * 60_000L
        val timed = gpx.allPoints
            .filter { it.epochMs != null }
            .sortedBy { it.epochMs!! }
        if (timed.isEmpty()) return null

        var lo = 0
        var hi = timed.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val t = timed[mid].epochMs!!
            when {
                t < targetMs -> lo = mid + 1
                t > targetMs -> hi = mid - 1
                else -> return timed[mid].wgs
            }
        }
        val before = timed.getOrNull(hi)
        val after = timed.getOrNull(lo)
        return when {
            before != null && after != null -> {
                val span = after.epochMs!! - before.epochMs!!
                if (span <= 0L) before.wgs
                else if (span <= maxGapMs * 2L) {
                    val ratio = (targetMs - before.epochMs).toDouble() / span.toDouble()
                    GeoPoint(
                        lat = before.wgs.lat + (after.wgs.lat - before.wgs.lat) * ratio,
                        lon = before.wgs.lon + (after.wgs.lon - before.wgs.lon) * ratio
                    )
                } else {
                    val dBefore = abs(targetMs - before.epochMs)
                    val dAfter = abs(after.epochMs - targetMs)
                    when {
                        dBefore <= maxGapMs && dBefore <= dAfter -> before.wgs
                        dAfter <= maxGapMs -> after.wgs
                        else -> null
                    }
                }
            }
            before != null && abs(targetMs - before.epochMs!!) <= maxGapMs -> before.wgs
            after != null && abs(after.epochMs!! - targetMs) <= maxGapMs -> after.wgs
            else -> null
        }
    }

    private fun extractPoints(container: Element, tagName: String): List<GpxPoint> {
        val nodes = container.getElementsByTagName(tagName)
        if (nodes.length == 0) return emptyList()
        val out = ArrayList<GpxPoint>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val lat = el.getAttribute("lat").toDoubleOrNull() ?: continue
            val lon = el.getAttribute("lon").toDoubleOrNull() ?: continue
            val g = GeoPoint(lat, lon)
            if (!g.isValid) continue
            val timeStr = firstChildText(el, "time")
            val epochMs = timeStr?.let(::parseIsoTimeMs)
            val ele = firstChildText(el, "ele")?.toDoubleOrNull()
            out.add(GpxPoint(wgs = g, epochMs = epochMs, altitudeMeters = ele))
        }
        return out
    }

    private fun parseIsoTimeMs(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        return runCatching { Instant.parse(s).toEpochMilli() }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(s).toInstant().toEpochMilli() }.getOrNull()
    }

    private fun firstChildText(parent: Element, tag: String): String? {
        val list = parent.childNodes
        for (i in 0 until list.length) {
            val n = list.item(i)
            if (n is Element && n.tagName == tag) {
                val txt = n.textContent?.trim()
                if (!txt.isNullOrEmpty()) return txt
            }
        }
        return null
    }

    private fun firstDescendantText(root: Element, parentTag: String, childTag: String): String? {
        val parents = root.getElementsByTagName(parentTag)
        for (i in 0 until parents.length) {
            val el = parents.item(i) as? Element ?: continue
            firstChildText(el, childTag)?.let { return it }
        }
        return null
    }
}
