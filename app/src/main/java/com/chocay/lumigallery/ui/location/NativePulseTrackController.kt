package com.chocay.lumigallery.ui.location

import androidx.compose.runtime.withFrameNanos
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import com.amap.api.maps.AMap
import com.amap.api.maps.model.Circle
import com.amap.api.maps.model.CircleOptions
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 按累计弧长（米）从平滑轨迹顶点中截取子段 [startM, endM]，并在起止边界做线性插值以保证光波平滑滑动。
 */
internal fun sliceSmoothTrackByMeters(
    pts: List<LatLng>,
    cumMeters: DoubleArray,
    startM: Double,
    endM: Double,
    out: MutableList<LatLng>
) {
    out.clear()
    if (pts.size < 2 || cumMeters.size != pts.size) return
    val totalM = cumMeters.last()
    if (totalM <= 0.5) return
    val s = startM.coerceIn(0.0, totalM)
    val e = endM.coerceIn(0.0, totalM)
    if (e - s <= 0.3) return

    out.add(interpolateTrackLatLngAt(pts, cumMeters, s))
    for (i in 1 until pts.lastIndex) {
        val m = cumMeters[i]
        if (m > s + 0.05 && m < e - 0.05) {
            out.add(pts[i])
        }
    }
    out.add(interpolateTrackLatLngAt(pts, cumMeters, e))
}

internal fun interpolateTrackLatLngAt(
    pts: List<LatLng>,
    cumMeters: DoubleArray,
    targetM: Double
): LatLng {
    if (targetM <= cumMeters[0]) return pts[0]
    val lastIdx = pts.lastIndex
    if (targetM >= cumMeters[lastIdx]) return pts[lastIdx]
    var lo = 0
    var hi = lastIdx - 1
    while (lo < hi) {
        val mid = (lo + hi + 1) ushr 1
        if (cumMeters[mid] <= targetM) lo = mid else hi = mid - 1
    }
    val m0 = cumMeters[lo]
    val m1 = cumMeters[lo + 1]
    val span = m1 - m0
    val frac = if (span > 1e-6) ((targetM - m0) / span).coerceIn(0.0, 1.0) else 0.0
    val a = pts[lo]
    val b = pts[lo + 1]
    return LatLng(
        a.latitude + (b.latitude - a.latitude) * frac,
        a.longitude + (b.longitude - a.longitude) * frac
    )
}

/**
 * 计算平滑路径在 [targetM] 处的经纬点与保角局部切线单位向量 `(tx, ty)`（x=东向米, y=北向米）。
 */
internal fun sampleLatLngAndTangentAtMeters(
    pts: List<LatLng>,
    cumMeters: DoubleArray,
    cosLat: Double,
    targetM: Double,
    outPosTan: DoubleArray
) {
    val lastIdx = pts.lastIndex
    var seg = 0
    val clamped = targetM.coerceIn(0.0, cumMeters[lastIdx])
    while (seg + 1 < lastIdx && cumMeters[seg + 1] < clamped) seg++
    val m0 = cumMeters[seg]
    val m1 = cumMeters[seg + 1]
    val span = m1 - m0
    val frac = if (span > 1e-6) ((clamped - m0) / span).coerceIn(0.0, 1.0) else 0.0
    val a = pts[seg]
    val b = pts[seg + 1]
    outPosTan[0] = a.latitude + (b.latitude - a.latitude) * frac
    outPosTan[1] = a.longitude + (b.longitude - a.longitude) * frac

    // 局部切线（东向 dxM, 北向 dyM）
    val dx = (b.longitude - a.longitude) * cosLat * 111_320.0
    val dy = (b.latitude - a.latitude) * 111_320.0
    val len = hypot(dx, dy)
    if (len > 1e-4) {
        outPosTan[2] = dx / len
        outPosTan[3] = dy / len
    } else {
        outPosTan[2] = 1.0
        outPosTan[3] = 0.0
    }
}

/**
 * 构造单个沿切线朝前 (`tx, ty`) 的 3 点 V 形箭头经纬折线 `[左翼, 箭头尖端, 右翼]`。
 */
