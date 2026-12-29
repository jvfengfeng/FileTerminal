package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch233MediaCardDedupTest {

    private fun item(key: String, title: String, addedAt: Long) =
        MediaItem(key = key, type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = addedAt)

    @Test fun recentAddedExcludingOverlap() {
        val a = MediaEntry(item("f:a", "A", 100L), null)
        val b = MediaEntry(item("f:b", "B", 300L), null)
        val c = MediaEntry(item("f:c", "C", 200L), null)
        val entries = listOf(a, b, c)
        // continuing 已含 b 时 recentAdded 专区整表剔除 b，顺序仍按 addedAt 倒序
        assertEquals(listOf("f:c", "f:a"), MediaLibraryQuery.recentAddedExcluding(entries, 12, setOf("f:b")).map { it.item.key })
        // 空排除集回退原 recentAdded 口径
        assertEquals(listOf("f:b", "f:c", "f:a"), MediaLibraryQuery.recentAddedExcluding(entries, 12, emptySet()).map { it.item.key })
        // 全排除后为空专区，界面整区不渲染
        assertTrue(MediaLibraryQuery.recentAddedExcluding(entries, 12, setOf("f:a", "f:b", "f:c")).isEmpty())
        // limit 0 仍为空
        assertTrue(MediaLibraryQuery.recentAddedExcluding(entries, 0, emptySet()).isEmpty())
    }

    @Test fun finishedProgressSummaryDedup() {
        // 已读完 100% 时百分比行已显示已读完，底部页码或章节摘要抑制为 null，走累计回退
        assertNull(CardInfoDedup.finishedProgressSummary("第 110 / 110 页", true))
        assertEquals("读到第 5 章", CardInfoDedup.finishedProgressSummary("读到第 5 章", false))
        assertNull(CardInfoDedup.finishedProgressSummary(null, false))
        assertNull(CardInfoDedup.finishedProgressSummary(null, true))
        assertEquals("", CardInfoDedup.finishedProgressSummary("", false))
    }

    @Test fun mangaCardSummaryFinishedNewLine() {
        // statsOf(600000,110,110): finished 已读完含累计 10分钟；卡片口径有百分比时整行抑制（与百分比行已读完重复）
        val done = MangaPageSpeed.statsOf(600000L, 110L, 110L)
        assertEquals("", MangaPageSpeed.cardSummaryLine(done, true))
        assertEquals("已读完 · 累计 10分钟", MangaPageSpeed.cardSummaryLine(done, false))
        // 未读完且百分比已知时保留原行（页速与预计剩余与百分比互补不重复）
        val reading = MangaPageSpeed.statsOf(120000L, 10L, 110L)
        assertTrue(MangaPageSpeed.cardSummaryLine(reading, true).contains("预计剩余 约 20 分钟"))
    }
}
