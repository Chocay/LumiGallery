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
 * 覆盖层节点避让区域（屏幕像素坐标），用于将缩略图节点或定位针从连线覆盖层上挖空，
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
 * 极简扁平风格、带内部脉冲光波与沿切线方向箭头的有向轨迹连线覆盖层。
 *
 * 三层纯扁平绘制（无外描边、无阴影）：
 * 1. 主体底线层：纯色圆头圆角粗线（默认高德绿 `#00C46B`）；
 * 2. 内部脉冲光波层：基于 `PathMeasure.getSegment` 分段渐显，形成头尾自然衰减的流动高光；
 * 3. 切线方向箭头层：基于 `PathMeasure.getPosTan` 精确对齐切线，随脉冲扫过同步提亮与微弱放大回弹。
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

    val transition = rememberInfiniteTransition(label = "directed_track_pulse")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = pulseDurationMillis.coerceIn(600, 6000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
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

            // 第 2 层：内部脉冲光波（按正弦包络分成多段平滑渐变，绕过弯道时不截断）
            val waveLen = (totalLen * 0.30f).coerceIn(strokePx * 3.5f, max(strokePx * 10f, totalLen * 0.45f))
            val halfWave = waveLen * 0.5f
            val travelSpan = totalLen + waveLen
            val centerD = if (reversed) {
                totalLen + halfWave - progress * travelSpan
            } else {
                -halfWave + progress * travelSpan
            }
            drawPulseWave(native, cache, totalLen, strokePx, centerD, halfWave)

            // 第 3 层：沿切线排列的白色半透明 V 形方向箭头 + 脉冲共振高亮
            drawDirectionChevrons(native, cache, totalLen, strokePx, centerD, halfWave, reversed)

            if (saved != -1) {
                native.restoreToCount(saved)
            }
        }
    }
}

private fun drawPulseWave(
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

    val slices = 10
    val step = (endBound - startBound) / slices
    cache.pulsePaint.strokeWidth = strokePx * 0.76f
    for (i in 0 until slices) {
        val s = startBound + i * step
        val e = if (i == slices - 1) endBound else s + step + 0.8f
        val mid = (s + e) * 0.5f
        val normDist = (abs(mid - centerD) / halfWave).coerceIn(0f, 1f)
        // 余弦平方钟形包络：两端自然渐隐到 0，中心柔和提亮
        val envelope = (1.0 + cos(PI * normDist)) * 0.5
        val alpha = (envelope * envelope * 112.0).toInt().coerceIn(0, 255)
        if (alpha <= 2) continue
        cache.subPath.rewind()
        if (cache.pathMeasure.getSegment(s, e, cache.subPath, true)) {
            cache.pulsePaint.alpha = alpha
            canvas.drawPath(cache.subPath, cache.pulsePaint)
        }
    }
}

private fun drawDirectionChevrons(
    canvas: AndroidCanvas,
    cache: DirectedTrackCache,
    totalLen: Float,
    strokePx: Float,
    centerD: Float,
    halfWave: Float,
    reversed: Boolean
) {
    val spacing = max(strokePx * 2.75f, 34f)
    val margin = strokePx * 0.85f
    val usable = totalLen - margin * 2f
    if (usable <= spacing * 0.35f) return

    val count = max(1, (usable / spacing).roundToInt())
    val step = usable / (count + 1)

    // 预构建单个居中 V 形箭头路径（尺寸随 strokePx 归一化，复用对象）
    val arm = strokePx * 0.25f
    cache.chevronPath.rewind()
    cache.chevronPath.moveTo(-arm * 0.65f, -arm)
    cache.chevronPath.lineTo(arm * 0.75f, 0f)
    cache.chevronPath.lineTo(-arm * 0.65f, arm)
    cache.chevronPaint.strokeWidth = (strokePx * 0.145f).coerceAtLeast(2.2f)

    for (i in 1..count) {
        val d = margin + i * step
        if (!cache.pathMeasure.getPosTan(d, cache.pos, cache.tan)) continue
        var angleDeg = (atan2(cache.tan[1].toDouble(), cache.tan[0].toDouble()) * 180.0 / PI).toFloat()
        if (reversed) angleDeg += 180f

        val distNorm = if (halfWave > 0f) (abs(d - centerD) / halfWave).coerceIn(0f, 1f) else 1f
        val boost = if (distNorm < 1f) ((1.0 + cos(PI * distNorm)) * 0.5).toFloat() else 0f
        val alpha = ((0.55f + 0.43f * boost) * 255f).toInt().coerceIn(0, 255)
        val scale = 1f + 0.28f * boost

        cache.chevronPaint.alpha = alpha
        canvas.save()
        canvas.translate(cache.pos[0], cache.pos[1])
        canvas.rotate(angleDeg)
        if (scale != 1f) canvas.scale(scale, scale)
        canvas.drawPath(cache.chevronPath, cache.chevronPaint)
        canvas.restore()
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
        strokeCap = Paint.Cap.ROUND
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
