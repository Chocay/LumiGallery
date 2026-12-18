package com.alpher.lumigallery.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 文件名关键词过滤。
 *
 * 语义刻意保持最朴素：多个关键词 **全部命中**（AND）、忽略大小写、匹配完整文件名。
 * 不做通配符和正则 —— 相册里找东西不该需要记语法。
 */
class KeywordTest {

    @Test
    fun blank_input_matches_everything() {
        assertTrue(Keyword.matches("IMG_20240305.jpg", ""))
        assertTrue(Keyword.matches("IMG_20240305.jpg", "   "))
        assertTrue(Keyword.matches("", emptyList()))
    }

    @Test
    fun parse_splits_on_spaces_commas_and_enumeration_commas() {
        assertEquals(listOf("IMG", "2019"), Keyword.parse("IMG 2019"))
        assertEquals(listOf("a", "b", "c"), Keyword.parse(" a, b ，c "))
        assertEquals(listOf("视频", "截屏"), Keyword.parse("视频、截屏"))
        // 连续分隔符不产生空关键词（否则会匹配到所有名字）
        assertEquals(listOf("a", "b"), Keyword.parse("a    b"))
        assertTrue(Keyword.parse("   ").isEmpty())
    }

    @Test
    fun single_keyword_is_a_case_insensitive_substring() {
        assertTrue(Keyword.matches("IMG_20240305.jpg", "img"))
        assertTrue(Keyword.matches("IMG_20240305.jpg", "202403"))
        assertTrue(Keyword.matches("VID_20240305.mp4", "MP4"))
        assertFalse(Keyword.matches("VID_20240305.mp4", "jpg"))
    }

    @Test
    fun multiple_keywords_must_all_hit() {
        val name = "微信图片_20240305_090708.jpg"
        assertTrue(Keyword.matches(name, "微信 20240305"))
        // 只要有一个没命中就整条不算
        assertFalse(Keyword.matches(name, "微信 2025"))
        assertFalse(Keyword.matches(name, "QQ 微信"))
    }

    @Test
    fun chinese_keywords_work() {
        assertTrue(Keyword.matches("屏幕录制 2025-01-09 155021.mp4", "屏幕录制"))
        assertTrue(Keyword.matches("屏幕录制 2025-01-09 155021.mp4", "录制 2025"))
        assertFalse(Keyword.matches("屏幕录制 2025-01-09 155021.mp4", "拍照"))
    }

    @Test
    fun searching_an_extension_works_like_a_type_filter() {
        // 匹配的是完整文件名，所以搜 mp4 等于只看视频 —— 这是顺手能用的能力
        assertTrue(Keyword.matches("VID_0001.mp4", "mp4"))
        assertFalse(Keyword.matches("IMG_0001.jpg", "mp4"))
    }

    @Test
    fun keys_are_matched_against_the_whole_name_not_the_stem() {
        assertTrue(Keyword.matches("IMG_0001.jpg", "0001.jpg"))
        assertTrue(Keyword.matches("IMG_0001.jpg", ".jpg"))
    }
}
