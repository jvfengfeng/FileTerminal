package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第533批：文件列表多选操作栏 UI 复查纯逻辑（手工核算）。
// 1) selectAllRowVisible533：普通多选全选行已全选隐行、未全选/零条目显行（与464全选钮同判分工）。
// 2) selectTitleContentDescription533：已选读屏补项数语义（与464底栏粘贴读屏同分工）。
// 既有口径回归：389已选裸数、464底栏粘贴读屏/全选钮启用、523空态重算门。
class BmeBatch533FileListSelectBarUiTest {

    @Test fun selectAllRowVisible() {
        // 未全选恒显行；已全选（选中≥总数且总数>0）隐行
        assertTrue(FileListDisplayRules.selectAllRowVisible533(1, 10))
        assertTrue(FileListDisplayRules.selectAllRowVisible533(9, 10))
        assertFalse(FileListDisplayRules.selectAllRowVisible533(10, 10))
        assertFalse(FileListDisplayRules.selectAllRowVisible533(11, 10))
        // 零/负总数显行（无可选时不隐，与464空列表禁用态互补由菜单项禁用呈现）
        assertTrue(FileListDisplayRules.selectAllRowVisible533(0, 0))
        assertTrue(FileListDisplayRules.selectAllRowVisible533(0, -3))
        assertTrue(FileListDisplayRules.selectAllRowVisible533(1, 1) == false)
    }

    @Test fun selectTitleContentDescription533Cases() {
        // 手工核算：已选 + 数字 + 项，负钳零
        assertEquals("已选 0 项", FileListDisplayRules.selectTitleContentDescription533(0))
        assertEquals("已选 1 项", FileListDisplayRules.selectTitleContentDescription533(1))
        assertEquals("已选 12 项", FileListDisplayRules.selectTitleContentDescription533(12))
        assertEquals("已选 0 项", FileListDisplayRules.selectTitleContentDescription533(-5))
    }

    @Test fun regression389_464_523() {
        // 389 已选裸数逐字不变（旧函数保留供回归断言）
        assertEquals("已选 3", FileListDisplayRules.selectTitleContentDescription389(3))
        assertEquals("已选 0", FileListDisplayRules.selectTitleContentDescription389(-1))
        assertTrue(FileListDisplayRules.isDangerousAction389(9, 9))
        // 464 底栏粘贴读屏与全选钮启用逐值不变
        assertEquals("待粘贴 2 项", FileListDisplayRules.pasteTitleContentDescription464(2))
        assertEquals("待粘贴 0 项", FileListDisplayRules.pasteTitleContentDescription464(-4))
        assertTrue(FileListDisplayRules.selectAllEnabled464(5, true))
        assertFalse(FileListDisplayRules.selectAllEnabled464(0, true))
        assertFalse(FileListDisplayRules.selectAllEnabled464(5, false))
        // 523 空态重算门逐值不变
        assertTrue(FileListDisplayRules.emptyStateNeedsRefresh523(true))
        assertFalse(FileListDisplayRules.emptyStateNeedsRefresh523(false))
    }
}
