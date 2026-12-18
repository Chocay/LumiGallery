package com.alpher.lumigallery.file

import com.alpher.lumigallery.media.PhotoScanner
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「删掉的照片重开 app 又回来」这个 bug 的防线。
 *
 * 根因：Android 的删除不是真删，扩展名原样留着，扫描器只看扩展名就会当成正常照片。
 * 而且各家 ROM 写法不同：
 *  - AOSP：原地改名成 `.trashed-<过期时间戳>-<原文件名>`；
 *  - 小米等：移到 `DCIM/.globalTrash`，只在文件名前加一个点（`read.txt` → `.read.txt`）。
 * 两者都以点开头，所以最终判据是 [MediaExt.isHiddenName]，不是匹配某个前缀。
 */
class TrashFilterTest {

    // ---------------------------------------------------------- 名字判断

    @Test
    fun trashed_name_is_recognized() {
        // 系统实际写出来的样子
        val real = ".trashed-1795000000-IMG_20240101_120000.jpg"
        assertTrue(MediaExt.isTrashedName(real))
        // 只看扩展名的话它是「合法照片」——这正是当初漏掉的原因
        assertTrue(MediaExt.isMedia(real.substringAfterLast('.').lowercase()))
    }

    @Test
    fun 小米式回收站文件名也认作隐藏() {
        // 移到 DCIM/.globalTrash 之后，系统只在名字前加一个点
        assertTrue(MediaExt.isHiddenName(".read.txt"))
        assertTrue(MediaExt.isHiddenName(".IMG_0001.jpg"))
        assertTrue(MediaExt.isHiddenName(MediaExt.GLOBAL_TRASH_DIR))
        // isTrashedName 只描述 AOSP 那套写法，别把普通点文件也说成「回收站」
        assertFalse(MediaExt.isTrashedName(".read.txt"))
    }

    @Test
    fun ordinary_name_is_not_trashed() {
        listOf("IMG_20240101_120000.jpg", "trashed-1-a.jpg", "a.trashed.jpg", "my.trashed.bak.jpg")
            .forEach { assertFalse(it, MediaExt.isTrashedName(it)) }
    }

    @Test
    fun dot_files_are_hidden() {
        assertTrue(MediaExt.isHiddenName(".trashed-1-a.jpg"))
        assertTrue(MediaExt.isHiddenName(".nomedia"))
        assertFalse(MediaExt.isHiddenName("IMG_1.jpg"))
    }

    // ---------------------------------------------------------- 目录列举

    @Test
    fun listMedia_drops_trashed_and_hidden_files() {
        val dir = Files.createTempDirectory("ptf-trash").toFile()
        try {
            // 正常的
            File(dir, "IMG_0001.jpg").writeText("x")
            File(dir, "clip.MP4").writeText("x")
            // 回收站里的：扩展名完全正常
            File(dir, ".trashed-1795000000-IMG_0002.jpg").writeText("x")
            File(dir, ".trashed-1795000000-clip.mp4").writeText("x")
            // 小米式回收站：移到别处之后只剩一个点前缀
            File(dir, ".IMG_0003.jpg").writeText("x")
            File(dir, ".read.txt").writeText("x")
            // 隐藏文件、非媒体
            File(dir, ".nomedia").writeText("")
            File(dir, "notes.txt").writeText("")

            val names = PhotoScanner.listMedia(dir).map { it.first.name }.sorted()

            assertEquals(listOf("IMG_0001.jpg", "clip.MP4"), names)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun 回收站目录整目录跳过() {
        // scanAlbums 会走 android.util.Log，本地 JVM 跑不了，所以直接测目录判定这条纯规则
        assertEquals(".TRASH", TrashBin.DIR_NAME)
        assertTrue(PhotoScanner.shouldSkipDir(TrashBin.DIR_NAME))
        assertTrue(PhotoScanner.shouldSkipDir(TrashBin.LEGACY_DIR_NAME))
        assertTrue(PhotoScanner.shouldSkipDir(MediaExt.GLOBAL_TRASH_DIR))
        assertTrue(PhotoScanner.shouldSkipDir(".hidden"))
        assertFalse(PhotoScanner.shouldSkipDir("Camera"))
        assertFalse(PhotoScanner.shouldSkipDir("DCIM"))
        assertTrue(PhotoScanner.shouldSkipDir("thumbnails"))
    }
}
