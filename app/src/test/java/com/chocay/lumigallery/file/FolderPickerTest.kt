package com.chocay.lumigallery.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 系统文件管理器（SAF）返回的 tree URI → 文件路径。
 *
 * 这里只认「能直接映射到文件系统」的几种 document id，认不出来就返回 null
 * 让上层提示用户换一个位置，绝不瞎拼一个不存在的路径。
 */
class FolderPickerTest {

    private val base = "/storage/emulated/0"
    private val prefix = "content://com.android.externalstorage.documents/tree/"

    @Test
    fun 内部存储的相对目录() {
        assertEquals(
            "$base/DCIM/Camera",
            FolderPicker.pathFromTreeUri("${prefix}primary%3ADCIM%2FCamera", base)
        )
    }

    @Test
    fun 内部存储根目录() {
        assertEquals(base, FolderPicker.pathFromTreeUri("${prefix}primary%3A", base))
    }

    @Test
    fun URI后面挂着document后缀也能解析() {
        assertEquals(
            "$base/Pictures",
            FolderPicker.pathFromTreeUri(
                "${prefix}primary%3APictures/document/primary%3APictures", base
            )
        )
    }

    @Test
    fun 外置SD卡按卷UUID映射到storage目录() {
        assertEquals(
            "/storage/0123-4567/DCIM",
            FolderPicker.pathFromTreeUri("${prefix}0123-4567%3ADCIM", base)
        )
    }

    @Test
    fun raw卷直接就是完整路径() {
        assertEquals(
            "/storage/emulated/0/DCIM",
            FolderPicker.pathFromTreeUri("${prefix}raw%3A%2Fstorage%2Femulated%2F0%2FDCIM", base)
        )
    }

    @Test
    fun 中文目录按UTF8还原不会乱码() {
        // %E7%85%A7%E7%89%87 = 照片
        assertEquals(
            "$base/照片",
            FolderPicker.pathFromTreeUri("${prefix}primary%3A%E7%85%A7%E7%89%87", base)
        )
    }

    @Test
    fun 路径里的加号不会被当成空格() {
        assertEquals(
            "$base/a+b",
            FolderPicker.pathFromTreeUri("${prefix}primary%3Aa%2Bb", base)
        )
    }

    @Test
    fun 认不出来的输入一律返回null() {
        assertNull(FolderPicker.pathFromTreeUri("", base))
        assertNull(FolderPicker.pathFromTreeUri("not a uri", base))
        assertNull(FolderPicker.pathFromTreeUri("${prefix}primary", base))   // 没有冒号
        assertNull(FolderPicker.pathFromTreeUri("${prefix}%3Aabc", base))    // 卷名为空
        assertNull(FolderPicker.pathFromTreeUri("${prefix}raw%3A", base))    // raw 但没给路径
    }
}
