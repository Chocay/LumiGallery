package com.alpher.lumigallery.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.exifinterface.media.ExifInterface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.alpher.lumigallery.file.MediaExt
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 缩略图 / 预览图加载。
 *
 * 照片用 ImageDecoder 而不是 BitmapFactory，因为它**自动应用 EXIF 的旋转标记**：
 * 手机竖拍的照片在文件里常是横的 + 一个 Orientation=6，BitmapFactory 解出来是躺着的，
 * 得自己读 EXIF 再转；ImageDecoder 直接给正立的图。
 *
 * ## 分级：档位是"短边"像素，落盘/入内存的都是**正方形**
 *
 * 格子是正方形（`aspectRatio(1f)` + `ContentScale.Crop`），所以：
 *
 * 1. 决定清晰度的是**短边** —— 按短边对齐，任何比例的图在格子里都不被放大；
 * 2. 显示时 `Crop` 只取**中间那块正方形**，两侧本来就要被裁掉。既然永远用不到，
 *    解码完就直接中心裁方再进缓存：内存省下那两条边（4:3 省 23%，16:9 省 44%），
 *    磁盘上的 WebP 也小一圈。画面**一点变化都没有** —— 裁的就是 `Crop` 会裁的那块。
 *
 * | 列数 | 格子(px) | 档位(短边) | 位图 | 单张内存 |
 * |---|---|---|---|---|
 * | 4 | ~298 | 320 | 320×320 | ~400KB |
 * | 5 | ~237 | 256 | 256×256 | ~256KB |
 * | 8 | ~148 | 160 | 160×160 | ~100KB |
 * | 16 | ~73 | 96 | 96×96 | ~36KB |
 *
 * 全景图（1:8 那种）按短边对齐会把长边撑成好几千，所以长边另设 2.5×档位 的上限，
 * 宁可让它糊一点也不能一张缩略图吃掉 10MB。
 *
 * 内存里每档是独立的 key（`路径@档位`）；磁盘上优先用**更大那一档**缩下来
 * （几毫秒），而不是重新解一张一千万像素的原图（几十毫秒）。
 *
 * 详情页的预览图（[PREVIEW_PX]）不走这套：那里按**长边**对齐、也不裁方，
 * 因为大图是整张铺满看，长边才是屏幕的约束。
 */
object ImageLoader {

    /**
     * **网格缩略图**的内存额度：堆的 1/6，下限 48MB、上限 128MB。
     *
     * 这一份只给缩略图档位（[THUMB_BUCKETS]）用，不和封面、详情页大图混在一起 ——
     * 以前是一个大池子，看几张 1600px 的大图（每张七八 MB）就把几十 MB 缩略图全挤出去了，
     * 退回网格时整屏重新解码，看着就是"返回后缩略图重新加载"。
     *
     * 本机 `dalvik.vm.heapsize = 512m` → 85MB：
     * 4 列（320 档，正方形 320×320 ≈ 400KB/张）能放 **210 张 ≈ 10 屏**；
     * 16 列（96 档）能放两千三百多张。
     */
    private val thumbCacheKb: Int = poolKb(divisor = 6, minMb = 64, maxMb = 96)

    /**
     * **相册封面**的内存额度：堆的 1/20，16–32MB。
     *
     * 封面格子比网格大得多（1200px 屏、两列 → 一格约 555px），必须按 640 档取图才不糊，
     * 正方形 640×640 一张 1.6MB。给它单独一小池：相册列表一屏只显示四五个封面，
     * 25MB 够放十几张，返回列表时不用重新解原图。
     */
    private val coverCacheKb: Int = poolKb(divisor = 20, minMb = 16, maxMb = 32)

    /** 详情页首屏快速预览内存池（1440 档）：秒开进详情页与快速翻页兜底 */
    private val fastPreviewCacheKb: Int = poolKb(divisor = 12, minMb = 16, maxMb = 40)

    /**
     * **详情页大图**的内存额度：堆的 1/6，48–96MB。
     *
     * 2560 长边一张约 19MB，这一池大约能放三四张 —— "当前 + 相邻页"。
     */
    private val previewCacheKb: Int = poolKb(divisor = 6, minMb = 48, maxMb = 96)

