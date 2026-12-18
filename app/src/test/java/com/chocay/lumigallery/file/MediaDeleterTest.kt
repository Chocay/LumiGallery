package com.chocay.lumigallery.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 删除时「哪些能进回收站、哪些只能直接删」的划分逻辑。
 * 用 String 代替 Uri 跑在 JVM 上，避免依赖 Android 类。
 */
class MediaDeleterTest {

    private fun paths(vararg p: String) = p.toList()

    @Test
    fun all_in_library_goes_to_recycle_bin() {
        val found = mapOf("/a.jpg" to "uri-a", "/b.jpg" to "uri-b")
        val s = MediaDeleter.partition(paths("/a.jpg", "/b.jpg"), found)

        assertEquals(2, s.inLibrary.size)
        assertTrue(s.notInLibrary.isEmpty())
        assertFalse(s.isEmpty)
    }

    @Test
    fun all_missing_falls_back_to_hard_delete() {
        val s = MediaDeleter.partition(paths("/a.jpg", "/b.jpg"), emptyMap<String, String>())

        assertTrue(s.inLibrary.isEmpty())
        assertEquals(2, s.notInLibrary.size)
        assertFalse(s.isEmpty)
    }

    @Test
    fun mixed_split_keeps_order() {
        val found = mapOf("/b.jpg" to "uri-b", "/d.jpg" to "uri-d")
        val s = MediaDeleter.partition(paths("/a.jpg", "/b.jpg", "/c.jpg", "/d.jpg"), found)

        assertEquals(listOf("/b.jpg", "/d.jpg"), s.inLibrary.keys.toList())
        assertEquals(listOf("/a.jpg", "/c.jpg"), s.notInLibrary)
    }

    @Test
    fun empty_input_is_empty_split() {
        val s = MediaDeleter.partition(emptyList<String>(), emptyMap<String, String>())
        assertTrue(s.isEmpty)
    }

    @Test
    fun lookalike_paths_are_not_confused() {
        // 前缀相同的路径不能被当成同一张
        val found = mapOf("/dcim/IMG_1.jpg" to "uri-1")
        val s = MediaDeleter.partition(paths("/dcim/IMG_10.jpg", "/dcim/IMG_1.jpg"), found)

        assertEquals(listOf("/dcim/IMG_1.jpg"), s.inLibrary.keys.toList())
        assertEquals(listOf("/dcim/IMG_10.jpg"), s.notInLibrary)
    }

    @Test
    fun uris_are_taken_in_input_order() {
        // createTrashRequest 一批提交，顺序不影响结果，但保持输入顺序更好调试
        val found = mapOf("/z.jpg" to "uri-z", "/a.jpg" to "uri-a")
        val s = MediaDeleter.partition(paths("/z.jpg", "/a.jpg"), found)

        assertEquals(listOf("uri-z", "uri-a"), s.inLibrary.values.toList())
    }
}
