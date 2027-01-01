package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch451LibrarySortFilterUiTest {
    @Test fun toolbarStatsText() {
        assertEquals("共 5 项 · 进行中 2 · 已读完 1", LibrarySearchBarUi.toolbarStatsText451(5, 2, 1, 0, 0, 0L, "…", false))
        assertEquals("共 5 项 · 进行中 2 · 已读完 1 · 平均 40%", LibrarySearchBarUi.toolbarStatsText451(5, 2, 1, 3, 40, 0L, "…", false))
        assertEquals("共 5 项 · 进行中 2 · 已读完 1 · 平均 40% · 累计时长 2小时5分", LibrarySearchBarUi.toolbarStatsText451(5, 2, 1, 3, 40, 7500000L, "2小时5分", false))
        assertEquals("", LibrarySearchBarUi.toolbarStatsText451(5, 2, 1, 3, 40, 7500000L, "2小时5分", true))
        assertEquals("共 0 项 · 进行中 0 · 已读完 0", LibrarySearchBarUi.toolbarStatsText451(-1, -2, -3, -1, -9, -5L, "  ", false))
        assertEquals("共 1 项 · 进行中 0 · 已读完 0 · 平均 50%", LibrarySearchBarUi.toolbarStatsText451(1, 0, 0, 2, 50, 1000L, "  ", false))
    }
    @Test fun groupFilterStaleAndHint() {
        assertTrue(LibrarySearchBarUi.groupFilterClearsWhenMissing451("g1", false))
        assertFalse(LibrarySearchBarUi.groupFilterClearsWhenMissing451("g1", true))
        assertFalse(LibrarySearchBarUi.groupFilterClearsWhenMissing451(null, false))
        assertFalse(LibrarySearchBarUi.groupFilterClearsWhenMissing451(null, true))
        assertEquals("仅未分组区按此分组筛选；分组区拼贴保持原样", LibrarySearchBarUi.groupFilterHint451(true))
        assertEquals("", LibrarySearchBarUi.groupFilterHint451(false))
    }
    @Test fun regressions() {
        assertFalse(MediaLibraryQuery.sortMenuShowsCurrentMark())
        assertEquals("清空", MediaLibraryQuery.clearTagsButtonText(2))
        assertEquals("# 科幻 · 3", LibrarySearchBarUi.tagChipLabel375("科幻", 3))
        assertEquals(24, LibrarySearchBarUi.groupFilterName375("abcdefghijklmnopqrstuvwx").length)
        assertEquals(2, MediaLibraryQuery.tagChipCount(mapOf("科幻" to 2), " 科幻 "))
    }
}

