package com.chocay.lumigallery.file

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.util.Log
import java.io.File
import org.json.JSONObject

/**
 * 回收站：自己搬文件，不用系统的 trash 机制。
 *
 * ## 为什么要自己搬
 *
 * `MediaStore.createTrashRequest` 在不同 ROM 上行为不一致：AOSP 是原地改名成
 * `.trashed-<时间戳>-原名`，小米等机型是移到 `DCIM/.globalTrash` 并只加一个点。
 * 更麻烦的是「被删了却查不出来」—— 有的 ROM 移完文件不写 `IS_TRASHED`，
 * 按媒体库查回收站是空的。用户看到的就是「文件还在原相册、回收站里又没有」。
 *
 * 所以这里统一成一套固定行为：
 *  - 文件移到所属相册下的 `<相册>/.TRASH/`（应用专属回收站，与系统 `.globalTrash` 隔离，同卷瞬间移动），
 *    文件名前加 `.pt_<13位删除时间戳>_`（`IMG_1.jpg` → `.pt_1733640000000_IMG_1.jpg`）；
 *  - 原路径可直接由 `<相册>/.TRASH/..` + 原文件名推导，删除时间戳与文件大小直接由前缀和 `File.length()` 获取，无需 `.index.json`；
 *  - 恢复或清空后若 `.TRASH` 内已无剩余照片/视频，自动清理 `.nomedia` 并删除空的 `.TRASH` 文件夹；
 *  - 同时兼容读取/恢复/清理旧版 `DCIM/.photoTimeTrash` 中的残留文件。
 *
 * 目录本身以点开头，[PhotoScanner] 的隐藏目录规则会整目录跳过，
 * 文件名也以点开头，[MediaExt.isHiddenName] 会挡掉单个文件 —— 两处都不用另写判断。
 */
object TrashBin {

    private const val TAG = "TrashBin"

    /** 应用专属回收站目录名（位于各相册目录下） */
    const val DIR_NAME = ".TRASH"

    /** 旧版全局回收站目录名（位于 `DCIM` 下，用于平滑迁移清理） */
    const val LEGACY_DIR_NAME = ".photoTimeTrash"
    private const val INDEX_NAME = ".index.json"
    private const val NOMEDIA_NAME = ".nomedia"
    private const val TRASH_PREFIX = ".pt_"
    private val TRASH_NAME_REGEX = Regex("^\\.pt_(\\d+)_(.+)$")

    enum class Action { RESTORE, PURGE }

    data class ParsedTrashName(
        val originalName: String,
        val trashedAt: Long?
    )

    data class Entry(
        val file: File,
        /** 原始文件名（已去掉回收站前缀） */
        val name: String,
        /** 回收前的绝对路径；null = 旧版无索引文件，无法自动确定原相册 */
        val originalPath: String?,
        val sizeBytes: Long,
        /** 毫秒时间戳 */
        val trashedAt: Long,
        val isVideo: Boolean,
        val albumDir: String? = originalPath?.let { File(it).parent },
        val albumName: String? = originalPath?.let { File(it).parentFile?.name }
    ) {
        val canRestore: Boolean get() = originalPath != null
    }

    data class Result(val ok: Int, val failed: List<String>)

    @Volatile
    internal var dirOverride: File? = null

    /** 单测或特殊场景下可禁用系统公共目录兜底扫描 */
    @Volatile
    internal var includeSystemPublicDirs: Boolean = true

    /** 旧版全局回收站目录：`<内部存储>/DCIM/.photoTimeTrash` */
    fun legacyDir(): File? {
        dirOverride?.let { return it }
        return runCatching {
            File(File(Environment.getExternalStorageDirectory(), "DCIM"), LEGACY_DIR_NAME)
        }.getOrNull()
    }

    /** 指定相册目录下的回收站目录：`<albumDir>/.TRASH` */
    fun trashDirForAlbum(albumDir: File): File = File(albumDir, DIR_NAME)

