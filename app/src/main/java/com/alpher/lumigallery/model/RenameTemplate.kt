package com.alpher.lumigallery.model

import com.alpher.lumigallery.file.MediaExt
import java.time.LocalDateTime

/**
 * 批量重命名的模板引擎（纯 JVM，可单测）。
 *
 * 为什么不用 `DateTimeFormatter.ofPattern`：
 *  1. 用户会把 `IMG_` 当字面量写进去，可 `I`是 ISO 周、`M` 是月份、`G` 是纪元 ——
 *     这些字母在 Java 的模式里全是保留字，不转义直接抛 `IllegalArgumentException`；
 *  2. 用户心里的 `mm` 是「月」（`yyyy-mm-dd` 是绝大多数人写日期的方式），
 *     而 Java 里 `m` 是分钟、`MM` 才是月，照搬过去会得到「2024-01-05」变成「2024-00-05」这类静默错误。
 *
 * 所以这里自己切词：只认 `y M m d H h s` 这几个字母，其余字符（包括中文、下划线、点、横线）
 * 一律原样保留为字面量；`m` 的歧义按位置消解 —— **第一个 `H`（小时）之前是月，之后是分钟**。
 * 这样 `yyyy-mm-dd` 得到月，`yyyy-MM-dd HH:mm:ss` 里前一个 mm 是月、后一个是分钟，
 * 默认模板 `IMG_yyyyMMdd_HHmmss` 同样成立。
 */
object RenameTemplate {

    /** 默认模板：IMG_年月日_时分秒 */
    const val DEFAULT = "IMG_yyyyMMdd_HHmmss"

    /** 对话框里的两个现成选择。都带 `IMG_` 前缀，视频才能自动换成 `VID_` */
    val PRESETS = listOf(
        "IMG_yyyyMMdd_HHmmss",
        "IMG_yyyy-MM-dd-HH-mm-ss"
    )

    /**
     * 照片前缀 → 视频前缀（键是小写，值也用小写，输出时按原词大小写风格还原）。
     *
     * 只列常见相机/手机的照片前缀：认出来才换，认不出来就原样保留 ——
     * 用户写的模板不该被我们擅自改写。
     */
    private val VIDEO_PREFIX = mapOf(
        "img" to "vid",
        "image" to "video",
        "photo" to "video",
        "picture" to "video",
        "dsc" to "vid",
        "pxl" to "vid",
        "dcim" to "vid"
    )

    /** 前缀词：连续的 ASCII 字母 */
    private val PREFIX_WORD = Regex("[A-Za-z]+")

    /** 认识的格式字母（大小写不敏感；M 和 m 同义，靠位置区分月/分钟） */
    private const val LETTERS = "yMdHhms"

    enum class Field { YEAR, MONTH, DAY, HOUR, MINUTE, SECOND }

    sealed interface Seg {
        data class Lit(val text: String) : Seg
        data class Fld(val field: Field, val width: Int) : Seg
    }

    /** 解析好的模板 */
    data class Parsed(val source: String, val segs: List<Seg>) {
        val hasField: Boolean get() = segs.any { it is Seg.Fld }
    }

    // ------------------------------------------------------------ 解析

