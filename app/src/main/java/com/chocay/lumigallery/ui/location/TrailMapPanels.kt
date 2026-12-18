package com.chocay.lumigallery.ui.location

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.chocay.lumigallery.location.GeoCoder
import com.chocay.lumigallery.location.GpxImporter
import com.chocay.lumigallery.location.TrailDayBucket
import com.chocay.lumigallery.location.TrailDistrictGroup
import com.chocay.lumigallery.location.TrailFilterDimension
import com.chocay.lumigallery.location.TrailGeometry
import com.chocay.lumigallery.location.TrailLineMode
import com.chocay.lumigallery.location.TrailMapStyle
import com.chocay.lumigallery.location.TrailMonthBucket
import com.chocay.lumigallery.location.TrailPhotoCluster
import com.chocay.lumigallery.location.TrailRegionBucket
import com.chocay.lumigallery.location.TrailSpaceFilter
import com.chocay.lumigallery.location.TrailSpaceTab
import com.chocay.lumigallery.location.TrailStats
import com.chocay.lumigallery.location.TrailTimeFilter
import com.chocay.lumigallery.location.TrailTimeFilterTab
import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.location.TrailYearBucket
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.ui.components.AppBottomSheet
import com.chocay.lumigallery.ui.components.AppSheetHeader
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppSegmentedControl
import com.chocay.lumigallery.ui.components.AppSelectSurface
import com.chocay.lumigallery.ui.components.AppSelectablePill
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.rememberSheetCornerRadius
import com.chocay.lumigallery.ui.components.FloatingGlassBarContainer
import com.chocay.lumigallery.ui.components.FloatingGlassCircleButton
import com.chocay.lumigallery.ui.components.LiquidGlassSurface
import com.chocay.lumigallery.ui.components.LocalBottomSheetDragGuard
import com.chocay.lumigallery.ui.components.LocalSheetExpanded
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
import com.chocay.lumigallery.ui.components.FastScrollYearAnchor
import com.chocay.lumigallery.ui.components.GalleryFastScroller
import com.chocay.lumigallery.ui.components.GalleryPathThumbnail
import com.chocay.lumigallery.ui.components.GalleryThumbConfig
import com.chocay.lumigallery.ui.components.MorphingFloatingSheet
import com.chocay.lumigallery.ui.components.SolidPlayIcon
import com.chocay.lumigallery.ui.components.SolidStopIcon
import com.chocay.lumigallery.ui.components.TOP_BAR_HEIGHT
import com.chocay.lumigallery.ui.components.TwoStepSheetScrollState
import com.chocay.lumigallery.ui.components.computeStandardMediumSheetHeightPx
import com.chocay.lumigallery.ui.components.morphingSheetDragHandle
import com.chocay.lumigallery.ui.components.rememberFloatingBarMetrics
import com.chocay.lumigallery.ui.components.rememberGalleryImageLoader
import com.chocay.lumigallery.ui.components.rememberIsFastScrolling
import com.chocay.lumigallery.ui.components.rememberMorphingFloatingSheetState
import com.chocay.lumigallery.ui.components.rememberMorphingSheetNestedScroll
import com.chocay.lumigallery.ui.components.twoStepSheetPointerReset
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val PLAYBACK_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val STOP_DATE_HEADER_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")
private val DAY_CARD_SHORT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日")

/** 方案 A 顶栏：通透悬浮三段（左圆返回 + 中间自适应紧凑筛选胶囊 + 右圆更多），不显示相册名 */
@Composable
internal fun TrailTopFloatingBar(
    filterLabel: String,
    isFiltered: Boolean,
    moreMenuOpen: Boolean,
    hasImportedGpx: Boolean,
    unlocatedCount: Int,
    hasFixMissingGps: Boolean,
    onClose: () -> Unit,
    onOpenFilter: () -> Unit,
    onClearFilter: () -> Unit,
    onOpenLayers: () -> Unit,
    onMoreMenuOpenChange: (Boolean) -> Unit,
    onImportGpx: () -> Unit,
    onClearGpx: () -> Unit,
    onExportGpx: () -> Unit,
    onFixMissingGps: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val appColors = AppColor.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FloatingGlassCircleButton(onClick = onClose) {
            Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = appColors.text1,
                modifier = Modifier.size(AppSize.topBarIcon)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassSurface(
                shape = CircleShape,
                shadowElevation = 5.dp,
                modifier = Modifier
                    .height(42.dp)
                    .widthIn(min = 136.dp)
                    .animateContentSize(
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 360f)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(onClick = onOpenFilter)
                        .padding(
                            start = 16.dp,
                            end = if (isFiltered) 10.dp else 14.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = filterLabel,
                        transitionSpec = {
                            (fadeIn(tween(160)) togetherWith fadeOut(tween(120)))
                                .using(SizeTransform(clip = false))
                        },
                        label = "trail_top_capsule_text",
                        modifier = Modifier.weight(1f, fill = false)
                    ) { labelText ->
                        Text(
                            text = labelText,
                            style = AppTnum.secondary.copy(letterSpacing = (-0.3).sp),
                            fontWeight = FontWeight.Medium,
                            color = if (isFiltered) appColors.primary else appColors.text1,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "时间与空间筛选",
                        tint = if (isFiltered) appColors.primary else appColors.text3,
                        modifier = Modifier.size(16.dp)
                    )
                    if (isFiltered) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(appColors.primary.copy(alpha = if (appColors.isDark) 0.22f else 0.12f))
                                .clickable(onClick = onClearFilter),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除筛选",
                                tint = appColors.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        Box {
            FloatingGlassCircleButton(onClick = { onMoreMenuOpenChange(true) }) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "更多",
                    tint = appColors.text1,
                    modifier = Modifier.size(AppSize.topBarIcon)
                )
            }
            AppDropdownMenu(
                expanded = moreMenuOpen,
                onDismissRequest = { onMoreMenuOpenChange(false) }
            ) {
                AppDropdownMenuItem(
                    text = "时间与空间筛选",
                    onClick = {
                        onMoreMenuOpenChange(false)
                        onOpenFilter()
                    }
                )
                AppDropdownMenuItem(
                    text = "地图显示与图层",
                    onClick = {
                        onMoreMenuOpenChange(false)
                        onOpenLayers()
                    }
                )
                AppDropdownDivider()
                AppDropdownMenuItem(
                    text = "导入 GPX 轨迹",
                    onClick = {
                        onMoreMenuOpenChange(false)
                        onImportGpx()
                    }
                )
                if (hasImportedGpx) {
                    AppDropdownMenuItem(
                        text = "清除导入轨迹",
                        danger = true,
                        onClick = {
                            onMoreMenuOpenChange(false)
                            onClearGpx()
                        }
                    )
                }
                AppDropdownMenuItem(
                    text = "导出 GPX 轨迹",
                    onClick = {
                        onMoreMenuOpenChange(false)
                        onExportGpx()
                    }
                )
                if (unlocatedCount > 0 && hasFixMissingGps && onFixMissingGps != null) {
                    AppDropdownDivider()
                    AppDropdownMenuItem(
                        text = "补全未定位（$unlocatedCount 张）",
                        onClick = {
                            onMoreMenuOpenChange(false)
                            onFixMissingGps()
                        }
                    )
                }
            }
        }
    }
}

