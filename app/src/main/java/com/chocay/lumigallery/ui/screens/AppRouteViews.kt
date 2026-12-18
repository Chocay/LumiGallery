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
import com.chocay.lumigallery.ui.components.TimeEditorDialog
import com.chocay.lumigallery.ui.components.TimePart
import com.chocay.lumigallery.ui.components.buildFastScrollYearAnchors
import com.chocay.lumigallery.ui.components.rememberPhotoFastScrollBubbleProvider
import com.chocay.lumigallery.ui.location.GpsConfigScreen
import com.chocay.lumigallery.ui.location.GpsDots
import com.chocay.lumigallery.ui.location.GpsPreviewScreen
import com.chocay.lumigallery.ui.screens.dedup.DedupScreen
import com.chocay.lumigallery.ui.location.GpsScope
import com.chocay.lumigallery.ui.location.GpsSheet
import com.chocay.lumigallery.ui.location.GpsSummary
import com.chocay.lumigallery.ui.location.MapCameraMemo
import com.chocay.lumigallery.ui.location.MapDot
import com.chocay.lumigallery.ui.location.MapPin
import com.chocay.lumigallery.ui.location.MapStage
import com.chocay.lumigallery.ui.location.PickState
import com.chocay.lumigallery.ui.location.TrailMapScreen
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

