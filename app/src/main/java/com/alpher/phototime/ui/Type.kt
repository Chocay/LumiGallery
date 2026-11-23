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
 * | [Title] | 18sp | 页面标题、对话框标题 |
 * | [Emphasis] | 18sp | 需要压过正文的标题：分组标题、主按钮 |
 * | [Body] | 14sp | 正文、参数值、按钮文字（主力） |
 * | [Label] | 12sp | 辅助说明、提示、单位 |
 * | [Caption] | 10sp | 角标、极小信息 |
 *
 * 之前有 9/10/11/12/13/14/15/16/18/20/22 共 11 档混用，同一个"按钮文字"
 * 一会儿 13 一会儿 15，视觉上就会忽大忽小。
 */
object AppText {
    val Title = 18.sp
    val Emphasis = 18.sp
    val Body = 14.sp
    val Label = 12.sp
    val Caption = 10.sp
}

/** Material 组件（对话框、按钮、输入框）走的默认排版，与 [AppText] 对齐 */
val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp)
)
