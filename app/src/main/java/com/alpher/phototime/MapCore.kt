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
 * ## 为什么连 `onDestroy()` 都不调（2026-11 的真机墓碑）
 *
 * 之前"退出应用时"还会 `MapView.onDestroy()`，结果在 Android 16 上偶发原生崩溃：
 *
 * ```
 * Abort message: 'Pointer tag for 0x74339169f0 was truncated'
 * signal 6 (SIGABRT) in tid GLThread
 *   #01 free
 *   #02..#12 libAMapSDK_MAP_v9_8_3.so
 *      ← 栈上是 GL 线程里的 destroySurface
 * ```
 *
 * 这不是 Java 层能 catch 的东西：SDK 的原生代码把一个带 tag 的指针截断后又拿去 `free()`，
 * bionic 的 tagged-pointer 检查直接 abort。销毁路径只有这一处会走进去，索性**不销毁**：
 * 进程内只留这一个实例，页面进出只 pause + detach，退出应用也一样。
 * 进程结束时系统会把这些内存一起收走，代价只是"常驻期间多留一个 MapView"，
 * 换来的是这条崩溃路径彻底不存在。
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
     * 现在有没有**活着的页面**在用它。
     *
     * 地图页 → 地图页（位置选点 → 拍摄位置）时，上一页在转场结束前还没销毁，
     * 新页如果这时就 `obtain` 过来，surface 会在"整页被平移"的那一帧建出来，
     * 底部就留一条黑边。有了这个标记，新页可以等上一页放手之后再挂。
     */
    val hasOwner: Boolean
        get() = owner != null

    /** 使用权凭据：谁最后 `claim`，谁就是主人 */
    private var owner: Any? = null

    /**
     * 挂回窗口时补一次 `onResume`。
     *
     * 只在实例上注册一次：以前是每个页面在 `AndroidView.factory` 里各加一个匿名监听，
     * 页面来回进出会不断累积（View 一直活着，监听不会自己消失），新加的还绑住了那一帧的组合状态。
     */
    private val attachWatcher = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            // 挂回窗口这一刻才调：之前调不会重建 GL 表面，却会把 resumed 提前置 true
            resume()
        }

        override fun onViewDetachedFromWindow(v: View) = Unit
    }

    /**
     * 认领这一份 MapView。
     *
     * 页面一挂上就认领，之后**别的页面被销毁时不会再把它的渲染暂停掉** ——
     * 之前"位置选点 → 拍摄位置"会黑一块，就是因为上一页在 `onDispose` 里
     * 无条件 `pause()`，把新页刚唤醒的地图又按停了：地图不再重绘，
     * 那条没被 surface 覆盖的带子就一直是黑的，直到重新进页面。
     *
     * 只用「已经 attach」时才唤醒：factory 里调用时 View 还没进窗口，
     * 这时 `onResume()` 不重建表面，却会把 `resumed` 置成 true，
     * 等真正 attach 时那次 onResume 就成了空操作 —— 表面重建了、视口还是旧的那套。
     */
    fun claim(token: Any, activity: Activity?) {
        owner = token
        host = activity
        if (mapView?.isAttachedToWindow == true) resume()
    }

    /** 只有还是主人时才释放：已经被新页面接管的，什么都不做 */
    fun releaseIfOwner(token: Any) {
        if (owner !== token) return
        owner = null
        pause()
        detach()
    }

    /**
     * 这个凭据现在是不是主人。
     *
     * 用于「视口自检」这类**会持续几百毫秒**的后台动作：一旦页面离场、使用权交给下一页，
     * 旧页的循环必须立刻停 —— 否则它会在新页上继续 `moveCamera`，把镜头拽回旧位置。
     */
    fun isOwner(token: Any): Boolean = owner === token

    /**
     * 取出唯一实例，没有就创建。
     *
     * 注意顺序：`updatePrivacyShow` / `updatePrivacyAgree` 必须在**创建之前**，
     * 且整个创建过程都可能抛（so 没加载、key 非法），异常交给调用方显示。
     */
    fun obtain(ctx: Context, activity: Activity?): MapView? {
        if (broken) return null

        val existing = mapView
        // 一律复用，**不再销毁重建**：销毁要走 SDK 的原生销毁路径（见类注释里的墓碑），
        // 而重建一个实例又要重新加载 so、重新建 GL 线程，得不偿失。
        // 宿主 Activity 被重建时 Context 确实旧了，但同一个 app、同一套主题，实际无碍。
        if (existing != null) {
            // 从上一个父容器摘干净，否则 Compose 重新挂载时会
            // 因为 "already has a parent" 抛 IllegalStateException
            //
            // 摘之前先 pause：地图页 → 地图页（选点 ⇄ 拍摄位置）会把同一个 View
            // 搬到另一个窗口，SurfaceView 的 surface 随之销毁重建。若 `resumed` 还是 true，
            // 新窗口 attach 时那次 `resume()` 直接返回，SDK 不会按新表面重设视口 ——
            // 底部那条没被 buffer 覆盖的带子就一直黑着。先停一次，让 attach 后的 onResume 真跑。
            pause()
            detach(existing)
            host = activity
            return existing
        }
        var built: MapView? = null
        val err = runCatching {
            MapsInitializer.updatePrivacyShow(ctx, true, true)
            MapsInitializer.updatePrivacyAgree(ctx, true)
            val mv = MapView(ctx)
            built = mv
            mv.onCreate(null)
        }.exceptionOrNull()

        if (err != null) {
            // onCreate 抛了：这个实例是半初始化状态，留着下次复用必崩，就地丢掉。
            // 同样不调 onDestroy —— 半初始化的实例走销毁路径更危险。
            broken = true
            throw err
        }

        val mv = built ?: return null
        mapView = mv
        host = activity
        resumed = false
        loadedOnce = false
        detach(mv)
        // 挂回窗口时补 onResume：只在这里注册一次，页面进出不再各加一遍
        mv.addOnAttachStateChangeListener(attachWatcher)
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

    /**
     * 让渲染线程按**当前 surface 尺寸**重来一遍。
     *
     * 地图页之间搬家时（位置选点 ⇄ 拍摄位置），SurfaceView 的表面会以新尺寸重建，
     * 但 GL 线程如果一直在跑，它记着的仍是**上一页**的视口 —— 上一页底栏更高、地图更矮，
     * 所以底部空出来的那条正好等于"上一个页面底栏的高度"，而且怎么拖都不会补上。
     *
     * `onPause` + `onResume` 会让渲染线程停一次、再按新表面重新设视口。
     * 代价是短暂一帧空白，所以调用方要保证这时遮罩还盖着。
     */
    fun restart() {
        pause()
        resume()
    }

    /** 从窗口上摘下来，但不销毁 —— 下次进来还能接着用 */
    fun detach() {
        mapView?.let { detach(it) }
    }

    private fun detach(v: View) {
        runCatching { (v.parent as? ViewGroup)?.removeView(v) }
    }

    /**
     * 页面退出 / 应用退出：停渲染、从窗口摘下。
     *
     * **刻意不调用 `MapView.onDestroy()`** —— 理由见类注释里的原生崩溃墓碑，
     * 那是 SDK 在 Android 16 tagged-pointer 下的 bug，我们只能在调用侧绕开。
     */
    fun sleep() {
        pause()
        detach()
    }
}
