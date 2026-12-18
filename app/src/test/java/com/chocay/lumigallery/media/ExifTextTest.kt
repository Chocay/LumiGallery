package com.chocay.lumigallery.media

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * EXIF 文本标签的「原始字节重解码」。
 *
 * 起因：部分机型把 UTF-8 / GBK 字节写进 Make、Model 这类规范上是 ASCII 的标签，
 * ExifInterface 按 ASCII 解出来就是一串 '?'，界面上看着像"设备名是问号"。
 */
class ExifTextTest {

    @Test
    fun utf8_bytes_are_recovered() {
        val raw = "华为 Mate 60 Pro".toByteArray(Charsets.UTF_8)
        assertEquals("华为 Mate 60 Pro", decodeExifText(raw))
    }

    @Test
    fun gbk_bytes_are_recovered() {
        val raw = "小米手机".toByteArray(Charset.forName("GB18030"))
        assertEquals("小米手机", decodeExifText(raw))
    }

    @Test
    fun trailing_nul_and_space_padding_is_stripped() {
        val raw = "Xiaomi 14".toByteArray(Charsets.UTF_8) + byteArrayOf(0, 0, 0, ' '.code.toByte())
        assertEquals("Xiaomi 14", decodeExifText(raw))
    }

    @Test
    fun plain_ascii_survives() {
        assertEquals("Xiaomi", decodeExifText("Xiaomi".toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun empty_or_blank_yields_null() {
        assertNull(decodeExifText(null))
        assertNull(decodeExifText(ByteArray(0)))
        assertNull(decodeExifText(byteArrayOf(0, 0, 0)))
        assertNull(decodeExifText("   ".toByteArray(Charsets.UTF_8)))
    }
}
