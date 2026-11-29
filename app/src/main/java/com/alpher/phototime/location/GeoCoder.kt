package com.alpher.phototime.location

import android.content.Context
import android.content.SharedPreferences
import com.alpher.phototime.model.Geo
import com.alpher.phototime.model.GeoPoint
import com.amap.api.maps.MapsInitializer
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.geocoder.GeocodeResult
import com.amap.api.services.geocoder.GeocodeSearch
import com.amap.api.services.geocoder.RegeocodeAddress
import com.amap.api.services.geocoder.RegeocodeQuery
import com.amap.api.services.geocoder.RegeocodeResult
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 经纬度 → 地名（高德逆地理编码）。
 *
 * 详情页的「地点」那一行用。要点：
 *
 * - **照片里存的是 WGS-84，高德要 GCJ-02**，必须先换算，否则地名偏一个街区。
 * - 隐私合规接口要在创建 [GeocodeSearch] 之前调一次。地图页在 [MapCore] 里也调，
 *   但用户可能不打开地图、直接进详情页，所以这里自己兜一次（幂等）。
 * - 同一个位置会被反复问（翻页、进出详情页），按四舍五入到 ~10 米的键缓存；
 *   同一个键的并发请求合并成一次网络调用。
 * - 高德是异步回调、也没有取消接口；用 [withTimeout] 兜底，避免没回调时协程永远挂着。
 */
object GeoCoder {

    /** 位置 → 地名（进程内）。失败/超时返回 null，调用方据此显示占位文案。 */
    private val cache = ConcurrentHashMap<String, String>()
    private val pending = ConcurrentHashMap<String, MutableList<(String?) -> Unit>>()
    @Volatile
    private var privacyDone = false

    /**
     * 落盘的同一份缓存。
     *
     * 内存缓存只活一个进程 —— 以前每次冷启动都会把看过的地名重新问一遍高德（还占配额）。
     * 地名是**不会变的地理事实**，按同样的 ~10 米格点 key 存下来，下次直接命中。
     * 用 SharedPreferences 而不是数据库：几条到几千条、只按 key 取，够用且零成本。
     */
    private const val PREFS = "geo_names"
    private const val MAX_ENTRIES = 4000
    @Volatile
    private var prefs: SharedPreferences? = null

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .also { prefs = it }

    /** 仅同步查询内存与本地缓存中的地名（不发起网络请求），供快滑浮卡等同步场景使用 */
    fun peek(ctx: Context, wgs: GeoPoint): String? {
        if (!wgs.isValid) return null
        val key = keyOf(wgs)
        cache[key]?.let { return it }
        return prefsOf(ctx).getString(key, null)?.also { cache[key] = it }
    }

    suspend fun resolve(ctx: Context, wgs: GeoPoint): String? {
        if (!wgs.isValid) return null
        val key = keyOf(wgs)
        cache[key]?.let { return it }
        // 磁盘命中：冷启动后翻到老照片也不再发请求
        prefsOf(ctx).getString(key, null)?.let {
            cache[key] = it
            return it
        }
        // 用 withTimeoutOrNull：超时返回 null 而不是抛 TimeoutCancellationException，
        // 免得把它当成错误冒到 LaunchedEffect 顶层（那会连带吞掉同协程里别的 effect）。
        return withTimeoutOrNull(8_000) {
            suspendCancellableCoroutine<String?> { cont ->
                val waiters = pending.getOrPut(key) { CopyOnWriteArrayList() }
                waiters.add { name -> if (cont.isActive) cont.resume(name) }
                // 第一个到的人发起真正的请求，后来者只挂回调
                if (waiters.size == 1) start(ctx, wgs, key)
            }
        }
    }

    private fun keyOf(wgs: GeoPoint): String =
        "${Math.round(wgs.lat * 10_000)},${Math.round(wgs.lon * 10_000)}"

    private fun start(ctx: Context, wgs: GeoPoint, key: String) {
        try {
            if (!privacyDone) {
                val app = ctx.applicationContext
                MapsInitializer.updatePrivacyShow(app, true, true)
                MapsInitializer.updatePrivacyAgree(app, true)
                privacyDone = true
            }
            val search = GeocodeSearch(ctx.applicationContext)
            val gcj = Geo.wgs84ToGcj02(wgs)
            val query = RegeocodeQuery(
                LatLonPoint(gcj.lat, gcj.lon),
                100f,
                GeocodeSearch.AMAP
            )
            search.setOnGeocodeSearchListener(object : GeocodeSearch.OnGeocodeSearchListener {
                override fun onRegeocodeSearched(result: RegeocodeResult?, rCode: Int) {
                    val name = if (rCode == 1000 && result != null) {
                        formatName(result.regeocodeAddress)
                    } else null
                    finish(key, name)
                }

                override fun onGeocodeSearched(result: GeocodeResult?, rCode: Int) {
                    finish(key, null)
                }
            })
            search.getFromLocationAsyn(query)
        } catch (t: Throwable) {
            // key 非法 / so 没加载 / 没网 —— 一律当作「地点未知」，绝不让详情页崩
            finish(key, null)
        }
    }

    private fun finish(key: String, name: String?) {
        if (!name.isNullOrBlank()) {
            cache[key] = name
            prefs?.let { p ->
                // 超量就整份清掉重来：地名可重建，不值得为淘汰算法写一套 LRU
                if (p.all.size > MAX_ENTRIES) p.edit().clear().apply()
                p.edit().putString(key, name).apply()
            }
        }
        pending.remove(key)?.forEach { it(name) }
    }

    /**
     * 从逆地理结果里挑一个**短**地名。纯函数，方便单测。
     *
     * 顺序：最近的 POI（「故宫博物院」）→ 小区/楼宇 → 省市区县街道拼接。
     * 只给 POI 会不知道在哪，所以前面拼上行政区；行政区本身够短时直接用它。
     */
    internal fun formatName(addr: RegeocodeAddress?): String? {
        if (addr == null) return null
        fun String?.nz(): String? = this?.takeIf { it.isNotBlank() }

        val cityOrProvince = addr.city.nz() ?: addr.province.nz()
        val area = listOf(cityOrProvince, addr.district.nz(), addr.township.nz())
            .filterNotNull().distinct().joinToString("")
        val detail = listOf(
            addr.pois?.firstOrNull()?.title.nz(),
            addr.neighborhood.nz(),
            addr.building.nz()
        ).firstNotNullOfOrNull { it }

        return when {
            !detail.isNullOrBlank() && area.isNotBlank() && area != detail -> "$area · $detail"
            area.isNotBlank() -> area
            !detail.isNullOrBlank() -> detail
            else -> addr.formatAddress.nz()
        }
    }
}
