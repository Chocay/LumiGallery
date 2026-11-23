package com.alpher.phototime

import com.alpher.phototime.ui.normalizeColumns
import com.alpher.phototime.ui.MIN_COLUMNS
import com.alpher.phototime.ui.TINY_COLUMNS
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

/**
 * 分组粒度（年/月/日）与列数阶梯。
 *
 * 这两件事是绑在一起的：列数决定分到哪一级，用户捏合时看着的就是它。
 */
class GroupModeTest {

    private fun item(t: LocalDateTime?) = PhotoItem(
        file = File("a.jpg"),
        exifTime = t,
        mediaModify = null,
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true
    )

    @Test
    fun columns_decide_group_granularity() {
        assertEquals(GroupMode.DAY, groupModeOf(4))
        assertEquals(GroupMode.DAY, groupModeOf(5))
        assertEquals(GroupMode.MONTH, groupModeOf(8))
        assertEquals(GroupMode.YEAR, groupModeOf(16))
    }

    @Test
    fun group_keys_follow_mode() {
        val p = item(LocalDateTime.of(2026, 11, 23, 10, 0))
        assertEquals("2026", SortKey.SHOT.groupOf(p, GroupMode.YEAR))
        assertEquals("2026-11", SortKey.SHOT.groupOf(p, GroupMode.MONTH))
        assertEquals("2026-11-23", SortKey.SHOT.groupOf(p, GroupMode.DAY))
        // 不分组 / 无时间
        assertEquals("", SortKey.SHOT.groupOf(p, GroupMode.NONE))
        assertEquals("未知时间", SortKey.SHOT.groupOf(item(null), GroupMode.DAY))
        // 按名称排的两种不分表头
        assertEquals("", SortKey.NAME.groupOf(p, GroupMode.DAY))
    }

    @Test
    fun columns_ladder_has_no_gap_between_8_and_16() {
        assertEquals(MIN_COLUMNS, normalizeColumns(1))
        assertEquals(8, normalizeColumns(8))
        // 9 离 8 更近：吸附到 8，而不是被当成"超出即 16"
        assertEquals(8, normalizeColumns(9))
        assertEquals(TINY_COLUMNS, normalizeColumns(16))
        assertEquals(TINY_COLUMNS, normalizeColumns(30))
    }

    @Test
    fun step_helpers_walk_the_ladder_one_at_a_time() {
        // 相邻档位：4→5→8→16，一步只走一格
        assertEquals(5, com.alpher.phototime.ui.denserOf(4))
        assertEquals(8, com.alpher.phototime.ui.denserOf(5))
        assertEquals(16, com.alpher.phototime.ui.denserOf(8))
        // 到头就返回自己（不会跨档或越界）
        assertEquals(16, com.alpher.phototime.ui.denserOf(16))
        assertEquals(8, com.alpher.phototime.ui.sparserOf(16))
        assertEquals(5, com.alpher.phototime.ui.sparserOf(8))
        assertEquals(4, com.alpher.phototime.ui.sparserOf(5))
        assertEquals(4, com.alpher.phototime.ui.sparserOf(4))
    }

    @Test
    fun ladder_lets_user_leave_the_16_column_state() {
        // 16 的上一档必须是 8：以前按线性区间算会得到 15 再被夹回 16，卡死出不来
        val idx = com.alpher.phototime.ui.COLUMN_LADDER.indexOf(TINY_COLUMNS)
        assertEquals(8, com.alpher.phototime.ui.COLUMN_LADDER[idx - 1])
        // 阶梯只保留四档
        assertEquals(listOf(4, 5, 8, 16), com.alpher.phototime.ui.COLUMN_LADDER.toList())
    }
}
