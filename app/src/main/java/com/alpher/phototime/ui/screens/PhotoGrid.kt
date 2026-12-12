package com.alpher.phototime.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alpher.phototime.R
import com.alpher.phototime.file.formatDuration
import com.alpher.phototime.location.GeoCoder
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.PhotoRotation
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.SortKey
import com.alpher.phototime.model.groupModeOf
import com.alpher.phototime.ui.components.DualLayerPinchController
import com.alpher.phototime.ui.components.DualLayerPinchHost
import com.alpher.phototime.ui.components.GalleryFastScroller
import com.alpher.phototime.ui.components.GalleryThumbConfig
import com.alpher.phototime.ui.components.animateZoomToTier
import com.alpher.phototime.ui.components.buildFastScrollYearAnchors
import com.alpher.phototime.ui.components.computeTierAnchorScrollTarget
import com.alpher.phototime.ui.components.estimateCellCenterX
import com.alpher.phototime.ui.components.formatSelectionBadgeOrder
import com.alpher.phototime.ui.components.formatTierGroupHeaderTitle
import com.alpher.phototime.ui.components.progressiveHeaderMotion
import com.alpher.phototime.ui.components.rememberDualLayerPinchController
import com.alpher.phototime.ui.components.rememberIsFastScrolling
import com.alpher.phototime.ui.components.rememberPhotoFastScrollBubbleProvider
import com.alpher.phototime.ui.components.tierGapFor
import com.alpher.phototime.ui.components.tierHeaderHeightFor
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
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
 * 勾选集合的包装（同样是稳定类型），附带可选的顺序编号表。
 *
 * 由 AppScreen 用 `remember(selectionState)` 生成：选中项及顺序没变时实例不变，
 * 变了一定是新实例，网格该刷新的时候不会漏。
 */
