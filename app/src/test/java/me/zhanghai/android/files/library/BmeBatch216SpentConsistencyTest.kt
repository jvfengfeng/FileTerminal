package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第216批：观看墙钟倍速口径与清除进度回滚累计纯逻辑单测（断言手工复算）。 */
class BmeBatch216SpentConsistencyTest {

    @Test fun wallClockSpeedConversion() {
        // 1倍速：位置增量即墙钟；2倍速10分钟内容记5分钟墙钟；0.5倍速10分钟记20分钟
        assertEquals(1000L, MediaLibraryQuery.wallClockSpentMs(1000L, 1f))
        assertEquals(300000L, MediaLibraryQuery.wallClockSpentMs(600000L, 2f))
        assertEquals(1200000L, MediaLibraryQuery.wallClockSpentMs(600000L, 0.5f))
        // 1.25 倍速8秒位置增量记6400毫秒墙钟
        assertEquals(6400L, MediaLibraryQuery.wallClockSpentMs(8000L, 1.25f))
        // 回拖的负增量与零归0（调用方位置增量非正）
        assertEquals(0L, MediaLibraryQuery.wallClockSpentMs(-500L, 2f))
        assertEquals(0L, MediaLibraryQuery.wallClockSpentMs(0L, 2f))
        // 非法倍速（0、负、NaN、无穷）按1倍速口径
        assertEquals(1000L, MediaLibraryQuery.wallClockSpentMs(1000L, 0f))
        assertEquals(1000L, MediaLibraryQuery.wallClockSpentMs(1000L, -2f))
        assertEquals(1000L, MediaLibraryQuery.wallClockSpentMs(1000L, Float.NaN))
        assertEquals(1000L, MediaLibraryQuery.wallClockSpentMs(1000L, Float.POSITIVE_INFINITY))
        // 极大倍速下墙钟趋近0不为负
        assertEquals(0L, MediaLibraryQuery.wallClockSpentMs(1000L, 100000f))
    }

    @Test fun progressClearRollsBackSpent() {
        // 清进度后条目累计回滚为0，与进度内累计同源清零
        assertEquals(0L, MediaLibraryQuery.spentAfterProgressClear())
        // 条目删除口径不变：removeFromLibrary 已清 dailySpent，本批回滚只作用于清进度不删条目路径
        val cleaned = EntryRemovalCleanup.withoutDailySpent(
            mapOf("f:/a" to mapOf("2026-01-01" to 1000L), "f:/b" to mapOf("2026-01-01" to 2000L)),
            listOf("f:/a")
        )
        assertTrue(cleaned.containsKey("f:/b"))
        assertEquals(false, cleaned.containsKey("f:/a"))
    }

    @Test fun statsTotalSpentSumsItems() {
        // 统计总时长为条目累计之和（清进度回滚后新条目不再贡献旧时长）
        val entries = listOf(
            MediaEntry(MediaItem(key = "f:/a", type = "video", title = "a", addedAt = 0L, spentMs = 60000L), null),
            MediaEntry(MediaItem(key = "f:/b", type = "video", title = "b", addedAt = 0L, spentMs = 120000L), null)
        )
        assertEquals(180000L, MediaLibraryQuery.stats(entries).totalSpentMs)
    }
}
