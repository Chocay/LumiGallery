package com.alpher.lumigallery.media

import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.ShootingParams
import com.alpher.lumigallery.model.TimePlan
import com.alpher.lumigallery.model.TimeSource
import com.alpher.lumigallery.model.VisualSig
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 索引缓存的编解码。
 *
 * 这块出错的后果很隐蔽：照片会「少几张」「时间串位」「位置没了」，而且看不出是缓存的锅。
 * 所以往返一次之后逐字段比对，脏数据（制表符/换行/反斜杠/中文）也要覆盖。
 */
class PhotoCacheTest {

    private fun tempFile(name: String, content: String = "x"): File {
        val dir = Files.createTempDirectory("ptf-cache").toFile()
        dir.deleteOnExit()
        return File(dir, name).apply {
            writeText(content)
            deleteOnExit()
        }
    }

    private fun item(
        file: File,
        note: String? = null,
        lat: Double? = 31.23,
        plan: TimePlan = TimePlan.AUTO
    ) = PhotoItem(
        file = file,
        exifTime = LocalDateTime.of(2024, 3, 5, 9, 7, 8),
        mediaModify = LocalDateTime.of(2024, 3, 6, 10, 0),
        hasGps = lat != null,
        guessTime = LocalDateTime.of(2024, 3, 5, 9, 7, 0),
        guessSource = TimeSource.EXIF,
        guessNote = note,
        writable = true,
        plan = plan,
        sizeBytes = 1234L,
        params = ShootingParams(
            make = "Xiaomi",
            model = "14 Pro",
            lens = "23mm",
            software = "HyperOS",
            aperture = "f/1.6",
            shutter = "1/120",
            iso = "ISO 100",
            focal = "23 mm",
            focal35 = "23 mm",
            exposureBias = "0 EV",
            flash = "未闪",
            whiteBalance = "自动",
            metering = "中央重点",
            program = "自动",
            width = 4080,
            height = 3072,
            orientation = 6,
            colorSpace = "sRGB",
            dateOriginal = "2024:03:05 09:07:08",
            offsetOriginal = "+08:00",
            lat = lat,
            lon = if (lat == null) null else 121.47,
            altitude = "43 m",
            gpsSource = "INFERRED_STAY;ACC=120",
            format = "jpg",
            fileSize = 1234L,
            durationMs = 0L
        ),
        isVideo = false,
        isMotionPhoto = true
    )

    @Test
    fun 往返一次字段全部保留() {
        val src = item(tempFile("IMG_0001.jpg"), note = "从文件名推断")
        val decoded = PhotoCache.decode(PhotoCache.encode(listOf(src)))
        assertEquals(1, decoded.size)
        assertEquals(src, decoded.single().item)
        assertEquals(src.file.lastModified(), decoded.single().mtimeMs)
    }

    @Test
    fun 脏字符不会把行拆开() {
        // 说明文字里会有换行/制表符；路径里也可能有反斜杠（Windows 拷来的）
        val src = item(tempFile("中文 名称.jpg"), note = "第一行\n第二行\t制表\\反斜杠")
        val text = PhotoCache.encode(listOf(src))
        // 一条记录仍然只有一行
        assertEquals(2, text.trimEnd('\n').lines().size)
        assertEquals(src, PhotoCache.decode(text).single().item)
    }

    @Test
    fun 空值仍然是空值而不是空串() {
        val src = item(tempFile("no-gps.jpg"), note = null, lat = null)
        val decoded = PhotoCache.decode(PhotoCache.encode(listOf(src))).single().item
        assertNull(decoded.guessNote)
        assertNull(decoded.params.lat)
        assertNull(decoded.params.lon)
        assertEquals("INFERRED_STAY;ACC=120", decoded.params.gpsSource)
        assertFalse(decoded.hasGps)
    }

