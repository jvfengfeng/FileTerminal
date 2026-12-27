package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaTopBarFontSize
import me.zhanghai.android.files.ui.reader.SearchResultFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch41Test {

    @Test fun gridTitleFontSizeRules() {
        assertEquals("grid_title_font_size", GridTitleFontSize.PREF_KEY)
        assertEquals(listOf("标题小", "标题中", "标题大"), GridTitleFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), GridTitleFontSize.SP_VALUES)
        assertEquals(1, GridTitleFontSize.DEFAULT_INDEX)
        assertEquals(16, GridTitleFontSize.DEFAULT_SP)
        assertEquals(14, GridTitleFontSize.spOf(0))
        assertEquals(16, GridTitleFontSize.spOf(1))
        assertEquals(18, GridTitleFontSize.spOf(2))
        assertEquals(16, GridTitleFontSize.spOf(99))
        assertEquals(16, GridTitleFontSize.spOf(-1))
        assertEquals(1, GridTitleFontSize.restoreIndex(99))
        assertEquals(16, GridTitleFontSize.lineHeightSpOf(0))
        assertEquals(18, GridTitleFontSize.lineHeightSpOf(1))
        assertEquals(20, GridTitleFontSize.lineHeightSpOf(2))
        assertEquals(0, GridTitleFontSize.step(0, -1))
        assertEquals(2, GridTitleFontSize.step(2, 1))
        assertEquals(2, GridTitleFontSize.step(1, 1))
        assertEquals("标题小", GridTitleFontSize.label(0))
        assertEquals("标题中", GridTitleFontSize.label(1))
        assertEquals("标题大", GridTitleFontSize.label(2))
        assertTrue(GridTitleFontSize.spOf(0) < GridTitleFontSize.spOf(1))
        assertTrue(GridTitleFontSize.spOf(1) < GridTitleFontSize.spOf(2))
    }

    @Test fun mangaTopBarFontSizeRules() {
        assertEquals("top_bar_font_size", MangaTopBarFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), MangaTopBarFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), MangaTopBarFontSize.SP_VALUES)
        assertEquals(1, MangaTopBarFontSize.DEFAULT_INDEX)
        assertEquals(16, MangaTopBarFontSize.DEFAULT_SP)
        assertEquals(14, MangaTopBarFontSize.spOf(0))
        assertEquals(16, MangaTopBarFontSize.spOf(1))
        assertEquals(18, MangaTopBarFontSize.spOf(2))
        assertEquals(16, MangaTopBarFontSize.spOf(99))
        assertEquals(16, MangaTopBarFontSize.spOf(-1))
        assertEquals(1, MangaTopBarFontSize.restoreIndex(99))
        assertEquals(0, MangaTopBarFontSize.step(0, -1))
        assertEquals(2, MangaTopBarFontSize.step(2, 1))
        assertEquals(2, MangaTopBarFontSize.step(1, 1))
        assertEquals("小", MangaTopBarFontSize.label(0))
        assertEquals("中", MangaTopBarFontSize.label(1))
        assertEquals("大", MangaTopBarFontSize.label(2))
    }

    @Test fun searchResultFontSizeRules() {
        assertEquals("search_result_font_size", SearchResultFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), SearchResultFontSize.LABELS)
        assertEquals(listOf(12, 14, 16), SearchResultFontSize.SP_VALUES)
        assertEquals(1, SearchResultFontSize.DEFAULT_INDEX)
        assertEquals(14, SearchResultFontSize.DEFAULT_SP)
        assertEquals(12, SearchResultFontSize.spOf(0))
        assertEquals(14, SearchResultFontSize.spOf(1))
        assertEquals(16, SearchResultFontSize.spOf(2))
        assertEquals(14, SearchResultFontSize.spOf(99))
        assertEquals(14, SearchResultFontSize.spOf(-1))
        assertEquals(1, SearchResultFontSize.restoreIndex(99))
        assertEquals(14, SearchResultFontSize.titleSpOf(0))
        assertEquals(16, SearchResultFontSize.titleSpOf(1))
        assertEquals(18, SearchResultFontSize.titleSpOf(2))
        assertTrue(SearchResultFontSize.titleSpOf(0) > SearchResultFontSize.spOf(0))
        assertTrue(SearchResultFontSize.titleSpOf(1) > SearchResultFontSize.spOf(1))
        assertTrue(SearchResultFontSize.titleSpOf(2) > SearchResultFontSize.spOf(2))
        assertEquals(0, SearchResultFontSize.step(0, -1))
        assertEquals(2, SearchResultFontSize.step(2, 1))
        assertEquals(2, SearchResultFontSize.step(1, 1))
        assertEquals("小", SearchResultFontSize.label(0))
        assertEquals("中", SearchResultFontSize.label(1))
        assertEquals("大", SearchResultFontSize.label(2))
    }
}
