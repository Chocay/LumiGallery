package com.chocay.lumigallery.media

import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * MP4 / MOV / 3GP 的容器时间。
 *
 * 视频没有 EXIF。拍摄时间存在 `moov` 下的 `mvhd` box 里，两个字段：
 * creation_time 和 modification_time，单位是「从 1904-01-01 00:00:00 UTC 起的秒数」
 * （Mac epoch，比 Unix epoch 早 2082844800 秒）。
 *
 * 为什么必须改这里：系统媒体库扫描视频时，DATE_TAKEN 就是从这个字段读的。
 * 只改 MediaStore 的话，媒体库一旦重建（重启、插拔卡、清除「媒体存储」数据），
 * 拍摄时间会全部打回原形。文件里的值和库里的值一致才稳。
 *
 * 实现上只做**原地覆盖**：mvhd 的这两个字段是定长（v0 各 4 字节，v1 各 8 字节），
 * seek 到偏移写几个字节就行，文件大小不变，mdat 里的音视频数据一个字节都不动。
 * 不重写文件是有意的 —— 视频动辄几百 MB，重写既慢又可能破坏索引。
 *
 * 这是个纯 JVM 类（只用 RandomAccessFile / java.time），可以在桌面单测里直接验。
 */
object Mp4Time {

    /** 1904-01-01 到 1970-01-01 的秒数 */
    const val MAC_EPOCH_DELTA = 2_082_844_800L

    private const val MAX_U32 = 0xFFFFFFFFL

    /** 1904 基准下 1990-01-01 的秒数。比这更早的值一律当作「没写」——很多编码器写 0 */
    private const val MIN_SANE = MAC_EPOCH_DELTA + 631_152_000L

    /** 2100-01-01，防止读到垃圾字节被当成几百年后的时间 */
    private const val MAX_SANE = MAC_EPOCH_DELTA + 4_102_444_800L

    /** 读出拍摄时间；没有 mvhd、值为 0、或结构损坏时返回 null */
    fun read(path: String): LocalDateTime? = readSeconds(path)?.let(::fromMp4Seconds)

    /**
     * 读出原始秒数（1904 基准）。分开暴露是为了让调用方能区分
     * 「有值但读不出本地时间」和「压根没有」，也方便单测直接比数字。
     */
    fun readSeconds(path: String): Long? = runCatching {
        RandomAccessFile(path, "r").use { raf ->
            val moov = findBox(raf, "moov", 0L, raf.length()) ?: return@use null
            val mvhd = findBox(raf, "mvhd", moov.first, moov.second) ?: return@use null
            raf.seek(mvhd.first)
            val version = raf.readUnsignedByte()
            raf.skipBytes(3)   // flags
            val sec = if (version == 1) raf.readLong() else raf.readInt().toLong() and MAX_U32
            sec.takeIf { it in MIN_SANE..MAX_SANE }
        }
    }.getOrNull()

    /**
     * 写入拍摄时间（creation_time 和 modification_time 一起写，二者不一致没有意义）。
     *
     * @return 失败时带可读原因（找不到 moov、时间超出 v0 能表示的范围等）
     */
    fun write(path: String, dt: LocalDateTime): Result<Unit> = runCatching {
        val target = toMp4Seconds(dt)
        RandomAccessFile(path, "rw").use { raf ->
            val moov = findBox(raf, "moov", 0L, raf.length())
                ?: error("不是 MP4/MOV 容器：找不到 moov")
            val mvhd = findBox(raf, "mvhd", moov.first, moov.second)
                ?: error("这个视频的 moov 里没有 mvhd")
            raf.seek(mvhd.first)
            val version = raf.readUnsignedByte()
            raf.skipBytes(3)
            if (version == 1) {
                raf.writeLong(target)
                raf.writeLong(target)
            } else {
                // v0 的时间字段是无符号 32 位，最大 2040-02-06 左右
                if (target < 0L || target > MAX_U32) {
                    error("时间超出这个视频能表示的范围（2040 年 2 月之前）")
                }
                raf.writeInt(target.toInt())
                raf.writeInt(target.toInt())
            }
        }
        // 和 EXIF 一样，写完回读一遍再算成功
        val back = readSeconds(path)
        if (back != target) {
            val why = if (back == null) "回读为空（可能超出可识别范围）" else "回读 $back"
            error("mvhd 写入未生效：$why，期望 $target")
        }
    }

    fun toMp4Seconds(dt: LocalDateTime): Long =
        dt.atZone(ZoneId.systemDefault()).toInstant().epochSecond + MAC_EPOCH_DELTA

    fun fromMp4Seconds(sec: Long): LocalDateTime =
        LocalDateTime.ofInstant(
            Instant.ofEpochSecond(sec - MAC_EPOCH_DELTA),
            ZoneId.systemDefault()
        )

    // ---------------------------------------------------------------- box 遍历

    /**
     * 在一个范围内按 box 链找指定类型。
     *
     * 每个 box 的头是 `size(4) + type(4)`；size == 1 表示后面还有 8 字节的 largesize，
     * size == 0 表示一直到文件末尾（只会出现在最后一个 box）。
     *
     * @return (内容起始偏移, 内容结束偏移)
     */
    private fun findBox(raf: RandomAccessFile, type: String, from: Long, to: Long): Pair<Long, Long>? {
        val want = type.toByteArray(StandardCharsets.US_ASCII)
        val head = ByteArray(4)
        var pos = from

        while (pos + 8 <= to) {
            raf.seek(pos)
            val size32 = raf.readInt().toLong() and MAX_U32
            raf.readFully(head)

            var header = 8L
            val size: Long = when {
                size32 == 1L -> {
                    val big = raf.readLong()
                    header = 16L
                    big
                }
                size32 == 0L -> to - pos
                else -> size32
            }

            // 结构损坏（size 太小或越界）就停，别在垃圾数据里继续找
            if (size < header || pos + size > to) return null

            if (head.contentEquals(want)) return (pos + header) to (pos + size)
            pos += size
        }
        return null
    }
}
