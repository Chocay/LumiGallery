package com.alpher.phototime.ui.location

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.widget.Toast
import java.util.Locale
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.PointF
import android.graphics.RectF
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.alpher.phototime.location.GeoCoder
import com.alpher.phototime.location.GpsEvidence
import com.alpher.phototime.location.MapConfig
import com.alpher.phototime.location.MapCore
import com.alpher.phototime.location.MapLaunch
import com.alpher.phototime.location.TrailTrack
import com.alpher.phototime.media.ImageLoader
import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import com.alpher.phototime.ui.components.AppAlertDialog
import com.alpher.phototime.ui.components.AppButton
import com.alpher.phototime.ui.components.AppButtonStyle
import com.alpher.phototime.ui.components.AppDivider
import com.alpher.phototime.ui.components.AppTextLink
import com.alpher.phototime.ui.components.AppTopBar
import com.alpher.phototime.ui.components.AppTopBarIconButton
import com.alpher.phototime.ui.components.AppTopBarTextAction
import com.alpher.phototime.ui.theme.AppColor
import com.alpher.phototime.ui.theme.AppRadius
import com.alpher.phototime.ui.theme.AppSize
import com.alpher.phototime.ui.theme.AppText
import com.alpher.phototime.ui.theme.AppTnum
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.model.BitmapDescriptor
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.CameraPosition
import com.amap.api.maps.model.Circle
import com.amap.api.maps.model.CircleOptions
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.LatLngBounds
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import java.util.IdentityHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

