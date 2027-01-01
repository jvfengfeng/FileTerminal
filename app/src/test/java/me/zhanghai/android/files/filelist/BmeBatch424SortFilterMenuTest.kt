package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B424 toggle and filter active menu labels. Hand computed.
class BmeBatch424SortFilterMenuTest {

    @Test fun directoriesFirstAndPathSpecific() {
        assertEquals("文件夹优先（当前开启）", SortViewMenu378.directoriesFirstLabel424(true, "文件夹优先"))
        assertEquals("文件夹优先", SortViewMenu378.directoriesFirstLabel424(false, "文件夹优先"))
        assertEquals("仅用于此文件夹（当前开启）", SortViewMenu378.pathSpecificLabel424(true, "仅用于此文件夹"))
        assertEquals("仅用于此文件夹", SortViewMenu378.pathSpecificLabel424(false, "仅用于此文件夹"))
        assertEquals("", SortViewMenu378.directoriesFirstLabel424(true, "  "))
        assertEquals("Folders first（当前开启）", SortViewMenu378.directoriesFirstLabel424(true, "Folders first"))
    }

    @Test fun filterActiveLabelAndGate() {
        assertEquals("搜索筛选（已启用）", SortViewMenu378.filterActiveLabel424(true, "搜索筛选"))
        assertEquals("搜索筛选", SortViewMenu378.filterActiveLabel424(false, "搜索筛选"))
        assertTrue(SortViewMenu378.filterActive424(SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        assertFalse(SortViewMenu378.filterActive424(SearchFilter.Filter()))
        assertTrue(SortViewMenu378.filterActive424(SearchFilter.Filter(minBytes = 10L)))
        assertFalse(SortViewMenu378.filterActive424(SearchFilter.Filter(kind = SearchFilter.Kind.ALL)))
    }

    @Test fun orderAndEllipsisRegression() {
        assertEquals("升序（当前）", SortViewMenu378.orderLabel424(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", SortViewMenu378.orderLabel424(FileSortOptions.Order.DESCENDING))
        assertEquals("文件夹优先（当前开启）", SortViewMenu378.ellipsizeMenuTitle378("文件夹优先（当前开启）"))
        assertEquals("列表（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, "列表"))
        assertEquals("大小（当前）", FileSortOptions.sortByMenuLabel(true, "大小"))
    }

    @Test fun filterSummaryRegression239() {
        assertEquals("符合 2 / 共 5 项", SearchFilter.countLine(2, 5, SearchFilter.Filter(kind = SearchFilter.Kind.IMAGE)))
        assertEquals("共 0 项", SearchFilter.countLine(0, 0, SearchFilter.Filter()))
    }
}
