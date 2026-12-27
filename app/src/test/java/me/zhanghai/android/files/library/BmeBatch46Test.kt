package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.PlayerSettingRowHeight
import me.zhanghai.android.files.ui.reader.PdfSettingRowHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch46Test {

    @Test fun filterChipFontSizeRules() {
        assertEquals("filter_chip_font_size", FilterChipFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), FilterChipFontSize.LABELS)
        assertEquals(listOf(10, 12, 14), FilterChipFontSize.SP_VALUES)
        assertEquals(1, FilterChipFontSize.DEFAULT_INDEX)
        assertEquals(12, FilterChipFontSize.DEFAULT_SP)
        assertEquals(10, FilterChipFontSize.spOf(0))
        assertEquals(12, FilterChipFontSize.spOf(1))
        assertEquals(14, FilterChipFontSize.spOf(2))
        assertEquals(12, FilterChipFontSize.spOf(99))
        assertEquals(12, FilterChipFontSize.spOf(-1))
        assertEquals(1, FilterChipFontSize.restoreIndex(99))
        assertEquals(0, FilterChipFontSize.step(0, -1))
        assertEquals(2, FilterChipFontSize.step(2, 1))
        assertEquals(2, FilterChipFontSize.step(1, 1))
        assertEquals("小", FilterChipFontSize.label(0))
        assertEquals("中", FilterChipFontSize.label(1))
        assertEquals("大", FilterChipFontSize.label(2))
        assertTrue(FilterChipFontSize.spOf(0) < FilterChipFontSize.spOf(1))
        assertTrue(FilterChipFontSize.spOf(1) < FilterChipFontSize.spOf(2))
    }

    @Test fun pdfSettingRowHeightRules() {
        assertEquals("setting_row_height", PdfSettingRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), PdfSettingRowHeight.LABELS)
        assertEquals(listOf(36, 44, 52), PdfSettingRowHeight.DP_VALUES)
        assertEquals(1, PdfSettingRowHeight.DEFAULT_INDEX)
        assertEquals(44, PdfSettingRowHeight.DEFAULT_DP)
        assertEquals(36, PdfSettingRowHeight.dpOf(0))
        assertEquals(44, PdfSettingRowHeight.dpOf(1))
        assertEquals(52, PdfSettingRowHeight.dpOf(2))
        assertEquals(44, PdfSettingRowHeight.dpOf(99))
        assertEquals(44, PdfSettingRowHeight.dpOf(-1))
        assertEquals(1, PdfSettingRowHeight.restoreIndex(99))
        assertEquals(0, PdfSettingRowHeight.step(0, -1))
        assertEquals(2, PdfSettingRowHeight.step(2, 1))
        assertEquals(2, PdfSettingRowHeight.step(1, 1))
        assertEquals("紧凑", PdfSettingRowHeight.label(0))
        assertEquals("标准", PdfSettingRowHeight.label(1))
        assertEquals("宽松", PdfSettingRowHeight.label(2))
        assertTrue(PdfSettingRowHeight.dpOf(0) < PdfSettingRowHeight.dpOf(1))
        assertTrue(PdfSettingRowHeight.dpOf(1) < PdfSettingRowHeight.dpOf(2))
    }

    @Test fun playerSettingRowHeightRules() {
        assertEquals("__setting_row_height__", PlayerSettingRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), PlayerSettingRowHeight.LABELS)
        assertEquals(listOf(36, 44, 52), PlayerSettingRowHeight.DP_VALUES)
        assertEquals(1, PlayerSettingRowHeight.DEFAULT_INDEX)
        assertEquals(44, PlayerSettingRowHeight.DEFAULT_DP)
        assertEquals(36, PlayerSettingRowHeight.dpOf(0))
        assertEquals(44, PlayerSettingRowHeight.dpOf(1))
        assertEquals(52, PlayerSettingRowHeight.dpOf(2))
        assertEquals(44, PlayerSettingRowHeight.dpOf(99))
        assertEquals(44, PlayerSettingRowHeight.dpOf(-1))
        assertEquals(1, PlayerSettingRowHeight.restoreIndex(99))
        assertEquals(0, PlayerSettingRowHeight.step(0, -1))
        assertEquals(2, PlayerSettingRowHeight.step(2, 1))
        assertEquals(2, PlayerSettingRowHeight.step(1, 1))
        assertEquals(2, PlayerSettingRowHeight.next(1))
        assertEquals(2, PlayerSettingRowHeight.next(2))
        assertEquals("紧凑", PlayerSettingRowHeight.label(0))
        assertEquals("标准", PlayerSettingRowHeight.label(1))
        assertEquals("宽松", PlayerSettingRowHeight.label(2))
        assertTrue(PlayerSettingRowHeight.dpOf(0) < PlayerSettingRowHeight.dpOf(1))
        assertTrue(PlayerSettingRowHeight.dpOf(1) < PlayerSettingRowHeight.dpOf(2))
    }
}
