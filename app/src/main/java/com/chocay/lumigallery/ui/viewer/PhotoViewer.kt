package com.chocay.lumigallery.ui.viewer

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.chocay.lumigallery.R
import com.chocay.lumigallery.backup.PtBackup
import com.chocay.lumigallery.file.FileOpen
import com.chocay.lumigallery.file.MediaTransfer
import com.chocay.lumigallery.file.formatDuration
import com.chocay.lumigallery.location.GeoCoder
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.media.MediaRefresh
import com.chocay.lumigallery.media.MotionPhoto
import com.chocay.lumigallery.media.PhotoComment
import com.chocay.lumigallery.media.PhotoRotation
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.media.rememberImage
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.model.ParamsFormat
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.ShootingParams
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppDropdownDivider
import com.chocay.lumigallery.ui.components.AppDropdownMenu
import com.chocay.lumigallery.ui.components.AppDropdownMenuItem
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.BindBackdropPagerScroll
import com.chocay.lumigallery.ui.components.LiquidGlassSurface
import com.chocay.lumigallery.ui.components.LiquidGlassTopBarContainer
import com.chocay.lumigallery.ui.components.LocalBackdropBlurState
import com.chocay.lumigallery.ui.components.MiddleTruncatedFilename
import com.chocay.lumigallery.ui.components.backdropSource
import com.chocay.lumigallery.ui.components.rememberBackdropBlurState
import com.chocay.lumigallery.ui.components.rememberFloatingBarMetrics
import com.chocay.lumigallery.ui.components.SolidPlayIcon
import com.chocay.lumigallery.ui.components.SolidStopIcon
import com.chocay.lumigallery.ui.components.TOP_BAR_HEIGHT
import com.chocay.lumigallery.ui.components.TimePart
import com.chocay.lumigallery.ui.components.TinyTag
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 抽屉里卡片的圆角 */
internal val SHEET_CARD_CORNER = AppRadius.card

private val VIEWER_HEADER_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")
private val VIEWER_HEADER_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** tooltip 与参数格上缘的间距：贴近格子上方又刚好让开按压指尖 */
internal val TIP_GAP = 10.dp

/** 抽屉内容的左右留白 */
internal val SHEET_PAD = 12.dp

/** 卡与卡之间的间距 */
internal val SHEET_GAP = 10.dp

/** 把手到第一张卡片的间距（设计稿里仪表卡贴得更近） */
internal val SHEET_GAP_TIGHT = 4.dp

/**
 * 把手条的高度。
 *
 * 整条都是拖动区，所以不需要原来那种"把手 + 按钮行"的 64dp 头部了 ——
 * 按钮挪到了顶栏的「⋯」菜单里，最低档露出来的只有仪表卡。
 */
internal val SHEET_HANDLE_HEIGHT = 20.dp

/**
 * 详情页：上半张图（左右滑动切换、双指放大），下半是参数与时间。
 *
 * 布局是**上下三段**：顶栏 → 照片区（weight 1f）→ 抽屉（固定高度）。
 * 三者互不重叠，照片超出自己那块区域的部分由 `clipToBounds` 裁掉，
 * 所以"放大后压到顶栏/抽屉上"在结构上不可能发生。
 */
