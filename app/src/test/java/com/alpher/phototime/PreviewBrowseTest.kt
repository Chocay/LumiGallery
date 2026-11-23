package com.alpher.phototime

import com.alpher.phototime.ui.PreviewSection
import com.alpher.phototime.ui.browsingItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

/**
 * 从「逐条预览」的某一组点开照片，详情页该浏览哪一批。
 *
 * 这条链上出过一次真实的错：从「会写入」点进去，左右滑却是整个相册 ——
 * 画面里照样有照片、照样能滑，所以看不出哪里不对，只有翻到「不写」那一张才发现。
 * 这里把「分组 = 浏览集合」钉死，顺便锁住返回后仍停在同一组的前提。
 */
class PreviewBrowseTest {

    private val shot: LocalDateTime = LocalDateTime.of(2026, 4, 12, 12, 0)

    private fun item(name: String) = PhotoItem(
        file = File("/sdcard/DCIM/Camera/$name"),
        exifTime = shot,
        mediaModify = shot,
        hasGps = false,
        guessTime = shot,
        guessSource = TimeSource.EXIF,
        guessNote = null,
        writable = true
    )

    private fun fix(name: String, source: GpsCluster.Source) = GpsCluster.Fix(
        key = "/sdcard/DCIM/Camera/$name",
        geo = if (source == GpsCluster.Source.NONE) null else GeoPoint(31.2300, 121.4700),
        source = source
    )

    private fun rows(vararg pairs: Pair<String, GpsCluster.Source>) =
        pairs.map { (name, source) -> item(name) to fix(name, source) }

    @Test
    fun 全部组包含所有行() {
        val r = rows(
            "a.jpg" to GpsCluster.Source.INTERP,
            "b.jpg" to GpsCluster.Source.INTERP_LOW,
            "c.jpg" to GpsCluster.Source.NONE
        )
        assertEquals(3, browsingItems(r, PreviewSection.ALL, writeLow = false).size)
    }

    @Test
    fun 会写入组不含低置信和推不出来的() {
        val r = rows(
            "a.jpg" to GpsCluster.Source.INTERP,
            "b.jpg" to GpsCluster.Source.INTERP_LOW,
            "c.jpg" to GpsCluster.Source.NONE
        )
        val names = browsingItems(r, PreviewSection.WRITE, writeLow = false).map { it.name }
        assertEquals(listOf("a.jpg"), names)
    }

    @Test
    fun 打开低置信开关后低置信也进会写入组() {
        val r = rows(
            "a.jpg" to GpsCluster.Source.INTERP,
            "b.jpg" to GpsCluster.Source.INTERP_LOW
        )
        val names = browsingItems(r, PreviewSection.WRITE, writeLow = true).map { it.name }
        assertEquals(listOf("a.jpg", "b.jpg"), names)
    }

    @Test
    fun 低置信组只看标记不看开关() {
        val r = rows(
            "a.jpg" to GpsCluster.Source.STAY,
            "b.jpg" to GpsCluster.Source.INTERP_LOW
        )
        // 开关只影响「写不写」，不该影响这一组的内容 —— 否则用户一开开关，
        // 正在看的这一组就变了，等于找不到刚才那张
        assertEquals(
            listOf("b.jpg"),
            browsingItems(r, PreviewSection.LOW, writeLow = false).map { it.name }
        )
        assertEquals(
            listOf("b.jpg"),
            browsingItems(r, PreviewSection.LOW, writeLow = true).map { it.name }
        )
    }

    @Test
    fun 不写组是会写入的补集() {
        val r = rows(
            "a.jpg" to GpsCluster.Source.INTERP,
            "b.jpg" to GpsCluster.Source.NONE
        )
        val skip = browsingItems(r, PreviewSection.SKIP, writeLow = false).map { it.name }
        assertEquals(listOf("b.jpg"), skip)
    }

    @Test
    fun 浏览集合保持时间轴顺序() {
        val r = rows(
            "c.jpg" to GpsCluster.Source.INTERP,
            "a.jpg" to GpsCluster.Source.STAY,
            "b.jpg" to GpsCluster.Source.EDGE
        )
        // 不做任何重排：翻页方向必须和列表从上到下的方向一致
        val all = browsingItems(r, PreviewSection.ALL, writeLow = false).map { it.name }
        assertEquals(listOf("c.jpg", "a.jpg", "b.jpg"), all)
    }

    @Test
    fun 空集合不崩() {
        assertTrue(browsingItems(emptyList(), PreviewSection.WRITE, writeLow = false).isEmpty())
    }
}
