package com.alpher.lumigallery.media

import androidx.exifinterface.media.ExifInterface
import com.alpher.lumigallery.backup.PtBackup
import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.model.ParamsFormat
import com.alpher.lumigallery.model.ShootingParams
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * EXIF 读写：时间字段 + 拍摄参数。
 *
 * 时间的关键点（少一个字段就等于没改）：
 *  - DateTimeOriginal / DateTimeDigitized / DateTime 三个都要写，不同 ROM 读的不是同一个；
 *  - OffsetTimeOriginal 必须写，否则系统无法把本地时间换算成 epoch，DATE_TAKEN 会不可靠。
 */
object ExifOps {

    private val EXIF_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    private val EXIF_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd")

    /** 老字段名，常量已废弃但数据仍在，用字面量避免编译告警 */
    private const val ATTR_ISO_SPEED = "ISOSpeedRatings"

    data class Meta(
        val time: LocalDateTime?,
        val rawOriginal: String?,
        val hasGps: Boolean,
        val params: ShootingParams
    )

    /** 读取时间 + 全部拍摄参数；任何异常都退化成「没有 EXIF」，不影响扫描流程 */
    fun read(path: String): Meta {
        val file = java.io.File(path)
        val fallback = ShootingParams(
            format = file.extension.lowercase(),
            fileSize = file.length()
        )
        return try {
            val e = ExifInterface(path)
            val raw = e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: e.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
                ?: e.getAttribute(ExifInterface.TAG_DATETIME)
            val params = readParams(e, fallback)
            if (raw == null && params.make == null && com.alpher.lumigallery.file.MediaExt.isRaw(fallback.format)) {
                RawMediaReader.readCr3Meta(file, fallback)
                    ?.let { return it }
            }
            Meta(
                time = parse(raw),
                rawOriginal = raw,
                hasGps = hasGps(e),
                params = params
            )
        } catch (_: Throwable) {
            if (com.alpher.lumigallery.file.MediaExt.isRaw(fallback.format)) {
                RawMediaReader.readCr3Meta(file, fallback)?.let { return it }
            }
            Meta(null, null, false, fallback)
        }
    }

