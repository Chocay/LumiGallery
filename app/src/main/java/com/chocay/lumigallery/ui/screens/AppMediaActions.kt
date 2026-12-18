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


internal fun AppScreenState.toggle(path: String, on: Boolean) {
    selectionState = selectionState.toggle(path, on)
}

internal fun AppScreenState.enterSelection(item: PhotoItem) {
    // 长按直接「只选中这一张」作为第 1 项：不需要再清一遍全表
    selectionState = selectionState.enterWith(item.path)
    selectionMode = true
}

internal fun AppScreenState.exitSelection() {
    selectionMode = false
    selectionState = OrderedSelection()
}

/**
 * 全选 / 全不选：**只作用于当前筛选下看得见的项**。
 * 全选时严格保持当前列表 [ordered] 原有顺序，避免之前顺手长按进多选的照片插队。
 */
internal fun AppScreenState.selectAllVisible(on: Boolean) {
    selectionState = selectionState.selectAllVisible(ordered.map { it.path }, on)
}

/**
 * 切筛选之前先把「马上要看不见的」从选中集合里摘掉。
 *
 * 不这么做的话，勾选状态会留在隐藏项上：底部计数（只数可见）和批量作用范围虽然一致，
 * 但一换回「全部」，那些幽灵选中又冒出来，用户会莫名其妙。
 */
internal fun AppScreenState.pruneSelection(next: Set<PhotoFilter>) {
    val keeping = keywordBase.asSequence()
        .filter { PhotoFilter.matchesFilters(it, next) }
        .mapTo(HashSet()) { it.path }
    selectionState = selectionState.pruneTo(keeping)
}

// ---------------------------------------------------------------- 索引 / 加载


/**
 * 把对账结果回写到「首页那份相册摘要」里。
 *
 * 相册页和首页其实是两份数据：相册页读的是 [photos]（含 EXIF、可编辑），
 * 首页读的是 [albums]（只扫目录 + 看文件 mtime）。以前只更新前者，
 * 于是别处删了照片：相册页里已经没了，首页还挂着旧封面和旧张数 —— 两个页面像在两个世界。
 *
 * 封面沿用扫描器的规则：目录里 mtime 最新的那一项。
 */
internal fun AppScreenState.withCustomCovers(list: List<AlbumEntry>, covers: Map<String, String> = customCovers): List<AlbumEntry> {
    val (updated, stale) = AlbumStore.applyCoverOverrides(list, covers)
    if (stale.isNotEmpty()) {
        AlbumStore.clearCovers(ctx, stale)
        customCovers = AlbumStore.loadCovers(ctx)
    }
    return updated
}

internal fun AppScreenState.setAlbumCover(albumPath: String, coverPath: String) {
    AlbumStore.setCover(ctx, albumPath, coverPath)
    val nextCovers = AlbumStore.loadCovers(ctx)
    customCovers = nextCovers
    albums = withCustomCovers(albums, nextCovers)
    currentAlbum = currentAlbum?.let { cur ->
        if (!cur.isAll && cur.path == albumPath) cur.copy(coverPath = coverPath) else cur
    }
    toast("已设为相册封面")
}

internal fun AppScreenState.clearAlbumCover(albumPath: String) {
    AlbumStore.clearCover(ctx, albumPath)
    val nextCovers = AlbumStore.loadCovers(ctx)
    customCovers = nextCovers
    val dirItems = photos.filter { it.dirPath == albumPath }
    val fallbackCover = dirItems.maxByOrNull { cacheMtime[it.path] ?: 0L }?.path
    albums = albums.map { a ->
        if (!a.isAll && a.path == albumPath) a.copy(coverPath = fallbackCover) else a
    }
    currentAlbum = currentAlbum?.let { cur ->
        if (!cur.isAll && cur.path == albumPath) cur.copy(coverPath = fallbackCover) else cur
    }
    toast("已恢复默认封面")
}

internal fun AppScreenState.createUserAlbum(rawName: String, parentDir: File? = null): AlbumEntry? {
    val root = File(rootPath.trim())
    val r = MediaTransfer.createAlbum(root, rawName, parentDir)
    val dir = r.dir
    if (!r.ok || dir == null) {
        toast(r.error ?: "创建相册失败")
        return null
    }
    AlbumStore.addCreatedAlbum(ctx, dir.absolutePath)
    createdAlbumDirs = AlbumStore.loadCreatedAlbums(ctx)
    completedAlbums.add(dir.absolutePath)
    val existing = albums.firstOrNull { it.path == dir.absolutePath }
    if (existing != null) return existing
    val created = AlbumEntry(
        folder = dir,
        root = root,
        photoCount = 0,
        coverPath = null,
        newestMtime = dir.lastModified().coerceAtLeast(System.currentTimeMillis())
    )
    albums = listOf(created) + albums
    toast(if (r.alreadyExists) "相册已存在" else "已创建相册「${created.name}」")
    return created
}

internal fun AppScreenState.patchAlbumMeta(targets: List<AlbumEntry>, items: List<PhotoItem>, mtimes: Map<String, Long>) {
    if (albums.isEmpty()) return
    val mixed = targets.filterNot { it.isAll }
    if (mixed.isEmpty()) return
    val byDir = items.groupBy { it.dirPath }
    val patch = HashMap<String, AlbumEntry>(mixed.size)
    mixed.forEach { t ->
        val list = byDir[t.path].orEmpty()
        var cover: String? = null
        var newest = Long.MIN_VALUE
        list.forEach { p ->
            val m = mtimes[p.path] ?: 0L
            if (m > newest) {
                newest = m
                cover = p.path
            }
        }
        patch[t.path] = t.copy(
            photoCount = list.size,
            coverPath = cover,
            newestMtime = newest.coerceAtLeast(0L)
        )
    }
    // 只换这几个字段，别整体替换：整表换会重新排序，首页卡片会在用户眼皮底下跳位置
    albums = withCustomCovers(
        albums.map { a ->
            val p = patch[a.path] ?: return@map a
            a.copy(photoCount = p.photoCount, coverPath = p.coverPath, newestMtime = p.newestMtime)
        }
    )
}

/**
 * 只替换 [dirPath] 这一本相册在内存列表与 mtime 表中的记录，绝不影响其它相册。
 * 即使某本相册因用户切换而被中途暂停，已读取的条目与 mtime 仍安全落入内存。
 */
internal fun AppScreenState.mergeAlbumSlice(
    dirPath: String,
    newItems: List<PhotoItem>,
    newMtimes: Map<String, Long>,
    completed: Boolean
) {
    val byNewPath = LinkedHashMap<String, PhotoItem>(newItems.size * 2)
    newItems.forEach { byNewPath[it.path] = it }
    val seenPaths = HashSet<String>(byNewPath.size * 2)
    val it = photos.listIterator()
    while (it.hasNext()) {
        val p = it.next()
        if (p.dirPath == dirPath) {
            val updated = byNewPath[p.path]
            if (updated == null || !seenPaths.add(p.path)) {
                if (updated == null) cacheMtime.remove(p.path)
                it.remove()
            } else {
                val mtimeUnchanged = newMtimes[p.path] == cacheMtime[p.path] &&
                    updated.sizeBytes == p.sizeBytes
                val merged = if (updated.visualSig == null && p.visualSig != null && mtimeUnchanged) {
                    updated.copy(visualSig = p.visualSig)
                } else {
                    updated
                }
                if (merged != p) {
                    it.set(merged)
                }
            }
        }
    }
    val missing = byNewPath.values.filter { it.path !in seenPaths }
    if (missing.isNotEmpty()) photos.addAll(missing)
    cacheMtime.putAll(newMtimes)
    if (completed) {
        completedAlbums.add(dirPath)
        pausedAlbumQueue.removeAll { a -> a.path == dirPath }
    }
}

