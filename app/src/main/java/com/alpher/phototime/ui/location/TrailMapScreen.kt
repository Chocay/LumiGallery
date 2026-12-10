package com.alpher.phototime.ui.location

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.provider.OpenableColumns
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alpher.phototime.location.GeoCoder
import com.alpher.phototime.location.GpxImporter
import com.alpher.phototime.location.MapConfig
import com.alpher.phototime.location.MapCore
import com.alpher.phototime.location.RoadRoutePlanner
import com.alpher.phototime.location.TrailDayBucket
import com.alpher.phototime.location.TrailGeometry
import com.alpher.phototime.location.TrailLineMode
import com.alpher.phototime.location.TrailMapStyle
import com.alpher.phototime.location.TrailPhotoCluster
import com.alpher.phototime.location.TrailTrack
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppDropdownDivider
import com.alpher.phototime.ui.components.AppDropdownMenu
import com.alpher.phototime.ui.components.AppDropdownMenuItem
import com.alpher.phototime.ui.components.LiquidGlassSurface
import com.alpher.phototime.ui.components.SolidPlayIcon
import com.alpher.phototime.ui.components.SolidStopIcon
import com.alpher.phototime.ui.components.rememberFloatingBarMetrics
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.IdentityHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TRAIL_PREFS = "amap_prefs"
private const val TRAIL_KEY_CONSENT = "amap_consent"
private const val TRAIL_KEY_STYLE = "trail_map_style"
private const val TRAIL_KEY_LINE_MODE = "trail_line_mode"
private const val TRAIL_KEY_INFLIGHT = "amap_inflight"

private val PLAYBACK_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun wgsToGcjLatLng(wgs: GeoPoint): LatLng {
    val g = Geo.wgs84ToGcj02(wgs)
    return LatLng(g.lat, g.lon)
}

private fun queryDisplayName(ctx: Context, uri: Uri): String {
    runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getString(0)?.trim()
                if (!name.isNullOrEmpty()) return name.removeSuffix(".gpx").removeSuffix(".GPX")
            }
        }
    }
    return "导入轨迹"
}

/**
 * 沉浸式地图足迹页：
 * - 100% 全屏底图（标准 / 卫星 / 暗夜三态切换）+ 顶部悬浮胶囊 + 右侧悬浮工具栏；
 * - 地图标记采用带缩略图、白边阴影、小尖角与张数角标的照片聚合气泡，缩放自动聚散；
 * - 针对离散/稀疏照片点：默认「智能弧线」（短距实线 + 中长距优雅弧线），支持「纯照片模式」与高德「智能贴路」；
 * - 支持导入外部 GPX 真实轨迹叠加显示（并自动统计可匹配的无定位照片数），支持一键导出 GPX；
 * - 底部支持概览统计 + 按天快速切换 + 停留点照片预览卡片（含地名解析与上一处/下一处切换）+ 足迹时间线抽屉 + 动态回放。
 */
