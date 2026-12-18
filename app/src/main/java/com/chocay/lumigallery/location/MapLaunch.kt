package com.chocay.lumigallery.location

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.chocay.lumigallery.model.Geo
import com.chocay.lumigallery.model.GeoPoint
import java.util.Locale

/**
 * 把坐标交给外部地图 App。
 *
 * 调用方只传 **EXIF 里的 WGS-84 原值**，换算在这里做：
 *
 * | 目标 | 用的坐标 | 为什么 |
 * |---|---|---|
 * | 高德 / 腾讯 | GCJ-02 | 国内地图都按火星坐标渲染 |
 * | 百度 | BD-09 | 百度在 GCJ-02 上又加了一层 |
 * | Google | WGS-84 | 境外标准，不偏 |
 * | 网页兜底 | 各家自己的 | 同一个 App 没装时的退路 |
 *
 * 顺序也重要：高德的 URI 是「经度, 纬度」，百度是「纬度, 经度」。
 */
object MapLaunch {

    /** 一家地图 + 两个入口（App 深链 / 网页） */
    data class Target(
        val label: String,
        val intent: Intent,
        val webUrl: String
    )

    /** 六位小数，约 0.1 米，够用且不会在 URI 里冒出科学计数法 */
    private fun f(v: Double): String = String.format(Locale.US, "%.6f", v)

    /**
     * 按顺序给出四个入口：高德、百度、Google、网页版高德。
     *
     * @param name 气泡标题（一般用文件名），会被 URI 编码，中英文都安全
     */
    fun targets(name: String, wgs: GeoPoint): List<Target> {
        val gcj = Geo.wgs84ToGcj02(wgs)
        val bd = Geo.gcj02ToBd09(gcj)
        val safeName = name.ifBlank { "照片位置" }
        val pkg = "com.chocay.lumigallery"

        val amapIntent = Uri.parse("androidamap://viewMap").buildUpon()
            .appendQueryParameter("sourceApplication", pkg)
            .appendQueryParameter("poiName", safeName)
            .appendQueryParameter("lat", f(gcj.lat))
            .appendQueryParameter("lon", f(gcj.lon))
            // dev=0 表示「传进来的已经是高德坐标，不要再纠偏」
            .appendQueryParameter("dev", "0")
            .build()

        val baiduIntent = Uri.parse("baidumap://map/marker").buildUpon()
            .appendQueryParameter("location", "${f(bd.lat)},${f(bd.lon)}")
            .appendQueryParameter("title", safeName)
            .appendQueryParameter("content", safeName)
            .appendQueryParameter("coord_type", "bd09ll")
            .appendQueryParameter("zoom", "16")
            .appendQueryParameter("src", "android.$pkg")
            .build()

        val googleIntent = Uri.parse("geo:${f(wgs.lat)},${f(wgs.lon)}")
            .buildUpon()
            .appendQueryParameter("q", "${f(wgs.lat)},${f(wgs.lon)}")
            .build()

        val amapWeb = Uri.parse("https://uri.amap.com/marker").buildUpon()
            .appendQueryParameter("position", "${f(gcj.lon)},${f(gcj.lat)}")
            .appendQueryParameter("name", safeName)
            .appendQueryParameter("coordinate", "gaode")
            .appendQueryParameter("callnative", "1")
            .build()

        return listOf(
            Target("高德地图", Intent(Intent.ACTION_VIEW, amapIntent), amapWeb.toString()),
            Target("百度地图", Intent(Intent.ACTION_VIEW, baiduIntent), webOfBaidu(safeName, bd)),
            Target("Google 地图", Intent(Intent.ACTION_VIEW, googleIntent), webOfGoogle(wgs)),
            Target("浏览器打开", Intent(Intent.ACTION_VIEW, amapWeb), amapWeb.toString())
        )
    }

    private fun webOfBaidu(name: String, bd: GeoPoint): String =
        Uri.parse("https://api.map.baidu.com/marker").buildUpon()
            .appendQueryParameter("location", "${f(bd.lat)},${f(bd.lon)}")
            .appendQueryParameter("title", name)
            .appendQueryParameter("content", name)
            .appendQueryParameter("output", "html")
            .appendQueryParameter("coord_type", "bd09ll")
            .build()
            .toString()

    private fun webOfGoogle(wgs: GeoPoint): String =
        "https://www.google.com/maps/search/?api=1&query=${f(wgs.lat)},${f(wgs.lon)}"

    /** 这家 App 装了没。Android 11+ 依赖 manifest 里的 `<queries>` 声明 */
    fun canOpen(ctx: Context, t: Target): Boolean = resolvable(ctx, t.intent)

    /**
     * 打开。**先看 App 装没装，没装就退回网页** —— 直接 startActivity 一个没人响应的
     * scheme 会抛 ActivityNotFoundException，用户看到的是「闪一下没反应」。
     *
     * @return 是否真的打开了（false 时调用方给提示）
     */
    fun open(ctx: Context, t: Target): Boolean {
        if (resolvable(ctx, t.intent)) {
            if (runCatching { ctx.startActivity(t.intent) }.isSuccess) return true
        }
        return runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.webUrl)))
        }.isSuccess
    }

    /**
     * Android 11 起包可见性收紧，没在 `<queries>` 里声明的 scheme 一律 `resolveActivity == null`。
     * manifest 里已声明 geo / androidamap / baidumap / https，漏一个就会「明明装了却说没装」。
     */
    private fun resolvable(ctx: Context, intent: Intent): Boolean =
        runCatching { ctx.packageManager.resolveActivity(intent, 0) != null }.getOrDefault(false)
}
