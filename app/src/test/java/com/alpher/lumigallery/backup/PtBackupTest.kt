package com.alpher.lumigallery.backup

import java.time.LocalDateTime
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 备份串的编解码。
 *
 * 这份格式必须能被单测锁住：它写在**用户的照片文件里**，一旦解析写错，
 * 以后就再也读不回来了（而且现场只有一个不可调试的文件）。
 */
class PtBackupTest {

    private fun sample() = PtBackup.Data(
        name = "IMG_20260518_091233 (1).jpg",
        shot = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
        mtime = 1_715_991_153_000L,
        lat = 29.6741,
        lon = 106.7846,
        altitude = 1286.4,
        gpsMarker = "MANUAL_PICK",
        savedAt = 1_732_000_000_000L,
        // 三个字段故意不一致：分开存的意义就在这里
        shotOriginal = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
        shotDigitized = LocalDateTime.of(2026, 5, 18, 9, 12, 40),
        shotDateTime = LocalDateTime.of(2026, 5, 18, 9, 13, 2),
        perTagTimes = true,
        // 异地拍的：+09:00，和手机当前时区（+08:00）不一样，必须原样存下来
        offsetOriginal = "+09:00",
        offsetDigitized = "+09:00",
        offsetDateTime = "+09:00",
        offsetsStored = true
    )

    @Test
    fun round_trip_keeps_every_field() {
        val d = sample()
        val back = PtBackup.decode(PtBackup.encode(d))
        assertEquals(d, back)
    }

    @Test
    fun payload_is_pure_ascii() {
        // 中文文件名必须被编码掉：UserComment 的字符集前缀各家实现不一致
        val payload = PtBackup.encode(sample())
        assertTrue(payload.startsWith("PTF1:"))
        assertTrue(payload.all { it.code in 32..126 })
    }

    @Test
    fun photo_without_time_or_gps_is_fine() {
        val d = PtBackup.Data(
            name = "截图.png",
            shot = null,
            mtime = 0L,
            lat = null,
            lon = null,
            altitude = null,
            gpsMarker = null,
            savedAt = 0L,
            perTagTimes = true
        )
        val back = PtBackup.decode(PtBackup.encode(d))!!
        assertNull(back.shot)
        assertNull(back.shotOriginal)
        assertNull(back.shotDigitized)
        assertNull(back.shotDateTime)
        assertFalse(back.hasGps)
        assertEquals("截图.png", back.name)
    }

    @Test
    fun three_time_tags_are_kept_separately() {
        // 有的相机/修图软件只写 DateTime 或 DateTimeDigitized，恢复时不能互相顶替
        val d = PtBackup.Data(
            name = "a.jpg",
            shot = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
            mtime = 1L,
            lat = null,
            lon = null,
            altitude = null,
            gpsMarker = null,
            savedAt = 1L,
            shotOriginal = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
            shotDigitized = null,
            shotDateTime = LocalDateTime.of(2026, 5, 18, 9, 13, 2),
            perTagTimes = true
        )
        val back = PtBackup.decode(PtBackup.encode(d))!!
        assertEquals(d.shotOriginal, back.shotOriginal)
        assertNull(back.shotDigitized)
        assertEquals(d.shotDateTime, back.shotDateTime)
        assertTrue(back.perTagTimes)
    }

    @Test
    fun legacy_v1_payload_still_decodes() {
        // 老版本只写了一个 shot 字段；升级后必须还能读出来，否则用户照片里的备份白存
        val body = "v=1\nname=old.jpg\nshot=2026-05-18 09:12:33\nmtime=1000\nsaved=2000"
        val payload = "PTF1:" + Base64.getEncoder()
            .encodeToString(body.toByteArray(Charsets.UTF_8))
        val d = PtBackup.decode(payload)!!
        assertEquals("old.jpg", d.name)
        assertEquals(LocalDateTime.of(2026, 5, 18, 9, 12, 33), d.shot)
        assertFalse(d.perTagTimes)
        assertNull(d.shotOriginal)
        assertFalse(d.offsetsStored)
    }

