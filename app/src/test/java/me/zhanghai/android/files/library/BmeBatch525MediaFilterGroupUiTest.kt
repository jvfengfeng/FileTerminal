package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第525批：媒体库筛选与分组弹窗UI纯逻辑（手工核算）。
// 1) importCanSave525：AddToLibrary/AddToGroup 确认钮同源门——至少一项有效勾选才可保存（零勾选恒禁用）。
// 2) tagChipContentDescription525/groupFilterContentDescription525：筛选截断行读屏回完整原名。
// 既有口径回归：254 清空钮恒清空与排序菜单恒不拼勾、334 已选计数行、375 搜索清除与芯片/组名截断、\n// 408 组行已选与共 N 项及新建错误、410/458 扫描进度与选中计数、451 统计行与分组筛选提示。
class BmeBatch525MediaFilterGroupUiTest {

    @Test fun importCanSave525Gate() {
        // 零/负勾选恒假（无动作禁用，避免整组静默清空与未加入假报）
        assertFalse(DialogText.importCanSave525(0, 5))
        assertFalse(DialogText.importCanSave525(-1, 5))
        assertFalse(DialogText.importCanSave525(0, 0))
        // 无可勾选项恒假
        assertFalse(DialogText.importCanSave525(1, 0))
        assertFalse(DialogText.importCanSave525(1, -2))
        // 超出可勾选数（界面不应出现）恒假，与 importSelectedLine458 钳制口径同源
        assertFalse(DialogText.importCanSave525(6, 5))
        // 有效勾选真：含仅已在库/组项亦为真（保留登记语义不变）
        assertTrue(DialogText.importCanSave525(1, 5))
        assertTrue(DialogText.importCanSave525(5, 5))
        assertTrue(DialogText.importCanSave525(3, 3))
    }

    @Test fun chipAndGroupFilterA11y525() {
        // 短标签：读屏与视觉名同源（trim 后原名加计数）
        assertEquals("科幻，3 项", LibrarySearchBarUi.tagChipContentDescription525("科幻", 3))
        assertEquals("科幻，3 项", LibrarySearchBarUi.tagChipContentDescription525("  科幻  ", 3))
        // 长标签：视觉 12 字截断、读屏回完整原名（同前缀异尾可分）
        val longTag = "abcdefghijklmnop" // 16 字
        assertEquals("abcdefghijklmnop，12 项", LibrarySearchBarUi.tagChipContentDescription525(longTag, 12))
        assertEquals("# abcdefghijk… · 12", LibrarySearchBarUi.tagChipLabel375(longTag, 12))
        // 负计数钳零与视觉同源；空名回空串不拼空引号
        assertEquals("科幻，0 项", LibrarySearchBarUi.tagChipContentDescription525("科幻", -2))
        assertEquals("", LibrarySearchBarUi.tagChipContentDescription525(null, 5))
        assertEquals("", LibrarySearchBarUi.tagChipContentDescription525("   ", 5))
        // 分组筛选行：短名原样拼前缀，长名读屏回完整原名而视觉 24 字截断
        assertEquals("分组筛选：我的分组", LibrarySearchBarUi.groupFilterContentDescription525("我的分组"))
        assertEquals("分组筛选：我的分组", LibrarySearchBarUi.groupFilterContentDescription525("  我的分组  "))
        val longGroup = "abcdefghijklmnopqrstuvwxyz" // 26 字
        assertEquals("分组筛选：abcdefghijklmnopqrstuvwxyz", LibrarySearchBarUi.groupFilterContentDescription525(longGroup))
        assertEquals("abcdefghijklmnopqrstuvw…", LibrarySearchBarUi.groupFilterName375(longGroup))
        assertEquals("", LibrarySearchBarUi.groupFilterContentDescription525(null))
        assertEquals("", LibrarySearchBarUi.groupFilterContentDescription525("   "))
    }

    @Test fun regression254_334_375_408_410_451_458() {
        // 254：清空钮恒清空、排序菜单恒不拼勾
        assertEquals("清空", MediaLibraryQuery.clearTagsButtonText(0))
        assertEquals("清空", MediaLibraryQuery.clearTagsButtonText(3))
        assertFalse(MediaLibraryQuery.sortMenuShowsCurrentMark())
        // 334：已选计数行与标题长名（trim 转发）
        assertEquals("已选 0 项", DialogText.selectedCountLine334("已选", -2, 10))
        assertEquals("已选 5 项", DialogText.selectedCountLine334(" 已选 ", 5, 0))
        // 375：搜索清除显隐与芯片/组名截断逐字不变
        assertFalse(LibrarySearchBarUi.shouldShowSearchClear375(null))
        assertFalse(LibrarySearchBarUi.shouldShowSearchClear375(""))
        assertTrue(LibrarySearchBarUi.shouldShowSearchClear375("标题"))
        assertEquals("# 科幻 · 3", LibrarySearchBarUi.tagChipLabel375("科幻", 3))
        assertEquals("我的分组", LibrarySearchBarUi.groupFilterName375("我的分组"))
        // 408：新建错误分词与组行已选/计数
        assertEquals("分组名不能为空", DialogText.newGroupNameError408("", listOf("科幻")))
        assertEquals("已存在同名分组", DialogText.newGroupNameError408("科幻", listOf("科幻")))
        assertEquals("已选", DialogText.groupRowState408(true))
        assertEquals("", DialogText.groupRowState408(false))
        assertEquals("共 12 项", DialogText.groupRowCount408(12))
        assertEquals("共 0 项", DialogText.groupRowCount408(-3))
        // 410/458：扫描进度与已选计数、取消行
        assertEquals("已取消，显示部分结果", DialogText.scanCancelledLine410(true))
        assertEquals("", DialogText.scanCancelledLine410(false))
        assertEquals("已选 2 / 5 项", DialogText.importSelectedLine458(2, 5))
        assertEquals("", DialogText.importSelectedLine458(2, 0))
        assertEquals("未加入任何项", DialogText.importResultLine458(0, 0))
        assertEquals("新建 3 项，跳过已存在 2 项", DialogText.importResultLine458(3, 2))
        // 451：统计行与分组筛选提示、失效口径不变
        assertEquals("共 5 项 · 进行中 2 · 已读完 1", LibrarySearchBarUi.toolbarStatsText451(5, 2, 1, 0, 0, 0L, "…", false))
        assertEquals("仅未分组区按此分组筛选；分组区拼贴保持原样", LibrarySearchBarUi.groupFilterHint451(true))
        assertTrue(LibrarySearchBarUi.groupFilterClearsWhenMissing451("g1", false))
        assertFalse(LibrarySearchBarUi.groupFilterClearsWhenMissing451("g1", true))
    }
}
