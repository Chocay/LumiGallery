package com.alpher.phototime.ui.screens.dedup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.DedupGroup
import com.alpher.phototime.model.DedupResult
import com.alpher.phototime.model.DedupSensitivity
import com.alpher.phototime.model.PhotoDedup
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppChip
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.BindBackdropListScroll
import com.alpher.phototime.ui.components.FloatingGlassBar
import com.alpher.phototime.ui.components.LocalBackdropBlurState
import com.alpher.phototime.ui.components.backdropSource
import com.alpher.phototime.ui.components.rememberBackdropBlurState
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DEDUP_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

@Composable
internal fun DedupScreen(
    albumName: String,
    photos: List<PhotoItem>,
    sensitivity: DedupSensitivity,
    selectedPaths: Set<String>?,
    listState: LazyListState = rememberLazyListState(),
    onSensitivityChange: (DedupSensitivity) -> Unit,
    onSelectedPathsChange: (Set<String>?) -> Unit,
    onOpenPhoto: (groupItems: List<PhotoItem>, index: Int) -> Unit,
    onDelete: (List<PhotoItem>) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = AppColor.colors
    var analyzing by remember { mutableStateOf(true) }
    var result by remember {
        mutableStateOf(DedupResult(sensitivity, emptyList(), photos.size))
    }

    LaunchedEffect(photos, sensitivity) {
        analyzing = true
        val computed = withContext(Dispatchers.Default) {
            PhotoDedup.analyze(photos, sensitivity)
        }
        result = computed
        analyzing = false
    }

    val allGroupedItems = remember(result) {
        result.groups.flatMap { it.items }
    }
    val validGroupedPaths = remember(allGroupedItems) {
        allGroupedItems.mapTo(HashSet()) { it.path }
    }
    val effectiveSelected = remember(selectedPaths, validGroupedPaths) {
        val raw = selectedPaths ?: emptySet()
        raw.filterTo(HashSet()) { it in validGroupedPaths }
    }
    val selectedItems = remember(allGroupedItems, effectiveSelected) {
        allGroupedItems.filter { it.path in effectiveSelected }
    }
    val selectedBytes = remember(selectedItems) {
        selectedItems.sumOf { it.sizeBytes }
    }

    Scaffold(
        containerColor = colors.surfaceChrome,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar(
                modifier = Modifier
                    .background(colors.surfaceChrome)
                    .statusBarsPadding(),
                title = {
                    Column {
                        Text(
                            text = "相似照片去重",
                            fontSize = AppText.Title,
                            lineHeight = AppText.TitleLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.text1
                        )
                        Text(
                            text = "$albumName · ${result.groups.size} 组相似",
                            style = AppTnum.secondary,
                            color = colors.text3
                        )
                    }
                },
                navigationIcon = {
                    AppTopBarIconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = colors.text1,
                            modifier = Modifier.size(AppSize.topBarIcon)
                        )
                    }
                }
            )
        },
        bottomBar = {}
    ) { innerPadding ->
        val showDedupBar = result.groups.isNotEmpty()
        val dedupBackdropBlur = rememberBackdropBlurState(enabled = showDedupBar)
        BindBackdropListScroll(dedupBackdropBlur, listState)
        CompositionLocalProvider(LocalBackdropBlurState provides dedupBackdropBlur) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(dedupBackdropBlur)
                .background(colors.surfaceChrome)
        ) {
            // 灵敏度切换与快捷选择栏
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceCard)
                    .padding(horizontal = AppSize.pageMargin, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DedupSensitivity.entries.forEach { level ->
                        val active = level == sensitivity
                        AppChip(
                            selected = active,
                            onClick = {
                                if (level != sensitivity) {
                                    onSensitivityChange(level)
                                    onSelectedPathsChange(emptySet())
                                }
                            }
                        ) {
                            Text(level.label, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sensitivity.desc,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = colors.text3,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (result.groups.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "智能选重",
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            fontWeight = FontWeight.Normal,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectedPathsChange(result.defaultDeletePaths()) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "清空",
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            fontWeight = FontWeight.Normal,
                            color = colors.text2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectedPathsChange(emptySet()) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            AppDivider()

            when {
                analyzing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = colors.primary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("正在比对相似照片…", fontSize = AppText.Secondary, color = colors.text3)
                    }
                }

                result.groups.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "未发现重复或高度相似的照片",
                            fontSize = AppText.Primary,
                            fontWeight = FontWeight.Medium,
                            color = colors.text1
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "可尝试切换上方「连拍相似」以扩大比对范围",
                            fontSize = AppText.Secondary,
                            color = colors.text3
                        )
                    }
                }

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = AppSize.pageMargin,
                        end = AppSize.pageMargin,
                        top = 12.dp,
                        bottom = 120.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(result.groups, key = { _, g -> g.id }) { groupIdx, group ->
                        DedupGroupCard(
                            index = groupIdx,
                            group = group,
                            selectedPaths = effectiveSelected,
                            onToggleItem = { path ->
                                val next = if (path in effectiveSelected) {
                                    effectiveSelected - path
                                } else {
                                    effectiveSelected + path
                                }
                                onSelectedPathsChange(next)
                            },
                            onToggleKeepBestOnly = { allDupSelected ->
                                val groupPaths = group.items.map { it.path }.toSet()
                                val next = if (allDupSelected) {
                                    effectiveSelected - groupPaths
                                } else {
                                    (effectiveSelected - groupPaths) +
                                        group.items.filter { it.path != group.keepPath }.map { it.path }
                                }
                                onSelectedPathsChange(next)
                            },
                            onOpenPhoto = { itemIdx -> onOpenPhoto(group.items, itemIdx) }
                        )
                    }
                }
            }
        }
        if (showDedupBar) {
            FloatingGlassBar {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "已选 ${selectedItems.size} 张待清理",
                            style = AppTnum.primary,
                            fontWeight = FontWeight.Medium,
                            color = colors.text1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "预计可释放 ${PhotoDedup.formatBytes(selectedBytes)}",
                            style = AppTnum.secondary,
                            color = colors.text2
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    AppButton(
                        text = "移入回收站 (${selectedItems.size})",
                        onClick = { if (selectedItems.isNotEmpty()) onDelete(selectedItems) },
                        enabled = selectedItems.isNotEmpty(),
                        style = AppButtonStyle.Danger
                    )
                }
            }
        }
        }
        }
    }
}

