package com.alpher.lumigallery.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import android.view.RoundedCorner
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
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
import com.alpher.lumigallery.media.ImageLoader
import com.alpher.lumigallery.media.PhotoRotation
import com.alpher.lumigallery.media.rememberImage
import com.alpher.lumigallery.model.RenameTemplate
import com.alpher.lumigallery.ui.theme.AppColor
import com.alpher.lumigallery.ui.theme.AppRadius
import com.alpher.lumigallery.ui.theme.AppSize
import com.alpher.lumigallery.ui.theme.AppText
import com.alpher.lumigallery.ui.theme.AppTnum
import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val EaseSpec = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

/**
 * 全应用统一的底部悬浮液态玻璃栏几何指标：
 * - 水平留白统一 `20.dp`（与全面屏底部手势留白近乎等距，收窄视觉宽度，底角与屏幕物理 R 角真正同心）；
 * - 全面屏手势导航（`0 < navBottom < 36.dp`）时取 `maxOf(navBottom + 6.dp, 20.dp)`，稳稳避开小白条；
 * - 隐藏手势条（`navBottom == 0`）时取 `20.dp`；经典三键导航（`navBottom >= 36.dp`）取 `navBottom + 10.dp`；
 * - 圆角按设备物理底部 R 角（API 31+ `Display.getRoundedCorner`）减去同心边距计算，
 *   并钳制在 `[24.dp, 30.dp]`（直屏或低版本兜底 `26.dp`）；单行操作栏高统一 `62.dp`。
 */
data class FloatingBarMetrics(
    val horizontalMargin: Dp,
    val bottomMargin: Dp,
    val cornerRadius: Dp,
    val barHeight: Dp,
    val shadowElevation: Dp
)

private fun Context.findHostActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return c as? Activity
}

internal fun computeFloatingBarMetrics(
    navBottomDp: Float,
    screenBottomCornerDp: Float
): FloatingBarMetrics {
    val hMargin = 20f
    val bMargin = when {
        navBottomDp >= 36f -> navBottomDp + 10f
        navBottomDp > 0f -> maxOf(navBottomDp + 6f, 20f)
        else -> 20f
    }
    val corner = if (screenBottomCornerDp > 0f) {
        val refInset = minOf(hMargin, bMargin)
        (screenBottomCornerDp - refInset).coerceIn(24f, 30f)
    } else {
        26f
    }
    return FloatingBarMetrics(
        horizontalMargin = hMargin.dp,
        bottomMargin = bMargin.dp,
        cornerRadius = corner.dp,
        barHeight = 62.dp,
        shadowElevation = 12.dp
    )
}

internal fun computeSheetCornerRadiusDp(screenCornerDp: Float): Dp =
    if (screenCornerDp > 0f) screenCornerDp.coerceIn(24f, 44f).dp else 30.dp

/**
 * 与照片详情页完全一致的标准抽屉中等展开高度：
 * 预留顶栏（statusBar + topBar）及一张横向 4:3 照片展示区，确保各处底栏上拉展开观感统一。
 */
internal fun computeStandardMediumSheetHeightPx(
    screenHeightPx: Float,
    screenWidthPx: Float,
    statusBarHeightPx: Float,
    topBarHeightPx: Float,
    minHeightPx: Float,
    maxHeightPx: Float
): Float {
    val photoBoxH = screenWidthPx * 3f / 4f
    return (screenHeightPx - statusBarHeightPx - topBarHeightPx - photoBoxH)
        .coerceIn(minHeightPx, maxHeightPx)
}

/**
 * 三档抽屉松手后统一吸附逻辑（收起态 / 中等展开态 / 吸顶全屏态）：
 * - 轻扫（|vy| > 650）只按顺序跨到下一档，绝不会在底部轻轻一划直接跳过中等态冲顶；
 * - 慢速松手则就近吸附。
 */
internal fun resolveSheetSnapTarget(
    currentPx: Float,
    velocityY: Float,
    minPx: Float,
    defaultPx: Float,
    maxPx: Float
): Float {
    val anchors = floatArrayOf(minPx, defaultPx, maxPx).sortedArray()
    if (velocityY > 650f) {
        return anchors.lastOrNull { it < currentPx - 8f } ?: minPx
    }
    if (velocityY < -650f) {
        return anchors.firstOrNull { it > currentPx + 8f } ?: maxPx
    }
    return anchors.minByOrNull { kotlin.math.abs(it - currentPx) } ?: currentPx
}

@Composable
fun rememberScreenCornerDp(): Float {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    return remember(ctx, density) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            0f
        } else {
            runCatching {
                val d = ctx.findHostActivity()?.display ?: return@runCatching 0f
                val px = maxOf(
                    d.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0,
                    d.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0,
                    d.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
                    d.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
                )
                with(density) { px.toDp().value }
            }.getOrDefault(0f)
        }
    }
}

@Composable
fun rememberSheetCornerRadius(): Dp {
    val screenCornerDp = rememberScreenCornerDp()
    return remember(screenCornerDp) { computeSheetCornerRadiusDp(screenCornerDp) }
}

@Composable
fun rememberFloatingBarMetrics(): FloatingBarMetrics {
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val screenBottomCornerDp = rememberScreenCornerDp()
    return remember(navBottom, screenBottomCornerDp) {
        computeFloatingBarMetrics(navBottom.value, screenBottomCornerDp)
    }
}

/**
 * 实时 GPU 背景采样模糊状态（Android 12+ API 31 使用 Compose GraphicsLayer + RenderEffect BlurEffect）：
 * - 零第三方依赖、零 CPU 像素回读，全在 GPU RenderNode 管线内实时高斯模糊背后画面；
 * - 通过 [contentTick] 同步子级 LazyGrid / LazyColumn / HorizontalPager 滚动与翻页，避免模糊背板在滚动时滞后或冻结；
 * - API 30 或 OpenGL TextureMapView 场景自动降级为同色系高一致度磨砂玻璃，保证全应用观感统一且文字锐利。
 */
