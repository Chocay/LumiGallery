package com.alpher.phototime

/**
 * 决定一张照片具体要做哪几步写入。
 *
 * 抽成纯函数是因为这里最容易出错：写 EXIF 会顺带把文件 mtime 改成「此刻」，
 * 如果用户没要求改修改时间却没恢复，相册里的修改时间就被悄悄改了。
 */
object WriteDecider {

    data class Step(
        /** 三步都不需要做，直接跳过 */
        val skipEntirely: Boolean,
        /** 真的去写 EXIF（值没变就不写，避免无谓改动、保住 MakerNotes） */
        val writeExif: Boolean,
        /** 想写 EXIF 但格式不支持（HEIC 等），要提示用户 */
        val warnNoExif: Boolean,
        /** 用户指定的修改时间，null 表示不改 */
        val targetMtime: java.time.LocalDateTime?,
        /** 写 EXIF 之后需要把原 mtime 恢复回去 */
        val restoreMtime: Boolean,
        /** 是否更新媒体库 DATE_TAKEN */
        val updateTaken: Boolean,
        /** 是否更新媒体库 DATE_MODIFIED */
        val updateModified: Boolean
    )

    fun decide(item: PhotoItem, t: TargetTimes, gpsProvided: Boolean): Step {
        val needGps = gpsProvided && !item.hasGps
        val exifWanted = t.shot != null
        val exifChanged = exifWanted && (t.shot != item.exifTime || needGps)

        val writeExif = exifChanged && item.writable
        val warnNoExif = exifChanged && !item.writable

        val skipEntirely = !exifChanged && t.modify == null

        // 只有真写了 EXIF 才需要恢复；用户明确要改就写目标值
        val restoreMtime = t.modify == null && writeExif

        return Step(
            skipEntirely = skipEntirely,
            writeExif = writeExif,
            warnNoExif = warnNoExif,
            targetMtime = t.modify,
            restoreMtime = restoreMtime,
            updateTaken = writeExif,
            updateModified = t.modify != null || writeExif
        )
    }
}
