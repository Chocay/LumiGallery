package com.alpher.lumigallery.time

import com.alpher.lumigallery.model.PhotoItem
import com.alpher.lumigallery.model.TargetTimes
import com.alpher.lumigallery.model.TimePlan
import java.time.LocalDateTime

/**
 * 决定一张照片最终要写成什么时间。
 *
 * 两条路：
 *  1) 没有手动方案 → 用推断值 + 整体平移；修改时间默认跟随拍摄时间
 *     （必须跟随，否则相册时间线不动）；
 *  2) 有手动方案 → 用户填的就是最终值，null 表示这一项保持原样。
 */
object TimeResolver {

    /**
     * @param shiftSeconds 整体平移秒数，只作用于自动推断值，不影响手动指定
     * @param followShot  自动模式下，修改时间是否跟随拍摄时间
     */
    fun resolve(item: PhotoItem, shiftSeconds: Long, followShot: Boolean): TargetTimes {
        val plan = item.plan
        if (plan.manual) {
            // 「拍摄时间 = 这张自己的推断时间」：逐张取 guessTime，各张不同
            val shot = if (plan.shotFollowsGuess) {
                item.guessTime?.plusSeconds(shiftSeconds)
            } else {
                plan.shot
            }
            if (plan.modifyFollowsShot) {
                // 「修改时间 = 这张自己的拍摄时间」：优先用上面算出的拍摄时间，
                // 否则退回文件里现存的 EXIF 拍摄时间，再不行用推断值。逐张算。
                val anchor = shot ?: item.exifTime ?: item.guessTime
                return TargetTimes(shot = shot, modify = anchor)
            }
            return TargetTimes(shot, plan.modify)
        }
        val autoShot = item.guessTime?.plusSeconds(shiftSeconds)
        return TargetTimes(
            shot = autoShot,
            modify = if (followShot) autoShot else null
        )
    }

    /**
     * 按拍摄时间重命名时取该项的时间：
     * 1. 用户手动指定的拍摄时间（`plan.manual` 下填写的 `shot` 或勾选「跟随推断」）；
     * 2. 文件里现存的真实拍摄时间（EXIF / 视频容器创建时间 `item.exifTime`）；
     * 3. 缺少真实拍摄时间时才退回推断时间（文件名 / mtime 的 `item.guessTime`）。
     *
     * 不能直接用 `resolve(item, 0L, false).shot`：在自动模式（`!plan.manual`）下它返回的是
     * 推断时间（来自旧文件名或 mtime），会盖掉真实的 `exifTime`，导致文件名与拍摄时间不一致的照片
     * 按错误时间命名。
     */
    fun resolveForRename(item: PhotoItem): LocalDateTime? {
        val manualShot = if (item.plan.manual) resolve(item, 0L, followShot = false).shot else null
        return manualShot ?: item.exifTime ?: item.guessTime
    }

    /** 把对话框两个输入框的结果打包成方案；全空表示清掉手动设置 */
    fun planOf(
        shot: LocalDateTime? = null,
        modify: LocalDateTime? = null,
        modifyFollowsShot: Boolean = false,
        shotFollowsGuess: Boolean = false
    ): TimePlan {
        if (!modifyFollowsShot && !shotFollowsGuess && shot == null && modify == null) {
            return TimePlan.AUTO
        }
        return TimePlan(
            manual = true,
            shot = if (shotFollowsGuess) null else shot,
            modify = if (modifyFollowsShot) null else modify,
            modifyFollowsShot = modifyFollowsShot,
            shotFollowsGuess = shotFollowsGuess
        )
    }

    /**
     * 按 [orderedItems] 的先后顺序生成批量时间修改计划：
     * - 未开启 [stepOneSecond] 时沿用同一份 [TimePlan]；
     * - 开启 [stepOneSecond] 时，按列表顺序偏移 1 秒：
     *   - [descendingOrder] = false（升序）：第 1 项取基准时间，后续依次 +1 秒（第 1 项最小）；
     *   - [descendingOrder] = true（降序）：第 1 项取最大时间 `base + (N - 1) 秒`，依次递减至第 N 项为基准时间（保证在降序列表里仍按勾选序从左到右排列）；
     *   - 若勾选 [useGuess]（「使用推算时间」），以所选照片中最早（最小）的 `guessTime` 为基准；
     *   - 若手动输入 [shot]，以该时间为基准；
     *   - 若勾选 [followShot] 且设置了递进后的拍摄时间，每项修改时间自动跟随各自递进后的拍摄时间；
     *   - 若仅指定 [modify]（或仅勾选 [followShot] 但未改拍摄时间），对应修改时间同样按上述规则偏移。
     */
    fun buildBatchPlans(
        orderedItems: List<PhotoItem>,
        shot: LocalDateTime?,
        modify: LocalDateTime?,
        followShot: Boolean,
        useGuess: Boolean,
        stepOneSecond: Boolean,
        descendingOrder: Boolean = false
    ): List<Pair<String, TimePlan>> {
        if (orderedItems.isEmpty()) return emptyList()
        if (!stepOneSecond) {
            val shared = planOf(shot, modify, followShot, useGuess)
            return orderedItems.map { it.path to shared }
        }
        val anchorGuess = if (useGuess) orderedItems.mapNotNull { it.guessTime }.minOrNull() else null
        val total = orderedItems.size
        return orderedItems.mapIndexed { index, item ->
            val offsetSec = if (descendingOrder) (total - 1 - index).toLong() else index.toLong()
            val itemShot = when {
                useGuess -> anchorGuess?.plusSeconds(offsetSec)
                shot != null -> shot.plusSeconds(offsetSec)
                else -> null
            }
            val itemModify = when {
                followShot && itemShot != null -> null
                followShot -> (item.exifTime ?: item.guessTime)?.plusSeconds(offsetSec)
                modify != null -> modify.plusSeconds(offsetSec)
                else -> null
            }
            val itemPlan = planOf(
                shot = itemShot,
                modify = itemModify,
                modifyFollowsShot = followShot && itemShot != null,
                shotFollowsGuess = false
            )
            item.path to itemPlan
        }
    }
}