@Composable
private fun DedupGroupCard(
    index: Int,
    group: DedupGroup,
    selectedPaths: Set<String>,
    onToggleItem: (String) -> Unit,
    onToggleKeepBestOnly: (Boolean) -> Unit,
    onOpenPhoto: (Int) -> Unit
) {
    val colors = AppColor.colors
    val groupSelectedCount = group.items.count { it.path in selectedPaths }
    val allDupSelected = group.items.all { it.path == group.keepPath || it.path in selectedPaths }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppRadius.card))
            .background(colors.surfaceCard)
            .border(0.5.dp, colors.line, RoundedCornerShape(AppRadius.card))
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "第 ${index + 1} 组 · ${group.items.size} 张",
                style = AppTnum.primary,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "已选 $groupSelectedCount 张 · 可省 ${PhotoDedup.formatBytes(group.reclaimableBytes)}",
                style = AppTnum.secondary,
                color = colors.text3,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (allDupSelected) "取消勾选" else "仅留最佳",
                fontSize = AppText.Secondary,
                fontWeight = FontWeight.Normal,
                color = if (allDupSelected) colors.text2 else colors.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onToggleKeepBestOnly(allDupSelected) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(group.items, key = { _, item -> item.path }) { itemIdx, item ->
                DedupThumbTile(
                    item = item,
                    isRecommendedKeep = item.path == group.keepPath,
                    selectedForDelete = item.path in selectedPaths,
                    onToggle = { onToggleItem(item.path) },
                    onPreview = { onOpenPhoto(itemIdx) }
                )
            }
        }
    }
}

@Composable
private fun DedupThumbTile(
    item: PhotoItem,
    isRecommendedKeep: Boolean,
    selectedForDelete: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit
) {
    val colors = AppColor.colors
    val img = rememberImage(path = item.path, targetPx = ImageLoader.THUMB_PX)
    val resText = if (item.params.width > 0 && item.params.height > 0) {
        "${item.params.width}×${item.params.height}"
    } else null

    Column(
        modifier = Modifier.width(114.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfacePressed)
                .border(
                    width = if (selectedForDelete) 2.dp else 0.5.dp,
                    color = if (selectedForDelete) colors.danger else colors.line,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onPreview)
        ) {
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // 左上角仅在推荐项上显示「最佳」标签，去掉「保留 / 待删」标签
            if (isRecommendedKeep) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.primary.copy(alpha = 0.90f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "最佳",
                        fontSize = AppText.Micro,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
            }
            // 右上角勾选框：44dp 无波纹热区，避免触摸时出现半透明方框背景
            val checkInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(44.dp)
                    .clickable(
                        interactionSource = checkInteraction,
                        indication = null,
                        onClick = onToggle
                    )
                    .padding(top = 6.dp, end = 6.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (selectedForDelete) colors.danger else Color.Black.copy(alpha = 0.35f))
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedForDelete) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "已选中删除",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = PhotoDedup.formatBytes(item.sizeBytes) + (resText?.let { " · $it" } ?: ""),
            style = AppTnum.secondary,
            fontWeight = FontWeight.Medium,
            color = colors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.displayTime?.format(DEDUP_TIME_FMT) ?: item.name,
            style = AppTnum.secondary,
            color = colors.text3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
