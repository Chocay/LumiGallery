package com.alpher.lumigallery.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VideoProbeTest {

    @Test
    fun parseIso6709_parses_standard_and_altitude_formats() {
        val xiaomi = VideoProbe.parseIso6709("+29.7415+106.8040/")
        assertNotNull(xiaomi)
        assertEquals(29.7415, xiaomi!!.lat, 1e-6)
        assertEquals(106.8040, xiaomi.lon, 1e-6)

        val withAlt = VideoProbe.parseIso6709("+35.68950+139.69171+042.5/")
        assertNotNull(withAlt)
        assertEquals(35.68950, withAlt!!.lat, 1e-6)
        assertEquals(139.69171, withAlt.lon, 1e-6)

        val western = VideoProbe.parseIso6709("-33.8688+151.2093/")
        assertNotNull(western)
        assertEquals(-33.8688, western!!.lat, 1e-6)
        assertEquals(151.2093, western.lon, 1e-6)
    }

    @Test
    fun parseIso6709_rejects_empty_and_zero_coords() {
        assertNull(VideoProbe.parseIso6709(null))
        assertNull(VideoProbe.parseIso6709(""))
        assertNull(VideoProbe.parseIso6709("+0.0000+0.0000/"))
        assertNull(VideoProbe.parseIso6709("not-a-coord"))
    }
}
