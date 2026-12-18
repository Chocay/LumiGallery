package com.alpher.lumigallery.location

import android.content.Context
import android.content.SharedPreferences
import com.alpher.lumigallery.model.Geo
import com.alpher.lumigallery.model.GeoPoint
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.model.LatLng
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.route.BusRouteResult
import com.amap.api.services.route.DriveRouteResult
import com.amap.api.services.route.RideRouteResult
import com.amap.api.services.route.RouteSearch
import com.amap.api.services.route.WalkRouteResult
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 利用已集成的高德 `search:9.7.1` [RouteSearch]，按需把离散停留点之间的移动路线吸附到真实公路/步行道。
 *
 * - 短于 3 km 用步行规划，3 km ~ 500 km 用驾车规划，> 500 km 不规划（由调用方保留弧形飞线）；
 * - 规划结果按起止点格点缓存到内存 + SharedPreferences，二次打开秒出，不重复消耗配额；
 * - 离线/失败/超时静默返回 null，优雅退回弧线，绝不阻塞页面或报错打扰用户。
 */
object RoadRoutePlanner {

    private const val PREFS_NAME = "trail_road_routes"
    private const val MAX_DISK_ENTRIES = 180
    private const val WALK_MAX_METERS = 3_000.0
    private val memCache = ConcurrentHashMap<String, List<LatLng>>()
    @Volatile
    private var prefs: SharedPreferences? = null
    @Volatile
    private var privacyDone = false

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .also { prefs = it }

    /** 返回从 [fromWgs] 到 [toWgs] 的贴路 GCJ-02 顶点列表；失败/超距返回 null */
    suspend fun planLegGcj(
        ctx: Context,
        fromWgs: GeoPoint,
        toWgs: GeoPoint
    ): List<LatLng>? {
        if (!TrailGeometry.shouldPlanRoadLeg(fromWgs, toWgs)) return null
        val distMeters = Geo.distanceMeters(fromWgs, toWgs)
        val isWalk = distMeters <= WALK_MAX_METERS
        val key = cacheKey(fromWgs, toWgs, isWalk)
        memCache[key]?.let { return it }
        readDisk(ctx, key)?.let {
            memCache[key] = it
            return it
        }

        val fromGcj = Geo.wgs84ToGcj02(fromWgs)
        val toGcj = Geo.wgs84ToGcj02(toWgs)
        val pts = queryAmap(ctx, fromGcj, toGcj, isWalk) ?: return null
        if (pts.size < 2) return null
        val simplified = decimateLatLngs(pts, maxPoints = 140)
        memCache[key] = simplified
        writeDisk(ctx, key, simplified)
        return simplified
    }

    private suspend fun queryAmap(
        ctx: Context,
        fromGcj: GeoPoint,
        toGcj: GeoPoint,
        walk: Boolean
    ): List<LatLng>? {
        val appCtx = ctx.applicationContext
        if (!privacyDone) {
            runCatching {
                MapsInitializer.updatePrivacyShow(appCtx, true, true)
                MapsInitializer.updatePrivacyAgree(appCtx, true)
                privacyDone = true
            }
        }
        val search = runCatching { RouteSearch(appCtx) }.getOrNull() ?: return null
        val fromTo = RouteSearch.FromAndTo(
            LatLonPoint(fromGcj.lat, fromGcj.lon),
            LatLonPoint(toGcj.lat, toGcj.lon)
        )
        return withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine<List<LatLng>?> { cont ->
                search.setRouteSearchListener(object : RouteSearch.OnRouteSearchListener {
                    override fun onBusRouteSearched(result: BusRouteResult?, code: Int) = Unit
                    override fun onRideRouteSearched(result: RideRouteResult?, code: Int) = Unit

                    override fun onWalkRouteSearched(result: WalkRouteResult?, code: Int) {
                        if (!cont.isActive) return
                        if (code != 1000) {
                            cont.resume(null)
                            return
                        }
                        val path = result?.paths?.firstOrNull()
                        val pts = ArrayList<LatLng>()
                        path?.steps?.forEach { step ->
                            step.polyline?.forEach { p ->
                                pts.add(LatLng(p.latitude, p.longitude))
                            }
                        }
                        cont.resume(pts.takeIf { it.size >= 2 })
                    }

                    override fun onDriveRouteSearched(result: DriveRouteResult?, code: Int) {
                        if (!cont.isActive) return
                        if (code != 1000) {
                            cont.resume(null)
                            return
                        }
                        val path = result?.paths?.firstOrNull()
                        val pts = ArrayList<LatLng>()
                        path?.steps?.forEach { step ->
                            step.polyline?.forEach { p ->
                                pts.add(LatLng(p.latitude, p.longitude))
                            }
                        }
                        cont.resume(pts.takeIf { it.size >= 2 })
                    }
                })
                runCatching {
                    if (walk) {
                        @Suppress("DEPRECATION")
                        search.calculateWalkRouteAsyn(RouteSearch.WalkRouteQuery(fromTo))
                    } else {
                        @Suppress("DEPRECATION")
                        val query = RouteSearch.DriveRouteQuery(
                            fromTo,
                            RouteSearch.DRIVING_SINGLE_DEFAULT,
                            null,
                            null,
                            ""
                        )
                        search.calculateDriveRouteAsyn(query)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private fun cacheKey(a: GeoPoint, b: GeoPoint, walk: Boolean): String = String.format(
        Locale.US,
        "%s:%.4f,%.4f>%.4f,%.4f",
        if (walk) "W" else "D",
        a.lat, a.lon, b.lat, b.lon
    )

    private fun decimateLatLngs(pts: List<LatLng>, maxPoints: Int): List<LatLng> {
        if (pts.size <= maxPoints) return pts
        val out = ArrayList<LatLng>(maxPoints)
        val step = (pts.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = (i * step).toInt().coerceIn(0, pts.lastIndex)
            out.add(pts[idx])
        }
        return out
    }

    private fun readDisk(ctx: Context, key: String): List<LatLng>? {
        val raw = prefsOf(ctx).getString(key, null) ?: return null
        if (raw.isBlank()) return null
        val out = ArrayList<LatLng>()
        for (part in raw.split(';')) {
            val comma = part.indexOf(',')
            if (comma <= 0) continue
            val lat = part.substring(0, comma).toDoubleOrNull() ?: continue
            val lon = part.substring(comma + 1).toDoubleOrNull() ?: continue
            out.add(LatLng(lat, lon))
        }
        return out.takeIf { it.size >= 2 }
    }

    private fun writeDisk(ctx: Context, key: String, pts: List<LatLng>) {
        runCatching {
            val sp = prefsOf(ctx)
            val encoded = pts.joinToString(";") {
                String.format(Locale.US, "%.5f,%.5f", it.latitude, it.longitude)
            }
            val edit = sp.edit()
            if (sp.all.size > MAX_DISK_ENTRIES) {
                edit.clear()
            }
            edit.putString(key, encoded).apply()
        }
    }
}