    @Test
    fun legacy_v2_payload_keeps_per_tag_times_but_has_no_offsets() {
        // v2 只分了 tag、没记时区：必须仍然按 tag 恢复，时区这一项退回"按手机时区重算"
        val body = "v=2\nfmt=2\nname=a.jpg\n" +
            "shotOrig=2026-05-18 09:12:33\nshotFull=2026-05-18 09:13:02\nmtime=1\nsaved=2"
        val payload = "PTF1:" + Base64.getEncoder()
            .encodeToString(body.toByteArray(Charsets.UTF_8))
        val d = PtBackup.decode(payload)!!
        assertTrue(d.perTagTimes)
        assertFalse(d.offsetsStored)
        assertEquals(LocalDateTime.of(2026, 5, 18, 9, 12, 33), d.shotOriginal)
        assertNull(d.shotDigitized)
        assertEquals(LocalDateTime.of(2026, 5, 18, 9, 13, 2), d.shotDateTime)
        assertNull(d.offsetOriginal)
    }

    @Test
    fun time_zone_offsets_survive_the_round_trip() {
        // 时区串里带 + 号：不转义的话 URLDecoder 会把它解成空格
        val d = sample()
        val back = PtBackup.decode(PtBackup.encode(d))!!
        assertEquals("+09:00", back.offsetOriginal)
        assertEquals("+09:00", back.offsetDigitized)
        assertEquals("+09:00", back.offsetDateTime)
        assertTrue(back.offsetsStored)
    }

    @Test
    fun negative_and_missing_offsets_are_handled() {
        val d = PtBackup.Data(
            name = "w.jpg",
            shot = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
            mtime = 1L,
            lat = null,
            lon = null,
            altitude = null,
            gpsMarker = null,
            savedAt = 1L,
            shotOriginal = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
            perTagTimes = true,
            offsetOriginal = "-03:30",   // 负偏移、半小时时区
            offsetDigitized = null,      // 原图这个 tag 本来就没有偏移
            offsetDateTime = "+00:00",
            offsetsStored = true
        )
        val back = PtBackup.decode(PtBackup.encode(d))!!
        assertEquals("-03:30", back.offsetOriginal)
        assertNull(back.offsetDigitized)
        assertEquals("+00:00", back.offsetDateTime)
    }

    @Test
    fun foreign_or_broken_comments_are_ignored() {
        assertNull(PtBackup.decode(null))
        assertNull(PtBackup.decode(""))
        // 别的软件写的普通备注
        assertNull(PtBackup.decode("ASCII\u0000\u0000\u0000hello world"))
        // 前缀对但 base64 坏了
        assertNull(PtBackup.decode("PTF1:not-base64!!"))
        // 没有 name 字段
        val noName = Base64.getEncoder()
            .encodeToString("v=1\nmtime=1".toByteArray(Charsets.UTF_8))
        assertNull(PtBackup.decode("PTF1:$noName"))
    }

    @Test
    fun unknown_version_is_rejected() {
        // 将来再升级（v=9）时，现在这一版必须老实当作「没有备份」
        val future = Base64.getEncoder()
            .encodeToString("v=9\nname=a.jpg\nmtime=1".toByteArray(Charsets.UTF_8))
        assertNull(PtBackup.decode("PTF1:$future"))
    }

    @Test
    fun charset_prefix_and_quotes_from_exif_are_tolerated() {
        val payload = PtBackup.encode(sample())
        val back = PtBackup.decode("ASCII\u0000\u0000\u0000$payload")
        assertEquals(sample(), back)
        val quoted = PtBackup.decode("\"$payload\"")
        assertEquals(sample(), quoted)
    }

