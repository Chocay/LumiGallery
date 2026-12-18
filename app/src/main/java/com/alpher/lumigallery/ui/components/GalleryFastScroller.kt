package com.alpher.lumigallery.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.alpher.lumigallery.location.GeoCoder
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.ui.theme.AppColor
import com.alpher.lumigallery.ui.theme.AppRadius
import com.alpher.lumigallery.ui.theme.AppText
import com.alpher.lumigallery.ui.theme.AppTnum
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class FastScrollYearAnchor(
    val year: Int,
    val firstItemIndex: Int,
    val ratio: Float, // 0f..1f，按该年份首项在总列表中的位置计算
    val label: String = year.toString()
)

data class FastScrollBubbleInfo(
    val dateText: String,        // 如 "2026年11月27日"
    val locationText: String? = null // 如 "重庆市，两江新区"，为空时单行展示
)

val FAST_SCROLL_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年MM月dd日")

private val YEAR_MONTH_CN_RE = Regex("^(\\d{4}年\\d{1,2}月)")
private val YEAR_RE = Regex("^(\\d{4})")

/**
 * 依据列表项年份分布预计算快滑滚动条所需的年份锚点列表（纯函数，可直接用于单测）。
 */
fun <T> buildFastScrollYearAnchors(
    items: List<T>,
    yearOf: (T) -> Int?
): List<FastScrollYearAnchor> {
    if (items.isEmpty()) return emptyList()
    val denom = (items.size - 1).coerceAtLeast(1).toFloat()
    val seen = HashSet<Int>()
    val out = ArrayList<FastScrollYearAnchor>()
    items.forEachIndexed { idx, item ->
        val y = yearOf(item) ?: return@forEachIndexed
        if (seen.add(y)) {
            val ratio = (idx.toFloat() / denom).coerceIn(0.02f, 0.98f)
            out.add(FastScrollYearAnchor(year = y, firstItemIndex = idx, ratio = ratio))
        }
    }
    return out
}

internal fun yearMonthKeyOf(dateText: String): String? =
    YEAR_MONTH_CN_RE.find(dateText)?.groupValues?.getOrNull(1)

internal fun yearOfDateText(dateText: String): Int? =
    YEAR_RE.find(dateText)?.groupValues?.getOrNull(1)?.toIntOrNull()

/**
 * 将滚动条拖拽进度 [fraction] (`0f..1f`) 映射到 `LazyVerticalGrid.scrollToItem` 的目标索引：
 * - 减去当前一屏可见项数 [visibleItems]，避免拖到一半就已触底、松手后滑块回跳；
 * - 拖拽到最底端（>= 0.999f）直接落到最后一项，确保稳稳滚至列表底端。
 */
internal fun computeFastScrollTargetIndex(
    fraction: Float,
    totalItems: Int,
    visibleItems: Int
): Int {
    if (totalItems <= 1) return 0
    val f = fraction.coerceIn(0f, 1f)
    if (f >= 0.999f) return totalItems - 1
    val maxFirst = (totalItems - visibleItems.coerceAtLeast(1)).coerceAtLeast(1)
    return (f * maxFirst).roundToInt().coerceIn(0, totalItems - 1)
}

/**
 * 计算多列网格（如 5 列回收站、4/8/16 列相册）的连续平滑滚动进度 `0f..1f`。
 * 按首行 / 末行实际占据的项数（[firstRowCount] / [lastRowCount]）对像素偏移加权，
 * 消除跨整行时进度按列数跳变、滑块瞬间闪现到下一位置的现象。
 */
internal fun computeGridScrollProgress(
    totalItems: Int,
    firstIndex: Int,
    firstRowCount: Int,
    firstTopScrolledFrac: Float,
    lastIndex: Int,
    lastRowCount: Int,
    lastBottomRemainFrac: Float,
    canScrollBackward: Boolean,
    canScrollForward: Boolean
): Float {
    if (totalItems <= 1) return 0f
    if (!canScrollBackward) return 0f
    if (!canScrollForward) return 1f
    val topF = firstTopScrolledFrac.coerceIn(0f, 1f)
    val botF = lastBottomRemainFrac.coerceIn(0f, 1f)
    val above = firstIndex.toFloat() + topF * firstRowCount.coerceAtLeast(1)
    val below = (totalItems - 1 - lastIndex).toFloat() + botF * lastRowCount.coerceAtLeast(1)
    val span = (above + below).coerceAtLeast(0.001f)
    return (above / span).coerceIn(0f, 1f)
}

