package com.alpher.lumigallery.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * EXIF 数值格式化的单测。
 * 这些映射错了不会崩，只会显示成 "0.008333 s" 这种，所以必须锁住。
 */
class ParamsFormatTest {

    @Test
    fun shutter_fraction_stays_fraction() {
        assertEquals("1/120 s", ParamsFormat.shutter("1/120"))
        assertEquals("1/1000 s", ParamsFormat.shutter("1/1000"))
    }

    @Test
    fun shutter_decimal_becomes_fraction() {
        assertEquals("1/125 s", ParamsFormat.shutter("0.008"))
        assertEquals("1/125 s", ParamsFormat.shutter("8/1000"))
    }

    @Test
    fun shutter_long_exposure() {
        assertEquals("2 s", ParamsFormat.shutter("2"))
        assertEquals("2.5 s", ParamsFormat.shutter("25/10"))
        assertEquals("30 s", ParamsFormat.shutter("30/1"))
    }

    @Test
    fun shutter_rejects_garbage() {
        assertNull(ParamsFormat.shutter(null))
        assertNull(ParamsFormat.shutter(""))
        assertNull(ParamsFormat.shutter("0/0"))
        assertNull(ParamsFormat.shutter("abc"))
    }

    @Test
    fun aperture_formats() {
        assertEquals("f/1.8", ParamsFormat.aperture("1.8"))
        assertEquals("f/1.8", ParamsFormat.aperture("18/10"))
        assertEquals("f/2.0", ParamsFormat.aperture("2"))
        assertNull(ParamsFormat.aperture("0"))
    }

    @Test
    fun iso_and_focal() {
        assertEquals("ISO 400", ParamsFormat.iso("400"))
        assertEquals("ISO 100", ParamsFormat.iso("100/1"))
        assertEquals("4.3 mm", ParamsFormat.focal("4.3"))
        assertEquals("24 mm", ParamsFormat.focal("24"))
        assertEquals("26 mm", ParamsFormat.focal35("26"))
    }

    @Test
    fun exposure_bias_signed() {
        assertEquals("0 EV", ParamsFormat.exposureBias("0/10"))
        assertEquals("-0.3 EV", ParamsFormat.exposureBias("-3/10"))
        assertEquals("+0.7 EV", ParamsFormat.exposureBias("7/10"))
        assertEquals("+1.0 EV", ParamsFormat.exposureBias("1"))
    }

    @Test
    fun rational_handles_bad_denominator() {
        assertNull(ParamsFormat.rational("1/0"))
        assertNull(ParamsFormat.rational("1/2/3"))
        assertEquals(0.5, ParamsFormat.rational("1/2")!!, 1e-9)
    }

    @Test
    fun flash_codes() {
        assertEquals("未闪光", ParamsFormat.flash(0))
        assertEquals("闪光", ParamsFormat.flash(1))
        assertEquals("自动（闪光）", ParamsFormat.flash(0x19))
        assertEquals("无闪光功能", ParamsFormat.flash(0x20))
        assertNull(ParamsFormat.flash(null))
    }

    @Test
    fun other_codes() {
        assertEquals("自动", ParamsFormat.whiteBalance(0))
        assertEquals("手动", ParamsFormat.whiteBalance(1))
        assertEquals("点测光", ParamsFormat.metering(3))
        assertEquals("光圈优先", ParamsFormat.program(3))
        assertEquals("sRGB", ParamsFormat.colorSpace(1))
        assertEquals("顺时针 90°", ParamsFormat.orientationLabel(6))
        assertEquals(90, ParamsFormat.rotationDegrees(6))
        assertEquals(0, ParamsFormat.rotationDegrees(1))
    }

    @Test
    fun altitude_respects_below_sea_level_flag() {
        assertEquals("123 m", ParamsFormat.altitude("1234/10", "0"))
        assertEquals("-123 m", ParamsFormat.altitude("1234/10", "1"))
        assertNull(ParamsFormat.altitude(null, "0"))
    }

