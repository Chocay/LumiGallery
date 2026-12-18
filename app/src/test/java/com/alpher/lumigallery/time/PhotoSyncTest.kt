package com.alpher.lumigallery.time

import com.alpher.lumigallery.model.AlbumEntry
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.TimeSource
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 验证增量对账（[PhotoSync]）：
 * 1) 未修改的缓存条目直接命中，不重复读盘；
 * 2) 中途被 shouldStop 叫停时，保留已缓存条目且标记 completed = false，不会误当成完整加载。
 */
class PhotoSyncTest {

    private fun tempFile(dir: File, name: String): File {
        val f = File(dir, name)
        f.writeBytes(byteArrayOf(1, 2, 3, 4))
        return f
    }

    private fun itemFor(f: File): PhotoItem {
        val now = LocalDateTime.of(2026, 5, 1, 10, 0)
        return PhotoItem(
            file = f,
            exifTime = now,
            mediaModify = now,
            hasGps = false,
            guessTime = now,
            guessSource = TimeSource.EXIF,
            guessNote = null,
            writable = true,
            sizeBytes = f.length()
        )
    }

    @Test
    fun 未变化文件直接命中isFresh() {
        val dir = Files.createTempDirectory("ps_fresh").toFile()
        try {
            val f = tempFile(dir, "a.jpg")
            val item = itemFor(f)
            assertTrue(PhotoSync.isFresh(item, f.lastModified(), f))
            assertFalse(PhotoSync.isFresh(item, f.lastModified() - 1_000L, f))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun 被叫停时仍保留已有进度且标记为未完成() {
        val dir = Files.createTempDirectory("ps_stop").toFile()
        try {
            val f1 = tempFile(dir, "a.jpg")
            val cached = itemFor(f1)
            val mtimes = mapOf(f1.absolutePath to f1.lastModified())
            val album = AlbumEntry(
                folder = dir,
                root = dir.parentFile ?: dir,
                photoCount = 1,
                coverPath = f1.absolutePath,
                newestMtime = f1.lastModified()
            )
            // shouldStop 一开始就为 true：保留既有缓存但明确返回 completed = false
            val res = PhotoSync.syncSingleAlbum(
                ctx = null,
                album = album,
                albumExisting = listOf(cached),
                mtimes = mtimes,
                newestFirst = true,
                shouldStop = { true }
            )
            assertFalse(res.completed)
            assertEquals(1, res.items.size)
            assertEquals(f1.lastModified(), res.mtimes[f1.absolutePath])
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun 纯stat命中且无新增变动时不触发onHasWork() {
        val dir = Files.createTempDirectory("ps_nowork").toFile()
        try {
            val f1 = tempFile(dir, "a.jpg")
            val cached = itemFor(f1)
            val mtimes = mapOf(f1.absolutePath to f1.lastModified())
            val album = AlbumEntry(
                folder = dir,
                root = dir.parentFile ?: dir,
                photoCount = 1,
                coverPath = f1.absolutePath,
                newestMtime = f1.lastModified()
            )
            var workCount = 0
            val res = PhotoSync.syncSingleAlbum(
                ctx = null,
                album = album,
                albumExisting = listOf(cached),
                mtimes = mtimes,
                newestFirst = true,
                onHasWork = { workCount = it }
            )
            assertTrue(res.completed)
            assertEquals(0, workCount)
            assertEquals(0, res.readCount)
            assertEquals(1, res.keptCount)
        } finally {
            dir.deleteRecursively()
        }
    }
}
