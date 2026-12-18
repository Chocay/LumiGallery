package com.chocay.lumigallery.backup

import androidx.exifinterface.media.ExifInterface
import com.chocay.lumigallery.file.MediaExt
import com.chocay.lumigallery.media.ExifOps
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.model.ShootingParams
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Base64

/**
 * 改文件之前，把「原始数据」记进文件**自己**的 EXIF 里，供随时恢复。
 *
 * ## 为什么写在文件里，而不是数据库 / 旁挂文件
 *
 * 本应用会改文件名、拍摄时间、修改时间、经纬度。一旦改了，靠路径或文件名就再也
 * 找不回「原来是什么」—— 数据库记的键（路径）本身也会被改掉。写进文件内部则跟着
 * 文件走：改名、移动目录、拷到别的机器，备份都还在。
 *
 * ## 存在哪个字段
 *
 * `UserComment`（EXIF 的 `UserComment` tag，语义本来就是「给用户自己用的备注」）。
 * 内容是 `PTF1:` + Base64(UTF-8 文本)：
 * - 这个 tag 规范里有 8 字节字符集前缀（ASCII / UNICODE 两种写法），各家实现不一致，
 *   直接塞中文很容易变成乱码；Base64 之后全是 ASCII，绕开这个坑。
 * - 前缀 `PTF1:` 用来认领，别的软件写的 UserComment 我们一律不碰。
 *
 * ## 文本格式
 *
 * 刻意不用 JSON：`org.json` 在 JVM 单测里是空实现（扔 "not mocked"），
 * 而这份格式必须能被单测锁住 —— 写坏了，用户就再也读不回来。
 * 现在是每行一个 `key=value`，值做 URL 编码（文件名里可能有空格、`=`、中文）。
 *
 * ## 只记第一次，且只在「本来就要重写文件」的时候记
 *
 * 已经有备份就不覆盖：用户改了时间、又改了位置、又改了名，恢复时要回到
 * **最早那一份**，而不是回到上一次修改前的状态。
 *
 * 写入时机只有一个：在**修改拍摄时间 / 修改位置**的那一次 `saveAttributes()` 里顺带写进去，
 * 所以备份不产生任何额外的文件重写。
 *
 * 这也意味着**改名不会单独生成备份** —— ExifInterface 保存时要把整份文件重写一遍，
 * 为了记一个名字付这个代价不值得。文件名的记录是「顺带」的：只要这张改过时间或位置，
 * 备份里就带着当时（最早一次修改时）的文件名，恢复时能改回去；只改过名的则不行。
 */
object PtBackup {

    /** 认领前缀；改格式就改这里的版本号（PTF2:），老版本读到新串会当成没有备份 */
    private const val PREFIX = "PTF1:"

    /** 历史版本曾用过的仅评论前缀；现在统一写 `PTF1:`，读时仍兼容 */
    private const val LEGACY_COMMENT_PREFIX = "PTC1:"

    /**
     * 一条照片评论 / 备忘。
     *
     * @param time 写入时格式化的本地时间（`yyyy-MM-dd HH:mm`）；为空代表无时间戳的旧迁移条目
     */
    data class CommentEntry(
        val time: String,
        val text: String
    )

    /**
     * 当前格式版本。
     *
     * v1：只记「兜底链取到的那一个拍摄时间」，恢复时把它写进三个字段。
     * v2：三个时间字段**分开记**（Original / Digitized / DateTime），恢复时逐个写回、
     *     原来没有的就留空 —— 原图三者不一致（少数相机、修图软件）也能精确还原。
     * v3：再把三个**时区偏移**（`OffsetTime*`）也记下来。以前恢复时按手机当前时区重算，
     *     在异地拍的照片改完再还原，偏移会从 +09:00 变成 +08:00。
     *
     * 各版本都能读：用户照片里可能还留着旧版写的备份，不能因为升级就读不出来。
     */
    private const val VERSION = "3"

    private val LEGACY_VERSIONS = setOf("1", "2")

