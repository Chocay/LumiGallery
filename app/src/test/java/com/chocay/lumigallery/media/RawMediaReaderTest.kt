package com.chocay.lumigallery.media

import androidx.exifinterface.media.ExifInterface
import com.chocay.lumigallery.model.ShootingParams
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RawMediaReaderTest {

    private fun fakeJpeg(payloadSize: Int): ByteArray {
        val out = ByteArray(payloadSize + 6)
        out[0] = 0xFF.toByte()
        out[1] = 0xD8.toByte()
        out[2] = 0xFF.toByte()
        out[3] = 0xDA.toByte()
        out[4] = 0x00
        out[5] = 0x02
        for (i in 6 until out.size - 2) {
            out[i] = (i and 0x7F).toByte()
        }
        out[out.size - 2] = 0xFF.toByte()
        out[out.size - 1] = 0xD9.toByte()
        return out
    }

    private fun box(type: String, payload: ByteArray): ByteArray {
        val bb = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(8 + payload.size)
        bb.put(type.toByteArray(Charsets.US_ASCII))
        bb.put(payload)
        return bb.array()
    }

    private fun uuidBox(uuidHex: String, inner: ByteArray): ByteArray {
        val uuid = ByteArray(16) { idx ->
            uuidHex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
        return box("uuid", uuid + inner)
    }

    private fun buildTiffIfdBlob(
        entries: List<Triple<Int, Int, ByteArray>>,
        littleEndian: Boolean = true
    ): ByteArray {
        val order = if (littleEndian) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN
        val tableBytes = 2 + entries.size * 12 + 4
        var dataOffset = 8 + tableBytes
        val extra = ByteArrayOutputStream()
        val dir = ByteBuffer.allocate(tableBytes).order(order)
        dir.putShort(entries.size.toShort())
        for ((tag, type, raw) in entries) {
            val count = when (type) {
                3 -> raw.size / 2
                4 -> raw.size / 4
                5 -> raw.size / 8
                else -> raw.size
            }
            dir.putShort(tag.toShort())
            dir.putShort(type.toShort())
            dir.putInt(count)
            if (raw.size <= 4) {
                val padded = ByteArray(4)
                System.arraycopy(raw, 0, padded, 0, raw.size)
                dir.put(padded)
            } else {
                dir.putInt(dataOffset)
                extra.write(raw)
                dataOffset += raw.size
            }
        }
        dir.putInt(0)

        val head = ByteBuffer.allocate(8).order(order)
        if (littleEndian) {
            head.put('I'.code.toByte()); head.put('I'.code.toByte()); head.putShort(42)
        } else {
            head.put('M'.code.toByte()); head.put('M'.code.toByte()); head.putShort(42)
        }
        head.putInt(8)
        return head.array() + dir.array() + extra.toByteArray()
    }

    private fun leShort(v: Int): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()

    private fun leInt(v: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    private fun leRational(num: Int, den: Int): ByteArray =
        ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putInt(num).putInt(den).array()

    @Test
    fun `extracts largest preview JPEG and orientation from TIFF NEF container`() {
        val root = Files.createTempDirectory("ptf-nef-test").toFile()
        try {
            val smallThumb = fakeJpeg(400)
            val largePreview = fakeJpeg(1600)

            // 构造：TIFF Header(8B) + IFD0(2 + 4*12 + 4 = 54B @8) + SubIFD(2 + 2*12 + 4 = 30B @62) + smallThumb(@92) + largePreview
            val ifd0Off = 8
            val subIfdOff = 8 + 2 + 4 * 12 + 4 // 62
            val smallOff = subIfdOff + 2 + 2 * 12 + 4 // 92
            val largeOff = smallOff + smallThumb.size

            val out = ByteBuffer.allocate(largeOff + largePreview.size).order(ByteOrder.LITTLE_ENDIAN)
            out.put('I'.code.toByte()); out.put('I'.code.toByte()); out.putShort(42)
            out.putInt(ifd0Off)

            // IFD0: Orientation(6), SubIFDs(subIfdOff), JPEGInterchangeFormat(smallOff), JPEGInterchangeFormatLength(smallThumb.size)
            out.putShort(4)
            out.putShort(0x0112); out.putShort(3); out.putInt(1); out.putShort(6); out.putShort(0)
            out.putShort(0x014A); out.putShort(13); out.putInt(1); out.putInt(subIfdOff)
            out.putShort(0x0201); out.putShort(4); out.putInt(1); out.putInt(smallOff)
            out.putShort(0x0202); out.putShort(4); out.putInt(1); out.putInt(smallThumb.size)
            out.putInt(0)

            // SubIFD: JpgFromRaw / JPEGInterchangeFormat(largeOff, largePreview.size)
            out.putShort(2)
            out.putShort(0x0201); out.putShort(4); out.putInt(1); out.putInt(largeOff)
            out.putShort(0x0202); out.putShort(4); out.putInt(1); out.putInt(largePreview.size)
            out.putInt(0)

            out.put(smallThumb)
            out.put(largePreview)

            val nef = File(root, "DSC_0001.NEF").apply { writeBytes(out.array()) }
            val preview = RawMediaReader.extractPreviewJpeg(nef)
            assertNotNull(preview)
            assertEquals(6, preview!!.outerOrientation)
            assertArrayEquals(largePreview, preview.jpegBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `extracts preview JPEG from Fujifilm RAF header`() {
        val root = Files.createTempDirectory("ptf-raf-test").toFile()
        try {
            val jpeg = fakeJpeg(900)
            val jpegOffset = 128
            val buf = ByteBuffer.allocate(jpegOffset + jpeg.size).order(ByteOrder.BIG_ENDIAN)
            buf.put("FUJIFILMCCD-RAW ".toByteArray(Charsets.US_ASCII))
            buf.position(84)
            buf.putInt(jpegOffset)
            buf.putInt(jpeg.size)
            buf.position(jpegOffset)
            buf.put(jpeg)

            val rafFile = File(root, "DSCF1001.RAF").apply { writeBytes(buf.array()) }
            val preview = RawMediaReader.extractPreviewJpeg(rafFile)
            assertNotNull(preview)
            assertArrayEquals(jpeg, preview!!.jpegBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `reads Canon CR3 EXIF time, params, GPS, and PRVW JPEG`() {
        val root = Files.createTempDirectory("ptf-cr3-test").toFile()
        try {
            val prvwJpeg = fakeJpeg(1200)
            val ftyp = box("ftyp", "crx \u0000\u0000\u0000\u0001crx isom".toByteArray(Charsets.US_ASCII))

            val cmt1 = box(
                "CMT1",
                buildTiffIfdBlob(
                    listOf(
                        Triple(0x010F, 2, "Canon\u0000".toByteArray(Charsets.US_ASCII)),
                        Triple(0x0110, 2, "Canon EOS R5\u0000".toByteArray(Charsets.US_ASCII)),
                        Triple(0x0112, 3, leShort(6))
                    )
                )
            )
            val cmt2 = box(
                "CMT2",
                buildTiffIfdBlob(
                    listOf(
                        Triple(0x9003, 2, "2026:08:15 19:30:45\u0000".toByteArray(Charsets.US_ASCII)),
                        Triple(0x9011, 2, "+08:00\u0000".toByteArray(Charsets.US_ASCII)),
                        Triple(0x829A, 5, leRational(1, 250)),
                        Triple(0x829D, 5, leRational(28, 10)),
                        Triple(0x8827, 3, leShort(800)),
                        Triple(0x920A, 5, leRational(50, 1)),
                        Triple(0xA002, 4, leInt(8192)),
                        Triple(0xA003, 4, leInt(5464))
                    )
                )
            )
            val cmt4 = box(
                "CMT4",
                buildTiffIfdBlob(
                    listOf(
                        Triple(0x0001, 2, "N\u0000".toByteArray(Charsets.US_ASCII)),
                        Triple(0x0002, 5, leRational(29, 1) + leRational(33, 1) + leRational(0, 1)),
                        Triple(0x0003, 2, "E\u0000".toByteArray(Charsets.US_ASCII)),
                        Triple(0x0004, 5, leRational(106, 1) + leRational(30, 1) + leRational(0, 1))
                    )
                )
            )

            val metaUuid = uuidBox("85c0b687820f11e08111f4ce462b6a48", cmt1 + cmt2 + cmt4)
            val prvwPayload = ByteBuffer.allocate(12 + prvwJpeg.size).order(ByteOrder.BIG_ENDIAN)
                .putInt(0)
                .putShort(1620)
                .putShort(1080)
                .putInt(prvwJpeg.size)
                .put(prvwJpeg)
                .array()
            val prvwUuid = uuidBox("eaf42b5e1c984b88b9fbb7dc406e4d16", box("PRVW", prvwPayload))
            val moov = box("moov", metaUuid + prvwUuid)

            val cr3 = File(root, "IMG_8888.CR3").apply { writeBytes(ftyp + moov) }

            assertTrue(RawMediaReader.isCr3File(cr3))
            val meta = RawMediaReader.readCr3Meta(cr3, ShootingParams(format = "cr3", fileSize = cr3.length()))
            assertNotNull(meta)
            assertEquals(LocalDateTime.of(2026, 8, 15, 19, 30, 45), meta!!.time)
            assertEquals("+08:00", meta.params.offsetOriginal)
            assertEquals("Canon", meta.params.make)
            assertEquals("Canon EOS R5", meta.params.model)
            assertEquals("f/2.8", meta.params.aperture)
            assertEquals("1/250 s", meta.params.shutter)
            assertEquals("ISO 800", meta.params.iso)
            assertEquals("50 mm", meta.params.focal)
            assertEquals(8192, meta.params.width)
            assertEquals(5464, meta.params.height)
            assertEquals(6, meta.params.orientation)
            assertTrue(meta.hasGps)
            assertEquals(29.55, meta.params.lat!!, 1e-4)
            assertEquals(106.50, meta.params.lon!!, 1e-4)
            assertEquals("Canon EOS R5", RawMediaReader.readCr3Tag(cr3, ExifInterface.TAG_MODEL))

            val preview = RawMediaReader.extractPreviewJpeg(cr3)
            assertNotNull(preview)
            assertEquals(6, preview!!.outerOrientation)
            assertArrayEquals(prvwJpeg, preview.jpegBytes)
        } finally {
            root.deleteRecursively()
        }
    }
}
