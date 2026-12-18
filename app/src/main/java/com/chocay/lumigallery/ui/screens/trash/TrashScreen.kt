package com.chocay.lumigallery.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.RoundedCorner
import android.widget.ImageView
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.viewinterop.AndroidView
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
import com.chocay.lumigallery.media.AnimatedImage
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.PhotoCache
import com.chocay.lumigallery.media.PhotoRotation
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
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppChip
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppPullToRefreshBox
import com.chocay.lumigallery.ui.components.AppTextField
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppToastData
import com.chocay.lumigallery.ui.components.AppToastHost
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.components.BindBackdropGridScroll
import com.chocay.lumigallery.ui.components.FAST_SCROLL_DATE_FMT
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
import com.chocay.lumigallery.ui.components.FloatingGlassBar
import com.chocay.lumigallery.ui.components.GalleryFastScroller
import com.chocay.lumigallery.ui.components.LocalBackdropBlurState
import com.chocay.lumigallery.ui.components.ProgressDialog
import com.chocay.lumigallery.ui.components.backdropSource
import com.chocay.lumigallery.ui.components.rememberBackdropBlurState
import com.chocay.lumigallery.ui.components.RenameDialog
import com.chocay.lumigallery.ui.components.RenameSample
import com.chocay.lumigallery.ui.components.SectionCard
import com.chocay.lumigallery.ui.components.SelectionBadge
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

internal enum class TrashViewMode {
    FLAT_NEWEST,
    GROUPED_BY_ALBUM
}

internal data class TrashAlbumGroup(
    val key: String,
    val albumName: String,
    val albumDir: String?,
    val entries: List<TrashBin.Entry>,
    val latestTrashedAt: Long
)

internal sealed interface TrashGridRow {
    val rowKey: String

    data class Header(
        val groupKey: String,
        val albumName: String,
        val entries: List<TrashBin.Entry>
    ) : TrashGridRow {
        override val rowKey: String = "header_$groupKey"
    }

    data class Item(val entry: TrashBin.Entry) : TrashGridRow {
        override val rowKey: String = entry.file.absolutePath
    }
}

/**
 * 将回收站条目按相册目录分组，每个相册内部按最新删除时间降序排列，
 * 相册分组本身也按组内最新删除时间降序排列。
 */