    private val FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    /**
     * 一份原始数据。
     *
     * @param shot 原始的 EXIF 拍摄时间；null = 原图本来就没有
     * @param mtime 原始的 mtime（epoch ms）—— 相册时间线按它排序
     * @param gpsMarker 原始 `GPSProcessingMethod`：`GPS` 是相机写的，`INFERRED_*` 是本应用写的
     */
    data class Data(
        val name: String,
        /** 兜底链取到的那个时间（界面显示的就是它）；v1 备份只有这一个 */
        val shot: LocalDateTime?,
        val mtime: Long,
        val lat: Double?,
        val lon: Double?,
        val altitude: Double?,
        val gpsMarker: String?,
        val savedAt: Long,
        /** 三个时间字段各自的原值；[perTagTimes] 为 false 时忽略（v1 备份） */
        val shotOriginal: LocalDateTime? = null,
        val shotDigitized: LocalDateTime? = null,
        val shotDateTime: LocalDateTime? = null,
        /** true = v2 格式，恢复时按 tag 逐个写；false = v1，统一写进三个字段 */
        val perTagTimes: Boolean = false,
        /** 三个字段各自的原始时区串（`+08:00`）；null = 原图这个 tag 没有偏移 */
        val offsetOriginal: String? = null,
        val offsetDigitized: String? = null,
        val offsetDateTime: String? = null,
        /** true = v3 格式，恢复时按记下的偏移写；false = 按手机当前时区重算 */
        val offsetsStored: Boolean = false,
        /** 附带在照片 EXIF 里的多条评论/备忘；恢复元数据并清掉备份时需单独保留 */
        val comments: List<CommentEntry> = emptyList()
    ) {
        val hasGps: Boolean get() = lat != null && lon != null && GeoPoint(lat, lon).isValid
    }

    /** 用于比对当前照片与 [Data] 之间是否「只有位置不同」的当前元数据快照 */
    data class Snapshot(
        val name: String,
        val shot: LocalDateTime?,
        val mtime: Long,
        val shotOriginal: LocalDateTime? = null,
        val shotDigitized: LocalDateTime? = null,
        val shotDateTime: LocalDateTime? = null,
        val offsetOriginal: String? = null,
        val offsetDigitized: String? = null,
        val offsetDateTime: String? = null
    )

    /** 清除位置时对 `UserComment` 的处理方案 */
    data class ClearGpsUserCommentPlan(
        val replacement: String?,
        val clearTag: Boolean
    )

    /** 还原原生位置时，除位置外的元数据对比结果及 `UserComment` 处理方案 */
    data class RestoreGpsUserCommentPlan(
        val data: Data,
        val replacement: String?,
        val clearTag: Boolean
    )

    // ------------------------------------------------------------------ 编解码

    fun encode(d: Data): String {
        val sb = StringBuilder()
        sb.append("v=").append(VERSION).append('\n')
        sb.append("fmt=").append(VERSION).append('\n')   // 显式标出格式代次
        sb.append("name=").append(esc(d.name)).append('\n')
        d.shot?.let { sb.append("shot=").append(esc(it.format(FMT))).append('\n') }
        d.shotOriginal?.let { sb.append("shotOrig=").append(esc(it.format(FMT))).append('\n') }
        d.shotDigitized?.let { sb.append("shotDigi=").append(esc(it.format(FMT))).append('\n') }
        d.shotDateTime?.let { sb.append("shotFull=").append(esc(it.format(FMT))).append('\n') }
        // 时区串里有 + 和 :，必须走 esc（+ 不转义的话 URLDecoder 会当成空格）
        d.offsetOriginal?.let { sb.append("offOrig=").append(esc(it)).append('\n') }
        d.offsetDigitized?.let { sb.append("offDigi=").append(esc(it)).append('\n') }
        d.offsetDateTime?.let { sb.append("offFull=").append(esc(it)).append('\n') }
        sb.append("mtime=").append(d.mtime).append('\n')
        d.lat?.let { sb.append("lat=").append(it).append('\n') }
        d.lon?.let { sb.append("lon=").append(it).append('\n') }
        d.altitude?.let { sb.append("alt=").append(it).append('\n') }
        d.gpsMarker?.let { sb.append("gps=").append(esc(it)).append('\n') }
        sb.append("saved=").append(d.savedAt)
        d.comments.forEach { c ->
            sb.append('\n').append("cmt=").append(esc(c.time)).append('|').append(esc(c.text))
        }
        val body = Base64.getEncoder().encodeToString(sb.toString().toByteArray(Charsets.UTF_8))
        return PREFIX + body
    }

