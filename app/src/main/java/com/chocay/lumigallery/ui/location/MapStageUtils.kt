package com.chocay.lumigallery.ui.location

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.chocay.lumigallery.location.GeoCoder
import com.chocay.lumigallery.location.GpsEvidence
import com.chocay.lumigallery.location.MapConfig
import com.chocay.lumigallery.location.MapCore
import com.chocay.lumigallery.location.MapLaunch
import com.chocay.lumigallery.location.TrailTrack
import com.chocay.lumigallery.media.ImageLoader
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import com.chocay.lumigallery.ui.components.AppAlertDialog
import com.chocay.lumigallery.ui.components.AppButton
import com.chocay.lumigallery.ui.components.AppButtonStyle
import com.chocay.lumigallery.ui.components.AppDivider
import com.chocay.lumigallery.ui.components.AppTextLink
import com.chocay.lumigallery.ui.components.AppTopBar
import com.chocay.lumigallery.ui.components.AppTopBarIconButton
import com.chocay.lumigallery.ui.components.AppTopBarTextAction
import com.chocay.lumigallery.ui.theme.AppColor
import com.chocay.lumigallery.ui.theme.AppRadius
import com.chocay.lumigallery.ui.theme.AppSize
import com.chocay.lumigallery.ui.theme.AppText
import com.chocay.lumigallery.ui.theme.AppTnum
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

@Composable
internal fun CrashPane(
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val colors = AppColor.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text(
            "内置地图上次没有正常打开",
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "为避免反复闪退，本次未自动加载地图。",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("仍然加载", onClick = onRetry, modifier = Modifier.weight(1f))
            AppButton("先不用", onClick = onClose, style = AppButtonStyle.Secondary, modifier = Modifier.weight(1f))
        }
    }
}

/** 一次性地说明「内置地图会联网」，同意后才创建 MapView */
@Composable
internal fun ConsentDialog(onAgree: () -> Unit, onCancel: () -> Unit) {
    AppAlertDialog(
        onDismissRequest = onCancel,
        title = { Text("内置地图需要联网") },
        text = {
            Text("地图由高德提供。加载时需要联网，并向高德服务器请求当前视野的地图数据。")
        },
        confirmButton = {
            AppButton("同意并打开", onClick = onAgree, fillWidth = true)
        },
        dismissButton = {
            AppButton("取消", onClick = onCancel, style = AppButtonStyle.Secondary, fillWidth = true)
        }
    )
}

@Composable
internal fun KeyHelp() {
    val colors = AppColor.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(22.dp)
    ) {
        Text(
            "内置地图暂不可用",
            fontSize = AppText.Primary,
            lineHeight = AppText.PrimaryLine,
            fontWeight = FontWeight.Medium,
            color = colors.text1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "地图服务未配置，请更新到最新版本后再试。",
            fontSize = AppText.Secondary,
            lineHeight = AppText.SecondaryLine,
            color = colors.text3
        )
    }
}

@Composable
internal fun KeyMismatchHint(
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppColor.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadius.toast),
        color = colors.surfaceCard,
        border = BorderStroke(0.5.dp, colors.line),
        tonalElevation = 0.dp,
        shadowElevation = 6.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                "地图加载失败",
                fontSize = AppText.Primary,
                lineHeight = AppText.PrimaryLine,
                fontWeight = FontWeight.Medium,
                color = colors.text1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "地图服务暂时不可用，可能是网络问题。可稍后重试，或先关闭地图。",
                fontSize = AppText.Secondary,
                lineHeight = AppText.SecondaryLine,
                color = colors.text3
            )
            Spacer(Modifier.height(6.dp))
            AppTextLink("知道了", onClick = onHide)
        }
    }
}

internal const val TAG = "MapStage"

internal const val LEGACY_KEY_INFLIGHT = "map_inflight"

/** 仅在创建与首次初始化阶段保持为 true，若发生原生崩溃则下次降级保护 */
internal const val KEY_INFLIGHT = "map_create_inflight"

/** 上一次死在哪一步。原生崩溃带不出堆栈，这个进度就是唯一线索（只写日志/诊断，不上界面） */
internal const val KEY_STEP = "map_step"
internal const val KEY_SHOW_NEARBY = "show_nearby"
internal const val KEY_SATELLITE = "map_satellite"

internal data class CardRenderBitmap(
    val bitmap: Bitmap,
    val widthPx: Float,
    val cardHeightPx: Float,
    val thumbSizePx: Float,
    val stemGapPx: Float,
    val thumbHitAnchorY: Float,
    val thumbCenterOffsetYFromCardCenterPx: Float
)

internal class ClusterRenderNode(
    val sig: String,
    val key: String,
    val memberKeys: Set<String>,
    val zIndex: Float,
    var fromPos: LatLng,
    var toPos: LatLng,
    var curPos: LatLng,
    val card: CardRenderBitmap,
    val showAnchorDot: Boolean,
    val anchorArgb: Int,
    val stemGapPx: Float,
    val thumbSizePx: Float = card.thumbSizePx,
    val startAlpha: Float,
    var curAlpha: Float,
    val startScale: Float,
    var curScale: Float,
    var fadingOut: Boolean,
    var screenX: Float = 0f,
    var screenY: Float = 0f,
    var hasScreen: Boolean = false,
    var orbitInitialized: Boolean = false,
    var needsAvoidance: Boolean = false,
    var startOffsetX: Float = 0f,
    var startOffsetY: Float = 0f,
    var curOffsetX: Float = 0f,
    var curOffsetY: Float = 0f,
    var targetOffsetX: Float = 0f,
    var targetOffsetY: Float = 0f,
    var velX: Float = 0f,
    var velY: Float = 0f,
    var animStartNs: Long = 0L
)

internal data class TrackAnchorBinding(
    val node: ClusterRenderNode?,
    val fallbackPos: LatLng
)

internal class ClusterCanvasPaintCache {
    val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val stemWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0xEBFFFFFF.toInt()
    }
    val stemThemePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val tempLayerRect = RectF()
}

internal data class ClusterMarkerEntry(
    val marker: Marker,
    val sig: String,
    val pos: LatLng,
    val memberKeys: Set<String>
)

