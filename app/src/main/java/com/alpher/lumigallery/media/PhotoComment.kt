package com.alpher.lumigallery.media

import androidx.exifinterface.media.ExifInterface
import com.alpher.lumigallery.backup.PtBackup
import com.alpher.lumigallery.file.MediaExt
import com.alpher.lumigallery.file.MtimeKeeper
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 照片评论 / 备忘。
 *
 * - 仅对支持写 EXIF 的照片格式（jpg / jpeg / png / webp，不区分大小写）开放；
 *   HEIC / DNG / GIF 与视频不支持写 EXIF，不提供评论功能；
 * - 评论直接内嵌写入照片自身的 EXIF `UserComment`（与 [PtBackup] 统一使用 `PTF1:` 载体），
 *   卸载重装或拷贝照片都不会丢失，并通过 [MtimeKeeper] 保住原文件修改时间；
 * - 若照片 `APP1` 满额导致写不进，直接返回 [SaveStatus.NO_FILE_SPACE] 提示用户，不静默回退到本机。
 */
object PhotoComment {

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    enum class SaveStatus {
        SAVED_IN_FILE,
        UNSUPPORTED_FORMAT,
        EMPTY_TEXT,
        NO_FILE_SPACE
    }

    data class SaveResult(
        val status: SaveStatus
    ) {
        val ok: Boolean
            get() = status == SaveStatus.SAVED_IN_FILE
    }

    fun supportsExifComment(path: String): Boolean {
        val ext = File(path).extension.lowercase()
        return MediaExt.isImage(ext) && MediaExt.writable(ext)
    }

    fun formatTimestamp(dt: LocalDateTime = LocalDateTime.now()): String = dt.format(TIME_FMT)

    suspend fun load(path: String): List<PtBackup.CommentEntry> = withContext(Dispatchers.IO) {
        loadSync(path)
    }

    suspend fun add(
        path: String,
        text: String,
        at: LocalDateTime = LocalDateTime.now()
    ): SaveResult = withContext(Dispatchers.IO) {
        if (!supportsExifComment(path)) return@withContext SaveResult(SaveStatus.UNSUPPORTED_FORMAT)
        val clean = normalize(text) ?: return@withContext SaveResult(SaveStatus.EMPTY_TEXT)
        val cur = loadSync(path)
        val next = cur + PtBackup.CommentEntry(time = formatTimestamp(at), text = clean)
        persistSync(path, next)
    }

    suspend fun deleteAt(path: String, index: Int): SaveResult = withContext(Dispatchers.IO) {
        if (!supportsExifComment(path)) return@withContext SaveResult(SaveStatus.UNSUPPORTED_FORMAT)
        val cur = loadSync(path)
        if (index !in cur.indices) return@withContext SaveResult(SaveStatus.EMPTY_TEXT)
        val next = cur.toMutableList().apply { removeAt(index) }
        persistSync(path, next)
    }

    /** 规范化评论文本：去掉首尾空白，空串归一为 null */
    fun normalize(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    private fun loadSync(path: String): List<PtBackup.CommentEntry> {
        if (!supportsExifComment(path)) return emptyList()
        return PtBackup.decodeComments(ExifOps.readRaw(path, ExifInterface.TAG_USER_COMMENT))
    }

    private fun persistSync(path: String, list: List<PtBackup.CommentEntry>): SaveResult {
        if (!supportsExifComment(path)) return SaveResult(SaveStatus.UNSUPPORTED_FORMAT)
        val f = File(path)
        if (!f.isFile) return SaveResult(SaveStatus.NO_FILE_SPACE)
        val raw = ExifOps.readRaw(path, ExifInterface.TAG_USER_COMMENT)
        val payload = PtBackup.updateCommentsInPayload(raw, list)
        val wrote = runCatching {
            MtimeKeeper.keep(f) {
                ExifOps.writeRawUserComment(path, payload).getOrThrow()
            }
        }.isSuccess
        return if (wrote) {
            SaveResult(SaveStatus.SAVED_IN_FILE)
        } else {
            // EXIF APP1 满额或写回失败时不回退到本机，让调用方明确提示用户
            SaveResult(SaveStatus.NO_FILE_SPACE)
        }
    }
}