@Composable
internal fun AppScreenState.AppRouteViews(
    route: String,
    hasAccess: Boolean,
    onRequestAccess: () -> Unit
) {
    val appColors = AppColor.colors
    val evidence = gpsEvidence
    when (route) {

                    AppRoute.MAP_PIN -> {
                        val curPin = mapPin
                        MapStage(
                            pin = curPin,
                            onClose = { back() },
                            onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                            newestFirst = newestFirst,
                            nearbyMaxTotal = pinNearbyMaxTotal,
                            onNearbyMaxChange = { nextX -> updateSharedPinNearbyMax(nextX) }
                        )
                    }

                    AppRoute.MAP_DOTS -> {
                        // 落点预览：关掉就回补全面板 —— 它是从那儿按进来的，返回栈自己记得。
                        // 这里**不清 gpsDots**：清了之后退出动画里这一页会变成空白
                        // （MapStage 拿不到落点就只剩一张空地图）。下次点进来 openGpsDots() 会重算。
                        MapStage(
                            pin = null,
                            onClose = { back() },
                            dots = gpsDots
                        )
                    }

                    AppRoute.TRAIL -> {
                        val t = trailTrack ?: remember(trailSourceTitle) {
                            TrailTrack.Track(
                                title = trailSourceTitle,
                                photos = emptyList(),
                                legs = emptyList(),
                                stops = emptyList()
                            )
                        }
                        val unlocated = remember(trailSourcePhotos) {
                            trailSourcePhotos.count { p ->
                                val lat = p.params.lat
                                val lon = p.params.lon
                                lat == null || lon == null || !GeoPoint(lat, lon).isValid
                            }
                        }
                        TrailMapScreen(
                            track = t,
                            sourcePhotos = trailSourcePhotos,
                            unlocatedCount = unlocated,
                            dateRangeText = trailDateRangeDisplay(),
                            newestFirst = newestFirst,
                            settleMs = NAV_MS.toLong(),
                            overlayMs = NAV_MS.toLong(),
                            onClose = {
                                MapCameraMemo.clear()
                                back()
                            },
                            onOpenPhoto = { keys, idx ->
                                if (keys.isNotEmpty()) {
                                    viewerPaths = keys
                                    viewerIndex = idx.coerceIn(0, keys.lastIndex)
                                    go(AppRoute.VIEWER)
                                }
                            },
                            onTimeRange = {
                                if (trailMinDate != null && trailMaxDate != null) {
                                    trailTimeRangeOpen = true
                                } else {
                                    toast("当前足迹没有拍摄时间")
                                }
                            },
                            onExportGpx = { exportTrail(trailSourcePhotos, t.title) },
                            onFixMissingGps = if (currentAlbum != null && unlocated > 0) {
                                {
                                    MapCameraMemo.clear()
                                    back()
                                    openGpsSheet()
                                }
                            } else null,
                            onToast = { toast(it) }
                        )
                    }

                    AppRoute.PICK -> {
                        // 「位置选点」：显示推断依据 + 点地图 / 拖针改位置。
                        // 关掉回上一页（详情页或逐条预览），点「确认」才写文件。
                        //
                        // 目标状态**不能**在返回那一刻清：离场动画期间这一页还在组合里，
                        // 一清它就走到下面的"空壳"分支，用户看到的就是"选点页内容瞬间消失"。
                        // 改成这一页真正离开组合、且栈里已经没有 PICK 时再清
                        // （被地图里的详情页压住时不能清，否则回来会变成空壳自动弹出）。
                        DisposableEffect(Unit) {
                            onDispose { syncPickSessionWithBackStack() }
                        }
                        if (backStack.count { it == AppRoute.PICK } <= pickSessionStack.size) {
                            syncPickSessionWithBackStack()
                        }
                        val target = positionTarget
                        val batch = positionBatch
                        if (batch != null) {
                            // 批量模式：汇总并去重所选各张照片参考的定位照片，辅助用户判断共同地点
                            val batchTimeText = batch.firstNotNullOfOrNull { it.displayTime }
                                ?.format(PICK_TIME_FMT)
                                ?.let { "$it · 共 ${batch.size} 张" }
                                ?: "已选 ${batch.size} 张 · 同一地点"
                            MapStage(
                                pin = null,
                                onClose = { if (backStack.last() == AppRoute.PICK) back() },
                                evidence = evidence,
                                onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                                newestFirst = newestFirst,
                                nearbyMaxTotal = gpsParams.nearbyContextMaxTotal,
                                onNearbyMaxChange = { nextX ->
                                    val nextParams = gpsParams.copy(nearbyContextMaxTotal = nextX)
                                    gpsParams = nextParams
                                    val plan = gpsPlan ?: buildGpsPlan(nextParams)
                                    gpsEvidence = GpsEvidence.forBatch(
                                        targetKeys = batch.map { it.path },
                                        name = "已选 ${batch.size} 张",
                                        samples = gpsSamples(),
                                        plan = plan,
                                        params = nextParams,
                                        timeText = batchTimeText
                                    )
                                },
                                picking = PickState(
                                    name = "已选 ${batch.size} 张",
                                    timeText = batchTimeText,
                                    photoPath = null,
                                    current = positionDraft,
                                    auto = positionAuto,
                                    hint = positionHint,
                                    onPoint = { positionDraft = it },
                                    onReset = { positionDraft = positionAuto },
                                    onConfirm = {
                                        val g = positionDraft
                                        if (g == null) {
                                            toast("还没选位置")
                                        } else {
                                            // 先出栈：离场那一帧还要显示这张地图
                                            if (backStack.last() == AppRoute.PICK) back()
                                            writeBatchLocation(batch, g)
                                        }
                                    }
                                )
                            )
                        } else if (target == null) {
                            // 「确认 / 关闭」都是先清目标再出栈。可栈里可能还压着**另一层** PICK：
                            // 地图里点参考缩略图 → 详情页 → 再「设置位置」会再压一层，
                            // 返回时就会落到这个没有目标的空壳上。以前这里什么都不画 —— 白屏卡住。
                            // 自动出栈，把空壳一路排掉。
                            // 加一层栈顶判断：退出动画期间这一页还在组合里，若此刻再调 back()
                            // 会把它下面那一页也退掉。
                            LaunchedEffect(Unit) { if (backStack.last() == AppRoute.PICK) back() }
                        } else MapStage(
                            pin = null,
                            onClose = {
                                // 只出栈；状态清理由上面的 DisposableEffect 负责
                                // （镜头记忆一并丢掉，下次进来重新 fit 到这张的位置）
                                if (backStack.last() == AppRoute.PICK) back()
                            },
                            evidence = evidence,
                            onOpenPhoto = { key -> openPhotoFromEvidence(key) },
                            newestFirst = newestFirst,
                            nearbyMaxTotal = when {
                                positionModifying -> pinNearbyMaxTotal
                                evidence != null -> gpsParams.nearbyContextMaxTotal
                                else -> null
                            },
                            onNearbyMaxChange = when {
                                positionModifying -> { nextX -> updateSharedPinNearbyMax(nextX) }
                                evidence != null -> { nextX ->
                                    val nextParams = gpsParams.copy(nearbyContextMaxTotal = nextX)
                                    gpsParams = nextParams
                                    val plan = gpsPlan ?: buildGpsPlan(nextParams)
                                    gpsEvidence = GpsEvidence.of(
                                        targetKey = target.path,
                                        name = target.name,
                                        samples = gpsSamples(),
                                        plan = plan,
                                        params = nextParams,
                                        writeLow = false,
                                        override = positionDraft
                                    )
                                }
                                else -> null
                            },
                            picking = PickState(
                                name = target.name,
                                timeText = target.displayTime?.format(PICK_TIME_FMT) ?: "无时间",
                                title = if (positionModifying) "修改位置" else "添加位置",
                                photoPath = target.path,
                                current = positionDraft,
                                auto = positionAuto,
                                hint = positionHint,
                                isModify = positionModifying,
                                nearby = if (positionModifying) positionNearby else emptyList(),
                                onPoint = { geo ->
                                    // 仅更新本次选点页面内的临时草稿位置；
                                    // 必须等点击「确认」写入后才影响全局参考，未确认直接返回不污染其他照片。
                                    positionDraft = geo
                                },
                                onReset = {
                                    // 修改位置时重置回该照片当前位置；添加位置时回到参考图算出来的位置
                                    val existing = target.params.lat?.let { la ->
                                        target.params.lon?.let { lo -> GeoPoint(la, lo) }
                                    }?.takeIf { it.isValid }
                                    positionDraft = if (positionModifying) (existing ?: positionAlgo) else positionAlgo
                                    gpsOverrides.remove(target.path)
                                },
                                onConfirm = {
                                    val g = positionDraft
                                    if (g == null) {
                                        toast("还没选位置")
                                    } else {
                                        // 来源按「用户动没动指针」定，不按「从哪一页写的」定：
                                        // 没动过就是算法的推断值 → 写 INFERRED_*；动过才算手动选点。
                                        val fix = (gpsPlan ?: buildGpsPlan(gpsParams)).byKey[target.path]
                                        val existing = target.params.lat?.let { la ->
                                            target.params.lon?.let { lo -> GeoPoint(la, lo) }
                                        }
                                        // 只要未手动移动过默认推算针，均保留算法推算来源标记（包含低置信）
                                        val inferred = fix?.takeIf { it.source.isInferred }
                                        val marker = when {
                                            // 原样确认一个已经存在的坐标：没变化，别把原图坐标改标成手动
                                            existing != null && g == existing -> null
                                            // 指针没动，用的就是高置信算法的落点
                                            !positionModifying && inferred != null && positionAlgo != null && g == positionAlgo ->
                                                inferred.source.tag +
                                                    (inferred.accuracyMeters?.let { ";ACC=" + it.roundToInt() } ?: "")
                                            else -> "MANUAL_PICK"
                                        }
                                        // 同样只出栈：离场那一帧还要显示这张地图
                                        if (backStack.last() == AppRoute.PICK) back()
                                        if (marker == null) toast("位置没有变化")
                                        else writeLocation(target, g, marker)
                                    }
                                }
                            )
                        )
                    }

                    AppRoute.PREVIEW -> {
                        val previewPlan = gpsPlan
                        if (previewPlan == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    "正在计算…",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.text3
                                )
                            }
                        } else GpsPreviewScreen(
                            plan = previewPlan,
                            items = ordered,
                            filters = previewFilters,
                            onFilters = { next ->
                                if (next != previewFilters) {
                                    previewReturnAnchor = null
                                    previewFilters = next
                                    scope.launch { previewListState.scrollToItem(0) }
                                }
                            },
                            sort = previewSort,
                            sortDesc = previewSortDesc,
                            onSort = { s, desc ->
                                if (s != previewSort || desc != previewSortDesc) {
                                    previewReturnAnchor = null
                                    previewSort = s
                                    previewSortDesc = desc
                                    scope.launch { previewListState.scrollToItem(0) }
                                }
                            },
                            isActive = currentRoute == AppRoute.PREVIEW,
                            busy = gpsWorking,
                            returnAnchor = previewReturnAnchor,
                            onCaptureAnchor = { previewReturnAnchor = it },
                            onConsumeAnchor = { previewReturnAnchor = null },
                            listState = previewListState,
                            onClose = {
                                previewReturnAnchor = null
                                back()
                            },
                            onOpen = { list, item ->
                                // list 是**当前分组**里看得见的那些，不是整个相册：
                                // 从「会写入」点进去，左右滑动就只在这批里翻。
                                // 详情页压在预览页上面，返回时预览页与分组都还在。
                                val idx = list.indexOfFirst { it.path == item.path }
                                if (idx >= 0) {
                                    viewerPaths = list.map { it.path }
                                    viewerIndex = idx
                                    go(AppRoute.VIEWER)
                                }
                            },
                            // 逐张核对：地图再压一层，关掉回到预览页
                            onEvidence = { item -> openPickPosition(item) },
                            // 多选后「设为相同地点」或「设为各自对应」
                            onSetSameLocation = { list ->
                                requireFullFileAccess("批量修改位置") { openBatchPick(list) }
                            },
                            onSetEachLocation = { list ->
                                requireFullFileAccess("批量补全位置") { writeEachOwnLocation(list) }
                            }
                        )
                    }

                    AppRoute.VIEWER -> {
                        // 详情页自己去翻的那一页。返回只做一件事：出栈 ——
                        // 从网格进来就回网格，从逐条预览进来就回预览，从位置选点进来就回地图。
                        //
                        // 浏览状态（viewerIndex / viewerPaths）**不能在返回时就清**：
                        // 离场动画期间这一页还在组合里、要完整地滑出去，
                        // 一清它就会变成空壳（用户看到的就是"详情页内容全没了"）。
                        // 改成等这一页真正离开组合、且栈里已经没有 VIEWER 时再清。
                        DisposableEffect(Unit) {
                            onDispose {
                                if (AppRoute.VIEWER !in backStack) {
                                    viewerIndex = null
                                    viewerPaths = null
                                }
                            }
                        }
                        val index = viewerIndex
                        if (index == null || viewerItems.isEmpty()) {
                            // 照片被删、相册重扫、或者浏览集合里的那张已经不在列表里：这里会是空的。
                            // 以前留一块白屏且只能靠返回键，现在直接把这一层弹掉。
                            // 同样判断栈顶：真在"当前页"的空壳才退；退出动画里的残影不能再退一次。
                            LaunchedEffect(Unit) {
                                if (backStack.last() == AppRoute.VIEWER) {
                                    viewerIndex = null
                                    viewerPaths = null
                                    back()
                                }
                            }
                        } else PhotoViewer(
                            items = viewerItems,
                            initialIndex = index,
                            onClose = {
                                // 退出动画期间这一页仍在组合里，它的返回键回调还可能被按到：
                                // 栈顶已经不是它了就忽略，否则一次返回会退掉两层。
                                // 注意**只出栈、不清状态** —— 清了离场那一帧就空了（见上面的 DisposableEffect）
                                if (backStack.last() == AppRoute.VIEWER) back()
                            },
                            onEditTime = { item, field ->
                                requireFullFileAccess("修改照片时间") { editing = item to field }
                            },
                            onDelete = { item ->
                                requireFullFileAccess("删除照片") { deletePending = listOf(item) }
                            },
                            onDiagnose = { item ->
                                scope.launch {
                                    diagReport = withContext(Dispatchers.IO) { Diagnose.report(ctx, item) }
                                }
                            },
                            // 左滑翻页后把当前页回写：被地图压住再回来时 PhotoViewer 会重建，
                            // 不然 initialIndex 还是最初点进来的那一张
                            onPageChanged = { page ->
                                viewerIndex = page
                                if (AppRoute.PREVIEW in backStack && AppRoute.PICK !in backStack) {
                                    viewerItems.getOrNull(page)?.path?.let { p ->
                                        previewReturnAnchor = previewReturnAnchor?.let { cur ->
                                            if (p in cur.entryPaths) cur.copy(focusPath = p) else cur
                                        }
                                    }
                                }
                            },
                            onShowMap = { item -> openMap(item) },
                            onSetLocation = { item ->
                                requireFullFileAccess("补全照片位置") { openPickPosition(item) }
                            },
                            onModifyLocation = { item ->
                                requireFullFileAccess("修改照片位置") { openPickPosition(item, modifyLocation = true) }
                            },
                            onClearLocation = { item ->
                                requireFullFileAccess("清空照片位置") { clearLocPending = item }
                            },
                            onRestoreLocation = { item ->
                                requireFullFileAccess("还原照片位置") { restoreLocPending = item }
                            },
                            onRestoreBackup = { item ->
                                requireFullFileAccess("恢复时间备份") { restoreBackup(item) }
                            },
                            backupEpoch = backupEpoch,
                            refreshEpoch = viewerRefreshEpoch,
                            onRefreshItem = { item -> refreshViewedPhoto(item) },
                            onMoveToAlbum = { item ->
                                requireFullFileAccess("移动照片到相册") {
                                    transferPending = listOf(item) to MediaTransfer.Mode.MOVE
                                }
                            },
                            onCopyToAlbum = { item ->
                                transferPending = listOf(item) to MediaTransfer.Mode.COPY
                            },
                            onFindSimilar = { item -> findSimilarTo(item, popViewer = true) },
                            isSaveAsForItem = { item -> isSaveAs(item) },
                            onSavedAsCreated = { sourcePath, newItem, notice ->
                                registerSavedAsItem(sourcePath, newItem, switchViewer = true)
                                backupEpoch++
                                refreshGpsPlan()
                                saveCache()
                                toast(notice)
                            },
                            onMessage = { message = it },
                            applying = applying || transferring || deleting
                        )
                    }

                    AppRoute.GPS -> {
                        // 全屏页而不是底部抽屉：抽屉从子界面（逐条预览 / 地图 / 文件选择器）返回时
                        // 会重新进入组合，先播收起动画再播弹出动画 —— 看起来就是「消失又弹出」。
                        // 换成普通页面，返回时它一直在，不存在重新进场。
                        val plan = gpsPlan
                        if (plan == null) {
                            PanelScaffold(title = "推算位置", onBack = { back() }) {
                                Text(
                                    "正在计算…",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    color = appColors.text3,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        } else {
                            // 统计只看当前列表：按钮上写多少张，就真改多少张
                            val visibleFixes = ordered.mapNotNull { plan.byKey[it.path] }
                            val summary = GpsSummary.of(visibleFixes)
                            val sampleBase = if (gpsScope == GpsScope.ALL) photos else albumPhotos
                            val dotCount = remember(plan, ordered) {
                                val entries = ordered.mapNotNull { item ->
                                    val fix = plan.byKey[item.path] ?: return@mapNotNull null
                                    if (fix.source == GpsCluster.Source.ORIGINAL) return@mapNotNull null
                                    GpsDots.Entry(fix, item.exifTime)
                                }
                                GpsDots.of(entries).size
                            }
                            GpsPanelScreen(
                                plan = plan,
                                summary = summary,
                                params = gpsParams,
                                onConfig = { go(AppRoute.GPS_CONFIG) },
                                photoCount = sampleBase.count { !it.isVideo },
                                hasGpsCount = sampleBase.count { !it.isVideo && it.params.hasGps },
                                videoCount = sampleBase.count { it.isVideo },
                                scope = gpsScope,
                                albumCount = albumPhotos.count { !it.isVideo },
                                allCount = photos.count { !it.isVideo },
                                onScope = { s ->
                                    setGpsScope(s)
                                    // 「全部相册」还没加载过：先把没读过的相册读进来，
                                    // 否则两档拿到的是同一批照片，切了等于没切
                                    if (s == GpsScope.ALL && !loadedAll && !loadingAlbum) syncAlbums(albums, markAllLoaded = true)
                                },
                                working = gpsWorking,
                                onPreview = { go(AppRoute.PREVIEW) },
                                onDots = { openGpsDots() },
                                dotCount = dotCount,
                                scroll = gpsScroll,
                                onBack = { if (!gpsWorking) back() }
                            )
                        }
                    }

                    AppRoute.GPS_CONFIG -> {
                        PanelScaffold(
                            title = "推算参数",
                            actions = {
                                AppTopBarTextAction(
                                    text = "恢复默认",
                                    enabled = gpsParams != GpsCluster.Params(),
                                    onClick = { updateGpsParams(GpsCluster.Params()) }
                                )
                            },
                            onBack = { back() }
                        ) {
                            GpsConfigScreen(
                                params = gpsParams,
                                onParams = { updateGpsParams(it) },
                                scroll = gpsConfigScroll
                            )
                        }
                    }

                    AppRoute.TRASH -> {
                        // 回收站压在设置页上面（从设置进来），返回自动回设置
                        TrashScreen(
                            entries = trashEntries,
                            loading = trashLoading,
                            working = trashWorking,
                            state = trashGridState,
                            onBack = { back() },
                            onRestore = { list -> runTrashAction(TrashBin.Action.RESTORE, list) },
                            // 彻底删除不可恢复：先记下来弹确认框，确认后才真删
                            onPurge = { list -> purgePending = list },
                            // 清空 = 删掉回收站里所有东西，同样走确认
                            onEmpty = { purgePending = trashEntries }
                        )
                    }

                    AppRoute.SETTINGS -> {
                        SettingsScreen(
                            hasAccess = hasAccess,
                            onRequestAccess = onRequestAccess,
                            exportingSamples = exportingSamples,
                            onExportSamples = { exportFieldsDialogOpen = true },
                            onShowCrash = {
                                // 设置页留着，诊断弹窗浮在上面 —— 关掉弹窗还在设置页
                                diagText = CrashLog.read(ctx) ?: "暂无崩溃记录"
                            },
                            onOpenTrash = { openTrash() },
                            hiddenAlbumCount = hiddenAlbums.count { p -> albums.any { it.path == p } },
                            onOpenHiddenAlbums = { go(AppRoute.HIDDEN_ALBUMS) },
                            onOpenAbout = { go(AppRoute.ABOUT) },
                            checkingUpdate = checkingUpdate,
                            onCheckUpdate = { checkForUpdate(manual = true) },
                            scroll = settingsScroll,
                            onBack = { back() }
                        )
                    }

                    AppRoute.HIDDEN_ALBUMS -> {
                        HiddenAlbumsScreen(
                            albums = albums,
                            hiddenAlbums = hiddenAlbums,
                            onToggleHidden = { albumPath, hide ->
                                hiddenAlbums = AlbumStore.toggleHiddenAlbum(ctx, albumPath, hide)
                            },
                            onRestoreAll = {
                                AlbumStore.setHiddenAlbums(ctx, emptySet())
                                hiddenAlbums = emptySet()
                                toast("已恢复全部相册显示")
                            },
                            onBack = { back() }
                        )
                    }

                    AppRoute.DEDUP -> {
                        DedupScreen(
                            albumName = currentAlbum?.name ?: "相册",
                            photos = albumPhotos,
                            sensitivity = dedupSensitivity,
                            selectedPaths = dedupSelectedPaths,
                            listState = dedupListState,
                            onSensitivityChange = { dedupSensitivity = it },
                            onSelectedPathsChange = { dedupSelectedPaths = it },
                            onOpenPhoto = { groupItems, idx ->
                                viewerPaths = groupItems.map { it.path }
                                viewerIndex = idx
                                go(AppRoute.VIEWER)
                            },
                            onDelete = { items ->
                                if (items.isNotEmpty()) {
                                    requireFullFileAccess("清理相似照片") { deletePending = items }
                                }
                            },
                            onBack = { back() }
                        )
                    }

                    AppRoute.ABOUT -> {
                        AboutScreen(
                            scroll = aboutScroll,
                            checkingUpdate = checkingUpdate,
                            onCheckUpdate = { checkForUpdate(manual = true) },
                            onBack = { back() }
                        )
                    }
    }
}
