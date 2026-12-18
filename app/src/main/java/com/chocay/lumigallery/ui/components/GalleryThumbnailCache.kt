package com.chocay.lumigallery.ui.components

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.os.SystemClock
import android.util.Size
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.Options
import coil.size.Dimension
import coil.size.Scale
import com.chocay.lumigallery.file.MediaExt
import com.chocay.lumigallery.media.RawMediaReader
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import okio.Buffer
import okio.buffer
import okio.source

/**
 * 动态两档缩略图配置（严格向 16px 对齐，适配任意分辨率，严禁按控件实时尺寸解码）：
 * - 清晰档（5 列与 8 列共用）：`alignTo16(screenWidthPx / 5)`，在 1200px 宽屏上落为 `240px`；
 * - 微缩档（16 列专属）：`alignTo16(screenWidthPx / 16)`，在 1200px 宽屏上落为 `80px`。
 */
@Immutable
data class GalleryThumbConfig(
    val screenWidthPx: Int,
    val tierClearPx: Int,
    val tierMicroPx: Int,
) {
    /** 5 列与 8 列共享 [tierClearPx]，16 列使用 [tierMicroPx]。 */
    fun decodePxFor(columns: Int): Int =
        if (columns >= 16) tierMicroPx else tierClearPx

    companion object {
        const val FALLBACK_SCREEN_WIDTH_PX = 1200
        const val FALLBACK_CLEAR_PX = 240
        const val MIN_MICRO_PX = 64
        const val MIN_CLEAR_PX = 160

        /** 向 16 像素对齐（四舍五入），适配 1080px / 1200px / 1440px 等任意屏幕宽度。 */
        fun alignTo16(px: Int): Int {
            val safe = px.coerceAtLeast(16)
            return (((safe + 8) / 16) * 16).coerceAtLeast(16)
        }

        fun forScreenWidth(screenWidthPx: Int): GalleryThumbConfig {
            val safeW = if (screenWidthPx > 0) screenWidthPx else FALLBACK_SCREEN_WIDTH_PX
            val clear = alignTo16(safeW / 5).coerceAtLeast(MIN_CLEAR_PX)
            val micro = alignTo16(safeW / 16).coerceAtLeast(MIN_MICRO_PX)
            return GalleryThumbConfig(
                screenWidthPx = safeW,
                tierClearPx = clear,
                tierMicroPx = micro
            )
        }

        /** 绑定档位与文件修改时间，确保照片旋转或编辑后自动刷新不脏读。 */
        fun cacheKey(tierPx: Int, photoId: String, dateModified: Long): String =
            "thumb_${tierPx}_${photoId}_${dateModified}"
    }
}

/**
 * Android 10+ 系统级快速缩略图 Fetcher：
 * - 针对 `content://` URI 在 API 29+ 上优先调用 `contentResolver.loadThumbnail(uri, Size, signal)`；
 * - 正确响应协程取消（触发 `CancellationSignal.cancel()`），避免快滑废请求堆积 Binder/IO；
 * - 若强制开启 `RGB_565` 且结果无透明通道，原地转为 `Bitmap.Config.RGB_565` 使单张内存减半；
 * - 失败或低版本自动降级为标准流采样解码（`SourceResult`）。
 */
class MediaStoreThumbnailFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val reqWidth = (options.size.width as? Dimension.Pixels)?.px
            ?: GalleryThumbConfig.FALLBACK_CLEAR_PX
        val reqHeight = (options.size.height as? Dimension.Pixels)?.px ?: reqWidth

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val signal = CancellationSignal()
            val cancelHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
                if (cause != null) signal.cancel()
            }
            try {
                currentCoroutineContext().ensureActive()
                val rawBmp = try {
                    context.contentResolver.loadThumbnail(
                        uri,
                        Size(reqWidth, reqHeight),
                        signal
                    )
                } catch (_: OperationCanceledException) {
                    throw CancellationException("MediaStore loadThumbnail cancelled for $uri")
                } catch (_: Throwable) {
                    null
                }
                currentCoroutineContext().ensureActive()
                if (rawBmp != null) {
                    val optimized = toPreferredConfig(rawBmp, options.allowRgb565)
                    return DrawableResult(
                        drawable = optimized.toDrawable(context.resources),
                        isSampled = true,
                        dataSource = DataSource.DISK
                    )
                }
            } finally {
                cancelHandle?.dispose()
            }
        }

        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open thumbnail stream for $uri")
        return SourceResult(
            source = ImageSource(source = stream.source().buffer(), context = context),
            mimeType = context.contentResolver.getType(uri),
            dataSource = DataSource.DISK
        )
    }

    private fun toPreferredConfig(src: Bitmap, allowRgb565: Boolean): Bitmap {
        val want565 = allowRgb565 && !src.hasAlpha()
        val targetConfig = if (want565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        if (src.config == targetConfig) return src
        if (src.config != Bitmap.Config.HARDWARE && !want565) return src
        val converted = runCatching { src.copy(targetConfig, false) }.getOrNull() ?: return src
        if (converted !== src) src.recycle()
        return converted
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != ContentResolver.SCHEME_CONTENT) return null
            return MediaStoreThumbnailFetcher(context.applicationContext, data, options)
        }
    }
}

/**
 * 相机 RAW 本地文件内嵌 JPEG 预览图 Fetcher：
 * 适配 Coil 网格加载 `.NEF` / `.CR2` / `.CR3` / `.ARW` / `.RAF` 等相机原片，零额外原生库体积。
 */
private class RawFilePreviewFetcher(
    private val context: Context,
    private val file: File,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val preview = RawMediaReader.extractPreviewJpeg(file)
            ?: throw IllegalStateException("No embedded JPEG preview in ${file.name}")
        val buf = Buffer().write(preview.jpegBytes)
        return SourceResult(
            source = ImageSource(source = buf, context = context),
            mimeType = "image/jpeg",
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<File> {
        override fun create(data: File, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (!MediaExt.isRaw(data.extension)) return null
            return RawFilePreviewFetcher(context.applicationContext, data)
        }
    }
}

private object GalleryImageLoaderHolder {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: createGalleryImageLoader(context.applicationContext).also { instance = it }
        }
    }
}

/**
 * 构建相册缩略图专用 Coil [ImageLoader]：
 * - 固定 LRU 内存池（默认 80MB，钳制在 64MB–96MB，避免随照片数增长而 OOM）；
 * - 独立磁盘池（`cacheDir/gallery_thumbs`，上限 200MB，支撑万张以上双档落盘秒开）；
 * - `fetcherDispatcher` 限流 4 并发、`decoderDispatcher` 限流 3 并发，防止饿死主线程与 RenderThread；
 * - 强制全局开启 `allowRgb565(true)` 并接入 [MediaStoreThumbnailFetcher]。
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun createGalleryImageLoader(
    context: Context,
    memoryCacheMb: Int = 80,
    diskCacheMb: Int = 200,
): ImageLoader {
    val appCtx = context.applicationContext
    val memBytes = memoryCacheMb.coerceIn(64, 96) * 1024 * 1024
    val diskBytes = diskCacheMb.coerceAtLeast(64).toLong() * 1024L * 1024L
    return ImageLoader.Builder(appCtx)
        .memoryCache {
            MemoryCache.Builder(appCtx)
                .maxSizeBytes(memBytes)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(appCtx.cacheDir.resolve("gallery_thumbs"))
                .maxSizeBytes(diskBytes)
                .build()
        }
        .fetcherDispatcher(Dispatchers.IO.limitedParallelism(4))
        .decoderDispatcher(Dispatchers.IO.limitedParallelism(3))
        .allowRgb565(true)
        .crossfade(false)
        .components {
            add(MediaStoreThumbnailFetcher.Factory(appCtx))
            add(RawFilePreviewFetcher.Factory(appCtx))
            add(VideoFrameDecoder.Factory())
        }
        .build()
}

@Composable
fun rememberGalleryImageLoader(): ImageLoader {
    val context = LocalContext.current.applicationContext
    return remember(context) { GalleryImageLoaderHolder.get(context) }
}

/**
 * 纯函数高速 Fling 判定：根据相邻索引跨度与时间差判断是否触发快滑限流。
 */
