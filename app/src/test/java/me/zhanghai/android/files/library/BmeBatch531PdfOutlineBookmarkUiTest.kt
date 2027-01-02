package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.OutlineEntry
import me.zhanghai.android.files.ui.reader.PdfOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第531批：PDF 阅读器大纲与书签列表 UI 复查纯逻辑（手工核算）。
// 1) outlineScrollTarget531 / PdfBookmarks.bookmarkScrollTarget531：打开落点到当前条首条（397/372同源）。
// 2) outlineRowContentDescription531 / bookmarkRowContentDescription531：完整主行加状态词读屏（与520/527同分工）。
// 既有口径回归：372当前判定与缩进、397圆点与首条、430页行与标题兜底、462钮读屏与时间行、500行键、521状态词。
class BmeBatch531PdfOutlineBookmarkUiTest {

    private fun e(title: String, depth: Int, page: Int) = OutlineEntry(title, depth, page)

    @Test fun outlineScrollTarget() {
        val entries = listOf(e("封面", 0, 0), e("第一章", 0, 4), e("1.1", 1, 4), e("第二章", 0, 9))
        // 同页两条：397 首条命中口径只落第一条
        assertEquals(1, PdfOutline.outlineScrollTarget531(entries, 4, 20))
        assertEquals(0, PdfOutline.outlineScrollTarget531(entries, 0, 20))
        assertEquals(3, PdfOutline.outlineScrollTarget531(entries, 9, 20))
        // 无当前命中回 -1
        assertEquals(-1, PdfOutline.outlineScrollTarget531(entries, 7, 20))
        // 空集与非法总页回 -1
        assertEquals(-1, PdfOutline.outlineScrollTarget531(emptyList(), 0, 20))
        assertEquals(-1, PdfOutline.outlineScrollTarget531(entries, 0, 0))
        assertEquals(-1, PdfOutline.outlineScrollTarget531(entries, 0, -3))
        // 当前页越界钳制与 372 同判（99钳末页查命中，无则 -1）
        assertEquals(-1, PdfOutline.outlineScrollTarget531(entries, 99, 20))
        assertEquals(0, PdfOutline.outlineScrollTarget531(entries, -5, 20))
    }

    @Test fun bookmarkScrollTarget() {
        val list = listOf(PdfBookmark(0, 20), PdfBookmark(4, 20), PdfBookmark(9, 20))
        assertEquals(1, PdfBookmarks.bookmarkScrollTarget531(list, 4, 20))
        assertEquals(0, PdfBookmarks.bookmarkScrollTarget531(list, 0, 20))
        assertEquals(-1, PdfBookmarks.bookmarkScrollTarget531(list, 7, 20))
        assertEquals(-1, PdfBookmarks.bookmarkScrollTarget531(emptyList(), 0, 20))
        assertEquals(-1, PdfBookmarks.bookmarkScrollTarget531(list, 0, 0))
        // 文件替换钳制同口径：存量页99/共10 在当前总页10 时恢复页9 命中当前页9
        val old = listOf(PdfBookmark(99, 10))
        assertEquals(0, PdfBookmarks.bookmarkScrollTarget531(old, 9, 10))
        assertEquals(9, PdfBookmarks.restorePage(old[0], 10))
    }

    @Test fun rowContentDescriptions() {
        // 大纲：完整标题（trim）加当前词，视觉圆点/（当前）尾标不变
        assertEquals("第一章 起始，当前", PdfOutline.outlineRowContentDescription531(" 第一章 起始 ", true))
        assertEquals("第一章 起始", PdfOutline.outlineRowContentDescription531("第一章 起始", false))
        assertEquals("，当前", PdfOutline.outlineRowContentDescription531("", true))
        // 书签：完整页行加当前页词（主行原当前前缀在读屏不重复，由状态词承载）
        assertEquals("第 5 页 / 共 20 页，当前页", PdfBookmarks.bookmarkRowContentDescription531("  第 5 页 / 共 20 页  ", true))
        assertEquals("第 5 页", PdfBookmarks.bookmarkRowContentDescription531("第 5 页", false))
        assertEquals("", PdfBookmarks.bookmarkRowContentDescription531("   ", false))
    }

    @Test fun regression372_397_430_462_500() {
        // 372 当前判定与缩进封顶412不变
        assertTrue(PdfOutline.isCurrent372(4, 4))
        assertFalse(PdfOutline.isCurrent372(4, 5))
        assertEquals(8, PdfOutline.indentDp372(0))
        assertEquals(56, PdfOutline.indentDp372(10))
        // 397 圆点前缀与 430 页行/标题兜底不变
        assertEquals("● 第一章", PdfOutline.currentTitleText397("第一章", true))
        assertEquals("第一章", PdfOutline.currentTitleText397("第一章", false))
        assertEquals("第 5 页（当前）", PdfOutline.pageLine430(4, true))
        assertEquals("第 5 页", PdfOutline.pageLine430(4, false))
        assertEquals("未命名", PdfOutline.displayTitle430(null, null))
        assertEquals("原始标题", PdfOutline.displayTitle430(" 原始标题 ", "扁平标题"))
        // 462 书签钮读屏与时间行不变
        assertEquals("删除第 5 页书签", PdfBookmarks.deleteBookmarkLabel462(4))
        assertEquals("编辑第 5 页书签备注", PdfBookmarks.noteBookmarkLabel462(4))
        assertEquals("● 03-05 12:30", PdfBookmarks.bookmarkTimeText462("03-05 12:30", true))
        assertEquals("", PdfBookmarks.bookmarkTimeText462("", true))
        // 500 行键含序号不变
        assertEquals("1:1:4:1.1", PdfOutline.entryKey500(e("1.1", 1, 4), 1))
        // 书签当前判定（136恢复页钳制）不变
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(99, 10), 9, 10))
        assertEquals(20, PdfBookmarks.displayTotal(PdfBookmark(4, 99), 20))
    }
}
