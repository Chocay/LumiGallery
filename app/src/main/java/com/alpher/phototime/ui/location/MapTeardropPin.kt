package com.alpher.phototime.ui.location

import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 导航蓝悬浮水滴定位针组件（MapTeardropPin）。
 *
 * 以**针尖最底端正中**作为布局原点 `(0, 0)`（接入地图 Marker 时对应 `anchor = (0.5f, 1.0f)`），
 * 底部双层雷达扩散圈与地面呼吸阴影中心严格对齐 `(0, 0)`，水滴针体采用修长比例适配 48dp 缩略图。
 */
@Composable
fun MapTeardropPin(
    modifier: Modifier = Modifier,
    isDragging: Boolean = false,
    primaryColor: Color = Color(0xFF2F6BFF),
    gradientTop: Color = Color(0xFF6EA0FF),
    gradientBottom: Color = Color(0xFF1B4FD8)
) {
    val density = LocalDensity.current
    val canvasWDp = 60.dp
    val canvasHDp = 104.dp
    // 针尖在画布中的基准 Y：上方预留 88dp 容纳 40dp*1.10 针体 + 38dp 拖动抬升 + 描边阴影；下方预留 16dp 容纳雷达扩散圈
    val tipYDp = 88.dp
    val canvasWPx = with(density) { canvasWDp.roundToPx() }
    val canvasHPx = with(density) { canvasHDp.roundToPx() }
    val tipYPx = with(density) { tipYDp.roundToPx() }

    val transition = rememberInfiniteTransition(label = "teardrop_pin_anim")
    val radarPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "teardrop_radar"
    )
    val floatPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "teardrop_float"
    )

    val radarEasing = remember { CubicBezierEasing(0.2f, 0.75f, 0.35f, 1f) }
    val dragProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "teardrop_drag"
    )
    val liftDp = teardropPinLiftDp(floatPhase, dragProgress).dp
    val bodyScale = 1f + 0.10f * dragProgress

    val idleLiftFactor = (floatPhase * (1f - dragProgress)).coerceIn(0f, 1f)
    val shadowScale = (1f - 0.18f * idleLiftFactor - 0.34f * dragProgress).coerceIn(0.48f, 1f)
    val shadowAlpha = (0.30f - 0.10f * idleLiftFactor - 0.13f * dragProgress).coerceIn(0.07f, 0.30f)

    val primaryArgb = primaryColor.toArgb()
    val topArgb = gradientTop.toArgb()
    val bottomArgb = gradientBottom.toArgb()
    val cache = remember { TeardropPinDrawCache() }

    Layout(
        modifier = modifier,
        content = {
            Canvas(modifier = Modifier) {
                val tipX = size.width * 0.5f
                val tipY = tipYDp.toPx()

                val bodyW = 30.dp.toPx()
                val bodyH = 40.dp.toPx()
                cache.ensureGeometry(density.density, bodyW, bodyH, topArgb, bottomArgb)

                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas

                    // 1. 底部双层雷达扩散圈（基准 20dp x 11dp，两圈错峰 1000ms，缩放 0.35 -> 2.5，透明度 0.85 -> 0）
                    val baseRw = 20.dp.toPx() * 0.5f
                    val baseRh = 11.dp.toPx() * 0.5f
                    cache.rippleStrokePaint.color = primaryArgb
                    cache.rippleStrokePaint.strokeWidth = 1.5.dp.toPx()
                    cache.rippleFillPaint.color = primaryArgb
                    for (layerIdx in 0..1) {
                        val rawP = (radarPhase + layerIdx * 0.5f) % 1f
                        val eased = radarEasing.transform(rawP)
                        val waveScale = 0.35f + (2.5f - 0.35f) * eased
                        val waveAlpha = 0.85f * (1f - eased)
                        if (waveAlpha > 0.01f) {
                            val rw = baseRw * waveScale
                            val rh = baseRh * waveScale
                            cache.tempRect.set(tipX - rw, tipY - rh, tipX + rw, tipY + rh)
                            cache.rippleFillPaint.alpha = (waveAlpha * 0.24f * 255f).toInt().coerceIn(0, 255)
                            native.drawOval(cache.tempRect, cache.rippleFillPaint)
                            cache.rippleStrokePaint.alpha = (waveAlpha * 255f).toInt().coerceIn(0, 255)
                            native.drawOval(cache.tempRect, cache.rippleStrokePaint)
                        }
                    }

                    // 2. 地面呼吸阴影（18dp x 6dp，中心 (0, 1dp)，与水滴悬浮高度反向联动）
                    val shadowY = tipY + 1.dp.toPx()
                    val shadowRx = 9.dp.toPx() * shadowScale
                    val shadowRy = 3.dp.toPx() * shadowScale
                    cache.ensureShadowGradient(shadowRx)
                    native.save()
                    native.translate(tipX, shadowY)
                    native.scale(1f, shadowRy / shadowRx.coerceAtLeast(1f))
                    cache.groundShadowPaint.alpha = (shadowAlpha * 255f).toInt().coerceIn(0, 255)
                    native.drawCircle(0f, 0f, shadowRx, cache.groundShadowPaint)
                    native.restore()

                    // 2b. 长按拖动抬起期间，地面落点中心淡入清晰准星圆点，避免手指或阴影遮挡实际落点
                    if (dragProgress > 0.02f) {
                        val targetAlpha = (dragProgress * 255f).toInt().coerceIn(0, 255)
                        cache.innerDotPaint.alpha = targetAlpha
                        native.drawCircle(tipX, tipY, 3.8.dp.toPx(), cache.innerDotPaint)
                        cache.innerDotPaint.alpha = 255
                        cache.rippleFillPaint.color = primaryArgb
                        cache.rippleFillPaint.alpha = targetAlpha
                        native.drawCircle(tipX, tipY, 2.5.dp.toPx(), cache.rippleFillPaint)
                    }

                    // 3. 导航蓝修长水滴针体（30dp x 40dp + 柔和投影 + 线性渐变 + 白描边 + 内白圆心 + 左上弧面高光）
                    val liftPx = liftDp.toPx()
                    native.save()
                    native.translate(tipX, tipY + liftPx)
                    if (bodyScale != 1f) {
                        native.scale(bodyScale, bodyScale, 0f, 0f)
                    }
                    native.translate(-bodyW * 0.5f, -bodyH)

                    // 柔和底部投影（offsetY = 4dp, blur = 7dp, #0F172A 18%）
                    native.save()
                    native.translate(0f, 4.dp.toPx())
                    native.drawPath(cache.teardropPath, cache.bodyShadowPaint)
                    native.restore()

                    // 主体垂直线性渐变填充
                    native.drawPath(cache.teardropPath, cache.bodyFillPaint)

                    // 1.8dp 纯白实心外描边
                    native.drawPath(cache.teardropPath, cache.bodyStrokePaint)

                    // 纯白内圆心（半径 4.8dp，圆心 (15dp, 13.8dp)）
                    native.drawCircle(15.dp.toPx(), 13.8.dp.toPx(), 4.8.dp.toPx(), cache.innerDotPaint)

                    // 左上弧面高光弧线（1.6dp，45% 白，圆头）
                    native.drawArc(cache.highlightRect, 198f, 58f, false, cache.highlightPaint)

                    native.restore()
                }
            }
        }
    ) { measurables, _ ->
        val placeable = measurables[0].measure(Constraints.fixed(canvasWPx, canvasHPx))
        // 原点 (0, 0) 严格锚定在针尖底端正中，不占用周围排版占位
        layout(0, 0) {
            placeable.placeRelative(-canvasWPx / 2, -tipYPx)
        }
    }
}

