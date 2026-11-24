package com.alpher.phototime

import android.content.Context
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
 * ## 三级缓存
 *
 * 1. **内存**（[cache]，按像素占用量算）：命中就零延迟、一帧都不用等；
 * 2. **磁盘**（`cacheDir/thumbs`，只给缩略图那一档）：存的是**已经缩到 360px 的小图**，
 *    命中时解码一个几 KB 的文件，几毫秒就好；没它就得重新解一张 1200 万像素的原图，
 *    三十毫秒起步 —— 一万张照片来回滚的时候，这就是"卡"和"顺"的区别；
 * 3. 原图（`ImageDecoder` 直接按目标尺寸解，不会真的把 12MP 读进内存）。
 *
 * 磁盘文件名 = SHA-1(路径 + 目标尺寸 + mtime + 文件大小)：照片被改过/替换过，
 * mtime 或大小一变，旧缩略图自然不会再被命中，不用专门做失效逻辑。
 */
object ImageLoader {

    /**
     * 内存缓存容量：堆的 1/8，下限 32MB、上限 96MB。
     *
     * 定这个数的依据：320px 缩略图一张约 `320×240×4 ≈ 300KB`，
     * 所以 96MB ≈ 320 张 ≈ 十几屏（4 列一屏可见 20 张左右）。
     * 再多意义不大 —— 一万张本来就不可能全放下，靠磁盘那级兜底；
     * 再少就会在"往回滚"时频繁重新解码。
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
     * 网格缩略图的目标像素（长边）。
     *
     * 4 列时格子约 300px，取 320 足够 `Crop` 用；比 360 每张少占约 20% 内存，
     * 相当于同样的缓存能多放四分之一的图。
     */
    const val THUMB_PX = 320

    /** 详情页预览的目标像素（长边） */
    const val PREVIEW_PX = 1600

    /**
     * 同时解码的上限。
     *
     * `Dispatchers.IO` 默认 64 个线程，一次快速滑动能同时塞进去几十个解码任务，
     * 每个都在解原图 —— CPU 和内存带宽互相抢，反而更卡。
     * 限量之后队列会自然排队，已经滑出屏幕的那些还会被取消，实际工作量小得多。
     */
    private val decodeSlots = Semaphore(4)

    @Volatile
    private var diskDir: File? = null

    /**
     * 准备磁盘缓存目录。启动时调一次即可，重复调用无副作用。
     */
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

        val f = File(path)
        if (!f.exists() || !f.canRead()) return@withContext null

        // 只有缩略图这一档走磁盘缓存：详情页那张 1600px 存下来动辄两三百 KB，
        // 写盘的时间和收益不成比例
        val useDisk = targetPx <= THUMB_PX && diskDir != null
        val disk = if (useDisk) diskFile(key, f, targetPx) else null
        if (disk != null && disk.exists()) {
            decodeFile(disk)?.let {
                cache.put(key, it)
                return@withContext it
            }
            // 坏文件（写到一半被杀进程）：删掉，走下面重新解
            runCatching { disk.delete() }
        }

        val bmp = decodeSlots.withPermit {
            if (MediaExt.isVideo(f.extension.lowercase())) {
                decodeVideo(f, targetPx)
            } else {
                decodeImage(f, targetPx)
            }
        } ?: return@withContext null

        val image = bmp.asImageBitmap()
        cache.put(key, image)
        if (disk != null) writeDisk(disk, bmp)
        image
    }

    private fun keyOf(path: String, targetPx: Int) = "$path@$targetPx"

    /** 磁盘文件名：把"哪张图、多大、哪个版本"一起摘要掉 */
    private fun diskFile(key: String, src: File, targetPx: Int): File? {
        val dir = diskDir ?: return null
        val raw = "$key|${src.lastModified()}|${src.length()}|$targetPx"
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

    private fun decodeFile(f: File): ImageBitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }.asImageBitmap()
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
     * LruCache 没有按前缀删除的接口，只能遍历快照按 key 前缀匹配。
     * 直接 [clear] 会让整屏缩略图重新解码，视觉上闪一下，还白烧 CPU。
     * 磁盘那份不用管：文件名带着 mtime/大小，照片没了也命中不到，
     * 由 [pruneDisk] 按数量淘汰。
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
     * 只做"超过上限就删最旧的一半"，不做精确的字节统计 —— 缩略图每个几 KB，
     * 一万张也就几十 MB，按数量控住足够了。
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
 * **先同步查内存**：以前一律从 null 起步，于是每次重组（返回列表、滚动回来）
 * 都要先空一帧再补上 —— 缓存里明明有，看着却像"整屏重新加载"。
 */
@Composable
fun rememberImage(path: String, targetPx: Int): ImageBitmap? {
    val hit = androidx.compose.runtime.remember(path, targetPx) {
        ImageLoader.peek(path, targetPx)
    }
    val state = produceState<ImageBitmap?>(initialValue = hit, path, targetPx) {
        if (value == null) value = ImageLoader.load(path, targetPx)
    }
    return state.value
}