@Composable
fun PhotoViewer(
    items: List<PhotoItem>,
    initialIndex: Int,
    onClose: () -> Unit,
    onEditTime: (PhotoItem, TimePart) -> Unit,
    onDelete: (PhotoItem) -> Unit,
    onDiagnose: (PhotoItem) -> Unit,
    onShowMap: (PhotoItem) -> Unit,
    /** 翻页时把当前页回给上层，供地图/选点返回后恢复位置 */
    onPageChanged: (Int) -> Unit,
    onSetLocation: (PhotoItem) -> Unit,
    onModifyLocation: (PhotoItem) -> Unit,
    onClearLocation: (PhotoItem) -> Unit,
    onRestoreLocation: (PhotoItem) -> Unit,
    /** 「恢复原始数据」：按文件里的备份（EXIF UserComment）把名字/时间/位置改回去 */
    onRestoreBackup: (PhotoItem) -> Unit,
    /**
     * 备份状态的版本号。
     *
     * 恢复成功后备份会被删掉，可路径没变 —— 菜单里的「恢复原始数据」得跟着消失。
     * 用一个自增的号当重读的触发点，比拿 exifTime/坐标拼 key 稳。
     */
    backupEpoch: Int,
    /** 详情页刷新触发计数（切回前台 / 重新打开时重读磁盘 EXIF，同步其他软件对时间或参数的修改） */
    refreshEpoch: Int = 0,
    onRefreshItem: (PhotoItem) -> Unit = {},
    onMoveToAlbum: ((PhotoItem) -> Unit)? = null,
    onCopyToAlbum: ((PhotoItem) -> Unit)? = null,
    onFindSimilar: ((PhotoItem) -> Unit)? = null,
    saveAsOnModify: Boolean = false,
    isSaveAsForItem: (PhotoItem) -> Boolean = { saveAsOnModify },
    onSavedAsCreated: (sourcePath: String, newItem: PhotoItem, notice: String) -> Unit = { _, _, _ -> },
    onMessage: (String) -> Unit,
    applying: Boolean
) {
    if (items.isEmpty()) return
    val start = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = start) { items.size }
    var zoomed by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val current = items.getOrNull(pagerState.currentPage) ?: items[start]
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(current.path, refreshEpoch) {
        onRefreshItem(current)
    }

    var motionRange by remember(current.path) { mutableStateOf<MotionPhoto.VideoRange?>(null) }
    var motionPlaying by remember(current.path) { mutableStateOf(false) }
    LaunchedEffect(current.path, current.isMotionPhoto) {
        motionRange = if (!current.isVideo && current.isMotionPhoto) {
            withContext(Dispatchers.IO) { MotionPhoto.findEmbeddedMp4(java.io.File(current.path)) }
        } else null
    }

    // 本次浏览里手动转过的角度：**只在内存里**，不点「保存旋转」就随组合一起丢掉。
    val pendingRotation = remember { mutableStateMapOf<String, Int>() }
    var rotationEpoch by remember { mutableIntStateOf(0) }
    val savedRotation = remember(current.path, rotationEpoch) { PhotoRotation.of(ctx, current.path) }
    val shownRotation = pendingRotation[current.path] ?: savedRotation

    // 当前这张有没有「原始数据」备份：有才在菜单里给「恢复元数据」；
    // 若备份里有原生位置且与当前位置不同，还在菜单里给「还原位置」。
    var backupData by remember(current.path) { mutableStateOf<PtBackup.Data?>(null) }
    LaunchedEffect(current.path, backupEpoch) {
        backupData = withContext(Dispatchers.IO) { PtBackup.read(current.path) }
    }
    val hasBackup = backupData != null
    val canRestoreLoc = !current.isVideo && PtBackup.canRestoreOriginalLocation(
        backup = backupData,
        curLat = current.params.lat,
        curLon = current.params.lon,
        curGpsMarker = current.params.gpsSource
    )
    var restoreConfirmPending by remember { mutableStateOf<PhotoItem?>(null) }
    val scope = rememberCoroutineScope()
    var commentEpoch by remember { mutableIntStateOf(0) }
    var commentEditorOpen by remember { mutableStateOf(false) }
    var commentSaving by remember { mutableStateOf(false) }
    var deleteCommentIndex by remember(current.path) { mutableStateOf<Int?>(null) }
    val canComment = remember(current.path) { PhotoComment.supportsExifComment(current.path) }
    var comments by remember(current.path) { mutableStateOf<List<PtBackup.CommentEntry>>(emptyList()) }
    LaunchedEffect(current.path, commentEpoch, canComment) {
        comments = if (canComment) PhotoComment.load(current.path) else emptyList()
    }

    // 「地点」：坐标逆地理编码成地名。翻页 / 换坐标都重算；GeoCoder 内部按坐标缓存。
    var place by remember { mutableStateOf(true to null as String?) }
    val placeLat = current.params.lat
    val placeLon = current.params.lon
    LaunchedEffect(current.path, placeLat, placeLon) {
        val p = if (placeLat != null && placeLon != null) GeoPoint(placeLat, placeLon) else null
        if (p == null || !p.isValid) {
            place = false to null
        } else {
            place = true to null
            // 结果回来前可能已经翻到别的照片了，只回写仍是当前键的结果
            val result = GeoCoder.resolve(ctx, p)
            place = false to result
        }
    }

    // 翻页时清掉缩放锁：放大的照片被滑走后它直接离场，没机会回调 onZoomChanged(false)。
    // 同时把当前页回写，地图盖上来再返回时才能停在原页。
    LaunchedEffect(pagerState.currentPage) {
        zoomed = false
        onPageChanged(pagerState.currentPage)
    }

    androidx.activity.compose.BackHandler { onClose() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 灯箱底色：浅色白、深色黑。抽屉外面垫同一色，圆角两侧才不会露出另一种底色。
        val lightbox = if (isSystemInDarkTheme()) Color.Black else Color.White
        // 抽屉与顶栏都用页面背景（#F4F5F7 / #0F1115），卡片用纯白 surfaceCard
        val appColors = AppColor.colors
        val pageBg = appColors.surfaceChrome
        val density = LocalDensity.current
        val fullPx = with(density) { maxHeight.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        // 缓存正常状态栏高度，防止进入/退出全屏切换系统状态栏时 topBarPx 突然跳变导致过渡动画闪烁
        val statusBarNowPx = WindowInsets.statusBars.getTop(density)
        var cachedStatusBarPx by remember { mutableIntStateOf(statusBarNowPx) }
        var fullscreen by remember { mutableStateOf(false) }
        if (!fullscreen && statusBarNowPx > cachedStatusBarPx) {
            cachedStatusBarPx = statusBarNowPx
        }
        val view = LocalView.current
        LaunchedEffect(fullscreen) {
            val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>()
                .firstOrNull()
            val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
            if (controller != null) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (fullscreen) controller.hide(WindowInsetsCompat.Type.statusBars())
                else controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                val activity = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
                    .filterIsInstance<Activity>()
                    .firstOrNull()
                activity?.window?.let {
                    WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
        val fsProgress by animateFloatAsState(
            targetValue = if (fullscreen) 1f else 0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "viewerFullscreen"
        )
        val stageBg = lerp(lightbox, Color.Black, fsProgress)

        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val navBottomPx = with(density) { navBottom.toPx() }
        val topBarPx = with(density) { TOP_BAR_HEIGHT.toPx() } + cachedStatusBarPx

        // 最低档（BOTTOM 悬浮液态玻璃胶囊态）：与全应用悬浮底栏共用同心圆角、边距、高度与离底间距
        val barMetrics = rememberFloatingBarMetrics()
        val initialDrawerTier = remember { ViewerDrawerPrefs.loadInitialTier(ctx) }
        val pillLiftDp = barMetrics.bottomMargin
        val pillLiftPx = with(density) { pillLiftDp.toPx() }
        val pillBodyPx = with(density) {
            maxOf(
                barMetrics.barHeight.toPx(),
                (10.dp + 12.dp + 3.dp + 4.dp).toPx() + AppText.SecondaryLine.toPx() + AppText.MicroLine.toPx()
            )
        }
        val minPx = pillBodyPx + pillLiftPx
        // 最高档（full）：抽屉顶边正好贴住顶栏底边 —— "和顶栏刚好闭合"，灯箱被压到 0 高。
        val maxPx = (fullPx - topBarPx).coerceAtLeast(minPx + 1f)
        // 中档（默认）：复用全应用统一中等高度算法（照片区留成横向 4:3 满宽）
        val defaultPx = com.chocay.lumigallery.ui.components.computeStandardMediumSheetHeightPx(
            screenHeightPx = fullPx,
            screenWidthPx = widthPx,
            statusBarHeightPx = cachedStatusBarPx.toFloat(),
            topBarHeightPx = with(density) { TOP_BAR_HEIGHT.toPx() },
            minHeightPx = minPx,
            maxHeightPx = maxPx
        )
        var sheetPx by remember {
            mutableFloatStateOf(
                if (initialDrawerTier == ViewerDrawerTier.BOTTOM) minPx else defaultPx
            )
        }
        var sheetJob by remember { mutableStateOf<Job?>(null) }
        LaunchedEffect(minPx, maxPx) {
            sheetPx = sheetPx.coerceIn(minPx, maxPx)
        }

        fun snapSheetTo(goal: Float) {
            val targetTier = ViewerDrawerPrefs.resolveTierForPx(goal, minPx, defaultPx, maxPx)
            ViewerDrawerPrefs.saveTier(ctx, targetTier)
            sheetJob?.cancel()
            sheetJob = scope.launch {
                try {
                    animate(
                        initialValue = sheetPx,
                        targetValue = goal,
                        animationSpec = spring(
                            dampingRatio = 0.84f,
                            stiffness = 400f
                        )
                    ) { v, _ -> sheetPx = v }
                } finally {
                    sheetJob = null
                }
            }
        }

        val latestSaveDrawerOnDispose by rememberUpdatedState {
            if (sheetJob == null) {
                val curTier = ViewerDrawerPrefs.resolveTierForPx(sheetPx, minPx, defaultPx, maxPx)
                ViewerDrawerPrefs.saveTier(ctx, curTier)
            }
        }
        DisposableEffect(Unit) {
            onDispose { latestSaveDrawerOnDispose() }
        }

        /** 松手或快速轻扫后吸到目标档位（最低 / 中 / 最高） */
        fun snapSheet(velocityY: Float = 0f) {
            snapSheetTo(resolveSheetSnapTarget(sheetPx, velocityY, minPx, defaultPx, maxPx))
        }

        // 三档逐级缩放状态机：
        // - 最小档（MIN）：抽屉在中部 defaultPx，照片 1x 撑满中部灯箱；
        // - 正常档（NORMAL）：抽屉在底部 minPx（或全屏），照片 1x 撑满底部大灯箱；
        // - 放大档（ZOOMED）：抽屉在底部 minPx（或全屏），照片在 (1x, MAX_ZOOM] 任意连续倍率停留；
        // 仅双击最小档进入放大档时自动收拢抽屉到底部，从放大档回退只停在正常档而不跨级跳回最小档。
        var wasZoomed by remember { mutableStateOf(false) }
        var pinchDrivingSheet by remember { mutableStateOf(false) }
        var pinchStartSheetPx by remember { mutableFloatStateOf(defaultPx) }
        val currentZoomTier = resolveViewerZoomTier(
            zoomed = zoomed,
            fullscreen = fullscreen,
            sheetPx = sheetPx,
            minPx = minPx,
            defaultPx = defaultPx
        )
        LaunchedEffect(zoomed) {
            if (zoomed == wasZoomed) return@LaunchedEffect
            wasZoomed = zoomed
            if (zoomed) {
                pinchDrivingSheet = false
                if (!fullscreen && sheetPx > minPx + 2f && sheetPx <= defaultPx + 36f) {
                    snapSheetTo(minPx)
                }
            }
        }

        val dragState = rememberDraggableState { delta ->
            sheetJob?.cancel()
            sheetPx = (sheetPx - delta).coerceIn(minPx, maxPx)
        }

        // 参数区滚到顶后继续下拉 → 无缝接管为「往下收抽屉」；
        // 抽屉在默认中部位置时，参数区内部上滑应先滚参数而不是直接拉高抽屉到顶部；
        // 且单次从已滚动位置往下滑/轻扫时，最多只滚回参数区顶部，必须从顶部再次下拉才收起抽屉。
        val paramScroll = rememberScrollState()
        var draggingSheetViaScroll by remember { mutableStateOf(false) }
        var dragCeilingPx by remember { mutableFloatStateOf(defaultPx) }
        var scrolledContentInGesture by remember { mutableStateOf(false) }
        LaunchedEffect(paramScroll.isScrollInProgress, draggingSheetViaScroll) {
            if (!paramScroll.isScrollInProgress && !draggingSheetViaScroll) {
                scrolledContentInGesture = false
            }
        }
        val sheetScroll = object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (paramScroll.value > 0) {
                    scrolledContentInGesture = true
                }
                if (paramScroll.value <= 0 && draggingSheetViaScroll) {
                    if (available.y < 0f && sheetPx >= dragCeilingPx - 0.5f) {
                        draggingSheetViaScroll = false
                        return Offset.Zero
                    }
                    if (available.y > 0f && sheetPx <= minPx) {
                        return Offset.Zero
                    }
                    sheetJob?.cancel()
                    val next = (sheetPx - available.y).coerceIn(minPx, dragCeilingPx)
                    val consumedY = sheetPx - next
                    sheetPx = next
                    draggingSheetViaScroll = next < dragCeilingPx - 0.5f
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (consumed.y != 0f || paramScroll.value > 0) {
                    scrolledContentInGesture = true
                }
                if (available.y > 0f &&
                    paramScroll.value <= 0 &&
                    (!scrolledContentInGesture || draggingSheetViaScroll) &&
                    sheetPx > minPx
                ) {
                    if (!draggingSheetViaScroll) {
                        dragCeilingPx = if (sheetPx > defaultPx + 12f) maxPx else defaultPx
                    }
                    sheetJob?.cancel()
                    val dy = minOf(available.y, sheetPx - minPx)
                    sheetPx -= dy
                    draggingSheetViaScroll = true
                    return Offset(0f, dy)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (draggingSheetViaScroll) {
                    snapSheetTo(resolveSheetSnapTarget(sheetPx, available.y, minPx, defaultPx, dragCeilingPx))
                    draggingSheetViaScroll = false
                    scrolledContentInGesture = false
                    return available
                }
                if (paramScroll.value > 0) {
                    scrolledContentInGesture = true
                }
                draggingSheetViaScroll = false
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val blockedByContent = scrolledContentInGesture
                scrolledContentInGesture = false
                draggingSheetViaScroll = false
                if (!blockedByContent && paramScroll.value <= 0 && available.y > 300f && sheetPx > minPx) {
                    snapSheet(available.y)
                    return available
                }
                val nearAnchor = kotlin.math.abs(sheetPx - minPx) <= 0.5f ||
                    kotlin.math.abs(sheetPx - defaultPx) <= 0.5f ||
                    kotlin.math.abs(sheetPx - maxPx) <= 0.5f
                if (!nearAnchor) {
                    snapSheet(available.y)
                }
                return Velocity.Zero
            }
        }

        // 抽屉连续形变进度：0f = 底部悬浮液态玻璃胶囊；1f = 中部 4:3 及以上满宽抽屉
        val expandT = if (defaultPx > minPx + 1f) {
            ((sheetPx - minPx) / (defaultPx - minPx)).coerceIn(0f, 1f)
        } else 0f
        val glassFraction = 1f - expandT

        // 照片的**尺寸地板** = 中档时 4:3 灯箱的高度。
        // 抽屉往上收（灯箱变矮）时照片保持这个大小；底部悬浮态下灯箱铺满全屏（方案 B），
        // 竖向 16:9 照片 100% 满宽铺满，顶栏与液态玻璃胶囊轻浮于照片上方。
        val floorPx = (fullPx - topBarPx - defaultPx).toInt().coerceAtLeast(1)
        val atPeek = !draggingSheetViaScroll && sheetPx <= minPx + 2f
        val showVideoControls = fullscreen || sheetPx <= minPx + 12f
        val videoControlsBottomPad = if (fullscreen) {
            navBottom
        } else {
            with(density) { minPx.toDp() } + 4.dp
        }

        // 正常档与放大档切换全屏时均锁定基准画布高度与垂直中心补偿，
        // 底部悬浮态（expandT = 0）原本已是全屏画布，单击切纯全屏零缩放零跳动。
        val lockNormalOrZoomedFrame = currentZoomTier != ViewerZoomTier.MIN
        var zoomRefFsProgress by remember { mutableFloatStateOf(fsProgress) }
        if (!lockNormalOrZoomedFrame) {
            zoomRefFsProgress = fsProgress
        }
        val curStagePadTopPx = topBarPx * expandT * (1f - fsProgress)
        val curStagePadBotPx = minOf(sheetPx, defaultPx) * expandT * (1f - fsProgress)
        val refStagePadTopPx = topBarPx * expandT * (1f - zoomRefFsProgress)
        val refStagePadBotPx = minOf(sheetPx, defaultPx) * expandT * (1f - zoomRefFsProgress)
        val zoomTranslationCompY = if (lockNormalOrZoomedFrame) {
            fullscreenCompensationY(refStagePadTopPx, refStagePadBotPx, curStagePadTopPx, curStagePadBotPx)
        } else 0f
        val zoomStageHeightPx = if (lockNormalOrZoomedFrame) {
            (fullPx - refStagePadTopPx - refStagePadBotPx).toInt().coerceAtLeast(1)
        } else 0

        // 预取当前页前后相邻照片：先确保极速首屏图，再预解 2560px 高清预览，兼顾秒开与零闪屏滑动
        LaunchedEffect(pagerState.currentPage, items) {
            if (items.isEmpty()) return@LaunchedEffect
            val cur = pagerState.currentPage
            val near = ((cur - 1).coerceAtLeast(0)..(cur + 1).coerceAtMost(items.lastIndex))
                .mapNotNull { idx -> items[idx].takeUnless { it.isVideo }?.path }
            if (near.isNotEmpty()) {
                ImageLoader.prefetch(near, ImageLoader.FAST_PREVIEW_PX)
            }
            val targets = ((cur - 2).coerceAtLeast(0)..(cur + 2).coerceAtMost(items.lastIndex))
                .mapNotNull { idx -> items[idx].takeUnless { it.isVideo }?.path }
            if (targets.isNotEmpty()) {
                ImageLoader.prefetch(targets, ImageLoader.PREVIEW_PX)
            }
        }

        val backdropBlur = rememberBackdropBlurState(enabled = !current.isVideo && glassFraction > 0.01f && fsProgress < 0.999f)
        BindBackdropPagerScroll(backdropBlur, pagerState)
        LaunchedEffect(current.path, shownRotation, zoomed, glassFraction) {
            if (backdropBlur.enabled) backdropBlur.notifyContentChanged()
        }
        CompositionLocalProvider(LocalBackdropBlurState provides backdropBlur) {
        Box(Modifier.fillMaxSize().background(stageBg)) {
            // ---- 图 / 视频（底部悬浮态铺满全屏，拖至中部平滑收进 4:3 灯箱；抽屉上拉超中档不压缩画布）----
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .backdropSource(backdropBlur)
                    .padding(
                        top = with(density) { curStagePadTopPx.toDp() },
                        bottom = with(density) { curStagePadBotPx.toDp() }
                    )
                    .background(stageBg)
                    // 放大后的照片必须被裁在这块灯箱里，否则会画到顶栏和抽屉上
                    .clipToBounds()
            ) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !zoomed && !scrubbing,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val pageItem = items[page]
                    val isCurrent = pagerState.currentPage == page
                    if (pageItem.isVideo) {
                        VideoStage(
                            path = pageItem.path,
                            initialDurationMs = pageItem.durationMs,
                            isCurrentPage = isCurrent,
                            showControls = showVideoControls,
                            bottomControlPadding = videoControlsBottomPad,
                            onScrubbingChanged = { s ->
                                if (pagerState.currentPage == page) scrubbing = s
                            },
                            onToggleFullscreen = {
                                if (!fullscreen && currentZoomTier == ViewerZoomTier.MIN) {
                                    // 最小档单击：收拢抽屉至底部进入正常档，同时黑底全屏；再次单击保持正常档仅恢复底色与栏位
                                    snapSheetTo(minPx)
                                    fullscreen = true
                                } else {
                                    fullscreen = !fullscreen
                                }
                                menuOpen = false
                            }
                        )
                    } else {
                        MotionPhotoStage(
                            path = pageItem.path,
                            motionRange = if (isCurrent) motionRange else null,
                            motionPlaying = isCurrent && motionPlaying,
                            isCurrentPage = isCurrent,
                            onStopMotion = { motionPlaying = false },
                            initialRotation = pendingRotation[pageItem.path]
                                ?: PhotoRotation.of(ctx, pageItem.path),
                            floorHeightPx = floorPx,
                            zoomStageHeightPx = if (isCurrent) zoomStageHeightPx else 0,
                            fullscreenCompY = if (isCurrent) zoomTranslationCompY else 0f,
                            zoomTier = if (isCurrent) currentZoomTier else ViewerZoomTier.MIN,
                            onPinchTierProgress = { startTier, prog ->
                                if (pagerState.currentPage != page) return@MotionPhotoStage
                                when (startTier) {
                                    ViewerZoomTier.MIN -> {
                                        if (prog > 0f) {
                                            if (!pinchDrivingSheet) {
                                                pinchDrivingSheet = true
                                                pinchStartSheetPx = sheetPx.coerceIn(minPx, defaultPx)
                                            }
                                            sheetJob?.cancel()
                                            sheetPx = (pinchStartSheetPx + (minPx - pinchStartSheetPx) * prog)
                                                .coerceIn(minPx, defaultPx)
                                        } else if (pinchDrivingSheet) {
                                            sheetJob?.cancel()
                                            sheetPx = pinchStartSheetPx
                                        }
                                    }
                                    ViewerZoomTier.NORMAL -> {
                                        if (prog > 0f) {
                                            if (!pinchDrivingSheet) {
                                                pinchDrivingSheet = true
                                                pinchStartSheetPx = if (fullscreen) minPx else sheetPx.coerceAtMost(defaultPx)
                                            }
                                            if (fullscreen) fullscreen = false
                                            sheetJob?.cancel()
                                            sheetPx = (pinchStartSheetPx + (defaultPx - pinchStartSheetPx) * prog)
                                                .coerceIn(minPx, defaultPx)
                                        } else if (pinchDrivingSheet) {
                                            sheetJob?.cancel()
                                            sheetPx = pinchStartSheetPx
                                        }
                                    }
                                    ViewerZoomTier.ZOOMED -> Unit
                                }
                            },
                            onPinchTierEnd = { startTier, commitStep ->
                                if (pagerState.currentPage != page) return@MotionPhotoStage
                                pinchDrivingSheet = false
                                when (startTier) {
                                    ViewerZoomTier.MIN -> {
                                        snapSheetTo(if (commitStep) minPx else defaultPx)
                                    }
                                    ViewerZoomTier.NORMAL -> {
                                        if (!zoomed) {
                                            if (commitStep) {
                                                if (fullscreen) fullscreen = false
                                                snapSheetTo(defaultPx)
                                            } else if (!fullscreen) {
                                                snapSheetTo(minPx)
                                            }
                                        }
                                    }
                                    ViewerZoomTier.ZOOMED -> Unit
                                }
                            },
                            onRotationSettled = { deg -> pendingRotation[pageItem.path] = deg },
                            onZoomChanged = { z ->
                                if (pagerState.currentPage == page) zoomed = z
                            },
                            onToggleFullscreen = {
                                if (!fullscreen && currentZoomTier == ViewerZoomTier.MIN) {
                                    // 最小档单击：收拢抽屉至底部进入正常档，同时黑底全屏；再次单击保持正常档仅恢复底色与栏位
                                    snapSheetTo(minPx)
                                    fullscreen = true
                                } else {
                                    fullscreen = !fullscreen
                                }
                                menuOpen = false
                            }
                        )
                    }
                }
            }

            // ---- 顶栏（底部悬浮态采用实时高斯模糊 + 高对比度磨砂液态玻璃浮于照片上方，拖至中部平滑过渡为实色顶栏与分割线）----
            if (fsProgress < 0.999f) {
                LiquidGlassTopBarContainer(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = -topBarPx * fsProgress
                            alpha = 1f - fsProgress
                        },
                    solidBackground = pageBg,
                    glassFraction = glassFraction
                ) {
                    Box(modifier = Modifier.padding(top = with(density) { cachedStatusBarPx.toDp() })) {
                    AppTopBar(
                        backgroundColor = Color.Transparent,
                        showDivider = expandT > 0.5f,
                        navigationIcon = {
                        AppTopBarIconButton(onClick = onClose, enabled = !fullscreen) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                modifier = Modifier.size(AppSize.topBarIcon)
                            )
                        }
                    },
                    title = {
                        val dt = current.displayTime
                        val showDateHeader = atPeek && dt != null
                        AnimatedContent(
                            targetState = showDateHeader,
                            transitionSpec = {
                                fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                            },
                            label = "viewer_top_bar_title"
                        ) { dateMode ->
                            if (dateMode && dt != null) {
                                val dateText = remember(dt) { dt.format(VIEWER_HEADER_DATE_FMT) }
                                val timeText = remember(dt) { dt.format(VIEWER_HEADER_TIME_FMT) }
                                val locText = GeoCoder.formatCityDistrict(place.second)
                                val hasGps = current.params.gpsLabel != null
                                val subText = if (locText != null) "$timeText | $locText" else timeText
                                Column(
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .then(
                                            if (hasGps && !fullscreen) {
                                                Modifier.clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = { onShowMap(current) }
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    Text(
                                        text = dateText,
                                        fontSize = AppText.Title,
                                        lineHeight = AppText.TitleLine,
                                        fontWeight = FontWeight.Medium,
                                        style = AppTnum.style,
                                        color = appColors.text1,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = subText,
                                            style = AppTnum.secondary,
                                            color = appColors.text2,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (hasGps && locText != null) {
                                            Spacer(Modifier.width(4.dp))
                                            Canvas(Modifier.size(11.dp)) {
                                                val w = size.width
                                                val h = size.height
                                                val arrow = androidx.compose.ui.graphics.Path().apply {
                                                    moveTo(w * 0.92f, h * 0.08f)
                                                    lineTo(w * 0.56f, h * 0.92f)
                                                    lineTo(w * 0.44f, h * 0.56f)
                                                    lineTo(w * 0.08f, h * 0.44f)
                                                    close()
                                                }
                                                drawPath(arrow, color = appColors.primary)
                                            }
                                        }
                                    }
                                }
                            } else {
                                MiddleTruncatedFilename(
                                    filename = current.name,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        if (applying) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = appColors.primary,
                                modifier = Modifier.padding(end = 6.dp).size(16.dp)
                            )
                        }
                        if (!current.isVideo && motionRange != null) {
                            AppTopBarIconButton(
                                onClick = { motionPlaying = !motionPlaying },
                                enabled = !fullscreen
                            ) {
                                if (motionPlaying) {
                                    Canvas(Modifier.size(AppSize.topBarIcon)) {
                                        val s = size.minDimension
                                        drawCircle(
                                            color = appColors.primary,
                                            radius = s * 0.40f,
                                            style = Stroke(width = 1.9.dp.toPx())
                                        )
                                        val side = s * 0.28f
                                        drawRoundRect(
                                            color = appColors.primary,
                                            topLeft = Offset(center.x - side / 2f, center.y - side / 2f),
                                            size = Size(side, side),
                                            cornerRadius = CornerRadius(1.5.dp.toPx())
                                        )
                                    }
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_badge_video),
                                        contentDescription = "播放动态照片",
                                        tint = appColors.text1,
                                        modifier = Modifier.size(AppSize.topBarIcon)
                                    )
                                }
                            }
                        }
                        Box {
                            AppTopBarIconButton(
                                onClick = { menuOpen = true },
                                enabled = !fullscreen
                            ) {
                                Icon(
                                    Icons.Rounded.MoreVert,
                                    contentDescription = "更多",
                                    modifier = Modifier.size(AppSize.topBarIcon)
                                )
                            }
                            AppDropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                if (shownRotation != savedRotation) {
                                    AppDropdownMenuItem(
                                        text = "保存旋转（${shownRotation}°）",
                                        onClick = {
                                            val targetItem = current
                                            val targetPath = targetItem.path
                                            val targetDeg = shownRotation
                                            menuOpen = false
                                            scope.launch {
                                                val itemSaveAs = isSaveAsForItem(targetItem)
                                                val forked = if (itemSaveAs) {
                                                    withContext(Dispatchers.IO) {
                                                        val clone = MediaTransfer.cloneForSaveAs(java.io.File(targetPath))
                                                            ?: return@withContext null
                                                        val res = PhotoRotation.saveOrientation(ctx, clone.absolutePath, targetDeg)
                                                        if (res == PhotoRotation.SaveOutcome.NO_CHANGE) {
                                                            runCatching { clone.delete() }
                                                            res to null
                                                        } else {
                                                            MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                                                            ImageLoader.invalidate(clone.absolutePath)
                                                            val fresh = PhotoScanner.scanFiles(
                                                                ctx,
                                                                listOf(clone to clone.extension.lowercase())
                                                            ).firstOrNull() ?: targetItem.copy(file = clone)
                                                            res to fresh
                                                        }
                                                    }
                                                } else null

                                                if (itemSaveAs) {
                                                    if (forked == null) {
                                                        onMessage("另存新文件失败")
                                                        return@launch
                                                    }
                                                    val (res, fresh) = forked
                                                    pendingRotation.remove(targetPath)
                                                    rotationEpoch++
                                                    if (fresh != null) {
                                                        onSavedAsCreated(targetPath, fresh, "已另存为 ${fresh.name}")
                                                    } else {
                                                        onMessage("方向未变化")
                                                    }
                                                } else {
                                                    val res = PhotoRotation.saveOrientation(ctx, targetPath, targetDeg)
                                                    pendingRotation.remove(targetPath)
                                                    rotationEpoch++
                                                    onMessage(
                                                        when (res) {
                                                            PhotoRotation.SaveOutcome.SAVED_IN_EXIF -> "已将旋转方向写入照片文件"
                                                            PhotoRotation.SaveOutcome.SAVED_LOCAL_ONLY -> "当前格式不支持写 EXIF，已仅在本应用内保存"
                                                            PhotoRotation.SaveOutcome.NO_CHANGE -> "方向未变化"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    )
                                    AppDropdownMenuItem(
                                        text = "还原方向",
                                        onClick = {
                                            pendingRotation[current.path] = savedRotation
                                            menuOpen = false
                                        }
                                    )
                                    AppDropdownDivider()
                                }
                                AppDropdownMenuItem(
                                    text = "诊断信息",
                                    onClick = {
                                        menuOpen = false
                                        onDiagnose(current)
                                    }
                                )
                                AppDropdownMenuItem(
                                    text = "打开方式",
                                    onClick = {
                                        menuOpen = false
                                        val r = FileOpen.open(ctx, current.path)
                                        if (!r.ok) onMessage(r.message ?: "无法打开此文件")
                                    }
                                )
                                if (onMoveToAlbum != null || onCopyToAlbum != null) {
                                    AppDropdownDivider()
                                    if (onMoveToAlbum != null) {
                                        AppDropdownMenuItem(
                                            text = "移动到相册",
                                            onClick = {
                                                menuOpen = false
                                                onMoveToAlbum(current)
                                            }
                                        )
                                    }
                                    if (onCopyToAlbum != null) {
                                        AppDropdownMenuItem(
                                            text = "复制到相册",
                                            onClick = {
                                                menuOpen = false
                                                onCopyToAlbum(current)
                                            }
                                        )
                                    }
                                }
                                if (canRestoreLoc) {
                                    AppDropdownMenuItem(
                                        text = "还原位置",
                                        onClick = {
                                            menuOpen = false
                                            onRestoreLocation(current)
                                        }
                                    )
                                } else if (current.params.gpsSourceLabel != null && backupData?.hasGps != true) {
                                    AppDropdownMenuItem(
                                        text = "清除位置",
                                        onClick = {
                                            menuOpen = false
                                            onClearLocation(current)
                                        }
                                    )
                                }
                                if (hasBackup) {
                                    AppDropdownMenuItem(
                                        text = "恢复元数据",
                                        onClick = {
                                            menuOpen = false
                                            restoreConfirmPending = current
                                        }
                                    )
                                }
                                AppDropdownDivider()
                                AppDropdownMenuItem(
                                    text = "删除",
                                    danger = true,
                                    onClick = {
                                        menuOpen = false
                                        onDelete(current)
                                    }
                                )
                            }
                        }
                    }
                    )
                    }
                }
            }

            // ---- 底部液态玻璃悬浮胶囊 ⇄ 满宽参数抽屉（一镜到底连续形变，单击进纯全屏时下滑淡出）----
            if (fsProgress < 0.999f) {
                val sideMargin = lerpDp(barMetrics.horizontalMargin, 0.dp, expandT)
                val bottomMargin = lerpDp(pillLiftDp, 0.dp, expandT)
                val topCorner = lerpDp(barMetrics.cornerRadius, 20.dp, expandT)
                val bottomCorner = lerpDp(barMetrics.cornerRadius, 0.dp, expandT)
                val drawerShape = RoundedCornerShape(
                    topStart = topCorner,
                    topEnd = topCorner,
                    bottomStart = bottomCorner,
                    bottomEnd = bottomCorner
                )
                val drawerH = with(density) {
                    (sheetPx - with(density) { bottomMargin.toPx() }).coerceAtLeast(pillBodyPx).toDp()
                }
                val handleH = lerpDp(10.dp, SHEET_HANDLE_HEIGHT, expandT)
                val contentPadH = lerpDp(8.dp, SHEET_PAD, expandT)
                val gaugeVertPad = lerpDp(6.dp, 12.dp, expandT)
                val detailAlpha = ((expandT - 0.12f) / 0.50f).coerceIn(0f, 1f)

                LiquidGlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = sideMargin, end = sideMargin, bottom = bottomMargin)
                        .height(drawerH)
                        .graphicsLayer {
                            translationY = sheetPx * fsProgress
                            alpha = 1f - fsProgress
                        },
                    shape = drawerShape,
                    shadowElevation = lerpDp(barMetrics.shadowElevation, 6.dp, expandT),
                    solidBackground = pageBg,
                    glassFraction = glassFraction
                ) {
                    Column(Modifier.fillMaxSize()) {
                        if (expandT > 0.5f) {
                            AppDivider(
                                color = appColors.line.copy(alpha = ((expandT - 0.5f) * 2f).coerceIn(0f, 1f))
                            )
                        }
                        // 拖拽把手：悬浮胶囊态为精简微指示条，展开后过渡为 20dp 常规把手
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(handleH)
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = dragState,
                                    enabled = !fullscreen,
                                    onDragStopped = { vel -> snapSheet(vel) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier
                                    .size(width = lerpDp(28.dp, 36.dp, expandT), height = 3.5.dp)
                                    .clip(CircleShape)
                                    .background(appColors.grabber.copy(alpha = 0.65f + 0.35f * expandT))
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                // 每次新手指落屏时同步判定是否已滚到顶部：
                                // 避免上一次惯性滚动被手指打断导致 onPostFling/LaunchedEffect 未复位 scrolledContentInGesture，
                                // 进而出现「已停在首行却再次下滑拖不动抽屉」的问题。
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        scrolledContentInGesture = paramScroll.value > 0
                                        draggingSheetViaScroll = false
                                    }
                                }
                                // nestedScroll 必须挂在 verticalScroll 外层（Modifier 链前面），
                                // 否则 verticalScroll 无法把触顶后的余量事件冒泡给 sheetScroll！
                                .nestedScroll(sheetScroll)
                                .verticalScroll(paramScroll, enabled = !fullscreen && !atPeek)
                                // 底部胶囊态整块都能往上拖展开详细参数
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = dragState,
                                    enabled = !fullscreen && atPeek,
                                    onDragStopped = { vel -> snapSheet(vel) }
                                )
                                .padding(horizontal = contentPadH)
                        ) {
                            // 仪表卡整块也能拖抽屉；底部态直接融入液态玻璃胶囊，展开时平滑显现纯白卡片底
                            Box(
                                modifier = Modifier
                                    .padding(top = lerpDp(0.dp, SHEET_GAP_TIGHT, expandT))
                                    .draggable(
                                        orientation = Orientation.Vertical,
                                        state = dragState,
                                        enabled = !fullscreen,
                                        onDragStopped = { vel -> snapSheet(vel) }
                                    )
                            ) {
                                GaugeCard(
                                    params = current.params,
                                    cardBgAlpha = expandT,
                                    verticalPad = gaugeVertPad
                                )
                            }
                            if (expandT > 0.04f) {
                                Column(
                                    modifier = Modifier.graphicsLayer { alpha = detailAlpha }
                                ) {
                                    TimeCard(
                                        item = current,
                                        onEditShot = { onEditTime(current, TimePart.SHOT) },
                                        onEditModify = { onEditTime(current, TimePart.MODIFY) }
                                    )
                                    LocationCard(
                                        item = current,
                                        place = place,
                                        onShowMap = { onShowMap(current) },
                                        onSetLocation = { onSetLocation(current) },
                                        onModifyLocation = { onModifyLocation(current) }
                                    )
                                    GridCard(
                                        rows = paramGridRows(current.params),
                                        modifier = Modifier.padding(top = SHEET_GAP)
                                    )
                                    FileCard(
                                        item = current,
                                        onCopyPath = {
                                            clipboard.setText(AnnotatedString(current.path))
                                            onMessage("已复制此路径")
                                        }
                                    )
                                    if (canComment) {
                                        CommentCard(
                                            comments = comments,
                                            onAdd = { commentEditorOpen = true },
                                            onDelete = { idx -> deleteCommentIndex = idx }
                                        )
                                    }
                                    Spacer(Modifier.height(26.dp + navBottom))
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    restoreConfirmPending?.let { target ->
        AppAlertDialog(
            onDismissRequest = { restoreConfirmPending = null },
            title = { Text("确认恢复元数据？") },
            text = {
                Text(
                    "将把「${target.name}」的文件名、拍摄时间、文件修改时间和位置信息还原为首次修改前的状态，并移除备份标记。",
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = AppColor.colors.text2
                )
            },
            confirmButton = {
                AppButton(
                    text = "恢复",
                    onClick = {
                        restoreConfirmPending = null
                        onRestoreBackup(target)
                    },
                    style = AppButtonStyle.Primary,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    onClick = { restoreConfirmPending = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }

    if (canComment && commentEditorOpen) {
        CommentEditorDialog(
            subject = current.name,
            saving = commentSaving,
            onDismiss = { if (!commentSaving) commentEditorOpen = false },
            onSave = { next ->
                if (commentSaving) return@CommentEditorDialog
                val targetItem = current
                val targetPath = targetItem.path
                commentSaving = true
                scope.launch {
                    if (isSaveAsForItem(targetItem)) {
                        val forked = withContext(Dispatchers.IO) {
                            val clone = MediaTransfer.cloneForSaveAs(java.io.File(targetPath))
                                ?: return@withContext null
                            val res = PhotoComment.add(clone.absolutePath, next)
                            if (!res.ok) {
                                runCatching { clone.delete() }
                                res to null
                            } else {
                                MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                                val fresh = PhotoScanner.scanFiles(
                                    ctx,
                                    listOf(clone to clone.extension.lowercase())
                                ).firstOrNull() ?: targetItem.copy(file = clone)
                                res to fresh
                            }
                        }
                        commentSaving = false
                        commentEditorOpen = false
                        if (forked == null) {
                            onMessage("另存新文件失败")
                            return@launch
                        }
                        val (res, fresh) = forked
                        if (res.ok && fresh != null) {
                            commentEpoch++
                            onSavedAsCreated(targetPath, fresh, "已另存为 ${fresh.name}")
                        } else if (res.status == PhotoComment.SaveStatus.NO_FILE_SPACE) {
                            onMessage("图片内部无可用空间，无法写入评论")
                        } else if (res.status == PhotoComment.SaveStatus.EMPTY_TEXT) {
                            onMessage("评论内容不能为空")
                        }
                    } else {
                        val res = PhotoComment.add(targetPath, next)
                        commentSaving = false
                        commentEditorOpen = false
                        if (res.ok) {
                            commentEpoch++
                        } else if (res.status == PhotoComment.SaveStatus.NO_FILE_SPACE) {
                            onMessage("图片内部无可用空间，无法写入评论")
                        } else if (res.status == PhotoComment.SaveStatus.EMPTY_TEXT) {
                            onMessage("评论内容不能为空")
                        }
                    }
                }
            }
        )
    }

    val pendingDelete = if (canComment) {
        deleteCommentIndex?.let { idx -> comments.getOrNull(idx)?.let { idx to it } }
    } else null
    if (pendingDelete != null) {
        val (idx, entry) = pendingDelete
        val preview = entry.text.replace('\n', ' ').let { s ->
            if (s.length > 40) s.take(40) + "…" else s
        }
        AppAlertDialog(
            onDismissRequest = { if (!commentSaving) deleteCommentIndex = null },
            title = { Text("确认删除评论？") },
            text = {
                Text(
                    buildString {
                        append("将删除")
                        if (entry.time.isNotBlank()) append("于 ${entry.time} 添加的")
                        append("评论：「$preview」")
                    },
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = AppColor.colors.text2
                )
            },
            confirmButton = {
                AppButton(
                    text = "删除",
                    enabled = !commentSaving,
                    onClick = {
                        if (commentSaving) return@AppButton
                        val targetItem = current
                        val targetPath = targetItem.path
                        commentSaving = true
                        scope.launch {
                            if (isSaveAsForItem(targetItem)) {
                                val forked = withContext(Dispatchers.IO) {
                                    val clone = MediaTransfer.cloneForSaveAs(java.io.File(targetPath))
                                        ?: return@withContext null
                                    val res = PhotoComment.deleteAt(clone.absolutePath, idx)
                                    if (!res.ok) {
                                        runCatching { clone.delete() }
                                        res to null
                                    } else {
                                        MediaRefresh.forceScan(ctx.applicationContext, clone.absolutePath)
                                        val fresh = PhotoScanner.scanFiles(
                                            ctx,
                                            listOf(clone to clone.extension.lowercase())
                                        ).firstOrNull() ?: targetItem.copy(file = clone)
                                        res to fresh
                                    }
                                }
                                commentSaving = false
                                deleteCommentIndex = null
                                if (forked == null) {
                                    onMessage("另存新文件失败")
                                    return@launch
                                }
                                val (res, fresh) = forked
                                if (res.ok && fresh != null) {
                                    commentEpoch++
                                    onSavedAsCreated(targetPath, fresh, "已另存为 ${fresh.name}")
                                } else if (res.status == PhotoComment.SaveStatus.NO_FILE_SPACE) {
                                    onMessage("图片内部无可用空间，无法修改评论")
                                }
                            } else {
                                val res = PhotoComment.deleteAt(targetPath, idx)
                                commentSaving = false
                                deleteCommentIndex = null
                                if (res.ok) {
                                    commentEpoch++
                                } else if (res.status == PhotoComment.SaveStatus.NO_FILE_SPACE) {
                                    onMessage("图片内部无可用空间，无法修改评论")
                                }
                            }
                        }
                    },
                    style = AppButtonStyle.Danger,
                    fillWidth = true
                )
            },
            dismissButton = {
                AppButton(
                    text = "取消",
                    enabled = !commentSaving,
                    onClick = { deleteCommentIndex = null },
                    style = AppButtonStyle.Secondary,
                    fillWidth = true
                )
            }
        )
    }
}

internal enum class ViewerDrawerTier {
    BOTTOM,
    MIDDLE,
    TOP
}

/**
 * 所有相册详情页共享的抽屉档位记忆：
 * - 首次使用默认位于中部（[ViewerDrawerTier.MIDDLE]）；
 * - 若上次停在底部或中部，下次从任意相册打开详情页都会延续该位置；
 * - 若上次停在顶部展开态（[ViewerDrawerTier.TOP]），下次进入自动回到默认中部。
 */
internal object ViewerDrawerPrefs {
    private const val PREFS = "viewer_drawer_prefs"
    private const val KEY_TIER = "drawer_tier"

    @Volatile
    private var cachedTier: ViewerDrawerTier? = null

    fun resolveTierForPx(
        sheetPx: Float,
        minPx: Float,
        defaultPx: Float,
        maxPx: Float
    ): ViewerDrawerTier {
        val distMin = kotlin.math.abs(sheetPx - minPx)
        val distDef = kotlin.math.abs(sheetPx - defaultPx)
        val distMax = kotlin.math.abs(sheetPx - maxPx)
        return when {
            distMax < distDef && distMax < distMin && maxPx > defaultPx + 12f -> ViewerDrawerTier.TOP
            distMin <= distDef && defaultPx > minPx + 2f -> ViewerDrawerTier.BOTTOM
            else -> ViewerDrawerTier.MIDDLE
        }
    }

    fun normalizeInitialTier(lastTier: ViewerDrawerTier?): ViewerDrawerTier = when (lastTier) {
        ViewerDrawerTier.BOTTOM -> ViewerDrawerTier.BOTTOM
        ViewerDrawerTier.MIDDLE, ViewerDrawerTier.TOP, null -> ViewerDrawerTier.MIDDLE
    }

    fun loadInitialTier(ctx: Context): ViewerDrawerTier {
        cachedTier?.let { return normalizeInitialTier(it) }
        val raw = ctx.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TIER, null)
        val parsed = raw?.let { name -> ViewerDrawerTier.entries.firstOrNull { it.name == name } }
        cachedTier = normalizeInitialTier(parsed)
        return normalizeInitialTier(parsed)
    }

    fun saveTier(ctx: Context, tier: ViewerDrawerTier) {
        val normalized = normalizeInitialTier(tier)
        cachedTier = normalized
        ctx.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TIER, normalized.name)
            .apply()
    }
}

/**
 * 一页照片：显示 + 缩放 / 拖动 / 双指旋转 / 双击放大。
 *
 * **核心思路：把旋转后的照片当成一张"天生就是这个方向"的照片。**
 *
 * 之前是"用 `ContentScale.Fit` 显示原图，再乘一个旋转补偿系数"：Fit 自己会随照片区
 * 高度重算，补偿系数又跟着旋转角重算，两个量互相追，拖抽屉时就会"忽大忽小地闪"。
 *
 * 现在一次性把尺寸算出来交给布局：
 *  1. `containRotated()` 求"这张照片按当前角度完整放进灯箱要多大"的比例 k；
 *  2. `Image` 用**未旋转**的位图比例 × k 作为布局尺寸，并用 `FillBounds` 直接铺满
 *     （不再让 ContentScale 参与任何计算）；
 *  3. 旋转只是叠在上面的一层 `rotationZ`。
 *
 * 于是拖抽屉时 `box` 变 → k 变 → 尺寸在同一帧就跟着变，没有"晚一帧"的抖动；
 * 而放大之后 k 被冻结，拖抽屉只改变露出范围，不会把照片重新缩一遍。
 */
/**
 * 一页照片：显示 + 双指缩放/旋转 + 拖动 + 双击放大。
 *
 * **只做变换，不参与布局。**
 *
 * 之前那版把"旋转后的尺寸"算进布局（`requiredSize` + `FillBounds`），于是
 *  - 旋转角一变就要重新测量、重新摆放，动画每一帧都在改布局；
 *  - 一旦被父约束或其它写入干扰，就不是"动不起来"就是"被拉变形"。
 *
 * 现在固定成：`Image(fillMaxSize, ContentScale.Fit)` —— 布局永远是整块灯箱，
 * 缩放 / 平移 / 旋转全部交给两层 `graphicsLayer`。动画只改 `scale`、`offset`、`rotation`
 * 三个绘制期的量，没有布局参与，所以一定看得见，也不会变形。
 *
 * 旋转后"重新撑满"靠 [fitNow] 这个额外倍率：Fit 已经按未旋转的位图放好了，
 * 再乘上 `containRotated(角度) / containRotated(0)` 就等于"按旋转后的包围盒重新贴合"。
 */
