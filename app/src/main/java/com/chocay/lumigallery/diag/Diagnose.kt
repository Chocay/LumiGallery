package com.chocay.lumigallery.diag

import android.content.Context
import androidx.exifinterface.media.ExifInterface
import com.chocay.lumigallery.backup.PtBackup
import com.chocay.lumigallery.media.ExifOps
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.Mp4Time
import com.chocay.lumigallery.media.VideoProbe
import com.chocay.lumigallery.model.ParamsFormat
import com.chocay.lumigallery.model.PhotoItem
import java.io.File
import java.io.RandomAccessFile
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 单张文件的现场勘察。
 *
 * 存在的理由：相册显示的时间可以来自三个完全不同的地方（文件内部 EXIF / 文件 mtime /
 * 媒体库两列），任何一环没写进去，症状都是「相册没变」，光看结果分不清是哪一环。
 * 这个面板把三处原始值一次性摊开，看一眼就知道断在哪。
 */
object Diagnose {

    private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    data class Row(val label: String, val value: String)
    data class Section(val title: String, val rows: List<Row>)
    data class Report(
        val title: String,
        val sections: List<Section>,
        val copyText: String
    )

    fun text(ctx: Context, item: PhotoItem): String = report(ctx, item).copyText

    fun report(ctx: Context, item: PhotoItem): Report {
        val f = item.file
        val sections = ArrayList<Section>(6)
        val rawUserComment = if (item.isVideo) null else ExifOps.readRaw(f.absolutePath, ExifInterface.TAG_USER_COMMENT)

        sections.add(
            Section(
                title = "基本信息",
                rows = listOf(
                    Row("文件名", item.name),
                    Row("目录", f.parent.orEmpty().ifBlank { "-" }),
                    Row("格式与大小", "${ParamsFormat.formatBytes(f.length())} · ${sniff(f)}"),
                    Row("扩展名写入", "${f.extension} · ${if (item.writable) "支持写内部时间" else "只读（仅可改 mtime）"}"),
                    Row("文件 mtime", fmt(f.lastModified()))
                )
            )
        )

        if (item.isVideo) {
            val probe = VideoProbe.read(f.absolutePath)
            val videoGps = if (probe.lat != null && probe.lon != null) {
                "%.6f, %.6f".format(probe.lat, probe.lon)
            } else {
                "空"
            }
            sections.add(
                Section(
                    title = "MP4 容器",
                    rows = listOf(
                        Row("mvhd 拍摄时间", Mp4Time.read(f.absolutePath)?.format(FMT) ?: "读不到"),
                        Row("1904 基准秒数", Mp4Time.readSeconds(f.absolutePath)?.toString() ?: "无"),
                        Row("©xyz 位置", videoGps)
                    )
                )
            )
        } else {
            val exifRows = EXIF_TAGS.map { (label, tag) ->
                val v = if (tag == ExifInterface.TAG_USER_COMMENT) {
                    summarizeUserComment(rawUserComment)
                } else {
                    ExifOps.readRaw(f.absolutePath, tag) ?: "空"
                }
                Row(label, v)
            }
            sections.add(Section(title = "EXIF 信息", rows = exifRows))

            val gpsGeo = ExifOps.readGps(f.absolutePath)?.first
            val coordText = gpsGeo?.let { "%.6f, %.6f".format(it.lat, it.lon) } ?: "空"
            val procRaw = ExifOps.readRaw(f.absolutePath, ExifInterface.TAG_GPS_PROCESSING_METHOD)
            val gpsJudgment = item.params.gpsSourceLabel
                ?: if (item.params.hasGps) "原生位置（无推算标记）" else "无坐标"
            sections.add(
                Section(
                    title = "GPS 位置",
                    rows = listOf(
                        Row("坐标", coordText),
                        Row("来源标记", visible(procRaw)),
                        Row("应用判定", gpsJudgment)
                    )
                )
            )

            val segRows = jpegSegmentRows(f)
            if (segRows.isNotEmpty()) {
                sections.add(Section(title = "JPEG 段结构", rows = segRows))
            }
        }

        val st = runCatching { MediaRefresh.storedOf(ctx, item.path, item.isVideo) }.getOrNull()
        val mediaTaken = st?.dateTaken?.let { fmt(it) } ?: if (st == null) "无记录" else "空"
        val mediaMod = st?.dateModified?.let { fmt(it * 1000L) } ?: if (st == null) "无记录" else "空"
        sections.add(
            Section(
                title = "媒体库与扫描",
                rows = listOf(
                    Row("Media DATE_TAKEN", mediaTaken),
                    Row("Media DATE_MODIFIED", mediaMod),
                    Row("扫描 exifTime", item.exifTime?.format(FMT) ?: "空"),
                    Row("扫描 mediaModify", item.mediaModify?.format(FMT) ?: "空"),
                    Row("扫描 guessTime", "${item.guessTime?.format(FMT) ?: "空"} (${item.guessSource.label})")
                )
            )
        )

        val copyText = buildString {
            sections.forEachIndexed { idx, s ->
                if (idx > 0) appendLine()
                appendLine("—— ${s.title} ——")
                s.rows.forEach { r ->
                    appendLine("${r.label}：${r.value}")
                }
            }
            appendLine()
            appendLine("完整路径：${item.path}")
            if (!rawUserComment.isNullOrBlank()) {
                appendLine("原始 UserComment：$rawUserComment")
            }
        }.trimEnd()

        return Report(title = "诊断信息", sections = sections, copyText = copyText)
    }

