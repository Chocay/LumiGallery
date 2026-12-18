package com.alpher.lumigallery.media

import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.TimeSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 相册通知系统媒体库刷新规划单测：验证现存文件并集收集与已失效幽灵路径过滤。
 */
class MediaRefreshPlanTest {

    private fun photo(path: String): PhotoItem = PhotoItem(
        file = File(path),
        exifTime = null,
        mediaModify = null,
        hasGps = false,
        guessTime = null,
        guessSource = TimeSource.NONE,
        guessNote = null,
        writable = true
    )

    @Test
    fun `collectAlbumRefreshTargets deduplicates existing files and isolates stale rows in target album`() {
        val albumDir = File("album").absolutePath
        val otherDir = File("other").absolutePath

        val p1 = File(albumDir, "IMG_001.jpg").absolutePath
        val p2 = File(albumDir, "IMG_002.jpg").absolutePath
        val externalNew = File(albumDir, "IMG_NEW.mp4").absolutePath
        val staleInAlbum = File(albumDir, "OLD_RENAMED.jpg").absolutePath
        val staleOtherAlbum = File(otherDir, "OTHER.jpg").absolutePath

        val existingSet = setOf(p1, p2, externalNew)

        val plan = MediaRefresh.collectAlbumRefreshTargets(
            diskMediaFiles = listOf(File(p1), File(externalNew)),
            items = listOf(photo(p1), photo(p2), photo(staleInAlbum)),
            mediaStorePaths = listOf(p1, staleInAlbum, staleOtherAlbum),
            albumDirPath = albumDir,
            fileExists = { it in existingSet }
        )

        assertEquals(listOf(p1, externalNew, p2), plan.existingPaths)
        assertEquals(listOf(staleInAlbum), plan.stalePaths)
        assertEquals(4, plan.totalCount)
    }

    @Test
    fun `computeForceScanMtime bumps valid timestamps by 2 seconds to bypass ModernMediaScanner skip`() {
        assertEquals(1_700_002_000L, MediaRefresh.computeForceScanMtime(1_700_000_000L))
        assertEquals(null, MediaRefresh.computeForceScanMtime(0L))
        assertEquals(null, MediaRefresh.computeForceScanMtime(-1L))
    }
}
