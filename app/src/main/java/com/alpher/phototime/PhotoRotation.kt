package com.alpher.phototime

import android.content.Context
import android.content.SharedPreferences

/**
 * 照片的「显示方向」。
 *
 * 用双指旋转校正一张躺倒的照片后，这个角度要能留下来：下次打开、回到网格、
 * 甚至重装后（缓存还在时）都还是正的。存的是**顺时针角度，0/90/180/270**。
 *
 * 为什么不直接写 EXIF Orientation：
 *  - 只有 JPEG/HEIC 有这个标签，PNG/GIF/WebP 写了也没人认；
 *  - 写进文件是不可逆的（原图被改），而这个功能更多是「我这一边看着别扭」，
 *    不一定代表文件真的错了 —— 保存到本机比改原图安全。
 *
 * 键就用绝对路径：照片被外部替换时 mtime 会变，但方向留着也无害，
 * 大不了重新转一次；为它再存一份 mtime 反而让清理逻辑变复杂。
 * 界面层（详情页大图、网格缩略图）统一乘上这个角度，两边才不会一对一错。
 */
object PhotoRotation {

    private const val PREFS = "photo_rotation"
    @Volatile
    private var prefs: SharedPreferences? = null

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .also { prefs = it }

    /** 当前照片的方向（顺时针角度，已归一到 0/90/180/270） */
    fun of(ctx: Context, path: String): Int =
        normalize(prefsOf(ctx).getInt(key(path), 0))

    /** 保存方向。传 0 等于清除（恢复成文件里原本的朝向） */
    fun set(ctx: Context, path: String, degrees: Int) {
        val v = normalize(degrees)
        val e = prefsOf(ctx).edit()
        if (v == 0) e.remove(key(path)) else e.putInt(key(path), v)
        e.apply()
    }

    /** 把任意角度吸到最近的 90°，并归到 [0,360) */
    fun normalize(degrees: Int): Int {
        val snapped = ((degrees % 360) + 360) % 360
        return ((snapped + 45) / 90 * 90) % 360
    }

    /** 手势过程中的浮点角度 → 最近的直角，供松手时吸附 */
    fun snap(degrees: Float): Int = normalize(Math.round(degrees / 90f) * 90)

    private fun key(path: String) = path
}
