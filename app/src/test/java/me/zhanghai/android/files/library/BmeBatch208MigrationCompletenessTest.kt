package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第208批：媒体库改名/移动迁移关联表纯逻辑单测（断言手工复算）。
class BmeBatch208MigrationCompletenessTest {

    @Test fun dailySpentMigrateMovesAndMerges() {
        // 手工复算单独搬迁：旧 key 两日累计整体搬到新 key，原表不变；新 key 既有时按日相加（1000+2000=3000），单日超 MAX 钳到 MAX_DAY_MS
        val table = mapOf(
            "f:/old/a.mp4" to mapOf("2026-01-01" to 1000L, "2026-01-02" to 2000L),
            "f:/old/b.txt" to mapOf("2026-01-01" to 5L)
        )
        val moved = EntryRemovalCleanup.migrateDailySpent(table, "f:/old/a.mp4", "f:/new/a.mp4")
        assertEquals(mapOf("2026-01-01" to 1000L, "2026-01-02" to 2000L), moved["f:/new/a.mp4"])
        assertEquals(false, moved.containsKey("f:/old/a.mp4"))
        assertEquals(mapOf("2026-01-01" to 5L), moved["f:/old/b.txt"])
        assertEquals(true, table.containsKey("f:/old/a.mp4"))
        val both = mapOf(
            "f:/old" to mapOf("2026-01-01" to 1000L),
            "f:/new" to mapOf("2026-01-01" to 2000L, "2026-01-03" to 7L)
        )
        val merged = EntryRemovalCleanup.migrateDailySpent(both, "f:/old", "f:/new")
        assertEquals(3000L, merged.getValue("f:/new")["2026-01-01"])
        assertEquals(7L, merged.getValue("f:/new")["2026-01-03"])
        val huge = mapOf("f:/old" to mapOf("2026-01-01" to ReadingCalendar.MAX_DAY_MS))
        val clamped = EntryRemovalCleanup.migrateDailySpent(huge, "f:/old", "f:/new")
        assertEquals(ReadingCalendar.MAX_DAY_MS, clamped.getValue("f:/new")["2026-01-01"])
    }

    @Test fun dailySpentMigrateAbsentIsNoop() {
        // 手工复算：旧 key 无日历记录时返回原表逐项不变（同引用路径口径）
        val table = mapOf("f:/x" to mapOf("2026-01-01" to 1L))
        val out = EntryRemovalCleanup.migrateDailySpent(table, "f:/missing", "f:/y")
        assertEquals(table, out)
        assertEquals(false, out.containsKey("f:/y"))
    }

    @Test fun continueWatchingExcludesFinished() {
        // 手工复算：继续观看只收 READING——进度 50Percent 手动 finished 排除、无总量已看进度入选、0 进度不入选
        val fresh = MediaItem("f:/a.mp4", MediaLibrary.TYPE_VIDEO, "A", 1L)
        val half = MediaItem("f:/b.mp4", MediaLibrary.TYPE_VIDEO, "B", 2L)
        val halfDone = MediaItem("f:/c.mp4", MediaLibrary.TYPE_VIDEO, "C", 3L, readOverride = true)
        val entries = listOf(
            MediaEntry(fresh, MediaProgress("f:/a.mp4", MediaLibrary.TYPE_VIDEO, "A", 0L, null, 10L)),
            MediaEntry(half, MediaProgress("f:/b.mp4", MediaLibrary.TYPE_VIDEO, "B", 50L, null, 20L, total = 100L)),
            MediaEntry(halfDone, MediaProgress("f:/c.mp4", MediaLibrary.TYPE_VIDEO, "C", 50L, null, 30L, total = 100L))
        )
        val watching = MediaLibraryQuery.continueWatching(entries)
        assertEquals(listOf("f:/b.mp4"), watching.map { it.item.key })
        assertTrue(watching.all { it.readState == MediaReadState.READING })
    }
}
