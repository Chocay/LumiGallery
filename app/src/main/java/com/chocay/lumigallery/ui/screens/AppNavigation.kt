package com.chocay.lumigallery.ui.screens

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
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
import com.chocay.lumigallery.BuildConfig
import com.chocay.lumigallery.R
import com.chocay.lumigallery.backup.BackupRestore
import com.chocay.lumigallery.diag.CrashLog
import com.chocay.lumigallery.diag.Diagnose
import com.chocay.lumigallery.file.AlbumStore
import com.chocay.lumigallery.file.MediaRenamer
import com.chocay.lumigallery.file.MediaTransfer
import com.chocay.lumigallery.file.TrashBin
import com.chocay.lumigallery.location.GpsCluster
import com.chocay.lumigallery.location.GpsEvidence
import com.chocay.lumigallery.location.GpsFixer
import com.chocay.lumigallery.location.LocationSampleExport
import com.chocay.lumigallery.location.MapConfig
import com.chocay.lumigallery.location.MapCore
import com.chocay.lumigallery.location.TrackPoint
import com.chocay.lumigallery.location.TrailExport
import com.chocay.lumigallery.location.TrailFile
import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.PhotoCache
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.media.VisualFingerprint
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.AlbumEntry
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.model.GroupMode
import com.chocay.lumigallery.model.Keyword
import com.chocay.lumigallery.model.OrderedSelection
import com.chocay.lumigallery.model.ParamsFormat
import com.chocay.lumigallery.model.PhotoFilter
import com.chocay.lumigallery.model.PhotoFilterGroup
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.RenameTemplate
import com.chocay.lumigallery.model.SortKey
import com.chocay.lumigallery.model.TargetTimes
import com.chocay.lumigallery.model.TimePlan
import com.chocay.lumigallery.model.TimeSource
import com.chocay.lumigallery.model.VisualSimilarity
import com.chocay.lumigallery.model.groupModeOf
import com.chocay.lumigallery.time.Applier
import com.chocay.lumigallery.time.PhotoSync
import com.chocay.lumigallery.time.TimeResolver
import com.chocay.lumigallery.time.WriteDecider
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppChip
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppPullToRefreshBox
import com.chocay.lumigallery.ui.components.AppTextField
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppToastData
import com.chocay.lumigallery.ui.components.AppToastHost
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.components.FAST_SCROLL_DATE_FMT
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
import com.chocay.lumigallery.ui.components.GalleryFastScroller
import com.chocay.lumigallery.ui.components.ProgressDialog
import com.chocay.lumigallery.ui.components.RenameDialog
import com.chocay.lumigallery.ui.components.RenameSample
import com.chocay.lumigallery.ui.components.SectionCard
import com.chocay.lumigallery.ui.components.SelectionBadge
import com.chocay.lumigallery.ui.components.SortDirectionIcon
import com.chocay.lumigallery.ui.components.TOP_BAR_HEIGHT
import com.chocay.lumigallery.ui.components.TimeEditorDialog
import com.chocay.lumigallery.ui.components.TimePart
import com.chocay.lumigallery.ui.components.buildFastScrollYearAnchors
import com.chocay.lumigallery.ui.components.rememberPhotoFastScrollBubbleProvider
import com.chocay.lumigallery.ui.location.GpsConfigScreen
import com.chocay.lumigallery.ui.location.GpsDots
import com.chocay.lumigallery.ui.location.GpsPreviewScreen
import com.chocay.lumigallery.ui.location.GpsScope
import com.chocay.lumigallery.ui.location.GpsSheet
import com.chocay.lumigallery.ui.location.GpsSummary
import com.chocay.lumigallery.ui.location.MapCameraMemo
import com.chocay.lumigallery.ui.location.MapDot
import com.chocay.lumigallery.ui.location.MapPin
import com.chocay.lumigallery.ui.location.MapStage
import com.chocay.lumigallery.ui.location.PickState
import com.chocay.lumigallery.ui.location.PreviewFilterState
import com.chocay.lumigallery.ui.location.PreviewReturnAnchor
import com.chocay.lumigallery.ui.location.PreviewSort
import com.chocay.lumigallery.ui.location.PreviewStatusFilter
import com.chocay.lumigallery.ui.nav.AppRoute
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import com.chocay.lumigallery.ui.viewer.PhotoViewer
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
internal fun defaultRoot(): String = Environment.getExternalStorageDirectory().absolutePath

