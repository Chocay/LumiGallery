package com.alpher.lumigallery.media

import java.io.File
import java.io.FileInputStream

/**
 * 动图（GIF / 动态 WebP）快速识别器（纯 JVM，无 Android 依赖）。
 *
 * - `.gif`：直接视为动图（网格显示 GIF 角标，详情页尝试使用 `AnimatedImageDrawable` 播放，若实为单帧则自动回落静态图）；
 * - `.webp`：仅读取前 32 字节校验 RIFF/WEBP + `VP8X` 扩展块 `Animation` 标志位（bit 1 = `0x02`），零解码开销即可区分动图与静图。
 */
object AnimatedImage {

    private val MAYBE_ANIMATED_EXT = setOf("gif", "webp")

    fun isGifExt(ext: String): Boolean = ext.equals("gif", ignoreCase = true)

    fun isGifPath(path: String): Boolean {
        val dot = path.lastIndexOf('.')
        if (dot < 0 || dot == path.lastIndex) return false
        return isGifExt(path.substring(dot + 1))
    }

    fun mayBeAnimatedExt(ext: String): Boolean = ext.lowercase() in MAYBE_ANIMATED_EXT

    fun mayBeAnimatedPath(path: String): Boolean {
        val dot = path.lastIndexOf('.')
        if (dot < 0 || dot == path.lastIndex) return false
        return mayBeAnimatedExt(path.substring(dot + 1))
    }

    /** 校验 WebP 文件头前 >= 21 字节：`RIFF` + `WEBP` + `VP8X` 且 flags 的 bit 1 (0x02) 置位 */
    fun isAnimatedWebpHeader(header: ByteArray, length: Int = header.size): Boolean {
        if (length < 21) return false
        // "RIFF"
        if (header[0] != 0x52.toByte() || header[1] != 0x49.toByte() ||
            header[2] != 0x46.toByte() || header[3] != 0x46.toByte()
        ) return false
        // "WEBP"
        if (header[8] != 0x57.toByte() || header[9] != 0x45.toByte() ||
            header[10] != 0x42.toByte() || header[11] != 0x50.toByte()
        ) return false
        // "VP8X"
        if (header[12] != 0x56.toByte() || header[13] != 0x50.toByte() ||
            header[14] != 0x38.toByte() || header[15] != 0x58.toByte()
        ) return false
        return (header[20].toInt() and 0x02) != 0
    }

    fun isAnimatedImage(file: File): Boolean {
        if (!file.isFile) return false
        val ext = file.extension.lowercase()
        if (ext == "gif") return true
        if (ext != "webp") return false
        return runCatching {
            val buf = ByteArray(24)
            val n = FileInputStream(file).use { it.read(buf) }
            isAnimatedWebpHeader(buf, n)
        }.getOrDefault(false)
    }
}
