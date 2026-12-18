package com.alpher.lumigallery.ui.location

import android.graphics.PointF
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * 缩略图 360° 环绕自适应布局输入节点（坐标与尺寸均为 dp，保证各分辨率下评分权重一致）。
 */
internal data class OrbitNodeInput(
    val id: String,
    val anchorXDp: Float,
    val anchorYDp: Float,
    val cardWidthDp: Float,
    val cardHeightDp: Float,
    val prevCardCenterXDp: Float? = null,
    val prevCardCenterYDp: Float? = null
)

internal data class OrbitPointDp(val x: Float, val y: Float)

internal data class OrbitPlacementDp(
    val id: String,
    val cardCenterXDp: Float,
    val cardCenterYDp: Float,
    val offsetXDp: Float,
    val offsetYDp: Float,
    val angleDeg: Float,
    val score: Float,
    val needsAvoidance: Boolean
)

/**
 * 沿平滑轨迹路径采样约 [sampleCount] 个等距视觉控制点（单位 dp），供 12 方向选位算法检测线段遮挡。
 */
internal fun sampleSmoothTrackPointsDp(
    anchorPtsDp: List<OrbitPointDp>,
    sampleCount: Int = 48
): List<OrbitPointDp> {
    if (anchorPtsDp.size < 2 || sampleCount <= 0) return emptyList()
    val xs = FloatArray(anchorPtsDp.size) { anchorPtsDp[it].x }
    val ys = FloatArray(anchorPtsDp.size) { anchorPtsDp[it].y }
    val cleanX = ArrayList<Float>(anchorPtsDp.size)
    val cleanY = ArrayList<Float>(anchorPtsDp.size)
    collapseCoincidentTrackPoints(xs, ys, coincidentPx = 2f, outX = cleanX, outY = cleanY)
    val n = cleanX.size
    if (n < 2) return emptyList()

    val dense = ArrayList<OrbitPointDp>(sampleCount * 2)
    dense.add(OrbitPointDp(cleanX[0], cleanY[0]))

    if (n == 2) {
        val ctrl = computeTwoNodeQuadControl(cleanX[0], cleanY[0], cleanX[1], cleanY[1], maxOffsetPx = 68f)
        val steps = sampleCount.coerceAtLeast(12)
        for (k in 1..steps) {
            val t = k.toFloat() / steps
            val u = 1f - t
            val bx = u * u * cleanX[0] + 2f * u * t * ctrl.cx + t * t * cleanX[1]
            val by = u * u * cleanY[0] + 2f * u * t * ctrl.cy + t * t * cleanY[1]
            dense.add(OrbitPointDp(bx, by))
        }
    } else {
        val segSteps = max(6, sampleCount / (n - 1) * 2)
        val lastIdx = n - 1
        for (i in 0 until lastIdx) {
            val i0 = max(0, i - 1)
            val i3 = min(lastIdx, i + 2)
            val seg = computeCatmullRomSegment(
                p0x = cleanX[i0],
                p0y = cleanY[i0],
                p1x = cleanX[i],
                p1y = cleanY[i],
                p2x = cleanX[i + 1],
                p2y = cleanY[i + 1],
                p3x = cleanX[i3],
                p3y = cleanY[i3]
            )
            for (k in 1..segSteps) {
                val t = k.toFloat() / segSteps
                val u = 1f - t
                val u2 = u * u
                val t2 = t * t
                val bx = u2 * u * seg.p1x + 3f * u2 * t * seg.c1x + 3f * u * t2 * seg.c2x + t2 * t * seg.p2x
                val by = u2 * u * seg.p1y + 3f * u2 * t * seg.c1y + 3f * u * t2 * seg.c2y + t2 * t * seg.p2y
                dense.add(OrbitPointDp(bx, by))
            }
        }
    }

    if (dense.size <= sampleCount) return dense
    // 按弧长等距重采样至约 sampleCount 个点
    val cumLen = FloatArray(dense.size)
    for (i in 1 until dense.size) {
        val d = hypot(
            (dense[i].x - dense[i - 1].x).toDouble(),
            (dense[i].y - dense[i - 1].y).toDouble()
        ).toFloat()
        cumLen[i] = cumLen[i - 1] + d
    }
    val total = cumLen.last()
    if (total <= 1e-3f) return listOf(dense.first(), dense.last())

    val out = ArrayList<OrbitPointDp>(sampleCount)
    var ptr = 0
    for (i in 0 until sampleCount) {
        val target = total * (i.toFloat() / (sampleCount - 1).coerceAtLeast(1))
        while (ptr + 1 < cumLen.lastIndex && cumLen[ptr + 1] < target) ptr++
        val segSpan = cumLen[ptr + 1] - cumLen[ptr]
        val f = if (segSpan > 1e-4f) ((target - cumLen[ptr]) / segSpan).coerceIn(0f, 1f) else 0f
        val a = dense[ptr]
        val b = dense[ptr + 1]
        out.add(OrbitPointDp(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f))
    }
    return out
}

