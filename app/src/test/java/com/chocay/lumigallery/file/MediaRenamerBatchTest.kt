package com.chocay.lumigallery.file

import com.chocay.lumigallery.model.PhotoItem
import com.chocay.lumigallery.model.RenameTemplate
import com.chocay.lumigallery.model.TimeSource
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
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

    @Test
    fun `mixed filenames inconsistent with shooting time template use shot time first then check order`() {
        val dir = tempDir()
        val shotSame = LocalDateTime.of(2024, 3, 5, 9, 7, 8)
        val shotOther = LocalDateTime.of(2024, 3, 5, 9, 7, 15)

        // p1 原名与模板一致；p2/p3/v1 原名均与拍摄时间模板不一致（非模板名 / 错时间名），但共享/拥有真实拍摄时间
        val p1File = File(dir, "IMG_20240305_090708.jpg").apply { writeText("p1") }
        val p2File = File(dir, "DSC_0001.jpg").apply { writeText("p2") }
        val p3File = File(dir, "IMG_20240305_090715.jpg").apply { writeText("p3") }
        val p4File = File(dir, "Screenshot_20261207.jpg").apply { writeText("p4") }
        val v1File = File(dir, "Clip_999.mp4").apply { writeText("v1") }

        val p1 = PhotoItem(
            file = p1File, exifTime = shotSame, mediaModify = null, hasGps = false,
            guessTime = shotSame, guessSource = TimeSource.FILENAME, guessNote = null, writable = true
        )
        val p2 = PhotoItem(
            file = p2File, exifTime = shotSame, mediaModify = null, hasGps = false,
            guessTime = LocalDateTime.of(2026, 12, 7, 22, 0, 0), guessSource = TimeSource.MTIME,
            guessNote = null, writable = true
        )
        // p3 的旧文件名恰巧叫 090715（与 p4 的拍摄时间撞名），而它的真实拍摄时间其实是 090708
        val p3 = PhotoItem(
            file = p3File, exifTime = shotSame, mediaModify = null, hasGps = false,
            guessTime = shotOther, guessSource = TimeSource.FILENAME, guessNote = null, writable = true
        )
        val p4 = PhotoItem(
            file = p4File, exifTime = shotOther, mediaModify = null, hasGps = false,
            guessTime = LocalDateTime.of(2026, 12, 7, 10, 0, 0), guessSource = TimeSource.FILENAME,
            guessNote = null, writable = true
        )
        val v1 = PhotoItem(
            file = v1File, exifTime = shotSame, mediaModify = null, hasGps = false,
            guessTime = LocalDateTime.of(2026, 12, 7, 23, 0, 0), guessSource = TimeSource.MTIME,
            guessNote = null, writable = false, isVideo = true
        )

        // 用户按 [p2, p4, p3, p1, v1] 顺序勾选：
        // 1) 先按各自拍摄时间套模板拟定主干名（p2/p3/p1 -> IMG_20240305_090708, p4 -> IMG_20240305_090715, v1 -> VID_20240305_090708）
        // 2) 同时间同拟定名内严格按勾选先后排序号：p2 -> base, p3 -> _001, p1 -> _002
        val checkedOrder = listOf(p2, p4, p3, p1, v1)
        val tasks = MediaRenamer.planTasks(checkedOrder, RenameTemplate.DEFAULT)!!
        assertEquals(
            listOf(
                "IMG_20240305_090708",
                "IMG_20240305_090715",
                "IMG_20240305_090708",
                "IMG_20240305_090708",
                "VID_20240305_090708"
            ),
            tasks.map { it.second }
        )

        val res = MediaRenamer.executeBatch(tasks) { from, to, _ -> diskMover(from, to) }
        assertTrue(res.all { it.ok })
        assertEquals("p2", File(dir, "IMG_20240305_090708.jpg").readText())
        assertEquals("p4", File(dir, "IMG_20240305_090715.jpg").readText())
        assertEquals("p3", File(dir, "IMG_20240305_090708_001.jpg").readText())
        assertEquals("p1", File(dir, "IMG_20240305_090708_002.jpg").readText())
        assertEquals("v1", File(dir, "VID_20240305_090708.mp4").readText())
    }

    @Test
    fun `descending grid assigns largest suffix to first checked photo within same timestamp`() {
        val dir = tempDir()
        val shotSame = LocalDateTime.of(2024, 3, 5, 9, 7, 8)
        val f1 = File(dir, "A.jpg").apply { writeText("first-checked") }
        val f2 = File(dir, "B.jpg").apply { writeText("second-checked") }
        val f3 = File(dir, "C.jpg").apply { writeText("third-checked") }
        val items = listOf(f1, f2, f3).map {
            PhotoItem(
                file = it, exifTime = shotSame, mediaModify = null, hasGps = false,
                guessTime = shotSame, guessSource = TimeSource.FILENAME, guessNote = null, writable = true
            )
        }

        val tasks = MediaRenamer.planTasks(
            orderedItems = items,
            template = RenameTemplate.DEFAULT,
            descendingSameBaseOrder = true
        )!!
        val res = MediaRenamer.executeBatch(tasks) { from, to, _ -> diskMover(from, to) }
        assertTrue(res.all { it.ok })
        // 降序视图下：第 1 张勾选的 A 得到最大后缀 _002，B 得到 _001，C 得到主名
        assertEquals("first-checked", File(dir, "IMG_20240305_090708_002.jpg").readText())
        assertEquals("second-checked", File(dir, "IMG_20240305_090708_001.jpg").readText())
        assertEquals("third-checked", File(dir, "IMG_20240305_090708.jpg").readText())
    }
}
