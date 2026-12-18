package com.alpher.lumigallery.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.alpher.lumigallery.ui.theme.AppColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 统一的「底部悬浮栏/卡片 ↔ 大 R 角抽屉」连续形变状态，
 * 对齐照片详情页抽屉的阻尼/刚度（0.84f / 400f）与 [resolveSheetSnapTarget] 吸附手势。
 */
@Stable
internal class MorphingFloatingSheetState(
    defaultCollapsedPx: Float,
    medExtraPx: Float,
    maxExtraPx: Float
) {
    val extraPx = Animatable(0f)
    var isDragging by mutableStateOf(false)
    var gestureStartExtra by mutableFloatStateOf(0f)
    var collapsedHeightPx by mutableFloatStateOf(defaultCollapsedPx)
    var medExtraPx by mutableFloatStateOf(medExtraPx)
    var maxExtraPx by mutableFloatStateOf(maxExtraPx)

    val openFrac: Float
        get() = if (medExtraPx > 0f) (extraPx.value / medExtraPx).coerceIn(0f, 1f) else 0f

    val isCollapsedIdle: Boolean
        get() = extraPx.value <= 0.5f && !isDragging

    val isOpen: Boolean
        get() = extraPx.value > 1.5f

    fun animateTo(scope: CoroutineScope, targetPx: Float, initialVelocityY: Float = 0f) {
        isDragging = false
        scope.launch {
            extraPx.animateTo(
                targetValue = targetPx.coerceIn(0f, maxExtraPx),
                initialVelocity = (-initialVelocityY).coerceIn(-4000f, 4000f),
                animationSpec = spring(dampingRatio = 0.84f, stiffness = 400f)
            )
        }
    }

    fun settle(scope: CoroutineScope, velocityY: Float, ceilingPx: Float = maxExtraPx) {
        isDragging = false
        val ceiling = ceilingPx.coerceIn(0f, maxExtraPx)
        val cur = extraPx.value.coerceIn(0f, ceiling)
        val target = resolveSheetSnapTarget(
            currentPx = cur,
            velocityY = velocityY,
            minPx = 0f,
            defaultPx = medExtraPx.coerceAtMost(ceiling),
            maxPx = ceiling
        )
        animateTo(scope, target, initialVelocityY = velocityY)
    }

    fun close(scope: CoroutineScope) {
        animateTo(scope, 0f)
    }
}

@Composable
internal fun rememberMorphingFloatingSheetState(
    medExtraDp: Dp,
    maxExtraDp: Dp = medExtraDp,
    defaultCollapsedDp: Dp = 148.dp
): MorphingFloatingSheetState {
    val density = LocalDensity.current
    val defaultCollapsedPx = with(density) { defaultCollapsedDp.toPx() }
    val medPx = with(density) { medExtraDp.toPx() }
    val maxPx = with(density) { maxExtraDp.toPx().coerceAtLeast(medPx) }
    val state = remember {
        MorphingFloatingSheetState(
            defaultCollapsedPx = defaultCollapsedPx,
            medExtraPx = medPx,
            maxExtraPx = maxPx
        )
    }
    state.medExtraPx = medPx
    state.maxExtraPx = maxPx
    return state
}

/**
 * 为 [MorphingFloatingSheet] 内部可滚动列表/网格提供的统一两步拖拽连接器：
 * 复用 [rememberTwoStepSheetNestedScroll]，确保上拉跟手、下滑先回顶再二次收起、甩动速度不丢失。
 */
@Composable
internal fun rememberMorphingSheetNestedScroll(
    state: MorphingFloatingSheetState,
    scrollState: TwoStepSheetScrollState,
    isLocked: () -> Boolean = { false },
    isChildAtTop: () -> Boolean = { true },
    hasPendingSheetDrag: () -> Boolean = { false },
    recoverUpCeiling: () -> Float = { state.maxExtraPx },
    settleCeiling: () -> Float = { state.maxExtraPx }
): NestedScrollConnection {
    val scope = rememberCoroutineScope()
    return rememberTwoStepSheetNestedScroll(
        scrollState = scrollState,
        isLocked = isLocked,
        isChildAtTop = isChildAtTop,
        hasPendingSheetDrag = hasPendingSheetDrag,
        onRecoverPullUp = { deltaUp ->
            if (!state.isDragging) {
                state.isDragging = true
                state.gestureStartExtra = state.extraPx.value
            }
            val ceiling = recoverUpCeiling().coerceIn(0f, state.maxExtraPx)
            if (state.extraPx.value < ceiling - 0.5f) {
                val grow = deltaUp.coerceAtMost(ceiling - state.extraPx.value)
                if (grow > 0.01f) {
                    scope.launch {
                        state.extraPx.snapTo((state.extraPx.value + grow).coerceIn(0f, ceiling))
                    }
                    return@rememberTwoStepSheetNestedScroll grow
                }
            }
            0f
        },
        onPullDownSheet = { deltaDown ->
            if (!state.isDragging) {
                state.isDragging = true
                state.gestureStartExtra = state.extraPx.value
            }
            val shrink = deltaDown.coerceAtMost(state.extraPx.value)
            if (shrink > 0.01f) {
                scope.launch {
                    state.extraPx.snapTo((state.extraPx.value - shrink).coerceIn(0f, state.maxExtraPx))
                }
                shrink
            } else 0f
        },
        onSettle = { velocityY ->
            state.settle(scope, velocityY, settleCeiling())
            true
        }
    )
}

