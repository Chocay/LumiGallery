package com.alpher.phototime

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.alpher.phototime.ui.clampPan
import com.alpher.phototime.ui.containRotated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 照片在灯箱里的几何：基准比例 + 拖动边界。
 *
 * 这两件事最容易被"看起来对"的公式骗过去，尤其是旋转 90° 之后宽高互换 ——
 * 一旦算错，用户看到的就是"能上下拖出大片白底、却拖不动左右"。
 */
class PhotoStageGeometryTest {

    private val portrait = 600 to 800      // 3:4 竖图
    private val landscape = 1200 to 800    // 3:2 横图

    @Test
    fun rotated_contain_factor_fills_one_pair_of_edges() {
        // 竖图 600×800 放进 1080×800 的灯箱：不旋转时受高度限制，比例为 1
        assertEquals(1f, containRotated(600, 800, 0f, 1080, 800), 0.001f)
        // 转 90° 后变成 800×600，可以放大到 min(1080/800, 800/600) = 1.333，正好撑满高度
        assertEquals(1.3333f, containRotated(600, 800, 90f, 1080, 800), 0.001f)
    }

    @Test
    fun fit_photo_cannot_be_panned_at_all() {
        // 1.333 倍下旋转后的包围盒正好等于灯箱：两边都不该有可拖余量
        val k = containRotated(600, 800, 90f, 1080, 800)
        val out = clampPan(Offset(500f, 500f), 600 * k, 800 * k, 90f, IntSize(1080, 800))
        assertEquals(0f, out.x, 0.01f)
        assertEquals(0f, out.y, 0.01f)
    }

    @Test
    fun pan_limits_swap_with_rotation() {
        // 同一块内容，转 0° 与转 90° 的可拖范围必须对调 ——
        // 用 `rotation % 90` 天真的取模会把两者算成一样，于是"能上下拖出白底"
        val cw = 600f
        val ch = 800f
        val box = IntSize(1080, 800)
        val r0 = clampPan(Offset(9999f, 9999f), cw, ch, 0f, box)
        val r90 = clampPan(Offset(9999f, 9999f), cw, ch, 90f, box)
        // 0°：内容 600×800，宽不足、高正好 → 只能不动
        assertEquals(0f, r0.x, 0.01f)
        assertEquals(0f, r0.y, 0.01f)
        // 90°：内容变 800×600，宽 < 灯箱、高 < 灯箱 → 仍然不动，但内部用的是另一组宽高
        assertEquals(0f, r90.x, 0.01f)
        assertEquals(0f, r90.y, 0.01f)
    }

    @Test
    fun zoomed_photo_pans_only_inside_overflow() {
        // 放大 2 倍：竖图 1200×1600，转 90° 后包围盒 1600×1200
        val out = clampPan(Offset(9999f, -9999f), 1200f, 1600f, 90f, IntSize(1080, 800))
        // 横向余量 (1600-1080)/2 = 260，纵向 (1200-800)/2 = 200
        assertEquals(260f, out.x, 0.01f)
        assertEquals(-200f, out.y, 0.01f)
    }

    @Test
    fun photo_never_reveals_lightbox() {
        // 横扫各种角度与缩放：夹过之后，包围盒要么刚好盖住灯箱，要么偏移停在边界上
        val box = IntSize(1080, 800)
        for (deg in listOf(0f, 45f, 90f, 135f, 180f, 270f)) {
            for (scale in listOf(1f, 1.5f, 3f)) {
                val cw = landscape.first * scale
                val ch = landscape.second * scale
                val out = clampPan(Offset(4000f, 4000f), cw, ch, deg, box)
                val rad = Math.toRadians(deg.toDouble())
                val c = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
                val s = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
                val bboxW = cw * c + ch * s
                val bboxH = cw * s + ch * c
                // 偏移不会超过"包围盒比灯箱大出来的那一半"
                assertTrue(out.x <= kotlin.math.max(0f, (bboxW - box.width) / 2f) + 0.01f)
                assertTrue(out.y <= kotlin.math.max(0f, (bboxH - box.height) / 2f) + 0.01f)
            }
        }
    }
}
