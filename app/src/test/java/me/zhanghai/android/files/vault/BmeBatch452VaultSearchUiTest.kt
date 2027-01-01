package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch452VaultSearchUiTest {
    @Test fun fieldLabelAndGuide() {
        assertEquals("搜索文件名或标签", VaultSearch.searchFieldLabel452())
        assertEquals("在保险箱全部文件夹中搜索", VaultSearch.searchEmptyGuide452(null))
        assertEquals("在保险箱全部文件夹中搜索", VaultSearch.searchEmptyGuide452("  "))
        assertEquals("没有找到匹配「月报」的文件。换个关键词，或返回浏览查看全部文件。", VaultSearch.searchEmptyGuide452(" 月报 "))
        assertEquals(24, VaultSearch.searchEmptyGuide452("abcdefghijklmnopqrstuvwxy").length - "没有找到匹配「」的文件。换个关键词，或返回浏览查看全部文件。".length)
    }
    @Test fun hitSecondaryLine() {
        assertEquals("保险箱根目录", VaultSearch.hitSecondaryLine452(null, null))
        assertEquals("保险箱根目录", VaultSearch.hitSecondaryLine452("  ", "  "))
        assertEquals("文件夹A", VaultSearch.hitSecondaryLine452("文件夹A", null))
        assertEquals("文件夹A · #科幻", VaultSearch.hitSecondaryLine452("文件夹A", "#科幻"))
        val out452 = VaultSearch.hitSecondaryLine452("aaaaaaaaaa/bbbbbbbbbb/cccccccccc", null)
        assertEquals(28, out452.length)
        assertEquals("…aaaaa/bbbbbbbbbb/cccccccccc", out452)
    }
    @Test fun hitTagsAndRegressions() {
        assertEquals("", VaultSearch.hitTagsText452(null))
        assertEquals("#a #b", VaultSearch.hitTagsText452(listOf("a", "b")))
        assertEquals("#a #b #c …共4个", VaultSearch.hitTagsText452(listOf("a", "b", "c", "d")))
        assertEquals("在保险箱全部文件夹中按文件名搜索", VaultSearch.searchEmptyGuideText403(" "))
        assertTrue(VaultSearch.isTruncated(201))
        assertEquals("找到 3 项", VaultSearch.matchCountLine(3, 3))
    }
}

