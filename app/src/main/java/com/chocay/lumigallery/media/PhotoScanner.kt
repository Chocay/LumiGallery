package com.chocay.lumigallery.media

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.chocay.lumigallery.file.MediaExt
import com.chocay.lumigallery.model.AlbumEntry
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.ShootingParams
import com.chocay.lumigallery.model.TimeSource
import com.chocay.lumigallery.model.toLocalDateTime
import com.chocay.lumigallery.time.TimeInfer
import java.io.File
import java.time.LocalDateTime
import java.util.ArrayDeque

/**
 * 两级加载。
 *
 * 第一级 [scanAlbums]：只遍历目录 + stat，建立「文件夹 → 相册」索引。
 *   一万张照片也只是 listFiles 一遍，不碰文件内容。
 * 第二级 [scanAlbum]：用户点进某个相册时，才读这个文件夹里每个文件的时间。
 *
 * 照片读 EXIF，视频读 MP4 容器的 mvhd（外加 MediaMetadataRetriever 拿时长）。
 * 两者都是「打开文件解析头部」，所以同样只能按相册按需读，不能上来就全量。
 */
object PhotoScanner {

    private const val TAG = "PhotoScanner"
    private const val MAX_FILES = 60000
    private const val MAX_DIRS = 5000

    /** 备份目录名；Applier 也会用到 */
    const val BACKUP_DIR = "_orig_backup"

    /** 这些目录进去也是浪费时间（Android/data 下全是缓存图，thumbnails 是系统缩略图） */
    private val SKIP_DIRS = setOf("android", "thumbnails", BACKUP_DIR.lowercase())

    /**
     * 目录要不要跳过。
     *
     * 隐藏目录（`.` 开头）一律不进 —— 回收站 `DCIM/.globalTrash` 正是靠这条挡掉的，
     * 否则它会被当成一个相册列在首页，里面还全是被删掉的照片。
     */
    internal fun shouldSkipDir(name: String): Boolean {
        if (MediaExt.isHiddenName(name)) return true
        return name.lowercase() in SKIP_DIRS
    }

    /**
     * 这个文件要不要忽略。
     *
     * 回收站里的文件必须挡掉，否则用户会看到「刚删的照片重开 app 又出现了」。
     * 两种形态都要挡住：
     *  - `.trashed-<时间戳>-IMG_001.jpg`（AOSP MediaProvider 原地改名）
     *  - `.IMG_001.jpg`（小米等机型移到 `DCIM/.globalTrash` 后加点）
     * 两者都以点开头，统一交给 [MediaExt.isHiddenName] —— 不按具体前缀匹配，
     * 免得又冒出一个没见过的 ROM 实现。
     */
    private fun skipFile(name: String): Boolean = MediaExt.isHiddenName(name)

    // ------------------------------------------------------------ 第一级：相册索引

    /**
     * 扫出所有相册。**不读任何文件内容**。
     *
     * @param onProgress (已遍历目录数, 已发现媒体数)
     */
    fun scanAlbums(
        root: File,
        extraEmptyDirs: Set<String> = emptySet(),
        onProgress: (dirs: Int, files: Int) -> Unit = { _, _ -> }
    ): List<AlbumEntry> {
        if (!root.exists() || !root.isDirectory) return emptyList()

        val out = ArrayList<AlbumEntry>()
        val queue = ArrayDeque<File>()
        queue.add(root)
        var dirs = 0
        var files = 0

        while (queue.isNotEmpty() && dirs < MAX_DIRS && files < MAX_FILES) {
            val dir = queue.poll() ?: continue
            val children = try {
                dir.listFiles()
            } catch (_: Throwable) {
                null
            } ?: continue
            dirs++

            var count = 0
            var cover: File? = null
            var newest = Long.MIN_VALUE

            for (f in children) {
                if (f.isDirectory) {
                    if (!shouldSkipDir(f.name)) queue.add(f)
                    continue
                }
                if (skipFile(f.name)) continue
                val ext = f.extension.lowercase()
                if (!MediaExt.isMedia(ext)) continue
                count++
                val m = f.lastModified()
                if (m > newest) {
                    newest = m
                    cover = f
                }
            }
            files += count

            if ((count > 0 && cover != null) || dir.absolutePath in extraEmptyDirs) {
                out.add(
                    AlbumEntry(
                        folder = dir,
                        root = root,
                        photoCount = count,
                        coverPath = cover?.absolutePath,
                        newestMtime = if (count > 0) newest.coerceAtLeast(0L) else dir.lastModified().coerceAtLeast(0L)
                    )
                )
            }
            if (dirs % 50 == 0) onProgress(dirs, files)
        }

        onProgress(dirs, files)
        val sorted = out.sortedByDescending { it.newestMtime }
        Log.i(TAG, "indexed ${sorted.size} albums / $files files under ${root.absolutePath}")
        return sorted
    }

