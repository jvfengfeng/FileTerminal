package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.EpisodeFontSize
import me.zhanghai.android.files.ui.reader.PdfOutlineFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch42Test {

    @Test fun listTitleFontSizeRules() {
        assertEquals("list_title_font_size", ListTitleFontSize.PREF_KEY)
        assertEquals(listOf("标题小", "标题中", "标题大"), ListTitleFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), ListTitleFontSize.SP_VALUES)
        assertEquals(1, ListTitleFontSize.DEFAULT_INDEX)
        assertEquals(16, ListTitleFontSize.DEFAULT_SP)
        assertEquals(14, ListTitleFontSize.spOf(0))
        assertEquals(16, ListTitleFontSize.spOf(1))
        assertEquals(18, ListTitleFontSize.spOf(2))
        assertEquals(16, ListTitleFontSize.spOf(99))
        assertEquals(16, ListTitleFontSize.spOf(-1))
        assertEquals(1, ListTitleFontSize.restoreIndex(99))
        assertEquals(0, ListTitleFontSize.step(0, -1))
        assertEquals(2, ListTitleFontSize.step(2, 1))
        assertEquals(2, ListTitleFontSize.step(1, 1))
        assertEquals("标题小", ListTitleFontSize.label(0))
        assertEquals("标题中", ListTitleFontSize.label(1))
        assertEquals("标题大", ListTitleFontSize.label(2))
        assertTrue(ListTitleFontSize.spOf(0) < ListTitleFontSize.spOf(1))
        assertTrue(ListTitleFontSize.spOf(1) < ListTitleFontSize.spOf(2))
    }

    @Test fun pdfOutlineFontSizeRules() {
        assertEquals("outline_font_size", PdfOutlineFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), PdfOutlineFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), PdfOutlineFontSize.SP_VALUES)
        assertEquals(1, PdfOutlineFontSize.DEFAULT_INDEX)
        assertEquals(16, PdfOutlineFontSize.DEFAULT_SP)
        assertEquals(14, PdfOutlineFontSize.spOf(0))
        assertEquals(16, PdfOutlineFontSize.spOf(1))
        assertEquals(18, PdfOutlineFontSize.spOf(2))
        assertEquals(16, PdfOutlineFontSize.spOf(99))
        assertEquals(16, PdfOutlineFontSize.spOf(-1))
        assertEquals(1, PdfOutlineFontSize.restoreIndex(99))
        assertEquals(9, PdfOutlineFontSize.secondarySp(0))
        assertEquals(11, PdfOutlineFontSize.secondarySp(1))
        assertEquals(13, PdfOutlineFontSize.secondarySp(2))
        assertTrue(PdfOutlineFontSize.spOf(0) > PdfOutlineFontSize.secondarySp(0))
        assertTrue(PdfOutlineFontSize.spOf(1) > PdfOutlineFontSize.secondarySp(1))
        assertTrue(PdfOutlineFontSize.spOf(2) > PdfOutlineFontSize.secondarySp(2))
        assertEquals(0, PdfOutlineFontSize.step(0, -1))
        assertEquals(2, PdfOutlineFontSize.step(2, 1))
        assertEquals(2, PdfOutlineFontSize.step(1, 1))
        assertEquals("小", PdfOutlineFontSize.label(0))
        assertEquals("中", PdfOutlineFontSize.label(1))
        assertEquals("大", PdfOutlineFontSize.label(2))
    }

    @Test fun episodeFontSizeRules() {
        assertEquals("__episode_font_size__", EpisodeFontSize.PREF_KEY)
        assertEquals(listOf("选集小", "选集中", "选集大"), EpisodeFontSize.LABELS)
        assertEquals(listOf(12, 14, 16), EpisodeFontSize.SP_VALUES)
        assertEquals(1, EpisodeFontSize.DEFAULT_INDEX)
        assertEquals(14, EpisodeFontSize.DEFAULT_SP)
        assertEquals(12, EpisodeFontSize.spOf(0))
        assertEquals(14, EpisodeFontSize.spOf(1))
        assertEquals(16, EpisodeFontSize.spOf(2))
        assertEquals(14, EpisodeFontSize.spOf(99))
        assertEquals(14, EpisodeFontSize.spOf(-1))
        assertEquals(1, EpisodeFontSize.restoreIndex(99))
        assertEquals(0, EpisodeFontSize.step(0, -1))
        assertEquals(2, EpisodeFontSize.step(2, 1))
        assertEquals(2, EpisodeFontSize.step(1, 1))
        assertEquals(2, EpisodeFontSize.next(1))
        assertEquals(2, EpisodeFontSize.next(2))
        assertEquals("选集小", EpisodeFontSize.label(0))
        assertEquals("选集中", EpisodeFontSize.label(1))
        assertEquals("选集大", EpisodeFontSize.label(2))
    }
}
