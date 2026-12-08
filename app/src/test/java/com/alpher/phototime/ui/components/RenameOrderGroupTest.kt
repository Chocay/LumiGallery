package com.alpher.phototime.ui.components

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 批量重命名缩略图分组与最终顺序单测：
 * - 跨时间组按拍摄时间最终顺序排列，而不是按用户原始勾选顺序；
 * - 仅同时间（≥2 张）组允许组内拖动调序并保留该组勾选先后；
 * - 不同时间（单张）组合并为只读固定块，不允许无意义的跨时间拖动。
 */
class RenameOrderGroupTest {

    @Test
    fun `groups sort by actual final time order and only same-time groups with 2+ items are draggable`() {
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

        val groups = buildRenameOrderGroups(items)
        assertEquals(4, groups.size)
        // 分组按实际拍摄时间升序：t1 → t2(2项，保持勾选序 a_05_1 在前) → t3 → t4
        assertEquals(listOf(t1, t2, t3, t4), groups.map { it.key })
        assertEquals(listOf("/p/b_01.jpg"), groups[0].items.map { it.path })
        assertEquals(listOf("/p/a_05_1.jpg", "/p/d_05_2.jpg"), groups[1].items.map { it.path })
        assertFalse(groups[0].draggable)
        assertTrue(groups[1].draggable)
        assertFalse(groups[2].draggable)
        assertFalse(groups[3].draggable)

        val blocks = buildRenameDisplayBlocks(groups)
        // t1(Fixed, start=0) -> t2(DraggableGroup, start=1) -> t3+t4(合并为 Fixed, start=3)
        assertEquals(3, blocks.size)
        assertTrue(blocks[0] is RenameDisplayBlock.FixedBlock)
        assertEquals(0, blocks[0].startIndex)
        assertTrue(blocks[1] is RenameDisplayBlock.DraggableGroup)
        assertEquals(1, blocks[1].startIndex)
        assertTrue(blocks[2] is RenameDisplayBlock.FixedBlock)
        assertEquals(3, blocks[2].startIndex)
        assertEquals(listOf("/p/c_08.jpg", "/p/e_10.jpg"), blocks[2].items.map { it.path })
    }

    @Test
    fun `all-same-time selection forms single draggable group preserving check order`() {
        val t = LocalDateTime.of(2024, 3, 5, 12, 0, 5)
        val items = listOf(
            RenameSample("/p/3.jpg", "3.jpg", t),
            RenameSample("/p/1.jpg", "1.jpg", t),
            RenameSample("/p/2.jpg", "2.jpg", t)
        )
        val groups = buildRenameOrderGroups(items)
        assertEquals(1, groups.size)
        assertTrue(groups[0].draggable)
        assertEquals(listOf("/p/3.jpg", "/p/1.jpg", "/p/2.jpg"), groups[0].items.map { it.path })
    }
}
