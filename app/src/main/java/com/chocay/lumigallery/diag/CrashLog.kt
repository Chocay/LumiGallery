package com.chocay.lumigallery.diag

import android.content.Context
import com.chocay.lumigallery.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 把未捕获的崩溃写到应用私有目录，供「设置 → 崩溃日志」复制出来。
 *
 * 为什么要自己记：内置地图是唯一一块**第三方原生 SDK**代码，闪退可能来自 JNI 里
 * （Java 层的 try/catch 拦不住，只能靠系统 handler 兜底）。手机没连电脑时
 * adb logcat 拿不到，没有堆栈就只能靠猜，而猜错一次就是一轮打包、传输、安装、复现。
 *
 * 只保留最近一次，并截断长度 —— 崩溃日志的价值是「是什么异常、在哪一行」，
 * 不是完整内存快照。
 */
object CrashLog {

    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_CHARS = 8 * 1024

    /** 在 Application/Activity 最早的位置调用一次即可 */
    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // 写日志本身再崩就放弃，绝不能盖掉原始异常
            runCatching { save(app, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    fun read(ctx: Context): String? =
        File(ctx.filesDir, FILE_NAME).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() }

    fun clear(ctx: Context) {
        runCatching { File(ctx.filesDir, FILE_NAME).delete() }
    }

    private fun save(ctx: Context, thread: Thread, error: Throwable) {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val text = buildString {
            appendLine("时间：$time")
            appendLine("版本：${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
            appendLine("线程：${thread.name}")
            appendLine("设备：${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} / " +
                "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            appendLine()
            appendLine(error.stackTraceToString())
        }
        File(ctx.filesDir, FILE_NAME).writeText(text.take(MAX_CHARS))
    }
}
