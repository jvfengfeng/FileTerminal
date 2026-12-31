package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch375LibrarySearchBarUiTest {
    @Test fun searchClearVisibility() {
        assertFalse(LibrarySearchBarUi.shouldShowSearchClear375(null))
        assertFalse(LibrarySearchBarUi.shouldShowSearchClear375(""))
        assertTrue(LibrarySearchBarUi.shouldShowSearchClear375(" "))
        assertTrue(LibrarySearchBarUi.shouldShowSearchClear375("标题"))
    }
    @Test fun tagChipLabelTruncation() {
        assertEquals("# 科幻 · 3", LibrarySearchBarUi.tagChipLabel375("科幻", 3))
        assertEquals("# abcdefghijkl · 0", LibrarySearchBarUi.tagChipLabel375("abcdefghijkl", 0))
        assertEquals("# abcdefghijk… · 12", LibrarySearchBarUi.tagChipLabel375("abcdefghijklmnop", 12))
        assertEquals("# abcdefghijk… · 0", LibrarySearchBarUi.tagChipLabel375("abcdefghijklmnop", -2))
        assertEquals("#  · 5", LibrarySearchBarUi.tagChipLabel375(null, 5))
        assertEquals("# 科幻 · 3", LibrarySearchBarUi.tagChipLabel375("  科幻  ", 3))
    }
    @Test fun groupFilterNameTruncation() {
        assertEquals("我的分组", LibrarySearchBarUi.groupFilterName375("我的分组"))
        assertEquals("", LibrarySearchBarUi.groupFilterName375(null))
        assertEquals("abcdefghijklmnopqrstuvw…", LibrarySearchBarUi.groupFilterName375("abcdefghijklmnopqrstuvwxyz"))
        assertEquals("abcdefghijklmnopqrstuvwx", LibrarySearchBarUi.groupFilterName375("abcdefghijklmnopqrstuvwx"))
    }
}
