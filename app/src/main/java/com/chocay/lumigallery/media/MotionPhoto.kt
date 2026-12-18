package com.chocay.lumigallery.media

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets

/**
 * Android 动态照片（Motion Photo / Live Photo）解析器（纯 JVM，无 Android 依赖）。
 *
 * 支持主流相机与系统相册的三种内嵌格式：
 *  1. **Motion Photo v1（Pixel / 小米 MVIMG / OPPO / 荣耀等）**：XMP `GCamera:MicroVideo="1"` +
 *     `MicroVideoOffset`（距文件末尾字节偏移）；
 *  2. **Motion Photo v2（Android UltraHDR / 新版相机 `Container:Directory`）**：XMP `MotionPhoto="1"` +
 *     `Item:Mime="video/mp4"` / `Item:Semantic="MotionPhoto"` 的 `Item:Length`；
 *  3. **三星 Motion Photo（`SEFT` + `MotionPhoto_Data`）**：文件尾部含 `SEFT` 尾标记及 `MotionPhoto_Data` 魔数。
 *
 * 对每个候选起点都会实际校验 ISO-BMFF `ftyp` 盒头并丈量顶层 MP4 盒总长，既防误报，
 * 也能截掉三星 `SEFT` 尾部元数据，使 `MediaPlayer.setDataSource(fd, offset, length)` 干净起播。
 */
object MotionPhoto {

    data class VideoRange(
        val offset: Long,
        val length: Long
    )

    private val SUPPORTED_EXT = setOf("jpg", "jpeg", "webp")

    /** 头部 XMP 最大扫描窗口（绝大多数 JPEG 的 APP1 XMP 在前 128 KB 内） */
    private const val HEADER_SCAN_BYTES = 128 * 1024

    /** 三星 `SEFT` 尾随视频向前回溯上限 */
    private const val SAMSUNG_SEARCH_MAX = 24L * 1024 * 1024

    private val MICRO_VIDEO_FLAG = Regex(
        """(?:GCamera:)?MicroVideo\s*=\s*["']1["']|<(?:GCamera:)?MicroVideo>\s*1\s*</(?:GCamera:)?MicroVideo>"""
    )
    private val MICRO_VIDEO_OFFSET = Regex(
        """(?:GCamera:)?MicroVideoOffset\s*=\s*["'](\d+)["']|<(?:GCamera:)?MicroVideoOffset>\s*(\d+)\s*</(?:GCamera:)?MicroVideoOffset>"""
    )
    private val MOTION_PHOTO_FLAG = Regex(
        """(?:GCamera:)?MotionPhoto\s*=\s*["']1["']|<(?:GCamera:)?MotionPhoto>\s*1\s*</(?:GCamera:)?MotionPhoto>"""
    )
    private val ITEM_LENGTH = Regex(
        """(?:Item:)?Length\s*=\s*["'](\d+)["']"""
    )

    fun isMotionPhoto(file: File): Boolean = findEmbeddedMp4(file) != null

    /** 返回内嵌 MP4 在文件中的字节区间；不是动态照片或找不到合法 MP4 时返回 null */
    fun findEmbeddedMp4(file: File): VideoRange? {
        if (!file.isFile) return null
        if (file.extension.lowercase() !in SUPPORTED_EXT) return null
        val fileSize = file.length()
        if (fileSize < 128L) return null

        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val headLen = minOf(fileSize, HEADER_SCAN_BYTES.toLong()).toInt()
                val headBuf = ByteArray(headLen)
                raf.seek(0L)
                raf.readFully(headBuf)
                val xmp = String(headBuf, StandardCharsets.ISO_8859_1)

                // 1) Motion Photo v1: MicroVideo="1" + MicroVideoOffset
                if (MICRO_VIDEO_FLAG.containsMatchIn(xmp)) {
                    val m = MICRO_VIDEO_OFFSET.find(xmp)
                    val offFromEnd = (m?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }
                        ?: m?.groupValues?.getOrNull(2)?.takeIf { it.isNotEmpty() })
                        ?.toLongOrNull()
                    if (offFromEnd != null && offFromEnd in 32L until fileSize) {
                        val start = fileSize - offFromEnd
                        val measured = measureMp4Length(raf, start, fileSize)
                        if (measured != null) return@use VideoRange(start, measured)
                    }
                }