internal fun buildChevronTriangleLatLngs(
    centerLat: Double,
    centerLon: Double,
    tx: Double,
    ty: Double,
    armMeters: Double,
    cosLat: Double,
    out: MutableList<LatLng>
) {
    out.clear()
    val nx = -ty
    val ny = tx
    val latScale = 1.0 / 111_320.0
    val lonScale = latScale / cosLat.coerceAtLeast(0.15)

    val tipE = tx * armMeters * 0.75
    val tipN = ty * armMeters * 0.75
    val backE = -tx * armMeters * 0.65
    val backN = -ty * armMeters * 0.65

    out.add(LatLng(centerLat + (backN - ny * armMeters) * latScale, centerLon + (backE - nx * armMeters) * lonScale))
    out.add(LatLng(centerLat + tipN * latScale, centerLon + tipE * lonScale))
    out.add(LatLng(centerLat + (backN + ny * armMeters) * latScale, centerLon + (backE + nx * armMeters) * lonScale))
}

/**
 * 将「3 层极简扁平脉冲有向线段」直接绘制在高德 GL 图层中（`zIndex = 0.28..0.48 < mapTextZIndex`）：
 * 确保轨迹位于基础路网之上、地图地名（POI/路名标注）之下，不遮挡地图文字，同时保持条形脉冲光波、
 * 切线游动箭头与首尾端头涟漪的 60fps 流畅动效。
 */
internal class NativePulseTrackController {
    private var basePoly: Polyline? = null
    private var pulseOuterPoly: Polyline? = null
    private var pulseMidPoly: Polyline? = null
    private var pulseCorePoly: Polyline? = null
    private val chevronPolys = ArrayList<Polyline>(MAX_CHEVRONS)
    private var startRippleCircle: Circle? = null
    private var endRippleCircle: Circle? = null

    private var smoothPts: List<LatLng> = emptyList()
    private var rawAnchors: List<LatLng> = emptyList()
    private var cumMeters = DoubleArray(0)
    private var totalMeters = 0.0
    private var cosLat = 1.0
    private var trackColorArgb: Int = 0xFF00C46B.toInt()
    private var strokePx: Float = 24f
    private var anchorRadiusPx: Float = 14f
    private var avoidExtraPx: Float = 16f

    private var lastGeomSig: String = ""
    private var animJob: Job? = null

    private val outerBuf = ArrayList<LatLng>(40)
    private val midBuf = ArrayList<LatLng>(32)
    private val coreBuf = ArrayList<LatLng>(24)
    private val triBuf = ArrayList<LatLng>(3)
    private val posTanBuf = DoubleArray(4)

    fun update(
        map: AMap,
        scope: CoroutineScope,
        anchors: List<LatLng>,
        colorArgb: Int,
        strokeWidthPx: Float,
        anchorDotRadiusPx: Float,
        chevronAvoidExtraPx: Float,
        isMapAlive: () -> Boolean
    ) {
        if (anchors.size < 2) {
            clear()
            return
        }
        strokePx = strokeWidthPx.coerceAtLeast(4f)
        anchorRadiusPx = anchorDotRadiusPx.coerceAtLeast(3f)
        avoidExtraPx = chevronAvoidExtraPx
        trackColorArgb = colorArgb

        val sig = buildString(anchors.size * 24 + 16) {
            append(colorArgb).append('|')
            for (p in anchors) {
                append((p.latitude * 1e6).toLong()).append(',').append((p.longitude * 1e6).toLong()).append(';')
            }
        }
        if (sig != lastGeomSig) {
            lastGeomSig = sig
            rawAnchors = ArrayList(anchors)
            val weights = List(anchors.size - 1) { i ->
                Geo.distanceMeters(
                    GeoPoint(anchors[i].latitude, anchors[i].longitude),
                    GeoPoint(anchors[i + 1].latitude, anchors[i + 1].longitude)
                ).coerceAtLeast(1.0)
            }
            val subSteps = when {
                anchors.size <= 2 -> 28
                anchors.size <= 6 -> 18
                else -> 12
            }
            val (pts, _) = smoothTrailRun(anchors, weights, subdivisionsPerLeg = subSteps)
            smoothPts = pts
            val cum = DoubleArray(pts.size)
            var acc = 0.0
            for (i in 1 until pts.size) {
                acc += Geo.distanceMeters(
                    GeoPoint(pts[i - 1].latitude, pts[i - 1].longitude),
                    GeoPoint(pts[i].latitude, pts[i].longitude)
                )
                cum[i] = acc
            }
            cumMeters = cum
            totalMeters = acc
            val avgLat = pts.sumOf { it.latitude } / pts.size.coerceAtLeast(1)
            cosLat = cos(Math.toRadians(avgLat)).coerceAtLeast(0.15)

            runCatching {
                val base = basePoly
                if (base == null) {
                    basePoly = map.addPolyline(
                        PolylineOptions()
                            .addAll(pts)
                            .color(colorArgb)
                            .width(strokePx)
                            .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                            .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                            .zIndex(0.28f)
                    )
                } else {
                    base.points = ArrayList(pts)
                    base.color = colorArgb
                    base.width = strokePx
                    base.isVisible = true
                }
            }
        } else {
            runCatching {
                basePoly?.let {
                    if (abs(it.width - strokePx) > 0.4f) it.width = strokePx
                    if (it.color != colorArgb) it.color = colorArgb
                    if (!it.isVisible) it.isVisible = true
                }
            }
        }

        ensureAnimationOverlays(map)
        ensureAnimLoop(map, scope, isMapAlive)
    }