@Composable
fun TrailMapScreen(
    track: TrailTrack.Track,
    sourcePhotos: List<PhotoItem>,
    unlocatedCount: Int,
    dateRangeText: String?,
    settleMs: Long = 320L,
    overlayMs: Long = 320L,
    onClose: () -> Unit,
    onOpenPhoto: (keys: List<String>, index: Int) -> Unit,
    onTimeRange: () -> Unit,
    onExportGpx: () -> Unit,
    onFixMissingGps: (() -> Unit)? = null,
    onToast: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val appColors = AppColor.colors
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { ctx.getSharedPreferences(TRAIL_PREFS, Context.MODE_PRIVATE) }

    var consented by remember { mutableStateOf(prefs.getBoolean(TRAIL_KEY_CONSENT, false)) }
    var crashedBefore by remember { mutableStateOf(prefs.getBoolean(TRAIL_KEY_INFLIGHT, false)) }
    var forceRetry by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }

    var mapStyle by remember {
        mutableStateOf(
            runCatching {
                TrailMapStyle.valueOf(prefs.getString(TRAIL_KEY_STYLE, TrailMapStyle.NORMAL.name) ?: TrailMapStyle.NORMAL.name)
            }.getOrDefault(TrailMapStyle.NORMAL)
        )
    }
    var lineMode by remember {
        mutableStateOf(
            runCatching {
                TrailLineMode.valueOf(prefs.getString(TRAIL_KEY_LINE_MODE, TrailLineMode.SMART_ARC.name) ?: TrailLineMode.SMART_ARC.name)
            }.getOrDefault(TrailLineMode.SMART_ARC)
        )
    }

    // 转场期间暂缓挂载 TextureMapView（避免 MapCore.obtain + GL 同步吞掉 320ms 滑入动画帧）
    var mapSettled by remember { mutableStateOf(settleMs <= 0L) }
    var mapLoaded by remember { mutableStateOf(false) }
    var mapCovered by remember { mutableStateOf(true) }
    val mapCoverAlpha = remember { Animatable(1f) }
    var amapReadyTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(settleMs) {
        if (!mapSettled) {
            delay(settleMs)
            mapSettled = true
        }
    }
    LaunchedEffect(mapSettled) {
        if (!mapSettled) return@LaunchedEffect
        var waited = 0L
        val maxWaitMs = if (MapCore.loadedOnce) 60L else 140L
        while (waited < maxWaitMs && !mapLoaded) {
            delay(35L)
            waited += 35L
        }
        mapCoverAlpha.animateTo(0f, tween(150, easing = LinearEasing))
        mapCovered = false
    }

    var overlayReady by remember { mutableStateOf(overlayMs <= 0L) }
    LaunchedEffect(overlayMs) {
        if (overlayMs > 0L) {
            delay(overlayMs)
            overlayReady = true
        }
    }

    // ---- 按天筛选（大相册切天在后台线程过滤，避免阻塞主线程） ----
    val dayBuckets = remember(track) { TrailGeometry.buildDayBuckets(track) }
    var selectedDate by remember(track) { mutableStateOf<LocalDate?>(null) }
    var activeTrack by remember(track) { mutableStateOf(track) }
    LaunchedEffect(track, selectedDate) {
        val d = selectedDate
        activeTrack = if (d == null) track else withContext(Dispatchers.Default) {
            TrailGeometry.filterByDate(track, d)
        }
    }
    val stats = remember(activeTrack) { TrailGeometry.computeStats(activeTrack) }

    // ---- 地图与交互状态 ----
    val amapRef = remember { arrayOfNulls<AMap>(1) }
    val ownerToken = remember { Any() }
    var mapZoom by remember { mutableFloatStateOf(11f) }
    var viewportTick by remember { mutableIntStateOf(0) }
    var selectedClusterId by remember(activeTrack) { mutableStateOf<String?>(null) }
    var selectedClusterSnap by remember(activeTrack) { mutableStateOf<TrailPhotoCluster?>(null) }
    var stopsSheetOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    // ---- 外部 GPX 轨迹导入 ----
    var importedGpx by remember { mutableStateOf<GpxImporter.ImportedGpx?>(null) }
    var gpxMatchedUnlocated by remember { mutableIntStateOf(0) }
    val gpxPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                val fallback = queryDisplayName(ctx, uri)
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { stream ->
                        GpxImporter.parse(stream, fallback)
                    }
                }.getOrNull()
            }
            if (parsed == null || parsed.isEmpty) {
                onToast("无法解析该 GPX 文件")
            } else {
                importedGpx = parsed
                val matched = withContext(Dispatchers.Default) {
                    val zone = ZoneId.systemDefault()
                    sourcePhotos.count { p ->
                        val hasLoc = p.params.lat != null && p.params.lon != null &&
                            GeoPoint(p.params.lat, p.params.lon).isValid
                        if (hasLoc) return@count false
                        val t = p.exifTime ?: p.mediaModify ?: return@count false
                        GpxImporter.matchTime(t, zone, parsed) != null
                    }
                }
                gpxMatchedUnlocated = matched
                val tip = buildString {
                    append("已加载轨迹「${parsed.name}」（${TrailGeometry.formatDistance(parsed.totalMeters)}）")
                    if (matched > 0) append(" · 覆盖 $matched 张未定位照片")
                }
                onToast(tip)
            }
        }
    }

    // ---- 照片聚合气泡（视口裁剪 + 硬上限 38 个 + 后台线程计算，万张照片始终 O(1) 渲染） ----
    var clusters by remember(activeTrack) { mutableStateOf<List<TrailPhotoCluster>>(emptyList()) }
    LaunchedEffect(overlayReady, activeTrack, viewportTick, amapReadyTick) {
        if (!overlayReady || amapReadyTick == 0) return@LaunchedEffect
        val map = amapRef[0]
        val zoomNow = runCatching { map?.cameraPosition?.zoom }.getOrNull() ?: mapZoom
        val paddedBoundsWgs: DoubleArray? = runCatching {
            val b = map?.projection?.visibleRegion?.latLngBounds ?: return@runCatching null
            val sw = Geo.gcj02ToWgs84(GeoPoint(b.southwest.latitude, b.southwest.longitude))
            val ne = Geo.gcj02ToWgs84(GeoPoint(b.northeast.latitude, b.northeast.longitude))
            val dLat = (ne.lat - sw.lat).coerceAtLeast(0.002) * 0.35
            val dLon = (ne.lon - sw.lon).coerceAtLeast(0.002) * 0.35
            doubleArrayOf(sw.lat - dLat, ne.lat + dLat, sw.lon - dLon, ne.lon + dLon)
        }.getOrNull()
        val cellMeters = TrailGeometry.clusterCellMetersForZoom(zoomNow)
        val computed = withContext(Dispatchers.Default) {
            val inView = TrailGeometry.buildPhotoClusters(
                stops = activeTrack.stops,
                cellMeters = cellMeters,
                bounds = paddedBoundsWgs,
                maxClusters = 38
            )
            // 如果刚初始化时投影还未就绪导致视口为空，退回全局聚合（同样硬上限 38）
            if (inView.isEmpty() && activeTrack.stops.isNotEmpty() && paddedBoundsWgs != null) {
                TrailGeometry.buildPhotoClusters(
                    stops = activeTrack.stops,
                    cellMeters = cellMeters,
                    bounds = null,
                    maxClusters = 38
                )
            } else {
                inView
            }
        }
        clusters = computed
    }
    val selectedCluster = remember(clusters, selectedClusterId, selectedClusterSnap) {
        val id = selectedClusterId ?: return@remember null
        clusters.firstOrNull { it.id == id } ?: selectedClusterSnap
    }

    // ---- 地名异步解析缓存（供停留点卡片和足迹列表复用） ----
    val placeNames = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(selectedCluster?.id) {
        val c = selectedCluster ?: return@LaunchedEffect
        val key = "${c.wgs.lat},${c.wgs.lon}"
        if (key in placeNames) return@LaunchedEffect
        GeoCoder.peek(ctx, c.wgs)?.let {
            placeNames[key] = it
            return@LaunchedEffect
        }
        val resolved = withContext(Dispatchers.IO) { GeoCoder.resolve(ctx, c.wgs) }
        if (!resolved.isNullOrBlank()) placeNames[key] = resolved
    }
    LaunchedEffect(stopsSheetOpen, activeTrack) {
        if (!stopsSheetOpen) return@LaunchedEffect
        val stopsToResolve = activeTrack.stops.take(25)
        for (st in stopsToResolve) {
            val key = "${st.wgs.lat},${st.wgs.lon}"
            if (key in placeNames) continue
            val peek = GeoCoder.peek(ctx, st.wgs)
            if (!peek.isNullOrBlank()) {
                placeNames[key] = peek
                continue
            }
            val resolved = withContext(Dispatchers.IO) { GeoCoder.resolve(ctx, st.wgs) }
            if (!resolved.isNullOrBlank()) placeNames[key] = resolved
        }
    }

    // ---- 高德按需贴路路线规划（仅在 ROAD_SNAP 模式开启时运行，先抽稀再规划，带本地缓存） ----
    val roadRoutes = remember { mutableStateMapOf<String, List<LatLng>>() }
    var roadLoading by remember { mutableStateOf(false) }
    LaunchedEffect(lineMode, activeTrack, overlayReady) {
        if (!overlayReady || lineMode != TrailLineMode.ROAD_SNAP) {
            roadLoading = false
            return@LaunchedEffect
        }
        val simplifiedStops = withContext(Dispatchers.Default) {
            TrailGeometry.simplifyStopsForLine(activeTrack.stops, maxStops = 60)
        }
        if (simplifiedStops.size < 2) return@LaunchedEffect
        roadLoading = true
        try {
            var planned = 0
            for (i in 0 until simplifiedStops.lastIndex) {
                if (!isActive || planned >= 24) break
                val from = simplifiedStops[i]
                val to = simplifiedStops[i + 1]
                if (!TrailGeometry.shouldPlanRoadLeg(from, to)) continue
                val legKey = "${from.lat},${from.lon}->${to.lat},${to.lon}"
                if (legKey in roadRoutes) continue
                val pts = withContext(Dispatchers.IO) { RoadRoutePlanner.planLegGcj(ctx, from, to) }
                if (pts != null && pts.size >= 2) {
                    roadRoutes[legKey] = pts
                }
                planned++
            }
        } finally {
            roadLoading = false
        }
    }

    // ---- 动态轨迹回放状态（惰性构建：仅进入回放时才在后台计算时间轴，平时 0 开销） ----
    var playbackActive by remember { mutableStateOf(false) }
    var playbackPlaying by remember { mutableStateOf(false) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }

    var playbackTimeline by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    LaunchedEffect(playbackActive, activeTrack, lineMode, roadRoutes.size) {
        if (!playbackActive) {
            playbackTimeline = emptyList()
            return@LaunchedEffect
        }
        val routesSnap = HashMap(roadRoutes)
        playbackTimeline = withContext(Dispatchers.Default) {
            buildPlaybackPoints(activeTrack, lineMode, routesSnap)
        }
    }
    val playbackPhotoIndex = remember(playbackProgress, activeTrack.photos.size) {
        if (activeTrack.photos.isEmpty()) 0
        else (playbackProgress * activeTrack.photos.lastIndex).toInt().coerceIn(0, activeTrack.photos.lastIndex)
    }
    LaunchedEffect(playbackActive, playbackPlaying, playbackSpeed, playbackTimeline.size) {
        if (!playbackActive || !playbackPlaying || playbackTimeline.size < 2) return@LaunchedEffect
        val durationMs = (10_000f / playbackSpeed).coerceAtLeast(2_000f)
        val stepMs = 33L
        val delta = stepMs / durationMs
        while (isActive && playbackActive && playbackPlaying) {
            delay(stepMs)
            val next = playbackProgress + delta
            if (next >= 1f) {
                playbackProgress = 1f
                playbackPlaying = false
            } else {
                playbackProgress = next
            }
        }
    }

    // ---- 退出层级返回处理 ----
    BackHandler {
        when {
            stopsSheetOpen -> stopsSheetOpen = false
            playbackActive -> {
                playbackActive = false
                playbackPlaying = false
            }
            selectedClusterId != null -> selectedClusterId = null
            else -> onClose()
        }
    }

    // ---- 相机复位助手（对超多停留点抽样求框，毫秒级完成） ----
    fun fitAllBounds(animate: Boolean) {
        val map = amapRef[0] ?: return
        val b = LatLngBounds.Builder()
        var count = 0
        var single: LatLng? = null
        val stops = activeTrack.stops
        val step = (stops.size / 180).coerceAtLeast(1)
        var i = 0
        while (i < stops.size) {
            val p = wgsToGcjLatLng(stops[i].wgs)
            b.include(p)
            single = p
            count++
            i += step
        }
        if (stops.isNotEmpty() && (stops.size - 1) % step != 0) {
            val p = wgsToGcjLatLng(stops.last().wgs)
            b.include(p)
            single = p
            count++
        }
        importedGpx?.segments?.forEach { seg ->
            val gStep = (seg.size / 120).coerceAtLeast(1)
            var j = 0
            while (j < seg.size) {
                val p = wgsToGcjLatLng(seg[j].wgs)
                b.include(p)
                single = p
                count++
                j += gStep
            }
        }
        if (count == 0) return
        val update = if (count == 1 && single != null) {
            CameraUpdateFactory.newLatLngZoom(single!!, 15f)
        } else {
            val pad = with(density) { 72.dp.roundToPx() }
            runCatching { CameraUpdateFactory.newLatLngBounds(b.build(), pad) }
                .getOrElse { CameraUpdateFactory.newLatLngZoom(single!!, 13f) }
        }
        runCatching {
            if (animate) map.animateCamera(update, 360L, null) else map.moveCamera(update)
        }
        viewportTick++
    }

    fun focusPoint(wgs: GeoPoint, minZoom: Float = 13.5f) {
        val map = amapRef[0] ?: return
        val target = wgsToGcjLatLng(wgs)
        val curZoom = runCatching { map.cameraPosition?.zoom ?: 12f }.getOrDefault(12f)
        val nextZoom = maxOf(curZoom, minZoom)
        runCatching {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(target, nextZoom), 320L, null)
        }
    }

    // ---- 生命周期管理（复用 MapCore 单例，绝不调用 onDestroy） ----
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> if (consented && !crashedBefore) MapCore.claim(ownerToken, activity)
                Lifecycle.Event.ON_PAUSE -> MapCore.releaseIfOwner(ownerToken)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            MapCore.releaseIfOwner(ownerToken)
        }
    }

    // ---- 地图图层同步（底图样式、路线、导入 GPX、照片聚合气泡） ----
    val markerToCluster = remember { IdentityHashMap<Marker, TrailPhotoCluster>() }
    val clusterMarkers = remember { LinkedHashMap<String, Marker>() }
    val drawnPolylines = remember { ArrayList<Polyline>() }
    val playbackCursorRef = remember { arrayOfNulls<Marker>(1) }
    val playbackLineRef = remember { arrayOfNulls<Polyline>(1) }
    val latestClusters by rememberUpdatedState(clusters)

    LaunchedEffect(mapStyle, amapReadyTick) {
        val map = amapRef[0] ?: return@LaunchedEffect
        runCatching {
            map.mapType = when (mapStyle) {
                TrailMapStyle.NORMAL -> AMap.MAP_TYPE_NORMAL
                TrailMapStyle.SATELLITE -> AMap.MAP_TYPE_SATELLITE
                TrailMapStyle.NIGHT -> AMap.MAP_TYPE_NIGHT
            }
        }
    }

    // 切换日期或首次加载完毕时自动缩放视野
    LaunchedEffect(activeTrack, importedGpx, overlayReady, amapReadyTick) {
        if (!overlayReady || amapReadyTick == 0) return@LaunchedEffect
        fitAllBounds(animate = selectedDate != null || importedGpx != null)
    }

    // ---- 效果 1：路线与外部 GPX 图层（与缩放/选中完全解耦，后台线程合并连续段为极少数 Polyline） ----
    LaunchedEffect(
        overlayReady,
        activeTrack,
        lineMode,
        roadRoutes.size,
        importedGpx,
        mapStyle,
        amapReadyTick
    ) {
        val map = amapRef[0] ?: return@LaunchedEffect
        if (!overlayReady) return@LaunchedEffect

        val routesSnap = HashMap(roadRoutes)
        val gpxSnap = importedGpx
        val prepared = withContext(Dispatchers.Default) {
            val gpxRuns = ArrayList<List<LatLng>>()
            gpxSnap?.segments?.forEach { seg ->
                if (seg.size >= 2) {
                    val step = (seg.size / 400).coerceAtLeast(1)
                    val pts = ArrayList<LatLng>((seg.size / step) + 2)
                    var j = 0
                    while (j < seg.size) {
                        pts.add(wgsToGcjLatLng(seg[j].wgs))
                        j += step
                    }
                    if ((seg.size - 1) % step != 0) pts.add(wgsToGcjLatLng(seg.last().wgs))
                    if (pts.size >= 2) gpxRuns.add(pts)
                }
            }

            // 将相邻同样式路段合并为连续 Polyline，把上千次 GL DrawCall 压缩到个位数
            val runs = ArrayList<Pair<Boolean, MutableList<LatLng>>>()
            if (lineMode != TrailLineMode.OFF && activeTrack.stops.size >= 2) {
                val maxStops = if (lineMode == TrailLineMode.ROAD_SNAP) 60 else 110
                val simplified = TrailGeometry.simplifyStopsForLine(activeTrack.stops, maxStops = maxStops)
                val arcSteps = when {
                    simplified.size <= 25 -> 16
                    simplified.size <= 60 -> 10
                    else -> 6
                }
                for (i in 0 until simplified.lastIndex) {
                    val from = simplified[i]
                    val to = simplified[i + 1]
                    if (TrailGeometry.isSameStop(from, to)) continue
                    val dist = Geo.distanceMeters(from, to)
                    val legKey = "${from.lat},${from.lon}->${to.lat},${to.lon}"
                    val snapped = if (lineMode == TrailLineMode.ROAD_SNAP) routesSnap[legKey] else null
                    val isSolid: Boolean
                    val segPts: List<LatLng>
                    when {
                        snapped != null && snapped.size >= 2 -> {
                            isSolid = true
                            segPts = snapped
                        }
                        dist <= TrailGeometry.SOLID_LEG_MAX_METERS -> {
                            isSolid = true
                            segPts = listOf(wgsToGcjLatLng(from), wgsToGcjLatLng(to))
                        }
                        else -> {
                            isSolid = false
                            segPts = TrailGeometry.buildArcPoints(from, to, steps = arcSteps)
                                .map { wgsToGcjLatLng(it) }
                        }
                    }
                    val lastRun = runs.lastOrNull()
                    if (lastRun != null && lastRun.first == isSolid && lastRun.second.isNotEmpty()) {
                        val lastPt = lastRun.second.last()
                        val firstPt = segPts.first()
                        val connected = kotlin.math.abs(lastPt.latitude - firstPt.latitude) < 1e-4 &&
                            kotlin.math.abs(lastPt.longitude - firstPt.longitude) < 1e-4
                        if (connected) {
                            for (k in 1 until segPts.size) lastRun.second.add(segPts[k])
                        } else {
                            runs.add(isSolid to ArrayList(segPts))
                        }
                    } else {
                        runs.add(isSolid to ArrayList(segPts))
                    }
                }
            }
            gpxRuns to runs
        }

        drawnPolylines.forEach { runCatching { it.remove() } }
        drawnPolylines.clear()

        val isDarkMap = mapStyle != TrailMapStyle.NORMAL
        val solidColor = if (isDarkMap) AndroidColor.parseColor("#4D82FF") else AndroidColor.parseColor("#2F6BFF")
        val arcColor = if (isDarkMap) AndroidColor.parseColor("#8FB4FF") else AndroidColor.parseColor("#5B8CFF")
        val gpxColor = AndroidColor.parseColor("#16794B")
        val solidWidthPx = with(density) { 4.dp.toPx() }
        val arcWidthPx = with(density) { 3.dp.toPx() }
        val gpxWidthPx = with(density) { 4.5.dp.toPx() }

        prepared.first.forEach { pts ->
            runCatching {
                map.addPolyline(
                    PolylineOptions()
                        .addAll(pts)
                        .color(gpxColor)
                        .width(gpxWidthPx)
                        .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                        .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                        .zIndex(1.5f)
                )
            }.getOrNull()?.let { drawnPolylines.add(it) }
        }

        prepared.second.forEach { (isSolid, pts) ->
            if (pts.size < 2) return@forEach
            val opts = PolylineOptions()
                .addAll(pts)
                .color(if (isSolid) solidColor else arcColor)
                .width(if (isSolid) solidWidthPx else arcWidthPx)
                .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                .zIndex(if (isSolid) 1.0f else 0.8f)
            if (!isSolid) {
                opts.setDottedLine(true)
                    .setDottedLineType(PolylineOptions.DOTTEDLINE_TYPE_CIRCLE)
            }
            runCatching { map.addPolyline(opts) }.getOrNull()?.let { drawnPolylines.add(it) }
        }
    }

    // ---- 效果 2：当前视口照片气泡 Marker（上限 38 个；集合不变时跳过重建；主线程 0 位图绘制） ----
    val highlightedIdRef = remember { arrayOfNulls<String>(1) }
    LaunchedEffect(overlayReady, clusters, amapReadyTick) {
        val map = amapRef[0] ?: return@LaunchedEffect
        if (!overlayReady) return@LaunchedEffect

        // 若新旧视口的气泡 ID 集合完全一致，直接复用现有 Marker，小幅平移零闪烁
        if (clusterMarkers.size == clusters.size && clusters.all { it.id in clusterMarkers }) {
            return@LaunchedEffect
        }

        clusterMarkers.values.forEach { runCatching { it.remove() } }
        clusterMarkers.clear()
        markerToCluster.clear()
        highlightedIdRef[0] = selectedClusterId

        val needBuild = ArrayList<Pair<TrailPhotoCluster, Marker>>(clusters.size)
        for (c in clusters) {
            val isSel = c.id == selectedClusterId
            val coverPath = c.coverPhoto.key
            val cachedIcon = TrailPhotoPinRenderer.getCached(
                coverKey = coverPath,
                count = c.totalPhotos,
                selected = isSel,
                isStart = c.isStart,
                isEnd = c.isEnd,
                density = density.density
            )
            val initIcon = cachedIcon ?: TrailPhotoPinRenderer.buildPhotoPin(
                coverKey = null,
                photo = null,
                count = c.totalPhotos,
                selected = isSel,
                isStart = c.isStart,
                isEnd = c.isEnd,
                density = density.density
            )
            val opts = MarkerOptions()
                .position(wgsToGcjLatLng(c.wgs))
                .anchor(0.5f, 0.5f)
                .zIndex(if (isSel) 20f else 5f + c.stopIndex * 0.001f)
            initIcon?.let { opts.icon(it) }
            val marker = runCatching { map.addMarker(opts) }.getOrNull() ?: continue
            runCatching { marker.isInfoWindowEnable = false }
            clusterMarkers[c.id] = marker
            markerToCluster[marker] = c
            if (cachedIcon == null) {
                needBuild.add(c to marker)
            }
        }

        for ((c, marker) in needBuild) {
            if (!isActive) break
            val bmp = ImageLoader.peek(c.coverPhoto.key, 160)?.asAndroidBitmap()
                ?: ImageLoader.load(c.coverPhoto.key, 160)?.asAndroidBitmap()
                ?: continue
            val isSel = c.id == selectedClusterId
            val icon = withContext(Dispatchers.Default) {
                TrailPhotoPinRenderer.buildPhotoPin(
                    coverKey = c.coverPhoto.key,
                    photo = bmp,
                    count = c.totalPhotos,
                    selected = isSel,
                    isStart = c.isStart,
                    isEnd = c.isEnd,
                    density = density.density
                )
            }
            if (icon != null && clusterMarkers[c.id] === marker) {
                runCatching { marker.setIcon(icon) }
            }
        }
    }

    // ---- 效果 3：点击选中高亮（只刷新前后 2 个 Marker，绝不重绘折线或其他气泡） ----
    LaunchedEffect(selectedClusterId) {
        val prevId = highlightedIdRef[0]
        val nextId = selectedClusterId
        if (prevId == nextId) return@LaunchedEffect
        highlightedIdRef[0] = nextId

        suspend fun refreshMarker(id: String?, selected: Boolean) {
            if (id == null) return
            val marker = clusterMarkers[id] ?: return
            val c = latestClusters.firstOrNull { it.id == id } ?: return
            val bmp = ImageLoader.peek(c.coverPhoto.key, 160)?.asAndroidBitmap()
                ?: ImageLoader.load(c.coverPhoto.key, 160)?.asAndroidBitmap()
            val icon = withContext(Dispatchers.Default) {
                TrailPhotoPinRenderer.buildPhotoPin(
                    coverKey = c.coverPhoto.key,
                    photo = bmp,
                    count = c.totalPhotos,
                    selected = selected,
                    isStart = c.isStart,
                    isEnd = c.isEnd,
                    density = density.density
                )
            }
            if (icon != null && clusterMarkers[id] === marker) {
                runCatching {
                    marker.setIcon(icon)
                    marker.zIndex = if (selected) 20f else 5f + c.stopIndex * 0.001f
                }
            }
        }

        refreshMarker(prevId, selected = false)
        refreshMarker(nextId, selected = true)
    }

    // ---- 回放动态光点与已走高亮线 ----
    LaunchedEffect(playbackActive, playbackProgress, playbackTimeline) {
        val map = amapRef[0] ?: return@LaunchedEffect
        if (!playbackActive || playbackTimeline.size < 2) {
            playbackCursorRef[0]?.let { runCatching { it.remove() } }
            playbackCursorRef[0] = null
            playbackLineRef[0]?.let { runCatching { it.remove() } }
            playbackLineRef[0] = null
            return@LaunchedEffect
        }
        val exactIdx = playbackProgress.coerceIn(0f, 1f) * playbackTimeline.lastIndex
        val idx = exactIdx.toInt().coerceIn(0, playbackTimeline.lastIndex)
        val frac = exactIdx - idx
        val curPos = if (idx < playbackTimeline.lastIndex) {
            val a = playbackTimeline[idx]
            val b = playbackTimeline[idx + 1]
            LatLng(
                a.latitude + (b.latitude - a.latitude) * frac,
                a.longitude + (b.longitude - a.longitude) * frac
            )
        } else {
            playbackTimeline.last()
        }

        val subPts = ArrayList<LatLng>(idx + 2)
        for (i in 0..idx) subPts.add(playbackTimeline[i])
        subPts.add(curPos)

        val line = playbackLineRef[0]
        if (line == null) {
            playbackLineRef[0] = runCatching {
                map.addPolyline(
                    PolylineOptions()
                        .addAll(subPts)
                        .color(AndroidColor.parseColor("#2F6BFF"))
                        .width(with(density) { 5.dp.toPx() })
                        .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                        .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                        .zIndex(12f)
                )
            }.getOrNull()
        } else {
            runCatching { line.points = subPts }
        }

        val cursor = playbackCursorRef[0]
        if (cursor == null) {
            val icon = TrailPhotoPinRenderer.buildPlaybackCursor(density.density)
            val opts = MarkerOptions().position(curPos).anchor(0.5f, 0.5f).zIndex(25f)
            icon?.let { opts.icon(it) }
            playbackCursorRef[0] = runCatching { map.addMarker(opts) }.getOrNull()
        } else {
            runCatching { cursor.position = curPos }
        }
    }

    // ---- 整体全屏容器 ----
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(appColors.surfaceChrome)
    ) {
        // 1. 全屏底层高德地图
        when {
            !MapConfig.keyReady -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("尚未配置高德地图 Key，无法显示地图足迹", color = appColors.text2, fontSize = AppText.Primary)
                }
            }
            crashedBefore && !forceRetry -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("上次打开地图时发生异常", color = appColors.text1, fontSize = AppText.Primary)
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(AppRadius.ctrl),
                        color = appColors.primary,
                        modifier = Modifier.clickable {
                            prefs.edit().putBoolean(TRAIL_KEY_INFLIGHT, false).apply()
                            crashedBefore = false
                            forceRetry = true
                        }
                    ) {
                        Text(
                            "重试加载地图",
                            color = Color.White,
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            !consented -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(AppRadius.sheet),
                        color = appColors.surfaceCard,
                        shadowElevation = 8.dp,
                        border = BorderStroke(0.5.dp, appColors.line),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text("地图隐私授权", fontSize = AppText.Title, fontWeight = FontWeight.Medium, color = appColors.text1)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "地图足迹使用高德地图 SDK 渲染底图与路线规划，仅在您查看地图时使用。",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = appColors.text2
                            )
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(AppRadius.ctrl),
                                    color = appColors.surfaceChrome,
                                    modifier = Modifier.weight(1f).clickable(onClick = onClose)
                                ) {
                                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            "取消",
                                            color = appColors.text2,
                                            fontSize = AppText.Primary,
                                            lineHeight = AppText.PrimaryLine,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(AppRadius.ctrl),
                                    color = appColors.primary,
                                    modifier = Modifier.weight(1f).clickable {
                                        prefs.edit().putBoolean(TRAIL_KEY_CONSENT, true).apply()
                                        consented = true
                                    }
                                ) {
                                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            "同意并进入",
                                            color = Color.White,
                                            fontSize = AppText.Primary,
                                            lineHeight = AppText.PrimaryLine,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            failure != null -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(failure ?: "", color = appColors.danger, fontSize = AppText.Secondary)
                }
            }
            !mapSettled -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(appColors.surfaceChrome)
                )
            }
            else -> {
                Box(Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { viewCtx ->
                            val holder = FrameLayout(viewCtx)
                            prefs.edit().putBoolean(TRAIL_KEY_INFLIGHT, true).apply()
                            val mv = runCatching { MapCore.obtain(viewCtx, activity) }.getOrElse {
                                failure = "地图初始化失败：${it.message}"
                                null
                            }
                            prefs.edit().putBoolean(TRAIL_KEY_INFLIGHT, false).apply()
                            if (mv != null) {
                                MapCore.claim(ownerToken, activity)
                                (mv.parent as? ViewGroup)?.removeView(mv)
                                holder.addView(
                                    mv,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                                val map = mv.map
                                amapRef[0] = map
                                runCatching {
                                    map.clear()
                                    map.uiSettings.isZoomControlsEnabled = false
                                    map.uiSettings.isCompassEnabled = false
                                    map.uiSettings.isScaleControlsEnabled = true
                                    map.uiSettings.isRotateGesturesEnabled = true
                                    map.uiSettings.isTiltGesturesEnabled = true
                                    map.mapType = when (mapStyle) {
                                        TrailMapStyle.NORMAL -> AMap.MAP_TYPE_NORMAL
                                        TrailMapStyle.SATELLITE -> AMap.MAP_TYPE_SATELLITE
                                        TrailMapStyle.NIGHT -> AMap.MAP_TYPE_NIGHT
                                    }
                                    map.setOnMapLoadedListener {
                                        MapCore.loadedOnce = true
                                        mapLoaded = true
                                    }
                                    map.setOnMarkerClickListener { marker ->
                                        val c = markerToCluster[marker]
                                        if (c != null) {
                                            playbackActive = false
                                            playbackPlaying = false
                                            stopsSheetOpen = false
                                            selectedClusterSnap = c
                                            selectedClusterId = c.id
                                            focusPoint(c.wgs, minZoom = maxOf(mapZoom, 12.5f))
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    map.setOnMapClickListener {
                                        if (selectedClusterId != null) {
                                            selectedClusterId = null
                                            selectedClusterSnap = null
                                        }
                                    }
                                    map.setOnCameraChangeListener(object : AMap.OnCameraChangeListener {
                                        override fun onCameraChange(pos: CameraPosition?) = Unit
                                        override fun onCameraChangeFinish(pos: CameraPosition?) {
                                            val z = pos?.zoom ?: return
                                            mapZoom = z
                                            viewportTick++
                                        }
                                    })
                                    fitAllBounds(animate = false)
                                }
                                amapReadyTick++
                            }
                            holder
                        }
                    )
                    if (mapCovered) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = mapCoverAlpha.value }
                                .background(appColors.surfaceChrome)
                        )
                    }
                }
            }
        }

        // 2. 顶部极浅可读性渐变遮罩（不影响点击）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
        )

        // 3. 顶部悬浮胶囊栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FloatingCircleButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = appColors.text1,
                    modifier = Modifier.size(AppSize.topBarIcon)
                )
            }
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = CircleShape,
                color = appColors.surfaceCard.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                border = BorderStroke(0.5.dp, appColors.line),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onTimeRange)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = track.title.ifBlank { "地图足迹" },
                        fontSize = AppText.Title,
                        lineHeight = AppText.TitleLine,
                        fontWeight = FontWeight.Medium,
                        color = appColors.text1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateRangeText ?: track.dateRangeText,
                        style = AppTnum.micro,
                        color = appColors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box {
                FloatingCircleButton(onClick = { moreMenuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "更多",
                        tint = appColors.text1,
                        modifier = Modifier.size(AppSize.topBarIcon)
                    )
                }
                AppDropdownMenu(
                    expanded = moreMenuOpen,
                    onDismissRequest = { moreMenuOpen = false }
                ) {
                    AppDropdownMenuItem(
                        text = "时间范围筛选",
                        onClick = {
                            moreMenuOpen = false
                            onTimeRange()
                        }
                    )
                    AppDropdownMenuItem(
                        text = "导入 GPX 轨迹",
                        onClick = {
                            moreMenuOpen = false
                            gpxPickerLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
                        }
                    )
                    if (importedGpx != null) {
                        AppDropdownMenuItem(
                            text = "清除导入轨迹",
                            danger = true,
                            onClick = {
                                moreMenuOpen = false
                                importedGpx = null
                                gpxMatchedUnlocated = 0
                                onToast("已清除外部轨迹")
                            }
                        )
                    }
                    AppDropdownMenuItem(
                        text = "导出 GPX 轨迹",
                        onClick = {
                            moreMenuOpen = false
                            onExportGpx()
                        }
                    )
                    if (unlocatedCount > 0 && onFixMissingGps != null) {
                        AppDropdownDivider()
                        AppDropdownMenuItem(
                            text = "补全未定位（$unlocatedCount 张）",
                            onClick = {
                                moreMenuOpen = false
                                onFixMissingGps()
                            }
                        )
                    }
                }
            }
        }

        // 4. 右侧悬浮竖排地图控制工具条（底图 / 连线模式 / 全景复位）
        Surface(
            shape = RoundedCornerShape(AppRadius.card),
            color = appColors.surfaceCard.copy(alpha = 0.94f),
            shadowElevation = 4.dp,
            border = BorderStroke(0.5.dp, appColors.line),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 68.dp, end = 12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(54.dp)
            ) {
                MapToolPillItem(
                    label = when (mapStyle) {
                        TrailMapStyle.NORMAL -> "标准"
                        TrailMapStyle.SATELLITE -> "卫星"
                        TrailMapStyle.NIGHT -> "暗夜"
                    },
                    active = mapStyle != TrailMapStyle.NORMAL,
                    onClick = {
                        val next = when (mapStyle) {
                            TrailMapStyle.NORMAL -> TrailMapStyle.SATELLITE
                            TrailMapStyle.SATELLITE -> TrailMapStyle.NIGHT
                            TrailMapStyle.NIGHT -> TrailMapStyle.NORMAL
                        }
                        mapStyle = next
                        prefs.edit().putString(TRAIL_KEY_STYLE, next.name).apply()
                    }
                )
                AppDivider()
                MapToolPillItem(
                    label = when (lineMode) {
                        TrailLineMode.SMART_ARC -> "弧线"
                        TrailLineMode.ROAD_SNAP -> "贴路"
                        TrailLineMode.OFF -> "仅图"
                    },
                    active = lineMode != TrailLineMode.OFF,
                    loading = roadLoading,
                    onClick = {
                        val next = when (lineMode) {
                            TrailLineMode.SMART_ARC -> TrailLineMode.ROAD_SNAP
                            TrailLineMode.ROAD_SNAP -> TrailLineMode.OFF
                            TrailLineMode.OFF -> TrailLineMode.SMART_ARC
                        }
                        lineMode = next
                        prefs.edit().putString(TRAIL_KEY_LINE_MODE, next.name).apply()
                        if (next == TrailLineMode.ROAD_SNAP) {
                            onToast("正在按需贴合公路/步行路线…")
                        }
                    }
                )
                AppDivider()
                MapToolPillItem(
                    label = "全景",
                    active = false,
                    onClick = {
                        selectedClusterId = null
                        fitAllBounds(animate = true)
                    }
                )
            }
        }

        // 5. 底部悬浮交互区域（概览卡 / 停留点照片预览卡 / 回放控制条，统一同心圆角与下沉边距）
        val barMetrics = rememberFloatingBarMetrics()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(
                    start = barMetrics.horizontalMargin,
                    end = barMetrics.horizontalMargin,
                    top = 8.dp,
                    bottom = barMetrics.bottomMargin
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 导入 GPX 提示条
            importedGpx?.let { gpx ->
                if (!playbackActive && selectedCluster == null) {
                    Surface(
                        shape = RoundedCornerShape(AppRadius.ctrl),
                        color = appColors.badgeSuccessFg.copy(alpha = 0.94f),
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append("GPX：${gpx.name} · ${TrailGeometry.formatDistance(gpx.totalMeters)}")
                                    if (gpxMatchedUnlocated > 0) append(" · 覆盖 $gpxMatchedUnlocated 张无定位")
                                },
                                color = Color.White,
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "清除",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                fontWeight = FontWeight.Normal,
                                modifier = Modifier.clickable {
                                    importedGpx = null
                                    gpxMatchedUnlocated = 0
                                }
                            )
                        }
                    }
                }
            }

            // 按天筛选横向胶囊（多天行程才显示）
            if (!playbackActive && selectedCluster == null && dayBuckets.size > 1) {
                DayFilterChipsRow(
                    buckets = dayBuckets,
                    selectedDate = selectedDate,
                    onSelect = { d ->
                        selectedDate = d
                        selectedClusterId = null
                    }
                )
            }

            // 主底卡：回放条 / 停留点照片卡 / 概览统计卡
            AnimatedContent(
                targetState = when {
                    playbackActive -> "playback"
                    selectedCluster != null -> "stop_${selectedCluster.id}"
                    else -> "overview"
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "trail_bottom_card"
            ) { modeKey ->
                when {
                    modeKey == "playback" -> {
                        val curPhoto = activeTrack.photos.getOrNull(playbackPhotoIndex)
                        TrailPlaybackCard(
                            currentPhoto = curPhoto,
                            progress = playbackProgress,
                            playing = playbackPlaying,
                            speed = playbackSpeed,
                            onProgressChange = { v ->
                                playbackPlaying = false
                                playbackProgress = v
                            },
                            onTogglePlay = {
                                if (playbackProgress >= 1f) playbackProgress = 0f
                                playbackPlaying = !playbackPlaying
                            },
                            onCycleSpeed = {
                                playbackSpeed = when (playbackSpeed) {
                                    1f -> 2f
                                    2f -> 4f
                                    else -> 1f
                                }
                            },
                            onOpenPhoto = { key ->
                                val keys = activeTrack.photos.map { it.key }
                                val idx = keys.indexOf(key).coerceAtLeast(0)
                                onOpenPhoto(keys, idx)
                            },
                            onExit = {
                                playbackActive = false
                                playbackPlaying = false
                            }
                        )
                    }
                    selectedCluster != null -> {
                        val idxInClusters = clusters.indexOfFirst { it.id == selectedCluster.id }
                        val placeKey = "${selectedCluster.wgs.lat},${selectedCluster.wgs.lon}"
                        StopPhotoPreviewCard(
                            cluster = selectedCluster,
                            placeName = placeNames[placeKey],
                            hasPrev = idxInClusters > 0,
                            hasNext = idxInClusters in 0 until clusters.lastIndex,
                            onPrev = {
                                val prev = clusters.getOrNull(idxInClusters - 1) ?: return@StopPhotoPreviewCard
                                selectedClusterSnap = prev
                                selectedClusterId = prev.id
                                focusPoint(prev.wgs)
                            },
                            onNext = {
                                val next = clusters.getOrNull(idxInClusters + 1) ?: return@StopPhotoPreviewCard
                                selectedClusterSnap = next
                                selectedClusterId = next.id
                                focusPoint(next.wgs)
                            },
                            onClose = {
                                selectedClusterId = null
                                selectedClusterSnap = null
                            },
                            onOpenPhoto = { photoIdx ->
                                onOpenPhoto(selectedCluster.photos.map { it.key }, photoIdx)
                            }
                        )
                    }
                    else -> {
                        TrailOverviewCard(
                            stats = stats,
                            canPlay = activeTrack.photos.size >= 2,
                            onPlay = {
                                selectedClusterId = null
                                playbackProgress = 0f
                                playbackActive = true
                                playbackPlaying = true
                            },
                            onOpenStopsList = { stopsSheetOpen = true }
                        )
                    }
                }
            }
        }

        // 6. 足迹停留点时间线抽屉（全列表浏览，点击某处飞镜直达）
        AnimatedVisibility(
            visible = stopsSheetOpen,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable { stopsSheetOpen = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(topStart = AppRadius.sheet, topEnd = AppRadius.sheet),
                    color = appColors.surfaceCard,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .align(Alignment.BottomCenter)
                        .clickable(enabled = false) {}
                ) {
                    Column(Modifier.navigationBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "足迹地点（${activeTrack.stops.size} 处）",
                                fontSize = AppText.Primary,
                                fontWeight = FontWeight.Medium,
                                color = appColors.text1,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "关闭",
                                tint = appColors.text3,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { stopsSheetOpen = false }
                            )
                        }
                        AppDivider()
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(activeTrack.stops) { index, stop ->
                                val key = "${stop.wgs.lat},${stop.wgs.lon}"
                                val place = placeNames[key]
                                val cover = stop.photos.first()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            stopsSheetOpen = false
                                            val matched = clusters.firstOrNull { c ->
                                                c.photos.any { it.key == cover.key }
                                            }
                                            selectedClusterId = matched?.id
                                            focusPoint(stop.wgs, minZoom = 14.5f)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(AppRadius.icon))
                                            .background(appColors.surfaceChrome)
                                    ) {
                                        val bmp = rememberImage(cover.key, ImageLoader.THUMB_PX)
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = cover.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${place ?: Geo.formatHemi(stop.wgs)}",
                                            fontSize = AppText.Primary,
                                            lineHeight = AppText.PrimaryLine,
                                            fontWeight = FontWeight.Medium,
                                            color = appColors.text1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = TrailTrack.caption(stop),
                                            fontSize = AppText.Secondary,
                                            lineHeight = AppText.SecondaryLine,
                                            color = appColors.text3,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${stop.photos.size} 张",
                                        style = AppTnum.secondary,
                                        color = appColors.text3
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildPlaybackPoints(
    track: TrailTrack.Track,
    lineMode: TrailLineMode,
    roadRoutes: Map<String, List<LatLng>>
): List<LatLng> {
    val simplified = TrailGeometry.simplifyStopsForLine(track.stops, maxStops = 100)
    if (simplified.isEmpty()) return emptyList()
    if (simplified.size == 1) return listOf(wgsToGcjLatLng(simplified[0]))
    val out = ArrayList<LatLng>(simplified.size * 10)
    for (i in 0 until simplified.lastIndex) {
        val from = simplified[i]
        val to = simplified[i + 1]
        val legKey = "${from.lat},${from.lon}->${to.lat},${to.lon}"
        val pts = when {
            lineMode == TrailLineMode.ROAD_SNAP && roadRoutes[legKey] != null -> roadRoutes[legKey]!!
            Geo.distanceMeters(from, to) <= TrailGeometry.SOLID_LEG_MAX_METERS ->
                listOf(wgsToGcjLatLng(from), wgsToGcjLatLng(to))
            else -> TrailGeometry.buildArcPoints(from, to, steps = 12).map { wgsToGcjLatLng(it) }
        }
        pts.forEachIndexed { idx, ll ->
            if (i == 0 || idx > 0) out.add(ll)
        }
    }
    return out
}

@Composable
private fun FloatingCircleButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val appColors = AppColor.colors
    Surface(
        shape = CircleShape,
        color = appColors.surfaceCard.copy(alpha = 0.94f),
        shadowElevation = 4.dp,
        border = BorderStroke(0.5.dp, appColors.line),
        modifier = Modifier
            .size(AppSize.iconButton)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@Composable
private fun MapToolPillItem(
    label: String,
    active: Boolean,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val appColors = AppColor.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                strokeWidth = 1.8.dp,
                color = appColors.primary,
                modifier = Modifier.size(15.dp)
            )
        } else {
            Text(
                text = label,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                fontWeight = FontWeight.Normal,
                color = if (active) appColors.primary else appColors.text2
            )
        }
    }
}

