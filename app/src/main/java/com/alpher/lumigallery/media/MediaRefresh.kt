package com.alpher.lumigallery.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.alpher.lumigallery.file.FileTimeSetter
import com.alpher.lumigallery.file.MediaExt
import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.model.PhotoItem
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 写盘之后必须同步媒体库，否则相册看到的还是旧值。
 *
 * 两列各管一件事：
 *  - DATE_TAKEN     ← EXIF 拍摄时间（视频则是 mvhd 的 creation_time），相册「拍摄时间」显示的就是它
 *  - DATE_MODIFIED  ← 文件修改时间，**小米相册的时间线分组按它排**
 *
 * 照片在 `Images` 表，视频在 `Video` 表 —— 两个集合必须分开查，混在一起查不到。
 *
 * 顺序：库里已有记录就精确 update；没有就先触发扫描插入记录，再 update。
 * 只 scanFile 不 update 是不行的 —— 扫描器会按自己的规则覆盖这几列。
 */
object MediaRefresh {

    private const val TAG = "MediaRefresh"
    private const val SCAN_WAIT_MS = 3000L
    private const val QUERY_CHUNK = 400

    private fun collection(video: Boolean): Uri =
        if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        else MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    /** 媒体库里现存的时间，单位毫秒 */
    data class Stored(
        val dateTaken: Long?,
        val dateModified: Long?
    )

    /** 回读结果：两列各自是否真的落成了目标值 */
    data class Outcome(
        val takenOk: Boolean,
        val modifiedOk: Boolean,
        val stored: Stored?
    )

    private const val TAKEN_SLACK_MS = 1_500L

    /**
     * 按文件绝对路径批量读出媒体库里的时间。
     * 一次查一批，避免逐张 query 把扫描拖慢。
     *
     * @param videoPaths 这批路径里哪些是视频（决定去 Images 还是 Video 表查）
     */
    fun loadAll(
        ctx: Context,
        paths: List<String>,
        videoPaths: Collection<String> = emptyList()
    ): Map<String, Stored> {
        if (paths.isEmpty()) return emptyMap()
        val videoSet = videoPaths.toHashSet()
        val out = HashMap<String, Stored>(paths.size * 2)
        val resolver = ctx.contentResolver
        val proj = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED
        )

