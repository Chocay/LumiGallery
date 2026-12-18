package com.alpher.lumigallery.model

import java.io.File
import java.time.LocalDateTime

/** 时间来源，rank 越小越可信 */
enum class TimeSource(val label: String, val rank: Int) {
    EXIF("EXIF", 0),

    /** 视频容器头（moov/mvhd 的 creation_time），对视频来说就是 EXIF 的等价物 */
    CONTAINER("视频头", 0),
    MANUAL("手动", 0),
    FILENAME("文件名", 1),
    EPOCH("文件名时间戳", 2),
    MTIME("文件时间", 3),
    NONE("无", 9)
}

/**
 * 用户手动指定的时间方案。
 *
 * [manual] = false 时两个字段被忽略，全部走自动推断（文件名/EXIF + 整体平移）；
 * [manual] = true 时这两个字段就是最终结果，**null 表示这一项保持不变**。
 *
 * 两个时间落在完全不同的地方，改错一个用户就会以为没生效：
 *  - [shot]   拍摄时间 → EXIF DateTimeOriginal / Digitized / DateTime
 *  - [modify] 修改时间 → 文件 mtime + MediaStore.DATE_MODIFIED（**小米相册时间线按它分组**）
 */
data class TimePlan(
    val manual: Boolean = false,
    val shot: LocalDateTime? = null,
    val modify: LocalDateTime? = null,
    /**
     * 修改时间跟随「这张自己的拍摄时间」。
     *
     * 批量场景必须有这个开关：一个对话框填一个值只能把一批照片改成**同一个**时刻，
     * 而用户要的是把每张的 mtime 拉回它自己那张的拍摄时间（各张不同）。
     * 打开时 [modify] 被忽略，实际值由 [TimeResolver] 逐张算。
     */
    val modifyFollowsShot: Boolean = false,
    /**
     * 拍摄时间用「这张自己的推断时间」。
     *
     * 批量场景填不了一个值：每张的推断时间各不相同，所以只能用一个开关表达。
     * 打开时 [shot] 被忽略，实际值由 [TimeResolver] 逐张取 `guessTime`。
     */
    val shotFollowsGuess: Boolean = false
) {
    val isEmpty: Boolean
        get() = !manual || (shot == null && modify == null && !modifyFollowsShot && !shotFollowsGuess)

    companion object {
        /** 完全交给自动推断 */
        val AUTO = TimePlan()
    }
}

/** 解析后真正要写进去的值，null = 这一项不动 */
data class TargetTimes(
    val shot: LocalDateTime? = null,
    val modify: LocalDateTime? = null
) {
    val hasWork: Boolean get() = shot != null || modify != null
}

