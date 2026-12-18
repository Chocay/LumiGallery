package com.chocay.lumigallery.model

import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 筛选条件本身。
 *
 * 为什么单独测：这批判断现在有**三个调用点** ——
 *  1. 列表按它过滤；
 *  2. 「全选」按它划定范围（筛到 3 张时只能勾这 3 张）；
 *  3. 切筛选时按它清理隐藏项的选中状态。
 * 三处必须用同一份逻辑，否则就会出现「看到 3 张、批量改了 20 张」。
 */
class FilterMatchTest {

    private val shot = LocalDateTime.of(2019, 4, 4, 16, 7, 36)

    private fun item(
        exif: LocalDateTime? = shot,
        modify: LocalDateTime? = shot,
        gps: Boolean = false,
        guess: LocalDateTime? = shot,
        isVideo: Boolean = false,
        plan: TimePlan = TimePlan.AUTO,
        gpsSource: String? = null
    ) = PhotoItem(
        file = File(if (isVideo) "/sdcard/DCIM/Camera/VID_0001.mp4" else "/sdcard/DCIM/Camera/IMG_0001.jpg"),
        exifTime = exif,
        mediaModify = modify,
        hasGps = gps,
        guessTime = guess,
        guessSource = if (exif != null) TimeSource.EXIF else TimeSource.NONE,
        guessNote = null,
        writable = true,
        plan = plan,
        params = ShootingParams(gpsSource = gpsSource),
        isVideo = isVideo
    )

    @Test
    fun empty_filter_set_matches_everything_and_no_all_enum() {
        assertFalse(PhotoFilter.entries.any { it.label == "全部" })
        assertTrue(PhotoFilter.matchesFilters(item(), emptySet()))
        assertTrue(PhotoFilter.matchesFilters(item(exif = null, guess = null), emptySet()))
        assertTrue(PhotoFilter.matchesFilters(item(isVideo = true), emptySet()))
    }

    @Test
    fun no_exif_is_about_the_file_not_about_the_guess() {
        assertFalse(PhotoFilter.NO_EXIF.matches(item()))
        assertTrue(PhotoFilter.NO_EXIF.matches(item(exif = null)))
        // 能猜出时间也算「缺拍摄时间」—— 文件里确实没有，改之前需要写进去
        assertTrue(PhotoFilter.NO_EXIF.matches(item(exif = null, guess = shot)))
    }

    @Test
    fun video_never_counts_as_missing_gps() {
        // 视频根本没有 EXIF GPS，列出来只是噪音，而且写 GPS 也不支持
        assertTrue(PhotoFilter.NO_GPS.matches(item(isVideo = false, gps = false)))
        assertFalse(PhotoFilter.NO_GPS.matches(item(isVideo = false, gps = true)))
        assertFalse(PhotoFilter.NO_GPS.matches(item(isVideo = true, gps = false)))
    }

    @Test
    fun inconsistent_uses_the_sixty_second_tolerance() {
        assertFalse(PhotoFilter.INCONSISTENT.matches(item(modify = shot.plusSeconds(60))))
        assertTrue(PhotoFilter.INCONSISTENT.matches(item(modify = shot.plusSeconds(61))))
        assertTrue(PhotoFilter.INCONSISTENT.matches(item(modify = shot.minusSeconds(3600))))
    }

    @Test
    fun inconsistent_needs_both_times() {
        // 缺其中一个是「另一类问题」，不该混进这里
        assertFalse(PhotoFilter.INCONSISTENT.matches(item(exif = null)))
        assertFalse(PhotoFilter.INCONSISTENT.matches(item(modify = null)))
    }

    @Test
    fun inferred_gps_is_about_the_source_marker() {
        // 原图坐标（ProcessingMethod = GPS）不该被算成推断的
        assertFalse(PhotoFilter.INFERRED_GPS.matches(item(gps = true, gpsSource = "GPS")))
        assertFalse(PhotoFilter.INFERRED_GPS.matches(item(gps = false)))
        assertTrue(PhotoFilter.INFERRED_GPS.matches(item(gps = true, gpsSource = "INFERRED_STAY")))
        assertTrue(PhotoFilter.INFERRED_GPS.matches(item(gps = true, gpsSource = "INFERRED_INTERP")))
    }

    @Test
    fun original_gps_does_not_show_a_source_label() {
        // 只有推断出来的才需要说明，原图每张都标一句是噪音
        assertFalse(item(gps = true, gpsSource = "GPS").params.gpsSourceLabel != null)
        assertTrue(item(gps = true, gpsSource = "INFERRED_STAY").params.gpsSourceLabel != null)
    }

    @Test
    fun filtering_a_mixed_batch_splits_photos_from_videos() {
        // 模拟「筛缺 GPS 后全选」的真实场景：视频不被算进来，勾选范围才是屏幕上那几张
        val batch = listOf(
            item(isVideo = false, gps = false),
            item(isVideo = false, gps = true),
            item(isVideo = true, gps = false)
        )
        val visible = batch.filter { PhotoFilter.NO_GPS.matches(it) }
        assertTrue(visible.size == 1 && !visible[0].isVideo)
    }

    @Test
    fun multi_filter_ors_within_group_and_intersects_across_groups() {
        val noExifNoGps = item(exif = null, gps = false)
        val noExifWithGps = item(exif = null, gps = true)
        val inconsistentNoGps = item(exif = shot, modify = shot.plusHours(1), gps = false)
        val ok = item(exif = shot, modify = shot, gps = true)

        val bothMissing = setOf(PhotoFilter.NO_EXIF, PhotoFilter.NO_GPS)
        assertTrue(PhotoFilter.matchesFilters(noExifNoGps, bothMissing))
        assertFalse(PhotoFilter.matchesFilters(noExifWithGps, bothMissing))
        assertFalse(PhotoFilter.matchesFilters(inconsistentNoGps, bothMissing))

        // 同属时间维度的两个条件合并为 OR；再叠加上位置维度的 NO_GPS 则取交集
        val timeOrAndNoGps = setOf(PhotoFilter.NO_EXIF, PhotoFilter.INCONSISTENT, PhotoFilter.NO_GPS)
        assertTrue(PhotoFilter.matchesFilters(noExifNoGps, timeOrAndNoGps))
        assertTrue(PhotoFilter.matchesFilters(inconsistentNoGps, timeOrAndNoGps))
        assertFalse(PhotoFilter.matchesFilters(noExifWithGps, timeOrAndNoGps))
        assertFalse(PhotoFilter.matchesFilters(ok, timeOrAndNoGps))

        val counts = PhotoFilter.countsFor(
            listOf(noExifNoGps, noExifWithGps, inconsistentNoGps, ok),
            setOf(PhotoFilter.NO_GPS)
        )
        assertEquals(1, counts[PhotoFilter.NO_EXIF])
        assertEquals(1, counts[PhotoFilter.INCONSISTENT])
        assertEquals(2, counts[PhotoFilter.NO_GPS])
    }
}