@Composable
private fun DayFilterChipsRow(
    buckets: List<TrailDayBucket>,
    selectedDate: LocalDate?,
    onSelect: (LocalDate?) -> Unit
) {
    val appColors = AppColor.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        DayPill(
            text = "全部",
            selected = selectedDate == null,
            onClick = { onSelect(null) }
        )
        buckets.forEach { b ->
            DayPill(
                text = "${b.label} · ${b.photoCount}",
                selected = selectedDate == b.date,
                onClick = { onSelect(if (selectedDate == b.date) null else b.date) }
            )
        }
    }
}

@Composable
private fun DayPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val appColors = AppColor.colors
    Surface(
        shape = RoundedCornerShape(AppRadius.sheet),
        color = if (selected) appColors.primary else appColors.surfaceCard.copy(alpha = 0.94f),
        shadowElevation = 2.dp,
        border = if (selected) null else BorderStroke(0.5.dp, appColors.line),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = text,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Normal,
            color = if (selected) Color.White else appColors.text2,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun TrailOverviewCard(
    stats: com.alpher.phototime.location.TrailStats,
    canPlay: Boolean,
    onPlay: () -> Unit,
    onOpenStopsList: () -> Unit
) {
    val appColors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    LiquidGlassSurface(
        shape = RoundedCornerShape(barMetrics.cornerRadius),
        shadowElevation = barMetrics.shadowElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricCell(value = "${stats.photoCount}", label = "照片", modifier = Modifier.weight(1f))
                MetricCell(value = "${stats.stopCount}", label = "地点", modifier = Modifier.weight(1f))
                MetricCell(
                    value = if (stats.dayCount > 0) "${stats.dayCount} 天" else "—",
                    label = "跨度",
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    value = TrailGeometry.formatDistance(stats.estimatedMeters),
                    label = "估算里程",
                    modifier = Modifier.weight(1.2f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(AppRadius.ctrl),
                    color = appColors.surfaceChrome,
                    border = BorderStroke(0.5.dp, appColors.line),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenStopsList)
                ) {
                    Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "足迹列表",
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            fontWeight = FontWeight.SemiBold,
                            color = appColors.text1
                        )
                    }
                }
                if (canPlay) {
                    Surface(
                        shape = RoundedCornerShape(AppRadius.ctrl),
                        color = appColors.primary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onPlay)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SolidPlayIcon(tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "播放足迹",
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(value: String, label: String, modifier: Modifier = Modifier) {
    val appColors = AppColor.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = AppTnum.primary,
            fontWeight = FontWeight.Medium,
            color = appColors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            color = appColors.text3
        )
    }
}

@Composable
private fun StopPhotoPreviewCard(
    cluster: TrailPhotoCluster,
    placeName: String?,
    hasPrev: Boolean,
    hasNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    onOpenPhoto: (index: Int) -> Unit
) {
    val appColors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    LiquidGlassSurface(
        shape = RoundedCornerShape(barMetrics.cornerRadius),
        shadowElevation = barMetrics.shadowElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = placeName ?: Geo.formatHemi(cluster.wgs),
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = appColors.text1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${TrailGeometry.formatClusterTimeRange(cluster)} · ${cluster.totalPhotos} 张",
                        style = AppTnum.secondary,
                        color = appColors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasPrev || hasNext) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "上一处",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = if (hasPrev) appColors.primary else appColors.text4,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppRadius.badge))
                                .clickable(enabled = hasPrev, onClick = onPrev)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "下一处",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = if (hasNext) appColors.primary else appColors.text4,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppRadius.badge))
                                .clickable(enabled = hasNext, onClick = onNext)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "关闭",
                    tint = appColors.text3,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onClose)
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(cluster.photos) { idx, photo ->
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(AppRadius.icon))
                            .background(appColors.surfaceChrome)
                            .clickable { onOpenPhoto(idx) }
                    ) {
                        val bmp = rememberImage(photo.key, ImageLoader.THUMB_PX)
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = photo.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrailPlaybackCard(
    currentPhoto: TrailTrack.Photo?,
    progress: Float,
    playing: Boolean,
    speed: Float,
    onProgressChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onCycleSpeed: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onExit: () -> Unit
) {
    val appColors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    LiquidGlassSurface(
        shape = RoundedCornerShape(barMetrics.cornerRadius),
        shadowElevation = barMetrics.shadowElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentPhoto != null) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(AppRadius.icon))
                            .background(appColors.surfaceChrome)
                            .clickable { onOpenPhoto(currentPhoto.key) }
                    ) {
                        val bmp = rememberImage(currentPhoto.key, ImageLoader.THUMB_PX)
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = currentPhoto.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = currentPhoto.time?.format(PLAYBACK_TIME_FMT) ?: "足迹回放",
                            style = AppTnum.primary,
                            fontWeight = FontWeight.Medium,
                            color = appColors.text1,
                            maxLines = 1
                        )
                        Text(
                            text = currentPhoto.name,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = appColors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text("足迹回放", color = appColors.text1, modifier = Modifier.weight(1f))
                }
                Text(
                    text = "${speed.toInt()}x",
                    style = AppTnum.micro,
                    fontWeight = FontWeight.Normal,
                    color = appColors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(AppRadius.icon))
                        .background(appColors.surfaceChrome)
                        .clickable(onClick = onCycleSpeed)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = appColors.primary,
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onTogglePlay)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        if (playing) {
                            SolidStopIcon(tint = Color.White, modifier = Modifier.size(12.dp))
                        } else {
                            SolidPlayIcon(tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "退出回放",
                    tint = appColors.text3,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onExit)
                )
            }
            Slider(
                value = progress.coerceIn(0f, 1f),
                onValueChange = onProgressChange,
                colors = SliderDefaults.colors(
                    thumbColor = appColors.primary,
                    activeTrackColor = appColors.primary,
                    inactiveTrackColor = appColors.line
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
            )
        }
    }
}