/**
 * 打开或切回照片详情页时，直接重扫这一张照片的磁盘 EXIF 与修改时间。
 *
 * 即使外部软件原位改写了 EXIF 且保留文件 mtime，点开详情页或切回前台时也会刷新内存项。
 */
internal fun AppScreenState.refreshViewedPhoto(item: PhotoItem) {
    if (!refreshingPhotoPaths.add(item.path)) return
    scope.launch {
        try {
            val (exists, mtime, scanned) = withContext(Dispatchers.IO) {
                val f = File(item.path)
                if (!f.isFile) return@withContext Triple(false, 0L, null)
                val mt = runCatching { f.lastModified() }.getOrDefault(0L)
                val freshRaw = PhotoScanner.scanFiles(ctx, listOf(f to f.extension)).firstOrNull()
                Triple(true, mt, freshRaw)
            }
            val idx = photos.indexOfFirst { it.path == item.path }
            if (idx < 0) return@launch
            if (!exists) {
                photos.removeAt(idx)
                cacheMtime.remove(item.path)
                refreshGpsPlan()
                saveCache()
                return@launch
            }
            val cur = photos[idx]
            val mtimeChanged = mtime > 0L && cacheMtime[item.path] != mtime
            val preserveSig = !mtimeChanged && scanned != null && scanned.sizeBytes == cur.sizeBytes
            val freshSig = when {
                preserveSig -> cur.visualSig
                scanned != null && cur.visualSig != null -> {
                    // 文件被外部软件实际改写过：现场重算一张指纹，避免切到相似排序时突然掉到末尾
                    withContext(Dispatchers.IO) {
                        VisualFingerprint.extractMissing(ctx, listOf(scanned))[item.path]
                    }
                }
                else -> null
            }
            val fresh = scanned?.let {
                it.copy(
                    plan = if (cur.plan.manual) cur.plan else it.plan,
                    visualSig = freshSig
                )
            } ?: return@launch
            if (fresh != cur || mtimeChanged) {
                if (fresh != cur) {
                    photos[idx] = fresh
                    refreshGpsPlan()
                }
                if (mtime > 0L) cacheMtime[item.path] = mtime
                if (mtimeChanged) ImageLoader.invalidate(item.path)
                backupEpoch++
                saveCache()
            }
        } finally {
            refreshingPhotoPaths.remove(item.path)
        }
    }
}

/**
 * 按目录增量对账：
 * - 通过 [syncCtrl.mutex] + `NonCancellable` 串行收尾，切换相册时先完整保留旧相册已读进度并入队，再立即启动新相册；
 * - 流式回调实时读取 [syncCtrl.fgAlbumPath] / [syncCtrl.fgIsAll]，即使旧相册曾转为后台静默加载，用户切回它时也会立刻恢复前台流式出图；
 * - 当前相册加载完后，自动在后台续传 [pausedAlbumQueue] 及「全部照片」剩余未加载目录，且不点亮已加载完相册自己的顶栏进度条。
 */
internal fun AppScreenState.syncAlbums(
    targets: List<AlbumEntry>,
    markAllLoaded: Boolean = false,
    silent: Boolean = false,
    isAllTask: Boolean = false,
    deferUiMs: Long = 0L
) {
    if (targets.isEmpty()) return

    val prevPath = activeAlbumPath
    val targetPaths = targets.mapTo(HashSet()) { it.path }
    if (syncJob?.isActive == true && prevPath != null &&
        prevPath !in targetPaths && prevPath !in completedAlbums
    ) {
        val prevAlbum = albums.firstOrNull { it.path == prevPath } ?: albumMemo[prevPath]
        if (prevAlbum != null && !prevAlbum.isAll) {
            pausedAlbumQueue.removeAll { it.path == prevPath }
            pausedAlbumQueue.add(0, prevAlbum)
        }
    }

    syncJob?.cancel()
    val mySeq = syncSeq.incrementAndGet()
    val stale = { syncSeq.get() != mySeq }
    val firstNonAll = targets.firstOrNull { !it.isAll }?.path
    activeAlbumPath = firstNonAll
    progressAlbumPath = if (firstNonAll != null && (!silent || firstNonAll !in completedAlbums)) {
        firstNonAll
    } else {
        null
    }
    activeIsAllSync = isAllTask
    if (!silent) loadingAlbum = true

    val uiReadyAt = if (deferUiMs > 0L) SystemClock.uptimeMillis() + deferUiMs else 0L
    syncJob = scope.launch {
        try {
            var totalRead = 0
            val isSingle = targets.size == 1 && !targets[0].isAll

            withContext(Dispatchers.IO) {
                syncCtrl.mutex.withLock {
                    if (stale()) return@withLock
                    // 在上一轮彻底提交完部分进度并释放 mutex 后，再采集最新内存快照
                    val (snapshot, stamps) = withContext(Dispatchers.Main.immediate) {
                        photos.toList() to HashMap(cacheMtime)
                    }
                    val byDir = snapshot.groupBy { it.dirPath }

                    for (album in targets) {
                        if (stale()) break
                        val dir = album.path
                        val showDirUpfront = !silent || dir !in completedAlbums
                        withContext(Dispatchers.Main.immediate) {
                            if (!stale()) {
                                activeAlbumPath = dir
                                progressAlbumPath = if (showDirUpfront) dir else null
                            }
                        }
                        val knownInDir = (byDir[dir].orEmpty()).mapTo(HashSet()) { it.path }
                        val deferredItems = ArrayList<PhotoItem>()
                        fun postItemsToUi(itemsToPost: List<PhotoItem>) {
                            if (itemsToPost.isEmpty() || stale()) return
                            mainHandler.post {
                                if (stale()) return@post
                                val curHave = HashSet<String>(photos.size * 2)
                                for (p in photos) {
                                    curHave.add(p.path)
                                }
                                val add = itemsToPost.filter { curHave.add(it.path) }
                                if (add.isNotEmpty()) {
                                    photos.addAll(add)
                                    add.forEach { item ->
                                        val m = runCatching { item.file.lastModified() }.getOrDefault(0L)
                                        if (m > 0L) cacheMtime[item.path] = m
                                    }
                                }
                            }
                        }
                        val res = PhotoSync.syncSingleAlbum(
                            ctx = ctx,
                            album = album,
                            albumExisting = byDir[dir].orEmpty(),
                            mtimes = stamps,
                            newestFirst = newestFirst,
                            onHasWork = {
                                if (!stale()) {
                                    mainHandler.post {
                                        if (!stale()) progressAlbumPath = dir
                                    }
                                }
                            },
                            onItems = { batch ->
                                val visibleNow = syncCtrl.fgIsAll || syncCtrl.fgAlbumPath == dir
                                if (visibleNow && !stale()) {
                                    val freshBatch = batch.filter { knownInDir.add(it.path) }
                                    if (freshBatch.isNotEmpty()) {
                                        if (uiReadyAt > 0L && SystemClock.uptimeMillis() < uiReadyAt) {
                                            synchronized(deferredItems) {
                                                deferredItems.addAll(freshBatch)
                                            }
                                        } else {
                                            val merged = synchronized(deferredItems) {
                                                if (deferredItems.isEmpty()) freshBatch
                                                else {
                                                    val all = ArrayList<PhotoItem>(deferredItems.size + freshBatch.size)
                                                    all.addAll(deferredItems)
                                                    all.addAll(freshBatch)
                                                    deferredItems.clear()
                                                    all
                                                }
                                            }
                                            postItemsToUi(merged)
                                        }
                                    }
                                }
                            },
                            shouldStop = stale
                        )
                        if (uiReadyAt > 0L) {
                            val remainMs = uiReadyAt - SystemClock.uptimeMillis()
                            if (remainMs > 0L && !stale()) {
                                delay(remainMs)
                            }
                        }
                        synchronized(deferredItems) {
                            deferredItems.clear()
                        }
                        totalRead += res.readCount
                        // 必须用 NonCancellable 等待提交完成后才释放 mutex，保证下一轮立即可见全部已读进度
                        withContext(NonCancellable + Dispatchers.Main.immediate) {
                            mergeAlbumSlice(dir, res.items, res.mtimes, res.completed)
                            if (res.completed) {
                                patchAlbumMeta(listOf(album), res.items, res.mtimes)
                            }
                        }
                        if (!res.completed) break
                    }
                }
            }

            if (stale()) return@launch
            activeAlbumPath = null
            progressAlbumPath = null
            activeIsAllSync = false
            loadingAlbum = false

            val allDone = albums.isNotEmpty() && albums.all { it.path in completedAlbums }
            if (markAllLoaded || allDone) {
                loadedAll = true
                wantLoadAll = false
            }
            if (!silent) {
                val curCount = if (isSingle) {
                    val p = targets[0].path
                    photos.count { it.dirPath == p }
                } else {
                    photos.size
                }
                indexInfo = if (totalRead > 0) {
                    "$curCount 项（重读 $totalRead）"
                } else {
                    "「${currentAlbum?.name ?: "全部照片"}」$curCount 项"
                }
            }
            saveCache()

            // 优先后台续传之前被切换打断的相册；若曾开启过「全部照片」，接着补齐剩余未加载相册
            pausedAlbumQueue.removeAll { it.path in completedAlbums }
            val resumeSingle = pausedAlbumQueue.firstOrNull()
            when {
                resumeSingle != null -> {
                    pausedAlbumQueue.remove(resumeSingle)
                    syncAlbums(listOf(resumeSingle), silent = true)
                }
                wantLoadAll && !loadedAll -> {
                    val remaining = albums.filter { it.path !in completedAlbums }
                    if (remaining.isNotEmpty()) {
                        syncAlbums(remaining, markAllLoaded = true, silent = true, isAllTask = true)
                    } else {
                        loadedAll = true
                        wantLoadAll = false
                    }
                }
            }
        } finally {
            if (syncSeq.get() == mySeq) {
                loadingAlbum = false
                activeAlbumPath = null
                progressAlbumPath = null
                activeIsAllSync = false
            }
        }
    }
}

