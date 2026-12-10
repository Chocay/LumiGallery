package com.alpher.phototime.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.PhotoRotation
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.RenameTemplate
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch


/** 重命名待执行项：文件路径、旧文件名、用于拟定顺序的拍摄时间 */
data class RenameSample(
    val path: String,
    val oldName: String,
    val shotTime: LocalDateTime? = null
)

internal data class RenameOrderGroup(
    val key: LocalDateTime?,
    val timeLabel: String,
    val items: List<RenameSample>,
    val startIndex: Int
) {
    val draggable: Boolean get() = items.size > 1
}

internal sealed interface RenameDisplayBlock {
    val items: List<RenameSample>
    val startIndex: Int

    data class DraggableGroup(
        val groupIndex: Int,
        val timeLabel: String,
        override val items: List<RenameSample>,
        override val startIndex: Int
    ) : RenameDisplayBlock

    data class FixedBlock(
        val timeRangeLabel: String,
        override val items: List<RenameSample>,
        override val startIndex: Int
    ) : RenameDisplayBlock
}

private val RENAME_GROUP_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val RENAME_GROUP_HMS_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

internal fun formatFixedBlockTimeRange(items: List<RenameSample>): String {
    val first = items.firstOrNull()?.shotTime?.withNano(0)
    val last = items.lastOrNull()?.shotTime?.withNano(0)
    return when {
        first != null && last != null -> when {
            first == last -> first.format(RENAME_GROUP_TIME_FMT)
            first.toLocalDate() == last.toLocalDate() ->
                "${first.format(RENAME_GROUP_TIME_FMT)} ~ ${last.format(RENAME_GROUP_HMS_FMT)}"
            else ->
                "${first.format(RENAME_GROUP_TIME_FMT)} ~ ${last.format(RENAME_GROUP_TIME_FMT)}"
        }
        first != null -> first.format(RENAME_GROUP_TIME_FMT)
        last != null -> last.format(RENAME_GROUP_TIME_FMT)
        else -> "未知时间"
    }
}

internal const val RENAME_PREVIEW_AUTO_EXPAND_LIMIT = 30

internal fun defaultRenameOrderExpanded(
    allowReorder: Boolean,
    totalCount: Int,
    hasDraggableGroup: Boolean
): Boolean = allowReorder && totalCount in 2..RENAME_PREVIEW_AUTO_EXPAND_LIMIT && hasDraggableGroup

/**
 * 把待重命名项目整理成「与当前缩略图列表一致的最终实际顺序」分组：
 * - 按 [newestFirst] 决定不同时间组的先后（降序从新到旧 / 升序从旧到新），空时间兜底沉底；
 * - 相同时间（精确到秒）的照片落在同一时间组内（同占连续网格行），保留勾选/列表先后，仅组内 ≥ 2 项时允许长按拖动调序。
 */