/** 右上角纯图标圆形玻璃浮钮组：图层配置 + 全景复位，与顶栏右按钮严格对齐 */
@Composable
internal fun TrailTopRightControls(
    hasCustomLayers: Boolean,
    roadLoading: Boolean,
    onOpenLayers: () -> Unit,
    onFitAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appColors = AppColor.colors
    Column(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 58.dp, end = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FloatingGlassCircleButton(
            onClick = onOpenLayers,
            badgeActive = hasCustomLayers && !roadLoading
        ) {
            if (roadLoading) {
                CircularProgressIndicator(
                    strokeWidth = 1.8.dp,
                    color = appColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                MapLayersVectorIcon(
                    tint = if (hasCustomLayers) appColors.primary else appColors.text1,
                    modifier = Modifier.size(AppSize.topBarIcon)
                )
            }
        }
        FloatingGlassCircleButton(onClick = onFitAll) {
            CompassVectorIcon(
                tint = appColors.text1,
                modifier = Modifier.size(AppSize.topBarIcon)
            )
        }
    }
}

/** 极简叠层圆角矢量图标（图层，光学边距对齐 24dp 标准圆角图标） */
@Composable
private fun MapLayersVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val topDiamond = Path().apply {
            moveTo(w * 0.50f, h * 0.17f)
            lineTo(w * 0.84f, h * 0.36f)
            lineTo(w * 0.50f, h * 0.55f)
            lineTo(w * 0.16f, h * 0.36f)
            close()
        }
        drawPath(topDiamond, color = tint, style = stroke)
        val midChevron = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.72f)
            lineTo(w * 0.82f, h * 0.54f)
        }
        drawPath(midChevron, color = tint, style = stroke)
        val botChevron = Path().apply {
            moveTo(w * 0.21f, h * 0.69f)
            lineTo(w * 0.50f, h * 0.85f)
            lineTo(w * 0.79f, h * 0.69f)
        }
        drawPath(botChevron, color = tint.copy(alpha = 0.72f), style = stroke)
    }
}

