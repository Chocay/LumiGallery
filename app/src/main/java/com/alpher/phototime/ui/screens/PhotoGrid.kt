package com.alpher.phototime.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alpher.phototime.R
import com.alpher.phototime.file.formatDuration
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.PhotoRotation
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.GroupMode
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.groupModeOf
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * 缩略图角标的内边距。
 *
 * 横向用 [CELL_TAG_PAD]，纵向用 [CELL_TAG_PAD_V]（更小）：文字本身自带约 2dp 的
 * 行高空白（字形上下留白），上下再垫 4dp 看着就比左右宽。视觉上对齐 4dp 靠两边各省 2dp。
 */
private val CELL_TAG_PAD = 4.dp
private val CELL_TAG_PAD_V = 0.dp

/** 角标文字颜色：压在照片上，透一点比纯白柔和 */
private val CELL_TAG_COLOR = Color.White.copy(alpha = 0.75f)

/**
 * 网格的分组数据：一段「表头 + 这一组的照片」。
 *
 * 为什么不用 `List<Pair<String, List<PhotoItem>>>`：
 * `List` 在 Compose 眼里是**不稳定**类型，只要它是参数，整块网格就永远跳不过重组；
 * 包成一个 `@Immutable` 的具名类型之后，它是稳定的。
 * 语义上也更清楚:"空 key = 这一组不画表头"这个约定有了落脚点。
 */
@Immutable
class PhotoGroups(val items: List<Pair<String, List<PhotoItem>>>) {
    val isEmpty: Boolean get() = items.isEmpty()
}

/**
 * 勾选集合的包装（同样是稳定类型）。
 *
 * 由 AppScreen 用 `remember(selection)` 生成:选中项没变时实例不变，
 * 变了一定是新实例，网格该刷新的时候不会漏。
 */
@Immutable
class SelectedPaths(val paths: Set<String>) {
    operator fun contains(path: String): Boolean = path in paths
}

/**
 * 网格的对外回调。
 *
 * **用可变字段而不是构造参数**：AppScreen 每次重组都往里写最新的一份，
 * 但实例始终是同一个 —— 对 Compose 来说它是稳定的，网格不会因为回调"换了个 lambda"
 * 就整块重组（以前内联 lambda 每次都换实例，这一条就把跳过重组彻底堵死了）。
 * 读值发生在点击那一刻，所以拿到的永远是最新的闭包，不会有"点到旧列表"的问题。
 */
@Stable
class PhotoGridActions {
    var onOpen: (PhotoItem) -> Unit = {}
    var onToggle: (PhotoItem) -> Unit = {}
    var onEnterSelection: (PhotoItem) -> Unit = {}
    /** 双指缩放换列数：传「该用多少列」；null = 不接这个手势 */
    var onColumns: ((Int) -> Unit)? = null
}

/**
 * 相册网格：按月份分组，一行 N 张。
 *
 * [state] 必须由外面（AppScreen）持有：点进详情页时整个网格会离开组合，
 * 如果 state 建在这里，返回时就是全新的 LazyGridState，滚动位置直接丢回顶部。
 */
