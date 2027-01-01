package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第396批 漫画阅读器书签列表与页码导航 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch396MangaBookmarkUiTest {

    @Test fun currentPageMark() {
        // 当前页行首加圆点标记：勾1+空格1+原页码文
        assertEquals("● 第 5 页 / 共 20 页", MangaHighlightPages.bookmarkPageText396("第 5 页 / 共 20 页", true))
        assertEquals(16, MangaHighlightPages.bookmarkPageText396("第 5 页 / 共 20 页", true).length)
        // 普通书签原样（共14字）
        assertEquals("第 5 页 / 共 20 页", MangaHighlightPages.bookmarkPageText396("第 5 页 / 共 20 页", false))
        assertEquals(14, MangaHighlightPages.bookmarkPageText396("第 5 页 / 共 20 页", false).length)
        // 无总页后缀口径：普通5字、当前7字
        assertEquals("第 5 页", MangaHighlightPages.bookmarkPageText396("第 5 页", false))
        assertEquals(5, MangaHighlightPages.bookmarkPageText396("第 5 页", false).length)
        assertEquals("● 第 5 页", MangaHighlightPages.bookmarkPageText396("第 5 页", true))
        assertEquals(7, MangaHighlightPages.bookmarkPageText396("第 5 页", true).length)
    }

    @Test fun currentPageJudgement() {
        // 与 containsPage 同钳制：当前页命中、他页不命中、旧越界书签不误判当前
        val cur = listOf(MangaBookmark(4, 20, 0L))
        assertTrue(MangaHighlightPages.containsPage(cur, 4, 20))
        assertFalse(MangaHighlightPages.containsPage(cur, 5, 20))
        val old = listOf(MangaBookmark(19, 20, 0L))
        assertFalse(MangaHighlightPages.containsPage(old, 9, 10))
        assertTrue(MangaHighlightPages.containsPage(old, 19, 20))
    }

    @Test fun noteSummaryRegression() {
        // 备注摘要截40字加省略号：超长时长度41（40字+省略1）；空备注空串
        val longNote = "0123456789".repeat(6)
        assertEquals(41, MangaBookmarkNote.summary(longNote).length)
        assertEquals("", MangaBookmarkNote.summary(""))
    }
}
