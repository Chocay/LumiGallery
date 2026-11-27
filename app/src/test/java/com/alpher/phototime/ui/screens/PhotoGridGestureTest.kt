package com.alpher.phototime.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoGridGestureTest {

    @Test
    fun `pinch step transitions one tier per gesture with continuous bridge scale`() {
        val width = 1080
        val gap = 3

        // 5 -> 8 at PINCH_DENSE_THRESHOLD (0.78)
        val step1 = computePinchStep(
            currentCols = 5,
            currentScale = 0.80f,
            dz = 0.96f, // 0.768 <= 0.78
            steppedThisGesture = false,
            gridWidth = width,
            gapPx = gap
        )
        assertTrue(step1.switched)
        assertEquals(8, step1.nextCols)
        // Visual cell width is preserved across the tier boundary: gs * cell(5) ~= bridge * cell(8)
        assertTrue("Expected bridgeScale > 1.0f, got ${step1.nextScale}", step1.nextScale > 1.15f)

        // Continuing to pinch in during the SAME gesture must NOT skip straight to 16 columns
        val step2 = computePinchStep(
            currentCols = step1.nextCols,
            currentScale = step1.nextScale,
            dz = 0.55f,
            steppedThisGesture = true,
            gridWidth = width,
            gapPx = gap
        )
        assertFalse(step2.switched)
        assertEquals(8, step2.nextCols)

        // Releasing and pinching out from 16 -> 8 at PINCH_SPARSE_THRESHOLD (1.28)
        val stepUp = computePinchStep(
            currentCols = 16,
            currentScale = 1.25f,
            dz = 1.05f, // 1.3125 >= 1.28
            steppedThisGesture = false,
            gridWidth = width,
            gapPx = gap
        )
        assertTrue(stepUp.switched)
        assertEquals(8, stepUp.nextCols)
        assertTrue("Expected bridgeScale < 1.0f, got ${stepUp.nextScale}", stepUp.nextScale < 0.85f)
    }

    @Test
    fun `pinch step refuses beyond min and max column bounds`() {
        val outAtMin = computePinchStep(
            currentCols = MIN_COLUMNS,
            currentScale = 1.20f,
            dz = 1.2f,
            steppedThisGesture = false,
            gridWidth = 1080,
            gapPx = 3
        )
        assertFalse(outAtMin.switched)
        assertEquals(MIN_COLUMNS, outAtMin.nextCols)

        val inAtTiny = computePinchStep(
            currentCols = TINY_COLUMNS,
            currentScale = 0.70f,
            dz = 0.9f,
            steppedThisGesture = false,
            gridWidth = 1080,
            gapPx = 2
        )
        assertFalse(inAtTiny.switched)
        assertEquals(TINY_COLUMNS, inAtTiny.nextCols)
    }

    @Test
    fun `anchor scroll target accounts for headers above anchor row`() {
        // Layout: [Header0 (120px)] + 10 cells (2 rows of 5 cols, 200px each) + [Header1 (120px)] + 5 cells (1 row)
        // Total 17 entries: idx 0=H, 1..10=C, 11=H, 12..16=C
        val isHeaders = listOf(
            true,
            false, false, false, false, false,
            false, false, false, false, false,
            true,
            false, false, false, false, false
        )
        // Anchor is entry 14 (row starting at idx 12), desired visual center Y = 340f (cell height = 200f => row top = 240f)
        // Rows above anchorRow(12..16):
        //   r=3: H1 (120px) -> acc = 120 (< 240)
        //   r=2: C(6..10) (200px) -> acc + 200 = 320 >= 240 => offset = 320 - 240 = 80px at index 6
        val target = computeAnchorScrollTarget(
            isHeaderFlags = isHeaders,
            anchorIndex = 14,
            columns = 5,
            anchorCenterY = 340f,
            cellHeightPx = 200f,
            headerHeightPx = 120f,
            gapPx = 0f
        )
        assertEquals(6, target.index)
        assertEquals(80, target.offsetPx)
    }

    @Test
    fun `drag selection range supports forward sweep reverse deselect and shrink back`() {
        val keys = listOf("a", "b", "c", "d", "e")
        val initial = setOf("a", "e")

        // Anchor on "b" (idx 1), drag forward to "d" (idx 3) with selectTarget = true
        val forward = computeDragSelectionRange(keys, initial, anchorIndex = 1, currentIndex = 3, selectTarget = true)
        assertEquals(setOf("a", "e", "b", "c", "d"), forward)

        // Slide back to "c" (idx 2): "d" reverts to baseSelection (not selected)
        val shrunk = computeDragSelectionRange(keys, initial, anchorIndex = 1, currentIndex = 2, selectTarget = true)
        assertEquals(setOf("a", "e", "b", "c"), shrunk)

        // Deselect sweep from "e" (idx 4) upward to "d" (idx 3) with selectTarget = false
        val deselect = computeDragSelectionRange(keys, forward, anchorIndex = 4, currentIndex = 3, selectTarget = false)
        assertEquals(setOf("a", "b", "c"), deselect)
    }
}
