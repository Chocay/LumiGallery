package com.alpher.phototime.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** 输入框右侧快捷辅助操作（点击回填目标时间并在下方展示联动说明小字） */
data class DateTimeQuickAction(
    val label: String,
    val targetDateTime: LocalDateTime,
    val explanation: String
)

/**
 * 实时日期时间解析与格式化器：
 * - 标准格式：`YYYY-MM-DD HH:MM:SS`（`enableSeconds = false` 时为 `YYYY-MM-DD HH:MM`）
 * - 智能粘贴：支持 `/` `.` 分隔、14 位连续数字、中文年月日时分秒及照片文件名时间戳
 * - 严格校历：拒绝 `2026-02-30`、非闰年 `02-29` 及越界时分秒
 */
object DateTimeSmartParser {
    private val FMT_YMD_HMS: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val FMT_YMD_HM: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private val RE_STRICT_HMS = Regex("""^(\d{4})-(\d{2})-(\d{2})\s+(\d{2}):(\d{2}):(\d{2})$""")
    private val RE_STRICT_HM = Regex("""^(\d{4})-(\d{2})-(\d{2})\s+(\d{2}):(\d{2})$""")

    private val RE_SEP_DATETIME = Regex(
        """^(\d{4})[-/.:_](\d{1,2})[-/.:_](\d{1,2})[\sT_.\-]+(\d{1,2})[:._-](\d{1,2})(?:[:._-](\d{1,2}))?$"""
    )
    private val RE_CHINESE = Regex(
        """^(\d{4})\s*年\s*(\d{1,2})\s*月\s*(\d{1,2})\s*日(?:\s*(\d{1,2})\s*[时点:：]\s*(\d{1,2})\s*分?(?:\s*(\d{1,2})\s*秒?)?)?$"""
    )
    private val RE_14_DIGITS = Regex("""^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})$""")
    private val RE_8_AND_6 = Regex("""^(\d{4})(\d{2})(\d{2})[-_\sT](\d{2})(\d{2})(\d{2})$""")
    private val RE_DATE_ONLY = Regex("""^(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})$""")
    private val RE_DATE_8 = Regex("""^(\d{4})(\d{2})(\d{2})$""")

