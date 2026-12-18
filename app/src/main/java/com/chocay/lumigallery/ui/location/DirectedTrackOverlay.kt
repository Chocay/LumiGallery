package com.chocay.lumigallery.ui.location

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PointF
import android.graphics.RectF
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.chocay.lumigallery.ui.theme.AppText
import com.amap.api.maps.Projection
import com.amap.api.maps.model.LatLng
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 覆盖层节点避让区域（屏幕像素坐标），用于将缩略图卡片从连线覆盖层上挖空，
 * 保持「上卡片下锚点」的防遮挡层次。
 */
@Immutable
data class TrackExcludeRect(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val cornerRadius: Float
)

/** 节点过滤与路径算法使用的纯数值坐标（便于纯 JVM 单元测试与无分配复用）。 */
internal data class SplineQuadControl(val cx: Float, val cy: Float)

internal data class SplineCubicSegment(
    val p1x: Float,
    val p1y: Float,
    val c1x: Float,
    val c1y: Float,
    val c2x: Float,
    val c2y: Float,
    val p2x: Float,
    val p2y: Float
)

/**
 * 折叠连续重合的屏幕点（间距 < [coincidentPx]），防止零长度线段导致法线或切线除零与抖动；
 * 当尾节点贴近前一个中间点时用尾节点替换之，确保轨迹精准收尾。
 */
internal fun collapseCoincidentTrackPoints(
    xs: FloatArray,
    ys: FloatArray,
    coincidentPx: Float,
    outX: MutableList<Float>,
    outY: MutableList<Float>
) {
    outX.clear()
    outY.clear()
    val n = min(xs.size, ys.size)
    for (i in 0 until n) {
        val px = xs[i]
        val py = ys[i]
        if (!px.isFinite() || !py.isFinite()) continue
        if (outX.isEmpty()) {
            outX.add(px)
            outY.add(py)
        } else {
            val prevX = outX.last()
            val prevY = outY.last()
            val d = hypot((px - prevX).toDouble(), (py - prevY).toDouble()).toFloat()
            if (d >= coincidentPx) {
                outX.add(px)
                outY.add(py)
            } else if (i == n - 1 && outX.size >= 2) {
                outX[outX.lastIndex] = px
                outY[outY.lastIndex] = py
            }
        }
    }
}

/** 2 节点二次贝塞尔曲线控制点：沿两锚点连线中点的垂直法线偏移 `min(maxOffsetPx, distance * 0.24f)`。 */
internal fun computeTwoNodeQuadControl(
    p0x: Float,
    p0y: Float,
    p1x: Float,
    p1y: Float,
    maxOffsetPx: Float
): SplineQuadControl {
    val dx = p1x - p0x
    val dy = p1y - p0y
    val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (dist <= 1e-4f) {
        return SplineQuadControl((p0x + p1x) * 0.5f, (p0y + p1y) * 0.5f)
    }
    val offset = min(maxOffsetPx, dist * 0.24f)
    val nx = -dy / dist
    val ny = dx / dist
    return SplineQuadControl(
        cx = (p0x + p1x) * 0.5f + nx * offset,
        cy = (p0y + p1y) * 0.5f + ny * offset
    )
}

/**
 * 3+ 节点 Catmull-Rom 样条转三次贝塞尔控制点（严格经过 P1..P2 且切线连续），
 * 并对每个句柄长度施加 `<= 0.4f * dist(P1, P2)` 钳制，防止段距差异较大时甩尾打结。
 */
internal fun computeCatmullRomSegment(
    p0x: Float,
    p0y: Float,
    p1x: Float,
    p1y: Float,
    p2x: Float,
    p2y: Float,
    p3x: Float,
    p3y: Float
): SplineCubicSegment {
    val d12 = hypot((p2x - p1x).toDouble(), (p2y - p1y).toDouble()).toFloat()
    if (d12 <= 1e-4f) {
        return SplineCubicSegment(p1x, p1y, p1x, p1y, p2x, p2y, p2x, p2y)
    }
    var t1x = (p2x - p0x) / 6f
    var t1y = (p2y - p0y) / 6f
    var t2x = (p3x - p1x) / 6f
    var t2y = (p3y - p1y) / 6f
    val maxHandle = 0.4f * d12
    val len1 = hypot(t1x.toDouble(), t1y.toDouble()).toFloat()
    if (len1 > maxHandle && len1 > 1e-4f) {
        val s = maxHandle / len1
        t1x *= s
        t1y *= s
    }
    val len2 = hypot(t2x.toDouble(), t2y.toDouble()).toFloat()
    if (len2 > maxHandle && len2 > 1e-4f) {
        val s = maxHandle / len2
        t2x *= s
        t2y *= s
    }
    return SplineCubicSegment(
        p1x = p1x,
        p1y = p1y,
        c1x = p1x + t1x,
        c1y = p1y + t1y,
        c2x = p2x - t2x,
        c2y = p2y - t2y,
        p2x = p2x,
        p2y = p2y
    )
}

