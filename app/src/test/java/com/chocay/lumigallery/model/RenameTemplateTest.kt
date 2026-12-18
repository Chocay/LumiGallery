package com.chocay.lumigallery.model

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 重命名模板。
 *
 * 这一块必须纯函数化：一次批量改名动几十上百个文件，改错了名字就找不回来了，
 * 所以每条规则都在这里钉死，UI 只负责收集字符串和显示预览。
 */
class RenameTemplateTest {

    private val t: LocalDateTime = LocalDateTime.of(2024, 3, 5, 9, 7, 8)

    @Test
    fun default_template_gives_img_ymd_hms() {
        assertEquals("IMG_20240305_090708", RenameTemplate.format(RenameTemplate.DEFAULT, t))
    }

    @Test
    fun lowercase_mm_means_month_not_minute() {
        // 用户写 yyyy-mm-dd 心里想的是月，Java 里 m 是分钟 —— 照搬会得到 2024-00-05
        assertEquals("2024-03-05", RenameTemplate.format("yyyy-mm-dd", t))
        assertEquals("2024-03-05", RenameTemplate.format("yyyy-MM-dd", t))
    }

    @Test
    fun mm_after_hour_means_minute() {
        // 第一个 HH 之前的 m 是月，之后的是分钟
        assertEquals("2024-03-05 09-07-08", RenameTemplate.format("yyyy-MM-dd HH:mm:ss", t))
        assertEquals("03-05_09-07", RenameTemplate.format("MM-dd_HH:mm", t))
    }

    @Test
    fun text_prefix_is_kept_literally() {
        // IMG 里的 M 不能被当成月份字段
        assertEquals("IMG_20240305", RenameTemplate.format("IMG_yyyyMMdd", t))
        // 英文单词里的 h/s 同理
        assertEquals("PHOTO_20240305", RenameTemplate.format("PHOTO_yyyyMMdd", t))
        assertEquals("Screenshot_20240305", RenameTemplate.format("Screenshot_yyyyMMdd", t))
    }

    @Test
    fun chinese_literals_work() {
        assertEquals("拍照_2024年03月05日", RenameTemplate.format("拍照_yyyy年MM月dd日", t))
        assertEquals("2024年3月5日", RenameTemplate.format("yyyy年M月d日", t))
    }

    @Test
    fun short_forms_and_padding() {
        assertEquals("24-03-05", RenameTemplate.format("yy-MM-dd", t))
        assertEquals("2024-3-5", RenameTemplate.format("y-M-d", t))
        assertEquals("9-7-8", RenameTemplate.format("H-m-s", t))
    }

    @Test
    fun colon_is_replaced_so_the_name_can_be_written() {
        // Android 共享存储 / FAT32 上冒号不合法，换成横线还能看出是时分秒
        assertEquals("09-07-08", RenameTemplate.format("HH:mm:ss", t))
        assertEquals("a_b", RenameTemplate.sanitize("a?b"))
    }

    @Test
    fun template_without_any_field_is_rejected() {
        assertNull(RenameTemplate.format("", t))
        assertNull(RenameTemplate.format("   ", t))
        assertNull(RenameTemplate.format("重命名", t))
        assertNotNull(RenameTemplate.parse("重命名").exceptionOrNull())
    }

    @Test
    fun path_separator_is_rejected() {
        assertTrue(RenameTemplate.parse("2024/03/05").isFailure)
        assertTrue(RenameTemplate.parse("a\\b_yyyy").isFailure)
    }

    // ---------------------------------------------------------- 重名后缀

    @Test
    fun duplicate_names_start_at_001() {
        // 第一张就叫原名，撞了默认从 _001 开始（3 位补零）
        val taken = mutableSetOf("IMG_20240305_090708.jpg")
        val first = RenameTemplate.uniqueName("IMG_20240305_090708", "jpg") { it in taken }
        assertEquals("IMG_20240305_090708_001.jpg", first)

        taken.add(first)
        val second = RenameTemplate.uniqueName("IMG_20240305_090708", "jpg") { it in taken }
        assertEquals("IMG_20240305_090708_002.jpg", second)
    }

    @Test
    fun free_name_is_used_as_is() {
        assertEquals(
            "IMG_20240305_090708.jpg",
            RenameTemplate.uniqueName("IMG_20240305_090708", "jpg") { false }
        )
    }

