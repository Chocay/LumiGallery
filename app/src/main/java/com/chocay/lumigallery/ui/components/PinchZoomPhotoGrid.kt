package com.chocay.lumigallery.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.chocay.lumigallery.R
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTheme
import com.chocay.lumigallery.ui.theme.AppTnum
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 固定三档列数：5（日常）/ 8（紧凑）/ 16（年份色彩瀑布） */
val COL_TIERS: List<Int> = listOf(5, 8, 16)

@Immutable
data class GalleryPhotoItem(
    val id: String,
    val uri: String,
    val year: Int,
    val month: Int,
    val day: Int,
    val dateModified: Long = 0L,
    val location: String? = null,
    val videoDurationText: String? = null
)

internal fun tierGapFor(columns: Int): Dp = when {
    columns >= 16 -> 0.5.dp
    else -> 1.dp
}

internal fun tierHeaderHeightFor(columns: Int): Dp =
    if (columns >= 16) 36.dp else 50.dp

/**
 * 分级固定缩略图解码尺寸：
 * - 5 列与 8 列共享 256×256 缓存键（5↔8 切换零重载、零闪白）；
 * - 16 列固定使用 96×96 轻量缩略图缓存，避免单屏 300+ 张缩略图触发 OOM 或 GC 卡顿。
 */
internal fun tierDecodePxFor(columns: Int): Int =
    if (columns >= 16) 96 else 256

internal fun denserTierOf(columns: Int): Int =
    COL_TIERS.firstOrNull { it > columns } ?: columns

internal fun sparserTierOf(columns: Int): Int =
    COL_TIERS.lastOrNull { it < columns } ?: columns

internal fun normalizeTierColumns(columns: Int): Int =
    COL_TIERS.minByOrNull { abs(it - columns) } ?: COL_TIERS.first()

/**
 * 语义级分组头格式化（统一隐藏项数）：
 * - 年（16 列）：`2026年`
 * - 月（8 列）：`2026年11月`
 * - 日（5 列）：今年省略年份 `11月27日`，往年完整 `2025年12月31日`；有地点时拼接 ` · 地点`
 */
internal fun formatTierGroupHeaderTitle(
    key: String,
    location: String? = null,
    currentYear: Int = LocalDate.now().year
): String {
    if (key == "未知时间") return key
    val parts = key.split("-")
    return when (parts.size) {
        1 -> parts[0].toIntOrNull()?.let { "${it}年" } ?: key
        2 -> {
            val y = parts[0].toIntOrNull() ?: return key
            val m = parts[1].toIntOrNull() ?: return key
            "${y}年${m}月"
        }
        3 -> {
            val y = parts[0].toIntOrNull() ?: return key
            val m = parts[1].toIntOrNull() ?: return key
            val d = parts[2].toIntOrNull() ?: return key
            val dateStr = if (y == currentYear) "${m}月${d}日" else "${y}年${m}月${d}日"
            val loc = location?.trim()?.takeIf { it.isNotEmpty() }
            if (loc != null) "$dateStr · $loc" else dateStr
        }
        else -> key
    }
}

internal data class DualLayerTransform(
    val bottomIsTarget: Boolean,
    val bottomScale: Float,
    val bottomAlpha: Float,
    val topScale: Float,
    val topAlpha: Float
)

/**
 * 双层实时插值映射：
 * - 高密度层（列数更多）始终在底层（`zIndex = 0f`），缩放全程 `>= 1.0f`，四边 100% 铺满视口、零白边；
 * - 稀疏层（列数更少）始终在顶层（`zIndex = 1f`），随 `progress` 缩放并平滑淡入/淡出。
 */
internal fun computeDualLayerTransforms(
    curCols: Int,
    targetCols: Int,
    progress: Float
): DualLayerTransform {
    val p = progress.coerceIn(0f, 1f)
    val minC = minOf(curCols, targetCols).toFloat().coerceAtLeast(1f)
    val maxC = maxOf(curCols, targetCols).toFloat().coerceAtLeast(minC)
    val ratio = maxC / minC
    val invRatio = 1f / ratio
    return if (targetCols > curCols) {
        // 合并变密（如 5→8、8→16）：前段 [0..0.25] 先拉近子分组距再淡出，避免刚捏合就重影闪烁
        DualLayerTransform(
            bottomIsTarget = true,
            bottomScale = ratio + (1f - ratio) * p,
            bottomAlpha = 1f,
            topScale = 1f + (invRatio - 1f) * p,
            topAlpha = ((0.85f - p) / 0.60f).coerceIn(0f, 1f)
        )
    } else {
        // 拆分变疏（如 8→5、16→8、16→5）：底层高密层放大，稀疏层在 [0.08..0.62] 平滑淡入并逐步撑开分组头
        DualLayerTransform(
            bottomIsTarget = false,
            bottomScale = 1f + (ratio - 1f) * p,
            bottomAlpha = 1f,
            topScale = invRatio + (1f - invRatio) * p,
            topAlpha = ((p - 0.08f) / 0.54f).coerceIn(0f, 1f)
        )
    }
}

internal data class GroupHeaderTransition(
    val heightFraction: Float,
    val textAlpha: Float,
)

/**
 * 渐进式分组头动画参数：
 * - 合并（5→8 / 8→16）：先淡出旧标题并收缩分组间距（`heightFraction: 1f → 0f`）把相邻分组拉近，再淡入新密度网格；
 * - 拆分（8→5 / 16→8 / 16→5）：先从紧凑高度逐步撑开留足标题空间（`heightFraction: 0.08f → 1f`），再渐显新分组标题。
 */
