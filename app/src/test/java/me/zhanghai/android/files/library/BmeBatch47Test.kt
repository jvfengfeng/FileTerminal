package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaBookmarkRowHeight
import me.zhanghai.android.files.ui.reader.NovelBookmarkRowHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch47Test {

    @Test fun librarySearchFontSizeRules() {
        assertEquals("library_search_font_size", LibrarySearchFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), LibrarySearchFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), LibrarySearchFontSize.SP_VALUES)
        assertEquals(1, LibrarySearchFontSize.DEFAULT_INDEX)
        assertEquals(16, LibrarySearchFontSize.DEFAULT_SP)
        assertEquals(14, LibrarySearchFontSize.spOf(0))
        assertEquals(16, LibrarySearchFontSize.spOf(1))
        assertEquals(18, LibrarySearchFontSize.spOf(2))
        assertEquals(16, LibrarySearchFontSize.spOf(99))
        assertEquals(16, LibrarySearchFontSize.spOf(-1))
        assertEquals(1, LibrarySearchFontSize.restoreIndex(99))
        assertEquals(0, LibrarySearchFontSize.step(0, -1))
        assertEquals(2, LibrarySearchFontSize.step(2, 1))
        assertEquals(2, LibrarySearchFontSize.step(1, 1))
        assertEquals("小", LibrarySearchFontSize.label(0))
        assertEquals("中", LibrarySearchFontSize.label(1))
        assertEquals("大", LibrarySearchFontSize.label(2))
        assertTrue(LibrarySearchFontSize.spOf(0) < LibrarySearchFontSize.spOf(1))
        assertTrue(LibrarySearchFontSize.spOf(1) < LibrarySearchFontSize.spOf(2))
    }

    @Test fun mangaBookmarkRowHeightRules() {
        assertEquals("bookmark_row_height", MangaBookmarkRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), MangaBookmarkRowHeight.LABELS)
        assertEquals(listOf(44, 52, 60), MangaBookmarkRowHeight.DP_VALUES)
        assertEquals(1, MangaBookmarkRowHeight.DEFAULT_INDEX)
        assertEquals(52, MangaBookmarkRowHeight.DEFAULT_DP)
        assertEquals(44, MangaBookmarkRowHeight.dpOf(0))
        assertEquals(52, MangaBookmarkRowHeight.dpOf(1))
        assertEquals(60, MangaBookmarkRowHeight.dpOf(2))
        assertEquals(52, MangaBookmarkRowHeight.dpOf(99))
        assertEquals(52, MangaBookmarkRowHeight.dpOf(-1))
        assertEquals(1, MangaBookmarkRowHeight.restoreIndex(99))
        assertEquals(0, MangaBookmarkRowHeight.step(0, -1))
        assertEquals(2, MangaBookmarkRowHeight.step(2, 1))
        assertEquals(2, MangaBookmarkRowHeight.step(1, 1))
        assertEquals("紧凑", MangaBookmarkRowHeight.label(0))
        assertEquals("标准", MangaBookmarkRowHeight.label(1))
        assertEquals("宽松", MangaBookmarkRowHeight.label(2))
        assertTrue(MangaBookmarkRowHeight.dpOf(0) < MangaBookmarkRowHeight.dpOf(1))
        assertTrue(MangaBookmarkRowHeight.dpOf(1) < MangaBookmarkRowHeight.dpOf(2))
    }

    @Test fun novelBookmarkRowHeightRules() {
        assertEquals("bookmark_row_height", NovelBookmarkRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), NovelBookmarkRowHeight.LABELS)
        assertEquals(listOf(44, 52, 60), NovelBookmarkRowHeight.DP_VALUES)
        assertEquals(1, NovelBookmarkRowHeight.DEFAULT_INDEX)
        assertEquals(52, NovelBookmarkRowHeight.DEFAULT_DP)
        assertEquals(44, NovelBookmarkRowHeight.dpOf(0))
        assertEquals(52, NovelBookmarkRowHeight.dpOf(1))
        assertEquals(60, NovelBookmarkRowHeight.dpOf(2))
        assertEquals(52, NovelBookmarkRowHeight.dpOf(99))
        assertEquals(52, NovelBookmarkRowHeight.dpOf(-1))
        assertEquals(1, NovelBookmarkRowHeight.restoreIndex(99))
        assertEquals(0, NovelBookmarkRowHeight.step(0, -1))
        assertEquals(2, NovelBookmarkRowHeight.step(2, 1))
        assertEquals(2, NovelBookmarkRowHeight.step(1, 1))
        assertEquals("紧凑", NovelBookmarkRowHeight.label(0))
        assertEquals("标准", NovelBookmarkRowHeight.label(1))
        assertEquals("宽松", NovelBookmarkRowHeight.label(2))
        assertTrue(NovelBookmarkRowHeight.dpOf(0) < NovelBookmarkRowHeight.dpOf(1))
        assertTrue(NovelBookmarkRowHeight.dpOf(1) < NovelBookmarkRowHeight.dpOf(2))
    }
}
