package com.alpher.lumigallery.file

import android.content.Context
import android.util.Log
import com.alpher.lumigallery.media.MediaRefresh
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.RenameTemplate
import com.alpher.lumigallery.model.toEpochMillis
import java.io.File

/**
 * 相册创建、照片/视频跨相册移动与复制。
 *
 * 移动或复制过程严格保留原文件修改时间（mtime），并同步更新系统媒体库
 * （`DATE_MODIFIED` 与 `DATE_TAKEN`），保证外部相册时间线与排序完全一致。
 */
object MediaTransfer {

    private const val TAG = "MediaTransfer"
    private val PTF_SUFFIX_RE = Regex("^(.*)_PTF([0-9]+)$")

    /**
     * 计算「修改即另保存」的目标文件名：
     * - 原文件名无 `_PTF<N>` 后缀时生成 `<name>_PTF1.<ext>`；
     * - 已有 `_PTF<N>` 后缀时在序号基础上加 1（`_PTF1` → `_PTF2`），避免文件名无限拉长；
     * - 若目标目录中对应序号已存在，则继续顺延递增直至不重名。
     */
    fun nextSaveAsName(fileName: String, exists: (String) -> Boolean): String {
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        val match = PTF_SUFFIX_RE.matchEntire(base)
        val stem: String
        var num: Int
        if (match != null) {
            stem = match.groupValues[1]
            num = (match.groupValues[2].toIntOrNull() ?: 0) + 1
        } else {
            stem = base
            num = 1
        }
        while (true) {
            val candidate = "${stem}_PTF${num}${ext}"
            if (!exists(candidate)) return candidate
            num++
        }
    }

    /**
     * 在同目录下为 [src] 生成一份保留原文件修改时间的 `_PTF<N>` 副本，供后续写入修改内容。
     */
    fun cloneForSaveAs(src: File): File? {
        if (!src.isFile) return null
        val dir = src.parentFile ?: return null
        val origMtime = src.lastModified().takeIf { it > 0L }
        val nextName = nextSaveAsName(src.name) { candidate ->
            File(dir, candidate).exists()
        }
        val dst = File(dir, nextName)
        val err = copyWithMtime(src, dst, origMtime)
        return if (err == null && dst.isFile) dst else null
    }

    enum class Mode(val label: String) {
        MOVE("移动到相册"),
        COPY("复制到相册")
    }

    data class CreateResult(
        val ok: Boolean,
        val dir: File?,
        val alreadyExists: Boolean = false,
        val error: String? = null
    )

    data class EntryResult(
        val oldPath: String,
        val newPath: String?,
        val mtimeMs: Long?,
        val error: String? = null
    ) {
        val ok: Boolean get() = newPath != null && error == null
    }

    data class BatchResult(
        val mode: Mode,
        val targetDir: File,
        val entries: List<EntryResult>,
        val skippedSameDir: Int
    ) {
        val okCount: Int get() = entries.count { it.ok }
        val failCount: Int get() = entries.count { !it.ok }
    }