internal fun isHighVelocityScrollStep(
    deltaItems: Int,
    dtMs: Long,
    columns: Int,
): Boolean {
    if (deltaItems <= 0) return false
    val safeCols = columns.coerceAtLeast(1)
    val jumpThreshold = maxOf(safeCols * 3, 18)
    if (deltaItems >= jumpThreshold) return true
    val safeDt = dtMs.coerceAtLeast(1L)
    val itemsPerSec = deltaItems * 1000f / safeDt
    return itemsPerSec >= safeCols * 14f
}

/**
 * 快滑 / 猛拖滚动条防解码雪崩状态器：
 * - 右侧快滑条拖动（[isDraggingFastScroller]）或 Fling 瞬时跨越大量条目时立即返回 `true`；
 * - 停止拖动且滑动停顿超过 [settleDelayMs]（默认 `65ms`，处于 `60–80ms` 窗口）后恢复 `false`。
 */
@Composable
fun rememberIsFastScrolling(
    gridState: LazyGridState,
    isDraggingFastScroller: Boolean,
    columns: Int = 5,
    settleDelayMs: Long = 65L,
): Boolean {
    val latestCols by rememberUpdatedState(columns)
    val latestDragging by rememberUpdatedState(isDraggingFastScroller)
    var isFastScrolling by remember { mutableStateOf(false) }
    val pulseFlow = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    LaunchedEffect(isDraggingFastScroller) {
        if (isDraggingFastScroller) {
            isFastScrolling = true
        } else {
            pulseFlow.tryEmit(Unit)
        }
    }

    LaunchedEffect(gridState) {
        var lastIndex = gridState.firstVisibleItemIndex
        var lastTimeMs = SystemClock.uptimeMillis()
        snapshotFlow { gridState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                val now = SystemClock.uptimeMillis()
                val delta = abs(idx - lastIndex)
                val dt = now - lastTimeMs
                lastIndex = idx
                lastTimeMs = now
                if (latestDragging || isHighVelocityScrollStep(delta, dt, latestCols)) {
                    isFastScrolling = true
                    pulseFlow.tryEmit(Unit)
                } else if (isFastScrolling) {
                    pulseFlow.tryEmit(Unit)
                }
            }
    }

    LaunchedEffect(settleDelayMs) {
        pulseFlow.collectLatest {
            delay(settleDelayMs.coerceIn(60L, 80L))
            if (!latestDragging) {
                isFastScrolling = false
            }
        }
    }

    return isFastScrolling || isDraggingFastScroller
}

@VisibleForTesting
internal fun toCoilModelData(uriString: String): Any = when {
    uriString.startsWith("content://") || uriString.startsWith("file://") -> Uri.parse(uriString)
    uriString.startsWith("/") -> File(uriString)
    else -> uriString
}

/**
 * 分级缩略图单元格：
 * - 强制开启 `RGB_565` 并绑定 `"thumb_${tierPx}_${id}_${dateModified}"` 读写缓存 Key；
 * - 5 / 8 列通过 `placeholderMemoryCacheKey` 无感复用 16 列微缩档内存图，实现跨档零灰块；
 * - [isFastScrolling] 期间仅同步读取内存缓存，未命中则仅渲染纯色占位块，严禁派发新解码；
 * - 16 列下走极简分支（纯图片 + `aspectRatio(1f)`）。
 */
