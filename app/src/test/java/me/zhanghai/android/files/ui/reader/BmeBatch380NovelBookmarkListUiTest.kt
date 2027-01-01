package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.EntryNotes
import me.zhanghai.android.files.library.NovelBookmark
import me.zhanghai.android.files.library.NovelBookmarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch380NovelBookmarkListUiTest {

    @Test fun chapterLineAndTimeLine() {
        assertEquals("第 3 章 · 第 2 段", NovelBookmarkListUi380.chapterLine380(2, 1))
        assertEquals("第 3 章", NovelBookmarkListUi380.chapterLine380(2, -1))
        assertEquals("第 3 章 · 第 2 段", NovelBookmarkListUi380.noteChapterLine380(2, 1))
        assertEquals("", NovelBookmarkListUi380.timeLine380(0L))
        assertEquals("", NovelBookmarkListUi380.timeLine380(-5L))
        assertEquals(16, NovelBookmarkListUi380.timeLine380(1L).length)
        assertEquals(NovelBookmarkListUi380.timeLine380(1700000000000L), NovelBookmarkListUi380.bookmarkTimeLine380(1700000000000L))
        assertEquals(16, NovelBookmarkListUi380.timeLine380(1700000000000L).length)
    }

    @Test fun noteClampAndRegression() {
        assertEquals(200, EntryNotes.MAX_NOTE_CHARS)
        assertEquals("abc", "abc".take(EntryNotes.MAX_NOTE_CHARS))
        assertEquals(200, "a".repeat(250).take(EntryNotes.MAX_NOTE_CHARS).length)
        assertEquals(250, "a".repeat(250).length)
        assertTrue(NovelBookmarkListUi380.hasRowNote380(" 备注 "))
        assertFalse(NovelBookmarkListUi380.hasRowNote380("   "))
        assertFalse(NovelBookmarkListUi380.hasRowNote380(null))
        assertEquals("第 1 章 · 第 1 段", NovelBookmarkListUi380.chapterLine380(0, 0))
        assertTrue(NovelBookmarks.contains(listOf(NovelBookmark(1, 0f, 2, 5L, "x")), NovelBookmark(1, 0.5f, 2, 9L, "y")))
        assertEquals(14, NovelBookmarkFontSize.excerptSp(1))
        assertEquals(11, NovelBookmarkFontSize.secondarySp(1))
    }
}
