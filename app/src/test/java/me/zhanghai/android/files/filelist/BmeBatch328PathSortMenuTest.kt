package me.zhanghai.android.files.filelist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第328批 文件浏览器路径栏与排序菜单 UI 复查纯逻辑单测（手工复算）。 */
class BmeBatch328PathSortMenuTest {

    @Test fun sortByCurrentLabel() {
        // 选中行追加当前标记，未选中原样返回默认文案（调用方以资源串传入）
        assertEquals("名称（当前）", FileSortOptions.sortByMenuLabel(true, "名称"))
        assertEquals("名称", FileSortOptions.sortByMenuLabel(false, "名称"))
        assertEquals("最后修改（当前）", FileSortOptions.sortByMenuLabel(true, "最后修改"))
        assertEquals("大小", FileSortOptions.sortByMenuLabel(false, "大小"))
    }

    @Test fun sortByLabelEmptyBase() {
        // 空标题边界：选中时仅标记本身（调用方恒传非空资源串，此为纯逻辑兜底口径）
        assertEquals("（当前）", FileSortOptions.sortByMenuLabel(true, ""))
        assertEquals("", FileSortOptions.sortByMenuLabel(false, ""))
    }

    @Test fun sortOrderLabelRegression() {
        // 第254批方向行口径回归：升降序直报当前不回退
        assertEquals("升序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.ASCENDING))
        assertEquals("降序（当前）", FileSortOptions.sortOrderMenuLabel(FileSortOptions.Order.DESCENDING))
    }

    @Test fun emptySubtitleClearGate() {
        // 真空成功态：空状态显示且非搜索，副标题清空口径成立（与 showEmpty 同源）
        assertTrue(FileListDisplayRules.showEmpty(true, 0))
        assertTrue(FileListDisplayRules.showEmpty(true, -1))
        // 有项或加载失败态不误清（副标题保持计数或加载错误口径）
        assertTrue(!FileListDisplayRules.showEmpty(true, 1))
        assertTrue(!FileListDisplayRules.showEmpty(false, 0))
    }
}
