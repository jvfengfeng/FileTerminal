package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.NovelBookmarks
import me.zhanghai.android.files.reader.ChapterProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第527批：小说阅读器书签列表 UI 复查纯逻辑（手工核算）。
// 1) bookmarkScrollTarget527：弹窗打开落点到筛选后可见集内当前章第一条（与目录 520 同钳制口径）。
// 2) bookmarkRowContentDescription527：行读屏回完整主行加当前章状态词（与 520 目录行同分工）。
// 既有口径回归：380 章段/时间辅行、429 当前章标记与章节标题回退、234/499 备注规范化与摘录钳制、\n// 364 目录高亮、384 一基序号、395/460 设置面板、520 目录落点与行读屏。
class BmeBatch527NovelBookmarkListUiTest {

    @Test fun bookmarkScrollTarget527() {
        // 可见集内当前章命中：返回该章第一条的可见下标
        assertEquals(1, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0, 2, 2, 5), 2, 10))
        assertEquals(0, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(3, 4), 3, 10))
        assertEquals(2, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0, 1, 9), 9, 10))
        // 当前章不在可见集（筛选排除）：回 -1 跳过滚动
        assertEquals(-1, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0, 1, 5), 2, 10))
        // 空集与非法章数回 -1
        assertEquals(-1, NovelBookmarkListUi380.bookmarkScrollTarget527(emptyList(), 0, 10))
        assertEquals(-1, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0), 0, 0))
        assertEquals(-1, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0), 0, -3))
        // 当前章下标钳制与 520/429 同口径：越界钳到合法章后查可见集
        assertEquals(0, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0, 3), -5, 10))
        assertEquals(1, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0, 9), 99, 10))
        assertEquals(-1, NovelBookmarkListUi380.bookmarkScrollTarget527(listOf(0, 3), 99, 10))
    }

    @Test fun bookmarkRowContentDescription527() {
        // 非当前：读屏回完整主行（trim 转发）不拼状态词
        assertEquals("第一章 起始 · 第 3 章 · 第 2 段", NovelBookmarkListUi380.bookmarkRowContentDescription527("  第一章 起始 · 第 3 章 · 第 2 段  ", false))
        // 当前章：拼当前章状态词（与主行（当前）后缀分工，读屏不靠底色/字色）
        assertEquals("第 3 章 · 第 2 段，当前章", NovelBookmarkListUi380.bookmarkRowContentDescription527("第 3 章 · 第 2 段", true))
        assertEquals("，当前章", NovelBookmarkListUi380.bookmarkRowContentDescription527("", true))
        assertEquals("", NovelBookmarkListUi380.bookmarkRowContentDescription527("   ", false))
    }

    @Test fun regression380_429_499_364_384_520() {
        // 380：章段拼串与时间辅行（未知时间空串不渲染）
        assertEquals("第 3 章 · 第 2 段", NovelBookmarkListUi380.chapterLine380(2, 1))
        assertEquals("第 3 章", NovelBookmarkListUi380.chapterLine380(2, -1))
        assertEquals("", NovelBookmarkListUi380.timeLine380(0L))
        assertEquals(16, NovelBookmarkListUi380.timeLine380(1700000000000L).length)
        assertEquals(NovelBookmarkListUi380.timeLine380(1700000000000L), NovelBookmarkListUi380.bookmarkTimeLine380(1700000000000L))
        // 429：当前章判定钳制与章节标题回退
        assertTrue(NovelBookmarkListUi380.isCurrentChapter429(2, 2, 10))
        assertFalse(NovelBookmarkListUi380.isCurrentChapter429(1, 2, 10))
        assertFalse(NovelBookmarkListUi380.isCurrentChapter429(0, 0, 0))
        assertEquals("第三章 归来", NovelBookmarkListUi380.bookmarkChapterTitle429(" 第三章 归来 ", 2, 10))
        assertEquals("第 3 章", NovelBookmarkListUi380.bookmarkChapterTitle429(null, 2, 10))
        assertEquals("", NovelBookmarkListUi380.bookmarkChapterTitle429(null, 0, 0))
        // 499：滚动比例净化（NaN/无穷回 0、钳 0..1）
        assertEquals(0f, NovelBookmarks.sanitizeFraction499(Float.NaN))
        assertEquals(0f, NovelBookmarks.sanitizeFraction499(Float.POSITIVE_INFINITY))
        assertEquals(1f, NovelBookmarks.sanitizeFraction499(1.5f))
        assertEquals(0f, NovelBookmarks.sanitizeFraction499(-0.5f))
        // 364/384：目录高亮门与一基序号
        assertTrue(ChapterProgress.isHighlightedRow(2, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(1, 2, 10))
        assertEquals("3", ChapterProgress.tocIndexText384(2, 10))
        assertEquals("", ChapterProgress.tocIndexText384(0, 0))
        // 520：目录可见集落点与行读屏同源回归
        assertEquals(1, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 2, 5), 2, 10))
        assertEquals(-1, ChapterProgress.tocVisibleScrollTarget520(listOf(0, 5), 2, 10))
        assertEquals("第 3 章，当前", ChapterProgress.tocRowContentDescription520("第 3 章", ChapterProgress.State.CURRENT))
    }
}