internal class DesiredClusterMarker(
    val sig: String,
    val pos: LatLng,
    val firstKey: String,
    val memberKeys: Set<String>,
    val zIndex: Float,
    val opts: MarkerOptions,
    val hitWidthPx: Float,
    val hitHeightPx: Float,
    val hitAnchorY: Float,
    val card: CardRenderBitmap,
    val showAnchorDot: Boolean,
    val anchorArgb: Int,
    val stemGapPx: Float,
    val isCoreRef: Boolean
)

internal data class MarkerHitEntry(
    val marker: Marker,
    val key: String,
    val position: LatLng,
    val zIndex: Float,
    val order: Int,
    val widthPx: Float,
    val heightPx: Float,
    val anchorY: Float
)

internal data class MarkerHitBox(
    val key: String,
    val screenX: Float,
    val screenY: Float,
    val zIndex: Float,
    val order: Int,
    val widthPx: Float,
    val heightPx: Float,
    val anchorY: Float
) {
    fun contains(tapX: Float, tapY: Float, slopPx: Float = 0f): Boolean {
        val halfW = widthPx * 0.5f + slopPx
        val top = screenY - heightPx * anchorY - slopPx
        val bottom = screenY + heightPx * (1f - anchorY) + slopPx
        return tapX >= screenX - halfW &&
            tapX <= screenX + halfW &&
            tapY >= top &&
            tapY <= bottom
    }
}

/**
 * 在重叠的地图缩略图标记中，按视觉层级（先比较 zIndex，再比较后绘制顺序 order）选出最上层的照片 key。
 */
internal fun pickTopmostMarkerKey(
    candidates: Iterable<MarkerHitBox>,
    tapX: Float,
    tapY: Float,
    allowSlop: Boolean = true
): String? {
    val strict = candidates
        .asSequence()
        .filter { it.contains(tapX, tapY) }
        .maxWithOrNull(compareBy<MarkerHitBox> { it.zIndex }.thenBy { it.order })
        ?.key
    if (strict != null || !allowSlop) return strict
    return candidates
        .asSequence()
        .filter { it.contains(tapX, tapY, slopPx = 18f) }
        .maxWithOrNull(compareBy<MarkerHitBox> { it.zIndex }.thenBy { it.order })
        ?.key
}

internal fun step(prefs: SharedPreferences, s: String) {
    prefs.edit().putString(KEY_STEP, s).apply()
}

/** 选点模式没有参照点时落在哪里：北京，至少不会落到海里 */
internal val DEFAULT_CENTER = GeoPoint(39.9042, 116.4074)

/** 包围盒对角线小于这个就不 fit：一个点或挤成一点时，SDK 会直接放到最大级别 */
internal const val MIN_FIT_SPAN_METERS = 300.0

/** 点位挤在一起时用的固定级别：差不多一两公里视野，能看清这是哪一片，又不会贴到路面 */
internal const val CLOSE_ZOOM = 15f

/**
 * 把镜头收到「这些都看得见」。
 *
 * 直接用 `newLatLngBounds` 有个坑：点太少、或者点跟点只差几米时（同一地点拍了几十张，
 * 合并后只剩一个参考针 + 一个落点），SDK 会把级别推到最大，屏幕上只剩一条街 ——
 * 这就是「有的照片一打开放大得非常大、看不全地图」。
 * 所以先量包围盒对角线：太近就固定一个街区级，正常才交给 SDK 去 fit。
 */
internal fun fitOrZoom(
    map: AMap,
    b: LatLngBounds.Builder,
    fallback: LatLng,
    padding: Int = 110,
    animate: Boolean = false
) {
    val bounds = runCatching { b.build() }.getOrNull()
    if (bounds == null) {
        val u = CameraUpdateFactory.newLatLngZoom(fallback, 12f)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
        return
    }
    val sw = bounds.southwest
    val ne = bounds.northeast
    val span = Geo.distanceMeters(
        GeoPoint(sw.latitude, sw.longitude),
        GeoPoint(ne.latitude, ne.longitude)
    )
    if (span < MIN_FIT_SPAN_METERS) {
        val center = LatLng(
            (sw.latitude + ne.latitude) / 2,
            (sw.longitude + ne.longitude) / 2
        )
        val u = CameraUpdateFactory.newLatLngZoom(center, CLOSE_ZOOM)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
        return
    }
    runCatching {
        val u = CameraUpdateFactory.newLatLngBounds(bounds, padding)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
    }.onFailure {
        val u = CameraUpdateFactory.newLatLngZoom(fallback, 11f)
        if (animate) map.animateCamera(u) else map.moveCamera(u)
    }
}

/** 「拍摄位置」与「修改位置」共用的邻近照片视野调度：首次打开 fit 周边或聚焦 16x，打开周边或步进加多时按需平滑扩帧 */
internal fun syncNearbyCameraForMap(
    map: AMap,
    boundsBuilder: LatLngBounds.Builder,
    target: LatLng,
    anchorWgs: GeoPoint,
    showNearby: Boolean,
    rawNearbyCount: Int,
    nearbyClusters: List<RefCluster>,
    restored: Boolean,
    camReady: BooleanArray,
    prevShowNearby: BooleanArray,
    prevRawCount: IntArray,
    preNearbyCamera: Array<com.amap.api.maps.model.CameraPosition?>? = null
) {
    val turnedOnNearby = showNearby && !prevShowNearby[0]
    val turnedOffNearby = !showNearby && prevShowNearby[0]
    val grewNearby = showNearby && rawNearbyCount > prevRawCount[0]
    prevShowNearby[0] = showNearby
    prevRawCount[0] = if (showNearby) rawNearbyCount else 0
    if (!restored && !camReady[0]) {
        camReady[0] = true
        if (showNearby && nearbyClusters.isNotEmpty()) {
            preNearbyCamera?.set(0, com.amap.api.maps.model.CameraPosition.fromLatLngZoom(target, 16f))
            fitOrZoom(map, boundsBuilder, target)
        } else {
            preNearbyCamera?.set(0, null)
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 16f))
        }
    } else if ((turnedOnNearby || grewNearby) && nearbyClusters.isNotEmpty()) {
        val visible = runCatching { map.projection?.visibleRegion?.latLngBounds }.getOrNull()
        val needsExpand = visible == null || nearbyClusters.any { cl ->
            if (Geo.distanceMeters(anchorWgs, cl.wgs) > 5_000.0) return@any false
            val gc = Geo.wgs84ToGcj02(cl.wgs)
            !visible.contains(LatLng(gc.lat, gc.lon))
        }
        if (needsExpand) {
            if (turnedOnNearby) {
                preNearbyCamera?.set(0, runCatching { map.cameraPosition }.getOrNull())
            }
            fitOrZoom(map, boundsBuilder, target, animate = true)
        } else if (turnedOnNearby) {
            preNearbyCamera?.set(0, null)
        }
    } else if (turnedOffNearby) {
        val saved = preNearbyCamera?.get(0)
        preNearbyCamera?.set(0, null)
        if (saved != null) {
            runCatching { map.animateCamera(CameraUpdateFactory.newCameraPosition(saved), 280, null) }
        }
    }
}