internal fun AppScreenState.openCoverPicker(album: AlbumEntry) {
    if (album.isAll) return
    coverPickerAlbum = album
    if (album.path !in completedAlbums) {
        syncAlbums(listOf(album), silent = false)
    }
}

/**
 * 只重扫「目录 / 张数 / 封面」，不动已加载的照片、也不动当前相册。
 */
internal fun AppScreenState.refreshAlbumIndex() {
    if (!hasAccess || indexing || albumScanBusy || activeAlbumPath != null) return
    albumScanBusy = true
    scope.launch {
        try {
            val root = File(rootPath.trim())
            val res = withCustomCovers(
                withContext(Dispatchers.IO) { PhotoScanner.scanAlbums(root, createdAlbumDirs) }
            )
            if (!indexing && (albums.isEmpty() || res != albums)) albums = res
        } finally {
            albumScanBusy = false
        }
    }
}

/**
 * 导出所有照片的拍摄时间与位置坐标 CSV，用于定位补全算法分析调优。
 * 若有相册尚未扫描过，先按目录增量补扫完毕再一次性导出。
 */
internal fun AppScreenState.exportAllLocationSamples(fields: Set<LocationSampleExport.ExportField> = selectedExportFields) {
    if (!hasAccess) {
        toast("请先授予文件访问权限")
        return
    }
    if (exportingSamples) return
    exportingSamples = true
    scope.launch {
        try {
            // 若当前已有后台对账任务，先让出 mutex 避免读写冲突
            syncSeq.incrementAndGet()
            syncJob?.cancel()
            activeAlbumPath = null
            progressAlbumPath = null
            loadingAlbum = false

            val allAlbums = withContext(Dispatchers.IO) {
                if (albums.isNotEmpty()) albums
                else PhotoScanner.scanAlbums(File(rootPath.trim()))
            }
            if (albums.isEmpty() && allAlbums.isNotEmpty()) {
                albums = allAlbums
                indexed = true
            }

            val todoAlbums = allAlbums.filter { it.path !in completedAlbums }
            if (todoAlbums.isNotEmpty()) {
                progressTitle = "正在整理全部照片"
                progressDone = 0
                progressTotal = todoAlbums.size
            }

            withContext(Dispatchers.IO) {
                syncCtrl.mutex.withLock {
                    val (snapshot, stamps) = withContext(Dispatchers.Main.immediate) {
                        photos.toList() to HashMap(cacheMtime)
                    }
                    val byDir = snapshot.groupBy { it.dirPath }
                    todoAlbums.forEachIndexed { idx, album ->
                        val dir = album.path
                        val res = PhotoSync.syncSingleAlbum(
                            ctx = ctx,
                            album = album,
                            albumExisting = byDir[dir].orEmpty(),
                            mtimes = stamps,
                            newestFirst = newestFirst
                        )
                        withContext(NonCancellable + Dispatchers.Main.immediate) {
                            mergeAlbumSlice(dir, res.items, res.mtimes, res.completed)
                            if (res.completed) patchAlbumMeta(listOf(album), res.items, res.mtimes)
                            progressDone = idx + 1
                        }
                    }
                }
            }
            if (todoAlbums.isNotEmpty()) {
                loadedAll = albums.isNotEmpty() && albums.all { it.path in completedAlbums }
                saveCache()
            }
            progressTotal = 0

            val allPhotos = photos.toList()
            val exportRes = withContext(Dispatchers.Default) {
                LocationSampleExport.exportCsv(allPhotos, fields)
            }
            if (exportRes.totalPhotos == 0) {
                message = "当前目录下没有可导出的照片"
                return@launch
            }
            val fileName = LocationSampleExport.fileName()
            val saved = withContext(Dispatchers.IO) {
                TrailFile.saveTextWithUri(ctx, fileName, "text/csv", exportRes.csv)
            }
            if (saved == null) {
                message = "导出失败，无法写入下载目录"
            } else {
                exportedSampleNotice = exportRes to saved
            }
        } finally {
            exportingSamples = false
            progressTotal = 0
        }
    }
}

/**
 * 重建「相册列表」（只遍历文件夹，不读 EXIF）。
 *
 * @param wipePhotos 换了照片目录才需要：连缓存、缩略图、已加载的条目一起清掉
 * @param silent 后台静默重建（启动时用）：不清空相册/选择态、不转圈、全屏不该被它挡住。
 *               扫描完用真实结果替换缓存派生的那份摘要。下拉刷新/换目录走非 silent。
 */
