package com.alpher.phototime.ui

import android.widget.VideoView
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.alpher.phototime.FileOpen
import com.alpher.phototime.GeoCoder
import com.alpher.phototime.GeoPoint
import com.alpher.phototime.ImageLoader
import com.alpher.phototime.ParamsFormat
import com.alpher.phototime.PhotoItem
import com.alpher.phototime.PhotoRotation
import com.alpher.phototime.ShootingParams
import com.alpher.phototime.TargetTimes
import com.alpher.phototime.rememberImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/** 抽屉顶部圆角 */
private val SHEET_CORNER = 22.dp

/** 抽屉最多拉到多高：再多就把图压没了 */
private const val SHEET_MAX_FRACTION = 0.94f

/**
 * 抽屉最低档的**保底**高度：把手 + 按钮行。
 *
 * 不能用"实测头部高度"直接当下限 —— 头部是在抽屉内部测量的，抽屉越矮、它能分到的高度越小，
 * 测出来就越小，下限跟着变小，下一帧又能拖得更矮……最后会一路收成 0（抽屉整个消失）。
 * 所以取"实测值"与这个常量的**较大者**，并且给头部加 heightIn，保证它永远完整可见。
 */
private val SHEET_HEADER_MIN = 64.dp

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
    targetOf: (PhotoItem) -> TargetTimes,
    onClose: () -> Unit,
    onEditTime: (PhotoItem) -> Unit,
    onDelete: (PhotoItem) -> Unit,
    onDiagnose: (PhotoItem) -> Unit,
    onShowMap: (PhotoItem) -> Unit,
    /** 翻页时把当前页回给上层，供地图/选点返回后恢复位置 */
    onPageChanged: (Int) -> Unit,
    onSetLocation: (PhotoItem) -> Unit,
    onClearLocation: (PhotoItem) -> Unit,
    onMessage: (String) -> Unit,
    applying: Boolean
) {
    if (items.isEmpty()) return
    val start = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = start) { items.size }
    var zoomed by remember { mutableStateOf(false) }
    val current = items.getOrNull(pagerState.currentPage) ?: items[start]
    val target = targetOf(current)
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // 本次浏览里手动转过的角度：**只在内存里**，不点「保存方向」就随组合一起丢掉。
    val pendingRotation = remember { mutableStateMapOf<String, Int>() }
    val savedRotation = PhotoRotation.of(ctx, current.path)
    val shownRotation = pendingRotation[current.path] ?: savedRotation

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
        val density = LocalDensity.current
        val fullPx = with(density) { maxHeight.toPx() }
        val widthPx = with(density) { maxWidth.toPx() }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val topBarPx = with(density) { TOP_BAR_HEIGHT.toPx() } +
            WindowInsets.statusBars.getTop(density)

        // 抽屉最低 = 只露出可拖拽的头部（把手 + 按钮行）
        var headerPx by remember { mutableStateOf(0) }
        val headerMinPx = with(density) { SHEET_HEADER_MIN.toPx() }
        val minPx = maxOf(headerPx.toFloat(), headerMinPx)
        // 抽屉最高：既不超过屏高固定比例，也得给照片区留 30% 屏高
        val maxPx = minOf(fullPx * SHEET_MAX_FRACTION, fullPx - topBarPx - fullPx * 0.30f)
            .coerceAtLeast(minPx)

        // 默认高度：留给照片区的正好是 3:2 满宽那么高（屏宽 × 2/3）
        val photoBoxH = widthPx * 2f / 3f
        val defaultPx = (fullPx - topBarPx - photoBoxH).coerceIn(minPx, maxPx)
        var sheetPx by remember(defaultPx) { mutableFloatStateOf(defaultPx) }
        LaunchedEffect(minPx, maxPx) {
            sheetPx = sheetPx.coerceIn(minPx, maxPx)
        }
        val scope = rememberCoroutineScope()

        /** 松手后吸到最近档位（最小 / 默认 / 最大） */
        fun snapSheet() {
            val anchors = floatArrayOf(minPx, defaultPx, maxPx)
            val goal = anchors.minByOrNull { kotlin.math.abs(it - sheetPx) } ?: sheetPx
            scope.launch { animate(sheetPx, goal) { v, _ -> sheetPx = v } }
        }

        val dragState = rememberDraggableState { delta ->
            sheetPx = (sheetPx - delta).coerceIn(minPx, maxPx)
        }

        // 参数区滚到顶后继续下拉 → 把这段下拉转成"收抽屉"
        val paramScroll = rememberScrollState()
        var foldingSheet by remember { mutableStateOf(false) }
        val sheetScroll = object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y > 0f && paramScroll.value <= 0 && sheetPx > minPx) {
                    val dy = minOf(available.y, sheetPx - minPx)
                    sheetPx -= dy
                    foldingSheet = true
                    return Offset(0f, dy)
                }
                if (available.y < 0f) foldingSheet = false
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (foldingSheet) {
                    snapSheet()
                    foldingSheet = false
                    return androidx.compose.ui.unit.Velocity.Zero
                }
                return available
            }
        }

        Column(Modifier.fillMaxSize()) {
            // ---- 顶栏 ----
            AppTopBar(
                modifier = Modifier.statusBarsPadding(),
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            current.name,
                            fontSize = AppText.Label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            "${pagerState.currentPage + 1} / ${items.size}",
                            fontSize = AppText.Label,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                    }
                }
            )

            // ---- 图 / 视频 ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(lightbox)
                    // 放大后的照片必须被裁在这块灯箱里，否则会画到顶栏和抽屉上
                    .clipToBounds()
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !zoomed,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val pageItem = items[page]
                    if (pageItem.isVideo) {
                        VideoStage(pageItem.path)
                    } else {
                        PhotoPage(
                            path = pageItem.path,
                            initialRotation = pendingRotation[pageItem.path]
                                ?: PhotoRotation.of(ctx, pageItem.path),
                            onRotationSettled = { deg -> pendingRotation[pageItem.path] = deg },
                            // 只有当前页的放大状态才算数：滑走的页面上报的 false 不能解锁翻页
                            onZoomChanged = { z ->
                                if (pagerState.currentPage == page) zoomed = z
                            }
                        )
                    }
                }
            }

            // ---- 抽屉 ----
            // 外面垫一层灯箱色：面板自己有圆角，两侧露出来的必须是灯箱，圆角才看得出来
            Box(Modifier.fillMaxWidth().background(lightbox)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { sheetPx.toDp() }),
                    shape = RoundedCornerShape(topStart = SHEET_CORNER, topEnd = SHEET_CORNER),
                    color = MaterialTheme.colorScheme.background,
                    shadowElevation = 14.dp
                ) {
                    Column(Modifier.fillMaxSize()) {
                        // 可拖拽的头部：把手 + 操作行
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = SHEET_HEADER_MIN)
                                .padding(top = 6.dp)
                                .onSizeChanged { headerPx = it.height }
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = dragState,
                                    onDragStopped = { snapSheet() }
                                )
                        ) {
                            Box(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        )
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MiniAction(text = "设置时间", active = true) { onEditTime(current) }
                                if (applying) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "写入中…",
                                        fontSize = AppText.Caption,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                LinkText("诊断") { onDiagnose(current) }
                                LinkText("删除", color = MaterialTheme.colorScheme.error) {
                                    onDelete(current)
                                }
                            }
                        }

                        HorizontalDivider()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(paramScroll)
                                .nestedScroll(sheetScroll)
                                .padding(horizontal = 16.dp)
                                .padding(top = 10.dp)
                        ) {
                            // ---- 时间 ----
                            SectionTitle("时间")
                            Row(Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    TimeLine("拍摄", current.exifTime, target.shot)
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Column(Modifier.weight(1f)) {
                                    TimeLine("修改", current.mediaModify, target.modify)
                                }
                            }
                            if (!current.writable) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "这个格式改不了文件内部的拍摄时间，只能改修改时间",
                                    fontSize = AppText.Caption,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // ---- 方向调整（视频没有）----
                            if (!current.isVideo) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "方向调整",
                                        fontSize = AppText.Body,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (shownRotation != savedRotation) {
                                        LinkText("还原", color = MaterialTheme.colorScheme.onSurfaceVariant) {
                                            pendingRotation[current.path] = savedRotation
                                        }
                                        LinkText("保存方向") {
                                            PhotoRotation.set(ctx, current.path, shownRotation)
                                            pendingRotation.remove(current.path)
                                        }
                                    }
                                }
                                Text(
                                    if (shownRotation == 0) "旋转图片以调整方向"
                                    else "已旋转 ${shownRotation}°",
                                    fontSize = AppText.Label,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // ---- 位置 ----
                            Spacer(Modifier.height(12.dp))
                            SectionTitle("位置信息")
                            val gps = current.params
                            val coord = gps.gpsLabel
                            if (coord != null) {
                                ParamRow(
                                    label = "坐标",
                                    value = coord,
                                    onClick = { onShowMap(current) }
                                )
                                if (place.first) {
                                    ParamRow("地点", "查询中…")
                                } else {
                                    place.second?.let { ParamRow("地点", it) }
                                }
                                gps.altitude?.let { ParamRow("海拔", it) }
                                gps.gpsSourceLabel?.let { ParamRow("位置来源", it) }
                                gps.gpsAccuracyMeters?.let {
                                    ParamRow("位置误差", "±${String.format("%.0f", it)} 米")
                                }
                                // 只给"不是原图坐标"的入口：原图坐标不该被本 app 抹掉
                                if (gps.gpsSourceLabel != null) {
                                    Spacer(Modifier.height(4.dp))
                                    LinkText("清除位置", color = MaterialTheme.colorScheme.error) {
                                        onClearLocation(current)
                                    }
                                }
                            } else {
                                ParamRow(
                                    label = "坐标",
                                    value = "没有坐标",
                                    actionLabel = "设置位置",
                                    onAction = { onSetLocation(current) }
                                )
                            }

                            // ---- 拍摄参数（位置已单独提到上面，这里跳过重复那一组）----
                            current.params.groups().forEach { group ->
                                if (group.title == ShootingParams.GROUP_LOCATION) return@forEach
                                if (group.rows.isEmpty()) return@forEach
                                Spacer(Modifier.height(12.dp))
                                SectionTitle(group.title)
                                group.rows.forEach { (k, v) -> ParamRow(label = k, value = v) }
                            }

                            // ---- 文件 ----
                            Spacer(Modifier.height(12.dp))
                            SectionTitle("文件")
                            ParamRow("路径", current.path)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinkText("复制路径") {
                                    clipboard.setText(AnnotatedString(current.path))
                                    onMessage("已复制路径")
                                }
                                LinkText("更多打开方式") {
                                    val r = FileOpen.open(ctx, current.path)
                                    if (!r.ok) onMessage(r.message ?: "打不开这个文件")
                                }
                            }

                            Spacer(Modifier.height(26.dp + navBottom))
                        }
                    }
                }
            }
        }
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
@Composable
private fun PhotoPage(
    path: String,
    initialRotation: Int,
    onRotationSettled: (Int) -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    val bmp = rememberImage(path, ImageLoader.PREVIEW_PX)
    val density = LocalDensity.current
    var box by remember { mutableStateOf(IntSize.Zero) }

    var scale by remember(path) { mutableFloatStateOf(1f) }
    var offset by remember(path) { mutableStateOf(Offset.Zero) }
    /** 画面当前角度：手势中每帧变，吸附动画期间也是它 */
    var rotation by remember(path) { mutableFloatStateOf(initialRotation.toFloat()) }
    /** 停稳的角度：决定"基准尺寸"用哪个角度算 */
    var settleAngle by remember(path) { mutableFloatStateOf(initialRotation.toFloat()) }

    var gesturing by remember(path) { mutableStateOf(false) }
    var rotating by remember(path) { mutableStateOf(false) }
    /** 放大状态下的基准比例：>0 时优先用它，拖抽屉不再改变照片大小 */
    var frozenK by remember(path) { mutableFloatStateOf(0f) }
    var zoomJob by remember(path) { mutableStateOf<Job?>(null) }

    var startRot by remember(path) { mutableFloatStateOf(0f) }
    var startScale by remember(path) { mutableFloatStateOf(1f) }
    var rotRaw by remember(path) { mutableFloatStateOf(0f) }
    var zoomRaw by remember(path) { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()

    val bw = bmp?.width ?: 0
    val bh = bmp?.height ?: 0
    // 吸附动画期间跟着**实时角度**算：尺寸随旋转连续收放，落定那一刻正好等于终值，
    // 所以"转正"和"重新撑满"是同一段动作，不会先转完再跳尺寸。
    val baseK = containRotated(
        bw, bh,
        if (rotating) rotation else settleAngle,
        box.width, box.height
    )
    val k = if (scale > 1.01f && frozenK > 0f) frozenK else baseK
    val contentW = bw * k * scale
    val contentH = bh * k * scale
    val wDp = with(density) { (bw * k).toDp() }
    val hDp = with(density) { (bh * k).toDp() }

    // 照片区尺寸 / 缩放变化后把平移夹回合法范围（照片的边最多贴住灯箱的边）
    LaunchedEffect(box, contentW, contentH, rotation) {
        offset = clampPan(offset, contentW, contentH, rotation, box)
    }

    // 上层改角度（保存 / 还原）时这里的预览跟着对齐；动画途中不插手，否则会截成"闪"
    LaunchedEffect(initialRotation) {
        if (!gesturing && !rotating && PhotoRotation.snap(rotation) != initialRotation) {
            rotation = initialRotation.toFloat()
            settleAngle = initialRotation.toFloat()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // 照片区多大既决定摆放，也决定尺寸计算，所以从这里量
            .onSizeChanged { box = it }
            // 手势必须在图形变换**之外**：pointerInput 收到的是它所在那一层的坐标系，
            // 挂在旋转层里面时右拖会变成"沿旋转后的轴"移动。
            .pointerInput(path) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2) {
                            if (!gesturing) {
                                // 手势开始：记住起点，之后全部用"相对量"，不累积漂移
                                gesturing = true
                                zoomJob?.cancel()
                                startRot = rotation
                                startScale = scale
                                rotRaw = 0f
                                zoomRaw = 1f
                                // 未放大时把基准冻在当前值：捏合过程中抽屉若被拖动也不抖
                                if (scale <= 1.01f) frozenK = baseK
                            }
                            val dz = event.calculateZoom()
                            if (dz.isFinite() && dz > 0f) {
                                zoomRaw = (zoomRaw * dz).coerceIn(0.1f, 10f)
                            }
                            // 缩放死区：两指落下的手距抖动 1~2% 不算"要缩放"
                            val effectiveZoom = when {
                                zoomRaw > 1f + ZOOM_DEAD_ZONE -> zoomRaw - ZOOM_DEAD_ZONE
                                zoomRaw < 1f - ZOOM_DEAD_ZONE -> zoomRaw + ZOOM_DEAD_ZONE
                                else -> 1f
                            }
                            val dr = event.calculateRotation()
                            if (dr.isFinite()) rotRaw += dr
                            // 旋转死区：两指不等距绕圈会带来几度抖动
                            val rotDelta = when {
                                kotlin.math.abs(rotRaw) <= ROT_DEAD_ZONE -> 0f
                                else -> rotRaw - kotlin.math.sign(rotRaw) * ROT_DEAD_ZONE
                            }
                            // 两个动作各有死区，可以同时生效：边转边张开就是边转边变大
                            if (rotDelta != 0f) rotation = startRot + rotDelta
                            if (effectiveZoom != 1f) {
                                scale = (startScale * effectiveZoom).coerceIn(1f, 6f)
                            }
                            if (scale > 1.01f) offset += event.calculatePan()
                            event.changes.forEach { it.consume() }
                            onZoomChanged(scale > 1.01f)
                        } else if (scale > 1.01f) {
                            offset += event.calculatePan()
                            event.changes.forEach { it.consume() }
                        }
                        offset = clampPan(
                            offset, bw * k * scale, bh * k * scale, rotation, box
                        )
                        if (scale <= 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    } while (event.changes.any { it.pressed })

                    // ---- 收手势 ----
                    // 吸附目标取"不归一化的最近直角"：359° 应该转到 360°（走 1°），
                    // 归一化成 0° 会倒着转一整圈。
                    val goal = nearestRightAngle(rotation)
                    val snapped = PhotoRotation.normalize(goal.toInt())
                    onRotationSettled(snapped)

                    // 纯旋转时两指间距必然有 5~15% 的假缩放，抹掉它，
                    // 否则 scale > 1.01 会把单指横滑吃掉（左右翻页失效）
                    if (isIncidentalZoom(startScale, scale, kotlin.math.abs(goal - startRot))) {
                        scale = startScale
                        offset = Offset.Zero
                        frozenK = 0f
                    }

                    if (scale > 1.01f) {
                        // 手动放大过：旋转**不改变显示大小**，冻住当前基准
                        frozenK = baseK
                    } else {
                        // 未放大：让尺寸随旋转角连续收放（k 由 rotation 推导）
                        frozenK = 0f
                        scale = 1f
                        offset = Offset.Zero
                    }

                    settleAngle = goal
                    gesturing = false
                    rotating = true
                    scope.launch {
                        animate(rotation, goal, animationSpec = settleSpring()) { v, _ -> rotation = v }
                        // 落定后再归一化，避免角度无限累加；360 与 0 视觉上完全一样
                        rotation = snapped.toFloat()
                        rotating = false
                    }
                    onZoomChanged(scale > 1.01f)
                }
            }
            // 双击：放大到 2.5 倍看细节，再双击还原
            .pointerInput(path) {
                detectTapGestures(
                    onDoubleTap = { pos ->
                        val zoomIn = scale <= 1.05f
                        zoomJob?.cancel()
                        val fromScale = scale
                        val fromOffset = offset
                        if (zoomIn) {
                            // 以双击点为锚：这一点在屏幕上保持不动
                            val kNow = k
                            frozenK = kNow
                            val after = bw * kNow * DOUBLE_TAP_ZOOM
                            val afterH = bh * kNow * DOUBLE_TAP_ZOOM
                            val f = 1f - DOUBLE_TAP_ZOOM / fromScale
                            val goal = clampPan(
                                Offset(
                                    (pos.x - box.width / 2f) * f,
                                    (pos.y - box.height / 2f) * f
                                ),
                                after, afterH, rotation, box
                            )
                            onZoomChanged(true)
                            zoomJob = scope.launch {
                                launch {
                                    animate(fromScale, DOUBLE_TAP_ZOOM, animationSpec = settleSpring()) { v, _ ->
                                        scale = v
                                    }
                                }
                                launch {
                                    animate(fromOffset.x, goal.x, animationSpec = settleSpring()) { v, _ ->
                                        offset = Offset(v, offset.y)
                                    }
                                }
                                animate(fromOffset.y, goal.y, animationSpec = settleSpring()) { v, _ ->
                                    offset = Offset(offset.x, v)
                                }
                            }
                        } else {
                            // 还原：缩回 1 倍并居中，结束后解除冻结，尺寸重新跟随灯箱
                            onZoomChanged(false)
                            zoomJob = scope.launch {
                                launch {
                                    animate(fromScale, 1f, animationSpec = settleSpring()) { v, _ ->
                                        scale = v
                                    }
                                }
                                launch {
                                    animate(fromOffset.x, 0f, animationSpec = settleSpring()) { v, _ ->
                                        offset = Offset(v, offset.y)
                                    }
                                }
                                animate(fromOffset.y, 0f, animationSpec = settleSpring()) { v, _ ->
                                    offset = Offset(offset.x, v)
                                }
                                scale = 1f
                                offset = Offset.Zero
                                frozenK = 0f
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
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
                // 布局尺寸已经严格等于位图比例，这里**只负责铺满**，不再二次缩放
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .size(wDp, hDp)
                    // 外层：缩放 + 平移（屏幕坐标）
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
                    // 内层：只负责旋转
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}

/** 参数区的小标题 */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = AppText.Body,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 2.dp)
    )
}

/** 纯文字链接（带水波纹），用于「诊断 / 删除 / 还原 / 保存方向 / 更多打开方式」 */
@Composable
private fun LinkText(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Text(
        text,
        fontSize = AppText.Body,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/**
 * 这张照片在某个角度下，"完整放进 w×h 的框"需要的比例系数。
 *
 * 也就是把**旋转后的包围盒**当作照片的真实尺寸去做 contain：
 * 0° 时它就是 `min(w/bw, h/bh)`；90° 时宽高互换。乘到位图尺寸上，
 * 得到的布局尺寸再转 90°，正好不多不少地填满框。
 *
 * 取 min 所以永远不会溢出灯箱 —— 这一点是"旋转后不许被抽屉/顶栏压住"的保证。
 */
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

/** 双击放大到的倍数 */
private const val DOUBLE_TAP_ZOOM = 2.5f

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
 * 视频预览：先放一张抽帧封面 + 播放按钮，点开才真正起 VideoView。
 *
 * 不自动播放有两个原因：一进详情页就出声很烦；左右滑过十几个视频会同时起解码器。
 */
@Composable
private fun VideoStage(path: String) {
    var playing by remember(path) { mutableStateOf(false) }
    val poster = rememberImage(path, ImageLoader.PREVIEW_PX)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (playing) {
            AndroidView(
                factory = { c ->
                    VideoView(c).apply {
                        setVideoPath(path)
                        setOnCompletionListener { playing = false }
                        // 点画面暂停 / 继续，不额外绘制控件
                        setOnClickListener { if (isPlaying) pause() else start() }
                        start()
                    }
                },
                // 离开组合（滑走 / 退出详情页）必须停掉，否则声音会在后台继续放
                onRelease = { it.stopPlayback() },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            if (poster != null) {
                Image(
                    bitmap = poster,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable { playing = true },
                contentAlignment = Alignment.Center
            ) {
                Text("▶", fontSize = AppText.Title, color = Color.White)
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
