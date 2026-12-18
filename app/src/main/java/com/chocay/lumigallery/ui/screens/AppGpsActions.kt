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

// ---------------------------------------------------------------- 位置补全

/**
 * 用当前相册构建聚类结果。
 *
 * 视频不参与：它的坐标存在 MP4 的 `©xyz` 里，改写会让后面所有 box 的偏移整体移动，
 * 属于重写容器的活，这一版不做。混进来只会让「能补 N 张」这个数字虚高。
 */
/**
 * 参与推断的样本：**整个相册**，排除视频。
 *
 * 抽出来是因为「生成计划」和「逐张核对地图」必须用同一份样本。
 * 核对图要按 key 查参考照片的坐标与拍摄时间，用当前筛选后的列表会查不到那些锚点。
 */
internal fun AppScreenState.gpsSamples(): List<GpsCluster.Sample> {
    // 「全部相册」用所有**已加载**的照片：没加载过的相册本来就没读过 EXIF，
    // 硬加进去只会得到一批没有时间的样本，反而把时间轴弄乱。
    val base = if (gpsScope == GpsScope.ALL) photos else albumPhotos
    return base.filter { !it.isVideo }.map { item ->
        val overrideGeo = gpsOverrides[item.path]
        // 坐标来源按可信度排：地图上手动点过但还没写盘的 > 文件里已有的
        val geo = overrideGeo
            ?: if (item.params.lat != null && item.params.lon != null) {
                GeoPoint(item.params.lat!!, item.params.lon!!)
            } else null
        // 仅原图 GPS 与手动选点参与传播参考；此前自动推算写入的坐标及截屏/社交目录不作参考锚点
        val albumName = item.file.parentFile?.name.orEmpty()
        val manualAnchor = overrideGeo != null || item.params.gpsIsManual
        val isRealAnchor = geo?.isValid == true &&
            (manualAnchor || (!item.params.gpsIsInferred && !GpsCluster.isNonAnchorAlbum(albumName)))
        val anchorAcc = when {
            !isRealAnchor -> 0.0
            manualAnchor -> 15.0
            else -> 25.0
        }
        GpsCluster.Sample(
            key = item.path,
            // 只信 EXIF 时间。mediaModify 可能是导入那一刻，拿它排时间轴会把顺序彻底搞乱
            time = item.exifTime,
            geo = geo,
            offset = item.params.offsetOriginal,
            isAnchorCandidate = isRealAnchor,
            accuracyMeters = anchorAcc,
            isManualAnchor = manualAnchor
        )
    }
}


internal fun AppScreenState.buildGpsPlan(p: GpsCluster.Params): GpsCluster.Plan =
    GpsCluster.plan(gpsSamples(), p)

internal fun AppScreenState.recomputeGpsPlanAsync(p: GpsCluster.Params = gpsParams, debounceMs: Long = 0L) {
    gpsPlanJob?.cancel()
    val snapshot = gpsSamples()
    gpsPlanJob = scope.launch {
        if (debounceMs > 0L) delay(debounceMs)
        val computed = withContext(Dispatchers.Default) {
            GpsCluster.plan(snapshot, p)
        }
        gpsPlan = computed
        refreshOverlayHook?.invoke(computed)
    }
}

/**
 * 计划被清掉时补算；后台全量相册加载新增照片时同步刷新推算结果。
 */

/**
 * 坐标/时间/样本变了（写入 / 清除 / 还原）之后重算计划与覆盖层。
 * 即使是从详情页直接进地图选点（`gpsPlan` 尚为 null），只要存在选点/批选/嵌套会话，
 * 也要现算一份计划传给 `refreshOverlayHook`，否则返回上层选点地图时自动推算针不会更新。
 */
internal fun AppScreenState.refreshGpsPlan() {
    gpsPlanJob?.cancel()
    val hadPlan = gpsPlan != null
    val hasPickContext = positionTarget != null || positionBatch != null || pickSessionStack.isNotEmpty()
    if (!hadPlan && !hasPickContext) {
        refreshOverlayHook?.invoke(null)
        return
    }
    val snapshot = gpsSamples()
    val params = gpsParams
    gpsPlanJob = scope.launch {
        val computed = withContext(Dispatchers.Default) {
            GpsCluster.plan(snapshot, params)
        }
        if (hadPlan || gpsPlan != null) {
            gpsPlan = computed
        }
        refreshOverlayHook?.invoke(computed)
    }
}

// ---------------------------------------------------------------- 回收站

/**
 * 「重扫当前相册」的空引用。
 *
 * Kotlin 的局部函数不能前向引用，而 `refreshAlbum` 依赖后面才定义的
 * `loadAlbum` / `loadAllAlbums`，所以这里先留一个口子，定义好之后再填。
 */

internal fun AppScreenState.reloadTrash() {
    val albumDirs = (albums.map { it.path } + createdAlbumDirs + hiddenAlbums).distinct()
    val searchRoots = listOfNotNull(rootPath.trim().takeIf { it.isNotBlank() })
    trashLoading = true
    scope.launch {
        trashEntries = withContext(Dispatchers.IO) {
            TrashBin.list(albumDirs = albumDirs, searchRoots = searchRoots)
        }
        trashLoading = false
    }
}

internal fun AppScreenState.openTrash() {
    reloadTrash()
    go(AppRoute.TRASH)
}

/**
 * 在后台线程对受影响相册目录做局部重扫（替代全盘 `scanAlbums`）并校验自定义封面。
 */
internal fun AppScreenState.mergeAlbumDirsOffMain(
    currentAlbums: List<AlbumEntry>,
    affectedDirs: Set<String>,
    root: File,
    extraEmptyDirs: Set<String>,
    coversSnapshot: Map<String, String>
): Pair<List<AlbumEntry>, Set<String>> {
    val scanned = PhotoScanner.scanAlbumDirs(root, affectedDirs, extraEmptyDirs)
    val merged = ArrayList<AlbumEntry>(currentAlbums.size + scanned.size)
    val seen = HashSet<String>(currentAlbums.size * 2)
    for (a in currentAlbums) {
        seen.add(a.path)
        if (a.path in affectedDirs) {
            val updated = scanned[a.path]
            if (updated != null) merged.add(updated)
        } else {
            merged.add(a)
        }
    }
    for ((dirPath, entry) in scanned) {
        if (dirPath !in seen && entry != null) {
            merged.add(entry)
        }
    }
    merged.sortByDescending { it.newestMtime }
    val (withCovers, stale) = AlbumStore.applyCoverOverrides(merged, coversSnapshot)
    if (stale.isNotEmpty()) {
        AlbumStore.clearCovers(ctx, stale)
    }
    return withCovers to stale
}

/**
 * 恢复 / 彻底删除。
 *
 * 自己搬文件之后不再有系统确认框：恢复是可逆的，直接做；
 * 彻底删除仍然要问一次（[purgePending]），删了就找不回来。
 */