internal fun AppScreenState.startIndex(wipePhotos: Boolean = false, silent: Boolean = false) {
    // silent 模式不置 indexing，用 albumScanBusy 兜住，避免和回前台的摘要扫描并发写 albums
    if (indexing || albumScanBusy) return
    if (silent) albumScanBusy = true
    if (!silent) {
        indexing = true
        indexInfo = "正在统计文件夹…"
        currentAlbum = null
        selectionMode = false
        selectionState = OrderedSelection()
        viewerIndex = null
        viewerPaths = null
        // 换了目录，之前拖出来的位置全部作废
        gpsOverrides.clear()
    }
    if (wipePhotos) {
        // 只在这一种情况下清：目录变了，旧条目一条都不该再用
        syncSeq.incrementAndGet()
        syncJob?.cancel()
        activeAlbumPath = null
        progressAlbumPath = null
        activeIsAllSync = false
        loadingAlbum = false
        wantLoadAll = false
        syncCtrl.fgAlbumPath = null
        syncCtrl.fgIsAll = false
        completedAlbums.clear()
        pausedAlbumQueue.clear()
        photos.clear()
        cacheMtime.clear()
        ImageLoader.clear()
        PhotoCache.clear(ctx)
    }
    // silent 模式保留已铺好的相册摘要；只有全新扫描（无缓存）才需要清
    if (!silent) albums = emptyList()
    loadedAll = false
    outcome = null
    scope.launch {
        try {
            val root = File(rootPath.trim())
            val res = withCustomCovers(
                withContext(Dispatchers.IO) {
                    PhotoScanner.scanAlbums(
                        root,
                        extraEmptyDirs = createdAlbumDirs,
                        onProgress = { dirs, files ->
                            // 静默重建不刷顶部文案，免得用户看到后台动作在跳数字
                            if (!silent) mainHandler.post { indexInfo = "已遍历 $dirs 个文件夹 / $files 个媒体…" }
                        }
                    )
                }
            )
            albums = res
            indexed = true
            indexInfo = when {
                !root.exists() -> "路径不存在：${root.absolutePath}"
                res.isEmpty() -> "该目录下没有可处理的照片或视频"
                else -> "${res.size} 个相册 · 共 ${res.sumOf { it.photoCount }} 项"
            }
            // 已加载过的目录顺手对一次账：外部删了/加了相册，回来就能看到
            val loaded = res.filter { a -> photos.any { it.dirPath == a.path } }
            if (loaded.isNotEmpty()) syncAlbums(loaded, silent = true)
        } finally {
            if (!silent) indexing = false
            if (silent) albumScanBusy = false
        }
    }
}


/**
 * 用系统文件管理器选目录（SAF `ACTION_OPEN_DOCUMENT_TREE`）。
 *
 * 这里只把 tree URI 换成**文件路径**，之后仍然走原来的直接文件访问索引链。
 * 选完自动重建相册索引 —— 设置页里不再需要「建立索引」按钮，
 * 也不再展示扫到多少相册。
 */
// 换了目录就整条索引重来：旧缓存一条都不能留，否则会拿别的目录的条目去对账
internal fun AppScreenState.switchRoot(path: String) {
    rootPath = path
    startIndex(wipePhotos = true)
}

/** 回相册列表：方向是"返回"，入场动画从左边进来 */
internal fun AppScreenState.backToAlbums() {
    similarityAnchorPath = null
    simCancelledAlbumKey = null
    navForward = false
    syncCtrl.fgAlbumPath = null
    syncCtrl.fgIsAll = false
    currentAlbum = null
}

internal fun AppScreenState.openAlbum(a: AlbumEntry) {
    similarityAnchorPath = null
    simCancelledAlbumKey = null
    if (selectionMode) exitSelection()
    // 进相册是"往里走"：相册内容从右边切入
    navForward = true
    if (keyword.isNotEmpty()) keyword = ""
    columns = MIN_COLUMNS
    currentAlbum = a
    syncCtrl.fgAlbumPath = a.path
    syncCtrl.fgIsAll = a.isAll

    if (a.isAll) {
        val allDone = albums.isNotEmpty() && albums.all { it.path in completedAlbums }
        if (allDone) {
            loadedAll = true
            wantLoadAll = false
            return
        }
        wantLoadAll = true
        // 后台已经在跑「全部照片」整批任务：只需开启前台流式显示即可，不要打断重来
        if (activeIsAllSync && syncJob?.isActive == true) {
            loadingAlbum = true
            return
        }
        val todo = albums.filter { it.path !in completedAlbums }.ifEmpty { albums }
        syncAlbums(
            todo,
            markAllLoaded = true,
            isAllTask = true,
            deferUiMs = if (photos.isEmpty()) NAV_MS.toLong() else 0L
        )
        return
    }

    // 若用户退到首页后后台正在加载 A，此时再次点进 A：不必打断重来，fgAlbumPath 已切回 A，后续批次会立即流式入网格
    if (activeAlbumPath == a.path && syncJob?.isActive == true) {
        loadingAlbum = true
        return
    }
    val cached = photos.any { it.dirPath == a.path }
    val completed = a.path in completedAlbums
    when {
        // 已完整缓存：先把结果铺出来，后台静默对账增量变化
        cached && completed -> syncAlbums(listOf(a), silent = true)
        // 首次进入，或此前后台暂停仅缓存了部分进度：IO 立刻起跑，UI 批处理避开转场动画窗口避免首帧掉帧
        else -> syncAlbums(listOf(a), deferUiMs = if (cached) 0L else NAV_MS.toLong())
    }
}

// ---------------------------------------------------------------- 下拉刷新

/** 确保 [targets] 都已具备轻量视觉指纹，缺失时后台分批提取并弹窗显示进度 */
internal fun AppScreenState.ensureVisualSigsThen(targets: List<PhotoItem>, onReady: () -> Unit) {
    val missing = targets.filter { it.visualSig == null && it.path !in failedVisualSigPaths }
    if (missing.isEmpty()) {
        onReady()
        return
    }
    simJob?.cancel()
    simAnalyzing = true
    simDone = 0
    simTotal = missing.size
    simJob = scope.launch {
        try {
            val extracted = VisualFingerprint.extractMissing(ctx, missing) { done, _ ->
                mainHandler.post { simDone = done }
            }
            for (m in missing) {
                if (m.path !in extracted) failedVisualSigPaths.add(m.path)
            }
            if (extracted.isNotEmpty()) {
                Snapshot.withMutableSnapshot {
                    for (i in photos.indices) {
                        val sig = extracted[photos[i].path] ?: continue
                        photos[i] = photos[i].copy(visualSig = sig)
                    }
                }
                saveCache()
            }
            onReady()
        } finally {
            simAnalyzing = false
            simJob = null
        }
    }
}

/** 以指定照片 [item] 为基准，把当前相册相似照片聚在一起排到最前面 */
internal fun AppScreenState.findSimilarTo(item: PhotoItem, popViewer: Boolean = false) {
    simCancelledAlbumKey = null
    val targets = if (albumPhotos.any { it.path == item.path }) albumPhotos else photos.toList()
    ensureVisualSigsThen(targets) {
        if (popViewer && backStack.lastOrNull() == AppRoute.VIEWER) {
            back()
        }
        val latest = photos.firstOrNull { it.path == item.path }
        if (latest?.visualSig == null) {
            toast("无法提取该项目的视觉特征")
            return@ensureVisualSigsThen
        }
        if (selectionMode) exitSelection()
        similarityAnchorPath = item.path
    }
}

/**
 * 换排序方向（菜单里点当前那一项）。
 *
 * 只翻方向，不重扫、不动文件：顺序是每次渲染时按 [sortKey] 现排的。
 */
internal fun AppScreenState.flipOrder() {
    similarityAnchorPath = null
    simCancelledAlbumKey = null
    newestFirst = !newestFirst
}

/** 换排序方式：全部统一默认降序 */
internal fun AppScreenState.chooseSort(key: SortKey) {
    similarityAnchorPath = null
    simCancelledAlbumKey = null
    if (key == sortKey) {
        if (key == SortKey.SIMILAR) {
            simRankEpoch++
            ensureVisualSigsThen(albumPhotos) {}
        }
        return
    }
    if (key == SortKey.SIMILAR) {
        simRankEpoch++
        ensureVisualSigsThen(albumPhotos) {
            sortKey = SortKey.SIMILAR
            newestFirst = SortKey.SIMILAR.descFirst
        }
    } else {
        sortKey = key
        newestFirst = key.descFirst
    }
}

// 在相似度排序状态下切进另一个相册，或增量扫描补入新图后，自动为该相册补算缺失的视觉指纹

