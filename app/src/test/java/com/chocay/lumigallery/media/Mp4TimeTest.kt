package com.chocay.lumigallery.media

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MP4 容器时间读写的边界测试。
 *
 * 这些用例是拿真实的 box 字节构造出来的最小文件 —— mp4 解析出错的方式都很隐蔽
 * （moov 在 mdat 之后、64 位 size、v0/v1 布局不同），必须锁住。
 */
class Mp4TimeTest {

    private val FIXED = LocalDateTime.of(2019, 4, 4, 16, 7, 36)
    private val OTHER = LocalDateTime.of(2001, 8, 15, 3, 22, 11)

    // ---------------------------------------------------------------- 构造

    private fun box(type: String, payload: ByteArray): ByteArray {
        val b = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
        b.putInt(8 + payload.size)
        b.put(type.toByteArray(StandardCharsets.US_ASCII))
        b.put(payload)
        return b.array()
    }

    /** 64 位 size 的 box：size 写 1，真正的长度放在后面 8 字节 */
    private fun box64(type: String, payload: ByteArray): ByteArray {
        val b = ByteBuffer.allocate(16 + payload.size).order(ByteOrder.BIG_ENDIAN)
        b.putInt(1)
        b.put(type.toByteArray(StandardCharsets.US_ASCII))
        b.putLong(16L + payload.size)
        b.put(payload)
        return b.array()
    }

    /** 标准 mvhd v0：payload 100 字节（4 头 + 4+4 时间 + 4 timescale + 4 duration + 80 余项） */
    private fun mvhdV0(creation: Long, modification: Long): ByteArray {
        val p = ByteBuffer.allocate(100).order(ByteOrder.BIG_ENDIAN)
        p.put(0)                              // version 0
        p.put(byteArrayOf(0, 0, 0))           // flags
        p.putInt(creation.toInt())            // 无符号 32 位
        p.putInt(modification.toInt())
        p.putInt(1000)                        // timescale
        p.putInt(0)                           // duration
        return box("mvhd", p.array())
    }

    /** mvhd v1：payload 112 字节，两个时间字段各 8 字节 */
    private fun mvhdV1(creation: Long, modification: Long): ByteArray {
        val p = ByteBuffer.allocate(112).order(ByteOrder.BIG_ENDIAN)
        p.put(1)
        p.put(byteArrayOf(0, 0, 0))
        p.putLong(creation)
        p.putLong(modification)
        p.putInt(1000)
        p.putLong(0)
        return box("mvhd", p.array())
    }

    private fun ftyp(): ByteArray {
        val p = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
        p.put("isom".toByteArray(StandardCharsets.US_ASCII))
        p.putInt(0x200)
        p.put("isommp41".toByteArray(StandardCharsets.US_ASCII))
        return box("ftyp", p.array())
    }

    private fun tempFile(bytes: ByteArray): File {
        val f = Files.createTempFile("mp4time", ".mp4").toFile()
        f.writeBytes(bytes)
        f.deleteOnExit()
        return f
    }

    /** @param mdatSize >0 时把 moov 放到 mdat 之后（相机边录边写、索引最后补的真实布局） */
    private fun mp4(mvhd: ByteArray, mdatSize: Int = 0): File {
        val bytes = if (mdatSize > 0) {
            ftyp() + box("mdat", ByteArray(mdatSize)) + box("moov", mvhd)
        } else {
            ftyp() + box("moov", mvhd)
        }
        return tempFile(bytes)
    }

    /** 直接按字节验证两个字段都写了（而不是只有 creation 被改） */
    private fun rawTimes(f: File): Pair<Long, Long> {
        val b = f.readBytes()
        val idx = String(b, StandardCharsets.ISO_8859_1).indexOf("mvhd")
        assertTrue("文件里应该能找到 mvhd", idx > 0)
        val buf = ByteBuffer.wrap(b).order(ByteOrder.BIG_ENDIAN)
        buf.position(idx + 4)                       // "mvhd" 之后是 payload
        val version = buf.get().toInt()
        buf.get(ByteArray(3))                       // flags
        return if (version == 1) {
            buf.getLong() to buf.getLong()
        } else {
            (buf.getInt().toLong() and 0xFFFFFFFFL) to (buf.getInt().toLong() and 0xFFFFFFFFL)
        }
    }

    // ---------------------------------------------------------------- 读

