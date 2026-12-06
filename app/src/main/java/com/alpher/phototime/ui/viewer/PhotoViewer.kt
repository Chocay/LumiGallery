package com.alpher.phototime.ui.viewer

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.alpher.phototime.R
import com.alpher.phototime.backup.PtBackup
import com.alpher.phototime.file.FileOpen
import com.alpher.phototime.file.MediaTransfer
import com.alpher.phototime.file.formatDuration
import com.alpher.phototime.location.GeoCoder
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.media.MediaRefresh
import com.alpher.phototime.media.MotionPhoto
import com.alpher.phototime.media.PhotoComment
import com.alpher.phototime.media.PhotoRotation
import com.alpher.phototime.media.PhotoScanner
import com.alpher.phototime.media.rememberImage
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.model.ParamsFormat
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.ShootingParams
import com.alpher.phototime.ui.components.AppAlertDialog
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppDropdownDivider
import com.alpher.phototime.ui.components.AppDropdownMenu
import com.alpher.phototime.ui.components.AppDropdownMenuItem
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.MiddleTruncatedFilename
import com.alpher.phototime.ui.components.SolidPlayIcon
import com.alpher.phototime.ui.components.SolidStopIcon
import com.alpher.phototime.ui.components.TOP_BAR_HEIGHT
import com.alpher.phototime.ui.components.TimePart
import com.alpher.phototime.ui.components.TinyTag
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 抽屉里卡片的圆角 */
private val SHEET_CARD_CORNER = AppRadius.card

/** tooltip 与参数格上缘的间距：贴近格子上方又刚好让开按压指尖 */
private val TIP_GAP = 10.dp

/** 抽屉内容的左右留白 */
private val SHEET_PAD = 12.dp

/** 卡与卡之间的间距 */
private val SHEET_GAP = 10.dp

/** 把手到第一张卡片的间距（设计稿里仪表卡贴得更近） */
private val SHEET_GAP_TIGHT = 4.dp

/**
 * 把手条的高度。
 *
 * 整条都是拖动区，所以不需要原来那种"把手 + 按钮行"的 64dp 头部了 ——
 * 按钮挪到了顶栏的「⋯」菜单里，最低档露出来的只有仪表卡。
 */
