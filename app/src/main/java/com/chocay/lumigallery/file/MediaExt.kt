package com.chocay.lumigallery.file

/**
 * 文件扩展名分类。扫描、缩略图、写入三处都要用同一套判断，放一处免得各写一份。
 *
 * 「能不能写」这一维很关键：
 *  - 照片：写 EXIF（JPEG/PNG/WebP 行，HEIC/GIF 不行）
 *  - 视频：写 MP4 容器 moov/mvhd 的 creation_time（ISOBMFF 系列行，MKV/AVI 不行）
 */
object MediaExt {

    /** ExifInterface 能写时间的格式 */
    val IMAGE_WRITABLE = setOf("jpg", "jpeg", "png", "webp")

    /**
     * 相机 RAW 原片扩展名：
     * - 支持扫描识别、读取拍摄时间/参数/GPS、提取内嵌 JPEG 预览图、修改 mtime / 重命名 / 移动 / 删除；
     * - 不原地回写 RAW 容器内部 EXIF，避免破坏厂商私有 MakerNote。
     */
    val IMAGE_RAW = setOf(
        "dng",               // Adobe / 通用数字负片（手机 / 徕卡 / 宾得等）
        "nef", "nrw",        // 尼康 Nikon
        "cr2", "cr3", "crw", // 佳能 Canon
        "arw", "sr2", "srf", // 索尼 Sony
        "raf",               // 富士 Fujifilm
        "orf",               // 奥林巴斯 / OM System
        "rw2",               // 松下 Panasonic
        "pef",               // 宾得 Pentax
        "srw",               // 三星 Samsung
        "3fr", "fff",        // 哈苏 Hasselblad
        "iiq",               // 飞思 Phase One
        "x3f",               // 适马 Sigma
        "mrw",               // 美能达 Minolta
        "mos",               // 利图 Leaf
        "rwl"                // 徕卡 Leica
    )

    /** 能读、能列出，但写不进 EXIF（HEIF / GIF 及各品牌相机 RAW）；仍可改修改时间 */
    val IMAGE_READONLY = setOf("heic", "heif", "gif") + IMAGE_RAW

    /** ISOBMFF 容器（mp4/mov/3gp）：时间在 moov/mvhd 里，可以原地覆盖 */
    val VIDEO_WRITABLE = setOf("mp4", "m4v", "mov", "3gp", "3gpp", "f4v")

    /** 其他容器（Matroska/AVI/WebM…）：结构完全不同，只能改 mtime + 媒体库 */
    val VIDEO_READONLY = setOf("mkv", "avi", "webm", "wmv", "flv", "ts", "mts", "m2ts", "mpg", "mpeg", "rmvb")

    fun isRaw(ext: String) = ext.lowercase() in IMAGE_RAW

    fun isImage(ext: String) = ext.lowercase().let { it in IMAGE_WRITABLE || it in IMAGE_READONLY }

    fun isVideo(ext: String) = ext.lowercase().let { it in VIDEO_WRITABLE || it in VIDEO_READONLY }

    fun isMedia(ext: String) = isImage(ext) || isVideo(ext)

    /** 该格式能不能写「文件内部的拍摄时间」（照片=EXIF，视频=mvhd） */
    fun writable(ext: String) = ext.lowercase().let { it in IMAGE_WRITABLE || it in VIDEO_WRITABLE }

    // ---------------------------------------------------------- 回收站与隐藏文件

    /**
     * 系统回收站给文件加的前缀（AOSP MediaProvider 的写法）。
     *
     * 不是所有 ROM 都这样：小米等机型实测是把文件**移到 `DCIM/.globalTrash`**，
     * 并且只在文件名前加一个点（`read.txt` → `.read.txt`）。
     * 所以判断「是不是回收站里的」不能只看这个前缀，最终要落到 [isHiddenName]。
     */
    const val TRASH_PREFIX = ".trashed"

    /** 小米等 ROM 的回收站目录（在 `DCIM` 下）。它本身以点开头，遍历时会被隐藏规则挡掉 */
    const val GLOBAL_TRASH_DIR = ".globalTrash"

    /** AOSP 写法：`.trashed-<过期时间戳>-<原文件名>` */
    fun isTrashedName(name: String) = name.startsWith(TRASH_PREFIX)

    /**
     * 隐藏文件（`.` 开头）一律不算媒体。
     *
     * 这一条同时兜住两种回收站写法：`.trashed-*`（AOSP）和 `.read.txt`（小米等），
     * 以及 `.nomedia`、`.globalTrash` 这类系统和相册自己的点文件。
     *
     * 用「点开头」而不是「匹配某个前缀」来判断，是因为各家 ROM 的实现不一致 ——
     * 只认 `.trashed-` 的话，删掉的照片会被重新扫回来，表现就是「删了又出现」。
     */
    fun isHiddenName(name: String) = name.startsWith(".")
}

/**
 * 时长写法：`0:32` / `12:05` / `1:02:33`。
 *
 * 网格角标位置很窄，所以分秒不补零，只有分钟及以上才补齐。
 */
internal fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
