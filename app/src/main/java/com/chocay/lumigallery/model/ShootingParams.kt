package com.chocay.lumigallery.model

import com.chocay.lumigallery.file.formatDuration
import com.chocay.lumigallery.location.GpsCluster
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs

/**
 * 一张照片的拍摄参数（EXIF 里除时间以外的部分）。
 *
 * 全部存成「已经格式化好的字符串」而不是原始数值，原因：
 * EXIF 的数值字段格式五花八门（`"0.008"` / `"1/120"` / `"83/10"` / `"0/10"`），
 * 格式化必须在读取时一次做完，否则每个界面各写一套，显示会不一致。
 */
data class ShootingParams(
    // 器材
    val make: String? = null,
    val model: String? = null,
    val lens: String? = null,
    val software: String? = null,
    // 曝光
    val aperture: String? = null,
    val shutter: String? = null,
    val iso: String? = null,
    val focal: String? = null,
    val focal35: String? = null,
    val exposureBias: String? = null,
    val flash: String? = null,
    val whiteBalance: String? = null,
    val metering: String? = null,
    val program: String? = null,
    // 图像
    val width: Int = 0,
    val height: Int = 0,
    val orientation: Int = 0,
    val colorSpace: String? = null,
    // 时间原始串（拍摄时区也在这里，用户可能想看原值）
    val dateOriginal: String? = null,
    val offsetOriginal: String? = null,
    // 位置
    val lat: Double? = null,
    val lon: Double? = null,
    val altitude: String? = null,
    /** EXIF 的 GPSProcessingMethod：原图一般是 `GPS`，我们推断出来的写成 `INFERRED_*` */
    val gpsSource: String? = null,
    // 文件
    val format: String = "",
    val fileSize: Long = 0L,
    /** 视频时长（毫秒），照片为 0 */
    val durationMs: Long = 0L
) {
    val hasCamera: Boolean get() = !make.isNullOrBlank() || !model.isNullOrBlank()
    val hasExposure: Boolean get() = aperture != null || shutter != null || iso != null
    val hasGps: Boolean get() = lat != null && lon != null

    /**
     * 坐标是推断出来的吗 —— 详情页要标出来。
     *
     * 只有推断的才返回文案，原图（`GPS` / `NETWORK`）返回 null 不显示：
     * 绝大多数照片都是原图坐标，每张都写一句「原图」反而是噪音。
     */
    val gpsSourceLabel: String?
        get() {
            val m = markerOf(gpsSource) ?: return null
            // 精简到「一眼能读」的程度：不再挂"推断 · "这类前缀 ——
            // 卡片上这一格本来就有「来源」这个标签，前缀只是重复。
            return when {
                m.contains("INFERRED_STAY") -> "停留簇共享"
                // 低置信的必须先判，否则会被上面的 INTERP / EDGE 前缀吃掉
                m.contains("INFERRED_INTERP_LOW") -> "移动段插值（低置信）"
                m.contains("INFERRED_INTERP") -> "移动段插值"
                m.contains("INFERRED_EDGE_LOW") -> "单侧外推（低置信）"
                m.contains("INFERRED_EDGE") -> "单侧外推"
                m.contains("INFERRED") -> "推算"
                // 手动设的也算「不是原图坐标」，所以「非原图位置」筛选能一并捞出来
                m.contains("MANUAL_PICK") -> "手动选点"
                m.contains("MANUAL_INPUT") -> "输入坐标"
                m.contains("MANUAL") -> "手动设置"
                else -> null
            }
        }

    /**
     * 详情页位置卡片「来源」一格的实际展示文案：
     * - 本应用写入的 `INFERRED_*` / `MANUAL_*` 显示中文说明；
     * - 相机原生的 `GPSProcessingMethod`（如 `GPS`、`NETWORK`、`CELLID` 等）只要剥离字符集前缀后非空就全部大写原样展示；
     * - 为空（null / 空白 / 仅控制字符）则返回 null（不渲染「来源」一格）。
     */
    val gpsDisplaySourceLabel: String?
        get() = gpsSourceLabel ?: markerOf(gpsSource)

    /**
     * 这个坐标是**推算出来的**吗（相对「手动选点」而言）。
     *
     * 位置选点页只有一个入口，但来源有两种：
     * - 用户没动指针、直接用算法落点 → 写 `INFERRED_*`，算推断；
     * - 用户自己点地图 / 拖了针 → 写 `MANUAL_PICK`，才算手动。
     *
     * 判据只看标记本身，不看界面：清位置时要按这两类分开勾选。
     */
    val gpsIsInferred: Boolean
        get() = markerOf(gpsSource)?.contains("INFERRED") == true

    /** 手动选点 / 手动输入的坐标（本 app 写的，但坐标是人给的） */
    val gpsIsManual: Boolean
        get() = markerOf(gpsSource)?.contains("MANUAL") == true

    /**
     * 推断时一起写进去的误差半径（米）。
     *
     * 写进 `GPSProcessingMethod` 的后缀 `;ACC=600`。这个字段本来就是自由文本，
     * 多带一段不会影响任何读图软件；换来的好处是**事后能看出这张偏了多少**，
     * 而不是只知道「它是推断的」。重新扫描相册后依然在。
     */
    val gpsAccuracyMeters: Double?
        get() {
            val m = markerOf(gpsSource) ?: return null
            val at = m.indexOf("ACC=")
            if (at < 0) return null
            val num = m.substring(at + 4).takeWhile { it.isDigit() || it == '.' }
            return num.toDoubleOrNull()?.takeIf { it > 0 }
        }

    companion object {
        /**
         * 详情页分组标题。UI 与 [groups] 共用这几个常量：
         * 以前 PhotoViewer 里靠 `title == "位置"` 硬编码字符串匹配，改标题时很容易漏一处，
         * 导致「位置信息」被当成普通参数组重复渲染。
         */
        const val GROUP_PARAMS = "拍摄参数"
        /** 参数表里"设备"那一行：详情页靠它决定哪一格值得长按看全名 */
        const val ROW_DEVICE = "拍摄设备"
        const val GROUP_IMAGE = "图像信息"
        const val GROUP_LOCATION = "位置信息"

        /**
         * 把 `GPSProcessingMethod` 的原始值归一成纯标记（大写、去掉字符集前缀）。
         *
         * 标准规定这个字段的前 8 字节是字符集声明（`ASCII\0\0\0`）。有的实现存进去、
         * 有的读出来还带着，于是读到的是 `\0\0\0INFERRED_STAY` 或 `ASCII\0\0\0INFERRED_STAY`。
         * 这时候 `startsWith("INFERRED")` 不成立 —— 症状就是「明明补过位置，
         * 『推断位置』筛选却永远是 0」，而且详情页也不显示「位置来源」，极易误判成没写进去。
         *
         * NUL 不算空白字符，`trim()` 去不掉，必须显式按码点剥。
         */
        fun cleanProcessingMethod(raw: String?): String? {
            if (raw.isNullOrEmpty()) return null
            val cleaned = raw
                .dropWhile { it.code < 0x20 }
                .removePrefix("ASCII")
                .dropWhile { it.code < 0x20 }
                .trim()
            return cleaned.ifEmpty { null }
        }

        fun markerOf(raw: String?): String? =
            cleanProcessingMethod(raw)?.uppercase(java.util.Locale.ROOT)
    }

    /**
     * 器材一行的紧凑写法：Xiaomi 14 Ultra。
     *
     * 很多机型的 model 本来就带品牌（`make = Xiaomi`、`model = Xiaomi 14`），
     * 直接拼会变成 "Xiaomi Xiaomi 14"。model 以 make 开头时就只用 model。
     */
    val cameraLabel: String
        get() {
            val m = make?.trim().orEmpty()
            val d = model?.trim().orEmpty()
            return when {
                d.isEmpty() -> m.ifEmpty { "未知设备" }
                m.isEmpty() -> d
                d.startsWith(m, ignoreCase = true) -> d
                else -> "$m $d"
            }
        }

    /** 曝光三要素：f/1.8 · 1/120s · ISO 400 */
    val exposureLabel: String
        get() = listOfNotNull(aperture, shutter, iso).joinToString(" · ")

    /** 尺寸：4000×3000（旋转后按显示方向给出） */
    val sizeLabel: String
        get() = if (width > 0 && height > 0) "$width×$height" else "—"

    /**
     * 坐标显示成 `29.6741°N, 106.7846°E` 这种形式。
     *
     * 带半球、4 位小数（约 10 米精度，够描述"在哪"）：直接抄给别人也不会像
     * `29.674100, 106.784600` 那样分不清哪一个是纬度、正负号代表什么。
     */
    val gpsLabel: String?
        get() {
            val a = lat ?: return null
            val b = lon ?: return null
            return String.format(
                java.util.Locale.US,
                "%.4f°%s, %.4f°%s",
                kotlin.math.abs(a), if (a >= 0) "N" else "S",
                kotlin.math.abs(b), if (b >= 0) "E" else "W"
            )
        }

    /**
     * 照片的时区偏移与当前手机时区不同时，返回格式化后的时区串（如 `UTC+09:00`）；
     * 无时区信息、无法解析、或与当前手机时区相同时返回 null。
     */
    fun differingTimeZoneLabel(
        systemZone: ZoneId = ZoneId.systemDefault(),
        referenceInstant: Instant = Instant.now()
    ): String? {
        val photoOffset = parseZoneOffset(offsetOriginal) ?: return null
        val phoneOffset = systemZone.rules.getOffset(referenceInstant)
        if (photoOffset.totalSeconds == phoneOffset.totalSeconds) return null
        return formatUtcOffset(photoOffset)
    }

    private fun parseZoneOffset(raw: String?): ZoneOffset? {
        val cleaned = raw?.trim()
            ?.removePrefix("UTC")?.removePrefix("utc")
            ?.removePrefix("GMT")?.removePrefix("gmt")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        return runCatching { ZoneOffset.of(cleaned) }.getOrNull()
    }

    private fun formatUtcOffset(offset: ZoneOffset): String {
        val totalMinutes = offset.totalSeconds / 60
        val sign = if (totalMinutes >= 0) "+" else "-"
        val absMinutes = abs(totalMinutes)
        return String.format(Locale.US, "UTC%s%02d:%02d", sign, absMinutes / 60, absMinutes % 60)
    }

    /**
     * 详情页用的分组列表。空值直接不出现，避免一屏「未知」。
     */
    fun groups(
        systemZone: ZoneId = ZoneId.systemDefault(),
        referenceInstant: Instant = Instant.now()
    ): List<ParamGroup> {
        // 设备（镜头、软件）与曝光参数合并为一组「参数」：设备那一行写在最前面，
        // 不再单独占一组，少一屏标题、少一层滚动。
        val params = buildList {
            add(ROW_DEVICE to cameraLabel)
            lens?.let { add("镜头" to it) }
            software?.let { add("软件" to it) }
            aperture?.let { add("光圈" to it) }
            shutter?.let { add("快门" to it) }
            iso?.let { add("感光度" to it) }
            focal?.let { add("焦距" to it) }
            focal35?.let { add("等效焦距" to it) }
            exposureBias?.let { add("曝光补偿" to it) }
            program?.let { add("曝光程序" to it) }
            metering?.let { add("测光" to it) }
            whiteBalance?.let { add("白平衡" to it) }
            flash?.let { add("闪光灯" to it) }
            differingTimeZoneLabel(systemZone, referenceInstant)?.let { add("时区" to it) }
        }
        // 格式和大小原本单独占一组「文件」，但那一组只有两行，还跟「图像信息」讲的是同一个东西，
        // 屏幕小的时候要多滚一屏。合并进「图像信息」，顺序按「这个文件是什么 → 画多大」来排。
        val image = buildList {
            add("图像格式" to format.uppercase().ifBlank { "—" })
            add("文件大小" to ParamsFormat.formatBytes(fileSize))
            // 分辨率读不出来（宽高缺失）就不显示这一行，不要拿占位符填空
            if (width > 0 && height > 0) add("分辨率" to sizeLabel)
            colorSpace?.let { add("色彩空间" to it) }
            if (orientation > 0) add("方向" to ParamsFormat.orientationLabel(orientation))
            // 时长只对视频有意义，放最后免得打断照片的「格式 → 大小 → 分辨率」读法
            if (durationMs > 0) add("时长" to formatDuration(durationMs))
        }
        val location = buildList {
            gpsLabel?.let { add("经纬度" to it) }
            // 走 altitudeDisplay：缓存里可能存着修复前的 "0 m"，显示层统一归一成 '-'
            ParamsFormat.altitudeDisplay(altitude)?.let { add("海拔" to it) }
            // 只有推断/手动写入的才出现，原图坐标不特意说明
            gpsSourceLabel?.let { add("位置来源" to it) }
            // 推断出来的坐标一定带误差；原图没有这个概念
            gpsAccuracyMeters?.let {
                add("位置误差" to "±${GpsCluster.describeDistance(it)}")
            }
        }
        return buildList {
            // 「设备」这行总在，所以参数组不会空
            add(ParamGroup(GROUP_PARAMS, params))
            add(ParamGroup(GROUP_IMAGE, image))
            if (location.isNotEmpty()) add(ParamGroup(GROUP_LOCATION, location))
        }
    }
}

data class ParamGroup(val title: String, val rows: List<Pair<String, String>>)
