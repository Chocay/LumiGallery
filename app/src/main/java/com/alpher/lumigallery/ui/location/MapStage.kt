package com.alpher.lumigallery.ui.location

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
import com.alpher.lumigallery.location.GeoCoder
import com.alpher.lumigallery.location.GpsEvidence
import com.alpher.lumigallery.location.MapConfig
import com.alpher.lumigallery.location.MapCore
import com.alpher.lumigallery.location.MapLaunch
import com.alpher.lumigallery.location.TrailTrack
import com.alpher.lumigallery.media.ImageLoader
import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.ui.components.AppAlertDialog
import com.alpher.lumigallery.ui.components.AppButton
import com.alpher.lumigallery.ui.components.AppButtonStyle
import com.alpher.lumigallery.ui.components.AppDivider
import com.alpher.lumigallery.ui.components.AppTextLink
import com.alpher.lumigallery.ui.components.AppTopBar
import com.alpher.lumigallery.ui.components.AppTopBarIconButton
import com.alpher.lumigallery.ui.components.AppTopBarTextAction
import com.alpher.lumigallery.ui.components.rememberFloatingBarMetrics
import com.alpher.lumigallery.ui.theme.AppColor
import com.alpher.lumigallery.ui.theme.AppRadius
import com.alpher.lumigallery.ui.theme.AppSize
import com.alpher.lumigallery.ui.theme.AppText
import com.alpher.lumigallery.ui.theme.AppTnum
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

/** 要在地图上打的一个点。坐标一律是 EXIF 原值（WGS-84），换算在内部做 */
data class MapPin(
    val label: String,
    val wgs: GeoPoint,
    /** 底部显示的补充说明，比如拍摄时间 */
    val subtitle: String? = null,
    /** 这张照片的路径：非 null 时底栏放缩略图，点它可返回详情页看这张 */
    val path: String? = null,
    /** 拍摄时间前后邻近的其他带坐标照片（用于在「拍摄位置」开关开启时一并显示在地图上） */
    val nearby: List<GpsEvidence.RefPoint> = emptyList()
)

/**
 * 落点预览用的点：一处地方一个，[count] 是落在这处的照片数。
 *
 * 和 [MapPin] 分开是因为语义不同：MapPin 是「这张照片在哪」（唯一、要精确），
 * MapDot 是「一批推断结果落到哪几处」（可以很多、用来一眼看形状）。
 */
data class MapDot(
    val wgs: GeoPoint,
    val title: String,
    val snippet: String = "",
    val count: Int = 1
)

/**
 * 「选择位置」模式的交互状态。
 *
 * 这个页面同时承担两件事：看推断依据、定最终位置。所以它不接受「只读」——
 * 点地图、拖针都会回传新坐标，用户点「确认」才真正写文件。
 *
 * @param current 当前选中的位置；null = 还没选（比如没有参考照片、用户也还没点）
 * @param auto 自动推断出来的位置；`重置` 就是回到它，null 时重置等于清空
 * @param hint 什么都没有时的初始视野（相册里第一张带坐标的照片），只影响镜头落点
 * @param onPoint 点地图 / 拖针后回调，坐标是 WGS-84
 * @param onReset 恢复成自动值；没有参考就清空
 * @param onConfirm 把当前坐标写进照片
 */
data class PickState(
    val name: String,
    /** 这张照片的拍摄时间，底栏拿它当主标题（证据为空时也能显示） */
    val timeText: String = "",
    /** 顶栏标题：添加位置 / 修改位置 */
    val title: String = "添加位置",
    /**
     * 目标照片自己的路径。底栏的缩略图是**这张照片本身**，跟有没有参考图无关：
     * 没有参考（原图坐标、或没法推断）时 evidence 为 null，仍要能从它解出缩略图。
     */
    val photoPath: String? = null,
    val current: GeoPoint?,
    val auto: GeoPoint?,
    val hint: GeoPoint? = null,
    /** 修改位置模式：像「拍摄位置」一样支持「显示/隐藏周边」及前后邻近位置步进器 */
    val isModify: Boolean = false,
    /** 修改位置时拍摄时间前后邻近带坐标照片列表 */
    val nearby: List<GpsEvidence.RefPoint> = emptyList(),
    val onPoint: (GeoPoint) -> Unit,
    val onReset: () -> Unit,
    val onConfirm: () -> Unit
)

