package com.chocay.lumigallery.model

import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 视觉指纹计算与按相似性排序（单图基准 + 全局聚簇连排）测试。
 */
class VisualSimilarityTest {

    private fun solidGradientArgb(
        w: Int = 36,
        h: Int = 32,
        rShift: Int = 0,
        flipHorizontal: Boolean = false,
        tintRedVsBlue: Boolean = true
    ): IntArray {
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val u = if (flipHorizontal) (w - 1 - x) else x
                val lum = ((u * 200) / w + rShift).coerceIn(0, 255)
                val r = if (tintRedVsBlue) lum else (lum / 4)
                val g = (lum * 2) / 3
                val b = if (tintRedVsBlue) (lum / 4) else lum
                out[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return out
    }

    private fun photo(
        name: String,
        shot: LocalDateTime? = null,
        sig: VisualSig? = null,
        sizeBytes: Long = 0L
    ) = PhotoItem(
        file = File("/albums/$name"),
        exifTime = shot,
        mediaModify = shot,
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true,
        sizeBytes = sizeBytes,
        visualSig = sig
    )

    @Test
    fun `dHash resists slight brightness shifts and distinguishes inverted gradient`() {
        val base = VisualSimilarity.computeFromArgb(solidGradientArgb(rShift = 10), 36, 32)
        val brighter = VisualSimilarity.computeFromArgb(solidGradientArgb(rShift = 35), 36, 32)
        val inverted = VisualSimilarity.computeFromArgb(solidGradientArgb(flipHorizontal = true), 36, 32)

        assertTrue(VisualSimilarity.dHashDistance(base, brighter) <= 2)
        assertTrue(VisualSimilarity.dHashDistance(base, inverted) >= 24)
        assertTrue(VisualSimilarity.distance(base, brighter) < VisualSimilarity.distance(base, inverted))
    }

    @Test
    fun `color signature penalizes identical structure with totally different hue`() {
        val warm = VisualSimilarity.computeFromArgb(solidGradientArgb(tintRedVsBlue = true), 36, 32)
        val cool = VisualSimilarity.computeFromArgb(solidGradientArgb(tintRedVsBlue = false), 36, 32)

        assertTrue(VisualSimilarity.colorDistance(warm, cool) > 10)
        assertTrue(VisualSimilarity.distance(warm, cool) > 10)
    }

    @Test
    fun `reference sort places anchor first and sorts remaining by distance with missing-sig at bottom`() {
        val anchorSig = VisualSig(dHash = 0x0000_0000_0000_0000L, colorSig = 0x2000_2000_2000_2000L)
        val closeSig = VisualSig(dHash = 0x0000_0000_0000_0003L, colorSig = 0x2000_2000_2000_2000L) // dist = 8
        val midSig = VisualSig(dHash = 0x0000_0000_0000_00FFL, colorSig = 0x2000_2000_2000_2000L)   // dist = 32
        val farSig = VisualSig(dHash = 0xFFFF_FFFF_FFFF_FFFFuL.toLong(), colorSig = 0L)

        val anchor = photo("anchor.jpg", sig = anchorSig)
        val close = photo("close.jpg", sig = closeSig)
        val mid = photo("mid.jpg", sig = midSig)
        val far = photo("far.jpg", sig = farSig)
        val missing = photo("no_sig.jpg", sig = null)

        val sorted = VisualSimilarity.sortByReference(
            listOf(missing, far, anchor, mid, close),
            anchorPath = anchor.path
        )
        assertEquals(
            listOf("anchor.jpg", "close.jpg", "mid.jpg", "far.jpg", "no_sig.jpg"),
            sorted.map { it.name }
        )
    }

    @Test
    fun `global cluster ranks pull scattered visually similar photos next to each other`() {
        val t = LocalDateTime.of(2024, 5, 1, 12, 0)
        val solo = photo("Solo.jpg", t.plusMinutes(15), VisualSig(0xFFFF_0000_FFFF_0000uL.toLong(), 0x7070_7070_7070_7070L))
        val seriesA1 = photo("A1.jpg", t.plusMinutes(10), VisualSig(0x0001_0001_0001_0001L, 0x4000_4000_4000_4000L))
        val seriesB1 = photo("B1.jpg", t.plusMinutes(9), VisualSig(0x7777_7777_7777_7777L, 0x1010_1010_1010_1010L))
        val seriesA2 = photo("A2.jpg", t.plusMinutes(8), VisualSig(0x0001_0001_0001_0003L, 0x4000_4000_4000_4000L))
        val seriesB2 = photo("B2.jpg", t.plusMinutes(7), VisualSig(0x7777_7777_7777_7775L, 0x1010_1010_1010_1010L))
        val seriesA3 = photo("A3.jpg", t.plusMinutes(6), VisualSig(0x0001_0001_0001_0007L, 0x4000_4000_4000_4000L))
        val noSig = photo("no_sig.jpg", t.plusMinutes(20), null)

        val input = listOf(solo, seriesA1, seriesB1, seriesA2, seriesB2, seriesA3, noSig)
        val descRanks = VisualSimilarity.computeGlobalClusterRanks(input, desc = true)
        val orderedDesc = input.sortedBy { descRanks[it.path] }.map { it.name }

        // 默认降序：多图相似簇（A 3 张 → B 2 张）排最前，孤立单图在后，缺指纹始终垫底
        assertEquals(listOf("A1.jpg", "A2.jpg", "A3.jpg", "B1.jpg", "B2.jpg", "Solo.jpg", "no_sig.jpg"), orderedDesc)

        // 升序（翻转）时有指纹部分反序，缺指纹依然垫底
        val ascRanks = VisualSimilarity.computeGlobalClusterRanks(input, desc = false)
        val orderedAsc = input.sortedBy { ascRanks[it.path] }.map { it.name }
        assertEquals(listOf("Solo.jpg", "B2.jpg", "B1.jpg", "A3.jpg", "A2.jpg", "A1.jpg", "no_sig.jpg"), orderedAsc)

        assertFalse(SortKey.SIMILAR.byMonth)
        assertTrue(SortKey.SIMILAR.descFirst)
        assertEquals("", SortKey.SIMILAR.groupOf(seriesA1))
    }

    @Test
    fun `global cluster LSH path handles large album over 2500 items cleanly`() {
        val baseTime = LocalDateTime.of(2025, 1, 1, 0, 0)
        val list = ArrayList<PhotoItem>(2700)
        for (i in 0 until 2700) {
            val cluster = i % 3
            val baseHash = when (cluster) {
                0 -> 0x1111_2222_3333_4444L
                1 -> -0x5555_4444_3333_2222L
                else -> 0x0F0F_0F0F_0F0F_0F0FL
            }
            list.add(
                photo(
                    name = "IMG_$i.jpg",
                    shot = baseTime.plusSeconds(i.toLong()),
                    sig = VisualSig(baseHash xor (i % 2).toLong(), 0x3000_3000_3000_3000L)
                )
            )
        }
        val ranks = VisualSimilarity.computeGlobalClusterRanks(list)
        assertEquals(2700, ranks.size)
        assertEquals((0 until 2700).toSet(), ranks.values.toSet())
    }

    @Test
    fun `near-similar photos in descending similarity sort put larger file size first`() {
        val t = LocalDateTime.of(2024, 6, 1, 10, 0)
        val sig = VisualSig(0x1111_2222_3333_4444L, 0x2000_2000_2000_2000L)
        val smallNewer = photo("small.jpg", t.plusMinutes(5), sig, sizeBytes = 350_000L)
        val largeOlder = photo("large.jpg", t, VisualSig(sig.dHash xor 1L, sig.colorSig), sizeBytes = 6_200_000L)
        val mediumMid = photo("medium.jpg", t.plusMinutes(2), VisualSig(sig.dHash xor 2L, sig.colorSig), sizeBytes = 1_800_000L)

        val ranks = VisualSimilarity.computeGlobalClusterRanks(
            listOf(smallNewer, largeOlder, mediumMid),
            desc = true
        )
        val ordered = listOf(smallNewer, largeOlder, mediumMid).sortedBy { ranks[it.path] }.map { it.name }
        assertEquals(listOf("large.jpg", "medium.jpg", "small.jpg"), ordered)
    }
}
