package me.zhanghai.android.files.library

import me.zhanghai.android.files.filelist.FileSortOptions
import me.zhanghai.android.files.filelist.FileViewSortRestore
import me.zhanghai.android.files.filelist.FileViewType
import org.junit.Assert.assertEquals
import org.junit.Test

class BmeBatch118SortRestoreTest {

    @Test fun restoreSortOrderLegalAndIllegal() {
        // 合法名直通、非法旧名/null/空/大小写不符回退默认 ADDED_DESC（不崩）
        assertEquals(MediaSortOrder.ADDED_DESC, MediaLibraryQuery.restoreSortOrder("ADDED_DESC"))
        assertEquals(MediaSortOrder.TITLE_ASC, MediaLibraryQuery.restoreSortOrder("TITLE_ASC"))
        assertEquals(MediaSortOrder.SIZE_DESC, MediaLibraryQuery.restoreSortOrder("SIZE_DESC"))
        assertEquals(MediaSortOrder.ADDED_DESC, MediaLibraryQuery.restoreSortOrder("OLD_REMOVED"))
        assertEquals(MediaSortOrder.ADDED_DESC, MediaLibraryQuery.restoreSortOrder(null))
        assertEquals(MediaSortOrder.ADDED_DESC, MediaLibraryQuery.restoreSortOrder(""))
        assertEquals(MediaSortOrder.ADDED_DESC, MediaLibraryQuery.restoreSortOrder("title_asc"))
    }

    @Test fun sortPrefKeyScopeTypeIsolation() {
        assertEquals("sort_local_novel", MediaLibraryQuery.sortPrefKey("local", "novel"))
        assertEquals("sort_vault_video", MediaLibraryQuery.sortPrefKey("vault", "video"))
        // 作用域/类型任一不同键不同（防串扰口径）
        assertEquals(true, MediaLibraryQuery.sortPrefKey("local", "novel") != MediaLibraryQuery.sortPrefKey("vault", "novel"))
        assertEquals(true, MediaLibraryQuery.sortPrefKey("local", "novel") != MediaLibraryQuery.sortPrefKey("local", "video"))
    }

    @Test fun restoreViewTypeOrdinal() {
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(0))
        assertEquals(FileViewType.GRID, FileViewSortRestore.restoreViewType(1))
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(2))
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(-1))
        assertEquals(FileViewType.LIST, FileViewSortRestore.restoreViewType(null))
    }

    @Test fun restoreSortOptionsOrdinal() {
        // By: NAME=0 TYPE=1 SIZE=2 LAST_MODIFIED=3；Order: ASCENDING=0 DESCENDING=1
        assertEquals(FileSortOptions.By.NAME, FileViewSortRestore.restoreSortBy(0))
        assertEquals(FileSortOptions.By.TYPE, FileViewSortRestore.restoreSortBy(1))
        assertEquals(FileSortOptions.By.SIZE, FileViewSortRestore.restoreSortBy(2))
        assertEquals(FileSortOptions.By.LAST_MODIFIED, FileViewSortRestore.restoreSortBy(3))
        assertEquals(FileSortOptions.By.NAME, FileViewSortRestore.restoreSortBy(4))
        assertEquals(FileSortOptions.By.NAME, FileViewSortRestore.restoreSortBy(null))
        assertEquals(FileSortOptions.Order.ASCENDING, FileViewSortRestore.restoreSortOrder(0))
        assertEquals(FileSortOptions.Order.DESCENDING, FileViewSortRestore.restoreSortOrder(1))
        assertEquals(FileSortOptions.Order.ASCENDING, FileViewSortRestore.restoreSortOrder(9))
        assertEquals(
            FileSortOptions(FileSortOptions.By.SIZE, FileSortOptions.Order.DESCENDING, true),
            FileViewSortRestore.restoreSortOptions(2, 1, true)
        )
        assertEquals(
            FileSortOptions(FileSortOptions.By.NAME, FileSortOptions.Order.ASCENDING, false),
            FileViewSortRestore.restoreSortOptions(null, null, false)
        )
    }
}
