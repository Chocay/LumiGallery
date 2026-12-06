package com.alpher.phototime.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alpher.phototime.BuildConfig
import com.alpher.phototime.R
import com.alpher.phototime.backup.BackupRestore
import com.alpher.phototime.diag.CrashLog
import com.alpher.phototime.diag.Diagnose
import com.alpher.phototime.file.AlbumStore
import com.alpher.phototime.file.MediaRenamer
import com.alpher.phototime.file.MediaTransfer
import com.alpher.phototime.file.TrashBin
import com.alpher.phototime.location.GpsCluster
import com.alpher.phototime.location.GpsEvidence
import com.alpher.phototime.location.GpsFixer
import com.alpher.phototime.location.LocationSampleExport
import com.alpher.phototime.location.MapConfig
import com.alpher.phototime.location.MapCore
import com.alpher.phototime.location.TrackPoint
import com.alpher.phototime.location.TrailExport
import com.alpher.phototime.location.TrailFile
import com.alpher.phototime.location.TrailTrack
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.MediaRefresh
import com.alpher.phototime.media.PhotoCache
import com.alpher.phototime.media.PhotoScanner
import com.alpher.phototime.media.VisualFingerprint
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.AlbumEntry
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.GroupMode
import com.alpher.phototime.model.Keyword
import com.alpher.phototime.model.OrderedSelection
import com.alpher.phototime.model.ParamsFormat
import com.alpher.phototime.model.PhotoFilter
import com.alpher.phototime.model.PhotoFilterGroup
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.RenameTemplate
import com.alpher.phototime.model.SortKey
import com.alpher.phototime.model.TargetTimes
import com.alpher.phototime.model.TimePlan
import com.alpher.phototime.model.TimeSource
import com.alpher.phototime.model.VisualSimilarity
import com.alpher.phototime.model.groupModeOf
import com.alpher.phototime.time.Applier
import com.alpher.phototime.time.PhotoSync
import com.alpher.phototime.time.TimeResolver
import com.alpher.phototime.time.WriteDecider
import com.alpher.phototime.ui.components.AppAlertDialog
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppChip
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppDropdownDivider
import com.alpher.phototime.ui.components.AppDropdownMenu
import com.alpher.phototime.ui.components.AppDropdownMenuItem
import com.alpher.phototime.ui.components.AppPullToRefreshBox
import com.alpher.phototime.ui.components.AppTextField
import com.alpher.phototime.ui.components.AppTextLink
import com.alpher.phototime.ui.components.AppToastData
import com.alpher.phototime.ui.components.AppToastHost
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.AppTopBarTextAction
import com.alpher.phototime.ui.components.FAST_SCROLL_DATE_FMT
import com.alpher.phototime.ui.components.FastScrollBubbleInfo
import com.alpher.phototime.ui.components.GalleryFastScroller
import com.alpher.phototime.ui.components.ProgressDialog
import com.alpher.phototime.ui.components.RenameDialog
import com.alpher.phototime.ui.components.RenameSample
import com.alpher.phototime.ui.components.SectionCard
import com.alpher.phototime.ui.components.SelectionBadge
import com.alpher.phototime.ui.components.SortDirectionIcon
import com.alpher.phototime.ui.components.TOP_BAR_HEIGHT
import com.alpher.phototime.ui.components.TimeEditorDialog
import com.alpher.phototime.ui.components.TimePart
import com.alpher.phototime.ui.components.buildFastScrollYearAnchors
import com.alpher.phototime.ui.components.rememberPhotoFastScrollBubbleProvider
import com.alpher.phototime.ui.location.GpsConfigScreen
import com.alpher.phototime.ui.location.GpsDots
import com.alpher.phototime.ui.location.GpsPreviewScreen
import com.alpher.phototime.ui.location.GpsScope
import com.alpher.phototime.ui.location.GpsSheet
import com.alpher.phototime.ui.location.GpsSummary
import com.alpher.phototime.ui.location.MapCameraMemo
import com.alpher.phototime.ui.location.MapDot
import com.alpher.phototime.ui.location.MapPin
import com.alpher.phototime.ui.location.MapStage
import com.alpher.phototime.ui.location.PickState
import com.alpher.phototime.ui.location.PreviewFilterState
import com.alpher.phototime.ui.location.PreviewReturnAnchor
import com.alpher.phototime.ui.location.PreviewSort
import com.alpher.phototime.ui.location.PreviewStatusFilter
import com.alpher.phototime.ui.nav.AppRoute
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import com.alpher.phototime.ui.viewer.PhotoViewer
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 默认扫整个内部存储：相册是按文件夹分的，扫 DCIM 会漏掉 Pictures/WeChat、Download 这些。
 * 索引只 stat 不读 EXIF，多扫几个目录的代价可以忽略。
 */
private fun defaultRoot(): String = Environment.getExternalStorageDirectory().absolutePath

/**
 * 屏幕四角的物理圆角半径（px）。
 *
 * API 31 起才能直接问系统（`Display.getRoundedCorner`）。拿不到就返回 0 ——
 * 那时候离场页就是直角，不比改之前更差，只是少了这一点圆角。
 */
private fun screenCornerRadiusPx(ctx: Context): Float {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0f
    return runCatching {
        val d = (ctx as? Activity)?.display ?: return 0f
        listOf(RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT)
            .map { d.getRoundedCorner(it)?.radius ?: 0 }
            .max()
            .toFloat()
    }.getOrDefault(0f)
}


/**
 * 新页进场曲线的四个控制点：**两端都软、中间走完大半**。
 *
 * 取值（x=时间进度，y=位置进度）大致是 25% → 19%、50% → 50%、75% → 81%。
 *
 * 为什么不是"起步快 + 长尾巴"：那样倒过来播就是"前 200ms 几乎不动、最后一下抽走"，
 * 前进和返回会**看起来时长不一样**（其实都是 420ms，但一个前段就走完、一个前段不动）。
 * 现在这条满足 `P2 = 1 − P1`，是**自逆**的：
 *
 *     反向曲线 = 同一条曲线（下面 PageExitEase 算出来就是它自己）
 *
 * 于是 A→B 和 B→A 不只是互为逆过程，节奏也逐帧相同，观感上的"时长"必然一致。
 */
private const val ENTER_X1 = 0.34f
private const val ENTER_Y1 = 0.08f
private const val ENTER_X2 = 0.66f
private const val ENTER_Y2 = 0.92f

private val PageEnterEase = CubicBezierEasing(ENTER_X1, ENTER_Y1, ENTER_X2, ENTER_Y2)

/**
 * 离场曲线 —— **进场曲线的严格时间反演**（控制点 180° 中心对称：
 * `(x1,y1,x2,y2) → (1−x2, 1−y2, 1−x1, 1−y1)`）。
 *
 * 因为上面那条是自逆的，这里算出来和 PageEnterEase **是同一个函数** ——
 * 这正是"两个方向节奏完全一致"的来源，不是巧合。
 */
private val PageExitEase = CubicBezierEasing(
    1f - ENTER_X2, 1f - ENTER_Y2,
    1f - ENTER_X1, 1f - ENTER_Y1
)

/**
 * 页面切换动画时长（ms）。
 *
 * 320ms：iOS push/pop 是 350ms 量级，Android 系统转场 300ms 上下。
 * 之前给到 420ms 在真机上明显"拖沓"——两层错开的位移一旦变慢，
 * 观感就从"推过去"变成"慢慢挪"。
 */
private const val NAV_MS = 320

/**
 * 换页时"后面那一页被推走多远"（占屏宽比例）。
 *
 * iOS 的 push/pop 就是这个量级：上层页走满一屏，下面那页只被推走大约三成并压暗。
 * 让得太少（1/8）看不出两层在错开，像一整块在平移；太多又会抢上层的戏。
 */
private const val PARALLAX = 0.30f

/**
 * 被推走那一层的压暗强度（纯黑 25%）。
 *
 * 8% 在真机上几乎看不出来，两层"错开"的层次感就没了。
 */
private const val DIM_ALPHA = 0.25f

/**
 * 「关键词 → 筛选 → 排序 → 分组」一次算完的结果，外加筛选条要用的各项计数。
 *
 * 打成一个快照是为了让下游只依赖**一份**数据：网格用 [ordered]/[groups]，
 * 筛选条用 [counts]，关键词条用 [keywordBase]，三处口径永远一致。
 */
private class OrderSnapshot(
    /** 关键词收窄后的全量（筛选条的数字按它算） */
    val keywordBase: List<PhotoItem>,
    /** 再按筛选条件过滤、排好序的（网格用） */
    val ordered: List<PhotoItem>,
    /** 按表头分好的组（不分组时是一组空 key） */
    val groups: List<Pair<String, List<PhotoItem>>>,
    /** 筛选条上各档的数字 */
    val counts: Map<PhotoFilter, Int>,
    /** 内容指纹：任何一张被换掉/增删都会变，给下游当 remember 的 key 用 */
    val print: Int
)

/**
 * 算上面那份快照，但**只在内容真的变了的时候才算**。
 *
 * 这条链在一万张时大概 20–30ms：一次排序（约 130 万次比较）、一次分组
 * （每张算一个日期串）、五次计数。而 AppScreen 会因为任何一点状态变化重组 ——
 * 勾选一张、批量写入的进度跳一格、弹出个提示 —— 每次都重算一遍，
 * 就是"照片一多就卡"的主因。
 *
 * 判断"照片变了"：`photos` 是 SnapshotStateList，元素是不可变的 data class，
 * 改一张必然是**换掉元素**（`photos[i] = copy(...)`）或增删。所以对元素的
 * `identityHashCode` 折一遍就够了 —— 一万张约 50µs，比重新排序便宜两个数量级。
 *
 * 为什么不用 `derivedStateOf`：它只在登记到依赖时才重算，这条链嵌得深，
 * 某一环没登记上就会永远停在空表（这个坑之前踩过，表现为"相册显示为空"）。
 * `remember` + 值指纹没有这个失效模式 —— 指纹变了就一定重算。
 */
private class SimRankMemo {
    var albumKey: String? = null
    var desc: Boolean = true
    var epoch: Int = 0
    var ranks: Map<String, Int> = emptyMap()
    var sigPaths: Set<String> = emptySet()

    fun resolve(
        filtered: List<PhotoItem>,
        albumKey: String,
        desc: Boolean,
        epoch: Int
    ): Map<String, Int> {
        val needRecompute = this.albumKey != albumKey ||
            this.desc != desc ||
            this.epoch != epoch ||
            filtered.any { it.path !in ranks || (it.visualSig != null && it.path !in sigPaths) }
        if (needRecompute) {
            this.albumKey = albumKey
            this.desc = desc
            this.epoch = epoch
            this.ranks = VisualSimilarity.computeGlobalClusterRanks(filtered, desc = desc)
            this.sigPaths = filtered.mapNotNullTo(HashSet(filtered.size * 2)) {
                if (it.visualSig != null) it.path else null
            }
        }
        return ranks
    }
}

@Composable
private fun rememberOrder(
    photos: List<PhotoItem>,
    keywordKeys: List<String>,
    filters: Set<PhotoFilter>,
    sortKey: SortKey,
    newestFirst: Boolean,
    groupMode: GroupMode,
    similarityAnchorPath: String? = null,
    albumKey: String = "",
    simRankEpoch: Int = 0,
    simMemo: SimRankMemo? = null
): OrderSnapshot {
    // 顺序敏感、身份敏感：换元素、增删、重排都会变
    var print = photos.size
    for (p in photos) print = print * 31 + System.identityHashCode(p)
    return remember(print, keywordKeys, filters, sortKey, newestFirst, groupMode, similarityAnchorPath, albumKey, simRankEpoch) {
        val base = if (keywordKeys.isEmpty()) photos
        else photos.filter { Keyword.matches(it.name, keywordKeys) }
        val filtered = base.filter { PhotoFilter.matchesFilters(it, filters) }
        val ordered = when {
            similarityAnchorPath != null ->
                VisualSimilarity.sortByReference(filtered, similarityAnchorPath, desc = false)
            sortKey == SortKey.SIMILAR -> {
                val ranks = simMemo?.resolve(filtered, albumKey, newestFirst, simRankEpoch)
                    ?: VisualSimilarity.computeGlobalClusterRanks(filtered, desc = newestFirst)
                filtered.sortedBy { ranks[it.path] ?: Int.MAX_VALUE }
            }
            else -> filtered.sortedWith(sortKey.comparator(newestFirst))
        }
        val effectiveGroupMode = if (similarityAnchorPath != null) GroupMode.NONE else groupMode
        val groups = if (effectiveGroupMode != GroupMode.NONE)
            ordered.groupBy { sortKey.groupOf(it, effectiveGroupMode) }.toList()
        else listOf("" to ordered)
        val counts = PhotoFilter.countsFor(base, filters)
        OrderSnapshot(base, ordered, groups, counts, print)
    }
}

/**
 * 页面栈的转场容器：同时渲染「当前页」和「正在离场的那一页」，用**显式 zIndex** 决定谁在上面。
 *
 * 为什么不用 `AnimatedContent`：它的绘制顺序不保证（重复切换后目标页不再排最后），
 * 而"返回时离场的那页在上面、被揭开的那页在下面"正是 iOS 式 push/pop 的前提。
 * 顺序一旦翻，就会出现"A 反而压在 B 上面"。这里层级由数据算出来，永远不会翻。
 *
 * 几何（p = 时间进度，e = `PageEnterEase(p)`，W = 屏宽，K = [PARALLAX]）：
 *
 * ```
 * 前进   新页（上层）：(1−e)·W → 0        旧页（下层）：0 → −K·W，压暗 0 → DIM
 * 返回   离场页（上层）：e·W → 屏外        被揭开那页（下层）：−K·W → 0，压暗 DIM → 0
 * ```
 *
 * 曲线自逆，所以四个位移逐帧互为镜像；压暗跟着位移量走，
 * 观感上永远是"后面那张退后、变暗，前面那张滑上来"。
 *
 * 离场页保留到动画结束才销毁（`leaving = null`），所以它能带着自己的内容滑出去 ——
 * 数据千万别在导航时就清空。
 *
 * ## 保活（[keepAlive]）
 *
 * 页面被压下去之后默认会被销毁，下次返回要**从头组合**：一万张照片的网格就是
 * 重新跑一遍 `entries` 重建 + 几十个格子重组合，那一下正好落在返回动画的第一帧上。
 *
 * 所以允许某一页在被盖住之后**留着不销毁**（`kept`）：它的组合、布局、显示列表全都还在，
 * 返回时只是把它从屏幕外滑回来，一帧都不用重新算。
 *
 * 保活的那页被停在 `-w`（完全移出屏幕外），不是停在 `-0.3w` —— 这是为了**命中测试**：
 * 平移是图层变换，指针坐标会跟着变换，停在屏幕外的节点收不到触摸。
 * 若停在 `-0.3w`，一截还在屏幕里，上层页面没消费的触摸就会漏下去，点一下可能误触网格里的格子。
 * 而 `-w` 到 `-0.3w` 那一下跳变发生在 `p = 0`：此时离场页还完整盖着全屏，看不见。
 *
 * @param state 当前该显示的那一页（路由，或相册的 key）
 * @param forward 这次变化是不是"往里走"（决定谁在上面、往哪个方向走）
 * @param keepAlive 这一页被压到下面之后要不要留着不销毁
 */
