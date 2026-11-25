package com.alpher.phototime.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 全 app 的字号阶梯，照着「极简冷灰 + 纯白卡片」规范固定成这几档，
 * 不要再写裸 `fontSize = 13.sp`。
 *
 * | 档位 | 字号 | 用在哪 |
 * | --- | --- | --- |
 * | [Title] | 20sp Medium | 顶栏标题 |
 * | [Filename] | 18sp Medium | 详情页文件名 |
 * | [Emphasis] | 16sp | 列表主项、按钮、输入框、顶栏右侧操作 |
 * | [Body] | 15sp | 次要数据、正文、菜单项 |
 * | [Aux] | 14sp | 辅助说明、经纬度、筛选标签、文字链、Toast |
 * | [Label] | 12sp Medium | 字段微标签、状态徽章 |
 * | [Mono] | 13sp | 路径、原始参数（等宽字体） |
 *
 * 旧代码里的 `Label` 是 12sp、`Caption` 是 10sp，语义已经变了：
 * `Label` 升到 14（辅助说明），`Caption` 升到 12（徽章/角标），
 * 两个名字保留是为了不让几百处调用点全部改一遍。
 */
object AppText {
    val Title = 20.sp
    val Filename = 18.sp
    val Emphasis = 16.sp
    val Body = 15.sp
    val Aux = 14.sp
    val Label = 14.sp
    val Caption = 12.sp
    val Mono = 13.sp
}

/**
 * 等宽数字：日期、时间、经纬度、计数都开 `tnum`。
 *
 * 不开的话，列表里 1 和 8 的宽度不一样，数据一刷新整行字会左右抖。
 * 用法：`Text(..., style = AppTnum.style, fontSize = AppText.Aux)`
 * —— `fontSize` 参数优先于 style 里的字号，两者可以叠加。
 */
object AppTnum {
    val style = TextStyle(fontFeatureSettings = "tnum")
}

/** Material 组件（对话框、按钮、输入框）走的默认排版，与 [AppText] 对齐 */
val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    // 按钮文字一律不加粗：Material 的 Button / TextButton / Chip 默认取这一档
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)
)
