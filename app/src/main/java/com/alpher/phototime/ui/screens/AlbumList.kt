package com.alpher.phototime.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.AlbumEntry
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import kotlinx.coroutines.isActive

/**
 * 相册列表：一个文件夹一个格子，跟小米相册的「相册」页一个意思。
 *
 * 这里只显示目录名、张数和一张封面，**不读任何 EXIF**，
 * 所以一万张照片也能一两秒就列出全部相册。
 *
 * [state] 由外面持有：进相册后这个列表会离开组合，state 建在这里的话返回时又回到顶部。
 */
internal fun <T> moveAlbumListItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) return items
    val out = items.toMutableList()
    val moved = out.removeAt(fromIndex)
    out.add(toIndex, moved)
    return out
}

private fun findHitAlbumItem(visible: List<LazyGridItemInfo>, pos: Offset): LazyGridItemInfo? =
    visible.firstOrNull { item ->
        pos.x >= item.offset.x &&
            pos.x <= item.offset.x + item.size.width &&
            pos.y >= item.offset.y &&
            pos.y <= item.offset.y + item.size.height
    }

@Composable
fun AlbumList(
    albums: List<AlbumEntry>,
    state: LazyGridState,
    onOpen: (AlbumEntry) -> Unit,
    onReorder: (List<String>) -> Unit = {},
    modifier: Modifier = Modifier,
    /** 手势条高度：列表要画到屏幕最底下，只靠内容留白躲开那条小白条 */
    bottomInset: Dp = 0.dp
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeZonePx = with(density) { 64.dp.toPx() }
    val maxScrollPerFramePx = with(density) { 18.dp.toPx() }
    val bottomInsetPx = with(density) { bottomInset.toPx() }

    var localOrder by remember(albums) { mutableStateOf(albums) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var pointerX by remember { mutableFloatStateOf(0f) }

    val latestOnReorder by rememberUpdatedState(onReorder)

    fun swapIfNeeded(pos: Offset) {
        val key = draggingKey ?: return
        val vis = state.layoutInfo.visibleItemsInfo
        val hit = findHitAlbumItem(vis, pos) ?: return
        val hitKey = hit.key as? String ?: return
        if (hitKey == key) return
        val fromIdx = localOrder.indexOfFirst { it.key == key }
        val toIdx = localOrder.indexOfFirst { it.key == hitKey }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return
        val oldItemOffset = vis.firstOrNull { it.key == key }?.offset
        localOrder = moveAlbumListItem(localOrder, fromIdx, toIdx)
        if (oldItemOffset != null) {
            dragOffset += Offset(
                x = (oldItemOffset.x - hit.offset.x).toFloat(),
                y = (oldItemOffset.y - hit.offset.y).toFloat()
            )
        }
    }

    LaunchedEffect(draggingKey) {
        if (draggingKey == null) return@LaunchedEffect
        while (isActive && draggingKey != null) {
            withFrameNanos { }
            val vh = (state.layoutInfo.viewportSize.height - bottomInsetPx).coerceAtLeast(1f)
            val py = pointerY
            val speed = when {
                py < edgeZonePx -> -((edgeZonePx - py) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                py > vh - edgeZonePx -> ((py - (vh - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                else -> 0f
            }
            if (speed != 0f) {
                val consumed = state.scrollBy(speed)
                if (consumed != 0f) {
                    dragOffset += Offset(0f, consumed)
                    swapIfNeeded(Offset(pointerX, pointerY))
                }
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = state,
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        val hit = findHitAlbumItem(state.layoutInfo.visibleItemsInfo, startOffset)
                            ?: return@detectDragGesturesAfterLongPress
                        val key = hit.key as? String ?: return@detectDragGesturesAfterLongPress
                        draggingKey = key
                        dragOffset = Offset.Zero
                        pointerX = startOffset.x
                        pointerY = startOffset.y
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, dragAmount ->
                        if (draggingKey == null) return@detectDragGesturesAfterLongPress
                        change.consume()
                        dragOffset += dragAmount
                        pointerX = change.position.x
                        pointerY = change.position.y
                        swapIfNeeded(change.position)
                    },
                    onDragEnd = {
                        if (draggingKey != null) {
                            draggingKey = null
                            dragOffset = Offset.Zero
                            latestOnReorder(localOrder.map { it.key })
                        }
                    },
                    onDragCancel = {
                        if (draggingKey != null) {
                            draggingKey = null
                            dragOffset = Offset.Zero
                            latestOnReorder(localOrder.map { it.key })
                        }
                    }
                )
            },
        contentPadding = PaddingValues(
            start = AppSize.pageMargin,
            end = AppSize.pageMargin,
            top = 8.dp,
            bottom = 16.dp + bottomInset
        ),
        horizontalArrangement = Arrangement.spacedBy(AppSize.cardGap),
        verticalArrangement = Arrangement.spacedBy(AppSize.cardGap)
    ) {
        items(localOrder, key = { it.key }) { album ->
            val isDragging = draggingKey == album.key
            val itemModifier = if (isDragging) {
                Modifier
                    .zIndex(1f)
                    .graphicsLayer {
                        translationX = dragOffset.x
                        translationY = dragOffset.y
                        scaleX = 1.04f
                        scaleY = 1.04f
                        shadowElevation = 18f
                    }
            } else {
                Modifier.animateItem()
            }
            AlbumCard(
                album = album,
                modifier = itemModifier,
                onClick = {
                    if (draggingKey == null) onOpen(album)
                }
            )
        }
    }
}

@Composable
private fun AlbumCard(
    album: AlbumEntry,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    // 外层仅用轻量底角（6dp）留出点击水波纹，避免 AppRadius.card 的大圆角切掉下方路径小字
    Column(
        modifier = modifier
            .clip(
                RoundedCornerShape(
                    topStart = AppRadius.card,
                    topEnd = AppRadius.card,
                    bottomStart = 6.dp,
                    bottomEnd = 6.dp
                )
            )
            .clickable(onClick = onClick)
            .padding(bottom = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(AppRadius.card))
                .background(colors.surfaceCard)
        ) {
            val cover = album.coverPath
            if (cover != null) {
                val bmp = rememberImage(cover, ImageLoader.COVER_PX)
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = album.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(16.dp),
                            color = colors.text4
                        )
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (album.isAll) "全部" else "空相册",
                        fontSize = if (album.isAll) AppText.Title else AppText.Primary,
                        lineHeight = if (album.isAll) AppText.TitleLine else AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text3
                    )
                }
            }

            // 底部渐变 + 名称 / 张数
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .padding(start = 10.dp, end = 10.dp, top = 22.dp, bottom = 8.dp)
            ) {
                Column {
                    Text(
                        album.name,
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${album.photoCount} 项",
                        style = AppTnum.micro,
                        color = Color.White.copy(alpha = 0.80f)
                    )
                }
            }
        }

        // 同名目录（DCIM/WeChat 与 Pictures/WeChat）靠这行区分
        Spacer(Modifier.height(4.dp))
        if (album.subPath != album.name) {
            Text(
                album.subPath,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                color = colors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        } else {
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 相册列表为空时 */
@Composable
fun AlbumEmptyState(title: String, detail: String, action: String?, onAction: () -> Unit) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(8.dp))
        Text(
            detail,
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            AppButton(action, onClick = onAction)
        }
    }
}

@Composable
fun LoadingPane() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            strokeWidth = 2.5.dp,
            color = AppColor.colors.primary,
            modifier = Modifier.size(28.dp)
        )
    }
}
