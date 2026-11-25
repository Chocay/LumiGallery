package com.alpher.phototime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

class LocationSampleExportTest {

    private fun photo(
        dir: String,
        name: String,
        shot: LocalDateTime?,
        lat: Double? = null,
        lon: Double? = null,
        offset: String? = null,
        gpsSource: String? = null,
        isVideo: Boolean = false
    ) = PhotoItem(
        file = File("/sdcard/DCIM/$dir/$name"),
        exifTime = shot,
        mediaModify = shot,
        hasGps = lat != null && lon != null,
        guessTime = shot,
        guessSource = TimeSource.EXIF,
        guessNote = null,
        writable = true,
        isVideo = isVideo,
        params = ShootingParams(
            offsetOriginal = offset,
            lat = lat,
            lon = lon,
            gpsSource = gpsSource
        )
    )

    @Test
    fun 仅导出照片时间与位置_过滤视频并按拍摄时间排序() {
        val t1 = LocalDateTime.of(2026, 5, 1, 9, 0, 0)
        val t2 = LocalDateTime.of(2026, 5, 1, 10, 30, 0)
        val res = LocationSampleExport.csv(
            listOf(
                photo("Trip", "b.jpg", t2, 31.23, 121.47, "+08:00", "INFERRED_INTERP;ACC=120"),
                photo("Trip", "v.mp4", t1, isVideo = true),
                photo("Camera", "no_time.jpg", null),
                photo("Camera", "a.jpg", t1, 39.9042, 116.4074, "+08:00")
            )
        )
        assertEquals(3, res.totalPhotos)
        assertEquals(2, res.timedCount)
        assertEquals(2, res.locatedCount)

        val lines = res.csv.trimEnd('\n').lines()
        assertEquals("album,name,shot_time,offset,lat,lon,gps_source", lines[0])
        assertEquals("Camera,a.jpg,2026-05-01 09:00:00,+08:00,39.904200,116.407400,ORIGINAL", lines[1])
        assertEquals("Trip,b.jpg,2026-05-01 10:30:00,+08:00,31.230000,121.470000,INFERRED_INTERP", lines[2])
        assertEquals("Camera,no_time.jpg,,,,,", lines[3])
    }

    @Test
    fun 无效零零坐标不计入有效位置_含逗号文件名正确转义() {
        val t = LocalDateTime.of(2026, 5, 2, 12, 0, 0)
        val res = LocationSampleExport.csv(
            listOf(
                photo("Camera", "a,1.jpg", t, 0.0, 0.0)
            )
        )
        assertEquals(1, res.totalPhotos)
        assertEquals(1, res.timedCount)
        assertEquals(0, res.locatedCount)
        val lines = res.csv.trimEnd('\n').lines()
        assertTrue(lines[1].startsWith("Camera,\"a,1.jpg\",2026-05-02 12:00:00,,,,"))
    }
}