/**
 * 使用高德 [Projection] 将经纬度路径点映射为当前地图容器内的屏幕坐标列表。
 */
fun projectLatLngTrack(latLngs: List<LatLng>, projection: Projection?): List<PointF> {
    if (latLngs.size < 2 || projection == null) return emptyList()
    val out = ArrayList<PointF>(latLngs.size)
    for (i in latLngs.indices) {
        val pt = runCatching { projection.toScreenLocation(latLngs[i]) }.getOrNull() ?: return emptyList()
        out.add(PointF(pt.x.toFloat(), pt.y.toFloat()))
    }
    return out
}

/**
 * 极简扁平风格、带多锚点平滑样条、条形脉冲光波与切线方向箭头的有向轨迹连线覆盖层。
 *
 * 渲染层级（从下到上）：
 * 1. 主体底线层：合并为同一条连续平滑路径（2 点二次贝塞尔 / 3+ 点防甩尾 Catmull-Rom 三次贝塞尔）；
 * 2. 内部条形脉冲层：基于 `PathMeasure.getSegment` + 平顶渐隐包络绘制无缝条形光波；
 * 3. 切线方向箭头层：基于 `PathMeasure.getPosTan` 对齐切线缓慢游动，避让所有节点底部锚点圆心周围；
 * 4. 端头涟漪层：仅在整条轨迹首节点出发时与尾节点抵达时扩散（中间锚点不触发）；
 * 5. 锚点圆点最上层：所有节点底部地理锚点（实心主题色 + 2dp 纯白外圈），干净压住线段接口。
 */
