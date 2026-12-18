package com.chocay.lumigallery.location

import android.content.Context
import android.util.Log
import com.chocay.lumigallery.backup.PtBackup
import com.chocay.lumigallery.file.MtimeKeeper
import com.chocay.lumigallery.media.ExifOps
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.model.ParamsFormat
import com.chocay.lumigallery.model.PhotoItem
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 把推断出的坐标写进文件，再同步到媒体库。
 *
 * 顺序和「改时间」那条链不一样，这里**不碰时间**：
 *
 *   1) 写 EXIF 的 GPS 三件套（经纬度 / ProcessingMethod 标记 / 大地基准）
 *   2) 把刚被第 1 步踩掉的文件 mtime **恢复回原值**
 *   3) 刷媒体库的 LATITUDE / LONGITUDE 两列
 *
 * 第 2 步是 v2.16 加的：`saveAttributes()` 会重写文件，mtime 跟着变成「此刻」。
 * 用户没在「设置时间」里手动指定过修改时间，设位置 / 清位置就绝不能动它，
 * 否则相册时间线会被一次纯粹的 GPS 修改悄悄重排。写失败也要恢复（见 [MtimeKeeper]）。
 *
 * 第 3 步不能省。文件里写好了而库里没更新，会出现「详情页有坐标、系统相册的地图里
 * 还是看不到」—— 这两处用的是不同的数据源，少刷一个就等于没做。
 *
 * 只处理照片。视频的坐标存在 moov 里的 `©xyz`，是变长字符串，改写会让后面所有
 * box 的偏移整体移动，属于重写容器那一类工作量，这一版不做。
 */
object GpsFixer {

    data class ItemResult(
        val path: String,
        val name: String,
        val ok: Boolean,
        val error: String?,
        val warning: String?,
        val source: GpsCluster.Source,
        val geo: GeoPoint?,
        /** 真正写进 `GPSProcessingMethod` 的字符串（含 `;ACC=` 误差后缀），回填内存模型时要用 */
        val marker: String? = null
    )

    data class Outcome(
        val results: List<ItemResult>
    ) {
        val ok: Int get() = results.count { it.ok }
        val fail: Int get() = results.count { !it.ok }
        val failedNames: List<String>
            get() = results.filter { !it.ok }.map { "${it.name}: ${it.error}" }
    }

    /**
     * @param targets 只传**需要写**的那些（推断出来且有坐标、且原来没有坐标的）。
     *                过滤条件放在调用方，这里不做判断，免得两处逻辑漂移。
     */
    suspend fun apply(
        ctx: Context,
        targets: List<Pair<PhotoItem, GpsCluster.Fix>>,
        onProgress: (Int, Int) -> Unit
    ): Outcome = withContext(Dispatchers.IO) {
        val appCtx = ctx.applicationContext
        val results = ArrayList<ItemResult>(targets.size)

        targets.forEachIndexed { idx, (item, fix) ->
            val geo = fix.geo
            var error: String? = null
            var warning: String? = null
            var written: String? = null

            if (geo == null) {
                error = "推算结果里没有坐标"
            } else if (item.isVideo) {
                error = "视频不支持写 GPS 位置"
            } else {
                try {
                    // 误差跟着标记一起写进 GPSProcessingMethod：事后能做到「这张偏了 600 米」
                    val marker = fix.source.tag +
                        (fix.accuracyMeters?.let { ";ACC=" + it.roundToInt() } ?: "")
                    // 原始数据先记进文件（只记第一次），位置写坏了还能一键恢复
                    val keep = PtBackup.prepare(item.path)
                    val mtimeOk = MtimeKeeper.keep(java.io.File(item.path)) {
                        ExifOps.writeGps(item.path, geo, marker, keep).getOrThrow()
                    }
                    written = marker
                    if (!mtimeOk) warning = appendWarning(warning, "文件修改时间没能保住")
                    // 写进文件之后再刷库；刷不动只是「相册看不到」，文件里是对的，算警告不算失败
                    val mediaOk = runCatching {
                        MediaRefresh.updateGps(appCtx, item.path, geo, video = false)
                    }.getOrDefault(false)
                    // 媒体库没刷上只记日志：文件里是对的，系统相册晚一点也会自己扫到，
                    // 不值得为此弹一条"相册可能延迟" —— 用户对这种提示既看不懂也做不了什么
                    if (!mediaOk) Log.w("GpsFixer", "media gps refresh failed: ${item.path}")
                } catch (t: Throwable) {
                    error = t.message ?: t.javaClass.simpleName
                }
            }

            results.add(
                ItemResult(
                    path = item.path,
                    name = item.name,
                    ok = error == null,
                    error = error,
                    warning = warning,
                    source = fix.source,
                    geo = geo,
                    marker = written
                )
            )
            onProgress(idx + 1, targets.size)
        }

        Outcome(results)
    }

