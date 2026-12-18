package com.alpher.lumigallery.location

import com.alpher.lumigallery.BuildConfig

/**
 * 内置地图的开关状态。
 *
 * key 在构建时从 `local.properties` 的 `amap.key` 注入。空串是完全合法的状态：
 * 工程能编译、能装、外部跳转照常可用，只是「内置地图」那一屏会变成一段配置指引。
 * 这样设计是为了避免「换台电脑、重建 debug keystore 就整个工程起不来」。
 */
object MapConfig {

    val amapKey: String get() = BuildConfig.AMAP_KEY

    val keyReady: Boolean get() = amapKey.isNotBlank()
}
