package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch77PdfTest {

    @Test fun pdfZeroAndManualSeparation() {
        // 零页：total<=0 时 finished=false、页速/剩余均空、summaryLine 空串
        val zero = PdfReadingStats.statsOf(spentMs = 60_000L, currentPage = 0, totalPages = 0)
        assertFalse(zero.finished)
        assertNull(zero.secPerPage)
        assertNull(zero.remainingSeconds)
        assertNull(zero.remainingMinutes)
        assertEquals(0, zero.remainingPages)
        assertEquals("", PdfReadingStats.summaryLine(zero))
        // 无样本：total>0 但 spentMs=0 -> 页速空、预计空、summary 空串（不与手动档混算）
        val noSample = PdfReadingStats.statsOf(0L, currentPage = 4, totalPages = 10)
        assertNull(noSample.secPerPage)
        assertEquals("", PdfReadingStats.summaryLine(noSample))
        assertEquals(5, noSample.remainingPages) // 10-4-1=5
    }

    @Test fun pdfFinishedAndSpeed() {
        // 手工核算：current=9,total=10 -> 剩余 10-9-1=0 -> 已读完；spent=300000ms=300s -> 文案含累计（formatSpent: 300秒>=60 <3600 -> 5分钟）
        val fin = PdfReadingStats.statsOf(300_000L, currentPage = 9, totalPages = 10)
        assertTrue(fin.finished)
        assertEquals(0L, fin.remainingSeconds)
        assertEquals(0L, fin.remainingMinutes)
        assertEquals("已读完 · 累计 5分钟", PdfReadingStats.summaryLine(fin))
        // 中途：current=4,total=10,spent=250000ms=250s，已翻页=5 -> 页速 250/5=50 秒/页；剩余 5 页 -> 250s -> 四舍五入 4 分钟（250/60=4.166->4）
        val mid = PdfReadingStats.statsOf(250_000L, currentPage = 4, totalPages = 10)
        assertFalse(mid.finished)
        assertEquals(50.0, mid.secPerPage!!, 0.0001)
        assertEquals(250L, mid.remainingSeconds)
        assertEquals(4L, mid.remainingMinutes)
        assertEquals(5, mid.remainingPages)
        // summaryLine：已读 250s -> formatSpent 4分钟；页速 50；预计剩余 约 4 分钟（ReadingTimeEstimate.formatMinutes 口径）
        assertEquals("已读 4分钟 · 平均约 50 秒/页 · 预计剩余 约 4 分钟", PdfReadingStats.summaryLine(mid))
        // 钳制：spent 极小 -> raw<1 钳 1.0；spent 极大/已翻页小 -> raw>600 钳 600.0
        assertEquals(1.0, PdfReadingStats.secPerPageOf(1_000L, currentPage = 9, totalPages = 10)!!, 0.0001) // 1s/10=0.1 -> 1.0
        assertEquals(600.0, PdfReadingStats.secPerPageOf(3_600_000L, currentPage = 0, totalPages = 10)!!, 0.0001) // 3600s/1=3600 -> 600
        // 越界钳制：current 负 -> 按 0；current 超尾 -> 按 total-1（已读完）
        assertEquals(1, PdfReadingStats.readPagesOf(-3, 10))
        assertEquals(10, PdfReadingStats.readPagesOf(99, 10))
        assertTrue(PdfReadingStats.isFinished(99, 10))
        assertEquals("平均约 50 秒/页", PdfReadingStats.speedLine(49.2)) // ceil 49.2 -> 50
        assertEquals("", PdfReadingStats.speedLine(null))
        assertEquals("", PdfReadingStats.spentLine(0L))
        assertEquals("1分钟", PdfReadingStats.spentLine(60_000L))
    }

    @Test fun pdfBookmarkExportFormat() {
        // 手工核算导出格式（既有 PdfBookmarkExport 口径）：本地含文件名，保险箱只页码不含文件名
        val bms = listOf(PdfBookmark(pageIndex = 0, totalPages = 10, createdAt = 0L), PdfBookmark(pageIndex = 4, totalPages = 10, createdAt = 0L))
        assertEquals("- 第 1 页 / 共 10 页", PdfBookmarkExport.lineOf(bms[0]))
        assertEquals("PDF书签清单：报告.pdf（共 2 项）\n- 第 1 页 / 共 10 页\n- 第 5 页 / 共 10 页", PdfBookmarkExport.format("f:/Download/报告.pdf", "报告.pdf", bms))
        // 保险箱：首行通用标题、行仅页码（此处书签本身无文件名信息），且不含传入文件名
        val vaultTxt = PdfBookmarkExport.format("v:node9", "真实文件名不应出现.pdf", bms)
        assertEquals("保险箱PDF书签清单（共 2 项）\n- 第 1 页 / 共 10 页\n- 第 5 页 / 共 10 页", vaultTxt)
        assertFalse(vaultTxt.contains("真实"))
        assertFalse(vaultTxt.contains("node9"))
        // 空书签与零总页：统计头+暂无；totalPages=0 时行不附总页数
        assertEquals("PDF书签清单：空.pdf（共 0 项）\n暂无书签。", PdfBookmarkExport.format("f:/空.pdf", "空.pdf", emptyList()))
        val noTotal = PdfBookmarkExport.format("f:/x.pdf", "  ", listOf(PdfBookmark(pageIndex = 2, totalPages = 0, createdAt = 0L)))
        assertEquals("PDF书签清单：未命名（共 1 项）\n- 第 3 页", noTotal)
        assertEquals("- 第 3 页", PdfBookmarkExport.lineOf(PdfBookmark(pageIndex = 2, totalPages = 0, createdAt = 0L)))
    }
}
