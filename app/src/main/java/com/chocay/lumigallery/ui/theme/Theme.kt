package com.chocay.lumigallery.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 极简冷灰与纯白卡片（Minimalist Neutral Chrome & Card）色彩 Token。
 *
 * 浅色模式：画布/顶栏/抽屉 #F4F5F7，纯白卡片 #FFFFFF，分割线 #E3E6EB，
 * 强调蓝 #2F6BFF，危险红 #C42B2B，四级文字 #14161A / #5C6470 / #6B7280 / #8A9099。
 *
 * 深色模式：画布/顶栏 #0F1115，卡片 #1A1D24，按压态 #262A34，分割线 #2A2E38，
 * 强调蓝 #4D82FF，危险红 #F05252，四级文字 #F4F5F7 / #B0B7C3 / #8A93A2 / #5E6673。
 */
@Immutable
data class AppColors(
    val isDark: Boolean,
    val surfaceChrome: Color,
    val surfaceCard: Color,
    val surfacePressed: Color,
    val iconPressed: Color,
    val line: Color,
    val text1: Color,
    val text2: Color,
    val text3: Color,
    val text4: Color,
    val primary: Color,
    val primarySoftBg: Color,
    val primarySoftBorder: Color,
    val danger: Color,
    val dangerSoftBg: Color,
    val dangerSoftBorder: Color,
    val badgeSuccessBg: Color,
    val badgeSuccessFg: Color,
    val badgeWarnBg: Color,
    val badgeWarnFg: Color,
    val badgeInfoBg: Color,
    val badgeInfoFg: Color,
    val badgeNeutralBg: Color,
    val badgeNeutralFg: Color,
    val grabber: Color,
    val scrim: Color,
    val toastBg: Color,
    val toastFg: Color,
    val toastAction: Color
)

private val LightAppColors = AppColors(
    isDark = false,
    surfaceChrome = Color(0xFFF4F5F7),
    surfaceCard = Color(0xFFFFFFFF),
    surfacePressed = Color(0xFFEDEFF3),
    iconPressed = Color(0x0F14161A), // #14161A 6%
    line = Color(0xFFE3E6EB),
    text1 = Color(0xFF14161A),
    text2 = Color(0xFF5C6470),
    text3 = Color(0xFF6B7280),
    text4 = Color(0xFF8A9099),
    primary = Color(0xFF2F6BFF),
    primarySoftBg = Color(0xFFEDF3FF),
    primarySoftBorder = Color(0xFFC5D8FF),
    danger = Color(0xFFEF4444),
    dangerSoftBg = Color(0xFFFEF2F2),
    dangerSoftBorder = Color(0xFFFECACA),
    badgeSuccessBg = Color(0xFFE8F7EF),
    badgeSuccessFg = Color(0xFF16794B),
    badgeWarnBg = Color(0xFFFFF4E5),
    badgeWarnFg = Color(0xFFB85D00),
    badgeInfoBg = Color(0xFFEDF3FF),
    badgeInfoFg = Color(0xFF2F6BFF),
    badgeNeutralBg = Color(0xFFF0F2F5),
    badgeNeutralFg = Color(0xFF6B7280),
    grabber = Color(0xFFD8DCE2),
    scrim = Color(0x570C0E12),
    toastBg = Color(0xEB14161A), // #14161A 92%
    toastFg = Color(0xFFFFFFFF),
    toastAction = Color(0xFF8FB4FF)
)