/**
 * 内置地图（高德）。
 *
 * 三个必须做对的地方：
 *
 * 1. **坐标要先转 GCJ-02**。EXIF 是 WGS-84，直接丢给高德会偏 400~600 米。
 * 2. **隐私合规接口必须先调**（`updatePrivacyShow` / `updatePrivacyAgree`），
 *    且要在创建 MapView **之前**。漏了不会崩，只会白屏 —— 最难查的那种。
 * 3. **MapView 的生命周期要手动转发**。它不是普通 View，不转发 onResume/onPause
 *    会在切后台后停在地图卡住的画面。
 * 4. **不要销毁重建，复用同一个实例**。见 [MapCore]：高德引擎是进程级单例，
 *    「第二次打开地图闪退且没有崩溃日志」就是销毁重建踩到原生层的典型症状。
 *    这里进出页面只做挂载/摘除，组件本身留给 [MapCore] 管。
 *
 * @param pin 要显示的坐标。选点模式下可以为 null（照片原本没有位置）
 * @param onPick 非 null 即进入**选点模式**：点地图取一个点，确认后回传 WGS-84 坐标
 * @param dots 非 null 即进入**落点预览模式**：一次画出多处落点，并自动缩放到全部点都可见
 * @param evidence 非 null 即进入**逐张核对模式**：只画这一张参考的几张照片、
 *                 两点之间的插值走廊、推断落点和误差圈，人工判断这一张推得合不合理。
 *                 和 dots 互斥，同时给时 dots 优先
 * @param onOpenPhoto 非 null 且处于逐张核对模式时，每个点都换成**那张照片的缩略图**，
 *                    点缩略图就把这张照片的路径回传出去（打开详情）。
 *                    没有它就退回普通彩色针 —— 缩略图只是更好认，不是必需。
 */