/** 极简指南针圆角矢量图标（光学边距对齐 24dp 标准圆角图标） */
@Composable
private fun CompassVectorIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.35f
        val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = stroke)

        val needleLen = r * 0.68f
        val needleHalfW = r * 0.24f
        val north = Path().apply {
            moveTo(cx, cy - needleLen)
            lineTo(cx + needleHalfW, cy)
            lineTo(cx - needleHalfW, cy)
            close()
        }
        drawPath(north, color = tint)

        val south = Path().apply {
            moveTo(cx, cy + needleLen)
            lineTo(cx + needleHalfW, cy)
            lineTo(cx - needleHalfW, cy)
            close()
        }
        drawPath(south, color = tint, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 单层紧凑悬浮概览底卡内容（由外层可变形液态玻璃容器承载，支持连续上拖形变为「足迹筛选」抽屉） */
@Composable
internal fun TrailOverviewContent(
    stats: TrailStats,
    importedGpx: GpxImporter.ImportedGpx?,
    gpxMatchedUnlocated: Int,
    canPlay: Boolean,
    onOpenLayers: () -> Unit,
    onPlay: () -> Unit,
    onOpenStopsList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appColors = AppColor.colors
    Column(modifier = modifier.padding(start = 14.dp, end = 14.dp, top = 7.dp, bottom = 10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(width = 32.dp, height = 3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(appColors.grabber)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricCell(value = "${stats.photoCount}", label = "照片", modifier = Modifier.weight(1f))
                MetricCell(value = "${stats.stopCount}", label = "地点", modifier = Modifier.weight(1f))
                MetricCell(
                    value = if (stats.dayCount > 0) "${stats.dayCount} 天" else "—",
                    label = "跨度",
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    value = TrailGeometry.formatDistance(stats.estimatedMeters),
                    label = "估算里程",
                    modifier = Modifier.weight(1.25f)
                )
            }

            if (importedGpx != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(appColors.badgeSuccessBg.copy(alpha = if (appColors.isDark) 0.35f else 0.75f))
                        .clickable(onClick = onOpenLayers)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(appColors.badgeSuccessFg)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = buildString {
                            append("GPX：${importedGpx.name} · ${TrailGeometry.formatDistance(importedGpx.totalMeters)}")
                            if (gpxMatchedUnlocated > 0) append(" · 覆盖 $gpxMatchedUnlocated 张未定位")
                        },
                        style = AppTnum.micro,
                        color = appColors.badgeSuccessFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = appColors.badgeSuccessFg,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(Modifier.height(9.dp))
            val btnShape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppButton(
                    text = "地点列表",
                    onClick = onOpenStopsList,
                    style = AppButtonStyle.Secondary,
                    height = 38.dp,
                    shape = btnShape,
                    modifier = Modifier.weight(1f)
                )
                if (canPlay) {
                    AppButton(
                        text = "播放足迹",
                        onClick = onPlay,
                        style = AppButtonStyle.Primary,
                        height = 38.dp,
                        shape = btnShape,
                        leadingIcon = { tint ->
                            SolidPlayIcon(tint = tint, modifier = Modifier.size(11.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
}

@Composable
private fun MetricCell(value: String, label: String, modifier: Modifier = Modifier) {
    val appColors = AppColor.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = AppTnum.primary,
            fontWeight = FontWeight.Medium,
            color = appColors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            color = appColors.text3
        )
    }
}

/** 停留点照片预览浮卡（地图足迹复用入口） */
@Composable
internal fun StopPhotoPreviewCard(
    cluster: TrailPhotoCluster,
    placeName: String?,
    onClose: () -> Unit,
    onOpenPhoto: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    applyFloatingOuterMargins: Boolean = false,
    photoGroups: List<TrailGeometry.ClusterPhotoGroup> = emptyList()
) {
    val areaTitle = placeName?.takeIf { it.isNotBlank() } ?: Geo.formatHemi(cluster.coverPhoto.wgs)
    StopPhotoPreviewCard(
        title = areaTitle,
        subtitle = TrailGeometry.formatClusterTimeRange(cluster),
        photoKeys = cluster.photos.map { it.key },
        onClose = onClose,
        onOpenPhoto = onOpenPhoto,
        modifier = modifier,
        applyFloatingOuterMargins = applyFloatingOuterMargins,
        photoGroups = photoGroups
    )
}

/**
 * 通用地图停留点照片预览浮卡：
 * - 顶部居中展示合并后的共同行政区标题（不含张数），右侧放关闭按钮；副标题展示时间范围与张数；
 * - 收起态为贴合屏幕底部的液态玻璃悬浮卡（单行横向缩略图）；
 * - 上拖时复用足迹筛选抽屉的确定性高度形变（无 animateContentSize 冲突），平滑展开为大 R 角 5 列网格抽屉。
 */
@Composable
internal fun StopPhotoPreviewCard(
    title: String,
    subtitle: String,
    photoKeys: List<String>,
    onClose: () -> Unit,
    onOpenPhoto: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    applyFloatingOuterMargins: Boolean = false,
    photoGroups: List<TrailGeometry.ClusterPhotoGroup> = emptyList()
) {
    val appColors = AppColor.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val screenHeightDp = cfg.screenHeightDp.dp
    val screenWidthDp = cfg.screenWidthDp.dp
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val maxSheetDp = (screenHeightDp - statusTopDp).coerceAtLeast(360.dp)
    val collapsedApproxDp = 154.dp
    val medSheetPx = computeStandardMediumSheetHeightPx(
        screenHeightPx = with(density) { screenHeightDp.toPx() },
        screenWidthPx = with(density) { screenWidthDp.toPx() },
        statusBarHeightPx = with(density) { statusTopDp.toPx() },
        topBarHeightPx = with(density) { TOP_BAR_HEIGHT.toPx() },
        minHeightPx = with(density) { (collapsedApproxDp + 180.dp).coerceAtMost(maxSheetDp).toPx() },
        maxHeightPx = with(density) { maxSheetDp.toPx() }
    )
    val medExtraDp = with(density) { (medSheetPx - collapsedApproxDp.toPx()).toDp() }.coerceAtLeast(180.dp)
    val maxExtraDp = (maxSheetDp - collapsedApproxDp).coerceAtLeast(medExtraDp)
    val sheetState = rememberMorphingFloatingSheetState(
        medExtraDp = medExtraDp,
        maxExtraDp = maxExtraDp,
        defaultCollapsedDp = collapsedApproxDp
    )
    val gridState = rememberLazyGridState()
    val sheetScrollState = remember { TwoStepSheetScrollState() }
    var isDraggingFastScroller by remember { mutableStateOf(false) }
    val galleryImageLoader = rememberGalleryImageLoader()
    val screenWidthPx = with(density) { screenWidthDp.toPx() }.toInt()
    val thumbTierPx = remember(screenWidthPx) {
        GalleryThumbConfig.forScreenWidth(screenWidthPx).decodePxFor(5)
    }
    val isFastScrolling = rememberIsFastScrolling(
        gridState = gridState,
        isDraggingFastScroller = isDraggingFastScroller,
        columns = 5
    )

    LaunchedEffect(photoKeys) {
        if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
            gridState.scrollToItem(0)
        }
    }

    val gridNestedScroll = rememberMorphingSheetNestedScroll(
        state = sheetState,
        scrollState = sheetScrollState,
        isChildAtTop = {
            gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
        },
        hasPendingSheetDrag = { sheetState.extraPx.value < sheetState.medExtraPx - 0.5f },
        recoverUpCeiling = { sheetState.gestureStartExtra.coerceIn(sheetState.medExtraPx, sheetState.maxExtraPx) },
        settleCeiling = { sheetState.gestureStartExtra.coerceAtLeast(sheetState.medExtraPx) }
    )

    val countText = "${photoKeys.size} 张"
    val metaLine = if (subtitle.isNotBlank()) "$subtitle · $countText" else countText

    MorphingFloatingSheet(
        state = sheetState,
        modifier = modifier,
        applyFloatingOuterMargins = applyFloatingOuterMargins
    ) { openFrac, isCollapsedIdle ->
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (!isCollapsedIdle) Modifier.fillMaxHeight() else Modifier)
                .twoStepSheetPointerReset(sheetScrollState) {
                    sheetState.gestureStartExtra = sheetState.extraPx.value
                    sheetScrollState.gestureScrolledChild =
                        !(gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0)
                }
                .morphingSheetDragHandle(sheetState, scope)
                .padding(bottom = if (applyFloatingOuterMargins) lerp(12.dp, 16.dp, openFrac) else 12.dp)
        ) {
            AppSheetHeader(
                title = title,
                onClose = onClose
            )
            val gridAlpha = (openFrac / 0.16f).coerceIn(0f, 1f)
            val showHeaderMeta = photoGroups.size <= 1 || openFrac < 0.16f
            if (showHeaderMeta) {
                Text(
                    text = metaLine,
                    style = AppTnum.secondary,
                    color = appColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 24.dp)
                        .graphicsLayer {
                            alpha = if (photoGroups.size > 1) 1f - gridAlpha else 1f
                        }
                )
            }
            Spacer(Modifier.height(10.dp))
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isCollapsedIdle) Modifier.weight(1f) else Modifier)
            ) {
                val cellSize = ((maxWidth - 28.dp - 5.dp * 4) / 5f).coerceIn(48.dp, 68.dp)
                val rowAlpha = 1f - gridAlpha
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!isCollapsedIdle) Modifier.fillMaxHeight() else Modifier.height(cellSize))
                        .clipToBounds()
                ) {
                    if (openFrac < 0.20f) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(cellSize)
                                .graphicsLayer { alpha = rowAlpha }
                        ) {
                            itemsIndexed(photoKeys, key = { idx, key -> "${idx}_$key" }) { idx, photoKey ->
                                GalleryPathThumbnail(
                                    pathOrUri = photoKey,
                                    tierPx = thumbTierPx,
                                    imageLoader = galleryImageLoader,
                                    isFastScrolling = false,
                                    placeholderColor = appColors.surfacePressed,
                                    modifier = Modifier
                                        .size(cellSize)
                                        .clip(RoundedCornerShape(AppRadius.icon))
                                        .clickable { onOpenPhoto(idx) }
                                )
                            }
                        }
                    }
                    if (sheetState.extraPx.value > 0.5f) {
                        val totalGridCount = if (photoGroups.size > 1) {
                            photoGroups.sumOf { 1 + it.items.size }
                        } else {
                            photoKeys.size
                        }
                        val groupAnchors = remember(photoGroups, totalGridCount) {
                            if (photoGroups.size <= 1 || totalGridCount <= 1) {
                                emptyList()
                            } else {
                                val denom = (totalGridCount - 1).coerceAtLeast(1).toFloat()
                                var cursor = 0
                                photoGroups.mapIndexed { gIdx, g ->
                                    val anchor = FastScrollYearAnchor(
                                        year = gIdx,
                                        firstItemIndex = cursor,
                                        ratio = (cursor.toFloat() / denom).coerceIn(0.02f, 0.98f),
                                        label = g.title
                                    )
                                    cursor += 1 + g.items.size
                                    anchor
                                }
                            }
                        }
                        LazyVerticalGrid(
                            state = gridState,
                            userScrollEnabled = !isDraggingFastScroller,
                            columns = GridCells.Fixed(5),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(gridNestedScroll)
                                .graphicsLayer { alpha = gridAlpha }
                        ) {
                            if (photoGroups.size > 1) {
                                photoGroups.forEachIndexed { gIdx, group ->
                                    item(
                                        key = "hdr_${gIdx}_${group.title}",
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    top = if (gIdx == 0) 4.dp else 22.dp,
                                                    bottom = 4.dp
                                                )
                                        ) {
                                            Text(
                                                text = group.title,
                                                style = AppTnum.primary.copy(fontWeight = FontWeight.Medium),
                                                color = appColors.text1,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            val metaText = if (group.timeRange.isNotBlank() && group.timeRange != "无拍摄时间") {
                                                "${group.timeRange} · ${group.items.size} 张"
                                            } else {
                                                "${group.items.size} 张"
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = metaText,
                                                style = AppTnum.secondary,
                                                color = appColors.text3,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    gridItems(
                                        items = group.items,
                                        key = { item -> "g_${item.originalIndex}_${item.key}" }
                                    ) { item ->
                                        GalleryPathThumbnail(
                                            pathOrUri = item.key,
                                            tierPx = thumbTierPx,
                                            imageLoader = galleryImageLoader,
                                            isFastScrolling = isFastScrolling,
                                            placeholderColor = appColors.surfacePressed,
                                            modifier = Modifier
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(AppRadius.icon))
                                                .clickable { onOpenPhoto(item.originalIndex) }
                                        )
                                    }
                                }
                            } else {
                                gridItemsIndexed(photoKeys, key = { idx, key -> "g_${idx}_$key" }) { idx, photoKey ->
                                    GalleryPathThumbnail(
                                        pathOrUri = photoKey,
                                        tierPx = thumbTierPx,
                                        imageLoader = galleryImageLoader,
                                        isFastScrolling = isFastScrolling,
                                        placeholderColor = appColors.surfacePressed,
                                        modifier = Modifier
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(AppRadius.icon))
                                            .clickable { onOpenPhoto(idx) }
                                    )
                                }
                            }
                        }
                        if (openFrac > 0.25f && totalGridCount > 15) {
                            GalleryFastScroller(
                                gridState = gridState,
                                totalItemCount = totalGridCount,
                                yearAnchors = groupAnchors,
                                showYearTicks = groupAnchors.size > 1,
                                bubbleInfoProvider = { itemIdx ->
                                    if (photoGroups.size > 1) {
                                        var cursor = 0
                                        var hit: TrailGeometry.ClusterPhotoGroup? = null
                                        for (g in photoGroups) {
                                            val end = cursor + 1 + g.items.size
                                            if (itemIdx < end) {
                                                hit = g
                                                break
                                            }
                                            cursor = end
                                        }
                                        FastScrollBubbleInfo(
                                            dateText = hit?.title ?: title,
                                            locationText = hit?.timeRange?.takeIf { it.isNotBlank() && it != "无拍摄时间" }
                                        )
                                    } else {
                                        FastScrollBubbleInfo(
                                            dateText = title,
                                            locationText = "第 ${(itemIdx + 1).coerceAtMost(photoKeys.size)} / ${photoKeys.size} 张"
                                        )
                                    }
                                },
                                onDraggingChanged = { isDraggingFastScroller = it },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = gridAlpha }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 轨迹回放控制卡（新增「镜头跟随」开关） */
@Composable
internal fun TrailPlaybackCard(
    currentPhoto: TrailTrack.Photo?,
    progress: Float,
    playing: Boolean,
    speed: Float,
    followCamera: Boolean,
    onProgressChange: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenPhoto: (String) -> Unit,
    onExit: () -> Unit
) {
    val appColors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    FloatingGlassBarContainer(
        metrics = barMetrics,
        includeOuterMargins = false
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentPhoto != null) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(AppRadius.icon))
                            .background(appColors.surfaceChrome)
                            .clickable { onOpenPhoto(currentPhoto.key) }
                    ) {
                        val bmp = rememberImage(currentPhoto.key, ImageLoader.THUMB_PX)
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = currentPhoto.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = currentPhoto.time?.format(PLAYBACK_TIME_FMT) ?: "足迹回放",
                            style = AppTnum.secondary,
                            fontWeight = FontWeight.Medium,
                            color = appColors.text1,
                            maxLines = 1
                        )
                        Text(
                            text = currentPhoto.name,
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            color = appColors.text3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text("足迹回放", color = appColors.text1, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.width(6.dp))
                AppSelectablePill(
                    selected = followCamera,
                    onClick = onToggleFollow,
                    height = 28.dp,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 9.dp),
                    surface = AppSelectSurface.OnCard,
                    textStyle = AppTnum.micro
                ) {
                    Text(text = "跟随", maxLines = 1)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${speed.toInt()}x",
                    style = AppTnum.micro,
                    fontWeight = FontWeight.Medium,
                    color = appColors.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(appColors.surfaceChrome)
                        .clickable(onClick = onCycleSpeed)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = appColors.primary,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        if (playing) {
                            SolidStopIcon(tint = Color.White, modifier = Modifier.size(11.dp))
                        } else {
                            SolidPlayIcon(tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(appColors.surfaceChrome.copy(alpha = 0.85f))
                        .clickable(onClick = onExit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "退出回放",
                        tint = appColors.text2,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Slider(
                value = progress.coerceIn(0f, 1f),
                onValueChange = onProgressChange,
                colors = SliderDefaults.colors(
                    thumbColor = appColors.primary,
                    activeTrackColor = appColors.primary,
                    inactiveTrackColor = appColors.line
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
            )
        }
    }
}

/** 统一抽屉 1：地图显示与图层配置（所见即所得底图选卡 + 统一分段器连线 + GPX 管理） */
@Composable
internal fun TrailLayersSheet(
    mapStyle: TrailMapStyle,
    lineMode: TrailLineMode,
    roadLoading: Boolean,
    importedGpx: GpxImporter.ImportedGpx?,
    gpxMatchedUnlocated: Int,
    onSelectStyle: (TrailMapStyle) -> Unit,
    onSelectLineMode: (TrailLineMode) -> Unit,
    onImportGpx: () -> Unit,
    onClearGpx: () -> Unit,
    onDismiss: () -> Unit
) {
    val appColors = AppColor.colors
    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "地图显示"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "底图样式",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = appColors.text1
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MapStylePreviewCard(
                        style = TrailMapStyle.NORMAL,
                        label = "标准",
                        selected = mapStyle == TrailMapStyle.NORMAL,
                        onClick = { onSelectStyle(TrailMapStyle.NORMAL) },
                        modifier = Modifier.weight(1f)
                    )
                    MapStylePreviewCard(
                        style = TrailMapStyle.SATELLITE,
                        label = "卫星",
                        selected = mapStyle == TrailMapStyle.SATELLITE,
                        onClick = { onSelectStyle(TrailMapStyle.SATELLITE) },
                        modifier = Modifier.weight(1f)
                    )
                    MapStylePreviewCard(
                        style = TrailMapStyle.NIGHT,
                        label = "暗夜",
                        selected = mapStyle == TrailMapStyle.NIGHT,
                        onClick = { onSelectStyle(TrailMapStyle.NIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "轨迹连线",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = appColors.text1,
                        modifier = Modifier.weight(1f)
                    )
                    if (roadLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 1.6.dp,
                                color = appColors.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "贴路规划中…",
                                fontSize = AppText.Micro,
                                lineHeight = AppText.MicroLine,
                                color = appColors.primary
                            )
                        }
                    }
                }
                AppSegmentedControl(
                    items = listOf(
                        TrailLineMode.SMART_ARC,
                        TrailLineMode.ROAD_SNAP,
                        TrailLineMode.ILLUMINATE,
                        TrailLineMode.OFF
                    ),
                    selected = lineMode,
                    onSelect = onSelectLineMode,
                    modifier = Modifier.fillMaxWidth(),
                    height = AppSize.segmented,
                    surface = AppSelectSurface.OnChrome,
                    textStyle = AppTnum.secondary
                ) { mode, _ ->
                    Text(
                        text = when (mode) {
                            TrailLineMode.SMART_ARC -> "智能弧线"
                            TrailLineMode.ROAD_SNAP -> "贴合道路"
                            TrailLineMode.ILLUMINATE -> "地图点亮"
                            TrailLineMode.OFF -> "仅看照片"
                        },
                        maxLines = 1
                    )
                }
                Text(
                    text = when (lineMode) {
                        TrailLineMode.SMART_ARC -> "短距实线、中长距弧线，清晰展示离散照片间的行程脉络。"
                        TrailLineMode.ROAD_SNAP -> "按需贴合真实公路或步行道，超远跨城仍保留弧线。"
                        TrailLineMode.ILLUMINATE -> "隐藏照片气泡与连线，以光斑点亮到访区域，点击光斑查看照片。"
                        TrailLineMode.OFF -> "隐藏所有连线，仅展示照片聚合气泡，适合跨年大相册。"
                    },
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    color = appColors.text3
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "外部 GPX 轨迹",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = appColors.text1
                )
                Surface(
                    shape = RoundedCornerShape(AppRadius.card),
                    color = appColors.surfaceChrome,
                    border = BorderStroke(0.5.dp, appColors.line),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = importedGpx?.name ?: "叠加真实运动/自驾轨迹",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                fontWeight = FontWeight.Medium,
                                color = appColors.text1,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (importedGpx != null) {
                                    buildString {
                                        append(TrailGeometry.formatDistance(importedGpx.totalMeters))
                                        if (gpxMatchedUnlocated > 0) append(" · 覆盖 $gpxMatchedUnlocated 张未定位")
                                    }
                                } else {
                                    "支持两步路、佳明、手表等导出的 .gpx 文件"
                                },
                                style = AppTnum.micro,
                                color = if (importedGpx != null) appColors.badgeSuccessFg else appColors.text3,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        if (importedGpx != null) {
                            Text(
                                text = "清除",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                fontWeight = FontWeight.Medium,
                                color = appColors.danger,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppRadius.badge))
                                    .clickable(onClick = onClearGpx)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        } else {
                            Text(
                                text = "导入",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                fontWeight = FontWeight.Medium,
                                color = appColors.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppRadius.badge))
                                    .background(appColors.primary.copy(alpha = if (appColors.isDark) 0.18f else 0.10f))
                                    .clickable {
                                        onDismiss()
                                        onImportGpx()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapStylePreviewCard(
    style: TrailMapStyle,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val appColors = AppColor.colors
    val borderColor = if (selected) appColors.primary else appColors.line
    val borderWidth = if (selected) 1.5.dp else 0.5.dp
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AppRadius.card))
            .background(
                if (selected) appColors.primary.copy(alpha = if (appColors.isDark) 0.16f else 0.08f)
                else appColors.surfaceChrome
            )
            .border(borderWidth, borderColor, RoundedCornerShape(AppRadius.card))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            val w = size.width
            val h = size.height
            when (style) {
                TrailMapStyle.NORMAL -> {
                    drawRect(Color(0xFFF3F5F8))
                    drawRoundRect(
                        color = Color(0xFFDCEEE2),
                        topLeft = Offset(w * 0.08f, h * 0.14f),
                        size = Size(w * 0.34f, h * 0.42f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawLine(Color(0xFFC4DEFF), Offset(0f, h * 0.78f), Offset(w, h * 0.42f), strokeWidth = 6f)
                    drawLine(Color.White, Offset(w * 0.25f, 0f), Offset(w * 0.62f, h), strokeWidth = 4f)
                    drawLine(Color(0xFFE2E6EE), Offset(0f, h * 0.36f), Offset(w, h * 0.58f), strokeWidth = 2.5f)
                }
                TrailMapStyle.SATELLITE -> {
                    drawRect(Color(0xFF21362B))
                    drawOval(Color(0xFF2F4F3B), topLeft = Offset(w * 0.05f, h * 0.10f), size = Size(w * 0.52f, h * 0.58f))
                    drawOval(Color(0xFF395B44), topLeft = Offset(w * 0.52f, h * 0.30f), size = Size(w * 0.44f, h * 0.54f))
                    drawLine(Color(0xFF2B5478), Offset(0f, h * 0.80f), Offset(w, h * 0.44f), strokeWidth = 7f)
                    drawLine(Color(0x66FFFFFF), Offset(w * 0.26f, 0f), Offset(w * 0.64f, h), strokeWidth = 2.2f)
                }
                TrailMapStyle.NIGHT -> {
                    drawRect(Color(0xFF171D28))
                    drawRoundRect(
                        color = Color(0xFF1E2939),
                        topLeft = Offset(w * 0.10f, h * 0.14f),
                        size = Size(w * 0.36f, h * 0.44f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawLine(Color(0xFF243B59), Offset(0f, h * 0.78f), Offset(w, h * 0.42f), strokeWidth = 6f)
                    drawLine(Color(0xFF38537A), Offset(w * 0.25f, 0f), Offset(w * 0.62f, h), strokeWidth = 3f)
                    drawLine(Color(0xFF2B384F), Offset(0f, h * 0.36f), Offset(w, h * 0.58f), strokeWidth = 2f)
                }
            }
            // 迷你蓝色轨迹曲线点缀
            val route = Path().apply {
                moveTo(w * 0.18f, h * 0.68f)
                quadraticTo(w * 0.48f, h * 0.22f, w * 0.82f, h * 0.46f)
            }
            drawPath(
                path = route,
                color = Color(0xFF2F6BFF),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(Color.White, radius = 3.2.dp.toPx(), center = Offset(w * 0.82f, h * 0.46f))
            drawCircle(Color(0xFF2F6BFF), radius = 2.dp.toPx(), center = Offset(w * 0.82f, h * 0.46f))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Medium,
            color = if (selected) appColors.primary else appColors.text2
        )
    }
}

internal fun isTrailFilterListAtTop(
    dimension: TrailFilterDimension,
    timeTab: TrailTimeFilterTab,
    spaceTab: TrailSpaceTab,
    yearListState: LazyListState,
    monthListState: LazyListState,
    dayListState: LazyListState,
    cityListState: LazyListState,
    districtListState: LazyListState,
    scenicListState: LazyListState
): Boolean {
    val active = when (dimension) {
        TrailFilterDimension.TIME -> when (timeTab) {
            TrailTimeFilterTab.YEAR -> yearListState
            TrailTimeFilterTab.MONTH -> monthListState
            TrailTimeFilterTab.DAY -> dayListState
        }
        TrailFilterDimension.SPACE -> when (spaceTab) {
            TrailSpaceTab.CITY -> cityListState
            TrailSpaceTab.DISTRICT -> districtListState
            TrailSpaceTab.SCENIC -> scenicListState
        }
    }
    return active.firstVisibleItemIndex == 0 && active.firstVisibleItemScrollOffset == 0
}

/** 统一抽屉内容：时间 + 空间双维度多选筛选（时间×空间取交集联动，各列表状态由宿主持久化保留滚动位置） */
@Composable
internal fun TrailFilterContent(
    dimension: TrailFilterDimension,
    onDimensionChange: (TrailFilterDimension) -> Unit,
    timeTab: TrailTimeFilterTab,
    onTimeTabChange: (TrailTimeFilterTab) -> Unit,
    spaceTab: TrailSpaceTab,
    onSpaceTabChange: (TrailSpaceTab) -> Unit,
    yearListState: LazyListState,
    monthListState: LazyListState,
    dayListState: LazyListState,
    cityListState: LazyListState,
    districtListState: LazyListState,
    scenicListState: LazyListState,
    yearBuckets: List<TrailYearBucket>,
    dayBuckets: List<TrailDayBucket>,
    monthBuckets: List<TrailMonthBucket>,
    cityBuckets: List<TrailRegionBucket>,
    districtGroups: List<TrailDistrictGroup>,
    scenicBuckets: List<TrailRegionBucket>,
    regionResolving: Boolean,
    currentTimeFilter: TrailTimeFilter,
    currentSpaceFilter: TrailSpaceFilter,
    onSelectTimeFilter: (TrailTimeFilter) -> Unit,
    onSelectSpaceFilter: (TrailSpaceFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val appColors = AppColor.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
            // 一级切换：按时间 / 按空间
            AppSegmentedControl(
                items = listOf(TrailFilterDimension.TIME, TrailFilterDimension.SPACE),
                selected = dimension,
                onSelect = onDimensionChange,
                modifier = Modifier.fillMaxWidth(),
                height = AppSize.segmented,
                surface = AppSelectSurface.OnChrome,
                textStyle = AppTnum.secondary
            ) { dim, _ ->
                Text(
                    text = when (dim) {
                        TrailFilterDimension.TIME -> "时间"
                        TrailFilterDimension.SPACE -> "空间"
                    },
                    maxLines = 1
                )
            }

            if (dimension == TrailFilterDimension.TIME) {
                // 时间二级切换器：年份 / 月份 / 日期（三者互斥，选中任一项自动清空其余粒度）
                AppSegmentedControl(
                    items = listOf(TrailTimeFilterTab.YEAR, TrailTimeFilterTab.MONTH, TrailTimeFilterTab.DAY),
                    selected = timeTab,
                    onSelect = onTimeTabChange,
                    modifier = Modifier.fillMaxWidth(),
                    height = AppSize.segmented,
                    surface = AppSelectSurface.OnChrome,
                    textStyle = AppTnum.secondary
                ) { tab, _ ->
                    Text(
                        text = when (tab) {
                            TrailTimeFilterTab.YEAR -> "年份"
                            TrailTimeFilterTab.MONTH -> "月份"
                            TrailTimeFilterTab.DAY -> "日期"
                        },
                        maxLines = 1
                    )
                }

                when (timeTab) {
                    TrailTimeFilterTab.YEAR -> {
                        val orderedKeys = remember(yearBuckets) { yearBuckets.map { it.year } }
                        if (yearBuckets.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                EmptyTimeFilterHint()
                            }
                        } else {
                            SwipeMultiSelectGridHost(
                                orderedKeys = orderedKeys,
                                selectedKeys = currentTimeFilter.years,
                                onUpdateSelection = { next ->
                                    onSelectTimeFilter(currentTimeFilter.withYears(next))
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) { cardBoundsModifier ->
                                LazyColumn(
                                    state = yearListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    val rows = yearBuckets.chunked(3)
                                    items(rows, key = { row -> "yr_row_${row.first().year}" }) { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            row.forEach { b ->
                                                val sel = b.year in currentTimeFilter.years
                                                TimeBucketCard(
                                                    title = b.label,
                                                    subtitle = formatBucketMeta(b.photoCount, b.stopCount),
                                                    selected = sel,
                                                    onClick = {
                                                        val next = currentTimeFilter.years.toMutableSet().apply {
                                                            if (sel) remove(b.year) else add(b.year)
                                                        }
                                                        onSelectTimeFilter(currentTimeFilter.withYears(next))
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .then(cardBoundsModifier(b.year))
                                                )
                                            }
                                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TrailTimeFilterTab.MONTH -> {
                        val byYear = remember(monthBuckets) {
                            monthBuckets.groupBy { it.yearMonth.year }
                        }
                        val multiYear = byYear.size > 1
                        val orderedKeys = remember(monthBuckets) { monthBuckets.map { it.yearMonth } }
                        if (monthBuckets.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                EmptyTimeFilterHint()
                            }
                        } else {
                            SwipeMultiSelectGridHost(
                                orderedKeys = orderedKeys,
                                selectedKeys = currentTimeFilter.months,
                                onUpdateSelection = { next ->
                                    onSelectTimeFilter(currentTimeFilter.withMonths(next))
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) { cardBoundsModifier ->
                                LazyColumn(
                                    state = monthListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    byYear.forEach { (year, months) ->
                                        if (multiYear) {
                                            item(key = "ym_year_$year") {
                                                Text(
                                                    text = "${year}年",
                                                    style = AppTnum.secondary,
                                                    color = appColors.text3,
                                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                                )
                                            }
                                        }
                                        val rows = months.chunked(3)
                                        items(rows, key = { row -> "ym_row_${row.first().yearMonth}" }) { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                row.forEach { b ->
                                                    val sel = b.yearMonth in currentTimeFilter.months
                                                    TimeBucketCard(
                                                        title = b.label,
                                                        subtitle = formatBucketMeta(b.photoCount, b.stopCount),
                                                        selected = sel,
                                                        onClick = {
                                                            val next = currentTimeFilter.months.toMutableSet().apply {
                                                                if (sel) remove(b.yearMonth) else add(b.yearMonth)
                                                            }
                                                            onSelectTimeFilter(currentTimeFilter.withMonths(next))
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .then(cardBoundsModifier(b.yearMonth))
                                                    )
                                                }
                                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TrailTimeFilterTab.DAY -> {
                        val byMonth = remember(dayBuckets) {
                            dayBuckets.groupBy { YearMonth.from(it.date) }
                        }
                        val orderedKeys = remember(dayBuckets) { dayBuckets.map { it.date } }
                        if (dayBuckets.isEmpty()) {
                            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                                EmptyTimeFilterHint()
                            }
                        } else {
                            SwipeMultiSelectGridHost(
                                orderedKeys = orderedKeys,
                                selectedKeys = currentTimeFilter.days,
                                onUpdateSelection = { next ->
                                    onSelectTimeFilter(currentTimeFilter.withDays(next))
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) { cardBoundsModifier ->
                                LazyColumn(
                                    state = dayListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    byMonth.forEach { (ym, days) ->
                                        item(key = "day_hdr_$ym") {
                                            Text(
                                                text = "${ym.year}年${ym.monthValue}月",
                                                style = AppTnum.secondary,
                                                color = appColors.text3,
                                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                            )
                                        }
                                        val rows = days.chunked(3)
                                        items(rows, key = { row -> "day_row_${row.first().date}" }) { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                row.forEach { b ->
                                                    val sel = b.date in currentTimeFilter.days
                                                    TimeBucketCard(
                                                        title = b.date.format(DAY_CARD_SHORT_FMT),
                                                        subtitle = formatBucketMeta(b.photoCount, b.stopCount),
                                                        selected = sel,
                                                        onClick = {
                                                            val next = currentTimeFilter.days.toMutableSet().apply {
                                                                if (sel) remove(b.date) else add(b.date)
                                                            }
                                                            onSelectTimeFilter(currentTimeFilter.withDays(next))
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .then(cardBoundsModifier(b.date))
                                                    )
                                                }
                                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ---- 空间筛选模式：城市 / 区县 / 景区三选一（三者互斥，选中任一项自动清空其余粒度） ----
                AppSegmentedControl(
                    items = listOf(TrailSpaceTab.CITY, TrailSpaceTab.DISTRICT, TrailSpaceTab.SCENIC),
                    selected = spaceTab,
                    onSelect = onSpaceTabChange,
                    modifier = Modifier.fillMaxWidth(),
                    height = AppSize.segmented,
                    surface = AppSelectSurface.OnChrome,
                    textStyle = AppTnum.secondary
                ) { tab, _ ->
                    Text(
                        text = when (tab) {
                            TrailSpaceTab.CITY -> "城市"
                            TrailSpaceTab.DISTRICT -> "区县"
                            TrailSpaceTab.SCENIC -> "景区"
                        },
                        maxLines = 1
                    )
                }

                if (regionResolving) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 1.5.dp,
                            color = appColors.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "解析地名中…",
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            color = appColors.primary
                        )
                    }
                }

                when (spaceTab) {
                    TrailSpaceTab.CITY -> {
                        val orderedCities = remember(cityBuckets) { cityBuckets.map { it.key } }
                        if (cityBuckets.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (regionResolving) "正在整理城市信息…" else "暂无可按城市分组的地点",
                                    fontSize = AppText.Secondary,
                                    color = appColors.text3
                                )
                            }
                        } else {
                            SwipeMultiSelectGridHost(
                                orderedKeys = orderedCities,
                                selectedKeys = currentSpaceFilter.cities,
                                onUpdateSelection = { next ->
                                    onSelectSpaceFilter(currentSpaceFilter.withCities(next))
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) { cardBoundsModifier ->
                                LazyColumn(
                                    state = cityListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    val rows = cityBuckets.chunked(3)
                                    items(rows, key = { row -> "city_row_${row.first().key}" }) { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            row.forEach { b ->
                                                val sel = b.key in currentSpaceFilter.cities
                                                TimeBucketCard(
                                                    title = b.label,
                                                    subtitle = formatBucketMeta(b.photoCount, b.stopCount),
                                                    selected = sel,
                                                    onClick = {
                                                        val next = currentSpaceFilter.cities.toMutableSet().apply {
                                                            if (sel) remove(b.key) else add(b.key)
                                                        }
                                                        onSelectSpaceFilter(currentSpaceFilter.withCities(next))
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .then(cardBoundsModifier(b.key))
                                                )
                                            }
                                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TrailSpaceTab.DISTRICT -> {
                        val orderedDistricts = remember(districtGroups) {
                            districtGroups.flatMap { grp -> grp.districts.map { it.key } }
                        }
                        if (districtGroups.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (regionResolving) "正在整理区县信息…" else "暂无可按区县分组的地点",
                                    fontSize = AppText.Secondary,
                                    color = appColors.text3
                                )
                            }
                        } else {
                            val showCityHeaders = districtGroups.size > 1 || districtGroups.firstOrNull()?.cityLabel != null
                            SwipeMultiSelectGridHost(
                                orderedKeys = orderedDistricts,
                                selectedKeys = currentSpaceFilter.districts,
                                onUpdateSelection = { next ->
                                    onSelectSpaceFilter(currentSpaceFilter.withDistricts(next))
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) { cardBoundsModifier ->
                                LazyColumn(
                                    state = districtListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    districtGroups.forEachIndexed { gIdx, grp ->
                                        if (showCityHeaders) {
                                            item(key = "dist_hdr_${gIdx}_${grp.cityLabel ?: "other"}") {
                                                Text(
                                                    text = grp.cityLabel ?: "其他区域",
                                                    style = AppTnum.secondary,
                                                    color = appColors.text3,
                                                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                                                )
                                            }
                                        }
                                        val rows = grp.districts.chunked(3)
                                        items(rows, key = { row -> "dist_row_${gIdx}_${row.first().key}" }) { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                row.forEach { b ->
                                                    val sel = b.key in currentSpaceFilter.districts
                                                    TimeBucketCard(
                                                        title = b.label,
                                                        subtitle = formatBucketMeta(b.photoCount, b.stopCount),
                                                        selected = sel,
                                                        onClick = {
                                                            val next = currentSpaceFilter.districts.toMutableSet().apply {
                                                                if (sel) remove(b.key) else add(b.key)
                                                            }
                                                            onSelectSpaceFilter(currentSpaceFilter.withDistricts(next))
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .then(cardBoundsModifier(b.key))
                                                    )
                                                }
                                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    TrailSpaceTab.SCENIC -> {
                        val orderedScenics = remember(scenicBuckets) { scenicBuckets.map { it.key } }
                        if (scenicBuckets.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (regionResolving) "正在整理景区信息…" else "暂无可按景区筛选的地点",
                                    fontSize = AppText.Secondary,
                                    color = appColors.text3
                                )
                            }
                        } else {
                            SwipeMultiSelectGridHost(
                                orderedKeys = orderedScenics,
                                selectedKeys = currentSpaceFilter.scenics,
                                onUpdateSelection = { next ->
                                    onSelectSpaceFilter(currentSpaceFilter.withScenics(next))
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            ) { cardBoundsModifier ->
                                LazyColumn(
                                    state = scenicListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    val rows = scenicBuckets.chunked(2)
                                    items(rows, key = { row -> "scenic_row_${row.first().key}" }) { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            row.forEach { b ->
                                                val sel = b.key in currentSpaceFilter.scenics
                                                TimeBucketCard(
                                                    title = b.label,
                                                    subtitle = formatBucketMeta(b.photoCount, b.stopCount),
                                                    selected = sel,
                                                    onClick = {
                                                        val next = currentSpaceFilter.scenics.toMutableSet().apply {
                                                            if (sel) remove(b.key) else add(b.key)
                                                        }
                                                        onSelectSpaceFilter(currentSpaceFilter.withScenics(next))
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .then(cardBoundsModifier(b.key))
                                                )
                                            }
                                            repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
}

/**
 * 长按卡片后滑动多选/反选容器：
 * - 普通竖向滑动仍由内部 LazyColumn 接管；
 * - 长按任意卡片并拖动时锁定抽屉拖拽并按起止索引区间实时同步勾选状态。
 */
@Composable
private fun <K : Any> SwipeMultiSelectGridHost(
    orderedKeys: List<K>,
    selectedKeys: Set<K>,
    onUpdateSelection: (Set<K>) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (cardBoundsModifier: (K) -> Modifier) -> Unit
) {
    val itemCoords = remember { mutableStateMapOf<K, LayoutCoordinates>() }
    var hostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dragGuard = LocalBottomSheetDragGuard.current
    val haptic = LocalHapticFeedback.current
    val latestOrdered by rememberUpdatedState(orderedKeys)
    val latestSelected by rememberUpdatedState(selectedKeys)
    val latestOnUpdate by rememberUpdatedState(onUpdateSelection)

    LaunchedEffect(orderedKeys) {
        val valid = orderedKeys.toHashSet()
        itemCoords.keys.retainAll(valid)
    }

    val cardBoundsModifier: (K) -> Modifier = remember {
        { key ->
            Modifier.onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    itemCoords[key] = coords
                } else {
                    itemCoords.remove(key)
                }
            }
        }
    }

    fun hitIndex(pos: Offset): Int {
        val hc = hostCoords ?: return -1
        if (!hc.isAttached) return -1
        val keys = latestOrdered
        for (i in keys.indices) {
            val coords = itemCoords[keys[i]] ?: continue
            if (!coords.isAttached) continue
            val rect = hc.localBoundingBoxOf(coords, clipBounds = true)
            if (rect.width > 0f && rect.height > 0f && rect.contains(pos)) return i
        }
        return -1
    }

    fun applyRange(
        keys: List<K>,
        baseSelection: Set<K>,
        anchorIdx: Int,
        endIdx: Int,
        targetSelect: Boolean
    ) {
        if (anchorIdx < 0 || endIdx < 0 || keys.isEmpty()) return
        val lo = minOf(anchorIdx, endIdx).coerceIn(0, keys.lastIndex)
        val hi = maxOf(anchorIdx, endIdx).coerceIn(0, keys.lastIndex)
        val next = baseSelection.toMutableSet()
        for (i in lo..hi) {
            val k = keys[i]
            if (targetSelect) next.add(k) else next.remove(k)
        }
        latestOnUpdate(next)
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { hostCoords = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val downId = down.id
                    val downPos = down.position
                    val touchSlop = viewConfiguration.touchSlop
                    val longPressTimeout = viewConfiguration.longPressTimeoutMillis

                    var aborted = false
                    val longPressed = withTimeoutOrNull(longPressTimeout) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == downId }
                                ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                aborted = true
                                return@withTimeoutOrNull false
                            }
                            if ((change.position - downPos).getDistance() > touchSlop) {
                                aborted = true
                                return@withTimeoutOrNull false
                            }
                        }
                        @Suppress("UNREACHABLE_CODE")
                        false
                    } == null

                    if (!longPressed || aborted) return@awaitEachGesture

                    val anchorIdx = hitIndex(downPos)
                    if (anchorIdx < 0) return@awaitEachGesture

                    val keysAtStart = latestOrdered
                    val baseSelection = latestSelected
                    val targetSelect = keysAtStart[anchorIdx] !in baseSelection
                    var lastEndIdx = anchorIdx

                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    dragGuard?.onProtectedPointerDown()
                    try {
                        applyRange(keysAtStart, baseSelection, anchorIdx, anchorIdx, targetSelect)
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            // 在 Initial 阶段消费事件，防止子级 Surface(onClick) 误触发或 LazyColumn 抢占滚动
                            event.changes.forEach { it.consume() }
                            val active = event.changes.firstOrNull { it.id == downId }
                                ?: event.changes.firstOrNull { it.pressed }
                            if (active == null || !active.pressed) break
                            val idx = hitIndex(active.position)
                            if (idx >= 0 && idx != lastEndIdx) {
                                lastEndIdx = idx
                                applyRange(latestOrdered, baseSelection, anchorIdx, idx, targetSelect)
                            }
                        }
                    } finally {
                        dragGuard?.onProtectedPointerEnd()
                    }
                }
            }
    ) {
        content(cardBoundsModifier)
    }
}

private fun formatBucketMeta(photoCount: Int, stopCount: Int): String =
    if (stopCount > 0) "${photoCount}张·${stopCount}处" else "${photoCount}张"

@Composable
private fun EmptyTimeFilterHint() {
    val appColors = AppColor.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "当前轨迹暂无可筛选的时间信息",
            fontSize = AppText.Secondary,
            color = appColors.text3
        )
    }
}

@Composable
private fun TimeBucketCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val appColors = AppColor.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(AppRadius.card),
        color = if (selected) appColors.primary.copy(alpha = if (appColors.isDark) 0.18f else 0.09f)
        else appColors.surfaceChrome,
        border = BorderStroke(
            width = if (selected) 1.dp else 0.5.dp,
            color = if (selected) appColors.primary.copy(alpha = 0.55f) else appColors.line
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                style = AppTnum.primary.copy(letterSpacing = (-0.4).sp),
                fontWeight = FontWeight.Medium,
                color = if (selected) appColors.primary else appColors.text1,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = AppTnum.micro,
                    color = if (selected) appColors.primary.copy(alpha = 0.85f) else appColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 统一抽屉 3：足迹地点时间线列表（复刻统一 AppBottomSheet + 按日期分组 + 垂直时间轴） */
@Composable
internal fun TrailStopsSheet(
    stops: List<TrailTrack.Stop>,
    placeNames: Map<String, String>,
    onSelectStop: (index: Int, stop: TrailTrack.Stop) -> Unit,
    onDismiss: () -> Unit
) {
    val appColors = AppColor.colors
    val grouped = remember(stops) {
        val out = LinkedHashMap<LocalDate?, MutableList<Pair<Int, TrailTrack.Stop>>>()
        stops.forEachIndexed { idx, st ->
            val d = st.photos.firstNotNullOfOrNull { it.time?.toLocalDate() }
            out.getOrPut(d) { ArrayList() }.add(idx to st)
        }
        out
    }
    val showDateHeaders = grouped.size > 1

    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "足迹地点（${stops.size} 处）"
    ) {
        val isExpanded = LocalSheetExpanded.current
        val listMod = if (isExpanded) {
            Modifier.fillMaxWidth().weight(1f)
        } else {
            Modifier.fillMaxWidth().heightIn(max = 420.dp)
        }
        LazyColumn(
            modifier = listMod,
            contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            grouped.forEach { (date, entries) ->
                if (showDateHeaders && date != null) {
                    item(key = "stop_date_$date") {
                        Text(
                            text = date.format(STOP_DATE_HEADER_FMT),
                            style = AppTnum.secondary,
                            fontWeight = FontWeight.Medium,
                            color = appColors.text2,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                }
                items(entries, key = { (idx, st) -> "stop_row_${idx}_${st.photos.first().key}" }) { (index, stop) ->
                    val key = "${stop.wgs.lat},${stop.wgs.lon}"
                    val place = placeNames[key]
                    val cover = stop.photos.first()
                    Surface(
                        onClick = { onSelectStop(index, stop) },
                        shape = RoundedCornerShape(AppRadius.card),
                        color = appColors.surfaceChrome,
                        border = BorderStroke(0.5.dp, appColors.line),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .background(appColors.surfaceCard)
                            ) {
                                val bmp = rememberImage(cover.key, ImageLoader.THUMB_PX)
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = cover.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            val areaTitle = GeoCoder.formatAreaOnly(place) ?: place ?: Geo.formatHemi(stop.wgs)
                            val detailPlace = GeoCoder.splitAreaAndDetail(place)?.second
                            val timeText = TrailGeometry.formatStopTimeOnly(stop)
                            val secondLine = listOfNotNull(detailPlace, timeText)
                                .joinToString(" · ")
                                .ifBlank { "无拍摄时间" }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = areaTitle,
                                    fontSize = AppText.Primary,
                                    lineHeight = AppText.PrimaryLine,
                                    fontWeight = FontWeight.Medium,
                                    color = appColors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = secondLine,
                                    style = AppTnum.micro,
                                    color = appColors.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${stop.photos.size} 张",
                                style = AppTnum.secondary,
                                fontWeight = FontWeight.Medium,
                                color = appColors.text2
                            )
                        }
                    }
                }
            }
        }
    }
}
