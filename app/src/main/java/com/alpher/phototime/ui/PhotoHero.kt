package com.alpher.phototime.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.alpher.phototime.ImageLoader
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 缩略图 / 详情页照片的屏幕矩形登记处。
 *
 * ## 为什么不用 Compose 的共享元素（`SharedTransitionLayout` + `sharedElement`）
 *
 * 试过，但它接管的是**整块光箱**：详情页那张 `Image` 是 `fillMaxSize()` 加 `graphicsLayer`
 * 变换画出来的，它节点的布局尺寸永远是整块光箱，于是"共享的那张图"实际上是
 * 光箱那么大的一个矩形在缩放 —— 返回时看起来就是整块画面弹一下，而不是照片缩回格子。
 * 而要让节点尺寸等于"照片实际显示区域"，就得把渲染方式从纯变换改成按尺寸布局，
 * 那正是之前反复调试掉的那套手感（旋转、缩放、跟手全靠变换）。
 *
 * 所以这里走一条更直接的路：**自己记两端的屏幕矩形，自己补间**。
 * 详情页和网格只负责把矩形报上来，动画由一个浮在最上层的覆盖层完成，
 * 中间那段（缩略图那一格 → 照片在灯箱里的位置）连裁切方式都是可控的。
 */
object HeroRects {

    /** 网格里每一格的屏幕矩形 —— 进场时的起点、退场时的落点 */
    val thumbs = mutableStateMapOf<String, Rect>()

}

/** 一次「缩略图 ⇄ 整屏照片」的补间：[from] 处缩放到 [to] 处 */
data class HeroRun(
    val path: String,
    val from: Rect,
    val to: Rect,
    /** 照片当前的方向（0/90/180/270）。hero 里要按同样的角度画，否则和落点对不上 */
    val rotation: Int
)

/** hero 动画时长。和页面淡入淡出同一量级，长一点才能看清"它飞过去了" */
const val HERO_MS = 320

/**
 * 照片飞跃覆盖层。
 *
 * 画在所有页面之上，**不拦截触摸**（Box 默认不消费事件）。
 * 进场时它从缩略图那一格长到照片在灯箱里的位置，退场时反过来缩回那一格；
 * 与此同时详情页自己那张照片是隐藏的（见 PhotoPage 的 `hidden` 参数），
 * 所以全程只有一张照片在动，不存在"两份照片叠在一起"。
 *
 * 用 `ContentScale.Crop` 画：起点是方形格子（缩略图本来就是裁切填满），
 * 终点是照片自己的矩形（比例一致，等于没裁），中间平滑过渡。
 */
@Composable
fun PhotoHero(run: HeroRun?, onEnd: () -> Unit) {
    if (run == null) return
    val progress = remember(run) { Animatable(0f) }
    var bmp by remember(run.path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(run.path) {
        bmp = ImageLoader.load(run.path, ImageLoader.PREVIEW_PX)
    }
    LaunchedEffect(run) {
        if (run.from == run.to) {
            // 目标矩形还没量出来（详情页刚组合、位图还在解）：先停在起点别动，
            // 等上层把 `to` 补上，那时这个 LaunchedEffect 会因为 run 变了而重来。
            // 兜底 0.6s：万一一直没量出来，至少要把覆盖层撤掉，别挡着界面。
            delay(600)
            onEnd()
        } else {
            progress.animateTo(1f, tween(HERO_MS, easing = FastOutSlowInEasing))
            onEnd()
        }
    }

    val t = progress.value
    val r = lerpRect(run.from, run.to, t)
    if (r.width <= 1f || r.height <= 1f) return

    val density = LocalDensity.current
    val w = with(density) { r.width.toDp() }
    val h = with(density) { r.height.toDp() }
    // 90°/270° 时先按"转之前的宽高"摆一个框，转过来正好铺满外层
    val quarter = run.rotation % 180 != 0
    val innerW = if (quarter) h else w
    val innerH = if (quarter) w else h

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                .size(w, h)
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(innerW, innerH)
                    .graphicsLayer { rotationZ = run.rotation.toFloat() }
            ) {
                bmp?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpRect(a: Rect, b: Rect, t: Float): Rect = Rect(
    lerp(a.left, b.left, t),
    lerp(a.top, b.top, t),
    lerp(a.right, b.right, t),
    lerp(a.bottom, b.bottom, t)
)