class BackdropBlurState(
    val layer: GraphicsLayer,
    enabled: Boolean = true
) {
    var enabled by mutableStateOf(enabled)
    var hostOriginInRoot by mutableStateOf(Offset.Zero)
    var hasRecorded by mutableStateOf(false)
    var contentTick by mutableIntStateOf(0)

    fun notifyContentChanged() {
        contentTick++
    }
}

val LocalBackdropBlurState = staticCompositionLocalOf<BackdropBlurState?> { null }

@Composable
fun rememberBackdropBlurState(enabled: Boolean = true): BackdropBlurState {
    val layer = rememberGraphicsLayer()
    val state = remember(layer) { BackdropBlurState(layer, enabled) }
    state.enabled = enabled
    return state
}

/** 绑定 LazyGrid 滚动进度到背景模糊采样，仅在浮栏显示（enabled=true）时零开销同步刷新 */
@Composable
fun BindBackdropGridScroll(state: BackdropBlurState, gridState: LazyGridState) {
    LaunchedEffect(state, state.enabled, gridState) {
        if (!state.enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { state.notifyContentChanged() }
    }
}

/** 绑定 LazyColumn 滚动进度到背景模糊采样，仅在浮栏显示（enabled=true）时同步刷新 */
@Composable
fun BindBackdropListScroll(state: BackdropBlurState, listState: LazyListState) {
    LaunchedEffect(state, state.enabled, listState) {
        if (!state.enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { state.notifyContentChanged() }
    }
}

/** 绑定 HorizontalPager 翻页偏移到背景模糊采样，仅在浮栏显示（enabled=true）时同步刷新 */
@Composable
fun BindBackdropPagerScroll(state: BackdropBlurState, pagerState: PagerState) {
    LaunchedEffect(state, state.enabled, pagerState) {
        if (!state.enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@LaunchedEffect
        snapshotFlow { pagerState.currentPage to pagerState.currentPageOffsetFraction }
            .collect { state.notifyContentChanged() }
    }
}

/** 挂在背景内容容器（照片画布 / 网格 / 列表）上，供上层液态玻璃浮栏与顶栏实时采样背景做高斯模糊 */
fun Modifier.backdropSource(state: BackdropBlurState): Modifier = this
    .onGloballyPositioned { coords ->
        state.hostOriginInRoot = coords.positionInRoot()
    }
    .drawWithContent {
        if (state.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            size.width >= 1f && size.height >= 1f
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = state.contentTick
            state.layer.record {
                this@drawWithContent.drawContent()
            }
            if (!state.hasRecorded) state.hasRecorded = true
            drawLayer(state.layer)
        } else {
            drawContent()
        }
    }

/**
 * 全应用统一的高级磨砂白 / 深灰液态玻璃容器（方向 B）：
 * - 有实时 GPU 背景模糊（Android 12+ 普通页，28dp 高斯模糊）与无模糊降级页（地图/视频/低版本）采用近乎一致的
 *   高可读性磨砂底色（仅 2% 补偿差），跨页切换无通透度断层，且任何复杂背景下文字都清晰锐利；
 * - 顶部柔和弧面镜面高光 + 1dp 上亮下淡镜面渐变描边 + 柔和冷灰弥散阴影，支持 [glassFraction] 无缝形变。
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    shadowElevation: Dp = 12.dp,
    solidBackground: Color = AppColor.colors.surfaceChrome,
    glassFraction: Float = 1f,
    blurRadius: Dp = 32.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AppColor.colors
    val isDark = colors.isDark
    val gf = glassFraction.coerceIn(0f, 1f)
    val activeBackdrop = LocalBackdropBlurState.current?.takeIf {
        it.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && gf > 0.01f
    }
    val realBlurActive = activeBackdrop != null
    var surfaceOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val topFill = if (isDark) {
        val alpha = if (realBlurActive) 0.91f else 0.96f
        lerp(solidBackground, Color(0xFF232833).copy(alpha = alpha), gf)
    } else {
        val alpha = if (realBlurActive) 0.92f else 0.97f
        lerp(solidBackground, Color.White.copy(alpha = alpha), gf)
    }
    val midFill = if (isDark) {
        val alpha = if (realBlurActive) 0.88f else 0.94f
        lerp(solidBackground, Color(0xFF171B24).copy(alpha = alpha), gf)
    } else {
        val alpha = if (realBlurActive) 0.89f else 0.95f
        lerp(solidBackground, Color(0xFFF6F8FC).copy(alpha = alpha), gf)
    }
    val botFill = if (isDark) {
        val alpha = if (realBlurActive) 0.90f else 0.95f
        lerp(solidBackground, Color(0xFF1E232E).copy(alpha = alpha), gf)
    } else {
        val alpha = if (realBlurActive) 0.91f else 0.96f
        lerp(solidBackground, Color.White.copy(alpha = alpha), gf)
    }

    val rimTop = if (isDark) {
        lerp(colors.line.copy(alpha = 0.5f), Color.White.copy(alpha = 0.34f), gf)
    } else {
        lerp(colors.line.copy(alpha = 0.5f), Color.White.copy(alpha = 0.96f), gf)
    }
    val rimMid = if (isDark) {
        lerp(Color.Transparent, Color.White.copy(alpha = 0.14f), gf)
    } else {
        lerp(Color.Transparent, Color(0xFFD0DAE8).copy(alpha = 0.72f), gf)
    }
    val rimBot = if (isDark) {
        lerp(Color.Transparent, Color.White.copy(alpha = 0.08f), gf)
    } else {
        lerp(Color.Transparent, Color(0xFFBAC6D8).copy(alpha = 0.56f), gf)
    }

    val shadowColor = Color(0xFF0F172A).copy(alpha = if (isDark) 0.50f else 0.15f)

    Box(
        modifier = modifier
            .then(
                if (realBlurActive) {
                    Modifier.onGloballyPositioned { coords ->
                        surfaceOriginInRoot = coords.positionInRoot()
                    }
                } else Modifier
            )
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        clip = false,
                        ambientColor = shadowColor,
                        spotColor = shadowColor
                    )
                } else Modifier
            )
            .clip(shape)
    ) {
        // 1. 真实 GPU 高斯模糊背板（Android 12+ 且有背景采样层时激活）
        if (activeBackdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val rPx = blurRadius.toPx().coerceAtLeast(1f)
                        renderEffect = BlurEffect(rPx, rPx, TileMode.Clamp)
                        alpha = gf
                        clip = true
                    }
                    .drawBehind {
                        @Suppress("UNUSED_VARIABLE")
                        val tick = activeBackdrop.contentTick
                        if (activeBackdrop.hasRecorded &&
                            !activeBackdrop.layer.isReleased &&
                            activeBackdrop.layer.size.width > 0 &&
                            activeBackdrop.layer.size.height > 0
                        ) {
                            val rel = surfaceOriginInRoot - activeBackdrop.hostOriginInRoot
                            translate(left = -rel.x, top = -rel.y) {
                                drawLayer(activeBackdrop.layer)
                            }
                        }
                    }
            )
        }
        // 2. 高级磨砂液态玻璃底色 + 顶部镜面高光 + 1dp 玻璃高光描边
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to topFill,
                        0.52f to midFill,
                        1f to botFill
                    )
                )
                .then(
                    if (gf > 0.01f) {
                        Modifier.border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                0f to rimTop,
                                0.45f to rimMid,
                                1f to rimBot
                            ),
                            shape = shape
                        )
                    } else Modifier
                )
        )
        if (gf > 0.02f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.White.copy(alpha = (if (isDark) 0.10f else 0.34f) * gf),
                            0.36f to Color.Transparent
                        )
                    )
            )
        }
        content()
    }
}

/**
 * 悬浮液态玻璃顶栏背板（供详情页全屏悬浮态等全宽顶栏使用）：
 * - 与 [LiquidGlassSurface] 保持完全一致的高级磨砂白 / 深灰玻璃观感与 28dp 实时模糊；
 * - 通过 [glassFraction] 可与实色顶栏（[solidBackground]）平滑过渡。
 */
@Composable
fun LiquidGlassTopBarContainer(
    modifier: Modifier = Modifier,
    solidBackground: Color = AppColor.colors.surfaceChrome,
    glassFraction: Float = 1f,
    blurRadius: Dp = 32.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AppColor.colors
    val isDark = colors.isDark
    val gf = glassFraction.coerceIn(0f, 1f)
    val activeBackdrop = LocalBackdropBlurState.current?.takeIf {
        it.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && gf > 0.01f
    }
    val realBlurActive = activeBackdrop != null
    var originInRoot by remember { mutableStateOf(Offset.Zero) }

    val topTint = if (isDark) {
        val alpha = if (realBlurActive) 0.91f else 0.96f
        lerp(solidBackground, Color(0xFF171B24).copy(alpha = alpha), gf)
    } else {
        val alpha = if (realBlurActive) 0.92f else 0.97f
        lerp(solidBackground, Color.White.copy(alpha = alpha), gf)
    }
    val botTint = if (isDark) {
        val alpha = if (realBlurActive) 0.88f else 0.94f
        lerp(solidBackground, Color(0xFF1C212C).copy(alpha = alpha), gf)
    } else {
        val alpha = if (realBlurActive) 0.89f else 0.95f
        lerp(solidBackground, Color(0xFFF6F8FC).copy(alpha = alpha), gf)
    }
    val bottomEdge = if (isDark) {
        Color.White.copy(alpha = 0.10f * gf)
    } else {
        Color(0xFFC8D3E3).copy(alpha = 0.55f * gf)
    }

    Box(
        modifier = modifier
            .then(
                if (realBlurActive) {
                    Modifier.onGloballyPositioned { coords ->
                        originInRoot = coords.positionInRoot()
                    }
                } else Modifier
            )
    ) {
        if (activeBackdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val rPx = blurRadius.toPx().coerceAtLeast(1f)
                        renderEffect = BlurEffect(rPx, rPx, TileMode.Clamp)
                        alpha = gf
                        clip = true
                    }
                    .drawBehind {
                        @Suppress("UNUSED_VARIABLE")
                        val tick = activeBackdrop.contentTick
                        if (activeBackdrop.hasRecorded &&
                            !activeBackdrop.layer.isReleased &&
                            activeBackdrop.layer.size.width > 0 &&
                            activeBackdrop.layer.size.height > 0
                        ) {
                            val rel = originInRoot - activeBackdrop.hostOriginInRoot
                            translate(left = -rel.x, top = -rel.y) {
                                drawLayer(activeBackdrop.layer)
                            }
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to topTint, 1f to botTint))
        )
        content()
        if (gf > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(bottomEdge)
            )
        }
    }
}

/**
 * 全应用统一的底部悬浮液态玻璃栏组件（非 BoxScope 版本，供 AnimatedVisibility / Column 内部复用）：
 * 统一封装水平边距（20dp）、离底边距（稳妥高于手势小白条）、同心 R 角、阴影与液态玻璃材质。
 */
@Composable
fun FloatingGlassBarContainer(
    modifier: Modifier = Modifier,
    metrics: FloatingBarMetrics = rememberFloatingBarMetrics(),
    includeOuterMargins: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (includeOuterMargins) {
                    Modifier.padding(
                        start = metrics.horizontalMargin,
                        end = metrics.horizontalMargin,
                        bottom = metrics.bottomMargin
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(metrics.cornerRadius),
        shadowElevation = metrics.shadowElevation,
        content = content
    )
}

/**
 * 全应用统一的底部悬浮液态玻璃栏组件（BoxScope 快捷版本，直接底居中悬浮于全屏内容之上）。
 */
@Composable
fun BoxScope.FloatingGlassBar(
    modifier: Modifier = Modifier,
    metrics: FloatingBarMetrics = rememberFloatingBarMetrics(),
    content: @Composable BoxScope.() -> Unit
) {
    FloatingGlassBarContainer(
        modifier = modifier.align(Alignment.BottomCenter),
        metrics = metrics,
        includeOuterMargins = true,
        content = content
    )
}

/**
 * 全应用统一的液态玻璃圆形浮钮（42dp 默认规格，支持右上角状态红/蓝点徽章）。
 */
@Composable
fun FloatingGlassCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    badgeActive: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = AppColor.colors
    Box(modifier = modifier.size(size)) {
        LiquidGlassSurface(
            shape = CircleShape,
            shadowElevation = 5.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .clickable(onClick = onClick)
            ) {
                content()
            }
        }
        if (badgeActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .border(1.2.dp, colors.surfaceCard, CircleShape)
            )
        }
    }
}

