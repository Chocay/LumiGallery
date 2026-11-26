package com.alpher.phototime

import android.content.Context
import androidx.exifinterface.media.ExifInterface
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

    fun text(ctx: Context, item: PhotoItem): String = buildString {
        val f = item.file

        appendLine("文件：${item.name}")
        appendLine("路径：${item.path}")
        appendLine("大小：${f.length()} 字节")
        appendLine("扩展名：.${f.extension}  →  ${if (item.writable) "允许写内部时间" else "只读格式（只能改 mtime）"}")
        appendLine("真实格式：${sniff(f)}")
        appendLine("文件 mtime：${fmt(f.lastModified())}")
        appendLine()

        if (item.isVideo) {
            appendLine("—— MP4 容器 ——")
            appendLine("mvhd creation_time：${Mp4Time.read(f.absolutePath)?.format(FMT) ?: "读不到"}")
            appendLine("mvhd 原始秒数（1904 基准）：${Mp4Time.readSeconds(f.absolutePath) ?: "无"}")
        } else {
            appendLine("—— EXIF ——")
            EXIF_TAGS.forEach { (label, tag) ->
                appendLine("$label：${ExifOps.readRaw(f.absolutePath, tag) ?: "空"}")
            }
            appendLine()
            // 位置单列一段：这里是「补位置到底写进去没有」唯一的现场证据。
            // ProcessingMethod 的原文必须原样打出来 —— 它前面可能挂着 NUL 或 ASCII 前缀，
            // 而这正是「补过却筛不出推断位置」的根因。
            appendLine("—— GPS ——")
            appendLine("GPSLatitude：${visible(ExifOps.readRaw(f.absolutePath, ExifInterface.TAG_GPS_LATITUDE))}")
            appendLine("GPSLongitude：${visible(ExifOps.readRaw(f.absolutePath, ExifInterface.TAG_GPS_LONGITUDE))}")
            appendLine(
                "GPSProcessingMethod：${
                    visible(ExifOps.readRaw(f.absolutePath, ExifInterface.TAG_GPS_PROCESSING_METHOD))
                }"
            )
            appendLine(
                "判定：${
                    item.params.gpsSourceLabel
                        ?: if (item.params.hasGps) "原图坐标（无推算标记）" else "没有坐标"
                }"
            )
            appendLine()
            appendLine("—— JPEG 段结构 ——")
            jpegSegments(f).forEach { appendLine("  $it") }
        }

        appendLine()
        appendLine("—— 媒体库 ——")
        val st = runCatching { MediaRefresh.storedOf(ctx, item.path, item.isVideo) }.getOrNull()
        if (st == null) {
            appendLine("媒体库里没有此行")
        } else {
            appendLine("DATE_TAKEN（相册的「拍摄时间」）：${st.dateTaken?.let { fmt(it) } ?: "空"}  [${st.dateTaken ?: "-"}]")
            appendLine("DATE_MODIFIED（相册排序用）：${st.dateModified?.let { fmt(it * 1000L) } ?: "空"}  [${st.dateModified ?: "-"}]")
        }
        appendLine()
        appendLine("—— app 扫描时的结果 ——")
        appendLine("exifTime：${item.exifTime?.format(FMT) ?: "空"}")
        appendLine("mediaModify：${item.mediaModify?.format(FMT) ?: "空"}")
        appendLine("guessTime：${item.guessTime?.format(FMT) ?: "空"}（${item.guessSource ?: "-"}）")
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
            at(4) == 0x66 && at(5) == 0x74 && at(6) == 0x79 && at(7) == 0x70 -> {
                val brand = String(head, 8, 4, Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }
                when {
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
    fun jpegSegments(f: File, maxSegments: Int = 20): List<String> {
        val out = ArrayList<String>(maxSegments)
        val limit = minOf(f.length(), 512L * 1024)
        runCatching {
            RandomAccessFile(f, "r").use { raf ->
                var pos = 0L
                while (pos + 4 <= limit && out.size < maxSegments) {
                    raf.seek(pos)
                    val b0 = raf.readUnsignedByte()
                    if (b0 != 0xFF) {
                        out.add("@$pos 不是标记（0x%02X），结构异常".format(b0))
                        break
                    }
                    val marker = raf.readUnsignedByte()
                    if (marker == 0xD8) {
                        pos += 2; continue
                    }
                    if (marker == 0xD9) {
                        out.add("@$pos EOI 结束"); break
                    }
                    val len = raf.readUnsignedShort()
                    val name = markerName(marker)
                    val head = ByteArray(minOf(12, maxOf(0, len - 2)))
                    raf.readFully(head)
                    val tag = when {
                        marker == 0xE1 && head.startsWithAscii("Exif") -> "Exif（第 ${out.count { it.contains("APP1") } + 1} 个 APP1）"
                        marker == 0xE1 -> "XMP/其它"
                        marker == 0xE2 && head.startsWithAscii("ICC_PROFILE") -> "ICC 色彩配置"
                        marker == 0xED -> "Photoshop IRB"
                        else -> ""
                    }
                    out.add("@$pos $name 长度 $len ${if (tag.isEmpty()) "" else "· $tag"}")
                    if (marker == 0xDA) {          // SOS 之后是压缩数据，不再逐段遍历
                        out.add("    （SOS 之后是图像数据）")
                        break
                    }
                    pos += 2 + len
                }
            }
        }.onFailure { out.add("解析中断：${it.message}") }
        return out
    }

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
