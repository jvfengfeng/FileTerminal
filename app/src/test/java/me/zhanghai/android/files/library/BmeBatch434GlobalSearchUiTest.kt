package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B434 global search dialog title count, section header and hit subline. Hand computed from implementation.
class BmeBatch434GlobalSearchUiTest {

    @Test fun titleCount434() {
        assertEquals("全局搜索 · 5 项", DialogText.globalSearchTitle434(5, false))
        assertEquals("全局搜索 · 0 项", DialogText.globalSearchTitle434(0, false))
        assertEquals("全局搜索 · 0 项", DialogText.globalSearchTitle434(-3, false))
        assertEquals("全局搜索", DialogText.globalSearchTitle434(0, true))
        assertEquals("全局搜索", DialogText.globalSearchTitle434(9, true))
        assertEquals(5, MediaLibraryQuery.globalSearchTitleCount(listOf(2, 0, 3)))
        assertEquals(0, MediaLibraryQuery.globalSearchTitleCount(emptyList()))
        assertEquals(4, MediaLibraryQuery.globalSearchTitleCount(listOf(-1, 4)))
    }

    @Test fun sectionHeader434() {
        assertEquals("小说", DialogText.globalSearchSectionHeader434("小说", 3))
        assertEquals("漫画", DialogText.globalSearchSectionHeader434(" 漫画 ", 0))
        assertFalse(DialogText.globalSearchSectionHeader434("小说", 3).contains("3"))
    }

    @Test fun hitSubline434() {
        assertEquals("分组：科幻 · 按标题命中 · /storage/emulated/0/Download", DialogText.globalSearchHitSubline434("科幻", "按标题命中", "三体", "f:/storage/emulated/0/Download/三体.txt", "/storage/emulated/0/Download"))
        assertEquals("未分组 · 按标签命中 · /a/b", DialogText.globalSearchHitSubline434(null, "按标签命中", "x", "f:/a/b/x.epub", "/a/b"))
        assertEquals("未分组 · 按分组命中", DialogText.globalSearchHitSubline434("  ", "按分组命中", "y", "v:abc123", "/vault/secret"))
        assertEquals("分组：历史 · 按标题命中", DialogText.globalSearchHitSubline434("历史", "按标题命中", "z", "v:node-9", ""))
        val blank434 = DialogText.globalSearchHitSubline434(null, "", "t", "f:/only.txt", "/")
        assertEquals("未分组 · /", blank434)
    }

    @Test fun pathParent434() {
        assertEquals("/storage/emulated/0/Download", DialogText.globalSearchPathParent434("/storage/emulated/0/Download/三体.txt"))
        assertEquals("/storage/emulated/0", DialogText.globalSearchPathParent434("/storage/emulated/0/Download/"))
        assertEquals("", DialogText.globalSearchPathParent434("三体.txt"))
        assertEquals("", DialogText.globalSearchPathParent434(""))
        assertEquals("", DialogText.globalSearchPathParent434(null))
        assertEquals("/", DialogText.globalSearchPathParent434("/only.txt"))
        assertEquals("/", DialogText.globalSearchPathParent434("/"))
    }

    @Test fun regression273143() {
        assertEquals("没有匹配「」的条目，可换个关键词或清除筛选试试。", DialogText.globalSearchEmptyLine(false, true, 5))
        assertEquals("输入关键词后开始搜索。", DialogText.globalSearchEmptyLine(true, false, 0))
        assertEquals("还没有可搜索的条目。先在媒体库添加内容后再试。", DialogText.globalSearchEmptyLine(false, true, 0))
        assertTrue(DialogText.globalSearchEmptyLine(false, true, 5).contains("没有匹配"))
    }
}