@Composable
fun PhotoGrid(
    groups: PhotoGroups,
    columns: Int,
    selectionMode: Boolean,
    /** 勾选中的路径。单独传一份集合，而不是往每张照片里塞 `selected` 字段 —— 见 AppScreen 的说明 */
    selectedPaths: SelectedPaths,
    state: LazyGridState,
    /** 回调集合：实例恒定，网格不会因为它被重组（以前内联 lambda 每次都换实例） */
    actions: PhotoGridActions,
    modifier: Modifier = Modifier,
    /**
     * 底部额外留白：手势条高度 + 浮在网格上的底栏高度。
     *
     * 网格本身要一直画到屏幕最底下（否则手势条后面就是一条空背景，
     * 看起来像导航栏没沉浸），但最后一行得能滚到浮层上面去，
     * 所以只靠 contentPadding 让位，而不是把整个视口缩小。
     */
    bottomInset: Dp = 0.dp
) {
    // 手势回调/参数都会随重组换新实例，而 pointerInput 只注册一次 ——
    // 这里用 rememberUpdatedState 接住，闭包里读到的才是最当前的值
    val columnsCb = rememberUpdatedState(actions.onColumns)
    val columnsNow = rememberUpdatedState(columns)

    // 手势期间的连续缩放。列数由「起始列数 + 累计倍数」换算，所以不需要中间基准。
    var pinchScale by remember { mutableFloatStateOf(1f) }
    // 手势状态：当前列数、本档内的缩放、上一帧的累计倍数（用来取增量）
    var gestureCols by remember { mutableIntStateOf(0) }
    var gestureScale by remember { mutableFloatStateOf(1f) }
    var lastAcc by remember { mutableFloatStateOf(1f) }
    /** 这一趟捏合是否已经换过档了（一次手势最多一档，抬手才清零） */
    var steppedThisGesture by remember { mutableStateOf(false) }

    /**
     * 捏合中点（0–1，屏幕坐标比例）。缩放就以它为原点 ——
     * 两指中间的这张才是用户在看的那张，缩放开在左上角会像"整块在飘"。
     */
    var focusX by remember { mutableFloatStateOf(0.5f) }
    var focusY by remember { mutableFloatStateOf(0.5f) }

    /**
     * 刚换过档的这段时间为 true（约 220ms）。
     *
     * 换列那一刻**不能**播位移动画：每张都要从旧列数的位置滑到新位置，
     * 中途会出现"一行只填了 5 张、右边空一片"的残缺状态（用户截图里那个）。
     * 现在改成整块淡入（见下面的 `fade`），布局直接到位，眼睛看到的是
     * "原来的淡下去、新位置的淡出来"。
     */
    var tierFading by remember { mutableStateOf(false) }
    val fade = remember { Animatable(1f) }
    var fadeReady by remember { mutableStateOf(false) }

    /** 换档瞬间的"旧布局底片"（见 [FrozenSpec]），淡入完成后丢掉 */
    var frozen by remember { mutableStateOf<FrozenSpec?>(null) }
    var prevColumns by remember { mutableStateOf(columns) }
    var prevGroups by remember { mutableStateOf(groups) }

    LaunchedEffect(columns) {
        if (!fadeReady) {
            fadeReady = true
            return@LaunchedEffect
        }
        // 旧布局留在下面当底片（用**换档前**的列数、分组、滚动位置），
        // 新布局在上面从透明淡到不透明 —— 这才是真正的两层交叉淡化，
        // 而不是"旧的一下消失、新的淡进来"（后者开头那一帧有明显的位置跳）
        frozen = FrozenSpec(
            columns = prevColumns,
            groups = prevGroups,
            index = state.firstVisibleItemIndex,
            offset = state.firstVisibleItemScrollOffset
        )
        tierFading = true
        fade.snapTo(0f)
        fade.animateTo(1f, tween(200, easing = LinearEasing))
        tierFading = false
        frozen = null
    }
    // 记下"这一次"的取值，供下一次换档当底片用。
    // 放在另一个 effect 里：换列时上面那个要先读到旧值。
    LaunchedEffect(columns, groups) {
        prevColumns = columns
        prevGroups = groups
    }
    var gridWidth by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val cellGap = gapFor(columns)
    val gapPx = with(LocalDensity.current) { cellGap.roundToPx() }
    /**
     * 当前列数下每个格子多少像素 → 该取哪一档缩略图。
     *
     * 4 列一格约 300px，16 列只有 70 多 px；按档位取图，16 列时单张内存小 6 倍，
     * 同样容量的缓存能装下十几倍的张数 —— 快速往下滑才不会一路重新解码。
     */
    val thumbPx = remember(gridWidth, columns, gapPx) {
        val cell = if (gridWidth > 0)
            ((gridWidth - gapPx * (columns - 1)) / columns).coerceAtLeast(1)
        else ImageLoader.THUMB_PX
        ImageLoader.bucketFor(cell)
    }

    // 分组标题常显：换档已经足够平滑，再淡出淡入反而像在闪
    // 分组表头 → 该组第一张照片路径。合并分组时要用它把"旧标题"插回原位。
    val headerMap = remember(groups) {
        groups.items.filter { it.first.isNotEmpty() }
            .associate { it.first to (it.second.firstOrNull()?.path ?: "") }
    }
    var prevHeaders by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // 正在收起的旧标题：(分组键, 该组第一张照片路径)
    var collapsingHeaders by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    val groupMode = groupModeOf(columns)
    var lastMode by remember { mutableStateOf(groupMode) }

    /**
     * 分组粒度**刚变**的那一帧为 true。
     *
     * 只在这时候出现的标题才播"从 0 长出来"的动画；平时滚动中新进入视口的标题不播 ——
     * 否则每滚一屏，表头都要"淡入"一次。
     */
    val modeWatch = remember { ModeWatch() }
    modeWatch.observe(groupMode)

    // 分组粒度变化（日→月、月→年）时，被合并掉的标题先慢慢收起，再真正消失。
    LaunchedEffect(groupMode) {
        val gone = prevHeaders.filterKeys { it !in headerMap }
        if (groupMode != lastMode && gone.isNotEmpty()) {
            collapsingHeaders = gone.toList()
            delay(320)
            collapsingHeaders = emptyList()
        }
        lastMode = groupMode
        prevHeaders = headerMap
    }
    // 普通刷新（换相册、筛选）也要更新基准，否则下次合并会把陈年标题当"刚消失的"
    LaunchedEffect(headerMap) { if (groupMode == lastMode) prevHeaders = headerMap }

    val entries = remember(groups, collapsingHeaders) {
        buildList {
            groups.items.forEach { (key, list) ->
                if (key.isNotEmpty()) add(GridEntry.Header(key, list.size))
                list.forEach { p ->
                    collapsingHeaders.forEach { (gk, anchorPath) ->
                        if (anchorPath == p.path) add(GridEntry.Collapsing(gk))
                    }
                    add(GridEntry.Cell(p))
                }
            }
        }
    }

    /**
     * 预取：跟着可见范围，把**前方一两屏**的缩略图先解出来。
     *
     * 只靠按需加载的话，格子进入组合才开始解码，一屏三十个格子就是三十次解码排队，
     * 手指一快就永远慢一拍 —— 看到的就是"大量灰白占位、图慢慢冒出来"。
     * 系统相册看起来像提前加载好的，一半是靠系统级缩略图、另一半就是靠这种预取。
     *
     * 细节：
     *  - 用 `snapshotFlow` 只盯可见区间，`collectLatest` 让新的区间取消旧的预取，
     *    所以手指掉头时不会继续按老方向白算；
     *  - `entriesNow` 用 `rememberUpdatedState` 接住，避免把 1 万条的列表当 remember key
     *    （那会每次重组做一次 O(n) 的结构比较）；
     *  - 档位变了（换列数）也要重跑：同一张照片在新档位是另一条缓存。
     */
    val entriesNow by rememberUpdatedState(entries)
    LaunchedEffect(state, thumbPx) {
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
                // 前方多备一些（约 1.5 屏），手指掉头时后面也留一小段
                val ahead = columns * 6
                val behind = columns * 2
                val from = (last + 1).coerceAtLeast(0)
                val to = (last + ahead).coerceAtMost(list.lastIndex)
                val backFrom = (first - behind).coerceAtLeast(0)
                val paths = ArrayList<String>(ahead + behind)
                for (i in from..to) {
                    val e = list[i]
                    if (e is GridEntry.Cell) paths.add(e.item.path)
                }
                for (i in backFrom until first) {
                    val e = list[i]
                    if (e is GridEntry.Cell) paths.add(e.item.path)
                }
                if (paths.isNotEmpty()) ImageLoader.prefetch(paths, thumbPx)
            }
    }

    /**
     * 换一档，并把两指中点下面那张照片**留在中点附近**。
     *
     * 用户关心的是中点那张（他要放大看它、或缩小看它周围），换档后它跑到屏幕外
     * 等于把注意点弄丢了。做法和 16 列点击退档一致：记下它的条目索引，
     * 等新列数布好局再滚到"它落在中点高度"的位置。
     * 这一刻整块正好在淡入，滚动是看不出来的。
     */
    fun stepTo(target: Int, fx: Float, fy: Float) {
        val info = state.layoutInfo
        val vw = info.viewportSize.width.toFloat()
        val vh = info.viewportSize.height.toFloat()
        val px = fx * vw
        val py = fy * vh
        val anchor = info.visibleItemsInfo.firstOrNull { i ->
            px >= i.offset.x && px <= i.offset.x + i.size.width &&
                py >= i.offset.y && py <= i.offset.y + i.size.height
        }
        columnsCb.value?.invoke(target)
        if (anchor == null || vh <= 0f) return
        val newCell = cellWidthPx(target, gridWidth, gapPx)
        if (newCell <= 0f) return
        // 中点上方还有几行？换档后这几行要保留，中点那张才会还在中点
        val rowsAbove = (py / newCell).toInt().coerceAtLeast(0)
        val dest = (anchor.index - rowsAbove * target).coerceAtLeast(0)
        scope.launch {
            withFrameNanos { }
            withFrameNanos { }
            state.scrollToItem(dest)
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 底片在下，新布局在上（新布局的 alpha 从 0 涨到 1，旧的就被盖住了）
        frozen?.let { spec ->
            key(spec.columns, spec.groups) {
                FrozenGrid(spec, gridWidth, gapPx, bottomInset)
            }
        }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = state,
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { gridWidth = it.width }
            .graphicsLayer {
                scaleX = pinchScale
                scaleY = pinchScale
                alpha = fade.value
                // 以**两指中点**为原点：手指下面那张照片原地不动，周围的往里收/往外张 ——
                // 这才是"我在放大/缩小这张"的直觉。以前钉在左上角，整块内容会往左上跑。
                transformOrigin = TransformOrigin(focusX, focusY)
            }
            .then(
                if (actions.onColumns == null) Modifier
                else Modifier.pinchZoom(
                    onZoom = { acc, fx, fy ->
                        // 手势开始：记下当前列数与"本档内的缩放"
                        if (gestureCols <= 0) {
                            gestureCols = columnsNow.value
                            gestureScale = 1f
                            lastAcc = 1f
                            steppedThisGesture = false
                        }
                        // 缩放原点跟着两指中点走（只写状态，读在图层块里，不会每帧重组）
                        if (focusX != fx) focusX = fx
                        if (focusY != fy) focusY = fy
                        // 用增量而不是累计值：换档时会把基准重置，累计值就不再有意义
                        val dz = if (lastAcc > 0f) acc / lastAcc else 1f
                        lastAcc = acc
                        // 只防住"手指抽风"级别的极端值，**不能**夹太窄：
                        // 16 列→8 列需要放大到 2.0 倍（148/74）才够，夹在 1.6 就永远换不过去
                        var gs = (gestureScale * dz).coerceIn(0.25f, 4f)

                        // **一次手势只换一档**：换过之后这一趟剩下的距离只做视觉缩放。
                        // 换档时机取"缩放后的视觉格子尺寸正好等于下一档的自然尺寸"：
                        // 那一刻换列，画面尺寸完全不变、只有布局重排，看不出跳动。
                        if (!steppedThisGesture) {
                            val cur = gestureCols
                            val denser = denserOf(cur)
                            val sparser = sparserOf(cur)
                            val curCell = cellWidthPx(cur, gridWidth, gapPx)
                            if (curCell > 0f) {
                                if (denser != cur &&
                                    gs * curCell <= cellWidthPx(denser, gridWidth, gapPx)
                                ) {
                                    gestureCols = denser
                                    gs = 1f
                                    steppedThisGesture = true
                                    stepTo(denser, fx, fy)
                                } else if (sparser != cur &&
                                    gs * curCell >= cellWidthPx(sparser, gridWidth, gapPx)
                                ) {
                                    gestureCols = sparser
                                    gs = 1f
                                    steppedThisGesture = true
                                    stepTo(sparser, fx, fy)
                                }
                            }
                        }

                        // 换过档之后这一趟就**锁死尺寸**：图片停在目标档位的大小上不再变化，
                        // 想继续缩放必须抬手、重新捏一次。这样"一次手势 = 一档"看得清楚。
                        if (steppedThisGesture) gs = 1f

                        // 到两头就钉死在自然尺寸：5 列不能再放大，16 列不能再缩小。
                        // 值没变时**不写状态**，免得每帧都触发一次重组（手指在极限上抖动时尤其明显）
                        val clamped = when {
                            gestureCols <= MIN_COLUMNS -> gs.coerceAtMost(1f)
                            gestureCols >= TINY_COLUMNS -> gs.coerceAtLeast(1f)
                            else -> gs
                        }
                        gestureScale = clamped
                        if (pinchScale != clamped) pinchScale = clamped
                    },
                onEnd = { _ ->
                    // 列数在手势过程中已经换好了，抬手把残余缩放收回 1；
                    // 同时清掉"这一趟换过档"的标记，下一次捏合才能再换一档
                    gestureCols = 0
                    gestureScale = 1f
                    lastAcc = 1f
                    steppedThisGesture = false
                    scope.launch {
                        Animatable(pinchScale).animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                        ) { pinchScale = value }
                    }
                }
                )
            ),
        contentPadding = PaddingValues(bottom = 12.dp + bottomInset),
        horizontalArrangement = Arrangement.spacedBy(cellGap),
        verticalArrangement = Arrangement.spacedBy(cellGap)
    ) {
        // 内容统一成一张表：分组标题 / 正在收起的旧标题 / 照片。
        // 「收起」的标题在分组合并时还要占位一小会儿，让它的高度慢慢变成 0，
        // 而不是数据一变就整块消失。
        items(
            items = entries,
            key = { it.key },
            span = { e -> if (e is GridEntry.Cell) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
            contentType = { it.type }
        ) { e ->
            when (e) {
                is GridEntry.Header -> GroupHeader(
                    e.groupKey, e.count, pinchScale,
                    animateEnter = modeWatch.justChanged,
                    // 换列时表头跟着"挪位"，而不是瞬移；高度/透明度由标题自己播（见 GroupHeader）。
                    // 换档那一下（tierFading）不做位移：整块在淡入，位移只会露出残缺行。
                    if (tierFading) Modifier else Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                    )
                )

                is GridEntry.Collapsing -> CollapsingHeader(e.groupKey)

                is GridEntry.Cell -> {
                    // 只做位移过渡：fade 在 LazyGrid 回收/重排时会反复触发，
                    // 16 列那种小格子里就是"疯狂闪"。16 列干脆不做动画 ——
                    // 格子太小，位移动画既看不出来，还会让几百个 item 同时跑动画。
                    val cellMod = if (columns >= TINY_COLUMNS || tierFading) Modifier
                    else Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                    )
                    PhotoCell(
                        item = e.item,
                        thumbPx = thumbPx,
                        modifier = cellMod,
                        selectionMode = selectionMode,
                        // 只有按日分组（5 列，格子够大）才显示角标与播放三角；
                        // 8 列、16 列时格子小，标上去只会糊成一片
                        showTags = columns < MAX_COLUMNS,
                        selected = e.item.path in selectedPaths,
                        // 16 列时**不进详情页**，而是退一档到 8 列：
                        // 那个大小下点中的是哪张本来就说不准，而且一进详情页就要解 1600px 大图，
                        // 手指还在连点时最容易卡。退一档之后再看清、再点，两下就到。
                        onClick = {
                            when {
                                selectionMode -> actions.onToggle(e.item)
                                columns >= TINY_COLUMNS -> {
                                    // 退档时**以点中的这张为中心**重新铺满：
                                    // 不然换列后它会跑到屏幕外，用户还得再找一遍。
                                    // entries 的顺序和列数无关，所以这个索引换列后仍然有效。
                                    val idx = state.layoutInfo.visibleItemsInfo
                                        .firstOrNull { it.key == e.key }?.index ?: 0
                                    val newCols = sparserOf(columns)
                                    val vh = state.layoutInfo.viewportSize.height
                                    val newCell = cellWidthPx(newCols, gridWidth, gapPx)
                                    val rows = if (newCell > 0f) (vh / newCell).toInt() else 0
                                    // 让点中的那行落在竖直中间：往上挪半屏的条目数
                                    val offset = (rows / 2).coerceAtLeast(1) * newCols
                                    actions.onColumns?.invoke(newCols)
                                    scope.launch {
                                        // 等新列数真正布好局再滚，否则会被 LazyGrid 按旧锚点拽回去
                                        withFrameNanos { }
                                        withFrameNanos { }
                                        state.scrollToItem((idx - offset).coerceAtLeast(0))
                                    }
                                }
                                else -> actions.onOpen(e.item)
                            }
                        },
                        onLongClick = { if (selectionMode) actions.onToggle(e.item) else actions.onEnterSelection(e.item) },
                        onToggle = { actions.onToggle(e.item) }
                    )
                }
            }
        }
    }
    }
}

