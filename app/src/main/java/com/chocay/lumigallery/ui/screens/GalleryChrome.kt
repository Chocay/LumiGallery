package com.chocay.lumigallery.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chocay.lumigallery.BuildConfig
import com.chocay.lumigallery.R
import com.chocay.lumigallery.backup.BackupRestore
import com.chocay.lumigallery.diag.CrashLog
import com.chocay.lumigallery.diag.Diagnose
import com.chocay.lumigallery.file.AlbumStore
import com.chocay.lumigallery.file.MediaRenamer
import com.chocay.lumigallery.file.MediaTransfer
import com.chocay.lumigallery.file.TrashBin
import com.chocay.lumigallery.location.GpsCluster
import com.chocay.lumigallery.location.GpsEvidence
import com.chocay.lumigallery.location.GpsFixer
import com.chocay.lumigallery.location.LocationSampleExport
import com.chocay.lumigallery.location.MapConfig
import com.chocay.lumigallery.location.MapCore
import com.chocay.lumigallery.location.TrackPoint
import com.chocay.lumigallery.location.TrailExport
import com.chocay.lumigallery.location.TrailFile
import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.PhotoCache
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.media.VisualFingerprint
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.AlbumEntry
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.model.GroupMode
import com.chocay.lumigallery.model.Keyword
import com.chocay.lumigallery.model.OrderedSelection
import com.chocay.lumigallery.model.ParamsFormat
import com.chocay.lumigallery.model.PhotoFilter
import com.chocay.lumigallery.model.PhotoFilterGroup
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.RenameTemplate
import com.chocay.lumigallery.model.SortKey
import com.chocay.lumigallery.model.TargetTimes
import com.chocay.lumigallery.model.TimePlan
import com.chocay.lumigallery.model.TimeSource
import com.chocay.lumigallery.model.VisualSimilarity
import com.chocay.lumigallery.model.groupModeOf
import com.chocay.lumigallery.time.Applier
import com.chocay.lumigallery.time.PhotoSync
import com.chocay.lumigallery.time.TimeResolver
import com.chocay.lumigallery.time.WriteDecider
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppChip
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppPullToRefreshBox
import com.chocay.lumigallery.ui.components.AppSelectSurface
import com.chocay.lumigallery.ui.components.AppSelectablePill
import com.chocay.lumigallery.ui.components.AppTextField
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppToastData
import com.chocay.lumigallery.ui.components.AppToastHost
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.components.FAST_SCROLL_DATE_FMT
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
import com.chocay.lumigallery.ui.components.FloatingGlassBarContainer
import com.chocay.lumigallery.ui.components.GalleryFastScroller
import com.chocay.lumigallery.ui.components.ProgressDialog
import com.chocay.lumigallery.ui.components.rememberFloatingBarMetrics
import com.chocay.lumigallery.ui.components.RenameDialog
import com.chocay.lumigallery.ui.components.RenameSample
import com.chocay.lumigallery.ui.components.SectionCard
import com.chocay.lumigallery.ui.components.SelectionBadge
import com.chocay.lumigallery.ui.components.SheetPullBridge
import com.chocay.lumigallery.ui.components.SortDirectionIcon
import com.chocay.lumigallery.ui.components.TOP_BAR_HEIGHT
import com.chocay.lumigallery.ui.components.TimeEditorDialog
import com.chocay.lumigallery.ui.components.TimePart
import com.chocay.lumigallery.ui.components.buildFastScrollYearAnchors
import com.chocay.lumigallery.ui.components.rememberPhotoFastScrollBubbleProvider
import com.chocay.lumigallery.ui.location.GpsConfigScreen
import com.chocay.lumigallery.ui.location.GpsDots
import com.chocay.lumigallery.ui.location.GpsPreviewScreen
import com.chocay.lumigallery.ui.location.GpsScope
import com.chocay.lumigallery.ui.location.GpsSheet
import com.chocay.lumigallery.ui.location.GpsSummary
import com.chocay.lumigallery.ui.location.MapCameraMemo
import com.chocay.lumigallery.ui.location.MapDot
import com.chocay.lumigallery.ui.location.MapPin
import com.chocay.lumigallery.ui.location.MapStage
import com.chocay.lumigallery.ui.location.PickState
import com.chocay.lumigallery.ui.location.PreviewFilterState
import com.chocay.lumigallery.ui.location.PreviewReturnAnchor
import com.chocay.lumigallery.ui.location.PreviewSort
import com.chocay.lumigallery.ui.location.PreviewStatusFilter
import com.chocay.lumigallery.ui.nav.AppRoute
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import com.chocay.lumigallery.ui.viewer.PhotoViewer
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 结构化诊断信息弹窗：宽框 + 分组圆角卡 + 左右对齐键值行，减少长文本换行，点击底部按钮可复制完整文本。
 */
