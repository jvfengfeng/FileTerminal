package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.PdfBookmark
import me.zhanghai.android.files.library.PdfBookmarkNote
import me.zhanghai.android.files.library.PdfBookmarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第397批 PDF阅读器书签与目录列表 UI 复查纯逻辑单测（手工逐字复算）。 */
class BmeBatch397PdfListUiTest {

    @Test fun outlineCurrentTitle() {
        // 当前条目标题圆点标记：勾1+空格1+原标题6字=8字；普通条目原样6字
        assertEquals("● 第三章 风起", PdfOutline.currentTitleText397("第三章 风起", true))
        assertEquals(8, PdfOutline.currentTitleText397("第三章 风起", true).length)
        assertEquals("第三章 风起", PdfOutline.currentTitleText397("第三章 风起", false))
        assertEquals(6, PdfOutline.currentTitleText397("第三章 风起", false).length)
    }

    @Test fun outlineAndBookmarkCurrentRegression() {
        // 第372批目录与书签当前判定回归不变
        assertTrue(PdfOutline.isCurrent372(5, 5))
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(4, 20, 100L), 4, 20))
        assertEquals(4, PdfBookmarks.restorePage(PdfBookmark(4, 20, 100L), 20))
        assertEquals(56, PdfOutline.indentDp372(9))
    }

    @Test fun noteSummaryRegression() {
        // 备注摘要截40字加省略号共41字；空回空串
        val longNote = "0123456789".repeat(6)
        assertEquals(41, PdfBookmarkNote.summary(longNote).length)
        assertEquals("", PdfBookmarkNote.summary(""))
    }
}