private val SHEET_HANDLE_HEIGHT = 20.dp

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

        // 最低档（peek）：把手 + 仪表卡 + 底部安全区 —— 只露出光圈/快门那一栏，
        // 下面那张卡片正好整张退出可见区。
        var gaugePx by remember { mutableStateOf(0) }
        val handlePx = with(density) { SHEET_HANDLE_HEIGHT.toPx() }
        val gaugeGapPx = with(density) { SHEET_GAP_TIGHT.toPx() }
        val minPx = handlePx + gaugeGapPx + gaugePx + navBottomPx
        // 最高档（full）：抽屉顶边正好贴住顶栏底边 —— "和顶栏刚好闭合"，灯箱被压到 0 高。
        val maxPx = (fullPx - topBarPx).coerceAtLeast(minPx + 1f)
        // 中档（默认）：照片区留成 3:2 满宽那么高
        val photoBoxH = widthPx * 2f / 3f
        val defaultPx = (fullPx - topBarPx - photoBoxH).coerceIn(minPx, maxPx)
        var sheetPx by remember(defaultPx) { mutableFloatStateOf(defaultPx) }
        var sheetJob by remember { mutableStateOf<Job?>(null) }
        LaunchedEffect(minPx, maxPx) {
            sheetPx = sheetPx.coerceIn(minPx, maxPx)
        }

        fun snapSheetTo(goal: Float) {
            sheetJob?.cancel()
            sheetJob = scope.launch {
                try {
                    animate(sheetPx, goal) { v, _ -> sheetPx = v }
                } finally {
                    sheetJob = null
                }
            }
        }

        /** 松手或快速轻扫后吸到目标档位（最低 / 中 / 最高） */
        fun snapSheet(velocityY: Float = 0f) {
            snapSheetTo(resolveSheetSnapTarget(sheetPx, velocityY, minPx, defaultPx, maxPx))
        }

        // 缩放与抽屉联动：
        // - 抽屉在中档默认位置时放大照片 → 自动收起抽屉吸附到底部；
        // - 抽屉在底部或因全屏隐藏时缩小照片 → 自动将抽屉恢复到中部默认位置。
        var wasZoomed by remember { mutableStateOf(false) }
        LaunchedEffect(zoomed) {
            if (zoomed == wasZoomed) return@LaunchedEffect
            wasZoomed = zoomed
            if (zoomed) {
                if (!fullscreen && kotlin.math.abs(sheetPx - defaultPx) <= 36f) {
                    snapSheetTo(minPx)
                }
            } else {
                val atBottom = kotlin.math.abs(sheetPx - minPx) <= 36f
                if (fullscreen || atBottom) {
                    if (fullscreen) fullscreen = false
                    snapSheetTo(defaultPx)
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

        // 照片的**尺寸地板** = 中档时灯箱的高度。
        // 抽屉往上收（灯箱变矮）时照片保持这个大小：需求是"往上拖拽闭合时图片不跟着缩小"；
        // 只有从中档往下拖到最低档（灯箱变高）才让照片跟着放大。
        val floorPx = (fullPx - topBarPx - defaultPx).toInt().coerceAtLeast(1)
        val atPeek = !draggingSheetViaScroll && sheetPx <= minPx + 2f
        val showVideoControls = fullscreen || sheetPx <= minPx + 12f
        val videoControlsBottomPad = navBottom * fsProgress

        Box(Modifier.fillMaxSize().background(stageBg)) {
            // ---- 图 / 视频（全屏时随 fsProgress 平滑铺满上下空间，抽屉向上超中档时不压缩画布避免缩放倍率剧变闪动）----
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = with(density) { (topBarPx * (1f - fsProgress)).toDp() },
                        bottom = with(density) { (minOf(sheetPx, defaultPx) * (1f - fsProgress)).toDp() }
                    )
                    .background(stageBg)
                    // 放大后的照片必须被裁在这块灯箱里，否则会画到顶栏和抽屉上
                    .clipToBounds()
            ) {
                HorizontalPager(
                    state = pagerState,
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
                                fullscreen = !fullscreen
                                menuOpen = false
                            }
                        )
                    } else {
                        MotionPhotoStage(
                            path = pageItem.path,
                            motionRange = if (isCurrent) motionRange else null,
                            motionPlaying = isCurrent && motionPlaying,
                            onStopMotion = { motionPlaying = false },
                            initialRotation = pendingRotation[pageItem.path]
                                ?: PhotoRotation.of(ctx, pageItem.path),
                            floorHeightPx = floorPx,
                            onRotationSettled = { deg -> pendingRotation[pageItem.path] = deg },
                            onZoomChanged = { z ->
                                if (pagerState.currentPage == page) zoomed = z
                            },
                            onToggleFullscreen = {
                                fullscreen = !fullscreen
                                menuOpen = false
                            }
                        )
                    }
                }
            }

            // ---- 顶栏与状态栏同色一体（单击照片进入全屏时向上滑出并淡出）----
            if (fsProgress < 0.999f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = -topBarPx * fsProgress
                            alpha = 1f - fsProgress
                        }
                        .background(pageBg)
                        .padding(top = with(density) { cachedStatusBarPx.toDp() })
                ) {
                    AppTopBar(
                        navigationIcon = {
                        AppTopBarIconButton(onClick = onClose, enabled = !fullscreen) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    title = {
                        MiddleTruncatedFilename(
                            filename = current.name,
                            modifier = Modifier.padding(end = 4.dp)
                        )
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
                                    Canvas(Modifier.size(20.dp)) {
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
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        Box {
                            AppTopBarIconButton(
                                onClick = { menuOpen = true },
                                enabled = !fullscreen
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "更多")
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
                                if (onMoveToAlbum != null || onCopyToAlbum != null || onFindSimilar != null) {
                                    AppDropdownDivider()
                                    if (onFindSimilar != null) {
                                        AppDropdownMenuItem(
                                            text = "按与这张相似排序",
                                            onClick = {
                                                menuOpen = false
                                                onFindSimilar(current)
                                            }
                                        )
                                    }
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

            // ---- 抽屉（单击照片进入全屏时向下滑出并淡出）----
            if (fsProgress < 0.999f) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(with(density) { sheetPx.toDp() })
                        .graphicsLayer {
                            translationY = sheetPx * fsProgress
                            alpha = 1f - fsProgress
                        },
                    color = pageBg,
                    shadowElevation = 6.dp
                ) {
                    Column(Modifier.fillMaxSize()) {
                        AppDivider()
                        // 拖拽把手：整条都是拖动区
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(SHEET_HANDLE_HEIGHT)
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = dragState,
                                    enabled = !fullscreen,
                                    onDragStopped = { vel -> snapSheet(vel) }
                                ),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                Modifier
                                    .padding(top = 6.dp)
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(appColors.grabber)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                // nestedScroll 必须挂在 verticalScroll 外层（Modifier 链前面），
                                // 否则 verticalScroll 无法把触顶后的余量事件冒泡给 sheetScroll！
                                .nestedScroll(sheetScroll)
                                .verticalScroll(paramScroll, enabled = !fullscreen && !atPeek)
                                // 最低档时整块都能往上拖：20dp 的把手当唯一抓手太难按中
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = dragState,
                                    enabled = !fullscreen && atPeek,
                                    onDragStopped = { vel -> snapSheet(vel) }
                                )
                                .padding(horizontal = SHEET_PAD)
                        ) {
                            // 仪表卡整块也能拖抽屉：把手只有 20dp，手指很难稳稳压在上面，
                            // 而这一栏本来就是"抽屉的把手"的延伸，在它上面上下拖最顺手。
                            Box(
                                modifier = Modifier
                                    .padding(top = SHEET_GAP_TIGHT)
                                    .onSizeChanged { gaugePx = it.height }
                                    .draggable(
                                        orientation = Orientation.Vertical,
                                        state = dragState,
                                        enabled = !fullscreen,
                                        onDragStopped = { vel -> snapSheet(vel) }
                                    )
                            ) {
                            GaugeCard(params = current.params)
                        }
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
/**
 * 一页照片：显示 + 双指缩放/旋转 + 拖动 + 双击放大。
 *
 * **只做变换，不参与布局**：`Image(fillMaxSize, ContentScale.Fit)` 永远铺满灯箱这一格，
 * 缩放 / 平移 / 旋转全部交给两层 `graphicsLayer`，所以既不会变形，动画也必然生效。
 *
 * 倍率模型（关键）：屏幕上有一个绘制倍率 [total]，以及**用户意图** [zoomLevel]（相对"贴合灯箱"的倍数）。
 *  - 未放大（`zoomLevel = 1`）：`total` 恒等于 [fillFor]，也就是"边缘始终吸附在灯箱上"；
 *    灯箱变大（拖抽屉）→ fill 变大 → 照片同步变大。
 *  - 放大（`zoomLevel > 1`）：`total = max(当前值, fill × 倍数)` —— 灯箱变大时照片跟着长，
 *    灯箱变小时**保持不缩**（只是溢出得更多），而且**倍数不会被磨平**。
 *  - 任何情况下 `total >= fill`，所以照片永远不会缩到露出灯箱底色。
 *  - 倍数只由"双击 / 捏合"改写，拖抽屉改不动它 —— 所以任何时候都缩得回去，
 *    这也是双击"贴住就放大、放大就还原"这套语义能成立的前提。
 */
@Composable
private fun PhotoPage(
    path: String,
    /** 进页面时的方向（已保存的，或本次浏览中改过的） */
    initialRotation: Int,
    /**
     * 灯箱有效高度的下限（px）。
     *
     * 抽屉往上收时灯箱会变矮，但照片不该跟着缩小 —— 那样看着像"被抽屉挤小了"。
     * 所以算倍率时把高度抬到中档时的灯箱高度，多出来的部分交给 `clipToBounds` 裁掉。
     */
    floorHeightPx: Int,
    /** 手势结束后把角度交给上层暂存 —— 是否落盘由「保存方向」决定 */
    onRotationSettled: (Int) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    val bmp = rememberImage(path, ImageLoader.PREVIEW_PX)
    val bw = bmp?.width ?: 0
    val bh = bmp?.height ?: 0
    var box by remember { mutableStateOf(IntSize.Zero) }

    val latestFloorPx by rememberUpdatedState(floorHeightPx)
    val latestBw by rememberUpdatedState(bw)
    val latestBh by rememberUpdatedState(bh)
    val latestOnRotationSettled by rememberUpdatedState(onRotationSettled)
    val latestOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val latestOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)

    // pointerInput(path) 的手势协程不会随外层重组重跑；每次从 State 读取最新几何与尺寸，
    // 彻底避免放大/全屏/拖拽抽屉后捕获首帧的 `box=0` 或旧尺寸导致拖动卡死。
    fun currentGeoBox(): IntSize = IntSize(box.width, maxOf(box.height, latestFloorPx))
    fun currentBaseSize(gb: IntSize): Pair<Float, Float> {
        val c0 = containRotated(latestBw, latestBh, 0f, gb.width, gb.height)
        return (latestBw * c0) to (latestBh * c0)
    }

    var total by remember(path) { mutableFloatStateOf(1f) }
    var zoomLevel by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    var rotation by remember(path) { mutableFloatStateOf(initialRotation.toFloat()) }
    var settleAngle by remember(path) { mutableFloatStateOf(initialRotation.toFloat()) }

    var gesturing by remember(path) { mutableStateOf(false) }
    var animating by remember(path) { mutableStateOf(false) }
    var zoomJob by remember(path) { mutableStateOf<Job?>(null) }
    var zoomSeq by remember(path) { mutableIntStateOf(0) }
    var snapJob by remember(path) { mutableStateOf<Job?>(null) }
    var startRot by remember(path) { mutableFloatStateOf(0f) }
    var startTotal by remember(path) { mutableFloatStateOf(1f) }
    var startFill by remember(path) { mutableFloatStateOf(1f) }
    var startLevel by remember(path) { mutableFloatStateOf(1f) }
    var rotRaw by remember(path) { mutableFloatStateOf(0f) }
    var zoomRaw by remember(path) { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()

    fun fillIn(b: IntSize, deg: Float): Float {
        val h = maxOf(b.height, latestFloorPx)
        val curW = latestBw
        val curH = latestBh
        if (b.width <= 0 || h <= 0 || curW <= 0 || curH <= 0) return 1f
        val c = containRotated(curW, curH, 0f, b.width, h)
        if (c <= 0f) return 1f
        return containRotated(curW, curH, deg, b.width, h) / c
    }

    fun fillFor(deg: Float): Float = fillIn(box, deg)

    fun fillAt(deg: Float, _p: Float): Float = fillFor(deg)

    fun clampOff(o: Offset, deg: Float, t: Float = total): Offset {
        val gb = currentGeoBox()
        val (baseW, baseH) = currentBaseSize(gb)
        return clampPanWithFloor(o, baseW * t, baseH * t, deg, box, latestFloorPx)
    }

    fun isAtFill(): Boolean = zoomLevel <= 1f + FILL_EPS

    fun levelOf(t: Float, deg: Float): Float = zoomLevelOf(t, fillFor(deg))

    LaunchedEffect(box, bw, bh, floorHeightPx, settleAngle) {
        if (gesturing || animating) return@LaunchedEffect
        val fill = fillFor(settleAngle)
        total = followBox(total, fill, zoomLevel)
        zoomLevel = levelOf(total, settleAngle)
        offset = clampOff(offset, rotation)
    }

    // 上层改角度（保存 / 还原）时同步预览；手势与动画期间绝不插手
    LaunchedEffect(initialRotation) {
        if (!gesturing && !animating && PhotoRotation.snap(rotation) != initialRotation) {
            rotation = initialRotation.toFloat()
            settleAngle = initialRotation.toFloat()
            zoomLevel = 1f
            total = fillFor(initialRotation.toFloat())
            offset = Offset.Zero
        }
    }

    /** 双击缩放：一条进度动画同时驱动 total 与 offset，保证有过渡 */
    fun animateZoomTo(target: Float, anchor: Offset?) {
        val gb = currentGeoBox()
        val fromTotal = total
        val fromOffset = offset
        val ratio = if (fromTotal > 0f) target / fromTotal else 1f
        val goal = if (anchor != null) {
            clampOff(
                Offset(
                    (anchor.x - gb.width / 2f) * (1f - ratio) + fromOffset.x * ratio,
                    (anchor.y - box.height / 2f - (latestFloorPx - box.height).coerceAtLeast(0) / 2f) * (1f - ratio) +
                        fromOffset.y * ratio
                ),
                rotation,
                target
            )
        } else {
            Offset.Zero
        }
        val seq = ++zoomSeq
        zoomJob?.cancel()
        snapJob?.cancel()
        snapJob = null
        animating = true
        latestOnZoomChanged(levelOf(target, rotation) > 1f + FILL_EPS)
        zoomJob = scope.launch {
            var done = false
            try {
                Animatable(0f).animateTo(1f, tween(ZOOM_MS, easing = FastOutSlowInEasing)) {
                    total = fromTotal + (target - fromTotal) * value
                    offset = Offset(
                        fromOffset.x + (goal.x - fromOffset.x) * value,
                        fromOffset.y + (goal.y - fromOffset.y) * value
                    )
                }
                done = true
            } finally {
                if (zoomSeq == seq) {
                    if (done) {
                        total = target
                        offset = goal
                        zoomLevel = levelOf(target, rotation)
                    }
                    animating = false
                    zoomJob = null
                }
            }
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (bmp == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { box = it }
                    // 单击全屏 / 双击放大或还原：把双击等待窗口压到 190ms（默认 300ms 太拖沓），让单击全屏更跟手
                    .pointerInput(path) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = true)
                            val firstUp = waitForUpOrCancellation() ?: return@awaitEachGesture
                            firstUp.consume()
                            val secondDown = withTimeoutOrNull(190L) {
                                awaitFirstDown(requireUnconsumed = true)
                            }
                            if (secondDown == null) {
                                latestOnToggleFullscreen()
                            } else {
                                val secondUp = waitForUpOrCancellation()
                                if (secondUp != null) {
                                    secondUp.consume()
                                    val fill = fillFor(rotation)
                                    if (isAtFill()) animateZoomTo(fill * DOUBLE_TAP_ZOOM, secondDown.position)
                                    else animateZoomTo(fill, null)
                                }
                            }
                        }
                    }
                    // 手势在所有图形变换**之外**：pointerInput 拿到的是所在层的坐标系，
                    // 挂在旋转层里面时右拖会沿"旋转后的轴"走。
                    .pointerInput(path) {
                        val panThreshold = viewConfiguration.touchSlop * 0.35f
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var panSlopReached = false
                            var downAccum = Offset.Zero
                            do {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.count { it.pressed }
                                if (pressed >= 2) {
                                    if (!gesturing) {
                                        gesturing = true
                                        panSlopReached = true
                                        zoomJob?.cancel()
                                        snapJob?.cancel()
                                        snapJob = null
                                        animating = false
                                        startRot = rotation
                                        startTotal = total
                                        startFill = fillFor(settleAngle)
                                        startLevel = zoomLevel
                                        rotRaw = 0f
                                        zoomRaw = 1f
                                    }
                                    val dz = event.calculateZoom()
                                    if (dz.isFinite() && dz > 0f) {
                                        zoomRaw = (zoomRaw * dz).coerceIn(0.1f, 10f)
                                    }
                                    val eff = when {
                                        zoomRaw > 1f + ZOOM_DEAD_ZONE -> zoomRaw - ZOOM_DEAD_ZONE
                                        zoomRaw < 1f - ZOOM_DEAD_ZONE -> zoomRaw + ZOOM_DEAD_ZONE
                                        else -> 1f
                                    }
                                    val dr = event.calculateRotation()
                                    if (dr.isFinite()) rotRaw += dr
                                    val rotDelta = when {
                                        kotlin.math.abs(rotRaw) <= ROT_DEAD_ZONE -> 0f
                                        else -> rotRaw - kotlin.math.sign(rotRaw) * ROT_DEAD_ZONE
                                    }
                                    if (rotDelta != 0f) rotation = startRot + rotDelta
                                    if (eff != 1f) {
                                        total = (startTotal * eff).coerceIn(startFill, startFill * MAX_ZOOM)
                                        zoomLevel = levelOf(total, settleAngle)
                                    }
                                    if (total > startFill + 0.01f) offset += event.calculatePan()
                                    event.changes.forEach { it.consume() }
                                    latestOnZoomChanged(zoomLevel > 1f + FILL_EPS)
                                } else if (zoomLevel > 1f + FILL_EPS || total > fillFor(settleAngle) * (1f + FILL_EPS)) {
                                    // 放大后单指拖动：越过微抖死区后，后续任意小位移都立即跟手，不再丢低速拖动增量
                                    val pan = event.calculatePan()
                                    if (pan != Offset.Zero) {
                                        downAccum += pan
                                        if (panSlopReached || gesturing || downAccum.getDistance() > panThreshold) {
                                            if (!panSlopReached) {
                                                panSlopReached = true
                                                offset += downAccum
                                            } else {
                                                offset += pan
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                    }
                                }
                                offset = clampOff(offset, rotation)
                            } while (event.changes.any { it.pressed })

                            if (!gesturing) return@awaitEachGesture
                            gesturing = false

                            val goal = nearestRightAngle(rotation)
                            val snapped = PhotoRotation.normalize(goal.toInt())
                            latestOnRotationSettled(snapped)

                            if (isIncidentalZoom(startTotal, total, kotlin.math.abs(goal - startRot))) {
                                total = startTotal
                                zoomLevel = startLevel
                                offset = clampOff(offset, rotation)
                            }

                            val fromRot = rotation
                            val fromTotal = total
                            val fromOffset = offset
                            val goalFill = fillFor(goal)
                            val level = zoomLevel
                            val zoomed = level > 1f + FILL_EPS
                            val endTotal = if (zoomed) maxOf(fromTotal, goalFill) else goalFill
                            val endOffset = clampOff(fromOffset, goal, endTotal)
                            settleAngle = goal
                            animating = true
                            snapJob = scope.launch {
                                var done = false
                                try {
                                    Animatable(0f).animateTo(
                                        1f,
                                        tween(SNAP_MS, easing = FastOutSlowInEasing)
                                    ) {
                                        val deg = fromRot + (goal - fromRot) * value
                                        rotation = deg
                                        val need = fillAt(deg, value)
                                        total = snapTotal(fromTotal, endTotal, need, value, zoomed)
                                        offset = clampOff(
                                            Offset(
                                                fromOffset.x + (endOffset.x - fromOffset.x) * value,
                                                fromOffset.y + (endOffset.y - fromOffset.y) * value
                                            ),
                                            deg,
                                            total
                                        )
                                    }
                                    done = true
                                } finally {
                                    if (done) {
                                        rotation = snapped.toFloat()
                                        total = maxOf(endTotal, goalFill)
                                        offset = clampOff(endOffset, rotation)
                                        zoomLevel = levelOf(total, goal)
                                    }
                                    animating = false
                                    snapJob = null
                                }
                            }
                            latestOnZoomChanged(zoomed)
                        }
                    }
                    // 缩放 + 平移（屏幕坐标系，必须在旋转之外）
                    .graphicsLayer {
                        // 全部用**这一帧**的 `size` 现算：`box` 是 onSizeChanged 写的，比布局晚一帧，
                        // 拿它算旋转过的照片（fill 随灯箱高度变）边缘就会一帧大、一帧小地闪。
                        val w = size.width.toInt()
                        val h = size.height.toInt()
                        if (w > 0 && h > 0 && bw > 0 && bh > 0) {
                            // 有效画布：高度有下限 —— 抽屉往上收时照片不跟着缩小
                            val effH = maxOf(h, floorHeightPx)
                            // ContentScale.Fit 这一帧实际用的比例（照片的布局尺寸由它决定）
                            val cNode = containRotated(bw, bh, 0f, w, h)
                            // 有效画布下的贴合比例，倍率都是相对它算的
                            val cEff = containRotated(bw, bh, 0f, w, effH)
                            val fillNow = if (cEff > 0f) {
                                containRotated(bw, bh, rotation, w, effH) / cEff
                            } else 1f
                            val t = when {
                                // 手势 / 动画期间 total 才是"跟手"的那个量
                                gesturing || animating -> total
                                // 没放大：贴着灯箱
                                zoomLevel <= 1f + FILL_EPS -> fillNow
                                // 放大：不小于灯箱，也不小于已定下的大小（拖抽屉不缩）
                                else -> maxOf(total, fillNow * zoomLevel)
                            }
                            // 最后一道保险：不在任何阶段低于贴合值，再多画 0.1% 盖掉亚像素误差。
                            // 手势（尤其"旋转+缩放"同时进行）和动画的中间帧都可能算出偏小的倍率，
                            // 那就会在边缘露出一条底色 —— 看着就是"闪一下"。
                            val s = maxOf(t, fillNow) * FILL_OVERDRAW *
                                (if (cNode > 0f) cEff / cNode else 1f)
                            scaleX = s
                            scaleY = s
                            translationX = offset.x
                            // 灯箱被抽屉压矮时把照片"留在原地"：不清这一项，照片会跟着画布中心
                            // 一起上移，看着像被抽屉顶着走。
                            translationY = offset.y + (floorHeightPx - h).coerceAtLeast(0) / 2f
                        }
                    }
                    // 只负责旋转
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 抽屉里的卡片
//
// 一套观感：页面背景（background）+ 卡片（surface）往上一档，
// 圆角 14dp、间距 10dp，横向内边距 14dp。所有文字只用 AppText 五档，不写裸 sp。
// ---------------------------------------------------------------------------

/** 一张信息卡：白底圆角容器。间距由调用方的 Modifier 给，不在这里写死 */
@Composable
private fun InfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SHEET_CARD_CORNER))
            .background(MaterialTheme.colorScheme.surface),
        content = content
    )
}

/** 仪表卡里的一格：前缀（f/、ISO）+ 数字 + 后缀（s、mm） */
private data class GaugeCell(
    val label: String,
    val prefix: String = "",
    val value: String,
    val suffix: String = ""
)

/** 35mm 等效焦距这一行的名字，两处都要用，别写两遍字符串 */
private const val EQUIV_FOCAL = "等效焦距"

/** 仪表卡里显示哪一个焦距：有等效焦距就用它，否则用实际焦距 */
private fun gaugeFocalKey(p: ShootingParams): String? = when {
    !p.focal35.isNullOrBlank() -> EQUIV_FOCAL
    !p.focal.isNullOrBlank() -> "焦距"
    else -> null
}

/**
 * 曝光四要素，「光圈 / 快门 / 感光度 / 焦距」。
 *
 * 值都是从 EXIF 格式化好的串（`f/1.6`、`1/100 s`、`300`、`24 mm`），
 * 这里按"单位小、数字大"的方式拆开摆，扫一眼就能对上号。
 * 没有曝光信息的（视频、截图）退化成文件本身的三个特征，免得最低档露出空白。
 */
private fun gaugeCells(p: ShootingParams): List<GaugeCell> {
    val list = buildList {
        p.aperture?.takeIf { it.isNotBlank() }?.let { raw ->
            if (raw.startsWith("f/")) add(GaugeCell("光圈", "f/", raw.removePrefix("f/")))
            else add(GaugeCell("光圈", "", raw))
        }
        p.shutter?.takeIf { it.isNotBlank() }?.let { raw ->
            add(GaugeCell("快门", "", raw.removeSuffix(" s").trim(), "s"))
        }
        p.iso?.takeIf { it.isNotBlank() }?.let { raw ->
            // 只显示数字：单位由下面那行「感光度」说明，前面再挂个 ISO 就显得挤
            val num = raw.trim().let { if (it.startsWith("ISO", true)) it.substring(3).trim() else it }
            add(GaugeCell("感光度", "", num))
        }
        // 有等效焦距就优先它（35mm 等效更接近实际观感），没有才退回实际焦距
        val focalKey = gaugeFocalKey(p)
        val focalRaw = if (focalKey == EQUIV_FOCAL) p.focal35 else p.focal
        focalRaw?.takeIf { it.isNotBlank() }?.let { raw ->
            add(
                GaugeCell(
                    focalKey!!,
                    "",
                    raw.removeSuffix("mm").removeSuffix(" mm").trim(),
                    "mm"
                )
            )
        }
    }
    if (list.isNotEmpty()) return list
    return buildList {
        add(GaugeCell("图像格式", "", p.format.uppercase().ifBlank { "—" }))
        add(GaugeCell("文件大小", "", ParamsFormat.formatBytes(p.fileSize)))
        if (p.width > 0 && p.height > 0) add(GaugeCell("分辨率", "", "${p.width}×${p.height}"))
    }
}

/** 光圈 / 快门 / 感光度 / 焦距 —— 抽屉收到最低档时，露出来的就是这一张 */
@Composable
private fun GaugeCard(params: ShootingParams, modifier: Modifier = Modifier) {
    val colors = AppColor.colors
    val cells = gaugeCells(params)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SHEET_CARD_CORNER))
            .background(colors.surfaceCard)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cells.forEach { cell ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row {
                    if (cell.prefix.isNotEmpty()) {
                        Text(
                            cell.prefix,
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            fontWeight = FontWeight.Medium,
                            style = AppTnum.style,
                            color = colors.text2,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                    Text(
                        cell.value,
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Bold,
                        style = AppTnum.style,
                        color = colors.text1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alignByBaseline()
                    )
                    if (cell.suffix.isNotEmpty()) {
                        Text(
                            cell.suffix,
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            fontWeight = FontWeight.Medium,
                            style = AppTnum.style,
                            color = colors.text2,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    cell.label,
                    fontSize = AppText.Micro,
                    lineHeight = AppText.MicroLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.text3,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 时间：两张并排的小卡片（拍摄 / 修改）。
 *
 * 每张卡是"名称 + 尖角"一行、"日期 + 时刻"一行 —— 比原来横贯整行的两行更紧凑，
 * 也把两个时间摆在同一水平线上，对照着看时差更直观。点整张卡就是「设置时间」。
 */
@Composable
private fun TimeCard(
    item: PhotoItem,
    onEditShot: () -> Unit,
    onEditModify: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = SHEET_GAP),
        horizontalArrangement = Arrangement.spacedBy(SHEET_GAP)
    ) {
        TimeTile("拍摄时间", item.exifTime, Modifier.weight(1f), onEditShot)
        TimeTile("修改时间", item.mediaModify, Modifier.weight(1f), onEditModify)
    }
    // 「这个格式改不了拍摄时间」不放这儿：它只在**改拍摄时间**这一步才有意义，
    // 平时挂在抽屉里是噪音，还会把两张并排的时间卡顶出一段空白。
    // 现在挪进「设置拍摄时间」对话框，只在真要去改的时候提示一次。
}

/**
 * 一张时间小卡：左上名称、右上尖角，下面「日期 + 时刻」。
 *
 * 卡里只显示**文件里现在的时间**，不显示「将要写成什么」——
 * 那个值在 AUTO 模式下就是推断出来的时间，蓝字挂在旁边既像"已经改了"，
 * 又会在恢复原始数据后继续显示（计划还在、推断值也还在），非常误导。
 * 要改时间就点开对话框，那里有当前值和要写的新值。
 */
@Composable
private fun TimeTile(
    label: String,
    old: LocalDateTime?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(SHEET_CARD_CORNER))
            .background(if (pressed) colors.surfacePressed else colors.surfaceCard)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                fontWeight = FontWeight.Medium,
                color = colors.text3,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        if (old == null) {
            Text(
                "-",
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                style = AppTnum.style,
                color = colors.text4
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    old.format(DATE_FMT),
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    style = AppTnum.style,
                    color = colors.text1,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontSize = AppText.Primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                color = colors.text3
                            )
                        ) {
                            append(old.format(CLOCK_FMT))
                        }
                        withStyle(
                            SpanStyle(
                                fontSize = AppText.Secondary,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-0.2).sp,
                                color = colors.text3
                            )
                        ) {
                            append(old.format(CLOCK_SEC_FMT))
                        }
                    },
                    lineHeight = AppText.PrimaryLine,
                    style = AppTnum.style,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 位置：一行地名（点开地图，已有位置且为照片时支持长按修改位置），下面一行经纬度 / 海拔 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LocationCard(
    item: PhotoItem,
    place: Pair<Boolean, String?>,
    onShowMap: () -> Unit,
    onSetLocation: () -> Unit,
    onModifyLocation: () -> Unit
) {
    val p = item.params
    val coord = p.gpsLabel
    val known = coord != null
    val colors = AppColor.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    InfoCard(Modifier.padding(top = SHEET_GAP)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (pressed && (known || !item.isVideo)) colors.surfacePressed else colors.surfaceCard)
                .combinedClickable(
                    enabled = known || !item.isVideo,
                    interactionSource = interaction,
                    indication = null,
                    onClick = { if (known) onShowMap() else onSetLocation() },
                    onLongClick = if (known && !item.isVideo) onModifyLocation else null
                )
                .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_badge_gps),
                    contentDescription = null,
                    tint = if (known) colors.primary else colors.text4,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (!known) "无位置信息"
                    else if (place.first) "查询中…"
                    else place.second ?: "未知地点",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = if (known) colors.text1 else colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!known) {
                    Text(
                        text = if (item.isVideo) "视频不支持添加" else "添加位置",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = if (item.isVideo) colors.text4 else colors.primary
                    )
                }
                if (known || !item.isVideo) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier.padding(start = 4.dp).size(15.dp)
                    )
                }
            }
            if (known) {
                Spacer(Modifier.height(10.dp))
                val sourceLabel = p.gpsDisplaySourceLabel
                val altLabel = ParamsFormat.altitudeDisplay(p.altitude)?.takeIf { it != "—" } ?: "-"
                if (sourceLabel == null) {
                    // 仅经纬度、海拔两列时严格 50/50 均分（16dp 间距），与下方拍摄参数两列对齐
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        GeoCell(
                            label = "经纬度",
                            value = coord!!,
                            isCoord = true,
                            modifier = Modifier.weight(1f)
                        )
                        GeoCell(
                            label = "海拔",
                            value = altLabel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    val gapPx = with(LocalDensity.current) { 10.dp.roundToPx() }
                    Layout(
                        modifier = Modifier.fillMaxWidth(),
                        content = {
                            GeoCell(label = "经纬度", value = coord!!, isCoord = true)
                            GeoCell(label = "海拔", value = altLabel)
                            GeoCell(label = "来源", value = sourceLabel)
                        }
                    ) { measurables, constraints ->
                        // 通过 maxIntrinsicWidth 估算自然列宽，绝不提前 measure()，
                        // 避免同一个 Measurable 被 measure 两次触发 IllegalStateException。
                        val naturalWidths = IntArray(measurables.size) { i ->
                            measurables[i].maxIntrinsicWidth(constraints.maxHeight)
                        }
                        val targetWidths = computeFlexibleColumnWidths(
                            availWidth = constraints.maxWidth,
                            gap = gapPx,
                            naturalWidths = naturalWidths
                        )
                        val placeables = measurables.mapIndexed { i, m ->
                            val w = targetWidths[i].coerceAtLeast(0)
                            m.measure(
                                Constraints(
                                    minWidth = w,
                                    maxWidth = w,
                                    minHeight = 0,
                                    maxHeight = constraints.maxHeight
                                )
                            )
                        }
                        val maxH = placeables.maxOfOrNull { it.height } ?: 0
                        layout(constraints.maxWidth, maxH) {
                            var x = 0
                            placeables.forEach { pl ->
                                pl.placeRelative(x, 0)
                                x += pl.width + gapPx
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 评论/备忘卡：放在详情抽屉最底部，支持多条时间戳评论的追加与删除 */
@Composable
private fun CommentCard(
    comments: List<PtBackup.CommentEntry>,
    onAdd: () -> Unit,
    onDelete: (Int) -> Unit
) {
    val colors = AppColor.colors
    val hasComments = comments.isNotEmpty()
    val headerInteraction = remember { MutableInteractionSource() }
    val headerPressed by headerInteraction.collectIsPressedAsState()
    InfoCard(Modifier.padding(top = SHEET_GAP)) {
        Column(modifier = Modifier.fillMaxWidth().background(colors.surfaceCard)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (headerPressed) colors.surfacePressed else colors.surfaceCard)
                    .clickable(
                        interactionSource = headerInteraction,
                        indication = null,
                        onClick = onAdd
                    )
                    .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
            ) {
                CommentOutlineIcon(
                    tint = if (hasComments) colors.primary else colors.text4,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (hasComments) "评论与备忘 (${comments.size})" else "暂无评论",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = if (hasComments) colors.text1 else colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "+ 添加评论",
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary
                )
                if (!hasComments) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier.padding(start = 4.dp).size(15.dp)
                    )
                }
            }
            comments.forEachIndexed { idx, entry ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSize.cardPadH)
                        .height(0.5.dp)
                        .background(colors.line)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = entry.time.ifBlank { "早先评论" },
                            style = AppTnum.micro,
                            color = colors.text3,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "删除",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.danger,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onDelete(idx) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = entry.text,
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        color = colors.text1
                    )
                }
            }
        }
    }
}