private val DarkAppColors = AppColors(
    isDark = true,
    surfaceChrome = Color(0xFF0F1115),
    surfaceCard = Color(0xFF1A1D24),
    surfacePressed = Color(0xFF262A34),
    iconPressed = Color(0x14F4F5F7), // #F4F5F7 8%
    line = Color(0xFF2A2E38),
    text1 = Color(0xFFF4F5F7),
    text2 = Color(0xFFB0B7C3),
    text3 = Color(0xFF8A93A2),
    text4 = Color(0xFF5E6673),
    primary = Color(0xFF4D82FF),
    primarySoftBg = Color(0x244D82FF),
    primarySoftBorder = Color(0x574D82FF),
    danger = Color(0xFFF05252),
    dangerSoftBg = Color(0x24F05252),
    dangerSoftBorder = Color(0x52F05252),
    badgeSuccessBg = Color(0x2622C55E),
    badgeSuccessFg = Color(0xFF4ADE80),
    badgeWarnBg = Color(0x29F59E0B),
    badgeWarnFg = Color(0xFFFBBF24),
    badgeInfoBg = Color(0x294D82FF),
    badgeInfoFg = Color(0xFF7AA2FF),
    badgeNeutralBg = Color(0x249CA3AF),
    badgeNeutralFg = Color(0xFF9CA3AF),
    grabber = Color(0xFF3A3F4B),
    scrim = Color(0x8F000000),
    toastBg = Color(0xF51A1D24), // #1A1D24 96%
    toastFg = Color(0xFFF4F5F7),
    toastAction = Color(0xFF8FB4FF)
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

private val LightColors = lightColorScheme(
    primary = LightAppColors.primary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = LightAppColors.primarySoftBg,
    onPrimaryContainer = LightAppColors.primary,
    secondary = LightAppColors.text2,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = LightAppColors.surfacePressed,
    onSecondaryContainer = LightAppColors.text1,
    background = LightAppColors.surfaceChrome,
    onBackground = LightAppColors.text1,
    surface = LightAppColors.surfaceCard,
    onSurface = LightAppColors.text1,
    surfaceVariant = LightAppColors.surfacePressed,
    onSurfaceVariant = LightAppColors.text2,
    outline = LightAppColors.line,
    outlineVariant = LightAppColors.surfacePressed,
    error = LightAppColors.danger,
    onError = Color(0xFFFFFFFF),
    errorContainer = LightAppColors.dangerSoftBg,
    onErrorContainer = LightAppColors.danger,
    inverseSurface = Color(0xEB14161A),
    inverseOnSurface = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = DarkAppColors.primary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = DarkAppColors.primarySoftBg,
    onPrimaryContainer = DarkAppColors.primary,
    secondary = DarkAppColors.text2,
    onSecondary = DarkAppColors.surfaceChrome,
    secondaryContainer = DarkAppColors.surfacePressed,
    onSecondaryContainer = DarkAppColors.text1,
    background = DarkAppColors.surfaceChrome,
    onBackground = DarkAppColors.text1,
    surface = DarkAppColors.surfaceCard,
    onSurface = DarkAppColors.text1,
    surfaceVariant = DarkAppColors.surfacePressed,
    onSurfaceVariant = DarkAppColors.text2,
    outline = DarkAppColors.line,
    outlineVariant = DarkAppColors.surfacePressed,
    error = DarkAppColors.danger,
    onError = Color(0xFFFFFFFF),
    errorContainer = DarkAppColors.dangerSoftBg,
    onErrorContainer = DarkAppColors.danger,
    inverseSurface = Color(0xF51A1D24),
    inverseOnSurface = Color(0xFFF4F5F7)
)

/**
 * 圆角阶梯（dp）：
 * 底部抽屉/确认框 16 / 内容卡片与列表容器 14 / 主次按钮、输入框、浮层菜单 12 /
 * 暗色 Toast 10 / 筛选标签、缩略图 8 / 状态徽章 6。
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

/**
 * 控件尺寸与页面间距基准（dp）：
 * 按钮 46 / 输入框 46 / chip 32 / 图标按钮热区 44 / 浮层菜单项 42；
 * 页面左右边距 12 / 卡片间垂直间距 10 / 卡片内边距水平 14 垂直 12。
 */
object AppSize {
    val button = 46.dp
    val field = 46.dp
    val chip = 36.dp
    val segmented = 44.dp
    val iconButton = 44.dp
    /** 顶栏图标视觉尺寸：与 19sp 顶栏标题和 56dp 顶栏高度协调统一 */
    val topBarIcon = 24.dp
    val menuItem = 46.dp
    val pageMargin = 12.dp
    val cardGap = 10.dp
    val cardPadH = 14.dp
    val cardPadV = 12.dp
}

/**
 * 语义颜色与浅/深色快速访问器。
 */
object AppColor {
    val colors: AppColors
        @Composable get() = LocalAppColors.current

    val text1: Color @Composable get() = LocalAppColors.current.text1
    val text2: Color @Composable get() = LocalAppColors.current.text2
    val text3: Color @Composable get() = LocalAppColors.current.text3
    val text4: Color @Composable get() = LocalAppColors.current.text4
    val surfaceChrome: Color @Composable get() = LocalAppColors.current.surfaceChrome
    val surfaceCard: Color @Composable get() = LocalAppColors.current.surfaceCard
    val surfacePressed: Color @Composable get() = LocalAppColors.current.surfacePressed
    val iconPressed: Color @Composable get() = LocalAppColors.current.iconPressed
    val line: Color @Composable get() = LocalAppColors.current.line
    val grabber: Color @Composable get() = LocalAppColors.current.grabber

    // 保留静态常量供非 Composable 上下文或向后兼容引用
    val successBg = LightAppColors.badgeSuccessBg
    val successFg = LightAppColors.badgeSuccessFg
    val warnBg = LightAppColors.badgeWarnBg
    val warnFg = LightAppColors.badgeWarnFg
    val infoBg = LightAppColors.badgeInfoBg
    val infoFg = LightAppColors.badgeInfoFg
    val neutralBg = LightAppColors.badgeNeutralBg
    val neutralFg = LightAppColors.badgeNeutralFg

    val successBgDark = DarkAppColors.badgeSuccessBg
    val successFgDark = DarkAppColors.badgeSuccessFg
    val warnBgDark = DarkAppColors.badgeWarnBg
    val warnFgDark = DarkAppColors.badgeWarnFg
    val infoBgDark = DarkAppColors.badgeInfoBg
    val infoFgDark = DarkAppColors.badgeInfoFg
    val neutralBgDark = DarkAppColors.badgeNeutralBg
    val neutralFgDark = DarkAppColors.badgeNeutralFg
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(AppRadius.icon),
    small = RoundedCornerShape(AppRadius.toast),
    medium = RoundedCornerShape(AppRadius.card),
    large = RoundedCornerShape(AppRadius.sheet),
    extraLarge = RoundedCornerShape(AppRadius.sheet)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val appColors = if (dark) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
