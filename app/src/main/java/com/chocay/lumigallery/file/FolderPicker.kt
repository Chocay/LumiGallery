package com.chocay.lumigallery.file

/**
 * 把系统文件管理器（SAF，`ACTION_OPEN_DOCUMENT_TREE`）选中的文件夹
 * 换算成**文件路径**。
 *
 * 这个 app 读写照片走的是直接文件访问（`MANAGE_EXTERNAL_STORAGE`），
 * 索引用的是 `File(rootPath)`，所以需要的是 `/storage/emulated/0/DCIM/Camera`
 * 这样的路径，而不是 `content://...` URI。SAF 在这里只当「目录选择器」用，
 * 拿到路径之后仍然走原来的文件链，不引入 DocumentFile 那一套读写。
 *
 * URI 长这样：
 *
 * ```
 * content://com.android.externalstorage.documents/tree/primary%3ADCIM%2FCamera
 * content://com.android.externalstorage.documents/tree/primary%3A
 * content://com.android.externalstorage.documents/tree/0123-4567%3APictures
 * ```
 *
 * `/tree/` 后面那段是 tree document id：`卷名:相对路径`。
 * 内部存储卷叫 `primary`，外置 SD 卡卷名是卷的 UUID（FAT 序列号）。
 *
 * 全部是字符串处理，不碰 Android API，可以直接单测。
 */
object FolderPicker {

    /**
     * @param uriText `Uri.toString()`
     * @param base    内部存储根，通常是 `Environment.getExternalStorageDirectory()`
     * @return 绝对路径；解析不出来（比如从「下载内容」提供程序选的虚拟目录）返回 null
     */
    fun pathFromTreeUri(uriText: String, base: String): String? {
        if (uriText.isBlank()) return null
        val marker = "/tree/"
        val start = uriText.indexOf(marker)
        if (start < 0) return null
        val tail = uriText.substring(start + marker.length)
        // tree document id 到第一个 / 或 ? 为止；后面可能还挂 /document/... 之类
        val rawId = tail.substringBefore('?').substringBefore('/')
        if (rawId.isEmpty()) return null
        val id = percentDecode(rawId)
        val colon = id.indexOf(':')
        if (colon <= 0) return null

        val volume = id.substring(0, colon)
        val rel = id.substring(colon + 1).trim('/').replace('\\', '/')
        val root = base.trimEnd('/')

        return when {
            volume.equals("primary", ignoreCase = true) ->
                if (rel.isEmpty()) root else "$root/$rel"

            // 少数 ROM 的 document id 直接就是完整路径（raw:/storage/...）
            volume.equals("raw", ignoreCase = true) ->
                if (rel.isEmpty()) null else if (rel.startsWith("/")) rel else "/$rel"

            // 外置 SD 卡：卷名就是 /storage 下的目录名
            volume.isNotBlank() ->
                if (rel.isEmpty()) "/storage/$volume" else "/storage/$volume/$rel"

            else -> null
        }
    }

    /**
     * 只解 `%XX`，按 **UTF-8** 还原字节。
     *
     * 不用 `URLDecoder`：它会把 `+` 变成空格（路径里可能真有加号），
     * 而且按字节拼 `%E4%B8%AD` 这类中文时，逐字节 append 成 char 会变成乱码。
     */
    private fun percentDecode(s: String): String {
        if (s.indexOf('%') < 0) return s
        val out = java.io.ByteArrayOutputStream(s.length)
        var i = 0
        while (i < s.length) {
            if (s[i] == '%' && i + 2 < s.length) {
                val hi = Character.digit(s[i + 1], 16)
                val lo = Character.digit(s[i + 2], 16)
                if (hi >= 0 && lo >= 0) {
                    out.write((hi shl 4) or lo)
                    i += 3
                    continue
                }
            }
            // 按 code point 走，遇到 emoji 之类的代理对也不会被拆坏
            val cp = s.codePointAt(i)
            out.write(String(Character.toChars(cp)).toByteArray(Charsets.UTF_8))
            i += Character.charCount(cp)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }
}