/** 通用独立卡片：#FFFFFF 底、14dp 圆角、14dp×12dp 内边距、零厚重阴影 */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = AppColor.colors
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(AppRadius.card)
    ) {
        Column(modifier = Modifier.padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)) {
            Text(
                title,
                fontWeight = FontWeight.Medium,
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                color = colors.text1
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** 状态标签的四种语义：成功/自动、警告/低置信、信息/手动、中性/无效 */
enum class BadgeKind { Success, Warn, Info, Neutral }

/**
 * 紧凑状态徽章：12sp Medium（LH 16sp）、6dp 圆角、浅底深字。
 */
@Composable
fun AppBadge(text: String, kind: BadgeKind, modifier: Modifier = Modifier) {
    val colors = AppColor.colors
    val (bg, fg) = when (kind) {
        BadgeKind.Success -> colors.badgeSuccessBg to colors.badgeSuccessFg
        BadgeKind.Warn -> colors.badgeWarnBg to colors.badgeWarnFg
        BadgeKind.Info -> colors.badgeInfoBg to colors.badgeInfoFg
        BadgeKind.Neutral -> colors.badgeNeutralBg to colors.badgeNeutralFg
    }
    Box(
        modifier
            .background(bg, RoundedCornerShape(AppRadius.badge))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * 0.5dp 极细分割线（#E3E6EB / #2A2E38），支持左右内缩。
 */
@Composable
fun AppDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
    endIndent: Dp = 0.dp,
    color: Color = AppColor.colors.line
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startIndent, end = endIndent)
            .height(0.5.dp)
            .background(color)
    )
}

/**
 * 可选按钮 / 筛选标签的宿主页背景类型，用于自动匹配无描边实体底色与层次感。
 */
enum class AppSelectSurface {
    /** 位于冷灰底（抽屉 / 页面画布）上，与纯白输入框清晰区分 */
    OnChrome,
    /** 位于纯白 / 深灰卡片内部 */
    OnCard,
    /** 悬浮在地图等复杂底图之上 */
    Floating
}

/**
 * 全应用统一的轻盈高质感可选中标签按钮基座（iOS Tinted 风格，非厚重实心色块）：
 * - 未选中态：柔和无描边冷灰实体面（地图悬浮态为半透明纯白卡片）+ 清晰中性深灰字；
 * - 选中态：无描边柔润主题浅蓝底 + 主题蓝字，轻盈平衡，不与底部实心主操作按钮抢权重；
 * - 固定 Modifier 树结构（不动态增删 shadow/border），配合 0.96x 按压弹簧与平滑色彩过渡，杜绝任何点击闪烁。
 */
@Composable
fun AppSelectablePill(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = AppSize.chip,
    shape: Shape = RoundedCornerShape(10.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
    surface: AppSelectSurface = AppSelectSurface.OnChrome,
    textStyle: TextStyle = TextStyle(
        fontSize = AppText.Secondary,
        lineHeight = AppText.SecondaryLine,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    ),
    content: @Composable () -> Unit
) {
    val colors = AppColor.colors
    val isDark = colors.isDark
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 720f),
        label = "selectPillScale"
    )

    val idleBg = when (surface) {
        AppSelectSurface.OnChrome -> if (isDark) Color(0xFF222734) else Color(0xFFE9EEF5)
        AppSelectSurface.OnCard -> if (isDark) Color(0xFF252A36) else Color(0xFFF0F2F7)
        AppSelectSurface.Floating -> colors.surfaceCard.copy(alpha = 0.95f)
    }
    val pressedIdleBg = when (surface) {
        AppSelectSurface.OnChrome -> if (isDark) Color(0xFF2B3140) else Color(0xFFDDE4F0)
        AppSelectSurface.OnCard -> if (isDark) Color(0xFF2E3444) else Color(0xFFE4E9F2)
        AppSelectSurface.Floating -> colors.surfacePressed
    }
    val disabledBg = if (isDark) Color(0xFF1C2029) else Color(0xFFECEFF4).copy(alpha = 0.75f)

    val selectedBg = when (surface) {
        AppSelectSurface.Floating -> if (isDark) Color(0xFF1E3052) else Color(0xFFE2ECFF)
        else -> if (isDark) Color(0xFF1E3052) else Color(0xFFDDE9FF)
    }
    val selectedPressedBg = if (isDark) Color(0xFF253B63) else Color(0xFFD1E1FF)

    val targetBg = when {
        !enabled -> disabledBg
        selected && pressed -> selectedPressedBg
        selected -> selectedBg
        pressed -> pressedIdleBg
        else -> idleBg
    }
    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 150),
        label = "selectPillBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.text4
            selected -> if (isDark) Color(0xFF78A4FF) else Color(0xFF1E56E8)
            else -> if (isDark) Color(0xFFD2D8E4) else Color(0xFF323946)
        },
        animationSpec = tween(durationMillis = 150),
        label = "selectPillFg"
    )
    val isFloating = surface == AppSelectSurface.Floating
    val shadowTint = Color(0xFF0F172A).copy(alpha = if (isDark) 0.40f else 0.14f)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .then(
                if (isFloating) {
                    Modifier.shadow(
                        elevation = 2.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = shadowTint,
                        spotColor = shadowTint
                    )
                } else Modifier
            )
            .clip(shape)
            .background(bgColor)
            .then(
                if (isFloating) {
                    Modifier.border(
                        width = 0.5.dp,
                        color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f),
                        shape = shape
                    )
                } else Modifier
            )
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalContentColor provides fgColor,
            LocalTextStyle provides textStyle.copy(color = fgColor, fontWeight = FontWeight.Medium)
        ) {
            content()
        }
    }
}