/**
 * 换档瞬间的「旧布局底片」。
 *
 * 规格书里是两套列表叠着做 progress 驱动的 cross-fade。这个 app 的档位是
 * **一次手势只走一档**的离散切换，所以不需要连续 progress —— 只需要：
 * 换档那一刻把旧列数、旧分组、旧滚动位置记下来画在下面，新布局在上面淡入。
 * 结果是一样的两层交叉淡化，但少一整层常驻的列表（也就少一倍的图片请求和内存）。
 */
private class FrozenSpec(
    val columns: Int,
    val groups: PhotoGroups,
    val index: Int,
    val offset: Int
)

/**
 * 旧布局的底片。
 *
 * 只画"看起来一样"的三样东西：分组标题、正方形缩略图、同样的间距。
 * 不接点击、不播动画、不预取、不做角标 —— 它只存在 200ms，
 * 而且一直被上层半透明盖着，多做任何事都是浪费。
 */
@Composable
private fun FrozenGrid(
    spec: FrozenSpec,
    gridWidth: Int,
    gapPx: Int,
    bottomInset: Dp
) {
    val cellPx = cellWidthPx(spec.columns, gridWidth, gapPx).toInt().coerceAtLeast(1)
    val thumbPx = ImageLoader.bucketFor(cellPx)
    // 用自己的 state 停在"换档前那一刻"的滚动位置
    val st = remember(spec) { LazyGridState(spec.index, spec.offset) }
    val gap = gapFor(spec.columns)
    LazyVerticalGrid(
        columns = GridCells.Fixed(spec.columns),
        state = st,
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 12.dp + bottomInset),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        spec.groups.items.forEach { (key, list) ->
            if (key.isNotEmpty()) {
                item(key = "h:$key", contentType = "h") {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(HEADER_HEIGHT),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Text(
                            groupTitle(key),
                            fontSize = AppText.Emphasis,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(start = AppSize.pageMargin, bottom = 6.dp)
                        )
                    }
                }
            }
            items(list, key = { "c:${it.path}" }, contentType = { "c" }) { p ->
                val bmp = rememberImage(p.path, thumbPx)
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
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
        }
    }
}

