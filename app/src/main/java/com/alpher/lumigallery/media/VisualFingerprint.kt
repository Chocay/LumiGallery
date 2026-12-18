package com.alpher.lumigallery.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.VisualSig
import com.alpher.lumigallery.model.VisualSimilarity
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 视觉指纹后台提取器：复用 [ImageLoader] 的轻量磁盘缩略图，并发受控提取 dHash 与色彩签名。
 */
object VisualFingerprint {

    fun computeFromBitmap(bmp: Bitmap, rotationDeg: Int = 0): VisualSig {
        val upright = rotateIfNeeded(bmp, rotationDeg)
        val argbBmp = if (upright.config == Bitmap.Config.ARGB_8888) {
            upright
        } else {
            upright.copy(Bitmap.Config.ARGB_8888, false) ?: upright
        }
        val w = argbBmp.width.coerceAtLeast(1)
        val h = argbBmp.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        argbBmp.getPixels(pixels, 0, w, 0, 0, w, h)
        if (argbBmp !== upright) argbBmp.recycle()
        if (upright !== bmp) upright.recycle()
        return VisualSimilarity.computeFromArgb(pixels, w, h)
    }

    private fun rotateIfNeeded(src: Bitmap, deg: Int): Bitmap {
        val d = ((deg % 360) + 360) % 360
        if (d == 0) return src
        val m = Matrix().apply { postRotate(d.toFloat()) }
        return runCatching {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }.getOrDefault(src)
    }

    /**
     * 为 [items] 中缺少 `visualSig` 的项补充计算视觉指纹。
     * 返回「路径 → VisualSig」增量表（仅包含新计算出的项），不直接修改传入列表。
     */
    suspend fun extractMissing(
        ctx: Context,
        items: List<PhotoItem>,
        concurrency: Int = 4,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Map<String, VisualSig> = withContext(Dispatchers.IO) {
        val missing = items.filter { it.visualSig == null }
        if (missing.isEmpty()) return@withContext emptyMap()

        val total = missing.size
        val cursor = AtomicInteger(0)
        val done = AtomicInteger(0)
        val out = ConcurrentHashMap<String, VisualSig>(total * 2)
        val workers = concurrency.coerceIn(1, 6)

        coroutineScope {
            (0 until workers).map {
                async {
                    while (true) {
                        val idx = cursor.getAndIncrement()
                        if (idx >= total) break
                        val item = missing[idx]
                        val bmp = ImageLoader.loadAnalysisBitmap(item.path)
                        if (bmp != null) {
                            val rot = PhotoRotation.of(ctx, item.path)
                            val sig = runCatching { computeFromBitmap(bmp, rot) }.getOrNull()
                            bmp.recycle()
                            if (sig != null) {
                                out[item.path] = sig
                            }
                        }
                        val finished = done.incrementAndGet()
                        if (finished == total || finished % 4 == 0) {
                            onProgress(finished, total)
                        }
                    }
                }
            }.awaitAll()
        }
        out
    }
}