    @Test
    fun reads_v0_creation_time() {
        val sec = Mp4Time.toMp4Seconds(FIXED)
        val f = mp4(mvhdV0(sec, sec))
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun reads_v1_creation_time() {
        val sec = Mp4Time.toMp4Seconds(FIXED)
        val f = mp4(mvhdV1(sec, sec))
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun zero_creation_time_means_unknown() {
        val f = mp4(mvhdV0(0, 0))
        assertNull(Mp4Time.read(f.absolutePath))
    }

    @Test
    fun finds_moov_when_it_sits_after_mdat() {
        val sec = Mp4Time.toMp4Seconds(FIXED)
        val f = mp4(mvhdV0(sec, sec), mdatSize = 5000)
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun reads_box_with_64bit_size() {
        val sec = Mp4Time.toMp4Seconds(FIXED)
        val f = tempFile(ftyp() + box64("moov", mvhdV0(sec, sec)))
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun not_a_mp4_returns_null_instead_of_crashing() {
        val f = tempFile("this is definitely not a video".toByteArray())
        assertNull(Mp4Time.read(f.absolutePath))
    }

    @Test
    fun empty_file_returns_null() {
        val f = tempFile(ByteArray(0))
        assertNull(Mp4Time.read(f.absolutePath))
    }

    // ---------------------------------------------------------------- 写

    @Test
    fun write_then_read_round_trip_v0() {
        val f = mp4(mvhdV0(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)))
        assertEquals(OTHER, Mp4Time.read(f.absolutePath))

        assertTrue(Mp4Time.write(f.absolutePath, FIXED).isSuccess)
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun write_then_read_round_trip_v1() {
        val f = mp4(mvhdV1(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)))
        assertTrue(Mp4Time.write(f.absolutePath, FIXED).isSuccess)
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun write_sets_both_creation_and_modification() {
        val f = mp4(mvhdV0(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)))
        Mp4Time.write(f.absolutePath, FIXED).getOrThrow()

        val (creation, modification) = rawTimes(f)
        val want = Mp4Time.toMp4Seconds(FIXED)
        assertEquals(want, creation)
        // 两个字段不一致没有意义，必须一起写
        assertEquals(want, modification)
    }

    @Test
    fun write_never_changes_file_size() {
        val f = mp4(mvhdV0(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)), mdatSize = 4096)
        val before = f.length()
        Mp4Time.write(f.absolutePath, FIXED).getOrThrow()
        assertEquals("原地覆盖，mdat 一个字节都不该动", before, f.length())
    }

    @Test
    fun write_keeps_moov_after_mdat_readable() {
        val f = mp4(mvhdV0(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)), mdatSize = 3000)
        assertTrue(Mp4Time.write(f.absolutePath, FIXED).isSuccess)
        assertEquals(FIXED, Mp4Time.read(f.absolutePath))
    }

    @Test
    fun write_fails_loudly_when_there_is_no_moov() {
        val f = tempFile(ftyp() + box("mdat", ByteArray(64)))
        val r = Mp4Time.write(f.absolutePath, FIXED)
        assertTrue("没有 moov 必须报错，不能假装成功", r.isFailure)
        assertNotNull(r.exceptionOrNull())
    }

    /** v0 的时间字段是 32 位无符号，2040 年以后存不下，宁可报错也不写垃圾 */
    @Test
    fun v0_refuses_time_beyond_2040() {
        val f = mp4(mvhdV0(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)))
        val r = Mp4Time.write(f.absolutePath, LocalDateTime.of(2050, 1, 1, 0, 0, 0))
        assertTrue(r.isFailure)
    }

    @Test
    fun v1_accepts_time_beyond_2040() {
        val f = mp4(mvhdV1(Mp4Time.toMp4Seconds(OTHER), Mp4Time.toMp4Seconds(OTHER)))
        val far = LocalDateTime.of(2050, 1, 1, 0, 0, 0)
        assertTrue(Mp4Time.write(f.absolutePath, far).isSuccess)
        assertEquals(far, Mp4Time.read(f.absolutePath))
    }

    // ---------------------------------------------------------------- 换算

    @Test
    fun unix_epoch_maps_to_the_mac_epoch_delta() {
        // 1970-01-01 00:00:00 UTC 那一瞬间，换成 1904 基准正好是 delta 秒
        val unixEpochLocal = LocalDateTime.ofInstant(java.time.Instant.EPOCH, java.time.ZoneId.systemDefault())
        assertEquals(Mp4Time.MAC_EPOCH_DELTA, Mp4Time.toMp4Seconds(unixEpochLocal))
    }

    @Test
    fun conversion_is_reversible() {
        listOf(
            LocalDateTime.of(1998, 1, 1, 0, 0, 0),
            LocalDateTime.of(2016, 2, 29, 23, 59, 59),
            LocalDateTime.of(2026, 11, 21, 4, 46, 0)
        ).forEach { t ->
            assertEquals(t, Mp4Time.fromMp4Seconds(Mp4Time.toMp4Seconds(t)))
        }
    }
}
