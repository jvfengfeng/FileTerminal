package me.zhanghai.android.files.library

import me.zhanghai.android.files.vault.VaultNode
import me.zhanghai.android.files.vault.VaultSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第143批：媒体库全局搜索边界单测（断言手工复算）。
 *  MediaItem(key,type,title,addedAt,favorite=false,...) 具名构造；VaultNode(id,parentId,name,isDirectory,size,mtime,wrappedDek,tags=empty) 按 Batch101 file() 口径。
 *  纯逻辑无 Android/org.json 依赖，无需 Robolectric。 */
class BmeBatch143GlobalSearchBoundaryTest {

    private fun item(key: String, type: String, title: String, addedAt: Long = 0L, tags: List<String> = emptyList()) =
        MediaItem(key = key, type = type, title = title, addedAt = addedAt, tags = tags)

    @Test fun duplicateKeyAcrossTypesCountedOnce() {
        // 复算：同 key "f:/dup" 以小说+视频两种 type 出现且标题均含 alpha -> 去重后只入首次(小说段)、totalHits=1、段数=1；去重前会双段双计且搜索对话框 LazyColumn key 重复
        val items = listOf(
            item("f:/dup", MediaLibrary.TYPE_NOVEL, "Alpha One", 100),
            item("f:/dup", MediaLibrary.TYPE_VIDEO, "Alpha One", 200),
            item("f:/other", MediaLibrary.TYPE_VIDEO, "Alpha Two", 300)
        )
        val sections = LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "alpha")
        assertEquals(2, LibraryGlobalSearch.totalHits(sections))
        assertEquals(2, sections.size)
        assertEquals(MediaLibrary.TYPE_NOVEL, sections[0].type)
        assertEquals(listOf("f:/dup"), sections[0].hits.map { it.key })
        assertEquals(listOf("f:/other"), sections[1].hits.map { it.key })
        // 标题命中+多词 AND 仍只计一次：alpha one 两词都须命中同一条目
        val both = LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "alpha one")
        assertEquals(1, LibraryGlobalSearch.totalHits(both))
    }

    @Test fun vaultLockedPlaceholderTitleNeverMatchesByTitle() {
        // 复算：保险箱锁定占位标题恒为「保险箱文件」；搜「保险箱」时占位条目不凭标题命中 -> 0；真实标题含「保险箱」的解锁条目照常命中 1；
        // 占位条目靠分组名命中时 rank=GROUP 且 matchedText=分组名（非占位标题）
        val placeholder = item("v:n1", MediaLibrary.TYPE_NOVEL, LibraryGlobalSearch.VAULT_LOCKED_PLACEHOLDER_TITLE, 10)
        val realTitle = item("v:n2", MediaLibrary.TYPE_NOVEL, "保险箱奇闻", 20)
        val byPlaceholderWord = LibraryGlobalSearch.search(listOf(placeholder, realTitle), emptyMap(), MediaLibrary.SCOPE_VAULT, "保险箱")
        assertEquals(1, LibraryGlobalSearch.totalHits(byPlaceholderWord))
        assertEquals("v:n2", byPlaceholderWord[0].hits[0].key)
        assertEquals(LibraryGlobalSearch.Rank.TITLE, byPlaceholderWord[0].hits[0].rank)
        val byGroup = LibraryGlobalSearch.search(listOf(placeholder), mapOf("v:n1" to listOf("科幻区")), MediaLibrary.SCOPE_VAULT, "科幻")
        assertEquals(1, LibraryGlobalSearch.totalHits(byGroup))
        assertEquals(LibraryGlobalSearch.Rank.GROUP, byGroup[0].hits[0].rank)
        assertEquals("科幻区", byGroup[0].hits[0].matchedText)
        // 本地作用域搜「保险箱」只命中本地标题真含该词者，占位口径不误伤本地同名标题
        val localSameName = item("f:/live", MediaLibrary.TYPE_NOVEL, "保险箱文件", 30)
        val localHit = LibraryGlobalSearch.search(listOf(localSameName), emptyMap(), MediaLibrary.SCOPE_LOCAL, "保险箱")
        assertEquals(1, LibraryGlobalSearch.totalHits(localHit))
        assertEquals(LibraryGlobalSearch.Rank.TITLE, localHit[0].hits[0].rank)
    }

    @Test fun emptyAndRegexSpecialQueriesAreLiteral() {
        // 复算：空/纯空格/null -> 0 段（不展示全量）；正则特殊字符按字面包含："a.c" 只命中字面 a.c 不命中 abc；"*" 字面命中；"[a]" 字面命中
        val items = listOf(
            item("f:/a", MediaLibrary.TYPE_NOVEL, "a.c file", 1),
            item("f:/b", MediaLibrary.TYPE_NOVEL, "abc file", 2),
            item("f:/c", MediaLibrary.TYPE_NOVEL, "star * end", 3),
            item("f:/d", MediaLibrary.TYPE_NOVEL, "bracket [a] test", 4)
        )
        assertTrue(LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "").isEmpty())
        assertTrue(LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "   ").isEmpty())
        assertTrue(LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, null).isEmpty())
        assertEquals(listOf("f:/a"), LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "a.c")[0].hits.map { it.key })
        assertEquals(listOf("f:/c"), LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "*")[0].hits.map { it.key })
        assertEquals(listOf("f:/d"), LibraryGlobalSearch.search(items, emptyMap(), MediaLibrary.SCOPE_LOCAL, "[a]")[0].hits.map { it.key })
    }

    @Test fun vaultSearchTruncationHint() {
        // 复算：MAX_RESULTS=200；恰 200 命中不截断(空 hint)、201 截断(hint 非空且含 200)、0 不截断；countMatches 与 search 同口径返回真实命中
        fun node(id: String) = VaultNode(id, null, "same-$id.txt", false, 1L, 0L, null)
        val nodes200 = (1..200).map { node("n" + it) }
        val nodes201 = (1..201).map { node("n" + it) }
        assertEquals(200, VaultSearch.countMatches(nodes200, "same"))
        assertEquals(201, VaultSearch.countMatches(nodes201, "same"))
        assertEquals(0, VaultSearch.countMatches(nodes201, "   "))
        assertEquals(200, VaultSearch.search(nodes201, "same").size)
        assertFalse(VaultSearch.isTruncated(200))
        assertTrue(VaultSearch.isTruncated(201))
        assertFalse(VaultSearch.isTruncated(0))
        assertEquals("", VaultSearch.truncatedHint(200))
        assertTrue(VaultSearch.truncatedHint(201).contains("200"))
    }
}