internal fun computeHeaderTransition(
    layerCols: Int,
    curCols: Int,
    targetCols: Int,
    progress: Float,
): GroupHeaderTransition {
    if (curCols == targetCols) return GroupHeaderTransition(1f, 1f)
    val p = progress.coerceIn(0f, 1f)
    val minC = minOf(curCols, targetCols)
    val isMerging = targetCols > curCols
    return if (isMerging) {
        if (layerCols == minC) {
            val txtAlpha = (1f - p / 0.28f).coerceIn(0f, 1f)
            val hFrac = 1f - ((p - 0.04f) / 0.46f).coerceIn(0f, 1f)
            GroupHeaderTransition(heightFraction = hFrac, textAlpha = txtAlpha)
        } else {
            val txtAlpha = ((p - 0.35f) / 0.50f).coerceIn(0f, 1f)
            GroupHeaderTransition(heightFraction = 1f, textAlpha = txtAlpha)
        }
    } else {
        if (layerCols == minC) {
            val hFrac = 0.08f + 0.92f * ((p - 0.12f) / 0.78f).coerceIn(0f, 1f)
            val txtAlpha = ((p - 0.45f) / 0.45f).coerceIn(0f, 1f)
            GroupHeaderTransition(heightFraction = hFrac, textAlpha = txtAlpha)
        } else {
            val txtAlpha = (1f - p / 0.35f).coerceIn(0f, 1f)
            GroupHeaderTransition(heightFraction = 1f, textAlpha = txtAlpha)
        }
    }
}

/**
 * 在 Layout 阶段动态缩放分组头占位高度，驱动下方照片行随捏合进度平滑拉开/收拢且不触发重组。
 */
internal fun Modifier.progressiveHeaderMotion(
    heightFractionProvider: () -> Float,
): Modifier = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val frac = heightFractionProvider().coerceIn(0f, 1f)
    val layoutH = (placeable.height * frac).roundToInt().coerceAtLeast(0)
    layout(placeable.width, layoutH) {
        placeable.placeRelative(0, layoutH - placeable.height)
    }
}

/**
 * 计算两层目标照片在缩放瞬间中心重合的自适应 [TransformOrigin]，并做视口边界钳制。
 */
internal fun computeZeroBorderPivot(
    anchorCenterX: Float,
    targetCenterX: Float,
    anchorCenterY: Float,
    curCols: Int,
    targetCols: Int,
    viewportWidth: Float,
    viewportHeight: Float,
    minEdgePx: Float
): TransformOrigin {
    if (viewportWidth <= 1f || viewportHeight <= 1f || curCols == targetCols) {
        return TransformOrigin.Center
    }
    val minC = minOf(curCols, targetCols).toFloat()
    val maxC = maxOf(curCols, targetCols).toFloat()
    val ratio = maxC / minC
    if (ratio <= 1.001f) return TransformOrigin.Center
    val sparseCenterX = if (curCols < targetCols) anchorCenterX else targetCenterX
    val denseCenterX = if (curCols > targetCols) anchorCenterX else targetCenterX
    val rawOx = (ratio * denseCenterX - sparseCenterX) / (ratio - 1f)
    val ox = rawOx.coerceIn(0f, viewportWidth)
    val oy = anchorCenterY.coerceIn(minEdgePx, (viewportHeight - minEdgePx).coerceAtLeast(minEdgePx))
    return TransformOrigin(ox / viewportWidth, oy / viewportHeight)
}

internal const val PINCH_SNAP_PROGRESS = 0.35f
internal const val PINCH_FLING_PROGRESS = 0.18f
internal const val PINCH_FLING_VELOCITY_PER_SEC = 0.85f

internal fun shouldSnapTierSwitch(progress: Float, velocityPerSec: Float): Boolean =
    progress >= PINCH_SNAP_PROGRESS ||
        (progress >= PINCH_FLING_PROGRESS && velocityPerSec >= PINCH_FLING_VELOCITY_PER_SEC)

internal data class TierScrollTarget(val index: Int, val offsetPx: Int)

internal fun computeTierAnchorScrollTarget(
    isHeaderFlags: List<Boolean>,
    anchorIndex: Int,
    columns: Int,
    anchorCenterY: Float,
    cellHeightPx: Float,
    headerHeightPx: Float,
    gapPx: Float
): TierScrollTarget {
    if (isHeaderFlags.isEmpty() || anchorIndex !in isHeaderFlags.indices || columns <= 0 || cellHeightPx <= 0f) {
        return TierScrollTarget(0, 0)
    }
    data class VisualRow(val startIdx: Int, val heightPx: Float)
    val rows = ArrayList<VisualRow>()
    var i = 0
    while (i < isHeaderFlags.size) {
        if (isHeaderFlags[i]) {
            rows.add(VisualRow(i, headerHeightPx + gapPx))
            i++
        } else {
            val start = i
            var count = 0
            while (i < isHeaderFlags.size && !isHeaderFlags[i] && count < columns) {
                i++
                count++
            }
            rows.add(VisualRow(start, cellHeightPx + gapPx))
        }
    }
    var anchorRowIdx = 0
    for (r in rows.indices) {
        val nextStart = rows.getOrNull(r + 1)?.startIdx ?: isHeaderFlags.size
        if (anchorIndex in rows[r].startIdx until nextStart) {
            anchorRowIdx = r
            break
        }
    }
    val targetAnchorTop = anchorCenterY - cellHeightPx * 0.5f
    if (targetAnchorTop <= 0f) {
        return TierScrollTarget(rows[anchorRowIdx].startIdx, (-targetAnchorTop).roundToInt().coerceAtLeast(0))
    }
    var acc = 0f
    for (r in anchorRowIdx - 1 downTo 0) {
        val h = rows[r].heightPx
        if (acc + h >= targetAnchorTop) {
            val offset = (acc + h - targetAnchorTop).roundToInt().coerceAtLeast(0)
            return TierScrollTarget(rows[r].startIdx, offset)
        }
        acc += h
    }
    return TierScrollTarget(0, 0)
}

