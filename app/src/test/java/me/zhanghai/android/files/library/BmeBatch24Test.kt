package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.ReadingSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch24Test {

    // ---- 任务 1 阅读速度档位纯逻辑（300/500/800/1200，默认 500 与旧版一致） ----
    @Test fun readingSpeedRules() {
        assertEquals(500, ReadingSpeed.DEFAULT_CPM)
        assertEquals(1, ReadingSpeed.DEFAULT_INDEX)
        assertEquals(ReadingSpeed.DEFAULT_INDEX, ReadingSpeed.restoreIndex(99))
        assertEquals(ReadingSpeed.DEFAULT_INDEX, ReadingSpeed.restoreIndex(-1))
        assertEquals(0, ReadingSpeed.restoreIndex(0))
        assertEquals(3, ReadingSpeed.restoreIndex(3))
        assertEquals(300, ReadingSpeed.cpmOf(0))
        assertEquals(500, ReadingSpeed.cpmOf(1))
        assertEquals(800, ReadingSpeed.cpmOf(2))
        assertEquals(1200, ReadingSpeed.cpmOf(3))
        assertEquals(500, ReadingSpeed.cpmOf(99))
        assertEquals("300 字/分", ReadingSpeed.label(0))
        assertEquals("500 字/分", ReadingSpeed.label(1))
        assertEquals("800 字/分", ReadingSpeed.label(2))
        assertEquals("1200 字/分", ReadingSpeed.label(3))
        assertEquals("500 字/分", ReadingSpeed.label(99))
        // 步进钳制不回绕
        assertEquals(0, ReadingSpeed.step(0, -1))
        assertEquals(3, ReadingSpeed.step(3, 1))
        assertEquals(2, ReadingSpeed.step(1, 1))
        assertEquals(0, ReadingSpeed.step(1, -5))
        assertEquals(3, ReadingSpeed.step(1, 5))
        assertEquals(2, ReadingSpeed.next(1))
        assertEquals(3, ReadingSpeed.next(3))
        assertEquals("reading_speed", ReadingSpeed.PREF_KEY)
        // 与预计时长联动的手算：10000 字在 300/500/1200 档分别为 ceil(33.33)=34 / 20 / ceil(8.33)=9 分钟
        assertEquals(34L, ReadingTimeEstimate.totalMinutes(10000L, ReadingSpeed.cpmOf(0)))
        assertEquals(20L, ReadingTimeEstimate.totalMinutes(10000L, ReadingSpeed.cpmOf(1)))
        assertEquals(9L, ReadingTimeEstimate.totalMinutes(10000L, ReadingSpeed.cpmOf(3)))
    }

    // ---- 任务 2 视频时间点书签去重/排序/格式化（只存时间数值） ----
    @Test fun videoBookmarksRules() {
        val a = VideoBookmark(positionMs = 90_000L, createdAt = 2L)
        val b = VideoBookmark(positionMs = 30_000L, createdAt = 1L)
        val dup = VideoBookmark(positionMs = 90_000L, createdAt = 3L)
        val neg = VideoBookmark(positionMs = -5L, createdAt = -1L)
        // 规范化：负时间/负创建时间钳到 0
        assertEquals(VideoBookmark(0L, 0L), VideoBookmarks.normalize(neg))
        // 去重：同 positionMs 已存在则不新增（不按 createdAt 区分）
        assertTrue(VideoBookmarks.contains(listOf(a), dup))
        assertFalse(VideoBookmarks.contains(listOf(a), b))
        assertEquals(listOf(a), VideoBookmarks.add(listOf(a), dup))
        // 排序：按 positionMs 升序（同点按 createdAt）；新书签插入后有序
        val sorted = VideoBookmarks.add(listOf(a), b)
        assertEquals(listOf(b, a), sorted)
        val withZero = VideoBookmarks.add(sorted, neg)
        assertEquals(0L, withZero.first().positionMs)
        assertEquals(3, withZero.size)
        // 删除：按 positionMs 删除，不存在则原样
        assertEquals(listOf(b), VideoBookmarks.remove(sorted, a))
        assertEquals(sorted, VideoBookmarks.remove(sorted, VideoBookmark(123L, 9L)))
        // 上限：超过 MAX 时保留最新的 MAX_BOOKMARKS 个（与漫画/PDF 书签同口径 takeLast）
        var many: List<VideoBookmark> = emptyList()
        for (i in 0..200) many = VideoBookmarks.add(many, VideoBookmark(positionMs = i * 1000L, createdAt = i.toLong()))
        assertEquals(VideoBookmarks.MAX_BOOKMARKS, many.size)
        assertEquals(1000L, many.first().positionMs)
        assertEquals(200_000L, many.last().positionMs)
        // 时间格式化：毫秒截断到秒；<1h MM:SS；≥1h H:MM:SS；负值按 0
        assertEquals("00:00", VideoBookmarks.formatTime(0L))
        assertEquals("00:00", VideoBookmarks.formatTime(-1000L))
        assertEquals("00:01", VideoBookmarks.formatTime(1999L))
        assertEquals("01:30", VideoBookmarks.formatTime(90_000L))
        assertEquals("59:59", VideoBookmarks.formatTime(3_599_999L))
        assertEquals("1:00:00", VideoBookmarks.formatTime(3_600_000L))
        assertEquals("1:01:01", VideoBookmarks.formatTime(3_661_000L))
        assertEquals(200, VideoBookmarks.MAX_BOOKMARKS)
    }

    // ---- 任务 3 标签使用统计（计数降序、名称升序；作用域隔离） ----
    private fun entry(key: String, vararg tags: String): MediaEntry =
        MediaEntry(MediaItem(key = key, type = "novel", title = "t", addedAt = 1L, tags = tags.toList()), null)

    @Test fun tagStatsRules() {
        val entries = listOf(
            entry("f:/a", "b", "a"),
            entry("f:/b", "a"),
            entry("f:/c", "b", "c"),
            entry("f:/d")
        )
        // 计数：a=2,b=2,c=1；同数按名称升序 -> a,b,c
        val stats = TagStats.counts(entries)
        assertEquals(listOf(TagStats.TagCount("a", 2), TagStats.TagCount("b", 2), TagStats.TagCount("c", 1)), stats)
        assertEquals(2, TagStats.countOf(stats, "a"))
        assertEquals(0, TagStats.countOf(stats, "missing"))
        assertEquals(emptyList<TagStats.TagCount>(), TagStats.counts(emptyList()))
        // 作用域隔离：本地只计 f: 条目，保险箱只计 v: 条目
        val mixed = entries + listOf(entry("v:1", "a"), entry("v:2", "secret"))
        val localStats = TagStats.scopedCounts(mixed, "local")
        assertEquals(3, localStats.size)
        assertEquals(0, TagStats.countOf(localStats, "secret"))
        assertEquals(2, TagStats.countOf(localStats, "a"))
        val vaultStats = TagStats.scopedCounts(mixed, "vault")
        assertEquals(listOf(TagStats.TagCount("a", 1), TagStats.TagCount("secret", 1)), vaultStats)
        // 未知作用域按本地口径（非 vault 即本地，与既有 scope 默认一致）
        assertEquals(localStats, TagStats.scopedCounts(mixed, ""))
    }
}
