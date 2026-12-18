package com.alpher.lumigallery.ui.components

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 批量重命名缩略图分组与显示块单测：
 * - 按当前网格排序方向（降序 newestFirst=true / 升序 newestFirst=false）排列各时间组；
 * - 仅将相同时间（≥2 张）分组作为可拖动显示块展示，单张不同时间组不预览不占缩略图资源；
 * - 无同时间组或同时间照片过多（>30 张）默认折叠，保持轻量流畅。
 */
class RenameOrderGroupTest {

    @Test
    fun `display blocks keep only same-time draggable groups while full order groups preserve all items`() {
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

        // 降序（newestFirst = true）：完整顺序保留全部 4 组，但显示块仅展示 t2 同时间组
        val descGroups = buildRenameOrderGroups(items, newestFirst = true)
        assertEquals(listOf(t4, t3, t2, t1), descGroups.map { it.key })

        val descBlocks = buildRenameDisplayBlocks(descGroups)
        assertEquals(1, descBlocks.size)
        val onlyDesc = descBlocks[0] as RenameDisplayBlock.DraggableGroup
        assertEquals(2, onlyDesc.groupIndex)
        assertEquals(2, onlyDesc.startIndex)
        assertEquals("2024-03-05 12:00:05", onlyDesc.timeLabel)
        assertEquals(listOf("/p/a_05_1.jpg", "/p/d_05_2.jpg"), onlyDesc.items.map { it.path })

        // 升序（newestFirst = false）：完整顺序升序保留，显示块依然只展示 t2 同时间组
        val ascGroups = buildRenameOrderGroups(items, newestFirst = false)
        assertEquals(listOf(t1, t2, t3, t4), ascGroups.map { it.key })
        val ascBlocks = buildRenameDisplayBlocks(ascGroups)
        assertEquals(1, ascBlocks.size)
        val onlyAsc = ascBlocks[0] as RenameDisplayBlock.DraggableGroup
        assertEquals(1, onlyAsc.groupIndex)
        assertEquals(1, onlyAsc.startIndex)
        assertEquals(listOf("/p/a_05_1.jpg", "/p/d_05_2.jpg"), onlyAsc.items.map { it.path })

        // 全是不同时间（无同时间组）时显示块为空
        val distinctItems = listOf(
            RenameSample("/p/1.jpg", "1.jpg", t1),
            RenameSample("/p/2.jpg", "2.jpg", t3)
        )
        assertTrue(buildRenameDisplayBlocks(buildRenameOrderGroups(distinctItems)).isEmpty())
    }

    @Test
    fun `defaultRenameOrderExpanded collapses when no same-time groups or too many same-time photos`() {
        assertTrue(defaultRenameOrderExpanded(allowReorder = true, draggablePhotoCount = 4, hasDraggableGroup = true))
        assertTrue(
            defaultRenameOrderExpanded(
                allowReorder = true,
                draggablePhotoCount = RENAME_PREVIEW_AUTO_EXPAND_LIMIT,
                hasDraggableGroup = true
            )
        )
        assertFalse(defaultRenameOrderExpanded(allowReorder = true, draggablePhotoCount = 0, hasDraggableGroup = false))
        assertFalse(
            defaultRenameOrderExpanded(
                allowReorder = true,
                draggablePhotoCount = RENAME_PREVIEW_AUTO_EXPAND_LIMIT + 1,
                hasDraggableGroup = true
            )
        )
        assertFalse(defaultRenameOrderExpanded(allowReorder = false, draggablePhotoCount = 4, hasDraggableGroup = true))
    }
}