    private fun ensureAnimationOverlays(map: AMap) {
        if (pulseOuterPoly == null) {
            pulseOuterPoly = runCatching {
                map.addPolyline(
                    PolylineOptions()
                        .addAll(smoothPts.take(2))
                        .color(0x32FFFFFF)
                        .width(strokePx * 0.72f)
                        .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                        .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                        .visible(false)
                        .zIndex(0.36f)
                )
            }.getOrNull()
        }
        if (pulseMidPoly == null) {
            pulseMidPoly = runCatching {
                map.addPolyline(
                    PolylineOptions()
                        .addAll(smoothPts.take(2))
                        .color(0x3AFFFFFF)
                        .width(strokePx * 0.72f)
                        .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                        .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                        .visible(false)
                        .zIndex(0.38f)
                )
            }.getOrNull()
        }
        if (pulseCorePoly == null) {
            pulseCorePoly = runCatching {
                map.addPolyline(
                    PolylineOptions()
                        .addAll(smoothPts.take(2))
                        .color(0x46FFFFFF)
                        .width(strokePx * 0.72f)
                        .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                        .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                        .visible(false)
                        .zIndex(0.40f)
                )
            }.getOrNull()
        }
        if (chevronPolys.isEmpty()) {
            val seedPts = smoothPts.take(2)
            for (i in 0 until MAX_CHEVRONS) {
                runCatching {
                    map.addPolyline(
                        PolylineOptions()
                            .addAll(seedPts)
                            .color(0x99FFFFFF.toInt())
                            .width((strokePx * 0.145f).coerceAtLeast(2.4f))
                            .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                            .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                            .visible(false)
                            .zIndex(0.44f)
                    )
                }.getOrNull()?.let { chevronPolys.add(it) }
            }
        }
        if (startRippleCircle == null && smoothPts.size >= 2) {
            startRippleCircle = runCatching {
                map.addCircle(
                    CircleOptions()
                        .center(smoothPts.first())
                        .radius(1.0)
                        .strokeColor(trackColorArgb)
                        .strokeWidth(2.4f)
                        .fillColor(0)
                        .visible(false)
                        .zIndex(0.48f)
                )
            }.getOrNull()
        }
        if (endRippleCircle == null && smoothPts.size >= 2) {
            endRippleCircle = runCatching {
                map.addCircle(
                    CircleOptions()
                        .center(smoothPts.last())
                        .radius(1.0)
                        .strokeColor(trackColorArgb)
                        .strokeWidth(2.4f)
                        .fillColor(0)
                        .visible(false)
                        .zIndex(0.48f)
                )
            }.getOrNull()
        }
    }