/**
 * 上一次在这一页停手时的镜头。
 *
 * 页面切走再回来时 MapStage 是一次全新的组合，`remember` 里的东西全没了。
 * 镜头这种「用户的姿势」必须放在组合之外 —— 否则每次从详情页返回都被 fit 回初始视野。
 * key 用「这一页在画什么」拼出来：还是同一张就复原，换了一张才重新 fit。
 */
internal object MapCameraMemo {
    var key: String? = null
    var center: LatLng? = null
    var zoom: Float = 0f

    fun clear() {
        key = null
        center = null
        zoom = 0f
    }
}

/** 从 Compose 拿到的 Context 通常是 ContextWrapper，得一层层剥到 Activity 才能挂 lifecycle */
internal fun Context.findActivity(): ComponentActivity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is ComponentActivity) return c
        c = c.baseContext
    }
    return null
}

/** 地图用的紧凑步进器：展示前后总共的邻近位置上限（前后各占一半，步长 2，范围 0..24） */
@Composable
internal fun NearbyLimitStepper(
    value: Int,
    onChange: (Int) -> Unit,
    enabled: Boolean = true
) {
    val colors = AppColor.colors
    val shape = RoundedCornerShape(7.dp)
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(if (enabled) colors.surfaceCard else colors.surfaceChrome)
            .border(0.5.dp, colors.line, shape)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val canDec = enabled && value > 0
        val canInc = enabled && value < 24
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 24.dp)
                .clip(RoundedCornerShape(5.dp))
                .clickable(enabled = canDec) { onChange((value - 2).coerceIn(0, 24)) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "−",
                fontSize = AppText.Primary,
                fontWeight = FontWeight.Medium,
                color = if (canDec) colors.text1 else colors.text4
            )
        }
        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                value.toString(),
                style = AppTnum.secondary,
                fontWeight = FontWeight.Medium,
                color = if (enabled) colors.text1 else colors.text4
            )
        }
        Box(
            modifier = Modifier
                .size(width = 28.dp, height = 24.dp)
                .clip(RoundedCornerShape(5.dp))
                .clickable(enabled = canInc) { onChange((value + 2).coerceIn(0, 24)) },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "+",
                fontSize = AppText.Primary,
                fontWeight = FontWeight.Medium,
                color = if (canInc) colors.text1 else colors.text4
            )
        }
    }
}

/** 解析外部地图默认目标：优先已安装的地图 App，均未安装时退回网页 */
internal fun resolveExternalMapTarget(ctx: Context, pin: MapPin): MapLaunch.Target {
    val targets = MapLaunch.targets(pin.label, pin.wgs)
    return targets.firstOrNull { MapLaunch.canOpen(ctx, it) } ?: targets.last()
}

/** 外部地图：优先用已经装了的那家，一家都没装才退回网页 */
internal fun openExternal(ctx: Context, pin: MapPin) {
    MapLaunch.open(ctx, resolveExternalMapTarget(ctx, pin))
}

// ------------------------------------------------------------------ 缩略图针

/** 核心与外围参考照片缩略图针均与底栏缩略图保持一致（48dp），以白边/浅灰边区分角色 */
internal const val MARKER_DP = 48
internal const val CONTEXT_MARKER_DP = 48
internal const val RED_PIN_W_DP = 28
internal const val RED_PIN_H_DP = 38
internal const val PIN_DRAG_2D_CLEARANCE_DP = 52f

/** 长按拖动定位针时，将二维地图上的落点屏幕 Y 坐标上移（减小），避开手指触点 */
internal fun shiftedDragScreenY(
    rawY: Float,
    isDragging: Boolean,
    dragOffsetYPx: Float
): Float = if (isDragging) rawY + dragOffsetYPx else rawY

/** 判断触摸点是否命中定位针的交互热区（以针尖 [pinX],[pinY] 为基准） */
internal fun isPointInPinHitBox(
    tapX: Float,
    tapY: Float,
    pinX: Float,
    pinY: Float,
    halfWidthPx: Float,
    heightAbovePx: Float,
    belowSlopPx: Float
): Boolean = tapX in (pinX - halfWidthPx)..(pinX + halfWidthPx) &&
    tapY in (pinY - heightAbovePx)..(pinY + belowSlopPx)

/** 缩略图解码目标长边（像素）。44dp 在 xxxhdpi 上约 176px，取 192 够用又不占内存 */
internal const val MARKER_THUMB_PX = 192

/** 足迹空判定：null 或者一张带坐标的照片都没有 */
internal fun TrailTrack.Track?.none(): Boolean = this == null || this.isEmpty

/** 位置选点核心参考照片金黄色边框（与 UI 琥珀提示色系一致）；外围参考与「显示/隐藏周边」共用浅灰双层边框与浅灰蓝锚点 */
internal val RING_CORE_REF = 0xFFFBBF24.toInt()
internal val RING_CONTEXT = 0xFFBFC6D2.toInt()
internal val RING_CONTEXT_ANCHOR = 0xFF8C96A5.toInt()

// ------------------------------------------------------------------ 地图足迹

/** 足迹停留点的边长（dp）。一条足迹可能几十处，太大就糊成一片 */
internal const val STOP_MARKER_DP = 28

/** 线段颜色（与 Minimalist 主题色对齐）：实线 = 连续路程（带白描边增强深/浅底图可读性），虚线 = 时间或距离过长断开 */
internal val LEG_SOLID = 0xDD2F6BFF.toInt()
internal val LEG_SOLID_HALO = 0xB8FFFFFF.toInt()
internal val LEG_BROKEN = 0xDE586372.toInt()

