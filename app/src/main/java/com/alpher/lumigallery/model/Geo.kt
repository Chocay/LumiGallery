package com.alpher.lumigallery.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 一个地理坐标。**约定 lat/lon，不是 x/y，也不是 (经度, 纬度)。**
 *
 * 这个顺序值得单独强调：EXIF 里存的是「纬度, 经度」，高德的 URI 是「经度, 纬度」，
 * 百度的 URI 又是「纬度, 经度」。混一次就会把北京的照片丢到印度洋。
 */
data class GeoPoint(val lat: Double, val lon: Double) {

    /**
     * 能不能拿去地图上打点。
     *
     * `(0, 0)` 要判成无效 —— 它在几内亚湾，但现实里更常见的含义是「这台机器没拿到定位，
     * 于是把字段写成了全 0」。不挡的话，一批没定位的照片会在大西洋上叠成一个点。
     */
    val isValid: Boolean
        get() = lat.isFinite() && lon.isFinite() &&
            lat in -90.0..90.0 && lon in -180.0..180.0 &&
            !(abs(lat) < 1e-6 && abs(lon) < 1e-6)
}

/**
 * 国内三套坐标系的换算。
 *
 * 同一张照片的坐标，在三家地图上差几百米。原因是：
 *
 * | 坐标系 | 谁用 | 与照片的关系 |
 * |---|---|---|
 * | WGS-84 | GPS、EXIF、国际标准 | 照片里存的就是它 |
 * | GCJ-02 | 高德、腾讯、国内绝大多数 App | 非线性加偏，国内偏 400~600 米 |
 * | BD-09 | 百度地图 | 在 GCJ-02 上再加偏一次，差 100~300 米 |
 *
 * 所以「把 EXIF 坐标直接丢给高德」不是精度问题，是**错位置**问题 —— 标记会落在隔壁街区。
 *
 * 全部是纯函数，不碰 Android API，可以直接单测。
 */
object Geo {

    /** 克拉索夫斯基椭球长半轴 */
    private const val A = 6378245.0

    /** 第一偏心率平方 */
    private const val EE = 0.00669342162296594323

    private const val PI = Math.PI

    /** 地球平均半径（米），算距离用 */
    private const val EARTH_R = 6371008.8

    /**
     * 是否在中国境内 —— 用的是 GCJ-02 加偏算法的**粗判矩形**，不是国界。
     *
     * 副作用要知道：蒙古、朝鲜、印度北部、俄罗斯远东的一部分也落在这个矩形里，
     * 那些地方拍的照片会被当成境内而加偏（偏 100~500 米）。
     * 想更准只能引入国界多边形，对「看照片在哪拍的」这个用途不值得。
     */
    fun isInChina(p: GeoPoint): Boolean = p.lon in 72.004..137.8347 && p.lat in 0.8293..55.8271

    /** WGS-84 → GCJ-02（照片坐标 → 高德/腾讯）。境外原样返回 */
    fun wgs84ToGcj02(p: GeoPoint): GeoPoint {
        if (!isInChina(p)) return p
        val dLatRaw = transformLat(p.lon - 105.0, p.lat - 35.0)
        val dLonRaw = transformLon(p.lon - 105.0, p.lat - 35.0)

        val radLat = p.lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)

