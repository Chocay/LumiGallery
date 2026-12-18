package com.chocay.lumigallery.file

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 「不是改时间的操作，不许动修改时间」。
 *
 * 设位置 / 清位置会重写 EXIF，文件 mtime 会被踩成当前时刻；[MtimeKeeper]
 * 负责把它恢复回去。这里用真实临时文件验证，连「写一半抛异常」也要恢复。
 */
class MtimeKeeperTest {

    private val before = 1_600_000_000_000L

    private fun temp(): File {
        val f = Files.createTempFile("phototime-mtime", ".bin").toFile()
        f.deleteOnExit()
        assertTrue(f.setLastModified(before))
        return f
    }

    @Test
    fun 改写文件后修改时间恢复原值() {
        val f = temp()
        val ok = MtimeKeeper.keep(f) { f.writeText("changed") }

        assertTrue(ok)
        assertEquals("changed", f.readText())       // 主操作确实完成了
        assertEquals(before, f.lastModified())       // 但修改时间没变
    }

    @Test
    fun block抛异常也要恢复并原样抛出() {
        val f = temp()
        val boom = IllegalStateException("boom")
        try {
            MtimeKeeper.keep(f) {
                f.writeText("partial")
                throw boom
            }
            fail("异常应该原样抛出")
        } catch (e: IllegalStateException) {
            assertSame(boom, e)
        }
        assertEquals("异常路径同样重写了文件，mtime 必须恢复", before, f.lastModified())
    }

    @Test
    fun 没动文件时不算失败() {
        val f = temp()
        assertTrue(MtimeKeeper.keep(f) { })
        assertEquals(before, f.lastModified())
    }

    @Test
    fun 文件不存在时不做无谓尝试也不报错() {
        val f = File(temp().absolutePath + ".missing")
        assertTrue(MtimeKeeper.keep(f) { })
    }

    @Test
    fun 两级降级能覆盖只认其中一种实现的ROM() {
        val f = temp()
        f.writeText("changed")
        assertTrue("mtime 应该已经被改写", f.lastModified() != before)
        val r = FileTimeSetter.set(f, before)
        assertTrue(r.ok)
        assertEquals(before, f.lastModified())
    }
}