/** 停留点颜色（同步 Theme 状态色）：绿 = 起点、蓝 = 途经、红 = 终点 */
internal val STOP_START = 0xFF16794B.toInt()
internal val STOP_MID = 0xFF2F6BFF.toInt()
internal val STOP_END = 0xFFC42B2B.toInt()

/**
 * 足迹的停留点：一个圆点 + 白边，同一处有几张就把数字写在里面。
 *
 * 不用缩略图：一条足迹动辄几十处，几十张 192px 的位图既慢又会互相压住线条，
 * 而这一页要看的就是「线怎么走的」。想看拍的是什么，点开那一处进详情。
 */
/**
 * 停留点图标的缓存（key = 颜色|张数|像素尺寸）。
 *
 * 每调用一次就要现画一张位图 + `fromBitmap`（往 GL 上传纹理），这是很贵的；
 * 一条几十处的足迹就是几十次，全压在首帧上。
 * 而颜色只有三种、张数多数是 1，缓存之后每种组合只画一次，之后只是复用同一个 descriptor。
 */
internal val stopIconCache = HashMap<String, BitmapDescriptor?>()

internal fun stopMarkerIcon(
    color: Int,
    count: Int,
    sizePx: Int,
    showCount: Boolean = true
): BitmapDescriptor? =
    stopIconCache.getOrPut("$color|$count|$sizePx|$showCount") {
        buildStopMarkerIcon(color, count, sizePx, showCount)
    }

@Composable
internal fun TrailLegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    val appColors = AppColor.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = AppText.Micro, lineHeight = AppText.MicroLine, color = appColors.text3)
    }
}

@Composable
internal fun TrailLegendLine(dashed: Boolean, label: String) {
    val appColors = AppColor.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (dashed) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier.size(width = 18.dp, height = 7.dp)
            ) {
                val count = 3
                val slotW = size.width / count
                val triW = slotW * 0.72f
                val triH = size.height * 0.86f
                val topY = (size.height - triH) / 2f
                val triColor = androidx.compose.ui.graphics.Color(LEG_BROKEN)
                for (i in 0 until count) {
                    val left = i * slotW + (slotW - triW) / 2f
                    val tri = androidx.compose.ui.graphics.Path().apply {
                        moveTo(left + triW, topY + triH / 2f)
                        lineTo(left, topY)
                        lineTo(left, topY + triH)
                        close()
                    }
                    drawPath(tri, triColor)
                }
            }
        } else {
            Box(
                Modifier
                    .size(width = 14.dp, height = 3.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(androidx.compose.ui.graphics.Color(LEG_SOLID))
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = AppText.Micro, lineHeight = AppText.MicroLine, color = appColors.text3)
    }
}

internal fun buildStopMarkerIcon(
    color: Int,
    count: Int,
    sizePx: Int,
    showCount: Boolean = true
): BitmapDescriptor? =
    runCatching {
        if (sizePx <= 0) return@runCatching null
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        p.style = Paint.Style.FILL
        p.color = 0x29000000
        c.drawCircle(cx, cy + sizePx * 0.04f, sizePx * 0.44f, p)
        p.color = 0xFFFDFDFE.toInt()
        c.drawCircle(cx, cy, sizePx * 0.43f, p)
        p.color = color
        c.drawCircle(cx, cy, sizePx * 0.34f, p)
        p.color = 0xFFFFFFFF.toInt()
        p.textAlign = Paint.Align.CENTER
        p.isFakeBoldText = false
        if (count > 1 && showCount) {
            // 两位数略收字号，保持简洁不拥挤
            p.textSize = if (count > 9) sizePx * 0.31f else sizePx * 0.38f
            val baseline = cy - (p.descent() + p.ascent()) / 2f
            c.drawText(count.toString(), cx, baseline, p)
        } else {
            c.drawCircle(cx, cy, sizePx * 0.095f, p)
        }
        BitmapDescriptorFactory.fromBitmap(out)
    }.getOrNull()

/**
 * 没有参考照片时的空依据。
 *
 * 「选择位置」这一页在没有锚点的情况下也要能打开 —— 用户就是想自己点一个位置。
 * 用空依据而不是另开一条绘制分支，是因为两种情况下地图上要画的东西是同一套。
 */
internal fun emptyEvidence(name: String?): GpsEvidence.Evidence = GpsEvidence.Evidence(
    targetKey = "",
    title = name ?: "",
    subtitle = "没有可参考的照片",
    sourceLabel = "手动",
    stateLabel = "手动选点",
    reason = "在地图上点击，或长按坐标针并拖动，以选择位置",
    refs = emptyList(),
    corridor = null,
    inferred = null,
    willWrite = false,
    detail = null,
    refCount = 0,
    refTruncated = false,
    timeText = "无时间"
)

/** 参考照片在图上的一处：同一小片区域的几张合成一个针 */
internal data class RefCluster(
    val wgs: GeoPoint,
    val refs: List<GpsEvidence.RefPoint>
)

/**
 * 把参考照片按约 30 米网格合并。
 *
 * 同一个地点拍的十几张本来就是同一处，各画一个缩略图只会互相盖住 ——
 * 合成一个针、角标写张数，既看得见密度，也点得开。
 * 30 米比停留簇直径（400 米）小得多，不会把「街这头和街那头」并掉。
 */
/**
 * 按真实球面距离单调聚类合并参考照片（消除固定经纬网格边线导致的「分开又合并」锯齿跳变）。
 *
 * 同一组内始终以首张照片的坐标为簇心；仅当距离最近簇心不超过 [cellMeters] 时才并入该簇，
 * 保证两点间距严格单调：半径缩小（地图放大）时只会由合变分，绝不回合并。
 */