/**
 * 统一的多选一 / 二选一组合标签（原生滑动滑块分段控件）：
 * - 柔和无外框冷灰凹槽底 + 单一纯白（深色为柔灰）立体滑块平滑滑行至选中项并配主题蓝字；
 * - 滑块常驻组合树并通过 `graphicsLayer` 平移与显隐，彻底消除切换/取消选中时的闪烁与灰帧；
 * - 支持全不选状态（再次点击已选项取消筛选，或手动输入自定义模板）。
 */
@Composable
fun <T> AppSegmentedControl(
    items: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = AppSize.segmented,
    surface: AppSelectSurface = AppSelectSurface.OnCard,
    textStyle: TextStyle = AppTnum.micro,
    itemContent: @Composable (item: T, isSelected: Boolean) -> Unit
) {
    if (items.isEmpty()) return
    val colors = AppColor.colors
    val isDark = colors.isDark
    val density = LocalDensity.current
    val trackShape = RoundedCornerShape(10.dp)
    val itemShape = RoundedCornerShape(7.5.dp)
    val trackBg = when (surface) {
        AppSelectSurface.OnChrome -> if (isDark) Color(0xFF181C25) else Color(0xFFE6EBF3)
        AppSelectSurface.OnCard -> if (isDark) Color(0xFF13161D) else Color(0xFFEEF1F6)
        AppSelectSurface.Floating -> if (isDark) Color(0xFF1A1E28) else Color(0xFFE9EEF5)
    }
    val selectedCardBg = if (isDark) Color(0xFF2C3242) else Color.White
    val selectedFg = if (isDark) Color(0xFF78A4FF) else Color(0xFF1E56E8)
    val idleFg = if (isDark) Color(0xFFB5BDCB) else colors.text2
    val shadowTint = Color(0xFF0F172A).copy(alpha = if (isDark) 0.42f else 0.11f)
    val dividerTint = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.10f)
    val thumbRim = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.04f)

    val selectedIndex = items.indexOf(selected)
    val thumbOffsetIndex = remember { Animatable(selectedIndex.coerceAtLeast(0).toFloat()) }
    val thumbAlpha = remember { Animatable(if (selectedIndex >= 0) 1f else 0f) }
    var wasSelected by remember { mutableStateOf(selectedIndex >= 0) }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            if (!wasSelected) {
                thumbOffsetIndex.snapTo(selectedIndex.toFloat())
                thumbAlpha.animateTo(1f, tween(durationMillis = 140))
            } else {
                launch {
                    thumbOffsetIndex.animateTo(
                        targetValue = selectedIndex.toFloat(),
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 540f)
                    )
                }
                if (thumbAlpha.value < 1f) {
                    launch { thumbAlpha.animateTo(1f, tween(durationMillis = 110)) }
                }
            }
            wasSelected = true
        } else {
            thumbAlpha.animateTo(0f, tween(durationMillis = 130))
            wasSelected = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .height(height)
            .clip(trackShape)
            .background(trackBg)
            .padding(3.dp)
    ) {
        val slotWidth = maxWidth / items.size
        val slotWidthPx = with(density) { slotWidth.toPx() }

        // 1. 未选中相邻项间的极淡短竖分隔线
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, _ ->
                Spacer(Modifier.weight(1f))
                if (idx < items.lastIndex) {
                    val hideDivider = selectedIndex == idx || selectedIndex == idx + 1
                    val divAlpha by animateFloatAsState(
                        targetValue = if (hideDivider) 0f else 1f,
                        animationSpec = tween(durationMillis = 140),
                        label = "segDivAlpha_$idx"
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .graphicsLayer { alpha = divAlpha }
                            .background(dividerTint)
                    )
                }
            }
        }

        // 2. 常驻组合树的平滑滑动立体滑块（通过 graphicsLayer 平移与淡入淡出，零闪烁）
        Box(
            modifier = Modifier
                .width(slotWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = thumbOffsetIndex.value * slotWidthPx
                    alpha = thumbAlpha.value
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 2.dp,
                        shape = itemShape,
                        clip = false,
                        ambientColor = shadowTint,
                        spotColor = shadowTint
                    )
                    .clip(itemShape)
                    .background(selectedCardBg)
                    .border(0.5.dp, thumbRim, itemShape)
            )
        }

        // 3. 前景等宽可点击标签文字层
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, entry ->
                val isSelected = idx == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) selectedFg else idleFg,
                    animationSpec = tween(durationMillis = 150),
                    label = "segItemFg_$idx"
                )
                val pressAlpha by animateFloatAsState(
                    targetValue = if (pressed && !isSelected) 0.6f else 1f,
                    animationSpec = tween(durationMillis = 90),
                    label = "segPressAlpha_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(itemShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelect(entry) }
                        )
                        .padding(horizontal = 6.dp)
                        .graphicsLayer { alpha = pressAlpha },
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides fgColor,
                        LocalTextStyle provides textStyle.copy(color = fgColor, fontWeight = FontWeight.Medium)
                    ) {
                        itemContent(entry, isSelected)
                    }
                }
            }
        }
    }
}