/**
 * 双指缩放：连续跟随手指，松手才提交。
 *
 * 只在**两指及以上**时介入：单指拖拽原样放给列表滚动。
 * 事件在 Initial 阶段消费 —— 否则 LazyGrid 的滚动会先吃掉第二根手指，
 * 捏合就变成「一边滚一边缩」。
 *
 * [onZoom] 每帧回传累计倍数：画布跟着手指连续缩放，**一次手势最多换一档**
 * （换过之后剩下的距离只做视觉缩放），抬手时 [onEnd] 把残余缩放收回 1。
 * 这样"捏一次 = 动一档"，不会一按快就把 5 列直接甩到 16 列。
 */
private fun Modifier.pinchZoom(
    onZoom: (acc: Float, focusX: Float, focusY: Float) -> Unit,
    onEnd: (acc: Float) -> Unit
): Modifier = pointerInput(Unit) {
    var acc = 1f
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var multi = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.size >= 2) {
                multi = true
                val z = event.calculateZoom()
                if (z.isFinite() && z > 0f) acc = (acc * z).coerceIn(0.2f, 5f)
                val c = event.calculateCentroid(useCurrent = true)
                val fx = if (size.width > 0) (c.x / size.width).coerceIn(0f, 1f) else 0.5f
                val fy = if (size.height > 0) (c.y / size.height).coerceIn(0f, 1f) else 0.5f
                onZoom(acc, fx, fy)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
        if (multi) onEnd(acc)
        acc = 1f
    }
}