    private fun readParams(e: ExifInterface, fallback: ShootingParams): ShootingParams {
        fun attr(tag: String): String? =
            runCatching { e.getAttribute(tag)?.trim()?.takeIf { it.isNotEmpty() } }.getOrNull()

        /**
         * 读"规范上是 ASCII"的文本标签（Make / Model / 镜头 / 软件）。
         *
         * 不少机型把 UTF-8（甚至 GBK）字节直接写进这些 ASCII 标签，ExifInterface 按 ASCII
         * 解码时每个非 ASCII 字节都变成 '?' —— 界面上就是"设备名里一串问号"。
         * 一旦发现 '?'，回读原始字节，按 UTF-8 → GB18030 严格重解一次。
         */
        fun textAttr(tag: String): String? {
            val plain = attr(tag)
            if (plain == null || '?' !in plain) return plain
            val raw = runCatching { e.getAttributeBytes(tag) }.getOrNull()
            return decodeExifText(raw) ?: plain
        }

        fun intAttr(tag: String): Int? =
            runCatching { e.getAttributeInt(tag, Int.MIN_VALUE) }
                .getOrNull()
                ?.takeIf { it != Int.MIN_VALUE }

        val latLong = runCatching { e.latLong }.getOrNull()

        return ShootingParams(
            make = textAttr(ExifInterface.TAG_MAKE),
            model = textAttr(ExifInterface.TAG_MODEL),
            lens = textAttr(ExifInterface.TAG_LENS_MODEL),
            software = textAttr(ExifInterface.TAG_SOFTWARE),
            aperture = ParamsFormat.aperture(attr(ExifInterface.TAG_F_NUMBER)),
            shutter = ParamsFormat.shutter(attr(ExifInterface.TAG_EXPOSURE_TIME)),
            iso = ParamsFormat.iso(
                attr(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY) ?: attr(ATTR_ISO_SPEED)
            ),
            focal = ParamsFormat.focal(attr(ExifInterface.TAG_FOCAL_LENGTH)),
            focal35 = ParamsFormat.focal35(attr(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM)),
            exposureBias = ParamsFormat.exposureBias(attr(ExifInterface.TAG_EXPOSURE_BIAS_VALUE)),
            flash = ParamsFormat.flash(intAttr(ExifInterface.TAG_FLASH)),
            whiteBalance = ParamsFormat.whiteBalance(intAttr(ExifInterface.TAG_WHITE_BALANCE)),
            metering = ParamsFormat.metering(intAttr(ExifInterface.TAG_METERING_MODE)),
            program = ParamsFormat.program(intAttr(ExifInterface.TAG_EXPOSURE_PROGRAM)),
            width = intAttr(ExifInterface.TAG_PIXEL_X_DIMENSION) ?: intAttr(ExifInterface.TAG_IMAGE_WIDTH) ?: 0,
            height = intAttr(ExifInterface.TAG_PIXEL_Y_DIMENSION) ?: intAttr(ExifInterface.TAG_IMAGE_LENGTH) ?: 0,
            orientation = intAttr(ExifInterface.TAG_ORIENTATION) ?: 0,
            colorSpace = ParamsFormat.colorSpace(intAttr(ExifInterface.TAG_COLOR_SPACE)),
            dateOriginal = attr(ExifInterface.TAG_DATETIME_ORIGINAL),
            offsetOriginal = attr(ExifInterface.TAG_OFFSET_TIME_ORIGINAL)
                ?: attr(ExifInterface.TAG_OFFSET_TIME_DIGITIZED)
                ?: attr(ExifInterface.TAG_OFFSET_TIME),
            lat = latLong?.takeIf { it.size >= 2 }?.get(0)?.toDouble(),
            lon = latLong?.takeIf { it.size >= 2 }?.get(1)?.toDouble(),
            altitude = ParamsFormat.altitude(
                attr(ExifInterface.TAG_GPS_ALTITUDE),
                attr(ExifInterface.TAG_GPS_ALTITUDE_REF)
            ),
            gpsSource = attr(ExifInterface.TAG_GPS_PROCESSING_METHOD),
            format = fallback.format,
            fileSize = fallback.fileSize
        )
    }

