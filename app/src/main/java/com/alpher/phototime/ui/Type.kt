package com.alpher.phototime.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 全 app 只有五档字号，不要再写裸 `fontSize = 13.sp`。
 *
 * | 档位 | 字号 | 用在哪 |
 * | --- | --- | --- |
 * | [Title] | 20sp | 页面标题（顶栏）、对话框标题 |
 * | [Emphasis] | 17sp | 需要压过正文的标题：分组标题、对话框里的主按钮 |
 * | [Body] | 15sp | 正文、参数值、普通按钮文字（主力） |
 * | [Label] | 12sp | 辅助说明、提示、单位 |
 * | [Caption] | 10sp | 角标、极小信息 |
 *
 * 之前有 9/10/11/12/13/14/15/16/18/20/22 共 11 档混用，同一个"按钮文字"
 * 一会儿 13 一会儿 15，视觉上就会忽大忽小。
 */
object AppText {
    val Title = 20.sp
    val Emphasis = 17.sp
    val Body = 15.sp
    val Label = 12.sp
    val Caption = 10.sp
}

/** Material 组件（对话框、按钮、输入框）走的默认排版，与 [AppText] 对齐 */
val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    // 按钮文字一律不加粗：Material 的 Button / TextButton / OutlinedButton / Chip
    // 默认取 labelLarge，这里给常规字重，全 app 的按钮就不必各自写一遍
    labelLarge = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp)
)
