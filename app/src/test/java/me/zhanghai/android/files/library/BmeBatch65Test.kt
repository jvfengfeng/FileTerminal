package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch65Test {

    private fun item(key: String, type: String, title: String, addedAt: Long = 0L, tags: List<String> = emptyList(), favorite: Boolean = false) =
        MediaItem(key = key, type = type, title = title, addedAt = addedAt, tags = tags, favorite = favorite)

    private val localItems = listOf(
        item("f:/n/a.txt", MediaLibrary.TYPE_NOVEL, "Alpha Novel", 100, listOf("sci-fi")),
        item("f:/m/b.zip", MediaLibrary.TYPE_MANGA, "Beta Comics", 200),
        item("f:/v/c.mp4", MediaLibrary.TYPE_VIDEO, "Gamma Movie", 300, listOf("drama")),
        item("f:/p/d.pdf", MediaLibrary.TYPE_PDF, "Delta Doc", 400),
        item("v:node1", MediaLibrary.TYPE_NOVEL, "Alpha Vault", 500)
    )

    private val groupMap = mapOf(
        "f:/n/a.txt" to listOf("科幻区"),
        "f:/m/b.zip" to listOf("热血漫")
    )

    @Test fun globalSearchByTitleCaseInsensitive() {
        val s = LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "alpha")
        assertEquals(1, LibraryGlobalSearch.totalHits(s))
        assertEquals(MediaLibrary.TYPE_NOVEL, s[0].type)
        assertEquals("小说", s[0].label)
        assertEquals(LibraryGlobalSearch.Rank.TITLE, s[0].hits[0].rank)
        val upper = LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "ALPHA")
        assertEquals(1, LibraryGlobalSearch.totalHits(upper))
    }

    @Test fun globalSearchEmptyQuery() {
        assertTrue(LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "").isEmpty())
        assertTrue(LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "   ").isEmpty())
        assertTrue(LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, null).isEmpty())
    }

    @Test fun globalSearchByGroupAndTag() {
        val byGroup = LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "科幻")
        assertEquals(1, LibraryGlobalSearch.totalHits(byGroup))
        assertEquals(LibraryGlobalSearch.Rank.GROUP, byGroup[0].hits[0].rank)
        assertEquals("科幻区", byGroup[0].hits[0].matchedText)
        val byTag = LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "drama")
        assertEquals(1, LibraryGlobalSearch.totalHits(byTag))
        assertEquals(LibraryGlobalSearch.Rank.TAG, byTag[0].hits[0].rank)
        assertEquals("drama", byTag[0].hits[0].matchedText)
    }

    @Test fun globalSearchScopeIsolation() {
        val local = LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_LOCAL, "Alpha")
        assertEquals(1, LibraryGlobalSearch.totalHits(local))
        val vault = LibraryGlobalSearch.search(localItems, groupMap, MediaLibrary.SCOPE_VAULT, "Alpha")
        assertEquals(1, LibraryGlobalSearch.totalHits(vault))
        assertEquals("v:node1", vault[0].hits[0].key)
    }

    @Test fun globalSearchMultiTokenAndOrdering() {
        val items = listOf(
            item("f:/1", MediaLibrary.TYPE_NOVEL, "Red Apple", 10),
            item("f:/2", MediaLibrary.TYPE_NOVEL, "Red Banana", 20),
            item("f:/3", MediaLibrary.TYPE_VIDEO, "Red Apple Video", 30)
        )
        val both = LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "red apple")
        assertEquals(2, LibraryGlobalSearch.totalHits(both))
        assertEquals(MediaLibrary.TYPE_NOVEL, both[0].type)
        assertEquals(MediaLibrary.TYPE_VIDEO, both[1].type)
        val fav = listOf(
            item("f:/a", MediaLibrary.TYPE_NOVEL, "Same", 1, favorite = false),
            item("f:/b", MediaLibrary.TYPE_NOVEL, "Same", 2, favorite = true)
        )
        val ordered = LibraryGlobalSearch.search(fav, emptyMap(), MediaLibrary.SCOPE_LOCAL, "Same")
        assertEquals("f:/b", ordered[0].hits[0].key)
    }

    @Test fun groupNamesByKeyDedup() {
        val groups = listOf(
            MediaGroup("g1", MediaLibrary.TYPE_NOVEL, "收藏", 0),
            MediaGroup("g2", MediaLibrary.TYPE_NOVEL, "收藏", 0),
            MediaGroup("g3", MediaLibrary.TYPE_NOVEL, "常用", 0)
        )
        val m = LibraryGlobalSearch.groupNamesByKey(groups, mapOf("g1" to listOf("k1"), "g2" to listOf("k1"), "g3" to listOf("k1")))
        assertEquals(listOf("收藏", "常用"), m["k1"])
    }

    private fun cand(path: String, size: Long, mtime: Long = 0L) = LargeFileCleaner.Candidate(path, path.substringAfterLast('/'), size, mtime)

    @Test fun largeFilterSortAndTotal() {
        val input = listOf(cand("/a/big.bin", 600L * 1024 * 1024, 100), cand("/a/small.bin", 10L), cand("/a/mid.bin", 200L * 1024 * 1024, 200))
        val filtered = LargeFileCleaner.filterSort(input, LargeFileCleaner.THRESHOLD_100MB)
        assertEquals(listOf("/a/big.bin", "/a/mid.bin"), filtered.map { it.path })
        assertEquals(1, LargeFileCleaner.filterSort(input, LargeFileCleaner.THRESHOLD_500MB).size)
        assertTrue(LargeFileCleaner.filterSort(input, LargeFileCleaner.THRESHOLD_1GB).isEmpty())
        assertEquals(LargeFileCleaner.THRESHOLD_100MB, LargeFileCleaner.thresholdFor("100 MB"))
        assertEquals(LargeFileCleaner.THRESHOLD_1GB, LargeFileCleaner.thresholdFor("1 GB"))
        assertEquals(LargeFileCleaner.THRESHOLD_100MB, LargeFileCleaner.thresholdFor("不存在"))
        val sel = setOf("/a/big.bin", "/a/mid.bin", "/missing")
        assertEquals(800L * 1024 * 1024, LargeFileCleaner.selectedTotal(filtered, sel))
        assertTrue(LargeFileCleaner.summary(filtered, sel).contains("已选 2 项"))
        assertTrue(LargeFileCleaner.summary(filtered, sel).contains("800.0 MB"))
    }

    @Test fun largeSkipRules() {
        assertTrue(LargeFileCleaner.shouldSkip(".hidden", false, false))
        assertTrue(LargeFileCleaner.shouldSkip(".config", true, false))
        assertTrue(LargeFileCleaner.shouldSkip("Android", true, false))
        assertFalse(LargeFileCleaner.shouldSkip("Android", false, false))
        assertTrue(LargeFileCleaner.shouldSkip("link", false, true))
        assertFalse(LargeFileCleaner.shouldSkip("normal.bin", false, false))
        assertEquals("1.0 GB", LargeFileCleaner.formatSize(LargeFileCleaner.THRESHOLD_1GB))
        assertEquals("未知时间", LargeFileCleaner.formatModified(0))
    }
}