data class PhotoItem(
    val file: File,
    /**
     * 文件里现存的拍摄时间。
     *
     * 照片来自 EXIF 的 DateTimeOriginal / Digitized / DateTime（第一个能解析的）；
     * **视频来自 MP4 容器 moov/mvhd 的 creation_time**，语义一样，只是存放位置不同。
     */
    val exifTime: LocalDateTime?,
    /** 文件系统修改时间（mtime），相册时间线实际按它排序 */
    val mediaModify: LocalDateTime?,
    val hasGps: Boolean,
    /** 推断出的时间（不含整体平移） */
    val guessTime: LocalDateTime?,
    val guessSource: TimeSource,
    val guessNote: String?,
    /** 该格式能否写入文件内部的拍摄时间（照片=EXIF，视频=mvhd；HEIC/MKV 不行，但仍可改修改时间） */
    val writable: Boolean,
    /** 用户手动方案，默认走自动推断 */
    val plan: TimePlan = TimePlan.AUTO,
    val sizeBytes: Long = 0L,
    /** 拍摄参数（设备/曝光/尺寸/位置），网格与详情页都要显示 */
    val params: ShootingParams = ShootingParams(),
    /** 是视频：缩略图要从视频里抽帧，详情页可播放，且没有 GPS */
    val isVideo: Boolean = false,
    /** 是动态照片（JPEG 末尾内嵌短 MP4）：缩略图左下角标记并在详情页支持播放 */
    val isMotionPhoto: Boolean = false,
    /** 是动图（GIF / 动态 WebP）：缩略图左下角显示 GIF 图标角标，详情页自动循环播放 */
    val isAnimated: Boolean = false,
    /** 轻量视觉指纹（dHash + 色彩签名），按需提取并随索引缓存持久化 */
    val visualSig: VisualSig? = null
) {
    val path: String get() = file.absolutePath
    val name: String get() = file.name

    /** 视频时长（毫秒），照片为 0 */
    val durationMs: Long get() = params.durationMs

    /** 所属相册目录。按文件夹分相册加载时靠它筛选 */
    val dirPath: String get() = file.parent.orEmpty()
    val needsExif: Boolean get() = exifTime == null

    /** 相册里该把这张排在哪一天：优先拍摄时间，其次文件修改时间 */
    val displayTime: LocalDateTime? get() = exifTime ?: mediaModify

    /**
     * 拍摄时间与修改时间相差多少秒（修改时间 − 拍摄时间）。
     * 任一为空返回 null —— 缺其中一个是另一类问题，不算「不一致」。
     */
    val shotModifyDiffSeconds: Long?
        get() {
            val shot = exifTime ?: return null
            val mod = mediaModify ?: return null
            return java.time.Duration.between(shot, mod).seconds
        }

    /**
     * 两个时间是否不一致。
     *
     * 不能拿 `!=` 判：相机原图两者本来就差一两秒（快门那一刻写盘，再叠加
     * FAT32 的 2 秒粒度）。这里容忍 [SHOT_MODIFY_TOLERANCE_SECONDS]，
     * 超过就说明这张在相册时间线里的位置不是它该在的位置。
     */
    val timesInconsistent: Boolean
        get() {
            val diff = shotModifyDiffSeconds ?: return false
            return kotlin.math.abs(diff) > SHOT_MODIFY_TOLERANCE_SECONDS
        }

    /** 分组用的年月键，如 2019-04 */
    val monthKey: String
        get() = displayTime?.let { "%04d-%02d".format(it.year, it.monthValue) } ?: "未知时间"

    companion object {
        /**
         * 判断「拍摄 / 修改时间不一致」的容差：1 分钟。
         *
         * 秒级差异是正常的（快门与写盘同一秒，加上 FAT32 的 2 秒粒度），
         * 超过 1 分钟就是两件不同的事：EXIF 记的是按下快门的那一刻，
         * mtime 记的是文件落到这台手机上的时刻。
         */
        const val SHOT_MODIFY_TOLERANCE_SECONDS = 60L
    }
}

/**
 * 网格按什么粒度分表头。
 *
 * 由列数推导，而不是由用户另外选一次：
 *  - 16 列（缩到极小）→ 年
 *  - 8 列 → 月
 *  - 4 / 5 列（图大、要慢慢看）→ 日
 */
enum class GroupMode { NONE, YEAR, MONTH, DAY }

/** 列数 → 分组粒度。纯函数，单测用 */
fun groupModeOf(columns: Int): GroupMode = when {
    columns >= 16 -> GroupMode.YEAR
    columns >= 8 -> GroupMode.MONTH
    columns >= 1 -> GroupMode.DAY
    else -> GroupMode.NONE
}

/**
 * 相册里的排序方式（顶部那个箭头按钮弹出的菜单）。
 *
 * 只决定「看图时的顺序」，不动文件、不动筛选；网格和详情页左右翻页共用同一份顺序。
 *
 * @param descFirst 换成这一项时用的默认方向（true = 从新到旧 / 从大到小 / Z→A 的反面）
 * @param byMonth 是否按月份插表头。按名称/大小排出来的顺序跨月，再插月份分组只会更乱
 */
