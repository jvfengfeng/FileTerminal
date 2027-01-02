package me.zhanghai.android.files.library

import java.util.Locale

/** 媒体库收藏条目统计纯逻辑：收藏条目数与其中已读完数/完成率（已读完口径与 MediaEntry.readState 一致：手动标记优先）。
 *  scopedCounts 按作用域隔离计数：scope="vault" 只计保险箱收藏条目（v: key），其余（含本地）只计非保险箱收藏条目；
 *  调用方在统计总览中以 dataScope 传入（overview==null 时不展示，保险箱锁定时不显示保险箱统计），
 *  故锁定状态不会显示保险箱收藏数据。纯内存计算，不解密、不落盘；收藏标记与进度为既有已落盘数值。 */
object FavoriteStats {
    data class Count(val favorites: Int, val finished: Int)

    fun counts(entries: List<MediaEntry>): Count {
        val favs = entries.filter { it.item.favorite }
        return Count(favorites = favs.size, finished = favs.count { it.readState == MediaReadState.FINISHED })
    }

    fun scopedCounts(entries: List<MediaEntry>, scope: String): Count {
        val wantVault = scope == "vault"
        return counts(entries.filter { it.item.key.startsWith("v:") == wantVault })
    }

    // 第546批：统计总览收藏行整句读屏纯逻辑——summaryLine 拼「收藏 N 项 · 已读完 M · 完成率 P%」为视觉行、
    // TextView 无整句读屏时省略长尾折外；此口径与 summaryLine 同源整句（计数负钳零、空收藏只回收藏 0 项沿用），
    // 供总览收藏 Text 的 contentDescription 承接，视觉长行不变。锁定作用域由调用方 scopedCounts 守卫不变。
    fun summaryContentDescription546(c: Count): String = summaryLine(Count(c.favorites.coerceAtLeast(0), c.finished.coerceAtLeast(0)))
    /** 文案：收藏数与其中已读完数；无已读完时不附已读完后缀。 */
    fun lineOf(c: Count): String =
        if (c.finished > 0) "收藏 " + c.favorites + " 项 · 已读完 " + c.finished else "收藏 " + c.favorites + " 项"

    fun percentOf(c: Count): Int = StatsPercent.percentOf(c.favorites, c.finished)

    /** 完整文案：收藏数 · 已读完数 · 收藏完成率；空收藏只显示「收藏 0 项」。 */
    fun summaryLine(c: Count): String =
        if (c.favorites <= 0) "收藏 0 项" else lineOf(c) + " · 完成率 " + String.format(Locale.ROOT, "%d%%", percentOf(c))
}