internal fun AppScreenState.runTrashAction(action: TrashBin.Action, items: List<TrashBin.Entry>) {
    if (items.isEmpty() || trashWorking || deleting || transferring) return
    if (!hasFullFileAccess) {
        val label = if (action == TrashBin.Action.RESTORE) "恢复回收站照片" else "彻底删除照片"
        requireFullFileAccess(label) { runTrashAction(action, items) }
        return
    }
    purgePending = null
    trashWorking = true
    progressTitle = if (action == TrashBin.Action.RESTORE) "正在恢复" else "正在彻底删除"
    progressDone = 0
    progressTotal = if (items.size > 1) items.size else 0
    val reporter = createProgressReporter(items.size)
    val albumsSnap = albums
    val coversSnap = customCovers
    val root = File(rootPath.trim())
    val extraEmptySnap = createdAlbumDirs

    scope.launch {
        var updatedAlbums: List<AlbumEntry>? = null
        var reloadedCovers: Map<String, String>? = null
        val r = try {
            withContext(Dispatchers.IO) {
                val res = when (action) {
                    TrashBin.Action.RESTORE -> TrashBin.restore(ctx, items, reporter)
                    TrashBin.Action.PURGE -> TrashBin.purge(items, reporter)
                }
                if (action == TrashBin.Action.RESTORE && res.ok > 0) {
                    val failedSet = res.failed.toHashSet()
                    val affectedDirs = items.asSequence()
                        .filter { it.name !in failedSet }
                        .mapNotNull { it.originalPath?.let { p -> File(p).parent } }
                        .toHashSet()
                    if (affectedDirs.isNotEmpty()) {
                        val (withCovers, stale) = mergeAlbumDirsOffMain(
                            albumsSnap,
                            affectedDirs,
                            root,
                            extraEmptySnap,
                            coversSnap
                        )
                        if (stale.isNotEmpty()) {
                            reloadedCovers = AlbumStore.loadCovers(ctx)
                        }
                        updatedAlbums = withCovers
                    }
                }
                res
            }
        } finally {
            trashWorking = false
            progressTotal = 0
        }

        if (reloadedCovers != null) customCovers = reloadedCovers!!
        if (updatedAlbums != null) albums = updatedAlbums!!
        val label = if (action == TrashBin.Action.RESTORE) "已恢复" else "已删除"
        if (r.failed.isEmpty()) {
            toast("$label ${r.ok} 项")
        } else {
            message = "$label ${r.ok} 项，失败 ${r.failed.size} 项"
        }
        reloadTrash()
        // 恢复出来的文件要回到相册里，重扫当前目录
        if (action == TrashBin.Action.RESTORE && r.ok > 0) reloadCurrent?.invoke()
    }
}

internal fun AppScreenState.openGpsSheet() {
    if (gpsWorking) return
    gpsPlanJob?.cancel()
    gpsPlan = buildGpsPlan(gpsParams)
    go(AppRoute.GPS)
    if (gpsScope == GpsScope.ALL && !loadedAll) {
        loadAllForGps?.invoke()
    }
}

/**
 * 参数一改就异步重算：拖动滑块时防抖并放到后台线程，保持滑动顺畅且结果实时同步。
 */
internal fun AppScreenState.updateGpsParams(p: GpsCluster.Params) {
    if (p == gpsParams) return
    gpsParams = p
    recomputeGpsPlanAsync(p, debounceMs = 80L)
}

/**
 * 换参照范围：整份计划重算。
 */
internal fun AppScreenState.setGpsScope(s: GpsScope) {
    if (s == gpsScope) return
    gpsScope = s
    gpsPlanJob?.cancel()
    if (gpsPlan != null) gpsPlan = buildGpsPlan(gpsParams)
}

/**
 * 按文件里的备份（EXIF UserComment）把这一张改回原始状态：
 * 文件名、拍摄时间、修改时间、经纬度四项一起还原。
 *
 * 恢复完必须**重新读一遍文件**：名字、时间、坐标全都变了，拿旧对象逐字段改
 * 很容易漏（比如推断用的 guessTime 也跟着变了）。重新扫描一次最省事。
 */
internal fun AppScreenState.restoreBackup(item: PhotoItem) {
    if (applying || gpsWorking) return
    applying = true
    scope.launch {
        val r = withContext(Dispatchers.IO) {
            BackupRestore.restore(ctx, item.path, item.isVideo)
        }
        applying = false
        val newPath = r.newPath
        if (!r.ok || newPath == null) {
            message = r.error ?: "恢复失败"
            return@launch
        }

        val fresh = withContext(Dispatchers.IO) {
            val f = File(newPath)
            val scanned = PhotoScanner.scanFiles(ctx, listOf(f to f.extension)).firstOrNull()
            if (scanned != null && newPath == item.path) {
                scanned.copy(visualSig = item.visualSig)
            } else {
                scanned
            }
        }
        val idx = photos.indexOfFirst { it.path == item.path }
        if (idx >= 0 && fresh != null) {
            // 恢复原始数据 = 这张彻底回到原样：连「时间计划」一起清掉
            // （重新扫描出来的 fresh 本来就是 AUTO，不必再 copy）
            photos[idx] = fresh
        }

        // 改过名的话路径变了：详情页是按路径找照片的，不换掉这一页会自己退出去
        if (newPath != item.path) {
            viewerPaths = viewerPaths?.map { if (it == item.path) newPath else it }
            gpsOverrides.remove(item.path)
            cacheMtime.remove(item.path)
            ImageLoader.invalidate(item.path)
            ImageLoader.invalidate(newPath)
        }
        val restoredMtime = runCatching { File(newPath).lastModified() }.getOrDefault(0L)
        if (restoredMtime > 0L) cacheMtime[newPath] = restoredMtime
        // 这张又变回「有/没有坐标」的原始状态，补位置/落点预览的计划过期了
        refreshGpsPlan()
        saveCache()
        // 备份在恢复成功后就被删掉了：让详情页重读一次，菜单项跟着消失
        if (r.notes.isEmpty()) backupEpoch++

        if (r.notes.isEmpty()) {
            toast("已恢复元数据")
        } else {
            message = "已恢复，但有 ${r.notes.size} 项没成功：\n" +
                r.notes.joinToString("\n") { "· $it" }
        }
    }
}

/**
 * 将「修改即另保存」产生的新文件（`<name>_PTF<N>.<ext>`）登记到内存模型、缓存与相册计数中。
 * 原文件保持原样保留；若当前正在详情页看 [sourcePath]，切换详情页指针到新图以便即时反馈。
 */
