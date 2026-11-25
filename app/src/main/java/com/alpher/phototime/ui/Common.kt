package com.alpher.phototime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alpher.phototime.RenameTemplate
import com.alpher.phototime.TimeInfer
import java.time.LocalDateTime

/**
 * 进度弹窗：**确定进度**的细圆角条。
 *
 * 原来用的是不确定进度的 `LinearProgressIndicator()` —— 它永远在左右扫，
 * 而我们明明知道「第几张 / 共几张」。看起来就像卡住了，和旁边的数字也对不上。
 *
 * @param done 已经处理完的项数
 * @param total 总项数（0 会被当成 1，避免除零）
 */
@Composable
fun ProgressDialog(title: String, done: Int, total: Int) {
    val safeTotal = total.coerceAtLeast(1)
    val frac = (done.toFloat() / safeTotal).coerceIn(0f, 1f)
    AppAlertDialog(
        onDismissRequest = {},
        title = { Text(title, fontSize = AppText.Title) },
        text = {
            Column {
                Text(
                    "$done / $safeTotal",
                    fontSize = AppText.Label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    strokeCap = StrokeCap.Round
                )
            }
        },
        confirmButton = {}
    )
}

/** 通用卡片：标题 + 内容 */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(AppRadius.card)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = AppText.Emphasis)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** 状态标签的四种语义：成功/自动、警告/低置信、信息/手动、中性/无效 */
enum class BadgeKind { Success, Warn, Info, Neutral }

/**
 * 紧凑状态徽章：12sp Medium、6dp 圆角、浅底深字。
 *
 * 不用高饱和实心块 —— 列表里一排徽章，实心块会盖过真正要看的数据。
 * 深色模式换成「同色相低透明底 + 提亮字」，浅色底在深色页面上会跳出来。
 */
@Composable
fun AppBadge(text: String, kind: BadgeKind, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val bg = when (kind) {
        BadgeKind.Success -> if (dark) AppColor.successBgDark else AppColor.successBg
        BadgeKind.Warn -> if (dark) AppColor.warnBgDark else AppColor.warnBg
        BadgeKind.Info -> if (dark) AppColor.infoBgDark else AppColor.infoBg
        BadgeKind.Neutral -> if (dark) AppColor.neutralBgDark else AppColor.neutralBg
    }
    val fg = when (kind) {
        BadgeKind.Success -> if (dark) AppColor.successFgDark else AppColor.successFg
        BadgeKind.Warn -> if (dark) AppColor.warnFgDark else AppColor.warnFg
        BadgeKind.Info -> if (dark) AppColor.infoFgDark else AppColor.infoFg
        BadgeKind.Neutral -> if (dark) AppColor.neutralFgDark else AppColor.neutralFg
    }
    Box(
        modifier
            .background(bg, RoundedCornerShape(AppRadius.badge))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text,
            fontSize = AppText.Caption,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
    }
}

/**
 * 0.5dp 极细分隔线。
 *
 * 规范里分层靠「冷灰底 + 纯白卡 + 发丝线」，不用阴影；Material 的
 * `HorizontalDivider` 默认 1dp、颜色也偏重，直接用它整页会显得脏。
 */
@Composable
fun AppDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 0.dp,
    color: Color = MaterialTheme.colorScheme.outline
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(0.5.dp)
            .background(color)
    )
}

/**
 * 筛选标签：32dp 高、8dp 圆角、1px 描边。
 *
 * 未选中是白底灰字，选中是**淡主色底 + 主色字 + 淡主色边**（不是实心蓝）——
 * 一排里同时有好几个选中项时，实心块会把整条压得喘不过气。
 */
@Composable
fun AppChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(AppRadius.icon),
        label = label,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surface,
            labelColor = colors.onSurfaceVariant,
            selectedContainerColor = colors.primaryContainer,
            selectedLabelColor = colors.primary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colors.outline,
            selectedBorderColor = colors.primary.copy(alpha = 0.32f)
        )
    )
}

