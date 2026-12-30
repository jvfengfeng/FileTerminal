package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.vault.VaultSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第283批：手工复算查询归一统一、计数钳制、路径去重，与新增纯逻辑逐字对账
class BmeBatch283SearchBoundaryTest {

    @Test fun normalizeKeywordUsesFullGuard() {
        // 手工核算：全角 ＡＢＣ（U+FF21..）转半角 ABC；全角空格归一后 trim 为空；超长按 255 字符截断
        assertEquals("ABC", VaultSearch.normalizeKeyword("\uFF21\uFF22\uFF23"))
        assertEquals("", VaultSearch.normalizeKeyword("\u3000\u3000"))
        assertEquals("ab", VaultSearch.normalizeKeyword("  ab  "))
        assertEquals(255, VaultSearch.normalizeKeyword("x".repeat(300)).length)
    }

    @Test fun clampShownBounds() {
        // 手工核算：shown 超 total 钳 total；负值归零；正常原样
        assertEquals(5, SearchFilter.clampShown(9, 5))
        assertEquals(0, SearchFilter.clampShown(-3, 5))
        assertEquals(3, SearchFilter.clampShown(3, 5))
        assertEquals(0, SearchFilter.clampShown(3, -1))
        assertEquals("符合 5 / 共 5 项", SearchFilter.countLine(9, 5, SearchFilter.Filter(kind = SearchFilter.Kind.FILE)))
        assertEquals("共 5 项", SearchFilter.countLine(9, 5, SearchFilter.Filter()))
    }

    @Test fun dedupPathsKeepsFirstOrder() {
        // 手工核算：重复同路径只留首次，空路径丢弃，顺序不变；大小写敏感视为不同路径
        assertEquals(listOf("/a", "/b", "/A"), SearchFilter.dedupPaths(listOf("/a", "/b", "/a", "", "/A", "/b")))
        assertTrue(SearchFilter.dedupPaths(emptyList()).isEmpty())
    }

    @Test fun matchCountLineClampsToMatches() {
        // 手工核算：未截断时计数行显示真实命中而非 shown 入参（shown 与真实不一致时以真实为准）；负 shown 截断分支钳 0；负 matchCount 归零
        assertEquals("找到 3 项", VaultSearch.matchCountLine(3, 9))
        assertEquals("找到 0 项", VaultSearch.matchCountLine(0, 0))
        assertEquals("找到多于 200 项，仅显示前 0 项；请缩小关键词范围", VaultSearch.matchCountLine(250, -1))
        assertEquals("找到 0 项", VaultSearch.matchCountLine(-2, 5))
        // 截断正常档不变（第234批口径）
        assertEquals("找到多于 200 项，仅显示前 200 项；请缩小关键词范围", VaultSearch.matchCountLine(201, 200))
    }
}