/** 计算某个媒体项在目标网格中所在列中心 X（px），保证帧 0 即精确对齐。 */
internal fun estimateCellCenterX(
    isHeaderFlags: List<Boolean>,
    entryIndex: Int,
    columns: Int,
    viewportWidth: Float,
    gapPx: Float
): Float {
    if (columns <= 0 || viewportWidth <= 0f || entryIndex !in isHeaderFlags.indices) {
        return viewportWidth * 0.5f
    }
    var col = 0
    for (i in 0 until entryIndex) {
        if (isHeaderFlags[i]) col = 0 else col = (col + 1) % columns
    }
    val cellW = (viewportWidth - gapPx * (columns - 1)).coerceAtLeast(1f) / columns.toFloat()
    return col * (cellW + gapPx) + cellW * 0.5f
}

/**
 * 边界方向约束：
 * - 已是 5 列（最疏）：禁止继续放大（`zoomFactor > 1f`），只允许向 8 列缩小；
 * - 已是 16 列（最密）：禁止继续缩小（`zoomFactor < 1f`），只允许向 8 列放大；
 * - 且不允许超出边界产生任何阻尼拉伸回弹。
 */
internal fun isTierZoomDirectionAllowed(curCols: Int, zoomFactor: Float): Boolean = when {
    zoomFactor > 1f -> sparserTierOf(curCols) != curCols
    zoomFactor < 1f -> denserTierOf(curCols) != curCols
    else -> false
}

internal fun clampTierAccZoom(curCols: Int, candidateZoom: Float): Float {
    val bounded = candidateZoom.coerceIn(0.35f, 2.8f)
    return when {
        curCols <= COL_TIERS.first() -> bounded.coerceAtMost(1f)
        curCols >= COL_TIERS.last() -> bounded.coerceAtLeast(1f)
        else -> bounded
    }
}

/**
 * 永远绑定在 `pointerInput(Unit)` 上，避免 `enabled` / `animJob` 状态切换销毁重建协程导致手势卡死。
 */
internal fun Modifier.dualLayerPinchDetector(
    enabledProvider: () -> Boolean,
    onPinchStart: (centroid: Offset) -> Unit,
    onPinchDelta: (zoomFactor: Float, centroid: Offset) -> Unit,
    onPinchEnd: () -> Unit
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var pinching = false
        var ended = false
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                if (!ended && pressedCount >= 2) {
                    if (!pinching) {
                        if (!enabledProvider()) {
                            event.changes.forEach { it.consume() }
                            continue
                        }
                        pinching = true
                        val centroid = event.calculateCentroid(useCurrent = true)
                        onPinchStart(centroid)
                    } else {
                        val zoom = event.calculateZoom()
                        val centroid = event.calculateCentroid(useCurrent = true)
                        if (zoom.isFinite() && zoom > 0f) {
                            onPinchDelta(zoom, centroid)
                        }
                    }
                    event.changes.forEach { it.consume() }
                } else if (pinching) {
                    if (!ended) {
                        ended = true
                        onPinchEnd()
                    }
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        } finally {
            if (pinching && !ended) {
                ended = true
                onPinchEnd()
            }
        }
    }
}

/**
 * 通用的「双层零白边缩放引擎」状态控制器，同时驱动对外 [PinchZoomPhotoGrid] 与相册主网格 [PhotoGrid]。
 */
internal class DualLayerPinchSession(
    val curCols: Int,
    val targetCols: Int,
    val anchorKey: String,
    val anchorCenterX: Float,
    val anchorCenterY: Float,
    val targetCenterX: Float,
    val initialScrollIndex: Int = 0,
    val initialScrollOffset: Int = 0
)

internal class DualLayerPinchController {
    var session by mutableStateOf<DualLayerPinchSession?>(null)
    var progress by mutableFloatStateOf(0f)
    var pendingCommit by mutableStateOf<Triple<Int, String, Float>?>(null)
    var accZoom by mutableFloatStateOf(1f)
    var lastVelocityPerSec by mutableFloatStateOf(0f)
    var lastProgressTimeNs by mutableLongStateOf(0L)
    var animJob: Job? = null

    fun headerTransitionFor(layerCols: Int): GroupHeaderTransition {
        if (pendingCommit != null) return GroupHeaderTransition(1f, 1f)
        val s = session ?: return GroupHeaderTransition(1f, 1f)
        return computeHeaderTransition(layerCols, s.curCols, s.targetCols, progress)
    }
}

@Composable
internal fun rememberDualLayerPinchController(): DualLayerPinchController =
    remember { DualLayerPinchController() }

/**
 * 复用型双层缩放宿主：负责渲染主网格、目标覆盖层以及全程零白边 `TransformOrigin` + 双层插值切换。
 */
