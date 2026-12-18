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
import com.chocay.lumigallery.ui.components.BindBackdropGridScroll
import com.chocay.lumigallery.ui.components.FAST_SCROLL_DATE_FMT
import com.chocay.lumigallery.ui.components.FastScrollBubbleInfo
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    hasAccess: Boolean,
    hasFullFileAccess: Boolean = hasAccess,
    onRequestAccess: () -> Unit,
    onRequestFullAccess: () -> Unit = onRequestAccess
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val state = remember { AppScreenState(ctx, scope, mainHandler) }
    val navBottomNow = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    state.navBottom = navBottomNow
    val selectedSet = remember(state.selectionState) {
        SelectedPaths(state.selectionState.paths, showOrderNumbers = !state.selectionState.bySelectAll)
    }
    with(state) {
        state.hasAccess = hasAccess
        state.hasFullFileAccess = hasFullFileAccess
        state.onRequestFullAccessCallback = onRequestFullAccess
        LaunchedEffect(hasFullFileAccess) {
            if (hasFullFileAccess && fullAccessPromptAction != null) {
                fullAccessPromptAction = null
                val pending = pendingFullAccessAction
                pendingFullAccessAction = null
                pending?.invoke()
            }
        }
        coverPickerAlbum?.let { lastCoverPickerAlbum = it }
        currentAlbum?.let { albumMemo[it.key] = it }
        BackHandler(enabled = backStack.size > 1) { back() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.chocay.lumigallery.location.GeoCoder.warmUp(ctx)
        }
        if (com.chocay.lumigallery.update.AppUpdater.shouldAutoCheck(ctx)) {
            delay(2_500)
            checkForUpdate(manual = false)
        }
    }
    LaunchedEffect(indexing) { if (!indexing) pullIndex = false }
    LaunchedEffect(loadingAlbum, currentAlbum?.path) {
        if (!loadingAlbum) pullAlbum = false
    }
    var loadedAll by remember { mutableStateOf(false) }
    /** 轻量重扫相册目录（只为了首页的封面/张数）在跑，别和 startIndex 抢着写 albums */
    var albumScanBusy by remember { mutableStateOf(false) }
    var refreshAlbumConfirmOpen by remember { mutableStateOf(false) }

    /**
     * 所有**已加载**相册的照片都放这一个列表里。
     * 换相册不清空 —— 这样在 A 相册设过的方案、勾选状态，切到 B 再回来还在。
     */
    LaunchedEffect(currentRoute) {
        val inGpsFlow = currentRoute == AppRoute.GPS ||
            currentRoute == AppRoute.GPS_CONFIG ||
            currentRoute == AppRoute.PREVIEW
        if (inGpsFlow && gpsPlan == null) {
            gpsPlanJob?.cancel()
            gpsPlan = buildGpsPlan(gpsParams)
        }
    }

    LaunchedEffect(photos.size, loadedAll, currentRoute) {
        val inGpsFlow = currentRoute == AppRoute.GPS ||
            currentRoute == AppRoute.GPS_CONFIG ||
            currentRoute == AppRoute.PREVIEW
        if (inGpsFlow && gpsPlan != null && gpsScope == GpsScope.ALL && !gpsWorking) {
            recomputeGpsPlanAsync(gpsParams, debounceMs = 120L)
        }
    }
        val curAlbum = album
        gridState = remember(curAlbum?.key) {
            if (curAlbum == null) LazyGridState()
            else albumGridStates.getOrPut(curAlbum.key) { LazyGridState() }
        }
        val keywordKeys = remember(keyword) { Keyword.parse(keyword) }
        val groupMode = if (sortKey.byMonth && similarityAnchorPath == null) groupModeOf(columns) else GroupMode.NONE
        val order = rememberOrder(
            albumPhotos,
            keywordKeys,
            filters,
            sortKey,
            newestFirst,
            groupMode,
            similarityAnchorPath,
            albumKey = album?.key.orEmpty(),
            simRankEpoch = simRankEpoch,
            simMemo = simRankMemo
        )
        keywordBase = order.keywordBase
        ordered = order.ordered
        groups = order.groups
    LaunchedEffect(filters, sortKey, newestFirst, album?.key, similarityAnchorPath) {
        gridState.scrollToItem(0)
    }

    // 回到首页就把排序/更多菜单和筛选面板收掉：它们挂在相册顶栏上，相册都没了还展开着很怪
    LaunchedEffect(album?.path) {
        if (album == null) {
            sortMenuOpen = false
            albumMoreMenuOpen = false
            filterPanelOpen = false
        }
    }
    LaunchedEffect(
        album?.key,
        sortKey,
        similarityAnchorPath,
        activeAlbumPath,
        loadingAlbum,
        indexing,
        albumPhotos.size
    ) {
        val a = currentAlbum ?: return@LaunchedEffect
        if (sortKey != SortKey.SIMILAR && similarityAnchorPath == null) return@LaunchedEffect
        val syncingCur = if (a.isAll) activeAlbumPath != null || loadingAlbum else activeAlbumPath == a.path || loadingAlbum
        if (syncingCur || indexing || simAnalyzing) return@LaunchedEffect
        if (simCancelledAlbumKey == a.key) return@LaunchedEffect
        if (albumPhotos.any { it.visualSig == null && it.path !in failedVisualSigPaths }) {
            ensureVisualSigsThen(albumPhotos) {}
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME || !hasAccess || indexing) return@LifecycleEventObserver
            // 初次授权返回时，由下面的 LaunchedEffect(hasAccess) 负责首次建索引，避免与 refreshAlbumIndex 抢占状态
            if (!indexed) return@LifecycleEventObserver
            if (currentRoute == AppRoute.VIEWER) {
                viewerRefreshEpoch++
            }
            val a = currentAlbum
            when {
                // 在首页：若后台有未完成的相册正在读，不重置、只在空闲时轻量核对封面摘要
                a == null -> refreshAlbumIndex()
                // 在「全部照片」里：对所有已加载过的真实目录增量对账（@all 本身不是物理目录）
                a.isAll -> if (!loadingAlbum && activeAlbumPath == null) {
                    val loaded = albums.filter { !it.isAll && it.path in completedAlbums }
                    if (loaded.isNotEmpty()) syncAlbums(loaded, silent = true)
                }
                // 在相册里：对这一目录增量对账
                !loadingAlbum && activeAlbumPath == null -> syncAlbums(listOf(a), silent = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(hasAccess) {
        if (!hasAccess || indexed || albums.isNotEmpty() || indexing) return@LaunchedEffect
        val cached = withContext(Dispatchers.IO) { PhotoCache.load(ctx) }
        val hasCache = cached.isNotEmpty() && photos.isEmpty()
        if (hasCache) {
            cached.forEach {
                cacheMtime[it.item.path] = it.mtimeMs
                completedAlbums.add(it.item.dirPath)
            }
            photos.addAll(cached.map { it.item })
            // 关键：从缓存派生相册摘要立刻铺首页，不再等全量 scanAlbums
            albums = withCustomCovers(
                AlbumEntry.fromCache(
                    cached.map { it.item.path to it.mtimeMs },
                    File(rootPath.trim()),
                    extraEmptyDirs = createdAlbumDirs
                )
            )
            indexed = true
            indexInfo = "缓存 ${photos.size} 项 · 正在后台核对"
        }
        startIndex(silent = hasCache)
    }

    /**
     * 地图引擎预热。
     *
     * 高德第一次建图要加载 so、起 GL 线程，那一段就是几百毫秒 —— 用户看到的是
     * "进了地图页，中间白着半天"。同意过隐私政策、key 也正常的用户，
     * 进相册后空闲时先把引擎建出来（MapView 建好但不挂窗口，不占屏幕也不画东西），
     * 之后第一次进地图页就只剩"挂上去 + 画点画线"。
     *
     * 跳过条件：没同意隐私政策（合规要求）、key 没配好（建了也是白屏）。
     * 失败不处理：MapCore 自己会置 broken，真正进地图页时会走降级面板。
     */
    LaunchedEffect(hasAccess) {
        if (!hasAccess) return@LaunchedEffect
        val stagePrefs = ctx.getSharedPreferences("map_stage", Context.MODE_PRIVATE)
        val trailPrefs = ctx.getSharedPreferences("amap_prefs", Context.MODE_PRIVATE)
        val hasConsent = stagePrefs.getBoolean("amap_consent", false) || trailPrefs.getBoolean("amap_consent", false)
        if (!hasConsent || !MapConfig.keyReady) return@LaunchedEffect
        // 先让首页把活干完（读缓存、起扫描），再把主线程借给地图引擎
        delay(1_500)
        // 已经建过了（用户手快、先开了地图页）就什么都别做：
        // 再 obtain 一次会把它从那个页面上摘下来，地图直接白掉
        if (MapCore.current != null) return@LaunchedEffect
        runCatching { MapCore.obtain(ctx, ctx as? Activity) }
    }
        val appColors = AppColor.colors
        Box(Modifier.fillMaxSize()) {
            SlideStack(
                state = currentRoute,
                forward = navForward,
                keepAlive = {
                    it == AppRoute.GALLERY ||
                        (it == AppRoute.TRAIL && AppRoute.TRAIL in backStack && currentRoute == AppRoute.VIEWER)
                }
            ) { route ->
                if (route != AppRoute.GALLERY) {
                    AppRouteViews(route, hasAccess, onRequestAccess)
                } else {
                        BackHandler(enabled = album != null || selectionMode || filterPanelOpen) {
                            when {
                                selectionMode -> exitSelection()
                                filterPanelOpen -> filterPanelOpen = false
                                else -> backToAlbums()
                            }
                        }

                        // ---- 相册列表 ⇄ 相册网格：和路由切换**同一套**转场容器 ----
                        // 以前这是页内一个 22% 的位移，顶栏压根不参与（"顶栏没有动画"就是这么来的）。
                        // 现在列表和网格各自是完整一页（各带自己的顶栏），走同一个 [SlideStack]，
                        // 所以时长、曲线、视差、层级、R 角全部和别的页面一致。
                        //
                        // 下面那几百行照旧写 album / albumPhotos / ordered / groups / gridState，
                        // 靠这里**同名的局部变量**把它们换成"这一页自己的那一份" ——
                        // 离场的那一帧必须用旧相册的数据，否则切走的一瞬间网格就被清空、闪一下空白。
                        SlideStack(state = albumKey, forward = navForward) { key ->
                            val album = if (key.isEmpty()) null
                            else (currentAlbum?.takeIf { it.key == key } ?: albumMemo[key])
                            // 当前相册这一页直接复用外面那份：
                            // ① `albumPhotos` 不必再 filter 一遍一万张；
                            // ② `order` 不必再重算 —— 这一条是"从详情页返回很卡"的主因。
                            //    详情页压在栈上时这一页的组合被销毁了，回来时 `rememberOrder`
                            //    的缓存也跟着没了，一万张要重跑 20–30ms 的排序分组，
                            //    正好落在返回动画的第一帧上。外面那份从头到尾都活着（AppScreen 没被销毁）。
                            val albumPhotos = when {
                                album == null -> emptyList()
                                key == albumKey -> outerAlbumPhotos
                                album.isAll -> if (hiddenAlbums.isEmpty()) photos else photos.filter { it.dirPath !in hiddenAlbums }
                                else -> photos.filter { it.dirPath == album.path }
                            }
                            val localKeys = remember(keyword) { Keyword.parse(keyword) }
                            val localGroupMode =
                                if (sortKey.byMonth && similarityAnchorPath == null) groupModeOf(columns) else GroupMode.NONE
                            // 缓存活动态最后一次计算好的快照：返回/切出动画期间（key != albumKey）直接沿用该快照，
                            // 避免外层 order 随 currentAlbum=null 清空，同时零重排成本不卡离场第一帧。
                            val lastOrder = remember(key) { mutableStateOf<OrderSnapshot?>(null) }
                            val lastTotal = remember(key) { mutableStateOf(0) }
                            if (key == albumKey) {
                                lastOrder.value = order
                                lastTotal.value = albumPhotos.size
                            }
                            val pageFilters = key?.let { filtersByAlbum[it] } ?: emptySet()
                            val pageOrder = if (key == albumKey) order else (lastOrder.value ?: rememberOrder(
                                albumPhotos, localKeys, pageFilters, sortKey, newestFirst, localGroupMode, similarityAnchorPath
                            ))
                            val pageTotal = if (key == albumKey) albumPhotos.size else lastTotal.value.coerceAtLeast(albumPhotos.size)
                            val keywordBase = pageOrder.keywordBase
                            val ordered = pageOrder.ordered
                            val groups = pageOrder.groups
                            val pageSelectedCount = if (selectionMode) ordered.count { it.path in selectionState.pathSet } else 0
                            val pageScopeCount = if (selectionMode) pageSelectedCount else ordered.size
                            val gridState = remember(album?.key) {
                                if (album == null) LazyGridState()
                                else albumGridStates.getOrPut(album.key) { LazyGridState() }
                            }
                        Scaffold(
                            containerColor = MaterialTheme.colorScheme.background,
                            // 内容一律画到系统栏后面，系统栏的避让交给各个控件自己：
                            // 顶栏是 AppTopBar（自带状态栏高度），底栏是浮层（自带手势条高度）。
                            // 以前这里用默认值，Scaffold 会把导航栏那一整条从内容里扣掉，
                            // 手势条后面就只剩一块页面背景 —— 看着就是「底部多了条白条、没沉浸」。
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            topBar = {
                                AppTopBar(
                                    modifier = Modifier
                                        .background(appColors.surfaceChrome)
                                        .statusBarsPadding(),
                                    navIconSpace = selectionMode || album != null,
                                    title = {
                                        Text(
                                            when {
                                                selectionMode -> "已选 $pageSelectedCount 项"
                                                album == null -> "相册"
                                                else -> album.name
                                            },
                                            fontWeight = FontWeight.Medium,
                                            fontSize = AppText.Title,
                                            lineHeight = AppText.TitleLine,
                                            style = AppTnum.style,
                                            color = appColors.text1,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    navigationIcon = {
                                        when {
                                            selectionMode -> AppTopBarIconButton(onClick = { exitSelection() }) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "退出多选",
                                                    modifier = Modifier.size(AppSize.topBarIcon)
                                                )
                                            }

                                            album != null -> AppTopBarIconButton(onClick = { backToAlbums() }) {
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                                    contentDescription = "返回相册",
                                                    modifier = Modifier.size(AppSize.topBarIcon)
                                                )
                                            }

                                            else -> {}
                                        }
                                    },
                                    actions = {
                                        if (selectionMode) {
                                            if (pageSelectedCount == 1) {
                                                AppTopBarTextAction(
                                                    text = "找相似",
                                                    enabled = !simAnalyzing && !applying && !renaming,
                                                    onClick = {
                                                        val picked = ordered.firstOrNull { it.path in selectionState.pathSet }
                                                            ?: return@AppTopBarTextAction
                                                        findSimilarTo(picked)
                                                    }
                                                )
                                            }
                                            val allSelected = ordered.isNotEmpty() &&
                                                ordered.all { it.path in selectionState.pathSet }
                                            AppTopBarTextAction(
                                                text = if (allSelected) "取消全选" else "全选",
                                                onClick = { selectAllVisible(!allSelected) }
                                            )
                                        } else {
                                            if (album != null) {
                                                Box {
                                                    val locEnabled = albumPhotos.isNotEmpty() && !applying && !renaming && !gpsWorking
                                                    AppTopBarIconButton(
                                                        onClick = { if (locEnabled) locMenuOpen = true },
                                                        enabled = locEnabled
                                                    ) {
                                                        TrailMapOutlineIcon(
                                                            tint = if (locEnabled) appColors.text1 else appColors.text4
                                                        )
                                                    }
                                                    AppDropdownMenu(
                                                        expanded = locMenuOpen,
                                                        onDismissRequest = { locMenuOpen = false }
                                                    ) {
                                                        AppDropdownMenuItem(
                                                            text = "地图足迹",
                                                            enabled = albumPhotos.any { it.params.hasGps },
                                                            onClick = {
                                                                locMenuOpen = false
                                                                openTrail(
                                                                    if (ordered.any { it.params.hasGps }) ordered
                                                                    else albumPhotos,
                                                                    album?.name ?: "照片"
                                                                )
                                                            }
                                                        )
                                                        AppDropdownMenuItem(
                                                            text = "推算位置",
                                                            enabled = albumPhotos.any { !it.isVideo } && !gpsWorking,
                                                            onClick = {
                                                                locMenuOpen = false
                                                                openGpsSheet()
                                                            }
                                                        )
                                                        AppDropdownDivider()
                                                        AppDropdownMenuItem(
                                                            text = "清除位置",
                                                            danger = true,
                                                            enabled = !gpsWorking,
                                                            onClick = {
                                                                locMenuOpen = false
                                                                val inferred = albumPhotos.filter { it.params.gpsIsInferred }
                                                                val manual = albumPhotos.filter { it.params.gpsIsManual }
                                                                if (inferred.isEmpty() && manual.isEmpty()) {
                                                                    toast("此相册没有可清除的位置")
                                                                } else {
                                                                    clearPickInferred = false
                                                                    clearPickManual = false
                                                                    clearAllPending = inferred + manual
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                            if (album != null) {
                                                val hasActiveFilter = pageFilters.isNotEmpty() || keyword.isNotEmpty()
                                                AppTopBarIconButton(onClick = { filterPanelOpen = !filterPanelOpen }) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        FilterOutlineIcon(
                                                            tint = if (filterPanelOpen || hasActiveFilter) appColors.primary else appColors.text1
                                                        )
                                                        if (hasActiveFilter) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.TopEnd)
                                                                    .offset(x = 1.dp, y = (-1).dp)
                                                                    .size(6.dp)
                                                                    .clip(CircleShape)
                                                                    .background(appColors.primary)
                                                            )
                                                        }
                                                    }
                                                }
                                                Box {
                                                    AppTopBarIconButton(onClick = { sortMenuOpen = true }) {
                                                        SortDirectionIcon(
                                                            desc = newestFirst,
                                                            tint = appColors.text1,
                                                            contentDescription = "排序方式：${sortKey.label}"
                                                        )
                                                    }
                                                    AppDropdownMenu(
                                                        expanded = sortMenuOpen,
                                                        onDismissRequest = { sortMenuOpen = false }
                                                    ) {
                                                        SortKey.entries.forEach { k ->
                                                            val active = k == sortKey && similarityAnchorPath == null
                                                            AppDropdownMenuItem(
                                                                text = k.label,
                                                                selected = active,
                                                                leading = {
                                                                    Box(Modifier.width(20.dp)) {
                                                                        if (active) {
                                                                            SortDirectionIcon(
                                                                                desc = newestFirst,
                                                                                tint = appColors.primary,
                                                                                modifier = Modifier.size(18.dp)
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                onClick = {
                                                                    sortMenuOpen = false
                                                                    if (active) flipOrder() else chooseSort(k)
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                                Box {
                                                    AppTopBarIconButton(onClick = { albumMoreMenuOpen = true }) {
                                                        Icon(
                                                            Icons.Rounded.MoreVert,
                                                            contentDescription = "更多选项",
                                                            tint = appColors.text1,
                                                            modifier = Modifier.size(AppSize.topBarIcon)
                                                        )
                                                    }
                                                    AppDropdownMenu(
                                                        expanded = albumMoreMenuOpen,
                                                        onDismissRequest = { albumMoreMenuOpen = false }
                                                    ) {
                                                        val albumSaveAs = album.key in saveAsAlbums
                                                        AppDropdownMenuItem(
                                                            text = "修改即另保存",
                                                            selected = albumSaveAs,
                                                            trailing = {
                                                                val trackColor = if (albumSaveAs) appColors.primary else appColors.line
                                                                Box(
                                                                    modifier = Modifier
                                                                        .size(width = 34.dp, height = 20.dp)
                                                                        .clip(CircleShape)
                                                                        .background(trackColor)
                                                                        .padding(2.dp)
                                                                ) {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(16.dp)
                                                                            .align(if (albumSaveAs) Alignment.CenterEnd else Alignment.CenterStart)
                                                                            .clip(CircleShape)
                                                                            .background(Color.White)
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                val next = !albumSaveAs
                                                                saveAsAlbums = AlbumStore.setSaveAsForAlbum(ctx, album.key, next)
                                                                albumMoreMenuOpen = false
                                                                toast(
                                                                    if (next) "已为「${album.name}」开启「修改即另保存」"
                                                                    else "已为「${album.name}」关闭「修改即另保存」"
                                                                )
                                                            }
                                                        )

                                                        AppDropdownMenuItem(
                                                            text = "相似照片去重",
                                                            enabled = albumPhotos.size >= 2,
                                                            onClick = {
                                                                albumMoreMenuOpen = false
                                                                ensureVisualSigsThen(albumPhotos) {
                                                                    dedupSelectedPaths = null
                                                                    go(AppRoute.DEDUP)
                                                                }
                                                            }
                                                        )

                                                        AppDropdownDivider()

                                                        AppDropdownMenuItem(
                                                            text = "刷新系统相册",
                                                            enabled = !applying && !renaming && !gpsWorking && !transferring && !deleting && !notifyingMedia,
                                                            onClick = {
                                                                albumMoreMenuOpen = false
                                                                refreshAlbumConfirmOpen = true
                                                            }
                                                        )
                                                    }
                                                }
                                            } else {
                                                if (hasAccess) {
                                                    AppTopBarIconButton(onClick = {
                                                        requireFullFileAccess("新建相册") {
                                                            createAlbumName = ""
                                                            createAlbumParentPath = MediaTransfer.defaultAlbumParent(File(rootPath.trim())).absolutePath
                                                            createAlbumOpen = true
                                                        }
                                                    }) {
                                                        Icon(
                                                            Icons.Rounded.Add,
                                                            contentDescription = "新建相册",
                                                            tint = appColors.text1,
                                                            modifier = Modifier.size(AppSize.topBarIcon)
                                                        )
                                                    }
                                                    AppTopBarIconButton(onClick = {
                                                        val allVisible = if (hiddenAlbums.isEmpty()) photos.toList()
                                                        else photos.filter { it.dirPath !in hiddenAlbums }
                                                        if (indexing && allVisible.isEmpty()) {
                                                            toast("正在加载照片，请稍候")
                                                        } else {
                                                            openTrail(allVisible, "全部照片")
                                                        }
                                                    }) {
                                                        HomeTrailFootprintIcon(tint = appColors.text1)
                                                    }
                                                }
                                                AppTopBarIconButton(onClick = { go(AppRoute.SETTINGS) }) {
                                                    SettingsOutlineIcon(tint = appColors.text1)
                                                }
                                            }
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                // 故意留空：底栏改成浮在内容上的浮层（见下面的 Box）。
                                // 放在 Scaffold 的 bottomBar 槽里会占掉一条内容高度，网格就画不到手势条后面，
                                // 而且它的「有/没有」会改变 Scaffold 的 padding —— 就是刷新时那下「闪」。
                            }
                        ) { pad ->
                            val showGalleryBar = selectionMode && album != null &&
                                (albumPhotos.isNotEmpty() || lastOrder.value?.ordered?.isNotEmpty() == true)
                            val gridBackdropBlur = rememberBackdropBlurState(enabled = showGalleryBar)
                            BindBackdropGridScroll(gridBackdropBlur, gridState)
                            CompositionLocalProvider(LocalBackdropBlurState provides gridBackdropBlur) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(pad)
                            ) {
                                val pageSyncing = when {
                                    album == null -> indexing || progressAlbumPath != null
                                    album.isAll -> progressAlbumPath != null
                                    else -> progressAlbumPath == album.path
                                }
                                if (key == albumKey) {
                                    LaunchedEffect(pageSyncing) {
                                        if (!pageSyncing) pullAlbum = false
                                    }
                                }
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .backdropSource(gridBackdropBlur)
                                        .background(MaterialTheme.colorScheme.background)
                                ) {
                                    // 固定 3dp 的进度槽：首页有任意后台任务即显示；相册内仅当前相册（或「全部照片」包含的任意相册）加载时才显示
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                    ) {
                                        if (pageSyncing) {
                                            LinearProgressIndicator(
                                                color = appColors.primary,
                                                trackColor = appColors.line,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                            )
                                        }
                                    }

                                    // 这里必须是 **Column** 而不是 Box：下面 when 的每个分支里
                                    // 「关键词栏 / 筛选栏 / 网格」是并列的三个子项，靠 Column 竖排。
                                    // 用 Box 会把它们叠在同一个原点 —— 表现就是筛选按钮和网格标题文字压在一起。
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                    ) {
                                    when {
                                            !hasAccess -> PermissionCard(
                                                onRequest = onRequestAccess,
                                                onRequestFull = onRequestFullAccess
                                            )

                                            album == null -> {
                                                val visibleAlbums = remember(albums, hiddenAlbums) {
                                                    AlbumStore.filterVisibleHomeAlbums(albums, hiddenAlbums)
                                                }
                                                val total = remember(visibleAlbums) {
                                                    visibleAlbums.sumOf { it.photoCount }
                                                }
                                                val orderedHomeAlbums = remember(visibleAlbums, total, customAlbumOrder, rootPath) {
                                                    AlbumStore.applyAlbumOrder(
                                                        visibleAlbums + AlbumEntry.all(File(rootPath.trim()), total),
                                                        customAlbumOrder
                                                    )
                                                }
                                                when {
                                                    // 扫到相册就直接摆出来，边扫边补；不再用「正在建立索引」挡界面
                                                    visibleAlbums.isNotEmpty() -> AppPullToRefreshBox(
                                                        isRefreshing = indexing && pullIndex,
                                                        onRefresh = {
                                                            if (!indexing && !albumScanBusy) {
                                                                pullIndex = true
                                                                startIndex()
                                                            }
                                                        },
                                                        modifier = Modifier.fillMaxSize()
                                                    ) {
                                                        AlbumList(
                                                            albums = orderedHomeAlbums,
                                                            state = albumListState,
                                                            onOpen = { openAlbum(it) },
                                                            onReorder = { keys ->
                                                                customAlbumOrder = keys
                                                                AlbumStore.saveAlbumOrder(ctx, keys)
                                                            },
                                                            onChangeCover = { openCoverPicker(it) },
                                                            onHideAlbum = {
                                                                hiddenAlbums = AlbumStore.toggleHiddenAlbum(ctx, it.path, true)
                                                                toast("已屏蔽相册「${it.name}」，可在设置 → 屏蔽相册中恢复")
                                                            },
                                                            onDeleteAlbum = { targetAlbum ->
                                                            requireFullFileAccess("删除相册") {
                                                                albumDeletePending = targetAlbum
                                                            }
                                                        },
                                                            // 列表一直画到手势条后面，只把最后一行让开那一条
                                                            bottomInset = navBottom
                                                        )
                                                    }

                                                    albums.isNotEmpty() -> AlbumEmptyState(
                                                        title = "首页相册已全部屏蔽",
                                                        detail = "可在「设置 → 屏蔽相册」中恢复显示",
                                                        action = "管理屏蔽相册",
                                                        onAction = { go(AppRoute.HIDDEN_ALBUMS) }
                                                    )

                                                    // 一张都还没扫到 / 还没开始扫：只转圈，不摆文案
                                                    indexing || !indexed -> LoadingPane()

                                                    else -> AlbumEmptyState(
                                                        title = "没有找到照片",
                                                        detail = indexInfo.ifEmpty { "先确认照片目录" },
                                                        action = "去设置目录",
                                                        onAction = { go(AppRoute.SETTINGS) }
                                                    )
                                                }
                                            }

                                            else -> {
                                                when {
                                                    // 首次进相册：读到多少就画多少，没读到的位置留给进度条
                                                    albumPhotos.isEmpty() && pageSyncing -> LoadingPane()

                                                    albumPhotos.isEmpty() -> {
                                                        FilterBar(
                                                            expanded = filterPanelOpen,
                                                            onCollapse = { filterPanelOpen = false },
                                                            onExpand = { filterPanelOpen = true },
                                                            filters = pageFilters,
                                                            onToggle = { f ->
                                                                val next = if (f in pageFilters) pageFilters - f else pageFilters + f
                                                                setAlbumFilters(key, next)
                                                            },
                                                            onClear = { setAlbumFilters(key, emptySet()) },
                                                            counts = emptyMap(),
                                                            keyword = keyword,
                                                            matched = 0,
                                                            total = 0,
                                                            onKeyword = { keyword = it }
                                                        )
                                                        GridPlaceholder("此相册里没有可处理的照片或视频", "请切换其他相册")
                                                    }

                                                    else -> {
                                                        FilterBar(
                                                            expanded = filterPanelOpen,
                                                            onCollapse = { filterPanelOpen = false },
                                                            onExpand = { filterPanelOpen = true },
                                                            filters = pageFilters,
                                                            onToggle = { f ->
                                                                val next = if (f in pageFilters) pageFilters - f else pageFilters + f
                                                                // 先摘掉马上要隐藏的选中，再换筛选 —— 顺序反了 counts 就对不上
                                                                pruneSelection(next)
                                                                setAlbumFilters(key, next)
                                                            },
                                                            onClear = {
                                                                pruneSelection(emptySet())
                                                                setAlbumFilters(key, emptySet())
                                                            },
                                                            // 必须用 pageOrder.counts：离场动画期间外层 order 会因 currentAlbum=null 清零，用页面快照才不会闪成 0
                                                            counts = pageOrder.counts,
                                                            keyword = keyword,
                                                            matched = ordered.size,
                                                            total = pageTotal,
                                                            onKeyword = { keyword = it }
                                                        )
                                                        similarityAnchorPath?.let { anchorPath ->
                                                            val anchorName = ordered.firstOrNull { it.path == anchorPath }?.name
                                                                ?: File(anchorPath).name
                                                            Surface(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = AppSize.pageMargin, vertical = 4.dp),
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = appColors.primarySoftBg,
                                                                border = BorderStroke(0.5.dp, appColors.primarySoftBorder)
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                                                ) {
                                                                    Text(
                                                                        "按与「$anchorName」相似排序",
                                                                        fontSize = AppText.Secondary,
                                                                        lineHeight = AppText.SecondaryLine,
                                                                        color = appColors.primary,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.weight(1f)
                                                                    )
                                                                    Spacer(Modifier.width(8.dp))
                                                                    Text(
                                                                        "退出",
                                                                        fontSize = AppText.Secondary,
                                                                        lineHeight = AppText.SecondaryLine,
                                                                        fontWeight = FontWeight.Medium,
                                                                        color = appColors.primary,
                                                                        modifier = Modifier
                                                                            .clip(RoundedCornerShape(6.dp))
                                                                            .clickable { similarityAnchorPath = null }
                                                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        if (ordered.isEmpty()) {
                                                            GridPlaceholder(
                                                                if (keywordKeys.isNotEmpty()) "没有名字里带「$keyword」的项目" else "当前筛选下没有照片",
                                                                if (keywordKeys.isNotEmpty()) "换个关键词，或者清空搜索框" else "调整筛选条件或清空试试"
                                                            )
                                                        } else {
                                                            // 下拉刷新：只重扫这一目录，别把补全计划、勾选状态一起清掉。
                                                            // 转圈只在用户主动下拉时出现，首次进相册由中间的 LoadingPane 负责
                                                            AppPullToRefreshBox(
                                                                isRefreshing = pageSyncing && pullAlbum,
                                                                onRefresh = {
                                                                    val a = currentAlbum
                                                                    val busy = a == null || (if (a.isAll) activeAlbumPath != null else activeAlbumPath == a.path)
                                                                    if (!busy) {
                                                                        pullAlbum = true
                                                                        refreshAlbum()
                                                                    }
                                                                },
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                // 每次重组把回调刷新到最新（实例不变，网格因此能在重组时被跳过）。
                                                                // 这几个回调都读了 `ordered` / `selection` 这类当次现算的值，
                                                                // 所以必须**每帧刷新**，不能 `remember` 冻结 —— 冻结后会点到旧列表。
                                                                gridActions.onOpen = { item ->
                                                                    val idx = ordered.indexOfFirst { it.path == item.path }
                                                                    if (idx >= 0) {
                                                                        if (!item.isVideo) {
                                                                            // 点击即抢先触发 1440px/2560px 解码，抵消进详情页动画帧时间
                                                                            scope.launch(Dispatchers.IO) {
                                                                                ImageLoader.prefetchViewerEntry(item.path)
                                                                            }
                                                                        }
                                                                        // 浏览集合在这一刻**定死**：拍下当前这一批的路径。
                                                                        // 之前传 null 表示"跟着 ordered 实时走"，可是相册还在流式加载时
                                                                        // ordered 会不断变长、顺序也会重排 —— 于是详情页里的"当前张"
                                                                        // 被后面的新照片顶走，看起来像自己在翻页，总张数还一直涨。
                                                                        // 用路径快照：张数固定、当前张固定，照片内容仍按路径取最新值。
                                                                        viewerPaths = ordered.map { it.path }
                                                                        viewerIndex = idx
                                                                        go(AppRoute.VIEWER)
                                                                    }
                                                                }
                                                                gridActions.onToggle = { item ->
                                                                    toggle(item.path, item.path !in selectionState.pathSet)
                                                                }
                                                                gridActions.onEnterSelection = { item -> enterSelection(item) }
                                                                gridActions.onBatchSelect = { next, enter ->
                                                                    selectionState = selectionState.withOrderedPaths(
                                                                        next.toList(),
                                                                        bySelectAll = false
                                                                    )
                                                                    if (enter && !selectionMode) selectionMode = true
                                                                }
                                                                gridActions.onColumns = { n -> columns = normalizeColumns(n) }

                                                                PhotoGrid(
                                                                    groups = remember(groups) { PhotoGroups(groups) },
                                                                    columns = columns,
                                                                    selectionMode = selectionMode,
                                                                    selectedPaths = selectedSet,
                                                                    state = gridState,
                                                                    actions = gridActions,
                                                                    sortKey = sortKey,
                                                                    showYearTicks = sortKey.byMonth && similarityAnchorPath == null,
                                                                    // 非多选态不常驻底栏，仅在触发多选时为浮层底栏留出底部间距
                                                                    bottomInset = if (selectionMode) navBottom + BAR_SPACE else navBottom,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // 与逐条预览统一：常态隐藏底栏，仅在触发多选时浮出操作条
                                AnimatedVisibility(
                                    visible = showGalleryBar,
                                    enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
                                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it / 2 },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                ) {
                                    GalleryBottomBar(
                                        selectionMode = selectionMode,
                                        selected = pageSelectedCount,
                                        total = ordered.size,
                                        willApply = pageScopeCount,
                                        applying = applying || transferring || deleting,
                                        renaming = renaming,
                                        pullBridge = gallerySheetPullBridge,
                                        onRename = {
                                            requireFullFileAccess("批量重命名") { renameOpen = true }
                                        },
                                        onCopy = {
                                            val picked = ordered.filter { it.path in selectionState.pathSet }
                                            if (picked.isEmpty()) toast("还没勾选项目")
                                            else requireFullFileAccess("复制或移动照片") {
                                                transferPending = picked to MediaTransfer.Mode.COPY
                                            }
                                        },
                                        onSetTime = {
                                            if (scopeItems().isEmpty()) toast("还没勾选项目")
                                            else requireFullFileAccess("批量修改时间") { batchEditing = true }
                                        },
                                        onDelete = {
                                            val picked = ordered.filter { it.path in selectionState.pathSet }
                                            if (picked.isEmpty()) toast("还没勾选项目")
                                            else requireFullFileAccess("删除照片") { deletePending = picked }
                                        }
                                    )
                                }
                            }
                            }
                        }
                        }
                    }
                }
            AppCoverAndToastOverlay(state)
            AppDialogsOverlay()
            if (refreshAlbumConfirmOpen) {
                com.chocay.lumigallery.ui.components.AppAlertDialog(
                    onDismissRequest = { refreshAlbumConfirmOpen = false },
                    title = { Text("刷新系统相册") },
                    text = {
                        Text(
                            "将重新扫描当前相册内的媒体文件并清理已失效记录，同步更新系统相册显示。照片较多时可能需要几秒，是否继续？",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = appColors.text2
                        )
                    },
                    confirmButton = {
                        com.chocay.lumigallery.ui.components.AppButton(
                            text = "立即刷新",
                            style = com.chocay.lumigallery.ui.components.AppButtonStyle.Primary,
                            onClick = {
                                refreshAlbumConfirmOpen = false
                                notifySystemAlbumRefresh()
                            }
                        )
                    },
                    dismissButton = {
                        com.chocay.lumigallery.ui.components.AppButton(
                            text = "取消",
                            style = com.chocay.lumigallery.ui.components.AppButtonStyle.Secondary,
                            onClick = { refreshAlbumConfirmOpen = false }
                        )
                    }
                )
            }
        }
    }
}
