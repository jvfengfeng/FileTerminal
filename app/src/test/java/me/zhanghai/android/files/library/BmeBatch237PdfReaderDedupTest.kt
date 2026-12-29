package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch237PdfReaderDedupTest {

    @Test fun topSummaryOmitsRemainingWhenPageLabelShown() {
        // 样本：spent 250 秒、已翻页 5、总 10 页 -> 平均 50 秒/页，剩余 5 页 250 秒约 4 分钟（与既有 BmeBatch77 口径手工复算一致）
        val mid = PdfReadingStats.statsOf(250_000L, currentPage = 4, totalPages = 10)
        // 页码行在显：顶栏统计行只留已读时长与平均页速，不再重复预计剩余
        assertEquals("已读 4分钟 · 平均约 50 秒/页", PdfReadingStats.topSummaryLine(mid, true))
        // 页码行关闭：补回预计剩余，仍只出现一次
        assertEquals("已读 4分钟 · 平均约 50 秒/页 · 预计剩余 约 4 分钟", PdfReadingStats.topSummaryLine(mid, false))
        // 无样本与零总页恒空串
        assertEquals("", PdfReadingStats.topSummaryLine(PdfReadingStats.statsOf(0L, currentPage = 4, totalPages = 10), true))
        assertEquals("", PdfReadingStats.topSummaryLine(PdfReadingStats.statsOf(250_000L, currentPage = 4, totalPages = 0), false))
        // 已读完优先累计时长，与页码行在显无关
        val fin = PdfReadingStats.statsOf(300_000L, currentPage = 9, totalPages = 10)
        assertEquals("已读完 · 累计 5分钟", PdfReadingStats.topSummaryLine(fin, true))
        assertEquals("已读完 · 累计 5分钟", PdfReadingStats.topSummaryLine(fin, false))
        // 既有 summaryLine 口径不变复核
        assertEquals("已读 4分钟 · 平均约 50 秒/页 · 预计剩余 约 4 分钟", PdfReadingStats.summaryLine(mid))
        assertFalse(PdfReadingStats.topSummaryLine(mid, true).contains("预计剩余"))
        assertTrue(PdfReadingStats.topSummaryLine(mid, false).contains("预计剩余 约 4 分钟"))
    }
}