    // 文件名/带上下文文本里内嵌的时间戳（必须带非数字包裹或前后缀，避免误救纯非法日期串）
    private val RE_EMBED_SEP = Regex(
        """(?<!\d)(\d{4})[-_.](\d{2})[-_.](\d{2})[-_.\sT](\d{2})[-_.:](\d{2})[-_.:](\d{2})(?!\d)"""
    )
    private val RE_EMBED_8_6 = Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})[-_](\d{2})(\d{2})(\d{2})(?!\d)""")
    private val RE_EMBED_14 = Regex("""(?<!\d)(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})(?!\d)""")

    fun format(dateTime: LocalDateTime, enableSeconds: Boolean = true): String =
        dateTime.format(if (enableSeconds) FMT_YMD_HMS else FMT_YMD_HM)

    fun parse(
        input: String,
        enableSeconds: Boolean = true,
        enableSmartPaste: Boolean = true
    ): LocalDateTime? {
        val raw = input.trim()
        if (raw.isEmpty()) return null

        RE_STRICT_HMS.matchEntire(raw)?.let { m ->
            return strictOf(m, hasSec = true, keepSeconds = enableSeconds)
        }
        RE_STRICT_HM.matchEntire(raw)?.let { m ->
            return strictOf(m, hasSec = false, keepSeconds = enableSeconds)
        }
        if (!enableSmartPaste) return null

        RE_SEP_DATETIME.matchEntire(raw)?.let { m ->
            return strictOf(m, hasSec = m.groupValues[6].isNotEmpty(), keepSeconds = enableSeconds)
        }
        RE_CHINESE.matchEntire(raw)?.let { m ->
            val hasTime = m.groupValues[4].isNotEmpty()
            return strictOfValues(
                y = m.groupValues[1].toIntOrNull(),
                mo = m.groupValues[2].toIntOrNull(),
                d = m.groupValues[3].toIntOrNull(),
                h = if (hasTime) m.groupValues[4].toIntOrNull() else 0,
                mi = if (hasTime) m.groupValues[5].toIntOrNull() else 0,
                s = if (hasTime && m.groupValues[6].isNotEmpty()) m.groupValues[6].toIntOrNull() else 0,
                keepSeconds = enableSeconds
            )
        }
        RE_14_DIGITS.matchEntire(raw)?.let { m ->
            return strictOf(m, hasSec = true, keepSeconds = enableSeconds)
        }
        RE_8_AND_6.matchEntire(raw)?.let { m ->
            return strictOf(m, hasSec = true, keepSeconds = enableSeconds)
        }
        RE_DATE_ONLY.matchEntire(raw)?.let { m ->
            return strictOfValues(
                y = m.groupValues[1].toIntOrNull(),
                mo = m.groupValues[2].toIntOrNull(),
                d = m.groupValues[3].toIntOrNull(),
                h = 0, mi = 0, s = 0,
                keepSeconds = enableSeconds
            )
        }
        RE_DATE_8.matchEntire(raw)?.let { m ->
            return strictOfValues(
                y = m.groupValues[1].toIntOrNull(),
                mo = m.groupValues[2].toIntOrNull(),
                d = m.groupValues[3].toIntOrNull(),
                h = 0, mi = 0, s = 0,
                keepSeconds = enableSeconds
            )
        }

        // 文件名如 IMG_20260220_222918.jpg / Screenshot_2019-04-04-16-07-36-53.jpg
        val looksWrapped = raw.any { it.isLetter() }
        if (looksWrapped) {
            (RE_EMBED_SEP.find(raw) ?: RE_EMBED_8_6.find(raw) ?: RE_EMBED_14.find(raw))?.let { m ->
                return strictOf(m, hasSec = true, keepSeconds = enableSeconds)
            }
        }
        return null
    }

    private fun strictOf(m: MatchResult, hasSec: Boolean, keepSeconds: Boolean): LocalDateTime? =
        strictOfValues(
            y = m.groupValues[1].toIntOrNull(),
            mo = m.groupValues[2].toIntOrNull(),
            d = m.groupValues[3].toIntOrNull(),
            h = m.groupValues[4].toIntOrNull(),
            mi = m.groupValues[5].toIntOrNull(),
            s = if (hasSec) m.groupValues[6].toIntOrNull() else 0,
            keepSeconds = keepSeconds
        )

    private fun strictOfValues(
        y: Int?,
        mo: Int?,
        d: Int?,
        h: Int?,
        mi: Int?,
        s: Int?,
        keepSeconds: Boolean
    ): LocalDateTime? {
        if (y == null || mo == null || d == null || h == null || mi == null || s == null) return null
        if (y !in 1900..2100) return null
        if (h !in 0..23 || mi !in 0..59 || s !in 0..59) return null
        return try {
            LocalDateTime.of(y, mo, d, h, mi, if (keepSeconds) s else 0)
        } catch (_: DateTimeException) {
            null
        }
    }
}

/** 生成 7 列（日～六）× 6 行 = 42 格的月视图日期序列 */
internal fun calendarGridDays(yearMonth: YearMonth): List<LocalDate> {
    val first = yearMonth.atDay(1)
    val leading = first.dayOfWeek.value % 7
    val start = first.minusDays(leading.toLong())
    return List(42) { idx -> start.plusDays(idx.toLong()) }
}

private val DATE_TAB_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val TIME_HMS_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val TIME_HM_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val WHEEL_PAD_FMT = "%02d"

private enum class PickerTab { CALENDAR, TIME }

private data class QuickTimePreset(val label: String, val hour: Int, val minute: Int, val second: Int)

private val PRESETS_TIME = listOf(
    QuickTimePreset("00:00", 0, 0, 0),
    QuickTimePreset("08:00", 8, 0, 0),
    QuickTimePreset("12:00", 12, 0, 0),
    QuickTimePreset("16:00", 16, 0, 0),
    QuickTimePreset("20:00", 20, 0, 0)
)

private val PICKER_PANEL_HEIGHT = 292.dp
private val WHEEL_ROW_HEIGHT = 42.dp
private val WHEEL_STAGE_HEIGHT = 210.dp

/**
 * 页面内联形态：极简冷灰与纯白卡片体系的「年月日时分秒选择器」。
 */
@Composable
fun MinimalDateTimePicker(
    initialDateTime: LocalDateTime,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false,
    enableSeconds: Boolean = true,
    enableSmartPaste: Boolean = true,
    quickAction: DateTimeQuickAction? = null,
    softWarningProvider: ((LocalDateTime) -> String?)? = null,
    onConfirm: (LocalDateTime) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val normalizedInit = remember(initialDateTime, enableSeconds) {
        if (enableSeconds) initialDateTime.withNano(0) else initialDateTime.withSecond(0).withNano(0)
    }
    var text by remember(normalizedInit, enableSeconds) {
        mutableStateOf(DateTimeSmartParser.format(normalizedInit, enableSeconds))
    }
    var pickerExpanded by remember(initialExpanded) { mutableStateOf(initialExpanded) }
    var quickActionSelected by remember(normalizedInit, quickAction) { mutableStateOf(false) }
    var fallbackDateTime by remember(normalizedInit) { mutableStateOf(normalizedInit) }

    val parsed = remember(text, enableSeconds, enableSmartPaste) {
        DateTimeSmartParser.parse(text, enableSeconds, enableSmartPaste)
    }
    LaunchedEffect(parsed) {
        if (parsed != null) fallbackDateTime = parsed
    }

    val isError = parsed == null
    val errorText = if (isError) {
        "时间格式无效，请输入 ${if (enableSeconds) "YYYY-MM-DD HH:MM:SS" else "YYYY-MM-DD HH:MM"}"
    } else null
    val softWarning = remember(parsed, softWarningProvider) {
        parsed?.let { softWarningProvider?.invoke(it) }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        DateTimePickerField(
            text = text,
            onTextChange = { next ->
                text = next
                if (quickActionSelected) quickActionSelected = false
            },
            parsedDateTime = parsed,
            fallbackDateTime = fallbackDateTime,
            isError = isError,
            errorText = errorText,
            softWarningText = softWarning,
            pickerExpanded = pickerExpanded,
            onToggleExpanded = { pickerExpanded = !pickerExpanded },
            enableSeconds = enableSeconds,
            enableSmartPaste = enableSmartPaste,
            quickAction = quickAction,
            quickActionSelected = quickActionSelected,
            onQuickActionClick = if (quickAction != null) {
                {
                    if (quickActionSelected) {
                        quickActionSelected = false
                    } else {
                        val target = if (enableSeconds) {
                            quickAction.targetDateTime.withNano(0)
                        } else {
                            quickAction.targetDateTime.withSecond(0).withNano(0)
                        }
                        quickActionSelected = true
                        fallbackDateTime = target
                        text = DateTimeSmartParser.format(target, enableSeconds)
                    }
                }
            } else null,
            onPickedDateTime = { dt ->
                val clean = if (enableSeconds) dt.withNano(0) else dt.withSecond(0).withNano(0)
                fallbackDateTime = clean
                text = DateTimeSmartParser.format(clean, enableSeconds)
                if (quickActionSelected) quickActionSelected = false
            }
        )

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (onCancel != null) {
                AppButton(
                    text = "取消",
                    onClick = onCancel,
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.weight(1f)
                )
            }
            AppButton(
                text = "确定",
                onClick = { parsed?.let(onConfirm) },
                enabled = parsed != null,
                style = AppButtonStyle.Primary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * 安卓半屏底部抽屉形态（#F4F5F7 底色、顶部 16.dp 圆角、36×4dp 把手、底部预留 navigationBarsPadding）。
 */
@Composable
fun MinimalDateTimePickerSheet(
    visible: Boolean,
    title: String = "设置修改时间",
    initialDateTime: LocalDateTime,
    initialExpanded: Boolean = false,
    enableSeconds: Boolean = true,
    enableSmartPaste: Boolean = true,
    quickAction: DateTimeQuickAction? = null,
    softWarningProvider: ((LocalDateTime) -> String?)? = null,
    onDismiss: () -> Unit,
    onConfirm: (LocalDateTime) -> Unit
) {
    if (!visible) return
    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = title
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            MinimalDateTimePicker(
                initialDateTime = initialDateTime,
                initialExpanded = initialExpanded,
                enableSeconds = enableSeconds,
                enableSmartPaste = enableSmartPaste,
                quickAction = quickAction,
                softWarningProvider = softWarningProvider,
                onConfirm = onConfirm,
                onCancel = onDismiss
            )
        }
    }
}

/**
 * 复用级核心日期时间输入控件：
 * - 输入行：46dp 纯白框（内嵌 32×32dp 日历展开/收起按钮） + 右侧 46dp 快捷辅助按钮
 * - 输入框下方：辅助按钮联动推算说明小字 / 软警示（#B85D00）/ 硬拦截错误（#C42B2B）
 * - 下方平滑折叠：Segmented 分段条 + 严格锁死 292.dp 等高的「月视图日历 / 年月网格 / 时分秒滚轮」
 */
@Composable
internal fun DateTimePickerField(
    text: String,
    onTextChange: (String) -> Unit,
    parsedDateTime: LocalDateTime?,
    fallbackDateTime: LocalDateTime,
    isError: Boolean,
    pickerExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    labelTrailing: (@Composable () -> Unit)? = null,
    errorText: String? = null,
    softWarningText: String? = null,
    infoNoticeText: String? = null,
    highlightInfoNotice: Boolean = false,
    enableSeconds: Boolean = true,
    enableSmartPaste: Boolean = true,
    enabled: Boolean = true,
    placeholder: String = if (enableSeconds) "YYYY-MM-DD HH:MM:SS" else "YYYY-MM-DD HH:MM",
    quickAction: DateTimeQuickAction? = null,
    quickActionEnabled: Boolean = true,
    quickActionSelected: Boolean = false,
    onQuickActionClick: (() -> Unit)? = null,
    onPickedDateTime: (LocalDateTime) -> Unit
) {
    val colors = AppColor.colors
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var wasFocused by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(PickerTab.CALENDAR) }
    var showYearMonthGrid by remember { mutableStateOf(false) }

    val displayDt = parsedDateTime ?: fallbackDateTime
    var displayedMonth by remember { mutableStateOf(YearMonth.from(displayDt)) }
    LaunchedEffect(parsedDateTime?.year, parsedDateTime?.monthValue) {
        val dt = parsedDateTime ?: return@LaunchedEffect
        val targetYm = YearMonth.from(dt)
        if (displayedMonth != targetYm) displayedMonth = targetYm
    }
    LaunchedEffect(pickerExpanded) {
        if (!pickerExpanded) showYearMonthGrid = false
    }

    val fieldShape = RoundedCornerShape(AppRadius.ctrl)
    val borderColor = when {
        isError -> colors.danger
        focused -> colors.primary
        else -> colors.line
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (label != null || labelTrailing != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (label != null) {
                    Text(
                        text = label,
                        fontSize = AppText.Micro,
                        lineHeight = AppText.MicroLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text3,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (labelTrailing != null) {
                    labelTrailing()
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // ---- 1. 输入行：输入框（内嵌日期图标） + 右侧辅助按钮 ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(AppSize.field)
                    .clip(fieldShape)
                    .background(if (enabled) colors.surfaceCard else colors.surfacePressed)
                    .border(1.dp, borderColor, fieldShape)
                    .padding(start = 12.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = AppTnum.primary.copy(
                        fontWeight = FontWeight.Medium,
                                    color = when {
                            enabled -> colors.text1
                            text.isNotEmpty() -> colors.text2
                            else -> colors.text4
                        }
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { fs ->
                            focused = fs.isFocused
                            if (wasFocused && !fs.isFocused && enabled) {
                                val normalized = DateTimeSmartParser.parse(
                                    input = text,
                                    enableSeconds = enableSeconds,
                                    enableSmartPaste = enableSmartPaste
                                )
                                if (normalized != null) {
                                    val formatted = DateTimeSmartParser.format(normalized, enableSeconds)
                                    if (formatted != text) onTextChange(formatted)
                                }
                            }
                            wasFocused = fs.isFocused
                        },
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty() && placeholder.isNotEmpty()) {
                                Text(
                                    text = placeholder,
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
                Spacer(Modifier.width(6.dp))
                val iconShape = RoundedCornerShape(AppRadius.icon)
                val iconBg = when {
                    !enabled -> Color.Transparent
                    pickerExpanded -> colors.primarySoftBg
                    else -> Color.Transparent
                }
                val iconTint = when {
                    !enabled -> colors.text4
                    pickerExpanded -> colors.primary
                    else -> colors.text3
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(iconShape)
                        .background(iconBg)
                        .clickable(enabled = enabled) {
                            focusManager.clearFocus()
                            onToggleExpanded()
                        }
                        .semantics { contentDescription = if (pickerExpanded) "收起日期时间选择器" else "展开日期时间选择器" },
                    contentAlignment = Alignment.Center
                ) {
                    CalendarGlyph(tint = iconTint, modifier = Modifier.size(17.dp))
                }
            }

            if (quickAction != null && onQuickActionClick != null) {
                QuickActionButton(
                    label = quickAction.label,
                    enabled = quickActionEnabled,
                    selected = quickActionSelected,
                    onClick = onQuickActionClick
                )
            }
        }

        // ---- 2. 输入框下方联动说明（选中辅助按钮后替换默认说明文案，展开/收起均带平滑动画）----
        val showQuickExplanation =
            quickActionSelected && quickAction != null && quickAction.explanation.isNotBlank()
        val belowNoticeText = if (showQuickExplanation) quickAction!!.explanation else infoNoticeText
        var cachedNoticeText by remember { mutableStateOf("") }
        var cachedNoticeHighlight by remember { mutableStateOf(false) }
        if (!belowNoticeText.isNullOrBlank()) {
            cachedNoticeText = belowNoticeText
            cachedNoticeHighlight = showQuickExplanation || highlightInfoNotice
        }
        AnimatedVisibility(
            visible = !belowNoticeText.isNullOrBlank(),
            enter = fadeIn(tween(150)) + expandVertically(spring(dampingRatio = 0.88f, stiffness = 420f)),
            exit = fadeOut(tween(120)) + shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 420f))
        ) {
            Row(
                modifier = Modifier.padding(top = 7.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = if (cachedNoticeHighlight) colors.primary else colors.text3,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = cachedNoticeText,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3
                )
            }
        }

        val validationVisible = (isError && !errorText.isNullOrBlank()) || !softWarningText.isNullOrBlank()
        var cachedValidationText by remember { mutableStateOf("") }
        var cachedValidationSoft by remember { mutableStateOf(false) }
        if (isError && !errorText.isNullOrBlank()) {
            cachedValidationText = errorText
            cachedValidationSoft = false
        } else if (!softWarningText.isNullOrBlank()) {
            cachedValidationText = softWarningText
            cachedValidationSoft = true
        }
        AnimatedVisibility(
            visible = validationVisible,
            enter = fadeIn(tween(150)) + expandVertically(spring(dampingRatio = 0.88f, stiffness = 420f)),
            exit = fadeOut(tween(120)) + shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 420f))
        ) {
            Box(modifier = Modifier.padding(top = 7.dp)) {
                ValidationMsgRow(text = cachedValidationText, isSoftWarning = cachedValidationSoft)
            }
        }

        // ---- 3. 可折叠选择面板（日历 & 滚轮切换严格锁死 292.dp 等高）----
        AnimatedVisibility(
            visible = pickerExpanded && enabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .blockSheetDragInsideCard()
                    .clip(RoundedCornerShape(AppRadius.card))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.line, RoundedCornerShape(AppRadius.card))
                    .padding(12.dp)
            ) {
                SegmentedDateTimeTabs(
                    activeTab = activeTab,
                    dateLabel = displayDt.toLocalDate().format(DATE_TAB_FMT),
                    timeLabel = displayDt.toLocalTime().format(if (enableSeconds) TIME_HMS_FMT else TIME_HM_FMT),
                    onSelectTab = { nextTab ->
                        focusManager.clearFocus()
                        activeTab = nextTab
                        if (nextTab == PickerTab.TIME) showYearMonthGrid = false
                    }
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(PICKER_PANEL_HEIGHT)
                        .clipToBounds()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .requiredHeight(PICKER_PANEL_HEIGHT)
                    ) {
                        when (activeTab) {
                            PickerTab.CALENDAR -> {
                                if (showYearMonthGrid) {
                                    YearMonthGridView(
                                        displayedMonth = displayedMonth,
                                        onDismissGrid = { showYearMonthGrid = false },
                                        onSelectYearMonth = { ym ->
                                            displayedMonth = ym
                                            showYearMonthGrid = false
                                        }
                                    )
                                } else {
                                    CalendarMonthView(
                                        displayedMonth = displayedMonth,
                                        selectedDate = displayDt.toLocalDate(),
                                        onToggleYearMonthGrid = { showYearMonthGrid = true },
                                        onChangeMonth = { delta -> displayedMonth = displayedMonth.plusMonths(delta.toLong()) },
                                        onSelectDate = { date ->
                                            displayedMonth = YearMonth.from(date)
                                            val cleanTime = if (enableSeconds) {
                                                displayDt.toLocalTime().withNano(0)
                                            } else {
                                                displayDt.toLocalTime().withSecond(0).withNano(0)
                                            }
                                            onPickedDateTime(LocalDateTime.of(date, cleanTime))
                                        }
                                    )
                                }
                            }

                            PickerTab.TIME -> {
                                TimeWheelView(
                                    dateTime = displayDt,
                                    enableSeconds = enableSeconds,
                                    onUpdateTime = { h, m, s ->
                                        val sec = if (enableSeconds) s else 0
                                        onPickedDateTime(
                                            displayDt
                                                .withHour(h)
                                                .withMinute(m)
                                                .withSecond(sec)
                                                .withNano(0)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    enabled: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.ctrl)

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> colors.surfacePressed
            selected -> colors.primarySoftBg
            pressed -> colors.surfacePressed
            else -> colors.surfaceCard
        },
        animationSpec = tween(durationMillis = 150),
        label = "quickActionBg"
    )
    val borderWidth = if (enabled && selected) 1.dp else 0.5.dp
    val border by animateColorAsState(
        targetValue = when {
            !enabled -> colors.line
            selected -> colors.primarySoftBorder
            else -> colors.line
        },
        animationSpec = tween(durationMillis = 150),
        label = "quickActionBorder"
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> colors.text4
            selected -> colors.primary
            else -> colors.text2
        },
        animationSpec = tween(durationMillis = 150),
        label = "quickActionFg"
    )

    Box(
        modifier = Modifier
            .height(AppSize.field)
            .clip(shape)
            .background(bg)
            .border(borderWidth, border, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            fontWeight = FontWeight.Normal,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SegmentedDateTimeTabs(
    activeTab: PickerTab,
    dateLabel: String,
    timeLabel: String,
    onSelectTab: (PickerTab) -> Unit
) {
    val colors = AppColor.colors
    val trackShape = RoundedCornerShape(10.dp)
    val thumbShape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(trackShape)
            .background(colors.surfaceChrome)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val tabs = listOf(
            PickerTab.CALENDAR to "日历 $dateLabel",
            PickerTab.TIME to "时间 $timeLabel"
        )
        tabs.forEach { (tab, title) ->
            val selected = activeTab == tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(thumbShape)
                    .background(if (selected) colors.surfaceCard else Color.Transparent)
                    .clickable { onSelectTab(tab) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = AppTnum.secondary.copy(
                        fontWeight = FontWeight.Normal,
                        color = if (selected) colors.text1 else colors.text3
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CalendarMonthView(
    displayedMonth: YearMonth,
    selectedDate: LocalDate,
    onToggleYearMonthGrid: () -> Unit,
    onChangeMonth: (Int) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val colors = AppColor.colors
    val today = remember { LocalDate.now() }
    val days = remember(displayedMonth) { calendarGridDays(displayedMonth) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(AppRadius.icon))
                    .clickable(onClick = onToggleYearMonthGrid)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${displayedMonth.year}年 ${displayedMonth.monthValue}月",
                    style = AppTnum.primary.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.text1
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                TriangleIndicator(down = true, tint = colors.text2, modifier = Modifier.size(10.dp))
            }
            Spacer(Modifier.weight(1f))
            SmallNavSquareButton(onClick = { onChangeMonth(-1) }, contentDesc = "上一月") {
                ChevronArrow(left = true, tint = colors.text2, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(6.dp))
            SmallNavSquareButton(onClick = { onChangeMonth(1) }, contentDesc = "下一月") {
                ChevronArrow(left = false, tint = colors.text2, modifier = Modifier.size(13.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                Text(
                    text = w,
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text3,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            for (row in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val day = days[row * 7 + col]
                        val inMonth = day.year == displayedMonth.year && day.monthValue == displayedMonth.monthValue
                        val isSelected = day == selectedDate
                        val isToday = day == today
                        val cellShape = RoundedCornerShape(9.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .padding(horizontal = 1.dp)
                                .clip(cellShape)
                                .background(if (isSelected) colors.primary else Color.Transparent)
                                .clickable { onSelectDate(day) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.dayOfMonth.toString(),
                                style = AppTnum.secondary.copy(
                                    fontWeight = when {
                                        isSelected -> FontWeight.Medium
                                        isToday -> FontWeight.Medium
                                        else -> FontWeight.Normal
                                    },
                                    color = when {
                                        isSelected -> Color.White
                                        isToday -> colors.primary
                                        inMonth -> colors.text1
                                        else -> colors.text4
                                    }
                                ),
                                maxLines = 1
                            )
                            if (isToday && !isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 3.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearMonthGridView(
    displayedMonth: YearMonth,
    onDismissGrid: () -> Unit,
    onSelectYearMonth: (YearMonth) -> Unit
) {
    val colors = AppColor.colors
    var gridYear by remember(displayedMonth) { mutableIntStateOf(displayedMonth.year) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(AppRadius.icon))
                    .clickable(onClick = onDismissGrid)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${gridYear}年",
                    style = AppTnum.primary.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.text1
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                TriangleIndicator(down = false, tint = colors.primary, modifier = Modifier.size(10.dp))
            }
            Spacer(Modifier.weight(1f))
            SmallNavSquareButton(
                onClick = { if (gridYear > 1900) gridYear-- },
                contentDesc = "上一年"
            ) {
                ChevronArrow(left = true, tint = colors.text2, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(6.dp))
            SmallNavSquareButton(
                onClick = { if (gridYear < 2100) gridYear++ },
                contentDesc = "下一年"
            ) {
                ChevronArrow(left = false, tint = colors.text2, modifier = Modifier.size(13.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (col in 0 until 3) {
                        val month = row * 3 + col + 1
                        val isCurrent = gridYear == displayedMonth.year && month == displayedMonth.monthValue
                        val shape = RoundedCornerShape(10.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(shape)
                                .background(if (isCurrent) colors.primarySoftBg else colors.surfaceChrome)
                                .border(
                                    width = 1.dp,
                                    color = if (isCurrent) colors.primary else colors.line,
                                    shape = shape
                                )
                                .clickable { onSelectYearMonth(YearMonth.of(gridYear, month)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${month}月",
                                style = AppTnum.secondary.copy(
                                    fontWeight = if (isCurrent) FontWeight.Medium else FontWeight.Normal,
                                    color = if (isCurrent) colors.primary else colors.text1
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeWheelView(
    dateTime: LocalDateTime,
    enableSeconds: Boolean,
    onUpdateTime: (hour: Int, minute: Int, second: Int) -> Unit
) {
    val colors = AppColor.colors
    var latestDtState by remember { mutableStateOf(dateTime) }
    latestDtState = dateTime
    val latestOnUpdate by rememberUpdatedState(onUpdateTime)
    var externalSyncSeq by remember { mutableIntStateOf(0) }
    val presets = PRESETS_TIME

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. 顶部列头
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WheelColumnHeader("时", Modifier.weight(1f))
            WheelColumnHeader("分", Modifier.weight(1f))
            if (enableSeconds) {
                WheelColumnHeader("秒", Modifier.weight(1f))
            }
        }

        // 2. 210.dp 滚轮舞台（5 行 × 42.dp）
        val dragGuard = LocalBottomSheetDragGuard.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .requiredHeight(WHEEL_STAGE_HEIGHT)
                .pointerInput(dragGuard) {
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
                                repeat(downCount) { dragGuard?.onWheelPointerDown() }
                                repeat(upCount) { dragGuard?.onWheelPointerEnd() }
                            }
                        }
                    } finally {
                        if (activeIds.isNotEmpty()) {
                            repeat(activeIds.size) { dragGuard?.onWheelPointerEnd() }
                            activeIds.clear()
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(WHEEL_ROW_HEIGHT)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceChrome)
            )
            Row(modifier = Modifier.fillMaxSize()) {
                WheelColumn(
                    count = 24,
                    value = dateTime.hour,
                    externalSyncSeq = externalSyncSeq,
                    onValueChange = { h ->
                        val cur = latestDtState
                        if (h != cur.hour) {
                            val next = cur.withHour(h)
                            latestDtState = next
                            latestOnUpdate(next.hour, next.minute, next.second)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                WheelColumn(
                    count = 60,
                    value = dateTime.minute,
                    externalSyncSeq = externalSyncSeq,
                    onValueChange = { m ->
                        val cur = latestDtState
                        if (m != cur.minute) {
                            val next = cur.withMinute(m)
                            latestDtState = next
                            latestOnUpdate(next.hour, next.minute, next.second)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                if (enableSeconds) {
                    WheelColumn(
                        count = 60,
                        value = dateTime.second,
                        externalSyncSeq = externalSyncSeq,
                        onValueChange = { s ->
                            val cur = latestDtState
                            if (s != cur.second) {
                                val next = cur.withSecond(s)
                                latestDtState = next
                                latestOnUpdate(next.hour, next.minute, next.second)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(colors.surfaceCard, colors.surfaceCard.copy(alpha = 0f))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(colors.surfaceCard.copy(alpha = 0f), colors.surfaceCard)
                        )
                    )
            )
        }

        // 3. 底部快捷时间胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                val isSelected = dateTime.hour == preset.hour &&
                    dateTime.minute == preset.minute &&
                    (!enableSeconds || dateTime.second == preset.second)
                val pillShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(pillShape)
                        .background(if (isSelected) colors.primarySoftBg else colors.surfaceChrome)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) colors.primarySoftBorder else colors.line,
                            shape = pillShape
                        )
                        .clickable {
                            externalSyncSeq++
                            latestDtState = latestDtState
                                .withHour(preset.hour)
                                .withMinute(preset.minute)
                                .withSecond(preset.second)
                            latestOnUpdate(preset.hour, preset.minute, preset.second)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        style = AppTnum.micro.copy(
                            fontWeight = FontWeight.Normal,
                            color = if (isSelected) colors.primary else colors.text2
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun WheelColumnHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = AppText.Micro,
        lineHeight = AppText.MicroLine,
        fontWeight = FontWeight.Medium,
        color = AppColor.colors.text3,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
    )
}

internal fun nearestCircularWheelIndex(
    currentRawIndex: Int,
    targetModValue: Int,
    count: Int,
    virtualCount: Int
): Int {
    val safeCount = count.coerceAtLeast(1)
    val modTarget = ((targetModValue % safeCount) + safeCount) % safeCount
    val curMod = ((currentRawIndex % safeCount) + safeCount) % safeCount
    var delta = modTarget - curMod
    if (delta > safeCount / 2) delta -= safeCount
    if (delta < -safeCount / 2) delta += safeCount
    val candidate = currentRawIndex + delta
    return when {
        candidate < 0 -> candidate + safeCount
        candidate >= virtualCount -> candidate - safeCount
        else -> candidate
    }.coerceIn(0, (virtualCount - 1).coerceAtLeast(0))
}

@Composable
private fun WheelColumn(
    count: Int,
    value: Int,
    externalSyncSeq: Int = 0,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppColor.colors
    val clamped = value.coerceIn(0, count - 1)
    val virtualCount = remember(count) { count * 400 }
    val midBase = remember(count) { (virtualCount / 2 / count) * count }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = midBase + clamped)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val latestValue by rememberUpdatedState(clamped)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var lastReportedValue by remember { mutableIntStateOf(clamped) }
    var handledExternalSeq by remember { mutableIntStateOf(externalSyncSeq) }
    var lastAppliedSeq by remember { mutableIntStateOf(externalSyncSeq) }

    // 快捷时间标签被点击时，立即同步屏蔽正在惯性滑行的滚轮回写，防止下一帧覆盖预设时间
    if (externalSyncSeq != handledExternalSeq) {
        handledExternalSeq = externalSyncSeq
        lastReportedValue = clamped
        isProgrammaticScroll = true
    }

    val centeredRawIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf midBase + latestValue
            val centerY = (info.viewportStartOffset + info.viewportEndOffset) / 2
            visible.minByOrNull { abs((it.offset + it.size / 2) - centerY) }?.index ?: (midBase + latestValue)
        }
    }

    // 响应外部修改（快捷标签/文本编辑/快捷操作）：即便滚轮仍在惯性滑行，也立即打断惯性并滚动到目标值
    LaunchedEffect(clamped, externalSyncSeq) {
        val forcedExternal = externalSyncSeq != lastAppliedSeq
        lastAppliedSeq = externalSyncSeq
        if (!forcedExternal && clamped == lastReportedValue) return@LaunchedEffect
        if (!forcedExternal && isDragged) return@LaunchedEffect
        lastReportedValue = clamped
        val targetRaw = nearestCircularWheelIndex(centeredRawIndex, clamped, count, virtualCount)
        if (!forcedExternal && centeredRawIndex == targetRaw && !listState.isScrollInProgress) return@LaunchedEffect
        isProgrammaticScroll = true
        try {
            if (centeredRawIndex == targetRaw) {
                listState.scrollToItem(targetRaw)
            } else {
                listState.animateScrollToItem(targetRaw)
            }
        } finally {
            isProgrammaticScroll = false
        }
    }

    // 用户拨动滚轮时，仅在非代码驱动下把当前居中值回调给外层
    LaunchedEffect(listState) {
        snapshotFlow { Triple(listState.isScrollInProgress, isProgrammaticScroll, centeredRawIndex) }
            .distinctUntilChanged()
            .collect { (_, programmatic, rawIdx) ->
                if (!programmatic && rawIdx in 0 until virtualCount) {
                    val modVal = rawIdx % count
                    if (modVal != lastReportedValue) {
                        lastReportedValue = modVal
                        if (modVal != latestValue) latestOnChange(modVal)
                    }
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = 84.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxHeight()
    ) {
        items(count = virtualCount, key = { it }) { rawIdx ->
            val modVal = rawIdx % count
            val isCentered = rawIdx == centeredRawIndex
            val dist = abs(rawIdx - centeredRawIndex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WHEEL_ROW_HEIGHT)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        scope.launch {
                            lastReportedValue = modVal
                            isProgrammaticScroll = true
                            try {
                                listState.animateScrollToItem(rawIdx)
                            } finally {
                                isProgrammaticScroll = false
                            }
                            if (modVal != latestValue) latestOnChange(modVal)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = WHEEL_PAD_FMT.format(modVal),
                    style = AppTnum.primary.copy(
                        fontWeight = if (isCentered) FontWeight.Medium else FontWeight.Normal,
                        color = when {
                            isCentered -> colors.primary
                            dist == 1 -> colors.text2
                            else -> colors.text4
                        }
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SmallNavSquareButton(
    onClick: () -> Unit,
    contentDesc: String,
    content: @Composable () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.icon)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(shape)
            .background(if (pressed) colors.surfacePressed else colors.surfaceCard)
            .border(1.dp, colors.line, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun CalendarGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (minOf(w, h) * 0.11f).coerceAtLeast(1.3f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.12f, h * 0.22f),
            size = Size(w * 0.76f, h * 0.66f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = stroke
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.12f, h * 0.44f),
            end = Offset(w * 0.88f, h * 0.44f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.32f, h * 0.12f),
            end = Offset(w * 0.32f, h * 0.28f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.68f, h * 0.12f),
            end = Offset(w * 0.68f, h * 0.28f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawCircle(color = tint, radius = sw * 0.7f, center = Offset(w * 0.34f, h * 0.64f))
        drawCircle(color = tint, radius = sw * 0.7f, center = Offset(w * 0.52f, h * 0.64f))
        drawCircle(color = tint, radius = sw * 0.7f, center = Offset(w * 0.70f, h * 0.64f))
    }
}

@Composable
private fun ChevronArrow(left: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (minOf(w, h) * 0.13f).coerceAtLeast(1.4f)
        val path = androidx.compose.ui.graphics.Path().apply {
            if (left) {
                moveTo(w * 0.65f, h * 0.20f)
                lineTo(w * 0.32f, h * 0.50f)
                lineTo(w * 0.65f, h * 0.80f)
            } else {
                moveTo(w * 0.35f, h * 0.20f)
                lineTo(w * 0.68f, h * 0.50f)
                lineTo(w * 0.35f, h * 0.80f)
            }
        }
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun TriangleIndicator(down: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            if (down) {
                moveTo(w * 0.14f, h * 0.32f)
                lineTo(w * 0.86f, h * 0.32f)
                lineTo(w * 0.50f, h * 0.74f)
            } else {
                moveTo(w * 0.14f, h * 0.70f)
                lineTo(w * 0.86f, h * 0.70f)
                lineTo(w * 0.50f, h * 0.28f)
            }
            close()
        }
        drawPath(path = path, color = tint)
    }
}

/**
 * 日期范围选择抽屉：用于地图足迹等场景筛选起止日期。
 * 支持点击「开始日期 / 结束日期」标签切换当前编辑端、日历点选区间高亮、年月快速跳转及一键重置全部。
 */
@Composable
fun MinimalDateRangeSheet(
    visible: Boolean,
    minDate: LocalDate,
    maxDate: LocalDate,
    initialStart: LocalDate,
    initialEnd: LocalDate,
    countPhotosInRange: (LocalDate, LocalDate) -> Int,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit
) {
    if (!visible) return
    val colors = AppColor.colors
    val dateFmt = remember { DateTimeFormatter.ofPattern("yyyy年MM月dd日") }
    var startDate by remember(initialStart, minDate, maxDate) {
        mutableStateOf(initialStart.coerceIn(minDate, maxDate))
    }
    var endDate by remember(initialEnd, minDate, maxDate) {
        mutableStateOf(initialEnd.coerceIn(minDate, maxDate))
    }
    var editingStart by remember { mutableStateOf(true) }
    var showYearMonthGrid by remember { mutableStateOf(false) }
    var displayedMonth by remember(initialStart) {
        mutableStateOf(YearMonth.from(initialStart.coerceIn(minDate, maxDate)))
    }

    val rangeStart = minOf(startDate, endDate)
    val rangeEnd = maxOf(startDate, endDate)
    val matchedCount = remember(rangeStart, rangeEnd) {
        countPhotosInRange(rangeStart, rangeEnd)
    }
    val isFullRange = rangeStart == minDate && rangeEnd == maxDate

    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "时间范围"
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DateRangeBoundPill(
                    label = "开始日期",
                    dateText = rangeStart.format(dateFmt),
                    active = editingStart,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        editingStart = true
                        displayedMonth = YearMonth.from(rangeStart)
                        showYearMonthGrid = false
                    }
                )
                DateRangeBoundPill(
                    label = "结束日期",
                    dateText = rangeEnd.format(dateFmt),
                    active = !editingStart,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        editingStart = false
                        displayedMonth = YearMonth.from(rangeEnd)
                        showYearMonthGrid = false
                    }
                )
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(292.dp)
                    .blockSheetDragInsideCard()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceCard)
                    .border(0.5.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (showYearMonthGrid) {
                    YearMonthGridView(
                        displayedMonth = displayedMonth,
                        onDismissGrid = { showYearMonthGrid = false },
                        onSelectYearMonth = { ym ->
                            displayedMonth = ym
                            showYearMonthGrid = false
                        }
                    )
                } else {
                    RangeCalendarMonthView(
                        displayedMonth = displayedMonth,
                        rangeStart = rangeStart,
                        rangeEnd = rangeEnd,
                        minDate = minDate,
                        maxDate = maxDate,
                        onToggleYearMonthGrid = { showYearMonthGrid = true },
                        onChangeMonth = { delta -> displayedMonth = displayedMonth.plusMonths(delta.toLong()) },
                        onSelectDate = { picked ->
                            val clamped = picked.coerceIn(minDate, maxDate)
                            if (editingStart) {
                                startDate = clamped
                                if (clamped.isAfter(endDate)) endDate = clamped
                                editingStart = false
                            } else {
                                if (clamped.isBefore(startDate)) {
                                    endDate = startDate
                                    startDate = clamped
                                } else {
                                    endDate = clamped
                                }
                            }
                            displayedMonth = YearMonth.from(clamped)
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (matchedCount > 0) "该范围内共 $matchedCount 张带位置照片"
                    else "该范围内暂无带位置的照片",
                    style = AppTnum.secondary,
                    color = if (matchedCount > 0) colors.text3 else colors.danger,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isFullRange) {
                    AppTextLink(
                        text = "恢复全部",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        onClick = {
                            startDate = minDate
                            endDate = maxDate
                            editingStart = true
                            displayedMonth = YearMonth.from(minDate)
                            showYearMonthGrid = false
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppButton(
                    text = "取消",
                    onClick = onDismiss,
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = "确定",
                    onClick = { onConfirm(rangeStart, rangeEnd) },
                    enabled = matchedCount > 0,
                    style = AppButtonStyle.Primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DateRangeBoundPill(
    label: String,
    dateText: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (active) colors.primarySoftBg else colors.surfaceCard)
            .border(
                width = if (active) 1.dp else 0.5.dp,
                color = if (active) colors.primary else colors.line,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            color = if (active) colors.primary else colors.text3
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = dateText,
            style = AppTnum.secondary.copy(
                fontWeight = FontWeight.Medium,
                color = if (active) colors.primary else colors.text1
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RangeCalendarMonthView(
    displayedMonth: YearMonth,
    rangeStart: LocalDate,
    rangeEnd: LocalDate,
    minDate: LocalDate,
    maxDate: LocalDate,
    onToggleYearMonthGrid: () -> Unit,
    onChangeMonth: (Int) -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val colors = AppColor.colors
    val days = remember(displayedMonth) { calendarGridDays(displayedMonth) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(AppRadius.icon))
                    .clickable(onClick = onToggleYearMonthGrid)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${displayedMonth.year}年 ${displayedMonth.monthValue}月",
                    style = AppTnum.primary.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.text1
                    ),
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                TriangleIndicator(down = true, tint = colors.text2, modifier = Modifier.size(10.dp))
            }
            Spacer(Modifier.weight(1f))
            SmallNavSquareButton(onClick = { onChangeMonth(-1) }, contentDesc = "上一月") {
                ChevronArrow(left = true, tint = colors.text2, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(6.dp))
            SmallNavSquareButton(onClick = { onChangeMonth(1) }, contentDesc = "下一月") {
                ChevronArrow(left = false, tint = colors.text2, modifier = Modifier.size(13.dp))
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                Text(
                    text = w,
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text3,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            for (row in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 7) {
                        val day = days[row * 7 + col]
                        val inMonth = day.year == displayedMonth.year && day.monthValue == displayedMonth.monthValue
                        val inBounds = !day.isBefore(minDate) && !day.isAfter(maxDate)
                        val isEndpoint = day == rangeStart || day == rangeEnd
                        val inRange = !day.isBefore(rangeStart) && !day.isAfter(rangeEnd)
                        val cellShape = RoundedCornerShape(9.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .padding(horizontal = 1.dp)
                                .clip(cellShape)
                                .background(
                                    when {
                                        isEndpoint -> colors.primary
                                        inRange -> colors.primarySoftBg
                                        else -> Color.Transparent
                                    }
                                )
                                .clickable(enabled = inBounds) { onSelectDate(day) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.dayOfMonth.toString(),
                                style = AppTnum.secondary.copy(
                                    fontWeight = if (isEndpoint) FontWeight.Medium else FontWeight.Normal,
                                    color = when {
                                        isEndpoint -> Color.White
                                        !inBounds -> colors.text4.copy(alpha = 0.5f)
                                        inRange -> colors.primary
                                        inMonth -> colors.text1
                                        else -> colors.text4
                                    }
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
