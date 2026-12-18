package com.chocay.lumigallery.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.AlbumEntry
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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

private fun findHitAlbumItem(
    visible: List<LazyGridItemInfo>,
    pos: Offset,
    insetPx: Float = 0f
): LazyGridItemInfo? =
    visible.firstOrNull { item ->
        val maxInsetX = (item.size.width * 0.25f).coerceAtMost(insetPx)
        val maxInsetY = (item.size.height * 0.25f).coerceAtMost(insetPx)
        pos.x >= item.offset.x + maxInsetX &&
            pos.x <= item.offset.x + item.size.width - maxInsetX &&
            pos.y >= item.offset.y + maxInsetY &&
            pos.y <= item.offset.y + item.size.height - maxInsetY
    }

@Composable
fun AlbumList(
    albums: List<AlbumEntry>,
    state: LazyGridState,
    onOpen: (AlbumEntry) -> Unit,
    onReorder: (List<String>) -> Unit = {},
    onChangeCover: (AlbumEntry) -> Unit = {},
    onHideAlbum: (AlbumEntry) -> Unit = {},
    onDeleteAlbum: (AlbumEntry) -> Unit = {},
    modifier: Modifier = Modifier,
    /** 手势条高度：列表要画到屏幕最底下，只靠内容留白躲开那条小白条 */
    bottomInset: Dp = 0.dp
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val edgeZonePx = with(density) { 64.dp.toPx() }
    val maxScrollPerFramePx = with(density) { 18.dp.toPx() }
    val swapInsetPx = with(density) { 10.dp.toPx() }
    val dragSlopPx = with(density) { 12.dp.toPx() }
    val bottomInsetPx = with(density) { bottomInset.toPx() }

    var localOrder by remember { mutableStateOf(albums) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var settlingKey by remember { mutableStateOf<String?>(null) }
    var menuAlbumKey by remember { mutableStateOf<String?>(null) }
    var hasDragged by remember { mutableStateOf(false) }
    var dragStartOffset by remember { mutableStateOf(Offset.Zero) }
    var grabPointInItem by remember { mutableStateOf(Offset.Zero) }
    var pointerPos by remember { mutableStateOf(Offset.Zero) }
    var lastKnownSlotOffset by remember { mutableStateOf(IntOffset.Zero) }
    var awaitingSwapLayout by remember { mutableStateOf(false) }
    val settleAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    val latestOnReorder by rememberUpdatedState(onReorder)

    // 仅在非拖拽、非归位动画期间同步外部列表，避免拖拽中途被重组重置顺序
    LaunchedEffect(albums, draggingKey, settlingKey) {
        if (draggingKey == null && settlingKey == null) {
            localOrder = albums
        }
    }

    // 每次交换顺序后，等 LazyVerticalGrid 真正完成一帧布局再允许下一次交换，彻底消除来回跳变
    LaunchedEffect(localOrder) {
        if (awaitingSwapLayout) {
            withFrameNanos { }
            awaitingSwapLayout = false
        }
    }

    fun currentSlotOffsetFor(key: String): IntOffset {
        val live = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.offset
        if (live != null) {
            lastKnownSlotOffset = live
            return live
        }
        return lastKnownSlotOffset
    }

    fun currentDragTranslationFor(key: String): Offset {
        if (!hasDragged) return Offset.Zero
        val slot = currentSlotOffsetFor(key)
        return Offset(
            x = (pointerPos.x - grabPointInItem.x) - slot.x,
            y = (pointerPos.y - grabPointInItem.y) - slot.y
        )
    }

    fun swapIfNeeded(pos: Offset) {
        if (awaitingSwapLayout) return
        val key = draggingKey ?: return
        val vis = state.layoutInfo.visibleItemsInfo
        val hit = findHitAlbumItem(vis, pos, swapInsetPx) ?: return
        val hitKey = hit.key as? String ?: return
        if (hitKey == key) return
        val fromIdx = localOrder.indexOfFirst { it.key == key }
        val toIdx = localOrder.indexOfFirst { it.key == hitKey }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return
        awaitingSwapLayout = true
        localOrder = moveAlbumListItem(localOrder, fromIdx, toIdx)
    }

    fun finishDrag(cancelled: Boolean = false) {
        val key = draggingKey ?: return
        val didDrag = hasDragged
        if (!didDrag) {
            draggingKey = null
            settlingKey = null
            awaitingSwapLayout = false
            return
        }
        val residual = currentDragTranslationFor(key)
        settlingKey = key
        draggingKey = null
        hasDragged = false
        awaitingSwapLayout = false
        if (!cancelled) {
            latestOnReorder(localOrder.map { it.key })
        }
        scope.launch {
            settleAnim.snapTo(residual)
            settleAnim.animateTo(
                targetValue = Offset.Zero,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            if (settlingKey == key) {
                settlingKey = null
            }
        }
    }

    LaunchedEffect(draggingKey, hasDragged) {
        if (draggingKey == null || !hasDragged) return@LaunchedEffect
        while (isActive && draggingKey != null) {
            withFrameNanos { }
            val vh = (state.layoutInfo.viewportSize.height - bottomInsetPx).coerceAtLeast(1f)
            val py = pointerPos.y
            val speed = when {
                py < edgeZonePx -> -((edgeZonePx - py) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                py > vh - edgeZonePx -> ((py - (vh - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f) * maxScrollPerFramePx
                else -> 0f
            }
            if (speed != 0f) {
                val consumed = state.scrollBy(speed)
                if (consumed != 0f) {
                    swapIfNeeded(pointerPos)
                }
            }
        }
    }

    BackHandler(enabled = menuAlbumKey != null) {
        menuAlbumKey = null
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { startOffset ->
                            val hit = findHitAlbumItem(state.layoutInfo.visibleItemsInfo, startOffset)
                                ?: return@detectDragGesturesAfterLongPress
                            val key = hit.key as? String ?: return@detectDragGesturesAfterLongPress
                            val target = localOrder.firstOrNull { it.key == key }
                            settlingKey = null
                            awaitingSwapLayout = false
                            hasDragged = false
                            dragStartOffset = startOffset
                            lastKnownSlotOffset = hit.offset
                            grabPointInItem = Offset(
                                x = startOffset.x - hit.offset.x,
                                y = startOffset.y - hit.offset.y
                            )
                            pointerPos = startOffset
                            draggingKey = key
                            menuAlbumKey = if (target != null && !target.isAll) key else null
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { change, _ ->
                            if (draggingKey == null) return@detectDragGesturesAfterLongPress
                            change.consume()
                            pointerPos = change.position
                            if (!hasDragged) {
                                if ((change.position - dragStartOffset).getDistance() >= dragSlopPx) {
                                    hasDragged = true
                                    menuAlbumKey = null
                                    swapIfNeeded(change.position)
                                }
                            } else {
                                swapIfNeeded(change.position)
                            }
                        },
                        onDragEnd = { finishDrag(cancelled = false) },
                        onDragCancel = { finishDrag(cancelled = true) }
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
                val isSettling = settlingKey == album.key
                val cardScale by animateFloatAsState(
                    targetValue = if (isDragging) 0.95f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "album_drag_scale"
                )
                val slotModifier = when {
                    isDragging -> Modifier.zIndex(2f)
                    isSettling -> Modifier.zIndex(1f)
                    else -> Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                val cardTransformModifier = when {
                    isDragging -> Modifier.graphicsLayer {
                        val t = currentDragTranslationFor(album.key)
                        translationX = t.x
                        translationY = t.y
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    isSettling -> Modifier.graphicsLayer {
                        val t = settleAnim.value
                        translationX = t.x
                        translationY = t.y
                        scaleX = cardScale
                        scaleY = cardScale
                    }
                    else -> Modifier
                }
                Box(modifier = slotModifier) {
                    Box(modifier = cardTransformModifier) {
                        AlbumCard(
                            album = album,
                            onClick = {
                                if (draggingKey == null) {
                                    if (menuAlbumKey != null) {
                                        menuAlbumKey = null
                                    } else {
                                        onOpen(album)
                                    }
                                }
                            }
                        )
                    }
                    if (menuAlbumKey == album.key && !album.isAll) {
                        AlbumActionPopup(
                            bottomInsetPx = bottomInsetPx,
                            onDismiss = { menuAlbumKey = null },
                            onChangeCover = {
                                menuAlbumKey = null
                                onChangeCover(album)
                            },
                            onHideAlbum = {
                                menuAlbumKey = null
                                onHideAlbum(album)
                            },
                            onDeleteAlbum = {
                                menuAlbumKey = null
                                onDeleteAlbum(album)
                            }
                        )
                    }
                }
            }
        }

        if (menuAlbumKey != null && draggingKey == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { menuAlbumKey = null }
                    }
            )
        }
    }
}

@Composable
private fun AlbumActionPopup(
    bottomInsetPx: Float,
    onDismiss: () -> Unit,
    onChangeCover: () -> Unit,
    onHideAlbum: () -> Unit,
    onDeleteAlbum: () -> Unit
) {
    val colors = AppColor.colors
    val density = LocalDensity.current
    val gapPx = with(density) { 4.dp.roundToPx() }
    val marginPx = with(density) { 8.dp.roundToPx() }
    var placedBelow by remember { mutableStateOf(true) }
    val visibleState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }
    val positionProvider = remember(bottomInsetPx, gapPx, marginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = anchorBounds.left.coerceIn(marginPx, maxX)
                val belowY = anchorBounds.bottom + gapPx
                val maxBottom = (windowSize.height - bottomInsetPx - marginPx).toInt()
                val showBelow = belowY + popupContentSize.height <= maxBottom
                placedBelow = showBelow
                val y = if (showBelow) {
                    belowY
                } else {
                    (anchorBounds.top - popupContentSize.height - gapPx).coerceAtLeast(marginPx)
                }
                return IntOffset(x, y)
            }
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false)
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(150)) + scaleIn(
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                initialScale = 0.90f,
                transformOrigin = TransformOrigin(0.25f, if (placedBelow) 0f else 1f)
            )
        ) {
            Surface(
                shape = RoundedCornerShape(AppRadius.menu),
                color = colors.surfaceCard,
                tonalElevation = 0.dp,
                shadowElevation = 8.dp,
                border = BorderStroke(0.5.dp, colors.line),
                modifier = Modifier.widthIn(min = 148.dp, max = 200.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                    AppDropdownMenuItem(
                        text = "更换封面",
                        onClick = onChangeCover
                    )
                    AppDropdownMenuItem(
                        text = "屏蔽相册",
                        onClick = onHideAlbum
                    )
                    AppDropdownDivider()
                    AppDropdownMenuItem(
                        text = "删除相册",
                        danger = true,
                        onClick = onDeleteAlbum
                    )
                }
            }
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
    val clickInteraction = remember { MutableInteractionSource() }
    // 长按拖动时不触发半透明波纹/白块，点击无水波纹直接打开相册
    Column(
        modifier = modifier
            .clickable(
                interactionSource = clickInteraction,
                indication = null,
                onClick = onClick
            )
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

            // 底部渐变 + 张数（路径已在封面下方展示，封面内不再重复显示相册名）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.68f))
                        )
                    )
                    .padding(start = 10.dp, end = 10.dp, top = 18.dp, bottom = 8.dp)
            ) {
                Text(
                    "${album.photoCount} 项",
                    style = AppTnum.micro,
                    color = Color.White.copy(alpha = 0.90f)
                )
            }
        }

        // 封面下方显示相册路径（全部相册展示「全部照片」）
        Spacer(Modifier.height(4.dp))
        Text(
            text = album.subPath.ifBlank { album.name },
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            color = colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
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