/**
 * 标准可选标签按钮：36dp 高、10dp 柔和圆角，复用 [AppSelectablePill] 统一质感体系。
 */
@Composable
fun AppChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surface: AppSelectSurface = AppSelectSurface.OnChrome,
    label: @Composable () -> Unit
) {
    AppSelectablePill(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        height = AppSize.chip,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp),
        surface = surface,
        content = label
    )
}

/**
 * 极简开关：46dp × 26dp、13dp 圆角，关闭 #E3E6EB，开启 #2F6BFF，20dp 纯白滑块。
 */
@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = AppColor.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.line,
        animationSpec = tween(durationMillis = 200, easing = EaseSpec),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(durationMillis = 200, easing = EaseSpec),
        label = "switchThumb"
    )

    Box(
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (enabled) trackColor else trackColor.copy(alpha = 0.5f))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .shadow(1.5.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val colors = AppColor.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        AppSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun TinyTag(text: String, color: Color = AppColor.colors.text3) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(text, fontSize = AppText.Micro, lineHeight = AppText.MicroLine, color = color, maxLines = 1)
    }
}

/**
 * 小开关按钮：复用 [AppSelectablePill] 统一质感体系。
 */
@Composable
fun MiniAction(text: String, active: Boolean = false, onClick: () -> Unit) {
    AppSelectablePill(
        selected = active,
        onClick = onClick,
        height = AppSize.chip,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        Text(
            text = text,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** 格式化多选序号角标文字：1..999 原样显示，超过 999 显示 `999+` 防止胶囊过长 */
fun formatSelectionBadgeOrder(order: Int): String =
    if (order > 999) "999+" else order.coerceAtLeast(1).toString()

/**
 * 多选标记：基础 20dp 圆点；当传入 [order] 时自适应撑开为圆角胶囊显示勾选序号。
 * 未选中：#FFFFFF 底 + 1.5dp #8A9099（text4）描边；选中：#2F6BFF 实心 + 白勾或白字序号。
 */
@Composable
fun SelectionBadge(
    selected: Boolean,
    modifier: Modifier = Modifier,
    order: Int? = null,
    unselectedDarkScrim: Boolean = false,
    selectedColor: Color = AppColor.colors.primary,
    unselectedBorderColor: Color = AppColor.colors.text4
) {
    val colors = AppColor.colors
    val badgeText = if (selected && order != null && order > 0) formatSelectionBadgeOrder(order) else null
    val multiDigit = badgeText != null && badgeText.length >= 2
    val unselectedBg = if (unselectedDarkScrim) Color.Black.copy(alpha = 0.35f) else colors.surfaceCard
    Box(
        modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .height(20.dp)
            .clip(CircleShape)
            .background(if (selected) selectedColor else unselectedBg)
            .border(
                1.5.dp,
                if (selected) selectedColor else unselectedBorderColor,
                CircleShape
            )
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
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

/**
 * 极简输入框：46dp 高、12dp 圆角、15sp 字、#FFFFFF 底 + 1dp #E3E6EB 边框，
 * 聚焦变 #2F6BFF，错误变 #C42B2B。
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    placeholder: String = "",
    textStyle: TextStyle = AppTnum.primary,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    focusRequester: FocusRequester? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = AppColor.colors
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val borderColor = when {
        isError -> colors.danger
        focused -> colors.primary
        else -> colors.line
    }

    Row(
        modifier = modifier
            .height(AppSize.field)
            .clip(shape)
            .background(if (enabled) colors.surfaceCard else colors.surfacePressed)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = textStyle.copy(
                color = when {
                    enabled -> colors.text1
                    value.isNotEmpty() -> colors.text2
                    else -> colors.text4
                }
            ),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = keyboardOptions,
            modifier = Modifier
                .weight(1f)
                .let { m -> if (focusRequester != null) m.focusRequester(focusRequester) else m }
                .onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            placeholder,
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            fontWeight = FontWeight.Normal,
                            color = colors.text4,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    inner()
                }
            }
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * 浮层菜单容器：#FFFFFF 底、12dp 圆角、0.5dp #E3E6EB 边框、柔和扩散投影。
 */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppColor.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(AppRadius.menu),
        containerColor = colors.surfaceCard,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(0.5.dp, colors.line)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            content = content
        )
    }
}

/**
 * 浮层菜单项：高 42dp、圆角 8dp、字号 15sp、按压态 #EDEFF3。
 */
@Composable
fun AppDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.icon)
    val fg = when {
        !enabled -> colors.text4
        danger -> colors.danger
        selected -> colors.primary
        else -> colors.text1
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AppSize.menuItem)
            .clip(shape)
            .background(if (pressed && enabled) colors.surfacePressed else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (trailing != null) Modifier.weight(1f) else Modifier
        )
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** 浮层菜单内分割线（危险操作置底并用 0.5dp 细线隔开） */
@Composable
fun AppDropdownDivider() {
    AppDivider(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
}

/**
 * 文字操作链：13sp Medium #2F6BFF，可选右侧尖角 ›。
 */
@Composable
fun AppTextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = AppColor.colors.primary,
    fontSize: TextUnit = AppText.Secondary,
    lineHeight: TextUnit = AppText.SecondaryLine,
    showChevron: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = FontWeight.Medium,
            color = if (pressed) color.copy(alpha = 0.6f) else color,
            maxLines = 1
        )
        if (showChevron) {
            Spacer(Modifier.width(2.dp))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = if (pressed) color.copy(alpha = 0.6f) else color,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

/**
 * 暗色悬浮 Toast 数据与宿主：#14161A 92% 透明度（深色 #1A1D24 96%），圆角 10dp，13sp 白字，
 * 支持附带 #8FB4FF 的「撤销」文字按钮。
 */
data class AppToastData(
    val id: Long,
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val durationMs: Long = 1300L
)

@Composable
fun AppToastHost(
    toast: AppToastData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppColor.colors
    LaunchedEffect(toast?.id) {
        if (toast != null) {
            delay(toast.durationMs)
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 72.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(tween(150, easing = EaseSpec)) +
                slideInVertically(tween(150, easing = EaseSpec)) { it / 2 },
            exit = fadeOut(tween(130, easing = EaseSpec)) +
                slideOutVertically(tween(130, easing = EaseSpec)) { it / 2 }
        ) {
            if (toast != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(AppRadius.toast))
                        .background(colors.toastBg)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = toast.message,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.toastFg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (toast.actionLabel != null && toast.onAction != null) {
                        Text(
                            text = toast.actionLabel,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.toastAction,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    toast.onAction.invoke()
                                    onDismiss()
                                }
                                .padding(horizontal = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 参数表的「标签 : 值」一行。
 */
@Composable
fun ParamRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionColor: Color? = null
) {
    val colors = AppColor.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3,
            modifier = Modifier.width(78.dp)
        )
        Text(
            value,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = if (onClick != null) colors.primary else colors.text1,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                fontWeight = FontWeight.Medium,
                color = actionColor ?: colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}


/** 按钮的三种语义：主操作实心主色、次操作白底描边、破坏性操作实心红色 */
enum class AppButtonStyle { Primary, Secondary, Danger, StageGlass, StageDanger }

/**
 * 标准按钮（默认 46dp 高、12dp 圆角，支持自定义高度、圆角、前导图标及深色舞台磨砂变体）：
 * - Primary: 主题蓝实底 + 白字
 * - Secondary: 卡片白底 + 1dp 线框 + 主文本色
 * - Danger: 实心红色底 + 白字
 * - StageGlass / StageDanger: 全屏暗色舞台上的半透磨砂操作按钮
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: AppButtonStyle = AppButtonStyle.Primary,
    fillWidth: Boolean = false,
    height: Dp = AppSize.button,
    shape: Shape = RoundedCornerShape(AppRadius.ctrl),
    leadingIcon: (@Composable (tint: Color) -> Unit)? = null
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dangerFill = colors.danger
    val baseBg = when {
        !enabled && (style == AppButtonStyle.StageGlass || style == AppButtonStyle.StageDanger) ->
            Color.White.copy(alpha = 0.08f)
        !enabled -> colors.line
        style == AppButtonStyle.Primary -> colors.primary
        style == AppButtonStyle.Danger -> dangerFill
        style == AppButtonStyle.StageGlass -> Color.White.copy(alpha = 0.16f)
        style == AppButtonStyle.StageDanger -> Color(0xFFEF4444).copy(alpha = 0.24f)
        else -> colors.surfaceCard
    }
    val bg = when {
        !enabled || !pressed -> baseBg
        style == AppButtonStyle.Primary -> lerp(colors.primary, Color.Black, 0.08f)
        style == AppButtonStyle.Danger -> lerp(dangerFill, Color.Black, 0.08f)
        style == AppButtonStyle.StageGlass -> Color.White.copy(alpha = 0.24f)
        style == AppButtonStyle.StageDanger -> Color(0xFFEF4444).copy(alpha = 0.34f)
        else -> colors.surfacePressed
    }
    val fg = when {
        !enabled && (style == AppButtonStyle.StageGlass || style == AppButtonStyle.StageDanger) ->
            Color.White.copy(alpha = 0.42f)
        !enabled -> colors.text4
        style == AppButtonStyle.Primary -> Color.White
        style == AppButtonStyle.Danger -> Color.White
        style == AppButtonStyle.StageGlass -> Color.White
        style == AppButtonStyle.StageDanger -> Color(0xFFFF8A8A)
        else -> colors.text1
    }
    val stroke = when {
        !enabled -> Color.Transparent
        style == AppButtonStyle.Primary -> colors.primary
        style == AppButtonStyle.Danger -> dangerFill
        style == AppButtonStyle.StageGlass -> Color.White.copy(alpha = 0.22f)
        style == AppButtonStyle.StageDanger -> Color(0xFFEF4444).copy(alpha = 0.48f)
        else -> colors.line
    }
    val borderW = if (style == AppButtonStyle.StageGlass || style == AppButtonStyle.StageDanger) 0.5.dp else 1.dp
    Box(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(height)
            .clip(shape)
            .background(bg)
            .border(borderW, stroke, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (leadingIcon != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                leadingIcon(fg)
                Text(
                    text,
                    fontSize = if (height < 42.dp) AppText.Secondary else AppText.Primary,
                    lineHeight = if (height < 42.dp) AppText.SecondaryLine else AppText.PrimaryLine,
                    fontWeight = if (height < 42.dp) FontWeight.Medium else FontWeight.SemiBold,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Text(
                text,
                fontSize = if (height < 42.dp) AppText.Secondary else AppText.Primary,
                lineHeight = if (height < 42.dp) AppText.SecondaryLine else AppText.PrimaryLine,
                fontWeight = if (height < 42.dp) FontWeight.Medium else FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 空状态 / 引导卡片 */
@Composable
fun EmptyState(title: String, detail: String, action: String?, onAction: (() -> Unit)?) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
            textAlign = TextAlign.Center
        )
        if (action != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            AppButton(action, onClick = onAction, style = AppButtonStyle.Secondary)
        }
    }
}

/**
 * 实心圆角播放图标：用于相册视频左下角与详情页视频播放/暂停覆盖层（非细线空心风，保证在明暗画面上都饱满清晰）。
 */
@Composable
fun SolidPlayIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.16f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.24f, h * 0.84f)
            close()
        }
        drawPath(path, color = tint)
        drawPath(
            path,
            color = tint,
            style = Stroke(width = minOf(w, h) * 0.14f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }
}

/** 实心圆角停止图标：与 [SolidPlayIcon] 成对，用于视频左下角停止播放控制。 */
@Composable
fun SolidStopIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val side = size.minDimension * 0.68f
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.2f)
        )
    }
}

