package com.alpher.lumigallery.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 严格 4 档固定字号体系（禁止擅自引入其他字号，靠字重与灰度拉层次）：
 *
 * | 档位 | 字号 / 行高 | 用在哪 |
 * | --- | --- | --- |
 * | [Title] | `18.sp` Medium/Bold (LH `24.sp`) | 顶栏主标题、弹窗与半屏面板标题、网格年/月/日分组标题 |
 * | [Primary] | `16.sp` SemiBold/Medium/Regular (LH `22.sp`) | 列表主项、主次按钮（SemiBold）、输入框、浮层菜单项、顶栏文字操作 |
 * | [Secondary] | `14.sp` Regular (LH `20.sp`) | 经纬度、推断理由说明、筛选标签、次级操作文字链、暗色 Toast、等宽存储路径 |
 * | [Micro] | `12.sp` Regular/Medium (LH `16.sp`) | 紧凑状态徽章、底栏图标标签、键值对字段名 |
 */
object AppText {
    val Title = 18.sp
    val TitleLine = 24.sp

    val Primary = 16.sp
    val PrimaryLine = 22.sp

    val Secondary = 14.sp
    val SecondaryLine = 20.sp

    val Micro = 12.sp
    val MicroLine = 16.sp

    // 语义别名，全部严格收敛到 4 档（18 / 16 / 14 / 12sp）
    val Filename = Primary
    val Emphasis = Primary
    val Body = Primary
    val Aux = Secondary
    val Label = Secondary
    val Mono = Secondary
    val Caption = Micro
}

/**
 * 等宽数字：所有日期、时间、经纬度、文件大小、计数均开启 `tnum`。
 *
 * 可直接与 `fontSize` / `color` / `fontWeight` 叠加使用。
 */
object AppTnum {
    val style = TextStyle(fontFeatureSettings = "tnum")
    val primary = TextStyle(
        fontSize = AppText.Primary,
        lineHeight = AppText.PrimaryLine,
        fontFeatureSettings = "tnum"
    )
    val secondary = TextStyle(
        fontSize = AppText.Secondary,
        lineHeight = AppText.SecondaryLine,
        fontFeatureSettings = "tnum"
    )
    val coord = TextStyle(
        fontSize = AppText.Secondary,
        lineHeight = AppText.SecondaryLine,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = "tnum"
    )
    val micro = TextStyle(
        fontSize = AppText.Micro,
        lineHeight = AppText.MicroLine,
        fontFeatureSettings = "tnum"
    )
}

/** Material 组件默认排版，严格对齐 4 档字号（18 / 16 / 14 / 12sp） */
val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
)
