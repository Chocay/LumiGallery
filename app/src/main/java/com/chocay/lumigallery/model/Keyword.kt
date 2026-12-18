package com.chocay.lumigallery.model

/**
 * 按文件名关键词过滤（纯 JVM，可单测）。
 *
 * 规则很简单，但要明确写下来，否则用户会以为是「模糊搜索」：
 *  - 空格（或中英文逗号）分隔多个关键词，**全部命中才算**（AND）；
 *  - 忽略大小写，中文直接按子串匹配；
 *  - 匹配的是完整文件名（含扩展名），所以搜 `mp4` 等于只看视频、搜 `IMG` 只看原始照片；
 *  - 空输入 = 不过滤（返回全部）。
 *
 * 刻意不做的事：不做通配符、不做正则、不做拼音 —— 相册里的关键词场景就是
 * 「找几个名字里带某词的」，多一层语法只会让人猜不透。
 */
object Keyword {

    /** 把输入切成关键词；分隔符是空白和中英文逗号 */
    fun parse(raw: String): List<String> =
        raw.trim()
            .split(Regex("[\\s,，、]+"))
            .filter { it.isNotBlank() }

    /** [text] 是否命中全部关键词；[keys] 为空时恒 true */
    fun matches(text: String, keys: List<String>): Boolean {
        if (keys.isEmpty()) return true
        val hay = text.lowercase()
        return keys.all { hay.contains(it.lowercase()) }
    }

    /** 便利重载：直接吃用户输入的原始字符串 */
    fun matches(text: String, raw: String): Boolean = matches(text, parse(raw))
}
