package com.chocay.lumigallery.ui.components

import android.os.Build
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.PhotoRotation
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.RenameTemplate
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch


/**
 * 进度弹窗：确定进度的细圆角条，18sp Medium 标题 + 13sp tnum 计数。
 */
@Composable
fun ProgressDialog(
    title: String,
    done: Int,
    total: Int,
    onCancel: (() -> Unit)? = null
) {
    val colors = AppColor.colors
    val safeTotal = total.coerceAtLeast(1)
    val frac = (done.toFloat() / safeTotal).coerceIn(0f, 1f)
    AppAlertDialog(
        onDismissRequest = {},
        title = {
            Text(
                title,
                fontSize = AppText.Title,
                lineHeight = AppText.TitleLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
        },
        text = {
            Column {
                Text(
                    "$done / $safeTotal",
                    style = AppTnum.secondary,
                    color = colors.text2
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = colors.primary,
                    trackColor = colors.line,
                    strokeCap = StrokeCap.Round
                )
            }
        },
        confirmButton = {},
        dismissButton = if (onCancel != null) {
            {
                AppButton(
                    text = "取消",
                    onClick = onCancel,
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        } else null
    )
}

/**
 * 全 app 统一的极简确认对话框：#FFFFFF 底 + 16dp 圆角，标题 18sp Medium、正文 15sp、
 * 底部一行等宽 46dp 按钮（12dp 圆角）。
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null
) {
    val colors = AppColor.colors
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(AppRadius.sheet),
            color = colors.surfaceCard,
            tonalElevation = 0.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 16.dp)
            ) {
                if (title != null) {
                    CompositionLocalProvider(
                        LocalTextStyle provides TextStyle(
                            fontSize = AppText.Title,
                            lineHeight = AppText.TitleLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.text1
                        )
                    ) {
                        title()
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (text != null) {
                    CompositionLocalProvider(
                        LocalTextStyle provides TextStyle(
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            color = colors.text2
                        )
                    ) {
                        text()
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            dismissButton()
                        }
                    }
                    if (confirmButton != null) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}

private val BlockParentVerticalDrag = object : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = Offset(0f, available.y)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        Velocity(0f, available.y)
}

internal class BottomSheetDragGuard {
    var activeProtectedTouches by mutableIntStateOf(0)
        private set
    var suppressDismissUntilUptimeMs by mutableLongStateOf(0L)
        private set
    @Volatile
    var activeWheelTouches: Int = 0
        private set

    fun onProtectedPointerDown() {
        activeProtectedTouches++
    }

    fun onProtectedPointerEnd(nowUptimeMs: Long = SystemClock.uptimeMillis()) {
        activeProtectedTouches = (activeProtectedTouches - 1).coerceAtLeast(0)
        if (activeProtectedTouches == 0) {
            suppressDismissUntilUptimeMs = nowUptimeMs + 300L
        }
    }

    fun onWheelPointerDown() {
        activeWheelTouches++
    }

    fun onWheelPointerEnd() {
        activeWheelTouches = (activeWheelTouches - 1).coerceAtLeast(0)
    }

    val isWheelTouchActive: Boolean get() = activeWheelTouches > 0

    fun clearCooldownIfIdle() {
        if (activeProtectedTouches == 0) {
            suppressDismissUntilUptimeMs = 0L
        }
    }

    fun isLocked(nowUptimeMs: Long = SystemClock.uptimeMillis()): Boolean =
        activeProtectedTouches > 0 || nowUptimeMs < suppressDismissUntilUptimeMs
}

internal val LocalBottomSheetDragGuard = staticCompositionLocalOf<BottomSheetDragGuard?> { null }

/** 抽屉当前是否处于向上展开 / 吸附顶部态（为 true 时内容区填满剩余高度，底部按钮始终钉在最底部） */
val LocalSheetExpanded = staticCompositionLocalOf { false }

/**
 * 保护「日历/时间选择器卡片」整块区域：
 * - 追踪起手落在卡片内部的触摸点并联动抽屉的 `confirmValueChange`；
 * - 拦截卡片内未消费垂直滚动与甩动，阻止 `WheelColumn` / 日历区域拖拽或甩动误触关闭抽屉。
 * 卡片之外的区域不挂此拦截，可正常下拉关闭抽屉。
 */
@Composable
internal fun Modifier.blockSheetDragInsideCard(): Modifier {
    val guard = LocalBottomSheetDragGuard.current
    return this
        .pointerInput(guard) {
            val activeIds = HashSet<PointerId>()
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        var downCount = 0
                        var upCount = 0
                        for (change in event.changes) {
                            if (change.pressed && activeIds.add(change.id)) {
                                downCount++
                            } else if (!change.pressed && activeIds.remove(change.id)) {
                                upCount++
                            }
                        }
                        repeat(downCount) { guard?.onProtectedPointerDown() }
                        repeat(upCount) { guard?.onProtectedPointerEnd() }
                    }
                }
            } finally {
                if (activeIds.isNotEmpty()) {
                    repeat(activeIds.size) { guard?.onProtectedPointerEnd() }
                    activeIds.clear()
                }
            }
        }
        // Main pass 由子到父执行：日历网格/标签等非滚轮区域消费剩余未消费位移，阻止外层抽屉/滚动误拖；
        // 若当前触点在时间滚轮舞台内（isWheelTouchActive），绝不抢先消费未超 touchSlop 的位移，
        // 避免子 LazyColumn 在 Final pass 看到 isConsumed==true 而直接中止滚轮拖拽识别。
        .pointerInput(guard) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    if (guard == null || guard.isWheelTouchActive) continue
                    for (change in event.changes) {
                        if (!change.isConsumed && change.pressed && change.positionChanged()) {
                            change.consume()
                        }
                    }
                }
            }
        }
        .nestedScroll(BlockParentVerticalDrag)
}

