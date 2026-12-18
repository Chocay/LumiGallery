package com.chocay.lumigallery.model

import com.chocay.lumigallery.file.AlbumStore
import com.chocay.lumigallery.media.PhotoScanner
import com.chocay.lumigallery.ui.screens.moveAlbumListItem
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 相册划分 + 排序。都不碰 Android API，可以直接在 JVM 上跑。
 */
class AlbumTest {

    private val root = File("/storage/emulated/0/DCIM")

    private fun album(rel: String, count: Int = 3, newest: Long = 0L) =
        AlbumEntry(
            folder = File(root, rel),
            root = root,
            photoCount = count,
            coverPath = null,
            newestMtime = newest
        )

    @Test
    fun nested_folder_keeps_relative_path() {
        val a = album("WeChat")
        assertEquals("WeChat", a.name)
        assertEquals("WeChat", a.subPath)
    }

    @Test
    fun sub_path_disambiguates_same_folder_name() {
        // Pictures/WeChat 和 DCIM/WeChat 显示名都是 WeChat，靠 subPath 区分
        val dcimRoot = File("/storage/emulated/0")
        val picturesWeChat = AlbumEntry(
            folder = File("/storage/emulated/0/Pictures/WeChat"),
            root = dcimRoot,
            photoCount = 1,
            coverPath = null,
            newestMtime = 0L
        )
        assertEquals("WeChat", picturesWeChat.name)
        assertEquals("Pictures/WeChat", picturesWeChat.subPath)
    }

    @Test
    fun album_equal_to_root_uses_folder_name() {
        val a = AlbumEntry(root, root, 5, null, 0L)
        assertEquals("DCIM", a.name)
        assertEquals("DCIM", a.subPath)
    }

    @Test
    fun all_album_is_virtual() {
        val a = AlbumEntry.all(root, 12000)
        assertEquals("全部照片", a.name)
        assertEquals("@all", a.key)
        assertEquals(12000, a.photoCount)
    }

    @Test
    fun different_folders_have_different_keys() {
        val a = album("Camera")
        val b = album("Screenshots")
        assertEquals(a.path, a.key)
        assertNotEquals(a.key, b.key)
    }

    // ---------------------------------------------------------- 排序

    private fun item(name: String, time: LocalDateTime?) = PhotoItem(
        file = File(root, name),
        exifTime = time,
        mediaModify = null,
        hasGps = false,
        guessTime = time,
        guessSource = TimeSource.EXIF,
        guessNote = null,
        writable = true
    )

    @Test
    fun sort_newest_first() {
        val list = listOf(
            item("a.jpg", LocalDateTime.of(2019, 1, 1, 0, 0)),
            item("b.jpg", LocalDateTime.of(2024, 6, 1, 0, 0)),
            item("c.jpg", null)
        )
        val sorted = PhotoScanner.sortByTime(list, newestFirst = true)
        assertEquals(listOf("b.jpg", "a.jpg", "c.jpg"), sorted.map { it.name })
    }

