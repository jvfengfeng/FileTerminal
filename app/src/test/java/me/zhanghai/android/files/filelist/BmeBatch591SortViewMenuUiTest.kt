
package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第591批：排序与视图选项界面 UI 复查纯逻辑（手工核算）。
// 新增：menuRowTitleWithState591——长行截断保状态后缀（当前/当前开启/已启用齐尾），总长封顶 28 字。
// 既有回归：512 整行 28 字尾截、378 方向、328/347 当前标记、424 三行状态文案、228 滚动恢复、118 序数恢复。
class BmeBatch591SortViewMenuUiTest {

    @Test fun menuRowTitleWithState591KeepsSuffix() {
        assertEquals("", SortViewMenu378.menuRowTitleWithState591(null))
        assertEquals("名称（当前）", SortViewMenu378.menuRowTitleWithState591("名称（当前）"))
        assertEquals("显示隐藏文件（当前开启）", SortViewMenu378.menuRowTitleWithState591("显示隐藏文件（当前开启）"))
        assertEquals("名称", SortViewMenu378.menuRowTitleWithState591("  名称  "))
        // 德语长行开启态：正文 27 字 + 后缀 6 字 = 33 字超限，旧 512 只剩正文加省略号；
        // 591 保后缀：预算 = 28 - 6 - 1 = 21，正文前 21 字为 Versteckte Dateien an，加省略号加后缀共 28 字
        val deOn = SortViewMenu378.menuRowTitleWithState591(SortViewMenu378.showHiddenFilesLabel512(true, "Versteckte Dateien anzeigen"))
        assertEquals(28, deOn.length)
        assertEquals("Versteckte Dateien an…（当前开启）", deOn)
        assertEquals("Versteckte Dateien anzeigen", SortViewMenu378.menuRowTitleWithState591(SortViewMenu378.showHiddenFilesLabel512(false, "Versteckte Dateien anzeigen")))
        assertEquals("Zuletzt geändert（当前）", SortViewMenu378.menuRowTitleWithState591(FileSortOptions.sortByMenuLabel(true, "Zuletzt geändert")))
        val plain = SortViewMenu378.menuRowTitleWithState591("abcdefghijklmnopqrstuvwxyz0123")
        assertEquals(28, plain.length)
        assertEquals("abcdefghijklmnopqrstuvwxyz0…", plain)
        // 长正文加（当前）后缀：正文 26 字加后缀 4 字 = 30 字，预算 = 28 - 4 - 1 = 23，前 23 字为 a..w
        val cur = SortViewMenu378.menuRowTitleWithState591("abcdefghijklmnopqrstuvwxyz（当前）")
        assertEquals(28, cur.length)
        assertEquals("abcdefghijklmnopqrstuvw…（当前）", cur)
    }

    @Test fun regression512_378_424() {
        assertEquals("abcdefghijklmnopqrstuvwxyz0…", SortViewMenu378.menuRowTitle512("abcdefghijklmnopqrstuvwxyz0123"))
        assertEquals(SortViewMenu378.menuRowTitle512("abcdefghijklmnopqrstuvwxyz0123"), SortViewMenu378.menuRowTitleWithState591("abcdefghijklmnopqrstuvwxyz0123"))
        assertEquals("名称（当前）", SortViewMenu378.menuRowTitle512("名称（当前）"))
        assertTrue(SortViewMenu378.orderChecked378(FileSortOptions.Order.ASCENDING))
        assertFalse(SortViewMenu378.orderChecked378(FileSortOptions.Order.DESCENDING))
        assertEquals("升序（当前）", SortViewMenu378.orderLabel424(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", SortViewMenu378.orderLabel424(FileSortOptions.Order.DESCENDING))
        assertEquals("文件夹优先（当前开启）", SortViewMenu378.directoriesFirstLabel424(true, "文件夹优先"))
        assertEquals("仅用于此文件夹", SortViewMenu378.pathSpecificLabel424(false, "仅用于此文件夹"))
        assertEquals("搜索筛选（已启用）", SortViewMenu378.filterActiveLabel424(true, "搜索筛选"))
    }

    @Test fun regression347_328_228_118() {
        assertEquals("列表（当前）", FileViewSortRestore.viewTypeMenuLabel347(true, "列表"))
        assertEquals("网格", FileViewSortRestore.viewTypeMenuLabel347(false, "网格"))
        assertEquals("名称（当前）", FileSortOptions.sortByMenuLabel(true, "名称"))
        assertEquals("大小", FileSortOptions.sortByMenuLabel(false, "大小"))
        assertTrue(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.GRID, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.GRID, FileViewType.GRID, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.GRID, false))
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(99))
        assertEquals(FileViewType.GRID, FileViewSortRestore.restoreViewType(1))
        assertEquals(FileSortOptions.By.NAME, FileViewSortRestore.restoreSortBy(null))
        assertEquals(FileSortOptions.Order.ASCENDING, FileViewSortRestore.restoreSortOrder(-1))
    }
}