    private fun ensureAnimLoop(map: AMap, scope: CoroutineScope, isMapAlive: () -> Boolean) {
        if (animJob?.isActive == true) return
        animJob = scope.launch {
            var startNs = 0L
            val pulseDurNs = 2_100_000_000.0
            val flowDurNs = 3_360_000_000.0
            while (true) {
                var keepGoing = true
                withFrameNanos { now ->
                    if (!isMapAlive() || smoothPts.size < 2 || totalMeters <= 0.5) {
                        keepGoing = false
                        return@withFrameNanos
                    }
                    if (startNs == 0L) startNs = now
                    val elapsedNs = (now - startNs).toDouble()
                    val pulseProgress = ((elapsedNs % pulseDurNs) / pulseDurNs).toFloat()
                    val flowProgress = ((elapsedNs % flowDurNs) / flowDurNs).toFloat()

                    val scalePerPx = runCatching { map.scalePerPixel }.getOrNull()
                        ?.toDouble()?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
                    val sPx = strokePx
                    val aPx = anchorRadiusPx

                    // 1. 连续条形脉冲光波（三层渐变叠加）
                    val strokeMeters = sPx * scalePerPx
                    val waveLenM = (totalMeters * 0.34).coerceIn(
                        strokeMeters * 4.2,
                        maxOf(strokeMeters * 11.0, totalMeters * 0.48)
                    )
                    val halfWaveM = waveLenM * 0.5
                    val centerM = -halfWaveM + pulseProgress * (totalMeters + waveLenM)
                    val pulseW = sPx * 0.72f

                    updatePulseLayer(pulseOuterPoly, centerM - halfWaveM, centerM + halfWaveM, pulseW, outerBuf)
                    updatePulseLayer(pulseMidPoly, centerM - halfWaveM * 0.65, centerM + halfWaveM * 0.65, pulseW, midBuf)
                    updatePulseLayer(pulseCorePoly, centerM - halfWaveM * 0.32, centerM + halfWaveM * 0.32, pulseW, coreBuf)

                    // 2. 切线游动 V 形方向箭头（自动避让各节点锚点周围）
                    val totalScreenPx = totalMeters / scalePerPx
                    val spacingPx = maxOf(sPx * 3.0f, 38f).toDouble()
                    val marginPx = (sPx * 0.7f).toDouble()
                    val usablePx = totalScreenPx - marginPx * 2.0
                    var usedChevrons = 0
                    if (usablePx > spacingPx * 0.35 && chevronPolys.isNotEmpty()) {
                        val stepPx = maxOf(spacingPx, usablePx / (chevronPolys.size - 1).coerceAtLeast(1))
                        val fadeMarginPx = minOf(stepPx * 0.55, usablePx * 0.25).coerceAtLeast(6.0)
                        val shiftPx = flowProgress * stepPx
                        val avoidMeters = (aPx + avoidExtraPx) * scalePerPx
                        val chevW = (sPx * 0.145f).coerceAtLeast(2.4f)

                        var dPx = marginPx + shiftPx
                        while (dPx <= totalScreenPx - marginPx && usedChevrons < chevronPolys.size) {
                            val dM = dPx * scalePerPx
                            sampleLatLngAndTangentAtMeters(smoothPts, cumMeters, cosLat, dM, posTanBuf)
                            val cLat = posTanBuf[0]
                            val cLon = posTanBuf[1]
                            val cPt = GeoPoint(cLat, cLon)
                            var nearAnchor = false
                            for (i in rawAnchors.indices) {
                                val aPt = rawAnchors[i]
                                if (Geo.distanceMeters(cPt, GeoPoint(aPt.latitude, aPt.longitude)) < avoidMeters) {
                                    nearAnchor = true
                                    break
                                }
                            }
                            if (!nearAnchor) {
                                val edgeFade = minOf(
                                    ((dPx - marginPx) / fadeMarginPx).coerceIn(0.0, 1.0),
                                    ((totalScreenPx - marginPx - dPx) / fadeMarginPx).coerceIn(0.0, 1.0)
                                ).toFloat()
                                val distNorm = if (halfWaveM > 0.0) {
                                    (abs(dM - centerM) / halfWaveM).coerceIn(0.0, 1.0)
                                } else 1.0
                                val boost = if (distNorm < 1.0) ((1.0 + cos(PI * distNorm)) * 0.5).toFloat() else 0f
                                val alpha = (((0.55f + 0.43f * boost) * edgeFade) * 255f).toInt().coerceIn(0, 255)
                                if (alpha > 8) {
                                    val armScale = 1f + 0.24f * boost
                                    val armM = (sPx * 0.25f * armScale) * scalePerPx
                                    buildChevronTriangleLatLngs(
                                        cLat, cLon, posTanBuf[2], posTanBuf[3], armM, cosLat, triBuf
                                    )
                                    val cp = chevronPolys[usedChevrons++]
                                    runCatching {
                                        cp.points = ArrayList(triBuf)
                                        cp.width = chevW
                                        cp.color = (alpha shl 24) or 0x00FFFFFF
                                        if (!cp.isVisible) cp.isVisible = true
                                    }
                                }
                            }
                            dPx += stepPx
                        }
                    }
                    for (i in usedChevrons until chevronPolys.size) {
                        runCatching {
                            if (chevronPolys[i].isVisible) chevronPolys[i].isVisible = false
                        }
                    }

                    // 3. 首尾端头涟漪（严格在出发与抵达节点扩散）
                    val maxExpandPx = maxOf(sPx * 1.15f, aPx * 2.1f)
                    val rippleStroke = (sPx * 0.22f).coerceAtLeast(2.2f)
                    startRippleCircle?.let { rc ->
                        if (pulseProgress in 0f..0.42f) {
                            val u = (pulseProgress / 0.42f).coerceIn(0f, 1f)
                            val a = ((1f - u).toDouble().pow(1.45) * 0.56 * 255.0).toInt().coerceIn(0, 255)
                            runCatching {
                                rc.center = smoothPts.first()
                                rc.radius = (aPx + maxExpandPx * u) * scalePerPx
                                rc.strokeWidth = rippleStroke
                                rc.strokeColor = (a shl 24) or (trackColorArgb and 0x00FFFFFF)
                                rc.isVisible = a > 4
                            }
                        } else {
                            runCatching { if (rc.isVisible) rc.isVisible = false }
                        }
                    }
                    endRippleCircle?.let { rc ->
                        if (pulseProgress in 0.58f..1.0f) {
                            val u = ((pulseProgress - 0.58f) / 0.42f).coerceIn(0f, 1f)
                            val a = ((1f - u).toDouble().pow(1.45) * 0.56 * 255.0).toInt().coerceIn(0, 255)
                            runCatching {
                                rc.center = smoothPts.last()
                                rc.radius = (aPx + maxExpandPx * u) * scalePerPx
                                rc.strokeWidth = rippleStroke
                                rc.strokeColor = (a shl 24) or (trackColorArgb and 0x00FFFFFF)
                                rc.isVisible = a > 4
                            }
                        } else {
                            runCatching { if (rc.isVisible) rc.isVisible = false }
                        }
                    }
                }
                if (!keepGoing) break
            }
        }
    }