/**
 * 下拉刷新：**增量对账**，不是全量重扫。
 *
 * 列一遍目录、比 mtime/大小，只有新增或改过的文件才读 EXIF —— 一万张的相册，
 * 没动过的时候就是「一次 listFiles + 一万次 stat」，几十毫秒。
 * 外部软件删了照片、改了 EXIF，这里都会反映出来。
 */
internal fun AppScreenState.refreshAlbum() {
    val a = currentAlbum ?: return
    val thisSyncing = if (a.isAll) activeAlbumPath != null else activeAlbumPath == a.path
    if (thisSyncing) return
    if (a.isAll) syncAlbums(albums, markAllLoaded = true, isAllTask = true)
    else syncAlbums(listOf(a))
}

internal fun AppScreenState.runLoadAllForGps() {
    val todo = albums.filter { it.path !in completedAlbums }
    if (todo.isNotEmpty() && !loadingAlbum && activeAlbumPath == null) {
        syncAlbums(todo, markAllLoaded = true, silent = true)
    }
}

/**
 * 通知系统相册刷新当前相册：重扫目录内全部媒体文件与已失效的旧路径记录，并在完成后同步刷新列表。
 */
internal fun AppScreenState.notifySystemAlbumRefresh() {
    val album = currentAlbum ?: return
    if (notifyingMedia || applying || renaming || transferring || deleting) return
    val targetDir = if (album.isAll) null else album.path
    val snapshotItems = photos.filter { album.isAll || it.dirPath == album.path }
    notifyingMedia = true
    progressDone = 0
    progressTotal = snapshotItems.size
    scope.launch {
        val report = withContext(Dispatchers.IO) {
            MediaRefresh.notifyAlbumMediaStore(ctx, targetDir, snapshotItems) { done, total ->
                mainHandler.post {
                    progressTotal = total
                    progressDone = done
                }
            }
        }
        notifyingMedia = false
        refreshAlbum()
        val msg = when {
            report.scannedFiles == 0 && report.cleanedStale == 0 -> "当前相册没有需要刷新的媒体"
            report.cleanedStale > 0 ->
                "已通知系统相册刷新（扫描 ${report.scannedFiles} 项，清理 ${report.cleanedStale} 条失效记录）"
            else -> "已通知系统相册刷新（扫描 ${report.scannedFiles} 项）"
        }
        toast(msg)
    }
}

// ---------------------------------------------------------------- 写入

/**
 * 把计划写进文件。
 *
 * 反馈只有两种：全成功 → toast；有失败或警告 → 弹窗列清单。
 */
internal fun AppScreenState.runApply(items: List<PhotoItem>) {
    if (applying) return
    val submittedPaths = items.mapTo(HashSet()) { it.path }
    val pairs = items.mapNotNull { p ->
        val t = targetOf(p)
        if (t.hasWork) p to t else null
    }
    // 预先过滤「已经是目标值」的项目，避免明知无需写入还弹进度框闪一下
    val actionable = pairs.filter { (p, t) ->
        !WriteDecider.decide(p, t, gpsProvided = false).skipEntirely
    }
    if (actionable.isEmpty()) {
        for (i in photos.indices) {
            if (photos[i].path in submittedPaths && !photos[i].plan.isEmpty) {
                photos[i] = photos[i].copy(plan = TimePlan.AUTO)
            }
        }
        toast(if (pairs.isEmpty()) "时间没有变化" else "已经是目标值，无需写入")
        return
    }
    val saveAsPairs = actionable.filter { (p, _) -> isSaveAs(p) }
    val inPlacePairs = actionable.filter { (p, _) -> !isSaveAs(p) }
    applying = true
    progressDone = 0
    // 单张照片写得极快，不弹进度框避免一闪而过
    progressTotal = if (actionable.size > 1) actionable.size else 0
    scope.launch {
        val allResults = ArrayList<Applier.ItemResult>(actionable.size)
        val createdItems = ArrayList<Pair<PhotoItem, PhotoItem>>(saveAsPairs.size)
        if (saveAsPairs.isNotEmpty()) {
            val clonePairs = ArrayList<Pair<PhotoItem, TargetTimes>>(saveAsPairs.size)
            val cloneOriginals = HashMap<String, PhotoItem>(saveAsPairs.size)
            val failedClones = ArrayList<Applier.ItemResult>()
            withContext(Dispatchers.IO) {
                saveAsPairs.forEach { (origItem, targetTimes) ->
                    val cloneFile = MediaTransfer.cloneForSaveAs(origItem.file)
                    if (cloneFile == null) {
                        failedClones.add(
                            Applier.ItemResult(origItem.path, origItem.name, false, "另存新文件失败", null, targetTimes)
                        )
                    } else {
                        cloneOriginals[cloneFile.absolutePath] = origItem
                        clonePairs.add(origItem.copy(file = cloneFile) to targetTimes)
                    }
                }
            }
            val rSaveAs = if (clonePairs.isNotEmpty()) {
                Applier.apply(ctx, clonePairs, false, null) { done, _ ->
                    if (actionable.size > 1) {
                        mainHandler.post { progressDone = done; progressTotal = actionable.size }
                    }
                }
            } else {
                Applier.Outcome(0, failedClones.size, failedClones)
            }
            withContext(Dispatchers.IO) {
                rSaveAs.results.forEach { res ->
                    val origItem = cloneOriginals[res.path] ?: return@forEach
                    val f = File(res.path)
                    if (!res.ok || res.unchanged) {
                        runCatching { f.delete() }
                    } else {
                        MediaRefresh.forceScan(ctx.applicationContext, res.path)
                        val scanned = PhotoScanner.scanFiles(
                            ctx,
                            listOf(f to f.extension.lowercase())
                        ).firstOrNull()
                        val finalItem = (scanned ?: origItem.copy(file = f)).copy(
                            exifTime = res.shotRead ?: res.times.shot ?: scanned?.exifTime ?: origItem.exifTime,
                            mediaModify = res.modifyRead ?: res.times.modify ?: scanned?.mediaModify ?: origItem.mediaModify,
                            plan = TimePlan.AUTO
                        )
                        createdItems.add(origItem to finalItem)
                    }
                }
            }
            allResults.addAll(failedClones)
            allResults.addAll(rSaveAs.results)
        }

        if (inPlacePairs.isNotEmpty()) {
            val baseDone = saveAsPairs.size
            val rInPlace = Applier.apply(ctx, inPlacePairs, false, null) { done, _ ->
                if (actionable.size > 1) {
                    mainHandler.post { progressDone = baseDone + done; progressTotal = actionable.size }
                }
            }
            allResults.addAll(rInPlace.results)
        }

        // 用**回读值**更新，不能用计划值；同时清除本次临时提交的 manual plan，避免后续复用残留计划
        val okByPath = allResults.filter { it.ok }.associateBy { it.path }
        for (i in photos.indices) {
            val p = photos[i]
            if (p.path !in submittedPaths && p.path !in okByPath) continue
            val hit = okByPath[p.path]
            photos[i] = if (hit != null) {
                p.copy(
                    exifTime = hit.shotRead ?: p.exifTime,
                    mediaModify = hit.modifyRead ?: (hit.times.modify ?: p.mediaModify),
                    plan = TimePlan.AUTO
                )
            } else {
                p.copy(plan = TimePlan.AUTO)
            }
        }
        createdItems.forEach { (origItem, newItem) ->
            registerSavedAsItem(origItem.path, newItem, switchViewer = (currentRoute == AppRoute.VIEWER))
        }
        applying = false
        saveCache()
        val touched = allResults.any { it.ok && !it.unchanged } || createdItems.isNotEmpty()
        if (touched) {
            backupEpoch++
            refreshGpsPlan()
        }
        val mergedOutcome = Applier.Outcome(
            ok = allResults.count { it.ok },
            fail = allResults.count { !it.ok },
            results = allResults
        )
        // 全成功只 toast：让用户为了「知道了」再点一下，纯粹是打断。
        // 有失败或警告才弹窗 —— 那类信息 toast 显示不下，也不能一闪而过。
        if (mergedOutcome.fail == 0 && mergedOutcome.warnCount == 0) {
            toast(
                when {
                    createdItems.isNotEmpty() && inPlacePairs.isEmpty() -> when {
                        createdItems.size == 1 -> "已另存为 ${createdItems.first().second.name}"
                        else -> "已另存并写入 ${createdItems.size} 项"
                    }
                    mergedOutcome.ok > 0 && mergedOutcome.unchangedCount == mergedOutcome.ok -> "已经是目标值，无需写入"
                    mergedOutcome.ok == 1 -> "时间已写入"
                    else -> "已写入 ${mergedOutcome.ok} 项"
                }
            )
        } else {
            outcome = mergedOutcome
        }
    }
}

