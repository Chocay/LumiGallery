package com.alpher.phototime

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 缩略图 / 预览图加载。
 *
 * 照片用 ImageDecoder 而不是 BitmapFactory，因为它**自动应用 EXIF 的旋转标记**：
 * 手机竖拍的照片在文件里常是横的 + 一个 Orientation=6，BitmapFactory 解出来是躺着的，
 * 得自己读 EXIF 再转；ImageDecoder 直接给正立的图。
 *
 * 视频没有那种标记，要用 MediaMetadataRetriever 抽一帧，旋转角度在容器的 tkhd 里，
 * 得自己按 METADATA_KEY_VIDEO_ROTATION 转回来。
 *
 * 缓存按像素占用量算（LruCache 的 sizeOf），超了自动淘汰最早用的。
 */
object ImageLoader {

    /** 内存允许的话最多占 1/6 堆，上限 96MB */
    private val maxCacheKb: Int = run {
        val heapMb = Runtime.getRuntime().maxMemory() / 1024 / 1024
        (heapMb / 6 * 1024).toInt().coerceIn(16 * 1024, 96 * 1024)
    }

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width.toLong() * value.height * 4 / 1024).toInt().coerceAtLeast(1)
    }

    /** 网格缩略图的目标像素（长边） */
    const val THUMB_PX = 360

    /** 详情页预览的目标像素（长边） */
    const val PREVIEW_PX = 1600

    suspend fun load(path: String, targetPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = "$path@$targetPx"
        cache.get(key)?.let { return@withContext it }

        val f = File(path)
        if (!f.exists() || !f.canRead()) return@withContext null

        val bmp = if (MediaExt.isVideo(f.extension.lowercase())) {
            decodeVideo(f, targetPx)
        } else {
            decodeImage(f, targetPx)
        } ?: return@withContext null

        val image = bmp.asImageBitmap()
        cache.put(key, image)
        image
    }

    private fun decodeImage(f: File, targetPx: Int): Bitmap? = runCatching {
        val source = ImageDecoder.createSource(f)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // SOFTWARE 解码：硬件位图不能用于自定义绘制，部分 ROM 上还会直接抛异常
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val w = info.size.width
            val h = info.size.height
            val longest = maxOf(w, h)
            if (longest > targetPx && longest > 0) {
                val scale = targetPx.toFloat() / longest
                decoder.setTargetSize(
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1)
                )
            }
        }
    }.getOrNull()

    /**
     * 从视频里抽一帧当封面。
     *
     * 取 **10% 时长处**的关键帧，而不是第 0 帧 —— 手机视频开头常常是黑场或转场，
     * 拿 0 帧做封面会是一整块黑的。抽不到再退回任意一帧。
     */
    private fun decodeVideo(f: File, targetPx: Int): Bitmap? = runCatching {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(f.absolutePath)
            val dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.trim()?.toLongOrNull() ?: 0L
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.trim()?.toIntOrNull() ?: 0
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.trim()?.toIntOrNull() ?: 0
            val rotation = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.trim()?.toIntOrNull() ?: 0

            val atUs = if (dur > 0) dur * 100L else 1_000_000L
            val frame = if (w > 0 && h > 0 && maxOf(w, h) > targetPx) {
                val scale = targetPx.toFloat() / maxOf(w, h)
                mmr.getScaledFrameAtTime(
                    atUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    (w * scale).toInt().coerceAtLeast(1),
                    (h * scale).toInt().coerceAtLeast(1)
                )
            } else {
                mmr.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: mmr.frameAtTime
            }
            frame?.let { rotate(it, rotation) }
        } finally {
            runCatching { mmr.release() }
        }
    }.getOrNull()

    private fun rotate(src: Bitmap, deg: Int): Bitmap {
        val d = ((deg % 360) + 360) % 360
        if (d == 0) return src
        val m = Matrix().apply { postRotate(d.toFloat()) }
        return runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }.getOrDefault(src)
    }

    /** 重新扫描后文件可能变了，清掉缓存里的旧图 */
    fun clear() {
        cache.evictAll()
    }

    /**
     * 只清掉某几张的缓存（删除照片后用）。
     *
     * LruCache 没有按前缀删除的接口，只能遍历快照按 key 前缀匹配。
     * 直接 [clear] 会让整屏缩略图重新解码，视觉上闪一下，还白烧 CPU。
     */
    fun forget(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val targets = paths.toHashSet()
        for (key in cache.snapshot().keys) {
            if (key.substringBeforeLast('@') in targets) cache.remove(key)
        }
    }
}

/**
 * 在 Compose 里取一张图；离开组合自动取消，切换照片自动重取。
 */
@Composable
fun rememberImage(path: String, targetPx: Int): ImageBitmap? {
    val state = produceState<ImageBitmap?>(initialValue = null, path, targetPx) {
        value = ImageLoader.load(path, targetPx)
    }
    return state.value
}
