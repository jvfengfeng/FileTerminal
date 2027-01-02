package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第512批：排序与视图切换菜单纯逻辑（手工核算）。
// 1) 菜单行整行截断：含状态后缀的整行统一走 378 二十八字尾截，短行与恰界原样、空回空串。
// 2) 显示隐藏文件行当前态：开启追加（当前开启）、关闭原样，与文件夹优先/路径专属同源。
// 既有口径回归：378 方向行文案/勾选/视图图标名、328 排序方式（当前）标记、347 视图（当前）标记、
// 424 文件夹优先/路径专属/筛选已启用文案、228 视图切换滚动恢复判定、118 序数恢复回默认。
class BmeBatch512SortViewMenuUiTest {

    @Test fun menuRowTitle512TruncatesWholeRow() {
        // 短行与恰界原样（378 既有 28 字口径）
        assertEquals("", SortViewMenu378.menuRowTitle512(null))
        assertEquals("", SortViewMenu378.menuRowTitle512(""))
        assertEquals("名称（当前）", SortViewMenu378.menuRowTitle512("名称（当前）"))
        assertEquals("abcdefghijklmnopqrstuvwx", SortViewMenu378.menuRowTitle512("abcdefghijklmnopqrstuvwx"))
        // 超界整行尾截加省略号：27 字正文加省略号共 28 字（手工复算）
        val long512 = SortViewMenu378.menuRowTitle512("abcdefghijklmnopqrstuvwxyz0123")
        assertEquals(28, long512.length)
        assertEquals("abcdefghijklmnopqrstuvwxyz0…", long512)
        // 德语长译文加当前后缀整行收口不超 28 字
        val de512 = SortViewMenu378.menuRowTitle512(FileSortOptions.sortByMenuLabel(true, "Zuletzt geändert"))
        assertEquals(28, de512.length)
        assertTrue(de512.endsWith("…"))
        // 首尾空白先裁再判界（与 378 同源）
        assertEquals("名称", SortViewMenu378.menuRowTitle512("  名称  "))
    }

    @Test fun showHiddenFilesLabel512() {
        assertEquals("显示隐藏文件（当前开启）", SortViewMenu378.showHiddenFilesLabel512(true, "显示隐藏文件"))
        assertEquals("显示隐藏文件", SortViewMenu378.showHiddenFilesLabel512(false, "显示隐藏文件"))
        assertEquals("Show hidden files（当前开启）", SortViewMenu378.showHiddenFilesLabel512(true, "Show hidden files"))
        assertEquals("", SortViewMenu378.showHiddenFilesLabel512(true, "   "))
        assertEquals("", SortViewMenu378.showHiddenFilesLabel512(false, ""))
        // 与文件夹优先同一（当前开启）后缀口径（424 同源委托）
        assertEquals(
            SortViewMenu378.directoriesFirstLabel424(true, "显示隐藏文件"),
            SortViewMenu378.showHiddenFilesLabel512(true, "显示隐藏文件")
        )
        assertEquals(
            SortViewMenu378.directoriesFirstLabel424(false, "显示隐藏文件"),
            SortViewMenu378.showHiddenFilesLabel512(false, "显示隐藏文件")
        )
        // 组合截断：开启长标签整行经 512 收口后 28 字封顶
        val combined512 = SortViewMenu378.menuRowTitle512(SortViewMenu378.showHiddenFilesLabel512(true, "Versteckte Dateien anzeigen"))
        assertEquals(28, combined512.length)
        assertTrue(combined512.endsWith("…"))
    }

    @Test fun regression378DirectionAndView() {
        assertTrue(SortViewMenu378.isAscending378(FileSortOptions.Order.ASCENDING))
        assertFalse(SortViewMenu378.isAscending378(FileSortOptions.Order.DESCENDING))
        assertTrue(SortViewMenu378.orderChecked378(FileSortOptions.Order.ASCENDING))
        assertFalse(SortViewMenu378.orderChecked378(FileSortOptions.Order.DESCENDING))
        assertEquals("view_list378", SortViewMenu378.viewIconName378(FileViewType.LIST))
        assertEquals("view_grid378", SortViewMenu378.viewIconName378(FileViewType.GRID))
        assertEquals("升序（当前）", SortViewMenu378.orderLabel424(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", SortViewMenu378.orderLabel424(FileSortOptions.Order.DESCENDING))
    }

    @Test fun regression328And347CurrentMarks() {
        assertEquals("名称（当前）", FileSortOptions.sortByMenuLabel(true, "名称"))
        assertEquals("名称", FileSortOptions.sortByMenuLabel(false, "名称"))
        assertEquals("列表（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, "列表"))
        assertEquals("网格", FileViewSortRestore.viewTypeMenuLabel347(false, "网格"))
        // 424 三行当前开启/已启用口径不变
        assertEquals("文件夹优先（当前开启）", SortViewMenu378.directoriesFirstLabel424(true, "文件夹优先"))
        assertEquals("仅用于此文件夹（当前开启）", SortViewMenu378.pathSpecificLabel424(true, "仅用于此文件夹"))
        assertEquals("搜索筛选（已启用）", SortViewMenu378.filterActiveLabel424(true, "搜索筛选"))
        assertEquals("搜索筛选", SortViewMenu378.filterActiveLabel424(false, "搜索筛选"))
    }

    @Test fun regression228And118Restore() {
        // 228：视图切换滚动恢复仅类型变化且有状态时恢复
        assertTrue(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.GRID, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.LIST, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.GRID, false))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(null, FileViewType.GRID, true))
        // 118：序数恢复越界/空回默认（LIST、NAME、ASCENDING）
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(null))
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(99))
        assertEquals(FileViewType.GRID, FileViewSortRestore.restoreViewType(1))
        assertEquals(FileSortOptions.By.NAME, FileViewSortRestore.restoreSortBy(-1))
        assertEquals(FileSortOptions.Order.ASCENDING, FileViewSortRestore.restoreSortOrder(null))
    }
}