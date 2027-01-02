package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第551批：媒体库统计报告界面 UI 复查纯逻辑（手工核算）。
// 1) statRowContentDescription551：总览日历首行「今日/本周/连续阅读」整句（负钳零、段 trim）。
// 2) heatmapContentDescription551：12周热力图整图读屏（活跃数/累计/最长单日，future与零毫秒剔除、无活跃回暂无）。
// 既有口径回归：398 首行去重（只报总数+已读完、无时长评分、空态文案）、456 类型行30字截断+整行读屏、
// 546 收藏行读屏、251 月度明细/类型行完成率去重、153 热力图空格深浅判定（界面层，未改）。
class BmeBatch551StatsReportUiTest {

    private fun cell(day: Long, date: String, ms: Long, future: Boolean = false) =
        ReadingCalendar.DayCell(day, date, ms, ReadingCalendar.heatLevel(ms), future)

    @Test fun statRowContentDescription551() {
        assertEquals("今日 5分钟 · 本周 1小时2分 · 连续阅读 3 天", ReadingCalendar.statRowContentDescription551(" 5分钟 ", " 1小时2分 ", 3))
        assertEquals("今日 0秒 · 本周 0秒 · 连续阅读 0 天", ReadingCalendar.statRowContentDescription551("0秒", "0秒", 0))
        // 负连续天数钳零不报负数
        assertEquals("今日 1分钟 · 本周 2分钟 · 连续阅读 0 天", ReadingCalendar.statRowContentDescription551("1分钟", "2分钟", -5))
    }

    @Test fun heatmapContentDescription551() {
        val fmt = { ms: Long -> MediaLibraryQuery.formatSpent(ms) }
        // 无活跃日（空表/全零/future有毫秒也不计）回暂无记录句
        assertEquals("近12周阅读热力图，暂无阅读记录", ReadingCalendar.heatmapContentDescription551(emptyList(), fmt))
        assertEquals("近12周阅读热力图，暂无阅读记录", ReadingCalendar.heatmapContentDescription551(listOf(cell(1, "2026-01-01", 0L), cell(2, "2026-01-02", 60000L, future = true)), fmt))
        // 活跃日2个：300000+120000=420000ms=7分钟；最长单日300000=5分钟（2026-01-03）；future 999999 与零毫秒剔除不入累计
        val cells = listOf(cell(1, "2026-01-01", 0L), cell(2, "2026-01-02", 120000L), cell(3, "2026-01-03", 300000L), cell(4, "2026-01-04", 999999L, future = true))
        assertEquals("近12周阅读热力图，共 2 个活跃日，累计 7分钟，最长单日 5分钟（2026-01-03）", ReadingCalendar.heatmapContentDescription551(cells, fmt))
        // 单活跃日：累计==最长单日同值同日
        assertEquals("近12周阅读热力图，共 1 个活跃日，累计 1分钟，最长单日 1分钟（2026-02-01）", ReadingCalendar.heatmapContentDescription551(listOf(cell(9, "2026-02-01", 61000L)), fmt))
        // 负毫秒不计为活跃（>0 过滤）
        assertEquals("近12周阅读热力图，暂无阅读记录", ReadingCalendar.heatmapContentDescription551(listOf(cell(5, "2026-01-05", -100L)), fmt))
    }

    @Test fun regression398_456_546_251() {
        // 398：首行只报总数与已读完（不含时长/评分），空态文案逐字不变——551 只补整行读屏不改文案口径
        val valued = MediaLibraryOverview(emptyList(), 5, 2, 3661000L, 4.5, 2)
        assertEquals("总计：5 项 · 已读完 2", OverviewExport.heroLine398(valued))
        assertFalse(OverviewExport.heroLine398(valued).contains("累计时长"))
        assertFalse(OverviewExport.heroLine398(valued).contains("评分"))
        assertEquals("暂无媒体条目。添加到媒体库后此处显示统计。", OverviewExport.heroLine398(MediaLibraryOverview(emptyList(), 0, 0, 0L, 0.0, 0)))
        // 456：类型行显示截断30字不变（完整行仍由调用方 semantics 承载，551 不改456口径）
        assertEquals(30, OverviewExport.typeRowDisplayLine456("a".repeat(31)).length)
        assertEquals("短行", OverviewExport.typeRowDisplayLine456("短行"))
        // 546：收藏行读屏与 summaryLine 同源不变
        assertEquals("收藏 3 项 · 已读完 1 · 完成率 33%", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(3, 1)))
        assertEquals(FavoriteStats.summaryLine(FavoriteStats.Count(3, 1)), FavoriteStats.summaryContentDescription546(FavoriteStats.Count(3, 1)))
        // 251：月度双空才单显汇总行、类型完成率后缀口径不变
        val today = ReadingCalendar.epochDayOf(2026, 1, 15)
        assertTrue(MonthlyReadingReport.shouldShowSummaryLine(MonthlyReadingReport.reportOf(emptyMap(), today)))
        assertFalse(MonthlyReadingReport.shouldShowSummaryLine(MonthlyReadingReport.reportOf(mapOf("2026-01-01" to 60000L), today)))
        assertEquals(67, TypeCompletion.percentOf(3, 2))
    }
}