@Composable
internal fun DiagnoseReportDialog(
    report: Diagnose.Report,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppColor.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(AppRadius.sheet),
            color = colors.surfaceChrome,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = report.title,
                        fontSize = AppText.Title,
                        lineHeight = AppText.TitleLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text1,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(AppRadius.ctrl))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = colors.text2,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        report.sections.forEach { sec ->
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    text = sec.title,
                                    fontSize = AppText.Micro,
                                    lineHeight = AppText.MicroLine,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.text3,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(AppRadius.card),
                                    color = colors.surfaceCard,
                                    border = BorderStroke(0.5.dp, colors.line)
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        sec.rows.forEachIndexed { idx, row ->
                                            if (idx > 0) {
                                                Box(
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp)
                                                        .height(0.5.dp)
                                                        .background(colors.line)
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = row.label,
                                                    fontSize = AppText.Micro,
                                                    lineHeight = AppText.MicroLine,
                                                    color = colors.text3,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.38f)
                                                )
                                                Text(
                                                    text = row.value,
                                                    style = AppTnum.micro,
                                                    color = if (row.value == "空" || row.value == "无记录") colors.text4 else colors.text1,
                                                    textAlign = TextAlign.End,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(0.62f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppButton(
                        text = "关闭",
                        onClick = onDismiss,
                        style = AppButtonStyle.Secondary,
                        modifier = Modifier.weight(1f)
                    )
                    AppButton(
                        text = "复制完整信息",
                        onClick = onCopy,
                        style = AppButtonStyle.Primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

internal val FMT_FULL: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** 选点页底栏的拍摄时间：到分钟就够了 */
internal val PICK_TIME_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 落点气泡里的时段，年月是冗余信息 —— 一处落点通常就在同一天 */
internal val DOT_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")

// ------------------------------------------------------------------ 组件

/**
 * 顶部条件筛选与搜索面板（由顶栏「筛选」按钮触发展开）：
 * - 未展开且无激活条件时占 0dp 高度，把屏幕留给更多照片缩略图；
 * - 未展开但有激活条件时，展示单行紧凑已选胶囊条（支持一键叉掉单条或清空）；
 * - 展开后以精致紧凑卡片呈现胶囊搜索框与「时间 / 位置」分组轻胶囊。
 */
@Composable
internal fun FilterBar(
    expanded: Boolean,
    onCollapse: () -> Unit,
    onExpand: () -> Unit,
    filters: Set<PhotoFilter>,
    onToggle: (PhotoFilter) -> Unit,
    onClear: () -> Unit,
    counts: Map<PhotoFilter, Int>,
    keyword: String,
    matched: Int,
    total: Int,
    onKeyword: (String) -> Unit
) {
    val colors = AppColor.colors
    val timeFilters = remember { PhotoFilter.entries.filter { it.group == PhotoFilterGroup.TIME } }
    val locFilters = remember { PhotoFilter.entries.filter { it.group == PhotoFilterGroup.LOCATION } }
    val hasActive = filters.isNotEmpty() || keyword.isNotEmpty()

    Column(modifier = Modifier.fillMaxWidth()) {
        // 1) 展开态：统一精致筛选 + 搜索面板
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
        ) {
            Surface(
                color = colors.surfaceCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSize.pageMargin, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 紧凑胶囊搜索框
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceChrome)
                                .padding(horizontal = 12.dp)
                        ) {
                            SearchOutlineIcon(
                                tint = colors.text3,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (keyword.isEmpty()) {
                                    Text(
                                        text = "搜索文件名，空格分隔关键词",
                                        fontSize = AppText.Secondary,
                                        lineHeight = AppText.SecondaryLine,
                                        color = colors.text4,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = keyword,
                                    onValueChange = onKeyword,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontSize = AppText.Secondary,
                                        lineHeight = AppText.SecondaryLine,
                                        color = colors.text1
                                    ),
                                    cursorBrush = SolidColor(colors.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (hasActive) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "$matched/$total",
                                    style = AppTnum.micro,
                                    color = colors.text3
                                )
                            }
                            if (keyword.isNotEmpty()) {
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onKeyword("") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "清空搜索",
                                        tint = colors.text3,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        // 时间维度
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "时间",
                                fontSize = AppText.Micro,
                                lineHeight = AppText.MicroLine,
                                color = colors.text3,
                                modifier = Modifier.width(28.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                timeFilters.forEach { f ->
                                    CompactFilterPill(
                                        label = f.label,
                                        count = counts[f] ?: 0,
                                        selected = f in filters,
                                        onClick = { onToggle(f) }
                                    )
                                }
                            }
                        }

                        // 位置维度 + 清空/收起
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "位置",
                                fontSize = AppText.Micro,
                                lineHeight = AppText.MicroLine,
                                color = colors.text3,
                                modifier = Modifier.width(28.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                locFilters.forEach { f ->
                                    CompactFilterPill(
                                        label = f.label,
                                        count = counts[f] ?: 0,
                                        selected = f in filters,
                                        onClick = { onToggle(f) }
                                    )
                                }
                            }
                            if (hasActive) {
                                Text(
                                    text = "清空",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            onClear()
                                            if (keyword.isNotEmpty()) onKeyword("")
                                        }
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "收起",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                fontWeight = FontWeight.Medium,
                                color = colors.text3,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onCollapse)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                    AppDivider()
                }
            }
        }

        // 2) 收起态但有激活筛选/关键词：单行 36dp 轻量摘要条，不遮挡照片且随时可删
        AnimatedVisibility(
            visible = !expanded && hasActive,
            enter = fadeIn(tween(140)) + expandVertically(tween(160)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(130))
        ) {
            Surface(
                color = colors.surfaceChrome,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSize.pageMargin, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (keyword.isNotEmpty()) {
                                ActiveFilterTag(
                                    text = "「$keyword」",
                                    onClick = onExpand,
                                    onRemove = { onKeyword("") }
                                )
                            }
                            filters.forEach { f ->
                                ActiveFilterTag(
                                    text = f.label,
                                    onClick = onExpand,
                                    onRemove = { onToggle(f) }
                                )
                            }
                        }
                        Text(
                            text = "$matched/$total",
                            style = AppTnum.micro,
                            color = colors.text3
                        )
                        Text(
                            text = "清空",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    onClear()
                                    if (keyword.isNotEmpty()) onKeyword("")
                                }
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    AppDivider()
                }
            }
        }
    }
}

