package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.PlayerTopBarFontSize
import me.zhanghai.android.files.ui.reader.PdfTopBarFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch40Test {

    @Test fun listSpacingRules() {
        assertEquals("list_spacing", ListSpacing.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), ListSpacing.LABELS)
        assertEquals(listOf(0, 4, 8), ListSpacing.DP_VALUES)
        assertEquals(1, ListSpacing.DEFAULT_INDEX)
        assertEquals(4, ListSpacing.DEFAULT_DP)
        assertEquals(0, ListSpacing.dpOf(0))
        assertEquals(4, ListSpacing.dpOf(1))
        assertEquals(8, ListSpacing.dpOf(2))
        assertEquals(4, ListSpacing.dpOf(99))
        assertEquals(4, ListSpacing.dpOf(-1))
        assertEquals(1, ListSpacing.restoreIndex(99))
        assertEquals(0, ListSpacing.step(0, -1))
        assertEquals(2, ListSpacing.step(2, 1))
        assertEquals(2, ListSpacing.step(1, 1))
        assertEquals("紧凑", ListSpacing.label(0))
        assertEquals("标准", ListSpacing.label(1))
        assertEquals("宽松", ListSpacing.label(2))
        assertTrue(ListSpacing.dpOf(0) < ListSpacing.dpOf(1))
        assertTrue(ListSpacing.dpOf(1) < ListSpacing.dpOf(2))
    }

    @Test fun pdfTopBarFontSizeRules() {
        assertEquals("top_bar_font_size", PdfTopBarFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), PdfTopBarFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), PdfTopBarFontSize.SP_VALUES)
        assertEquals(1, PdfTopBarFontSize.DEFAULT_INDEX)
        assertEquals(16, PdfTopBarFontSize.DEFAULT_SP)
        assertEquals(14, PdfTopBarFontSize.spOf(0))
        assertEquals(16, PdfTopBarFontSize.spOf(1))
        assertEquals(18, PdfTopBarFontSize.spOf(2))
        assertEquals(16, PdfTopBarFontSize.spOf(99))
        assertEquals(16, PdfTopBarFontSize.spOf(-1))
        assertEquals(1, PdfTopBarFontSize.restoreIndex(99))
        assertEquals(0, PdfTopBarFontSize.step(0, -1))
        assertEquals(2, PdfTopBarFontSize.step(2, 1))
        assertEquals(2, PdfTopBarFontSize.step(1, 1))
        assertEquals("小", PdfTopBarFontSize.label(0))
        assertEquals("中", PdfTopBarFontSize.label(1))
        assertEquals("大", PdfTopBarFontSize.label(2))
    }

    @Test fun playerTopBarFontSizeRules() {
        assertEquals("__player_top_bar_font_size__", PlayerTopBarFontSize.PREF_KEY)
        assertEquals(listOf("标题小", "标题中", "标题大"), PlayerTopBarFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), PlayerTopBarFontSize.SP_VALUES)
        assertEquals(1, PlayerTopBarFontSize.DEFAULT_INDEX)
        assertEquals(16, PlayerTopBarFontSize.DEFAULT_SP)
        assertEquals(14, PlayerTopBarFontSize.spOf(0))
        assertEquals(16, PlayerTopBarFontSize.spOf(1))
        assertEquals(18, PlayerTopBarFontSize.spOf(2))
        assertEquals(16, PlayerTopBarFontSize.spOf(99))
        assertEquals(16, PlayerTopBarFontSize.spOf(-1))
        assertEquals(1, PlayerTopBarFontSize.restoreIndex(99))
        assertEquals(0, PlayerTopBarFontSize.step(0, -1))
        assertEquals(2, PlayerTopBarFontSize.step(2, 1))
        assertEquals(2, PlayerTopBarFontSize.step(1, 1))
        assertEquals(2, PlayerTopBarFontSize.next(1))
        assertEquals(2, PlayerTopBarFontSize.next(2))
        assertEquals("标题小", PlayerTopBarFontSize.label(0))
        assertEquals("标题中", PlayerTopBarFontSize.label(1))
        assertEquals("标题大", PlayerTopBarFontSize.label(2))
    }
}
