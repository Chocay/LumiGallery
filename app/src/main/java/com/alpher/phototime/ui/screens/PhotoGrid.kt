package com.alpher.phototime.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alpher.phototime.R
import com.alpher.phototime.file.formatDuration
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.PhotoRotation
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.ui.components.GalleryFastScroller
import com.alpher.phototime.ui.components.buildFastScrollYearAnchors
import com.alpher.phototime.ui.components.rememberPhotoFastScrollBubbleProvider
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
    val columnsCb = rememberUpdatedState(actions.onColumns)
    val columnsNow = rememberUpdatedState(columns)
    val selectedSetNow = rememberUpdatedState(selectedPaths.paths)
    val batchSelectCb = rememberUpdatedState(actions.onBatchSelect)

    // 手势期间的连续缩放（由 BridgeScale + rubber-band 保持跨档跟手）
    var pinchScale by remember { mutableFloatStateOf(1f) }
    var gestureCols by remember { mutableIntStateOf(0) }
    var gestureScale by remember { mutableFloatStateOf(1f) }
    var lastAcc by remember { mutableFloatStateOf(1f) }
    var steppedThisGesture by remember { mutableStateOf(false) }

    // 捏合中点（0–1 屏幕坐标比例），缩放与底片对齐共同使用
    var focusX by remember { mutableFloatStateOf(0.5f) }
    var focusY by remember { mutableFloatStateOf(0.5f) }

    var tierFading by remember { mutableStateOf(false) }
    val fade = remember { Animatable(1f) }
    var fadeReady by remember { mutableStateOf(false) }

    // 换档前记录的锚点与底片参数，由 LaunchedEffect(columns) 在新网格滚动到位后再交叉淡入
    var pendingAnchorPath by remember { mutableStateOf<String?>(null) }
    var pendingAnchorPy by remember { mutableFloatStateOf(0f) }
    var pendingSwitchScale by remember { mutableFloatStateOf(1f) }
    var pendingSwitchFx by remember { mutableFloatStateOf(0.5f) }
    var pendingSwitchFy by remember { mutableFloatStateOf(0.5f) }
    var frozen by remember { mutableStateOf<FrozenSpec?>(null) }
    var prevColumns by remember { mutableStateOf(columns) }
    var prevGroups by remember { mutableStateOf(groups) }
    var gridWidth by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val cellGap = gapFor(columns)
    val gapPx = with(density) { cellGap.roundToPx() }
    val headerPx = with(density) { HEADER_HEIGHT.toPx() }
    val thumbPx = remember(gridWidth, columns, gapPx) {
        val cell = if (gridWidth > 0)
            ((gridWidth - gapPx * (columns - 1)) / columns).coerceAtLeast(1)
        else ImageLoader.THUMB_PX
        ImageLoader.bucketFor(cell)
    }

    val entries = remember(groups) {
        buildList {
            groups.items.forEach { (key, list) ->
                if (key.isNotEmpty()) add(GridEntry.Header(key, list.size))
                list.forEach { p -> add(GridEntry.Cell(p)) }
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

    LaunchedEffect(columns) {
        if (!fadeReady) {
            fadeReady = true
            prevColumns = columns
            prevGroups = groups
            return@LaunchedEffect
        }
        val oldCols = prevColumns
        val oldCell = cellWidthPx(oldCols, gridWidth, with(density) { gapFor(oldCols).roundToPx() })
        val newCell = cellWidthPx(columns, gridWidth, gapPx)
        val cellRatio = if (oldCell > 0f && newCell > 0f) newCell / oldCell else 1f
        val switchScale = pendingSwitchScale
        frozen = FrozenSpec(
            columns = oldCols,
            groups = prevGroups,
            index = state.firstVisibleItemIndex,
            offset = state.firstVisibleItemScrollOffset,
            scale = switchScale,
            cellRatio = cellRatio,
            focusX = pendingSwitchFx,
            focusY = pendingSwitchFy
        )
        tierFading = true
        fade.snapTo(0f)
        // 等新列数与新分组先完成一次组合/测量，再按 header+行高精确对齐锚点位置
        withFrameNanos { }
        val anchorPath = pendingAnchorPath
        val anchorPy = pendingAnchorPy
        pendingAnchorPath = null
        val curEntries = entriesNow
        if (anchorPath != null && newCell > 0f) {
            val anchorIdx = curEntries.indexOfFirst { (it as? GridEntry.Cell)?.item?.path == anchorPath }
            if (anchorIdx >= 0) {
                val target = computeAnchorScrollTarget(
                    isHeaderFlags = curEntries.map { it !is GridEntry.Cell },
                    anchorIndex = anchorIdx,
                    columns = columns,
                    anchorCenterY = anchorPy,
                    cellHeightPx = newCell,
                    headerHeightPx = headerPx,
                    gapPx = gapPx.toFloat()
                )
                state.scrollToItem(target.index, target.offsetPx)
                val ahead = (target.index until (target.index + columns * 8).coerceAtMost(curEntries.size))
                    .mapNotNull { (curEntries[it] as? GridEntry.Cell)?.item?.path }
                if (ahead.isNotEmpty()) ImageLoader.prefetch(ahead, thumbPx)
            }
        }
        withFrameNanos { }
        fade.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        tierFading = false
        frozen = null
        prevColumns = columns
        prevGroups = groups
    }
    LaunchedEffect(groups) {
        if (!tierFading) prevGroups = groups
    }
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
     * 换一档并锁定底片与两指中点锚点，待新网格排版定位后再淡入，彻底消除闪动与跳行。
     */
    fun stepTo(target: Int, scaleAtSwitch: Float, fx: Float, fy: Float) {
        val info = state.layoutInfo
        val vw = info.viewportSize.width.toFloat()
        val vh = info.viewportSize.height.toFloat()
        val px = fx * vw
        val py = fy * vh
        val anchor = info.visibleItemsInfo.firstOrNull { i ->
            i.key is String && px >= i.offset.x && px <= i.offset.x + i.size.width &&
                py >= i.offset.y && py <= i.offset.y + i.size.height
        } ?: info.visibleItemsInfo.firstOrNull { i ->
            (i.key as? String)?.let { k -> orderedKeys.contains(k) } == true &&
                py >= i.offset.y && py <= i.offset.y + i.size.height
        }
        pendingAnchorPath = anchor?.key as? String
        pendingAnchorPy = if (vh > 0f) py else 0f
        pendingSwitchScale = scaleAtSwitch
        pendingSwitchFx = fx
        pendingSwitchFy = fy
        columnsCb.value?.invoke(target)
    }

    Box(Modifier.fillMaxSize()) {
        // 底片在下（背景铺底防网格缝隙透色，并随新网格保持同比例/原点变换）
        frozen?.let { spec ->
            key(spec.columns, spec.groups) {
                FrozenGrid(
                    spec = spec,
                    gridWidth = gridWidth,
                    gapPx = gapPx,
                    bottomInset = bottomInset,
                    liveScale = pinchScale * spec.cellRatio,
                    liveFocusX = focusX,
                    liveFocusY = focusY
                )
            }
        }

        val bottomInsetPx = with(density) { bottomInset.toPx() }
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
                    transformOrigin = TransformOrigin(focusX, focusY)
                }
                .then(
                    if (actions.onColumns == null) Modifier
                    else Modifier.pinchZoom(
                        onZoom = { acc, fx, fy ->
                            if (gestureCols <= 0) {
                                gestureCols = columnsNow.value
                                gestureScale = 1f
                                lastAcc = 1f
                                steppedThisGesture = false
                            }
                            if (focusX != fx) focusX = fx
                            if (focusY != fy) focusY = fy
                            val dz = if (lastAcc > 0f) acc / lastAcc else 1f
                            lastAcc = acc

                            val step = computePinchStep(
                                currentCols = gestureCols,
                                currentScale = gestureScale,
                                dz = dz,
                                steppedThisGesture = steppedThisGesture,
                                gridWidth = gridWidth,
                                gapPx = gapPx
                            )
                            if (step.switched) {
                                val switchOldScale = (gestureScale * dz).coerceIn(0.35f, 3.0f)
                                gestureCols = step.nextCols
                                steppedThisGesture = true
                                stepTo(step.nextCols, switchOldScale, fx, fy)
                            }
                            gestureScale = step.nextScale
                            if (pinchScale != step.nextScale) pinchScale = step.nextScale
                        },
                        onEnd = { _ ->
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
                )
                .then(
                    if (actions.onBatchSelect == null) Modifier
                    else Modifier.dragSelectGesture(
                        state = state,
                        orderedKeys = orderedKeys,
                        selectedKeys = selectedSetNow.value,
                        selectionMode = selectionMode,
                        edgeScrollBottomInsetPx = bottomInsetPx,
                        onSelectionChange = { next, enter ->
                            batchSelectCb.value?.invoke(next, enter)
                        }
                    )
                ),
            contentPadding = PaddingValues(bottom = 12.dp + bottomInset),
            horizontalArrangement = Arrangement.spacedBy(cellGap),
            verticalArrangement = Arrangement.spacedBy(cellGap)
        ) {
            items(
                items = entries,
                key = { it.key },
                span = { e -> if (e is GridEntry.Cell) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
                contentType = { it.type }
            ) { e ->
                when (e) {
                    is GridEntry.Header -> GroupHeader(
                        key = e.groupKey,
                        count = e.count,
                        scale = pinchScale,
                        modifier = Modifier
                    )

                    is GridEntry.Cell -> {
                        // 仅在 5/8 列且非换档交叉淡入期开启 item 位置变化动画，避免换列时残缺滑行
                        val cellMod = if (columns >= TINY_COLUMNS || tierFading) Modifier
                        else Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                        )
                        MediaGridTile(
                            path = e.item.path,
                            contentDescription = e.item.name,
                            thumbPx = thumbPx,
                            modifier = cellMod,
                            isVideo = e.item.isVideo,
                            durationMs = e.item.durationMs,
                            isMotionPhoto = e.item.isMotionPhoto,
                            hasGps = e.item.hasGps,
                            showTags = columns < MAX_COLUMNS,
                            selectionMode = selectionMode,
                            selected = e.item.path in selectedPaths,
                            onClick = {
                                when {
                                    selectionMode -> actions.onToggle(e.item)
                                    columns >= TINY_COLUMNS -> {
                                        val info = state.layoutInfo
                                        val itemInfo = info.visibleItemsInfo.firstOrNull { it.key == e.key }
                                        val py = if (itemInfo != null) {
                                            itemInfo.offset.y + itemInfo.size.height * 0.5f
                                        } else {
                                            info.viewportSize.height * 0.5f
                                        }
                                        val fx = if (info.viewportSize.width > 0 && itemInfo != null) {
                                            ((itemInfo.offset.x + itemInfo.size.width * 0.5f) / info.viewportSize.width).coerceIn(0f, 1f)
                                        } else 0.5f
                                        val fy = if (info.viewportSize.height > 0) {
                                            (py / info.viewportSize.height).coerceIn(0f, 1f)
                                        } else 0.5f
                                        stepTo(sparserOf(columns), 1f, fx, fy)
                                    }
                                    else -> actions.onOpen(e.item)
                                }
                            }
                        )
                    }
                }
            }
        }

        if (!tierFading && entries.isNotEmpty()) {
            GalleryFastScroller(
                gridState = state,
                totalItemCount = entries.size,
                yearAnchors = yearAnchors,
                bubbleInfoProvider = bubbleProvider,
                showYearTicks = showYearTicks && yearAnchors.isNotEmpty(),
                modifier = Modifier.padding(bottom = bottomInset)
            )
        }
    }
}

/**
 * 换档瞬间的「旧布局底片」。
 *
 * 与上层新网格保持同一比例（[liveScale]）与缩放原点（[liveFocusX], [liveFocusY]），
 * 确保即使手指还在持续捏合，底层旧图与上层新图也严格同速同步，绝不重影错位。
 */
private class FrozenSpec(
    val columns: Int,
    val groups: PhotoGroups,
    val index: Int,
    val offset: Int,
    val scale: Float,
    val cellRatio: Float,
    val focusX: Float,
    val focusY: Float
)

@Composable
private fun FrozenGrid(
    spec: FrozenSpec,
    gridWidth: Int,
    gapPx: Int,
    bottomInset: Dp,
    liveScale: Float,
    liveFocusX: Float,
    liveFocusY: Float
) {
    val cellPx = cellWidthPx(spec.columns, gridWidth, gapPx).toInt().coerceAtLeast(1)
    val thumbPx = ImageLoader.bucketFor(cellPx)
    val st = remember(spec) { LazyGridState(spec.index, spec.offset) }
    val gap = gapFor(spec.columns)
    val ctx = LocalContext.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(spec.columns),
        state = st,
        userScrollEnabled = false,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .graphicsLayer {
                scaleX = liveScale
                scaleY = liveScale
                transformOrigin = TransformOrigin(liveFocusX, liveFocusY)
            },
        contentPadding = PaddingValues(bottom = 12.dp + bottomInset),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        spec.groups.items.forEach { (key, list) ->
            if (key.isNotEmpty()) {
                item(
                    key = "h:$key",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "h"
                ) {
                    GroupHeaderRow(
                        title = groupTitle(key),
                        count = list.size,
                        scale = liveScale
                    )
                }
            }
            items(list, key = { "c:${it.path}" }, contentType = { "c" }) { p ->
                val bmp = rememberImage(p.path, thumbPx)
                val imgVer = ImageLoader.versionOf(p.path)
                val rotation = remember(p.path, imgVer) { PhotoRotation.of(ctx, p.path) }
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
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = rotation.toFloat() }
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
 * 仅对 `[min(anchorIndex, currentIndex)..max(anchorIndex, currentIndex)]` 应用 [selectTarget]。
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
    val lo = minOf(anchorIndex, currentIndex)
    val hi = maxOf(anchorIndex, currentIndex)
    val out = LinkedHashSet(baseSelection)
    for (i in lo..hi) {
        val k = orderedKeys[i]
        if (selectTarget) out.add(k) else out.remove(k)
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
private sealed class GridEntry {
    abstract val key: String
    abstract val type: String

    data class Header(val groupKey: String, val count: Int) : GridEntry() {
        override val key get() = "header-$groupKey"
        override val type get() = "header"
    }

    data class Cell(val item: PhotoItem) : GridEntry() {
        override val key get() = item.path
        override val type get() = "cell"
    }
}

private val HEADER_HEIGHT = 40.dp

@Composable
private fun GroupHeader(
    key: String,
    count: Int,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HEADER_HEIGHT),
        contentAlignment = Alignment.BottomStart
    ) {
        GroupHeaderRow(title = groupTitle(key), count = count, scale = scale)
    }
}

@Composable
private fun GroupHeaderRow(
    title: String,
    count: Int,
    scale: Float
) {
    val safe = if (scale <= 0.01f) 1f else scale
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HEADER_HEIGHT)
            .graphicsLayer {
                scaleX = 1f / safe
                scaleY = 1f / safe
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .padding(start = AppSize.pageMargin, end = AppSize.pageMargin, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            title,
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

@Composable
internal fun MediaGridTile(
    path: String,
    contentDescription: String?,
    thumbPx: Int,
    modifier: Modifier = Modifier,
    isVideo: Boolean = false,
    durationMs: Long = 0L,
    isMotionPhoto: Boolean = false,
    hasGps: Boolean = false,
    showTags: Boolean = true,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val bmp = rememberImage(path, thumbPx)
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