    /**
     * 写入时间（可选 GPS）。
     *
     * **写完必须回读**：`saveAttributes()` 不抛异常 ≠ 真的落了盘。
     * 只读容器、双 APP1 段、非标准 APP 段、HEIF 原地改写失败这几种情况，
     * 库会「成功地什么都没做」，上层如果只看有没有异常就会报「成功」，
     * 而相册依旧显示旧时间 —— 这种假成功比直接报错更难查。
     *
     * @return Result.failure 表示没写进去（异常或回读不一致）
     */
    /**
     * @param backup 非 null 时把这段串写进 `UserComment`（见 [PtBackup]）。
     *               和本次修改**共用一次 saveAttributes()**，不额外多写一遍文件。
     */
    fun write(
        path: String,
        dt: LocalDateTime,
        gps: Pair<Double, Double>?,
        backup: String? = null
    ): Result<Unit> {
        return runCatching {
            val e = ExifInterface(path)
            val s = dt.format(EXIF_FMT)
            val off = offsetString(dt)

            e.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, s)
            e.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, s)
            e.setAttribute(ExifInterface.TAG_DATETIME, s)
            e.setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, off)
            e.setAttribute(ExifInterface.TAG_OFFSET_TIME_DIGITIZED, off)
            e.setAttribute(ExifInterface.TAG_OFFSET_TIME, off)

            if (gps != null) {
                e.setLatLong(gps.first, gps.second)
                e.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, "GPS")
            }
            if (backup != null) e.setAttribute(ExifInterface.TAG_USER_COMMENT, backup)

            e.saveAttributes()

            // 重新开一个句柄读，确认值真的在文件里
            val got = readRaw(path, ExifInterface.TAG_DATETIME_ORIGINAL)
            if (got != s) {
                throw java.io.IOException(
                    "EXIF 写入未生效：回读 DateTimeOriginal=${got ?: "空"}，期望 $s"
                )
            }
            if (backup != null) {
                verifyUserComment(path, expectedPayload = backup, dropped = false, label = "元数据备份写入")
            }
        }
    }

    /**
     * 按 tag 逐个写拍摄时间 —— 恢复 v2/v3 备份用。
     *
     * 和 [write] 的差别：那个把三个字段写成同一个值（用户设时间时的语义），
     * 这个保留三个字段各自的差异；传 null 的 tag 直接删掉，因为原图本来就没有。
     *
     * @param offsets 备份里记下的原始时区串（`+08:00`），顺序同三个 tag。
     *                整组为 null = 这份备份没记（v2 及更早），按手机当前时区重算；
     *                给了整组但某个元素为 null，表示原图那个 tag 本来就没有偏移，删掉。
     */
    fun writeTimes(
        path: String,
        original: LocalDateTime?,
        digitized: LocalDateTime?,
        dateTime: LocalDateTime?,
        offsets: Triple<String?, String?, String?>? = null
    ): Result<Unit> = runCatching {
        val e = ExifInterface(path)
        val useStored = offsets != null
        fun put(tag: String, offsetTag: String, dt: LocalDateTime?, stored: String?) {
            if (dt == null) {
                e.setAttribute(tag, null)
                e.setAttribute(offsetTag, null)
                return
            }
            e.setAttribute(tag, dt.format(EXIF_FMT))
            val off = if (useStored) stored else offsetString(dt)
            e.setAttribute(offsetTag, off)
        }
        put(
            ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            original, offsets?.first
        )
        put(
            ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            digitized, offsets?.second
        )
        put(
            ExifInterface.TAG_DATETIME, ExifInterface.TAG_OFFSET_TIME,
            dateTime, offsets?.third
        )
        e.saveAttributes()

        // 回读三个字段：saveAttributes() 成功 ≠ 真的落盘
        val wants = listOf(
            ExifInterface.TAG_DATETIME_ORIGINAL to original,
            ExifInterface.TAG_DATETIME_DIGITIZED to digitized,
            ExifInterface.TAG_DATETIME to dateTime
        )
        val bad = wants.firstOrNull { (tag, want) ->
            readRaw(path, tag) != want?.format(EXIF_FMT)
        }
        if (bad != null) {
            throw java.io.IOException(
                "时间没写回去：${bad.first} 期望 ${bad.second ?: "空"}，实际 ${readRaw(path, bad.first) ?: "空"}"
            )
        }
    }

    /**
     * 把三个时间字段（以及时区偏移）清空 —— 恢复备份时用。
     *
     * 原图本来就没有拍摄时间（截图、录音、下载图）时，用户填过之后要能回到「没有」，
     * 而不是留在写进去的那个值上。清完同样回读确认。
     */
    fun clearTimes(path: String): Result<Unit> = runCatching {
        val e = ExifInterface(path)
        listOf(
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
            ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
            ExifInterface.TAG_OFFSET_TIME
        ).forEach { e.setAttribute(it, null) }
        e.saveAttributes()
        listOf(
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_DATETIME
        ).forEach { tag ->
            val got = readRaw(path, tag)
            if (got != null) throw java.io.IOException("拍摄时间没清掉：$tag 回读仍是 $got")
        }
    }

    /** 只读某个 tag 的原始字符串；读不到返回 null（不抛异常） */
    fun readRaw(path: String, tag: String): String? {
        val direct = runCatching { ExifInterface(path).getAttribute(tag) }.getOrNull()
        if (direct != null) return direct
        val f = java.io.File(path)
        return if (com.alpher.lumigallery.file.MediaExt.isRaw(f.extension)) {
            RawMediaReader.readCr3Tag(f, tag)
        } else null
    }

    /**
     * 只写坐标，**一个时间字段都不碰**。
     *
     * 和 [write] 分开是有意的：批量补位置时，那些照片的拍摄时间是对的，
     * 走 [write] 会把三个时间字段连带改写一遍（还顺手盖掉原来的时区），
     * 等于为了补坐标去动一堆本来没问题的数据。
     *
     * 来源标记写进 `GPSProcessingMethod`：这个字段的语义本来就是「这个坐标是怎么来的」
     * （标准取值是 GPS / NETWORK / CELLID），装 `INFERRED_STAY` 之类完全契合，
     * 而且它是 GPS IFD 里的 ASCII 字段，不会有 UserComment 那种字符集前缀的编码坑。
     * 事后想区分「原图坐标」和「我推断的」，读这一个字段就够。
     *
     * @param marker 来源标记，见 [GpsCluster.Source.tag]
     */
    /**
     * @param altitude 原图的相机海拔。只有「恢复备份」会传 —— 推断出来的坐标没有海拔，
     *                 普通补位置不能凭空造一个。不传就不碰这个字段。
     */
    fun writeGps(
        path: String,
        geo: GeoPoint,
        marker: String,
        backup: String? = null,
        altitude: Double? = null,
        /** 恢复完原始数据后把备份本身删掉，和这次写入共用一次 saveAttributes() */
        dropBackup: Boolean = false
    ): Result<Unit> = runCatching {
        val e = ExifInterface(path)
        e.setLatLong(geo.lat, geo.lon)
        e.setAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD, marker)
        e.setAttribute(ExifInterface.TAG_GPS_MAP_DATUM, "WGS-84")
        // setAltitude 会连 ALTITUDE_REF（海平面以上/以下）一起写，别只写数值；
        // 未传海拔（手动/推断二维位置）时移除旧海拔，避免把上一地点的海拔串挂到新坐标上
        if (altitude != null && !altitude.isNaN()) {
            e.setAltitude(altitude)
        } else {
            e.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, null)
            e.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, null)
        }
        if (backup != null) e.setAttribute(ExifInterface.TAG_USER_COMMENT, backup)
        if (dropBackup) e.setAttribute(ExifInterface.TAG_USER_COMMENT, null)
        e.saveAttributes()

        // 回读：`saveAttributes()` 不抛异常 ≠ 真的落了盘（HEIC、只读 APP 段都会静默失败）
        val got = runCatching { ExifInterface(path).latLong }.getOrNull()
        if (got == null || got.size < 2) {
            throw java.io.IOException("GPS 没写进去：回读不到坐标（该格式可能不支持写入）")
        }
        val back = GeoPoint(got[0], got[1])
        if (!back.isValid) {
            throw java.io.IOException("GPS 没写进去：回读得到 ${back.lat}, ${back.lon}")
        }
        // 1 米容差：不同实现存分秒时的舍入不同，但绝不会差出几百米
        if (Geo.distanceMeters(back, geo) > 1.0) {
            throw java.io.IOException(
                "GPS 写入与预期不符：回读 ${Geo.format(back)}，期望 ${Geo.format(geo)}"
            )
        }
        if (backup != null || dropBackup) {
            verifyUserComment(
                path = path,
                expectedPayload = if (dropBackup) null else backup,
                dropped = dropBackup,
                label = "元数据备份写入"
            )
        }
    }

    /**
     * 清掉坐标，让这张照片回到「没有位置」。
     *
     * 只该用在**我们自己写进去的**位置上（推断 / 手动）。原图坐标是相机记录的事实，
     * 删了就再也找不回来 —— 这一层判断放在调用方，这里只负责把活干完。
     *
     * 三个 IFD 里的 GPS 字段逐一删除，而不是写 `0,0`：`(0,0)` 会被当成
     * 「几内亚湾的一个点」，是个比没有位置更糟的状态（见 Geo.isValid 的判断）。
     *
     * 和 [writeGps] 一样要回读 —— `saveAttributes()` 不抛异常 ≠ 真的删掉了。
     */
    fun clearGps(
        path: String,
        backup: String? = null,
        dropBackup: Boolean = false
    ): Result<Unit> = runCatching {
        val e = ExifInterface(path)
        listOf(
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_GPS_MAP_DATUM,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_VERSION_ID
        ).forEach { e.setAttribute(it, null) }
        if (backup != null) e.setAttribute(ExifInterface.TAG_USER_COMMENT, backup)
        if (dropBackup) e.setAttribute(ExifInterface.TAG_USER_COMMENT, null)
        e.saveAttributes()

        val got = runCatching { ExifInterface(path).latLong }.getOrNull()
        if (got != null && got.size >= 2) {
            throw java.io.IOException(
                "坐标没清掉：回读仍是 ${Geo.format(GeoPoint(got[0], got[1]))}"
            )
        }
        val markerLeft = readRaw(path, ExifInterface.TAG_GPS_PROCESSING_METHOD)
        if (!markerLeft.isNullOrBlank()) {
            throw java.io.IOException("位置来源标记没清掉：回读仍是 $markerLeft")
        }
        if (backup != null || dropBackup) {
            verifyUserComment(
                path = path,
                expectedPayload = if (dropBackup) null else backup,
                dropped = dropBackup,
                label = "元数据备份更新"
            )
        }
    }

    /**
     * 仅把原始数据备份写进 `UserComment`（不改动拍摄时间与坐标），
     * 供只修改文件修改时间、不走 [write] / [writeGps] 的场景使用。
     */
    fun writeBackupComment(path: String, backup: String): Result<Unit> = runCatching {
        val e = ExifInterface(path)
        e.setAttribute(ExifInterface.TAG_USER_COMMENT, backup)
        e.saveAttributes()
        verifyUserComment(path, expectedPayload = backup, dropped = false, label = "元数据备份写入")
    }

    /**
     * 更新 `UserComment` 载体（供内嵌评论增删使用；若原图含元数据备份会通过 [payload] 一并保留）。
     */
    fun writeRawUserComment(path: String, payload: String?): Result<Unit> = runCatching {
        val e = ExifInterface(path)
        e.setAttribute(ExifInterface.TAG_USER_COMMENT, payload)
        e.saveAttributes()
        verifyUserComment(
            path = path,
            expectedPayload = payload,
            dropped = payload == null,
            label = "评论"
        )
    }

    /** 回读并校验 `UserComment` 中 `PTF1:` 备份与内嵌评论确实按预期落盘或清除 */
    private fun verifyUserComment(
        path: String,
        expectedPayload: String?,
        dropped: Boolean,
        label: String
    ) {
        val got = readRaw(path, ExifInterface.TAG_USER_COMMENT)
        if (dropped || expectedPayload == null) {
            if (PtBackup.decode(got) != null || PtBackup.decodeComments(got).isNotEmpty()) {
                throw java.io.IOException("${label}清除未生效")
            }
            return
        }
        val expectedComments = PtBackup.decodeComments(expectedPayload)
        if (PtBackup.decodeComments(got) != expectedComments) {
            throw java.io.IOException("${label}未生效")
        }
        val expectedBackup = PtBackup.decode(expectedPayload)
        if (expectedBackup != null) {
            val actualBackup = PtBackup.decode(got)
                ?: throw java.io.IOException("${label}未生效")
            if (actualBackup != expectedBackup) {
                throw java.io.IOException("${label}内容回读不一致")
            }
        } else if (PtBackup.decode(got) != null) {
            throw java.io.IOException("${label}未清除原备份")
        }
    }

    /** 读坐标；顺带把来源标记带出来（原图是 `GPS`，推断的是 `INFERRED_*`） */
    fun readGps(path: String): Pair<GeoPoint, String?>? {
        val fromExif = runCatching {
            val e = ExifInterface(path)
            val ll = e.latLong ?: return@runCatching null
            if (ll.size < 2) return@runCatching null
            val p = GeoPoint(ll[0], ll[1])
            if (!p.isValid) return@runCatching null
            p to e.getAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD)
        }.getOrNull()
        if (fromExif != null) return fromExif
        val f = java.io.File(path)
        return if (com.alpher.lumigallery.file.MediaExt.isRaw(f.extension)) {
            RawMediaReader.readCr3Gps(f)
        } else null
    }

    /** 只取拍摄时间，不解析拍摄参数 —— 批量回读时用它，比 read() 轻得多 */
    fun readTime(path: String): LocalDateTime? =
        parse(readRaw(path, ExifInterface.TAG_DATETIME_ORIGINAL))

    private fun hasGps(e: ExifInterface): Boolean {
        return try {
            val lat = e.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
            val lon = e.getAttribute(ExifInterface.TAG_GPS_LONGITUDE)
            !lat.isNullOrBlank() && !lon.isNullOrBlank()
        } catch (_: Throwable) {
            false
        }
    }

    /** 给 [PtBackup] 用：一份 EXIF 只开一次，别为了取时间再解析一遍整个 APP1 */
    internal fun parseExifDate(raw: String?): LocalDateTime? = parse(raw)

    private fun parse(raw: String?): LocalDateTime? {
        val t = raw?.trim().orEmpty()
        if (t.isEmpty()) return null
        try {
            return LocalDateTime.parse(t, EXIF_FMT)
        } catch (_: Exception) {
        }
        try {
            return java.time.LocalDate.parse(t, EXIF_DATE_FMT).atStartOfDay()
        } catch (_: Exception) {
        }
        return null
    }

    /** 生成 EXIF 时区串，如 +08:00 */
    fun offsetString(dt: LocalDateTime): String {
        val off = ZoneId.systemDefault().rules.getOffset(dt)
        val totalMinutes = off.totalSeconds / 60
        val sign = if (totalMinutes >= 0) "+" else "-"
        val m = abs(totalMinutes)
        return String.format("%s%02d:%02d", sign, m / 60, m % 60)
    }
}

