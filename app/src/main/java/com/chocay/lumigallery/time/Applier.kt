package com.chocay.lumigallery.time

import android.content.Context
import com.chocay.lumigallery.backup.PtBackup
import com.chocay.lumigallery.file.FileTimeSetter
import com.chocay.lumigallery.media.ExifOps
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.Mp4Time
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.TargetTimes
import com.chocay.lumigallery.model.toEpochMillis
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 真正的写盘动作。两个时间分别落两个地方，顺序不能乱：
 *
 *   1) 备份原文件到同目录 _orig_backup/
 *   2) 写文件内部的拍摄时间 —— 照片写 EXIF，视频写 moov/mvhd 的 creation_time。
 *      **这一步会改掉文件 mtime**
 *   3) 处理文件修改时间：要改就设成目标值，不改就把刚被第 2 步踩掉的 mtime 恢复回去
 *   4) 刷 MediaStore 两列（DATE_TAKEN / DATE_MODIFIED），照片和视频分别去 Images / Video 表
 *
 * 第 3 步最容易漏：只改拍摄时间时，若不恢复 mtime，用户的「修改时间」就被
 * 悄悄改成了「刚才写入的时刻」，相册时间线也跟着跑。
 */
object Applier {

    data class ItemResult(
        val path: String,
        val name: String,
        val ok: Boolean,
        val error: String?,
        val warning: String?,
        val times: TargetTimes,
        /** 文件里本来就已是目标值，什么都没写——算成功，不算警告 */
        val unchanged: Boolean = false,
        /** 写完之后从文件里回读到的真实拍摄时间 —— UI 要用它更新，不能用计划值 */
        val shotRead: java.time.LocalDateTime? = null,
        /** 写完之后文件真实的修改时间 */
        val modifyRead: java.time.LocalDateTime? = null,
        /** 媒体库 DATE_TAKEN 是否确认落成 */
        val mediaTakenOk: Boolean = true,
        /** 媒体库 DATE_MODIFIED 是否确认落成 */
        val mediaModifiedOk: Boolean = true
    )

    data class Outcome(
        val ok: Int,
        val fail: Int,
        val results: List<ItemResult>
    ) {
        val failedNames: List<String> get() = results.filter { !it.ok }.map { "${it.name}: ${it.error}" }
        val warnCount: Int get() = results.count { it.ok && it.warning != null }
        /** 本来就已经是目标值、无需写入的条数（算成功，不算警告） */
        val unchangedCount: Int get() = results.count { it.ok && it.unchanged }
        val touched: Int get() = results.count { it.ok }
    }

