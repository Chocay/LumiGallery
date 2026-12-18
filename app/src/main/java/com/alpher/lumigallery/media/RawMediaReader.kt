package com.alpher.lumigallery.media

import androidx.exifinterface.media.ExifInterface
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.model.ParamsFormat
import com.alpher.lumigallery.model.ShootingParams
import java.io.File
import java.io.RandomAccessFile
import java.util.ArrayDeque

/**
 * 相机 RAW 原片（NEF / CR2 / CR3 / ARW / RAF / ORF / RW2 / PEF / DNG 等）轻量级纯 Kotlin 解析器：
 * 1. 快速提取内嵌 JPEG 预览图（供缩略图与详情页秒开，无需重型 C++ RAW 解码库）；
 * 2. 补充 `ExifInterface 1.4.0` 尚未支持的佳能 `.CR3`（ISO BMFF）EXIF 时间、相机参数与 GPS 读取。
 */
object RawMediaReader {

    private const val MAX_PREVIEW_BYTES = 16L * 1024L * 1024L
    private const val MIN_PREVIEW_BYTES = 256L
    private const val MAX_HEADER_BOX_BYTES = 16L * 1024L * 1024L
    private const val MAX_FALLBACK_SCAN_BYTES = 8L * 1024L * 1024L

    // Canon CR3 UUIDs
    private val CR3_META_UUID = byteArrayOf(
        0x85.toByte(), 0xC0.toByte(), 0xB6.toByte(), 0x87.toByte(),
        0x82.toByte(), 0x0F.toByte(), 0x11.toByte(), 0xE0.toByte(),
        0x81.toByte(), 0x11.toByte(), 0xF4.toByte(), 0xCE.toByte(),
        0x46.toByte(), 0x2B.toByte(), 0x6A.toByte(), 0x48.toByte()
    )
    private val CR3_PRVW_UUID = byteArrayOf(
        0xEA.toByte(), 0xF4.toByte(), 0x2B.toByte(), 0x5E.toByte(),
        0x1C.toByte(), 0x98.toByte(), 0x4B.toByte(), 0x88.toByte(),
        0xB9.toByte(), 0xFB.toByte(), 0xB7.toByte(), 0xDC.toByte(),
        0x40.toByte(), 0x6E.toByte(), 0x4D.toByte(), 0x16.toByte()
    )

    data class Preview(
        val jpegBytes: ByteArray,
        val outerOrientation: Int
    )

    private data class Candidate(val offset: Long, val length: Long)

    // ------------------------------------------------------------ 内嵌 JPEG 预览图提取

