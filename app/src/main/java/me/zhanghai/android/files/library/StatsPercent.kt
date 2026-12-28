package me.zhanghai.android.files.library

/** 第 172 批：统计完成率百分比的唯一口径（纯逻辑，无 Android 依赖）。
 *  与 MediaEntry.percent 第 120 批四舍五入口径一致：(finished*100 + total/2)/total 再钳 0..100，
 *  总数非正时为 0；最小计数钳制（finished 先钳 0..total）与各调用方既有防呆保持一致。
 *  此前 TypeCompletion/GroupStats/FavoriteStats 各自向下取整（2/3=66），与进度百分比四舍五入（67）不一致，
 *  首页平均百分比已四舍五入而分组/详情/收藏完成率向下取整，同数据在三处显示差 1 个百分点。 */
object StatsPercent {
    fun percentOf(total: Int, finished: Int): Int {
        if (total <= 0) return 0
        val done = finished.coerceIn(0, total)
        return ((done * 100L + total / 2L) / total).toInt().coerceIn(0, 100)
    }
}