// ---------------------------------------------------------------- 重命名

/**
 * 重命名用的时间：优先用户手动设定的拍摄时间，其次文件里现存的 EXIF / 视频头，最后才是推断值。
 * （自动模式下不能直接读 `targetOf(p).shot`，因为自动模式返回的是推断值而非 `exifTime`。）
 */
internal fun AppScreenState.nameTimeOf(p: PhotoItem): LocalDateTime? =
    TimeResolver.resolveForRename(p)

/**
 * 按模板批量改名（先按各自拍摄时间套用模板拟定主干名，再严格按勾选顺序为同名/同时间项分配序号）。
 *
 * 只动文件名：扩展名、时间、GPS、媒体库里的两列全都不碰。
 * 改完必须把内存里的 `file` 一起换掉，否则网格用旧路径取缩略图会全部变成灰块。
 */
internal fun AppScreenState.runRename(template: String, orderedPaths: List<String>? = null) {
    renameOpen = false
    if (RenameTemplate.parse(template).isFailure) {
        message = "重命名模板不可用"
        return
    }

    val currentScope = scopeItems()
    val orderedScope = if (orderedPaths != null) {
        val byPath = currentScope.associateBy { it.path }
        val explicit = orderedPaths.mapNotNull { byPath[it] }
        val seen = explicit.mapTo(HashSet(explicit.size * 2)) { it.path }
        explicit + currentScope.filter { it.path !in seen }
    } else {
        currentScope
    }

    val batchDescending = sortKey.usesGridDirectionForBatchOrder() && newestFirst
    val tasks = MediaRenamer.planTasks(
        orderedItems = orderedScope,
        template = template,
        timeOf = ::nameTimeOf,
        descendingSameBaseOrder = batchDescending
    )
    if (tasks.isNullOrEmpty()) {
        message = "这些项没有拍摄时间"
        return
    }

    if (selectionMode && orderedPaths != null && !selectionState.bySelectAll) {
        // 若用户在重命名弹窗里微调了顺序，同步反映到当前勾选顺序上
        val hidden = selectionState.paths.filter { path -> currentScope.none { it.path == path } }
        selectionState = selectionState.withOrderedPaths(hidden + orderedScope.map { it.path }, bySelectAll = false)
    }

    renaming = true
    progressDone = 0
    progressTotal = tasks.size
    scope.launch {
        val results = withContext(Dispatchers.IO) {
            MediaRenamer.Session(ctx).renameBatch(tasks) { done ->
                mainHandler.post { progressDone = done }
            }
        }

        // 成功的按映射一次性更新内存 file（用原子映射避免 A↔B 互换时 indexOfFirst 撞到中间态）
        val oldToNew = HashMap<String, String>(results.size * 2)
        results.forEach { r ->
            val np = r.newPath ?: return@forEach
            if (np != r.oldPath) oldToNew[r.oldPath] = np
        }
        if (oldToNew.isNotEmpty()) {
            val touchedPaths = (oldToNew.keys + oldToNew.values).toList()
            withContext(Dispatchers.IO) {
                ImageLoader.clearDiskForPaths(touchedPaths)
            }
            // 同一事务内更新路径并递增图片版本号，同时去重防止与并发后台同步产生重复 path 导致 LazyGrid 闪退
            Snapshot.withMutableSnapshot {
                ImageLoader.invalidateMemoryAndVersions(touchedPaths)
                val deduped = LinkedHashMap<String, PhotoItem>(photos.size * 2)
                var hasDup = false
                for (i in photos.indices) {
                    val cur = photos[i]
                    val np = oldToNew[cur.path]
                    val next = if (np != null) cur.copy(file = File(np)) else cur
                    if (deduped.put(next.path, next) != null) hasDup = true
                    if (!hasDup && np != null) photos[i] = next
                }
                if (hasDup) {
                    photos.clear()
                    photos.addAll(deduped.values)
                }
            }
            val movedMtimes = HashMap<String, Long>(oldToNew.size * 2)
            oldToNew.keys.forEach { oldPath ->
                cacheMtime.remove(oldPath)?.let { mt -> movedMtimes[oldPath] = mt }
            }
            oldToNew.forEach { (oldPath, newPath) ->
                movedMtimes[oldPath]?.let { mt -> cacheMtime[newPath] = mt }
            }
            selectionState = selectionState.remapPaths(oldToNew)
            similarityAnchorPath?.let { cur ->
                oldToNew[cur]?.let { similarityAnchorPath = it }
            }
            var coversChanged = false
            customCovers.forEach { (albumPath, coverPath) ->
                val newCover = oldToNew[coverPath]
                if (newCover != null && newCover != coverPath) {
                    AlbumStore.setCover(ctx, albumPath, newCover)
                    coversChanged = true
                }
            }
            if (coversChanged) customCovers = AlbumStore.loadCovers(ctx)
            albums = withCustomCovers(
                albums.map { a ->
                    val c = a.coverPath
                    val nc = if (c != null) oldToNew[c] ?: c else null
                    if (nc == c) a else a.copy(coverPath = nc)
                }
            )
        }

        renaming = false
        saveCache()
        val failed = results.filter { !it.ok }
        // 全成功只 toast；失败才弹窗，且只报第一条原因 —— 同一批失败通常是同一个原因
        if (failed.isEmpty()) {
            toast(if (oldToNew.isEmpty()) "文件名已是最新" else "已重命名 ${oldToNew.size} 项")
        } else {
            message = "重命名 ${oldToNew.size} 项，失败 ${failed.size} 项"
        }
    }
}

// ---------------------------------------------------------------- 删除

/**
 * 删掉之后把本地列表、相册摘要和缓存清理干净，不必再重新扫一遍盘。
 *
 * 采用单次整批替换 [Snapshot.withMutableSnapshot]，避免在大列表上循环逐项删除触发千次数组搬移与重组风暴。
 */