internal fun buildTrashAlbumGroups(entries: List<TrashBin.Entry>): List<TrashAlbumGroup> {
    if (entries.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<TrashBin.Entry>>()
    for (entry in entries) {
        val dir = entry.albumDir ?: entry.originalPath?.let { File(it).parent } ?: ""
        grouped.getOrPut(dir) { ArrayList() }.add(entry)
    }
    return grouped.entries.map { (dir, list) ->
        val sorted = list.sortedByDescending { it.trashedAt }
        val first = sorted.first()
        val albumName = first.albumName?.takeIf { it.isNotBlank() }
            ?: dir.takeIf { it.isNotBlank() }?.let { File(it).name }?.takeIf { it.isNotBlank() }
            ?: "未知相册"
        TrashAlbumGroup(
            key = dir.ifBlank { "__unknown__" },
            albumName = albumName,
            albumDir = dir.takeIf { it.isNotBlank() },
            entries = sorted,
            latestTrashedAt = first.trashedAt
        )
    }.sortedWith(
        compareByDescending<TrashAlbumGroup> { it.latestTrashedAt }
            .thenBy { it.albumName.lowercase() }
    )
}

internal data class TrashRestorePending(
    val title: String,
    val message: String,
    val entries: List<TrashBin.Entry>
)

@Composable
internal fun TrashScreen(
    entries: List<TrashBin.Entry>,
    loading: Boolean,
    working: Boolean,
    state: LazyGridState,
    onBack: () -> Unit,
    onRestore: (List<TrashBin.Entry>) -> Unit,
    onPurge: (List<TrashBin.Entry>) -> Unit,
    onEmpty: () -> Unit
) {
    val colors = AppColor.colors
    val uniqueEntries = remember(entries) { entries.distinctBy { it.file.absolutePath } }
    var multi by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewPath by remember { mutableStateOf<String?>(null) }
    var restorePending by remember { mutableStateOf<TrashRestorePending?>(null) }
    var viewMode by remember { mutableStateOf(TrashViewMode.FLAT_NEWEST) }
    var isDraggingFastScroller by remember { mutableStateOf(false) }

    fun keyOf(e: TrashBin.Entry) = e.file.absolutePath
    val chosen = uniqueEntries.filter { keyOf(it) in selected }
    val albumGroups = remember(uniqueEntries, viewMode) {
        if (viewMode == TrashViewMode.GROUPED_BY_ALBUM) buildTrashAlbumGroups(uniqueEntries) else emptyList()
    }
    val gridRows = remember(uniqueEntries, viewMode, albumGroups) {
        if (viewMode == TrashViewMode.FLAT_NEWEST) {
            emptyList()
        } else {
            buildList {
                for (group in albumGroups) {
                    add(
                        TrashGridRow.Header(
                            groupKey = group.key,
                            albumName = group.albumName,
                            entries = group.entries
                        )
                    )
                    for (item in group.entries) {
                        add(TrashGridRow.Item(item))
                    }
                }
            }
        }
    }
    val orderedEntries = remember(uniqueEntries, viewMode, gridRows) {
        if (viewMode == TrashViewMode.FLAT_NEWEST) {
            uniqueEntries
        } else {
            gridRows.mapNotNull { (it as? TrashGridRow.Item)?.entry }
        }
    }
    val orderedKeys = remember(orderedEntries) { orderedEntries.map(::keyOf) }
    val entriesNow by rememberUpdatedState(uniqueEntries)
    val orderedEntriesNow by rememberUpdatedState(orderedEntries)

    LaunchedEffect(uniqueEntries) {
        val valid = uniqueEntries.mapTo(HashSet()) { keyOf(it) }
        val filtered = selected.filterTo(HashSet()) { it in valid }
        if (filtered.size != selected.size) selected = filtered
        if (uniqueEntries.isEmpty()) {
            multi = false
            previewPath = null
        } else if (previewPath != null && previewPath !in valid) {
            previewPath = orderedEntries.firstOrNull()?.let(::keyOf)
        }
    }

    LaunchedEffect(state, orderedEntries, isDraggingFastScroller) {
        if (isDraggingFastScroller || orderedEntriesNow.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            first to last
        }
            .distinctUntilChanged()
            .collectLatest { (first, last) ->
                val list = orderedEntriesNow
                if (list.isEmpty()) return@collectLatest
                val from = (last + 1).coerceAtLeast(0)
                val to = (last + 30).coerceAtMost(list.lastIndex)
                val backFrom = (first - 10).coerceAtLeast(0)
                val paths = ArrayList<String>(40)
                for (i in from..to) paths.add(keyOf(list[i]))
                for (i in backFrom until first) paths.add(keyOf(list[i]))
                if (paths.isNotEmpty()) ImageLoader.prefetch(paths, ImageLoader.THUMB_PX)
            }
    }

    Box(Modifier.fillMaxSize()) {
    PanelScaffold(
        title = "回收站",
        subtitle = when {
            loading || uniqueEntries.isEmpty() -> null
            multi -> "已选 ${selected.size} / ${uniqueEntries.size} 项"
            else -> "共 ${uniqueEntries.size} 项"
        },
        actions = {
            if (!loading && uniqueEntries.isNotEmpty()) {
                if (multi) {
                    val allSelected = selected.size == uniqueEntries.size
                    AppTopBarTextAction(
                        text = if (allSelected) "全不选" else "全选",
                        onClick = {
                            selected = if (allSelected) emptySet() else orderedKeys.toSet()
                        }
                    )
                    AppTopBarTextAction(
                        text = "完成",
                        onClick = {
                            multi = false
                            selected = emptySet()
                        }
                    )
                } else {
                    AppTopBarTextAction(
                        text = if (viewMode == TrashViewMode.FLAT_NEWEST) "按相册" else "平铺",
                        enabled = !working,
                        onClick = {
                            viewMode = if (viewMode == TrashViewMode.FLAT_NEWEST) {
                                TrashViewMode.GROUPED_BY_ALBUM
                            } else {
                                TrashViewMode.FLAT_NEWEST
                            }
                        }
                    )
                    AppTopBarTextAction(
                        text = "清空",
                        enabled = !working,
                        color = colors.danger,
                        onClick = { if (!working) onEmpty() }
                    )
                }
            }
        },
        onBack = {
            if (multi) {
                multi = false
                selected = emptySet()
            } else {
                onBack()
            }
        }
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = colors.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            uniqueEntries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "回收站是空的",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    color = colors.text3
                )
            }

            else -> {
                val zone = remember { ZoneId.systemDefault() }
                val gridRowsNow by rememberUpdatedState(gridRows)
                val viewModeNow by rememberUpdatedState(viewMode)
                val trashYearAnchors = remember(uniqueEntries, viewMode, gridRows) {
                    if (viewMode == TrashViewMode.FLAT_NEWEST) {
                        buildFastScrollYearAnchors(uniqueEntries) { entry ->
                            Instant.ofEpochMilli(entry.trashedAt).atZone(zone).year
                        }
                    } else {
                        buildFastScrollYearAnchors(gridRows) { row ->
                            val e = (row as? TrashGridRow.Item)?.entry
                            e?.let { Instant.ofEpochMilli(it.trashedAt).atZone(zone).year }
                        }
                    }
                }
                val trashBackdropBlur = rememberBackdropBlurState(enabled = multi)
                BindBackdropGridScroll(trashBackdropBlur, state)
                CompositionLocalProvider(LocalBackdropBlurState provides trashBackdropBlur) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .backdropSource(trashBackdropBlur)
                                .background(colors.surfaceChrome)
                        ) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(5),
                                state = state,
                                userScrollEnabled = !isDraggingFastScroller,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (isDraggingFastScroller) Modifier
                                        else Modifier.dragSelectGesture(
                                            state = state,
                                            orderedKeys = orderedKeys,
                                            selectedKeys = selected,
                                            selectionMode = multi,
                                            onSelectionChange = { next, enter ->
                                                selected = next
                                                if (enter && !multi) multi = true
                                            }
                                        )
                                    ),
                                contentPadding = PaddingValues(bottom = if (multi) 116.dp else 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(1.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                if (viewMode == TrashViewMode.FLAT_NEWEST) {
                                    items(uniqueEntries, key = { keyOf(it) }) { e ->
                                        TrashTile(
                                            e = e,
                                            selected = keyOf(e) in selected,
                                            multi = multi,
                                            allowLoad = !isDraggingFastScroller,
                                            onClick = {
                                                if (multi) {
                                                    val k = keyOf(e)
                                                    selected = if (k in selected) selected - k else selected + k
                                                } else {
                                                    previewPath = keyOf(e)
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    items(
                                        items = gridRows,
                                        key = { it.rowKey },
                                        span = { row ->
                                            if (row is TrashGridRow.Header) GridItemSpan(maxLineSpan) else GridItemSpan(1)
                                        },
                                        contentType = { row ->
                                            if (row is TrashGridRow.Header) "trash_header" else "trash_item"
                                        }
                                    ) { row ->
                                        when (row) {
                                            is TrashGridRow.Header -> TrashAlbumHeader(
                                                albumName = row.albumName,
                                                count = row.entries.size,
                                                canRestoreAll = !multi && !working && row.entries.any { it.canRestore },
                                                onRestoreAll = {
                                                    val restorable = row.entries.filter { it.canRestore }
                                                    if (restorable.isNotEmpty()) {
                                                        restorePending = TrashRestorePending(
                                                            title = "恢复相册「${row.albumName}」",
                                                            message = "确定将该相册回收站中的 ${restorable.size} 项全部恢复到原相册吗？",
                                                            entries = restorable
                                                        )
                                                    }
                                                }
                                            )

                                            is TrashGridRow.Item -> {
                                                val e = row.entry
                                                TrashTile(
                                                    e = e,
                                                    selected = keyOf(e) in selected,
                                                    multi = multi,
                                                    allowLoad = !isDraggingFastScroller,
                                                    onClick = {
                                                        if (multi) {
                                                            val k = keyOf(e)
                                                            selected = if (k in selected) selected - k else selected + k
                                                        } else {
                                                            previewPath = keyOf(e)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 滚动条放在 backdropSource 之外，避免被多选底栏模糊层反复重录并确保拖动丝滑零闪烁
                        GalleryFastScroller(
                            gridState = state,
                            totalItemCount = if (viewMode == TrashViewMode.FLAT_NEWEST) uniqueEntries.size else gridRows.size,
                            yearAnchors = trashYearAnchors,
                            bubbleInfoProvider = { idx ->
                                val e = if (viewModeNow == TrashViewMode.FLAT_NEWEST) {
                                    entriesNow.getOrNull(idx)
                                } else {
                                    when (val row = gridRowsNow.getOrNull(idx)) {
                                        is TrashGridRow.Item -> row.entry
                                        is TrashGridRow.Header -> {
                                            (gridRowsNow.getOrNull(idx + 1) as? TrashGridRow.Item)?.entry
                                        }
                                        null -> null
                                    }
                                }
                                if (e == null) {
                                    FastScrollBubbleInfo(dateText = "无时间")
                                } else {
                                    val dateStr = Instant.ofEpochMilli(e.trashedAt)
                                        .atZone(zone)
                                        .toLocalDate()
                                        .format(FAST_SCROLL_DATE_FMT)
                                    val albumName = e.albumName ?: e.originalPath?.let { File(it).parentFile?.name }
                                    FastScrollBubbleInfo(
                                        dateText = dateStr,
                                        locationText = albumName?.takeIf { it.isNotBlank() }?.let { "原相册：$it" }
                                    )
                                }
                            },
                            showYearTicks = trashYearAnchors.size > 1,
                            onDraggingChanged = { isDraggingFastScroller = it },
                            modifier = Modifier.padding(bottom = if (multi) 88.dp else 0.dp)
                        )

                        if (multi) {
                            FloatingGlassBar {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val restorableChosen = chosen.filter { it.canRestore }
                                    AppButton(
                                        text = "恢复 ${restorableChosen.size}",
                                        onClick = {
                                            if (restorableChosen.isNotEmpty()) {
                                                restorePending = TrashRestorePending(
                                                    title = "恢复所选项目",
                                                    message = "确定将已选的 ${restorableChosen.size} 项恢复到原相册吗？",
                                                    entries = restorableChosen
                                                )
                                            }
                                        },
                                        enabled = restorableChosen.isNotEmpty() && !working,
                                        style = AppButtonStyle.Secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AppButton(
                                        text = "删除 ${chosen.size}",
                                        onClick = { onPurge(chosen) },
                                        enabled = chosen.isNotEmpty() && !working,
                                        style = AppButtonStyle.Danger,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val curPreviewPath = previewPath
    if (curPreviewPath != null && orderedEntries.isNotEmpty()) {
        TrashPreviewOverlay(
            entries = orderedEntries,
            initialPath = curPreviewPath,
            working = working,
            onDismiss = { previewPath = null },
            onRequestRestore = { entry ->
                val albumLabel = entry.albumName?.takeIf { it.isNotBlank() }
                    ?: entry.originalPath?.let { File(it).parentFile?.name }
                    ?: "原相册"
                restorePending = TrashRestorePending(
                    title = "恢复此项目",
                    message = "确定将「${entry.name}」恢复到「$albumLabel」吗？",
                    entries = listOf(entry)
                )
            },
            onRequestPurge = { entry -> onPurge(listOf(entry)) }
        )
    }

    restorePending?.let { pending ->
        AppAlertDialog(
            onDismissRequest = { restorePending = null },
            title = { Text(pending.title) },
            text = {
                Text(
                    pending.message,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text2
                )
            },
            confirmButton = {
                AppButton(
                    text = "恢复",
                    onClick = {
                        val list = pending.entries
                        restorePending = null
                        onRestore(list)
                    },
                    style = AppButtonStyle.Primary,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { restorePending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }
    }
}

@Composable
private fun TrashPreviewOverlay(
    entries: List<TrashBin.Entry>,
    initialPath: String,
    working: Boolean,
    onDismiss: () -> Unit,
    onRequestRestore: (TrashBin.Entry) -> Unit,
    onRequestPurge: (TrashBin.Entry) -> Unit
) {
    val ctx = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val initIdx = remember(initialPath) {
        entries.indexOfFirst { it.file.absolutePath == initialPath }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initIdx.coerceIn(0, (entries.size - 1).coerceAtLeast(0)),
        pageCount = { entries.size }
    )
    var showChrome by remember { mutableStateOf(true) }

    BackHandler(onBack = onDismiss)

    val currentEntry = entries.getOrNull(pagerState.currentPage.coerceIn(0, entries.lastIndex)) ?: return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .background(Color.Black)
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = entries[page]
            val path = item.file.absolutePath
            val isCurrent = pagerState.currentPage == page
            val big = rememberImage(path, ImageLoader.PREVIEW_PX)
            val imgVer = ImageLoader.versionOf(path)
            val rot = remember(path, imgVer) { PhotoRotation.of(ctx, path) }
            val mayBeAnim = remember(path, item.isVideo) {
                !item.isVideo && AnimatedImage.mayBeAnimatedPath(item.name)
            }
            var animDrawable by remember(path, imgVer) { mutableStateOf<AnimatedImageDrawable?>(null) }

            LaunchedEffect(path, imgVer, isCurrent, mayBeAnim) {
                if (!isCurrent || !mayBeAnim) {
                    animDrawable?.stop()
                    animDrawable = null
                    return@LaunchedEffect
                }
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        val f = File(path)
                        if (!f.isFile || !AnimatedImage.isAnimatedImage(f)) return@runCatching null
                        val d = ImageDecoder.decodeDrawable(ImageDecoder.createSource(f)) { decoder, info, _ ->
                            val maxSide = maxOf(info.size.width, info.size.height)
                            if (maxSide > 1440) {
                                val r = 1440f / maxSide.toFloat()
                                decoder.setTargetSize(
                                    (info.size.width * r).toInt().coerceAtLeast(1),
                                    (info.size.height * r).toInt().coerceAtLeast(1)
                                )
                            }
                        }
                        (d as? AnimatedImageDrawable)?.apply {
                            repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                        }
                    }.getOrNull()
                }
                animDrawable = decoded
                decoded?.start()
            }

            DisposableEffect(animDrawable, isCurrent) {
                val d = animDrawable
                if (d != null) {
                    if (isCurrent) d.start() else d.stop()
                }
                onDispose { d?.stop() }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showChrome = !showChrome }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (big != null) {
                    Image(
                        bitmap = big,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = rot.toFloat() }
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.85f),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
                val activeAnim = animDrawable
                if (activeAnim != null) {
                    AndroidView(
                        factory = { context ->
                            ImageView(context).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                isClickable = false
                                isFocusable = false
                                setImageDrawable(activeAnim)
                                if (isCurrent && !activeAnim.isRunning) activeAnim.start()
                            }
                        },
                        update = { iv ->
                            if (iv.drawable !== activeAnim) iv.setImageDrawable(activeAnim)
                            if (isCurrent && !activeAnim.isRunning) activeAnim.start()
                            else if (!isCurrent && activeAnim.isRunning) activeAnim.stop()
                        },
                        onRelease = { iv ->
                            (iv.drawable as? AnimatedImageDrawable)?.stop()
                            iv.setImageDrawable(null)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = rot.toFloat() }
                    )
                }
                if (item.isVideo) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_badge_video),
                            contentDescription = "视频",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // 顶部返回与页码栏
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.68f),
                            1f to Color.Transparent
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(AppSize.iconButton)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                        modifier = Modifier.size(AppSize.topBarIcon)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${pagerState.currentPage + 1} / ${entries.size}",
                    style = AppTnum.primary,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                val typeLabel = when {
                    currentEntry.isVideo -> "视频"
                    AnimatedImage.isGifPath(currentEntry.name) -> "GIF"
                    else -> null
                }
                if (typeLabel != null) {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = typeLabel,
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }

        // 底部元数据（文件名、删除时间、原相册、大小）与快捷恢复/删除操作
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val deletedTimeText = remember(currentEntry.trashedAt) {
                formatTrashDeletedTime(currentEntry.trashedAt, zone)
            }
            val albumText = remember(currentEntry.albumName, currentEntry.originalPath) {
                currentEntry.albumName?.takeIf { it.isNotBlank() }
                    ?: currentEntry.originalPath?.let { File(it).parentFile?.name }?.takeIf { it.isNotBlank() }
                    ?: "未知相册"
            }
            val sizeText = remember(currentEntry.sizeBytes) {
                if (currentEntry.sizeBytes > 0L) ParamsFormat.formatBytes(currentEntry.sizeBytes) else null
            }
            val metaLine = buildString {
                append("原相册：")
                append(albumText)
                if (sizeText != null) {
                    append("  ·  ")
                    append(sizeText)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.25f to Color.Black.copy(alpha = 0.62f),
                            1f to Color.Black.copy(alpha = 0.86f)
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = currentEntry.name,
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "删除时间：$deletedTimeText",
                    style = AppTnum.secondary,
                    color = Color.White.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = metaLine,
                    style = AppTnum.secondary,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentEntry.canRestore) {
                        AppButton(
                            text = "恢复",
                            onClick = { onRequestRestore(currentEntry) },
                            enabled = !working,
                            style = AppButtonStyle.StageGlass,
                            height = 42.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AppButton(
                        text = "彻底删除",
                        onClick = { onRequestPurge(currentEntry) },
                        enabled = !working,
                        style = AppButtonStyle.StageDanger,
                        height = 42.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun TrashAlbumHeader(
    albumName: String,
    count: Int,
    canRestoreAll: Boolean = false,
    onRestoreAll: () -> Unit = {}
) {
    val colors = AppColor.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = albumName,
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$count 项",
                style = AppTnum.secondary,
                color = colors.text3
            )
        }
        if (canRestoreAll) {
            Spacer(Modifier.width(12.dp))
            AppTextLink(
                text = "恢复相册",
                onClick = onRestoreAll
            )
        }
    }
}

@Composable
internal fun TrashTile(
    e: TrashBin.Entry,
    selected: Boolean,
    multi: Boolean,
    allowLoad: Boolean = true,
    onClick: () -> Unit
) {
    MediaGridTile(
        path = e.file.absolutePath,
        contentDescription = e.name,
        thumbPx = ImageLoader.THUMB_PX,
        allowLoad = allowLoad,
        isVideo = e.isVideo,
        isAnimated = !e.isVideo && AnimatedImage.isGifPath(e.name),
        selectionMode = multi,
        selected = selected,
        onClick = onClick
    )
}

internal val TRASH_TIME_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")

internal val TRASH_FULL_TIME_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal fun formatTrashDeletedTime(trashedAtMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    if (trashedAtMs > 0L) {
        Instant.ofEpochMilli(trashedAtMs).atZone(zone).format(TRASH_FULL_TIME_FMT)
    } else {
        "未知"
    }

