package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.MangaBookmark
import me.zhanghai.android.files.library.MangaHighlightPages
import me.zhanghai.android.files.reader.MangaNextChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B432 manga page jump labels, next chapter prompt display and bookmark current page. Hand computed from implementation.
class BmeBatch432MangaJumpChapterUiTest {

    @Test fun jumpLabels() {
        assertEquals("页码（1..20）", ReaderPageLine.jumpFieldLabel432(20))
        assertEquals("页码（1..1）", ReaderPageLine.jumpFieldLabel432(1))
        assertEquals("页码", ReaderPageLine.jumpFieldLabel432(0))
        assertEquals("页码", ReaderPageLine.jumpFieldLabel432(-3))
        assertEquals("超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpHelperText432())
        assertFalse(ReaderPageLine.jumpHelperText432().contains("滑条"))
    }

    @Test fun nextPromptDisplay() {
        val found = MangaNextChapter.Decision(
            MangaNextChapter.Reason.FOUND,
            MangaNextChapter.Entry("f:/tmp/ch2.zip", " 第02话.zip ", false)
        )
        assertEquals("下一话：第02话.zip", MangaNextChapter.nextPromptDisplay432(found))
        val last = MangaNextChapter.Decision(MangaNextChapter.Reason.LAST, null)
        assertEquals("已是最后一话", MangaNextChapter.nextPromptDisplay432(last))
        val unknown = MangaNextChapter.Decision(MangaNextChapter.Reason.UNKNOWN_CURRENT, null)
        assertEquals("已是最后一话", MangaNextChapter.nextPromptDisplay432(unknown))
        assertEquals("下一话： 第02话.zip", MangaNextChapter.promptFor(found).trim())
    }

    @Test fun isCurrentBookmarkPage() {
        val b = MangaBookmark(4, 20, 100L)
        assertTrue(MangaHighlightPages.isCurrentBookmarkPage432(b, 4, 20))
        assertFalse(MangaHighlightPages.isCurrentBookmarkPage432(b, 5, 20))
        assertFalse(MangaHighlightPages.isCurrentBookmarkPage432(b, 4, 0))
        assertTrue(MangaHighlightPages.isCurrentBookmarkPage432(b, 99, 20) == false)
        val old = MangaBookmark(99, 100, 100L)
        assertFalse(MangaHighlightPages.isCurrentBookmarkPage432(old, 19, 20))
        assertEquals(19, MangaHighlightPages.restorePage(old, 20))
        assertEquals("第 5 页 / 共 20 页", "第 " + (MangaHighlightPages.restorePage(b, 20) + 1) + " 页 / 共 " + MangaHighlightPages.displayTotal(b, 20) + " 页")
    }

    @Test fun regression367414417() {
        assertEquals("3-4 / 20", ReaderPageLine.bubblePageText417(2, 20, 2, false))
        assertEquals("19-20 / 20", ReaderPageLine.bubblePageText417(18, 20, 2, false))
        assertEquals(2, ReaderPageLine.perSpreadOfMode417(1))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(2))
        assertEquals("● 第 5 页", MangaHighlightPages.bookmarkPageText396("第 5 页", true))
        assertEquals("第 5 页", MangaHighlightPages.bookmarkPageText396("第 5 页", false))
    }
}
