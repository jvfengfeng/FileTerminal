package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch267PdfReaderDedupTest {

    @Test fun thumbLabelDropsCheckSuffixForCurrentPage() {
        // 手工核算：缩略图当前页标签不再追加对勾（底色与蓝字已双通道标识），非当前页与旧口径一致
        assertEquals("第 5 页", PdfThumbnails.thumbLabel(4, true))
        assertEquals("第 5 页", PdfThumbnails.thumbLabel(4, false))
        assertEquals("第 1 页", PdfThumbnails.thumbLabel(0, true))
        assertEquals("第 24 页", PdfThumbnails.thumbLabel(23, false))
        // pageLabel 旧口径复核（无对勾口径）
        assertEquals("第 5 页", PdfThumbnails.pageLabel(4))
        assertFalse(PdfThumbnails.thumbLabel(4, true).contains("✓"))
        assertFalse(PdfThumbnails.thumbLabel(4, false).contains("✓"))
    }

    @Test fun lastPageLineStripsTailOnlyOnLastPage() {
        // 手工复算（PDF 侧）：10 页第 5 页（索引 4）剩余 5 页、每页 30 秒 => 剩余约 3 分钟（ceil 150/60=3）；非末页保留尾巴
        assertEquals("5 / 10 · 剩余约 3 分钟", ReaderPageLine.lastPageLine(4, 10, ReaderPageLine.merged(4, 10, RemainingPages.remainingLine(4, 10), PdfReadingTime.remainingLine(4, 10, PdfReadingTime.secondsPerPageOf(1)))))
        // 末页合并行尾巴为剩余约 0 分钟，收口只剩页码
        assertEquals("10 / 10", ReaderPageLine.lastPageLine(9, 10, ReaderPageLine.merged(9, 10, RemainingPages.remainingLine(9, 10), PdfReadingTime.remainingLine(9, 10, PdfReadingTime.secondsPerPageOf(1)))))
        // 越界页码先钳制再判末页；单页书首即末页
        assertEquals("10 / 10", ReaderPageLine.lastPageLine(99, 10, "10 / 10 · 剩余约 0 分钟"))
        assertEquals("1 / 10 · 剩余页", ReaderPageLine.lastPageLine(-3, 10, "1 / 10 · 剩余页"))
        assertEquals("1 / 1", ReaderPageLine.lastPageLine(0, 1, "1 / 1 · 剩余约 0 分钟"))
    }

    @Test fun lastPageLineEmptyAndZeroTotalPassThrough() {
        assertEquals("", ReaderPageLine.lastPageLine(4, 10, ""))
        assertEquals("", ReaderPageLine.lastPageLine(0, 0, ""))
        assertEquals("x", ReaderPageLine.lastPageLine(0, 0, "x"))
        assertTrue(ReaderPageLine.lastPageLine(0, 10, "1 / 10").isNotEmpty())
    }
}
