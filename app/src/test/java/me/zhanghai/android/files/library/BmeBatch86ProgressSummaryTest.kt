package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch86ProgressSummaryTest {

    @Test fun chapterBounds() {
        assertEquals("读到第 1 章", ProgressSummaryText.chapterLine(0L))
        assertEquals("读到第 13 章", ProgressSummaryText.chapterLine(12L))
        assertEquals("读到第 1 章", ProgressSummaryText.chapterLine(-1L))
        assertEquals("读到第 1 章", ProgressSummaryText.chapterLine(-999L))
    }

    @Test fun pageBounds() {
        assertEquals("第 1 / 20 页", ProgressSummaryText.pageLine(0L, 20L))
        assertEquals("第 5 / 20 页", ProgressSummaryText.pageLine(4L, 20L))
        assertEquals("第 20 / 20 页", ProgressSummaryText.pageLine(19L, 20L))
        // 越界钳到末页（历史数据：书已删页/换版总页变化）
        assertEquals("第 20 / 20 页", ProgressSummaryText.pageLine(99L, 20L))
        assertEquals("第 20 / 20 页", ProgressSummaryText.pdfLine(20L, 20L))
        // 负值钳到第一页
        assertEquals("第 1 / 20 页", ProgressSummaryText.pageLine(-5L, 20L))
        // 无总量：只页码、只钳下界
        assertEquals("第 6 页", ProgressSummaryText.pageLine(5L, 0L))
        assertEquals("第 1 页", ProgressSummaryText.pageLine(-1L, 0L))
        assertEquals("第 6 页", ProgressSummaryText.pageLine(5L, -3L))
    }

    @Test fun videoBounds() {
        assertEquals("看到 00:00", ProgressSummaryText.videoLine(0L))
        assertEquals("看到 00:00", ProgressSummaryText.videoLine(-500L))
        assertEquals("看到 01:05", ProgressSummaryText.videoLine(65000L))
        assertEquals("看到 62:03", ProgressSummaryText.videoLine(3723000L))
    }

    @Test fun dispatchAndUnknown() {
        assertEquals("读到第 3 章", ProgressSummaryText.summary(MediaLibrary.TYPE_NOVEL, 2L, 100L))
        assertEquals("第 3 / 10 页", ProgressSummaryText.summary(MediaLibrary.TYPE_MANGA, 2L, 10L))
        assertEquals("第 3 / 10 页", ProgressSummaryText.summary(MediaLibrary.TYPE_PDF, 2L, 10L))
        assertEquals("看到 01:05", ProgressSummaryText.summary(MediaLibrary.TYPE_VIDEO, 65000L, 0L))
        assertEquals("上次阅读", ProgressSummaryText.summary("unknown_type", 5L, 5L))
        // 进度为 0 的「第 1 页」不含负号、不含除零
        assertTrue(!ProgressSummaryText.pageLine(0L, 20L).contains("-"))
    }
}