package com.chocay.lumigallery.file

import com.chocay.lumigallery.ui.screens.buildTrashAlbumGroups
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 回收站的文件名、分相册 `.TRASH` 目录与空目录清理规则。
 */
class TrashBinTest {

    @Test
    fun 进回收站带时间戳前缀且能无损还原原名() {
        val trashName = TrashBin.trashNameOf("IMG_0001.jpg", 1733640000123L)
        assertEquals(".pt_1733640000123_IMG_0001.jpg", trashName)

        val parsed = TrashBin.parseTrashName(trashName)
        assertEquals("IMG_0001.jpg", parsed.originalName)
        assertEquals(1733640000123L, parsed.trashedAt)
        assertEquals("IMG_0001.jpg", TrashBin.originalNameOf(trashName))

        val digitStart = TrashBin.trashNameOf("2026_01_01_001.jpg", 1733640000999L)
        val parsedDigit = TrashBin.parseTrashName(digitStart)
        assertEquals("2026_01_01_001.jpg", parsedDigit.originalName)
        assertEquals(1733640000999L, parsedDigit.trashedAt)
    }

    @Test
    fun 兼容旧版点前缀文件名解析() {
        val parsed = TrashBin.parseTrashName(".IMG_0001.jpg")
        assertEquals("IMG_0001.jpg", parsed.originalName)
        assertNull(parsed.trashedAt)
        assertEquals("read.txt", TrashBin.originalNameOf(".read.txt"))
    }

    @Test
    fun 不撞名时用时间戳前缀且同毫秒撞名自动递增时间戳() {
        val ts = 1733640000000L
        assertEquals(
            ".pt_1733640000000_IMG_0001.jpg",
            TrashBin.uniqueTrashName(emptySet(), "IMG_0001.jpg", ts)
        )
        assertEquals(
            ".pt_1733640000001_IMG_0001.jpg",
            TrashBin.uniqueTrashName(setOf(".pt_1733640000000_IMG_0001.jpg"), "IMG_0001.jpg", ts)
        )
        assertEquals(
            ".pt_1733640000002_IMG_0001.jpg",
            TrashBin.uniqueTrashName(
                setOf(
                    ".pt_1733640000000_IMG_0001.jpg",
                    ".pt_1733640000001_IMG_0001.jpg"
                ),
                "IMG_0001.jpg",
                ts
            )
        )
    }

    @Test
    fun 恢复时不覆盖原位置已有文件() {
        assertEquals(
            "IMG_0001.jpg",
            TrashBin.uniqueTargetName(emptySet(), "IMG_0001.jpg")
        )
        assertEquals(
            "IMG_0001(1).jpg",
            TrashBin.uniqueTargetName(setOf("IMG_0001.jpg"), "IMG_0001.jpg")
        )
    }

