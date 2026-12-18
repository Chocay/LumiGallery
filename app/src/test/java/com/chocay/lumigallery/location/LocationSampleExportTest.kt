package com.chocay.lumigallery.location

import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.ShootingParams
import com.chocay.lumigallery.model.TimeSource
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun 只导出带拍摄时间的照片_过滤视频与无时间照片并按时间升序() {
        val t1 = LocalDateTime.of(2026, 5, 1, 9, 0, 0)
        val t2 = LocalDateTime.of(2026, 5, 1, 10, 30, 0)
        val res = LocationSampleExport.csv(
            listOf(
                photo("Trip", "b.jpg", t2, 31.23, 121.47, "+08:00", "INFERRED_INTERP;ACC=120"),
                photo("Trip", "v.mp4", t1, isVideo = true),
                photo("Camera", "no_time.jpg", null, 39.9, 116.4),
                photo("Camera", "a.jpg", t1, 39.9042, 116.4074, "+08:00")
            )
        )
        assertEquals(2, res.totalPhotos)
        assertEquals(2, res.timedCount)
        assertEquals(2, res.locatedCount)

        val lines = res.csv.trimEnd('\n').lines()
        assertEquals(3, lines.size)
        assertEquals("album,name,shot_time,offset,lat,lon,gps_source", lines[0])
        assertEquals("Camera,a.jpg,2026-05-01 09:00:00,+08:00,39.904200,116.407400,ORIGINAL", lines[1])
        assertEquals("Trip,b.jpg,2026-05-01 10:30:00,+08:00,31.230000,121.470000,INFERRED_INTERP", lines[2])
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

    @Test
    fun 默认导出字段仅含文件名拍摄时间位置信息_自定义字段按勾选项生成列() {
        assertEquals(
            setOf(
                LocationSampleExport.ExportField.FILE_NAME,
                LocationSampleExport.ExportField.SHOT_TIME,
                LocationSampleExport.ExportField.LOCATION
            ),
            LocationSampleExport.DEFAULT_FIELDS
        )

        val t = LocalDateTime.of(2026, 11, 29, 10, 15, 30)
        val item = PhotoItem(
            file = File("/sdcard/DCIM/Camera/IMG_001.jpg"),
            exifTime = t,
            mediaModify = t.plusHours(1),
            hasGps = true,
            guessTime = t,
            guessSource = TimeSource.EXIF,
            guessNote = null,
            writable = true,
            params = ShootingParams(
                make = "Xiaomi",
                model = "14 Ultra",
                aperture = "f/1.8",
                shutter = "1/120 s",
                iso = "ISO 100",
                focal35 = "23 mm",
                width = 4000,
                height = 3000,
                offsetOriginal = "+08:00",
                lat = 31.23,
                lon = 121.47,
                altitude = "45 m",
                format = "jpg",
                fileSize = 2048L
            )
        )

        val defaultRes = LocationSampleExport.exportCsv(
            listOf(item),
            LocationSampleExport.DEFAULT_FIELDS
        )
        val defLines = defaultRes.csv.trimEnd('\n').lines()
        assertEquals("name,shot_time,offset,lat,lon,gps_source", defLines[0])
        assertEquals("IMG_001.jpg,2026-11-29 10:15:30,+08:00,31.230000,121.470000,ORIGINAL", defLines[1])

        val customRes = LocationSampleExport.exportCsv(
            listOf(item),
            setOf(
                LocationSampleExport.ExportField.FILE_NAME,
                LocationSampleExport.ExportField.MODIFY_TIME,
                LocationSampleExport.ExportField.CAMERA,
                LocationSampleExport.ExportField.EXPOSURE,
                LocationSampleExport.ExportField.IMAGE_INFO
            )
        )
        val customLines = customRes.csv.trimEnd('\n').lines()
        assertEquals(
            "name,modify_time,camera,aperture,shutter,iso,focal,format,resolution,file_size",
            customLines[0]
        )
        assertEquals(
            "IMG_001.jpg,2026-11-29 11:15:30,Xiaomi 14 Ultra,f/1.8,1/120 s,ISO 100,23 mm,JPG,4000x3000,2048",
            customLines[1]
        )
    }
}