@Composable
fun SwitchRow(
    title: String,
    /** 说明只在真的需要时才给：写得出一句话就别加，界面会干净很多 */
    subtitle: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = AppText.Body)
            if (subtitle != null) {
                Text(subtitle, fontSize = AppText.Label, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun TinyTag(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(text, fontSize = AppText.Caption, color = color, maxLines = 1)
    }
}

/**
 * 小开关按钮。
 *
 * 文字**始终不变**（不加「✓」也不改字重），选中与否只靠颜色区分：
 * 未选中是中性描边，选中是主色描边 + 主色文字 + 淡淡的主色底。
 * 之前靠改文字（「跟随」→「跟随 ✓」）表达选中，文字一跳长度就变，
 * 按钮宽度跟着抖，看着像换了个按钮。
 */
@Composable
fun MiniAction(text: String, active: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(AppRadius.icon)
    Box(
        Modifier
            .height(AppSize.iconButton)
            .clip(shape)
            .background(if (active) colors.primaryContainer else Color.Transparent)
            .border(1.dp, if (active) colors.primary.copy(alpha = 0.32f) else colors.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = AppText.Label,
            color = if (active) colors.primary else colors.onSurfaceVariant
        )
    }
}

/**
 * 多选标记：20dp 圆点。
 *
 * 未选中是白底 + 1.5px 描边，选中是主色实心 + 白勾。
 * 抽出来是为了让「逐条预览」这种列表页也能有一致的多选反馈，
 * 不用各自画一个 Checkbox。
 */
@Composable
fun SelectionBadge(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (selected) colors.primary else colors.surface)
            .border(
                1.5.dp,
                if (selected) colors.primary else colors.outline,
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * 参数表的「标签 : 值」一行。
 *
 * 三种形态，都不改变行高：
 *  - 普通行：只有标签和值
 *  - `onClick != null`：整行可点，值染成主题色（经纬度 → 打开地图）
 *  - `actionLabel != null`：右侧多一个小按钮（位置来源 → 清除位置）
 *
 * 右侧按钮刻意不用 TextButton：它自带 48dp 最小触摸高度，会把参数表撑出一排空洞。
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
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            fontSize = AppText.Label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(78.dp)
        )
        Text(
            value,
            fontSize = AppText.Label,
            color = if (onClick != null) primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                fontSize = AppText.Label,
                color = actionColor ?: primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

/**
 * 时间编辑弹窗：两个输入框
 *  - 拍摄时间 → EXIF
 *  - 修改时间 → 文件 mtime + 媒体库 DATE_MODIFIED
 * 不填写表示这一项保持原值。
 *
 * [followShotOption] 为 true 时（批量场景），修改时间那一行多一个「跟随拍摄时间」开关：
 * 打开后不填具体值，而是让每张照片的修改时间等于**它自己**的拍摄时间。
 * 批量对话框只有一个输入框，填死一个值只能把一批改成同一时刻，这不是用户要的。
 */
/**
 * 全 app 统一的确认对话框。
 *
 * 外观和规范里的 `.dialog` 一致：**纯白底 + 16dp 圆角**，标题 17sp、正文 15sp、
 * 底部一行等宽按钮（42dp 高、12dp 圆角）。和「设置拍摄时间」那个面板的区别只在底色：
 * 面板用页面灰（chrome），确认框用白 —— 白卡才像"盖在页面上的东西"。
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(AppRadius.sheet),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 16.dp)
            ) {
                if (title != null) {
                    title()
                    Spacer(Modifier.height(8.dp))
                }
                if (text != null) text()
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

/** 时间对话框要编辑哪一项：详情页把"拍摄/修改"拆成了两个入口 */
enum class TimePart { BOTH, SHOT, MODIFY }

@Composable
fun TimeEditorDialog(
    title: String,
    /** 副标题（批量时是"将应用到 N 项"）；单张不传，整块不渲染 */
    subject: String = "",
    /** 只显示某一项时用；批量场景仍是 [TimePart.BOTH] */
    field: TimePart = TimePart.BOTH,
    hint: String = "",
    /**
     * 点「使用推断时间」时**直接填进输入框**的具体值。
     *
     * 单张能算出确切时间，填进去比给个开关直观（能看见、能改）；批量每张的推断值都不同，
     * 传 null —— 这时退回"逐张推断"的标记模式（禁用输入框 + 按钮高亮）。
     */
    guessFill: String? = null,
    /** 点「跟随拍摄时间」时直接填进修改框的具体值；语义同 [guessFill] */
    followFill: String? = null,
    /** 输入框下面那行「时间推断自文件名 …」；为空不显示 */
    guessNote: String? = null,
    /** ⓘ 区块里的额外提醒（例如这个格式改不了拍摄时间）；为空只显示通用说明 */
    warning: String? = null,
    initialShot: String,
    initialModify: String,
    onDismiss: () -> Unit,
    /** [useGuess] = 拍摄时间用这张自己的推断时间（逐张算，不需要填值） */
    onConfirm: (LocalDateTime?, LocalDateTime?, Boolean, Boolean) -> Unit
) {
    var shotText by remember { mutableStateOf(initialShot) }
    var modifyText by remember { mutableStateOf(initialModify) }
    var followShot by remember { mutableStateOf(false) }
    var useGuess by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    fun parseAll(): Pair<LocalDateTime?, LocalDateTime?>? {
        fun one(s: String): Pair<Boolean, LocalDateTime?> {
            if (s.isBlank()) return true to null
            val v = TimeInfer.parseFlexible(s) ?: return false to null
            return true to v
        }
        val showShot = field != TimePart.MODIFY
        val showModify = field != TimePart.SHOT
        // 用推断时间 / 不显示这一项时，拍摄时间框不参与解析
        val (ok1, v1) = if (!showShot || useGuess) true to null else one(shotText)
        // 跟随模式 / 不显示这一项时，修改时间框不参与解析
        if (!showModify || followShot) {
            if (!ok1) return null
            return v1 to null
        }
        val (ok2, v2) = one(modifyText)
        if (!ok1 || !ok2) return null
        return v1 to v2
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(AppRadius.sheet),
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    // 左右 16dp（原 20dp）：全部让给输入框 —— 时间串
                    // "2019-04-04 16:07" 在 15sp 下有时会顶到框边、末尾一两位看不到
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 20.dp)
            ) {
                // ---- 标题 + 右上角关闭 ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        fontSize = AppText.Emphasis,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (subject.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        subject,
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(14.dp))

                // ---- 输入框 + 快捷按钮 ----
                if (field != TimePart.MODIFY) {
                    TimeEntryRow(
                        label = if (field == TimePart.BOTH) "拍摄时间" else null,
                        // 能算出确切推断值时按钮就是"填进来"，输入框始终可编辑
                        value = if (guessFill == null && useGuess) "" else shotText,
                        onValueChange = { shotText = it; err = null },
                        enabled = guessFill != null || !useGuess,
                        isError = err != null && (guessFill != null || !useGuess),
                        placeholder = if (guessFill == null && useGuess) "使用推断时间" else "请输入时间",
                        actionLabel = "使用推断时间",
                        actionActive = if (guessFill != null) shotText == guessFill else useGuess,
                        onAction = {
                            if (guessFill != null) {
                                // 再点一次清空，按钮兼当"撤销"
                                shotText = if (shotText == guessFill) "" else guessFill
                            } else {
                                useGuess = !useGuess
                                if (useGuess) shotText = ""
                            }
                            err = null
                        }
                    )
                }
                if (field == TimePart.BOTH) Spacer(Modifier.height(10.dp))
                if (field != TimePart.SHOT) {
                    TimeEntryRow(
                        label = if (field == TimePart.BOTH) "修改时间" else null,
                        value = if (followFill == null && followShot) "" else modifyText,
                        onValueChange = { modifyText = it; err = null },
                        enabled = followFill != null || !followShot,
                        isError = err != null && (followFill != null || !followShot),
                        placeholder = if (followFill == null && followShot) "跟随拍摄时间" else "请输入时间",
                        actionLabel = "跟随拍摄时间",
                        actionActive = if (followFill != null) modifyText == followFill else followShot,
                        onAction = {
                            if (followFill != null) {
                                modifyText = if (modifyText == followFill) "" else followFill
                            } else {
                                followShot = !followShot
                                if (followShot) modifyText = ""
                            }
                            err = null
                        }
                    )
                    // 改 mtime 不是"改照片的拍摄时间"：很多软件（含小米相册）按修改时间
                    // 分组排序，用户得知道这一栏影响的是"相册里的位置"
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.padding(top = 1.dp).size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "部分软件以修改时间作为相册时间线",
                            fontSize = AppText.Label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = AppText.Emphasis
                        )
                    }
                }

                // ---- 格式提醒（红字） / 推断来源（ⓘ + 灰字），二者只出现一个 ----
                // 格式改不了拍摄时间时，"时间推断自文件时间"只会让人误以为有东西可改，
                // 所以这一支只留红字提醒。
                if (!warning.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        warning,
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.error,
                        lineHeight = AppText.Emphasis
                    )
                } else if (!guessNote.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            modifier = Modifier.padding(top = 1.dp).size(15.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            guessNote,
                            fontSize = AppText.Label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = AppText.Emphasis
                        )
                    }
                }

                // ---- 错误 / 补充提示 ----
                val note = err ?: hint.takeIf { it.isNotBlank() }
                if (note != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        note,
                        fontSize = AppText.Label,
                        color = if (err != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // ---- 底部两个等宽按钮 ----
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogButton("取消", Modifier.weight(1f)) { onDismiss() }
                    DialogButton("确定", Modifier.weight(1f), filled = true) {
                        val r = parseAll()
                        if (r == null) {
                            err = "时间格式错误，支持 2019-04-04 / 2019-04-04 16:07"
                        } else {
                            onConfirm(r.first, r.second, followShot, useGuess)
                        }
                    }
                }
            }
        }
    }
}

