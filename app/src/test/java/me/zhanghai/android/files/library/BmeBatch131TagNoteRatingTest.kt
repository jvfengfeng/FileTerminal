package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第131批 标签/备注/评分边界纯逻辑单测（手工复算）。 */
class BmeBatch131TagNoteRatingTest {

    private fun entry(key: String, tags: List<String> = emptyList(), rating: Int = 0) =
        MediaEntry(MediaItem(key = key, type = "novel", title = key, addedAt = 1L, tags = tags, rating = rating), null)

    @Test fun tagStatsNormalizesCaseAndSpace() {
        // 手工复算：a:[SciFi,Classic] b:[scifi] c:[" SciFi "] 规范化后 scifi=3、classic=1，计数降序同频名称升序
        val entries = listOf(
            entry("f:/a", listOf("SciFi", "Classic")),
            entry("f:/b", listOf("scifi")),
            entry("f:/c", listOf(" SciFi "))
        )
        val stats = TagStats.counts(entries)
        assertEquals(listOf(TagStats.TagCount("scifi", 3), TagStats.TagCount("classic", 1)), stats)
        assertEquals(3, TagStats.countOf(stats, " SCIFI "))
        assertEquals(listOf("scifi" to 3, "classic" to 1), MediaLibraryQuery.allTags(entries))
        // 与筛选一致：SciFi 过滤命中的就是统计里 scifi 的 3 项
        assertEquals(3, MediaLibraryQuery.filterByTag(entries, "SciFi").size)
        // 空白标签不计数
        assertEquals(0, TagStats.countOf(TagStats.counts(listOf(entry("f:/z", listOf(" ")))), ""))
    }

    @Test fun filterByMinRatingClampsDirtyRating() {
        // 手工复算：评分 [9,3,0,5] 先钳 [5,3,0,5]；min=5 -> 2 项（9 与 5，均按钳后 5 比较）；min=3 -> 3 项；min=0 不过滤 4 项
        val entries = listOf(entry("f:/a", rating = 9), entry("f:/b", rating = 3), entry("f:/c", rating = 0), entry("f:/d", rating = 5))
        assertEquals(listOf("f:/a", "f:/d"), MediaLibraryQuery.filterByMinRating(entries, 5).map { it.item.key })
        assertEquals(3, MediaLibraryQuery.filterByMinRating(entries, 3).size)
        assertEquals(4, MediaLibraryQuery.filterByMinRating(entries, 0).size)
        // 与分布口径一致：RatingStats 将 9 计为 5 星
        assertEquals(2, RatingStats.distribution(entries).countOf(5))
    }

    @Test fun batchEditReportLines() {
        // 手工逐字复算（与实现字符串拼接逐字对齐）
        assertEquals("标签：0 项变更（共 3 项，3 项未生效）", BatchEditReport.line("标签", 3, 0, 3))
        assertEquals("评分：已更新 3 项，2 项未生效（共 5 项）", BatchEditReport.line("评分", 5, 3, 2))
        assertEquals("备注：已更新 4 项", BatchEditReport.line("备注", 4, 4, 0))
        assertEquals("备注：未选择条目", BatchEditReport.line("备注", 0, 0, 0))
        // 超界钳制：changed 超出 selected 按 selected 计；负 skipped 按 0
        assertEquals("标签：已更新 5 项", BatchEditReport.line("标签", 5, 9, -2))
        assertTrue(BatchEditReport.line("评分", 5, 0, 0).contains("0 项变更"))
    }

    @Test fun entryNoteLimitsVerified() {
        // 核查结论锁定：超长截 200、空白归空、摘要换行原样保留（不折叠，卡片多行 ellipsis 承接）、恰 40 字不加省略号
        assertEquals(200, EntryNotes.normalize("x".repeat(250)).length)
        assertEquals("", EntryNotes.normalize("   "))
        assertEquals("a\nb", EntryNotes.summary("a\nb"))
        assertEquals(40, EntryNotes.summary("y".repeat(40)).length)
        assertEquals("abc…", EntryNotes.summary("abcdefgh", limit = 3))
    }
}