/**
 * 复用级气泡信息提供器：优先同步读取 [GeoCoder.peek] 缓存，未命中时防抖异步解析并刷新气泡地点。
 */
@Composable
fun rememberPhotoFastScrollBubbleProvider(
    itemAt: (Int) -> PhotoItem?
): (Int) -> FastScrollBubbleInfo {
    val ctx = LocalContext.current
    val latestItemAt by rememberUpdatedState(itemAt)
    var geoEpoch by remember { mutableIntStateOf(0) }
    val geoRequests = remember { Channel<GeoPoint>(Channel.CONFLATED) }

    LaunchedEffect(Unit) {
        geoRequests.receiveAsFlow().collectLatest { wgs ->
            delay(50)
            val name = GeoCoder.resolve(ctx, wgs)
            if (!name.isNullOrBlank()) geoEpoch++
        }
    }

    return remember(ctx, geoEpoch) {
        { idx ->
            val photo = latestItemAt(idx)
            if (photo == null) {
                FastScrollBubbleInfo(dateText = "无时间", locationText = null)
            } else {
                val dateText = photo.displayTime?.format(FAST_SCROLL_DATE_FMT) ?: "无时间"
                val lat = photo.params.lat
                val lon = photo.params.lon
                val loc = if (lat != null && lon != null) {
                    val wgs = GeoPoint(lat, lon)
                    if (wgs.isValid) {
                        GeoCoder.peek(ctx, wgs) ?: run {
                            geoRequests.trySend(wgs)
                            null
                        }
                    } else null
                } else null
                FastScrollBubbleInfo(dateText = dateText, locationText = loc)
            }
        }
    }
}

/**
 * 极简冷灰与纯白卡片体系 + 宽体磨砂滑槽质感的相册快滑滚动条（GalleryFastScroller）。
 */