/** 极简线性评论/便签图标 */
@Composable
private fun CommentOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier) {
        val s = size.minDimension
        val sw = (s * 0.10f).coerceAtLeast(1.4f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val rect = androidx.compose.ui.graphics.Path().apply {
            moveTo(s * 0.18f, s * 0.22f)
            lineTo(s * 0.82f, s * 0.22f)
            lineTo(s * 0.82f, s * 0.68f)
            lineTo(s * 0.44f, s * 0.68f)
            lineTo(s * 0.24f, s * 0.84f)
            lineTo(s * 0.24f, s * 0.68f)
            lineTo(s * 0.18f, s * 0.68f)
            close()
        }
        drawPath(rect, color = tint, style = stroke)
        drawLine(tint, Offset(s * 0.34f, s * 0.40f), Offset(s * 0.66f, s * 0.40f), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(tint, Offset(s * 0.34f, s * 0.53f), Offset(s * 0.56f, s * 0.53f), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun CommentEditorDialog(
    subject: String,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = AppColor.colors
    var text by remember { mutableStateOf("") }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加评论") },
        text = {
            Column {
                Text(
                    subject,
                    fontSize = AppText.Secondary,
                    lineHeight = AppText.SecondaryLine,
                    color = colors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(10.dp))
                val shape = RoundedCornerShape(AppRadius.ctrl)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 180.dp)
                        .clip(shape)
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.line, shape)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            color = colors.text1
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box {
                                if (text.isEmpty()) {
                                    Text(
                                        "记录拍摄背景、地点补充或备忘…",
                                        fontSize = AppText.Primary,
                                        lineHeight = AppText.PrimaryLine,
                                        color = colors.text4
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            AppButton(
                text = if (saving) "写入中…" else "保存",
                onClick = { onSave(text) },
                enabled = !saving && text.isNotBlank(),
                style = AppButtonStyle.Primary,
                fillWidth = true
            )
        },
        dismissButton = {
            AppButton(
                text = "取消",
                onClick = onDismiss,
                enabled = !saving,
                style = AppButtonStyle.Secondary,
                fillWidth = true
            )
        }
    )
}

/**
 * 一格参数：小标签 + 单行值（超长省略）。
 *
 * 统一仅在文本实际溢出省略（[TextLayoutResult.hasVisualOverflow]）时开启长按交互：
 * 长按「参数名 + 参数值」整体区域即可弹出完整值 tooltip；未省略的格子不响应该手势。
 */
@Composable
private fun ParamCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    OverflowTooltipCell(
        label = label,
        value = value,
        modifier = modifier
    ) { pressModifier, onLayout ->
        CellContent(
            label = label,
            value = value,
            modifier = pressModifier,
            onValueLayout = onLayout
        )
    }
}

/**
 * 统一的长按溢出提示容器：
 * - 严格仅当文本实际出现省略号（`isLineEllipsized(0)`）时挂载长按手势，未省略格子完全不响应；
 * - 使用原生 [Popup] 自主管理显隐，避免 Material3 TooltipBox 自带长按且关闭后状态锁死的问题，
 *   点击外部关闭后可任意次再次长按弹出。
 */
@Composable
private fun OverflowTooltipCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    content: @Composable (pressModifier: Modifier, onValueLayout: (TextLayoutResult) -> Unit) -> Unit
) {
    var truncated by remember(value) { mutableStateOf(false) }
    var visible by remember(value) { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        delay(3000)
        visible = false
    }

    val density = LocalDensity.current
    val gapPx = with(density) { TIP_GAP.roundToPx() }
    val marginPx = with(density) { 12.dp.roundToPx() }
    val positionProvider = remember(gapPx, marginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val rawX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
                val x = rawX.coerceIn(marginPx, maxX)
                val yAbove = anchorBounds.top - popupContentSize.height - gapPx
                val y = if (yAbove >= marginPx) {
                    yAbove
                } else {
                    (anchorBounds.bottom + gapPx).coerceAtMost(
                        (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(0)
                    )
                }
                return IntOffset(x, y)
            }
        }
    }

    Box(modifier = modifier) {
        val pressModifier = if (truncated) {
            Modifier.pointerInput(value) {
                detectTapGestures(onLongPress = { visible = true })
            }
        } else {
            Modifier
        }
        content(pressModifier) { layout ->
            val ellipsized = layout.lineCount > 0 && layout.isLineEllipsized(0)
            truncated = ellipsized
            if (!ellipsized) visible = false
        }

        if (visible) {
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { visible = false },
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                val colors = AppColor.colors
                Surface(
                    shape = RoundedCornerShape(AppRadius.card),
                    color = colors.toastBg,
                    contentColor = colors.toastFg,
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = if (colors.isDark) Color.White.copy(alpha = 0.14f)
                        else Color.White.copy(alpha = 0.18f)
                    ),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .widthIn(min = 120.dp, max = 280.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { visible = false }
                        )
                ) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = label,
                            fontSize = AppText.Micro,
                            lineHeight = AppText.MicroLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.toastFg.copy(alpha = 0.65f),
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = value,
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            style = AppTnum.secondary,
                            color = colors.toastFg
                        )
                    }
                }
            }
        }
    }
}

