package com.alpher.phototime.ui.location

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.alpher.phototime.location.GeoCoder
import com.alpher.phototime.location.GpsEvidence
import com.alpher.phototime.location.MapConfig
import com.alpher.phototime.location.MapCore
import com.alpher.phototime.location.MapLaunch
import com.alpher.phototime.location.TrailTrack
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.ui.components.AppAlertDialog
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppTextLink
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.AppTopBarTextAction
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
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
    onExportGpx: (() -> Unit)? = null,
    /**
     * 非 null 即进入「选择位置」模式：点地图 / 拖针都能改位置，
     * 底部给「重置 / 确认」。这一页同时显示推断依据，看完直接定位置。
     */
    picking: PickState? = null,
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
    /** 旧的单点选点模式（已由 [picking] 取代，仅内部保留） */
    val pickingMode = onPick != null

    var consented by remember { mutableStateOf(prefs.getBoolean("amap_consent", false)) }

    /** 这一页对那份 MapView 的使用权凭据（见 MapCore.claim 的说明） */
    val ownerToken = remember { Any() }

    /** 实际的建图延迟：直接用调用方给的值，不再因为「上一页还拿着实例」额外等半秒 */
    val effectiveSettleMs = remember(settleMs) { settleMs }

    /**
     * 这一页停稳了没有 —— 没停稳就不建图（理由见 [settleMs] 参数）。
     *
     * 只在这一页**第一次**进入时延迟：之后的每次重组（切卫星图、藏参考、拖动滑块）
     * 都已经是 true 了，不会再被延迟一次。
     */
    var settled by remember { mutableStateOf(effectiveSettleMs <= 0L) }
    LaunchedEffect(effectiveSettleMs) {
        if (settled) return@LaunchedEffect
        delay(effectiveSettleMs)
        settled = true
    }
    /** 卫星图/普通图开关全局持久化共享，所有照片进入地图页无需重复切换 */
    var satellite by remember { mutableStateOf(prefs.getBoolean(KEY_SATELLITE, false)) }
    var failure by remember { mutableStateOf<String?>(null) }
    var prepared by remember { mutableStateOf(false) }
    // 「出图了没有」和「超时判定失败」两个状态。高德对 key 错误是**静默**的：
    // 不抛异常、不打日志到用户可见的地方，只是永远不出图。不主动计时就只剩一块白屏。
    var loaded by remember { mutableStateOf(false) }
    var suspectKey by remember { mutableStateOf(false) }

    /**
     * 地图淡入用的遮罩。
     *
     * 高德这块是 `SurfaceView`（独立合成层），**没法给它加透明度动画** ——
     * 它出图的那一刻就是从灰白底里"啪"一下冒出来。
     * 办法是在它上面盖一层页面底色，等它出第一帧（或等够时间）再把这层淡掉，
     * 观感就变成"地图从底色里浮出来"。
     */
    /** 图层（线、点）可以画了没有 —— 见 [overlayMs] */
    var overlayReady by remember { mutableStateOf(overlayMs <= 0L) }
    LaunchedEffect(overlayMs) {
        if (overlayReady) return@LaunchedEffect
        delay(overlayMs)
        overlayReady = true
    }
    /** 线"长出来"的动画只做一次；之后的重画直接出全量 */
    var grewOnce by remember { mutableStateOf(false) }
    var growJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()


    var covered by remember { mutableStateOf(true) }
    val coverAlpha = remember { Animatable(1f) }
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

    var hintHidden by remember { mutableStateOf(false) }
    // 上次进这个页面之后没有正常退出 —— 说明创建/渲染 MapView 时把进程搞挂了。
    // 只可能来自原生崩溃（Java 层我们全都 try/catch 了），所以这一版**不再自动重试**：
    // 先给降级面板，用户想再试一次才创建。否则会陷入「点一次崩一次」。
    // 清掉旧版本遗留的误判标记，避免用户一直卡在「上次没有正常打开」提示页
    val crashedBeforeInit = remember {
        if (prefs.contains(LEGACY_KEY_INFLIGHT)) {
            prefs.edit().remove(LEGACY_KEY_INFLIGHT).apply()
        }
        prefs.getBoolean(KEY_INFLIGHT, false)
    }
    var crashedBefore by remember { mutableStateOf(crashedBeforeInit) }
    var forceRetry by remember { mutableStateOf(false) }
    // 每次进页面都会往 KEY_STEP 里写进度（step()），那是排查用的记录，
    // 界面上不再显示（曾经摆在崩溃面板上，对用户只是噪音）
    // 选点模式下已经取下的点
    var picked by remember { mutableStateOf<GeoPoint?>(null) }
    var markerObj by remember { mutableStateOf<Marker?>(null) }

    // ---- 逐张核对用的缩略图 ----
    // 整组一次性加载完再赋值：一张一张地赋值会让地图重画 N 次，
    // 每次都重新 moveCamera，把用户正在做的平移硬拽回初始视野。
    var thumbs by remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf<Map<String, Bitmap>>(emptyMap())
    }
    /**
     * 藏掉参考照片和走廊，只留推断出来的那个针。
     *
     * 参考图密集或和落点挨得很近时，缩略图会压住真正要看的位置；
     * 默认不藏（依据先给全），需要时一键收起来。
     */
    var pinPlaceName by remember(pin?.wgs) { mutableStateOf<String?>(null) }
    LaunchedEffect(pin?.wgs) {
        val g = pin?.wgs
        pinPlaceName = if (g != null && g.isValid) {
            GeoCoder.resolve(ctx, g)
        } else null
    }

    var hideRefs by rememberSaveable { mutableStateOf(false) }
    /** 「拍摄位置」与「修改位置」共用是否叠加显示前后邻近照片开关（通过 SharedPreferences 实时联动） */
    var showNearby by remember { mutableStateOf(prefs.getBoolean(KEY_SHOW_NEARBY, false)) }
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
    val pinPrevShowNearby = remember(pin?.path, picking?.photoPath) { BooleanArray(1) { showNearby } }
    val pinCamReady = remember(pin?.path) { BooleanArray(1) { false } }
    val pickCamReady = remember(evidence?.targetKey, picking?.name) { BooleanArray(1) { false } }
    val pinPrevRawCount = remember(pin?.path, picking?.photoPath) { IntArray(1) { 0 } }
    // marker → 照片路径。高德 Marker 没有可靠的扩展字段，用 identity map 记最稳：
    // 键是 addMarker 返回的那个对象本身，不依赖 equals 实现。
    val markerKeys = remember { IdentityHashMap<Marker, String>() }
    val markerInfos = remember { IdentityHashMap<Marker, MarkerHitEntry>() }
    val markerOrderRef = remember { IntArray(1) { 0 } }
    val photoClusterMarkers = remember { ArrayList<Marker>() }
    val activeClusterEntries = remember { ArrayList<ClusterMarkerEntry>() }
    val renderClusterNodes = remember { ArrayList<ClusterRenderNode>() }
    val photoCardCache = remember { HashMap<String, CardRenderBitmap>() }
    val clusterPaintCache = remember { ClusterCanvasPaintCache() }
    val fadingOutClusterMarkers = remember { ArrayList<Marker>() }
    var clusterAnimJob by remember { mutableStateOf<Job?>(null) }
    var orbitAnimJob by remember { mutableStateOf<Job?>(null) }
    val orbitSpring = remember {
        FloatSpringSpec(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    var mapViewportW by remember { mutableStateOf(0) }
    var mapViewportH by remember { mutableStateOf(0) }
    var lastOrbitSolveSig by remember { mutableStateOf("") }
    var isPinDragging by remember { mutableStateOf(false) }
    val dragMapOffsetY = remember { Animatable(0f) }
    val lastMapTouch = remember { arrayOfNulls<PointF>(1) }
    val lastMapTouchMs = remember { LongArray(1) }
    /** 拖推断针时要让误差圈跟着走，否则会「针在这、圈在那」 */
    var inferCircle by remember { mutableStateOf<Circle?>(null) }
    /** 推断针本身：点地图改位置时要把它挪过去，不能重画整张图（会跳视野） */
    var inferMarker by remember { mutableStateOf<Marker?>(null) }
    /** 叠加在地图上方的 Compose 有向轨迹、360°环绕缩略图节点与置顶定位针状态（由 Projection 同步屏幕坐标） */
    val activeTrackBindings = remember { ArrayList<TrackAnchorBinding>() }
    val activeTrackLatLngs = remember { ArrayList<LatLng>() }
    val activeExcludeNodes = remember { ArrayList<ExcludeNodeSpec>() }
    val pinGeoRef = remember { arrayOfNulls<LatLng>(1) }
    var overlayTrackPoints by remember { mutableStateOf<List<PointF>>(emptyList()) }
    var overlayTrackColor by remember { mutableStateOf(androidx.compose.ui.graphics.Color(0xFF00C46B)) }
    var overlayTrackColorArgb by remember { mutableStateOf(0xFF00C46B.toInt()) }
    var overlayMapZoom by remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf(15f)
    }
    var overlayDrawTick by remember { mutableStateOf(0L) }
    var overlayExcludeRects by remember { mutableStateOf<List<TrackExcludeRect>>(emptyList()) }
    var pinScreenPt by remember { mutableStateOf<PointF?>(null) }
    var pinBubbleOpen by remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf(false)
    }
    var pinBubbleTitle by remember { mutableStateOf("") }
    var pinBubbleSnippet by remember { mutableStateOf("") }
    val latestMap = remember { arrayOfNulls<AMap>(1) }
    val latestMapView = remember { arrayOfNulls<TextureMapView>(1) }
    val nativePulseTrack = remember { NativePulseTrackController() }
    val trailStopStates = remember { ArrayList<TrailStopState>() }
    val trailLineStates = remember { ArrayList<TrailLineState>() }
    val currentTrailStopDp = remember { IntArray(1) { 14 } }
    val currentTrailBrokenDp = remember { FloatArray(1) { 4.5f } }
    var clusterCellMeters by remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        mutableStateOf(30.0)
    }
    val lastRenderedClusterCell = remember(evidence?.targetKey, pin?.path, picking?.photoPath) {
        DoubleArray(1) { 30.0 }
    }
    // 参考照片按当前缩放比例尺自适应合并：远景按屏幕占地自动合并防重叠，放大时单调拆分成单张
    val refClusters = remember(evidence, clusterCellMeters) {
        clusterRefs(evidence?.refs ?: emptyList(), cellMeters = clusterCellMeters)
    }
    val contextRefClusters = remember(evidence, clusterCellMeters) {
        clusterRefs(evidence?.contextRefs ?: emptyList(), cellMeters = clusterCellMeters)
    }
    val nearbyRefs = pin?.nearby ?: picking?.nearby ?: emptyList()
    val pinNearbyClusters = remember(nearbyRefs, clusterCellMeters) {
        clusterRefs(nearbyRefs, cellMeters = clusterCellMeters)
    }
    // 上一次画图时的「指纹」。缩略图到齐后增量更新卡片，切页或模式变化才完整重画。
    var drawnKey by remember { mutableStateOf<String?>(null) }
    var drawnStructureKey by remember { mutableStateOf<String?>(null) }
    val density = LocalDensity.current
    val markerPx = with(density) { MARKER_DP.dp.roundToPx() }
    val contextMarkerPx = with(density) { CONTEXT_MARKER_DP.dp.roundToPx() }
    val stopMarkerPx = with(density) { STOP_MARKER_DP.dp.roundToPx() }
    val redPinWPx = with(density) { 38.dp.roundToPx() }
    val redPinHPx = with(density) { 48.dp.roundToPx() }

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
    val sat = satellite
    val isDarkMap = AppColor.colors.isDark
    val pickPoint = picked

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
    LaunchedEffect(
        evidence?.targetKey,
        evidence?.contextRefs?.size,
        pin?.path,
        pin?.nearby?.size,
        picking?.photoPath,
        picking?.nearby?.size
    ) {
        val ev = evidence
        val keys = buildList {
            // 目标照片：选点页从 photoPath 拿（evidence 可能为空），其余从 evidence / pin。
            picking?.photoPath?.let { add(it) }
            if (ev != null) {
                if (ev.targetKey.isNotBlank() && !ev.targetKey.startsWith("batch:")) {
                    add(ev.targetKey)
                }
                ev.refs.forEach { add(it.key) }
                ev.contextRefs.forEach { add(it.key) }
            }
            pin?.path?.let { add(it) }
            pin?.nearby?.forEach { add(it.key) }
            picking?.nearby?.forEach { add(it.key) }
        }.distinct()
        if (keys.isEmpty()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            keys.mapNotNull { key ->
                val img = ImageLoader.load(key, MARKER_THUMB_PX) ?: return@mapNotNull null
                val bmp = runCatching { img.asAndroidBitmap() }.getOrNull()
                    ?: return@mapNotNull null
                key to bmp
            }.toMap()
        }
        thumbs = loaded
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
    Column(
        Modifier
            .fillMaxSize()
            .background(appColors.surfaceChrome)
            .statusBarsPadding()
    ) {
        // 52dp 冷灰顶栏 + 0.5dp 分割线 + 44dp 图标热区 + 15sp 右侧文字操作
        AppTopBar(
            navigationIcon = {
                AppTopBarIconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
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
                        pin != null -> pinPlaceName
                        else -> null
                    }
                    sub?.let {
                        Text(
                            it,
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            color = appColors.text3
                        )
                    }
                }
            },
            actions = {
                if (evidence?.refs?.isNotEmpty() == true || evidence?.contextRefs?.isNotEmpty() == true) {
                    AppTopBarTextAction(
                        text = if (hideRefs) "显示参考" else "隐藏参考",
                        color = if (hideRefs) appColors.primary else appColors.text2,
                        onClick = { hideRefs = !hideRefs }
                    )
                } else if ((pin != null || picking?.isModify == true) && (nearbyRefs.isNotEmpty() || onNearbyMaxChange != null)) {
                    AppTopBarTextAction(
                        text = if (showNearby) "隐藏周边" else "显示周边",
                        color = if (showNearby) appColors.primary else appColors.text2,
                        onClick = {
                            val next = !showNearby
                            showNearby = next
                            prefs.edit().putBoolean(KEY_SHOW_NEARBY, next).apply()
                        }
                    )
                }
                if (MapConfig.keyReady && consented && !crashedBefore) {
                    AppTopBarTextAction(
                        text = if (satellite) "普通图" else "卫星图",
                        color = if (satellite) appColors.primary else appColors.text2,
                        onClick = {
                            val next = !satellite
                            satellite = next
                            prefs.edit().putBoolean(KEY_SATELLITE, next).apply()
                        }
                    )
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
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { c: Context ->
                            // 创建之前先立「遗嘱」：进程要是在下一步挂了，标记会留下，
                            // 下次进来就知道「上一次死在这一步」，不会变成点一次崩一次。
                            step(prefs, "create:begin")
                            prefs.edit().putBoolean(KEY_INFLIGHT, true).apply()
                            // 整个创建过程都可能抛（隐私接口顺序、so 没加载、key 非法），
                            // 并且是从**组合期**往上抛的 —— 不接住就是直接闪退。
                            val mv = runCatching { MapCore.obtain(c, activity) }
                                .getOrElse { e ->
                                    // 异常原文只进 logcat：界面上摆一串类名和消息，
                                    // 对用户没有任何可操作性；已由 Java 层接住，不留闪退标记
                                    Log.w(TAG, "map create failed", e)
                                    prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                                    failure = "地图加载失败，请稍后重试"
                                    null
                                }
                            if (mv == null) {
                                FrameLayout(c)
                            } else {
                                mv.layoutParams = android.view.ViewGroup.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                // 认领使用权：之后上一页被销毁时就不会再把它 pause 掉；
                                // attach/layout 同步由 MapCore 单次挂监听统一负责，避免跨页重复叠监听。
                                MapCore.claim(ownerToken, activity)
                                step(prefs, "create:ok")
                                mv
                            }
                        },
                        onRelease = {
                            // 只暂停，不销毁：销毁重建正是"第二次打开必崩"的成因。
                            // 而且只有**还是主人**时才暂停 —— 转场里新页可能已经接管了它。
                            MapCore.releaseIfOwner(ownerToken)
                        },
                        update = { view ->
                            // 地图已经被释放/换掉之后，任何 AMap 调用都会落进原生层
                            if (!MapCore.isCurrent(view)) return@AndroidView
                            latestMapView[0] = view as? TextureMapView
                            val map: AMap = runCatching { (view as TextureMapView).map }.getOrNull()
                                ?: return@AndroidView
                            // 已有位置（原图坐标 / 之前写过的）优先当视野中心：
                            // 从详情页直接进来时可能一张参考照片都没有，全靠这个点定位
                            val start = pin?.wgs ?: picking?.current ?: picking?.hint ?: picked
                                ?: trail?.photos?.firstOrNull()?.wgs
                                ?: dots?.firstOrNull()?.wgs
                                ?: evidence?.inferred?.wgs
                                ?: evidence?.refs?.firstOrNull()?.wgs
                                ?: evidence?.corridor?.from
                                ?: evidence?.contextRefs?.firstOrNull()?.wgs
                                ?: DEFAULT_CENTER
                            val gcj = Geo.wgs84ToGcj02(start)
                            val target = LatLng(gcj.lat, gcj.lon)
                            // 「这一页在画什么」。回来后靠它判断：同一张就复原镜头，
                            // 换了一张才重新 fit。
                            val camKey = when {
                                pin != null -> "pin:${pin.label}"
                                !trail.none() -> "trail:${trail?.photos?.size}:${trail?.stops?.size}"
                                !dots.isNullOrEmpty() -> "dots:${dots.size}"
                                evidence != null || picking != null ->
                                    "pick:${evidence?.targetKey ?: "-"}:${picking?.name ?: "-"}"
                                else -> "stage"
                            }
                            // 「指纹」= 这一屏该画什么。缩略图到齐、切到另一张照片，
                            // 都会让指纹变；普通重组不会。用指纹而不是 prepared 布尔值，
                            // 是为了缩略图异步回来后能重画一次，同时不打断用户的平移缩放。
                            val structureKey = buildString {
                                append(pin?.label ?: "-").append('|')
                                append(nearbyRefs.size).append('|')
                                append(if (showNearby) "nb" else "solo").append('|')
                                append(dots?.size ?: -1).append('|')
                                append(trail?.photos?.size ?: -1).append('|')
                                append(evidence?.targetKey ?: "-").append('|')
                                append(evidence?.contextRefs?.size ?: 0).append('|')
                                append(if (picking?.current == null) "none" else "has").append('|')
                                append(if (hideRefs) "hide" else "show").append('|')
                                append(picked?.toString() ?: "-")
                                append(if (overlayReady) "|R" else "|P")
                            }
                            val print = "$structureKey|${thumbs.size}"
                            fun llPt(p: GeoPoint): LatLng {
                                val g = Geo.wgs84ToGcj02(p)
                                return LatLng(g.lat, g.lon)
                            }
                            fun rebuildTrackBindings(currentRefNodes: List<ClusterRenderNode>) {
                                activeTrackBindings.clear()
                                if (!trail.none() || !dots.isNullOrEmpty() || hideRefs) return
                                val ev = evidence ?: return
                                fun nodeContaining(wgs: GeoPoint): ClusterRenderNode? =
                                    currentRefNodes.firstOrNull { n ->
                                        val refHit = refClusters.firstOrNull { cl ->
                                            cl.refs.any { it.wgs == wgs }
                                        }
                                        refHit != null && refHit.refs.first().key in n.memberKeys
                                    } ?: currentRefNodes.minByOrNull { n ->
                                        Geo.distanceMeters(
                                            Geo.gcj02ToWgs84(GeoPoint(n.toPos.latitude, n.toPos.longitude)),
                                            wgs
                                        )
                                    }

                                val c = ev.corridor
                                if (c != null) {
                                    val fromLL = llPt(c.from)
                                    val toLL = llPt(c.to)
                                    activeTrackBindings.add(TrackAnchorBinding(nodeContaining(c.from), fromLL))
                                    activeTrackBindings.add(TrackAnchorBinding(nodeContaining(c.to), toLL))
                                } else if (ev.refs.size >= 2) {
                                    val orderedClusters = refClusters.sortedBy { cl ->
                                        cl.refs.minOfOrNull { it.epochSeconds ?: Long.MAX_VALUE } ?: Long.MAX_VALUE
                                    }
                                    var lastWgs: GeoPoint? = null
                                    orderedClusters.forEach { cl ->
                                        if (lastWgs == null || Geo.distanceMeters(lastWgs!!, cl.wgs) >= 1.0) {
                                            val firstKey = cl.refs.first().key
                                            val bound = currentRefNodes.firstOrNull { firstKey in it.memberKeys }
                                            activeTrackBindings.add(TrackAnchorBinding(bound, llPt(cl.wgs)))
                                            lastWgs = cl.wgs
                                        }
                                    }
                                }
                            }
                            fun syncClusterMarkersInPlace(animateTransition: Boolean = false) {
                                clusterAnimJob?.cancel()
                                clusterAnimJob = null
                                fadingOutClusterMarkers.forEach { fm -> runCatching { fm.remove() } }
                                fadingOutClusterMarkers.clear()
                                activeClusterEntries.forEach { ce ->
                                    runCatching {
                                        ce.marker.position = ce.pos
                                    }
                                }

                                val pinOnlyNodes = activeExcludeNodes.filter { it.isPin }
                                activeExcludeNodes.clear()
                                activeExcludeNodes.addAll(pinOnlyNodes)

                                val desired = ArrayList<DesiredClusterMarker>()
                                when {
                                    !trail.none() || !dots.isNullOrEmpty() -> Unit
                                    picking?.isModify != true && (picking != null || (evidence != null && !evidence.isEmpty)) -> {
                                        if (!hideRefs) {
                                            contextRefClusters.forEachIndexed { idx, cl ->
                                                val pos = llPt(cl.wgs)
                                                val first = cl.refs.first()
                                                val thumbBmp = thumbs[first.key]
                                                val cardKey = "${first.key}|${thumbBmp != null}|$contextMarkerPx|$RING_CONTEXT|${cl.refs.size}|${first.timeText}|ctx"
                                                val card = photoCardCache.getOrPut(cardKey) {
                                                    photoCardRenderBitmap(
                                                        src = thumbBmp,
                                                        sizePx = contextMarkerPx,
                                                        ring = RING_CONTEXT,
                                                        badge = cl.refs.size,
                                                        timeText = first.timeText,
                                                        isPrimary = false,
                                                        anchorBelowCard = true
                                                    )
                                                }
                                                val z = 1f + idx * 0.001f
                                                val hitIcon = transparentRectIcon(
                                                    kotlin.math.round(card.widthPx).toInt().coerceAtLeast(1),
                                                    kotlin.math.round(card.cardHeightPx).toInt().coerceAtLeast(1)
                                                )
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title(
                                                        if (cl.refs.size > 1) "${cl.refs.size} 张外围参考"
                                                        else "外围参考照片"
                                                    )
                                                    .snippet(first.snippet)
                                                    .zIndex(z)
                                                if (hitIcon != null) {
                                                    opts.icon(hitIcon).anchor(0.5f, 0.5f)
                                                } else {
                                                    opts.alpha(0f).anchor(0.5f, 0.5f)
                                                }
                                                desired.add(
                                                    DesiredClusterMarker(
                                                        sig = "ctx|${first.key}|${cl.refs.size}|${thumbBmp != null}",
                                                        pos = pos,
                                                        firstKey = first.key,
                                                        memberKeys = cl.refs.mapTo(HashSet()) { it.key },
                                                        zIndex = z,
                                                        opts = opts,
                                                        hitWidthPx = card.widthPx,
                                                        hitHeightPx = card.cardHeightPx,
                                                        hitAnchorY = 0.5f,
                                                        card = card,
                                                        showAnchorDot = true,
                                                        anchorArgb = 0xFF8C96A5.toInt(),
                                                        stemGapPx = card.stemGapPx,
                                                        isCoreRef = false
                                                    )
                                                )
                                            }
                                            refClusters.forEachIndexed { idx, cl ->
                                                val pos = llPt(cl.wgs)
                                                val first = cl.refs.first()
                                                val thumbBmp = thumbs[first.key]
                                                val cardKey = "${first.key}|${thumbBmp != null}|$markerPx|$RING_CORE_REF|${cl.refs.size}|${first.timeText}|ref"
                                                val card = photoCardCache.getOrPut(cardKey) {
                                                    photoCardRenderBitmap(
                                                        src = thumbBmp,
                                                        sizePx = markerPx,
                                                        ring = RING_CORE_REF,
                                                        badge = cl.refs.size,
                                                        timeText = first.timeText,
                                                        isPrimary = true,
                                                        anchorBelowCard = true
                                                    )
                                                }
                                                val z = 2f + idx * 0.001f
                                                val hitIcon = transparentRectIcon(
                                                    kotlin.math.round(card.widthPx).toInt().coerceAtLeast(1),
                                                    kotlin.math.round(card.cardHeightPx).toInt().coerceAtLeast(1)
                                                )
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title(
                                                        if (cl.refs.size > 1) "${cl.refs.size} 张参考照片"
                                                        else "参考照片"
                                                    )
                                                    .snippet(first.snippet)
                                                    .zIndex(z)
                                                if (hitIcon != null) {
                                                    opts.icon(hitIcon).anchor(0.5f, 0.5f)
                                                } else {
                                                    opts.alpha(0f).anchor(0.5f, 0.5f)
                                                }
                                                desired.add(
                                                    DesiredClusterMarker(
                                                        sig = "ref|${first.key}|${cl.refs.size}|${thumbBmp != null}",
                                                        pos = pos,
                                                        firstKey = first.key,
                                                        memberKeys = cl.refs.mapTo(HashSet()) { it.key },
                                                        zIndex = z,
                                                        opts = opts,
                                                        hitWidthPx = card.widthPx,
                                                        hitHeightPx = card.cardHeightPx,
                                                        hitAnchorY = 0.5f,
                                                        card = card,
                                                        showAnchorDot = true,
                                                        anchorArgb = overlayTrackColorArgb,
                                                        stemGapPx = card.stemGapPx,
                                                        isCoreRef = true
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        if (showNearby && (pin != null || picking?.isModify == true) && pinNearbyClusters.isNotEmpty()) {
                                            pinNearbyClusters.forEachIndexed { idx, cl ->
                                                val pos = llPt(cl.wgs)
                                                val first = cl.refs.first()
                                                val thumbBmp = thumbs[first.key]
                                                val cardKey = "${first.key}|${thumbBmp != null}|$contextMarkerPx|$RING_REF|${cl.refs.size}|${first.timeText}|nb"
                                                val card = photoCardCache.getOrPut(cardKey) {
                                                    photoCardRenderBitmap(
                                                        src = thumbBmp,
                                                        sizePx = contextMarkerPx,
                                                        ring = RING_REF,
                                                        badge = cl.refs.size,
                                                        timeText = first.timeText,
                                                        isPrimary = true,
                                                        anchorBelowCard = false
                                                    )
                                                }
                                                val z = 1f + idx * 0.001f
                                                val hitIcon = transparentRectIcon(
                                                    kotlin.math.round(card.widthPx).toInt().coerceAtLeast(1),
                                                    kotlin.math.round(card.cardHeightPx).toInt().coerceAtLeast(1)
                                                )
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title(
                                                        if (cl.refs.size > 1) "${cl.refs.size} 张邻近照片"
                                                        else "邻近照片"
                                                    )
                                                    .snippet(first.snippet)
                                                    .zIndex(z)
                                                if (hitIcon != null) {
                                                    opts.icon(hitIcon).anchor(0.5f, 0.5f)
                                                } else {
                                                    opts.alpha(0f).anchor(0.5f, 0.5f)
                                                }
                                                desired.add(
                                                    DesiredClusterMarker(
                                                        sig = "nb|${first.key}|${cl.refs.size}|${thumbBmp != null}",
                                                        pos = pos,
                                                        firstKey = first.key,
                                                        memberKeys = cl.refs.mapTo(HashSet()) { it.key },
                                                        zIndex = z,
                                                        opts = opts,
                                                        hitWidthPx = card.widthPx,
                                                        hitHeightPx = card.cardHeightPx,
                                                        hitAnchorY = 0.5f,
                                                        card = card,
                                                        showAnchorDot = true,
                                                        anchorArgb = 0xFF2F6BFF.toInt(),
                                                        stemGapPx = card.stemGapPx,
                                                        isCoreRef = false
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }

                                val prevEntries = ArrayList(activeClusterEntries)
                                val prevNodes = renderClusterNodes.filter { !it.fadingOut }
                                activeClusterEntries.clear()
                                renderClusterNodes.clear()
                                prevEntries.forEach { old ->
                                    photoClusterMarkers.remove(old.marker)
                                    markerKeys.remove(old.marker)
                                    markerInfos.remove(old.marker)
                                }

                                val desiredSigs = desired.mapTo(HashSet(desired.size * 2)) { it.sig }
                                val oldBySig = HashMap<String, ClusterMarkerEntry>(prevEntries.size * 2)
                                val oldNodeBySig = HashMap<String, ClusterRenderNode>(prevNodes.size * 2)
                                val removedEntries = ArrayList<ClusterMarkerEntry>()
                                val removedNodes = ArrayList<ClusterRenderNode>()
                                for (old in prevEntries) {
                                    if (old.sig in desiredSigs && !oldBySig.containsKey(old.sig)) {
                                        oldBySig[old.sig] = old
                                    } else {
                                        removedEntries.add(old)
                                    }
                                }
                                for (oldN in prevNodes) {
                                    if (oldN.sig in desiredSigs && !oldNodeBySig.containsKey(oldN.sig)) {
                                        oldNodeBySig[oldN.sig] = oldN
                                    } else {
                                        removedNodes.add(oldN)
                                    }
                                }

                                val addedList = ArrayList<DesiredClusterMarker>()
                                val animInNodes = ArrayList<ClusterRenderNode>()
                                val animOutNodes = ArrayList<ClusterRenderNode>()
                                val currentRefNodes = ArrayList<ClusterRenderNode>()

                                    orbitAnimJob?.cancel()
                                    orbitAnimJob = null
                                    lastOrbitSolveSig = ""
                                    for (spec in desired) {
                                        val reused = oldBySig[spec.sig]
                                        val reusedNode = oldNodeBySig[spec.sig]
                                        if (reused != null && reusedNode != null) {
                                            runCatching {
                                                reused.marker.zIndex = spec.zIndex
                                                reused.marker.position = spec.pos
                                            }
                                            photoClusterMarkers.add(reused.marker)
                                            markerKeys[reused.marker] = spec.firstKey
                                            markerInfos[reused.marker] = MarkerHitEntry(
                                                marker = reused.marker,
                                                key = spec.firstKey,
                                                position = spec.pos,
                                                zIndex = spec.zIndex,
                                                order = markerOrderRef[0]++,
                                                widthPx = spec.hitWidthPx,
                                                heightPx = spec.hitHeightPx,
                                                anchorY = spec.hitAnchorY
                                            )
                                            activeClusterEntries.add(reused.copy(pos = spec.pos, memberKeys = spec.memberKeys))
                                            val node = ClusterRenderNode(
                                                sig = spec.sig,
                                                key = spec.firstKey,
                                                memberKeys = spec.memberKeys,
                                                zIndex = spec.zIndex,
                                                fromPos = spec.pos,
                                                toPos = spec.pos,
                                                curPos = spec.pos,
                                                card = spec.card,
                                                showAnchorDot = spec.showAnchorDot,
                                                anchorArgb = spec.anchorArgb,
                                                stemGapPx = spec.stemGapPx,
                                                startAlpha = 1f,
                                                curAlpha = 1f,
                                                startScale = 1f,
                                                curScale = 1f,
                                                fadingOut = false,
                                                orbitInitialized = reusedNode.orbitInitialized,
                                                needsAvoidance = reusedNode.needsAvoidance,
                                                startOffsetX = reusedNode.curOffsetX,
                                                startOffsetY = reusedNode.curOffsetY,
                                                curOffsetX = reusedNode.curOffsetX,
                                                curOffsetY = reusedNode.curOffsetY,
                                                targetOffsetX = reusedNode.targetOffsetX,
                                                targetOffsetY = reusedNode.targetOffsetY
                                            )
                                            renderClusterNodes.add(node)
                                            if (spec.isCoreRef) currentRefNodes.add(node)
                                        } else {
                                            addedList.add(spec)
                                            val parentNode = if (animateTransition) {
                                                removedNodes.firstOrNull { old -> old.memberKeys.any { it in spec.memberKeys } }
                                            } else null
                                            val startPos = parentNode?.curPos ?: spec.pos
                                            val isSplitSlide = parentNode != null
                                            val startAlpha = if (animateTransition) {
                                                if (isSplitSlide) 0.15f else 0f
                                            } else 1f
                                            val startScale = if (animateTransition) {
                                                if (isSplitSlide) 0.84f else 0.90f
                                            } else 1f
                                            val optsCopy = spec.opts.position(spec.pos)
                                            map.addMarker(optsCopy)?.let { m ->
                                                runCatching { m.isInfoWindowEnable = false }
                                                photoClusterMarkers.add(m)
                                                markerKeys[m] = spec.firstKey
                                                markerInfos[m] = MarkerHitEntry(
                                                    marker = m,
                                                    key = spec.firstKey,
                                                    position = spec.pos,
                                                    zIndex = spec.zIndex,
                                                    order = markerOrderRef[0]++,
                                                    widthPx = spec.hitWidthPx,
                                                    heightPx = spec.hitHeightPx,
                                                    anchorY = spec.hitAnchorY
                                                )
                                                activeClusterEntries.add(
                                                    ClusterMarkerEntry(
                                                        marker = m,
                                                        sig = spec.sig,
                                                        pos = spec.pos,
                                                        memberKeys = spec.memberKeys
                                                    )
                                                )
                                            }
                                            val inheritedOrbit = parentNode != null && parentNode.orbitInitialized
                                            val restOy = -spec.card.cardHeightPx * 0.5f
                                            val node = ClusterRenderNode(
                                                sig = spec.sig,
                                                key = spec.firstKey,
                                                memberKeys = spec.memberKeys,
                                                zIndex = spec.zIndex,
                                                fromPos = startPos,
                                                toPos = spec.pos,
                                                curPos = startPos,
                                                card = spec.card,
                                                showAnchorDot = spec.showAnchorDot,
                                                anchorArgb = spec.anchorArgb,
                                                stemGapPx = spec.stemGapPx,
                                                startAlpha = startAlpha,
                                                curAlpha = startAlpha,
                                                startScale = startScale,
                                                curScale = startScale,
                                                fadingOut = false,
                                                orbitInitialized = inheritedOrbit,
                                                needsAvoidance = parentNode?.needsAvoidance ?: false,
                                                startOffsetX = parentNode?.curOffsetX ?: 0f,
                                                startOffsetY = parentNode?.curOffsetY ?: restOy,
                                                curOffsetX = parentNode?.curOffsetX ?: 0f,
                                                curOffsetY = parentNode?.curOffsetY ?: restOy,
                                                targetOffsetX = parentNode?.curOffsetX ?: 0f,
                                                targetOffsetY = parentNode?.curOffsetY ?: restOy
                                            )
                                            renderClusterNodes.add(node)
                                            if (spec.isCoreRef) currentRefNodes.add(node)
                                            if (animateTransition) {
                                                animInNodes.add(node)
                                            }
                                        }
                                    }

                                    for (old in removedEntries) {
                                        runCatching { old.marker.remove() }
                                    }
                                    if (animateTransition) {
                                        for (oldN in removedNodes) {
                                            val mergedTarget = addedList.firstOrNull { a ->
                                                a.memberKeys.any { it in oldN.memberKeys }
                                            }
                                            val outNode = ClusterRenderNode(
                                                sig = oldN.sig,
                                                key = oldN.key,
                                                memberKeys = oldN.memberKeys,
                                                zIndex = oldN.zIndex - 0.5f,
                                                fromPos = oldN.curPos,
                                                toPos = mergedTarget?.pos ?: oldN.curPos,
                                                curPos = oldN.curPos,
                                                card = oldN.card,
                                                showAnchorDot = oldN.showAnchorDot,
                                                anchorArgb = oldN.anchorArgb,
                                                stemGapPx = oldN.stemGapPx,
                                                startAlpha = oldN.curAlpha,
                                                curAlpha = oldN.curAlpha,
                                                startScale = oldN.curScale,
                                                curScale = oldN.curScale,
                                                fadingOut = true,
                                                orbitInitialized = oldN.orbitInitialized,
                                                needsAvoidance = oldN.needsAvoidance,
                                                startOffsetX = oldN.curOffsetX,
                                                startOffsetY = oldN.curOffsetY,
                                                curOffsetX = oldN.curOffsetX,
                                                curOffsetY = oldN.curOffsetY,
                                                targetOffsetX = oldN.curOffsetX,
                                                targetOffsetY = oldN.curOffsetY
                                            )
                                            renderClusterNodes.add(outNode)
                                            animOutNodes.add(outNode)
                                        }
                                    }

                                renderClusterNodes.sortBy { it.zIndex }
                                rebuildTrackBindings(currentRefNodes)
                                latestMap[0]?.let { syncOverlayProjection(it) }

                                if (animInNodes.isNotEmpty() || animOutNodes.isNotEmpty()) {
                                    clusterAnimJob = scope.launch {
                                        val durSec = 0.22f
                                        var startNs = 0L
                                        while (true) {
                                            var done = false
                                            withFrameNanos { now ->
                                                if (startNs == 0L) startNs = now
                                                val raw = (((now - startNs) / 1_000_000_000f) / durSec).coerceIn(0f, 1f)
                                                val inv = 1f - raw
                                                val ease = 1f - inv * inv * inv
                                                for (n in animInNodes) {
                                                    n.curAlpha = n.startAlpha + (1f - n.startAlpha) * ease
                                                    n.curScale = n.startScale + (1f - n.startScale) * ease
                                                    n.curPos = if (n.fromPos.latitude != n.toPos.latitude || n.fromPos.longitude != n.toPos.longitude) {
                                                        LatLng(
                                                            n.fromPos.latitude + (n.toPos.latitude - n.fromPos.latitude) * ease,
                                                            n.fromPos.longitude + (n.toPos.longitude - n.fromPos.longitude) * ease
                                                        )
                                                    } else n.toPos
                                                }
                                                for (o in animOutNodes) {
                                                    o.curAlpha = o.startAlpha * (1f - ease)
                                                    o.curScale = o.startScale + (0.85f - o.startScale) * ease
                                                    o.curPos = if (o.fromPos.latitude != o.toPos.latitude || o.fromPos.longitude != o.toPos.longitude) {
                                                        LatLng(
                                                            o.fromPos.latitude + (o.toPos.latitude - o.fromPos.latitude) * ease,
                                                            o.fromPos.longitude + (o.toPos.longitude - o.fromPos.longitude) * ease
                                                        )
                                                    } else o.toPos
                                                }
                                                latestMap[0]?.let { syncOverlayProjection(it) }
                                                done = raw >= 1f
                                            }
                                            if (done) break
                                        }
                                        renderClusterNodes.removeAll { it.fadingOut }
                                        for (n in animInNodes) {
                                            n.curAlpha = 1f
                                            n.curScale = 1f
                                            n.curPos = n.toPos
                                        }
                                        latestMap[0]?.let { syncOverlayProjection(it) }
                                        clusterAnimJob = null
                                    }
                                }
                            }
                            if (drawnStructureKey == structureKey &&
                                drawnKey != print &&
                                trail.none() &&
                                dots.isNullOrEmpty()
                            ) {
                                drawnKey = print
                                syncClusterMarkersInPlace(animateTransition = true)
                                syncOverlayProjection(map)
                            } else if (drawnKey != print) {
                                runCatching {
                                    latestMap[0] = map
                                    fun syncClusterCellForMap() {
                                        if (!trail.none() || !dots.isNullOrEmpty()) return
                                        val nextCell = clusterCellMetersForScale(
                                            runCatching { map.scalePerPixel }.getOrNull(),
                                            markerPx
                                        )
                                        if (nextCell != clusterCellMeters) {
                                            clusterCellMeters = nextCell
                                        }
                                    }
                                    map.setOnMapLoadedListener {
                                        loaded = true
                                        MapCore.loadedOnce = true
                                        step(prefs, "loaded")
                                        prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                                        runCatching { map.setMapTextZIndex(2) }
                                        syncClusterCellForMap()
                                        syncOverlayProjection(map)
                                    }
                                    map.uiSettings.isZoomControlsEnabled = true
                                    map.uiSettings.isScaleControlsEnabled = true
                                    map.uiSettings.isCompassEnabled = true
                                    // 从这一页出去再回来（点参考图看详情的典型路径）时，
                                    // 整个 MapStage 重新组合、remember 全丢。镜头按 key 记着：
                                    // 还是同一张就还原，不然用户刚调好的缩放平移会被 fit 冲掉。
                                    val restored = MapCameraMemo.key == camKey &&
                                        MapCameraMemo.center != null
                                    if (restored) {
                                        runCatching {
                                            val curCam = map.cameraPosition
                                            val memoCenter = MapCameraMemo.center!!
                                            val movedMeters = if (curCam != null) {
                                                Geo.distanceMeters(
                                                    GeoPoint(curCam.target.latitude, curCam.target.longitude),
                                                    GeoPoint(memoCenter.latitude, memoCenter.longitude)
                                                )
                                            } else Double.MAX_VALUE
                                            if (curCam == null ||
                                                movedMeters > 1.0 ||
                                                kotlin.math.abs(curCam.zoom - MapCameraMemo.zoom) > 0.05f
                                            ) {
                                                map.moveCamera(
                                                    CameraUpdateFactory.newLatLngZoom(
                                                        memoCenter,
                                                        MapCameraMemo.zoom
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    fun syncTrailScaleForZoom(zoom: Float, updateStopIcons: Boolean) {
                                        if (trailLineStates.isNotEmpty()) {
                                            val nextBrokenDp = trailBrokenDpForZoom(zoom)
                                            if (nextBrokenDp != currentTrailBrokenDp[0]) {
                                                currentTrailBrokenDp[0] = nextBrokenDp
                                                val nextSolidDp = trailSolidDpForZoom(zoom)
                                                val brokenPx = with(density) { nextBrokenDp.dp.toPx() }
                                                val solidPx = with(density) { nextSolidDp.dp.toPx() }
                                                val haloPx = with(density) { (nextSolidDp + 2.5f).dp.toPx() }
                                                trailLineStates.forEach { ls ->
                                                    runCatching {
                                                        if (ls.continuous) {
                                                            ls.halo?.width = haloPx
                                                            ls.poly.width = solidPx
                                                        } else {
                                                            ls.poly.width = brokenPx
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (!updateStopIcons || trailStopStates.isEmpty()) return
                                        val nextDp = trailStopDpForZoom(zoom)
                                        if (nextDp == currentTrailStopDp[0]) return
                                        currentTrailStopDp[0] = nextDp
                                        val nextPx = with(density) { nextDp.dp.roundToPx() }
                                        val showCount = nextDp >= 18
                                        trailStopStates.forEach { st ->
                                            stopMarkerIcon(st.color, st.count, nextPx, showCount)?.let { desc ->
                                                runCatching { st.marker.setIcon(desc) }
                                            }
                                            markerInfos[st.marker]?.let { info ->
                                                markerInfos[st.marker] = info.copy(
                                                    widthPx = nextPx.toFloat(),
                                                    heightPx = nextPx.toFloat()
                                                )
                                            }
                                        }
                                    }
                                    // 每次停手记一份，供下次回来复原；拖拽/缩放过程实时投影屏幕坐标同步覆盖层并平滑合并/拆分重合缩略图
                                    map.setOnCameraChangeListener(
                                        object : AMap.OnCameraChangeListener {
                                            override fun onCameraChange(p: CameraPosition?) {
                                                val z = p?.zoom ?: return
                                                syncTrailScaleForZoom(z, updateStopIcons = trailStopStates.size <= 60)
                                                syncOverlayProjection(map)
                                                syncClusterCellForMap()
                                            }

                                            override fun onCameraChangeFinish(p: CameraPosition?) {
                                                val c = p ?: return
                                                MapCameraMemo.key = camKey
                                                MapCameraMemo.center = c.target
                                                MapCameraMemo.zoom = c.zoom
                                                syncTrailScaleForZoom(c.zoom, updateStopIcons = true)
                                                syncOverlayProjection(map)
                                                syncClusterCellForMap()
                                            }
                                        }
                                    )
                                    // 复用同一个 MapView 时要清掉上一页留下的 marker 和点击回调
                                    clusterAnimJob?.cancel()
                                    clusterAnimJob = null
                                    orbitAnimJob?.cancel()
                                    orbitAnimJob = null
                                    lastOrbitSolveSig = ""
                                    isPinDragging = false
                                    fadingOutClusterMarkers.clear()
                                    activeClusterEntries.clear()
                                    renderClusterNodes.clear()
                                    activeTrackBindings.clear()
                                    activeTrackLatLngs.clear()
                                    nativePulseTrack.clear()
                                    map.clear()
                                    markerKeys.clear()
                                    markerInfos.clear()
                                    photoClusterMarkers.clear()
                                    markerOrderRef[0] = 0
                                    fun resolveTopMarkerKey(clicked: Marker): String? {
                                        val proj = runCatching { map.projection }.getOrNull()
                                        val freshTap = lastMapTouch[0]?.takeIf {
                                            SystemClock.uptimeMillis() - lastMapTouchMs[0] <= 1_500L
                                        }
                                        if (proj == null || freshTap == null || markerInfos.isEmpty()) {
                                            return if (trail.none()) null else markerKeys[clicked]
                                        }
                                        val boxes = if (trail.none() && renderClusterNodes.isNotEmpty()) {
                                            renderClusterNodes.mapIndexedNotNull { idx, node ->
                                                if (node.fadingOut || !node.hasScreen) return@mapIndexedNotNull null
                                                MarkerHitBox(
                                                    key = node.key,
                                                    screenX = node.screenX + node.curOffsetX,
                                                    screenY = node.screenY + node.curOffsetY,
                                                    zIndex = node.zIndex,
                                                    order = idx,
                                                    widthPx = node.card.widthPx,
                                                    heightPx = node.card.cardHeightPx,
                                                    anchorY = 0.5f
                                                )
                                            }
                                        } else {
                                            markerInfos.values.mapNotNull { info ->
                                                val scr = runCatching { proj.toScreenLocation(info.position) }.getOrNull()
                                                    ?: return@mapNotNull null
                                                MarkerHitBox(
                                                    key = info.key,
                                                    screenX = scr.x.toFloat(),
                                                    screenY = scr.y.toFloat(),
                                                    zIndex = info.zIndex,
                                                    order = info.order,
                                                    widthPx = info.widthPx,
                                                    heightPx = info.heightPx,
                                                    anchorY = info.anchorY
                                                )
                                            }
                                        }
                                        val bestKey = pickTopmostMarkerKey(
                                            candidates = boxes,
                                            tapX = freshTap.x,
                                            tapY = freshTap.y,
                                            allowSlop = !trail.none()
                                        )
                                        if (bestKey != null) {
                                            markerInfos.values.firstOrNull { it.key == bestKey }?.marker?.let { topM ->
                                                runCatching { topM.setToTop() }
                                            }
                                            return bestKey
                                        }
                                        return null
                                    }
                                    runCatching {
                                        map.setOnMapTouchListener { ev ->
                                            if (ev != null && (
                                                    ev.actionMasked == MotionEvent.ACTION_DOWN ||
                                                    ev.actionMasked == MotionEvent.ACTION_UP
                                                )
                                            ) {
                                                lastMapTouch[0] = PointF(ev.x, ev.y)
                                                lastMapTouchMs[0] = SystemClock.uptimeMillis()
                                            }
                                        }
                                    }
                                    activeTrackLatLngs.clear()
                                    activeExcludeNodes.clear()
                                    pinGeoRef[0] = null
                                    trailStopStates.clear()
                                    trailLineStates.clear()
                                    inferCircle = null
                                    inferMarker = null
                                    // 上一页可能是核对页（marker 点击会打开照片，针还能拖），
                                    // 残留的回调会让落点/选点模式的针也变成「点了就跳走」。
                                    // 核对页自己会在下面的分支里重新设回来。
                                    runCatching { map.setOnMarkerClickListener(null) }
                                    runCatching { map.setOnMarkerDragListener(null) }
                                    when {
                                        // 地图足迹：线按拍摄时间连；同一小片区域只留一个停留点。
                                        // 时间或距离过长的段画成虚线 —— 照片只记录「何时、在哪」，
                                        // 中间怎么走的没人知道，画实线等于替用户编了一段路。
                                        !trail.none() -> {
                                            map.setOnMapClickListener(null)
                                            // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                            map.setOnPOIClickListener(null)
                                            // 点停留点 = 打开那一处的第一张照片
                                            if (onOpenPhoto != null) {
                                                map.setOnMarkerClickListener { marker ->
                                                    val key = resolveTopMarkerKey(marker)
                                                    if (key != null) {
                                                        onOpenPhoto.invoke(key)
                                                        true
                                                    } else {
                                                        false
                                                    }
                                                }
                                            }
                                            val b = LatLngBounds.Builder()
                                            fun ll(p: GeoPoint): LatLng {
                                                val g = Geo.wgs84ToGcj02(p)
                                                return LatLng(g.lat, g.lon)
                                            }
                                            // 先把镜头对好：这一步只有纯 Kotlin 的建框 + 一次 moveCamera，
                                            // 很便宜，所以跟着地图一起做 —— 于是转场进行中，
                                            // 用户看到的就已经是"这一趟行程那片区域"的基础地图。
                                            trail?.legs?.forEach { leg ->
                                                b.include(ll(leg.from.wgs))
                                                b.include(ll(leg.to.wgs))
                                            }
                                            val stops = trail?.stops.orEmpty()
                                            stops.forEach { b.include(ll(it.wgs)) }
                                            // 一条航线常常横跨几天、几百公里，交给 fitOrZoom 判断级别
                                            if (!restored) fitOrZoom(map, b, target)

                                            // 线、点这些"图层"留到 [overlayMs] 之后再画：
                                            // 转场时先把基础地图铺上，停稳后再动它们，动画就不会被 JNI 拖住。
                                            // 注意先把指纹记下来再退出，否则下一次重组会反复重进这段。
                                            if (!overlayReady) {
                                                drawnKey = print
                                                return@runCatching
                                            }

                                            // 取消上一轮尚未完成的渐进绘制任务，防止重画后误改新图层
                                            growJob?.cancel()
                                            growJob = null

                                            // 按时间先后合并连续/断开段，不画方向箭头以保障地图滑动与缩放流畅
                                            val legs = trail?.legs.orEmpty()
                                            val runSpecs = ArrayList<TrailRunBuilder>()
                                            legs.forEach { leg ->
                                                val a = ll(leg.from.wgs)
                                                val z = ll(leg.to.wgs)
                                                val segW = kotlin.math.sqrt(leg.meters.coerceAtLeast(20.0))
                                                val cur = runSpecs.lastOrNull()
                                                if (cur != null &&
                                                    cur.continuous == leg.continuous &&
                                                    cur.pts.last().latitude == a.latitude &&
                                                    cur.pts.last().longitude == a.longitude
                                                ) {
                                                    cur.pts.add(z)
                                                    cur.segWeights.add(segW)
                                                } else {
                                                    runSpecs.add(
                                                        TrailRunBuilder(
                                                            continuous = leg.continuous,
                                                            pts = mutableListOf(a, z),
                                                            segWeights = mutableListOf(segW)
                                                        )
                                                    )
                                                }
                                            }

                                            // 将足迹连续/断开段使用与选点页同源的二次/Catmull-Rom 防甩尾平滑曲线采样细分
                                            val subSteps = when {
                                                legs.size <= 30 -> 14
                                                legs.size <= 90 -> 10
                                                else -> 6
                                            }
                                            runSpecs.forEach { spec ->
                                                val (smoothPts, smoothWeights) = smoothTrailRun(
                                                    rawPts = ArrayList(spec.pts),
                                                    rawWeights = ArrayList(spec.segWeights),
                                                    subdivisionsPerLeg = subSteps
                                                )
                                                if (smoothPts.size >= 2 && smoothWeights.size == smoothPts.size - 1) {
                                                    spec.pts.clear()
                                                    spec.pts.addAll(smoothPts)
                                                    spec.segWeights.clear()
                                                    spec.segWeights.addAll(smoothWeights)
                                                }
                                            }

                                            // 计算每段顶点和各停留点在全局时间线 [0f, 1f] 上的归一化进度
                                            val totalW = runSpecs.sumOf { it.segWeights.sum() }.coerceAtLeast(1.0)
                                            var accW = 0.0
                                            val vertTimelines = ArrayList<FloatArray>(runSpecs.size)
                                            for (spec in runSpecs) {
                                                if (spec.pts.isEmpty()) {
                                                    vertTimelines.add(FloatArray(0))
                                                    continue
                                                }
                                                val vt = FloatArray(spec.pts.size)
                                                vt[0] = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                for (k in spec.segWeights.indices) {
                                                    accW += spec.segWeights[k]
                                                    if (k + 1 < vt.size) {
                                                        vt[k + 1] = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                    }
                                                }
                                                vertTimelines.add(vt)
                                            }
                                            val photoTriggerT = HashMap<String, Float>(legs.size * 2 + 2)
                                            accW = 0.0
                                            for (leg in legs) {
                                                val t0 = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                accW += kotlin.math.sqrt(leg.meters.coerceAtLeast(20.0))
                                                val t1 = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                photoTriggerT.putIfAbsent(leg.from.key, t0)
                                                photoTriggerT.putIfAbsent(leg.to.key, t1)
                                            }

                                            val grow = !grewOnce
                                            val initZoom = map.cameraPosition?.zoom ?: 10f
                                            val initStopDp = trailStopDpForZoom(initZoom)
                                            currentTrailStopDp[0] = initStopDp
                                            val initStopPx = with(density) { initStopDp.dp.roundToPx() }
                                            val initShowCount = initStopDp >= 18
                                            val initBrokenDp = trailBrokenDpForZoom(initZoom)
                                            val initSolidDp = trailSolidDpForZoom(initZoom)
                                            currentTrailBrokenDp[0] = initBrokenDp
                                            val initBrokenPx = with(density) { initBrokenDp.dp.toPx() }
                                            val initSolidPx = with(density) { initSolidDp.dp.toPx() }
                                            val initHaloPx = with(density) { (initSolidDp + 2.5f).dp.toPx() }

                                            fun addStopMarker(i: Int, st: TrailTrack.Stop, alpha: Float): Marker? {
                                                val pos = ll(st.wgs)
                                                val color = when {
                                                    stops.size == 1 -> STOP_MID
                                                    i == 0 -> STOP_START
                                                    i == stops.lastIndex -> STOP_END
                                                    else -> STOP_MID
                                                }
                                                val curDp = currentTrailStopDp[0]
                                                val curPx = with(density) { curDp.dp.roundToPx() }
                                                val first = st.photos.first()
                                                val z = (if (i == 0 || i == stops.lastIndex) 4f else 3f) + i * 0.001f
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title("${i + 1}. ${TrailTrack.caption(st)}")
                                                    .snippet(first.name)
                                                    .zIndex(z)
                                                    .alpha(alpha)
                                                    .anchor(0.5f, 0.5f)
                                                stopMarkerIcon(
                                                    color,
                                                    st.photos.size,
                                                    curPx,
                                                    showCount = curDp >= 18
                                                )?.let { opts.icon(it) }
                                                val m = map.addMarker(opts)
                                                if (m != null) {
                                                    runCatching { m.isInfoWindowEnable = false }
                                                    markerKeys[m] = first.key
                                                    markerInfos[m] = MarkerHitEntry(
                                                        marker = m,
                                                        key = first.key,
                                                        position = pos,
                                                        zIndex = z,
                                                        order = markerOrderRef[0]++,
                                                        widthPx = curPx.toFloat(),
                                                        heightPx = curPx.toFloat(),
                                                        anchorY = 0.5f
                                                    )
                                                    trailStopStates.add(TrailStopState(m, color, st.photos.size))
                                                }
                                                return m
                                            }

                                            val animatedRuns = ArrayList<TrailGrowRun>(runSpecs.size)
                                            runSpecs.forEachIndexed { idx, spec ->
                                                val pts = spec.pts
                                                if (pts.size < 2) return@forEachIndexed
                                                val initPts = if (grow) listOf(pts[0], pts[0]) else ArrayList(pts)
                                                val color = if (spec.continuous) LEG_SOLID else LEG_BROKEN
                                                val width = if (spec.continuous) initSolidPx else initBrokenPx
                                                val halo = if (spec.continuous) {
                                                    map.addPolyline(
                                                        PolylineOptions().addAll(initPts)
                                                            .color(LEG_SOLID_HALO)
                                                            .width(initHaloPx)
                                                            .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                                                            .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                                                            .visible(!grow)
                                                            .zIndex(0.2f)
                                                    )
                                                } else null
                                                val opts = PolylineOptions().addAll(initPts)
                                                    .color(color)
                                                    .width(width)
                                                    .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                                                    .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                                                    .visible(!grow)
                                                    .zIndex(if (spec.continuous) 0.4f else 0.3f)
                                                if (!spec.continuous) {
                                                    val triTex = triangleDashTexture()
                                                    if (triTex != null) {
                                                        opts.setUseTexture(true)
                                                            .setCustomTexture(triTex)
                                                    } else {
                                                        opts.setDottedLine(true)
                                                            .setDottedLineType(PolylineOptions.DOTTEDLINE_TYPE_SQUARE)
                                                    }
                                                }
                                                val poly = map.addPolyline(opts)
                                                trailLineStates.add(TrailLineState(poly, halo, spec.continuous))
                                                if (grow) {
                                                    animatedRuns.add(
                                                        TrailGrowRun(
                                                            pts = pts,
                                                            vertT = vertTimelines[idx],
                                                            poly = poly,
                                                            halo = halo
                                                        )
                                                    )
                                                }
                                            }

                                            if (grow && (animatedRuns.isNotEmpty() || stops.isNotEmpty())) {
                                                val stopTriggers = FloatArray(stops.size) { i ->
                                                    if (i == 0) 0f
                                                    else stops[i].photos.mapNotNull { photoTriggerT[it.key] }.minOrNull()
                                                        ?: (i.toFloat() / stops.lastIndex.coerceAtLeast(1))
                                                }
                                                val stopOrder = stops.indices.sortedBy { stopTriggers[it] }
                                                val fadeStops = ArrayList<Pair<Marker, Float>>(stops.size)
                                                var nextStopPtr = 0
                                                while (nextStopPtr < stopOrder.size && stopTriggers[stopOrder[nextStopPtr]] <= 0.001f) {
                                                    val idx = stopOrder[nextStopPtr++]
                                                    addStopMarker(idx, stops[idx], alpha = 0f)?.let { m ->
                                                        fadeStops.add(m to 0f)
                                                    }
                                                }
                                                val drawDurSec = (0.72f + runSpecs.size * 0.04f + stops.size * 0.008f)
                                                    .coerceIn(0.8f, 1.35f)
                                                val fadeSec = 0.16f
                                                growJob = scope.launch {
                                                    var startNs = 0L
                                                    while (true) {
                                                        var doneAll = false
                                                        withFrameNanos { now ->
                                                            if (startNs == 0L) startNs = now
                                                            val elapsed = (now - startNs) / 1_000_000_000f
                                                            val raw = (elapsed / drawDurSec).coerceIn(0f, 1f)
                                                            val p = raw * raw * (3f - 2f * raw)
                                                            for (run in animatedRuns) {
                                                                val s0 = run.vertT.first()
                                                                val s1 = run.vertT.last()
                                                                if (p <= s0) continue
                                                                if (p >= s1) {
                                                                    if (!run.completed) {
                                                                        val fullPts = ArrayList(run.pts)
                                                                        runCatching {
                                                                            run.halo?.apply {
                                                                                points = fullPts
                                                                                isVisible = true
                                                                            }
                                                                            run.poly.apply {
                                                                                points = fullPts
                                                                                isVisible = true
                                                                            }
                                                                        }
                                                                        run.completed = true
                                                                    }
                                                                    continue
                                                                }
                                                                val vt = run.vertT
                                                                var seg = 0
                                                                while (seg + 1 < vt.size && vt[seg + 1] < p) seg++
                                                                val tA = vt[seg]
                                                                val tB = vt[(seg + 1).coerceAtMost(vt.lastIndex)]
                                                                val frac = if (tB > tA) ((p - tA) / (tB - tA)).coerceIn(0f, 1f) else 1f
                                                                val aPt = run.pts[seg]
                                                                val bPt = run.pts[(seg + 1).coerceAtMost(run.pts.lastIndex)]
                                                                val tip = LatLng(
                                                                    aPt.latitude + (bPt.latitude - aPt.latitude) * frac,
                                                                    aPt.longitude + (bPt.longitude - aPt.longitude) * frac
                                                                )
                                                                val subPts = ArrayList<LatLng>(seg + 2)
                                                                for (k in 0..seg) subPts.add(run.pts[k])
                                                                subPts.add(tip)
                                                                runCatching {
                                                                    run.halo?.apply {
                                                                        points = subPts
                                                                        isVisible = true
                                                                    }
                                                                    run.poly.apply {
                                                                        points = subPts
                                                                        isVisible = true
                                                                    }
                                                                }
                                                            }
                                                            while (nextStopPtr < stopOrder.size && stopTriggers[stopOrder[nextStopPtr]] <= p) {
                                                                val idx = stopOrder[nextStopPtr++]
                                                                addStopMarker(idx, stops[idx], alpha = 0f)?.let { m ->
                                                                    fadeStops.add(m to elapsed)
                                                                }
                                                            }
                                                            val fadeIter = fadeStops.iterator()
                                                            while (fadeIter.hasNext()) {
                                                                val (m, tAppear) = fadeIter.next()
                                                                val a = ((elapsed - tAppear) / fadeSec).coerceIn(0f, 1f)
                                                                runCatching { m.alpha = a }
                                                                if (a >= 1f) fadeIter.remove()
                                                            }
                                                            doneAll = raw >= 1f && nextStopPtr >= stopOrder.size && fadeStops.isEmpty()
                                                        }
                                                        if (doneAll) break
                                                    }
                                                }
                                            } else {
                                                // 重画时直接补齐所有停留点
                                                if (initStopPx > 0 && initShowCount == (initStopDp >= 18)) {
                                                    stops.forEachIndexed { i, st -> addStopMarker(i, st, alpha = 1f) }
                                                }
                                            }
                                            if (grow) grewOnce = true
                                        }

                                        // 落点预览：一处一个标记，视野收到「全部点都在屏幕里」
                                        !dots.isNullOrEmpty() -> {
                                            map.setOnMapClickListener(null)
                                            // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                            map.setOnPOIClickListener(null)
                                            val b = LatLngBounds.Builder()
                                            dots.forEach { d ->
                                                val g = Geo.wgs84ToGcj02(d.wgs)
                                                val ll = LatLng(g.lat, g.lon)
                                                b.include(ll)
                                                map.addMarker(
                                                    MarkerOptions()
                                                        .position(ll)
                                                        .title(d.title)
                                                        .snippet(d.snippet)
                                                )
                                            }
                                            // 复原过镜头就别再 fit：否则等于把用户的缩放重置了
                                            if (!restored) fitOrZoom(map, b, target)
                                        }

                                        // 逐张核对：只画这一张参考的几张照片 + 插值走廊 + 推断落点。
                                        // 参考点来自 Fix.refs（plan 自己记下的），实/虚来自 Fix.verdict，
                                        // 和「真正写不写」同源，不会出现图上一套、写入另一套。
                                        picking != null || (evidence != null && !evidence.isEmpty) -> {
                                            val ev = evidence ?: emptyEvidence(picking?.name)
                                            // 选择位置模式：点地图任意一处就落一个点（转成 WGS-84 存）
                                            if (picking != null) {
                                                val toWgs: (LatLng) -> GeoPoint = { latLng ->
                                                    Geo.gcj02ToWgs84(
                                                        GeoPoint(latLng.latitude, latLng.longitude)
                                                    )
                                                }
                                                map.setOnMapClickListener { latLng ->
                                                    pinBubbleOpen = false
                                                    picking.onPoint(toWgs(latLng))
                                                }
                                                // 点到「建筑名 / 地点名」这类 POI 时，高德**不会**回调 onMapClick，
                                                // 只回调 POI 点击 —— 不接这个监听，表现就是"点了没反应"。
                                                // 低缩放级别下这些标签又大又密，所以感觉是"不放大就点不动"。
                                                map.setOnPOIClickListener { poi ->
                                                    pinBubbleOpen = false
                                                    poi?.coordinate?.let { picking.onPoint(toWgs(it)) }
                                                }
                                            } else {
                                                map.setOnMapClickListener { pinBubbleOpen = false }
                                                // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                                map.setOnPOIClickListener(null)
                                            }
                                            // 点红针切换内置 Compose 气泡（严格画在脉冲连线上方），仅点中缩略图本体才打开照片（时间胶囊/锚点不跳转）
                                            map.setOnMarkerClickListener { marker ->
                                                if (marker == inferMarker) {
                                                    pinBubbleOpen = !pinBubbleOpen
                                                    true
                                                } else {
                                                    pinBubbleOpen = false
                                                    val key = resolveTopMarkerKey(marker)
                                                    if (key != null && onOpenPhoto != null) {
                                                        onOpenPhoto.invoke(key)
                                                        true
                                                    } else if (marker in markerKeys) {
                                                        true
                                                    } else {
                                                        false
                                                    }
                                                }
                                            }
                                            val b = LatLngBounds.Builder()
                                            // 推断针可拖：位置不对时用户自己挪，挪完的坐标优先写进文件。
                                            // 「选择位置」模式下拖针和点地图是同一件事，共用一个回调。
                                            val dragCb = picking?.onPoint ?: onInferredMoved
                                            if (dragCb != null) {
                                                map.setOnMarkerDragListener(
                                                    object : AMap.OnMarkerDragListener {
                                                        override fun onMarkerDragStart(marker: Marker?) {
                                                            pinBubbleOpen = false
                                                            isPinDragging = true
                                                            val mp = marker?.position ?: return
                                                            pinGeoRef[0] = mp
                                                            syncOverlayProjection(map)
                                                        }

                                                        override fun onMarkerDrag(marker: Marker?) {
                                                            val mp = marker?.position ?: return
                                                            pinGeoRef[0] = mp
                                                            syncOverlayProjection(map)
                                                        }

                                                        override fun onMarkerDragEnd(marker: Marker?) {
                                                            val rawMp = marker?.position ?: pinGeoRef[0] ?: run {
                                                                isPinDragging = false
                                                                return
                                                            }
                                                            val proj = runCatching { map.projection }.getOrNull()
                                                            val liftAtRelease = if (isPinDragging) dragMapOffsetY.value else 0f
                                                            val mp = if (proj != null && liftAtRelease != 0f) {
                                                                val scr = runCatching { proj.toScreenLocation(rawMp) }.getOrNull()
                                                                if (scr != null) {
                                                                    val shiftedY = shiftedDragScreenY(
                                                                        rawY = scr.y.toFloat(),
                                                                        isDragging = true,
                                                                        dragOffsetYPx = liftAtRelease
                                                                    )
                                                                    runCatching {
                                                                        proj.fromScreenLocation(
                                                                            Point(scr.x, kotlin.math.round(shiftedY).toInt())
                                                                        )
                                                                    }.getOrNull() ?: rawMp
                                                                } else rawMp
                                                            } else rawMp
                                                            isPinDragging = false
                                                            runCatching { marker?.position = mp }
                                                            // 圈跟着针走，否则「针在新位置、圈还在老位置」
                                                            runCatching {
                                                                inferCircle?.let { it.center = mp }
                                                            }
                                                            pinGeoRef[0] = mp
                                                            val wgs = Geo.gcj02ToWgs84(
                                                                GeoPoint(mp.latitude, mp.longitude)
                                                            )
                                                            pinBubbleTitle = "手动位置"
                                                            pinBubbleSnippet = Geo.format(wgs)
                                                            val pinIdx = activeExcludeNodes.indexOfFirst { it.isPin }
                                                            if (pinIdx >= 0) {
                                                                activeExcludeNodes[pinIdx] = activeExcludeNodes[pinIdx].copy(pos = mp)
                                                            }
                                                            syncOverlayProjection(map)
                                                            // 地图上是 GCJ-02，写回 EXIF 要 WGS-84
                                                            dragCb.invoke(wgs)
                                                        }
                                                    }
                                                )
                                            }
                                            fun ll(p: GeoPoint): LatLng {
                                                val g = Geo.wgs84ToGcj02(p)
                                                return LatLng(g.lat, g.lon)
                                            }
                                            val pickAt = picking?.current
                                            val inf = ev.inferred
                                            val drawAt: GeoPoint? = pickAt ?: inf?.wgs
                                            val c = ev.corridor
                                            if (c != null) {
                                                val a = ll(c.from)
                                                val z = ll(c.to)
                                                // 藏参考照片时也把走廊收起来（端点都看不见了，线留着只会乱），
                                                // 但照样算进视野：来回切开关，镜头不会跳
                                                b.include(a)
                                                b.include(z)
                                                if (!hideRefs) {
                                                    val tColor = when (c.kind) {
                                                        GpsEvidence.CorridorKind.AUTO -> androidx.compose.ui.graphics.Color(0xFF00C46B)
                                                        GpsEvidence.CorridorKind.LOW -> androidx.compose.ui.graphics.Color(0xFFE68A00)
                                                        GpsEvidence.CorridorKind.NONE -> androidx.compose.ui.graphics.Color(0xFF7B8594)
                                                    }
                                                    overlayTrackColor = tColor
                                                    overlayTrackColorArgb = tColor.toArgb()
                                                    activeTrackLatLngs.add(a)
                                                    activeTrackLatLngs.add(z)
                                                }
                                            } else if (ev.refs.size >= 2 && !hideRefs) {
                                                // 停留簇共享有多张核心参考图时，采用极简扁平绿 + 脉冲光波 + 切线箭头连线
                                                val ordered = ev.refs.sortedBy { it.epochSeconds ?: Long.MAX_VALUE }
                                                var lastWgs: GeoPoint? = null
                                                ordered.forEach { ref ->
                                                    if (lastWgs == null || Geo.distanceMeters(lastWgs!!, ref.wgs) >= 1.0) {
                                                        activeTrackLatLngs.add(ll(ref.wgs))
                                                        lastWgs = ref.wgs
                                                    }
                                                }
                                                val tColor = androidx.compose.ui.graphics.Color(0xFF00C46B)
                                                overlayTrackColor = tColor
                                                overlayTrackColorArgb = tColor.toArgb()
                                            }
                                            // 外围参考图与核心参考图照常纳入视野计算，标记本身交给 syncClusterMarkersInPlace 增量渲染
                                            val modifyMode = picking?.isModify == true
                                            val hasPrimaryFocus = ev.corridor != null || (!modifyMode && refClusters.isNotEmpty()) || drawAt != null
                                            val focusAnchorWgs: GeoPoint? = drawAt ?: ev.refs.firstOrNull()?.wgs
                                            if (modifyMode) {
                                                if (showNearby && pinNearbyClusters.isNotEmpty()) {
                                                    pinNearbyClusters.forEach { cl ->
                                                        val pos = ll(cl.wgs)
                                                        val withinLocalView = focusAnchorWgs == null ||
                                                            Geo.distanceMeters(focusAnchorWgs, cl.wgs) <= 5_000.0
                                                        if (withinLocalView) b.include(pos)
                                                    }
                                                }
                                            } else {
                                                contextRefClusters.forEach { cl ->
                                                    val pos = ll(cl.wgs)
                                                    val withinLocalView = focusAnchorWgs == null ||
                                                        Geo.distanceMeters(focusAnchorWgs, cl.wgs) <= 5_000.0
                                                    if (!hasPrimaryFocus && withinLocalView) b.include(pos)
                                                }
                                                refClusters.forEach { cl ->
                                                    b.include(ll(cl.wgs))
                                                }
                                            }
                                            // 选择位置模式下，用户点出来/拖出来的位置优先于自动推断值；
                                            // 没有参考照片但用户点了，也要能把针画出来
                                            if (drawAt != null) {
                                                val pos = ll(drawAt)
                                                b.include(pos)
                                                // 被推断的这张**不画缩略图**：它和参考照片常常落在
                                                // 同一小片区域，几个小图叠在一起谁也看不清。
                                                // 这里用纯色坐标针，位置关系一眼就明；
                                                // 缩略图只留给参考照片 —— 它们才是判断依据。
                                                // 目标定位针：视觉由 Compose MapTeardropPin 在 Layer 3 统一渲染，AMap 保留针尖底端 (0.5, 1.0) 对齐的透明拖拽与点击热区
                                                val pinIcon = transparentRectIcon(redPinWPx, redPinHPx)
                                                val bubbleTitle = when {
                                                    inf != null && inf.wgs == drawAt -> inf.title
                                                    modifyMode && picking?.auto == drawAt -> "当前位置"
                                                    else -> "手动位置"
                                                }
                                                val bubbleSnippet = if (inf != null && inf.wgs == drawAt) inf.snippet else Geo.format(drawAt)
                                                val mOpts = MarkerOptions()
                                                    .position(pos)
                                                    .title(bubbleTitle)
                                                    .snippet(bubbleSnippet)
                                                    .draggable(picking != null || onInferredMoved != null)
                                                    .zIndex(10f)
                                                if (pinIcon != null) {
                                                    mOpts.icon(pinIcon).anchor(0.5f, 1.0f)
                                                } else {
                                                    mOpts.alpha(0f).anchor(0.5f, 1.0f)
                                                }
                                                inferMarker = map.addMarker(mOpts)?.also { im ->
                                                    runCatching { im.isInfoWindowEnable = false }
                                                }
                                                pinGeoRef[0] = pos
                                                pinBubbleTitle = bubbleTitle
                                                pinBubbleSnippet = bubbleSnippet
                                                activeExcludeNodes.add(
                                                    ExcludeNodeSpec(
                                                        pos = pos,
                                                        widthPx = redPinWPx.toFloat(),
                                                        heightPx = redPinWPx.toFloat(),
                                                        cornerPx = redPinWPx * 0.5f,
                                                        offsetYPx = redPinHPx * 0.54f,
                                                        isPin = true
                                                    )
                                                )
                                                // 手动定了位置之后，「算法误差」这个概念就不适用了
                                                val acc = if (picking != null) null else inf?.accuracyMeters
                                                if (acc != null && acc > 0.0) {
                                                    inferCircle = runCatching {
                                                        map.addCircle(
                                                            CircleOptions()
                                                                .center(pos)
                                                                .radius(acc)
                                                                .strokeColor(0x801B7F4B.toInt())
                                                                .strokeWidth(1.5f)
                                                                .fillColor(0x181B7F4B.toInt())
                                                                .zIndex(0.15f)
                                                        )
                                                    }.getOrNull()
                                                }
                                            }
                                            syncClusterMarkersInPlace(animateTransition = false)
                                            if (modifyMode) {
                                                syncNearbyCameraForMap(
                                                    map = map,
                                                    boundsBuilder = b,
                                                    target = target,
                                                    anchorWgs = focusAnchorWgs ?: start,
                                                    showNearby = showNearby,
                                                    rawNearbyCount = nearbyRefs.size,
                                                    nearbyClusters = pinNearbyClusters,
                                                    restored = restored,
                                                    camReady = pickCamReady,
                                                    prevShowNearby = pinPrevShowNearby,
                                                    prevRawCount = pinPrevRawCount
                                                )
                                            } else if (!restored && !pickCamReady[0]) {
                                                // 参考点常常挤在一小片（同一地点几十张），
                                                // 直接 fit 会被 SDK 顶到最大级别 —— 交给 fitOrZoom 判断
                                                pickCamReady[0] = true
                                                fitOrZoom(map, b, target)
                                            }
                                            syncClusterCellForMap()
                                            syncOverlayProjection(map)
                                        }

                                        else -> {
                                            if (pickingMode) {
                                                // 选点模式：点哪取哪。取下来的仍是 GCJ-02，出去之前要转回 WGS-84
                                                map.setOnMapClickListener { ll ->
                                                    val wgs = Geo.gcj02ToWgs84(
                                                        GeoPoint(ll.latitude, ll.longitude)
                                                    )
                                                    picked = wgs
                                                    val pos = LatLng(ll.latitude, ll.longitude)
                                                    val m = markerObj
                                                    if (m == null) {
                                                        val pinIcon = redPinIcon(redPinWPx, redPinHPx)
                                                        val mOpts = MarkerOptions()
                                                            .position(pos)
                                                            .title("选中的位置")
                                                            .zIndex(10f)
                                                        if (pinIcon != null) {
                                                            mOpts.icon(pinIcon).anchor(0.5f, 0.94f)
                                                        } else {
                                                            mOpts.icon(
                                                                BitmapDescriptorFactory.defaultMarker(
                                                                    BitmapDescriptorFactory.HUE_RED
                                                                )
                                                            )
                                                        }
                                                        markerObj = map.addMarker(mOpts)
                                                    } else {
                                                        m.position = pos
                                                    }
                                                }
                                            } else {
                                                map.setOnMapClickListener(null)
                                                // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                                map.setOnPOIClickListener(null)
                                            }
                                            if (onOpenPhoto != null && showNearby && !pickingMode) {
                                                map.setOnMarkerClickListener { marker ->
                                                    val key = resolveTopMarkerKey(marker)
                                                    if (key != null) {
                                                        onOpenPhoto.invoke(key)
                                                        true
                                                    } else if (marker in markerKeys) {
                                                        true
                                                    } else {
                                                        false
                                                    }
                                                }
                                            }
                                            val b = LatLngBounds.Builder()
                                            b.include(target)
                                            if (showNearby && pin != null && pinNearbyClusters.isNotEmpty()) {
                                                pinNearbyClusters.forEach { cl ->
                                                    val gc = Geo.wgs84ToGcj02(cl.wgs)
                                                    val pos = LatLng(gc.lat, gc.lon)
                                                    if (Geo.distanceMeters(start, cl.wgs) <= 5_000.0) {
                                                        b.include(pos)
                                                    }
                                                }
                                            }
                                            syncClusterMarkersInPlace(animateTransition = false)
                                            val useComposePin = !pickingMode
                                            val pinIcon = if (useComposePin) {
                                                transparentRectIcon(redPinWPx, redPinHPx)
                                            } else {
                                                redPinIcon(redPinWPx, redPinHPx)
                                            }
                                            val pinOpts = MarkerOptions()
                                                .position(target)
                                                .title(pin?.label ?: "推测位置")
                                                .snippet(Geo.format(start))
                                                .zIndex(10f)
                                            if (pinIcon != null) {
                                                pinOpts.icon(pinIcon).anchor(0.5f, if (useComposePin) 1.0f else 0.94f)
                                            } else if (!useComposePin) {
                                                pinOpts.icon(
                                                    BitmapDescriptorFactory.defaultMarker(
                                                        BitmapDescriptorFactory.HUE_RED
                                                    )
                                                )
                                            } else {
                                                pinOpts.alpha(0f).anchor(0.5f, 1.0f)
                                            }
                                            val m = map.addMarker(pinOpts)
                                            if (pickingMode) markerObj = m
                                            if (useComposePin) pinGeoRef[0] = target
                                            syncNearbyCameraForMap(
                                                map = map,
                                                boundsBuilder = b,
                                                target = target,
                                                anchorWgs = start,
                                                showNearby = showNearby,
                                                rawNearbyCount = nearbyRefs.size,
                                                nearbyClusters = pinNearbyClusters,
                                                restored = restored,
                                                camReady = pinCamReady,
                                                prevShowNearby = pinPrevShowNearby,
                                                prevRawCount = pinPrevRawCount
                                            )
                                            syncClusterCellForMap()
                                            syncOverlayProjection(map)
                                        }
                                    }
                                }.onFailure {
                                    Log.w(TAG, "map setup failed", it)
                                    failure = "地图加载失败，请稍后重试"
                                }
                                lastRenderedClusterCell[0] = clusterCellMeters
                                drawnStructureKey = structureKey
                                drawnKey = print
                                prepared = true
                                // 首次创建与图层初始化均已安全返回：清掉创建期崩溃保护标记，
                                // 避免离线或未等到 onMapLoaded 时退出被误判为上次闪退。
                                prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                            } else if (trail.none() && dots.isNullOrEmpty() && lastRenderedClusterCell[0] != clusterCellMeters) {
                                // 仅缩放引起合并半径细化/合并：就地平滑差量过渡缩略图标记，绝不清屏、绝不重置镜头
                                lastRenderedClusterCell[0] = clusterCellMeters
                                syncClusterMarkersInPlace(animateTransition = true)
                                syncOverlayProjection(map)
                            }
                            map.mapType = when {
                                sat -> AMap.MAP_TYPE_SATELLITE
                                isDarkMap -> AMap.MAP_TYPE_NIGHT
                                else -> AMap.MAP_TYPE_NORMAL
                            }
                            runCatching { map.setMapTextZIndex(2) }
                        }
                    )
                    // ---- Layer 1：极简扁平有向脉冲轨迹由 NativePulseTrackController 在 AMap GL 层 (zIndex 0.28..0.48) 绘制，确保在基础路网之上、地名标注 (zIndex 2) 之下 ----
                    // ---- Layer 2：360° 环绕卫星卡片 + 极细短柄 + 锚点圆点同层按 zIndex 统一绘制 ----
                    if (overlayReady && trail.none() && dots.isNullOrEmpty() && renderClusterNodes.isNotEmpty()) {
                        val anchorRadiusPx = with(density) { trackAnchorRadiusDpForZoom(overlayMapZoom).dp.toPx() }
                        val anchorRingPx = with(density) { 2.dp.toPx() }.coerceAtLeast(1.5f)
                        val stemWhiteWidthPx = with(density) { 4.dp.toPx() }
                        val stemThemeWidthPx = with(density) { 1.8.dp.toPx() }
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            @Suppress("UNUSED_VARIABLE")
                            val tickRead = overlayDrawTick
                            if (tickRead < 0L) return@ComposeCanvas
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                clusterPaintCache.stemWhitePaint.strokeWidth = stemWhiteWidthPx
                                clusterPaintCache.stemThemePaint.strokeWidth = stemThemeWidthPx
                                for (i in renderClusterNodes.indices) {
                                    val n = renderClusterNodes[i]
                                    if (!n.hasScreen || n.curAlpha <= 0.01f) continue
                                    val alphaByte = (n.curAlpha * 255f).toInt().coerceIn(0, 255)
                                    val needsLayer = alphaByte < 254
                                    val cardCx = n.screenX + n.curOffsetX
                                    val cardCy = n.screenY + n.curOffsetY
                                    val cardLeft = cardCx - n.card.widthPx * 0.5f
                                    val cardTop = cardCy - n.card.cardHeightPx * 0.5f
                                    val cardRight = cardLeft + n.card.widthPx
                                    val cardBottom = cardTop + n.card.cardHeightPx
                                    val pad = anchorRadiusPx + anchorRingPx + stemWhiteWidthPx + 4f
                                    val layerSave = if (needsLayer) {
                                        clusterPaintCache.tempLayerRect.set(
                                            minOf(cardLeft, n.screenX) - pad,
                                            minOf(cardTop, n.screenY) - pad,
                                            maxOf(cardRight, n.screenX) + pad,
                                            maxOf(cardBottom, n.screenY) + pad
                                        )
                                        @Suppress("DEPRECATION")
                                        native.saveLayerAlpha(clusterPaintCache.tempLayerRect, alphaByte)
                                    } else {
                                        native.save()
                                    }
                                    if (n.curScale != 1f) {
                                        native.scale(n.curScale, n.curScale, n.screenX, n.screenY)
                                    }
                                    // 仅当需要避障（存在相对基准位偏移或处于避障/收回过渡过程）时才绘制连接短柄与底部锚点圆点；无碰撞直落时（锚点在时间胶囊正下方）隐藏锚点与连线
                                    val restOy = -n.card.cardHeightPx * 0.5f
                                    val distFromRestPx = kotlin.math.hypot(
                                        n.curOffsetX.toDouble(),
                                        (n.curOffsetY - restOy).toDouble()
                                    ).toFloat()
                                    val stemThresholdPx = 3f
                                    if (n.showAnchorDot && (n.needsAvoidance || distFromRestPx > stemThresholdPx)) {
                                        val stemAlphaFactor = (distFromRestPx / (stemWhiteWidthPx * 4f)).coerceIn(0f, 1f)
                                        if (stemAlphaFactor > 0.02f) {
                                            clusterPaintCache.stemWhitePaint.alpha = (235f * stemAlphaFactor).toInt().coerceIn(0, 235)
                                            native.drawLine(
                                                n.screenX,
                                                n.screenY,
                                                cardCx,
                                                cardCy,
                                                clusterPaintCache.stemWhitePaint
                                            )
                                            clusterPaintCache.stemThemePaint.color =
                                                (n.anchorArgb and 0x00FFFFFF) or (((217f * stemAlphaFactor).toInt().coerceIn(0, 217)) shl 24)
                                            native.drawLine(
                                                n.screenX,
                                                n.screenY,
                                                cardCx,
                                                cardCy,
                                                clusterPaintCache.stemThemePaint
                                            )
                                            val rDot = anchorRadiusPx
                                            val rOuter = rDot + anchorRingPx
                                            clusterPaintCache.circlePaint.color = android.graphics.Color.WHITE
                                            clusterPaintCache.circlePaint.alpha = (255f * stemAlphaFactor).toInt().coerceIn(0, 255)
                                            native.drawCircle(n.screenX, n.screenY, rOuter, clusterPaintCache.circlePaint)
                                            clusterPaintCache.circlePaint.color = n.anchorArgb
                                            clusterPaintCache.circlePaint.alpha = (255f * stemAlphaFactor).toInt().coerceIn(0, 255)
                                            native.drawCircle(n.screenX, n.screenY, rDot, clusterPaintCache.circlePaint)
                                        }
                                    }
                                    // 3. 悬浮卡片本体（48dp 缩略图 + 2dp 白描边 + 骑跨时间胶囊）
                                    native.drawBitmap(
                                        n.card.bitmap,
                                        cardLeft,
                                        cardTop,
                                        clusterPaintCache.bitmapPaint
                                    )
                                    native.restoreToCount(layerSave)
                                }
                            }
                        }
                    }
                    // ---- Layer 3 & Layer 4：导航蓝悬浮水滴定位针（针尖严格对齐 activePinPt）与极简文本气泡（最顶层） ----
                    val activePinPt = pinScreenPt
                    if (overlayReady && activePinPt != null) {
                        MapTeardropPin(
                            isDragging = isPinDragging,
                            modifier = Modifier.offset {
                                androidx.compose.ui.unit.IntOffset(
                                    kotlin.math.round(activePinPt.x).toInt(),
                                    kotlin.math.round(activePinPt.y).toInt()
                                )
                            }
                        )
                    }
                    if (overlayReady && activePinPt != null && pinBubbleOpen && pinBubbleTitle.isNotEmpty()) {
                        var bubbleW by remember { mutableStateOf(0) }
                        var bubbleH by remember { mutableStateOf(0) }
                        val gapPx = with(density) { 4.dp.roundToPx() }
                        val pinTopOffsetPx = with(density) { 48.dp.roundToPx() }
                        val accentColor = when {
                            pinBubbleTitle == "手动位置" -> ComposeColor(0xFF2F6BFF)
                            evidence?.inferred?.low == true -> appColors.badgeWarnFg
                            else -> appColors.primary
                        }
                        val cardBg = appColors.surfaceCard
                        val borderColor = appColors.line
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .onSizeChanged {
                                    bubbleW = it.width
                                    bubbleH = it.height
                                }
                                .offset {
                                    androidx.compose.ui.unit.IntOffset(
                                        (activePinPt.x.toInt() - bubbleW / 2),
                                        (activePinPt.y.toInt() - pinTopOffsetPx - gapPx - bubbleH)
                                    )
                                }
                                .clickable { pinBubbleOpen = false }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardBg,
                                border = BorderStroke(0.5.dp, borderColor),
                                shadowElevation = 3.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(accentColor)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = pinBubbleTitle,
                                            fontSize = AppText.Secondary,
                                            lineHeight = AppText.SecondaryLine,
                                            fontWeight = FontWeight.SemiBold,
                                            color = appColors.text1,
                                            maxLines = 1
                                        )
                                    }
                                    if (pinBubbleSnippet.isNotEmpty()) {
                                        Text(
                                            text = pinBubbleSnippet,
                                            style = AppTnum.micro,
                                            color = appColors.text3,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            ComposeCanvas(
                                modifier = Modifier
                                    .offset(y = (-0.8).dp)
                                    .size(width = 12.dp, height = 6.dp)
                            ) {
                                val fillPath = ComposePath().apply {
                                    moveTo(0f, 0f)
                                    lineTo(size.width, 0f)
                                    lineTo(size.width * 0.5f, size.height)
                                    close()
                                }
                                drawPath(path = fillPath, color = cardBg)
                                val edgePath = ComposePath().apply {
                                    moveTo(0.4f, 0f)
                                    lineTo(size.width * 0.5f, size.height)
                                    lineTo(size.width - 0.4f, 0f)
                                }
                                drawPath(
                                    path = edgePath,
                                    color = borderColor,
                                    style = Stroke(
                                        width = 0.6.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }
                    // ---- 淡入遮罩 ----
                    // 盖一层极短的底色过渡罩，等首帧落地即快速淡掉。
                    if (covered) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                // alpha 在绘制期读，淡出过程不重组这一页
                                .graphicsLayer { alpha = coverAlpha.value }
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }
                    if (suspectKey && !hintHidden) {
                        KeyMismatchHint(
                            onHide = { hintHidden = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                        )
                    }
                }
            }
        }

        // 底部控制栏：与顶栏/抽屉保持一致的 Chrome 底色（#F4F5F7 / #0F1115）+ 0.5dp 顶部分割线
        if (!trail.none()) {
            Surface(
                color = appColors.surfaceChrome,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    AppDivider()
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    trail?.let { "${it.photos.size} 张照片 · ${it.stops.size} 处位置" } ?: "",
                                    style = AppTnum.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    color = appColors.text1,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    trail?.spanText ?: "",
                                    style = AppTnum.micro,
                                    color = appColors.text3,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            if (onExportGpx != null) {
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(AppRadius.icon))
                                        .background(appColors.surfaceCard)
                                        .border(0.5.dp, appColors.line, RoundedCornerShape(AppRadius.icon))
                                        .clickable(onClick = onExportGpx)
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "导出 GPX",
                                        fontSize = AppText.Secondary,
                                        lineHeight = AppText.SecondaryLine,
                                        fontWeight = FontWeight.Medium,
                                        color = appColors.primary
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrailLegendDot(androidx.compose.ui.graphics.Color(STOP_START), "起点")
                            TrailLegendDot(androidx.compose.ui.graphics.Color(STOP_MID), "途经")
                            TrailLegendDot(androidx.compose.ui.graphics.Color(STOP_END), "终点")
                            Spacer(Modifier.weight(1f))
                            TrailLegendLine(dashed = false, label = "连续")
                            if ((trail?.gapCount ?: 0) > 0) {
                                TrailLegendLine(dashed = true, label = "断开")
                            }
                        }
                    }
                }
            }
        } else if (pickingMode) {
            Surface(
                color = appColors.surfaceChrome,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    AppDivider()
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
                    ) {
                        Text(
                            if (pickPoint == null) "点击地图选择此照片的拍摄位置"
                            else Geo.formatHemi(pickPoint),
                            style = AppTnum.secondary,
                            color = appColors.text2
                        )
                        Spacer(Modifier.height(10.dp))
                        AppButton(
                            text = "用这个位置",
                            onClick = { pickPoint?.let { onPick?.invoke(it) } },
                            enabled = pickPoint != null,
                            fillWidth = true
                        )
                    }
                }
            }
        } else if (!dots.isNullOrEmpty()) {
            Surface(
                color = appColors.surfaceChrome,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    AppDivider()
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                    ) {
                        Text(
                            "${dots.size} 处落点 · 覆盖 ${dots.sumOf { it.count }} 张",
                            style = AppTnum.primary,
                            fontWeight = FontWeight.Medium,
                            color = appColors.text1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "仅展示推算出的落点，点击标记可查看对应时段。",
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            color = appColors.text3
                        )
                    }
                }
            }
        } else if (picking != null || (evidence != null && !evidence.isEmpty)) {
            val ev = evidence ?: emptyEvidence(picking?.name)
            val modifyMode = picking?.isModify == true
            Surface(
                color = appColors.surfaceChrome,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    AppDivider()
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                    ) {
                        val thumbKey = picking?.photoPath ?: ev.targetKey
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            thumbs[thumbKey]?.let { bmp ->
                                val img = runCatching { bmp.asImageBitmap() }.getOrNull()
                                if (img != null) {
                                    Image(
                                        bitmap = img,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(AppRadius.icon))
                                            .clickable {
                                                onOpenPhoto?.invoke(thumbKey)
                                            }
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                            }
                            val mainTime = picking?.timeText?.takeIf { it.isNotEmpty() } ?: ev.timeText
                            Column(Modifier.weight(1f)) {
                                Text(
                                    mainTime,
                                    fontSize = AppText.Primary,
                                    lineHeight = AppText.PrimaryLine,
                                    fontWeight = FontWeight.SemiBold,
                                    style = AppTnum.style,
                                    color = appColors.text1,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                if (modifyMode) {
                                    val coord = picking?.current ?: picking?.auto
                                    Text(
                                        coord?.let { Geo.formatHemi(it) } ?: "点击地图或拖动定位针选点",
                                        style = AppTnum.coord,
                                        color = appColors.text2,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        if (ev.contextRefs.isNotEmpty()) {
                                            "核心参考 ${ev.refCount} 张 · 外围 ${contextRefClusters.size} 个位置"
                                        } else {
                                            "参考照片 ${ev.refCount} 张"
                                        },
                                        style = AppTnum.secondary,
                                        color = appColors.text2,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!modifyMode && nearbyMaxTotal != null && onNearbyMaxChange != null) {
                                Spacer(Modifier.width(10.dp))
                                NearbyLimitStepper(
                                    value = nearbyMaxTotal,
                                    onChange = onNearbyMaxChange
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (modifyMode) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    when {
                                        !showNearby -> "点击显示周边可显示邻近位置照片"
                                        pinNearbyClusters.isEmpty() -> "拍摄时间前后暂无邻近位置"
                                        else -> "拍摄时间前后邻近 ${pinNearbyClusters.size} 个位置"
                                    },
                                    style = AppTnum.micro,
                                    fontSize = AppText.Micro,
                                    lineHeight = AppText.MicroLine,
                                    color = appColors.text3,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (nearbyMaxTotal != null && onNearbyMaxChange != null) {
                                    Spacer(Modifier.width(8.dp))
                                    NearbyLimitStepper(
                                        value = nearbyMaxTotal,
                                        onChange = onNearbyMaxChange,
                                        enabled = showNearby
                                    )
                                }
                            }
                        } else {
                            Text(
                                ev.reason,
                                style = AppTnum.micro,
                                fontSize = AppText.Micro,
                                lineHeight = AppText.MicroLine,
                                color = appColors.text3
                            )
                            if (ev.refTruncated) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "只显示前 ${ev.refs.size} 张",
                                    style = AppTnum.micro,
                                    color = appColors.text3
                                )
                            }
                        }
                        if (picking != null) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppButton(
                                    text = "重置",
                                    onClick = picking.onReset,
                                    style = AppButtonStyle.Secondary,
                                    modifier = Modifier.weight(1f)
                                )
                                AppButton(
                                    text = "确认",
                                    onClick = picking.onConfirm,
                                    enabled = picking.current != null,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            pin?.let { p ->
                Surface(
                    color = appColors.surfaceChrome,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        AppDivider()
                        Column(
                            Modifier
                                .navigationBarsPadding()
                                .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                p.path?.let { key ->
                                    thumbs[key]?.let { bmp ->
                                        val img = runCatching { bmp.asImageBitmap() }.getOrNull()
                                        if (img != null) {
                                            Image(
                                                bitmap = img,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(RoundedCornerShape(AppRadius.icon))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    p.subtitle?.let {
                                        Text(
                                            it,
                                            fontSize = AppText.Primary,
                                            lineHeight = AppText.PrimaryLine,
                                            fontWeight = FontWeight.SemiBold,
                                            style = AppTnum.style,
                                            color = appColors.text1,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        Geo.formatHemi(p.wgs),
                                        style = AppTnum.coord,
                                        color = appColors.text2,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                AppTextLink(
                                    text = "外部地图",
                                    fontSize = AppText.Primary,
                                    lineHeight = AppText.PrimaryLine,
                                    showChevron = true,
                                    onClick = { openExternal(ctx, p) }
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    when {
                                        !showNearby -> "点击显示周边可显示邻近位置照片"
                                        pinNearbyClusters.isEmpty() -> "拍摄时间前后暂无邻近位置"
                                        else -> "拍摄时间前后邻近 ${pinNearbyClusters.size} 个位置"
                                    },
                                    style = AppTnum.micro,
                                    fontSize = AppText.Micro,
                                    lineHeight = AppText.MicroLine,
                                    color = appColors.text3,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (nearbyMaxTotal != null && onNearbyMaxChange != null) {
                                    Spacer(Modifier.width(8.dp))
                                    NearbyLimitStepper(
                                        value = nearbyMaxTotal,
                                        onChange = onNearbyMaxChange,
                                        enabled = showNearby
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

@Composable
private fun CrashPane(
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val colors = AppColor.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text(
            "内置地图上次没有正常打开",
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "为避免反复闪退，本次未自动加载地图。",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("仍然加载", onClick = onRetry, modifier = Modifier.weight(1f))
            AppButton("先不用", onClick = onClose, style = AppButtonStyle.Secondary, modifier = Modifier.weight(1f))
        }
    }
}

/** 一次性地说明「内置地图会联网」，同意后才创建 MapView */
@Composable
private fun ConsentDialog(onAgree: () -> Unit, onCancel: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onCancel,
        title = { Text("内置地图需要联网") },
        text = {
            Text("地图由高德提供。加载时需要联网，并向高德服务器请求当前视野的地图数据。")
        },
        confirmButton = {
            AppButton("同意并打开", onClick = onAgree, fillWidth = true)
        },
        dismissButton = {
            AppButton("取消", onClick = onCancel, style = AppButtonStyle.Secondary, fillWidth = true)
        }
    )
}

@Composable
private fun KeyHelp() {
    val colors = AppColor.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text(
            "内置地图暂不可用",
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "地图服务未配置，请更新到最新版本后再试。",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
    }
}

@Composable
private fun KeyMismatchHint(
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppColor.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.toast),
        color = colors.surfaceCard,
        border = BorderStroke(0.5.dp, colors.line),
        tonalElevation = 0.dp,
        shadowElevation = 6.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                "地图加载失败",
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "地图服务暂时不可用，可能是网络问题。可稍后重试，或先关闭地图。",
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                color = colors.text3
            )
            Spacer(Modifier.height(6.dp))
            AppTextLink("知道了", onClick = onHide)
        }
    }
}

private const val TAG = "MapStage"

private const val LEGACY_KEY_INFLIGHT = "map_inflight"

/** 仅在创建与首次初始化阶段保持为 true，若发生原生崩溃则下次降级保护 */
private const val KEY_INFLIGHT = "map_create_inflight"

/** 上一次死在哪一步。原生崩溃带不出堆栈，这个进度就是唯一线索（只写日志/诊断，不上界面） */
private const val KEY_STEP = "map_step"
private const val KEY_SHOW_NEARBY = "show_nearby"
private const val KEY_SATELLITE = "map_satellite"

private data class CardRenderBitmap(
    val bitmap: Bitmap,
    val widthPx: Float,
    val cardHeightPx: Float,
    val thumbSizePx: Float,
    val stemGapPx: Float,
    val thumbHitAnchorY: Float,
    val thumbCenterOffsetYFromCardCenterPx: Float
)

private class ClusterRenderNode(
    val sig: String,
    val key: String,
    val memberKeys: Set<String>,
    val zIndex: Float,
    var fromPos: LatLng,
    var toPos: LatLng,
    var curPos: LatLng,
    val card: CardRenderBitmap,
    val showAnchorDot: Boolean,
    val anchorArgb: Int,
    val stemGapPx: Float,
    val thumbSizePx: Float = card.thumbSizePx,
    val startAlpha: Float,
    var curAlpha: Float,
    val startScale: Float,
    var curScale: Float,
    var fadingOut: Boolean,
    var screenX: Float = 0f,
    var screenY: Float = 0f,
    var hasScreen: Boolean = false,
    var orbitInitialized: Boolean = false,
    var needsAvoidance: Boolean = false,
    var startOffsetX: Float = 0f,
    var startOffsetY: Float = 0f,
    var curOffsetX: Float = 0f,
    var curOffsetY: Float = 0f,
    var targetOffsetX: Float = 0f,
    var targetOffsetY: Float = 0f,
    var velX: Float = 0f,
    var velY: Float = 0f,
    var animStartNs: Long = 0L
)

private data class TrackAnchorBinding(
    val node: ClusterRenderNode?,
    val fallbackPos: LatLng
)

private class ClusterCanvasPaintCache {
    val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val stemWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xEBFFFFFF.toInt()
    }
    val stemThemePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val tempLayerRect = RectF()
}

private data class ClusterMarkerEntry(
    val marker: Marker,
    val sig: String,
    val pos: LatLng,
    val memberKeys: Set<String>
)

private class DesiredClusterMarker(
    val sig: String,
    val pos: LatLng,
    val firstKey: String,
    val memberKeys: Set<String>,
    val zIndex: Float,
    val opts: MarkerOptions,
    val hitWidthPx: Float,
    val hitHeightPx: Float,
    val hitAnchorY: Float,
    val card: CardRenderBitmap,
    val showAnchorDot: Boolean,
    val anchorArgb: Int,
    val stemGapPx: Float,
    val isCoreRef: Boolean
)

private data class MarkerHitEntry(
    val marker: Marker,
    val key: String,
    val position: LatLng,
    val zIndex: Float,
    val order: Int,
    val widthPx: Float,
    val heightPx: Float,
    val anchorY: Float
)

internal data class MarkerHitBox(
    val key: String,
    val screenX: Float,
    val screenY: Float,
    val zIndex: Float,
    val order: Int,
    val widthPx: Float,
    val heightPx: Float,
    val anchorY: Float
) {
    fun contains(tapX: Float, tapY: Float, slopPx: Float = 0f): Boolean {
        val halfW = widthPx * 0.5f + slopPx
        val top = screenY - heightPx * anchorY - slopPx
        val bottom = screenY + heightPx * (1f - anchorY) + slopPx
        return tapX >= screenX - halfW &&
            tapX <= screenX + halfW &&
            tapY >= top &&
            tapY <= bottom
    }
}

/**
 * 在重叠的地图缩略图标记中，按视觉层级（先比较 zIndex，再比较后绘制顺序 order）选出最上层的照片 key。
 */
internal fun pickTopmostMarkerKey(
    candidates: Iterable<MarkerHitBox>,
    tapX: Float,
    tapY: Float,
    allowSlop: Boolean = true
): String? {
    val strict = candidates
        .asSequence()
        .filter { it.contains(tapX, tapY) }
        .maxWithOrNull(compareBy<MarkerHitBox> { it.zIndex }.thenBy { it.order })
        ?.key
    if (strict != null || !allowSlop) return strict
    return candidates
        .asSequence()
        .filter { it.contains(tapX, tapY, slopPx = 18f) }
        .maxWithOrNull(compareBy<MarkerHitBox> { it.zIndex }.thenBy { it.order })
        ?.key
}

private fun step(prefs: SharedPreferences, s: String) {
    prefs.edit().putString(KEY_STEP, s).apply()
}

/** 选点模式没有参照点时落在哪里：北京，至少不会落到海里 */
private val DEFAULT_CENTER = GeoPoint(39.9042, 116.4074)

/** 包围盒对角线小于这个就不 fit：一个点或挤成一点时，SDK 会直接放到最大级别 */
private const val MIN_FIT_SPAN_METERS = 300.0

/** 点位挤在一起时用的固定级别：差不多一两公里视野，能看清这是哪一片，又不会贴到路面 */
private const val CLOSE_ZOOM = 15f

/**
 * 把镜头收到「这些都看得见」。
 *
 * 直接用 `newLatLngBounds` 有个坑：点太少、或者点跟点只差几米时（同一地点拍了几十张，
 * 合并后只剩一个参考针 + 一个落点），SDK 会把级别推到最大，屏幕上只剩一条街 ——
 * 这就是「有的照片一打开放大得非常大、看不全地图」。
 * 所以先量包围盒对角线：太近就固定一个街区级，正常才交给 SDK 去 fit。
 */
private fun fitOrZoom(
    map: AMap,
    b: LatLngBounds.Builder,
    fallback: LatLng,
    padding: Int = 110,
    animate: Boolean = false
) {
    val bounds = runCatching { b.build() }.getOrNull()
    if (bounds == null) {
        val u = CameraUpdateFactory.newLatLngZoom(fallback, 12f)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
        return
    }
    val sw = bounds.southwest
    val ne = bounds.northeast
    val span = Geo.distanceMeters(
        GeoPoint(sw.latitude, sw.longitude),
        GeoPoint(ne.latitude, ne.longitude)
    )
    if (span < MIN_FIT_SPAN_METERS) {
        val center = LatLng(
            (sw.latitude + ne.latitude) / 2,
            (sw.longitude + ne.longitude) / 2
        )
        val u = CameraUpdateFactory.newLatLngZoom(center, CLOSE_ZOOM)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
        return
    }
    runCatching {
        val u = CameraUpdateFactory.newLatLngBounds(bounds, padding)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
    }.onFailure {
        val u = CameraUpdateFactory.newLatLngZoom(fallback, 11f)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
    }
}

/** 「拍摄位置」与「修改位置」共用的邻近照片视野调度：首次打开 fit 周边或聚焦 16x，打开周边或步进加多时按需平滑扩帧 */
private fun syncNearbyCameraForMap(
    map: AMap,
    boundsBuilder: LatLngBounds.Builder,
    target: LatLng,
    anchorWgs: GeoPoint,
    showNearby: Boolean,
    rawNearbyCount: Int,
    nearbyClusters: List<RefCluster>,
    restored: Boolean,
    camReady: BooleanArray,
    prevShowNearby: BooleanArray,
    prevRawCount: IntArray
) {
    val turnedOnNearby = showNearby && !prevShowNearby[0]
    val grewNearby = showNearby && rawNearbyCount > prevRawCount[0]
    prevShowNearby[0] = showNearby
    prevRawCount[0] = if (showNearby) rawNearbyCount else 0
    if (!restored && !camReady[0]) {
        camReady[0] = true
        if (showNearby && nearbyClusters.isNotEmpty()) {
            fitOrZoom(map, boundsBuilder, target)
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 16f))
        }
    } else if ((turnedOnNearby || grewNearby) && nearbyClusters.isNotEmpty()) {
        val visible = runCatching { map.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val needsExpand = visible == null || nearbyClusters.any { cl ->
            if (Geo.distanceMeters(anchorWgs, cl.wgs) > 5_000.0) return@any false
            val gc = Geo.wgs84ToGcj02(cl.wgs)
            !visible.contains(LatLng(gc.lat, gc.lon))
        }
        if (needsExpand) {
            fitOrZoom(map, boundsBuilder, target, animate = true)
        }
    }
}

/**
 * 上一次在这一页停手时的镜头。
 *
 * 页面切走再回来时 MapStage 是一次全新的组合，`remember` 里的东西全没了。
 * 镜头这种「用户的姿势」必须放在组合之外 —— 否则每次从详情页返回都被 fit 回初始视野。
 * key 用「这一页在画什么」拼出来：还是同一张就复原，换了一张才重新 fit。
 */
internal object MapCameraMemo {
    var key: String? = null
    var center: LatLng? = null
    var zoom: Float = 0f

    fun clear() {
        key = null
        center = null
        zoom = 0f
    }
}

/** 从 Compose 拿到的 Context 通常是 ContextWrapper，得一层层剥到 Activity 才能挂 lifecycle */
private fun Context.findActivity(): ComponentActivity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is ComponentActivity) return c
        c = c.baseContext
    }
    return null
}

/** 地图用的紧凑步进器：展示前后总共的邻近位置上限（前后各占一半，步长 2，范围 0..24） */
@Composable
private fun NearbyLimitStepper(
    value: Int,
    onChange: (Int) -> Unit,
    enabled: Boolean = true
) {
    val colors = AppColor.colors
    val shape = RoundedCornerShape(7.dp)
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(if (enabled) colors.surfaceCard else colors.surfaceChrome)
            .border(0.5.dp, colors.line, shape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val canDec = enabled && value > 0
        val canInc = enabled && value < 24
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 24.dp)
                .clip(RoundedCornerShape(5.dp))
                .clickable(enabled = canDec) { onChange((value - 2).coerceIn(0, 24)) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "−",
                fontSize = AppText.Primary,
                fontWeight = FontWeight.Medium,
                color = if (canDec) colors.text1 else colors.text4
            )
        }
        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                value.toString(),
                style = AppTnum.secondary,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) colors.text1 else colors.text4
            )
        }
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 24.dp)
                .clip(RoundedCornerShape(5.dp))
                .clickable(enabled = canInc) { onChange((value + 2).coerceIn(0, 24)) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "+",
                fontSize = AppText.Primary,
                fontWeight = FontWeight.Medium,
                color = if (canInc) colors.text1 else colors.text4
            )
        }
    }
}

/** 外部地图：优先用已经装了的那家，一家都没装才退回网页 */
private fun openExternal(ctx: Context, pin: MapPin) {
    val targets = MapLaunch.targets(pin.label, pin.wgs)
    val installed = targets.firstOrNull { MapLaunch.canOpen(ctx, it) }
    MapLaunch.open(ctx, installed ?: targets.last())
}

// ------------------------------------------------------------------ 缩略图针

/** 核心与外围参考照片缩略图针均与底栏缩略图保持一致（48dp），以白边/浅灰边区分角色 */
private const val MARKER_DP = 48
private const val CONTEXT_MARKER_DP = 48
private const val RED_PIN_W_DP = 28
private const val RED_PIN_H_DP = 38
private const val PIN_DRAG_2D_CLEARANCE_DP = 52f

/** 长按拖动定位针时，将二维地图上的落点屏幕 Y 坐标上移（减小），避开手指触点 */
internal fun shiftedDragScreenY(
    rawY: Float,
    isDragging: Boolean,
    dragOffsetYPx: Float
): Float = if (isDragging) rawY + dragOffsetYPx else rawY

/** 缩略图解码目标长边（像素）。44dp 在 xxxhdpi 上约 176px，取 192 够用又不占内存 */
private const val MARKER_THUMB_PX = 192

/** 足迹空判定：null 或者一张带坐标的照片都没有 */
private fun TrailTrack.Track?.none(): Boolean = this == null || this.isEmpty

/** 位置选点核心参考照片金黄色边框（与 UI 琥珀提示色系一致）、拍摄位置邻近照片纯白边框、外围参考照片浅灰边框 */
private val RING_CORE_REF = 0xFFFBBF24.toInt()
private val RING_REF = 0xFFFFFFFF.toInt()
private val RING_CONTEXT = 0xFFBFC6D2.toInt()

// ------------------------------------------------------------------ 地图足迹

/** 足迹停留点的边长（dp）。一条足迹可能几十处，太大就糊成一片 */
private const val STOP_MARKER_DP = 28

/** 线段颜色（与 Minimalist 主题色对齐）：实线 = 连续路程（带白描边增强深/浅底图可读性），虚线 = 时间或距离过长断开 */
private val LEG_SOLID = 0xDD2F6BFF.toInt()
private val LEG_SOLID_HALO = 0xB8FFFFFF.toInt()
private val LEG_BROKEN = 0xDE586372.toInt()

/** 停留点颜色（同步 Theme 状态色）：绿 = 起点、蓝 = 途经、红 = 终点 */
private val STOP_START = 0xFF16794B.toInt()
private val STOP_MID = 0xFF2F6BFF.toInt()
private val STOP_END = 0xFFC42B2B.toInt()

/**
 * 足迹的停留点：一个圆点 + 白边，同一处有几张就把数字写在里面。
 *
 * 不用缩略图：一条足迹动辄几十处，几十张 192px 的位图既慢又会互相压住线条，
 * 而这一页要看的就是「线怎么走的」。想看拍的是什么，点开那一处进详情。
 */
/**
 * 停留点图标的缓存（key = 颜色|张数|像素尺寸）。
 *
 * 每调用一次就要现画一张位图 + `fromBitmap`（往 GL 上传纹理），这是很贵的；
 * 一条几十处的足迹就是几十次，全压在首帧上。
 * 而颜色只有三种、张数多数是 1，缓存之后每种组合只画一次，之后只是复用同一个 descriptor。
 */
private val stopIconCache = HashMap<String, BitmapDescriptor?>()

private fun stopMarkerIcon(
    color: Int,
    count: Int,
    sizePx: Int,
    showCount: Boolean = true
): BitmapDescriptor? =
    stopIconCache.getOrPut("$color|$count|$sizePx|$showCount") {
        buildStopMarkerIcon(color, count, sizePx, showCount)
    }

@Composable
private fun TrailLegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    val appColors = AppColor.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = AppText.Micro, lineHeight = AppText.MicroLine, color = appColors.text3)
    }
}

@Composable
private fun TrailLegendLine(dashed: Boolean, label: String) {
    val appColors = AppColor.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dashed) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier.size(width = 18.dp, height = 7.dp)
            ) {
                val count = 3
                val slotW = size.width / count
                val triW = slotW * 0.72f
                val triH = size.height * 0.86f
                val topY = (size.height - triH) / 2f
                val triColor = androidx.compose.ui.graphics.Color(LEG_BROKEN)
                for (i in 0 until count) {
                    val left = i * slotW + (slotW - triW) / 2f
                    val tri = androidx.compose.ui.graphics.Path().apply {
                        moveTo(left + triW, topY + triH / 2f)
                        lineTo(left, topY)
                        lineTo(left, topY + triH)
                        close()
                    }
                    drawPath(tri, triColor)
                }
            }
        } else {
            Box(
                Modifier
                    .size(width = 14.dp, height = 3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(androidx.compose.ui.graphics.Color(LEG_SOLID))
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = AppText.Micro, lineHeight = AppText.MicroLine, color = appColors.text3)
    }
}

private fun buildStopMarkerIcon(
    color: Int,
    count: Int,
    sizePx: Int,
    showCount: Boolean = true
): BitmapDescriptor? =
    runCatching {
        if (sizePx <= 0) return@runCatching null
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        p.style = Paint.Style.FILL
        p.color = 0x29000000
        c.drawCircle(cx, cy + sizePx * 0.04f, sizePx * 0.44f, p)
        p.color = 0xFFFDFDFE.toInt()
        c.drawCircle(cx, cy, sizePx * 0.43f, p)
        p.color = color
        c.drawCircle(cx, cy, sizePx * 0.34f, p)
        p.color = 0xFFFFFFFF.toInt()
        p.textAlign = Paint.Align.CENTER
        p.isFakeBoldText = false
        if (count > 1 && showCount) {
            // 两位数略收字号，保持简洁不拥挤
            p.textSize = if (count > 9) sizePx * 0.31f else sizePx * 0.38f
            val baseline = cy - (p.descent() + p.ascent()) / 2f
            c.drawText(count.toString(), cx, baseline, p)
        } else {
            c.drawCircle(cx, cy, sizePx * 0.095f, p)
        }
        BitmapDescriptorFactory.fromBitmap(out)
    }.getOrNull()

/**
 * 没有参考照片时的空依据。
 *
 * 「选择位置」这一页在没有锚点的情况下也要能打开 —— 用户就是想自己点一个位置。
 * 用空依据而不是另开一条绘制分支，是因为两种情况下地图上要画的东西是同一套。
 */
private fun emptyEvidence(name: String?): GpsEvidence.Evidence = GpsEvidence.Evidence(
    targetKey = "",
    title = name ?: "",
    subtitle = "没有可参考的照片",
    sourceLabel = "手动",
    stateLabel = "手动选点",
    reason = "在地图上点击，或长按坐标针并拖动，以选择位置",
    refs = emptyList(),
    corridor = null,
    inferred = null,
    willWrite = false,
    detail = null,
    refCount = 0,
    refTruncated = false,
    timeText = "无时间"
)

/** 参考照片在图上的一处：同一小片区域的几张合成一个针 */
internal data class RefCluster(
    val wgs: GeoPoint,
    val refs: List<GpsEvidence.RefPoint>
)

/**
 * 把参考照片按约 30 米网格合并。
 *
 * 同一个地点拍的十几张本来就是同一处，各画一个缩略图只会互相盖住 ——
 * 合成一个针、角标写张数，既看得见密度，也点得开。
 * 30 米比停留簇直径（400 米）小得多，不会把「街这头和街那头」并掉。
 */
/**
 * 按真实球面距离单调聚类合并参考照片（消除固定经纬网格边线导致的「分开又合并」锯齿跳变）。
 *
 * 同一组内始终以首张照片的坐标为簇心；仅当距离最近簇心不超过 [cellMeters] 时才并入该簇，
 * 保证两点间距严格单调：半径缩小（地图放大）时只会由合变分，绝不回合并。
 */
internal fun clusterRefs(
    refs: List<GpsEvidence.RefPoint>,
    cellMeters: Double = 30.0
): List<RefCluster> {
    if (refs.isEmpty()) return emptyList()
    val groups = ArrayList<MutableList<GpsEvidence.RefPoint>>(refs.size.coerceAtMost(32))
    val anchors = ArrayList<GeoPoint>(refs.size.coerceAtMost(32))
    for (r in refs) {
        var bestIdx = -1
        var bestDist = cellMeters
        for (i in anchors.indices) {
            val d = Geo.distanceMeters(anchors[i], r.wgs)
            if (d <= bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        if (bestIdx >= 0) {
            groups[bestIdx].add(r)
        } else {
            groups.add(mutableListOf(r))
            anchors.add(r.wgs)
        }
    }
    return groups.map { g -> RefCluster(g.first().wgs, g) }
}

/**
 * 根据地图当前比例尺单调计算参考照片合并半径（米）：
 * 远景缩略图彼此在屏幕上明显重叠时按屏幕占用跨度同步放大合并半径，避免初始就重叠打架；
 * 随地图放大单调收小至 30/18/10/6/3 米，平稳拆分成单张折点缩略图。
 */
internal fun clusterCellMetersForScale(
    metersPerPx: Float?,
    markerPx: Int,
    defaultMeters: Double = 30.0
): Double {
    val scale = metersPerPx?.toDouble() ?: return defaultMeters
    if (!scale.isFinite() || scale <= 0.0 || markerPx <= 0) return defaultMeters
    val footprint = scale * markerPx * 0.72
    return when {
        footprint >= 8000.0 -> 10000.0
        footprint >= 4000.0 -> 5000.0
        footprint >= 2000.0 -> 2500.0
        footprint >= 1200.0 -> 1600.0
        footprint >= 720.0 -> 960.0
        footprint >= 440.0 -> 580.0
        footprint >= 270.0 -> 360.0
        footprint >= 165.0 -> 220.0
        footprint >= 100.0 -> 135.0
        footprint >= 62.0 -> 82.0
        footprint >= 40.0 -> 50.0
        footprint >= 24.0 -> defaultMeters
        footprint >= 14.0 -> 18.0
        footprint >= 9.0 -> 10.0
        footprint >= 5.0 -> 6.0
        else -> 3.0
    }
}

/**
 * 选点页有向脉冲线段宽度（dp）随地图放大微增：远景 7.5dp 起，至 18 级平滑增至 12.5dp。
 */
internal fun trackStrokeDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 11f) return 7.5f
    if (zoom >= 18f) return 12.5f
    val frac = (zoom - 11f) / (18f - 11f)
    return (7.5f + frac * 5.0f).coerceIn(7.5f, 12.5f)
}

/**
 * 选点页底部地理锚点圆点半径（dp）随地图放大微增：远景 4.0dp 起，至 18 级平滑增至 6.8dp。
 */
internal fun trackAnchorRadiusDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 11f) return 4.0f
    if (zoom >= 18f) return 6.8f
    val frac = (zoom - 11f) / (18f - 11f)
    return (4.0f + frac * 2.8f).coerceIn(4.0f, 6.8f)
}

/**
 * 使用与选点页轨迹同源的「2 点二次贝塞尔 / 3+ 点防甩尾 Catmull-Rom 三次贝塞尔」算法，
 * 对地图足迹段顶点做局部保角平滑采样细分，严格经过每个停留点。
 */
internal fun smoothTrailRun(
    rawPts: List<LatLng>,
    rawWeights: List<Double>,
    subdivisionsPerLeg: Int = 12
): Pair<List<LatLng>, List<Double>> {
    if (rawPts.size < 2 || rawWeights.size != rawPts.size - 1 || subdivisionsPerLeg <= 1) {
        return ArrayList(rawPts) to ArrayList(rawWeights)
    }
    val pts = ArrayList<LatLng>(rawPts.size)
    val weights = ArrayList<Double>(rawWeights.size)
    pts.add(rawPts[0])
    var pendingWeight = 0.0
    for (i in rawWeights.indices) {
        val next = rawPts[i + 1]
        val prev = pts.last()
        val w = rawWeights[i]
        val d = kotlin.math.hypot(next.latitude - prev.latitude, next.longitude - prev.longitude)
        if (d >= 1e-6) {
            pts.add(next)
            weights.add(pendingWeight + w)
            pendingWeight = 0.0
        } else {
            pendingWeight += w
        }
    }
    if (pts.size < 2 || weights.isEmpty()) {
        return ArrayList(rawPts) to ArrayList(rawWeights)
    }
    if (pendingWeight > 0.0) {
        weights[weights.lastIndex] = weights.last() + pendingWeight
    }

    val avgLatRad = Math.toRadians(pts.sumOf { it.latitude } / pts.size)
    val cosLat = kotlin.math.cos(avgLatRad).coerceAtLeast(0.15)
    val xs = FloatArray(pts.size) { (pts[it].longitude * cosLat).toFloat() }
    val ys = FloatArray(pts.size) { pts[it].latitude.toFloat() }

    val outPts = ArrayList<LatLng>((pts.size - 1) * subdivisionsPerLeg + 1)
    val outWeights = ArrayList<Double>((pts.size - 1) * subdivisionsPerLeg)
    outPts.add(pts[0])

    if (pts.size == 2) {
        val dist = kotlin.math.hypot((xs[1] - xs[0]).toDouble(), (ys[1] - ys[0]).toDouble()).toFloat()
        val ctrl = computeTwoNodeQuadControl(xs[0], ys[0], xs[1], ys[1], maxOffsetPx = dist * 0.22f)
        val subW = weights[0] / subdivisionsPerLeg
        for (k in 1..subdivisionsPerLeg) {
            if (k == subdivisionsPerLeg) {
                outPts.add(pts[1])
            } else {
                val t = k.toFloat() / subdivisionsPerLeg
                val u = 1f - t
                val bx = u * u * xs[0] + 2f * u * t * ctrl.cx + t * t * xs[1]
                val by = u * u * ys[0] + 2f * u * t * ctrl.cy + t * t * ys[1]
                outPts.add(LatLng(by.toDouble(), bx.toDouble() / cosLat))
            }
            outWeights.add(subW)
        }
    } else {
        val lastIdx = pts.lastIndex
        for (i in 0 until lastIdx) {
            val i0 = kotlin.math.max(0, i - 1)
            val i3 = kotlin.math.min(lastIdx, i + 2)
            val seg = computeCatmullRomSegment(
                p0x = xs[i0],
                p0y = ys[i0],
                p1x = xs[i],
                p1y = ys[i],
                p2x = xs[i + 1],
                p2y = ys[i + 1],
                p3x = xs[i3],
                p3y = ys[i3]
            )
            val subW = weights[i] / subdivisionsPerLeg
            for (k in 1..subdivisionsPerLeg) {
                if (k == subdivisionsPerLeg) {
                    outPts.add(pts[i + 1])
                } else {
                    val t = k.toFloat() / subdivisionsPerLeg
                    val u = 1f - t
                    val u2 = u * u
                    val t2 = t * t
                    val bx = u2 * u * seg.p1x + 3f * u2 * t * seg.c1x + 3f * u * t2 * seg.c2x + t2 * t * seg.p2x
                    val by = u2 * u * seg.p1y + 3f * u2 * t * seg.c1y + 3f * u * t2 * seg.c2y + t2 * t * seg.p2y
                    outPts.add(LatLng(by.toDouble(), bx.toDouble() / cosLat))
                }
                outWeights.add(subW)
            }
        }
    }
    return outPts to outWeights
}

/**
 * 地图足迹停留点随缩放的尺寸（dp）：
 * 初始远景使用 14dp 避免密集拥挤，随放大平滑增大到 28dp，继续放大保持 28dp 不变。
 */
internal fun trailStopDpForZoom(zoom: Float): Int {
    if (!zoom.isFinite() || zoom <= 6f) return 14
    if (zoom >= 14f) return 28
    val frac = (zoom - 6f) / (14f - 6f)
    val raw = 14f + frac * 14f
    return (kotlin.math.round(raw / 2f) * 2f).toInt().coerceIn(14, 28)
}

/**
 * 地图足迹灰色虚线随缩放的线宽（dp）：
 * 远景加粗到 3.5dp 保障辨识度，随地图放大递增至 6.0dp 后封顶。
 */
/**
 * 地图足迹断开虚线随缩放的线宽（dp）：
 * 配合极小有向三角形纹理从远景 4.5dp 平滑加粗至 7.5dp 后封顶。
 */
internal fun trailBrokenDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 6f) return 4.5f
    if (zoom >= 14f) return 7.5f
    val frac = (zoom - 6f) / (14f - 6f)
    val raw = 4.5f + frac * 3.0f
    return (kotlin.math.round(raw * 2f) / 2f).coerceIn(4.5f, 7.5f)
}

/**
 * 为地图足迹断开段生成 GPU 平铺的有向极小三角形纹理：
 * 纹理上方指向连线前进方向（起点 → 终点），由高德 OpenGL 管线直接沿线平铺，零主线程开销。
 */
private var cachedTriangleDashTexture: BitmapDescriptor? = null

private fun triangleDashTexture(): BitmapDescriptor? {
    cachedTriangleDashTexture?.let { return it }
    return runCatching {
        val s = 64
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tri = Path().apply {
            moveTo(s * 0.50f, s * 0.14f)
            lineTo(s * 0.86f, s * 0.78f)
            lineTo(s * 0.14f, s * 0.78f)
            close()
        }
        // 细浅色外轮廓保证在深色夜间/卫星底图上同样清晰可见
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3.2f
        p.strokeJoin = Paint.Join.ROUND
        p.color = 0xB8FFFFFF.toInt()
        c.drawPath(tri, p)
        p.style = Paint.Style.FILL
        p.color = LEG_BROKEN
        c.drawPath(tri, p)
        BitmapDescriptorFactory.fromBitmap(out).also { cachedTriangleDashTexture = it }
    }.getOrNull()
}

/**
 * 地图足迹蓝色实线随缩放的线宽（dp）：从 4.0dp 随放大平滑增至 6.5dp 后封顶。
 */
internal fun trailSolidDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 6f) return 4.0f
    if (zoom >= 14f) return 6.5f
    val frac = (zoom - 6f) / (14f - 6f)
    val raw = 4.0f + frac * 2.5f
    return (kotlin.math.round(raw * 2f) / 2f).coerceIn(4.0f, 6.5f)
}

