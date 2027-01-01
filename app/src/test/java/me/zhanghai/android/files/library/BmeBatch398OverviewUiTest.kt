package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第398批 媒体库统计报告页 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch398OverviewUiTest {

    private fun overview(total: Int, finished: Int, spentMs: Long, avg: Double, rated: Int): MediaLibraryOverview =
        MediaLibraryOverview(emptyList(), total, finished, spentMs, avg, rated)

    @Test fun totalLineExports() {
        // formatSpent(3661000)=3661秒=1小时1分；带评分尾段共46字
        val full = OverviewExport.totalLine398(overview(5, 2, 3661000L, 4.5, 2))
        assertEquals("总计：5 项 · 已读完 2 · 累计时长 1小时1分 · 平均评分 4.5（2 项已评分）", full)
        assertEquals(46, full.length)
        // 无评分尾段：formatSpent(61000)=1分钟，共25字
        val unrated = OverviewExport.totalLine398(overview(3, 1, 61000L, 0.0, 0))
        assertEquals("总计：3 项 · 已读完 1 · 累计时长 1分钟", unrated)
        assertEquals(25, unrated.length)
        // 零值行（导出文本不变）：formatSpent(0)=0秒，共24字
        val zero = OverviewExport.totalLine398(overview(0, 0, 0L, 0.0, 0))
        assertEquals("总计：0 项 · 已读完 0 · 累计时长 0秒", zero)
        assertEquals(24, zero.length)
    }

    @Test fun heroLineEmptyAndValue() {
        // 空态文案共21字，与零值行可分辨
        val empty = OverviewExport.heroLine398(overview(0, 0, 0L, 0.0, 0))
        assertEquals("暂无媒体条目。添加到媒体库后此处显示统计。", empty)
        assertEquals(21, empty.length)
        // 有条目但时长为零：仍显总数行（共14字），不误报空态
        val valued = OverviewExport.heroLine398(overview(5, 2, 0L, 0.0, 0))
        assertEquals("总计：5 项 · 已读完 2", valued)
        assertEquals(14, valued.length)
        // 首行只报总数与已读完，不含时长与评分（时长评分归分类行与导出文本）
        val full = OverviewExport.heroLine398(overview(5, 2, 3661000L, 4.5, 2))
        assertEquals(valued, full)
        assertFalse(full.contains("累计时长"))
        assertFalse(full.contains("评分"))
    }

    @Test fun emptyJudgement() {
        assertTrue(OverviewExport.overviewEmptyLine398(0, 0L))
        assertFalse(OverviewExport.overviewEmptyLine398(0, 1000L))
        assertFalse(OverviewExport.overviewEmptyLine398(2, 0L))
        assertFalse(OverviewExport.overviewEmptyLine398(2, 61000L))
    }

    @Test fun exportSecondLineMatchesTotalLine() {
        val ov = overview(3, 1, 61000L, 4.5, 2)
        val text = OverviewExport.format(
            "local", ov,
            RatingStats.Distribution(listOf(1, 0, 0, 1, 1, 0), 2, 4.5),
            FavoriteStats.Count(2, 1),
            UngroupedStats.Count(3, 2),
            BookmarkStats.Count(3, 2, 1, 4),
            RecentOpenStats.Count(2, 4)
        )
        assertEquals(OverviewExport.totalLine398(ov), text.lines()[1])
    }
}