    @Test
    fun suffix_keeps_counting_past_99() {
        val taken = HashSet<String>()
        taken.add("a.jpg")
        (1..99).forEach { taken.add("a_${it.toString().padStart(3, '0')}.jpg") }
        val got = RenameTemplate.uniqueName("a", "jpg") { it in taken }
        assertEquals("a_100.jpg", got)
    }

    @Test
    fun empty_base_falls_back_so_the_file_is_not_hidden() {
        // 洗成空串时如果直接拼扩展名，会变成 ".jpg" —— Android 上是隐藏文件
        assertEquals("IMG.jpg", RenameTemplate.uniqueName("", "jpg") { false })
    }

    @Test
    fun extension_is_optional() {
        assertEquals("abc", RenameTemplate.withExt("abc", ""))
        assertEquals("abc.mp4", RenameTemplate.withExt("abc", "mp4"))
    }

    // ------------------------------------------------------------ 扩展名只留一个

    @Test
    fun extension_from_the_template_is_stripped_before_appending() {
        // 用户把模板写成完整文件名（IMG_yyyyMMdd_HHmmss.3gp）时，主干已经带了扩展名，
        // 再拼一次真实扩展名就成了 `.3gp.mp4` / `.3gp.3gp` —— 相册和播放器都会认不出格式
        assertEquals(
            "IMG_20240305_090708.3gp",
            RenameTemplate.uniqueName("IMG_20240305_090708.3gp", "3gp") { false }
        )
        assertEquals(
            "IMG_20240305_090708.mp4",
            RenameTemplate.uniqueName("IMG_20240305_090708.mp4", "mp4") { false }
        )
    }

    @Test
    fun the_real_extension_always_wins() {
        // 模板里写了 .mp4 但文件其实是 3gp：以文件为准，不能把格式改成 mp4
        assertEquals("VID_20240305.3gp", RenameTemplate.uniqueName("VID_20240305.mp4", "3gp") { false })
        assertEquals("IMG_20240305.jpg", RenameTemplate.uniqueName("IMG_20240305.MP4", "jpg") { false })
    }

    @Test
    fun dotted_dates_are_not_mistaken_for_extensions() {
        // `.05` 不是媒体扩展名，不能被剥掉，否则 2024.03.05 会变成 2024.03
        assertEquals("2024.03.05.jpg", RenameTemplate.uniqueName("2024.03.05", "jpg") { false })
        assertEquals("IMG_2024.03.05_09.07.08.jpg", RenameTemplate.uniqueName(
            "IMG_2024.03.05_09.07.08", "jpg"
        ) { false })
    }

    @Test
    fun strip_known_ext_handles_the_edges() {
        // 与真实扩展名相同（含大小写不同）
        assertEquals("abc", RenameTemplate.stripKnownExt("abc.3gp", "3gp"))
        assertEquals("abc", RenameTemplate.stripKnownExt("abc.3GP", "3gp"))
        // 已知的其它媒体格式
        assertEquals("abc", RenameTemplate.stripKnownExt("abc.mov", "jpg"))
        // 不是扩展名的尾巴：点分日期、纯数字、含空格
        assertEquals("abc.05", RenameTemplate.stripKnownExt("abc.05", "jpg"))
        assertEquals("abc.", RenameTemplate.stripKnownExt("abc.", "jpg"))
        // `.jpg` 这种隐藏文件形态先不动，交给空主干兜底
        assertEquals(".jpg", RenameTemplate.stripKnownExt(".jpg", "jpg"))
        // 没有点
        assertEquals("abc", RenameTemplate.stripKnownExt("abc", "jpg"))
    }

    @Test
    fun dedup_suffix_goes_before_the_single_extension() {
        // 去重也要落在唯一的扩展名之前，不能出 `IMG_001.3gp.3gp`
        val taken = setOf("img_20240305.3gp")
        assertEquals("IMG_20240305_001.3gp", RenameTemplate.uniqueName("IMG_20240305.3gp", "3gp") {
            it.lowercase() in taken
        })
    }

