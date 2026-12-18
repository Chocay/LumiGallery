package com.alpher.lumigallery.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GalleryFastScrollerTest {

    @Test
    fun `buildFastScrollYearAnchors computes ordered ratios clamped within track bounds`() {
        val years = listOf(2026, 2026, 2026, null, 2025, 2025, 2023)
        val anchors = buildFastScrollYearAnchors(years) { it }
        assertEquals(3, anchors.size)
        assertEquals(2026, anchors[0].year)
        assertEquals(0, anchors[0].firstItemIndex)
        assertEquals(0.02f, anchors[0].ratio, 0.001f)

        assertEquals(2025, anchors[1].year)
        assertEquals(4, anchors[1].firstItemIndex)
        assertEquals(4f / 6f, anchors[1].ratio, 0.001f)

        assertEquals(2023, anchors[2].year)
        assertEquals(6, anchors[2].firstItemIndex)
        assertEquals(0.98f, anchors[2].ratio, 0.001f)
    }

    @Test
    fun `yearMonthKeyOf and yearOfDateText parse Chinese bubble date text cleanly`() {
        assertEquals("2026年11月", yearMonthKeyOf("2026年11月27日"))
        assertEquals("2025年1月", yearMonthKeyOf("2025年1月3日"))
        assertNull(yearMonthKeyOf("无时间"))
        assertEquals(2026, yearOfDateText("2026年11月27日"))
        assertNull(yearOfDateText("无时间"))
    }

    @Test
    fun `computeFastScrollTargetIndex maps drag fraction across scrollable range without premature bottoming`() {
        // 100 items, 25 visible -> scrollable first-item range is 0..75
        assertEquals(0, computeFastScrollTargetIndex(0f, totalItems = 100, visibleItems = 25))
        assertEquals(38, computeFastScrollTargetIndex(0.5f, totalItems = 100, visibleItems = 25))
        assertEquals(99, computeFastScrollTargetIndex(1f, totalItems = 100, visibleItems = 25))
        assertEquals(0, computeFastScrollTargetIndex(0.5f, totalItems = 1, visibleItems = 1))
    }

    @Test
    fun `computeGridScrollProgress is strictly continuous across 5-column row boundaries without teleporting`() {
        // 50 项（10 行 × 5 列），每屏可见 20 项（4 行）
        // 第 0 行即将滚出顶部（topFrac = 1.0）与第 1 行刚到顶部（firstIndex = 5, topFrac = 0.0）必须严丝合缝无跳变
        val endOfRow0 = computeGridScrollProgress(
            totalItems = 50,
            firstIndex = 0,
            firstRowCount = 5,
            firstTopScrolledFrac = 1.0f,
            lastIndex = 24,
            lastRowCount = 5,
            lastBottomRemainFrac = 0.0f,
            canScrollBackward = true,
            canScrollForward = true
        )
        val startOfRow1 = computeGridScrollProgress(
            totalItems = 50,
            firstIndex = 5,
            firstRowCount = 5,
            firstTopScrolledFrac = 0.0f,
            lastIndex = 24,
            lastRowCount = 5,
            lastBottomRemainFrac = 0.0f,
            canScrollBackward = true,
            canScrollForward = true
        )
        assertEquals(endOfRow0, startOfRow1, 0.0001f)

        // 中途 50% 滚过第 0 行时，进度应平滑位于 0 与 row1 的正中间（不再卡在 1/5 然后瞬间跳 4 格）
        val midRow0 = computeGridScrollProgress(
            totalItems = 50,
            firstIndex = 0,
            firstRowCount = 5,
            firstTopScrolledFrac = 0.5f,
            lastIndex = 24,
            lastRowCount = 5,
            lastBottomRemainFrac = 0.5f,
            canScrollBackward = true,
            canScrollForward = true
        )
        assertEquals(2.5f / 30f, midRow0, 0.005f)
    }
}
