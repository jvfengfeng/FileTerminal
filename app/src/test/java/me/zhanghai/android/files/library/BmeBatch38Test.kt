package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.PdfBarVisible
import me.zhanghai.android.files.ui.reader.TocRowHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch38Test {

    @Test fun listTitleLinesRules() {
        assertEquals("list_title_lines", ListTitleLines.PREF_KEY)
        assertEquals(listOf("1行", "2行"), ListTitleLines.LABELS)
        assertEquals(listOf(1, 2), ListTitleLines.LINE_VALUES)
        assertEquals(0, ListTitleLines.DEFAULT_INDEX)
        assertEquals(1, ListTitleLines.DEFAULT_LINES)
        assertEquals(1, ListTitleLines.linesOf(0))
        assertEquals(2, ListTitleLines.linesOf(1))
        assertEquals(1, ListTitleLines.linesOf(99))
        assertEquals(1, ListTitleLines.linesOf(-1))
        assertEquals(0, ListTitleLines.restoreIndex(99))
        assertEquals(0, ListTitleLines.step(0, -1))
        assertEquals(1, ListTitleLines.step(1, 1))
        assertEquals(1, ListTitleLines.step(0, 1))
        assertEquals(0, ListTitleLines.step(1, -1))
        assertEquals("1行", ListTitleLines.label(0))
        assertEquals("2行", ListTitleLines.label(1))
        assertTrue(ListTitleLines.linesOf(0) < ListTitleLines.linesOf(1))
    }

    @Test fun pdfBarVisibleRules() {
        assertEquals("bar_visible", PdfBarVisible.PREF_KEY)
        assertTrue(PdfBarVisible.DEFAULT_ENABLED)
        // 手算口径：缺键默认开；存量按存值恢复；next 取反；shouldShow 与开关联动
        assertTrue(PdfBarVisible.restore(false, false))
        assertTrue(PdfBarVisible.restore(false, true))
        assertFalse(PdfBarVisible.restore(true, false))
        assertTrue(PdfBarVisible.restore(true, true))
        assertFalse(PdfBarVisible.next(true))
        assertTrue(PdfBarVisible.next(false))
        assertTrue(PdfBarVisible.shouldShow(true))
        assertFalse(PdfBarVisible.shouldShow(false))
        assertEquals("页码栏开", PdfBarVisible.label(true))
        assertEquals("页码栏关", PdfBarVisible.label(false))
    }

    @Test fun tocRowHeightRules() {
        assertEquals("toc_row_height", TocRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), TocRowHeight.LABELS)
        assertEquals(listOf(40, 44, 52), TocRowHeight.DP_VALUES)
        assertEquals(1, TocRowHeight.DEFAULT_INDEX)
        assertEquals(44, TocRowHeight.DEFAULT_DP)
        assertEquals(40, TocRowHeight.dpOf(0))
        assertEquals(44, TocRowHeight.dpOf(1))
        assertEquals(52, TocRowHeight.dpOf(2))
        assertEquals(44, TocRowHeight.dpOf(99))
        assertEquals(44, TocRowHeight.dpOf(-1))
        assertEquals(1, TocRowHeight.restoreIndex(99))
        assertEquals(0, TocRowHeight.step(0, -1))
        assertEquals(2, TocRowHeight.step(2, 1))
        assertEquals(2, TocRowHeight.step(1, 1))
        assertEquals("紧凑", TocRowHeight.label(0))
        assertEquals("标准", TocRowHeight.label(1))
        assertEquals("宽松", TocRowHeight.label(2))
        assertTrue(TocRowHeight.dpOf(0) < TocRowHeight.dpOf(1))
        assertTrue(TocRowHeight.dpOf(1) < TocRowHeight.dpOf(2))
    }
}
