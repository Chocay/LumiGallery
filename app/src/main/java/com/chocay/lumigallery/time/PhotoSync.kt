package com.chocay.lumigallery.time

import android.content.Context
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.model.AlbumEntry
import com.chocay.lumigallery.model.PhotoItem
import java.io.File

/**
 * 增量对账：把「磁盘上现在有什么」和「内存/缓存里记着什么」对上。
 *
 * 只在文件新增、修改或未读全时解析 EXIF；已读取过的条目哪怕在中途被切换打断，
 * 也会按目录保留部分进度，下次切回或后台续传时自动跳过已解析部分。
 */
object PhotoSync {

    fun isFresh(cached: PhotoItem?, cachedMtimeMs: Long?, file: File): Boolean {
        if (cached == null) return false
        val now = runCatching { file.lastModified() }.getOrDefault(0L)
        if (now <= 0L) return false
        if (cachedMtimeMs != now) return false
        val size = runCatching { file.length() }.getOrDefault(-1L)
        return cached.sizeBytes <= 0L || size < 0L || cached.sizeBytes == size
    }

    /** 单个相册同步结果（支持中途暂停保留进度） */
    data class AlbumSyncResult(
        val items: List<PhotoItem>,
        val mtimes: Map<String, Long>,
        val readCount: Int,
        val keptCount: Int,
        val completed: Boolean
    )

    data class Result(
        val items: List<PhotoItem>,
        val mtimes: Map<String, Long>,
        val readCount: Int,
        val keptCount: Int
    )

    /**
     * 对单个相册执行增量对账；若中途被 [shouldStop] 叫停，仍完整返回已读出的条目与 mtime，
     * 由上层增量合入缓存，防止已读进度作废。
     */
    fun syncSingleAlbum(
        ctx: Context?,
        album: AlbumEntry,
        albumExisting: List<PhotoItem>,
        mtimes: Map<String, Long>,
        newestFirst: Boolean,
        onItems: (List<PhotoItem>) -> Unit = {},
        shouldStop: () -> Boolean = { false },
        /** 仅当确实有新增或改动文件需要读取 EXIF 时回调，避免纯 stat 对账闪烁进度条 */
        onHasWork: (Int) -> Unit = {}
    ): AlbumSyncResult {
        if (shouldStop()) {
            val dedupedExisting = albumExisting.distinctBy { it.path }
            return AlbumSyncResult(
                items = dedupedExisting,
                mtimes = mtimes.filterKeys { path -> dedupedExisting.any { it.path == path } },
                readCount = 0,
                keptCount = dedupedExisting.size,
                completed = false
            )
        }

        val byPath = HashMap<String, PhotoItem>(albumExisting.size * 2)
        albumExisting.forEach { byPath[it.path] = it }

        val files = PhotoScanner.listMedia(album.folder)
        val keep = ArrayList<PhotoItem>(files.size)
        val outMtimes = HashMap<String, Long>(files.size * 2)
        val todo = ArrayList<Pair<File, String>>()
        var kept = 0

        files.forEach { (f, ext) ->
            val path = f.absolutePath
            val cached = byPath[path]
            if (isFresh(cached, mtimes[path], f)) {
                keep.add(cached!!)
                outMtimes[path] = mtimes[path] ?: f.lastModified()
                kept++
            } else {
                todo.add(f to ext)
            }
        }

        if (todo.isNotEmpty()) onHasWork(todo.size)

        val fresh = PhotoScanner.scanFiles(
            ctx, todo,
            onItems = { batch ->
                onItems(
                    batch.map { item ->
                        val plan = byPath[item.path]?.plan
                        if (plan != null && plan.manual) item.copy(plan = plan) else item
                    }
                )
            },
            shouldStop = shouldStop
        )

        fresh.forEach { item ->
            outMtimes[item.path] = runCatching { item.file.lastModified() }.getOrDefault(0L)
            val plan = byPath[item.path]?.plan
            keep.add(if (plan != null && plan.manual) item.copy(plan = plan) else item)
        }

        val stopped = shouldStop()
        return AlbumSyncResult(
            items = PhotoScanner.sortByTime(keep, newestFirst),
            mtimes = outMtimes,
            readCount = fresh.size,
            keptCount = kept,
            completed = !stopped
        )
    }

    fun sync(
        ctx: Context,
        albums: List<AlbumEntry>,
        existing: List<PhotoItem>,
        mtimes: Map<String, Long>,
        newestFirst: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        onItems: (List<PhotoItem>) -> Unit = {},
        shouldStop: () -> Boolean = { false }
    ): Result {
        val byPath = HashMap<String, PhotoItem>(existing.size * 2)
        existing.forEach { byPath[it.path] = it }
        val byDir = existing.groupBy { it.dirPath }
        val syncedDirs = albums.mapTo(HashSet(albums.size * 2)) { it.folder.absolutePath }

        val out = ArrayList<PhotoItem>(existing.size)
        val outMtimes = HashMap<String, Long>(existing.size * 2)
        existing.forEach {
            if (it.dirPath !in syncedDirs) {
                out.add(it)
                mtimes[it.path]?.let { m -> outMtimes[it.path] = m }
            }
        }

        var read = 0
        var kept = 0
        albums.forEachIndexed { index, album ->
            val dir = album.folder.absolutePath
            val res = syncSingleAlbum(
                ctx, album, byDir[dir].orEmpty(), mtimes,
                newestFirst, onItems, shouldStop
            )
            read += res.readCount
            kept += res.keptCount
            out.addAll(res.items)
            outMtimes.putAll(res.mtimes)
            onProgress(index + 1, albums.size)
        }
        return Result(out, outMtimes, read, kept)
    }
}
