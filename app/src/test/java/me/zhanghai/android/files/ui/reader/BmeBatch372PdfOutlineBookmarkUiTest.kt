package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.PdfBookmark
import me.zhanghai.android.files.library.PdfBookmarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch372PdfOutlineBookmarkUiTest {

    @Test fun outlineCurrent() {
        assertTrue(PdfOutline.isCurrent372(5, 5))
        assertFalse(PdfOutline.isCurrent372(4, 5))
        assertFalse(PdfOutline.isCurrent372(6, 5))
        assertTrue(PdfOutline.isCurrent372(0, 0))
    }

    @Test fun outlineIndent() {
        assertEquals(8, PdfOutline.indentDp372(0))
        assertEquals(24, PdfOutline.indentDp372(1))
        assertEquals(40, PdfOutline.indentDp372(2))
        assertEquals(56, PdfOutline.indentDp372(3))
        assertEquals(56, PdfOutline.indentDp372(9))
        assertEquals(8, PdfOutline.indentDp372(-1))
    }

    @Test fun bookmarkCurrent() {
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(4, 20, 100L), 4, 20))
        assertFalse(PdfBookmarks.isCurrent372(PdfBookmark(4, 20, 100L), 5, 20))
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(19, 20, 100L), 19, 0))
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(99, 100, 100L), 19, 20))
    }

    @Test fun bookmarkRegression() {
        assertEquals(4, PdfBookmarks.restorePage(PdfBookmark(4, 20, 100L), 20))
        assertEquals(19, PdfBookmarks.restorePage(PdfBookmark(99, 100, 100L), 20))
        assertEquals(20, PdfBookmarks.displayTotal(PdfBookmark(4, 100, 100L), 20))
        assertTrue(PdfBookmarks.containsPage(listOf(PdfBookmark(4, 20, 100L)), 4, 20))
    }
}
