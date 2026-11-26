package com.alpher.phototime

import android.content.Context
import android.content.SharedPreferences
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 照片与视频的「评论 / 备忘」。
 *
 * - 支持多条评论追加与逐条删除，写入时自动记录时间（`yyyy-MM-dd HH:mm`）；
 * - 对支持写 EXIF 的照片格式（jpg / jpeg / png / webp，不区分大小写），直接写入照片自身的
 *   EXIF `UserComment`（与 [PtBackup] 共存于 `PTF1:` 或独立载体 `PTC1:`），卸载重装/拷贝照片
 *   都不会丢失评论，同时通过 [MtimeKeeper] 保住原文件修改时间不被踩坏；
 *   若照片 `APP1` 满额导致写不进，**不**静默回退到本机，直接返回 [SaveStatus.NO_FILE_SPACE] 提示用户；
 * - 仅对格式本身不支持写 EXIF 的文件（HEIC / DNG / 视频）保存在本机 `SharedPreferences`。
 */
object PhotoComment {

    private const val PREFS = "photo_comments"
    private const val PREF_STRUCT_PREFIX = "PTC1_PREF:\n"
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    enum class SaveStatus {
        SAVED_IN_FILE,
        SAVED_LOCAL_ONLY,
        EMPTY_TEXT,
        NO_FILE_SPACE
    }

    data class SaveResult(
        val status: SaveStatus
    ) {
        val ok: Boolean
            get() = status == SaveStatus.SAVED_IN_FILE || status == SaveStatus.SAVED_LOCAL_ONLY
        val savedInFile: Boolean
            get() = status == SaveStatus.SAVED_IN_FILE
    }

    @Volatile
    private var prefs: SharedPreferences? = null

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .also { prefs = it }

    fun supportsExifComment(path: String): Boolean {
        val ext = File(path).extension.lowercase()
        return MediaExt.isImage(ext) && MediaExt.writable(ext)
    }

    fun formatTimestamp(dt: LocalDateTime = LocalDateTime.now()): String = dt.format(TIME_FMT)

    suspend fun load(ctx: Context, path: String): List<PtBackup.CommentEntry> = withContext(Dispatchers.IO) {
        if (supportsExifComment(path)) {
            val fromExif = PtBackup.decodeComments(ExifOps.readRaw(path, ExifInterface.TAG_USER_COMMENT))
            if (fromExif.isNotEmpty()) return@withContext fromExif
        }
        loadPrefs(ctx, path)
    }

    suspend fun add(
        ctx: Context,
        path: String,
        text: String,
        at: LocalDateTime = LocalDateTime.now()
    ): SaveResult = withContext(Dispatchers.IO) {
        val clean = normalize(text) ?: return@withContext SaveResult(SaveStatus.EMPTY_TEXT)
        val cur = loadSync(ctx, path)
        val next = cur + PtBackup.CommentEntry(time = formatTimestamp(at), text = clean)
        persistSync(ctx, path, next)
    }

    suspend fun deleteAt(ctx: Context, path: String, index: Int): SaveResult = withContext(Dispatchers.IO) {
        val cur = loadSync(ctx, path)
        if (index !in cur.indices) return@withContext SaveResult(SaveStatus.EMPTY_TEXT)
        val next = cur.toMutableList().apply { removeAt(index) }
        persistSync(ctx, path, next)
    }

    /** 重命名或恢复文件名后同步迁移本机兜底键（文件内嵌 EXIF 评论会随文件本身一起移动） */
    fun rename(ctx: Context, oldPath: String, newPath: String) {
        if (oldPath == newPath) return
        val p = prefsOf(ctx)
        val raw = p.getString(oldPath, null) ?: return
        p.edit().remove(oldPath).putString(newPath, raw).apply()
    }

    /** 规范化评论文本：去掉首尾空白，空串归一为 null */
    fun normalize(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }

    private fun loadSync(ctx: Context, path: String): List<PtBackup.CommentEntry> {
        if (supportsExifComment(path)) {
            val fromExif = PtBackup.decodeComments(ExifOps.readRaw(path, ExifInterface.TAG_USER_COMMENT))
            if (fromExif.isNotEmpty()) return fromExif
        }
        return loadPrefs(ctx, path)
    }

    private fun persistSync(ctx: Context, path: String, list: List<PtBackup.CommentEntry>): SaveResult {
        if (supportsExifComment(path)) {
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
                savePrefs(ctx, path, emptyList())
                SaveResult(SaveStatus.SAVED_IN_FILE)
            } else {
                // EXIF APP1 满额或写回失败时不回退到本机，让调用方明确提示用户
                SaveResult(SaveStatus.NO_FILE_SPACE)
            }
        }
        savePrefs(ctx, path, list)
        return SaveResult(SaveStatus.SAVED_LOCAL_ONLY)
    }

    internal fun encodePrefs(comments: List<PtBackup.CommentEntry>): String? {
        if (comments.isEmpty()) return null
        val body = comments.joinToString("\n") { c ->
            "cmt=${URLEncoder.encode(c.time, "UTF-8")}|${URLEncoder.encode(c.text, "UTF-8")}"
        }
        return PREF_STRUCT_PREFIX + body
    }

    internal fun decodePrefs(raw: String?): List<PtBackup.CommentEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        if (!raw.startsWith(PREF_STRUCT_PREFIX)) {
            val legacy = normalize(raw) ?: return emptyList()
            return listOf(PtBackup.CommentEntry(time = "", text = legacy))
        }
        return raw.removePrefix(PREF_STRUCT_PREFIX).lineSequence().mapNotNull { line ->
            if (!line.startsWith("cmt=")) return@mapNotNull null
            val payload = line.removePrefix("cmt=")
            val sep = payload.indexOf('|')
            if (sep < 0) return@mapNotNull null
            val time = runCatching { URLDecoder.decode(payload.substring(0, sep), "UTF-8") }.getOrDefault("")
            val text = runCatching { URLDecoder.decode(payload.substring(sep + 1), "UTF-8") }.getOrDefault("")
                .trim()
            if (text.isEmpty()) null else PtBackup.CommentEntry(time = time, text = text)
        }.toList()
    }

    private fun loadPrefs(ctx: Context, path: String): List<PtBackup.CommentEntry> =
        decodePrefs(prefsOf(ctx).getString(path, null))

    private fun savePrefs(ctx: Context, path: String, comments: List<PtBackup.CommentEntry>) {
        val encoded = encodePrefs(comments)
        val e = prefsOf(ctx).edit()
        if (encoded == null) e.remove(path) else e.putString(path, encoded)
        e.apply()
    }
}