    @Test
    fun 移入各相册TRASH并在恢复或清空后自动删除空TRASH目录() {
        val root = Files.createTempDirectory("ptf-trash-test").toFile()
        val albumCamera = File(root, "Camera").apply { mkdirs() }
        val albumTravel = File(root, "Travel").apply { mkdirs() }
        val prevOverride = TrashBin.dirOverride
        val prevSys = TrashBin.includeSystemPublicDirs
        TrashBin.dirOverride = File(root, TrashBin.LEGACY_DIR_NAME)
        TrashBin.includeSystemPublicDirs = false
        try {
            val f1 = File(albumCamera, "a.jpg").apply { writeText("img1") }
            val f2 = File(albumTravel, "b.jpg").apply { writeText("img22") }
            val moveTicks = ArrayList<Pair<Int, Int>>()
            val moveRes = TrashBin.moveToTrash(null, listOf(f1.absolutePath, f2.absolutePath)) { done, total ->
                moveTicks.add(done to total)
            }
            assertEquals(2, moveRes.ok)
            assertTrue(moveRes.failed.isEmpty())
            assertFalse(f1.exists())
            assertFalse(f2.exists())
            assertEquals(listOf(1 to 2, 2 to 2), moveTicks)

            val cameraTrash = TrashBin.trashDirForAlbum(albumCamera)
            val travelTrash = TrashBin.trashDirForAlbum(albumTravel)
            assertTrue(cameraTrash.isDirectory)
            assertTrue(travelTrash.isDirectory)
            assertTrue(File(cameraTrash, ".nomedia").isFile)
            assertFalse(File(cameraTrash, ".index.json").exists())

            val listed = TrashBin.list(albumDirs = listOf(albumCamera.absolutePath, albumTravel.absolutePath))
            assertEquals(2, listed.size)
            val camEntry = listed.first { it.name == "a.jpg" }
            val trvEntry = listed.first { it.name == "b.jpg" }
            assertEquals(f1.absolutePath, camEntry.originalPath)
            assertEquals(albumCamera.absolutePath, camEntry.albumDir)
            assertEquals("Camera", camEntry.albumName)
            assertEquals(4L, camEntry.sizeBytes)
            assertEquals(f2.absolutePath, trvEntry.originalPath)
            assertEquals("Travel", trvEntry.albumName)

            val restoreTicks = ArrayList<Pair<Int, Int>>()
            val restoreRes = TrashBin.restore(null, listOf(camEntry)) { done, total ->
                restoreTicks.add(done to total)
            }
            assertEquals(1, restoreRes.ok)
            assertTrue(f1.isFile)
            assertFalse(cameraTrash.exists())
            assertTrue(travelTrash.exists())
            assertEquals(listOf(1 to 1), restoreTicks)

            val purgeRes = TrashBin.purge(listOf(trvEntry))
            assertEquals(1, purgeRes.ok)
            assertFalse(travelTrash.exists())

            val permTicks = ArrayList<Pair<Int, Int>>()
            val permRes = TrashBin.deletePermanently(null, listOf(f1.absolutePath)) { done, total ->
                permTicks.add(done to total)
            }
            assertEquals(1, permRes.ok)
            assertTrue(permRes.failed.isEmpty())
            assertFalse(f1.exists())
            assertEquals(listOf(1 to 1), permTicks)
        } finally {
            TrashBin.dirOverride = prevOverride
            TrashBin.includeSystemPublicDirs = prevSys
            root.deleteRecursively()
        }
    }

    @Test
    fun 兼容旧版photoTimeTrash读取与清空后删除空目录() {
        val root = Files.createTempDirectory("ptf-legacy-trash").toFile()
        val legacyDir = File(root, TrashBin.LEGACY_DIR_NAME).apply { mkdirs() }
        val prevOverride = TrashBin.dirOverride
        val prevSys = TrashBin.includeSystemPublicDirs
        TrashBin.dirOverride = legacyDir
        TrashBin.includeSystemPublicDirs = false
        try {
            val f = File(legacyDir, ".old.jpg").apply { writeText("oldimg") }
            val listed = TrashBin.list()
            assertEquals(1, listed.size)
            assertEquals("old.jpg", listed[0].name)

            val res = TrashBin.purge(listed)
            assertEquals(1, res.ok)
            assertFalse(f.exists())
            assertFalse(legacyDir.exists())
        } finally {
            TrashBin.dirOverride = prevOverride
            TrashBin.includeSystemPublicDirs = prevSys
            root.deleteRecursively()
        }
    }

    @Test
    fun 按相册分组展示时每组及组间均按最新删除倒序() {
        val camOld = TrashBin.Entry(File("/DCIM/Camera/.TRASH/.pt_100_a.jpg"), "a.jpg", "/DCIM/Camera/a.jpg", 10L, 100L, false)
        val camNew = TrashBin.Entry(File("/DCIM/Camera/.TRASH/.pt_300_b.jpg"), "b.jpg", "/DCIM/Camera/b.jpg", 10L, 300L, false)
        val trvMid = TrashBin.Entry(File("/DCIM/Travel/.TRASH/.pt_200_c.jpg"), "c.jpg", "/DCIM/Travel/c.jpg", 10L, 200L, false)

        val groups = buildTrashAlbumGroups(listOf(camOld, trvMid, camNew))
        assertEquals(2, groups.size)
        assertEquals("Camera", groups[0].albumName)
        assertEquals(listOf("b.jpg", "a.jpg"), groups[0].entries.map { it.name })
        assertEquals("Travel", groups[1].albumName)
        assertEquals(listOf("c.jpg"), groups[1].entries.map { it.name })
    }
}