    /**
     * 从相机 RAW 文件中提取最清晰的有效内嵌 JPEG 预览图字节与外层方向标记。
     * 找不到时返回 `null`。
     */
    fun extractPreviewJpeg(file: File, outerOrientationHint: Int = 0): Preview? {
        if (!file.isFile) return null
        val fileLen = file.length()
        if (fileLen < 16L) return null

        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(16)
                raf.seek(0L)
                raf.readFully(head)

                // 1. Fujifilm .RAF
                if (startsWithAscii(head, "FUJIFILMCCD-RAW")) {
                    extractRafPreview(raf, fileLen)?.let { bytes ->
                        return@use Preview(bytes, outerOrientationHint)
                    }
                }

                // 2. ISO BMFF / Canon .CR3
                if (head[4] == 'f'.code.toByte() &&
                    head[5] == 't'.code.toByte() &&
                    head[6] == 'y'.code.toByte() &&
                    head[7] == 'p'.code.toByte()
                ) {
                    extractCr3Preview(raf, fileLen, outerOrientationHint)?.let { return@use it }
                }

                // 3. TIFF / ORF / RW2 等 IFD 系列 RAW
                val tiffInfo = parseTiffHeader(head)
                if (tiffInfo != null) {
                    val res = extractTiffPreview(raf, fileLen, tiffInfo, outerOrientationHint)
                    if (res != null) return@use res
                }

                // 4. 兜底扫描流内嵌 JPEG（适配 .X3F / .CRW / .MRW / .IIQ 等专有头）
                scanFallbackEmbeddedJpeg(raf, fileLen)?.let { bytes ->
                    Preview(bytes, outerOrientationHint)
                }
            }
        }.getOrNull()
    }

    private fun extractRafPreview(raf: RandomAccessFile, fileLen: Long): ByteArray? {
        if (fileLen < 96L) return null
        raf.seek(84L)
        val off = readUInt32Be(raf)
        val len = readUInt32Be(raf)
        if (!isValidCandidate(raf, fileLen, off, len)) return null
        return readBytes(raf, off, len.toInt())
    }

    private fun extractCr3Preview(
        raf: RandomAccessFile,
        fileLen: Long,
        outerOrientationHint: Int
    ): Preview? {
        var orientation = outerOrientationHint
        var bestPreview: ByteArray? = null
        var fallbackThumb: ByteArray? = null

        walkBoxes(raf, 0L, fileLen) { boxType, payloadStart, payloadEnd ->
            if (boxType != "moov") return@walkBoxes
            walkBoxes(raf, payloadStart, payloadEnd) { childType, cStart, cEnd ->
                if (childType != "uuid" || cEnd - cStart < 16L) return@walkBoxes
                val uuid = readBytes(raf, cStart, 16) ?: return@walkBoxes
                val innerStart = cStart + 16L

                when {
                    uuid.contentEquals(CR3_PRVW_UUID) -> {
                        walkBoxes(raf, innerStart, cEnd) { pType, pStart, pEnd ->
                            if (pType == "PRVW") {
                                val boxBytes = readBoxBytesCapped(raf, pStart, pEnd) ?: return@walkBoxes
                                val jpeg = extractJpegSlice(boxBytes)
                                if (jpeg != null && (bestPreview == null || jpeg.size > bestPreview!!.size)) {
                                    bestPreview = jpeg
                                }
                            }
                        }
                    }

                    uuid.contentEquals(CR3_META_UUID) -> {
                        walkBoxes(raf, innerStart, cEnd) { mType, mStart, mEnd ->
                            when (mType) {
                                "CMT1" -> if (orientation == 0) {
                                    val cmt = readBoxBytesCapped(raf, mStart, mEnd)
                                    if (cmt != null) {
                                        orientation = parseTiffIfdEntries(cmt)
                                            .firstOrNull { it.tag == 0x0112 }
                                            ?.intVal ?: 0
                                    }
                                }

                                "THMB" -> if (fallbackThumb == null) {
                                    val boxBytes = readBoxBytesCapped(raf, mStart, mEnd)
                                    if (boxBytes != null) {
                                        fallbackThumb = extractJpegSlice(boxBytes)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val chosen = bestPreview ?: fallbackThumb ?: return null
        return Preview(chosen, orientation)
    }

    private fun extractTiffPreview(
        raf: RandomAccessFile,
        fileLen: Long,
        header: TiffHeader,
        outerOrientationHint: Int
    ): Preview? {
        var orientation = outerOrientationHint
        val candidates = ArrayList<Candidate>(8)
        val queue = ArrayDeque<Long>()
        val visited = HashSet<Long>()
        queue.add(header.ifd0Offset)

        var ifdSteps = 0
        while (queue.isNotEmpty() && ifdSteps < 48) {
            val ifdOff = queue.poll() ?: break
            if (ifdOff < 8L || ifdOff + 2L > fileLen || !visited.add(ifdOff)) continue
            ifdSteps++

            raf.seek(ifdOff)
            val entryCount = readUInt16(raf, header.littleEndian)
            if (entryCount <= 0 || entryCount > 512 || ifdOff + 2L + entryCount * 12L > fileLen) continue

            var jpegOff = -1L
            var jpegLen = -1L
            var stripOff = -1L
            var stripLen = -1L
            var stripCount = 0L

            for (i in 0 until entryCount) {
                raf.seek(ifdOff + 2L + i * 12L)
                val tag = readUInt16(raf, header.littleEndian)
                val type = readUInt16(raf, header.littleEndian)
                val count = readUInt32(raf, header.littleEndian)
                val valOrOff = readUInt32(raf, header.littleEndian)
                val valOffPos = ifdOff + 2L + i * 12L + 8L

                when (tag) {
                    0x0112 -> if (ifdOff == header.ifd0Offset && orientation == 0) {
                        val o = readScalarInt(raf, header.littleEndian, type, count, valOrOff, valOffPos)
                        if (o != null && o in 1..8) orientation = o
                    }

                    0x014A -> { // SubIFDs
                        val subs = readUInt32Array(raf, fileLen, header.littleEndian, type, count, valOrOff, valOffPos, max = 16)
                        subs.forEach { if (it > 0L) queue.add(it) }
                    }

                    0x0201 -> jpegOff = readScalarLong(raf, fileLen, header.littleEndian, type, count, valOrOff, valOffPos) ?: -1L
                    0x0202 -> jpegLen = readScalarLong(raf, fileLen, header.littleEndian, type, count, valOrOff, valOffPos) ?: -1L

                    0x0111 -> {
                        stripCount = count
                        if (count == 1L) {
                            stripOff = readScalarLong(raf, fileLen, header.littleEndian, type, count, valOrOff, valOffPos) ?: -1L
                        }
                    }

                    0x0117 -> if (count == 1L) {
                        stripLen = readScalarLong(raf, fileLen, header.littleEndian, type, count, valOrOff, valOffPos) ?: -1L
                    }

                    0x002E -> { // Panasonic RW2 JpgFromRaw
                        if (count in MIN_PREVIEW_BYTES..MAX_PREVIEW_BYTES && isValidCandidate(raf, fileLen, valOrOff, count)) {
                            candidates.add(Candidate(valOrOff, count))
                        }
                    }

                    0x927C -> if (header.isOrf && count in 16L..MAX_HEADER_BOX_BYTES) {
                        extractOrfMakerNotePreview(raf, fileLen, header.littleEndian, valOrOff, count)?.let {
                            candidates.add(it)
                        }
                    }
                }
            }

            if (isValidCandidate(raf, fileLen, jpegOff, jpegLen)) {
                candidates.add(Candidate(jpegOff, jpegLen))
            }
            if (stripCount == 1L && isValidCandidate(raf, fileLen, stripOff, stripLen)) {
                candidates.add(Candidate(stripOff, stripLen))
            }

            val nextPos = ifdOff + 2L + entryCount * 12L
            if (nextPos + 4L <= fileLen) {
                raf.seek(nextPos)
                val nextIfd = readUInt32(raf, header.littleEndian)
                if (nextIfd > 0L && nextIfd < fileLen) queue.add(nextIfd)
            }
        }

        val best = candidates.maxByOrNull { it.length } ?: return null
        val bytes = readBytes(raf, best.offset, best.length.toInt()) ?: return null
        return Preview(bytes, orientation)
    }

    private fun extractOrfMakerNotePreview(
        raf: RandomAccessFile,
        fileLen: Long,
        le: Boolean,
        makerOff: Long,
        makerLen: Long
    ): Candidate? {
        if (makerOff < 0L || makerOff + makerLen > fileLen) return null
        val magic = readBytes(raf, makerOff, minOf(12, makerLen.toInt())) ?: return null
        val headerSkip = when {
            startsWithAscii(magic, "OLYMPUS\u0000") -> 12L
            startsWithAscii(magic, "OLYMP") -> 8L
            else -> return null
        }
        val baseIfd = makerOff + headerSkip
        if (baseIfd + 2L > fileLen) return null
        raf.seek(baseIfd)
        val count = readUInt16(raf, le)
        if (count <= 0 || count > 256 || baseIfd + 2L + count * 12L > fileLen) return null

        var csIfdOff = -1L
        var thumbOff = -1L
        var thumbLen = -1L
        for (i in 0 until count) {
            raf.seek(baseIfd + 2L + i * 12L)
            val tag = readUInt16(raf, le)
            val type = readUInt16(raf, le)
            val cnt = readUInt32(raf, le)
            val valOrOff = readUInt32(raf, le)
            val pos = baseIfd + 2L + i * 12L + 8L
            when (tag) {
                0x0100 -> if (cnt in MIN_PREVIEW_BYTES..MAX_PREVIEW_BYTES) {
                    val off = if (headerSkip == 12L) makerOff + valOrOff else valOrOff
                    if (isValidCandidate(raf, fileLen, off, cnt)) {
                        thumbOff = off; thumbLen = cnt
                    }
                }

                0x2020 -> {
                    val rawOff = readScalarLong(raf, fileLen, le, type, cnt, valOrOff, pos) ?: -1L
                    csIfdOff = if (headerSkip == 12L && rawOff > 0L) makerOff + rawOff else rawOff
                }
            }
        }

        if (csIfdOff in 8L until fileLen - 2L) {
            raf.seek(csIfdOff)
            val csCnt = readUInt16(raf, le)
            if (csCnt in 1..256 && csIfdOff + 2L + csCnt * 12L <= fileLen) {
                var pStart = -1L
                var pLen = -1L
                for (i in 0 until csCnt) {
                    raf.seek(csIfdOff + 2L + i * 12L)
                    val tag = readUInt16(raf, le)
                    val type = readUInt16(raf, le)
                    val cnt = readUInt32(raf, le)
                    val valOrOff = readUInt32(raf, le)
                    val pos = csIfdOff + 2L + i * 12L + 8L
                    when (tag) {
                        0x0101 -> pStart = readScalarLong(raf, fileLen, le, type, cnt, valOrOff, pos) ?: -1L
                        0x0102 -> pLen = readScalarLong(raf, fileLen, le, type, cnt, valOrOff, pos) ?: -1L
                    }
                }
                if (isValidCandidate(raf, fileLen, pStart, pLen)) {
                    return Candidate(pStart, pLen)
                }
            }
        }
        return if (thumbOff > 0L && thumbLen > 0L) Candidate(thumbOff, thumbLen) else null
    }

    private fun scanFallbackEmbeddedJpeg(raf: RandomAccessFile, fileLen: Long): ByteArray? {
        val scanLimit = minOf(fileLen, MAX_FALLBACK_SCAN_BYTES).toInt()
        if (scanLimit < 512) return null
        val buf = readBytes(raf, 0L, scanLimit) ?: return null
        return findLargestJpegInBuffer(buf)
    }

    // ------------------------------------------------------------ Canon .CR3 EXIF / GPS 读取

    /** 判断文件头是否为 ISO BMFF Canon CR3（`ftypcrx `）。 */
    fun isCr3File(file: File): Boolean {
        if (!file.isFile || file.length() < 16L) return false
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val head = ByteArray(12)
                raf.readFully(head)
                head[4] == 'f'.code.toByte() &&
                    head[5] == 't'.code.toByte() &&
                    head[6] == 'y'.code.toByte() &&
                    head[7] == 'p'.code.toByte() &&
                    head[8] == 'c'.code.toByte() &&
                    head[9] == 'r'.code.toByte() &&
                    head[10] == 'x'.code.toByte()
            }
        }.getOrDefault(false)
    }

    /** 读取 Canon `.CR3` 的全部拍摄时间、拍摄参数与 GPS。 */
    fun readCr3Meta(file: File, fallback: ShootingParams): ExifOps.Meta? {
        val tags = readCr3TagEntries(file) ?: return null
        val byName = tags.byName

        val rawOriginal = byName[ExifInterface.TAG_DATETIME_ORIGINAL]
            ?: byName[ExifInterface.TAG_DATETIME_DIGITIZED]
            ?: byName[ExifInterface.TAG_DATETIME]

        val time = ExifOps.parseExifDate(rawOriginal)
        val gps = parseCr3Gps(tags)

        val params = ShootingParams(
            make = byName[ExifInterface.TAG_MAKE],
            model = byName[ExifInterface.TAG_MODEL],
            lens = byName[ExifInterface.TAG_LENS_MODEL],
            software = byName[ExifInterface.TAG_SOFTWARE],
            aperture = ParamsFormat.aperture(byName[ExifInterface.TAG_F_NUMBER]),
            shutter = ParamsFormat.shutter(byName[ExifInterface.TAG_EXPOSURE_TIME]),
            iso = ParamsFormat.iso(byName[ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY]),
            focal = ParamsFormat.focal(byName[ExifInterface.TAG_FOCAL_LENGTH]),
            focal35 = ParamsFormat.focal35(byName[ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM]),
            exposureBias = ParamsFormat.exposureBias(byName[ExifInterface.TAG_EXPOSURE_BIAS_VALUE]),
            flash = ParamsFormat.flash(tags.intByName[ExifInterface.TAG_FLASH]),
            whiteBalance = ParamsFormat.whiteBalance(tags.intByName[ExifInterface.TAG_WHITE_BALANCE]),
            metering = ParamsFormat.metering(tags.intByName[ExifInterface.TAG_METERING_MODE]),
            program = ParamsFormat.program(tags.intByName[ExifInterface.TAG_EXPOSURE_PROGRAM]),
            width = tags.intByName[ExifInterface.TAG_PIXEL_X_DIMENSION] ?: 0,
            height = tags.intByName[ExifInterface.TAG_PIXEL_Y_DIMENSION] ?: 0,
            orientation = tags.intByName[ExifInterface.TAG_ORIENTATION] ?: 0,
            colorSpace = ParamsFormat.colorSpace(tags.intByName[ExifInterface.TAG_COLOR_SPACE]),
            dateOriginal = byName[ExifInterface.TAG_DATETIME_ORIGINAL],
            offsetOriginal = byName[ExifInterface.TAG_OFFSET_TIME_ORIGINAL]
                ?: byName[ExifInterface.TAG_OFFSET_TIME_DIGITIZED]
                ?: byName[ExifInterface.TAG_OFFSET_TIME],
            lat = gps?.lat,
            lon = gps?.lon,
            altitude = ParamsFormat.altitude(
                byName[ExifInterface.TAG_GPS_ALTITUDE],
                byName[ExifInterface.TAG_GPS_ALTITUDE_REF]
            ),
            gpsSource = byName[ExifInterface.TAG_GPS_PROCESSING_METHOD],
            format = fallback.format,
            fileSize = fallback.fileSize
        )

        return ExifOps.Meta(
            time = time,
            rawOriginal = rawOriginal,
            hasGps = gps != null,
            params = params
        )
    }

    /** 供 `ExifOps.readRaw` / `Diagnose` 查单个 `.CR3` 原始标签。 */
    fun readCr3Tag(file: File, tag: String): String? =
        readCr3TagEntries(file)?.byName?.get(tag)

    /** 供 `ExifOps.readGps` 读取 `.CR3` GPS 坐标与来源标记。 */
    fun readCr3Gps(file: File): Pair<GeoPoint, String?>? {
        val parsed = readCr3TagEntries(file) ?: return null
        val gp = parseCr3Gps(parsed) ?: return null
        return gp to parsed.byName[ExifInterface.TAG_GPS_PROCESSING_METHOD]
    }

    private data class Cr3ParsedTags(
        val byName: Map<String, String>,
        val intByName: Map<String, Int>,
        val gpsLatRationals: DoubleArray?,
        val gpsLonRationals: DoubleArray?
    )

    private fun readCr3TagEntries(file: File): Cr3ParsedTags? {
        if (!file.isFile || file.length() < 32L) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val fileLen = file.length()
                val byName = LinkedHashMap<String, String>(24)
                val intByName = LinkedHashMap<String, Int>(12)
                var gpsLat: DoubleArray? = null
                var gpsLon: DoubleArray? = null

                walkBoxes(raf, 0L, fileLen) { boxType, pStart, pEnd ->
                    if (boxType != "moov") return@walkBoxes
                    walkBoxes(raf, pStart, pEnd) { cType, cStart, cEnd ->
                        if (cType != "uuid" || cEnd - cStart < 16L) return@walkBoxes
                        val uuid = readBytes(raf, cStart, 16) ?: return@walkBoxes
                        if (!uuid.contentEquals(CR3_META_UUID)) return@walkBoxes

                        walkBoxes(raf, cStart + 16L, cEnd) { mType, mStart, mEnd ->
                            when (mType) {
                                "CMT1", "CMT2", "CMT4" -> {
                                    val cmt = readBoxBytesCapped(raf, mStart, mEnd) ?: return@walkBoxes
                                    val isGps = mType == "CMT4"
                                    for (entry in parseTiffIfdEntries(cmt)) {
                                        val name = tagNameFor(entry.tag, isGps) ?: continue
                                        entry.textVal?.let { byName.putIfAbsent(name, it) }
                                        entry.intVal?.let { intByName.putIfAbsent(name, it) }
                                        if (isGps && entry.tag == 0x0002 && entry.rationalArray?.size == 3) {
                                            gpsLat = entry.rationalArray
                                        }
                                        if (isGps && entry.tag == 0x0004 && entry.rationalArray?.size == 3) {
                                            gpsLon = entry.rationalArray
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (byName.isEmpty() && intByName.isEmpty()) null
                else Cr3ParsedTags(byName, intByName, gpsLat, gpsLon)
            }
        }.getOrNull()
    }

    private fun parseCr3Gps(tags: Cr3ParsedTags): GeoPoint? {
        val latArr = tags.gpsLatRationals ?: return null
        val lonArr = tags.gpsLonRationals ?: return null
        val latRef = tags.byName[ExifInterface.TAG_GPS_LATITUDE_REF]?.uppercase() ?: "N"
        val lonRef = tags.byName[ExifInterface.TAG_GPS_LONGITUDE_REF]?.uppercase() ?: "E"
        val latAbs = latArr[0] + latArr[1] / 60.0 + latArr[2] / 3600.0
        val lonAbs = lonArr[0] + lonArr[1] / 60.0 + lonArr[2] / 3600.0
        val lat = if (latRef.startsWith("S")) -latAbs else latAbs
        val lon = if (lonRef.startsWith("W")) -lonAbs else lonAbs
        return GeoPoint(lat, lon).takeIf { it.isValid }
    }

    private fun tagNameFor(tag: Int, isGps: Boolean): String? = if (isGps) {
        when (tag) {
            0x0001 -> ExifInterface.TAG_GPS_LATITUDE_REF
            0x0002 -> ExifInterface.TAG_GPS_LATITUDE
            0x0003 -> ExifInterface.TAG_GPS_LONGITUDE_REF
            0x0004 -> ExifInterface.TAG_GPS_LONGITUDE
            0x0005 -> ExifInterface.TAG_GPS_ALTITUDE_REF
            0x0006 -> ExifInterface.TAG_GPS_ALTITUDE
            0x001B -> ExifInterface.TAG_GPS_PROCESSING_METHOD
            else -> null
        }
    } else {
        when (tag) {
            0x010F -> ExifInterface.TAG_MAKE
            0x0110 -> ExifInterface.TAG_MODEL
            0x0112 -> ExifInterface.TAG_ORIENTATION
            0x0131 -> ExifInterface.TAG_SOFTWARE
            0x0132 -> ExifInterface.TAG_DATETIME
            0x829A -> ExifInterface.TAG_EXPOSURE_TIME
            0x829D -> ExifInterface.TAG_F_NUMBER
            0x8822 -> ExifInterface.TAG_EXPOSURE_PROGRAM
            0x8827 -> ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY
            0x9003 -> ExifInterface.TAG_DATETIME_ORIGINAL
            0x9004 -> ExifInterface.TAG_DATETIME_DIGITIZED
            0x9010 -> ExifInterface.TAG_OFFSET_TIME
            0x9011 -> ExifInterface.TAG_OFFSET_TIME_ORIGINAL
            0x9012 -> ExifInterface.TAG_OFFSET_TIME_DIGITIZED
            0x9204 -> ExifInterface.TAG_EXPOSURE_BIAS_VALUE
            0x9207 -> ExifInterface.TAG_METERING_MODE
            0x9209 -> ExifInterface.TAG_FLASH
            0x920A -> ExifInterface.TAG_FOCAL_LENGTH
            0xA001 -> ExifInterface.TAG_COLOR_SPACE
            0xA002 -> ExifInterface.TAG_PIXEL_X_DIMENSION
            0xA003 -> ExifInterface.TAG_PIXEL_Y_DIMENSION
            0xA403 -> ExifInterface.TAG_WHITE_BALANCE
            0xA405 -> ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM
            0xA434 -> ExifInterface.TAG_LENS_MODEL
            else -> null
        }
    }

    // ------------------------------------------------------------ 内存 TIFF IFD 解析（供 CR3 CMT* 共用）

    private data class ParsedIfdEntry(
        val tag: Int,
        val textVal: String?,
        val intVal: Int?,
        val rationalArray: DoubleArray?
    )

    private fun parseTiffIfdEntries(buf: ByteArray): List<ParsedIfdEntry> {
        if (buf.size < 10) return emptyList()
        val le = when {
            buf[0] == 'I'.code.toByte() && buf[1] == 'I'.code.toByte() && buf[2] == 0x2A.toByte() && buf[3] == 0x00.toByte() -> true
            buf[0] == 'M'.code.toByte() && buf[1] == 'M'.code.toByte() && buf[2] == 0x00.toByte() && buf[3] == 0x2A.toByte() -> false
            else -> return emptyList()
        }
        val ifdOff = u32(buf, 4, le).toInt()
        if (ifdOff < 8 || ifdOff + 2 > buf.size) return emptyList()
        val count = u16(buf, ifdOff, le)
        if (count <= 0 || ifdOff + 2 + count * 12 > buf.size) return emptyList()

        val out = ArrayList<ParsedIfdEntry>(count)
        for (i in 0 until count) {
            val base = ifdOff + 2 + i * 12
            val tag = u16(buf, base, le)
            val type = u16(buf, base + 2, le)
            val cnt = u32(buf, base + 4, le).toInt()
            val valOffRaw = u32(buf, base + 8, le)
            val typeSize = tiffTypeSize(type)
            if (cnt <= 0 || typeSize <= 0) continue
            val totalBytes = cnt.toLong() * typeSize
            val dataPos = if (totalBytes <= 4L) base + 8 else valOffRaw.toInt()
            if (dataPos < 0 || dataPos + totalBytes > buf.size) continue

            var textVal: String? = null
            var intVal: Int? = null
            var ratArray: DoubleArray? = null

            when (type) {
                2 -> { // ASCII
                    val slice = buf.copyOfRange(dataPos, dataPos + cnt)
                    val end = slice.indexOf(0).let { if (it >= 0) it else slice.size }
                    val decoded = decodeExifText(slice.copyOf(end))
                        ?: String(slice, 0, end, Charsets.UTF_8)
                    textVal = decoded.trim().takeIf { it.isNotEmpty() }
                }

                1 -> { // BYTE
                    val v = buf[dataPos].toInt() and 0xFF
                    intVal = v
                    textVal = v.toString()
                }

                3 -> { // SHORT
                    val v = u16(buf, dataPos, le)
                    intVal = v
                    textVal = v.toString()
                }

                4 -> { // LONG
                    val v = u32(buf, dataPos, le).toInt()
                    intVal = v
                    textVal = u32(buf, dataPos, le).toString()
                }

                9 -> { // SLONG
                    val v = s32(buf, dataPos, le)
                    intVal = v
                    textVal = v.toString()
                }

                5 -> { // RATIONAL
                    val arr = DoubleArray(cnt)
                    for (k in 0 until cnt) {
                        val num = u32(buf, dataPos + k * 8, le).toDouble()
                        val den = u32(buf, dataPos + k * 8 + 4, le).toDouble()
                        arr[k] = if (den == 0.0) 0.0 else num / den
                    }
                    ratArray = arr
                    if (cnt == 1) {
                        val num = u32(buf, dataPos, le)
                        val den = u32(buf, dataPos + 4, le)
                        if (den != 0L) textVal = "$num/$den"
                    }
                }

                10 -> { // SRATIONAL
                    val arr = DoubleArray(cnt)
                    for (k in 0 until cnt) {
                        val num = s32(buf, dataPos + k * 8, le).toDouble()
                        val den = s32(buf, dataPos + k * 8 + 4, le).toDouble()
                        arr[k] = if (den == 0.0) 0.0 else num / den
                    }
                    ratArray = arr
                    if (cnt == 1) {
                        val num = s32(buf, dataPos, le)
                        val den = s32(buf, dataPos + 4, le)
                        if (den != 0) textVal = "$num/$den"
                    }
                }

                7 -> if (tag == 0x001B && cnt > 8) { // GPSProcessingMethod
                    val raw = buf.copyOfRange(dataPos + 8, dataPos + cnt)
                    val end = raw.indexOf(0).let { if (it >= 0) it else raw.size }
                    textVal = String(raw, 0, end, Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
                }
            }
            out.add(ParsedIfdEntry(tag, textVal, intVal, ratArray))
        }
        return out
    }

    // ------------------------------------------------------------ JPEG / Box / 二进制底层工具

    internal fun findLargestJpegInBuffer(buf: ByteArray): ByteArray? {
        var bestStart = -1
        var bestLen = 0
        var i = 0
        while (i + 4 < buf.size) {
            if (buf[i] == 0xFF.toByte() && buf[i + 1] == 0xD8.toByte() && buf[i + 2] == 0xFF.toByte()) {
                val end = scanJpegEnd(buf, i)
                if (end > i + MIN_PREVIEW_BYTES) {
                    val len = end - i
                    if (len > bestLen && len <= MAX_PREVIEW_BYTES) {
                        bestStart = i
                        bestLen = len
                    }
                    i = end
                    continue
                }
            }
            i++
        }
        return if (bestStart >= 0) buf.copyOfRange(bestStart, bestStart + bestLen) else null
    }

    private fun extractJpegSlice(buf: ByteArray): ByteArray? {
        val searchLimit = minOf(buf.size - 4, 64)
        for (i in 0..searchLimit) {
            if (buf[i] == 0xFF.toByte() && buf[i + 1] == 0xD8.toByte() && buf[i + 2] == 0xFF.toByte()) {
                val end = scanJpegEnd(buf, i)
                return if (end > i + MIN_PREVIEW_BYTES) buf.copyOfRange(i, end)
                else buf.copyOfRange(i, buf.size)
            }
        }
        return null
    }

    /** 按 JPEG 段头推进至 SOS 后扫描 EOI（0xFF 0xD9），找不到则回退到最后一个 0xFF 0xD9。 */
    private fun scanJpegEnd(buf: ByteArray, start: Int): Int {
        var pos = start + 2
        while (pos + 2 <= buf.size) {
            if (buf[pos] != 0xFF.toByte()) {
                pos++
                continue
            }
            while (pos < buf.size && buf[pos] == 0xFF.toByte()) pos++
            if (pos >= buf.size) return -1
            val marker = buf[pos].toInt() and 0xFF
            pos++
            if (marker == 0xD9) return pos
            if (marker == 0x00 || marker == 0x01 || marker in 0xD0..0xD8) continue
            if (marker == 0xDA) {
                // 跳过 SOS 头后扫描熵编码流结束的 EOI
                if (pos + 2 > buf.size) return -1
                val sosLen = ((buf[pos].toInt() and 0xFF) shl 8) or (buf[pos + 1].toInt() and 0xFF)
                pos += sosLen
                while (pos + 1 < buf.size) {
                    if (buf[pos] == 0xFF.toByte()) {
                        val next = buf[pos + 1].toInt() and 0xFF
                        if (next == 0xD9) return pos + 2
                        if (next != 0x00 && next !in 0xD0..0xD7 && next != 0xFF) {
                            // 若出现其它段标记，退回一层继续
                        }
                    }
                    pos++
                }
                return -1
            }
            if (pos + 2 > buf.size) return -1
            val segLen = ((buf[pos].toInt() and 0xFF) shl 8) or (buf[pos + 1].toInt() and 0xFF)
            if (segLen < 2) return -1
            pos += segLen
        }
        return -1
    }

    private data class TiffHeader(val littleEndian: Boolean, val ifd0Offset: Long, val isOrf: Boolean)

    private fun parseTiffHeader(head: ByteArray): TiffHeader? {
        if (head.size < 8) return null
        fun b(i: Int) = head[i].toInt() and 0xFF
        val le: Boolean
        val isOrf: Boolean
        when {
            b(0) == 0x49 && b(1) == 0x49 && b(2) == 0x2A && b(3) == 0x00 -> { le = true; isOrf = false }
            b(0) == 0x4D && b(1) == 0x4D && b(2) == 0x00 && b(3) == 0x2A -> { le = false; isOrf = false }
            b(0) == 0x49 && b(1) == 0x49 && b(2) == 0x55 && b(3) == 0x00 -> { le = true; isOrf = false } // RW2
            b(0) == 0x49 && b(1) == 0x49 && b(2) == 0x52 && (b(3) == 0x4F || b(3) == 0x53) -> { le = true; isOrf = true } // ORF LE
            b(0) == 0x4D && b(1) == 0x4D && b(2) == 0x4F && b(3) == 0x52 -> { le = false; isOrf = true } // ORF BE
            else -> return null
        }
        val ifd0 = u32(head, 4, le)
        if (ifd0 < 8L) return null
        return TiffHeader(le, ifd0, isOrf)
    }

    private inline fun walkBoxes(
        raf: RandomAccessFile,
        start: Long,
        end: Long,
        onBox: (type: String, payloadStart: Long, payloadEnd: Long) -> Unit
    ) {
        var pos = start
        val hdr = ByteArray(8)
        while (pos + 8L <= end) {
            raf.seek(pos)
            raf.readFully(hdr)
            var size = u32(hdr, 0, littleEndian = false)
            val type = String(hdr, 4, 4, Charsets.US_ASCII)
            var headerLen = 8L
            if (size == 1L) {
                if (pos + 16L > end) break
                size = raf.readLong()
                headerLen = 16L
            } else if (size == 0L) {
                size = end - pos
            }
            if (size < headerLen || pos + size > end) break
            onBox(type, pos + headerLen, pos + size)
            pos += size
        }
    }

    private fun readBoxBytesCapped(raf: RandomAccessFile, start: Long, end: Long): ByteArray? {
        val len = end - start
        if (len <= 0L || len > MAX_HEADER_BOX_BYTES) return null
        return readBytes(raf, start, len.toInt())
    }

    private fun isValidCandidate(raf: RandomAccessFile, fileLen: Long, off: Long, len: Long): Boolean {
        if (off <= 0L || len < MIN_PREVIEW_BYTES || len > MAX_PREVIEW_BYTES || off + len > fileLen) return false
        raf.seek(off)
        val b0 = raf.read()
        val b1 = raf.read()
        return b0 == 0xFF && b1 == 0xD8
    }

    private fun readBytes(raf: RandomAccessFile, offset: Long, length: Int): ByteArray? {
        if (offset < 0L || length <= 0 || length > MAX_PREVIEW_BYTES) return null
        val out = ByteArray(length)
        raf.seek(offset)
        raf.readFully(out)
        return out
    }

    private fun readScalarInt(
        raf: RandomAccessFile,
        le: Boolean,
        type: Int,
        count: Long,
        valOrOff: Long,
        valOffPos: Long
    ): Int? {
        if (count != 1L) return null
        return if (type == 3) {
            raf.seek(valOffPos)
            readUInt16(raf, le)
        } else if (type == 4) {
            valOrOff.toInt()
        } else null
    }

    private fun readScalarLong(
        raf: RandomAccessFile,
        fileLen: Long,
        le: Boolean,
        type: Int,
        count: Long,
        valOrOff: Long,
        valOffPos: Long
    ): Long? {
        if (count != 1L) return null
        return when (type) {
            3 -> {
                raf.seek(valOffPos)
                readUInt16(raf, le).toLong()
            }
            4 -> if (valOrOff < fileLen) valOrOff else null
            else -> null
        }
    }

    private fun readUInt32Array(
        raf: RandomAccessFile,
        fileLen: Long,
        le: Boolean,
        type: Int,
        count: Long,
        valOrOff: Long,
        valOffPos: Long,
        max: Int
    ): List<Long> {
        if ((type != 4 && type != 13) || count <= 0L) return emptyList()
        val n = minOf(count.toInt(), max)
        if (count == 1L) return listOf(valOrOff)
        if (valOrOff <= 0L || valOrOff + n * 4L > fileLen) return emptyList()
        val out = ArrayList<Long>(n)
        raf.seek(valOrOff)
        repeat(n) { out.add(readUInt32(raf, le)) }
        return out
    }

    private fun tiffTypeSize(type: Int): Int = when (type) {
        1, 2, 6, 7 -> 1
        3, 8 -> 2
        4, 9, 11 -> 4
        5, 10, 12 -> 8
        else -> 0
    }

    private fun readUInt16(raf: RandomAccessFile, le: Boolean): Int {
        val b0 = raf.readUnsignedByte()
        val b1 = raf.readUnsignedByte()
        return if (le) (b0 or (b1 shl 8)) else ((b0 shl 8) or b1)
    }

    private fun readUInt32(raf: RandomAccessFile, le: Boolean): Long {
        val b0 = raf.readUnsignedByte().toLong()
        val b1 = raf.readUnsignedByte().toLong()
        val b2 = raf.readUnsignedByte().toLong()
        val b3 = raf.readUnsignedByte().toLong()
        return if (le) (b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24))
        else ((b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3)
    }

    private fun readUInt32Be(raf: RandomAccessFile): Long = readUInt32(raf, le = false)

    private fun u16(buf: ByteArray, off: Int, le: Boolean): Int {
        val b0 = buf[off].toInt() and 0xFF
        val b1 = buf[off + 1].toInt() and 0xFF
        return if (le) (b0 or (b1 shl 8)) else ((b0 shl 8) or b1)
    }

    private fun u32(buf: ByteArray, off: Int, littleEndian: Boolean): Long {
        val b0 = buf[off].toLong() and 0xFFL
        val b1 = buf[off + 1].toLong() and 0xFFL
        val b2 = buf[off + 2].toLong() and 0xFFL
        val b3 = buf[off + 3].toLong() and 0xFFL
        return if (littleEndian) (b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24))
        else ((b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3)
    }

    private fun s32(buf: ByteArray, off: Int, le: Boolean): Int =
        u32(buf, off, le).toInt()

    private fun startsWithAscii(buf: ByteArray, prefix: String): Boolean {
        if (buf.size < prefix.length) return false
        return prefix.indices.all { buf[it] == prefix[it].code.toByte() }
    }
}
