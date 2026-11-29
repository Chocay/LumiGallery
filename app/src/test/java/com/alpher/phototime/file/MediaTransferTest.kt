package com.alpher.phototime.file

import com.alpher.phototime.media.PhotoScanner
import com.alpher.phototime.model.AlbumEntry
import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.TimeSource
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTransferTest {

    private fun itemOf(f: File): PhotoItem = PhotoItem(
        file = f,
        exifTime = LocalDateTime.of(2026, 5, 1, 10, 0, 0),
        mediaModify = LocalDateTime.of(2026, 5, 1, 10, 0, 0),
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.EXIF,
        guessNote = null,
        writable = true
    )

    @Test
    fun `validateAlbumName rejects blank dot prefix and separators`() {
        assertNull(MediaTransfer.validateAlbumName("   "))
        assertNull(MediaTransfer.validateAlbumName(".hidden"))
        assertNull(MediaTransfer.validateAlbumName("a/b"))
        assertNull(MediaTransfer.validateAlbumName("a\\b"))
        assertNull(MediaTransfer.validateAlbumName(".."))
        assertEquals("旅行精选", MediaTransfer.validateAlbumName("  旅行精选  "))
    }

    @Test
    fun `createAlbum places album under DCIM when present and keeps empty album in scanAlbums and fromCache`() {
        val root = Files.createTempDirectory("ptf-root").toFile()
        try {
            val dcim = File(root, "DCIM").apply { mkdirs() }
            val created = MediaTransfer.createAlbum(root, "旅行精选")
            assertTrue(created.ok)
            assertNotNull(created.dir)
            assertEquals(File(dcim, "旅行精选").absolutePath, created.dir!!.absolutePath)
            assertTrue(created.dir!!.isDirectory)

            val scanned = PhotoScanner.scanAlbums(root, extraEmptyDirs = setOf(created.dir!!.absolutePath))
            assertTrue(scanned.any { it.path == created.dir!!.absolutePath && it.photoCount == 0 && it.coverPath == null })

            val cached = AlbumEntry.fromCache(emptyList(), root, extraEmptyDirs = setOf(created.dir!!.absolutePath))
            assertTrue(cached.any { it.path == created.dir!!.absolutePath && it.photoCount == 0 })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `copy and move preserve original mtime and resolve name collisions`() {
        val root = Files.createTempDirectory("ptf-transfer").toFile()
        try {
            val srcAlbum = File(root, "Camera").apply { mkdirs() }
            val dstAlbum = File(root, "Trip").apply { mkdirs() }
            val fixedMtime = 1_750_000_000_000L

            val photo1 = File(srcAlbum, "IMG_001.jpg").apply {
                writeText("hello-image-1")
                setLastModified(fixedMtime)
            }
            val existingSame = File(dstAlbum, "IMG_001.jpg").apply {
                writeText("already-here")
            }
            assertTrue(existingSame.isFile)

            // COPY keeps source AND preserves exact mtime on target
            val copyRes = MediaTransfer.transfer(null, listOf(itemOf(photo1)), dstAlbum, MediaTransfer.Mode.COPY)
            assertEquals(1, copyRes.okCount)
            assertTrue(photo1.isFile)
            val copiedFile = File(copyRes.entries.first().newPath!!)
            assertTrue(copiedFile.isFile)
            assertEquals("IMG_001_1.jpg", copiedFile.name)
            assertEquals(fixedMtime, copiedFile.lastModified())

            // MOVE moves photo2 and preserves exact mtime
            val mtime2 = 1_745_123_456_000L
            val photo2 = File(srcAlbum, "IMG_002.jpg").apply {
                writeText("hello-image-2")
                setLastModified(mtime2)
            }
            val moveRes = MediaTransfer.transfer(null, listOf(itemOf(photo2)), dstAlbum, MediaTransfer.Mode.MOVE)
            assertEquals(1, moveRes.okCount)
            assertFalse(photo2.exists())
            val movedFile = File(moveRes.entries.first().newPath!!)
            assertTrue(movedFile.isFile)
            assertEquals("IMG_002.jpg", movedFile.name)
            assertEquals(mtime2, movedFile.lastModified())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `applyCoverOverrides applies valid cover inside album and flags stale ones`() {
        val root = Files.createTempDirectory("cover_override_test").toFile()
        try {
            val dirA = File(root, "A")
            val dirB = File(root, "B")
            val defaultA = File(dirA, "default.jpg").absolutePath
            val defaultB = File(dirB, "default.jpg").absolutePath
            val customA = File(dirA, "custom.jpg").absolutePath
            val missingB = File(dirB, "missing.jpg").absolutePath
            val albumA = AlbumEntry(dirA, root, photoCount = 5, coverPath = defaultA, newestMtime = 100L)
            val albumB = AlbumEntry(dirB, root, photoCount = 3, coverPath = defaultB, newestMtime = 90L)
            val overrides = mapOf(
                albumA.path to customA,
                albumB.path to missingB
            )
            val (updated, stale) = AlbumStore.applyCoverOverrides(
                albums = listOf(albumA, albumB),
                overrides = overrides,
                fileExists = { it == customA }
            )
            assertEquals(customA, updated[0].coverPath)
            assertEquals(defaultB, updated[1].coverPath)
            assertEquals(setOf(albumB.path), stale)
        } finally {
            root.deleteRecursively()
        }
    }
}