    // ---------------------------------------------------------------- 纯函数（可单测）

    /** 进回收站后的文件名：`.pt_<13位时间戳>_<原文件名>`，自包含删除时间戳与原始文件名 */
    fun trashNameOf(original: String, trashedAtMs: Long = System.currentTimeMillis()): String {
        val ts = trashedAtMs.coerceAtLeast(0L).toString().padStart(13, '0')
        return "$TRASH_PREFIX${ts}_$original"
    }

    /** 解析回收站文件名，提取原始文件名与删除时间戳（兼容旧版 `.原文件名`） */
    fun parseTrashName(trashName: String): ParsedTrashName {
        val match = TRASH_NAME_REGEX.matchEntire(trashName)
        if (match != null) {
            val ts = match.groupValues[1].toLongOrNull()
            val orig = match.groupValues[2]
            if (ts != null && orig.isNotEmpty()) {
                return ParsedTrashName(originalName = orig, trashedAt = ts)
            }
        }
        return ParsedTrashName(originalName = trashName.removePrefix("."), trashedAt = null)
    }

    /** 从回收站文件名还原原始文件名 */
    fun originalNameOf(trashName: String): String = parseTrashName(trashName).originalName

    /**
     * 起一个不撞名的回收站文件名。
     *
     * 同毫秒内在同一相册连续删除同名文件时，优先把时间戳递增 1ms 避免撞名且保留原名；
     * 若仍撞名再加 `(1)` 区分，扩展名保持在最后。
     */
    fun uniqueTrashName(
        taken: Set<String>,
        original: String,
        trashedAtMs: Long = System.currentTimeMillis()
    ): String {
        val baseTs = trashedAtMs.coerceAtLeast(0L)
        for (offset in 0 until 1000) {
            val candidate = trashNameOf(original, baseTs + offset)
            if (candidate !in taken) return candidate
        }
        val dot = original.lastIndexOf('.')
        val stem = if (dot > 0) original.substring(0, dot) else original
        val ext = if (dot > 0) original.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = trashNameOf("$stem($i)$ext", baseTs)
            if (candidate !in taken) return candidate
            i++
        }
    }

    /** 恢复到原路径时如果已经有同名文件，加 `(1)`，别覆盖用户现在的文件 */
    fun uniqueTargetName(taken: Set<String>, name: String): String {
        if (name !in taken) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = "$stem($i)$ext"
            if (candidate !in taken) return candidate
            i++
        }
    }

    // ---------------------------------------------------------------- 列表

    /**
     * 列出各相册 `.TRASH` 与旧版 `DCIM/.photoTimeTrash` 里的照片和视频，按最新删除时间降序排列。
     */
    fun list(
        albumDirs: Collection<String> = emptyList(),
        searchRoots: Collection<String> = emptyList()
    ): List<Entry> {
        val trashDirs = LinkedHashMap<String, File>()
        fun addTrashDir(d: File?) {
            if (d == null || !d.isDirectory) return
            val key = runCatching { d.canonicalPath }.getOrDefault(d.absolutePath)
            trashDirs.putIfAbsent(key, d)
        }

        for (dirPath in albumDirs) {
            if (dirPath.isBlank()) continue
            addTrashDir(trashDirForAlbum(File(dirPath)))
        }

        val rootsToCheck = LinkedHashSet<File>()
        for (r in searchRoots) {
            if (r.isNotBlank()) rootsToCheck.add(File(r))
        }
        if (includeSystemPublicDirs) {
            runCatching { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM) }
                .getOrNull()?.let { rootsToCheck.add(it) }
            runCatching { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES) }
                .getOrNull()?.let { rootsToCheck.add(it) }
        }
        for (root in rootsToCheck) {
            if (!root.isDirectory) continue
            addTrashDir(trashDirForAlbum(root))
            val children = runCatching { root.listFiles { f -> f.isDirectory && !f.name.startsWith(".") } }.getOrNull()
            children?.forEach { child ->
                addTrashDir(trashDirForAlbum(child))
            }
        }

        val out = ArrayList<Entry>()
        val seenFiles = HashSet<String>()

        for (d in trashDirs.values) {
            val files = runCatching { d.listFiles() }.getOrNull() ?: continue
            val mediaFiles = files.filter {
                it.isFile && it.name != INDEX_NAME && it.name != NOMEDIA_NAME && MediaExt.isMedia(it.extension.lowercase())
            }
            if (mediaFiles.isEmpty()) {
                cleanupEmptyTrashDir(d)
                continue
            }
            val albumDirFile = d.parentFile
            val albumDirPath = albumDirFile?.absolutePath
            val albumName = albumDirFile?.name
            for (f in mediaFiles) {
                val fKey = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                if (!seenFiles.add(fKey)) continue
                val parsed = parseTrashName(f.name)
                val origName = parsed.originalName
                val origPath = albumDirFile?.let { File(it, origName).absolutePath }
                val trashedAt = parsed.trashedAt ?: f.lastModified().takeIf { it > 0L } ?: 0L
                out.add(
                    Entry(
                        file = f,
                        name = origName,
                        originalPath = origPath,
                        sizeBytes = f.length(),
                        trashedAt = trashedAt,
                        isVideo = MediaExt.isVideo(origName),
                        albumDir = albumDirPath,
                        albumName = albumName
                    )
                )
            }
        }

        val legacy = legacyDir()
        if (legacy != null && legacy.isDirectory) {
            val files = runCatching { legacy.listFiles() }.getOrNull()
            if (files != null) {
                val mediaFiles = files.filter {
                    it.isFile && it.name != INDEX_NAME && it.name != NOMEDIA_NAME &&
                        it.name.startsWith(".") && MediaExt.isMedia(it.extension.lowercase())
                }
                if (mediaFiles.isEmpty()) {
                    cleanupEmptyTrashDir(legacy)
                } else {
                    val index = readIndex(legacy)
                    for (f in mediaFiles) {
                        val fKey = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                        if (!seenFiles.add(fKey)) continue
                        val meta = index.optJSONObject(f.name)
                        val parsed = parseTrashName(f.name)
                        val origPath = meta?.optString("original")?.takeIf { it.isNotBlank() }
                        val origName = parsed.originalName
                        val trashedAt = meta?.optLong("at")?.takeIf { it > 0L }
                            ?: parsed.trashedAt
                            ?: f.lastModified()
                        out.add(
                            Entry(
                                file = f,
                                name = origName,
                                originalPath = origPath,
                                sizeBytes = f.length(),
                                trashedAt = trashedAt,
                                isVideo = MediaExt.isVideo(origName),
                                albumDir = origPath?.let { File(it).parent },
                                albumName = origPath?.let { File(it).parentFile?.name }
                            )
                        )
                    }
                }
            }
        }

        out.sortByDescending { it.trashedAt }
        return out
    }

    // ---------------------------------------------------------------- 删除 / 恢复

    /**
     * 把文件移进各自相册下的 `.TRASH/` 目录。
     *
     * 同相册内移动必定在同一存储卷，`renameTo` 瞬间完成且无需写入 `.index.json`。
     * 移动完分块通知媒体库重新扫描原路径 —— 否则相册里会留一条指向已不存在文件的记录。
     */
    fun moveToTrash(
        ctx: Context?,
        paths: List<String>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (paths.isEmpty()) return Result(0, emptyList())
        val failed = ArrayList<String>()
        val moved = ArrayList<String>(paths.size)
        val takenCache = HashMap<String, MutableSet<String>>()

        paths.forEachIndexed { idx, p ->
            val src = File(p)
            val parent = src.parentFile
            if (!src.isFile || parent == null) {
                failed.add(p)
            } else {
                val d = trashDirForAlbum(parent)
                if (!d.isDirectory && !d.mkdirs()) {
                    Log.w(TAG, "create trash dir failed: ${d.absolutePath}")
                    failed.add(p)
                } else {
                    ensureNomedia(d)
                    val dKey = d.absolutePath
                    val taken = takenCache.getOrPut(dKey) {
                        runCatching { d.list()?.toHashSet() }.getOrNull() ?: HashSet()
                    }
                    val name = uniqueTrashName(taken, src.name, System.currentTimeMillis())
                    val dst = File(d, name)
                    if (!moveFile(src, dst)) {
                        Log.w(TAG, "move to trash failed: $p")
                        failed.add(p)
                    } else {
                        taken.add(name)
                        moved.add(p)
                    }
                }
            }
            onProgress(idx + 1, paths.size)
        }

        if (moved.isNotEmpty() && ctx != null) rescan(ctx, moved)
        return Result(moved.size, failed)
    }

    /**
     * 不经回收站，直接从存储设备彻底删除指定文件。
     */
    fun deletePermanently(
        ctx: Context?,
        paths: List<String>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (paths.isEmpty()) return Result(0, emptyList())
        val deleted = ArrayList<String>(paths.size)
        val failed = ArrayList<String>()

        paths.forEachIndexed { idx, p ->
            val f = File(p)
            val gone = if (!f.exists()) false else runCatching { f.delete() }.getOrDefault(false)
            if (gone) {
                deleted.add(p)
            } else {
                Log.w(TAG, "permanent delete failed: $p")
                failed.add(p)
            }
            onProgress(idx + 1, paths.size)
        }

        if (deleted.isNotEmpty() && ctx != null) rescan(ctx, deleted)
        return Result(deleted.size, failed)
    }

    /** 恢复：挪回原路径、去掉时间戳前缀，若 `.TRASH` 已空则删除该空目录，再通知媒体库扫描 */
    fun restore(
        ctx: Context?,
        entries: List<Entry>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (entries.isEmpty()) return Result(0, emptyList())
        val legacy = legacyDir()
        val legacyPath = legacy?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        var legacyIndex: JSONObject? = null
        var legacyDirty = false
        val touchedDirs = LinkedHashMap<String, File>()
        val failed = ArrayList<String>()
        val restored = ArrayList<String>(entries.size)
        val dirCache = HashMap<String, MutableSet<String>>()

        entries.forEachIndexed { idx, e ->
            val original = e.originalPath
            if (original == null) {
                failed.add(e.name)
            } else {
                val target = File(original)
                val parent = target.parentFile
                if (parent != null && !parent.isDirectory) parent.mkdirs()
                val parentKey = parent?.absolutePath.orEmpty()
                val taken = dirCache.getOrPut(parentKey) {
                    runCatching { parent?.list()?.toHashSet() }.getOrNull() ?: HashSet()
                }
                val dstName = uniqueTargetName(taken, target.name)
                val dst = File(parent, dstName)
                val srcTrashDir = e.file.parentFile
                if (!moveFile(e.file, dst)) {
                    Log.w(TAG, "restore failed: ${e.file.absolutePath}")
                    failed.add(e.name)
                } else {
                    taken.add(dstName)
                    if (srcTrashDir != null) {
                        val key = runCatching { srcTrashDir.canonicalPath }.getOrDefault(srcTrashDir.absolutePath)
                        touchedDirs.putIfAbsent(key, srcTrashDir)
                        if (legacyPath != null && key == legacyPath && legacy != null) {
                            val idxObj = legacyIndex ?: readIndex(legacy).also { legacyIndex = it }
                            idxObj.remove(e.file.name)
                            legacyDirty = true
                        }
                    }
                    restored.add(dst.absolutePath)
                }
            }
            onProgress(idx + 1, entries.size)
        }

        if (legacyDirty && legacy != null && legacyIndex != null) {
            writeIndex(legacy, legacyIndex!!)
        }
        touchedDirs.values.forEach { cleanupEmptyTrashDir(it) }
        if (restored.isNotEmpty() && ctx != null) rescan(ctx, restored)
        return Result(restored.size, failed)
    }

    /** 彻底删除：真删，不可恢复；若 `.TRASH` 已空则一并删除空目录 */
    fun purge(
        entries: List<Entry>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (entries.isEmpty()) return Result(0, emptyList())
        val legacy = legacyDir()
        val legacyPath = legacy?.let { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
        var legacyIndex: JSONObject? = null
        var legacyDirty = false
        val touchedDirs = LinkedHashMap<String, File>()
        var ok = 0
        val failed = ArrayList<String>()

        entries.forEachIndexed { idx, e ->
            val srcTrashDir = e.file.parentFile
            val gone = runCatching { e.file.delete() }.getOrDefault(false)
            if (gone) {
                ok++
                if (srcTrashDir != null) {
                    val key = runCatching { srcTrashDir.canonicalPath }.getOrDefault(srcTrashDir.absolutePath)
                    touchedDirs.putIfAbsent(key, srcTrashDir)
                    if (legacyPath != null && key == legacyPath && legacy != null) {
                        val idxObj = legacyIndex ?: readIndex(legacy).also { legacyIndex = it }
                        idxObj.remove(e.file.name)
                        legacyDirty = true
                    }
                }
            } else {
                failed.add(e.name)
            }
            onProgress(idx + 1, entries.size)
        }

        if (legacyDirty && legacy != null && legacyIndex != null) {
            writeIndex(legacy, legacyIndex!!)
        }
        touchedDirs.values.forEach { cleanupEmptyTrashDir(it) }
        return Result(ok, failed)
    }

    // ---------------------------------------------------------------- 内部

    private fun ensureNomedia(trashDir: File) {
        val nomedia = File(trashDir, NOMEDIA_NAME)
        if (!nomedia.exists()) {
            runCatching { nomedia.createNewFile() }
        }
    }

    internal fun cleanupEmptyTrashDir(trashDir: File) {
        if (!trashDir.isDirectory) return
        val files = runCatching { trashDir.listFiles() }.getOrNull() ?: return
        val hasRemaining = files.any { it.name != NOMEDIA_NAME && it.name != INDEX_NAME }
        if (hasRemaining) return
        files.forEach { runCatching { it.delete() } }
        runCatching { trashDir.delete() }
    }

    private fun moveFile(src: File, dst: File): Boolean {
        if (runCatching { src.renameTo(dst) }.getOrDefault(false)) return true
        // 跨卷：复制完校验长度再删源，避免「复制一半就把原文件删了」
        val copied = runCatching {
            src.inputStream().use { i -> dst.outputStream().use { o -> i.copyTo(o) } }
            dst.length() == src.length()
        }.getOrDefault(false)
        if (!copied) {
            runCatching { dst.delete() }
            return false
        }
        return runCatching { src.delete() }.getOrDefault(false)
    }

    private const val RESCAN_CHUNK = 200

    internal fun rescan(ctx: Context, paths: List<String>) {
        val appCtx = ctx.applicationContext ?: ctx
        paths.chunked(RESCAN_CHUNK).forEach { chunk ->
            runCatching {
                MediaScannerConnection.scanFile(appCtx, chunk.toTypedArray(), null, null)
            }.onFailure { Log.w(TAG, "rescan failed", it) }
        }
    }

    private fun readIndex(dir: File): JSONObject {
        val f = File(dir, INDEX_NAME)
        if (!f.isFile) return JSONObject()
        return runCatching { JSONObject(f.readText()) }.getOrDefault(JSONObject())
    }

    private fun writeIndex(dir: File, o: JSONObject) {
        runCatching {
            val json = o.toString() ?: return@runCatching
            val target = File(dir, INDEX_NAME)
            val tmp = File(dir, "$INDEX_NAME.tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(target)) {
                target.delete()
                if (!tmp.renameTo(target)) tmp.delete()
            }
        }.onFailure { Log.w(TAG, "write index failed", it) }
    }
}
