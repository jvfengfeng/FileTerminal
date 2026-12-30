package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// 第306批：手工复算排序方向无溢出与全隐藏空状态文案口径
class BmeBatch306ListBoundaryTest {

    @Test fun applyOrderKeepsMinValueDescending() {
        assertEquals(Int.MAX_VALUE, LargeDirSortRules.applyOrder(Int.MIN_VALUE, true))
        assertEquals(Int.MIN_VALUE, LargeDirSortRules.applyOrder(Int.MIN_VALUE, false))
        assertEquals(5, LargeDirSortRules.applyOrder(5, false))
        assertEquals(-5, LargeDirSortRules.applyOrder(5, true))
        assertEquals(-3, LargeDirSortRules.applyOrder(-3, false))
        assertEquals(3, LargeDirSortRules.applyOrder(-3, true))
        assertEquals(0, LargeDirSortRules.applyOrder(0, true))
        assertEquals(Int.MAX_VALUE, LargeDirSortRules.applyOrder(Int.MAX_VALUE, false))
        assertEquals(-Int.MAX_VALUE, LargeDirSortRules.applyOrder(Int.MAX_VALUE, true))
    }

    @Test fun hiddenOnlyEmptyHintWording() {
        assertEquals("这里只有隐藏文件。打开工具栏菜单里的「显示隐藏文件」就能看到它们。", SearchFilter.hiddenOnlyEmptyHint())
        assertTrue(SearchFilter.hiddenOnlyEmptyHint().contains("隐藏文件"))
        assertTrue(SearchFilter.hiddenOnlyEmptyHint() != SearchFilter.emptyHint(false, false, ""))
        assertTrue(SearchFilter.hiddenOnlyEmptyHint() != SearchFilter.emptyHint(true, false, "x"))
        assertTrue(SearchFilter.hiddenOnlyEmptyHint() != SearchFilter.emptyHint(true, true, ""))
    }

    @Test fun visibleAndDisplayedCountsUnchanged() {
        assertEquals(0, FileListDisplayRules.visibleCount(3, 3, false))
        assertEquals(2, FileListDisplayRules.visibleCount(3, 1, false))
        assertEquals(3, FileListDisplayRules.visibleCount(3, 1, true))
        assertEquals(0, FileListDisplayRules.displayedCount(0, 0))
        assertEquals(2, FileListDisplayRules.displayedCount(2, 5))
    }
}
