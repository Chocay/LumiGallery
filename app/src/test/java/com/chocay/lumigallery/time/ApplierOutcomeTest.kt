package com.chocay.lumigallery.time

import com.chocay.lumigallery.model.TargetTimes
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 写入结果计数。
 *
 * 「本来就已经是目标值」曾经被塞进 warning，界面上就变成「1 项有警告」——
 * 用户看到的是毛病，其实什么都没做错。这里锁住：unchanged 算成功、不算警告。
 */
class ApplierOutcomeTest {

    private val t0 = LocalDateTime.of(2020, 1, 2, 3, 4, 5)

    private fun result(
        name: String = "a.jpg",
        ok: Boolean = true,
        warning: String? = null,
        unchanged: Boolean = false,
        error: String? = null
    ) = Applier.ItemResult(
        path = "/tmp/$name",
        name = name,
        ok = ok,
        error = error,
        warning = warning,
        times = TargetTimes(shot = t0),
        unchanged = unchanged
    )

    @Test
    fun unchanged_counts_as_success_not_warning() {
        val r = Applier.Outcome(ok = 1, fail = 0, results = listOf(result(unchanged = true)))
        assertEquals(1, r.unchangedCount)
        assertEquals(0, r.warnCount)
        assertEquals(0, r.fail)
    }

    @Test
    fun real_warning_still_counts() {
        val r = Applier.Outcome(
            ok = 2,
            fail = 0,
            results = listOf(
                result("a.jpg"),
                result("b.gif", warning = "GIF 不支持写 EXIF，拍摄时间未改")
            )
        )
        assertEquals(0, r.unchangedCount)
        assertEquals(1, r.warnCount)
    }

    @Test
    fun failure_is_neither_warning_nor_unchanged() {
        val r = Applier.Outcome(
            ok = 0,
            fail = 1,
            results = listOf(result(ok = false, error = "权限不足"))
        )
        assertEquals(0, r.warnCount)
        assertEquals(0, r.unchangedCount)
        assertEquals(1, r.failedNames.size)
    }
}
