package com.chocay.lumigallery.time

import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.TargetTimes
import com.chocay.lumigallery.model.TimeSource
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WriteDeciderTest {

    private val t0 = LocalDateTime.of(2019, 4, 4, 16, 7, 36)
    private val t1 = LocalDateTime.of(2019, 4, 5, 10, 0, 0)

    private fun item(
        exif: LocalDateTime? = null,
        hasGps: Boolean = false,
        writable: Boolean = true
    ) = PhotoItem(
        file = File("test.jpg"),
        exifTime = exif,
        mediaModify = LocalDateTime.of(2026, 11, 20, 21, 0),
        hasGps = hasGps,
        guessTime = t0,
        guessSource = TimeSource.FILENAME,
        guessNote = null,
        writable = writable
    )

    @Test
    fun writes_exif_when_value_differs() {
        val s = WriteDecider.decide(item(exif = null), TargetTimes(shot = t0, modify = t0), false)
        assertTrue(s.writeExif)
        assertFalse(s.skipEntirely)
        assertTrue(s.updateTaken)
        assertTrue(s.updateModified)
    }

    @Test
    fun skips_exif_when_already_equal() {
        // EXIF 已经是目标值 → 不要重写，避免动文件（MakerNotes 会丢）
        val s = WriteDecider.decide(item(exif = t0), TargetTimes(shot = t0, modify = null), false)
        assertFalse(s.writeExif)
        assertTrue(s.skipEntirely)
    }

    @Test
    fun only_shot_changed_must_restore_mtime() {
        // 核心场景：只改拍摄时间时，写 EXIF 踩掉的 mtime 必须恢复
        val s = WriteDecider.decide(item(exif = null), TargetTimes(shot = t1, modify = null), false)
        assertTrue(s.writeExif)
        assertTrue(s.restoreMtime)
        assertNull(s.targetMtime)
        assertTrue(s.updateModified)
    }

    @Test
    fun explicit_modify_wins_over_restore() {
        val s = WriteDecider.decide(item(exif = null), TargetTimes(shot = t1, modify = t1), false)
        assertTrue(s.writeExif)
        assertFalse(s.restoreMtime)
        assertTrue(s.targetMtime == t1)
    }

    @Test
    fun modify_only_does_not_touch_exif() {
        val s = WriteDecider.decide(item(exif = t0), TargetTimes(shot = null, modify = t1), false)
        assertFalse(s.writeExif)
        assertFalse(s.skipEntirely)
        assertFalse(s.restoreMtime)
        assertFalse(s.updateTaken)
        assertTrue(s.updateModified)
    }

    @Test
    fun heic_warns_and_skips_exif_but_still_updates_media() {
        val s = WriteDecider.decide(
            item(exif = null, writable = false),
            TargetTimes(shot = t1, modify = t1),
            gpsProvided = false
        )
        assertTrue(s.warnNoExif)
        assertFalse(s.writeExif)
        assertFalse(s.skipEntirely)
        // EXIF 写不进去就别动 DATE_TAKEN，否则相册显示的拍摄时间和 EXIF 对不上
        assertFalse(s.updateTaken)
        assertTrue(s.updateModified)
    }

    @Test
    fun gps_request_forces_exif_rewrite_even_if_time_same() {
        val s = WriteDecider.decide(
            item(exif = t0, hasGps = false),
            TargetTimes(shot = t0, modify = null),
            gpsProvided = true
        )
        assertTrue(s.writeExif)
    }

    @Test
    fun existing_gps_no_need_to_rewrite() {
        val s = WriteDecider.decide(
            item(exif = t0, hasGps = true),
            TargetTimes(shot = t0, modify = null),
            gpsProvided = true
        )
        assertFalse(s.writeExif)
        assertTrue(s.skipEntirely)
    }

    @Test
    fun nothing_to_do_when_all_null() {
        val s = WriteDecider.decide(item(exif = t0), TargetTimes(), false)
        assertTrue(s.skipEntirely)
        assertFalse(s.updateTaken)
        assertFalse(s.updateModified)
    }

    @Test
    fun skips_entirely_when_shot_and_modify_both_match_existing() {
        // 即使表单把当前拍摄时间、当前修改时间一并填回，只要与文件现有值一致就应完全跳过
        val existingModifyWithMs = LocalDateTime.of(2026, 11, 20, 21, 0, 5, 432_000_000)
        val sameSecondModify = LocalDateTime.of(2026, 11, 20, 21, 0, 5)
        val photo = item(exif = t0).copy(mediaModify = existingModifyWithMs)

        val s = WriteDecider.decide(
            photo,
            TargetTimes(shot = t0, modify = sameSecondModify),
            gpsProvided = false
        )
        assertTrue(s.skipEntirely)
        assertFalse(s.writeExif)
        assertNull(s.targetMtime)
        assertFalse(s.updateTaken)
        assertFalse(s.updateModified)
    }

    @Test
    fun shot_only_change_ignores_unchanged_modify_and_restores_mtime() {
        // 用户只改了拍摄时间，修改时间保留预填的当前值 → 写 EXIF 后应恢复原 mtime，不应重设修改时间
        val existingModify = LocalDateTime.of(2026, 11, 20, 21, 0, 5)
        val photo = item(exif = t0).copy(mediaModify = existingModify)

        val s = WriteDecider.decide(
            photo,
            TargetTimes(shot = t1, modify = existingModify),
            gpsProvided = false
        )
        assertFalse(s.skipEntirely)
        assertTrue(s.writeExif)
        assertTrue(s.restoreMtime)
        assertNull(s.targetMtime)
        assertTrue(s.updateTaken)
        assertTrue(s.updateModified)
    }
}