/** 一格的排版本体：上面 12sp 微标签、下面 15sp 单行值（tnum） */
@Composable
private fun CellContent(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueLayout: (TextLayoutResult) -> Unit = {}
) {
    val colors = AppColor.colors
    Column(modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(
            label,
            fontSize = AppText.Micro,
            lineHeight = AppText.MicroLine,
            fontWeight = FontWeight.Medium,
            color = colors.text3,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            style = AppTnum.style,
            color = colors.text1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = onValueLayout
        )
    }
}

/** 位置卡里的一小格「12sp 标签 + 13sp 小字值」（经纬度、海拔、来源统一用小字；溢出时同样支持长按查看完整内容） */
@Composable
private fun GeoCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isCoord: Boolean = false
) {
    val colors = AppColor.colors
    OverflowTooltipCell(
        label = label,
        value = value,
        modifier = modifier
    ) { pressModifier, onLayout ->
        Column(pressModifier.fillMaxWidth()) {
            Text(
                label,
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                fontWeight = FontWeight.Medium,
                color = colors.text3,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                value,
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                style = if (isCoord) AppTnum.coord else AppTnum.secondary,
                color = colors.text1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = onLayout
            )
        }
    }
}

/**
 * 位置卡多列宽度计算：
 * - 仅 2 列（经纬度、海拔）时严格平分可用宽度，与下方两列拍摄参数对齐；
 * - 3 列及以上空间充足时按各列自然宽度「保底 + 均分余量」；
 * - 3 列下「来源」过长超出总宽时，优先保证前两列（经纬度、海拔）完整显示，剩余宽度全部分配给来源。
 */