internal fun AppScreenState.registerSavedAsItem(sourcePath: String, newItem: PhotoItem, switchViewer: Boolean = true) {
    val existingIdx = photos.indexOfFirst { it.path == newItem.path }
    if (existingIdx >= 0) {
        photos[existingIdx] = newItem
    } else {
        photos.add(newItem)
    }
    val mt = runCatching { newItem.file.lastModified() }.getOrDefault(0L)
    if (mt > 0L) cacheMtime[newItem.path] = mt
    val (updatedAlbums, staleCovers) = AlbumStore.applyCoverOverrides(
        albums.map { a ->
            if (!a.isAll && a.path == newItem.dirPath) {
                val count = photos.count { it.dirPath == a.path }
                a.copy(
                    photoCount = count.coerceAtLeast(a.photoCount + if (existingIdx >= 0) 0 else 1),
                    newestMtime = maxOf(a.newestMtime, mt)
                )
            } else a
        },
        customCovers
    )
    if (staleCovers.isNotEmpty()) {
        AlbumStore.clearCovers(ctx, staleCovers)
        customCovers = AlbumStore.loadCovers(ctx)
    }
    albums = updatedAlbums
    if (switchViewer) {
        viewerPaths = viewerPaths?.map { if (it == sourcePath) newItem.path else it }
    }
    gpsOverrides.remove(sourcePath)
}

/**
 * 给单张照片写坐标。
 *
 * @param marker 写进 `GPSProcessingMethod` 的来源标记。手动设的用 `MANUAL_*`，
 *               这样详情页能显示「手动 · 地图选点」，事后也能筛出来撤回。
 */
internal fun AppScreenState.writeLocation(item: PhotoItem, geo: GeoPoint, marker: String) {
    if (gpsWorking) return
    gpsWorking = true
    // 单张不显示进度框（progressTotal = 0 是它的开关）
    progressTotal = 0
    val saveAs = isSaveAs(item)
    val idxSnapshot = photos.indexOfFirst { it.path == item.path }
    val prevItem = if (idxSnapshot >= 0) photos[idxSnapshot] else null
    // 非「另保存」模式下乐观刷新内存项与地图状态，使返回「位置修改」或上层地图时零延迟同步
    if (!saveAs && !item.isVideo && prevItem != null) {
        photos[idxSnapshot] = prevItem.copy(
            hasGps = true,
            params = prevItem.params.copy(
                lat = geo.lat,
                lon = geo.lon,
                altitude = null,
                gpsSource = marker
            )
        )
        gpsOverrides.remove(item.path)
        refreshGpsPlan()
    }
    scope.launch {
        if (saveAs) {
            if (item.isVideo) {
                gpsWorking = false
                message = "视频不支持写 GPS 位置"
                return@launch
            }
            val ioRes = withContext(Dispatchers.IO) {
                val clone = MediaTransfer.cloneForSaveAs(item.file)
                    ?: return@withContext null
                val r = GpsFixer.writeOne(ctx, clone.absolutePath, false, geo, marker)
                if (!r.ok) {
                    runCatching { clone.delete() }
                    Triple(r, null as PhotoItem?, clone)
                } else {
                    MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                    val scanned = PhotoScanner.scanFiles(
                        ctx,
                        listOf(clone to clone.extension.lowercase())
                    ).firstOrNull()
                    val createdItem = (scanned ?: item.copy(file = clone)).copy(
                        hasGps = true,
                        params = (scanned?.params ?: item.params).copy(
                            lat = geo.lat,
                            lon = geo.lon,
                            altitude = null,
                            gpsSource = marker
                        ),
                        plan = TimePlan.AUTO
                    )
                    Triple(r, createdItem, clone)
                }
            }
            gpsWorking = false
            if (ioRes == null) {
                message = "另存新文件失败"
                return@launch
            }
            val (r, createdItem, cloneFile) = ioRes
            if (r.ok && createdItem != null) {
                registerSavedAsItem(item.path, createdItem, switchViewer = (currentRoute == AppRoute.VIEWER))
                backupEpoch++
                refreshGpsPlan()
                saveCache()
                if (r.warning == null) toast("已另存为 ${cloneFile.name}")
                else message = r.warning
            } else {
                message = r.error ?: "写入失败"
            }
            return@launch
        }

        val r = withContext(Dispatchers.IO) {
            GpsFixer.writeOne(ctx, item.path, item.isVideo, geo, marker)
        }
        if (!r.ok && prevItem != null) {
            val curIdx = photos.indexOfFirst { it.path == item.path }
            if (curIdx >= 0) photos[curIdx] = prevItem
            refreshGpsPlan()
        } else if (r.ok && prevItem == null) {
            val curIdx = photos.indexOfFirst { it.path == item.path }
            if (curIdx >= 0) {
                photos[curIdx] = photos[curIdx].copy(
                    hasGps = true,
                    params = photos[curIdx].params.copy(
                        lat = geo.lat,
                        lon = geo.lon,
                        altitude = null,
                        gpsSource = marker
                    )
                )
            }
            gpsOverrides.remove(item.path)
            refreshGpsPlan()
        }
        gpsWorking = false
        if (r.ok) backupEpoch++
        saveCache()
        if (r.ok && r.warning == null) {
            toast("已写入位置")
        } else {
            // 有警告（比如文件修改时间没保住）就把原文说出来，别笼统说"已写入"
            message = if (r.ok) (r.warning ?: "已写入位置") else "写入失败"
        }
    }
}

/**
 * 给一批照片写**同一个**坐标。
 *
 * 用途是逐条预览里把识别成连拍的那几张一次设成一处：逐张点开地图选同一个点太蠢了。
 * 走 [GpsFixer.writeOne] 而不是批量 apply —— 批量接口的 marker 由 `Fix.source` 决定，
 * 而这里要的是明确的手动标记 `MANUAL_PICK`，语义不能被推断来源污染。
 */
