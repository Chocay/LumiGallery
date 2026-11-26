package com.alpher.phototime.location

import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.ShootingParams
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 仅导出所有照片的「拍摄时间 + 位置坐标」为紧凑 CSV，供分析调优位置推断算法。
 *
 * 不含设备参数、文件路径全串或媒体修改时间，仅保留时间轴与位置推断所需的最小字段：
 * `album,name,shot_time,offset,lat,lon,gps_source`
 */
object LocationSampleExport {

    data class Result(
        val csv: String,
        val totalPhotos: Int,
        val timedCount: Int,
        val locatedCount: Int
    )

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val FILE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun fileName(at: LocalDateTime = LocalDateTime.now()): String =
        "photo-time-location-${at.format(FILE_FMT)}.csv"

    fun csv(items: List<PhotoItem>): Result {
        // 视频与无拍摄时间的照片均不参与位置推断，仅导出带拍摄时间的照片并按拍摄时间升序排列
        val photos = items.filter { !it.isVideo && it.exifTime != null }
            .sortedWith(compareBy<PhotoItem> { it.exifTime }.thenBy { it.name })

        var located = 0
        val sb = StringBuilder(photos.size * 72 + 64)
        sb.append("album,name,shot_time,offset,lat,lon,gps_source\n")

        for (item in photos) {
            val albumName = File(item.dirPath).name
            val shot = item.exifTime!!.format(TIME_FMT)
            val offset = item.params.offsetOriginal.orEmpty()

            val geo = item.params.lat?.let { la ->
                item.params.lon?.let { lo -> GeoPoint(la, lo) }
            }?.takeIf { it.isValid }

            val latStr: String
            val lonStr: String
            val sourceStr: String
            if (geo != null) {
                located++
                latStr = String.format(Locale.US, "%.6f", geo.lat)
                lonStr = String.format(Locale.US, "%.6f", geo.lon)
                sourceStr = resolveSource(item.params)
            } else {
                latStr = ""
                lonStr = ""
                sourceStr = ""
            }

            sb.append(csvCell(albumName)).append(',')
                .append(csvCell(item.name)).append(',')
                .append(csvCell(shot)).append(',')
                .append(csvCell(offset)).append(',')
                .append(latStr).append(',')
                .append(lonStr).append(',')
                .append(csvCell(sourceStr)).append('\n')
        }

        return Result(
            csv = sb.toString(),
            totalPhotos = photos.size,
            timedCount = photos.size,
            locatedCount = located
        )
    }

    private fun resolveSource(p: ShootingParams): String {
        val raw = p.gpsSource?.trim().orEmpty()
        return when {
            p.gpsIsInferred -> raw.substringAfterLast('\u0000').substringBefore(';').ifEmpty { "INFERRED" }
            p.gpsIsManual -> raw.substringAfterLast('\u0000').substringBefore(';').ifEmpty { "MANUAL_PICK" }
            else -> "ORIGINAL"
        }
    }

    private fun csvCell(s: String): String {
        if (s.indexOf(',') < 0 && s.indexOf('"') < 0 && s.indexOf('\n') < 0 && s.indexOf('\r') < 0) {
            return s
        }
        return buildString(s.length + 4) {
            append('"')
            for (ch in s) {
                if (ch == '"') append("\"\"") else append(ch)
            }
            append('"')
        }
    }
}
