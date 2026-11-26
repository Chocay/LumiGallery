package com.alpher.phototime.time

import com.alpher.phototime.model.PhotoItem
import com.alpher.phototime.model.TargetTimes
import com.alpher.phototime.model.TimePlan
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
}
