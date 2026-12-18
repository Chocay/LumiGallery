package com.chocay.lumigallery.media

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaScannerConnection
import androidx.exifinterface.media.ExifInterface
import com.chocay.lumigallery.file.MediaExt
import com.chocay.lumigallery.file.MtimeKeeper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 照片的「显示方向」。
 *
 * - 支持写 EXIF 的照片格式（jpg / jpeg / png / webp），点「保存旋转」时直接将顺时针旋转量
 *   合并写入文件内部的 EXIF `Orientation` 标签（同时用 [MtimeKeeper] 保住文件修改时间），
 *   **其他相册应用与系统文件管理器都能立即识别新方向**，同时清除旧本机偏移并刷新相册缩略图缓存；
 * - 不支持写 EXIF 的只读格式（HEIC / DNG）退回本机持久化（顺时针 0/90/180/270）并触发界面刷新。
 */
object PhotoRotation {

    private const val PREFS = "photo_rotation"
    private val NORMAL_CYCLE = intArrayOf(
        ExifInterface.ORIENTATION_NORMAL,      // 1 (0°)
        ExifInterface.ORIENTATION_ROTATE_90,   // 6 (90° CW)
        ExifInterface.ORIENTATION_ROTATE_180,  // 3 (180°)
        ExifInterface.ORIENTATION_ROTATE_270   // 8 (270° CW)
    )
    private val FLIPPED_CYCLE = intArrayOf(
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL, // 2 (flipX + 0°)
        ExifInterface.ORIENTATION_TRANSVERSE,      // 7 (flipX + 90° CW)
        ExifInterface.ORIENTATION_FLIP_VERTICAL,   // 4 (flipX + 180°)
        ExifInterface.ORIENTATION_TRANSPOSE        // 5 (flipX + 270° CW)
    )

    enum class SaveOutcome {
        NO_CHANGE,
        SAVED_IN_EXIF,
        SAVED_LOCAL_ONLY
    }

    @Volatile
    private var prefs: SharedPreferences? = null

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .also { prefs = it }

    /** 当前本机兜底方向（顺时针角度，0/90/180/270；已写入 EXIF 的照片此处为 0） */
    fun of(ctx: Context, path: String): Int =
        normalize(prefsOf(ctx).getInt(key(path), 0))

    /** 仅保存本机方向。传 0 等于清除 */
    fun set(ctx: Context, path: String, degrees: Int) {
        val v = normalize(degrees)
        val e = prefsOf(ctx).edit()
        if (v == 0) e.remove(key(path)) else e.putInt(key(path), v)
        e.apply()
    }

    /** 根据当前 EXIF `Orientation` 与顺时针追加角度 [clockwiseDeltaDeg]，计算新的 EXIF `Orientation` 值 */
    fun applyExifOrientation(currentExifOrientation: Int, clockwiseDeltaDeg: Int): Int {
        val steps = normalize(clockwiseDeltaDeg) / 90
        if (steps == 0) return currentExifOrientation
        val nIdx = NORMAL_CYCLE.indexOf(currentExifOrientation)
        if (nIdx >= 0) return NORMAL_CYCLE[(nIdx + steps) % 4]
        val fIdx = FLIPPED_CYCLE.indexOf(currentExifOrientation)
        if (fIdx >= 0) return FLIPPED_CYCLE[(fIdx + steps) % 4]
        return NORMAL_CYCLE[steps % 4]
    }

    /**
     * 持久化旋转方向：
     * 优先写入照片文件 EXIF `Orientation`（保持原文件 mtime），并使 [ImageLoader] 缓存失效、
     * 通知媒体库重新扫描；不支持写 EXIF 的图片则写入本机并同样递增版本号让网格立即更新。
     */
    suspend fun saveOrientation(
        ctx: Context,
        path: String,
        targetRotationDeg: Int
    ): SaveOutcome {
        val delta = normalize(targetRotationDeg)
        val f = File(path)
        val ext = f.extension.lowercase()
        val canWriteExif = f.isFile && MediaExt.isImage(ext) && MediaExt.writable(ext)

        val outcome = withContext(Dispatchers.IO) {
            if (canWriteExif) {
                val ok = runCatching {
                    MtimeKeeper.keep(f) {
                        val e = ExifInterface(path)
                        val cur = e.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                        val next = applyExifOrientation(cur, delta)
                        e.setAttribute(ExifInterface.TAG_ORIENTATION, next.toString())
                        e.saveAttributes()
                        val readBack = ExifInterface(path).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_UNDEFINED
                        )
                        if (readBack != next) {
                            throw java.io.IOException("EXIF Orientation 写入未生效：$readBack != $next")
                        }
                    }
                }.isSuccess
                if (ok) {
                    set(ctx, path, 0)
                    runCatching {
                        MediaScannerConnection.scanFile(
                            ctx.applicationContext,
                            arrayOf(path),
                            null,
                            null
                        )
                    }
                    return@withContext SaveOutcome.SAVED_IN_EXIF
                }
            }
            set(ctx, path, delta)
            SaveOutcome.SAVED_LOCAL_ONLY
        }

        ImageLoader.invalidate(path)
        return outcome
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
