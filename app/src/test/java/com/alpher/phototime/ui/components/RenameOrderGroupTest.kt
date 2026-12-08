package com.alpher.phototime.ui.components

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 批量重命名缩略图分组与最终顺序单测：
 * - 按当前网格排序方向（降序 newestFirst=true / 升序 newestFirst=false）排列各时间组，匹配预览实际顺序；
 * - 相同时间（精确到秒）的照片落在同一组内并保留勾选先后，仅同时间 ≥ 2 项的组允许组内拖动调序。
 */
class RenameOrderGroupTest {

    @Test
    fun `groups match grid newestFirst descending and ascending directions while keeping intra-group order`() {
        val t1 = LocalDateTime.of(2024, 3, 5, 12, 0, 1)
        val t2 = LocalDateTime.of(2024, 3, 5, 12, 0, 5)
        val t3 = LocalDateTime.of(2024, 3, 5, 12, 0, 8)
        val t4 = LocalDateTime.of(2024, 3, 5, 12, 0, 10)

        // 故意按乱序（12:00:05 → 12:00:01 → 12:00:08 → 12:00:05 → 12:00:10）勾选
        val items = listOf(
            RenameSample("/p/a_05_1.jpg", "a_05_1.jpg", t2),
            RenameSample("/p/b_01.jpg", "b_01.jpg", t1),
            RenameSample("/p/c_08.jpg", "c_08.jpg", t3),
            RenameSample("/p/d_05_2.jpg", "d_05_2.jpg", t2.plusNanos(500_000_000)),
            RenameSample("/p/e_10.jpg", "e_10.jpg", t4)
        )

        // 1) 默认降序（newestFirst = true）：t4 -> t3 -> t2(2项保持勾选序 a_05_1 在前) -> t1
        val descGroups = buildRenameOrderGroups(items, newestFirst = true)
        assertEquals(listOf(t4, t3, t2, t1), descGroups.map { it.key })
        assertEquals(listOf(0, 1, 2, 4), descGroups.map { it.startIndex })
        assertFalse(descGroups[0].draggable)
        assertFalse(descGroups[1].draggable)
        assertTrue(descGroups[2].draggable)
        assertEquals(listOf("/p/a_05_1.jpg", "/p/d_05_2.jpg"), descGroups[2].items.map { it.path })
        assertFalse(descGroups[3].draggable)

        // 2) 升序（newestFirst = false）：t1 -> t2 -> t3 -> t4
        val ascGroups = buildRenameOrderGroups(items, newestFirst = false)
        assertEquals(listOf(t1, t2, t3, t4), ascGroups.map { it.key })
        assertEquals(listOf(0, 1, 3, 4), ascGroups.map { it.startIndex })
        assertTrue(ascGroups[1].draggable)
        assertEquals(listOf("/p/a_05_1.jpg", "/p/d_05_2.jpg"), ascGroups[1].items.map { it.path })
    }

    @Test
    fun `all-same-time selection forms single draggable group preserving check order`() {
        val t = LocalDateTime.of(2024, 3, 5, 12, 0, 5)
        val items = listOf(
            RenameSample("/p/3.jpg", "3.jpg", t),
            RenameSample("/p/1.jpg", "1.jpg", t),
            RenameSample("/p/2.jpg", "2.jpg", t)
        )
        val groups = buildRenameOrderGroups(items, newestFirst = true)
        assertEquals(1, groups.size)
        assertTrue(groups[0].draggable)
        assertEquals(listOf("/p/3.jpg", "/p/1.jpg", "/p/2.jpg"), groups[0].items.map { it.path })
    }
}