@Composable
private fun CompactFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    AppSelectablePill(
        selected = selected,
        onClick = onClick,
        height = 30.dp,
        shape = RoundedCornerShape(9.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        surface = AppSelectSurface.OnCard,
        textStyle = AppTnum.micro
    ) {
        val baseColor = androidx.compose.material3.LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                fontWeight = FontWeight.Medium,
                color = baseColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = count.toString(),
                color = baseColor.copy(alpha = if (selected) 0.78f else 0.58f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ActiveFilterTag(
    text: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    AppSelectablePill(
        selected = true,
        onClick = onClick,
        height = 28.dp,
        shape = RoundedCornerShape(9.dp),
        contentPadding = PaddingValues(start = 10.dp, end = 7.dp),
        surface = AppSelectSurface.OnChrome,
        textStyle = AppTnum.micro
    ) {
        val baseColor = androidx.compose.material3.LocalContentColor.current
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = text,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                fontWeight = FontWeight.Medium,
                color = baseColor,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                Icons.Rounded.Close,
                contentDescription = "移除条件",
                tint = baseColor.copy(alpha = 0.82f),
                modifier = Modifier
                    .size(13.dp)
                    .clickable(onClick = onRemove)
            )
        }
    }
}

/** 极简线性筛选图标：居中三横递减线条，用于相册顶栏展开/收起筛选面板 */
@Composable
internal fun FilterOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(AppSize.topBarIcon)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.082f).coerceAtLeast(1.6f)
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.28f),
            end = Offset(w * 0.84f, h * 0.28f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.27f, h * 0.50f),
            end = Offset(w * 0.73f, h * 0.50f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.39f, h * 0.72f),
            end = Offset(w * 0.61f, h * 0.72f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/** 极简线性搜索放大镜图标：轻量圆头描边风格，用于筛选栏搜索胶囊 */
@Composable
internal fun SearchOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(14.dp)) {
    Canvas(modifier) {
        val s = size.minDimension
        val sw = (s * 0.125f).coerceAtLeast(1.4f)
        val r = s * 0.30f
        val cx = s * 0.43f
        val cy = s * 0.43f
        drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
        val d = r * 0.72f
        drawLine(
            color = tint,
            start = Offset(cx + d, cy + d),
            end = Offset(s * 0.86f, s * 0.86f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/** 极简线性设置图标：圆润六齿极简轮廓，替换厚重实心齿轮 */
/** 极简线性圆角设置图标（空心圆角齿轮，光学边距对齐 24dp 标准圆角图标） */
@Composable
internal fun SettingsOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(AppSize.topBarIcon)) {
    Canvas(modifier) {
        val s = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sw = (s * 0.075f).coerceAtLeast(1.6f)
        val innerR = s * 0.13f
        val baseR = s * 0.27f
        val tipR = s * 0.35f
        drawCircle(color = tint, radius = innerR, center = Offset(cx, cy), style = Stroke(width = sw))
        val teeth = 6
        val gear = Path().apply {
            val seg = (2.0 * kotlin.math.PI) / teeth
            for (i in 0 until teeth) {
                val mid = i * seg - kotlin.math.PI / 2.0
                val a0 = mid - seg * 0.32
                val a1 = mid - seg * 0.14
                val a2 = mid + seg * 0.14
                val a3 = mid + seg * 0.32
                fun px(r: Float, a: Double) = cx + (r * kotlin.math.cos(a)).toFloat()
                fun py(r: Float, a: Double) = cy + (r * kotlin.math.sin(a)).toFloat()
                if (i == 0) moveTo(px(baseR, a0), py(baseR, a0))
                else lineTo(px(baseR, a0), py(baseR, a0))
                quadraticTo(px(tipR, a1), py(tipR, a1), px(tipR, mid), py(tipR, mid))
                quadraticTo(px(tipR, a2), py(tipR, a2), px(baseR, a3), py(baseR, a3))
            }
            close()
        }
        drawPath(gear, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 首页专属圆角线性「地图足迹」图标：蜿蜒轨迹线 + 起止圆角定位点（光学边距对齐 24dp 标准圆角图标） */
@Composable
internal fun HomeTrailFootprintIcon(tint: Color, modifier: Modifier = Modifier.size(AppSize.topBarIcon)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.078f).coerceAtLeast(1.6f)
        // 起点（左下圆环）
        drawCircle(
            color = tint,
            radius = w * 0.095f,
            center = Offset(w * 0.25f, h * 0.74f),
            style = Stroke(width = sw)
        )
        // 终点（右上圆环）
        drawCircle(
            color = tint,
            radius = w * 0.095f,
            center = Offset(w * 0.75f, h * 0.26f),
            style = Stroke(width = sw)
        )
        // 中间圆润 S 型足迹轨迹
        val route = Path().apply {
            moveTo(w * 0.33f, h * 0.67f)
            cubicTo(
                w * 0.56f, h * 0.56f,
                w * 0.24f, h * 0.34f,
                w * 0.65f, h * 0.31f
            )
        }
        drawPath(
            route,
            color = tint,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 轨迹中段小圆点，强化「足迹节点」视觉辨识度
        drawCircle(
            color = tint,
            radius = w * 0.048f,
            center = Offset(w * 0.43f, h * 0.48f)
        )
    }
}

/** 极简圆角地图图标：三折地图轮廓 + 折痕线（光学边距对齐 24dp 标准圆角图标） */
@Composable
internal fun TrailMapOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(AppSize.topBarIcon)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.078f).coerceAtLeast(1.6f)
        val x0 = w * 0.17f
        val x1 = w * 0.39f
        val x2 = w * 0.61f
        val x3 = w * 0.83f
        val topL = h * 0.24f
        val topH = h * 0.18f
        val botH = h * 0.82f
        val botL = h * 0.76f
        val outline = Path().apply {
            moveTo(x0, topL)
            lineTo(x1, topH)
            lineTo(x2, topL)
            lineTo(x3, topH)
            lineTo(x3, botL)
            lineTo(x2, botH)
            lineTo(x1, botL)
            lineTo(x0, botH)
            close()
        }
        drawPath(outline, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(
            color = tint,
            start = Offset(x1, topH),
            end = Offset(x1, botL),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(x2, topL),
            end = Offset(x2, botH),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

/** 浮层底栏的内容高度：与照片详情页底部液态玻璃胶囊统一为 64dp */
internal val BAR_HEIGHT = 64.dp

/** 底栏本体 + 底部边距：网格底部要让出的总高度 */
internal val BAR_SPACE = BAR_HEIGHT + 14.dp

/** 极简圆角线性删除图标（圆角垃圾桶） */
@Composable
private fun DeleteOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.075f).coerceAtLeast(1.75f)
        // 顶盖横线
        drawLine(tint, Offset(w * 0.16f, h * 0.26f), Offset(w * 0.84f, h * 0.26f), sw, cap = StrokeCap.Round)
        // 圆润顶盖提手
        val handle = Path().apply {
            moveTo(w * 0.36f, h * 0.26f)
            lineTo(w * 0.36f, h * 0.19f)
            quadraticTo(w * 0.36f, h * 0.13f, w * 0.43f, h * 0.13f)
            lineTo(w * 0.57f, h * 0.13f)
            quadraticTo(w * 0.64f, h * 0.13f, w * 0.64f, h * 0.19f)
            lineTo(w * 0.64f, h * 0.26f)
        }
        drawPath(handle, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 底部圆角桶身
        val body = Path().apply {
            moveTo(w * 0.24f, h * 0.26f)
            lineTo(w * 0.28f, h * 0.76f)
            quadraticTo(w * 0.29f, h * 0.86f, w * 0.39f, h * 0.86f)
            lineTo(w * 0.61f, h * 0.86f)
            quadraticTo(w * 0.71f, h * 0.86f, w * 0.72f, h * 0.76f)
            lineTo(w * 0.76f, h * 0.26f)
        }
        drawPath(body, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        // 内部两道圆头竖线
        drawLine(tint, Offset(w * 0.42f, h * 0.42f), Offset(w * 0.43f, h * 0.69f), sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.58f, h * 0.42f), Offset(w * 0.57f, h * 0.69f), sw, cap = StrokeCap.Round)
    }
}

/** 极简圆角线性复制图标（双圆角方框） */
@Composable
internal fun CopyOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.075f).coerceAtLeast(1.75f)
        val r = CornerRadius(w * 0.16f, w * 0.16f)
        // 前层卡片
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.31f, h * 0.31f),
            size = Size(w * 0.57f, h * 0.57f),
            cornerRadius = r,
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // 后层露出的圆角左上边
        val back = Path().apply {
            moveTo(w * 0.31f, h * 0.68f)
            lineTo(w * 0.22f, h * 0.68f)
            quadraticTo(w * 0.12f, h * 0.68f, w * 0.12f, h * 0.58f)
            lineTo(w * 0.12f, h * 0.22f)
            quadraticTo(w * 0.12f, h * 0.12f, w * 0.22f, h * 0.12f)
            lineTo(w * 0.58f, h * 0.12f)
            quadraticTo(w * 0.68f, h * 0.12f, w * 0.68f, h * 0.22f)
            lineTo(w * 0.68f, h * 0.31f)
        }
        drawPath(back, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 极简圆角线性重命名图标（圆润斜笔 + 圆头底横线） */
@Composable
private fun RenameOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.075f).coerceAtLeast(1.75f)
        val pen = Path().apply {
            moveTo(w * 0.23f, h * 0.63f)
            lineTo(w * 0.61f, h * 0.21f)
            quadraticTo(w * 0.67f, h * 0.15f, w * 0.73f, h * 0.21f)
            lineTo(w * 0.79f, h * 0.27f)
            quadraticTo(w * 0.85f, h * 0.33f, w * 0.79f, h * 0.39f)
            lineTo(w * 0.41f, h * 0.81f)
            quadraticTo(w * 0.37f, h * 0.85f, w * 0.30f, h * 0.86f)
            lineTo(w * 0.21f, h * 0.86f)
            quadraticTo(w * 0.16f, h * 0.86f, w * 0.17f, h * 0.81f)
            lineTo(w * 0.18f, h * 0.72f)
            quadraticTo(w * 0.19f, h * 0.67f, w * 0.23f, h * 0.63f)
            close()
        }
        drawPath(pen, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(tint, Offset(w * 0.48f, h * 0.86f), Offset(w * 0.87f, h * 0.86f), sw, cap = StrokeCap.Round)
    }
}

/** 极简线性时间图标（表盘 + 指针） */
@Composable
private fun ClockOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(26.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = size.minDimension * 0.40f
        val sw = (size.minDimension * 0.075f).coerceAtLeast(1.75f)
        drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = Stroke(width = sw))
        val hands = Path().apply {
            moveTo(cx, cy - r * 0.54f)
            lineTo(cx, cy)
            lineTo(cx + r * 0.44f, cy + r * 0.22f)
        }
        drawPath(hands, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * 多选浮层底栏：4 个等宽图标 + Micro 标签动作位（删除 / 复制 / 重命名 / 设置时间），
 * 并支持从「复制 / 重命名 / 设置时间」按钮向上拖拽直接展开对应抽屉。
 */
@Composable
internal fun GalleryBottomBar(
    modifier: Modifier = Modifier,
    selectionMode: Boolean,
    selected: Int,
    total: Int,
    willApply: Int,
    applying: Boolean,
    renaming: Boolean,
    pullBridge: SheetPullBridge? = null,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onSetTime: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AppColor.colors
    val barMetrics = rememberFloatingBarMetrics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragLift = remember { Animatable(0f) }
    val triggerPx = with(density) { 22.dp.toPx() }
    val maxLiftPx = with(density) { 20.dp.toPx() }

    FloatingGlassBarContainer(
        modifier = modifier.graphicsLayer { translationY = dragLift.value },
        metrics = barMetrics
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(barMetrics.barHeight)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canAct = selectionMode && willApply > 0 && !applying
            BottomBarAction(
                text = "删除",
                color = colors.danger,
                enabled = canAct,
                onClick = onDelete,
                modifier = Modifier.weight(1f)
            ) { tint -> DeleteOutlineIcon(tint = tint) }
            BottomBarAction(
                text = "复制",
                color = colors.text1,
                enabled = canAct,
                onClick = onCopy,
                onSwipeUp = onCopy,
                pullBridge = pullBridge,
                dragLift = dragLift,
                triggerPx = triggerPx,
                maxLiftPx = maxLiftPx,
                modifier = Modifier.weight(1f)
            ) { tint -> CopyOutlineIcon(tint = tint) }
            BottomBarAction(
                text = "重命名",
                color = colors.text1,
                enabled = canAct && !renaming,
                onClick = onRename,
                onSwipeUp = onRename,
                pullBridge = pullBridge,
                dragLift = dragLift,
                triggerPx = triggerPx,
                maxLiftPx = maxLiftPx,
                modifier = Modifier.weight(1f)
            ) { tint -> RenameOutlineIcon(tint = tint) }
            BottomBarAction(
                text = if (applying) "处理中" else "设置时间",
                color = colors.primary,
                enabled = canAct,
                onClick = onSetTime,
                onSwipeUp = onSetTime,
                pullBridge = pullBridge,
                dragLift = dragLift,
                triggerPx = triggerPx,
                maxLiftPx = maxLiftPx,
                modifier = Modifier.weight(1f)
            ) { tint ->
                if (applying) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = tint,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    ClockOutlineIcon(tint = tint)
                }
            }
        }
    }
}

