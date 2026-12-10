package com.alpher.phototime.ui.location

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory

/**
 * 地图足迹照片气泡 Marker 渲染器：
 * - 用双层半透明位移圆角矩形替代 `setShadowLayer` 软件高斯模糊，渲染速度提升约 10 倍；
 * - 内置 `LruCache` 缓存已生成的 `BitmapDescriptor`，缩放/平移回看或切换选中态 0ms 复用。
 */
internal object TrailPhotoPinRenderer {

    private val pinCache = LruCache<String, BitmapDescriptor>(120)

    fun cacheKey(
        coverKey: String?,
        count: Int,
        selected: Boolean,
        isStart: Boolean,
        isEnd: Boolean,
        density: Float
    ): String {
        val badge = if (count > 99) 100 else count
        return "${coverKey ?: "__ph__"}|$badge|${if (selected) 1 else 0}|${if (isStart) 1 else 0}|${if (isEnd) 1 else 0}|${(density * 10).toInt()}"
    }

    fun getCached(
        coverKey: String?,
        count: Int,
        selected: Boolean,
        isStart: Boolean,
        isEnd: Boolean,
        density: Float
    ): BitmapDescriptor? = synchronized(pinCache) {
        pinCache.get(cacheKey(coverKey, count, selected, isStart, isEnd, density))
    }

    fun buildPhotoPin(
        coverKey: String? = null,
        photo: Bitmap?,
        count: Int,
        selected: Boolean,
        isStart: Boolean,
        isEnd: Boolean,
        density: Float
    ): BitmapDescriptor? {
        val key = cacheKey(if (photo != null) coverKey else null, count, selected, isStart, isEnd, density)
        synchronized(pinCache) {
            pinCache.get(key)?.let { return it }
        }
        val built = renderPhotoPin(photo, count, selected, isStart, isEnd, density)
        if (built != null) {
            synchronized(pinCache) {
                pinCache.put(key, built)
            }
        }
        return built
    }

    private fun renderPhotoPin(
        photo: Bitmap?,
        count: Int,
        selected: Boolean,
        isStart: Boolean,
        isEnd: Boolean,
        density: Float
    ): BitmapDescriptor? = runCatching {
        // 复用拍摄位置页 [photoCardRenderBitmap] 的 48dp 圆角双层边框（外白 + 内环）与磨砂计数角标，保持全应用地图视觉统一
        val boxDp = if (selected) 54f else MARKER_DP.toFloat()
        val boxPx = (boxDp * density).toInt().coerceAtLeast(36)
        val ringColor = when {
            selected -> Color.parseColor("#2F6BFF")
            isStart -> STOP_START
            isEnd -> Color.parseColor("#EF4444")
            else -> RING_CONTEXT
        }
        val card = photoCardRenderBitmap(
            src = photo,
            sizePx = boxPx,
            ring = ringColor,
            badge = if (count > 1) count else 0,
            timeText = "",
            isPrimary = selected || isStart || isEnd,
            anchorBelowCard = false
        )

        val shadowPad = (4f * density).toInt().coerceAtLeast(4)
        val cardW = card.bitmap.width
        val cardH = card.bitmap.height
        val totalW = cardW + shadowPad * 2
        val totalH = cardH + shadowPad * 2
        val radiusPx = 9f * (boxPx / 48f)

        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val cardLeft = shadowPad.toFloat()
        val cardTop = shadowPad.toFloat()
        val cardRight = cardLeft + cardW
        val cardBottom = cardTop + cardH

        // 轻量双层投影（无 CPU 高斯模糊开销）
        val outerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (selected) 36 else 24, 15, 23, 42)
        }
        val innerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (selected) 52 else 36, 15, 23, 42)
        }
        val d2 = 2f * density
        val d1 = 1f * density
        canvas.drawRoundRect(
            RectF(cardLeft - d1, cardTop + d2, cardRight + d1, cardBottom + d2 + d1),
            radiusPx + d1,
            radiusPx + d1,
            outerShadowPaint
        )
        canvas.drawRoundRect(
            RectF(cardLeft, cardTop + d1, cardRight, cardBottom + d2),
            radiusPx,
            radiusPx,
            innerShadowPaint
        )

        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(card.bitmap, cardLeft, cardTop, bmpPaint)
        BitmapDescriptorFactory.fromBitmap(out)
    }.getOrNull()

    /** 回放当前时刻的发光动态光点 */
    fun buildPlaybackCursor(density: Float): BitmapDescriptor? = runCatching {
        val size = (28f * density).toInt().coerceAtLeast(24)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size * 0.5f
        val cy = size * 0.5f

        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 47, 107, 255)
        }
        canvas.drawCircle(cx, cy, size * 0.46f, halo)

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawCircle(cx, cy, size * 0.30f, ring)

        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2F6BFF")
        }
        canvas.drawCircle(cx, cy, size * 0.20f, core)

        BitmapDescriptorFactory.fromBitmap(bmp)
    }.getOrNull()
}
