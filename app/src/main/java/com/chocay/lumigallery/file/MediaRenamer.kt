package com.chocay.lumigallery.file

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.RenameTemplate
import com.chocay.lumigallery.time.TimeResolver
import java.io.File
import java.time.LocalDateTime

/**
 * 按拍摄时间批量重命名。
 *
 * 只改文件名（主干），扩展名原样保留、时间一律不碰 —— 相册里的位置和「拍摄时间」都不受影响。
 *
 * 难点不在改名，在于**改了文件名之后媒体库要跟着走**：
 * 一条媒体记录用 `DATA`（绝对路径）指向文件，磁盘上名字变了而记录还是旧路径，
 * 相册里就会出现「一张点不开的空图 + 一张没有 EXIF 的新图」。所以两种改法按优先级：
 *  1. 库里有记录 → 直接 `update(DISPLAY_NAME)`，由 MediaProvider 搬文件。行 id、收藏、DATE_TAKEN 全保留；
 *  2. 没记录（或 update 被 ROM 拒了）→ `File.renameTo`，再让扫描器建新行、删掉指向旧路径的旧行。
 *
 * 去重是「基名_1、_2…」，判断依据是**目录里现存的文件名**（转小写比，兼容 FAT/exFAT 的大小写不敏感），
 * 同一批里前面的改名结果也会进缓存，所以同一个时刻的连拍不会互相覆盖。
 */
object MediaRenamer {

    private const val TAG = "MediaRenamer"

    /** 一张的结果；[newPath] 为 null 表示没改成，[error] 说明原因 */
    data class Result(
        val oldPath: String,
        val newPath: String?,
        val error: String? = null
    ) {
        val ok: Boolean get() = newPath != null
        val changed: Boolean get() = newPath != null && newPath != oldPath
    }

    /**
     * 一次批量改名用一个 Session，提供单张与整批规划执行入口。
     */
    class Session(private val ctx: Context) {

        /**
         * 把 [item] 改成 [base]（不含扩展名），重名自动加 `_001`、`_002`。
         * 时间和其它元数据都不动。
         */
        fun renameTo(item: PhotoItem, base: String): Result =
            renameBatch(listOf(item to base)).first()

        /**
         * 整批规划并执行改名：先扣除本批参与改名的所有旧文件名，按传入先后顺序分配最终目标名，
         * 再用拓扑序直接搬移；遇到互相换名/闭环（如 A↔B）或大小写变更时自动经临时文件名中转，
         * 避免多出不必要的 `_001`/`_002` 或互相阻塞。
         */
        fun renameBatch(
            tasks: List<Pair<PhotoItem, String>>,
            onProgress: (Int) -> Unit = {}
        ): List<Result> = executeBatch(tasks, onProgress) { from, to, video ->
            try {
                move(ctx, from, to, video)
            } catch (t: Throwable) {
                Log.w(TAG, "rename failed: ${from.absolutePath} -> ${to.absolutePath}", t)
                t.message ?: t.javaClass.simpleName
            }
        }
    }

    private data class PlannedMove(
        val idx: Int,
        val item: PhotoItem,
        val origFrom: File,
        var currentFile: File,
        val target: File,
        val dirKey: String,
        val ext: String
    ) {
        val currentKey: Pair<String, String> get() = dirKey to currentFile.name.lowercase()
        val targetKey: Pair<String, String> get() = dirKey to target.name.lowercase()
    }

