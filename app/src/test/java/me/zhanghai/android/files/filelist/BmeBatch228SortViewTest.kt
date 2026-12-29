package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch228SortViewTest {

    @Test fun typeKeyEmptySinksLast() {
        val emptyKey = FileSortOptions.typeSortKey("")
        assertEquals("\uFFFF", emptyKey)
        assertEquals("jpg", FileSortOptions.typeSortKey("jpg"))
        assertEquals("TXT", FileSortOptions.typeSortKey("TXT"))
        assertTrue(emptyKey > "zzz")
        assertTrue(FileSortOptions.typeSortKey("aac") < emptyKey)
    }

    @Test fun restoreScrollOnlyOnRealSwitchWithState() {
        assertTrue(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.GRID, true))
        assertTrue(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.GRID, FileViewType.LIST, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.LIST, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.GRID, FileViewType.GRID, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(null, FileViewType.GRID, true))
        assertFalse(FileSortOptions.shouldRestoreScrollAfterViewTypeChange(FileViewType.LIST, FileViewType.GRID, false))
    }

    @Test fun restoreDefaultsUnchanged() {
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(null))
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(99))
        assertEquals(FileSortOptions.By.NAME, FileViewSortRestore.restoreSortBy(-1))
        assertEquals(FileSortOptions.Order.ASCENDING, FileViewSortRestore.restoreSortOrder(null))
    }
}
