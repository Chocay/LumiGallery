package com.alpher.lumigallery.location

import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.model.ParamsFormat
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.ShootingParams
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 导出照片元数据为 CSV，支持用户在设置弹窗中勾选导出字段。
 *
 * 兼容旧版默认导出 [csv]：`album,name,shot_time,offset,lat,lon,gps_source`。
 */
object LocationSampleExport {

    enum class ExportField(
        val label: String,
        val detail: String,
        val defaultSelected: Boolean
    ) {
        FILE_NAME("文件名", "照片文件名称", true),
        SHOT_TIME("拍摄时间", "拍摄时刻与 EXIF 时区偏移", true),
        LOCATION("位置信息", "经度、纬度与位置来源", true),
        ALBUM("相册名称", "所在文件夹名称", false),
        FILE_PATH("文件路径", "完整存储路径", false),
        MODIFY_TIME("修改时间", "文件修改时间", false),
        ALTITUDE("海拔高度", "EXIF 海拔高度", false),
        CAMERA("拍摄设备", "相机品牌、型号与镜头", false),
        EXPOSURE("曝光参数", "光圈、快门、感光度与焦距", false),
        IMAGE_INFO("图像信息", "格式、分辨率与文件大小", false)
    }

    val DEFAULT_FIELDS: Set<ExportField> =
        ExportField.entries.filterTo(LinkedHashSet()) { it.defaultSelected }

    private val LEGACY_FIELDS: List<ExportField> = listOf(
        ExportField.ALBUM,
        ExportField.FILE_NAME,
        ExportField.SHOT_TIME,
        ExportField.LOCATION
    )

    data class Result(
        val csv: String,
        val totalPhotos: Int,
        val timedCount: Int,
        val locatedCount: Int
    )

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val FILE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    fun fileName(at: LocalDateTime = LocalDateTime.now()): String =
        "photo-metadata-${at.format(FILE_FMT)}.csv"

    fun csv(items: List<PhotoItem>): Result =
        buildCsv(items = items, orderedFields = LEGACY_FIELDS, requireShotTime = true)

    fun exportCsv(
        items: List<PhotoItem>,
        fields: Set<ExportField> = DEFAULT_FIELDS,
        requireShotTime: Boolean = false
    ): Result {
        val activeFields = ExportField.entries.filter { it in fields }
            .ifEmpty { ExportField.entries.filter { it.defaultSelected } }
        return buildCsv(items = items, orderedFields = activeFields, requireShotTime = requireShotTime)
    }

    private fun buildCsv(
        items: List<PhotoItem>,
        orderedFields: List<ExportField>,
        requireShotTime: Boolean
    ): Result {
        val activeFields = orderedFields.ifEmpty { ExportField.entries.filter { it.defaultSelected } }
        val photos = items.asSequence()
            .filter { !it.isVideo && (!requireShotTime || it.exifTime != null) }
            .sortedWith(
                compareBy<PhotoItem, LocalDateTime?>(nullsLast()) { it.exifTime ?: it.displayTime }
                    .thenBy { it.name }
            )
            .toList()

        var timed = 0
        var located = 0
        val sb = StringBuilder(photos.size * 96 + 96)
        sb.append(headerColumnsFor(activeFields).joinToString(",")).append('\n')

        for (item in photos) {
            if (item.exifTime != null) timed++
            val geo = item.params.lat?.let { la ->
                item.params.lon?.let { lo -> GeoPoint(la, lo) }
            }?.takeIf { it.isValid }
            if (geo != null) located++

            val rowCells = ArrayList<String>(16)
            for (field in activeFields) {
                when (field) {
                    ExportField.ALBUM -> rowCells.add(csvCell(File(item.dirPath).name))
                    ExportField.FILE_NAME -> rowCells.add(csvCell(item.name))
                    ExportField.FILE_PATH -> rowCells.add(csvCell(item.path))
                    ExportField.SHOT_TIME -> {
                        rowCells.add(csvCell(item.exifTime?.format(TIME_FMT).orEmpty()))
                        rowCells.add(csvCell(item.params.offsetOriginal.orEmpty()))
                    }
                    ExportField.MODIFY_TIME -> {
                        rowCells.add(csvCell(item.mediaModify?.format(TIME_FMT).orEmpty()))
                    }
                    ExportField.LOCATION -> {
                        if (geo != null) {
                            rowCells.add(String.format(Locale.US, "%.6f", geo.lat))
                            rowCells.add(String.format(Locale.US, "%.6f", geo.lon))
                            rowCells.add(csvCell(resolveSource(item.params)))
                        } else {
                            rowCells.add("")
                            rowCells.add("")
                            rowCells.add("")
                        }
                    }
                    ExportField.ALTITUDE -> {
                        rowCells.add(csvCell(ParamsFormat.altitudeDisplay(item.params.altitude).orEmpty()))
                    }
                    ExportField.CAMERA -> {
                        val cam = listOfNotNull(
                            item.params.cameraLabel.takeIf { it != "未知设备" },
                            item.params.lens
                        ).joinToString(" / ")
                        rowCells.add(csvCell(cam))
                    }
                    ExportField.EXPOSURE -> {
                        rowCells.add(csvCell(item.params.aperture.orEmpty()))
                        rowCells.add(csvCell(item.params.shutter.orEmpty()))
                        rowCells.add(csvCell(item.params.iso.orEmpty()))
                        rowCells.add(csvCell(item.params.focal35 ?: item.params.focal.orEmpty()))
                    }
                    ExportField.IMAGE_INFO -> {
                        val res = if (item.params.width > 0 && item.params.height > 0) {
                            "${item.params.width}x${item.params.height}"
                        } else ""
                        rowCells.add(csvCell(item.params.format.uppercase()))
                        rowCells.add(csvCell(res))
                        rowCells.add(item.params.fileSize.takeIf { it > 0L }?.toString().orEmpty())
                    }
                }
            }
            sb.append(rowCells.joinToString(",")).append('\n')
        }

        return Result(
            csv = sb.toString(),
            totalPhotos = photos.size,
            timedCount = timed,
            locatedCount = located
        )
    }

    internal fun headerColumnsFor(fields: List<ExportField>): List<String> = buildList {
        for (f in fields) {
            when (f) {
                ExportField.ALBUM -> add("album")
                ExportField.FILE_NAME -> add("name")
                ExportField.FILE_PATH -> add("path")
                ExportField.SHOT_TIME -> { add("shot_time"); add("offset") }
                ExportField.MODIFY_TIME -> add("modify_time")
                ExportField.LOCATION -> { add("lat"); add("lon"); add("gps_source") }
                ExportField.ALTITUDE -> add("altitude")
                ExportField.CAMERA -> add("camera")
                ExportField.EXPOSURE -> { add("aperture"); add("shutter"); add("iso"); add("focal") }
                ExportField.IMAGE_INFO -> { add("format"); add("resolution"); add("file_size") }
            }
        }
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
