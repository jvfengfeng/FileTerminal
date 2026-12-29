package me.zhanghai.android.files.library

import me.zhanghai.android.files.filelist.FileSortOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BmeBatch254SortFilterDedupTest {

    @Test fun mediaSortMenuDropsCurrentMarkAndKeepsRestore() {
        assertFalse(MediaLibraryQuery.sortMenuShowsCurrentMark())
        assertEquals(MediaSortOrder.ADDED_DESC, MediaLibraryQuery.restoreSortOrder(null))
        assertEquals(MediaSortOrder.TITLE_ASC, MediaLibraryQuery.restoreSortOrder("TITLE_ASC"))
        assertEquals(MediaSortOrder.SIZE_DESC, MediaLibraryQuery.restoreSortOrder("SIZE_DESC"))
        assertEquals("sort_local_novel", MediaLibraryQuery.sortPrefKey("local", "novel"))
    }

    @Test fun clearTagsButtonShowsActionOnly() {
        assertEquals("清空", MediaLibraryQuery.clearTagsButtonText(0))
        assertEquals("清空", MediaLibraryQuery.clearTagsButtonText(1))
        assertEquals("清空", MediaLibraryQuery.clearTagsButtonText(3))
    }

    @Test fun fileSortOrderLabelNamesCurrentDirection() {
        assertEquals("升序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.DESCENDING))
    }
}
