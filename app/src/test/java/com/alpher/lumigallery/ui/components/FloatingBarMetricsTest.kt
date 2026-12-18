package com.alpher.lumigallery.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingBarMetricsTest {

    @Test
    fun gestureNavClearsIndicatorAndMatchesHorizontalMargin() {
        val m = computeFloatingBarMetrics(navBottomDp = 20f, screenBottomCornerDp = 46f)
        assertEquals(20f, m.horizontalMargin.value, 0.01f)
        assertEquals(26f, m.bottomMargin.value, 0.01f)
        assertTrue(m.bottomMargin.value > 20f)
        assertEquals(26f, m.cornerRadius.value, 0.01f)
        assertEquals(62f, m.barHeight.value, 0.01f)
    }

    @Test
    fun shortGestureInsetClampsBottomMarginToHorizontalMargin() {
        val m = computeFloatingBarMetrics(navBottomDp = 12f, screenBottomCornerDp = 48f)
        assertEquals(20f, m.horizontalMargin.value, 0.01f)
        assertEquals(20f, m.bottomMargin.value, 0.01f)
        assertEquals(28f, m.cornerRadius.value, 0.01f)
    }

    @Test
    fun hiddenGestureBarUsesSymmetricConcentricMargins() {
        val m = computeFloatingBarMetrics(navBottomDp = 0f, screenBottomCornerDp = 0f)
        assertEquals(20f, m.horizontalMargin.value, 0.01f)
        assertEquals(20f, m.bottomMargin.value, 0.01f)
        assertEquals(26f, m.cornerRadius.value, 0.01f)
    }

    @Test
    fun threeButtonNavSitsAboveNavBar() {
        val m = computeFloatingBarMetrics(navBottomDp = 48f, screenBottomCornerDp = 50f)
        assertEquals(20f, m.horizontalMargin.value, 0.01f)
        assertEquals(58f, m.bottomMargin.value, 0.01f)
        assertEquals(30f, m.cornerRadius.value, 0.01f)
    }

    @Test
    fun extremeCornerRadiusClampsToSafeRange() {
        val small = computeFloatingBarMetrics(navBottomDp = 16f, screenBottomCornerDp = 28f)
        val large = computeFloatingBarMetrics(navBottomDp = 16f, screenBottomCornerDp = 72f)
        assertEquals(24f, small.cornerRadius.value, 0.01f)
        assertEquals(30f, large.cornerRadius.value, 0.01f)
    }

    @Test
    fun sheetCornerMatchesPhysicalScreenCornerWithSafeBounds() {
        assertEquals(30f, computeSheetCornerRadiusDp(0f).value, 0.01f)
        assertEquals(24f, computeSheetCornerRadiusDp(16f).value, 0.01f)
        assertEquals(38f, computeSheetCornerRadiusDp(38f).value, 0.01f)
        assertEquals(44f, computeSheetCornerRadiusDp(56f).value, 0.01f)
    }
}