        val dLat = (dLatRaw * 180.0) / ((A * (1 - EE)) / (magic * sqrtMagic) * PI)
        val dLon = (dLonRaw * 180.0) / (A / sqrtMagic * cos(radLat) * PI)
        return GeoPoint(p.lat + dLat, p.lon + dLon)
    }

    /**
     * GCJ-02 → WGS-84（高德坐标 → 照片坐标）。
     *
     * 这个方向**没有解析逆**（加偏是查表拟合出来的，不是可逆公式），只能迭代逼近：
     * 先用当前估计值正向加偏，拿残差修正估计值，再算一次。
     *
     * 收敛很快：实测一轮就能把误差压到 0.4 米以内，三轮已是微米级。默认取 3 轮是安全余量，
     * 因为它只多两次三角函数运算，代价可以忽略。
     */
    fun gcj02ToWgs84(p: GeoPoint, rounds: Int = 3): GeoPoint {
        if (!isInChina(p)) return p
        var guess = p
        repeat(rounds.coerceIn(1, 8)) {
            val forward = wgs84ToGcj02(guess)
            guess = GeoPoint(
                guess.lat + (p.lat - forward.lat),
                guess.lon + (p.lon - forward.lon)
            )
        }
        return guess
    }

    /** GCJ-02 → BD-09（高德坐标 → 百度坐标） */
    fun gcj02ToBd09(p: GeoPoint): GeoPoint {
        val x = p.lon
        val y = p.lat
        val z = sqrt(x * x + y * y) + 0.00002 * sin(y * PI * 3000.0 / 180.0)
        val theta = atan2(y, x) + 0.000003 * cos(x * PI * 3000.0 / 180.0)
        return GeoPoint(z * sin(theta) + 0.006, z * cos(theta) + 0.0065)
    }

    /** BD-09 → GCJ-02 */
    fun bd09ToGcj02(p: GeoPoint): GeoPoint {
        val x = p.lon - 0.0065
        val y = p.lat - 0.006
        val z = sqrt(x * x + y * y) - 0.00002 * sin(y * PI * 3000.0 / 180.0)
        val theta = atan2(y, x) - 0.000003 * cos(x * PI * 3000.0 / 180.0)
        return GeoPoint(z * sin(theta), z * cos(theta))
    }

    /** 两点球面距离（米）。用来验证「加偏到底偏了多少」，也可做「同一地点」聚类 */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Double {
        val lat1 = Math.toRadians(a.lat)
        val lat2 = Math.toRadians(b.lat)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_R * kotlin.math.asin(min(1.0, max(0.0, sqrt(h))))
    }

    /** `39.904690, 116.407170` —— 和详情页原来的显示保持一致 */
    fun format(p: GeoPoint, digits: Int = 6): String =
        String.format(Locale.US, "%.${digits.coerceIn(0, 8)}f, %.${digits.coerceIn(0, 8)}f", p.lat, p.lon)

    /**
     * `29.3718°N, 106.5512°E` —— 十进制度 + 半球后缀（decimal degrees with hemisphere suffix）。
     *
     * 和 [format] 的区别只在"读起来像不像一个地点"：纯数字 `29.3718, 106.5512`
     * 要自己数小数点判断南北；带上 °N/°E 一眼就知道在哪个半球，
     * 也顺手标出了「这是十进制度、不是度分秒」。
     *
     * 4 位小数 ≈ 11 米，和这个页面 ±几百米的误差量级匹配，再多的位数是假精度。
     */
    fun formatHemi(p: GeoPoint, digits: Int = 4): String {
        val d = digits.coerceIn(0, 6)
        val ns = if (p.lat >= 0) "N" else "S"
        val ew = if (p.lon >= 0) "E" else "W"
        return String.format(
            Locale.US,
            "%.${d}f°%s, %.${d}f°%s",
            abs(p.lat), ns, abs(p.lon), ew
        )
    }

    /** `39°54'16.9"N 116°24'25.8"E` —— 度分秒，方便念给别人 */
    fun dms(p: GeoPoint): String {
        fun part(v: Double, pos: Char, neg: Char): String {
            val dir = if (v >= 0) pos else neg
            val a = abs(v)
            val d = a.toInt()
            val mFull = (a - d) * 60
            val m = mFull.toInt()
            val s = (mFull - m) * 60
            return String.format(Locale.US, "%d°%02d'%04.1f\"%s", d, m, s, dir)
        }
        return part(p.lat, 'N', 'S') + " " + part(p.lon, 'E', 'W')
    }

    /**
     * 解析用户手输的坐标：`39.9042,116.4074`（逗号/空格都行）。
     * 越界或格式不对返回 null —— 手输坐标是最容易把经纬度写反的地方，宁可拒绝。
     */
    fun parse(text: String): GeoPoint? {
        val parts = text.trim().split(',', '，', ' ', '\t', '/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val lat = parts[0].toDoubleOrNull() ?: return null
        val lon = parts[1].toDoubleOrNull() ?: return null
        val p = GeoPoint(lat, lon)
        return p.takeIf { it.isValid }
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLon(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