@Composable
fun DirectedTrackOverlay(
    points: List<PointF>,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF00C46B),
    strokeWidth: Dp = 11.dp,
    pulseDurationMillis: Int = 2100,
    reversed: Boolean = false,
    anchorRadius: Dp = 5.5.dp,
    anchorRingWidth: Dp = 2.dp,
    drawAnchorDots: Boolean = true,
    excludeRects: List<TrackExcludeRect> = emptyList()
) {
    if (points.size < 2) return

    val density = LocalDensity.current
    val strokePx = with(density) { strokeWidth.toPx() }.coerceAtLeast(4f)
    val twoNodeMaxOffsetPx = with(density) { 68.dp.toPx() }
    val coincidentPx = with(density) { 2.dp.toPx() }.coerceAtLeast(2f)
    val anchorRadiusPx = with(density) { anchorRadius.toPx() }.coerceAtLeast(3f)
    val anchorRingPx = with(density) { anchorRingWidth.toPx() }.coerceAtLeast(1.5f)
    val chevronAvoidPx = anchorRadiusPx + with(density) { 6.dp.toPx() }

    // 复用所有绘制对象，保证 DrawScope 每帧零堆分配
    val cache = remember { DirectedTrackCache() }

    val transition = rememberInfiniteTransition(label = "directed_track_anim")
    val pulseDur = pulseDurationMillis.coerceIn(600, 6000)
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = pulseDur, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
    ).value
    val chevronFlowProgress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (pulseDur * 1.6f).roundToInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevron_flow_progress"
    ).value

    val pointsSig = remember(points, reversed, twoNodeMaxOffsetPx, coincidentPx) {
        buildString(points.size * 16 + 24) {
            append(reversed).append(':').append(twoNodeMaxOffsetPx).append(':')
            for (p in points) {
                append(p.x).append(',').append(p.y).append(';')
            }
        }
    }
    val excludeSig = remember(excludeRects) {
        if (excludeRects.isEmpty()) ""
        else buildString(excludeRects.size * 24) {
            for (r in excludeRects) {
                append(r.centerX).append(',').append(r.centerY).append(',')
                    .append(r.width).append(',').append(r.height).append(';')
            }
        }
    }

    val argb = color.toArgb()

    Canvas(modifier = modifier) {
        if (cache.lastPointsSig != pointsSig) {
            cache.rebuildTrack(points, twoNodeMaxOffsetPx, coincidentPx)
            cache.lastPointsSig = pointsSig
        }
        val totalLen = cache.totalLength
        if (totalLen <= 2f || cache.anchorCount < 2) return@Canvas

        if (cache.lastExcludeSig != excludeSig) {
            cache.rebuildExclude(excludeRects)
            cache.lastExcludeSig = excludeSig
        }

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saved = if (cache.hasExcludes && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                native.save().also { native.clipOutPath(cache.excludePath) }
            } else {
                -1
            }

            // 第 1 层：纯扁平主体底线
            cache.basePaint.color = argb
            cache.basePaint.strokeWidth = strokePx
            native.drawPath(cache.basePath, cache.basePaint)

            // 第 2 层：内部连续条形脉冲光波（平端 Cap.BUTT + 平顶渐隐包络，消除圆点接缝）
            val waveLen = (totalLen * 0.34f).coerceIn(strokePx * 4.2f, max(strokePx * 11f, totalLen * 0.48f))
            val halfWave = waveLen * 0.5f
            val travelSpan = totalLen + waveLen
            val centerD = if (reversed) {
                totalLen + halfWave - progress * travelSpan
            } else {
                -halfWave + progress * travelSpan
            }
            drawBarPulseWave(native, cache, totalLen, strokePx, centerD, halfWave)

            // 第 3 层：沿切线缓慢游动的白色半透明 V 形方向箭头（避让所有锚点圆心）
            drawMovingChevrons(
                canvas = native,
                cache = cache,
                totalLen = totalLen,
                strokePx = strokePx,
                centerD = centerD,
                halfWave = halfWave,
                flowProgress = chevronFlowProgress,
                reversed = reversed,
                avoidRadiusPx = chevronAvoidPx
            )

            // 第 4 层：端头涟漪（仅首节点出发时与尾节点抵达时触发，中间锚点不触发）
            drawEndpointRipples(
                canvas = native,
                cache = cache,
                argb = argb,
                strokePx = strokePx,
                anchorRadiusPx = anchorRadiusPx,
                progress = progress,
                reversed = reversed
            )

            if (saved != -1) {
                native.restoreToCount(saved)
            }

            // 第 5 层（可选，独立使用时由覆盖层自绘；地图内嵌时交由同图层的节点组件统一按 zIndex 绘制）
            if (drawAnchorDots) {
                drawAnchorDots(
                    canvas = native,
                    cache = cache,
                    argb = argb,
                    anchorRadiusPx = anchorRadiusPx,
                    anchorRingPx = anchorRingPx
                )
            }
        }
    }
}

/**
 * 绘制连续条形高亮光波：中段为统一透明度的无缝条形主段，头尾各用窄渐隐切片柔和收尾，
 * 全程使用 `Cap.BUTT` 避免圆帽重叠产生圆点感。
 */
