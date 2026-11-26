package com.alpher.phototime

import android.content.Context
import android.content.SharedPreferences

/**
 * 照片与视频的「评论 / 备忘」。
 *
 * 与 [PhotoRotation] 采用相同的本地按路径持久化方案：
 * - 不修改原文件（不触发耗时的整文件 EXIF 重写，也不污染 mtime / PtBackup 占用着的 `UserComment`）；
 * - 照片和视频都能即时保存任意中文与多行文本。
 */
object PhotoComment {

    private const val PREFS = "photo_comments"

    @Volatile
    private var prefs: SharedPreferences? = null

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .also { prefs = it }

    /** 读取评论/备忘；无内容或全空白时返回 null */
    fun of(ctx: Context, path: String): String? =
        normalize(prefsOf(ctx).getString(path, null))

    /** 保存评论；传 null 或全空白视为清除 */
    fun set(ctx: Context, path: String, comment: String?) {
        val v = normalize(comment)
        val e = prefsOf(ctx).edit()
        if (v == null) e.remove(path) else e.putString(path, v)
        e.apply()
    }

    /** 重命名或恢复文件名后同步迁移评论键，避免评论“丢失” */
    fun rename(ctx: Context, oldPath: String, newPath: String) {
        if (oldPath == newPath) return
        val p = prefsOf(ctx)
        val existing = normalize(p.getString(oldPath, null)) ?: return
        p.edit().remove(oldPath).putString(newPath, existing).apply()
    }

    /** 规范化评论文本：去掉首尾空白，空串归一为 null */
    fun normalize(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }
}