/**
 * 为 [MorphingFloatingSheet] 的非滚动区域（卡片本体 / 抽屉顶栏）附加统一竖向拖动手柄：
 * 以累计位移 `cumulativeY` 计算松手速度，避免高度变化影响速度采样。
 */
internal fun Modifier.morphingSheetDragHandle(
    state: MorphingFloatingSheetState,
    scope: CoroutineScope,
    maxCeiling: Float = state.maxExtraPx
): Modifier = pointerInput(state, maxCeiling) {
    val vt = VelocityTracker()
    var cumulativeY = 0f
    detectVerticalDragGestures(
        onDragStart = {
            state.isDragging = true
            state.gestureStartExtra = state.extraPx.value
            vt.resetTracking()
            cumulativeY = 0f
        },
        onVerticalDrag = { change, dragAmount ->
            change.consume()
            cumulativeY += dragAmount
            vt.addPosition(change.uptimeMillis, Offset(0f, cumulativeY))
            scope.launch {
                val next = (state.extraPx.value - dragAmount).coerceIn(0f, maxCeiling)
                state.extraPx.snapTo(next)
            }
        },
        onDragEnd = {
            state.settle(scope, vt.calculateVelocity().y, maxCeiling)
        },
        onDragCancel = {
            state.settle(scope, 0f, maxCeiling)
        }
    )
}

/**
 * 统一的「底部悬浮栏/卡片 ↔ 大 R 角抽屉」连续形变容器。
 */
@Composable
internal fun MorphingFloatingSheet(
    state: MorphingFloatingSheetState,
    modifier: Modifier = Modifier,
    applyFloatingOuterMargins: Boolean = true,
    dragGuard: BottomSheetDragGuard? = null,
    content: @Composable BoxScope.(openFrac: Float, isCollapsedIdle: Boolean) -> Unit
) {
    val appColors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    val sheetCornerDp = rememberSheetCornerRadius()
    val density = LocalDensity.current
    val openFrac = state.openFrac
    val isCollapsedIdle = state.isCollapsedIdle
    val outerHPad = if (applyFloatingOuterMargins) lerp(barMetrics.horizontalMargin, 0.dp, openFrac) else 0.dp
    val outerBottomPad = if (applyFloatingOuterMargins) lerp(barMetrics.bottomMargin, 0.dp, openFrac) else 0.dp
    val topCorner = lerp(barMetrics.cornerRadius, sheetCornerDp, openFrac)
    val botCorner = lerp(barMetrics.cornerRadius, 0.dp, openFrac)
    val morphShape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = botCorner,
        bottomEnd = botCorner
    )
    val sheetHeightMod = if (isCollapsedIdle) {
        Modifier
            .wrapContentHeight()
            .onSizeChanged { sz ->
                if (sz.height > 0) state.collapsedHeightPx = sz.height.toFloat()
            }
    } else {
        Modifier.height(with(density) { (state.collapsedHeightPx + state.extraPx.value).toDp() })
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = outerHPad, end = outerHPad, bottom = outerBottomPad)
    ) {
        LiquidGlassSurface(
            shape = morphShape,
            shadowElevation = lerp(barMetrics.shadowElevation, 16.dp, openFrac),
            solidBackground = appColors.surfaceChrome,
            glassFraction = 1f - openFrac * 0.92f,
            modifier = Modifier
                .fillMaxWidth()
                .then(sheetHeightMod)
        ) {
            if (dragGuard != null) {
                CompositionLocalProvider(LocalBottomSheetDragGuard provides dragGuard) {
                    Box(Modifier.fillMaxWidth()) {
                        content(openFrac, isCollapsedIdle)
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth()) {
                    content(openFrac, isCollapsedIdle)
                }
            }
        }
    }
}
