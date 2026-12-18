package com.alpher.lumigallery.media

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 详情页分层解码比例测试：确保极速首屏档（1440px）和常规预览档（2560px）严格按请求尺寸缩放，
 * 不会在 1 亿像素等超高分辨率照片上被暗中拉高到 4096px 导致首屏卡顿，同时 4096px 高清档仍全尺寸保留。
 */
class ImageLoaderScaleTest {

    @Test
    fun `viewer fast and preview targets decode strictly to requested long edge even for 108MP`() {
        val w = 12000
        val h = 9000

        val fastScale = ImageLoader.computeDecodeScale(w, h, ImageLoader.FAST_PREVIEW_PX, byShort = false)
        assertEquals(ImageLoader.FAST_PREVIEW_PX, (w * fastScale).toInt())

        val previewScale = ImageLoader.computeDecodeScale(w, h, ImageLoader.PREVIEW_PX, byShort = false)
        assertEquals(ImageLoader.PREVIEW_PX, (w * previewScale).toInt())

        val detailScale = ImageLoader.computeDecodeScale(w, h, ImageLoader.DETAIL_PX, byShort = false)
        assertEquals(ImageLoader.DETAIL_PX, (w * detailScale).toInt())
    }

    @Test
    fun `small photo does not upscale above 1x and panorama thumb caps long edge`() {
        assertEquals(1f, ImageLoader.computeDecodeScale(800, 600, ImageLoader.PREVIEW_PX, byShort = false), 1e-6f)

        val panoScale = ImageLoader.computeDecodeScale(8000, 1000, ImageLoader.THUMB_PX, byShort = true)
        assertEquals((ImageLoader.THUMB_PX * 2.5f).toInt(), (8000 * panoScale).toInt())
    }

    @Test
    fun `region sample size preserves 1-to-1 native pixels up to hard cap without halving sharpness`() {
        // 2600px / 4000px 裁剪区不超过 4096 GPU 硬上限，必须保持 sample=1 原生 1:1 解码（避免旧逻辑误翻倍成 2）
        assertEquals(1, ImageLoader.computeRegionSampleSize(2600, ImageLoader.REGION_TILE_MAX_PX))
        assertEquals(1, ImageLoader.computeRegionSampleSize(4000, ImageLoader.REGION_TILE_MAX_PX))
        assertEquals(1, ImageLoader.computeRegionSampleSize(4096, ImageLoader.REGION_TILE_MAX_PX))
        // 5200px / 7000px 只需 sample=2（得 2600/3500px，而非旧逻辑 sample=4 的 1300/1750px）
        assertEquals(2, ImageLoader.computeRegionSampleSize(5200, ImageLoader.REGION_TILE_MAX_PX))
        assertEquals(2, ImageLoader.computeRegionSampleSize(7000, ImageLoader.REGION_TILE_MAX_PX))
        // 超大 9000px 裁剪区才升档到 sample=4（得 2250px，不超过 4096 硬上限）
        assertEquals(4, ImageLoader.computeRegionSampleSize(9000, ImageLoader.REGION_TILE_MAX_PX))
    }
}
