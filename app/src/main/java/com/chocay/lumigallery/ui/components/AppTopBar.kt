package com.chocay.lumigallery.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum

/** 所有页面顶栏统一的内容高度（不含状态栏）：56dp */
val TOP_BAR_HEIGHT = 56.dp

/**
 * 全 App 共用的极简冷灰顶栏（52dp 高，底色 #F4F5F7 / #0F1115 与状态栏融为一体，底部 0.5dp 极细分割线）。
 *
 * [navIconSpace] 控制左侧图标位：
 * - 二级页（设置/回收站/地图/详情/预览）有返回箭头 → true，图标位固定 44dp；
 * - 首页没有返回箭头 → 传 false，标题从 16dp 起。
 */
@Composable
fun AppTopBar(
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    navIconSpace: Boolean = true,
    showDivider: Boolean = true,
    backgroundColor: Color = AppColor.colors.surfaceChrome
) {
    val colors = AppColor.colors
    CompositionLocalProvider(LocalContentColor provides colors.text1) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .background(backgroundColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TOP_BAR_HEIGHT)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navIconSpace) {
                    Box(Modifier.size(AppSize.iconButton), contentAlignment = Alignment.Center) {
                        navigationIcon()
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                    navigationIcon()
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    title()
                }
                actions()
            }
            if (showDivider) {
                AppDivider()
            }
        }
    }
}

/**
 * 顶栏图标按钮：44dp × 44dp 热区，12dp 圆角，透明底，按压态为 #14161A 6%（浅）/ #F4F5F7 8%（深）。
 */
@Composable
fun AppTopBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.ctrl)

    Box(
        modifier = modifier
            .size(AppSize.iconButton)
            .clip(shape)
            .background(if (pressed && enabled) colors.iconPressed else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) colors.text1 else colors.text4
        ) {
            content()
        }
    }
}

/**
 * 顶栏右侧文字操作按钮：44dp 高、12dp 圆角、15sp Medium、默认主题强调蓝 #2F6BFF。
 */
@Composable
fun AppTopBarTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = AppColor.colors.primary,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val fg = if (enabled) color else colors.text4

    Row(
        modifier = modifier
            .height(AppSize.iconButton)
            .clip(shape)
            .background(if (pressed && enabled) colors.iconPressed else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides fg) {
                leadingIcon()
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * 详情页中段截断文件名（15sp Medium，tnum）：
 * 保留尾段字符与扩展名，扩展名降级为 42% 透明度。
 */
@Composable
fun MiddleTruncatedFilename(
    filename: String,
    modifier: Modifier = Modifier,
    color: Color = AppColor.colors.text1
) {
    val dot = filename.lastIndexOf('.')
    val hasExt = dot > 0 && dot < filename.lastIndex
    val base = if (hasExt) filename.substring(0, dot) else filename
    val ext = if (hasExt) filename.substring(dot) else ""

    // 尾段保留最后 9 个字符（若基础名够长），其余放进可省略的前段
    val tailLen = if (base.length > 13) 9 else 0
    val head = if (tailLen > 0) base.substring(0, base.length - tailLen) else base
    val tail = if (tailLen > 0) base.substring(base.length - tailLen) else ""

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = head,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            style = AppTnum.style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (tail.isNotEmpty()) {
            Text(
                text = tail,
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                style = AppTnum.style,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
        if (ext.isNotEmpty()) {
            Text(
                text = ext,
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                style = AppTnum.style,
                color = color.copy(alpha = 0.42f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
