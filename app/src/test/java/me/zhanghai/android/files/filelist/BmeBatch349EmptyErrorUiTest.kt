package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch349EmptyErrorUiTest {
    @Test fun emptyHintQueryShortUnchanged() {
        assertEquals(24, SearchFilter.MAX_EMPTY_HINT_QUERY_CHARS)
        assertEquals("", SearchFilter.emptyHintQuery349(null))
        assertEquals("", SearchFilter.emptyHintQuery349("  "))
        assertEquals("short", SearchFilter.emptyHintQuery349("  short  "))
        assertEquals("x".repeat(24), SearchFilter.emptyHintQuery349("x".repeat(24)))
    }
    @Test fun emptyHintQueryClampsLong() {
        // 第349批：超 24 字首 11 加省略号加尾 12 共 24 字，恰 25 字同口径
        val long = "very-long-search-query-that-never-ends"
        val clamped = SearchFilter.emptyHintQuery349(long)
        assertEquals(24, clamped.length)
        assertTrue(clamped.startsWith("very-long-s"))
        assertTrue(clamped.endsWith("t-never-ends"))
        assertEquals("x".repeat(11) + "…" + "x".repeat(12), SearchFilter.emptyHintQuery349("x".repeat(25)))
    }
    @Test fun emptyHintBranchesRegression() {
        assertEquals("这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。", SearchFilter.emptyHint(false, false, null))
        assertEquals("没有符合筛选条件的文件。调整筛选或清除筛选试试。", SearchFilter.emptyHint(true, true, ""))
        assertEquals("这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。", SearchFilter.hiddenOnlyEmptyHint())
        // 第349批：长搜索词的空提示整串钳制后搜索词段为 24 字
        val hint = SearchFilter.emptyHint(true, false, "x".repeat(40))
        assertTrue(hint.contains("x".repeat(11) + "…" + "x".repeat(12)))
    }
}