    @Test
    fun sort_oldest_first_puts_unknown_last() {
        val list = listOf(
            item("a.jpg", LocalDateTime.of(2019, 1, 1, 0, 0)),
            item("b.jpg", LocalDateTime.of(2024, 6, 1, 0, 0)),
            item("c.jpg", null)
        )
        val sorted = PhotoScanner.sortByTime(list, newestFirst = false)
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), sorted.map { it.name })
    }

    @Test
    fun sort_is_stable_by_name_on_same_time() {
        val t = LocalDateTime.of(2020, 5, 5, 12, 0)
        val sorted = PhotoScanner.sortByTime(listOf(item("b.jpg", t), item("a.jpg", t)), newestFirst = true)
        assertEquals(listOf("a.jpg", "b.jpg"), sorted.map { it.name })
    }

    @Test
    fun display_time_falls_back_to_modify() {
        val noExif = PhotoItem(
            file = File(root, "x.jpg"),
            exifTime = null,
            mediaModify = LocalDateTime.of(2021, 3, 3, 3, 3),
            hasGps = false,
            guessTime = null,
            guessSource = TimeSource.NONE,
            guessNote = null,
            writable = true
        )
        assertEquals(LocalDateTime.of(2021, 3, 3, 3, 3), noExif.displayTime)
        assertNull(noExif.exifTime)
        assertEquals("2021-03", noExif.monthKey)
    }

    // ---------------------------------------------------------- 从缓存派生相册摘要（启动铺界面用）

    @Test
    fun from_cache_groups_by_dir_and_picks_newest_cover() {
        // 用临时真实目录，避免 /storage/... 在 Windows JVM 上的绝对路径差异
        val base = kotlin.io.path.createTempDirectory("ptf-album-cache").toFile()
        val camera = File(base, "Camera").apply { mkdirs() }
        val chat = File(base, "WeChat").apply { mkdirs() }
        val newest = File(camera, "b.jpg")
        val entries = listOf(
            File(camera, "a.jpg").path to 100L,
            newest.path to 300L,   // 最新 → 封面
            File(chat, "c.jpg").path to 200L
        )
        val albums = AlbumEntry.fromCache(entries, base)
        assertEquals(2, albums.size)
        val cameraAlbum = albums.first { it.name == "Camera" }
        assertEquals(2, cameraAlbum.photoCount)
        assertEquals(newest.path, cameraAlbum.coverPath)
        assertEquals(300L, cameraAlbum.newestMtime)
        assertEquals(1, albums.first { it.name == "WeChat" }.photoCount)
    }

    @Test
    fun from_cache_sorts_by_newest_first() {
        val base = kotlin.io.path.createTempDirectory("ptf-album-sort").toFile()
        val a = File(base, "A").apply { mkdirs() }
        val b = File(base, "B").apply { mkdirs() }
        val albums = AlbumEntry.fromCache(
            listOf(File(a, "1.jpg").path to 100L, File(b, "2.jpg").path to 500L),
            base
        )
        assertEquals("B", albums.first().name)   // mtime 大的排前面
    }

    @Test
    fun from_cache_ignores_entries_without_parent() {
        // 根路径下的裸文件名（没有父目录）不该让派生崩掉
        val albums = AlbumEntry.fromCache(listOf("lonely.jpg" to 1L), root)
        assertEquals(0, albums.size)
    }

    @Test
    fun filter_visible_home_albums_excludes_hidden_folders_and_keeps_all_entry() {
        val cam = album("Camera", count = 10)
        val scr = album("Screenshots", count = 5)
        val all = AlbumEntry.all(root, 10)
        val visible = AlbumStore.filterVisibleHomeAlbums(
            albums = listOf(cam, scr, all),
            hiddenPaths = setOf(scr.path)
        )
        assertEquals(listOf(cam, all), visible)
    }

    @Test
    fun apply_album_order_respects_saved_keys_and_appends_new_albums() {
        val cam = album("Camera", count = 10)
        val scr = album("Screenshots", count = 5)
        val wx = album("WeChat", count = 8)
        val all = AlbumEntry.all(root, 23)
        val reordered = AlbumStore.applyAlbumOrder(
            albums = listOf(cam, scr, wx, all),
            savedOrder = listOf(wx.key, all.key, cam.key)
        )
        assertEquals(listOf(wx, all, cam, scr), reordered)
        assertEquals(listOf("b", "c", "a"), moveAlbumListItem(listOf("a", "b", "c"), 0, 2))
    }

    @Test
    fun should_save_as_for_is_isolated_per_album() {
        val cam = album("Camera")
        val scr = album("Screenshots")
        val enabled = setOf(cam.path)
        assertEquals(true, AlbumStore.shouldSaveAsFor(cam.path, cam.key, enabled))
        assertEquals(false, AlbumStore.shouldSaveAsFor(scr.path, scr.key, enabled))
        // 处于「全部照片」视图时，仅对已开启另保存的目录生效
        val all = AlbumEntry.all(root, 1)
        assertEquals(true, AlbumStore.shouldSaveAsFor(cam.path, all.key, enabled))
        assertEquals(false, AlbumStore.shouldSaveAsFor(scr.path, all.key, enabled))
    }
}
