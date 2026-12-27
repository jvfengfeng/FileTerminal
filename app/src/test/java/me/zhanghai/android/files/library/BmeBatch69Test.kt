package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch69Test {

    private fun dup(path: String, size: Long, modifiedAt: Long, hash: String, name: String = path.substringAfterLast("/")) =
        DuplicateFiles.Entry(path, name, size, modifiedAt, hash)

    @Test fun sameHashGroupedAndKeepEarliest() {
        val groups = DuplicateFiles.groups(
            listOf(
                dup("/a/big.bin", 1000L, 300L, "h1"),
                dup("/longer/path/big.bin", 1000L, 100L, "h1"),
                dup("/c/big.bin", 1000L, 200L, "h1"),
                dup("/solo.bin", 10L, 1L, "solo")
            )
        )
        assertEquals(1, groups.size)
        val group = groups.single()
        assertEquals(3, group.count)
        assertEquals("/longer/path/big.bin", group.keepPath)
        assertEquals(2000L, group.reclaimableBytes)
        assertEquals(2, group.redundantPaths.size)
        assertEquals(2000L, DuplicateFiles.totalReclaimable(groups))
        assertEquals(1000L, DuplicateFiles.reclaimableOf(groups, setOf("/a/big.bin")))
        assertEquals(0L, DuplicateFiles.reclaimableOf(groups, setOf("/longer/path/big.bin")))
    }

    @Test fun sameSizeDifferentHashNotDuplicate() {
        val entries = listOf(
            dup("/a/x.bin", 500L, 10L, "ha"),
            dup("/b/x.bin", 500L, 20L, "hb"),
            dup("/c/x.bin", 500L, 30L, "hc")
        )
        assertEquals(3, DuplicateFiles.sameSizeCandidates(entries).size)
        assertTrue(DuplicateFiles.groups(entries).isEmpty())
        assertEquals(0L, DuplicateFiles.totalReclaimable(DuplicateFiles.groups(entries)))
    }

    @Test fun singleFileGroupsRemovedAndEmptyResult() {
        assertTrue(DuplicateFiles.groups(emptyList()).isEmpty())
        val groups = DuplicateFiles.groups(
            listOf(
                dup("/only.bin", 10L, 1L, "only"),
                dup("/pair-a.bin", 20L, 2L, "pair"),
                dup("/pair-b.bin", 20L, 3L, "pair"),
                dup("/blank-a.bin", 30L, 4L, ""),
                dup("/blank-b.bin", 30L, 5L, "   ")
            )
        )
        assertEquals(1, groups.size)
        assertEquals("pair", groups.single().hash)
    }

    @Test fun keepPrefersShortestPathOnTie() {
        val groups = DuplicateFiles.groups(
            listOf(
                dup("/very/long/path/file.bin", 100L, 50L, "tie"),
                dup("/s.bin", 100L, 50L, "tie"),
                dup("/mid/path.bin", 100L, 50L, "tie")
            )
        )
        assertEquals("/s.bin", groups.single().keepPath)
    }

    private fun day(ms: Long): Pair<Long, Long> {
        val epochDay = ReadingCalendar.epochDayOf(2026, 12, 27)
        return Pair(epochDay, ms)
    }

    private fun dailyOf(entries: List<Pair<Long, Long>>): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        for ((epochDay, ms) in entries) out[ReadingCalendar.dayKeyOf(epochDay)] = ms
        return out
    }

    @Test fun weekGoalNoGoal() {
        val (today, _) = day(0L)
        val daily = dailyOf(listOf(Pair(today, 30L * 60000L)))
        val progress = ReadingWeekGoal.progress(daily, 0, today)
        assertEquals(0, progress.goalMinutes)
        assertFalse(progress.hasGoal)
        assertFalse(progress.met)
        assertEquals(30, progress.doneMinutes)
        assertEquals(30L * 60000L, progress.weekMs)
        assertEquals("未设目标", ReadingWeekGoal.percentText(progress))
    }

    @Test fun weekGoalExactlyMetAndOver() {
        val (today, _) = day(0L)
        val exactDaily = dailyOf(listOf(Pair(today, 60L * 60000L)))
        val exact = ReadingWeekGoal.progress(exactDaily, 60, today)
        assertTrue(exact.met)
        assertEquals(100, exact.percent)
        assertEquals(0, exact.remainingMinutes)
        val overDaily = dailyOf(listOf(Pair(today, 90L * 60000L)))
        val over = ReadingWeekGoal.progress(overDaily, 60, today)
        assertTrue(over.met)
        assertEquals(150, over.percent)
        assertEquals(0, over.remainingMinutes)
        val halfDaily = dailyOf(listOf(Pair(today, 30L * 60000L)))
        val half = ReadingWeekGoal.progress(halfDaily, 60, today)
        assertFalse(half.met)
        assertEquals(50, half.percent)
        assertEquals(30, half.remainingMinutes)
    }

    @Test fun weekGoalCrossWeekBoundary() {
        val sunday = ReadingCalendar.epochDayOf(2026, 12, 27)
        // 2026-12-27 为周日（weekdayMon0=6），本周一为 2026-12-21：weekMs 只累计本周一到今天。
        // 逐日数据（分钟）：2026-12-20 上周日 60（在本周开始前，不计入）、2026-12-27 本周日 30（计入）。
        // 本周合计 = 30 分钟。本实现口径：ReadingCalendar.weekMs 从 mondayOf(today) 累加到 today，上周数据不计入。
        assertEquals(6, ReadingCalendar.weekdayMon0(sunday))
        val daily = dailyOf(
            listOf(
                Pair(sunday - 7L, 60L * 60000L),
                Pair(sunday, 30L * 60000L)
            )
        )
        val progress = ReadingWeekGoal.progress(daily, 60, sunday)
        assertEquals(30, progress.doneMinutes)
        assertFalse(progress.met)
        assertEquals(50, progress.percent)
        assertEquals(30, progress.remainingMinutes)
        // 下周一开始新一周：周日数据不再计入，周一当天 45 分钟按新周算
        val nextMonday = sunday + 1L
        val nextDaily = dailyOf(
            listOf(
                Pair(sunday, 60L * 60000L),
                Pair(nextMonday, 45L * 60000L)
            )
        )
        val nextProgress = ReadingWeekGoal.progress(nextDaily, 60, nextMonday)
        assertEquals(45, nextProgress.doneMinutes)
        assertEquals(75, nextProgress.percent)
    }

    @Test fun weekGoalNormalizeClamps() {
        assertEquals(0, ReadingWeekGoal.normalizeGoalMinutes(-5))
        assertEquals(ReadingWeekGoal.MAX_GOAL_MINUTES, ReadingWeekGoal.normalizeGoalMinutes(Int.MAX_VALUE))
        assertEquals(120, ReadingWeekGoal.normalizeGoalMinutes(120))
    }
}