    /** 详情页高清全图缓存（4096 档）：稳定容纳 1~2 张 4096px 原尺寸高清图，避免刚解码就被逐出 */
    private val detailCacheKb: Int = poolKb(divisor = 8, minMb = 48, maxMb = 96)

    private fun poolKb(divisor: Int, minMb: Int, maxMb: Int): Int {
        val heapMb = Runtime.getRuntime().maxMemory() / 1024 / 1024
        return (heapMb / divisor * 1024).toInt()
            .coerceIn(minMb * 1024, maxMb * 1024)
    }

    private fun newCache(kb: Int) = object : LruCache<String, ImageBitmap>(kb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            runCatching { value.asAndroidBitmap().allocationByteCount / 1024 }
                .getOrElse { (value.width.toLong() * value.height * 4 / 1024).toInt() }
                .coerceAtLeast(1)
    }

    /** 记录每张照片最近一次写入内存的缩略图档位，便于动态分辨率切换时 O(1) 兜底占位 */
    private val latestThumbPxByPath = ConcurrentHashMap<String, Int>()

    /** 缩略图池（[THUMB_BUCKETS] 各档共用，LRU 互相挤） */
    private val cache = newCache(thumbCacheKb)

    /** 相册封面池 */
    private val coverCache = newCache(coverCacheKb)

    /** 详情页首屏快速预览池 */
    private val fastPreviewCache = newCache(fastPreviewCacheKb)

    /** 详情页大图池 */
    private val previewCache = newCache(previewCacheKb)

    /** 详情页超高清全图池 */
    private val detailCache = newCache(detailCacheKb)

    /** 按目标尺寸选池子：小的给网格，中的给封面，大的给详情页快速预览 / 高清预览 / 超高清 */
    private fun poolFor(targetPx: Int): LruCache<String, ImageBitmap> = when {
        targetPx <= THUMB_PX -> cache
        targetPx <= COVER_PX -> coverCache
        targetPx <= FAST_PREVIEW_PX -> fastPreviewCache
        targetPx <= PREVIEW_PX -> previewCache
        else -> detailCache
    }

    /**
     * 允许的缩略图档位（**短边**像素），从大到小。
     *
     * 数字直接对着格子边长：4 列 → 298px → 320 档；5 列 → 237 → 256；
     * 8 列 → 148 → 160；16 列 → 73 → 96。每档都比格子大 7%~30%，
     * 留出 `Crop` 取整和亚像素插值的余量，不会放大发虚。
     */
    val THUMB_BUCKETS = intArrayOf(320, 256, 160, 96, 64)

    /** 最大档（**短边** 320）：网格缩略图、地图标记直接用它 */
    const val THUMB_PX = 320

    /**
     * 相册封面的目标短边。
     *
     * 相册列表是两列，1200px 屏上一格约 **555px**，以前拿 320 档当封面等于放大 1.7 倍，
     * 一眼就是糊的。640 对 555px 的格子是 1.15 倍**下采样**，物理像素级别清晰。
     */
    const val COVER_PX = 640

    /** 详情页首屏秒开预览的目标像素（长边）：兼顾全画幅清晰度与 20~40ms 极速解码 */
    const val FAST_PREVIEW_PX = 1440

    /** 详情页高分屏预览的目标像素（长边）：匹配高分屏 1x 原生清晰度 */
    const val PREVIEW_PX = 2560

    /** 详情页当前页高清大图的目标像素（长边，覆盖 12MP 级别原图 1:1 像素） */
    const val DETAIL_PX = 4096

    /** 区域放大局部解码的目标单边像素（适配 1.5K/2K 屏 + 预留 overscan，优先保持 1:1 原生像素） */
    const val REGION_TILE_MAX_PX = 3072

    /** 区域放大局部解码的单边安全硬上限（对齐主流 GPU 纹理上限，避免 OOM） */
    const val REGION_TILE_HARD_CAP_PX = 4096

    /**
     * 磁盘上可能出现的所有档位（从大到小）。
     *
     * 封面那份（640）也能喂给网格：某张照片当过相册封面，它的 640 文件就能缩成任意小档，
     * 省掉一次解原图。
     */
    private val DISK_BUCKETS = intArrayOf(COVER_PX, *THUMB_BUCKETS)

