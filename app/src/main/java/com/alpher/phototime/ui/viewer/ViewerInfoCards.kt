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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 抽屉里的卡片
//
// 一套观感：页面背景（background）+ 卡片（surface）往上一档，
// 圆角 14dp、间距 10dp，横向内边距 14dp。所有文字只用 AppText 五档，不写裸 sp。
// ---------------------------------------------------------------------------

/** 一张信息卡：白底圆角容器。间距由调用方的 Modifier 给，不在这里写死 */
@Composable
internal fun InfoCard(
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
internal data class GaugeCell(
    val label: String,
    val prefix: String = "",
    val value: String,
    val suffix: String = ""
)

/** 35mm 等效焦距这一行的名字，两处都要用，别写两遍字符串 */
internal const val EQUIV_FOCAL = "等效焦距"

/** 仪表卡里显示哪一个焦距：有等效焦距就用它，否则用实际焦距 */
internal fun gaugeFocalKey(p: ShootingParams): String? = when {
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
internal fun gaugeCells(p: ShootingParams): List<GaugeCell> {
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

/** 光圈 / 快门 / 感光度 / 焦距 —— 底部悬浮液态玻璃胶囊及抽屉首卡共用 */
@Composable
internal fun GaugeCard(
    params: ShootingParams,
    modifier: Modifier = Modifier,
    cardBgAlpha: Float = 1f,
    verticalPad: androidx.compose.ui.unit.Dp = 12.dp
) {
    val colors = AppColor.colors
    val cells = gaugeCells(params)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SHEET_CARD_CORNER))
            .background(colors.surfaceCard.copy(alpha = cardBgAlpha.coerceIn(0f, 1f)))
            .padding(horizontal = 6.dp, vertical = verticalPad),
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
internal fun TimeCard(
    item: PhotoItem,
    onEditShot: () -> Unit,
    onEditModify: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SHEET_GAP)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(SHEET_GAP)
    ) {
        TimeTile("拍摄时间", item.exifTime, Modifier.weight(1f).fillMaxHeight(), onEditShot)
        TimeTile("修改时间", item.mediaModify, Modifier.weight(1f).fillMaxHeight(), onEditModify)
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
internal fun TimeTile(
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
            Column(
                modifier = Modifier.width(IntrinsicSize.Max),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    old.format(TIME_CARD_DATE_FMT),
                    fontSize = AppText.Primary,
                    lineHeight = AppText.PrimaryLine,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.2).sp,
                    style = AppTnum.style,
                    color = colors.text1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chineseWeekday(old.dayOfWeek),
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        fontWeight = FontWeight.Normal,
                        color = colors.text2,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontSize = AppText.Secondary,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = (-0.2).sp,
                                    color = colors.text2
                                )
                            ) {
                                append(old.format(CLOCK_FMT))
                            }
                            withStyle(
                                SpanStyle(
                                    fontSize = AppText.Micro,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = (-0.2).sp,
                                    color = colors.text3
                                )
                            ) {
                                append(old.format(CLOCK_SEC_FMT))
                            }
                        },
                        lineHeight = AppText.SecondaryLine,
                        style = AppTnum.style,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** 位置：一行地名（点开地图，已有位置且为照片时支持长按修改位置），下面一行经纬度 / 海拔 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LocationCard(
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
            val placeParts = if (known && !place.first) GeoCoder.splitAreaAndDetail(place.second) else null
            val hasTwoLines = placeParts?.second != null
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_badge_gps),
                    contentDescription = null,
                    tint = if (known) colors.primary else colors.text4,
                    modifier = Modifier.size(if (hasTwoLines) 22.dp else 20.dp)
                )
                Spacer(Modifier.width(if (hasTwoLines) 10.dp else 8.dp))
                if (placeParts != null) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = placeParts.first,
                            fontSize = AppText.Primary,
                            lineHeight = AppText.PrimaryLine,
                            fontWeight = FontWeight.Medium,
                            color = colors.text1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        placeParts.second?.let { detail ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = detail,
                                fontSize = AppText.Secondary,
                                lineHeight = AppText.SecondaryLine,
                                fontWeight = FontWeight.Normal,
                                color = colors.text2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (!known) "无位置信息"
                        else if (place.first) "查询中…"
                        else "未知地点",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Medium,
                        color = if (known) colors.text1 else colors.text3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (!known) {
                    Text(
                        text = if (item.isVideo) "视频不支持添加" else "添加位置",
                        fontSize = AppText.Primary,
                        lineHeight = AppText.PrimaryLine,
                        fontWeight = FontWeight.Normal,
                        color = if (item.isVideo) colors.text4 else colors.primary
                    )
                }
                if (known || !item.isVideo) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(start = 4.dp)
                            .size(15.dp)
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
internal fun CommentCard(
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
                    fontWeight = FontWeight.Normal,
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
                            style = AppTnum.secondary,
                            color = colors.text3,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "删除",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            fontWeight = FontWeight.Normal,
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
internal fun CommentOutlineIcon(tint: Color, modifier: Modifier = Modifier.size(16.dp)) {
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
internal fun CommentEditorDialog(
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
internal fun ParamCell(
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
internal fun OverflowTooltipCell(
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
internal fun CellContent(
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
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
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
internal fun GeoCell(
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
                fontSize = AppText.Micro,
                lineHeight = AppText.MicroLine,
                style = if (isCoord) AppTnum.micro.copy(letterSpacing = (-0.2).sp) else AppTnum.micro,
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
internal fun GridCard(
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
internal fun ParamGrid(rows: List<Pair<String, String>>) {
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

internal const val PRIMARY_STORAGE_PREFIX = "/storage/emulated/0"

/** 详情页展示存储路径时隐藏固定的主存储前缀 `/storage/emulated/0` 并去掉开头的 `/` */
internal fun displayStoragePath(path: String): String = when {
    path == PRIMARY_STORAGE_PREFIX -> ""
    path.startsWith("$PRIMARY_STORAGE_PREFIX/") ->
        path.removePrefix("$PRIMARY_STORAGE_PREFIX/").trimStart('/')
    else -> path.trimStart('/')
}

/** 文件信息：格式/大小/分辨率/色彩空间 + 存储路径（13sp Monospace + 右侧 34dp 复制按钮） */
@Composable
internal fun FileCard(item: PhotoItem, onCopyPath: () -> Unit) {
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
                        style = AppTnum.micro,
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
internal fun paramGridRows(p: ShootingParams): List<Pair<String, String>> {
    val gaugeKeys = mutableSetOf("光圈", "快门", "感光度")
    gaugeFocalKey(p)?.let { gaugeKeys.add(it) }
    return p.groups()
        .firstOrNull { it.title == ShootingParams.GROUP_PARAMS }?.rows
        .orEmpty()
        .filterNot { it.first in gaugeKeys }
}

internal val DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd")
internal val TIME_CARD_DATE_FMT = DateTimeFormatter.ofPattern("yyyy年MM月dd日")
internal val CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm")
internal val CLOCK_SEC_FMT = DateTimeFormatter.ofPattern(".ss")

internal fun chineseWeekday(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "星期一"
    DayOfWeek.TUESDAY -> "星期二"
    DayOfWeek.WEDNESDAY -> "星期三"
    DayOfWeek.THURSDAY -> "星期四"
    DayOfWeek.FRIDAY -> "星期五"
    DayOfWeek.SATURDAY -> "星期六"
    DayOfWeek.SUNDAY -> "星期日"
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
