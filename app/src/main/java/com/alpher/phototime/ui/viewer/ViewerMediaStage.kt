package com.alpher.phototime.ui.viewer

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.ImageDecoder
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.alpher.phototime.R
import com.alpher.phototime.backup.PtBackup
import com.alpher.phototime.file.FileOpen
import com.alpher.phototime.file.MediaTransfer
import com.alpher.phototime.file.formatDuration
import com.alpher.phototime.location.GeoCoder
import com.alpher.phototime.media.AnimatedImage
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
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
internal fun PhotoPage(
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
    /** 放大态下锁定的参考灯箱高度（px）；>0 时避免全屏切换引起贴合比例跳变 */
    zoomStageHeightPx: Int = 0,
    /** 放大态全屏切换时的垂直中心补偿（px），抵消容器 padding 变化引起的上下偏移 */
    fullscreenCompY: Float = 0f,
    /** 是否当前正在展示的页：仅当前页后台升级超高清大图与按区域原生解码 */
    isCurrentPage: Boolean = true,
    /** 当前照片所处的缩放档位（MIN / NORMAL / ZOOMED） */
    zoomTier: ViewerZoomTier = ViewerZoomTier.NORMAL,
    /** 逐级捏合跨档位（MIN→NORMAL 或 NORMAL→MIN）时的实时进度 `0f..1f` */
    onPinchTierProgress: (ViewerZoomTier, Float) -> Unit = { _, _ -> },
    /** 双指捏合结束回调：`commitStep = true` 表示完成跨入下一相邻档位 */
    onPinchTierEnd: (ViewerZoomTier, Boolean) -> Unit = { _, _ -> },
    /** 手势结束后把角度交给上层暂存 —— 是否落盘由「保存方向」决定 */
    onRotationSettled: (Int) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    val ver = ImageLoader.versionOf(path)
    var fastBmp by remember(path, ver) { mutableStateOf(ImageLoader.peekAnyViewerBitmap(path)) }
    val previewBmp = rememberImage(path, ImageLoader.PREVIEW_PX)
    var imageMeta by remember(path, ver) { mutableStateOf<ImageLoader.ImageMeta?>(null) }
    var detailBmp by remember(path, ver) {
        mutableStateOf(if (isCurrentPage) ImageLoader.peek(path, ImageLoader.DETAIL_PX) else null)
    }
    var regionTile by remember(path, ver) { mutableStateOf<ImageLoader.RegionTile?>(null) }
    val mayBeAnimated = remember(path) { AnimatedImage.mayBeAnimatedPath(path) }
    var animatedDrawable by remember(path, ver) { mutableStateOf<AnimatedImageDrawable?>(null) }

    LaunchedEffect(path, ver, isCurrentPage, mayBeAnimated) {
        if (!isCurrentPage || !mayBeAnimated) {
            animatedDrawable?.stop()
            animatedDrawable = null
            return@LaunchedEffect
        }
        val decoded = withContext(Dispatchers.IO) { decodeAnimatedDrawable(path) }
        animatedDrawable = decoded
        decoded?.start()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(animatedDrawable, isCurrentPage, lifecycleOwner) {
        val d = animatedDrawable
        if (d == null) {
            onDispose { }
        } else {
            if (isCurrentPage) d.start() else d.stop()
            val obs = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> if (isCurrentPage) d.start()
                    Lifecycle.Event.ON_PAUSE -> d.stop()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(obs)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(obs)
                d.stop()
            }
        }
    }

    LaunchedEffect(path, ver, fastBmp, previewBmp) {
        if (fastBmp == null && previewBmp == null) {
            ImageLoader.load(path, ImageLoader.FAST_PREVIEW_PX)?.let { loaded ->
                fastBmp = loaded
            }
        }
    }

    LaunchedEffect(path, ver, isCurrentPage, fastBmp, previewBmp, animatedDrawable) {
        if (!isCurrentPage || animatedDrawable != null) {
            detailBmp = null
            regionTile = null
            return@LaunchedEffect
        }
        val meta = imageMeta ?: ImageLoader.probeUprightMeta(path)?.also { imageMeta = it }
        val base = previewBmp ?: fastBmp ?: return@LaunchedEffect
        val needDetail = meta == null ||
            maxOf(meta.uprightWidth, meta.uprightHeight) > maxOf(base.width, base.height)
        if (needDetail && detailBmp == null) {
            detailBmp = ImageLoader.load(path, ImageLoader.DETAIL_PX)
        }
    }

    // 底层优先用已就绪的快速/预览图稳住几何尺寸与首帧零圈圈秒开；2560/4096 就绪后依次叠绘其上，零闪烁升级清晰度
    val bmp = fastBmp ?: previewBmp ?: detailBmp
    var showLoadingSpinner by remember(path, ver) { mutableStateOf(false) }
    LaunchedEffect(path, ver, bmp) {
        if (bmp != null) {
            showLoadingSpinner = false
        } else {
            showLoadingSpinner = false
            delay(150L)
            showLoadingSpinner = true
        }
    }
    val bw = bmp?.width ?: 0
    val bh = bmp?.height ?: 0
    var box by remember { mutableStateOf(IntSize.Zero) }

    val latestFloorPx by rememberUpdatedState(floorHeightPx)
    val latestZoomStageH by rememberUpdatedState(zoomStageHeightPx)
    val latestFullscreenCompY by rememberUpdatedState(fullscreenCompY)
    val latestBw by rememberUpdatedState(bw)
    val latestBh by rememberUpdatedState(bh)
    val latestImageMeta by rememberUpdatedState(imageMeta)
    val latestZoomTier by rememberUpdatedState(zoomTier)
    val latestOnPinchTierProgress by rememberUpdatedState(onPinchTierProgress)
    val latestOnPinchTierEnd by rememberUpdatedState(onPinchTierEnd)
    val latestOnRotationSettled by rememberUpdatedState(onRotationSettled)
    val latestOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val latestOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)

    // pointerInput(path) 的手势协程不会随外层重组重跑；每次从 State 读取最新几何与尺寸，
    // 彻底避免放大/全屏/拖拽抽屉后捕获首帧的 `box=0` 或旧尺寸导致拖动卡死。
    fun currentRefBox(): IntSize =
        if (latestZoomStageH > 0) IntSize(box.width, latestZoomStageH) else box
    fun currentGeoBox(): IntSize {
        val ref = currentRefBox()
        return IntSize(ref.width, maxOf(ref.height, latestFloorPx))
    }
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

    fun fillFor(deg: Float): Float = fillIn(currentRefBox(), deg)

    fun fillAt(deg: Float, _p: Float): Float = fillFor(deg)

    fun clampOff(o: Offset, deg: Float, t: Float = total): Offset {
        val ref = currentRefBox()
        val gb = currentGeoBox()
        val (baseW, baseH) = currentBaseSize(gb)
        return clampPanWithFloor(o, baseW * t, baseH * t, deg, ref, latestFloorPx)
    }

    fun isAtFill(): Boolean = zoomLevel <= 1f + FILL_EPS

    fun currentMaxZoom(deg: Float = settleAngle): Float {
        val gb = currentGeoBox()
        val (baseW, baseH) = currentBaseSize(gb)
        val meta = latestImageMeta
        val upW = meta?.uprightWidth ?: latestBw
        val upH = meta?.uprightHeight ?: latestBh
        return computeMaxZoom(upW, upH, baseW, baseH, fillFor(deg))
    }

    fun levelOf(t: Float, deg: Float): Float = zoomLevelOf(t, fillFor(deg), currentMaxZoom(deg))

    LaunchedEffect(box, bw, bh, floorHeightPx, zoomStageHeightPx, settleAngle) {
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

    LaunchedEffect(
        path,
        ver,
        isCurrentPage,
        imageMeta,
        detailBmp,
        previewBmp,
        fastBmp,
        box,
        bw,
        bh,
        floorHeightPx,
        zoomStageHeightPx,
        fullscreenCompY,
        total,
        zoomLevel,
        offset,
        rotation,
        settleAngle,
        gesturing,
        animating
    ) {
        val meta = imageMeta
        val fullBmp = detailBmp ?: previewBmp ?: fastBmp
        val fullW = fullBmp?.width ?: 0
        val fullH = fullBmp?.height ?: 0
        if (!isCurrentPage || animatedDrawable != null || meta == null ||
            (meta.uprightWidth <= fullW + 16 && meta.uprightHeight <= fullH + 16)
        ) {
            regionTile = null
            return@LaunchedEffect
        }
        if (zoomLevel <= 1.2f) {
            regionTile = null
            return@LaunchedEffect
        }
        if (gesturing || animating || kotlin.math.abs(rotation - settleAngle) > 0.1f) {
            return@LaunchedEffect
        }
        val strictSpec = computeVisibleUprightRegion(
            box = box,
            floorHeightPx = floorHeightPx,
            bw = bw,
            bh = bh,
            total = total,
            offset = offset,
            rotationDeg = rotation,
            uprightW = meta.uprightWidth,
            uprightH = meta.uprightHeight,
            overscanRatio = 0f,
            zoomStageHeightPx = zoomStageHeightPx,
            fullscreenCompY = fullscreenCompY
        ) ?: return@LaunchedEffect
        val spec = computeVisibleUprightRegion(
            box = box,
            floorHeightPx = floorHeightPx,
            bw = bw,
            bh = bh,
            total = total,
            offset = offset,
            rotationDeg = rotation,
            uprightW = meta.uprightWidth,
            uprightH = meta.uprightHeight,
            overscanRatio = 0.22f,
            zoomStageHeightPx = zoomStageHeightPx,
            fullscreenCompY = fullscreenCompY
        ) ?: return@LaunchedEffect
        val viewportMax = maxOf(box.width, box.height, floorHeightPx, zoomStageHeightPx)
        val desiredTilePx = (viewportMax * 1.45f).toInt()
            .coerceIn(ImageLoader.REGION_TILE_MAX_PX, ImageLoader.REGION_TILE_HARD_CAP_PX)
        val regionW = spec.r - spec.l
        val regionH = spec.b - spec.t
        if (!shouldDecodeRegionTile(
                uprightW = meta.uprightWidth,
                uprightH = meta.uprightHeight,
                loadedFullW = fullW,
                loadedFullH = fullH,
                regionW = regionW,
                regionH = regionH,
                desiredTilePx = desiredTilePx
            )
        ) {
            regionTile = null
            return@LaunchedEffect
        }
        val desiredSample = ImageLoader.computeRegionSampleSize(maxOf(regionW, regionH), desiredTilePx)
        val existing = regionTile
        if (existing != null && isRegionCoveredByTile(
                tileL = existing.l,
                tileT = existing.t,
                tileR = existing.r,
                tileB = existing.b,
                tileSample = existing.sampleSize,
                visible = strictSpec,
                desiredSample = desiredSample
            )
        ) {
            return@LaunchedEffect
        }
        delay(60L)
        val tile = ImageLoader.loadRegionTile(
            path = path,
            meta = meta,
            l = spec.l,
            t = spec.t,
            r = spec.r,
            b = spec.b,
            maxTilePx = desiredTilePx
        )
        if (tile != null) regionTile = tile
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (bmp == null) {
            if (showLoadingSpinner) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Box(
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
                                    if (isAtFill()) {
                                        val targetZoom = computeDoubleTapZoom(
                                            bw = latestBw,
                                            bh = latestBh,
                                            rotationDeg = rotation,
                                            refBox = currentRefBox(),
                                            floorHeightPx = latestFloorPx,
                                            maxZoom = currentMaxZoom(rotation)
                                        )
                                        animateZoomTo(fill * targetZoom, secondDown.position)
                                    } else {
                                        animateZoomTo(fill, null)
                                    }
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
                            var startTier = ViewerZoomTier.NORMAL
                            var tierProgress = 0f
                            var gestureEnteredZoomed = false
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
                                        startTier = latestZoomTier
                                        tierProgress = 0f
                                        gestureEnteredZoomed = startTier == ViewerZoomTier.ZOOMED
                                        rotRaw = 0f
                                        zoomRaw = 1f
                                    }
                                    val dz = event.calculateZoom()
                                    if (dz.isFinite() && dz > 0f) {
                                        zoomRaw = (zoomRaw * dz).coerceIn(0.1f, MAX_ZOOM_CEILING)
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
                                        when (startTier) {
                                            ViewerZoomTier.MIN -> {
                                                // 最小档单次捏合最多只能展开到正常档（1x + 底部抽屉），严禁直接进入放大档
                                                total = startFill
                                                zoomLevel = 1f
                                                val prog = if (eff > 1f) pinchExpandToNormalProgress(eff) else 0f
                                                if (prog != tierProgress) {
                                                    tierProgress = prog
                                                    latestOnPinchTierProgress(ViewerZoomTier.MIN, prog)
                                                }
                                            }
                                            ViewerZoomTier.NORMAL -> {
                                                val desiredTotal = startTotal * eff
                                                val maxZoom = currentMaxZoom(settleAngle)
                                                if (desiredTotal >= startFill) {
                                                    total = desiredTotal.coerceIn(startFill, startFill * maxZoom)
                                                    zoomLevel = levelOf(total, settleAngle)
                                                    if (zoomLevel > 1f + FILL_EPS) gestureEnteredZoomed = true
                                                    if (tierProgress > 0f) {
                                                        tierProgress = 0f
                                                        latestOnPinchTierProgress(ViewerZoomTier.NORMAL, 0f)
                                                    }
                                                } else {
                                                    total = startFill
                                                    zoomLevel = 1f
                                                    if (!gestureEnteredZoomed) {
                                                        val prog = pinchShrinkProgress(desiredTotal, startFill)
                                                        if (prog != tierProgress) {
                                                            tierProgress = prog
                                                            latestOnPinchTierProgress(ViewerZoomTier.NORMAL, prog)
                                                        }
                                                    }
                                                }
                                            }
                                            ViewerZoomTier.ZOOMED -> {
                                                // 放大档单次捏合最多回到正常档（1x + 底部抽屉），绝不一次跳回最小档
                                                val maxZoom = currentMaxZoom(settleAngle)
                                                total = (startTotal * eff).coerceIn(startFill, startFill * maxZoom)
                                                zoomLevel = levelOf(total, settleAngle)
                                            }
                                        }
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
                            val incidentalRot = kotlin.math.abs(goal - startRot) >= ROT_ONLY_ANGLE && tierProgress < 0.35f
                            latestOnZoomChanged(zoomed)
                            latestOnPinchTierEnd(
                                startTier,
                                !incidentalRot && tierProgress >= PINCH_TIER_THRESHOLD
                            )
                        }
                    }
                    // 缩放 + 平移（屏幕坐标系，必须在旋转之外）
                    .graphicsLayer {
                        // 全部用**这一帧**的 `size` 现算：`box` 是 onSizeChanged 写的，比布局晚一帧，
                        // 拿它算旋转过的照片（fill 随灯箱高度变）边缘就会一帧大、一帧小地闪。
                        val w = size.width.toInt()
                        val h = size.height.toInt()
                        if (w > 0 && h > 0 && bw > 0 && bh > 0) {
                            // 有效画布：放大全屏切换时优先保持放大基准高度，否则兜底中档灯箱高度
                            val baseH = if (latestZoomStageH > 0) latestZoomStageH else h
                            val effH = maxOf(baseH, floorHeightPx)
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
                            // 灯箱被抽屉压矮时把照片"留在原地"；全屏切换期间再叠加上下 padding 变化补偿，保持视觉位置零跳动
                            translationY = offset.y + (floorHeightPx - baseH).coerceAtLeast(0) / 2f + latestFullscreenCompY
                        }
                    }
                    // 只负责旋转
                    .graphicsLayer { rotationZ = rotation }
            ) {
                val activeAnim = animatedDrawable
                if (activeAnim != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize()
                    )
                    AndroidView(
                        factory = { context ->
                            ImageView(context).apply {
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                isClickable = false
                                isFocusable = false
                                setImageDrawable(activeAnim)
                                if (isCurrentPage && !activeAnim.isRunning) activeAnim.start()
                            }
                        },
                        update = { iv ->
                            if (iv.drawable !== activeAnim) {
                                iv.setImageDrawable(activeAnim)
                            }
                            if (isCurrentPage) {
                                if (!activeAnim.isRunning) activeAnim.start()
                            } else {
                                if (activeAnim.isRunning) activeAnim.stop()
                            }
                        },
                        onRelease = { iv ->
                            (iv.drawable as? AnimatedImageDrawable)?.stop()
                            iv.setImageDrawable(null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    // 单层绘制当前已就绪的最高清全图（4096 → 2560 → 1440），消除三层重绘开销与边缘插值重影
                    val displayBmp = detailBmp ?: previewBmp ?: fastBmp ?: bmp
                    Image(
                        bitmap = displayBmp,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.Center,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize()
                    )
                    val activeTile = regionTile
                    val activeMeta = imageMeta
                    if (activeTile != null && activeMeta != null && bw > 0 && bh > 0) {
                        val tileSharperThanBase =
                            (displayBmp.width.toFloat() / activeMeta.uprightWidth.coerceAtLeast(1)) <
                                (1f / activeTile.sampleSize.coerceAtLeast(1)) * 0.99f
                        if (tileSharperThanBase) {
                            val tilePaint = remember {
                                android.graphics.Paint(
                                    android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG
                                )
                            }
                            val tileDstRect = remember { android.graphics.RectF() }
                            Canvas(Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val cNode = containRotated(bw, bh, 0f, w.toInt(), h.toInt())
                                val dispW = bw * cNode
                                val dispH = bh * cNode
                                val imgLeft = (w - dispW) / 2f
                                val imgTop = (h - dispH) / 2f
                                val uw = activeMeta.uprightWidth.toFloat().coerceAtLeast(1f)
                                val uh = activeMeta.uprightHeight.toFloat().coerceAtLeast(1f)
                                val dstLeft = imgLeft + (activeTile.l / uw) * dispW
                                val dstTop = imgTop + (activeTile.t / uh) * dispH
                                val dstW = ((activeTile.r - activeTile.l) / uw) * dispW
                                val dstH = ((activeTile.b - activeTile.t) / uh) * dispH
                                // 用浮点 RectF 直接贴绘局部高清图，消除高倍放大下整数取整被放大 12~32 倍引起的接缝错位
                                tileDstRect.set(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH)
                                drawIntoCanvas { canvas ->
                                    canvas.nativeCanvas.drawBitmap(
                                        activeTile.bitmap.asAndroidBitmap(),
                                        null,
                                        tileDstRect,
                                        tilePaint
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val ANIMATED_MAX_SIDE_PX = 1440

/**
 * 使用 Android 11+ 原生 `ImageDecoder.decodeDrawable` 解码动图（GIF / 动态 WebP）。
 * 若文件实为静态单帧，返回 null 并自动沿用常规静态大图与区域解码管线。
 */
private fun decodeAnimatedDrawable(path: String): AnimatedImageDrawable? = runCatching {
    val f = File(path)
    if (!f.isFile || !AnimatedImage.isAnimatedImage(f)) return null
    val source = ImageDecoder.createSource(f)
    val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val maxSide = maxOf(w, h)
        if (maxSide > ANIMATED_MAX_SIDE_PX) {
            val ratio = ANIMATED_MAX_SIDE_PX.toFloat() / maxSide.toFloat()
            decoder.setTargetSize(
                (w * ratio).toInt().coerceAtLeast(1),
                (h * ratio).toInt().coerceAtLeast(1)
            )
        }
    }
    (drawable as? AnimatedImageDrawable)?.apply {
        repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
    }
}.getOrNull()

internal data class UprightRegionRect(val l: Int, val t: Int, val r: Int, val b: Int)

internal fun computeVisibleUprightRegion(
    box: IntSize,
    floorHeightPx: Int,
    bw: Int,
    bh: Int,
    total: Float,
    offset: Offset,
    rotationDeg: Float,
    uprightW: Int,
    uprightH: Int,
    overscanRatio: Float = 0.15f,
    zoomStageHeightPx: Int = 0,
    fullscreenCompY: Float = 0f
): UprightRegionRect? {
    val w = box.width
    val h = box.height
    if (w <= 0 || h <= 0 || bw <= 0 || bh <= 0 || uprightW <= 0 || uprightH <= 0) return null
    val baseH = if (zoomStageHeightPx > 0) zoomStageHeightPx else h
    val effH = maxOf(baseH, floorHeightPx)
    val cNode = containRotated(bw, bh, 0f, w, h)
    val cEff = containRotated(bw, bh, 0f, w, effH)
    if (cNode <= 0f || cEff <= 0f) return null
    val fillNow = containRotated(bw, bh, rotationDeg, w, effH) / cEff
    val s = maxOf(total, fillNow) * FILL_OVERDRAW * (cEff / cNode)
    if (s <= 0f) return null
    val dispW = bw * cNode
    val dispH = bh * cNode
    if (dispW <= 0f || dispH <= 0f) return null
    val tx = offset.x
    val ty = offset.y + (floorHeightPx - baseH).coerceAtLeast(0) / 2f + fullscreenCompY
    val rad = Math.toRadians((((rotationDeg % 360f) + 360f) % 360f).toDouble())
    val cos = kotlin.math.cos(rad).toFloat()
    val sin = kotlin.math.sin(rad).toFloat()

    var minIx = Float.POSITIVE_INFINITY
    var maxIx = Float.NEGATIVE_INFINITY
    var minIy = Float.POSITIVE_INFINITY
    var maxIy = Float.NEGATIVE_INFINITY
    val corners = arrayOf(
        0f to 0f,
        w.toFloat() to 0f,
        0f to h.toFloat(),
        w.toFloat() to h.toFloat()
    )
    for ((sx, sy) in corners) {
        val px = (sx - w / 2f - tx) / s
        val py = (sy - h / 2f - ty) / s
        val lx = px * cos + py * sin
        val ly = -px * sin + py * cos
        val ix = (lx / dispW + 0.5f) * uprightW
        val iy = (ly / dispH + 0.5f) * uprightH
        if (ix < minIx) minIx = ix
        if (ix > maxIx) maxIx = ix
        if (iy < minIy) minIy = iy
        if (iy > maxIy) maxIy = iy
    }
    val spanX = (maxIx - minIx).coerceAtLeast(1f)
    val spanY = (maxIy - minIy).coerceAtLeast(1f)
    val padX = spanX * overscanRatio
    val padY = spanY * overscanRatio
    val l = kotlin.math.floor((minIx - padX).toDouble()).toInt().coerceIn(0, uprightW)
    val t = kotlin.math.floor((minIy - padY).toDouble()).toInt().coerceIn(0, uprightH)
    val r = kotlin.math.ceil((maxIx + padX).toDouble()).toInt().coerceIn(l, uprightW)
    val b = kotlin.math.ceil((maxIy + padY).toDouble()).toInt().coerceIn(t, uprightH)
    if (r - l < 16 || b - t < 16) return null
    return UprightRegionRect(l, t, r, b)
}

/**
 * 判断局部区域解码是否确实能提供高于当前已加载全图位图的像素密度。
 * 杜绝旧逻辑中 2x 放大时解码出低密度瓦片覆盖 4096 高清全图、反而越放越糊的问题。
 */
internal fun shouldDecodeRegionTile(
    uprightW: Int,
    uprightH: Int,
    loadedFullW: Int,
    loadedFullH: Int,
    regionW: Int,
    regionH: Int,
    desiredTilePx: Int
): Boolean {
    if (uprightW <= 0 || uprightH <= 0 || regionW <= 0 || regionH <= 0) return false
    if (loadedFullW <= 0 || loadedFullH <= 0) return true
    val fullDensity = minOf(
        loadedFullW.toFloat() / uprightW.toFloat(),
        loadedFullH.toFloat() / uprightH.toFloat()
    )
    if (fullDensity >= 0.99f) return false
    val sample = ImageLoader.computeRegionSampleSize(maxOf(regionW, regionH), desiredTilePx)
    val tileDensity = 1f / sample.toFloat()
    return tileDensity > fullDensity * 1.02f
}

/** 当前缓存瓦片是否已完整覆盖可视区且清晰度不低于目标采样率（微移免重解） */
internal fun isRegionCoveredByTile(
    tileL: Int,
    tileT: Int,
    tileR: Int,
    tileB: Int,
    tileSample: Int,
    visible: UprightRegionRect,
    desiredSample: Int
): Boolean = tileSample <= desiredSample &&
    tileL <= visible.l &&
    tileT <= visible.t &&
    tileR >= visible.r &&
    tileB >= visible.b

// ---------------------------------------------------------------------------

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
internal fun settleSpring() = spring<Float>(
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
internal const val ZOOM_DEAD_ZONE = 0.02f

/** 双击放大到的基础倍数（相对"贴住灯箱"的大小，长截图/全景图还会自动放大至铺满短边） */
internal const val DOUBLE_TAP_ZOOM = 3f

/** 基础最大放大倍数（相对贴合值）；高像素照片与超长截图还会按原生像素比例动态放宽至 [MAX_ZOOM_CEILING] */
internal const val MAX_ZOOM = 12f

/** 动态放大倍数的硬上限（兼顾 50MP/200MP 细节查看与超长截图可读性，同时保证拖动可控） */
internal const val MAX_ZOOM_CEILING = 32f

/** 按照片原生像素尺寸与当前 1x 显示尺寸动态计算最大放大倍数（至少允许放大到 3x 原生像素或 [MAX_ZOOM]） */
internal fun computeMaxZoom(
    uprightW: Int,
    uprightH: Int,
    baseW: Float,
    baseH: Float,
    fill: Float = 1f
): Float {
    if (uprightW <= 0 || uprightH <= 0 || baseW <= 0f || baseH <= 0f || fill <= 0f) {
        return MAX_ZOOM
    }
    val nativeZoom = maxOf(uprightW / (baseW * fill), uprightH / (baseH * fill))
    return maxOf(MAX_ZOOM, nativeZoom * 3f).coerceAtMost(MAX_ZOOM_CEILING)
}

/** 计算双击目标倍率：普通照片直达 [DOUBLE_TAP_ZOOM]，超长截图/全景图自动铺满可视短边（上限 6x） */
internal fun computeDoubleTapZoom(
    bw: Int,
    bh: Int,
    rotationDeg: Float,
    refBox: IntSize,
    floorHeightPx: Int,
    maxZoom: Float = MAX_ZOOM
): Float {
    val w = refBox.width
    val effH = maxOf(refBox.height, floorHeightPx)
    if (w <= 0 || effH <= 0 || bw <= 0 || bh <= 0) return DOUBLE_TAP_ZOOM.coerceAtMost(maxZoom)
    val contain = containRotated(bw, bh, rotationDeg, w, effH)
    if (contain <= 0f) return DOUBLE_TAP_ZOOM.coerceAtMost(maxZoom)
    val coverRatio = coverRotated(bw, bh, rotationDeg, w, effH) / contain
    return maxOf(DOUBLE_TAP_ZOOM, coverRatio).coerceAtMost(minOf(maxZoom, 6f))
}

internal enum class ViewerZoomTier {
    /** 最小档：抽屉在中部，照片 1x 撑满中部灯箱 */
    MIN,
    /** 正常档：抽屉在最底部（或全屏），照片 1x 撑满底部大灯箱 */
    NORMAL,
    /** 放大档：抽屉在最底部（或全屏），照片比正常档更大（> 1x） */
    ZOOMED
}

internal fun resolveViewerZoomTier(
    zoomed: Boolean,
    fullscreen: Boolean,
    sheetPx: Float,
    minPx: Float,
    defaultPx: Float
): ViewerZoomTier = when {
    zoomed -> ViewerZoomTier.ZOOMED
    fullscreen -> ViewerZoomTier.NORMAL
    defaultPx <= minPx + 2f -> ViewerZoomTier.NORMAL
    sheetPx < defaultPx - minOf(12f, (defaultPx - minPx) * 0.25f) -> ViewerZoomTier.NORMAL
    else -> ViewerZoomTier.MIN
}

/** 从 1x 贴合态继续捏合缩小以抬升抽屉的映射下限比例 */
internal const val PINCH_SHRINK_MIN_RATIO = 0.55f

/** 从最小档双指捏合放大到正常档的映射上限比例 */
internal const val PINCH_EXPAND_MAX_RATIO = 1.45f

/** 最小档 ↔ 正常档之间跨越超过该比例时松手吸附到目标档位 */
internal const val PINCH_TIER_THRESHOLD = 0.18f

internal fun fullscreenCompensationY(
    refTop: Float,
    refBot: Float,
    curTop: Float,
    curBot: Float
): Float = ((refTop - refBot) - (curTop - curBot)) / 2f

internal fun pinchShrinkProgress(desiredTotal: Float, startFill: Float): Float {
    if (startFill <= 0f || desiredTotal >= startFill) return 0f
    val under = (desiredTotal / startFill).coerceIn(PINCH_SHRINK_MIN_RATIO, 1f)
    return ((1f - under) / (1f - PINCH_SHRINK_MIN_RATIO)).coerceIn(0f, 1f)
}

internal fun pinchExpandToNormalProgress(eff: Float): Float {
    if (eff <= 1f) return 0f
    return ((eff - 1f) / (PINCH_EXPAND_MAX_RATIO - 1f)).coerceIn(0f, 1f)
}

/**
 * 判定"已经贴住灯箱"的相对容差。
 *
 * 用相对值而不是 0.01 这样的绝对值：贴合倍率本身在不同角度/灯箱高度下从 0.6 到 2 不等，
 * 绝对值在大倍率下会宽到把一次轻度放大也当成"没放大"，双击就永远回不到贴合。
 */
internal const val FILL_EPS = 0.01f

/**
 * 贴边时的过绘系数（0.1%，在 1080p 上也就 1~2 像素）。
 *
 * 贴合倍率是"除一下再乘回去"算出来的，末位误差会让照片比灯箱小 1 个像素 ——
 * 那一像素在灯箱底色上就是一条会闪的亮/暗线。宁可多画一点点，多出来的被 `clipToBounds` 裁掉。
 */
internal const val FILL_OVERDRAW = 1.001f

/** 松手后吸附到直角的时长。太短显得硬，太长会觉得"拖泥带水" */
internal const val SNAP_MS = 260

/** 双击放大 / 还原的时长 */
internal const val ZOOM_MS = 240

/** 旋转死区（度）：小于这个角度的抖动不算"要旋转"。6° 是"滤掉抖动"与"跟手"的折中 */
internal const val ROT_DEAD_ZONE = 6f

/**
 * 转角超过这个度数、且缩放变化小于 [ROT_ONLY_ZOOM]，就把这次手势判定为**纯旋转**。
 *
 * 双指旋转时两指不可能等距绕圈，间距必然会有几 % 到十几 % 的变化，`calculateZoom()`
 * 会把它当成"放大"。这些假放大危害不小：
 *  1) `scale > 1.01` → 单指拖动被当作"平移照片"消费掉 → **左右翻页失效**；
 *  2) 旋转后本该自动撑满，却被当成"用户已放大"，保持原尺寸。
 * 所以纯旋转收手时把这点缩放抹掉。
 */
internal const val ROT_ONLY_ANGLE = 12f

/** 判定纯旋转时容忍的缩放变化比例（20% 以内都算误触） */
internal const val ROT_ONLY_ZOOM = 0.2f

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
internal fun zoomLevelOf(total: Float, fill: Float, maxZoom: Float = MAX_ZOOM): Float {
    if (fill <= 0f) return 1f
    val l = total / fill
    return if (l <= 1f + FILL_EPS) 1f else l.coerceAtMost(maxZoom.coerceAtLeast(MAX_ZOOM))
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
internal fun MotionPhotoStage(
    path: String,
    motionRange: MotionPhoto.VideoRange?,
    motionPlaying: Boolean,
    onStopMotion: () -> Unit,
    initialRotation: Int,
    floorHeightPx: Int,
    zoomStageHeightPx: Int = 0,
    fullscreenCompY: Float = 0f,
    isCurrentPage: Boolean = true,
    zoomTier: ViewerZoomTier = ViewerZoomTier.NORMAL,
    onPinchTierProgress: (ViewerZoomTier, Float) -> Unit = { _, _ -> },
    onPinchTierEnd: (ViewerZoomTier, Boolean) -> Unit = { _, _ -> },
    onRotationSettled: (Int) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        PhotoPage(
            path = path,
            initialRotation = initialRotation,
            floorHeightPx = floorHeightPx,
            zoomStageHeightPx = zoomStageHeightPx,
            fullscreenCompY = fullscreenCompY,
            isCurrentPage = isCurrentPage,
            zoomTier = zoomTier,
            onPinchTierProgress = onPinchTierProgress,
            onPinchTierEnd = onPinchTierEnd,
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
internal fun MotionClipLayer(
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
internal fun VideoStage(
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
