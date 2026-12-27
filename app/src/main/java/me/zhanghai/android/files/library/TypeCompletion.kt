package me.zhanghai.android.files.library

import java.util.Locale

/** 媒体库类型完成率统计纯逻辑：每类型已读完/总数百分比（已读完成口径与 MediaEntry.readState/MediaTypeStats.finished 一致：手动标记优先）。
 *  供统计总览每类型行附完成率徽标；调用方按 dataScope 作用域汇总（overviewEntries 已按作用域隔离，保险箱锁定时总览不展示）。
 *  percentOf：总数为 0 时为 0（空类型口径）；否则 finished*100/total 向下取整并钳 0..100。
 *  lineOf：总数为 0 时返回空串不附任何徽标；有条目时返回「· 完成率 N%」。纯内存计算，不解密、不落盘。 */
object TypeCompletion {
    /** 单类型完成率（0..100 整数百分比）：总数≤0 时为 0；finished 钳到 0..total。 */
    fun percentOf(total: Int, finished: Int): Int {
        if (total <= 0) return 0
        val done = finished.coerceIn(0, total)
        return (done * 100 / total).coerceIn(0, 100)
    }

    fun percentOf(stats: MediaTypeStats): Int = percentOf(stats.total, stats.finished)

    /** 按类型对条目计数后取完成率（作用域由调用方传入的条目决定）。 */
    fun percentOfType(entries: List<MediaEntry>, type: String): Int {
        val list = entries.filter { it.item.type == type }
        return percentOf(list.size, list.count { it.readState == MediaReadState.FINISHED })
    }

    fun scopedPercentOfType(entries: List<MediaEntry>, scope: String, type: String): Int {
        val wantVault = scope == "vault"
        return percentOfType(entries.filter { it.item.key.startsWith("v:") == wantVault }, type)
    }

    /** 类型行徽标文案：总数为 0 时空串（不显示），否则「· 完成率 N%」。 */
    fun lineOf(stats: MediaTypeStats): String =
        if (stats.total <= 0) "" else " · 完成率 " + String.format(Locale.ROOT, "%d%%", percentOf(stats))

    /** 条目口径徽标文案：总数为 0 时空串，否则「· 完成率 N%」。 */
    fun lineOf(total: Int, finished: Int): String =
        if (total <= 0) "" else " · 完成率 " + String.format(Locale.ROOT, "%d%%", percentOf(total, finished))
}
