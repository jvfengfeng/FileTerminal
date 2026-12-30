package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test
import me.zhanghai.android.files.core.media.MediaTypes

class BmeBatch305LibraryStatsTest {

    @Test fun novelLastChapterSavesTotalAndResumesOnLastChapter() {
        // 手工核算：10 章最后一章下标 9 落盘为总量 10；恢复经 chapterIndexClamped 钳末章 9；中间章 4 原样；单章书下标 0 落盘 1；空书 0
        assertEquals(10L, MediaLibraryQuery.novelProgressValueForSave(9, 10))
        assertEquals(4L, MediaLibraryQuery.novelProgressValueForSave(4, 10))
        assertEquals(1L, MediaLibraryQuery.novelProgressValueForSave(0, 1))
        assertEquals(0L, MediaLibraryQuery.novelProgressValueForSave(0, 0))
        assertEquals(0L, MediaLibraryQuery.novelProgressValueForSave(-2, 10))
        assertEquals(10L, MediaLibraryQuery.novelProgressValueForSave(99, 10))
        // 与条目完成口径互证：落盘总量时 percent 为 100、readState 为 FINISHED；中间章为 READING
        val done = MediaEntry(MediaItem(key = "f:/n.txt", type = "novel", title = "n", addedAt = 0L), MediaProgress(key = "f:/n.txt", type = "novel", title = "n", value = MediaLibraryQuery.novelProgressValueForSave(9, 10), extra = null, updatedAt = 0L, total = 10L))
        assertEquals(100, done.percent)
        assertEquals(MediaReadState.FINISHED, done.readState)
        assertEquals(0, MediaLibraryQuery.continueWatching(listOf(done)).size)
        val mid = MediaEntry(MediaItem(key = "f:/n.txt", type = "novel", title = "n", addedAt = 0L), MediaProgress(key = "f:/n.txt", type = "novel", title = "n", value = MediaLibraryQuery.novelProgressValueForSave(4, 10), extra = null, updatedAt = 0L, total = 10L))
        assertEquals(MediaReadState.READING, mid.readState)
        assertEquals(1, MediaLibraryQuery.continueWatching(listOf(mid)).size)
    }

    @Test fun alignProgressSpentUsesItemSpentAndClampsNegative() {
        // 手工核算：条目 spent 5000 胜过进度副本 9999；无对应条目时保留进度值 3000；负值钳 0
        val progs = listOf(
            MediaProgress(key = "f:/a", type = "novel", title = "a", value = 1L, extra = null, updatedAt = 1L, total = 10L, spentMs = 9999L),
            MediaProgress(key = "f:/b", type = "novel", title = "b", value = 1L, extra = null, updatedAt = 1L, total = 10L, spentMs = 3000L),
            MediaProgress(key = "f:/c", type = "novel", title = "c", value = 1L, extra = null, updatedAt = 1L, total = 10L, spentMs = -50L)
        )
        val aligned = MediaLibraryQuery.alignProgressSpent(progs, mapOf("f:/a" to 5000L, "f:/c" to -10L))
        assertEquals(5000L, aligned[0].spentMs)
        assertEquals(3000L, aligned[1].spentMs)
        assertEquals(0L, aligned[2].spentMs)
        assertEquals(emptyList<MediaProgress>(), MediaLibraryQuery.alignProgressSpent(emptyList(), mapOf("f:/a" to 1L)))
    }

    @Test fun canonicalSpentReadsItemNotProgressCopy() {
        // 手工核算：条目累计为准，进度副本不参与；负条目钳 0；无进度时条目值仍可读
        val e1 = MediaEntry(MediaItem(key = "f:/a", type = "manga", title = "a", addedAt = 0L, spentMs = 42000L), MediaProgress(key = "f:/a", type = "manga", title = "a", value = 1L, extra = null, updatedAt = 0L, total = 10L, spentMs = 9999L))
        assertEquals(42000L, e1.canonicalSpentMs())
        val e2 = MediaEntry(MediaItem(key = "f:/a", type = "manga", title = "a", addedAt = 0L, spentMs = -5L), null)
        assertEquals(0L, e2.canonicalSpentMs())
    }

    @Test fun overviewCompletionMatchesPerTypePercent() {
        // 手工核算：视频 3 项已读完 2，四舍五入 (2*100+1)/3=67；小说 0 项为 0。条目手动标记优先于进度
        val items = listOf(
            MediaItem(key = "f:/v1", type = "video", title = "v1", addedAt = 3L, readOverride = true),
            MediaItem(key = "f:/v2", type = "video", title = "v2", addedAt = 2L, readOverride = true),
            MediaItem(key = "f:/v3", type = "video", title = "v3", addedAt = 1L, spentMs = 60000L)
        )
        val entries = MediaLibraryQuery.entries(items, emptyList())
        val overview = MediaLibraryOverviewCalc.compute(entries)
        assertEquals(3, overview.total)
        assertEquals(2, overview.finished)
        assertEquals(60000L, overview.spentMs)
        val video = overview.byType.first { it.type == MediaTypes.TYPE_VIDEO }
        assertEquals(67, TypeCompletion.percentOf(video))
        assertEquals(67, StatsPercent.percentOf(3, 2))
        assertEquals(0, TypeCompletion.percentOf(0, 0))
    }
}
