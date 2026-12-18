package com.chocay.lumigallery.file

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

/**
 * 用别的应用打开这张照片 / 视频。
 *
 * ## 为什么不能直接 `Uri.fromFile`
 *
 * Android 7 起，把 `file://` 塞进 Intent 会直接抛 `FileUriExposedException`
 * （系统认为这是应用在偷偷暴露私有路径）。必须用 FileProvider 换成 `content://`，
 * 并带上 `FLAG_GRANT_READ_URI_PERMISSION` 把读权限临时授予目标应用 ——
 * 授权只对这一次 Intent 有效，退出即失效，不会留下长期后门。
 *
 * MIME 一定要给对：给通配类型的话，部分 ROM 的图片查看器不会出现在候选列表里。
 */
object FileOpen {

    data class Outcome(val ok: Boolean, val message: String?)

    fun open(ctx: Context, path: String): Outcome {
        val f = File(path)
        if (!f.exists()) return Outcome(false, "文件不在了：$path")

        val uri: Uri = runCatching {
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        }.getOrElse {
            return Outcome(false, "没法把这个路径交给别的应用：${it.message ?: "未知原因"}")
        }

        val mime = mimeOf(path)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            ctx.startActivity(Intent.createChooser(view, "打开方式"))
            Outcome(true, null)
        }.getOrElse {
            Outcome(false, "没有能打开 $mime 的应用")
        }
    }

    /** 按扩展名推 MIME；认不出来的按大类兜底 */
    fun mimeOf(path: String): String {
        val ext = File(path).extension.lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: when {
                MediaExt.isVideo(ext) -> "video/*"
                MediaExt.isImage(ext) -> "image/*"
                else -> "*/*"
            }
    }
}
