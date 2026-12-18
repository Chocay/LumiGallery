package com.chocay.lumigallery.ui.screens

import com.chocay.lumigallery.ui.components.COL_TIERS
import com.chocay.lumigallery.ui.components.clampTierAccZoom
import com.chocay.lumigallery.ui.components.computeDualLayerTransforms
import com.chocay.lumigallery.ui.components.computeHeaderTransition
import com.chocay.lumigallery.ui.components.computeZeroBorderPivot
import com.chocay.lumigallery.ui.components.estimateCellCenterX
import com.chocay.lumigallery.ui.components.formatSelectionBadgeOrder
import com.chocay.lumigallery.ui.components.formatTierGroupHeaderTitle
import com.chocay.lumigallery.ui.components.moveReorderItem
import com.chocay.lumigallery.ui.components.isTierZoomDirectionAllowed
import com.chocay.lumigallery.ui.components.shouldSnapTierSwitch
import com.chocay.lumigallery.ui.components.tierDecodePxFor
import com.chocay.lumigallery.ui.components.tierGapFor
import com.chocay.lumigallery.ui.components.tierHeaderHeightFor
import androidx.compose.ui.unit.dp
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

    @Test
    fun `tier specs fixed at 5 8 16 with shared 256px bucket for 5 and 8 and 96px for 16`() {
        assertEquals(listOf(5, 8, 16), COL_TIERS)
        assertEquals(1.dp, tierGapFor(5))
        assertEquals(1.dp, tierGapFor(8))
        assertEquals(0.5.dp, tierGapFor(16))
        assertEquals(50.dp, tierHeaderHeightFor(5))
        assertEquals(50.dp, tierHeaderHeightFor(8))
        assertEquals(36.dp, tierHeaderHeightFor(16))
        assertEquals(256, tierDecodePxFor(5))
        assertEquals(256, tierDecodePxFor(8))
        assertEquals(96, tierDecodePxFor(16))
    }

    @Test
    fun `semantic group headers hide item count and show day location only on 5 cols`() {
        assertEquals("11月27日 · 重庆市，两江新区", formatTierGroupHeaderTitle("2026-11-27", "重庆市，两江新区", currentYear = 2026))
        assertEquals("2025年12月31日 · 重庆市，江北区", formatTierGroupHeaderTitle("2025-12-31", "重庆市，江北区", currentYear = 2026))
        assertEquals("11月27日", formatTierGroupHeaderTitle("2026-11-27", null, currentYear = 2026))
        assertEquals("2026年11月", formatTierGroupHeaderTitle("2026-11", null, currentYear = 2026))
        assertEquals("2026年", formatTierGroupHeaderTitle("2026", null, currentYear = 2026))
    }

    @Test
    fun `dual layer transforms keep dense layer bottom at scale ge 1 and use two-phase header merge split curves`() {
        // 5 -> 8 (merging): early stage keeps sparse layer opaque while groups pull closer, then fades cleanly
        val tEarlyIn = computeDualLayerTransforms(curCols = 5, targetCols = 8, progress = 0.20f)
        assertTrue(tEarlyIn.bottomIsTarget)
        assertTrue(tEarlyIn.bottomScale >= 1f)
        assertEquals(1f, tEarlyIn.topAlpha, 0.001f)

        val tMidIn = computeDualLayerTransforms(curCols = 5, targetCols = 8, progress = 0.55f)
        assertEquals(1.27f, tMidIn.bottomScale, 0.01f)
        assertEquals(1f, tMidIn.bottomAlpha, 0.001f)
        assertEquals(0.79375f, tMidIn.topScale, 0.001f)
        assertEquals(0.5f, tMidIn.topAlpha, 0.001f)

        // 16 -> 5 (splitting): bottom is 16 cols (1.0 -> 3.2), top is 5 cols (0.3125 -> 1.0)
        val tMidOut = computeDualLayerTransforms(curCols = 16, targetCols = 5, progress = 0.35f)
        assertFalse(tMidOut.bottomIsTarget)
        assertTrue(tMidOut.bottomScale >= 1f)
        assertEquals(1.77f, tMidOut.bottomScale, 0.01f)
        assertEquals(1f, tMidOut.bottomAlpha, 0.001f)
        assertEquals(0.5f, tMidOut.topAlpha, 0.001f)
    }

    @Test
    fun `header transition pulls merging groups closer first and opens space before fading split titles`() {
        // Merging 5 -> 8: at p=0.25 old titles fade rapidly while header gap collapses toward 0
        val mergeEarly = computeHeaderTransition(layerCols = 5, curCols = 5, targetCols = 8, progress = 0.25f)
        assertTrue(mergeEarly.heightFraction < 0.6f)
        assertTrue(mergeEarly.textAlpha < 0.15f)
        val mergeEnd = computeHeaderTransition(layerCols = 5, curCols = 5, targetCols = 8, progress = 0.60f)
        assertEquals(0f, mergeEnd.heightFraction, 0.001f)

        // Splitting 8 -> 5: at p=0.40 space has opened significantly while title stays hidden until space is ready
        val splitOpening = computeHeaderTransition(layerCols = 5, curCols = 8, targetCols = 5, progress = 0.40f)
        assertTrue(splitOpening.heightFraction > 0.35f)
        assertEquals(0f, splitOpening.textAlpha, 0.001f)
        val splitReady = computeHeaderTransition(layerCols = 5, curCols = 8, targetCols = 5, progress = 0.90f)
        assertEquals(1f, splitReady.heightFraction, 0.001f)
        assertEquals(1f, splitReady.textAlpha, 0.001f)
    }

    @Test
    fun `zero border pivot aligns anchor X between sparse and dense layers within viewport bounds`() {
        val ratio = 1.6f
        val sparseCx = 108f
        val denseCx = 67.5f
        val pivot = computeZeroBorderPivot(
            anchorCenterX = sparseCx,
            targetCenterX = denseCx,
            anchorCenterY = 500f,
            curCols = 5,
            targetCols = 8,
            viewportWidth = 1080f,
            viewportHeight = 2000f,
            minEdgePx = 72f
        )
        val ox = pivot.pivotFractionX * 1080f
        // On dense layer scaled by `ratio` around `ox`, `ox + ratio * (denseCx - ox)` should equal `sparseCx`
        val projectedDenseX = ox + ratio * (denseCx - ox)
        assertEquals(sparseCx, projectedDenseX, 0.5f)

        // Boundary clamp for oy (24dp minEdgePx)
        val topPivot = computeZeroBorderPivot(
            anchorCenterX = 540f,
            targetCenterX = 540f,
            anchorCenterY = 10f,
            curCols = 5,
            targetCols = 8,
            viewportWidth = 1080f,
            viewportHeight = 2000f,
            minEdgePx = 72f
        )
        assertEquals(72f / 2000f, topPivot.pivotFractionY, 0.0001f)
    }

    @Test
    fun `snap threshold accepts progress ge 0_35 or fast flick ge 0_18 and estimateCellCenterX maps columns`() {
        assertFalse(shouldSnapTierSwitch(progress = 0.34f, velocityPerSec = 0.2f))
        assertTrue(shouldSnapTierSwitch(progress = 0.35f, velocityPerSec = 0f))
        assertTrue(shouldSnapTierSwitch(progress = 0.18f, velocityPerSec = 0.85f))
        assertFalse(shouldSnapTierSwitch(progress = 0.17f, velocityPerSec = 2.0f))

        // Row layout: [Header, C0, C1, C2, C3, C4] under 5 cols with width 1000, gap 0 -> C2 center = 500
        val flags = listOf(true, false, false, false, false, false)
        assertEquals(500f, estimateCellCenterX(flags, entryIndex = 3, columns = 5, viewportWidth = 1000f, gapPx = 0f), 0.1f)
    }

    @Test
    fun `boundary tiers strictly forbid zooming larger at 5 cols and smaller at 16 cols with no rubber band buildup`() {
        // 5 cols: zooming out (larger, zoom > 1) is strictly forbidden; zooming in (smaller, zoom < 1) allowed
        assertFalse(isTierZoomDirectionAllowed(curCols = 5, zoomFactor = 1.25f))
        assertTrue(isTierZoomDirectionAllowed(curCols = 5, zoomFactor = 0.85f))
        assertEquals(1f, clampTierAccZoom(curCols = 5, candidateZoom = 1.40f), 0.0001f)
        assertEquals(0.80f, clampTierAccZoom(curCols = 5, candidateZoom = 0.80f), 0.0001f)

        // 16 cols: pinching in (smaller, zoom < 1) is strictly forbidden; zooming out (larger, zoom > 1) allowed
        assertFalse(isTierZoomDirectionAllowed(curCols = 16, zoomFactor = 0.75f))
        assertTrue(isTierZoomDirectionAllowed(curCols = 16, zoomFactor = 1.18f))
        assertEquals(1f, clampTierAccZoom(curCols = 16, candidateZoom = 0.65f), 0.0001f)
        assertEquals(1.30f, clampTierAccZoom(curCols = 16, candidateZoom = 1.30f), 0.0001f)

        // 8 cols: both directions allowed
        assertTrue(isTierZoomDirectionAllowed(curCols = 8, zoomFactor = 0.80f))
        assertTrue(isTierZoomDirectionAllowed(curCols = 8, zoomFactor = 1.20f))
    }

    @Test
    fun `drag selection preserves sweep direction and badge order caps at 999+`() {
        val keys = listOf("a", "b", "c", "d", "e")
        val base = linkedSetOf("a", "e")

        val forward = computeDragSelectionRange(keys, base, anchorIndex = 1, currentIndex = 3, selectTarget = true)
        assertEquals(listOf("a", "e", "b", "c", "d"), forward.toList())

        val backward = computeDragSelectionRange(keys, base, anchorIndex = 3, currentIndex = 1, selectTarget = true)
        assertEquals(listOf("a", "e", "d", "c", "b"), backward.toList())

        assertEquals("1", formatSelectionBadgeOrder(1))
        assertEquals("42", formatSelectionBadgeOrder(42))
        assertEquals("999", formatSelectionBadgeOrder(999))
        assertEquals("999+", formatSelectionBadgeOrder(1000))
        assertEquals("999+", formatSelectionBadgeOrder(2500))

        // Drag reorder list helper preserves all other items cleanly
        val list = listOf("p1", "p2", "p3", "p4")
        assertEquals(listOf("p3", "p1", "p2", "p4"), moveReorderItem(list, fromIndex = 2, toIndex = 0))
        assertEquals(listOf("p2", "p3", "p1", "p4"), moveReorderItem(list, fromIndex = 0, toIndex = 2))
        assertEquals(list, moveReorderItem(list, fromIndex = 1, toIndex = 1))
    }
}
