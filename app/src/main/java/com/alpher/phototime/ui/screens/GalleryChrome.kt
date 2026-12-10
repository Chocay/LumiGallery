package com.alpher.phototime.ui.screens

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.alpher.phototime.BuildConfig
import com.alpher.phototime.R
import com.alpher.phototime.backup.BackupRestore
import com.alpher.phototime.diag.CrashLog
import com.alpher.phototime.diag.Diagnose
import com.alpher.phototime.file.AlbumStore
import com.alpher.phototime.file.MediaRenamer
import com.alpher.phototime.file.MediaTransfer
import com.alpher.phototime.file.TrashBin
import com.alpher.phototime.location.GpsCluster
import com.alpher.phototime.location.GpsEvidence
import com.alpher.phototime.location.GpsFixer
import com.alpher.phototime.location.LocationSampleExport
import com.alpher.phototime.location.MapConfig
import com.alpher.phototime.location.MapCore
import com.alpher.phototime.location.TrackPoint
import com.alpher.phototime.location.TrailExport
import com.alpher.phototime.location.TrailFile
import com.alpher.phototime.location.TrailTrack
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.MediaRefresh
import com.alpher.phototime.media.PhotoCache
import com.alpher.phototime.media.PhotoScanner
import com.alpher.phototime.media.VisualFingerprint
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.AlbumEntry
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.GroupMode
import com.alpher.phototime.model.Keyword
import com.alpher.phototime.model.OrderedSelection
import com.alpher.phototime.model.ParamsFormat
import com.alpher.phototime.model.PhotoFilter
import com.alpher.phototime.model.PhotoFilterGroup
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.RenameTemplate
import com.alpher.phototime.model.SortKey
import com.alpher.phototime.model.TargetTimes
import com.alpher.phototime.model.TimePlan
import com.alpher.phototime.model.TimeSource
import com.alpher.phototime.model.VisualSimilarity
import com.alpher.phototime.model.groupModeOf
import com.alpher.phototime.time.Applier
import com.alpher.phototime.time.PhotoSync
import com.alpher.phototime.time.TimeResolver
import com.alpher.phototime.time.WriteDecider
import com.alpher.phototime.ui.components.AppAlertDialog
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppChip
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppDropdownDivider
import com.alpher.phototime.ui.components.AppDropdownMenu
import com.alpher.phototime.ui.components.AppDropdownMenuItem
import com.alpher.phototime.ui.components.AppPullToRefreshBox
import com.alpher.phototime.ui.components.AppTextField
import com.alpher.phototime.ui.components.AppTextLink
import com.alpher.phototime.ui.components.AppToastData
import com.alpher.phototime.ui.components.AppToastHost
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.AppTopBarTextAction
import com.alpher.phototime.ui.components.FAST_SCROLL_DATE_FMT
import com.alpher.phototime.ui.components.FastScrollBubbleInfo
import com.alpher.phototime.ui.components.GalleryFastScroller
import com.alpher.phototime.ui.components.ProgressDialog
import com.alpher.phototime.ui.components.RenameDialog
import com.alpher.phototime.ui.components.RenameSample
import com.alpher.phototime.ui.components.SectionCard
import com.alpher.phototime.ui.components.SelectionBadge
import com.alpher.phototime.ui.components.SortDirectionIcon
import com.alpher.phototime.ui.components.TOP_BAR_HEIGHT
import com.alpher.phototime.ui.components.TimeEditorDialog
import com.alpher.phototime.ui.components.TimePart
import com.alpher.phototime.ui.components.buildFastScrollYearAnchors
import com.alpher.phototime.ui.components.rememberPhotoFastScrollBubbleProvider
import com.alpher.phototime.ui.location.GpsConfigScreen
import com.alpher.phototime.ui.location.GpsDots
import com.alpher.phototime.ui.location.GpsPreviewScreen
import com.alpher.phototime.ui.location.GpsScope
import com.alpher.phototime.ui.location.GpsSheet
import com.alpher.phototime.ui.location.GpsSummary
import com.alpher.phototime.ui.location.MapCameraMemo
import com.alpher.phototime.ui.location.MapDot
import com.alpher.phototime.ui.location.MapPin
import com.alpher.phototime.ui.location.MapStage
import com.alpher.phototime.ui.location.PickState
import com.alpher.phototime.ui.location.PreviewFilterState
import com.alpher.phototime.ui.location.PreviewReturnAnchor
import com.alpher.phototime.ui.location.PreviewSort
import com.alpher.phototime.ui.location.PreviewStatusFilter
import com.alpher.phototime.ui.nav.AppRoute
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import com.alpher.phototime.ui.viewer.PhotoViewer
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
                            Icons.Filled.Close,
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
 * 筛选条件与折叠式搜索框合二为一：
 * 常态只占两行筛选标签空间（搜索以轻量胶囊挂在第二行右侧），点击「搜索」才展开输入框，节省上方屏幕空间。
 */