/** 输入框与右侧 plain 按钮的统一高度：两件东西并排，高度不一致一眼就看出来 */
private val FIELD_HEIGHT = 44.dp

/** 对话框底部按钮高度：和规范里的按钮同高（42dp），不再比输入框更高 */
private val DIALOG_BTN_HEIGHT = AppSize.button

/**
 * 一行输入：白底大圆角输入框 + 右侧 plain 文本按钮。
 *
 * 没用 `OutlinedTextField` —— 它自带 16dp 起始内边距、下划/描边动画和一整套配色，
 * 想让它变成设计稿里那个 56dp 高、16dp 圆角、无下划线的白框反而要覆盖一堆参数。
 */
@Composable
private fun TimeEntryRow(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    isError: Boolean,
    placeholder: String,
    actionLabel: String,
    actionActive: Boolean,
    onAction: () -> Unit
) {
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        if (label != null) {
            Text(label, fontSize = AppText.Label, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(FIELD_HEIGHT)
                    .clip(shape)
                    .background(colors.surface)
                    .border(
                        width = 1.dp,
                        color = if (isError) colors.error else colors.outline,
                        shape = shape
                    )
                    // 框内左右各 10dp（原 12dp）：四边各让 2dp 给文字
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    // 时间就是一段文本，用正文档（14sp）加粗即可；18sp 在 48dp 框里太占地方
                    textStyle = TextStyle(
                        fontSize = AppText.Body,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) {
                                Text(
                                    placeholder,
                                    fontSize = AppText.Body,
                                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                    maxLines = 1
                                )
                            }
                            inner()
                        }
                    }
                )
            }
            // plain 按钮：平时灰字无底色，按下后变主色（浅色底只是提示"这条已经填进去了"），
            // 不给实心填充 —— 免得和右下角的「确定」抢注意力
            val buttonShape = RoundedCornerShape(10.dp)
            Box(
                Modifier
                    // 和输入框同高，两件东西才对得齐；文字居中，不靠 padding 撑高度
                    .height(FIELD_HEIGHT)
                    .clip(buttonShape)
                    .background(
                        if (actionActive) colors.primary.copy(alpha = 0.10f) else Color.Transparent
                    )
                    .clickable(onClick = onAction)
                    // 快捷按钮的左右留白收窄 2dp：它比输入框"次要"，宽度先让给时间
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    actionLabel,
                    fontSize = AppText.Body,
                    color = if (actionActive) colors.primary else colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/** 按钮的三种语义：主操作实心主色、次操作白底描边、破坏性操作浅红底 */
enum class AppButtonStyle { Primary, Secondary, Danger }

/**
 * 全 app 的标准按钮：42dp 高、12dp 圆角、15sp 常规字重。
 *
 * 不用 Material 的 `Button`：它默认是**全圆胶囊**（`ButtonDefaults.shape`），
 * 和这套「12dp 方角」规范不一致；而且每个调用点都得再传一遍 `shape`，迟早漏一个。
 *
 * 主次只靠颜色分：主色实心 / 白底描边 / 浅红底，字重一律不加粗（见 Type.kt 的 labelLarge）。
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
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val bg = when {
        !enabled -> colors.outlineVariant
        style == AppButtonStyle.Primary -> colors.primary
        style == AppButtonStyle.Danger -> colors.errorContainer
        else -> colors.surface
    }
    val fg = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.45f)
        style == AppButtonStyle.Primary -> colors.onPrimary
        style == AppButtonStyle.Danger -> colors.error
        else -> colors.onSurface
    }
    val stroke = when {
        !enabled -> Color.Transparent
        style == AppButtonStyle.Primary -> colors.primary
        style == AppButtonStyle.Danger -> colors.error.copy(alpha = 0.28f)
        else -> colors.outline
    }
    Box(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(AppSize.button)
            .clip(shape)
            .background(bg)
            .border(1.dp, stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = AppText.Emphasis,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 对话框底部的等宽按钮：默认白底描边，[filled] = 主色实心 */
@Composable
private fun DialogButton(
    text: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .height(DIALOG_BTN_HEIGHT)
            .clip(shape)
            .background(if (filled) colors.primary else colors.surface)
            .border(
                width = 1.dp,
                color = if (filled) colors.primary else colors.outline.copy(alpha = 0.9f),
                shape = shape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            // 「取消 / 确定」是这次对话的主操作，用强调档（17sp）而不是正文档；
            // 主次靠颜色（主色实心 / 白底描边）区分，字重不加粗
            fontSize = AppText.Emphasis,
            color = if (filled) colors.onPrimary else colors.onSurface
        )
    }
}

