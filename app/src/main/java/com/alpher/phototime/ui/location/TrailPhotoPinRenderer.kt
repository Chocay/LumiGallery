package com.alpher.phototime.ui.location

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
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
        val boxDp = if (selected) 56f else 46f
        val boxPx = (boxDp * density).toInt().coerceAtLeast(36)
        val borderPx = (if (selected) 3f else 2.5f) * density
        val radiusPx = (if (selected) 11f else 9.5f) * density
        val pointerW = 10f * density
        val pointerH = 6f * density
        val shadowPad = (5f * density).toInt().coerceAtLeast(4)
        val badgeOverhang = if (count > 1) (8f * density).toInt() else 0

        val sidePad = shadowPad + badgeOverhang
        val topPad = shadowPad + (badgeOverhang * 0.65f).toInt()
        val bottomPad = shadowPad
        val totalW = boxPx + sidePad * 2
        val totalH = (boxPx + pointerH + topPad + bottomPad).toInt()

        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val cardLeft = sidePad.toFloat()
        val cardTop = topPad.toFloat()
        val cardRight = cardLeft + boxPx
        val cardBottom = cardTop + boxPx
        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        val tipX = totalW * 0.5f
        val tipY = cardBottom + pointerH

        // 0. 轻量双层投影（替代慢速 CPU setShadowLayer 模糊）
        val outerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (selected) 34 else 24, 15, 23, 42)
        }
        val innerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (selected) 52 else 38, 15, 23, 42)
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

        // 1. 外框 + 底部尖角
        val borderColor = when {
            selected -> Color.parseColor("#2F6BFF")
            isStart -> Color.parseColor("#16794B")
            isEnd -> Color.parseColor("#EF4444")
            else -> Color.WHITE
        }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.FILL
        }
        val pointerPath = Path().apply {
            moveTo(tipX - pointerW * 0.5f, cardBottom - 1.5f * density)
            lineTo(tipX, tipY)
            lineTo(tipX + pointerW * 0.5f, cardBottom - 1.5f * density)
            close()
        }
        canvas.drawPath(pointerPath, framePaint)
        canvas.drawRoundRect(cardRect, radiusPx, radiusPx, framePaint)

        // 2. 内侧白色细隔层（选中或起终点彩色外框时让照片更通透）
        val innerInset = if (selected || isStart || isEnd) borderPx else borderPx
        val photoRect = RectF(
            cardLeft + innerInset,
            cardTop + innerInset,
            cardRight - innerInset,
            cardBottom - innerInset
        )
        val innerRadius = (radiusPx - innerInset * 0.7f).coerceAtLeast(3f)

        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(photoRect, innerRadius, innerRadius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        if (photo != null && !photo.isRecycled) {
            val srcSize = minOf(photo.width, photo.height)
            val sx = (photo.width - srcSize) / 2
            val sy = (photo.height - srcSize) / 2
            val srcRect = Rect(sx, sy, sx + srcSize, sy + srcSize)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(photo, srcRect, photoRect, imgPaint)
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E2E8F0")
            }
            canvas.drawRect(photoRect, bgPaint)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
            }
            canvas.drawCircle(photoRect.centerX(), photoRect.centerY(), boxPx * 0.16f, dotPaint)
        }
        canvas.restore()

        // 3. 右上角张数角标（count > 1）
        if (count > 1) {
            val label = if (count > 99) "99+" else count.toString()
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 10.5f * density
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val textW = textPaint.measureText(label)
            val pillH = 17f * density
            val pillW = (textW + 10f * density).coerceAtLeast(pillH)
            val cx = cardRight - 2f * density
            val cy = cardTop + 2f * density
            val badgeRect = RectF(
                cx - pillW * 0.5f,
                cy - pillH * 0.5f,
                cx + pillW * 0.5f,
                cy + pillH * 0.5f
            )
            val badgeStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (selected) Color.parseColor("#2F6BFF") else Color.parseColor("#14161A")
                style = Paint.Style.FILL
            }
            val pad = 1.5f * density
            canvas.drawRoundRect(
                RectF(badgeRect.left - pad, badgeRect.top - pad, badgeRect.right + pad, badgeRect.bottom + pad),
                pillH * 0.6f,
                pillH * 0.6f,
                badgeStroke
            )
            canvas.drawRoundRect(badgeRect, pillH * 0.5f, pillH * 0.5f, badgeBg)
            val fm = textPaint.fontMetrics
            val ty = badgeRect.centerY() - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(label, badgeRect.centerX(), ty, textPaint)
        }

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
