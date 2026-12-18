package com.alpher.lumigallery.file

import com.alpher.lumigallery.media.PhotoScanner
import com.alpher.lumigallery.model.AlbumEntry
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.TimeSource
import com.alpher.lumigallery.ui.viewer.displayStoragePath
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
    fun `createAlbum places album under Pictures by default and keeps empty album in scanAlbums and fromCache`() {
        val root = Files.createTempDirectory("ptf-root").toFile()
        try {
            val pictures = File(root, "Pictures").apply { mkdirs() }
            val dcim = File(root, "DCIM").apply { mkdirs() }
            val created = MediaTransfer.createAlbum(root, "旅行精选")
            assertTrue(created.ok)
            assertNotNull(created.dir)
            assertEquals(File(pictures, "旅行精选").absolutePath, created.dir!!.absolutePath)
            assertTrue(created.dir!!.isDirectory)

            val createdInDcim = MediaTransfer.createAlbum(root, "相机精选", parentDir = dcim)
            assertTrue(createdInDcim.ok)
            assertEquals(File(dcim, "相机精选").absolutePath, createdInDcim.dir!!.absolutePath)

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
            assertEquals("IMG_001_001.jpg", copiedFile.name)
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

    @Test
    fun `nextSaveAsName appends _PTF1 and increments existing _PTFN suffix`() {
        assertEquals(
            "IMG_001_PTF1.jpg",
            MediaTransfer.nextSaveAsName("IMG_001.jpg") { false }
        )
        assertEquals(
            "IMG_001_PTF2.jpg",
            MediaTransfer.nextSaveAsName("IMG_001_PTF1.jpg") { false }
        )
        assertEquals(
            "IMG_001_PTF10.jpg",
            MediaTransfer.nextSaveAsName("IMG_001_PTF9.jpg") { false }
        )
        assertEquals(
            "IMG_001_PTF3.jpg",
            MediaTransfer.nextSaveAsName("IMG_001.jpg") { it in setOf("IMG_001_PTF1.jpg", "IMG_001_PTF2.jpg") }
        )
        assertEquals(
            "IMG_001_PTF4.jpg",
            MediaTransfer.nextSaveAsName("IMG_001_PTF1.jpg") { it in setOf("IMG_001_PTF2.jpg", "IMG_001_PTF3.jpg") }
        )
        assertEquals(
            "raw_file_PTF2",
            MediaTransfer.nextSaveAsName("raw_file_PTF1") { false }
        )
    }

    @Test
    fun `cloneForSaveAs preserves mtime and increments _PTF suffix cleanly`() {
        val dir = Files.createTempDirectory("save_as_clone_test").toFile()
        try {
            val fixedMtime = 1_740_123_456_000L
            val orig = File(dir, "IMG_2026.jpg").apply {
                writeText("original-payload")
                setLastModified(fixedMtime)
            }
            val first = MediaTransfer.cloneForSaveAs(orig)
            assertNotNull(first)
            assertEquals("IMG_2026_PTF1.jpg", first!!.name)
            assertEquals(fixedMtime, first.lastModified())
            assertEquals("original-payload", first.readText())

            val secondFromFirst = MediaTransfer.cloneForSaveAs(first)
            assertNotNull(secondFromFirst)
            assertEquals("IMG_2026_PTF2.jpg", secondFromFirst!!.name)
            assertEquals(fixedMtime, secondFromFirst.lastModified())

            val thirdFromOrig = MediaTransfer.cloneForSaveAs(orig)
            assertNotNull(thirdFromOrig)
            assertEquals("IMG_2026_PTF3.jpg", thirdFromOrig!!.name)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `displayStoragePath strips primary emulated storage prefix and leading slash`() {
        assertEquals(
            "DCIM/Camera/IMG_001.jpg",
            displayStoragePath("/storage/emulated/0/DCIM/Camera/IMG_001.jpg")
        )
        assertEquals(
            "",
            displayStoragePath("/storage/emulated/0")
        )
        assertEquals(
            "storage/1234-5678/Pictures/a.jpg",
            displayStoragePath("/storage/1234-5678/Pictures/a.jpg")
        )
    }

    @Test
    fun `scanAlbumDirs updates affected directories accurately without scanning root`() {
        val root = Files.createTempDirectory("ptf-scan-dirs").toFile()
        try {
            val dirA = File(root, "AlbumA").apply { mkdirs() }
            val dirB = File(root, "AlbumB").apply { mkdirs() }
            val a1 = File(dirA, "a1.jpg").apply {
                writeText("1")
                setLastModified(1_000_000L)
            }
            val a2 = File(dirA, "a2.jpg").apply {
                writeText("2")
                setLastModified(2_000_000L)
            }
            val b1 = File(dirB, "b1.jpg").apply {
                writeText("3")
                setLastModified(1_500_000L)
            }
            val res = PhotoScanner.scanAlbumDirs(root, setOf(dirA.absolutePath, dirB.absolutePath))
            assertEquals(2, res[dirA.absolutePath]?.photoCount)
            assertEquals(a2.absolutePath, res[dirA.absolutePath]?.coverPath)
            assertEquals(1, res[dirB.absolutePath]?.photoCount)
            assertEquals(b1.absolutePath, res[dirB.absolutePath]?.coverPath)

            // 清空 dirB 后，非自建空相册应返回 null；若在 extraEmptyDirs 中则保留 0 张条目
            assertTrue(b1.delete())
            assertTrue(a2.delete())
            val resAfter = PhotoScanner.scanAlbumDirs(root, setOf(dirA.absolutePath, dirB.absolutePath))
            assertEquals(1, resAfter[dirA.absolutePath]?.photoCount)
            assertEquals(a1.absolutePath, resAfter[dirA.absolutePath]?.coverPath)
            assertNull(resAfter[dirB.absolutePath])

            val resKeepEmpty = PhotoScanner.scanAlbumDirs(
                root,
                setOf(dirB.absolutePath),
                extraEmptyDirs = setOf(dirB.absolutePath)
            )
            assertEquals(0, resKeepEmpty[dirB.absolutePath]?.photoCount)
        } finally {
            root.deleteRecursively()
        }
    }
}