internal fun clusterRefs(
    refs: List<GpsEvidence.RefPoint>,
    cellMeters: Double = 30.0,
    newestFirst: Boolean = true
): List<RefCluster> {
    if (refs.isEmpty()) return emptyList()
    val groups = ArrayList<MutableList<GpsEvidence.RefPoint>>(refs.size.coerceAtMost(32))
    val anchors = ArrayList<GeoPoint>(refs.size.coerceAtMost(32))
    for (r in refs) {
        var bestIdx = -1
        var bestDist = cellMeters
        for (i in anchors.indices) {
            val d = Geo.distanceMeters(anchors[i], r.wgs)
            if (d <= bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        if (bestIdx >= 0) {
            groups[bestIdx].add(r)
        } else {
            groups.add(mutableListOf(r))
            anchors.add(r.wgs)
        }
    }
    val clusters = groups.map { g ->
        val ordered = if (g.size <= 1) g else if (newestFirst) {
            g.sortedWith(compareByDescending<GpsEvidence.RefPoint> { it.epochSeconds ?: Long.MIN_VALUE })
        } else {
            g.sortedWith(compareBy<GpsEvidence.RefPoint> { it.epochSeconds ?: Long.MAX_VALUE })
        }
        RefCluster(ordered.first().wgs, ordered)
    }
    // 按每组封面照片（第一张）的拍摄时间决定绘制叠放顺序（越靠后 zIndex 越高、越在最上层）
    return if (clusters.size <= 1) clusters else clusters.sortedWith { a, b ->
        val ta = a.refs.firstOrNull()?.epochSeconds
        val tb = b.refs.firstOrNull()?.epochSeconds
        when {
            ta == null && tb == null -> 0
            ta == null -> -1
            tb == null -> 1
            newestFirst -> ta.compareTo(tb)
            else -> tb.compareTo(ta)
        }
    }
}

/**
 * 根据地图当前比例尺单调计算参考照片合并半径（米）：
 * 远景缩略图彼此在屏幕上明显重叠时按屏幕占用跨度同步放大合并半径，避免初始就重叠打架；
 * 随地图放大单调收小至 30/18/10/6/3 米，平稳拆分成单张折点缩略图。
 */
internal fun clusterCellMetersForScale(
    metersPerPx: Float?,
    markerPx: Int,
    defaultMeters: Double = 30.0
): Double {
    val scale = metersPerPx?.toDouble() ?: return defaultMeters
    if (!scale.isFinite() || scale <= 0.0 || markerPx <= 0) return defaultMeters
    val footprint = scale * markerPx * 0.72
    return when {
        footprint >= 8000.0 -> 10000.0
        footprint >= 4000.0 -> 5000.0
        footprint >= 2000.0 -> 2500.0
        footprint >= 1200.0 -> 1600.0
        footprint >= 720.0 -> 960.0
        footprint >= 440.0 -> 580.0
        footprint >= 270.0 -> 360.0
        footprint >= 165.0 -> 220.0
        footprint >= 100.0 -> 135.0
        footprint >= 62.0 -> 82.0
        footprint >= 40.0 -> 50.0
        footprint >= 24.0 -> defaultMeters
        footprint >= 14.0 -> 18.0
        footprint >= 9.0 -> 10.0
        footprint >= 5.0 -> 6.0
        else -> 3.0
    }
}

/**
 * 选点页有向脉冲线段宽度（dp）随地图放大微增：远景 7.5dp 起，至 18 级平滑增至 12.5dp。
 */
internal fun trackStrokeDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 11f) return 7.5f
    if (zoom >= 18f) return 12.5f
    val frac = (zoom - 11f) / (18f - 11f)
    return (7.5f + frac * 5.0f).coerceIn(7.5f, 12.5f)
}

/**
 * 选点页底部地理锚点圆点半径（dp）随地图放大微增：远景 4.0dp 起，至 18 级平滑增至 6.8dp。
 */
internal fun trackAnchorRadiusDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 11f) return 4.0f
    if (zoom >= 18f) return 6.8f
    val frac = (zoom - 11f) / (18f - 11f)
    return (4.0f + frac * 2.8f).coerceIn(4.0f, 6.8f)
}

/**
 * 使用与选点页轨迹同源的「2 点二次贝塞尔 / 3+ 点防甩尾 Catmull-Rom 三次贝塞尔」算法，
 * 对地图足迹段顶点做局部保角平滑采样细分，严格经过每个停留点。
 */
internal fun smoothTrailRun(
    rawPts: List<LatLng>,
    rawWeights: List<Double>,
    subdivisionsPerLeg: Int = 12
): Pair<List<LatLng>, List<Double>> {
    if (rawPts.size < 2 || rawWeights.size != rawPts.size - 1 || subdivisionsPerLeg <= 1) {
        return ArrayList(rawPts) to ArrayList(rawWeights)
    }
    val pts = ArrayList<LatLng>(rawPts.size)
    val weights = ArrayList<Double>(rawWeights.size)
    pts.add(rawPts[0])
    var pendingWeight = 0.0
    for (i in rawWeights.indices) {
        val next = rawPts[i + 1]
        val prev = pts.last()
        val w = rawWeights[i]
        val d = kotlin.math.hypot(next.latitude - prev.latitude, next.longitude - prev.longitude)
        if (d >= 1e-6) {
            pts.add(next)
            weights.add(pendingWeight + w)
            pendingWeight = 0.0
        } else {
            pendingWeight += w
        }
    }
    if (pts.size < 2 || weights.isEmpty()) {
        return ArrayList(rawPts) to ArrayList(rawWeights)
    }
    if (pendingWeight > 0.0) {
        weights[weights.lastIndex] = weights.last() + pendingWeight
    }

    val avgLatRad = Math.toRadians(pts.sumOf { it.latitude } / pts.size)
    val cosLat = kotlin.math.cos(avgLatRad).coerceAtLeast(0.15)
    val xs = FloatArray(pts.size) { (pts[it].longitude * cosLat).toFloat() }
    val ys = FloatArray(pts.size) { pts[it].latitude.toFloat() }

    val outPts = ArrayList<LatLng>((pts.size - 1) * subdivisionsPerLeg + 1)
    val outWeights = ArrayList<Double>((pts.size - 1) * subdivisionsPerLeg)
    outPts.add(pts[0])

    if (pts.size == 2) {
        val dist = kotlin.math.hypot((xs[1] - xs[0]).toDouble(), (ys[1] - ys[0]).toDouble()).toFloat()
        val ctrl = computeTwoNodeQuadControl(xs[0], ys[0], xs[1], ys[1], maxOffsetPx = dist * 0.22f)
        val subW = weights[0] / subdivisionsPerLeg
        for (k in 1..subdivisionsPerLeg) {
            if (k == subdivisionsPerLeg) {
                outPts.add(pts[1])
            } else {
                val t = k.toFloat() / subdivisionsPerLeg
                val u = 1f - t
                val bx = u * u * xs[0] + 2f * u * t * ctrl.cx + t * t * xs[1]
                val by = u * u * ys[0] + 2f * u * t * ctrl.cy + t * t * ys[1]
                outPts.add(LatLng(by.toDouble(), bx.toDouble() / cosLat))
            }
            outWeights.add(subW)
        }
    } else {
        val lastIdx = pts.lastIndex
        for (i in 0 until lastIdx) {
            val i0 = kotlin.math.max(0, i - 1)
            val i3 = kotlin.math.min(lastIdx, i + 2)
            val seg = computeCatmullRomSegment(
                p0x = xs[i0],
                p0y = ys[i0],
                p1x = xs[i],
                p1y = ys[i],
                p2x = xs[i + 1],
                p2y = ys[i + 1],
                p3x = xs[i3],
                p3y = ys[i3]
            )
            val subW = weights[i] / subdivisionsPerLeg
            for (k in 1..subdivisionsPerLeg) {
                if (k == subdivisionsPerLeg) {
                    outPts.add(pts[i + 1])
                } else {
                    val t = k.toFloat() / subdivisionsPerLeg
                    val u = 1f - t
                    val u2 = u * u
                    val t2 = t * t
                    val bx = u2 * u * seg.p1x + 3f * u2 * t * seg.c1x + 3f * u * t2 * seg.c2x + t2 * t * seg.p2x
                    val by = u2 * u * seg.p1y + 3f * u2 * t * seg.c1y + 3f * u * t2 * seg.c2y + t2 * t * seg.p2y
                    outPts.add(LatLng(by.toDouble(), bx.toDouble() / cosLat))
                }
                outWeights.add(subW)
            }
        }
    }
    return outPts to outWeights
}