internal fun buildRenameOrderGroups(
    items: List<RenameSample>,
    newestFirst: Boolean = true
): List<RenameOrderGroup> {
    if (items.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<LocalDateTime?, MutableList<RenameSample>>()
    for (item in items) {
        val key = item.shotTime?.withNano(0)
        grouped.getOrPut(key) { ArrayList() }.add(item)
    }
    val sortedEntries = grouped.entries.sortedWith { a, b ->
        val ka = a.key
        val kb = b.key
        when {
            ka == null && kb == null -> 0
            ka == null -> 1
            kb == null -> -1
            newestFirst -> kb.compareTo(ka)
            else -> ka.compareTo(kb)
        }
    }
    var runningIndex = 0
    return sortedEntries.map { (key, list) ->
        val label = key?.format(RENAME_GROUP_TIME_FMT) ?: "未知时间"
        val group = RenameOrderGroup(
            key = key,
            timeLabel = label,
            items = list.toList(),
            startIndex = runningIndex
        )
        runningIndex += list.size
        group
    }
}

/** 合并相邻的「单张不同时间」分组为同一只读虚拟化网格块，不展示单张时间与文件名 */
internal fun buildRenameDisplayBlocks(groups: List<RenameOrderGroup>): List<RenameDisplayBlock> {
    if (groups.isEmpty()) return emptyList()
    val out = ArrayList<RenameDisplayBlock>(groups.size)
    val fixedRun = ArrayList<RenameSample>()
    var fixedStart = 0

    fun flushFixed() {
        if (fixedRun.isNotEmpty()) {
            val snapshot = fixedRun.toList()
            out.add(
                RenameDisplayBlock.FixedBlock(
                    timeRangeLabel = formatFixedBlockTimeRange(snapshot),
                    items = snapshot,
                    startIndex = fixedStart
                )
            )
            fixedRun.clear()
        }
    }

    groups.forEachIndexed { idx, group ->
        if (group.draggable) {
            flushFixed()
            out.add(
                RenameDisplayBlock.DraggableGroup(
                    groupIndex = idx,
                    timeLabel = group.timeLabel,
                    items = group.items,
                    startIndex = group.startIndex
                )
            )
        } else {
            if (fixedRun.isEmpty()) fixedStart = group.startIndex
            fixedRun.addAll(group.items)
        }
    }
    flushFixed()
    return out
}

/**
 * 按拍摄时间批量重命名的对话框（纯白 16dp 圆角确认框 + 46dp 输入框 + 8dp 预设芯片 + 缩略图拖拽调序 + 46dp 按钮）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenameDialog(
    subject: String,
    template: String,
    items: List<RenameSample>,
    skipCount: Int,
    allowReorder: Boolean,
    newestFirst: Boolean = true,
    onTemplate: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (template: String, orderedPaths: List<String>) -> Unit
) {
    val colors = AppColor.colors
    var text by remember { mutableStateOf(template) }
    var groups by remember(items, newestFirst) {
        mutableStateOf(buildRenameOrderGroups(items, newestFirst = newestFirst))
    }
    val orderedItems = remember(groups) { groups.flatMap { it.items } }
    val displayBlocks = remember(groups) { buildRenameDisplayBlocks(groups) }
    val hasDraggableGroup = remember(groups) { groups.any { it.draggable } }
    var orderEditorExpanded by remember(allowReorder, items.size, hasDraggableGroup) {
        mutableStateOf(defaultRenameOrderExpanded(allowReorder, items.size, hasDraggableGroup))
    }

    val parsed = remember(text) { RenameTemplate.parse(text) }
    val err = parsed.exceptionOrNull()?.message

    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "按拍摄时间重命名（${orderedItems.size} 项）"
    ) {
        val sheetExpanded = LocalSheetExpanded.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (sheetExpanded) Modifier.fillMaxHeight() else Modifier)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = sheetExpanded)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "文件名模板",
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text3
                )
                Spacer(Modifier.height(6.dp))
                AppTextField(
                    value = text,
                    onValueChange = { text = it; onTemplate(it) },
                    isError = err != null,
                    placeholder = "IMG_yyyyMMdd_HHmmss",
                    textStyle = AppTnum.primary,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = err,
                        fontSize = AppText.Micro,
                        lineHeight = AppText.MicroLine,
                        color = colors.danger
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    "常用写法",
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text3
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RenameTemplate.PRESETS.forEach { p ->
                        AppChip(
                            selected = text == p,
                            onClick = { text = p; onTemplate(p) }
                        ) {
                            Text(
                                p,
                                style = AppTnum.micro,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (allowReorder && orderedItems.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val headerTitle = when {
                            groups.size == 1 && hasDraggableGroup ->
                                "长按拖动排序"
                            hasDraggableGroup ->
                                "相同时间组内可拖动排序"
                            else ->
                                "顺序预览"
                        }
                        Text(
                            headerTitle,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.text3,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (orderEditorExpanded) "收起 ▴" else "展开 ▾",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontWeight = FontWeight.Normal,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { orderEditorExpanded = !orderEditorExpanded }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    AnimatedVisibility(
                        visible = orderEditorExpanded,
                        enter = fadeIn(tween(150)) + expandVertically(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 400f)
                        ),
                        exit = fadeOut(tween(120)) + shrinkVertically(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 400f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            displayBlocks.forEachIndexed { blockIdx, block ->
                                val blockKey = when (block) {
                                    is RenameDisplayBlock.DraggableGroup -> "d_${block.groupIndex}_${block.timeLabel}"
                                    is RenameDisplayBlock.FixedBlock -> "f_${blockIdx}_${block.startIndex}"
                                }
                                androidx.compose.runtime.key(blockKey) {
                                    when (block) {
                                        is RenameDisplayBlock.DraggableGroup -> {
                                            if (displayBlocks.size > 1) {
                                                Text(
                                                    block.timeLabel,
                                                    color = colors.primary,
                                                    style = AppTnum.micro
                                                )
                                            }
                                            DraggableThumbOrderGrid(
                                                items = block.items,
                                                dragEnabled = true,
                                                showBadges = true,
                                                baseOrderNumber = 1,
                                                onOrderChanged = { next ->
                                                    groups = groups.mapIndexed { idx, g ->
                                                        if (idx == block.groupIndex) g.copy(items = next) else g
                                                    }
                                                }
                                            )
                                        }
                                        is RenameDisplayBlock.FixedBlock -> {
                                            Text(
                                                block.timeRangeLabel,
                                                color = colors.text3,
                                                style = AppTnum.micro
                                            )
                                            DraggableThumbOrderGrid(
                                                items = block.items,
                                                dragEnabled = false,
                                                showBadges = false,
                                                onOrderChanged = {}
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (orderedItems.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "所选项目均缺少拍摄时间，无法重命名",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.danger
                    )
                }
                if (skipCount > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "另有 $skipCount 项缺少拍摄时间，将自动跳过",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        style = AppTnum.secondary,
                        color = colors.text3
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = "重命名",
                    onClick = { onConfirm(text, orderedItems.map { it.path }) },
                    enabled = err == null && orderedItems.isNotEmpty(),
                    style = AppButtonStyle.Primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

internal fun <T> moveReorderItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) return items
    val out = items.toMutableList()
    val moved = out.removeAt(fromIndex)
    out.add(toIndex, moved)
    return out
}

private fun findHitThumbGridItem(
    visible: List<LazyGridItemInfo>,
    pos: Offset,
    insetPx: Float = 0f
): LazyGridItemInfo? =
    visible.firstOrNull { item ->
        val maxInsetX = (item.size.width * 0.25f).coerceAtMost(insetPx)
        val maxInsetY = (item.size.height * 0.25f).coerceAtMost(insetPx)
        pos.x >= item.offset.x + maxInsetX &&
            pos.x <= item.offset.x + item.size.width - maxInsetX &&
            pos.y >= item.offset.y + maxInsetY &&
            pos.y <= item.offset.y + item.size.height - maxInsetY
    }

/**
 * 缩略图拖拽排序网格：长按任意缩略图后拖动即可实时换位，带跟手位移、阴影抬起、相邻让位与边缘自动滚屏。
 */
@Composable
private fun DraggableThumbOrderGrid(
    items: List<RenameSample>,
    dragEnabled: Boolean = true,
    showBadges: Boolean = true,
    baseOrderNumber: Int = 1,
    onOrderChanged: (List<RenameSample>) -> Unit
) {
    val colors = AppColor.colors
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    val cols = 5
    val rowsTotal = (items.size + cols - 1) / cols
    val thumbPx = with(density) { 64.dp.roundToPx().coerceAtLeast(96) }
    val edgeZonePx = with(density) { 42.dp.toPx() }
    val maxScrollPerFramePx = with(density) { 14.dp.toPx() }
    val swapInsetPx = with(density) { 5.dp.toPx() }

    var localOrder by remember { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var settlingKey by remember { mutableStateOf<String?>(null) }
    var grabPointInItem by remember { mutableStateOf(Offset.Zero) }
    var pointerPos by remember { mutableStateOf(Offset.Zero) }
    var lastKnownSlotOffset by remember { mutableStateOf(IntOffset.Zero) }
    var awaitingSwapLayout by remember { mutableStateOf(false) }
    val settleAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val latestOnChanged by rememberUpdatedState(onOrderChanged)

    LaunchedEffect(items, draggingKey, settlingKey) {
        if (draggingKey == null && settlingKey == null) {
            localOrder = items
        }
    }

    LaunchedEffect(localOrder) {
        if (awaitingSwapLayout) {
            withFrameNanos { }
            awaitingSwapLayout = false
        }
    }

    fun currentSlotOffsetFor(key: String): IntOffset {
        val live = gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.offset
        if (live != null) {
            lastKnownSlotOffset = live
            return live
        }
        return lastKnownSlotOffset
    }

    fun currentDragTranslationFor(key: String): Offset {
        val slot = currentSlotOffsetFor(key)
        return Offset(
            x = (pointerPos.x - grabPointInItem.x) - slot.x,
            y = (pointerPos.y - grabPointInItem.y) - slot.y
        )
    }

    fun swapIfNeeded(pos: Offset) {
        if (awaitingSwapLayout) return
        val key = draggingKey ?: return
        val hit = findHitThumbGridItem(gridState.layoutInfo.visibleItemsInfo, pos, swapInsetPx) ?: return
        val hitKey = hit.key as? String ?: return
        if (hitKey == key) return
        val fromIdx = localOrder.indexOfFirst { it.path == key }
        val toIdx = localOrder.indexOfFirst { it.path == hitKey }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return
        awaitingSwapLayout = true
        val next = moveReorderItem(localOrder, fromIdx, toIdx)
        localOrder = next
        latestOnChanged(next)
    }

    fun finishDrag() {
        val key = draggingKey ?: return
        val residual = currentDragTranslationFor(key)
        settlingKey = key
        draggingKey = null
        awaitingSwapLayout = false
        latestOnChanged(localOrder)
        scope.launch {
            settleAnim.snapTo(residual)
            settleAnim.animateTo(
                targetValue = Offset.Zero,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            if (settlingKey == key) {
                settlingKey = null
            }
        }
    }

    LaunchedEffect(draggingKey) {
        if (draggingKey == null) return@LaunchedEffect
        while (isActive && draggingKey != null) {
            withFrameNanos { }
            val vh = gridState.layoutInfo.viewportSize.height.coerceAtLeast(1)
            val py = pointerPos.y
            val speed = when {
                py < edgeZonePx -> -((edgeZonePx - py) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                py > vh - edgeZonePx -> ((py - (vh - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                else -> 0f
            }
            if (speed != 0f) {
                val consumed = gridState.scrollBy(speed)
                if (consumed != 0f) {
                    swapIfNeeded(pointerPos)
                }
            }
        }
    }

    val dragGuard = LocalBottomSheetDragGuard.current
    val sheetExpanded = LocalSheetExpanded.current
    DisposableEffect(draggingKey, dragGuard) {
        if (draggingKey != null && dragGuard != null) {
            dragGuard.onProtectedPointerDown()
            onDispose { dragGuard.onProtectedPointerEnd() }
        } else {
            onDispose { }
        }
    }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxVisibleRows = if (sheetExpanded) 4 else 3
        val visibleRows = rowsTotal.coerceIn(1, maxVisibleRows)
        val cellSide = ((maxWidth - 32.dp) / cols).coerceAtLeast(40.dp)
        val gridHeight = cellSide * visibleRows + 5.dp * (visibleRows - 1) + 12.dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            state = gridState,
            userScrollEnabled = rowsTotal > visibleRows,
            contentPadding = PaddingValues(6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceCard)
                .border(0.5.dp, colors.line, RoundedCornerShape(10.dp))
                .then(
                    if (!dragEnabled) Modifier
                    else Modifier.pointerInput(dragEnabled, baseOrderNumber) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                val hit = findHitThumbGridItem(gridState.layoutInfo.visibleItemsInfo, startOffset)
                                    ?: return@detectDragGesturesAfterLongPress
                                val key = hit.key as? String ?: return@detectDragGesturesAfterLongPress
                                settlingKey = null
                                awaitingSwapLayout = false
                                lastKnownSlotOffset = hit.offset
                                grabPointInItem = Offset(
                                    x = startOffset.x - hit.offset.x,
                                    y = startOffset.y - hit.offset.y
                                )
                                pointerPos = startOffset
                                draggingKey = key
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { change, _ ->
                                if (draggingKey == null) return@detectDragGesturesAfterLongPress
                                change.consume()
                                pointerPos = change.position
                                swapIfNeeded(change.position)
                            },
                            onDragEnd = { finishDrag() },
                            onDragCancel = { finishDrag() }
                        )
                    }
                )
        ) {
            itemsIndexed(localOrder, key = { _, it -> it.path }) { idx, item ->
                val isDragging = draggingKey == item.path
                val isSettling = settlingKey == item.path
                val cardScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.08f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "rename_thumb_scale"
                )
                val cardElevation by animateFloatAsState(
                    targetValue = if (isDragging) 16f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "rename_thumb_elevation"
                )
                val tileMod = when {
                    isDragging -> Modifier
                        .zIndex(2f)
                        .graphicsLayer {
                            val t = currentDragTranslationFor(item.path)
                            translationX = t.x
                            translationY = t.y
                            scaleX = cardScale
                            scaleY = cardScale
                            shadowElevation = cardElevation
                        }
                    isSettling -> Modifier
                        .zIndex(1f)
                        .graphicsLayer {
                            val t = settleAnim.value
                            translationX = t.x
                            translationY = t.y
                            scaleX = cardScale
                            scaleY = cardScale
                            shadowElevation = cardElevation
                        }
                    else -> Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                val badgeText = if (showBadges) formatSelectionBadgeOrder(baseOrderNumber + idx) else null
                RenameThumbTile(
                    item = item,
                    badgeText = badgeText,
                    thumbPx = thumbPx,
                    isDragging = isDragging,
                    modifier = tileMod
                )
            }
        }
    }
}

@Composable
private fun RenameThumbTile(
    item: RenameSample,
    badgeText: String?,
    thumbPx: Int,
    isDragging: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = AppColor.colors
    val ctx = LocalContext.current
    val bmp = rememberImage(item.path, thumbPx, allowLoad = true)
    val imgVer = ImageLoader.versionOf(item.path)
    val rot = remember(item.path, imgVer) { PhotoRotation.of(ctx, item.path) }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.line)
            .then(
                if (isDragging) Modifier.border(2.dp, colors.primary, RoundedCornerShape(8.dp))
                else Modifier
            )
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = item.oldName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = rot.toFloat() }
            )
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .height(16.dp)
                    .clip(CircleShape)
                    .background(if (isDragging) colors.primary else Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = if (badgeText.length >= 2) 3.5.dp else 0.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = if (badgeText.length == 1) 9.5.sp else 8.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}