/**
 * 厚实几何风格动态照片图标：加粗同心圆弧 + 两颗圆点 + 实心内核，符合本应用饱满极简控件风格。
 */
@Composable
fun MotionPhotoIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val sw = (s * 0.15f).coerceAtLeast(1.8f)
        val r = s * 0.37f
        val tl = Offset(center.x - r, center.y - r)
        val arcSize = Size(r * 2f, r * 2f)
        // 主实线圆弧（左下半圈至右上缺口处）
        drawArc(
            color = tint,
            startAngle = 35f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = tl,
            size = arcSize,
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        // 右上角两颗实心动态圆点
        val dotR = sw * 0.56f
        for (deg in listOf(-48.0, -10.0)) {
            val rad = Math.toRadians(deg)
            val cx = center.x + (r * kotlin.math.cos(rad)).toFloat()
            val cy = center.y + (r * kotlin.math.sin(rad)).toFloat()
            drawCircle(tint, radius = dotR, center = Offset(cx, cy))
        }
        // 实心饱满中心圆核
        drawCircle(tint, radius = s * 0.17f, center = center)
    }
}


/**
 * 极简风格下拉刷新容器：
 * - 自定义纯净白卡圆环指示器（surfaceCard + 0.5dp line 描边 + primary 弧线），
 *   下拉时随手势比例伸展弧长，触发后平顺旋转，取代原生大阴影实心球；
 * - 内置状态回弹兜底：刷新结束或未触发有效刷新时强制回到隐藏位，杜绝指示圈卡在顶部。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AppColor.colors
    val state = rememberPullToRefreshState()

    LaunchedEffect(isRefreshing, state.isAnimating) {
        if (!isRefreshing && !state.isAnimating && state.distanceFraction > 0.01f) {
            state.animateToHidden()
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            val fraction = state.distanceFraction.coerceIn(0f, 1.35f)
            if (isRefreshing || fraction > 0.02f) {
                val visibleFrac = if (isRefreshing) 1f else fraction.coerceIn(0f, 1f)
                val rot by rememberInfiniteTransition(label = "ptrSpin").animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 820, easing = LinearEasing)
                    ),
                    label = "ptrAngle"
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            val pullPx = if (isRefreshing) 54.dp.toPx() else (fraction * 54.dp.toPx())
                            translationY = pullPx - 38.dp.toPx()
                            alpha = visibleFrac
                            val scale = 0.72f + 0.28f * visibleFrac
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = colors.surfaceCard,
                        border = BorderStroke(0.5.dp, colors.line),
                        shadowElevation = 3.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Canvas(Modifier.size(16.dp)) {
                                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = colors.line,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                                val start = if (isRefreshing) rot else -90f + fraction * 90f
                                val sweep = if (isRefreshing) 240f else (30f + 260f * visibleFrac)
                                drawArc(
                                    color = colors.primary,
                                    startAngle = start,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                        }
                    }
                }
            }
        },
        content = content
    )
}

/**
 * 极简线性排序图标：左侧三条长度递增/递减的水平圆头短线 + 右侧方向箭头。
 * [desc] = true 表示降序（上宽下窄 + 向下箭头），false 表示升序（上窄下宽 + 向上箭头）。
 */
