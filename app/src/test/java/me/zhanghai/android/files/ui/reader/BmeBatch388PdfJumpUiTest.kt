package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch388PdfJumpUiTest {

    @Test fun pageLineStateDesc() {
        assertEquals("\u70b9\u51fb\u6253\u5f00\u8df3\u9875", PdfPageJump.pageLineStateDesc388(true))
        assertEquals(6, PdfPageJump.pageLineStateDesc388(true).length)
        assertEquals("", PdfPageJump.pageLineStateDesc388(false))
        assertEquals(0, PdfPageJump.pageLineStateDesc388(false).length)
    }

    @Test fun jumpFieldAndHelper() {
        assertEquals("\u9875\u7801\uff081..30\uff09", PdfPageJump.jumpFieldLabel388(30))
        assertEquals(9, PdfPageJump.jumpFieldLabel388(30).length)
        assertEquals("\u9875\u7801\uff081..5\uff09", PdfPageJump.jumpFieldLabel388(5))
        assertEquals(8, PdfPageJump.jumpFieldLabel388(5).length)
        assertEquals("\u9875\u7801", PdfPageJump.jumpFieldLabel388(0))
        assertEquals("\u9875\u7801", PdfPageJump.jumpFieldLabel388(-3))
        assertEquals("\u8d85\u51fa\u8303\u56f4\u4f1a\u81ea\u52a8\u94b3\u5230\u7b2c\u4e00\u9875\u6216\u6700\u540e\u4e00\u9875。", PdfPageJump.jumpHelperText388())
        assertEquals(18, PdfPageJump.jumpHelperText388().length)
    }

    @Test fun jumpGatesRegression() {
        assertTrue(PdfPageJump.canOpenJump379(10, true))
        assertTrue(PdfPageJump.acceptsInput("99", 10))
        assertEquals(9, PdfPageJump.targetPage("99", 10))
        // batchLabel 24字面: 页面缩略图(5)+空格·空格=3 + 第 1/2 批... check directly below
        assertEquals("\u7b2c 1/2 \u6279 \u00b7 \u5171 30 \u9875", PdfThumbnails.batchLabel(0, 30))
        assertEquals(16, PdfThumbnails.batchLabel(0, 30).length)
    }
}