@Immutable
class SelectedPaths(
    val orderedPaths: List<String> = emptyList(),
    val showOrderNumbers: Boolean = false
) {
    val paths: Set<String> = if (orderedPaths.isEmpty()) emptySet() else LinkedHashSet(orderedPaths)

    private val orderMap: Map<String, Int> = if (!showOrderNumbers || orderedPaths.isEmpty()) {
        emptyMap()
    } else {
        HashMap<String, Int>(orderedPaths.size * 2).apply {
            orderedPaths.forEachIndexed { idx, p -> put(p, idx + 1) }
        }
    }

    constructor(paths: Set<String>) : this(paths.toList(), showOrderNumbers = false)

    operator fun contains(path: String): Boolean = path in paths

    fun orderOf(path: String): Int? = orderMap[path]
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
    /** 滑动多选 / 批量更新勾选路径；second 为 true 时同步进入多选模式 */
    var onBatchSelect: ((Set<String>, Boolean) -> Unit)? = null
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
    /** 排序规则，用于双指缩放预构建目标列数覆盖层时保持一致的年/月/日分组 */
    sortKey: SortKey = SortKey.SHOT,
    /** 是否按时间顺序展示年份刻度（按名称/大小排序时关闭年份锚点） */
    showYearTicks: Boolean = true,
    /**
     * 底部额外留白：手势条高度 + 浮在网格上的底栏高度。
     *
     * 网格本身要一直画到屏幕最底下（否则手势条后面就是一条空背景，
     * 看起来像导航栏没沉浸），但最后一行得能滚到浮层上面去，
     * 所以只靠 contentPadding 让位，而不是把整个视口缩小。
     */
    bottomInset: Dp = 0.dp
) {
    val density = LocalDensity.current
    val ctx = LocalContext.current
    val columnsCb = rememberUpdatedState(actions.onColumns)
    val selectedSetNow = rememberUpdatedState(selectedPaths.paths)
    val batchSelectCb = rememberUpdatedState(actions.onBatchSelect)

    var gridWidth by remember { mutableIntStateOf(0) }
    val thumbConfig = remember(gridWidth, ctx) {
        val w = if (gridWidth > 0) gridWidth else ctx.resources.displayMetrics.widthPixels
        GalleryThumbConfig.forScreenWidth(w)
    }
    var isDraggingFastScroller by remember { mutableStateOf(false) }
    val isFastScrolling = rememberIsFastScrolling(
        gridState = state,
        isDraggingFastScroller = isDraggingFastScroller,
        columns = columns
    )
    val scope = rememberCoroutineScope()
    val controller = rememberDualLayerPinchController()
    var suppressItemAnim by remember { mutableStateOf(false) }
    LaunchedEffect(columns) {
        suppressItemAnim = true
        delay(200)
        suppressItemAnim = false
    }
    val hasHeaders = remember(groups) { groups.items.any { it.first.isNotEmpty() } }
    val allOrderedItems = remember(groups) { groups.items.flatMap { it.second } }

    val entries = remember(groups) { buildGridEntries(groups.items) }
    val overlayEntriesCache = remember(groups, sortKey) { HashMap<Int, List<GridEntry>>(4) }
    fun entriesForTier(targetCols: Int): List<GridEntry> {
        if (targetCols == columns) return entries
        return overlayEntriesCache.getOrPut(targetCols) {
            if (!hasHeaders) entries
            else {
                val mode = groupModeOf(targetCols)
                val grouped = LinkedHashMap<String, MutableList<PhotoItem>>()
                for (p in allOrderedItems) {
                    grouped.getOrPut(sortKey.groupOf(p, mode)) { ArrayList() }.add(p)
                }
                buildGridEntries(grouped.entries.map { it.key to it.value })
            }
        }
    }

    val orderedKeys = remember(entries) {
        entries.mapNotNull { (it as? GridEntry.Cell)?.item?.path }
    }
    val entriesNow by rememberUpdatedState(entries)
    val yearAnchors = remember(entries, showYearTicks) {
        if (!showYearTicks) emptyList()
        else buildFastScrollYearAnchors(entries) { entry ->
            (entry as? GridEntry.Cell)?.item?.displayTime?.year
        }
    }
    val bubbleProvider = rememberPhotoFastScrollBubbleProvider { idx ->
        when (val e = entriesNow.getOrNull(idx)) {
            is GridEntry.Cell -> e.item
            is GridEntry.Header -> (entriesNow.getOrNull(idx + 1) as? GridEntry.Cell)?.item
            null -> null
        }
    }

    // 5/8 列共用 alignTo16(W/5) 清晰档，16 列使用 alignTo16(W/16) 微缩档；快滑期间暂停后台预取避免雪崩
    val thumbPx = thumbConfig.decodePxFor(columns)
    LaunchedEffect(state, thumbPx, entries, isFastScrolling) {
        if (isFastScrolling || entries.isEmpty()) return@LaunchedEffect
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

    val bottomInsetPx = with(density) { bottomInset.toPx() }
    DualLayerPinchHost(
        controller = controller,
        columns = columns,
        primaryState = state,
        primaryEntries = entries,
        entryKeyOf = { it.key },
        isHeaderOf = { it is GridEntry.Header },
        overlayEntriesForCols = ::entriesForTier,
        onColumnsChanged = { nextCols -> columnsCb.value?.invoke(nextCols) },
        onZoomingChanged = {},
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { gridWidth = it.width },
        pinchEnabled = actions.onColumns != null,
        renderGrid = { cols, gridState, layerEntries, layerModifier, isOverlay ->
            val layerGap = tierGapFor(cols)
            val layerThumbPx = thumbConfig.decodePxFor(cols)
            val isCompactYearTier = cols >= TINY_COLUMNS
            val gridMod = if (isOverlay || actions.onBatchSelect == null) {
                layerModifier
            } else {
                layerModifier.dragSelectGesture(
                    state = gridState,
                    orderedKeys = orderedKeys,
                    selectedKeys = selectedSetNow.value,
                    selectionMode = selectionMode,
                    edgeScrollBottomInsetPx = bottomInsetPx,
                    onSelectionChange = { next, enter ->
                        batchSelectCb.value?.invoke(next, enter)
                    }
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                state = gridState,
                userScrollEnabled = !isOverlay && controller.session == null,
                modifier = gridMod,
                contentPadding = PaddingValues(bottom = 12.dp + bottomInset),
                horizontalArrangement = Arrangement.spacedBy(layerGap),
                verticalArrangement = Arrangement.spacedBy(layerGap)
            ) {
                items(
                    items = layerEntries,
                    key = { it.key },
                    span = { e -> if (e is GridEntry.Cell) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
                    contentType = { e -> if (e is GridEntry.Header) "header_$cols" else "photo_$cols" }
                ) { e ->
                    when (e) {
                        is GridEntry.Header -> GroupHeader(
                            key = e.groupKey,
                            firstGeo = e.firstGeo,
                            cols = cols,
                            controller = controller
                        )

                        is GridEntry.Cell -> {
                            if (isCompactYearTier && !selectionMode) {
                                // 16 列年份色彩瀑布：极简叶子节点（仅读内存缓存时顺滑跳过磁盘解码），点击平滑缩放回 5 列
                                val bmp = rememberImage(e.item.path, layerThumbPx, allowLoad = !isFastScrolling)
                                val imgVer = ImageLoader.versionOf(e.item.path)
                                val rotation = remember(e.item.path, imgVer) { PhotoRotation.of(ctx, e.item.path) }
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .then(
                                            if (isOverlay || actions.onColumns == null) Modifier
                                            else Modifier.clickable {
                                                val info = gridState.layoutInfo
                                                val vw = info.viewportSize.width.toFloat().coerceAtLeast(1f)
                                                val vh = info.viewportSize.height.toFloat().coerceAtLeast(1f)
                                                val itemInfo = info.visibleItemsInfo.firstOrNull { it.key == e.key }
                                                val cx = if (itemInfo != null) {
                                                    itemInfo.offset.x + itemInfo.size.width * 0.5f
                                                } else vw * 0.5f
                                                val cy = if (itemInfo != null) {
                                                    itemInfo.offset.y + itemInfo.size.height * 0.5f
                                                } else vh * 0.5f
                                                val targetEntries = entriesForTier(MIN_COLUMNS)
                                                val targetIdx = targetEntries.indexOfFirst {
                                                    it is GridEntry.Cell && it.key == e.key
                                                }
                                                val gap5Px = with(density) { tierGapFor(MIN_COLUMNS).toPx() }
                                                val header5Px = with(density) { tierHeaderHeightFor(MIN_COLUMNS).toPx() }
                                                val targetFlags = if (targetIdx >= 0 && gridWidth > 0) {
                                                    targetEntries.map { it is GridEntry.Header }
                                                } else emptyList()
                                                val cell5W = if (gridWidth > 0) {
                                                    (gridWidth - gap5Px * (MIN_COLUMNS - 1)).coerceAtLeast(1f) / MIN_COLUMNS.toFloat()
                                                } else 0f
                                                val targetScroll = if (targetIdx >= 0 && cell5W > 0f) {
                                                    computeTierAnchorScrollTarget(
                                                        isHeaderFlags = targetFlags,
                                                        anchorIndex = targetIdx,
                                                        columns = MIN_COLUMNS,
                                                        anchorCenterY = cy,
                                                        cellHeightPx = cell5W,
                                                        headerHeightPx = header5Px,
                                                        gapPx = gap5Px
                                                    )
                                                } else null
                                                val targetCx = if (targetIdx >= 0 && gridWidth > 0) {
                                                    estimateCellCenterX(
                                                        isHeaderFlags = targetFlags,
                                                        entryIndex = targetIdx,
                                                        columns = MIN_COLUMNS,
                                                        viewportWidth = gridWidth.toFloat(),
                                                        gapPx = gap5Px
                                                    )
                                                } else vw * 0.5f
                                                controller.animateZoomToTier(
                                                    curCols = cols,
                                                    targetCols = MIN_COLUMNS,
                                                    anchorKey = e.key,
                                                    anchorCenterX = cx,
                                                    anchorCenterY = cy,
                                                    targetCenterX = targetCx,
                                                    scope = scope,
                                                    onColumnsChanged = { nextCols -> columnsCb.value?.invoke(nextCols) },
                                                    onZoomingChanged = {},
                                                    initialScrollIndex = targetScroll?.index ?: 0,
                                                    initialScrollOffset = targetScroll?.offsetPx ?: 0
                                                )
                                            }
                                        )
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = e.item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { rotationZ = rotation.toFloat() }
                                        )
                                    }
                                }
                            } else {
                                val cellMod = if (isCompactYearTier || isOverlay ||
                                    controller.session != null || controller.pendingCommit != null || suppressItemAnim
                                ) {
                                    Modifier
                                } else {
                                    Modifier.animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = null,
                                        placementSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                                    )
                                }
                                MediaGridTile(
                                    path = e.item.path,
                                    contentDescription = e.item.name,
                                    thumbPx = layerThumbPx,
                                    modifier = cellMod,
                                    allowLoad = !isFastScrolling,
                                    isVideo = e.item.isVideo,
                                    durationMs = e.item.durationMs,
                                    isMotionPhoto = e.item.isMotionPhoto,
                                    isAnimated = e.item.isAnimated,
                                    hasGps = e.item.hasGps,
                                    showTags = cols < MAX_COLUMNS,
                                    selectionMode = selectionMode,
                                    selected = e.item.path in selectedPaths,
                                    selectedOrder = selectedPaths.orderOf(e.item.path),
                                    onClick = {
                                        if (!isOverlay) {
                                            if (selectionMode) actions.onToggle(e.item)
                                            else actions.onOpen(e.item)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        foregroundOverlay = { isZooming ->
            AnimatedVisibility(
                visible = !isZooming && entries.isNotEmpty(),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(100))
            ) {
                GalleryFastScroller(
                    gridState = state,
                    totalItemCount = entries.size,
                    yearAnchors = yearAnchors,
                    bubbleInfoProvider = bubbleProvider,
                    showYearTicks = showYearTicks && yearAnchors.isNotEmpty(),
                    onDraggingChanged = { isDraggingFastScroller = it },
                    modifier = Modifier.padding(bottom = bottomInset)
                )
            }
        }
    )
}

internal fun buildGridEntries(groupedItems: List<Pair<String, List<PhotoItem>>>): List<GridEntry> =
    buildList {
        val seenHeaders = HashSet<String>(groupedItems.size * 2)
        val seenPaths = HashSet<String>()
        groupedItems.forEach { (key, list) ->
            val uniqueCells = list.filter { seenPaths.add(it.path) }
            if (uniqueCells.isEmpty()) return@forEach
            if (key.isNotEmpty() && seenHeaders.add(key)) {
                val firstGeo = uniqueCells.firstNotNullOfOrNull { item ->
                    val lat = item.params.lat
                    val lon = item.params.lon
                    if (lat != null && lon != null) GeoPoint(lat, lon).takeIf { it.isValid } else null
                }
                add(GridEntry.Header(key, uniqueCells.size, firstGeo))
            }
            uniqueCells.forEach { p -> add(GridEntry.Cell(p)) }
        }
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

internal const val PINCH_DENSE_THRESHOLD = 0.78f
internal const val PINCH_SPARSE_THRESHOLD = 1.28f

internal data class PinchStepResult(
    val nextCols: Int,
    val nextScale: Float,
    val switched: Boolean
)

/**
 * 计算单帧双指缩放的列数切换与连续视觉缩放比例。
 *
 * - 一次手势最多只切换 1 档（由 [steppedThisGesture] 锁定）；
 * - 切档瞬间按新旧格子边长比算出衔接缩放（bridgeScale），避免画面突然弹回 1.0 倍；
 * - 切档后仍保留温和的橡皮筋跟手区间，直到抬手回弹。
 */
internal fun computePinchStep(
    currentCols: Int,
    currentScale: Float,
    dz: Float,
    steppedThisGesture: Boolean,
    gridWidth: Int,
    gapPx: Int
): PinchStepResult {
    val safeDz = if (dz.isFinite() && dz > 0f) dz else 1f
    val gs = (currentScale * safeDz).coerceIn(0.35f, 3.0f)
    val curCell = cellWidthPx(currentCols, gridWidth, gapPx)

    if (!steppedThisGesture && currentCols > 0) {
        val denser = denserOf(currentCols)
        val sparser = sparserOf(currentCols)
        if (denser != currentCols && gs <= PINCH_DENSE_THRESHOLD) {
            val nextCell = cellWidthPx(denser, gridWidth, gapPx)
            val bridge = if (curCell > 0f && nextCell > 0f) {
                (gs * curCell / nextCell).coerceIn(0.6f, 1.65f)
            } else 1f
            return PinchStepResult(nextCols = denser, nextScale = bridge, switched = true)
        }
        if (sparser != currentCols && gs >= PINCH_SPARSE_THRESHOLD) {
            val nextCell = cellWidthPx(sparser, gridWidth, gapPx)
            val bridge = if (curCell > 0f && nextCell > 0f) {
                (gs * curCell / nextCell).coerceIn(0.6f, 1.65f)
            } else 1f
            return PinchStepResult(nextCols = sparser, nextScale = bridge, switched = true)
        }
    }

    val bounded = when {
        steppedThisGesture -> gs.coerceIn(0.86f, 1.38f)
        currentCols <= MIN_COLUMNS -> gs.coerceIn(0.68f, 1.08f)
        currentCols >= TINY_COLUMNS -> gs.coerceIn(0.92f, 1.36f)
        else -> gs.coerceIn(0.70f, 1.36f)
    }
    return PinchStepResult(nextCols = currentCols, nextScale = bounded, switched = false)
}

internal data class ScrollTarget(val index: Int, val offsetPx: Int)

/**
 * 计算换列后的精确滚动位置，使 [anchorIndex] 所在行尽量落在视口纵坐标 [anchorCenterY] 附近。
 * 会真实计入上方每个分组表头行与媒体行高度，消除线形近似带来的跳行。
 */
internal fun computeAnchorScrollTarget(
    isHeaderFlags: List<Boolean>,
    anchorIndex: Int,
    columns: Int,
    anchorCenterY: Float,
    cellHeightPx: Float,
    headerHeightPx: Float,
    gapPx: Float
): ScrollTarget {
    if (isHeaderFlags.isEmpty() || anchorIndex !in isHeaderFlags.indices || columns <= 0 || cellHeightPx <= 0f) {
        return ScrollTarget(0, 0)
    }
    data class VisualRow(val startIdx: Int, val endIdx: Int, val heightPx: Float)
    val rows = ArrayList<VisualRow>()
    var i = 0
    while (i < isHeaderFlags.size) {
        if (isHeaderFlags[i]) {
            rows.add(VisualRow(i, i, headerHeightPx + gapPx))
            i++
        } else {
            val start = i
            var count = 0
            while (i < isHeaderFlags.size && !isHeaderFlags[i] && count < columns) {
                i++
                count++
            }
            rows.add(VisualRow(start, i - 1, cellHeightPx + gapPx))
        }
    }
    val anchorRowIdx = rows.indexOfFirst { anchorIndex in it.startIdx..it.endIdx }.coerceAtLeast(0)
    val targetAnchorTop = anchorCenterY - cellHeightPx * 0.5f
    if (targetAnchorTop <= 0f) {
        return ScrollTarget(rows[anchorRowIdx].startIdx, (-targetAnchorTop).roundToInt().coerceAtLeast(0))
    }
    var acc = 0f
    for (r in anchorRowIdx - 1 downTo 0) {
        val h = rows[r].heightPx
        if (acc + h >= targetAnchorTop) {
            val offset = (acc + h - targetAnchorTop).roundToInt().coerceAtLeast(0)
            return ScrollTarget(rows[r].startIdx, offset)
        }
        acc += h
    }
    return ScrollTarget(0, 0)
}

/**
 * 计算滑动多选的连续区间结果：保持起手快照 [baseSelection] 为基准，
 * 从 [anchorIndex] 向 [currentIndex] 方向依次应用 [selectTarget]（保留手指扫过的先后顺序）。
 * 来回回扫时，退出区间的格子会自动还原为起手前的勾选状态。
 */
internal fun computeDragSelectionRange(
    orderedKeys: List<String>,
    baseSelection: Set<String>,
    anchorIndex: Int,
    currentIndex: Int,
    selectTarget: Boolean
): Set<String> {
    if (orderedKeys.isEmpty() || anchorIndex !in orderedKeys.indices || currentIndex !in orderedKeys.indices) {
        return baseSelection
    }
    val out = LinkedHashSet(baseSelection)
    val step = if (currentIndex >= anchorIndex) 1 else -1
    var i = anchorIndex
    while (true) {
        val k = orderedKeys[i]
        if (selectTarget) out.add(k) else out.remove(k)
        if (i == currentIndex) break
        i += step
    }
    return out
}

private class DragAutoScrollState {
    var active by mutableStateOf(false)
    var pointerX by mutableFloatStateOf(0f)
    var pointerY by mutableFloatStateOf(0f)
    var anchorIdx by mutableIntStateOf(-1)
    var lastIdx by mutableIntStateOf(-1)
    var baseSelection: Set<String> = emptySet()
    var selectTarget: Boolean = true
}

/**
 * 网格滑动多选：
 * - 普通模式下「长按不松并滑动」自动进入多选并连续圈选；
 * - 多选模式下支持「长按后滑动」或「直接横向滑动」连续勾选/反选；
 * - 接近顶部/底部边缘时自动平滑滚屏，出现第二指（双指缩放）立即让位。
 */
@Composable
internal fun Modifier.dragSelectGesture(
    state: LazyGridState,
    orderedKeys: List<String>,
    selectedKeys: Set<String>,
    selectionMode: Boolean,
    edgeScrollBottomInsetPx: Float = 0f,
    onSelectionChange: (nextSelected: Set<String>, enterSelectionMode: Boolean) -> Unit
): Modifier {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val orderedKeysNow by rememberUpdatedState(orderedKeys)
    val indexByKeyNow by rememberUpdatedState(
        remember(orderedKeys) {
            HashMap<String, Int>(orderedKeys.size).apply {
                orderedKeys.forEachIndexed { idx, k -> put(k, idx) }
            }
        }
    )
    val selectedKeysNow by rememberUpdatedState(selectedKeys)
    val selectionModeNow by rememberUpdatedState(selectionMode)
    val onSelectionChangeNow by rememberUpdatedState(onSelectionChange)
    val dragState = remember { DragAutoScrollState() }
    val edgeZonePx = with(density) { 64.dp.toPx() }
    val maxScrollPerFramePx = with(density) { 18.dp.toPx() }

    fun findHitCellIndex(px: Float, py: Float): Int {
        val info = state.layoutInfo
        val idxMap = indexByKeyNow
        if (info.visibleItemsInfo.isEmpty() || idxMap.isEmpty()) return -1
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        for (item in info.visibleItemsInfo) {
            val k = item.key as? String ?: continue
            val itemIdx = idxMap[k] ?: continue
            val left = item.offset.x.toFloat()
            val top = item.offset.y.toFloat()
            val right = left + item.size.width
            val bottom = top + item.size.height
            val dx = when {
                px < left -> left - px
                px > right -> px - right
                else -> 0f
            }
            val dy = when {
                py < top -> top - py
                py > bottom -> py - bottom
                else -> 0f
            }
            if (dx == 0f && dy == 0f) return itemIdx
            val dist = hypot(dx, dy)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = itemIdx
            }
        }
        return bestIdx
    }

    LaunchedEffect(dragState.active) {
        if (!dragState.active) return@LaunchedEffect
        while (isActive && dragState.active) {
            withFrameNanos { }
            val vh = (state.layoutInfo.viewportSize.height - edgeScrollBottomInsetPx).coerceAtLeast(1f)
            val py = dragState.pointerY
            val speed = when {
                py < edgeZonePx -> -((edgeZonePx - py) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                py > vh - edgeZonePx -> ((py - (vh - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                else -> 0f
            }
            if (speed != 0f) {
                state.scrollBy(speed)
                val hit = findHitCellIndex(dragState.pointerX, dragState.pointerY)
                if (hit >= 0 && hit != dragState.lastIdx && dragState.anchorIdx >= 0) {
                    dragState.lastIdx = hit
                    val next = computeDragSelectionRange(
                        orderedKeys = orderedKeysNow,
                        baseSelection = dragState.baseSelection,
                        anchorIndex = dragState.anchorIdx,
                        currentIndex = hit,
                        selectTarget = dragState.selectTarget
                    )
                    onSelectionChangeNow(next, true)
                }
            }
        }
    }

    return pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val downPos = down.position
            val downId = down.id
            val slop = viewConfiguration.touchSlop
            val longPressTimeout = viewConfiguration.longPressTimeoutMillis
            var activated = false
            var aborted = false

            fun engageAt(pos: Offset) {
                val hit = findHitCellIndex(pos.x, pos.y)
                if (hit < 0 || hit !in orderedKeysNow.indices) {
                    aborted = true
                    return
                }
                val base = selectedKeysNow
                val key = orderedKeysNow[hit]
                val target = if (selectionModeNow) key !in base else true
                dragState.anchorIdx = hit
                dragState.lastIdx = hit
                dragState.baseSelection = base
                dragState.selectTarget = target
                dragState.pointerX = pos.x
                dragState.pointerY = pos.y
                dragState.active = true
                activated = true
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val next = computeDragSelectionRange(orderedKeysNow, base, hit, hit, target)
                onSelectionChangeNow(next, true)
            }

            // 等待触发：普通模式等待长按阈值，多选模式下直接横向滑动也可立即进入圈选
            while (!activated && !aborted) {
                val timedOut = withTimeoutOrNull(longPressTimeout) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) {
                            aborted = true
                            return@withTimeoutOrNull false
                        }
                        val change = event.changes.firstOrNull { it.id == downId }
                        if (change == null || !change.pressed) {
                            aborted = true
                            return@withTimeoutOrNull false
                        }
                        val delta = change.position - downPos
                        if (delta.getDistance() > slop) {
                            if (selectionModeNow && abs(delta.x) > abs(delta.y) * 1.25f) {
                                engageAt(downPos)
                                if (activated) {
                                    dragState.pointerX = change.position.x
                                    dragState.pointerY = change.position.y
                                    val hit = findHitCellIndex(change.position.x, change.position.y)
                                    if (hit >= 0 && hit != dragState.lastIdx) {
                                        dragState.lastIdx = hit
                                        val next = computeDragSelectionRange(
                                            orderedKeysNow,
                                            dragState.baseSelection,
                                            dragState.anchorIdx,
                                            hit,
                                            dragState.selectTarget
                                        )
                                        onSelectionChangeNow(next, true)
                                    }
                                    change.consume()
                                }
                                return@withTimeoutOrNull false
                            } else {
                                aborted = true
                                return@withTimeoutOrNull false
                            }
                        }
                    }
                }
                if (timedOut == null && !aborted && !activated) {
                    engageAt(downPos)
                }
            }

            if (activated) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } >= 2) break
                    val change = event.changes.firstOrNull { it.id == downId } ?: break
                    change.consume()
                    if (!change.pressed) break
                    dragState.pointerX = change.position.x
                    dragState.pointerY = change.position.y
                    val hit = findHitCellIndex(change.position.x, change.position.y)
                    if (hit >= 0 && hit != dragState.lastIdx) {
                        dragState.lastIdx = hit
                        val next = computeDragSelectionRange(
                            orderedKeys = orderedKeysNow,
                            baseSelection = dragState.baseSelection,
                            anchorIndex = dragState.anchorIdx,
                            currentIndex = hit,
                            selectTarget = dragState.selectTarget
                        )
                        onSelectionChangeNow(next, true)
                    }
                }
            }
            dragState.active = false
            dragState.anchorIdx = -1
            dragState.lastIdx = -1
            dragState.baseSelection = emptySet()
        }
    }
}

/** 把任意列数吸到最近的合法档位（对外部传进来的值兜底用） */
internal fun normalizeColumns(n: Int): Int =
    COLUMN_LADDER.minByOrNull { kotlin.math.abs(it - n) } ?: MIN_COLUMNS

/**
 * 网格里的两类条目：分组标题 / 媒体格子。
 */
internal sealed class GridEntry {
    abstract val key: String
    abstract val type: String

    data class Header(
        val groupKey: String,
        val count: Int,
        val firstGeo: GeoPoint? = null
    ) : GridEntry() {
        override val key get() = "header-$groupKey"
        override val type get() = "header"
    }

    data class Cell(val item: PhotoItem) : GridEntry() {
        override val key get() = item.path
        override val type get() = "cell"
    }
}

@Composable
private fun GroupHeader(
    key: String,
    firstGeo: GeoPoint?,
    cols: Int,
    controller: DualLayerPinchController,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val cachedLoc = remember(key, firstGeo, cols) {
        if (cols < MAX_COLUMNS && firstGeo != null) GeoCoder.peek(ctx, firstGeo) else null
    }
    var resolvedLoc by remember(key, firstGeo, cols) { mutableStateOf(cachedLoc) }
    LaunchedEffect(key, firstGeo, cols) {
        if (cols < MAX_COLUMNS && firstGeo != null && resolvedLoc == null) {
            resolvedLoc = GeoCoder.resolve(ctx, firstGeo)
        }
    }
    val title = remember(key, resolvedLoc, cols) {
        val areaOnly = if (cols < MAX_COLUMNS) GeoCoder.formatAreaOnly(resolvedLoc) else null
        formatTierGroupHeaderTitle(key, areaOnly)
    }
    val headerHeight = tierHeaderHeightFor(cols)
    val isYearHeader = cols >= TINY_COLUMNS
    val isMonthHeader = cols in MAX_COLUMNS until TINY_COLUMNS
    Box(
        modifier = modifier
            .fillMaxWidth()
            .progressiveHeaderMotion {
                controller.headerTransitionFor(cols).heightFraction
            }
            .height(headerHeight)
            .padding(
                start = AppSize.pageMargin,
                end = AppSize.pageMargin,
                bottom = if (isYearHeader) 4.dp else 6.dp
            ),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            style = AppTnum.style,
            color = AppColor.colors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
                alpha = controller.headerTransitionFor(cols).textAlpha
            }
        )
    }
}

