
package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第568批：文件列表底部操作栏与粘贴提示界面 UI 复查纯逻辑（手工核算）。
// 1) FileListDisplayRules.pasteTitleContentDescription568：底栏粘贴标题读屏动作分档（待复制/待移动/待提取）。
// 2) FileListDisplayRules.pasteActionContentDescription568：粘贴动作项只读禁用讲解（可用原样、只读尾缀原因）。
// 既有口径回归：464 底栏计数读屏与选目录读屏、348 选目录名钳制、389 已选读屏、533 已选读屏与全选行显隐、
// 231 只读门。可见标题三档判定（copy&&全归档=提取、copy=复制、否则移动）与 updateBottomToolbar 同判。
class BmeBatch568FileListBottomBarUiTest {

    @Test fun pasteTitle568() {
        // 三档与可见标题资源串同判：复制非归档、移动、复制全归档提取
        assertEquals("待复制 3 项", FileListDisplayRules.pasteTitleContentDescription568(true, false, 3))
        assertEquals("待复制 1 项", FileListDisplayRules.pasteTitleContentDescription568(true, false, 1))
        assertEquals("待移动 5 项", FileListDisplayRules.pasteTitleContentDescription568(false, false, 5))
        assertEquals("待提取 2 项", FileListDisplayRules.pasteTitleContentDescription568(true, true, 2))
        // 移动全归档仍走移动档（可见标题在非 copy 时恒为 file_list_paste_move_title_format，不看归档）
        assertEquals("待移动 2 项", FileListDisplayRules.pasteTitleContentDescription568(false, true, 2))
        // 零与负数钳零同 464
        assertEquals("待复制 0 项", FileListDisplayRules.pasteTitleContentDescription568(true, false, 0))
        assertEquals("待移动 0 项", FileListDisplayRules.pasteTitleContentDescription568(false, false, -7))
        assertEquals("待提取 0 项", FileListDisplayRules.pasteTitleContentDescription568(true, true, -1))
    }

    @Test fun pasteActionDesc568() {
        // 可用时动作名原样（粘贴/在此提取各自标题资源串）
        assertEquals("粘贴", FileListDisplayRules.pasteActionContentDescription568("粘贴", false, false))
        assertEquals("在此提取", FileListDisplayRules.pasteActionContentDescription568("在此提取", true, false))
        // 只读禁用时尾缀原因，动词随提取/粘贴切换（菜单项标题资源串不变）
        assertEquals("粘贴，目标为只读目录，不可粘贴", FileListDisplayRules.pasteActionContentDescription568("粘贴", false, true))
        assertEquals("在此提取，目标为只读目录，不可提取", FileListDisplayRules.pasteActionContentDescription568("在此提取", true, true))
        // 只读门本体同 231：仅 true 时阻塞，与提取旗无关（PastePrecheck 侧回归另见下）
        assertTrue(PastePrecheck.isPasteTargetReadOnlyBlocked(true))
        assertFalse(PastePrecheck.isPasteTargetReadOnlyBlocked(false))
    }

    @Test fun regression464_348_389_533() {
        // 464：既有计数读屏本体不变（568 为其三档超集的动作分档，不改 464 文件内旧口径）
        assertEquals("待粘贴 0 项", FileListDisplayRules.pasteTitleContentDescription464(0))
        assertEquals("待粘贴 12 项", FileListDisplayRules.pasteTitleContentDescription464(12))
        assertEquals("待粘贴 0 项", FileListDisplayRules.pasteTitleContentDescription464(-4))
        assertEquals("点击导航图标确认选择当前目录", FileListDisplayRules.pickDirectoryTitleContentDescription464(null))
        assertEquals("当前目录 docs，点击导航图标确认选择", FileListDisplayRules.pickDirectoryTitleContentDescription464("docs"))
        assertTrue(FileListDisplayRules.selectAllEnabled464(3, true))
        assertFalse(FileListDisplayRules.selectAllEnabled464(0, true))
        // 348/389 本体不变
        assertEquals("short", FileListDisplayRules.pickDirectoryTitleName348("short"))
        assertEquals(24, FileListDisplayRules.pickDirectoryTitleName348("123456789012345678901234567890").length)
        assertEquals("已选 3", FileListDisplayRules.selectTitleContentDescription389(3))
        assertEquals("已选 0", FileListDisplayRules.selectTitleContentDescription389(-1))
        // 533 本体不变（568 底栏行与 533 多选栏行互不替代）
        assertEquals("已选 4 项", FileListDisplayRules.selectTitleContentDescription533(4))
        assertEquals("已选 0 项", FileListDisplayRules.selectTitleContentDescription533(-2))
        assertFalse(FileListDisplayRules.selectAllRowVisible533(5, 5))
        assertTrue(FileListDisplayRules.selectAllRowVisible533(2, 5))
        assertTrue(FileListDisplayRules.selectAllRowVisible533(0, 0))
    }
}
