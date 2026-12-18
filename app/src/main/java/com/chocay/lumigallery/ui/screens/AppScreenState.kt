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
import com.chocay.lumigallery.model.DedupSensitivity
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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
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

internal class SyncCtrl {
    @Volatile var fgAlbumPath: String? = null
    @Volatile var fgIsAll: Boolean = false
    val mutex = Mutex()
}

internal class AppScreenState(
    val ctx: Context,
    val scope: CoroutineScope,
    val mainHandler: Handler
) {
    var hasAccess by mutableStateOf(false)
    var hasFullFileAccess by mutableStateOf(false)
    var onRequestFullAccessCallback: (() -> Unit)? = null
    var fullAccessPromptAction by mutableStateOf<String?>(null)
    var pendingFullAccessAction: (() -> Unit)? = null
    var updateAvailable by mutableStateOf<com.chocay.lumigallery.update.AppUpdater.ReleaseInfo?>(null)
    var checkingUpdate by mutableStateOf(false)

    fun checkForUpdate(manual: Boolean) {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            try {
                when (val res = com.chocay.lumigallery.update.AppUpdater.checkLatestRelease()) {
                    is com.chocay.lumigallery.update.AppUpdater.CheckResult.UpdateAvailable -> {
                        com.chocay.lumigallery.update.AppUpdater.cacheLatestTag(ctx, res.release.tagName)
                        if (!manual && com.chocay.lumigallery.update.AppUpdater.isVersionIgnored(ctx, res.release.tagName)) {
                            return@launch
                        }
                        updateAvailable = res.release
                    }
                    com.chocay.lumigallery.update.AppUpdater.CheckResult.UpToDate -> {
                        val localTag = "v${com.chocay.lumigallery.BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")}"
                        com.chocay.lumigallery.update.AppUpdater.cacheLatestTag(ctx, localTag)
                        if (manual) message = "当前已是最新版本"
                    }
                    is com.chocay.lumigallery.update.AppUpdater.CheckResult.Error -> {
                        if (manual) message = res.message
                    }
                }
                if (!manual) {
                    com.chocay.lumigallery.update.AppUpdater.recordAutoCheck(ctx)
                }
            } finally {
                checkingUpdate = false
            }
        }
    }

    /**
     * 方案 B：读权限即可浏览相册与地图足迹；触发修改时间、补全位置、移动/重命名/删除等写操作时，
     * 按需引导开启「所有文件访问」权限，并在授权返回后自动继续原操作。
     */
    fun requireFullFileAccess(actionLabel: String, block: () -> Unit) {
        if (hasFullFileAccess) {
            block()
        } else {
            fullAccessPromptAction = actionLabel
            pendingFullAccessAction = block
        }
    }
    // ---- 导航栈 ----
    // 一个 20 行的返回栈，而不是 navigation-compose。两个原因：
    // 1) 它的 NavHost 会把导航图按 builder 闭包缓存，而闭包捕获了每帧重算的
    //    ordered / viewerItems 这类派生值 —— 图会被反复重建；`setGraph` 又是用 `==`
    //    比较图实例的，重建就会走「换图」那条路，把返回栈按新图重排。
    // 2) 这里要的只有「压栈 / 出栈 / 栈顶是谁」，深链、转场、按 entry 分 ViewModel 都用不上。
    // 对象参数（照片、计划）本来就放在下面的状态里，路由只表示「去哪一页」。
    val backStack = mutableStateListOf(AppRoute.GALLERY)
    val currentRoute: String get() = backStack.last()

    /**
     * 这次切换是"往里走"还是"往外退"。
     *
     * [AnimatedContent] 只知道 from/to 两个路由，不知道用户是点进来的还是按返回退出去的 ——
     * 同一对路由两个方向都可能出现（详情页 ⇄ 地图）。方向只有**发起导航的那一处**知道，
     * 所以在这里记一个标记：go = 前进，back / popTo = 返回。
     */
    var navForward by mutableStateOf(true)

    /** 同页不重复入栈：连点两下「设置」不会叠出两层 */
    fun go(route: String) {
        if (backStack.last() != route) {
            navForward = true
            backStack.add(route)
        }
    }

    fun back() {
        if (backStack.size > 1) {
            navForward = false
            backStack.removeAt(backStack.lastIndex)
        }
    }

    /** 一路退到某一页（含它自己）：批量写完位置要把补全面板一起关掉 */
    fun popTo(route: String) {
        val idx = backStack.indexOfLast { it == route }
        navForward = false
        while (backStack.size > (if (idx > 0) idx else 1)) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    // 系统返回：栈里还有页面就出栈。栈底不拦 —— 网格页自己那个
    // BackHandler 要先把「相册内 / 多选态」退掉，交给它。

    // ---- 配置 ----
    var rootPath by mutableStateOf(defaultRoot())
    var columns by mutableStateOf(MIN_COLUMNS)
    /** 排序方向：true = 从新到旧（也就等于「降序」）；具体按什么排看 [sortKey] */
    var newestFirst by mutableStateOf(true)
    /** 当前排序方式：添加时间 / 拍摄时间 / 文件名称 / 文件大小 / 相似程度 */
    var sortKey by mutableStateOf(SortKey.SHOT)
    /** 非空时处于「以指定照片为基准按相似程度排序」模式 */
    var similarityAnchorPath by mutableStateOf<String?>(null)
    var simAnalyzing by mutableStateOf(false)
    var simDone by mutableStateOf(0)
    var simTotal by mutableStateOf(0)
    var simJob by mutableStateOf<Job?>(null)
    var simCancelledAlbumKey by mutableStateOf<String?>(null)
    val failedVisualSigPaths = HashSet<String>()
    var simRankEpoch by mutableStateOf(0)
    val simRankMemo = SimRankMemo()
    var dedupSensitivity by mutableStateOf(DedupSensitivity.NORMAL)
    var dedupSelectedPaths by mutableStateOf<Set<String>?>(null)
    val dedupListState = LazyListState()

    // ---- 相册索引（只 stat，不读 EXIF）----
    var albums by mutableStateOf<List<AlbumEntry>>(emptyList())
    var hiddenAlbums by mutableStateOf(AlbumStore.loadHiddenAlbums(ctx))
    var indexing by mutableStateOf(false)
    var indexInfo by mutableStateOf("")
    var indexed by mutableStateOf(false)

    // ---- 当前相册 ----
    var currentAlbum by mutableStateOf<AlbumEntry?>(null)
    var loadingAlbum by mutableStateOf(false)
    /**
     * 用户**主动下拉**才置 true。
     *
     * 下拉刷新的转圈不能直接绑在 loadingAlbum / indexing 上 —— 首次进相册也会把它们置 true，
     * 于是界面中间一个转圈、顶部又挂一个下拉圈，两个圈同时转。
     */
    var pullIndex by mutableStateOf(false)
    var pullAlbum by mutableStateOf(false)
    var loadedAll by mutableStateOf(false)
    /** 轻量重扫相册目录（只为了首页的封面/张数）在跑，别和 startIndex 抢着写 albums */
    var albumScanBusy by mutableStateOf(false)

    /**
     * 所有**已加载**相册的照片都放这一个列表里。
     * 换相册不清空 —— 这样在 A 相册设过的方案、勾选状态，切到 B 再回来还在。
     */
    val photos = mutableStateListOf<PhotoItem>()
    /**
     * 缓存里每条路径对应的文件 mtime。
     *
     * 增量对账只拿它跟磁盘比：一样就说明文件没动过，直接复用内存里的对象，不读 EXIF。
     */
    val cacheMtime = HashMap<String, Long>()
    /** 已完整读完或来自磁盘完整缓存的相册目录（区别于中途暂停的部分进度） */
    val completedAlbums = HashSet<String>()
    /** 切换相册时被暂停的旧相册队列：当前相册完成后自动后台续传 */
    val pausedAlbumQueue = ArrayList<AlbumEntry>()
    /** 用户主动打开过「全部照片」且尚未全部加载完时为 true，切到单相册加载完后会自动续传剩余相册 */
    var wantLoadAll by mutableStateOf(false)
    /** 当前正在 IO 扫描的相册路径（包含静默 stat 对账） */
    var activeAlbumPath by mutableStateOf<String?>(null)
    /** 需要展示顶部进度条的相册路径：已缓存相册仅静默 stat 时不置位，真正需要读 EXIF 或主动加载时才置位 */
    var progressAlbumPath by mutableStateOf<String?>(null)
    /** 跨线程实时读取当前前台所在的相册（支持中途从静默后台切换为前台流式显示），并用 mutex 串行化 IO 防止新旧相册并发互相覆盖 */
    val syncCtrl = SyncCtrl()
    /** 当前对账任务是否属于「全部照片」整批任务 */
    var activeIsAllSync by mutableStateOf(false)
    /** 写缓存的去抖 Job：连着改十张只写一次盘 */
    var cacheJob by mutableStateOf<Job?>(null)
    /** 对账 Job：同一时刻只跑一个，新的顶掉旧的（旧快照晚到会把新读到的条目冲掉） */
    var syncJob by mutableStateOf<Job?>(null)
    /**
     * 每一次对账的序号。
     *
     * 只有**最新那一轮**有资格把 [loadingAlbum] 收掉：旧的 job 被顶掉时也会跑 finally，
     * 不认序号就会出现「新的一轮还在读，圈已经被旧的收了」；反过来，
     * 如果标志在 launch 之前就置位，那么被 cancel 且还没开跑的那一轮永远没人收圈 ——
     * 下拉刷新的转圈就会一直卡在屏幕上。所以置位放协程体内、收圈按序号认人。
     */
    val syncSeq = AtomicLong(0)

    // ---- 交互状态 ----
    /** 各个相册各自维护筛选条件，切换相册互不串台 */
    val filtersByAlbum = mutableStateMapOf<String, Set<PhotoFilter>>()
    val filters: Set<PhotoFilter> get() = currentAlbum?.key?.let { filtersByAlbum[it] } ?: emptySet()
    fun setAlbumFilters(albumKey: String?, next: Set<PhotoFilter>) {
        if (albumKey.isNullOrEmpty()) return
        if (next.isEmpty()) filtersByAlbum.remove(albumKey)
        else filtersByAlbum[albumKey] = next
    }
    /** 文件名关键词（空格分隔多个，AND 匹配）。空串 = 不过滤 */
    var keyword by mutableStateOf("")
    /** 相册顶部条件筛选与搜索面板是否展开 */
    var filterPanelOpen by mutableStateOf(false)
    var selectionMode by mutableStateOf(false)
    /**
     * 勾选中的照片路径（严格保序）。
     *
     * 之前把 `selected` 塞在每张 PhotoItem 里：长按进多选时要先把整表 copy 一遍清空标记，
     * 一千多张的相册就是一千多次列表写入 + 一千多个对象分配，`LazyGrid` 还要按新列表重建一遍
     * —— 这就是「长按半天没反应」。现在只在下面这一个有序状态里维护，切换一次改一条记录。
     */
    var selectionState by mutableStateOf(OrderedSelection())

    /**
     * 传给网格的勾选集合（稳定类型的包装）。
     *
     * `selectionState` 每次变更都是新实例，所以这里
     * `remember(selectionState)` 命中时是**同一个包装**、不命中时是新包装 —— 网格既不会漏刷新，
     * 也不会因为参数不稳定而整块重组。
     */

    /**
     * 网格的回调集合。实例只建一次，字段在每次重组时刷新（见网格调用点的说明）。
     */
    val gridActions = PhotoGridActions()

    // ---- 系统回收站 ----
    var trashEntries by mutableStateOf<List<TrashBin.Entry>>(emptyList())
    var trashLoading by mutableStateOf(false)
    var trashWorking by mutableStateOf(false)
    /** 待确认「彻底删除」的那一批；非 null = 确认框开着 */
    var purgePending by mutableStateOf<List<TrashBin.Entry>?>(null)
    /** 「导出照片元数据」进度提示标记；弹窗打开由 [exportFieldsDialogOpen] 控制 */
    var exportingSamples by mutableStateOf(false)
    var exportFieldsDialogOpen by mutableStateOf(false)
    var selectedExportFields by mutableStateOf(LocationSampleExport.DEFAULT_FIELDS)
    /** 位置样本导出完成后的弹窗数据（含 MediaStore Uri，支持直接系统分享） */
    var exportedSampleNotice by mutableStateOf<Pair<LocationSampleExport.Result, TrailFile.Saved>?>(null)

    /**
     * 二级页的滚动位置。
     *
     * 全都提到这一层：页面切换时子页会整个离开组合，`ScrollState` 要是留在页面内部，
     * 回来就是个新的 —— 每次都从顶部开始，这就是「返回上一级状态被重置」的主要来源。
     */
    val settingsScroll = ScrollState(0)
    val aboutScroll = ScrollState(0)
    val gpsScroll = ScrollState(0)
    val gpsConfigScroll = ScrollState(0)
    val trashGridState = LazyGridState()
    var viewerIndex by mutableStateOf<Int?>(null)
    /** 内置地图页要打的点；null = 不显示地图 */
    var mapPin by mutableStateOf<MapPin?>(null)
    var editing by mutableStateOf<Pair<PhotoItem, TimePart>?>(null)
    var batchEditing by mutableStateOf(false)
    var applying by mutableStateOf(false)
    var progressDone by mutableStateOf(0)
    var progressTotal by mutableStateOf(0)
    var outcome by mutableStateOf<Applier.Outcome?>(null)
    // 单张诊断面板（结构化分段列表）/ 崩溃日志文本；null = 不显示
    var diagReport by mutableStateOf<Diagnose.Report?>(null)
    var diagText by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var deletePending by mutableStateOf<List<PhotoItem>?>(null)
    var albumDeletePending by mutableStateOf<AlbumEntry?>(null)
    var deleting by mutableStateOf(false)

    // ---- 相册封面 / 创建相册 / 移动与复制 / 修改即另保存 ----
    var customCovers by mutableStateOf(AlbumStore.loadCovers(ctx))
    var customAlbumOrder by mutableStateOf(AlbumStore.loadAlbumOrder(ctx))
    var createdAlbumDirs by mutableStateOf(AlbumStore.loadCreatedAlbums(ctx))
    var saveAsAlbums by mutableStateOf(AlbumStore.loadSaveAsAlbums(ctx))
    var coverPickerAlbum by mutableStateOf<AlbumEntry?>(null)
    var lastCoverPickerAlbum by mutableStateOf<AlbumEntry?>(null)
    var albumMoreMenuOpen by mutableStateOf(false)
    var createAlbumOpen by mutableStateOf(false)
    var createAlbumName by mutableStateOf("")
    var createAlbumParentPath by mutableStateOf("")
    var transferPending by mutableStateOf<Pair<List<PhotoItem>, MediaTransfer.Mode>?>(null)
    var transferring by mutableStateOf(false)
    internal val gallerySheetPullBridge = SheetPullBridge()

    // ---- 批量重命名 ----
    var renameOpen by mutableStateOf(false)
    // 模板放在这里而不是对话框里：关掉再打开还是上次那个写法
    var renameTemplate by mutableStateOf(RenameTemplate.DEFAULT)
    var renaming by mutableStateOf(false)
    var notifyingMedia by mutableStateOf(false)

    // ---- 位置补全 ----
    // 参数留在外层：调过一次速度阈值，下次打开还是那一档
    var gpsParams by mutableStateOf(GpsCluster.Params())
    // 「拍摄位置」前后邻近位置上限，与「位置选点」的 gpsParams.nearbyContextMaxTotal 独立维护
    var pinNearbyMaxTotal by mutableStateOf(4)
    /**
     * 推断时参照哪些照片。
     *
     * 默认使用「全部相册」联合锚点（例如主摄+手机互补），同时自动屏蔽截屏与社交下载目录。
     */
    var gpsScope by mutableStateOf(GpsScope.ALL)
    var gpsPlan by mutableStateOf<GpsCluster.Plan?>(null)
    /** 恢复原始数据后自增：详情页靠它重读「有没有备份」，把菜单项撤掉 */
    var backupEpoch by mutableStateOf(0)
    /** 回到前台时自增：通知已打开的照片详情页重扫当前文件磁盘 EXIF/mtime */
    var viewerRefreshEpoch by mutableStateOf(0)
    val refreshingPhotoPaths = HashSet<String>()

    /**
     * 相册切换用的 key：`""` = 相册列表，其余 = `AlbumEntry.key`（"全部照片" 为 `"@all"`，单相册为目录路径）。
     *
     * 与 [filtersByAlbum] 保持同一套 key，确保切换相册与「全部照片」筛选项读写一致且不与根目录同名相册冲突。
     */
    val albumKey: String get() = currentAlbum?.key ?: ""

    /**
     * 见过的相册（key → AlbumEntry）。
     *
     * 离场的那一帧还要按自己那本相册渲染：切走之后 `currentAlbum` 已经是 null / 另一本了，
     * 光靠它拿不到旧的那本。这里留一份引用，离场页才画得出来。
     */
    val albumMemo = HashMap<String, AlbumEntry>()

    var gpsWorking by mutableStateOf(false)
    var locMenuOpen by mutableStateOf(false)
    /** 排序方式菜单（顶部那个箭头按钮） */
    var sortMenuOpen by mutableStateOf(false)

    // ---- 给单张照片补位置 ----
    // 详情页点「设置位置」直接进「位置选点」地图，中间不再有中间页。
    // 旧的单点选点模式（pickTarget / pickCenter）已无入口，v2.26 一并删除。
    // 待确认「清空位置」的那张。删坐标是改原图且不可撤销，必须问一次
    var clearLocPending by mutableStateOf<PhotoItem?>(null)
    // 待确认「还原位置」的那张（原图备份带有原生位置，且当前位置被修改过）
    var restoreLocPending by mutableStateOf<PhotoItem?>(null)
    // 「清空本相册全部推断位置」要清的那批；非 null = 确认框开着
    var clearAllPending by mutableStateOf<List<PhotoItem>?>(null)
    /** 「清除本相册的位置」确认框里的两个勾选：推断默认不勾，手动默认不勾 */
    var clearPickInferred by mutableStateOf(false)
    var clearPickManual by mutableStateOf(false)

    // ---- 位置预览 ----
    /**
     * 逐条预览的滚动位置。
     *
     * 仍然放在这一层：切页时目的地会离开组合，滚动状态留在页面内部就是全新的。
     * 返回栈只解决「从哪来回哪去」，不替我们保存这个 state。
     */
    val previewListState = LazyListState()
    /** 落点预览要画的点；非 null = 地图页有东西可画 */
    var gpsDots by mutableStateOf<List<MapDot>?>(null)
    /**
     * 地图足迹的线；非 null = 足迹页有东西可画。
     *
     * 存在这一层而不是页面内部：从足迹点进照片详情是压栈，返回时这一页要原样渲染，
     * 状态留在页面里会被销毁，回来就是一片空白地图。
     */
    var trailTrack by mutableStateOf<TrailTrack.Track?>(null)
    var trailSourcePhotos by mutableStateOf<List<PhotoItem>>(emptyList())
    var trailSourceTitle by mutableStateOf("")
    var trailMinDate by mutableStateOf<LocalDate?>(null)
    var trailMaxDate by mutableStateOf<LocalDate?>(null)
    var trailRangeStart by mutableStateOf<LocalDate?>(null)
    var trailRangeEnd by mutableStateOf<LocalDate?>(null)
    var trailTimeRangeOpen by mutableStateOf(false)
    /** 位置选点的依据图；非 null = 该页有数据 */
    var gpsEvidence by mutableStateOf<GpsEvidence.Evidence?>(null)

    // ---- 选择位置 ----
    /** 「选择位置」正在处理的那张；非 null = 页面开着 */
    var positionTarget by mutableStateOf<PhotoItem?>(null)
    /** true = 从详情页长按位置卡片进入「修改位置」；false = 「添加位置」 */
    var positionModifying by mutableStateOf(false)
    /** 「修改位置」模式下拍摄时间前后邻近带坐标照片（数量受 pinNearbyMaxTotal 控制） */
    var positionNearby by mutableStateOf<List<GpsEvidence.RefPoint>>(emptyList())
    /** 页面打开时的落点：用户改过的 override > 照片现有坐标 > 算法值 */
    var positionAuto by mutableStateOf<GeoPoint?>(null)
    /**
     * 纯算法值（参考图推出来的），和「照片现在有什么坐标」无关。
     *
     * `重置` 要回到它、确认时要用它判断「用户有没有真的动过指针」：
     * - 没动、而且这就是算法值 → 写 `INFERRED_*`，算推断；
     * - 动了 → 写 `MANUAL_PICK`，才是手动选点。
     */
    var positionAlgo by mutableStateOf<GeoPoint?>(null)
    /** 用户当前选中的位置；null = 还没选 */
    var positionDraft by mutableStateOf<GeoPoint?>(null)
    /**
     * 没坐标也没参考照片时的地图初始视野。
     *
     * 直接落 DEFAULT_CENTER（北京）会让人从零开始长途平移 —— 拿相册里第一张带坐标的
     * 照片当参照，至少落在这一趟旅行经过的地方。
     */
    var positionHint by mutableStateOf<GeoPoint?>(null)
    /**
     * 用户在地图上拖出来的位置（按照片路径）。
     *
     * 只存在内存里：拖是「这一次写什么」的修正，不改推断结果本身。
     * 清过位置或重扫相册后要作废 —— 那些照片的锚点已经变了，旧的调整没有意义。
     */
    val gpsOverrides = mutableStateMapOf<String, GeoPoint>()
    /**
     * 逐条预览里多选出来、准备设成同一地点的那一批。
     *
     * 非 null 时地图选点页改走「批量」模式：不再显示单张的依据，确认后把同一个坐标
     * 写给这一批。放在这里而不是预览页内部，是因为选点页是另一个 route ——
     * 预览页一离开组合，它自己的状态就没了。
     */
    var positionBatch by mutableStateOf<List<PhotoItem>?>(null)
    /** 当选点页已打开且从其中的参考缩略图进详情再开选点页时，暂存下层选点会话以免串单 */
    internal val pickSessionStack = mutableStateListOf<PickSession>()
    /**
     * 逐条预览当前的筛选条件与排序方式（空集合即全部显示）。
     *
     * 提到这里而不是留在预览页内部：点开一张照片再返回时，刚选好的筛选与排序保持原样。
     */
    var previewFilters by mutableStateOf(PreviewFilterState(status = PreviewStatusFilter.AUTO))
    var previewSort by mutableStateOf(PreviewSort.TIME)
    var previewSortDesc by mutableStateOf(PreviewSort.TIME.descFirst)
    var previewReturnAnchor by mutableStateOf<PreviewReturnAnchor?>(null)
    /**
     * 详情页正在浏览的集合（照片路径）。
     *
     * null = 跟着网格的 [ordered] 走；非 null = 从逐条预览的某一组、
     * 或核对地图的缩略图点进来 —— 这时左右滑动只在这一批里翻，
     * 而不是悄悄换成整个相册（那会让用户翻着翻着发现照片全变了）。
     *
     * 存路径而不是 PhotoItem：photos 里的对象会因为改时间、改位置被整条替换，
     * 存快照的话详情页会一直显示旧值。
     */
    var viewerPaths by mutableStateOf<List<String>?>(null)
    /** 进度对话框的标题（补位置和清位置共用一套进度） */
    var progressTitle by mutableStateOf("正在写入位置")

    /** 节流进度回报：大批量操作时避免向主线程消息队列连续投递上千条 Runnable */
    fun createProgressReporter(totalItems: Int): (Int, Int) -> Unit {
        if (totalItems <= 1) return { _, _ -> }
        var lastPostAt = 0L
        return { done, total ->
            val now = SystemClock.uptimeMillis()
            if (done >= total || done <= 1 || now - lastPostAt >= 25L) {
                lastPostAt = now
                mainHandler.post {
                    progressDone = done
                    progressTotal = total
                }
            }
        }
    }

    /**
     * 整体偏移已移除；自动模式下**不再让修改时间跟随拍摄时间**。
     *
     * v2.16 的硬规矩：只有用户在「设置时间」里手动填了修改时间（或手动勾了批量里的
     * 「跟随」），文件 mtime 才会变。其余任何操作 —— 只改拍摄时间、设位置、清位置 ——
     * 都必须保持原来的修改时间。固定传 false 就是这条规矩的落点。
     */
    fun targetOf(p: PhotoItem): TargetTimes =
        TimeResolver.resolve(p, 0L, followShot = false)

    /**
     * 暗色悬浮 Toast（#14161A 92% 透明度，10dp 圆角，13sp 白字）。
     */
    var toastData by mutableStateOf<AppToastData?>(null)
    var toastSeq by mutableStateOf(0L)
    fun toast(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        val dur = when {
            actionLabel != null -> 2500L
            text.length > 20 -> 2000L
            else -> 1300L
        }
        toastData = AppToastData(++toastSeq, text, actionLabel, onAction, dur)
    }

    /**
     * 把当前清单写进缓存（去抖 800ms）。
     *
     * 读 EXIF 是整条链最贵的一步；缓存让「下次打开 app」直接有内容，
     * 之后只用 mtime/大小对账，只有变过的文件才重读。
     */
    fun saveCache() {
        cacheJob?.cancel()
        cacheJob = scope.launch {
            delay(800)
            // 仅在主线程做轻量浅拷贝，过滤与全量序列化全部放到后台 IO 线程
            val doneDirs = completedAlbums.toHashSet()
            val allPhotos = photos.toList()
            withContext(Dispatchers.IO) {
                val snapshot = allPhotos.filter { it.dirPath in doneDirs }
                PhotoCache.save(ctx, snapshot)
            }
        }
    }

    /** 为「拍摄位置」收集目标照片前后总共最多 X 张（前后各占一半）带有效位置的照片 */
    fun buildPinNearby(item: PhotoItem, maxTotal: Int): List<GpsEvidence.RefPoint> {
        val samples = photos.asSequence()
            .filter { !it.isVideo && it.exifTime != null }
            .mapNotNull { p ->
                val ov = gpsOverrides[p.path]
                val gp = ov ?: p.params.lat?.let { la -> p.params.lon?.let { lo -> GeoPoint(la, lo) } }
                val validGeo = gp?.takeIf { it.isValid } ?: return@mapNotNull null
                GpsCluster.Sample(
                    key = p.path,
                    time = p.exifTime,
                    geo = validGeo,
                    offset = p.params.offsetOriginal,
                    isAnchorCandidate = true
                )
            }
            .toList()
        return GpsEvidence.nearbyForPin(
            targetKey = item.path,
            targetTime = item.exifTime ?: item.displayTime,
            targetOffset = item.params.offsetOriginal,
            samples = samples,
            maxTotal = maxTotal
        )
    }

    /**
     * 把详情页的坐标交给地图。
     *
     * 传的始终是 EXIF 原值（WGS-84）—— 高德要的 GCJ-02 由 MapStage / MapLaunch 各自转，
     * 不在这里转，因为 GPX 导出用的是 WGS-84，两边共用一个不转换的原值最不容易搞错。
     */
    fun openMap(item: PhotoItem) {
        val lat = item.params.lat ?: return
        val lon = item.params.lon ?: return
        val g = GeoPoint(lat, lon)
        if (!g.isValid) {
            message = "GPS 是 0,0，不是真实位置"
            return
        }
        mapPin = MapPin(
            label = item.name,
            wgs = g,
            subtitle = item.displayTime?.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            path = item.path,
            nearby = buildPinNearby(item, pinNearbyMaxTotal)
        )
        go(AppRoute.MAP_PIN)
    }

    /**
     * 打开「地图足迹」：把带坐标的照片按拍摄时间连成线，直接画在内置地图上。
     *
     * 这里以前是导出 GPX 文件 —— 菜单上写着「地图上看足迹」，点下去却落一个文件，
     * 还得再找别的 app 打开。现在同一份数据直接画出来；真要带走，
     * 足迹页底部还有一个「导出 GPX」，用同一套数据生成，不用来回切。
     */
    fun openTrail(items: List<PhotoItem>, title: String) {
        val snapshot = items.toList()
        if (!snapshot.any { it.params.lat != null && it.params.lon != null }) {
            toast("相册里没有带位置的照片")
            return
        }
        trailSourcePhotos = snapshot
        trailSourceTitle = title
        trailMinDate = null
        trailMaxDate = null
        trailRangeStart = null
        trailRangeEnd = null
        trailTimeRangeOpen = false
        trailTrack = null
        MapCameraMemo.clear()
        go(AppRoute.TRAIL)
        scope.launch {
            val startedAt = android.os.SystemClock.uptimeMillis()
            val (track, minD, maxD) = withContext(Dispatchers.Default) {
                var minDate: LocalDate? = null
                var maxDate: LocalDate? = null
                val photos = snapshot.mapNotNull { p ->
                    val lat = p.params.lat ?: return@mapNotNull null
                    val lon = p.params.lon ?: return@mapNotNull null
                    val g = GeoPoint(lat, lon)
                    if (!g.isValid) return@mapNotNull null
                    val t = p.exifTime ?: p.mediaModify
                    val d = t?.toLocalDate()
                    if (d != null) {
                        if (minDate == null || d.isBefore(minDate)) minDate = d
                        if (maxDate == null || d.isAfter(maxDate)) maxDate = d
                    }
                    TrailTrack.Photo(
                        key = p.path,
                        name = p.name,
                        wgs = g,
                        // 只信 EXIF 时间，没有才退到文件时间：足迹是时间轴，不能乱
                        time = t
                    )
                }
                Triple(TrailTrack.of(photos, title), minDate, maxDate)
            }
            // 等待页面滑入转场动画完成后再注入轨迹数据，避免转场途中主线程重组掉帧
            val elapsed = android.os.SystemClock.uptimeMillis() - startedAt
            val remainMs = (NAV_MS.toLong() + 20L) - elapsed
            if (remainMs > 0L) kotlinx.coroutines.delay(remainMs)
            if (track.isEmpty) {
                toast("相册里没有带位置的照片")
                if (currentRoute == AppRoute.TRAIL) back()
                return@launch
            }
            trailMinDate = minD
            trailMaxDate = maxD
            trailRangeStart = minD
            trailRangeEnd = maxD
            trailTrack = track
        }
    }

    fun countTrailPhotosInRange(start: LocalDate, end: LocalDate): Int {
        val s = minOf(start, end)
        val e = maxOf(start, end)
        val fullRange = trailMinDate != null && trailMaxDate != null && s == trailMinDate && e == trailMaxDate
        return trailSourcePhotos.count { p ->
            val lat = p.params.lat ?: return@count false
            val lon = p.params.lon ?: return@count false
            if (!GeoPoint(lat, lon).isValid) return@count false
            if (fullRange) return@count true
            val d = (p.exifTime ?: p.mediaModify)?.toLocalDate() ?: return@count false
            !d.isBefore(s) && !d.isAfter(e)
        }
    }

    fun applyTrailDateRange(start: LocalDate, end: LocalDate) {
        val s = minOf(start, end)
        val e = maxOf(start, end)
        val fullRange = trailMinDate != null && trailMaxDate != null && s == trailMinDate && e == trailMaxDate
        val snapshot = trailSourcePhotos
        val title = trailSourceTitle.ifBlank { "照片" }
        scope.launch {
            val track = withContext(Dispatchers.Default) {
                val photos = snapshot.mapNotNull { p ->
                    val lat = p.params.lat ?: return@mapNotNull null
                    val lon = p.params.lon ?: return@mapNotNull null
                    val g = GeoPoint(lat, lon)
                    if (!g.isValid) return@mapNotNull null
                    val t = p.exifTime ?: p.mediaModify
                    if (!fullRange) {
                        val d = t?.toLocalDate() ?: return@mapNotNull null
                        if (d.isBefore(s) || d.isAfter(e)) return@mapNotNull null
                    }
                    TrailTrack.Photo(
                        key = p.path,
                        name = p.name,
                        wgs = g,
                        time = t
                    )
                }
                TrailTrack.of(photos, title)
            }
            if (track.isEmpty) {
                toast("该时间范围内没有带位置的照片")
                return@launch
            }
            trailRangeStart = s
            trailRangeEnd = e
            MapCameraMemo.clear()
            trailTrack = track
        }
    }

    fun trailDateRangeDisplay(): String? {
        val s = trailRangeStart ?: return null
        val e = trailRangeEnd ?: return null
        val fmt = DateTimeFormatter.ofPattern("yyyy年MM月dd日")
        return "${s.format(fmt)} ~ ${e.format(fmt)}"
    }

    /**
     * 把一批照片导成 GPX，给两步路 / Google Earth 看。
     *
     * 不带自己的滤镜：调用方传什么就导什么（这里是「当前相册 ∩ 当前筛选」）。
     * 视频没有 EXIF GPS，`params.lat` 恒为 null，会被自动略过，不用单独判。
     */
    fun exportTrail(items: List<PhotoItem>, title: String) {
        val pts = items.mapNotNull { p ->
            val lat = p.params.lat ?: return@mapNotNull null
            val lon = p.params.lon ?: return@mapNotNull null
            if (!GeoPoint(lat, lon).isValid) return@mapNotNull null
            TrackPoint(
                name = p.name,
                lat = lat,
                lon = lon,
                time = p.exifTime ?: p.mediaModify,
                // 海拔在界面上是 "43 m" 这种字符串，导出要数字；"—"（含缓存里的 0 m / "-"）转不出数字 → 不写 <ele>
                altitudeMeters = ParamsFormat.altitudeDisplay(p.params.altitude)
                    ?.removeSuffix("m")?.trim()?.toDoubleOrNull(),
                offset = p.params.offsetOriginal
            )
        }
        if (pts.isEmpty()) {
            message = "相册里没有带位置的照片"
            return
        }
        val fileName = TrailExport.fileName(title)
        scope.launch {
            val r = TrailExport.gpx(title, pts, ZoneId.systemDefault(), Instant.now())
            val saved = withContext(Dispatchers.IO) { TrailFile.save(ctx, fileName, r.xml) }
            message = if (saved == null) "导出失败" else "已导出 ${r.used} 个点 → ${java.io.File(saved).name}"
        }
    }

    val album: AlbumEntry? get() = currentAlbum

    /**
     * 当前相册里的照片（相册列表页为空）。
     *
     * 曾经试过 `derivedStateOf` 缓存这份过滤，结果相册会**显示为空**：
     * 派生状态只在登记到依赖时重算，而这条链（photos → albumPhotos → keywordBase →
     * ordered → groups）嵌套太深，某一环没登记上就永远停在空表。性能收益抵不上这个风险，
     * 现在老老实实现算 —— 卡顿的真正来源（长按把整表 copy 一遍）已经用选中集合解决了。
     */
    val albumPhotos: List<PhotoItem> get() {
        val a = album
        return when {
            a == null -> emptyList()
            a.isAll -> if (hiddenAlbums.isEmpty()) photos else photos.filter { it.dirPath !in hiddenAlbums }
            else -> photos.filter { it.dirPath == a.path }
        }
    }

    /**
     * 上面那份的别名。
     *
     * 相册页里用同名局部变量 `albumPhotos` 做了遮蔽（为了离场那一帧取旧相册的数据），
     * 而"当前相册"这一页本身想直接复用外面这份 —— 起个不同的名字才引用得到。
     */
    val outerAlbumPhotos: List<PhotoItem> get() = albumPhotos

    fun isSaveAs(item: PhotoItem): Boolean =
        AlbumStore.shouldSaveAsFor(item.dirPath, currentAlbum?.key, saveAsAlbums)

    var navBottom by mutableStateOf(0.dp)
    var gpsPlanJob by mutableStateOf<Job?>(null)
    var refreshOverlayHook: ((GpsCluster.Plan?) -> Unit)? = { plan -> runRefreshOverlayHook(plan) }
    var reloadCurrent: (() -> Unit)? = { refreshAlbum() }
    var loadAllForGps: (() -> Unit)? = { runLoadAllForGps() }
    val albumListState = LazyGridState()
    val albumGridStates = HashMap<String, LazyGridState>()
    var gridState: LazyGridState by mutableStateOf(LazyGridState())
    var keywordBase: List<PhotoItem> = emptyList()
    var ordered: List<PhotoItem> = emptyList()
    var groups: List<Pair<String, List<PhotoItem>>> = emptyList()
    val selectedCount: Int get() = if (selectionMode) ordered.count { it.path in selectionState.pathSet } else 0
    fun scopeItems(): List<PhotoItem> {
        if (!selectionMode) return ordered
        val byPath = ordered.associateBy { it.path }
        return selectionState.paths.mapNotNull { byPath[it] }
    }
    val viewerItems: List<PhotoItem> get() = if (viewerIndex == null) ordered else {
        val paths = viewerPaths
        if (paths == null) ordered else {
            val byPath = photos.associateBy { it.path }
            paths.mapNotNull { byPath[it] }
        }
    }
}