@Composable
internal fun BottomBarAction(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSwipeUp: (() -> Unit)? = null,
    pullBridge: SheetPullBridge? = null,
    dragLift: Animatable<Float, *>? = null,
    triggerPx: Float = 0f,
    maxLiftPx: Float = 0f,
    icon: @Composable (tint: Color) -> Unit
) {
    val colors = AppColor.colors
    val scope = rememberCoroutineScope()
    val latestSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestBridge by rememberUpdatedState(pullBridge)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.ctrl)
    val fg = if (enabled) color else colors.text4
    val swipeUpMod = if (enabled && onSwipeUp != null) {
        Modifier.pointerInput(enabled) {
            val vt = VelocityTracker()
            var totalY = 0f
            var cumulativeY = 0f
            var triggered = false
            var pullStarted = false
            detectVerticalDragGestures(
                onDragStart = {
                    totalY = 0f
                    cumulativeY = 0f
                    triggered = false
                    pullStarted = false
                    vt.resetTracking()
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    totalY += dragAmount
                    cumulativeY += dragAmount
                    vt.addPosition(change.uptimeMillis, Offset(0f, cumulativeY))
                    val bridge = latestBridge
                    if (bridge != null) {
                        if (!pullStarted && totalY < -2f) {
                            pullStarted = true
                            bridge.beginDrag()
                            latestSwipeUp?.invoke()
                        }
                        if (pullStarted) {
                            bridge.updatePull((-totalY).coerceAtLeast(0f))
                        }
                        if (dragLift != null && maxLiftPx > 0f) {
                            val lifted = (totalY * 0.18f).coerceIn(-maxLiftPx, 0f)
                            scope.launch { dragLift.snapTo(lifted) }
                        }
                    } else {
                        if (dragLift != null && maxLiftPx > 0f) {
                            val lifted = (totalY * 0.45f).coerceIn(-maxLiftPx, 0f)
                            scope.launch { dragLift.snapTo(lifted) }
                        }
                        if (!triggered && triggerPx > 0f && totalY <= -triggerPx) {
                            triggered = true
                            latestSwipeUp?.invoke()
                        }
                    }
                },
                onDragEnd = {
                    val vy = vt.calculateVelocity().y
                    val bridge = latestBridge
                    if (bridge != null && pullStarted) {
                        bridge.endDrag(vy)
                    } else if (bridge == null && !triggered &&
                        ((triggerPx > 0f && totalY <= -triggerPx) || vy < -450f)
                    ) {
                        triggered = true
                        latestSwipeUp?.invoke()
                    }
                    if (dragLift != null) {
                        scope.launch {
                            dragLift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 460f))
                        }
                    }
                },
                onDragCancel = {
                    val bridge = latestBridge
                    if (bridge != null && pullStarted) {
                        bridge.endDrag(0f)
                    }
                    if (dragLift != null) {
                        scope.launch {
                            dragLift.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 460f))
                        }
                    }
                }
            )
        }
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .background(if (pressed && enabled) colors.surfacePressed else Color.Transparent)
            .then(swipeUpMod)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(26.dp),
            contentAlignment = Alignment.Center
        ) {
            icon(fg)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = text,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}


