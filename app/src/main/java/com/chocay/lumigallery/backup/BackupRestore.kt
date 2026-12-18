package com.chocay.lumigallery.backup

import android.content.Context
import android.media.MediaScannerConnection
import com.chocay.lumigallery.file.FileTimeSetter
import com.chocay.lumigallery.media.ExifOps
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.model.GeoPoint
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 按文件里的备份（见 [PtBackup]）把「原始数据」还原回去。
 *
 * 还原顺序是有讲究的：
 *
 *  1. 先改名 —— 后面的写 EXIF 都要用新路径；
 *  2. 拍摄时间：备份里有值就写回去，没有就**清空**（原图本来就没有，不能留在用户填的那个值上）；
 *  3. 位置：备份里有坐标就写回去（连来源标记一起），没有就清掉；
 *  4. 最后设 mtime —— 前面每一步都在改文件，早设就白设了；
 *  5. 刷媒体库：位置两列 + 改名后的重新扫描，否则相册里还是旧名字那条记录。
 *
 * 还原成功后，文件里的备份（`UserComment`）会**一起删掉** —— 原始数据已经在文件里了，
 * 再留一份记录只会让「恢复原始数据」这个入口一直挂着。删除搭在第 3 步那次
 * `saveAttributes()` 里，不额外重写文件；若第 1~3 步有失败则保留备份，方便再试一次。
 *
 * 每一步失败都只记一条 note，不中断后续步骤：能救回几项是几项，
 * 用户至少知道哪一项没还原。
 */
object BackupRestore {

    data class Result(
        val ok: Boolean,
        /** 还原后的路径：改过名的话和传进来的不一样 */
        val newPath: String?,
        val error: String?,
        /** 没还原成功的那几项（给用户看的一句话） */
        val notes: List<String>
    )

    suspend fun restore(ctx: Context, path: String, isVideo: Boolean): Result =
        withContext(Dispatchers.IO) {
            val d = PtBackup.read(path)
                ?: return@withContext Result(false, null, "这张没有元数据备份", emptyList())
            val src = File(path)
            if (!src.isFile) return@withContext Result(false, null, "文件已经不在了", emptyList())
            if (isVideo) {
                return@withContext Result(
                    false, null,
                    "视频的容器里没有可写备注字段，改名无法自动回到原名", emptyList()
                )
            }

            val notes = ArrayList<String>(3)
            var cur = src

            // ---- 1) 文件名 ----
            if (d.name.isNotBlank() && d.name != cur.name) {
                val target = File(cur.parentFile, d.name)
                if (target.exists()) {
                    // 原名被别的文件占了：不覆盖，只记一条
                    notes.add("原名 ${d.name} 已被占用，文件名未恢复")
                } else if (runCatching { cur.renameTo(target) }.getOrDefault(false)) {
                    cur = target
                } else {
                    notes.add("文件名没改回去")
                }
            }

            // ---- 2) 拍摄时间 ----
            if (d.perTagTimes) {
                // v3 及以后：三个字段各写各的，**时区偏移也用备份里记的那份**；
                // 原图没有的 tag 留空
                ExifOps.writeTimes(
                    cur.absolutePath, d.shotOriginal, d.shotDigitized, d.shotDateTime,
                    offsets = if (d.offsetsStored) {
                        Triple(d.offsetOriginal, d.offsetDigitized, d.offsetDateTime)
                    } else null
                ).onFailure { notes.add("拍摄时间没写回去") }
            } else if (d.shot != null) {
                // v1 备份只记了一个值：写进三个字段（当时的语义）
                ExifOps.write(cur.absolutePath, d.shot, null)
                    .onFailure { notes.add("拍摄时间没写回去") }
            } else {
                ExifOps.clearTimes(cur.absolutePath)
                    .onFailure { notes.add("拍摄时间没清空") }
            }

            // ---- 3) 位置 ----
            // 备份本身要不要删：只有在「前面几步都成功」时才删，否则留着让用户能再试一次。
            // 删除动作搭在这次 GPS 写入的 saveAttributes() 里，不额外重写文件。
            val dropBackup = notes.isEmpty()
            val remainingComment = if (dropBackup) PtBackup.encodeCommentsOnly(d.comments) else null
            val clearTag = dropBackup && remainingComment == null
            if (d.hasGps) {
                val geo = GeoPoint(d.lat!!, d.lon!!)
                // 海拔也一起还原：相机写的那一份是真的，缺了就会显示成 "-"
                ExifOps.writeGps(
                    cur.absolutePath, geo, d.gpsMarker ?: "GPS",
                    altitude = d.altitude,
                    backup = remainingComment,
                    dropBackup = clearTag
                ).onFailure { notes.add("位置没写回去") }
            } else {
                ExifOps.clearGps(
                    cur.absolutePath,
                    backup = remainingComment,
                    dropBackup = clearTag
                ).onFailure { notes.add("位置没清掉") }
            }

            // ---- 4) 文件修改时间（必须最后设：前面都在改文件）----
            if (d.mtime > 0L) {
                if (!FileTimeSetter.set(cur, d.mtime).ok) {
                    notes.add("文件修改时间没能恢复")
                }
            }

            // ---- 5) 媒体库 ----
            val appCtx = ctx.applicationContext
            runCatching {
                if (d.hasGps) {
                    MediaRefresh.updateGps(appCtx, cur.absolutePath, GeoPoint(d.lat!!, d.lon!!), false)
                } else {
                    MediaRefresh.clearGps(appCtx, cur.absolutePath)
                }
                val restoredShot: LocalDateTime? = if (d.perTagTimes) {
                    d.shotOriginal ?: d.shotDigitized ?: d.shotDateTime ?: d.shot
                } else {
                    d.shot
                }
                val restoredOffset: String? = if (d.perTagTimes && d.offsetsStored) {
                    d.offsetOriginal ?: d.offsetDigitized ?: d.offsetDateTime
                } else null
                val takenMillis = restoredShot?.let { dt ->
                    val offset = restoredOffset?.let { runCatching { ZoneOffset.of(it) }.getOrNull() }
                        ?: ZoneId.systemDefault().rules.getOffset(dt)
                    dt.toInstant(offset).toEpochMilli()
                }
                val modifiedMillis = cur.lastModified().takeIf { it > 0L }
                MediaRefresh.refresh(appCtx, cur.absolutePath, takenMillis, modifiedMillis, false)
            }
            if (cur.absolutePath != src.absolutePath || d.shot == null && !d.perTagTimes ||
                (d.perTagTimes && d.shotOriginal == null && d.shotDigitized == null && d.shotDateTime == null)
            ) {
                // 改名后（或拍摄时间被清空后）让扫描器重扫，同步最新路径与清空后的时间列
                runCatching {
                    val paths = if (cur.absolutePath != src.absolutePath) {
                        arrayOf(src.absolutePath, cur.absolutePath)
                    } else {
                        arrayOf(cur.absolutePath)
                    }
                    MediaScannerConnection.scanFile(appCtx, paths, null, null)
                }
            }

            Result(true, cur.absolutePath, null, notes)
        }
}
