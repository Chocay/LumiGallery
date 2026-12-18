package com.alpher.lumigallery.ui.screens

import com.alpher.lumigallery.location.GpsCluster
import com.alpher.lumigallery.model.GeoPoint
import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.TimeSource
import com.alpher.lumigallery.ui.location.PreviewFilterState
import com.alpher.lumigallery.ui.location.PreviewMethodFilter
import com.alpher.lumigallery.ui.location.PreviewReturnAnchor
import com.alpher.lumigallery.ui.location.PreviewSort
import com.alpher.lumigallery.ui.location.PreviewStatusFilter
import com.alpher.lumigallery.ui.location.browsingItems
import com.alpher.lumigallery.ui.location.resolvePreviewScroll
import java.io.File
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
        accuracyMeters: Double? = if (source == GpsCluster.Source.NONE) null else 80.0,
        gapSeconds: Long? = null,
        gapMeters: Double? = null
    ) = GpsCluster.Fix(
        key = "/sdcard/DCIM/Camera/$name",
        geo = if (source == GpsCluster.Source.NONE) null else GeoPoint(31.2300, 121.4700),
        source = source,
        accuracyMeters = accuracyMeters,
        gapSeconds = gapSeconds,
        gapMeters = gapMeters
    )

    private fun rows(vararg pairs: Pair<String, GpsCluster.Source>) =
        pairs.map { (name, source) -> item(name) to fix(name, source) }

    @Test
    fun 空筛选展示全部且状态与方式各自三选一互斥组合() {
        assertEquals(3, PreviewStatusFilter.entries.size)
        assertEquals(3, PreviewMethodFilter.entries.size)
        val r = rows(
            "a_interp.jpg" to GpsCluster.Source.INTERP,
            "b_interp_low.jpg" to GpsCluster.Source.INTERP_LOW,
            "c_edge_low.jpg" to GpsCluster.Source.EDGE_LOW,
            "d_stay.jpg" to GpsCluster.Source.STAY,
            "e_none.jpg" to GpsCluster.Source.NONE
        )
        assertEquals(5, browsingItems(r, PreviewFilterState()).size)
        // 低置信 ∩ 移动段插值
        assertEquals(
            listOf("b_interp_low.jpg"),
            browsingItems(
                r,
                PreviewFilterState(PreviewStatusFilter.LOW, PreviewMethodFilter.INTERP)
            ).map { it.name }
        )
        // 同组互斥切换：从移动段插值切换到单侧外推
        val switched = PreviewFilterState(PreviewStatusFilter.LOW, PreviewMethodFilter.INTERP)
            .toggleMethod(PreviewMethodFilter.EDGE)
        assertEquals(
            listOf("c_edge_low.jpg"),
            browsingItems(r, switched).map { it.name }
        )
    }

    @Test
    fun 排序按时间与间隔时间距离与误差正确排列_空值沉底() {
        assertEquals(
            listOf(PreviewSort.TIME, PreviewSort.GAP_TIME, PreviewSort.GAP_DISTANCE, PreviewSort.ACCURACY),
            PreviewSort.entries
        )
        val r = listOf(
            item("small.jpg", shot) to fix("small.jpg", GpsCluster.Source.STAY, 30.0, gapSeconds = 120L, gapMeters = 200.0),
            item("big.jpg", shot.plusMinutes(5)) to fix("big.jpg", GpsCluster.Source.INTERP_LOW, 600.0, gapSeconds = 1800L, gapMeters = 1500.0),
            item("edge.jpg", shot.plusMinutes(10)) to fix("edge.jpg", GpsCluster.Source.EDGE, 250.0, gapSeconds = 300L, gapMeters = null),
            item("notime.jpg", null) to fix("notime.jpg", GpsCluster.Source.NONE, null, gapSeconds = null, gapMeters = null)
        )
        assertEquals(
            listOf("big.jpg", "edge.jpg", "small.jpg", "notime.jpg"),
            browsingItems(r, PreviewFilterState(), PreviewSort.ACCURACY, sortDesc = true).map { it.name }
        )
        assertEquals(
            listOf("big.jpg", "edge.jpg", "small.jpg", "notime.jpg"),
            browsingItems(r, PreviewFilterState(), PreviewSort.GAP_TIME, sortDesc = true).map { it.name }
        )
        assertEquals(
            listOf("small.jpg", "edge.jpg", "big.jpg", "notime.jpg"),
            browsingItems(r, PreviewFilterState(), PreviewSort.GAP_TIME, sortDesc = false).map { it.name }
        )
        assertEquals(
            listOf("big.jpg", "small.jpg", "edge.jpg", "notime.jpg"),
            browsingItems(r, PreviewFilterState(), PreviewSort.GAP_DISTANCE, sortDesc = true).map { it.name }
        )
        assertEquals(
            listOf("edge.jpg", "big.jpg", "small.jpg", "notime.jpg"),
            browsingItems(r, PreviewFilterState(), PreviewSort.TIME, sortDesc = true).map { it.name }
        )
    }

    @Test
    fun 选点或详情返回后移除当前项时平滑定位到下一条不乱跳() {
        val entry = listOf("x", "a", "b", "c")
        // 未改写、条目仍在时保持原滚动不动
        assertNull(
            resolvePreviewScroll(
                PreviewReturnAnchor(entry, focusPath = "a", topVisiblePath = "x", topVisibleOffset = 40),
                listOf("x", "a", "b", "c")
            )
        )
        // A 被赋予位置移除后，若原顶行 X 仍在上面且紧邻 B，保留 X 的滚动位置让 B 顶上来
        assertEquals(
            0 to 40,
            resolvePreviewScroll(
                PreviewReturnAnchor(entry, focusPath = "a", topVisiblePath = "x", topVisibleOffset = 40),
                listOf("x", "b", "c")
            )
        )
        // 若点击的是顶行本身，直接将下一条 B 定位到顶部
        assertEquals(
            1 to 0,
            resolvePreviewScroll(
                PreviewReturnAnchor(entry, focusPath = "a", topVisiblePath = null, topVisibleOffset = 0),
                listOf("x", "b", "c")
            )
        )
        // 最末条 C 移除时回落到前一条 B
        assertEquals(
            1 to 0,
            resolvePreviewScroll(
                PreviewReturnAnchor(entry, focusPath = "c", topVisiblePath = null, topVisibleOffset = 0),
                listOf("x", "b")
            )
        )
    }

    @Test
    fun 空集合不崩() {
        assertTrue(browsingItems(emptyList(), PreviewFilterState(PreviewStatusFilter.AUTO)).isEmpty())
    }
}
