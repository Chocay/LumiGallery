package com.chocay.lumigallery.media

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoTest {

    private fun box(type: String, payloadSize: Int): ByteArray {
        val total = 8 + payloadSize
        val buf = ByteBuffer.allocate(total)
        buf.putInt(total)
        buf.put(type.toByteArray(StandardCharsets.US_ASCII))
        return buf.array()
    }

    private fun minimalMp4(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(box("ftyp", 16))
        out.write(box("moov", 24))
        out.write(box("mdat", 32))
        return out.toByteArray()
    }

    @Test
    fun detects_v1_microvideo_and_returns_exact_mp4_range() {
        val dir = Files.createTempDirectory("ptf-mp").toFile().apply { deleteOnExit() }
        val file = dir.resolve("MVIMG_20240501_120000.jpg").apply { deleteOnExit() }
        val xmp = "<x:xmpmeta><rdf:Description GCamera:MicroVideo=\"1\" GCamera:MicroVideoOffset=\"%d\"/></x:xmpmeta>"
        val mp4 = minimalMp4()
        val head = ByteArrayOutputStream().apply {
            write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE1.toByte()))
            write(String.format(xmp, mp4.size).toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(0xFF.toByte(), 0xD9.toByte()))
        }.toByteArray()
        file.writeBytes(head + mp4)

        val range = MotionPhoto.findEmbeddedMp4(file)
        assertNotNull(range)
        assertEquals(head.size.toLong(), range!!.offset)
        assertEquals(mp4.size.toLong(), range.length)
        assertTrue(MotionPhoto.isMotionPhoto(file))
    }

    @Test
    fun detects_v2_motionphoto_container_directory() {
        val dir = Files.createTempDirectory("ptf-mp").toFile().apply { deleteOnExit() }
        val file = dir.resolve("PXL_20240501_120000.MP.jpg").apply { deleteOnExit() }
        val mp4 = minimalMp4()
        val xmp = "<x:xmpmeta GCamera:MotionPhoto=\"1\"><Container:Item Item:Semantic=\"Primary\" Item:Length=\"0\"/><Container:Item Item:Semantic=\"MotionPhoto\" Item:Mime=\"video/mp4\" Item:Length=\"${mp4.size}\"/></x:xmpmeta>"
        val head = ByteArrayOutputStream().apply {
            write(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
            write(xmp.toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(0xFF.toByte(), 0xD9.toByte()))
        }.toByteArray()
        file.writeBytes(head + mp4)

        val range = MotionPhoto.findEmbeddedMp4(file)
        assertNotNull(range)
        assertEquals(head.size.toLong(), range!!.offset)
        assertEquals(mp4.size.toLong(), range.length)
    }

    @Test
    fun detects_samsung_seft_motionphoto_and_excludes_trailer() {
        val dir = Files.createTempDirectory("ptf-mp").toFile().apply { deleteOnExit() }
        val file = dir.resolve("20240501_120000.jpg").apply { deleteOnExit() }
        val mp4 = minimalMp4()
        val jpegPrefix = ByteArray(128) { 0x41 }
        val marker = "MotionPhoto_Data".toByteArray(StandardCharsets.US_ASCII)
        val seftFooter = "SEFH0000EXTRA_SEFT".toByteArray(StandardCharsets.US_ASCII)
        file.writeBytes(jpegPrefix + marker + mp4 + seftFooter)

        val range = MotionPhoto.findEmbeddedMp4(file)
        assertNotNull(range)
        assertEquals((jpegPrefix.size + marker.size).toLong(), range!!.offset)
        // 三星 SEFT 尾部字节必须被排除，确保长度只包含纯净 MP4 盒
        assertEquals(mp4.size.toLong(), range.length)
    }

    @Test
    fun plain_jpeg_is_not_mistaken_for_motion_photo() {
        val dir = Files.createTempDirectory("ptf-mp").toFile().apply { deleteOnExit() }
        val file = dir.resolve("IMG_20240501_120000.jpg").apply { deleteOnExit() }
        file.writeBytes(ByteArray(256) { 0xFF.toByte() })

        assertNull(MotionPhoto.findEmbeddedMp4(file))
        assertFalse(MotionPhoto.isMotionPhoto(file))
    }
}
