package com.alpher.phototime

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore

/**
 * 把生成的 GPX 落到「下载/时光修复机/」。
 *
 * 用 MediaStore 而不是拼 `/sdcard/Download/...` 路径：前者不需要任何存储权限
 * （API 29+ 就能直接往 Downloads 写），后者得先去申请「所有文件访问权限」。
 * 落到下载目录还有个好处 —— 文件管理器、两步路的导入界面都能直接看到。
 */
object TrailFile {

    private const val SUB_DIR = "时光修复机"

    /** @return 给人看的位置，失败返回 null */
    fun save(ctx: Context, fileName: String, xml: String): String? {
        val resolver = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/gpx+xml")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUB_DIR")
        }
        val uri = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return null

        val ok = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(xml.toByteArray(Charsets.UTF_8))
                true
            } ?: false
        }.getOrDefault(false)

        if (!ok) {
            // 写失败要把半截的空行删掉，否则下载目录里会留一个 0 字节的 .gpx
            runCatching { resolver.delete(uri, null, null) }
            return null
        }
        return "${Environment.DIRECTORY_DOWNLOADS}/$SUB_DIR/$fileName"
    }
}