internal fun AppScreenState.writeBatchLocation(items: List<PhotoItem>, geo: GeoPoint) {
    if (gpsWorking) return
    val list = items.filter { !it.isVideo }
    if (list.isEmpty()) {
        message = "视频不支持写 GPS 位置"
        return
    }
    val allSaveAs = list.all { isSaveAs(it) }
    gpsWorking = true
    progressTitle = "正在设置同一位置"
    progressDone = 0
    progressTotal = list.size
    scope.launch {
        var ok = 0
        var firstError: String? = null
        for ((i, item) in list.withIndex()) {
            val itemSaveAs = isSaveAs(item)
            if (itemSaveAs) {
                val created = withContext(Dispatchers.IO) {
                    val clone = MediaTransfer.cloneForSaveAs(item.file)
                        ?: return@withContext (GpsFixer.SingleResult(false, "另存新文件失败", null) to null)
                    val r = GpsFixer.writeOne(ctx, clone.absolutePath, false, geo, "MANUAL_PICK")
                    if (!r.ok) {
                        runCatching { clone.delete() }
                        r to null
                    } else {
                        MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                        val scanned = PhotoScanner.scanFiles(
                            ctx,
                            listOf(clone to clone.extension.lowercase())
                        ).firstOrNull()
                        val newItem = (scanned ?: item.copy(file = clone)).copy(
                            hasGps = true,
                            params = (scanned?.params ?: item.params).copy(
                                lat = geo.lat,
                                lon = geo.lon,
                                altitude = null,
                                gpsSource = "MANUAL_PICK"
                            ),
                            plan = TimePlan.AUTO
                        )
                        r to newItem
                    }
                }
                val (r, newItem) = created
                if (r.ok && newItem != null) {
                    ok++
                    registerSavedAsItem(item.path, newItem, switchViewer = false)
                } else if (firstError == null) {
                    firstError = r.error
                }
            } else {
                val r = withContext(Dispatchers.IO) {
                    GpsFixer.writeOne(ctx, item.path, item.isVideo, geo, "MANUAL_PICK")
                }
                if (r.ok) {
                    ok++
                    val idx = photos.indexOfFirst { it.path == item.path }
                    if (idx >= 0) {
                        photos[idx] = photos[idx].copy(
                            hasGps = true,
                            params = photos[idx].params.copy(
                                lat = geo.lat,
                                lon = geo.lon,
                                altitude = null,
                                gpsSource = "MANUAL_PICK"
                            )
                        )
                    }
                    // 手动值已经落盘，地图上那份临时调整作废，免得覆盖回旧点
                    gpsOverrides.remove(item.path)
                } else if (firstError == null) {
                    firstError = r.error
                }
            }
            progressDone = i + 1
        }
        gpsWorking = false
        positionBatch = null
        if (ok > 0) backupEpoch++
        refreshGpsPlan()
        saveCache()
        message = when {
            ok == list.size && allSaveAs -> "已为 $ok 张另存并设置相同位置"
            ok == list.size -> "已为 $ok 张设置相同位置"
            ok == 0 -> "写入失败：${firstError ?: "未知原因"}"
            else -> "已设置 $ok / ${list.size} 张，其余失败"
        }
    }
}

/**
 * 逐条预览多选后「设为各自对应」：按每张照片自身的推断或草稿位置分别写入。
 */
internal fun AppScreenState.writeEachOwnLocation(items: List<PhotoItem>) {
    if (gpsWorking) return
    val plan = gpsPlan ?: buildGpsPlan(gpsParams)
    val candidates = items.filter { !it.isVideo }
    val targets = candidates.mapNotNull { item ->
        val ov = gpsOverrides[item.path]?.takeIf { it.isValid }
        val fix = plan.byKey[item.path]
        val geo = ov ?: fix?.geo?.takeIf { it.isValid && fix.source.isInferred } ?: return@mapNotNull null
        val marker = when {
            ov != null -> "MANUAL_PICK"
            fix != null && !fix.source.isLow ->
                fix.source.tag + (fix.accuracyMeters?.let { ";ACC=" + it.roundToInt() } ?: "")
            else -> "MANUAL_PICK"
        }
        Triple(item, geo, marker)
    }
    if (targets.isEmpty()) {
        toast("所选项暂无可用的各自对应位置")
        return
    }
    val allSaveAs = targets.all { (item, _, _) -> isSaveAs(item) }
    val skipped = candidates.size - targets.size
    gpsWorking = true
    progressTitle = "正在设置各自对应位置"
    progressDone = 0
    progressTotal = targets.size
    scope.launch {
        var ok = 0
        var firstError: String? = null
        for ((i, entry) in targets.withIndex()) {
            val (item, geo, marker) = entry
            if (isSaveAs(item)) {
                val created = withContext(Dispatchers.IO) {
                    val clone = MediaTransfer.cloneForSaveAs(item.file)
                        ?: return@withContext (GpsFixer.SingleResult(false, "另存新文件失败", null) to null)
                    val r = GpsFixer.writeOne(ctx, clone.absolutePath, false, geo, marker)
                    if (!r.ok) {
                        runCatching { clone.delete() }
                        r to null
                    } else {
                        MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                        val scanned = PhotoScanner.scanFiles(
                            ctx,
                            listOf(clone to clone.extension.lowercase())
                        ).firstOrNull()
                        val newItem = (scanned ?: item.copy(file = clone)).copy(
                            hasGps = true,
                            params = (scanned?.params ?: item.params).copy(
                                lat = geo.lat,
                                lon = geo.lon,
                                altitude = null,
                                gpsSource = marker
                            ),
                            plan = TimePlan.AUTO
                        )
                        r to newItem
                    }
                }
                val (r, newItem) = created
                if (r.ok && newItem != null) {
                    ok++
                    registerSavedAsItem(item.path, newItem, switchViewer = false)
                } else if (firstError == null) {
                    firstError = r.error
                }
            } else {
                val r = withContext(Dispatchers.IO) {
                    GpsFixer.writeOne(ctx, item.path, item.isVideo, geo, marker)
                }
                if (r.ok) {
                    ok++
                    val idx = photos.indexOfFirst { it.path == item.path }
                    if (idx >= 0) {
                        photos[idx] = photos[idx].copy(
                            hasGps = true,
                            params = photos[idx].params.copy(
                                lat = geo.lat,
                                lon = geo.lon,
                                altitude = null,
                                gpsSource = marker
                            )
                        )
                    }
                    gpsOverrides.remove(item.path)
                } else if (firstError == null) {
                    firstError = r.error
                }
            }
            progressDone = i + 1
        }
        gpsWorking = false
        if (ok > 0) backupEpoch++
        refreshGpsPlan()
        saveCache()
        message = when {
            ok == targets.size && skipped == 0 ->
                if (allSaveAs) "已为 $ok 张另存并设置各自对应位置" else "已为 $ok 张设置各自对应位置"
            ok == targets.size -> "已为 $ok 张设置各自对应位置（$skipped 张无对应位置已跳过）"
            ok == 0 -> "写入失败：${firstError ?: "未知原因"}"
            else -> "已设置 $ok / ${targets.size} 张，其余失败"
        }
    }
}

/**
 * 清空一张照片的位置。
 *
 * 只清**本 app 写进去的**（推断 / 手动）：原图坐标是相机记录的事实，删了没法恢复。
 * 这个判断放在这里而不是界面里，免得详情页「显示按钮」和这里「实际执行」两处条件漂移。
 */