private class TeardropPinDrawCache {
    val teardropPath = Path()
    val tempRect = RectF()
    val highlightRect = RectF()

    val rippleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val rippleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val groundShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val bodyShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x2E0F172A
    }
    val bodyFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val bodyStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.WHITE
    }
    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.WHITE
    }
    val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0x73FFFFFF
    }

    private var lastSig = ""
    private var lastShadowRx = -1f

    fun ensureGeometry(
        densityScale: Float,
        bodyW: Float,
        bodyH: Float,
        topArgb: Int,
        bottomArgb: Int
    ) {
        val sig = "$densityScale|$topArgb|$bottomArgb"
        if (lastSig == sig) return
        lastSig = sig

        val dp = densityScale
        val cx = bodyW * 0.5f
        val headY = 13.8f * dp
        val r = 12.6f * dp
        val tipY = bodyH

        teardropPath.rewind()
        teardropPath.moveTo(cx, tipY)
        teardropPath.cubicTo(
            cx - r * 0.36f, bodyH * 0.72f,
            cx - r * 1.06f, headY + r * 0.68f,
            cx - r, headY
        )
        tempRect.set(cx - r, headY - r, cx + r, headY + r)
        teardropPath.arcTo(tempRect, 180f, 180f, false)
        teardropPath.cubicTo(
            cx + r * 1.06f, headY + r * 0.68f,
            cx + r * 0.36f, bodyH * 0.72f,
            cx, tipY
        )
        teardropPath.close()

        bodyShadowPaint.maskFilter = BlurMaskFilter((7f * dp).coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        bodyStrokePaint.strokeWidth = 1.8f * dp
        highlightPaint.strokeWidth = 1.6f * dp

        val hr = r * 0.68f
        highlightRect.set(cx - hr, headY - hr, cx + hr, headY + hr)

        // 中段 45% 主色、顶部高光蓝、底部深邃蓝
        val midArgb = interpolateArgb(topArgb, bottomArgb, 0.45f)
        bodyFillPaint.shader = LinearGradient(
            cx, 0f,
            cx, bodyH,
            intArrayOf(topArgb, midArgb, bottomArgb),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    fun ensureShadowGradient(rx: Float) {
        if (kotlin.math.abs(lastShadowRx - rx) <= 0.5f) return
        lastShadowRx = rx
        groundShadowPaint.shader = RadialGradient(
            0f, 0f,
            rx.coerceAtLeast(1f),
            intArrayOf(0x800F172A.toInt(), 0x000F172A),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun interpolateArgb(c0: Int, c1: Int, t: Float): Int {
        val a = ((c0 ushr 24) + (((c1 ushr 24) - (c0 ushr 24)) * t)).toInt() and 0xFF
        val r = (((c0 shr 16) and 0xFF) + ((((c1 shr 16) and 0xFF) - ((c0 shr 16) and 0xFF)) * t)).toInt() and 0xFF
        val g = (((c0 shr 8) and 0xFF) + ((((c1 shr 8) and 0xFF) - ((c0 shr 8) and 0xFF)) * t)).toInt() and 0xFF
        val b = ((c0 and 0xFF) + (((c1 and 0xFF) - (c0 and 0xFF)) * t)).toInt() and 0xFF
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}

/**
 * 计算定位针垂直抬升高度（dp）：空闲态在 `[0, -6dp]` 柔和呼吸悬浮，拖动时平滑过渡抬升至 `-38dp` 避让手指。
 */
internal fun teardropPinLiftDp(floatPhase: Float, dragProgress: Float): Float {
    val p = dragProgress.coerceIn(0f, 1f)
    return (-6f * floatPhase) * (1f - p) + (-38f) * p
}
