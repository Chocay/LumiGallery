package com.alpher.phototime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * 缩略图 / 预览图加载。
 *
 * 照片用 ImageDecoder 而不是 BitmapFactory，因为它**自动应用 EXIF 的旋转标记**：
 * 手机竖拍的照片在文件里常是横的 + 一个 Orientation=6，BitmapFactory 解出来是躺着的，
 * 得自己读 EXIF 再转；ImageDecoder 直接给正立的图。
 *
 * ## 分级：同一张照片按"格子多大"取不同档位
 *
 * 4 列一格约 300px、16 列一格只有 70 多 px。一律按 360px 解码的话，16 列时
 * 一屏一百多个格子白白多占二三十 MB，内存缓存能装的张数掉一个量级，
 * 快速下滑时不断重新解码 —— 越滑越慢。所以按档位取图（[THUMB_BUCKETS]）。
 *
 * 格子是**正方形**（`aspectRatio(1f)` + `Crop`），所以缺的像素会直接被放大出来，
 * 档位不能比格子小太多（1.2 倍以内基本看不出来）：
 *
 * | 列数 | 格子(px) | 档位 | 放大倍数 | 单张内存 | 96MB 能装 |
 * |---|---|---|---|---|---|
 * | 4 | ~298 | 360 | 0.83× | ~390KB | ~250 张 |
 * | 5 | ~237 | 256 | 0.93× | ~200KB | ~490 张 |
 * | 8 | ~148 | 160 | 0.93× | ~78KB | ~1200 张 |
 * | 16 | ~73 | 96 | 0.76× | ~28KB | ~3400 张 |
 *
 * 内存里每档是独立的 key（`路径@档位`）；磁盘上优先用**更大那一档**缩下来
 * （几毫秒），而不是重新解一张一千万像素的原图（几十毫秒）。
 */
object ImageLoader {

    /**
     * 内存缓存容量：堆的 1/8，下限 32MB、上限 96MB。
     *
     * 96MB 在 4 列（360 档，单张约 390KB）能装 250 张 ≈ 十屏；
     * 在 16 列（96 档，单张约 28KB）能装三千多张 —— 足够"快速往下滑也不掉队"。
     */
    private val maxCacheKb: Int = run {
        val heapMb = Runtime.getRuntime().maxMemory() / 1024 / 1024
        (heapMb / 8 * 1024).toInt().coerceIn(32 * 1024, 96 * 1024)
    }