    /** 校验新建相册名称：不能为空、不能带路径分隔符或以 `.` 开头（点目录会被扫描器跳过）。 */
    fun validateAlbumName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith(".")) return null
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains('\u0000')) return null
        if (trimmed == "." || trimmed == "..") return null
        return trimmed
    }

    /** 默认把新建相册放到 `root/DCIM/`（若 `root` 本身就是 `DCIM` 或不存在 `DCIM` 子目录则放 `root` 下）。 */
    fun defaultAlbumParent(root: File): File {
        return if (!root.name.equals("Pictures", ignoreCase = true) && !root.name.equals("DCIM", ignoreCase = true)) {
            File(root, "Pictures")
        } else {
            root
        }
    }

    fun albumParentOptions(root: File): List<File> {
        if (root.name.equals("Pictures", ignoreCase = true) || root.name.equals("DCIM", ignoreCase = true)) {
            return listOf(root)
        }
        return listOf(File(root, "Pictures"), File(root, "DCIM"), root)
    }

    fun createAlbum(root: File, rawName: String, parentDir: File? = null): CreateResult {
        val name = validateAlbumName(rawName)
            ?: return CreateResult(false, null, error = "相册名不能为空，且不能包含斜杠或以点开头")
        val parent = parentDir ?: defaultAlbumParent(root)
        val dir = File(parent, name)
        if (dir.exists()) {
            return if (dir.isDirectory) {
                CreateResult(true, dir, alreadyExists = true)
            } else {
                CreateResult(false, null, error = "同名文件已存在：${dir.name}")
            }
        }
        val created = runCatching { dir.mkdirs() }.getOrDefault(false) || dir.isDirectory
        return if (created) {
            CreateResult(true, dir)
        } else {
            CreateResult(false, null, error = "无法创建目录：${dir.absolutePath}")
        }
    }

    /**
     * 移动或复制一批媒体文件到 [targetDir]，保留原文件的修改时间。
     *
     * @param skipMediaSync 仅用于 JVM 纯文件单元测试（没有 Android Context 媒体库时跳过 ContentResolver 调用）
     */
    fun transfer(
        ctx: Context?,
        items: List<PhotoItem>,
        targetDir: File,
        mode: Mode,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): BatchResult {
        if (!targetDir.isDirectory && !targetDir.mkdirs()) {
            return BatchResult(
                mode = mode,
                targetDir = targetDir,
                entries = items.map { EntryResult(it.path, null, null, "无法访问目标目录") },
                skippedSameDir = 0
            )
        }
        val targetCanonical = runCatching { targetDir.canonicalPath }.getOrDefault(targetDir.absolutePath)
        val taken = HashSet<String>()
        runCatching { targetDir.listFiles() }.getOrNull()?.forEach {
            taken.add(it.name.lowercase())
        }

        val todo = ArrayList<PhotoItem>(items.size)
        var skippedSameDir = 0
        for (item in items) {
            val srcDirCanon = item.file.parentFile?.let {
                runCatching { it.canonicalPath }.getOrDefault(it.absolutePath)
            }
            if (mode == Mode.MOVE && srcDirCanon == targetCanonical) {
                skippedSameDir++
            } else {
                todo.add(item)
            }
        }

        val results = ArrayList<EntryResult>(todo.size)
        val staleMovePairs = if (ctx != null && mode == Mode.MOVE) ArrayList<Pair<String, String>>(todo.size) else null
        todo.forEachIndexed { idx, item ->
            val res = transferSingle(ctx, item, targetDir, mode, taken)
            results.add(res)
            if (staleMovePairs != null && res.ok && res.newPath != null) {
                staleMovePairs.add(res.oldPath to res.newPath)
            }
            onProgress(idx + 1, todo.size)
        }
        if (ctx != null && !staleMovePairs.isNullOrEmpty()) {
            MediaRefresh.removeStalePathsAsync(ctx, staleMovePairs)
        }
        return BatchResult(mode = mode, targetDir = targetDir, entries = results, skippedSameDir = skippedSameDir)
    }

    private fun transferSingle(
        ctx: Context?,
        item: PhotoItem,
        targetDir: File,
        mode: Mode,
        taken: MutableSet<String>
    ): EntryResult {
        val src = item.file
        if (!src.isFile) {
            return EntryResult(item.path, null, null, "源文件不存在：${item.name}")
        }
        val origMtime = src.lastModified().takeIf { it > 0L }
        val ext = src.extension
        val uniqueName = RenameTemplate.uniqueName(src.nameWithoutExtension, ext) {
            taken.contains(it.lowercase())
        }
        val dst = File(targetDir, uniqueName)

        val err = when (mode) {
            Mode.COPY -> copyWithMtime(src, dst, origMtime)
            Mode.MOVE -> moveWithMtime(src, dst, origMtime)
        }
        if (err != null) {
            return EntryResult(item.path, null, origMtime, err)
        }
        if (!dst.isFile) {
            return EntryResult(item.path, null, origMtime, "目标文件不存在：${dst.name}")
        }

        taken.add(dst.name.lowercase())
        val finalMtime = dst.lastModified().takeIf { it > 0L } ?: origMtime
        if (ctx != null) {
            runCatching {
                MediaRefresh.refresh(
                    ctx = ctx,
                    path = dst.absolutePath,
                    takenMillis = item.exifTime?.toEpochMillis(),
                    modifiedMillis = finalMtime,
                    video = item.isVideo
                )
            }.onFailure { Log.w(TAG, "media refresh failed for ${dst.absolutePath}", it) }
        }
        if (!dst.isFile) {
            return EntryResult(item.path, null, origMtime, "移动后目标文件丢失：${dst.name}")
        }
        return EntryResult(item.path, dst.absolutePath, finalMtime)
    }

    private fun copyWithMtime(src: File, dst: File, origMtime: Long?): String? {
        val copied = runCatching {
            src.inputStream().use { input ->
                dst.outputStream().use { output -> input.copyTo(output) }
            }
            dst.length() == src.length()
        }.getOrElse { t ->
            Log.w(TAG, "copy failed: ${src.absolutePath} -> ${dst.absolutePath}", t)
            runCatching { dst.delete() }
            return t.message ?: "复制失败"
        }
        if (!copied || !dst.isFile) {
            runCatching { dst.delete() }
            return "复制文件校验失败"
        }
        if (origMtime != null && dst.lastModified() != origMtime) {
            runCatching { dst.setLastModified(origMtime) }
        }
        return null
    }

    private fun moveWithMtime(src: File, dst: File, origMtime: Long?): String? {
        if (runCatching { src.renameTo(dst) }.getOrDefault(false) && dst.isFile && !src.exists()) {
            if (origMtime != null && dst.lastModified() != origMtime) {
                runCatching { dst.setLastModified(origMtime) }
            }
            return null
        }
        // 跨卷（如内部存储 ↔ SD 卡）：先完整复制并恢复修改时间，再删源文件
        val copyErr = copyWithMtime(src, dst, origMtime)
        if (copyErr != null) return copyErr
        if (!runCatching { src.delete() }.getOrDefault(false)) {
            Log.w(TAG, "moved copy ok but failed deleting source: ${src.absolutePath}")
        }
        return null
    }
}