@Composable
fun MapStage(
    pin: MapPin?,
    onClose: () -> Unit,
    onPick: ((GeoPoint) -> Unit)? = null,
    dots: List<MapDot>? = null,
    evidence: GpsEvidence.Evidence? = null,
    onOpenPhoto: ((String) -> Unit)? = null,
    /** 拖动推断出来的那个针：回传 WGS-84 坐标，上层存成「手动调整」 */
    onInferredMoved: ((GeoPoint) -> Unit)? = null,
    /**
     * 非 null 即进入「地图足迹」模式：按拍摄时间把照片连成一条线，
     * 同一小片区域合并成一个停留点。点停留点可以打开那张照片。
     */
    trail: TrailTrack.Track? = null,
    /** 足迹页底部的「导出 GPX」；null 就不显示（地图本身不关心文件怎么写） */
    trailDateRangeText: String? = null,
    onTimeRange: (() -> Unit)? = null,
    /**
     * 非 null 即进入「选择位置」模式：点地图 / 拖针都能改位置，
     * 底部给「重置 / 确认」。这一页同时显示推断依据，看完直接定位置。
     */
    picking: PickState? = null,
    newestFirst: Boolean = true,
    /**
     * 进入这一页后，**等多久才真正建图**（ms）。
     *
     * 建图这件事很贵：首次要加载 so、起 GL 线程；复用时也要把老的 View 从上一个父容器
     * 摘下来再挂到新的 Page 上，然后 `map.clear()` + 几百次跨 JNI 的
     * `addPolyline` / `addMarker` / `BitmapDescriptorFactory.fromBitmap` ——
     * 一条几百段的足迹就是几百次 JNI。这些全落在 Compose 的首帧上，
     * 而首帧正好是页面转场动画的第一帧，表现就是**进场动画一跳一跳**。
     *
     * 所以：转场期间这一块只铺页面底色，等这一页停稳（上层页面也已经销毁、不再抢
     * 那个进程唯一的 MapView）再建图。代价是地图晚出现约半秒 —— 反正它本来也要
     * 等瓦片加载，这一下看上去就是"地图在加载"，比整段动画哆嗦要自然。
     *
     * 现在建图本身的负担已经降下来了（折线合并、图标缓存），所以默认 0 = 立刻建。
     */
    settleMs: Long = 0L,
    /**
     * 画「线 / 点」这些图层的延迟（ms）。0 = 跟着地图一起画。
     *
     * 地图足迹那种几百个点连线的页面，转场一开始就把基础地图铺上是更好的选择：
     * 镜头先对到位（建框 + `moveCamera`，很便宜），线点等这一页停稳后再画。
     * 这样转场那 300ms 里用户看到的是"已经在加载的正确区域"，而不是一块空白。
     */
    overlayMs: Long = 0L,
    /** 地图前后邻近参考总张数上限（前后各占一半，由外层持有，拍摄位置与位置选点各自独立维护） */
    nearbyMaxTotal: Int? = null,
    onNearbyMaxChange: ((Int) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val prefs = remember(ctx) { ctx.getSharedPreferences("map_stage", Context.MODE_PRIVATE) }
    val pickingMode = onPick != null
    val effectiveSettleMs = remember(settleMs) { settleMs }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val state = remember {
        MapStageState(ctx, activity, prefs, scope, haptics, density, pickingMode, effectiveSettleMs, overlayMs)
    }
    state.pin = pin
    state.onClose = onClose
    state.onPick = onPick
    state.dots = dots
    state.evidence = evidence
    state.onOpenPhoto = onOpenPhoto
    state.onInferredMoved = onInferredMoved
    state.trail = trail
    state.trailDateRangeText = trailDateRangeText
    state.onTimeRange = onTimeRange
    state.picking = picking
    state.nearbyMaxTotal = nearbyMaxTotal
    state.onNearbyMaxChange = onNearbyMaxChange
    state.markerPx = with(density) { MARKER_DP.dp.roundToPx() }
    state.contextMarkerPx = with(density) { CONTEXT_MARKER_DP.dp.roundToPx() }
    state.stopMarkerPx = with(density) { STOP_MARKER_DP.dp.roundToPx() }
    state.redPinWPx = with(density) { 38.dp.roundToPx() }
    state.redPinHPx = with(density) { 48.dp.roundToPx() }
    with(state) {
        LaunchedEffect(effectiveSettleMs) {
            if (settled) return@LaunchedEffect
            delay(effectiveSettleMs)
            settled = true
        }
    LaunchedEffect(overlayMs) {
        if (overlayReady) return@LaunchedEffect
        delay(overlayMs)
        overlayReady = true
    }
    /** 线"长出来"的动画只做一次；之后的重画直接出全量 */
    LaunchedEffect(settled) {
        if (!settled) return@LaunchedEffect
        // TextureMapView 参与 Compose 正常绘制树，不再需要像 SurfaceView 那样遮挡 1.2s 等首帧：
        // 只保留极短过渡等待即可及时露出底图与渐进加载的足迹图层。
        var waited = 0L
        val maxWaitMs = if (MapCore.loadedOnce) 60L else 140L
        while (waited < maxWaitMs) {
            if (loaded) break
            delay(35L)
            waited += 35L
        }
        coverAlpha.animateTo(0f, tween(140, easing = LinearEasing))
        covered = false
    }

    state.thumbsState = remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        // 首帧直接同步命中内存缩略图缓存（支持回退到网格 320/256/160 档或刚看过的详情页预览图），目标照片 0ms 秒出
        val initial = LinkedHashMap<String, Bitmap>()
        val primaryKey = picking?.photoPath
            ?: pin?.path
            ?: evidence?.targetKey?.takeIf { it.isNotBlank() && !it.startsWith("batch:") }
        if (primaryKey != null) {
            val cached = ImageLoader.peek(primaryKey, MARKER_THUMB_PX)
                ?: ImageLoader.peekAnyViewerBitmap(primaryKey)
            cached?.let { img ->
                runCatching { img.asAndroidBitmap() }.getOrNull()?.let { bmp ->
                    initial[primaryKey] = bmp
                }
            }
        }
        mutableStateOf<Map<String, Bitmap>>(initial)
    }
    /**
     * 藏掉参考照片和走廊，只留推断出来的那个针。
     *
     * 参考图密集或和落点挨得很近时，缩略图会压住真正要看的位置；
     * 默认不藏（依据先给全），需要时一键收起来。
     */
    state.pinPlaceNameState = remember(pin?.wgs) {
        mutableStateOf(pin?.wgs?.takeIf { it.isValid }?.let { GeoCoder.peek(ctx, it) })
    }
    LaunchedEffect(pin?.wgs) {
        val g = pin?.wgs
        pinPlaceName = if (g != null && g.isValid) {
            GeoCoder.resolve(ctx, g)
        } else null
    }

    /** 「拍摄位置」与「修改位置」共用是否叠加显示前后邻近照片开关（通过 SharedPreferences 实时联动） */
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            if (key == KEY_SHOW_NEARBY) {
                val v = sp.getBoolean(KEY_SHOW_NEARBY, false)
                if (showNearby != v) showNearby = v
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    state.pinPrevShowNearby = remember(pin?.path, picking?.photoPath) { BooleanArray(1) { showNearby } }
    state.preNearbyCamera = remember(pin?.path, picking?.photoPath) { arrayOfNulls(1) }
    state.pinCamReady = remember(pin?.path) { BooleanArray(1) { false } }
    state.pickCamReady = remember(evidence?.targetKey, picking?.name) { BooleanArray(1) { false } }
    state.pinPrevRawCount = remember(pin?.path, picking?.photoPath) { IntArray(1) { 0 } }
    state.overlayMapZoomState = remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf(15f)
    }
    state.pinBubbleOpenState = remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf(false)
    }
    val pinDragCbLatestVal by rememberUpdatedState(picking?.onPoint ?: onInferredMoved)
    state.pinDragCbLatest = pinDragCbLatestVal
    val pinScreenPtLatestVal by rememberUpdatedState(pinScreenPt)
    state.pinScreenPtLatest = pinScreenPtLatestVal
    state.clusterCellMetersState = remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf(30.0)
    }
    state.lastRenderedClusterCell = remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        DoubleArray(1) { 30.0 }
    }
    // 参考照片按当前缩放比例尺自适应合并：远景按屏幕占地自动合并防重叠，放大时单调拆分成单张
    state.refClusters = remember(evidence, clusterCellMeters, newestFirst) {
        clusterRefs(evidence?.refs ?: emptyList(), cellMeters = clusterCellMeters, newestFirst = newestFirst)
    }
    state.contextRefClusters = remember(evidence, clusterCellMeters, newestFirst) {
        clusterRefs(evidence?.contextRefs ?: emptyList(), cellMeters = clusterCellMeters, newestFirst = newestFirst)
    }
    state.nearbyRefs = pin?.nearby ?: picking?.nearby ?: emptyList()
    state.pinNearbyClusters = remember(nearbyRefs, clusterCellMeters, newestFirst) {
        clusterRefs(nearbyRefs, cellMeters = clusterCellMeters, newestFirst = newestFirst)
    }
    LaunchedEffect(pin?.path, picking?.photoPath, evidence?.targetKey, showNearby, hideRefs) {
        selectedRefCluster = null
        selectedRefPlaceName = null
    }
    LaunchedEffect(selectedRefCluster) {
        val cl = selectedRefCluster
        if (cl == null) {
            selectedRefPlaceName = null
            return@LaunchedEffect
        }
        val distinctPts = cl.refs.distinctBy { "${it.wgs.lat},${it.wgs.lon}" }.take(12)
        val rawNames = ArrayList<String?>(distinctPts.size)
        for (ref in distinctPts) {
            val peek = GeoCoder.peek(ctx, ref.wgs)
            if (!peek.isNullOrBlank()) {
                rawNames.add(peek)
            } else {
                rawNames.add(withContext(Dispatchers.IO) { GeoCoder.resolve(ctx, ref.wgs) })
            }
        }
        selectedRefPlaceName = com.alpher.lumigallery.location.TrailGeometry.formatCommonAreaTitle(rawNames)
    }
    LaunchedEffect(overlayReady, hideRefs, showNearby) {
        latestMap[0]?.let { syncOverlayProjection(it) }
    }

    // 长按拖动开始时，将二维地图上的落点平滑上移 52dp 以避让手指触点；松手后按最终落点写入
    LaunchedEffect(isPinDragging) {
        if (isPinDragging) {
            val targetOffsetPx = -with(density) { PIN_DRAG_2D_CLEARANCE_DP.dp.toPx() }
            dragMapOffsetY.snapTo(0f)
            dragMapOffsetY.animateTo(
                targetValue = targetOffsetPx,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            ) {
                latestMap[0]?.let { syncOverlayProjection(it) }
            }
        } else {
            dragMapOffsetY.snapTo(0f)
        }
    }

    // 在 composable 作用域里读出来，update 回调才会跟着重组触发
    state.sat = satellite
    state.isDarkMap = AppColor.colors.isDark
    state.pickPoint = picked

    // 点地图或重置之后把针挪过去：只动 marker，不重画整张图，视野不会跳
    LaunchedEffect(picking?.current) {
        val c = picking?.current ?: return@LaunchedEffect
        val m = inferMarker ?: return@LaunchedEffect
        val g = Geo.wgs84ToGcj02(c)
        val llPos = LatLng(g.lat, g.lon)
        runCatching { m.position = llPos }
        pinGeoRef[0] = llPos
        val inf = evidence?.inferred
        if (inf != null && inf.wgs == c) {
            pinBubbleTitle = inf.title
            pinBubbleSnippet = inf.snippet
        } else if (picking?.isModify == true && picking.auto == c) {
            pinBubbleTitle = "当前位置"
            pinBubbleSnippet = Geo.format(c)
        } else {
            pinBubbleTitle = "手动位置"
            pinBubbleSnippet = Geo.format(c)
        }
        val pinIdx = activeExcludeNodes.indexOfFirst { it.isPin }
        if (pinIdx >= 0) {
            activeExcludeNodes[pinIdx] = activeExcludeNodes[pinIdx].copy(pos = llPos)
        }
        latestMap[0]?.let { syncOverlayProjection(it) }
    }

    // 缩略图：逐张核对时是「目标照片 + 它参考的每一张」；选点页/拍摄位置页是「这一张」。
    // 目标照片自己的缩略图必须**总是**加载 —— 底栏那张是「我在看哪张照片」，跟有没有参考图无关。
    // 像素只要够 46dp 的针/底栏缩略图用，别按详情页的规格解。
    state.evidenceGeoKey = remember(evidence, pin, nearbyRefs, picking?.current, picking?.auto) {
        buildString {
            append(pin?.wgs?.lat ?: "").append(',').append(pin?.wgs?.lon ?: "").append('|')
            append(picking?.current?.lat ?: "").append(',').append(picking?.current?.lon ?: "").append('|')
            append(picking?.auto?.lat ?: "").append(',').append(picking?.auto?.lon ?: "").append('|')
            append(evidence?.inferred?.wgs?.lat ?: "").append(',').append(evidence?.inferred?.wgs?.lon ?: "").append('|')
            evidence?.corridor?.let { c ->
                append(c.from.lat).append(',').append(c.from.lon).append('>')
                append(c.to.lat).append(',').append(c.to.lon)
            }
            append('|')
            evidence?.refs?.forEach { append(it.key).append('@').append(it.wgs.lat).append(',').append(it.wgs.lon).append(';') }
            append('|')
            evidence?.contextRefs?.forEach { append(it.key).append('@').append(it.wgs.lat).append(',').append(it.wgs.lon).append(';') }
            append('|')
            nearbyRefs.forEach { append(it.key).append('@').append(it.wgs.lat).append(',').append(it.wgs.lon).append(';') }
        }
    }

    LaunchedEffect(
        evidence?.targetKey,
        evidence?.contextRefs?.size,
        pin?.path,
        pin?.nearby?.size,
        picking?.photoPath,
        picking?.nearby?.size,
        showNearby,
        evidenceGeoKey
    ) {
        val ev = evidence
        val primaryKeys = buildList {
            // 目标照片优先：选点页从 photoPath 拿，拍摄位置从 pin.path 拿，核对页从 evidence.targetKey 拿
            picking?.photoPath?.let { add(it) }
            pin?.path?.let { add(it) }
            if (ev != null && ev.targetKey.isNotBlank() && !ev.targetKey.startsWith("batch:")) {
                add(ev.targetKey)
            }
        }.distinct()
        val secondaryKeys = buildList {
            if (ev != null) {
                ev.refs.forEach { add(it.key) }
                ev.contextRefs.forEach { add(it.key) }
            }
            // 仅在开启「显示周边」时解码周边照片缩略图，避免关闭周边时白白拖慢目标照片显示
            if (showNearby) {
                pin?.nearby?.forEach { add(it.key) }
                picking?.nearby?.forEach { add(it.key) }
            }
        }.distinct().filterNot { it in primaryKeys }
        if (primaryKeys.isEmpty() && secondaryKeys.isEmpty()) return@LaunchedEffect

        // 第一阶段：优先单独确保目标照片缩略图立刻就绪并刷新 UI（绝不等待周边照片）
        val missingPrimary = primaryKeys.filter { it !in thumbs }
        if (missingPrimary.isNotEmpty()) {
            val loadedPrimary = withContext(Dispatchers.IO) {
                missingPrimary.mapNotNull { key ->
                    val img = ImageLoader.peek(key, MARKER_THUMB_PX)
                        ?: ImageLoader.load(key, MARKER_THUMB_PX)
                        ?: return@mapNotNull null
                    val bmp = runCatching { img.asAndroidBitmap() }.getOrNull()
                        ?: return@mapNotNull null
                    key to bmp
                }.toMap()
            }
            if (loadedPrimary.isNotEmpty()) {
                thumbs = thumbs + loadedPrimary
            }
        }

        // 第二阶段：后台加载参考/周边缩略图（先同步合并缓存命中，再按需异步解码剩余项）
        if (secondaryKeys.isNotEmpty()) {
            val cachedSecondary = LinkedHashMap<String, Bitmap>()
            val needDecode = ArrayList<String>()
            for (key in secondaryKeys) {
                if (key in thumbs) continue
                val hit = ImageLoader.peek(key, MARKER_THUMB_PX)
                    ?.let { runCatching { it.asAndroidBitmap() }.getOrNull() }
                if (hit != null) cachedSecondary[key] = hit else needDecode.add(key)
            }
            if (cachedSecondary.isNotEmpty()) {
                thumbs = thumbs + cachedSecondary
            }
            if (needDecode.isNotEmpty()) {
                val decodedSecondary = withContext(Dispatchers.IO) {
                    needDecode.mapNotNull { key ->
                        val img = ImageLoader.load(key, MARKER_THUMB_PX) ?: return@mapNotNull null
                        val bmp = runCatching { img.asAndroidBitmap() }.getOrNull()
                            ?: return@mapNotNull null
                        key to bmp
                    }.toMap()
                }
                if (decodedSecondary.isNotEmpty()) {
                    thumbs = thumbs + decodedSecondary
                }
            }
        }
    }

    BackHandler { onClose() }

    // 高德对 key 不匹配是**静默失败**：不抛异常、`onCreate` 也成功，就是永远不出图。
    // 给 9 秒（正常 1~2 秒出图），还没回调就已经可以怀疑 key 了。
    // 但没网也是白屏，所以文案里两条都要提，不能断言「就是 key 错了」。
    LaunchedEffect(consented, prepared, loaded) {
        if (consented && prepared && !loaded) {
            // 复用的实例早就出过图了，不用等回调，否则 9 秒后会被误判成「key 不对」
            if (MapCore.loadedOnce) {
                loaded = true
                return@LaunchedEffect
            }
            delay(9_000)
            if (!loaded) suspectKey = true
        }
    }

    // 页面进出只负责「叫醒 / 暂停 / 摘下」，**不销毁**组件。
    // 一旦在这里调 onDestroy，就回到了「第二次打开必崩」的老路 —— 见 MapCore 的说明。
    DisposableEffect(activity) {
        val lifecycle = activity?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> MapCore.resume()
                Lifecycle.Event.ON_PAUSE -> {
                    // 切到后台前地图已在正常运行：清掉启动防崩标记，避免系统杀后台后下次误判闪退
                    prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                    MapCore.pause()
                }
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            growJob?.cancel()
            growJob = null
            clusterAnimJob?.cancel()
            clusterAnimJob = null
            orbitAnimJob?.cancel()
            orbitAnimJob = null
            nativePulseTrack.clear()
            fadingOutClusterMarkers.forEach { fm -> runCatching { fm.remove() } }
            fadingOutClusterMarkers.clear()
            activeClusterEntries.clear()
            renderClusterNodes.clear()
            activeTrackBindings.clear()
            photoCardCache.clear()
            // 只有**还是主人**时才暂停/摘下来。转场里新页可能已经接管了这份 MapView，
            // 这时候无条件 pause 会把新页刚唤醒的地图按停 —— 地图不再重绘，
            // 那条没被 surface 覆盖的黑带就永远留在那儿（"位置选点 → 拍摄位置"那个 bug）。
            MapCore.releaseIfOwner(ownerToken)
            step(prefs, "released")
            // 能走到 onDispose 说明进程还活着（原生崩溃时不会有任何回调），
            // 于是清掉「可能崩了」的标记，下次正常进入自动加载地图。
            prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
        }
    }

    val appColors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    Box(
        Modifier
            .fillMaxSize()
            .background(appColors.surfaceChrome)
            .statusBarsPadding()
    ) {
    Column(Modifier.fillMaxSize()) {
        // 52dp 冷灰顶栏 + 0.5dp 分割线 + 44dp 图标热区 + 15sp 右侧文字操作
        AppTopBar(
            navigationIcon = {
                AppTopBarIconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        modifier = Modifier.size(AppSize.topBarIcon),
                        contentDescription = "返回"
                    )
                }
            },
            title = {
                Column(Modifier.padding(end = 6.dp)) {
                    Text(
                        when {
                            picking != null -> picking.title
                            evidence != null -> "添加位置"
                            pickingMode -> "选择位置"
                            !trail.none() -> "地图足迹"
                            dots != null -> "落点预览"
                            else -> "拍摄位置"
                        },
                        fontSize = AppText.Title,
                        lineHeight = AppText.TitleLine,
                        fontWeight = FontWeight.Medium,
                        color = appColors.text1,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    val sub = when {
                        picking != null || evidence != null || pickingMode -> "在地图上选择照片的位置"
                        dots != null -> "点击地图标记可查看对应时段"
                        !trail.none() -> trail?.title?.takeIf { it.isNotBlank() } ?: "点击停留点可查看照片"
                        pin != null -> GeoCoder.formatLandmarkOnly(pinPlaceName)
                        else -> null
                    }
                    sub?.let {
                        Text(
                            it,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = appColors.text3
                        )
                    }
                }
            },
            actions = {
                if (evidence?.refs?.isNotEmpty() == true || evidence?.contextRefs?.isNotEmpty() == true) {
                    AppTopBarIconButton(onClick = { hideRefs = !hideRefs }) {
                        RefPhotosVectorIcon(
                            active = !hideRefs,
                            tint = if (!hideRefs) appColors.primary else appColors.text2,
                            modifier = Modifier.size(AppSize.topBarIcon)
                        )
                    }
                } else if ((pin != null || picking?.isModify == true) && (nearbyRefs.isNotEmpty() || onNearbyMaxChange != null)) {
                    AppTopBarIconButton(
                        onClick = {
                            val next = !showNearby
                            showNearby = next
                            prefs.edit().putBoolean(KEY_SHOW_NEARBY, next).apply()
                        }
                    ) {
                        RefPhotosVectorIcon(
                            active = showNearby,
                            tint = if (showNearby) appColors.primary else appColors.text2,
                            modifier = Modifier.size(AppSize.topBarIcon)
                        )
                    }
                }
                if (MapConfig.keyReady && consented && !crashedBefore) {
                    AppTopBarIconButton(
                        onClick = {
                            val next = !satellite
                            satellite = next
                            prefs.edit().putBoolean(KEY_SATELLITE, next).apply()
                        }
                    ) {
                        SatelliteMapVectorIcon(
                            tint = if (satellite) appColors.primary else appColors.text2,
                            modifier = Modifier.size(AppSize.topBarIcon)
                        )
                    }
                }
            }
        )

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                !MapConfig.keyReady -> KeyHelp()

                // 上次在这页崩过：不再自动创建 MapView
                crashedBefore && !forceRetry -> CrashPane(
                    onRetry = {
                        prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                        crashedBefore = false
                        forceRetry = true
                    },
                    onClose = onClose
                )

                failure != null -> Box(
                    Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        failure ?: "",
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // 未同意前不建地图，只留一块空底；说明用**模态对话框**压在上面，
                // 用户不点「同意」就碰不到这一页的任何控件（底栏、选点这些都点不到）。
                !consented -> {
                    Box(Modifier.fillMaxSize())
                    ConsentDialog(
                        onAgree = {
                            prefs.edit().putBoolean("amap_consent", true).apply()
                            consented = true
                        },
                        onCancel = onClose
                    )
                }

                // 还没停稳：只留一块页面底色。建图和画线画点都推到停稳之后（见 settleMs）
                !settled -> Box(Modifier.fillMaxSize())

                else -> Box(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .onSizeChanged { sz ->
                            mapViewportW = sz.width
                            mapViewportH = sz.height
                        }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                    val ch = ev.changes.firstOrNull()
                                    if (ch != null && (ch.pressed || ch.changedToUpIgnoreConsumed())) {
                                        lastMapTouch[0] = PointF(ch.position.x, ch.position.y)
                                        lastMapTouchMs[0] = SystemClock.uptimeMillis()
                                    }
                                }
                            }
                        }
                        // 由 Compose 直接接管定位针长按弹起与拖动，避免 AMap 原生透明 Marker 长按极易失灵/被缩略图热区抢断的问题
                        .pointerInput(Unit) {
                            val pinHitHalfWPx = 28.dp.toPx()
                            val pinHitAbovePx = 56.dp.toPx()
                            val pinHitBelowPx = 14.dp.toPx()
                            val grabSlop = viewConfiguration.touchSlop * 1.8f
                            val longPressMs = 260L

                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val cb = pinDragCbLatest ?: return@awaitEachGesture
                                val curPin = pinScreenPtLatest ?: return@awaitEachGesture
                                val map = latestMap[0] ?: return@awaitEachGesture
                                val downPos = down.position
                                if (!isPointInPinHitBox(
                                        downPos.x, downPos.y,
                                        curPin.x, curPin.y,
                                        pinHitHalfWPx, pinHitAbovePx, pinHitBelowPx
                                    )
                                ) {
                                    return@awaitEachGesture
                                }

                                var lastPos = downPos
                                var draggingPin = false
                                var aborted = false
                                val deadlineMs = SystemClock.uptimeMillis() + longPressMs

                                while (!draggingPin && !aborted) {
                                    val remaining = (deadlineMs - SystemClock.uptimeMillis()).coerceAtLeast(1L)
                                    val timedOut = withTimeoutOrNull(remaining) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        if (ev.changes.count { it.pressed } >= 2) {
                                            aborted = true
                                            return@withTimeoutOrNull false
                                        }
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch == null || !ch.pressed) {
                                            aborted = true
                                            return@withTimeoutOrNull false
                                        }
                                        lastPos = ch.position
                                        if ((lastPos - downPos).getDistance() > grabSlop) {
                                            aborted = true
                                            return@withTimeoutOrNull false
                                        }
                                        false
                                    }
                                    if (timedOut == null && !aborted) {
                                        draggingPin = true
                                    }
                                }

                                if (!draggingPin) return@awaitEachGesture

                                val proj = runCatching { map.projection }.getOrNull() ?: return@awaitEachGesture
                                val startPinScr = pinScreenPtLatest ?: curPin
                                val grabOffsetX = startPinScr.x - lastPos.x
                                val grabOffsetY = startPinScr.y - lastPos.y
                                var rawScrX = startPinScr.x
                                var rawScrY = startPinScr.y

                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                pinBubbleOpen = false
                                isPinDragging = true
                                runCatching { map.uiSettings.isScrollGesturesEnabled = false }
                                try {
                                    var currentRawMp = pinGeoRef[0]
                                    while (true) {
                                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                                        if (ev.changes.count { it.pressed } >= 2) break
                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                        ev.changes.forEach { it.consume() }
                                        if (!ch.pressed) break
                                        rawScrX = ch.position.x + grabOffsetX
                                        rawScrY = ch.position.y + grabOffsetY
                                        val mp = runCatching {
                                            proj.fromScreenLocation(
                                                Point(
                                                    kotlin.math.round(rawScrX).toInt(),
                                                    kotlin.math.round(rawScrY).toInt()
                                                )
                                            )
                                        }.getOrNull()
                                        if (mp != null) {
                                            currentRawMp = mp
                                            runCatching { inferMarker?.position = mp }
                                            pinGeoRef[0] = mp
                                            syncOverlayProjection(map)
                                        }
                                    }

                                    val liftAtRelease = if (isPinDragging) dragMapOffsetY.value else 0f
                                    val shiftedY = shiftedDragScreenY(
                                        rawY = rawScrY,
                                        isDragging = true,
                                        dragOffsetYPx = liftAtRelease
                                    )
                                    val finalMp = runCatching {
                                        proj.fromScreenLocation(
                                            Point(
                                                kotlin.math.round(rawScrX).toInt(),
                                                kotlin.math.round(shiftedY).toInt()
                                            )
                                        )
                                    }.getOrNull() ?: currentRawMp
                                    isPinDragging = false
                                    if (finalMp != null) {
                                        runCatching { inferMarker?.position = finalMp }
                                        runCatching { inferCircle?.let { it.center = finalMp } }
                                        pinGeoRef[0] = finalMp
                                        val wgs = Geo.gcj02ToWgs84(
                                            GeoPoint(finalMp.latitude, finalMp.longitude)
                                        )
                                        pinBubbleTitle = "手动位置"
                                        pinBubbleSnippet = Geo.format(wgs)
                                        val pinIdx = activeExcludeNodes.indexOfFirst { it.isPin }
                                        if (pinIdx >= 0) {
                                            activeExcludeNodes[pinIdx] =
                                                activeExcludeNodes[pinIdx].copy(pos = finalMp)
                                        }
                                        syncOverlayProjection(map)
                                        cb.invoke(wgs)
                                    }
                                } finally {
                                    isPinDragging = false
                                    runCatching { map.uiSettings.isScrollGesturesEnabled = true }
                                }
                            }
                        }
                ) {
                    MapStageAndroidView()
                    MapStageMapOverlays(state)
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = selectedRefCluster == null,
            enter = androidx.compose.animation.fadeIn(tween(180)) +
                androidx.compose.animation.expandVertically(tween(220)),
            exit = androidx.compose.animation.fadeOut(tween(140)) +
                androidx.compose.animation.shrinkVertically(tween(180))
        ) {
            MapStageBottomBar()
        }
    }
    // 复用地图足迹底部预览卡：直接贴合屏幕底部位置，与原有底栏通过收缩/展开平滑过渡
    var lastRefCluster by remember { mutableStateOf<RefCluster?>(null) }
    if (selectedRefCluster != null) lastRefCluster = selectedRefCluster
    androidx.compose.animation.AnimatedVisibility(
        visible = selectedRefCluster != null,
        enter = androidx.compose.animation.fadeIn(tween(180)) +
            androidx.compose.animation.slideInVertically(tween(220)) { it / 3 },
        exit = androidx.compose.animation.fadeOut(tween(140)) +
            androidx.compose.animation.slideOutVertically(tween(180)) { it / 3 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
    ) {
        val cl = selectedRefCluster ?: lastRefCluster
        if (cl != null) {
            val first = cl.refs.firstOrNull()
            val areaTitle = selectedRefPlaceName?.takeIf { it.isNotBlank() }
                ?: Geo.formatHemi(first?.wgs ?: cl.wgs)
            val subtitle = when {
                cl.refs.size <= 1 -> first?.timeText.orEmpty()
                else -> {
                    val timed = cl.refs.filter { it.epochSeconds != null }
                    val minRef = timed.minByOrNull { it.epochSeconds!! } ?: cl.refs.firstOrNull()
                    val maxRef = timed.maxByOrNull { it.epochSeconds!! } ?: cl.refs.lastOrNull()
                    val t1 = minRef?.timeText.orEmpty()
                    val t2 = maxRef?.timeText.orEmpty()
                    if (t1.isNotEmpty() && t2.isNotEmpty() && t1 != t2) "$t1 ~ $t2"
                    else t1.ifEmpty { t2 }
                }
            }
            StopPhotoPreviewCard(
                title = areaTitle,
                subtitle = subtitle,
                photoKeys = cl.refs.map { it.key },
                onClose = { selectedRefCluster = null },
                onOpenPhoto = { idx ->
                    val targetKey = cl.refs.getOrNull(idx)?.key ?: return@StopPhotoPreviewCard
                    onOpenPhoto?.invoke(targetKey)
                },
                applyFloatingOuterMargins = true
            )
        }
    }
    }
    }
}