@Composable
internal fun MediaGridTile(
    path: String,
    contentDescription: String?,
    thumbPx: Int,
    modifier: Modifier = Modifier,
    allowLoad: Boolean = true,
    isVideo: Boolean = false,
    durationMs: Long = 0L,
    isMotionPhoto: Boolean = false,
    isAnimated: Boolean = false,
    hasGps: Boolean = false,
    showTags: Boolean = true,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    selectedOrder: Int? = null,
    onClick: () -> Unit
) {
    val bmp = rememberImage(path, thumbPx, allowLoad = allowLoad)
    val imgVer = ImageLoader.versionOf(path)
    // 详情页保存旋转后（EXIF 写入或本机兜底）依赖 imgVer 立即更新缩略图方向
    val ctx = LocalContext.current
    val rotation = remember(path, imgVer) { PhotoRotation.of(ctx, path) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            // 缩略图不做圆角：照片本身就该是方的，圆角会在密排时切掉四个角
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    // 方块裁剪后再旋转，四周仍是方的，不用额外补缩放
                    .graphicsLayer { rotationZ = rotation.toFloat() }
            )
        }

        // 视频：左下角直接放矢量播放角标 + 时长（无背景色，带柔和阴影防白底看不清）
        if (isVideo && showTags) {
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
                if (durationMs > 0) {
                    Text(
                        formatDuration(durationMs),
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
        if (!isVideo && isMotionPhoto && showTags) {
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

        // 动图（GIF / 动态 WebP）：左下角放 GIF 矢量线框小图标（与实况图/视频角标同风格、视觉体量对齐）
        if (!isVideo && !isMotionPhoto && isAnimated && showTags) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 4.dp, bottom = 4.dp)
                    .size(width = 18.dp, height = 13.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_badge_gif),
                    contentDescription = null,
                    tint = Color.Black.copy(alpha = 0.42f),
                    modifier = Modifier.fillMaxSize().offset(y = 0.6.dp)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_badge_gif),
                    contentDescription = "GIF 动图",
                    tint = Color.White.copy(alpha = 0.96f),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 右上角 GPS 矢量角标（弱化辅助标识：尺寸略小、透明度更柔和，不喧宾夺主）
        if (hasGps && !selectionMode && showTags) {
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
            val badgeText = if (selected && selectedOrder != null && selectedOrder > 0) {
                formatSelectionBadgeOrder(selectedOrder)
            } else null
            val multiDigit = badgeText != null && badgeText.length >= 2
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) AppColor.colors.primary else Color.Black.copy(alpha = 0.35f))
                    .border(1.5.dp, if (selected) AppColor.colors.primary else Color.White.copy(alpha = 0.9f), CircleShape)
                    .padding(horizontal = if (multiDigit) 5.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    if (badgeText != null) {
                        Text(
                            text = badgeText,
                            color = Color.White,
                            fontSize = if (badgeText.length == 1) 11.sp else 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    } else {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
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
