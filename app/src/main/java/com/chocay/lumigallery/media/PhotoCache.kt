package com.chocay.lumigallery.media

import android.content.Context
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.ShootingParams
import com.chocay.lumigallery.model.TimePlan
import com.chocay.lumigallery.model.TimeSource
import com.chocay.lumigallery.model.VisualSig
import com.chocay.lumigallery.model.toEpochMillis
import com.chocay.lumigallery.model.toLocalDateTime
import java.io.File
import java.time.LocalDateTime

/**
 * 照片索引的磁盘缓存。
 *
 * 为什么需要它：读 EXIF 是整条链里最贵的一步（一万多张要几十秒），而**绝大多数情况下
 * 文件根本没变**。把上次读到的结果存下来，下次启动直接铺到界面上，
 * 再拿「文件 mtime + 大小」跟磁盘对一遍账 —— 只有新增/改过的文件才需要重读。
 *
 * 存的是 TSV 而不是 JSON：一万张约 2MB，`org.json` 在本地 JVM 单测里是桩，
 * 而自己写的格式是纯 Kotlin，能直接测。
 *
 * 格式（第一行是版本头）：
 * ```
 * photoindex1
 * 路径 \t mtime \t 拍摄时间 \t 修改时间 \t ... \t 参数27列
 * ```
 * 空值用 `\u0000` 表示（这些字段不可能出现 NUL），字段内的 `\t` `\n` `\r` `\\` 转义。
 */
object PhotoCache {

    private const val FILE_NAME = "photo-index.v1.tsv"

    /**
     * 缓存格式版本。改字段顺序 / 插新列时必须跟着改（现在是 2：计划里加了 shotFollowsGuess）——
     * 否则旧缓存会被按新顺序错位解析，读出「照片变少 / 时间串位」这类诡异结果。
     * 换了头就等于整份缓存作废，下次启动重扫一遍，宁可慢一次也不要读错。
     *
     * v3：Make / Model 改成"发现 '?' 就按原始字节重解"（见 `decodeExifText`），
     * 旧缓存里存着的问号得丢掉重扫才能修好。
     * v5：新增视频 `©xyz` GPS 经纬度读取，需重扫建立媒体坐标字段。
     */
    private const val HEADER = "photoindex5"

    /** 一条缓存：条目本身 + 落盘那一刻的文件 mtime（判断外部有没有改过） */
    data class Cached(val item: PhotoItem, val mtimeMs: Long)

    fun load(ctx: Context): List<Cached> = runCatching {
        val f = File(ctx.filesDir, FILE_NAME)
        if (!f.exists() || f.length() == 0L) return emptyList()
        decode(f.readText())
    }.getOrDefault(emptyList())

    /**
     * 写一份缓存。
     *
     * mtime 是**现场 stat 的**，不用条目里的时间：刚写完 EXIF 的那张，
     * 文件已经变了，缓存要记的是「现在磁盘上的样子」，否则下次启动会把旧值当真。
     */
    fun save(ctx: Context, items: List<PhotoItem>) {
        runCatching {
            val text = encode(items)
            val target = File(ctx.filesDir, FILE_NAME)
            val tmp = File(ctx.filesDir, "$FILE_NAME.tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) tmp.delete()
            }
        }
    }

    fun clear(ctx: Context) {
        runCatching {
            File(ctx.filesDir, FILE_NAME).delete()
            File(ctx.filesDir, "$FILE_NAME.tmp").delete()
        }
    }

    // ------------------------------------------------------------ 编解码（纯函数）

    fun encode(items: List<PhotoItem>): String = buildString {
        append(HEADER).append('\n')
        val deduped = LinkedHashMap<String, PhotoItem>(items.size * 2)
        items.forEach { p -> deduped[p.path] = p }
        deduped.values.forEach { p ->
            val q = p.params
            val cols = ArrayList<String>(48)
            fun s(v: String?) = cols.add(v ?: NULL)
            fun n(v: Int) = cols.add(v.toString())
            fun l(v: Long) = cols.add(v.toString())
            fun d(v: Double?) = cols.add(v?.toString() ?: NULL)
            fun t(v: LocalDateTime?) = cols.add(v?.toEpochMillis()?.toString() ?: NULL)

            s(p.path)
            l(p.file.lastModified())
            t(p.exifTime)
            t(p.mediaModify)
            n(if (p.hasGps) 1 else 0)
            t(p.guessTime)
            s(p.guessSource.name)
            s(p.guessNote)
            n(if (p.writable) 1 else 0)
            l(p.sizeBytes)
            n(if (p.isVideo) 1 else 0)
            n(if (p.plan.manual) 1 else 0)
            n(if (p.plan.shotFollowsGuess) 1 else 0)
            t(p.plan.shot)
            t(p.plan.modify)
            n(if (p.plan.modifyFollowsShot) 1 else 0)
            // ---- ShootingParams（顺序固定，只追加不插队）----
            s(q.make); s(q.model); s(q.lens); s(q.software)
            s(q.aperture); s(q.shutter); s(q.iso); s(q.focal); s(q.focal35)
            s(q.exposureBias); s(q.flash); s(q.whiteBalance); s(q.metering); s(q.program)
            n(q.width); n(q.height); n(q.orientation); s(q.colorSpace)
            s(q.dateOriginal); s(q.offsetOriginal)
            d(q.lat); d(q.lon); s(q.altitude); s(q.gpsSource)
            s(q.format); l(q.fileSize); l(q.durationMs)
            n(if (p.isMotionPhoto) 1 else 0)
            // 尾部可选列（向后兼容旧缓存，不废掉已扫描的 EXIF 索引）：16 进制视觉指纹 + 动图标记
            val vs = p.visualSig
            s(vs?.dHash?.toULong()?.toString(16))
            s(vs?.colorSig?.toULong()?.toString(16))
            n(if (p.isAnimated) 1 else 0)

            append(cols.joinToString("\t") { esc(it) }).append('\n')
        }
    }