internal fun computeFlexibleColumnWidths(
    availWidth: Int,
    gap: Int,
    naturalWidths: IntArray
): IntArray {
    val n = naturalWidths.size
    if (n == 0) return IntArray(0)
    val usable = (availWidth - gap * (n - 1)).coerceAtLeast(0)
    if (n <= 2) {
        val each = usable / n
        val rem = usable % n
        return IntArray(n) { i -> each + if (i < rem) 1 else 0 }
    }
    val totalNat = naturalWidths.sum()
    if (totalNat <= usable) {
        val extra = usable - totalNat
        val addEach = extra / n
        val rem = extra % n
        return IntArray(n) { i -> naturalWidths[i] + addEach + if (i < rem) 1 else 0 }
    }
    if (n >= 3) {
        val w0 = naturalWidths[0]
        val w1 = naturalWidths[1]
        if (w0 + w1 <= usable) {
            val rest = usable - w0 - w1
            val perRest = rest / (n - 2)
            return IntArray(n) { i ->
                when (i) {
                    0 -> w0
                    1 -> w1
                    else -> perRest
                }
            }
        }
    }
    // 极端窄屏兜底：按比例压缩，保证总和不超 usable
    return IntArray(n) { i -> ((naturalWidths[i].toLong() * usable) / totalNat).toInt() }
}

/** 两列表格卡：拍摄参数用 */
@Composable
private fun GridCard(
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    if (rows.isEmpty()) return
    InfoCard(modifier) {
        Column(Modifier.padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)) {
            ParamGrid(rows)
        }
    }
}

/**
 * 两列等宽网格（12dp 垂直间距、16dp 水平间距）。
 */
