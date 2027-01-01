package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch403SearchUiTest {
    @Test fun displayKeywordTruncation() {
        assertEquals("", VaultSearch.displayKeyword403(null))
        assertEquals("", VaultSearch.displayKeyword403("   "))
        assertEquals("月报", VaultSearch.displayKeyword403(" 月报 "))
        // 恰 24 字原样（a..x 共24字）
        assertEquals("abcdefghijklmnopqrstuvwx", VaultSearch.displayKeyword403("abcdefghijklmnopqrstuvwx"))
        // 25 字：首11尾12加省略号共24字（a..k 计11、省略号、n..y 计12）
        assertEquals("abcdefghijk…nopqrstuvwxy", VaultSearch.displayKeyword403("abcdefghijklmnopqrstuvwxy"))
        assertEquals(24, VaultSearch.displayKeyword403("abcdefghijklmnopqrstuvwxy").length)
    }
    @Test fun guideTextAndHintRegression() {
        assertEquals("在保险箱全部文件夹中按文件名搜索", VaultSearch.searchEmptyGuideText403(""))
        assertEquals("在保险箱全部文件夹中按文件名搜索", VaultSearch.searchEmptyGuideText403(null))
        assertEquals("没有找到匹配「月报」的文件。换个关键词，或返回浏览查看全部文件。", VaultSearch.searchEmptyGuideText403(" 月报 "))
        // 第117批回归：旧 searchEmptyHint 短词与空词逐字不变
        assertEquals("输入关键词，在保险箱全部文件夹中按文件名搜索", VaultSearch.searchEmptyHint(""))
        assertEquals("没有找到匹配「月报」的文件。换个关键词，或返回浏览查看全部文件。", VaultSearch.searchEmptyHint(" 月报 "))
        // 长词无命中走截断段（首尾保留）
        assertTrue(VaultSearch.searchEmptyHint("abcdefghijklmnopqrstuvwxy").contains("abcdefghijk…nopqrstuvwxy"))
    }
    @Test fun clearAndGuardRegression() {
        assertEquals("", SearchKeywordGuard.cleared())
        assertTrue(SearchKeywordGuard.isBlankQuery("   "))
        assertFalse(SearchKeywordGuard.isBlankQuery("月报"))
        assertEquals("月报", SearchKeywordGuard.normalizeQuery(" 月报 "))
    }
}
