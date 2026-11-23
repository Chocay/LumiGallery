package com.alpher.phototime

import android.content.Context
import java.io.File

/**
 * 增量对账：把「磁盘上现在有什么」和「内存/缓存里记着什么」对上。
 *
 * 这条链只在**文件真的变了**的时候才读 EXIF：
 *  - 文件还在、`mtime` 和大小都没变 → 直接用内存里的对象（外部工具只读不动 → 零成本）；
 *  - 新增、或者 `mtime`/大小变了 → 重新读这一张（外部软件改过 EXIF、替换过文件都能抓到）；
 *  - 缓存里有、磁盘上没了 → 丢掉（外部删除能立刻反映出来）。
 *
 * 只做「列目录 + stat」，一万张也就几十毫秒；真正的 IO 只落在变化的那些文件上。
 */
object PhotoSync {

    /**
     * 缓存里的这条还能不能直接用。
     *
     * 大小是第二道保险：有些文件系统的 mtime 精度只到秒，同一秒里被替换的文件
     * mtime 可能一样，但大小通常对不上。缓存里没记大小（`0`）时只信 mtime。
     */
    fun isFresh(cached: PhotoItem?, cachedMtimeMs: Long?, file: File): Boolean {
        if (cached == null) return false
        val now = runCatching { file.lastModified() }.getOrDefault(0L)
        if (now <= 0L) return false
        if (cachedMtimeMs != now) return false
        val size = runCatching { file.length() }.getOrDefault(-1L)
        return cached.sizeBytes <= 0L || size < 0L || cached.sizeBytes == size
    }

    /**
     * 同步结果。
     *
     * @param items 对账后的完整清单（只包含 [albums] 里的目录 + 传进来时不属于这些目录的条目）
     * @param mtimes 路径 → 这次对账时看到的 mtime，下一轮判断用
     * @param readCount 这次真正读了 EXIF 的张数
     * @param keptCount 直接复用的张数
     */
    data class Result(
        val items: List<PhotoItem>,
        val mtimes: Map<String, Long>,
        val readCount: Int,
        val keptCount: Int
    )

    /**
     * @param albums 要同步的目录
     * @param existing 内存里现有的条目（可以包含别的目录，那些会原样保留）
     * @param mtimes 上次记录的 mtime（路径 → 毫秒）
     */
    fun sync(
        ctx: Context,
        albums: List<AlbumEntry>,
        existing: List<PhotoItem>,
        mtimes: Map<String, Long>,
        preferFilename: Boolean,
        newestFirst: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        /** 边读边报：新读出的条目（增量，不含已缓存的），界面追加即可 */
        onItems: (List<PhotoItem>) -> Unit = {},
        /** 用户切到别的相册了就停：优先读用户当前停留的那个 */
        shouldStop: () -> Boolean = { false }
    ): Result {
        val byPath = HashMap<String, PhotoItem>(existing.size * 2)
        existing.forEach { byPath[it.path] = it }

        val syncedDirs = albums.mapTo(HashSet(albums.size * 2)) { it.folder.absolutePath }
        val out = ArrayList<PhotoItem>(existing.size)
        val outMtimes = HashMap<String, Long>(existing.size * 2)
        // 不在这次同步范围内的目录（用户没打开过的相册）原样带出去
        existing.forEach {
            if (it.dirPath !in syncedDirs) {
                out.add(it)
                mtimes[it.path]?.let { m -> outMtimes[it.path] = m }
            }
        }

        var read = 0
        var kept = 0
        albums.forEachIndexed { index, album ->
            if (shouldStop()) return@forEachIndexed
            val files = PhotoScanner.listMedia(album.folder)
            val keep = ArrayList<PhotoItem>(files.size)
            val todo = ArrayList<Pair<File, String>>()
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
            val fresh = PhotoScanner.scanFiles(
                ctx, todo, preferFilename,
                onItems = { batch ->
                    // 手动计划是内存里的用户意图，重读文件不会带回来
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
                // 手动时间方案是内存里的用户意图，重读文件不会带回来
                val plan = byPath[item.path]?.plan
                keep.add(if (plan != null && plan.manual) item.copy(plan = plan) else item)
            }
            read += fresh.size
            out.addAll(PhotoScanner.sortByTime(keep, newestFirst))
            onProgress(index + 1, albums.size)
        }
        return Result(out, outMtimes, read, kept)
    }
}