enum class SortKey(
    val label: String,
    val descFirst: Boolean,
    val byMonth: Boolean
) {
    ADDED("添加时间", true, true),
    SHOT("拍摄时间", true, true),
    NAME("文件名称", true, false),
    SIZE("文件大小", true, false),
    SIMILAR("相似程度", true, false);

    /** 是否使用当前列表的升降序方向来决定批量重命名/递进时间的先后顺序 */
    fun usesGridDirectionForBatchOrder(): Boolean =
        this == SHOT || this == ADDED || this == NAME

    /** 参与排序的时间值；NAME / SIZE / SIMILAR 不按时间排 */
    fun timeOf(p: PhotoItem): LocalDateTime? = when (this) {
        ADDED -> p.mediaModify
        SHOT -> p.displayTime
        else -> null
    }

    fun comparator(desc: Boolean): Comparator<PhotoItem> = when (this) {
        ADDED, SHOT -> {
            val byTime = Comparator<PhotoItem> { a, b ->
                val x = timeOf(a)
                val y = timeOf(b)
                when {
                    x == null && y == null -> 0
                    // 没有时间的永远沉底：方向反了也不该把「未知时间」翻到最上面
                    x == null -> 1
                    y == null -> -1
                    desc -> y.compareTo(x)
                    else -> x.compareTo(y)
                }
            }
            byTime.then(if (desc) NAME_TIE_DESC else NAME_TIE)
        }

        NAME -> Comparator<PhotoItem> { a, b ->
            a.name.compareTo(b.name, ignoreCase = true)
        }.let { if (desc) it.reversed() else it }.then(PATH_TIE)

        SIZE -> Comparator<PhotoItem> { a, b ->
            a.sizeBytes.compareTo(b.sizeBytes)
        }.let { if (desc) it.reversed() else it }.then(NAME_TIE)

        // 全局相似排序由 VisualSimilarity.computeGlobalClusterRanks 提前算好位置表，
        // 这里兜底保留两两比较器给封面选择器等轻量列表使用
        SIMILAR -> Comparator<PhotoItem> { a, b ->
            val sa = a.visualSig
            val sb = b.visualSig
            when {
                sa == null && sb == null -> 0
                sa == null -> 1
                sb == null -> -1
                else -> {
                    val c = sa.dHash.compareTo(sb.dHash)
                    if (desc) -c else c
                }
            }
        }.then(NAME_TIE)
    }

    /**
     * 分组键；空串 = 这一项不分组。
     *
     * 分到「年 / 月 / 日」哪一级由网格列数决定（见 [groupModeOf]）：格子越大分得越细，
     * 否则四列时一个月只有一个表头，中间几百张照片全挤在一起没有时间感。
     */
    fun groupOf(p: PhotoItem, mode: GroupMode = GroupMode.MONTH): String {
        if (!byMonth || mode == GroupMode.NONE) return ""
        val t = timeOf(p) ?: return "未知时间"
        // 不用 `"%04d-%02d-%02d".format(...)`：它内部要建 Formatter、走 Locale，
        // 单次两三微秒，一万张就是二三十毫秒 —— 而分组键每次重组都会全量重算一遍。
        // 这里直接拼，量级差十倍。
        return when (mode) {
            GroupMode.YEAR -> pad4(t.year)
            GroupMode.MONTH -> buildString {
                append(pad4(t.year)); append('-'); appendPad2(t.monthValue)
            }
            GroupMode.DAY -> buildString {
                append(pad4(t.year)); append('-'); appendPad2(t.monthValue)
                append('-'); appendPad2(t.dayOfMonth)
            }
            GroupMode.NONE -> ""
        }
    }

    private fun pad4(v: Int): String = when {
        v >= 1000 -> v.toString()
        v >= 100 -> "0$v"
        v >= 10 -> "00$v"
        else -> "000$v"
    }

    private fun StringBuilder.appendPad2(v: Int) {
        if (v < 10) append('0')
        append(v)
    }

    private companion object {
        /**
         * 并列时的兜底顺序。
         *
         * 都写成复用比较器、不做 `lowercase()`：排序在每次重组都会跑一遍，
         * 一两千张的相册里，逐次比较都分配一个字符串是纯浪费。
         */
        val NAME_TIE = Comparator<PhotoItem> { a, b ->
            a.name.compareTo(b.name, ignoreCase = true)
        }
        val NAME_TIE_DESC = Comparator<PhotoItem> { a, b ->
            b.name.compareTo(a.name, ignoreCase = true)
        }
        val PATH_TIE = Comparator<PhotoItem> { a, b -> a.path.compareTo(b.path) }
    }
}

