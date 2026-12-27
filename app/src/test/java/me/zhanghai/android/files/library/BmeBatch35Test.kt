package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaPageLabel
import me.zhanghai.android.files.ui.reader.PdfPageLabelSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch35Test {

    @Test fun coverCornerRules() {
        assertEquals("cover_corner", CoverCorner.PREF_KEY)
        assertEquals(listOf("直角", "小", "中", "大"), CoverCorner.LABELS)
        assertEquals(listOf(0, 4, 8, 16), CoverCorner.VALUES_DP)
        assertEquals(2, CoverCorner.DEFAULT_INDEX)
        assertEquals(8, CoverCorner.DEFAULT_DP)
        assertEquals(0, CoverCorner.dpOf(0))
        assertEquals(4, CoverCorner.dpOf(1))
        assertEquals(8, CoverCorner.dpOf(2))
        assertEquals(16, CoverCorner.dpOf(3))
        assertEquals(8, CoverCorner.dpOf(99))
        assertEquals(8, CoverCorner.dpOf(-1))
        assertEquals(2, CoverCorner.restoreIndex(99))
        assertEquals(0, CoverCorner.step(0, -1))
        assertEquals(3, CoverCorner.step(3, 1))
        assertEquals(2, CoverCorner.step(1, 1))
        assertEquals("直角", CoverCorner.label(0))
        assertEquals("小", CoverCorner.label(1))
        assertEquals("中", CoverCorner.label(2))
        assertEquals("大", CoverCorner.label(3))
    }

    @Test fun mangaPageLabelRules() {
        assertEquals("page_label", MangaPageLabel.PREF_KEY)
        assertEquals(true, MangaPageLabel.DEFAULT_ENABLED)
        assertEquals(true, MangaPageLabel.restore(false, false))
        assertEquals(true, MangaPageLabel.restore(false, true))
        assertEquals(false, MangaPageLabel.restore(true, false))
        assertEquals(true, MangaPageLabel.restore(true, true))
        assertEquals(false, MangaPageLabel.next(true))
        assertEquals(true, MangaPageLabel.next(false))
        assertEquals("页码显示开", MangaPageLabel.label(true))
        assertEquals("页码显示关", MangaPageLabel.label(false))
        assertTrue(MangaPageLabel.shouldShow(true))
        assertFalse(MangaPageLabel.shouldShow(false))
    }

    @Test fun pdfPageLabelSizeRules() {
        assertEquals("page_label_size", PdfPageLabelSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), PdfPageLabelSize.LABELS)
        assertEquals(listOf(12, 14, 16), PdfPageLabelSize.SP_VALUES)
        assertEquals(1, PdfPageLabelSize.DEFAULT_INDEX)
        assertEquals(14, PdfPageLabelSize.DEFAULT_SP)
        assertEquals(12, PdfPageLabelSize.spOf(0))
        assertEquals(14, PdfPageLabelSize.spOf(1))
        assertEquals(16, PdfPageLabelSize.spOf(2))
        assertEquals(14, PdfPageLabelSize.spOf(99))
        assertEquals(14, PdfPageLabelSize.spOf(-1))
        assertEquals(1, PdfPageLabelSize.restoreIndex(99))
        assertEquals(0, PdfPageLabelSize.step(0, -1))
        assertEquals(2, PdfPageLabelSize.step(2, 1))
        assertEquals(2, PdfPageLabelSize.step(1, 1))
        assertEquals("小", PdfPageLabelSize.label(0))
        assertEquals("中", PdfPageLabelSize.label(1))
        assertEquals("大", PdfPageLabelSize.label(2))
    }
}
