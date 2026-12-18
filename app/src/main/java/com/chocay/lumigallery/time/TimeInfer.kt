package com.chocay.lumigallery.time

import com.chocay.lumigallery.model.TimeSource
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 从文件名 / 文件时间推断拍摄时间。
 * 逻辑与 PC 端 fix_photo_time.py 保持一致，认得这些命名：
 *
 *  Screenshot_2019-04-04-16-07-36-53.jpg
 *  IMG_20180526_115312.jpg / IMG20180807145631.jpg
 *  mmexport1533697685086.jpg / wx_camera_1533047753756.jpg / microMsg.1530196473712.jpg
 *  2019-04-04 16:07:36.jpg / 2019-04-04.jpg
 */
object TimeInfer {

    private const val MIN_YEAR = 1990
    private const val MAX_YEAR = 2035

    data class Guess(val time: LocalDateTime, val source: TimeSource, val note: String?)

    /** 14 位连续数字：yyyyMMddHHmmss */
    private val reFull14 = Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})(?!\d)""")

    /** 带分隔符的完整日期时间：2019-04-04-16-07-36 / 2019_04_04_16_07_36 / 2019-04-04 16:07:36 */
    private val reSep = Regex(
        """(?<!\d)(\d{4})[-_.](\d{1,2})[-_.](\d{1,2})[-_. T](\d{1,2})[-_.:](\d{1,2})[-_.:](\d{1,2})(?!\d)"""
    )

    /** 8 位日期 + 6 位时间：20180526_115312 / 20180526-115312 */
    private val re8and6 = Regex("""(?<!\d)(\d{8})[-_](\d{6})(?!\d)""")

    /** 只有日期：2019-04-04 */
    private val reDateSep = Regex("""(?<!\d)(\d{4})[-_.](\d{1,2})[-_.](\d{1,2})(?!\d)""")

    /** 只有 8 位日期：20190404 */
    private val reDate8 = Regex("""(?<!\d)(\d{8})(?!\d)""")

    /** 13 位毫秒时间戳（微信/QQ 保存时命名） */
    private val reEpochMs = Regex("""(?<!\d)(1\d{12})(?!\d)""")

    /** 10 位秒级时间戳 */
    private val reEpochSec = Regex("""(?<!\d)(1\d{9})(?!\d)""")

    fun infer(nameWithoutExt: String): Guess? {
        if (nameWithoutExt.isBlank()) return null

        reFull14.find(nameWithoutExt)?.let { m ->
            val g = m.groupValues
            mk(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].toInt(), g[5].toInt(), g[6].toInt())
                ?.let { return Guess(it, TimeSource.FILENAME, "14 位日期时间") }
        }

        reSep.find(nameWithoutExt)?.let { m ->
            val g = m.groupValues
            mk(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].toInt(), g[5].toInt(), g[6].toInt())
                ?.let { return Guess(it, TimeSource.FILENAME, "带分隔符的日期时间") }
        }

        re8and6.find(nameWithoutExt)?.let { m ->
            val d = m.groupValues[1]
            val t = m.groupValues[2]
            mk(
                d.substring(0, 4).toInt(), d.substring(4, 6).toInt(), d.substring(6, 8).toInt(),
                t.substring(0, 2).toInt(), t.substring(2, 4).toInt(), t.substring(4, 6).toInt()
            )?.let { return Guess(it, TimeSource.FILENAME, "8 位日期 + 6 位时间") }
        }

        reDateSep.find(nameWithoutExt)?.let { m ->
            val g = m.groupValues
            mk(g[1].toInt(), g[2].toInt(), g[3].toInt())
                ?.let { return Guess(it, TimeSource.FILENAME, "只识别到日期，时间按 12:00 填充") }
        }

        reDate8.find(nameWithoutExt)?.let { m ->
            val d = m.groupValues[1]
            mk(d.substring(0, 4).toInt(), d.substring(4, 6).toInt(), d.substring(6, 8).toInt())
                ?.let { return Guess(it, TimeSource.FILENAME, "只识别到日期，时间按 12:00 填充") }
        }

        reEpochMs.find(nameWithoutExt)?.let { m ->
            fromEpoch(m.groupValues[1].toLong(), 1L)?.let {
                return Guess(it, TimeSource.EPOCH, "13 位毫秒时间戳，通常是「保存到手机」的时刻，不是拍摄时刻")
            }
        }

        reEpochSec.find(nameWithoutExt)?.let { m ->
            fromEpoch(m.groupValues[1].toLong(), 1000L)?.let {
                return Guess(it, TimeSource.EPOCH, "10 位秒级时间戳，通常是「保存到手机」的时刻")
            }
        }

        return null
    }

    private fun mk(y: Int, mo: Int, d: Int, h: Int = 12, mi: Int = 0, s: Int = 0): LocalDateTime? {
        if (y !in MIN_YEAR..MAX_YEAR) return null
        return try {
            LocalDateTime.of(y, mo, d, h, mi, s)
        } catch (_: Exception) {
            null
        }
    }

    private fun fromEpoch(raw: Long, mul: Long): LocalDateTime? {
        return try {
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(raw * mul), ZoneId.systemDefault())
            if (dt.year in MIN_YEAR..MAX_YEAR) dt else null
        } catch (_: Exception) {
            null
        }
    }

    // ---------------------------------------------------------------- 手动输入解析

    private val manualPatterns = listOf(
        "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd",
        "yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd HH:mm", "yyyy/MM/dd",
        "yyyy:MM:dd HH:mm:ss", "yyyy:MM:dd HH:mm",
        "yyyyMMddHHmmss", "yyyyMMdd"
    )

    /** 接受 2019-04-04 / 2019-04-04 16:07 / 2019-04-04 16:07:36 等多种写法 */
    fun parseFlexible(text: String): LocalDateTime? {
        val t = text.trim()
        if (t.isEmpty()) return null
        for (p in manualPatterns) {
            val f = DateTimeFormatter.ofPattern(p)
            try {
                return LocalDateTime.parse(t, f)
            } catch (_: Exception) {
                // 继续尝试下一种
            }
            try {
                return LocalDate.parse(t, f).atStartOfDay()
            } catch (_: Exception) {
                // 继续尝试下一种
            }
        }
        return null
    }
}
