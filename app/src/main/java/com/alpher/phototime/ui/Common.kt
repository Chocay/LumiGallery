package com.alpher.phototime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    AlertDialog(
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
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = AppText.Emphasis)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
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
    val primary = MaterialTheme.colorScheme.primary
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            containerColor = if (active) primary.copy(alpha = 0.12f) else Color.Transparent,
            contentColor = if (active) primary else MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (active) primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.height(36.dp)
    ) {
        Text(text, fontSize = AppText.Label)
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
@Composable
fun TimeEditorDialog(
    title: String,
    subject: String,
    hint: String = "",
    /** 当前值，紧贴文件名下方显示，方便对照着填新值 */
    currentShot: String? = null,
    currentModify: String? = null,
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
        // 用推断时间时拍摄时间框是禁用的，不参与解析
        val (ok1, v1) = if (useGuess) true to null else one(shotText)
        // 跟随模式下修改时间框是禁用的，不参与解析
        if (followShot) {
            if (!ok1) return null
            return v1 to null
        }
        val (ok2, v2) = one(modifyText)
        if (!ok1 || !ok2) return null
        return v1 to v2
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = AppText.Title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    subject,
                    fontSize = AppText.Label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // 当前值紧贴文件名下方，填新值时能直接对照
                if (currentShot != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "现有拍摄：$currentShot",
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (currentModify != null) {
                    Text(
                        "现有修改：$currentModify",
                        fontSize = AppText.Label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))

                TimeField(
                    label = "拍摄时间",
                    sub = "图片 EXIF 信息中的拍摄时间",
                    value = if (useGuess) "" else shotText,
                    onChange = { shotText = it; err = null },
                    isError = err != null && !useGuess,
                    enabled = !useGuess,
                    placeholder = if (useGuess) "使用推断时间" else "留空则不修改",
                    trailing = {
                        MiniAction(text = "使用推断时间", active = useGuess) {
                            useGuess = !useGuess
                            if (useGuess) shotText = ""
                            err = null
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                TimeField(
                    label = "修改时间",
                    sub = "相册时间线依据的文件 mTime 时间",
                    value = if (followShot) "" else modifyText,
                    onChange = { modifyText = it; err = null },
                    isError = err != null && !followShot,
                    enabled = !followShot,
                    placeholder = if (followShot) "跟随拍摄时间" else "留空则不修改",
                    trailing = {
                        // 单张与批量、两个按钮行为完全一致：只切换开关，不改输入框
                        MiniAction(text = "跟随拍摄时间", active = followShot) {
                            followShot = !followShot
                            if (followShot) modifyText = ""
                            err = null
                        }
                    }
                )

                if (err != null || hint.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        err ?: hint,
                        fontSize = AppText.Label,
                        color = if (err != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val r = parseAll()
                if (r == null) err = "时间格式错误，支持 2019-04-04 / 2019-04-04 16:07"
                else onConfirm(r.first, r.second, followShot, useGuess)
            }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun TimeField(
    label: String,
    sub: String,
    value: String,
    onChange: (String) -> Unit,
    isError: Boolean,
    enabled: Boolean = true,
    placeholder: String = "留空则不修改",
    trailing: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = AppText.Label, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Text(
                sub,
                fontSize = AppText.Caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                placeholder = { Text(placeholder, fontSize = AppText.Body) },
                singleLine = true,
                enabled = enabled,
                isError = isError,
                textStyle = TextStyle(fontSize = AppText.Body),
                modifier = Modifier.weight(1f)
            )
            if (trailing != null) {
                Spacer(Modifier.width(4.dp))
                trailing()
            }
        }
    }
}

/** 一行「旧值 → 新值」 */
@Composable
fun TimeLine(label: String, old: LocalDateTime?, target: LocalDateTime?, fmt: String = "yy-MM-dd HH:mm") {
    val changed = target != null && target != old
    val labelColor = if (label.startsWith("拍")) Color(0xFF1B7F4B) else Color(0xFFB26A00)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = AppText.Caption, color = labelColor, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(4.dp))
        Text(
            text = when {
                old == null && !changed -> "—  不变"
                !changed -> "${old!!.format(java.time.format.DateTimeFormatter.ofPattern(fmt))}  不变"
                old == null -> "— → ${target!!.format(java.time.format.DateTimeFormatter.ofPattern(fmt))}"
                else -> "${old.format(java.time.format.DateTimeFormatter.ofPattern(fmt))} → " +
                    target.format(java.time.format.DateTimeFormatter.ofPattern(fmt))
            },
            fontSize = AppText.Label,
            color = if (changed) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            OutlinedButton(onClick = onAction) { Text(action) }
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

    AlertDialog(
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
