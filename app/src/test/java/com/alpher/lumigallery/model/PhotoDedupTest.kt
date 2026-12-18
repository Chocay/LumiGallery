package com.alpher.lumigallery.model

import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoDedupTest {

    private fun photo(
        name: String,
        sizeBytes: Long,
        sig: VisualSig?,
        width: Int = 4000,
        height: Int = 3000,
        hasGps: Boolean = false
    ): PhotoItem = PhotoItem(
        file = File("/DCIM/Camera/$name"),
        exifTime = LocalDateTime.of(2026, 6, 1, 12, 0, 0),
        mediaModify = LocalDateTime.of(2026, 6, 1, 12, 0, 0),
        hasGps = hasGps,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true,
        sizeBytes = sizeBytes,
        params = ShootingParams(width = width, height = height),
        visualSig = sig
    )

    @Test
    fun `empty and single item produce no duplicate groups`() {
        assertTrue(PhotoDedup.analyze(emptyList()).groups.isEmpty())
        val single = listOf(photo("a.jpg", 2_000_000L, VisualSig(0x1111L, 0x2222L)))
        assertTrue(PhotoDedup.analyze(single).groups.isEmpty())
    }

    @Test
    fun `groups identical and near-identical photos and keeps highest quality`() {
        val baseSig = VisualSig(0x0F0F0F0F0F0F0F0FL, 0x4010401040104010L)
        val compressed = photo("copy_small.jpg", 900_000L, baseSig, width = 2000, height = 1500)
        val original = photo("orig_large.jpg", 4_500_000L, baseSig, width = 4000, height = 3000)
        val nearDup = photo("near_dup.jpg", 3_200_000L, VisualSig(baseSig.dHash xor 0x3L, baseSig.colorSig), width = 4000, height = 3000)
        val unrelated = photo("other.jpg", 3_000_000L, VisualSig(0xF0F0F0F0F0F0F0F0uL.toLong(), 0L))

        val result = PhotoDedup.analyze(
            listOf(compressed, unrelated, nearDup, original),
            DedupSensitivity.NORMAL
        )
        assertEquals(1, result.groups.size)
        val group = result.groups.first()
        assertEquals(original.path, group.keepPath)
        assertEquals(listOf(original.path, nearDup.path, compressed.path), group.items.map { it.path })
        assertEquals(2, result.totalDuplicateCount)
        assertEquals(900_000L + 3_200_000L, result.totalReclaimableBytes)

        val defaultDelete = result.defaultDeletePaths()
        assertFalse(original.path in defaultDelete)
        assertTrue(nearDup.path in defaultDelete)
        assertTrue(compressed.path in defaultDelete)
    }

    @Test
    fun `sensitivity controls threshold strictly`() {
        val sigA = VisualSig(0x123456789ABCDEF0L, 0x4000400040004000L)
        // dHash diff = 2 bits -> distance = 12 (> STRICT 6, <= NORMAL 24)
        val sigNormal = VisualSig(sigA.dHash xor 0x3L, sigA.colorSig)
        // dHash diff = 5 bits -> distance = 30 (> NORMAL 24, <= BURST 56)
        val sigBurst = VisualSig(sigA.dHash xor 0x1FL, sigA.colorSig)

        val normalItems = listOf(
            photo("a.jpg", 3_000_000L, sigA),
            photo("b.jpg", 2_000_000L, sigNormal)
        )
        assertTrue(PhotoDedup.analyze(normalItems, DedupSensitivity.STRICT).groups.isEmpty())
        assertEquals(1, PhotoDedup.analyze(normalItems, DedupSensitivity.NORMAL).groups.size)

        val burstItems = listOf(
            photo("a.jpg", 3_000_000L, sigA),
            photo("c.jpg", 2_000_000L, sigBurst)
        )
        assertTrue(PhotoDedup.analyze(burstItems, DedupSensitivity.NORMAL).groups.isEmpty())
        assertEquals(1, PhotoDedup.analyze(burstItems, DedupSensitivity.BURST).groups.size)
    }

    @Test
    fun `items without visualSig are ignored safely`() {
        val sig = VisualSig(0x1111L, 0x2222L)
        val items = listOf(
            photo("a.jpg", 2_000_000L, sig),
            photo("missing1.jpg", 2_000_000L, null),
            photo("missing2.jpg", 2_000_000L, null)
        )
        val res = PhotoDedup.analyze(items)
        assertTrue(res.groups.isEmpty())
    }

    @Test
    fun `groups are sorted by newest timestamp first`() {
        val sigOlder = VisualSig(0x1111111111111111L, 0x1000100010001000L)
        val sigNewer = VisualSig(0x7F7F7F7F7F7F7F7FL, 0x7000700070007000L)
        val old1 = photo("old1.jpg", 2_000_000L, sigOlder).copy(
            exifTime = LocalDateTime.of(2025, 1, 1, 10, 0, 0)
        )
        val old2 = photo("old2.jpg", 1_500_000L, sigOlder).copy(
            exifTime = LocalDateTime.of(2025, 1, 1, 10, 0, 1)
        )
        val new1 = photo("new1.jpg", 2_000_000L, sigNewer).copy(
            exifTime = LocalDateTime.of(2026, 12, 1, 18, 0, 0)
        )
        val new2 = photo("new2.jpg", 1_500_000L, sigNewer).copy(
            exifTime = LocalDateTime.of(2026, 12, 1, 18, 0, 1)
        )

        val res = PhotoDedup.analyze(listOf(old1, old2, new1, new2), DedupSensitivity.NORMAL)
        assertEquals(2, res.groups.size)
        assertEquals(new1.path, res.groups[0].keepPath)
        assertEquals(old1.path, res.groups[1].keepPath)
    }

    @Test
    fun `keep priority prefers larger file size before resolution then gps then exifTime`() {
        val sig = VisualSig(0x2222222222222222L, 0x2000200020002000L)
        val highResSmallSize = photo("hi_res_small.jpg", 1_500_000L, sig, width = 6000, height = 4000, hasGps = true)
        val largerFile = photo("larger.jpg", 4_000_000L, sig, width = 4000, height = 3000, hasGps = false)
        val sameSizeHiRes = photo("same_size_hi.jpg", 4_000_000L, sig, width = 4032, height = 3024, hasGps = false)

        val res = PhotoDedup.analyze(listOf(highResSmallSize, largerFile, sameSizeHiRes), DedupSensitivity.STRICT)
        assertEquals(1, res.groups.size)
        val group = res.groups.first()
        assertEquals(sameSizeHiRes.path, group.keepPath)
        assertEquals(listOf(sameSizeHiRes.path, largerFile.path, highResSmallSize.path), group.items.map { it.path })
    }

    @Test
    fun `formatBytes formats B KB MB GB cleanly`() {
        assertEquals("0 B", PhotoDedup.formatBytes(0))
        assertEquals("512 B", PhotoDedup.formatBytes(512))
        assertEquals("500 KB", PhotoDedup.formatBytes(500 * 1024L))
        assertEquals("3.5 MB", PhotoDedup.formatBytes((3.5 * 1024 * 1024).toLong()))
        assertEquals("1.25 GB", PhotoDedup.formatBytes((1.25 * 1024 * 1024 * 1024).toLong()))
    }
}