private data class TrailRunBuilder(
    val continuous: Boolean,
    val pts: MutableList<LatLng>,
    val segWeights: MutableList<Double>
)

private data class TrailGrowRun(
    val pts: List<LatLng>,
    val vertT: FloatArray,
    val poly: Polyline,
    val halo: Polyline?,
    var completed: Boolean = false
)

private data class TrailStopState(
    val marker: Marker,
    val color: Int,
    val count: Int
)

private data class TrailLineState(
    val poly: Polyline,
    val halo: Polyline?,
    val continuous: Boolean
)

private data class ExcludeNodeSpec(
    val pos: LatLng,
    val widthPx: Float,
    val heightPx: Float,
    val cornerPx: Float,
    val offsetYPx: Float = 0f,
    val isPin: Boolean = false
)

private val redPinBitmapCache = HashMap<String, Bitmap?>()
private val redPinCache = HashMap<String, BitmapDescriptor?>()

private fun redPinBitmap(wPx: Int, hPx: Int): Bitmap? =
    redPinBitmapCache.getOrPut("$wPx|$hPx") {
        runCatching {
            if (wPx <= 0 || hPx <= 0) return@runCatching null
            val out = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val cx = wPx / 2f
            val r = wPx * 0.37f
            val topY = r + wPx * 0.08f
            val tipY = hPx * 0.93f
            // 针尖微投影
            p.style = Paint.Style.FILL
            p.color = 0x33000000
            c.drawOval(RectF(cx - wPx * 0.16f, tipY - hPx * 0.03f, cx + wPx * 0.16f, hPx * 0.98f), p)
            // 经典水滴轮廓
            val pin = Path().apply {
                moveTo(cx, tipY)
                cubicTo(cx - r * 0.35f, hPx * 0.72f, cx - r * 1.05f, topY + r * 0.65f, cx - r, topY)
                arcTo(RectF(cx - r, topY - r, cx + r, topY + r), 180f, 180f, false)
                cubicTo(cx + r * 1.05f, topY + r * 0.65f, cx + r * 0.35f, hPx * 0.72f, cx, tipY)
                close()
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = (wPx * 0.06f).coerceAtLeast(1.8f)
            p.color = 0xF5FFFFFF.toInt()
            c.drawPath(pin, p)
            p.style = Paint.Style.FILL
            p.color = 0xFFEA3D35.toInt()
            c.drawPath(pin, p)
            p.color = 0xFFFDFDFE.toInt()
            c.drawCircle(cx, topY, r * 0.36f, p)
            out
        }.getOrNull()
    }

/** 高德风格红色定位针：比默认原生红针略饱满一点，带微白边与内圆孔，清晰又不抢缩略图焦点 */
private fun redPinIcon(wPx: Int, hPx: Int): BitmapDescriptor? =
    redPinCache.getOrPut("$wPx|$hPx") {
        redPinBitmap(wPx, hPx)?.let { runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull() }
    }

private val transparentIconCache = HashMap<String, BitmapDescriptor?>()

private fun transparentRectIcon(wPx: Int, hPx: Int): BitmapDescriptor? =
    transparentIconCache.getOrPut("$wPx|$hPx") {
        runCatching {
            if (wPx <= 0 || hPx <= 0) return@runCatching null
            val out = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            BitmapDescriptorFactory.fromBitmap(out)
        }.getOrNull()
    }

private fun transparentSquareIcon(sizePx: Int): BitmapDescriptor? =
    transparentRectIcon(sizePx, sizePx)

/**
 * 构建 360° 环绕卫星卡片位图：48dp 圆角缩略图（圆角 9dp、2dp 白描边）+ 骑跨在底边的圆角时间胶囊。
 */
private fun photoCardRenderBitmap(
    src: Bitmap?,
    sizePx: Int,
    ring: Int,
    badge: Int = 0,
    timeText: String = "",
    isPrimary: Boolean = true,
    anchorBelowCard: Boolean = false
): CardRenderBitmap {
    val safeSize = sizePx.coerceAtLeast(1)
    val scaleFactor = safeSize / 48f
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = false
        textSize = (10.5f * scaleFactor).coerceAtLeast(10f)
    }
    val hasTime = timeText.isNotEmpty()
    val pillH = if (hasTime) (textPaint.fontSpacing * 1.15f).toInt().coerceAtLeast((16f * scaleFactor).toInt()) else 0
    val pillW = if (hasTime) {
        (textPaint.measureText(timeText) + 12f * scaleFactor).toInt().coerceAtLeast((40f * scaleFactor).toInt())
    } else 0
    val pillTop = if (hasTime) (safeSize - pillH * 0.42f).toInt() else safeSize
    val cardH = if (hasTime) maxOf(safeSize, pillTop + pillH) else safeSize
    val totalW = maxOf(safeSize, pillW)
    val stemGapPx = if (anchorBelowCard) (safeSize * 0.22f).toInt().coerceAtLeast(10) else 0

    val out = Bitmap.createBitmap(totalW, cardH, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    val thumbLeft = (totalW - safeSize) / 2f
    val radius = 9f * scaleFactor
    val hasTwoToneRing = ring != 0xFFFFFFFF.toInt()
    // 总边框厚度保持不变（约 2.55dp）：双层组合时外白更细、内层彩色（金黄/浅灰）更粗且不重叠
    val totalBorder = if (hasTwoToneRing) {
        (2.55f * scaleFactor).coerceAtLeast(2.5f)
    } else {
        (2f * scaleFactor).coerceAtLeast(2f)
    }
    val outerWhiteStroke = if (hasTwoToneRing) {
        (0.85f * scaleFactor).coerceAtLeast(0.85f)
    } else {
        totalBorder
    }

    p.color = 0xFFFFFFFF.toInt()
    c.drawRoundRect(
        RectF(thumbLeft, 0f, thumbLeft + safeSize, safeSize.toFloat()),
        radius, radius, p
    )
    if (hasTwoToneRing) {
        val ringRect = RectF(
            thumbLeft + outerWhiteStroke,
            outerWhiteStroke,
            thumbLeft + safeSize - outerWhiteStroke,
            safeSize - outerWhiteStroke
        )
        val ringR = (radius - outerWhiteStroke * 0.7f).coerceAtLeast(2.5f)
        p.color = ring
        c.drawRoundRect(ringRect, ringR, ringR, p)
    }

    val inner = RectF(
        thumbLeft + totalBorder,
        totalBorder,
        thumbLeft + safeSize - totalBorder,
        safeSize - totalBorder
    )
    val innerR = (radius - totalBorder * 0.7f).coerceAtLeast(2f)
    if (src != null) {
        val side = inner.width().toInt().coerceAtLeast(1)
        val square = centerSquare(src)
        val scaled = if (square.width == side && square.height == side) square
        else Bitmap.createScaledBitmap(square, side, side, true)
        val clip = Path().apply {
            addRoundRect(inner, innerR, innerR, Path.Direction.CW)
        }
        c.save()
        c.clipPath(clip)
        c.drawBitmap(scaled, inner.left, inner.top, p)
        c.restore()
    } else {
        p.color = 0xFFE8ECF2.toInt()
        c.drawRoundRect(inner, innerR, innerR, p)
    }

    if (badge > 1) {
        val badgeStr = badge.toString()
        val textW = textPaint.measureText(badgeStr)
        val r = maxOf(safeSize * 0.19f, textW / 2f + safeSize * 0.055f)
        val cx = thumbLeft + safeSize - r
        val cy = r
        p.style = Paint.Style.FILL
        p.color = if (isPrimary) 0xEBFFFFFF.toInt() else 0xDCECEFF4.toInt()
        c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f
        p.color = if (isPrimary) 0xFFFFFFFF.toInt() else 0xE6BFC6D2.toInt()
        c.drawCircle(cx, cy, r - 0.6f, p)
        p.style = Paint.Style.FILL
        p.color = if (isPrimary) 0xFF1E242E.toInt() else 0xFF525A66.toInt()
        p.textAlign = Paint.Align.CENTER
        p.textSize = textPaint.textSize
        p.isFakeBoldText = false
        val baseline = cy - (p.descent() + p.ascent()) / 2f
        c.drawText(badgeStr, cx, baseline, p)
    }

    if (hasTime) {
        val pillLeft = (totalW - pillW) / 2f
        val pillRect = RectF(pillLeft, pillTop.toFloat(), pillLeft + pillW, (pillTop + pillH).toFloat())
        val pillR = pillH / 2f
        p.color = if (isPrimary) 0xF2FFFFFF.toInt() else 0xECF4F5F7.toInt()
        c.drawRoundRect(pillRect, pillR, pillR, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.1f
        p.color = if (isPrimary) 0xFFD9DFE8.toInt() else 0xFFC8CFD9.toInt()
        c.drawRoundRect(pillRect, pillR, pillR, p)
        p.style = Paint.Style.FILL
        textPaint.color = if (isPrimary) 0xFF1E242E.toInt() else 0xFF525A66.toInt()
        val textBase = pillTop + pillH / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        c.drawText(timeText, totalW / 2f, textBase, textPaint)
    }

    val thumbCenterOffsetY = safeSize * 0.5f - cardH * 0.5f
    return CardRenderBitmap(
        bitmap = out,
        widthPx = totalW.toFloat(),
        cardHeightPx = cardH.toFloat(),
        thumbSizePx = safeSize.toFloat(),
        stemGapPx = stemGapPx.toFloat(),
        thumbHitAnchorY = 0.5f,
        thumbCenterOffsetYFromCardCenterPx = thumbCenterOffsetY
    )
}

/** 取中间的正方形：针是方的，拉伸会让人脸变形，裁掉两边更自然 */
private fun centerSquare(src: Bitmap): Bitmap {
    val side = minOf(src.width, src.height)
    if (side <= 0) return src
    if (src.width == side && src.height == side) return src
    val x = (src.width - side) / 2
    val y = (src.height - side) / 2
    return runCatching { Bitmap.createBitmap(src, x, y, side, side) }.getOrDefault(src)
}
