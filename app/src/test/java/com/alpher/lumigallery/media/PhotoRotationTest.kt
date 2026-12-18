package com.alpher.lumigallery.media

import androidx.exifinterface.media.ExifInterface
import com.alpher.lumigallery.ui.viewer.isIncidentalZoom
import com.alpher.lumigallery.ui.viewer.nearestRightAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 照片方向的角度换算。
 *
 * 只有 0/90/180/270 四个合法值，手势给的却是任意浮点角度 —— 吸附算错就会出现
 * 「转一格变成 275°」这种歪着的照片，所以把边界情况锁住。
 */
class PhotoRotationTest {

    @Test
    fun normalize_snaps_to_right_angles() {
        assertEquals(0, PhotoRotation.normalize(0))
        assertEquals(90, PhotoRotation.normalize(90))
        assertEquals(180, PhotoRotation.normalize(180))
        assertEquals(270, PhotoRotation.normalize(270))
        // 负数 / 超过一圈都归到 [0,360)
        assertEquals(270, PhotoRotation.normalize(-90))
        assertEquals(0, PhotoRotation.normalize(360))
        assertEquals(90, PhotoRotation.normalize(450))
    }

    @Test
    fun snap_rounds_gesture_angles() {
        assertEquals(0, PhotoRotation.snap(10f))
        assertEquals(90, PhotoRotation.snap(80f))
        assertEquals(180, PhotoRotation.snap(170f))
        assertEquals(270, PhotoRotation.snap(-100f))
        // 接近直角时会吸过去
        assertEquals(90, PhotoRotation.snap(88f))
    }

    @Test
    fun snap_target_stays_near_current_angle() {
        // 吸附动画要走到「最近的直角」，而不是归一化到 0..360 的值 ——
        // 否则 359° 会被吸到 0°，动画倒着转一整圈（用户看到「疯狂转几圈」）。
        assertEquals(360f, nearestRightAngle(359f))
        assertEquals(0f, nearestRightAngle(-5f))
        assertEquals(90f, nearestRightAngle(88f))
        assertEquals(-90f, nearestRightAngle(-80f))
        assertEquals(0f, nearestRightAngle(10f))
        // 落盘用的仍然是归一化后的 0..360
        assertEquals(0, PhotoRotation.normalize(nearestRightAngle(359f).toInt()))
        assertEquals(270, PhotoRotation.normalize(nearestRightAngle(-90f).toInt()))
    }

    @Test
    fun rotation_drift_zoom_is_dropped() {
        // 转 90° 时两指间距抖了几 %：这点缩放要抹掉，否则 scale>1 会让单指横滑
        // 被当成"平移照片"吃掉 —— 左右翻页就失效了。
        assertTrue(isIncidentalZoom(startScale = 1f, scale = 1.08f, turnedDeg = 90f))
        assertTrue(isIncidentalZoom(startScale = 1f, scale = 0.94f, turnedDeg = 80f))
        // 已经放大过（2 倍）时再转，缩放按比例算，也属于误触
        assertTrue(isIncidentalZoom(startScale = 2f, scale = 2.1f, turnedDeg = 85f))
    }

    @Test
    fun deliberate_zoom_is_kept() {
        // 边转边明显张开（>20%）：这是用户真的在缩放，必须保留
        assertFalse(isIncidentalZoom(startScale = 1f, scale = 1.5f, turnedDeg = 90f))
        // 几乎没转（<12°）：只是捏合缩放，不能当误触
        assertFalse(isIncidentalZoom(startScale = 1f, scale = 1.05f, turnedDeg = 5f))
    }

    @Test
    fun applyExifOrientation_advances_normal_and_flipped_cycles() {
        assertEquals(ExifInterface.ORIENTATION_NORMAL, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_NORMAL, 0))
        assertEquals(ExifInterface.ORIENTATION_ROTATE_90, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_NORMAL, 90))
        assertEquals(ExifInterface.ORIENTATION_ROTATE_180, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_NORMAL, 180))
        assertEquals(ExifInterface.ORIENTATION_ROTATE_270, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_NORMAL, 270))
        assertEquals(ExifInterface.ORIENTATION_NORMAL, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_ROTATE_270, 90))

        // 镜像原图同样按顺时针周期推进：2 -> 7 -> 4 -> 5 -> 2
        assertEquals(ExifInterface.ORIENTATION_TRANSVERSE, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, 90))
        assertEquals(ExifInterface.ORIENTATION_FLIP_VERTICAL, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, 180))
        assertEquals(ExifInterface.ORIENTATION_TRANSPOSE, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, 270))
        assertEquals(ExifInterface.ORIENTATION_FLIP_HORIZONTAL, PhotoRotation.applyExifOrientation(ExifInterface.ORIENTATION_TRANSPOSE, 90))
    }
}
