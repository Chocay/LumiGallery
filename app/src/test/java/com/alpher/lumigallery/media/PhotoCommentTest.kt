package com.alpher.lumigallery.media

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun timestamp_uses_minute_precision() {
        val dt = LocalDateTime.of(2026, 11, 26, 9, 5, 42)
        assertEquals("2026-11-26 09:05", PhotoComment.formatTimestamp(dt))
    }

    @Test
    fun save_result_marks_only_file_write_as_success() {
        assertFalse(PhotoComment.SaveResult(PhotoComment.SaveStatus.NO_FILE_SPACE).ok)
        assertFalse(PhotoComment.SaveResult(PhotoComment.SaveStatus.UNSUPPORTED_FORMAT).ok)
        assertFalse(PhotoComment.SaveResult(PhotoComment.SaveStatus.EMPTY_TEXT).ok)
        assertTrue(PhotoComment.SaveResult(PhotoComment.SaveStatus.SAVED_IN_FILE).ok)
    }
}