private data class OrbitRectDp(val left: Float, val top: Float, val right: Float, val bottom: Float)

private fun overlapArea(a: OrbitRectDp, b: OrbitRectDp): Float {
    val w = min(a.right, b.right) - max(a.left, b.left)
    if (w <= 0f) return 0f
    val h = min(a.bottom, b.bottom) - max(a.top, b.top)
    if (h <= 0f) return 0f
    return w * h
}

/**
 * 缩略图 360° 环绕空间评分选位算法（无屏幕边缘避障）：
 *
 * 先评估无避让静止位（锚点位于时间胶囊正下方，即 `offset = (0, -cardHeight / 2)`）
 * 是否会碰到其他缩略图（或其锚点）或悬浮定位针；
 * 若均未碰撞（`needsAvoidance = false`），则锚点保持在时间胶囊正下方且不显示锚点与连线；
 * 若发生碰撞需要避让（`needsAvoidance = true`），则从正上方 `-90°` 起顺时针评估 12 个轨道方位并避开脉冲线段，选出最优安全位。
 */
internal fun solveOrbitPlacementsDp(
    nodes: List<OrbitNodeInput>,
    trackSamplesDp: List<OrbitPointDp>,
    pinCenterDp: OrbitPointDp?,
    strokeWidthDp: Float = 10.5f,
    orbitRxDp: Float = 46f,
    orbitRyDp: Float = 50f
): List<OrbitPlacementDp> {
    if (nodes.isEmpty()) return emptyList()

    val pinBodyRect = pinCenterDp?.let { p ->
        OrbitRectDp(
            left = p.x - 19f,
            top = p.y - 46f,
            right = p.x + 19f,
            bottom = p.y + 8f
        )
    }
    val trackExpand = strokeWidthDp * 0.5f + 8f
    val placedRects = ArrayList<OrbitRectDp>(nodes.size)
    val results = ArrayList<OrbitPlacementDp>(nodes.size)

    fun elementCollisionPenalty(
        nodeIndex: Int,
        cx: Float,
        cy: Float,
        rect: OrbitRectDp
    ): Float {
        var score = 0f

        // 1. 撞上定位针主体与中心排斥区（< 42dp）
        if (pinCenterDp != null && pinBodyRect != null) {
            val pinArea = overlapArea(rect, pinBodyRect)
            if (pinArea > 0f) {
                score += 900f + pinArea * 2.5f
            }
            val dPin = hypot((cx - pinCenterDp.x).toDouble(), (cy - pinCenterDp.y).toDouble()).toFloat()
            if (dPin < 42f) {
                score += (42f - dPin) * 18f
            }
        }

        // 2. 避让其他节点锚点（外扩 10dp）与已放置缩略图卡片
        for (j in nodes.indices) {
            if (j == nodeIndex) continue
            val other = nodes[j]
            val anchorBox = OrbitRectDp(
                left = other.anchorXDp - 10f,
                top = other.anchorYDp - 10f,
                right = other.anchorXDp + 10f,
                bottom = other.anchorYDp + 10f
            )
            if (overlapArea(rect, anchorBox) > 0f) {
                score += 420f
            }
        }
        for (placed in placedRects) {
            val area = overlapArea(rect, placed)
            if (area > 0f) {
                score += 600f + area * 2f
            }
        }

        return score
    }

    fun trackCollisionPenalty(
        node: OrbitNodeInput,
        cx: Float,
        cy: Float,
        rect: OrbitRectDp
    ): Float {
        if (trackSamplesDp.isEmpty()) return 0f
        var score = 0f
        val exL = rect.left - trackExpand
        val exT = rect.top - trackExpand
        val exR = rect.right + trackExpand
        val exB = rect.bottom + trackExpand
        for (s in trackSamplesDp) {
            val dSelf = hypot((s.x - node.anchorXDp).toDouble(), (s.y - node.anchorYDp).toDouble()).toFloat()
            if (dSelf < 18f) continue
            if (s.x in exL..exR && s.y in exT..exB) {
                val dCenter = hypot((s.x - cx).toDouble(), (s.y - cy).toDouble()).toFloat()
                score += 180f + max(0f, 45f - dCenter) * 4f
            }
        }
        return score
    }

    for (i in nodes.indices) {
        val node = nodes[i]
        val halfW = node.cardWidthDp * 0.5f
        val halfH = node.cardHeightDp * 0.5f

        // 候选 0：无避让静止位 —— 锚点位于时间胶囊正下方（cardCenterY = anchorY - halfH）
        val restOx = 0f
        val restOy = -halfH
        val restCx = node.anchorXDp
        val restCy = node.anchorYDp + restOy
        val restRect = OrbitRectDp(
            restCx - halfW,
            restCy - halfH,
            restCx + halfW,
            restCy + halfH
        )
        val restElementCollision = elementCollisionPenalty(i, restCx, restCy, restRect)
        var bestScore = restElementCollision - 6f
        var bestCx = restCx
        var bestCy = restCy
        var bestOx = restOx
        var bestOy = restOy
        var bestAngleDeg = 0f
        var bestNeedsAvoidance = false

        // 仅当静止位确实碰到其他缩略图（或其锚点）或定位针时，才进入 12 方向环绕避让并显示锚点连线
        if (restElementCollision > 0f) {
            bestScore = restElementCollision + trackCollisionPenalty(node, restCx, restCy, restRect) - 6f
            for (step in 0 until 12) {
                val angleDeg = -90f + step * 30f
                val rad = angleDeg * PI / 180.0
                val ox = (orbitRxDp * cos(rad)).toFloat()
                val oy = (orbitRyDp * sin(rad)).toFloat()
                val cx = node.anchorXDp + ox
                val cy = node.anchorYDp + oy
                val rect = OrbitRectDp(cx - halfW, cy - halfH, cx + halfW, cy + halfH)

                var score = elementCollisionPenalty(i, cx, cy, rect) +
                    trackCollisionPenalty(node, cx, cy, rect)
                // 上半球微偏好与防抖滞回成本
                score += (1f + sin(rad).toFloat()) * 8f
                val prevX = node.prevCardCenterXDp
                val prevY = node.prevCardCenterYDp
                if (prevX != null && prevY != null) {
                    val move = hypot((cx - prevX).toDouble(), (cy - prevY).toDouble()).toFloat()
                    score += move * 0.35f
                }

                if (score < bestScore) {
                    bestScore = score
                    bestCx = cx
                    bestCy = cy
                    bestOx = ox
                    bestOy = oy
                    bestAngleDeg = angleDeg
                    bestNeedsAvoidance = true
                }
            }
        }

        placedRects.add(OrbitRectDp(bestCx - halfW, bestCy - halfH, bestCx + halfW, bestCy + halfH))
        results.add(
            OrbitPlacementDp(
                id = node.id,
                cardCenterXDp = bestCx,
                cardCenterYDp = bestCy,
                offsetXDp = bestOx,
                offsetYDp = bestOy,
                angleDeg = bestAngleDeg,
                score = bestScore,
                needsAvoidance = bestNeedsAvoidance
            )
        )
    }

    return results
}

internal fun pointFToOrbitDp(pt: PointF, density: Float): OrbitPointDp =
    OrbitPointDp(pt.x / density, pt.y / density)