/** 前后时段周边照片矢量图标（时间回溯弧 + 指针） */
@Composable
private fun NearbyTimeVectorIcon(
    active: Boolean,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.52f
        val cy = h * 0.50f
        val r = minOf(w, h) * 0.34f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.8.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        drawArc(
            color = tint,
            startAngle = -140f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(cx - r, cy - r),
            size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f),
            style = stroke
        )
        val arrowPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.16f, h * 0.25f)
            lineTo(w * 0.17f, h * 0.42f)
            lineTo(w * 0.34f, h * 0.41f)
        }
        drawPath(arrowPath, color = tint, style = stroke)
        val hands = androidx.compose.ui.graphics.Path().apply {
            moveTo(cx, cy - r * 0.48f)
            lineTo(cx, cy)
            lineTo(cx + r * 0.42f, cy + r * 0.22f)
        }
        drawPath(hands, color = tint, style = stroke)
        if (active) {
            drawCircle(
                color = tint,
                radius = 2.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(w * 0.84f, h * 0.20f)
            )
        }
    }
}

/** 参考照片叠层矢量图标（添加位置显隐参考） */
@Composable
private fun RefPhotosVectorIcon(
    active: Boolean,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.75.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        val cr = androidx.compose.ui.geometry.CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
        drawRoundRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(w * 0.28f, h * 0.26f),
            size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.56f),
            cornerRadius = cr,
            style = stroke
        )
        val backPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.28f, h * 0.70f)
            lineTo(w * 0.18f, h * 0.70f)
            lineTo(w * 0.18f, h * 0.18f)
            lineTo(w * 0.70f, h * 0.18f)
            lineTo(w * 0.70f, h * 0.26f)
        }
        drawPath(backPath, color = tint, style = stroke)
        if (!active) {
            drawLine(
                color = tint,
                start = androidx.compose.ui.geometry.Offset(w * 0.16f, h * 0.84f),
                end = androidx.compose.ui.geometry.Offset(w * 0.86f, h * 0.14f),
                strokeWidth = 1.8.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

/** 卫星/地图切换矢量图标（地球经纬） */
@Composable
private fun SatelliteMapVectorIcon(
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.36f
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.75.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        drawCircle(color = tint, radius = r, center = androidx.compose.ui.geometry.Offset(cx, cy), style = stroke)
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(cx - r, cy),
            end = androidx.compose.ui.geometry.Offset(cx + r, cy),
            strokeWidth = 1.5.dp.toPx()
        )
        drawOval(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(cx - r * 0.48f, cy - r),
            size = androidx.compose.ui.geometry.Size(r * 0.96f, r * 2f),
            style = stroke
        )
    }
}
