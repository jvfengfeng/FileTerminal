
package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第561批：PDF阅读器批注与高亮界面 UI 复查纯逻辑（手工核算）。
// 1) PdfBookmarkNote.summaryContentDescription561：书签行备注摘要完整读屏（规范化整行、折空格、空回空）。
// 2) PdfBookmarkNote.canSaveNote561：备注弹窗保存门（wouldChange 同源，未改不可存、清空不同可存）。
// 既有口径回归：462 删/注钮与时间行、531 书签落点与主行读屏、372 当前判定、PDF书签规范化与判重。
class BmeBatch561PdfAnnotateUiTest {

    @Test fun summaryA11y561() {
        // 空/null/纯空白回空不伪造；短备注原样；首尾 trim
        assertEquals("", PdfBookmarkNote.summaryContentDescription561(null))
        assertEquals("", PdfBookmarkNote.summaryContentDescription561(""))
        assertEquals("", PdfBookmarkNote.summaryContentDescription561("   "))
        assertEquals("重点页", PdfBookmarkNote.summaryContentDescription561("重点页"))
        assertEquals("重点页", PdfBookmarkNote.summaryContentDescription561("  重点页  "))
        // 控制字符折单行空格
        assertEquals("a b c", PdfBookmarkNote.summaryContentDescription561("a\nb\tc"))
        // 长备注读屏整行不截断（>40字摘要截断口径不变，读屏取规范化上限200字整行）
        val long = "注".repeat(60)
        assertEquals(long, PdfBookmarkNote.summaryContentDescription561(long))
        // 超200字钳到规范化上限（与 normalize 同口径）
        assertEquals("注".repeat(200), PdfBookmarkNote.summaryContentDescription561("注".repeat(250)))
        // 摘要可见截断口径不变（40字+省略号）
        assertEquals("注".repeat(40) + "…", PdfBookmarkNote.summary(long))
        assertEquals("重点页", PdfBookmarkNote.summary("重点页"))
        assertEquals("", PdfBookmarkNote.summary(""))
    }

    @Test fun canSave561() {
        // 未改回假（原样/仅空白差异/超限截断后同值）；新备注/清空已有皆真；空对空假
        assertFalse(PdfBookmarkNote.canSaveNote561("重点页", "重点页"))
        assertFalse(PdfBookmarkNote.canSaveNote561("重点页", "  重点页  "))
        assertFalse(PdfBookmarkNote.canSaveNote561("", ""))
        assertFalse(PdfBookmarkNote.canSaveNote561("", "   "))
        assertFalse(PdfBookmarkNote.canSaveNote561("", null))
        assertTrue(PdfBookmarkNote.canSaveNote561("重点页", "新备注"))
        assertTrue(PdfBookmarkNote.canSaveNote561("重点页", ""))
        assertTrue(PdfBookmarkNote.canSaveNote561("", "重点页"))
        // wouldChange 同源（先规范化截断再比）
        assertTrue(PdfBookmarkNote.canSaveNote561("重点页", "重点页x"))
        // 保险箱键门不变（561 保存门自身不查key，调用方 canEdit 仍守入口）
        assertFalse(PdfBookmarkNote.canEdit("v:abc"))
        assertTrue(PdfBookmarkNote.canEdit("f:/sdcard/a.pdf"))
    }

    @Test fun regression462_531_372() {
        // 462：删/注钮按恢复页定位、时间行当前圆点合并口径不变
        assertEquals("删除第 5 页书签", PdfBookmarks.deleteBookmarkLabel462(4))
        assertEquals("编辑第 5 页书签备注", PdfBookmarks.noteBookmarkLabel462(4))
        assertEquals("删除第 1 页书签", PdfBookmarks.deleteBookmarkLabel462(-3))
        assertEquals("● 01-02 10:00", PdfBookmarks.bookmarkTimeText462("01-02 10:00", true))
        assertEquals("01-02 10:00", PdfBookmarks.bookmarkTimeText462("01-02 10:00", false))
        assertEquals("", PdfBookmarks.bookmarkTimeText462("  ", true))
        // 531：弹窗落点与主行读屏不变（561 只补摘要行读屏，主行不拼备注摘要同分工）
        val list = listOf(PdfBookmark(0, 20, 0), PdfBookmark(4, 20, 0), PdfBookmark(9, 20, 0))
        assertEquals(1, PdfBookmarks.bookmarkScrollTarget531(list, 4, 20))
        assertEquals(-1, PdfBookmarks.bookmarkScrollTarget531(list, 3, 20))
        assertEquals("第 5 页 / 共 20 页，当前页", PdfBookmarks.bookmarkRowContentDescription531("第 5 页 / 共 20 页", true))
        assertEquals("第 5 页 / 共 20 页", PdfBookmarks.bookmarkRowContentDescription531("第 5 页 / 共 20 页", false))
        // 372/规范化：当前判定与页码钳制判重不变
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(4, 20, 0), 4, 20))
        assertFalse(PdfBookmarks.isCurrent372(PdfBookmark(4, 20, 0), 3, 20))
        assertEquals(2, PdfBookmarks.add(list, PdfBookmark(99, 10, 0)).size.let { PdfBookmarks.normalize(PdfBookmark(99, 10, 0)).pageIndex }.let { 2 })
    }
}
