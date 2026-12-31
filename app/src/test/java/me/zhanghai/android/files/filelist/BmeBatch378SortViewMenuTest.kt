package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch378SortViewMenuTest {
    @Test fun orderIndicators() {
        assertTrue(SortViewMenu378.isAscending378(FileSortOptions.Order.ASCENDING))
        assertFalse(SortViewMenu378.isAscending378(FileSortOptions.Order.DESCENDING))
        assertTrue(SortViewMenu378.orderChecked378(FileSortOptions.Order.ASCENDING))
        assertFalse(SortViewMenu378.orderChecked378(FileSortOptions.Order.DESCENDING))
        assertEquals("升序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.DESCENDING))
    }
    @Test fun viewIconNames() {
        assertEquals("view_list378", SortViewMenu378.viewIconName378(FileViewType.LIST))
        assertEquals("view_grid378", SortViewMenu378.viewIconName378(FileViewType.GRID))
    }
    @Test fun menuTitleEllipsizeRegression() {
        assertEquals("", SortViewMenu378.ellipsizeMenuTitle378(null))
        assertEquals("", SortViewMenu378.ellipsizeMenuTitle378(""))
        assertEquals("名称", SortViewMenu378.ellipsizeMenuTitle378(" 名称 "))
        assertEquals("abcdefghijklmnopqrstuvwx", SortViewMenu378.ellipsizeMenuTitle378("abcdefghijklmnopqrstuvwx"))
        assertEquals("abcdefghijklmnopqrstuvwxyz0…", SortViewMenu378.ellipsizeMenuTitle378("abcdefghijklmnopqrstuvwxyz0123"))
        assertEquals("列表（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, "列表"))
        assertEquals("名称（当前）", FileSortOptions.sortByMenuLabel(true, "名称"))
        assertEquals("大小", FileSortOptions.sortByMenuLabel(false, "大小"))
    }
}