    private fun updatePulseLayer(
        poly: Polyline?,
        startM: Double,
        endM: Double,
        widthPx: Float,
        buf: ArrayList<LatLng>
    ) {
        val p = poly ?: return
        sliceSmoothTrackByMeters(smoothPts, cumMeters, startM, endM, buf)
        runCatching {
            if (buf.size >= 2) {
                p.points = ArrayList(buf)
                if (abs(p.width - widthPx) > 0.4f) p.width = widthPx
                if (!p.isVisible) p.isVisible = true
            } else if (p.isVisible) {
                p.isVisible = false
            }
        }
    }

    fun clear() {
        animJob?.cancel()
        animJob = null
        lastGeomSig = ""
        smoothPts = emptyList()
        rawAnchors = emptyList()
        cumMeters = DoubleArray(0)
        totalMeters = 0.0

        runCatching { basePoly?.remove() }
        basePoly = null
        runCatching { pulseOuterPoly?.remove() }
        pulseOuterPoly = null
        runCatching { pulseMidPoly?.remove() }
        pulseMidPoly = null
        runCatching { pulseCorePoly?.remove() }
        pulseCorePoly = null
        chevronPolys.forEach { cp -> runCatching { cp.remove() } }
        chevronPolys.clear()
        runCatching { startRippleCircle?.remove() }
        startRippleCircle = null
        runCatching { endRippleCircle?.remove() }
        endRippleCircle = null
    }

    private companion object {
        const val MAX_CHEVRONS = 20
    }
}
