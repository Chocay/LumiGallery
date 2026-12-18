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
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppBottomSheet
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.LocalSheetExpanded
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppChip
import com.chocay.lumigallery.ui.components.AppSelectSurface
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppPullToRefreshBox
import com.chocay.lumigallery.ui.components.AppSegmentedControl
import com.chocay.lumigallery.ui.components.AppTextField
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppToastData
import com.chocay.lumigallery.ui.components.AppToastHost
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.components.FAST_SCROLL_DATE_FMT
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
import com.chocay.lumigallery.ui.components.GalleryFastScroller
import com.chocay.lumigallery.ui.components.ProgressDialog
import com.chocay.lumigallery.ui.components.RenameDialog
import com.chocay.lumigallery.ui.components.RenameSample
import com.chocay.lumigallery.ui.components.SectionCard
import com.chocay.lumigallery.ui.components.SelectionBadge
import com.chocay.lumigallery.ui.components.SortDirectionIcon
import com.chocay.lumigallery.ui.components.TOP_BAR_HEIGHT
import com.chocay.lumigallery.ui.components.MinimalDateRangeSheet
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BoxScope.AppCoverAndToastOverlay(state: AppScreenState) {
    val appColors = AppColor.colors
    with(state) {
    BackHandler(enabled = coverPickerAlbum != null) { coverPickerAlbum = null }
    AnimatedVisibility(
        visible = coverPickerAlbum != null,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(150)),
        modifier = Modifier.zIndex(90f)
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            Modifier
                .fillMaxSize()
                .background(appColors.scrim)
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = { coverPickerAlbum = null }
                )
        )
    }
    AnimatedVisibility(
        visible = coverPickerAlbum != null,
        enter = slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140)),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .zIndex(91f)
    ) {
        lastCoverPickerAlbum?.let { targetAlbum ->
            val density = LocalDensity.current
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val rawScreenCornerPx = remember(ctx) { screenCornerRadiusPx(ctx) }
            val topCornerDp = with(density) { rawScreenCornerPx.toDp() }.let {
                if (it > 0.dp) it else AppRadius.sheet
            }
            val sheetShape = RoundedCornerShape(topStart = topCornerDp, topEnd = topCornerDp)

            val rawChoices = photos.filter { it.dirPath == targetAlbum.path }
            val sortedChoices = remember(rawChoices, sortKey, newestFirst) {
                rawChoices.sortedWith(sortKey.comparator(newestFirst))
            }
            val albumBusy = targetAlbum.path !in completedAlbums &&
                (activeAlbumPath == targetAlbum.path || loadingAlbum)
            val hasCustomCover = targetAlbum.path in customCovers

            val coverGridState = remember(targetAlbum.path) { LazyGridState() }
            var dragOffsetPx by remember(targetAlbum.path) { mutableFloatStateOf(0f) }
            var sheetHeightPx by remember(targetAlbum.path) { mutableFloatStateOf(0f) }
            val dismissThresholdPx = with(density) { 110.dp.toPx() }
            val headerDragState = rememberDraggableState { delta ->
                dragOffsetPx = (dragOffsetPx + delta).coerceAtLeast(0f)
            }

            val coverYearAnchors = remember(sortedChoices, sortKey) {
                if (!sortKey.byMonth) emptyList()
                else buildFastScrollYearAnchors(sortedChoices) { it.displayTime?.year }
            }
            val coverBubbleProvider = rememberPhotoFastScrollBubbleProvider { idx ->
                sortedChoices.getOrNull(idx)
            }

            val blockInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = TOP_BAR_HEIGHT)
            ) {
                Surface(
                    shape = sheetShape,
                    color = appColors.surfaceChrome,
                    contentColor = appColors.text1,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(0, dragOffsetPx.roundToInt()) }
                        .onSizeChanged { sheetHeightPx = it.height.toFloat() }
                        .clickable(
                            interactionSource = blockInteraction,
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // 顶部把手与标题栏整块支持向下拖拽关闭
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = headerDragState,
                                    onDragStopped = { vel ->
                                        val limit = if (sheetHeightPx > 0f) minOf(sheetHeightPx * 0.25f, dismissThresholdPx)
                                        else dismissThresholdPx
                                        if (vel > 750f || dragOffsetPx > limit) {
                                            coverPickerAlbum = null
                                        } else {
                                            val start = dragOffsetPx
                                            scope.launch {
                                                val anim = Animatable(start)
                                                anim.animateTo(0f, tween(160, easing = FastOutSlowInEasing)) {
                                                    dragOffsetPx = value
                                                }
                                            }
                                        }
                                    }
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 36.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(appColors.grabber)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(TOP_BAR_HEIGHT)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppTopBarIconButton(onClick = { coverPickerAlbum = null }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "关闭",
                                        tint = appColors.text1,
                                        modifier = Modifier.size(AppSize.topBarIcon)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "设置相册封面",
                                    fontSize = AppText.Title,
                                    lineHeight = AppText.TitleLine,
                                    fontWeight = FontWeight.Medium,
                                    color = appColors.text1,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                AppTopBarTextAction(
                                    text = "恢复默认封面",
                                    color = if (hasCustomCover) appColors.primary else appColors.text3,
                                    onClick = {
                                        if (hasCustomCover) {
                                            clearAlbumCover(targetAlbum.path)
                                            coverPickerAlbum = null
                                        } else {
                                            toast("当前已是默认封面")
                                        }
                                    }
                                )
                            }
                        }
                        AppDivider()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when {
                                albumBusy && sortedChoices.isEmpty() -> Box(
                                    Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = appColors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                sortedChoices.isEmpty() -> Box(
                                    Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "该相册内暂无照片可设为封面",
                                        fontSize = AppText.Secondary,
                                        lineHeight = AppText.SecondaryLine,
                                        color = appColors.text3
                                    )
                                }
                                else -> {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        state = coverGridState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 12.dp + navBottom),
                                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        items(sortedChoices, key = { it.path }) { photo ->
                                            val isCurCover = targetAlbum.coverPath == photo.path
                                            MediaGridTile(
                                                path = photo.path,
                                                contentDescription = photo.name,
                                                thumbPx = ImageLoader.THUMB_PX,
                                                isVideo = photo.isVideo,
                                                durationMs = photo.durationMs,
                                                isMotionPhoto = photo.isMotionPhoto,
                                                isAnimated = photo.isAnimated,
                                                showTags = true,
                                                selectionMode = isCurCover,
                                                selected = isCurCover,
                                                onClick = {
                                                    setAlbumCover(targetAlbum.path, photo.path)
                                                    coverPickerAlbum = null
                                                }
                                            )
                                        }
                                    }
                                    GalleryFastScroller(
                                        gridState = coverGridState,
                                        totalItemCount = sortedChoices.size,
                                        yearAnchors = coverYearAnchors,
                                        bubbleInfoProvider = coverBubbleProvider,
                                        showYearTicks = sortKey.byMonth && coverYearAnchors.isNotEmpty(),
                                        modifier = Modifier.padding(bottom = navBottom)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    AppToastHost(
        toast = toastData,
        onDismiss = { toastData = null },
        modifier = Modifier.align(Alignment.BottomCenter).zIndex(99f)
    )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppScreenState.AppDialogsOverlay() {
    val appColors = AppColor.colors

    // 进度对话框只服务批量操作；单张（progressTotal 被清零）不弹
    if ((gpsWorking || exportingSamples || transferring || deleting || trashWorking) && progressTotal > 0) {
        ProgressDialog(progressTitle, progressDone, progressTotal)
    }

    if (createAlbumOpen) {
        val validName = MediaTransfer.validateAlbumName(createAlbumName)
        val rootDir = remember(rootPath) { File(rootPath.trim()) }
        val parentOptions = remember(rootDir) { MediaTransfer.albumParentOptions(rootDir) }
        val selectedParent = parentOptions.firstOrNull { it.absolutePath == createAlbumParentPath }
            ?: parentOptions.first()
        AppAlertDialog(
            onDismissRequest = { createAlbumOpen = false },
            title = { Text("新建相册") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "选择创建路径：",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        parentOptions.forEach { option ->
                            val label = if (option.absolutePath == rootDir.absolutePath) "根目录" else option.name
                            AppChip(
                                selected = option.absolutePath == selectedParent.absolutePath,
                                onClick = { createAlbumParentPath = option.absolutePath },
                                surface = AppSelectSurface.OnCard
                            ) {
                                Text(label, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    Text(
                        "将在 ${selectedParent.name} 下创建相册文件夹：",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3
                    )
                    AppTextField(
                        value = createAlbumName,
                        onValueChange = { createAlbumName = it },
                        placeholder = "输入相册名称"
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "创建",
                    enabled = validName != null,
                    onClick = {
                        val created = createUserAlbum(createAlbumName, selectedParent)
                        if (created != null) {
                            createAlbumOpen = false
                            createAlbumName = ""
                        }
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { createAlbumOpen = false },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // coverPickerAlbum 已改为顶部抽屉（见上面 Box 内的 AnimatedVisibility）

    transferPending?.let { (itemsToTransfer, initialMode) ->
        var activeMode by remember(transferPending) { mutableStateOf(initialMode) }
        var selectedTargetPath by remember(transferPending) { mutableStateOf<String?>(null) }
        val realAlbums = albums.filterNot { it.isAll }
        val sourceDirs = remember(itemsToTransfer) { itemsToTransfer.mapTo(HashSet()) { it.dirPath } }
        val selectedTarget = realAlbums.firstOrNull { target ->
            val allInTarget = sourceDirs.size == 1 && target.path in sourceDirs
            val disabled = activeMode == MediaTransfer.Mode.MOVE && allInTarget
            !disabled && target.path == selectedTargetPath
        }
        AppBottomSheet(
            onDismissRequest = {
                gallerySheetPullBridge.reset()
                transferPending = null
            },
            title = "${activeMode.label}（${itemsToTransfer.size} 项）",
            pullBridge = gallerySheetPullBridge,
            bottomButtons = {
                AppButton(
                    text = "取消",
                    onClick = { transferPending = null },
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.weight(1f)
                )
                AppButton(
                    text = "确认",
                    enabled = selectedTarget != null,
                    onClick = {
                        selectedTarget?.let { runTransfer(itemsToTransfer, it, activeMode) }
                    },
                    style = AppButtonStyle.Primary,
                    modifier = Modifier.weight(1f)
                )
            }
        ) {
            val sheetExpanded = LocalSheetExpanded.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (sheetExpanded) Modifier.fillMaxHeight() else Modifier),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppSegmentedControl(
                    items = MediaTransfer.Mode.entries,
                    selected = activeMode,
                    onSelect = { activeMode = it },
                    modifier = Modifier.fillMaxWidth(),
                    height = AppSize.segmented,
                    surface = AppSelectSurface.OnChrome,
                    textStyle = AppTnum.secondary
                ) { m, sel ->
                    val tint = if (sel) appColors.text1 else appColors.text2
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (m == MediaTransfer.Mode.MOVE) {
                            MoveTransferVectorIcon(
                                tint = tint,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            CopyOutlineIcon(
                                tint = tint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (m == MediaTransfer.Mode.MOVE) "移动" else "复制",
                            maxLines = 1
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "保留原照片修改时间",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3,
                        modifier = Modifier.weight(1f)
                    )
                    AppTextLink(
                        text = "+ 新建相册",
                        onClick = {
                            createAlbumName = ""
                            createAlbumOpen = true
                        }
                    )
                }

                if (realAlbums.isEmpty()) {
                    Text(
                        "暂无可选相册，请先新建相册",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = sheetExpanded),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(realAlbums, key = { it.path }) { target ->
                            val allInTarget = sourceDirs.size == 1 && target.path in sourceDirs
                            val disabled = activeMode == MediaTransfer.Mode.MOVE && allInTarget
                            val isSelected = !disabled && target.path == selectedTargetPath
                            val rowShape = RoundedCornerShape(AppRadius.card)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(
                                        when {
                                            isSelected -> appColors.primarySoftBg
                                            disabled -> appColors.surfaceCard.copy(alpha = 0.55f)
                                            else -> appColors.surfaceCard
                                        }
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(1.dp, appColors.primarySoftBorder, rowShape)
                                        else Modifier.border(0.5.dp, appColors.line, rowShape)
                                    )
                                    .clickable(enabled = !disabled) {
                                        selectedTargetPath = if (isSelected) null else target.path
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(appColors.surfacePressed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val cover = target.coverPath
                                    if (cover != null) {
                                        val bmp = rememberImage(cover, ImageLoader.THUMB_PX)
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp,
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        target.name,
                                        fontSize = AppText.Primary,
                                        lineHeight = AppText.PrimaryLine,
                                        fontWeight = FontWeight.Medium,
                                        color = when {
                                            disabled -> appColors.text4
                                            isSelected -> appColors.primary
                                            else -> appColors.text1
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (disabled) "当前所在相册" else "${target.photoCount} 项 · ${target.subPath}",
                                        style = AppTnum.secondary,
                                        color = appColors.text3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isSelected) {
                                    Spacer(Modifier.width(8.dp))
                                    SelectionBadge(selected = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (exportFieldsDialogOpen) {
        val allFields = LocationSampleExport.ExportField.entries
        val allChecked = selectedExportFields.size == allFields.size
        AppAlertDialog(
            onDismissRequest = { exportFieldsDialogOpen = false },
            title = { Text("导出照片元数据") },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "选择需要导出的 CSV 字段",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = appColors.text2,
                            modifier = Modifier.weight(1f)
                        )
                        AppTextLink(
                            text = if (allChecked) "恢复默认" else "全选",
                            onClick = {
                                selectedExportFields = if (allChecked) {
                                    LocationSampleExport.DEFAULT_FIELDS
                                } else {
                                    allFields.toSet()
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        allFields.forEach { field ->
                            val checked = field in selectedExportFields
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .clickable {
                                        selectedExportFields = if (checked) {
                                            selectedExportFields - field
                                        } else {
                                            selectedExportFields + field
                                        }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SelectionBadge(selected = checked)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        field.label,
                                        fontSize = AppText.Primary,
                                        lineHeight = AppText.PrimaryLine,
                                        fontWeight = FontWeight.Medium,
                                        color = appColors.text1
                                    )
                                    Text(
                                        field.detail,
                                        fontSize = AppText.Secondary,
                                        lineHeight = AppText.SecondaryLine,
                                        color = appColors.text3
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                AppButton(
                    text = "导出",
                    enabled = selectedExportFields.isNotEmpty() && !exportingSamples,
                    onClick = {
                        exportFieldsDialogOpen = false
                        exportAllLocationSamples(selectedExportFields)
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { exportFieldsDialogOpen = false },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    exportedSampleNotice?.let { (res, saved) ->
        AppAlertDialog(
            onDismissRequest = { exportedSampleNotice = null },
            title = { Text("已导出照片元数据") },
            text = {
                Column {
                    Text(
                        "共导出 ${res.totalPhotos} 张照片（含拍摄时间 ${res.timedCount} 张，带坐标 ${res.locatedCount} 张）。",
                        style = AppTnum.secondary,
                        color = appColors.text2
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "已保存到：${saved.displayPath}",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "分享文件",
                    onClick = {
                        exportedSampleNotice = null
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, saved.uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            ctx.startActivity(Intent.createChooser(share, "分享时间与位置数据"))
                        }.onFailure { toast("没有可用的分享应用") }
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "完成",
                    onClick = { exportedSampleNotice = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 地图足迹时间范围 ----
    val tMin = trailMinDate
    val tMax = trailMaxDate
    if (trailTimeRangeOpen && tMin != null && tMax != null) {
        MinimalDateRangeSheet(
            visible = true,
            minDate = tMin,
            maxDate = tMax,
            initialStart = trailRangeStart ?: tMin,
            initialEnd = trailRangeEnd ?: tMax,
            countPhotosInRange = { s, e -> countTrailPhotosInRange(s, e) },
            onDismiss = { trailTimeRangeOpen = false },
            onConfirm = { s, e ->
                trailTimeRangeOpen = false
                applyTrailDateRange(s, e)
            }
        )
    }

    // ---- 单张设置时间：拍摄 / 修改 分别一个对话框 ----
    editing?.let { (item, field) ->
        val currentShot = item.exifTime
        val currentModify = item.mediaModify
        TimeEditorDialog(
            title = if (field == TimePart.SHOT) "设置拍摄时间" else "设置修改时间",
            field = field,
            // 单张：「使用推算时间」「跟随拍摄时间」直接填具体值，能看见也能改；
            // 输入框默认填入当前照片文件里真实存在的拍摄时间 / 修改时间
            guessFill = item.guessTime?.format(FMT_FULL),
            followFill = (currentShot ?: item.guessTime)?.format(FMT_FULL),
            guessNote = if (field == TimePart.SHOT && item.writable && item.guessTime != null) {
                val where = when (item.guessSource) {
                    TimeSource.EXIF -> "照片的 EXIF 信息"
                    TimeSource.CONTAINER -> "视频头"
                    TimeSource.FILENAME -> "文件名 ${item.name.substringBeforeLast('.')}"
                    TimeSource.EPOCH -> "文件名时间戳 ${item.name.substringBeforeLast('.')}"
                    TimeSource.MTIME -> "文件时间"
                    else -> item.guessSource.label
                }
                "时间推算自$where"
            } else null,
            // 这个格式写不了 EXIF：只在真要去改拍摄时间时提示一次
            warning = if (field != TimePart.MODIFY && !item.writable) {
                "该文件格式无法修改拍摄时间"
            } else null,
            initialShot = currentShot?.format(FMT_FULL) ?: "",
            initialModify = currentModify?.format(FMT_FULL) ?: "",
            onDismiss = { editing = null },
            onConfirm = { shot, modify, followShot, useGuess, _ ->
                // 只改一项时绝不掺入另一项的自动推算值（避免改修改时间时误改 EXIF 拍摄时间）
                val nShot = if (field == TimePart.SHOT) shot else null
                val nModify = if (field == TimePart.MODIFY) modify else null
                val nFollow = field == TimePart.MODIFY && followShot
                val nGuess = field == TimePart.SHOT && useGuess
                editing = null
                if (nShot == null && nModify == null && !nFollow && !nGuess) {
                    toast("时间为空，未做修改")
                } else {
                    applyTimePlan(setOf(item.path), TimeResolver.planOf(nShot, nModify, nFollow, nGuess))
                }
            }
        )
    }

    // ---- 批量设置时间 ----
    if (batchEditing) {
        val scope = scopeItems()
        val count = scope.size
        // 「跟随拍摄时间」时，一张照片得有可跟随的拍摄时间（EXIF 优先，其次推断值）
        val anchors = scope.count { it.exifTime != null || it.guessTime != null }
        val minGuess = scope.mapNotNull { it.guessTime }.minOrNull()
        TimeEditorDialog(
            title = "批量设置时间（$count 项）",
            isBatch = true,
            subject = "",
            guessFill = minGuess?.format(FMT_FULL),
            hint = buildString {
                if (anchors < count) {
                    append("其中 ${count - anchors} 项没有任何拍摄时间可用，使用推算或跟随时将被跳过。")
                }
            },
            initialShot = "",
            initialModify = "",
            pullBridge = gallerySheetPullBridge,
            onDismiss = {
                gallerySheetPullBridge.reset()
                batchEditing = false
            },
            onConfirm = { shot, modify, followShot, useGuess, stepOneSecond ->
                batchEditing = false
                if (!followShot && !useGuess && shot == null && modify == null) {
                    toast("两个时间都未填写，没有可写入的内容")
                } else {
                    val scopeNow = scopeItems()
                    if (scopeNow.isEmpty()) {
                        toast("没有可应用的目标照片")
                    } else if (stepOneSecond && useGuess && scopeNow.none { it.guessTime != null }) {
                        toast("所选照片没有可用的推算时间")
                    } else {
                        val plans = TimeResolver.buildBatchPlans(
                            orderedItems = scopeNow,
                            shot = shot,
                            modify = modify,
                            followShot = followShot,
                            useGuess = useGuess,
                            stepOneSecond = stepOneSecond,
                            descendingOrder = sortKey.usesGridDirectionForBatchOrder() && newestFirst
                        )
                        applyTimePlans(plans)
                    }
                }
            }
        )
    }

    // ---- 批量重命名 ----
    if (renameOpen) {
        val scoped = scopeItems()
        val withTime = scoped.mapNotNull { p ->
            nameTimeOf(p)?.let { t -> p to t }
        }
        val dialogItems = withTime.map { (p, t) ->
            RenameSample(path = p.path, oldName = p.name, shotTime = t)
        }
        val subject = "${if (selectionMode) "已选" else "共"} ${dialogItems.size} 项"
        RenameDialog(
            subject = subject,
            template = renameTemplate,
            items = dialogItems,
            skipCount = scoped.size - withTime.size,
            allowReorder = dialogItems.size > 1,
            newestFirst = newestFirst,
            pullBridge = gallerySheetPullBridge,
            onTemplate = { renameTemplate = it },
            onDismiss = {
                gallerySheetPullBridge.reset()
                renameOpen = false
            },
            onConfirm = { tpl, orderedPaths -> runRename(tpl, orderedPaths) }
        )
    }

    if (renaming) ProgressDialog("正在重命名", progressDone, progressTotal)

    if (notifyingMedia) ProgressDialog("正在通知系统相册刷新", progressDone, progressTotal)

    if (applying && progressTotal > 0) ProgressDialog("正在写入", progressDone, progressTotal)

    if (simAnalyzing && simTotal > 0) {
        ProgressDialog(
            title = "正在分析照片相似特征",
            done = simDone,
            total = simTotal,
            onCancel = {
                simCancelledAlbumKey = currentAlbum?.key
                simJob?.cancel()
                simAnalyzing = false
            }
        )
    }

    outcome?.let { r ->
        // 全成功且无警告：一条 toast 收工；有失败或有警告才弹窗说清原因。
        if (r.fail == 0 && r.warnCount == 0) {
            LaunchedEffect(r) {
                outcome = null
                toast("已写入 ${r.ok} 项")
            }
        } else {
            val warned = r.results.filter { it.ok && it.warning != null }
            AppAlertDialog(
                onDismissRequest = { outcome = null },
                title = {
                    Text(if (r.fail == 0) "时间已写入" else "部分写入失败")
                },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            if (r.fail > 0) "已写入 ${r.ok} 项时间，${r.fail} 项失败"
                            else "已写入 ${r.ok} 项时间",
                            style = AppTnum.primary,
                            color = appColors.text2
                        )
                        if (warned.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${warned.size} 项只写入了一部分：",
                                style = AppTnum.secondary,
                                color = appColors.text3
                            )
                            warned.take(6).forEach {
                                Text(
                                    "· ${it.name}：${it.warning}",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.badgeWarnFg,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (warned.size > 6) {
                                Text(
                                    "· 另有 ${warned.size - 6} 项同类情况",
                                    style = AppTnum.secondary,
                                    color = appColors.badgeWarnFg,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        if (r.failedNames.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "写入失败：",
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = appColors.text3
                            )
                            r.failedNames.take(6).forEach {
                                Text(
                                    "· $it",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.danger,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    AppButton("知道了", onClick = { outcome = null }, fillWidth = true)
                }
            )
        }
    }

    // ---- 清空「本相册的位置」确认：推断 / 手动分开勾 ----
    clearAllPending?.let { all ->
        val inferred = remember(all) { all.filter { it.params.gpsIsInferred } }
        val manual = remember(all) { all.filter { it.params.gpsIsManual } }
        val chosen = buildList {
            if (clearPickInferred) addAll(inferred)
            if (clearPickManual) addAll(manual)
        }
        AppAlertDialog(
            onDismissRequest = { clearAllPending = null },
            title = { Text("清除本相册的位置？") },
            text = {
                Column {
                    Text(
                        "仅处理本应用写入的位置：无原生位置的照片将清空坐标，有原生位置但被手动覆盖的将从备份还原为原生位置。",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text2
                    )
                    Spacer(Modifier.height(10.dp))
                    ClearPickRow(
                        title = "推算选点",
                        detail = if (inferred.isEmpty()) "没有" else "${inferred.size} 张",
                        checked = clearPickInferred,
                        enabled = inferred.isNotEmpty(),
                        onChange = { clearPickInferred = it }
                    )
                    ClearPickRow(
                        title = "手动选点",
                        detail = if (manual.isEmpty()) "没有" else "${manual.size} 张",
                        checked = clearPickManual,
                        enabled = manual.isNotEmpty(),
                        onChange = { clearPickManual = it }
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = if (chosen.isEmpty()) "选择要清除的" else "清除 ${chosen.size} 张",
                    onClick = { runClearPositions(chosen) },
                    enabled = chosen.isNotEmpty(),
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { clearAllPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 清空位置确认 ----
    clearLocPending?.let { item ->
        AppAlertDialog(
            onDismissRequest = { clearLocPending = null },
            title = { Text("清除此照片的位置？") },
            text = {
                Column {
                    Text(
                        item.name,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = appColors.text3
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("将移除文件中的位置信息与来源标记。")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "当前位置来源：${item.params.gpsSourceLabel ?: "未知"}",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "清空",
                    onClick = { runClearLocation(item) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { clearLocPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 还原原生位置确认 ----
    restoreLocPending?.let { item ->
        AppAlertDialog(
            onDismissRequest = { restoreLocPending = null },
            title = { Text("还原此照片的位置？") },
            text = {
                Column {
                    Text(
                        item.name,
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = appColors.text3
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("将恢复备份中的原生位置信息与海拔；若照片仅修改过位置，将同时移除备份标记。")
                }
            },
            confirmButton = {
                AppButton(
                    text = "还原",
                    onClick = { runRestoreLocation(item) },
                    style = AppButtonStyle.Primary,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { restoreLocPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 删除确认 ----
    deletePending?.let { list ->
        val n = list.size
        var moveToTrash by remember(list) { mutableStateOf(true) }
        AppAlertDialog(
            onDismissRequest = { deletePending = null },
            title = { Text("删除 $n 项？") },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(AppRadius.icon))
                            .clickable { moveToTrash = !moveToTrash }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(30.dp), contentAlignment = Alignment.CenterStart) {
                            SelectionBadge(selected = moveToTrash)
                        }
                        Text(
                            "移动到回收站",
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            color = appColors.text1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (moveToTrash) {
                            "开启后照片将先移至「设置 → 回收站」，需要时可随时恢复；取消勾选则直接从设备永久删除。"
                        } else {
                            "当前未勾选「移动到回收站」，确认后将直接从存储设备永久删除且无法恢复。"
                        },
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = if (moveToTrash) appColors.text3 else appColors.danger
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = if (moveToTrash) "删除" else "彻底删除",
                    onClick = { doDelete(list, moveToTrash) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { deletePending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 首页长按删除相册的二次确认 ----
    albumDeletePending?.let { album ->
        AppAlertDialog(
            onDismissRequest = { albumDeletePending = null },
            title = {
                Text("删除相册「${album.name}」？")
            },
            text = {
                Text(
                    if (album.photoCount > 0) {
                        "将把该相册内的 ${album.photoCount} 项照片/视频移至回收站，需要时可在「设置 → 回收站」中整相册或逐项恢复。"
                    } else {
                        "将移除空相册「${album.name}」。"
                    }
                )
            },
            confirmButton = {
                AppButton(
                    text = if (album.photoCount > 0) "移至回收站" else "删除",
                    onClick = { deleteAlbum(album) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { albumDeletePending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 回收站里彻底删除的确认 ----
    purgePending?.let { list ->
        AppAlertDialog(
            onDismissRequest = { purgePending = null },
            title = {
                Text(if (list.size == 1) "彻底删除这 1 项？" else "彻底删除 ${list.size} 项？")
            },
            text = { Text("删除后无法找回") },
            confirmButton = {
                AppButton(
                    text = "删除",
                    onClick = { runTrashAction(TrashBin.Action.PURGE, list) },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { purgePending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        message = null
        toast(m)
    }

    // 结构化诊断信息弹窗：分组卡片 + 对齐键值行，减少长文本换行
    diagReport?.let { rep ->
        DiagnoseReportDialog(
            report = rep,
            onCopy = {
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                    as? android.content.ClipboardManager
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("诊断信息", rep.copyText))
                diagReport = null
                message = "已复制完整诊断信息"
            },
            onDismiss = { diagReport = null }
        )
    }

    // 崩溃日志等纯文本弹窗
    diagText?.let { t ->
        AppAlertDialog(
            onDismissRequest = { diagText = null },
            title = { Text("诊断信息") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SelectionContainer {
                        Text(
                            t,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontFamily = FontFamily.Monospace,
                            color = appColors.text2
                        )
                    }
                }
            },
            confirmButton = {
                AppButton(
                    text = "复制",
                    onClick = {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as? android.content.ClipboardManager
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("诊断", t))
                        diagText = null
                        message = "已复制"
                    },
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "关闭",
                    onClick = { diagText = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    // ---- 方案 B 按需完整文件权限引导抽屉（复用 AppBottomSheet 统一底部按钮间距，重点词主色加粗） ----
    fullAccessPromptAction?.let {
        val appName = stringResource(R.string.app_name)
        AppBottomSheet(
            onDismissRequest = {
                fullAccessPromptAction = null
                pendingFullAccessAction = null
            },
            title = "需要完整文件访问权限",
            bottomButtons = {
                AppButton(
                    text = "暂不",
                    style = AppButtonStyle.Secondary,
                    fillWidth = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        fullAccessPromptAction = null
                        pendingFullAccessAction = null
                    }
                )
                AppButton(
                    text = "前往开启",
                    style = AppButtonStyle.Primary,
                    fillWidth = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onRequestFullAccessCallback?.invoke()
                    }
                )
            }
        ) {
            Text(
                text = buildAnnotatedString {
                    append("修改或整理本地文件，需在系统设置中为${appName}开启 “")
                    withStyle(SpanStyle(color = appColors.primary, fontWeight = FontWeight.Bold)) {
                        append("允许管理所有文件")
                    }
                    append("” 权限。")
                },
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                color = appColors.text1
            )
        }
    }

    // ---- GitHub Releases 应用更新抽屉（拉起系统浏览器下载，无需额外安装权限） ----
    var confirmOpenReleasePage by remember { mutableStateOf<com.chocay.lumigallery.update.AppUpdater.ReleaseInfo?>(null) }
    updateAvailable?.let { release ->
        val sizeText = com.chocay.lumigallery.update.AppUpdater.formatSize(release.apkSizeBytes)
        val fileSummary = listOfNotNull(
            release.apkName?.takeIf { it.isNotBlank() },
            sizeText.takeIf { it.isNotBlank() }
        ).joinToString("  ")
        val showReleaseTitle = release.releaseTitle.isNotBlank() &&
            !release.releaseTitle.equals(release.tagName, ignoreCase = true) &&
            !release.releaseTitle.equals(release.versionName, ignoreCase = true)
        val formattedNotes = com.chocay.lumigallery.update.AppUpdater.formatReleaseNotes(release.body)
            .ifBlank { "点击下方按钮将调用系统浏览器下载最新安装包。" }

        AppBottomSheet(
            onDismissRequest = { updateAvailable = null },
            title = "发现新版本",
            bottomButtons = {
                AppButton(
                    text = "忽略此版",
                    style = AppButtonStyle.Secondary,
                    fillWidth = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        com.chocay.lumigallery.update.AppUpdater.ignoreVersion(ctx, release.tagName)
                        updateAvailable = null
                    }
                )
                AppButton(
                    text = if (release.apkUrl != null) "前往下载" else "前往发布页",
                    style = AppButtonStyle.Primary,
                    fillWidth = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val opened = com.chocay.lumigallery.update.AppUpdater.openInBrowser(ctx, release)
                        updateAvailable = null
                        if (!opened) {
                            message = "无法打开系统浏览器，请手动访问 GitHub Releases"
                        }
                    }
                )
            }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = appColors.surfaceCard
                        ) {
                            Text(
                                text = "v${com.chocay.lumigallery.BuildConfig.VERSION_NAME}",
                                style = AppTnum.secondary,
                                color = appColors.text2,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "→",
                            fontSize = AppText.Secondary,
                            color = appColors.text3
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = appColors.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = release.tagName,
                                style = AppTnum.secondary.copy(fontWeight = FontWeight.Medium),
                                color = appColors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (fileSummary.isNotEmpty()) {
                        Text(
                            text = fileSummary,
                            style = AppTnum.micro,
                            color = appColors.text3
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(AppRadius.card),
                    color = appColors.surfaceCard,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showReleaseTitle) {
                                Text(
                                    text = release.releaseTitle,
                                    fontSize = AppText.Primary,
                                    lineHeight = AppText.PrimaryLine,
                                    fontWeight = FontWeight.Medium,
                                    color = appColors.text1,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "发布页 ›",
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                color = appColors.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { confirmOpenReleasePage = release }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = formattedNotes,
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                color = appColors.text2
                            )
                        }
                    }
                }
            }
        }
    }

    confirmOpenReleasePage?.let { targetRelease ->
        AppAlertDialog(
            onDismissRequest = { confirmOpenReleasePage = null },
            title = { Text("前往发布页") },
            text = {
                Text("将使用系统浏览器打开 ${targetRelease.tagName} 的 GitHub Release 页面。")
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    style = AppButtonStyle.Secondary,
                    fillWidth = true,
                    onClick = { confirmOpenReleasePage = null }
                )
            },
            confirmButton = {
                AppButton(
                    text = "打开",
                    style = AppButtonStyle.Primary,
                    fillWidth = true,
                    onClick = {
                        confirmOpenReleasePage = null
                        val opened = com.chocay.lumigallery.update.AppUpdater.openInBrowser(
                            ctx,
                            targetRelease,
                            preferPage = true
                        )
                        if (!opened) {
                            message = "无法打开系统浏览器，请手动访问 GitHub Releases"
                        }
                    }
                )
            }
        )
    }
}

/** 移动分段控制圆角矢量图标（圆角文件夹 + 向右移出圆头箭头） */
@Composable
private fun MoveTransferVectorIcon(
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = (size.minDimension * 0.082f).coerceAtLeast(1.5.dp.toPx())
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = sw,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        val folderPath = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.56f, h * 0.80f)
            lineTo(w * 0.24f, h * 0.80f)
            quadraticTo(w * 0.14f, h * 0.80f, w * 0.14f, h * 0.70f)
            lineTo(w * 0.14f, h * 0.30f)
            quadraticTo(w * 0.14f, h * 0.20f, w * 0.24f, h * 0.20f)
            lineTo(w * 0.36f, h * 0.20f)
            quadraticTo(w * 0.42f, h * 0.20f, w * 0.46f, h * 0.26f)
            lineTo(w * 0.49f, h * 0.30f)
            lineTo(w * 0.64f, h * 0.30f)
            quadraticTo(w * 0.72f, h * 0.30f, w * 0.72f, h * 0.38f)
        }
        drawPath(folderPath, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = androidx.compose.ui.geometry.Offset(w * 0.44f, h * 0.56f),
            end = androidx.compose.ui.geometry.Offset(w * 0.86f, h * 0.56f),
            strokeWidth = sw,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        val arrowHead = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.72f, h * 0.42f)
            lineTo(w * 0.86f, h * 0.56f)
            lineTo(w * 0.72f, h * 0.70f)
        }
        drawPath(arrowHead, color = tint, style = stroke)
    }
}