internal fun AppScreenState.runClearLocation(item: PhotoItem) {
    if (item.isVideo) {
        message = "视频里没有可清除的位置"
        return
    }
    if (item.params.gpsSourceLabel == null) {
        message = "这是照片原生位置，不可清除。\n" +
            "只可清除本应用写入的位置信息"
        return
    }
    if (gpsWorking) return
    val saveAs = isSaveAs(item)
    gpsWorking = true
    scope.launch {
        if (saveAs) {
            val ioRes = withContext(Dispatchers.IO) {
                val clone = MediaTransfer.cloneForSaveAs(item.file)
                    ?: return@withContext null
                val r = GpsFixer.clearOne(ctx, clone.absolutePath, item.isVideo)
                if (!r.ok) {
                    runCatching { clone.delete() }
                    Triple(r, null as PhotoItem?, clone)
                } else {
                    MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                    val scanned = PhotoScanner.scanFiles(
                        ctx,
                        listOf(clone to clone.extension.lowercase())
                    ).firstOrNull()
                    val newItem = (scanned ?: item.copy(file = clone)).copy(
                        hasGps = false,
                        params = (scanned?.params ?: item.params).copy(
                            lat = null,
                            lon = null,
                            altitude = null,
                            gpsSource = null
                        ),
                        plan = TimePlan.AUTO
                    )
                    Triple(r, newItem, clone)
                }
            }
            gpsWorking = false
            clearLocPending = null
            if (ioRes == null) {
                message = "另存新文件失败"
                return@launch
            }
            val (r, newItem, cloneFile) = ioRes
            if (r.ok && newItem != null) {
                registerSavedAsItem(item.path, newItem, switchViewer = (currentRoute == AppRoute.VIEWER))
                refreshGpsPlan()
                backupEpoch++
                saveCache()
                if (r.warning == null) toast("已另存为 ${cloneFile.name}")
                else message = r.warning
            } else {
                message = r.error ?: "位置清除失败"
            }
            return@launch
        }

        val r = withContext(Dispatchers.IO) {
            GpsFixer.clearOne(ctx, item.path, item.isVideo)
        }
        if (r.ok) {
            val idx = photos.indexOfFirst { it.path == item.path }
            if (idx >= 0) {
                photos[idx] = photos[idx].copy(
                    hasGps = false,
                    params = photos[idx].params.copy(
                        lat = null,
                        lon = null,
                        altitude = null,
                        gpsSource = null
                    )
                )
            }
            // 补全面板的计划是按「谁有坐标」算的，这张刚变成没坐标，旧计划作废后重算
            refreshGpsPlan()
            // 手动拖出来的位置也跟着作废：锚点都变了，那个调整不再有意义
            gpsOverrides.remove(item.path)
            backupEpoch++
        }
        gpsWorking = false
        clearLocPending = null
        if (r.ok && r.warning == null) {
            toast("已清空位置")
        } else {
            message = if (r.ok) (r.warning ?: "已清除位置") else "位置清除失败"
        }
    }
}

/**
 * 还原一张照片的原生位置：将备份里的原生坐标、海拔与来源标记写回文件；
 * 若照片仅有位置与备份不同，同时移除备份标记（保留内嵌评论）。
 */
internal fun AppScreenState.runRestoreLocation(item: PhotoItem) {
    if (item.isVideo) {
        message = "视频不支持还原位置"
        return
    }
    if (gpsWorking || applying) return
    val saveAs = isSaveAs(item)
    gpsWorking = true
    scope.launch {
        if (saveAs) {
            val ioRes = withContext(Dispatchers.IO) {
                val clone = MediaTransfer.cloneForSaveAs(item.file)
                    ?: return@withContext null
                val r = GpsFixer.restoreLocation(ctx, clone.absolutePath, item.isVideo)
                if (!r.ok || r.geo == null) {
                    runCatching { clone.delete() }
                    Triple(r, null as PhotoItem?, clone)
                } else {
                    MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                    val scanned = PhotoScanner.scanFiles(
                        ctx,
                        listOf(clone to clone.extension.lowercase())
                    ).firstOrNull()
                    val newItem = (scanned ?: item.copy(file = clone)).copy(
                        hasGps = true,
                        params = (scanned?.params ?: item.params).copy(
                            lat = r.geo.lat,
                            lon = r.geo.lon,
                            altitude = r.altitudeText,
                            gpsSource = r.marker
                        ),
                        plan = TimePlan.AUTO
                    )
                    Triple(r, newItem, clone)
                }
            }
            gpsWorking = false
            restoreLocPending = null
            if (ioRes == null) {
                message = "另存新文件失败"
                return@launch
            }
            val (r, newItem, cloneFile) = ioRes
            if (r.ok && newItem != null) {
                registerSavedAsItem(item.path, newItem, switchViewer = (currentRoute == AppRoute.VIEWER))
                refreshGpsPlan()
                backupEpoch++
                saveCache()
                if (r.warning == null) toast("已另存为 ${cloneFile.name}")
                else message = r.warning
            } else {
                message = r.error ?: "位置还原失败"
            }
            return@launch
        }

        val r = withContext(Dispatchers.IO) {
            GpsFixer.restoreLocation(ctx, item.path, item.isVideo)
        }
        if (r.ok && r.geo != null) {
            val idx = photos.indexOfFirst { it.path == item.path }
            if (idx >= 0) {
                photos[idx] = photos[idx].copy(
                    hasGps = true,
                    params = photos[idx].params.copy(
                        lat = r.geo.lat,
                        lon = r.geo.lon,
                        altitude = r.altitudeText,
                        gpsSource = r.marker
                    )
                )
            }
            refreshGpsPlan()
            gpsOverrides.remove(item.path)
            backupEpoch++
            saveCache()
        }
        gpsWorking = false
        restoreLocPending = null
        if (r.ok && r.warning == null) {
            toast("已还原位置")
        } else {
            message = if (r.ok) (r.warning ?: "已还原位置") else (r.error ?: "位置还原失败")
        }
    }
}

/**
 * 一次处理本相册内本应用写入的位置（推算 / 手动）：
 * - 原图无原生位置 → 清空写入的位置信息；
 * - 备份中存有原生位置 → 读取备份并还原为原生位置（覆盖手动/推算位置）。
 */