    @Test
    fun altitude_zero_shows_dash() {
        // 0 米是没气压计设备的占位值，一律显示 '—'（上下旗标都如此）
        assertEquals("—", ParamsFormat.altitude("0/1", "0"))
        assertEquals("—", ParamsFormat.altitude("0/1", "1"))
        assertEquals("—", ParamsFormat.altitude("0", null))
        // 四舍五入后为 0 的也一样
        assertEquals("—", ParamsFormat.altitude("4/10", "0"))
        // 非零仍照常显示
        assertEquals("1 m", ParamsFormat.altitude("6/10", "0"))
    }

    @Test
    fun altitude_display_normalizes_stale_cache() {
        // 缓存里存的是旧格式化串，必须在显示层再归一一次；历史版本还落过 "-"
        assertEquals("—", ParamsFormat.altitudeDisplay("0 m"))
        assertEquals("—", ParamsFormat.altitudeDisplay("-0 m"))
        assertEquals("—", ParamsFormat.altitudeDisplay("-"))
        assertEquals("—", ParamsFormat.altitudeDisplay("—"))
        assertEquals("43 m", ParamsFormat.altitudeDisplay("43 m"))
        assertEquals("-123 m", ParamsFormat.altitudeDisplay("-123 m"))
        assertNull(ParamsFormat.altitudeDisplay(null))
    }

    @Test
    fun bytes_readable() {
        assertEquals("—", ParamsFormat.formatBytes(0))
        assertEquals("512 B", ParamsFormat.formatBytes(512))
        assertEquals("1.5 KB", ParamsFormat.formatBytes(1536))
        assertEquals("2.0 MB", ParamsFormat.formatBytes(2L * 1024 * 1024))
    }

    @Test
    fun params_groups_skip_empty_values() {
        val p = ShootingParams(
            make = "Xiaomi",
            model = "14 Ultra",
            aperture = "f/1.8",
            width = 4000,
            height = 3000,
            format = "jpg",
            fileSize = 3L * 1024 * 1024
        )
        val groups = p.groups()
        // 设备和曝光合并进「参数」：设备行在最前，不再单独成组
        assertEquals(ShootingParams.GROUP_PARAMS, groups.first().title)
        assertEquals(0, groups.count { it.title == "设备" || it.title == "曝光" })
        // 没有 GPS 就不应该有「位置」分组
        assertEquals(0, groups.count { it.title == ShootingParams.GROUP_LOCATION })
        // 尺寸只以「分辨率」出现一次；原来还单列一组「宽 / 高」，同一件事写两遍
        assertEquals(0, groups.count { it.title == "像素" || it.title == "画面" })
        assertEquals(1, groups.count { it.rows.any { r -> r.first == "分辨率" } })
        val params = groups.first { it.title == ShootingParams.GROUP_PARAMS }
        assertEquals(
            listOf("拍摄设备" to "Xiaomi 14 Ultra", "光圈" to "f/1.8"),
            params.rows
        )
        assertEquals("Xiaomi 14 Ultra", p.cameraLabel)
        assertEquals("4000×3000", p.sizeLabel)
    }

    @Test
    fun gps_label_uses_hemisphere_and_four_decimals() {
        // 详情页要能直接抄给别人看：带半球、4 位小数，不是"29.674100, 106.784600"
        assertEquals(
            "29.6741°N, 106.7846°E",
            ShootingParams(lat = 29.6741, lon = 106.7846).gpsLabel
        )
        assertEquals(
            "33.8688°S, 70.6693°W",
            ShootingParams(lat = -33.8688, lon = -70.6693).gpsLabel
        )
        assertNull(ShootingParams(lat = 29.0).gpsLabel)
    }

    @Test
    fun camera_label_does_not_repeat_brand() {
        // 有的机型 model 里已经带品牌：make=Xiaomi、model=Xiaomi 14，别拼成 "Xiaomi Xiaomi 14"
        assertEquals("Xiaomi 14", ShootingParams(make = "Xiaomi", model = "Xiaomi 14").cameraLabel)
        assertEquals("Xiaomi 14 Ultra", ShootingParams(make = "Xiaomi", model = "14 Ultra").cameraLabel)
        assertEquals("Apple", ShootingParams(model = "Apple").cameraLabel)
        assertEquals("未知设备", ShootingParams().cameraLabel)
    }

