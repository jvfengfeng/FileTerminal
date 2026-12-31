package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch365PdfThumbJumpTest {

    @Test fun submitGateAndAcceptsInput() {
        assertTrue(PdfPageJump.shouldSubmitJump365("3", 10, false))
        assertFalse(PdfPageJump.shouldSubmitJump365("3", 10, true))
        assertFalse(PdfPageJump.shouldSubmitJump365("", 10, false))
        assertFalse(PdfPageJump.shouldSubmitJump365("abc", 10, false))
        assertFalse(PdfPageJump.shouldSubmitJump365("3", 0, false))
        assertFalse(PdfPageJump.shouldSubmitJump365(null, 10, false))
        assertTrue(PdfPageJump.shouldSubmitJump365("99", 10, false))
    }

    @Test fun thumbHighlightAndLabelRegression() {
        assertTrue(PdfThumbnails.thumbIsHighlighted365(2, 2))
        assertFalse(PdfThumbnails.thumbIsHighlighted365(1, 2))
        assertFalse(PdfThumbnails.thumbIsHighlighted365(3, 2))
        assertEquals("\u7b2c 3 \u9875", PdfThumbnails.thumbLabel(2, true))
        assertEquals("\u7b2c 2 \u9875", PdfThumbnails.thumbLabel(1, false))
    }
}