/**
 * 屏幕四角的物理圆角半径（px）。
 *
 * API 31 起才能直接问系统（`Display.getRoundedCorner`）。拿不到就返回 0 ——
 * 那时候离场页就是直角，不比改之前更差，只是少了这一点圆角。
 */
internal fun screenCornerRadiusPx(ctx: Context): Float {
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
internal const val ENTER_X1 = 0.34f
internal const val ENTER_Y1 = 0.08f
internal const val ENTER_X2 = 0.66f
internal const val ENTER_Y2 = 0.92f

internal val PageEnterEase = CubicBezierEasing(ENTER_X1, ENTER_Y1, ENTER_X2, ENTER_Y2)

/**
 * 离场曲线 —— **进场曲线的严格时间反演**（控制点 180° 中心对称：
 * `(x1,y1,x2,y2) → (1−x2, 1−y2, 1−x1, 1−y1)`）。
 *
 * 因为上面那条是自逆的，这里算出来和 PageEnterEase **是同一个函数** ——
 * 这正是"两个方向节奏完全一致"的来源，不是巧合。
 */
internal val PageExitEase = CubicBezierEasing(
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
internal const val NAV_MS = 320

/**
 * 换页时"后面那一页被推走多远"（占屏宽比例）。
 *
 * iOS 的 push/pop 就是这个量级：上层页走满一屏，下面那页只被推走大约三成并压暗。
 * 让得太少（1/8）看不出两层在错开，像一整块在平移；太多又会抢上层的戏。
 */
internal const val PARALLAX = 0.30f

/**
 * 被推走那一层的压暗强度（纯黑 25%）。
 *
 * 8% 在真机上几乎看不出来，两层"错开"的层次感就没了。
 */
internal const val DIM_ALPHA = 0.25f

/**
 * 「关键词 → 筛选 → 排序 → 分组」一次算完的结果，外加筛选条要用的各项计数。
 *
 * 打成一个快照是为了让下游只依赖**一份**数据：网格用 [ordered]/[groups]，
 * 筛选条用 [counts]，关键词条用 [keywordBase]，三处口径永远一致。
 */
internal class OrderSnapshot(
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
internal class SimRankMemo {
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
internal fun rememberOrder(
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
internal fun <T> SlideStack(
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
    /** 被压在下面但**保留着**的页面列表（见类注释里的「保活」） */
    var kept by remember { mutableStateOf<List<T>>(emptyList()) }
    var goingForward by remember { mutableStateOf(true) }
    val p = remember { Animatable(1f) }

    LaunchedEffect(state) {
        if (state == shown) return@LaunchedEffect
        // 上一次还没播完就又切了：直接定格结束，避免同时存在三层
        if (p.value < 1f) p.snapTo(1f)
        goingForward = forward
        // 目标页正好是保活的页面（这次是返回）：它已经在组合里、也画好了，
        // 直接把它"提"成当前页，不需要任何重新组合。
        val reviving = state in kept
        val old = shown
        leaving = old
        shown = state
        if (reviving) kept = kept.filterNot { it == state }
        p.snapTo(0f)
        p.animateTo(1f, tween(NAV_MS, easing = LinearEasing))
        leaving = null
        // 动画收尾时才决定留谁：旧页允许保活就留它，原有保活页仍有效则继续保留
        val nextKept = ArrayList<T>(kept.size + 1)
        for (item in kept) {
            if (item != shown && keepAlive(item) && item !in nextKept) {
                nextKept.add(item)
            }
        }
        if (old != shown && keepAlive(old) && old !in nextKept) {
            nextKept.add(old)
        }
        kept = nextKept
    }

    Box(modifier.fillMaxSize()) {
        // 谁画在上面完全由下面的 zIndex 决定，不靠顺序
        val layers: List<T> = buildList {
            for (item in kept) {
                if (item != shown && item != leaving) add(item)
            }
            leaving?.let { add(it) }
            add(shown)
        }
        layers.forEach { layerState ->
            val isLeaving = leaving != null && layerState == leaving
            val isKept = layerState in kept && !isLeaving && layerState != shown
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
