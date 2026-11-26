package com.alpher.phototime.model

import org.junit.Assert.assertEquals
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
}
