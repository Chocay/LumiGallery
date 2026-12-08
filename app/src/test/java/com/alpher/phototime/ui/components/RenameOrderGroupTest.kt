package com.alpher.phototime.ui.components

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 批量重命名缩略图分组与显示块单测：
 * - 按当前网格排序方向（降序 newestFirst=true / 升序 newestFirst=false）排列各时间组；
 * - 相同时间（≥2 张）保留为可拖动组，相邻单张不同时间自动合并为同一个固定网格块；
 * - 无可拖动同时间组或超大批次（>30 张）默认折叠预览，避免大批量重命名卡顿。
 */
class RenameOrderGroupTest {

    @Test
    fun `adjacent single-photo groups merge into one fixed block while same-time groups stay draggable`() {
        val t1 = LocalDateTime.of(2024, 3, 5, 12, 0, 1)
        val t2 = LocalDateTime.of(2024, 3, 5, 12, 0, 5)
        val t3 = LocalDateTime.of(2024, 3, 5, 12, 0, 8)
        val t4 = LocalDateTime.of(2024, 3, 5, 12, 0, 10)

        val items = listOf(
            RenameSample("/p/a_05_1.jpg", "a_05_1.jpg", t2),
            RenameSample("/p/b_01.jpg", "b_01.jpg", t1),
            RenameSample("/p/c_08.jpg", "c_08.jpg", t3),
            RenameSample("/p/d_05_2.jpg", "d_05_2.jpg", t2.plusNanos(500_000_000)),
            RenameSample("/p/e_10.jpg", "e_10.jpg", t4)
        )

        // 降序（newestFirst = true）：[t4, t3] 合并为 FixedBlock(0..1) -> t2 DraggableGroup(2..3) -> t1 FixedBlock(4)
        val descGroups = buildRenameOrderGroups(items, newestFirst = true)
        assertEquals(listOf(t4, t3, t2, t1), descGroups.map { it.key })

        val descBlocks = buildRenameDisplayBlocks(descGroups)
        assertEquals(3, descBlocks.size)
        assertTrue(descBlocks[0] is RenameDisplayBlock.FixedBlock)
        assertEquals(0, descBlocks[0].startIndex)
        assertEquals(listOf("/p/e_10.jpg", "/p/c_08.jpg"), descBlocks[0].items.map { it.path })
        assertEquals("2024-03-05 12:00:10 ~ 12:00:08", (descBlocks[0] as RenameDisplayBlock.FixedBlock).timeRangeLabel)

        assertTrue(descBlocks[1] is RenameDisplayBlock.DraggableGroup)
        assertEquals(2, descBlocks[1].startIndex)
        assertEquals(listOf("/p/a_05_1.jpg", "/p/d_05_2.jpg"), descBlocks[1].items.map { it.path })

        assertTrue(descBlocks[2] is RenameDisplayBlock.FixedBlock)
        assertEquals(4, descBlocks[2].startIndex)
        assertEquals(listOf("/p/b_01.jpg"), descBlocks[2].items.map { it.path })
        assertEquals("2024-03-05 12:00:01", (descBlocks[2] as RenameDisplayBlock.FixedBlock).timeRangeLabel)

        // 升序（newestFirst = false）：t1 FixedBlock(0) -> t2 DraggableGroup(1..2) -> [t3, t4] FixedBlock(3..4)
        val ascGroups = buildRenameOrderGroups(items, newestFirst = false)
        assertEquals(listOf(t1, t2, t3, t4), ascGroups.map { it.key })
        val ascBlocks = buildRenameDisplayBlocks(ascGroups)
        assertEquals(3, ascBlocks.size)
        assertEquals(listOf("/p/c_08.jpg", "/p/e_10.jpg"), ascBlocks[2].items.map { it.path })
    }

    @Test
    fun `defaultRenameOrderExpanded collapses distinct-time or large batches to stay lag-free`() {
        assertTrue(defaultRenameOrderExpanded(allowReorder = true, totalCount = 5, hasDraggableGroup = true))
        assertTrue(
            defaultRenameOrderExpanded(
                allowReorder = true,
                totalCount = RENAME_PREVIEW_AUTO_EXPAND_LIMIT,
                hasDraggableGroup = true
            )
        )
        assertFalse(defaultRenameOrderExpanded(allowReorder = true, totalCount = 5, hasDraggableGroup = false))
        assertFalse(
            defaultRenameOrderExpanded(
                allowReorder = true,
                totalCount = RENAME_PREVIEW_AUTO_EXPAND_LIMIT + 1,
                hasDraggableGroup = true
            )
        )
        assertFalse(defaultRenameOrderExpanded(allowReorder = false, totalCount = 5, hasDraggableGroup = true))
    }
}