/**
 * 格子之间的缝：列数越多、每格越小，缝也得跟着收，否则 16 列时全是缝隙看不到图。
 * 换列判断用的是同一个像素值。
 */
private fun gapFor(columns: Int) = when {
    columns >= MAX_COLUMNS -> 0.5.dp
    else -> 1.dp
}

/**
 * 列数只有这三档：5 → 8 → 16。
 *
 * 去掉了原来的 4 列：它和 5 列只差一格宽度，肉眼几乎分不出，
 * 却多出一整套档位要照顾（分组、角标、换档判定、缓存档位），收益不值这个复杂度。
 */
internal const val MIN_COLUMNS = 5
internal const val MAX_COLUMNS = 8
internal const val TINY_COLUMNS = 16

/**
 * 列数阶梯。
 *
 * 必须是一张**有序表**而不是一个 coerceIn 区间：从 16 列往回捏时，
 * 按线性区间算会得到 15 → 再被夹回 16，于是卡在 16 列出不来（这个 bug 出现过）。
 * 有了阶梯表，16 的下一档就是 8。
 */
internal val COLUMN_LADDER = intArrayOf(MIN_COLUMNS, MAX_COLUMNS, TINY_COLUMNS)

/** 下一档"更密"（列更多）；已在最密就返回自己 */
internal fun denserOf(columns: Int): Int =
    COLUMN_LADDER.firstOrNull { it > columns } ?: columns