        paths.groupBy { it in videoSet }.forEach { (isVideo, group) ->
            val col = collection(isVideo)
            group.chunked(QUERY_CHUNK).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                val sel = "${MediaStore.MediaColumns.DATA} IN ($placeholders)"
                runCatching {
                    resolver.query(col, proj, sel, chunk.toTypedArray(), null)?.use { c ->
                        while (c.moveToNext()) {
                            val path = c.getString(0) ?: continue
                            out[path] = Stored(
                                dateTaken = c.getLongOrNull(1),
                                dateModified = c.getLongOrNull(2)
                            )
                        }
                    }
                }.onFailure { Log.w(TAG, "loadAll failed", it) }
            }
        }
        return out
    }

    /**
     * 把时间写回媒体库，并**回读确认**。
     *
     * 这一步以前是「update 完就不管了」，问题在于 MediaProvider 完全可能
     * 返回 0 行（无权改、行不存在、ROM 拦截），相册于是继续显示旧时间，
     * 而 app 这边以为成功了。现在：update → 回读 → 不一致就同步重扫再试一次。
     *
     * @param takenMillis    拍摄时间，null = 不改这一列
     * @param modifiedMillis 修改时间（传文件 mtime 对应的毫秒），null = 不改
     * @param video          走 Video 表还是 Images 表
     */
    fun refresh(
        ctx: Context,
        path: String,
        takenMillis: Long?,
        modifiedMillis: Long?,
        video: Boolean = false
    ): Outcome {
        if (takenMillis == null && modifiedMillis == null) return Outcome(true, true, null)

        var stored: Stored? = null
        repeat(2) { attempt ->
            var uri = findByPath(ctx, path, video)
            if (uri == null) {
                // 库里没这行（新导入 / 刚被移走），先扫出来
                uri = scanBlocking(ctx, path)
            }
            if (uri == null) {
                Log.w(TAG, "no media row for $path")
                return@repeat
            }

            // DATE_TAKEN 与 DATE_MODIFIED 必须分开更新：Android 11+ MediaProvider 视 DATE_MODIFIED
            // 为只读系统列，同批携带会导致整次 update() 失败并连带吞掉 DATE_TAKEN 更新。
            if (takenMillis != null) {
                val cvTaken = ContentValues().apply {
                    put(MediaStore.MediaColumns.DATE_TAKEN, takenMillis)
                }
                runCatching { ctx.contentResolver.update(uri, cvTaken, null, null) }
            }

            stored = storedOf(ctx, path, video)
            val takenOkNow = takenMillis == null || nearMillis(stored?.dateTaken, takenMillis, TAKEN_SLACK_MS)
            val modOkNow = modifiedMillis == null || nearSeconds(stored?.dateModified, modifiedMillis / 1000L)
            if (takenOkNow && modOkNow) return Outcome(takenOkNow, modOkNow, stored)

            if (attempt == 0) {
                // 让系统扫描器按当前文件 mtime 与 EXIF 重新入库
                scanBlocking(ctx, path)
                stored = storedOf(ctx, path, video)
                val modAfterScan = modifiedMillis == null ||
                    nearSeconds(stored?.dateModified, modifiedMillis / 1000L)
                if (!modAfterScan && modifiedMillis != null) {
                    // 仅在扫描器仍未同步且目标 ROM 允许时，单独兜底尝试写入 DATE_MODIFIED
                    val cvMod = ContentValues().apply {
                        put(MediaStore.MediaColumns.DATE_MODIFIED, modifiedMillis / 1000L)
                    }
                    runCatching { ctx.contentResolver.update(uri, cvMod, null, null) }
                }
            }
        }

        stored = storedOf(ctx, path, video) ?: stored
        val takenOk = takenMillis == null || nearMillis(stored?.dateTaken, takenMillis, TAKEN_SLACK_MS)
        val modOk = modifiedMillis == null || nearSeconds(stored?.dateModified, modifiedMillis / 1000L)
        if (!takenOk || !modOk) {
            Log.w(
                TAG,
                "refresh mismatch for $path (want taken=$takenMillis mod=${modifiedMillis?.div(1000)}, " +
                    "got taken=${stored?.dateTaken} mod=${stored?.dateModified})"
            )
        }
        return Outcome(takenOk, modOk, stored)
    }

    /** 单张照片/视频在媒体库里的两列；没有记录返回 null */
    @Suppress("DEPRECATION")
    fun storedOf(ctx: Context, path: String, video: Boolean): Stored? = runCatching {
        val col = collection(video)
        val proj = arrayOf(
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val sel = "${MediaStore.MediaColumns.DATA} = ?"
        ctx.contentResolver.query(col, proj, sel, arrayOf(path), null)?.use { c ->
            if (c.moveToFirst()) Stored(c.getLongOrNull(0), c.getLongOrNull(1)) else null
        }
    }.getOrNull()

    /** 列名用字面量：`LATITUDE` / `LONGITUDE` 定义在 ImageColumns 而不是 MediaColumns，
     *  且在 API 29 被标记废弃；字面量与数据库里的实际列名一致，跨版本都成立 */
    private const val COL_LAT = "latitude"
    private const val COL_LON = "longitude"

    /**
     * 把坐标同步进媒体库的 LATITUDE / LONGITUDE 两列，并回读确认。
     *
     * 这两列是 API 1 就有的老字段，官方标了废弃但各家 ROM 仍然靠它给照片做地图聚合
     * —— 文件里写好了 EXIF 而库里没更新，会出现「文件里有位置、相册地图上没有」。
     *
     * 直接 update 比 `scanFile` 快得多（扫描是异步的，几百张会拖上几分钟），
     * 代价是个别 ROM 会忽略这次 update，所以必须回读，读不回来就如实报否。
     */
    fun updateGps(ctx: Context, path: String, geo: GeoPoint, video: Boolean = false): Boolean {
        val uri = findByPath(ctx, path, video) ?: scanBlocking(ctx, path) ?: return false
        val cv = ContentValues().apply {
            put(COL_LAT, geo.lat)
            put(COL_LON, geo.lon)
        }
        runCatching { ctx.contentResolver.update(uri, cv, null, null) }.getOrDefault(0)
        return storedGps(ctx, path, video)?.let {
            Geo.distanceMeters(it, geo) < 5.0
        } ?: false
    }

    /**
     * 把媒体库里的坐标**清空**（`latitude` / `longitude` 置 NULL）。
     *
     * 和 [updateGps] 是配对的：文件里删了 EXIF 而库里还留着两列，
     * 系统相册的地图聚合仍然会把这张算在那个位置上 —— 只删一半等于没删。
     *
     * 库里没有这条记录也算成功：本来就没有可清的东西。
     */
    @Suppress("DEPRECATION")
    fun clearGps(ctx: Context, path: String, video: Boolean = false): Boolean {
        val uri = findByPath(ctx, path, video) ?: return true
        val cv = ContentValues().apply {
            putNull(COL_LAT)
            putNull(COL_LON)
        }
        runCatching { ctx.contentResolver.update(uri, cv, null, null) }.getOrDefault(0)
        return storedGps(ctx, path, video) == null
    }

    /** 媒体库里现存的坐标；没有记录或没写返回 null */
    fun storedGps(ctx: Context, path: String, video: Boolean = false): GeoPoint? = runCatching {
        val proj = arrayOf(COL_LAT, COL_LON)
        val sel = "${MediaStore.MediaColumns.DATA} = ?"
        ctx.contentResolver.query(collection(video), proj, sel, arrayOf(path), null)?.use { c ->
            if (!c.moveToFirst() || c.isNull(0) || c.isNull(1)) return@use null
            GeoPoint(c.getDouble(0), c.getDouble(1)).takeIf { it.isValid }
        }
    }.getOrNull()

    /** DATE_TAKEN 各家实现精度不同（有的按秒截断），留 1.5 秒余量 */
    private fun nearMillis(got: Long?, want: Long, slack: Long = 1_500L): Boolean =
        got != null && kotlin.math.abs(got - want) <= slack

    private fun nearSeconds(got: Long?, want: Long): Boolean =
        got != null && kotlin.math.abs(got - want) <= 1L

    /** 触发一次同步媒体库扫描（用于写盘后、恢复 mtime 前强制 MediaProvider 重读 EXIF 更新 DATE_TAKEN） */
    fun forceScan(ctx: Context, path: String): Uri? = scanBlocking(ctx, path)

    /** 触发扫描并等待回调，拿到新插入记录的 uri；超时返回 null */
    private fun scanBlocking(ctx: Context, path: String): Uri? {
        // 回调在 binder 线程，用原子引用避免可见性问题
        val found = java.util.concurrent.atomic.AtomicReference<Uri?>(null)
        val latch = CountDownLatch(1)
        runCatching {
            MediaScannerConnection.scanFile(ctx, arrayOf(path), null) { _, uri ->
                if (uri != null) found.set(uri)
                latch.countDown()
            }
        }.onFailure { Log.w(TAG, "scanFile failed: $path", it) }

        runCatching { latch.await(SCAN_WAIT_MS, TimeUnit.MILLISECONDS) }
        return found.get() ?: run {
            // 扫描回调没等到（超时或没回调），两张表都试一下
            findByPath(ctx, path, false) ?: findByPath(ctx, path, true)
        }
    }

    /** 给重命名用：按旧路径找媒体行；媒体库里没有返回 null */
    fun findUri(ctx: Context, path: String, video: Boolean): Uri? = findByPath(ctx, path, video)

    /** 给重命名用：同步扫一次，拿到新路径那一行（最多等 3 秒） */
    fun rescan(ctx: Context, path: String): Uri? = scanBlocking(ctx, path)

    /**
     * 安全通知媒体库清理已消失旧路径的残留记录：
     * 通过 `MediaScannerConnection.scanFile` 对已删除的 [stalePath] 触发对账，
     * 绝不调用 `ContentResolver.delete(...)`，彻底杜绝 FUSE 复用 URI 时误删移动/改名后的新文件。
     */
    fun removeStalePath(ctx: Context, stalePath: String, activePath: String, @Suppress("UNUSED_PARAMETER") video: Boolean) {
        if (stalePath == activePath || File(stalePath).exists()) return
        val latch = CountDownLatch(1)
        runCatching {
            MediaScannerConnection.scanFile(ctx.applicationContext, arrayOf(stalePath), null) { _, _ ->
                latch.countDown()
            }
        }.onFailure {
            Log.w(TAG, "stale path scan cleanup failed: $stalePath", it)
            latch.countDown()
        }
        runCatching { latch.await(SCAN_WAIT_MS, TimeUnit.MILLISECONDS) }
    }

    /**
     * 批量异步通知媒体库清理已消失旧路径的残留记录，分块调用 `scanFile` 且不阻塞批量传输收尾。
     */
    fun removeStalePathsAsync(ctx: Context, staleActivePairs: List<Pair<String, String>>) {
        if (staleActivePairs.isEmpty()) return
        val stalePaths = staleActivePairs.mapNotNull { (stalePath, activePath) ->
            if (stalePath == activePath || File(stalePath).exists()) null else stalePath
        }
        if (stalePaths.isEmpty()) return
        val appCtx = ctx.applicationContext ?: ctx
        stalePaths.chunked(200).forEach { chunk ->
            runCatching {
                MediaScannerConnection.scanFile(appCtx, chunk.toTypedArray(), null, null)
            }.onFailure { Log.w(TAG, "batch stale path cleanup failed", it) }
        }
    }

    /** 相册通知系统媒体库刷新计划 */
    data class AlbumRefreshPlan(
        val existingPaths: List<String>,
        val stalePaths: List<String>
    ) {
        val totalCount: Int get() = existingPaths.size + stalePaths.size
    }

    /** 相册媒体通知结果汇总 */
    data class AlbumSyncReport(
        val scannedFiles: Int,
        val cleanedStale: Int
    )

    /**
     * 汇总一个相册内需要通知系统媒体库重新扫描的条目（纯函数，可直接单测）：
     * - [existingPaths]：目录现存媒体文件与当前已加载条目的去重并集；
     * - [stalePaths]：媒体库里仍登记在该目录下、但磁盘已不存在的残留旧路径。
     */
    internal fun collectAlbumRefreshTargets(
        diskMediaFiles: List<File>,
        items: List<PhotoItem>,
        mediaStorePaths: List<String>,
        albumDirPath: String?,
        fileExists: (String) -> Boolean = { File(it).exists() }
    ): AlbumRefreshPlan {
        val existing = LinkedHashSet<String>(diskMediaFiles.size + items.size)
        for (f in diskMediaFiles) {
            if (fileExists(f.absolutePath)) existing.add(f.absolutePath)
        }
        for (item in items) {
            if (fileExists(item.path)) existing.add(item.path)
        }

        val stale = LinkedHashSet<String>()
        val targetDirs = if (albumDirPath != null) setOf(albumDirPath)
        else items.mapNotNullTo(HashSet()) { it.dirPath.takeIf(String::isNotBlank) }
        for (msPath in mediaStorePaths) {
            if (msPath.isBlank()) continue
            val parent = File(msPath).parent.orEmpty()
            if (targetDirs.isNotEmpty() && parent !in targetDirs) continue
            if (!fileExists(msPath)) stale.add(msPath)
        }
        return AlbumRefreshPlan(
            existingPaths = existing.toList(),
            stalePaths = stale.toList()
        )
    }

    /** Android 11+ ModernMediaScanner 跳过「mtime 与大小均未变」的文件；临时推后 2 秒再扫可强制触发重索引与缩略图失效 */
    internal fun computeForceScanMtime(origMtimeMs: Long): Long? =
        if (origMtimeMs > 0L) origMtimeMs + 2_000L else null

    /**
     * 对一组现存文件执行「临时推后 mtime +2s → 同步 scanFile → 还原原 mtime」的强制媒体库重扫：
     * 解决仅改名或互换文件名时因大小和修改时间未变导致系统媒体库跳过扫描、系统相册缩略图一直不更新的问题。
     */
    fun forceRescanPaths(
        ctx: Context,
        paths: Collection<String>,
        onChunkDone: (done: Int, total: Int) -> Unit = { _, _ -> }
    ) {
        val list = paths.distinct()
        if (list.isEmpty()) return
        val appCtx = ctx.applicationContext ?: ctx
        val total = list.size
        var done = 0
        list.chunked(50).forEach { chunk ->
            val origMtimes = HashMap<String, Long>(chunk.size * 2)
            try {
                for (p in chunk) {
                    val f = File(p)
                    if (!f.exists()) continue
                    val orig = f.lastModified()
                    val bumped = computeForceScanMtime(orig) ?: continue
                    if (FileTimeSetter.set(f, bumped).ok) {
                        origMtimes[p] = orig
                    }
                }
                val latch = CountDownLatch(chunk.size)
                val queued = runCatching {
                    MediaScannerConnection.scanFile(appCtx, chunk.toTypedArray(), null) { _, _ ->
                        latch.countDown()
                    }
                    true
                }.onFailure {
                    Log.w(TAG, "forceRescanPaths scanFile chunk failed", it)
                }.getOrDefault(false)
                if (queued) {
                    val waitMs = (chunk.size * 120L).coerceIn(SCAN_WAIT_MS, 12_000L)
                    runCatching { latch.await(waitMs, TimeUnit.MILLISECONDS) }
                }
            } finally {
                for ((p, orig) in origMtimes) {
                    runCatching { FileTimeSetter.set(File(p), orig) }
                }
            }
            done += chunk.size
            onChunkDone(done.coerceAtMost(total), total)
        }
        runCatching { appCtx.contentResolver.notifyChange(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null) }
        runCatching { appCtx.contentResolver.notifyChange(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null) }
    }

    /**
     * 通知系统媒体库重新扫描当前相册：
     * 1. 对相册内现存图片/视频执行强制重扫（临时 +2s mtime 后立刻还原），确保系统相册刷新缩略图与文件名；
     * 2. 扫描已失效的媒体库幽灵路径触发对账清理（不调用 delete）；
     * 3. 主动发出 Images / Video 集合变更通知，推动系统相册刷新界面与缩略图缓存。
     */
    fun notifyAlbumMediaStore(
        ctx: Context,
        albumDirPath: String?,
        items: List<PhotoItem>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): AlbumSyncReport {
        val appCtx = ctx.applicationContext ?: ctx
        val diskFiles = if (albumDirPath != null) {
            runCatching {
                File(albumDirPath).listFiles()?.filter { f ->
                    f.isFile && MediaExt.isMedia(f.extension.lowercase())
                }.orEmpty()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val msPaths = queryAlbumMediaStorePaths(appCtx, albumDirPath)
        val plan = collectAlbumRefreshTargets(
            diskMediaFiles = diskFiles,
            items = items,
            mediaStorePaths = msPaths,
            albumDirPath = albumDirPath
        )

        val total = plan.totalCount
        onProgress(0, total)
        var done = 0
        if (plan.existingPaths.isNotEmpty()) {
            forceRescanPaths(appCtx, plan.existingPaths) { scannedDone, _ ->
                done = scannedDone
                onProgress(done.coerceAtMost(total), total)
            }
        }
        plan.stalePaths.chunked(50).forEach { chunk ->
            val latch = CountDownLatch(chunk.size)
            val queued = runCatching {
                MediaScannerConnection.scanFile(appCtx, chunk.toTypedArray(), null) { _, _ ->
                    latch.countDown()
                }
                true
            }.onFailure {
                Log.w(TAG, "notifyAlbumMediaStore stale scanFile chunk failed", it)
            }.getOrDefault(false)
            if (queued) {
                val waitMs = (chunk.size * 120L).coerceIn(SCAN_WAIT_MS, 12_000L)
                runCatching { latch.await(waitMs, TimeUnit.MILLISECONDS) }
            }
            done += chunk.size
            onProgress(done.coerceAtMost(total), total)
        }

        // 双表显式补发一次变更通知，催促第三方/系统相册刷新目录缓存
        runCatching { appCtx.contentResolver.notifyChange(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null) }
        runCatching { appCtx.contentResolver.notifyChange(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null) }

        return AlbumSyncReport(
            scannedFiles = plan.existingPaths.size,
            cleanedStale = plan.stalePaths.size
        )
    }

    @Suppress("DEPRECATION")
    private fun queryAlbumMediaStorePaths(ctx: Context, albumDirPath: String?): List<String> {
        if (albumDirPath.isNullOrBlank()) return emptyList()
        val prefix = albumDirPath.trimEnd(File.separatorChar) + File.separator
        val out = ArrayList<String>()
        val proj = arrayOf(MediaStore.MediaColumns.DATA)
        val sel = "${MediaStore.MediaColumns.DATA} LIKE ?"
        val args = arrayOf("$prefix%")
        for (col in arrayOf(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)) {
            runCatching {
                ctx.contentResolver.query(col, proj, sel, args, null)?.use { c ->
                    while (c.moveToNext()) {
                        val p = c.getString(0) ?: continue
                        if (File(p).parent == albumDirPath) out.add(p)
                    }
                }
            }.onFailure { Log.w(TAG, "queryAlbumMediaStorePaths failed for $albumDirPath", it) }
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun findByPath(ctx: Context, path: String, video: Boolean): Uri? {        val col = collection(video)
        return runCatching {
            val proj = arrayOf(MediaStore.MediaColumns._ID)
            val sel = "${MediaStore.MediaColumns.DATA} = ?"
            ctx.contentResolver.query(col, proj, sel, arrayOf(path), null)?.use { c ->
                if (c.moveToFirst()) ContentUris.withAppendedId(col, c.getLong(0)) else null
            }
        }.getOrNull()
    }

    private fun android.database.Cursor.getLongOrNull(idx: Int): Long? =
        if (isNull(idx)) null else getLong(idx).takeIf { it > 0L }
}
