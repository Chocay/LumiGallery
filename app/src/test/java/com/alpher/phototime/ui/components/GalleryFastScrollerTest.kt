package com.alpher.phototime.ui.components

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
}