    fun decode(text: String): List<Cached> {
        val lines = text.lineSequence().filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || lines.first() != HEADER) return emptyList()
        val byPath = LinkedHashMap<String, Cached>(lines.size)
        for (i in 1 until lines.size) {
            val r = Row(lines[i])
            val path = r.str() ?: continue
            val mtime = r.long()
            val exif = r.time()
            val modify = r.time()
            val hasGps = r.int() == 1
            val guess = r.time()
            val source = runCatching { TimeSource.valueOf(r.str() ?: "NONE") }
                .getOrDefault(TimeSource.NONE)
            val note = r.str()
            val writable = r.int() == 1
            val size = r.long()
            val video = r.int() == 1
            val plan = TimePlan(
                manual = r.int() == 1,
                shotFollowsGuess = r.int() == 1,
                shot = r.time(),
                modify = r.time(),
                modifyFollowsShot = r.int() == 1
            )
            val params = ShootingParams(
                make = r.str(), model = r.str(), lens = r.str(), software = r.str(),
                aperture = r.str(), shutter = r.str(), iso = r.str(),
                focal = r.str(), focal35 = r.str(), exposureBias = r.str(),
                flash = r.str(), whiteBalance = r.str(), metering = r.str(), program = r.str(),
                width = r.int(), height = r.int(), orientation = r.int(), colorSpace = r.str(),
                dateOriginal = r.str(), offsetOriginal = r.str(),
                lat = r.dbl(), lon = r.dbl(), altitude = r.str(), gpsSource = r.str(),
                format = r.str().orEmpty(), fileSize = r.long(), durationMs = r.long()
            )
            val motionPhoto = r.int() == 1
            val dHashHex = r.str()
            val colorSigHex = r.str()
            val visualSig = if (dHashHex != null && colorSigHex != null) {
                val dh = runCatching { dHashHex.toULong(16).toLong() }.getOrNull()
                val cs = runCatching { colorSigHex.toULong(16).toLong() }.getOrNull()
                if (dh != null && cs != null) VisualSig(dh, cs) else null
            } else null
            val animCol = r.str()
            val animated = when (animCol) {
                "1" -> true
                "0" -> false
                else -> !video && AnimatedImage.isGifPath(path)
            }
            val item = PhotoItem(
                file = File(path),
                exifTime = exif,
                mediaModify = modify,
                hasGps = hasGps,
                guessTime = guess,
                guessSource = source,
                guessNote = note,
                writable = writable,
                plan = plan,
                sizeBytes = size,
                params = params,
                isVideo = video,
                isMotionPhoto = motionPhoto,
                isAnimated = animated,
                visualSig = visualSig
            )
            byPath[path] = Cached(item, mtime)
        }
        return ArrayList(byPath.values)
    }

    // ------------------------------------------------------------ 行解析

    private const val NULL = "\u0000"

    private fun esc(s: String): String {
        if (s.indexOf('\t') < 0 && s.indexOf('\n') < 0 && s.indexOf('\r') < 0 && s.indexOf('\\') < 0) {
            return s
        }
        return buildString(s.length + 8) {
            s.forEach { c ->
                when (c) {
                    '\\' -> append("\\\\")
                    '\t' -> append("\\t")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    else -> append(c)
                }
            }
        }
    }

    private fun unesc(s: String): String {
        if (s.indexOf('\\') < 0) return s
        return buildString(s.length) {
            var i = 0
            while (i < s.length) {
                val c = s[i]
                if (c == '\\' && i + 1 < s.length) {
                    when (s[i + 1]) {
                        't' -> append('\t')
                        'n' -> append('\n')
                        'r' -> append('\r')
                        '\\' -> append('\\')
                        else -> append(s[i + 1])
                    }
                    i += 2
                } else {
                    append(c)
                    i++
                }
            }
        }
    }

    /** 逐列读；越界返回默认值，坏行不会让整份缓存废掉 */
    private class Row(line: String) {
        private val cells = line.split('\t').map { unesc(it) }
        private var i = 0

        private fun next(): String? = cells.getOrNull(i++).takeUnless { it == null || it == NULL }

        fun str(): String? = next()
        fun int(): Int = next()?.toIntOrNull() ?: 0
        fun long(): Long = next()?.toLongOrNull() ?: 0L
        fun dbl(): Double? = next()?.toDoubleOrNull()
        fun time(): LocalDateTime? = next()?.toLongOrNull()?.takeIf { it > 0 }?.toLocalDateTime()
    }
}