    @Test
    fun comments_round_trip_with_backup_and_alone() {
        val comments = listOf(
            PtBackup.CommentEntry(time = "2026-11-26 15:00", text = "海边落日，风很大\n第二行备注=100%"),
            PtBackup.CommentEntry(time = "2026-11-26 15:12", text = "补充：Sony A7M4 实拍")
        )
        // 1) 仅有评论（无备份）统一用 PTF1: 前缀，但不应被 decode() 当成有元数据备份
        val commentsOnly = PtBackup.encodeCommentsOnly(comments)!!
        assertTrue(commentsOnly.startsWith("PTF1:"))
        assertNull(PtBackup.decode(commentsOnly))
        assertEquals(comments, PtBackup.decodeComments(commentsOnly))

        // 兼容读取历史 PTC1: 纯评论串
        val legacyPtc = "PTC1:" + commentsOnly.removePrefix("PTF1:")
        assertNull(PtBackup.decode(legacyPtc))
        assertEquals(comments, PtBackup.decodeComments(legacyPtc))

        // 2) 带评论的备份编解码完整保留两套数据，且追加/修改评论不丢原备份
        val updated = PtBackup.updateCommentsInPayload(PtBackup.encode(sample()), comments)!!
        assertEquals(sample().copy(comments = comments), PtBackup.decode(updated))
        assertEquals(comments, PtBackup.decodeComments(updated))

        // 3) 清空评论后备份仍在；仅清纯评论则返回 null
        val clearedBackup = PtBackup.updateCommentsInPayload(updated, emptyList())!!
        assertEquals(sample(), PtBackup.decode(clearedBackup))
        assertEquals(emptyList<PtBackup.CommentEntry>(), PtBackup.decodeComments(clearedBackup))
        assertNull(PtBackup.updateCommentsInPayload(commentsOnly, emptyList()))
    }

    @Test
    fun onlyLocationChanged_detects_exact_match_and_any_other_diff() {
        val noGpsBackup = sample().copy(lat = null, lon = null, altitude = null, gpsMarker = null)
        val matchingSnap = PtBackup.Snapshot(
            name = noGpsBackup.name,
            shot = noGpsBackup.shot,
            mtime = noGpsBackup.mtime + 1500L, // 2 秒 FAT32 容差内视为未变
            shotOriginal = noGpsBackup.shotOriginal,
            shotDigitized = noGpsBackup.shotDigitized,
            shotDateTime = noGpsBackup.shotDateTime,
            offsetOriginal = noGpsBackup.offsetOriginal,
            offsetDigitized = noGpsBackup.offsetDigitized,
            offsetDateTime = noGpsBackup.offsetDateTime
        )
        assertTrue(PtBackup.onlyLocationChanged(noGpsBackup, matchingSnap))

        // 原图本身自带位置时，清位置会偏离原图，不能清掉备份
        assertFalse(PtBackup.onlyLocationChanged(sample(), matchingSnap))

        // 文件名、拍摄时间、时区或修改时间任一项变过，都不能清掉备份
        assertFalse(PtBackup.onlyLocationChanged(noGpsBackup, matchingSnap.copy(name = "RENAMED.jpg")))
        assertFalse(
            PtBackup.onlyLocationChanged(
                noGpsBackup,
                matchingSnap.copy(shotOriginal = noGpsBackup.shotOriginal!!.plusSeconds(1))
            )
        )
        assertFalse(PtBackup.onlyLocationChanged(noGpsBackup, matchingSnap.copy(offsetOriginal = "+08:00")))
        assertFalse(PtBackup.onlyLocationChanged(noGpsBackup, matchingSnap.copy(mtime = noGpsBackup.mtime + 5000L)))
    }

    private fun testSnap(mtime: Long = 1_715_991_153_000L) = PtBackup.Snapshot(
        name = "IMG_0001.jpg",
        shot = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
        mtime = mtime,
        shotOriginal = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
        shotDigitized = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
        shotDateTime = LocalDateTime.of(2026, 5, 18, 9, 12, 33),
        offsetOriginal = "+08:00",
        offsetDigitized = "+08:00",
        offsetDateTime = "+08:00"
    )

    @Test
    fun prepare_from_photo_without_gps_keeps_backup_location_and_altitude_empty() {
        val keep = PtBackup.prepareFromSnapshot(
            snap = testSnap(),
            raw = null,
            lat = null,
            lon = null,
            altitude = 12.0,
            rawGpsMarker = "GPS"
        )!!
        val backedUp = PtBackup.decode(keep)!!
        assertFalse(backedUp.hasGps)
        assertNull(backedUp.lat)
        assertNull(backedUp.lon)
        assertNull(backedUp.altitude)
        assertNull(backedUp.gpsMarker)

        // (0, 0) 无效坐标同样不得当作有效位置写进备份
        val zeroKeep = PtBackup.prepareFromSnapshot(
            snap = testSnap(),
            raw = null,
            lat = 0.0,
            lon = 0.0,
            altitude = 0.0,
            rawGpsMarker = "GPS"
        )!!
        val zeroData = PtBackup.decode(zeroKeep)!!
        assertFalse(zeroData.hasGps)
        assertNull(zeroData.lat)
        assertNull(zeroData.lon)
        assertNull(zeroData.altitude)
        assertNull(zeroData.gpsMarker)
    }