private fun drawBarPulseWave(
    canvas: AndroidCanvas,
    cache: DirectedTrackCache,
    totalLen: Float,
    strokePx: Float,
    centerD: Float,
    halfWave: Float
) {
    val startBound = (centerD - halfWave).coerceAtLeast(0f)
    val endBound = (centerD + halfWave).coerceAtMost(totalLen)
    if (endBound - startBound <= 1f) return

    cache.pulsePaint.strokeWidth = strokePx * 0.72f
    val maxAlpha = 104
    val rampLen = halfWave * 0.54f
    val flatStart = (centerD - halfWave + rampLen).coerceIn(0f, totalLen)
    val flatEnd = (centerD + halfWave - rampLen).coerceIn(0f, totalLen)

    // 尾部渐入条（startBound -> flatStart）
    val tailSpan = flatStart - startBound
    if (tailSpan > 0.8f) {
        val steps = 8
        val step = tailSpan / steps
        for (i in 0 until steps) {
            val s = startBound + i * step
            val e = if (i == steps - 1) flatStart else s + step
            val u = ((s + e) * 0.5f - (centerD - halfWave)) / rampLen
            val a = (sin(u.coerceIn(0f, 1f) * (PI * 0.5)) * maxAlpha).toInt().coerceIn(0, maxAlpha)
            if (a <= 2) continue
            cache.subPath.rewind()
            if (cache.pathMeasure.getSegment(s, e, cache.subPath, true)) {
                cache.pulsePaint.alpha = a
                canvas.drawPath(cache.subPath, cache.pulsePaint)
            }
        }
    }

    // 核心连续条形主段（flatStart -> flatEnd，单次连续绘制零接缝）
    if (flatEnd - flatStart > 0.8f) {
        cache.subPath.rewind()
        if (cache.pathMeasure.getSegment(flatStart, flatEnd, cache.subPath, true)) {
            cache.pulsePaint.alpha = maxAlpha
            canvas.drawPath(cache.subPath, cache.pulsePaint)
        }
    }

    // 头部渐出条（flatEnd -> endBound）
    val headSpan = endBound - flatEnd
    if (headSpan > 0.8f) {
        val steps = 8
        val step = headSpan / steps
        for (i in 0 until steps) {
            val s = flatEnd + i * step
            val e = if (i == steps - 1) endBound else s + step
            val u = ((centerD + halfWave) - (s + e) * 0.5f) / rampLen
            val a = (sin(u.coerceIn(0f, 1f) * (PI * 0.5)) * maxAlpha).toInt().coerceIn(0, maxAlpha)
            if (a <= 2) continue
            cache.subPath.rewind()
            if (cache.pathMeasure.getSegment(s, e, cache.subPath, true)) {
                cache.pulsePaint.alpha = a
                canvas.drawPath(cache.subPath, cache.pulsePaint)
            }
        }
    }
}

private fun drawMovingChevrons(
    canvas: AndroidCanvas,
    cache: DirectedTrackCache,
    totalLen: Float,
    strokePx: Float,
    centerD: Float,
    halfWave: Float,
    flowProgress: Float,
    reversed: Boolean,
    avoidRadiusPx: Float
) {
    val spacing = max(strokePx * 3.0f, 38f)
    val margin = strokePx * 0.7f
    val usable = totalLen - margin * 2f
    if (usable <= spacing * 0.35f) return

    val fadeMargin = min(spacing * 0.55f, usable * 0.25f).coerceAtLeast(6f)
    val shift = (if (reversed) (1f - flowProgress) else flowProgress) * spacing
    val avoidSq = avoidRadiusPx * avoidRadiusPx

    // 预构建单个居中 V 形箭头路径（复用对象）
    val arm = strokePx * 0.25f
    cache.chevronPath.rewind()
    cache.chevronPath.moveTo(-arm * 0.65f, -arm)
    cache.chevronPath.lineTo(arm * 0.75f, 0f)
    cache.chevronPath.lineTo(-arm * 0.65f, arm)
    cache.chevronPaint.strokeWidth = (strokePx * 0.145f).coerceAtLeast(2.2f)

    var d = margin + shift
    while (d <= totalLen - margin) {
        if (cache.pathMeasure.getPosTan(d, cache.pos, cache.tan)) {
            val cx = cache.pos[0]
            val cy = cache.pos[1]
            var nearAnchor = false
            for (i in 0 until cache.anchorCount) {
                val dx = cx - cache.anchorX[i]
                val dy = cy - cache.anchorY[i]
                if (dx * dx + dy * dy < avoidSq) {
                    nearAnchor = true
                    break
                }
            }
            if (!nearAnchor) {
                var angleDeg = (atan2(cache.tan[1].toDouble(), cache.tan[0].toDouble()) * 180.0 / PI).toFloat()
                if (reversed) angleDeg += 180f

                val edgeFade = min(
                    ((d - margin) / fadeMargin).coerceIn(0f, 1f),
                    ((totalLen - margin - d) / fadeMargin).coerceIn(0f, 1f)
                )
                val distNorm = if (halfWave > 0f) (abs(d - centerD) / halfWave).coerceIn(0f, 1f) else 1f
                val boost = if (distNorm < 1f) ((1.0 + cos(PI * distNorm)) * 0.5).toFloat() else 0f
                val alpha = (((0.55f + 0.43f * boost) * edgeFade) * 255f).toInt().coerceIn(0, 255)
                if (alpha > 4) {
                    val scale = 1f + 0.26f * boost
                    cache.chevronPaint.alpha = alpha
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(angleDeg)
                    if (scale != 1f) canvas.scale(scale, scale)
                    canvas.drawPath(cache.chevronPath, cache.chevronPaint)
                    canvas.restore()
                }
            }
        }
        d += spacing
    }
}