@Composable
fun GalleryThumbnailCell(
    photo: GalleryPhotoItem,
    columns: Int,
    config: GalleryThumbConfig,
    imageLoader: ImageLoader,
    isFastScrolling: Boolean,
    modifier: Modifier = Modifier,
    placeholderColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    overlayContent: (@Composable BoxScope.() -> Unit)? = null,
) {
    val swatch = remember(photo.uri) { parseGalleryMockSwatch(photo.uri) }
    if (swatch != null) {
        if (columns >= 16 || overlayContent == null) {
            Box(modifier = modifier.aspectRatio(1f).background(swatch))
        } else {
            Box(modifier = modifier.aspectRatio(1f).background(swatch)) { overlayContent() }
        }
        return
    }

    val tierPx = config.decodePxFor(columns)
    val cacheKeyStr = remember(tierPx, photo.id, photo.dateModified) {
        GalleryThumbConfig.cacheKey(tierPx, photo.id, photo.dateModified)
    }
    val microPlaceholderKey = remember(config.tierMicroPx, photo.id, photo.dateModified, columns) {
        if (columns < 16) {
            MemoryCache.Key(GalleryThumbConfig.cacheKey(config.tierMicroPx, photo.id, photo.dateModified))
        } else null
    }

    // 快滑期间只读 MemoryCache，暂停磁盘/EXIF 新解码请求，保住 120Hz 帧率
    if (isFastScrolling) {
        val memBmp = remember(cacheKeyStr, microPlaceholderKey, imageLoader) {
            val cache = imageLoader.memoryCache
            cache?.get(MemoryCache.Key(cacheKeyStr))?.bitmap
                ?: microPlaceholderKey?.let { cache?.get(it)?.bitmap }
        }
        if (columns >= 16) {
            if (memBmp != null) {
                Image(
                    bitmap = memBmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier.aspectRatio(1f)
                )
            } else {
                Box(modifier = modifier.aspectRatio(1f).background(placeholderColor))
            }
        } else {
            Box(modifier = modifier.aspectRatio(1f).background(placeholderColor)) {
                if (memBmp != null) {
                    Image(
                        bitmap = memBmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
                overlayContent?.invoke(this)
            }
        }
        return
    }

    val context = LocalContext.current
    val request = remember(photo.uri, tierPx, cacheKeyStr, microPlaceholderKey) {
        ImageRequest.Builder(context)
            .data(toCoilModelData(photo.uri))
            .size(tierPx, tierPx)
            .scale(Scale.FILL)
            .allowRgb565(true)
            .memoryCacheKey(cacheKeyStr)
            .diskCacheKey(cacheKeyStr)
            .apply {
                if (microPlaceholderKey != null) {
                    placeholderMemoryCacheKey(microPlaceholderKey)
                }
            }
            .build()
    }

    if (columns >= 16) {
        // 16 列极简节点树：仅 AsyncImage + aspectRatio(1f)，零冗余嵌套与装饰修饰符
        AsyncImage(
            model = request,
            contentDescription = null,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = modifier.aspectRatio(1f)
        )
    } else {
        Box(modifier = modifier.aspectRatio(1f).background(placeholderColor)) {
            AsyncImage(
                model = request,
                contentDescription = null,
                imageLoader = imageLoader,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            overlayContent?.invoke(this)
        }
    }
}

/**
 * 按文件路径/URI 复用相册 Coil 缩略图管线（80MB 内存 + 200MB 磁盘 + MediaStoreThumbFetcher + RGB_565），
 * 并在高速度 fling 期间仅命中内存缓存，保住列表流畅度。
 */
@Composable
fun GalleryPathThumbnail(
    pathOrUri: String,
    tierPx: Int,
    imageLoader: ImageLoader,
    isFastScrolling: Boolean,
    placeholderColor: Color,
    modifier: Modifier = Modifier
) {
    val cacheKeyStr = remember(tierPx, pathOrUri) { "path_${tierPx}_$pathOrUri" }
    if (isFastScrolling) {
        val memBmp = remember(cacheKeyStr, imageLoader) {
            imageLoader.memoryCache?.get(MemoryCache.Key(cacheKeyStr))?.bitmap
        }
        Box(modifier = modifier.background(placeholderColor)) {
            if (memBmp != null) {
                Image(
                    bitmap = memBmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        return
    }
    val context = LocalContext.current
    val request = remember(pathOrUri, tierPx, cacheKeyStr) {
        ImageRequest.Builder(context)
            .data(toCoilModelData(pathOrUri))
            .size(tierPx, tierPx)
            .scale(Scale.FILL)
            .allowRgb565(true)
            .memoryCacheKey(cacheKeyStr)
            .diskCacheKey(cacheKeyStr)
            .build()
    }
    Box(modifier = modifier.background(placeholderColor)) {
        AsyncImage(
            model = request,
            imageLoader = imageLoader,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
    }
}

private fun parseGalleryMockSwatch(uri: String): Color? {
    if (!uri.startsWith("mock://")) return null
    val hex = uri.removePrefix("mock://").substringBefore('/').toLongOrNull(16) ?: return Color(0xFF8AA4C8)
    return Color(hex.toInt() or (0xFF shl 24))
}
