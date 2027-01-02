package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第598批：媒体库阅读历史与书签/收藏统计界面纯逻辑（手工核算）。
// 1) BookmarkStats.summaryContentDescription598：总览书签行整句读屏（与 summaryLine 同源、负计数钳零）。
// 2) RecentOpenStats.summaryContentDescription598：总览今日打开行整句读屏（负计数钳零）。
// 3) RecentWatched.watchedRowContentDescription598 / recentTitleContentDescription598：最近观看副行与标题整值读屏。
// 既有回归：546 收藏行、440 标题截断与续播钮、339 清空确认、197 时间守卫（经调用方尾段传入模拟）不变。
class BmeBatch598ReadingHistoryUiTest {

    @Test fun bookmarkStats598() {
        assertEquals("书签：共 10 个 · 小说 1 · 漫画 2 · PDF 3 · 视频 4", BookmarkStats.summaryContentDescription598(BookmarkStats.Count(1, 2, 3, 4)))
        assertEquals("书签 0 个", BookmarkStats.summaryContentDescription598(BookmarkStats.Count(0, 0, 0, 0)))
        assertEquals("书签：共 2 个 · 小说 0 · 漫画 2 · PDF 0 · 视频 0", BookmarkStats.summaryContentDescription598(BookmarkStats.Count(-1, 2, 0, 0)))
        // 视觉行本身不变
        assertEquals("书签：共 10 个 · 小说 1 · 漫画 2 · PDF 3 · 视频 4", BookmarkStats.summaryLine(BookmarkStats.Count(1, 2, 3, 4)))
    }

    @Test fun recentOpenStats598() {
        assertEquals("今日打开 2 项 · 近 7 天打开 5 项", RecentOpenStats.summaryContentDescription598(RecentOpenStats.Count(2, 5)))
        assertEquals("今日打开 0 项 · 近 7 天打开 0 项", RecentOpenStats.summaryContentDescription598(RecentOpenStats.Count(0, 0)))
        assertEquals("今日打开 0 项 · 近 7 天打开 0 项", RecentOpenStats.summaryContentDescription598(RecentOpenStats.Count(-1, -2)))
    }

    @Test fun recentWatched598() {
        // 未看完：进度行加时间尾段（手工核算 percentOf 四舍五入：55000/100000 -> 55%）
        val e1 = RecentWatchedEntry("k1", "视频甲", 55000L, 100000L, 1700000000000L)
        assertEquals("进度 55%", RecentWatched.lineOf(e1))
        assertEquals("进度 55% · 2023-11-14 22:13", RecentWatched.watchedRowContentDescription598(e1, "2023-11-14 22:13"))
        assertEquals("进度 55%", RecentWatched.watchedRowContentDescription598(e1, ""))
        assertEquals("进度 55%", RecentWatched.watchedRowContentDescription598(e1, "   "))
        assertEquals("进度 55%", RecentWatched.watchedRowContentDescription598(e1, null))
        // 已看完（95% 边界）：主语为已看完不拼百分比
        val e2 = RecentWatchedEntry("k2", "视频乙", 95000L, 100000L, 1700000000000L)
        assertEquals("已看完", RecentWatched.lineOf(e2))
        assertEquals("已看完 · 2023-11-14 22:13", RecentWatched.watchedRowContentDescription598(e2, "2023-11-14 22:13"))
        // 标题整值（440 恰界与超界对照）
        assertEquals("abc", RecentWatched.recentTitleContentDescription598("  abc  "))
        assertEquals("", RecentWatched.recentTitleContentDescription598(""))
        assertEquals("", RecentWatched.recentTitleContentDescription598(null))
        val longTitle = "一二三四五六七八九十".repeat(3)
        assertEquals(30, longTitle.length)
        // 视觉截断仍走 440（前 27 加省略号共 28 字），读屏回整值 30 字
        assertEquals(28, RecentWatched.recentTitle440(longTitle).length)
        assertEquals(longTitle, RecentWatched.recentTitleContentDescription598(longTitle))
    }

    @Test fun regression546_440_339() {
        assertEquals("收藏 0 项", FavoriteStats.summaryContentDescription546(FavoriteStats.Count(0, 0)))
        val e1 = RecentWatchedEntry("k1", "视频甲", 55000L, 100000L, 0L)
        assertEquals("续播", RecentWatched.resumeActionLabel440(e1))
        assertTrue(RecentWatched.clearConfirmText339(3).startsWith("确定清空全部 3 条"))
    }
}
