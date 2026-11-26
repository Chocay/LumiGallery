package com.alpher.phototime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PhotoCommentTest {

    @Test
    fun exif_comment_support_handles_uppercase_camera_extensions() {
        assertTrue(PhotoComment.supportsExifComment("/DCIM/100MSDCF/DSC00001.JPG"))
        assertTrue(PhotoComment.supportsExifComment("/DCIM/IMG_0001.JPEG"))
        assertTrue(PhotoComment.supportsExifComment("/Pictures/shot.webp"))
        assertFalse(PhotoComment.supportsExifComment("/DCIM/IMG_0001.HEIC"))
        assertFalse(PhotoComment.supportsExifComment("/DCIM/RAW_0001.DNG"))
        assertFalse(PhotoComment.supportsExifComment("/DCIM/C0001.MP4"))
    }

    @Test
    fun pref_round_trip_and_legacy_migration() {
        val list = listOf(
            PtBackup.CommentEntry(time = "2026-11-26 15:02", text = "第一条评论\n换行=测试"),
            PtBackup.CommentEntry(time = "2026-11-26 15:08", text = "第二条评论")
        )
        val encoded = PhotoComment.encodePrefs(list)!!
        assertEquals(list, PhotoComment.decodePrefs(encoded))
        assertNull(PhotoComment.encodePrefs(emptyList()))

        // 旧版单条纯文本评论也应能被兼容读取
        val legacy = PhotoComment.decodePrefs("  老版本留下的备忘  ")
        assertEquals(listOf(PtBackup.CommentEntry(time = "", text = "老版本留下的备忘")), legacy)
    }

    @Test
    fun timestamp_uses_minute_precision() {
        val dt = LocalDateTime.of(2026, 11, 26, 9, 5, 42)
        assertEquals("2026-11-26 09:05", PhotoComment.formatTimestamp(dt))
    }

    @Test
    fun save_result_flags_no_file_space_as_failure() {
        val full = PhotoComment.SaveResult(PhotoComment.SaveStatus.NO_FILE_SPACE)
        assertFalse(full.ok)
        assertFalse(full.savedInFile)

        val inFile = PhotoComment.SaveResult(PhotoComment.SaveStatus.SAVED_IN_FILE)
        assertTrue(inFile.ok)
        assertTrue(inFile.savedInFile)

        val local = PhotoComment.SaveResult(PhotoComment.SaveStatus.SAVED_LOCAL_ONLY)
        assertTrue(local.ok)
        assertFalse(local.savedInFile)
    }
}
