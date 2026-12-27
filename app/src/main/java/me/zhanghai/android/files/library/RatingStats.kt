package me.zhanghai.android.files.library

/** 媒体库评分分布统计纯逻辑：0~5 星逐档计数与平均分。
 *  平均分口径与既有统计总览一致（MediaLibraryOverviewCalc）：仅计 rating in 1..5 的已评分条目；
 *  无已评分条目时 avgRating=0.0、ratedCount=0，文案回退「暂无已评分条目」。越界 rating 先钳制 0..5 再计数。
 *  scopedDistribution 按作用域隔离：scope="vault" 只计保险箱条目（v: key），其余（含本地）只计非保险箱条目；
 *  调用方在保险箱锁定时不得传入保险箱条目（统计总览为 null 时不展示），故锁定状态不会显示保险箱分布。
 *  纯内存计算，不解密、不落盘。 */
object RatingStats {
    data class Distribution(val counts: List<Int>, val ratedCount: Int, val avgRating: Double) {
        /** counts 索引即星级：counts[0]=未评分，counts[1..5]=对应星级条目数（恒 6 档）。 */
        fun countOf(stars: Int): Int = counts.getOrElse(stars.coerceIn(0, 5)) { 0 }
    }

    fun distribution(entries: List<MediaEntry>): Distribution {
        val counts = IntArray(6)
        var ratedSum = 0
        var ratedCount = 0
        for (e in entries) {
            val r = e.item.rating.coerceIn(0, 5)
            counts[r]++
            if (r in 1..5) { ratedSum += r; ratedCount++ }
        }
        val avg = if (ratedCount == 0) 0.0 else ratedSum.toDouble() / ratedCount
        return Distribution(counts.toList(), ratedCount, avg)
    }

    fun scopedDistribution(entries: List<MediaEntry>, scope: String): Distribution {
        val wantVault = scope == "vault"
        return distribution(entries.filter { it.item.key.startsWith("v:") == wantVault })
    }

    /** 单行文案：5 星至 1 星计数、已评分总数与平均分；未评分计入「未评分」档；无已评分时只显示分布与暂无口径。 */
    fun summaryLine(d: Distribution): String {
        val stars = (5 downTo 1).joinToString(" · ") { it.toString() + "星 " + d.countOf(it) }
        return if (d.ratedCount > 0) {
            "评分分布：" + stars + " · 平均 " + String.format(java.util.Locale.ROOT, "%.1f", d.avgRating) + "（" + d.ratedCount + " 项已评分）"
        } else {
            "评分分布：" + stars + " · 暂无已评分条目"
        }
    }
}
