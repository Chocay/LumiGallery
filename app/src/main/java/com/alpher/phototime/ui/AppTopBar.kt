package com.alpher.phototime.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 全 App 共用的顶栏容器。
 *
 * 只管**骨架**，不管内容：固定 56dp 高、左边一个导航图标位、中间标题撑满、
 * 右边动作区。状态栏留白由调用方用 `Modifier.statusBarsPadding()` 加在外面
 * （有的页面整页已经加过，重复加会把状态栏让出两遍）。
 *
 * 之前四个页面各写一份 Row：相册用 M3 TopAppBar（64dp）、面板 52dp、
 * 地图 52dp、详情页 52dp，还各用一套 padding —— 这就是「详情页顶栏看着不一样」的原因。
 * 现在标题内容仍由各页自己给（详情页显示张数+文件名，相册显示相册名），
 * 但高度、导航图标位置、左右边距全部一致。
 *
 * [navIconSpace] 控制左侧图标位：
 * - 二级页（设置/回收站/地图/详情）有返回箭头 → true，图标位固定 48dp；
 * - **首页没有返回箭头** → 传 false，标题直接贴左，不空出一大段。
 *   首页顶栏单独用一种骨架，这正是「首页『相册』左边空了一大块」的处理。
 */
@Composable
fun AppTopBar(
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    navIconSpace: Boolean = true
) {
    // 必须自己提供内容色：Compose 的 LocalContentColor 默认是**黑色**，
    // 只有 Scaffold/Surface 会按主题覆盖它。相册页包在 Scaffold 里所以图标是白的，
    // 详情页 / 地图页直接放在 Column 里 → 深色模式下返回箭头是黑的，几乎看不见。
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(TOP_BAR_HEIGHT)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (navIconSpace) {
            // 二级页固定 48dp 图标位；首页不需要，见 navIconSpace 说明
            Box(Modifier.size(AppSize.iconButton), contentAlignment = Alignment.CenterStart) {
                navigationIcon()
            }
        } else {
            // 首页没有图标位：给一个 12dp 前导，标题从 16dp 起（Row 自身还有 4dp），
            // 既不像二级页那样空出 48dp，也不会紧贴屏幕边
            androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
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
    }
}

/** 所有页面顶栏统一的内容高度（不含状态栏）。52dp 是这套规范里 app bar 的标准高度 */
val TOP_BAR_HEIGHT = 52.dp
