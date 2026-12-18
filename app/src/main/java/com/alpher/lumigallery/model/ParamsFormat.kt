package com.alpher.lumigallery.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * EXIF 数值字段的格式化。
 *
 * 全是纯函数、不依赖 Android，所以可以在 JVM 上直接单测 —— 这些映射写错
 * 只会让界面显示得莫名其妙（比如快门显示成 "0.008333 s"），编译器不会管。
 */
object ParamsFormat {

    /** EXIF 的数值大多是 "a/b" 形式的分数串，也有直接给小数的 */
    fun rational(raw: String?): Double? {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return null
        return try {
            if (s.contains('/')) {
                val parts = s.split('/')
                if (parts.size != 2) return null
                val a = parts[0].trim().toDoubleOrNull() ?: return null
                val b = parts[1].trim().toDoubleOrNull() ?: return null
                if (b == 0.0) null else a / b
            } else {
                s.toDoubleOrNull()
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** 快门：0.008333 → "1/120 s"，2.5 → "2.5 s" */
    fun shutter(raw: String?): String? {
        val v = rational(raw) ?: return null
        if (v <= 0.0) return null
        return if (v >= 1.0) {
            val r = v.roundToInt()
            if (abs(v - r) < 0.05) "$r s" else String.format("%.1f s", v)
        } else {
            "1/${(1.0 / v).roundToInt()} s"
        }
    }

    /** 光圈：1.8 → "f/1.8" */
    fun aperture(raw: String?): String? {
        val v = rational(raw) ?: return null
        if (v <= 0.0) return null
        val txt = if (abs(v - v.roundToInt()) < 0.05) "${v.roundToInt()}.0" else String.format("%.1f", v)
        return "f/$txt"
    }

    /** 感光度：400 → "ISO 400" */
    fun iso(raw: String?): String? {
        val v = rational(raw) ?: return null
        if (v <= 0.0) return null
        return "ISO ${v.roundToInt()}"
    }

    /** 焦距：4.3 → "4.3 mm" */
    fun focal(raw: String?): String? {
        val v = rational(raw) ?: return null
        if (v <= 0.0) return null
        val txt = if (abs(v - v.roundToInt()) < 0.05) "${v.roundToInt()}" else String.format("%.1f", v)
        return "$txt mm"
    }

    /** 35mm 等效焦距：26 → "26 mm" */
    fun focal35(raw: String?): String? {
        val v = rational(raw) ?: return null
        if (v <= 0.0) return null
        return "${v.roundToInt()} mm"
    }

    /** 曝光补偿：-3/10 → "-0.3 EV"，0/10 → "0 EV" */
    fun exposureBias(raw: String?): String? {
        val v = rational(raw) ?: return null
        return if (abs(v) < 0.05) "0 EV" else String.format("%+.1f EV", v)
    }

    /** 海拔：米，负值表示海平面以下。四舍五入后为 0 的按「没有」显示成中文破折号 "—" */
    fun altitude(raw: String?, ref: String?): String? {
        val v = rational(raw) ?: return null
        // 0 米多半是没气压计的设备写进去的占位值，不是真实高度，显示成 "—" 表示没有。
        // 顺带 GPX 导出也读这个字符串："—" 转不成数字 → 不写 <ele>，正是想要的效果。
        if (v.roundToInt() == 0) return "—"
        // GPSAltitudeRef: 0 = 海平面以上，1 = 海平面以下
        val below = ref?.trim() == "1"
        return String.format("%s%.0f m", if (below) "-" else "", v)
    }

    /**
     * 显示/导出前对缓存里的海拔串做一次归一。
     *
     * 缓存（PhotoCache）里存的是**当年格式化好的字符串**，老条目还是 "0 m" 甚至 "-"；
     * 只改 [altitude] 不会回头改缓存，所以必须在读出来的这一层把它们都翻成中文破折号 "—"。
     * 导出时 "—" 转不成数字 → 不写 <ele>，正好表示没有海拔。
     */
    fun altitudeDisplay(cached: String?): String? = when (cached?.trim()) {
        "0 m", "-0 m", "0", "-0", "-" -> "—"
        else -> cached
    }

    fun flash(code: Int?): String? = when (code) {
        null -> null
        0x00 -> "未闪光"
        0x01 -> "闪光"
        0x05 -> "闪光（未检测到回光）"
        0x07 -> "闪光（检测到回光）"
        0x08 -> "强制关闭"
        0x09 -> "强制闪光"
        0x0D -> "强制闪光（未检测到回光）"
        0x0F -> "强制闪光（检测到回光）"
        0x10 -> "关闭"
        0x18 -> "自动（未闪光）"
        0x19 -> "自动（闪光）"
        0x1D -> "自动（闪光，未检测到回光）"
        0x1F -> "自动（闪光，检测到回光）"
        0x20 -> "无闪光功能"
        0x41 -> "闪光（防红眼）"
        0x45 -> "闪光（防红眼，未检测到回光）"
        0x47 -> "闪光（防红眼，检测到回光）"
        0x49 -> "强制闪光（防红眼）"
        0x4D -> "强制闪光（防红眼，未检测到回光）"
        0x4F -> "强制闪光（防红眼，检测到回光）"
        0x50 -> "关闭（防红眼）"
        0x58 -> "自动（未闪光，防红眼）"
        0x59 -> "自动（闪光，防红眼）"
        0x5D -> "自动（闪光，防红眼，未检测到回光）"
        0x5F -> "自动（闪光，防红眼，检测到回光）"
        else -> "模式 $code"
    }

    fun whiteBalance(code: Int?): String? = when (code) {
        null -> null
        0 -> "自动"
        1 -> "手动"
        else -> "模式 $code"
    }

    fun metering(code: Int?): String? = when (code) {
        null -> null
        0 -> "未知"
        1 -> "平均测光"
        2 -> "中央重点平均测光"
        3 -> "点测光"
        4 -> "多点测光"
        5 -> "评价测光"
        6 -> "局部测光"
        255 -> "其他"
        else -> "模式 $code"
    }

    fun program(code: Int?): String? = when (code) {
        null -> null
        0 -> "未定义"
        1 -> "手动"
        2 -> "自动"
        3 -> "光圈优先"
        4 -> "快门优先"
        5 -> "景深优先"
        6 -> "运动"
        7 -> "人像"
        8 -> "风景"
        9 -> "B 门"
        else -> "模式 $code"
    }

    fun colorSpace(code: Int?): String? = when (code) {
        null -> null
        1 -> "sRGB"
        2 -> "Adobe RGB"
        0xFFFF -> "未校准"
        else -> "值 $code"
    }

    fun orientationLabel(code: Int): String = when (code) {
        1 -> "正常"
        2 -> "水平翻转"
        3 -> "旋转 180°"
        4 -> "垂直翻转"
        5 -> "顺时针 90° + 翻转"
        6 -> "顺时针 90°"
        7 -> "逆时针 90° + 翻转"
        8 -> "逆时针 90°"
        else -> "值 $code"
    }

    /** 该旋转角度是显示时应该额外补转的角度（EXIF 已由系统解码器处理，这里只用于说明） */
    fun rotationDegrees(code: Int): Int = when (code) {
        3, 4 -> 180
        5, 6 -> 90
        7, 8 -> 270
        else -> 0
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = 1024.0
        return when {
            bytes < kb -> "$bytes B"
            bytes < kb * kb -> String.format("%.1f KB", bytes / kb)
            bytes < kb * kb * kb -> String.format("%.1f MB", bytes / kb / kb)
            else -> String.format("%.2f GB", bytes / kb / kb / kb)
        }
    }
}