/** 下一档"更疏"（列更少）；已在最疏就返回自己 */
internal fun sparserOf(columns: Int): Int =
    COLUMN_LADDER.lastOrNull { it < columns } ?: columns

/**
 * 某一列数下，一个格子的像素宽度。
 *
 * 换档点就取"当前视觉宽度正好等于下一档的自然宽度"那一刻：这一刻换列不需要任何缩放补偿，
 * 眼睛看到的是尺寸不变、只是布局重排（照片被挤到上一行）。
 */
private fun cellWidthPx(columns: Int, width: Int, gapPx: Int): Float {
    if (columns <= 0 || width <= 0) return 0f
    return (width - gapPx * (columns - 1)).toFloat() / columns
}

/** 把任意列数吸到最近的合法档位（对外部传进来的值兜底用） */
internal fun normalizeColumns(n: Int): Int =
    COLUMN_LADDER.minByOrNull { kotlin.math.abs(it - n) } ?: MIN_COLUMNS

/**
 * 网格里一行内容的三种可能。
 *
 * 之所以要合成一张表而不是「groups.forEach { 外加 items(list) }」：
 * 分组合并时需要在某张照片**前面**插一个正在收起的旧标题，混合迭代是唯一能表达这件事的方式。
 */
private sealed class GridEntry {
    abstract val key: String
    abstract val type: String

