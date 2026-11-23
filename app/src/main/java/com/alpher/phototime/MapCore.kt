package com.alpher.phototime

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.amap.api.maps.MapView
import com.amap.api.maps.MapsInitializer

/**
 * 进程内**唯一**的那个高德 MapView。
 *
 * ## 为什么不是「进页面创建、出页面 onDestroy」
 *
 * 这是这一块唯一真正难的地方，值得写清楚。
 *
 * 高德 3D 地图引擎是**进程级单例**（内部持有共享的 GL 上下文和渲染线程）。
 * 按「进页面 `MapView(ctx)` + `onCreate`，出页面 `onDestroy`」的写法，第一次正常，
 * **第二次打开地图会直接闪退**，而且：
 *
 * - 崩在 JNI 里（SIGSEGV），不经过 Java 异常机制，
 *   `Thread.setDefaultUncaughtExceptionHandler` **收不到** —— 所以「没有任何崩溃记录」；
 * - Compose 的页面不是 Activity，`onDestroy` 是在 Activity 仍处于 RESUMED、
 *   View 还挂在窗口上时被调用的，和官方示例（Activity 结束时顺带销毁）时序完全不同。
 *
 * 换句话说：**症状「第一次能开、第二次闪退、没有日志」三件事同时出现，
 * 基本只能指向原生层 + 创建/销毁时序**，而不是 key（key 错是白屏，不会崩）。
 *
 * ## 现在的策略
 *
 * 整个进程只创建一次，之后页面进出只做「挂上 / 摘下 + onResume / onPause」，
 * **组件本身不销毁**。这样第二次打开地图时根本没有创建动作，
 * 那个崩溃点在结构上就不存在了。
 *
 * 唯一会销毁的场合是宿主 Activity 换了一个（重建），此时旧实例的 Context 已经作废，
 * 只能按「先 pause、再摘父、最后 destroy」的顺序释放 —— 且此时 View 已经不在窗口上，
 * 是最安全的销毁时机。
 */
object MapCore {

    private var mapView: MapView? = null
    private var resumed = false
    private var host: Activity? = null

    /** 建过一次就失败了：不再反复尝试，避免「点一次崩一次」 */
    var broken: Boolean = false
        private set

    /**
     * 这个实例有没有出过一次图。
     *
     * 复用时 MapView 早就在渲染了，`setOnMapLoadedListener` 不会再回调；
     * 页面如果还按「等回调」来判断，9 秒后就会误报「地图没出图 / key 不对」。
     */
    var loadedOnce: Boolean = false

    /** 当前实例，可能为 null */
    val current: MapView?
        get() = mapView

    /** 用来判断某个 View 是不是当前这个实例 —— 释放之后不能再碰 AMap */
    fun isCurrent(v: View?): Boolean = v != null && v === mapView

    /**
     * 取出唯一实例，没有就创建。
     *
     * 注意顺序：`updatePrivacyShow` / `updatePrivacyAgree` 必须在**创建之前**，
     * 且整个创建过程都可能抛（so 没加载、key 非法），异常交给调用方显示。
     */
    fun obtain(ctx: Context, activity: Activity?): MapView? {
        if (broken) return null

        val existing = mapView
        if (existing != null && (activity == null || host === activity)) {
            // 复用：先从上一个父容器摘干净，否则 Compose 重新挂载时会
            // 因为 "already has a parent" 抛 IllegalStateException
            detach(existing)
            return existing
        }
        // 宿主变了（Activity 被重建）：旧实例的 Context 已经作废，只能销毁重建
        if (existing != null) destroy()

        var built: MapView? = null
        val err = runCatching {
            MapsInitializer.updatePrivacyShow(ctx, true, true)
            MapsInitializer.updatePrivacyAgree(ctx, true)
            val mv = MapView(ctx)
            built = mv
            mv.onCreate(null)
        }.exceptionOrNull()

        if (err != null) {
            // onCreate 抛了：这个实例是半初始化状态，留着下次复用必崩，就地丢掉
            built?.let { runCatching { it.onDestroy() } }
            broken = true
            throw err
        }

        val mv = built ?: return null
        mapView = mv
        host = activity
        resumed = false
        loadedOnce = false
        detach(mv)
        return mv
    }

    fun resume() {
        val v = mapView ?: return
        if (resumed) return
        runCatching { v.onResume() }
        resumed = true
    }

    fun pause() {
        val v = mapView ?: return
        if (!resumed) return
        runCatching { v.onPause() }
        resumed = false
    }

    /** 从窗口上摘下来，但不销毁 —— 下次进来还能接着用 */
    fun detach() {
        mapView?.let { detach(it) }
    }

    private fun detach(v: View) {
        runCatching { (v.parent as? ViewGroup)?.removeView(v) }
    }

    /**
     * 真正释放。只在宿主 Activity 结束（`isFinishing`）或换了宿主时调用。
     *
     * 顺序有讲究：先 `onPause` 停掉渲染，再摘父容器，最后 `onDestroy`。
     * 直接对还挂在窗口上的 MapView 调 `onDestroy` 是原生崩溃的经典来源。
     */
    fun destroy() {
        val v = mapView ?: return
        pause()
        detach(v)
        runCatching { v.onDestroy() }
        mapView = null
        host = null
        resumed = false
        loadedOnce = false
    }
}
