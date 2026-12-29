package me.zhanghai.android.files.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第195批：搜索查询归一纯逻辑（SearchKeywordGuard.normalizeQuery），与各搜索入口接线一致。 */
class BmeBatch195SearchTest {

    @Test fun halfWidthAndTrim() {
        // 手工核算：全角字母数字转半角、全角空格 U+3000 转半角空格后 trim、常规 trim 不变。
        assertEquals("abc123", SearchKeywordGuard.normalizeQuery("ａｂｃ１２３"))
        assertEquals("a b", SearchKeywordGuard.normalizeQuery("a\u3000b"))
        assertEquals("hi", SearchKeywordGuard.normalizeQuery("  hi  "))
        assertEquals("", SearchKeywordGuard.normalizeQuery(null))
        assertEquals("", SearchKeywordGuard.normalizeQuery("   "))
        assertTrue(SearchKeywordGuard.isBlankQuery("\u3000"))
    }

    @Test fun truncateTo255() {
        // 手工核算：常量 255；260 个 a 截为 255；恰 255 不截；全角 260 个 ａ 转半角后同为 255。
        assertEquals(255, SearchKeywordGuard.MAX_QUERY_CHARS)
        val long260 = "a".repeat(260)
        val truncated = SearchKeywordGuard.normalizeQuery(long260)
        assertEquals(255, truncated.length)
        assertEquals("a".repeat(255), truncated)
        val exact255 = "b".repeat(255)
        assertEquals(exact255, SearchKeywordGuard.normalizeQuery(exact255))
        val full260 = "\uFF41".repeat(260)
        val foldedTruncated = SearchKeywordGuard.normalizeQuery(full260)
        assertEquals(255, foldedTruncated.length)
        assertEquals("a".repeat(255), foldedTruncated)
    }
}