enum class PhotoFilterGroup {
    /** 拍摄时间相关异常 */
    TIME,
    /** 位置来源与缺失状态 */
    LOCATION
}

enum class PhotoFilter(val label: String, val group: PhotoFilterGroup) {
    NO_EXIF("缺拍摄时间", PhotoFilterGroup.TIME),
    INCONSISTENT("拍摄≠修改时间", PhotoFilterGroup.TIME),
    NO_GPS("缺位置信息", PhotoFilterGroup.LOCATION),

    /**
     * 坐标是上次批量补全时推断出来的。
     *
     * 单独列一档是有必要的：推断出来的位置和原图坐标在相册里长得一模一样，
     * 不把两类分开，用户没法抽查「补得对不对」，也没法把补错的那批挑出来。
     */
    INFERRED_GPS("非原生位置", PhotoFilterGroup.LOCATION);

    /**
     * 单一条件对一张照片的匹配判断。
     *
     * 抽成纯函数，列表过滤、全选范围、切换清理共用同一套规则。
     */
    fun matches(p: PhotoItem): Boolean = when (this) {
        NO_EXIF -> p.exifTime == null
        INCONSISTENT -> p.timesInconsistent
        // 视频没有 EXIF GPS，列出来只是噪音（写 GPS 也不支持）
        NO_GPS -> !p.hasGps && !p.isVideo
        // 只认推断标记，原图的 GPS 不算
        INFERRED_GPS -> p.params.gpsSourceLabel != null
    }

    companion object {
        /**
         * 多条件筛选（不设「全部」，未选中任何条件时直接展示全量）：
         * 同一维度内取并集（OR），跨维度之间取交集（AND）。
         */
        fun matchesFilters(p: PhotoItem, filters: Set<PhotoFilter>): Boolean {
            if (filters.isEmpty()) return true
            val timeFilters = filters.filter { it.group == PhotoFilterGroup.TIME }
            val locFilters = filters.filter { it.group == PhotoFilterGroup.LOCATION }
            val timeOk = timeFilters.isEmpty() || timeFilters.any { it.matches(p) }
            val locOk = locFilters.isEmpty() || locFilters.any { it.matches(p) }
            return timeOk && locOk
        }

        /**
         * 分面计数：计算某维度各选项数量时保留另一维度已选条件，便于预判组合结果数。
         */
        fun countsFor(items: List<PhotoItem>, active: Set<PhotoFilter>): Map<PhotoFilter, Int> {
            val activeTime = active.filter { it.group == PhotoFilterGroup.TIME }
            val activeLoc = active.filter { it.group == PhotoFilterGroup.LOCATION }
            val counts = IntArray(entries.size)
            for (p in items) {
                val otherLocOk = activeLoc.isEmpty() || activeLoc.any { it.matches(p) }
                val otherTimeOk = activeTime.isEmpty() || activeTime.any { it.matches(p) }
                for ((idx, f) in entries.withIndex()) {
                    val groupOk = if (f.group == PhotoFilterGroup.TIME) otherLocOk else otherTimeOk
                    if (groupOk && f.matches(p)) counts[idx]++
                }
            }
            return entries.indices.associate { entries[it] to counts[it] }
        }
    }
}

/** 本地时间 → 毫秒时间戳，统一走系统时区 */
fun LocalDateTime.toEpochMillis(): Long =
    atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

/** 毫秒时间戳 → 本地时间 */
fun Long.toLocalDateTime(): LocalDateTime =
    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(this), java.time.ZoneId.systemDefault())

