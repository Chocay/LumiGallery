package com.chocay.lumigallery.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 扩展名分类的边界。
 *
 * 这里判断错一个，后果是「以为能改、点了没反应」或者「能改却没去改」，
 * 都比报错更难排查，所以每条都锁住。
 */
class MediaExtTest {

    @Test
    fun photos_and_videos_are_both_media() {
        listOf("jpg", "jpeg", "png", "webp", "heic", "mp4", "mov", "mkv", "3gp").forEach {
            assertTrue("$it 应该被扫到", MediaExt.isMedia(it))
        }
    }

    @Test
    fun mp4_family_can_write_container_time() {
        listOf("mp4", "m4v", "mov", "3gp", "3gpp", "f4v").forEach { ext ->
            assertTrue("$ext", MediaExt.isVideo(ext))
            assertTrue("$ext 应该能写 mvhd", MediaExt.writable(ext))
        }
    }

    @Test
    fun other_containers_are_video_but_not_writable() {
        listOf("mkv", "avi", "webm", "wmv", "flv").forEach { ext ->
            assertTrue("$ext 应该被当成视频", MediaExt.isVideo(ext))
            assertFalse("$ext 不能写容器时间", MediaExt.writable(ext))
        }
    }

    @Test
    fun heic_is_an_image_that_cannot_be_written() {
        assertTrue(MediaExt.isImage("heic"))
        assertFalse(MediaExt.isVideo("heic"))
        assertFalse(MediaExt.writable("heic"))
    }

    @Test
    fun camera_raw_formats_are_recognized_as_readonly_images() {
        listOf(
            "nef", "NEF", "nrw",
            "cr2", "CR3", "crw",
            "arw", "ARW", "sr2", "srf",
            "raf", "orf", "rw2", "pef", "dng", "srw", "3fr", "iiq", "x3f", "rwl"
        ).forEach { ext ->
            assertTrue("$ext 应该被扫描为图片", MediaExt.isImage(ext))
            assertTrue("$ext 应该被识别为图片/媒体", MediaExt.isMedia(ext))
            assertTrue("$ext 应该判定为 RAW", MediaExt.isRaw(ext))
            assertFalse("$ext 不应被当成视频", MediaExt.isVideo(ext))
            assertFalse("$ext 不应原地写回 EXIF", MediaExt.writable(ext))
        }
        assertFalse(MediaExt.isRaw("jpg"))
        assertFalse(MediaExt.isRaw("heic"))
    }

    @Test
    fun jpeg_can_be_written() {
        assertTrue(MediaExt.isImage("jpg"))
        assertTrue(MediaExt.writable("jpg"))
        // 相机原生常导出大写扩展名（如 DSC00001.JPG / IMG_0001.JPEG / C0001.MP4）
        assertTrue(MediaExt.isImage("JPG"))
        assertTrue(MediaExt.writable("JPG"))
        assertTrue(MediaExt.writable("JPEG"))
        assertFalse(MediaExt.isVideo("JPG"))
        assertTrue(MediaExt.isVideo("MP4"))
        assertTrue(MediaExt.writable("MP4"))
    }

    @Test
    fun unrelated_files_are_ignored() {
        listOf("txt", "pdf", "mp3", "xml", "json", "").forEach {
            assertFalse("$it 不该被扫", MediaExt.isMedia(it))
            assertFalse(MediaExt.writable(it))
        }
    }

    @Test
    fun duration_is_formatted_compactly() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:05", formatDuration(5_000))
        assertEquals("0:32", formatDuration(32_400))
        assertEquals("12:05", formatDuration(725_000))
        assertEquals("1:02:33", formatDuration(3_753_000))
    }
}