    internal fun planTasks(
        orderedItems: List<PhotoItem>,
        template: String,
        timeOf: (PhotoItem) -> LocalDateTime? = TimeResolver::resolveForRename,
        descendingSameBaseOrder: Boolean = false
    ): List<Pair<PhotoItem, String>>? {
        val parsed = RenameTemplate.parse(template).getOrNull() ?: return null
        // 视频用换过前缀的模板：IMG_yyyyMMdd_HHmmss → VID_yyyyMMdd_HHmmss。
        // 换不动（模板里没有可识别前缀）时两者同一套，靠扩展名区分。
        val videoTemplate = RenameTemplate.videoVariant(template)
        val videoParsed = if (videoTemplate == template) parsed
        else RenameTemplate.parse(videoTemplate).getOrNull() ?: parsed

        val tasks = orderedItems.mapNotNull { item ->
            val time = timeOf(item) ?: return@mapNotNull null
            val base = RenameTemplate.format(if (item.isVideo) videoParsed else parsed, time)
            item to base
        }
        if (!descendingSameBaseOrder || tasks.size <= 1) return tasks

        // 降序视图下，同一时间/同主干名内第 1 个选中的项应拿到最大后缀（如 _002），最后 1 个拿主名，
        // 这样在降序列表里从左到右正好维持勾选/调整后的顺序。
        val out = tasks.toMutableList()
        val indicesByKey = LinkedHashMap<Pair<String, String>, MutableList<Int>>()
        tasks.forEachIndexed { idx, (item, base) ->
            val key = item.dirPath to base.lowercase()
            indicesByKey.getOrPut(key) { ArrayList() }.add(idx)
        }
        for (idxs in indicesByKey.values) {
            if (idxs.size <= 1) continue
            val groupItems = idxs.map { tasks[it] }
            for (k in idxs.indices) {
                out[idxs[k]] = groupItems[idxs.size - 1 - k]
            }
        }
        return out
    }

