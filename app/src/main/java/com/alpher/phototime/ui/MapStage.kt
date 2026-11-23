package com.alpher.phototime.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.IdentityHashMap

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
    picking: PickState? = null
) {
    val ctx = LocalContext.current
    val activity = remember(ctx) { ctx.findActivity() }
    val clipboard = LocalClipboardManager.current
    val prefs = remember(ctx) { ctx.getSharedPreferences("map_stage", Context.MODE_PRIVATE) }
    /** 旧的单点选点模式（已由 [picking] 取代，仅内部保留） */
    val pickingMode = onPick != null

    var consented by remember { mutableStateOf(prefs.getBoolean("amap_consent", false)) }
    var satellite by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var prepared by remember { mutableStateOf(false) }
    // 「出图了没有」和「超时判定失败」两个状态。高德对 key 错误是**静默**的：
    // 不抛异常、不打日志到用户可见的地方，只是永远不出图。不主动计时就只剩一块白屏。
    var loaded by remember { mutableStateOf(false) }
    var suspectKey by remember { mutableStateOf(false) }
    var hintHidden by remember { mutableStateOf(false) }
    // 上次进这个页面之后没有正常退出 —— 说明创建/渲染 MapView 时把进程搞挂了。
    // 只可能来自原生崩溃（Java 层我们全都 try/catch 了），所以这一版**不再自动重试**：
    // 先给降级面板，用户想再试一次才创建。否则会陷入「点一次崩一次」。
    var crashedBefore by remember { mutableStateOf(prefs.getBoolean(KEY_INFLIGHT, false)) }
    var forceRetry by remember { mutableStateOf(false) }
    // 上次走到哪一步断了。原生崩溃留不下堆栈，只能靠这个「进度条」定位死在哪个调用上
    val lastStep = remember { prefs.getString(KEY_STEP, null) }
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

    val sha1 = remember(ctx) { signingSha1(ctx) }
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
            MapCore.pause()
            MapCore.detach()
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
                        pickingMode -> "点一下地图取点"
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

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                !MapConfig.keyReady -> KeyHelp(sha1 = sha1)

                // 上次在这页崩过：不再自动创建 MapView
                crashedBefore && !forceRetry -> CrashPane(
                    sha1 = sha1,
                    lastStep = lastStep,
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
                                    failure = "地图组件创建失败：" +
                                        (e.message ?: e.javaClass.simpleName)
                                    null
                                }
                            if (mv == null) {
                                FrameLayout(c)
                            } else {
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
                            // 只暂停 + 摘下，不销毁：销毁重建正是第二次打开必崩的成因
                            MapCore.pause()
                            MapCore.detach()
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
                                            trail?.legs?.forEach { leg ->
                                                val a = ll(leg.from.wgs)
                                                val z = ll(leg.to.wgs)
                                                b.include(a)
                                                b.include(z)
                                                map.addPolyline(
                                                    PolylineOptions()
                                                        .add(a).add(z)
                                                        .color(
                                                            if (leg.continuous) LEG_SOLID else LEG_BROKEN
                                                        )
                                                        .width(if (leg.continuous) 9f else 4f)
                                                        .setDottedLine(!leg.continuous)
                                                )
                                            }
                                            val stops = trail?.stops.orEmpty()
                                            stops.forEachIndexed { i, s ->
                                                val pos = ll(s.wgs)
                                                b.include(pos)
                                                // 首尾用不同颜色：一眼看出从哪开始、在哪结束
                                                val color = when {
                                                    stops.size == 1 -> STOP_MID
                                                    i == 0 -> STOP_START
                                                    i == stops.lastIndex -> STOP_END
                                                    else -> STOP_MID
                                                }
                                                val first = s.photos.first()
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title("${i + 1}. ${TrailTrack.caption(s)}")
                                                    .snippet(first.name)
                                                    .anchor(0.5f, 0.5f)
                                                stopMarkerIcon(
                                                    color,
                                                    s.photos.size,
                                                    stopMarkerPx
                                                )?.let { opts.icon(it) }
                                                val m = map.addMarker(opts)
                                                if (m != null) markerKeys[m] = first.key
                                            }
                                            // 一条航线常常横跨几天、几百公里，交给 fitOrZoom 判断级别
                                            if (!restored) fitOrZoom(map, b, target)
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
                                }.onFailure { failure = it.message ?: "地图初始化失败" }
                                drawnKey = print
                                prepared = true
                            }
                            map.mapType =
                                if (sat) AMap.MAP_TYPE_SATELLITE else AMap.MAP_TYPE_NORMAL
                        }
                    )
                    if (suspectKey && !hintHidden) {
                        KeyMismatchHint(
                            pkg = ctx.packageName,
                            sha1 = sha1,
                            onCopy = { clipboard.setText(AnnotatedString(sha1 ?: "")) },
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
                        if (pickPoint == null) "在地图上点一下，选出这张照片的拍摄位置"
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
                                // 原来 18sp + SemiBold，比顶栏标题还抢眼；时间在这栏是"信息"不是"标题"
                                fontSize = AppText.Body,
                                fontWeight = FontWeight.Medium,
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
                            // 时间是主信息，经纬度放它下面当次要信息
                            p.subtitle?.let {
                                Text(
                                    it,
                                    fontSize = AppText.Emphasis,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                Geo.dms(p.wgs),
                                fontSize = AppText.Caption,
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
 * 至少不会变成「点一次闪退一次」的死循环，而且还能把 SHA1 顺手抄走。
 */
@Composable
private fun CrashPane(
    sha1: String?,
    lastStep: String?,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text("内置地图上次没打开成功", fontSize = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "上一次进入这里时应用被系统结束了，多半是地图 SDK 在初始化的瞬间出的问题。" +
                "为免反复闪退，这次先不自动加载。",
            fontSize = AppText.Label,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "可以先在详情页用「其他地图」打开（那不经过 SDK）。想再试一次就点下面的按钮。" +
                "原生崩溃不会留下堆栈，所以下面记了「上次停在」哪一步 —— 把这一行发给我就能定位。",
            fontSize = AppText.Label,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        KeyValue("包名", "com.alpher.phototime")
        KeyValue("SHA1", sha1 ?: "读取失败")
        KeyValue("上次停在", stepLabel(lastStep))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRetry) { Text("仍然加载地图", fontSize = AppText.Body) }
            TextButton(onClick = onClose) { Text("先不用", fontSize = AppText.Body) }
        }
    }
}

/** 一次性地说明「内置地图会联网」，同意后才创建 MapView */
@Composable
private fun ConsentDialog(onAgree: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("内置地图由高德提供", fontSize = AppText.Title) },
        text = {
            Text(
                "加载地图需要联网并将经纬度发送至高德服务器，不会发送其他无关信息。",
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

/** 没配 key 时的指引：把申请时要填的三样东西直接摆出来，省得去翻设置 */
@Composable
private fun KeyHelp(sha1: String?) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text("内置地图还没启用", fontSize = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            "高德要求每个应用单独申请 key，并绑定包名和签名指纹。外部地图跳转不受影响，现在就能用。",
            fontSize = AppText.Label,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))

        Text("申请时要填的两项", fontSize = AppText.Label, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        KeyValue("包名", "com.alpher.phototime")
        KeyValue("SHA1", sha1 ?: "读取失败")

        Spacer(Modifier.height(14.dp))
        Text("拿到 key 之后", fontSize = AppText.Label, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(
            "在工程根目录的 local.properties 里加一行：\n" +
                "amap.key=你的key\n" +
                "然后重新 ./gradlew assembleDebug。改这一处就够，其它代码不用动。",
            fontSize = AppText.Label,
            lineHeight = 17.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 底部图例里的一个色点 + 说明 */
@Composable
private fun KeyValue(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(
            label,
            fontSize = AppText.Label,
            modifier = Modifier.padding(end = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            fontSize = AppText.Label,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

/**
 * key 已配但地图不出图时的兜底提示。
 *
 * 这个分支存在的唯一理由：高德认证失败**没有任何用户可见的错误**，
 * 表现为「地图区域一片背景色」。而这恰好是最容易犯的错 ——
 * 申请 key 时填的是发布版 SHA1，装的却是 debug 包（或反过来）。
 * 把包名和当前指纹直接摆出来，用户看一眼就知道该改哪边。
 */
@Composable
private fun KeyMismatchHint(
    pkg: String,
    sha1: String?,
    onCopy: () -> Unit,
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
            Text("地图没出图", fontSize = AppText.Body, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "超过 9 秒还没有图。高德对 key 不匹配不报错，只是空白：先去开放平台核对" +
                    "这个 key 登记的包名和 SHA1 是否与下面一致 —— 也可能是当前网络不通。",
                fontSize = AppText.Label,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            KeyValue("包名", pkg)
            KeyValue("当前 SHA1", sha1 ?: "读取失败")
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCopy) { Text("复制 SHA1", fontSize = AppText.Label) }
                TextButton(onClick = onHide) { Text("知道了", fontSize = AppText.Label) }
            }
        }
    }
}

/** 「上一次地图页没正常收尾」的标记；见 CrashPane 上面的说明 */
private const val KEY_INFLIGHT = "map_inflight"

/** 上一次死在哪一步。原生崩溃带不出堆栈，这个进度就是唯一线索 */
private const val KEY_STEP = "map_step"

private fun step(prefs: SharedPreferences, s: String) {
    prefs.edit().putString(KEY_STEP, s).apply()
}

/** 把内部代号翻成人话，直接显示在崩溃面板上 */
private fun stepLabel(s: String?): String = when (s) {
    "create:begin" -> "创建地图组件的那一刻（典型原生崩溃）"
    "create:ok" -> "组件建好了、还没出图"
    "loaded" -> "图已经出来了，之后才断的"
    "released" -> "地图页已正常关闭（标记是旧的）"
    null -> "没有记录"
    else -> s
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

/** 当前签名的 SHA1 —— 申请高德 key 时必填，直接显示省得用户去敲 keytool */
private fun signingSha1(ctx: Context): String? = runCatching {
    val info = ctx.packageManager.getPackageInfo(
        ctx.packageName,
        PackageManager.GET_SIGNING_CERTIFICATES
    )
    val cert = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return@runCatching null
    MessageDigest.getInstance("SHA-1")
        .digest(cert.toByteArray())
        .joinToString(":") { String.format("%02X", it) }
}.getOrNull()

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
private fun stopMarkerIcon(color: Int, count: Int, sizePx: Int): BitmapDescriptor? =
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
    reason = "在地图上点一下，或拖动坐标针调整位置",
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
