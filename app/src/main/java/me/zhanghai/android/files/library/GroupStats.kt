package me.zhanghai.android.files.library

import java.util.Locale
import me.zhanghai.android.files.filelist.FileListDisplayRules

/** 媒体库分组条目统计的纯逻辑：条目数与已读完数（已读完口径与 MediaEntry.readState 一致：手动标记优先、否则按进度判定）。
 *  scopedCounts 按作用域隔离计数：scope="vault" 只计保险箱条目（v: key），其余（含本地）只计非保险箱条目；
 *  调用方按分组作用域传入对应条目即可（分组卡片既有口径：groupItems 已按 keyScope==scope 过滤），
 *  保险箱锁定时分组区不展示保险箱分组（既有作用域/解锁可见性口径），故锁定状态不会显示保险箱分组计数。
 *  纯内存计算，不解密、不落盘；进度为既有已落盘的百分比/手动标记数值。 */
object GroupStats {
    data class Count(val total: Int, val finished: Int)

    fun counts(entries: List<MediaEntry>): Count =
        Count(total = entries.size, finished = entries.count { it.readState == MediaReadState.FINISHED })

    fun scopedCounts(entries: List<MediaEntry>, scope: String): Count {
        val wantVault = scope == "vault"
        return counts(entries.filter { it.item.key.startsWith("v:") == wantVault })
    }

    /** 卡片/详情文案：总数加已读完数；无条目为「共 0 项」；已读完为 0 时不附已读完后缀。 */
    fun lineOf(c: Count): String =
        if (c.finished > 0) "共 " + c.total + " 项 · 已读完 " + c.finished else "共 " + c.total + " 项"

    fun percentOf(c: Count): Int = StatsPercent.percentOf(c.total, c.finished)

    /** 完整文案：总数 · 已读完数 · 完成率；无条目只显示总数。 */
    fun summaryLine(c: Count): String =
        if (c.total <= 0) "共 0 项" else lineOf(c) + " · " + String.format(Locale.ROOT, "%d%%", percentOf(c))

    // B426_GROUP_CARD_LINE
    // 第540批：分组详情头读屏纯逻辑——详情头 Text 经 groupDetailTitle426 拼「分组名（共 N 项 · 已读完 M）」单行省略，窄屏/长名时计数段常被截到折外且 Text 无整句读屏；
    // 此口径读屏回同一整句（分组名 trim、空名回「分组」、计数与 lineOf/426 标题同源），视觉行不变（与 456/525 同为省略行补整句读屏）。
    fun groupDetailTitleContentDescription540(name: String?, c: Count): String = groupDetailTitle426(name ?: "", c)

    // 第595批：分组详情顶栏标题纯逻辑——顶栏标题此前在总览与详情两态恒显库名，进入分组后详情头已报分组名计数、顶栏再报库名不增信息且层级不符；
    // 此口径详情态顶栏回分组名短标题（长名复用 348 二十四字中段截断保首尾、空名回「分组」），总览态由调用方回原库名（保险箱媒体库或媒体库）；读屏回分组名整值（调用方以本口径短标题配 540 整句读屏分工），详情头计数行本体不变。
    fun detailTopBarTitle595(name: String?): String =
        FileListDisplayRules.pickDirectoryTitleName348(name?.trim().orEmpty().ifEmpty { "分组" })
    fun groupCardLine426(c: Count): String = lineOf(c)

    // B426_GROUP_DETAIL_TITLE
    fun groupDetailTitle426(name: String, c: Count): String {
        val safeName426 = name.trim()
        val base426 = if (safeName426.isEmpty()) "分组" else safeName426
        return base426 + "（" + lineOf(c) + "）"
    }
}