private fun drawEndpointRipples(
    canvas: AndroidCanvas,
    cache: DirectedTrackCache,
    argb: Int,
    strokePx: Float,
    anchorRadiusPx: Float,
    progress: Float,
    reversed: Boolean
) {
    val count = cache.anchorCount
    if (count < 2) return
    val startIdx = if (reversed) count - 1 else 0
    val endIdx = if (reversed) 0 else count - 1
    val maxExpand = max(strokePx * 1.15f, anchorRadiusPx * 2.1f)
    cache.ripplePaint.color = argb
    cache.ripplePaint.strokeWidth = (strokePx * 0.22f).coerceAtLeast(2.2f)

    // 首节点出发涟漪
    if (progress in 0f..0.42f) {
        val u = (progress / 0.42f).coerceIn(0f, 1f)
        val a = ((1f - u).toDouble().pow(1.45) * 0.56 * 255.0).toInt().coerceIn(0, 255)
        if (a > 4) {
            cache.ripplePaint.alpha = a
            val r = anchorRadiusPx + maxExpand * u
            canvas.drawCircle(cache.anchorX[startIdx], cache.anchorY[startIdx], r, cache.ripplePaint)
        }
    }

    // 尾节点抵达涟漪
    if (progress in 0.58f..1.0f) {
        val u = ((progress - 0.58f) / 0.42f).coerceIn(0f, 1f)
        val a = ((1f - u).toDouble().pow(1.45) * 0.56 * 255.0).toInt().coerceIn(0, 255)
        if (a > 4) {
            cache.ripplePaint.alpha = a
            val r = anchorRadiusPx + maxExpand * u
            canvas.drawCircle(cache.anchorX[endIdx], cache.anchorY[endIdx], r, cache.ripplePaint)
        }
    }
}

private fun drawAnchorDots(
    canvas: AndroidCanvas,
    cache: DirectedTrackCache,
    argb: Int,
    anchorRadiusPx: Float,
    anchorRingPx: Float
) {
    val outerR = anchorRadiusPx + anchorRingPx
    for (i in 0 until cache.anchorCount) {
        val ax = cache.anchorX[i]
        val ay = cache.anchorY[i]
        cache.anchorFillPaint.color = android.graphics.Color.WHITE
        canvas.drawCircle(ax, ay, outerR, cache.anchorFillPaint)
        cache.anchorFillPaint.color = argb
        canvas.drawCircle(ax, ay, anchorRadiusPx, cache.anchorFillPaint)
    }
}

private class DirectedTrackCache {
    val basePath = Path()
    val subPath = Path()
    val chevronPath = Path()
    val excludePath = Path()
    val pathMeasure = PathMeasure()
    val pos = FloatArray(2)
    val tan = FloatArray(2)
    val tempRect = RectF()
    val workX = ArrayList<Float>(16)
    val workY = ArrayList<Float>(16)
    var rawX = FloatArray(16)
    var rawY = FloatArray(16)
    var anchorX = FloatArray(16)
    var anchorY = FloatArray(16)
    var anchorCount: Int = 0

