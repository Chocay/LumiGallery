package com.chocay.lumigallery.media

import android.media.MediaMetadataRetriever
import android.util.Log
import com.chocay.lumigallery.model.GeoPoint

/**
 * 用 MediaMetadataRetriever 读视频的时长和分辨率。
 *
 * 这些是「看一眼就知道」的元数据，不需要解码任何一帧，所以扫描时顺带读掉，
 * 网格上直接能显示时长。视频数量远少于照片，这点开销可以接受。
 *
 * 拍摄设备（厂商/机型）这里读不到 —— MediaMetadataRetriever 没有对应字段，
 * 那个信息在 MediaStore 的 MANUFACTURER/MODEL 列上，属于另一条查询路径，v1 不做。
 *
 * MediaMetadataRetriever 是**必须 release** 的原生资源，这里统一 try/finally，
 * 任何一个字段读失败都不影响其它字段。
 */
object VideoProbe {

    private const val TAG = "VideoProbe"

    data class Info(
        val durationMs: Long = 0L,
        val width: Int = 0,
        val height: Int = 0,
        val lat: Double? = null,
        val lon: Double? = null
    )

    private val ISO6709 = Regex("""^([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")

    /** 解析 MP4 `©xyz` / `METADATA_KEY_LOCATION`（ISO 6709 格式，如 `+29.7415+106.8040/`） */
    fun parseIso6709(raw: String?): GeoPoint? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val m = ISO6709.find(text) ?: return null
        val lat = m.groupValues[1].toDoubleOrNull() ?: return null
        val lon = m.groupValues[2].toDoubleOrNull() ?: return null
        return GeoPoint(lat, lon).takeIf { it.isValid }
    }

    fun read(path: String): Info {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(path)
            val rawW = r.intOf(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val rawH = r.intOf(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val rotation = r.intOf(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            val loc = runCatching {
                parseIso6709(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION))
            }.getOrNull()

            // 竖着拍的视频容器里常是横的 + 一个 90 度旋转标记，显示方向要交换宽高
            val swap = rotation == 90 || rotation == 270
            Info(
                durationMs = r.longOf(MediaMetadataRetriever.METADATA_KEY_DURATION),
                width = if (swap) rawH else rawW,
                height = if (swap) rawW else rawH,
                lat = loc?.lat,
                lon = loc?.lon
            )
        } catch (t: Throwable) {
            Log.w(TAG, "probe failed: $path", t)
            Info()
        } finally {
            runCatching { r.release() }
        }
    }

    private fun MediaMetadataRetriever.intOf(key: Int): Int =
        runCatching { extractMetadata(key)?.trim()?.toIntOrNull() }.getOrNull() ?: 0

    private fun MediaMetadataRetriever.longOf(key: Int): Long =
        runCatching { extractMetadata(key)?.trim()?.toLongOrNull() }.getOrNull() ?: 0L
}
