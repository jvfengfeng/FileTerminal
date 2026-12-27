package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch78MonthlyTest {

    @Test fun crossMonthDecToJan() {
        val today = ReadingCalendar.epochDayOf(2026, 1, 15)
        val map = mapOf(
            "2026-01-01" to 60000L,
            "2026-01-02" to 120000L,
            "2026-01-04" to 60000L,
            "2025-12-01" to 3600000L,
            "2025-12-30" to 60000L,
            "2025-12-31" to 60000L
        )
        val report = MonthlyReadingReport.reportOf(map, today)
        assertEquals(2026, report.current.year)
        assertEquals(1, report.current.month)
        assertEquals(240000L, report.current.totalMs)
        assertEquals(3, report.current.activeDays)
        assertEquals(2, report.current.longestStreak)
        assertEquals(120000L, report.current.bestDayMs)
        assertEquals("2026-01-02", report.current.bestDayKey)
        assertEquals("2026-01", report.current.monthKey)
        assertEquals(2025, report.previous.year)
        assertEquals(12, report.previous.month)
        assertEquals(3720000L, report.previous.totalMs)
        assertEquals(3, report.previous.activeDays)
        assertEquals(2, report.previous.longestStreak)
        assertEquals("2025-12-01", report.previous.bestDayKey)
        assertEquals(-3480000L, report.deltaMs)
        assertEquals("2026-01：总时长 4分钟 · 活跃 3 天 · 最长连续 2 天 · 最高单日 2分钟（2026-01-02）", MonthlyReadingReport.lineOf(report.current))
        assertEquals("2025-12：总时长 1小时2分 · 活跃 3 天 · 最长连续 2 天 · 最高单日 1小时0分（2025-12-01）", MonthlyReadingReport.lineOf(report.previous))
        assertEquals("本月 4分钟 · 较上月 -58分钟 · 活跃 3 天（上月 3 天）", MonthlyReadingReport.summaryLine(report))
    }

    @Test fun emptyData() {
        val report = MonthlyReadingReport.reportOf(emptyMap(), ReadingCalendar.epochDayOf(2026, 1, 15))
        assertEquals(0L, report.current.totalMs)
        assertEquals(0L, report.previous.totalMs)
        assertEquals(0L, report.deltaMs)
        assertEquals(0, report.current.activeDays)
        assertEquals(0, report.current.longestStreak)
        assertEquals("", report.current.bestDayKey)
        assertEquals("暂无月度阅读数据。", MonthlyReadingReport.summaryLine(report))
        assertEquals("2026-01：总时长 0秒 · 活跃 0 天 · 最长连续 0 天 · 最高单日 无", MonthlyReadingReport.lineOf(report.current))
    }

    @Test fun bestDayTieEarliest() {
        val map = mapOf(
            "2026-01-05" to 120000L,
            "2026-01-03" to 120000L,
            "2026-01-04" to 60000L
        )
        val stats = MonthlyReadingReport.statsOf(map, ReadingCalendar.epochDayOf(2026, 1, 1), ReadingCalendar.epochDayOf(2026, 2, 1))
        assertEquals(300000L, stats.totalMs)
        assertEquals(3, stats.activeDays)
        assertEquals(3, stats.longestStreak)
        assertEquals(120000L, stats.bestDayMs)
        assertEquals("2026-01-03", stats.bestDayKey)
    }

    @Test fun monthRangesAndDelta() {
        val decRange = MonthlyReadingReport.monthRange(ReadingCalendar.epochDayOf(2025, 12, 15))
        assertEquals(ReadingCalendar.epochDayOf(2025, 12, 1), decRange.first)
        assertEquals(ReadingCalendar.epochDayOf(2026, 1, 1), decRange.second)
        val prevRange = MonthlyReadingReport.previousMonthRange(ReadingCalendar.epochDayOf(2026, 1, 1))
        assertEquals(ReadingCalendar.epochDayOf(2025, 12, 1), prevRange.first)
        assertEquals(ReadingCalendar.epochDayOf(2026, 1, 1), prevRange.second)
        assertEquals("+2分钟", MonthlyReadingReport.deltaLine(120000L))
        assertEquals("-1分钟", MonthlyReadingReport.deltaLine(-60000L))
        assertEquals("±0秒", MonthlyReadingReport.deltaLine(0L))
    }
}