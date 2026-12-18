package com.chocay.lumigallery.time

import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.TimePlan
import com.chocay.lumigallery.model.TimeSource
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
        val r = TimeResolver.resolve(item(guess = null, plan = plan), 0, followShot = false)
        assertNull(r.shot)
        assertFalse(r.hasWork)
    }

    @Test
    fun batch_mixed_missing_and_unchanged_photos_never_block_other_photos() {
        val tGuess = LocalDateTime.of(2026, 11, 27, 10, 0, 0)
        val tOther = LocalDateTime.of(2026, 11, 27, 15, 30, 0)
        val plan = TimeResolver.planOf(shot = null, modify = null, modifyFollowsShot = true, shotFollowsGuess = true)

        val noGuessNoExif = item(guess = null, exif = null, plan = plan)
        val alreadyAligned = item(guess = tGuess, exif = tGuess, plan = plan).copy(mediaModify = tGuess)
        val needsWrite = item(guess = tOther, exif = null, plan = plan)

        val batch = listOf(noGuessNoExif, alreadyAligned, needsWrite)
        val actionable = batch.mapNotNull { p ->
            val t = TimeResolver.resolve(p, 0L, followShot = false)
            if (!t.hasWork) return@mapNotNull null
            val step = WriteDecider.decide(p, t, gpsProvided = false)
            if (step.skipEntirely) null else (p to t)
        }
        assertEquals(1, actionable.size)
        assertEquals(tOther, actionable[0].second.shot)
        assertEquals(tOther, actionable[0].second.modify)
    }

    @Test
    fun batch_only_modify_only_shot_and_both_preserve_unrelated_fields() {
        val fixedShot = LocalDateTime.of(2025, 1, 1, 9, 0, 0)
        val fixedModify = LocalDateTime.of(2025, 1, 2, 18, 0, 0)
        val origExif = LocalDateTime.of(2024, 6, 1, 12, 0, 0)
        val origMod = LocalDateTime.of(2026, 11, 20, 21, 0, 0)

        // 1) 仅批量设置拍摄时间：修改时间应保留原值（restoreMtime）
        val onlyShotPlan = TimeResolver.planOf(shot = fixedShot, modify = null)
        val p1 = item(exif = origExif, plan = onlyShotPlan).copy(mediaModify = origMod)
        val t1 = TimeResolver.resolve(p1, 0L, followShot = false)
        val d1 = WriteDecider.decide(p1, t1, gpsProvided = false)
        assertTrue(d1.writeExif)
        assertNull(d1.targetMtime)
        assertTrue(d1.restoreMtime)

        // 2) 仅批量设置修改时间：不触碰 EXIF
        val onlyModPlan = TimeResolver.planOf(shot = null, modify = fixedModify)
        val p2 = item(exif = origExif, plan = onlyModPlan).copy(mediaModify = origMod)
        val t2 = TimeResolver.resolve(p2, 0L, followShot = false)
        val d2 = WriteDecider.decide(p2, t2, gpsProvided = false)
        assertFalse(d2.writeExif)
        assertEquals(fixedModify, d2.targetMtime)
        assertFalse(d2.skipEntirely)

        // 3) 同时批量设置拍摄时间与修改时间
        val bothPlan = TimeResolver.planOf(shot = fixedShot, modify = fixedModify)
        val p3 = item(exif = origExif, plan = bothPlan).copy(mediaModify = origMod)
        val t3 = TimeResolver.resolve(p3, 0L, followShot = false)
        val d3 = WriteDecider.decide(p3, t3, gpsProvided = false)
        assertTrue(d3.writeExif)
        assertEquals(fixedModify, d3.targetMtime)
        assertFalse(d3.restoreMtime)
    }

    @Test
    fun resolveForRename_prefers_real_exif_over_filename_guess_when_auto() {
        val exifShot = LocalDateTime.of(2024, 3, 5, 9, 7, 8)
        val wrongNameGuess = LocalDateTime.of(2026, 12, 7, 20, 0, 0)
        // 默认 AUTO 模式下，即使旧文件名/mtime 推断出别的时间，重命名也必须以 EXIF 拍摄时间为准
        assertEquals(
            exifShot,
            TimeResolver.resolveForRename(item(guess = wrongNameGuess, exif = exifShot, plan = TimePlan.AUTO))
        )
        // 仅手动修改了文件修改时间（shot=null），仍优先用 EXIF 拍摄时间
        val onlyMod = TimeResolver.planOf(shot = null, modify = LocalDateTime.of(2025, 1, 1, 0, 0, 0))
        assertEquals(
            exifShot,
            TimeResolver.resolveForRename(item(guess = wrongNameGuess, exif = exifShot, plan = onlyMod))
        )
        // 手动指定了新拍摄时间时，优先用手动值
        val manualShot = LocalDateTime.of(2024, 6, 1, 12, 30, 0)
        assertEquals(
            manualShot,
            TimeResolver.resolveForRename(
                item(guess = wrongNameGuess, exif = exifShot, plan = TimeResolver.planOf(shot = manualShot))
            )
        )
        // 手动勾选「拍摄时间用推断时间」时尊重用户选择
        assertEquals(
            wrongNameGuess,
            TimeResolver.resolveForRename(
                item(guess = wrongNameGuess, exif = exifShot, plan = TimeResolver.planOf(shotFollowsGuess = true))
            )
        )
        // 缺少 EXIF 时兜底使用推断时间
        assertEquals(
            wrongNameGuess,
            TimeResolver.resolveForRename(item(guess = wrongNameGuess, exif = null, plan = TimePlan.AUTO))
        )
    }

    @Test
    fun buildBatchPlans_stepOneSecond_progresses_shot_and_modify_in_selection_order() {
        val g1 = LocalDateTime.of(2024, 5, 1, 10, 0, 0)
        val g2 = LocalDateTime.of(2024, 5, 1, 12, 30, 0)
        val g3 = LocalDateTime.of(2024, 5, 2, 8, 15, 0)
        val p1 = item(guess = g1, exif = g1).copy(file = File("p1.jpg"))
        val p2 = item(guess = g2, exif = g2).copy(file = File("p2.jpg"))
        val p3 = item(guess = g3, exif = g3).copy(file = File("p3.jpg"))
        val ordered = listOf(p2, p1, p3)

        // 1) 勾选「使用推算时间」+「按序递进1秒」+「跟随拍摄时间」：
        // 以所选照片中最早（最小）的推算时间 g1 为基准，按勾选顺序依次 +0s / +1s / +2s
        val guessPlans = TimeResolver.buildBatchPlans(
            orderedItems = ordered,
            shot = null,
            modify = null,
            followShot = true,
            useGuess = true,
            stepOneSecond = true
        )
        assertEquals(listOf(p2.path, p1.path, p3.path), guessPlans.map { it.first })
        val resolvedGuess = ordered.zip(guessPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertEquals(listOf(g1, g1.plusSeconds(1), g1.plusSeconds(2)), resolvedGuess.map { it.shot })
        assertEquals(listOf(g1, g1.plusSeconds(1), g1.plusSeconds(2)), resolvedGuess.map { it.modify })

        // 1b) 降序列表下勾选「使用推算时间」+「按序递进1秒」：仍以最小推算时间 g1 为基准，首项最大 (+2s) 尾项最小 (+0s)
        val descGuessPlans = TimeResolver.buildBatchPlans(
            orderedItems = ordered,
            shot = null,
            modify = null,
            followShot = true,
            useGuess = true,
            stepOneSecond = true,
            descendingOrder = true
        )
        val resolvedDescGuess = ordered.zip(descGuessPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertEquals(
            listOf(g1.plusSeconds(2), g1.plusSeconds(1), g1),
            resolvedDescGuess.map { it.shot }
        )
        assertEquals(
            listOf(g1.plusSeconds(2), g1.plusSeconds(1), g1),
            resolvedDescGuess.map { it.modify }
        )

        // 1c) 首张勾选照片缺少推算时间时，只要其余勾选项有推算时间，依然取其中的最小推算时间作为基准
        val pNoGuess = item(guess = null, exif = null).copy(file = File("p0.jpg"))
        val mixedOrdered = listOf(pNoGuess, p3, p1)
        val mixedPlans = TimeResolver.buildBatchPlans(
            orderedItems = mixedOrdered,
            shot = null,
            modify = null,
            followShot = true,
            useGuess = true,
            stepOneSecond = true
        )
        val resolvedMixed = mixedOrdered.zip(mixedPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertEquals(listOf(g1, g1.plusSeconds(1), g1.plusSeconds(2)), resolvedMixed.map { it.shot })

        // 2) 手动输入固定拍摄时间 +「按序递进1秒」，不改修改时间：依次 +0s / +1s / +2s，modify 保留 null
        val manualBase = LocalDateTime.of(2025, 1, 1, 9, 0, 0)
        val manualPlans = TimeResolver.buildBatchPlans(
            orderedItems = ordered,
            shot = manualBase,
            modify = null,
            followShot = false,
            useGuess = false,
            stepOneSecond = true
        )
        val resolvedManual = ordered.zip(manualPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertEquals(
            listOf(manualBase, manualBase.plusSeconds(1), manualBase.plusSeconds(2)),
            resolvedManual.map { it.shot }
        )
        assertTrue(resolvedManual.all { it.modify == null })

        // 3) 仅手填修改时间 +「按序递进1秒」：拍摄时间不动，修改时间依次 +0s / +1s / +2s
        val modBase = LocalDateTime.of(2025, 6, 1, 18, 0, 0)
        val modOnlyPlans = TimeResolver.buildBatchPlans(
            orderedItems = ordered,
            shot = null,
            modify = modBase,
            followShot = false,
            useGuess = false,
            stepOneSecond = true
        )
        val resolvedModOnly = ordered.zip(modOnlyPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertTrue(resolvedModOnly.all { it.shot == null })
        assertEquals(
            listOf(modBase, modBase.plusSeconds(1), modBase.plusSeconds(2)),
            resolvedModOnly.map { it.modify }
        )

        // 4) 默认未选中「按序递进1秒」+ 勾选「使用推算时间」：每张保持使用各自的推算时间
        val normalPlans = TimeResolver.buildBatchPlans(
            orderedItems = ordered,
            shot = null,
            modify = null,
            followShot = false,
            useGuess = true,
            stepOneSecond = false
        )
        val resolvedNormal = ordered.zip(normalPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertEquals(listOf(g2, g1, g3), resolvedNormal.map { it.shot })

        // 5) 降序列表下（descendingOrder = true）：第 1 项取最大时间 (+2s)，最后 1 项取基准时间 (+0s)
        val descPlans = TimeResolver.buildBatchPlans(
            orderedItems = ordered,
            shot = manualBase,
            modify = null,
            followShot = true,
            useGuess = false,
            stepOneSecond = true,
            descendingOrder = true
        )
        val resolvedDesc = ordered.zip(descPlans).map { (p, pair) ->
            TimeResolver.resolve(p.copy(plan = pair.second), shiftSeconds = 0L, followShot = false)
        }
        assertEquals(
            listOf(manualBase.plusSeconds(2), manualBase.plusSeconds(1), manualBase),
            resolvedDesc.map { it.shot }
        )
        assertEquals(
            listOf(manualBase.plusSeconds(2), manualBase.plusSeconds(1), manualBase),
            resolvedDesc.map { it.modify }
        )
    }
}