    /**
     * 解析模板。
     *
     * @return 失败时 `exceptionOrNull()?.message` 是给用户看的中文原因
     */
    fun parse(template: String): Result<Parsed> {
        if (template.isBlank()) return Result.failure(IllegalArgumentException("模板不能为空"))
        if (template.contains('/') || template.contains('\\')) {
            return Result.failure(IllegalArgumentException("模板里不能有 / 或 \\（会被当成目录）"))
        }
        if (template.length > 120) {
            return Result.failure(IllegalArgumentException("模板太长了（最多 120 个字符）"))
        }

        val segs = ArrayList<Seg>(template.length)
        val lit = StringBuilder()
        var sawHour = false
        var i = 0
        while (i < template.length) {
            val c = template[i]
            if (c.lowercaseChar() !in LETTERS) {
                lit.append(c)
                i++
                continue
            }
            // 连续的同一个字母算一个字段：yyyy / MM / dd / HH / mm / ss
            var j = i
            while (j < template.length && template[j].lowercaseChar() == c.lowercaseChar()) j++
            val width = (j - i).coerceAtMost(6)

            // 单字母且夹在英文单词里，说明它是普通文字而不是格式符。
            // 必须挡掉：默认模板里的 `IMG_` 中间那个 M，按格式字母解释就变成「月」了。
            val inWord = width == 1 && (
                (i > 0 && template[i - 1].asciiLetter()) ||
                    (j < template.length && template[j].asciiLetter())
                )

            val field = if (inWord) null else when (c.lowercaseChar()) {
                'y' -> Field.YEAR
                'm' -> if (sawHour) Field.MINUTE else Field.MONTH
                'd' -> Field.DAY
                'h' -> { sawHour = true; Field.HOUR }
                's' -> Field.SECOND
                else -> null
            }
            if (field != null) {
                if (lit.isNotEmpty()) { segs.add(Seg.Lit(lit.toString())); lit.setLength(0) }
                segs.add(Seg.Fld(field, width))
            } else {
                lit.append(template, i, j)
            }
            i = j
        }
        if (lit.isNotEmpty()) segs.add(Seg.Lit(lit.toString()))

        val parsed = Parsed(template, segs)
        if (!parsed.hasField) {
            return Result.failure(IllegalArgumentException("模板里至少要有一个时间字段，比如 yyyyMMdd"))
        }
        return Result.success(parsed)
    }

    // ------------------------------------------------------------ 生成

    /** 按模板生成文件名主干（**不含扩展名**），非法字符已替换 */
    fun format(parsed: Parsed, time: LocalDateTime): String = sanitize(buildString {
        parsed.segs.forEach { seg ->
            when (seg) {
                is Seg.Lit -> append(seg.text)
                is Seg.Fld -> append(value(seg.field, seg.width, time))
            }
        }
    })

    /** 一步到位：解析 + 生成；模板非法时返回 null */
    fun format(template: String, time: LocalDateTime): String? =
        parse(template).getOrNull()?.let { format(it, time) }

    /**
     * 视频用的模板：把**开头那一段可识别的照片前缀**换成视频前缀。
     *
     * 这样用户只需要填一套模板（`IMG_yyyyMMdd_HHmmss`），同一个相册里混着照片和视频批量改名时，
     * 照片出 `IMG_20240305_090708.jpg`、视频出 `VID_20240305_090708.mp4`。
     *
     * 三条边界：
     *  - 只看**第一个时间字段之前**的字面量。`2024_IMG_yyy` 这种 IMG 在中间的不动（那不是前缀）；
     *  - 只认 [VIDEO_PREFIX] 里的词，其余（`Screenshot_`、`拍照_`）原样保留 —— 不擅自改写用户模板；
     *  - 模板本身没有前缀（`yyyy-MM-dd`）时原样返回。此时照片和视频同名但扩展名不同，
     *    本来就不冲突，硬塞一个 `VID_` 反而会打乱用户想要的 `2024-03-05` 这种纯日期名。
     */
    fun videoVariant(template: String): String {
        val parsed = parse(template).getOrNull() ?: return template

        val headEnd = parsed.segs.indexOfFirst { it is Seg.Fld }
            .let { if (it < 0) parsed.segs.size else it }
        val head = buildString {
            for (i in 0 until headEnd) (parsed.segs[i] as? Seg.Lit)?.let { append(it.text) }
        }
        if (head.isEmpty()) return template

        val m = PREFIX_WORD.find(head) ?: return template
        val want = VIDEO_PREFIX[m.value.lowercase()] ?: return template

        val replaced = head.replaceRange(m.range.first, m.range.last + 1, matchCase(m.value, want))
        // head 就是 template 的前缀（parse 顺序切词、字面量原样保留），后面接上剩下的字段段
        return replaced + template.substring(head.length)
    }

    /** 让替换词跟着原词的大小写风格：IMG→VID、img→vid、Img→Vid */
    private fun matchCase(sample: String, word: String): String = when {
        sample.all { !it.isLetter() || it.isUpperCase() } -> word.uppercase()
        sample.all { !it.isLetter() || it.isLowerCase() } -> word.lowercase()
        sample.first().isUpperCase() -> word.replaceFirstChar { it.uppercaseChar() }
        else -> word
    }

