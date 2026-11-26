package com.alpher.phototime.ui.location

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
import androidx.compose.ui.unit.sp
import com.amap.api.maps.Projection
import com.amap.api.maps.model.LatLng
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 覆盖层节点避让区域（屏幕像素坐标），用于将缩略图节点从连线覆盖层上挖空，
 * 使连线视觉上自然穿行于节点边缘之间而不遮盖照片。
 */
@Immutable
data class TrackExcludeRect(
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val cornerRadius: Float
)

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
 * 极简扁平风格、带条形脉冲光波与缓慢流动切线方向箭头的有向轨迹连线覆盖层。
 *
 * 三层纯扁平绘制（无外描边、无阴影）：
 * 1. 主体底线层：纯色圆头圆角粗线（默认高德绿 `#00C46B`）；
 * 2. 内部条形脉冲层：基于 `PathMeasure.getSegment` + 平顶矩形渐变包络绘制连续条形光波（无圆点接缝）；
 * 3. 切线方向箭头层：基于 `PathMeasure.getPosTan` 精确对齐切线缓慢向前游动，脉冲扫过时同步提亮并轻微放大回弹。
 */
@Composable
fun DirectedTrackOverlay(
    points: List<PointF>,
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF00C46B),
    strokeWidth: Dp = 11.dp,
    pulseDurationMillis: Int = 2100,
    reversed: Boolean = false,
    cornerRadius: Dp = 18.dp,
    excludeRects: List<TrackExcludeRect> = emptyList()
) {
    if (points.size < 2) return

    val density = LocalDensity.current
    val strokePx = with(density) { strokeWidth.toPx() }.coerceAtLeast(4f)
    val cornerPx = with(density) { cornerRadius.toPx() }.coerceAtLeast(0f)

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

    val pointsSig = remember(points, cornerPx) {
        buildString(points.size * 16) {
            append(cornerPx).append(':')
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
            cache.rebuildTrack(points, cornerPx)
            cache.lastPointsSig = pointsSig
        }
        val totalLen = cache.totalLength
        if (totalLen <= 2f) return@Canvas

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

            // 第 2 层：内部连续条形脉冲光波（平端 Cap.BUTT + 平顶渐变包络，消除圆点接缝）
            val waveLen = (totalLen * 0.34f).coerceIn(strokePx * 4.2f, max(strokePx * 11f, totalLen * 0.48f))
            val halfWave = waveLen * 0.5f
            val travelSpan = totalLen + waveLen
            val centerD = if (reversed) {
                totalLen + halfWave - progress * travelSpan
            } else {
                -halfWave + progress * travelSpan
            }
            drawBarPulseWave(native, cache, totalLen, strokePx, centerD, halfWave)

            // 第 3 层：沿切线缓慢游动的白色半透明 V 形方向箭头 + 脉冲共振高亮
            drawMovingChevrons(
                canvas = native,
                cache = cache,
                totalLen = totalLen,
                strokePx = strokePx,
                centerD = centerD,
                halfWave = halfWave,
                flowProgress = chevronFlowProgress,
                reversed = reversed
            )

            if (saved != -1) {
                native.restoreToCount(saved)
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
    reversed: Boolean
) {
    val spacing = max(strokePx * 3.0f, 38f)
    val margin = strokePx * 0.7f
    val usable = totalLen - margin * 2f
    if (usable <= spacing * 0.35f) return

    val fadeMargin = min(spacing * 0.55f, usable * 0.25f).coerceAtLeast(6f)
    val shift = (if (reversed) (1f - flowProgress) else flowProgress) * spacing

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
                canvas.translate(cache.pos[0], cache.pos[1])
                canvas.rotate(angleDeg)
                if (scale != 1f) canvas.scale(scale, scale)
                canvas.drawPath(cache.chevronPath, cache.chevronPaint)
                canvas.restore()
            }
        }
        d += spacing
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

    var lastPointsSig: String = ""
    var lastExcludeSig: String = ""
    var totalLength: Float = 0f
    var hasExcludes: Boolean = false

    fun rebuildTrack(points: List<PointF>, cornerRadiusPx: Float) {
        basePath.rewind()
        if (points.size < 2) {
            pathMeasure.setPath(basePath, false)
            totalLength = 0f
            return
        }
        basePath.moveTo(points[0].x, points[0].y)
        if (points.size == 2 || cornerRadiusPx <= 0f) {
            for (i in 1 until points.size) {
                basePath.lineTo(points[i].x, points[i].y)
            }
        } else {
            // 拐角使用二次贝塞尔平滑圆角过渡
            for (i in 1 until points.lastIndex) {
                val prev = points[i - 1]
                val cur = points[i]
                val next = points[i + 1]
                val d1 = hypot((cur.x - prev.x).toDouble(), (cur.y - prev.y).toDouble()).toFloat()
                val d2 = hypot((next.x - cur.x).toDouble(), (next.y - cur.y).toDouble()).toFloat()
                val r = min(cornerRadiusPx, min(d1, d2) * 0.42f)
                if (r > 1f && d1 > 0f && d2 > 0f) {
                    val inX = cur.x - (cur.x - prev.x) * (r / d1)
                    val inY = cur.y - (cur.y - prev.y) * (r / d1)
                    val outX = cur.x + (next.x - cur.x) * (r / d2)
                    val outY = cur.y + (next.y - cur.y) * (r / d2)
                    basePath.lineTo(inX, inY)
                    basePath.quadTo(cur.x, cur.y, outX, outY)
                } else {
                    basePath.lineTo(cur.x, cur.y)
                }
            }
            val last = points.last()
            basePath.lineTo(last.x, last.y)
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
 * 最小可用演示示例：展示两个模拟照片气泡节点与中间的有向脉冲连线。
 */
@Composable
fun DirectedTrackDemo(
    modifier: Modifier = Modifier,
    trackColor: Color = Color(0xFF00C46B),
    reversed: Boolean = false
) {
    val density = LocalDensity.current
    val nodeSizeDp = 48.dp
    val nodePx = with(density) { nodeSizeDp.toPx() }
    val pA = remember { PointF(140f, 340f) }
    val pMid = remember { PointF(360f, 220f) }
    val pB = remember { PointF(620f, 300f) }
    val excludes = remember(nodePx) {
        listOf(
            TrackExcludeRect(pA.x, pA.y, nodePx, nodePx, nodePx * 0.22f),
            TrackExcludeRect(pB.x, pB.y, nodePx, nodePx, nodePx * 0.22f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5F7))
    ) {
        DirectedTrackOverlay(
            points = remember { listOf(pA, pMid, pB) },
            color = trackColor,
            strokeWidth = 11.dp,
            pulseDurationMillis = 2100,
            reversed = reversed,
            excludeRects = excludes,
            modifier = Modifier.fillMaxSize()
        )
        listOf(pA to "10:12", pB to "10:28").forEach { (pt, label) ->
            val half = (nodePx * 0.5f).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(pt.x.roundToInt() - half, pt.y.roundToInt() - half) }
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
                    Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
