package com.alpher.phototime.ui.location

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory

/**
 * 地图足迹照片气泡 Marker 渲染器：
 * 绘制圆角白框缩略图卡片 + 底部小尖角指针（锚点 0.5, 1.0）+ 右上角张数角标。
 * 选中态放大并切换主题蓝外框与柔和光晕。
 */
internal object TrailPhotoPinRenderer {

    fun buildPhotoPin(
        photo: Bitmap?,
        count: Int,
        selected: Boolean,
        isStart: Boolean,
        isEnd: Boolean,
        density: Float
    ): BitmapDescriptor? = runCatching {
        val boxDp = if (selected) 58f else 48f
        val boxPx = (boxDp * density).toInt().coerceAtLeast(36)
        val borderPx = (if (selected) 3f else 2.5f) * density
        val radiusPx = (if (selected) 12f else 10f) * density
        val pointerW = 10f * density
        val pointerH = 6.5f * density
        val shadowPad = (6f * density).toInt().coerceAtLeast(4)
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

        // 1. 外框 + 底部尖角（带柔和阴影）
        val borderColor = when {
            selected -> Color.parseColor("#2563EB")
            isStart -> Color.parseColor("#10B981")
            isEnd -> Color.parseColor("#EF4444")
            else -> Color.WHITE
        }
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.FILL
            setShadowLayer(
                (if (selected) 5.5f else 3.5f) * density,
                0f,
                2f * density,
                Color.argb(if (selected) 110 else 80, 15, 23, 42)
            )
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
                color = if (selected) Color.parseColor("#2563EB") else Color.parseColor("#0F172A")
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
            color = Color.argb(72, 37, 99, 235)
        }
        canvas.drawCircle(cx, cy, size * 0.46f, halo)

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        canvas.drawCircle(cx, cy, size * 0.30f, ring)

        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2563EB")
        }
        canvas.drawCircle(cx, cy, size * 0.20f, core)

        BitmapDescriptorFactory.fromBitmap(bmp)
    }.getOrNull()
}