    /** 单张写入的结果。手动选点 / 手输坐标不走批量那条路，不需要进度和来源枚举 */
    data class SingleResult(
        val ok: Boolean,
        val error: String?,
        val warning: String?
    )

    /**
     * 给**一张**照片写坐标。手动地图选点、手动输入经纬度、以及详情页里的「用推断结果」都走这里。
     *
     * 故意不共用 [apply]：那条是批量语义（进度回调、按 Source 标记），
     * 手动设置既没有进度也不需要「簇/插值」这类来源，硬塞进去反而要造假数据。
     *
     * @param marker 写进 `GPSProcessingMethod` 的来源标记，例如 `MANUAL_PICK`
     */
    suspend fun writeOne(
        ctx: Context,
        path: String,
        isVideo: Boolean,
        geo: GeoPoint,
        marker: String
    ): SingleResult = withContext(Dispatchers.IO) {
        if (isVideo) {
            return@withContext SingleResult(false, "视频不支持写 GPS 位置", null)
        }
        if (!geo.isValid) {
            return@withContext SingleResult(false, "坐标无效", null)
        }
        var error: String? = null
        var warning: String? = null
        try {
            val keep = PtBackup.prepare(path)
            val mtimeOk = MtimeKeeper.keep(java.io.File(path)) {
                ExifOps.writeGps(path, geo, marker, keep).getOrThrow()
            }
            if (!mtimeOk) warning = appendWarning(warning, "文件修改时间没能保住")
            val mediaOk = runCatching {
                MediaRefresh.updateGps(ctx.applicationContext, path, geo, video = false)
            }.getOrDefault(false)
            if (!mediaOk) Log.w("GpsFixer", "media gps refresh failed: $path")
        } catch (t: Throwable) {
            error = t.message ?: t.javaClass.simpleName
        }
        SingleResult(error == null, error, warning)
    }

    /**
     * 清掉一张照片的位置。
     *
     * 调用方必须先用 `params.gpsSourceLabel != null` 判断「这个坐标是不是我们自己写的」——
     * 原图自带的坐标不给清，那是相机记录的事实，删了没法恢复。
     *
     * 媒体库那两列清不动只算警告：文件里已经没有位置了，只是系统相册暂时还显示旧点。
     */
    suspend fun clearOne(ctx: Context, path: String, isVideo: Boolean): SingleResult =
        withContext(Dispatchers.IO) {
            if (isVideo) {
                return@withContext SingleResult(false, "视频里没有可清除的位置", null)
            }
            if (PtBackup.read(path)?.hasGps == true) {
                return@withContext SingleResult(false, "该照片原有原生位置，请在详情页「还原位置」", null)
            }
            var error: String? = null
            var warning: String? = null
            try {
                // 若照片与备份相比仅位置不同（原图本无坐标），清除位置后即完全回到原状，
                // 搭在同一次 saveAttributes() 里把元数据备份一并清除（有评论则仅保留评论）。
                val plan = PtBackup.planForClearGps(path)
                val mtimeOk = MtimeKeeper.keep(java.io.File(path)) {
                    ExifOps.clearGps(
                        path,
                        backup = plan.replacement,
                        dropBackup = plan.clearTag
                    ).getOrThrow()
                }
                if (!mtimeOk) warning = appendWarning(warning, "文件修改时间没能保住")
                val mediaOk = runCatching {
                    MediaRefresh.clearGps(ctx.applicationContext, path)
                }.getOrDefault(false)
                if (!mediaOk) Log.w("GpsFixer", "media gps clear failed: $path")
            } catch (t: Throwable) {
                error = t.message ?: t.javaClass.simpleName
            }
            SingleResult(error == null, error, warning)
        }

