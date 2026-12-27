package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class BmeBatch30Test {

    private fun entry(key: String, lastOpenedAt: Long = 0L): MediaEntry =
        MediaEntry(MediaItem(key = key, type = "novel", title = "t", addedAt = 1L, lastOpenedAt = lastOpenedAt), null)

    // ---- 任务 1 未分组条目统计（计数/作用域隔离/空口径） ----
    @Test fun ungroupedStatsRules() {
        val entries = listOf(
            entry("f:/a"), entry("f:/b"), entry("f:/c")
        )
        val grouped = setOf("f:/a")
        val c = UngroupedStats.counts(entries, grouped)
        assertEquals(UngroupedStats.Count(3, 2), c)
        assertEquals("未分组：2 项（共 3 项）", UngroupedStats.lineOf(c))
        assertEquals("未分组：2 项（共 3 项）", UngroupedStats.summaryLine(c))
        assertEquals(UngroupedStats.Count(3, 0), UngroupedStats.counts(entries, setOf("f:/a", "f:/b", "f:/c")))
        assertEquals(UngroupedStats.Count(3, 3), UngroupedStats.counts(entries, emptySet()))
        assertEquals("未分组：0 项（共 3 项）", UngroupedStats.lineOf(UngroupedStats.Count(3, 0)))
        // 空口径：总数为 0 只显示「未分组 0 项」
        val empty = UngroupedStats.counts(emptyList(), emptySet())
        assertEquals(UngroupedStats.Count(0, 0), empty)
        assertEquals("未分组 0 项", UngroupedStats.lineOf(empty))
        assertEquals("未分组 0 项", UngroupedStats.summaryLine(empty))
        // 作用域隔离混排
        val mixed = entries + listOf(entry("v:1"), entry("v:2"))
        assertEquals(UngroupedStats.Count(3, 2), UngroupedStats.scopedCounts(mixed, "local", grouped))
        assertEquals(UngroupedStats.Count(2, 1), UngroupedStats.scopedCounts(mixed, "vault", setOf("v:1")))
        assertEquals(UngroupedStats.Count(3, 2), UngroupedStats.scopedCounts(mixed, "", grouped))
        // 分组外 key 不影响计数（幽灵分组 key 被忽略）
        assertEquals(UngroupedStats.Count(3, 2), UngroupedStats.counts(entries, setOf("f:/a", "f:/ghost")))
    }

    // ---- 任务 2 书签数量统计（四类汇总/作用域隔离/只数字/空口径） ----
    @Test fun bookmarkStatsRules() {
        val c = BookmarkStats.counts(3, 2, 1, 4)
        assertEquals(BookmarkStats.Count(3, 2, 1, 4), c)
        assertEquals(10, c.total)
        assertEquals("书签：共 10 个 · 小说 3 · 漫画 2 · PDF 1 · 视频 4", BookmarkStats.lineOf(c))
        assertEquals("书签：共 10 个 · 小说 3 · 漫画 2 · PDF 1 · 视频 4", BookmarkStats.summaryLine(c))
        assertEquals(BookmarkStats.Count(0, 0, 0, 0), BookmarkStats.counts(-1, -2, -3, -4))
        assertEquals("书签 0 个", BookmarkStats.lineOf(BookmarkStats.counts(0, 0, 0, 0)))
        assertEquals("书签：共 1 个 · 小说 0 · 漫画 1 · PDF 0 · 视频 0", BookmarkStats.lineOf(BookmarkStats.counts(0, 1, 0, 0)))
        // 按映射汇总 + 作用域隔离（负计数钳 0）
        val novel = mapOf("f:/a" to 2, "v:1" to 5)
        val manga = mapOf("f:/b" to 1, "v:2" to 3)
        val pdf = mapOf("f:/c" to -9, "v:3" to 2)
        val video = mapOf("f:/d" to 4, "v:4" to 0)
        assertEquals(BookmarkStats.Count(2, 1, 0, 4), BookmarkStats.countsFromMaps(novel, manga, pdf, video, "local"))
        assertEquals(BookmarkStats.Count(5, 3, 2, 0), BookmarkStats.countsFromMaps(novel, manga, pdf, video, "vault"))
        assertEquals(BookmarkStats.Count(2, 1, 0, 4), BookmarkStats.countsFromMaps(novel, manga, pdf, video, ""))
        assertEquals(BookmarkStats.Count(0, 0, 0, 0), BookmarkStats.countsFromMaps(emptyMap(), emptyMap(), emptyMap(), emptyMap(), "local"))
        assertEquals("书签：共 7 个 · 小说 2 · 漫画 1 · PDF 0 · 视频 4", BookmarkStats.lineOf(BookmarkStats.countsFromMaps(novel, manga, pdf, video, "local")))
    }

    // ---- 任务 3 最近打开统计（今日/近7天自然日边界/作用域隔离） ----
    private fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun daysBefore(nowMs: Long, days: Int): Long = startOfDay(nowMs) - days * 86_400_000L + 3_600_000L

    @Test fun recentOpenStatsRules() {
        // 固定时钟：取 now 的本地自然日中点构造时间戳，避免时区/时刻 flaky
        val now = startOfDay(System.currentTimeMillis()) + 12L * 3_600_000L
        assertEquals(0L, RecentOpenedFormat.dayDiff(now, now))
        assertEquals(1L, RecentOpenedFormat.dayDiff(daysBefore(now, 1), now))
        assertEquals(6L, RecentOpenedFormat.dayDiff(daysBefore(now, 6), now))
        assertEquals(7L, RecentOpenedFormat.dayDiff(daysBefore(now, 7), now))
        val entries = listOf(
            entry("f:/today1", lastOpenedAt = now),
            entry("f:/today2", lastOpenedAt = daysBefore(now, 0)),
            entry("f:/yesterday", lastOpenedAt = daysBefore(now, 1)),
            entry("f:/six", lastOpenedAt = daysBefore(now, 6)),
            entry("f:/seven", lastOpenedAt = daysBefore(now, 7)),
            entry("f:/old", lastOpenedAt = daysBefore(now, 30)),
            entry("f:/never", lastOpenedAt = 0L)
        )
        // 今日：today1/today2 共 2；近7天含今日：today×2+昨天+6天前=4；7天前/30天前/从未打开不计
        val c = RecentOpenStats.counts(entries, now)
        assertEquals(RecentOpenStats.Count(2, 4), c)
        assertEquals("今日打开 2 项 · 近 7 天打开 4 项", RecentOpenStats.lineOf(c))
        assertEquals("今日打开 2 项 · 近 7 天打开 4 项", RecentOpenStats.summaryLine(c))
        // 未来时间戳按今天计（dayDiff 回退 0 同口径）
        val future = listOf(entry("f:/f", lastOpenedAt = now + 86_400_000L))
        assertEquals(RecentOpenStats.Count(1, 1), RecentOpenStats.counts(future, now))
        // 空 / 从未打开
        assertEquals(RecentOpenStats.Count(0, 0), RecentOpenStats.counts(emptyList(), now))
        assertEquals(RecentOpenStats.Count(0, 0), RecentOpenStats.counts(listOf(entry("f:/n", 0L)), now))
        assertEquals("今日打开 0 项 · 近 7 天打开 0 项", RecentOpenStats.lineOf(RecentOpenStats.Count(0, 0)))
        // 作用域隔离混排
        val mixed = entries + listOf(
            entry("v:1", lastOpenedAt = now),
            entry("v:2", lastOpenedAt = daysBefore(now, 3))
        )
        assertEquals(RecentOpenStats.Count(2, 4), RecentOpenStats.scopedCounts(mixed, "local", now))
        assertEquals(RecentOpenStats.Count(1, 2), RecentOpenStats.scopedCounts(mixed, "vault", now))
        assertEquals(RecentOpenStats.Count(2, 4), RecentOpenStats.scopedCounts(mixed, "", now))
    }
}
