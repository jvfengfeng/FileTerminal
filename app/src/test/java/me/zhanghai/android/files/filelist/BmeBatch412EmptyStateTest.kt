package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch412EmptyStateTest {
    @Test fun shouldShowErrorRetry412() {
        assertTrue(SearchFilter.shouldShowErrorRetry412(true, false))
        assertFalse(SearchFilter.shouldShowErrorRetry412(true, true))
        assertFalse(SearchFilter.shouldShowErrorRetry412(false, false))
        assertFalse(SearchFilter.shouldShowErrorRetry412(false, true))
    }
    @Test fun shouldShowFailureSubtitle412() {
        assertFalse(SearchFilter.shouldShowFailureSubtitle412(true, false))
        assertFalse(SearchFilter.shouldShowFailureSubtitle412(true, true))
        assertFalse(SearchFilter.shouldShowFailureSubtitle412(false, false))
    }
    @Test fun emptyHintStatesRegression117() {
        assertEquals("没有找到「月报」。换个关键词，或清除搜索查看全部文件。", SearchFilter.emptyHint(true, false, "月报"))
        assertEquals("没有符合筛选条件的文件。调整筛选或清除筛选试试。", SearchFilter.emptyHint(true, true, ""))
        assertEquals("这里还没有文件。点工具栏新建文件/文件夹，或把文件移到这里。", SearchFilter.emptyHint(false, false, ""))
        assertEquals("这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。", SearchFilter.hiddenOnlyEmptyHint())
    }
    @Test fun emptyHintQuery349Regression() {
        assertEquals("短词", SearchFilter.emptyHintQuery349(" 短词 "))
        val long25 = "abcdefghijklmnopqrstuvwxy"
        assertEquals(25, long25.length)
        val clipped = SearchFilter.emptyHintQuery349(long25)
        assertEquals(24, clipped.length)
        assertTrue(clipped.startsWith("abcdefghijk"))
        assertTrue(clipped.endsWith("vwxy"))
    }
}
