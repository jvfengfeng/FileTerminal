package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch464FileListActionBarUiTest {

    @Test fun pasteTitleContentDescription464() {
        assertEquals("待粘贴 0 项", FileListDisplayRules.pasteTitleContentDescription464(0))
        assertEquals("待粘贴 1 项", FileListDisplayRules.pasteTitleContentDescription464(1))
        assertEquals("待粘贴 12 项", FileListDisplayRules.pasteTitleContentDescription464(12))
        assertEquals("待粘贴 0 项", FileListDisplayRules.pasteTitleContentDescription464(-4))
    }

    @Test fun pickDirectoryTitleContentDescription464() {
        assertEquals("点击导航图标确认选择当前目录", FileListDisplayRules.pickDirectoryTitleContentDescription464(null))
        assertEquals("点击导航图标确认选择当前目录", FileListDisplayRules.pickDirectoryTitleContentDescription464(""))
        assertEquals("点击导航图标确认选择当前目录", FileListDisplayRules.pickDirectoryTitleContentDescription464("   "))
        assertEquals("当前目录 docs，点击导航图标确认选择", FileListDisplayRules.pickDirectoryTitleContentDescription464("docs"))
        assertEquals("当前目录 docs，点击导航图标确认选择", FileListDisplayRules.pickDirectoryTitleContentDescription464("  docs  "))
    }

    @Test fun selectAllEnabled464() {
        assertTrue(FileListDisplayRules.selectAllEnabled464(1, true))
        assertTrue(FileListDisplayRules.selectAllEnabled464(50, true))
        assertFalse(FileListDisplayRules.selectAllEnabled464(0, true))
        assertFalse(FileListDisplayRules.selectAllEnabled464(10, false))
        assertFalse(FileListDisplayRules.selectAllEnabled464(0, false))
        assertFalse(FileListDisplayRules.selectAllEnabled464(-3, true))
    }

    @Test fun existing389And348Regression464() {
        assertEquals("已选 3", FileListDisplayRules.selectTitleContentDescription389(3))
        assertEquals("已选 0", FileListDisplayRules.selectTitleContentDescription389(-1))
        assertTrue(FileListDisplayRules.isDangerousAction389(7, 7))
        assertFalse(FileListDisplayRules.isDangerousAction389(7, 9))
        assertEquals("short", FileListDisplayRules.pickDirectoryTitleName348("short"))
        assertEquals(24, FileListDisplayRules.pickDirectoryTitleName348("123456789012345678901234567890").length)
    }
}
