package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BmeBatch164TimeBoundaryTest {

    private fun localMs(y: Int, mon: Int, d: Int, h: Int, min: Int, s: Int): Long {
        val c = Calendar.getInstance()
        c.clear()
        c.set(y, mon - 1, d, h, min, s)
        return c.timeInMillis
    }

    @Test fun splitSameDayKeepsAll() {
        val now = localMs(2026, 3, 2, 10, 0, 0)
        val out = SpentDaySplit.splitByDay(now, 10_000L)
        assertEquals(1, out.size)
        assertEquals(10_000L, out[ReadingCalendar.todayEpochDay(now)])
    }

    @Test fun splitAcrossMidnight() {
        // 记账时刻 00:00:05（次日凌晨5秒），10秒增量紧接其前：5秒记昨天、5秒记今天
        val now = localMs(2026, 3, 2, 0, 0, 5)
        val out = SpentDaySplit.splitByDay(now, 10_000L)
        assertEquals(2, out.size)
        val today = ReadingCalendar.todayEpochDay(now)
        assertEquals(5_000L, out[today])
        assertEquals(5_000L, out[today - 1])
        assertEquals(10_000L, out.values.sum())
    }

    @Test fun splitJustAfterMidnightMostYesterday() {
        val now = localMs(2026, 3, 2, 0, 0, 0) + 1L // 00:00:00.001，10秒增量仅1毫秒属今天、余9999属昨天
        val out = SpentDaySplit.splitByDay(now, 10_000L)
        val today = ReadingCalendar.todayEpochDay(now)
        assertEquals(2, out.size)
        assertEquals(1L, out[today])
        assertEquals(9_999L, out[today - 1])
        assertEquals(10_000L, out.values.sum())
    }

    @Test fun splitInvalidInputsEmpty() {
        val now = localMs(2026, 3, 2, 10, 0, 0)
        assertTrue(SpentDaySplit.splitByDay(now, 0L).isEmpty())
        assertTrue(SpentDaySplit.splitByDay(now, -1000L).isEmpty())
        assertTrue(SpentDaySplit.splitByDay(0L, 10_000L).isEmpty())
    }

    @Test fun recentDayDiffNaturalDays() {
        val day1Late = localMs(2026, 3, 1, 23, 59, 0)
        val day2Early = localMs(2026, 3, 2, 0, 1, 0)
        assertEquals(1L, RecentOpenedFormat.dayDiff(day1Late, day2Early)) // 跨午夜2分钟差算1天
        assertEquals(0L, RecentOpenedFormat.dayDiff(day2Early, day2Early + 30L * 60L * 1000L)) // 同日不变
        assertEquals(0L, RecentOpenedFormat.dayDiff(day2Early + 5L * 86400000L, day2Early)) // 未来钳0
    }

    @Test fun uniqueBackupNameSkipsTaken() {
        val taken = setOf("b.zip", "b (1).zip")
        assertEquals("b (2).zip", me.zhanghai.android.files.vault.VaultBackupRules.uniqueBackupFileName("b.zip") { it in taken })
        assertEquals("c.zip", me.zhanghai.android.files.vault.VaultBackupRules.uniqueBackupFileName("c.zip") { it in taken })
        assertEquals("d (1)", me.zhanghai.android.files.vault.VaultBackupRules.uniqueBackupFileName("d") { it == "d" })
    }
}
