package com.alpher.phototime.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 配色照着一份「极简现代安卓」的组件规范对齐：
 *
 * | 角色 | 浅色 | 用在哪 |
 * | --- | --- | --- |
 * | background | `#F4F5F7` | 页面、面板、对话框的底色（中性灰，不是纯白） |
 * | surface | `#FFFFFF` | 卡片、按钮、输入框、菜单 |
 * | surfaceVariant | `#F8F9FB` | 更浅的分区块（底栏、chip 未选中） |
 * | onSurface | `#14161A` | 主文字 |
 * | onSurfaceVariant | `#5C6470` | 次要文字、说明 |
 * | outline | `#E3E6EB` | 1px 描边、分割线 |
 * | primary | `#2F6BFF` | 主色 |
 *
 * 关键取舍：**页面底不用纯白**，卡片才用纯白 —— 靠明度差分层，不靠阴影。
 * 之前页面底 #F6F7F9 + 卡片白，对比只有 1 个点，卡片边界几乎要靠描边才看得见；
 * 现在底色压到 #F4F5F7，白卡片才真的"浮"起来。
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF0F4FF),
    onPrimaryContainer = Color(0xFF1B3E8F),
    secondary = Color(0xFF5C6470),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDEFF3),
    onSecondaryContainer = Color(0xFF14161A),
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF14161A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14161A),
    surfaceVariant = Color(0xFFF8F9FB),
    onSurfaceVariant = Color(0xFF5C6470),
    outline = Color(0xFFE3E6EB),
    outlineVariant = Color(0xFFEDEFF3),
    error = Color(0xFFC42B2B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFFC42B2B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4D82FF),
    onPrimary = Color(0xFF06122E),
    primaryContainer = Color(0xFF1E3A7A),
    onPrimaryContainer = Color(0xFFDCE7FF),
    secondary = Color(0xFF9CA3AF),
    onSecondary = Color(0xFF14161A),
    secondaryContainer = Color(0xFF252932),
    onSecondaryContainer = Color(0xFFF3F4F6),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF1A1D24),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF15181E),
    onSurfaceVariant = Color(0xFF9CA3AF),
    outline = Color(0xFF282C35),
    outlineVariant = Color(0xFF23262E),
    error = Color(0xFFEF4444),
    onError = Color(0xFF1A0505),
    errorContainer = Color(0xFF3A1A1A),
    onErrorContainer = Color(0xFFEF4444)
)

/**
 * 圆角只有这几档，代码里不要再写裸数字：
 * 卡片 14 / 控件 12 / 面板与对话框 16 / 菜单 12 / Toast 10 / 图标块 8。
 */
object AppRadius {
    val sheet = 16.dp
    val card = 14.dp
    val ctrl = 12.dp
    val menu = 12.dp
    val toast = 10.dp
    /** 筛选标签、缩略图 */
    val icon = 8.dp
    /** 紧凑状态徽章 */
    val badge = 6.dp
}

/** 控件高度：按钮 46、输入框 46、chip 32、图标按钮热区 44 */
object AppSize {
    val button = 46.dp
    val field = 46.dp
    val chip = 32.dp
    val iconButton = 44.dp
}

/**
 * 规范里点名、但 Material 的 ColorScheme 没有对应槽位的几个颜色。
 *
 * 状态标签只用**浅底 + 深字**，不用高饱和实心块 —— 一排徽章摆在列表里时，
 * 实心块会盖过真正要看的数据。
 */
object AppColor {
    /** 三级辅助文字：字段标签、时间戳 */
    val text3 = Color(0xFF6B7280)

    /** 四级弱提示：空状态、禁用文字 */
    val text4 = Color(0xFF8A9099)

    // 浅色模式的状态标签底色/字色
    val successBg = Color(0xFFE8F7EF)
    val successFg = Color(0xFF16794B)
    val warnBg = Color(0xFFFFF4E5)
    val warnFg = Color(0xFFB85D00)
    val infoBg = Color(0xFFEDF3FF)
    val infoFg = Color(0xFF2F6BFF)
    val neutralBg = Color(0xFFF0F2F5)
    val neutralFg = Color(0xFF6B7280)

    // 深色模式用「同色相低透明度底 + 提亮字」，浅底在深色上会跳出来
    val successBgDark = Color(0x2E22C55E)
    val successFgDark = Color(0xFF4ADE80)
    val warnBgDark = Color(0x2EF59E0B)
    val warnFgDark = Color(0xFFFBBF24)
    val infoBgDark = Color(0x2E4D82FF)
    val infoFgDark = Color(0xFF8FB4FF)
    val neutralBgDark = Color(0x299CA3AF)
    val neutralFgDark = Color(0xFF9CA3AF)
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(AppRadius.icon),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(AppRadius.card),
    large = RoundedCornerShape(AppRadius.sheet),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