@Composable
private fun <T> SlideStack(
    state: T,
    forward: Boolean,
    modifier: Modifier = Modifier,
    keepAlive: (T) -> Boolean = { false },
    content: @Composable (T) -> Unit
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    /** 离场页的左边缘用屏幕物理 R 角，不然移出去时是一条硬直角 */
    val cornerShape = remember(density) {
        with(density) { RoundedCornerShape(screenCornerRadiusPx(ctx).toDp()) }
    }

    var shown by remember { mutableStateOf(state) }
    var leaving by remember { mutableStateOf<T?>(null) }
    /** 被压在下面但**保留着**的那一页（见类注释里的「保活」） */
    var kept by remember { mutableStateOf<T?>(null) }
    var goingForward by remember { mutableStateOf(true) }
    val p = remember { Animatable(1f) }

    LaunchedEffect(state) {
        if (state == shown) return@LaunchedEffect
        // 上一次还没播完就又切了：直接定格结束，避免同时存在三层
        if (p.value < 1f) p.snapTo(1f)
        goingForward = forward
        // 目标页正好是保活的那一页（这次是返回）：它已经在组合里、也画好了，
        // 直接把它"提"成当前页，不需要任何重新组合。
        val reviving = kept != null && kept == state
        val old = shown
        leaving = old
        shown = state
        if (reviving) kept = null
        p.snapTo(0f)
        p.animateTo(1f, tween(NAV_MS, easing = LinearEasing))
        leaving = null
        // 动画收尾时才决定留谁：刚被压下去的这页允许保活就留它；
        // 否则（比如从详情页又进了地图）保留原来那张仍然有效的
        kept = old.takeIf { it != shown && keepAlive(it) }
            ?: kept?.takeIf { it != shown && keepAlive(it) }
    }

    Box(modifier.fillMaxSize()) {
        // 谁画在上面完全由下面的 zIndex 决定，不靠顺序
        val layers: List<T> = buildList {
            kept?.takeIf { it != shown && it != leaving }?.let { add(it) }
            leaving?.let { add(it) }
            add(shown)
        }
        layers.forEach { layerState ->
            val isLeaving = leaving != null && layerState == leaving
            val isKept = layerState == kept && !isLeaving && layerState != shown
            // 返回时离场页在上层（它本来就是盖在另一页上的那张）；前进时反过来。
            // 保活的那页永远在最底下。
            val z = when {
                isKept -> -1f
                isLeaving -> if (goingForward) 0f else 2f
                else -> 1f
            }
            key(layerState) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(z)
                        // 位移只在绘制阶段算：每帧只更新图层属性，不重组、也不重画整页内容
                        .graphicsLayer {
                            val w = size.width.toFloat()
                            val e = PageEnterEase.transform(p.value)
                            translationX = when {
                                // 保活的页停在屏幕外：触摸够不到它，也不会浪费 GPU 画它
                                isKept -> -w
                                isLeaving && goingForward -> -PARALLAX * w * e   // 旧页往左让出
                                isLeaving -> e * w                               // 返回：这页往右移出
                                goingForward -> (1f - e) * w                     // 新页从右边推进来
                                else -> -PARALLAX * w * (1f - e)                 // 返回：被揭开那页归位
                            }
                        }
                        // 每一页**始终**是圆角（不管在动还是停着），弧度和屏幕物理 R 角一致；
                        // 而且必须放在位移**里面**：这样弧线跟着页面一起走，
                        // 放在外面的话裁剪框钉在屏幕上，移出去的那条边还是直角。
                        .clip(cornerShape)
                        // 整屏一起动的关键：每一页自己带一层铺满窗口（含状态栏、导航栏后面）的底色。
                        // 少了这一层，滑动时露出来的就是窗口底色 —— 像"只有内容在动、状态栏没动"。
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    content(layerState)

                    // 压暗单独做一层，**只在图层的 alpha 上动**。
                    //
                    // 以前是 `drawWithContent { drawContent(); drawRect(黑) }`：那个 lambda 里读
                    // `p.value`，会让整页每一帧都重新绘制一遍（三十来个格子 + 文字 + 圆角裁剪），
                    // 两页加起来很容易超过 8ms 的帧预算 —— 这就是返回动画"一顿一顿"的另一半原因。
                    // 换成图层 alpha 之后，内容只录一次显示列表，每帧只改一个图层属性。
                    //
                    // 顺序要紧：`graphicsLayer` 必须写在 `background` **前面** ——
                    // 图层只包住它后面的绘制内容，放反了黑块就不在图层里，alpha 也管不到它。
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                val e = PageEnterEase.transform(p.value)
                                alpha = when {
                                    isKept -> DIM_ALPHA
                                    isLeaving && goingForward -> DIM_ALPHA * e
                                    !isLeaving && !goingForward -> DIM_ALPHA * (1f - e)
                                    else -> 0f
                                }
                            }
                            .background(Color.Black)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(hasAccess: Boolean, onRequestAccess: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    /**
     * 手势条（那条小白条）盖住的高度。
     *
     * 界面现在一律画到屏幕最底下，只在**内容留白**里让出这一段 ——
     * 要是像以前那样让 Scaffold 把整条导航栏高度从内容里扣掉，
     * 手势条后面就是一块纯页面背景，看上去就像「没沉浸、多了一条白条」。
     */
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // ---- 导航栈 ----
    // 一个 20 行的返回栈，而不是 navigation-compose。两个原因：
    // 1) 它的 NavHost 会把导航图按 builder 闭包缓存，而闭包捕获了每帧重算的
    //    ordered / viewerItems 这类派生值 —— 图会被反复重建；`setGraph` 又是用 `==`
    //    比较图实例的，重建就会走「换图」那条路，把返回栈按新图重排。
    // 2) 这里要的只有「压栈 / 出栈 / 栈顶是谁」，深链、转场、按 entry 分 ViewModel 都用不上。
    // 对象参数（照片、计划）本来就放在下面的状态里，路由只表示「去哪一页」。
    val backStack = remember { mutableStateListOf(AppRoute.GALLERY) }
    val currentRoute = backStack.last()

    /**
     * 这次切换是"往里走"还是"往外退"。
     *
     * [AnimatedContent] 只知道 from/to 两个路由，不知道用户是点进来的还是按返回退出去的 ——
     * 同一对路由两个方向都可能出现（详情页 ⇄ 地图）。方向只有**发起导航的那一处**知道，
     * 所以在这里记一个标记：go = 前进，back / popTo = 返回。
     */
    var navForward by remember { mutableStateOf(true) }

    /** 同页不重复入栈：连点两下「设置」不会叠出两层 */
    fun go(route: String) {
        if (backStack.last() != route) {
            navForward = true
            backStack.add(route)
        }
    }

    fun back() {
        if (backStack.size > 1) {
            navForward = false
            backStack.removeAt(backStack.lastIndex)
        }
    }

    /** 一路退到某一页（含它自己）：批量写完位置要把补全面板一起关掉 */
    fun popTo(route: String) {
        val idx = backStack.indexOfLast { it == route }
        navForward = false
        while (backStack.size > (if (idx > 0) idx else 1)) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    // 系统返回：栈里还有页面就出栈。栈底不拦 —— 网格页自己那个
    // BackHandler 要先把「相册内 / 多选态」退掉，交给它。
    BackHandler(enabled = backStack.size > 1) { back() }

    // ---- 配置 ----
    var rootPath by remember { mutableStateOf(defaultRoot()) }
    var columns by remember { mutableStateOf(MIN_COLUMNS) }
    /** 排序方向：true = 从新到旧（也就等于「降序」）；具体按什么排看 [sortKey] */
    var newestFirst by remember { mutableStateOf(true) }
    /** 当前排序方式：添加时间 / 拍摄时间 / 文件名称 / 文件大小 / 相似程度 */
    var sortKey by remember { mutableStateOf(SortKey.SHOT) }
    /** 非空时处于「以指定照片为基准按相似程度排序」模式 */
    var similarityAnchorPath by remember { mutableStateOf<String?>(null) }
    var simAnalyzing by remember { mutableStateOf(false) }
    var simDone by remember { mutableStateOf(0) }
    var simTotal by remember { mutableStateOf(0) }
    var simJob by remember { mutableStateOf<Job?>(null) }
    var simCancelledAlbumKey by remember { mutableStateOf<String?>(null) }
    val failedVisualSigPaths = remember { HashSet<String>() }
    var simRankEpoch by remember { mutableStateOf(0) }
    val simRankMemo = remember { SimRankMemo() }

    // ---- 相册索引（只 stat，不读 EXIF）----
    var albums by remember { mutableStateOf<List<AlbumEntry>>(emptyList()) }
    var hiddenAlbums by remember { mutableStateOf(AlbumStore.loadHiddenAlbums(ctx)) }
    var indexing by remember { mutableStateOf(false) }
    var indexInfo by remember { mutableStateOf("") }
    var indexed by remember { mutableStateOf(false) }

    // ---- 当前相册 ----
    var currentAlbum by remember { mutableStateOf<AlbumEntry?>(null) }
    var loadingAlbum by remember { mutableStateOf(false) }
    /**
     * 用户**主动下拉**才置 true。
     *
     * 下拉刷新的转圈不能直接绑在 loadingAlbum / indexing 上 —— 首次进相册也会把它们置 true，
     * 于是界面中间一个转圈、顶部又挂一个下拉圈，两个圈同时转。
     */
    var pullIndex by remember { mutableStateOf(false) }
    var pullAlbum by remember { mutableStateOf(false) }
    // 加载结束就收起下拉圈（无论前后台哪一种结束信号）
    LaunchedEffect(indexing) { if (!indexing) pullIndex = false }
    LaunchedEffect(loadingAlbum, currentAlbum?.path) {
        if (!loadingAlbum) pullAlbum = false
    }
    var loadedAll by remember { mutableStateOf(false) }
    /** 轻量重扫相册目录（只为了首页的封面/张数）在跑，别和 startIndex 抢着写 albums */
    var albumScanBusy by remember { mutableStateOf(false) }

    /**
     * 所有**已加载**相册的照片都放这一个列表里。
     * 换相册不清空 —— 这样在 A 相册设过的方案、勾选状态，切到 B 再回来还在。
     */
    val photos = remember { mutableStateListOf<PhotoItem>() }
    /**
     * 缓存里每条路径对应的文件 mtime。
     *
     * 增量对账只拿它跟磁盘比：一样就说明文件没动过，直接复用内存里的对象，不读 EXIF。
     */
    val cacheMtime = remember { HashMap<String, Long>() }
    /** 已完整读完或来自磁盘完整缓存的相册目录（区别于中途暂停的部分进度） */
    val completedAlbums = remember { HashSet<String>() }
    /** 切换相册时被暂停的旧相册队列：当前相册完成后自动后台续传 */
    val pausedAlbumQueue = remember { ArrayList<AlbumEntry>() }
    /** 用户主动打开过「全部照片」且尚未全部加载完时为 true，切到单相册加载完后会自动续传剩余相册 */
    var wantLoadAll by remember { mutableStateOf(false) }
    /** 当前正在 IO 扫描的相册路径（包含静默 stat 对账） */
    var activeAlbumPath by remember { mutableStateOf<String?>(null) }
    /** 需要展示顶部进度条的相册路径：已缓存相册仅静默 stat 时不置位，真正需要读 EXIF 或主动加载时才置位 */
    var progressAlbumPath by remember { mutableStateOf<String?>(null) }
    /** 跨线程实时读取当前前台所在的相册（支持中途从静默后台切换为前台流式显示），并用 mutex 串行化 IO 防止新旧相册并发互相覆盖 */
    val syncCtrl = remember {
        object {
            @Volatile var fgAlbumPath: String? = null
            @Volatile var fgIsAll: Boolean = false
            val mutex = Mutex()
        }
    }
    /** 当前对账任务是否属于「全部照片」整批任务 */
    var activeIsAllSync by remember { mutableStateOf(false) }
    /** 写缓存的去抖 Job：连着改十张只写一次盘 */
    var cacheJob by remember { mutableStateOf<Job?>(null) }
    /** 对账 Job：同一时刻只跑一个，新的顶掉旧的（旧快照晚到会把新读到的条目冲掉） */
    var syncJob by remember { mutableStateOf<Job?>(null) }
    /**
     * 每一次对账的序号。
     *
     * 只有**最新那一轮**有资格把 [loadingAlbum] 收掉：旧的 job 被顶掉时也会跑 finally，
     * 不认序号就会出现「新的一轮还在读，圈已经被旧的收了」；反过来，
     * 如果标志在 launch 之前就置位，那么被 cancel 且还没开跑的那一轮永远没人收圈 ——
     * 下拉刷新的转圈就会一直卡在屏幕上。所以置位放协程体内、收圈按序号认人。
     */
    val syncSeq = remember { AtomicLong(0) }

    // ---- 交互状态 ----
    /** 各个相册各自维护筛选条件，切换相册互不串台 */
    val filtersByAlbum = remember { mutableStateMapOf<String, Set<PhotoFilter>>() }
    val filters: Set<PhotoFilter> = currentAlbum?.key?.let { filtersByAlbum[it] } ?: emptySet()
    fun setAlbumFilters(albumKey: String?, next: Set<PhotoFilter>) {
        if (albumKey.isNullOrEmpty()) return
        if (next.isEmpty()) filtersByAlbum.remove(albumKey)
        else filtersByAlbum[albumKey] = next
    }
    /** 文件名关键词（空格分隔多个，AND 匹配）。空串 = 不过滤 */
    var keyword by remember { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    /**
     * 勾选中的照片路径（严格保序）。
     *
     * 之前把 `selected` 塞在每张 PhotoItem 里：长按进多选时要先把整表 copy 一遍清空标记，
     * 一千多张的相册就是一千多次列表写入 + 一千多个对象分配，`LazyGrid` 还要按新列表重建一遍
     * —— 这就是「长按半天没反应」。现在只在下面这一个有序状态里维护，切换一次改一条记录。
     */
    var selectionState by remember { mutableStateOf(OrderedSelection()) }

    /**
     * 传给网格的勾选集合（稳定类型的包装）。
     *
     * `selectionState` 每次变更都是新实例，所以这里
     * `remember(selectionState)` 命中时是**同一个包装**、不命中时是新包装 —— 网格既不会漏刷新，
     * 也不会因为参数不稳定而整块重组。
     */
    val selectedSet = remember(selectionState) {
        SelectedPaths(selectionState.paths, showOrderNumbers = !selectionState.bySelectAll)
    }

    /**
     * 网格的回调集合。实例只建一次，字段在每次重组时刷新（见网格调用点的说明）。
     */
    val gridActions = remember { PhotoGridActions() }

    // ---- 系统回收站 ----
    var trashEntries by remember { mutableStateOf<List<TrashBin.Entry>>(emptyList()) }
    var trashLoading by remember { mutableStateOf(false) }
    var trashWorking by remember { mutableStateOf(false) }
    /** 待确认「彻底删除」的那一批；非 null = 确认框开着 */
    var purgePending by remember { mutableStateOf<List<TrashBin.Entry>?>(null) }
    /** 「导出照片元数据」进度提示标记；弹窗打开由 [exportFieldsDialogOpen] 控制 */
    var exportingSamples by remember { mutableStateOf(false) }
    var exportFieldsDialogOpen by remember { mutableStateOf(false) }
    var selectedExportFields by remember { mutableStateOf(LocationSampleExport.DEFAULT_FIELDS) }
    /** 位置样本导出完成后的弹窗数据（含 MediaStore Uri，支持直接系统分享） */
    var exportedSampleNotice by remember { mutableStateOf<Pair<LocationSampleExport.Result, TrailFile.Saved>?>(null) }

    /**
     * 二级页的滚动位置。
     *
     * 全都提到这一层：页面切换时子页会整个离开组合，`ScrollState` 要是留在页面内部，
     * 回来就是个新的 —— 每次都从顶部开始，这就是「返回上一级状态被重置」的主要来源。
     */
    val settingsScroll = rememberScrollState()
    val aboutScroll = rememberScrollState()
    val gpsScroll = rememberScrollState()
    val gpsConfigScroll = rememberScrollState()
    val trashGridState = rememberLazyGridState()
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    /** 内置地图页要打的点；null = 不显示地图 */
    var mapPin by remember { mutableStateOf<MapPin?>(null) }
    var editing by remember { mutableStateOf<Pair<PhotoItem, TimePart>?>(null) }
    var batchEditing by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var progressDone by remember { mutableStateOf(0) }
    var progressTotal by remember { mutableStateOf(0) }
    var outcome by remember { mutableStateOf<Applier.Outcome?>(null) }
    // 单张诊断面板（结构化分段列表）/ 崩溃日志文本；null = 不显示
    var diagReport by remember { mutableStateOf<Diagnose.Report?>(null) }
    var diagText by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var deletePending by remember { mutableStateOf<List<PhotoItem>?>(null) }
    var deleting by remember { mutableStateOf(false) }

    // ---- 相册封面 / 创建相册 / 移动与复制 / 修改即另保存 ----
    var customCovers by remember { mutableStateOf(AlbumStore.loadCovers(ctx)) }
    var customAlbumOrder by remember { mutableStateOf(AlbumStore.loadAlbumOrder(ctx)) }
    var createdAlbumDirs by remember { mutableStateOf(AlbumStore.loadCreatedAlbums(ctx)) }
    var saveAsAlbums by remember { mutableStateOf(AlbumStore.loadSaveAsAlbums(ctx)) }
    var coverPickerAlbum by remember { mutableStateOf<AlbumEntry?>(null) }
    var lastCoverPickerAlbum by remember { mutableStateOf<AlbumEntry?>(null) }
    coverPickerAlbum?.let { lastCoverPickerAlbum = it }
    var albumMoreMenuOpen by remember { mutableStateOf(false) }
    var createAlbumOpen by remember { mutableStateOf(false) }
    var createAlbumName by remember { mutableStateOf("") }
    var transferPending by remember { mutableStateOf<Pair<List<PhotoItem>, MediaTransfer.Mode>?>(null) }
    var transferring by remember { mutableStateOf(false) }

    // ---- 批量重命名 ----
    var renameOpen by remember { mutableStateOf(false) }
    // 模板放在这里而不是对话框里：关掉再打开还是上次那个写法
    var renameTemplate by remember { mutableStateOf(RenameTemplate.DEFAULT) }
    var renaming by remember { mutableStateOf(false) }

    // ---- 位置补全 ----
    // 参数留在外层：调过一次速度阈值，下次打开还是那一档
    var gpsParams by remember { mutableStateOf(GpsCluster.Params()) }
    // 「拍摄位置」前后邻近位置上限，与「位置选点」的 gpsParams.nearbyContextMaxTotal 独立维护
    var pinNearbyMaxTotal by remember { mutableStateOf(4) }
    /**
     * 推断时参照哪些照片。
     *
     * 默认使用「全部相册」联合锚点（例如主摄+手机互补），同时自动屏蔽截屏与社交下载目录。
     */
    var gpsScope by remember { mutableStateOf(GpsScope.ALL) }
    var gpsPlan by remember { mutableStateOf<GpsCluster.Plan?>(null) }
    /** 恢复原始数据后自增：详情页靠它重读「有没有备份」，把菜单项撤掉 */
    var backupEpoch by remember { mutableStateOf(0) }
    /** 回到前台时自增：通知已打开的照片详情页重扫当前文件磁盘 EXIF/mtime */
    var viewerRefreshEpoch by remember { mutableStateOf(0) }
    val refreshingPhotoPaths = remember { HashSet<String>() }

    /**
     * 相册切换用的 key：`""` = 相册列表，其余 = `AlbumEntry.key`（"全部照片" 为 `"@all"`，单相册为目录路径）。
     *
     * 与 [filtersByAlbum] 保持同一套 key，确保切换相册与「全部照片」筛选项读写一致且不与根目录同名相册冲突。
     */
    val albumKey = currentAlbum?.key ?: ""

    /**
     * 见过的相册（key → AlbumEntry）。
     *
     * 离场的那一帧还要按自己那本相册渲染：切走之后 `currentAlbum` 已经是 null / 另一本了，
     * 光靠它拿不到旧的那本。这里留一份引用，离场页才画得出来。
     */
    val albumMemo = remember { HashMap<String, AlbumEntry>() }
    currentAlbum?.let { albumMemo[it.key] = it }

    var gpsWorking by remember { mutableStateOf(false) }
    var locMenuOpen by remember { mutableStateOf(false) }
    /** 排序方式菜单（顶部那个箭头按钮） */
    var sortMenuOpen by remember { mutableStateOf(false) }

    // ---- 给单张照片补位置 ----
    // 详情页点「设置位置」直接进「位置选点」地图，中间不再有中间页。
    // 旧的单点选点模式（pickTarget / pickCenter）已无入口，v2.26 一并删除。
    // 待确认「清空位置」的那张。删坐标是改原图且不可撤销，必须问一次
    var clearLocPending by remember { mutableStateOf<PhotoItem?>(null) }
    // 待确认「还原位置」的那张（原图备份带有原生位置，且当前位置被修改过）
    var restoreLocPending by remember { mutableStateOf<PhotoItem?>(null) }
    // 「清空本相册全部推断位置」要清的那批；非 null = 确认框开着
    var clearAllPending by remember { mutableStateOf<List<PhotoItem>?>(null) }
    /** 「清除本相册的位置」确认框里的两个勾选：推断默认不勾，手动默认不勾 */
    var clearPickInferred by remember { mutableStateOf(false) }
    var clearPickManual by remember { mutableStateOf(false) }

    // ---- 位置预览 ----
    /**
     * 逐条预览的滚动位置。
     *
     * 仍然放在这一层：切页时目的地会离开组合，滚动状态留在页面内部就是全新的。
     * 返回栈只解决「从哪来回哪去」，不替我们保存这个 state。
     */
    val previewListState = rememberLazyListState()
    /** 落点预览要画的点；非 null = 地图页有东西可画 */
    var gpsDots by remember { mutableStateOf<List<MapDot>?>(null) }
    /**
     * 地图足迹的线；非 null = 足迹页有东西可画。
     *
     * 存在这一层而不是页面内部：从足迹点进照片详情是压栈，返回时这一页要原样渲染，
     * 状态留在页面里会被销毁，回来就是一片空白地图。
     */
    var trailTrack by remember { mutableStateOf<TrailTrack.Track?>(null) }
    /** 位置选点的依据图；非 null = 该页有数据 */
    var gpsEvidence by remember { mutableStateOf<GpsEvidence.Evidence?>(null) }

    // ---- 选择位置 ----
    /** 「选择位置」正在处理的那张；非 null = 页面开着 */
    var positionTarget by remember { mutableStateOf<PhotoItem?>(null) }
    /** true = 从详情页长按位置卡片进入「修改位置」；false = 「添加位置」 */
    var positionModifying by remember { mutableStateOf(false) }
    /** 「修改位置」模式下拍摄时间前后邻近带坐标照片（数量受 pinNearbyMaxTotal 控制） */
    var positionNearby by remember { mutableStateOf<List<GpsEvidence.RefPoint>>(emptyList()) }
    /** 页面打开时的落点：用户改过的 override > 照片现有坐标 > 算法值 */
    var positionAuto by remember { mutableStateOf<GeoPoint?>(null) }
    /**
     * 纯算法值（参考图推出来的），和「照片现在有什么坐标」无关。
     *
     * `重置` 要回到它、确认时要用它判断「用户有没有真的动过指针」：
     * - 没动、而且这就是算法值 → 写 `INFERRED_*`，算推断；
     * - 动了 → 写 `MANUAL_PICK`，才是手动选点。
     */
    var positionAlgo by remember { mutableStateOf<GeoPoint?>(null) }
    /** 用户当前选中的位置；null = 还没选 */
    var positionDraft by remember { mutableStateOf<GeoPoint?>(null) }
    /**
     * 没坐标也没参考照片时的地图初始视野。
     *
     * 直接落 DEFAULT_CENTER（北京）会让人从零开始长途平移 —— 拿相册里第一张带坐标的
     * 照片当参照，至少落在这一趟旅行经过的地方。
     */
    var positionHint by remember { mutableStateOf<GeoPoint?>(null) }
    /**
     * 用户在地图上拖出来的位置（按照片路径）。
     *
     * 只存在内存里：拖是「这一次写什么」的修正，不改推断结果本身。
     * 清过位置或重扫相册后要作废 —— 那些照片的锚点已经变了，旧的调整没有意义。
     */
    val gpsOverrides = remember { mutableStateMapOf<String, GeoPoint>() }
    /**
     * 逐条预览里多选出来、准备设成同一地点的那一批。
     *
     * 非 null 时地图选点页改走「批量」模式：不再显示单张的依据，确认后把同一个坐标
     * 写给这一批。放在这里而不是预览页内部，是因为选点页是另一个 route ——
     * 预览页一离开组合，它自己的状态就没了。
     */
    var positionBatch by remember { mutableStateOf<List<PhotoItem>?>(null) }
    /** 当选点页已打开且从其中的参考缩略图进详情再开选点页时，暂存下层选点会话以免串单 */
    val pickSessionStack = remember { mutableStateListOf<PickSession>() }
    /**
     * 逐条预览当前的筛选条件与排序方式（空集合即全部显示）。
     *
     * 提到这里而不是留在预览页内部：点开一张照片再返回时，刚选好的筛选与排序保持原样。
     */
    var previewFilters by remember { mutableStateOf(PreviewFilterState(status = PreviewStatusFilter.AUTO)) }
    var previewSort by remember { mutableStateOf(PreviewSort.TIME) }
    var previewSortDesc by remember { mutableStateOf(PreviewSort.TIME.descFirst) }
    var previewReturnAnchor by remember { mutableStateOf<PreviewReturnAnchor?>(null) }
    /**
     * 详情页正在浏览的集合（照片路径）。
     *
     * null = 跟着网格的 [ordered] 走；非 null = 从逐条预览的某一组、
     * 或核对地图的缩略图点进来 —— 这时左右滑动只在这一批里翻，
     * 而不是悄悄换成整个相册（那会让用户翻着翻着发现照片全变了）。
     *
     * 存路径而不是 PhotoItem：photos 里的对象会因为改时间、改位置被整条替换，
     * 存快照的话详情页会一直显示旧值。
     */
    var viewerPaths by remember { mutableStateOf<List<String>?>(null) }
    /** 进度对话框的标题（补位置和清位置共用一套进度） */
    var progressTitle by remember { mutableStateOf("正在写入位置") }

    /** 节流进度回报：大批量操作时避免向主线程消息队列连续投递上千条 Runnable */
    fun createProgressReporter(totalItems: Int): (Int, Int) -> Unit {
        if (totalItems <= 1) return { _, _ -> }
        var lastPostAt = 0L
        return { done, total ->
            val now = SystemClock.uptimeMillis()
            if (done >= total || done <= 1 || now - lastPostAt >= 25L) {
                lastPostAt = now
                mainHandler.post {
                    progressDone = done
                    progressTotal = total
                }
            }
        }
    }

    /**
     * 整体偏移已移除；自动模式下**不再让修改时间跟随拍摄时间**。
     *
     * v2.16 的硬规矩：只有用户在「设置时间」里手动填了修改时间（或手动勾了批量里的
     * 「跟随」），文件 mtime 才会变。其余任何操作 —— 只改拍摄时间、设位置、清位置 ——
     * 都必须保持原来的修改时间。固定传 false 就是这条规矩的落点。
     */
    fun targetOf(p: PhotoItem): TargetTimes =
        TimeResolver.resolve(p, 0L, followShot = false)

    /**
     * 暗色悬浮 Toast（#14161A 92% 透明度，10dp 圆角，13sp 白字）。
     */
    var toastData by remember { mutableStateOf<AppToastData?>(null) }
    var toastSeq by remember { mutableStateOf(0L) }
    fun toast(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        val dur = when {
            actionLabel != null -> 2500L
            text.length > 20 -> 2000L
            else -> 1300L
        }
        toastData = AppToastData(++toastSeq, text, actionLabel, onAction, dur)
    }

    /**
     * 把当前清单写进缓存（去抖 800ms）。
     *
     * 读 EXIF 是整条链最贵的一步；缓存让「下次打开 app」直接有内容，
     * 之后只用 mtime/大小对账，只有变过的文件才重读。
     */
    fun saveCache() {
        cacheJob?.cancel()
        cacheJob = scope.launch {
            delay(800)
            // 仅在主线程做轻量浅拷贝，过滤与全量序列化全部放到后台 IO 线程
            val doneDirs = completedAlbums.toHashSet()
            val allPhotos = photos.toList()
            withContext(Dispatchers.IO) {
                val snapshot = allPhotos.filter { it.dirPath in doneDirs }
                PhotoCache.save(ctx, snapshot)
            }
        }
    }

    /** 为「拍摄位置」收集目标照片前后总共最多 X 张（前后各占一半）带有效位置的照片 */
    fun buildPinNearby(item: PhotoItem, maxTotal: Int): List<GpsEvidence.RefPoint> {
        val samples = photos.asSequence()
            .filter { !it.isVideo && it.exifTime != null }
            .mapNotNull { p ->
                val ov = gpsOverrides[p.path]
                val gp = ov ?: p.params.lat?.let { la -> p.params.lon?.let { lo -> GeoPoint(la, lo) } }
                val validGeo = gp?.takeIf { it.isValid } ?: return@mapNotNull null
                GpsCluster.Sample(
                    key = p.path,
                    time = p.exifTime,
                    geo = validGeo,
                    offset = p.params.offsetOriginal,
                    isAnchorCandidate = true
                )
            }
            .toList()
        return GpsEvidence.nearbyForPin(
            targetKey = item.path,
            targetTime = item.exifTime ?: item.displayTime,
            targetOffset = item.params.offsetOriginal,
            samples = samples,
            maxTotal = maxTotal
        )
    }

    /**
     * 把详情页的坐标交给地图。
     *
     * 传的始终是 EXIF 原值（WGS-84）—— 高德要的 GCJ-02 由 MapStage / MapLaunch 各自转，
     * 不在这里转，因为 GPX 导出用的是 WGS-84，两边共用一个不转换的原值最不容易搞错。
     */
    fun openMap(item: PhotoItem) {
        val lat = item.params.lat ?: return
        val lon = item.params.lon ?: return
        val g = GeoPoint(lat, lon)
        if (!g.isValid) {
            message = "GPS 是 0,0，不是真实位置"
            return
        }
        mapPin = MapPin(
            label = item.name,
            wgs = g,
            subtitle = item.displayTime?.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            path = item.path,
            nearby = buildPinNearby(item, pinNearbyMaxTotal)
        )
        go(AppRoute.MAP_PIN)
    }

    /**
     * 打开「地图足迹」：把带坐标的照片按拍摄时间连成线，直接画在内置地图上。
     *
     * 这里以前是导出 GPX 文件 —— 菜单上写着「地图上看足迹」，点下去却落一个文件，
     * 还得再找别的 app 打开。现在同一份数据直接画出来；真要带走，
     * 足迹页底部还有一个「导出 GPX」，用同一套数据生成，不用来回切。
     */
    fun openTrail(items: List<PhotoItem>, title: String) {
        val photos = items.mapNotNull { p ->
            val lat = p.params.lat ?: return@mapNotNull null
            val lon = p.params.lon ?: return@mapNotNull null
            val g = GeoPoint(lat, lon)
            if (!g.isValid) return@mapNotNull null
            TrailTrack.Photo(
                key = p.path,
                name = p.name,
                wgs = g,
                // 只信 EXIF 时间，没有才退到文件时间：足迹是时间轴，不能乱
                time = p.exifTime ?: p.mediaModify
            )
        }
        val track = TrailTrack.of(photos, title)
        if (track.isEmpty) {
            toast("相册里没有带位置的照片")
            return
        }
        trailTrack = track
        // 每次从列表进来都重新 fit：足迹是一条新线，不该继承上次的镜头
        MapCameraMemo.clear()
        go(AppRoute.TRAIL)
    }

    /**
     * 把一批照片导成 GPX，给两步路 / Google Earth 看。
     *
     * 不带自己的滤镜：调用方传什么就导什么（这里是「当前相册 ∩ 当前筛选」）。
     * 视频没有 EXIF GPS，`params.lat` 恒为 null，会被自动略过，不用单独判。
     */
    fun exportTrail(items: List<PhotoItem>, title: String) {
        val pts = items.mapNotNull { p ->
            val lat = p.params.lat ?: return@mapNotNull null
            val lon = p.params.lon ?: return@mapNotNull null
            if (!GeoPoint(lat, lon).isValid) return@mapNotNull null
            TrackPoint(
                name = p.name,
                lat = lat,
                lon = lon,
                time = p.exifTime ?: p.mediaModify,
                // 海拔在界面上是 "43 m" 这种字符串，导出要数字；"—"（含缓存里的 0 m / "-"）转不出数字 → 不写 <ele>
                altitudeMeters = ParamsFormat.altitudeDisplay(p.params.altitude)
                    ?.removeSuffix("m")?.trim()?.toDoubleOrNull(),
                offset = p.params.offsetOriginal
            )
        }
        if (pts.isEmpty()) {
            message = "相册里没有带位置的照片"
            return
        }
        val fileName = TrailExport.fileName(title)
        scope.launch {
            val r = TrailExport.gpx(title, pts, ZoneId.systemDefault(), Instant.now())
            val saved = withContext(Dispatchers.IO) { TrailFile.save(ctx, fileName, r.xml) }
            message = if (saved == null) "导出失败" else "已导出 ${r.used} 个点 → ${java.io.File(saved).name}"
        }
    }

    val album = currentAlbum

    /**
     * 当前相册里的照片（相册列表页为空）。
     *
     * 曾经试过 `derivedStateOf` 缓存这份过滤，结果相册会**显示为空**：
     * 派生状态只在登记到依赖时重算，而这条链（photos → albumPhotos → keywordBase →
     * ordered → groups）嵌套太深，某一环没登记上就永远停在空表。性能收益抵不上这个风险，
     * 现在老老实实现算 —— 卡顿的真正来源（长按把整表 copy 一遍）已经用选中集合解决了。
     */
    val albumPhotos: List<PhotoItem> = when {
        album == null -> emptyList()
        album.isAll -> if (hiddenAlbums.isEmpty()) photos else photos.filter { it.dirPath !in hiddenAlbums }
        else -> photos.filter { it.dirPath == album.path }
    }

    /**
     * 上面那份的别名。
     *
     * 相册页里用同名局部变量 `albumPhotos` 做了遮蔽（为了离场那一帧取旧相册的数据），
     * 而"当前相册"这一页本身想直接复用外面这份 —— 起个不同的名字才引用得到。
     */
    val outerAlbumPhotos: List<PhotoItem> = albumPhotos

    fun isSaveAs(item: PhotoItem): Boolean =
        AlbumStore.shouldSaveAsFor(item.dirPath, currentAlbum?.key, saveAsAlbums)

    // ---------------------------------------------------------------- 位置补全

    /**
     * 用当前相册构建聚类结果。
     *
     * 视频不参与：它的坐标存在 MP4 的 `©xyz` 里，改写会让后面所有 box 的偏移整体移动，
     * 属于重写容器的活，这一版不做。混进来只会让「能补 N 张」这个数字虚高。
     */
    /**
     * 参与推断的样本：**整个相册**，排除视频。
     *
     * 抽出来是因为「生成计划」和「逐张核对地图」必须用同一份样本。
     * 核对图要按 key 查参考照片的坐标与拍摄时间，用当前筛选后的列表会查不到那些锚点。
     */
    fun gpsSamples(): List<GpsCluster.Sample> {
        // 「全部相册」用所有**已加载**的照片：没加载过的相册本来就没读过 EXIF，
        // 硬加进去只会得到一批没有时间的样本，反而把时间轴弄乱。
        val base = if (gpsScope == GpsScope.ALL) photos else albumPhotos
        return base.filter { !it.isVideo }.map { item ->
            val overrideGeo = gpsOverrides[item.path]
            // 坐标来源按可信度排：地图上手动点过但还没写盘的 > 文件里已有的
            val geo = overrideGeo
                ?: if (item.params.lat != null && item.params.lon != null) {
                    GeoPoint(item.params.lat!!, item.params.lon!!)
                } else null
            // 仅原图 GPS 与手动选点参与传播参考；此前自动推算写入的坐标及截屏/社交目录不作参考锚点
            val albumName = item.file.parentFile?.name.orEmpty()
            val manualAnchor = overrideGeo != null || item.params.gpsIsManual
            val isRealAnchor = geo?.isValid == true &&
                (manualAnchor || (!item.params.gpsIsInferred && !GpsCluster.isNonAnchorAlbum(albumName)))
            val anchorAcc = when {
                !isRealAnchor -> 0.0
                manualAnchor -> 15.0
                else -> 25.0
            }
            GpsCluster.Sample(
                key = item.path,
                // 只信 EXIF 时间。mediaModify 可能是导入那一刻，拿它排时间轴会把顺序彻底搞乱
                time = item.exifTime,
                geo = geo,
                offset = item.params.offsetOriginal,
                isAnchorCandidate = isRealAnchor,
                accuracyMeters = anchorAcc,
                isManualAnchor = manualAnchor
            )
        }
    }

    var gpsPlanJob by remember { mutableStateOf<Job?>(null) }
    var refreshOverlayHook: ((GpsCluster.Plan?) -> Unit)? = null

    fun buildGpsPlan(p: GpsCluster.Params): GpsCluster.Plan =
        GpsCluster.plan(gpsSamples(), p)

    fun recomputeGpsPlanAsync(p: GpsCluster.Params = gpsParams, debounceMs: Long = 0L) {
        gpsPlanJob?.cancel()
        val snapshot = gpsSamples()
        gpsPlanJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val computed = withContext(Dispatchers.Default) {
                GpsCluster.plan(snapshot, p)
            }
            gpsPlan = computed
            refreshOverlayHook?.invoke(computed)
        }
    }

    /**
     * 计划被清掉时补算；后台全量相册加载新增照片时同步刷新推算结果。
     */
    LaunchedEffect(currentRoute) {
        val inGpsFlow = currentRoute == AppRoute.GPS ||
            currentRoute == AppRoute.GPS_CONFIG ||
            currentRoute == AppRoute.PREVIEW
        if (inGpsFlow && gpsPlan == null) {
            gpsPlanJob?.cancel()
            gpsPlan = buildGpsPlan(gpsParams)
        }
    }

    LaunchedEffect(photos.size, loadedAll, currentRoute) {
        val inGpsFlow = currentRoute == AppRoute.GPS ||
            currentRoute == AppRoute.GPS_CONFIG ||
            currentRoute == AppRoute.PREVIEW
        if (inGpsFlow && gpsPlan != null && gpsScope == GpsScope.ALL && !gpsWorking) {
            recomputeGpsPlanAsync(gpsParams, debounceMs = 120L)
        }
    }

    /**
     * 坐标/时间/样本变了（写入 / 清除 / 还原）之后重算计划与覆盖层。
     * 即使是从详情页直接进地图选点（`gpsPlan` 尚为 null），只要存在选点/批选/嵌套会话，
     * 也要现算一份计划传给 `refreshOverlayHook`，否则返回上层选点地图时自动推算针不会更新。
     */
    fun refreshGpsPlan() {
        gpsPlanJob?.cancel()
        val hadPlan = gpsPlan != null
        val hasPickContext = positionTarget != null || positionBatch != null || pickSessionStack.isNotEmpty()
        if (!hadPlan && !hasPickContext) {
            refreshOverlayHook?.invoke(null)
            return
        }
        val snapshot = gpsSamples()
        val params = gpsParams
        gpsPlanJob = scope.launch {
            val computed = withContext(Dispatchers.Default) {
                GpsCluster.plan(snapshot, params)
            }
            if (hadPlan || gpsPlan != null) {
                gpsPlan = computed
            }
            refreshOverlayHook?.invoke(computed)
        }
    }

    // ---------------------------------------------------------------- 回收站

    /**
     * 「重扫当前相册」的空引用。
     *
     * Kotlin 的局部函数不能前向引用，而 `refreshAlbum` 依赖后面才定义的
     * `loadAlbum` / `loadAllAlbums`，所以这里先留一个口子，定义好之后再填。
     */
    var reloadCurrent: (() -> Unit)? = null
    var loadAllForGps: (() -> Unit)? = null

    fun reloadTrash() {
        trashLoading = true
        scope.launch {
            trashEntries = withContext(Dispatchers.IO) { TrashBin.list() }
            trashLoading = false
        }
    }

    fun openTrash() {
        reloadTrash()
        go(AppRoute.TRASH)
    }

    /**
     * 在后台线程对受影响相册目录做局部重扫（替代全盘 `scanAlbums`）并校验自定义封面。
     */
    fun mergeAlbumDirsOffMain(
        currentAlbums: List<AlbumEntry>,
        affectedDirs: Set<String>,
        root: File,
        extraEmptyDirs: Set<String>,
        coversSnapshot: Map<String, String>
    ): Pair<List<AlbumEntry>, Set<String>> {
        val scanned = PhotoScanner.scanAlbumDirs(root, affectedDirs, extraEmptyDirs)
        val merged = ArrayList<AlbumEntry>(currentAlbums.size + scanned.size)
        val seen = HashSet<String>(currentAlbums.size * 2)
        for (a in currentAlbums) {
            seen.add(a.path)
            if (a.path in affectedDirs) {
                val updated = scanned[a.path]
                if (updated != null) merged.add(updated)
            } else {
                merged.add(a)
            }
        }
        for ((dirPath, entry) in scanned) {
            if (dirPath !in seen && entry != null) {
                merged.add(entry)
            }
        }
        merged.sortByDescending { it.newestMtime }
        val (withCovers, stale) = AlbumStore.applyCoverOverrides(merged, coversSnapshot)
        if (stale.isNotEmpty()) {
            AlbumStore.clearCovers(ctx, stale)
        }
        return withCovers to stale
    }

    /**
     * 恢复 / 彻底删除。
     *
     * 自己搬文件之后不再有系统确认框：恢复是可逆的，直接做；
     * 彻底删除仍然要问一次（[purgePending]），删了就找不回来。
     */
    fun runTrashAction(action: TrashBin.Action, items: List<TrashBin.Entry>) {
        if (items.isEmpty() || trashWorking || deleting || transferring) return
        purgePending = null
        trashWorking = true
        progressTitle = if (action == TrashBin.Action.RESTORE) "正在恢复" else "正在彻底删除"
        progressDone = 0
        progressTotal = if (items.size > 1) items.size else 0
        val reporter = createProgressReporter(items.size)
        val albumsSnap = albums
        val coversSnap = customCovers
        val root = File(rootPath.trim())
        val extraEmptySnap = createdAlbumDirs

        scope.launch {
            var updatedAlbums: List<AlbumEntry>? = null
            var reloadedCovers: Map<String, String>? = null
            val r = try {
                withContext(Dispatchers.IO) {
                    val res = when (action) {
                        TrashBin.Action.RESTORE -> TrashBin.restore(ctx, items, reporter)
                        TrashBin.Action.PURGE -> TrashBin.purge(items, reporter)
                    }
                    if (action == TrashBin.Action.RESTORE && res.ok > 0) {
                        val failedSet = res.failed.toHashSet()
                        val affectedDirs = items.asSequence()
                            .filter { it.name !in failedSet }
                            .mapNotNull { it.originalPath?.let { p -> File(p).parent } }
                            .toHashSet()
                        if (affectedDirs.isNotEmpty()) {
                            val (withCovers, stale) = mergeAlbumDirsOffMain(
                                albumsSnap,
                                affectedDirs,
                                root,
                                extraEmptySnap,
                                coversSnap
                            )
                            if (stale.isNotEmpty()) {
                                reloadedCovers = AlbumStore.loadCovers(ctx)
                            }
                            updatedAlbums = withCovers
                        }
                    }
                    res
                }
            } finally {
                trashWorking = false
                progressTotal = 0
            }

            if (reloadedCovers != null) customCovers = reloadedCovers!!
            if (updatedAlbums != null) albums = updatedAlbums!!
            val label = if (action == TrashBin.Action.RESTORE) "已恢复" else "已删除"
            if (r.failed.isEmpty()) {
                toast("$label ${r.ok} 项")
            } else {
                message = "$label ${r.ok} 项，失败 ${r.failed.size} 项"
            }
            reloadTrash()
            // 恢复出来的文件要回到相册里，重扫当前目录
            if (action == TrashBin.Action.RESTORE && r.ok > 0) reloadCurrent?.invoke()
        }
    }

    fun openGpsSheet() {
        if (gpsWorking) return
        gpsPlanJob?.cancel()
        gpsPlan = buildGpsPlan(gpsParams)
        go(AppRoute.GPS)
        if (gpsScope == GpsScope.ALL && !loadedAll) {
            loadAllForGps?.invoke()
        }
    }

    /**
     * 参数一改就异步重算：拖动滑块时防抖并放到后台线程，保持滑动顺畅且结果实时同步。
     */
    fun updateGpsParams(p: GpsCluster.Params) {
        if (p == gpsParams) return
        gpsParams = p
        recomputeGpsPlanAsync(p, debounceMs = 80L)
    }

    /**
     * 换参照范围：整份计划重算。
     */
    fun setGpsScope(s: GpsScope) {
        if (s == gpsScope) return
        gpsScope = s
        gpsPlanJob?.cancel()
        if (gpsPlan != null) gpsPlan = buildGpsPlan(gpsParams)
    }

    /**
     * 按文件里的备份（EXIF UserComment）把这一张改回原始状态：
     * 文件名、拍摄时间、修改时间、经纬度四项一起还原。
     *
     * 恢复完必须**重新读一遍文件**：名字、时间、坐标全都变了，拿旧对象逐字段改
     * 很容易漏（比如推断用的 guessTime 也跟着变了）。重新扫描一次最省事。
     */
    fun restoreBackup(item: PhotoItem) {
        if (applying || gpsWorking) return
        applying = true
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                BackupRestore.restore(ctx, item.path, item.isVideo)
            }
            applying = false
            val newPath = r.newPath
            if (!r.ok || newPath == null) {
                message = r.error ?: "恢复失败"
                return@launch
            }

            val fresh = withContext(Dispatchers.IO) {
                val f = File(newPath)
                val scanned = PhotoScanner.scanFiles(ctx, listOf(f to f.extension)).firstOrNull()
                if (scanned != null && newPath == item.path) {
                    scanned.copy(visualSig = item.visualSig)
                } else {
                    scanned
                }
            }
            val idx = photos.indexOfFirst { it.path == item.path }
            if (idx >= 0 && fresh != null) {
                // 恢复原始数据 = 这张彻底回到原样：连「时间计划」一起清掉
                // （重新扫描出来的 fresh 本来就是 AUTO，不必再 copy）
                photos[idx] = fresh
            }

            // 改过名的话路径变了：详情页是按路径找照片的，不换掉这一页会自己退出去
            if (newPath != item.path) {
                viewerPaths = viewerPaths?.map { if (it == item.path) newPath else it }
                gpsOverrides.remove(item.path)
                cacheMtime.remove(item.path)
                ImageLoader.invalidate(item.path)
                ImageLoader.invalidate(newPath)
            }
            val restoredMtime = runCatching { File(newPath).lastModified() }.getOrDefault(0L)
            if (restoredMtime > 0L) cacheMtime[newPath] = restoredMtime
            // 这张又变回「有/没有坐标」的原始状态，补位置/落点预览的计划过期了
            refreshGpsPlan()
            saveCache()
            // 备份在恢复成功后就被删掉了：让详情页重读一次，菜单项跟着消失
            if (r.notes.isEmpty()) backupEpoch++

            if (r.notes.isEmpty()) {
                toast("已恢复元数据")
            } else {
                message = "已恢复，但有 ${r.notes.size} 项没成功：\n" +
                    r.notes.joinToString("\n") { "· $it" }
            }
        }
    }

    /**
     * 将「修改即另保存」产生的新文件（`<name>_PTF<N>.<ext>`）登记到内存模型、缓存与相册计数中。
     * 原文件保持原样保留；若当前正在详情页看 [sourcePath]，切换详情页指针到新图以便即时反馈。
     */
    fun registerSavedAsItem(sourcePath: String, newItem: PhotoItem, switchViewer: Boolean = true) {
        val existingIdx = photos.indexOfFirst { it.path == newItem.path }
        if (existingIdx >= 0) {
            photos[existingIdx] = newItem
        } else {
            photos.add(newItem)
        }
        val mt = runCatching { newItem.file.lastModified() }.getOrDefault(0L)
        if (mt > 0L) cacheMtime[newItem.path] = mt
        val (updatedAlbums, staleCovers) = AlbumStore.applyCoverOverrides(
            albums.map { a ->
                if (!a.isAll && a.path == newItem.dirPath) {
                    val count = photos.count { it.dirPath == a.path }
                    a.copy(
                        photoCount = count.coerceAtLeast(a.photoCount + if (existingIdx >= 0) 0 else 1),
                        newestMtime = maxOf(a.newestMtime, mt)
                    )
                } else a
            },
            customCovers
        )
        if (staleCovers.isNotEmpty()) {
            AlbumStore.clearCovers(ctx, staleCovers)
            customCovers = AlbumStore.loadCovers(ctx)
        }
        albums = updatedAlbums
        if (switchViewer) {
            viewerPaths = viewerPaths?.map { if (it == sourcePath) newItem.path else it }
        }
        gpsOverrides.remove(sourcePath)
    }

    /**
     * 给单张照片写坐标。
     *
     * @param marker 写进 `GPSProcessingMethod` 的来源标记。手动设的用 `MANUAL_*`，
     *               这样详情页能显示「手动 · 地图选点」，事后也能筛出来撤回。
     */
    fun writeLocation(item: PhotoItem, geo: GeoPoint, marker: String) {
        if (gpsWorking) return
        gpsWorking = true
        // 单张不显示进度框（progressTotal = 0 是它的开关）
        progressTotal = 0
        val saveAs = isSaveAs(item)
        val idxSnapshot = photos.indexOfFirst { it.path == item.path }
        val prevItem = if (idxSnapshot >= 0) photos[idxSnapshot] else null
        // 非「另保存」模式下乐观刷新内存项与地图状态，使返回「位置修改」或上层地图时零延迟同步
        if (!saveAs && !item.isVideo && prevItem != null) {
            photos[idxSnapshot] = prevItem.copy(
                hasGps = true,
                params = prevItem.params.copy(
                    lat = geo.lat,
                    lon = geo.lon,
                    altitude = null,
                    gpsSource = marker
                )
            )
            gpsOverrides.remove(item.path)
            refreshGpsPlan()
        }
        scope.launch {
            if (saveAs) {
                if (item.isVideo) {
                    gpsWorking = false
                    message = "视频不支持写 GPS 位置"
                    return@launch
                }
                val ioRes = withContext(Dispatchers.IO) {
                    val clone = MediaTransfer.cloneForSaveAs(item.file)
                        ?: return@withContext null
                    val r = GpsFixer.writeOne(ctx, clone.absolutePath, false, geo, marker)
                    if (!r.ok) {
                        runCatching { clone.delete() }
                        Triple(r, null as PhotoItem?, clone)
                    } else {
                        MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                        val scanned = PhotoScanner.scanFiles(
                            ctx,
                            listOf(clone to clone.extension.lowercase())
                        ).firstOrNull()
                        val createdItem = (scanned ?: item.copy(file = clone)).copy(
                            hasGps = true,
                            params = (scanned?.params ?: item.params).copy(
                                lat = geo.lat,
                                lon = geo.lon,
                                altitude = null,
                                gpsSource = marker
                            ),
                            plan = TimePlan.AUTO
                        )
                        Triple(r, createdItem, clone)
                    }
                }
                gpsWorking = false
                if (ioRes == null) {
                    message = "另存新文件失败"
                    return@launch
                }
                val (r, createdItem, cloneFile) = ioRes
                if (r.ok && createdItem != null) {
                    registerSavedAsItem(item.path, createdItem, switchViewer = (currentRoute == AppRoute.VIEWER))
                    backupEpoch++
                    refreshGpsPlan()
                    saveCache()
                    if (r.warning == null) toast("已另存为 ${cloneFile.name}")
                    else message = r.warning
                } else {
                    message = r.error ?: "写入失败"
                }
                return@launch
            }

            val r = withContext(Dispatchers.IO) {
                GpsFixer.writeOne(ctx, item.path, item.isVideo, geo, marker)
            }
            if (!r.ok && prevItem != null) {
                val curIdx = photos.indexOfFirst { it.path == item.path }
                if (curIdx >= 0) photos[curIdx] = prevItem
                refreshGpsPlan()
            } else if (r.ok && prevItem == null) {
                val curIdx = photos.indexOfFirst { it.path == item.path }
                if (curIdx >= 0) {
                    photos[curIdx] = photos[curIdx].copy(
                        hasGps = true,
                        params = photos[curIdx].params.copy(
                            lat = geo.lat,
                            lon = geo.lon,
                            altitude = null,
                            gpsSource = marker
                        )
                    )
                }
                gpsOverrides.remove(item.path)
                refreshGpsPlan()
            }
            gpsWorking = false
            if (r.ok) backupEpoch++
            saveCache()
            if (r.ok && r.warning == null) {
                toast("已写入位置")
            } else {
                // 有警告（比如文件修改时间没保住）就把原文说出来，别笼统说"已写入"
                message = if (r.ok) (r.warning ?: "已写入位置") else "写入失败"
            }
        }
    }

    /**
     * 给一批照片写**同一个**坐标。
     *
     * 用途是逐条预览里把识别成连拍的那几张一次设成一处：逐张点开地图选同一个点太蠢了。
     * 走 [GpsFixer.writeOne] 而不是批量 apply —— 批量接口的 marker 由 `Fix.source` 决定，
     * 而这里要的是明确的手动标记 `MANUAL_PICK`，语义不能被推断来源污染。
     */
    fun writeBatchLocation(items: List<PhotoItem>, geo: GeoPoint) {
        if (gpsWorking) return
        val list = items.filter { !it.isVideo }
        if (list.isEmpty()) {
            message = "视频不支持写 GPS 位置"
            return
        }
        val allSaveAs = list.all { isSaveAs(it) }
        gpsWorking = true
        progressTitle = "正在设置同一位置"
        progressDone = 0
        progressTotal = list.size
        scope.launch {
            var ok = 0
            var firstError: String? = null
            for ((i, item) in list.withIndex()) {
                val itemSaveAs = isSaveAs(item)
                if (itemSaveAs) {
                    val created = withContext(Dispatchers.IO) {
                        val clone = MediaTransfer.cloneForSaveAs(item.file)
                            ?: return@withContext (GpsFixer.SingleResult(false, "另存新文件失败", null) to null)
                        val r = GpsFixer.writeOne(ctx, clone.absolutePath, false, geo, "MANUAL_PICK")
                        if (!r.ok) {
                            runCatching { clone.delete() }
                            r to null
                        } else {
                            MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                            val scanned = PhotoScanner.scanFiles(
                                ctx,
                                listOf(clone to clone.extension.lowercase())
                            ).firstOrNull()
                            val newItem = (scanned ?: item.copy(file = clone)).copy(
                                hasGps = true,
                                params = (scanned?.params ?: item.params).copy(
                                    lat = geo.lat,
                                    lon = geo.lon,
                                    altitude = null,
                                    gpsSource = "MANUAL_PICK"
                                ),
                                plan = TimePlan.AUTO
                            )
                            r to newItem
                        }
                    }
                    val (r, newItem) = created
                    if (r.ok && newItem != null) {
                        ok++
                        registerSavedAsItem(item.path, newItem, switchViewer = false)
                    } else if (firstError == null) {
                        firstError = r.error
                    }
                } else {
                    val r = withContext(Dispatchers.IO) {
                        GpsFixer.writeOne(ctx, item.path, item.isVideo, geo, "MANUAL_PICK")
                    }
                    if (r.ok) {
                        ok++
                        val idx = photos.indexOfFirst { it.path == item.path }
                        if (idx >= 0) {
                            photos[idx] = photos[idx].copy(
                                hasGps = true,
                                params = photos[idx].params.copy(
                                    lat = geo.lat,
                                    lon = geo.lon,
                                    altitude = null,
                                    gpsSource = "MANUAL_PICK"
                                )
                            )
                        }
                        // 手动值已经落盘，地图上那份临时调整作废，免得覆盖回旧点
                        gpsOverrides.remove(item.path)
                    } else if (firstError == null) {
                        firstError = r.error
                    }
                }
                progressDone = i + 1
            }
            gpsWorking = false
            positionBatch = null
            if (ok > 0) backupEpoch++
            refreshGpsPlan()
            saveCache()
            message = when {
                ok == list.size && allSaveAs -> "已为 $ok 张另存并设置相同位置"
                ok == list.size -> "已为 $ok 张设置相同位置"
                ok == 0 -> "写入失败：${firstError ?: "未知原因"}"
                else -> "已设置 $ok / ${list.size} 张，其余失败"
            }
        }
    }

    /**
     * 逐条预览多选后「设为各自对应」：按每张照片自身的推断或草稿位置分别写入。
     */
    fun writeEachOwnLocation(items: List<PhotoItem>) {
        if (gpsWorking) return
        val plan = gpsPlan ?: buildGpsPlan(gpsParams)
        val candidates = items.filter { !it.isVideo }
        val targets = candidates.mapNotNull { item ->
            val ov = gpsOverrides[item.path]?.takeIf { it.isValid }
            val fix = plan.byKey[item.path]
            val geo = ov ?: fix?.geo?.takeIf { it.isValid && fix.source.isInferred } ?: return@mapNotNull null
            val marker = when {
                ov != null -> "MANUAL_PICK"
                fix != null && !fix.source.isLow ->
                    fix.source.tag + (fix.accuracyMeters?.let { ";ACC=" + it.roundToInt() } ?: "")
                else -> "MANUAL_PICK"
            }
            Triple(item, geo, marker)
        }
        if (targets.isEmpty()) {
            toast("所选项暂无可用的各自对应位置")
            return
        }
        val allSaveAs = targets.all { (item, _, _) -> isSaveAs(item) }
        val skipped = candidates.size - targets.size
        gpsWorking = true
        progressTitle = "正在设置各自对应位置"
        progressDone = 0
        progressTotal = targets.size
        scope.launch {
            var ok = 0
            var firstError: String? = null
            for ((i, entry) in targets.withIndex()) {
                val (item, geo, marker) = entry
                if (isSaveAs(item)) {
                    val created = withContext(Dispatchers.IO) {
                        val clone = MediaTransfer.cloneForSaveAs(item.file)
                            ?: return@withContext (GpsFixer.SingleResult(false, "另存新文件失败", null) to null)
                        val r = GpsFixer.writeOne(ctx, clone.absolutePath, false, geo, marker)
                        if (!r.ok) {
                            runCatching { clone.delete() }
                            r to null
                        } else {
                            MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                            val scanned = PhotoScanner.scanFiles(
                                ctx,
                                listOf(clone to clone.extension.lowercase())
                            ).firstOrNull()
                            val newItem = (scanned ?: item.copy(file = clone)).copy(
                                hasGps = true,
                                params = (scanned?.params ?: item.params).copy(
                                    lat = geo.lat,
                                    lon = geo.lon,
                                    altitude = null,
                                    gpsSource = marker
                                ),
                                plan = TimePlan.AUTO
                            )
                            r to newItem
                        }
                    }
                    val (r, newItem) = created
                    if (r.ok && newItem != null) {
                        ok++
                        registerSavedAsItem(item.path, newItem, switchViewer = false)
                    } else if (firstError == null) {
                        firstError = r.error
                    }
                } else {
                    val r = withContext(Dispatchers.IO) {
                        GpsFixer.writeOne(ctx, item.path, item.isVideo, geo, marker)
                    }
                    if (r.ok) {
                        ok++
                        val idx = photos.indexOfFirst { it.path == item.path }
                        if (idx >= 0) {
                            photos[idx] = photos[idx].copy(
                                hasGps = true,
                                params = photos[idx].params.copy(
                                    lat = geo.lat,
                                    lon = geo.lon,
                                    altitude = null,
                                    gpsSource = marker
                                )
                            )
                        }
                        gpsOverrides.remove(item.path)
                    } else if (firstError == null) {
                        firstError = r.error
                    }
                }
                progressDone = i + 1
            }
            gpsWorking = false
            if (ok > 0) backupEpoch++
            refreshGpsPlan()
            saveCache()
            message = when {
                ok == targets.size && skipped == 0 ->
                    if (allSaveAs) "已为 $ok 张另存并设置各自对应位置" else "已为 $ok 张设置各自对应位置"
                ok == targets.size -> "已为 $ok 张设置各自对应位置（$skipped 张无对应位置已跳过）"
                ok == 0 -> "写入失败：${firstError ?: "未知原因"}"
                else -> "已设置 $ok / ${targets.size} 张，其余失败"
            }
        }
    }

    /**
     * 清空一张照片的位置。
     *
     * 只清**本 app 写进去的**（推断 / 手动）：原图坐标是相机记录的事实，删了没法恢复。
     * 这个判断放在这里而不是界面里，免得详情页「显示按钮」和这里「实际执行」两处条件漂移。
     */
    fun runClearLocation(item: PhotoItem) {
        if (item.isVideo) {
            message = "视频里没有可清除的位置"
            return
        }
        if (item.params.gpsSourceLabel == null) {
            message = "这是照片原生位置，不可清除。\n" +
                "只可清除本应用写入的位置信息"
            return
        }
        if (gpsWorking) return
        val saveAs = isSaveAs(item)
        gpsWorking = true
        scope.launch {
            if (saveAs) {
                val ioRes = withContext(Dispatchers.IO) {
                    val clone = MediaTransfer.cloneForSaveAs(item.file)
                        ?: return@withContext null
                    val r = GpsFixer.clearOne(ctx, clone.absolutePath, item.isVideo)
                    if (!r.ok) {
                        runCatching { clone.delete() }
                        Triple(r, null as PhotoItem?, clone)
                    } else {
                        MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                        val scanned = PhotoScanner.scanFiles(
                            ctx,
                            listOf(clone to clone.extension.lowercase())
                        ).firstOrNull()
                        val newItem = (scanned ?: item.copy(file = clone)).copy(
                            hasGps = false,
                            params = (scanned?.params ?: item.params).copy(
                                lat = null,
                                lon = null,
                                altitude = null,
                                gpsSource = null
                            ),
                            plan = TimePlan.AUTO
                        )
                        Triple(r, newItem, clone)
                    }
                }
                gpsWorking = false
                clearLocPending = null
                if (ioRes == null) {
                    message = "另存新文件失败"
                    return@launch
                }
                val (r, newItem, cloneFile) = ioRes
                if (r.ok && newItem != null) {
                    registerSavedAsItem(item.path, newItem, switchViewer = (currentRoute == AppRoute.VIEWER))
                    refreshGpsPlan()
                    backupEpoch++
                    saveCache()
                    if (r.warning == null) toast("已另存为 ${cloneFile.name}")
                    else message = r.warning
                } else {
                    message = r.error ?: "位置清除失败"
                }
                return@launch
            }

            val r = withContext(Dispatchers.IO) {
                GpsFixer.clearOne(ctx, item.path, item.isVideo)
            }
            if (r.ok) {
                val idx = photos.indexOfFirst { it.path == item.path }
                if (idx >= 0) {
                    photos[idx] = photos[idx].copy(
                        hasGps = false,
                        params = photos[idx].params.copy(
                            lat = null,
                            lon = null,
                            altitude = null,
                            gpsSource = null
                        )
                    )
                }
                // 补全面板的计划是按「谁有坐标」算的，这张刚变成没坐标，旧计划作废后重算
                refreshGpsPlan()
                // 手动拖出来的位置也跟着作废：锚点都变了，那个调整不再有意义
                gpsOverrides.remove(item.path)
                backupEpoch++
            }
            gpsWorking = false
            clearLocPending = null
            if (r.ok && r.warning == null) {
                toast("已清空位置")
            } else {
                message = if (r.ok) (r.warning ?: "已清除位置") else "位置清除失败"
            }
        }
    }

    /**
     * 还原一张照片的原生位置：将备份里的原生坐标、海拔与来源标记写回文件；
     * 若照片仅有位置与备份不同，同时移除备份标记（保留内嵌评论）。
     */
    fun runRestoreLocation(item: PhotoItem) {
        if (item.isVideo) {
            message = "视频不支持还原位置"
            return
        }
        if (gpsWorking || applying) return
        val saveAs = isSaveAs(item)
        gpsWorking = true
        scope.launch {
            if (saveAs) {
                val ioRes = withContext(Dispatchers.IO) {
                    val clone = MediaTransfer.cloneForSaveAs(item.file)
                        ?: return@withContext null
                    val r = GpsFixer.restoreLocation(ctx, clone.absolutePath, item.isVideo)
                    if (!r.ok || r.geo == null) {
                        runCatching { clone.delete() }
                        Triple(r, null as PhotoItem?, clone)
                    } else {
                        MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                        val scanned = PhotoScanner.scanFiles(
                            ctx,
                            listOf(clone to clone.extension.lowercase())
                        ).firstOrNull()
                        val newItem = (scanned ?: item.copy(file = clone)).copy(
                            hasGps = true,
                            params = (scanned?.params ?: item.params).copy(
                                lat = r.geo.lat,
                                lon = r.geo.lon,
                                altitude = r.altitudeText,
                                gpsSource = r.marker
                            ),
                            plan = TimePlan.AUTO
                        )
                        Triple(r, newItem, clone)
                    }
                }
                gpsWorking = false
                restoreLocPending = null
                if (ioRes == null) {
                    message = "另存新文件失败"
                    return@launch
                }
                val (r, newItem, cloneFile) = ioRes
                if (r.ok && newItem != null) {
                    registerSavedAsItem(item.path, newItem, switchViewer = (currentRoute == AppRoute.VIEWER))
                    refreshGpsPlan()
                    backupEpoch++
                    saveCache()
                    if (r.warning == null) toast("已另存为 ${cloneFile.name}")
                    else message = r.warning
                } else {
                    message = r.error ?: "位置还原失败"
                }
                return@launch
            }

            val r = withContext(Dispatchers.IO) {
                GpsFixer.restoreLocation(ctx, item.path, item.isVideo)
            }
            if (r.ok && r.geo != null) {
                val idx = photos.indexOfFirst { it.path == item.path }
                if (idx >= 0) {
                    photos[idx] = photos[idx].copy(
                        hasGps = true,
                        params = photos[idx].params.copy(
                            lat = r.geo.lat,
                            lon = r.geo.lon,
                            altitude = r.altitudeText,
                            gpsSource = r.marker
                        )
                    )
                }
                refreshGpsPlan()
                gpsOverrides.remove(item.path)
                backupEpoch++
                saveCache()
            }
            gpsWorking = false
            restoreLocPending = null
            if (r.ok && r.warning == null) {
                toast("已还原位置")
            } else {
                message = if (r.ok) (r.warning ?: "已还原位置") else (r.error ?: "位置还原失败")
            }
        }
    }

    /**
     * 一次处理本相册内本应用写入的位置（推算 / 手动）：
     * - 原图无原生位置 → 清空写入的位置信息；
     * - 备份中存有原生位置 → 读取备份并还原为原生位置（覆盖手动/推算位置）。
     */
    fun runClearPositions(items: List<PhotoItem>) {
        if (gpsWorking || items.isEmpty()) return
        // 先关确认框：否则它和进度框会叠在一起
        clearAllPending = null
        gpsWorking = true
        progressTitle = "正在清除位置"
        progressDone = 0
        progressTotal = items.size
        scope.launch {
            var clearedCount = 0
            var restoredCount = 0
            var fail = 0
            val inPlaceUpdates = ArrayList<Pair<PhotoItem, GpsFixer.ClearOrRestoreResult>>()
            val saveAsCreations = ArrayList<Pair<PhotoItem, PhotoItem>>()
            withContext(Dispatchers.IO) {
                items.forEachIndexed { i, item ->
                    if (isSaveAs(item)) {
                        val clone = MediaTransfer.cloneForSaveAs(item.file)
                        if (clone == null) {
                            fail++
                        } else {
                            val r = GpsFixer.clearOrRestoreOne(ctx, clone.absolutePath, item.isVideo)
                            if (r.ok) {
                                if (r.restored) restoredCount++ else clearedCount++
                                MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                                val scanned = PhotoScanner.scanFiles(
                                    ctx,
                                    listOf(clone to clone.extension.lowercase())
                                ).firstOrNull()
                                val newItem = (scanned ?: item.copy(file = clone)).let { base ->
                                    if (r.restored && r.geo != null) {
                                        base.copy(
                                            hasGps = true,
                                            params = base.params.copy(
                                                lat = r.geo.lat,
                                                lon = r.geo.lon,
                                                altitude = r.altitudeText,
                                                gpsSource = r.marker
                                            ),
                                            plan = TimePlan.AUTO
                                        )
                                    } else {
                                        base.copy(
                                            hasGps = false,
                                            params = base.params.copy(
                                                lat = null,
                                                lon = null,
                                                altitude = null,
                                                gpsSource = null
                                            ),
                                            plan = TimePlan.AUTO
                                        )
                                    }
                                }
                                saveAsCreations.add(item to newItem)
                            } else {
                                runCatching { clone.delete() }
                                fail++
                            }
                        }
                    } else {
                        val r = GpsFixer.clearOrRestoreOne(ctx, item.path, item.isVideo)
                        if (r.ok) {
                            if (r.restored) restoredCount++ else clearedCount++
                            inPlaceUpdates.add(item to r)
                        } else {
                            fail++
                        }
                    }
                    mainHandler.post { progressDone = i + 1 }
                }
            }
            if (clearedCount + restoredCount > 0) {
                if (saveAsCreations.isNotEmpty()) {
                    saveAsCreations.forEach { (origItem, newItem) ->
                        registerSavedAsItem(origItem.path, newItem, switchViewer = false)
                    }
                }
                if (inPlaceUpdates.isNotEmpty()) {
                    val byPath = inPlaceUpdates.associate { it.first.path to it.second }
                    for (i in photos.indices) {
                        val p = photos[i]
                        val res = byPath[p.path] ?: continue
                        photos[i] = if (res.restored && res.geo != null) {
                            p.copy(
                                hasGps = true,
                                params = p.params.copy(
                                    lat = res.geo.lat,
                                    lon = res.geo.lon,
                                    altitude = res.altitudeText,
                                    gpsSource = res.marker
                                )
                            )
                        } else {
                            p.copy(
                                hasGps = false,
                                params = p.params.copy(
                                    lat = null,
                                    lon = null,
                                    altitude = null,
                                    gpsSource = null
                                )
                            )
                        }
                        gpsOverrides.remove(p.path)
                    }
                }
                // 补全面板/落点预览都是按「谁有坐标」算的，刚更新完旧结果全部作废后重算
                refreshGpsPlan()
                gpsDots = null
                backupEpoch++
            }
            gpsWorking = false
            saveCache()
            progressTotal = 0
            clearAllPending = null
            if (fail == 0) {
                toast(
                    when {
                        clearedCount > 0 && restoredCount > 0 ->
                            "已清除 $clearedCount 张、还原 $restoredCount 张原生位置"
                        restoredCount > 0 -> "已还原 $restoredCount 张的原生位置"
                        else -> "已清除 $clearedCount 张的位置"
                    }
                )
            } else {
                message = "已处理 ${clearedCount + restoredCount} 张，失败 $fail 张"
            }
        }
    }

    /**
     * 滚动位置必须在这里持有。
     *
     * 点进详情页时整个网格会离开组合（`if (viewer != null)` 走另一支），
     * 如果 LazyGridState 建在网格内部，返回时是全新 state，位置直接丢回顶部。
     * 相册之间也各记一份：从 A 相册返回列表、再进 B、再回 A，位置都还在。
     */
    val albumListState = rememberLazyGridState()
    val albumGridStates = remember { HashMap<String, LazyGridState>() }
    val gridState = remember(album?.key) {
        if (album == null) LazyGridState()
        else albumGridStates.getOrPut(album.key) { LazyGridState() }
    }

    // 过滤（保持既有顺序，不在每次重组时重新排序 ——
    // 否则详情页里改完时间，正在看的那张会被换掉）
    //
    // 两个维度是**叠加**的：先按关键词收窄，再按筛选分类。筛选条上的数字也用这个基数算，
    // 否则搜了 `mp4` 之后还显示「缺 GPS 3」，点进去却是空的。
    //
    // 整条链（收窄 → 过滤 → 排序 → 分组 → 五项计数）放进 [rememberOrder]：
    // 一万张时它是二十几毫秒的量级，不能跟着每一次重组重算。
    val keywordKeys = remember(keyword) { Keyword.parse(keyword) }
    // 按名称/大小/相似度或基准图相似聚集时顺序跨月，不插月份表头（空 key 不画表头）
    // 分表头的粒度跟列数走：格子小（>=5 列）按月，格子大（<=4 列）按日，16 列按年
    val groupMode = if (sortKey.byMonth && similarityAnchorPath == null) groupModeOf(columns) else GroupMode.NONE
    val order = rememberOrder(
        albumPhotos,
        keywordKeys,
        filters,
        sortKey,
        newestFirst,
        groupMode,
        similarityAnchorPath,
        albumKey = album?.key.orEmpty(),
        simRankEpoch = simRankEpoch,
        simMemo = simRankMemo
    )
    val keywordBase: List<PhotoItem> = order.keywordBase
    val ordered: List<PhotoItem> = order.ordered
    val groups: List<Pair<String, List<PhotoItem>>> = order.groups

    // 排序/筛选/换相册/切换相似基准之后回到顶部。
    //
    // 不能在点击回调里直接 scrollToItem(0)：LazyGrid 是**按 key 记住可见项**的，
    // 顺序一变它会把原来那张"追"到新位置 —— 图片少的时候就是"停在最底部"。
    // 放到 LaunchedEffect 里，等新顺序重组、且锚点重算完之后再归零，才是真的顶部。
    LaunchedEffect(filters, sortKey, newestFirst, album?.key, similarityAnchorPath) {
        gridState.scrollToItem(0)
    }

    // 回到首页就把排序/更多菜单收掉：它们挂在相册顶栏上，相册都没了还展开着很怪
    LaunchedEffect(album?.path) {
        if (album == null) {
            sortMenuOpen = false
            albumMoreMenuOpen = false
        }
    }

    /**
     * 「已选」只数**当前筛选与关键词下看得见的**那些。
     *
     * 之前数全部 photos，于是筛到「缺 GPS」再全选时，底部会显示一个比屏幕上多得多的数字，
     * 而且批量操作会连带改掉被筛掉的照片 —— 看到 3 张、实际动了 20 张。
     */
    val selectedCount = if (selectionMode) ordered.count { it.path in selectionState.pathSet } else 0

    /** 应用范围：多选模式按勾选（或全选列表）先后顺序作用于可见选中项，否则按当前排序作用于全部可见项 */
    fun scopeItems(): List<PhotoItem> {
        if (!selectionMode) return ordered
        val byPath = ordered.associateBy { it.path }
        return selectionState.paths.mapNotNull { byPath[it] }
    }

    /**
     * 落点预览的数据。
     *
     * 和「写入」共用同一份 [gpsPlan] 与同一个 [GpsCluster.Params.writeLowConfidence] 判断，
     * 预览里看到什么就写什么，不会出现「预览 117 张、实际写 108 张」。
     *
     * 定义在这里而不是更靠前，是因为它要用 [ordered] —— 相册过滤后的顺序，
     * 也就是用户此刻在屏幕上看到的那些。
     */
    fun openGpsDots() {
        val plan = gpsPlan ?: return
        val entries = ordered.mapNotNull { item ->
            val fix = plan.byKey[item.path] ?: return@mapNotNull null
            if (fix.source == GpsCluster.Source.ORIGINAL) return@mapNotNull null
            GpsDots.Entry(fix, item.exifTime)
        }
        val dots = GpsDots.of(entries)
        if (dots.isEmpty()) {
            toast("没有可预览的落点")
            return
        }
        gpsDots = dots.map { d ->
            MapDot(
                wgs = d.geo,
                title = "${d.count} 张照片",
                snippet = buildString {
                    val from = d.firstTime?.format(DOT_FMT)
                    val to = d.lastTime?.format(DOT_FMT)
                    when {
                        from == null -> append("没有时间信息")
                        from == to -> append(from)
                        else -> append("$from → $to")
                    }
                    d.maxAccuracy?.let { append(" · ±${GpsCluster.describeDistance(it)}") }
                    if (d.lowCount > 0) append(" · 其中 ${d.lowCount} 张低置信")
                },
                count = d.count
            )
        }
        go(AppRoute.MAP_DOTS)
    }

    /**
     * 打开「位置选点」：一张照片的推断依据 + 可以自己点/拖的位置。
     *
     * 详情页点「设置位置」、逐条预览点「位置选点」都走这里 ——
     * 看参考照片和决定位置本来就是同一件事，分成两页只会让人猜哪个能改。
     *
     * 返回回哪儿不用记：从详情页按进来就回详情页，从预览按进来就回预览。
     */
    /**
     * 从逐条预览多选进来：给这一批在地图上选一处。
     *
     * 初始视野按「这一批第一张的推断落点 → 已有坐标 → 这一趟任意锚点」退让，
     * 所以多数情况打开就是在正确区域，点一下确认即可。
     */
    fun pushCurrentPickIfNested() {
        if (AppRoute.PICK in backStack && (positionTarget != null || positionBatch != null)) {
            pickSessionStack.add(
                PickSession(
                    target = positionTarget,
                    batch = positionBatch,
                    modifying = positionModifying,
                    nearby = positionNearby,
                    auto = positionAuto,
                    algo = positionAlgo,
                    draft = positionDraft,
                    hint = positionHint,
                    evidence = gpsEvidence
                )
            )
        }
    }

    fun syncPickSessionWithBackStack() {
        val pickCount = backStack.count { it == AppRoute.PICK }
        if (pickCount == 0) {
            pickSessionStack.clear()
            positionTarget = null
            positionModifying = false
            positionNearby = emptyList()
            positionBatch = null
            positionDraft = null
            gpsEvidence = null
            MapCameraMemo.clear()
        } else if (pickSessionStack.size >= pickCount) {
            var restored: PickSession? = null
            while (pickSessionStack.size >= pickCount && pickSessionStack.isNotEmpty()) {
                restored = pickSessionStack.removeAt(pickSessionStack.lastIndex)
            }
            restored?.let { prev ->
                positionTarget = prev.target
                positionBatch = prev.batch
                positionModifying = prev.modifying
                positionNearby = prev.nearby
                positionAuto = prev.auto
                positionAlgo = prev.algo
                positionDraft = prev.draft
                positionHint = prev.hint
                gpsEvidence = prev.evidence
                MapCameraMemo.clear()
                refreshOverlayHook?.invoke(gpsPlan ?: buildGpsPlan(gpsParams))
            }
        }
    }

    fun openBatchPick(items: List<PhotoItem>) {
        val list = items.filter { !it.isVideo }
        if (list.isEmpty()) {
            toast("视频不支持写 GPS 位置")
            return
        }
        pushCurrentPickIfNested()
        val plan = gpsPlan ?: buildGpsPlan(gpsParams)
        val samples = gpsSamples()
        val start = list.firstNotNullOfOrNull { plan.byKey[it.path]?.geo?.takeIf { g -> g.isValid } }
            ?: list.firstNotNullOfOrNull { item ->
                item.params.lat?.let { la ->
                    item.params.lon?.let { lo -> GeoPoint(la, lo) }
                }
            }
            ?: samples.firstNotNullOfOrNull { it.geo }
        val batchTimeText = list.firstNotNullOfOrNull { it.displayTime }
            ?.format(PICK_TIME_FMT)
            ?.let { "$it · 共 ${list.size} 张" }
            ?: "已选 ${list.size} 张 · 同一地点"
        positionTarget = null
        positionModifying = false
        positionNearby = emptyList()
        positionBatch = list
        positionAuto = start
        positionAlgo = null
        positionDraft = start
        positionHint = start
        gpsEvidence = GpsEvidence.forBatch(
            targetKeys = list.map { it.path },
            name = "已选 ${list.size} 张",
            samples = samples,
            plan = plan,
            params = gpsParams,
            timeText = batchTimeText
        )
        go(AppRoute.PICK)
    }

    fun openPickPosition(item: PhotoItem, modifyLocation: Boolean = false) {
        if (item.isVideo) {
            toast("视频不参与位置推算")
            return
        }
        pushCurrentPickIfNested()
        val plan = gpsPlan ?: buildGpsPlan(gpsParams)
        val fix = plan.byKey[item.path]
        // 已经有坐标的（原图 / 之前写过）也允许进来：手改往往比自动推断准
        val existing = item.params.lat?.let { la ->
            item.params.lon?.let { lo -> GeoPoint(la, lo) }
        }?.takeIf { it.isValid }
        // 算法值：只有「推断出来的坐标」才算，原图坐标不是推断结果
        val algo = fix?.geo?.takeIf { it.isValid }?.takeIf { fix?.source?.isInferred == true }
        // 修改位置时定位针默认落在待修改照片当前坐标；添加位置时保留草稿优先
        val auto = if (modifyLocation) (existing ?: algo) else (gpsOverrides[item.path] ?: existing ?: algo)
        val samples = gpsSamples()

        // 切入单张修改/选点时必须显式清空 positionBatch，避免沿用下层批量选点会话的列表
        positionBatch = null
        positionTarget = item
        positionModifying = modifyLocation
        positionNearby = if (modifyLocation) buildPinNearby(item, pinNearbyMaxTotal) else emptyList()
        positionAuto = auto
        positionAlgo = algo
        positionDraft = auto
        // 什么都没有的时候，至少把视野落在这一趟旅行经过的地方
        positionHint = if (auto == null) samples.firstNotNullOfOrNull { it.geo } else null
        gpsEvidence = if (!modifyLocation && fix != null && fix.source != GpsCluster.Source.ORIGINAL) {
            GpsEvidence.of(
                targetKey = item.path,
                name = item.name,
                samples = samples,
                plan = plan,
                params = gpsParams,
                writeLow = false,
                override = gpsOverrides[item.path]
            )
        } else {
            null
        }
        // 地图页自己会随导航进入；这里只把「要画什么」准备好
        go(AppRoute.PICK)
    }

    /** 同步更新「拍摄位置」与「修改位置」共用的前后邻近位置数量上限及当前已打开界面的邻近列表 */
    fun updateSharedPinNearbyMax(nextX: Int) {
        pinNearbyMaxTotal = nextX
        mapPin?.let { curPin ->
            val src = curPin.path?.let { pPath ->
                photos.firstOrNull { it.path == pPath } ?: albumPhotos.firstOrNull { it.path == pPath }
            }
            if (src != null) {
                mapPin = curPin.copy(nearby = buildPinNearby(src, nextX))
            }
        }
        val posTarget = positionTarget
        if (positionModifying && posTarget != null) {
            positionNearby = buildPinNearby(posTarget, nextX)
        }
    }

    refreshOverlayHook = { currentPlan ->
        mapPin?.let { curPin ->
            val src = curPin.path?.let { pPath ->
                photos.firstOrNull { it.path == pPath } ?: albumPhotos.firstOrNull { it.path == pPath }
            }
            if (src != null) {
                val lat = src.params.lat
                val lon = src.params.lon
                val updatedGeo = if (lat != null && lon != null) GeoPoint(lat, lon).takeIf { it.isValid } else null
                mapPin = curPin.copy(
                    wgs = updatedGeo ?: curPin.wgs,
                    nearby = buildPinNearby(src, pinNearbyMaxTotal)
                )
            }
        }
        val activePlan = currentPlan ?: gpsPlan
        val samples = gpsSamples()
        val curBatch = positionBatch
        if (curBatch != null && activePlan != null) {
            val freshBatch = curBatch.map { b -> photos.firstOrNull { it.path == b.path } ?: b }
            positionBatch = freshBatch
            val batchTimeText = freshBatch.firstNotNullOfOrNull { it.displayTime }
                ?.format(PICK_TIME_FMT)
                ?.let { "$it · 共 ${freshBatch.size} 张" }
                ?: "已选 ${freshBatch.size} 张 · 同一地点"
            val nextBatchAuto = freshBatch.firstNotNullOfOrNull {
                activePlan.byKey[it.path]?.geo?.takeIf { g -> g.isValid }
            } ?: freshBatch.firstNotNullOfOrNull { item ->
                item.params.lat?.let { la ->
                    item.params.lon?.let { lo -> GeoPoint(la, lo) }
                }?.takeIf { g -> g.isValid }
            } ?: samples.firstNotNullOfOrNull { it.geo }
            if (positionDraft == null || positionDraft == positionAuto) {
                positionDraft = nextBatchAuto
            }
            positionAuto = nextBatchAuto
            gpsEvidence = GpsEvidence.forBatch(
                targetKeys = freshBatch.map { it.path },
                name = "已选 ${freshBatch.size} 张",
                samples = samples,
                plan = activePlan,
                params = gpsParams,
                timeText = batchTimeText
            )
        }
        val curTarget = positionTarget
        if (curTarget != null) {
            val freshTarget = photos.firstOrNull { it.path == curTarget.path } ?: curTarget
            positionTarget = freshTarget
            if (positionModifying) {
                positionNearby = buildPinNearby(freshTarget, pinNearbyMaxTotal)
            }
            if (activePlan != null) {
                val fix = activePlan.byKey[freshTarget.path]
                val existing = freshTarget.params.lat?.let { la ->
                    freshTarget.params.lon?.let { lo -> GeoPoint(la, lo) }
                }?.takeIf { it.isValid }
                val nextAlgo = fix?.geo?.takeIf { it.isValid && fix.source.isInferred }
                val nextAuto = if (positionModifying) {
                    existing ?: nextAlgo
                } else {
                    gpsOverrides[freshTarget.path] ?: existing ?: nextAlgo
                }
                val wasAtAuto = positionDraft == null || positionDraft == positionAuto
                if (wasAtAuto) positionDraft = nextAuto
                positionAlgo = nextAlgo
                positionAuto = nextAuto
                gpsEvidence = if (!positionModifying && fix != null && fix.source != GpsCluster.Source.ORIGINAL) {
                    val manualDraft = if (positionDraft != nextAuto) positionDraft else gpsOverrides[freshTarget.path]
                    GpsEvidence.of(
                        targetKey = freshTarget.path,
                        name = freshTarget.name,
                        samples = samples,
                        plan = activePlan,
                        params = gpsParams,
                        writeLow = false,
                        override = manualDraft
                    )
                } else null
            }
        }
        if (pickSessionStack.isNotEmpty() && activePlan != null) {
            for (i in pickSessionStack.indices) {
                val s = pickSessionStack[i]
                val nextBatch = s.batch?.map { b -> photos.firstOrNull { it.path == b.path } ?: b }
                val nextTarget = s.target?.let { t -> photos.firstOrNull { it.path == t.path } ?: t }
                val nextNearby = if (s.modifying && nextTarget != null) {
                    buildPinNearby(nextTarget, pinNearbyMaxTotal)
                } else s.nearby
                var nextAuto = s.auto
                var nextAlgo = s.algo
                var nextDraft = s.draft
                val nextEvidence = when {
                    nextBatch != null -> {
                        val bt = nextBatch.firstNotNullOfOrNull { it.displayTime }
                            ?.format(PICK_TIME_FMT)
                            ?.let { "$it · 共 ${nextBatch.size} 张" }
                            ?: "已选 ${nextBatch.size} 张 · 同一地点"
                        val ba = nextBatch.firstNotNullOfOrNull {
                            activePlan.byKey[it.path]?.geo?.takeIf { g -> g.isValid }
                        } ?: nextBatch.firstNotNullOfOrNull { item ->
                            item.params.lat?.let { la ->
                                item.params.lon?.let { lo -> GeoPoint(la, lo) }
                            }?.takeIf { g -> g.isValid }
                        } ?: samples.firstNotNullOfOrNull { it.geo }
                        if (s.draft == null || s.draft == s.auto) nextDraft = ba
                        nextAuto = ba
                        GpsEvidence.forBatch(
                            targetKeys = nextBatch.map { it.path },
                            name = "已选 ${nextBatch.size} 张",
                            samples = samples,
                            plan = activePlan,
                            params = gpsParams,
                            timeText = bt
                        )
                    }
                    nextTarget != null -> {
                        val fix = activePlan.byKey[nextTarget.path]
                        val existing = nextTarget.params.lat?.let { la ->
                            nextTarget.params.lon?.let { lo -> GeoPoint(la, lo) }
                        }?.takeIf { it.isValid }
                        nextAlgo = fix?.geo?.takeIf { it.isValid && fix.source.isInferred }
                        nextAuto = if (s.modifying) {
                            existing ?: nextAlgo
                        } else {
                            gpsOverrides[nextTarget.path] ?: existing ?: nextAlgo
                        }
                        if (s.draft == null || s.draft == s.auto) nextDraft = nextAuto
                        if (!s.modifying && fix != null && fix.source != GpsCluster.Source.ORIGINAL) {
                            val manualDraft = if (nextDraft != nextAuto) nextDraft else gpsOverrides[nextTarget.path]
                            GpsEvidence.of(
                                targetKey = nextTarget.path,
                                name = nextTarget.name,
                                samples = samples,
                                plan = activePlan,
                                params = gpsParams,
                                writeLow = false,
                                override = manualDraft
                            )
                        } else null
                    }
                    else -> s.evidence
                }
                pickSessionStack[i] = s.copy(
                    target = nextTarget,
                    batch = nextBatch,
                    nearby = nextNearby,
                    auto = nextAuto,
                    algo = nextAlgo,
                    draft = nextDraft,
                    evidence = nextEvidence
                )
            }
        }
    }

    /**
     * 点核对地图或足迹上的缩略图 → 打开那张照片的详情。
     *
     * 浏览集合取**全部带位置的照片**，并严格按拍摄时间从早到晚（左 → 右）排列：
     * 往左滑就是上一张最近的带位置照片，往右滑就是下一张最近的带位置照片，
     * 方便顺着时间轴查看参考照片前后的地理位置。
     */
    fun openPhotoFromEvidence(key: String) {
        val pool = when {
            photos.any { it.path == key } -> photos.toList()
            albumPhotos.any { it.path == key } -> albumPhotos
            else -> ordered
        }
        val gpsList = pool.filter { item ->
            item.path == key || (
                !item.isVideo && (
                    (item.params.lat != null && item.params.lon != null &&
                        GeoPoint(item.params.lat, item.params.lon).isValid) ||
                        gpsOverrides[item.path]?.isValid == true
                    )
                )
        }.sortedWith(
            Comparator<PhotoItem> { a, b ->
                val ea = GpsCluster.epochSecondOf(a.exifTime, a.params.offsetOriginal)
                    ?: a.displayTime?.let { GpsCluster.epochSecondOf(it, null) }
                val eb = GpsCluster.epochSecondOf(b.exifTime, b.params.offsetOriginal)
                    ?: b.displayTime?.let { GpsCluster.epochSecondOf(it, null) }
                when {
                    ea == null && eb == null -> 0
                    ea == null -> 1
                    eb == null -> -1
                    else -> ea.compareTo(eb)
                }
            }.thenComparing { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
                .thenComparing { a, b -> a.path.compareTo(b.path) }
        )
        val idx = gpsList.indexOfFirst { it.path == key }
        if (idx < 0) {
            toast("找不到这张照片")
            return
        }
        // 注意：**不要**清 positionTarget / gpsEvidence。
        // 详情页是压在这一页**上面**的一层，返回时这一页还要照原样渲染；
        // 清掉之后地图只剩一个孤零零的针，看起来就像「啥都没有」。
        viewerPaths = gpsList.map { it.path }
        viewerIndex = idx
        go(AppRoute.VIEWER)
    }

    fun toggle(path: String, on: Boolean) {
        selectionState = selectionState.toggle(path, on)
    }

    fun enterSelection(item: PhotoItem) {
        // 长按直接「只选中这一张」作为第 1 项：不需要再清一遍全表
        selectionState = selectionState.enterWith(item.path)
        selectionMode = true
    }

    fun exitSelection() {
        selectionMode = false
        selectionState = OrderedSelection()
    }

    /**
     * 全选 / 全不选：**只作用于当前筛选下看得见的项**。
     * 全选时严格保持当前列表 [ordered] 原有顺序，避免之前顺手长按进多选的照片插队。
     */
    fun selectAllVisible(on: Boolean) {
        selectionState = selectionState.selectAllVisible(ordered.map { it.path }, on)
    }

    /**
     * 切筛选之前先把「马上要看不见的」从选中集合里摘掉。
     *
     * 不这么做的话，勾选状态会留在隐藏项上：底部计数（只数可见）和批量作用范围虽然一致，
     * 但一换回「全部」，那些幽灵选中又冒出来，用户会莫名其妙。
     */
    fun pruneSelection(next: Set<PhotoFilter>) {
        val keeping = keywordBase.asSequence()
            .filter { PhotoFilter.matchesFilters(it, next) }
            .mapTo(HashSet()) { it.path }
        selectionState = selectionState.pruneTo(keeping)
    }

    // ---------------------------------------------------------------- 索引 / 加载


    /**
     * 把对账结果回写到「首页那份相册摘要」里。
     *
     * 相册页和首页其实是两份数据：相册页读的是 [photos]（含 EXIF、可编辑），
     * 首页读的是 [albums]（只扫目录 + 看文件 mtime）。以前只更新前者，
     * 于是别处删了照片：相册页里已经没了，首页还挂着旧封面和旧张数 —— 两个页面像在两个世界。
     *
     * 封面沿用扫描器的规则：目录里 mtime 最新的那一项。
     */
    fun withCustomCovers(list: List<AlbumEntry>, covers: Map<String, String> = customCovers): List<AlbumEntry> {
        val (updated, stale) = AlbumStore.applyCoverOverrides(list, covers)
        if (stale.isNotEmpty()) {
            AlbumStore.clearCovers(ctx, stale)
            customCovers = AlbumStore.loadCovers(ctx)
        }
        return updated
    }

    fun setAlbumCover(albumPath: String, coverPath: String) {
        AlbumStore.setCover(ctx, albumPath, coverPath)
        val nextCovers = AlbumStore.loadCovers(ctx)
        customCovers = nextCovers
        albums = withCustomCovers(albums, nextCovers)
        currentAlbum = currentAlbum?.let { cur ->
            if (!cur.isAll && cur.path == albumPath) cur.copy(coverPath = coverPath) else cur
        }
        toast("已设为相册封面")
    }

    fun clearAlbumCover(albumPath: String) {
        AlbumStore.clearCover(ctx, albumPath)
        val nextCovers = AlbumStore.loadCovers(ctx)
        customCovers = nextCovers
        val dirItems = photos.filter { it.dirPath == albumPath }
        val fallbackCover = dirItems.maxByOrNull { cacheMtime[it.path] ?: 0L }?.path
        albums = albums.map { a ->
            if (!a.isAll && a.path == albumPath) a.copy(coverPath = fallbackCover) else a
        }
        currentAlbum = currentAlbum?.let { cur ->
            if (!cur.isAll && cur.path == albumPath) cur.copy(coverPath = fallbackCover) else cur
        }
        toast("已恢复默认封面")
    }

    fun createUserAlbum(rawName: String): AlbumEntry? {
        val root = File(rootPath.trim())
        val r = MediaTransfer.createAlbum(root, rawName)
        val dir = r.dir
        if (!r.ok || dir == null) {
            toast(r.error ?: "创建相册失败")
            return null
        }
        AlbumStore.addCreatedAlbum(ctx, dir.absolutePath)
        createdAlbumDirs = AlbumStore.loadCreatedAlbums(ctx)
        completedAlbums.add(dir.absolutePath)
        val existing = albums.firstOrNull { it.path == dir.absolutePath }
        if (existing != null) return existing
        val created = AlbumEntry(
            folder = dir,
            root = root,
            photoCount = 0,
            coverPath = null,
            newestMtime = dir.lastModified().coerceAtLeast(System.currentTimeMillis())
        )
        albums = listOf(created) + albums
        toast(if (r.alreadyExists) "相册已存在" else "已创建相册「${created.name}」")
        return created
    }

    fun patchAlbumMeta(targets: List<AlbumEntry>, items: List<PhotoItem>, mtimes: Map<String, Long>) {
        if (albums.isEmpty()) return
        val mixed = targets.filterNot { it.isAll }
        if (mixed.isEmpty()) return
        val byDir = items.groupBy { it.dirPath }
        val patch = HashMap<String, AlbumEntry>(mixed.size)
        mixed.forEach { t ->
            val list = byDir[t.path].orEmpty()
            var cover: String? = null
            var newest = Long.MIN_VALUE
            list.forEach { p ->
                val m = mtimes[p.path] ?: 0L
                if (m > newest) {
                    newest = m
                    cover = p.path
                }
            }
            patch[t.path] = t.copy(
                photoCount = list.size,
                coverPath = cover,
                newestMtime = newest.coerceAtLeast(0L)
            )
        }
        // 只换这几个字段，别整体替换：整表换会重新排序，首页卡片会在用户眼皮底下跳位置
        albums = withCustomCovers(
            albums.map { a ->
                val p = patch[a.path] ?: return@map a
                a.copy(photoCount = p.photoCount, coverPath = p.coverPath, newestMtime = p.newestMtime)
            }
        )
    }

    /**
     * 只替换 [dirPath] 这一本相册在内存列表与 mtime 表中的记录，绝不影响其它相册。
     * 即使某本相册因用户切换而被中途暂停，已读取的条目与 mtime 仍安全落入内存。
     */
    fun mergeAlbumSlice(
        dirPath: String,
        newItems: List<PhotoItem>,
        newMtimes: Map<String, Long>,
        completed: Boolean
    ) {
        val byNewPath = newItems.associateBy { it.path }
        val seenPaths = HashSet<String>(newItems.size * 2)
        val it = photos.listIterator()
        while (it.hasNext()) {
            val p = it.next()
            if (p.dirPath == dirPath) {
                val updated = byNewPath[p.path]
                if (updated == null) {
                    cacheMtime.remove(p.path)
                    it.remove()
                } else {
                    seenPaths.add(p.path)
                    val mtimeUnchanged = newMtimes[p.path] == cacheMtime[p.path] &&
                        updated.sizeBytes == p.sizeBytes
                    val merged = if (updated.visualSig == null && p.visualSig != null && mtimeUnchanged) {
                        updated.copy(visualSig = p.visualSig)
                    } else {
                        updated
                    }
                    if (merged != p) {
                        it.set(merged)
                    }
                }
            }
        }
        val missing = newItems.filter { it.path !in seenPaths }
        if (missing.isNotEmpty()) photos.addAll(missing)
        cacheMtime.putAll(newMtimes)
        if (completed) {
            completedAlbums.add(dirPath)
            pausedAlbumQueue.removeAll { a -> a.path == dirPath }
        }
    }

    /**
     * 打开或切回照片详情页时，直接重扫这一张照片的磁盘 EXIF 与修改时间。
     *
     * 即使外部软件原位改写了 EXIF 且保留文件 mtime，点开详情页或切回前台时也会刷新内存项。
     */
    fun refreshViewedPhoto(item: PhotoItem) {
        if (!refreshingPhotoPaths.add(item.path)) return
        scope.launch {
            try {
                val (exists, mtime, scanned) = withContext(Dispatchers.IO) {
                    val f = File(item.path)
                    if (!f.isFile) return@withContext Triple(false, 0L, null)
                    val mt = runCatching { f.lastModified() }.getOrDefault(0L)
                    val freshRaw = PhotoScanner.scanFiles(ctx, listOf(f to f.extension)).firstOrNull()
                    Triple(true, mt, freshRaw)
                }
                val idx = photos.indexOfFirst { it.path == item.path }
                if (idx < 0) return@launch
                if (!exists) {
                    photos.removeAt(idx)
                    cacheMtime.remove(item.path)
                    refreshGpsPlan()
                    saveCache()
                    return@launch
                }
                val cur = photos[idx]
                val mtimeChanged = mtime > 0L && cacheMtime[item.path] != mtime
                val preserveSig = !mtimeChanged && scanned != null && scanned.sizeBytes == cur.sizeBytes
                val freshSig = when {
                    preserveSig -> cur.visualSig
                    scanned != null && cur.visualSig != null -> {
                        // 文件被外部软件实际改写过：现场重算一张指纹，避免切到相似排序时突然掉到末尾
                        withContext(Dispatchers.IO) {
                            VisualFingerprint.extractMissing(ctx, listOf(scanned))[item.path]
                        }
                    }
                    else -> null
                }
                val fresh = scanned?.let {
                    it.copy(
                        plan = if (cur.plan.manual) cur.plan else it.plan,
                        visualSig = freshSig
                    )
                } ?: return@launch
                if (fresh != cur || mtimeChanged) {
                    if (fresh != cur) {
                        photos[idx] = fresh
                        refreshGpsPlan()
                    }
                    if (mtime > 0L) cacheMtime[item.path] = mtime
                    if (mtimeChanged) ImageLoader.invalidate(item.path)
                    backupEpoch++
                    saveCache()
                }
            } finally {
                refreshingPhotoPaths.remove(item.path)
            }
        }
    }

    /**
     * 按目录增量对账：
     * - 通过 [syncCtrl.mutex] + `NonCancellable` 串行收尾，切换相册时先完整保留旧相册已读进度并入队，再立即启动新相册；
     * - 流式回调实时读取 [syncCtrl.fgAlbumPath] / [syncCtrl.fgIsAll]，即使旧相册曾转为后台静默加载，用户切回它时也会立刻恢复前台流式出图；
     * - 当前相册加载完后，自动在后台续传 [pausedAlbumQueue] 及「全部照片」剩余未加载目录，且不点亮已加载完相册自己的顶栏进度条。
     */
    fun syncAlbums(
        targets: List<AlbumEntry>,
        markAllLoaded: Boolean = false,
        silent: Boolean = false,
        isAllTask: Boolean = false
    ) {
        if (targets.isEmpty()) return

        val prevPath = activeAlbumPath
        val targetPaths = targets.mapTo(HashSet()) { it.path }
        if (syncJob?.isActive == true && prevPath != null &&
            prevPath !in targetPaths && prevPath !in completedAlbums
        ) {
            val prevAlbum = albums.firstOrNull { it.path == prevPath } ?: albumMemo[prevPath]
            if (prevAlbum != null && !prevAlbum.isAll) {
                pausedAlbumQueue.removeAll { it.path == prevPath }
                pausedAlbumQueue.add(0, prevAlbum)
            }
        }

        syncJob?.cancel()
        val mySeq = syncSeq.incrementAndGet()
        val stale = { syncSeq.get() != mySeq }
        val firstNonAll = targets.firstOrNull { !it.isAll }?.path
        activeAlbumPath = firstNonAll
        progressAlbumPath = if (firstNonAll != null && (!silent || firstNonAll !in completedAlbums)) {
            firstNonAll
        } else {
            null
        }
        activeIsAllSync = isAllTask
        if (!silent) loadingAlbum = true

        syncJob = scope.launch {
            try {
                var totalRead = 0
                val isSingle = targets.size == 1 && !targets[0].isAll

                withContext(Dispatchers.IO) {
                    syncCtrl.mutex.withLock {
                        if (stale()) return@withLock
                        // 在上一轮彻底提交完部分进度并释放 mutex 后，再采集最新内存快照
                        val (snapshot, stamps) = withContext(Dispatchers.Main.immediate) {
                            photos.toList() to HashMap(cacheMtime)
                        }
                        val byDir = snapshot.groupBy { it.dirPath }

                        for (album in targets) {
                            if (stale()) break
                            val dir = album.path
                            val showDirUpfront = !silent || dir !in completedAlbums
                            withContext(Dispatchers.Main.immediate) {
                                if (!stale()) {
                                    activeAlbumPath = dir
                                    progressAlbumPath = if (showDirUpfront) dir else null
                                }
                            }
                            val knownInDir = (byDir[dir].orEmpty()).mapTo(HashSet()) { it.path }
                            val res = PhotoSync.syncSingleAlbum(
                                ctx = ctx,
                                album = album,
                                albumExisting = byDir[dir].orEmpty(),
                                mtimes = stamps,
                                newestFirst = newestFirst,
                                onHasWork = {
                                    if (!stale()) {
                                        mainHandler.post {
                                            if (!stale()) progressAlbumPath = dir
                                        }
                                    }
                                },
                                onItems = { batch ->
                                    val visibleNow = syncCtrl.fgIsAll || syncCtrl.fgAlbumPath == dir
                                    if (visibleNow && !stale()) {
                                        val freshBatch = batch.filter { knownInDir.add(it.path) }
                                        if (freshBatch.isNotEmpty()) {
                                            mainHandler.post {
                                                if (stale()) return@post
                                                val curHave = HashSet<String>()
                                                for (p in photos) {
                                                    if (p.dirPath == dir) curHave.add(p.path)
                                                }
                                                val add = freshBatch.filter { it.path !in curHave }
                                                if (add.isNotEmpty()) {
                                                    photos.addAll(add)
                                                    add.forEach { item ->
                                                        val m = runCatching { item.file.lastModified() }.getOrDefault(0L)
                                                        if (m > 0L) cacheMtime[item.path] = m
                                                    }
                                                }
                                            }
                                        }
                                    }
                                },
                                shouldStop = stale
                            )
                            totalRead += res.readCount
                            // 必须用 NonCancellable 等待提交完成后才释放 mutex，保证下一轮立即可见全部已读进度
                            withContext(NonCancellable + Dispatchers.Main.immediate) {
                                mergeAlbumSlice(dir, res.items, res.mtimes, res.completed)
                                if (res.completed) {
                                    patchAlbumMeta(listOf(album), res.items, res.mtimes)
                                }
                            }
                            if (!res.completed) break
                        }
                    }
                }

                if (stale()) return@launch
                activeAlbumPath = null
                progressAlbumPath = null
                activeIsAllSync = false
                loadingAlbum = false

                val allDone = albums.isNotEmpty() && albums.all { it.path in completedAlbums }
                if (markAllLoaded || allDone) {
                    loadedAll = true
                    wantLoadAll = false
                }
                if (!silent) {
                    val curCount = if (isSingle) {
                        val p = targets[0].path
                        photos.count { it.dirPath == p }
                    } else {
                        photos.size
                    }
                    indexInfo = if (totalRead > 0) {
                        "$curCount 项（重读 $totalRead）"
                    } else {
                        "「${currentAlbum?.name ?: "全部照片"}」$curCount 项"
                    }
                }
                saveCache()

                // 优先后台续传之前被切换打断的相册；若曾开启过「全部照片」，接着补齐剩余未加载相册
                pausedAlbumQueue.removeAll { it.path in completedAlbums }
                val resumeSingle = pausedAlbumQueue.firstOrNull()
                when {
                    resumeSingle != null -> {
                        pausedAlbumQueue.remove(resumeSingle)
                        syncAlbums(listOf(resumeSingle), silent = true)
                    }
                    wantLoadAll && !loadedAll -> {
                        val remaining = albums.filter { it.path !in completedAlbums }
                        if (remaining.isNotEmpty()) {
                            syncAlbums(remaining, markAllLoaded = true, silent = true, isAllTask = true)
                        } else {
                            loadedAll = true
                            wantLoadAll = false
                        }
                    }
                }
            } finally {
                if (syncSeq.get() == mySeq) {
                    loadingAlbum = false
                    activeAlbumPath = null
                    progressAlbumPath = null
                    activeIsAllSync = false
                }
            }
        }
    }

    fun openCoverPicker(album: AlbumEntry) {
        if (album.isAll) return
        coverPickerAlbum = album
        if (album.path !in completedAlbums) {
            syncAlbums(listOf(album), silent = false)
        }
    }

    /**
     * 只重扫「目录 / 张数 / 封面」，不动已加载的照片、也不动当前相册。
     */
    fun refreshAlbumIndex() {
        if (!hasAccess || indexing || albumScanBusy || activeAlbumPath != null) return
        albumScanBusy = true
        scope.launch {
            try {
                val root = File(rootPath.trim())
                val res = withCustomCovers(
                    withContext(Dispatchers.IO) { PhotoScanner.scanAlbums(root, createdAlbumDirs) }
                )
                if (!indexing && (albums.isEmpty() || res != albums)) albums = res
            } finally {
                albumScanBusy = false
            }
        }
    }

    /**
     * 导出所有照片的拍摄时间与位置坐标 CSV，用于定位补全算法分析调优。
     * 若有相册尚未扫描过，先按目录增量补扫完毕再一次性导出。
     */
    fun exportAllLocationSamples(fields: Set<LocationSampleExport.ExportField> = selectedExportFields) {
        if (!hasAccess) {
            toast("请先授予文件访问权限")
            return
        }
        if (exportingSamples) return
        exportingSamples = true
        scope.launch {
            try {
                // 若当前已有后台对账任务，先让出 mutex 避免读写冲突
                syncSeq.incrementAndGet()
                syncJob?.cancel()
                activeAlbumPath = null
                progressAlbumPath = null
                loadingAlbum = false

                val allAlbums = withContext(Dispatchers.IO) {
                    if (albums.isNotEmpty()) albums
                    else PhotoScanner.scanAlbums(File(rootPath.trim()))
                }
                if (albums.isEmpty() && allAlbums.isNotEmpty()) {
                    albums = allAlbums
                    indexed = true
                }

                val todoAlbums = allAlbums.filter { it.path !in completedAlbums }
                if (todoAlbums.isNotEmpty()) {
                    progressTitle = "正在整理全部照片"
                    progressDone = 0
                    progressTotal = todoAlbums.size
                }

                withContext(Dispatchers.IO) {
                    syncCtrl.mutex.withLock {
                        val (snapshot, stamps) = withContext(Dispatchers.Main.immediate) {
                            photos.toList() to HashMap(cacheMtime)
                        }
                        val byDir = snapshot.groupBy { it.dirPath }
                        todoAlbums.forEachIndexed { idx, album ->
                            val dir = album.path
                            val res = PhotoSync.syncSingleAlbum(
                                ctx = ctx,
                                album = album,
                                albumExisting = byDir[dir].orEmpty(),
                                mtimes = stamps,
                                newestFirst = newestFirst
                            )
                            withContext(NonCancellable + Dispatchers.Main.immediate) {
                                mergeAlbumSlice(dir, res.items, res.mtimes, res.completed)
                                if (res.completed) patchAlbumMeta(listOf(album), res.items, res.mtimes)
                                progressDone = idx + 1
                            }
                        }
                    }
                }
                if (todoAlbums.isNotEmpty()) {
                    loadedAll = albums.isNotEmpty() && albums.all { it.path in completedAlbums }
                    saveCache()
                }
                progressTotal = 0

                val allPhotos = photos.toList()
                val exportRes = withContext(Dispatchers.Default) {
                    LocationSampleExport.exportCsv(allPhotos, fields)
                }
                if (exportRes.totalPhotos == 0) {
                    message = "当前目录下没有可导出的照片"
                    return@launch
                }
                val fileName = LocationSampleExport.fileName()
                val saved = withContext(Dispatchers.IO) {
                    TrailFile.saveTextWithUri(ctx, fileName, "text/csv", exportRes.csv)
                }
                if (saved == null) {
                    message = "导出失败，无法写入下载目录"
                } else {
                    exportedSampleNotice = exportRes to saved
                }
            } finally {
                exportingSamples = false
                progressTotal = 0
            }
        }
    }

    /**
     * 重建「相册列表」（只遍历文件夹，不读 EXIF）。
     *
     * @param wipePhotos 换了照片目录才需要：连缓存、缩略图、已加载的条目一起清掉
     * @param silent 后台静默重建（启动时用）：不清空相册/选择态、不转圈、全屏不该被它挡住。
     *               扫描完用真实结果替换缓存派生的那份摘要。下拉刷新/换目录走非 silent。
     */
    fun startIndex(wipePhotos: Boolean = false, silent: Boolean = false) {
        // silent 模式不置 indexing，用 albumScanBusy 兜住，避免和回前台的摘要扫描并发写 albums
        if (indexing || albumScanBusy) return
        if (silent) albumScanBusy = true
        if (!silent) {
            indexing = true
            indexInfo = "正在统计文件夹…"
            currentAlbum = null
            selectionMode = false
            selectionState = OrderedSelection()
            viewerIndex = null
            viewerPaths = null
            // 换了目录，之前拖出来的位置全部作废
            gpsOverrides.clear()
        }
        if (wipePhotos) {
            // 只在这一种情况下清：目录变了，旧条目一条都不该再用
            syncSeq.incrementAndGet()
            syncJob?.cancel()
            activeAlbumPath = null
            progressAlbumPath = null
            activeIsAllSync = false
            loadingAlbum = false
            wantLoadAll = false
            syncCtrl.fgAlbumPath = null
            syncCtrl.fgIsAll = false
            completedAlbums.clear()
            pausedAlbumQueue.clear()
            photos.clear()
            cacheMtime.clear()
            ImageLoader.clear()
            PhotoCache.clear(ctx)
        }
        // silent 模式保留已铺好的相册摘要；只有全新扫描（无缓存）才需要清
        if (!silent) albums = emptyList()
        loadedAll = false
        outcome = null
        scope.launch {
            try {
                val root = File(rootPath.trim())
                val res = withCustomCovers(
                    withContext(Dispatchers.IO) {
                        PhotoScanner.scanAlbums(
                            root,
                            extraEmptyDirs = createdAlbumDirs,
                            onProgress = { dirs, files ->
                                // 静默重建不刷顶部文案，免得用户看到后台动作在跳数字
                                if (!silent) mainHandler.post { indexInfo = "已遍历 $dirs 个文件夹 / $files 个媒体…" }
                            }
                        )
                    }
                )
                albums = res
                indexed = true
                indexInfo = when {
                    !root.exists() -> "路径不存在：${root.absolutePath}"
                    res.isEmpty() -> "该目录下没有可处理的照片或视频"
                    else -> "${res.size} 个相册 · 共 ${res.sumOf { it.photoCount }} 项"
                }
                // 已加载过的目录顺手对一次账：外部删了/加了相册，回来就能看到
                val loaded = res.filter { a -> photos.any { it.dirPath == a.path } }
                if (loaded.isNotEmpty()) syncAlbums(loaded, silent = true)
            } finally {
                if (!silent) indexing = false
                if (silent) albumScanBusy = false
            }
        }
    }


    /**
     * 用系统文件管理器选目录（SAF `ACTION_OPEN_DOCUMENT_TREE`）。
     *
     * 这里只把 tree URI 换成**文件路径**，之后仍然走原来的直接文件访问索引链。
     * 选完自动重建相册索引 —— 设置页里不再需要「建立索引」按钮，
     * 也不再展示扫到多少相册。
     */
    // 换了目录就整条索引重来：旧缓存一条都不能留，否则会拿别的目录的条目去对账
    fun switchRoot(path: String) {
        rootPath = path
        startIndex(wipePhotos = true)
    }

    /** 回相册列表：方向是"返回"，入场动画从左边进来 */
    fun backToAlbums() {
        similarityAnchorPath = null
        simCancelledAlbumKey = null
        navForward = false
        syncCtrl.fgAlbumPath = null
        syncCtrl.fgIsAll = false
        currentAlbum = null
    }

    fun openAlbum(a: AlbumEntry) {
        similarityAnchorPath = null
        simCancelledAlbumKey = null
        if (selectionMode) exitSelection()
        // 进相册是"往里走"：相册内容从右边切入
        navForward = true
        if (keyword.isNotEmpty()) keyword = ""
        columns = MIN_COLUMNS
        currentAlbum = a
        syncCtrl.fgAlbumPath = a.path
        syncCtrl.fgIsAll = a.isAll

        if (a.isAll) {
            val allDone = albums.isNotEmpty() && albums.all { it.path in completedAlbums }
            if (allDone) {
                loadedAll = true
                wantLoadAll = false
                return
            }
            wantLoadAll = true
            // 后台已经在跑「全部照片」整批任务：只需开启前台流式显示即可，不要打断重来
            if (activeIsAllSync && syncJob?.isActive == true) {
                loadingAlbum = true
                return
            }
            val todo = albums.filter { it.path !in completedAlbums }.ifEmpty { albums }
            syncAlbums(todo, markAllLoaded = true, isAllTask = true)
            return
        }

        // 若用户退到首页后后台正在加载 A，此时再次点进 A：不必打断重来，fgAlbumPath 已切回 A，后续批次会立即流式入网格
        if (activeAlbumPath == a.path && syncJob?.isActive == true) {
            loadingAlbum = true
            return
        }
        val cached = photos.any { it.dirPath == a.path }
        val completed = a.path in completedAlbums
        when {
            // 已完整缓存：先把结果铺出来，后台静默对账增量变化
            cached && completed -> syncAlbums(listOf(a), silent = true)
            // 首次进入，或此前后台暂停仅缓存了部分进度：立刻前台优先流式补全剩余照片
            else -> syncAlbums(listOf(a))
        }
    }

    // ---------------------------------------------------------------- 下拉刷新

    /** 确保 [targets] 都已具备轻量视觉指纹，缺失时后台分批提取并弹窗显示进度 */
    fun ensureVisualSigsThen(targets: List<PhotoItem>, onReady: () -> Unit) {
        val missing = targets.filter { it.visualSig == null && it.path !in failedVisualSigPaths }
        if (missing.isEmpty()) {
            onReady()
            return
        }
        simJob?.cancel()
        simAnalyzing = true
        simDone = 0
        simTotal = missing.size
        simJob = scope.launch {
            try {
                val extracted = VisualFingerprint.extractMissing(ctx, missing) { done, _ ->
                    mainHandler.post { simDone = done }
                }
                for (m in missing) {
                    if (m.path !in extracted) failedVisualSigPaths.add(m.path)
                }
                if (extracted.isNotEmpty()) {
                    Snapshot.withMutableSnapshot {
                        for (i in photos.indices) {
                            val sig = extracted[photos[i].path] ?: continue
                            photos[i] = photos[i].copy(visualSig = sig)
                        }
                    }
                    saveCache()
                }
                onReady()
            } finally {
                simAnalyzing = false
                simJob = null
            }
        }
    }

    /** 以指定照片 [item] 为基准，把当前相册相似照片聚在一起排到最前面 */
    fun findSimilarTo(item: PhotoItem, popViewer: Boolean = false) {
        simCancelledAlbumKey = null
        val targets = if (albumPhotos.any { it.path == item.path }) albumPhotos else photos.toList()
        ensureVisualSigsThen(targets) {
            if (popViewer && backStack.lastOrNull() == AppRoute.VIEWER) {
                back()
            }
            similarityAnchorPath = item.path
        }
    }

    /**
     * 换排序方向（菜单里点当前那一项）。
     *
     * 只翻方向，不重扫、不动文件：顺序是每次渲染时按 [sortKey] 现排的。
     */
    fun flipOrder() {
        similarityAnchorPath = null
        simCancelledAlbumKey = null
        newestFirst = !newestFirst
    }

    /** 换排序方式：全部统一默认降序 */
    fun chooseSort(key: SortKey) {
        similarityAnchorPath = null
        simCancelledAlbumKey = null
        if (key == sortKey) {
            if (key == SortKey.SIMILAR) {
                simRankEpoch++
                ensureVisualSigsThen(albumPhotos) {}
            }
            return
        }
        if (key == SortKey.SIMILAR) {
            simRankEpoch++
            ensureVisualSigsThen(albumPhotos) {
                sortKey = SortKey.SIMILAR
                newestFirst = SortKey.SIMILAR.descFirst
            }
        } else {
            sortKey = key
            newestFirst = key.descFirst
        }
    }

    // 在相似度排序状态下切进另一个相册，或增量扫描补入新图后，自动为该相册补算缺失的视觉指纹
    LaunchedEffect(
        album?.key,
        sortKey,
        similarityAnchorPath,
        activeAlbumPath,
        loadingAlbum,
        indexing,
        albumPhotos.size
    ) {
        val a = currentAlbum ?: return@LaunchedEffect
        if (sortKey != SortKey.SIMILAR && similarityAnchorPath == null) return@LaunchedEffect
        val syncingCur = if (a.isAll) activeAlbumPath != null || loadingAlbum else activeAlbumPath == a.path || loadingAlbum
        if (syncingCur || indexing || simAnalyzing) return@LaunchedEffect
        if (simCancelledAlbumKey == a.key) return@LaunchedEffect
        if (albumPhotos.any { it.visualSig == null && it.path !in failedVisualSigPaths }) {
            ensureVisualSigsThen(albumPhotos) {}
        }
    }

    /**
     * 下拉刷新：**增量对账**，不是全量重扫。
     *
     * 列一遍目录、比 mtime/大小，只有新增或改过的文件才读 EXIF —— 一万张的相册，
     * 没动过的时候就是「一次 listFiles + 一万次 stat」，几十毫秒。
     * 外部软件删了照片、改了 EXIF，这里都会反映出来。
     */
    fun refreshAlbum() {
        val a = currentAlbum ?: return
        val thisSyncing = if (a.isAll) activeAlbumPath != null else activeAlbumPath == a.path
        if (thisSyncing) return
        if (a.isAll) syncAlbums(albums, markAllLoaded = true, isAllTask = true)
        else syncAlbums(listOf(a))
    }

    reloadCurrent = { refreshAlbum() }
    loadAllForGps = {
        val todo = albums.filter { it.path !in completedAlbums }
        if (todo.isNotEmpty() && !loadingAlbum && activeAlbumPath == null) {
            syncAlbums(todo, markAllLoaded = true, silent = true)
        }
    }

    // ---------------------------------------------------------------- 写入

    /**
     * 把计划写进文件。
     *
     * 反馈只有两种：全成功 → toast；有失败或警告 → 弹窗列清单。
     */
    fun runApply(items: List<PhotoItem>) {
        if (applying) return
        val submittedPaths = items.mapTo(HashSet()) { it.path }
        val pairs = items.mapNotNull { p ->
            val t = targetOf(p)
            if (t.hasWork) p to t else null
        }
        // 预先过滤「已经是目标值」的项目，避免明知无需写入还弹进度框闪一下
        val actionable = pairs.filter { (p, t) ->
            !WriteDecider.decide(p, t, gpsProvided = false).skipEntirely
        }
        if (actionable.isEmpty()) {
            for (i in photos.indices) {
                if (photos[i].path in submittedPaths && !photos[i].plan.isEmpty) {
                    photos[i] = photos[i].copy(plan = TimePlan.AUTO)
                }
            }
            toast(if (pairs.isEmpty()) "时间没有变化" else "已经是目标值，无需写入")
            return
        }
        val saveAsPairs = actionable.filter { (p, _) -> isSaveAs(p) }
        val inPlacePairs = actionable.filter { (p, _) -> !isSaveAs(p) }
        applying = true
        progressDone = 0
        // 单张照片写得极快，不弹进度框避免一闪而过
        progressTotal = if (actionable.size > 1) actionable.size else 0
        scope.launch {
            val allResults = ArrayList<Applier.ItemResult>(actionable.size)
            val createdItems = ArrayList<Pair<PhotoItem, PhotoItem>>(saveAsPairs.size)
            if (saveAsPairs.isNotEmpty()) {
                val clonePairs = ArrayList<Pair<PhotoItem, TargetTimes>>(saveAsPairs.size)
                val cloneOriginals = HashMap<String, PhotoItem>(saveAsPairs.size)
                val failedClones = ArrayList<Applier.ItemResult>()
                withContext(Dispatchers.IO) {
                    saveAsPairs.forEach { (origItem, targetTimes) ->
                        val cloneFile = MediaTransfer.cloneForSaveAs(origItem.file)
                        if (cloneFile == null) {
                            failedClones.add(
                                Applier.ItemResult(origItem.path, origItem.name, false, "另存新文件失败", null, targetTimes)
                            )
                        } else {
                            cloneOriginals[cloneFile.absolutePath] = origItem
                            clonePairs.add(origItem.copy(file = cloneFile) to targetTimes)
                        }
                    }
                }
                val rSaveAs = if (clonePairs.isNotEmpty()) {
                    Applier.apply(ctx, clonePairs, false, null) { done, _ ->
                        if (actionable.size > 1) {
                            mainHandler.post { progressDone = done; progressTotal = actionable.size }
                        }
                    }
                } else {
                    Applier.Outcome(0, failedClones.size, failedClones)
                }
                withContext(Dispatchers.IO) {
                    rSaveAs.results.forEach { res ->
                        val origItem = cloneOriginals[res.path] ?: return@forEach
                        val f = File(res.path)
                        if (!res.ok || res.unchanged) {
                            runCatching { f.delete() }
                        } else {
                            MediaRefresh.forceScan(ctx.applicationContext, res.path)
                            val scanned = PhotoScanner.scanFiles(
                                ctx,
                                listOf(f to f.extension.lowercase())
                            ).firstOrNull()
                            val finalItem = (scanned ?: origItem.copy(file = f)).copy(
                                exifTime = res.shotRead ?: res.times.shot ?: scanned?.exifTime ?: origItem.exifTime,
                                mediaModify = res.modifyRead ?: res.times.modify ?: scanned?.mediaModify ?: origItem.mediaModify,
                                plan = TimePlan.AUTO
                            )
                            createdItems.add(origItem to finalItem)
                        }
                    }
                }
                allResults.addAll(failedClones)
                allResults.addAll(rSaveAs.results)
            }

            if (inPlacePairs.isNotEmpty()) {
                val baseDone = saveAsPairs.size
                val rInPlace = Applier.apply(ctx, inPlacePairs, false, null) { done, _ ->
                    if (actionable.size > 1) {
                        mainHandler.post { progressDone = baseDone + done; progressTotal = actionable.size }
                    }
                }
                allResults.addAll(rInPlace.results)
            }

            // 用**回读值**更新，不能用计划值；同时清除本次临时提交的 manual plan，避免后续复用残留计划
            val okByPath = allResults.filter { it.ok }.associateBy { it.path }
            for (i in photos.indices) {
                val p = photos[i]
                if (p.path !in submittedPaths && p.path !in okByPath) continue
                val hit = okByPath[p.path]
                photos[i] = if (hit != null) {
                    p.copy(
                        exifTime = hit.shotRead ?: p.exifTime,
                        mediaModify = hit.modifyRead ?: (hit.times.modify ?: p.mediaModify),
                        plan = TimePlan.AUTO
                    )
                } else {
                    p.copy(plan = TimePlan.AUTO)
                }
            }
            createdItems.forEach { (origItem, newItem) ->
                registerSavedAsItem(origItem.path, newItem, switchViewer = (currentRoute == AppRoute.VIEWER))
            }
            applying = false
            saveCache()
            val touched = allResults.any { it.ok && !it.unchanged } || createdItems.isNotEmpty()
            if (touched) {
                backupEpoch++
                refreshGpsPlan()
            }
            val mergedOutcome = Applier.Outcome(
                ok = allResults.count { it.ok },
                fail = allResults.count { !it.ok },
                results = allResults
            )
            // 全成功只 toast：让用户为了「知道了」再点一下，纯粹是打断。
            // 有失败或警告才弹窗 —— 那类信息 toast 显示不下，也不能一闪而过。
            if (mergedOutcome.fail == 0 && mergedOutcome.warnCount == 0) {
                toast(
                    when {
                        createdItems.isNotEmpty() && inPlacePairs.isEmpty() -> when {
                            createdItems.size == 1 -> "已另存为 ${createdItems.first().second.name}"
                            else -> "已另存并写入 ${createdItems.size} 项"
                        }
                        mergedOutcome.ok > 0 && mergedOutcome.unchangedCount == mergedOutcome.ok -> "已经是目标值，无需写入"
                        mergedOutcome.ok == 1 -> "时间已写入"
                        else -> "已写入 ${mergedOutcome.ok} 项"
                    }
                )
            } else {
                outcome = mergedOutcome
            }
        }
    }

    // ---------------------------------------------------------------- 重命名

    /**
     * 重命名用的时间：优先用户设定的拍摄时间，其次文件里现存的 EXIF / 视频头，最后才是推断值。
     * 和「应用」用的是同一套解析，所以「先改时间再改名」和「先改名再改时间」结果一致。
     */
    fun nameTimeOf(p: PhotoItem): LocalDateTime? =
        targetOf(p).shot ?: p.exifTime ?: p.guessTime

    /**
     * 按模板批量改名（遵循勾选顺序或当前列表顺序，并支持 `{nnn}` 补零序号）。
     *
     * 只动文件名：扩展名、时间、GPS、媒体库里的两列全都不碰。
     * 改完必须把内存里的 `file` 一起换掉，否则网格用旧路径取缩略图会全部变成灰块。
     */
    fun runRename(template: String, orderedPaths: List<String>? = null) {
        renameOpen = false
        val parsed = RenameTemplate.parse(template).getOrNull()
        if (parsed == null) {
            message = "重命名模板不可用"
            return
        }
        // 视频用换过前缀的模板：IMG_yyyyMMdd_HHmmss → VID_yyyyMMdd_HHmmss。
        // 换不动（模板里没有可识别前缀）时两者同一套，靠扩展名区分。
        val videoTemplate = RenameTemplate.videoVariant(template)
        val videoParsed = if (videoTemplate == template) parsed
        else RenameTemplate.parse(videoTemplate).getOrNull() ?: parsed

        val currentScope = scopeItems()
        val orderedScope = if (orderedPaths != null) {
            val byPath = currentScope.associateBy { it.path }
            val explicit = orderedPaths.mapNotNull { byPath[it] }
            val seen = explicit.mapTo(HashSet(explicit.size * 2)) { it.path }
            explicit + currentScope.filter { it.path !in seen }
        } else {
            currentScope
        }

        val pairs = orderedScope.mapNotNull { p ->
            nameTimeOf(p)?.let { p to it }
        }
        if (pairs.isEmpty()) {
            message = "这些项没有拍摄时间"
            return
        }

        if (selectionMode && orderedPaths != null && !selectionState.bySelectAll) {
            // 若用户在重命名弹窗里微调了顺序，同步反映到当前勾选顺序上
            val hidden = selectionState.paths.filter { path -> currentScope.none { it.path == path } }
            selectionState = selectionState.withOrderedPaths(hidden + orderedScope.map { it.path }, bySelectAll = false)
        }

        val tasks = pairs.map { (p, time) ->
            val base = RenameTemplate.format(if (p.isVideo) videoParsed else parsed, time)
            p to base
        }
        renaming = true
        progressDone = 0
        progressTotal = tasks.size
        scope.launch {
            val results = withContext(Dispatchers.IO) {
                MediaRenamer.Session(ctx).renameBatch(tasks) { done ->
                    mainHandler.post { progressDone = done }
                }
            }

            // 成功的按映射一次性更新内存 file（用原子映射避免 A↔B 互换时 indexOfFirst 撞到中间态）
            val oldToNew = HashMap<String, String>(results.size * 2)
            results.forEach { r ->
                val np = r.newPath ?: return@forEach
                if (np != r.oldPath) oldToNew[r.oldPath] = np
            }
            if (oldToNew.isNotEmpty()) {
                val touchedPaths = (oldToNew.keys + oldToNew.values).toList()
                withContext(Dispatchers.IO) {
                    ImageLoader.clearDiskForPaths(touchedPaths)
                }
                // 同一事务内更新路径并递增图片版本号，防止 LazyGrid 同名槽位（互换/前移顶替）沿用旧位图
                Snapshot.withMutableSnapshot {
                    ImageLoader.invalidateMemoryAndVersions(touchedPaths)
                    for (i in photos.indices) {
                        val np = oldToNew[photos[i].path] ?: continue
                        photos[i] = photos[i].copy(file = File(np))
                    }
                }
                val movedMtimes = HashMap<String, Long>(oldToNew.size * 2)
                oldToNew.keys.forEach { oldPath ->
                    cacheMtime.remove(oldPath)?.let { mt -> movedMtimes[oldPath] = mt }
                }
                oldToNew.forEach { (oldPath, newPath) ->
                    movedMtimes[oldPath]?.let { mt -> cacheMtime[newPath] = mt }
                }
                selectionState = selectionState.remapPaths(oldToNew)
                similarityAnchorPath?.let { cur ->
                    oldToNew[cur]?.let { similarityAnchorPath = it }
                }
                var coversChanged = false
                customCovers.forEach { (albumPath, coverPath) ->
                    val newCover = oldToNew[coverPath]
                    if (newCover != null && newCover != coverPath) {
                        AlbumStore.setCover(ctx, albumPath, newCover)
                        coversChanged = true
                    }
                }
                if (coversChanged) customCovers = AlbumStore.loadCovers(ctx)
                albums = withCustomCovers(
                    albums.map { a ->
                        val c = a.coverPath
                        val nc = if (c != null) oldToNew[c] ?: c else null
                        if (nc == c) a else a.copy(coverPath = nc)
                    }
                )
            }

            renaming = false
            saveCache()
            val failed = results.filter { !it.ok }
            // 全成功只 toast；失败才弹窗，且只报第一条原因 —— 同一批失败通常是同一个原因
            if (failed.isEmpty()) {
                toast(if (oldToNew.isEmpty()) "文件名已是最新" else "已重命名 ${oldToNew.size} 项")
            } else {
                message = "重命名 ${oldToNew.size} 项，失败 ${failed.size} 项"
            }
        }
    }

    // ---------------------------------------------------------------- 删除

    /**
     * 删掉之后把本地列表、相册摘要和缓存清理干净，不必再重新扫一遍盘。
     *
     * 采用单次整批替换 [Snapshot.withMutableSnapshot]，避免在大列表上循环逐项删除触发千次数组搬移与重组风暴。
     */
    fun removeLocal(
        paths: Set<String>,
        precomputedAlbums: List<AlbumEntry>? = null,
        coversForgotten: Boolean = false
    ) {
        if (paths.isEmpty()) return
        val nextPhotos = ArrayList<PhotoItem>(photos.size)
        for (p in photos) {
            if (p.path !in paths) nextPhotos.add(p)
        }
        if (nextPhotos.size != photos.size) {
            Snapshot.withMutableSnapshot {
                photos.clear()
                photos.addAll(nextPhotos)
            }
        }
        albums = precomputedAlbums ?: run {
            val byDirGone = HashMap<String, Int>()
            paths.forEach { p ->
                val dir = File(p).parent.orEmpty()
                byDirGone[dir] = (byDirGone[dir] ?: 0) + 1
            }
            val remainCountByDir = HashMap<String, Int>()
            val firstRemainByDir = HashMap<String, String>()
            for (p in nextPhotos) {
                if (p.dirPath in byDirGone) {
                    remainCountByDir[p.dirPath] = (remainCountByDir[p.dirPath] ?: 0) + 1
                    firstRemainByDir.putIfAbsent(p.dirPath, p.path)
                }
            }
            withCustomCovers(
                albums.map { a ->
                    val gone = byDirGone[a.path] ?: 0
                    if (gone == 0) a else {
                        val remainCount = remainCountByDir[a.path] ?: 0
                        a.copy(
                            photoCount = (a.photoCount - gone).coerceAtLeast(remainCount),
                            coverPath = if (a.coverPath != null && a.coverPath in paths) {
                                firstRemainByDir[a.path]
                            } else {
                                a.coverPath
                            }
                        )
                    }
                }
            )
        }
        if (!coversForgotten) ImageLoader.forget(paths)
        paths.forEach { gpsOverrides.remove(it) }
        paths.forEach { cacheMtime.remove(it) }
        if (similarityAnchorPath in paths) similarityAnchorPath = null
        refreshGpsPlan()
        saveCache()
        // 删掉的正好是详情页里看的那张：把详情页弹掉，别留一个空壳页
        if (currentRoute == AppRoute.VIEWER) {
            popTo(AppRoute.VIEWER)
        }
        viewerIndex = null
        viewerPaths = null
        // 删完退出多选（这里不调 exitSelection，那个函数定义在后面）
        if (selectionMode) {
            selectionMode = false
            selectionState = OrderedSelection()
        }
    }

    /**
     * 真正执行删除：
     * - [moveToTrash] = true：移入应用专属回收站（`DCIM/.photoTimeTrash`），可恢复；
     * - [moveToTrash] = false：直接从存储设备彻底删除，不可恢复。
     */
    fun doDelete(items: List<PhotoItem>, moveToTrash: Boolean = true) {
        if (deleting || transferring || applying || gpsWorking || items.isEmpty()) return
        deletePending = null
        deleting = true
        progressTitle = if (moveToTrash) "正在移入回收站" else "正在彻底删除"
        progressDone = 0
        progressTotal = if (items.size > 1) items.size else 0

        val paths = items.map { it.path }
        val reporter = createProgressReporter(paths.size)
        val albumsSnap = albums
        val coversSnap = customCovers
        val root = File(rootPath.trim())
        val extraEmptySnap = createdAlbumDirs

        scope.launch {
            var movedPaths: Set<String> = emptySet()
            var nextAlbums: List<AlbumEntry>? = null
            var reloadedCovers: Map<String, String>? = null
            val r = try {
                withContext(Dispatchers.IO) {
                    val res = if (moveToTrash) {
                        TrashBin.moveToTrash(ctx, paths, reporter)
                    } else {
                        TrashBin.deletePermanently(ctx, paths, reporter)
                    }
                    val failedSet = res.failed.toHashSet()
                    val okPaths = paths.filterTo(HashSet(paths.size)) { it !in failedSet }
                    movedPaths = okPaths
                    if (okPaths.isNotEmpty()) {
                        ImageLoader.forget(okPaths)
                        val affectedDirs = okPaths.mapTo(HashSet()) { File(it).parent.orEmpty() }
                        val (merged, stale) = mergeAlbumDirsOffMain(
                            albumsSnap,
                            affectedDirs,
                            root,
                            extraEmptySnap,
                            coversSnap
                        )
                        nextAlbums = merged
                        if (stale.isNotEmpty()) {
                            reloadedCovers = AlbumStore.loadCovers(ctx)
                        }
                    }
                    res
                }
            } finally {
                deleting = false
                progressTotal = 0
            }

            if (reloadedCovers != null) customCovers = reloadedCovers!!
            removeLocal(movedPaths, precomputedAlbums = nextAlbums, coversForgotten = true)
            if (r.failed.isEmpty()) {
                toast(if (moveToTrash) "已移到回收站 ${r.ok} 项" else "已彻底删除 ${r.ok} 项")
            } else {
                val verb = if (moveToTrash) "移到回收站" else "彻底删除"
                message = "${verb} ${r.ok} 项，失败 ${r.failed.size} 项"
            }
        }
    }

    // ---------------------------------------------------------------- 选择 / 方案

    fun runTransfer(items: List<PhotoItem>, targetAlbum: AlbumEntry, mode: MediaTransfer.Mode) {
        if (transferring || deleting || applying || gpsWorking || items.isEmpty()) return
        transferPending = null
        val targetDir = targetAlbum.folder
        transferring = true
        progressTitle = if (mode == MediaTransfer.Mode.MOVE) "正在移动到「${targetAlbum.name}」" else "正在复制到「${targetAlbum.name}」"
        progressDone = 0
        progressTotal = if (items.size > 1) items.size else 0

        val reporter = createProgressReporter(items.size)
        val albumsSnap = albums
        val coversSnap = customCovers
        val root = File(rootPath.trim())
        val extraEmptySnap = createdAlbumDirs
        val affectedDirs = (items.map { it.dirPath } + targetAlbum.path).toSet()

        scope.launch {
            var nextAlbums: List<AlbumEntry>? = null
            var reloadedCovers: Map<String, String>? = null
            val batch = try {
                withContext(Dispatchers.IO) {
                    val res = MediaTransfer.transfer(ctx, items, targetDir, mode, reporter)
                    val succeeded = res.entries.filter { it.ok }
                    if (succeeded.isNotEmpty()) {
                        if (mode == MediaTransfer.Mode.MOVE) {
                            ImageLoader.forget(succeeded.map { it.oldPath })
                        }
                        val (merged, stale) = mergeAlbumDirsOffMain(
                            albumsSnap,
                            affectedDirs,
                            root,
                            extraEmptySnap,
                            coversSnap
                        )
                        nextAlbums = merged
                        if (stale.isNotEmpty()) {
                            reloadedCovers = AlbumStore.loadCovers(ctx)
                        }
                    }
                    res
                }
            } finally {
                transferring = false
                progressTotal = 0
            }

            val succeeded = batch.entries.filter { it.ok }
            if (succeeded.isNotEmpty()) {
                val okByOld = succeeded.associateBy { it.oldPath }
                val targetLoaded = targetAlbum.path in completedAlbums || photos.any { it.dirPath == targetAlbum.path }
                if (mode == MediaTransfer.Mode.MOVE) {
                    val nextPhotos = ArrayList<PhotoItem>(photos.size)
                    for (p in photos) {
                        val hit = okByOld[p.path]
                        if (hit == null) {
                            nextPhotos.add(p)
                        } else {
                            val np = hit.newPath
                            if (np != null && targetLoaded) {
                                nextPhotos.add(p.copy(file = File(np)))
                                val mt = hit.mtimeMs ?: cacheMtime[p.path]
                                if (mt != null) cacheMtime[np] = mt
                            }
                            cacheMtime.remove(p.path)
                            gpsOverrides.remove(p.path)
                        }
                    }
                    Snapshot.withMutableSnapshot {
                        photos.clear()
                        photos.addAll(nextPhotos)
                    }
                    if (currentRoute == AppRoute.VIEWER) {
                        viewerPaths = viewerPaths?.map { p -> okByOld[p]?.newPath ?: p }
                    }
                    if (selectionMode) {
                        selectionMode = false
                        selectionState = OrderedSelection()
                    }
                } else {
                    if (targetLoaded) {
                        val srcByPath = items.associateBy { it.path }
                        val added = ArrayList<PhotoItem>(succeeded.size)
                        succeeded.forEach { entry ->
                            val srcItem = srcByPath[entry.oldPath] ?: return@forEach
                            val np = entry.newPath ?: return@forEach
                            added.add(srcItem.copy(file = File(np), plan = TimePlan.AUTO))
                            val mt = entry.mtimeMs ?: cacheMtime[entry.oldPath]
                            if (mt != null) cacheMtime[np] = mt
                        }
                        if (added.isNotEmpty()) {
                            Snapshot.withMutableSnapshot {
                                photos.addAll(added)
                            }
                        }
                    }
                    if (selectionMode) {
                        selectionMode = false
                        selectionState = OrderedSelection()
                    }
                }

                if (reloadedCovers != null) customCovers = reloadedCovers!!
                if (nextAlbums != null) albums = nextAlbums!!
                refreshGpsPlan()
                saveCache()
            }

            val verb = if (mode == MediaTransfer.Mode.MOVE) "移动" else "复制"
            when {
                batch.okCount == 0 && batch.skippedSameDir > 0 && batch.failCount == 0 ->
                    toast("所选照片已在「${targetAlbum.name}」中")
                batch.failCount == 0 && batch.skippedSameDir > 0 ->
                    toast("已${verb} ${batch.okCount} 项（略过已在目标相册的 ${batch.skippedSameDir} 项）")
                batch.failCount == 0 ->
                    toast("已${verb} ${batch.okCount} 项")
                else ->
                    message = "${verb}完成 ${batch.okCount} 项，失败 ${batch.failCount} 项"
            }
        }
    }

    /** 将时间修改计划写入 [photos] 并立即把最新的 [PhotoItem] 列表交给 [runApply]（避免读取重组前的旧列表快照） */
    fun applyTimePlan(paths: Set<String>, plan: TimePlan) {
        val updated = ArrayList<PhotoItem>(paths.size)
        for (i in photos.indices) {
            val p = photos[i]
            if (p.path in paths) {
                val np = p.copy(plan = plan)
                photos[i] = np
                updated.add(np)
            }
        }
        if (updated.isNotEmpty()) runApply(updated)
    }

    // 有权限后自动建一次索引，打开就能看到相册
    /**
     * 回到前台时静默对账。
     *
     * 外部相册/文件管理器删了照片、别的 app 改了 EXIF，用户切回来就该看到变化。
     * 对账只 stat 不读 EXIF，代价很小；正在加载时跳过，避免和下拉刷新打架。
     */
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME || !hasAccess || indexing) return@LifecycleEventObserver
            // 初次授权返回时，由下面的 LaunchedEffect(hasAccess) 负责首次建索引，避免与 refreshAlbumIndex 抢占状态
            if (!indexed) return@LifecycleEventObserver
            if (currentRoute == AppRoute.VIEWER) {
                viewerRefreshEpoch++
            }
            val a = currentAlbum
            when {
                // 在首页：若后台有未完成的相册正在读，不重置、只在空闲时轻量核对封面摘要
                a == null -> refreshAlbumIndex()
                // 在「全部照片」里：对所有已加载过的真实目录增量对账（@all 本身不是物理目录）
                a.isAll -> if (!loadingAlbum && activeAlbumPath == null) {
                    val loaded = albums.filter { !it.isAll && it.path in completedAlbums }
                    if (loaded.isNotEmpty()) syncAlbums(loaded, silent = true)
                }
                // 在相册里：对这一目录增量对账
                !loadingAlbum && activeAlbumPath == null -> syncAlbums(listOf(a), silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(hasAccess) {
        if (!hasAccess || indexed || albums.isNotEmpty() || indexing) return@LaunchedEffect
        val cached = withContext(Dispatchers.IO) { PhotoCache.load(ctx) }
        val hasCache = cached.isNotEmpty() && photos.isEmpty()
        if (hasCache) {
            cached.forEach {
                cacheMtime[it.item.path] = it.mtimeMs
                completedAlbums.add(it.item.dirPath)
            }
            photos.addAll(cached.map { it.item })
            // 关键：从缓存派生相册摘要立刻铺首页，不再等全量 scanAlbums
            albums = withCustomCovers(
                AlbumEntry.fromCache(
                    cached.map { it.item.path to it.mtimeMs },
                    File(rootPath.trim()),
                    extraEmptyDirs = createdAlbumDirs
                )
            )
            indexed = true
            indexInfo = "缓存 ${photos.size} 项 · 正在后台核对"
        }
        startIndex(silent = hasCache)
    }

    /**
     * 地图引擎预热。
     *
     * 高德第一次建图要加载 so、起 GL 线程，那一段就是几百毫秒 —— 用户看到的是
     * "进了地图页，中间白着半天"。同意过隐私政策、key 也正常的用户，
     * 进相册后空闲时先把引擎建出来（MapView 建好但不挂窗口，不占屏幕也不画东西），
     * 之后第一次进地图页就只剩"挂上去 + 画点画线"。
     *
     * 跳过条件：没同意隐私政策（合规要求）、key 没配好（建了也是白屏）。
     * 失败不处理：MapCore 自己会置 broken，真正进地图页时会走降级面板。
     */
    LaunchedEffect(hasAccess) {
        if (!hasAccess) return@LaunchedEffect
        val prefs = ctx.getSharedPreferences("map_stage", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("amap_consent", false) || !MapConfig.keyReady) return@LaunchedEffect
        // 先让首页把活干完（读缓存、起扫描），再把主线程借给地图引擎
        delay(1_500)
        // 已经建过了（用户手快、先开了地图页）就什么都别做：
        // 再 obtain 一次会把它从那个页面上摘下来，地图直接白掉
        if (MapCore.current != null) return@LaunchedEffect
        runCatching { MapCore.obtain(ctx, ctx as? Activity) }
    }

    val viewer = viewerIndex
    val evidence = gpsEvidence
    /**
     * 详情页的浏览集合。
     *
     * 从某个分组或核对地图进来时用那一批，否则就是网格当前的筛选结果。
     * 按路径回查 [photos] 而不是直接用快照：改过时间/位置之后，
     * 详情页要看到的是新值，不是点进来那一刻的旧对象。
     *
     * 只在详情页开着时才算这一份映射 —— 网格页没有理由为它付一次全量哈希。
     */
    val viewerItems: List<PhotoItem> = if (viewer == null) {
        ordered
    } else {
        val paths = viewerPaths
        if (paths == null) {
            ordered
        } else {
            val byPath = photos.associateBy { it.path }
            paths.mapNotNull { byPath[it] }
        }
    }
    // ---- 页面 ----
    // 栈顶是谁就渲染谁。以前是一条 if/else 链：分支顺序就是优先级，
    // viewer 排在 positionTarget 前面时「从地图点缩略图」永远打不开详情；
    // 现在是「谁在栈顶谁显示」，返回由栈决定，不再有 viewerFromPreview 这类标记。
    // 栈顶是谁就渲染谁。分支之间互不遮挡，也不再有「顺序即优先级」。
    // 系统返回由上面的 BackHandler 统一处理（栈深 > 1 才拦截）。
    // ---- 页面切换（iOS 式 push/pop）----
    // 容器自己摆两层：位移 = f(进度)、层级由"谁在上"决定，不再依赖任何组件的绘制顺序。
    // 传进来的就是「任意 route 画一页」，所以离场那一页能带着自己的内容完整滑出去。
    // 相册（含首页的相册列表与网格）**常驻**：它是每次"进出子页面"都要回来的那一页。
    // 一万张的网格重新组合一次要重建一万条的 entries、再组合几十个格子，
    // 那一下正好压在返回动画的第一帧上 —— 现在它被压下去时只是停到屏幕外，回来时原地滑回。
    // 只保活这一页，是因为它没有地图（进程内只有一个 MapView，两页同时要会互相摘走）。
    val appColors = AppColor.colors
    Box(Modifier.fillMaxSize()) {
    SlideStack(
        state = currentRoute,
        forward = navForward,
        keepAlive = { it == AppRoute.GALLERY }
    ) { route ->
                when (route) {

                    AppRoute.MAP_PIN -> {
                        val curPin = mapPin
                        MapStage(
                            pin = curPin,
                            onClose = { back() },
                            onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                            nearbyMaxTotal = pinNearbyMaxTotal,
                            onNearbyMaxChange = { nextX -> updateSharedPinNearbyMax(nextX) }
                        )
                    }

                    AppRoute.MAP_DOTS -> {
                        // 落点预览：关掉就回补全面板 —— 它是从那儿按进来的，返回栈自己记得。
                        // 这里**不清 gpsDots**：清了之后退出动画里这一页会变成空白
                        // （MapStage 拿不到落点就只剩一张空地图）。下次点进来 openGpsDots() 会重算。
                        MapStage(
                            pin = null,
                            onClose = { back() },
                            dots = gpsDots
                        )
                    }

                    AppRoute.TRAIL -> {
                        // 地图足迹：线按拍摄时间连，点停留点进那一处第一张照片的详情。
                        // 详情页压在这一页上面，返回时线还在（栈自己记得），不用手工恢复。
                        val t = trailTrack
                        if (t != null) MapStage(
                            // 基础地图跟着转场一起加载，线点等停稳后再画（见 overlayMs）
                            overlayMs = NAV_MS.toLong(),
                            pin = null,
                            onClose = {
                                // trailTrack 先留着：清了之后退出动画里这一页就只剩背景。
                                // 下次 openTrail() 会用新的一批点重建，不会串。
                                MapCameraMemo.clear()
                                back()
                            },
                            trail = t,
                            onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                            // 真要带走时再导出；和地图上这条线用同一批照片，不另挑一遍
                            onExportGpx = {
                                exportTrail(
                                    if (ordered.any { it.params.hasGps }) ordered else albumPhotos,
                                    "${t.title} 足迹"
                                )
                            }
                        )
                    }

                    AppRoute.PICK -> {
                        // 「位置选点」：显示推断依据 + 点地图 / 拖针改位置。
                        // 关掉回上一页（详情页或逐条预览），点「确认」才写文件。
                        //
                        // 目标状态**不能**在返回那一刻清：离场动画期间这一页还在组合里，
                        // 一清它就走到下面的"空壳"分支，用户看到的就是"选点页内容瞬间消失"。
                        // 改成这一页真正离开组合、且栈里已经没有 PICK 时再清
                        // （被地图里的详情页压住时不能清，否则回来会变成空壳自动弹出）。
                        DisposableEffect(Unit) {
                            onDispose { syncPickSessionWithBackStack() }
                        }
                        if (backStack.count { it == AppRoute.PICK } <= pickSessionStack.size) {
                            syncPickSessionWithBackStack()
                        }
                        val target = positionTarget
                        val batch = positionBatch
                        if (batch != null) {
                            // 批量模式：汇总并去重所选各张照片参考的定位照片，辅助用户判断共同地点
                            val batchTimeText = batch.firstNotNullOfOrNull { it.displayTime }
                                ?.format(PICK_TIME_FMT)
                                ?.let { "$it · 共 ${batch.size} 张" }
                                ?: "已选 ${batch.size} 张 · 同一地点"
                            MapStage(
                                pin = null,
                                onClose = { if (backStack.last() == AppRoute.PICK) back() },
                                evidence = evidence,
                                onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                                nearbyMaxTotal = gpsParams.nearbyContextMaxTotal,
                                onNearbyMaxChange = { nextX ->
                                    val nextParams = gpsParams.copy(nearbyContextMaxTotal = nextX)
                                    gpsParams = nextParams
                                    val plan = gpsPlan ?: buildGpsPlan(nextParams)
                                    gpsEvidence = GpsEvidence.forBatch(
                                        targetKeys = batch.map { it.path },
                                        name = "已选 ${batch.size} 张",
                                        samples = gpsSamples(),
                                        plan = plan,
                                        params = nextParams,
                                        timeText = batchTimeText
                                    )
                                },
                                picking = PickState(
                                    name = "已选 ${batch.size} 张",
                                    timeText = batchTimeText,
                                    photoPath = null,
                                    current = positionDraft,
                                    auto = positionAuto,
                                    hint = positionHint,
                                    onPoint = { positionDraft = it },
                                    onReset = { positionDraft = positionAuto },
                                    onConfirm = {
                                        val g = positionDraft
                                        if (g == null) {
                                            toast("还没选位置")
                                        } else {
                                            // 先出栈：离场那一帧还要显示这张地图
                                            if (backStack.last() == AppRoute.PICK) back()
                                            writeBatchLocation(batch, g)
                                        }
                                    }
                                )
                            )
                        } else if (target == null) {
                            // 「确认 / 关闭」都是先清目标再出栈。可栈里可能还压着**另一层** PICK：
                            // 地图里点参考缩略图 → 详情页 → 再「设置位置」会再压一层，
                            // 返回时就会落到这个没有目标的空壳上。以前这里什么都不画 —— 白屏卡住。
                            // 自动出栈，把空壳一路排掉。
                            // 加一层栈顶判断：退出动画期间这一页还在组合里，若此刻再调 back()
                            // 会把它下面那一页也退掉。
                            LaunchedEffect(Unit) { if (backStack.last() == AppRoute.PICK) back() }
                        } else MapStage(
                            pin = null,
                            onClose = {
                                // 只出栈；状态清理由上面的 DisposableEffect 负责
                                // （镜头记忆一并丢掉，下次进来重新 fit 到这张的位置）
                                if (backStack.last() == AppRoute.PICK) back()
                            },
                            evidence = evidence,
                            onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                            nearbyMaxTotal = when {
                                positionModifying -> pinNearbyMaxTotal
                                evidence != null -> gpsParams.nearbyContextMaxTotal
                                else -> null
                            },
                            onNearbyMaxChange = when {
                                positionModifying -> { nextX -> updateSharedPinNearbyMax(nextX) }
                                evidence != null -> { nextX ->
                                    val nextParams = gpsParams.copy(nearbyContextMaxTotal = nextX)
                                    gpsParams = nextParams
                                    val plan = gpsPlan ?: buildGpsPlan(nextParams)
                                    gpsEvidence = GpsEvidence.of(
                                        targetKey = target.path,
                                        name = target.name,
                                        samples = gpsSamples(),
                                        plan = plan,
                                        params = nextParams,
                                        writeLow = false,
                                        override = positionDraft
                                    )
                                }
                                else -> null
                            },
                            picking = PickState(
                                name = target.name,
                                timeText = target.displayTime?.format(PICK_TIME_FMT) ?: "无时间",
                                title = if (positionModifying) "修改位置" else "添加位置",
                                photoPath = target.path,
                                current = positionDraft,
                                auto = positionAuto,
                                hint = positionHint,
                                isModify = positionModifying,
                                nearby = if (positionModifying) positionNearby else emptyList(),
                                onPoint = { geo ->
                                    // 仅更新本次选点页面内的临时草稿位置；
                                    // 必须等点击「确认」写入后才影响全局参考，未确认直接返回不污染其他照片。
                                    positionDraft = geo
                                },
                                onReset = {
                                    // 修改位置时重置回该照片当前位置；添加位置时回到参考图算出来的位置
                                    val existing = target.params.lat?.let { la ->
                                        target.params.lon?.let { lo -> GeoPoint(la, lo) }
                                    }?.takeIf { it.isValid }
                                    positionDraft = if (positionModifying) (existing ?: positionAlgo) else positionAlgo
                                    gpsOverrides.remove(target.path)
                                },
                                onConfirm = {
                                    val g = positionDraft
                                    if (g == null) {
                                        toast("还没选位置")
                                    } else {
                                        // 来源按「用户动没动指针」定，不按「从哪一页写的」定：
                                        // 没动过就是算法的推断值 → 写 INFERRED_*；动过才算手动选点。
                                        val fix = (gpsPlan ?: buildGpsPlan(gpsParams)).byKey[target.path]
                                        val existing = target.params.lat?.let { la ->
                                            target.params.lon?.let { lo -> GeoPoint(la, lo) }
                                        }
                                        // 只要未手动移动过默认推算针，均保留算法推算来源标记（包含低置信）
                                        val inferred = fix?.takeIf { it.source.isInferred }
                                        val marker = when {
                                            // 原样确认一个已经存在的坐标：没变化，别把原图坐标改标成手动
                                            existing != null && g == existing -> null
                                            // 指针没动，用的就是高置信算法的落点
                                            !positionModifying && inferred != null && positionAlgo != null && g == positionAlgo ->
                                                inferred.source.tag +
                                                    (inferred.accuracyMeters?.let { ";ACC=" + it.roundToInt() } ?: "")
                                            else -> "MANUAL_PICK"
                                        }
                                        // 同样只出栈：离场那一帧还要显示这张地图
                                        if (backStack.last() == AppRoute.PICK) back()
                                        if (marker == null) toast("位置没有变化")
                                        else writeLocation(target, g, marker)
                                    }
                                }
                            )
                        )
                    }

                    AppRoute.PREVIEW -> {
                        val previewPlan = gpsPlan
                        if (previewPlan == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    "正在计算…",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.text3
                                )
                            }
                        } else GpsPreviewScreen(
                            plan = previewPlan,
                            items = ordered,
                            filters = previewFilters,
                            onFilters = { next ->
                                if (next != previewFilters) {
                                    previewReturnAnchor = null
                                    previewFilters = next
                                    scope.launch { previewListState.scrollToItem(0) }
                                }
                            },
                            sort = previewSort,
                            sortDesc = previewSortDesc,
                            onSort = { s, desc ->
                                if (s != previewSort || desc != previewSortDesc) {
                                    previewReturnAnchor = null
                                    previewSort = s
                                    previewSortDesc = desc
                                    scope.launch { previewListState.scrollToItem(0) }
                                }
                            },
                            isActive = currentRoute == AppRoute.PREVIEW,
                            busy = gpsWorking,
                            returnAnchor = previewReturnAnchor,
                            onCaptureAnchor = { previewReturnAnchor = it },
                            onConsumeAnchor = { previewReturnAnchor = null },
                            listState = previewListState,
                            onClose = {
                                previewReturnAnchor = null
                                back()
                            },
                            onOpen = { list, item ->
                                // list 是**当前分组**里看得见的那些，不是整个相册：
                                // 从「会写入」点进去，左右滑动就只在这批里翻。
                                // 详情页压在预览页上面，返回时预览页与分组都还在。
                                val idx = list.indexOfFirst { it.path == item.path }
                                if (idx >= 0) {
                                    viewerPaths = list.map { it.path }
                                    viewerIndex = idx
                                    go(AppRoute.VIEWER)
                                }
                            },
                            // 逐张核对：地图再压一层，关掉回到预览页
                            onEvidence = { item -> openPickPosition(item) },
                            // 多选后「设为相同地点」或「设为各自对应」
                            onSetSameLocation = { list -> openBatchPick(list) },
                            onSetEachLocation = { list -> writeEachOwnLocation(list) }
                        )
                    }

                    AppRoute.VIEWER -> {
                        // 详情页自己去翻的那一页。返回只做一件事：出栈 ——
                        // 从网格进来就回网格，从逐条预览进来就回预览，从位置选点进来就回地图。
                        //
                        // 浏览状态（viewerIndex / viewerPaths）**不能在返回时就清**：
                        // 离场动画期间这一页还在组合里、要完整地滑出去，
                        // 一清它就会变成空壳（用户看到的就是"详情页内容全没了"）。
                        // 改成等这一页真正离开组合、且栈里已经没有 VIEWER 时再清。
                        DisposableEffect(Unit) {
                            onDispose {
                                if (AppRoute.VIEWER !in backStack) {
                                    viewerIndex = null
                                    viewerPaths = null
                                }
                            }
                        }
                        val index = viewerIndex
                        if (index == null || viewerItems.isEmpty()) {
                            // 照片被删、相册重扫、或者浏览集合里的那张已经不在列表里：这里会是空的。
                            // 以前留一块白屏且只能靠返回键，现在直接把这一层弹掉。
                            // 同样判断栈顶：真在"当前页"的空壳才退；退出动画里的残影不能再退一次。
                            LaunchedEffect(Unit) {
                                if (backStack.last() == AppRoute.VIEWER) {
                                    viewerIndex = null
                                    viewerPaths = null
                                    back()
                                }
                            }
                        } else PhotoViewer(
                            items = viewerItems,
                            initialIndex = index,
                            onClose = {
                                // 退出动画期间这一页仍在组合里，它的返回键回调还可能被按到：
                                // 栈顶已经不是它了就忽略，否则一次返回会退掉两层。
                                // 注意**只出栈、不清状态** —— 清了离场那一帧就空了（见上面的 DisposableEffect）
                                if (backStack.last() == AppRoute.VIEWER) back()
                            },
                            onEditTime = { item, field -> editing = item to field },
                            onDelete = { item -> deletePending = listOf(item) },
                            onDiagnose = { item ->
                                scope.launch {
                                    diagReport = withContext(Dispatchers.IO) { Diagnose.report(ctx, item) }
                                }
                            },
                            // 左滑翻页后把当前页回写：被地图压住再回来时 PhotoViewer 会重建，
                            // 不然 initialIndex 还是最初点进来的那一张
                            onPageChanged = { page ->
                                viewerIndex = page
                                if (AppRoute.PREVIEW in backStack && AppRoute.PICK !in backStack) {
                                    viewerItems.getOrNull(page)?.path?.let { p ->
                                        previewReturnAnchor = previewReturnAnchor?.let { cur ->
                                            if (p in cur.entryPaths) cur.copy(focusPath = p) else cur
                                        }
                                    }
                                }
                            },
                            onShowMap = { item -> openMap(item) },
                            onSetLocation = { item -> openPickPosition(item) },
                            onModifyLocation = { item -> openPickPosition(item, modifyLocation = true) },
                            onClearLocation = { item -> clearLocPending = item },
                            onRestoreLocation = { item -> restoreLocPending = item },
                            onRestoreBackup = { item -> restoreBackup(item) },
                            backupEpoch = backupEpoch,
                            refreshEpoch = viewerRefreshEpoch,
                            onRefreshItem = { item -> refreshViewedPhoto(item) },
                            onMoveToAlbum = { item ->
                                transferPending = listOf(item) to MediaTransfer.Mode.MOVE
                            },
                            onCopyToAlbum = { item ->
                                transferPending = listOf(item) to MediaTransfer.Mode.COPY
                            },
                            onFindSimilar = { item -> findSimilarTo(item, popViewer = true) },
                            isSaveAsForItem = { item -> isSaveAs(item) },
                            onSavedAsCreated = { sourcePath, newItem, notice ->
                                registerSavedAsItem(sourcePath, newItem, switchViewer = true)
                                backupEpoch++
                                refreshGpsPlan()
                                saveCache()
                                toast(notice)
                            },
                            onMessage = { message = it },
                            applying = applying || transferring || deleting
                        )
                    }

                    AppRoute.GPS -> {
                        // 全屏页而不是底部抽屉：抽屉从子界面（逐条预览 / 地图 / 文件选择器）返回时
                        // 会重新进入组合，先播收起动画再播弹出动画 —— 看起来就是「消失又弹出」。
                        // 换成普通页面，返回时它一直在，不存在重新进场。
                        val plan = gpsPlan
                        if (plan == null) {
                            PanelScaffold(title = "推算位置", onBack = { back() }) {
                                Text(
                                    "正在计算…",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.text3,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            // 统计只看当前列表：按钮上写多少张，就真改多少张
                            val visibleFixes = ordered.mapNotNull { plan.byKey[it.path] }
                            val summary = GpsSummary.of(visibleFixes)
                            val sampleBase = if (gpsScope == GpsScope.ALL) photos else albumPhotos
                            val dotCount = remember(plan, ordered) {
                                val entries = ordered.mapNotNull { item ->
                                    val fix = plan.byKey[item.path] ?: return@mapNotNull null
                                    if (fix.source == GpsCluster.Source.ORIGINAL) return@mapNotNull null
                                    GpsDots.Entry(fix, item.exifTime)
                                }
                                GpsDots.of(entries).size
                            }
                            GpsPanelScreen(
                                plan = plan,
                                summary = summary,
                                params = gpsParams,
                                onConfig = { go(AppRoute.GPS_CONFIG) },
                                photoCount = sampleBase.count { !it.isVideo },
                                hasGpsCount = sampleBase.count { !it.isVideo && it.params.hasGps },
                                videoCount = sampleBase.count { it.isVideo },
                                scope = gpsScope,
                                albumCount = albumPhotos.count { !it.isVideo },
                                allCount = photos.count { !it.isVideo },
                                onScope = { s ->
                                    setGpsScope(s)
                                    // 「全部相册」还没加载过：先把没读过的相册读进来，
                                    // 否则两档拿到的是同一批照片，切了等于没切
                                    if (s == GpsScope.ALL && !loadedAll && !loadingAlbum) syncAlbums(albums, markAllLoaded = true)
                                },
                                working = gpsWorking,
                                onPreview = { go(AppRoute.PREVIEW) },
                                onDots = { openGpsDots() },
                                dotCount = dotCount,
                                scroll = gpsScroll,
                                onBack = { if (!gpsWorking) back() }
                            )
                        }
                    }

                    AppRoute.GPS_CONFIG -> {
                        PanelScaffold(
                            title = "推算参数",
                            actions = {
                                AppTopBarTextAction(
                                    text = "恢复默认",
                                    enabled = gpsParams != GpsCluster.Params(),
                                    onClick = { updateGpsParams(GpsCluster.Params()) }
                                )
                            },
                            onBack = { back() }
                        ) {
                            GpsConfigScreen(
                                params = gpsParams,
                                onParams = { updateGpsParams(it) },
                                scroll = gpsConfigScroll
                            )
                        }
                    }

                    AppRoute.TRASH -> {
                        // 回收站压在设置页上面（从设置进来），返回自动回设置
                        TrashScreen(
                            entries = trashEntries,
                            loading = trashLoading,
                            working = trashWorking,
                            state = trashGridState,
                            onBack = { back() },
                            onRestore = { list -> runTrashAction(TrashBin.Action.RESTORE, list) },
                            // 彻底删除不可恢复：先记下来弹确认框，确认后才真删
                            onPurge = { list -> purgePending = list },
                            // 清空 = 删掉回收站里所有东西，同样走确认
                            onEmpty = { purgePending = trashEntries }
                        )
                    }

                    AppRoute.SETTINGS -> {
                        SettingsScreen(
                            hasAccess = hasAccess,
                            onRequestAccess = onRequestAccess,
                            exportingSamples = exportingSamples,
                            onExportSamples = { exportFieldsDialogOpen = true },
                            onShowCrash = {
                                // 设置页留着，诊断弹窗浮在上面 —— 关掉弹窗还在设置页
                                diagText = CrashLog.read(ctx) ?: "暂无崩溃记录"
                            },
                            onOpenTrash = { openTrash() },
                            hiddenAlbumCount = hiddenAlbums.count { p -> albums.any { it.path == p } },
                            onOpenHiddenAlbums = { go(AppRoute.HIDDEN_ALBUMS) },
                            onOpenAbout = { go(AppRoute.ABOUT) },
                            scroll = settingsScroll,
                            onBack = { back() }
                        )
                    }

                    AppRoute.HIDDEN_ALBUMS -> {
                        HiddenAlbumsScreen(
                            albums = albums,
                            hiddenAlbums = hiddenAlbums,
                            onToggleHidden = { albumPath, hide ->
                                hiddenAlbums = AlbumStore.toggleHiddenAlbum(ctx, albumPath, hide)
                            },
                            onRestoreAll = {
                                AlbumStore.setHiddenAlbums(ctx, emptySet())
                                hiddenAlbums = emptySet()
                                toast("已恢复全部相册显示")
                            },
                            onBack = { back() }
                        )
                    }

                    AppRoute.ABOUT -> {
                        AboutScreen(scroll = aboutScroll, onBack = { back() })
                    }

                    // 网格页（栈底）
                    else -> {
                        BackHandler(enabled = album != null || selectionMode) {
                            if (selectionMode) exitSelection() else backToAlbums()
                        }

                        // ---- 相册列表 ⇄ 相册网格：和路由切换**同一套**转场容器 ----
                        // 以前这是页内一个 22% 的位移，顶栏压根不参与（"顶栏没有动画"就是这么来的）。
                        // 现在列表和网格各自是完整一页（各带自己的顶栏），走同一个 [SlideStack]，
                        // 所以时长、曲线、视差、层级、R 角全部和别的页面一致。
                        //
                        // 下面那几百行照旧写 album / albumPhotos / ordered / groups / gridState，
                        // 靠这里**同名的局部变量**把它们换成"这一页自己的那一份" ——
                        // 离场的那一帧必须用旧相册的数据，否则切走的一瞬间网格就被清空、闪一下空白。
                        SlideStack(state = albumKey, forward = navForward) { key ->
                            val album = if (key.isEmpty()) null
                            else (currentAlbum?.takeIf { it.key == key } ?: albumMemo[key])
                            // 当前相册这一页直接复用外面那份：
                            // ① `albumPhotos` 不必再 filter 一遍一万张；
                            // ② `order` 不必再重算 —— 这一条是"从详情页返回很卡"的主因。
                            //    详情页压在栈上时这一页的组合被销毁了，回来时 `rememberOrder`
                            //    的缓存也跟着没了，一万张要重跑 20–30ms 的排序分组，
                            //    正好落在返回动画的第一帧上。外面那份从头到尾都活着（AppScreen 没被销毁）。
                            val albumPhotos = when {
                                album == null -> emptyList()
                                key == albumKey -> outerAlbumPhotos
                                album.isAll -> if (hiddenAlbums.isEmpty()) photos else photos.filter { it.dirPath !in hiddenAlbums }
                                else -> photos.filter { it.dirPath == album.path }
                            }
                            val localKeys = remember(keyword) { Keyword.parse(keyword) }
                            val localGroupMode =
                                if (sortKey.byMonth && similarityAnchorPath == null) groupModeOf(columns) else GroupMode.NONE
                            // 缓存活动态最后一次计算好的快照：返回/切出动画期间（key != albumKey）直接沿用该快照，
                            // 避免外层 order 随 currentAlbum=null 清空，同时零重排成本不卡离场第一帧。
                            val lastOrder = remember(key) { mutableStateOf<OrderSnapshot?>(null) }
                            val lastTotal = remember(key) { mutableStateOf(0) }
                            if (key == albumKey) {
                                lastOrder.value = order
                                lastTotal.value = albumPhotos.size
                            }
                            val pageFilters = key?.let { filtersByAlbum[it] } ?: emptySet()
                            val pageOrder = if (key == albumKey) order else (lastOrder.value ?: rememberOrder(
                                albumPhotos, localKeys, pageFilters, sortKey, newestFirst, localGroupMode, similarityAnchorPath
                            ))
                            val pageTotal = if (key == albumKey) albumPhotos.size else lastTotal.value.coerceAtLeast(albumPhotos.size)
                            val keywordBase = pageOrder.keywordBase
                            val ordered = pageOrder.ordered
                            val groups = pageOrder.groups
                            val pageSelectedCount = if (selectionMode) ordered.count { it.path in selectionState.pathSet } else 0
                            val pageScopeCount = if (selectionMode) pageSelectedCount else ordered.size
                            val gridState = remember(album?.key) {
                                if (album == null) LazyGridState()
                                else albumGridStates.getOrPut(album.key) { LazyGridState() }
                            }
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            // 内容一律画到系统栏后面，系统栏的避让交给各个控件自己：
                            // 顶栏是 AppTopBar（自带状态栏高度），底栏是浮层（自带手势条高度）。
                            // 以前这里用默认值，Scaffold 会把导航栏那一整条从内容里扣掉，
                            // 手势条后面就只剩一块页面背景 —— 看着就是「底部多了条白条、没沉浸」。
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            topBar = {
                                AppTopBar(
                                    modifier = Modifier
                                        .background(appColors.surfaceChrome)
                                        .statusBarsPadding(),
                                    navIconSpace = selectionMode || album != null,
                                    title = {
                                        Text(
                                            when {
                                                selectionMode -> "已选 $pageSelectedCount 项"
                                                album == null -> "相册"
                                                else -> album.name
                                            },
                                            fontWeight = FontWeight.Medium,
                                            fontSize = AppText.Title,
                                            lineHeight = AppText.TitleLine,
                                            style = AppTnum.style,
                                            color = appColors.text1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    navigationIcon = {
                                        when {
                                            selectionMode -> AppTopBarIconButton(onClick = { exitSelection() }) {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = "退出多选"
                                                )
                                            }

                                            album != null -> AppTopBarIconButton(onClick = { backToAlbums() }) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = "返回相册"
                                                )
                                            }

                                            else -> {}
                                        }
                                    },
                                    actions = {
                                        if (selectionMode) {
                                            if (pageSelectedCount == 1) {
                                                AppTopBarTextAction(
                                                    text = "找相似",
                                                    enabled = !simAnalyzing && !applying && !renaming,
                                                    onClick = {
                                                        val picked = ordered.firstOrNull { it.path in selectionState.pathSet }
                                                            ?: return@AppTopBarTextAction
                                                        findSimilarTo(picked)
                                                    }
                                                )
                                            }
                                            val allSelected = ordered.isNotEmpty() &&
                                                ordered.all { it.path in selectionState.pathSet }
                                            AppTopBarTextAction(
                                                text = if (allSelected) "取消全选" else "全选",
                                                onClick = { selectAllVisible(!allSelected) }
                                            )
                                        } else {
                                            if (album != null) {
                                                Box {
                                                    AppTopBarTextAction(
                                                        text = "位置",
                                                        enabled = albumPhotos.isNotEmpty() && !applying && !renaming && !gpsWorking,
                                                        color = appColors.text1,
                                                        leadingIcon = {
                                                            Icon(
                                                                painter = painterResource(R.drawable.ic_badge_gps),
                                                                contentDescription = null,
                                                                tint = if (albumPhotos.isNotEmpty() && !applying && !renaming && !gpsWorking)
                                                                    appColors.text1 else appColors.text4,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        },
                                                        onClick = { locMenuOpen = true }
                                                    )
                                                    AppDropdownMenu(
                                                        expanded = locMenuOpen,
                                                        onDismissRequest = { locMenuOpen = false }
                                                    ) {
                                                        AppDropdownMenuItem(
                                                            text = "地图足迹",
                                                            enabled = albumPhotos.any { it.params.hasGps },
                                                            onClick = {
                                                                locMenuOpen = false
                                                                openTrail(
                                                                    if (ordered.any { it.params.hasGps }) ordered
                                                                    else albumPhotos,
                                                                    album?.name ?: "照片"
                                                                )
                                                            }
                                                        )
                                                        AppDropdownMenuItem(
                                                            text = "推算位置",
                                                            enabled = albumPhotos.any { !it.isVideo } && !gpsWorking,
                                                            onClick = {
                                                                locMenuOpen = false
                                                                openGpsSheet()
                                                            }
                                                        )
                                                        AppDropdownDivider()
                                                        AppDropdownMenuItem(
                                                            text = "清除位置",
                                                            danger = true,
                                                            enabled = !gpsWorking,
                                                            onClick = {
                                                                locMenuOpen = false
                                                                val inferred = albumPhotos.filter { it.params.gpsIsInferred }
                                                                val manual = albumPhotos.filter { it.params.gpsIsManual }
                                                                if (inferred.isEmpty() && manual.isEmpty()) {
                                                                    toast("此相册没有可清除的位置")
                                                                } else {
                                                                    clearPickInferred = false
                                                                    clearPickManual = false
                                                                    clearAllPending = inferred + manual
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                            if (album != null) {
                                                Box {
                                                    AppTopBarIconButton(onClick = { sortMenuOpen = true }) {
                                                        SortDirectionIcon(
                                                            desc = newestFirst,
                                                            tint = appColors.text1,
                                                            contentDescription = "排序方式：${sortKey.label}"
                                                        )
                                                    }
                                                    AppDropdownMenu(
                                                        expanded = sortMenuOpen,
                                                        onDismissRequest = { sortMenuOpen = false }
                                                    ) {
                                                        SortKey.entries.forEach { k ->
                                                            val active = k == sortKey && similarityAnchorPath == null
                                                            AppDropdownMenuItem(
                                                                text = k.label,
                                                                selected = active,
                                                                leading = {
                                                                    Box(Modifier.width(20.dp)) {
                                                                        if (active) {
                                                                            SortDirectionIcon(
                                                                                desc = newestFirst,
                                                                                tint = appColors.primary,
                                                                                modifier = Modifier.size(18.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                onClick = {
                                                                    sortMenuOpen = false
                                                                    if (active) flipOrder() else chooseSort(k)
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                Box {
                                                    AppTopBarIconButton(onClick = { albumMoreMenuOpen = true }) {
                                                        Icon(
                                                            Icons.Filled.MoreVert,
                                                            contentDescription = "更多选项",
                                                            tint = appColors.text1
                                                        )
                                                    }
                                                    AppDropdownMenu(
                                                        expanded = albumMoreMenuOpen,
                                                        onDismissRequest = { albumMoreMenuOpen = false }
                                                    ) {
                                                        AppDropdownMenuItem(
                                                            text = "设置相册封面",
                                                            enabled = !album.isAll,
                                                            onClick = {
                                                                albumMoreMenuOpen = false
                                                                openCoverPicker(album)
                                                            }
                                                        )
                                                        val albumSaveAs = album.key in saveAsAlbums
                                                        AppDropdownMenuItem(
                                                            text = "修改即另保存",
                                                            selected = albumSaveAs,
                                                            trailing = {
                                                                val trackColor = if (albumSaveAs) appColors.primary else appColors.line
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(width = 34.dp, height = 20.dp)
                                                                        .clip(CircleShape)
                                                                        .background(trackColor)
                                                                        .padding(2.dp)
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(16.dp)
                                                                            .align(if (albumSaveAs) Alignment.CenterEnd else Alignment.CenterStart)
                                                                            .clip(CircleShape)
                                                                            .background(Color.White)
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                val next = !albumSaveAs
                                                                saveAsAlbums = AlbumStore.setSaveAsForAlbum(ctx, album.key, next)
                                                                albumMoreMenuOpen = false
                                                                toast(
                                                                    if (next) "已为「${album.name}」开启「修改即另保存」"
                                                                    else "已为「${album.name}」关闭「修改即另保存」"
                                                                )
                                                            }
                                                        )
                                                    }
                                                }
                                            } else {
                                                if (hasAccess) {
                                                    AppTopBarIconButton(onClick = {
                                                        createAlbumName = ""
                                                        createAlbumOpen = true
                                                    }) {
                                                        Icon(
                                                            Icons.Filled.Add,
                                                            contentDescription = "新建相册",
                                                            tint = appColors.text1
                                                        )
                                                    }
                                                }
                                                AppTopBarIconButton(onClick = { go(AppRoute.SETTINGS) }) {
                                                    SettingsOutlineIcon(tint = appColors.text1)
                                                }
                                            }
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                // 故意留空：底栏改成浮在内容上的浮层（见下面的 Box）。
                                // 放在 Scaffold 的 bottomBar 槽里会占掉一条内容高度，网格就画不到手势条后面，
                                // 而且它的「有/没有」会改变 Scaffold 的 padding —— 就是刷新时那下「闪」。
                            }
                        ) { pad ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(pad)
                            ) {
                                val pageSyncing = when {
                                    album == null -> indexing || progressAlbumPath != null
                                    album.isAll -> progressAlbumPath != null
                                    else -> progressAlbumPath == album.path
                                }
                                if (key == albumKey) {
                                    LaunchedEffect(pageSyncing) {
                                        if (!pageSyncing) pullAlbum = false
                                    }
                                }
                                Column(Modifier.fillMaxSize()) {
                                    // 固定 3dp 的进度槽：首页有任意后台任务即显示；相册内仅当前相册（或「全部照片」包含的任意相册）加载时才显示
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                    ) {
                                        if (pageSyncing) {
                                            LinearProgressIndicator(
                                                color = appColors.primary,
                                                trackColor = appColors.line,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                            )
                                        }
                                    }

                                    // 这里必须是 **Column** 而不是 Box：下面 when 的每个分支里
                                    // 「关键词栏 / 筛选栏 / 网格」是并列的三个子项，靠 Column 竖排。
                                    // 用 Box 会把它们叠在同一个原点 —— 表现就是筛选按钮和网格标题文字压在一起。
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                    ) {
                                    when {
                                            !hasAccess -> PermissionCard(onRequestAccess)

                                            album == null -> {
                                                val visibleAlbums = remember(albums, hiddenAlbums) {
                                                    AlbumStore.filterVisibleHomeAlbums(albums, hiddenAlbums)
                                                }
                                                val total = remember(visibleAlbums) {
                                                    visibleAlbums.sumOf { it.photoCount }
                                                }
                                                val orderedHomeAlbums = remember(visibleAlbums, total, customAlbumOrder, rootPath) {
                                                    AlbumStore.applyAlbumOrder(
                                                        visibleAlbums + AlbumEntry.all(File(rootPath.trim()), total),
                                                        customAlbumOrder
                                                    )
                                                }
                                                when {
                                                    // 扫到相册就直接摆出来，边扫边补；不再用「正在建立索引」挡界面
                                                    visibleAlbums.isNotEmpty() -> AppPullToRefreshBox(
                                                        isRefreshing = indexing && pullIndex,
                                                        onRefresh = {
                                                            if (!indexing && !albumScanBusy) {
                                                                pullIndex = true
                                                                startIndex()
                                                            }
                                                        },
                                                        modifier = Modifier.fillMaxSize()
                                                    ) {
                                                        AlbumList(
                                                            albums = orderedHomeAlbums,
                                                            state = albumListState,
                                                            onOpen = { openAlbum(it) },
                                                            onReorder = { keys ->
                                                                customAlbumOrder = keys
                                                                AlbumStore.saveAlbumOrder(ctx, keys)
                                                            },
                                                            // 列表一直画到手势条后面，只把最后一行让开那一条
                                                            bottomInset = navBottom
                                                        )
                                                    }

                                                    albums.isNotEmpty() -> AlbumEmptyState(
                                                        title = "首页相册已全部屏蔽",
                                                        detail = "可在「设置 → 屏蔽相册」中恢复显示",
                                                        action = "管理屏蔽相册",
                                                        onAction = { go(AppRoute.HIDDEN_ALBUMS) }
                                                    )

                                                    // 一张都还没扫到 / 还没开始扫：只转圈，不摆文案
                                                    indexing || !indexed -> LoadingPane()

                                                    else -> AlbumEmptyState(
                                                        title = "没有找到照片",
                                                        detail = indexInfo.ifEmpty { "先确认照片目录" },
                                                        action = "去设置目录",
                                                        onAction = { go(AppRoute.SETTINGS) }
                                                    )
                                                }
                                            }

                                            else -> {
                                                when {
                                                    // 首次进相册：读到多少就画多少，没读到的位置留给进度条
                                                    albumPhotos.isEmpty() && pageSyncing -> LoadingPane()

                                                    albumPhotos.isEmpty() -> {
                                                        FilterBar(
                                                            filters = pageFilters,
                                                            onToggle = { f ->
                                                                val next = if (f in pageFilters) pageFilters - f else pageFilters + f
                                                                setAlbumFilters(key, next)
                                                            },
                                                            onClear = { setAlbumFilters(key, emptySet()) },
                                                            counts = emptyMap(),
                                                            keyword = keyword,
                                                            hits = 0,
                                                            total = 0,
                                                            onKeyword = { keyword = it }
                                                        )
                                                        GridPlaceholder("此相册里没有可处理的照片或视频", "请切换其他相册")
                                                    }

                                                    else -> {
                                                        FilterBar(
                                                            filters = pageFilters,
                                                            onToggle = { f ->
                                                                val next = if (f in pageFilters) pageFilters - f else pageFilters + f
                                                                // 先摘掉马上要隐藏的选中，再换筛选 —— 顺序反了 counts 就对不上
                                                                pruneSelection(next)
                                                                setAlbumFilters(key, next)
                                                            },
                                                            onClear = {
                                                                pruneSelection(emptySet())
                                                                setAlbumFilters(key, emptySet())
                                                            },
                                                            // 必须用 pageOrder.counts：离场动画期间外层 order 会因 currentAlbum=null 清零，用页面快照才不会闪成 0
                                                            counts = pageOrder.counts,
                                                            keyword = keyword,
                                                            hits = keywordBase.size,
                                                            total = pageTotal,
                                                            onKeyword = { keyword = it }
                                                        )
                                                        similarityAnchorPath?.let { anchorPath ->
                                                            val anchorName = ordered.firstOrNull { it.path == anchorPath }?.name
                                                                ?: File(anchorPath).name
                                                            Surface(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = AppSize.pageMargin, vertical = 4.dp),
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = appColors.primarySoftBg,
                                                                border = BorderStroke(0.5.dp, appColors.primarySoftBorder)
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                                                ) {
                                                                    Text(
                                                                        "按与「$anchorName」相似排序",
                                                                        fontSize = AppText.Secondary,
                                                                        lineHeight = AppText.SecondaryLine,
                                                                        color = appColors.primary,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f)
                                                                    )
                                                                    Spacer(Modifier.width(8.dp))
                                                                    Text(
                                                                        "退出",
                                                                        fontSize = AppText.Secondary,
                                                                        lineHeight = AppText.SecondaryLine,
                                                                        fontWeight = FontWeight.Medium,
                                                                        color = appColors.primary,
                                                                        modifier = Modifier
                                                                            .clip(RoundedCornerShape(6.dp))
                                                                            .clickable { similarityAnchorPath = null }
                                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (ordered.isEmpty()) {
                                                            GridPlaceholder(
                                                                if (keywordKeys.isNotEmpty()) "没有名字里带「$keyword」的项目" else "当前筛选下没有照片",
                                                                if (keywordKeys.isNotEmpty()) "换个关键词，或者清空搜索框" else "调整筛选条件或清空试试"
                                                            )
                                                        } else {
                                                            // 下拉刷新：只重扫这一目录，别把补全计划、勾选状态一起清掉。
                                                            // 转圈只在用户主动下拉时出现，首次进相册由中间的 LoadingPane 负责
                                                            AppPullToRefreshBox(
                                                                isRefreshing = pageSyncing && pullAlbum,
                                                                onRefresh = {
                                                                    val a = currentAlbum
                                                                    val busy = a == null || (if (a.isAll) activeAlbumPath != null else activeAlbumPath == a.path)
                                                                    if (!busy) {
                                                                        pullAlbum = true
                                                                        refreshAlbum()
                                                                    }
                                                                },
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                // 每次重组把回调刷新到最新（实例不变，网格因此能在重组时被跳过）。
                                                                // 这几个回调都读了 `ordered` / `selection` 这类当次现算的值，
                                                                // 所以必须**每帧刷新**，不能 `remember` 冻结 —— 冻结后会点到旧列表。
                                                                gridActions.onOpen = { item ->
                                                                    val idx = ordered.indexOfFirst { it.path == item.path }
                                                                    if (idx >= 0) {
                                                                        // 浏览集合在这一刻**定死**：拍下当前这一批的路径。
                                                                        // 之前传 null 表示"跟着 ordered 实时走"，可是相册还在流式加载时
                                                                        // ordered 会不断变长、顺序也会重排 —— 于是详情页里的"当前张"
                                                                        // 被后面的新照片顶走，看起来像自己在翻页，总张数还一直涨。
                                                                        // 用路径快照：张数固定、当前张固定，照片内容仍按路径取最新值。
                                                                        viewerPaths = ordered.map { it.path }
                                                                        viewerIndex = idx
                                                                        go(AppRoute.VIEWER)
                                                                    }
                                                                }
                                                                gridActions.onToggle = { item ->
                                                                    toggle(item.path, item.path !in selectionState.pathSet)
                                                                }
                                                                gridActions.onEnterSelection = { item -> enterSelection(item) }
                                                                gridActions.onBatchSelect = { next, enter ->
                                                                    selectionState = selectionState.withOrderedPaths(
                                                                        next.toList(),
                                                                        bySelectAll = false
                                                                    )
                                                                    if (enter && !selectionMode) selectionMode = true
                                                                }
                                                                gridActions.onColumns = { n -> columns = normalizeColumns(n) }

                                                                PhotoGrid(
                                                                    groups = remember(groups) { PhotoGroups(groups) },
                                                                    columns = columns,
                                                                    selectionMode = selectionMode,
                                                                    selectedPaths = selectedSet,
                                                                    state = gridState,
                                                                    actions = gridActions,
                                                                    sortKey = sortKey,
                                                                    showYearTicks = sortKey.byMonth && similarityAnchorPath == null,
                                                                    // 非多选态不常驻底栏，仅在触发多选时为浮层底栏留出底部间距
                                                                    bottomInset = if (selectionMode) navBottom + BAR_SPACE else navBottom,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // 与逐条预览统一：常态隐藏底栏，仅在触发多选时浮出操作条
                                AnimatedVisibility(
                                    visible = selectionMode && album != null &&
                                        (albumPhotos.isNotEmpty() || lastOrder.value?.ordered?.isNotEmpty() == true),
                                    enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
                                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                ) {
                                    GalleryBottomBar(
                                        selectionMode = selectionMode,
                                        selected = pageSelectedCount,
                                        total = ordered.size,
                                        willApply = pageScopeCount,
                                        applying = applying || transferring || deleting,
                                        renaming = renaming,
                                        onRename = { renameOpen = true },
                                        onMove = {
                                            val picked = ordered.filter { it.path in selectionState.pathSet }
                                            if (picked.isEmpty()) toast("还没勾选项目")
                                            else transferPending = picked to MediaTransfer.Mode.MOVE
                                        },
                                        onCopy = {
                                            val picked = ordered.filter { it.path in selectionState.pathSet }
                                            if (picked.isEmpty()) toast("还没勾选项目")
                                            else transferPending = picked to MediaTransfer.Mode.COPY
                                        },
                                        onSetTime = {
                                            if (scopeItems().isEmpty()) toast("还没勾选项目") else batchEditing = true
                                        },
                                        onDelete = {
                                            val picked = ordered.filter { it.path in selectionState.pathSet }
                                            if (picked.isEmpty()) toast("还没勾选项目") else deletePending = picked
                                        }
                                    )
                                }
                            }
                        }
                        }
                    }
                }

    }
    BackHandler(enabled = coverPickerAlbum != null) { coverPickerAlbum = null }
    AnimatedVisibility(
        visible = coverPickerAlbum != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
        modifier = Modifier.zIndex(90f)
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .fillMaxSize()
                .background(appColors.scrim)
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = { coverPickerAlbum = null }
                )
        )
    }
    AnimatedVisibility(
        visible = coverPickerAlbum != null,
        enter = slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140)),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .zIndex(91f)
    ) {
        lastCoverPickerAlbum?.let { targetAlbum ->
            val density = LocalDensity.current
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val rawScreenCornerPx = remember(ctx) { screenCornerRadiusPx(ctx) }
            val topCornerDp = with(density) { rawScreenCornerPx.toDp() }.let {
                if (it > 0.dp) it else AppRadius.sheet
            }
            val sheetShape = RoundedCornerShape(topStart = topCornerDp, topEnd = topCornerDp)

            val rawChoices = photos.filter { it.dirPath == targetAlbum.path }
            val sortedChoices = remember(rawChoices, sortKey, newestFirst) {
                rawChoices.sortedWith(sortKey.comparator(newestFirst))
            }
            val albumBusy = targetAlbum.path !in completedAlbums &&
                (activeAlbumPath == targetAlbum.path || loadingAlbum)
            val hasCustomCover = targetAlbum.path in customCovers

            val coverGridState = remember(targetAlbum.path) { LazyGridState() }
            var dragOffsetPx by remember(targetAlbum.path) { mutableFloatStateOf(0f) }
            var sheetHeightPx by remember(targetAlbum.path) { mutableFloatStateOf(0f) }
            val dismissThresholdPx = with(density) { 110.dp.toPx() }
            val headerDragState = rememberDraggableState { delta ->
                dragOffsetPx = (dragOffsetPx + delta).coerceAtLeast(0f)
            }

            val coverYearAnchors = remember(sortedChoices, sortKey) {
                if (!sortKey.byMonth) emptyList()
                else buildFastScrollYearAnchors(sortedChoices) { it.displayTime?.year }
            }
            val coverBubbleProvider = rememberPhotoFastScrollBubbleProvider { idx ->
                sortedChoices.getOrNull(idx)
            }

            val blockInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = TOP_BAR_HEIGHT)
            ) {
                Surface(
                    shape = sheetShape,
                    color = appColors.surfaceChrome,
                    contentColor = appColors.text1,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(0, dragOffsetPx.roundToInt()) }
                        .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                        .clickable(
                            interactionSource = blockInteraction,
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // 顶部把手与标题栏整块支持向下拖拽关闭
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = headerDragState,
                                    onDragStopped = { vel ->
                                        val limit = if (sheetHeightPx > 0f) minOf(sheetHeightPx * 0.25f, dismissThresholdPx)
                                        else dismissThresholdPx
                                        if (vel > 750f || dragOffsetPx > limit) {
                                            coverPickerAlbum = null
                                        } else {
                                            val start = dragOffsetPx
                                            scope.launch {
                                                val anim = Animatable(start)
                                                anim.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) {
                                                    dragOffsetPx = value
                                                }
                                            }
                                        }
                                    }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 36.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(appColors.grabber)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppTopBarIconButton(onClick = { coverPickerAlbum = null }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "关闭",
                                        tint = appColors.text1
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "设置相册封面",
                                    fontSize = AppText.Title,
                                    lineHeight = AppText.TitleLine,
                                    fontWeight = FontWeight.Medium,
                                    color = appColors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                AppTopBarTextAction(
                                    text = "恢复默认封面",
                                    color = if (hasCustomCover) appColors.primary else appColors.text3,
                                    onClick = {
                                        if (hasCustomCover) {
                                            clearAlbumCover(targetAlbum.path)
                                            coverPickerAlbum = null
                                        } else {
                                            toast("当前已是默认封面")
                                        }
                                    }
                                )
                            }
                        }
                        AppDivider()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when {
                                albumBusy && sortedChoices.isEmpty() -> Box(
                                    Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = appColors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                sortedChoices.isEmpty() -> Box(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "该相册内暂无照片可设为封面",
                                        fontSize = AppText.Secondary,
                                        lineHeight = AppText.SecondaryLine,
                                        color = appColors.text3
                                    )
                                }
                                else -> {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        state = coverGridState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 12.dp + navBottom),
                                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        items(sortedChoices, key = { it.path }) { photo ->
                                            val isCurCover = targetAlbum.coverPath == photo.path
                                            MediaGridTile(
                                                path = photo.path,
                                                contentDescription = photo.name,
                                                thumbPx = ImageLoader.THUMB_PX,
                                                isVideo = photo.isVideo,
                                                durationMs = photo.durationMs,
                                                showTags = true,
                                                selectionMode = isCurCover,
                                                selected = isCurCover,
                                                onClick = {
                                                    setAlbumCover(targetAlbum.path, photo.path)
                                                    coverPickerAlbum = null
                                                }
                                            )
                                        }
                                    }
                                    GalleryFastScroller(
                                        gridState = coverGridState,
                                        totalItemCount = sortedChoices.size,
                                        yearAnchors = coverYearAnchors,
                                        bubbleInfoProvider = coverBubbleProvider,
                                        showYearTicks = sortKey.byMonth && coverYearAnchors.isNotEmpty(),
                                        modifier = Modifier.padding(bottom = navBottom)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    AppToastHost(
        toast = toastData,
        onDismiss = { toastData = null },
        modifier = Modifier.align(Alignment.BottomCenter).zIndex(99f)
    )
    }

    // 进度对话框只服务批量操作；单张（progressTotal 被清零）不弹
    if ((gpsWorking || exportingSamples || transferring || deleting || trashWorking) && progressTotal > 0) {
        ProgressDialog(progressTitle, progressDone, progressTotal)
    }

    if (createAlbumOpen) {
        val validName = MediaTransfer.validateAlbumName(createAlbumName)
        AppAlertDialog(
            onDismissRequest = { createAlbumOpen = false },
            title = { Text("新建相册") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "将在 ${MediaTransfer.defaultAlbumParent(File(rootPath.trim())).name} 下创建相册文件夹：",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text2
                    )
                    AppTextField(
                        value = createAlbumName,
                        onValueChange = { createAlbumName = it },
                        placeholder = "输入相册名称"
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "创建",
                    enabled = validName != null,
                    onClick = {
                        val created = createUserAlbum(createAlbumName)
                        if (created != null) {
                            createAlbumOpen = false
                            createAlbumName = ""
                        }
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { createAlbumOpen = false },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // coverPickerAlbum 已改为顶部抽屉（见上面 Box 内的 AnimatedVisibility）

    transferPending?.let { (itemsToTransfer, initialMode) ->
        var activeMode by remember(transferPending) { mutableStateOf(initialMode) }
        val realAlbums = albums.filterNot { it.isAll }
        val sourceDirs = remember(itemsToTransfer) { itemsToTransfer.mapTo(HashSet()) { it.dirPath } }
        AppAlertDialog(
            onDismissRequest = { transferPending = null },
            title = {
                Text("${activeMode.label}（${itemsToTransfer.size} 项）")
            },
            text = {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadius.ctrl))
                            .background(appColors.surfaceChrome)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MediaTransfer.Mode.entries.forEach { m ->
                            val active = m == activeMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .background(if (active) appColors.surfaceCard else Color.Transparent)
                                    .clickable { activeMode = m },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (m == MediaTransfer.Mode.MOVE) "移动" else "复制",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) appColors.primary else appColors.text2
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "保留原照片修改时间",
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            color = appColors.text3,
                            modifier = Modifier.weight(1f)
                        )
                        AppTextLink(
                            text = "+ 新建相册",
                            onClick = {
                                createAlbumName = ""
                                createAlbumOpen = true
                            }
                        )
                    }

                    if (realAlbums.isEmpty()) {
                        Text(
                            "暂无可选相册，请先新建相册",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = appColors.text3,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            realAlbums.forEach { target ->
                                val allInTarget = sourceDirs.size == 1 && target.path in sourceDirs
                                val disabled = activeMode == MediaTransfer.Mode.MOVE && allInTarget
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(AppRadius.icon))
                                        .background(appColors.surfaceChrome.copy(alpha = if (disabled) 0.45f else 0.75f))
                                        .clickable(enabled = !disabled) {
                                            runTransfer(itemsToTransfer, target, activeMode)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(appColors.surfacePressed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val cover = target.coverPath
                                        if (cover != null) {
                                            val bmp = rememberImage(cover, ImageLoader.THUMB_PX)
                                            if (bmp != null) {
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            target.name,
                                            fontSize = AppText.Primary,
                                            lineHeight = AppText.PrimaryLine,
                                            fontWeight = FontWeight.Medium,
                                            color = if (disabled) appColors.text4 else appColors.text1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (disabled) "当前所在相册" else "${target.photoCount} 项 · ${target.subPath}",
                                            style = AppTnum.micro,
                                            color = appColors.text3,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { transferPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    if (exportFieldsDialogOpen) {
        val allFields = LocationSampleExport.ExportField.entries
        val allChecked = selectedExportFields.size == allFields.size
        AppAlertDialog(
            onDismissRequest = { exportFieldsDialogOpen = false },
            title = { Text("导出照片元数据") },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "选择需要导出的 CSV 字段",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = appColors.text2,
                            modifier = Modifier.weight(1f)
                        )
                        AppTextLink(
                            text = if (allChecked) "恢复默认" else "全选",
                            onClick = {
                                selectedExportFields = if (allChecked) {
                                    LocationSampleExport.DEFAULT_FIELDS
                                } else {
                                    allFields.toSet()
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        allFields.forEach { field ->
                            val checked = field in selectedExportFields
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .clickable {
                                        selectedExportFields = if (checked) {
                                            selectedExportFields - field
                                        } else {
                                            selectedExportFields + field
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SelectionBadge(selected = checked)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        field.label,
                                        fontSize = AppText.Primary,
                                        lineHeight = AppText.PrimaryLine,
                                        fontWeight = FontWeight.Medium,
                                        color = appColors.text1
                                    )
                                    Text(
                                        field.detail,
                                        fontSize = AppText.Micro,
                                        lineHeight = AppText.MicroLine,
                                        color = appColors.text3
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AppButton(
                    text = "导出",
                    enabled = selectedExportFields.isNotEmpty() && !exportingSamples,
                    onClick = {
                        exportFieldsDialogOpen = false
                        exportAllLocationSamples(selectedExportFields)
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { exportFieldsDialogOpen = false },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    exportedSampleNotice?.let { (res, saved) ->
        AppAlertDialog(
            onDismissRequest = { exportedSampleNotice = null },
            title = { Text("已导出照片元数据") },
            text = {
                Column {
                    Text(
                        "共导出 ${res.totalPhotos} 张照片（含拍摄时间 ${res.timedCount} 张，带坐标 ${res.locatedCount} 张）。",
                        style = AppTnum.secondary,
                        color = appColors.text2
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "已保存到：${saved.displayPath}",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "分享文件",
                    onClick = {
                        exportedSampleNotice = null
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, saved.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            ctx.startActivity(Intent.createChooser(share, "分享时间与位置数据"))
                        }.onFailure { toast("没有可用的分享应用") }
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "完成",
                    onClick = { exportedSampleNotice = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 单张设置时间：拍摄 / 修改 分别一个对话框 ----
    editing?.let { (item, field) ->
        val currentShot = item.exifTime
        val currentModify = item.mediaModify
        TimeEditorDialog(
            title = if (field == TimePart.SHOT) "设置拍摄时间" else "设置修改时间",
            field = field,
            // 单张：「使用推算时间」「跟随拍摄时间」直接填具体值，能看见也能改；
            // 输入框默认填入当前照片文件里真实存在的拍摄时间 / 修改时间
            guessFill = item.guessTime?.format(FMT_FULL),
            followFill = (currentShot ?: item.guessTime)?.format(FMT_FULL),
            guessNote = if (field == TimePart.SHOT && item.writable && item.guessTime != null) {
                val where = when (item.guessSource) {
                    TimeSource.EXIF -> "照片的 EXIF 信息"
                    TimeSource.CONTAINER -> "视频头"
                    TimeSource.FILENAME -> "文件名 ${item.name.substringBeforeLast('.')}"
                    TimeSource.EPOCH -> "文件名时间戳 ${item.name.substringBeforeLast('.')}"
                    TimeSource.MTIME -> "文件时间"
                    else -> item.guessSource.label
                }
                "时间推算自$where"
            } else null,
            // 这个格式写不了 EXIF：只在真要去改拍摄时间时提示一次
            warning = if (field != TimePart.MODIFY && !item.writable) {
                "该文件格式无法修改拍摄时间"
            } else null,
            initialShot = currentShot?.format(FMT_FULL) ?: "",
            initialModify = currentModify?.format(FMT_FULL) ?: "",
            onDismiss = { editing = null },
            onConfirm = { shot, modify, followShot, useGuess ->
                // 只改一项时绝不掺入另一项的自动推算值（避免改修改时间时误改 EXIF 拍摄时间）
                val nShot = if (field == TimePart.SHOT) shot else null
                val nModify = if (field == TimePart.MODIFY) modify else null
                val nFollow = field == TimePart.MODIFY && followShot
                val nGuess = field == TimePart.SHOT && useGuess
                editing = null
                if (nShot == null && nModify == null && !nFollow && !nGuess) {
                    toast("时间为空，未做修改")
                } else {
                    applyTimePlan(setOf(item.path), TimeResolver.planOf(nShot, nModify, nFollow, nGuess))
                }
            }
        )
    }

    // ---- 批量设置时间 ----
    if (batchEditing) {
        val scope = scopeItems()
        val count = scope.size
        // 「跟随拍摄时间」时，一张照片得有可跟随的拍摄时间（EXIF 优先，其次推断值）
        val anchors = scope.count { it.exifTime != null || it.guessTime != null }
        TimeEditorDialog(
            title = "批量设置时间",
            isBatch = true,
            subject = if (selectionMode) "将应用到已选的 $count 项" else "将应用到当前相册的 $count 项",
            hint = buildString {
                if (anchors < count) {
                    append("其中 ${count - anchors} 项没有任何拍摄时间可用，使用推算或跟随时将被跳过。")
                }
            },
            initialShot = "",
            initialModify = "",
            onDismiss = { batchEditing = false },
            onConfirm = { shot, modify, followShot, useGuess ->
                batchEditing = false
                if (!followShot && !useGuess && shot == null && modify == null) {
                    toast("两个时间都未填写，没有可写入的内容")
                } else {
                    val scopeNow = scopeItems()
                    if (scopeNow.isEmpty()) {
                        toast("没有可应用的目标照片")
                    } else {
                        val paths = scopeNow.mapTo(HashSet()) { it.path }
                        applyTimePlan(paths, TimeResolver.planOf(shot, modify, followShot, useGuess))
                    }
                }
            }
        )
    }

    // ---- 批量重命名 ----
    if (renameOpen) {
        val scoped = scopeItems()
        val withTime = scoped.filter { nameTimeOf(it) != null }
        val dialogItems = withTime.map { p ->
            RenameSample(path = p.path, oldName = p.name)
        }
        val subject = when {
            selectionMode && selectionState.bySelectAll -> "按当前列表顺序 · 已选 ${dialogItems.size} 项"
            selectionMode -> "按勾选顺序 · 已选 ${dialogItems.size} 项"
            else -> "按当前列表顺序 · 共 ${dialogItems.size} 项"
        }
        RenameDialog(
            subject = subject,
            template = renameTemplate,
            items = dialogItems,
            skipCount = scoped.size - withTime.size,
            allowReorder = dialogItems.size > 1,
            onTemplate = { renameTemplate = it },
            onDismiss = { renameOpen = false },
            onConfirm = { tpl, orderedPaths -> runRename(tpl, orderedPaths) }
        )
    }

    if (renaming) ProgressDialog("正在重命名", progressDone, progressTotal)

    if (applying && progressTotal > 0) ProgressDialog("正在写入", progressDone, progressTotal)

    if (simAnalyzing && simTotal > 0) {
        ProgressDialog(
            title = "正在分析照片相似特征",
            done = simDone,
            total = simTotal,
            onCancel = {
                simCancelledAlbumKey = currentAlbum?.key
                simJob?.cancel()
                simAnalyzing = false
            }
        )
    }

    outcome?.let { r ->
        // 全成功且无警告：一条 toast 收工；有失败或有警告才弹窗说清原因。
        if (r.fail == 0 && r.warnCount == 0) {
            LaunchedEffect(r) {
                outcome = null
                toast("已写入 ${r.ok} 项")
            }
        } else {
            val warned = r.results.filter { it.ok && it.warning != null }
            AppAlertDialog(
                onDismissRequest = { outcome = null },
                title = {
                    Text(if (r.fail == 0) "时间已写入" else "部分写入失败")
                },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            if (r.fail > 0) "已写入 ${r.ok} 项时间，${r.fail} 项失败"
                            else "已写入 ${r.ok} 项时间",
                            style = AppTnum.primary,
                            color = appColors.text2
                        )
                        if (warned.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${warned.size} 项只写入了一部分：",
                                style = AppTnum.secondary,
                                color = appColors.text3
                            )
                            warned.take(6).forEach {
                                Text(
                                    "· ${it.name}：${it.warning}",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.badgeWarnFg,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (warned.size > 6) {
                                Text(
                                    "· 另有 ${warned.size - 6} 项同类情况",
                                    style = AppTnum.secondary,
                                    color = appColors.badgeWarnFg,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        if (r.failedNames.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "写入失败：",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = appColors.text3
                            )
                            r.failedNames.take(6).forEach {
                                Text(
                                    "· $it",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.danger,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    AppButton("知道了", onClick = { outcome = null }, fillWidth = true)
                }
            )
        }
    }

    // ---- 清空「本相册的位置」确认：推断 / 手动分开勾 ----
    clearAllPending?.let { all ->
        val inferred = remember(all) { all.filter { it.params.gpsIsInferred } }
        val manual = remember(all) { all.filter { it.params.gpsIsManual } }
        val chosen = buildList {
            if (clearPickInferred) addAll(inferred)
            if (clearPickManual) addAll(manual)
        }
        AppAlertDialog(
            onDismissRequest = { clearAllPending = null },
            title = { Text("清除本相册的位置？") },
            text = {
                Column {
                    Text(
                        "仅处理本应用写入的位置：无原生位置的照片将清空坐标，有原生位置但被手动覆盖的将从备份还原为原生位置。",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text2
                    )
                    Spacer(Modifier.height(10.dp))
                    ClearPickRow(
                        title = "推算选点",
                        detail = if (inferred.isEmpty()) "没有" else "${inferred.size} 张",
                        checked = clearPickInferred,
                        enabled = inferred.isNotEmpty(),
                        onChange = { clearPickInferred = it }
                    )
                    ClearPickRow(
                        title = "手动选点",
                        detail = if (manual.isEmpty()) "没有" else "${manual.size} 张",
                        checked = clearPickManual,
                        enabled = manual.isNotEmpty(),
                        onChange = { clearPickManual = it }
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = if (chosen.isEmpty()) "选择要清除的" else "清除 ${chosen.size} 张",
                    onClick = { runClearPositions(chosen) },
                    enabled = chosen.isNotEmpty(),
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { clearAllPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 清空位置确认 ----
    clearLocPending?.let { item ->
        AppAlertDialog(
            onDismissRequest = { clearLocPending = null },
            title = { Text("清除此照片的位置？") },
            text = {
                Column {
                    Text(
                        item.name,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = appColors.text3
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("将移除文件中的位置信息与来源标记。")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "当前位置来源：${item.params.gpsSourceLabel ?: "未知"}",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "清空",
                    onClick = { runClearLocation(item) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { clearLocPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 还原原生位置确认 ----
    restoreLocPending?.let { item ->
        AppAlertDialog(
            onDismissRequest = { restoreLocPending = null },
            title = { Text("还原此照片的位置？") },
            text = {
                Column {
                    Text(
                        item.name,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = appColors.text3
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("将恢复备份中的原生位置信息与海拔；若照片仅修改过位置，将同时移除备份标记。")
                }
            },
            confirmButton = {
                AppButton(
                    text = "还原",
                    onClick = { runRestoreLocation(item) },
                    style = AppButtonStyle.Primary,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { restoreLocPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 删除确认 ----
    deletePending?.let { list ->
        val n = list.size
        var moveToTrash by remember(list) { mutableStateOf(true) }
        AppAlertDialog(
            onDismissRequest = { deletePending = null },
            title = { Text("删除 $n 项？") },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(AppRadius.icon))
                            .clickable { moveToTrash = !moveToTrash }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(30.dp), contentAlignment = Alignment.CenterStart) {
                            SelectionBadge(selected = moveToTrash)
                        }
                        Text(
                            "移动到回收站",
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            color = appColors.text1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (moveToTrash) {
                            "开启后照片将先移至「设置 → 回收站」，需要时可随时恢复；取消勾选则直接从设备永久删除。"
                        } else {
                            "当前未勾选「移动到回收站」，确认后将直接从存储设备永久删除且无法恢复。"
                        },
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = if (moveToTrash) appColors.text3 else appColors.danger
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = if (moveToTrash) "删除" else "彻底删除",
                    onClick = { doDelete(list, moveToTrash) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { deletePending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 回收站里彻底删除的确认 ----
    purgePending?.let { list ->
        AppAlertDialog(
            onDismissRequest = { purgePending = null },
            title = {
                Text(if (list.size == 1) "彻底删除这 1 项？" else "彻底删除 ${list.size} 项？")
            },
            text = { Text("删除后无法找回") },
            confirmButton = {
                AppButton(
                    text = "删除",
                    onClick = { runTrashAction(TrashBin.Action.PURGE, list) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { purgePending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        message = null
        toast(m)
    }

    // 结构化诊断信息弹窗：分组卡片 + 对齐键值行，减少长文本换行
    diagReport?.let { rep ->
        DiagnoseReportDialog(
            report = rep,
            onCopy = {
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("诊断信息", rep.copyText))
                diagReport = null
                message = "已复制完整诊断信息"
            },
            onDismiss = { diagReport = null }
        )
    }

    // 崩溃日志等纯文本弹窗
    diagText?.let { t ->
        AppAlertDialog(
            onDismissRequest = { diagText = null },
            title = { Text("诊断信息") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SelectionContainer {
                        Text(
                            t,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontFamily = FontFamily.Monospace,
                            color = appColors.text2
                        )
                    }
                }
            },
            confirmButton = {
                AppButton(
                    text = "复制",
                    onClick = {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("诊断", t))
                        diagText = null
                        message = "已复制"
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "关闭",
                    onClick = { diagText = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }
}

/**
 * 结构化诊断信息弹窗：宽框 + 分组圆角卡 + 左右对齐键值行，减少长文本换行，点击底部按钮可复制完整文本。
 */
@Composable
private fun DiagnoseReportDialog(
    report: Diagnose.Report,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppColor.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(AppRadius.sheet),
            color = colors.surfaceChrome,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.title,
                        fontSize = AppText.Title,
                        lineHeight = AppText.TitleLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text1,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(AppRadius.ctrl))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = colors.text2,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        report.sections.forEach { sec ->
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    text = sec.title,
                                    fontSize = AppText.Micro,
                                    lineHeight = AppText.MicroLine,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.text3,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(AppRadius.card),
                                    color = colors.surfaceCard,
                                    border = BorderStroke(0.5.dp, colors.line)
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        sec.rows.forEachIndexed { idx, row ->
                                            if (idx > 0) {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp)
                                                        .height(0.5.dp)
                                                        .background(colors.line)
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = row.label,
                                                    fontSize = AppText.Micro,
                                                    lineHeight = AppText.MicroLine,
                                                    color = colors.text3,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.38f)
                                                )
                                                Text(
                                                    text = row.value,
                                                    style = AppTnum.micro,
                                                    color = if (row.value == "空" || row.value == "无记录") colors.text4 else colors.text1,
                                                    textAlign = TextAlign.End,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.62f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppButton(
                        text = "关闭",
                        onClick = onDismiss,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.weight(1f)
                    )
                    AppButton(
                        text = "复制完整信息",
                        onClick = onCopy,
                        style = AppButtonStyle.Primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private val FMT_FULL: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** 选点页底栏的拍摄时间：到分钟就够了 */
private val PICK_TIME_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 落点气泡里的时段，年月是冗余信息 —— 一处落点通常就在同一天 */
private val DOT_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")

// ------------------------------------------------------------------ 组件

/**
 * 筛选条件与折叠式搜索框合二为一：
 * 常态只占两行筛选标签空间（搜索以轻量胶囊挂在第二行右侧），点击「搜索」才展开输入框，节省上方屏幕空间。
 */
@Composable
private fun FilterBar(
    filters: Set<PhotoFilter>,
    onToggle: (PhotoFilter) -> Unit,
    onClear: () -> Unit,
    counts: Map<PhotoFilter, Int>,
    keyword: String,
    hits: Int,
    total: Int,
    onKeyword: (String) -> Unit
) {
    val colors = AppColor.colors
    val timeFilters = remember { PhotoFilter.entries.filter { it.group == PhotoFilterGroup.TIME } }
    val locFilters = remember { PhotoFilter.entries.filter { it.group == PhotoFilterGroup.LOCATION } }
    var searchOpen by remember { mutableStateOf(keyword.isNotEmpty()) }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            runCatching { searchFocus.requestFocus() }
        }
    }

    // 两排全量留在屏内，绝不把筛选项与激活态藏到横向滚动的屏幕外边
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSize.pageMargin, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            timeFilters.forEach { f ->
                AppChip(
                    selected = f in filters,
                    onClick = { onToggle(f) }
                ) {
                    Text("${f.label} ${counts[f] ?: 0}", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.weight(1f))
            val searchActive = searchOpen || keyword.isNotEmpty()
            AppChip(
                selected = searchActive,
                onClick = {
                    if (searchActive && keyword.isEmpty()) {
                        searchOpen = false
                    } else {
                        searchOpen = !searchOpen
                    }
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SearchOutlineIcon(
                        tint = if (searchActive) colors.primary else colors.text2,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (keyword.isNotEmpty()) "$hits/$total" else "搜索",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            locFilters.forEach { f ->
                AppChip(
                    selected = f in filters,
                    onClick = { onToggle(f) }
                ) {
                    Text("${f.label} ${counts[f] ?: 0}", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.weight(1f))
            if (filters.isNotEmpty()) {
                Text(
                    "清空(${filters.size})",
                    style = AppTnum.secondary,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClear)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
        AnimatedVisibility(
            visible = searchOpen || keyword.isNotEmpty(),
            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
        ) {
            AppTextField(
                value = keyword,
                onValueChange = onKeyword,
                placeholder = "按文件名搜索，空格分隔多个关键词",
                textStyle = TextStyle(fontSize = AppText.Secondary, lineHeight = AppText.SecondaryLine),
                focusRequester = searchFocus,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (keyword.isNotEmpty()) {
                            Text(
                                "$hits / $total",
                                style = AppTnum.secondary,
                                color = colors.text3
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (keyword.isNotEmpty()) onKeyword("")
                                    searchOpen = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = if (keyword.isNotEmpty()) "清空并收起" else "收起搜索",
                                tint = colors.text3,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            )
        }
    }
}

/** 极简线性搜索放大镜图标：轻量圆头描边风格，用于筛选栏搜索胶囊 */
@Composable
private fun SearchOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(14.dp)) {
    Canvas(modifier) {
        val s = size.minDimension
        val sw = (s * 0.125f).coerceAtLeast(1.4f)
        val r = s * 0.30f
        val cx = s * 0.43f
        val cy = s * 0.43f
        drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
        val d = r * 0.72f
        drawLine(
            color = tint,
            start = Offset(cx + d, cy + d),
            end = Offset(s * 0.86f, s * 0.86f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/** 极简线性设置图标：圆润六齿极简轮廓，替换厚重实心齿轮 */
@Composable
private fun SettingsOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier) {
        val s = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sw = (s * 0.082f).coerceAtLeast(1.6f)
        val innerR = s * 0.15f
        val baseR = s * 0.31f
        val tipR = s * 0.40f
        drawCircle(color = tint, radius = innerR, center = Offset(cx, cy), style = Stroke(width = sw))
        val teeth = 6
        val gear = Path().apply {
            val steps = teeth * 4
            for (i in 0 until steps) {
                val a = (i.toDouble() / steps) * 2.0 * kotlin.math.PI - kotlin.math.PI / 2.0
                val phase = i % 4
                val rr = if (phase == 0 || phase == 1) tipR else baseR
                val x = cx + (rr * kotlin.math.cos(a)).toFloat()
                val y = cy + (rr * kotlin.math.sin(a)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(gear, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 浮层底栏的内容高度：常态和多选态用同一个值，进多选时不会突然长高 */
private val BAR_HEIGHT = 66.dp

/** 底栏本体 + 它离手势条那条缝：网格底部要让出的总高度 */
private val BAR_SPACE = BAR_HEIGHT + 8.dp


/**
 * 底栏。
 *
 * 只有**选中状态**下才出现动作按钮：以前常态就有「批量 / 应用」两个，
 * 但那时候它们作用的是整个相册 —— 一个看起来像批量操作的按钮却会动全部文件，
 * 误触代价太大。现在想动文件必须先长按进选择，动作才出现，范围就是勾选的那些。
 *
 * 三个动作的排布按「改了什么」收敛：重命名（只改文件名）、删除（不可恢复，标红）、
 * 设置时间（最常用，主按钮）。
 *
 * 形态是**浮层卡片**：圆角、离手势条一条缝、四周留边。这样手势条浮在照片上，
 * 底栏浮在手势条上面一层 —— 不再是一条铺满屏宽的实色带子。
 * 高度写死 [BAR_HEIGHT]：常态和多选态一样高，进多选时下面这排不会突然长一截。
 */
@Composable
private fun GalleryBottomBar(
    modifier: Modifier = Modifier,
    selectionMode: Boolean,
    selected: Int,
    total: Int,
    willApply: Int,
    applying: Boolean,
    renaming: Boolean,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onSetTime: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AppColor.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSize.pageMargin)
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(AppRadius.card),
        color = colors.surfaceCard,
        border = BorderStroke(0.5.dp, colors.line),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canAct = selectionMode && willApply > 0 && !applying
            BottomBarAction(
                text = "删除",
                color = colors.danger,
                enabled = canAct,
                onClick = onDelete
            )
            BottomBarAction(
                text = "移动",
                color = colors.text1,
                enabled = canAct,
                onClick = onMove
            )
            BottomBarAction(
                text = "复制",
                color = colors.text1,
                enabled = canAct,
                onClick = onCopy
            )
            BottomBarAction(
                text = "重命名",
                color = colors.text1,
                enabled = canAct && !renaming,
                onClick = onRename
            )
            BottomBarAction(
                text = if (applying) "处理中" else "设置时间",
                color = colors.primary,
                enabled = canAct,
                onClick = onSetTime
            )
        }
    }
}

@Composable
private fun BottomBarAction(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.icon)
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (pressed && enabled) colors.surfacePressed else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = if (enabled) color else colors.text4,
            maxLines = 1
        )
    }
}

@Composable
private fun PanelScaffold(
    title: String,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppColor.colors
    androidx.activity.compose.BackHandler(onBack = onBack)
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceChrome)
            .statusBarsPadding()
    ) {
        AppTopBar(
            navigationIcon = {
                AppTopBarIconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回"
                    )
                }
            },
            title = {
                Column {
                    Text(
                        title,
                        fontSize = AppText.Title,
                        lineHeight = AppText.TitleLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text1
                    )
                    subtitle?.let {
                        Text(
                            it,
                            style = AppTnum.micro,
                            color = colors.text3
                        )
                    }
                }
            },
            actions = actions
        )
        content()
    }
}

/** 「推算位置」全屏页：参考范围、参数配置、统计汇总与位置修改入口 */
@Composable
private fun GpsPanelScreen(
    plan: GpsCluster.Plan,
    summary: GpsSummary,
    params: GpsCluster.Params,
    onConfig: () -> Unit,
    photoCount: Int,
    hasGpsCount: Int,
    videoCount: Int,
    scope: GpsScope,
    albumCount: Int,
    allCount: Int,
    onScope: (GpsScope) -> Unit,
    working: Boolean,
    onPreview: () -> Unit,
    onDots: () -> Unit,
    dotCount: Int,
    scroll: ScrollState,
    onBack: () -> Unit
) {
    PanelScaffold(
        title = "推算位置",
        subtitle = null,
        onBack = onBack
    ) {
        GpsSheet(
            plan = plan,
            summary = summary,
            params = params,
            onConfig = onConfig,
            photoCount = photoCount,
            hasGpsCount = hasGpsCount,
            videoCount = videoCount,
            scope = scope,
            albumCount = albumCount,
            allCount = allCount,
            onScope = onScope,
            working = working,
            onPreview = onPreview,
            onDots = onDots,
            dotCount = dotCount,
            scroll = scroll
        )
    }
}

@Composable
private fun SettingsScreen(
    hasAccess: Boolean,
    onRequestAccess: () -> Unit,
    exportingSamples: Boolean,
    onExportSamples: () -> Unit,
    onShowCrash: () -> Unit,
    onOpenTrash: () -> Unit,
    hiddenAlbumCount: Int,
    onOpenHiddenAlbums: () -> Unit,
    onOpenAbout: () -> Unit,
    scroll: ScrollState,
    onBack: () -> Unit
) {
    val colors = AppColor.colors
    PanelScaffold(title = "设置", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
            verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
        ) {
            if (!hasAccess) {
                SectionCard(title = "权限") {
                    Text(
                        "需要「所有文件访问」权限才能修改文件中的时间与位置",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.text2
                    )
                    Spacer(Modifier.height(10.dp))
                    AppButton("去授权", onClick = onRequestAccess, fillWidth = true)
                }
            }

            SectionCard(title = "相册显示") {
                Text(
                    if (hiddenAlbumCount > 0) "已屏蔽 $hiddenAlbumCount 个相册，首页与全部照片中不再展示。"
                    else "可将不需要在首页展示的相册目录添加到屏蔽列表。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                Spacer(Modifier.height(10.dp))
                AppButton(
                    text = "屏蔽相册",
                    onClick = onOpenHiddenAlbums,
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }

            SectionCard(title = "回收站") {
                AppButton("打开回收站", onClick = onOpenTrash, style = AppButtonStyle.Secondary, fillWidth = true)
            }

            SectionCard(title = "数据导出") {
                Text(
                    "仅导出所有带拍摄时间照片的时间、时区与位置坐标，不含照片本体与设备信息，可用于分析优化位置推算算法。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                Spacer(Modifier.height(10.dp))
                AppButton(
                    text = if (exportingSamples) "正在导出…" else "导出照片元数据",
                    onClick = onExportSamples,
                    enabled = hasAccess && !exportingSamples,
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }

            SectionCard(title = "崩溃日志") {
                Text(
                    "崩溃日志仅保存在本地，可复制用于问题排查。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                Spacer(Modifier.height(4.dp))
                AppTextLink(
                    text = "查看上次崩溃日志",
                    showChevron = true,
                    onClick = onShowCrash
                )
            }

            SectionCard(title = "关于") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadius.icon))
                        .clickable(onClick = onOpenAbout)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "关于本应用",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text1,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "v${BuildConfig.VERSION_NAME}",
                        style = AppTnum.secondary,
                        color = colors.text3
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "›",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text3
                    )
                }
            }
        }
    }
}

@Composable
private fun HiddenAlbumsScreen(
    albums: List<AlbumEntry>,
    hiddenAlbums: Set<String>,
    onToggleHidden: (albumPath: String, hide: Boolean) -> Unit,
    onRestoreAll: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = AppColor.colors
    val hiddenCount = remember(albums, hiddenAlbums) {
        albums.count { it.path in hiddenAlbums }
    }
    PanelScaffold(
        title = "屏蔽相册",
        subtitle = if (hiddenCount > 0) "已屏蔽 $hiddenCount 个" else "开启后不在首页展示",
        actions = {
            if (hiddenCount > 0) {
                AppTextLink(text = "全部恢复", onClick = onRestoreAll)
            }
        },
        onBack = onBack
    ) {
        if (albums.isEmpty()) {
            AlbumEmptyState(
                title = "暂无已扫描的相册",
                detail = "返回首页扫描完成后可在此管理屏蔽相册",
                action = null,
                onAction = {}
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppSize.pageMargin,
                    end = AppSize.pageMargin,
                    top = 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(albums, key = { it.path }) { album ->
                    val blocked = album.path in hiddenAlbums
                    Surface(
                        shape = RoundedCornerShape(AppRadius.card),
                        color = colors.surfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(AppRadius.card))
                            .clickable { onToggleHidden(album.path, !blocked) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                val cover = album.coverPath
                                val bmp = if (cover != null) rememberImage(cover, ImageLoader.THUMB_PX) else null
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = album.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        album.name.take(1),
                                        fontSize = AppText.Primary,
                                        color = colors.text3
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.name,
                                    fontSize = AppText.Primary,
                                    lineHeight = AppText.PrimaryLine,
                                    fontWeight = FontWeight.Medium,
                                    color = if (blocked) colors.text3 else colors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildString {
                                    append("${album.photoCount} 项")
                                    if (album.subPath != album.name) {
                                        append(" · ${album.subPath}")
                                    }
                                }
                                Text(
                                    text = meta,
                                    style = AppTnum.secondary,
                                    color = colors.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(24.dp)
                                    .clip(CircleShape)
                                    .background(if (blocked) colors.primary else colors.line)
                                    .padding(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(if (blocked) Alignment.CenterEnd else Alignment.CenterStart)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutScreen(scroll: ScrollState, onBack: () -> Unit) {
    val colors = AppColor.colors
    PanelScaffold(title = "关于", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(horizontal = AppSize.pageMargin, vertical = AppSize.cardGap),
            verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
        ) {
            SectionCard(title = "应用信息") {
                InfoRow("名称", "光影空白")
                AppDivider(modifier = Modifier.padding(vertical = 6.dp))
                InfoRow("版本", BuildConfig.VERSION_NAME)
            }

            SectionCard(title = "功能") {
                Text(
                    "修复照片与视频的拍摄时间、文件修改时间等，并为缺少位置的照片推算并补全位置信息。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text2
                )
            }

            SectionCard(title = "第三方组件") {
                Text(
                    "高德地图 SDK",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text1
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "用于内置地图显示与地名查询，加载时会联网并请求高德服务器。"
                        + "把当前视野或坐标发送给高德服务器。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
            }

            SectionCard(title = "隐私") {
                Text(
                    "照片、视频及其元数据均在本机处理，应用不会收集或上传照片内容；"
                        + "联网仅用于加载内置地图（由高德提供）。"
                        + "应用不含统计、广告或账号体系。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = AppColor.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Medium,
            color = colors.text3,
            modifier = Modifier.width(64.dp)
        )
        Text(
            value,
            style = AppTnum.primary,
            color = colors.text1,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TrashScreen(
    entries: List<TrashBin.Entry>,
    loading: Boolean,
    working: Boolean,
    state: LazyGridState,
    onBack: () -> Unit,
    onRestore: (List<TrashBin.Entry>) -> Unit,
    onPurge: (List<TrashBin.Entry>) -> Unit,
    onEmpty: () -> Unit
) {
    val colors = AppColor.colors
    var multi by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var preview by remember { mutableStateOf<TrashBin.Entry?>(null) }

    fun keyOf(e: TrashBin.Entry) = e.file.absolutePath
    val chosen = entries.filter { keyOf(it) in selected }
    val orderedKeys = remember(entries) { entries.map { keyOf(it) } }
    val entriesNow by rememberUpdatedState(entries)

    LaunchedEffect(entries) {
        val valid = entries.mapTo(HashSet()) { keyOf(it) }
        val filtered = selected.filterTo(HashSet()) { it in valid }
        if (filtered.size != selected.size) selected = filtered
        if (entries.isEmpty()) multi = false
    }

    LaunchedEffect(state, entries) {
        if (entriesNow.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            first to last
        }
            .distinctUntilChanged()
            .collectLatest { (first, last) ->
                val list = entriesNow
                if (list.isEmpty()) return@collectLatest
                val from = (last + 1).coerceAtLeast(0)
                val to = (last + 24).coerceAtMost(list.lastIndex)
                val backFrom = (first - 8).coerceAtLeast(0)
                val paths = ArrayList<String>(32)
                for (i in from..to) paths.add(keyOf(list[i]))
                for (i in backFrom until first) paths.add(keyOf(list[i]))
                if (paths.isNotEmpty()) ImageLoader.prefetch(paths, ImageLoader.THUMB_PX)
            }
    }

    PanelScaffold(
        title = "回收站",
        subtitle = when {
            loading || entries.isEmpty() -> null
            multi -> "已选 ${selected.size} / ${entries.size} 项"
            else -> "${entries.size} 项"
        },
        actions = {
            if (!loading && entries.isNotEmpty()) {
                if (multi) {
                    val allSelected = selected.size == entries.size
                    AppTopBarTextAction(
                        text = if (allSelected) "全不选" else "全选",
                        onClick = {
                            selected = if (allSelected) emptySet() else orderedKeys.toSet()
                        }
                    )
                    AppTopBarTextAction(
                        text = "完成",
                        onClick = {
                            multi = false
                            selected = emptySet()
                        }
                    )
                } else {
                    AppTopBarTextAction(
                        text = "清空",
                        enabled = !working,
                        color = colors.danger,
                        onClick = { if (!working) onEmpty() }
                    )
                }
            }
        },
        onBack = {
            if (multi) {
                multi = false
                selected = emptySet()
            } else {
                onBack()
            }
        }
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = colors.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            entries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "回收站是空的",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    color = colors.text3
                )
            }

            else -> {
                val zone = remember { ZoneId.systemDefault() }
                val trashYearAnchors = remember(entries) {
                    buildFastScrollYearAnchors(entries) { entry ->
                        Instant.ofEpochMilli(entry.trashedAt).atZone(zone).year
                    }
                }
                Column(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            state = state,
                            modifier = Modifier
                                .fillMaxSize()
                                .dragSelectGesture(
                                    state = state,
                                    orderedKeys = orderedKeys,
                                    selectedKeys = selected,
                                    selectionMode = multi,
                                    onSelectionChange = { next, enter ->
                                        selected = next
                                        if (enter && !multi) multi = true
                                    }
                                ),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            items(entries, key = { keyOf(it) }) { e ->
                                TrashTile(
                                    e = e,
                                    selected = keyOf(e) in selected,
                                    multi = multi,
                                    onClick = {
                                        if (multi) {
                                            val k = keyOf(e)
                                            selected = if (k in selected) selected - k else selected + k
                                        } else {
                                            preview = e
                                        }
                                    }
                                )
                            }
                        }
                        GalleryFastScroller(
                            gridState = state,
                            totalItemCount = entries.size,
                            yearAnchors = trashYearAnchors,
                            bubbleInfoProvider = { idx ->
                                val e = entriesNow.getOrNull(idx)
                                if (e == null) {
                                    FastScrollBubbleInfo(dateText = "无时间")
                                } else {
                                    val dateStr = Instant.ofEpochMilli(e.trashedAt)
                                        .atZone(zone)
                                        .toLocalDate()
                                        .format(FAST_SCROLL_DATE_FMT)
                                    val albumDir = e.originalPath?.let { File(it).parentFile?.name }
                                    FastScrollBubbleInfo(
                                        dateText = dateStr,
                                        locationText = albumDir?.takeIf { it.isNotBlank() }?.let { "原相册：$it" }
                                    )
                                }
                            },
                            showYearTicks = trashYearAnchors.isNotEmpty()
                        )
                    }

                if (multi) {
                    AppDivider()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(colors.surfaceCard)
                            .navigationBarsPadding()
                            .padding(horizontal = AppSize.pageMargin, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppButton(
                            text = "恢复 ${chosen.count { it.canRestore }}",
                            onClick = { onRestore(chosen.filter { it.canRestore }) },
                            enabled = chosen.any { it.canRestore } && !working,
                            style = AppButtonStyle.Secondary,
                            modifier = Modifier.weight(1f)
                        )
                        AppButton(
                            text = "删除 ${chosen.size}",
                            onClick = { onPurge(chosen) },
                            enabled = chosen.isNotEmpty() && !working,
                            style = AppButtonStyle.Danger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            }
        }
    }

    preview?.let { p ->
        Dialog(
            onDismissRequest = { preview = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { preview = null }
            ) {
                val big = rememberImage(p.file.absolutePath, ImageLoader.PREVIEW_PX)
                if (big != null) {
                    Image(
                        bitmap = big,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }
                Text(
                    p.name,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun TrashTile(
    e: TrashBin.Entry,
    selected: Boolean,
    multi: Boolean,
    onClick: () -> Unit
) {
    MediaGridTile(
        path = e.file.absolutePath,
        contentDescription = e.name,
        thumbPx = ImageLoader.THUMB_PX,
        isVideo = e.isVideo,
        selectionMode = multi,
        selected = selected,
        onClick = onClick
    )
}

private val TRASH_TIME_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")

@Composable
private fun ClearPickRow(
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    val colors = AppColor.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(AppRadius.icon))
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(34.dp), contentAlignment = Alignment.CenterStart) {
            SelectionBadge(selected = checked && enabled)
        }
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            color = if (enabled) colors.text1 else colors.text4,
            modifier = Modifier.weight(1f)
        )
        Text(
            detail,
            style = AppTnum.secondary,
            color = if (enabled) colors.text3 else colors.text4
        )
    }
}

@Composable
private fun PermissionCard(onRequest: () -> Unit) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "需要「所有文件访问」权限",
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "请在系统设置找到「光影空白」→ 打开「允许访问所有文件」→ 返回即可。",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        Spacer(Modifier.height(16.dp))
        AppButton("去授权", onClick = onRequest)
    }
}

// ------------------------------------------------------------------ 工具

private data class PickSession(
    val target: PhotoItem?,
    val batch: List<PhotoItem>?,
    val modifying: Boolean,
    val nearby: List<GpsEvidence.RefPoint>,
    val auto: GeoPoint?,
    val algo: GeoPoint?,
    val draft: GeoPoint?,
    val hint: GeoPoint?,
    val evidence: GpsEvidence.Evidence?
)
