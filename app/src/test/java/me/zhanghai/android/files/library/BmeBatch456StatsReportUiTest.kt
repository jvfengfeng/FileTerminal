package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

/** 第456批 媒体库统计与阅读报告界面 UI 复查纯逻辑单测（手工逐字复核，脚本实测长度）。 */
class BmeBatch456StatsReportUiTest {

    @Test fun ungroupedDialogLineDropsTotalEcho() {
        assertEquals("未分组：2 项", UngroupedStats.dialogLine456(UngroupedStats.Count(3, 2)))
        assertEquals("未分组：0 项", UngroupedStats.dialogLine456(UngroupedStats.Count(3, 0)))
        assertEquals("未分组：3 项", UngroupedStats.dialogLine456(UngroupedStats.Count(3, 3)))
        assertEquals("未分组 0 项", UngroupedStats.dialogLine456(UngroupedStats.Count(0, 0)))
        assertEquals("未分组 0 项", UngroupedStats.dialogLine456(UngroupedStats.Count(-1, 5)))
        assertEquals(7, UngroupedStats.dialogLine456(UngroupedStats.Count(3, 2)).length)
        assertEquals(7, UngroupedStats.dialogLine456(UngroupedStats.Count(0, 0)).length)
        assertEquals("未分组：2 项（共 3 项）", UngroupedStats.lineOf(UngroupedStats.Count(3, 2)))
        assertEquals("未分组：2 项（共 3 项）", UngroupedStats.summaryLine(UngroupedStats.Count(3, 2)))
        assertEquals(14, UngroupedStats.lineOf(UngroupedStats.Count(3, 2)).length)
    }

    @Test fun typeRowDisplayLineCapsAtThirty() {
        val shortLine = "视频：5 项 · 已读完 2 · 累计时长 1分钟"
        assertEquals(25, shortLine.length)
        assertEquals(shortLine, OverviewExport.typeRowDisplayLine456(shortLine))
        val unrated = "小说：1 项 · 已读完 0 · 累计时长 0秒"
        assertEquals(24, unrated.length)
        assertEquals(unrated, OverviewExport.typeRowDisplayLine456(unrated))
        val exact30 = "a".repeat(30)
        assertEquals(exact30, OverviewExport.typeRowDisplayLine456(exact30))
        assertEquals("a".repeat(29) + "…", OverviewExport.typeRowDisplayLine456("a".repeat(31)))
        assertEquals("", OverviewExport.typeRowDisplayLine456(""))
        val full = "视频：2 项 · 已读完 1 · 累计时长 1分钟 · 平均评分 4.5"
        assertEquals(36, full.length)
        val shown = OverviewExport.typeRowDisplayLine456(full)
        assertEquals(30, shown.length)
        assertEquals(full.substring(0, 29) + "…", shown)
        val big = "视频：123 项 · 已读完 45 · 累计时长 12小时34分 · 平均评分 4.5"
        assertEquals(43, big.length)
        assertEquals(30, OverviewExport.typeRowDisplayLine456(big).length)
    }

    @Test fun statsExistingCalibersUnchanged() {
        val ov = MediaLibraryOverview(emptyList(), 3, 1, 61000L, 4.5, 2)
        assertEquals("总计：3 项 · 已读完 1 · 累计时长 1分钟 · 平均评分 4.5（2 项已评分）", OverviewExport.totalLine398(ov))
        val today = ReadingCalendar.epochDayOf(2026, 1, 15)
        val empty = MonthlyReadingReport.reportOf(emptyMap(), today)
        assertEquals(true, MonthlyReadingReport.shouldShowSummaryLine(empty))
        val withData = MonthlyReadingReport.reportOf(mapOf("2026-01-01" to 60000L, "2025-12-01" to 3600000L), today)
        assertEquals(false, MonthlyReadingReport.shouldShowSummaryLine(withData))
        assertEquals("", TypeCompletion.overviewTypeLineSuffix(MediaTypeStats("novel", 4, 1, 60000L, 0.0, 0)))
        assertEquals(67, TypeCompletion.percentOf(3, 2))
    }
}
