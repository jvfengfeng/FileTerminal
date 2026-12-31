package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch347SortViewMenuTest {
    @Test fun viewTypeCurrentLabel() {
        assertEquals("列表（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, "列表"))
        assertEquals("列表", FileViewSortRestore.viewTypeMenuLabel347(false, "列表"))
        assertEquals("网格（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, "网格"))
        assertEquals("网格", FileViewSortRestore.viewTypeMenuLabel347(false, "网格"))
    }
    @Test fun viewTypeLabelEmptyBase() {
        assertEquals("（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, ""))
        assertEquals("", FileViewSortRestore.viewTypeMenuLabel347(false, ""))
    }
    @Test fun sortLabelsRegression() {
        assertEquals("名称（当前）", FileSortOptions.sortByMenuLabel(true, "名称"))
        assertEquals("升序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.DESCENDING))
        assertTrue(FileViewSortRestore.restoreViewType(99) == FileViewType.LIST)
        assertTrue(FileViewSortRestore.restoreViewType(0) == FileViewType.LIST)
        assertTrue(FileViewSortRestore.restoreViewType(1) == FileViewType.GRID)
    }
}
