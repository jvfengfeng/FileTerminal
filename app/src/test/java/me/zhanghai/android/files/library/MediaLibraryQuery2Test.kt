package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MediaLibraryQuery2Test {

    private fun item(key: String, title: String, addedAt: Long, tags: List<String> = emptyList(), read: Boolean? = null) =
        MediaItem(key = "v:$key", type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = addedAt, readOverride = read, tags = tags)

    private fun prog(key: String, value: Long, total: Long, updatedAt: Long = 0) =
        MediaProgress(key = "v:$key", type = MediaLibrary.TYPE_NOVEL, title = key, value = value, extra = null, updatedAt = updatedAt, total = total)

    @Test fun normalizeTagsRules() {
        assertEquals(listOf("scifi", "经典"), MediaLibrary.normalizeTags(listOf(" SciFi ", "scifi", "经典", "  ")))
        assertEquals(24, MediaLibrary.normalizeTags(listOf("x".repeat(40)))[0].length)
        assertEquals(8, MediaLibrary.normalizeTags((1..20).map { "t$it" }).size)
        assertTrue(MediaLibrary.normalizeTags(emptyList()).isEmpty())
    }

    @Test fun recentAddedOrderAndLimit() {
        val entries = listOf(
            MediaEntry(item("a", "A", 100), null),
            MediaEntry(item("b", "B", 300), null),
            MediaEntry(item("c", "C", 200), null)
        )
        assertEquals(listOf("v:b", "v:c", "v:a"), MediaLibraryQuery.recentAdded(entries).map { it.item.key })
        assertEquals(listOf("v:b"), MediaLibraryQuery.recentAdded(entries, 1).map { it.item.key })
    }

    @Test fun allTagsCountsAndFilter() {
        val entries = listOf(
            MediaEntry(item("a", "A", 1, tags = listOf("scifi", "classic")), null),
            MediaEntry(item("b", "B", 1, tags = listOf("scifi")), null),
            MediaEntry(item("c", "C", 1), null)
        )
        assertEquals(listOf("scifi" to 2, "classic" to 1), MediaLibraryQuery.allTags(entries))
        assertEquals(listOf("v:a", "v:b"), MediaLibraryQuery.filterByTag(entries, " SciFi ").map { it.item.key })
        assertEquals(entries, MediaLibraryQuery.filterByTag(entries, ""))
    }

    @Test fun pickRandomPrefersUnfinishedAndRespectsSeed() {
        val entries = listOf(
            MediaEntry(item("done", "Done", 1), prog("done", 10, 10)),
            MediaEntry(item("u1", "U1", 1), null),
            MediaEntry(item("u2", "U2", 1), prog("u2", 3, 10))
        )
        val picked = MediaLibraryQuery.pickRandom(entries, 1, Random(42))
        assertEquals(1, picked.size)
        assertTrue(picked[0].item.key != "v:done") // 已读完不入选
        // 已读完是唯一候选时仍返回
        val only = listOf(MediaEntry(item("done", "Done", 1), prog("done", 10, 10)))
        assertEquals(listOf("v:done"), MediaLibraryQuery.pickRandom(only, 1, Random(1)).map { it.item.key })
        assertTrue(MediaLibraryQuery.pickRandom(emptyList(), 3, Random(1)).isEmpty())
        assertTrue(MediaLibraryQuery.pickRandom(entries, 0, Random(1)).isEmpty())
    }
}
