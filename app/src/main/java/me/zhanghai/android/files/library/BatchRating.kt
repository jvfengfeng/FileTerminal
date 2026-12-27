package me.zhanghai.android.files.library

/** 媒体库多选批量评分的纯逻辑：与单条 MediaLibrary.setRating 同口径（钳制 0~5，0=清除评分）。
 *  批量设置时对已选条目统一赋值，只统计数值实际变化的条目（与 setFavorite/setReadOverride 批量口径一致）。 */
object BatchRating {
    fun clamp(rating: Int): Int = rating.coerceIn(0, 5)

    fun isClear(rating: Int): Boolean = clamp(rating) == 0

    fun label(rating: Int): String = if (isClear(rating)) "清除评分" else "${clamp(rating)} 星"

    /** 目标评分（已钳制）与条目当前评分是否不同；当前值同样先钳制（存量脏值按 0~5 口径）。 */
    fun wouldChange(currentRating: Int, targetRating: Int): Boolean =
        clamp(currentRating) != clamp(targetRating)

    /** 一批条目的实际变更数：对存在的条目按目标评分计数（不存在/未登记条目由调用方跳过）。 */
    fun changedCount(currentRatings: Collection<Int>, targetRating: Int): Int =
        currentRatings.count { wouldChange(it, targetRating) }
}
