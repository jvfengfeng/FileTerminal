package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.RemainingPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch31Test {

    // ---- 任务 1 统计总览导出（只数字与类型名、逐行复用既有口径、保险箱脱敏标题） ----
    private fun sampleOverview(): MediaLibraryOverview = MediaLibraryOverview(
        byType = listOf(
            MediaTypeStats("video", 2, 1, 61_000L, 4.5, 2),
            MediaTypeStats("novel", 1, 0, 0L, 0.0, 0),
            MediaTypeStats("manga", 0, 0, 0L, 0.0, 0),
            MediaTypeStats("pdf", 0, 0, 0L, 0.0, 0)
        ),
        total = 3, finished = 1, spentMs = 61_000L, avgRating = 4.5, ratedCount = 2
    )

    private fun sampleText(scope: String): String = OverviewExport.format(
        scope,
        sampleOverview(),
        RatingStats.Distribution(listOf(1, 0, 0, 1, 1, 0), 2, 4.5),
        FavoriteStats.Count(2, 1),
        UngroupedStats.Count(3, 2),
        BookmarkStats.Count(3, 2, 1, 4),
        RecentOpenStats.Count(2, 4)
    )

    @Test fun overviewExportLocalText() {
        // 手算：formatSpent(61000)=61秒->"1分钟"；avg 4.5；完成率 video 1/2=50%、novel 0/1=0%、空类型不附徽标。
        val expected = listOf(
            "媒体库统计总览",
            "总计：3 项 · 已读完 1 · 累计时长 1分钟 · 平均评分 4.5（2 项已评分）",
            "评分分布：5星 0 · 4星 1 · 3星 1 · 2星 0 · 1星 0 · 平均 4.5（2 项已评分）",
            "收藏 2 项 · 已读完 1 · 完成率 50%",
            "未分组：2 项（共 3 项）",
            "书签：共 10 个 · 小说 3 · 漫画 2 · PDF 1 · 视频 4",
            "今日打开 2 项 · 近 7 天打开 4 项",
            "视频：2 项 · 已读完 1 · 完成率 50% · 累计时长 1分钟 · 平均评分 4.5",
            "小说：1 项 · 已读完 0 · 完成率 0% · 累计时长 0秒",
            "漫画：0 项 · 已读完 0 · 累计时长 0秒",
            "PDF：0 项 · 已读完 0 · 累计时长 0秒"
        ).joinToString("\n")
        assertEquals(expected, sampleText("local"))
        assertEquals(expected, sampleText(""))
    }

    @Test fun overviewExportVaultScope() {
        assertEquals(true, OverviewExport.isVaultScope("vault"))
        assertEquals(false, OverviewExport.isVaultScope("local"))
        val vault = sampleText("vault")
        assertTrue(vault.startsWith("保险箱媒体库统计（脱敏）\n"))
        // 保险箱与本地同口径（只数字与类型名）：除首行外内容与本地一致。
        assertEquals(sampleText("local").substringAfter("\n"), vault.substringAfter("\n"))
        val expected = listOf(
            "保险箱媒体库统计（脱敏）",
            "总计：3 项 · 已读完 1 · 累计时长 1分钟 · 平均评分 4.5（2 项已评分）",
            "评分分布：5星 0 · 4星 1 · 3星 1 · 2星 0 · 1星 0 · 平均 4.5（2 项已评分）",
            "收藏 2 项 · 已读完 1 · 完成率 50%",
            "未分组：2 项（共 3 项）",
            "书签：共 10 个 · 小说 3 · 漫画 2 · PDF 1 · 视频 4",
            "今日打开 2 项 · 近 7 天打开 4 项",
            "视频：2 项 · 已读完 1 · 完成率 50% · 累计时长 1分钟 · 平均评分 4.5",
            "小说：1 项 · 已读完 0 · 完成率 0% · 累计时长 0秒",
            "漫画：0 项 · 已读完 0 · 累计时长 0秒",
            "PDF：0 项 · 已读完 0 · 累计时长 0秒"
        ).joinToString("\n")
        assertEquals(expected, vault)
    }

    @Test fun overviewExportEmptyAndNoTitles() {
        val empty = OverviewExport.format(
            "local",
            MediaLibraryOverviewCalc.compute(emptyList()),
            RatingStats.distribution(emptyList()),
            FavoriteStats.Count(0, 0),
            UngroupedStats.Count(0, 0),
            BookmarkStats.Count(0, 0, 0, 0),
            RecentOpenStats.Count(0, 0)
        )
        val expected = listOf(
            "媒体库统计总览",
            "总计：0 项 · 已读完 0 · 累计时长 0秒",
            "评分分布：5星 0 · 4星 0 · 3星 0 · 2星 0 · 1星 0 · 暂无已评分条目",
            "收藏 0 项",
            "未分组 0 项",
            "书签 0 个",
            "今日打开 0 项 · 近 7 天打开 0 项",
            "视频：0 项 · 已读完 0 · 累计时长 0秒",
            "小说：0 项 · 已读完 0 · 累计时长 0秒",
            "漫画：0 项 · 已读完 0 · 累计时长 0秒",
            "PDF：0 项 · 已读完 0 · 累计时长 0秒"
        ).joinToString("\n")
        assertEquals(expected, empty)
        // 入参只有统计数字产物：输出不含任何构造用的条目标题/标签/备注文本。
        val leaked = listOf("秘密小说名", "私密标签", "保险箱备注", "标题ABC")
        assertFalse(leaked.any { sampleText("vault").contains(it) })
        assertFalse(leaked.any { empty.contains(it) })
    }

    // ---- 任务 2/3 剩余页数与完成百分比（漫画与 PDF 共用 RemainingPages） ----
    @Test fun remainingPagesRules() {
        // 手算（current 0 起，剩余=total-current-1，已完成=(current+1)*100/total 向下取整）。
        assertEquals(9, RemainingPages.remainingPages(0, 10))
        assertEquals(10, RemainingPages.percentOf(0, 10))
        assertEquals("剩余 9 页 · 已完成 10%", RemainingPages.remainingLine(0, 10))
        assertEquals(5, RemainingPages.remainingPages(4, 10))
        assertEquals(50, RemainingPages.percentOf(4, 10))
        assertEquals("剩余 5 页 · 已完成 50%", RemainingPages.remainingLine(4, 10))
        // 末页：剩余 0 页、完成 100%。
        assertEquals(0, RemainingPages.remainingPages(9, 10))
        assertEquals(100, RemainingPages.percentOf(9, 10))
        assertEquals("剩余 0 页 · 已完成 100%", RemainingPages.remainingLine(9, 10))
        // 向下取整：1/3=33%。
        assertEquals(2, RemainingPages.remainingPages(0, 3))
        assertEquals(33, RemainingPages.percentOf(0, 3))
        assertEquals("剩余 2 页 · 已完成 33%", RemainingPages.remainingLine(0, 3))
        assertEquals("剩余 0 页 · 已完成 100%", RemainingPages.remainingLine(2, 3))
        // 单页。
        assertEquals("剩余 0 页 · 已完成 100%", RemainingPages.remainingLine(0, 1))
        // 未知总页（total<=0）：剩余 0、百分比 0、文案空串不显示。
        assertEquals(0, RemainingPages.remainingPages(0, 0))
        assertEquals(0, RemainingPages.percentOf(0, 0))
        assertEquals("", RemainingPages.remainingLine(0, 0))
        assertEquals(0, RemainingPages.remainingPages(3, -1))
        assertEquals(0, RemainingPages.percentOf(3, -1))
        assertEquals("", RemainingPages.remainingLine(3, -1))
        // 越界 current 钳制到 0..total-1。
        assertEquals("剩余 0 页 · 已完成 100%", RemainingPages.remainingLine(99, 10))
        assertEquals("剩余 9 页 · 已完成 10%", RemainingPages.remainingLine(-5, 10))
    }
}
