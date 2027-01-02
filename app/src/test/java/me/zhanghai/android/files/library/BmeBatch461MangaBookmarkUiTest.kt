package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch461MangaBookmarkUiTest {

    @Test fun deleteBookmarkLabelByPage() {
        // pageIndex 0-based: label uses 1-based page number
        assertEquals("删除第 1 页书签", MangaHighlightPages.deleteBookmarkLabel461(0))
        assertEquals("删除第 13 页书签", MangaHighlightPages.deleteBookmarkLabel461(12))
        assertEquals("删除第 101 页书签", MangaHighlightPages.deleteBookmarkLabel461(100))
        // negative legacy page clamps to page 1 label, never page 0 or negative
        assertEquals("删除第 1 页书签", MangaHighlightPages.deleteBookmarkLabel461(-1))
        assertEquals("删除第 1 页书签", MangaHighlightPages.deleteBookmarkLabel461(-50))
    }

    @Test fun bookmarkTimeTextCurrentMarker() {
        // current page: dot prefix merged onto the time string
        assertEquals("● 03-05 12:30", MangaHighlightPages.bookmarkTimeText461("03-05 12:30", true))
        // non-current: unchanged
        assertEquals("03-05 12:30", MangaHighlightPages.bookmarkTimeText461("03-05 12:30", false))
        // surrounding whitespace trimmed in both states
        assertEquals("● 03-05 12:30", MangaHighlightPages.bookmarkTimeText461("  03-05 12:30  ", true))
        assertEquals("03-05 12:30", MangaHighlightPages.bookmarkTimeText461("  03-05 12:30  ", false))
        // empty or blank time returns empty so the caller renders no row
        assertEquals("", MangaHighlightPages.bookmarkTimeText461("", true))
        assertEquals("", MangaHighlightPages.bookmarkTimeText461("   ", false))
    }

    @Test fun existingPageTextAndCurrentRegression() {
        // batch 396 page text: current gets dot prefix, non-current unchanged
        assertEquals("● 第 5 页", MangaHighlightPages.bookmarkPageText396("第 5 页", true))
        assertEquals("第 5 页", MangaHighlightPages.bookmarkPageText396("第 5 页", false))
        // batch 432 current-page判定 regression: unknown total never current
        val b = MangaBookmark(4, 20, 1000L)
        assertEquals(true, MangaHighlightPages.isCurrentBookmarkPage432(b, 4, 20))
        assertEquals(false, MangaHighlightPages.isCurrentBookmarkPage432(b, 5, 20))
        assertEquals(false, MangaHighlightPages.isCurrentBookmarkPage432(b, 4, 0))
    }
}
