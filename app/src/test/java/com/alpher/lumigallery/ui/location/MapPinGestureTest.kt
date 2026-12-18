package com.alpher.lumigallery.ui.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapPinGestureTest {

    @Test
    fun `pin hit box generously covers teardrop head and tip without spilling far outside`() {
        val pinX = 500f
        val pinY = 900f
        val halfW = 84f
        val above = 168f
        val below = 42f

        // Exact tip
        assertTrue(isPointInPinHitBox(500f, 900f, pinX, pinY, halfW, above, below))
        // Upper circular body of teardrop (~30dp above tip)
        assertTrue(isPointInPinHitBox(530f, 810f, pinX, pinY, halfW, above, below))
        // Slightly below tip
        assertTrue(isPointInPinHitBox(495f, 930f, pinX, pinY, halfW, above, below))
        // Far away from pin must return false so map pan/tap is untouched
        assertFalse(isPointInPinHitBox(300f, 850f, pinX, pinY, halfW, above, below))
        assertFalse(isPointInPinHitBox(500f, 650f, pinX, pinY, halfW, above, below))
        assertFalse(isPointInPinHitBox(500f, 980f, pinX, pinY, halfW, above, below))
    }

    @Test
    fun `shifted drag screen y lifts pin upward only when dragging`() {
        assertEquals(900f, shiftedDragScreenY(900f, isDragging = false, dragOffsetYPx = -156f), 0.01f)
        assertEquals(744f, shiftedDragScreenY(900f, isDragging = true, dragOffsetYPx = -156f), 0.01f)
    }
}