/**
 * 地图足迹停留点随缩放的尺寸（dp）：
 * 初始远景使用 14dp 避免密集拥挤，随放大平滑增大到 28dp，继续放大保持 28dp 不变。
 */
internal fun trailStopDpForZoom(zoom: Float): Int {
    if (!zoom.isFinite() || zoom <= 6f) return 14
    if (zoom >= 14f) return 28
    val frac = (zoom - 6f) / (14f - 6f)
    val raw = 14f + frac * 14f
    return (kotlin.math.round(raw / 2f) * 2f).toInt().coerceIn(14, 28)
}

/**
 * 地图足迹灰色虚线随缩放的线宽（dp）：
 * 远景加粗到 3.5dp 保障辨识度，随地图放大递增至 6.0dp 后封顶。
 */
/**
 * 地图足迹断开虚线随缩放的线宽（dp）：
 * 配合极小有向三角形纹理从远景 4.5dp 平滑加粗至 7.5dp 后封顶。
 */
internal fun trailBrokenDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 6f) return 4.5f
    if (zoom >= 14f) return 7.5f
    val frac = (zoom - 6f) / (14f - 6f)
    val raw = 4.5f + frac * 3.0f
    return (kotlin.math.round(raw * 2f) / 2f).coerceIn(4.5f, 7.5f)
}

/**
 * 为地图足迹断开段生成 GPU 平铺的有向极小三角形纹理：
 * 纹理上方指向连线前进方向（起点 → 终点），由高德 OpenGL 管线直接沿线平铺，零主线程开销。
 */
internal var cachedTriangleDashTexture: BitmapDescriptor? = null

internal fun triangleDashTexture(): BitmapDescriptor? {
    cachedTriangleDashTexture?.let { return it }
    return runCatching {
        val s = 64
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val tri = Path().apply {
            moveTo(s * 0.50f, s * 0.14f)
            lineTo(s * 0.86f, s * 0.78f)
            lineTo(s * 0.14f, s * 0.78f)
            close()
        }
        // 细浅色外轮廓保证在深色夜间/卫星底图上同样清晰可见
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3.2f
        p.strokeJoin = Paint.Join.ROUND
        p.color = 0xB8FFFFFF.toInt()
        c.drawPath(tri, p)
        p.style = Paint.Style.FILL
        p.color = LEG_BROKEN
        c.drawPath(tri, p)
        BitmapDescriptorFactory.fromBitmap(out).also { cachedTriangleDashTexture = it }
    }.getOrNull()
}

/**
 * 地图足迹蓝色实线随缩放的线宽（dp）：从 4.0dp 随放大平滑增至 6.5dp 后封顶。
 */
internal fun trailSolidDpForZoom(zoom: Float): Float {
    if (!zoom.isFinite() || zoom <= 6f) return 4.0f
    if (zoom >= 14f) return 6.5f
    val frac = (zoom - 6f) / (14f - 6f)
    val raw = 4.0f + frac * 2.5f
    return (kotlin.math.round(raw * 2f) / 2f).coerceIn(4.0f, 6.5f)
}

internal data class TrailRunBuilder(
    val continuous: Boolean,
    val pts: MutableList<LatLng>,
    val segWeights: MutableList<Double>
)

internal data class TrailGrowRun(
    val pts: List<LatLng>,
    val vertT: FloatArray,
    val poly: Polyline,
    val halo: Polyline?,
    var completed: Boolean = false
)

internal data class TrailStopState(
    val marker: Marker,
    val color: Int,
    val count: Int
)

internal data class TrailLineState(
    val poly: Polyline,
    val halo: Polyline?,
    val continuous: Boolean
)

internal data class ExcludeNodeSpec(
    val pos: LatLng,
    val widthPx: Float,
    val heightPx: Float,
    val cornerPx: Float,
    val offsetYPx: Float = 0f,
    val isPin: Boolean = false
)

internal val redPinBitmapCache = HashMap<String, Bitmap?>()
internal val redPinCache = HashMap<String, BitmapDescriptor?>()