    val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.WHITE
    }
    val chevronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = android.graphics.Color.WHITE
    }
    val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val anchorFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    var lastPointsSig: String = ""
    var lastExcludeSig: String = ""
    var totalLength: Float = 0f
    var hasExcludes: Boolean = false

    fun rebuildTrack(points: List<PointF>, twoNodeMaxOffsetPx: Float, coincidentPx: Float) {
        basePath.rewind()
        val rawN = points.size
        if (rawN > rawX.size) {
            rawX = FloatArray(rawN)
            rawY = FloatArray(rawN)
        }
        for (i in 0 until rawN) {
            rawX[i] = points[i].x
            rawY[i] = points[i].y
        }
        val sliceX = if (rawX.size == rawN) rawX else rawX.copyOf(rawN)
        val sliceY = if (rawY.size == rawN) rawY else rawY.copyOf(rawN)
        collapseCoincidentTrackPoints(sliceX, sliceY, coincidentPx, workX, workY)

        anchorCount = workX.size
        if (anchorCount < 2) {
            pathMeasure.setPath(basePath, false)
            totalLength = 0f
            return
        }
        if (anchorCount > anchorX.size) {
            anchorX = FloatArray(anchorCount)
            anchorY = FloatArray(anchorCount)
        }
        for (i in 0 until anchorCount) {
            anchorX[i] = workX[i]
            anchorY[i] = workY[i]
        }

        basePath.moveTo(anchorX[0], anchorY[0])
        if (anchorCount == 2) {
            val q = computeTwoNodeQuadControl(
                p0x = anchorX[0],
                p0y = anchorY[0],
                p1x = anchorX[1],
                p1y = anchorY[1],
                maxOffsetPx = twoNodeMaxOffsetPx
            )
            basePath.quadTo(q.cx, q.cy, anchorX[1], anchorY[1])
        } else {
            val lastIdx = anchorCount - 1
            for (i in 0 until lastIdx) {
                val i0 = max(0, i - 1)
                val i3 = min(lastIdx, i + 2)
                val seg = computeCatmullRomSegment(
                    p0x = anchorX[i0],
                    p0y = anchorY[i0],
                    p1x = anchorX[i],
                    p1y = anchorY[i],
                    p2x = anchorX[i + 1],
                    p2y = anchorY[i + 1],
                    p3x = anchorX[i3],
                    p3y = anchorY[i3]
                )
                basePath.cubicTo(seg.c1x, seg.c1y, seg.c2x, seg.c2y, seg.p2x, seg.p2y)
            }
        }
        pathMeasure.setPath(basePath, false)
        totalLength = pathMeasure.length
    }

    fun rebuildExclude(rects: List<TrackExcludeRect>) {
        excludePath.rewind()
        hasExcludes = rects.isNotEmpty()
        for (r in rects) {
            val hw = r.width * 0.5f
            val hh = r.height * 0.5f
            tempRect.set(r.centerX - hw, r.centerY - hh, r.centerX + hw, r.centerY + hh)
            excludePath.addRoundRect(tempRect, r.cornerRadius, r.cornerRadius, Path.Direction.CW)
        }
    }
}

/**
 * 多锚点平滑脉冲连线演示：展示「上卡片下锚点」防遮挡结构、Catmull-Rom 样条曲线与端头涟漪动效。
 */
@Composable
fun DirectedTrackDemo(
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0xFF00C46B),
    reversed: Boolean = false
) {
    val density = LocalDensity.current
    val nodeSizeDp = 46.dp
    val nodePx = with(density) { nodeSizeDp.toPx() }
    val stemPx = with(density) { 10.dp.toPx() }
    val anchors = remember {
        listOf(
            PointF(120f, 380f) to "10:12",
            PointF(300f, 260f) to "10:18",
            PointF(490f, 320f) to "10:22",
            PointF(660f, 220f) to "10:28"
        )
    }
    val pts = remember(anchors) { anchors.map { it.first } }
    val excludes = remember(pts, nodePx, stemPx) {
        pts.map { p ->
            TrackExcludeRect(
                centerX = p.x,
                centerY = p.y - stemPx - nodePx * 0.5f,
                width = nodePx,
                height = nodePx,
                cornerRadius = nodePx * 0.22f
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5F7))
    ) {
        DirectedTrackOverlay(
            points = pts,
            color = trackColor,
            strokeWidth = 10.5.dp,
            pulseDurationMillis = 2100,
            reversed = reversed,
            excludeRects = excludes,
            modifier = Modifier.fillMaxSize()
        )
        anchors.forEach { (pt, label) ->
            val half = (nodePx * 0.5f).roundToInt()
            val topY = (pt.y - stemPx - nodePx).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(pt.x.roundToInt() - half, topY) }
                    .size(nodeSizeDp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFBBF24)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF2B313B)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = Color.White, fontSize = AppText.Micro, lineHeight = AppText.MicroLine, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