    private fun value(f: Field, width: Int, t: LocalDateTime): String = when (f) {
        // yy 才是两位年份；单个 y 和 yyyy 一样给四位（Java 里 y 也是四位）
        Field.YEAR -> if (width == 2) pad(t.year % 100, 2) else pad(t.year, 4)
        Field.MONTH -> pad(t.monthValue, width.coerceIn(1, 2))
        Field.DAY -> pad(t.dayOfMonth, width.coerceIn(1, 2))
        Field.HOUR -> pad(t.hour, width.coerceIn(1, 2))
        Field.MINUTE -> pad(t.minute, width.coerceIn(1, 2))
        Field.SECOND -> pad(t.second, width.coerceIn(1, 2))
    }

    private fun pad(v: Int, width: Int): String = v.toString().padStart(width, '0')

    /** 只把 ASCII 字母当「单词」的一部分；中文年月日不该影响字段判断 */
    private fun Char.asciiLetter(): Boolean = code < 128 && isLetter()

    // ------------------------------------------------------------ 清洗与去重

    /** 文件名里不能出现的字符（FAT32/exFAT 最严格，Android 共享存储也走这一套） */
    private const val ILLEGAL = "\\:*?\"<>|"

    /**
     * 把生成结果洗成能落盘的文件名主干。
     * `:` 换成 `-`（`HH:mm:ss` 这种写法太常见，换成 `-` 还能看出是时分秒），其余非法字符换 `_`。
     */
    fun sanitize(raw: String): String {
        val sb = StringBuilder(raw.length)
        raw.forEach { c ->
            sb.append(
                when {
                    c == ':' -> '-'
                    c in ILLEGAL -> '_'
                    c.code < 0x20 || c.code == 0x7F -> '_'
                    else -> c
                }
            )
        }
        // Android 不允许结尾是点或空格；开头的点会变隐藏文件
        return sb.toString().trim().trim('.', ' ', '\t')
    }

    /** 主干 + 扩展名；扩展名为空时不加点 */
    fun withExt(base: String, ext: String): String =
        if (ext.isBlank()) base else "$base.$ext"

    /**
     * 剥掉主干末尾**自带**的扩展名。
     *
     * 扩展名永远来自真实文件（`f.extension`），模板只该负责主干。但用户很容易把模板
     * 写成完整文件名 —— `IMG_yyyyMMdd_HHmmss.3gp` —— 于是生成的主干已经带 `.3gp`，
     * 再拼一次真实扩展名就成了 `IMG_….3gp.mp4` 这种双后缀。反过来文件是 3gp 而模板写了
     * `.mp4` 时，也会变成 `IMG_….mp4.3gp`：名字错了，相册/播放器也认不出格式。
     *
     * 判定要保守，只剥两种：
     *  1. 与真实扩展名相同的（大小写不敏感）—— 用户重复写了一遍；
     *  2. 已知媒体扩展名（`MediaExt.isMedia`）—— 用户写的是别的格式。
     *
     * 这样 `IMG_2024.03.05` 里的 `.05`（点分日期）不会被当成扩展名剥掉。
     */
    fun stripKnownExt(base: String, ext: String): String {
        val dot = base.lastIndexOf('.')
        // dot == 0 是 .jpg 这种隐藏文件形态，交给 uniqueName 的空主干兜底，不在这里动
        if (dot <= 0 || dot == base.length - 1) return base
        val tail = base.substring(dot + 1)
        val looksLikeExt = tail.equals(ext, ignoreCase = true) ||
            MediaExt.isMedia(tail.lowercase())
        return if (looksLikeExt) base.substring(0, dot) else base
    }

    /**
     * 取一个不撞名的文件名。
     *
     * 基名本身优先；撞了就依次试 `_001`、`_002`……（3 位补零，999 张内严格保持字典序）。
     */
    fun uniqueName(base: String, ext: String, exists: (String) -> Boolean): String {
        // 先剥掉模板里自带的扩展名，保证最终**只有一个**扩展名，且是文件本来的那个
        val safeBase = stripKnownExt(base, ext).ifBlank { "IMG" }
        val first = withExt(safeBase, ext)
        if (!exists(first)) return first
        for (n in 1..9999) {
            val suffix = n.toString().padStart(3, '0')
            val candidate = withExt("${safeBase}_$suffix", ext)
            if (!exists(candidate)) return candidate
        }
        // 一万个同名几乎不可能；真到了就加时间戳兜底，别死循环
        return withExt("${safeBase}_${System.currentTimeMillis()}", ext)
    }

