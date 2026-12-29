package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch273MediaFilterTest {

    @Test fun globalSearchEmptyThreeStates() {
        assertEquals("输入关键词后开始搜索。", DialogText.globalSearchEmptyLine(true, false, 0))
        assertEquals("没有匹配「」的条目，可换个关键词或清除筛选试试。", DialogText.globalSearchEmptyLine(false, true, 5))
        assertEquals("还没有可搜索的条目。先在媒体库添加内容后再试。", DialogText.globalSearchEmptyLine(false, true, 0))
        assertEquals("", DialogText.globalSearchEmptyLine(false, false, 5))
    }

    @Test fun ungroupedEmptyThreeStates() {
        assertEquals("没有符合条件的条目。清空搜索或切换筛选项试试。", DialogText.ungroupedEmptyLine(true, true))
        assertEquals("没有符合条件的条目。清空搜索或切换筛选项试试。", DialogText.ungroupedEmptyLine(true, false))
        assertEquals("该作用域还没有条目。先在媒体库添加内容。", DialogText.ungroupedEmptyLine(false, true))
        assertEquals("还没有未分组的文件。", DialogText.ungroupedEmptyLine(false, false))
    }

    @Test fun pruneSelectedTagsKeepsLiveOnly() {
        val picked = MediaLibraryQuery.pruneSelectedTags(listOf(" SciFi ", "gone", "", "  "), listOf("scifi", "Drama"))
        assertEquals(setOf("scifi"), picked)
        assertEquals(emptySet<String>(), MediaLibraryQuery.pruneSelectedTags(listOf("gone"), listOf("scifi")))
        assertEquals(emptySet<String>(), MediaLibraryQuery.pruneSelectedTags(null, null))
        assertEquals(emptySet<String>(), MediaLibraryQuery.pruneSelectedTags(listOf("a"), emptyList()))
    }

    @Test fun tagChipCountNormalized() {
        val counts = mapOf("scifi" to 3, "drama" to 2)
        assertEquals(3, MediaLibraryQuery.tagChipCount(counts, "SciFi"))
        assertEquals(2, MediaLibraryQuery.tagChipCount(counts, " drama "))
        assertEquals(0, MediaLibraryQuery.tagChipCount(counts, "gone"))
        assertEquals(0, MediaLibraryQuery.tagChipCount(counts, null))
        assertEquals(0, MediaLibraryQuery.tagChipCount(counts, ""))
    }

    @Test fun globalSearchTitleCountSumsSections() {
        assertEquals(0, MediaLibraryQuery.globalSearchTitleCount(emptyList()))
        assertEquals(5, MediaLibraryQuery.globalSearchTitleCount(listOf(2, 0, 3)))
        assertEquals(5, MediaLibraryQuery.globalSearchTitleCount(listOf(-1, 5)))
    }

    @Test fun combinedFilterKeepsAndSemantics() {
        val a = MediaEntry(MediaItem(key = "f:a", type = MediaLibrary.TYPE_NOVEL, title = "A", addedAt = 1L, rating = 5, tags = listOf("scifi", "fav"), favorite = true), null)
        val b = MediaEntry(MediaItem(key = "f:b", type = MediaLibrary.TYPE_NOVEL, title = "B", addedAt = 2L, rating = 5, tags = listOf("scifi"), favorite = true), null)
        val c = MediaEntry(MediaItem(key = "f:c", type = MediaLibrary.TYPE_NOVEL, title = "C", addedAt = 3L, rating = 2, tags = listOf("scifi", "fav"), favorite = true), null)
        val entries = listOf(a, b, c)
        var base = MediaLibraryQuery.filterByState(entries, MediaStateFilter.FAVORITES)
        base = MediaLibraryQuery.filterByMinRating(base, 4)
        base = MediaLibraryQuery.filterByTags(base, listOf("scifi", "fav"))
        assertEquals(listOf("f:a"), base.map { it.item.key })
        assertTrue(base.size == 1)
    }
}