    private val cache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width.toLong() * value.height * 4 / 1024).toInt().coerceAtLeast(1)
    }

    /**
     * 允许的缩略图档位（长边像素），从大到小。
     *
     * 档位就是按常见列数反推的：4 列 → 360、5 列 → 256、8 列 → 160、16 列 → 96。
     * 16 列时格子只有 73px，再往下取（64）就开始糊了，96 在 3x 屏上正好一像素对一像素。
     */
    val THUMB_BUCKETS = intArrayOf(360, 256, 160, 96, 64)

    /** 最大档：相册封面、地图标记、详情页底栏缩略图这些地方直接用它 */
    const val THUMB_PX = 360

    /** 详情页预览的目标像素（长边） */
    const val PREVIEW_PX = 1600

    /**
     * 按格子尺寸挑一档：不小于 `cellPx` 的最小档；超出最大档就取最大档。
     *
     * 不额外留余量 —— 档位本身就是按常见列数挑的（360/256/160/96 相对格子
     * 都留了 8%~30%），再加系数只会把小格子推到不必要的上一档。
     */
    fun bucketFor(cellPx: Int): Int =
        THUMB_BUCKETS.lastOrNull { it >= cellPx } ?: THUMB_PX

    /**
     * 同时解码的上限。
     *
     * `Dispatchers.IO` 默认 64 个线程，一次快速滑动能同时塞进去几十个解码任务，
     * 每个都在解原图 —— CPU 和内存带宽互相抢，反而更卡。
     */
    private val decodeSlots = Semaphore(4)

    @Volatile
    private var diskDir: File? = null

    /** 准备磁盘缓存目录。启动时调一次即可，重复调用无副作用。 */
    fun init(ctx: Context) {
        if (diskDir != null) return
        val dir = File(ctx.applicationContext.cacheDir, "thumbs")
        runCatching { dir.mkdirs() }
        diskDir = dir
        pruneDisk()
    }

    /** 同步取内存里的那一张；没有就返回 null。给 UI 首帧用 */
    fun peek(path: String, targetPx: Int): ImageBitmap? = cache.get(keyOf(path, targetPx))

    suspend fun load(path: String, targetPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = keyOf(path, targetPx)
        cache.get(key)?.let { return@withContext it }

        val src = File(path)
        if (!src.exists() || !src.canRead()) return@withContext null

        // 只有缩略图这一档走磁盘：详情页那张 1600px 存下来动辄两三百 KB，不值
        val useDisk = targetPx <= THUMB_PX && diskDir != null
        if (useDisk) {
            // 1) 同档位
            val exact = diskFile(path, src, targetPx)
            if (exact != null && exact.exists()) {
                val bmp = decodeFileBitmap(exact)
                if (bmp != null) {
                    val image = bmp.asImageBitmap()
                    cache.put(key, image)
                    return@withContext image
                }
                runCatching { exact.delete() }      // 写坏的半截文件
            }
            // 2) 有更大的一档就缩下来 —— 几毫秒，远快于重新解原图
            for (bigger in THUMB_BUCKETS) {
                if (bigger <= targetPx) continue
                val f = diskFile(path, src, bigger) ?: continue
                if (!f.exists()) continue
                val bmp = decodeFileBitmap(f) ?: continue
                val image = scaleDown(bmp, targetPx).asImageBitmap()
                cache.put(key, image)
                return@withContext image
            }
        }

        // 3) 从原图解（顺带写一份磁盘缓存）
        val bmp = decodeSlots.withPermit {
            if (MediaExt.isVideo(src.extension.lowercase())) {
                decodeVideo(src, targetPx)
            } else {
                decodeImage(src, targetPx)
            }
        } ?: return@withContext null

        val image = bmp.asImageBitmap()
        cache.put(key, image)
        if (useDisk) diskFile(path, src, targetPx)?.let { writeDisk(it, bmp) }
        image
    }

    private fun keyOf(path: String, targetPx: Int) = "$path@$targetPx"

    private fun scaleDown(src: Bitmap, px: Int): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= px) return src
        val s = px.toFloat() / longest
        return runCatching {
            Bitmap.createScaledBitmap(
                src,
                (src.width * s).toInt().coerceAtLeast(1),
                (src.height * s).toInt().coerceAtLeast(1),
                true
            )
        }.getOrDefault(src)
    }

    /** 磁盘文件名：把"哪张图、哪一档、哪个版本"一起摘要掉 */
    private fun diskFile(path: String, src: File, bucket: Int): File? {
        val dir = diskDir ?: return null
        val raw = "$path@$bucket|${src.lastModified()}|${src.length()}"
        val name = runCatching {
            MessageDigest.getInstance("SHA-1").digest(raw.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.getOrNull() ?: return null
        return File(dir, name)
    }

    private fun writeDisk(target: File, bmp: Bitmap) {
        runCatching {
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.outputStream().use { out ->
                // 有 alpha 的（截图、PNG）存 PNG，否则 WebP：体积小、解码快
                val fmt = if (bmp.hasAlpha()) Bitmap.CompressFormat.PNG
                else Bitmap.CompressFormat.WEBP_LOSSY
                bmp.compress(fmt, 88, out)
            }
            tmp.renameTo(target)
        }
    }

    private fun decodeFileBitmap(f: File): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }.getOrNull()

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

    /** 重新扫描后文件可能变了，清掉缓存里的旧图（磁盘那份也一起清） */
    fun clear() {
        cache.evictAll()
        runCatching { diskDir?.listFiles()?.forEach { it.delete() } }
    }

    /**
     * 只清掉某几张的缓存（删除照片后用）。
     *
     * 磁盘那份不用管：文件名带着 mtime/大小，照片没了也命中不到，由 [pruneDisk] 淘汰。
     */
    fun forget(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val targets = paths.toHashSet()
        for (key in cache.snapshot().keys) {
            if (key.substringBeforeLast('@') in targets) cache.remove(key)
        }
    }

    /**
     * 磁盘缓存按数量淘汰。
     *
     * 缩略图每个几 KB 到几十 KB，一万张也就一两百 MB，按数量控住足够了。
     */
    private fun pruneDisk(limit: Int = 8_000) {
        val dir = diskDir ?: return
        runCatching {
            val files = dir.listFiles() ?: return
            if (files.size <= limit) return
            files.sortedBy { it.lastModified() }
                .take(files.size - limit / 2)
                .forEach { it.delete() }
        }
    }
}

/**
 * 在 Compose 里取一张图；离开组合自动取消，切换照片自动重取。
 *
 * 两个细节都是为了"不闪"：
 * 1. **先同步查内存**再交给协程 —— 以前一律从 null 起步，缓存里明明有，
 *    返回列表时整屏也要先空一帧；
 * 2. 换档位（4 列 ⇄ 16 列）时**先留着旧的那张**，新的到了再替换，
 *    否则换列的一瞬间整屏缩略图会全白一下。
 */
@Composable
fun rememberImage(path: String, targetPx: Int): ImageBitmap? {
    // 只按 path，不按 targetPx：换档位时这份 state 要保住，旧图接着用
    var shown by remember(path) { mutableStateOf(ImageLoader.peek(path, targetPx)) }
    LaunchedEffect(path, targetPx) {
        if (shown == null) shown = ImageLoader.peek(path, targetPx)
        val next = ImageLoader.load(path, targetPx)
        if (next != null) shown = next
    }
    return shown
}
