package com.alpher.lumigallery.file

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import java.io.File

/**
 * 删除照片。
 *
 * 优先走系统的「移到回收站」（`MediaStore.createTrashRequest`，API 30+）：
 * 由系统弹确认框、照片进相册的「最近删除」，30 天内能捞回来。
 * 直接 `File.delete()` 是不可逆的，对照片来说代价太大，所以只在两种情况用它：
 *  1. 文件根本不在媒体库里（回收站管不到它，也没有 uri 可提交）；
 *  2. ROM 不支持 createTrashRequest，只能退化成硬删。
 *
 * 这里是薄薄一层：真正的决策（哪些走回收站、哪些直删）在 [partition]，
 * 那个函数不碰 Android API，单测能跑。
 */
object MediaDeleter {

    private const val TAG = "MediaDeleter"
    private const val CHUNK = 400

    /** 分好的两组：媒体库里有的（可进回收站）和没有的（只能直接删文件） */
    data class Split<T>(
        val inLibrary: Map<String, T>,
        val notInLibrary: List<String>
    ) {
        val isEmpty: Boolean get() = inLibrary.isEmpty() && notInLibrary.isEmpty()
    }

    /**
     * 纯函数：按「媒体库里查没查到」把路径分成两组。
     * 泛型是为了能在 JVM 单测里用 String 代替 Uri。
     */
    fun <T> partition(paths: List<String>, found: Map<String, T>): Split<T> {
        val inLib = LinkedHashMap<String, T>(paths.size * 2)
        val miss = ArrayList<String>(paths.size)
        paths.forEach { p ->
            val v = found[p]
            if (v != null) inLib[p] = v else miss.add(p)
        }
        return Split(inLib, miss)
    }

    /**
     * 按文件路径批量查媒体库里的 uri。
     * 用 `DATA IN (...)` 分块查，别逐张 query —— 一批几十张时差别很大。
     *
     * 照片在 Images 表、视频在 Video 表，必须分开查，否则视频永远「不在库里」、
     * 被降级成硬删，回收站就白有了。
     *
     * @param videoPaths 这批路径里哪些是视频
     */
    @Suppress("DEPRECATION")
    fun lookup(
        ctx: Context,
        paths: List<String>,
        videoPaths: Collection<String> = emptyList()
    ): Map<String, Uri> {
        if (paths.isEmpty()) return emptyMap()
        val videoSet = videoPaths.toHashSet()
        val out = HashMap<String, Uri>(paths.size * 2)
        val resolver = ctx.contentResolver
        val proj = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA)

        paths.groupBy { it in videoSet }.forEach { (isVideo, group) ->
            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            group.chunked(CHUNK).forEach { chunk ->
                val sel = "${MediaStore.MediaColumns.DATA} IN (${chunk.joinToString(",") { "?" }})"
                runCatching {
                    resolver.query(collection, proj, sel, chunk.toTypedArray(), null)?.use { c ->
                        while (c.moveToNext()) {
                            val id = c.getLong(0)
                            val p = c.getString(1) ?: continue
                            out[p] = ContentUris.withAppendedId(collection, id)
                        }
                    }
                }.onFailure { Log.w(TAG, "lookup failed", it) }
            }
        }
        return out
    }

    /**
     * 直接删文件（不在媒体库的那部分）。
     *
     * 删完还要让扫描器跑一遍：媒体库里可能留着一条指向已删文件的记录，
     * 不清理的话相册里会出现一张点不开的空图。
     */
    fun deleteFiles(ctx: Context, paths: List<String>): Int {
        var ok = 0
        paths.forEach { p ->
            val f = File(p)
            val gone = runCatching { f.delete() }.getOrDefault(false)
            if (gone) ok++ else Log.w(TAG, "delete failed: $p")
        }
        if (ok > 0) {
            runCatching {
                MediaScannerConnection.scanFile(ctx, paths.toTypedArray(), null, null)
            }.onFailure { Log.w(TAG, "rescan after delete failed", it) }
        }
        return ok
    }

    /** ROM 不支持回收站时的兜底：直接让 ContentResolver 删掉媒体行（文件一并删） */
    fun deleteViaResolver(ctx: Context, uris: Collection<Uri>): Int =
        uris.sumOf { u -> runCatching { ctx.contentResolver.delete(u, null, null) }.getOrDefault(0) }
}