import android.app.Activity
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
@Composable
internal fun BoxScope.MapStageMapOverlays(state: MapStageState) {
    val appColors = AppColor.colors
    with(state) {
                    // ---- Layer 1：极简扁平有向脉冲轨迹由 NativePulseTrackController 在 AMap GL 层 (zIndex 0.28..0.48) 绘制，确保在基础路网之上、地名标注 (zIndex 2) 之下 ----
                    // ---- Layer 2：360° 环绕卫星卡片 + 极细短柄 + 锚点圆点同层按 zIndex 统一绘制 ----
                    if (overlayReady && trail.none() && dots.isNullOrEmpty() && renderClusterNodes.isNotEmpty()) {
                        val anchorRadiusPx = with(density) { trackAnchorRadiusDpForZoom(overlayMapZoom).dp.toPx() }
                        val anchorRingPx = with(density) { 2.dp.toPx() }.coerceAtLeast(1.5f)
                        val stemWhiteWidthPx = with(density) { 4.dp.toPx() }
                        val stemThemeWidthPx = with(density) { 1.8.dp.toPx() }
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            @Suppress("UNUSED_VARIABLE")
                            val tickRead = overlayDrawTick
                            if (tickRead < 0L) return@ComposeCanvas
                            drawIntoCanvas { canvas ->
                                val native = canvas.nativeCanvas
                                clusterPaintCache.stemWhitePaint.strokeWidth = stemWhiteWidthPx
                                clusterPaintCache.stemThemePaint.strokeWidth = stemThemeWidthPx
                                for (i in renderClusterNodes.indices) {
                                    val n = renderClusterNodes[i]
                                    if (!n.hasScreen || n.curAlpha <= 0.01f) continue
                                    val alphaByte = (n.curAlpha * 255f).toInt().coerceIn(0, 255)
                                    val needsLayer = alphaByte < 254
                                    val cardCx = n.screenX + n.curOffsetX
                                    val cardCy = n.screenY + n.curOffsetY
                                    val cardLeft = cardCx - n.card.widthPx * 0.5f
                                    val cardTop = cardCy - n.card.cardHeightPx * 0.5f
                                    val cardRight = cardLeft + n.card.widthPx
                                    val cardBottom = cardTop + n.card.cardHeightPx
                                    val pad = anchorRadiusPx + anchorRingPx + stemWhiteWidthPx + 4f
                                    val layerSave = if (needsLayer) {
                                        clusterPaintCache.tempLayerRect.set(
                                            minOf(cardLeft, n.screenX) - pad,
                                            minOf(cardTop, n.screenY) - pad,
                                            maxOf(cardRight, n.screenX) + pad,
                                            maxOf(cardBottom, n.screenY) + pad
                                        )
                                        @Suppress("DEPRECATION")
                                        native.saveLayerAlpha(clusterPaintCache.tempLayerRect, alphaByte)
                                    } else {
                                        native.save()
                                    }
                                    if (n.curScale != 1f) {
                                        native.scale(n.curScale, n.curScale, n.screenX, n.screenY)
                                    }
                                    // 仅当需要避障（存在相对基准位偏移或处于避障/收回过渡过程）时才绘制连接短柄与底部锚点圆点；无碰撞直落时（锚点在时间胶囊正下方）隐藏锚点与连线
                                    val restOy = -n.card.cardHeightPx * 0.5f
                                    val distFromRestPx = kotlin.math.hypot(
                                        n.curOffsetX.toDouble(),
                                        (n.curOffsetY - restOy).toDouble()
                                    ).toFloat()
                                    val stemThresholdPx = 3f
                                    if (n.showAnchorDot && (n.needsAvoidance || distFromRestPx > stemThresholdPx)) {
                                        val stemAlphaFactor = (distFromRestPx / (stemWhiteWidthPx * 4f)).coerceIn(0f, 1f)
                                        if (stemAlphaFactor > 0.02f) {
                                            clusterPaintCache.stemWhitePaint.alpha = (235f * stemAlphaFactor).toInt().coerceIn(0, 235)
                                            native.drawLine(
                                                n.screenX,
                                                n.screenY,
                                                cardCx,
                                                cardCy,
                                                clusterPaintCache.stemWhitePaint
                                            )
                                            clusterPaintCache.stemThemePaint.color =
                                                (n.anchorArgb and 0x00FFFFFF) or (((217f * stemAlphaFactor).toInt().coerceIn(0, 217)) shl 24)
                                            native.drawLine(
                                                n.screenX,
                                                n.screenY,
                                                cardCx,
                                                cardCy,
                                                clusterPaintCache.stemThemePaint
                                            )
                                            val rDot = anchorRadiusPx
                                            val rOuter = rDot + anchorRingPx
                                            clusterPaintCache.circlePaint.color = android.graphics.Color.WHITE
                                            clusterPaintCache.circlePaint.alpha = (255f * stemAlphaFactor).toInt().coerceIn(0, 255)
                                            native.drawCircle(n.screenX, n.screenY, rOuter, clusterPaintCache.circlePaint)
                                            clusterPaintCache.circlePaint.color = n.anchorArgb
                                            clusterPaintCache.circlePaint.alpha = (255f * stemAlphaFactor).toInt().coerceIn(0, 255)
                                            native.drawCircle(n.screenX, n.screenY, rDot, clusterPaintCache.circlePaint)
                                        }
                                    }
                                    // 3. 悬浮卡片本体（48dp 缩略图 + 2dp 白描边 + 骑跨时间胶囊）
                                    native.drawBitmap(
                                        n.card.bitmap,
                                        cardLeft,
                                        cardTop,
                                        clusterPaintCache.bitmapPaint
                                    )
                                    native.restoreToCount(layerSave)
                                }
                            }
                        }
                    }
                    // ---- Layer 3 & Layer 4：拍摄位置直接展示目标照片缩略图卡片 + 底部坐标锚点；选点/核对模式仍显示可拖动定位针与气泡 ----
                    val activePinPt = pinScreenPt
                    val showTargetPhotoCard = pin != null && picking == null && evidence == null &&
                        !pickingMode && trail.none() && dots.isNullOrEmpty()
                    if (overlayReady && activePinPt != null) {
                        if (showTargetPhotoCard) {
                            val targetBmp = pin?.path?.let { thumbs[it] }
                            val photoPinSizeDp = 54.dp
                            val photoPinPx = with(density) { photoPinSizeDp.roundToPx() }
                            val card = remember(pin?.path, targetBmp, photoPinPx) {
                                photoCardRenderBitmap(
                                    src = targetBmp,
                                    sizePx = photoPinPx,
                                    ring = 0xFF2F6BFF.toInt(),
                                    badge = 0,
                                    timeText = "",
                                    isPrimary = true,
                                    anchorBelowCard = false
                                )
                            }
                            val cardImage = remember(card.bitmap) {
                                runCatching { card.bitmap.asImageBitmap() }.getOrNull()
                            }
                            val anchorLiftPx = with(density) { 8.dp.roundToPx() }
                            val dotSizeDp = 12.dp
                            val dotHalfPx = with(density) { (dotSizeDp / 2).roundToPx() }
                            // 1) 精确落在地理坐标上的双层锚点圆点（白边 + 主题蓝芯）
                            ComposeCanvas(
                                modifier = Modifier
                                    .offset {
                                        androidx.compose.ui.unit.IntOffset(
                                            kotlin.math.round(activePinPt.x).toInt() - dotHalfPx,
                                            kotlin.math.round(activePinPt.y).toInt() - dotHalfPx
                                        )
                                    }
                                    .size(dotSizeDp)
                            ) {
                                val rOuter = size.minDimension * 0.48f
                                val rInner = size.minDimension * 0.30f
                                drawCircle(
                                    color = ComposeColor(0x330F172A),
                                    radius = rOuter + 1.dp.toPx(),
                                    center = Offset(center.x, center.y + 0.8.dp.toPx())
                                )
                                drawCircle(color = ComposeColor.White, radius = rOuter)
                                drawCircle(color = ComposeColor(0xFF2F6BFF), radius = rInner)
                            }
                            // 2) 紧贴锚点正上方的目标照片缩略图卡片（白边 + 蓝色内环 + 柔和投影）
                            if (cardImage != null) {
                                val cardCorner = 10.dp
                                Image(
                                    bitmap = cardImage,
                                    contentDescription = pin?.label ?: "拍摄照片",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .offset {
                                            androidx.compose.ui.unit.IntOffset(
                                                kotlin.math.round(activePinPt.x - card.widthPx * 0.5f).toInt(),
                                                kotlin.math.round(activePinPt.y - card.cardHeightPx - anchorLiftPx).toInt()
                                            )
                                        }
                                        .size(
                                            width = with(density) { card.widthPx.toDp() },
                                            height = with(density) { card.cardHeightPx.toDp() }
                                        )
                                        .shadow(
                                            elevation = 8.dp,
                                            shape = RoundedCornerShape(cardCorner),
                                            clip = false,
                                            ambientColor = ComposeColor(0x330F172A),
                                            spotColor = ComposeColor(0x400F172A)
                                        )
                                )
                            }
                        } else {
                            MapTeardropPin(
                                isDragging = isPinDragging,
                                modifier = Modifier.offset {
                                    androidx.compose.ui.unit.IntOffset(
                                        kotlin.math.round(activePinPt.x).toInt(),
                                        kotlin.math.round(activePinPt.y).toInt()
                                    )
                                }
                            )
                        }
                    }
                    if (overlayReady && activePinPt != null && !showTargetPhotoCard && pinBubbleOpen && pinBubbleTitle.isNotEmpty()) {
                        var bubbleW by remember { mutableStateOf(0) }
                        var bubbleH by remember { mutableStateOf(0) }
                        val gapPx = with(density) { 4.dp.roundToPx() }
                        val pinTopOffsetPx = with(density) { 48.dp.roundToPx() }
                        val accentColor = when {
                            pinBubbleTitle == "手动位置" -> ComposeColor(0xFF2F6BFF)
                            evidence?.inferred?.low == true -> appColors.badgeWarnFg
                            else -> appColors.primary
                        }
                        val cardBg = appColors.surfaceCard
                        val borderColor = appColors.line
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .onSizeChanged {
                                    bubbleW = it.width
                                    bubbleH = it.height
                                }
                                .offset {
                                    androidx.compose.ui.unit.IntOffset(
                                        (activePinPt.x.toInt() - bubbleW / 2),
                                        (activePinPt.y.toInt() - pinTopOffsetPx - gapPx - bubbleH)
                                    )
                                }
                                .clickable { pinBubbleOpen = false }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardBg,
                                border = BorderStroke(0.5.dp, borderColor),
                                shadowElevation = 3.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(accentColor)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = pinBubbleTitle,
                                            fontSize = AppText.Secondary,
                                            lineHeight = AppText.SecondaryLine,
                                            fontWeight = FontWeight.Medium,
                                            color = appColors.text1,
                                            maxLines = 1
                                        )
                                    }
                                    if (pinBubbleSnippet.isNotEmpty()) {
                                        Text(
                                            text = pinBubbleSnippet,
                                            style = AppTnum.secondary,
                                            color = appColors.text3,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            ComposeCanvas(
                                modifier = Modifier
                                    .offset(y = (-0.8).dp)
                                    .size(width = 12.dp, height = 6.dp)
                            ) {
                                val fillPath = ComposePath().apply {
                                    moveTo(0f, 0f)
                                    lineTo(size.width, 0f)
                                    lineTo(size.width * 0.5f, size.height)
                                    close()
                                }
                                drawPath(path = fillPath, color = cardBg)
                                val edgePath = ComposePath().apply {
                                    moveTo(0.4f, 0f)
                                    lineTo(size.width * 0.5f, size.height)
                                    lineTo(size.width - 0.4f, 0f)
                                }
                                drawPath(
                                    path = edgePath,
                                    color = borderColor,
                                    style = Stroke(
                                        width = 0.6.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        }
                    }
                    // ---- 淡入遮罩 ----
                    // 盖一层极短的底色过渡罩，等首帧落地即快速淡掉。
                    if (covered) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                // alpha 在绘制期读，淡出过程不重组这一页
                                .graphicsLayer { alpha = coverAlpha.value }
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }
                    if (suspectKey && !hintHidden) {
                        KeyMismatchHint(
                            onHide = { hintHidden = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                        )
                    }
    }
}

@Composable
internal fun MapStageState.MapStageBottomBar() {
    val appColors = AppColor.colors
    val pin = this.pin
    val dots = this.dots
    val evidence = this.evidence
    val picking = this.picking
    val nearbyMaxTotal = this.nearbyMaxTotal
    val onNearbyMaxChange = this.onNearbyMaxChange
    val trailDateRangeText = this.trailDateRangeText
    val onTimeRange = this.onTimeRange
    val pickPoint = this.picked
    // 贴底通栏：地图下方独立控制面板（#F4F5F7 / #0F1115 + 0.5dp 顶部分割线），不遮挡地图视野
    if (!trail.none()) {
        Surface(
            color = appColors.surfaceChrome,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                AppDivider()
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                trail?.let { "${it.photos.size} 张照片，其中 ${it.stops.size} 处位置" } ?: "",
                                style = AppTnum.primary,
                                fontWeight = FontWeight.Medium,
                                color = appColors.text1,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                trailDateRangeText ?: trail?.dateRangeText ?: "",
                                style = AppTnum.secondary,
                                color = appColors.text3,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        if (onTimeRange != null) {
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(AppRadius.icon))
                                    .background(appColors.surfaceCard)
                                    .border(0.5.dp, appColors.line, RoundedCornerShape(AppRadius.icon))
                                    .clickable(onClick = onTimeRange)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "时间范围",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    fontWeight = FontWeight.Medium,
                                    color = appColors.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    } else if (pickingMode) {
        Surface(
            color = appColors.surfaceChrome,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                AppDivider()
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = AppSize.cardPadH, vertical = AppSize.cardPadV)
                ) {
                    Text(
                        if (pickPoint == null) "点击地图选择此照片的拍摄位置"
                        else Geo.formatHemi(pickPoint),
                        style = AppTnum.secondary,
                        color = appColors.text2
                    )
                    Spacer(Modifier.height(10.dp))
                    AppButton(
                        text = "用这个位置",
                        onClick = { pickPoint?.let { onPick?.invoke(it) } },
                        enabled = pickPoint != null,
                        fillWidth = true
                    )
                }
            }
        }
    } else if (!dots.isNullOrEmpty()) {
        Surface(
            color = appColors.surfaceChrome,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                AppDivider()
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                ) {
                    Text(
                        "${dots.size} 处落点 · 覆盖 ${dots.sumOf { it.count }} 张",
                        style = AppTnum.primary,
                        fontWeight = FontWeight.Medium,
                        color = appColors.text1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "仅展示推算出的落点，点击标记可查看对应时段。",
                        fontSize = AppText.Secondary,
                        lineHeight = AppText.SecondaryLine,
                        color = appColors.text3
                    )
                }
            }
        }
    } else if (picking != null || (evidence != null && !evidence.isEmpty)) {
        val ev = evidence ?: emptyEvidence(picking?.name)
        val modifyMode = picking?.isModify == true
        Surface(
            color = appColors.surfaceChrome,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                AppDivider()
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                ) {
                    val thumbKey = picking?.photoPath ?: ev.targetKey
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        thumbs[thumbKey]?.let { bmp ->
                            val img = runCatching { bmp.asImageBitmap() }.getOrNull()
                            if (img != null) {
                                Image(
                                    bitmap = img,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(AppRadius.icon))
                                        .clickable {
                                            onOpenPhoto?.invoke(thumbKey)
                                        }
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                        }
                        val mainTime = picking?.timeText?.takeIf { it.isNotEmpty() } ?: ev.timeText
                        Column(Modifier.weight(1f)) {
                            Text(
                                mainTime,
                                fontSize = AppText.Primary,
                                lineHeight = AppText.PrimaryLine,
                                fontWeight = FontWeight.Medium,
                                style = AppTnum.style,
                                color = appColors.text1,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            if (modifyMode) {
                                val coord = picking?.current ?: picking?.auto
                                Text(
                                    coord?.let { Geo.formatHemi(it) } ?: "点击地图或拖动定位针选点",
                                    style = AppTnum.secondary,
                                    color = appColors.text2,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    if (ev.contextRefs.isNotEmpty()) {
                                        "核心参考 ${ev.refCount} 张 · 外围 ${contextRefClusters.size} 个位置"
                                    } else {
                                        "参考照片 ${ev.refCount} 张"
                                    },
                                    style = AppTnum.secondary,
                                    color = appColors.text2,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (!modifyMode && nearbyMaxTotal != null && onNearbyMaxChange != null) {
                            Spacer(Modifier.width(10.dp))
                            NearbyLimitStepper(
                                value = nearbyMaxTotal,
                                onChange = onNearbyMaxChange
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    if (modifyMode) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                when {
                                    !showNearby -> "点击显示周边可显示邻近位置照片"
                                    pinNearbyClusters.isEmpty() -> "拍摄时间前后暂无邻近位置"
                                    else -> "拍摄时间前后邻近 ${pinNearbyClusters.size} 个位置"
                                },
                                style = AppTnum.secondary,
                                color = appColors.text3,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (nearbyMaxTotal != null && onNearbyMaxChange != null) {
                                Spacer(Modifier.width(8.dp))
                                NearbyLimitStepper(
                                    value = nearbyMaxTotal,
                                    onChange = onNearbyMaxChange,
                                    enabled = showNearby
                                )
                            }
                        }
                    } else {
                        Text(
                            ev.reason,
                            style = AppTnum.secondary,
                            color = appColors.text3
                        )
                        if (ev.refTruncated) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "只显示前 ${ev.refs.size} 张",
                                style = AppTnum.secondary,
                                color = appColors.text3
                            )
                        }
                    }
                    if (picking != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AppButton(
                                text = "重置",
                                onClick = picking.onReset,
                                style = AppButtonStyle.Secondary,
                                modifier = Modifier.weight(1f)
                            )
                            AppButton(
                                text = "确认",
                                onClick = picking.onConfirm,
                                enabled = picking.current != null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    } else {
        pin?.let { p ->
            var pendingExternalPin by remember(p.wgs, p.label) { mutableStateOf<MapPin?>(null) }
            val haptic = LocalHapticFeedback.current
            // 拍摄位置贴底栏：地图上已直接展示目标照片缩略图，底栏不再重复放缩略图，保持两段精简布局；长按复制经纬度
            @OptIn(ExperimentalFoundationApi::class)
            Surface(
                color = appColors.surfaceChrome,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = {
                            val coordText = String.format(Locale.US, "%.6f, %.6f", p.wgs.lat, p.wgs.lon)
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("经纬度", coordText))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Toast.makeText(ctx, "已复制经纬度：$coordText", Toast.LENGTH_SHORT).show()
                        }
                    )
            ) {
                Column {
                    AppDivider()
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = AppSize.cardPadH, vertical = 10.dp)
                    ) {
                        val landmarkPlace = GeoCoder.formatLandmarkOnly(pinPlaceName)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    p.subtitle?.takeIf { it.isNotBlank() } ?: landmarkPlace ?: p.label,
                                    fontSize = AppText.Primary,
                                    lineHeight = AppText.PrimaryLine,
                                    fontWeight = FontWeight.Medium,
                                    style = AppTnum.style,
                                    color = appColors.text1,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    Geo.formatHemi(p.wgs),
                                    style = AppTnum.secondary,
                                    color = appColors.text2,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(appColors.primary.copy(alpha = if (appColors.isDark) 0.18f else 0.11f))
                                    .clickable { pendingExternalPin = p }
                                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "外部地图",
                                    fontSize = AppText.Secondary,
                                    lineHeight = AppText.SecondaryLine,
                                    fontWeight = FontWeight.Medium,
                                    color = appColors.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = appColors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (nearbyMaxTotal != null && onNearbyMaxChange != null) {
                            Spacer(Modifier.height(8.dp))
                            AppDivider(color = appColors.line.copy(alpha = 0.6f))
                            Spacer(Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    when {
                                        !showNearby -> "点击顶部「显示周边」查看前后照片"
                                        pinNearbyClusters.isEmpty() -> "拍摄时间前后暂无邻近定位照片"
                                        else -> "拍摄时间前后邻近 ${pinNearbyClusters.size} 处位置"
                                    },
                                    style = AppTnum.secondary,
                                    color = appColors.text3,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                NearbyLimitStepper(
                                    value = nearbyMaxTotal,
                                    onChange = onNearbyMaxChange,
                                    enabled = showNearby
                                )
                            }
                        }
                    }
                }
            }
            pendingExternalPin?.let { targetPin ->
                val target = remember(targetPin) { resolveExternalMapTarget(ctx, targetPin) }
                val targetName = if (target.label == "浏览器打开") "系统浏览器" else target.label
                val placeLabel = GeoCoder.formatLandmarkOnly(pinPlaceName)
                    ?: targetPin.subtitle?.takeIf { it.isNotBlank() }
                    ?: targetPin.label
                AppAlertDialog(
                    onDismissRequest = { pendingExternalPin = null },
                    title = { Text("打开外部地图") },
                    text = {
                        Text(
                            "将跳转到「$targetName」查看位置，是否继续？",
                            fontSize = AppText.Secondary,
                            lineHeight = AppText.SecondaryLine,
                            color = appColors.text2
                        )
                    },
                    confirmButton = {
                        AppButton(
                            text = "继续打开",
                            onClick = {
                                pendingExternalPin = null
                                MapLaunch.open(ctx, target)
                            },
                            style = AppButtonStyle.Primary,
                            fillWidth = true
                        )
                    },
                    dismissButton = {
                        AppButton(
                            text = "取消",
                            onClick = { pendingExternalPin = null },
                            style = AppButtonStyle.Secondary,
                            fillWidth = true
                        )
                    }
                )
            }
        }
    }
}
