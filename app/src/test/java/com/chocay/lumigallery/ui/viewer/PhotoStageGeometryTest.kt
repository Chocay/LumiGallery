package com.chocay.lumigallery.ui.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test
    fun rotated_photo_covers_the_box() {
        // 旋转后要求"铺满灯箱"：至少一个方向正好等于灯箱，另一个方向只会更大（裁掉一点）
        val box = IntSize(1080, 800)
        for ((bw, bh) in listOf(600 to 800, 1200 to 800, 800 to 800)) {
            for (deg in listOf(90f, 270f)) {
                val k = coverRotated(bw, bh, deg, box.width, box.height)
                val rad = Math.toRadians(deg.toDouble())
                val c = kotlin.math.abs(kotlin.math.cos(rad)).toFloat()
                val sn = kotlin.math.abs(kotlin.math.sin(rad)).toFloat()
                val outW = (bw * c + bh * sn) * k
                val outH = (bw * sn + bh * c) * k
                // 不会留白：两个方向都不小于灯箱
                assertTrue("宽 $outW < ${box.width}", outW >= box.width - 0.5f)
                assertTrue("高 $outH < ${box.height}", outH >= box.height - 0.5f)
                // 且至少一边正好贴着（没被放大过头）
                val flush = kotlin.math.abs(outW - box.width) < 0.5f ||
                    kotlin.math.abs(outH - box.height) < 0.5f
                assertTrue("旋转 $deg 后没有贴边：$outW x $outH", flush)
            }
        }
    }

    @Test
    fun cover_is_never_smaller_than_contain() {
        val box = IntSize(1080, 800)
        for (deg in listOf(0f, 45f, 90f, 135f, 180f, 270f)) {
            val contain = containRotated(600, 800, deg, box.width, box.height)
            val cover = coverRotated(600, 800, deg, box.width, box.height)
            assertTrue("角度 $deg：cover($cover) < contain($contain)", cover >= contain - 0.0001f)
        }
    }

    // ---- 拖抽屉时"放大倍数"必须活着 ----

    @Test
    fun unzoomed_photo_always_follows_box() {
        // 倍数 1：灯箱变小 → 照片跟着小；变大 → 跟着大。两边都不能留白。
        assertEquals(0.8f, followBox(total = 1.2f, fill = 0.8f, level = 1f), 0.0001f)
        assertEquals(1.5f, followBox(total = 1.2f, fill = 1.5f, level = 1f), 0.0001f)
    }

    @Test
    fun zoomed_photo_does_not_shrink_when_box_shrinks() {
        // 放大后拖抽屉：灯箱变小，照片保持原大小（只是溢出更多）
        assertEquals(1.8f, followBox(total = 1.8f, fill = 1.2f, level = 1.5f), 0.0001f)
    }

    @Test
    fun zoom_level_survives_box_growing_past_photo() {
        // 老 bug：灯箱长大到反超照片时 total 被顶成 fill，倍数被抹平 → 双击只会更放大、捏合收不回来。
        // 现在灯箱反超后照片长到 "fill × 倍数"，倍数原样保留。
        val level = 1.2f
        val total = followBox(total = 1.2f, fill = 1.6f, level = level)
        assertEquals(1.6f * level, total, 0.0001f)
        assertEquals(level, zoomLevelOf(total, fill = 1.6f), 0.0001f)
        // 也就是说：双击"还原"仍然有 20% 可以缩
        assertTrue(total > 1.6f * 1.01f)
    }

    @Test
    fun level_snaps_to_one_at_fill() {
        assertEquals(1f, zoomLevelOf(total = 1.0f, fill = 1.0f), 0.0001f)
        assertEquals(1f, zoomLevelOf(total = 1.005f, fill = 1.0f), 0.0001f)
        assertEquals(1.5f, zoomLevelOf(total = 1.5f, fill = 1.0f), 0.0001f)
        // 角度会让贴合值本身变化，倍数按"当前角度"的贴合值算
        assertEquals(2f, zoomLevelOf(total = 2.6f, fill = 1.3f), 0.001f)
    }

    @Test
    fun level_is_capped() {
        assertEquals(MAX_ZOOM, zoomLevelOf(total = 100f, fill = 1f), 0.0001f)
        assertEquals(20.5f, zoomLevelOf(total = 100f, fill = 1f, maxZoom = 20.5f), 0.0001f)
    }

    // ---- 回弹动画：任何一帧都不许比贴合值小 ----

    @Test
    fun snap_never_falls_below_fill_at_mid_angle() {
        // 在 40° 松手回弹到 0°：贴合值从 ~0.7 一路涨回 1，混合值必然落在下面。
        // 不许低于贴合值，否则那几帧四周会露底色（"回弹后闪一下直到撑满"）。
        val from = 0.70f      // 40° 时的大小（手势结束时 total）
        val end = 1.0f        // 0° 的贴合值
        val deg30 = 0.80f     // 30° 的贴合值
        val deg15 = 0.93f     // 15° 的贴合值
        for (p in listOf(0f, 0.1f, 0.3f, 0.5f, 0.7f, 0.9f, 1f)) {
            val need = when {
                p < 0.5f -> deg30
                else -> deg15
            }
            val t = snapTotal(from = from, end = end, need = need, p = p, zoomed = false)
            assertTrue("p=$p 时 $t < 贴合值 $need", t >= need - 0.0001f)
        }
    }

    @Test
    fun snap_keeps_zoomed_size_when_it_is_bigger() {
        val t = snapTotal(from = 2.5f, end = 2.5f, need = 1.2f, p = 0.5f, zoomed = true)
        assertEquals(2.5f, t, 0.0001f)
    }

    @Test
    fun snap_grows_when_rotation_needs_more_room() {
        // 放大态但旋转把贴合值顶到比当前还大：必须跟着涨，不能留白
        val t = snapTotal(from = 1.2f, end = 1.6f, need = 1.55f, p = 0.2f, zoomed = true)
        assertTrue(t >= 1.55f - 0.0001f)
    }

    @Test
    fun clampPanWithFloor_allows_panning_clipped_bottom_when_drawer_is_raised() {
        // 灯箱地板 800，但抽屉拉高后可见高度仅 400；放大后内容高 1200：
        // 向下可拖回 (1200-800)/2 = 200，向上需允许把被遮住的底部 (800+1200)/2 - 400 = 600 全拉进视野
        val outDown = clampPanWithFloor(
            off = Offset(0f, 999f),
            contentW = 1000f,
            contentH = 1200f,
            rotationDeg = 0f,
            box = IntSize(1080, 400),
            floorHeightPx = 800
        )
        val outUp = clampPanWithFloor(
            off = Offset(0f, -999f),
            contentW = 1000f,
            contentH = 1200f,
            rotationDeg = 0f,
            box = IntSize(1080, 400),
            floorHeightPx = 800
        )
        assertEquals(200f, outDown.y, 0.01f)
        assertEquals(-600f, outUp.y, 0.01f)
    }

    @Test
    fun flexible_location_columns_keep_coord_and_alt_complete_while_expanding_source() {
        // 仅经纬度 + 海拔两列时严格均分左右宽度，与下方参数卡两列对齐
        val twoCols = computeFlexibleColumnWidths(availWidth = 900, gap = 32, naturalWidths = intArrayOf(340, 90))
        assertEquals(listOf(434, 434), twoCols.toList())

        // 空间充足时三列均分剩余宽度
        val wide = computeFlexibleColumnWidths(availWidth = 900, gap = 20, naturalWidths = intArrayOf(300, 100, 160))
        // usable = 900 - 40 = 860, extra = 300 -> 每列 +100
        assertEquals(listOf(400, 200, 260), wide.toList())

        // 来源文本很长超出总宽时，保证前两列（经纬度 + 海拔）完整，剩余全部分配给来源
        val tight = computeFlexibleColumnWidths(availWidth = 700, gap = 20, naturalWidths = intArrayOf(340, 110, 420))
        // usable = 660, 经纬度 340 与 海拔 110 原样保住，来源拿走 660 - 450 = 210
        assertEquals(listOf(340, 110, 210), tight.toList())
    }

    @Test
    fun sheet_snap_target_honors_fling_direction_and_nearest_anchor() {
        val min = 100f
        val def = 500f
        val max = 900f
        // 在中档与顶档之间稍微往下一点，但快速向下轻扫 → 直接吸到中档（再向下从中档吸到底档）
        assertEquals(def, resolveSheetSnapTarget(860f, velocityY = 900f, min, def, max), 0.01f)
        assertEquals(min, resolveSheetSnapTarget(480f, velocityY = 900f, min, def, max), 0.01f)
        // 快速向上轻扫 → 推进到更高一档
        assertEquals(def, resolveSheetSnapTarget(140f, velocityY = -900f, min, def, max), 0.01f)
        assertEquals(max, resolveSheetSnapTarget(540f, velocityY = -900f, min, def, max), 0.01f)
        // 慢松手 → 吸到最近档位
        assertEquals(max, resolveSheetSnapTarget(820f, velocityY = 0f, min, def, max), 0.01f)
    }

    @Test
    fun upright_rect_inverse_maps_all_exif_orientations_and_visible_region_tracks_zoom() {
        val rawW = 800
        val rawH = 600
        // 枚举所有 8 种 EXIF Orientation，抽样原图上的一点并正向映射后再逆映射，必须精确落回原矩形内部
        val px = 123
        val py = 456
        val orientations = intArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        for (ori in orientations) {
            val (upW, upH) = com.chocay.lumigallery.media.ImageLoader.uprightSizeForOrientation(rawW, rawH, ori)
            val (ux, uy) = when (ori) {
                2 -> (rawW - 1 - px) to py
                3 -> (rawW - 1 - px) to (rawH - 1 - py)
                4 -> px to (rawH - 1 - py)
                5 -> py to px
                6 -> (rawH - 1 - py) to px
                7 -> (rawH - 1 - py) to (rawW - 1 - px)
                8 -> py to (rawW - 1 - px)
                else -> px to py
            }
            val l = (ux - 20).coerceIn(0, upW)
            val t = (uy - 15).coerceIn(0, upH)
            val r = (ux + 21).coerceIn(l + 1, upW)
            val b = (uy + 16).coerceIn(t + 1, upH)
            val raw = com.chocay.lumigallery.media.ImageLoader.uprightRectToRawRect(l, t, r, b, rawW, rawH, ori)
            assertTrue("ori=$ori rawLeft=${raw[0]} <= $px", px in raw[0] until raw[2])
            assertTrue("ori=$ori rawTop=${raw[1]} <= $py", py in raw[1] until raw[3])
        }

        // 4 倍放大且居中时，可视原图区域应明显缩窄在中心附近而非整张图
        val reg = computeVisibleUprightRegion(
            box = IntSize(1000, 1000),
            floorHeightPx = 1000,
            bw = 2000,
            bh = 1500,
            total = 4f,
            offset = Offset.Zero,
            rotationDeg = 0f,
            uprightW = 8000,
            uprightH = 6000,
            overscanRatio = 0f
        )!!
        assertEquals(3000, reg.l)
        assertEquals(5000, reg.r)
        assertEquals(2000, reg.t)
        assertEquals(4000, reg.b)
    }

    @Test
    fun pinch_shrink_progress_tracks_pinch_below_fill_smoothly() {
        assertEquals(0f, pinchShrinkProgress(desiredTotal = 1.5f, startFill = 1f), 0.001f)
        assertEquals(0f, pinchShrinkProgress(desiredTotal = 1.0f, startFill = 1f), 0.001f)
        assertEquals(0.5f, pinchShrinkProgress(desiredTotal = 0.775f, startFill = 1f), 0.001f)
        assertEquals(1f, pinchShrinkProgress(desiredTotal = 0.55f, startFill = 1f), 0.001f)
        assertEquals(1f, pinchShrinkProgress(desiredTotal = 0.2f, startFill = 1f), 0.001f)
    }

    @Test
    fun fullscreen_compensation_keeps_zoomed_screen_center_constant() {
        val fullH = 2400f
        val refTop = 260f
        val refBot = 380f
        val refCenterY = refTop + (fullH - refTop - refBot) / 2f
        for (p in floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            val curTop = refTop * (1f - p)
            val curBot = refBot * (1f - p)
            val curCenterY = curTop + (fullH - curTop - curBot) / 2f
            val compY = fullscreenCompensationY(refTop, refBot, curTop, curBot)
            assertEquals(refCenterY, curCenterY + compY, 0.001f)
        }
    }

    @Test
    fun three_tier_zoom_model_resolves_tiers_and_expand_progress() {
        val minPx = 280f
        val defPx = 1400f
        assertEquals(ViewerZoomTier.MIN, resolveViewerZoomTier(zoomed = false, fullscreen = false, sheetPx = defPx, minPx = minPx, defaultPx = defPx))
        assertEquals(ViewerZoomTier.NORMAL, resolveViewerZoomTier(zoomed = false, fullscreen = false, sheetPx = minPx, minPx = minPx, defaultPx = defPx))
        assertEquals(ViewerZoomTier.NORMAL, resolveViewerZoomTier(zoomed = false, fullscreen = true, sheetPx = defPx, minPx = minPx, defaultPx = defPx))
        assertEquals(ViewerZoomTier.ZOOMED, resolveViewerZoomTier(zoomed = true, fullscreen = false, sheetPx = minPx, minPx = minPx, defaultPx = defPx))
        assertEquals(0f, pinchExpandToNormalProgress(0.95f), 0.001f)
        assertEquals(0.5f, pinchExpandToNormalProgress(1.225f), 0.001f)
        assertEquals(1f, pinchExpandToNormalProgress(2.5f), 0.001f)
    }

    @Test
    fun shared_viewer_drawer_tier_persists_bottom_and_resets_top_or_first_run_to_middle() {
        assertEquals(ViewerDrawerTier.MIDDLE, ViewerDrawerPrefs.normalizeInitialTier(null))
        assertEquals(ViewerDrawerTier.MIDDLE, ViewerDrawerPrefs.normalizeInitialTier(ViewerDrawerTier.TOP))
        assertEquals(ViewerDrawerTier.MIDDLE, ViewerDrawerPrefs.normalizeInitialTier(ViewerDrawerTier.MIDDLE))
        assertEquals(ViewerDrawerTier.BOTTOM, ViewerDrawerPrefs.normalizeInitialTier(ViewerDrawerTier.BOTTOM))

        val min = 280f
        val def = 1400f
        val max = 2200f
        assertEquals(ViewerDrawerTier.BOTTOM, ViewerDrawerPrefs.resolveTierForPx(300f, min, def, max))
        assertEquals(ViewerDrawerTier.MIDDLE, ViewerDrawerPrefs.resolveTierForPx(1380f, min, def, max))
        assertEquals(ViewerDrawerTier.TOP, ViewerDrawerPrefs.resolveTierForPx(2180f, min, def, max))
    }

    @Test
    fun dynamic_max_zoom_and_double_tap_scale_for_high_res_and_long_screenshots() {
        // 12MP (4000x3000) 在 1200x900 基准下：至少保底 MAX_ZOOM (12x)
        assertEquals(12f, computeMaxZoom(4000, 3000, 1200f, 900f), 0.01f)
        // 50MP (8192x6144) 在 1200x900 基准下：1:1 原生约 6.83x，允许放大到 3x 原生像素 (~20.48x)
        assertEquals(8192f / 1200f * 3f, computeMaxZoom(8192, 6144, 1200f, 900f), 0.01f)
        // 200MP 超高像素受限于 MAX_ZOOM_CEILING (32x)
        assertEquals(MAX_ZOOM_CEILING, computeMaxZoom(16384, 12288, 1200f, 900f), 0.01f)

        // 普通 4:3 照片双击直达 DOUBLE_TAP_ZOOM (3x)
        assertEquals(
            DOUBLE_TAP_ZOOM,
            computeDoubleTapZoom(4000, 3000, 0f, IntSize(1200, 2000), 2000, 12f),
            0.01f
        )
        // 超长截图 (1200x10000 在 1200x2000 框中 cover/contain=5x) 双击直接铺满屏宽 (5x)
        assertEquals(
            5f,
            computeDoubleTapZoom(1200, 10000, 0f, IntSize(1200, 2000), 2000, 15f),
            0.01f
        )
    }

    @Test
    fun region_tile_guard_never_downgrades_and_respects_fullscreen_compensation() {
        // 12MP 已加载完整 4032x3024 时无需再解局部瓦片
        assertFalse(shouldDecodeRegionTile(4032, 3024, 4032, 3024, 2000, 1500, 3072))
        // 12MP 仅加载 2560x1920 预览图时，放大立即解 1:1 原生局部瓦片
        assertTrue(shouldDecodeRegionTile(4032, 3024, 2560, 1920, 2400, 1800, 3072))
        // 50MP 已加载 4096x3072 (density=0.5) 时，若裁剪区 6000px (sample=2 -> density=0.5) 不应覆盖降质
        assertFalse(shouldDecodeRegionTile(8192, 6144, 4096, 3072, 6000, 4500, 3072))
        // 50MP 放大到裁剪区 3600px (sample=1 -> density=1.0 > 0.5) 时立即解码 1:1 锐利瓦片
        assertTrue(shouldDecodeRegionTile(8192, 6144, 4096, 3072, 3600, 2700, 3072))

        // 已缓存瓦片覆盖可视区且采样率不劣于目标时复用，不重复解码
        val visible = UprightRegionRect(2200, 1600, 4200, 3100)
        assertTrue(isRegionCoveredByTile(2000, 1400, 4400, 3300, 1, visible, 1))
        assertFalse(isRegionCoveredByTile(2000, 1400, 4400, 3300, 2, visible, 1))
        assertFalse(isRegionCoveredByTile(2300, 1400, 4400, 3300, 1, visible, 1))

        // 全屏补偿下移图片时，可视原图区域应同步向上偏移以匹配实际可见画面
        val baseReg = computeVisibleUprightRegion(
            box = IntSize(1000, 2000),
            floorHeightPx = 1600,
            bw = 2000,
            bh = 1500,
            total = 4f,
            offset = Offset.Zero,
            rotationDeg = 0f,
            uprightW = 8000,
            uprightH = 6000,
            overscanRatio = 0f,
            zoomStageHeightPx = 1600,
            fullscreenCompY = 0f
        )!!
        val shiftedReg = computeVisibleUprightRegion(
            box = IntSize(1000, 2000),
            floorHeightPx = 1600,
            bw = 2000,
            bh = 1500,
            total = 4f,
            offset = Offset.Zero,
            rotationDeg = 0f,
            uprightW = 8000,
            uprightH = 6000,
            overscanRatio = 0f,
            zoomStageHeightPx = 1600,
            fullscreenCompY = 200f
        )!!
        assertTrue(shiftedReg.t < baseReg.t)
        assertTrue(shiftedReg.b < baseReg.b)
    }
}
