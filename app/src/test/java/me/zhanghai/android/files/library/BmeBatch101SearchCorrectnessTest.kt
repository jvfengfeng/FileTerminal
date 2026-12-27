package me.zhanghai.android.files.library

import me.zhanghai.android.files.reader.FullTextSearch
import me.zhanghai.android.files.vault.VaultNode
import me.zhanghai.android.files.vault.VaultSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch101SearchCorrectnessTest {

    private fun item(key: String, title: String, addedAt: Long, tags: List<String> = emptyList()) =
        MediaItem(key = "v:$key", type = MediaLibrary.TYPE_NOVEL, title = title, addedAt = addedAt, tags = tags)

    private fun prog(key: String, value: Long, total: Long, updatedAt: Long = 0) =
        MediaProgress(key = "v:$key", type = MediaLibrary.TYPE_NOVEL, title = key, value = value, extra = null, updatedAt = updatedAt, total = total)

    @Test fun regexSpecialCharsAreLiteral() {
        val entries = listOf(
            MediaEntry(item("a", "a.c file", 1), null),
            MediaEntry(item("b", "abc file", 2), null),
            MediaEntry(item("c", "star * plus + q?", 3), null),
            MediaEntry(item("d", "bracket [a] test", 4), null)
        )
        assertEquals(listOf("v:a"), MediaLibraryQuery.search(entries, "a.c").map { it.item.key })
        assertEquals(listOf("v:c"), MediaLibraryQuery.search(entries, "*").map { it.item.key })
        assertEquals(listOf("v:c"), MediaLibraryQuery.search(entries, "+").map { it.item.key })
        assertEquals(listOf("v:d"), MediaLibraryQuery.search(entries, "[a]").map { it.item.key })
        val chapters = listOf("T" to "price 1.5 and a*b [x]")
        assertEquals(1, FullTextSearch.search(chapters.size, "a*b") { chapters[it] }.hits.size)
        assertEquals(1, FullTextSearch.search(chapters.size, "[x]") { chapters[it] }.hits.size)
    }

    @Test fun fullTextSnippetLongWhitespaceDoesNotCrash() {
        val text = "a" + "\n".repeat(60) + "keyword tail"
        val offset = text.indexOf("keyword")
        assertEquals(61, offset)
        assertEquals(1, FullTextSearch.flatOffsetOf(text, offset))
        val s = FullTextSearch.snippetOf(text, offset, 7)
        assertTrue(s.contains("keyword"))
        assertFalse(s.startsWith("…"))
        assertEquals(0, FullTextSearch.flatOffsetOf("   abc", 3))
        assertEquals(5, FullTextSearch.flatOffsetOf("hello world", 6))
        val chapters = listOf("T" to text)
        val r = FullTextSearch.search(1, "keyword") { chapters[it] }
        assertEquals(1, r.hits.size)
        assertTrue(r.hits[0].snippet.contains("keyword"))
    }

    @Test fun sortTiesAreDeterministic() {
        val ties = listOf(
            MediaEntry(item("z", "Same", 100), prog("z", 5, 10, 500)),
            MediaEntry(item("a", "same", 300), prog("a", 5, 10, 500)),
            MediaEntry(item("m", "SAME", 200), prog("m", 5, 10, 500))
        )
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties, MediaSortOrder.TITLE_ASC).map { it.item.key })
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties, MediaSortOrder.ADDED_DESC).map { it.item.key })
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties, MediaSortOrder.PROGRESS_PERCENT).map { it.item.key })
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties, MediaSortOrder.PROGRESS_RECENT).map { it.item.key })
        val dup = listOf(
            MediaEntry(item("2", "Dup", 100), null),
            MediaEntry(item("1", "Dup", 100), null)
        )
        assertEquals(listOf("v:1", "v:2"), MediaLibraryQuery.sort(dup, MediaSortOrder.ADDED_DESC).map { it.item.key })
        assertEquals(listOf("v:1", "v:2"), MediaLibraryQuery.sort(dup, MediaSortOrder.TITLE_ASC).map { it.item.key })
        assertEquals(listOf("v:a", "v:m", "v:z"), MediaLibraryQuery.sort(ties.reversed(), MediaSortOrder.TITLE_ASC).map { it.item.key })
    }

    @Test fun filterByTagNormalizesStoredTags() {
        val entries = listOf(
            MediaEntry(item("a", "A", 1, tags = listOf(" SciFi ")), null),
            MediaEntry(item("b", "B", 2, tags = listOf("other")), null)
        )
        assertEquals(listOf("v:a"), MediaLibraryQuery.filterByTag(entries, "scifi").map { it.item.key })
        assertEquals(listOf("v:a"), MediaLibraryQuery.filterByTag(entries, " SciFi ").map { it.item.key })
    }

    @Test fun vaultSearchTieBreakById() {
        fun file(id: String) = VaultNode(id, null, "same.txt", false, 1L, 0L, null)
        val hits = VaultSearch.search(listOf(file("z9"), file("a1")), "same")
        assertEquals(listOf("a1", "z9"), hits.map { it.node.id })
        assertTrue(VaultSearch.search(listOf(file("a1")), "  ").isEmpty())
        assertTrue(VaultSearch.matches("A.C.txt", "a.c"))
        assertFalse(VaultSearch.matches("abc.txt", "a.c"))
    }
}
