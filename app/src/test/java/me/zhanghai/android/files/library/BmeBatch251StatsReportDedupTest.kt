package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultSpaceAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch251StatsReportDedupTest {

    @Test fun monthlySummaryGateEmptyVsData() {
        val today = ReadingCalendar.epochDayOf(2026, 1, 15)
        val empty = MonthlyReadingReport.reportOf(emptyMap(), today)
        assertTrue(MonthlyReadingReport.shouldShowSummaryLine(empty))
        assertEquals("暂无月度阅读数据。", MonthlyReadingReport.summaryLine(empty))
        val withData = MonthlyReadingReport.reportOf(
            mapOf("2026-01-01" to 60000L, "2025-12-01" to 3600000L), today
        )
        assertFalse(MonthlyReadingReport.shouldShowSummaryLine(withData))
        // 本月有、上月空与本月空、上月有均为明细行承载不显汇总
        val curOnly = MonthlyReadingReport.reportOf(mapOf("2026-01-02" to 60000L), today)
        assertFalse(MonthlyReadingReport.shouldShowSummaryLine(curOnly))
        val prevOnly = MonthlyReadingReport.reportOf(mapOf("2025-12-02" to 60000L), today)
        assertFalse(MonthlyReadingReport.shouldShowSummaryLine(prevOnly))
        // 既有明细与汇总口径复核（手工：本月 60000 一分钟，上月 3600000 一小时，差值 -3540000 即 -59 分钟）
        assertEquals("2026-01：总时长 1分钟 · 活跃 1 天 · 最长连续 1 天 · 最高单日 1分钟（2026-01-01）", MonthlyReadingReport.lineOf(withData.current))
        assertEquals("本月 1分钟 · 较上月 -59分钟 · 活跃 1 天（上月 1 天）", MonthlyReadingReport.summaryLine(withData))
    }

    @Test fun overviewTypeSuffixAlwaysEmptyAndPercentUnchanged() {
        val withData = MediaTypeStats("novel", 4, 1, 60000L, 0.0, 0)
        val empty = MediaTypeStats("novel", 0, 0, 0L, 0.0, 0)
        assertEquals("", TypeCompletion.overviewTypeLineSuffix(withData))
        assertEquals("", TypeCompletion.overviewTypeLineSuffix(empty))
        // 其他场景既有徽标口径不变：4 项完成 1 项为 25%，空类型空串
        assertEquals(" · 完成率 25%", TypeCompletion.lineOf(withData))
        assertEquals("", TypeCompletion.lineOf(empty))
        assertEquals(67, TypeCompletion.percentOf(3, 2))
        assertEquals(0, TypeCompletion.percentOf(0, 0))
    }

    @Test fun vaultSummaryWithoutTrashDropsTrashSegment() {
        val report = VaultSpaceAnalysis.Report(
            totalBytes = 11270L,
            activeBytes = 1160L,
            trashBytes = 10110L,
            fileCount = 6,
            folderCount = 1,
            trashFileCount = 2,
            byKind = emptyList(),
            largest = emptyList()
        )
        assertEquals("共 6 个文件 · 1 个文件夹", VaultSpaceAnalysis.summaryLineWithoutTrash(report))
        assertEquals("共 6 个文件 · 1 个文件夹 · 回收站 2 个文件", VaultSpaceAnalysis.summaryLine(report))
        val emptyReport = VaultSpaceAnalysis.Report(0L, 0L, 0L, 0, 0, 0, emptyList(), emptyList())
        assertEquals("共 0 个文件 · 0 个文件夹", VaultSpaceAnalysis.summaryLineWithoutTrash(emptyReport))
    }
}