    /**
     * 按格子边长挑一档：不小于 `cellPx` 的最小档；超出最大档就取最大档。
     *
     * 因为档位是短边、格子是正方形，`档位 ≥ 格子边长` 就意味着**不会被放大**，
     * 所以不需要再乘 1.1 之类的余量系数。
     */
    fun bucketFor(cellPx: Int): Int =
        THUMB_BUCKETS.lastOrNull { it >= cellPx } ?: THUMB_PX

    /**
     * 同时解码的上限。
     *
     * `Dispatchers.IO` 默认 64 个线程，一次快速滑动能同时塞进去几十个解码任务，
     * 每个都在解原图 —— CPU 和内存带宽互相抢，反而更卡。
     */
    private val decodeSlots = Semaphore(3)

    /** 预取的并发额度，和可见格子的解码分开，免得抢主屏的算力 */
    private val prefetchSlots = Semaphore(2)

    /**
     * 磁盘缓存目录名。
     *
     * 带版本号：档位语义一变（长边 → 短边 → 短边+裁方），旧文件的关键字就对不上了。
     * 换目录名 + 启动时删旧目录，比在文件名里加盐更干净 —— 旧文件不会白占名额。
     */
    private const val DISK_DIR = "thumbs3"

    /** 旧版目录（启动时清掉） */
    private val LEGACY_DIRS = listOf("thumbs", "thumbs2")

    @Volatile
    private var diskDir: File? = null

    /** 准备磁盘缓存目录。启动时调一次即可，重复调用无副作用。 */
    fun init(ctx: Context) {
        if (diskDir != null) return
        val base = ctx.applicationContext.cacheDir
        // 档位语义改过两次（长边 → 短边 → 短边+裁方），旧目录里的文件已经对不上，
        // 直接整目录删掉：留着既白占空间，还会把 8000 个文件的名额吃掉、把新文件挤出去。
        for (old in LEGACY_DIRS) runCatching { File(base, old).deleteRecursively() }
        val dir = File(base, DISK_DIR)
        runCatching { dir.mkdirs() }
        diskDir = dir
        pruneDisk()
    }

    /**
     * 预取：把一串路径按目标档位先解好，让用户滑到那里时图已经在缓存里。
     *
     * 这是"缩略图跟得上手指"的关键 —— 只靠按需加载的话，格子进入组合才开始解码，
     * 一屏三十个格子就是三十次解码排队，永远慢一拍，看到的就是灰白占位。
     *
     * 并发固定 2：再多会和可见格子的解码抢 CPU/IO，反而让"当前这一屏"变慢。
     * 已经在内存里的直接跳过（`pool.get` 命中率很高，正常滚动时几乎全是命中）。
     */
    suspend fun prefetch(paths: List<String>, targetPx: Int) {
        if (paths.isEmpty()) return
        val pool = poolFor(targetPx)
        val pending = paths.filter { pool.get(keyOf(it, targetPx)) == null }
        if (pending.isEmpty()) return
        coroutineScope {
            repeat(2) { worker ->
                launch(Dispatchers.IO) {
                    var i = worker
                    while (i < pending.size) {
                        ensureActive()   // 可见范围一变，collectLatest 会取消这里
                        prefetchSlots.withPermit {
                            runCatching { load(pending[i], targetPx) }
                        }
                        i += 2
                    }
                }
            }
        }
    }

    /** 同步取内存里可用的最高清详情页未裁剪图（4096 → 2560 → 1440），保证首帧命中零等待且比例不跳变 */
    fun peekAnyViewerBitmap(path: String): ImageBitmap? =
        detailCache.get(keyOf(path, DETAIL_PX))
            ?: previewCache.get(keyOf(path, PREVIEW_PX))
            ?: fastPreviewCache.get(keyOf(path, FAST_PREVIEW_PX))

    /** 从列表点击进详情页时立刻抢先解码首屏预览与高清预览，抵消页面切换动画耗时 */
    suspend fun prefetchViewerEntry(path: String) {
        if (peekAnyViewerBitmap(path) == null) {
            runCatching { load(path, FAST_PREVIEW_PX) }
        }
        if (previewCache.get(keyOf(path, PREVIEW_PX)) == null) {
            runCatching { load(path, PREVIEW_PX) }
        }
    }