    /**
     * 仅扫描指定相册目录的张数与最新封面（不递归子目录），用于移动/复制/删除后的毫秒级局部刷新。
     * 返回映射中值为 null 表示该目录已空或不存在（且不在 [extraEmptyDirs] 中）。
     */
    fun scanAlbumDirs(
        root: File,
        dirs: Collection<String>,
        extraEmptyDirs: Set<String> = emptySet(),
    ): Map<String, AlbumEntry?> {
        if (dirs.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, AlbumEntry?>(dirs.size * 2)
        for (dirPath in dirs) {
            val dir = File(dirPath)
            if (!dir.isDirectory || shouldSkipDir(dir.name)) {
                out[dirPath] = null
                continue
            }
            val children = try {
                dir.listFiles()
            } catch (_: Throwable) {
                null
            }
            if (children == null) {
                out[dirPath] = null
                continue
            }
            var count = 0
            var cover: File? = null
            var newest = Long.MIN_VALUE
            for (f in children) {
                if (f.isDirectory || skipFile(f.name)) continue
                val ext = f.extension.lowercase()
                if (!MediaExt.isMedia(ext)) continue
                count++
                val m = f.lastModified()
                if (m > newest) {
                    newest = m
                    cover = f
                }
            }
            out[dirPath] = if ((count > 0 && cover != null) || dir.absolutePath in extraEmptyDirs) {
                AlbumEntry(
                    folder = dir,
                    root = root,
                    photoCount = count,
                    coverPath = cover?.absolutePath,
                    newestMtime = if (count > 0) newest.coerceAtLeast(0L) else dir.lastModified().coerceAtLeast(0L)
                )
            } else {
                null
            }
        }
        return out
    }

    // ------------------------------------------------------------ 第二级：单个相册

    /**
     * 读一个相册里每个文件的时间，生成可编辑条目。
     *
     * @param onProgress (已读个数, 总数)
     */
    fun scanAlbum(
        ctx: Context,
        album: AlbumEntry,
        newestFirst: Boolean,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): List<PhotoItem> {
        val files = listMedia(album.folder)
        if (files.isEmpty()) return emptyList()

        val out = scanFiles(
            ctx, files,
            onProgress = { d, total ->
                // 每 20 张报一次，别把主线程刷爆
                if (d % 20 == 0 || d == total) onProgress(d, total)
            }
        )

        Log.i(TAG, "album ${album.path}: ${out.size} items")
        return sortByTime(out, newestFirst)
    }

    /**
     * 只读这些文件（增量刷新用）。
     *
     * 和 [scanAlbum] 的差别只在于**文件清单是外面给的** —— 对账之后只有新增/改过的
     * 那些需要重读，其余直接用缓存里的对象。
     */
    fun scanFiles(
        ctx: Context?,
        files: List<Pair<File, String>>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
        /** 边读边报：攒够一批（或攒够一段时间）就发一次，界面就能「读到多少显示多少」 */
        onItems: (List<PhotoItem>) -> Unit = {},
        /** 用户切走了就停：不再占着 IO 读一个已经没人看的相册 */
        shouldStop: () -> Boolean = { false }
    ): List<PhotoItem> {
        if (files.isEmpty()) return emptyList()

        val out = ArrayList<PhotoItem>(files.size)
        var emitted = 0
        var lastEmit = SystemClock.elapsedRealtime()
        for ((f, ext) in files) {
            if (shouldStop()) break
            out.add(buildItem(ctx, f, ext))
            // 首屏前 20 张（或 120ms）立刻推送，确保刚进/重进相册即刻出图；
            // 前 300 张小步快推（40 张或 120ms），后续放大批次（200 张或 350ms）兼顾流畅。
            val batchSize = when {
                emitted == 0 -> 20
                out.size < 300 -> 40
                else -> 200
            }
            val intervalMs = if (out.size < 300) 120L else 350L
            val now = SystemClock.elapsedRealtime()
            if (!shouldStop() && (out.size - emitted >= batchSize || now - lastEmit >= intervalMs)) {
                onItems(ArrayList(out.subList(emitted, out.size)))
                emitted = out.size
                lastEmit = now
            }
        }
        if (!shouldStop() && out.size > emitted) {
            onItems(ArrayList(out.subList(emitted, out.size)))
        }
        onProgress(out.size, files.size)
        return out
    }

    /** 列出某个目录**直属**的媒体文件（不递归 —— 子文件夹各算一个相册） */
    fun listMedia(folder: File): List<Pair<File, String>> {
        val children = try {
            folder.listFiles()
        } catch (_: Throwable) {
            null
        } ?: return emptyList()

        val out = ArrayList<Pair<File, String>>(children.size)
        for (f in children) {
            if (f.isDirectory) continue
            if (skipFile(f.name)) continue
            val ext = f.extension.lowercase()
            if (!MediaExt.isMedia(ext)) continue
            out.add(f to ext)
        }
        return out
    }

    /**
     * 相册的习惯是新的在前；同一时刻按文件名稳定排序。
     * 没有时间的始终排到最后（无论正序倒序），免得夹在中间当锚点。
     */
    fun sortByTime(items: List<PhotoItem>, newestFirst: Boolean): List<PhotoItem> {
        val byTime = Comparator<PhotoItem> { x, y ->
            val a = x.displayTime
            val b = y.displayTime
            when {
                a == null && b == null -> 0
                a == null -> 1
                b == null -> -1
                newestFirst -> b.compareTo(a)
                else -> a.compareTo(b)
            }
        }
        return items.sortedWith(byTime.thenBy { it.name.lowercase() })
    }

    // ------------------------------------------------------------ 单个文件

    private fun buildItem(
        ctx: Context?,
        f: File,
        ext: String
    ): PhotoItem {
        val video = MediaExt.isVideo(ext)

        // 照片读 EXIF，视频读容器头；两者的结果都放进 exifTime 这个字段
        val meta = if (video) null else ExifOps.read(f.absolutePath)
        val probe = if (video) VideoProbe.read(f.absolutePath) else null
        val shotInFile = if (video) Mp4Time.read(f.absolutePath) else meta?.time

        val hit = TimeInfer.infer(f.nameWithoutExtension)

        val fileMtime = f.lastModified().takeIf { it > 0L }?.toLocalDateTime()
        // 仅在文件系统取不到 mtime 时才回查媒体库单行，避免全量目录先卡在批量 SQL 查询上
        val modifyTime = fileMtime ?: ctx?.let { MediaRefresh.storedOf(it, f.absolutePath, video) }
            ?.dateModified?.toLocalDateTime()

        var time: LocalDateTime? = null
        var source = TimeSource.NONE
        var note: String? = null

        when {
            shotInFile != null -> {
                time = shotInFile
                source = if (video) TimeSource.CONTAINER else TimeSource.EXIF
                note = null
            }

            hit != null -> {
                time = hit.time; source = hit.source; note = hit.note
            }

            fileMtime != null -> {
                time = fileMtime; source = TimeSource.MTIME
                note = "只能取文件修改时间，通常等于「保存到手机」的时刻"
            }
        }

        val params = if (video) {
            ShootingParams(
                lat = probe?.lat,
                lon = probe?.lon,
                width = probe?.width ?: 0,
                height = probe?.height ?: 0,
                format = ext,
                fileSize = f.length(),
                durationMs = probe?.durationMs ?: 0L
            )
        } else {
            meta?.params ?: ShootingParams(format = ext, fileSize = f.length())
        }

        return PhotoItem(
            file = f,
            exifTime = shotInFile,
            mediaModify = modifyTime,
            hasGps = if (video) (probe?.lat != null && probe.lon != null) else (meta?.hasGps ?: false),
            guessTime = time,
            guessSource = source,
            guessNote = note,
            writable = MediaExt.writable(ext),
            sizeBytes = f.length(),
            params = params,
            isVideo = video,
            isMotionPhoto = !video && MotionPhoto.isMotionPhoto(f),
            isAnimated = !video && AnimatedImage.isAnimatedImage(f)
        )
    }
}