    /**
     * 为批量重命名分配不冲突的目标文件名（且不回填历史断档、跨扩展名共享序号）：
     * 若目录中已存在 `base.*` 或 `base_NNN.*`（3~4 位序号），
     * 则直接从「现有最大序号 + 1」顺延，确保同一时刻不同后缀/扩展名的照片也严格按勾选顺序递增。
     */
    fun nextUniqueName(base: String, ext: String, existingLowerNames: Set<String>): String {
        val safeBase = stripKnownExt(base, ext).ifBlank { "IMG" }
        val safeBaseLower = safeBase.lowercase()
        val numberedPrefixLower = "${safeBaseLower}_"

        var hasAnyExisting = false
        var maxSeq = -1
        for (name in existingLowerNames) {
            val dotIdx = name.lastIndexOf('.')
            val stem = if (dotIdx > 0) name.substring(0, dotIdx) else name
            if (stem == safeBaseLower) {
                hasAnyExisting = true
                if (maxSeq < 0) maxSeq = 0
                continue
            }
            if (!stem.startsWith(numberedPrefixLower)) continue
            val seqPart = stem.substring(numberedPrefixLower.length)
            if (seqPart.length in 3..4 && seqPart.all { it in '0'..'9' }) {
                val seq = seqPart.toIntOrNull() ?: continue
                if (seq in 1..9999) {
                    hasAnyExisting = true
                    if (seq > maxSeq) maxSeq = seq
                }
            }
        }

        if (!hasAnyExisting) {
            return withExt(safeBase, ext)
        }
        val usedStemsLower = HashSet<String>(existingLowerNames.size * 2)
        for (name in existingLowerNames) {
            val dotIdx = name.lastIndexOf('.')
            usedStemsLower.add(if (dotIdx > 0) name.substring(0, dotIdx) else name)
        }
        for (n in (maxSeq + 1).coerceAtLeast(1)..9999) {
            val suffix = n.toString().padStart(3, '0')
            val candidateStemLower = "${safeBaseLower}_$suffix"
            if (candidateStemLower !in usedStemsLower) {
                return withExt("${safeBase}_$suffix", ext)
            }
        }
        return withExt("${safeBase}_${System.currentTimeMillis()}", ext)
    }

    /** 给用户看的字段说明 */
    fun helpText(): String = listOf(
        "yyyy 年（4 位）· yy 年（2 位）",
        "MM 或 mm 月 · dd 日",
        "HH 时（24 小时制）· mm 分 · ss 秒",
        "放在第一个 HH 之前的 mm 当「月」，之后的当「分」",
        "其它字符原样保留：IMG_ 、-_ 、空格、中文都可以"
    ).joinToString("\n")

    /**
     * 提取文件名前缀（首个数字前的字母/中文等主干词，去掉末尾 `_` / `-` / 空格）。
     * 如 `IMG_20240501.jpg` → `"IMG"`、`MVIMG_20240501.jpg` → `"MVIMG"`、`20240501.jpg` → `""`。
     */
    fun namePrefix(filename: String): String {
        val base = filename.substringBeforeLast('.')
        var end = 0
        while (end < base.length && !base[end].isDigit()) end++
        return base.substring(0, end).trimEnd('_', '-', ' ', '.')
    }

    /**
     * 按前缀名（及媒体类型）去重挑选预览样本：
     * - 当批次里存在多种前缀或混合照片/动态照片/视频时，每种各显示一条（最多 [maxItems] 条）；
     * - 仅有一种前缀时最多展示 2 条即可。
     */
    fun <T> pickPreviewByPrefix(
        items: List<T>,
        nameOf: (T) -> String,
        kindOf: (T) -> Int = { 0 },
        maxItems: Int = 8
    ): List<T> {
        if (items.isEmpty()) return emptyList()
        val seen = HashSet<Pair<Int, String>>()
        val picked = ArrayList<T>(minOf(items.size, maxItems))
        for (item in items) {
            val key = kindOf(item) to namePrefix(nameOf(item)).lowercase()
            if (seen.add(key)) {
                picked.add(item)
                if (picked.size >= maxItems) break
            }
        }
        if (picked.size == 1 && items.size > 1) {
            picked.add(items[1])
        }
        return picked
    }
}
