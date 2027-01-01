package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.PdfBookmark
import me.zhanghai.android.files.library.PdfBookmarks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// B430 PDF outline page line, thumb selected description and display title fallback. Hand computed from implementation.
class BmeBatch430PdfOutlineThumbUiTest {

    @Test fun pageLine430() {
        assertEquals("第 5 页（当前）", PdfOutline.pageLine430(4, true))
        assertEquals("第 5 页", PdfOutline.pageLine430(4, false))
        assertEquals("第 1 页（当前）", PdfOutline.pageLine430(0, true))
        assertEquals("第 20 页", PdfOutline.pageLine430(19, false))
        assertFalse(PdfOutline.pageLine430(4, false).contains("当前"))
    }

    @Test fun thumbSelectedDesc430() {
        assertEquals("第 3 页，当前页", PdfThumbnails.thumbSelectedDesc430(2, true))
        assertEquals("第 3 页", PdfThumbnails.thumbSelectedDesc430(2, false))
        assertEquals("第 1 页，当前页", PdfThumbnails.thumbSelectedDesc430(0, true))
        assertEquals("第 3 页", PdfThumbnails.thumbLabel(2, true))
        assertTrue(PdfThumbnails.thumbIsHighlighted365(2, 2))
    }

    @Test fun displayTitle430() {
        assertEquals("第三章 风起", PdfOutline.displayTitle430(" 第三章 风起 ", "未命名"))
        assertEquals("未命名", PdfOutline.displayTitle430(null, "未命名"))
        assertEquals("未命名", PdfOutline.displayTitle430("  ", ""))
        assertEquals("未命名", PdfOutline.displayTitle430(null, null))
        assertEquals("附录", PdfOutline.displayTitle430("", " 附录 "))
    }

    @Test fun regression365372397() {
        assertTrue(PdfOutline.isCurrent372(5, 5))
        assertFalse(PdfOutline.isCurrent372(4, 5))
        assertEquals(56, PdfOutline.indentDp372(9))
        assertEquals("● 第三章 风起", PdfOutline.currentTitleText397("第三章 风起", true))
        assertEquals("第三章 风起", PdfOutline.currentTitleText397("第三章 风起", false))
        assertTrue(PdfBookmarks.isCurrent372(PdfBookmark(4, 20, 100L), 4, 20))
        assertEquals(4, PdfBookmarks.restorePage(PdfBookmark(4, 20, 100L), 20))
        assertEquals("第 3 页", PdfThumbnails.pageLabel(2))
        // batchCount(50)= ceil(50/24)=3, batch 0 shows 1/3
        assertEquals("第 1/3 批 · 共 50 页", PdfThumbnails.batchLabel(0, 50))
    }
}