    data class Header(val groupKey: String, val count: Int) : GridEntry() {
        override val key get() = "header-$groupKey"
        override val type get() = "header"
    }

    data class Collapsing(val groupKey: String) : GridEntry() {
        override val key get() = "collapsing-$groupKey"
        override val type get() = "collapsing"
    }

    data class Cell(val item: PhotoItem) : GridEntry() {
        override val key get() = item.path
        override val type get() = "cell"
    }
}

/** 分组标题被合并掉时的高度 */
private val HEADER_HEIGHT = 40.dp

/** 旧标题收掉用多久（高度）；透明度稍快一点，先"看不见"再"没位置" */
private const val COLLAPSE_MS = 240

/** 新标题等多久才开始长出来（让上一步先做完） */
private const val EXPAND_DELAY_MS = 150L

/** 新标题长出来的时长 */
private const val EXPAND_MS = 250

/**
 * 盯住"分组粒度刚变"的那一帧。
 *
 * 用普通对象而不是 `mutableStateOf`：这个判断只在组合期读一次，
 * 不需要触发重组；写成状态反而会因为"读→写"来回抖动。
 */
private class ModeWatch {
    private var last: GroupMode? = null
    var justChanged: Boolean = false
        private set

    fun observe(mode: GroupMode) {
        justChanged = last != null && last != mode
        last = mode
    }
}

/**
 * 正在收起的旧标题：高度 40dp → 0、同时淡出。
 *
 * 缩小到一定程度（日→月）时，几个旧标题要合并成一个新标题。如果直接换数据，
 * 那几个标题会"啪"地消失、下面的照片瞬间跳上去；现在它们先慢慢收成 0 高度，
 * 照片再顺势补位。
 */
@Composable
private fun CollapsingHeader(groupKey: String) {
    var collapsed by remember { mutableStateOf(false) }
    LaunchedEffect(groupKey) { collapsed = true }
    val height by animateDpAsState(
        targetValue = if (collapsed) 0.dp else HEADER_HEIGHT,
        animationSpec = tween(durationMillis = COLLAPSE_MS),
        label = "collapsingHeaderHeight"
    )
    val alpha by animateFloatAsState(
        targetValue = if (collapsed) 0f else 1f,
        animationSpec = tween(durationMillis = COLLAPSE_MS * 3 / 4),
        label = "collapsingHeaderAlpha"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds(),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            groupTitle(groupKey),
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = AppColor.colors.text1.copy(alpha = alpha),
            modifier = Modifier.padding(start = AppSize.pageMargin, bottom = 6.dp)
        )
    }
}

/**
 * 分组的表头：年 / 月 / 日。
 *
 * 两件事很容易做错：
 *  - 捏合时整个网格是**整张画布缩放**的，表头会跟着变大变小。这里用 `1/scale` 反向抵消，
 *    让字号在捏合过程中保持固定。
 *  - 列数变化会让分组粒度变化（5 列上下是月/日，16 列是年）。旧表头在换档前先淡出、
 *    换档后淡入，避免硬闪。
 */
/**
 * 分组标题。
 *
 * 合并 / 分裂时它是"接上去的那一半"：旧标题先收（[CollapsingHeader]），
 * 新标题隔一小会儿再从 0 高度 + 全透明长到自然高度 ——
 * 于是组间距是"先收窄、再撑开"，而不是一帧跳过去。
 *
 * [animateEnter] 只在分组粒度刚变的那一帧为 true，滚动中新出现的标题直接按到位显示，
 * 否则每滚一屏都要看一遍标题淡入。
 */
@Composable
private fun GroupHeader(
    key: String,
    count: Int,
    scale: Float,
    animateEnter: Boolean,
    modifier: Modifier = Modifier
) {
    val safe = if (scale <= 0.01f) 1f else scale
    var shown by remember { mutableStateOf(!animateEnter) }
    LaunchedEffect(Unit) {
        if (animateEnter) {
            // 等旧标题收得差不多了再长出来，两个动作才分得开
            delay(EXPAND_DELAY_MS)
            shown = true
        }
    }
    val enter by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = EXPAND_MS, easing = FastOutSlowInEasing),
        label = "headerEnter"
    )
    Box(
        Modifier
            .fillMaxWidth()
            // 高度从 0 长到自然高度：组间距就是这么"撑开"的
            .height(HEADER_HEIGHT * enter)
            .clipToBounds(),
        contentAlignment = Alignment.BottomStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = 1f / safe
                    scaleY = 1f / safe
                    alpha = enter
                    // 锚在左侧居中：字变"大"时向右长，不会把左边距顶歪
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                // 网格左右已直接贴边铺满，此处直接用 pageMargin（16dp）与顶栏返回图标对齐
                .padding(start = AppSize.pageMargin, end = AppSize.pageMargin, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                groupTitle(key),
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = AppColor.colors.text1
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "$count 张",
                style = AppTnum.secondary,
                color = AppColor.colors.text3
            )
        }
    }
}