/**
 * 「全选 / 全不选」：只动**当前筛选下看得见的**那些项，看不见的选中原样保留。
 *
 * 抽成纯函数是因为这里踩过一次坑：`if (on) selection - visible else selection` 写反了，
 * 取消勾选时算出来还是原集合，于是「全不选」按了没反应。
 */
fun selectAllIn(selection: Set<String>, visible: Collection<String>, on: Boolean): Set<String> =
    if (on) selection + visible else selection - visible

/**
 * 保持勾选顺序的选中状态。
 *
 * - [paths]：按先后顺序记录的路径列表；
 * - [bySelectAll]：当前选择是否由「全选」产生（含全选后只做了个别取消）。
 *   全选时会直接按当前网格顺序 [visibleOrdered] 重建列表并显示统一 `✓`，
 *   避免此前长按进入多选的那张照片插队到第 1 位。
 */
data class OrderedSelection(
    val paths: List<String> = emptyList(),
    val bySelectAll: Boolean = false
) {
    val pathSet: Set<String> = if (paths.isEmpty()) emptySet() else LinkedHashSet(paths)
    val isEmpty: Boolean get() = paths.isEmpty()
    val size: Int get() = paths.size

    fun enterWith(path: String): OrderedSelection =
        OrderedSelection(paths = listOf(path), bySelectAll = false)

    fun toggle(path: String, on: Boolean): OrderedSelection {
        if (on) {
            if (path in pathSet) return this
            return OrderedSelection(paths = paths + path, bySelectAll = false)
        }
        if (path !in pathSet) return this
        val next = paths.filter { it != path }
        return OrderedSelection(paths = next, bySelectAll = bySelectAll && next.isNotEmpty())
    }

    /**
     * 全选 / 全不选（只作用于当前可见列表 [visibleOrdered]）：
     * - 全选：不可见的已有选中保留在前，当前可见项严格按 [visibleOrdered] 原有顺序排列；
     * - 全不选：仅移除当前可见项，保留被筛选挡住的已有选中及其顺序。
     */
    fun selectAllVisible(visibleOrdered: List<String>, on: Boolean): OrderedSelection {
        if (visibleOrdered.isEmpty()) return this
        val visibleSet = HashSet<String>(visibleOrdered.size * 2).apply { addAll(visibleOrdered) }
        val hidden = paths.filter { it !in visibleSet }
        return if (on) {
            val next = ArrayList<String>(hidden.size + visibleOrdered.size)
            next.addAll(hidden)
            next.addAll(visibleOrdered)
            OrderedSelection(paths = next, bySelectAll = true)
        } else {
            OrderedSelection(paths = hidden, bySelectAll = bySelectAll && hidden.isNotEmpty())
        }
    }

    fun withOrderedPaths(orderedPaths: List<String>, bySelectAll: Boolean = false): OrderedSelection {
        if (orderedPaths.isEmpty()) return OrderedSelection()
        val deduped = ArrayList<String>(orderedPaths.size)
        val seen = HashSet<String>(orderedPaths.size * 2)
        for (p in orderedPaths) {
            if (seen.add(p)) deduped.add(p)
        }
        return OrderedSelection(paths = deduped, bySelectAll = bySelectAll)
    }

    fun pruneTo(keeping: Set<String>): OrderedSelection {
        if (paths.isEmpty()) return this
        val next = paths.filter { it in keeping }
        return if (next.size == paths.size) this
        else OrderedSelection(paths = next, bySelectAll = bySelectAll && next.isNotEmpty())
    }

    fun remapPaths(oldToNew: Map<String, String>): OrderedSelection {
        if (paths.isEmpty() || oldToNew.isEmpty()) return this
        var changed = false
        val out = ArrayList<String>(paths.size)
        val seen = HashSet<String>(paths.size * 2)
        for (p in paths) {
            val np = oldToNew[p] ?: p
            if (np != p) changed = true
            if (seen.add(np)) out.add(np)
        }
        return if (changed) copy(paths = out) else this
    }
}