    suspend fun apply(
        ctx: Context,
        targets: List<Pair<PhotoItem, TargetTimes>>,
        backup: Boolean,
        gps: Pair<Double, Double>?,
        onProgress: (Int, Int) -> Unit
    ): Outcome = withContext(Dispatchers.IO) {
        val appCtx = ctx.applicationContext
        val results = ArrayList<ItemResult>(targets.size)

        targets.forEachIndexed { idx, pair ->
            val (item, t) = pair
            val f = item.file
            var error: String? = null
            val warns = ArrayList<String>(2)
            var shotRead: java.time.LocalDateTime? = null
            var modifyRead: java.time.LocalDateTime? = null
            var takenOk = true
            var modOk = true

            try {
                val step = WriteDecider.decide(item, t, gpsProvided = gps != null)
                // 关键：必须在写 EXIF 之前取，写完就变了
                val originalMtime = f.lastModified()

                if (step.skipEntirely) {
                    // 已经是目标值：直接算成功，不挂 warning。
                    // 以前挂在 warning 上，导致界面上弹「1 项警告」，把「无需操作」当成了毛病。
                    results.add(
                        ItemResult(item.path, item.name, true, null, null, t, unchanged = true)
                    )
                    onProgress(idx + 1, targets.size)
                    return@forEachIndexed
                }

                if (backup) backupOnce(f)

                // ---- 1) 拍摄时间 → EXIF（照片）/ mvhd（视频）----
                if (step.warnNoExif) {
                    warns.add(
                        if (item.isVideo) "${f.extension.uppercase()} 视频不支持改容器时间，拍摄时间未改"
                        else "${f.extension.uppercase()} 不支持写 EXIF，拍摄时间未改"
                    )
                }
                if (step.writeExif) {
                    val wantGps = gps != null && !item.hasGps
                    if (item.isVideo) {
                        // 视频没有 EXIF GPS；©xyz 是可变长字符串，改写会移动后续数据，v1 不做
                        Mp4Time.write(f.absolutePath, t.shot!!).getOrThrow()
                        if (wantGps) warns.add("视频不支持写 GPS 位置，只改了时间")
                    } else {
                        // 先把「原始数据」记进文件（只记第一次），以后能一键恢复。
                        // 不能在这里直接写：交给 ExifOps 和本次修改共用一次 saveAttributes()
                        val keep = PtBackup.prepare(f.absolutePath)
                        ExifOps.write(
                            f.absolutePath,
                            t.shot!!,
                            if (wantGps) gps else null,
                            keep
                        ).getOrThrow()
                    }
                    // 回读文件里真正的值：Mp4Time/ExifOps 内部已校验，这里拿到的就是实况
                    shotRead = if (item.isVideo) Mp4Time.read(f.absolutePath)
                    else ExifOps.readTime(f.absolutePath)
                }

                // ---- 2) 修改时间 → 文件 mtime ----
                if (!step.writeExif && step.targetMtime != null && !item.isVideo) {
                    // 仅修改「修改时间」而不写拍摄时间时，也要在改 mtime 前把原始数据备份写进 EXIF，
                    // 否则用户改完修改时间后「恢复原始数据」入口不会出现；后面的 FileTimeSetter 会立即把 mtime 设成目标值。
                    PtBackup.prepare(f.absolutePath)?.let { keep ->
                        ExifOps.writeBackupComment(f.absolutePath, keep).getOrNull()
                    }
                }
                if (step.targetMtime != null) {
                    val targetMs = step.targetMtime.toEpochMillis()
                    if (step.updateTaken && targetMs / 1000L == originalMtime / 1000L) {
                        if (f.lastModified() / 1000L == originalMtime / 1000L) {
                            FileTimeSetter.set(f, originalMtime + 2_000L)
                        }
                        MediaRefresh.forceScan(appCtx, item.path)
                    }
                    val r = FileTimeSetter.set(f, targetMs)
                    if (!r.ok) warns.add("文件修改时间未能修改")
                } else if (step.restoreMtime) {
                    // Android 11+ ModernMediaScanner 若发现 mtime 与文件大小均未变会直接跳过 EXIF 重扫；
                    // 因此必须在把 mtime 恢复成 originalMtime 之前，先趁 mtime 处于「刚写入」的不同秒数强制扫一遍，
                    // 确保 MediaStore.DATE_TAKEN 更新为新拍摄时间，再还原文件 mtime。
                    if (step.updateTaken) {
                        if (f.lastModified() / 1000L == originalMtime / 1000L) {
                            FileTimeSetter.set(f, originalMtime + 2_000L)
                        }
                        MediaRefresh.forceScan(appCtx, item.path)
                    }
                    // 用户没要求改修改时间，但刚才写 EXIF 把它踩了，恢复原值
                    val r = FileTimeSetter.set(f, originalMtime)
                    if (!r.ok) warns.add("无法恢复原文件修改时间")
                }

                // ---- 3) 两列刷进媒体库，并回读确认 ----
                val finalMtime = f.lastModified()
                modifyRead = java.time.LocalDateTime.ofInstant(
                    java.time.Instant.ofEpochMilli(finalMtime),
                    java.time.ZoneId.systemDefault()
                )
                val takenMillis = if (step.updateTaken) t.shot!!.toEpochMillis() else null
                val modifiedMillis = when {
                    t.modify != null -> t.modify.toEpochMillis()
                    step.updateModified -> finalMtime
                    else -> null
                }
                val ro = MediaRefresh.refresh(appCtx, item.path, takenMillis, modifiedMillis, item.isVideo)
                takenOk = ro.takenOk
                modOk = ro.modifiedOk
                // 媒体库两列没刷上不弹提示：文件里的时间是准的，系统扫描会自己追上，
                // 用户看到"相册可能延迟"也只能干等。失败留在 logcat 里查（MediaRefresh 已记）。
                if (!ro.takenOk && takenMillis != null) {
                    android.util.Log.w("Applier", "media DATE_TAKEN not applied: ${item.path}")
                }
                if (!ro.modifiedOk && modifiedMillis != null) {
                    android.util.Log.w("Applier", "media DATE_MODIFIED not applied: ${item.path}")
                }
            } catch (t2: Throwable) {
                error = t2.message ?: t2.javaClass.simpleName
            }

            results.add(
                ItemResult(
                    path = item.path,
                    name = item.name,
                    ok = error == null,
                    error = error,
                    warning = warns.takeIf { it.isNotEmpty() }?.joinToString("；"),
                    times = t,
                    shotRead = shotRead,
                    modifyRead = modifyRead,
                    mediaTakenOk = takenOk,
                    mediaModifiedOk = modOk
                )
            )
            onProgress(idx + 1, targets.size)
        }

        val okCount = results.count { it.ok }
        Outcome(okCount, results.size - okCount, results)
    }

    private fun backupOnce(f: File) {
        val dir = File(f.parentFile, PhotoScanner.BACKUP_DIR)
        if (!dir.exists()) dir.mkdirs()
        val dst = File(dir, f.name)
        if (!dst.exists()) {
            f.copyTo(dst, overwrite = false)
            // 备份文件也把时间对齐，避免以后自己又被扫一遍
            dst.setLastModified(f.lastModified())
        }
    }
}