    @Test
    fun group_titles_use_new_names() {
        // 详情页栏名：拍摄参数 / 图像信息 / 位置信息。改名字时先过这里，
        // 免得 PhotoViewer 里按标题匹配「位置信息」的那段悄悄失效
        assertEquals("拍摄参数", ShootingParams.GROUP_PARAMS)
        assertEquals("图像信息", ShootingParams.GROUP_IMAGE)
        assertEquals("位置信息", ShootingParams.GROUP_LOCATION)
        val withGps = ShootingParams(lat = 30.0, lon = 120.0, format = "jpg", fileSize = 1024L)
        assertEquals(1, withGps.groups().count { it.title == "位置信息" })
    }

    @Test
    fun resolution_row_hidden_when_size_unknown() {
        // 宽高读不出来就不显示「分辨率」行，不要拿「—」占位
        val p = ShootingParams(format = "jpg", fileSize = 1024L)
        val image = p.groups().first { it.title == ShootingParams.GROUP_IMAGE }
        assertEquals(0, image.rows.count { it.first == "分辨率" })
        // 有宽高时仍然显示
        val full = ShootingParams(width = 12, height = 34, format = "jpg", fileSize = 1024L)
        val fullImage = full.groups().first { it.title == ShootingParams.GROUP_IMAGE }
        assertEquals(1, fullImage.rows.count { it.first == "分辨率" })
    }

    /**
     * 格式和大小原来单占一组「文件」，只有两行还要多滚一屏，已合并进「图像」。
     * 合并之后必须保证：既没有残留的「文件」组，也没在别处重复一份。
     */
    @Test
    fun format_and_size_live_in_image_group() {
        val p = ShootingParams(
            width = 4000,
            height = 3000,
            format = "heic",
            fileSize = 3L * 1024 * 1024,
            durationMs = 5_000
        )
        val groups = p.groups()
        assertEquals(0, groups.count { it.title == "文件" })
        val image = groups.first { it.title == ShootingParams.GROUP_IMAGE }
        assertEquals(
            listOf("图像格式" to "HEIC", "文件大小" to "3.0 MB", "分辨率" to "4000×3000", "时长" to "0:05"),
            image.rows
        )
        // 只出现一次，不要在别处再来一份
        assertEquals(1, groups.sumOf { g -> g.rows.count { it.first == "图像格式" } })
        assertEquals(1, groups.sumOf { g -> g.rows.count { it.first == "文件大小" } })
    }

    @Test
    fun timezone_row_shown_in_params_only_when_different_from_phone_timezone() {
        val shanghai = java.time.ZoneId.of("Asia/Shanghai")
        val now = java.time.Instant.parse("2026-11-27T12:00:00Z")

        val tokyo = ShootingParams(make = "Sony", model = "A7M4", offsetOriginal = "+09:00")
        assertEquals("UTC+09:00", tokyo.differingTimeZoneLabel(shanghai, now))
        val tokyoParams = tokyo.groups(shanghai, now).first { it.title == ShootingParams.GROUP_PARAMS }.rows
        assertEquals("UTC+09:00", tokyoParams.firstOrNull { it.first == "时区" }?.second)

        val same = ShootingParams(make = "Sony", model = "A7M4", offsetOriginal = "+08:00")
        assertNull(same.differingTimeZoneLabel(shanghai, now))
        val sameParams = same.groups(shanghai, now).first { it.title == ShootingParams.GROUP_PARAMS }.rows
        assertEquals(0, sameParams.count { it.first == "时区" })

        val sameCompact = ShootingParams(make = "Sony", model = "A7M4", offsetOriginal = "+0800")
        assertNull(sameCompact.differingTimeZoneLabel(shanghai, now))

        val utc = ShootingParams(make = "Sony", model = "A7M4", offsetOriginal = "Z")
        assertEquals("UTC+00:00", utc.differingTimeZoneLabel(shanghai, now))

        val negative = ShootingParams(make = "Sony", model = "A7M4", offsetOriginal = "-05:00")
        assertEquals("UTC-05:00", negative.differingTimeZoneLabel(shanghai, now))

        val blank = ShootingParams(make = "Sony", model = "A7M4", offsetOriginal = "   :  ")
        assertNull(blank.differingTimeZoneLabel(shanghai, now))
    }
}