@Composable
private fun ParamGrid(rows: List<Pair<String, String>>) {
    Column(Modifier.fillMaxWidth()) {
        rows.chunked(2).forEach { line ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                repeat(2) { i ->
                    Box(Modifier.weight(1f)) {
                        line.getOrNull(i)?.let { row ->
                            ParamCell(
                                label = row.first,
                                value = row.second
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val PRIMARY_STORAGE_PREFIX = "/storage/emulated/0"

/** 详情页展示存储路径时隐藏固定的主存储前缀 `/storage/emulated/0` 并去掉开头的 `/` */
internal fun displayStoragePath(path: String): String = when {
    path == PRIMARY_STORAGE_PREFIX -> ""
    path.startsWith("$PRIMARY_STORAGE_PREFIX/") ->
        path.removePrefix("$PRIMARY_STORAGE_PREFIX/").trimStart('/')
    else -> path.trimStart('/')
}

/** 文件信息：格式/大小/分辨率/色彩空间 + 存储路径（13sp Monospace + 右侧 34dp 复制按钮） */
@Composable
private fun FileCard(item: PhotoItem, onCopyPath: () -> Unit) {
    val colors = AppColor.colors
    val rows = item.params.groups()
        .firstOrNull { it.title == ShootingParams.GROUP_IMAGE }?.rows
        .orEmpty()
    InfoCard(Modifier.padding(top = SHEET_GAP)) {
        Column(Modifier.padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)) {
            ParamGrid(rows)
            Spacer(Modifier.height(10.dp))
            AppDivider()
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(item.path) {
                        detectTapGestures(onLongPress = { onCopyPath() })
                    },
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "存储路径",
                        fontSize = AppText.Micro,
                        lineHeight = AppText.MicroLine,
                        fontWeight = FontWeight.Medium,
                        color = colors.text3
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        displayStoragePath(item.path),
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        fontFamily = FontFamily.Monospace,
                        color = colors.text2
                    )
                }
                val copyInteraction = remember { MutableInteractionSource() }
                val copyPressed by copyInteraction.collectIsPressedAsState()
                val copyShape = RoundedCornerShape(AppRadius.icon)
                Box(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .size(34.dp)
                        .clip(copyShape)
                        .background(if (copyPressed) colors.surfacePressed else colors.surfaceCard)
                        .border(0.5.dp, colors.line, copyShape)
                        .clickable(
                            interactionSource = copyInteraction,
                            indication = null,
                            onClick = onCopyPath
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(14.dp)) {
                        val s = size.minDimension
                        val stroke = Stroke(width = s * 0.09f)
                        drawRoundRect(
                            color = colors.text2,
                            topLeft = Offset(s * 0.34f, s * 0.34f),
                            size = Size(s * 0.56f, s * 0.56f),
                            cornerRadius = CornerRadius(s * 0.14f),
                            style = stroke
                        )
                        val backPath = androidx.compose.ui.graphics.Path().apply {
                            moveTo(s * 0.66f, s * 0.18f)
                            lineTo(s * 0.24f, s * 0.18f)
                            quadraticTo(s * 0.14f, s * 0.18f, s * 0.14f, s * 0.28f)
                            lineTo(s * 0.14f, s * 0.68f)
                        }
                        drawPath(
                            path = backPath,
                            color = colors.text2,
                            style = Stroke(width = s * 0.09f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 拍摄参数两列：去掉已经在仪表卡里占过位的曝光四要素。
 *
 * 焦距只排除**真正摆进仪表卡的那个**：有等效焦距时仪表卡显示等效焦距，
 * 实际焦距（焦距）就该留在参数表里；反过来也一样。
 */
private fun paramGridRows(p: ShootingParams): List<Pair<String, String>> {
    val gaugeKeys = mutableSetOf("光圈", "快门", "感光度")
    gaugeFocalKey(p)?.let { gaugeKeys.add(it) }
    return p.groups()
        .firstOrNull { it.title == ShootingParams.GROUP_PARAMS }?.rows
        .orEmpty()
        .filterNot { it.first in gaugeKeys }
}

private val DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val CLOCK_SEC_FMT = DateTimeFormatter.ofPattern(".ss")

/**
 * 这张照片在某个角度下，"完整放进 w×h 的框"需要的比例系数。
 *
 * 也就是把**旋转后的包围盒**当作照片的真实尺寸去做 contain：
 * 0° 时它就是 `min(w/bw, h/bh)`；90° 时宽高互换。乘到位图尺寸上，
 * 得到的布局尺寸再转 90°，正好不多不少地填满框。
 *
 * 取 min 所以永远不会溢出灯箱 —— 这一点是"旋转后不许被抽屉/顶栏压住"的保证。
 */
/**
 * 让"旋转 θ 后的照片"**铺满**灯箱所需的倍数（cover：至少盖住整个灯箱）。
 *
 * 与 [containRotated] 的区别只在最后一步：那边取 `min`（完整放下，四周可能留白），
 * 这边取 `max`（铺满，长边方向会裁掉一点）。
 */
internal fun coverRotated(bw: Int, bh: Int, rotationDeg: Float, w: Int, h: Int): Float {
    if (bw <= 0 || bh <= 0 || w <= 0 || h <= 0) return 1f
    val r = ((rotationDeg % 360f) + 360f) % 360f
    val rad = Math.toRadians(r.toDouble())
    val c = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
    val s = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
    val bwf = bw.toFloat()
    val bhf = bh.toFloat()
    return maxOf(w / (bwf * c + bhf * s), h / (bwf * s + bhf * c))
}

internal fun containRotated(bw: Int, bh: Int, rotationDeg: Float, w: Int, h: Int): Float {
    if (bw <= 0 || bh <= 0 || w <= 0 || h <= 0) return 1f
    val r = ((rotationDeg % 360f) + 360f) % 360f
    if (r < 0.01f) return minOf(w.toFloat() / bw, h.toFloat() / bh)
    val rad = Math.toRadians(r.toDouble())
    val c = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
    val s = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
    val bwf = bw.toFloat()
    val bhf = bh.toFloat()
    return minOf(w / (bwf * c + bhf * s), h / (bwf * s + bhf * c))
}

/**
 * 松手后的收尾动画。
 *
 * 用 spring 而不是 `tween`：tween 是固定时长 + 固定曲线，起手会重新从 0 加速，
 * 手感是"先顿一下再走"；弹簧没有时长概念，从当前速度继续、逐渐减速停住，接近物理直觉。
 * 阻尼取接近临界（NoBouncy），不会回弹过冲 —— 照片转正后轻微晃动会显得不庄重。
 */
private fun settleSpring() = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow
)

/** 最近的直角（不归一化到 0..360）：359 → 360、-5 → 0。internal 便于单测 */
internal fun nearestRightAngle(deg: Float): Float = Math.round(deg / 90f) * 90f

/**
 * 缩放死区：手距变化小于 2% 不算"要缩放"。
 *
 * 死区的代价是**恒定滞后**：手指张开的头 2% 被吃掉，图才开始动。设成 6% 时手感明显
 * "不跟手"；实测两指落屏的抖动只有 1~2%，2% 足够滤掉又几乎察觉不到。
 */
private const val ZOOM_DEAD_ZONE = 0.02f

/** 双击放大到的倍数（相对"贴住灯箱"的大小，也就是双击前看到的多大就 ×2.5） */
private const val DOUBLE_TAP_ZOOM = 2.5f

/** 放大倍数上限（相对贴合值）。再大只是看糊了的像素，还会让拖动变得没法控制 */
private const val MAX_ZOOM = 6f

/**
 * 判定"已经贴住灯箱"的相对容差。
 *
 * 用相对值而不是 0.01 这样的绝对值：贴合倍率本身在不同角度/灯箱高度下从 0.6 到 2 不等，
 * 绝对值在大倍率下会宽到把一次轻度放大也当成"没放大"，双击就永远回不到贴合。
 */
private const val FILL_EPS = 0.01f

/**
 * 贴边时的过绘系数（0.1%，在 1080p 上也就 1~2 像素）。
 *
 * 贴合倍率是"除一下再乘回去"算出来的，末位误差会让照片比灯箱小 1 个像素 ——
 * 那一像素在灯箱底色上就是一条会闪的亮/暗线。宁可多画一点点，多出来的被 `clipToBounds` 裁掉。
 */
private const val FILL_OVERDRAW = 1.001f

/** 松手后吸附到直角的时长。太短显得硬，太长会觉得"拖泥带水" */
private const val SNAP_MS = 260

/** 双击放大 / 还原的时长 */
private const val ZOOM_MS = 240

/** 旋转死区（度）：小于这个角度的抖动不算"要旋转"。6° 是"滤掉抖动"与"跟手"的折中 */
private const val ROT_DEAD_ZONE = 6f

/**
 * 转角超过这个度数、且缩放变化小于 [ROT_ONLY_ZOOM]，就把这次手势判定为**纯旋转**。
 *
 * 双指旋转时两指不可能等距绕圈，间距必然会有几 % 到十几 % 的变化，`calculateZoom()`
 * 会把它当成"放大"。这些假放大危害不小：
 *  1) `scale > 1.01` → 单指拖动被当作"平移照片"消费掉 → **左右翻页失效**；
 *  2) 旋转后本该自动撑满，却被当成"用户已放大"，保持原尺寸。
 * 所以纯旋转收手时把这点缩放抹掉。
 */
private const val ROT_ONLY_ANGLE = 12f

/** 判定纯旋转时容忍的缩放变化比例（20% 以内都算误触） */
private const val ROT_ONLY_ZOOM = 0.2f

/**
 * 这次手势里的缩放是不是"转的时候顺带抖出来的"。
 *
 * 真机实测：双指转 90°，两指间距累计变化常有 5%~15%，`calculateZoom()` 会照单全收。
 * 判据是"转了不少（≥ [ROT_ONLY_ANGLE]）且缩放变化很小（< [ROT_ONLY_ZOOM]）"。
 */
internal fun isIncidentalZoom(startScale: Float, scale: Float, turnedDeg: Float): Boolean {
    if (turnedDeg < ROT_ONLY_ANGLE) return false
    if (startScale <= 0f || scale <= 0f) return false
    return kotlin.math.abs(scale / startScale - 1f) < ROT_ONLY_ZOOM
}

/**
 * 允许的最大平移量。
 *
 * 内容尺寸（已含缩放）旋转后的包围盒与照片区相减，超出的那一半就是能拖的距离；
 * 没超出时为 0，也就是**拖不动** —— 保证照片的边最多贴住灯箱的边，永远拖不出画面。
 */
internal fun clampPan(
    off: Offset,
    contentW: Float,
    contentH: Float,
    rotationDeg: Float,
    box: IntSize
): Offset {
    if (contentW <= 0f || contentH <= 0f || box.width <= 0 || box.height <= 0) return Offset.Zero
    val r = ((rotationDeg % 360f) + 360f) % 360f
    val rad = Math.toRadians(r.toDouble())
    val c = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
    val s = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
    val bboxW = contentW * c + contentH * s
    val bboxH = contentW * s + contentH * c
    val maxX = kotlin.math.max(0f, (bboxW - box.width) / 2f)
    val maxY = kotlin.math.max(0f, (bboxH - box.height) / 2f)
    return Offset(off.x.coerceIn(-maxX, maxX), off.y.coerceIn(-maxY, maxY))
}

/**
 * 带灯箱地板高度的平移夹紧：
 * 当抽屉拉高使可见高度 `box.height < floorHeightPx` 时，图片基准中心下移 `(effH - visH) / 2`，
 * 向上拖动（`off.y < 0`）需允许把被抽屉遮住的底部区域完整拉回视野内，而不受旧 `geoBox` 限制卡死。
 */
internal fun clampPanWithFloor(
    off: Offset,
    contentW: Float,
    contentH: Float,
    rotationDeg: Float,
    box: IntSize,
    floorHeightPx: Int
): Offset {
    if (contentW <= 0f || contentH <= 0f || box.width <= 0 || (box.height <= 0 && floorHeightPx <= 0)) {
        return Offset.Zero
    }
    val visH = box.height.coerceAtLeast(1)
    val effH = maxOf(visH, floorHeightPx)
    val r = ((rotationDeg % 360f) + 360f) % 360f
    val rad = Math.toRadians(r.toDouble())
    val c = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
    val s = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
    val bboxW = contentW * c + contentH * s
    val bboxH = contentW * s + contentH * c
    val maxX = kotlin.math.max(0f, (bboxW - box.width) / 2f)
    val maxDown = kotlin.math.max(0f, (bboxH - effH) / 2f)
    val maxUp = if (bboxH > visH) {
        kotlin.math.max(0f, (effH + bboxH) / 2f - visH)
    } else {
        maxDown
    }
    return Offset(off.x.coerceIn(-maxX, maxX), off.y.coerceIn(-maxUp, maxDown))
}

/** 抽屉三档吸附目标：快速轻扫沿滑动方向切换下一档，慢拖吸到最近一档 */
internal fun resolveSheetSnapTarget(
    currentPx: Float,
    velocityY: Float,
    minPx: Float,
    defaultPx: Float,
    maxPx: Float
): Float {
    val anchors = floatArrayOf(minPx, defaultPx, maxPx).sortedArray()
    if (velocityY > 650f) {
        return anchors.lastOrNull { it < currentPx - 8f } ?: minPx
    }
    if (velocityY < -650f) {
        return anchors.firstOrNull { it > currentPx + 8f } ?: maxPx
    }
    return anchors.minByOrNull { kotlin.math.abs(it - currentPx) } ?: currentPx
}

/**
 * 灯箱尺寸变化后，照片该多大。
 *
 * - 倍数 1（没放大）→ 恒等于贴合值：拖抽屉时照片跟着长、跟着缩，边缘始终贴住。
 * - 倍数 > 1（放大）→ `fill × 倍数` 与当前大小取大者：灯箱变大时照片跟着长，
 *   灯箱变小时**不缩**（溢出得更多而已）。
 *
 * 关键是不能在这里把倍数磨平：老写法 `max(total, fill)` 会在灯箱反超时把 total 顶成 fill，
 * 于是"用户放大过"这件事丢了，照片卡在贴合值上 —— 双击只会更放大、捏合也收不回来。
 */
internal fun followBox(total: Float, fill: Float, level: Float): Float =
    if (level <= 1f + FILL_EPS) fill else maxOf(total, fill * level)

/**
 * 把"绘制倍率 / 贴合值"换算成倍数（相对贴合值）。
 *
 * 贴近合值的一律收敛成 1：留 1.0001 这种尾巴会让"双击该放大还是该还原"的判断永远摇摆。
 */
internal fun zoomLevelOf(total: Float, fill: Float): Float {
    if (fill <= 0f) return 1f
    val l = total / fill
    return if (l <= 1f + FILL_EPS) 1f else l.coerceAtMost(MAX_ZOOM)
}

/**
 * 吸附动画某一帧的倍率。
 *
 * 起点值 [from] 与终点值 [end] 之间做混合，但**下限是这一帧角度所需的贴合值 [need]**。
 *
 * 为什么必须夹：混合值只在两个端点之间，而从"转了一半的角度"回弹时，贴合值是往直角方向
 * 单调**变大**的（45° 附近最小），于是中间几帧混合值落在贴合值下面 —— 照片四周露出灯箱底色，
 * 看着就是"回弹之后白框闪一下，直到动画结束才重新贴住"。
 */
internal fun snapTotal(from: Float, end: Float, need: Float, p: Float, zoomed: Boolean): Float {
    val blend = if (zoomed) from + (end - from) * p else from + (need - from) * p
    return maxOf(blend, need)
}

/**
 * 动态照片灯箱容器：播放按钮已放在顶栏，图片区仅在播放时叠加无边框内嵌 MP4 播放层，播完或点击回到静帧。
 */
@Composable
private fun MotionPhotoStage(
    path: String,
    motionRange: MotionPhoto.VideoRange?,
    motionPlaying: Boolean,
    onStopMotion: () -> Unit,
    initialRotation: Int,
    floorHeightPx: Int,
    onRotationSettled: (Int) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        PhotoPage(
            path = path,
            initialRotation = initialRotation,
            floorHeightPx = floorHeightPx,
            onRotationSettled = onRotationSettled,
            onZoomChanged = onZoomChanged,
            onToggleFullscreen = onToggleFullscreen
        )
        if (motionPlaying && motionRange != null) {
            MotionClipLayer(
                path = path,
                range = motionRange,
                rotationDeg = initialRotation,
                onStop = onStopMotion
            )
        }
    }
}

@Composable
private fun MotionClipLayer(
    path: String,
    range: MotionPhoto.VideoRange,
    rotationDeg: Int,
    onStop: () -> Unit
) {
    var videoW by remember(path, range) { mutableIntStateOf(0) }
    var videoH by remember(path, range) { mutableIntStateOf(0) }
    var readyFrame by remember(path, range) { mutableStateOf(false) }
    val onStopLatest by rememberUpdatedState(onStop)

    val holder = remember(path, range) {
        object {
            var pfd: ParcelFileDescriptor? = null
            var player: MediaPlayer? = null
            var surface: Surface? = null
        }
    }

    DisposableEffect(path, range) {
        val mp = MediaPlayer()
        holder.player = mp
        runCatching {
            val fd = ParcelFileDescriptor.open(java.io.File(path), ParcelFileDescriptor.MODE_READ_ONLY)
            holder.pfd = fd
            mp.setDataSource(fd.fileDescriptor, range.offset, range.length)
            mp.setOnVideoSizeChangedListener { _, w, h ->
                if (w > 0 && h > 0) {
                    videoW = w
                    videoH = h
                }
            }
            mp.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) readyFrame = true
                false
            }
            mp.setOnPreparedListener { p ->
                if (p.videoWidth > 0 && p.videoHeight > 0) {
                    videoW = p.videoWidth
                    videoH = p.videoHeight
                }
                holder.surface?.let { s -> runCatching { p.setSurface(s) } }
                p.start()
            }
            mp.setOnCompletionListener { onStopLatest() }
            mp.setOnErrorListener { _, _, _ -> onStopLatest(); true }
            mp.prepareAsync()
        }.onFailure {
            onStopLatest()
        }
        onDispose {
            runCatching { holder.player?.stop() }
            runCatching { holder.player?.release() }
            holder.player = null
            runCatching { holder.surface?.release() }
            holder.surface = null
            runCatching { holder.pfd?.close() }
            holder.pfd = null
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onStop
            ),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val swap = kotlin.math.abs(rotationDeg % 180) == 90
        val effW = (if (swap) videoH else videoW).toFloat()
        val effH = (if (swap) videoW else videoH).toFloat()
        val scale = if (effW > 0f && effH > 0f) minOf(maxW / effW, maxH / effH) else 1f
        val dispW = with(density) { (if (videoW > 0) videoW * scale else maxW).toDp() }
        val dispH = with(density) { (if (videoH > 0) videoH * scale else maxH).toDp() }

        AndroidView(
            factory = { c ->
                TextureView(c).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            val s = Surface(st)
                            holder.surface = s
                            runCatching { holder.player?.setSurface(s) }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            runCatching { holder.player?.setSurface(null) }
                            runCatching { holder.surface?.release() }
                            holder.surface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                            if (!readyFrame) readyFrame = true
                        }
                    }
                }
            },
            modifier = Modifier
                .size(dispW, dispH)
                .graphicsLayer {
                    rotationZ = rotationDeg.toFloat()
                    alpha = if (readyFrame) 1f else 0f
                }
        )
    }
}

/**
 * 视频预览与播放：使用 `TextureView + MediaPlayer` 并在当前页进入时预加载。
 * - 单击画面与照片一致，切换背景变黑的全屏模式；
 * - 仅在抽屉滑到底部或全屏时展示底部进度条，播放/停止按钮位于左下角进度条上方同一位置相互转换；
 * - 仅点击播放/停止按钮才切换播放状态。
 */
@Composable
private fun VideoStage(
    path: String,
    initialDurationMs: Long,
    isCurrentPage: Boolean,
    showControls: Boolean,
    bottomControlPadding: androidx.compose.ui.unit.Dp,
    onScrubbingChanged: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    val poster = rememberImage(path, ImageLoader.PREVIEW_PX)
    var prepared by remember(path) { mutableStateOf(false) }
    var wantPlay by remember(path) { mutableStateOf(false) }
    var playing by remember(path) { mutableStateOf(false) }
    var firstFrameReady by remember(path) { mutableStateOf(false) }
    var videoW by remember(path) { mutableIntStateOf(0) }
    var videoH by remember(path) { mutableIntStateOf(0) }
    var durationMs by remember(path) { mutableIntStateOf(initialDurationMs.toInt().coerceAtLeast(0)) }
    var positionMs by remember(path) { mutableIntStateOf(0) }
    var dragging by remember(path) { mutableStateOf(false) }
    var dragFrac by remember(path) { mutableFloatStateOf(0f) }
    val currentIsCurrent by rememberUpdatedState(isCurrentPage)
    val onScrubLatest by rememberUpdatedState(onScrubbingChanged)
    val onToggleFullscreenLatest by rememberUpdatedState(onToggleFullscreen)

    val holder = remember(path) {
        object {
            var player: MediaPlayer? = null
            var surface: Surface? = null
        }
    }

    LaunchedEffect(playing, prepared, dragging, path) {
        if (!playing || !prepared || dragging) return@LaunchedEffect
        while (playing && !dragging) {
            val mp = holder.player ?: break
            runCatching {
                val dur = mp.duration
                if (dur > 0) durationMs = dur
                positionMs = mp.currentPosition.coerceIn(0, dur.coerceAtLeast(0))
            }
            delay(100)
        }
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            if (playing) {
                runCatching { holder.player?.pause() }
                playing = false
                wantPlay = false
            }
            if (dragging) {
                dragging = false
                onScrubLatest(false)
            }
        }
    }

    DisposableEffect(path, isCurrentPage) {
        if (!isCurrentPage) {
            onDispose { }
        } else {
            val mp = MediaPlayer()
            holder.player = mp
            prepared = false
            runCatching {
                mp.setDataSource(path)
                mp.setOnVideoSizeChangedListener { _, w, h ->
                    if (w > 0 && h > 0) {
                        videoW = w
                        videoH = h
                    }
                }
                mp.setOnInfoListener { _, what, _ ->
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        firstFrameReady = true
                    }
                    false
                }
                mp.setOnPreparedListener { p ->
                    if (p.videoWidth > 0 && p.videoHeight > 0) {
                        videoW = p.videoWidth
                        videoH = p.videoHeight
                    }
                    if (p.duration > 0) durationMs = p.duration
                    holder.surface?.let { s -> runCatching { p.setSurface(s) } }
                    prepared = true
                    if (positionMs > 0) {
                        runCatching { p.seekTo(positionMs) }
                    }
                    if (wantPlay && currentIsCurrent) {
                        runCatching {
                            p.start()
                            playing = true
                        }
                    }
                }
                mp.setOnCompletionListener { p ->
                    playing = false
                    wantPlay = false
                    positionMs = 0
                    runCatching { p.seekTo(0) }
                }
                mp.setOnErrorListener { _, _, _ ->
                    playing = false
                    wantPlay = false
                    true
                }
                mp.prepareAsync()
            }.onFailure {
                playing = false
                wantPlay = false
            }
            onDispose {
                playing = false
                wantPlay = false
                prepared = false
                firstFrameReady = false
                if (dragging) {
                    dragging = false
                    onScrubLatest(false)
                }
                runCatching { holder.player?.stop() }
                runCatching { holder.player?.release() }
                holder.player = null
                runCatching { holder.surface?.release() }
                holder.surface = null
            }
        }
    }

    fun togglePlay() {
        val mp = holder.player
        if (playing) {
            runCatching { mp?.pause() }
            playing = false
            wantPlay = false
        } else if (prepared && mp != null) {
            holder.surface?.let { s -> runCatching { mp.setSurface(s) } }
            runCatching {
                mp.start()
                playing = true
                wantPlay = true
            }
        } else {
            wantPlay = !wantPlay
        }
    }

    fun seekToMs(ms: Int) {
        val target = ms.coerceIn(0, durationMs.coerceAtLeast(0))
        positionMs = target
        if (prepared) {
            runCatching { holder.player?.seekTo(target.toLong(), MediaPlayer.SEEK_CLOSEST) }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onToggleFullscreenLatest() }
            ),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val vw = videoW.toFloat()
        val vh = videoH.toFloat()
        val scale = if (vw > 0f && vh > 0f) minOf(maxW / vw, maxH / vh) else 1f
        val dispW = with(density) { (if (vw > 0f) vw * scale else maxW).toDp() }
        val dispH = with(density) { (if (vh > 0f) vh * scale else maxH).toDp() }

        if (isCurrentPage) {
            AndroidView(
                factory = { c ->
                    TextureView(c).apply {
                        isOpaque = false
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val s = Surface(st)
                                holder.surface = s
                                runCatching { holder.player?.setSurface(s) }
                            }

                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                runCatching { holder.player?.setSurface(null) }
                                runCatching { holder.surface?.release() }
                                holder.surface = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {
                                if (playing && !firstFrameReady) firstFrameReady = true
                            }
                        }
                    }
                },
                modifier = Modifier.size(dispW, dispH)
            )
        }

        if (!firstFrameReady && poster != null) {
            Image(
                bitmap = poster,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
        ) {
            val shownFrac = if (dragging) dragFrac else if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
            val shownPosMs = if (dragging) (dragFrac * durationMs).toInt() else positionMs
            Column(
                horizontalAlignment = Alignment.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp + bottomControlPadding)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 播放 / 停止按钮固定在左下角进度条上方同一位置，点击才切换播放/停止
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xA614161A))
                            .border(0.5.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { togglePlay() }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            wantPlay && !prepared -> CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            playing -> SolidStopIcon(tint = Color.White, modifier = Modifier.size(15.dp))
                            else -> SolidPlayIcon(tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (dragging && durationMs > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xEB14161A))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${formatDuration(shownPosMs.toLong())} / ${formatDuration(durationMs.toLong())}",
                                style = AppTnum.micro,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (durationMs > 0) {
                    Spacer(Modifier.height(6.dp))
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures { offset ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val frac = (offset.x / w).coerceIn(0f, 1f)
                                    seekToMs((frac * durationMs).toInt())
                                }
                            }
                            .pointerInput(durationMs) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        dragging = true
                                        dragFrac = (offset.x / w).coerceIn(0f, 1f)
                                        onScrubLatest(true)
                                    },
                                    onDragEnd = {
                                        seekToMs((dragFrac * durationMs).toInt())
                                        dragging = false
                                        onScrubLatest(false)
                                    },
                                    onDragCancel = {
                                        dragging = false
                                        onScrubLatest(false)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        dragFrac = (change.position.x / w).coerceIn(0f, 1f)
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // 无底盒、无圆点，面性纯白填充条 + 柔和投影（白底背景下依然清晰可见）
                        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                            val cy = size.height / 2f
                            val trackW = size.width.coerceAtLeast(1f)
                            val trackH = if (dragging) 7.5.dp.toPx() else 6.dp.toPx()
                            val topY = cy - trackH / 2f
                            val r = CornerRadius(trackH / 2f)

                            for ((spreadDp, alpha) in listOf(3.5f to 0.08f, 2f to 0.14f, 0.8f to 0.22f)) {
                                val sp = spreadDp.dp.toPx()
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = alpha),
                                    topLeft = Offset(-sp * 0.35f, topY - sp * 0.25f + 1.dp.toPx()),
                                    size = Size(trackW + sp * 0.7f, trackH + sp * 0.8f),
                                    cornerRadius = CornerRadius((trackH + sp) / 2f)
                                )
                            }

                            drawRoundRect(
                                color = Color(0xB86E737B),
                                topLeft = Offset(0f, topY),
                                size = Size(trackW, trackH),
                                cornerRadius = r
                            )
                            val activeW = (trackW * shownFrac).coerceIn(0f, trackW)
                            if (activeW > 0f) {
                                val drawW = if (activeW < trackH) trackH.coerceAtMost(trackW) else activeW
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.96f),
                                    topLeft = Offset(0f, topY),
                                    size = Size(drawW, trackH),
                                    cornerRadius = r
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 详情页顶部的文件信息摘要（供网格长按预览使用，暂未启用） */
@Composable
fun ParamSummary(item: PhotoItem) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TinyTag(item.params.cameraLabel)
        if (item.params.exposureLabel.isNotBlank()) TinyTag(item.params.exposureLabel)
        TinyTag(ParamsFormat.formatBytes(item.params.fileSize))
    }
}