    @Test
    fun every_container_keeps_its_own_extension_end_to_end() {
        // 走一遍真实链路：模板 → 主干 → 拼回文件本来的扩展名。
        // 3gp / mov / webp / heic 都不能被换成 mp4 / jpg
        val ts = LocalDateTime.of(2024, 3, 5, 9, 7, 8)
        val base = RenameTemplate.format(RenameTemplate.DEFAULT, ts)!!
        listOf("3gp", "3gpp", "mp4", "mov", "m4v", "jpg", "webp", "heic").forEach { ext ->
            val name = RenameTemplate.uniqueName(base, ext) { false }
            assertEquals("扩展名必须原样保留：$ext", ext, name.substringAfterLast('.'))
            assertEquals("IMG_20240305_090708.$ext", name)
        }
    }

    @Test
    fun parsed_segments_expose_whether_template_is_usable() {
        val p = RenameTemplate.parse("IMG_yyyy").getOrThrow()
        assertTrue(p.hasField)
        // 整串没有一个时间字段就不能用（否则所有文件会挤成同一个名字）
        assertTrue(RenameTemplate.parse("IMG").isFailure)
    }

    // ------------------------------------------------------------ 视频换前缀

    @Test
    fun video_variant_swaps_the_img_prefix() {
        // 一套模板填一次，视频自动变成 VID_ —— 混着照片和视频批量改名时不会撞名也不会混在一起
        val v = RenameTemplate.videoVariant(RenameTemplate.DEFAULT)
        assertEquals("VID_yyyyMMdd_HHmmss", v)
        val ts = LocalDateTime.of(2024, 3, 5, 9, 7, 8)
        assertEquals("IMG_20240305_090708", RenameTemplate.format(RenameTemplate.DEFAULT, ts))
        assertEquals("VID_20240305_090708", RenameTemplate.format(v, ts))
    }

    @Test
    fun video_variant_keeps_the_case_style() {
        assertEquals("vid_yyyyMMdd", RenameTemplate.videoVariant("img_yyyyMMdd"))
        assertEquals("Vid_yyyyMMdd", RenameTemplate.videoVariant("Img_yyyyMMdd"))
    }

    @Test
    fun other_photo_prefixes_are_mapped_too() {
        assertEquals("VIDEO_yyyy", RenameTemplate.videoVariant("PHOTO_yyyy"))
        assertEquals("Video_yyyy", RenameTemplate.videoVariant("Photo_yyyy"))
        assertEquals("video_yyyy", RenameTemplate.videoVariant("image_yyyy"))
        assertEquals("VID_yyyy", RenameTemplate.videoVariant("DSC_yyyy"))
    }

    @Test
    fun unknown_prefix_is_left_alone() {
        // 不擅自改用户写的模板：截图、中文、纯日期都保持原样
        assertEquals("Screenshot_yyyyMMdd", RenameTemplate.videoVariant("Screenshot_yyyyMMdd"))
        assertEquals("拍照_yyyyMMdd", RenameTemplate.videoVariant("拍照_yyyyMMdd"))
        assertEquals("yyyy-MM-dd", RenameTemplate.videoVariant("yyyy-MM-dd"))
        assertEquals("yyyyMMdd_HHmmss_照片", RenameTemplate.videoVariant("yyyyMMdd_HHmmss_照片"))
    }

    @Test
    fun prefix_not_at_the_head_is_not_touched() {
        // 只看第一个时间字段之前的那段字面量；末尾的 IMG 不是前缀
        assertEquals("yyyy_IMG", RenameTemplate.videoVariant("yyyy_IMG"))
        assertEquals("yyyy-MM-dd_IMG", RenameTemplate.videoVariant("yyyy-MM-dd_IMG"))
    }

    @Test
    fun video_variant_of_invalid_template_is_the_template_itself() {
        // 解析不了就原样返回，让上层继续用照片那套（错误由 parse 报给用户）
        assertEquals("", RenameTemplate.videoVariant(""))
        assertEquals("IMG", RenameTemplate.videoVariant("IMG"))
    }

    @Test
    fun every_preset_can_produce_a_distinct_video_name() {
        // 预设都带 IMG_ 前缀，视频才能自动分开；否则用户挑一个预设就等于放弃了分开命名
        RenameTemplate.PRESETS.forEach { p ->
            val v = RenameTemplate.videoVariant(p)
            assertTrue("预设 $p 应该能换成视频前缀", v != p && v.startsWith("VID_"))
        }
    }

