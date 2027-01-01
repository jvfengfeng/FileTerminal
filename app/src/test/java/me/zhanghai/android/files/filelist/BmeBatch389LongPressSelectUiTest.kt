package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch389LongPressSelectUiTest {
    @Test fun selectTitleContentDescription389Cases() {
        assertEquals("已选 0", FileListDisplayRules.selectTitleContentDescription389(0))
        assertEquals(4, FileListDisplayRules.selectTitleContentDescription389(0).length)
        assertEquals("已选 3", FileListDisplayRules.selectTitleContentDescription389(3))
        assertEquals(4, FileListDisplayRules.selectTitleContentDescription389(3).length)
        assertEquals("已选 12", FileListDisplayRules.selectTitleContentDescription389(12))
        assertEquals(5, FileListDisplayRules.selectTitleContentDescription389(12).length)
        assertEquals(7, FileListDisplayRules.selectTitleContentDescription389(1234).length)
        assertEquals("已选 0", FileListDisplayRules.selectTitleContentDescription389(-5))
    }
    @Test fun dangerousAction389Cases() {
        assertTrue(FileListDisplayRules.isDangerousAction389(10, 10))
        assertFalse(FileListDisplayRules.isDangerousAction389(11, 10))
        assertFalse(FileListDisplayRules.isDangerousAction389(0, 10))
        assertEquals(5, FileListDisplayRules.visibleCount(8, 3, false))
        assertEquals(3, FileListDisplayRules.displayedCount(5, 3))
    }
    @Test fun selectionCountRegression389() {
        assertEquals(8, FileListDisplayRules.visibleCount(8, 3, true))
        assertEquals(0, FileListDisplayRules.visibleCount(-1, 0, true))
    }
}
