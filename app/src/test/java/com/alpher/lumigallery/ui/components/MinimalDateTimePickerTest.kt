package com.alpher.lumigallery.ui.components

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MinimalDateTimePickerTest {

    @Test
    fun parse_standard_formats_with_and_without_seconds() {
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 13, 24, 5),
            DateTimeSmartParser.parse("2026-11-27 13:24:05", enableSeconds = true, enableSmartPaste = false)
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 13, 24, 0),
            DateTimeSmartParser.parse("2026-11-27 13:24", enableSeconds = false, enableSmartPaste = false)
        )
        // 禁用秒时，即便粘贴含秒格式也归一化到 00 秒
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 13, 24, 0),
            DateTimeSmartParser.parse("2026-11-27 13:24:59", enableSeconds = false, enableSmartPaste = true)
        )
    }

    @Test
    fun smart_paste_recognizes_all_requested_variants() {
        assertEquals(
            LocalDateTime.of(2026, 12, 8, 9, 5, 38),
            DateTimeSmartParser.parse("2026/12/08 09:05:38")
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 8, 9, 5, 38),
            DateTimeSmartParser.parse("2026.12.08 09:05:38")
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 27, 18, 45, 20),
            DateTimeSmartParser.parse("20261127184520")
        )
        assertEquals(
            LocalDateTime.of(2026, 11, 25, 20, 15, 9),
            DateTimeSmartParser.parse("2026年11月25日 20时15分09秒")
        )
        assertEquals(
            LocalDateTime.of(2026, 2, 20, 22, 29, 18),
            DateTimeSmartParser.parse("IMG_20260220_222918.jpg")
        )
    }

    @Test
    fun strict_calendar_rejects_impossible_dates_and_out_of_range_times() {
        assertNull(DateTimeSmartParser.parse("2026-02-30 12:00:00"))
        assertNull(DateTimeSmartParser.parse("2025-02-29 12:00:00"))
        // 2024 闰年 2 月 29 日合法
        assertEquals(
            LocalDateTime.of(2024, 2, 29, 12, 0, 0),
            DateTimeSmartParser.parse("2024-02-29 12:00:00")
        )
        assertNull(DateTimeSmartParser.parse("2026-11-27 25:00:00"))
        assertNull(DateTimeSmartParser.parse("2026-11-27 12:60:00"))
        assertNull(DateTimeSmartParser.parse("2026-11-27 12:00:60"))
        assertNull(DateTimeSmartParser.parse("not a date"))
    }

    @Test
    fun calendar_grid_has_42_sunday_first_days() {
        val grid = calendarGridDays(YearMonth.of(2026, 11))
        assertEquals(42, grid.size)
        // 2026-11-01 本身是周日，首格就是 2026-11-01
        assertEquals(LocalDate.of(2026, 11, 1), grid.first())
        assertEquals(LocalDate.of(2026, 12, 12), grid.last())
    }

    @Test
    fun bottom_sheet_drag_guard_locks_during_protected_touches_and_clears_on_outside_touch() {
        val guard = BottomSheetDragGuard()
        assertFalse(guard.isLocked(1000L))

        guard.onProtectedPointerDown()
        guard.onProtectedPointerDown()
        assertEquals(2, guard.activeProtectedTouches)
        assertTrue(guard.isLocked(1000L))

        guard.onProtectedPointerEnd(1100L)
        assertEquals(1, guard.activeProtectedTouches)
        assertTrue(guard.isLocked(1500L))

        // 最后一个受保护触点抬起后，保留短暂防甩动冷却窗口（300ms）
        guard.onProtectedPointerEnd(1200L)
        assertEquals(0, guard.activeProtectedTouches)
        assertTrue(guard.isLocked(1450L))
        assertFalse(guard.isLocked(1550L))

        // 在卡片外新起手触摸时立即清掉冷却，不阻碍卡片外下拉关闭抽屉
        guard.onProtectedPointerDown()
        guard.onProtectedPointerEnd(2000L)
        assertTrue(guard.isLocked(2050L))
        guard.clearCooldownIfIdle()
        assertFalse(guard.isLocked(2050L))

        assertFalse(guard.isWheelTouchActive)
        guard.onWheelPointerDown()
        assertTrue(guard.isWheelTouchActive)
        guard.onWheelPointerEnd()
        assertFalse(guard.isWheelTouchActive)
    }

    @Test
    fun circular_wheel_target_takes_shortest_path_across_wraparound() {
        // 24 小时滚轮从 23 到 00 应向正方向移动 1 格而非倒退 23 格
        assertEquals(4800, nearestCircularWheelIndex(currentRawIndex = 4799, targetModValue = 0, count = 24, virtualCount = 9600))
        // 从 01 到 23 应向负方向移动 2 格
        assertEquals(4799, nearestCircularWheelIndex(currentRawIndex = 4801, targetModValue = 23, count = 24, virtualCount = 9600))
        // 60 分秒滚轮从 58 到 01 应前进 3 格
        assertEquals(12001, nearestCircularWheelIndex(currentRawIndex = 11998, targetModValue = 1, count = 60, virtualCount = 24000))
    }
}