    @Test
    fun only_two_presets_are_offered() {
        // 只留「紧凑」和「全横线」两种：选项一多，用户还得先比较哪个好看
        assertEquals(
            listOf("IMG_yyyyMMdd_HHmmss", "IMG_yyyy-MM-dd-HH-mm-ss"),
            RenameTemplate.PRESETS
        )
        // 两种都能解析，且都带扩展名之外的完整时间
        RenameTemplate.PRESETS.forEach { assertTrue(RenameTemplate.parse(it).isSuccess) }
    }

    @Test
    fun preview_picks_one_sample_per_distinct_prefix_and_media_kind() {
        data class Entry(val name: String, val kind: Int) // 0=photo, 1=motion, 2=video
        val items = listOf(
            Entry("IMG_20240101_0001.jpg", 0),
            Entry("IMG_20240101_0002.jpg", 0),
            Entry("IMG_20240101_0003.jpg", 0),
            Entry("MVIMG_20240101_0004.jpg", 1),
            Entry("MVIMG_20240101_0005.jpg", 1),
            Entry("VID_20240101_0006.mp4", 2),
            Entry("Screenshot_20240101_0007.png", 0)
        )
        val picked = RenameTemplate.pickPreviewByPrefix(items, nameOf = { it.name }, kindOf = { it.kind })
        assertEquals(
            listOf("IMG_20240101_0001.jpg", "MVIMG_20240101_0004.jpg", "VID_20240101_0006.mp4", "Screenshot_20240101_0007.png"),
            picked.map { it.name }
        )

        // 只有一种前缀时至多保留两条对照
        val single = listOf(
            Entry("IMG_20240101_0001.jpg", 0),
            Entry("IMG_20240101_0002.jpg", 0),
            Entry("IMG_20240101_0003.jpg", 0)
        )
        assertEquals(
            listOf("IMG_20240101_0001.jpg", "IMG_20240101_0002.jpg"),
            RenameTemplate.pickPreviewByPrefix(single, nameOf = { it.name }, kindOf = { it.kind }).map { it.name }
        )
    }

    @Test
    fun next_unique_name_appends_after_max_sequence_without_filling_gaps() {
        val taken = mutableSetOf("img_20240305_001.jpg", "img_20240305_003.jpg")
        val a = RenameTemplate.nextUniqueName("IMG_20240305", "jpg", taken)
        taken.add(a.lowercase())
        val b = RenameTemplate.nextUniqueName("IMG_20240305", "jpg", taken)
        taken.add(b.lowercase())
        val c = RenameTemplate.nextUniqueName("IMG_20240305", "jpg", taken)

        assertEquals("IMG_20240305_004.jpg", a)
        assertEquals("IMG_20240305_005.jpg", b)
        assertEquals("IMG_20240305_006.jpg", c)
    }

    @Test
    fun next_unique_name_starts_bare_when_no_existing_matches() {
        val taken = mutableSetOf("other.jpg")
        val a = RenameTemplate.nextUniqueName("IMG_20240305", "jpg", taken)
        taken.add(a.lowercase())
        val b = RenameTemplate.nextUniqueName("IMG_20240305", "jpg", taken)

        assertEquals("IMG_20240305.jpg", a)
        assertEquals("IMG_20240305_001.jpg", b)
    }

    @Test
    fun next_unique_name_preserves_selection_order_across_different_extensions() {
        val taken = mutableSetOf<String>()
        val first = RenameTemplate.nextUniqueName("IMG_20240305_120000", "png", taken)
        taken.add(first.lowercase())
        val second = RenameTemplate.nextUniqueName("IMG_20240305_120000", "jpg", taken)
        taken.add(second.lowercase())
        val third = RenameTemplate.nextUniqueName("IMG_20240305_120000", "heic", taken)

        assertEquals("IMG_20240305_120000.png", first)
        assertEquals("IMG_20240305_120000_001.jpg", second)
        assertEquals("IMG_20240305_120000_002.heic", third)
        assertTrue(first.compareTo(second, ignoreCase = true) < 0)
        assertTrue(second.compareTo(third, ignoreCase = true) < 0)
    }
}