internal fun AppScreenState.runClearPositions(items: List<PhotoItem>) {
    if (gpsWorking || items.isEmpty()) return
    // 先关确认框：否则它和进度框会叠在一起
    clearAllPending = null
    gpsWorking = true
    progressTitle = "正在清除位置"
    progressDone = 0
    progressTotal = items.size
    scope.launch {
        var clearedCount = 0
        var restoredCount = 0
        var fail = 0
        val inPlaceUpdates = ArrayList<Pair<PhotoItem, GpsFixer.ClearOrRestoreResult>>()
        val saveAsCreations = ArrayList<Pair<PhotoItem, PhotoItem>>()
        withContext(Dispatchers.IO) {
            items.forEachIndexed { i, item ->
                if (isSaveAs(item)) {
                    val clone = MediaTransfer.cloneForSaveAs(item.file)
                    if (clone == null) {
                        fail++
                    } else {
                        val r = GpsFixer.clearOrRestoreOne(ctx, clone.absolutePath, item.isVideo)
                        if (r.ok) {
                            if (r.restored) restoredCount++ else clearedCount++
                            MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                            val scanned = PhotoScanner.scanFiles(
                                ctx,
                                listOf(clone to clone.extension.lowercase())
                            ).firstOrNull()
                            val newItem = (scanned ?: item.copy(file = clone)).let { base ->
                                if (r.restored && r.geo != null) {
                                    base.copy(
                                        hasGps = true,
                                        params = base.params.copy(
                                            lat = r.geo.lat,
                                            lon = r.geo.lon,
                                            altitude = r.altitudeText,
                                            gpsSource = r.marker
                                        ),
                                        plan = TimePlan.AUTO
                                    )
                                } else {
                                    base.copy(
                                        hasGps = false,
                                        params = base.params.copy(
                                            lat = null,
                                            lon = null,
                                            altitude = null,
                                            gpsSource = null
                                        ),
                                        plan = TimePlan.AUTO
                                    )
                                }
                            }
                            saveAsCreations.add(item to newItem)
                        } else {
                            runCatching { clone.delete() }
                            fail++
                        }
                    }
                } else {
                    val r = GpsFixer.clearOrRestoreOne(ctx, item.path, item.isVideo)
                    if (r.ok) {
                        if (r.restored) restoredCount++ else clearedCount++
                        inPlaceUpdates.add(item to r)
                    } else {
                        fail++
                    }
                }
                mainHandler.post { progressDone = i + 1 }
            }
        }
        if (clearedCount + restoredCount > 0) {
            if (saveAsCreations.isNotEmpty()) {
                saveAsCreations.forEach { (origItem, newItem) ->
                    registerSavedAsItem(origItem.path, newItem, switchViewer = false)
                }
            }
            if (inPlaceUpdates.isNotEmpty()) {
                val byPath = inPlaceUpdates.associate { it.first.path to it.second }
                for (i in photos.indices) {
                    val p = photos[i]
                    val res = byPath[p.path] ?: continue
                    photos[i] = if (res.restored && res.geo != null) {
                        p.copy(
                            hasGps = true,
                            params = p.params.copy(
                                lat = res.geo.lat,
                                lon = res.geo.lon,
                                altitude = res.altitudeText,
                                gpsSource = res.marker
                            )
                        )
                    } else {
                        p.copy(
                            hasGps = false,
                            params = p.params.copy(
                                lat = null,
                                lon = null,
                                altitude = null,
                                gpsSource = null
                            )
                        )
                    }
                    gpsOverrides.remove(p.path)
                }
            }
            // 补全面板/落点预览都是按「谁有坐标」算的，刚更新完旧结果全部作废后重算
            refreshGpsPlan()
            gpsDots = null
            backupEpoch++
        }
        gpsWorking = false
        saveCache()
        progressTotal = 0
        clearAllPending = null
        if (fail == 0) {
            toast(
                when {
                    clearedCount > 0 && restoredCount > 0 ->
                        "已清除 $clearedCount 张、还原 $restoredCount 张原生位置"
                    restoredCount > 0 -> "已还原 $restoredCount 张的原生位置"
                    else -> "已清除 $clearedCount 张的位置"
                }
            )
        } else {
            message = "已处理 ${clearedCount + restoredCount} 张，失败 $fail 张"
        }
    }
}


/**
 * 落点预览的数据。
 *
 * 和「写入」共用同一份 [gpsPlan] 与同一个 [GpsCluster.Params.writeLowConfidence] 判断，
 * 预览里看到什么就写什么，不会出现「预览 117 张、实际写 108 张」。
 *
 * 定义在这里而不是更靠前，是因为它要用 [ordered] —— 相册过滤后的顺序，
 * 也就是用户此刻在屏幕上看到的那些。
 */
internal fun AppScreenState.openGpsDots() {
    val plan = gpsPlan ?: return
    val entries = ordered.mapNotNull { item ->
        val fix = plan.byKey[item.path] ?: return@mapNotNull null
        if (fix.source == GpsCluster.Source.ORIGINAL) return@mapNotNull null
        GpsDots.Entry(fix, item.exifTime)
    }
    val dots = GpsDots.of(entries)
    if (dots.isEmpty()) {
        toast("没有可预览的落点")
        return
    }
    gpsDots = dots.map { d ->
        MapDot(
            wgs = d.geo,
            title = "${d.count} 张照片",
            snippet = buildString {
                val from = d.firstTime?.format(DOT_FMT)
                val to = d.lastTime?.format(DOT_FMT)
                when {
                    from == null -> append("没有时间信息")
                    from == to -> append(from)
                    else -> append("$from → $to")
                }
                d.maxAccuracy?.let { append(" · ±${GpsCluster.describeDistance(it)}") }
                if (d.lowCount > 0) append(" · 其中 ${d.lowCount} 张低置信")
            },
            count = d.count
        )
    }
    go(AppRoute.MAP_DOTS)
}

/**
 * 打开「位置选点」：一张照片的推断依据 + 可以自己点/拖的位置。
 *
 * 详情页点「设置位置」、逐条预览点「位置选点」都走这里 ——
 * 看参考照片和决定位置本来就是同一件事，分成两页只会让人猜哪个能改。
 *
 * 返回回哪儿不用记：从详情页按进来就回详情页，从预览按进来就回预览。
 */
/**
 * 从逐条预览多选进来：给这一批在地图上选一处。
 *
 * 初始视野按「这一批第一张的推断落点 → 已有坐标 → 这一趟任意锚点」退让，
 * 所以多数情况打开就是在正确区域，点一下确认即可。
 */
internal fun AppScreenState.pushCurrentPickIfNested() {
    if (AppRoute.PICK in backStack && (positionTarget != null || positionBatch != null)) {
        pickSessionStack.add(
            PickSession(
                target = positionTarget,
                batch = positionBatch,
                modifying = positionModifying,
                nearby = positionNearby,
                auto = positionAuto,
                algo = positionAlgo,
                draft = positionDraft,
                hint = positionHint,
                evidence = gpsEvidence
            )
        )
    }
}

internal fun AppScreenState.syncPickSessionWithBackStack() {
    val pickCount = backStack.count { it == AppRoute.PICK }
    if (pickCount == 0) {
        pickSessionStack.clear()
        positionTarget = null
        positionModifying = false
        positionNearby = emptyList()
        positionBatch = null
        positionDraft = null
        gpsEvidence = null
        MapCameraMemo.clear()
    } else if (pickSessionStack.size >= pickCount) {
        var restored: PickSession? = null
        while (pickSessionStack.size >= pickCount && pickSessionStack.isNotEmpty()) {
            restored = pickSessionStack.removeAt(pickSessionStack.lastIndex)
        }
        restored?.let { prev ->
            positionTarget = prev.target
            positionBatch = prev.batch
            positionModifying = prev.modifying
            positionNearby = prev.nearby
            positionAuto = prev.auto
            positionAlgo = prev.algo
            positionDraft = prev.draft
            positionHint = prev.hint
            gpsEvidence = prev.evidence
            MapCameraMemo.clear()
            refreshOverlayHook?.invoke(gpsPlan ?: buildGpsPlan(gpsParams))
        }
    }
}

