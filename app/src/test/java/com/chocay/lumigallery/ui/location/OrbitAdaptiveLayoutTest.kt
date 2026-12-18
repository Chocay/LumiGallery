package com.chocay.lumigallery.ui.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class OrbitAdaptiveLayoutTest {

    @Test
    fun unobstructedNodeStaysInPlaceWithoutAnchorOrStem() {
        // 即使靠近视口顶边也不再避让屏幕边缘；无碰撞时锚点落在时间胶囊正下方（offsetY = -halfH）且无需显示锚点与连线
        val res = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("a", 200f, 15f, 54f, 61f)),
            trackSamplesDp = emptyList(),
            pinCenterDp = null
        ).single()
        assertFalse(res.needsAvoidance)
        assertEquals(0f, res.offsetXDp, 1e-3f)
        assertEquals(-30.5f, res.offsetYDp, 1e-3f)
        assertEquals(200f, res.cardCenterXDp, 1e-3f)
        assertEquals(-15.5f, res.cardCenterYDp, 1e-3f)
    }

    @Test
    fun pinOverlapPushesCardAwayAndShowsAnchorStem() {
        val res = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("a", 200f, 300f, 54f, 61f)),
            trackSamplesDp = emptyList(),
            pinCenterDp = OrbitPointDp(200f, 295f)
        ).single()
        assertTrue(res.needsAvoidance)
        assertTrue("卡片中心应避开定位针排斥区", kotlin.math.hypot(res.cardCenterXDp - 200f, res.cardCenterYDp - 295f) >= 42f)
    }

    @Test
    fun isolatedNodeOnTrackStaysInPlaceWhileCollidingNodeAvoidsTrack() {
        val track = sampleSmoothTrackPointsDp(
            listOf(OrbitPointDp(100f, 200f), OrbitPointDp(200f, 160f), OrbitPointDp(320f, 200f))
        )
        assertTrue(track.size >= 20)
        // 未碰到其他缩略图或定位针时：保持在锚点正上方，不显示锚点连线
        val isolated = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("mid", 200f, 160f, 54f, 61f)),
            trackSamplesDp = track,
            pinCenterDp = null
        ).single()
        assertFalse(isolated.needsAvoidance)
        assertEquals(-30.5f, isolated.offsetYDp, 1e-3f)

        // 当与定位针碰撞必须避让时，会优先选避开脉冲线段的环绕安全方位
        val withPin = solveOrbitPlacementsDp(
            nodes = listOf(OrbitNodeInput("mid", 200f, 160f, 54f, 61f)),
            trackSamplesDp = track,
            pinCenterDp = OrbitPointDp(200f, 145f)
        ).single()
        assertTrue(withPin.needsAvoidance)
        assertTrue("触发避让后应偏移离开原位", kotlin.math.hypot(withPin.offsetXDp, withPin.offsetYDp + 30.5f) >= 20f)
    }

    @Test
    fun adjacentNodesSpreadApartToAvoidCardOverlap() {
        // 间距 30dp：互相进入避让区时两者均偏移错开，卡片不重叠
        val tight = solveOrbitPlacementsDp(
            nodes = listOf(
                OrbitNodeInput("n1", 180f, 300f, 54f, 61f),
                OrbitNodeInput("n2", 210f, 300f, 54f, 61f)
            ),
            trackSamplesDp = emptyList(),
            pinCenterDp = null
        )
        assertEquals(2, tight.size)
        val dx = abs(tight[0].cardCenterXDp - tight[1].cardCenterXDp)
        val dy = abs(tight[0].cardCenterYDp - tight[1].cardCenterYDp)
        assertTrue("相邻节点卡片应拉开错位 ($dx, $dy)", dx >= 40f || dy >= 45f)

        // 间距 40dp：首张不触及次点锚心因此保持原地无锚点无连线，次张因撞首卡而向外避让
        val partial = solveOrbitPlacementsDp(
            nodes = listOf(
                OrbitNodeInput("n1", 180f, 300f, 54f, 61f),
                OrbitNodeInput("n2", 220f, 300f, 54f, 61f)
            ),
            trackSamplesDp = emptyList(),
            pinCenterDp = null
        )
        assertFalse(partial[0].needsAvoidance)
        assertTrue(partial[1].needsAvoidance)
    }

    @Test
    fun hysteresisPreventsSnapDuringAvoidance() {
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
            pinCenterDp = OrbitPointDp(200f, 300f)
        ).single()
        assertTrue(res.needsAvoidance)
        assertTrue("滞回成本应抑制微小权重下的跨象限跳变，实际角度=${res.angleDeg}", res.angleDeg > -60f)
    }
}