/** 空状态 / 引导卡片 */
@Composable
fun EmptyState(title: String, detail: String, action: String?, onAction: (() -> Unit)?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontSize = AppText.Emphasis, fontWeight = FontWeight.SemiBold)
        Text(
            detail,
            fontSize = AppText.Label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (action != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            AppButton(action, onClick = onAction, style = AppButtonStyle.Secondary)
        }
    }
}

/** 预览一行：旧文件名、用来命名的时刻、是不是视频（视频要用换过前缀的模板） */
data class RenameSample(val oldName: String, val time: LocalDateTime, val isVideo: Boolean)

/**
 * 按拍摄时间批量重命名的对话框。
 *
 * 只负责「收集模板 + 给预览」，真正改名在 `MediaRenamer` 里。
 * 预览用**真实列表里的前几项**算，而不是编一个假时间 —— 用户能一眼看出时区、
 * 补零、重名后缀这些细节对不对，改错了名字的代价可是要找回来的。
 *
 * 视频会套用 [RenameTemplate.videoVariant]：一套模板填一次，照片出 `IMG_…`、视频出 `VID_…`。
 * 认不出前缀时两者同名但扩展名不同，不会撞名，这里会如实说明。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RenameDialog(
    subject: String,
    template: String,
    samples: List<RenameSample>,
    skipCount: Int,
    onTemplate: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(template) }
    val parsed = remember(text) { RenameTemplate.parse(text) }
    val err = parsed.exceptionOrNull()?.message
    val videoTemplate = remember(text) { RenameTemplate.videoVariant(text) }
    val videoParsed = remember(videoTemplate, parsed) {
        if (videoTemplate == text) parsed.getOrNull()
        else RenameTemplate.parse(videoTemplate).getOrNull()
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("按拍摄时间重命名", fontSize = AppText.Title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    subject,
                    fontSize = AppText.Label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; onTemplate(it) },
                    label = { Text("文件名模板", fontSize = AppText.Label) },
                    singleLine = true,
                    isError = err != null,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = AppText.Emphasis),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "扩展名保持不变；重名自动加 _1、_2",
                    fontSize = AppText.Label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (err != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(err, fontSize = AppText.Label, color = MaterialTheme.colorScheme.error)
                }

                Spacer(Modifier.height(10.dp))
                Text("常用写法", fontSize = AppText.Label, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RenameTemplate.PRESETS.forEach { p ->
                        AssistChip(
                            onClick = { text = p; onTemplate(p) },
                            label = {
                                Text(
                                    p,
                                    fontSize = AppText.Caption,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("预览", fontSize = AppText.Label, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                samples.forEach { s ->
                    val use = if (s.isVideo) videoParsed else parsed.getOrNull()
                    val base = use?.let { RenameTemplate.format(it, s.time) }
                    val ext = s.oldName.substringAfterLast('.', "")
                    Text(
                        if (s.isVideo) "视频 · ${s.oldName}" else s.oldName,
                        fontSize = AppText.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "→ " + (base?.let { RenameTemplate.withExt(it, ext) } ?: "模板有误"),
                        fontSize = AppText.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (base != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                }
                if (samples.isEmpty()) {
                    Text(
                        "没有可预览的项（这些项目都缺拍摄时间）",
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (skipCount > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "另有 $skipCount 项没有拍摄时间，会跳过",
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = err == null && samples.isNotEmpty()) {
                Text("重命名")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
