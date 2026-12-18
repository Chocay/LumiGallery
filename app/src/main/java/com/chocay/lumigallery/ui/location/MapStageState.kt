package com.chocay.lumigallery.ui.location

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.PointF
import android.graphics.RectF
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.chocay.lumigallery.location.GeoCoder
import com.chocay.lumigallery.location.GpsEvidence
import com.chocay.lumigallery.location.MapConfig
import com.chocay.lumigallery.location.MapCore
import com.chocay.lumigallery.location.MapLaunch
import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.Circle
import com.amap.api.maps.model.CircleOptions
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import java.util.IdentityHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import android.app.Activity
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
internal class MapStageState(
    val ctx: Context,
    val activity: Activity?,
    val prefs: SharedPreferences,
    val scope: CoroutineScope,
    val haptics: HapticFeedback,
    val density: Density,
    val pickingMode: Boolean,
    val effectiveSettleMs: Long,
    overlayMsInitial: Long
) {
    // Params synced on recomposition
    var pin: MapPin? by mutableStateOf(null)
    var onClose: () -> Unit = {}
    var onPick: ((GeoPoint) -> Unit)? = null
    var dots: List<MapDot>? by mutableStateOf(null)
    var evidence: GpsEvidence.Evidence? by mutableStateOf(null)
    var onOpenPhoto: ((String) -> Unit)? = null
    var onInferredMoved: ((GeoPoint) -> Unit)? = null
    var trail: TrailTrack.Track? by mutableStateOf(null)
    var trailDateRangeText: String? by mutableStateOf(null)
    var onTimeRange: (() -> Unit)? = null
    var picking: PickState? by mutableStateOf(null)
    var nearbyMaxTotal: Int? by mutableStateOf(null)
    var onNearbyMaxChange: ((Int) -> Unit)? = null

    // Keyed / derived states synced on recomposition
    var thumbsState: MutableState<Map<String, Bitmap>> = mutableStateOf(emptyMap())
    var thumbs: Map<String, Bitmap> get() = thumbsState.value; set(v) { thumbsState.value = v }
    var pinPlaceNameState: MutableState<String?> = mutableStateOf(null)
    var pinPlaceName: String? get() = pinPlaceNameState.value; set(v) { pinPlaceNameState.value = v }
    var pinPrevShowNearby: BooleanArray = BooleanArray(1)
    var pinCamReady: BooleanArray = BooleanArray(1)
    var pickCamReady: BooleanArray = BooleanArray(1)
    var pinPrevRawCount: IntArray = IntArray(1)
    var overlayMapZoomState: MutableState<Float> = mutableStateOf(15f)
    var overlayMapZoom: Float get() = overlayMapZoomState.value; set(v) { overlayMapZoomState.value = v }
    var pinBubbleOpenState: MutableState<Boolean> = mutableStateOf(false)
    var pinBubbleOpen: Boolean get() = pinBubbleOpenState.value; set(v) { pinBubbleOpenState.value = v }
    var clusterCellMetersState: MutableState<Double> = mutableStateOf(30.0)
    var clusterCellMeters: Double get() = clusterCellMetersState.value; set(v) { clusterCellMetersState.value = v }
    var lastRenderedClusterCell: DoubleArray = DoubleArray(1) { 30.0 }
    var refClusters: List<RefCluster> by mutableStateOf(emptyList())
    var contextRefClusters: List<RefCluster> by mutableStateOf(emptyList())
    var nearbyRefs: List<GpsEvidence.RefPoint> by mutableStateOf(emptyList())
    var pinNearbyClusters: List<RefCluster> by mutableStateOf(emptyList())
    var pinDragCbLatest: ((GeoPoint) -> Unit)? = null
    var pinScreenPtLatest: PointF? = null
    var sat: Boolean = false
    var isDarkMap: Boolean = false
    var pickPoint: GeoPoint? = null
    var evidenceGeoKey: Any? by mutableStateOf(null)
    var markerPx: Int = 0
    var contextMarkerPx: Int = 0
    var stopMarkerPx: Int = 0
    var redPinWPx: Int = 0
    var redPinHPx: Int = 0

    // Persistent state across recompositions
    var consented by mutableStateOf(prefs.getBoolean("amap_consent", false))
    val ownerToken = Any()
    var settled by mutableStateOf(effectiveSettleMs <= 0L)
    var satellite by mutableStateOf(prefs.getBoolean(KEY_SATELLITE, false))
    var failure by mutableStateOf<String?>(null)
    var prepared by mutableStateOf(false)
    var loaded by mutableStateOf(false)
    var suspectKey by mutableStateOf(false)
    var overlayReady by mutableStateOf(overlayMsInitial <= 0L)
    var grewOnce by mutableStateOf(false)
    var growJob by mutableStateOf<Job?>(null)
    var covered by mutableStateOf(true)
    val coverAlpha = Animatable(1f)
    var hintHidden by mutableStateOf(false)
    private val crashedBeforeInit: Boolean = run {
        val crashed = prefs.getBoolean(KEY_INFLIGHT, false)
        if (crashed) prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
        crashed
    }
    var crashedBefore by mutableStateOf(crashedBeforeInit)
    var forceRetry by mutableStateOf(false)
    var picked by mutableStateOf<GeoPoint?>(null)
    var markerObj by mutableStateOf<Marker?>(null)
    var hideRefs by mutableStateOf(false)
    var showNearby by mutableStateOf(prefs.getBoolean(KEY_SHOW_NEARBY, false))
    val markerKeys = IdentityHashMap<Marker, String>()
    val markerInfos = IdentityHashMap<Marker, MarkerHitEntry>()
    val markerOrderRef = IntArray(1) { 0 }
    val photoClusterMarkers = ArrayList<Marker>()
    val activeClusterEntries = ArrayList<ClusterMarkerEntry>()
    val renderClusterNodes = ArrayList<ClusterRenderNode>()
    val photoCardCache = HashMap<String, CardRenderBitmap>()
    val clusterPaintCache = ClusterCanvasPaintCache()
    val fadingOutClusterMarkers = ArrayList<Marker>()
    var clusterAnimJob by mutableStateOf<Job?>(null)
    var orbitAnimJob by mutableStateOf<Job?>(null)
    val orbitSpring = FloatSpringSpec(dampingRatio = 0.85f, stiffness = 400f)
    var mapViewportW by mutableStateOf(0)
    var mapViewportH by mutableStateOf(0)
    var lastOrbitSolveSig by mutableStateOf("")
    var isPinDragging by mutableStateOf(false)
    val dragMapOffsetY = Animatable(0f)
    val lastMapTouch = arrayOfNulls<PointF>(1)
    val lastMapTouchMs = LongArray(1)
    var inferCircle by mutableStateOf<Circle?>(null)
    var inferMarker by mutableStateOf<Marker?>(null)
    val activeTrackBindings = ArrayList<TrackAnchorBinding>()
    val activeTrackLatLngs = ArrayList<LatLng>()
    val activeExcludeNodes = ArrayList<ExcludeNodeSpec>()
    val pinGeoRef = arrayOfNulls<LatLng>(1)
    var preNearbyCamera = arrayOfNulls<com.amap.api.maps.model.CameraPosition>(1)
    var overlayTrackPoints by mutableStateOf<List<PointF>>(emptyList())
    var overlayTrackColor by mutableStateOf(androidx.compose.ui.graphics.Color(0xFF00C46B))
    var overlayTrackColorArgb by mutableStateOf(0xFF00C46B.toInt())
    var overlayDrawTick by mutableStateOf(0L)
    var overlayExcludeRects by mutableStateOf<List<TrackExcludeRect>>(emptyList())
    var pinScreenPt by mutableStateOf<PointF?>(null)
    var pinBubbleTitle by mutableStateOf("")
    var pinBubbleSnippet by mutableStateOf("")
    var selectedRefCluster by mutableStateOf<RefCluster?>(null)
    var selectedRefPlaceName by mutableStateOf<String?>(null)
    val latestMap = arrayOfNulls<AMap>(1)
    val latestMapView = arrayOfNulls<TextureMapView>(1)
    val nativePulseTrack = NativePulseTrackController()
    val stopIconCache = HashMap<Long, com.amap.api.maps.model.BitmapDescriptor>()
    val trailStopStates = ArrayList<TrailStopState>()
    val trailLineStates = ArrayList<TrailLineState>()
    val currentTrailStopDp = IntArray(1) { 14 }
    val currentTrailBrokenDp = FloatArray(1) { 4.5f }
    var drawnKey by mutableStateOf<String?>(null)
    var drawnStructureKey by mutableStateOf<String?>(null)
    fun syncClusterHitMarkersToOrbit(map: AMap) {
        val proj = runCatching { map.projection }.getOrNull() ?: return
        for (entry in activeClusterEntries) {
            val node = renderClusterNodes.firstOrNull { !it.fadingOut && it.sig == entry.sig } ?: continue
            if (!node.hasScreen) continue
            val thumbScrX = kotlin.math.round(node.screenX + node.curOffsetX).toInt()
            val thumbScrY = kotlin.math.round(node.screenY + node.curOffsetY).toInt()
            val ll = runCatching { proj.fromScreenLocation(Point(thumbScrX, thumbScrY)) }.getOrNull()
            if (ll != null) {
                runCatching { entry.marker.position = ll }
            }
        }
    }

    fun recomputeOrbitTargets(map: AMap, forceImmediate: Boolean = false) {
        if (!trail.none() || !dots.isNullOrEmpty() || hideRefs) {
            return
        }
        val activeNodes = renderClusterNodes.filter { !it.fadingOut && it.hasScreen }
        if (activeNodes.isEmpty()) return

        val d = density.density.coerceAtLeast(1f)
        val pPt = pinScreenPt
        val sig = buildString(activeNodes.size * 24 + 48) {
            append((overlayMapZoom * 10f).toInt()).append('|')
            append(pPt?.let { "${(it.x / 3f).toInt()},${(it.y / 3f).toInt()}" } ?: "np").append('|')
            append(overlayTrackPoints.size).append('|')
            if (overlayTrackPoints.isNotEmpty()) {
                val f = overlayTrackPoints.first()
                val l = overlayTrackPoints.last()
                append("${(f.x / 6f).toInt()},${(f.y / 6f).toInt()}-${(l.x / 6f).toInt()},${(l.y / 6f).toInt()}|")
            }
            for (n in activeNodes) {
                append(n.sig).append('@')
                    .append((n.screenX / 3f).toInt()).append(',')
                    .append((n.screenY / 3f).toInt()).append(';')
            }
        }
        if (!forceImmediate && sig == lastOrbitSolveSig) return
        lastOrbitSolveSig = sig

        val orderedNodes = activeNodes.sortedByDescending { it.zIndex }
        val inputs = orderedNodes.map { n ->
            OrbitNodeInput(
                id = n.sig,
                anchorXDp = n.screenX / d,
                anchorYDp = n.screenY / d,
                cardWidthDp = n.card.widthPx / d,
                cardHeightDp = n.card.cardHeightPx / d,
                prevCardCenterXDp = if (n.orbitInitialized) (n.screenX + n.targetOffsetX) / d else null,
                prevCardCenterYDp = if (n.orbitInitialized) (n.screenY + n.targetOffsetY) / d else null
            )
        }
        val trackDp = if (overlayTrackPoints.size >= 2) {
            sampleSmoothTrackPointsDp(overlayTrackPoints.map { pointFToOrbitDp(it, d) }, sampleCount = 48)
        } else emptyList()
        val solved = solveOrbitPlacementsDp(
            nodes = inputs,
            trackSamplesDp = trackDp,
            pinCenterDp = pPt?.let { pointFToOrbitDp(it, d) },
            strokeWidthDp = trackStrokeDpForZoom(overlayMapZoom),
            orbitRxDp = 46f,
            orbitRyDp = 50f
        )
        val byId = solved.associateBy { it.id }
        val animatingNodes = ArrayList<ClusterRenderNode>()
        for (n in activeNodes) {
            val sol = byId[n.sig] ?: continue
            n.needsAvoidance = sol.needsAvoidance
            val nextOx = sol.offsetXDp * d
            val nextOy = sol.offsetYDp * d
            if (forceImmediate || !n.orbitInitialized) {
                n.startOffsetX = nextOx
                n.startOffsetY = nextOy
                n.curOffsetX = nextOx
                n.curOffsetY = nextOy
                n.targetOffsetX = nextOx
                n.targetOffsetY = nextOy
                n.velX = 0f
                n.velY = 0f
                n.orbitInitialized = true
            } else if (kotlin.math.hypot(
                    (nextOx - n.targetOffsetX).toDouble(),
                    (nextOy - n.targetOffsetY).toDouble()
                ) > 1.5
            ) {
                n.startOffsetX = n.curOffsetX
                n.startOffsetY = n.curOffsetY
                n.targetOffsetX = nextOx
                n.targetOffsetY = nextOy
                n.animStartNs = 0L
            }
            if (!forceImmediate && kotlin.math.hypot(
                    (n.curOffsetX - n.targetOffsetX).toDouble(),
                    (n.curOffsetY - n.targetOffsetY).toDouble()
                ) > 0.8
            ) {
                if (n.animStartNs == 0L) {
                    n.startOffsetX = n.curOffsetX
                    n.startOffsetY = n.curOffsetY
                }
                animatingNodes.add(n)
            } else {
                n.curOffsetX = n.targetOffsetX
                n.curOffsetY = n.targetOffsetY
            }
        }
        syncClusterHitMarkersToOrbit(map)
        overlayDrawTick++

        if (animatingNodes.isNotEmpty()) {
            orbitAnimJob?.cancel()
            orbitAnimJob = scope.launch {
                val activeList = animatingNodes.toMutableList()
                while (activeList.isNotEmpty()) {
                    withFrameNanos { now ->
                        val iter = activeList.iterator()
                        while (iter.hasNext()) {
                            val n = iter.next()
                            if (n.animStartNs == 0L) n.animStartNs = now
                            val dtNs = (now - n.animStartNs).coerceAtLeast(0L)
                            val durX = orbitSpring.getDurationNanos(n.startOffsetX, n.targetOffsetX, n.velX)
                            val durY = orbitSpring.getDurationNanos(n.startOffsetY, n.targetOffsetY, n.velY)
                            if (dtNs >= durX && dtNs >= durY) {
                                n.curOffsetX = n.targetOffsetX
                                n.curOffsetY = n.targetOffsetY
                                n.velX = 0f
                                n.velY = 0f
                                iter.remove()
                            } else {
                                n.curOffsetX = orbitSpring.getValueFromNanos(dtNs, n.startOffsetX, n.targetOffsetX, n.velX)
                                n.curOffsetY = orbitSpring.getValueFromNanos(dtNs, n.startOffsetY, n.targetOffsetY, n.velY)
                            }
                        }
                        overlayDrawTick++
                    }
                }
                latestMap[0]?.let { m -> syncClusterHitMarkersToOrbit(m) }
                orbitAnimJob = null
            }
        }
    }

    fun syncOverlayProjection(map: AMap) {
        if (!trail.none() || !dots.isNullOrEmpty()) return
        val camZoom = runCatching { map.cameraPosition?.zoom }.getOrNull()
        if (camZoom != null && camZoom.isFinite()) {
            overlayMapZoom = camZoom
        }
        val proj = runCatching { map.projection }.getOrNull()
        val pGeo = pinGeoRef[0]
        pinScreenPt = if (trail.none() && dots.isNullOrEmpty() && pGeo != null && proj != null) {
            runCatching { proj.toScreenLocation(pGeo) }.getOrNull()?.let { scr ->
                val curOffsetY = if (isPinDragging) dragMapOffsetY.value else 0f
                val shiftedY = shiftedDragScreenY(scr.y.toFloat(), isPinDragging, curOffsetY)
                if (isPinDragging && curOffsetY != 0f) {
                    val shiftedGeo = runCatching {
                        proj.fromScreenLocation(Point(scr.x, kotlin.math.round(shiftedY).toInt()))
                    }.getOrNull()
                    if (shiftedGeo != null) {
                        runCatching { inferCircle?.let { it.center = shiftedGeo } }
                        val pinIdx = activeExcludeNodes.indexOfFirst { it.isPin }
                        if (pinIdx >= 0) {
                            activeExcludeNodes[pinIdx] = activeExcludeNodes[pinIdx].copy(pos = shiftedGeo)
                        }
                    }
                }
                PointF(scr.x.toFloat(), shiftedY)
            }
        } else null

        if (proj != null && trail.none() && dots.isNullOrEmpty() && !hideRefs && renderClusterNodes.isNotEmpty()) {
            for (n in renderClusterNodes) {
                val scr = runCatching { proj.toScreenLocation(n.curPos) }.getOrNull()
                if (scr != null) {
                    n.screenX = scr.x.toFloat()
                    n.screenY = scr.y.toFloat()
                    n.hasScreen = true
                } else {
                    n.hasScreen = false
                }
            }
        } else {
            for (n in renderClusterNodes) {
                n.hasScreen = false
            }
        }

        if (!trail.none() || !dots.isNullOrEmpty() || hideRefs || proj == null) {
            nativePulseTrack.clear()
            if (overlayTrackPoints.isNotEmpty()) overlayTrackPoints = emptyList()
            if (overlayExcludeRects.isNotEmpty()) overlayExcludeRects = emptyList()
            overlayDrawTick++
            return
        }
        val nativeAnchors = ArrayList<LatLng>()
        if (activeTrackBindings.size >= 2) {
            val pts = ArrayList<PointF>(activeTrackBindings.size)
            for (b in activeTrackBindings) {
                val targetLL = b.node?.curPos ?: b.fallbackPos
                val prevGeo = nativeAnchors.lastOrNull()
                if (prevGeo == null ||
                    Geo.distanceMeters(
                        GeoPoint(prevGeo.latitude, prevGeo.longitude),
                        GeoPoint(targetLL.latitude, targetLL.longitude)
                    ) >= 1.0
                ) {
                    nativeAnchors.add(targetLL)
                }
                val scr = runCatching { proj.toScreenLocation(targetLL) }.getOrNull()
                if (scr != null) {
                    val x = scr.x.toFloat()
                    val y = scr.y.toFloat()
                    val prev = pts.lastOrNull()
                    if (prev == null || kotlin.math.hypot((x - prev.x).toDouble(), (y - prev.y).toDouble()) >= 1.5) {
                        pts.add(PointF(x, y))
                    }
                }
            }
            overlayTrackPoints = if (pts.size >= 2) pts else emptyList()
        } else if (activeTrackLatLngs.size >= 2) {
            for (targetLL in activeTrackLatLngs) {
                val prevGeo = nativeAnchors.lastOrNull()
                if (prevGeo == null ||
                    Geo.distanceMeters(
                        GeoPoint(prevGeo.latitude, prevGeo.longitude),
                        GeoPoint(targetLL.latitude, targetLL.longitude)
                    ) >= 1.0
                ) {
                    nativeAnchors.add(targetLL)
                }
            }
            val pts = projectLatLngTrack(activeTrackLatLngs, proj)
            overlayTrackPoints = if (pts.size >= 2) pts else emptyList()
        } else {
            if (overlayTrackPoints.isNotEmpty()) overlayTrackPoints = emptyList()
        }
        if (overlayReady && nativeAnchors.size >= 2) {
            nativePulseTrack.update(
                map = map,
                scope = scope,
                anchors = nativeAnchors,
                colorArgb = overlayTrackColorArgb,
                strokeWidthPx = with(density) { trackStrokeDpForZoom(overlayMapZoom).dp.toPx() },
                anchorDotRadiusPx = with(density) { trackAnchorRadiusDpForZoom(overlayMapZoom).dp.toPx() },
                chevronAvoidExtraPx = with(density) { 4.dp.toPx() },
                isMapAlive = {
                    val mv = latestMapView[0]
                    mv != null && MapCore.isCurrent(mv) && latestMap[0] == map
                }
            )
        } else {
            nativePulseTrack.clear()
        }
        if (overlayExcludeRects.isNotEmpty()) {
            overlayExcludeRects = emptyList()
        }
        recomputeOrbitTargets(map)
        overlayDrawTick++
    }
}
