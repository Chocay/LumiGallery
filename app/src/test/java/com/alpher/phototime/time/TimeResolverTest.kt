package com.alpher.phototime.time

import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.TimePlan
import com.alpher.phototime.model.TimeSource
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeResolverTest {

    private fun item(
        guess: LocalDateTime? = LocalDateTime.of(2019, 4, 4, 16, 7, 36),
        exif: LocalDateTime? = null,
        plan: TimePlan = TimePlan.AUTO
    ) = PhotoItem(
        file = File("test.jpg"),
        exifTime = exif,
        mediaModify = LocalDateTime.of(2026, 11, 20, 21, 0),
        hasGps = false,
        guessTime = guess,
        guessSource = if (guess != null) TimeSource.FILENAME else TimeSource.NONE,
        guessNote = null,
        writable = true,
        plan = plan
    )

    @Test
    fun auto_follow_shot_copies_both_times() {
        val r = TimeResolver.resolve(item(), shiftSeconds = 0, followShot = true)
        val expect = LocalDateTime.of(2019, 4, 4, 16, 7, 36)
        assertEquals(expect, r.shot)
        assertEquals(expect, r.modify)
        assertTrue(r.hasWork)
    }

    @Test
    fun auto_without_follow_leaves_file_time_alone() {
        val r = TimeResolver.resolve(item(), shiftSeconds = 0, followShot = false)
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), r.shot)
        assertNull(r.modify)
    }

    @Test
    fun shift_applies_to_auto_value() {
        val r = TimeResolver.resolve(item(), shiftSeconds = -3 * 86400, followShot = true)
        val expect = LocalDateTime.of(2019, 4, 1, 16, 7, 36)
        assertEquals(expect, r.shot)
        assertEquals(expect, r.modify)
    }

    @Test
    fun no_guess_and_no_manual_means_nothing_to_do() {
        val r = TimeResolver.resolve(item(guess = null), shiftSeconds = 3600, followShot = true)
        assertNull(r.shot)
        assertNull(r.modify)
        assertFalse(r.hasWork)
    }

    @Test
    fun manual_null_means_keep_original() {
        val plan = TimePlan(
            manual = true,
            shot = LocalDateTime.of(2018, 1, 1, 8, 0),
            modify = null
        )
        val r = TimeResolver.resolve(item(plan = plan), shiftSeconds = 0, followShot = true)
        assertEquals(LocalDateTime.of(2018, 1, 1, 8, 0), r.shot)
        assertNull(r.modify)
    }

    @Test
    fun manual_overrides_follow_switch() {
        val plan = TimePlan(
            manual = true,
            shot = null,
            modify = LocalDateTime.of(2020, 5, 6, 12, 0)
        )
        // followShot=true 也不该补齐 shot
        val r = TimeResolver.resolve(item(plan = plan), shiftSeconds = 0, followShot = true)
        assertNull(r.shot)
        assertEquals(LocalDateTime.of(2020, 5, 6, 12, 0), r.modify)
    }

    @Test
    fun manual_ignores_global_shift() {
        val plan = TimePlan(manual = true, shot = LocalDateTime.of(2018, 1, 1, 8, 0))
        val r = TimeResolver.resolve(item(plan = plan), shiftSeconds = 86400 * 10, followShot = true)
        // 手动指定的是绝对值，不该被整体平移再挪一次
        assertEquals(LocalDateTime.of(2018, 1, 1, 8, 0), r.shot)
    }

    @Test
    fun planOf_all_null_resets_to_auto() {
        assertFalse(TimeResolver.planOf(null, null).manual)
        assertEquals(TimePlan.AUTO, TimeResolver.planOf(null, null))
    }

    @Test
    fun planOf_single_value_locks_manual() {
        val p = TimeResolver.planOf(modify = LocalDateTime.of(2021, 3, 3, 3, 3))
        assertTrue(p.manual)
        assertNull(p.shot)
        assertEquals(LocalDateTime.of(2021, 3, 3, 3, 3), p.modify)
    }

    @Test
    fun heic_can_still_change_file_times() {
        val it0 = item().copy(writable = false)
        val r = TimeResolver.resolve(it0, shiftSeconds = 0, followShot = true)
        // EXIF 写不进去，但修改时间照样要能动
        assertTrue(r.hasWork)
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), r.modify)
    }

    // ---- 批量「修改时间跟随拍摄时间」 ----

    @Test
    fun planOf_follow_alone_is_manual_not_auto() {
        val p = TimeResolver.planOf(null, null, modifyFollowsShot = true)
        assertTrue(p.manual)
        assertTrue(p.modifyFollowsShot)
        assertNull(p.modify)
        assertFalse(p.isEmpty)
    }

    @Test
    fun planOf_follow_drops_explicit_modify() {
        // 勾了跟随，填死的那个值就该被忽略，否则又回到「统一成同一时刻」
        val p = TimeResolver.planOf(modify = LocalDateTime.of(2020, 1, 1, 0, 0), modifyFollowsShot = true)
        assertNull(p.modify)
        assertTrue(p.modifyFollowsShot)
    }

    @Test
    fun follow_uses_each_photo_own_exif_time() {
        // 批量场景：一次设定，两张各自得到自己的拍摄时间
        val plan = TimeResolver.planOf(null, null, modifyFollowsShot = true)
        val a = item(exif = LocalDateTime.of(2019, 4, 4, 16, 7, 36), plan = plan)
        val b = item(exif = LocalDateTime.of(2021, 8, 9, 10, 11, 12), plan = plan)

        val ra = TimeResolver.resolve(a, 0, followShot = false)
        val rb = TimeResolver.resolve(b, 0, followShot = false)

        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), ra.modify)
        assertEquals(LocalDateTime.of(2021, 8, 9, 10, 11, 12), rb.modify)
        assertNull(ra.shot)
        assertNull(rb.shot)
    }

    @Test
    fun follow_falls_back_to_guess_without_exif() {
        val plan = TimeResolver.planOf(null, null, modifyFollowsShot = true)
        val r = TimeResolver.resolve(item(exif = null, plan = plan), 0, followShot = false)
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), r.modify)
    }

    @Test
    fun follow_prefers_explicit_shot_over_exif() {
        val shot = LocalDateTime.of(2010, 1, 2, 3, 4)
        val plan = TimeResolver.planOf(shot = shot, modifyFollowsShot = true)
        val r = TimeResolver.resolve(
            item(exif = LocalDateTime.of(2019, 4, 4, 16, 7, 36), plan = plan),
            0,
            followShot = false
        )
        assertEquals(shot, r.shot)
        assertEquals(shot, r.modify)
    }

    @Test
    fun follow_without_any_anchor_writes_nothing() {
        val plan = TimeResolver.planOf(null, null, modifyFollowsShot = true)
        val r = TimeResolver.resolve(item(guess = null, exif = null, plan = plan), 0, followShot = false)
        assertNull(r.shot)
        assertNull(r.modify)
        assertFalse(r.hasWork)
    }

    @Test
    fun follow_ignores_global_shift() {
        // 跟随的是这张照片自己的拍摄时间，不该被整体平移再挪一次
        val plan = TimeResolver.planOf(null, null, modifyFollowsShot = true)
        val r = TimeResolver.resolve(
            item(exif = LocalDateTime.of(2019, 4, 4, 16, 7, 36), plan = plan),
            shiftSeconds = 7 * 86400,
            followShot = false
        )
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), r.modify)
    }

    // ---- 「使用推断时间」 ----

    @Test
    fun planOf_guess_alone_is_manual_not_auto() {
        // 勾了「使用推断时间」：拍屏时间要按各自的推断值写，不能退化成「保持原值」
        val p = TimeResolver.planOf(null, null, shotFollowsGuess = true)
        assertTrue(p.manual)
        assertTrue(p.shotFollowsGuess)
        assertNull(p.shot)
        assertFalse(p.isEmpty)
    }

    @Test
    fun guess_uses_each_photo_own_inferred_time() {
        val plan = TimeResolver.planOf(null, null, shotFollowsGuess = true)
        val a = item(guess = LocalDateTime.of(2019, 4, 4, 16, 7, 36), plan = plan)
        val b = item(guess = LocalDateTime.of(2021, 8, 9, 10, 11, 12), plan = plan)

        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), TimeResolver.resolve(a, 0, false).shot)
        assertEquals(LocalDateTime.of(2021, 8, 9, 10, 11, 12), TimeResolver.resolve(b, 0, false).shot)
        // 没勾跟随，修改时间就不动
        assertNull(TimeResolver.resolve(a, 0, false).modify)
    }

    @Test
    fun guess_plus_modify_writes_both() {
        // 批量：拍摄时间用推断、修改时间填死一个值 —— 两者互不覆盖
        val plan = TimeResolver.planOf(
            modify = LocalDateTime.of(2022, 2, 2, 2, 2),
            shotFollowsGuess = true
        )
        val r = TimeResolver.resolve(item(plan = plan), 0, followShot = false)
        assertEquals(LocalDateTime.of(2019, 4, 4, 16, 7, 36), r.shot)
        assertEquals(LocalDateTime.of(2022, 2, 2, 2, 2), r.modify)
    }

    @Test
    fun guess_without_inference_writes_nothing_for_shot() {
        val plan = TimeResolver.planOf(null, null, shotFollowsGuess = true)
        val r = TimeResolver.resolve(item(guess = null), 0, followShot = false)
        assertNull(r.shot)
        assertFalse(r.hasWork)
    }
}
