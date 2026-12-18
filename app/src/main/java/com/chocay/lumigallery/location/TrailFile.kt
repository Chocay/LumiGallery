package com.chocay.lumigallery.location

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore

import com.chocay.lumigallery.R

/**
 * 把导出的文件写到「下载/<app_name>/」。
 *
 * 用 MediaStore 而不是拼 `/sdcard/Download/...` 路径：前者不需要额外目录写权限
 * （API 29+ 就能直接往 Downloads 写），文件管理器和分享面板也能直接识别。
 */
object TrailFile {

    data class Saved(
        val displayPath: String,
        val uri: Uri
    )

    /** 保存文本文件并返回展示路径 + MediaStore Uri，失败返回 null */
    fun saveTextWithUri(
        ctx: Context,
        fileName: String,
        mimeType: String,
        content: String
    ): Saved? {
        val subDir = ctx.getString(R.string.app_name)
        val resolver = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$subDir")
        }
        val uri = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return null

        val ok = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                true
            } ?: false
        }.getOrDefault(false)

        if (!ok) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }
        return Saved("${Environment.DIRECTORY_DOWNLOADS}/$subDir/$fileName", uri)
    }

    /** @return 给人看的位置，失败返回 null */
    fun save(ctx: Context, fileName: String, xml: String): String? =
        saveTextWithUri(ctx, fileName, "application/gpx+xml", xml)?.displayPath
}