internal fun AppScreenState.removeLocal(
    paths: Set<String>,
    precomputedAlbums: List<AlbumEntry>? = null,
    coversForgotten: Boolean = false
) {
    if (paths.isEmpty()) return
    val nextPhotos = ArrayList<PhotoItem>(photos.size)
    for (p in photos) {
        if (p.path !in paths) nextPhotos.add(p)
    }
    if (nextPhotos.size != photos.size) {
        Snapshot.withMutableSnapshot {
            photos.clear()
            photos.addAll(nextPhotos)
        }
    }
    albums = precomputedAlbums ?: run {
        val byDirGone = HashMap<String, Int>()
        paths.forEach { p ->
            val dir = File(p).parent.orEmpty()
            byDirGone[dir] = (byDirGone[dir] ?: 0) + 1
        }
        val remainCountByDir = HashMap<String, Int>()
        val firstRemainByDir = HashMap<String, String>()
        for (p in nextPhotos) {
            if (p.dirPath in byDirGone) {
                remainCountByDir[p.dirPath] = (remainCountByDir[p.dirPath] ?: 0) + 1
                firstRemainByDir.putIfAbsent(p.dirPath, p.path)
            }
        }
        withCustomCovers(
            albums.map { a ->
                val gone = byDirGone[a.path] ?: 0
                if (gone == 0) a else {
                    val remainCount = remainCountByDir[a.path] ?: 0
                    a.copy(
                        photoCount = (a.photoCount - gone).coerceAtLeast(remainCount),
                        coverPath = if (a.coverPath != null && a.coverPath in paths) {
                            firstRemainByDir[a.path]
                        } else {
                            a.coverPath
                        }
                    )
                }
            }
        )
    }
    if (!coversForgotten) ImageLoader.forget(paths)
    paths.forEach { gpsOverrides.remove(it) }
    paths.forEach { cacheMtime.remove(it) }
    if (similarityAnchorPath in paths) similarityAnchorPath = null
    refreshGpsPlan()
    saveCache()
    // 删掉的正好是详情页里看的那张：把详情页弹掉，别留一个空壳页
    if (currentRoute == AppRoute.VIEWER) {
        popTo(AppRoute.VIEWER)
    }
    viewerIndex = null
    viewerPaths = null
    // 删完退出多选（这里不调 exitSelection，那个函数定义在后面）
    if (selectionMode) {
        selectionMode = false
        selectionState = OrderedSelection()
    }
}

/**
 * 真正执行删除：
 * - [moveToTrash] = true：移入所属相册下的 `.TRASH` 目录，可恢复；
 * - [moveToTrash] = false：直接从存储设备彻底删除，不可恢复。
 */
internal fun AppScreenState.doDelete(items: List<PhotoItem>, moveToTrash: Boolean = true) {
    if (deleting || transferring || applying || gpsWorking || items.isEmpty()) return
    deletePending = null
    deleting = true
    progressTitle = if (moveToTrash) "正在移入回收站" else "正在彻底删除"
    progressDone = 0
    progressTotal = if (items.size > 1) items.size else 0

    val paths = items.map { it.path }
    val reporter = createProgressReporter(paths.size)
    val albumsSnap = albums
    val coversSnap = customCovers
    val root = File(rootPath.trim())
    val extraEmptySnap = createdAlbumDirs

    scope.launch {
        var movedPaths: Set<String> = emptySet()
        var nextAlbums: List<AlbumEntry>? = null
        var reloadedCovers: Map<String, String>? = null
        val r = try {
            withContext(Dispatchers.IO) {
                val res = if (moveToTrash) {
                    TrashBin.moveToTrash(ctx, paths, reporter)
                } else {
                    TrashBin.deletePermanently(ctx, paths, reporter)
                }
                val failedSet = res.failed.toHashSet()
                val okPaths = paths.filterTo(HashSet(paths.size)) { it !in failedSet }
                movedPaths = okPaths
                if (okPaths.isNotEmpty()) {
                    ImageLoader.forget(okPaths)
                    val affectedDirs = okPaths.mapTo(HashSet()) { File(it).parent.orEmpty() }
                    val (merged, stale) = mergeAlbumDirsOffMain(
                        albumsSnap,
                        affectedDirs,
                        root,
                        extraEmptySnap,
                        coversSnap
                    )
                    nextAlbums = merged
                    if (stale.isNotEmpty()) {
                        reloadedCovers = AlbumStore.loadCovers(ctx)
                    }
                }
                res
            }
        } finally {
            deleting = false
            progressTotal = 0
        }

        if (reloadedCovers != null) customCovers = reloadedCovers!!
        removeLocal(movedPaths, precomputedAlbums = nextAlbums, coversForgotten = true)
        if (r.failed.isEmpty()) {
            toast(if (moveToTrash) "已移到回收站 ${r.ok} 项" else "已彻底删除 ${r.ok} 项")
        } else {
            val verb = if (moveToTrash) "移到回收站" else "彻底删除"
            message = "${verb} ${r.ok} 项，失败 ${r.failed.size} 项"
        }
    }
}

/**
 * 将相册内的所有照片和视频移至回收站（`.TRASH`）并从首页移除该相册，后续可在回收站按相册恢复。
 */
internal fun AppScreenState.deleteAlbum(album: AlbumEntry) {
    if (album.isAll || deleting || transferring || applying || gpsWorking) return
    albumDeletePending = null
    deleting = true
    progressTitle = "正在移入回收站"
    progressDone = 0
    progressTotal = if (album.photoCount > 1) album.photoCount else 0

    val dir = album.folder
    val reporter = createProgressReporter(album.photoCount.coerceAtLeast(1))
    val albumsSnap = albums
    val coversSnap = customCovers
    val root = File(rootPath.trim())
    val extraEmptySnap = createdAlbumDirs

    scope.launch {
        var movedOk = 0
        var failedCount = 0
        var removedEmpty = false
        var nextAlbums: List<AlbumEntry>? = null
        var reloadedCovers: Map<String, String>? = null
        try {
            withContext(Dispatchers.IO) {
                val mediaPaths = if (dir.isDirectory) {
                    PhotoScanner.listMedia(dir).map { it.first.absolutePath }
                } else {
                    emptyList()
                }
                if (mediaPaths.isNotEmpty()) {
                    val res = TrashBin.moveToTrash(ctx, mediaPaths, reporter)
                    movedOk = res.ok
                    failedCount = res.failed.size
                    val failedSet = res.failed.toHashSet()
                    val okPaths = mediaPaths.filterTo(HashSet(mediaPaths.size)) { it !in failedSet }
                    if (okPaths.isNotEmpty()) {
                        ImageLoader.forget(okPaths)
                    }
                } else {
                    removedEmpty = true
                    if (dir.isDirectory) {
                        val children = runCatching { dir.listFiles() }.getOrNull()
                        if (children != null && children.isEmpty()) {
                            runCatching { dir.delete() }
                        }
                    }
                }

                if (failedCount == 0) {
                    AlbumStore.removeCreatedAlbum(ctx, album.path)
                    AlbumStore.clearCovers(ctx, setOf(album.path))
                    val remainingReal = albumsSnap.filter { !it.isAll && it.key != album.key }
                    nextAlbums = if (remainingReal.isEmpty()) {
                        emptyList()
                    } else {
                        val hasAll = albumsSnap.any { it.isAll }
                        if (!hasAll) {
                            remainingReal
                        } else {
                            val totalCount = remainingReal.sumOf { it.photoCount }
                            val latestReal = remainingReal.maxByOrNull { it.newestMtime }
                            val allEntry = AlbumEntry.all(root, totalCount).copy(
                                coverPath = latestReal?.coverPath
                            )
                            listOf(allEntry) + remainingReal
                        }
                    }
                } else {
                    val (merged, stale) = mergeAlbumDirsOffMain(
                        albumsSnap,
                        setOf(album.path),
                        root,
                        extraEmptySnap,
                        coversSnap
                    )
                    nextAlbums = merged
                    if (stale.isNotEmpty()) {
                        reloadedCovers = AlbumStore.loadCovers(ctx)
                    }
                }
            }
        } finally {
            deleting = false
            progressTotal = 0
        }

        createdAlbumDirs = AlbumStore.loadCreatedAlbums(ctx)
        customCovers = reloadedCovers ?: AlbumStore.loadCovers(ctx)
        if (failedCount == 0) {
            val nextPhotos = photos.filter { it.dirPath != album.path }
            if (nextPhotos.size != photos.size) {
                Snapshot.withMutableSnapshot {
                    photos.clear()
                    photos.addAll(nextPhotos)
                }
            }
            completedAlbums.remove(album.key)
            albumMemo.remove(album.key)
            if (currentAlbum?.key == album.key) currentAlbum = null
        }
        nextAlbums?.let { albums = it }

        when {
            failedCount > 0 -> message = "相册「${album.name}」移入回收站：成功 $movedOk 项，失败 $failedCount 项"
            removedEmpty -> toast("已移除空相册「${album.name}」")
            else -> toast("已将相册「${album.name}」移至回收站（$movedOk 项）")
        }
    }
}

