package com.chocay.lumigallery.model

import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 相册排序（顶部箭头菜单里的四种方式）。
 *
 * 这里只测纯排序逻辑：网格那边只是 `sortedWith(sortKey.comparator(desc))` 一句。
 * 两个容易错的点：
 *  - 「未知时间」在反向排序时也不能翻到最上面（它不是「最大」，是「没有」）；
 *  - 换排序方式后方向跟着这一项的默认值走，不沿用上一项的方向。
 */
class SortKeyTest {

    private fun photo(
        name: String,
        shot: LocalDateTime? = null,
        modify: LocalDateTime? = null,
        size: Long = 0L
    ) = PhotoItem(
        file = File("/albums/$name"),
        exifTime = shot,
        mediaModify = modify,
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true,
        sizeBytes = size
    )

    private fun t(y: Int, m: Int, d: Int) = LocalDateTime.of(y, m, d, 12, 0)

    private val older = photo("IMG_3.jpg", shot = t(2019, 1, 1), modify = t(2024, 3, 1), size = 300)
    private val newer = photo("IMG_1.jpg", shot = t(2021, 6, 1), modify = t(2024, 5, 1), size = 100)
    private val noTime = photo("zzz.jpg", shot = null, modify = null, size = 900)

    @Test
    fun `拍摄时间从新到旧，未知时间沉底`() {
        val out = listOf(older, newer, noTime).sortedWith(SortKey.SHOT.comparator(desc = true))
        assertEquals(listOf("IMG_1.jpg", "IMG_3.jpg", "zzz.jpg"), out.map { it.name })
    }

    @Test
    fun `拍摄时间反向时未知时间仍在最后`() {
        // 关键：不能简单地把整个结果 reversed —— 那会把「未知时间」顶到第一张
        val out = listOf(older, newer, noTime).sortedWith(SortKey.SHOT.comparator(desc = false))
        assertEquals(listOf("IMG_3.jpg", "IMG_1.jpg", "zzz.jpg"), out.map { it.name })
    }

    @Test
    fun `添加时间按修改时间排，不是按拍摄时间`() {
        val out = listOf(newer, older).sortedWith(SortKey.ADDED.comparator(desc = true))
        // 拍摄时间上 newer 更新，修改时间上也是 newer 更新；换一组数据才分得出来
        assertEquals(listOf("IMG_1.jpg", "IMG_3.jpg"), out.map { it.name })

        val swapped = photo("IMG_2.jpg", shot = t(2022, 1, 1), modify = t(2023, 1, 1))
        val byAdded = listOf(newer, swapped).sortedWith(SortKey.ADDED.comparator(desc = true))
        assertEquals(listOf("IMG_1.jpg", "IMG_2.jpg"), byAdded.map { it.name })
        val byShot = listOf(newer, swapped).sortedWith(SortKey.SHOT.comparator(desc = true))
        assertEquals(listOf("IMG_2.jpg", "IMG_1.jpg"), byShot.map { it.name })
    }

    @Test
    fun `文件名从小到大，忽略大小写`() {
        val a = photo("aaa.jpg")
        val b = photo("BBB.jpg")
        val out = listOf(b, a).sortedWith(SortKey.NAME.comparator(desc = false))
        assertEquals(listOf("aaa.jpg", "BBB.jpg"), out.map { it.name })
    }

    @Test
    fun `文件大小从大到小`() {
        val out = listOf(older, noTime, newer).sortedWith(SortKey.SIZE.comparator(desc = true))
        assertEquals(listOf(900L, 300L, 100L), out.map { it.sizeBytes })
    }

    @Test
    fun `时间类按月份分组，名称和大小不分组`() {
        assertTrue(SortKey.SHOT.byMonth)
        assertTrue(SortKey.ADDED.byMonth)
        assertEquals("2021-06", SortKey.SHOT.groupOf(newer))
        assertEquals("2024-05", SortKey.ADDED.groupOf(newer))
        assertEquals("未知时间", SortKey.SHOT.groupOf(noTime))
        // 不分组时返回空串：PhotoGrid 靠它决定「这一组不画表头」
        assertEquals("", SortKey.NAME.groupOf(newer))
        assertEquals("", SortKey.SIZE.groupOf(newer))
    }

    @Test
    fun `换方式时用的默认方向`() {
        // 所有排序方式统一默认降序
        assertTrue(SortKey.SHOT.descFirst)
        assertTrue(SortKey.ADDED.descFirst)
        assertTrue(SortKey.SIZE.descFirst)
        assertTrue(SortKey.NAME.descFirst)
        assertTrue(SortKey.SIMILAR.descFirst)
    }

    @Test
    fun `拍摄时间相同时降序按文件名降序排，升序按文件名升序排`() {
        val same = t(2024, 3, 5)
        val p0 = photo("IMG_20240305_120000.jpg", shot = same)
        val p1 = photo("IMG_20240305_120000_001.jpg", shot = same)
        val p2 = photo("IMG_20240305_120000_002.jpg", shot = same)

        val descOut = listOf(p0, p2, p1).sortedWith(SortKey.SHOT.comparator(desc = true))
        assertEquals(
            listOf("IMG_20240305_120000_002.jpg", "IMG_20240305_120000_001.jpg", "IMG_20240305_120000.jpg"),
            descOut.map { it.name }
        )

        val ascOut = listOf(p2, p0, p1).sortedWith(SortKey.SHOT.comparator(desc = false))
        assertEquals(
            listOf("IMG_20240305_120000.jpg", "IMG_20240305_120000_001.jpg", "IMG_20240305_120000_002.jpg"),
            ascOut.map { it.name }
        )
    }

    @Test
    fun `拍摄时间、修改时间、文件名称参与批量操作方向联动`() {
        assertTrue(SortKey.SHOT.usesGridDirectionForBatchOrder())
        assertTrue(SortKey.ADDED.usesGridDirectionForBatchOrder())
        assertTrue(SortKey.NAME.usesGridDirectionForBatchOrder())
    }
}