/**
 * 保护底部抽屉内的可拖拽/可滚动子区域（如重命名缩略图排序网格）：
 * - 不抢占内部 LazyVerticalGrid 滚动与长按拖拽手势（不消费 Main pass）；
 * - 通过 [LocalBottomSheetDragGuard] 与 [BlockParentVerticalDrag] 防止拖动照片或滚顶时误触关闭整个抽屉。
 */
@Composable
internal fun Modifier.blockSheetDismissInNestedArea(): Modifier {
    val guard = LocalBottomSheetDragGuard.current
    return this
        .pointerInput(guard) {
            val activeIds = HashSet<PointerId>()
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        var downCount = 0
                        var upCount = 0
                        for (change in event.changes) {
                            if (change.pressed && activeIds.add(change.id)) {
                                downCount++
                            } else if (!change.pressed && activeIds.remove(change.id)) {
                                upCount++
                            }
                        }
                        repeat(downCount) { guard?.onProtectedPointerDown() }
                        repeat(upCount) { guard?.onProtectedPointerEnd() }
                    }
                }
            } finally {
                if (activeIds.isNotEmpty()) {
                    repeat(activeIds.size) { guard?.onProtectedPointerEnd() }
                    activeIds.clear()
                }
            }
        }
        .nestedScroll(BlockParentVerticalDrag)
}

/**
 * 底部悬浮栏向抽屉连续拖出的实时桥接状态：
 * 用户在底栏按钮（「复制 / 重命名 / 设置时间」）按住并上滑时，立即挂载对应抽屉并 1:1 跟随手指向上拖出；
 * 松手时根据位移与速度自动补完展开或回落关闭。
 */
class SheetPullBridge {
    var activeDragging by mutableStateOf(false)
    var hasLiveControl by mutableStateOf(false)
    var pulledPx by mutableFloatStateOf(0f)
    var releaseVelocityY by mutableFloatStateOf(0f)

    fun beginDrag() {
        pulledPx = 0f
        releaseVelocityY = 0f
        hasLiveControl = true
        activeDragging = true
    }

    fun updatePull(px: Float) {
        pulledPx = px.coerceAtLeast(0f)
    }

    fun endDrag(velocityY: Float) {
        releaseVelocityY = velocityY
        activeDragging = false
    }

    fun handoffToSheet() {
        hasLiveControl = false
        activeDragging = false
        pulledPx = 0f
        releaseVelocityY = 0f
    }

    fun reset() {
        hasLiveControl = false
        activeDragging = false
        pulledPx = 0f
        releaseVelocityY = 0f
    }
}

/** 抽屉「滚动到顶后再二次下滑才能收起」共享手势状态 */
internal class TwoStepSheetScrollState {
    var gestureScrolledChild by mutableStateOf(false)
    var gesturePullingSheet by mutableStateOf(false)
}

internal fun Modifier.twoStepSheetPointerReset(
    scrollState: TwoStepSheetScrollState,
    key: Any? = Unit,
    onPointerDown: () -> Unit = {}
): Modifier = pointerInput(key, scrollState) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.pressed && !it.previousPressed }) {
                scrollState.gestureScrolledChild = false
                scrollState.gesturePullingSheet = false
                onPointerDown()
            }
        }
    }
}

/**
 * 全应用统一的抽屉二次下滑 NestedScroll 协调器（供 AppBottomSheet 与地图足迹筛选抽屉共用）：
 * - 内部滚动区域未到顶时，下滑仅回滚内容并在触顶瞬间停住；
 * - 仅当内容原本处于顶部（未消费子滚动），再次下滑才会接管抽屉收起；
 * - 正常上滑滚动列表内容时绝不联动拉高抽屉，仅回退同一次手势产生的下拉收缩量。
 */