    internal fun executeBatch(
        tasks: List<Pair<PhotoItem, String>>,
        onProgress: (Int) -> Unit = {},
        mover: (from: File, to: File, video: Boolean) -> String?
    ): List<Result> {
        if (tasks.isEmpty()) return emptyList()

        val results = arrayOfNulls<Result>(tasks.size)
        val dirDiskNames = HashMap<String, Set<String>>()
        val plannedTaken = HashMap<String, MutableSet<String>>()

        fun takenIn(dir: File): MutableSet<String> = plannedTaken.getOrPut(dir.absolutePath) {
            val s = HashSet<String>()
            runCatching { dir.listFiles() }.getOrNull()?.forEach { s.add(it.name.lowercase()) }
            dirDiskNames[dir.absolutePath] = HashSet(s)
            s
        }

        // 第一步：筛出真实存在、目录可读且扩展名不会被破坏的候选条目
        data class Candidate(
            val idx: Int,
            val item: PhotoItem,
            val base: String,
            val file: File,
            val dir: File,
            val ext: String
        )

        val candidates = ArrayList<Candidate>(tasks.size)
        val seenSrc = HashSet<Pair<String, String>>(tasks.size * 2)
        var doneCount = 0

        fun markDone(idx: Int, result: Result) {
            results[idx] = result
            doneCount++
            onProgress(doneCount)
        }

        tasks.forEachIndexed { idx, (item, base) ->
            val f = item.file
            val dir = f.parentFile
            if (dir == null) {
                markDone(idx, Result(item.path, null, "文件没有所在目录：${item.path}"))
                return@forEachIndexed
            }
            if (!f.exists()) {
                markDone(idx, Result(item.path, null, "文件已经不在了"))
                return@forEachIndexed
            }
            val taken = takenIn(dir)
            val srcKey = dir.absolutePath to f.name.lowercase()
            if (!seenSrc.add(srcKey)) {
                markDone(idx, Result(item.path, item.path))
                return@forEachIndexed
            }
            val ext = f.extension
            // 提前校验扩展名不变量（后缀 _001 与真实扩展名之间只有主干变化，不会改 ext）
            val safeBase = RenameTemplate.stripKnownExt(base, ext).ifBlank { "IMG" }
            val probe = File(dir, RenameTemplate.withExt(safeBase, ext))
            if (!probe.extension.equals(ext, ignoreCase = true)) {
                markDone(idx, Result(item.path, null, "扩展名会被改动（.$ext → .${probe.extension}），已放弃这一项"))
                return@forEachIndexed
            }
            candidates.add(Candidate(idx, item, base, f, dir, ext))
        }

        // 本批所有有效文件先把旧名占位从「他人占用表」中腾出来，再严格按先后顺序分派最终名字
        for (c in candidates) {
            takenIn(c.dir).remove(c.file.name.lowercase())
        }

        val pending = ArrayList<PlannedMove>(candidates.size)
        for (c in candidates) {
            val taken = takenIn(c.dir)
            val unique = RenameTemplate.nextUniqueName(c.base, c.ext, taken)
            val target = File(c.dir, unique)
            if (!target.extension.equals(c.ext, ignoreCase = true)) {
                // 理论上已在候选筛选拦截，再兜底一次并把旧名放回占用表
                taken.add(c.file.name.lowercase())
                markDone(
                    c.idx,
                    Result(c.item.path, null, "扩展名会被改动（.${c.ext} → .${target.extension}），已放弃这一项")
                )
                continue
            }
            taken.add(unique.lowercase())
            if (target.absolutePath == c.file.absolutePath) {
                markDone(c.idx, Result(c.item.path, c.item.path))
            } else {
                pending.add(
                    PlannedMove(
                        idx = c.idx,
                        item = c.item,
                        origFrom = c.file,
                        currentFile = c.file,
                        target = target,
                        dirKey = c.dir.absolutePath,
                        ext = c.ext
                    )
                )
            }
        }

        // 第二步：优先按无阻塞拓扑序直接改名；遇到闭环（如 A↔B 互换）或仅改大小写时借临时名拆环
        val activeByKey = HashMap<Pair<String, String>, PlannedMove>(pending.size * 2)
        for (p in pending) {
            activeByKey[p.currentKey] = p
        }
        val failedOccupiedKeys = HashSet<Pair<String, String>>()
        var tempSeq = 0

        fun allocateTempFile(plan: PlannedMove): File {
            val dir = plan.currentFile.parentFile!!
            val taken = takenIn(dir)
            val disk = dirDiskNames[plan.dirKey].orEmpty()
            while (true) {
                tempSeq++
                val tmpName = RenameTemplate.withExt("__ptmp_${plan.idx}_$tempSeq", plan.ext)
                val key = plan.dirKey to tmpName.lowercase()
                val cand = File(dir, tmpName)
                if (!taken.contains(tmpName.lowercase()) &&
                    !disk.contains(tmpName.lowercase()) &&
                    key !in activeByKey &&
                    !cand.exists()
                ) {
                    return cand
                }
            }
        }

        while (pending.isNotEmpty()) {
            var progressed = false
            val it = pending.iterator()
            while (it.hasNext()) {
                val plan = it.next()
                val destKey = plan.targetKey
                if (destKey in failedOccupiedKeys) {
                    activeByKey.remove(plan.currentKey)
                    val cur = plan.currentFile
                    val restoredPath = if (cur.absolutePath != plan.origFrom.absolutePath && !plan.origFrom.exists()) {
                        if (mover(cur, plan.origFrom, plan.item.isVideo) == null) {
                            failedOccupiedKeys.add(plan.dirKey to plan.origFrom.name.lowercase())
                            null
                        } else {
                            failedOccupiedKeys.add(plan.currentKey)
                            cur.absolutePath
                        }
                    } else {
                        failedOccupiedKeys.add(plan.currentKey)
                        null
                    }
                    markDone(plan.idx, Result(plan.item.path, restoredPath, "目标文件名已被占用：${plan.target.name}"))
                    it.remove()
                    progressed = true
                    continue
                }
                if (destKey in activeByKey) continue

                val err = mover(plan.currentFile, plan.target, plan.item.isVideo)
                if (err == null) {
                    activeByKey.remove(plan.currentKey)
                    markDone(plan.idx, Result(plan.item.path, plan.target.absolutePath))
                    it.remove()
                    progressed = true
                } else {
                    activeByKey.remove(plan.currentKey)
                    var reportedPath: String? = null
                    if (plan.currentFile.absolutePath != plan.origFrom.absolutePath && !plan.origFrom.exists()) {
                        // 临时名步骤已成功但落盘失败：尝试回滚到原名，避免留下 __ptmp_ 临时文件
                        val rolledBack = mover(plan.currentFile, plan.origFrom, plan.item.isVideo) == null
                        if (rolledBack) {
                            failedOccupiedKeys.add(plan.dirKey to plan.origFrom.name.lowercase())
                        } else {
                            failedOccupiedKeys.add(plan.currentKey)
                            reportedPath = plan.currentFile.absolutePath
                        }
                    } else {
                        failedOccupiedKeys.add(plan.currentKey)
                    }
                    markDone(plan.idx, Result(plan.item.path, reportedPath, err))
                    it.remove()
                    progressed = true
                }
            }

            if (!progressed && pending.isNotEmpty()) {
                // 沿着占用链找真正落在环上的节点（例如 A↔B 或 a.jpg→A.jpg），借 1 个临时名即可拆环
                var cur: PlannedMove? = pending.first()
                val seen = HashSet<Int>()
                while (cur != null && seen.add(cur.idx)) {
                    cur = activeByKey[cur.targetKey]
                }
                val pivot = cur ?: pending.first()
                val tmpFile = allocateTempFile(pivot)
                val err = mover(pivot.currentFile, tmpFile, pivot.item.isVideo)
                if (err == null) {
                    activeByKey.remove(pivot.currentKey)
                    pivot.currentFile = tmpFile
                    activeByKey[pivot.currentKey] = pivot
                } else {
                    activeByKey.remove(pivot.currentKey)
                    failedOccupiedKeys.add(pivot.currentKey)
                    markDone(pivot.idx, Result(pivot.item.path, null, err))
                    pending.remove(pivot)
                }
            }
        }

        return results.mapIndexed { idx, r ->
            r ?: Result(tasks[idx].first.path, null, "未知状态")
        }
    }