@Composable
internal fun <Entry : Any> DualLayerPinchHost(
    controller: DualLayerPinchController,
    columns: Int,
    primaryState: LazyGridState,
    primaryEntries: List<Entry>,
    entryKeyOf: (Entry) -> String,
    isHeaderOf: (Entry) -> Boolean,
    overlayEntriesForCols: (Int) -> List<Entry>,
    onColumnsChanged: (Int) -> Unit,
    onZoomingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    pinchEnabled: Boolean = true,
    renderGrid: @Composable (
        cols: Int,
        state: LazyGridState,
        entries: List<Entry>,
        layerModifier: Modifier,
        isOverlay: Boolean
    ) -> Unit,
    foregroundOverlay: @Composable BoxScope.(isZooming: Boolean) -> Unit = {}
) {
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var viewportW by remember { mutableIntStateOf(0) }
    var viewportH by remember { mutableIntStateOf(0) }
    val overlaySession = controller.session
    val overlayState = remember(
        overlaySession?.targetCols,
        overlaySession?.anchorKey
    ) {
        LazyGridState(
            firstVisibleItemIndex = overlaySession?.initialScrollIndex ?: 0,
            firstVisibleItemScrollOffset = overlaySession?.initialScrollOffset ?: 0
        )
    }

    val columnsNow by rememberUpdatedState(columns)
    val pinchEnabledNow by rememberUpdatedState(pinchEnabled)
    val primaryEntriesNow by rememberUpdatedState(primaryEntries)
    val overlayEntriesForColsNow by rememberUpdatedState(overlayEntriesForCols)
    val onColumnsChangedNow by rememberUpdatedState(onColumnsChanged)
    val onZoomingChangedNow by rememberUpdatedState(onZoomingChanged)

    fun minEdgePx(): Float = with(density) { 24.dp.toPx() }

    fun findNearestCellAnchor(centroid: Offset): Triple<String, Float, Float>? {
        val list = primaryEntriesNow
        if (list.isEmpty()) return null
        val vis = primaryState.layoutInfo.visibleItemsInfo
        var bestKey: String? = null
        var bestCx = centroid.x
        var bestCy = centroid.y
        var bestDist = Float.MAX_VALUE
        for (item in vis) {
            val idx = item.index
            val entry = list.getOrNull(idx) ?: continue
            if (isHeaderOf(entry)) continue
            val cx = item.offset.x + item.size.width * 0.5f
            val cy = item.offset.y + item.size.height * 0.5f
            val d = hypot(cx - centroid.x, cy - centroid.y)
            if (d < bestDist) {
                bestDist = d
                bestKey = entryKeyOf(entry)
                bestCx = cx
                bestCy = cy
            }
        }
        if (bestKey != null) return Triple(bestKey, bestCx, bestCy)
        val fallback = list.firstOrNull { !isHeaderOf(it) } ?: return null
        return Triple(entryKeyOf(fallback), viewportW * 0.5f, viewportH * 0.5f)
    }

    fun computeTargetLayoutParams(
        targetCols: Int,
        anchorKey: String,
        anchorCenterY: Float
    ): Pair<TierScrollTarget, Float> {
        val entries = overlayEntriesForColsNow(targetCols)
        val anchorIdx = entries.indexOfFirst { !isHeaderOf(it) && entryKeyOf(it) == anchorKey }
        if (anchorIdx < 0 || viewportW <= 0) {
            return TierScrollTarget(0, 0) to (viewportW * 0.5f)
        }
        val gapPx = with(density) { tierGapFor(targetCols).toPx() }
        val headerPx = with(density) { tierHeaderHeightFor(targetCols).toPx() }
        val cellW = (viewportW - gapPx * (targetCols - 1)).coerceAtLeast(1f) / targetCols.toFloat()
        val isHeaders = entries.map { isHeaderOf(it) }
        val target = computeTierAnchorScrollTarget(
            isHeaderFlags = isHeaders,
            anchorIndex = anchorIdx,
            columns = targetCols,
            anchorCenterY = anchorCenterY,
            cellHeightPx = cellW,
            headerHeightPx = headerPx,
            gapPx = gapPx
        )
        val centerX = estimateCellCenterX(
            isHeaderFlags = isHeaders,
            entryIndex = anchorIdx,
            columns = targetCols,
            viewportWidth = viewportW.toFloat(),
            gapPx = gapPx
        )
        return target to centerX
    }

    // 首帧之后按实测可见项水平坐标微调（只读一次 cache 后比较）
    val activeSession = controller.session
    LaunchedEffect(activeSession?.targetCols, activeSession?.anchorKey) {
        val s = activeSession ?: return@LaunchedEffect
        val targetEntries = overlayEntriesForColsNow(s.targetCols)
        withFrameNanos { }
        val measured = overlayState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
            val e = targetEntries.getOrNull(item.index) ?: return@firstOrNull false
            entryKeyOf(e) == s.anchorKey
        }
        if (measured != null && controller.session === s) {
            val realX = measured.offset.x + measured.size.width * 0.5f
            if (abs(realX - s.targetCenterX) > 1f) {
                controller.session = DualLayerPinchSession(
                    curCols = s.curCols,
                    targetCols = s.targetCols,
                    anchorKey = s.anchorKey,
                    anchorCenterX = s.anchorCenterX,
                    anchorCenterY = s.anchorCenterY,
                    targetCenterX = realX,
                    initialScrollIndex = s.initialScrollIndex,
                    initialScrollOffset = s.initialScrollOffset
                )
            }
        }
    }

    // 提交列数切档后：底层对齐目标列滚动偏移并等一帧上屏再撤覆盖层；带兜底重置确保永不死锁
    LaunchedEffect(columns, controller.pendingCommit) {
        val pending = controller.pendingCommit ?: return@LaunchedEffect
        val (targetCols, anchorKey, anchorCenterY) = pending
        if (columns != targetCols) {
            // 若外部未即时变更 columns，最多等待 160ms 后强制解锁，彻底杜绝卡死
            delay(160)
            if (controller.pendingCommit === pending) {
                controller.session = null
                controller.progress = 0f
                controller.pendingCommit = null
                controller.animJob = null
                onZoomingChangedNow(false)
            }
            return@LaunchedEffect
        }
        try {
            val targetEntries = overlayEntriesForColsNow(targetCols)
            val expectedAnchorY = overlayState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                val e = targetEntries.getOrNull(item.index) ?: return@firstOrNull false
                entryKeyOf(e) == anchorKey
            }?.let { it.offset.y + it.size.height * 0.5f } ?: anchorCenterY

            val entries = primaryEntriesNow
            val anchorIdx = entries.indexOfFirst { !isHeaderOf(it) && entryKeyOf(it) == anchorKey }
            if (anchorIdx >= 0 && viewportW > 0) {
                val gapPx = with(density) { tierGapFor(targetCols).toPx() }
                val headerPx = with(density) { tierHeaderHeightFor(targetCols).toPx() }
                val cellW = (viewportW - gapPx * (targetCols - 1)).coerceAtLeast(1f) / targetCols.toFloat()
                val target = computeTierAnchorScrollTarget(
                    isHeaderFlags = entries.map { isHeaderOf(it) },
                    anchorIndex = anchorIdx,
                    columns = targetCols,
                    anchorCenterY = expectedAnchorY,
                    cellHeightPx = cellW,
                    headerHeightPx = headerPx,
                    gapPx = gapPx
                )
                primaryState.scrollToItem(target.index, target.offsetPx)
                withFrameNanos { }
                // 按实测屏幕纵坐标做亚像素残差校准，确保主层与覆盖层像素 100% 重合再撤掉覆盖层
                val measuredPrimary = primaryState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                    val e = primaryEntriesNow.getOrNull(item.index) ?: return@firstOrNull false
                    entryKeyOf(e) == anchorKey
                }
                if (measuredPrimary != null) {
                    val realCy = measuredPrimary.offset.y + measuredPrimary.size.height * 0.5f
                    val errY = realCy - expectedAnchorY
                    if (abs(errY) > 0.5f) {
                        primaryState.scrollBy(errY)
                        withFrameNanos { }
                    }
                }
            }
            // 多等一帧确保 primary 在 alpha=1f 下完成光栅化，再无感撤除覆盖层（零闪白）
            withFrameNanos { }
        } finally {
            if (controller.pendingCommit === pending) {
                controller.session = null
                controller.progress = 0f
                controller.pendingCommit = null
                controller.animJob = null
                onZoomingChangedNow(false)
            }
        }
    }

    fun finishTransition(snapToTarget: Boolean) {
        val curSess = controller.session
        if (curSess == null) {
            controller.progress = 0f
            onZoomingChangedNow(false)
            return
        }

        val startP = controller.progress
        val goalP = if (snapToTarget) 1f else 0f
        val startVel = controller.lastVelocityPerSec.coerceIn(-4f, 4f)
        controller.animJob?.cancel()
        val job = scope.launch {
            try {
                Animatable(startP).animateTo(
                    targetValue = goalP,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialVelocity = startVel
                ) { controller.progress = value }

                if (snapToTarget) {
                    runCatching {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }
                    controller.pendingCommit = Triple(
                        curSess.targetCols,
                        curSess.anchorKey,
                        curSess.anchorCenterY
                    )
                    onColumnsChangedNow(curSess.targetCols)
                    if (columnsNow == curSess.targetCols) {
                        controller.session = null
                        controller.progress = 0f
                        controller.pendingCommit = null
                        onZoomingChangedNow(false)
                    }
                } else {
                    controller.session = null
                    controller.progress = 0f
                    onZoomingChangedNow(false)
                }
            } catch (e: CancellationException) {
                // 被下一轮双指手势打断时保持干净重置（除非正在提交切档）
                if (controller.pendingCommit == null) {
                    controller.session = null
                    controller.progress = 0f
                    onZoomingChangedNow(false)
                }
                throw e
            } catch (_: Throwable) {
                controller.session = null
                controller.progress = 0f
                controller.pendingCommit = null
                onZoomingChangedNow(false)
            } finally {
                controller.animJob = null
            }
        }
        controller.animJob = job
    }

    val isZoomingNow = controller.session != null || controller.pendingCommit != null
    var lockedAnchor by remember { mutableStateOf<Triple<String, Float, Float>?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged {
                viewportW = it.width
                viewportH = it.height
            }
            .dualLayerPinchDetector(
                enabledProvider = { pinchEnabledNow && controller.pendingCommit == null },
                onPinchStart = { centroid ->
                    // 允许打断尚未提交的回弹动画，立刻响应下一轮缩放，消除连续捏合卡死
                    controller.animJob?.cancel()
                    controller.animJob = null
                    controller.session = null
                    controller.accZoom = 1f
                    controller.progress = 0f
                    controller.lastVelocityPerSec = 0f
                    controller.lastProgressTimeNs = System.nanoTime()
                    lockedAnchor = findNearestCellAnchor(centroid)
                },
                onPinchDelta = { dz, _ ->
                    val curCols = columnsNow
                    val nextZoom = clampTierAccZoom(curCols, controller.accZoom * dz)
                    controller.accZoom = nextZoom

                    val curSess = controller.session
                    if (curSess == null && !isTierZoomDirectionAllowed(curCols, nextZoom)) {
                        // 边界方向已禁止（5 列禁止放大，16 列禁止缩小）：零位移、零回弹
                        return@dualLayerPinchDetector
                    }

                    val desiredTarget = when {
                        nextZoom < 0.992f -> denserTierOf(curCols)
                        nextZoom > 1.008f -> sparserTierOf(curCols)
                        else -> curCols
                    }

                    if (curSess == null && desiredTarget != curCols) {
                        val anchor = lockedAnchor
                        if (anchor != null) {
                            val (scrollTarget, targetCx) = computeTargetLayoutParams(
                                desiredTarget,
                                anchor.first,
                                anchor.third
                            )
                            controller.session = DualLayerPinchSession(
                                curCols = curCols,
                                targetCols = desiredTarget,
                                anchorKey = anchor.first,
                                anchorCenterX = anchor.second,
                                anchorCenterY = anchor.third,
                                targetCenterX = targetCx,
                                initialScrollIndex = scrollTarget.index,
                                initialScrollOffset = scrollTarget.offsetPx
                            )
                            onZoomingChangedNow(true)
                        }
                    } else if (curSess != null && desiredTarget != curCols &&
                        desiredTarget != curSess.targetCols && controller.progress <= 0.06f
                    ) {
                        val anchor = lockedAnchor
                        if (anchor != null) {
                            val (scrollTarget, targetCx) = computeTargetLayoutParams(
                                desiredTarget,
                                anchor.first,
                                anchor.third
                            )
                            controller.session = DualLayerPinchSession(
                                curCols = curCols,
                                targetCols = desiredTarget,
                                anchorKey = anchor.first,
                                anchorCenterX = anchor.second,
                                anchorCenterY = anchor.third,
                                targetCenterX = targetCx,
                                initialScrollIndex = scrollTarget.index,
                                initialScrollOffset = scrollTarget.offsetPx
                            )
                        }
                    }

                    val s = controller.session ?: return@dualLayerPinchDetector
                    val ratio = maxOf(s.curCols, s.targetCols).toFloat() / minOf(s.curCols, s.targetCols).toFloat()
                    val invRatio = 1f / ratio
                    val newProgress = if (s.targetCols > s.curCols) {
                        ((1f - nextZoom) / (1f - invRatio).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                    } else {
                        ((nextZoom - 1f) / (ratio - 1f).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                    }
                    val now = System.nanoTime()
                    val dtSec = (now - controller.lastProgressTimeNs) / 1_000_000_000f
                    if (dtSec > 0.002f) {
                        val instVel = (newProgress - controller.progress) / dtSec
                        controller.lastVelocityPerSec = controller.lastVelocityPerSec * 0.45f + instVel * 0.55f
                        controller.lastProgressTimeNs = now
                    }
                    controller.progress = newProgress
                },
                onPinchEnd = {
                    val snap = controller.session != null &&
                        shouldSnapTierSwitch(controller.progress, controller.lastVelocityPerSec)
                    finishTransition(snapToTarget = snap)
                }
            )
    ) {
        val s = controller.session
        val pivot = if (s != null) {
            computeZeroBorderPivot(
                anchorCenterX = s.anchorCenterX,
                targetCenterX = s.targetCenterX,
                anchorCenterY = s.anchorCenterY,
                curCols = s.curCols,
                targetCols = s.targetCols,
                viewportWidth = viewportW.toFloat(),
                viewportHeight = viewportH.toFloat(),
                minEdgePx = minEdgePx()
            )
        } else TransformOrigin.Center

        val bottomIsTarget = s != null && s.targetCols > s.curCols
        val isHandoff = controller.pendingCommit != null
        val primaryZ = when {
            s == null -> 0f
            isHandoff -> 0f
            bottomIsTarget -> 1f
            else -> 0f
        }

        // 缩放与透明度仅在 graphicsLayer lambda 内读取 controller.progress，确保逐帧零重组；
        // 提交接管期（pendingCommit != null）主层以 alpha=1f 置于底层光栅化，覆盖层在 z=2f 遮挡，实现零闪烁切换
        val primaryModifier = Modifier
            .fillMaxSize()
            .zIndex(primaryZ)
            .graphicsLayer {
                if (controller.pendingCommit != null) {
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    return@graphicsLayer
                }
                val active = controller.session ?: return@graphicsLayer
                val transform = computeDualLayerTransforms(
                    active.curCols,
                    active.targetCols,
                    controller.progress
                )
                transformOrigin = pivot
                val sc = if (transform.bottomIsTarget) transform.topScale else transform.bottomScale
                val al = if (transform.bottomIsTarget) transform.topAlpha else transform.bottomAlpha
                scaleX = sc
                scaleY = sc
                alpha = al
            }

        renderGrid(columns, primaryState, primaryEntries, primaryModifier, false)

        if (s != null) {
            val overlayZ = when {
                isHandoff -> 2f
                bottomIsTarget -> 0f
                else -> 1f
            }
            val overlayEntries = remember(s.targetCols, primaryEntries) {
                overlayEntriesForColsNow(s.targetCols)
            }
            val overlayModifier = Modifier
                .fillMaxSize()
                .zIndex(overlayZ)
                .graphicsLayer {
                    if (controller.pendingCommit != null) {
                        scaleX = 1f
                        scaleY = 1f
                        alpha = 1f
                        return@graphicsLayer
                    }
                    val active = controller.session ?: return@graphicsLayer
                    val transform = computeDualLayerTransforms(
                        active.curCols,
                        active.targetCols,
                        controller.progress
                    )
                    transformOrigin = pivot
                    val sc = if (transform.bottomIsTarget) transform.bottomScale else transform.topScale
                    val al = if (transform.bottomIsTarget) transform.bottomAlpha else transform.topAlpha
                    scaleX = sc
                    scaleY = sc
                    alpha = al
                }
            renderGrid(s.targetCols, overlayState, overlayEntries, overlayModifier, true)
        }

        foregroundOverlay(isZoomingNow)
    }
}

/**
 * 触发一次平滑的「从当前列数一键缩放至目标列数（如 16 列点选色块→5 列）」。
 */
internal fun DualLayerPinchController.animateZoomToTier(
    curCols: Int,
    targetCols: Int,
    anchorKey: String,
    anchorCenterX: Float,
    anchorCenterY: Float,
    targetCenterX: Float,
    scope: kotlinx.coroutines.CoroutineScope,
    onColumnsChanged: (Int) -> Unit,
    onZoomingChanged: (Boolean) -> Unit,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
) {
    if (curCols == targetCols || pendingCommit != null) return
    animJob?.cancel()
    animJob = null
    session = DualLayerPinchSession(
        curCols = curCols,
        targetCols = targetCols,
        anchorKey = anchorKey,
        anchorCenterX = anchorCenterX,
        anchorCenterY = anchorCenterY,
        targetCenterX = targetCenterX,
        initialScrollIndex = initialScrollIndex,
        initialScrollOffset = initialScrollOffset
    )
    progress = 0f
    onZoomingChanged(true)
    animJob = scope.launch {
        try {
            Animatable(0f).animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { progress = value }
            pendingCommit = Triple(targetCols, anchorKey, anchorCenterY)
            onColumnsChanged(targetCols)
        } catch (e: CancellationException) {
            if (pendingCommit == null) {
                session = null
                progress = 0f
                onZoomingChanged(false)
            }
            throw e
        } finally {
            animJob = null
        }
    }
}

// ---------------------------------------------------------------------------
// 对外暴露的独立组件：PinchZoomPhotoGrid（含三档分组构建器 + 分级缓存 + @Preview）
// ---------------------------------------------------------------------------

private sealed class PinchGridEntry {
    abstract val key: String
    abstract val type: String

    data class Header(
        val groupKey: String,
        val title: String,
        val headerHeight: Dp
    ) : PinchGridEntry() {
        override val key: String get() = "h:$groupKey"
        override val type: String get() = "h"
    }

    data class Cell(val photo: GalleryPhotoItem) : PinchGridEntry() {
        override val key: String get() = photo.id
        override val type: String get() = "c"
    }
}

private fun buildGalleryEntriesForTier(
    photos: List<GalleryPhotoItem>,
    columns: Int,
    currentYear: Int = LocalDate.now().year
): List<PinchGridEntry> {
    if (photos.isEmpty()) return emptyList()
    val cols = normalizeTierColumns(columns)
    val headerH = tierHeaderHeightFor(cols)
    val out = ArrayList<PinchGridEntry>(photos.size + 32)
    var lastGroupKey: String? = null
    for (p in photos) {
        val gKey = when {
            cols >= 16 -> "%04d".format(p.year)
            cols >= 8 -> "%04d-%02d".format(p.year, p.month)
            else -> "%04d-%02d-%02d".format(p.year, p.month, p.day)
        }
        if (gKey != lastGroupKey) {
            lastGroupKey = gKey
            val loc = if (cols < 8) com.chocay.lumigallery.location.GeoCoder.formatAreaOnly(p.location) else null
            out.add(
                PinchGridEntry.Header(
                    groupKey = gKey,
                    title = formatTierGroupHeaderTitle(gKey, loc, currentYear),
                    headerHeight = headerH
                )
            )
        }
        out.add(PinchGridEntry.Cell(p))
    }
    return out
}

@Composable
fun PinchZoomPhotoGrid(
    photos: List<GalleryPhotoItem>,
    columns: Int, // 仅限 5, 8, 16
    onColumnsChanged: (Int) -> Unit,
    gridState: LazyGridState = rememberLazyGridState(),
    isDraggingFastScroller: Boolean = false,
    onZoomingChanged: (Boolean) -> Unit = {},
    onPhotoClick: (photo: GalleryPhotoItem) -> Unit = {},
    modifier: Modifier = Modifier,
    onPhotoClickWithBounds: ((photo: GalleryPhotoItem, boundsInWindow: Rect) -> Unit)? = null
) {
    val activeCols = normalizeTierColumns(columns)
    val currentYear = remember { LocalDate.now().year }
    val controller = rememberDualLayerPinchController()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current
    val imageLoader = rememberGalleryImageLoader()
    val isFastScrolling = rememberIsFastScrolling(
        gridState = gridState,
        isDraggingFastScroller = isDraggingFastScroller,
        columns = activeCols
    )

    val entriesCache = remember(photos, currentYear) { HashMap<Int, List<PinchGridEntry>>(4) }
    fun entriesForCols(cols: Int): List<PinchGridEntry> =
        entriesCache.getOrPut(cols) { buildGalleryEntriesForTier(photos, cols, currentYear) }

    val primaryEntries = entriesForCols(activeCols)

    var hostWidth by remember { mutableIntStateOf(0) }
    val thumbConfig = remember(hostWidth, context) {
        val w = if (hostWidth > 0) hostWidth else context.resources.displayMetrics.widthPixels
        GalleryThumbConfig.forScreenWidth(w)
    }

    DualLayerPinchHost(
        controller = controller,
        columns = activeCols,
        primaryState = gridState,
        primaryEntries = primaryEntries,
        entryKeyOf = { it.key },
        isHeaderOf = { it is PinchGridEntry.Header },
        overlayEntriesForCols = ::entriesForCols,
        onColumnsChanged = onColumnsChanged,
        onZoomingChanged = onZoomingChanged,
        modifier = modifier.onSizeChanged { hostWidth = it.width },
        renderGrid = { cols, state, entries, layerMod, isOverlay ->
            val gap = tierGapFor(cols)
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                state = state,
                userScrollEnabled = !isOverlay && controller.session == null,
                modifier = layerMod,
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                items(
                    items = entries,
                    key = { it.key },
                    span = { e -> if (e is PinchGridEntry.Cell) GridItemSpan(1) else GridItemSpan(maxLineSpan) },
                    contentType = { e -> if (e is PinchGridEntry.Header) "header_$cols" else "photo_$cols" }
                ) { entry ->
                    when (entry) {
                        is PinchGridEntry.Header -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .progressiveHeaderMotion {
                                        controller.headerTransitionFor(cols).heightFraction
                                    }
                                    .height(entry.headerHeight)
                                    .padding(horizontal = AppSize.pageMargin, vertical = if (cols >= 16) 4.dp else 6.dp),
                                contentAlignment = Alignment.BottomStart
                            ) {
                                Text(
                                    text = entry.title,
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

                        is PinchGridEntry.Cell -> {
                            val photo = entry.photo
                            if (cols >= 16) {
                                // 16 列极简节点树：仅渲染最纯粹的图片/色块与 aspectRatio(1f)
                                val clickHandler = if (!isOverlay) {
                                    Modifier.clickable {
                                        val vis = state.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                                            entries.getOrNull(item.index)?.key == entry.key
                                        }
                                        val cx = if (vis != null) vis.offset.x + vis.size.width * 0.5f else hostWidth * 0.5f
                                        val cy = if (vis != null) vis.offset.y + vis.size.height * 0.5f else 300f
                                        val entries5 = buildGalleryEntriesForTier(photos, 5, currentYear)
                                        val idx5 = entries5.indexOfFirst { it.key == entry.key }
                                        val gap5 = with(density) { tierGapFor(5).toPx() }
                                        val targetCx = estimateCellCenterX(
                                            isHeaderFlags = entries5.map { it is PinchGridEntry.Header },
                                            entryIndex = idx5,
                                            columns = 5,
                                            viewportWidth = hostWidth.toFloat(),
                                            gapPx = gap5
                                        )
                                        controller.animateZoomToTier(
                                            curCols = cols,
                                            targetCols = 5,
                                            anchorKey = entry.key,
                                            anchorCenterX = cx,
                                            anchorCenterY = cy,
                                            targetCenterX = targetCx,
                                            scope = scope,
                                            onColumnsChanged = onColumnsChanged,
                                            onZoomingChanged = onZoomingChanged
                                        )
                                    }
                                } else Modifier
                                GalleryThumbnailCell(
                                    photo = photo,
                                    columns = cols,
                                    config = thumbConfig,
                                    imageLoader = imageLoader,
                                    isFastScrolling = isFastScrolling,
                                    modifier = clickHandler
                                )
                            } else {
                                var bounds by remember { mutableStateOf(Rect.Zero) }
                                GalleryThumbnailCell(
                                    photo = photo,
                                    columns = cols,
                                    config = thumbConfig,
                                    imageLoader = imageLoader,
                                    isFastScrolling = isFastScrolling,
                                    modifier = Modifier
                                        .onGloballyPositioned { coords -> bounds = coords.boundsInWindow() }
                                        .then(
                                            if (!isOverlay) Modifier.clickable {
                                                onPhotoClickWithBounds?.invoke(photo, bounds)
                                                onPhotoClick(photo)
                                            } else Modifier
                                        ),
                                    overlayContent = if (cols < 8 && !photo.videoDurationText.isNullOrBlank()) {
                                        {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(start = 4.dp, bottom = 4.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_badge_video),
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.96f),
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = photo.videoDurationText,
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
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun PinchZoomPhotoGridPreview() {
    val samplePhotos = remember {
        val palette = listOf(
            0x4F7CAC, 0x6D98BA, 0x9CB380, 0xD4A373, 0xC98474,
            0x84A98C, 0x52796F, 0xB5838D, 0x6D6875, 0xE5989B,
            0x457B9D, 0x2A9D8F, 0xE9C46A, 0xF4A261, 0xE76F51
        )
        val locations = listOf("重庆市，两江新区", "重庆市，江北区", "北京市，朝阳区", null)
        buildList {
            var id = 1
            for (y in listOf(2026, 2025, 2024)) {
                for (m in 12 downTo 1) {
                    val count = if (y == 2026) 10 else 9
                    for (k in 0 until count) {
                        val day = ((28 - k * 2).coerceIn(1, 28))
                        val colorHex = (palette[(id + m) % palette.size]).toString(16)
                        add(
                            GalleryPhotoItem(
                                id = "p_$id",
                                uri = "mock://$colorHex/$id",
                                year = y,
                                month = m,
                                day = day,
                                location = locations[(m + k) % locations.size],
                                videoDurationText = if (id % 9 == 0) "00:18" else null
                            )
                        )
                        id++
                    }
                }
            }
        }
    }
    var cols by remember { mutableIntStateOf(5) }
    var zooming by remember { mutableStateOf(false) }

    AppTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppColor.colors.surfaceChrome)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "相册预览 · ${cols}列${if (zooming) " (缩放中)" else ""}",
                    fontSize = AppText.Title,
                    fontWeight = FontWeight.Medium,
                    color = AppColor.colors.text1
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    COL_TIERS.forEach { t ->
                        AppChip(selected = cols == t, onClick = { cols = t }) {
                            Text("${t}列", fontSize = AppText.Micro)
                        }
                    }
                }
            }
            PinchZoomPhotoGrid(
                photos = samplePhotos,
                columns = cols,
                onColumnsChanged = { cols = it },
                onZoomingChanged = { zooming = it },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