@Composable
internal fun PermissionCard(
    onRequest: () -> Unit,
    onRequestFull: (() -> Unit)? = null
) {
    val colors = AppColor.colors
    val appName = stringResource(R.string.app_name)
    val iconShape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(iconShape)
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(Color(0xFF3E7BFA), Color(0xFF1F54D4))
                    )
                )
                .border(0.5.dp, colors.line, iconShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = appName,
                modifier = Modifier.size(64.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "欢迎使用$appName",
            fontSize = AppText.Title,
            lineHeight = AppText.TitleLine,
            fontWeight = FontWeight.SemiBold,
            color = colors.text1,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "整理时光与足迹的本地相册",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Surface(
            shape = RoundedCornerShape(AppRadius.card),
            color = colors.surfaceCard,
            border = BorderStroke(0.5.dp, colors.line),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PermissionFeatureRow(
                    title = "浏览相册与动图",
                    desc = "读取本地照片、动图与相册目录，按时间与地点归档"
                )
                AppDivider()
                PermissionFeatureRow(
                    title = "查看位置与足迹地图",
                    desc = "读取拍摄经纬度，在地图上点亮你的旅行足迹"
                )
                AppDivider()
                PermissionFeatureRow(
                    title = "100% 本地处理",
                    desc = "所有扫描与编辑均在本地完成，不上传原图与相册数据"
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        AppButton(
            text = "允许访问照片",
            onClick = onRequest,
            modifier = Modifier.fillMaxWidth()
        )
        if (onRequestFull != null) {
            Spacer(Modifier.height(10.dp))
            AppTextLink(
                text = "直接开启完整文件权限（支持改时间/改位置/整理）",
                onClick = onRequestFull
            )
        }
    }
}

@Composable
private fun PermissionFeatureRow(
    title: String,
    desc: String
) {
    val colors = AppColor.colors
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Text(
            text = desc,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            color = colors.text3
        )
    }
}

// ------------------------------------------------------------------ 工具

internal data class PickSession(
    val target: PhotoItem?,
    val batch: List<PhotoItem>?,
    val modifying: Boolean,
    val nearby: List<GpsEvidence.RefPoint>,
    val auto: GeoPoint?,
    val algo: GeoPoint?,
    val draft: GeoPoint?,
    val hint: GeoPoint?,
    val evidence: GpsEvidence.Evidence?
)