    internal fun summarizeUserComment(raw: String?): String {
        if (raw.isNullOrBlank()) return "空"
        PtBackup.decode(raw)?.let { d ->
            val cmtPart = if (d.comments.isNotEmpty()) " · ${d.comments.size}条评论" else ""
            return "元数据备份(PTF1)$cmtPart · ${raw.length}B"
        }
        val comments = PtBackup.decodeComments(raw)
        if (comments.isNotEmpty()) {
            return "内嵌评论(PTF1) · ${comments.size}条 · ${raw.length}B"
        }
        return visible(raw)
    }

    private val EXIF_TAGS = listOf(
        "DateTimeOriginal" to ExifInterface.TAG_DATETIME_ORIGINAL,
        "DateTimeDigitized" to ExifInterface.TAG_DATETIME_DIGITIZED,
        "DateTime" to ExifInterface.TAG_DATETIME,
        "OffsetTimeOriginal" to ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        "Software" to ExifInterface.TAG_SOFTWARE,
        "Make" to ExifInterface.TAG_MAKE,
        "Model" to ExifInterface.TAG_MODEL,
        "Orientation" to ExifInterface.TAG_ORIENTATION,
        "UserComment" to ExifInterface.TAG_USER_COMMENT
    )

    fun fmt(millis: Long): String =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault()).format(FMT)

    /**
     * 打印前把不可见字符换成 ␀，否则 NUL 被终端吞掉，看到的 `INFERRED_STAY`
     * 和实际存着的 `\0\0\0INFERRED_STAY` 长得一模一样，等于没有诊断价值。
     */
    private fun visible(raw: String?): String =
        raw?.takeIf { it.isNotEmpty() }
            ?.map { if (it.code < 0x20) '\u2400' else it }
            ?.joinToString("")
            ?: "空"

    /** 只读文件头判断真实容器 —— 扩展名和内容不一致是很常见的坑 */
    fun sniff(f: File): String {
        val head = ByteArray(16)
        val n = runCatching {
            RandomAccessFile(f, "r").use { it.read(head) }
        }.getOrDefault(0)
        if (n < 4) return "读不出来"

        fun at(i: Int) = head[i].toInt() and 0xFF

        return when {
            at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF -> "JPEG"
            at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 -> "PNG"
            at(0) == 0x47 && at(1) == 0x49 && at(2) == 0x46 -> "GIF"
            at(0) == 0x52 && at(1) == 0x49 && at(2) == 0x46 && at(3) == 0x46 &&
                at(8) == 0x57 && at(9) == 0x45 && at(10) == 0x42 && at(11) == 0x50 -> "WebP"
            String(head, 0, minOf(15, n), Charsets.US_ASCII) == "FUJIFILMCCD-RAW" -> "富士 RAW（RAF）"
            at(0) == 0x49 && at(1) == 0x49 && at(2) == 0x55 && at(3) == 0x00 -> "松下 RAW（RW2）"
            at(0) == 0x49 && at(1) == 0x49 && at(2) == 0x52 && (at(3) == 0x4F || at(3) == 0x53) -> "奥林巴斯 RAW（ORF）"
            at(0) == 0x4D && at(1) == 0x4D && at(2) == 0x4F && at(3) == 0x52 -> "奥林巴斯 RAW（ORF）"
            at(0) == 0x49 && at(1) == 0x49 && at(2) == 0x2A && at(3) == 0x00 -> "TIFF / 相机 RAW（LE）"
            at(0) == 0x4D && at(1) == 0x4D && at(2) == 0x00 && at(3) == 0x2A -> "TIFF / 相机 RAW（BE）"
            at(4) == 0x66 && at(5) == 0x74 && at(6) == 0x79 && at(7) == 0x70 -> {
                val brand = String(head, 8, 4, Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
                when {
                    brand == "crx" -> "佳能 RAW（CR3）"
                    brand.startsWith("hei") || brand.startsWith("hev") ||
                        brand.startsWith("mif") || brand == "msf1" -> "HEIF/HEIC（$brand）"
                    brand.startsWith("avi") -> "AVIF（$brand）"
                    else -> "ISOBMFF（$brand）"
                }
            }
            at(0) == 0x1A && at(1) == 0x45 && at(2) == 0xDF && at(3) == 0xA3 -> "Matroska/WebM"
            else -> "未知（头 4 字节 " + head.take(4).joinToString(" ") { "%02X".format(it) } + "）"
        }
    }

    /**
     * JPEG 顶层段清单。重点是 **APP1 的个数**：
     * 一个文件里出现两个 Exif APP1 时，写入改的往往不是相册读的那个，
     * 于是「写成功、读回来还是旧值」。
     */
    /** 结构化 JPEG 段行，保证单行紧凑对齐 */
    fun jpegSegmentRows(f: File, maxSegments: Int = 20): List<Row> {
        val out = ArrayList<Row>(maxSegments)
        val limit = minOf(f.length(), 512L * 1024)
        var exifCount = 0
        runCatching {
            RandomAccessFile(f, "r").use { raf ->
                var pos = 0L
                while (pos + 4 <= limit && out.size < maxSegments) {
                    raf.seek(pos)
                    val b0 = raf.readUnsignedByte()
                    if (b0 != 0xFF) {
                        out.add(Row("@$pos", "异常字节 0x%02X".format(b0)))
                        break
                    }
                    val marker = raf.readUnsignedByte()
                    if (marker == 0xD8) {
                        pos += 2; continue
                    }
                    if (marker == 0xD9) {
                        out.add(Row("@$pos", "EOI")); break
                    }
                    val len = raf.readUnsignedShort()
                    val name = markerName(marker)
                    val head = ByteArray(minOf(12, maxOf(0, len - 2)))
                    raf.readFully(head)
                    val tag = when {
                        marker == 0xE1 && head.startsWithAscii("Exif") -> {
                            exifCount++
                            "Exif #$exifCount"
                        }
                        marker == 0xE1 -> "XMP/其它"
                        marker == 0xE2 && head.startsWithAscii("ICC_PROFILE") -> "ICC"
                        marker == 0xED -> "Photoshop"
                        else -> ""
                    }
                    val label = if (tag.isEmpty()) name else "$name ($tag)"
                    val sizeText = ParamsFormat.formatBytes(len.toLong())
                    out.add(Row(label, "@$pos · $sizeText"))
                    if (marker == 0xDA) break
                    pos += 2 + len
                }
            }
        }.onFailure { out.add(Row("解析中断", it.message ?: "未知")) }
        return out
    }

    fun jpegSegments(f: File, maxSegments: Int = 20): List<String> =
        jpegSegmentRows(f, maxSegments).map { "${it.label}：${it.value}" }

    private fun markerName(m: Int): String = when (m) {
        0xE0 -> "APP0"
        0xE1 -> "APP1"
        0xE2 -> "APP2"
        0xED -> "APP13"
        0xDB -> "DQT"
        0xC0, 0xC1, 0xC2 -> "SOF"
        0xC4 -> "DHT"
        0xDD -> "DRI"
        0xDA -> "SOS"
        0xFE -> "COM"
        else -> "FF%02X".format(m)
    }

    private fun ByteArray.startsWithAscii(prefix: String): Boolean {
        if (size < prefix.length) return false
        return prefix.indices.all { (this[it].toInt() and 0xFF) == prefix[it].code }
    }
}