    /** 仅编码评论列表（仍统一用 `PTF1:` 前缀；因不含 `name`/`v` 字段，[decode] 会返回 null，不会被误认成有元数据备份） */
    fun encodeCommentsOnly(comments: List<CommentEntry>): String? {
        if (comments.isEmpty()) return null
        val text = comments.joinToString("\n") { c -> "cmt=${esc(c.time)}|${esc(c.text)}" }
        val body = Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))
        return PREFIX + body
    }

    private fun extractBody(raw: String?, prefix: String): String? {
        if (raw == null) return null
        val s = raw.trim()
        // ExifInterface 有时会在前面带 "ASCII\0\0\0" / "UNICODE\0" 之类的字符集前缀，
        // 也可能带引号，所以按「从前缀开始」来截
        val at = s.indexOf(prefix)
        if (at < 0) return null
        val body = s.substring(at + prefix.length).trim().trim('"')
        return runCatching {
            String(Base64.getDecoder().decode(body), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun parseCommentLines(text: String): List<CommentEntry> =
        text.lineSequence().mapNotNull { line ->
            if (!line.startsWith("cmt=")) return@mapNotNull null
            val payload = line.removePrefix("cmt=")
            val sep = payload.indexOf('|')
            if (sep < 0) return@mapNotNull null
            val time = unesc(payload.substring(0, sep))
            val comment = unesc(payload.substring(sep + 1)).trim()
            if (comment.isEmpty()) null else CommentEntry(time = time, text = comment)
        }.toList()

    fun decode(raw: String?): Data? {
        val text = extractBody(raw, PREFIX) ?: return null

        val map = HashMap<String, String>(12)
        text.lineSequence().forEach { line ->
            if (line.startsWith("cmt=")) return@forEach
            val i = line.indexOf('=')
            if (i <= 0) return@forEach
            map[line.substring(0, i)] = line.substring(i + 1)
        }
        val name = map["name"]?.let { unesc(it) }?.takeIf { it.isNotBlank() } ?: return null
        // 版本不认识就当没有备份：宁可让用户看不见这个入口，也不要解出错的数据
        val ver = map["v"] ?: return null
        if (ver != VERSION && ver !in LEGACY_VERSIONS) return null
        fun time(key: String): LocalDateTime? = map[key]?.let { unesc(it) }
            ?.let { runCatching { LocalDateTime.parse(it, FMT) }.getOrNull() }
        fun off(key: String): String? = map[key]?.let { unesc(it) }?.takeIf { it.isNotBlank() }
        // fmt 缺省 = v1（那时还没有按 tag 分开存）
        val fmtVer = map["fmt"]?.toIntOrNull() ?: 1
        val perTag = fmtVer >= 2
        val withOffsets = fmtVer >= 3
        return Data(
            name = name,
            shot = time("shot"),
            mtime = map["mtime"]?.toLongOrNull() ?: 0L,
            lat = map["lat"]?.toDoubleOrNull(),
            lon = map["lon"]?.toDoubleOrNull(),
            altitude = map["alt"]?.toDoubleOrNull(),
            gpsMarker = map["gps"]?.let { unesc(it) }?.takeIf { it.isNotBlank() },
            savedAt = map["saved"]?.toLongOrNull() ?: 0L,
            shotOriginal = if (perTag) time("shotOrig") else null,
            shotDigitized = if (perTag) time("shotDigi") else null,
            shotDateTime = if (perTag) time("shotFull") else null,
            perTagTimes = perTag,
            offsetOriginal = if (withOffsets) off("offOrig") else null,
            offsetDigitized = if (withOffsets) off("offDigi") else null,
            offsetDateTime = if (withOffsets) off("offFull") else null,
            offsetsStored = withOffsets,
            comments = parseCommentLines(text)
        )
    }

    /** 从 `PTF1:` 载体中解码评论列表（兼容历史 `PTC1:` 纯评论串） */
    fun decodeComments(raw: String?): List<CommentEntry> {
        val text = extractBody(raw, PREFIX) ?: extractBody(raw, LEGACY_COMMENT_PREFIX) ?: return emptyList()
        return parseCommentLines(text)
    }

    /**
     * 更新评论列表时生成新的 UserComment 串（统一使用 `PTF1:` 前缀）：
     * - 原本有备份则原地保留全部备份字段，仅替换 `comments`；
     * - 原本没有备份则返回仅含 `cmt=` 行的 `PTF1:` 串，全删空时返回 `null`。
     */
    fun updateCommentsInPayload(raw: String?, comments: List<CommentEntry>): String? {
        val existingBackup = decode(raw)
        return if (existingBackup != null) {
            encode(existingBackup.copy(comments = comments))
        } else {
            encodeCommentsOnly(comments)
        }
    }

    /** URL 编码：文件名里可能有空格、`=`、`&`、中文，全部转义后再进 `key=value` */
    private fun esc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun unesc(v: String): String = runCatching { URLDecoder.decode(v, "UTF-8") }.getOrDefault(v)

    // ------------------------------------------------------------------ 读写

    /** 读文件里的备份；没有 / 不是我们写的 → null */
    fun read(path: String): Data? = decode(ExifOps.readRaw(path, ExifInterface.TAG_USER_COMMENT))

    /**
     * 生成「该写进 UserComment 的串」，**不实际写盘**。
     *
     * 返回值直接交给 [ExifOps.write] / [ExifOps.writeGps] 之类，让它们和本次修改
     * 共用一次 `saveAttributes()` —— 备份不该让文件被多写一遍。
     *
     * 以下情况返回 null：
     * - 已经有备份（只记最早的）
     * - 是视频（没有 EXIF，写不进去）
     * - 这个格式不支持写 EXIF（HEIC/MKV 之类，写了也是静默失败）
     */
    fun prepare(path: String): String? {
        val f = File(path)
        if (!f.isFile) return null
        val ext = f.extension.lowercase()
        if (MediaExt.isVideo(ext)) return null
        if (!MediaExt.writable(ext)) return null
        // 只开一次 EXIF：既要判断有没有备份，也要把当前值取出来。
        // 逐个字段各开一次 ExifInterface 会把这步骤的耗时乘四 ——
        // 批量改几百张时那是实打实的时间。
        val e = runCatching { ExifInterface(path) }.getOrNull() ?: return null
        val raw = runCatching { e.getAttribute(ExifInterface.TAG_USER_COMMENT) }.getOrNull()
        return prepareFrom(f, e, raw)
    }

    /**
     * 判断备份 [backup] 与当前照片除 GPS 外的元数据 [current] 是否完全一致
     * （文件名、拍摄时间含三个分字段及 v3 时区偏移、文件修改时间）。
     */
    fun matchesExceptLocation(backup: Data, current: Snapshot): Boolean {
        if (backup.name != current.name) return false
        val timesMatch = if (backup.perTagTimes) {
            backup.shotOriginal == current.shotOriginal &&
                backup.shotDigitized == current.shotDigitized &&
                backup.shotDateTime == current.shotDateTime &&
                (!backup.offsetsStored || (
                    backup.offsetOriginal == current.offsetOriginal &&
                        backup.offsetDigitized == current.offsetDigitized &&
                        backup.offsetDateTime == current.offsetDateTime
                    ))
        } else {
            backup.shot == current.shot
        }
        if (!timesMatch) return false
        if (backup.mtime > 0L) {
            if (current.mtime <= 0L) return false
            // FAT32 等文件系统存在 2 秒精度舍入，沿用 FileTimeSetter 的 2000ms 容差
            if (kotlin.math.abs(current.mtime - backup.mtime) > 2000L) return false
        }
        return true
    }

    /**
     * 判断备份 [backup] 与当前照片除 GPS 外的元数据 [current] 是否一致：
     * - 备份原本不能带有位置（若原图自带坐标，清空位置会让文件偏离原备份）
     * - 文件名、拍摄时间（含三个分字段及 v3 时区偏移）、文件修改时间都未变化
     */
    fun onlyLocationChanged(backup: Data, current: Snapshot): Boolean {
        if (backup.hasGps) return false
        return matchesExceptLocation(backup, current)
    }

    /**
     * 判断当前照片是否满足「还原位置」条件：
     * 备份里带有原生位置，且当前位置与备份原生位置不同（坐标缺失、相差 > 1m，或来源标记被改为本应用写入）。
     */
    fun canRestoreOriginalLocation(
        backup: Data?,
        curLat: Double?,
        curLon: Double?,
        curGpsMarker: String?
    ): Boolean {
        if (backup == null || !backup.hasGps) return false
        val orig = GeoPoint(backup.lat!!, backup.lon!!)
        val cur = curLat?.let { la -> curLon?.let { lo -> GeoPoint(la, lo) } }?.takeIf { it.isValid }
            ?: return true
        if (Geo.distanceMeters(cur, orig) > 1.0) return true
        return isAppWrittenGpsMarker(curGpsMarker) && !isAppWrittenGpsMarker(backup.gpsMarker)
    }

    /**
     * 准备「还原位置」时对 `UserComment` 的处理计划：
     * - 备份不存在或不含原生位置 → null；
     * - 仅位置与备份不同时，还原位置即完全回到原状，连带清掉元数据备份（保留纯评论载荷）；
     * - 若文件名/拍摄时间/修改时间也改过，则保留元数据备份不删。
     */
    fun planForRestoreGps(path: String): RestoreGpsUserCommentPlan? {
        val f = File(path)
        if (!f.isFile) return null
        val ext = f.extension.lowercase()
        if (MediaExt.isVideo(ext) || !MediaExt.writable(ext)) return null
        val e = runCatching { ExifInterface(path) }.getOrNull() ?: return null
        val raw = runCatching { e.getAttribute(ExifInterface.TAG_USER_COMMENT) }.getOrNull()
        return planForRestoreGpsFromSnapshot(snapshotFrom(f, e), raw)
    }

    /** 纯 JVM 可测的还原位置 `UserComment` 计划计算 */
    internal fun planForRestoreGpsFromSnapshot(
        snap: Snapshot,
        raw: String?
    ): RestoreGpsUserCommentPlan? {
        val existing = decode(raw) ?: return null
        if (!existing.hasGps) return null
        if (!matchesExceptLocation(existing, snap)) {
            return RestoreGpsUserCommentPlan(data = existing, replacement = null, clearTag = false)
        }
        val remainingComment = encodeCommentsOnly(existing.comments)
        return RestoreGpsUserCommentPlan(
            data = existing,
            replacement = remainingComment,
            clearTag = remainingComment == null
        )
    }

    /**
     * 判断 `GPSProcessingMethod` 原始值是否属于本应用写入的来源标记（推断 / 手动）。
     * 本应用写入的位置不能当作"原图位置"写进元数据备份，否则清空或恢复时会把后加的坐标误当成原图事实。
     */
    fun isAppWrittenGpsMarker(raw: String?): Boolean {
        val m = ShootingParams.markerOf(raw) ?: return false
        return "INFERRED" in m || "MANUAL" in m
    }

    /**
     * 准备「清除位置」时对 `UserComment` 的处理计划：
     * - 若尚无备份，清除本应用写入的位置时**绝不**把待清除的新位置记成备份，仅原样保留 `UserComment`；
     * - 若已有备份且与当前文件相比**只有位置不同**，清位置后即完全回到原状，连带清掉元数据备份
     *   （若备份里还附带评论，则只剥离备份字段、保留 `PTF1:` 纯评论载荷）；
     * - 若还改过文件名/拍摄时间/修改时间或原图自带坐标，则原样保留备份。
     */
    fun planForClearGps(path: String): ClearGpsUserCommentPlan {
        val f = File(path)
        if (!f.isFile) return ClearGpsUserCommentPlan(null, false)
        val ext = f.extension.lowercase()
        if (MediaExt.isVideo(ext) || !MediaExt.writable(ext)) {
            return ClearGpsUserCommentPlan(null, false)
        }
        val e = runCatching { ExifInterface(path) }.getOrNull()
            ?: return ClearGpsUserCommentPlan(null, false)
        val raw = runCatching { e.getAttribute(ExifInterface.TAG_USER_COMMENT) }.getOrNull()
        return planForClearGpsFrom(f, e, raw)
    }

    /**
     * 供单元测试与 [planForClearGps] 共用：基于已读取的 [ExifInterface] 计算清位置时的 `UserComment` 处理计划。
     */
    internal fun planForClearGpsFrom(
        f: File,
        e: ExifInterface,
        raw: String?
    ): ClearGpsUserCommentPlan = planForClearGpsFromSnapshot(snapshotFrom(f, e), raw)

    /** 纯 JVM 可测的清位置 `UserComment` 计划计算 */
    internal fun planForClearGpsFromSnapshot(
        snap: Snapshot,
        raw: String?
    ): ClearGpsUserCommentPlan {
        val existing = decode(raw) ?: return ClearGpsUserCommentPlan(null, false)
        if (!onlyLocationChanged(existing, snap)) {
            return ClearGpsUserCommentPlan(null, false)
        }
        val remainingComment = encodeCommentsOnly(existing.comments)
        return ClearGpsUserCommentPlan(
            replacement = remainingComment,
            clearTag = remainingComment == null
        )
    }

    private fun snapshotFrom(f: File, e: ExifInterface): Snapshot {
        val orig = ExifOps.parseExifDate(
            runCatching { e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) }.getOrNull()
        )
        val digi = ExifOps.parseExifDate(
            runCatching { e.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED) }.getOrNull()
        )
        val full = ExifOps.parseExifDate(
            runCatching { e.getAttribute(ExifInterface.TAG_DATETIME) }.getOrNull()
        )
        fun offAttr(tag: String): String? =
            runCatching { e.getAttribute(tag) }.getOrNull()?.takeIf { it.isNotBlank() }
        return Snapshot(
            name = f.name,
            shot = orig ?: digi ?: full,
            mtime = f.lastModified(),
            shotOriginal = orig,
            shotDigitized = digi,
            shotDateTime = full,
            offsetOriginal = offAttr(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
            offsetDigitized = offAttr(ExifInterface.TAG_OFFSET_TIME_DIGITIZED),
            offsetDateTime = offAttr(ExifInterface.TAG_OFFSET_TIME)
        )
    }

    internal fun prepareFrom(f: File, e: ExifInterface, raw: String?): String? {
        if (decode(raw) != null) return null
        val snap = snapshotFrom(f, e)
        val ll = runCatching { e.latLong }.getOrNull()
        val lat = ll?.takeIf { it.size >= 2 }?.get(0)
        val lon = ll?.takeIf { it.size >= 2 }?.get(1)
        val altitude = runCatching { e.getAltitude(Double.NaN) }.getOrNull()?.takeIf { !it.isNaN() }
        val rawGpsMarker = runCatching {
            e.getAttribute(ExifInterface.TAG_GPS_PROCESSING_METHOD)
        }.getOrNull()
        return prepareFromSnapshot(snap, raw, lat, lon, altitude, rawGpsMarker)
    }

    /** 纯 JVM 可测的备份串生成：过滤无效坐标与本应用写入的定位标记 */
    internal fun prepareFromSnapshot(
        snap: Snapshot,
        raw: String?,
        lat: Double?,
        lon: Double?,
        altitude: Double?,
        rawGpsMarker: String?
    ): String? {
        if (decode(raw) != null) return null
        val existingComments = decodeComments(raw)
        val hasOriginalGps = lat != null &&
            lon != null &&
            GeoPoint(lat, lon).isValid &&
            !isAppWrittenGpsMarker(rawGpsMarker)
        return encode(
            Data(
                name = snap.name,
                shotOriginal = snap.shotOriginal,
                shotDigitized = snap.shotDigitized,
                shotDateTime = snap.shotDateTime,
                shot = snap.shot,
                perTagTimes = true,
                offsetOriginal = snap.offsetOriginal,
                offsetDigitized = snap.offsetDigitized,
                offsetDateTime = snap.offsetDateTime,
                offsetsStored = true,
                mtime = snap.mtime,
                lat = if (hasOriginalGps) lat else null,
                lon = if (hasOriginalGps) lon else null,
                altitude = if (hasOriginalGps) altitude?.takeIf { !it.isNaN() } else null,
                gpsMarker = if (hasOriginalGps) rawGpsMarker else null,
                savedAt = System.currentTimeMillis(),
                comments = existingComments
            )
        )
    }
}
