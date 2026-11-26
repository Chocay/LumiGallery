package com.alpher.phototime.ui.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OrbitAdaptiveLayoutTest {

    @Test
    fun unobstructedNodePrefersTopOrbit() {
        val res = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("a", 200f, 300f, 54f, 61f)),
            trackSamplesDp = emptyList(),
            pinCenterDp = null,
            viewportWidthDp = 400f,
            viewportHeightDp = 700f
        ).single()
        assertEquals(-90f, res.angleDeg, 1e-3f)
        assertTrue(res.cardCenterYDp < 300f)
    }

    @Test
    fun pinAboveAnchorPushesCardAwayFromPinBody() {
        // 定位针位于锚点正上方附近 (200, 265)，正上方卡片会严重撞针，应避向左右或下方
        val res = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("a", 200f, 300f, 54f, 61f)),
            trackSamplesDp = emptyList(),
            pinCenterDp = OrbitPointDp(200f, 265f),
            viewportWidthDp = 400f,
            viewportHeightDp = 700f
        ).single()
        assertTrue("期望避开正上方定位针，实际角度=${res.angleDeg}", abs(res.angleDeg + 90f) >= 59f)
    }

    @Test
    fun cardAvoidsTrackCurveAndViewportTopEdge() {
        // 节点贴近顶部安全区 (y=56dp) 且下方经过水平轨迹，应避向安全区内部无轨迹空位
        val track = sampleSmoothTrackPointsDp(
            listOf(OrbitPointDp(100f, 200f), OrbitPointDp(220f, 160f), OrbitPointDp(320f, 200f))
        )
        assertTrue(track.size >= 20)
        val res = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("top", 200f, 65f, 54f, 61f)),
            trackSamplesDp = track,
            pinCenterDp = null,
            viewportWidthDp = 400f,
            viewportHeightDp = 700f
        ).single()
        assertTrue("卡片顶边应在安全区内部: y=${res.cardCenterYDp}", res.cardCenterYDp - 30.5f >= 40f)
    }

    @Test
    fun adjacentNodesSpreadApartToAvoidCardOverlap() {
        val res = solveOrbitPlacementsDp(
            nodes = listOf(
                OrbitNodeInput("n1", 180f, 300f, 54f, 61f),
                OrbitNodeInput("n2", 215f, 300f, 54f, 61f)
            ),
            trackSamplesDp = emptyList(),
            pinCenterDp = null,
            viewportWidthDp = 400f,
            viewportHeightDp = 700f
        )
        assertEquals(2, res.size)
        val dx = abs(res[0].cardCenterXDp - res[1].cardCenterXDp)
        val dy = abs(res[0].cardCenterYDp - res[1].cardCenterYDp)
        assertTrue("相邻节点卡片应拉开错位 ($dx, $dy)", dx >= 40f || dy >= 45f)
    }

    @Test
    fun hysteresisPreventsSnapOnTie() {
        // 已落在右下 60° 时，即使上下得分接近也应保持原位避免抽搐
        val res = solveOrbitPlacementsDp(
            nodes = listOf(
                OrbitNodeInput(
                    id = "a",
                    anchorXDp = 200f,
                    anchorYDp = 300f,
                    cardWidthDp = 54f,
                    cardHeightDp = 61f,
                    prevCardCenterXDp = 239f,
                    prevCardCenterYDp = 325f
                )
            ),
            trackSamplesDp = emptyList(),
            pinCenterDp = null,
            viewportWidthDp = 400f,
            viewportHeightDp = 700f
        ).single()
        assertTrue("滞回成本应抑制微小权重下的跨象限跳变，实际角度=${res.angleDeg}", res.angleDeg > -60f)
    }
}
