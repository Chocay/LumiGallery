package com.alpher.phototime.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.Log
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.alpher.phototime.Geo
import com.alpher.phototime.GeoPoint
import com.alpher.phototime.GpsCluster
import com.alpher.phototime.GpsEvidence
import com.alpher.phototime.ImageLoader
import com.alpher.phototime.MapConfig
import com.alpher.phototime.MapCore
import com.alpher.phototime.MapLaunch
import com.alpher.phototime.TrailTrack
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.MapView
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.Circle
import com.amap.api.maps.model.CircleOptions
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.PolylineOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.IdentityHashMap
import kotlin.math.abs

/** 要在地图上打的一个点。坐标一律是 EXIF 原值（WGS-84），换算在内部做 */
data class MapPin(
    val label: String,
    val wgs: GeoPoint,
    /** 底部显示的补充说明，比如拍摄时间 */
    val subtitle: String? = null,
    /** 这张照片的路径：非 null 时底栏放缩略图，点它可返回详情页看这张 */
    val path: String? = null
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
    /**
     * 目标照片自己的路径。底栏的缩略图是**这张照片本身**，跟有没有参考图无关：
     * 没有参考（原图坐标、或没法推断）时 evidence 为 null，仍要能从它解出缩略图。
     */
    val photoPath: String? = null,
    val current: GeoPoint?,
    val auto: GeoPoint?,
    val hint: GeoPoint? = null,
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
    overlayMs: Long = 0L
) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val prefs = remember(ctx) { ctx.getSharedPreferences("map_stage", Context.MODE_PRIVATE) }
    /** 旧的单点选点模式（已由 [picking] 取代，仅内部保留） */
    val pickingMode = onPick != null

    var consented by remember { mutableStateOf(prefs.getBoolean("amap_consent", false)) }

    /** 这一页对那份 MapView 的使用权凭据（见 MapCore.claim 的说明） */
    val ownerToken = remember { Any() }

    /**
     * 实际的建图延迟。
     *
     * 除了调用方传的 [settleMs]，另有一条硬规则：**如果另一张地图页还拿着这份 MapView**
     * （典型路径：位置选点 → 拍摄位置），就等那一页销毁之后再挂。
     *
     * 不这样的话，新页会在转场的第一帧把它摘过来挂上 —— 那一刻整页正被 `graphicsLayer`
     * 平移着，`SurfaceView` 会按这个"被平移过的坐标"去建 surface，
     * 动画结束后没人再通知它重量一次，底部就留一条纯黑的带子。
     * 这条规则只在进入时判一次（`remember` 只算一次），之后的普通进入依旧是 0。
     */
    val effectiveSettleMs = remember(settleMs) {
        when {
            settleMs > 0L -> settleMs
            MapCore.hasOwner -> 380L
            else -> 0L
        }
    }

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
    var satellite by remember { mutableStateOf(false) }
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
    /**
     * 等多久才做视口校正（ms）。
     *
     * 转场时长（320ms）之后再多给一帧：那时整页的 `graphicsLayer` 位移已经归零。
     * 写死常量而不是引用 AppScreen 的 NAV_MS —— 那个是 private，
     * 这里只要"比转场长"就够，多等一帧没有副作用。
     */
    val settleMsForViewport = 384L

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
    /** 地图区域上一次的尺寸：用来判断"真的变了"，避免 onSizeChanged 自己触发自己 */
    var lastMapSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }


    /** 正在跑的视口自检循环：同一时刻只留一条，新的会取消旧的 */
    var viewportJob by remember { mutableStateOf<Job?>(null) }

    /**
     * 让地图表面按**真实视口**对齐，并且持续校对到对齐为止。
     *
     * 现象：底部有时留一条纯黑的带子。它**不是瓦片没加载完**（那会是地图底色），
     * 而是 `SurfaceView` 的 buffer 没覆盖满 View：底栏高度变化、转场平移期间建 surface、
     * pause→resume 重建表面，都会让"洞"比"surface"大一条，露出的那块就是没有内容的黑。
     *
     * 为什么不能像以前那样只打一枪（delay 64ms 后 requestLayout 一次）：
     * surface 的尺寸重分配发生在 GL 线程，低端机或瓦片请求正忙时那一下会打空，
     * 之后没有任何东西再通知它 —— 黑条就一直留着；拖动也不会消（拖动不改 surface 尺寸），
     * 只有重进页面（表面重建）才好，正是之前看到的现象。
     *
     * 所以改成**自检循环**：每 64ms 比一次 MapView 的实际宽高与容器尺寸，
     * 差超过 1px 就 requestLayout；不管对不对都补一次同镜头的 moveCamera 逼它重绘。
     * 尺寸对齐后再多画一帧就收工；页面一旦失去使用权立刻停（见 [MapCore.isOwner]），
     * 否则离场页会在新页上继续 moveCamera，把镜头拽回旧位置。
     */
    fun verifyViewport(size: androidx.compose.ui.unit.IntSize, attempts: Int = 24) {
        if (size == androidx.compose.ui.unit.IntSize.Zero) return
        viewportJob?.cancel()
        viewportJob = scope.launch {
            var lastOff = true
            for (i in 0 until attempts) {
                if (!MapCore.isOwner(ownerToken)) return@launch
                val mv = MapCore.current ?: return@launch
                if (!MapCore.isCurrent(mv)) return@launch
                // 已经摘下窗口：尺寸校了也没用，等 attach 之后的那一轮
                if (!mv.isAttachedToWindow) {
                    delay(64)
                    continue
                }
                val off = mv.width == 0 || abs(mv.width - size.width) > 1 ||
                    abs(mv.height - size.height) > 1
                lastOff = off
                runCatching {
                    // 尺寸不对才需要唤醒 GL：pause 状态下 requestLayout 不产出新 buffer。
                    // 尺寸本来就对时不动渲染状态，免得后台页被反复叫醒
                    if (off) {
                        MapCore.resume()
                        mv.requestLayout()
                    }
                    val m = mv.map ?: return@runCatching
                    // 同一个镜头重设一次：幂等，但会逼 SDK 按新视口重算并补瓦片
                    m.cameraPosition?.let { m.moveCamera(CameraUpdateFactory.newCameraPosition(it)) }
                }
                // 尺寸已经对齐，且对齐之后画过一帧 —— 收工
                if (!off && i > 0) return@launch
                delay(64)
            }
            if (lastOff) Log.w(TAG, "map viewport still mismatched after $attempts retries")
        }
    }

    var covered by remember { mutableStateOf(true) }
    val coverAlpha = remember { Animatable(1f) }
    LaunchedEffect(settled) {
        if (!settled) return@LaunchedEffect
        // 等第一帧：`loaded` 由 onMapLoaded 回调置位；复用实例早就出过图（loadedOnce），
        // 只需等 surface 重建后的头一两帧。最多等 1.2s，等不到也先露出来。
        var waited = 0L
        while (waited < 1_200L) {
            if (loaded || (MapCore.loadedOnce && waited >= 120L)) break
            delay(60L)
            waited += 60L
        }
        coverAlpha.animateTo(0f, tween(260, easing = LinearEasing))
        covered = false
        // 出图这一刻再校一次视口：上面的定时校正可能早于 `onMapLoaded` 就跑了
        //（网络慢、瓦片迟迟不到时就是这样），那次等于白校，黑边照样留着
        verifyViewport(lastMapSize)
    }

    /**
     * 转场彻底结束之后再做视口校正。
     *
     * 不能跟着遮罩一起做：遮罩可能在转场还没结束时就揭开（地图实例是复用的，
     * 只等 120ms），那一帧整页还在 `graphicsLayer` 平移里，
     * 此时让系统去量 surface 会量出一个错位的矩形，而且之后平移归零时
     * 没有任何东西再触发一次 —— 底部那条黑边就一直留着（拖动地图也不会消）。
     * 只有重新进页面（surface 重建）才会好，这正是之前看到的现象。
     */
    LaunchedEffect(settled) {
        if (!settled) return@LaunchedEffect
        delay(settleMsForViewport)
        // 自检循环自己会在对齐后收工，不必再手排第二次
        verifyViewport(lastMapSize)
    }

    var hintHidden by remember { mutableStateOf(false) }
    // 上次进这个页面之后没有正常退出 —— 说明创建/渲染 MapView 时把进程搞挂了。
    // 只可能来自原生崩溃（Java 层我们全都 try/catch 了），所以这一版**不再自动重试**：
    // 先给降级面板，用户想再试一次才创建。否则会陷入「点一次崩一次」。
    var crashedBefore by remember { mutableStateOf(prefs.getBoolean(KEY_INFLIGHT, false)) }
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
    var hideRefs by rememberSaveable { mutableStateOf(false) }
    // marker → 照片路径。高德 Marker 没有可靠的扩展字段，用 identity map 记最稳：
    // 键是 addMarker 返回的那个对象本身，不依赖 equals 实现。
    val markerKeys = remember { IdentityHashMap<Marker, String>() }
    /** 拖推断针时要让误差圈跟着走，否则会「针在这、圈在那」 */
    var inferCircle by remember { mutableStateOf<Circle?>(null) }
    /** 推断针本身：点地图改位置时要把它挪过去，不能重画整张图（会跳视野） */
    var inferMarker by remember { mutableStateOf<Marker?>(null) }
    // 参考照片先按同一片区域合并：同一地点几十张时，各画一个缩略图只会互相盖住
    val refClusters = remember(evidence) {
        clusterRefs(evidence?.refs ?: emptyList())
    }
    // 上一次画图时的「指纹」。缩略图到齐后要重画一遍（针换成图），
    // 又不能让每次重组都重画 —— 那会把用户的平移和缩放拽回初始视野。
    var drawnKey by remember { mutableStateOf<String?>(null) }
    val markerPx = with(LocalDensity.current) { MARKER_DP.dp.roundToPx() }
    val stopMarkerPx = with(LocalDensity.current) { STOP_MARKER_DP.dp.roundToPx() }

    // 在 composable 作用域里读出来，update 回调才会跟着重组触发
    val sat = satellite
    val pickPoint = picked

    // 点地图或重置之后把针挪过去：只动 marker，不重画整张图，视野不会跳
    LaunchedEffect(picking?.current) {
        val c = picking?.current ?: return@LaunchedEffect
        val m = inferMarker ?: return@LaunchedEffect
        val g = Geo.wgs84ToGcj02(c)
        runCatching { m.position = LatLng(g.lat, g.lon) }
    }

    // 缩略图：逐张核对时是「目标照片 + 它参考的每一张」；选点页/拍摄位置页是「这一张」。
    // 目标照片自己的缩略图必须**总是**加载 —— 底栏那张是「我在看哪张照片」，跟有没有参考图无关。
    // 像素只要够 46dp 的针/底栏缩略图用，别按详情页的规格解。
    LaunchedEffect(evidence?.targetKey, pin?.path, picking?.photoPath) {
        val ev = evidence
        val keys = buildList {
            // 目标照片：选点页从 photoPath 拿（evidence 可能为空），其余从 evidence / pin。
            picking?.photoPath?.let { add(it) }
            if (ev != null) {
                add(ev.targetKey)
                ev.refs.forEach { add(it.key) }
            }
            pin?.path?.let { add(it) }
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
                Lifecycle.Event.ON_PAUSE -> MapCore.pause()
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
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

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // 和相册 / 面板 / 详情页共用同一个 AppTopBar：56dp、导航图标位、左右边距全一致
        AppTopBar(
            navigationIcon = {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回"
                    )
                }
            },
            title = {
                Column {
                    Text(
                        when {
                            picking != null || evidence != null -> "位置选点"
                            pickingMode -> "选择位置"
                            !trail.none() -> "地图足迹"
                            dots != null -> "落点预览"
                            else -> "拍摄位置"
                        },
                        fontSize = AppText.Title,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    // 顶栏只放"这一页是干什么的"：帧数、参考张数、拍摄时间都移到下面
                    val sub = when {
                        pickingMode -> "点击地图取点"
                        dots != null -> "一处一个标记 · 点标记看时段"
                        else -> null
                    }
                    sub?.let {
                        Text(
                            it,
                            fontSize = AppText.Caption,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            actions = {
                if (evidence?.refs?.isNotEmpty() == true) {
                    TextButton(onClick = { hideRefs = !hideRefs }) {
                        Text(
                            if (hideRefs) "显示参考" else "隐藏参考",
                            // 与右侧「卫星图」同号，两个动作按钮视觉上才是一套
                            fontSize = AppText.Body,
                            color = if (hideRefs) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (MapConfig.keyReady && consented && !crashedBefore) {
                    TextButton(onClick = { satellite = !satellite }) {
                        Text(if (satellite) "普通图" else "卫星图", fontSize = AppText.Body)
                    }
                }
            }
        )

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                // 地图区域尺寸一变（底栏高度变化、旋转、分屏），surface 也得重量一次，
                // 否则又会出现底部那条没渲染的黑边
                .onSizeChanged { sz ->
                    if (sz == lastMapSize) return@onSizeChanged
                    val had = lastMapSize != androidx.compose.ui.unit.IntSize.Zero
                    lastMapSize = sz
                    // 底栏状态切换（选点栏 / 证据栏 / 足迹条）会改变地图高度，
                    // 这是黑块最主要的触发点：直接进自检循环，让它自己对到齐为止
                    if (had) verifyViewport(sz)
                }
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

                else -> Box(Modifier.fillMaxSize()) {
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
                                    // 对用户没有任何可操作性
                                    Log.w(TAG, "map create failed", e)
                                    failure = "地图加载失败，请稍后重试"
                                    null
                                }
                            if (mv == null) {
                                FrameLayout(c)
                            } else {
                                // 认领使用权：之后上一页被销毁时就不会再把它 pause 掉
                                MapCore.claim(ownerToken, activity)
                                // onResume 只能在**挂回窗口之后**调：之前调不会重建 GL 表面，
                                // 从详情页返回时就是一张空白地图（路网、marker 全没有）。
                                // 也不能放在 update 里 —— update 可能早于 attach，提前把
                                // resumed 置 true，attach 时就不再 resume 了，一样白屏。
                                mv.addOnAttachStateChangeListener(
                                    object : android.view.View.OnAttachStateChangeListener {
                                        override fun onViewAttachedToWindow(v: android.view.View) {
                                            MapCore.resume()
                                        }

                                        override fun onViewDetachedFromWindow(v: android.view.View) = Unit
                                    }
                                )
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
                            val map: AMap = runCatching { (view as MapView).map }.getOrNull()
                                ?: return@AndroidView
                            // 已有位置（原图坐标 / 之前写过的）优先当视野中心：
                            // 从详情页直接进来时可能一张参考照片都没有，全靠这个点定位
                            val start = pin?.wgs ?: picking?.current ?: picking?.hint ?: picked
                                ?: trail?.photos?.firstOrNull()?.wgs
                                ?: dots?.firstOrNull()?.wgs
                                ?: evidence?.inferred?.wgs
                                ?: evidence?.refs?.firstOrNull()?.wgs
                                ?: evidence?.corridor?.from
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
                            val print = buildString {
                                append(pin?.label ?: "-").append('|')
                                append(dots?.size ?: -1).append('|')
                                append(trail?.photos?.size ?: -1).append('|')
                                append(evidence?.targetKey ?: "-").append('|')
                                append(if (picking?.current == null) "none" else "has").append('|')
                                append(if (hideRefs) "hide" else "show").append('|')
                                append(thumbs.size).append('|')
                                append(picked?.toString() ?: "-")
                                // 图层就绪前后各画一遍：转场先铺基础图，停稳后再上线点
                                append(if (overlayReady) "|R" else "|P")
                            }
                            if (drawnKey != print) {
                                runCatching {
                                    map.setOnMapLoadedListener {
                                        loaded = true
                                        MapCore.loadedOnce = true
                                        step(prefs, "loaded")
                                        prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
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
                                            map.moveCamera(
                                                CameraUpdateFactory.newLatLngZoom(
                                                    MapCameraMemo.center!!,
                                                    MapCameraMemo.zoom
                                                )
                                            )
                                        }
                                    }
                                    // 每次停手记一份，供下次回来复原
                                    map.setOnCameraChangeListener(
                                        object : AMap.OnCameraChangeListener {
                                            override fun onCameraChange(p: CameraPosition?) = Unit

                                            override fun onCameraChangeFinish(p: CameraPosition?) {
                                                val c = p ?: return
                                                MapCameraMemo.key = camKey
                                                MapCameraMemo.center = c.target
                                                MapCameraMemo.zoom = c.zoom
                                            }
                                        }
                                    )
                                    // 复用同一个 MapView 时要清掉上一页留下的 marker 和点击回调
                                    map.clear()
                                    markerKeys.clear()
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
                                                    val key = markerKeys[marker]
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

                                            // 相邻的连续段**合并成一条折线**再画。
                                            // 一段一次 addPolyline 是跨 JNI 的：几百张照片就是几百段，
                                            // 合并后通常只剩几条（连续/中断各若干串）。
                                            val solidRuns = ArrayList<MutableList<LatLng>>()
                                            val brokenRuns = ArrayList<MutableList<LatLng>>()
                                            fun push(runs: ArrayList<MutableList<LatLng>>, a: LatLng, z: LatLng) {
                                                val cur = runs.lastOrNull()
                                                if (cur != null &&
                                                    cur.last().latitude == a.latitude &&
                                                    cur.last().longitude == a.longitude
                                                ) {
                                                    cur.add(z)
                                                } else {
                                                    runs.add(mutableListOf(a, z))
                                                }
                                            }
                                            trail?.legs?.forEach { leg ->
                                                push(
                                                    if (leg.continuous) solidRuns else brokenRuns,
                                                    ll(leg.from.wgs),
                                                    ll(leg.to.wgs)
                                                )
                                            }
                                            // 线"长"出来：几百个点一次性出现像刷屏，
                                            // 分十几步补上去，看着就是路线在现场画出来。
                                            // 只在这一页第一次画的时候做动画，之后的重画（切卫星图、
                                            // 缩略图到齐）直接出全量，避免反复"重画一遍"。
                                            val grow = !grewOnce
                                            fun drawRun(
                                                pts: List<LatLng>,
                                                color: Int,
                                                width: Float,
                                                dotted: Boolean
                                            ) {
                                                if (pts.size < 2) return
                                                val head = if (grow && pts.size > 4) pts.subList(0, 2)
                                                else pts
                                                val poly = map.addPolyline(
                                                    PolylineOptions().addAll(ArrayList(head))
                                                        .color(color).width(width)
                                                        .setDottedLine(dotted)
                                                )
                                                if (grow && pts.size > 4) {
                                                    growJob?.cancel()
                                                    growJob = scope.launch {
                                                        val steps = 10
                                                        repeat(steps) { i ->
                                                            delay(45)
                                                            val n = (pts.size * (i + 1) / steps)
                                                                .coerceIn(2, pts.size)
                                                            runCatching {
                                                                poly.points =
                                                                    ArrayList(pts.subList(0, n))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            solidRuns.forEach { drawRun(it, LEG_SOLID, 9f, false) }
                                            brokenRuns.forEach { drawRun(it, LEG_BROKEN, 4f, true) }
                                            if (grow) grewOnce = true

                                            stops.forEachIndexed { i, st ->
                                                val pos = ll(st.wgs)
                                                // 首尾用不同颜色：一眼看出从哪开始、在哪结束
                                                val color = when {
                                                    stops.size == 1 -> STOP_MID
                                                    i == 0 -> STOP_START
                                                    i == stops.lastIndex -> STOP_END
                                                    else -> STOP_MID
                                                }
                                                val first = st.photos.first()
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title("${i + 1}. ${TrailTrack.caption(st)}")
                                                    .snippet(first.name)
                                                    .anchor(0.5f, 0.5f)
                                                stopMarkerIcon(
                                                    color,
                                                    st.photos.size,
                                                    stopMarkerPx
                                                )?.let { opts.icon(it) }
                                                val m = map.addMarker(opts)
                                                if (m != null) markerKeys[m] = first.key
                                            }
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
                                                    picking.onPoint(toWgs(latLng))
                                                }
                                                // 点到「建筑名 / 地点名」这类 POI 时，高德**不会**回调 onMapClick，
                                                // 只回调 POI 点击 —— 不接这个监听，表现就是"点了没反应"。
                                                // 低缩放级别下这些标签又大又密，所以感觉是"不放大就点不动"。
                                                map.setOnPOIClickListener { poi ->
                                                    poi?.coordinate?.let { picking.onPoint(toWgs(it)) }
                                                }
                                            } else {
                                                map.setOnMapClickListener(null)
                                                // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                                map.setOnPOIClickListener(null)
                                            }
                                            // 点缩略图 = 打开这张照片。返回 true 表示事件已被吃掉，
                                            // 高德就不会再弹它自己的信息窗（那个窗会把缩略图顶掉）。
                                            if (onOpenPhoto != null) {
                                                map.setOnMarkerClickListener { marker ->
                                                    val key = markerKeys[marker]
                                                    if (key != null) {
                                                        onOpenPhoto.invoke(key)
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
                                                        override fun onMarkerDragStart(marker: Marker?) = Unit
                                                        override fun onMarkerDrag(marker: Marker?) = Unit
                                                        override fun onMarkerDragEnd(marker: Marker?) {
                                                            val mp = marker?.position ?: return
                                                            // 圈跟着针走，否则「针在新位置、圈还在老位置」
                                                            runCatching {
                                                                inferCircle?.let { it.center = mp }
                                                            }
                                                            // 地图上是 GCJ-02，写回 EXIF 要 WGS-84
                                                            dragCb.invoke(
                                                                Geo.gcj02ToWgs84(
                                                                    GeoPoint(mp.latitude, mp.longitude)
                                                                )
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                            fun ll(p: GeoPoint): LatLng {
                                                val g = Geo.wgs84ToGcj02(p)
                                                return LatLng(g.lat, g.lon)
                                            }
                                            val c = ev.corridor
                                            if (c != null) {
                                                val a = ll(c.from)
                                                val z = ll(c.to)
                                                // 藏参考照片时也把走廊收起来（端点都看不见了，线留着只会乱），
                                                // 但照样算进视野：来回切开关，镜头不会跳
                                                b.include(a)
                                                b.include(z)
                                                if (!hideRefs) {
                                                    map.addPolyline(
                                                        PolylineOptions()
                                                            .add(a).add(z)
                                                            .color(
                                                                if (c.accepted) 0xFF1B7F4B.toInt()
                                                                else 0xFFB26A00.toInt()
                                                            )
                                                            .width(if (c.accepted) 9f else 5f)
                                                            .setDottedLine(!c.accepted)
                                                    )
                                                    // 走廊端点之间不再放标记：那个针落在几何中点上，
                                                    // 既不是照片位置也不是推断结果，看着像多了个坐标点。
                                                    // 这段插不插值，靠线本身（实线/虚线）+ 底栏文字说明。
                                                }
                                            }
                                            // 参考点多的时候（同一个地点几十张）会互相盖住，
                                            // 先按 ~30 米合并，一格只画一个针 + 张数角标
                                            refClusters.forEach { cl ->
                                                val pos = ll(cl.wgs)
                                                // 视野照算：藏起来只是为了看清落点，不是换一片地图
                                                b.include(pos)
                                                if (hideRefs) return@forEach
                                                val first = cl.refs.first()
                                                val icon = thumbs[first.key]?.let { src ->
                                                    photoMarkerIcon(
                                                        src,
                                                        markerPx,
                                                        RING_REF,
                                                        cl.refs.size
                                                    )
                                                }
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title(
                                                        if (cl.refs.size > 1) "${cl.refs.size} 张参考照片"
                                                        else "参考照片"
                                                    )
                                                    .snippet(first.snippet)
                                                    .anchor(0.5f, 0.5f)
                                                if (icon != null) {
                                                    opts.icon(icon)
                                                } else {
                                                    opts.icon(
                                                        BitmapDescriptorFactory.defaultMarker(
                                                            BitmapDescriptorFactory.HUE_BLUE
                                                        )
                                                    )
                                                }
                                                val m = map.addMarker(opts)
                                                // 点开这一处 = 看其中的第一张；其余在角标里数着
                                                if (m != null) markerKeys[m] = first.key
                                            }
                                            // 选择位置模式下，用户点出来/拖出来的位置优先于自动推断值；
                                            // 没有参考照片但用户点了，也要能把针画出来
                                            val pickAt = picking?.current
                                            val inf = ev.inferred
                                            val drawAt: GeoPoint? = pickAt ?: inf?.wgs
                                            if (drawAt != null) {
                                                val pos = ll(drawAt)
                                                b.include(pos)
                                                // 被推断的这张**不画缩略图**：它和参考照片常常落在
                                                // 同一小片区域，几个小图叠在一起谁也看不清。
                                                // 这里用纯色坐标针，位置关系一眼就明；
                                                // 缩略图只留给参考照片 —— 它们才是判断依据。
                                                val hue = when {
                                                    picking != null -> BitmapDescriptorFactory.HUE_GREEN
                                                    inf != null && !inf.willWrite ->
                                                        BitmapDescriptorFactory.HUE_VIOLET

                                                    inf != null && inf.low ->
                                                        BitmapDescriptorFactory.HUE_ORANGE

                                                    else -> BitmapDescriptorFactory.HUE_GREEN
                                                }
                                                // 目标针可以拖：自动算出来的位置有时落在两条街之间，
                                                // 用户对着参考照片一看就知道该往哪边挪
                                                inferMarker = map.addMarker(
                                                    MarkerOptions()
                                                        .position(pos)
                                                        .title(inf?.title ?: "手动选点")
                                                        .snippet(inf?.snippet ?: Geo.format(drawAt))
                                                        .draggable(picking != null || onInferredMoved != null)
                                                        .icon(
                                                            BitmapDescriptorFactory
                                                                .defaultMarker(hue)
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
                                                        )
                                                    }.getOrNull()
                                                }
                                            }
                                            // 参考点常常挤在一小片（同一地点几十张），
                                            // 直接 fit 会被 SDK 顶到最大级别 —— 交给 fitOrZoom 判断
                                            if (!restored) fitOrZoom(map, b, target)
                                        }

                                        else -> {
                                            if (!restored) {
                                                map.moveCamera(
                                                    CameraUpdateFactory.newLatLngZoom(target, 16f)
                                                )
                                            }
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
                                                        markerObj = map.addMarker(
                                                            MarkerOptions().position(pos).title("选中的位置")
                                                        )
                                                    } else {
                                                        m.position = pos
                                                    }
                                                }
                                            } else {
                                                map.setOnMapClickListener(null)
                                                // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                                map.setOnPOIClickListener(null)
                                            }
                                            val m = map.addMarker(
                                                MarkerOptions()
                                                    .position(target)
                                                    .title(pin?.label ?: "推测位置")
                                                    .snippet(Geo.format(start))
                                            )
                                            if (pickingMode) markerObj = m
                                        }
                                    }
                                }.onFailure {
                                    Log.w(TAG, "map setup failed", it)
                                    failure = "地图加载失败，请稍后重试"
                                }
                                drawnKey = print
                                prepared = true
                            }
                            map.mapType =
                                if (sat) AMap.MAP_TYPE_SATELLITE else AMap.MAP_TYPE_NORMAL
                        }
                    )
                    // ---- 淡入遮罩 ----
                    // SurfaceView 没法做透明度动画，出图那一瞬间会"啪"地闪出来。
                    // 盖一层页面底色，等首帧到了再淡掉，观感就是地图从底色里浮出来。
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

        // 底部：选点模式换成「确认这个位置」，否则显示这一个点的坐标
        if (!trail.none()) {
            // 足迹页：只说规模和起止时间。GPX 导出降到这一页里 ——
            // 它原来是菜单里的一级动作，名字还叫「在地图上看足迹」，名不副实。
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                // 左右布局：左边规模/起止时间，右边导出。竖着堆会把这一条底栏撑得很高，
                // 而它本来只是一个信息条
                Row(
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            trail?.summary ?: "",
                            fontSize = AppText.Label,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            trail?.spanText ?: "",
                            fontSize = AppText.Caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onExportGpx != null) {
                        TextButton(onClick = onExportGpx) {
                            Text("导出 GPX", fontSize = AppText.Label)
                        }
                    }
                }
            }
        } else if (pickingMode) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        if (pickPoint == null) "在地图上点击，选出此照片的拍摄位置"
                        else Geo.dms(pickPoint),
                        fontSize = AppText.Label
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { pickPoint?.let { onPick?.invoke(it) } },
                        enabled = pickPoint != null,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("用这个位置", fontSize = AppText.Emphasis) }
                }
            }
        } else if (!dots.isNullOrEmpty()) {
            // 多落点模式：底部只说规模，不摆某一个点的坐标（那属于单点页面）
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp)
                ) {
                    Text(
                        "${dots.size} 处落点 · 覆盖 ${dots.sumOf { it.count }} 张",
                        fontSize = AppText.Label,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "只画会被写进去的坐标。点标记看这处对应的时间段。",
                        fontSize = AppText.Caption,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (picking != null || (evidence != null && !evidence.isEmpty)) {
            val ev = evidence ?: emptyEvidence(picking?.name)
            // 逐张核对：底部把「这一张」的凭据写清楚，颜色才对得上
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    // 底部也放一张目标照片的缩略图：地图上的针被别的针压住时，
                    // 至少在这里能确认「我现在核对的到底是哪一张」。
                    // 这张是目标照片本身，跟有没有参考图无关 —— 空依据时也要拿 photoPath 解出来。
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
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onOpenPhoto?.invoke(thumbKey)
                                        }
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                        }
                        // 证据为空（例如这张本来就有坐标）时也要有真实拍摄时间：
                        // PickState 直接带了它，不用退化成「无时间」
                        val mainTime = picking?.timeText?.takeIf { it.isNotEmpty() } ?: ev.timeText
                        Column(Modifier.weight(1f)) {
                            // 主信息只有两行：拍摄时间（大）+ 参考照片张数。
                            // 文件名、会写入/原图坐标/不写入这些状态词全部不要 ——
                            // 它们是"这次算出来什么"，不是"我在看哪一张"
                            Text(
                                mainTime,
                                // 正文档 + 加粗：18sp 比顶栏标题还抢眼，Medium 又太轻
                                fontSize = AppText.Body,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Text(
                                "参考照片 ${ev.refCount} 张",
                                fontSize = AppText.Label,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // 推断说明统一 13sp、同一级颜色，不再出现 11/12/13 混杂：
                    // 之前每行字号都不一样，看着像一堆零碎备注
                    Text(
                        ev.reason,
                        fontSize = AppText.Label,
                        lineHeight = 17.sp
                    )
                    ev.inferred?.biasLabel?.let { label ->
                        Text(
                            label,
                            fontSize = AppText.Label,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ev.corridor?.let { c ->
                        Text(
                            c.label,
                            fontSize = AppText.Label,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (ev.refTruncated) {
                        Text(
                            "只显示前 ${ev.refs.size} 张",
                            fontSize = AppText.Label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // 选点状态靠「确认」能不能点来判断，不再写「还没选位置」或经纬度
                    if (picking != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = picking.onReset,
                                modifier = Modifier.weight(1f)
                            ) { Text("重置", fontSize = AppText.Body) }
                            Button(
                                onClick = picking.onConfirm,
                                enabled = picking.current != null,
                                modifier = Modifier.weight(1f)
                            ) { Text("确认", fontSize = AppText.Body) }
                        }
                    }
                }
            }
        } else {
            pin?.let { p ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 和位置选点底栏一致的布局：左边目标照片缩略图 + 时间/坐标，右边「外部地图」。
                    // 「复制经纬度」去掉了 —— 度分秒摆在这里看就够了，多一个按钮只是噪音。
                    Row(
                        Modifier
                            .navigationBarsPadding()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 目标照片缩略图（只展示，不点击）
                        p.path?.let { key ->
                            thumbs[key]?.let { bmp ->
                                val img = runCatching { bmp.asImageBitmap() }.getOrNull()
                                if (img != null) {
                                    Image(
                                        bitmap = img,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            // 时间是主信息，经纬度放它下面当次要信息：
                            // 两者都按正常字号（Body）排，只靠粗细和颜色分层，
                            // 不要再让时间用 18sp（比标题还大）、经纬度用 10sp（小而难认）
                            p.subtitle?.let {
                                Text(
                                    it,
                                    fontSize = AppText.Body,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            // 经纬度比正文小一档（Label 12）：它是辅助信息，
                            // 和上面的时间差一档就够，用来分层而不是靠颜色
                            Text(
                                Geo.dms(p.wgs),
                                fontSize = AppText.Label,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { openExternal(ctx, p) }) {
                            Text("外部地图", fontSize = AppText.Body)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 上次进入这个页面把进程搞挂了，这一版就不再自动创建 MapView。
 *
 * 为什么不在 Java 层兜住：原生崩溃（JNI 里 SIGSEGV）根本不经过 Java 的异常机制，
 * 只能靠「上一次有没有正常收尾」这个外部标记来识别。有这个面板，
 * 至少不会变成「点一次闪退一次」的死循环。
 *
 * 面板上**不摆包名、SHA1、上次停在哪一步**：那些是排查用的内部信息，
 * 对用户只是噪音（要看签名指纹，Android Studio 的 Gradle 面板里就有）。
 */
@Composable
private fun CrashPane(
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text("内置地图上次没有正常打开", fontSize = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "为避免反复闪退，本次未自动加载地图。",
            fontSize = AppText.Label,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) { Text("仍然加载", fontSize = AppText.Body) }
            TextButton(onClick = onClose) { Text("先不用", fontSize = AppText.Body) }
        }
    }
}

/** 一次性地说明「内置地图会联网」，同意后才创建 MapView */
@Composable
private fun ConsentDialog(onAgree: () -> Unit, onCancel: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onCancel,
        title = { Text("内置地图需要联网", fontSize = AppText.Title) },
        text = {
            Text(
                "地图由高德提供。加载时需要联网，并向高德服务器请求当前视野的地图数据。",
                fontSize = AppText.Body,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onAgree) { Text("同意并打开", fontSize = AppText.Emphasis) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("取消", fontSize = AppText.Emphasis) }
        }
    )
}

/**
 * 没配 key 时的兜底页。
 *
 * 原来这里摆着包名、SHA1 和「去 local.properties 加一行 amap.key」的操作指引 ——
 * 那是给开发者看的，装到手机上只会让用户莫名其妙。这里只留一句「暂不可用」，
 * 排查信息改用 Android Studio 看。
 */
@Composable
private fun KeyHelp() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text("内置地图暂不可用", fontSize = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "地图服务未配置，请更新到最新版本后再试。",
            fontSize = AppText.Label,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 地图迟迟不出图时的兜底提示。
 *
 * 这个分支存在的唯一理由：地图认证失败 / 网络不通时**没有任何用户可见的错误**，
 * 表现为「地图区域一片背景色」。以前这里摆着包名和签名指纹（给开发者核对 key 用），
 * 现在只留一句能看懂的说明 —— 排查用的东西不该出现在用户界面里。
 */
@Composable
private fun KeyMismatchHint(
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("地图加载失败", fontSize = AppText.Body, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "地图服务暂时不可用，可能是网络问题。可稍后重试，或先关闭地图。",
                fontSize = AppText.Label,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onHide) { Text("知道了", fontSize = AppText.Label) }
            }
        }
    }
}

private const val TAG = "MapStage"

/** 上次进地图页之后没有正常收尾 —— 说明创建/渲染 MapView 时进程挂过 */
private const val KEY_INFLIGHT = "map_inflight"

/** 上一次死在哪一步。原生崩溃带不出堆栈，这个进度就是唯一线索（只写日志/诊断，不上界面） */
private const val KEY_STEP = "map_step"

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
private fun fitOrZoom(map: AMap, b: LatLngBounds.Builder, fallback: LatLng, padding: Int = 110) {
    val bounds = runCatching { b.build() }.getOrNull()
    if (bounds == null) {
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(fallback, 12f))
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
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(center, CLOSE_ZOOM))
        return
    }
    runCatching { map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding)) }
        .onFailure { map.moveCamera(CameraUpdateFactory.newLatLngZoom(fallback, 11f)) }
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

/** 外部地图：优先用已经装了的那家，一家都没装才退回网页 */
private fun openExternal(ctx: Context, pin: MapPin) {
    val targets = MapLaunch.targets(pin.label, pin.wgs)
    val installed = targets.firstOrNull { MapLaunch.canOpen(ctx, it) }
    MapLaunch.open(ctx, installed ?: targets.last())
}

// ------------------------------------------------------------------ 缩略图针

/** 参考照片缩略图针的边长（dp）。缩略图只标参考点，压到 40dp 也不容易互相盖住 */
private const val MARKER_DP = 40

/** 缩略图解码目标长边（像素）。40dp 在 xxxhdpi 上约 160px，取 192 够用又不占内存 */
private const val MARKER_THUMB_PX = 192

/** 足迹空判定：null 或者一张带坐标的照片都没有 */
private fun TrailTrack.Track?.none(): Boolean = this == null || this.isEmpty

/** 参考照片的描边：白色，和地图底图拉开对比 */
private val RING_REF = 0xFFFFFFFF.toInt()

// ------------------------------------------------------------------ 地图足迹

/** 足迹停留点的边长（dp）。一条足迹可能几十处，太大就糊成一片 */
private const val STOP_MARKER_DP = 26

/** 线段颜色：实线 = 这一段是连续的；虚线 = 时间或距离过长，中间没拍 */
private val LEG_SOLID = 0xFF1B7F4B.toInt()
private val LEG_BROKEN = 0xFF8A909C.toInt()

/** 停留点颜色：绿 = 起点、蓝 = 途经、红 = 终点 */
private val STOP_START = 0xFF1B7F4B.toInt()
private val STOP_MID = 0xFF1565C0.toInt()
private val STOP_END = 0xFFC62828.toInt()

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

private fun stopMarkerIcon(color: Int, count: Int, sizePx: Int): BitmapDescriptor? =
    stopIconCache.getOrPut("$color|$count|$sizePx") { buildStopMarkerIcon(color, count, sizePx) }

private fun buildStopMarkerIcon(color: Int, count: Int, sizePx: Int): BitmapDescriptor? =
    runCatching {
        if (sizePx <= 0) return@runCatching null
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        p.style = Paint.Style.FILL
        p.color = 0xFFFFFFFF.toInt()
        c.drawCircle(cx, cy, sizePx * 0.46f, p)
        p.color = color
        c.drawCircle(cx, cy, sizePx * 0.36f, p)
        p.color = 0xFFFFFFFF.toInt()
        p.textAlign = Paint.Align.CENTER
        p.isFakeBoldText = true
        if (count > 1) {
            // 两位数缩一点字号，否则会顶出圆外
            p.textSize = if (count > 9) sizePx * 0.34f else sizePx * 0.42f
            val baseline = cy - (p.descent() + p.ascent()) / 2f
            c.drawText(count.toString(), cx, baseline, p)
        } else {
            c.drawCircle(cx, cy, sizePx * 0.10f, p)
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
    reason = "在地图上点击，或拖动坐标针调整位置",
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
internal fun clusterRefs(
    refs: List<GpsEvidence.RefPoint>,
    cellMeters: Double = 30.0
): List<RefCluster> {
    if (refs.isEmpty()) return emptyList()
    val cell = cellMeters / 111_320.0
    val buckets = LinkedHashMap<Long, MutableList<GpsEvidence.RefPoint>>()
    refs.forEach { r ->
        val gx = (r.wgs.lat / cell).toLong()
        val gy = (r.wgs.lon / cell).toLong()
        val key = (gx shl 32) xor (gy and 0xFFFF_FFFFL)
        buckets.getOrPut(key) { ArrayList(2) }.add(r)
    }
    // 用第一张的坐标当针位：同格里差不过几十米，没必要再算质心
    return buckets.values.map { g -> RefCluster(g.first().wgs, g) }
}

/**
 * 把一张缩略图做成地图针：圆角方形 + 描边，中间是居中裁剪的照片。
 *
 * 为什么不用高德的自定义 InfoWindow 做「点开看详情」：
 * 那个 View 会被复用，点击事件还会穿到地图上，不同 ROM 上表现不一致，
 * 最容易出现「点了没反应」或「点了弹两次」。直接把图画进 marker 的 icon，
 * 点击统一由 `setOnMarkerClickListener` 接管 —— 一份状态、一条代码路径。
 */
private fun photoMarkerIcon(
    src: Bitmap,
    sizePx: Int,
    ring: Int,
    /** 同一处合并了几张：>1 时右下角画个小角标，否则只看得到一张图、不知道还有别的 */
    badge: Int = 0
): BitmapDescriptor? =
    runCatching {
        if (sizePx <= 0) return@runCatching null
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL

        // 外层描边：把照片从花花绿绿的地图上拎出来
        val radius = sizePx * 0.26f
        p.color = ring
        c.drawRoundRect(
            RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            radius, radius, p
        )

        // 内层照片：留 7% 的边，再按圆角裁一次，免得四角漏出描边色
        val inset = sizePx * 0.07f
        val inner = RectF(inset, inset, sizePx - inset, sizePx - inset)
        val side = inner.width().toInt().coerceAtLeast(1)
        val square = centerSquare(src)
        val scaled = if (square.width == side && square.height == side) square
        else Bitmap.createScaledBitmap(square, side, side, true)
        val clip = Path().apply {
            addRoundRect(inner, radius * 0.78f, radius * 0.78f, Path.Direction.CW)
        }
        c.save()
        c.clipPath(clip)
        c.drawBitmap(scaled, inner.left, inner.top, p)
        c.restore()

        if (badge > 1) {
            val r = sizePx * 0.30f
            val cx = sizePx - r
            val cy = sizePx - r
            p.color = ring
            c.drawCircle(cx, cy, r, p)
            p.color = 0xFF1B1B1B.toInt()
            p.textAlign = Paint.Align.CENTER
            p.textSize = r * 1.2f
            p.isFakeBoldText = true
            // 垂直居中：把基线从圆心往下挪半个字高
            val baseline = cy - (p.descent() + p.ascent()) / 2f
            c.drawText(badge.toString(), cx, baseline, p)
        }

        BitmapDescriptorFactory.fromBitmap(out)
    }.getOrNull()

/** 取中间的正方形：针是方的，拉伸会让人脸变形，裁掉两边更自然 */
private fun centerSquare(src: Bitmap): Bitmap {
    val side = minOf(src.width, src.height)
    if (side <= 0) return src
    if (src.width == side && src.height == side) return src
    val x = (src.width - side) / 2
    val y = (src.height - side) / 2
    return runCatching { Bitmap.createBitmap(src, x, y, side, side) }.getOrDefault(src)
}
