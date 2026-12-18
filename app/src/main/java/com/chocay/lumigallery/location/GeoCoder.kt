package com.chocay.lumigallery.location

import android.content.Context
import android.content.SharedPreferences
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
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
import org.json.JSONObject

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

    /** 结构化逆地理元数据（供景区筛选等高精度分类/大景区归并使用，与 [cache] 同步落盘） */
    data class GeoMeta(
        val fullName: String,
        val city: String? = null,
        val district: String? = null,
        val township: String? = null,
        val area: String? = null,
        val aoiName: String? = null,
        val majorScenic: String? = null,
        val poiTitle: String? = null,
        val poiTypeCode: String? = null,
        val poiTypeDes: String? = null
    )

    /** 位置 → 地名（进程内）。失败/超时返回 null，调用方据此显示占位文案。 */
    private val cache = ConcurrentHashMap<String, String>()
    private val metaCache = ConcurrentHashMap<String, GeoMeta>()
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
    private const val PREFS = "geo_names_v3"
    private const val PREFS_META = "geo_meta_v1"
    private const val MAX_ENTRIES = 4000
    @Volatile
    private var prefs: SharedPreferences? = null
    @Volatile
    private var metaPrefs: SharedPreferences? = null

    /** 纯设施/杂项 POI 关键词：避免在景区或公园内被 10 米外的厕所/停车场抢占主地名 */
    private val UTILITY_POI_KEYWORDS = listOf(
        "公共厕所", "公厕", "洗手间", "卫生间",
        "停车场", "停车楼", "地下车库", "充电站", "充电桩",
        "ATM", "自动取款机", "快递柜", "丰巢", "菜鸟驿站",
        "门岗", "保安室", "售票处"
    )

    /** 高德风景名胜/公园广场/旅游景点类别特征 */
    private val SCENIC_TYPE_KEYWORDS = listOf("风景名胜", "公园", "景点", "广场", "植物园", "动物园", "游乐场", "博物馆")

    /** 属于「主景区/公园/校园」级别的后缀特征（用于在无 AOI 时优先识别所属大景区） */
    private val MAJOR_SCENIC_SUFFIXES = listOf(
        "风景区", "风景名胜区", "旅游区", "景区", "度假区",
        "森林公园", "湿地公园", "主题公园", "地质公园", "公园",
        "植物园", "动物园", "园博园", "游乐园", "欢乐谷",
        "博物院", "博物馆", "古城", "古镇", "大学"
    )

    /** 行政区前缀末尾可剥离的街道/乡镇后缀（仅用于紧凑场景） */
    private val TOWNSHIP_SUFFIX_RE = Regex("[^省市区县旗盟州]{1,12}(?:街道|镇|乡|民族乡|苏木|地区办事处)$")

    /** 行政区开头带「xx省」且后接「xx市」时剥离省份，仅保留「市+区」 */
    private val PROVINCE_BEFORE_CITY_RE = Regex("^[^省]+省(?=[^市]+市)")

    private fun prefsOf(ctx: Context): SharedPreferences =
        prefs ?: ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .also { prefs = it }

    private fun metaPrefsOf(ctx: Context): SharedPreferences =
        metaPrefs ?: ctx.applicationContext.getSharedPreferences(PREFS_META, Context.MODE_PRIVATE)
            .also { metaPrefs = it }

    /** 在后台线程预热本地地名与结构化元数据缓存，避免首次打开相册时在主线程解析 SharedPreferences XML 导致掉帧 */
    fun warmUp(ctx: Context) {
        runCatching {
            prefsOf(ctx).all.forEach { (k, v) ->
                if (v is String) cache.putIfAbsent(k, v)
            }
            metaPrefsOf(ctx).all.forEach { (k, v) ->
                if (v is String) {
                    decodeMeta(v)?.let { metaCache.putIfAbsent(k, it) }
                }
            }
        }
    }

    /** 仅同步查询内存与本地缓存中的地名（不发起网络请求），供快滑浮卡等同步场景使用 */
    fun peek(ctx: Context, wgs: GeoPoint): String? {
        if (!wgs.isValid) return null
        val key = keyOf(wgs)
        cache[key]?.let { return it }
        return prefsOf(ctx).getString(key, null)?.also { cache[key] = it }
    }

    /** 仅同步查询内存与本地缓存中的结构化高德 AOI/POI 元数据（旧缓存条目无元数据时返回 null） */
    fun peekMeta(ctx: Context, wgs: GeoPoint): GeoMeta? {
        if (!wgs.isValid) return null
        val key = keyOf(wgs)
        metaCache[key]?.let { return it }
        val raw = metaPrefsOf(ctx).getString(key, null) ?: return null
        return decodeMeta(raw)?.also { metaCache[key] = it }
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
            // 搜索半径 500 米并显式请求 EXTENSIONS_ALL，确保大景区/公园边缘也能返回面状 AOI 与完整 POI
            val query = RegeocodeQuery(
                LatLonPoint(gcj.lat, gcj.lon),
                500f,
                GeocodeSearch.AMAP
            ).apply {
                extensions = GeocodeSearch.EXTENSIONS_ALL
            }
            search.setOnGeocodeSearchListener(object : GeocodeSearch.OnGeocodeSearchListener {
                override fun onRegeocodeSearched(result: RegeocodeResult?, rCode: Int) {
                    val addr = if (rCode == 1000) result?.regeocodeAddress else null
                    val meta = extractMeta(addr)
                    val name = meta?.fullName ?: formatName(addr)
                    finish(key, name, meta)
                }

                override fun onGeocodeSearched(result: GeocodeResult?, rCode: Int) {
                    finish(key, null, null)
                }
            })
            search.getFromLocationAsyn(query)
        } catch (t: Throwable) {
            // key 非法 / so 没加载 / 没网 —— 一律当作「地点未知」，绝不让详情页崩
            finish(key, null, null)
        }
    }

    private fun finish(key: String, name: String?, meta: GeoMeta?) {
        if (!name.isNullOrBlank()) {
            cache[key] = name
            prefs?.let { p ->
                // 超量就整份清掉重来：地名可重建，不值得为淘汰算法写一套 LRU
                if (p.all.size > MAX_ENTRIES) p.edit().clear().apply()
                p.edit().putString(key, name).apply()
            }
        }
        if (meta != null) {
            metaCache[key] = meta
            metaPrefs?.let { mp ->
                if (mp.all.size > MAX_ENTRIES) mp.edit().clear().apply()
                encodeMeta(meta)?.let { encoded -> mp.edit().putString(key, encoded).apply() }
            }
        }
        pending.remove(key)?.forEach { it(name) }
    }

    private fun encodeMeta(m: GeoMeta): String? = runCatching {
        JSONObject().apply {
            put("fn", m.fullName)
            m.city?.let { put("ct", it) }
            m.district?.let { put("dt", it) }
            m.township?.let { put("tw", it) }
            m.area?.let { put("ar", it) }
            m.aoiName?.let { put("ao", it) }
            m.majorScenic?.let { put("ms", it) }
            m.poiTitle?.let { put("pt", it) }
            m.poiTypeCode?.let { put("pc", it) }
            m.poiTypeDes?.let { put("pd", it) }
        }.toString()
    }.getOrNull()

    private fun decodeMeta(raw: String): GeoMeta? = runCatching {
        val obj = JSONObject(raw)
        val fn = obj.optString("fn", "").takeIf { it.isNotBlank() } ?: return@runCatching null
        fun opt(k: String): String? = if (obj.has(k)) obj.optString(k, "").takeIf { it.isNotBlank() } else null
        GeoMeta(
            fullName = fn,
            city = opt("ct"),
            district = opt("dt"),
            township = opt("tw"),
            area = opt("ar"),
            aoiName = opt("ao"),
            majorScenic = opt("ms"),
            poiTitle = opt("pt"),
            poiTypeCode = opt("pc"),
            poiTypeDes = opt("pd")
        )
    }.getOrNull()

    /**
     * 从逆地理结果里拼装完整地名（照片详情页使用：城市+区县+街道 · 具体地名）。纯函数，方便单测。
     *
     * 具体地名组装原则（确保既知道所属大景区/公园，又能看到具体小景点）：
     * 1. 先确定所属「主区域/大景区」：优先面状 AOI（景区、公园、校园、商圈），无 AOI 时从 300m 内 POI 识别大景区/公园级地标；
     * 2. 再查找 150m 内的具体景点 POI（过滤厕所/停车场/ATM 等杂项）；
     * 3. 若同时命中主景区与内部小景点且互不包含，合并为 `主景区·小景点`（如 `重庆园博园·龙王庙`、`故宫博物院·太和殿`）；
     * 4. 若无景区/AOI，再依次降级为：过滤杂项后的最近 POI → 小区 → 楼宇 → 原始最近 POI。
     */
    internal fun formatName(addr: RegeocodeAddress?): String? = extractMeta(addr)?.fullName

    /** 从高德逆地理结果中提取完整地名与原始 AOI/POI 结构化元数据 */
    internal fun extractMeta(addr: RegeocodeAddress?): GeoMeta? {
        if (addr == null) return null
        fun String?.nz(): String? = this?.takeIf { it.isNotBlank() }

        val cityOrProvince = addr.city.nz() ?: addr.province.nz()
        val area = listOf(cityOrProvince, addr.district.nz(), addr.township.nz())
            .filterNotNull().distinct().joinToString("")

        val pois = addr.pois.orEmpty().filter { !it.title.isNullOrBlank() }
        val aoiName = addr.aois.orEmpty()
            .firstNotNullOfOrNull { it.aoiName.nz() }
            ?.takeUnless { isUtilityPoi(it) }
        val majorScenicPoiItem = pois.firstOrNull { poi ->
            val title = poi.title.orEmpty()
            !isUtilityPoi(title) && isMajorScenicName(title)
        }
        val majorScenicPoi = majorScenicPoiItem?.title.nz()
        val parentLandmark = aoiName ?: majorScenicPoi

        val scenicSubPoiItem = pois.firstOrNull { poi ->
            val title = poi.title.orEmpty()
            val distOk = poi.distance <= 150 || poi.distance == 0
            distOk && !isUtilityPoi(title) && isScenicPoi(poi.typeCode, poi.typeDes, title)
        }
        val scenicSubPoi = scenicSubPoiItem?.title.nz()
        val cleanPoiItem = pois.firstOrNull { !isUtilityPoi(it.title.orEmpty()) }
        val cleanPoi = cleanPoiItem?.title.nz()
        val rawPoiItem = pois.firstOrNull()
        val rawPoi = rawPoiItem?.title.nz()

        val landmark = combineParentAndSub(parentLandmark, scenicSubPoi)
        val detail = listOf(
            landmark,
            cleanPoi,
            addr.neighborhood.nz(),
            addr.building.nz(),
            rawPoi
        ).firstNotNullOfOrNull { it }

        val fullName = when {
            !detail.isNullOrBlank() && area.isNotBlank() && area != detail -> "$area · $detail"
            area.isNotBlank() -> area
            !detail.isNullOrBlank() -> detail
            else -> addr.formatAddress.nz()
        } ?: return null

        val primaryPoi = scenicSubPoiItem ?: majorScenicPoiItem ?: cleanPoiItem ?: rawPoiItem
        return GeoMeta(
            fullName = fullName,
            city = cityOrProvince,
            district = addr.district.nz(),
            township = addr.township.nz(),
            area = area.takeIf { it.isNotEmpty() },
            aoiName = aoiName,
            majorScenic = parentLandmark,
            poiTitle = primaryPoi?.title.nz(),
            poiTypeCode = primaryPoi?.typeCode.nz(),
            poiTypeDes = primaryPoi?.typeDes.nz()
        )
    }

    /** 合并所属大景区/AOI 与具体小景点，互不包含时以 `主景区·小景点` 组合，避免只见小景点不知景区 */
    private fun combineParentAndSub(parent: String?, sub: String?): String? = when {
        parent.isNullOrBlank() -> sub
        sub.isNullOrBlank() -> parent
        parent == sub -> parent
        sub.contains(parent) -> sub
        parent.contains(sub) -> parent
        else -> "$parent·$sub"
    }

    /**
     * 照片详情页顶栏副标题：只保留「市 + 区/县」（去掉具体地名与街道/乡镇；如带省前缀则仅保留市和区）。
     */
    fun formatCityDistrict(fullName: String?): String? {
        val parts = splitAreaAndDetail(fullName) ?: return null
        val area = stripTownshipSuffix(parts.first)
        val cityDistrict = PROVINCE_BEFORE_CITY_RE.replace(area, "").trim()
        return cityDistrict.ifEmpty { area }
    }

    /**
     * 照片缩略图分组标题地名：只保留「市 + 区/县 + 街道/乡镇」（去掉省前缀与具体 POI 地名）。
     */
    fun formatAreaOnly(fullName: String?): String? {
        val parts = splitAreaAndDetail(fullName) ?: return null
        val area = parts.first
        val cityArea = PROVINCE_BEFORE_CITY_RE.replace(area, "").trim()
        return cityArea.ifEmpty { area }
    }

    /**
     * 拍摄位置界面顶栏副标题：只显示具体地名；无具体地名时回退显示市区街道。
     */
    fun formatLandmarkOnly(fullName: String?): String? {
        val parts = splitAreaAndDetail(fullName) ?: return null
        return parts.second ?: parts.first
    }

    /**
     * 拆分为「省市区街道」与「具体地名」两段（供照片详情页位置信息卡片分两行展示）。
     * 无具体地名时 second 为 null。
     */
    fun splitAreaAndDetail(fullName: String?): Pair<String, String?>? {
        val raw = fullName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val sepIdx = raw.indexOf(" · ")
        if (sepIdx <= 0) return raw to null
        val area = raw.substring(0, sepIdx).trim()
        val detail = raw.substring(sepIdx + 3).trim().takeIf { it.isNotEmpty() }
        return if (area.isNotEmpty()) area to detail else detail?.let { it to null }
    }

    /**
     * 精简地名（用于详情页顶栏等单行窄位）：
     * - 有具体地名（`行政区 · 具体地名`）时，去掉行政区末尾冗余的「街道/乡镇」，保留 `城市区县 · 具体地名`；
     * - 无具体地名时保留完整行政区（含街道），不损失位置精度。
     */
    fun formatCompactForMap(fullName: String?): String? {
        val raw = fullName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val sepIdx = raw.indexOf(" · ")
        if (sepIdx <= 0) return raw
        val area = raw.substring(0, sepIdx).trim()
        val detail = raw.substring(sepIdx + 3).trim()
        if (detail.isEmpty()) return area
        val compactArea = stripTownshipSuffix(area)
        return if (compactArea.isNotEmpty() && compactArea != detail) {
            "$compactArea · $detail"
        } else {
            detail
        }
    }

    private fun stripTownshipSuffix(area: String): String {
        val stripped = TOWNSHIP_SUFFIX_RE.replace(area, "").trim()
        // 仅当剥离后仍保留有意义的省/市/区前缀（至少 2 个字）时才采用，防止整个地址被剥空
        return if (stripped.length >= 2) stripped else area
    }

    private fun isUtilityPoi(title: String): Boolean =
        UTILITY_POI_KEYWORDS.any { title.contains(it, ignoreCase = true) }

    private fun isMajorScenicName(title: String): Boolean =
        MAJOR_SCENIC_SUFFIXES.any { title.endsWith(it) }

    private fun isScenicPoi(typeCode: String?, typeDes: String?, title: String): Boolean {
        if (!typeCode.isNullOrBlank() && typeCode.startsWith("11")) return true
        val des = typeDes.orEmpty()
        if (SCENIC_TYPE_KEYWORDS.any { des.contains(it) }) return true
        return isMajorScenicName(title)
    }
}
