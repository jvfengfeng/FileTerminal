package me.zhanghai.android.files.library

/** 媒体库最近打开统计纯逻辑：今日打开数与近 7 天打开数（本地自然日口径，复用 RecentOpenedFormat.dayDiff）。
 *  口径：条目 lastOpenedAt>0 才计入；dayDiff==0 计今日，dayDiff 在 0..6 计近 7 天（含今日）；
 *  未来时间戳按 dayDiff 回退 0 计今日（与既有「今天打开」文案口径一致）。nowMs 由调用方注入便于单测固定时钟。
 *  scopedCounts 按作用域隔离：scope="vault" 只计保险箱条目（v: key），其余（含本地）只计非保险箱条目。
 *  调用方在统计总览中以 dataScope 传入（overview==null 时不展示，保险箱锁定时不显示保险箱统计）。
 *  纯内存计算，不解密、不落盘；lastOpenedAt 为既有已落盘数值。 */
object RecentOpenStats {
    data class Count(val today: Int, val last7Days: Int)

    fun counts(entries: List<MediaEntry>, nowMs: Long): Count {
        var today = 0
        var last7 = 0
        for (e in entries) {
            val openedAt = e.item.lastOpenedAt
            if (openedAt <= 0L) continue
            val diff = RecentOpenedFormat.dayDiff(openedAt, nowMs)
            if (diff == 0L) today++
            if (diff in 0L..6L) last7++
        }
        return Count(today, last7)
    }

    fun scopedCounts(entries: List<MediaEntry>, scope: String, nowMs: Long): Count {
        val wantVault = scope == "vault"
        return counts(entries.filter { it.item.key.startsWith("v:") == wantVault }, nowMs)
    }

    /** 文案：今日与近 7 天（近 7 天含今日）打开数。 */
    fun lineOf(c: Count): String = "今日打开 " + c.today + " 项 · 近 7 天打开 " + c.last7Days + " 项"

    fun summaryLine(c: Count): String = lineOf(c)

    // 第598批：统计总览今日打开行整句读屏纯逻辑——与同屏收藏/书签行同分工，今日打开行此前无整句读屏。
    // 此口径与 summaryLine 同源整句（负计数钳零），供总览今日打开行 contentDescription 承接，视觉行不变。
    fun summaryContentDescription598(c: Count): String = summaryLine(Count(c.today.coerceAtLeast(0), c.last7Days.coerceAtLeast(0)))
}
