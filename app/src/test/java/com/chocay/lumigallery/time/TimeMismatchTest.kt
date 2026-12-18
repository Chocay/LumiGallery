package com.chocay.lumigallery.time

import com.chocay.lumigallery.model.PhotoFilter
import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.TimeSource
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「拍摄时间 ≠ 修改时间」这个筛选的判定。
 *
 * 关键在容差：相机原图两者本来就差一两秒（快门与写盘、FAT32 的 2 秒粒度），
 * 用 `!=` 判会把九成正常照片都标成异常。
 */
class TimeMismatchTest {

    private val shot = LocalDateTime.of(2019, 4, 4, 16, 7, 36)

    private fun item(shotTime: LocalDateTime?, modifyTime: LocalDateTime?) = PhotoItem(
        file = File("/sdcard/DCIM/Camera/IMG_0001.jpg"),
        exifTime = shotTime,
        mediaModify = modifyTime,
        hasGps = false,
        guessTime = shotTime,
        guessSource = TimeSource.EXIF,
        guessNote = null,
        writable = true
    )

    @Test
    fun same_second_is_consistent() {
        assertFalse(item(shot, shot).timesInconsistent)
    }

    @Test
    fun two_seconds_later_is_consistent() {
        // 写入文件比按快门晚一点，完全正常
        assertFalse(item(shot, shot.plusSeconds(2)).timesInconsistent)
    }

    @Test
    fun within_tolerance_is_consistent() {
        assertFalse(item(shot, shot.plusSeconds(60)).timesInconsistent)
    }

    @Test
    fun just_over_tolerance_is_inconsistent() {
        assertTrue(item(shot, shot.plusSeconds(61)).timesInconsistent)
    }

    @Test
    fun copied_later_same_day_is_inconsistent() {
        // 微信/网盘存的图：mtime 是「保存时刻」，比拍摄晚两小时
        assertTrue(item(shot, shot.plusHours(2)).timesInconsistent)
    }

    @Test
    fun modify_earlier_than_shot_is_inconsistent() {
        // 反过来（比如先有文件后被改了 EXIF）也算不一致
        assertTrue(item(shot, shot.minusDays(1)).timesInconsistent)
    }

    @Test
    fun missing_shot_time_is_not_counted_here() {
        // 缺拍摄时间是另一个筛选的事，不混进来
        assertFalse(item(null, shot).timesInconsistent)
    }

    @Test
    fun missing_modify_time_is_not_counted_here() {
        assertFalse(item(shot, null).timesInconsistent)
    }

    @Test
    fun both_missing_is_consistent_enough() {
        assertFalse(item(null, null).timesInconsistent)
    }

    @Test
    fun diff_is_signed_modify_minus_shot() {
        assertEquals(3600L, item(shot, shot.plusHours(1)).shotModifyDiffSeconds)
        assertEquals(-3600L, item(shot, shot.minusHours(1)).shotModifyDiffSeconds)
        assertEquals(null, item(null, shot).shotModifyDiffSeconds)
    }

    @Test
    fun years_apart_is_inconsistent() {
        // 老照片重新保存：EXIF 记 2019，mtime 是今天
        assertTrue(item(shot, LocalDateTime.of(2026, 11, 20, 23, 0)).timesInconsistent)
    }

    @Test
    fun filter_enum_carries_the_new_category() {
        assertTrue(PhotoFilter.entries.any { it == PhotoFilter.INCONSISTENT })
        assertEquals("拍摄≠修改时间", PhotoFilter.INCONSISTENT.label)
    }
}
