package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch61Test {

    private fun ed(y: Int, m: Int, d: Int): Long = ReadingCalendar.epochDayOf(y, m, d)

    // ---- 阅读日历：日期聚合 / 连续天数 / 热力等级 ----

    @Test fun calendarCivilRoundTrip() {
        // 已知 epochDay：1970-01-01=0，2026-03-02 应为周一
        assertEquals(0L, ed(1970, 1, 1))
        assertEquals(3, ReadingCalendar.weekdayMon0(0L)) // 周四
        val monday = ed(2026, 3, 2)
        assertEquals(0, ReadingCalendar.weekdayMon0(monday))
        assertEquals(intArrayOf(2026, 3, 2).toList(), ReadingCalendar.civilOf(monday).toList())
        assertEquals("2026-03-02", ReadingCalendar.dayKeyOf(monday))
        // 跨月/闰年回转
        assertEquals("2024-02-29", ReadingCalendar.dayKeyOf(ed(2024, 2, 29)))
        assertEquals("2026-12-31", ReadingCalendar.dayKeyOf(ed(2026, 12, 31)))
        assertEquals("2027-01-01", ReadingCalendar.dayKeyOf(ed(2026, 12, 31) + 1))
    }

    @Test fun calendarWeekCrossMonth() {
        // 2026-03-02 是周一；本周含 3-02，周日 3-01 属于上一周（跨月）
        val today = ed(2026, 3, 2)
        val map = mapOf(
            "2026-02-28" to 60_000L,
            "2026-03-01" to 120_000L,
            "2026-03-02" to 30_000L
        )
        assertEquals(30_000L, ReadingCalendar.weekMs(map, today))
        assertEquals(3, ReadingCalendar.streakDays(map, today))
        assertEquals(30_000L, ReadingCalendar.summary(map, today).todayMs)
    }

    @Test fun calendarStreakBreakAndTodayUnread() {
        val today = ed(2026, 3, 10)
        val unreadToday = mapOf("2026-03-09" to 1000L, "2026-03-08" to 1000L, "2026-03-06" to 1000L)
        assertEquals(2, ReadingCalendar.streakDays(unreadToday, today))
        val broken = mapOf("2026-03-08" to 1000L, "2026-03-07" to 1000L)
        assertEquals(0, ReadingCalendar.streakDays(broken, today))
        val gapped = mapOf("2026-03-10" to 1000L, "2026-03-08" to 1000L)
        assertEquals(1, ReadingCalendar.streakDays(gapped, today))
        assertEquals(0, ReadingCalendar.streakDays(emptyMap(), today))
    }

    @Test fun calendarHeatLevelsAndGrid() {
        assertEquals(0, ReadingCalendar.heatLevel(0L))
        assertEquals(0, ReadingCalendar.heatLevel(-5L))
        assertEquals(1, ReadingCalendar.heatLevel(60_000L))
        assertEquals(2, ReadingCalendar.heatLevel(10L * 60 * 1000L))
        assertEquals(3, ReadingCalendar.heatLevel(45L * 60 * 1000L))
        assertEquals(4, ReadingCalendar.heatLevel(90L * 60 * 1000L))
        assertEquals(4, ReadingCalendar.heatLevel(60L * 60 * 1000L))

        val today = ed(2026, 3, 4) // 周三
        val map = mapOf("2026-03-04" to 90L * 60 * 1000L, "2026-03-02" to 1000L)
        val grid = ReadingCalendar.grid(map, today, weeks = 2)
        assertEquals(2, grid.size)
        assertEquals(7, grid[0].size)
        val lastCol = grid[1]
        assertEquals(ed(2026, 3, 2), lastCol[0].epochDay)
        assertEquals(ed(2026, 3, 4), lastCol[2].epochDay)
        assertEquals(4, lastCol[2].level)
        assertFalse(lastCol[2].future)
        assertTrue(lastCol[3].future)
        assertEquals(0L, lastCol[3].ms)
        val sum = ReadingCalendar.summary(map, today)
        assertEquals(12, sum.weeks.size)
    }

    @Test fun calendarAccumulateAndNormalize() {
        val m1 = ReadingCalendar.accumulate(emptyMap(), "2026-03-01", 1000L)
        val m2 = ReadingCalendar.accumulate(m1, "2026-03-01", 2000L)
        assertEquals(3000L, m2["2026-03-01"])
        assertEquals(m1, ReadingCalendar.accumulate(m1, "2026-03-01", 0L))
        assertEquals(m1, ReadingCalendar.accumulate(m1, "2026-03-01", -5L))
        assertEquals(m1, ReadingCalendar.accumulate(m1, "not-a-date", 1000L))
        val big = ReadingCalendar.accumulate(emptyMap(), "2026-03-01", ReadingCalendar.MAX_DAY_MS + 1000L)
        assertEquals(ReadingCalendar.MAX_DAY_MS, big["2026-03-01"])
        val norm = ReadingCalendar.normalize(mapOf("bad" to 100L, "2026-01-01" to 0L, "2026-02-01" to 5000L, "2026-02-02" to -1L, "2026-02-30" to 100L))
        assertEquals(mapOf("2026-02-01" to 5000L), norm)
        assertTrue(ReadingCalendar.normalize(null).isEmpty())
        assertNull(ReadingCalendar.parseDay("2026/01/01"))
        assertNull(ReadingCalendar.parseDay("2026-02-30"))
        assertNull(ReadingCalendar.parseDay(null))
    }

    // ---- 小说笔记：空摘录 / 截断 / 兼容 / 导出格式 ----

    @Test fun noteNormalizeAndTruncation() {
        assertEquals("", NovelHighlightNotes.normalizeExcerpt("   "))
        assertEquals("", NovelHighlightNotes.normalizeAnnotation(null))
        assertEquals("批注", NovelHighlightNotes.normalizeAnnotation("  批注  "))
        val long = "字".repeat(200)
        assertEquals(80, NovelHighlightNotes.normalizeExcerpt(long).length)
        assertEquals(200, NovelHighlightNotes.normalizeAnnotation(long).length)
        assertFalse(NovelHighlightNotes.isSaveable(""))
        assertFalse(NovelHighlightNotes.isSaveable("   "))
        assertTrue(NovelHighlightNotes.isSaveable("第一段"))
    }

    @Test fun noteSorting() {
        val a = NovelBookmark(2, 0f, 1, 300L, "甲")
        val b = NovelBookmark(1, 0f, 5, 100L, "乙")
        val c = NovelBookmark(1, 0f, 5, 50L, "丙")
        val sorted = NovelHighlightNotes.sorted(listOf(a, b, c))
        assertEquals(listOf("丙", "乙", "甲"), sorted.map { it.excerpt })
    }

    @Test fun noteExportLocalAndVault() {
        val local = NovelBookmark(0, 0.5f, 2, 1_700_000_000_000L, "山是山", "  要点  ")
        val localText = NovelHighlightNotes.exportText("f:/book", "我的书", listOf(local)) { null }
        assertTrue(localText.startsWith("笔记清单：我的书（共 1 项）"))
        assertTrue(localText.contains("第 1 章 · 第 3 段"))
        assertTrue(localText.contains("山是山"))
        assertTrue(localText.contains("批注：要点"))
        val vaultText = NovelHighlightNotes.exportText("v:node1", "绝密书名", listOf(local)) { "绝密章名" }
        assertTrue(vaultText.startsWith("保险箱笔记清单（共 1 项）"))
        assertFalse(vaultText.contains("山是山"))
        assertFalse(vaultText.contains("要点"))
        assertFalse(vaultText.contains("绝密"))
        assertTrue(vaultText.contains(BookmarkExport.VAULT_EXCERPT_PLACEHOLDER))
        val empty = NovelHighlightNotes.exportText("f:/x", "空书", emptyList()) { null }
        assertEquals("笔记清单：空书（共 0 项）\n暂无笔记。", empty)
        val emptyVault = NovelHighlightNotes.exportText("v:n", "s", emptyList()) { null }
        assertEquals("保险箱笔记清单（共 0 项）\n暂无笔记。", emptyVault)
    }

    @Test fun bookmarkExportNoteAppendedOnlyLocal() {
        val withNote = NovelBookmark(0, 0f, 0, 0L, "摘录", "备注甲")
        val line = BookmarkExport.lineOf("f:/b", withNote, "第一章")
        assertEquals("- 第一章 · 第 1 段：摘录｜批注：备注甲", line)
        val vaultLine = BookmarkExport.lineOf("v:n", withNote, "真实章名")
        assertTrue(vaultLine.contains(BookmarkExport.VAULT_EXCERPT_PLACEHOLDER))
        assertFalse(vaultLine.contains("备注甲"))
        assertFalse(vaultLine.contains("真实章名"))
    }
}
