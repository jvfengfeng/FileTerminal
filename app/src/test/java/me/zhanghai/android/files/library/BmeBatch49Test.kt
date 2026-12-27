package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaTocRowHeight
import me.zhanghai.android.files.ui.reader.SearchResultRowHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch49Test {

    @Test fun bottomNavFontSizeRules() {
        assertEquals("bottom_nav_font_size", BottomNavFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), BottomNavFontSize.LABELS)
        assertEquals(listOf(12, 14, 16), BottomNavFontSize.SP_VALUES)
        assertEquals(1, BottomNavFontSize.DEFAULT_INDEX)
        assertEquals(14, BottomNavFontSize.DEFAULT_SP)
        assertEquals(12, BottomNavFontSize.spOf(0))
        assertEquals(14, BottomNavFontSize.spOf(1))
        assertEquals(16, BottomNavFontSize.spOf(2))
        assertEquals(14, BottomNavFontSize.spOf(99))
        assertEquals(14, BottomNavFontSize.spOf(-1))
        assertEquals(1, BottomNavFontSize.restoreIndex(99))
        assertEquals(0, BottomNavFontSize.step(0, -1))
        assertEquals(2, BottomNavFontSize.step(2, 1))
        assertEquals(2, BottomNavFontSize.step(1, 1))
        assertEquals("小", BottomNavFontSize.label(0))
        assertEquals("中", BottomNavFontSize.label(1))
        assertEquals("大", BottomNavFontSize.label(2))
        assertTrue(BottomNavFontSize.spOf(0) < BottomNavFontSize.spOf(1))
        assertTrue(BottomNavFontSize.spOf(1) < BottomNavFontSize.spOf(2))
    }

    @Test fun mangaTocRowHeightRules() {
        assertEquals("toc_row_height", MangaTocRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), MangaTocRowHeight.LABELS)
        assertEquals(listOf(44, 52, 60), MangaTocRowHeight.DP_VALUES)
        assertEquals(1, MangaTocRowHeight.DEFAULT_INDEX)
        assertEquals(52, MangaTocRowHeight.DEFAULT_DP)
        assertEquals(44, MangaTocRowHeight.dpOf(0))
        assertEquals(52, MangaTocRowHeight.dpOf(1))
        assertEquals(60, MangaTocRowHeight.dpOf(2))
        assertEquals(52, MangaTocRowHeight.dpOf(99))
        assertEquals(52, MangaTocRowHeight.dpOf(-1))
        assertEquals(1, MangaTocRowHeight.restoreIndex(99))
        assertEquals(0, MangaTocRowHeight.step(0, -1))
        assertEquals(2, MangaTocRowHeight.step(2, 1))
        assertEquals(2, MangaTocRowHeight.step(1, 1))
        assertEquals("紧凑", MangaTocRowHeight.label(0))
        assertEquals("标准", MangaTocRowHeight.label(1))
        assertEquals("宽松", MangaTocRowHeight.label(2))
        assertTrue(MangaTocRowHeight.dpOf(0) < MangaTocRowHeight.dpOf(1))
        assertTrue(MangaTocRowHeight.dpOf(1) < MangaTocRowHeight.dpOf(2))
    }

    @Test fun searchResultRowHeightRules() {
        assertEquals("search_result_row_height", SearchResultRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), SearchResultRowHeight.LABELS)
        assertEquals(listOf(44, 52, 60), SearchResultRowHeight.DP_VALUES)
        assertEquals(1, SearchResultRowHeight.DEFAULT_INDEX)
        assertEquals(52, SearchResultRowHeight.DEFAULT_DP)
        assertEquals(44, SearchResultRowHeight.dpOf(0))
        assertEquals(52, SearchResultRowHeight.dpOf(1))
        assertEquals(60, SearchResultRowHeight.dpOf(2))
        assertEquals(52, SearchResultRowHeight.dpOf(99))
        assertEquals(52, SearchResultRowHeight.dpOf(-1))
        assertEquals(1, SearchResultRowHeight.restoreIndex(99))
        assertEquals(0, SearchResultRowHeight.step(0, -1))
        assertEquals(2, SearchResultRowHeight.step(2, 1))
        assertEquals(2, SearchResultRowHeight.step(1, 1))
        assertEquals("紧凑", SearchResultRowHeight.label(0))
        assertEquals("标准", SearchResultRowHeight.label(1))
        assertEquals("宽松", SearchResultRowHeight.label(2))
        assertTrue(SearchResultRowHeight.dpOf(0) < SearchResultRowHeight.dpOf(1))
        assertTrue(SearchResultRowHeight.dpOf(1) < SearchResultRowHeight.dpOf(2))
    }
}