/**
 * 把 EXIF 文本标签的**原始字节**解码成字符串。
 *
 * EXIF 规范里 Make / Model 是 ASCII，但有的机型直接塞 UTF-8 或 GBK 字节。
 * 先用严格 UTF-8 试（解不出就是非法序列，直接放弃），再用 GB18030 兜一次
 * —— GB18030 对单字节几乎来者不拒，所以只在结果里出现非 ASCII 字符时才认。
 * 尾部补的 NUL / 空格（TIFF 对齐填充）一并剥掉。
 */
internal fun decodeExifText(raw: ByteArray?): String? {
    if (raw == null || raw.isEmpty()) return null
    var end = raw.size
    while (end > 0 && (raw[end - 1] == 0.toByte() || raw[end - 1] == ' '.code.toByte())) end--
    if (end == 0) return null
    val bytes = raw.copyOf(end)
    decodeStrict(bytes, Charsets.UTF_8)?.let { return it }
    return decodeStrict(bytes, Charset.forName("GB18030"))?.takeIf { s -> s.any { it.code > 0x7F } }
}

/** 严格解码：遇到非法/无法映射的字节返回 null，绝不拿 '?' 顶上 */
private fun decodeStrict(bytes: ByteArray, charset: Charset): String? = runCatching {
    charset.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes))
        .toString()
}.getOrNull()?.trim()?.removePrefix("\uFEFF")?.trim()?.takeIf { it.isNotEmpty() }
