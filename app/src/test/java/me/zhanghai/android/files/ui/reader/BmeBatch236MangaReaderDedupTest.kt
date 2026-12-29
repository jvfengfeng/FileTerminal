package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.MangaPageSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch236MangaReaderDedupTest {

    @Test fun barSummaryOmitsRemainingWhenPageLineShown() {
        // 样本：已读 120 秒共 10 页、总 110 页 -> 平均 12 秒/页，剩余 100 页 1200 秒 20 分钟（与既有页速口径手工复算一致）
        val stats = MangaPageSpeed.statsOf(120000L, 10L, 110L)
        // 页码行在显：底栏页速行只留已读时长与平均页速，不再重复预计剩余
        assertEquals("已读 2分钟 · 平均约 12 秒/页", MangaPageSpeed.barSummaryLine(stats, true))
        // 页码行关闭：补回预计剩余，仍只出现一次
        assertEquals("已读 2分钟 · 平均约 12 秒/页 · 预计剩余 约 20 分钟", MangaPageSpeed.barSummaryLine(stats, false))
        // 无样本与零总页恒空串
        assertEquals("", MangaPageSpeed.barSummaryLine(MangaPageSpeed.statsOf(60000L, 0L, 100L), true))
        assertEquals("", MangaPageSpeed.barSummaryLine(MangaPageSpeed.statsOf(120000L, 10L, 0L), false))
        // 已读完优先累计时长，与页码行在显无关
        val done = MangaPageSpeed.statsOf(600000L, 110L, 110L)
        assertEquals("已读完 · 累计 10分钟", MangaPageSpeed.barSummaryLine(done, true))
        assertEquals("已读完 · 累计 10分钟", MangaPageSpeed.barSummaryLine(done, false))
        // 既有 summaryLine 口径不变复核
        assertTrue(MangaPageSpeed.summaryLine(stats).contains("预计剩余 约 20 分钟"))
        assertFalse(MangaPageSpeed.barSummaryLine(stats, true).contains("预计剩余"))
    }

    @Test fun modeLabelClampsAndMaps() {
        assertEquals("单页", ReaderPageLine.modeLabel(0))
        assertEquals("双页", ReaderPageLine.modeLabel(1))
        assertEquals("条漫", ReaderPageLine.modeLabel(2))
        assertEquals("单页", ReaderPageLine.modeLabel(-1))
        assertEquals("单页", ReaderPageLine.modeLabel(3))
        // 既有合并口径复核：剩余时间优先、剩余页数兜底、无尾仅页码
        assertEquals("5 / 20 · 约 10 分钟", ReaderPageLine.merged(4, 20, "还剩 15 页", "约 10 分钟"))
        assertEquals("5 / 20", ReaderPageLine.merged(4, 20, "", ""))
    }
}
