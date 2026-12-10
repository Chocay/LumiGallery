package com.alpher.phototime.ui.components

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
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
 * 全应用统一的底部抽屉（Bottom Sheet）：
 * - 顶部圆角自动对齐手机物理屏幕 R 角（API 31+ `Display.getRoundedCorner`，兜底 `30.dp`）；
 * - 采用全屏沉浸式 Dialog + 自绘平滑遮罩，确保抽屉背后（含状态栏与顶部留白）始终均匀变暗，不随内容展开丢失暗化；
 * - 严格限制最大高度（≤ 82% 屏高且顶部至少留出状态栏 + 72dp 呼吸空间），绝不覆盖全屏；
 * - 内置 `animateContentSize` 弹簧动画，内容展开/收起或新增条目时抽屉高度平滑过渡；
 * - 支持把手/标题/内容滚顶下拉关闭，同时完整联动 [BottomSheetDragGuard] 防止日历/滚轮/重命名拖拽误关。
 */
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppColor.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val sheetCorner = rememberSheetCornerRadius()
    val dragGuard = remember { BottomSheetDragGuard() }
    val latestDismiss by rememberUpdatedState(onDismissRequest)

    val openProgress = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var dismissing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 460f)
        )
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

    fun settleAfterDrag(velocityY: Float) {
        if (dismissing) return
        val h = sheetHeightPx.coerceAtLeast(with(density) { 260.dp.toPx() })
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
    }

    val sheetNestedScroll = remember(dragGuard) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dismissing || dragGuard.isLocked()) return Offset.Zero
                // 抽屉已被拉离底位时，向上回推优先恢复抽屉位置
                if (available.y < 0f && dragOffsetY.value > 0f) {
                    val next = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                    val consumedY = next - dragOffsetY.value
                    scope.launch { dragOffsetY.snapTo(next) }
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (dismissing || dragGuard.isLocked()) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    val next = (dragOffsetY.value + available.y).coerceAtLeast(0f)
                    scope.launch { dragOffsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetY.value > 0f) {
                    settleAfterDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (dragOffsetY.value > 0f) {
                    settleAfterDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val headerDragState = rememberDraggableState { delta ->
        if (dismissing || dragGuard.isLocked()) return@rememberDraggableState
        val next = (dragOffsetY.value + delta).coerceAtLeast(0f)
        scope.launch { dragOffsetY.snapTo(next) }
    }

    Dialog(
        onDismissRequest = { dismissWithAnimation() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        val view = LocalView.current
        @Suppress("DEPRECATION")
        SideEffect {
            val w = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            w.setDimAmount(0f)
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.statusBarColor = android.graphics.Color.TRANSPARENT
            w.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                w.attributes = w.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }

        BackHandler { dismissWithAnimation() }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
            val topBreathing = statusTop + if (imeBottom > 0.dp) 48.dp else 72.dp
            val maxSheetHeight = (maxHeight - imeBottom - topBreathing)
                .coerceAtMost(maxHeight * 0.82f)
                .coerceAtLeast(240.dp)

            val dragFrac = if (sheetHeightPx > 1f) {
                (dragOffsetY.value / sheetHeightPx).coerceIn(0f, 1f)
            } else 0f
            val scrimProgress = (openProgress.value * (1f - dragFrac)).coerceIn(0f, 1f)
            val scrimColor = if (colors.isDark) {
                Color.Black.copy(alpha = 0.62f * scrimProgress)
            } else {
                Color(0xFF0C0E12).copy(alpha = 0.42f * scrimProgress)
            }

            // 1) 全屏均匀暗化遮罩（覆盖状态栏与抽屉上方全部区域，点击关闭）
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

            // 2) 底部抽屉本体（顶部对齐手机物理 R 角、高度平滑动画、严格限高保留顶部呼吸区）
            val sheetShape = RoundedCornerShape(
                topStart = sheetCorner,
                topEnd = sheetCorner,
                bottomStart = 0.dp,
                bottomEnd = 0.dp
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Surface(
                    shape = sheetShape,
                    color = colors.surfaceChrome,
                    contentColor = colors.text1,
                    tonalElevation = 0.dp,
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxSheetHeight)
                        .onSizeChanged { sz -> sheetHeightPx = sz.height.toFloat() }
                        .graphicsLayer {
                            val slideFromBottom = (1f - openProgress.value) *
                                (if (sheetHeightPx > 1f) sheetHeightPx else size.height)
                            translationY = slideFromBottom + dragOffsetY.value
                        }
                        .nestedScroll(sheetNestedScroll)
                        .pointerInput(dragGuard) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    if (event.changes.any { it.pressed && !it.previousPressed }) {
                                        dragGuard.clearCooldownIfIdle()
                                    }
                                }
                            }
                        }
                        .animateContentSize(
                            animationSpec = spring(dampingRatio = 0.88f, stiffness = 400f)
                        )
                ) {
                    CompositionLocalProvider(LocalBottomSheetDragGuard provides dragGuard) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                        ) {
                            // 顶部把手 + 标题栏：支持直接下拉关闭
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .draggable(
                                        orientation = Orientation.Vertical,
                                        state = headerDragState,
                                        onDragStopped = { vel -> settleAfterDrag(vel) }
                                    )
                            ) {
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
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = title,
                                        fontSize = AppText.Title,
                                        lineHeight = AppText.TitleLine,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.text1,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(AppRadius.ctrl))
                                            .clickable(onClick = { dismissWithAnimation() }),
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
                            }
                            Spacer(Modifier.height(6.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
                                content = content
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 时间对话框要编辑哪一项：详情页把"拍摄/修改"拆成了两个入口 */
enum class TimePart { BOTH, SHOT, MODIFY }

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
    onDismiss: () -> Unit,
    onConfirm: (LocalDateTime?, LocalDateTime?, Boolean, Boolean, Boolean) -> Unit
) {
    val colors = AppColor.colors
    var shotText by remember { mutableStateOf(initialShot) }
    var modifyText by remember { mutableStateOf(initialModify) }
    var followShot by remember { mutableStateOf(false) }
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
                explanation = if (stepByOneSecond) {
                    "以所选照片中最早的推算时间为基准按序递进 1 秒"
                } else {
                    "每张照片将使用各自对应的推算时间"
                }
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
                explanation = if (stepByOneSecond) {
                    "每张照片将跟随各自递进后的拍摄时间"
                } else {
                    "每张照片将跟随各自对应的拍摄时间"
                }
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

    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = title
    ) {
        Column(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                if (subject.isNotBlank() || isBatch) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            subject,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = colors.text3,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isBatch) {
                            AppChip(
                                selected = stepByOneSecond,
                                onClick = { stepByOneSecond = !stepByOneSecond }
                            ) {
                                Text(
                                    text = "按序递进1秒",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (showShot) {
                    DateTimePickerField(
                        label = if (field == TimePart.BOTH) "拍摄时间" else null,
                        text = if (shotModeDynamic) {
                            if (stepByOneSecond) {
                                guessFill?.let { "最小 $it 起" } ?: "以最早推算时间起按序递进 1 秒"
                            } else {
                                "使用各自对应的推算时间"
                            }
                        } else shotText,
                        onTextChange = { next ->
                            shotText = next
                            if (!isBatch && useGuess && next != guessFill) useGuess = false
                        },
                        parsedDateTime = parsedShot,
                        fallbackDateTime = shotFallback,
                        isError = shotInvalid,
                        errorText = if (shotInvalid) "时间格式或日期无效，请输入 YYYY-MM-DD HH:MM:SS" else null,
                        softWarningText = if (!shotInvalid && !warning.isNullOrBlank()) warning else null,
                        infoNoticeText = when {
                            !isBatch -> "部分相册以拍摄时间作为照片排序的时间线"
                            stepByOneSecond && useGuess -> "以所选照片中最早的推算时间为基准按序递进 1 秒"
                            stepByOneSecond -> "以填写时间为基准按序递进 1 秒"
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
                                }
                            } else if (guessFill != null) {
                                useGuess = !useGuess
                                shotText = if (useGuess) guessFill else initialShot
                            }
                        },
                        onPickedDateTime = { dt ->
                            shotText = DateTimeSmartParser.format(dt)
                            if (!isBatch && useGuess) useGuess = false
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
                                followShot = !followShot
                                if (followShot) {
                                    modifyText = ""
                                    modifyExpanded = false
                                }
                            } else {
                                val targetStr = parsedShot?.let { DateTimeSmartParser.format(it) } ?: followFill
                                if (targetStr != null) {
                                    followShot = !followShot
                                    modifyText = if (followShot) targetStr else initialModify
                                }
                            }
                        },
                        onPickedDateTime = { dt ->
                            modifyText = DateTimeSmartParser.format(dt)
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

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
