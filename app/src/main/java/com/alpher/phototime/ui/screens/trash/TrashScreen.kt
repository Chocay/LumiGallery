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
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import com.alpher.phototime.ui.components.BindBackdropGridScroll
import com.alpher.phototime.ui.components.FAST_SCROLL_DATE_FMT
import com.alpher.phototime.ui.components.FastScrollBubbleInfo
import com.alpher.phototime.ui.components.FloatingGlassBar
import com.alpher.phototime.ui.components.GalleryFastScroller
import com.alpher.phototime.ui.components.LocalBackdropBlurState
import com.alpher.phototime.ui.components.ProgressDialog
import com.alpher.phototime.ui.components.backdropSource
import com.alpher.phototime.ui.components.rememberBackdropBlurState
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
    var multi by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var preview by remember { mutableStateOf<TrashBin.Entry?>(null) }
    var viewMode by remember { mutableStateOf(TrashViewMode.FLAT_NEWEST) }

    fun keyOf(e: TrashBin.Entry) = e.file.absolutePath
    val chosen = entries.filter { keyOf(it) in selected }
    val albumGroups = remember(entries, viewMode) {
        if (viewMode == TrashViewMode.GROUPED_BY_ALBUM) buildTrashAlbumGroups(entries) else emptyList()
    }
    val gridRows = remember(entries, viewMode, albumGroups) {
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
    val orderedKeys = remember(entries, viewMode, gridRows) {
        if (viewMode == TrashViewMode.FLAT_NEWEST) {
            entries.map { keyOf(it) }
        } else {
            gridRows.mapNotNull { (it as? TrashGridRow.Item)?.entry?.let(::keyOf) }
        }
    }
    val entriesNow by rememberUpdatedState(entries)

    LaunchedEffect(entries) {
        val valid = entries.mapTo(HashSet()) { keyOf(it) }
        val filtered = selected.filterTo(HashSet()) { it in valid }
        if (filtered.size != selected.size) selected = filtered
        if (entries.isEmpty()) multi = false
    }

    LaunchedEffect(state, entries) {
        if (entriesNow.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val info = state.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            first to last
        }
            .distinctUntilChanged()
            .collectLatest { (first, last) ->
                val list = entriesNow
                if (list.isEmpty()) return@collectLatest
                val from = (last + 1).coerceAtLeast(0)
                val to = (last + 24).coerceAtMost(list.lastIndex)
                val backFrom = (first - 8).coerceAtLeast(0)
                val paths = ArrayList<String>(32)
                for (i in from..to) paths.add(keyOf(list[i]))
                for (i in backFrom until first) paths.add(keyOf(list[i]))
                if (paths.isNotEmpty()) ImageLoader.prefetch(paths, ImageLoader.THUMB_PX)
            }
    }

    PanelScaffold(
        title = "回收站",
        subtitle = when {
            loading || entries.isEmpty() -> null
            multi -> "已选 ${selected.size} / ${entries.size} 项"
            else -> "共 ${entries.size} 项"
        },
        actions = {
            if (!loading && entries.isNotEmpty()) {
                if (multi) {
                    val allSelected = selected.size == entries.size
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

            entries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                val trashYearAnchors = remember(entries, viewMode, gridRows) {
                    if (viewMode == TrashViewMode.FLAT_NEWEST) {
                        buildFastScrollYearAnchors(entries) { entry ->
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
                            columns = GridCells.Fixed(4),
                            state = state,
                            modifier = Modifier
                                .fillMaxSize()
                                .dragSelectGesture(
                                    state = state,
                                    orderedKeys = orderedKeys,
                                    selectedKeys = selected,
                                    selectionMode = multi,
                                    onSelectionChange = { next, enter ->
                                        selected = next
                                        if (enter && !multi) multi = true
                                    }
                                ),
                            contentPadding = PaddingValues(bottom = if (multi) 116.dp else 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            if (viewMode == TrashViewMode.FLAT_NEWEST) {
                                items(entries, key = { keyOf(it) }) { e ->
                                    TrashTile(
                                        e = e,
                                        selected = keyOf(e) in selected,
                                        multi = multi,
                                        onClick = {
                                            if (multi) {
                                                val k = keyOf(e)
                                                selected = if (k in selected) selected - k else selected + k
                                            } else {
                                                preview = e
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
                                                if (restorable.isNotEmpty()) onRestore(restorable)
                                            }
                                        )

                                        is TrashGridRow.Item -> {
                                            val e = row.entry
                                            TrashTile(
                                                e = e,
                                                selected = keyOf(e) in selected,
                                                multi = multi,
                                                onClick = {
                                                    if (multi) {
                                                        val k = keyOf(e)
                                                        selected = if (k in selected) selected - k else selected + k
                                                    } else {
                                                        preview = e
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        GalleryFastScroller(
                            gridState = state,
                            totalItemCount = if (viewMode == TrashViewMode.FLAT_NEWEST) entries.size else gridRows.size,
                            yearAnchors = trashYearAnchors,
                            bubbleInfoProvider = { idx ->
                                val e = if (viewModeNow == TrashViewMode.FLAT_NEWEST) {
                                    entriesNow.getOrNull(idx)
                                } else {
                                    when (val row = gridRowsNow.getOrNull(idx)) {
                                        is TrashGridRow.Item -> row.entry
                                        is TrashGridRow.Header -> {
                                            val nextItem = (gridRowsNow.getOrNull(idx + 1) as? TrashGridRow.Item)?.entry
                                            nextItem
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
                            showYearTicks = trashYearAnchors.isNotEmpty()
                        )
                        }

                        if (multi) {
                            FloatingGlassBar {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AppButton(
                                        text = "恢复 ${chosen.count { it.canRestore }}",
                                        onClick = { onRestore(chosen.filter { it.canRestore }) },
                                        enabled = chosen.any { it.canRestore } && !working,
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

    preview?.let { p ->
        Dialog(
            onDismissRequest = { preview = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { preview = null }
            ) {
                val big = rememberImage(p.file.absolutePath, ImageLoader.PREVIEW_PX)
                if (big != null) {
                    Image(
                        bitmap = big,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }
                Text(
                    p.name,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                )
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
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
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
    onClick: () -> Unit
) {
    MediaGridTile(
        path = e.file.absolutePath,
        contentDescription = e.name,
        thumbPx = ImageLoader.THUMB_PX,
        isVideo = e.isVideo,
        isAnimated = !e.isVideo && com.alpher.phototime.media.AnimatedImage.isGifPath(e.name),
        selectionMode = multi,
        selected = selected,
        onClick = onClick
    )
}

internal val TRASH_TIME_FMT: java.time.format.DateTimeFormatter =
    java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")

