package com.chocay.lumigallery.ui.nav

/**
 * 全 app 的路由名。
 *
 * 只有 10 个页面，参数一律不放路由里：照片/计划这些对象是带图片、时间、GPS 的复杂结构，
 * 序列化进 URL 既慢又要处理转义。做法是**对象放 AppScreen 的状态里，路由只表示「去哪个页面」**，
 * 返回栈负责「从哪来」—— 这正是 v2.26 之前那堆 `viewerFromPreview` 之类手工标记要解决的问题。
 *
 * 对应关系（旧 → 新）：
 * - `pin != null`        → [MAP_PIN]
 * - `dots != null`       → [MAP_DOTS]
 * - `trailTrack != null` → [TRAIL]
 * - `positionTarget != null` → [PICK]
 * - `gpsPreviewOpen`     → [PREVIEW]
 * - `viewer != null`     → [VIEWER]
 * - `gpsOpen`            → [GPS]
 * - `trashOpen`          → [TRASH]
 * - `settingsOpen`       → [SETTINGS]
 * - 网格页（else 分支）   → [GALLERY]，也是导航图的起点
 */
object AppRoute {
    const val GALLERY = "gallery"
    const val MAP_PIN = "map/pin"
    const val MAP_DOTS = "map/dots"
    const val TRAIL = "map/trail"
    const val PICK = "pick"
    const val PREVIEW = "preview"
    const val VIEWER = "viewer"
    const val GPS = "gps"
    const val GPS_CONFIG = "gps/config"
    const val TRASH = "trash"
    const val SETTINGS = "settings"
    const val HIDDEN_ALBUMS = "settings/hidden_albums"
    const val DEDUP = "dedup"
    const val ABOUT = "about"
}