private fun groupTitle(key: String): String {
    if (key == "未知时间") return key
    val parts = key.split("-")
    // 年 / 月 / 日三种粒度
    if (parts.size == 1) return parts[0].toIntOrNull()?.let { "${it}年" } ?: key
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull() ?: return key
        val m = parts[1].toIntOrNull() ?: return key
        val d = parts[2].toIntOrNull() ?: return key
        // 今年的日期省掉年份：翻相册绝大多数时候就在今年，写上年份只是重复噪声
        return if (y == java.time.LocalDate.now().year) "${m}月${d}日" else "${y}年${m}月${d}日"
    }
    if (parts.size != 2) return key
    val y = parts[0].toIntOrNull() ?: return key
    val m = parts[1].toIntOrNull() ?: return key
    return "${y}年${m}月"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoCell(
    item: PhotoItem,
    /** 这一档的缩略图像素（由列数决定，见 [thumbPx]） */
    thumbPx: Int,
    modifier: Modifier = Modifier,
    selectionMode: Boolean,
    /** 格子太小（16 列）时不画右上角标签 */
    showTags: Boolean = true,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit
) {
    val bmp = rememberImage(item.path, thumbPx)
    val imgVer = ImageLoader.versionOf(item.path)
    // 详情页保存旋转后（EXIF 写入或本机兜底）依赖 imgVer 立即更新缩略图方向
    val ctx = LocalContext.current
    val rotation = remember(item.path, imgVer) { PhotoRotation.of(ctx, item.path) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            // 缩略图不做圆角：照片本身就该是方的，圆角会在密排时切掉四个角
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    // 方块裁剪后再旋转，四周仍是方的，不用额外补缩放
                    .graphicsLayer { rotationZ = rotation.toFloat() }
            )
        }

        // 视频：左下角直接放矢量播放角标 + 时长（无背景色，带柔和阴影防白底看不清）
        if (item.isVideo && showTags) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 4.dp, bottom = 4.dp)
            ) {
                Box(Modifier.size(14.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_badge_video),
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier.fillMaxSize().offset(y = 0.6.dp)
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_badge_video),
                        contentDescription = "视频",
                        tint = Color.White.copy(alpha = 0.96f),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (item.durationMs > 0) {
                    Text(
                        formatDuration(item.durationMs),
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        style = AppTnum.micro.copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.55f),
                                offset = Offset(0f, 1f),
                                blurRadius = 3f
                            )
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        // 动态照片：左下角直接放矢量动态角标（无背景色，带柔和阴影）
        if (!item.isVideo && item.isMotionPhoto && showTags) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 4.dp, bottom = 4.dp)
                    .size(15.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_badge_motion),
                    contentDescription = null,
                    tint = Color.Black.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxSize().offset(y = 0.6.dp)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_badge_motion),
                    contentDescription = "动态照片",
                    tint = Color.White.copy(alpha = 0.96f),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 右上角 GPS 矢量角标（弱化辅助标识：尺寸略小、透明度更柔和，不喧宾夺主）
        if (item.hasGps && !selectionMode && showTags) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(12.5.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_badge_gps),
                    contentDescription = null,
                    tint = Color.Black.copy(alpha = 0.24f),
                    modifier = Modifier.fillMaxSize().offset(y = 0.5.dp)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_badge_gps),
                    contentDescription = "含位置信息",
                    tint = Color.White.copy(alpha = 0.68f),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (selectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) AppColor.colors.primary else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, if (selected) AppColor.colors.primary else Color.White.copy(alpha = 0.9f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            if (selected) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(AppColor.colors.primary.copy(alpha = 0.16f))
                )
            }
        }
    }
}

/** 网格为空时的提示 */
@Composable
fun GridPlaceholder(title: String, detail: String) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Text(
            detail,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3,
            modifier = Modifier.padding(top = 6.dp, start = 24.dp, end = 24.dp)
        )
    }
}