    @Test
    fun 手动时间方案一起存下来() {
        val plan = TimePlan(
            manual = true,
            shot = LocalDateTime.of(2020, 1, 2, 3, 4, 5),
            modify = LocalDateTime.of(2020, 1, 2, 3, 4, 6),
            modifyFollowsShot = true
        )
        val src = item(tempFile("plan.jpg"), plan = plan)
        val decoded = PhotoCache.decode(PhotoCache.encode(listOf(src))).single().item
        assertEquals(plan, decoded.plan)
    }

    @Test
    fun 多条按顺序回来() {
        val list = listOf(
            item(tempFile("a.jpg")),
            item(tempFile("b.jpg"), lat = null),
            item(tempFile("c.mp4"))
        )
        val decoded = PhotoCache.decode(PhotoCache.encode(list))
        assertEquals(list.map { it.path }, decoded.map { it.item.path })
    }

    @Test
    fun 空清单与坏文件都不会崩() {
        assertEquals(0, PhotoCache.decode(PhotoCache.encode(emptyList())).size)
        assertEquals(0, PhotoCache.decode("").size)
        assertEquals(0, PhotoCache.decode("完全不是缓存").size)
        // 版本头不对（以后改了格式）：整份丢弃，重新扫一遍，不猜
        assertEquals(0, PhotoCache.decode("photoindex0\nwhatever\n").size)
        // 少列的行：解析成默认值，不整份丢
        // 手工拼一行（列不全）：解析成默认值，不整份丢。
        // 注意别塞带反斜杠的绝对路径 —— TSV 里 `\t` 是转义序列，手写没转义会被当成制表符
        val short = PhotoCache.decode("photoindex5\nx.jpg\t123\t\n")
        assertEquals(1, short.size)
        assertEquals("x.jpg", File(short.single().item.path).name)
        assertNull(short.single().item.visualSig)
    }

    @Test
    fun 视觉指纹往返保留且兼容高位有符号Long() {
        val sig = VisualSig(
            dHash = 0xFEDCBA9876543210uL.toLong(),
            colorSig = 0x8001020304050607uL.toLong()
        )
        val src = item(tempFile("vis.jpg")).copy(visualSig = sig)
        val decoded = PhotoCache.decode(PhotoCache.encode(listOf(src))).single().item
        assertEquals(sig, decoded.visualSig)
    }

    @Test
    fun 动图标记往返保留且旧缓存自动识别Gif() {
        val animWebp = item(tempFile("sticker.webp")).copy(isMotionPhoto = false, isAnimated = true)
        val decoded = PhotoCache.decode(PhotoCache.encode(listOf(animWebp))).single().item
        assertTrue(decoded.isAnimated)

        // 旧缓存行缺少尾部 isAnimated 列时，.gif 文件自动兜底识别为动图
        val legacyGif = PhotoCache.decode("photoindex5\nfunny.gif\t123\t\n").single().item
        assertTrue(legacyGif.isAnimated)
        val legacyJpg = PhotoCache.decode("photoindex5\nstill.jpg\t123\t\n").single().item
        assertFalse(legacyJpg.isAnimated)
    }

    @Test
    fun 编解码自动按路径去重防止重复Key闪退() {
        val f = tempFile("IMG_20261201_120018.jpg")
        val first = item(f, note = "旧记录")
        val second = item(f, note = "新记录")
        val encoded = PhotoCache.encode(listOf(first, second))
        assertEquals(2, encoded.trimEnd('\n').lines().size)
        val decoded = PhotoCache.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals("新记录", decoded.single().item.guessNote)

        // 即使磁盘上已有历史重复行，decode 也能自愈去重并保留最后一条
        val dupPath = "/storage/emulated/0/Pictures/QQ/IMG_20261201_120018.jpg"
        val dupRaw = "photoindex5\n$dupPath\t100\t\n$dupPath\t200\t\n"
        val healed = PhotoCache.decode(dupRaw)
        assertEquals(1, healed.size)
        assertEquals(200L, healed.single().mtimeMs)
    }
}
