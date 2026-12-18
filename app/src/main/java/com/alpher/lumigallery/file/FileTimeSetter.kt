package com.alpher.lumigallery.file

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import kotlin.math.abs

/**
 * 设置文件修改时间（mtime）。
 *
 * 为什么不用一次 `File.setLastModified()` 就算完：
 * Android 11 起 /sdcard 是 MediaProvider 的 FUSE 虚拟层，`utimes()` 的返回值
 * 并不可信 —— 有的 ROM 吞掉 SETATTR 却返回 true，有的直接返回 false 但其实生效了。
 * 所以这里做两级降级，并且**每一级都回读确认**，只信 stat 出来的结果。
 *
 * L1 `File.setLastModified`  → libcore 的 utimes()，微秒精度
 * L2 `Files.setLastModifiedTime` → utimensat()，纳秒精度，另一条实现路径
 */
object FileTimeSetter {

    private const val TOLERANCE_MS = 2000L

    data class Attempt(
        val ok: Boolean,
        val level: Int,
        val via: String,
        val actual: Long
    ) {
        val usedFallback: Boolean get() = level > 1
    }

    fun set(file: File, millis: Long): Attempt {
        // L1
        val l1 = runCatching { file.setLastModified(millis) }.getOrDefault(false)
        if (l1 && confirmed(file, millis)) {
            return Attempt(true, 1, "setLastModified", file.lastModified())
        }

        // L2
        val l2 = runCatching {
            Files.setLastModifiedTime(file.toPath(), FileTime.fromMillis(millis))
            true
        }.getOrDefault(false)
        if (l2 && confirmed(file, millis)) {
            return Attempt(true, 2, "Files.setLastModifiedTime", file.lastModified())
        }

        // 两级都没生效。这里刻意不打 Log：本类是纯 JVM 逻辑，本地单测里
        // android.util.Log 是 stub，一调用就抛 "not mocked"。false 本身足够，
        // 上层会把它翻译成一句看得懂的 warning。
        val actual = runCatching { file.lastModified() }.getOrDefault(0L)
        return Attempt(false, 0, "未生效", actual)
    }

    /** FAT32 只存到 2 秒精度，所以留 2 秒容差 */
    private fun confirmed(file: File, millis: Long): Boolean {
        val actual = runCatching { file.lastModified() }.getOrDefault(0L)
        return actual > 0L && abs(actual - millis) <= TOLERANCE_MS
    }
}

/**
 * 「不管在 block 里改了什么，文件 mtime 都保持原样」。
 *
 * 专给**不是改时间**的写入用：设置位置、清除位置会重写 EXIF，
 * `saveAttributes()` 顺带把 mtime 踩成「此刻」。用户没在「设置时间」里
 * 手动指定修改时间，这个时间就不该变 —— 否则相册时间线会悄悄重排。
 *
 * 关键点：**即使 block 抛异常也要恢复**（写入失败同样重写了文件），
 * 所以先吞下异常、恢复完再原样抛出，不能用简单的 try/finally + return。
 *
 * 纯 JVM，可单测。
 */
object MtimeKeeper {

    /**
     * @return mtime 是否确实保持住了；false 只当警告，不推翻已经完成的主操作
     */
    inline fun keep(file: File, block: () -> Unit): Boolean {
        val before = file.lastModified()
        var thrown: Throwable? = null
        try {
            block()
        } catch (t: Throwable) {
            thrown = t
        }
        val restored = when {
            before <= 0L -> true                     // 文件不存在 / 读不到，不做无谓尝试
            file.lastModified() == before -> true   // 这次写入没动 mtime
            else -> FileTimeSetter.set(file, before).ok
        }
        thrown?.let { throw it }
        return restored
    }
}
