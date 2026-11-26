package com.alpher.phototime.file

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import com.alpher.phototime.media.MediaRefresh
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.RenameTemplate
import java.io.File

/**
 * 按拍摄时间批量重命名。
 *
 * 只改文件名（主干），扩展名原样保留、时间一律不碰 —— 相册里的位置和「拍摄时间」都不受影响。
 *
 * 难点不在改名，在于**改了文件名之后媒体库要跟着走**：
 * 一条媒体记录用 `DATA`（绝对路径）指向文件，磁盘上名字变了而记录还是旧路径，
 * 相册里就会出现「一张点不开的空图 + 一张没有 EXIF 的新图」。所以两种改法按优先级：
 *  1. 库里有记录 → 直接 `update(DISPLAY_NAME)`，由 MediaProvider 搬文件。行 id、收藏、DATE_TAKEN 全保留；
 *  2. 没记录（或 update 被 ROM 拒了）→ `File.renameTo`，再让扫描器建新行、删掉指向旧路径的旧行。
 *
 * 去重是「基名_1、_2…」，判断依据是**目录里现存的文件名**（转小写比，兼容 FAT/exFAT 的大小写不敏感），
 * 同一批里前面的改名结果也会进缓存，所以同一个时刻的连拍不会互相覆盖。
 */
object MediaRenamer {

    private const val TAG = "MediaRenamer"

    /** 一张的结果；[newPath] 为 null 表示没改成，[error] 说明原因 */
    data class Result(
        val oldPath: String,
        val newPath: String?,
        val error: String? = null
    ) {
        val ok: Boolean get() = newPath != null
        val changed: Boolean get() = newPath != null && newPath != oldPath
    }

    /**
     * 一次批量改名用一个 Session：它缓存每个目录里已占用的文件名，
     * 免得每张都 `listFiles()` 一遍（一万张同目录时会慢到没法用）。
     */
    class Session(private val ctx: Context) {

        private val taken = HashMap<String, MutableSet<String>>()

        /** 目录 -> 已占用的名字（小写） */
        private fun setOf(dir: File): MutableSet<String> = taken.getOrPut(dir.absolutePath) {
            val s = HashSet<String>()
            runCatching { dir.listFiles() }.getOrNull()?.forEach { s.add(it.name.lowercase()) }
            s
        }

        /**
         * 把 [item] 改成 [base]（不含扩展名），重名自动加 `_1`、`_2`。
         * 时间和其它元数据都不动。
         */
        fun renameTo(item: PhotoItem, base: String): Result {
            val f = item.file
            val dir = f.parentFile
                ?: return Result(item.path, null, "文件没有所在目录：${item.path}")
            if (!f.exists()) return Result(item.path, null, "文件已经不在了")

            val ext = f.extension
            val names = setOf(dir)
            val unique = RenameTemplate.uniqueName(base, ext) { names.contains(it.lowercase()) }
            val target = File(dir, unique)

            // 硬保险：扩展名必须和原文件一致。
            // 扩展名决定系统怎么认这个文件（MediaStore 的 MIME、播放器、相册），
            // 变成 `xxx.3gp.mp4` 之后相册可能就当它是个坏文件。宁可这一项不改并报出来。
            val targetExt = target.extension
            if (!targetExt.equals(ext, ignoreCase = true)) {
                return Result(item.path, null, "扩展名会被改动（.$ext → .$targetExt），已放弃这一项")
            }

            if (target.absolutePath == f.absolutePath) {
                return Result(item.path, item.path)   // 本来就叫这个，不必动
            }

            // 这里**不**写备份：改名本身不碰 EXIF，为了记一个名字单独重写整个文件不值得
            // （ExifInterface 保存时是把整份文件重写一遍，见 PtBackup 的注释）。
            // 代价是「只改过名、没改过时间/位置」的照片没有备份，改不回去；
            // 改过时间或位置的，那份备份里已经带着当时的文件名，仍然能恢复原名。
            val moved = try {
                move(ctx, f, target, item.isVideo)
            } catch (t: Throwable) {
                Log.w(TAG, "rename failed: ${f.absolutePath} -> ${target.absolutePath}", t)
                t.message ?: t.javaClass.simpleName
            }
            if (moved != null) return Result(item.path, null, moved)

            // 缓存同步：旧名字放出来，新名字占上
            names.remove(f.name.lowercase())
            names.add(target.name.lowercase())
            return Result(item.path, target.absolutePath)
        }

        /**
         * 真正搬文件。
         * @return null = 成功；否则是给用户看的原因
         */
        private fun move(ctx: Context, from: File, to: File, video: Boolean): String? {
            val row = MediaRefresh.findUri(ctx, from.absolutePath, video)

            // 1) 库里有的：改 DISPLAY_NAME，让 MediaProvider 自己搬。
            //    比 renameTo 好的地方是行还是那一行，DATE_TAKEN / 收藏 / 分组都不用重建
            if (row != null) {
                val cv = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, to.name)
                }
                val claimed = runCatching {
                    ctx.contentResolver.update(row, cv, null, null) > 0
                }.getOrDefault(false)

                // 只认「源文件真的不在了」这一种成功：个别 ROM 会返回 1 行但文件没动，
                // 那种情况直接当没改过，走下面的 renameTo
                if (claimed && !from.exists()) return null
                if (claimed) Log.w(TAG, "update claimed ok but file not moved")
            }

            if (!from.exists()) return "文件已经不在了"
            if (to.exists()) return "目标文件名已被占用：${to.name}"

            // 2) 直接改名。renameTo 在同一个目录里就是改目录项，不搬数据
            if (!runCatching { from.renameTo(to) }.getOrDefault(false)) {
                return "改名失败（目录不可写或文件名不被支持）"
            }

            // 让扫描器按新路径建一行；旧行删掉，否则相册里会留一张空图
            MediaRefresh.rescan(ctx, to.absolutePath)
            if (row != null) {
                runCatching { ctx.contentResolver.delete(row, null, null) }
                    .onFailure { Log.w(TAG, "stale media row kept: $row", it) }
            }
            return if (to.exists()) null else "改名后找不到文件"
        }
    }
}
