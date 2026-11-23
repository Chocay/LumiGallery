package com.alpher.phototime

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 增量对账的判据：哪些文件可以直接复用缓存、哪些必须重读。
 *
 * 判错的后果是双向的：太宽松 → 外部改了照片 app 不知道；
 * 太严格 → 每次下拉都等于全量重扫，缓存就白做了。
 */
class PhotoSyncTest {

    private fun tempFile(name: String, size: Int = 10): File {
        val dir = Files.createTempDirectory("ptf-sync").toFile()
        dir.deleteOnExit()
        return File(dir, name).apply {
            writeBytes(ByteArray(size) { 'x'.code.toByte() })
            deleteOnExit()
        }
    }

    private fun cached(f: File, size: Int = 10) = PhotoItem(
        file = f,
        exifTime = null,
        mediaModify = null,
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true,
        sizeBytes = size.toLong()
    )

    @Test
    fun mtime和大小都没变就直接复用() {
        val f = tempFile("a.jpg")
        assertTrue(PhotoSync.isFresh(cached(f), f.lastModified(), f))
    }

    @Test
    fun mtime变了要重读() {
        // 外部软件改了 EXIF，mtime 一定会变
        val f = tempFile("a.jpg")
        assertFalse(PhotoSync.isFresh(cached(f), f.lastModified() - 5_000, f))
    }

    @Test
    fun 同一秒里被替换的文件靠大小兜住() {
        val f = tempFile("a.jpg", size = 10)
        val c = cached(f, size = 20)
        assertFalse(PhotoSync.isFresh(c, f.lastModified(), f))
    }

    @Test
    fun 没缓存过就要读() {
        val f = tempFile("a.jpg")
        assertFalse(PhotoSync.isFresh(null, 0L, f))
    }

    @Test
    fun 缓存没记大小时只信mtime() {
        // 早期缓存或从别的来源进来的条目 sizeBytes 可能是 0
        val f = tempFile("a.jpg")
        assertTrue(PhotoSync.isFresh(cached(f, size = 0), f.lastModified(), f))
    }

    @Test
    fun 按路径对不上会重新读() {
        val f = tempFile("a.jpg")
        // mtime 记的是另一个文件的：说明这条缓存不是这份文件
        assertFalse(PhotoSync.isFresh(cached(f), f.lastModified() + 1, f))
    }
}