    /** 同步取内存里的那一张；同档未命中时按最近缓存档位及相邻档位兜底，避免换列瞬间闪灰块 */
    fun peek(path: String, targetPx: Int): ImageBitmap? {
        val pool = poolFor(targetPx)
        pool.get(keyOf(path, targetPx))?.let { return it }
        if (targetPx > THUMB_PX) return null
        latestThumbPxByPath[path]?.let { prevPx ->
            if (prevPx != targetPx) pool.get(keyOf(path, prevPx))?.let { return it }
        }
        // 优先取更大的清晰档（>= targetPx 且最接近），没有再取小于 targetPx 的最大已缓存档
        for (i in THUMB_BUCKETS.indices.reversed()) {
            val b = THUMB_BUCKETS[i]
            if (b >= targetPx) pool.get(keyOf(path, b))?.let { return it }
        }
        for (b in THUMB_BUCKETS) {
            if (b < targetPx) pool.get(keyOf(path, b))?.let { return it }
        }
        return null
    }

    suspend fun load(path: String, targetPx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val key = keyOf(path, targetPx)
        val pool = poolFor(targetPx)
        pool.get(key)?.let { return@withContext it }

        val src = File(path)
        if (!src.exists() || !src.canRead()) return@withContext null

        // 缩略图和封面按短边对齐（格子是方的，短边才是清晰度的瓶颈）；详情页大图按长边
        val useDisk = targetPx <= COVER_PX && diskDir != null
        val byShort = useDisk
        val isGridThumb = targetPx <= THUMB_PX
        if (useDisk) {
            // 1) 同档位
            val exact = diskFile(path, src, targetPx)
            if (exact != null && exact.exists()) {
                val raw = decodeFileBitmap(exact)
                if (raw != null) {
                    val bmp = if (isGridThumb) toRgb565IfOpaque(raw) else raw
                    val image = bmp.asImageBitmap()
                    pool.put(key, image)
                    if (isGridThumb) latestThumbPxByPath[path] = targetPx
                    return@withContext image
                }
                runCatching { exact.delete() }      // 写坏的半截文件
            }
            // 2) 有更大的一档就缩下来 —— 几毫秒，远快于重新解原图
            for (bigger in DISK_BUCKETS) {
                if (bigger <= targetPx) continue
                val f = diskFile(path, src, bigger) ?: continue
                if (!f.exists()) continue
                val raw = decodeFileBitmap(f) ?: continue
                val scaled = scaleDown(raw, targetPx, byShort = true)
                val bmp = if (isGridThumb) toRgb565IfOpaque(scaled) else scaled
                val image = bmp.asImageBitmap()
                pool.put(key, image)
                if (isGridThumb) latestThumbPxByPath[path] = targetPx
                return@withContext image
            }
        }

        // 3) 从原图解（顺带写一份磁盘缓存）
        val rawBmp = decodeSlots.withPermit {
            if (MediaExt.isVideo(src.extension.lowercase())) {
                decodeVideo(src, targetPx, byShort)
            } else {
                decodeImage(src, targetPx, byShort)
            }
        } ?: return@withContext null

        val bmp = if (isGridThumb) toRgb565IfOpaque(rawBmp) else rawBmp
        val image = bmp.asImageBitmap()
        pool.put(key, image)
        if (isGridThumb) latestThumbPxByPath[path] = targetPx
        if (useDisk) diskFile(path, src, targetPx)?.let { writeDisk(it, bmp) }
        image
    }

    /**
     * 为视觉指纹 / 去重分析取一张轻量软件位图（不占 UI 内存池）：
     * 优先读取磁盘缓存里已存在的最小档位；未缓存时按 96px 解码并写回磁盘缓存。
     */
    suspend fun loadAnalysisBitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val src = File(path)
        if (!src.exists() || !src.canRead()) return@withContext null

