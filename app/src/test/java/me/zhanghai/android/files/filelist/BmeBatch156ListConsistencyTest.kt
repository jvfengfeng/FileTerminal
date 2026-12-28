package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch156ListConsistencyTest {

    @Test fun visibleCountHonoursHiddenSwitch() {
        // 开关开：原量（含隐藏）
        assertEquals(5, FileListDisplayRules.visibleCount(5, 2, true))
        // 关：减隐藏
        assertEquals(3, FileListDisplayRules.visibleCount(5, 2, false))
        // 全隐藏关时为 0
        assertEquals(0, FileListDisplayRules.visibleCount(3, 3, false))
        // 无隐藏项不变
        assertEquals(4, FileListDisplayRules.visibleCount(4, 0, false))
        // 负总数钳 0；隐藏数超总数钳总数
        assertEquals(0, FileListDisplayRules.visibleCount(-1, 0, false))
        assertEquals(0, FileListDisplayRules.visibleCount(2, 9, false))
        assertEquals(0, FileListDisplayRules.visibleCount(0, 0, true))
    }

    @Test fun displayedCountClampsToVisible() {
        assertEquals(3, FileListDisplayRules.displayedCount(3, 3))
        assertEquals(3, FileListDisplayRules.displayedCount(3, 9))
        assertEquals(0, FileListDisplayRules.displayedCount(3, -2))
        assertEquals(0, FileListDisplayRules.displayedCount(0, 0))
        assertEquals(2, FileListDisplayRules.displayedCount(5, 2))
    }

    @Test fun showEmptyOnlyOnSuccessWithNothingShown() {
        assertTrue(FileListDisplayRules.showEmpty(true, 0))
        assertTrue(FileListDisplayRules.showEmpty(true, -1))
        assertFalse(FileListDisplayRules.showEmpty(true, 1))
        assertFalse(FileListDisplayRules.showEmpty(false, 0))
    }
}
