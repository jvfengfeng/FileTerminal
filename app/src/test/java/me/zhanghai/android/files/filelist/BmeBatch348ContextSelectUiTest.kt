package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch348ContextSelectUiTest {
    @Test fun pickDirectoryNameShortUnchanged() {
        assertEquals(24, FileListDisplayRules.MAX_PICK_DIRECTORY_NAME_CHARS)
        assertEquals("", FileListDisplayRules.pickDirectoryTitleName348(null))
        assertEquals("", FileListDisplayRules.pickDirectoryTitleName348("  "))
        assertEquals("short", FileListDisplayRules.pickDirectoryTitleName348("  short  "))
        assertEquals("x".repeat(24), FileListDisplayRules.pickDirectoryTitleName348("x".repeat(24)))
    }
    @Test fun pickDirectoryNameClampsLong() {
        // 第348批：超 24 字首 11 加省略号加尾 12 共 24 字，恰 25 字同口径
        val long = "very-long-directory-name-that-never-ends"
        val clamped = FileListDisplayRules.pickDirectoryTitleName348(long)
        assertEquals(24, clamped.length)
        assertTrue(clamped.startsWith("very-long-d"))
        assertTrue(clamped.endsWith("t-never-ends"))
        assertEquals("x".repeat(11) + "…" + "x".repeat(12), FileListDisplayRules.pickDirectoryTitleName348("x".repeat(25)))
    }
    @Test fun selectionCountRegression() {
        // 多选计数仅标题承载（工具栏副标题不另报）：可见与显示计数口径回归
        assertEquals(5, FileListDisplayRules.visibleCount(8, 3, false))
        assertEquals(8, FileListDisplayRules.visibleCount(8, 3, true))
        assertEquals(3, FileListDisplayRules.displayedCount(5, 3))
        assertEquals(5, FileListDisplayRules.displayedCount(5, 9))
    }
}
