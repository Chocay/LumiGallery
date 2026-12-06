package com.alpher.phototime.file

import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.TimeSource
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 批量重命名冲突与换名（A↔B、链式顶替、重入幂等、异常回滚）测试。
 */
class MediaRenamerBatchTest {

    private fun tempDir(): File =
        Files.createTempDirectory("phototime-renamer").toFile().apply { deleteOnExit() }

    private fun photo(file: File): PhotoItem = PhotoItem(
        file = file,
        exifTime = null,
        mediaModify = null,
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true
    )

    private fun diskMover(from: File, to: File): String? {
        if (!from.exists()) return "源文件不存在"
        if (to.exists()) return "目标已存在"
        return if (from.renameTo(to)) null else "renameTo 失败"
    }

    @Test
    fun `two photos swapping names complete cleanly without drifting to _002`() {
        val dir = tempDir()
        val a = File(dir, "IMG_20240305_090708.jpg").apply { writeText("content-A") }
        val b = File(dir, "IMG_20240305_090708_001.jpg").apply { writeText("content-B") }

        // 按 B → A 顺序重命名，期望互换名字，不产生 _002
        val base = "IMG_20240305_090708"
        val res = MediaRenamer.executeBatch(
            tasks = listOf(photo(b) to base, photo(a) to base)
        ) { from, to, _ -> diskMover(from, to) }

        assertTrue(res.all { it.ok })
        assertEquals(File(dir, "IMG_20240305_090708.jpg").absolutePath, res[0].newPath)
        assertEquals(File(dir, "IMG_20240305_090708_001.jpg").absolutePath, res[1].newPath)

        assertEquals("content-B", File(dir, "IMG_20240305_090708.jpg").readText())
        assertEquals("content-A", File(dir, "IMG_20240305_090708_001.jpg").readText())
        assertFalse(File(dir, "IMG_20240305_090708_002.jpg").exists())
        assertTrue(dir.listFiles()?.none { it.name.startsWith("__ptmp_") } == true)
    }

    @Test
    fun `three-way rotation and chain shift preserve selection order without collision`() {
        val dir = tempDir()
        val f0 = File(dir, "IMG_20240305_090708.jpg").apply { writeText("0") }
        val f1 = File(dir, "IMG_20240305_090708_001.jpg").apply { writeText("1") }
        val f2 = File(dir, "IMG_20240305_090708_002.jpg").apply { writeText("2") }
        val raw = File(dir, "DSC999.jpg").apply { writeText("new") }

        val base = "IMG_20240305_090708"
        // 新序：raw -> base, f2 -> _001, f0 -> _002, f1 -> _003
        val res = MediaRenamer.executeBatch(
            tasks = listOf(
                photo(raw) to base,
                photo(f2) to base,
                photo(f0) to base,
                photo(f1) to base
            )
        ) { from, to, _ -> diskMover(from, to) }

        assertTrue(res.all { it.ok })
        assertEquals("new", File(dir, "IMG_20240305_090708.jpg").readText())
        assertEquals("2", File(dir, "IMG_20240305_090708_001.jpg").readText())
        assertEquals("0", File(dir, "IMG_20240305_090708_002.jpg").readText())
        assertEquals("1", File(dir, "IMG_20240305_090708_003.jpg").readText())
    }

    @Test
    fun `unselected existing file keeps its slot and batch appends _001 and _002`() {
        val dir = tempDir()
        val fixed = File(dir, "IMG_20240305_090708.jpg").apply { writeText("fixed") }
        val p1 = File(dir, "A.jpg").apply { writeText("p1") }
        val p2 = File(dir, "B.jpg").apply { writeText("p2") }

        val base = "IMG_20240305_090708"
        val res = MediaRenamer.executeBatch(
            tasks = listOf(photo(p1) to base, photo(p2) to base)
        ) { from, to, _ -> diskMover(from, to) }

        assertTrue(res.all { it.ok })
        assertEquals("fixed", fixed.readText())
        assertEquals("p1", File(dir, "IMG_20240305_090708_001.jpg").readText())
        assertEquals("p2", File(dir, "IMG_20240305_090708_002.jpg").readText())
    }

    @Test
    fun `re-renaming batch that already matches target order is idempotent`() {
        val dir = tempDir()
        val f0 = File(dir, "IMG_20240305_090708.jpg").apply { writeText("0") }
        val f1 = File(dir, "IMG_20240305_090708_001.jpg").apply { writeText("1") }

        val base = "IMG_20240305_090708"
        val res = MediaRenamer.executeBatch(
            tasks = listOf(photo(f0) to base, photo(f1) to base)
        ) { from, to, _ -> diskMover(from, to) }

        assertTrue(res.all { it.ok && !it.changed })
        assertEquals(f0.absolutePath, res[0].newPath)
        assertEquals(f1.absolutePath, res[1].newPath)
    }

    @Test
    fun `failed swap restores temp file back to original filename without leaving __ptmp_ behind`() {
        val dir = tempDir()
        val a = File(dir, "IMG_20240305_090708.jpg").apply { writeText("A") }
        val b = File(dir, "IMG_20240305_090708_001.jpg").apply { writeText("B") }

        val base = "IMG_20240305_090708"
        val res = MediaRenamer.executeBatch(
            tasks = listOf(photo(b) to base, photo(a) to base)
        ) { from, to, _ ->
            // 临时名移出允许成功，但把 A 搬到 B_001 时模拟 ROM 拒绝改名
            if (from.name == "IMG_20240305_090708.jpg" && to.name == "IMG_20240305_090708_001.jpg") {
                "模拟写入被拒绝"
            } else {
                diskMover(from, to)
            }
        }

        assertFalse(res[0].ok)
        assertFalse(res[1].ok)
        assertEquals("A", a.readText())
        assertEquals("B", b.readText())
        assertTrue("不应遗留临时文件", dir.listFiles()?.none { it.name.startsWith("__ptmp_") } == true)
    }
}
