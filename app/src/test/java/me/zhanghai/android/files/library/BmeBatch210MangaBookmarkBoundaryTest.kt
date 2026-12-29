package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第210批：漫画书签与收藏页边界纯逻辑单测（断言手工复算）。
class BmeBatch210MangaBookmarkBoundaryTest {

    @Test fun removeByStoredBookmarkRemovesOldOutOfRange() {
        val old = listOf(MangaBookmark(19, 20, 100L, "n19"), MangaBookmark(5, 20, 200L, "n5"))
        val out = MangaHighlightPages.removeBookmark(old, MangaBookmark(19, 20, 100L))
        assertEquals(listOf(5), out.map { it.pageIndex })
    }

    @Test fun removeByStoredBookmarkPageOnly() {
        val old = listOf(MangaBookmark(5, 20, 100L, "记"))
        val out = MangaHighlightPages.removeBookmark(old, MangaBookmark(5, 99, 999L, "别的"))
        assertEquals(emptyList<Int>(), out.map { it.pageIndex })
    }

    @Test fun restoreDedupRestoresClampedUnique() {
        val stored = listOf(MangaBookmark(5, 20, 200L), MangaBookmark(19, 20, 100L), MangaBookmark(5, 20, 300L))
        val out = MangaHighlightPages.restoreList(stored, 10)
        assertEquals(listOf(5, 9), out.map { it.pageIndex })
        assertEquals(listOf(200L, 100L), out.map { it.createdAt })
        assertTrue(out.all { it.totalPages == 10 })
    }

    @Test fun restoreDedupUnknownTotalUsesOwnClamp() {
        val stored = listOf(MangaBookmark(99, 20, 100L), MangaBookmark(19, 20, 200L))
        val out = MangaHighlightPages.restoreList(stored, 0)
        assertEquals(listOf(19), out.map { it.pageIndex })
        assertEquals(100L, out.first().createdAt)
    }

    @Test fun removePageDoesNotDeleteOutOfRangeCurrentClampSymmetric() {
        val old = listOf(MangaBookmark(19, 20, 100L))
        assertEquals(listOf(19), MangaHighlightPages.removePage(old, 9, 10).map { it.pageIndex })
    }
}