    /**
     * 真正搬文件。
     * @return null = 成功；否则是给用户看的原因
     */
    private fun move(ctx: Context, from: File, to: File, video: Boolean): String? {
        val row = MediaRefresh.findUri(ctx, from.absolutePath, video)

        // 1) 库里有的：改 DISPLAY_NAME，让 MediaProvider 自己搬。
        //    比 renameTo 好的地方是行还是那一行，DATE_TAKEN / 收藏 / 分组都不用重建
        if (row != null) {
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, to.name)
            }
            val claimed = runCatching {
                ctx.contentResolver.update(row, cv, null, null) > 0
            }.getOrDefault(false)

            // 只认「源文件真的不在了」这一种成功：个别 ROM 会返回 1 行但文件没动，
            // 那种情况直接当没改过，走下面的 renameTo
            if (claimed && !from.exists()) {
                if (!to.name.startsWith("__ptmp_")) {
                    // 部分 ROM 仅改 DISPLAY_NAME 不会同步更新 TITLE，导致系统相册仍展示旧文件名
                    val cvTitle = ContentValues().apply {
                        put(MediaStore.MediaColumns.TITLE, to.nameWithoutExtension)
                    }
                    runCatching { ctx.contentResolver.update(row, cvTitle, null, null) }
                    runCatching {
                        android.media.MediaScannerConnection.scanFile(
                            ctx.applicationContext ?: ctx,
                            arrayOf(to.absolutePath),
                            null,
                            null
                        )
                    }
                }
                return null
            }
            if (claimed) Log.w(TAG, "update claimed ok but file not moved")
        }

        if (!from.exists()) return "文件已经不在了"
        if (to.exists()) return "目标文件名已被占用：${to.name}"

        // 2) 直接改名。renameTo 在同一个目录里就是改目录项，不搬数据
        if (!runCatching { from.renameTo(to) }.getOrDefault(false)) {
            return "改名失败（目录不可写或文件名不被支持）"
        }

        // 让扫描器按新路径建一行；若旧路径仍有残留幽灵行再精准删掉，防止 FUSE 自动改址后误删新文件
        MediaRefresh.rescan(ctx, to.absolutePath)
        if (row != null) {
            MediaRefresh.removeStalePath(ctx, from.absolutePath, to.absolutePath, video)
        }
        return if (to.exists()) null else "改名后找不到文件"
    }
}