// ---------------------------------------------------------------- 选择 / 方案

internal fun AppScreenState.runTransfer(items: List<PhotoItem>, targetAlbum: AlbumEntry, mode: MediaTransfer.Mode) {
    if (transferring || deleting || applying || gpsWorking || items.isEmpty()) return
    transferPending = null
    val targetDir = targetAlbum.folder
    transferring = true
    progressTitle = if (mode == MediaTransfer.Mode.MOVE) "正在移动到「${targetAlbum.name}」" else "正在复制到「${targetAlbum.name}」"
    progressDone = 0
    progressTotal = if (items.size > 1) items.size else 0

    val reporter = createProgressReporter(items.size)
    val albumsSnap = albums
    val coversSnap = customCovers
    val root = File(rootPath.trim())
    val extraEmptySnap = createdAlbumDirs
    val affectedDirs = (items.map { it.dirPath } + targetAlbum.path).toSet()

    scope.launch {
        var nextAlbums: List<AlbumEntry>? = null
        var reloadedCovers: Map<String, String>? = null
        val batch = try {
            withContext(Dispatchers.IO) {
                val res = MediaTransfer.transfer(ctx, items, targetDir, mode, reporter)
                val succeeded = res.entries.filter { it.ok }
                if (succeeded.isNotEmpty()) {
                    if (mode == MediaTransfer.Mode.MOVE) {
                        ImageLoader.forget(succeeded.map { it.oldPath })
                    }
                    val (merged, stale) = mergeAlbumDirsOffMain(
                        albumsSnap,
                        affectedDirs,
                        root,
                        extraEmptySnap,
                        coversSnap
                    )
                    nextAlbums = merged
                    if (stale.isNotEmpty()) {
                        reloadedCovers = AlbumStore.loadCovers(ctx)
                    }
                }
                res
            }
        } finally {
            transferring = false
            progressTotal = 0
        }

        val succeeded = batch.entries.filter { it.ok }
        if (succeeded.isNotEmpty()) {
            val okByOld = succeeded.associateBy { it.oldPath }
            val targetLoaded = targetAlbum.path in completedAlbums || photos.any { it.dirPath == targetAlbum.path }
            if (mode == MediaTransfer.Mode.MOVE) {
                val nextByPath = LinkedHashMap<String, PhotoItem>(photos.size * 2)
                for (p in photos) {
                    val hit = okByOld[p.path]
                    if (hit == null) {
                        nextByPath.putIfAbsent(p.path, p)
                    } else {
                        val np = hit.newPath
                        if (np != null && targetLoaded) {
                            nextByPath[np] = p.copy(file = File(np))
                            val mt = hit.mtimeMs ?: cacheMtime[p.path]
                            if (mt != null) cacheMtime[np] = mt
                        }
                        cacheMtime.remove(p.path)
                        gpsOverrides.remove(p.path)
                    }
                }
                Snapshot.withMutableSnapshot {
                    photos.clear()
                    photos.addAll(nextByPath.values)
                }
                if (currentRoute == AppRoute.VIEWER) {
                    viewerPaths = viewerPaths?.map { p -> okByOld[p]?.newPath ?: p }
                }
                if (selectionMode) {
                    selectionMode = false
                    selectionState = OrderedSelection()
                }
            } else {
                if (targetLoaded) {
                    val srcByPath = items.associateBy { it.path }
                    val existingIdx = HashMap<String, Int>(photos.size * 2)
                    photos.forEachIndexed { idx, p -> existingIdx[p.path] = idx }
                    val addedByPath = LinkedHashMap<String, PhotoItem>(succeeded.size * 2)
                    val replaced = HashMap<Int, PhotoItem>()
                    succeeded.forEach { entry ->
                        val srcItem = srcByPath[entry.oldPath] ?: return@forEach
                        val np = entry.newPath ?: return@forEach
                        val copied = srcItem.copy(file = File(np), plan = TimePlan.AUTO)
                        val curIdx = existingIdx[np]
                        if (curIdx != null) {
                            replaced[curIdx] = copied
                        } else {
                            addedByPath[np] = copied
                        }
                        val mt = entry.mtimeMs ?: cacheMtime[entry.oldPath]
                        if (mt != null) cacheMtime[np] = mt
                    }
                    if (replaced.isNotEmpty() || addedByPath.isNotEmpty()) {
                        Snapshot.withMutableSnapshot {
                            replaced.forEach { (idx, item) ->
                                if (idx in photos.indices) photos[idx] = item
                            }
                            if (addedByPath.isNotEmpty()) photos.addAll(addedByPath.values)
                        }
                    }
                }
                if (selectionMode) {
                    selectionMode = false
                    selectionState = OrderedSelection()
                }
            }

            if (reloadedCovers != null) customCovers = reloadedCovers!!
            if (nextAlbums != null) albums = nextAlbums!!
            refreshGpsPlan()
            saveCache()
        }

        val verb = if (mode == MediaTransfer.Mode.MOVE) "移动" else "复制"
        when {
            batch.okCount == 0 && batch.skippedSameDir > 0 && batch.failCount == 0 ->
                toast("所选照片已在「${targetAlbum.name}」中")
            batch.failCount == 0 && batch.skippedSameDir > 0 ->
                toast("已${verb} ${batch.okCount} 项（略过已在目标相册的 ${batch.skippedSameDir} 项）")
            batch.failCount == 0 ->
                toast("已${verb} ${batch.okCount} 项")
            else ->
                message = "${verb}完成 ${batch.okCount} 项，失败 ${batch.failCount} 项"
        }
    }
}

/** 将时间修改计划写入 [photos] 并立即把最新的 [PhotoItem] 列表交给 [runApply]（避免读取重组前的旧列表快照） */
internal fun AppScreenState.applyTimePlan(paths: Set<String>, plan: TimePlan) {
    if (paths.isEmpty()) return
    val orderedPlans = photos.mapNotNull { p -> if (p.path in paths) p.path to plan else null }
    applyTimePlans(orderedPlans)
}

/** 按 [orderedPlans] 顺序写入各自的 [TimePlan]，并保持相同顺序交给 [runApply] 执行 */
internal fun AppScreenState.applyTimePlans(orderedPlans: List<Pair<String, TimePlan>>) {
    if (orderedPlans.isEmpty()) return
    val planByPath = HashMap<String, TimePlan>(orderedPlans.size * 2)
    orderedPlans.forEach { (path, plan) -> planByPath[path] = plan }
    val updatedByPath = HashMap<String, PhotoItem>(orderedPlans.size * 2)
    for (i in photos.indices) {
        val p = photos[i]
        val plan = planByPath[p.path] ?: continue
        val np = p.copy(plan = plan)
        photos[i] = np
        updatedByPath[p.path] = np
    }
    val updated = orderedPlans.mapNotNull { (path, _) -> updatedByPath[path] }
    if (updated.isNotEmpty()) runApply(updated)
}

// 有权限后自动建一次索引，打开就能看到相册
/**
 * 回到前台时静默对账。
 *
 * 外部相册/文件管理器删了照片、别的 app 改了 EXIF，用户切回来就该看到变化。
 * 对账只 stat 不读 EXIF，代价很小；正在加载时跳过，避免和下拉刷新打架。
 */
