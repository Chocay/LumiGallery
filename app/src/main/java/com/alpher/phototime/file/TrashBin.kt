package com.alpher.phototime.file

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
 *  - 文件移到 `<内部存储>/DCIM/.photoTimeTrash/`（应用专属回收站，不与系统/其他软件的 `.globalTrash` 混淆），
 *    文件名前加一个点（`IMG_1.jpg` → `.IMG_1.jpg`）；
 *  - 原路径记在同目录的 `.index.json` 里 —— 只靠文件名恢复，回去只能扔在 DCIM 根上；
 *  - 恢复 = 挪回原路径 + 去掉点前缀；彻底删除 = 真删。
 *
 * 目录本身以点开头，[PhotoScanner] 的隐藏目录规则会整目录跳过，
 * 文件名也以点开头，[MediaExt.isHiddenName] 会挡掉单个文件 —— 两处都不用另写判断。
 */
object TrashBin {

    private const val TAG = "TrashBin"

    /** 应用专属回收站目录名，在 `DCIM` 下（不与系统 `.globalTrash` 混用） */
    const val DIR_NAME = ".photoTimeTrash"

    private const val INDEX_NAME = ".index.json"

    enum class Action { RESTORE, PURGE }

    data class Entry(
        val file: File,
        /** 原始文件名（已去掉回收站的点前缀） */
        val name: String,
        /** 回收前的绝对路径；null = 索引里没有，恢复时只能放回 DCIM 根目录 */
        val originalPath: String?,
        val sizeBytes: Long,
        /** 毫秒时间戳 */
        val trashedAt: Long,
        val isVideo: Boolean
    ) {
        val canRestore: Boolean get() = originalPath != null
    }

    data class Result(val ok: Int, val failed: List<String>)

    @Volatile
    internal var dirOverride: File? = null

    /** 回收站根目录：`<内部存储>/DCIM/.photoTimeTrash` */
    fun dir(): File =
        dirOverride ?: File(File(Environment.getExternalStorageDirectory(), "DCIM"), DIR_NAME)

    // ---------------------------------------------------------------- 纯函数（可单测）

    /** 进回收站后的文件名：原名前加一个点 */
    fun trashNameOf(original: String): String = ".$original"

    /** 从回收站文件名还原原始文件名 */
    fun originalNameOf(trashName: String): String = trashName.removePrefix(".")

    /**
     * 起一个不撞名的回收站文件名。
     *
     * 同一张照片被删两次（第一次恢复后又删）就会撞上，加 `(1)` 区分，
     * 扩展名保持在最后。
     */
    fun uniqueTrashName(taken: Set<String>, original: String): String {
        val base = trashNameOf(original)
        if (base !in taken) return base
        val dot = original.lastIndexOf('.')
        val stem = if (dot > 0) original.substring(0, dot) else original
        val ext = if (dot > 0) original.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = ".$stem($i)$ext"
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
     * 列出回收站里的照片和视频。
     *
     * 索引缺失（比如用户手动把文件拖进来）时仍然能列出来，只是 [Entry.originalPath] 为 null，
     * 恢复按钮会禁用 —— 与其猜一个目录塞回去，不如说清楚。
     */
    fun list(): List<Entry> {
        val d = dir()
        if (!d.isDirectory) return emptyList()
        val index = readIndex(d)
        val files = runCatching { d.listFiles() }.getOrNull() ?: return emptyList()
        return files.asSequence()
            .filter { it.isFile && it.name != INDEX_NAME && it.name.startsWith(".") }
            .mapNotNull { f ->
                val ext = f.extension.lowercase()
                if (!MediaExt.isMedia(ext)) return@mapNotNull null
                val meta = index.optJSONObject(f.name)
                Entry(
                    file = f,
                    name = originalNameOf(f.name),
                    originalPath = meta?.optString("original")?.takeIf { it.isNotBlank() },
                    sizeBytes = f.length(),
                    trashedAt = meta?.optLong("at")?.takeIf { it > 0 } ?: f.lastModified(),
                    isVideo = MediaExt.isVideo(ext)
                )
            }
            .sortedByDescending { it.trashedAt }
            .toList()
    }

    // ---------------------------------------------------------------- 删除 / 恢复

    /**
     * 把文件移进回收站。
     *
     * 先 `renameTo`（同卷瞬间完成），失败再复制 + 删源（跨卷，比如文件在 SD 卡上）。
     * 移动完分块通知媒体库重新扫描原路径 —— 否则相册里会留一条指向已不存在文件的记录。
     */
    fun moveToTrash(
        ctx: Context?,
        paths: List<String>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (paths.isEmpty()) return Result(0, emptyList())
        val d = dir()
        if (!d.isDirectory && !d.mkdirs()) {
            return Result(0, paths)
        }
        val index = readIndex(d)
        val taken = runCatching { d.list()?.toHashSet() }.getOrNull() ?: HashSet()
        val failed = ArrayList<String>()
        val moved = ArrayList<String>(paths.size)

        paths.forEachIndexed { idx, p ->
            val src = File(p)
            if (!src.isFile) {
                failed.add(p)
            } else {
                val name = uniqueTrashName(taken, src.name)
                val dst = File(d, name)
                if (!moveFile(src, dst)) {
                    Log.w(TAG, "move to trash failed: $p")
                    failed.add(p)
                } else {
                    taken.add(name)
                    val meta = JSONObject()
                    meta.put("original", p)
                    meta.put("size", dst.length())
                    meta.put("at", System.currentTimeMillis())
                    index.put(name, meta)
                    moved.add(p)
                }
            }
            onProgress(idx + 1, paths.size)
        }

        writeIndex(d, index)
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

    /** 恢复：挪回原路径、去掉点前缀，再让媒体库重新扫描 */
    fun restore(
        ctx: Context?,
        entries: List<Entry>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (entries.isEmpty()) return Result(0, emptyList())
        val d = dir()
        val index = readIndex(d)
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
                if (!moveFile(e.file, dst)) {
                    Log.w(TAG, "restore failed: ${e.file.absolutePath}")
                    failed.add(e.name)
                } else {
                    taken.add(dstName)
                    index.remove(e.file.name)
                    restored.add(dst.absolutePath)
                }
            }
            onProgress(idx + 1, entries.size)
        }

        writeIndex(d, index)
        if (restored.isNotEmpty() && ctx != null) rescan(ctx, restored)
        return Result(restored.size, failed)
    }

    /** 彻底删除：真删，不可恢复 */
    fun purge(
        entries: List<Entry>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Result {
        if (entries.isEmpty()) return Result(0, emptyList())
        val d = dir()
        val index = readIndex(d)
        var ok = 0
        val failed = ArrayList<String>()

        entries.forEachIndexed { idx, e ->
            val gone = runCatching { e.file.delete() }.getOrDefault(false)
            if (gone) {
                ok++
                index.remove(e.file.name)
            } else {
                failed.add(e.name)
            }
            onProgress(idx + 1, entries.size)
        }

        writeIndex(d, index)
        return Result(ok, failed)
    }

    // ---------------------------------------------------------------- 内部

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

    private fun rescan(ctx: Context, paths: List<String>) {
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