        if (diskDir != null) {
            for (i in DISK_BUCKETS.indices.reversed()) {
                val bucket = DISK_BUCKETS[i]
                val f = diskFile(path, src, bucket) ?: continue
                if (!f.exists()) continue
                val cached = decodeFileBitmap(f)
                if (cached != null) return@withContext cached
            }
        }

        val targetPx = 96
        val rawBmp = decodeSlots.withPermit {
            if (MediaExt.isVideo(src.extension.lowercase())) {
                decodeVideo(src, targetPx, byShort = true)
            } else {
                decodeImage(src, targetPx, byShort = true)
            }
        } ?: return@withContext null

        val bmp = toRgb565IfOpaque(rawBmp)
        diskFile(path, src, targetPx)?.let { writeDisk(it, bmp) }
        bmp
    }

    private fun toRgb565IfOpaque(src: Bitmap): Bitmap {
        if (src.hasAlpha() || src.config == Bitmap.Config.RGB_565) return src
        val converted = runCatching { src.copy(Bitmap.Config.RGB_565, false) }.getOrNull() ?: return src
        if (converted !== src) src.recycle()
        return converted
    }

    private fun keyOf(path: String, targetPx: Int) = "$path@$targetPx"

    /**
     * 把已经解出来的位图缩到 [px]。
     *
     * `byShort` = true 时按**短边**对齐（缩略图），否则按长边（预览图）。
     */
    private fun scaleDown(src: Bitmap, px: Int, byShort: Boolean): Bitmap {
        val base = if (byShort) minOf(src.width, src.height) else maxOf(src.width, src.height)
        if (base <= px) return src
        val s = px.toFloat() / base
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
        // 视频曾存在双重旋转 bug，改用 v4v| 使旧视频磁盘缩略图失效并保留照片 v3| 缓存
        val salt = if (MediaExt.isVideo(src.extension)) "v4v" else "v3"
        val raw = "$salt|$path@$bucket|${src.lastModified()}|${src.length()}"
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

    /**
     * 解一张图到目标尺寸。
     *
     * `byShort` = true（缩略图）：让**短边**等于 [targetPx] —— 这种图最终要塞进一个
     * 正方形格子里 `Crop`，短边决定清晰度；同时给长边设 2.5× 上限，
     * 免得一张 1:8 的全景图按短边对齐后长边被撑到三千多像素。
     *
     * `byShort` = false（详情页预览）：按**长边**对齐，因为大图是整张铺满看的。
     */
    private fun decodeImage(f: File, targetPx: Int, byShort: Boolean): Bitmap? {
        if (MediaExt.isRaw(f.extension)) {
            val outerOri = runCatching {
                ExifInterface(f.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_UNDEFINED
                )
            }.getOrDefault(ExifInterface.ORIENTATION_UNDEFINED)
            val preview = RawMediaReader.extractPreviewJpeg(f, outerOri)
            if (preview != null) {
                val bmp = decodeFromImageDecoderSource(
                    ImageDecoder.createSource(ByteBuffer.wrap(preview.jpegBytes)),
                    targetPx,
                    byShort
                )
                if (bmp != null) {
                    val embeddedOri = runCatching {
                        ExifInterface(ByteArrayInputStream(preview.jpegBytes)).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_UNDEFINED
                        )
                    }.getOrDefault(ExifInterface.ORIENTATION_UNDEFINED)
                    val upright = if (embeddedOri <= 1 && preview.outerOrientation in 2..8) {
                        applyExifOrientation(bmp, preview.outerOrientation)
                    } else {
                        bmp
                    }
                    return if (byShort) squareCenter(upright) else upright
                }
            }
        }
        val bmp = decodeFromImageDecoderSource(ImageDecoder.createSource(f), targetPx, byShort)
            ?: return null
        // 缩略图裁成正方形：和 `ContentScale.Crop` 会显示的那块完全一致，只是内存更小
        return if (byShort) squareCenter(bmp) else bmp
    }

    internal fun computeDecodeScale(w: Int, h: Int, targetPx: Int, byShort: Boolean): Float {
        if (w <= 0 || h <= 0) return 1f
        val longest = maxOf(w, h)
        val shortest = minOf(w, h)
        var scale = when {
            byShort -> targetPx.toFloat() / shortest
            else -> targetPx.toFloat() / longest
        }
        // 短边对齐时长边会跟着变长，给它一个上限（全景图专用）
        if (byShort && longest * scale > targetPx * 2.5f) {
            scale = targetPx * 2.5f / longest
        }
        return scale.coerceAtMost(1f)
    }

    private fun decodeFromImageDecoderSource(
        source: ImageDecoder.Source,
        targetPx: Int,
        byShort: Boolean
    ): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // SOFTWARE 解码：硬件位图不能用于自定义绘制，部分 ROM 上还会直接抛异常
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val w = info.size.width
            val h = info.size.height
            if (w <= 0 || h <= 0) return@decodeBitmap

            val scale = computeDecodeScale(w, h, targetPx, byShort)
            if (scale >= 1f) return@decodeBitmap      // 原图本来就小，不放大
            decoder.setTargetSize(
                (w * scale).toInt().coerceAtLeast(1),
                (h * scale).toInt().coerceAtLeast(1)
            )
        }
    }.getOrNull()

    private fun applyExifOrientation(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                m.postRotate(90f); m.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                m.postRotate(270f); m.postScale(-1f, 1f)
            }
            else -> return src
        }
        return runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }.getOrDefault(src)
    }

    /**
     * 中心裁成正方形。
     *
     * 格子是方的、显示时用 `Crop`，两侧本来就要被裁掉 —— 裁在解码这一步而不是绘制这一步，
     * 省下的是**缓存**里的内存（4:3 省 23%，16:9 省 44%），画面完全相同。
     */
    private fun squareCenter(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w == h) return src
        val s = minOf(w, h)
        return runCatching {
            Bitmap.createBitmap(src, (w - s) / 2, (h - s) / 2, s, s)
        }.getOrDefault(src)
    }

    /**
     * 从视频里抽一帧当封面。
     *
     * 取 **10% 时长处**的关键帧，而不是第 0 帧 —— 手机视频开头常常是黑场或转场，
     * 拿 0 帧做封面会是一整块黑的。抽不到再退回任意一帧。
     */
    private fun decodeVideo(f: File, targetPx: Int, byShort: Boolean): Bitmap? = runCatching {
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

            val swap = rotation == 90 || rotation == 270
            val dispW = if (swap) h else w
            val dispH = if (swap) w else h
            val atUs = if (dur > 0) dur * 100L else 1_000_000L
            // minSdk=30 起 MediaMetadataRetriever.getFrameAtTime/getScaledFrameAtTime 会自动按视频旋转角转正输出；
            // 按显示宽高算缩放目标，且仅当某些奇特 ROM 未旋转时才兜底手转，避免双重旋转
            val base = if (byShort) minOf(dispW, dispH) else maxOf(dispW, dispH)
            val frame = if (dispW > 0 && dispH > 0 && base > targetPx) {
                val scale = targetPx.toFloat() / base
                mmr.getScaledFrameAtTime(
                    atUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    (dispW * scale).toInt().coerceAtLeast(1),
                    (dispH * scale).toInt().coerceAtLeast(1)
                )
            } else {
                mmr.getFrameAtTime(atUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: mmr.frameAtTime
            }
            val alreadyRotated = if (swap && frame != null && w > 0 && h > 0 && w != h) {
                (frame.width > frame.height) != (w > h)
            } else {
                true
            }
            val upright = if (frame != null && !alreadyRotated) rotate(frame, rotation) else frame
            // 和图片同一套：缩略图裁成正方形（旋转 90° 后中心那块不变，顺序无所谓）
            if (upright != null && byShort) squareCenter(upright) else upright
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
        coverCache.evictAll()
        fastPreviewCache.evictAll()
        previewCache.evictAll()
        detailCache.evictAll()
        latestThumbPxByPath.clear()
        runCatching { diskDir?.listFiles()?.forEach { it.delete() } }
    }

    /**
     * 只清掉某几张的缓存（删除照片后用）。
     *
     * 磁盘那份不用管：文件名带着 mtime/大小，照片没了也命中不到，由 [pruneDisk] 淘汰。
     */
    private val pathVersions = mutableStateMapOf<String, Int>()

    /** 单路径版本号：写完 EXIF 旋转或清空磁盘缓存后递增，驱动界面缩略图与详情页立即重载 */
    fun versionOf(path: String): Int = pathVersions[path] ?: 0

    /** 彻底失效单张图（清内存 LRU + 删各档磁盘缩略图文件 + 触发界面重新解码） */
    fun invalidate(path: String) {
        forget(listOf(path))
        val src = File(path)
        for (bucket in DISK_BUCKETS) {
            diskFile(path, src, bucket)?.let { f ->
                runCatching { if (f.exists()) f.delete() }
            }
        }
        pathVersions[path] = (pathVersions[path] ?: 0) + 1
    }

    /** 后台线程清理指定路径集合的磁盘缩略图缓存（改名/搬移覆盖旧路径后调用） */
    fun clearDiskForPaths(paths: Collection<String>) {
        if (paths.isEmpty() || diskDir == null) return
        for (path in paths) {
            val src = File(path)
            for (bucket in DISK_BUCKETS) {
                diskFile(path, src, bucket)?.let { f ->
                    runCatching { if (f.exists()) f.delete() }
                }
            }
        }
    }

    /**
     * 清掉内存中指定路径的缓存并递增版本号：
     * 即使 LazyGrid 在原路径 key（如 A↔B 互换、前移顶替）上复用了槽位，
     * `rememberImage` 也能立刻丢弃旧位图并从新文件重新解码。
     */
    fun invalidateMemoryAndVersions(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val uniq = paths.toHashSet()
        forget(uniq)
        Snapshot.withMutableSnapshot {
            for (p in uniq) {
                pathVersions[p] = (pathVersions[p] ?: 0) + 1
            }
        }
    }

    fun forget(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val targets = paths.toHashSet()
        for (p in targets) latestThumbPxByPath.remove(p)
        for (pool in arrayOf(cache, coverCache, fastPreviewCache, previewCache, detailCache)) {
            for (key in pool.snapshot().keys) {
                if (key.substringBeforeLast('@') in targets) pool.remove(key)
            }
        }
    }

    data class ImageMeta(
        val rawWidth: Int,
        val rawHeight: Int,
        val orientation: Int,
        val uprightWidth: Int,
        val uprightHeight: Int
    )

    data class RegionTile(
        val l: Int,
        val t: Int,
        val r: Int,
        val b: Int,
        val bitmap: ImageBitmap,
        val sampleSize: Int = 1
    )

    /**
     * 计算局部区域解码的 2 次幂采样率 `inSampleSize`：
     * 只要翻倍降采样后仍不低于目标屏幕像素就升档省内存；绝不因略超目标就硬翻倍导致清晰度腰斩，
     * 仅在超过 GPU 安全硬上限 [hardCapPx] 时才强制继续升档。
     */
    internal fun computeRegionSampleSize(
        regionLongestPx: Int,
        desiredTilePx: Int,
        hardCapPx: Int = REGION_TILE_HARD_CAP_PX
    ): Int {
        if (regionLongestPx <= 0 || desiredTilePx <= 0) return 1
        val cap = hardCapPx.coerceAtLeast(512)
        val target = desiredTilePx.coerceIn(512, cap)
        var sample = 1
        while (regionLongestPx / (sample * 2) >= target) {
            sample *= 2
        }
        while (regionLongestPx / sample > cap) {
            sample *= 2
        }
        return sample
    }

    internal fun uprightSizeForOrientation(rawW: Int, rawH: Int, orientation: Int): Pair<Int, Int> =
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE -> rawH to rawW
            else -> rawW to rawH
        }

    /** 将 EXIF 转正后坐标系中的矩形 `[l, t, r, b)` 逆变换回原始未旋转传感器坐标 `[rl, rt, rr, rb)` */
    internal fun uprightRectToRawRect(
        l: Int,
        t: Int,
        r: Int,
        b: Int,
        rawW: Int,
        rawH: Int,
        orientation: Int
    ): IntArray {
        val (upW, upH) = uprightSizeForOrientation(rawW, rawH, orientation)
        val cl = l.coerceIn(0, upW)
        val ct = t.coerceIn(0, upH)
        val cr = r.coerceIn(cl, upW)
        val cb = b.coerceIn(ct, upH)
        return when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> intArrayOf(rawW - cr, ct, rawW - cl, cb)
            ExifInterface.ORIENTATION_ROTATE_180 -> intArrayOf(rawW - cr, rawH - cb, rawW - cl, rawH - ct)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> intArrayOf(cl, rawH - cb, cr, rawH - ct)
            ExifInterface.ORIENTATION_ROTATE_90 -> intArrayOf(ct, rawH - cr, cb, rawH - cl)
            ExifInterface.ORIENTATION_ROTATE_270 -> intArrayOf(rawW - cb, cl, rawW - ct, cr)
            ExifInterface.ORIENTATION_TRANSPOSE -> intArrayOf(ct, cl, cb, cr)
            ExifInterface.ORIENTATION_TRANSVERSE -> intArrayOf(rawW - cb, rawH - cr, rawW - ct, rawH - cl)
            else -> intArrayOf(cl, ct, cr, cb)
        }
    }

    suspend fun probeUprightMeta(path: String): ImageMeta? = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists() || !f.canRead()) return@withContext null
        if (MediaExt.isVideo(f.extension.lowercase()) || MediaExt.isRaw(f.extension.lowercase())) {
            return@withContext null
        }
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return@runCatching null
            val ori = runCatching {
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_UNDEFINED
                )
            }.getOrDefault(ExifInterface.ORIENTATION_UNDEFINED)
            val (upW, upH) = uprightSizeForOrientation(rawW, rawH, ori)
            ImageMeta(rawW, rawH, ori, upW, upH)
        }.getOrNull()
    }

    suspend fun loadRegionTile(
        path: String,
        meta: ImageMeta,
        l: Int,
        t: Int,
        r: Int,
        b: Int,
        maxTilePx: Int = REGION_TILE_MAX_PX
    ): RegionTile? = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists() || !f.canRead()) return@withContext null
        val cl = l.coerceIn(0, meta.uprightWidth)
        val ct = t.coerceIn(0, meta.uprightHeight)
        val cr = r.coerceIn(cl, meta.uprightWidth)
        val cb = b.coerceIn(ct, meta.uprightHeight)
        if (cr - cl < 16 || cb - ct < 16) return@withContext null
        val rawCoords = uprightRectToRawRect(cl, ct, cr, cb, meta.rawWidth, meta.rawHeight, meta.orientation)
        val rl = rawCoords[0].coerceIn(0, meta.rawWidth)
        val rt = rawCoords[1].coerceIn(0, meta.rawHeight)
        val rr = rawCoords[2].coerceIn(rl, meta.rawWidth)
        val rb = rawCoords[3].coerceIn(rt, meta.rawHeight)
        if (rr - rl < 16 || rb - rt < 16) return@withContext null

        decodeSlots.withPermit {
            runCatching {
                val longest = maxOf(rr - rl, rb - rt)
                val sample = computeRegionSampleSize(longest, maxTilePx)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoder = f.inputStream().use { ins ->
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(ins, false)
                } ?: return@runCatching null
                val rawTile = try {
                    decoder.decodeRegion(Rect(rl, rt, rr, rb), opts)
                } finally {
                    decoder.recycle()
                } ?: return@runCatching null
                val uprightTile = applyExifOrientation(rawTile, meta.orientation)
                if (uprightTile !== rawTile) rawTile.recycle()
                RegionTile(cl, ct, cr, cb, uprightTile.asImageBitmap(), sampleSize = sample)
            }.getOrNull()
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
fun rememberImage(
    path: String,
    targetPx: Int,
    allowLoad: Boolean = true,
): ImageBitmap? {
    val ver = ImageLoader.versionOf(path)
    // 只按 path + ver，不按 targetPx：换档位时这份 state 要保住，旧图接着用；旋转落盘后 ver 递增即刻重读
    var shown by remember(path, ver) { mutableStateOf(ImageLoader.peek(path, targetPx)) }
    LaunchedEffect(path, targetPx, ver, allowLoad) {
        if (shown == null) shown = ImageLoader.peek(path, targetPx)
        if (!allowLoad) return@LaunchedEffect
        val next = ImageLoader.load(path, targetPx)
        if (next != null) shown = next
    }
    return shown
}
