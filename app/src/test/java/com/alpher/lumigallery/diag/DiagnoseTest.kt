package com.alpher.lumigallery.diag

import com.alpher.lumigallery.backup.PtBackup
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnoseTest {

    @Test
    fun summarizeUserComment_condenses_ptf_and_ptc_payloads() {
        assertEquals("空", Diagnose.summarizeUserComment(null))
        assertEquals("空", Diagnose.summarizeUserComment("   "))

        val backup = PtBackup.encode(
            PtBackup.Data(
                name = "DSC00001.JPG",
                shot = LocalDateTime.of(2025, 1, 2, 3, 4, 5),
                mtime = 1_700_000_000_000L,
                lat = null,
                lon = null,
                altitude = null,
                gpsMarker = null,
                savedAt = 1_700_000_000_000L,
                comments = listOf(PtBackup.CommentEntry("2026-11-26 15:00", "海边备注"))
            )
        )
        val backupSummary = Diagnose.summarizeUserComment(backup)
        assertTrue(backupSummary.startsWith("元数据备份(PTF1) · 1条评论"))

        val commentsOnly = PtBackup.encodeCommentsOnly(
            listOf(
                PtBackup.CommentEntry("2026-11-26 15:00", "第一条"),
                PtBackup.CommentEntry("2026-11-26 15:05", "第二条")
            )
        )
        val cmtSummary = Diagnose.summarizeUserComment(commentsOnly)
        assertTrue(cmtSummary.startsWith("内嵌评论(PTF1) · 2条"))
    }

    @Test
    fun jpegSegmentRows_formats_compact_single_line_labels() {
        val dir = Files.createTempDirectory("ptf-diag").toFile().apply { deleteOnExit() }
        val jpg = dir.resolve("test.jpg").apply { deleteOnExit() }
        val bytes = ByteArrayOutputStream().apply {
            // SOI
            write(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
            // APP1 Exif ("Exif\0\0" -> len = 2 + 6 = 8)
            write(byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0x00, 0x08))
            write("Exif\u0000\u0000".toByteArray())
            // SOS (len = 4)
            write(byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0x00, 0x04, 0x00, 0x00))
        }.toByteArray()
        jpg.writeBytes(bytes)

        val rows = Diagnose.jpegSegmentRows(jpg)
        assertEquals(2, rows.size)
        assertEquals("APP1 (Exif #1)", rows[0].label)
        assertTrue(rows[0].value.startsWith("@2 · "))
        assertEquals("SOS", rows[1].label)
    }
}
