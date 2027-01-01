package me.zhanghai.android.files.reader

import me.zhanghai.android.files.ui.reader.NovelBookmarkListUi380
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B429 novel toc title fallback, bookmark current chapter mark and chapter title. Hand computed from implementation.
class BmeBatch429NovelTocBookmarkUiTest {

    @Test fun tocTitleDisplay() {
        // non blank title kept trimmed; blank falls back to one based chapter wording; empty book blank
        assertEquals("第一章 起始", ChapterProgress.tocTitleDisplay429(" 第一章 起始 ", 0, 10))
        assertEquals("第 3 章", ChapterProgress.tocTitleDisplay429("", 2, 10))
        assertEquals("第 3 章", ChapterProgress.tocTitleDisplay429(null, 2, 10))
        assertEquals("第 3 章", ChapterProgress.tocTitleDisplay429("   ", 2, 10))
        assertEquals("", ChapterProgress.tocTitleDisplay429("", 0, 0))
        assertEquals("第 1 章", ChapterProgress.tocTitleDisplay429("", -5, 10))
        assertEquals("第 10 章", ChapterProgress.tocTitleDisplay429("", 99, 10))
    }

    @Test fun isCurrentChapter() {
        assertTrue(NovelBookmarkListUi380.isCurrentChapter429(2, 2, 10))
        assertFalse(NovelBookmarkListUi380.isCurrentChapter429(1, 2, 10))
        assertFalse(NovelBookmarkListUi380.isCurrentChapter429(3, 2, 10))
        assertFalse(NovelBookmarkListUi380.isCurrentChapter429(0, 0, 0))
        assertTrue(NovelBookmarkListUi380.isCurrentChapter429(9, 99, 10))
        assertTrue(NovelBookmarkListUi380.isCurrentChapter429(0, -5, 10))
    }

    @Test fun bookmarkChapterTitle() {
        assertEquals("第三章 归来", NovelBookmarkListUi380.bookmarkChapterTitle429(" 第三章 归来 ", 2, 10))
        assertEquals("第 3 章", NovelBookmarkListUi380.bookmarkChapterTitle429(null, 2, 10))
        assertEquals("第 3 章", NovelBookmarkListUi380.bookmarkChapterTitle429("  ", 2, 10))
        assertEquals("", NovelBookmarkListUi380.bookmarkChapterTitle429(null, 0, 0))
        assertEquals("第 1 章", NovelBookmarkListUi380.bookmarkChapterTitle429(null, -1, 10))
    }

    @Test fun regression364380384() {
        assertTrue(ChapterProgress.isHighlightedRow(2, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(1, 2, 10))
        assertEquals("3/10", ChapterProgress.tocIndexText363(2, 10))
        assertEquals("3", ChapterProgress.tocIndexText384(2, 10))
        assertEquals("", ChapterProgress.tocIndexText384(0, 0))
        assertEquals("第 3 章 · 第 2 段", NovelBookmarkListUi380.chapterLine380(2, 1))
        assertEquals("第 3 章", NovelBookmarkListUi380.chapterLine380(2, -1))
        assertEquals("✓ ", ChapterProgress.marker(ChapterProgress.State.READ))
        assertEquals("● ", ChapterProgress.marker(ChapterProgress.State.CURRENT))
        assertEquals("（当前）", ChapterProgress.suffixText(ChapterProgress.State.CURRENT))
        assertEquals("", ChapterProgress.suffixText(ChapterProgress.State.UNREAD))
    }
}