                // 2) Motion Photo v2: MotionPhoto="1" + Container:Directory Item:Length
                if (MOTION_PHOTO_FLAG.containsMatchIn(xmp)) {
                    val lengths = ITEM_LENGTH.findAll(xmp)
                        .mapNotNull { it.groupValues[1].toLongOrNull() }
                        .filter { it in 32L until fileSize }
                        .toList()
                    // 先试单条 Length，再试末尾若干条目累加（兼容含 GainMap/Depth 后缀的视频在前场景）
                    for (len in lengths.asReversed()) {
                        val start = fileSize - len
                        val measured = measureMp4Length(raf, start, fileSize)
                        if (measured != null) return@use VideoRange(start, measured)
                    }
                    var acc = 0L
                    for (len in lengths.asReversed()) {
                        acc += len
                        if (acc >= fileSize) break
                        val start = fileSize - acc
                        val measured = measureMp4Length(raf, start, fileSize)
                        if (measured != null) return@use VideoRange(start, measured)
                    }
                }

                // 3) 三星 SEFT + "MotionPhoto_Data"
                findSamsungMotionMp4(raf, fileSize)?.let { return@use it }

                null
            }
        }.getOrNull()
    }

    private fun findSamsungMotionMp4(raf: RandomAccessFile, fileSize: Long): VideoRange? {
        if (fileSize < 16L) return null
        val tail = ByteArray(4)
        raf.seek(fileSize - 4L)
        raf.readFully(tail)
        if (!tail.contentEquals("SEFT".toByteArray(StandardCharsets.US_ASCII))) return null

        val marker = "MotionPhoto_Data".toByteArray(StandardCharsets.US_ASCII)
        val searchStart = maxOf(0L, fileSize - SAMSUNG_SEARCH_MAX)
        val chunkSize = 64 * 1024
        val buf = ByteArray(chunkSize + marker.size)
        var pos = fileSize - chunkSize
        while (true) {
            val readFrom = maxOf(searchStart, pos)
            val toRead = minOf(buf.size.toLong(), fileSize - readFrom).toInt()
            if (toRead <= marker.size) break
            raf.seek(readFrom)
            raf.readFully(buf, 0, toRead)
            val hit = lastIndexOfBytes(buf, toRead, marker)
            if (hit >= 0) {
                val mp4Start = readFrom + hit + marker.size
                val measured = measureMp4Length(raf, mp4Start, fileSize)
                if (measured != null) return VideoRange(mp4Start, measured)
            }
            if (readFrom <= searchStart) break
            pos = readFrom - chunkSize + marker.size
        }
        return null
    }

    private fun lastIndexOfBytes(haystack: ByteArray, limit: Int, needle: ByteArray): Int {
        outer@ for (i in (limit - needle.size) downTo 0) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    /**
     * 从 [start] 起按 ISO-BMFF 盒链表读取整段 MP4 字节长度。
     * 第一个盒必须是 `ftyp`，且至少经过 `moov` 或 `mdat` 盒才视为合法 MP4。
     */
    internal fun measureMp4Length(raf: RandomAccessFile, start: Long, fileSize: Long): Long? {
        if (start < 0L || start + 16L > fileSize) return null
        val hdr = ByteArray(16)
        var pos = start
        var first = true
        var sawMediaBox = false
        var steps = 0

        while (pos + 8L <= fileSize && steps < 128) {
            steps++
            raf.seek(pos)
            val n = raf.read(hdr, 0, 8)
            if (n < 8) break

            val size32 = ((hdr[0].toInt() and 0xFF).toLong() shl 24) or
                ((hdr[1].toInt() and 0xFF).toLong() shl 16) or
                ((hdr[2].toInt() and 0xFF).toLong() shl 8) or
                (hdr[3].toInt() and 0xFF).toLong()
            val t0 = hdr[4].toInt() and 0xFF
            val t1 = hdr[5].toInt() and 0xFF
            val t2 = hdr[6].toInt() and 0xFF
            val t3 = hdr[7].toInt() and 0xFF
            if (t0 !in 0x20..0x7E || t1 !in 0x20..0x7E || t2 !in 0x20..0x7E || t3 !in 0x20..0x7E) {
                break
            }
            val type = String(hdr, 4, 4, StandardCharsets.US_ASCII)
            if (first) {
                if (type != "ftyp") return null
                first = false
            }
            val boxSize = when {
                size32 == 0L -> fileSize - pos
                size32 == 1L -> {
                    if (pos + 16L > fileSize) break
                    val ext = raf.read(hdr, 8, 8)
                    if (ext < 8) break
                    var s64 = 0L
                    for (i in 8..15) s64 = (s64 shl 8) or (hdr[i].toInt() and 0xFF).toLong()
                    s64
                }
                else -> size32
            }
            if (boxSize < 8L || pos + boxSize > fileSize) break
            if (type == "moov" || type == "mdat") sawMediaBox = true
            pos += boxSize
            // 只看紧邻 MP4 的连续顶层盒，一旦后面接上 SEFT/SEFH 等非标准盒即停在当前位置
        }

        val total = pos - start
        return if (!first && sawMediaBox && total >= 32L) total else null
    }
}