    /** 相册批量「清除位置」的单项结果：无原生位置则清空，原有原生位置则从备份还原 */
    data class ClearOrRestoreResult(
        val ok: Boolean,
        val restored: Boolean = false,
        val geo: GeoPoint? = null,
        val altitudeText: String? = null,
        val marker: String? = null,
        val error: String? = null,
        val warning: String? = null
    )

    /**
     * 清除或还原本应用写入的位置：
     * - 若备份里带有原生位置，直接从备份还原原生坐标/海拔/来源标记；
     * - 否则（原图本来无位置），清除本应用写入的位置信息。
     */
    suspend fun clearOrRestoreOne(ctx: Context, path: String, isVideo: Boolean): ClearOrRestoreResult =
        withContext(Dispatchers.IO) {
            if (isVideo) {
                return@withContext ClearOrRestoreResult(false, error = "视频里没有可清除的位置")
            }
            if (PtBackup.read(path)?.hasGps == true) {
                val rr = restoreLocation(ctx, path, isVideo = false)
                return@withContext ClearOrRestoreResult(
                    ok = rr.ok,
                    restored = rr.ok,
                    geo = rr.geo,
                    altitudeText = rr.altitudeText,
                    marker = rr.marker,
                    error = rr.error,
                    warning = rr.warning
                )
            }
            val cr = clearOne(ctx, path, isVideo = false)
            ClearOrRestoreResult(
                ok = cr.ok,
                restored = false,
                error = cr.error,
                warning = cr.warning
            )
        }

    /** 还原原生位置的结果 */
    data class RestoreResult(
        val ok: Boolean,
        val geo: GeoPoint? = null,
        val altitudeText: String? = null,
        val marker: String? = null,
        val backupDropped: Boolean = false,
        val error: String? = null,
        val warning: String? = null
    )

    /**
     * 把修改过位置的照片还原回元数据备份中的原生位置。
     *
     * 若照片仅有位置与备份不同，则在同一次 `saveAttributes()` 里一并清除元数据备份（保留评论）；
     * 若文件名/拍摄时间/修改时间也改过，则保留备份供完整「恢复元数据」使用。
     */
    suspend fun restoreLocation(ctx: Context, path: String, isVideo: Boolean): RestoreResult =
        withContext(Dispatchers.IO) {
            if (isVideo) {
                return@withContext RestoreResult(ok = false, error = "视频不支持还原位置")
            }
            val plan = PtBackup.planForRestoreGps(path)
                ?: return@withContext RestoreResult(ok = false, error = "备份里没有可还原的原生位置")
            val data = plan.data
            val geo = GeoPoint(data.lat!!, data.lon!!)
            val targetMarker = data.gpsMarker ?: "GPS"
            var warning: String? = null
            try {
                val mtimeOk = MtimeKeeper.keep(java.io.File(path)) {
                    ExifOps.writeGps(
                        path = path,
                        geo = geo,
                        marker = targetMarker,
                        backup = plan.replacement,
                        altitude = data.altitude,
                        dropBackup = plan.clearTag
                    ).getOrThrow()
                }
                if (!mtimeOk) warning = appendWarning(warning, "文件修改时间没能保住")
                val mediaOk = runCatching {
                    MediaRefresh.updateGps(ctx.applicationContext, path, geo, video = false)
                }.getOrDefault(false)
                if (!mediaOk) Log.w("GpsFixer", "media gps restore failed: $path")
                val freshParams = ExifOps.read(path).params
                val altText = freshParams.altitude
                    ?: data.altitude?.let { a ->
                        if (kotlin.math.round(a).toInt() == 0) "—" else String.format("%.0f m", a)
                    }
                RestoreResult(
                    ok = true,
                    geo = geo,
                    altitudeText = altText,
                    marker = freshParams.gpsSource ?: targetMarker,
                    backupDropped = plan.clearTag || plan.replacement != null,
                    warning = warning
                )
            } catch (t: Throwable) {
                RestoreResult(ok = false, error = t.message ?: t.javaClass.simpleName)
            }
        }

    private fun appendWarning(existing: String?, more: String): String =
        if (existing == null) more else "$existing；$more"
}