@Composable
internal fun rememberTwoStepSheetNestedScroll(
    scrollState: TwoStepSheetScrollState,
    isLocked: () -> Boolean = { false },
    isChildAtTop: () -> Boolean = { true },
    hasPendingSheetDrag: () -> Boolean = { false },
    onRecoverPullUp: (deltaUp: Float) -> Float = { 0f },
    onPullDownSheet: (deltaDown: Float) -> Float = { 0f },
    onSettle: (velocityY: Float) -> Boolean = { false }
): NestedScrollConnection {
    val latestLocked by rememberUpdatedState(isLocked)
    val latestAtTop by rememberUpdatedState(isChildAtTop)
    val latestPending by rememberUpdatedState(hasPendingSheetDrag)
    val latestRecoverUp by rememberUpdatedState(onRecoverPullUp)
    val latestPullDown by rememberUpdatedState(onPullDownSheet)
    val latestSettle by rememberUpdatedState(onSettle)

    return remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (latestLocked() || source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f && (scrollState.gesturePullingSheet || latestPending())) {
                    val consumedUp = latestRecoverUp(-available.y)
                    if (consumedUp > 0.01f) return Offset(0f, -consumedUp)
                } else if (available.y > 0f &&
                    !scrollState.gestureScrolledChild &&
                    scrollState.gesturePullingSheet
                ) {
                    val consumedDown = latestPullDown(available.y)
                    if (consumedDown > 0.01f) return Offset(0f, consumedDown)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (latestLocked() || source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.y != 0f) {
                    scrollState.gestureScrolledChild = true
                    scrollState.gesturePullingSheet = false
                    return Offset.Zero
                }
                if (available.y > 0f && !scrollState.gestureScrolledChild && latestAtTop()) {
                    val consumedDown = latestPullDown(available.y)
                    if (consumedDown > 0.01f) {
                        scrollState.gesturePullingSheet = true
                        return Offset(0f, consumedDown)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (latestLocked()) return Velocity.Zero
                if (scrollState.gesturePullingSheet || latestPending()) {
                    val handled = latestSettle(available.y)
                    scrollState.gesturePullingSheet = false
                    scrollState.gestureScrolledChild = false
                    if (handled) return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (latestLocked()) return Velocity.Zero
                val wasPulling = scrollState.gesturePullingSheet
                scrollState.gestureScrolledChild = false
                scrollState.gesturePullingSheet = false
                if (wasPulling || latestPending()) {
                    if (latestSettle(available.y)) return available
                }
                return Velocity.Zero
            }
        }
    }
}

/**
 * 全应用统一的底部抽屉（Bottom Sheet）：
 * - 顶部圆角自动对齐手机物理屏幕 R 角（API 31+ `Display.getRoundedCorner`，兜底 `30.dp`）；
 * - 标题严格居中，右侧复用多选顶栏关闭图标；
 * - 支持两档交互：默认紧凑态（按内容自适应，上限 78% 屏高）⇄ 上滑吸附顶部态（紧贴状态栏下方，
 *   内部相册列表/重命名缩略图等滚动区随面板同步放大，底部操作按钮始终固定在最底部）；
 * - 支持传入 [pullBridge] 实现从底栏按钮向上 1:1 实时跟手拖出。
 */
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    title: String,
    allowTallCompact: Boolean = false,
    pullBridge: SheetPullBridge? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    bottomButtons: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppColor.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val sheetCorner = rememberSheetCornerRadius()
    val dragGuard = remember { BottomSheetDragGuard() }
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    val sheetScrollState = remember { TwoStepSheetScrollState() }
    var gestureStartExpand by remember { mutableFloatStateOf(0f) }

    val openProgress = remember { Animatable(0f) }
    val expandFraction = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var naturalCompactPx by remember { mutableFloatStateOf(0f) }
    var compactMaxPx by remember { mutableFloatStateOf(0f) }
    var topSnappedPx by remember { mutableFloatStateOf(0f) }
    var dismissing by remember { mutableStateOf(false) }

    fun currentExpandSpanPx(): Float {
        val base = if (naturalCompactPx > 1f) minOf(naturalCompactPx, compactMaxPx) else compactMaxPx
        return (topSnappedPx - base).coerceAtLeast(1f)
    }

    fun canExpandMore(): Boolean = currentExpandSpanPx() > with(density) { 24.dp.toPx() }

    val barMetrics = rememberFloatingBarMetrics()
    val morphFromBar = pullBridge != null
    val barHeightPx = with(density) { barMetrics.barHeight.toPx() }

    LaunchedEffect(Unit) {
        if (pullBridge?.hasLiveControl != true) {
            openProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 460f)
            )
        }
    }

    var sawLivePull by remember { mutableStateOf(false) }
    LaunchedEffect(pullBridge?.activeDragging) {
        val bridge = pullBridge ?: return@LaunchedEffect
        if (bridge.activeDragging) {
            sawLivePull = true
            return@LaunchedEffect
        }
        if (!sawLivePull) return@LaunchedEffect
        sawLivePull = false
        val targetH = if (naturalCompactPx > 1f) naturalCompactPx else with(density) { 320.dp.toPx() }
        val liveSpan = (targetH - barHeightPx).coerceAtLeast(with(density) { 140.dp.toPx() })
        val pulled = bridge.pulledPx
        val vy = bridge.releaseVelocityY
        val shouldOpen = vy < -500f || (vy <= 350f && pulled >= minOf(liveSpan * 0.28f, with(density) { 105.dp.toPx() }))
        val startFrac = (pulled / liveSpan).coerceIn(0f, 1f)
        openProgress.snapTo(startFrac)
        if (shouldOpen && canExpandMore() && pulled > liveSpan) {
            val span = currentExpandSpanPx()
            expandFraction.snapTo(((pulled - liveSpan) / span).coerceIn(0f, 1f))
        }
        bridge.handoffToSheet()
        if (shouldOpen) {
            scope.launch {
                openProgress.animateTo(
                    targetValue = 1f,
                    initialVelocity = if (vy < 0f && liveSpan > 1f) (-vy / liveSpan).coerceAtMost(8f) else 0f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 440f)
                )
            }
            if (expandFraction.value > 0f) {
                val span = currentExpandSpanPx()
                val targetExp = (resolveSheetSnapTarget(
                    currentPx = expandFraction.value * span,
                    velocityY = vy,
                    minPx = 0f,
                    defaultPx = 0f,
                    maxPx = span
                ) / span).coerceIn(0f, 1f)
                scope.launch {
                    expandFraction.animateTo(
                        targetValue = targetExp,
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
                    )
                }
            }
        } else {
            dismissing = true
            scope.launch {
                openProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                )
                latestDismiss()
            }
        }
    }

    fun dismissWithAnimation() {
        if (dismissing) return
        dismissing = true
        scope.launch {
            openProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            )
            latestDismiss()
        }
    }

    fun applyVerticalDrag(deltaY: Float) {
        if (dismissing || dragGuard.isLocked()) return
        val span = currentExpandSpanPx()
        if (deltaY < 0f) {
            // 向上拖：先收回任何下拉位移，再平滑展开至吸附顶部
            var rem = -deltaY
            if (dragOffsetY.value > 0f) {
                val reduce = minOf(rem, dragOffsetY.value)
                val nextDrag = (dragOffsetY.value - reduce).coerceAtLeast(0f)
                scope.launch { dragOffsetY.snapTo(nextDrag) }
                rem -= reduce
            }
            if (rem > 0f && canExpandMore() && expandFraction.value < 1f) {
                val nextExp = (expandFraction.value + rem / span).coerceIn(0f, 1f)
                scope.launch { expandFraction.snapTo(nextExp) }
            }
        } else if (deltaY > 0f) {
            // 向下拖：先从吸附顶部退回默认紧凑态，再继续下拉关闭
            var rem = deltaY
            if (expandFraction.value > 0f) {
                val expPx = expandFraction.value * span
                val reduce = minOf(rem, expPx)
                val nextExp = ((expPx - reduce) / span).coerceIn(0f, 1f)
                scope.launch { expandFraction.snapTo(nextExp) }
                rem -= reduce
            }
            if (rem > 0f) {
                val nextDrag = (dragOffsetY.value + rem).coerceAtLeast(0f)
                scope.launch { dragOffsetY.snapTo(nextDrag) }
            }
        }
    }

    fun settleAfterDrag(velocityY: Float) {
        if (dismissing) return
        val h = sheetHeightPx.coerceAtLeast(with(density) { 260.dp.toPx() })
        if (dragOffsetY.value > 0f) {
            val shouldDismiss = !dragGuard.isLocked() && (dragOffsetY.value > h * 0.22f || velocityY > 900f)
            if (shouldDismiss) {
                dismissing = true
                scope.launch {
                    val targetY = (h - dragOffsetY.value).coerceAtLeast(0f) + dragOffsetY.value
                    dragOffsetY.animateTo(
                        targetValue = targetY,
                        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                    )
                    latestDismiss()
                }
            } else {
                scope.launch {
                    dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 460f)
                    )
                }
            }
            return
        }
        if (canExpandMore()) {
            val targetExpand = when {
                velocityY < -650f -> 1f
                velocityY > 650f -> 0f
                else -> if (expandFraction.value >= 0.38f) 1f else 0f
            }
            scope.launch {
                expandFraction.animateTo(
                    targetValue = targetExpand,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
                )
            }
        }
    }

    val sheetNestedScroll = rememberTwoStepSheetNestedScroll(
        scrollState = sheetScrollState,
        isLocked = { dismissing || dragGuard.isLocked() },
        hasPendingSheetDrag = {
            dragOffsetY.value > 0f || (expandFraction.value > 0.001f && expandFraction.value < 0.999f)
        },
        onRecoverPullUp = { deltaUp ->
            var consumed = 0f
            if (dragOffsetY.value > 0f) {
                val reduce = minOf(deltaUp, dragOffsetY.value)
                val next = (dragOffsetY.value - reduce).coerceAtLeast(0f)
                scope.launch { dragOffsetY.snapTo(next) }
                consumed += reduce
            }
            val rem = deltaUp - consumed
            if (rem > 0f && sheetScrollState.gesturePullingSheet && expandFraction.value < gestureStartExpand - 0.001f) {
                val span = currentExpandSpanPx()
                val remainingPx = (gestureStartExpand - expandFraction.value) * span
                val take = minOf(rem, remainingPx)
                val nextExp = (expandFraction.value + take / span).coerceIn(0f, gestureStartExpand)
                scope.launch { expandFraction.snapTo(nextExp) }
                consumed += take
            }
            consumed
        },
        onPullDownSheet = { deltaDown ->
            applyVerticalDrag(deltaDown)
            deltaDown
        },
        onSettle = { velocityY ->
            settleAfterDrag(velocityY)
            true
        }
    )

    val headerDragState = rememberDraggableState { delta ->
        applyVerticalDrag(delta)
    }

    // 直接作为全屏沉浸式 Window 内浮层渲染（不创建单独的 floating Dialog 窗口）：
    // - 彻底避免 floating Dialog 被系统向下偏移状态栏高度而裁切底部按钮的问题；
    // - 全屏暗化遮罩从像素 y=0（状态栏与挖孔区）覆盖到屏幕最底端，与主页面无缝同步变暗；
    // - WindowInsets.statusBars / navigationBars / ime 100% 精准生效，底部按钮始终完整可见。
    BackHandler { dismissWithAnimation() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f)
    ) {
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val defaultCompactMaxH = (maxHeight - imeBottom - statusTop - 72.dp)
            .coerceAtMost(maxHeight * 0.78f)
            .coerceAtLeast(260.dp)
        // 吸顶态顶边紧贴系统状态栏下沿，完整覆盖应用顶栏而不侵入状态栏
        val topSnappedH = (maxHeight - imeBottom - statusTop)
            .coerceAtLeast(defaultCompactMaxH)
        val compactMaxH by animateDpAsState(
            targetValue = if (allowTallCompact) topSnappedH else defaultCompactMaxH,
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
            label = "sheetCompactMaxH"
        )

        compactMaxPx = with(density) { compactMaxH.toPx() }
        topSnappedPx = with(density) { topSnappedH.toPx() }

        val pullingLive = pullBridge?.hasLiveControl == true
        val liveCompactH = if (naturalCompactPx > 1f) naturalCompactPx else with(density) { 320.dp.toPx() }
        val liveSpan = if (morphFromBar) {
            (liveCompactH - barHeightPx).coerceAtLeast(with(density) { 140.dp.toPx() })
        } else {
            sheetHeightPx.coerceAtLeast(with(density) { 260.dp.toPx() })
        }
        val visualOpen = if (pullingLive) {
            (pullBridge!!.pulledPx / liveSpan).coerceIn(0f, 1f)
        } else {
            openProgress.value.coerceIn(0f, 1f)
        }
        val expFrac = if (pullingLive && canExpandMore() && pullBridge!!.pulledPx > liveSpan) {
            ((pullBridge.pulledPx - liveSpan) / currentExpandSpanPx()).coerceIn(0f, 1f)
        } else {
            expandFraction.value.coerceIn(0f, 1f)
        }
        val sheetExpanded = expFrac > 0.001f
        val baseCompactDp = if (naturalCompactPx > 1f) {
            with(density) { naturalCompactPx.toDp() }.coerceAtMost(compactMaxH)
        } else {
            compactMaxH
        }
        val expandedHeightDp = lerpDp(baseCompactDp, topSnappedH, expFrac)

        val dragFrac = if (sheetHeightPx > 1f) {
            (dragOffsetY.value / sheetHeightPx).coerceIn(0f, 1f)
        } else 0f
        val scrimProgress = (visualOpen * (1f - dragFrac)).coerceIn(0f, 1f)
        val scrimColor = if (colors.isDark) {
            Color.Black.copy(alpha = 0.62f * scrimProgress)
        } else {
            Color(0xFF0C0E12).copy(alpha = 0.44f * scrimProgress)
        }

        // 1) 全屏均匀暗化遮罩（覆盖状态栏与抽屉上方全部区域，点击空白关闭）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { dismissWithAnimation() }
                )
        )

        // 2) 底部抽屉本体（若从底栏拖出/点击打开，复用悬浮液态玻璃胶囊→抽屉连续形变；其余入口从底部滑出）
        val outerHPad = if (morphFromBar) lerpDp(barMetrics.horizontalMargin, 0.dp, visualOpen) else 0.dp
        val outerBotPad = if (morphFromBar) lerpDp(barMetrics.bottomMargin, 0.dp, visualOpen) else 0.dp
        val topCorner = if (morphFromBar) lerpDp(barMetrics.cornerRadius, sheetCorner, visualOpen) else sheetCorner
        val botCorner = if (morphFromBar) lerpDp(barMetrics.cornerRadius, 0.dp, visualOpen) else 0.dp
        val sheetShape = RoundedCornerShape(
            topStart = topCorner,
            topEnd = topCorner,
            bottomStart = botCorner,
            bottomEnd = botCorner
        )
        val preMeasuringMorph = morphFromBar && naturalCompactPx <= 1f
        val morphHeightMod = when {
            sheetExpanded -> Modifier.height(expandedHeightDp)
            morphFromBar && !preMeasuringMorph && visualOpen < 0.999f ->
                Modifier.height(lerpDp(barMetrics.barHeight, baseCompactDp, visualOpen))
            else -> Modifier.heightIn(max = compactMaxH)
        }
        val morphContainerAlpha = when {
            preMeasuringMorph -> 0f
            morphFromBar -> (visualOpen / 0.06f).coerceIn(0f, 1f)
            else -> 1f
        }
        val morphContentAlpha = if (morphFromBar) ((visualOpen - 0.08f) / 0.55f).coerceIn(0f, 1f) else 1f
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = outerHPad, end = outerHPad, bottom = outerBotPad)
                .imePadding()
        ) {
            LiquidGlassSurface(
                shape = sheetShape,
                shadowElevation = if (morphFromBar) lerpDp(barMetrics.shadowElevation, 16.dp, visualOpen) else 16.dp,
                solidBackground = colors.surfaceChrome,
                glassFraction = if (morphFromBar) (1f - visualOpen * 0.92f) else 0f,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(morphHeightMod)
                    .onSizeChanged { sz ->
                        sheetHeightPx = sz.height.toFloat()
                        if (!sheetExpanded && !dismissing && (!morphFromBar || preMeasuringMorph || visualOpen >= 0.999f)) {
                            naturalCompactPx = sz.height.toFloat()
                        }
                    }
                    .graphicsLayer {
                        alpha = morphContainerAlpha
                        val slideFromBottom = if (morphFromBar) 0f else {
                            (1f - visualOpen) * (if (sheetHeightPx > 1f) sheetHeightPx else size.height)
                        }
                        translationY = slideFromBottom + dragOffsetY.value
                    }
                    .nestedScroll(sheetNestedScroll)
                    .twoStepSheetPointerReset(sheetScrollState, key = dragGuard) {
                        gestureStartExpand = expandFraction.value
                        dragGuard.clearCooldownIfIdle()
                    }
            ) {
                CompositionLocalProvider(
                    LocalBottomSheetDragGuard provides dragGuard,
                    LocalSheetExpanded provides sheetExpanded
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = morphContentAlpha }
                            .navigationBarsPadding()
                    ) {
                        // 顶部把手 + 居中标题栏（支持上拉吸附顶部 / 下拉收起关闭）
                        AppSheetHeader(
                            title = title,
                            onClose = { dismissWithAnimation() },
                            leadingAction = leadingAction,
                            modifier = Modifier.draggable(
                                orientation = Orientation.Vertical,
                                state = headerDragState,
                                onDragStopped = { vel -> settleAfterDrag(vel) }
                            )
                        )
                        Spacer(Modifier.height(6.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = sheetExpanded)
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    bottom = if (bottomButtons == null) 18.dp else 0.dp
                                ),
                            content = content
                        )
                        if (bottomButtons != null) {
                            Spacer(Modifier.height(36.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                                content = bottomButtons
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 所有底部抽屉共用的顶部把手与标题栏组件（居中标题 + 左扩展操作 + 右侧关闭） */
@Composable
internal fun AppSheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    leadingAction: (@Composable () -> Unit)? = null
) {
    val colors = AppColor.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.grabber)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 8.dp)
        ) {
            if (leadingAction != null) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                    leadingAction()
                }
            }
            Text(
                text = title,
                fontSize = AppText.Title,
                lineHeight = AppText.TitleLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 48.dp)
            )
            AppTopBarIconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "关闭",
                    modifier = Modifier.size(AppSize.topBarIcon)
                )
            }
        }
    }
}