internal fun AppScreenState.openBatchPick(items: List<PhotoItem>) {
    val list = items.filter { !it.isVideo }
    if (list.isEmpty()) {
        toast("视频不支持写 GPS 位置")
        return
    }
    pushCurrentPickIfNested()
    val plan = gpsPlan ?: buildGpsPlan(gpsParams)
    val samples = gpsSamples()
    val start = list.firstNotNullOfOrNull { plan.byKey[it.path]?.geo?.takeIf { g -> g.isValid } }
        ?: list.firstNotNullOfOrNull { item ->
            item.params.lat?.let { la ->
                item.params.lon?.let { lo -> GeoPoint(la, lo) }
            }
        }
        ?: samples.firstNotNullOfOrNull { it.geo }
    val batchTimeText = list.firstNotNullOfOrNull { it.displayTime }
        ?.format(PICK_TIME_FMT)
        ?.let { "$it · 共 ${list.size} 张" }
        ?: "已选 ${list.size} 张 · 同一地点"
    positionTarget = null
    positionModifying = false
    positionNearby = emptyList()
    positionBatch = list
    positionAuto = start
    positionAlgo = null
    positionDraft = start
    positionHint = start
    gpsEvidence = GpsEvidence.forBatch(
        targetKeys = list.map { it.path },
        name = "已选 ${list.size} 张",
        samples = samples,
        plan = plan,
        params = gpsParams,
        timeText = batchTimeText
    )
    go(AppRoute.PICK)
}

internal fun AppScreenState.openPickPosition(item: PhotoItem, modifyLocation: Boolean = false) {
    if (item.isVideo) {
        toast("视频不参与位置推算")
        return
    }
    pushCurrentPickIfNested()
    val plan = gpsPlan ?: buildGpsPlan(gpsParams)
    val fix = plan.byKey[item.path]
    // 已经有坐标的（原图 / 之前写过）也允许进来：手改往往比自动推断准
    val existing = item.params.lat?.let { la ->
        item.params.lon?.let { lo -> GeoPoint(la, lo) }
    }?.takeIf { it.isValid }
    // 算法值：只有「推断出来的坐标」才算，原图坐标不是推断结果
    val algo = fix?.geo?.takeIf { it.isValid }?.takeIf { fix?.source?.isInferred == true }
    // 修改位置时定位针默认落在待修改照片当前坐标；添加位置时保留草稿优先
    val auto = if (modifyLocation) (existing ?: algo) else (gpsOverrides[item.path] ?: existing ?: algo)
    val samples = gpsSamples()

    // 切入单张修改/选点时必须显式清空 positionBatch，避免沿用下层批量选点会话的列表
    positionBatch = null
    positionTarget = item
    positionModifying = modifyLocation
    positionNearby = if (modifyLocation) buildPinNearby(item, pinNearbyMaxTotal) else emptyList()
    positionAuto = auto
    positionAlgo = algo
    positionDraft = auto
    // 什么都没有的时候，至少把视野落在这一趟旅行经过的地方
    positionHint = if (auto == null) samples.firstNotNullOfOrNull { it.geo } else null
    gpsEvidence = if (!modifyLocation && fix != null && fix.source != GpsCluster.Source.ORIGINAL) {
        GpsEvidence.of(
            targetKey = item.path,
            name = item.name,
            samples = samples,
            plan = plan,
            params = gpsParams,
            writeLow = false,
            override = gpsOverrides[item.path]
        )
    } else {
        null
    }
    // 地图页自己会随导航进入；这里只把「要画什么」准备好
    go(AppRoute.PICK)
}

/** 同步更新「拍摄位置」与「修改位置」共用的前后邻近位置数量上限及当前已打开界面的邻近列表 */
internal fun AppScreenState.updateSharedPinNearbyMax(nextX: Int) {
    pinNearbyMaxTotal = nextX
    mapPin?.let { curPin ->
        val src = curPin.path?.let { pPath ->
            photos.firstOrNull { it.path == pPath } ?: albumPhotos.firstOrNull { it.path == pPath }
        }
        if (src != null) {
            mapPin = curPin.copy(nearby = buildPinNearby(src, nextX))
        }
    }
    val posTarget = positionTarget
    if (positionModifying && posTarget != null) {
        positionNearby = buildPinNearby(posTarget, nextX)
    }
}