    @Test
    fun prepare_never_backs_up_app_written_location() {
        assertTrue(PtBackup.isAppWrittenGpsMarker("MANUAL_PICK"))
        assertTrue(PtBackup.isAppWrittenGpsMarker("ASCII\u0000\u0000\u0000INFERRED_STAY;ACC=30"))
        assertFalse(PtBackup.isAppWrittenGpsMarker("GPS"))
        assertFalse(PtBackup.isAppWrittenGpsMarker("NETWORK"))
        assertFalse(PtBackup.isAppWrittenGpsMarker(null))

        val keep = PtBackup.prepareFromSnapshot(
            snap = testSnap(),
            raw = null,
            lat = 31.2304,
            lon = 121.4737,
            altitude = 10.0,
            rawGpsMarker = "ASCII\u0000\u0000\u0000INFERRED_STAY;ACC=30"
        )!!
        val data = PtBackup.decode(keep)!!
        assertFalse(data.hasGps)
        assertNull(data.lat)
        assertNull(data.lon)
        assertNull(data.altitude)
        assertNull(data.gpsMarker)
    }

    @Test
    fun prepare_keeps_original_camera_gps_and_marker() {
        val keep = PtBackup.prepareFromSnapshot(
            snap = testSnap(),
            raw = null,
            lat = 39.9042,
            lon = 116.4074,
            altitude = 52.5,
            rawGpsMarker = "GPS"
        )!!
        val data = PtBackup.decode(keep)!!
        assertTrue(data.hasGps)
        assertEquals(39.9042, data.lat!!, 1e-6)
        assertEquals(116.4074, data.lon!!, 1e-6)
        assertEquals(52.5, data.altitude!!, 1e-6)
        assertEquals("GPS", data.gpsMarker)
    }

    @Test
    fun clearGps_without_existing_backup_never_saves_added_location_as_backup() {
        val snap = testSnap()
        val commentOnly = PtBackup.encodeCommentsOnly(
            listOf(PtBackup.CommentEntry("2026-11-27 01:20", "海边备注"))
        )
        // 无备份时清位置，既不覆盖原有评论，也绝不把待清除的位置写进备份
        assertEquals(
            PtBackup.ClearGpsUserCommentPlan(replacement = null, clearTag = false),
            PtBackup.planForClearGpsFromSnapshot(snap, raw = null)
        )
        assertEquals(
            PtBackup.ClearGpsUserCommentPlan(replacement = null, clearTag = false),
            PtBackup.planForClearGpsFromSnapshot(snap, raw = commentOnly)
        )
    }

    @Test
    fun clearGps_when_only_location_changed_drops_backup_and_preserves_comments() {
        val snap = testSnap()
        val commentOnly = PtBackup.encodeCommentsOnly(
            listOf(PtBackup.CommentEntry("2026-11-27 01:20", "海边备注"))
        )
        val keep = PtBackup.prepareFromSnapshot(
            snap = snap,
            raw = commentOnly,
            lat = null,
            lon = null,
            altitude = null,
            rawGpsMarker = null
        )!!
        val prepared = PtBackup.decode(keep)!!
        assertFalse(prepared.hasGps)
        assertEquals(1, prepared.comments.size)

        // 若此前无评论，清位置后完全恢复原状 → 直接删除 UserComment 标签
        val bareKeep = PtBackup.prepareFromSnapshot(snap, null, null, null, null, null)!!
        assertEquals(
            PtBackup.ClearGpsUserCommentPlan(replacement = null, clearTag = true),
            PtBackup.planForClearGpsFromSnapshot(snap, raw = bareKeep)
        )

        // 若此前带评论，清位置后剥离元数据备份字段并保留纯评论载体
        val plan = PtBackup.planForClearGpsFromSnapshot(snap, raw = keep)
        assertFalse(plan.clearTag)
        assertNull(PtBackup.decode(plan.replacement))
        val remainingComments = PtBackup.decodeComments(plan.replacement)
        assertEquals(1, remainingComments.size)
        assertEquals("海边备注", remainingComments[0].text)
    }