/** 时间对话框要编辑哪一项：详情页把"拍摄/修改"拆成了两个入口 */
enum class TimePart { BOTH, SHOT, MODIFY }

/**
 * 当用户勾选「使用推算时间」或填写/选择了拍摄时间时，决定是否自动帮用户勾上「跟随拍摄时间」：
 * - 仅在同时显示修改时间、尚未开启跟随、用户未主动取消跟随且未手动填过修改时间时自动勾选。
 */
internal fun shouldAutoEnableFollowShot(
    showModify: Boolean,
    currentlyFollowing: Boolean,
    userDismissedFollow: Boolean,
    modifyText: String
): Boolean = showModify && !currentlyFollowing && !userDismissedFollow && modifyText.isBlank()

/**
 * 时间编辑半屏面板（Bottom Sheet）：
 * - 复用 [DateTimePickerField] 提供手动输入、智能粘贴、内嵌日历图标展开/收起及 292.dp 严格等高日历/滚轮
 * - 支持单张设置拍摄/修改时间，以及批量设置双栏时间（含「使用推算时间」「跟随拍摄时间」快捷按钮）
 * - 双态校验：格式或日历日期非法 → 硬拦截（红框 + `#C42B2B` 提示 + 禁用确定）；修改时间早于拍摄时间 / 格式限制 → 软警示（`#B85D00` 提示但不阻断提交）
 */
