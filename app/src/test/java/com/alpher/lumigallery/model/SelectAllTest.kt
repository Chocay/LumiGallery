package com.alpher.lumigallery.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「全选 / 全不选」的集合运算。
 *
 * 这两个动作只在**当前筛选下看得见的**范围内生效：被筛掉的那些即使之前勾过，
 * 也不该被「全不选」顺手清掉（用户看不见它们，变更就不该发生）。
 */
class SelectAllTest {

    private val visible = setOf("a", "b", "c")

    @Test
    fun `全选把可见项全勾上，已勾的保留`() {
        val before = setOf("x")           // x 被筛选挡住了
        val after = selectAllIn(before, visible, on = true)
        assertEquals(setOf("x", "a", "b", "c"), after)
    }

    @Test
    fun `全不选只清可见项，被筛掉的选中保留`() {
        // 这条就是之前的 bug：取消勾选时算出来还是原集合，按了没反应
        val before = setOf("a", "b", "c", "x")
        val after = selectAllIn(before, visible, on = false)
        assertEquals(setOf("x"), after)
    }

    @Test
    fun `重复点全选是幂等的`() {
        val once = selectAllIn(emptySet(), visible, on = true)
        val twice = selectAllIn(once, visible, on = true)
        assertEquals(once, twice)
    }

    @Test
    fun `已经空了再点全不选还是空`() {
        assertEquals(emptySet<String>(), selectAllIn(emptySet(), visible, on = false))
    }

    @Test
    fun `OrderedSelection 严格保留点选先后并支持全选恢复原列表顺序`() {
        var s = OrderedSelection().enterWith("p5")
        s = s.toggle("p2", on = true)
        s = s.toggle("p8", on = true)
        assertEquals(listOf("p5", "p2", "p8"), s.paths)
        assertFalse(s.bySelectAll)

        // 取消中间的 p2，后续 p8 前移且顺序不变
        s = s.toggle("p2", on = false)
        assertEquals(listOf("p5", "p8"), s.paths)

        // 点「全选」必须回归网格原序（p1..p5），不能让长按那张 p5 插队在最前
        val visibleOrdered = listOf("p1", "p2", "p3", "p4", "p5", "p8")
        s = s.selectAllVisible(visibleOrdered, on = true)
        assertEquals(visibleOrdered, s.paths)
        assertTrue(s.bySelectAll)

        // 全选后取消某张仍保持列表原序与全选态（显示对勾）
        s = s.toggle("p3", on = false)
        assertEquals(listOf("p1", "p2", "p4", "p5", "p8"), s.paths)
        assertTrue(s.bySelectAll)

        // 重命名改径后原地映射新路径
        s = s.remapPaths(mapOf("p1" to "p1_new", "p4" to "p4_new"))
        assertEquals(listOf("p1_new", "p2", "p4_new", "p5", "p8"), s.paths)
    }

    @Test
    fun `OrderedSelection 全选与取消全选只作用于可见项`() {
        val base = OrderedSelection(paths = listOf("hidden_1", "v2"), bySelectAll = false)
        val afterAll = base.selectAllVisible(listOf("v1", "v2", "v3"), on = true)
        assertEquals(listOf("hidden_1", "v1", "v2", "v3"), afterAll.paths)
        assertTrue(afterAll.bySelectAll)

        val afterNone = afterAll.selectAllVisible(listOf("v1", "v2", "v3"), on = false)
        assertEquals(listOf("hidden_1"), afterNone.paths)
    }
}