    @Test
    fun canRestoreOriginalLocation_requires_backup_gps_and_difference() {
        val snap = testSnap()
        val withOrigGps = PtBackup.prepareFromSnapshot(
            snap = snap,
            raw = null,
            lat = 39.9042,
            lon = 116.4074,
            altitude = 52.5,
            rawGpsMarker = "GPS"
        )!!
        val backup = PtBackup.decode(withOrigGps)!!

        // 位置与来源均未变 → 不显示「还原位置」
        assertFalse(
            PtBackup.canRestoreOriginalLocation(
                backup = backup,
                curLat = 39.9042,
                curLon = 116.4074,
                curGpsMarker = "GPS"
            )
        )
        // 修改了坐标 → 允许「还原位置」
        assertTrue(
            PtBackup.canRestoreOriginalLocation(
                backup = backup,
                curLat = 39.9100,
                curLon = 116.4100,
                curGpsMarker = "MANUAL_PICK"
            )
        )
        // 原坐标被本应用覆写（哪怕落在 1m 内）→ 允许「还原位置」
        assertTrue(
            PtBackup.canRestoreOriginalLocation(
                backup = backup,
                curLat = 39.9042,
                curLon = 116.4074,
                curGpsMarker = "ASCII\u0000\u0000\u0000MANUAL_PICK"
            )
        )
        // 原图无坐标的备份 → 不提供「还原位置」
        assertFalse(
            PtBackup.canRestoreOriginalLocation(
                backup = backup.copy(lat = null, lon = null, altitude = null, gpsMarker = null),
                curLat = 31.2304,
                curLon = 121.4737,
                curGpsMarker = "MANUAL_PICK"
            )
        )
    }

    @Test
    fun restoreGps_drops_backup_when_only_location_differs_and_keeps_when_other_fields_changed() {
        val snap = testSnap()
        val commentOnly = PtBackup.encodeCommentsOnly(
            listOf(PtBackup.CommentEntry("2026-11-27 02:10", "山顶打卡"))
        )
        val bareBackup = PtBackup.prepareFromSnapshot(
            snap = snap,
            raw = null,
            lat = 39.9042,
            lon = 116.4074,
            altitude = 52.5,
            rawGpsMarker = "GPS"
        )!!
        val withCommentBackup = PtBackup.prepareFromSnapshot(
            snap = snap,
            raw = commentOnly,
            lat = 39.9042,
            lon = 116.4074,
            altitude = 52.5,
            rawGpsMarker = "GPS"
        )!!

        // 1) 仅位置改变、其余元数据与备份一致 → 还原位置后直接删除备份标签
        val dropPlan = PtBackup.planForRestoreGpsFromSnapshot(snap, bareBackup)!!
        assertTrue(dropPlan.clearTag)
        assertNull(dropPlan.replacement)
        assertEquals(39.9042, dropPlan.data.lat!!, 1e-6)
        assertEquals(52.5, dropPlan.data.altitude!!, 1e-6)

        // 2) 若带有评论且仅位置改变 → 剥离备份字段但保留纯评论载荷
        val keepCmtPlan = PtBackup.planForRestoreGpsFromSnapshot(snap, withCommentBackup)!!
        assertFalse(keepCmtPlan.clearTag)
        assertNull(PtBackup.decode(keepCmtPlan.replacement))
        assertEquals("山顶打卡", PtBackup.decodeComments(keepCmtPlan.replacement).single().text)

        // 3) 若还改过文件名 / 拍摄时间 / mtime → 保留原元数据备份不删
        val keepAllPlan = PtBackup.planForRestoreGpsFromSnapshot(
            snap.copy(name = "RENAMED.jpg"),
            bareBackup
        )!!
        assertFalse(keepAllPlan.clearTag)
        assertNull(keepAllPlan.replacement)
    }
}