@Composable
fun GalleryFastScroller(
    gridState: LazyGridState,
    totalItemCount: Int,
    yearAnchors: List<FastScrollYearAnchor>,
    bubbleInfoProvider: (itemIndex: Int) -> FastScrollBubbleInfo,
    modifier: Modifier = Modifier,
    showYearTicks: Boolean = true,
    autoHideDelayMs: Long = 1200L,
    onDraggingChanged: (Boolean) -> Unit = {},
) {
    val colors = AppColor.colors
    val isDark = colors.isDark
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val latestTotal by rememberUpdatedState(totalItemCount)
    val latestBubbleProvider by rememberUpdatedState(bubbleInfoProvider)
    val latestOnDraggingChanged by rememberUpdatedState(onDraggingChanged)

    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(isDragging) {
        latestOnDraggingChanged(isDragging)
    }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var dragTargetIndex by remember { mutableIntStateOf(0) }
    var railVisible by remember { mutableStateOf(false) }
    var lastHapticMonth by remember { mutableStateOf<String?>(null) }
    val scrollRequests = remember { Channel<Int>(Channel.CONFLATED) }

    LaunchedEffect(gridState) {
        scrollRequests.receiveAsFlow().collectLatest { targetIdx ->
            gridState.scrollToItem(targetIdx)
        }
    }

    val canScrollRaw by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val count = info.totalItemsCount.takeIf { it > 0 } ?: latestTotal
            count > 0 && (gridState.canScrollForward || gridState.canScrollBackward)
        }
    }
    // 拖拽途中锁定可滚态，避免 scrollToItem 中间帧短暂重测导致滑块/滑槽一闪一闪
    val canScroll = isDragging || canScrollRaw

    val scrollProgress by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount.takeIf { it > 0 } ?: latestTotal
            val vis = info.visibleItemsInfo
            if (total <= 1 || vis.isEmpty()) {
                0f
            } else {
                val first = vis.first()
                val last = vis.last()
                val spacing = info.mainAxisItemSpacing.coerceAtLeast(0)
                val firstRowCount = if (first.row >= 0) {
                    vis.count { it.row == first.row }
                } else {
                    vis.count { it.offset.y == first.offset.y }
                }
                val lastRowCount = if (last.row >= 0) {
                    vis.count { it.row == last.row }
                } else {
                    vis.count { it.offset.y == last.offset.y }
                }
                val firstSpan = (first.size.height + spacing).coerceAtLeast(1).toFloat()
                val lastSpan = (last.size.height + spacing).coerceAtLeast(1).toFloat()
                val topFrac = ((info.viewportStartOffset - first.offset.y).toFloat() / firstSpan).coerceIn(0f, 1f)
                val botRem = ((last.offset.y + last.size.height - info.viewportEndOffset).toFloat() / lastSpan).coerceIn(0f, 1f)
                computeGridScrollProgress(
                    totalItems = total,
                    firstIndex = first.index,
                    firstRowCount = firstRowCount,
                    firstTopScrolledFrac = topFrac,
                    lastIndex = last.index,
                    lastRowCount = lastRowCount,
                    lastBottomRemainFrac = botRem,
                    canScrollBackward = gridState.canScrollBackward,
                    canScrollForward = gridState.canScrollForward
                )
            }
        }
    }

    val currentFocusIndex by remember(gridState) {
        derivedStateOf {
            if (isDragging) {
                dragTargetIndex
            } else {
                val info = gridState.layoutInfo
                val total = (info.totalItemsCount.takeIf { it > 0 } ?: latestTotal).coerceAtLeast(1)
                val vis = info.visibleItemsInfo
                if (vis.isEmpty()) 0
                else if (!gridState.canScrollForward) total - 1
                else vis.first().index.coerceIn(0, total - 1)
            }
        }
    }

    // 三态显隐控制：滚动 / 拖动时立即显示，静止后延迟 autoHideDelayMs 平滑淡出
    LaunchedEffect(gridState.isScrollInProgress, isDragging, canScroll, autoHideDelayMs) {
        if (!canScroll) {
            railVisible = false
            return@LaunchedEffect
        }
        if (gridState.isScrollInProgress || isDragging) {
            railVisible = true
        } else if (railVisible) {
            delay(autoHideDelayMs)
            railVisible = false
        }
    }

    // 三态显隐控制：
    // - 普通滚动列表：仅浮现纯白胶囊滑块（简洁不遮挡，静止 autoHideDelayMs 后自动淡出）；
    // - 按住/长按拖拽滑块：额外展开磨砂滑槽、年份刻度与双行年月日地点浮卡。
    val thumbAlpha by animateFloatAsState(
        targetValue = if (railVisible && canScroll) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "fastScrollThumbAlpha"
    )
    val railChromeAlpha by animateFloatAsState(
        targetValue = if (isDragging && canScroll) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "fastScrollRailAlpha"
    )
    val chromeShiftX by animateDpAsState(
        targetValue = if (railVisible && canScroll) 0.dp else 6.dp,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "fastScrollShift"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.06f else 1f,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "thumbScale"
    )

    if (!canScroll && thumbAlpha <= 0.01f) return

    // 色彩 Token（浅色默认 + 深色同步适配）
    val railBg = if (isDark) Color(0xFF1A1D24).copy(alpha = 0.72f) else Color(0xFFFFFFFF).copy(alpha = 0.72f)
    val railBorder = if (isDark) Color(0xFFFFFFFF).copy(alpha = 0.08f) else Color(0xFF14161A).copy(alpha = 0.06f)
    val thumbBg = if (isDark) Color(0xFF2A2F3A) else Color(0xFFFFFFFF)
    val accentBlue = if (isDark) Color(0xFF4D82FF) else Color(0xFF2F6BFF)
    val thumbIconIdle = if (isDark) Color(0xFFF4F5F7) else Color(0xFF14161A)
    val thumbIconColor = if (isDragging) accentBlue else thumbIconIdle
    val thumbBorderColor = railBorder

    val bubbleBg = if (isDark) Color(0xFF1E222A).copy(alpha = 0.96f) else Color(0xFFFFFFFF).copy(alpha = 0.96f)
    val bubbleDateColor = if (isDark) Color(0xFFF4F5F7) else Color(0xFF14161A)
    val bubbleLocColor = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val pillIdleBg = if (isDark) Color(0xFF1E222A).copy(alpha = 0.94f) else Color(0xFFFFFFFF).copy(alpha = 0.94f)
    val pillIdleText = if (isDark) Color(0xFFF4F5F7) else Color(0xFF14161A)
    val pillIdleBorder = railBorder
    val pillActiveBg = if (isDark) Color(0xFF2F6BFF).copy(alpha = 0.22f) else Color(0xFFEDF3FF)
    val pillActiveBorder = if (isDark) Color(0xFF4D82FF).copy(alpha = 0.45f) else Color(0xFFC5D8FF)
    val dotIdleColor = if (isDark) Color(0xFF6B7280).copy(alpha = 0.55f) else Color(0xFF8A9099).copy(alpha = 0.55f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp, bottom = 24.dp)
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val thumbW = 22.dp
        val thumbH = 46.dp
        val thumbHPx = with(density) { thumbH.toPx() }
        val thumbHalfPx = thumbHPx * 0.5f
        val usableSpanPx = (trackHeightPx - thumbHPx).coerceAtLeast(1f)

        val activeProgress = if (isDragging) dragFraction else scrollProgress
        val thumbCenterY = (thumbHalfPx + activeProgress.coerceIn(0f, 1f) * usableSpanPx)
            .coerceIn(thumbHalfPx, (trackHeightPx - thumbHalfPx).coerceAtLeast(thumbHalfPx))
        val thumbTopPx = (thumbCenterY - thumbHalfPx).roundToInt()

        val activeInfo by remember(currentFocusIndex) {
            derivedStateOf { latestBubbleProvider(currentFocusIndex) }
        }
        val activeAnchor = remember(activeInfo.dateText, yearAnchors, currentFocusIndex) {
            val hasCustomLabels = yearAnchors.any { it.label != it.year.toString() }
            if (hasCustomLabels) {
                yearAnchors.lastOrNull { currentFocusIndex >= it.firstItemIndex } ?: yearAnchors.firstOrNull()
            } else {
                val y = yearOfDateText(activeInfo.dateText) ?: yearAnchors
                    .lastOrNull { currentFocusIndex >= it.firstItemIndex }?.year
                yearAnchors.firstOrNull { it.year == y }
            }
        }

        val nearFadePx = with(density) { 42.dp.toPx() }
        val pillMinGapPx = with(density) { 28.dp.toPx() }
        val dotFadePx = with(density) { 23.dp.toPx() }

        // 1) 宽体磨砂胶囊滑槽（仅按住/长按拖拽滑块时显现；外层 graphicsLayer 控制显隐，避免动态切换 shadowElevation 闪帧）
        if (railChromeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp)
                    .width(thumbW)
                    .fillMaxHeight()
                    .graphicsLayer {
                        alpha = railChromeAlpha
                        translationX = with(density) { chromeShiftX.toPx() }
                    }
            ) {
                Surface(
                    shape = CircleShape,
                    color = railBg,
                    shadowElevation = 3.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .border(0.5.dp, railBorder, CircleShape)
                ) {}
            }
        }

        // 2) 年份刻度：中轴 4dp 小圆点 + 左侧 24dp 高年份胶囊（仅按住/长按拖拽时显现，临近滑块自动淡出）
        if (showYearTicks && yearAnchors.isNotEmpty() && railChromeAlpha > 0.01f) {
            val renderedPills = remember(yearAnchors, trackHeightPx, thumbHPx) {
                var lastY = Float.NEGATIVE_INFINITY
                yearAnchors.map { anchor ->
                    val r = anchor.ratio.coerceIn(0.02f, 0.98f)
                    val cy = thumbHalfPx + r * usableSpanPx
                    val showPill = (cy - lastY) >= pillMinGapPx
                    if (showPill) lastY = cy
                    Triple(anchor, cy, showPill)
                }
            }
            renderedPills.forEach { (anchor, tickCenterY, allowPill) ->
                val isCurrentYear = activeAnchor?.firstItemIndex == anchor.firstItemIndex &&
                    activeAnchor.label == anchor.label
                val dist = abs(tickCenterY - thumbCenterY)

                val dotScale by animateFloatAsState(
                    targetValue = if (isCurrentYear) 1.35f else 1f,
                    animationSpec = tween(durationMillis = 160),
                    label = "dotScale_${anchor.year}"
                )
                val dotAlpha = if (dist < dotFadePx) 0f else railChromeAlpha
                val dotSize = 4.dp
                val dotHalfPx = with(density) { (dotSize * 0.5f).toPx() }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 17.dp) // 8dp + 11dp - 2dp = 17dp，严格居中于 22dp 滑槽中轴
                        .offset { IntOffset(0, (tickCenterY - dotHalfPx).roundToInt()) }
                        .size(dotSize)
                        .graphicsLayer {
                            alpha = dotAlpha
                            scaleX = dotScale
                            scaleY = dotScale
                            translationX = with(density) { chromeShiftX.toPx() }
                        }
                        .clip(CircleShape)
                        .background(if (isCurrentYear) accentBlue else dotIdleColor)
                )

                if (allowPill) {
                    val pillNearAlpha by animateFloatAsState(
                        targetValue = if (dist < nearFadePx) 0f else 1f,
                        animationSpec = tween(durationMillis = 160),
                        label = "pillNear_${anchor.year}"
                    )
                    val combinedAlpha = railChromeAlpha * pillNearAlpha
                    val pillH = 24.dp
                    val pillHalfPx = with(density) { (pillH * 0.5f).toPx() }
                    val pillBg = if (isCurrentYear) pillActiveBg else pillIdleBg
                    val pillFg = if (isCurrentYear) accentBlue else pillIdleText
                    val pillBorder = if (isCurrentYear) pillActiveBorder else pillIdleBorder
                    val pillBorderWidth = if (isCurrentYear) 1.dp else 0.5.dp

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 38.dp)
                            .offset { IntOffset(0, (tickCenterY - pillHalfPx).roundToInt()) }
                            .height(pillH)
                            .graphicsLayer {
                                alpha = combinedAlpha
                                translationX = with(density) { chromeShiftX.toPx() }
                            }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            shadowElevation = 2.dp,
                            tonalElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxHeight()
                                .border(pillBorderWidth, pillBorder, CircleShape)
                                .clip(CircleShape)
                                .clickable(enabled = combinedAlpha > 0.25f) {
                                    railVisible = true
                                    scope.launch {
                                        gridState.animateScrollToItem(anchor.firstItemIndex)
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = anchor.label,
                                    style = AppTnum.micro,
                                    fontWeight = FontWeight.Medium,
                                    color = pillFg,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3) 纯白胶囊滑块（22dp × 46dp，普通滚动与拖拽时均显现；固定 shadowElevation 由外层 graphicsLayer 统一淡入淡出）
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 8.dp)
                .offset { IntOffset(0, thumbTopPx) }
                .size(width = thumbW, height = thumbH)
                .graphicsLayer {
                    alpha = thumbAlpha
                    scaleX = thumbScale
                    scaleY = thumbScale
                    translationX = with(density) { chromeShiftX.toPx() }
                }
        ) {
            Surface(
                shape = CircleShape,
                color = thumbBg,
                shadowElevation = 4.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .border(0.5.dp, thumbBorderColor, CircleShape)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(width = 8.dp, height = 16.dp)) {
                        val w = size.width
                        val h = size.height
                        val cx = w * 0.5f
                        val triH = h * 0.27f
                        val halfW = w * 0.42f

                        val upTop = h * 0.12f
                        val upPath = Path().apply {
                            moveTo(cx, upTop)
                            lineTo(cx + halfW, upTop + triH)
                            lineTo(cx - halfW, upTop + triH)
                            close()
                        }
                        drawPath(upPath, color = thumbIconColor)

                        val downBottom = h * 0.88f
                        val downPath = Path().apply {
                            moveTo(cx, downBottom)
                            lineTo(cx + halfW, downBottom - triH)
                            lineTo(cx - halfW, downBottom - triH)
                            close()
                        }
                        drawPath(downPath, color = thumbIconColor)
                    }
                }
            }
        }

        // 4) 纯白双行时间地点浮卡（距右缘 40dp，随滑块 thumbCenterY 实时移动并做上下边界钳制）
        var bubbleHeightPx by remember { mutableIntStateOf(0) }
        val bubbleTopPx = (thumbCenterY - bubbleHeightPx * 0.5f)
            .coerceIn(0f, (trackHeightPx - bubbleHeightPx).coerceAtLeast(0f))
            .roundToInt()
        AnimatedVisibility(
            visible = isDragging && activeInfo.dateText.isNotBlank(),
            enter = fadeIn(tween(120)) + scaleIn(
                animationSpec = tween(140, easing = FastOutSlowInEasing),
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(1f, 0.5f)
            ),
            exit = fadeOut(tween(150)) + scaleOut(
                animationSpec = tween(150),
                targetScale = 0.94f,
                transformOrigin = TransformOrigin(1f, 0.5f)
            ),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 40.dp)
                .offset { IntOffset(0, bubbleTopPx) }
        ) {
            val loc = activeInfo.locationText?.takeIf { it.isNotBlank() }
            Surface(
                shape = RoundedCornerShape(AppRadius.card),
                color = bubbleBg,
                shadowElevation = 6.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .onSizeChanged { bubbleHeightPx = it.height }
                    .border(0.5.dp, railBorder, RoundedCornerShape(AppRadius.card))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = activeInfo.dateText,
                        style = AppTnum.primary,
                        fontWeight = FontWeight.Medium,
                        color = bubbleDateColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (loc != null) {
                        Text(
                            text = loc,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = bubbleLocColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 5) 滑块热区（44dp × 64dp，不遮挡上下照片；拖拽开始后冻结坐标原点以精准覆盖整条轨道）+ 防系统侧滑返回冲突
        val hitHeight = 64.dp
        val hitHalfPx = with(density) { (hitHeight * 0.5f).toPx() }
        val liveHitTopPx = (thumbCenterY - hitHalfPx)
            .coerceIn(0f, (trackHeightPx - hitHalfPx * 2f).coerceAtLeast(0f))
        val latestLiveHitTopPx by rememberUpdatedState(liveHitTopPx)
        val latestTrackHeightPx by rememberUpdatedState(trackHeightPx)
        var dragStartHitTopPx by remember { mutableFloatStateOf(0f) }

        if (railVisible || isDragging) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(44.dp)
                    .height(hitHeight)
                    .offset {
                        IntOffset(0, (if (isDragging) dragStartHitTopPx else liveHitTopPx).roundToInt())
                    }
                    .systemGestureExclusion()
                    .pointerInput(thumbHPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startTop = latestLiveHitTopPx
                            dragStartHitTopPx = startTop
                            val total = (gridState.layoutInfo.totalItemsCount
                                .takeIf { it > 0 } ?: latestTotal).coerceAtLeast(1)
                            val visibleCount = gridState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                            var lastScrollIdx = -1

                            fun applyPointerTrackY(trackY: Float, triggerHaptic: Boolean) {
                                val span = (latestTrackHeightPx - thumbHPx).coerceAtLeast(1f)
                                val frac = ((trackY - thumbHalfPx) / span).coerceIn(0f, 1f)
                                val bubbleIdx = (frac * (total - 1)).roundToInt().coerceIn(0, total - 1)
                                val scrollIdx = computeFastScrollTargetIndex(frac, total, visibleCount)
                                dragFraction = frac
                                dragTargetIndex = bubbleIdx
                                if (scrollIdx != lastScrollIdx) {
                                    lastScrollIdx = scrollIdx
                                    scrollRequests.trySend(scrollIdx)
                                }
                                val ym = yearMonthKeyOf(latestBubbleProvider(bubbleIdx).dateText)
                                if (triggerHaptic && ym != null && ym != lastHapticMonth) {
                                    lastHapticMonth = ym
                                    runCatching {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    }
                                } else if (!triggerHaptic) {
                                    lastHapticMonth = ym
                                }
                            }

                            down.consume()
                            isDragging = true
                            railVisible = true
                            applyPointerTrackY(startTop + down.position.y, triggerHaptic = false)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                change.consume()
                                applyPointerTrackY(startTop + change.position.y, triggerHaptic = true)
                            }
                            isDragging = false
                        }
                    }
            )
        }
    }
}
