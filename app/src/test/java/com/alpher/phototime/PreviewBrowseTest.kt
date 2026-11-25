package com.alpher.phototime

import com.alpher.phototime.ui.PreviewFilter
import com.alpher.phototime.ui.PreviewSort
import com.alpher.phototime.ui.browsingItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

/**
 * 从「逐条预览」筛选与排序后点开照片，详情页该浏览哪一批及顺序。
 */
class PreviewBrowseTest {

    private val shot: LocalDateTime = LocalDateTime.of(2026, 4, 12, 12, 0)

    private fun item(name: String, time: LocalDateTime? = shot) = PhotoItem(
        file = File("/sdcard/DCIM/Camera/$name"),
        exifTime = time,
        mediaModify = time ?: shot,
        hasGps = false,
        guessTime = time,
        guessSource = if (time != null) TimeSource.EXIF else TimeSource.NONE,
        guessNote = null,
        writable = true
    )

    private fun fix(
        name: String,
        source: GpsCluster.Source,
        accuracyMeters: Double? = if (source == GpsCluster.Source.NONE) null else 80.0
    ) = GpsCluster.Fix(
        key = "/sdcard/DCIM/Camera/$name",
        geo = if (source == GpsCluster.Source.NONE) null else GeoPoint(31.2300, 121.4700),
        source = source,
        accuracyMeters = accuracyMeters
    )

    private fun rows(vararg pairs: Pair<String, GpsCluster.Source>) =
        pairs.map { (name, source) -> item(name) to fix(name, source) }

    @Test
    fun 空筛选展示全部且不存在全部枚举项() {
        assertFalse(PreviewFilter.entries.any { it.label == "全部" })
        val r = rows(
            "a.jpg" to GpsCluster.Source.INTERP,
            "b.jpg" to GpsCluster.Source.INTERP_LOW,
            "c.jpg" to GpsCluster.Source.NONE
        )
        assertEquals(3, browsingItems(r, emptySet()).size)
    }

    @Test
    fun 状态与方式支持跨组交集与同组并集() {
        val r = rows(
            "a_interp.jpg" to GpsCluster.Source.INTERP,
            "b_interp_low.jpg" to GpsCluster.Source.INTERP_LOW,
            "c_edge_low.jpg" to GpsCluster.Source.EDGE_LOW,
            "d_stay.jpg" to GpsCluster.Source.STAY,
            "e_none.jpg" to GpsCluster.Source.NONE
        )
        // 低置信 ∩ 移动段插值
        assertEquals(
            listOf("b_interp_low.jpg"),
            browsingItems(r, setOf(PreviewFilter.LOW, PreviewFilter.INTERP)).map { it.name }
        )
        // (自动推断 ∪ 低置信) ∩ (移动段插值 ∪ 单侧外推)
        assertEquals(
            listOf("a_interp.jpg", "b_interp_low.jpg", "c_edge_low.jpg"),
            browsingItems(
                r,
                setOf(PreviewFilter.AUTO, PreviewFilter.LOW, PreviewFilter.INTERP, PreviewFilter.EDGE)
            ).map { it.name }
        )
    }

    @Test
    fun 排序按误差与状态正确排列_无时间与无误差沉底() {
        val r = listOf(
            item("small.jpg", shot) to fix("small.jpg", GpsCluster.Source.STAY, 30.0),
            item("big.jpg", shot.plusMinutes(5)) to fix("big.jpg", GpsCluster.Source.INTERP_LOW, 600.0),
            item("none.jpg", shot.plusMinutes(10)) to fix("none.jpg", GpsCluster.Source.NONE, null),
            item("notime.jpg", null) to fix("notime.jpg", GpsCluster.Source.NONE, null)
        )
        assertEquals(
            listOf("big.jpg", "small.jpg", "none.jpg", "notime.jpg"),
            browsingItems(r, emptySet(), PreviewSort.ACCURACY, sortDesc = true).map { it.name }
        )
        assertEquals(
            listOf("small.jpg", "big.jpg", "none.jpg", "notime.jpg"),
            browsingItems(r, emptySet(), PreviewSort.ACCURACY, sortDesc = false).map { it.name }
        )
        assertEquals(
            listOf("none.jpg", "notime.jpg", "big.jpg", "small.jpg"),
            browsingItems(r, emptySet(), PreviewSort.STATUS, sortDesc = false).map { it.name }
        )
        assertEquals(
            listOf("none.jpg", "big.jpg", "small.jpg", "notime.jpg"),
            browsingItems(r, emptySet(), PreviewSort.TIME, sortDesc = true).map { it.name }
        )
    }

    @Test
    fun 空集合不崩() {
        assertTrue(browsingItems(emptyList(), setOf(PreviewFilter.AUTO)).isEmpty())
    }
}