internal fun redPinBitmap(wPx: Int, hPx: Int): Bitmap? =
    redPinBitmapCache.getOrPut("$wPx|$hPx") {
        runCatching {
            if (wPx <= 0 || hPx <= 0) return@runCatching null
            val out = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val cx = wPx / 2f
            val r = wPx * 0.37f
            val topY = r + wPx * 0.08f
            val tipY = hPx * 0.93f
            // 针尖微投影
            p.style = Paint.Style.FILL
            p.color = 0x33000000
            c.drawOval(RectF(cx - wPx * 0.16f, tipY - hPx * 0.03f, cx + wPx * 0.16f, hPx * 0.98f), p)
            // 经典水滴轮廓
            val pin = Path().apply {
                moveTo(cx, tipY)
                cubicTo(cx - r * 0.35f, hPx * 0.72f, cx - r * 1.05f, topY + r * 0.65f, cx - r, topY)
                arcTo(RectF(cx - r, topY - r, cx + r, topY + r), 180f, 180f, false)
                cubicTo(cx + r * 1.05f, topY + r * 0.65f, cx + r * 0.35f, hPx * 0.72f, cx, tipY)
                close()
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = (wPx * 0.06f).coerceAtLeast(1.8f)
            p.color = 0xF5FFFFFF.toInt()
            c.drawPath(pin, p)
            p.style = Paint.Style.FILL
            p.color = 0xFFEA3D35.toInt()
            c.drawPath(pin, p)
            p.color = 0xFFFDFDFE.toInt()
            c.drawCircle(cx, topY, r * 0.36f, p)
            out
        }.getOrNull()
    }

/** 高德风格红色定位针：比默认原生红针略饱满一点，带微白边与内圆孔，清晰又不抢缩略图焦点 */
internal fun redPinIcon(wPx: Int, hPx: Int): BitmapDescriptor? =
    redPinCache.getOrPut("$wPx|$hPx") {
        redPinBitmap(wPx, hPx)?.let { runCatching { BitmapDescriptorFactory.fromBitmap(it) }.getOrNull() }
    }

internal val transparentIconCache = HashMap<String, BitmapDescriptor?>()

internal fun transparentRectIcon(wPx: Int, hPx: Int): BitmapDescriptor? =
    transparentIconCache.getOrPut("$wPx|$hPx") {
        runCatching {
            if (wPx <= 0 || hPx <= 0) return@runCatching null
            val out = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
            BitmapDescriptorFactory.fromBitmap(out)
        }.getOrNull()
    }

internal fun transparentSquareIcon(sizePx: Int): BitmapDescriptor? =
    transparentRectIcon(sizePx, sizePx)

/**
 * 构建 360° 环绕卫星卡片位图：48dp 圆角缩略图（圆角 9dp、2dp 白描边）+ 骑跨在底边的圆角时间胶囊。
 */
internal fun photoCardRenderBitmap(
    src: Bitmap?,
    sizePx: Int,
    ring: Int,
    badge: Int = 0,
    timeText: String = "",
    isPrimary: Boolean = true,
    anchorBelowCard: Boolean = false
): CardRenderBitmap {
    val safeSize = sizePx.coerceAtLeast(1)
    val scaleFactor = safeSize / 48f
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = false
        textSize = (10.5f * scaleFactor).coerceAtLeast(10f)
    }
    val hasTime = timeText.isNotEmpty()
    val pillH = if (hasTime) (textPaint.fontSpacing * 1.15f).toInt().coerceAtLeast((16f * scaleFactor).toInt()) else 0
    val pillW = if (hasTime) {
        (textPaint.measureText(timeText) + 12f * scaleFactor).toInt().coerceAtLeast((40f * scaleFactor).toInt())
    } else 0
    val pillTop = if (hasTime) (safeSize - pillH * 0.42f).toInt() else safeSize
    val cardH = if (hasTime) maxOf(safeSize, pillTop + pillH) else safeSize
    val totalW = maxOf(safeSize, pillW)
    val stemGapPx = if (anchorBelowCard) (safeSize * 0.22f).toInt().coerceAtLeast(10) else 0

    val out = Bitmap.createBitmap(totalW, cardH, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    val thumbLeft = (totalW - safeSize) / 2f
    val radius = 9f * scaleFactor
    val hasTwoToneRing = ring != 0xFFFFFFFF.toInt()
    // 总边框厚度保持不变（约 2.55dp）：双层组合时外白更细、内层彩色（金黄/浅灰）更粗且不重叠
    val totalBorder = if (hasTwoToneRing) {
        (2.55f * scaleFactor).coerceAtLeast(2.5f)
    } else {
        (2f * scaleFactor).coerceAtLeast(2f)
    }
    val outerWhiteStroke = if (hasTwoToneRing) {
        (0.85f * scaleFactor).coerceAtLeast(0.85f)
    } else {
        totalBorder
    }

    p.color = 0xFFFFFFFF.toInt()
    c.drawRoundRect(
        RectF(thumbLeft, 0f, thumbLeft + safeSize, safeSize.toFloat()),
        radius, radius, p
    )
    if (hasTwoToneRing) {
        val ringRect = RectF(
            thumbLeft + outerWhiteStroke,
            outerWhiteStroke,
            thumbLeft + safeSize - outerWhiteStroke,
            safeSize - outerWhiteStroke
        )
        val ringR = (radius - outerWhiteStroke * 0.7f).coerceAtLeast(2.5f)
        p.color = ring
        c.drawRoundRect(ringRect, ringR, ringR, p)
    }

    val inner = RectF(
        thumbLeft + totalBorder,
        totalBorder,
        thumbLeft + safeSize - totalBorder,
        safeSize - totalBorder
    )
    val innerR = (radius - totalBorder * 0.7f).coerceAtLeast(2f)
    if (src != null) {
        val side = inner.width().toInt().coerceAtLeast(1)
        val square = centerSquare(src)
        val scaled = if (square.width == side && square.height == side) square
        else Bitmap.createScaledBitmap(square, side, side, true)
        val clip = Path().apply {
            addRoundRect(inner, innerR, innerR, Path.Direction.CW)
        }
        c.save()
        c.clipPath(clip)
        c.drawBitmap(scaled, inner.left, inner.top, p)
        c.restore()
    } else {
        p.color = 0xFFE8ECF2.toInt()
        c.drawRoundRect(inner, innerR, innerR, p)
    }

    if (badge > 1) {
        val badgeStr = if (badge > 99) "99+" else badge.toString()
        val textW = textPaint.measureText(badgeStr)
        val r = maxOf(safeSize * 0.19f, textW / 2f + safeSize * 0.055f)
        val cx = thumbLeft + safeSize - r
        val cy = r
        p.style = Paint.Style.FILL
        p.color = if (isPrimary) 0xEBFFFFFF.toInt() else 0xDCECEFF4.toInt()
        c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.2f
        p.color = if (isPrimary) 0xFFFFFFFF.toInt() else 0xE6BFC6D2.toInt()
        c.drawCircle(cx, cy, r - 0.6f, p)
        p.style = Paint.Style.FILL
        p.color = if (isPrimary) 0xFF1E242E.toInt() else 0xFF525A66.toInt()
        p.textAlign = Paint.Align.CENTER
        p.textSize = textPaint.textSize
        p.isFakeBoldText = false
        val baseline = cy - (p.descent() + p.ascent()) / 2f
        c.drawText(badgeStr, cx, baseline, p)
    }

    if (hasTime) {
        val pillLeft = (totalW - pillW) / 2f
        val pillRect = RectF(pillLeft, pillTop.toFloat(), pillLeft + pillW, (pillTop + pillH).toFloat())
        val pillR = pillH / 2f
        p.color = if (isPrimary) 0xF2FFFFFF.toInt() else 0xECF4F5F7.toInt()
        c.drawRoundRect(pillRect, pillR, pillR, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.1f
        p.color = if (isPrimary) 0xFFD9DFE8.toInt() else 0xFFC8CFD9.toInt()
        c.drawRoundRect(pillRect, pillR, pillR, p)
        p.style = Paint.Style.FILL
        textPaint.color = if (isPrimary) 0xFF1E242E.toInt() else 0xFF525A66.toInt()
        val textBase = pillTop + pillH / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        c.drawText(timeText, totalW / 2f, textBase, textPaint)
    }

    val thumbCenterOffsetY = safeSize * 0.5f - cardH * 0.5f
    return CardRenderBitmap(
        bitmap = out,
        widthPx = totalW.toFloat(),
        cardHeightPx = cardH.toFloat(),
        thumbSizePx = safeSize.toFloat(),
        stemGapPx = stemGapPx.toFloat(),
        thumbHitAnchorY = 0.5f,
        thumbCenterOffsetYFromCardCenterPx = thumbCenterOffsetY
    )
}

/** 取中间的正方形：针是方的，拉伸会让人脸变形，裁掉两边更自然 */
internal fun centerSquare(src: Bitmap): Bitmap {
    val side = minOf(src.width, src.height)
    if (side <= 0) return src
    if (src.width == side && src.height == side) return src
    val x = (src.width - side) / 2
    val y = (src.height - side) / 2
    return runCatching { Bitmap.createBitmap(src, x, y, side, side) }.getOrDefault(src)
}

internal data class TrailStopCluster(
    val stopIndex: Int,
    val wgs: GeoPoint,
    val totalPhotos: Int,
    val isStart: Boolean,
    val isEnd: Boolean,
    val firstPhotoKey: String,
    val title: String,
    val snippet: String
)

/**
 * 按当前比例尺网格合并相近足迹停留点，避免大图相册跨 JNI 一次性创建数百上千个 Marker 导致卡顿。
 * 停留点数 <= 40 或 cellMeters <= 0 时保持 1:1 原样展示。
 */
internal fun clusterTrailStops(
    stops: List<TrailTrack.Stop>,
    cellMeters: Double
): List<TrailStopCluster> {
    if (stops.isEmpty()) return emptyList()
    if (cellMeters <= 0.0 || stops.size <= 40) {
        return stops.mapIndexed { i, st ->
            val first = st.photos.first()
            TrailStopCluster(
                stopIndex = i,
                wgs = st.wgs,
                totalPhotos = st.photos.size,
                isStart = i == 0,
                isEnd = stops.size > 1 && i == stops.lastIndex,
                firstPhotoKey = first.key,
                title = "${i + 1}. ${TrailTrack.caption(st)}",
                snippet = first.name
            )
        }
    }
    val cellLat = cellMeters / 111_320.0
    val byCell = LinkedHashMap<Long, MutableList<Pair<Int, TrailTrack.Stop>>>(stops.size)
    stops.forEachIndexed { i, st ->
        val cosLat = kotlin.math.cos(Math.toRadians(st.wgs.lat)).coerceAtLeast(0.2)
        val cellLon = cellMeters / (111_320.0 * cosLat)
        val row = kotlin.math.floor(st.wgs.lat / cellLat).toLong()
        val col = kotlin.math.floor(st.wgs.lon / cellLon).toLong()
        val key = (row shl 32) xor (col and 0xFFFF_FFFFL)
        byCell.getOrPut(key) { ArrayList(2) }.add(i to st)
    }
    val out = ArrayList<TrailStopCluster>(byCell.size)
    for (bucket in byCell.values) {
        val (firstIdx, firstStop) = bucket.first()
        val firstPhoto = firstStop.photos.first()
        var sumPhotos = 0
        var hasStart = false
        var hasEnd = false
        for ((idx, st) in bucket) {
            sumPhotos += st.photos.size
            if (idx == 0) hasStart = true
            if (stops.size > 1 && idx == stops.lastIndex) hasEnd = true
        }
        out.add(
            TrailStopCluster(
                stopIndex = firstIdx,
                wgs = firstStop.wgs,
                totalPhotos = sumPhotos,
                isStart = hasStart,
                isEnd = hasEnd,
                firstPhotoKey = firstPhoto.key,
                title = if (bucket.size == 1) "${firstIdx + 1}. ${TrailTrack.caption(firstStop)}"
                else "${bucket.size} 处停留 · $sumPhotos 张",
                snippet = firstPhoto.name
            )
        )
    }
    return out
}

/**
 * 对超长折线按最小间距抽稀顶点，保留首尾并累计权重，降低 GL/JNI 顶点上传开销。
 */
internal fun decimateTrailPoints(
    pts: List<LatLng>,
    weights: List<Double>,
    minMeters: Double = 20.0
): Pair<List<LatLng>, List<Double>> {
    if (pts.size <= 3 || weights.size != pts.size - 1 || minMeters <= 0.0) {
        return pts to weights
    }
    val minDegSq = (minMeters / 111_320.0).let { it * it }
    val outPts = ArrayList<LatLng>(pts.size)
    val outWeights = ArrayList<Double>(weights.size)
    outPts.add(pts[0])
    var accW = 0.0
    for (i in 1 until pts.lastIndex) {
        accW += weights[i - 1]
        val prev = outPts.last()
        val cur = pts[i]
        val dLat = cur.latitude - prev.latitude
        val dLon = cur.longitude - prev.longitude
        if (dLat * dLat + dLon * dLon >= minDegSq) {
            outPts.add(cur)
            outWeights.add(accW)
            accW = 0.0
        }
    }
    accW += weights.last()
    outPts.add(pts.last())
    outWeights.add(accW)
    return outPts to outWeights
}
