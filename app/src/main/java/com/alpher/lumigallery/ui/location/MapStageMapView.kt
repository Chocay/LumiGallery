package com.alpher.lumigallery.ui.location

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
import com.alpher.lumigallery.location.GeoCoder
import com.alpher.lumigallery.location.GpsEvidence
import com.alpher.lumigallery.location.MapConfig
import com.alpher.lumigallery.location.MapCore
import com.alpher.lumigallery.location.MapLaunch
import com.alpher.lumigallery.location.TrailTrack
import com.alpher.lumigallery.media.ImageLoader
import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.ui.components.AppAlertDialog
import com.alpher.lumigallery.ui.components.AppButton
import com.alpher.lumigallery.ui.components.AppButtonStyle
import com.alpher.lumigallery.ui.components.AppDivider
import com.alpher.lumigallery.ui.components.AppTextLink
import com.alpher.lumigallery.ui.components.AppTopBar
import com.alpher.lumigallery.ui.components.AppTopBarIconButton
import com.alpher.lumigallery.ui.components.AppTopBarTextAction
import com.alpher.lumigallery.ui.theme.AppColor
import com.alpher.lumigallery.ui.theme.AppRadius
import com.alpher.lumigallery.ui.theme.AppSize
import com.alpher.lumigallery.ui.theme.AppText
import com.alpher.lumigallery.ui.theme.AppTnum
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
internal fun MapStageState.MapStageAndroidView() {
    val pin = this.pin
    val dots = this.dots
    val evidence = this.evidence
    val picking = this.picking
    val onOpenPhoto = this.onOpenPhoto
    val sat = this.satellite
    val isDarkMap = AppColor.colors.isDark
    val pickPoint = this.picked
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { c: Context ->
                            // 创建之前先立「遗嘱」：进程要是在下一步挂了，标记会留下，
                            // 下次进来就知道「上一次死在这一步」，不会变成点一次崩一次。
                            step(prefs, "create:begin")
                            prefs.edit().putBoolean(KEY_INFLIGHT, true).apply()
                            // 整个创建过程都可能抛（隐私接口顺序、so 没加载、key 非法），
                            // 并且是从**组合期**往上抛的 —— 不接住就是直接闪退。
                            val mv = runCatching { MapCore.obtain(c, activity) }
                                .getOrElse { e ->
                                    // 异常原文只进 logcat：界面上摆一串类名和消息，
                                    // 对用户没有任何可操作性；已由 Java 层接住，不留闪退标记
                                    Log.w(TAG, "map create failed", e)
                                    prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                                    failure = "地图加载失败，请稍后重试"
                                    null
                                }
                            if (mv == null) {
                                FrameLayout(c)
                            } else {
                                mv.layoutParams = android.view.ViewGroup.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                // 认领使用权：之后上一页被销毁时就不会再把它 pause 掉；
                                // attach/layout 同步由 MapCore 单次挂监听统一负责，避免跨页重复叠监听。
                                MapCore.claim(ownerToken, activity)
                                step(prefs, "create:ok")
                                mv
                            }
                        },
                        onRelease = {
                            // 只暂停，不销毁：销毁重建正是"第二次打开必崩"的成因。
                            // 而且只有**还是主人**时才暂停 —— 转场里新页可能已经接管了它。
                            MapCore.releaseIfOwner(ownerToken)
                        },
                        update = { view ->
                            // 地图已经被释放/换掉之后，任何 AMap 调用都会落进原生层
                            if (!MapCore.isCurrent(view)) return@AndroidView
                            latestMapView[0] = view as? TextureMapView
                            val map: AMap = runCatching { (view as TextureMapView).map }.getOrNull()
                                ?: return@AndroidView
                            // 已有位置（原图坐标 / 之前写过的）优先当视野中心：
                            // 从详情页直接进来时可能一张参考照片都没有，全靠这个点定位
                            val start = pin?.wgs ?: picking?.current ?: picking?.hint ?: picked
                                ?: trail?.photos?.firstOrNull()?.wgs
                                ?: dots?.firstOrNull()?.wgs
                                ?: evidence?.inferred?.wgs
                                ?: evidence?.refs?.firstOrNull()?.wgs
                                ?: evidence?.corridor?.from
                                ?: evidence?.contextRefs?.firstOrNull()?.wgs
                                ?: DEFAULT_CENTER
                            val gcj = Geo.wgs84ToGcj02(start)
                            val target = LatLng(gcj.lat, gcj.lon)
                            // 「这一页在画什么」。回来后靠它判断：同一张就复原镜头，
                            // 换了一张才重新 fit。
                            val camKey = when {
                                pin != null -> "pin:${pin.label}"
                                !trail.none() -> "trail:${trail?.photos?.size}:${trail?.stops?.size}"
                                !dots.isNullOrEmpty() -> "dots:${dots.size}"
                                evidence != null || picking != null ->
                                    "pick:${evidence?.targetKey ?: "-"}:${picking?.name ?: "-"}"
                                else -> "stage"
                            }
                            // 「指纹」= 这一屏该画什么。缩略图到齐、切到另一张照片，
                            // 都会让指纹变；普通重组不会。用指纹而不是 prepared 布尔值，
                            // 是为了缩略图异步回来后能重画一次，同时不打断用户的平移缩放。
                            val structureKey = buildString {
                                append(pin?.label ?: "-").append('|')
                                append(nearbyRefs.size).append('|')
                                append(if (showNearby) "nb" else "solo").append('|')
                                append(dots?.size ?: -1).append('|')
                                append(trail?.photos?.size ?: -1).append('|')
                                append(evidence?.targetKey ?: "-").append('|')
                                append(evidence?.contextRefs?.size ?: 0).append('|')
                                append(if (picking?.current == null) "none" else "has").append('|')
                                append(if (hideRefs) "hide" else "show").append('|')
                                append(picked?.toString() ?: "-").append('|')
                                append(evidenceGeoKey.hashCode())
                                append(if (overlayReady) "|R" else "|P")
                            }
                            val print = "$structureKey|${thumbs.size}"
                            fun llPt(p: GeoPoint): LatLng {
                                val g = Geo.wgs84ToGcj02(p)
                                return LatLng(g.lat, g.lon)
                            }
                            fun rebuildTrackBindings(currentRefNodes: List<ClusterRenderNode>) {
                                activeTrackBindings.clear()
                                if (!trail.none() || !dots.isNullOrEmpty() || hideRefs) return
                                val ev = evidence ?: return
                                fun nodeContaining(wgs: GeoPoint): ClusterRenderNode? =
                                    currentRefNodes.firstOrNull { n ->
                                        val refHit = refClusters.firstOrNull { cl ->
                                            cl.refs.any { it.wgs == wgs }
                                        }
                                        refHit != null && refHit.refs.first().key in n.memberKeys
                                    } ?: currentRefNodes.minByOrNull { n ->
                                        Geo.distanceMeters(
                                            Geo.gcj02ToWgs84(GeoPoint(n.toPos.latitude, n.toPos.longitude)),
                                            wgs
                                        )
                                    }

                                val c = ev.corridor
                                if (c != null) {
                                    val fromLL = llPt(c.from)
                                    val toLL = llPt(c.to)
                                    activeTrackBindings.add(TrackAnchorBinding(nodeContaining(c.from), fromLL))
                                    activeTrackBindings.add(TrackAnchorBinding(nodeContaining(c.to), toLL))
                                } else if (ev.refs.size >= 2) {
                                    val orderedClusters = refClusters.sortedBy { cl ->
                                        cl.refs.minOfOrNull { it.epochSeconds ?: Long.MAX_VALUE } ?: Long.MAX_VALUE
                                    }
                                    var lastWgs: GeoPoint? = null
                                    orderedClusters.forEach { cl ->
                                        if (lastWgs == null || Geo.distanceMeters(lastWgs!!, cl.wgs) >= 1.0) {
                                            val firstKey = cl.refs.first().key
                                            val bound = currentRefNodes.firstOrNull { firstKey in it.memberKeys }
                                            activeTrackBindings.add(TrackAnchorBinding(bound, llPt(cl.wgs)))
                                            lastWgs = cl.wgs
                                        }
                                    }
                                }
                            }
                            fun syncClusterMarkersInPlace(animateTransition: Boolean = false) {
                                clusterAnimJob?.cancel()
                                clusterAnimJob = null
                                fadingOutClusterMarkers.forEach { fm -> runCatching { fm.remove() } }
                                fadingOutClusterMarkers.clear()
                                activeClusterEntries.forEach { ce ->
                                    runCatching {
                                        ce.marker.position = ce.pos
                                    }
                                }

                                val pinOnlyNodes = activeExcludeNodes.filter { it.isPin }
                                activeExcludeNodes.clear()
                                activeExcludeNodes.addAll(pinOnlyNodes)

                                val desired = ArrayList<DesiredClusterMarker>()
                                fun appendClusterMarkers(
                                    clusters: List<RefCluster>,
                                    sizePx: Int,
                                    ring: Int,
                                    isPrimary: Boolean,
                                    anchorArgb: Int,
                                    zBase: Float,
                                    sigPrefix: String,
                                    cardTag: String,
                                    pluralLabel: String,
                                    singularLabel: String,
                                    isCoreRef: Boolean
                                ) {
                                    clusters.forEachIndexed { idx, cl ->
                                        val pos = llPt(cl.wgs)
                                        val first = cl.refs.first()
                                        val thumbBmp = thumbs[first.key]
                                        val cardKey = "${first.key}|${thumbBmp != null}|$sizePx|$ring|${cl.refs.size}|${first.timeText}|$cardTag"
                                        val card = photoCardCache.getOrPut(cardKey) {
                                            photoCardRenderBitmap(
                                                src = thumbBmp,
                                                sizePx = sizePx,
                                                ring = ring,
                                                badge = cl.refs.size,
                                                timeText = first.timeText,
                                                isPrimary = isPrimary,
                                                anchorBelowCard = true
                                            )
                                        }
                                        val z = zBase + idx * 0.001f
                                        val hitIcon = transparentRectIcon(
                                            kotlin.math.round(card.widthPx).toInt().coerceAtLeast(1),
                                            kotlin.math.round(card.cardHeightPx).toInt().coerceAtLeast(1)
                                        )
                                        val opts = MarkerOptions()
                                            .position(pos)
                                            .title(
                                                if (cl.refs.size > 1) "${cl.refs.size} 张$pluralLabel"
                                                else singularLabel
                                            )
                                            .snippet(first.snippet)
                                            .zIndex(z)
                                        if (hitIcon != null) {
                                            opts.icon(hitIcon).anchor(0.5f, 0.5f)
                                        } else {
                                            opts.alpha(0f).anchor(0.5f, 0.5f)
                                        }
                                        desired.add(
                                            DesiredClusterMarker(
                                                sig = "$sigPrefix|${first.key}|${cl.wgs.lat},${cl.wgs.lon}|${cl.refs.size}|${thumbBmp != null}",
                                                pos = pos,
                                                firstKey = first.key,
                                                memberKeys = cl.refs.mapTo(HashSet()) { it.key },
                                                zIndex = z,
                                                opts = opts,
                                                hitWidthPx = card.widthPx,
                                                hitHeightPx = card.cardHeightPx,
                                                hitAnchorY = 0.5f,
                                                card = card,
                                                showAnchorDot = true,
                                                anchorArgb = anchorArgb,
                                                stemGapPx = card.stemGapPx,
                                                isCoreRef = isCoreRef
                                            )
                                        )
                                    }
                                }
                                when {
                                    !trail.none() || !dots.isNullOrEmpty() -> Unit
                                    picking?.isModify != true && (picking != null || (evidence != null && !evidence.isEmpty)) -> {
                                        if (!hideRefs) {
                                            appendClusterMarkers(
                                                clusters = contextRefClusters,
                                                sizePx = contextMarkerPx,
                                                ring = RING_CONTEXT,
                                                isPrimary = false,
                                                anchorArgb = RING_CONTEXT_ANCHOR,
                                                zBase = 1f,
                                                sigPrefix = "ctx",
                                                cardTag = "ctx",
                                                pluralLabel = "外围参考",
                                                singularLabel = "外围参考照片",
                                                isCoreRef = false
                                            )
                                            appendClusterMarkers(
                                                clusters = refClusters,
                                                sizePx = markerPx,
                                                ring = RING_CORE_REF,
                                                isPrimary = true,
                                                anchorArgb = overlayTrackColorArgb,
                                                zBase = 2f,
                                                sigPrefix = "ref",
                                                cardTag = "ref",
                                                pluralLabel = "参考照片",
                                                singularLabel = "参考照片",
                                                isCoreRef = true
                                            )
                                        }
                                    }
                                    else -> {
                                        if (showNearby && (pin != null || picking?.isModify == true) && pinNearbyClusters.isNotEmpty()) {
                                            // 「显示/隐藏周边」与「添加位置」的外围参考共用相同的浅灰双层描边、非主标胶囊与锚点配色
                                            appendClusterMarkers(
                                                clusters = pinNearbyClusters,
                                                sizePx = contextMarkerPx,
                                                ring = RING_CONTEXT,
                                                isPrimary = false,
                                                anchorArgb = RING_CONTEXT_ANCHOR,
                                                zBase = 1f,
                                                sigPrefix = "nb",
                                                cardTag = "ctx",
                                                pluralLabel = "邻近照片",
                                                singularLabel = "邻近照片",
                                                isCoreRef = false
                                            )
                                        }
                                    }
                                }

                                val prevEntries = ArrayList(activeClusterEntries)
                                val prevNodes = renderClusterNodes.filter { !it.fadingOut }
                                activeClusterEntries.clear()
                                renderClusterNodes.clear()
                                prevEntries.forEach { old ->
                                    photoClusterMarkers.remove(old.marker)
                                    markerKeys.remove(old.marker)
                                    markerInfos.remove(old.marker)
                                }

                                val desiredSigs = desired.mapTo(HashSet(desired.size * 2)) { it.sig }
                                val oldBySig = HashMap<String, ClusterMarkerEntry>(prevEntries.size * 2)
                                val oldNodeBySig = HashMap<String, ClusterRenderNode>(prevNodes.size * 2)
                                val removedEntries = ArrayList<ClusterMarkerEntry>()
                                val removedNodes = ArrayList<ClusterRenderNode>()
                                for (old in prevEntries) {
                                    if (old.sig in desiredSigs && !oldBySig.containsKey(old.sig)) {
                                        oldBySig[old.sig] = old
                                    } else {
                                        removedEntries.add(old)
                                    }
                                }
                                for (oldN in prevNodes) {
                                    if (oldN.sig in desiredSigs && !oldNodeBySig.containsKey(oldN.sig)) {
                                        oldNodeBySig[oldN.sig] = oldN
                                    } else {
                                        removedNodes.add(oldN)
                                    }
                                }

                                val addedList = ArrayList<DesiredClusterMarker>()
                                val animInNodes = ArrayList<ClusterRenderNode>()
                                val animOutNodes = ArrayList<ClusterRenderNode>()
                                val currentRefNodes = ArrayList<ClusterRenderNode>()

                                    orbitAnimJob?.cancel()
                                    orbitAnimJob = null
                                    lastOrbitSolveSig = ""
                                    for (spec in desired) {
                                        val reused = oldBySig[spec.sig]
                                        val reusedNode = oldNodeBySig[spec.sig]
                                        if (reused != null && reusedNode != null) {
                                            runCatching {
                                                reused.marker.zIndex = spec.zIndex
                                                reused.marker.position = spec.pos
                                            }
                                            photoClusterMarkers.add(reused.marker)
                                            markerKeys[reused.marker] = spec.firstKey
                                            markerInfos[reused.marker] = MarkerHitEntry(
                                                marker = reused.marker,
                                                key = spec.firstKey,
                                                position = spec.pos,
                                                zIndex = spec.zIndex,
                                                order = markerOrderRef[0]++,
                                                widthPx = spec.hitWidthPx,
                                                heightPx = spec.hitHeightPx,
                                                anchorY = spec.hitAnchorY
                                            )
                                            activeClusterEntries.add(reused.copy(pos = spec.pos, memberKeys = spec.memberKeys))
                                            val node = ClusterRenderNode(
                                                sig = spec.sig,
                                                key = spec.firstKey,
                                                memberKeys = spec.memberKeys,
                                                zIndex = spec.zIndex,
                                                fromPos = spec.pos,
                                                toPos = spec.pos,
                                                curPos = spec.pos,
                                                card = spec.card,
                                                showAnchorDot = spec.showAnchorDot,
                                                anchorArgb = spec.anchorArgb,
                                                stemGapPx = spec.stemGapPx,
                                                startAlpha = 1f,
                                                curAlpha = 1f,
                                                startScale = 1f,
                                                curScale = 1f,
                                                fadingOut = false,
                                                orbitInitialized = reusedNode.orbitInitialized,
                                                needsAvoidance = reusedNode.needsAvoidance,
                                                startOffsetX = reusedNode.curOffsetX,
                                                startOffsetY = reusedNode.curOffsetY,
                                                curOffsetX = reusedNode.curOffsetX,
                                                curOffsetY = reusedNode.curOffsetY,
                                                targetOffsetX = reusedNode.targetOffsetX,
                                                targetOffsetY = reusedNode.targetOffsetY
                                            )
                                            renderClusterNodes.add(node)
                                            if (spec.isCoreRef) currentRefNodes.add(node)
                                        } else {
                                            addedList.add(spec)
                                            val parentNode = if (animateTransition) {
                                                removedNodes.firstOrNull { old -> old.memberKeys.any { it in spec.memberKeys } }
                                            } else null
                                            val startPos = parentNode?.curPos ?: spec.pos
                                            val isSplitSlide = parentNode != null
                                            val startAlpha = if (animateTransition) {
                                                if (isSplitSlide) 0.15f else 0f
                                            } else 1f
                                            val startScale = if (animateTransition) {
                                                if (isSplitSlide) 0.84f else 0.90f
                                            } else 1f
                                            val optsCopy = spec.opts.position(spec.pos)
                                            map.addMarker(optsCopy)?.let { m ->
                                                runCatching { m.isInfoWindowEnable = false }
                                                photoClusterMarkers.add(m)
                                                markerKeys[m] = spec.firstKey
                                                markerInfos[m] = MarkerHitEntry(
                                                    marker = m,
                                                    key = spec.firstKey,
                                                    position = spec.pos,
                                                    zIndex = spec.zIndex,
                                                    order = markerOrderRef[0]++,
                                                    widthPx = spec.hitWidthPx,
                                                    heightPx = spec.hitHeightPx,
                                                    anchorY = spec.hitAnchorY
                                                )
                                                activeClusterEntries.add(
                                                    ClusterMarkerEntry(
                                                        marker = m,
                                                        sig = spec.sig,
                                                        pos = spec.pos,
                                                        memberKeys = spec.memberKeys
                                                    )
                                                )
                                            }
                                            val inheritedOrbit = parentNode != null && parentNode.orbitInitialized
                                            val restOy = -spec.card.cardHeightPx * 0.5f
                                            val node = ClusterRenderNode(
                                                sig = spec.sig,
                                                key = spec.firstKey,
                                                memberKeys = spec.memberKeys,
                                                zIndex = spec.zIndex,
                                                fromPos = startPos,
                                                toPos = spec.pos,
                                                curPos = startPos,
                                                card = spec.card,
                                                showAnchorDot = spec.showAnchorDot,
                                                anchorArgb = spec.anchorArgb,
                                                stemGapPx = spec.stemGapPx,
                                                startAlpha = startAlpha,
                                                curAlpha = startAlpha,
                                                startScale = startScale,
                                                curScale = startScale,
                                                fadingOut = false,
                                                orbitInitialized = inheritedOrbit,
                                                needsAvoidance = parentNode?.needsAvoidance ?: false,
                                                startOffsetX = parentNode?.curOffsetX ?: 0f,
                                                startOffsetY = parentNode?.curOffsetY ?: restOy,
                                                curOffsetX = parentNode?.curOffsetX ?: 0f,
                                                curOffsetY = parentNode?.curOffsetY ?: restOy,
                                                targetOffsetX = parentNode?.curOffsetX ?: 0f,
                                                targetOffsetY = parentNode?.curOffsetY ?: restOy
                                            )
                                            renderClusterNodes.add(node)
                                            if (spec.isCoreRef) currentRefNodes.add(node)
                                            if (animateTransition) {
                                                animInNodes.add(node)
                                            }
                                        }
                                    }

                                    for (old in removedEntries) {
                                        runCatching { old.marker.remove() }
                                    }
                                    if (animateTransition) {
                                        for (oldN in removedNodes) {
                                            val mergedTarget = addedList.firstOrNull { a ->
                                                a.memberKeys.any { it in oldN.memberKeys }
                                            }
                                            val outNode = ClusterRenderNode(
                                                sig = oldN.sig,
                                                key = oldN.key,
                                                memberKeys = oldN.memberKeys,
                                                zIndex = oldN.zIndex - 0.5f,
                                                fromPos = oldN.curPos,
                                                toPos = mergedTarget?.pos ?: oldN.curPos,
                                                curPos = oldN.curPos,
                                                card = oldN.card,
                                                showAnchorDot = oldN.showAnchorDot,
                                                anchorArgb = oldN.anchorArgb,
                                                stemGapPx = oldN.stemGapPx,
                                                startAlpha = oldN.curAlpha,
                                                curAlpha = oldN.curAlpha,
                                                startScale = oldN.curScale,
                                                curScale = oldN.curScale,
                                                fadingOut = true,
                                                orbitInitialized = oldN.orbitInitialized,
                                                needsAvoidance = oldN.needsAvoidance,
                                                startOffsetX = oldN.curOffsetX,
                                                startOffsetY = oldN.curOffsetY,
                                                curOffsetX = oldN.curOffsetX,
                                                curOffsetY = oldN.curOffsetY,
                                                targetOffsetX = oldN.curOffsetX,
                                                targetOffsetY = oldN.curOffsetY
                                            )
                                            renderClusterNodes.add(outNode)
                                            animOutNodes.add(outNode)
                                        }
                                    }

                                renderClusterNodes.sortBy { it.zIndex }
                                rebuildTrackBindings(currentRefNodes)
                                latestMap[0]?.let { syncOverlayProjection(it) }

                                if (animInNodes.isNotEmpty() || animOutNodes.isNotEmpty()) {
                                    clusterAnimJob = scope.launch {
                                        val durSec = 0.22f
                                        var startNs = 0L
                                        while (true) {
                                            var done = false
                                            withFrameNanos { now ->
                                                if (startNs == 0L) startNs = now
                                                val raw = (((now - startNs) / 1_000_000_000f) / durSec).coerceIn(0f, 1f)
                                                val inv = 1f - raw
                                                val ease = 1f - inv * inv * inv
                                                for (n in animInNodes) {
                                                    n.curAlpha = n.startAlpha + (1f - n.startAlpha) * ease
                                                    n.curScale = n.startScale + (1f - n.startScale) * ease
                                                    n.curPos = if (n.fromPos.latitude != n.toPos.latitude || n.fromPos.longitude != n.toPos.longitude) {
                                                        LatLng(
                                                            n.fromPos.latitude + (n.toPos.latitude - n.fromPos.latitude) * ease,
                                                            n.fromPos.longitude + (n.toPos.longitude - n.fromPos.longitude) * ease
                                                        )
                                                    } else n.toPos
                                                }
                                                for (o in animOutNodes) {
                                                    o.curAlpha = o.startAlpha * (1f - ease)
                                                    o.curScale = o.startScale + (0.85f - o.startScale) * ease
                                                    o.curPos = if (o.fromPos.latitude != o.toPos.latitude || o.fromPos.longitude != o.toPos.longitude) {
                                                        LatLng(
                                                            o.fromPos.latitude + (o.toPos.latitude - o.fromPos.latitude) * ease,
                                                            o.fromPos.longitude + (o.toPos.longitude - o.fromPos.longitude) * ease
                                                        )
                                                    } else o.toPos
                                                }
                                                latestMap[0]?.let { syncOverlayProjection(it) }
                                                done = raw >= 1f
                                            }
                                            if (done) break
                                        }
                                        renderClusterNodes.removeAll { it.fadingOut }
                                        for (n in animInNodes) {
                                            n.curAlpha = 1f
                                            n.curScale = 1f
                                            n.curPos = n.toPos
                                        }
                                        latestMap[0]?.let { syncOverlayProjection(it) }
                                        clusterAnimJob = null
                                    }
                                }
                            }
                            if (drawnStructureKey == structureKey &&
                                drawnKey != print &&
                                trail.none() &&
                                dots.isNullOrEmpty()
                            ) {
                                drawnKey = print
                                syncClusterMarkersInPlace(animateTransition = true)
                                syncOverlayProjection(map)
                            } else if (drawnKey != print) {
                                runCatching {
                                    latestMap[0] = map
                                    fun syncClusterCellForMap() {
                                        if (!trail.none() || !dots.isNullOrEmpty()) return
                                        val nextCell = clusterCellMetersForScale(
                                            runCatching { map.scalePerPixel }.getOrNull(),
                                            markerPx
                                        )
                                        if (nextCell != clusterCellMeters) {
                                            clusterCellMeters = nextCell
                                        }
                                    }
                                    map.setOnMapLoadedListener {
                                        loaded = true
                                        MapCore.loadedOnce = true
                                        step(prefs, "loaded")
                                        prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                                        runCatching { map.setMapTextZIndex(2) }
                                        syncClusterCellForMap()
                                        syncOverlayProjection(map)
                                    }
                                    map.uiSettings.isZoomControlsEnabled = false
                                    map.uiSettings.isScaleControlsEnabled = true
                                    map.uiSettings.isCompassEnabled = true
                                    // 从这一页出去再回来（点参考图看详情的典型路径）时，
                                    // 整个 MapStage 重新组合、remember 全丢。镜头按 key 记着：
                                    // 还是同一张就还原，不然用户刚调好的缩放平移会被 fit 冲掉。
                                    val restored = MapCameraMemo.key == camKey &&
                                        MapCameraMemo.center != null
                                    if (restored) {
                                        runCatching {
                                            val curCam = map.cameraPosition
                                            val memoCenter = MapCameraMemo.center!!
                                            val movedMeters = if (curCam != null) {
                                                Geo.distanceMeters(
                                                    GeoPoint(curCam.target.latitude, curCam.target.longitude),
                                                    GeoPoint(memoCenter.latitude, memoCenter.longitude)
                                                )
                                            } else Double.MAX_VALUE
                                            if (curCam == null ||
                                                movedMeters > 1.0 ||
                                                kotlin.math.abs(curCam.zoom - MapCameraMemo.zoom) > 0.05f
                                            ) {
                                                map.moveCamera(
                                                    CameraUpdateFactory.newLatLngZoom(
                                                        memoCenter,
                                                        MapCameraMemo.zoom
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    fun syncTrailScaleForZoom(zoom: Float, updateStopIcons: Boolean) {
                                        if (trailLineStates.isNotEmpty()) {
                                            val nextBrokenDp = trailBrokenDpForZoom(zoom)
                                            if (nextBrokenDp != currentTrailBrokenDp[0]) {
                                                currentTrailBrokenDp[0] = nextBrokenDp
                                                val nextSolidDp = trailSolidDpForZoom(zoom)
                                                val brokenPx = with(density) { nextBrokenDp.dp.toPx() }
                                                val solidPx = with(density) { nextSolidDp.dp.toPx() }
                                                val haloPx = with(density) { (nextSolidDp + 2.5f).dp.toPx() }
                                                trailLineStates.forEach { ls ->
                                                    runCatching {
                                                        if (ls.continuous) {
                                                            ls.halo?.width = haloPx
                                                            ls.poly.width = solidPx
                                                        } else {
                                                            ls.poly.width = brokenPx
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (!updateStopIcons || trailStopStates.isEmpty()) return
                                        val nextDp = trailStopDpForZoom(zoom)
                                        if (nextDp == currentTrailStopDp[0]) return
                                        currentTrailStopDp[0] = nextDp
                                        val nextPx = with(density) { nextDp.dp.roundToPx() }
                                        val showCount = nextDp >= 18
                                        trailStopStates.forEach { st ->
                                            val badgeCount = if (showCount && st.count > 1) st.count else 0
                                            val cacheKey = (st.color.toLong() shl 32) or ((nextPx.toLong() and 0xFFFFL) shl 16) or (badgeCount.toLong() and 0xFFFFL)
                                            val desc = stopIconCache[cacheKey]
                                                ?: stopMarkerIcon(st.color, st.count, nextPx, showCount)?.also {
                                                    stopIconCache[cacheKey] = it
                                                }
                                            desc?.let { runCatching { st.marker.setIcon(it) } }
                                            markerInfos[st.marker]?.let { info ->
                                                markerInfos[st.marker] = info.copy(
                                                    widthPx = nextPx.toFloat(),
                                                    heightPx = nextPx.toFloat()
                                                )
                                            }
                                        }
                                    }
                                    // 每次停手记一份，供下次回来复原；拖拽/缩放过程实时投影屏幕坐标同步覆盖层并平滑合并/拆分重合缩略图
                                    map.setOnCameraChangeListener(
                                        object : AMap.OnCameraChangeListener {
                                            override fun onCameraChange(p: CameraPosition?) {
                                                val z = p?.zoom ?: return
                                                syncTrailScaleForZoom(z, updateStopIcons = false)
                                                syncOverlayProjection(map)
                                                syncClusterCellForMap()
                                            }

                                            override fun onCameraChangeFinish(p: CameraPosition?) {
                                                val c = p ?: return
                                                MapCameraMemo.key = camKey
                                                MapCameraMemo.center = c.target
                                                MapCameraMemo.zoom = c.zoom
                                                syncTrailScaleForZoom(c.zoom, updateStopIcons = true)
                                                syncOverlayProjection(map)
                                                syncClusterCellForMap()
                                            }
                                        }
                                    )
                                    // 复用同一个 MapView 时要清掉上一页留下的 marker 和点击回调
                                    clusterAnimJob?.cancel()
                                    clusterAnimJob = null
                                    orbitAnimJob?.cancel()
                                    orbitAnimJob = null
                                    lastOrbitSolveSig = ""
                                    isPinDragging = false
                                    fadingOutClusterMarkers.clear()
                                    activeClusterEntries.clear()
                                    renderClusterNodes.clear()
                                    activeTrackBindings.clear()
                                    activeTrackLatLngs.clear()
                                    nativePulseTrack.clear()
                                    map.clear()
                                    markerKeys.clear()
                                    markerInfos.clear()
                                    photoClusterMarkers.clear()
                                    markerOrderRef[0] = 0
                                    fun resolveTopMarkerKey(clicked: Marker): String? {
                                        val proj = runCatching { map.projection }.getOrNull()
                                        val freshTap = lastMapTouch[0]?.takeIf {
                                            SystemClock.uptimeMillis() - lastMapTouchMs[0] <= 1_500L
                                        }
                                        if (proj == null || freshTap == null || markerInfos.isEmpty()) {
                                            return if (trail.none()) null else markerKeys[clicked]
                                        }
                                        val boxes = if (trail.none() && renderClusterNodes.isNotEmpty()) {
                                            renderClusterNodes.mapIndexedNotNull { idx, node ->
                                                if (node.fadingOut || !node.hasScreen) return@mapIndexedNotNull null
                                                MarkerHitBox(
                                                    key = node.key,
                                                    screenX = node.screenX + node.curOffsetX,
                                                    screenY = node.screenY + node.curOffsetY,
                                                    zIndex = node.zIndex,
                                                    order = idx,
                                                    widthPx = node.card.widthPx,
                                                    heightPx = node.card.cardHeightPx,
                                                    anchorY = 0.5f
                                                )
                                            }
                                        } else {
                                            markerInfos.values.mapNotNull { info ->
                                                val scr = runCatching { proj.toScreenLocation(info.position) }.getOrNull()
                                                    ?: return@mapNotNull null
                                                MarkerHitBox(
                                                    key = info.key,
                                                    screenX = scr.x.toFloat(),
                                                    screenY = scr.y.toFloat(),
                                                    zIndex = info.zIndex,
                                                    order = info.order,
                                                    widthPx = info.widthPx,
                                                    heightPx = info.heightPx,
                                                    anchorY = info.anchorY
                                                )
                                            }
                                        }
                                        val bestKey = pickTopmostMarkerKey(
                                            candidates = boxes,
                                            tapX = freshTap.x,
                                            tapY = freshTap.y,
                                            allowSlop = !trail.none()
                                        )
                                        if (bestKey != null) {
                                            markerInfos.values.firstOrNull { it.key == bestKey }?.marker?.let { topM ->
                                                runCatching { topM.setToTop() }
                                            }
                                            return bestKey
                                        }
                                        return null
                                    }
                                    runCatching {
                                        map.setOnMapTouchListener { ev ->
                                            if (ev != null && (
                                                    ev.actionMasked == MotionEvent.ACTION_DOWN ||
                                                    ev.actionMasked == MotionEvent.ACTION_UP
                                                )
                                            ) {
                                                lastMapTouch[0] = PointF(ev.x, ev.y)
                                                lastMapTouchMs[0] = SystemClock.uptimeMillis()
                                            }
                                        }
                                    }
                                    activeTrackLatLngs.clear()
                                    activeExcludeNodes.clear()
                                    pinGeoRef[0] = null
                                    trailStopStates.clear()
                                    trailLineStates.clear()
                                    inferCircle = null
                                    inferMarker = null
                                    // 上一页可能是核对页（marker 点击会打开照片，针还能拖），
                                    // 残留的回调会让落点/选点模式的针也变成「点了就跳走」。
                                    // 核对页自己会在下面的分支里重新设回来。
                                    runCatching { map.setOnMarkerClickListener(null) }
                                    runCatching { map.setOnMarkerDragListener(null) }
                                    when {
                                        // 地图足迹：线按拍摄时间连；同一小片区域只留一个停留点。
                                        // 时间或距离过长的段画成虚线 —— 照片只记录「何时、在哪」，
                                        // 中间怎么走的没人知道，画实线等于替用户编了一段路。
                                        !trail.none() -> {
                                            map.setOnMapClickListener(null)
                                            // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                            map.setOnPOIClickListener(null)
                                            // 点停留点 = 打开那一处的第一张照片
                                            if (onOpenPhoto != null) {
                                                map.setOnMarkerClickListener { marker ->
                                                    val key = resolveTopMarkerKey(marker)
                                                    if (key != null) {
                                                        onOpenPhoto.invoke(key)
                                                        true
                                                    } else {
                                                        false
                                                    }
                                                }
                                            }
                                            val b = LatLngBounds.Builder()
                                            fun ll(p: GeoPoint): LatLng {
                                                val g = Geo.wgs84ToGcj02(p)
                                                return LatLng(g.lat, g.lon)
                                            }
                                            // 先把镜头对好：这一步只有纯 Kotlin 的建框 + 一次 moveCamera，
                                            // 很便宜，所以跟着地图一起做 —— 于是转场进行中，
                                            // 用户看到的就已经是"这一趟行程那片区域"的基础地图。
                                            trail?.legs?.forEach { leg ->
                                                b.include(ll(leg.from.wgs))
                                                b.include(ll(leg.to.wgs))
                                            }
                                            val stops = trail?.stops.orEmpty()
                                            stops.forEach { b.include(ll(it.wgs)) }
                                            // 一条航线常常横跨几天、几百公里，交给 fitOrZoom 判断级别
                                            if (!restored) fitOrZoom(map, b, target)

                                            // 线、点这些"图层"留到 [overlayMs] 之后再画：
                                            // 转场时先把基础地图铺上，停稳后再动它们，动画就不会被 JNI 拖住。
                                            // 注意先把指纹记下来再退出，否则下一次重组会反复重进这段。
                                            if (!overlayReady) {
                                                drawnKey = print
                                                return@runCatching
                                            }

                                            // 取消上一轮尚未完成的渐进绘制任务，防止重画后误改新图层
                                            growJob?.cancel()
                                            growJob = null

                                            // 统一使用有向虚线连接相邻点，不再区分连续实线与断开虚线
                                            val legs = trail?.legs.orEmpty()
                                            val runSpecs = ArrayList<TrailRunBuilder>()
                                            legs.forEach { leg ->
                                                val a = ll(leg.from.wgs)
                                                val z = ll(leg.to.wgs)
                                                val segW = kotlin.math.sqrt(leg.meters.coerceAtLeast(20.0))
                                                val cur = runSpecs.lastOrNull()
                                                if (cur != null &&
                                                    cur.pts.last().latitude == a.latitude &&
                                                    cur.pts.last().longitude == a.longitude
                                                ) {
                                                    cur.pts.add(z)
                                                    cur.segWeights.add(segW)
                                                } else {
                                                    runSpecs.add(
                                                        TrailRunBuilder(
                                                            continuous = false,
                                                            pts = mutableListOf(a, z),
                                                            segWeights = mutableListOf(segW)
                                                        )
                                                    )
                                                }
                                            }

                                            // 始终保留弯曲平滑曲线以减少折线重合，大图适度降低细分步数兼顾性能
                                            val subSteps = when {
                                                legs.size <= 30 -> 10
                                                legs.size <= 90 -> 6
                                                else -> 4
                                            }
                                            runSpecs.forEach { spec ->
                                                val (smoothPts, smoothWeights) = smoothTrailRun(
                                                    rawPts = ArrayList(spec.pts),
                                                    rawWeights = ArrayList(spec.segWeights),
                                                    subdivisionsPerLeg = subSteps
                                                )
                                                if (smoothPts.size >= 2 && smoothWeights.size == smoothPts.size - 1) {
                                                    spec.pts.clear()
                                                    spec.pts.addAll(smoothPts)
                                                    spec.segWeights.clear()
                                                    spec.segWeights.addAll(smoothWeights)
                                                }
                                            }

                                            // 计算每段顶点和各停留点在全局时间线 [0f, 1f] 上的归一化进度
                                            val totalW = runSpecs.sumOf { it.segWeights.sum() }.coerceAtLeast(1.0)
                                            var accW = 0.0
                                            val vertTimelines = ArrayList<FloatArray>(runSpecs.size)
                                            for (spec in runSpecs) {
                                                if (spec.pts.isEmpty()) {
                                                    vertTimelines.add(FloatArray(0))
                                                    continue
                                                }
                                                val vt = FloatArray(spec.pts.size)
                                                vt[0] = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                for (k in spec.segWeights.indices) {
                                                    accW += spec.segWeights[k]
                                                    if (k + 1 < vt.size) {
                                                        vt[k + 1] = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                    }
                                                }
                                                vertTimelines.add(vt)
                                            }
                                            val photoTriggerT = HashMap<String, Float>(legs.size * 2 + 2)
                                            accW = 0.0
                                            for (leg in legs) {
                                                val t0 = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                accW += kotlin.math.sqrt(leg.meters.coerceAtLeast(20.0))
                                                val t1 = (accW / totalW).toFloat().coerceIn(0f, 1f)
                                                photoTriggerT.putIfAbsent(leg.from.key, t0)
                                                photoTriggerT.putIfAbsent(leg.to.key, t1)
                                            }

                                            val trailCellMeters = if (stops.size > 40) {
                                                clusterCellMetersForScale(
                                                    runCatching { map.scalePerPixel }.getOrNull(),
                                                    stopMarkerPx,
                                                    defaultMeters = 500.0
                                                )
                                            } else 0.0
                                            val clusteredStops = clusterTrailStops(stops, trailCellMeters)
                                            val grow = !grewOnce
                                            val initZoom = map.cameraPosition?.zoom ?: 10f
                                            val initStopDp = trailStopDpForZoom(initZoom)
                                            currentTrailStopDp[0] = initStopDp
                                            val initStopPx = with(density) { initStopDp.dp.roundToPx() }
                                            val initShowCount = initStopDp >= 18
                                            val initBrokenDp = trailBrokenDpForZoom(initZoom)
                                            val initSolidDp = trailSolidDpForZoom(initZoom)
                                            currentTrailBrokenDp[0] = initBrokenDp
                                            val initBrokenPx = with(density) { initBrokenDp.dp.toPx() }
                                            val initSolidPx = with(density) { initSolidDp.dp.toPx() }
                                            val initHaloPx = with(density) { (initSolidDp + 2.5f).dp.toPx() }

                                            fun addStopMarker(cs: TrailStopCluster, alpha: Float): Marker? {
                                                val pos = ll(cs.wgs)
                                                val color = when {
                                                    clusteredStops.size == 1 -> STOP_MID
                                                    cs.isStart -> STOP_START
                                                    cs.isEnd -> STOP_END
                                                    else -> STOP_MID
                                                }
                                                val curDp = currentTrailStopDp[0]
                                                val curPx = with(density) { curDp.dp.roundToPx() }
                                                val z = (if (cs.isStart || cs.isEnd) 4f else 3f) + cs.stopIndex * 0.001f
                                                val opts = MarkerOptions()
                                                    .position(pos)
                                                    .title(cs.title)
                                                    .snippet(cs.snippet)
                                                    .zIndex(z)
                                                    .alpha(alpha)
                                                    .anchor(0.5f, 0.5f)
                                                val showCount = curDp >= 18
                                                val badgeCount = if (showCount && cs.totalPhotos > 1) cs.totalPhotos else 0
                                                val cacheKey = (color.toLong() shl 32) or ((curPx.toLong() and 0xFFFFL) shl 16) or (badgeCount.toLong() and 0xFFFFL)
                                                val iconDesc = stopIconCache[cacheKey]
                                                    ?: stopMarkerIcon(color, cs.totalPhotos, curPx, showCount)?.also {
                                                        stopIconCache[cacheKey] = it
                                                    }
                                                iconDesc?.let { opts.icon(it) }
                                                val m = map.addMarker(opts)
                                                if (m != null) {
                                                    runCatching { m.isInfoWindowEnable = false }
                                                    markerKeys[m] = cs.firstPhotoKey
                                                    markerInfos[m] = MarkerHitEntry(
                                                        marker = m,
                                                        key = cs.firstPhotoKey,
                                                        position = pos,
                                                        zIndex = z,
                                                        order = markerOrderRef[0]++,
                                                        widthPx = curPx.toFloat(),
                                                        heightPx = curPx.toFloat(),
                                                        anchorY = 0.5f
                                                    )
                                                    trailStopStates.add(TrailStopState(m, color, cs.totalPhotos))
                                                }
                                                return m
                                            }

                                            val animatedRuns = ArrayList<TrailGrowRun>(runSpecs.size)
                                            runSpecs.forEachIndexed { idx, spec ->
                                                val pts = spec.pts
                                                if (pts.size < 2) return@forEachIndexed
                                                val initPts = if (grow) listOf(pts[0], pts[0]) else ArrayList(pts)
                                                val color = if (spec.continuous) LEG_SOLID else LEG_BROKEN
                                                val width = if (spec.continuous) initSolidPx else initBrokenPx
                                                val halo = if (spec.continuous) {
                                                    map.addPolyline(
                                                        PolylineOptions().addAll(initPts)
                                                            .color(LEG_SOLID_HALO)
                                                            .width(initHaloPx)
                                                            .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                                                            .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                                                            .visible(!grow)
                                                            .zIndex(0.2f)
                                                    )
                                                } else null
                                                val opts = PolylineOptions().addAll(initPts)
                                                    .color(color)
                                                    .width(width)
                                                    .lineCapType(PolylineOptions.LineCapType.LineCapRound)
                                                    .lineJoinType(PolylineOptions.LineJoinType.LineJoinRound)
                                                    .visible(!grow)
                                                    .zIndex(if (spec.continuous) 0.4f else 0.3f)
                                                if (!spec.continuous) {
                                                    val triTex = triangleDashTexture()
                                                    if (triTex != null) {
                                                        opts.setUseTexture(true)
                                                            .setCustomTexture(triTex)
                                                    } else {
                                                        opts.setDottedLine(true)
                                                            .setDottedLineType(PolylineOptions.DOTTEDLINE_TYPE_SQUARE)
                                                    }
                                                }
                                                val poly = map.addPolyline(opts)
                                                trailLineStates.add(TrailLineState(poly, halo, spec.continuous))
                                                if (grow) {
                                                    animatedRuns.add(
                                                        TrailGrowRun(
                                                            pts = pts,
                                                            vertT = vertTimelines[idx],
                                                            poly = poly,
                                                            halo = halo
                                                        )
                                                    )
                                                }
                                            }

                                            if (grow && (animatedRuns.isNotEmpty() || clusteredStops.isNotEmpty())) {
                                                val stopTriggers = FloatArray(clusteredStops.size) { i ->
                                                    val cs = clusteredStops[i]
                                                    if (cs.stopIndex == 0) 0f
                                                    else stops[cs.stopIndex].photos.mapNotNull { photoTriggerT[it.key] }.minOrNull()
                                                        ?: (i.toFloat() / clusteredStops.lastIndex.coerceAtLeast(1))
                                                }
                                                val stopOrder = clusteredStops.indices.sortedBy { stopTriggers[it] }
                                                val fadeStops = ArrayList<Pair<Marker, Float>>(clusteredStops.size)
                                                var nextStopPtr = 0
                                                while (nextStopPtr < stopOrder.size && stopTriggers[stopOrder[nextStopPtr]] <= 0.001f) {
                                                    val idx = stopOrder[nextStopPtr++]
                                                    addStopMarker(clusteredStops[idx], alpha = 0f)?.let { m ->
                                                        fadeStops.add(m to 0f)
                                                    }
                                                }
                                                val drawDurSec = (0.72f + runSpecs.size * 0.04f + stops.size * 0.008f)
                                                    .coerceIn(0.8f, 1.35f)
                                                val fadeSec = 0.16f
                                                growJob = scope.launch {
                                                    var startNs = 0L
                                                    while (true) {
                                                        var doneAll = false
                                                        withFrameNanos { now ->
                                                            if (startNs == 0L) startNs = now
                                                            val elapsed = (now - startNs) / 1_000_000_000f
                                                            val raw = (elapsed / drawDurSec).coerceIn(0f, 1f)
                                                            val p = raw * raw * (3f - 2f * raw)
                                                            for (run in animatedRuns) {
                                                                val s0 = run.vertT.first()
                                                                val s1 = run.vertT.last()
                                                                if (p <= s0) continue
                                                                if (p >= s1) {
                                                                    if (!run.completed) {
                                                                        val fullPts = ArrayList(run.pts)
                                                                        runCatching {
                                                                            run.halo?.apply {
                                                                                points = fullPts
                                                                                isVisible = true
                                                                            }
                                                                            run.poly.apply {
                                                                                points = fullPts
                                                                                isVisible = true
                                                                            }
                                                                        }
                                                                        run.completed = true
                                                                    }
                                                                    continue
                                                                }
                                                                val vt = run.vertT
                                                                var seg = 0
                                                                while (seg + 1 < vt.size && vt[seg + 1] < p) seg++
                                                                val tA = vt[seg]
                                                                val tB = vt[(seg + 1).coerceAtMost(vt.lastIndex)]
                                                                val frac = if (tB > tA) ((p - tA) / (tB - tA)).coerceIn(0f, 1f) else 1f
                                                                val aPt = run.pts[seg]
                                                                val bPt = run.pts[(seg + 1).coerceAtMost(run.pts.lastIndex)]
                                                                val tip = LatLng(
                                                                    aPt.latitude + (bPt.latitude - aPt.latitude) * frac,
                                                                    aPt.longitude + (bPt.longitude - aPt.longitude) * frac
                                                                )
                                                                val subPts = ArrayList<LatLng>(seg + 2)
                                                                for (k in 0..seg) subPts.add(run.pts[k])
                                                                subPts.add(tip)
                                                                runCatching {
                                                                    run.halo?.apply {
                                                                        points = subPts
                                                                        isVisible = true
                                                                    }
                                                                    run.poly.apply {
                                                                        points = subPts
                                                                        isVisible = true
                                                                    }
                                                                }
                                                            }
                                                            while (nextStopPtr < stopOrder.size && stopTriggers[stopOrder[nextStopPtr]] <= p) {
                                                                val idx = stopOrder[nextStopPtr++]
                                                                addStopMarker(clusteredStops[idx], alpha = 0f)?.let { m ->
                                                                    fadeStops.add(m to elapsed)
                                                                }
                                                            }
                                                            val fadeIter = fadeStops.iterator()
                                                            while (fadeIter.hasNext()) {
                                                                val (m, tAppear) = fadeIter.next()
                                                                val a = ((elapsed - tAppear) / fadeSec).coerceIn(0f, 1f)
                                                                runCatching { m.alpha = a }
                                                                if (a >= 1f) fadeIter.remove()
                                                            }
                                                            doneAll = raw >= 1f && nextStopPtr >= stopOrder.size && fadeStops.isEmpty()
                                                        }
                                                        if (doneAll) break
                                                    }
                                                }
                                            } else {
                                                // 重画或大图跳过生长动画时直接一次性补齐停留点
                                                if (initStopPx > 0 && initShowCount == (initStopDp >= 18)) {
                                                    clusteredStops.forEach { cs -> addStopMarker(cs, alpha = 1f) }
                                                }
                                            }
                                            if (grow) grewOnce = true
                                        }

                                        // 落点预览：一处一个标记，视野收到「全部点都在屏幕里」
                                        !dots.isNullOrEmpty() -> {
                                            map.setOnMapClickListener(null)
                                            // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                            map.setOnPOIClickListener(null)
                                            val b = LatLngBounds.Builder()
                                            dots.forEach { d ->
                                                val g = Geo.wgs84ToGcj02(d.wgs)
                                                val ll = LatLng(g.lat, g.lon)
                                                b.include(ll)
                                                map.addMarker(
                                                    MarkerOptions()
                                                        .position(ll)
                                                        .title(d.title)
                                                        .snippet(d.snippet)
                                                )
                                            }
                                            // 复原过镜头就别再 fit：否则等于把用户的缩放重置了
                                            if (!restored) fitOrZoom(map, b, target)
                                        }

                                        // 逐张核对：只画这一张参考的几张照片 + 插值走廊 + 推断落点。
                                        // 参考点来自 Fix.refs（plan 自己记下的），实/虚来自 Fix.verdict，
                                        // 和「真正写不写」同源，不会出现图上一套、写入另一套。
                                        picking != null || (evidence != null && !evidence.isEmpty) -> {
                                            val ev = evidence ?: emptyEvidence(picking?.name)
                                            // 选择位置模式：点地图任意一处就落一个点（转成 WGS-84 存）
                                            if (picking != null) {
                                                val toWgs: (LatLng) -> GeoPoint = { latLng ->
                                                    Geo.gcj02ToWgs84(
                                                        GeoPoint(latLng.latitude, latLng.longitude)
                                                    )
                                                }
                                                map.setOnMapClickListener { latLng ->
                                                    pinBubbleOpen = false
                                                    selectedRefCluster = null
                                                    picking.onPoint(toWgs(latLng))
                                                }
                                                // 点到「建筑名 / 地点名」这类 POI 时，高德**不会**回调 onMapClick，
                                                // 只回调 POI 点击 —— 不接这个监听，表现就是"点了没反应"。
                                                // 低缩放级别下这些标签又大又密，所以感觉是"不放大就点不动"。
                                                map.setOnPOIClickListener { poi ->
                                                    pinBubbleOpen = false
                                                    selectedRefCluster = null
                                                    poi?.coordinate?.let { picking.onPoint(toWgs(it)) }
                                                }
                                            } else {
                                                map.setOnMapClickListener {
                                                    pinBubbleOpen = false
                                                    selectedRefCluster = null
                                                }
                                                // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                                map.setOnPOIClickListener(null)
                                            }
                                            // 点红针切换内置 Compose 气泡；点选缩略图簇则在底部展开复用预览卡（不直接跳走）
                                            map.setOnMarkerClickListener { marker ->
                                                if (marker == inferMarker) {
                                                    selectedRefCluster = null
                                                    pinBubbleOpen = !pinBubbleOpen
                                                    true
                                                } else {
                                                    pinBubbleOpen = false
                                                    val key = resolveTopMarkerKey(marker)
                                                    val clickedCluster = if (key != null) {
                                                        (refClusters + contextRefClusters + pinNearbyClusters)
                                                            .firstOrNull { cl -> cl.refs.firstOrNull()?.key == key }
                                                    } else null
                                                    if (clickedCluster != null) {
                                                        selectedRefCluster = clickedCluster
                                                        true
                                                    } else if (key != null && onOpenPhoto != null) {
                                                        onOpenPhoto.invoke(key)
                                                        true
                                                    } else if (marker in markerKeys) {
                                                        true
                                                    } else {
                                                        false
                                                    }
                                                }
                                            }
                                            val b = LatLngBounds.Builder()
                                            // 拖拽已由 Compose Initial 手势接管，禁用 AMap 原生 marker 拖拽以免抢占失败
                                            map.setOnMarkerDragListener(null)
                                            fun ll(p: GeoPoint): LatLng {
                                                val g = Geo.wgs84ToGcj02(p)
                                                return LatLng(g.lat, g.lon)
                                            }
                                            val pickAt = picking?.current
                                            val inf = ev.inferred
                                            val drawAt: GeoPoint? = pickAt ?: inf?.wgs
                                            val c = ev.corridor
                                            if (c != null) {
                                                val a = ll(c.from)
                                                val z = ll(c.to)
                                                // 藏参考照片时也把走廊收起来（端点都看不见了，线留着只会乱），
                                                // 但照样算进视野：来回切开关，镜头不会跳
                                                b.include(a)
                                                b.include(z)
                                                if (!hideRefs) {
                                                    val tColor = when (c.kind) {
                                                        GpsEvidence.CorridorKind.AUTO -> androidx.compose.ui.graphics.Color(0xFF00C46B)
                                                        GpsEvidence.CorridorKind.LOW -> androidx.compose.ui.graphics.Color(0xFFE68A00)
                                                        GpsEvidence.CorridorKind.NONE -> androidx.compose.ui.graphics.Color(0xFF7B8594)
                                                    }
                                                    overlayTrackColor = tColor
                                                    overlayTrackColorArgb = tColor.toArgb()
                                                    activeTrackLatLngs.add(a)
                                                    activeTrackLatLngs.add(z)
                                                }
                                            } else if (ev.refs.size >= 2 && !hideRefs) {
                                                // 停留簇共享有多张核心参考图时，采用极简扁平绿 + 脉冲光波 + 切线箭头连线
                                                val ordered = ev.refs.sortedBy { it.epochSeconds ?: Long.MAX_VALUE }
                                                var lastWgs: GeoPoint? = null
                                                ordered.forEach { ref ->
                                                    if (lastWgs == null || Geo.distanceMeters(lastWgs!!, ref.wgs) >= 1.0) {
                                                        activeTrackLatLngs.add(ll(ref.wgs))
                                                        lastWgs = ref.wgs
                                                    }
                                                }
                                                val tColor = androidx.compose.ui.graphics.Color(0xFF00C46B)
                                                overlayTrackColor = tColor
                                                overlayTrackColorArgb = tColor.toArgb()
                                            }
                                            // 外围参考图与核心参考图照常纳入视野计算，标记本身交给 syncClusterMarkersInPlace 增量渲染
                                            val modifyMode = picking?.isModify == true
                                            val hasPrimaryFocus = ev.corridor != null || (!modifyMode && refClusters.isNotEmpty()) || drawAt != null
                                            val focusAnchorWgs: GeoPoint? = drawAt ?: ev.refs.firstOrNull()?.wgs
                                            if (modifyMode) {
                                                if (showNearby && pinNearbyClusters.isNotEmpty()) {
                                                    pinNearbyClusters.forEach { cl ->
                                                        val pos = ll(cl.wgs)
                                                        val withinLocalView = focusAnchorWgs == null ||
                                                            Geo.distanceMeters(focusAnchorWgs, cl.wgs) <= 5_000.0
                                                        if (withinLocalView) b.include(pos)
                                                    }
                                                }
                                            } else {
                                                contextRefClusters.forEach { cl ->
                                                    val pos = ll(cl.wgs)
                                                    val withinLocalView = focusAnchorWgs == null ||
                                                        Geo.distanceMeters(focusAnchorWgs, cl.wgs) <= 5_000.0
                                                    if (!hasPrimaryFocus && withinLocalView) b.include(pos)
                                                }
                                                refClusters.forEach { cl ->
                                                    b.include(ll(cl.wgs))
                                                }
                                            }
                                            // 选择位置模式下，用户点出来/拖出来的位置优先于自动推断值；
                                            // 没有参考照片但用户点了，也要能把针画出来
                                            if (drawAt != null) {
                                                val pos = ll(drawAt)
                                                b.include(pos)
                                                // 被推断的这张**不画缩略图**：它和参考照片常常落在
                                                // 同一小片区域，几个小图叠在一起谁也看不清。
                                                // 这里用纯色坐标针，位置关系一眼就明；
                                                // 缩略图只留给参考照片 —— 它们才是判断依据。
                                                // 目标定位针：视觉由 Compose MapTeardropPin 在 Layer 3 统一渲染，AMap 保留针尖底端 (0.5, 1.0) 对齐的透明拖拽与点击热区
                                                val pinIcon = transparentRectIcon(redPinWPx, redPinHPx)
                                                val bubbleTitle = when {
                                                    inf != null && inf.wgs == drawAt -> inf.title
                                                    modifyMode && picking?.auto == drawAt -> "当前位置"
                                                    else -> "手动位置"
                                                }
                                                val bubbleSnippet = if (inf != null && inf.wgs == drawAt) inf.snippet else Geo.format(drawAt)
                                                val mOpts = MarkerOptions()
                                                    .position(pos)
                                                    .title(bubbleTitle)
                                                    .snippet(bubbleSnippet)
                                                    .draggable(false)
                                                    .zIndex(10f)
                                                if (pinIcon != null) {
                                                    mOpts.icon(pinIcon).anchor(0.5f, 1.0f)
                                                } else {
                                                    mOpts.alpha(0f).anchor(0.5f, 1.0f)
                                                }
                                                inferMarker = map.addMarker(mOpts)?.also { im ->
                                                    runCatching { im.isInfoWindowEnable = false }
                                                }
                                                pinGeoRef[0] = pos
                                                pinBubbleTitle = bubbleTitle
                                                pinBubbleSnippet = bubbleSnippet
                                                activeExcludeNodes.add(
                                                    ExcludeNodeSpec(
                                                        pos = pos,
                                                        widthPx = redPinWPx.toFloat(),
                                                        heightPx = redPinWPx.toFloat(),
                                                        cornerPx = redPinWPx * 0.5f,
                                                        offsetYPx = redPinHPx * 0.54f,
                                                        isPin = true
                                                    )
                                                )
                                                // 手动定了位置之后，「算法误差」这个概念就不适用了
                                                val acc = if (picking != null) null else inf?.accuracyMeters
                                                if (acc != null && acc > 0.0) {
                                                    inferCircle = runCatching {
                                                        map.addCircle(
                                                            CircleOptions()
                                                                .center(pos)
                                                                .radius(acc)
                                                                .strokeColor(0x801B7F4B.toInt())
                                                                .strokeWidth(1.5f)
                                                                .fillColor(0x181B7F4B.toInt())
                                                                .zIndex(0.15f)
                                                        )
                                                    }.getOrNull()
                                                }
                                            }
                                            syncClusterMarkersInPlace(animateTransition = false)
                                            if (modifyMode) {
                                                syncNearbyCameraForMap(
                                                    map = map,
                                                    boundsBuilder = b,
                                                    target = target,
                                                    anchorWgs = focusAnchorWgs ?: start,
                                                    showNearby = showNearby,
                                                    rawNearbyCount = nearbyRefs.size,
                                                    nearbyClusters = pinNearbyClusters,
                                                    restored = restored,
                                                    camReady = pickCamReady,
                                                    prevShowNearby = pinPrevShowNearby,
                                                    prevRawCount = pinPrevRawCount,
                                                    preNearbyCamera = preNearbyCamera
                                                )
                                            } else if (!restored && !pickCamReady[0]) {
                                                // 参考点常常挤在一小片（同一地点几十张），
                                                // 直接 fit 会被 SDK 顶到最大级别 —— 交给 fitOrZoom 判断
                                                pickCamReady[0] = true
                                                fitOrZoom(map, b, target)
                                            }
                                            syncClusterCellForMap()
                                            syncOverlayProjection(map)
                                        }

                                        else -> {
                                            if (pickingMode) {
                                                // 选点模式：点哪取哪。取下来的仍是 GCJ-02，出去之前要转回 WGS-84
                                                map.setOnMapClickListener { ll ->
                                                    val wgs = Geo.gcj02ToWgs84(
                                                        GeoPoint(ll.latitude, ll.longitude)
                                                    )
                                                    picked = wgs
                                                    val pos = LatLng(ll.latitude, ll.longitude)
                                                    val m = markerObj
                                                    if (m == null) {
                                                        val pinIcon = redPinIcon(redPinWPx, redPinHPx)
                                                        val mOpts = MarkerOptions()
                                                            .position(pos)
                                                            .title("选中的位置")
                                                            .zIndex(10f)
                                                        if (pinIcon != null) {
                                                            mOpts.icon(pinIcon).anchor(0.5f, 0.94f)
                                                        } else {
                                                            mOpts.icon(
                                                                BitmapDescriptorFactory.defaultMarker(
                                                                    BitmapDescriptorFactory.HUE_RED
                                                                )
                                                            )
                                                        }
                                                        markerObj = map.addMarker(mOpts)
                                                    } else {
                                                        m.position = pos
                                                    }
                                                }
                                            } else {
                                                map.setOnMapClickListener(null)
                                                // 同一个 MapView 一直复用，POI 监听不清就会留着上一页的回调
                                                map.setOnPOIClickListener(null)
                                            }
                                            if (!pickingMode) {
                                                map.setOnMarkerClickListener { marker ->
                                                    if (marker == inferMarker) {
                                                        selectedRefCluster = null
                                                        pinBubbleOpen = !pinBubbleOpen
                                                        true
                                                    } else {
                                                        pinBubbleOpen = false
                                                        val key = resolveTopMarkerKey(marker)
                                                        val clickedCluster = if (key != null) {
                                                            (refClusters + contextRefClusters + pinNearbyClusters)
                                                                .firstOrNull { cl -> cl.refs.firstOrNull()?.key == key }
                                                        } else null
                                                        if (clickedCluster != null) {
                                                            selectedRefCluster = clickedCluster
                                                            true
                                                        } else if (key != null && onOpenPhoto != null) {
                                                            onOpenPhoto.invoke(key)
                                                            true
                                                        } else if (marker in markerKeys) {
                                                            true
                                                        } else {
                                                            false
                                                        }
                                                    }
                                                }
                                            }
                                            val b = LatLngBounds.Builder()
                                            b.include(target)
                                            if (showNearby && pin != null && pinNearbyClusters.isNotEmpty()) {
                                                pinNearbyClusters.forEach { cl ->
                                                    val gc = Geo.wgs84ToGcj02(cl.wgs)
                                                    val pos = LatLng(gc.lat, gc.lon)
                                                    if (Geo.distanceMeters(start, cl.wgs) <= 5_000.0) {
                                                        b.include(pos)
                                                    }
                                                }
                                            }
                                            val useComposePin = !pickingMode
                                            val isPinPhotoCard = pin != null && !pickingMode
                                            val photoPinPx = with(density) { 54.dp.roundToPx() }
                                            if (isPinPhotoCard) {
                                                activeExcludeNodes.add(
                                                    ExcludeNodeSpec(
                                                        pos = target,
                                                        widthPx = photoPinPx.toFloat(),
                                                        heightPx = photoPinPx.toFloat(),
                                                        cornerPx = with(density) { 10.dp.toPx() },
                                                        offsetYPx = 0f,
                                                        isPin = true
                                                    )
                                                )
                                            }
                                            syncClusterMarkersInPlace(animateTransition = false)
                                            val pinIcon = when {
                                                isPinPhotoCard -> transparentRectIcon(photoPinPx, photoPinPx)
                                                useComposePin -> transparentRectIcon(redPinWPx, redPinHPx)
                                                else -> redPinIcon(redPinWPx, redPinHPx)
                                            }
                                            val pinOpts = MarkerOptions()
                                                .position(target)
                                                .title(pin?.label ?: "推测位置")
                                                .snippet(Geo.format(start))
                                                .zIndex(10f)
                                            if (pinIcon != null) {
                                                pinOpts.icon(pinIcon).anchor(
                                                    0.5f,
                                                    when {
                                                        isPinPhotoCard -> 0.5f
                                                        useComposePin -> 1.0f
                                                        else -> 0.94f
                                                    }
                                                )
                                            } else if (!useComposePin) {
                                                pinOpts.icon(
                                                    BitmapDescriptorFactory.defaultMarker(
                                                        BitmapDescriptorFactory.HUE_RED
                                                    )
                                                )
                                            } else {
                                                pinOpts.alpha(0f).anchor(0.5f, if (isPinPhotoCard) 0.5f else 1.0f)
                                            }
                                            val m = map.addMarker(pinOpts)
                                            if (pickingMode) markerObj = m
                                            if (isPinPhotoCard) {
                                                inferMarker = m
                                                pinBubbleTitle = "拍摄位置"
                                                pinBubbleSnippet = Geo.format(start)
                                            }
                                            if (useComposePin) pinGeoRef[0] = target
                                            syncNearbyCameraForMap(
                                                map = map,
                                                boundsBuilder = b,
                                                target = target,
                                                anchorWgs = start,
                                                showNearby = showNearby,
                                                rawNearbyCount = nearbyRefs.size,
                                                nearbyClusters = pinNearbyClusters,
                                                restored = restored,
                                                camReady = pinCamReady,
                                                prevShowNearby = pinPrevShowNearby,
                                                prevRawCount = pinPrevRawCount,
                                                preNearbyCamera = preNearbyCamera
                                            )
                                            syncClusterCellForMap()
                                            syncOverlayProjection(map)
                                        }
                                    }
                                }.onFailure {
                                    Log.w(TAG, "map setup failed", it)
                                    failure = "地图加载失败，请稍后重试"
                                }
                                lastRenderedClusterCell[0] = clusterCellMeters
                                drawnStructureKey = structureKey
                                drawnKey = print
                                prepared = true
                                // 首次创建与图层初始化均已安全返回：清掉创建期崩溃保护标记，
                                // 避免离线或未等到 onMapLoaded 时退出被误判为上次闪退。
                                prefs.edit().putBoolean(KEY_INFLIGHT, false).apply()
                            } else if (trail.none() && dots.isNullOrEmpty() && lastRenderedClusterCell[0] != clusterCellMeters) {
                                // 仅缩放引起合并半径细化/合并：就地平滑差量过渡缩略图标记，绝不清屏、绝不重置镜头
                                lastRenderedClusterCell[0] = clusterCellMeters
                                syncClusterMarkersInPlace(animateTransition = true)
                                syncOverlayProjection(map)
                            }
                            map.mapType = when {
                                sat -> AMap.MAP_TYPE_SATELLITE
                                isDarkMap -> AMap.MAP_TYPE_NIGHT
                                else -> AMap.MAP_TYPE_NORMAL
                            }
                            runCatching { map.setMapTextZIndex(2) }
                        }
                    )
}
