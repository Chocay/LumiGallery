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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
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
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val EaseSpec = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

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
 * 筛选标签：32dp 高、8dp 圆角、13sp（tnum）。
 * 未选中：#FFFFFF 底 + 0.5dp #E3E6EB 边框 + #5C6470 字；
 * 选中：#EDF3FF 底 + 1dp #C5D8FF 边框 + #2F6BFF Medium 字。
 */
@Composable
fun AppChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.icon)
    val bg = when {
        selected -> colors.primarySoftBg
        pressed -> colors.surfacePressed
        else -> colors.surfaceCard
    }
    val borderWidth = if (selected) 1.dp else 0.5.dp
    val borderColor = if (selected) colors.primarySoftBorder else colors.line
    val fg = if (selected) colors.primary else colors.text2

    Box(
        modifier = modifier
            .height(AppSize.chip)
            .clip(shape)
            .background(bg)
            .border(borderWidth, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides TextStyle(
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = fg,
                fontFeatureSettings = "tnum"
            )
        ) {
            label()
        }
    }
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
 * 小开关按钮：32dp 高、8dp 圆角、13sp，未选中白底描边，选中淡主色底 + 主色字。
 */
@Composable
fun MiniAction(text: String, active: Boolean = false, onClick: () -> Unit) {
    val colors = AppColor.colors
    val shape = RoundedCornerShape(AppRadius.icon)
    Box(
        Modifier
            .height(AppSize.chip)
            .clip(shape)
            .background(if (active) colors.primarySoftBg else colors.surfaceCard)
            .border(
                width = if (active) 1.dp else 0.5.dp,
                color = if (active) colors.primarySoftBorder else colors.line,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = if (active) colors.primary else colors.text2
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
    order: Int? = null
) {
    val colors = AppColor.colors
    val badgeText = if (selected && order != null && order > 0) formatSelectionBadgeOrder(order) else null
    val multiDigit = badgeText != null && badgeText.length >= 2
    Box(
        modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .height(20.dp)
            .clip(CircleShape)
            .background(if (selected) colors.primary else colors.surfaceCard)
            .border(
                1.5.dp,
                if (selected) colors.primary else colors.text4,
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
                    fontWeight = FontWeight.SemiBold,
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
            .padding(horizontal = 12.dp),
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
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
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
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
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

/**
 * 全 app 统一的极简确认对话框：#FFFFFF 底 + 16dp 圆角，标题 18sp Medium、正文 15sp、
 * 底部一行等宽 46dp 按钮（12dp 圆角）。
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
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
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        confirmButton()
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

    fun onProtectedPointerDown() {
        activeProtectedTouches++
    }

    fun onProtectedPointerEnd(nowUptimeMs: Long = SystemClock.uptimeMillis()) {
        activeProtectedTouches = (activeProtectedTouches - 1).coerceAtLeast(0)
        if (activeProtectedTouches == 0) {
            suppressDismissUntilUptimeMs = nowUptimeMs + 300L
        }
    }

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
        // Main pass 由子到父执行：子滚轮/日历点击先处理，剩余未消费的任意位移（哪怕 1px 或 startDragImmediately）
        // 在此处全部消费掉，确保外层 verticalScroll 与 ModalBottomSheet 的 anchoredDraggable 零感知。
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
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
 * 半屏底部抽屉（Bottom Sheet）：#F4F5F7 背景，顶部 16dp 圆角，居中 36dp × 4dp 浅灰把手（#D8DCE2），
 * 18sp Medium 标题 + 关闭按钮，底部预留系统导航栏安全区（navigationBarsPadding）。
 *
 * 拖拽日历/时间选择器卡片之外的区域可下拉关闭抽屉；选择器卡片内部通过 [blockSheetDragInsideCard] 禁止拖拽关闭。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBottomSheet(
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppColor.colors
    val dragGuard = remember { BottomSheetDragGuard() }
    // 必须用 remember(dragGuard) 固定 lambda 实例：rememberModalBottomSheetState 内部以 confirmValueChange
    // 作为 rememberSaveable 的 key，若每次重组都新建 lambda，拨动时分秒更新文本时会重建 SheetState 并重启展开动画，
    // 导致 ModalBottomSheet 的 startDragImmediately 变 true，下一次触摸卡片直接误拖关闭抽屉。
    val confirmChange = remember(dragGuard) {
        { target: SheetValue -> target != SheetValue.Hidden || !dragGuard.isLocked() }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = confirmChange
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = AppRadius.sheet, topEnd = AppRadius.sheet),
        containerColor = colors.surfaceChrome,
        contentColor = colors.text1,
        scrimColor = colors.scrim,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.grabber)
                )
            }
        }
    ) {
        CompositionLocalProvider(LocalBottomSheetDragGuard provides dragGuard) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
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
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .padding(horizontal = 14.dp),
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
                            .clickable(onClick = onDismissRequest),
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
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 20.dp),
                    content = content
                )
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
    onConfirm: (LocalDateTime?, LocalDateTime?, Boolean, Boolean) -> Unit
) {
    val colors = AppColor.colors
    var shotText by remember { mutableStateOf(initialShot) }
    var modifyText by remember { mutableStateOf(initialModify) }
    var followShot by remember { mutableStateOf(false) }
    var useGuess by remember { mutableStateOf(false) }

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

    val shotQuickAction = remember(isBatch, guessFill, guessNote, shotFallback) {
        if (isBatch) {
            DateTimeQuickAction(
                label = "使用推算时间",
                targetDateTime = shotFallback,
                explanation = "已启用：每张照片将使用各自对应的推算时间"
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

    val modifyQuickAction = remember(isBatch, parsedShot, followFill, modifyFallback) {
        if (isBatch) {
            DateTimeQuickAction(
                label = "跟随拍摄时间",
                targetDateTime = modifyFallback,
                explanation = "已启用：每张照片将跟随各自对应的拍摄时间"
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
                        text = if (shotModeDynamic) "使用各自对应的推算时间" else shotText,
                        onTextChange = { next ->
                            shotText = next
                            if (!isBatch && useGuess && next != guessFill) useGuess = false
                        },
                        parsedDateTime = parsedShot,
                        fallbackDateTime = shotFallback,
                        isError = shotInvalid,
                        errorText = if (shotInvalid) "时间格式或日期无效，请输入 YYYY-MM-DD HH:MM:SS" else null,
                        softWarningText = if (!shotInvalid && !warning.isNullOrBlank()) warning else null,
                        infoNoticeText = if (!isBatch) "部分相册以拍摄时间作为照片排序的时间线" else null,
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
                            onConfirm(outShot, outModify, followShot, useGuess)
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

/** 按钮的三种语义：主操作实心主色、次操作白底描边、破坏性操作浅红底 */
enum class AppButtonStyle { Primary, Secondary, Danger }

/**
 * 标准按钮：46dp 高、12dp 圆角、15sp Medium。
 * - Primary: #2F6BFF 白字（禁用态 #E3E6EB 底 + #8A9099 字）
 * - Secondary: #FFFFFF 底 + 1dp #E3E6EB 边框 + #14161A 字
 * - Danger: #FEF2F2 底 + 1dp #F5C2C2 边框 + #C42B2B 字
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: AppButtonStyle = AppButtonStyle.Primary,
    fillWidth: Boolean = false
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val baseBg = when {
        !enabled -> colors.line
        style == AppButtonStyle.Primary -> colors.primary
        style == AppButtonStyle.Danger -> colors.dangerSoftBg
        else -> colors.surfaceCard
    }
    val bg = when {
        !enabled || !pressed -> baseBg
        style == AppButtonStyle.Primary -> lerp(colors.primary, Color.Black, 0.08f)
        style == AppButtonStyle.Danger -> lerp(colors.dangerSoftBg, colors.danger, 0.08f)
        else -> colors.surfacePressed
    }
    val fg = when {
        !enabled -> colors.text4
        style == AppButtonStyle.Primary -> Color.White
        style == AppButtonStyle.Danger -> colors.danger
        else -> colors.text1
    }
    val stroke = when {
        !enabled -> Color.Transparent
        style == AppButtonStyle.Primary -> colors.primary
        style == AppButtonStyle.Danger -> colors.dangerSoftBorder
        else -> colors.line
    }
    Box(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(AppSize.button)
            .clip(shape)
            .background(bg)
            .border(1.dp, stroke, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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

/** 重命名待执行项：文件路径、旧文件名 */
data class RenameSample(
    val path: String,
    val oldName: String
)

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
    onTemplate: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (template: String, orderedPaths: List<String>) -> Unit
) {
    val colors = AppColor.colors
    var text by remember { mutableStateOf(template) }
    var orderedItems by remember(items) { mutableStateOf(items) }
    var orderEditorExpanded by remember(allowReorder, items.size) {
        mutableStateOf(allowReorder && items.size > 1)
    }

    val parsed = remember(text) { RenameTemplate.parse(text) }
    val err = parsed.exceptionOrNull()?.message

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("按拍摄时间重命名") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    subject,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    style = AppTnum.secondary,
                    color = colors.text3
                )
                Spacer(Modifier.height(10.dp))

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
                    textStyle = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "扩展名保持不变，重名将自动添加 _001 序号后缀",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
                if (err != null) {
                    Spacer(Modifier.height(6.dp))
                    ValidationMsgRow(text = err, isSoftWarning = false)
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
                                fontSize = AppText.Micro,
                                lineHeight = AppText.MicroLine,
                                fontFamily = FontFamily.Monospace,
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
                        Text(
                            "长按拖动缩略图调整顺序 (${orderedItems.size})",
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.text3,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (orderEditorExpanded) "收起 ▴" else "展开 ▾",
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { orderEditorExpanded = !orderEditorExpanded }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (orderEditorExpanded) {
                        Spacer(Modifier.height(6.dp))
                        DraggableThumbOrderGrid(
                            items = orderedItems,
                            onOrderChanged = { orderedItems = it }
                        )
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
        },
        confirmButton = {
            AppButton(
                text = "重命名",
                onClick = { onConfirm(text, orderedItems.map { it.path }) },
                enabled = err == null && orderedItems.isNotEmpty(),
                fillWidth = true
            )
        },
        dismissButton = {
            AppButton(
                text = "取消",
                onClick = onDismiss,
                style = AppButtonStyle.Secondary,
                fillWidth = true
            )
        }
    )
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

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val visibleRows = rowsTotal.coerceIn(1, 3)
        val cellSide = ((maxWidth - 32.dp) / cols).coerceAtLeast(40.dp)
        val gridHeight = cellSide * visibleRows + 5.dp * (visibleRows - 1) + 12.dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            state = gridState,
            contentPadding = PaddingValues(6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceChrome)
                .border(0.5.dp, colors.line, RoundedCornerShape(10.dp))
                .pointerInput(Unit) {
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
                val bmp = rememberImage(item.path, thumbPx, allowLoad = true)
                val imgVer = ImageLoader.versionOf(item.path)
                val rot = remember(item.path, imgVer) { PhotoRotation.of(ctx, item.path) }
                val badgeText = formatSelectionBadgeOrder(idx + 1)
                Box(
                    modifier = tileMod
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
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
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
    modifier: Modifier = Modifier.size(20.dp)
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
