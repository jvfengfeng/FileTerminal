package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class BmeBatch462PdfBookmarkUiTest {

    @Test fun isCurrentPageBookmarked462() {
        val list = listOf(PdfBookmark(4, 20, 1000L), PdfBookmark(9, 20, 1000L))
        assertTrue(PdfBookmarks.isCurrentPageBookmarked462(list, 4, 20))
        assertFalse(PdfBookmarks.isCurrentPageBookmarked462(list, 5, 20))
        assertTrue(PdfBookmarks.isCurrentPageBookmarked462(list, 9, 20))
        assertFalse(PdfBookmarks.isCurrentPageBookmarked462(list, 4, 0))
        assertFalse(PdfBookmarks.isCurrentPageBookmarked462(list, 4, -3))
        assertTrue(PdfBookmarks.isCurrentPageBookmarked462(list, 9, 10))
        assertFalse(PdfBookmarks.isCurrentPageBookmarked462(list, 9, 5))
        assertFalse(PdfBookmarks.isCurrentPageBookmarked462(emptyList(), 0, 20))
        assertFalse(PdfBookmarks.isCurrentPageBookmarked462(list, 99, 20))
    }

    @Test fun deleteAndNoteLabels462() {
        assertEquals("删除第 1 页书签", PdfBookmarks.deleteBookmarkLabel462(0))
        assertEquals("删除第 13 页书签", PdfBookmarks.deleteBookmarkLabel462(12))
        assertEquals("删除第 1 页书签", PdfBookmarks.deleteBookmarkLabel462(-7))
        assertEquals("编辑第 1 页书签备注", PdfBookmarks.noteBookmarkLabel462(0))
        assertEquals("编辑第 101 页书签备注", PdfBookmarks.noteBookmarkLabel462(100))
        assertEquals("编辑第 1 页书签备注", PdfBookmarks.noteBookmarkLabel462(-1))
    }

    @Test fun bookmarkTimeText462() {
        assertEquals("● 03-05 12:30", PdfBookmarks.bookmarkTimeText462("03-05 12:30", true))
        assertEquals("03-05 12:30", PdfBookmarks.bookmarkTimeText462("03-05 12:30", false))
        assertEquals("● 03-05 12:30", PdfBookmarks.bookmarkTimeText462("  03-05 12:30  ", true))
        assertEquals("03-05 12:30", PdfBookmarks.bookmarkTimeText462("  03-05 12:30  ", false))
        assertEquals("", PdfBookmarks.bookmarkTimeText462("", true))
        assertEquals("", PdfBookmarks.bookmarkTimeText462("   ", false))
    }

    @Test fun existingCurrentAndRestoreRegression462() {
        val b = PdfBookmark(4, 20, 1000L)
        assertTrue(PdfBookmarks.isCurrent372(b, 4, 20))
        assertFalse(PdfBookmarks.isCurrent372(b, 5, 20))
        assertEquals(9, PdfBookmarks.restorePage(PdfBookmark(99, 20, 0L), 10))
        assertEquals(19, PdfBookmarks.restorePage(PdfBookmark(99, 20, 0L), 0))
        assertEquals(10, PdfBookmarks.displayTotal(b, 10))
        assertEquals(20, PdfBookmarks.displayTotal(b, 0))
    }
}
