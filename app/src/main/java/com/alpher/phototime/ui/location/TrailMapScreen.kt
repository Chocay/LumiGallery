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
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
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
import com.alpher.phototime.location.TrailFilterDimension
import com.alpher.phototime.location.TrailGeometry
import com.alpher.phototime.location.TrailLineMode
import com.alpher.phototime.location.TrailMapStyle
import com.alpher.phototime.location.TrailPhotoCluster
import com.alpher.phototime.location.TrailSpaceFilter
import com.alpher.phototime.location.TrailTimeFilter
import com.alpher.phototime.location.TrailTrack
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.ui.components.rememberFloatingBarMetrics
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppText
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import java.time.ZoneId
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

    // ---- 分层时间 + 空间双维度筛选（后台线程过滤，万张照片零阻塞） ----
    val dayBuckets = remember(track) { TrailGeometry.buildDayBuckets(track) }
    val monthBuckets = remember(track) { TrailGeometry.buildMonthBuckets(track) }
    var timeFilter by remember(track) { mutableStateOf<TrailTimeFilter>(TrailTimeFilter.All) }
    var spaceFilter by remember(track) { mutableStateOf<TrailSpaceFilter>(TrailSpaceFilter.All) }
    var activeTrack by remember(track) { mutableStateOf(track) }
    val placeNames = remember { mutableStateMapOf<String, String>() }
    var regionResolving by remember { mutableStateOf(false) }

    LaunchedEffect(track, timeFilter, spaceFilter, placeNames.size) {
        val tf = timeFilter
        val sf = spaceFilter
        if (tf == TrailTimeFilter.All && sf == TrailSpaceFilter.All) {
            activeTrack = track
        } else {
            val namesSnap = if (sf is TrailSpaceFilter.Region) HashMap(placeNames) else emptyMap()
            activeTrack = withContext(Dispatchers.Default) {
                val byTime = TrailGeometry.filterByTime(track, tf)
                TrailGeometry.filterBySpace(byTime, sf, namesSnap)
            }
        }
    }
    val stats = remember(activeTrack) { TrailGeometry.computeStats(activeTrack) }

    // ---- 地图与交互状态 ----
    val amapRef = remember { arrayOfNulls<AMap>(1) }
    val mapHolderRef = remember { arrayOfNulls<FrameLayout>(1) }
    val ownerToken = remember { Any() }
    var mapZoom by remember { mutableFloatStateOf(11f) }
    var viewportTick by remember { mutableIntStateOf(0) }
    var selectedClusterId by remember(activeTrack) { mutableStateOf<String?>(null) }
    var selectedClusterSnap by remember(activeTrack) { mutableStateOf<TrailPhotoCluster?>(null) }
    var stopsSheetOpen by remember { mutableStateOf(false) }
    var filterSheetOpen by remember { mutableStateOf(false) }
    var filterSheetDimension by remember { mutableStateOf(TrailFilterDimension.TIME) }
    var layersSheetOpen by remember { mutableStateOf(false) }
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

    // ---- 地名异步解析缓存（供停留点卡片、足迹列表与空间筛选复用） ----
    // 进入页面时零网络成本同步预热本地已缓存的地名
    LaunchedEffect(track) {
        val cached = withContext(Dispatchers.IO) {
            val out = LinkedHashMap<String, String>()
            for (st in track.stops) {
                val key = "${st.wgs.lat},${st.wgs.lon}"
                if (key in out) continue
                GeoCoder.peek(ctx, st.wgs)?.let { out[key] = it }
            }
            out
        }
        cached.forEach { (k, v) -> if (k !in placeNames) placeNames[k] = v }
    }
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
    // 打开筛选抽屉时按 ~5km 空间网格挑代表停留点解析城市，快速补齐空间筛选列表
    LaunchedEffect(filterSheetOpen, track) {
        if (!filterSheetOpen) {
            regionResolving = false
            return@LaunchedEffect
        }
        val unresolved = ArrayList<TrailTrack.Stop>()
        val seenCells = HashSet<String>()
        for (st in track.stops) {
            val key = "${st.wgs.lat},${st.wgs.lon}"
            if (key in placeNames) continue
            val cell = "${(st.wgs.lat * 20).toInt()},${(st.wgs.lon * 20).toInt()}"
            if (seenCells.add(cell)) {
                unresolved.add(st)
                if (unresolved.size >= 24) break
            }
        }
        if (unresolved.isEmpty()) {
            regionResolving = false
            return@LaunchedEffect
        }
        regionResolving = true
        try {
            for (st in unresolved) {
                if (!isActive) break
                val key = "${st.wgs.lat},${st.wgs.lon}"
                if (key in placeNames) continue
                val resolved = withContext(Dispatchers.IO) { GeoCoder.resolve(ctx, st.wgs) }
                if (!resolved.isNullOrBlank()) {
                    placeNames[key] = resolved
                    // 将同一 ~5km 网格内未缓存地名的临近停留点同步归入同一区域，避免重复请求
                    val cellLat = (st.wgs.lat * 20).toInt()
                    val cellLon = (st.wgs.lon * 20).toInt()
                    for (other in track.stops) {
                        val oKey = "${other.wgs.lat},${other.wgs.lon}"
                        if (oKey !in placeNames &&
                            (other.wgs.lat * 20).toInt() == cellLat &&
                            (other.wgs.lon * 20).toInt() == cellLon
                        ) {
                            placeNames[oKey] = resolved
                        }
                    }
                }
            }
        } finally {
            regionResolving = false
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
    var playbackFollowCamera by remember { mutableStateOf(true) }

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
            filterSheetOpen -> filterSheetOpen = false
            layersSheetOpen -> layersSheetOpen = false
            stopsSheetOpen -> stopsSheetOpen = false
            playbackActive -> {
                playbackActive = false
                playbackPlaying = false
            }
            selectedClusterId != null -> {
                selectedClusterId = null
                selectedClusterSnap = null
            }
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

    // ---- 地图图层同步（底图样式、路线、导入 GPX、照片聚合气泡） ----
    val markerToCluster = remember { IdentityHashMap<Marker, TrailPhotoCluster>() }
    val clusterMarkers = remember { LinkedHashMap<String, Marker>() }
    val drawnPolylines = remember { ArrayList<Polyline>() }
    val playbackCursorRef = remember { arrayOfNulls<Marker>(1) }
    val playbackLineRef = remember { arrayOfNulls<Polyline>(1) }
    val latestClusters by rememberUpdatedState(clusters)

    fun attachMapViewToHolder(holder: FrameLayout, fitInitial: Boolean) {
        prefs.edit().putBoolean(TRAIL_KEY_INFLIGHT, true).apply()
        val mv = runCatching { MapCore.obtain(holder.context, activity) }.getOrElse {
            failure = "地图初始化失败：${it.message}"
            null
        }
        prefs.edit().putBoolean(TRAIL_KEY_INFLIGHT, false).apply()
        if (mv == null) return
        if (mv.parent !== holder) {
            (mv.parent as? ViewGroup)?.removeView(mv)
            holder.removeAllViews()
            holder.addView(
                mv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        MapCore.claim(ownerToken, activity)
        val map = mv.map
        amapRef[0] = map
        // 重新绑定地图时清掉旧引用，强制重绘全部折线与照片气泡
        clusterMarkers.clear()
        markerToCluster.clear()
        drawnPolylines.clear()
        playbackCursorRef[0] = null
        playbackLineRef[0] = null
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
            if (fitInitial) fitAllBounds(animate = false)
        }
        amapReadyTick++
    }

    // ---- 生命周期管理（切后台仅 pause 不 detach，跨页返回若 MapView 被借走则自动重新挂载） ----
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev ->
            when (ev) {
                Lifecycle.Event.ON_RESUME -> {
                    if (consented && !crashedBefore && mapSettled) {
                        val holder = mapHolderRef[0]
                        val cur = MapCore.current
                        if (holder != null && (cur == null || cur.parent !== holder)) {
                            attachMapViewToHolder(holder, fitInitial = false)
                        } else {
                            MapCore.claim(ownerToken, activity)
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (MapCore.isOwner(ownerToken)) {
                        MapCore.pause()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            MapCore.releaseIfOwner(ownerToken)
        }
    }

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

    // 切换时间/空间筛选或首次加载完毕时自动缩放视野
    LaunchedEffect(activeTrack, importedGpx, overlayReady, amapReadyTick) {
        if (!overlayReady || amapReadyTick == 0) return@LaunchedEffect
        fitAllBounds(
            animate = timeFilter != TrailTimeFilter.All ||
                spaceFilter != TrailSpaceFilter.All ||
                importedGpx != null
        )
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
        if (playbackFollowCamera && playbackPlaying) {
            runCatching { map.moveCamera(CameraUpdateFactory.newLatLng(curPos)) }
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
                            mapHolderRef[0] = holder
                            attachMapViewToHolder(holder, fitInitial = true)
                            holder
                        },
                        update = { holder ->
                            mapHolderRef[0] = holder
                            val cur = MapCore.current
                            if (cur == null || cur.parent !== holder) {
                                attachMapViewToHolder(holder, fitInitial = false)
                            }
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

        val timeFilterLabel = remember(timeFilter, dateRangeText, track.dateRangeText) {
            TrailGeometry.formatTimeFilterLabel(
                filter = timeFilter,
                fallbackDateRange = dateRangeText ?: track.dateRangeText
            )
        }
        val combinedFilterLabel = remember(timeFilter, spaceFilter, dateRangeText, track.dateRangeText) {
            TrailGeometry.formatCombinedFilterLabel(
                timeFilter = timeFilter,
                spaceFilter = spaceFilter,
                fallbackDateRange = dateRangeText ?: track.dateRangeText
            )
        }
        val isAnyFiltered = timeFilter != TrailTimeFilter.All || spaceFilter != TrailSpaceFilter.All
        val regionBuckets = remember(track, placeNames.size) {
            TrailGeometry.buildRegionBuckets(track, placeNames)
        }
        val olderStepFilter = remember(timeFilter, dayBuckets, monthBuckets) {
            TrailGeometry.stepTimeFilter(timeFilter, older = true, dayBuckets = dayBuckets, monthBuckets = monthBuckets)
        }
        val newerStepFilter = remember(timeFilter, dayBuckets, monthBuckets) {
            TrailGeometry.stepTimeFilter(timeFilter, older = false, dayBuckets = dayBuckets, monthBuckets = monthBuckets)
        }

        // 2. 方案 A 顶栏：通透悬浮三段（左圆返回 + 中间紧凑筛选胶囊 + 右圆更多），不显示相册名
        TrailTopFloatingBar(
            filterLabel = combinedFilterLabel,
            isFiltered = isAnyFiltered,
            moreMenuOpen = moreMenuOpen,
            hasImportedGpx = importedGpx != null,
            unlocatedCount = unlocatedCount,
            hasFixMissingGps = onFixMissingGps != null,
            onClose = onClose,
            onOpenFilter = {
                filterSheetDimension = if (spaceFilter != TrailSpaceFilter.All && timeFilter == TrailTimeFilter.All) {
                    TrailFilterDimension.SPACE
                } else {
                    TrailFilterDimension.TIME
                }
                filterSheetOpen = true
            },
            onClearFilter = {
                timeFilter = TrailTimeFilter.All
                spaceFilter = TrailSpaceFilter.All
                selectedClusterId = null
                selectedClusterSnap = null
            },
            onOpenLayers = { layersSheetOpen = true },
            onMoreMenuOpenChange = { moreMenuOpen = it },
            onImportGpx = {
                gpxPickerLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
            },
            onClearGpx = {
                importedGpx = null
                gpxMatchedUnlocated = 0
                onToast("已清除外部轨迹")
            },
            onExportGpx = onExportGpx,
            onFixMissingGps = onFixMissingGps,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // 3. 右上角纯图标圆形玻璃浮钮（图层配置 + 全景复位）
        TrailTopRightControls(
            hasCustomLayers = mapStyle != TrailMapStyle.NORMAL || lineMode != TrailLineMode.SMART_ARC || importedGpx != null,
            roadLoading = roadLoading,
            onOpenLayers = { layersSheetOpen = true },
            onFitAll = {
                selectedClusterId = null
                selectedClusterSnap = null
                fitAllBounds(animate = true)
            },
            modifier = Modifier.align(Alignment.TopEnd)
        )

        // 4. 底部单层紧凑悬浮玻璃卡（概览卡 / 停留点照片预览卡 / 回放控制条）
        val barMetrics = rememberFloatingBarMetrics()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = barMetrics.bottomMargin
                )
        ) {
            AnimatedContent(
                targetState = when {
                    playbackActive -> "playback"
                    selectedCluster != null -> "stop_${selectedCluster.id}"
                    else -> "overview"
                },
                transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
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
                            followCamera = playbackFollowCamera,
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
                            onToggleFollow = {
                                playbackFollowCamera = !playbackFollowCamera
                                if (!playbackFollowCamera) fitAllBounds(animate = true)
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
                            timeFilter = timeFilter,
                            timeFilterLabel = timeFilterLabel,
                            spaceFilter = spaceFilter,
                            hasOlderStep = olderStepFilter != null,
                            hasNewerStep = newerStepFilter != null,
                            importedGpx = importedGpx,
                            gpxMatchedUnlocated = gpxMatchedUnlocated,
                            canPlay = activeTrack.photos.size >= 2,
                            onStepOlder = {
                                olderStepFilter?.let { next ->
                                    timeFilter = next
                                    selectedClusterId = null
                                    selectedClusterSnap = null
                                }
                            },
                            onStepNewer = {
                                newerStepFilter?.let { next ->
                                    timeFilter = next
                                    selectedClusterId = null
                                    selectedClusterSnap = null
                                }
                            },
                            onOpenTimeFilter = {
                                filterSheetDimension = TrailFilterDimension.TIME
                                filterSheetOpen = true
                            },
                            onOpenSpaceFilter = {
                                filterSheetDimension = TrailFilterDimension.SPACE
                                filterSheetOpen = true
                            },
                            onClearAllFilters = {
                                timeFilter = TrailTimeFilter.All
                                spaceFilter = TrailSpaceFilter.All
                                selectedClusterId = null
                                selectedClusterSnap = null
                            },
                            onOpenLayers = { layersSheetOpen = true },
                            onPlay = {
                                selectedClusterId = null
                                selectedClusterSnap = null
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

        // 5. 统一抽屉：时间 + 空间双维度筛选
        if (filterSheetOpen) {
            val currentViewportBoundsWgs = remember(viewportTick, amapReadyTick, filterSheetOpen) {
                runCatching {
                    val b = amapRef[0]?.projection?.visibleRegion?.latLngBounds ?: return@runCatching null
                    val sw = Geo.gcj02ToWgs84(GeoPoint(b.southwest.latitude, b.southwest.longitude))
                    val ne = Geo.gcj02ToWgs84(GeoPoint(b.northeast.latitude, b.northeast.longitude))
                    TrailSpaceFilter.Bounds(
                        minLat = minOf(sw.lat, ne.lat),
                        maxLat = maxOf(sw.lat, ne.lat),
                        minLon = minOf(sw.lon, ne.lon),
                        maxLon = maxOf(sw.lon, ne.lon),
                        label = "当前视野"
                    )
                }.getOrNull()
            }
            val viewportPhotoCount = remember(currentViewportBoundsWgs, track) {
                val b = currentViewportBoundsWgs ?: return@remember 0
                track.photos.count { p ->
                    p.wgs.lat in b.minLat..b.maxLat && p.wgs.lon in b.minLon..b.maxLon
                }
            }
            TrailFilterSheet(
                initialDimension = filterSheetDimension,
                totalPhotos = track.photos.size,
                totalStops = track.stops.size,
                dayBuckets = dayBuckets,
                monthBuckets = monthBuckets,
                regionBuckets = regionBuckets,
                regionResolving = regionResolving,
                viewportPhotoCount = viewportPhotoCount,
                currentTimeFilter = timeFilter,
                currentSpaceFilter = spaceFilter,
                customRangeText = dateRangeText,
                fallbackRangeText = track.dateRangeText,
                onSelectTimeFilter = { next ->
                    timeFilter = next
                    selectedClusterId = null
                    selectedClusterSnap = null
                },
                onSelectSpaceFilter = { next ->
                    spaceFilter = next
                    selectedClusterId = null
                    selectedClusterSnap = null
                },
                onApplyViewportFilter = {
                    val b = currentViewportBoundsWgs
                    if (b == null || viewportPhotoCount == 0) {
                        onToast("当前地图视野内没有足迹照片")
                    } else {
                        spaceFilter = b
                        selectedClusterId = null
                        selectedClusterSnap = null
                    }
                },
                onOpenCustomRange = onTimeRange,
                onDismiss = { filterSheetOpen = false }
            )
        }

        // 6. 统一抽屉：地图显示与图层配置（底图样式 + 轨迹连线 + 外部 GPX）
        if (layersSheetOpen) {
            TrailLayersSheet(
                mapStyle = mapStyle,
                lineMode = lineMode,
                roadLoading = roadLoading,
                importedGpx = importedGpx,
                gpxMatchedUnlocated = gpxMatchedUnlocated,
                onSelectStyle = { next ->
                    mapStyle = next
                    prefs.edit().putString(TRAIL_KEY_STYLE, next.name).apply()
                },
                onSelectLineMode = { next ->
                    lineMode = next
                    prefs.edit().putString(TRAIL_KEY_LINE_MODE, next.name).apply()
                    if (next == TrailLineMode.ROAD_SNAP) {
                        onToast("正在按需贴合公路/步行路线…")
                    }
                },
                onImportGpx = {
                    gpxPickerLauncher.launch(arrayOf("application/gpx+xml", "application/xml", "text/xml", "*/*"))
                },
                onClearGpx = {
                    importedGpx = null
                    gpxMatchedUnlocated = 0
                    onToast("已清除外部轨迹")
                },
                onDismiss = { layersSheetOpen = false }
            )
        }

        // 7. 统一抽屉：足迹地点时间线列表
        if (stopsSheetOpen) {
            TrailStopsSheet(
                stops = activeTrack.stops,
                placeNames = placeNames,
                onSelectStop = { index, stop ->
                    stopsSheetOpen = false
                    playbackActive = false
                    playbackPlaying = false
                    val cover = stop.photos.first()
                    val matched = clusters.firstOrNull { c ->
                        c.photos.any { it.key == cover.key }
                    }
                    val targetCluster = matched ?: TrailPhotoCluster(
                        id = "stop_${index}_${cover.key}",
                        stopIndex = index,
                        wgs = stop.wgs,
                        photos = stop.photos,
                        stopCount = 1,
                        isStart = index == 0,
                        isEnd = activeTrack.stops.size > 1 && index == activeTrack.stops.lastIndex
                    )
                    selectedClusterSnap = targetCluster
                    selectedClusterId = targetCluster.id
                    focusPoint(stop.wgs, minZoom = 14.5f)
                },
                onDismiss = { stopsSheetOpen = false }
            )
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
