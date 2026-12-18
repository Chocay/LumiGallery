package com.chocay.lumigallery.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryThumbnailCacheTest {

    @Test
    fun `dynamic two-tier config aligns to 16px and resolves 240px and 80px on 1200px width`() {
        val cfg1200 = GalleryThumbConfig.forScreenWidth(1200)
        assertEquals(240, cfg1200.tierClearPx)
        assertEquals(80, cfg1200.tierMicroPx)
        assertEquals(240, cfg1200.decodePxFor(5))
        assertEquals(240, cfg1200.decodePxFor(8))
        assertEquals(80, cfg1200.decodePxFor(16))

        val cfg1080 = GalleryThumbConfig.forScreenWidth(1080)
        assertEquals(224, cfg1080.tierClearPx)
        assertEquals(64, cfg1080.tierMicroPx)
        assertEquals(0, cfg1080.tierClearPx % 16)
        assertEquals(0, cfg1080.tierMicroPx % 16)

        val cfgFallback = GalleryThumbConfig.forScreenWidth(0)
        assertEquals(240, cfgFallback.tierClearPx)
        assertEquals(80, cfgFallback.tierMicroPx)
    }

    @Test
    fun `cacheKey binds tierPx photoId and dateModified cleanly`() {
        assertEquals(
            "thumb_240_img_1024_1764432000",
            GalleryThumbConfig.cacheKey(tierPx = 240, photoId = "img_1024", dateModified = 1764432000L)
        )
        assertEquals(
            "thumb_80_img_1024_1764432001",
            GalleryThumbConfig.cacheKey(tierPx = 80, photoId = "img_1024", dateModified = 1764432001L)
        )
    }

    @Test
    fun `high velocity scroll step detects large item jumps and rapid flings without false positive on slow drag`() {
        // Normal slow scroll: 2 items in 120ms (~16 items/s) in 5-col grid -> not fast scrolling
        assertFalse(isHighVelocityScrollStep(deltaItems = 2, dtMs = 120L, columns = 5))
        // Rapid fling: 10 items in 80ms (125 items/s >= 5 * 14 = 70) -> fast scrolling
        assertTrue(isHighVelocityScrollStep(deltaItems = 10, dtMs = 80L, columns = 5))
        // Instant scrollbar jump across rows -> fast scrolling
        assertTrue(isHighVelocityScrollStep(deltaItems = 50, dtMs = 500L, columns = 16))
        // Zero delta never triggers
        assertFalse(isHighVelocityScrollStep(deltaItems = 0, dtMs = 16L, columns = 5))
    }
}