@Composable
fun TimeEditorDialog(
    title: String,
    subject: String = "",
    field: TimePart = TimePart.BOTH,
    isBatch: Boolean = false,
    hint: String = "",
    guessFill: String? = null,
    followFill: String? = null,
    guessNote: String? = null,
    warning: String? = null,
    initialShot: String,
    initialModify: String,
    pullBridge: SheetPullBridge? = null,
    onDismiss: () -> Unit,
    onConfirm: (LocalDateTime?, LocalDateTime?, Boolean, Boolean, Boolean) -> Unit
) {
    val colors = AppColor.colors
    var shotText by remember { mutableStateOf(initialShot) }
    var modifyText by remember { mutableStateOf(initialModify) }
    var followShot by remember { mutableStateOf(false) }
    var userDismissedFollowShot by remember { mutableStateOf(false) }
    var useGuess by remember { mutableStateOf(false) }
    var stepByOneSecond by remember(isBatch) { mutableStateOf(false) }

    val showShot = field != TimePart.MODIFY
    val showModify = field != TimePart.SHOT

    var shotExpanded by remember(field, isBatch) { mutableStateOf(false) }
    var modifyExpanded by remember(field, isBatch) { mutableStateOf(false) }

    val shotModeDynamic = isBatch && useGuess
    val modifyModeDynamic = isBatch && followShot
    val shotActiveInput = showShot && !shotModeDynamic
    val modifyActiveInput = showModify && !modifyModeDynamic

    val parsedShot: LocalDateTime? = remember(shotText, shotActiveInput) {
        if (!shotActiveInput || shotText.isBlank()) null else DateTimeSmartParser.parse(shotText)
    }
    val parsedModify: LocalDateTime? = remember(modifyText, modifyActiveInput) {
        if (!modifyActiveInput || modifyText.isBlank()) null else DateTimeSmartParser.parse(modifyText)
    }

    val shotInvalid = shotActiveInput && shotText.isNotBlank() && parsedShot == null
    val modifyInvalid = modifyActiveInput && modifyText.isNotBlank() && parsedModify == null
    val hasFormatError = shotInvalid || modifyInvalid

    val nowDt = remember { LocalDateTime.now().withNano(0) }
    val shotBaseline: LocalDateTime? = remember(parsedShot, followFill, initialShot) {
        parsedShot
            ?: followFill?.let { DateTimeSmartParser.parse(it) }
            ?: initialShot.takeIf { it.isNotBlank() }?.let { DateTimeSmartParser.parse(it) }
    }
    val shotFallback = remember(parsedShot, guessFill, nowDt) {
        parsedShot ?: guessFill?.let { DateTimeSmartParser.parse(it) } ?: nowDt
    }
    val modifyFallback = remember(parsedModify, followFill, shotBaseline, nowDt) {
        parsedModify ?: followFill?.let { DateTimeSmartParser.parse(it) } ?: shotBaseline ?: nowDt
    }

    // 软警示：修改时间早于拍摄时间基准（不阻断提交）
    val isModifyEarlier = showModify &&
        parsedModify != null &&
        shotBaseline != null &&
        parsedModify.isBefore(shotBaseline)

    val shotQuickAction = remember(isBatch, guessFill, guessNote, shotFallback, stepByOneSecond) {
        if (isBatch) {
            DateTimeQuickAction(
                label = "使用推算时间",
                targetDateTime = shotFallback,
                explanation = ""
            )
        } else {
            val dt = guessFill?.let { DateTimeSmartParser.parse(it) } ?: shotFallback
            DateTimeQuickAction(
                label = "使用推算时间",
                targetDateTime = dt,
                explanation = if (!guessNote.isNullOrBlank()) "已使用推算时间：$guessNote"
                else "已使用推算时间：${DateTimeSmartParser.format(dt)}"
            )
        }
    }

    val modifyQuickAction = remember(isBatch, parsedShot, followFill, modifyFallback, stepByOneSecond) {
        if (isBatch) {
            DateTimeQuickAction(
                label = "跟随拍摄时间",
                targetDateTime = modifyFallback,
                explanation = ""
            )
        } else {
            val dt = parsedShot ?: followFill?.let { DateTimeSmartParser.parse(it) } ?: modifyFallback
            DateTimeQuickAction(
                label = "跟随拍摄时间",
                targetDateTime = dt,
                explanation = "已跟随拍摄时间：${DateTimeSmartParser.format(dt)}"
            )
        }
    }

    fun maybeAutoFollowShot(explicitShotStr: String? = null) {
        if (!shouldAutoEnableFollowShot(showModify, followShot, userDismissedFollowShot, modifyText)) return
        if (isBatch) {
            followShot = true
            modifyText = ""
            modifyExpanded = false
        } else {
            val targetStr = explicitShotStr
                ?: parsedShot?.let { DateTimeSmartParser.format(it) }
                ?: followFill
            if (!targetStr.isNullOrBlank()) {
                followShot = true
                modifyText = targetStr
                modifyExpanded = false
            }
        }
    }

    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
        allowTallCompact = shotExpanded || modifyExpanded,
        pullBridge = pullBridge,
        bottomButtons = {
            AppButton(
                text = "取消",
                onClick = onDismiss,
                style = AppButtonStyle.Secondary,
                modifier = Modifier.weight(1f)
            )
            AppButton(
                text = "确定",
                onClick = {
                    if (!hasFormatError) {
                        val outShot = if (shotActiveInput) parsedShot else null
                        val outModify = if (modifyActiveInput) parsedModify else null
                        onConfirm(outShot, outModify, followShot, useGuess, isBatch && stepByOneSecond)
                    }
                },
                enabled = !hasFormatError,
                style = AppButtonStyle.Primary,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        val sheetExpanded = LocalSheetExpanded.current
        val bodyScrollState = rememberScrollState()
        LaunchedEffect(modifyExpanded) {
            if (modifyExpanded) {
                delay(140L)
                bodyScrollState.animateScrollTo(bodyScrollState.maxValue)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (sheetExpanded) Modifier.fillMaxHeight() else Modifier)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = sheetExpanded)
                    .verticalScroll(bodyScrollState)
            ) {
                if (subject.isNotBlank()) {
                    Text(
                        subject,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.text3,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (showShot) {
                    DateTimePickerField(
                        label = if (field == TimePart.BOTH) "拍摄时间" else null,
                        labelTrailing = if (isBatch) {
                            { widthMod ->
                                AppSelectablePill(
                                    selected = stepByOneSecond,
                                    onClick = { stepByOneSecond = !stepByOneSecond },
                                    modifier = widthMod,
                                    height = 30.dp,
                                    shape = RoundedCornerShape(9.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    surface = AppSelectSurface.OnChrome,
                                    textStyle = AppTnum.micro
                                ) {
                                    Text(
                                        text = "按序递进1秒",
                                        fontSize = AppText.Micro,
                                        lineHeight = AppText.MicroLine,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else null,
                        text = if (shotModeDynamic) {
                            if (stepByOneSecond) {
                                guessFill ?: "以最早推算时间起按序递进 1 秒"
                            } else {
                                "使用各自对应的推算时间"
                            }
                        } else shotText,
                        onTextChange = { next ->
                            shotText = next
                            if (!isBatch && useGuess && next != guessFill) useGuess = false
                            if (next.isNotBlank()) {
                                val parsedStr = DateTimeSmartParser.parse(next)?.let { DateTimeSmartParser.format(it) }
                                if (isBatch || parsedStr != null) {
                                    maybeAutoFollowShot(parsedStr)
                                }
                            }
                        },
                        parsedDateTime = parsedShot,
                        fallbackDateTime = shotFallback,
                        isError = shotInvalid,
                        errorText = if (shotInvalid) "时间格式或日期无效，请输入 YYYY-MM-DD HH:MM:SS" else null,
                        softWarningText = if (!shotInvalid && !warning.isNullOrBlank()) warning else null,
                        infoNoticeText = when {
                            !isBatch -> "部分相册以拍摄时间作为照片排序的时间线"
                            stepByOneSecond && useGuess -> "以照片中推算时间最小的为基准按序递进"
                            stepByOneSecond -> "以填写时间为基准开始按序递进"
                            else -> null
                        },
                        highlightInfoNotice = isBatch && stepByOneSecond,
                        pickerExpanded = shotExpanded,
                        onToggleExpanded = {
                            val next = !shotExpanded
                            shotExpanded = next
                            if (next && showModify) modifyExpanded = false
                        },
                        enabled = !shotModeDynamic,
                        quickAction = shotQuickAction,
                        quickActionEnabled = isBatch || guessFill != null,
                        quickActionSelected = useGuess,
                        onQuickActionClick = {
                            if (isBatch) {
                                useGuess = !useGuess
                                if (useGuess) {
                                    shotText = ""
                                    shotExpanded = false
                                    maybeAutoFollowShot()
                                }
                            } else if (guessFill != null) {
                                useGuess = !useGuess
                                shotText = if (useGuess) guessFill else initialShot
                                if (useGuess) maybeAutoFollowShot(guessFill)
                            }
                        },
                        onPickedDateTime = { dt ->
                            val formatted = DateTimeSmartParser.format(dt)
                            shotText = formatted
                            if (!isBatch && useGuess) useGuess = false
                            maybeAutoFollowShot(formatted)
                        }
                    )
                }

                if (field == TimePart.BOTH) Spacer(Modifier.height(12.dp))

                if (showModify) {
                    DateTimePickerField(
                        label = if (field == TimePart.BOTH) "修改时间" else null,
                        text = if (modifyModeDynamic) "跟随各自对应的拍摄时间" else modifyText,
                        onTextChange = { next ->
                            modifyText = next
                            if (next.isNotBlank()) userDismissedFollowShot = true
                            if (!isBatch && followShot && next != followFill) followShot = false
                        },
                        parsedDateTime = parsedModify,
                        fallbackDateTime = modifyFallback,
                        isError = modifyInvalid,
                        errorText = if (modifyInvalid) "时间格式或日期无效，请输入 YYYY-MM-DD HH:MM:SS" else null,
                        softWarningText = if (!modifyInvalid && isModifyEarlier) {
                            "修改时间早于拍摄时间，请检查后无误再提交。"
                        } else null,
                        infoNoticeText = if (!isBatch) "部分相册以修改时间作为照片排序的时间线" else null,
                        pickerExpanded = modifyExpanded,
                        onToggleExpanded = {
                            val next = !modifyExpanded
                            modifyExpanded = next
                            if (next && showShot) shotExpanded = false
                        },
                        enabled = !modifyModeDynamic,
                        quickAction = modifyQuickAction,
                        quickActionEnabled = isBatch || followFill != null || parsedShot != null,
                        quickActionSelected = followShot,
                        onQuickActionClick = {
                            if (isBatch) {
                                val next = !followShot
                                followShot = next
                                if (next) {
                                    userDismissedFollowShot = false
                                    modifyText = ""
                                    modifyExpanded = false
                                } else {
                                    userDismissedFollowShot = true
                                }
                            } else {
                                val targetStr = parsedShot?.let { DateTimeSmartParser.format(it) } ?: followFill
                                if (targetStr != null) {
                                    val next = !followShot
                                    followShot = next
                                    if (next) {
                                        userDismissedFollowShot = false
                                        modifyText = targetStr
                                    } else {
                                        userDismissedFollowShot = true
                                        modifyText = initialModify
                                    }
                                }
                            }
                        },
                        onPickedDateTime = { dt ->
                            modifyText = DateTimeSmartParser.format(dt)
                            userDismissedFollowShot = true
                            if (!isBatch && followShot) followShot = false
                        }
                    )
                }

                if (hint.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        hint,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.text3
                    )
                }
            }
        }
    }
}

@Composable
internal fun ValidationMsgRow(text: String, isSoftWarning: Boolean) {
    val colors = AppColor.colors
    val tint = if (isSoftWarning) colors.badgeWarnFg else colors.danger
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(14.dp)
        ) {
            val s = size.minDimension
            if (isSoftWarning) {
                val path = Path().apply {
                    moveTo(s * 0.5f, s * 0.12f)
                    lineTo(s * 0.90f, s * 0.86f)
                    lineTo(s * 0.10f, s * 0.86f)
                    close()
                }
                drawPath(path, tint, style = Stroke(width = s * 0.09f, join = StrokeJoin.Round))
                drawLine(
                    tint,
                    Offset(s * 0.5f, s * 0.37f),
                    Offset(s * 0.5f, s * 0.59f),
                    strokeWidth = s * 0.10f,
                    cap = StrokeCap.Round
                )
                drawCircle(tint, radius = s * 0.055f, center = Offset(s * 0.5f, s * 0.72f))
            } else {
                drawCircle(tint, radius = s * 0.43f, style = Stroke(width = s * 0.09f))
                drawLine(
                    tint,
                    Offset(s * 0.5f, s * 0.28f),
                    Offset(s * 0.5f, s * 0.54f),
                    strokeWidth = s * 0.10f,
                    cap = StrokeCap.Round
                )
                drawCircle(tint, radius = s * 0.055f, center = Offset(s * 0.5f, s * 0.70f))
            }
        }
        Text(
            text = text,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = tint
        )
    }
}