@Composable
fun SortDirectionIcon(
    desc: Boolean,
    tint: Color,
    contentDescription: String? = null,
    modifier: Modifier = Modifier.size(AppSize.topBarIcon)
) {
    val semMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(semMod) {
        val s = size.minDimension
        val ox = (size.width - s) / 2f
        val oy = (size.height - s) / 2f
        val sw = (s * 0.085f).coerceAtLeast(1.6f)
        val cap = StrokeCap.Round
        val join = StrokeJoin.Round

        val leftX = ox + s * 0.14f
        val barWidths = if (desc) {
            floatArrayOf(0.42f, 0.30f, 0.18f)
        } else {
            floatArrayOf(0.18f, 0.30f, 0.42f)
        }
        val barYs = floatArrayOf(0.28f, 0.50f, 0.72f)
        for (i in 0..2) {
            val y = oy + s * barYs[i]
            drawLine(
                color = tint,
                start = Offset(leftX, y),
                end = Offset(leftX + s * barWidths[i], y),
                strokeWidth = sw,
                cap = cap
            )
        }

        val arrowX = ox + s * 0.76f
        val topY = oy + s * 0.24f
        val botY = oy + s * 0.76f
        val head = s * 0.14f
        drawLine(
            color = tint,
            start = Offset(arrowX, topY),
            end = Offset(arrowX, botY),
            strokeWidth = sw,
            cap = cap
        )
        val arrowHead = Path().apply {
            if (desc) {
                moveTo(arrowX - head, botY - head)
                lineTo(arrowX, botY)
                lineTo(arrowX + head, botY - head)
            } else {
                moveTo(arrowX - head, topY + head)
                lineTo(arrowX, topY)
                lineTo(arrowX + head, topY + head)
            }
        }
        drawPath(arrowHead, color = tint, style = Stroke(width = sw, cap = cap, join = join))
    }
}