@Composable
internal fun FilterBar(
    filters: Set<PhotoFilter>,
    onToggle: (PhotoFilter) -> Unit,
    onClear: () -> Unit,
    counts: Map<PhotoFilter, Int>,
    keyword: String,
    hits: Int,
    total: Int,
    onKeyword: (String) -> Unit
) {
    val colors = AppColor.colors
    val timeFilters = remember { PhotoFilter.entries.filter { it.group == PhotoFilterGroup.TIME } }
    val locFilters = remember { PhotoFilter.entries.filter { it.group == PhotoFilterGroup.LOCATION } }
    var searchOpen by remember { mutableStateOf(keyword.isNotEmpty()) }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            runCatching { searchFocus.requestFocus() }
        }
    }

    // 两排全量留在屏内，绝不把筛选项与激活态藏到横向滚动的屏幕外边
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSize.pageMargin, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            timeFilters.forEach { f ->
                AppChip(
                    selected = f in filters,
                    onClick = { onToggle(f) }
                ) {
                    Text("${f.label} ${counts[f] ?: 0}", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.weight(1f))
            val searchActive = searchOpen || keyword.isNotEmpty()
            AppChip(
                selected = searchActive,
                onClick = {
                    if (searchActive && keyword.isEmpty()) {
                        searchOpen = false
                    } else {
                        searchOpen = !searchOpen
                    }
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SearchOutlineIcon(
                        tint = if (searchActive) colors.primary else colors.text2,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (keyword.isNotEmpty()) "$hits/$total" else "搜索",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            locFilters.forEach { f ->
                AppChip(
                    selected = f in filters,
                    onClick = { onToggle(f) }
                ) {
                    Text("${f.label} ${counts[f] ?: 0}", maxLines = 1, softWrap = false)
                }
            }
            Spacer(Modifier.weight(1f))
            if (filters.isNotEmpty()) {
                Text(
                    "清空(${filters.size})",
                    style = AppTnum.secondary,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onClear)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
        AnimatedVisibility(
            visible = searchOpen || keyword.isNotEmpty(),
            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
        ) {
            AppTextField(
                value = keyword,
                onValueChange = onKeyword,
                placeholder = "按文件名搜索，空格分隔多个关键词",
                textStyle = TextStyle(fontSize = AppText.Secondary, lineHeight = AppText.SecondaryLine),
                focusRequester = searchFocus,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (keyword.isNotEmpty()) {
                            Text(
                                "$hits / $total",
                                style = AppTnum.secondary,
                                color = colors.text3
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (keyword.isNotEmpty()) onKeyword("")
                                    searchOpen = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = if (keyword.isNotEmpty()) "清空并收起" else "收起搜索",
                                tint = colors.text3,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            )
        }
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
@Composable
internal fun SettingsOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(AppSize.topBarIcon)) {
    Canvas(modifier) {
        val s = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val sw = (s * 0.082f).coerceAtLeast(1.6f)
        val innerR = s * 0.15f
        val baseR = s * 0.31f
        val tipR = s * 0.40f
        drawCircle(color = tint, radius = innerR, center = Offset(cx, cy), style = Stroke(width = sw))
        val teeth = 6
        val gear = Path().apply {
            val steps = teeth * 4
            for (i in 0 until steps) {
                val a = (i.toDouble() / steps) * 2.0 * kotlin.math.PI - kotlin.math.PI / 2.0
                val phase = i % 4
                val rr = if (phase == 0 || phase == 1) tipR else baseR
                val x = cx + (rr * kotlin.math.cos(a)).toFloat()
                val y = cy + (rr * kotlin.math.sin(a)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(gear, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 极简线性地图足迹图标：三折地图轮廓 + 折痕线 */
@Composable
internal fun TrailMapOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(AppSize.topBarIcon)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.082f).coerceAtLeast(1.6f)
        val x0 = w * 0.14f
        val x1 = w * 0.38f
        val x2 = w * 0.62f
        val x3 = w * 0.86f
        val topL = h * 0.23f
        val topH = h * 0.16f
        val botH = h * 0.84f
        val botL = h * 0.77f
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

/** 浮层底栏的内容高度：常态和多选态用同一个值，进多选时不会突然长高 */
internal val BAR_HEIGHT = 66.dp

/** 底栏本体 + 它离手势条那条缝：网格底部要让出的总高度 */
internal val BAR_SPACE = BAR_HEIGHT + 8.dp


/**
 * 底栏。
 *
 * 只有**选中状态**下才出现动作按钮：以前常态就有「批量 / 应用」两个，
 * 但那时候它们作用的是整个相册 —— 一个看起来像批量操作的按钮却会动全部文件，
 * 误触代价太大。现在想动文件必须先长按进选择，动作才出现，范围就是勾选的那些。
 *
 * 三个动作的排布按「改了什么」收敛：重命名（只改文件名）、删除（不可恢复，标红）、
 * 设置时间（最常用，主按钮）。
 *
 * 形态是**浮层卡片**：圆角、离手势条一条缝、四周留边。这样手势条浮在照片上，
 * 底栏浮在手势条上面一层 —— 不再是一条铺满屏宽的实色带子。
 * 高度写死 [BAR_HEIGHT]：常态和多选态一样高，进多选时下面这排不会突然长一截。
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
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onSetTime: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AppColor.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSize.pageMargin)
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(AppRadius.card),
        color = colors.surfaceCard,
        border = BorderStroke(0.5.dp, colors.line),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val canAct = selectionMode && willApply > 0 && !applying
            BottomBarAction(
                text = "删除",
                color = colors.danger,
                enabled = canAct,
                onClick = onDelete
            )
            BottomBarAction(
                text = "移动",
                color = colors.text1,
                enabled = canAct,
                onClick = onMove
            )
            BottomBarAction(
                text = "复制",
                color = colors.text1,
                enabled = canAct,
                onClick = onCopy
            )
            BottomBarAction(
                text = "重命名",
                color = colors.text1,
                enabled = canAct && !renaming,
                onClick = onRename
            )
            BottomBarAction(
                text = if (applying) "处理中" else "设置时间",
                color = colors.primary,
                enabled = canAct,
                onClick = onSetTime
            )
        }
    }
}

@Composable
internal fun BottomBarAction(
    text: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(AppRadius.icon)
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (pressed && enabled) colors.surfacePressed else Color.Transparent)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) color else colors.text4,
            maxLines = 1
        )
    }
}


@Composable
internal fun PermissionCard(onRequest: () -> Unit) {
    val colors = AppColor.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "需要「所有文件访问」权限",
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "请在系统设置找到「光影空白」→ 打开「允许访问所有文件」→ 返回即可。",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        Spacer(Modifier.height(16.dp))
        AppButton("去授权", onClick = onRequest)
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
