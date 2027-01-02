
package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第594批：文件列表顶栏与溢出菜单界面 UI 复查纯逻辑（手工核算）。
// 1) searchFilterOverflowWhenExpanded594：展开态筛选钮回溢出，收起态保持 586 常驻。
// 2) searchFilterOverflowContentDescription594：展开态溢出读屏补筛选态，空基础回硬编码基础句。
// 既有回归：586 恒显与搜索框尾缀、591 保后缀截断、568 底栏、516 面包屑读屏。
class BmeBatch594FileListTopBarUiTest {

    @Test fun filterOverflow594() {
        assertTrue(FileListDisplayRules.searchFilterOverflowWhenExpanded594(true))
        assertFalse(FileListDisplayRules.searchFilterOverflowWhenExpanded594(false))
        // 收起态合成显隐与 586 恒显同判展开恒不可见、收起恒可见（与排序钮互斥分工）
        assertFalse(!FileListDisplayRules.searchFilterOverflowWhenExpanded594(true) && SearchFilter.shouldShowSearchFilterItem586(true))
        assertTrue(!FileListDisplayRules.searchFilterOverflowWhenExpanded594(false) && SearchFilter.shouldShowSearchFilterItem586(false))
    }

    @Test fun filterOverflowDesc594() {
        assertEquals("搜索筛选，筛选已启用", FileListDisplayRules.searchFilterOverflowContentDescription594(true, "搜索筛选"))
        assertEquals("搜索筛选", FileListDisplayRules.searchFilterOverflowContentDescription594(false, "搜索筛选"))
        assertEquals("搜索筛选", FileListDisplayRules.searchFilterOverflowContentDescription594(true, "  "))
        assertEquals("搜索筛选", FileListDisplayRules.searchFilterOverflowContentDescription594(false, null))
        assertEquals("搜索筛选，筛选已启用", FileListDisplayRules.searchFilterOverflowContentDescription594(true, "  搜索筛选  "))
    }

    @Test fun regression586_591_568_516() {
        // 586：恒显与搜索框尾缀本体不变（594 只在展开态与之与运算后回溢出，收起态不回退）
        assertTrue(SearchFilter.shouldShowSearchFilterItem586(true))
        assertTrue(SearchFilter.shouldShowSearchFilterItem586(false))
        assertEquals("搜索文件名", SearchFilter.searchFieldContentDescription586(false))
        assertEquals("搜索文件名，筛选已启用", SearchFilter.searchFieldContentDescription586(true))
        // 591：菜单行保后缀截断本体不变
        assertEquals("显示隐藏文件（当前开启）", SortViewMenu378.menuRowTitleWithState591("显示隐藏文件（当前开启）"))
        // 568：底栏粘贴标题与动作读屏本体不变
        assertEquals("待复制 3 项", FileListDisplayRules.pasteTitleContentDescription568(true, false, 3))
        assertEquals("粘贴", FileListDisplayRules.pasteActionContentDescription568("粘贴", false, false))
        // 516：面包屑读屏本体不变
        assertEquals("Download（当前位置）", FileListDisplayRules.breadcrumbContentDescription516("Download", true))
        assertEquals(-1, FileListDisplayRules.breadcrumbScrollTarget516(3, 0))
    }
}
