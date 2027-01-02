package me.zhanghai.android.files.library

import java.util.Locale

/** 统计总览导出文本纯逻辑：导出当前作用域统计摘要 .txt（总数/已读完/累计时长/评分分布/收藏完成率/
 *  未分组/书签数/最近打开与每类型行），文案逐行复用统计总览既有 summaryLine/lineOf/formatSpent 口径。
 *  只含数字与类型名，绝不含任何条目标题/标签名/备注：入参全部为既有统计数字产物（Overview 与各 Stats），
 *  本函数不接收条目本身。保险箱作用域与本地共用同一脱敏口径（首行标题区分，内容只含数字与类型名），
 *  调用方在保险箱锁定时不得调用（总览弹窗 overview==null 时不展示导出入口）。纯内存格式化，不解密、不落盘；
 *  文件由调用方经系统选择器写到用户自选 .txt。 */
object OverviewExport {
    fun isVaultScope(scope: String): Boolean = scope == "vault"

    fun overviewEmptyLine398(total: Int, totalSpentMs: Long): Boolean = total <= 0 && totalSpentMs <= 0L

    fun heroLine398(overview: MediaLibraryOverview): String = if (overviewEmptyLine398(overview.total, overview.spentMs)) "暂无媒体条目。添加到媒体库后此处显示统计。" else "总计：" + overview.total + " 项 · 已读完 " + overview.finished

    // 第456批：统计弹窗类型行显示截断纯逻辑。类型行含总数与已读完大数、累计时长与平均评分时常超弹窗单行宽，
    // 原 maxLines 1 尾截会把尾段平均评分整段切掉且无省略号；此口径渲染点先拼全行走 semantics 全文（读屏报全行），
    // 屏幕显示超 30 字时截至 29 字加省略号共 30 字；导出 format 仍用全行原口径不截。
    fun typeRowDisplayLine456(fullLine: String): String =
        if (fullLine.length <= 30) fullLine else fullLine.substring(0, 29) + "…"

    fun totalLine398(overview: MediaLibraryOverview): String = "总计：" + overview.total + " 项 · 已读完 " + overview.finished + " · 累计时长 " + MediaLibraryQuery.formatSpent(overview.spentMs) + if (overview.ratedCount > 0) " · 平均评分 " + String.format(Locale.ROOT, "%.1f", overview.avgRating) + "（" + overview.ratedCount + " 项已评分）" else ""

    fun format(
        scope: String,
        overview: MediaLibraryOverview,
        rating: RatingStats.Distribution,
        favorite: FavoriteStats.Count,
        ungrouped: UngroupedStats.Count,
        bookmarks: BookmarkStats.Count,
        recent: RecentOpenStats.Count
    ): String {
        val lines = ArrayList<String>()
        lines.add(if (isVaultScope(scope)) "保险箱媒体库统计（脱敏）" else "媒体库统计总览")
        lines.add(totalLine398(overview))
        lines.add(RatingStats.summaryLine(rating))
        lines.add(FavoriteStats.summaryLine(favorite))
        lines.add(UngroupedStats.summaryLine(ungrouped))
        lines.add(BookmarkStats.summaryLine(bookmarks))
        lines.add(RecentOpenStats.summaryLine(recent))
        overview.byType.forEach { s ->
            val label = MediaLibraryOverviewCalc.typeShortLabel(s.type)
            lines.add(
                label + "：" + s.total + " 项 · 已读完 " + s.finished + TypeCompletion.lineOf(s) + " · 累计时长 " + MediaLibraryQuery.formatSpent(s.spentMs) +
                    if (s.ratedCount > 0) " · 平均评分 " + String.format(Locale.ROOT, "%.1f", s.avgRating) else ""
            )
        }
        return lines.joinToString("\n")
    }
}