internal fun AppScreenState.runRefreshOverlayHook(currentPlan: GpsCluster.Plan?) {
    mapPin?.let { curPin ->
        val src = curPin.path?.let { pPath ->
            photos.firstOrNull { it.path == pPath } ?: albumPhotos.firstOrNull { it.path == pPath }
        }
        if (src != null) {
            val lat = src.params.lat
            val lon = src.params.lon
            val updatedGeo = if (lat != null && lon != null) GeoPoint(lat, lon).takeIf { it.isValid } else null
            mapPin = curPin.copy(
                wgs = updatedGeo ?: curPin.wgs,
                nearby = buildPinNearby(src, pinNearbyMaxTotal)
            )
        }
    }
    val activePlan = currentPlan ?: gpsPlan
    val samples = gpsSamples()
    val curBatch = positionBatch
    if (curBatch != null && activePlan != null) {
        val freshBatch = curBatch.map { b -> photos.firstOrNull { it.path == b.path } ?: b }
        positionBatch = freshBatch
        val batchTimeText = freshBatch.firstNotNullOfOrNull { it.displayTime }
            ?.format(PICK_TIME_FMT)
            ?.let { "$it · 共 ${freshBatch.size} 张" }
            ?: "已选 ${freshBatch.size} 张 · 同一地点"
        val nextBatchAuto = freshBatch.firstNotNullOfOrNull {
            activePlan.byKey[it.path]?.geo?.takeIf { g -> g.isValid }
        } ?: freshBatch.firstNotNullOfOrNull { item ->
            item.params.lat?.let { la ->
                item.params.lon?.let { lo -> GeoPoint(la, lo) }
            }?.takeIf { g -> g.isValid }
        } ?: samples.firstNotNullOfOrNull { it.geo }
        if (positionDraft == null || positionDraft == positionAuto) {
            positionDraft = nextBatchAuto
        }
        positionAuto = nextBatchAuto
        gpsEvidence = GpsEvidence.forBatch(
            targetKeys = freshBatch.map { it.path },
            name = "已选 ${freshBatch.size} 张",
            samples = samples,
            plan = activePlan,
            params = gpsParams,
            timeText = batchTimeText
        )
    }
    val curTarget = positionTarget
    if (curTarget != null) {
        val freshTarget = photos.firstOrNull { it.path == curTarget.path } ?: curTarget
        positionTarget = freshTarget
        if (positionModifying) {
            positionNearby = buildPinNearby(freshTarget, pinNearbyMaxTotal)
        }
        if (activePlan != null) {
            val fix = activePlan.byKey[freshTarget.path]
            val existing = freshTarget.params.lat?.let { la ->
                freshTarget.params.lon?.let { lo -> GeoPoint(la, lo) }
            }?.takeIf { it.isValid }
            val nextAlgo = fix?.geo?.takeIf { it.isValid && fix.source.isInferred }
            val nextAuto = if (positionModifying) {
                existing ?: nextAlgo
            } else {
                gpsOverrides[freshTarget.path] ?: existing ?: nextAlgo
            }
            val wasAtAuto = positionDraft == null || positionDraft == positionAuto
            if (wasAtAuto) positionDraft = nextAuto
            positionAlgo = nextAlgo
            positionAuto = nextAuto
            gpsEvidence = if (!positionModifying && fix != null && fix.source != GpsCluster.Source.ORIGINAL) {
                val manualDraft = if (positionDraft != nextAuto) positionDraft else gpsOverrides[freshTarget.path]
                GpsEvidence.of(
                    targetKey = freshTarget.path,
                    name = freshTarget.name,
                    samples = samples,
                    plan = activePlan,
                    params = gpsParams,
                    writeLow = false,
                    override = manualDraft
                )
            } else null
        }
    }
    if (pickSessionStack.isNotEmpty() && activePlan != null) {
        for (i in pickSessionStack.indices) {
            val s = pickSessionStack[i]
            val nextBatch = s.batch?.map { b -> photos.firstOrNull { it.path == b.path } ?: b }
            val nextTarget = s.target?.let { t -> photos.firstOrNull { it.path == t.path } ?: t }
            val nextNearby = if (s.modifying && nextTarget != null) {
                buildPinNearby(nextTarget, pinNearbyMaxTotal)
            } else s.nearby
            var nextAuto = s.auto
            var nextAlgo = s.algo
            var nextDraft = s.draft
            val nextEvidence = when {
                nextBatch != null -> {
                    val bt = nextBatch.firstNotNullOfOrNull { it.displayTime }
                        ?.format(PICK_TIME_FMT)
                        ?.let { "$it · 共 ${nextBatch.size} 张" }
                        ?: "已选 ${nextBatch.size} 张 · 同一地点"
                    val ba = nextBatch.firstNotNullOfOrNull {
                        activePlan.byKey[it.path]?.geo?.takeIf { g -> g.isValid }
                    } ?: nextBatch.firstNotNullOfOrNull { item ->
                        item.params.lat?.let { la ->
                            item.params.lon?.let { lo -> GeoPoint(la, lo) }
                        }?.takeIf { g -> g.isValid }
                    } ?: samples.firstNotNullOfOrNull { it.geo }
                    if (s.draft == null || s.draft == s.auto) nextDraft = ba
                    nextAuto = ba
                    GpsEvidence.forBatch(
                        targetKeys = nextBatch.map { it.path },
                        name = "已选 ${nextBatch.size} 张",
                        samples = samples,
                        plan = activePlan,
                        params = gpsParams,
                        timeText = bt
                    )
                }
                nextTarget != null -> {
                    val fix = activePlan.byKey[nextTarget.path]
                    val existing = nextTarget.params.lat?.let { la ->
                        nextTarget.params.lon?.let { lo -> GeoPoint(la, lo) }
                    }?.takeIf { it.isValid }
                    nextAlgo = fix?.geo?.takeIf { it.isValid && fix.source.isInferred }
                    nextAuto = if (s.modifying) {
                        existing ?: nextAlgo
                    } else {
                        gpsOverrides[nextTarget.path] ?: existing ?: nextAlgo
                    }
                    if (s.draft == null || s.draft == s.auto) nextDraft = nextAuto
                    if (!s.modifying && fix != null && fix.source != GpsCluster.Source.ORIGINAL) {
                        val manualDraft = if (nextDraft != nextAuto) nextDraft else gpsOverrides[nextTarget.path]
                        GpsEvidence.of(
                            targetKey = nextTarget.path,
                            name = nextTarget.name,
                            samples = samples,
                            plan = activePlan,
                            params = gpsParams,
                            writeLow = false,
                            override = manualDraft
                        )
                    } else null
                }
                else -> s.evidence
            }
            pickSessionStack[i] = s.copy(
                target = nextTarget,
                batch = nextBatch,
                nearby = nextNearby,
                auto = nextAuto,
                algo = nextAlgo,
                draft = nextDraft,
                evidence = nextEvidence
            )
        }
    }
}

/**
 * 点核对地图或足迹上的缩略图 → 打开那张照片的详情。
 *
 * 浏览集合取**全部带位置的照片**，并严格按拍摄时间从早到晚（左 → 右）排列：
 * 往左滑就是上一张最近的带位置照片，往右滑就是下一张最近的带位置照片，
 * 方便顺着时间轴查看参考照片前后的地理位置。
 */
internal fun AppScreenState.openPhotoFromEvidence(key: String) {
    val pool = when {
        photos.any { it.path == key } -> photos.toList()
        albumPhotos.any { it.path == key } -> albumPhotos
        else -> ordered
    }
    val gpsList = pool.filter { item ->
        item.path == key || (
            !item.isVideo && (
                (item.params.lat != null && item.params.lon != null &&
                    GeoPoint(item.params.lat, item.params.lon).isValid) ||
                    gpsOverrides[item.path]?.isValid == true
                )
            )
    }.sortedWith(
        Comparator<PhotoItem> { a, b ->
            val ea = GpsCluster.epochSecondOf(a.exifTime, a.params.offsetOriginal)
                ?: a.displayTime?.let { GpsCluster.epochSecondOf(it, null) }
            val eb = GpsCluster.epochSecondOf(b.exifTime, b.params.offsetOriginal)
                ?: b.displayTime?.let { GpsCluster.epochSecondOf(it, null) }
            when {
                ea == null && eb == null -> 0
                ea == null -> 1
                eb == null -> -1
                else -> ea.compareTo(eb)
            }
        }.thenComparing { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
            .thenComparing { a, b -> a.path.compareTo(b.path) }
    )
    val idx = gpsList.indexOfFirst { it.path == key }
    if (idx < 0) {
        toast("找不到这张照片")
        return
    }
    // 注意：**不要**清 positionTarget / gpsEvidence。
    // 详情页是压在这一页**上面**的一层，返回时这一页还要照原样渲染；
    // 清掉之后地图只剩一个孤零零的针，看起来就像「啥都没有」。
    viewerPaths = gpsList.map { it.path }
    viewerIndex = idx
    go(AppRoute.VIEWER)
}
